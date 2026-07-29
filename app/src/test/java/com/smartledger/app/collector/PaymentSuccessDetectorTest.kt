package com.smartledger.app.collector

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 支付成功页必须有真实交易证据，营销弹窗不可触发自动记账。 @author liujunjie */
class PaymentSuccessDetectorTest {

    @Test
    fun `accepts payment result with amount and transaction detail`() {
        val text = "支付成功 ￥28.60 支付方式 微信零钱 完成"

        assertTrue(PaymentSuccessDetector.isPaymentSuccessPage(text))
    }

    @Test
    fun `rejects promotional popup even when it mentions successful payment`() {
        val text = "支付成功后可参与抽奖，立即领取20元优惠券"

        assertFalse(PaymentSuccessDetector.isPaymentSuccessPage(text))
    }

    @Test
    fun `rejects generic success copy without transaction detail`() {
        val text = "付款成功即享10元新人福利"

        assertFalse(PaymentSuccessDetector.isPaymentSuccessPage(text))
    }

    @Test
    fun `rejects amount and completion copy without success state`() {
        val text = "订单金额￥88.00 完成任务即可领券"

        assertFalse(PaymentSuccessDetector.isPaymentSuccessPage(text))
    }
}
