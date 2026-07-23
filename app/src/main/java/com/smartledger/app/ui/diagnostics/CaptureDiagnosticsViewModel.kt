package com.smartledger.app.ui.diagnostics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.core.database.ExpenseRepository
import com.smartledger.core.database.entity.RawTransactionEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * 方法描述:采集诊断 UI 状态
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/21
 * @version: v1.0.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/21    liujunjie   v1.0.1      新增状态
 */
data class CaptureDiagnosticsUiState(
    val items: List<RawTransactionEntity> = emptyList(),
    val rawCount: Int = 0
)

/**
 * 方法描述:采集诊断 ViewModel
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/21
 * @version: v1.0.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/21    liujunjie   v1.0.1      新增 ViewModel
 */
@HiltViewModel
class CaptureDiagnosticsViewModel @Inject constructor(
    repository: ExpenseRepository
) : ViewModel() {

    val uiState: StateFlow<CaptureDiagnosticsUiState> = combine(
        repository.observeRecentRaw(50),
        repository.observeRawCount()
    ) { items, count ->
        CaptureDiagnosticsUiState(items = items, rawCount = count)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CaptureDiagnosticsUiState())
}
