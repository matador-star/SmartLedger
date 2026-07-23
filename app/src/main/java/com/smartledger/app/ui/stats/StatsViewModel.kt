package com.smartledger.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.app.llm.LlmReceiptClient
import com.smartledger.app.llm.LlmSettings
import com.smartledger.app.stats.SpendAnalysis
import com.smartledger.app.stats.SpendAnalyzer
import com.smartledger.core.common.time.DayRange
import com.smartledger.core.database.ExpenseRepository
import com.smartledger.core.model.CategorySpend
import com.smartledger.core.model.TransactionDirection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class StatsPeriod { DAY, MONTH, QUARTER, YEAR, CUSTOM }

data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.DAY,
    val customStart: Long = DayRange.startOfTodayMillis(),
    val customEnd: Long = DayRange.startOfTomorrowMillis(),
    val expenseFen: Long = 0L,
    val incomeFen: Long = 0L,
    val ranking: List<CategorySpend> = emptyList(),
    val analysis: SpendAnalysis? = null,
    val llmSummary: String = "",
    val llmLoading: Boolean = false,
    val message: String = ""
)

private data class LlmUiBits(
    val summary: String = "",
    val loading: Boolean = false,
    val message: String = ""
)

/**
 * 方法描述:统计页 ViewModel（周期 + 本地分析 + 大模型总结）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.4.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增 ViewModel
 * 2026/7/22    liujunjie   v1.4.0      自定义区间与 LLM 分析
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val repository: ExpenseRepository,
    private val llmSettings: LlmSettings,
    private val llmClient: LlmReceiptClient
) : ViewModel() {

    private val periodState = MutableStateFlow(
        Triple(StatsPeriod.DAY, DayRange.startOfTodayMillis(), DayRange.startOfTomorrowMillis())
    )
    private val llmBits = MutableStateFlow(LlmUiBits())

    private val baseFlow = periodState.flatMapLatest { (period, start, end) ->
        combine(
            repository.observeTotalFenByDirection(start, end, TransactionDirection.EXPENSE),
            repository.observeTotalFenByDirection(start, end, TransactionDirection.INCOME),
            repository.observeCategorySpendByDirection(start, end, TransactionDirection.EXPENSE),
            repository.observeExpensesInRange(start, end).map { SpendAnalyzer.analyze(it) }
        ) { expense, income, ranking, analysis ->
            StatsUiState(
                period = period,
                customStart = start,
                customEnd = end,
                expenseFen = expense,
                incomeFen = income,
                ranking = ranking,
                analysis = analysis
            )
        }
    }

    val uiState: StateFlow<StatsUiState> = combine(baseFlow, llmBits) { base, llm ->
        base.copy(
            llmSummary = llm.summary,
            llmLoading = llm.loading,
            message = llm.message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    /**
     * 方法描述:切换统计周期
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      更新方法
     */
    fun setPeriod(period: StatsPeriod) {
        val range = when (period) {
            StatsPeriod.DAY -> DayRange.startOfTodayMillis() to DayRange.startOfTomorrowMillis()
            StatsPeriod.MONTH -> DayRange.startOfMonthMillis() to DayRange.startOfNextMonthMillis()
            StatsPeriod.QUARTER -> DayRange.startOfQuarterMillis() to DayRange.startOfNextQuarterMillis()
            StatsPeriod.YEAR -> DayRange.startOfYearMillis() to DayRange.startOfNextYearMillis()
            StatsPeriod.CUSTOM -> periodState.value.second to periodState.value.third
        }
        periodState.value = Triple(period, range.first, range.second)
        llmBits.value = LlmUiBits()
    }

    /**
     * 方法描述:设置自定义起止时间（endExclusive）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      新增方法
     */
    fun setCustomRange(startInclusive: Long, endExclusive: Long) {
        val start = minOf(startInclusive, endExclusive)
        val end = maxOf(startInclusive, endExclusive)
        periodState.value = Triple(StatsPeriod.CUSTOM, start, end)
        llmBits.value = LlmUiBits()
    }

    /**
     * 方法描述:请求大模型对当前区间做深度分析
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      新增方法
     */
    fun requestLlmSummary() {
        val analysis = uiState.value.analysis ?: return
        val cfg = llmSettings.resolve()
        if (cfg.apiKey.isBlank() || cfg.baseUrl.isBlank() || cfg.model.isBlank()) {
            llmBits.value = LlmUiBits(message = "请先配置大模型 API")
            return
        }
        viewModelScope.launch {
            llmBits.value = LlmUiBits(summary = uiState.value.llmSummary, loading = true)
            try {
                val text = withContext(Dispatchers.IO) {
                    llmClient.summarizeSpend(cfg, analysis)
                }
                llmBits.value = LlmUiBits(summary = text, loading = false)
            } catch (e: Exception) {
                llmBits.value = LlmUiBits(message = e.message ?: "分析失败")
            }
        }
    }
}
