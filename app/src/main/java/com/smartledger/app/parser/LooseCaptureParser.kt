package com.smartledger.app.parser

import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:宽松兜底解析器——只要抽出金额就记账（宁多勿漏）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/21
 * @version: v1.0.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/21    liujunjie   v1.0.1      新增解析器
 */
@Singleton
class LooseCaptureParser @Inject constructor() {

    private val moneyKeywords = listOf(
        "消费", "支出", "扣款", "支付", "付款", "交易", "转出", "代扣",
        "还款", "成功", "已付", "收款", "入账", "扣收", "结算", "账单",
        "元", "¥", "￥", "人民币", "RMB"
    )

    /**
     * 方法描述:从通知文本宽松解析（有金额即入库）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/21    liujunjie   v1.0.1      新增方法
     */
    fun parseNotification(input: NotificationParseInput): ParsedExpense? {
        val combined = listOf(input.title, input.text, input.bigText).joinToString("\n")
        if (combined.isBlank()) return null
        val money = ParserUtils.extractMoney(combined)
        val amountFen = money?.amountMinor ?: ParserUtils.extractAmountFen(combined) ?: return null
        if (amountFen <= 0) return null
        val payMethod = guessPayMethod(input.packageName, combined)
        val merchant = guessMerchant(combined, input.title)
        return ParsedExpense(
            amountFen = amountFen,
            currency = money?.currency ?: "CNY",
            merchant = merchant,
            payMethod = payMethod,
            source = ExpenseSource.NOTIFICATION,
            direction = DirectionDetector.detect(combined),
            transactionTime = ParserUtils.extractTimeMillis(combined, input.postedAt),
            confidence = 55,
            rawData = combined,
            externalTxnId = null,
            categoryHint = null
        )
    }

    /**
     * 方法描述:从短信文本宽松解析（有金额即入库）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/21    liujunjie   v1.0.1      新增方法
     */
    fun parseSms(input: SmsParseInput): ParsedExpense? {
        val body = input.body
        if (body.isBlank()) return null
        val money = ParserUtils.extractMoney(body)
        val amountFen = money?.amountMinor ?: ParserUtils.extractAmountFen(body) ?: return null
        if (amountFen <= 0) return null
        // 验证码类尽量跳过：短短信且含验证码关键字、无扣款语义
        val isOtp = (body.contains("验证码") || body.contains("校验码")) &&
            !moneyKeywords.any { body.contains(it) && it != "元" && it != "¥" && it != "￥" }
        if (isOtp) return null
        val payMethod = when {
            body.contains("微信") -> PayMethod.WECHAT
            body.contains("支付宝") || body.contains("花呗") -> {
                if (body.contains("花呗")) PayMethod.HUABEI else PayMethod.ALIPAY
            }
            body.contains("信用卡") -> PayMethod.CREDIT_CARD
            else -> PayMethod.BANK_CARD
        }
        val merchant = Regex("""(?:在|向|商户[:：]|收款方[:：])(.+?)(?:消费|支付|付款|交易|扣款)""")
            .find(body)?.groupValues?.getOrNull(1)
            ?: input.sender.ifBlank { "短信消费" }
        return ParsedExpense(
            amountFen = amountFen,
            currency = money?.currency ?: "CNY",
            merchant = ParserUtils.cleanMerchant(merchant),
            payMethod = payMethod,
            source = ExpenseSource.SMS,
            direction = DirectionDetector.detect(body),
            transactionTime = ParserUtils.extractTimeMillis(body, input.receivedAt),
            confidence = 50,
            rawData = body,
            externalTxnId = null,
            categoryHint = null
        )
    }

    private fun guessPayMethod(packageName: String, text: String): PayMethod {
        return when {
            packageName.contains("tencent.mm") || text.contains("微信") -> PayMethod.WECHAT
            packageName.contains("Alipay") || text.contains("支付宝") -> PayMethod.ALIPAY
            text.contains("花呗") -> PayMethod.HUABEI
            text.contains("信用卡") -> PayMethod.CREDIT_CARD
            else -> PayMethod.OTHER
        }
    }

    private fun guessMerchant(combined: String, title: String): String {
        val patterns = listOf(
            Regex("""向(.+?)付款"""),
            Regex("""付款给(.+?)"""),
            Regex("""商户[:：]\s*(.+)"""),
            Regex("""收款方[:：]\s*(.+)"""),
            Regex("""在(.+?)(?:消费|支付|付款)""")
        )
        for (p in patterns) {
            p.find(combined)?.groupValues?.getOrNull(1)?.let {
                return ParserUtils.cleanMerchant(it)
            }
        }
        val fromTitle = title.trim()
        if (fromTitle.isNotBlank() && !fromTitle.contains("微信") && !fromTitle.contains("支付")) {
            return ParserUtils.cleanMerchant(fromTitle)
        }
        return "未知商户"
    }
}
