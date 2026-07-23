package com.smartledger.app.parser

import com.smartledger.core.model.ParsedExpense
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:解析器注册表（专用解析 + 宽松兜底，宁多勿漏）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/21
 * @version: v1.0.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增注册表
 * 2026/7/21    liujunjie   v1.0.1      增加宽松兜底
 */
@Singleton
class ParserRegistry @Inject constructor(
    private val wechatNotificationParser: WechatNotificationParser,
    private val alipayNotificationParser: AlipayNotificationParser,
    private val platformNotificationParser: PlatformNotificationParser,
    private val bankSmsParser: BankSmsParser,
    private val alipaySmsParser: AlipaySmsParser,
    private val wechatSmsParser: WechatSmsParser,
    private val looseCaptureParser: LooseCaptureParser
) {

    /**
     * 方法描述:解析通知内容（专用失败后走宽松兜底）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     * 2026/7/21    liujunjie   v1.0.1      增加兜底
     */
    fun parseNotification(input: NotificationParseInput): ParsedExpense? {
        val parsers = listOf(
            wechatNotificationParser,
            alipayNotificationParser,
            platformNotificationParser
        )
        for (parser in parsers) {
            if (parser.supports(input.packageName)) {
                parser.parse(input)?.let { return it }
            }
        }
        return looseCaptureParser.parseNotification(input)
    }

    /**
     * 方法描述:解析短信内容（专用失败后走宽松兜底）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     * 2026/7/21    liujunjie   v1.0.1      增加兜底
     */
    fun parseSms(input: SmsParseInput): ParsedExpense? {
        val parsers = listOf(bankSmsParser, alipaySmsParser, wechatSmsParser)
        for (parser in parsers) {
            if (parser.supports(input.sender, input.body)) {
                parser.parse(input)?.let { return it }
            }
        }
        return looseCaptureParser.parseSms(input)
    }

    /**
     * 方法描述:解析无障碍采集文本
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun parseAccessibility(packageName: String, text: String): ParsedExpense? {
        val input = NotificationParseInput(
            packageName = packageName,
            notificationKey = "",
            title = "",
            text = text,
            bigText = text,
            postedAt = System.currentTimeMillis()
        )
        return parseNotification(input)?.copy(
            source = com.smartledger.core.model.ExpenseSource.ACCESSIBILITY,
            confidence = 70
        )
    }
}
