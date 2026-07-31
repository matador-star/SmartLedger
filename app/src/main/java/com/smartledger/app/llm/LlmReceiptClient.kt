package com.smartledger.app.llm

import android.graphics.Bitmap
import com.smartledger.app.media.ImageCompressor
import com.smartledger.app.parser.ParserUtils
import com.smartledger.app.privacy.PrivacyRedactor
import com.smartledger.app.stats.SpendAnalysis
import com.smartledger.core.common.money.MoneyUtils
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import com.smartledger.core.model.TransactionType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 一条模型解析结果及可审阅的来源信息。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
data class ParsedReceiptEntry(
    val expense: ParsedExpense,
    val sourceReference: String,
    val datePrecision: String,
    val timeWasInferred: Boolean,
    val uncertainFields: List<String>,
    val warnings: List<String>
)

/**
 * 支持单笔、连续账单和月结单的统一解析批次。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
data class ParsedReceiptBatch(
    val documentKind: String,
    val periodStart: String?,
    val periodEnd: String?,
    val entries: List<ParsedReceiptEntry>,
    val declaredExpenseFen: Long?,
    val declaredIncomeFen: Long?,
    val warnings: List<String>
)

/**
 * 模型连通性测试结果，不回显服务端响应和密钥。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
data class LlmConnectionTestResult(
    val success: Boolean,
    val message: String,
    val latencyMs: Long
)

/** 结构化账单的语义纠偏结果；不包含金额、时间、币种和交易号等事实字段。 @author liujunjie */
data class StructuredTransactionCorrection(
    val index: Int,
    val merchant: String?,
    val productName: String?,
    val categoryHint: String?,
    val transactionType: TransactionType?,
    val direction: TransactionDirection?,
    val confidence: Int?,
    val reason: String?
)

data class StructuredCorrectionResult(
    val corrections: List<StructuredTransactionCorrection>,
    val warnings: List<String>
)

/** 结构化纠偏批次按 100 笔切分，兼顾中转站请求次数与单次 JSON 响应大小。 @author liujunjie */
internal fun <T> buildStructuredCorrectionBatches(entries: List<T>): List<List<T>> =
    entries.chunked(STRUCTURED_CORRECTION_BATCH_SIZE)

