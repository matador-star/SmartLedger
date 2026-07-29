package com.smartledger.app.parser

import com.smartledger.core.common.money.CurrencyUtils
import kotlin.test.Test
import kotlin.test.assertEquals

/** 境外交易必须保留原币单位，并按币种小数位换算。 @author liujunjie */
class CurrencyParsingTest {

    @Test
    fun `parses Japanese yen without multiplying by one hundred`() {
        val money = ParserUtils.extractMoney("招商银行信用卡境外消费日元2,860")

        assertEquals("JPY", money?.currency)
        assertEquals(2_860L, money?.amountMinor)
    }

    @Test
    fun `parses common US dollar notation`() {
        val money = ParserUtils.extractMoney("Visa 消费 USD 18.75")

        assertEquals("USD", money?.currency)
        assertEquals(1_875L, money?.amountMinor)
    }

    @Test
    fun `converts foreign minor units to CNY fen`() {
        assertEquals(14_000L, CurrencyUtils.convertToCnyFen(2_860, "JPY", 0.0489510489))
    }
}
