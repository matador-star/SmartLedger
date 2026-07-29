package com.smartledger.app.ui.importreceipt

import com.smartledger.core.model.ExpenseSource
import kotlin.test.Test
import kotlin.test.assertEquals

/** 微信账单在表头前带有说明行，解析器必须定位真实表头。 @author liujunjie */
class StructuredStatementParserTest {

    private val parser = StructuredStatementParser()

    @Test
    fun `finds WeChat header after export metadata`() {
        val text = """
            # Sheet 1
            微信支付账单明细
            微信昵称：[用户]
            起始时间：[2026-07-01 00:00:00] 终止时间：[2026-07-31 23:59:59]
            共1笔记录
            交易时间\t交易类型\t交易对方\t商品\t收/支\t金额(元)\t支付方式\t当前状态\t交易单号\t商户单号\t备注
            2026-07-26 12:30:00\t商户消费\t测试商户\t午餐\t支出\t¥28.60\t零钱\t支付成功\t10001\t20001\t
        """.trimIndent().replace("\\t", "\t")

        val parsed = parser.parse(text, ExpenseSource.FILE_RULE)

        assertEquals(1, parsed.size)
        assertEquals(2_860L, parsed.single().amountFen)
        assertEquals("测试商户", parsed.single().merchant)
    }

    @Test
    fun `skips WeChat neutral cash movements instead of treating them as spending`() {
        val text = """
            交易时间\t交易类型\t交易对方\t商品\t收/支\t金额(元)\t支付方式\t当前状态\t交易单号\t商户单号\t备注
            2026-07-26 12:30:00\t商户消费\t测试商户\t午餐\t支出\t28.60\t零钱\t支付成功\t10001\t20001\t
            2026-07-26 13:30:00\t零钱提现\t某银行\t/\t/\t100.00\t银行卡\t提现成功\t10002\t/\t
        """.trimIndent().replace("\\t", "\t")

        val result = parser.parseWithReport(text, ExpenseSource.FILE_RULE)

        assertEquals(1, result.entries.size)
        assertEquals(1, result.skippedNeutralCount)
    }
}
