package com.smartledger.app.llm

import android.graphics.Bitmap
import com.smartledger.app.media.ImageCompressor
import com.smartledger.app.parser.DirectionDetector
import com.smartledger.app.parser.ParserUtils
import com.smartledger.app.privacy.PayloadCrypto
import com.smartledger.app.stats.SpendAnalysis
import com.smartledger.core.common.money.MoneyUtils
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:大模型账单解析与消费分析（脱敏编码传输、多条/null、压缩识图）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.4.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.0      新增客户端
 * 2026/7/22    liujunjie   v1.3.0      多条结构化
 * 2026/7/22    liujunjie   v1.4.0      传输编码加密 + 统计分析
 */
@Singleton
class LlmReceiptClient @Inject constructor(
    private val payloadCrypto: PayloadCrypto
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
        val list = parseTransactions(config, ocrText, bitmap, ExpenseSource.IMAGE_LLM)
            ?: error("未识别到支付信息")
        return list.firstOrNull() ?: error("未识别到支付信息")
    }

    /**
     * 方法描述:结构化解析支付信息；无支付返回 null；支持多条
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     * 2026/7/22    liujunjie   v1.4.0      脱敏后 Base64 编码传输
     */
    fun parseTransactions(
        config: ResolvedLlmConfig,
        text: String,
        bitmap: Bitmap?,
        source: ExpenseSource
    ): List<ParsedExpense>? {
        require(config.apiKey.isNotBlank()) { "请先配置 API Key" }
        require(config.baseUrl.isNotBlank()) { "请先配置 Base URL" }
        require(config.model.isNotBlank()) { "请先配置 Model" }

        val encoded = payloadCrypto.protectForLlm(text)
        val useVision = config.visionEnabled && bitmap != null
        val content = JSONArray().apply {
            put(JSONObject().put("type", "text").put("text", buildParsePrompt(encoded, useVision)))
            if (useVision) {
                val b64 = ImageCompressor.toJpegBase64(bitmap!!)
                put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64"))
                )
            }
        }
        val reply = chat(config, content)
        return parseModelPayload(reply, source)
    }

    /**
     * 方法描述:用大模型对区间消费分析结果做自然语言总结
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.String
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      新增方法
     */
    fun summarizeSpend(config: ResolvedLlmConfig, analysis: SpendAnalysis): String {
        require(config.apiKey.isNotBlank()) { "请先配置 API Key" }
        val brief = buildString {
            append("支出").append(MoneyUtils.formatYuan(analysis.expenseFen))
            append("（").append(analysis.expenseCount).append("笔），")
            append("收入").append(MoneyUtils.formatYuan(analysis.incomeFen))
            append("（").append(analysis.incomeCount).append("笔）。")
            append("习惯：").append(analysis.habitSummary)
            append(" 商户Top：")
            analysis.topMerchants.take(3).forEach {
                append(it.name).append(MoneyUtils.formatYuan(it.amountFen)).append("；")
            }
            append(" 商品Top：")
            analysis.topProducts.take(3).forEach {
                append(it.name).append(MoneyUtils.formatYuan(it.amountFen)).append("；")
            }
            append(" 时段：")
            analysis.hourBuckets.filter { it.amountFen > 0 }.forEach {
                append(it.name).append(MoneyUtils.formatYuan(it.amountFen)).append("；")
            }
            append(" 层次：")
            analysis.amountTiers.forEach {
                append(it.name).append(it.count).append("笔；")
            }
        }
        val encoded = payloadCrypto.protectForLlm(brief)
        val content = JSONArray().put(
            JSONObject().put("type", "text").put(
                "text",
                """
                |你是个人理财分析师。下列 Base64 文本为脱敏后的消费统计摘要，请先解码。
                |用中文输出 4-6 句分析：消费结构、高峰时段、大额风险、可节省建议。不要 markdown。
                |payload_b64:
                |$encoded
                """.trimMargin()
            )
        )
        return chat(config, content).trim()
    }

    private fun chat(config: ResolvedLlmConfig, content: JSONArray): String {
        val body = JSONObject()
            .put("model", config.model)
            .put(
                "messages",
                JSONArray().put(JSONObject().put("role", "user").put("content", content))
            )
            .put("temperature", 0.2)
            .toString()
        val request = Request.Builder()
            .url("${config.baseUrl.trimEnd('/')}/chat/completions")
            .addHeader("Authorization", "Bearer ${config.apiKey}")
            .addHeader("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("大模型请求失败 ${resp.code}: ${raw.take(400)}")
            return JSONObject(raw)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
        }
    }

    private fun buildParsePrompt(encodedPayload: String, withImage: Boolean): String {
        val imgHint = if (withImage) "若有图片请结合图片；" else ""
        return """
            |你是个人记账助手。$imgHint
            |下方 payload_b64 是脱敏后的支付相关文本（UTF-8 Base64），请先解码再解析。
            |只输出一个 JSON 对象，不要 markdown：
            |{"transactions":[{"amount_yuan":number,"direction":"EXPENSE"|"INCOME","merchant":string,"product":string,"pay_method":"WECHAT"|"ALIPAY"|"HUABEI"|"BANK_CARD"|"CASH"|"OTHER","time":"yyyy-MM-dd HH:mm或空","note":string,"confidence":0-100}]}
            |规则：
            |1. 可多条；图文可能含多笔。
            |2. 无任何支付/收款信息时输出 {"transactions":null}
            |3. 用户付钱=EXPENSE；收款/到账/退款=INCOME
            |4. product 为商品/服务，没有则 ""
            |5. 忽略验证码、快递、登录等非交易内容
            |payload_b64:
            |$encodedPayload
        """.trimMargin()
    }

    private fun parseModelPayload(reply: String, source: ExpenseSource): List<ParsedExpense>? {
        val jsonText = reply
            .replace("```json", "")
            .replace("```", "")
            .trim()
            .let { t ->
                val start = t.indexOf('{')
                val end = t.lastIndexOf('}')
                if (start >= 0 && end > start) t.substring(start, end + 1) else t
            }
        val root = JSONObject(jsonText)
        if (root.isNull("transactions")) return null
        val arr = root.optJSONArray("transactions") ?: return null
        if (arr.length() == 0) return null
        val out = mutableListOf<ParsedExpense>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            toParsed(obj, source, reply)?.let { out.add(it) }
        }
        return out.ifEmpty { null }
    }

    private fun toParsed(obj: JSONObject, source: ExpenseSource, reply: String): ParsedExpense? {
        val yuan = obj.optDouble("amount_yuan", Double.NaN)
        val amountFen = when {
            !yuan.isNaN() && yuan > 0 -> (yuan * 100).toLong()
            else -> return null
        }
        val dirRaw = obj.optString("direction", "EXPENSE").uppercase()
        val direction = when {
            dirRaw.contains("INCOME") -> TransactionDirection.INCOME
            else -> DirectionDetector.detect(reply)
        }
        val pay = runCatching {
            PayMethod.valueOf(obj.optString("pay_method", "OTHER").uppercase())
        }.getOrDefault(PayMethod.OTHER)
        return ParsedExpense(
            amountFen = amountFen,
            merchant = ParserUtils.cleanMerchant(obj.optString("merchant").ifBlank { "未知对方" }),
            productName = obj.optString("product").trim(),
            payMethod = pay,
            source = source,
            direction = direction,
            transactionTime = ParserUtils.extractTimeMillis(obj.optString("time").ifBlank { reply }),
            confidence = obj.optInt("confidence", 80).coerceIn(0, 100),
            rawData = "llm:$reply",
            note = obj.optString("note")
        )
    }
}
