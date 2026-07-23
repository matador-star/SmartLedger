package com.smartledger.app.collector

/**
 * 方法描述:采集隐私预过滤——丢掉明显非支付信息，减少隐私泄露与误记
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.3.0      新增过滤器
 */
object PaymentPrivacyFilter {

    private val HARD_DROP = listOf(
        "验证码", "校验码", "动态码", "口令", "OTP",
        "登录成功", "登录提醒", "异常登录", "新设备登录",
        "快递", "已发货", "派送", "签收", "取件码",
        "会议", "日程", "闹钟", "天气",
        "点赞", "评论", "关注了你", "直播",
        "验证您的身份", "密码重置", "找回密码",
        "疫苗", "核酸", "健康码"
    )

    private val PAYMENT_HINTS = listOf(
        "支付", "付款", "收款", "转账", "到账", "入账", "扣款", "支出", "消费",
        "退款", "还款", "充值", "提现", "红包", "余额", "账单",
        "元", "¥", "￥", "金额", "成功支付", "交易", "刷卡", "代付",
        "微信零钱", "支付宝", "云闪付", "花呗", "信用卡", "借记卡"
    )

    /**
     * 方法描述:判断文本是否可能含支付/动账信息；明显无关则丢弃
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.Boolean
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun looksLikePayment(text: String): Boolean {
        val t = text.trim()
        if (t.length < 4) return false
        if (HARD_DROP.any { t.contains(it, ignoreCase = true) } &&
            PAYMENT_HINTS.none { t.contains(it, ignoreCase = true) }
        ) {
            return false
        }
        if (HARD_DROP.any { t.contains(it) } && !hasAmountHint(t) &&
            !t.contains("支付") && !t.contains("转账") && !t.contains("到账")
        ) {
            return false
        }
        return PAYMENT_HINTS.any { t.contains(it, ignoreCase = true) }
    }

    private fun hasAmountHint(text: String): Boolean {
        return text.contains('元') || text.contains('¥') || text.contains('￥') ||
            Regex("""\d+(\.\d{1,2})?""").containsMatchIn(text)
    }
}
