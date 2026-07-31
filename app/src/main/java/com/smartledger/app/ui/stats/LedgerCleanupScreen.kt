package com.smartledger.app.ui.stats

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.app.stats.LedgerCleanupService
import com.smartledger.app.ui.theme.CompactTopBar
import com.smartledger.app.ui.theme.GlassCard
import com.smartledger.core.common.money.CurrencyUtils
import com.smartledger.core.common.money.MoneyUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 清理页状态：自动候选默认选中，待复核项必须由用户主动勾选。 @author liujunjie */
data class LedgerCleanupUiState(
    val loading: Boolean = true,
    val preview: LedgerCleanupService.Preview? = null,
    val selectedIds: Set<String> = emptySet(),
    val confirming: Boolean = false,
    val message: String = ""
)

@HiltViewModel
class LedgerCleanupViewModel @Inject constructor(
    private val service: LedgerCleanupService
) : ViewModel() {
    private val _uiState = MutableStateFlow(LedgerCleanupUiState())
    val uiState: StateFlow<LedgerCleanupUiState> = _uiState.asStateFlow()

    fun reload(message: String = "") {
        _uiState.update { it.copy(loading = true, message = message, confirming = false) }
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { service.preview() } }
                .onSuccess { preview ->
                    _uiState.value = LedgerCleanupUiState(
                        loading = false,
                        preview = preview,
                        selectedIds = preview.confirmedDirty.map { it.expense.id }.toSet(),
                        message = message
                    )
                }
                .onFailure { error ->
                    _uiState.update { it.copy(loading = false, message = error.message ?: "清理预览加载失败") }
                }
        }
    }

    fun toggle(id: String) {
        _uiState.update { state ->
            state.copy(selectedIds = state.selectedIds.toMutableSet().apply {
                if (!add(id)) remove(id)
            })
        }
    }

    fun requestConfirm() = _uiState.update { it.copy(confirming = true) }
    fun dismissConfirm() = _uiState.update { it.copy(confirming = false) }

    fun confirmClean() {
        val ids = _uiState.value.selectedIds
        if (ids.isEmpty()) return
        _uiState.update { it.copy(confirming = false, loading = true) }
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { service.clean(ids) } }
                .onSuccess { reload("已清理 ${ids.size} 笔所选记录") }
                .onFailure { error ->
                    _uiState.update { it.copy(loading = false, message = error.message ?: "清理失败") }
                }
        }
    }
}

@Composable
fun LedgerCleanupScreen(
    onBack: () -> Unit,
    onOpenExpense: (String) -> Unit,
    viewModel: LedgerCleanupViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.reload() }
    val preview = state.preview
    val allCandidates = preview?.let { it.confirmedDirty + it.reviewItems }.orEmpty()
    val selected = allCandidates.filter { it.expense.id in state.selectedIds }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            CompactTopBar(
                title = "脏数据清理",
                subtitle = "逐笔核对凭证后再删除",
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Button(
                    onClick = viewModel::requestConfirm,
                    enabled = state.selectedIds.isNotEmpty() && !state.loading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("核对并清理所选 ${state.selectedIds.size} 笔")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("清理凭证概览", style = MaterialTheme.typography.titleMedium)
                        Text("受保护 ${preview?.protectedCount ?: 0} 笔：微信文件、手动记录、文件证据或已编辑记录")
                        Text("明确营销误账 ${preview?.confirmedDirty?.size ?: 0} 笔，默认勾选")
                        Text("待人工复核 ${preview?.reviewCount ?: 0} 笔，默认不勾选")
                        if (state.message.isNotBlank()) Text(state.message, color = MaterialTheme.colorScheme.primary)
                        if (state.loading) Text("正在核对来源证据…")
                    }
                }
            }
            if (!preview?.confirmedDirty.isNullOrEmpty()) {
                item { SectionTitle("明确营销误账", "命中营销规则，仍可取消勾选") }
                items(preview!!.confirmedDirty, key = { "confirmed-${it.expense.id}" }) { candidate ->
                    CleanupCandidateCard(candidate, candidate.expense.id in state.selectedIds, viewModel::toggle, onOpenExpense)
                }
            }
            if (!preview?.reviewItems.isNullOrEmpty()) {
                item { SectionTitle("待人工复核", "点击查看完整账单，确认是脏数据后再勾选") }
                items(preview!!.reviewItems, key = { "review-${it.expense.id}" }) { candidate ->
                    CleanupCandidateCard(candidate, candidate.expense.id in state.selectedIds, viewModel::toggle, onOpenExpense)
                }
            }
            item { Spacer(Modifier.padding(bottom = 88.dp)) }
        }
    }

    if (state.confirming) {
        AlertDialog(
            onDismissRequest = viewModel::dismissConfirm,
            title = { Text("确认清理 ${selected.size} 笔？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("所选金额合计 ${MoneyUtils.formatYuan(selected.sumOf { it.expense.statisticsAmountFen })}")
                    Text("以下凭证将删除并写入防恢复标记：")
                    selected.take(6).forEach {
                        Text("• ${it.expense.merchant} · ${formatCandidateAmount(it)} · ${it.reason}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (selected.size > 6) Text("另有 ${selected.size - 6} 笔…")
                }
            },
            confirmButton = { TextButton(onClick = viewModel::confirmClean) { Text("确认删除") } },
            dismissButton = { TextButton(onClick = viewModel::dismissConfirm) { Text("返回核对") } }
        )
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CleanupCandidateCard(
    candidate: LedgerCleanupService.Candidate,
    checked: Boolean,
    onToggle: (String) -> Unit,
    onOpenExpense: (String) -> Unit
) {
    val expense = candidate.expense
    val time = Instant.ofEpochMilli(expense.transactionTime).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = checked, onCheckedChange = { onToggle(expense.id) })
                Column(Modifier.weight(1f)) {
                    Text(expense.merchant.ifBlank { "未知商户" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatCandidateAmount(candidate), fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(onClick = { onOpenExpense(expense.id) }) { Text("查看明细") }
            }
            HorizontalDivider()
            Text("判定原因：${candidate.reason}", style = MaterialTheme.typography.bodySmall)
            Text("来源凭证：${candidate.evidenceSources.joinToString("、") { sourceLabel(it) }}", style = MaterialTheme.typography.bodySmall)
            Text("交易时间：$time · 置信度 ${expense.confidence}", style = MaterialTheme.typography.bodySmall)
            if (expense.productName.isNotBlank()) Text("商品：${expense.productName}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun formatCandidateAmount(candidate: LedgerCleanupService.Candidate): String =
    if (candidate.expense.currency == "CNY") MoneyUtils.formatYuan(candidate.expense.amountFen)
    else CurrencyUtils.format(candidate.expense.amountFen, candidate.expense.currency)

private fun sourceLabel(source: String): String = when (source) {
    "NOTIFICATION" -> "系统通知"
    "SMS" -> "短信"
    "ACCESSIBILITY" -> "无障碍页面"
    "FILE_RULE" -> "本地账单文件"
    "FILE_LLM" -> "AI 账单文件"
    else -> source
}
