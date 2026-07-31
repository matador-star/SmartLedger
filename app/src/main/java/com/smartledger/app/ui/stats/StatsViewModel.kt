package com.smartledger.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.app.llm.LlmReceiptClient
import com.smartledger.app.llm.LlmSettings
import com.smartledger.app.stats.SpendAnalysis
import com.smartledger.app.stats.SpendAnalyzer
import com.smartledger.core.database.ExpenseRepository
import com.smartledger.core.model.Expense
import com.smartledger.core.model.TransactionDirection
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Statistics periods exposed by the period navigator. @author liujunjie */
enum class StatsPeriod(val label: String) {
    DAY("按日"),
    WEEK("按周"),
    MONTH("按月"),
    QUARTER("按季"),
    YEAR("按年"),
    CUSTOM("自定义")
}

/** 统计页收支维度筛选，同时驱动账单明细和分析图表。 @author liujunjie */
enum class TransactionListFilter(val label: String) {
    ALL("全部"), EXPENSE("支出"), INCOME("收入")
}

/** A local-time, start-inclusive/end-exclusive statistics window. @author liujunjie */
data class StatsWindow(
    val period: StatsPeriod,
    val startInclusive: Long,
    val endExclusive: Long
)

/**
 * Date math for statistics and Material date pickers.
 *
 * Material pickers return UTC-midnight values representing a calendar date;
 * these helpers intentionally convert the date rather than treating that value
 * as a local instant, avoiding off-by-one-day errors in positive time zones.
 *
 * @author liujunjie
 */
object StatsDateRanges {

