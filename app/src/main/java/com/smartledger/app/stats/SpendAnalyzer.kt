package com.smartledger.app.stats

import com.smartledger.core.model.Expense
import com.smartledger.core.model.TransactionDirection
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * A named aggregate used by the lightweight charts on the statistics screen.
 *
 * @author liujunjie
 */
data class NamedAmount(val name: String, val amountFen: Long, val count: Int)

/**
 * One consistent, locally calculated view of a selected ledger period.
 *
 * @author liujunjie
 */
data class SpendAnalysis(
    val expenseFen: Long,
    val incomeFen: Long,
    val expenseCount: Int,
    val incomeCount: Int,
    val dailyTrend: List<NamedAmount>,
    val categoryBreakdown: List<NamedAmount>,
    val paymentBreakdown: List<NamedAmount>,
    val topMerchants: List<NamedAmount>,
    val topProducts: List<NamedAmount>,
    val hourBuckets: List<NamedAmount>,
    val amountTiers: List<NamedAmount>,
    val ruleInsights: List<String>,
    val habitSummary: String
)

/**
 * Pure local spending analysis. Keeping it independent from Compose makes the
 * definitions shared by charts, rule insights and future AI summaries.
 *
 * @author liujunjie
 */
object SpendAnalyzer {

    private val trendFormatter = DateTimeFormatter.ofPattern("M/d")

