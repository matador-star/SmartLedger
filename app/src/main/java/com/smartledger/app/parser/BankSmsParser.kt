package com.smartledger.app.parser

import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:银行短信通用解析器（工行/建行/农行/中行/招行模板）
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
class BankSmsParser @Inject constructor() : SmsParser {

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
        val bankHint = BANK_SENDERS.any { sender.contains(it, ignoreCase = true) }
        val bankBody = body.contains("银行") || body.contains("借记卡") || body.contains("信用卡")
        return bankHint || bankBody
    }

    /**
     * 方法描述:解析银行短信为消费数据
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
        val moneyHit = listOf(
            "消费", "支出", "扣款", "支付", "交易", "转出", "代扣", "还款", "付款", "成功",
            "入账", "转入", "收款", "到账", "存入"
        ).any { body.contains(it) }
        if (!moneyHit) return null
        val money = ParserUtils.extractMoney(body)
        val amountFen = money?.amountMinor ?: ParserUtils.extractAmountFen(body) ?: return null
        val direction = DirectionDetector.detect(body)
        val merchant = Regex("""在(.+?)(?:消费|支付|交易)""").find(body)?.groupValues?.getOrNull(1)
            ?: Regex("""(?:向|给)(.+?)(?:支付|转账|付款)""").find(body)?.groupValues?.getOrNull(1)
            ?: Regex("""(?:来自|付款方|转账人)[:：]\s*(.+)""").find(body)?.groupValues?.getOrNull(1)
            ?: Regex("""商户[:：]\s*(.+)""").find(body)?.groupValues?.getOrNull(1)
            ?: if (direction == TransactionDirection.INCOME) "银行入账" else "银行消费"
        val payMethod = if (body.contains("信用卡")) PayMethod.CREDIT_CARD else PayMethod.BANK_CARD
        val cardTail = Regex("""尾号(\d{4})""").find(body)?.groupValues?.get(1)
        val txnId = cardTail?.let {
            "bank_${it}_${input.receivedAt / 60_000}_${money?.currency ?: "CNY"}_$amountFen"
        }
        return ParsedExpense(
            amountFen = amountFen,
            currency = money?.currency ?: "CNY",
            merchant = ParserUtils.cleanMerchant(merchant),
            payMethod = payMethod,
            source = ExpenseSource.SMS,
            direction = direction,
            transactionTime = ParserUtils.extractTimeMillis(body, input.receivedAt),
            confidence = 80,
            rawData = body,
            externalTxnId = txnId,
            categoryHint = null
        )
    }

    companion object {
        private val BANK_SENDERS = listOf(
            "95588", "95533", "95599", "95566", "95555", "95559", "95528",
            "106", "银行"
        )
    }
}