    fun windowFor(
        period: StatsPeriod,
        anchorMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StatsWindow {
        require(period != StatsPeriod.CUSTOM) { "Custom periods need an explicit date range" }
        val anchor = Instant.ofEpochMilli(anchorMillis).atZone(zoneId).toLocalDate()
        val start = when (period) {
            StatsPeriod.DAY -> anchor
            StatsPeriod.WEEK -> anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            StatsPeriod.MONTH -> anchor.withDayOfMonth(1)
            StatsPeriod.QUARTER -> anchor.withMonth((anchor.monthValue - 1) / 3 * 3 + 1).withDayOfMonth(1)
            StatsPeriod.YEAR -> anchor.withDayOfYear(1)
            StatsPeriod.CUSTOM -> error("Handled above")
        }
        val end = when (period) {
            StatsPeriod.DAY -> start.plusDays(1)
            StatsPeriod.WEEK -> start.plusWeeks(1)
            StatsPeriod.MONTH -> start.plusMonths(1)
            StatsPeriod.QUARTER -> start.plusMonths(3)
            StatsPeriod.YEAR -> start.plusYears(1)
            StatsPeriod.CUSTOM -> error("Handled above")
        }
        return StatsWindow(period, start.atStartOfDay(zoneId).toInstant().toEpochMilli(), end.atStartOfDay(zoneId).toInstant().toEpochMilli())
    }

    fun shift(
        window: StatsWindow,
        direction: Int,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StatsWindow {
        require(direction == -1 || direction == 1)
        val startDate = Instant.ofEpochMilli(window.startInclusive).atZone(zoneId).toLocalDate()
        if (window.period == StatsPeriod.CUSTOM) {
            val endDate = Instant.ofEpochMilli(window.endExclusive).atZone(zoneId).toLocalDate()
            val lengthDays = ChronoUnit.DAYS.between(startDate, endDate).coerceAtLeast(1)
            val shiftedStart = startDate.plusDays(lengthDays * direction)
            val shiftedEnd = shiftedStart.plusDays(lengthDays)
            return StatsWindow(
                StatsPeriod.CUSTOM,
                shiftedStart.atStartOfDay(zoneId).toInstant().toEpochMilli(),
                shiftedEnd.atStartOfDay(zoneId).toInstant().toEpochMilli()
            )
        }
        val shiftedAnchor = when (window.period) {
            StatsPeriod.DAY -> startDate.plusDays(direction.toLong())
            StatsPeriod.WEEK -> startDate.plusWeeks(direction.toLong())
            StatsPeriod.MONTH -> startDate.plusMonths(direction.toLong())
            StatsPeriod.QUARTER -> startDate.plusMonths(direction * 3L)
            StatsPeriod.YEAR -> startDate.plusYears(direction.toLong())
            StatsPeriod.CUSTOM -> error("Handled above")
        }
        return windowFor(
            window.period,
            shiftedAnchor.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            zoneId
        )
    }

    fun pickerDateToLocalStart(
        pickerUtcMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val pickedDate = Instant.ofEpochMilli(pickerUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return pickedDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    fun localStartToPickerDate(
        localMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val localDate = Instant.ofEpochMilli(localMillis).atZone(zoneId).toLocalDate()
        return localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    fun customWindowFromPicker(
        startPickerUtcMillis: Long,
        endPickerUtcMillisInclusive: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StatsWindow {
        val first = Instant.ofEpochMilli(minOf(startPickerUtcMillis, endPickerUtcMillisInclusive))
            .atZone(ZoneOffset.UTC).toLocalDate()
        val last = Instant.ofEpochMilli(maxOf(startPickerUtcMillis, endPickerUtcMillisInclusive))
            .atZone(ZoneOffset.UTC).toLocalDate()
        return StatsWindow(
            StatsPeriod.CUSTOM,
            first.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            last.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        )
    }
}

/** Statistics screen state. @author liujunjie */
data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.WEEK,
    val startInclusive: Long = StatsDateRanges.windowFor(StatsPeriod.WEEK).startInclusive,
    val endExclusive: Long = StatsDateRanges.windowFor(StatsPeriod.WEEK).endExclusive,
    val expenseFen: Long = 0L,
    val incomeFen: Long = 0L,
    val transactions: List<Expense> = emptyList(),
    val transactionFilter: TransactionListFilter = TransactionListFilter.ALL,
    val analysisDirection: TransactionDirection = TransactionDirection.EXPENSE,
    val analysis: SpendAnalysis? = null,
    val llmSummary: String = "",
    val llmLoading: Boolean = false,
    val message: String = ""
)

/** Internal AI request state. @author liujunjie */
private data class LlmUiBits(
    val summary: String = "",
    val loading: Boolean = false,
    val message: String = ""
)

/**
 * Coordinates period navigation, the local analysis and the optional AI report.
 *
 * @author liujunjie
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val repository: ExpenseRepository,
    private val llmSettings: LlmSettings,
    private val llmClient: LlmReceiptClient
) : ViewModel() {

    private val periodState = MutableStateFlow(StatsDateRanges.windowFor(StatsPeriod.WEEK))
    private val transactionFilter = MutableStateFlow(TransactionListFilter.ALL)
    private val llmBits = MutableStateFlow(LlmUiBits())

    private val baseFlow = periodState.flatMapLatest { window ->
        combine(
            repository.observeTotalFenByDirection(window.startInclusive, window.endExclusive, TransactionDirection.EXPENSE),
            repository.observeTotalFenByDirection(window.startInclusive, window.endExclusive, TransactionDirection.INCOME),
            repository.observeExpensesInRange(window.startInclusive, window.endExclusive)
        ) { expense, income, transactions ->
            StatsUiState(
                period = window.period,
                startInclusive = window.startInclusive,
                endExclusive = window.endExclusive,
                expenseFen = expense,
                incomeFen = income,
                transactions = transactions
            )
        }
    }

    val uiState: StateFlow<StatsUiState> = combine(baseFlow, llmBits, transactionFilter) { base, llm, filter ->
        val focusDirection = if (filter == TransactionListFilter.INCOME) {
            TransactionDirection.INCOME
        } else {
            TransactionDirection.EXPENSE
        }
        base.copy(
            transactionFilter = filter,
            analysisDirection = focusDirection,
            analysis = SpendAnalyzer.analyze(
                expenses = base.transactions,
                startInclusive = base.startInclusive,
                endExclusive = base.endExclusive,
                focusDirection = focusDirection
            ),
            llmSummary = llm.summary,
            llmLoading = llm.loading,
            message = llm.message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun setPeriod(period: StatsPeriod) {
        if (period == StatsPeriod.CUSTOM) return
        periodState.value = StatsDateRanges.windowFor(period)
        llmBits.value = LlmUiBits()
    }

    fun setTransactionFilter(filter: TransactionListFilter) {
        transactionFilter.value = filter
        llmBits.value = LlmUiBits()
    }

    fun movePeriod(direction: Int) {
        periodState.value = StatsDateRanges.shift(periodState.value, direction)
        llmBits.value = LlmUiBits()
    }

    fun setDayFromPicker(pickerUtcMillis: Long) {
        val localStart = StatsDateRanges.pickerDateToLocalStart(pickerUtcMillis)
        periodState.value = StatsDateRanges.windowFor(StatsPeriod.DAY, localStart)
        llmBits.value = LlmUiBits()
    }

    fun setCustomRangeFromPicker(startPickerUtcMillis: Long, endPickerUtcMillisInclusive: Long) {
        periodState.value = StatsDateRanges.customWindowFromPicker(startPickerUtcMillis, endPickerUtcMillisInclusive)
        llmBits.value = LlmUiBits()
    }

    fun requestLlmSummary() {
        val analysis = uiState.value.analysis ?: return
        val config = llmSettings.resolve()
        if (config.apiKey.isBlank() || config.baseUrl.isBlank() || config.model.isBlank()) {
            llmBits.value = LlmUiBits(message = "请先在设置中配置可用的大模型 API")
            return
        }
        viewModelScope.launch {
            llmBits.value = LlmUiBits(summary = uiState.value.llmSummary, loading = true)
            try {
                val text = withContext(Dispatchers.IO) { llmClient.summarizeSpend(config, analysis) }
                llmBits.value = LlmUiBits(summary = text)
            } catch (error: Exception) {
                llmBits.value = LlmUiBits(message = error.message ?: "深度分析失败，请稍后重试")
            }
        }
    }

}
