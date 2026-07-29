package com.smartledger.app.collector

/**
 * 方法描述:根据页面文案判断是否为支付/收款成功页
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.1      新增检测器，覆盖多端成功文案
 */
object PaymentSuccessDetector {

    /** 成功态关键词（含出账/入账常见结果页） */
    private val SUCCESS_KEYWORDS = listOf(
        "支付成功",
        "付款成功",
        "交易成功",
        "收款成功",
        "转账成功",
        "充值成功",
        "缴费成功",
        "购买成功",
        "还款成功",
        "支付完成",
        "付款完成",
        "交易完成",
        "已支付",
        "已付款",
        "已收款",
        "收款到账",
        "到账成功",
        "转账到账",
        "支付成功页",
        "付款成功页",
        "Payment successful",
        "Paid successfully"
    )

    /** 明确的交易详情字段；广告通常只有营销金额，没有这些交易凭证。 */
    private val TRANSACTION_DETAILS = listOf(
        "支付方式", "付款方式", "交易单号", "订单号", "商户", "收款方",
        "付款给", "交易时间", "返回商家", "查看账单"
    )

    /** 必须是带币种或交易字段的金额，不能只凭页面上任意数字。 */
    private val TRANSACTION_AMOUNT = Regex(
        """(?:(?:[¥￥$＄€£₩]|USD|JPY|EUR|GBP|HKD|AUD|CAD|KRW|SGD|THB|人民币|美元|日元|欧元|英镑|港币|澳元|加元|韩元|新加坡元|泰铢)\s*\d{1,9}(?:,\d{3})*(?:\.\d{1,4})?|\d{1,9}(?:,\d{3})*(?:\.\d{1,4})?\s*(?:元|美元|日元|欧元|英镑|港币|澳元|加元|韩元|新加坡元|泰铢)|(?:实付|实收|支付金额|付款金额|收款金额|交易金额|订单金额)[:：]?\s*[¥￥$＄€£₩]?\s*\d{1,9}(?:\.\d{1,4})?)""",
        RegexOption.IGNORE_CASE
    )

    /**
     * 方法描述:判断采集到的界面文字是否像支付成功页
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.Boolean
     * @version: v1.2.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.2.1      新增方法
     */
    fun isPaymentSuccessPage(text: String): Boolean {
        val normalized = text.replace(Regex("\\s+"), " ").trim()
        if (normalized.isBlank()) return false
        if (PaymentPrivacyFilter.isLikelyAdvertisement(normalized)) return false
        val hasSuccess = SUCCESS_KEYWORDS.any { normalized.contains(it, ignoreCase = true) }
        if (!hasSuccess) return false
        if (!TRANSACTION_AMOUNT.containsMatchIn(normalized)) return false
        return TRANSACTION_DETAILS.any { normalized.contains(it, ignoreCase = true) }
    }
}
