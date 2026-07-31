package com.smartledger.app.collector

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.smartledger.app.MainActivity
import com.smartledger.app.parser.ParserUtils
import com.smartledger.core.common.money.CurrencyUtils
import com.smartledger.app.work.PendingExpenseWorker
import com.smartledger.core.database.ExpenseRepository
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private const val WINDOW_MS = 20_000L
private const val SOURCE_DEBOUNCE_MS = 8_000L

private data class PendingCapture(
    val id: String,
    val rawId: String,
    val packageName: String,
    val sourceKey: String,
    val capturedAt: Long,
    val parsed: ParsedExpense
)

/** 将二次采集先关联，再决定入账，避免把两个渠道的同一支付写成两笔。 */
@Singleton
class TransactionCorrelationCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ExpenseRepository
) {
    private val mutex = Mutex()
    private val prefs = context.getSharedPreferences("pending_expense_correlation", Context.MODE_PRIVATE)

    suspend fun submit(
        parsed: ParsedExpense,
        rawId: String,
        packageName: String,
        sourceKey: String
    ) = mutex.withLock {
        val now = System.currentTimeMillis()
        val captures = readCaptures().toMutableList()
        val existing = captures + readPairs().flatMap { pair ->
            listOf(decode(pair.second.getJSONObject("first")), decode(pair.second.getJSONObject("second")))
        }
        if (existing.any {
                it.packageName == packageName && it.sourceKey == sourceKey &&
                    now - it.capturedAt in 0..SOURCE_DEBOUNCE_MS
            }) return@withLock

        val incoming = PendingCapture(UUID.randomUUID().toString(), rawId, packageName, sourceKey, now, parsed)
        val match = captures.firstOrNull {
            it.packageName == packageName &&
                it.parsed.source != parsed.source &&
                it.parsed.amountFen == parsed.amountFen &&
                it.parsed.currency == parsed.currency &&
                it.parsed.direction == parsed.direction &&
                kotlin.math.abs(it.parsed.transactionTime - parsed.transactionTime) <= WINDOW_MS
        }
        if (match == null) {
            captures += incoming
            writeCaptures(captures)
            scheduleFlush(incoming.id)
            return@withLock
        }

        captures.remove(match)
        writeCaptures(captures)
        WorkManager.getInstance(context).cancelUniqueWork(workName(match.id))
        when {
            transactionIdsMatch(match.parsed, parsed) -> finalizeOne(match, incoming)
            transactionIdsDiffer(match.parsed, parsed) -> {
                finalizeOne(match)
                finalizeOne(incoming)
            }
            merchantsClearlyMatch(match.parsed.merchant, parsed.merchant) -> finalizeOne(match, incoming)
            merchantsClearlyDiffer(match.parsed.merchant, parsed.merchant) -> {
                finalizeOne(match)
                finalizeOne(incoming)
            }
            else -> {
                savePair(match, incoming)
                postDecisionNotification(match, incoming)
            }
        }
    }

    suspend fun flush(captureId: String) = mutex.withLock {
        val captures = readCaptures().toMutableList()
        val capture = captures.firstOrNull { it.id == captureId } ?: return@withLock
        captures.remove(capture)
        writeCaptures(captures)
        finalizeOne(capture)
    }

    suspend fun resolve(pairId: String, merge: Boolean) = mutex.withLock {
        val pair = readPairs().firstOrNull { it.first == pairId } ?: return@withLock
        val pairs = readPairs().filterNot { it.first == pairId }
        writePairs(pairs)
        val first = decode(pair.second.getJSONObject("first"))
        val second = decode(pair.second.getJSONObject("second"))
        if (merge) finalizeOne(first, second) else {
            finalizeOne(first)
            finalizeOne(second)
        }
    }

    private suspend fun finalizeOne(first: PendingCapture, second: PendingCapture? = null) {
        val chosen = listOfNotNull(first, second).maxBy { it.parsed.confidence }
        val result = repository.ingestParsedExpenseWithResult(chosen.parsed, chosen.rawId)
        listOfNotNull(first, second).filter { it.rawId != chosen.rawId }
            .forEach { repository.markRawParsed(it.rawId, result.expenseId) }
        if (result.isNew) postSuccessNotification(result.expenseId, chosen.parsed)
    }

    private fun merchantsClearlyMatch(a: String, b: String): Boolean =
        isRealMerchant(a) && isRealMerchant(b) && ParserUtils.isSimilarMerchant(a, b)

    private fun merchantsClearlyDiffer(a: String, b: String): Boolean =
        isRealMerchant(a) && isRealMerchant(b) && !ParserUtils.isSimilarMerchant(a, b)

    private fun transactionIdsMatch(a: ParsedExpense, b: ParsedExpense): Boolean =
        !a.externalTxnId.isNullOrBlank() && a.externalTxnId == b.externalTxnId

    private fun transactionIdsDiffer(a: ParsedExpense, b: ParsedExpense): Boolean =
        !a.externalTxnId.isNullOrBlank() && !b.externalTxnId.isNullOrBlank() &&
            a.externalTxnId != b.externalTxnId

    private fun isRealMerchant(value: String): Boolean = value.isNotBlank() && value != "未知商户" &&
        value !in setOf(
            "微信支付", "支付宝", "支付成功", "付款成功", "银行消费",
            "信用卡消费", "境外消费", "未知对方"
        )

    private fun scheduleFlush(id: String) {
        val request = OneTimeWorkRequestBuilder<PendingExpenseWorker>()
            .setInitialDelay(WINDOW_MS, TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putString(PendingExpenseWorker.KEY_CAPTURE_ID, id).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(id), androidx.work.ExistingWorkPolicy.REPLACE, request
        )
    }

    private fun postSuccessNotification(expenseId: String, expense: ParsedExpense) {
        val productHint = if (expense.productName.isBlank()) " · 可补充商品/服务" else ""
        val intent = Intent(context, MainActivity::class.java)
        val pending = android.app.PendingIntent.getActivity(
            context, expense.hashCode(), intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, LedgerNotifications.ENTRY_CHANNEL)
            .setSmallIcon(com.smartledger.app.R.drawable.ic_launcher)
            .setContentTitle("已入账  ${CurrencyUtils.format(expense.amountFen, expense.currency)}")
            .setContentText("${expense.merchant}$productHint")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        notifyIfAllowed(LedgerNotifications.entryNotificationId(expenseId), notification)
    }

    private fun postDecisionNotification(first: PendingCapture, second: PendingCapture) {
        val open = android.app.PendingIntent.getActivity(
            context, first.id.hashCode(), Intent(context, MainActivity::class.java),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        val text = "${CurrencyUtils.format(first.parsed.amountFen, first.parsed.currency)} · ${first.parsed.payMethod.label} · 相隔 ${kotlin.math.abs(first.capturedAt - second.capturedAt) / 1000} 秒"
        val merge = decisionPendingIntent(first.id, PendingExpenseDecisionReceiver.ACTION_MERGE)
        val keepBoth = decisionPendingIntent(first.id, PendingExpenseDecisionReceiver.ACTION_KEEP_BOTH)
        val notification = NotificationCompat.Builder(context, LedgerNotifications.CONFIRM_CHANNEL)
            .setSmallIcon(com.smartledger.app.R.drawable.ic_launcher)
            .setContentTitle("发现可能重复的支付记录")
            .setContentText(text)
            .setContentIntent(open)
            .addAction(0, "合并为一笔", merge)
            .addAction(0, "保留为两笔", keepBoth)
            .setOngoing(true)
            .setAutoCancel(true)
            .build()
        notifyIfAllowed(first.id.hashCode(), notification)
    }

    /** Android 13+ 仅在通知权限已授予时投递，避免采集链路因权限异常中断。 @author liujunjie */
    private fun notifyIfAllowed(id: Int, notification: android.app.Notification) {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (allowed) runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    private fun decisionPendingIntent(pairId: String, action: String): android.app.PendingIntent {
        val intent = Intent(context, PendingExpenseDecisionReceiver::class.java)
            .setAction(action).putExtra(PendingExpenseDecisionReceiver.EXTRA_PAIR_ID, pairId)
        return android.app.PendingIntent.getBroadcast(
            context, "$pairId:$action".hashCode(), intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun readCaptures(): List<PendingCapture> = readArray("captures").mapNotNull { runCatching { decode(it) }.getOrNull() }
    private fun writeCaptures(value: List<PendingCapture>) = writeArray("captures", value.map(::encode))
    private fun readPairs(): List<Pair<String, JSONObject>> = readArray("pairs").mapNotNull {
        runCatching { it.getString("id") to it }.getOrNull()
    }
    private fun writePairs(value: List<Pair<String, JSONObject>>) = writeArray("pairs", value.map { it.second })
    private fun savePair(first: PendingCapture, second: PendingCapture) {
        val pairs = readPairs().toMutableList()
        val obj = JSONObject().put("id", first.id).put("first", encode(first)).put("second", encode(second))
        pairs += first.id to obj
        writePairs(pairs)
    }
    private fun readArray(key: String): List<JSONObject> = runCatching {
        val array = JSONArray(prefs.getString(key, "[]"))
        List(array.length()) { array.getJSONObject(it) }
    }.getOrDefault(emptyList())
    private fun writeArray(key: String, value: List<JSONObject>) = prefs.edit()
        .putString(key, JSONArray(value).toString()).apply()
    private fun encode(c: PendingCapture) = JSONObject()
        .put("id", c.id).put("rawId", c.rawId).put("pkg", c.packageName).put("sourceKey", c.sourceKey)
        .put("capturedAt", c.capturedAt).put("amount", c.parsed.amountFen).put("currency", c.parsed.currency)
        .put("converted", c.parsed.convertedAmountFen).put("rate", c.parsed.exchangeRateToCny)
        .put("rateDate", c.parsed.exchangeRateDate).put("merchant", c.parsed.merchant)
        .put("product", c.parsed.productName).put("pay", c.parsed.payMethod.name).put("source", c.parsed.source.name)
        .put("direction", c.parsed.direction.name).put("time", c.parsed.transactionTime).put("confidence", c.parsed.confidence)
        .put("raw", c.parsed.rawData).put("externalId", c.parsed.externalTxnId).put("category", c.parsed.categoryHint).put("note", c.parsed.note)
    private fun decode(o: JSONObject): PendingCapture = PendingCapture(
        o.getString("id"), o.getString("rawId"), o.getString("pkg"), o.getString("sourceKey"), o.getLong("capturedAt"),
        ParsedExpense(
            amountFen = o.getLong("amount"),
            currency = o.optString("currency", "CNY"),
            convertedAmountFen = if (o.isNull("converted")) null else o.optLong("converted"),
            exchangeRateToCny = if (o.isNull("rate")) null else o.optDouble("rate"),
            exchangeRateDate = o.optString("rateDate").ifBlank { null },
            merchant = o.getString("merchant"),
            productName = o.optString("product"),
            payMethod = PayMethod.valueOf(o.getString("pay")),
            source = ExpenseSource.valueOf(o.getString("source")),
            direction = TransactionDirection.valueOf(o.getString("direction")),
            transactionTime = o.getLong("time"),
            confidence = o.getInt("confidence"),
            rawData = o.optString("raw"),
            externalTxnId = o.optString("externalId").ifBlank { null },
            categoryHint = o.optString("category").ifBlank { null },
            note = o.optString("note")
        )
    )
    private fun workName(id: String) = "pending_expense_$id"
}
