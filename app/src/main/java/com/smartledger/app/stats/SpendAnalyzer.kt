package com.smartledger.app.stats

import com.smartledger.core.model.Expense
import com.smartledger.core.model.TransactionDirection
import java.util.Calendar

/**
 * 方法描述:本地消费习惯/时间/层次分析
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.3.0      新增分析器
 */
data class NamedAmount(val name: String, val amountFen: Long, val count: Int)

data class SpendAnalysis(
    val expenseFen: Long,
    val incomeFen: Long,
    val expenseCount: Int,
    val incomeCount: Int,
    val topMerchants: List<NamedAmount>,
    val topProducts: List<NamedAmount>,
    val hourBuckets: List<NamedAmount>,
    val amountTiers: List<NamedAmount>,
    val habitSummary: String
)

object SpendAnalyzer {

    /**
     * 方法描述:根据区间账单生成多维分析
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun analyze(expenses: List<Expense>): SpendAnalysis {
        val out = expenses.filter { it.direction == TransactionDirection.EXPENSE }
        val income = expenses.filter { it.direction == TransactionDirection.INCOME }
        val topMerchants = out.groupBy { it.merchant.ifBlank { "未知商户" } }
            .map { (k, v) -> NamedAmount(k, v.sumOf { it.amountFen }, v.size) }
            .sortedByDescending { it.amountFen }
            .take(5)
        val topProducts = out.map { it.productName.ifBlank { it.note }.ifBlank { "未标注商品" } }
            .let { names ->
                out.zip(names).groupBy { it.second }
                    .map { (k, pairs) -> NamedAmount(k, pairs.sumOf { it.first.amountFen }, pairs.size) }
            }
            .sortedByDescending { it.amountFen }
            .take(5)
        val hourBuckets = (0..5).map { slot ->
            val startH = slot * 4
            val endH = startH + 4
            val label = "%02d:00-%02d:00".format(startH, endH)
            val subset = out.filter {
                val h = Calendar.getInstance().apply { timeInMillis = it.transactionTime }
                    .get(Calendar.HOUR_OF_DAY)
                h in startH until endH
            }
            NamedAmount(label, subset.sumOf { it.amountFen }, subset.size)
        }
        val tiers = listOf(
            "小额(<50)" to { fen: Long -> fen < 5000 },
            "中额(50-200)" to { fen: Long -> fen in 5000 until 20000 },
            "大额(200-1000)" to { fen: Long -> fen in 20000 until 100000 },
            "高额(≥1000)" to { fen: Long -> fen >= 100000 }
        ).map { (name, pred) ->
            val subset = out.filter { pred(it.amountFen) }
            NamedAmount(name, subset.sumOf { it.amountFen }, subset.size)
        }
        val peakHour = hourBuckets.maxByOrNull { it.amountFen }
        val topCatMerchant = topMerchants.firstOrNull()?.name ?: "—"
        val habit = buildString {
            append("支出 ${out.size} 笔，收入 ${income.size} 笔。")
            if (peakHour != null && peakHour.amountFen > 0) {
                append("消费高峰时段 ${peakHour.name}。")
            }
            append("高频商户：$topCatMerchant。")
            val mid = tiers.getOrNull(1)
            if (mid != null && mid.count > 0) append("以中小额日常消费为主。")
        }
        return SpendAnalysis(
            expenseFen = out.sumOf { it.amountFen },
            incomeFen = income.sumOf { it.amountFen },
            expenseCount = out.size,
            incomeCount = income.size,
            topMerchants = topMerchants,
            topProducts = topProducts,
            hourBuckets = hourBuckets,
            amountTiers = tiers,
            habitSummary = habit
        )
    }
}