    fun analyze(
        expenses: List<Expense>,
        startInclusive: Long? = null,
        endExclusive: Long? = null,
        zoneId: ZoneId = ZoneId.systemDefault(),
        focusDirection: TransactionDirection = TransactionDirection.EXPENSE
    ): SpendAnalysis {
        // All dimensions use CNY fen. Foreign-currency source amounts must never
        // be summed directly with CNY; records without a reliable rate contribute 0.
        val normalized = expenses.filterNot { it.excludedFromStatistics }.map {
            val cnyFen = it.statisticsAmountFen
            it.copy(amountFen = cnyFen, currency = "CNY", convertedAmountFen = cnyFen)
        }
        val out = normalized.filter { it.direction == TransactionDirection.EXPENSE }
        val income = normalized.filter { it.direction == TransactionDirection.INCOME }
        val focused = if (focusDirection == TransactionDirection.INCOME) income else out

        val topMerchants = focused
            .groupBy { it.merchant.ifBlank { "未知商户" } }
            .map { (name, values) -> NamedAmount(name, values.sumOf { it.amountFen }, values.size) }
            .sortedWith(compareByDescending<NamedAmount> { it.count }.thenByDescending { it.amountFen })
            .take(5)

        val topProducts = focused
            .mapNotNull { expense ->
                expense.productName.trim().takeIf { it.isNotBlank() }?.let { it to expense }
            }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })
            .map { (name, values) -> NamedAmount(name, values.sumOf { it.amountFen }, values.size) }
            .sortedWith(compareByDescending<NamedAmount> { it.count }.thenByDescending { it.amountFen })
            .take(5)

        val categoryBreakdown = focused
            .groupBy { it.categoryName.ifBlank { "未分类" } }
            .map { (name, values) -> NamedAmount(name, values.sumOf { it.amountFen }, values.size) }
            .sortedByDescending { it.amountFen }

        val paymentBreakdown = focused
            .groupBy { expense ->
                expense.payMethodLabel.ifBlank { expense.payMethod.label }.ifBlank { "其他" }
            }
            .map { (name, values) -> NamedAmount(name, values.sumOf { it.amountFen }, values.size) }
            .sortedByDescending { it.amountFen }

        val timeDefinitions = listOf(
            "夜间 23:00–06:00" to { hour: Int -> hour >= 23 || hour < 6 },
            "清晨 06:00–09:00" to { hour: Int -> hour in 6 until 9 },
            "工作 09:00–18:00" to { hour: Int -> hour in 9 until 18 },
            "晚间 18:00–23:00" to { hour: Int -> hour in 18 until 23 }
        )
        val hourBuckets = timeDefinitions.map { (name, contains) ->
            val values = focused.filter { expense ->
                contains(Instant.ofEpochMilli(expense.transactionTime).atZone(zoneId).hour)
            }
            NamedAmount(name, values.sumOf { it.amountFen }, values.size)
        }

        val amountTiers = listOf(
            "小额（< ¥50）" to { fen: Long -> fen < 5_000 },
            "中额（¥50–200）" to { fen: Long -> fen in 5_000 until 20_000 },
            "大额（¥200–1,000）" to { fen: Long -> fen in 20_000 until 100_000 },
            "高额（≥ ¥1,000）" to { fen: Long -> fen >= 100_000 }
        ).map { (name, contains) ->
            val values = focused.filter { contains(it.amountFen) }
            NamedAmount(name, values.sumOf { it.amountFen }, values.size)
        }

        val dailyTrend = buildDailyTrend(focused, startInclusive, endExclusive, zoneId)
        val ruleInsights = buildRuleInsights(
            focused = focused,
            focusDirection = focusDirection,
            out = out,
            income = income,
            categories = categoryBreakdown,
            payments = paymentBreakdown,
            timeBuckets = hourBuckets,
            merchants = topMerchants,
            tiers = amountTiers
        )

        return SpendAnalysis(
            expenseFen = out.sumOf { it.amountFen },
            incomeFen = income.sumOf { it.amountFen },
            expenseCount = out.size,
            incomeCount = income.size,
            dailyTrend = dailyTrend,
            categoryBreakdown = categoryBreakdown,
            paymentBreakdown = paymentBreakdown,
            topMerchants = topMerchants,
            topProducts = topProducts,
            hourBuckets = hourBuckets,
            amountTiers = amountTiers,
            ruleInsights = ruleInsights,
            habitSummary = ruleInsights.joinToString("；").ifBlank { "当前周期数据较少，继续记账后会生成消费洞察。" }
        )
    }

    private fun buildDailyTrend(
        expenses: List<Expense>,
        startInclusive: Long?,
        endExclusive: Long?,
        zoneId: ZoneId
    ): List<NamedAmount> {
        val amountsByDate = expenses.groupBy {
            Instant.ofEpochMilli(it.transactionTime).atZone(zoneId).toLocalDate()
        }
        val startDate = startInclusive?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
            ?: amountsByDate.keys.minOrNull()
        val endDateExclusive = endExclusive?.let { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }
            ?: amountsByDate.keys.maxOrNull()?.plusDays(1)
        val firstDate = startDate ?: return emptyList()
        val finalDate = endDateExclusive ?: return emptyList()
        if (!firstDate.isBefore(finalDate)) return emptyList()

        val result = mutableListOf<NamedAmount>()
        var date = firstDate
        while (date.isBefore(finalDate)) {
            val values = amountsByDate[date].orEmpty()
            result += NamedAmount(
                name = trendFormatter.format(date),
                amountFen = values.sumOf { it.amountFen },
                count = values.size
            )
            date = date.plusDays(1)
        }
        return result
    }

    private fun buildRuleInsights(
        focused: List<Expense>,
        focusDirection: TransactionDirection,
        out: List<Expense>,
        income: List<Expense>,
        categories: List<NamedAmount>,
        payments: List<NamedAmount>,
        timeBuckets: List<NamedAmount>,
        merchants: List<NamedAmount>,
        tiers: List<NamedAmount>
    ): List<String> {
        if (out.isEmpty() && income.isEmpty()) return emptyList()
        val total = focused.sumOf { it.amountFen }.coerceAtLeast(1L)
        val directionLabel = if (focusDirection == TransactionDirection.INCOME) "收入" else "支出"
        return buildList {
            categories.firstOrNull()?.takeIf { it.amountFen > 0 }?.let {
                add("${it.name}是主要$directionLabel，占比 ${it.amountFen * 100 / total}%")
            }
            timeBuckets.maxByOrNull { it.amountFen }?.takeIf { it.amountFen > 0 }?.let {
                add("${directionLabel}高峰集中在${it.name.substringBefore(' ')}，共 ${it.count} 笔")
            }
            payments.firstOrNull()?.takeIf { it.amountFen > 0 }?.let {
                add("主要${if (focusDirection == TransactionDirection.INCOME) "收款" else "支付"}方式是${it.name}，占比 ${it.amountFen * 100 / total}%")
            }
            merchants.firstOrNull()?.takeIf { it.count >= 2 }?.let {
                add("${it.name}出现 ${it.count} 次，是本期最高频商户")
            }
            tiers.lastOrNull()?.takeIf { it.count > 0 }?.let {
                add("有 ${it.count} 笔千元以上$directionLabel，建议重点核对")
            }
            if (income.isNotEmpty() && out.sumOf { it.amountFen } > income.sumOf { it.amountFen }) {
                add("本期支出高于收入，请关注现金流")
            }
        }
    }
}
