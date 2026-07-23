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

    /** 金额出现标志，降低误触发 */
    private val AMOUNT_HINTS = listOf(
        "元", "¥", "￥", "＄", "$", "金额", "实付", "实收", "收款金额", "付款金额"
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
        if (text.isBlank()) return false
        val hasSuccess = SUCCESS_KEYWORDS.any { text.contains(it, ignoreCase = true) }
        if (!hasSuccess) return false
        return AMOUNT_HINTS.any { text.contains(it) }
    }
}
