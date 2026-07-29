package com.smartledger.app.currency

import android.content.Context
import com.smartledger.core.common.money.CurrencyUtils
import com.smartledger.core.model.ParsedExpense
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** 使用交易日参考汇率把外币换算为人民币；失败时保留原币且不伪造换算值。 @author liujunjie */
@Singleton
class ExchangeRateProvider @Inject constructor(
    @ApplicationContext context: Context
) {
    data class Conversion(val amountCnyFen: Long, val rate: Double, val rateDate: String)

    private val prefs = context.getSharedPreferences("exchange_rate_cache", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun enrich(expense: ParsedExpense): ParsedExpense {
        val currency = expense.currency.uppercase()
        if (currency == "CNY") {
            return expense.copy(
                currency = "CNY",
                convertedAmountFen = expense.amountFen,
                exchangeRateToCny = 1.0
            )
        }
        val conversion = convertToCny(expense.amountFen, currency, expense.transactionTime)
            ?: return expense
        return expense.copy(
            currency = currency,
            convertedAmountFen = conversion.amountCnyFen,
            exchangeRateToCny = conversion.rate,
            exchangeRateDate = conversion.rateDate
        )
    }

    suspend fun convertToCny(amountMinor: Long, currency: String, transactionTime: Long): Conversion? {
        if (currency == "CNY") return Conversion(amountMinor, 1.0, "")
        val requestedDate = Instant.ofEpochMilli(transactionTime)
            .atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ISO_DATE)
        val rate = readCached(currency, requestedDate) ?: fetch(currency, requestedDate) ?: return null
        return Conversion(
            amountCnyFen = CurrencyUtils.convertToCnyFen(amountMinor, currency, rate.rate),
            rate = rate.rate,
            rateDate = rate.date
        )
    }

    private suspend fun fetch(currency: String, date: String): RateValue? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://api.frankfurter.dev/v2/rate/$currency/CNY?date=$date")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val root = JSONObject(response.body?.string().orEmpty())
                val value = RateValue(root.getDouble("rate"), root.optString("date", date))
                prefs.edit().putString(cacheKey(currency, date), "${value.rate}|${value.date}").apply()
                value
            }
        }.getOrNull()
    }

    private fun readCached(currency: String, date: String): RateValue? {
        val parts = prefs.getString(cacheKey(currency, date), null)?.split('|') ?: return null
        val rate = parts.getOrNull(0)?.toDoubleOrNull() ?: return null
        return RateValue(rate, parts.getOrNull(1).orEmpty().ifBlank { date })
    }

    private fun cacheKey(currency: String, date: String) = "$currency:$date:CNY"

    private data class RateValue(val rate: Double, val date: String)
}