/**
 * 三种主流协议的统一客户端，负责账单结构化解析和统计摘要。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
@Singleton
class LlmReceiptClient @Inject constructor(
    private val requestLogs: LlmRequestLogRepository
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    fun parseReceipt(
        config: ResolvedLlmConfig,
        ocrText: String,
        bitmap: Bitmap?
    ): ParsedExpense {
        return parseTransactions(config, ocrText, bitmap, ExpenseSource.IMAGE_LLM)
            ?.firstOrNull()
            ?: error("未识别到支付信息")
    }

    /** 兼容通知、短信等已有单图调用。 */
    fun parseTransactions(
        config: ResolvedLlmConfig,
        text: String,
        bitmap: Bitmap?,
        source: ExpenseSource
    ): List<ParsedExpense>? = parseDocument(
        config = config,
        extractedText = text,
        images = listOfNotNull(bitmap),
        source = source,
        documentHint = "AUTO"
    ).entries.map { it.expense }.ifEmpty { null }

    /**
     * 解析任意账单文档。文本先在本机脱敏；图片仅在用户显式选择且配置支持识图时上传。
     */
    fun parseDocument(
        config: ResolvedLlmConfig,
        extractedText: String,
        images: List<Bitmap>,
        source: ExpenseSource,
        documentHint: String
    ): ParsedReceiptBatch {
        validate(config)
        val redactedText = PrivacyRedactor.redact(extractedText).take(MAX_TEXT_CHARS)
        val requestImages = if (config.visionEnabled) images.take(MAX_IMAGES) else emptyList()
        require(redactedText.isNotBlank() || requestImages.isNotEmpty()) { "文件中没有可解析内容" }
        val reply = requestText(
            config = config,
            operation = "账单解析",
            prompt = buildParsePrompt(redactedText, requestImages.isNotEmpty(), documentHint),
            images = requestImages,
            maxTokens = 4_096
        )
        return parseModelPayload(reply, source)
    }

    /**
     * 对本地已确定的结构化流水分批做语义纠偏。模型看不到也不能改写金额、日期、币种和交易号。
     * 任一批失败时保留本地结果，其余批次继续处理。
     *
     * @author liujunjie
     */
    fun correctStructuredTransactions(
        config: ResolvedLlmConfig,
        entries: List<ParsedExpense>,
        categoryNames: List<String>,
        onBatchStart: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): StructuredCorrectionResult {
        validate(config)
        val corrections = mutableListOf<StructuredTransactionCorrection>()
        val warnings = mutableListOf<String>()
        val batches = buildStructuredCorrectionBatches(entries.withIndex().toList())
        batches.forEachIndexed { batchIndex, batch ->
            onBatchStart(batchIndex + 1, batches.size)
            runCatching {
                val input = JSONArray()
                batch.forEach { indexed ->
                    val expense = indexed.value
                    input.put(
                        JSONObject()
                            .put("index", indexed.index)
                            .put("merchant", expense.merchant)
                            .put("item", expense.productName)
                            .put("local_direction", expense.direction.name)
                            .put("local_transaction_type", expense.transactionType.name)
                            .put("payment_label", expense.payMethodLabel)
                            .put("note", expense.note)
                    )
                }
                val reply = requestText(
                    config = config,
                    operation = "结构化账单纠偏",
                    prompt = buildStructuredCorrectionPrompt(input, categoryNames),
                    images = emptyList(),
                    maxTokens = STRUCTURED_CORRECTION_MAX_TOKENS
                )
                parseStructuredCorrections(reply)
            }.onSuccess(corrections::addAll).onFailure { error ->
                warnings += "AI 纠偏第 ${batchIndex + 1} 批失败，已保留本地结果：${error.message ?: "未知错误"}"
            }
        }
        return StructuredCorrectionResult(corrections, warnings)
    }

    /** 使用极短确定性回复验证鉴权、端点和模型是否可用。 */
    fun testConnection(config: ResolvedLlmConfig): LlmConnectionTestResult {
        validate(config)
        val start = System.nanoTime()
        return runCatching {
            val reply = requestText(
                config = config,
                operation = "连接测试",
                prompt = "Reply exactly OK.",
                images = emptyList(),
                maxTokens = 32,
                timeoutSeconds = 15
            ).trim()
            val elapsed = (System.nanoTime() - start) / 1_000_000
            if (reply.isBlank()) {
                LlmConnectionTestResult(false, "服务已响应，但返回内容为空", elapsed)
            } else {
                LlmConnectionTestResult(true, "连接有效 · ${elapsed}ms", elapsed)
            }
        }.getOrElse { error ->
            val elapsed = (System.nanoTime() - start) / 1_000_000
            LlmConnectionTestResult(false, error.message ?: "连接测试失败", elapsed)
        }
    }

    fun summarizeSpend(config: ResolvedLlmConfig, analysis: SpendAnalysis): String {
        validate(config)
        val brief = buildString {
            append("支出").append(MoneyUtils.formatYuan(analysis.expenseFen))
            append("（").append(analysis.expenseCount).append("笔），")
            append("收入").append(MoneyUtils.formatYuan(analysis.incomeFen))
            append("（").append(analysis.incomeCount).append("笔）。")
            append("习惯：").append(analysis.habitSummary)
            append(" 商户Top：")
            analysis.topMerchants.take(3).forEach {
                append(it.name).append(MoneyUtils.formatYuan(it.amountFen)).append('；')
            }
            append(" 商品Top：")
            analysis.topProducts.take(3).forEach {
                append(it.name).append(MoneyUtils.formatYuan(it.amountFen)).append('；')
            }
            append(" 分类：")
            analysis.categoryBreakdown.take(5).forEach {
                append(it.name).append(MoneyUtils.formatYuan(it.amountFen)).append('；')
            }
            append(" 支付方式：")
            analysis.paymentBreakdown.take(5).forEach {
                append(it.name).append(MoneyUtils.formatYuan(it.amountFen)).append('；')
            }
            append(" 时段：")
            analysis.hourBuckets.filter { it.amountFen > 0 }.forEach {
                append(it.name).append(MoneyUtils.formatYuan(it.amountFen)).append('；')
            }
            append(" 本地结论：").append(analysis.ruleInsights.joinToString("；"))
        }
        return requestText(
            config = config,
            operation = "消费分析",
            prompt = """
                你是谨慎的个人财务分析师。仅根据下方脱敏统计，用中文输出 4-6 句纯文本：
                1. 收支和结构；2. 时间/商户异常；3. 可执行的节省建议；4. 明确说明数据不足处。
                不要臆测身份、收入来源或健康状况，不要使用 Markdown。
                数据：${PrivacyRedactor.redact(brief)}
            """.trimIndent(),
            images = emptyList(),
            maxTokens = 500
        ).trim()
    }

    private fun requestText(
        config: ResolvedLlmConfig,
        operation: String,
        prompt: String,
        images: List<Bitmap>,
        maxTokens: Int,
        timeoutSeconds: Long? = null
    ): String {
        val body = when (config.protocol) {
            LlmProtocol.OPENAI_RESPONSES -> buildResponsesBody(config, prompt, images, maxTokens)
            LlmProtocol.OPENAI_CHAT_COMPATIBLE -> buildChatBody(config, prompt, images, maxTokens)
            LlmProtocol.ANTHROPIC_MESSAGES -> buildAnthropicBody(config, prompt, images, maxTokens)
        }
        val requestBuilder = Request.Builder()
            .url(endpoint(config))
            .addHeader("Content-Type", "application/json")
        when (config.protocol) {
            LlmProtocol.ANTHROPIC_MESSAGES -> requestBuilder
                .addHeader("x-api-key", config.apiKey)
                .addHeader("anthropic-version", "2023-06-01")
            else -> requestBuilder.addHeader("Authorization", "Bearer ${config.apiKey}")
        }
        val request = requestBuilder
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val requestClient = timeoutSeconds?.let {
            client.newBuilder()
                .connectTimeout(it, TimeUnit.SECONDS)
                .readTimeout(it, TimeUnit.SECONDS)
                .writeTimeout(it, TimeUnit.SECONDS)
                .callTimeout(it, TimeUnit.SECONDS)
                .build()
        } ?: client
        val requestedAt = System.currentTimeMillis()
        val started = System.nanoTime()
        var output = ""
        var failure = ""
        try {
            requestClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw LlmRequestException.from(response.code, raw, config.apiKey)
                }
                val root = runCatching { JSONObject(raw) }
                    .getOrElse { error("模型返回了无法解析的响应") }
                output = extractText(config.protocol, root)
                    .ifBlank { error("模型响应中没有文本内容") }
                return output
            }
        } catch (error: Exception) {
            failure = error.message.orEmpty().replace(config.apiKey, "***")
            throw error
        } finally {
            runCatching {
                requestLogs.record(
                    config = config,
                    operation = operation,
                    requestedAt = requestedAt,
                    durationMs = (System.nanoTime() - started) / 1_000_000,
                    prompt = prompt,
                    response = output,
                    error = failure
                )
            }
        }
    }

    private fun buildResponsesBody(
        config: ResolvedLlmConfig,
        prompt: String,
        images: List<Bitmap>,
        maxTokens: Int
    ): JSONObject {
        val content = JSONArray().put(JSONObject().put("type", "input_text").put("text", prompt))
        images.forEach { image ->
            content.put(
                JSONObject()
                    .put("type", "input_image")
                    .put("image_url", jpegDataUrl(image))
            )
        }
        return JSONObject()
            .put("model", config.model)
            .put(
                "input",
                JSONArray().put(JSONObject().put("role", "user").put("content", content))
            )
            .put("max_output_tokens", maxTokens)
    }

    private fun buildChatBody(
        config: ResolvedLlmConfig,
        prompt: String,
        images: List<Bitmap>,
        maxTokens: Int
    ): JSONObject {
        val content: Any = if (images.isEmpty()) {
            prompt
        } else {
            JSONArray().put(JSONObject().put("type", "text").put("text", prompt)).apply {
                images.forEach { image ->
                    put(
                        JSONObject()
                            .put("type", "image_url")
                            .put("image_url", JSONObject().put("url", jpegDataUrl(image)))
                    )
                }
            }
        }
        return JSONObject()
            .put("model", config.model)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
            .put("max_tokens", maxTokens)
    }

    private fun buildAnthropicBody(
        config: ResolvedLlmConfig,
        prompt: String,
        images: List<Bitmap>,
        maxTokens: Int
    ): JSONObject {
        val content = JSONArray()
        images.forEach { image ->
            content.put(
                JSONObject()
                    .put("type", "image")
                    .put(
                        "source",
                        JSONObject()
                            .put("type", "base64")
                            .put("media_type", "image/jpeg")
                            .put("data", ImageCompressor.toJpegBase64(image))
                    )
            )
        }
        content.put(JSONObject().put("type", "text").put("text", prompt))
        return JSONObject()
            .put("model", config.model)
            .put("max_tokens", maxTokens)
            .put("temperature", 0)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
    }

    private fun extractText(protocol: LlmProtocol, root: JSONObject): String {
        return when (protocol) {
            LlmProtocol.OPENAI_RESPONSES -> {
                root.optString("output_text").takeIf { it.isNotBlank() } ?: run {
                    val output = root.optJSONArray("output") ?: JSONArray()
                    buildString {
                        for (i in 0 until output.length()) {
                            val content = output.optJSONObject(i)?.optJSONArray("content") ?: continue
                            for (j in 0 until content.length()) {
                                val part = content.optJSONObject(j) ?: continue
                                if (part.optString("type") == "output_text") append(part.optString("text"))
                            }
                        }
                    }
                }
            }
            LlmProtocol.OPENAI_CHAT_COMPATIBLE -> {
                val content = root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.opt("content")
                when (content) {
                    is String -> content
                    is JSONArray -> buildString {
                        for (index in 0 until content.length()) {
                            append(content.optJSONObject(index)?.optString("text").orEmpty())
                        }
                    }
                    else -> ""
                }
            }
            LlmProtocol.ANTHROPIC_MESSAGES -> {
                val content = root.optJSONArray("content") ?: JSONArray()
                buildString {
                    for (index in 0 until content.length()) {
                        val part = content.optJSONObject(index) ?: continue
                        if (part.optString("type") == "text") append(part.optString("text"))
                    }
                }
            }
        }
    }

    private fun buildParsePrompt(text: String, withImages: Boolean, documentHint: String): String {
        val imageRule = if (withImages) {
            "同时检查所附图片；图片与 OCR 冲突时保留警告并选择证据更明确的值。"
        } else {
            "没有图片输入，只能依据文本，不得猜测缺失字段。"
        }
        return """
            你是账单结构化引擎，不是聊天助手。输入可能是单次消费截图、短信、通知弹窗、连续流水、月账单、PDF、CSV 或 XLSX 提取文本。
            文档提示：$documentHint。$imageRule

            只输出一个合法 JSON 对象，不要 Markdown、解释或代码围栏。结构必须是：
            {
              "document_kind":"SINGLE_TRANSACTION|TRANSACTION_LIST|STATEMENT|SMS|NOTIFICATION|OTHER",
              "period":{"start":"yyyy-MM-dd或null","end":"yyyy-MM-dd或null"},
              "transactions":[{
                "source_ref":"原始行号/页码/可定位片段",
                "occurred_at":"ISO-8601日期时间或null",
                "date_precision":"EXACT|DATE_ONLY|MONTH_ONLY|UNKNOWN",
                "amount_minor":1234,
                "currency":"CNY",
                "direction":"EXPENSE|INCOME",
                "transaction_type":"PURCHASE|REFUND|TRANSFER|FEE|OTHER",
                "merchant":"交易对方，没有则未知对方",
                "item":"商品或服务，没有则空字符串",
                "payment_method":{"code":"WECHAT|ALIPAY|HUABEI|BANK_CARD|CASH|OTHER","label":"原文支付方式或空"},
                "category_hint":"分类提示或空",
                "external_id":"交易号或null",
                "note":"必要补充或空",
                "confidence":0,
                "uncertain_fields":[]
              }],
              "declared_totals":{"expense_minor":null,"income_minor":null,"currency":"CNY"},
              "warnings":[]
            }

            规则：
            1. amount_minor 始终为正整数且单位为分；方向单独表达，不使用负数。
            2. 每一笔真实流水都单独输出，保持原始顺序，绝不能只返回第一笔。
            3. 汇总、小计、余额、优惠前金额不能伪造成交易；月账单的明细与声明总额分开。
            4. 退款=INCOME+REFUND；转入=INCOME+TRANSFER；转出=EXPENSE+TRANSFER；手续费=EXPENSE+FEE。
            5. 日期缺失必须为 null，不得用今天代替；只有年月时标 MONTH_ONLY，并加入 uncertain_fields。
            6. 无法确定的字段保守填写并记录 uncertain_fields；不要捏造商户、交易号、支付方式。
            7. 验证明细之和与声明总额，差异写入 warnings。完全没有交易时 transactions=[]。
            8. 必须识别原币币种；美元、日元、欧元等不得写成 CNY，JPY/KRW 等零小数币种的 amount_minor 就是原币整数。

            已在设备上脱敏的提取文本：
            $text
        """.trimIndent()
    }

    private fun buildStructuredCorrectionPrompt(
        entries: JSONArray,
        categoryNames: List<String>
    ): String = """
        你是账单语义校对器。本地程序已经准确读取结构化表格，金额、日期、币种、收支原文和交易号均为事实，禁止重新生成或修改这些字段。
        你只负责规范商户/商品名称、选择分类，并在证据明确时纠正交易类型；资金方向由本地读取的收/支原文锁定。
        可用分类：${categoryNames.joinToString("、")}。

        只输出合法 JSON，不要 Markdown：
        {"corrections":[{"index":0,"merchant":null,"item":null,"category":"餐饮","transaction_type":null,"direction":null,"confidence":90,"reason":"简短原因"}]}

        规则：
        1. index 必须原样返回；只输出有分类建议或确需纠正的记录。
        2. category 必须来自可用分类；无法判断时用“其他”。
        3. transaction_type 仅可为 PURCHASE、REFUND、TRANSFER、FEE、OTHER 或 null。
        4. direction 必须为 null，不得覆盖本地读取的收/支方向。
        5. 不得把提现、充值、账户互转、信用卡还款判断为日常消费。
        6. 不确定时返回 null，不得臆造商户或商品。
        7. 省略值为 null 的字段，reason 不超过 12 个汉字，以减少响应长度。

        待纠偏记录：${PrivacyRedactor.redact(entries.toString())}
    """.trimIndent()

    private fun parseStructuredCorrections(reply: String): List<StructuredTransactionCorrection> {
        val root = JSONObject(extractJsonObject(reply))
        val array = root.optJSONArray("corrections") ?: return emptyList()
        return buildList {
            for (position in 0 until array.length()) {
                val item = array.optJSONObject(position) ?: continue
                val index = item.optInt("index", -1).takeIf { it >= 0 } ?: continue
                val type = item.nullableString("transaction_type")?.let { raw ->
                    runCatching { TransactionType.valueOf(raw.uppercase()) }.getOrNull()
                }
                val direction = item.nullableString("direction")?.let { raw ->
                    runCatching { TransactionDirection.valueOf(raw.uppercase()) }.getOrNull()
                }
                add(
                    StructuredTransactionCorrection(
                        index = index,
                        merchant = item.nullableString("merchant")?.trim(),
                        productName = item.nullableString("item")?.trim(),
                        categoryHint = item.nullableString("category")?.trim(),
                        transactionType = type,
                        direction = direction,
                        confidence = item.optInt("confidence", -1).takeIf { it in 0..100 },
                        reason = item.nullableString("reason")?.trim()
                    )
                )
            }
        }
    }

    private fun parseModelPayload(reply: String, source: ExpenseSource): ParsedReceiptBatch {
        val root = JSONObject(extractJsonObject(reply))
        val rootWarnings = root.optJSONArray("warnings").toStringList()
        val transactions = root.optJSONArray("transactions") ?: JSONArray()
        val entries = buildList {
            for (index in 0 until transactions.length()) {
                val item = transactions.optJSONObject(index) ?: continue
                parseEntry(item, source)?.let(::add)
            }
        }
        val period = root.optJSONObject("period")
        val totals = root.optJSONObject("declared_totals")
        return ParsedReceiptBatch(
            documentKind = root.optString("document_kind", "OTHER"),
            periodStart = period.nullableString("start"),
            periodEnd = period.nullableString("end"),
            entries = entries,
            declaredExpenseFen = totals.nullableLong("expense_minor"),
            declaredIncomeFen = totals.nullableLong("income_minor"),
            warnings = rootWarnings
        )
    }

    private fun parseEntry(item: JSONObject, source: ExpenseSource): ParsedReceiptEntry? {
        val amountFen = item.flexibleLong("amount_minor")?.takeIf { it > 0 } ?: return null
        val currency = item.optString("currency", "CNY").uppercase().ifBlank { "CNY" }
        val type = runCatching {
            TransactionType.valueOf(item.optString("transaction_type", "OTHER").uppercase())
        }.getOrDefault(TransactionType.OTHER)
        val reportedDirection = runCatching {
            TransactionDirection.valueOf(item.optString("direction", "EXPENSE").uppercase())
        }.getOrElse {
            if (type == TransactionType.REFUND) TransactionDirection.INCOME else TransactionDirection.EXPENSE
        }
        val direction = when (type) {
            TransactionType.REFUND -> TransactionDirection.INCOME
            TransactionType.PURCHASE, TransactionType.FEE -> TransactionDirection.EXPENSE
            TransactionType.TRANSFER, TransactionType.OTHER -> reportedDirection
        }
        val payment = item.optJSONObject("payment_method")
        val paymentCode = payment?.optString("code", "OTHER").orEmpty().uppercase()
        val payMethod = runCatching { PayMethod.valueOf(paymentCode) }.getOrDefault(PayMethod.OTHER)
        val paymentLabel = payment?.optString("label").orEmpty().ifBlank { payMethod.label }
        val occurredAt = item.nullableString("occurred_at")
        val parsedTime = parseTime(occurredAt)
        val uncertainties = item.optJSONArray("uncertain_fields").toStringList().toMutableList()
        if (parsedTime == null && "occurred_at" !in uncertainties) uncertainties += "occurred_at"
        val sourceRef = item.optString("source_ref")
        val requiresManualTime = parsedTime == null &&
            source in setOf(ExpenseSource.IMAGE_LLM, ExpenseSource.FILE_LLM)
        val fallbackTime = if (requiresManualTime) 0L else System.currentTimeMillis()
        val warnings = buildList {
            if (requiresManualTime) {
                add("交易时间缺失，请手动补充后再入库")
            } else if (parsedTime == null) {
                add("交易时间缺失，暂按采集时间保存")
            }
            if (direction != reportedDirection) {
                add("交易方向已按${type.label}规范为${direction.label}，请核对")
            }
            if (amountFen > 100_000_000_00L) add("金额异常偏大，请核对")
        }
        val expense = ParsedExpense(
            amountFen = amountFen,
            currency = currency,
            merchant = ParserUtils.cleanMerchant(item.optString("merchant").ifBlank { "未知对方" }),
            productName = item.optString("item").trim(),
            payMethod = payMethod,
            payMethodId = paymentCode.ifBlank { payMethod.name },
            payMethodLabel = paymentLabel,
            source = source,
            direction = direction,
            transactionType = type,
            transactionTime = parsedTime ?: fallbackTime,
            confidence = item.optInt("confidence", 60).coerceIn(0, 100),
            rawData = JSONObject()
                .put("parser", "llm")
                .put("sourceRef", sourceRef)
                .put("datePrecision", item.optString("date_precision", "UNKNOWN"))
                .toString(),
            externalTxnId = item.nullableString("external_id"),
            categoryHint = item.optString("category_hint").ifBlank { null },
            note = item.optString("note").trim()
        )
        return ParsedReceiptEntry(
            expense = expense,
            sourceReference = sourceRef,
            datePrecision = item.optString("date_precision", "UNKNOWN"),
            timeWasInferred = parsedTime == null,
            uncertainFields = uncertainties,
            warnings = warnings
        )
    }

    private fun parseTime(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        return runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching {
                LocalDateTime.parse(raw).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull()
            ?: runCatching {
                LocalDate.parse(raw).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull()
            ?: ParserUtils.extractTimeMillis(raw, 0L).takeIf { it > 0L }
    }

    private fun validate(config: ResolvedLlmConfig) {
        require(config.apiKey.isNotBlank()) { "API Key 缺失" }
        require(config.baseUrl.startsWith("https://")) { "Base URL 必须使用 HTTPS" }
        require(config.model.isNotBlank()) { "模型名称缺失" }
    }

    private fun endpoint(config: ResolvedLlmConfig): String {
        val base = config.baseUrl.trimEnd('/')
        val suffix = when (config.protocol) {
            LlmProtocol.OPENAI_RESPONSES -> "/responses"
            LlmProtocol.OPENAI_CHAT_COMPATIBLE -> "/chat/completions"
            LlmProtocol.ANTHROPIC_MESSAGES -> "/messages"
        }
        return if (base.endsWith(suffix)) base else base + suffix
    }

    private fun jpegDataUrl(bitmap: Bitmap): String =
        "data:image/jpeg;base64,${ImageCompressor.toJpegBase64(bitmap)}"

    private fun extractJsonObject(text: String): String {
        val clean = text.replace("```json", "").replace("```", "").trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        require(start >= 0 && end > start) { "模型没有返回结构化账单" }
        return clean.substring(start, end + 1)
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (index in 0 until length()) optString(index).takeIf { it.isNotBlank() }?.let(::add)
        }
    }

    private fun JSONObject?.nullableString(key: String): String? {
        if (this == null || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JSONObject?.nullableLong(key: String): Long? {
        if (this == null || isNull(key)) return null
        return flexibleLong(key)
    }

    private fun JSONObject.flexibleLong(key: String): Long? {
        val value = opt(key) ?: return null
        return when (value) {
            is Number -> value.toLong()
            is String -> value.replace(",", "").toLongOrNull()
            else -> null
        }
    }

    private class LlmRequestException(message: String) : IllegalStateException(message) {
        companion object {
            fun from(code: Int, responseBody: String, apiKey: String): LlmRequestException {
                val sanitizedBody = responseBody
                    .let { body -> if (apiKey.isBlank()) body else body.replace(apiKey, "***") }
                    .replace(Regex("sk-[A-Za-z0-9_-]+"), "***")
                val detail = runCatching {
                    val root = JSONObject(sanitizedBody)
                    root.optJSONObject("error")?.optString("message")
                        ?: root.optString("message")
                }.getOrNull().orEmpty().take(180)
                val category = when (code) {
                    401, 403 -> "鉴权失败，请检查 API Key"
                    404 -> "接口或模型不存在，请检查 Base URL 和模型名"
                    408, 504 -> "请求超时"
                    429 -> "请求过于频繁或额度不足"
                    in 500..599 -> "模型服务暂时不可用"
                    else -> "模型请求失败（HTTP $code）"
                }
                return LlmRequestException(if (detail.isBlank()) category else "$category：$detail")
            }
        }
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val MAX_TEXT_CHARS = 100_000
        const val MAX_IMAGES = 12
    }
}

/** 292 笔账单由原先 6 次请求降为 3 次；16K 输出上限为 100 笔完整纠偏保留余量。 @author liujunjie */
private const val STRUCTURED_CORRECTION_BATCH_SIZE = 100
private const val STRUCTURED_CORRECTION_MAX_TOKENS = 16_384
