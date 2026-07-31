package com.smartledger.app.collector

import com.smartledger.app.llm.LlmReceiptClient
import com.smartledger.app.currency.ExchangeRateProvider
import com.smartledger.app.llm.LlmSettings
import com.smartledger.app.parser.NotificationParseInput
import com.smartledger.app.parser.ParserRegistry
import com.smartledger.app.parser.SmsParseInput
import com.smartledger.app.privacy.PayloadCrypto
import com.smartledger.app.settings.ParseStrategy
import com.smartledger.app.settings.ParseStrategySettings
import com.smartledger.core.database.ExpenseRepository
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:消费采集入库流水线（隐私过滤 → 加密落库 → 大模型/规则解析）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.4.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增流水线
 * 2026/7/22    liujunjie   v1.4.0      原始样本 AES 加密落库
 */
@Singleton
class ExpenseIngestPipeline @Inject constructor(
    private val parserRegistry: ParserRegistry,
    private val expenseRepository: ExpenseRepository,
    private val parseStrategySettings: ParseStrategySettings,
    private val llmSettings: LlmSettings,
    private val llmReceiptClient: LlmReceiptClient,
    private val payloadCrypto: PayloadCrypto,
    private val transactionCorrelationCoordinator: TransactionCorrelationCoordinator,
    private val exchangeRateProvider: ExchangeRateProvider
) {

    /**
     * 方法描述:处理通知采集数据
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     * 2026/7/21    liujunjie   v1.0.1      始终落原始样本
     * 2026/7/22    liujunjie   v1.3.0      隐私过滤与策略解析
     */
    suspend fun ingestNotification(input: NotificationParseInput) {
        val combined = listOf(input.title, input.text, input.bigText).joinToString("\n")
        if (!PaymentPrivacyFilter.looksLikePayment(combined)) return
        val payload =
            """{"channel":"NOTIFICATION","pkg":"${input.packageName}","title":${jsonStr(input.title)},"text":${jsonStr(input.text)},"bigText":${jsonStr(input.bigText)}}"""
        val rawId = expenseRepository.saveRawCapture(
            "NOTIFICATION",
            payloadCrypto.encryptAtRest(payload)
        )
        val parsedList = resolveParsed(
            text = combined,
            source = ExpenseSource.NOTIFICATION,
            ruleFallback = {
                if (CollectorPackages.isSmsApp(input.packageName)) {
                    parserRegistry.parseSms(
                        SmsParseInput(
                            sender = input.title,
                            body = combined,
                            receivedAt = input.postedAt
                        )
                    ) ?: parserRegistry.parseNotification(input)
                } else {
                    parserRegistry.parseNotification(input)
                }?.let { listOf(it) }
            }
        )
        parsedList?.forEach { candidate ->
            val it = exchangeRateProvider.enrich(candidate)
            transactionCorrelationCoordinator.submit(
                parsed = it,
                rawId = rawId,
                packageName = if (CollectorPackages.isSmsApp(input.packageName)) {
                    CollectorPackages.correlationGroup(input.title)
                } else {
                    CollectorPackages.correlationGroup(input.packageName)
                },
                sourceKey = input.notificationKey.ifBlank { "notification:${combined.hashCode()}" }
            )
        }
    }

    /**
     * 方法描述:处理短信采集数据
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     * 2026/7/21    liujunjie   v1.0.1      始终落原始样本
     * 2026/7/22    liujunjie   v1.3.0      隐私过滤与策略解析
     */
    suspend fun ingestSms(input: SmsParseInput) {
        if (!PaymentPrivacyFilter.looksLikePayment(input.body)) return
        val payload =
            """{"channel":"SMS","sender":${jsonStr(input.sender)},"body":${jsonStr(input.body)}}"""
        val rawId = expenseRepository.saveRawCapture(
            "SMS",
            payloadCrypto.encryptAtRest(payload)
        )
        val parsedList = resolveParsed(
            text = "${input.sender}\n${input.body}",
            source = ExpenseSource.SMS,
            ruleFallback = { parserRegistry.parseSms(input)?.let { listOf(it) } }
        )
        parsedList?.forEach { candidate ->
            val parsed = exchangeRateProvider.enrich(candidate)
            transactionCorrelationCoordinator.submit(
                parsed = parsed,
                rawId = rawId,
                packageName = CollectorPackages.correlationGroup(input.sender),
                sourceKey = "sms:${input.sender}:${input.body.hashCode()}"
            )
        }
    }

    /**
     * 方法描述:处理无障碍采集数据
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     * 2026/7/21    liujunjie   v1.0.1      始终落原始样本
     * 2026/7/22    liujunjie   v1.3.0      策略解析
     */
    suspend fun ingestAccessibility(packageName: String, text: String) {
        if (!PaymentPrivacyFilter.looksLikePayment(text)) return
        val payload =
            """{"channel":"ACCESSIBILITY","pkg":${jsonStr(packageName)},"text":${jsonStr(text)}}"""
        val rawId = expenseRepository.saveRawCapture(
            "ACCESSIBILITY",
            payloadCrypto.encryptAtRest(payload)
        )
        val parsedList = resolveParsed(
            text = text,
            source = ExpenseSource.ACCESSIBILITY,
            ruleFallback = {
                parserRegistry.parseAccessibility(packageName, text)?.let { listOf(it) }
            }
        )
        parsedList?.forEach { candidate ->
            val it = exchangeRateProvider.enrich(candidate)
            transactionCorrelationCoordinator.submit(
                parsed = it,
                rawId = rawId,
                packageName = CollectorPackages.correlationGroup(packageName),
                sourceKey = "accessibility:${text.replace(Regex("\\s+"), " ").hashCode()}"
            )
        }
    }

    /**
     * 方法描述:直接入库已解析消费
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 java.lang.String
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    suspend fun ingestParsed(parsed: ParsedExpense): String {
        return expenseRepository.ingestParsedExpense(parsed)
    }

    private fun resolveParsed(
        text: String,
        source: ExpenseSource,
        ruleFallback: () -> List<ParsedExpense>?
    ): List<ParsedExpense>? {
        val preferLlm = parseStrategySettings.preferred == ParseStrategy.LLM
        val config = llmSettings.resolve()
        val llmReady = config.apiKey.isNotBlank() &&
            config.baseUrl.isNotBlank() &&
            config.model.isNotBlank()
        val parsed = if (preferLlm && llmReady) {
            runCatching {
                llmReceiptClient.parseTransactions(config, text, null, source)
            }.getOrElse { ruleFallback() }
        } else {
            ruleFallback()
        }
        // 模型输出仍是不可信输入；营销短语不能因为被模型结构化后绕过采集前过滤。
        return parsed?.filterNot { candidate ->
            PaymentPrivacyFilter.isLikelyAdvertisement(
                listOf(candidate.merchant, candidate.productName, candidate.note)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
            )
        }?.takeIf { it.isNotEmpty() }
    }

    private fun jsonStr(value: String): String {
        return "\"" + value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "") + "\""
    }
}
