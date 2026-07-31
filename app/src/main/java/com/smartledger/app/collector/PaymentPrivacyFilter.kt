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

    private val ADVERTISEMENT_KEYWORDS = listOf(
        "立即领取", "点击领取", "免费领取", "新人专享", "开通会员",
        "邀请好友", "限时抢", "抽奖", "砍价", "领券", "去逛逛",
        "下单立减", "红包雨", "广告", "推广", "立即购买", "到手价",
        "低至", "元起", "好物", "省钱攻略", "超省攻略"
    )

    private val ADVERTISEMENT_PATTERNS = listOf(
        Regex("""满\s*\d+(?:\.\d+)?\s*元?\s*减\s*\d+"""),
        Regex("""(?:最高|可领|瓜分)\s*[¥￥]?\s*\d+(?:\.\d+)?\s*元""")
    )

    private val HARD_DROP = listOf(
        "验证码", "校验码", "动态码", "口令", "OTP",
        "登录成功", "登录提醒", "异常登录", "新设备登录",
        "快递", "已发货", "派送", "签收", "取件码",
        "会议", "日程", "闹钟", "天气",
        "点赞", "评论", "关注了你", "直播",
        "验证您的身份", "密码重置", "找回密码",
        "疫苗", "核酸", "健康码"
    )

    private val TRANSACTION_HINTS = listOf(
        "支付", "付款", "收款", "转账", "到账", "入账", "扣款", "支出", "消费",
        "退款", "还款", "充值", "提现", "刷卡", "代付", "交易成功", "交易完成"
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
        if (isLikelyAdvertisement(t)) return false
        if (HARD_DROP.any { t.contains(it, ignoreCase = true) } &&
            TRANSACTION_HINTS.none { t.contains(it, ignoreCase = true) }
        ) {
            return false
        }
        if (HARD_DROP.any { t.contains(it) } && !hasAmountHint(t) &&
            !t.contains("支付") && !t.contains("转账") && !t.contains("到账")
        ) {
            return false
        }
        // 金额、币种、余额或“账单”本身都不是动账证据，营销通知最常利用这些词误触发。
        return TRANSACTION_HINTS.any { t.contains(it, ignoreCase = true) }
    }

    /**
     * 强营销文案不是实际动账；在原始数据落库和模型解析前直接过滤。
     *
     * @author liujunjie
     */
    fun isLikelyAdvertisement(text: String): Boolean {
        return ADVERTISEMENT_KEYWORDS.any { text.contains(it, ignoreCase = true) } ||
            ADVERTISEMENT_PATTERNS.any { it.containsMatchIn(text) }
    }

    private fun hasAmountHint(text: String): Boolean {
        return text.contains('元') || text.contains('¥') || text.contains('￥') ||
            Regex("""\d+(\.\d{1,2})?""").containsMatchIn(text)
    }
}
