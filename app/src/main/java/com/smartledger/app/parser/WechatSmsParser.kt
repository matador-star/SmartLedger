package com.smartledger.app.parser

import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:微信支付短信解析器
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增解析器
 */
@Singleton
class WechatSmsParser @Inject constructor() : SmsParser {

    /**
     * 方法描述:判断是否支持该发送方
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 java.lang.Boolean
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    override fun supports(sender: String, body: String): Boolean {
        return body.contains("微信") || body.contains("微信支付")
    }

    /**
     * 方法描述:解析微信短信为消费数据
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
    override fun parse(input: SmsParseInput): ParsedExpense? {
        val body = input.body
        if (!listOf("支付", "消费", "收款", "到账", "入账", "转账", "红包").any { body.contains(it) }) {
            return null
        }
        val amountFen = ParserUtils.extractAmountFen(body) ?: return null
        val merchant = Regex("""向(.+?)支付""").find(body)?.groupValues?.getOrNull(1)
            ?: Regex("""(.+?)微信支付""").find(body)?.groupValues?.getOrNull(1)
            ?: Regex("""来自[:：]\s*(.+)""").find(body)?.groupValues?.getOrNull(1)
            ?: "微信支付"
        return ParsedExpense(
            amountFen = amountFen,
            merchant = ParserUtils.cleanMerchant(merchant),
            payMethod = PayMethod.WECHAT,
            source = ExpenseSource.SMS,
            direction = DirectionDetector.detect(body),
            transactionTime = ParserUtils.extractTimeMillis(body, input.receivedAt),
            confidence = 82,
            rawData = body,
            externalTxnId = null,
            categoryHint = null
        )
    }
}
