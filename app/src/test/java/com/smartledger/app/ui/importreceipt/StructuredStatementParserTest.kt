package com.smartledger.app.ui.importreceipt

import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import com.smartledger.core.model.TransactionType
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

/** 本地表格解析的多笔、退款和 Excel 日期覆盖。 @author liujunjie */
class StructuredStatementParserTest {
    private val parser = StructuredStatementParser()

    @Test
    fun `csv keeps every transaction and quoted comma`() {
        val csv = """
            交易时间,交易对方,金额,收支,交易类型,支付方式,分类,交易号,备注
            2026-07-28 12:30,"便利店,一号店",12.34,支出,消费,微信,餐饮,T001,午餐
            2026-07-29 09:15,电商平台,8.00,收入,退款,支付宝,购物,T002,退货
        """.trimIndent()

        val result = parser.parse(csv)

        assertEquals(2, result.size)
        assertEquals("便利店,一号店", result[0].merchant)
        assertEquals(1_234L, result[0].amountFen)
        assertEquals(PayMethod.WECHAT, result[0].payMethod)
        assertEquals(TransactionDirection.INCOME, result[1].direction)
        assertEquals(TransactionType.REFUND, result[1].transactionType)
    }

    @Test
    fun `xlsx serial date is converted instead of replaced with today`() {
        val extractedSheet = listOf(
            listOf("交易时间", "商户", "金额", "方向", "交易类型").joinToString("\t"),
            listOf("45292", "测试商户", "20.00", "支出", "消费").joinToString("\t")
        ).joinToString("\n")

        val result = parser.parse(extractedSheet)
        val date = Instant.ofEpochMilli(result.single().transactionTime)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()

        assertEquals("2024-01-01", date.toString())
    }

    @Test
    fun `missing date remains unresolved for mandatory review`() {
        val csv = """
            交易时间,交易对方,金额,收支
            ,测试商户,20.00,支出
        """.trimIndent()

        val result = parser.parse(csv)

        assertEquals(0L, result.single().transactionTime)
    }
}
