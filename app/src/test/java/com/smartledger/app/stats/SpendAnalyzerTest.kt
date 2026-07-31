package com.smartledger.app.stats

import com.smartledger.core.model.Expense
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Unit coverage for statistics dimensions and agreed time buckets. @author liujunjie */
class SpendAnalyzerTest {

    private val zoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun `income is excluded from expense dimensions`() {
        val records = listOf(
            record("expense", 1_200, 10, TransactionDirection.EXPENSE, "餐饮", "微信"),
            record("income", 8_000, 11, TransactionDirection.INCOME, "工资", "银行卡")
        )

        val result = SpendAnalyzer.analyze(records, zoneId = zoneId)

        assertEquals(1_200L, result.expenseFen)
        assertEquals(8_000L, result.incomeFen)
        assertEquals(listOf("餐饮"), result.categoryBreakdown.map { it.name })
        assertFalse(result.paymentBreakdown.any { it.name == "银行卡" })
    }

    @Test
    fun `late night and before dawn share one night bucket`() {
        val records = listOf(
            record("late", 1_000, 23),
            record("dawn", 2_000, 2),
            record("morning", 3_000, 7),
            record("work", 4_000, 12),
            record("evening", 5_000, 20)
        )

        val buckets = SpendAnalyzer.analyze(records, zoneId = zoneId).hourBuckets

        assertEquals(2, buckets.first { it.name.startsWith("夜间") }.count)
        assertEquals(3_000L, buckets.first { it.name.startsWith("夜间") }.amountFen)
        assertEquals(1, buckets.first { it.name.startsWith("清晨") }.count)
        assertEquals(1, buckets.first { it.name.startsWith("工作") }.count)
        assertEquals(1, buckets.first { it.name.startsWith("晚间") }.count)
    }

    @Test
    fun `merchant ranking is frequency first and blank products are omitted`() {
        val records = listOf(
            record("a1", 100, 12, merchant = "便利店", product = ""),
            record("a2", 100, 13, merchant = "便利店", product = "咖啡"),
            record("b", 5_000, 14, merchant = "商场", product = "外套")
        )

        val result = SpendAnalyzer.analyze(records, zoneId = zoneId)

        assertEquals("便利店", result.topMerchants.first().name)
        assertEquals(2, result.topMerchants.first().count)
        assertTrue(result.topProducts.none { it.name == "未标注商品" || it.name.isBlank() })
    }

    @Test
    fun `income focus drives trend and distribution dimensions`() {
        val records = listOf(
            record("expense", 1_200, 10, TransactionDirection.EXPENSE, "餐饮", "微信"),
            record("income", 8_000, 11, TransactionDirection.INCOME, "工资", "银行卡")
        )

        val result = SpendAnalyzer.analyze(
            records,
            zoneId = zoneId,
            focusDirection = TransactionDirection.INCOME
        )

        assertEquals(listOf("工资"), result.categoryBreakdown.map { it.name })
        assertEquals(listOf("银行卡"), result.paymentBreakdown.map { it.name })
        assertEquals(8_000L, result.dailyTrend.sumOf { it.amountFen })
    }

    @Test
    fun `jpy records use converted cny fen in every aggregate`() {
        val jpy = record("jpy", 2_860, 12).copy(
            currency = "JPY",
            convertedAmountFen = 13_728,
            exchangeRateToCny = 0.048
        )

        val result = SpendAnalyzer.analyze(listOf(jpy), zoneId = zoneId)

        assertEquals(13_728L, result.expenseFen)
        assertEquals(13_728L, result.categoryBreakdown.single().amountFen)
        assertEquals(13_728L, result.dailyTrend.sumOf { it.amountFen })
    }

    private fun record(
        id: String,
        amountFen: Long,
        hour: Int,
        direction: TransactionDirection = TransactionDirection.EXPENSE,
        category: String = "餐饮",
        payment: String = "微信",
        merchant: String = "测试商户",
        product: String = ""
    ): Expense {
        val time = LocalDateTime.of(2026, 7, 28, hour, 0).atZone(zoneId).toInstant().toEpochMilli()
        return Expense(
            id = id,
            amountFen = amountFen,
            merchant = merchant,
            productName = product,
            categoryId = category,
            categoryName = category,
            payMethod = PayMethod.OTHER,
            payMethodLabel = payment,
            source = ExpenseSource.MANUAL,
            direction = direction,
            transactionTime = time,
            createTime = time,
            confidence = 100
        )
    }
}
