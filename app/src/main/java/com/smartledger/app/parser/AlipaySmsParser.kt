package com.smartledger.app.parser

import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:支付宝短信解析器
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
class AlipaySmsParser @Inject constructor() : SmsParser {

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
        return body.contains("支付宝") || sender.contains("alipay", ignoreCase = true)
    }

    /**
     * 方法描述:解析支付宝短信为消费数据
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
        if (!listOf("支付", "消费", "收款", "到账", "入账", "转账").any { body.contains(it) }) {
            return null
        }
        val amountFen = ParserUtils.extractAmountFen(body) ?: return null
        val merchant = Regex("""您(.+?)支付""").find(body)?.groupValues?.getOrNull(1)
            ?: Regex("""向(.+?)付款""").find(body)?.groupValues?.getOrNull(1)
            ?: Regex("""来自[:：]\s*(.+)""").find(body)?.groupValues?.getOrNull(1)
            ?: "支付宝"
        val payMethod = if (body.contains("花呗")) PayMethod.HUABEI else PayMethod.ALIPAY
        return ParsedExpense(
            amountFen = amountFen,
            merchant = ParserUtils.cleanMerchant(merchant),
            payMethod = payMethod,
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
