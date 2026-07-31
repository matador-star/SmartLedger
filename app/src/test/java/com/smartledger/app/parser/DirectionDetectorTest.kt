package com.smartledger.app.parser

import com.smartledger.core.model.TransactionDirection
import kotlin.test.Test
import kotlin.test.assertEquals

/** 覆盖付款文案中夹带“到账/入账”等弱收入词时的方向判定。 @author liujunjie */
class DirectionDetectorTest {

    @Test
    fun `explicit payment remains expense when receipt words are also present`() {
        assertEquals(
            TransactionDirection.EXPENSE,
            DirectionDetector.detect("向呼啦啦搬家付款成功100元，账单已入账")
        )
        assertEquals(
            TransactionDirection.EXPENSE,
            DirectionDetector.detect("微信支付成功，收款方某某商户，金额35元")
        )
    }

    @Test
    fun `explicit incoming transfer remains income`() {
        assertEquals(
            TransactionDirection.INCOME,
            DirectionDetector.detect("招商银行：工资到账100.00元")
        )
        assertEquals(
            TransactionDirection.INCOME,
            DirectionDetector.detect("张三向你付款100元")
        )
    }
}
