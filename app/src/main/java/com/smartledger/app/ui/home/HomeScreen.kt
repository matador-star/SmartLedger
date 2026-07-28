package com.smartledger.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartledger.app.ui.theme.CompactTopBar
import com.smartledger.app.ui.theme.GlassCard
import com.smartledger.core.common.money.MoneyUtils
import com.smartledger.core.model.CategorySpend
import com.smartledger.core.model.Expense
import com.smartledger.core.model.TransactionDirection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private val ChartColors = listOf(
    Color(0xFF168C7A),
    Color(0xFF6072B3),
    Color(0xFFE08A4B),
    Color(0xFFC45F7B),
    Color(0xFF8A6AB8),
    Color(0xFF4C9D72)
)

/**
 * 首页：展示当日消费、分类分布与流水。
 *
 * @author liujunjie
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onExpenseClick: (String) -> Unit = {},
    onOpenPermissions: () -> Unit = {},
    onOpenImport: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dayText = remember { SimpleDateFormat("M月d日 EEE", Locale.CHINA).format(Date()) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            CompactTopBar(
                title = "智能记账",
                subtitle = dayText,
                actions = {
                    IconButton(onClick = onOpenImport) {
                        Icon(Icons.Default.Image, contentDescription = "图片导入")
                    }
                    IconButton(onClick = onOpenPermissions) {
                        Icon(Icons.Default.Security, contentDescription = "权限")
                    }
                }
            )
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
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("今日支出", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = MoneyUtils.formatYuan(state.todayTotalFen),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("已记录 ${state.todayCount} 笔", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "继续保持",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
            item { CategoryBreakdown(items = state.categorySpend, totalFen = state.todayTotalFen) }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("今日流水", style = MaterialTheme.typography.titleMedium)
                    Text("左滑可删除", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (state.expenses.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "还没有新的账单，点击右下角开始记一笔。",
                            modifier = Modifier.padding(18.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(state.expenses, key = { it.id }) { expense ->
                    ExpenseRow(
                        expense = expense,
                        onClick = { onExpenseClick(expense.id) },
                        onDelete = { viewModel.deleteExpense(expense.id) }
                    )
                }
            }
            item { Spacer(Modifier.height(84.dp)) }
        }
    }
}

@Composable
private fun CategoryBreakdown(items: List<CategorySpend>, totalFen: Long) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.tertiaryContainer
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("消费分类", style = MaterialTheme.typography.titleMedium)
            if (items.isEmpty() || totalFen <= 0) {
                Text("记录几笔账单后，这里会显示消费分布。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SimplePieChart(
                        fractions = items.map { it.totalFen.toFloat() / totalFen.toFloat() },
                        modifier = Modifier.size(76.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        items.take(4).forEachIndexed { index, item ->
                            val percent = item.totalFen * 100.0 / totalFen
                            Text(
                                text = "${item.categoryName}  ${"%.0f".format(percent)}% · ${MoneyUtils.formatYuan(item.totalFen)}",
                                color = ChartColors[index % ChartColors.size],
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimplePieChart(fractions: List<Float>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        var start = -90f
        fractions.forEachIndexed { index, fraction ->
            val sweep = fraction * 360f
            drawArc(
                color = ChartColors[index % ChartColors.size],
                startAngle = start,
                sweepAngle = sweep,
                useCenter = true,
                size = Size(size.minDimension, size.minDimension)
            )
            start += sweep
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseRow(expense: Expense, onClick: () -> Unit, onDelete: () -> Unit) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) {
                showDeleteConfirm = true
            }
            false
        }
    )
    val timeText = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(expense.transactionTime))
    val amountText = if (expense.direction == TransactionDirection.INCOME) {
        "+${MoneyUtils.formatYuan(expense.amountFen)}"
    } else {
        "-${MoneyUtils.formatYuan(expense.amountFen)}"
    }
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = {
                showDeleteConfirm = false
                scope.launch { dismissState.reset() }
            },
            title = { Text("确认删除") },
            text = { Text("确定删除「${expense.merchant}」这笔 $amountText 账单吗？删除后无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    scope.launch { dismissState.reset() }
                }) { Text("取消") }
            }
        )
    }
    SwipeToDismissBox(state = dismissState, backgroundContent = {}) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(expense.merchant, style = MaterialTheme.typography.titleSmall)
                    if (expense.productName.isNotBlank()) {
                        Text(expense.productName, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "$timeText · ${expense.categoryName} · ${expense.payMethodLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (expense.direction == TransactionDirection.INCOME) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    }
                )
            }
        }
    }
}
