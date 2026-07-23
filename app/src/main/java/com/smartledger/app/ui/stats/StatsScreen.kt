package com.smartledger.app.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartledger.core.common.money.MoneyUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 方法描述:统计页——日/月/季/年/自定义区间 + 多维分析 + 大模型总结
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.4.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增页面
 * 2026/7/22    liujunjie   v1.4.0      自定义日期选择与 LLM 分析
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(viewModel: StatsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showRangePicker by remember { mutableStateOf(false) }
    val df = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    Scaffold(topBar = { TopAppBar(title = { Text("统计分析") }) }) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        StatsPeriod.DAY to "日报",
                        StatsPeriod.MONTH to "月度",
                        StatsPeriod.QUARTER to "季度",
                        StatsPeriod.YEAR to "年度",
                        StatsPeriod.CUSTOM to "自定义"
                    ).forEach { (p, label) ->
                        FilterChip(
                            selected = state.period == p,
                            onClick = {
                                if (p == StatsPeriod.CUSTOM) showRangePicker = true
                                else viewModel.setPeriod(p)
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Text(
                    "${df.format(Date(state.customStart))} ~ ${df.format(Date(state.customEnd - 1))}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("收支汇总", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "支出 ${MoneyUtils.formatYuan(state.expenseFen)}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            "收入 ${MoneyUtils.formatYuan(state.incomeFen)}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        state.analysis?.let {
                            Text(
                                "出账 ${it.expenseCount} 笔 · 入账 ${it.incomeCount} 笔",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            item {
                state.analysis?.let { a ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("消费习惯", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(a.habitSummary)
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = viewModel::requestLlmSummary,
                                enabled = !state.llmLoading,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (state.llmLoading) "大模型分析中…" else "大模型深度分析")
                            }
                            if (state.llmSummary.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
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
                val progress = if (state.expenseFen > 0) {
                    item.totalFen.toFloat() / state.expenseFen.toFloat()
                } else 0f
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${index + 1}. ${item.categoryName}（${item.count}笔）")
                            Text(MoneyUtils.formatYuan(item.totalFen))
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            item { Text("消费时间", style = MaterialTheme.typography.titleMedium) }
            itemsIndexed(state.analysis?.hourBuckets.orEmpty()) { _, item ->
                Text("${item.name} · ${item.count}笔 · ${MoneyUtils.formatYuan(item.amountFen)}")
            }
            item { Text("消费层次", style = MaterialTheme.typography.titleMedium) }
            itemsIndexed(state.analysis?.amountTiers.orEmpty()) { _, item ->
                Text("${item.name} · ${item.count}笔 · ${MoneyUtils.formatYuan(item.amountFen)}")
            }
            item { Text("高频商户", style = MaterialTheme.typography.titleMedium) }
            itemsIndexed(state.analysis?.topMerchants.orEmpty()) { i, item ->
                Text("${i + 1}. ${item.name} · ${MoneyUtils.formatYuan(item.amountFen)}")
            }
            item { Text("商品偏好", style = MaterialTheme.typography.titleMedium) }
            itemsIndexed(state.analysis?.topProducts.orEmpty()) { i, item ->
                Text("${i + 1}. ${item.name} · ${MoneyUtils.formatYuan(item.amountFen)}")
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
            dismissButton = {
                TextButton(onClick = { showRangePicker = false }) { Text("取消") }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.height(480.dp))
        }
    }
}
