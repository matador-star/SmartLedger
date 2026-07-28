package com.smartledger.app.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartledger.app.ui.theme.CompactTopBar
import com.smartledger.app.ui.theme.GlassCard
import com.smartledger.core.common.money.MoneyUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 统计页：展示账本周期汇总与消费分析。
 *
 * @author liujunjie
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(viewModel: StatsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showRangePicker by remember { mutableStateOf(false) }
    val df = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            CompactTopBar(title = "统计分析")
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                StatsPeriod.DAY to "日报",
                                StatsPeriod.MONTH to "月度",
                                StatsPeriod.QUARTER to "季度",
                                StatsPeriod.YEAR to "年度",
                                StatsPeriod.CUSTOM to "自定义"
                            ).forEach { (period, label) ->
                                FilterChip(
                                    selected = state.period == period,
                                    onClick = {
                                        if (period == StatsPeriod.CUSTOM) showRangePicker = true
                                        else viewModel.setPeriod(period)
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Text(
                            "${df.format(Date(state.customStart))} ~ ${df.format(Date(state.customEnd - 1))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("收支总览", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("支出", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    MoneyUtils.formatYuan(state.expenseFen),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("收入", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    MoneyUtils.formatYuan(state.incomeFen),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        state.analysis?.let {
                            Text(
                                "出账 ${it.expenseCount} 笔 · 入账 ${it.incomeCount} 笔",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item {
                state.analysis?.let { analysis ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("消费习惯", style = MaterialTheme.typography.titleMedium)
                            Text(analysis.habitSummary, style = MaterialTheme.typography.bodyMedium)
                            Button(
                                onClick = viewModel::requestLlmSummary,
                                enabled = !state.llmLoading,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (state.llmLoading) "大模型分析中…" else "生成深度分析") }
                            if (state.llmSummary.isNotBlank()) {
                                Text(state.llmSummary, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (state.message.isNotBlank()) {
                                Text(state.message, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            item { Text("消费种类", style = MaterialTheme.typography.titleMedium) }
            itemsIndexed(state.ranking) { index, item ->
                val progress = if (state.expenseFen > 0) item.totalFen.toFloat() / state.expenseFen.toFloat() else 0f
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${index + 1}. ${item.categoryName} · ${item.count} 笔")
                            Text(MoneyUtils.formatYuan(item.totalFen), color = MaterialTheme.colorScheme.tertiary)
                        }
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            item {
                AnalysisListCard(
                    title = "消费时间",
                    rows = state.analysis?.hourBuckets.orEmpty().map { "${it.name} · ${it.count} 笔 · ${MoneyUtils.formatYuan(it.amountFen)}" }
                )
            }
            item {
                AnalysisListCard(
                    title = "消费层次",
                    rows = state.analysis?.amountTiers.orEmpty().map { "${it.name} · ${it.count} 笔 · ${MoneyUtils.formatYuan(it.amountFen)}" }
                )
            }
            item {
                AnalysisListCard(
                    title = "高频商户",
                    rows = state.analysis?.topMerchants.orEmpty().mapIndexed { index, item -> "${index + 1}. ${item.name} · ${MoneyUtils.formatYuan(item.amountFen)}" }
                )
            }
            item {
                AnalysisListCard(
                    title = "商品偏好",
                    rows = state.analysis?.topProducts.orEmpty().mapIndexed { index, item -> "${index + 1}. ${item.name} · ${MoneyUtils.formatYuan(item.amountFen)}" }
                )
            }
        }
    }

    if (showRangePicker) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = state.customStart,
            initialSelectedEndDateMillis = state.customEnd - 1
        )
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val start = rangeState.selectedStartDateMillis
                    val end = rangeState.selectedEndDateMillis
                    if (start != null && end != null) {
                        viewModel.setCustomRange(start, end + 24L * 60L * 60L * 1000L)
                    }
                    showRangePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showRangePicker = false }) { Text("取消") } }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.height(480.dp))
        }
    }
}

@Composable
private fun AnalysisListCard(title: String, rows: List<String>) {
    if (rows.isEmpty()) return
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            rows.forEach { row ->
                Text(row, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
