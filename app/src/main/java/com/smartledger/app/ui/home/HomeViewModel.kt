package com.smartledger.app.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.core.common.time.DayRange
import com.smartledger.core.database.ExpenseRepository
import com.smartledger.core.model.CategorySpend
import com.smartledger.core.model.Expense
import com.smartledger.core.model.TransactionDirection
import com.smartledger.app.collector.LedgerNotifications
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 方法描述:首页 UI 状态
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增状态
 */
data class HomeUiState(
    val todayTotalFen: Long = 0L,
    val todayCount: Int = 0,
    val categorySpend: List<CategorySpend> = emptyList(),
    val expenses: List<Expense> = emptyList()
)

/**
 * 方法描述:首页 ViewModel，聚合今日消费与分类占比
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增 ViewModel
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: ExpenseRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val todayStart = DayRange.startOfTodayMillis()
    private val tomorrowStart = DayRange.startOfTomorrowMillis()

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeTotalFenByDirection(todayStart, tomorrowStart, TransactionDirection.EXPENSE),
        repository.observeCategorySpendByDirection(todayStart, tomorrowStart, TransactionDirection.EXPENSE),
        repository.observeTodayExpenses()
    ) { total, categories, expenses ->
        HomeUiState(
            todayTotalFen = total,
            todayCount = expenses.count {
                it.direction == TransactionDirection.EXPENSE && !it.excludedFromStatistics
            },
            categorySpend = categories,
            expenses = expenses
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /**
     * 方法描述:删除一条今日消费
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun deleteExpense(id: String) {
        viewModelScope.launch {
            repository.deleteExpense(id)
            LedgerNotifications.cancelEntry(context, id)
        }
    }
}
