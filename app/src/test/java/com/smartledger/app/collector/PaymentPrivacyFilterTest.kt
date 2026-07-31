package com.smartledger.app.collector

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 采集入口只接收动账信息，优惠券和拉新促销应在解析前丢弃。 @author liujunjie */
class PaymentPrivacyFilterTest {

    @Test
    fun `accepts confirmed transaction message`() {
        assertTrue(PaymentPrivacyFilter.looksLikePayment("您尾号1234账户消费人民币28.60元"))
    }

    @Test
    fun `rejects coupon notification with currency amount`() {
        assertFalse(PaymentPrivacyFilter.looksLikePayment("新人专享，立即领取20元支付优惠券"))
    }

    @Test
    fun `rejects threshold discount promotion`() {
        assertFalse(PaymentPrivacyFilter.looksLikePayment("本周支付满100元减20，限时活动"))
    }

    @Test
    fun `rejects price only shopping promotions seen on device`() {
        assertFalse(PaymentPrivacyFilter.looksLikePayment("超多好物，低至1元！"))
        assertFalse(PaymentPrivacyFilter.looksLikePayment("中医酸梅汤减脂版每天2.78元起！"))
        assertFalse(PaymentPrivacyFilter.looksLikePayment("配镜节超省攻略来了，1元体验"))
    }

    @Test
    fun `rejects amount without transaction action`() {
        assertFalse(PaymentPrivacyFilter.looksLikePayment("养老金调整20元，点击查看详情"))
        assertFalse(PaymentPrivacyFilter.looksLikePayment("工资分配方案10870元"))
    }
}
