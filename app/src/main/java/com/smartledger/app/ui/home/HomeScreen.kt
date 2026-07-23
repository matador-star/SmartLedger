package com.smartledger.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.smartledger.core.common.money.MoneyUtils
import com.smartledger.core.model.CategorySpend
import com.smartledger.core.model.Expense
import com.smartledger.core.model.TransactionDirection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private val ChartColors = listOf(
    Color(0xFF1B6B4A),
    Color(0xFF2F80ED),
    Color(0xFFF2994A),
    Color(0xFFEB5757),
    Color(0xFF9B51E0),
    Color(0xFF27AE60)
)

/**
 * 方法描述:首页——今日消费与分类占比
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增页面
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("智能记账") },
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
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("今日消费", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = MoneyUtils.formatYuan(state.todayTotalFen),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "共 ${state.todayCount} 笔",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            item {
                CategoryBreakdown(
                    items = state.categorySpend,
                    totalFen = state.todayTotalFen
                )
            }
            item {
                Text("今日明细", style = MaterialTheme.typography.titleMedium)
            }
            items(state.expenses, key = { it.id }) { expense ->
                ExpenseRow(
                    expense = expense,
                    onClick = { onExpenseClick(expense.id) },
                    onDelete = { viewModel.deleteExpense(expense.id) }
                )
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

/**
 * 方法描述:分类占比饼图与列表
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增组件
 */
@Composable
private fun CategoryBreakdown(items: List<CategorySpend>, totalFen: Long) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("分类占比", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            if (items.isEmpty() || totalFen <= 0) {
                Text("暂无数据", style = MaterialTheme.typography.bodyMedium)
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SimplePieChart(
                        fractions = items.map { it.totalFen.toFloat() / totalFen.toFloat() },
                        modifier = Modifier.size(120.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items.forEachIndexed { index, item ->
                            val percent = item.totalFen * 100.0 / totalFen
                            Text(
                                text = "${item.categoryName}  ${"%.0f".format(percent)}%  ${MoneyUtils.formatYuan(item.totalFen)}",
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

/**
 * 方法描述:简易饼图绘制
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增组件
 */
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

/**
 * 方法描述:单笔消费行，左滑后弹出删除确认再执行删除
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/23
 * @version: v1.0.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增组件
 * 2026/7/23    liujunjie   v1.0.1      左滑删除增加确认弹窗
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseRow(expense: Expense, onClick: () -> Unit, onDelete: () -> Unit) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) {
                showDeleteConfirm = true
                false
            } else {
                false
            }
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
            text = {
                Text("确定删除「${expense.merchant}」这笔 $amountText 账单吗？删除后无法恢复。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        scope.launch { dismissState.reset() }
                    }
                ) {
                    Text("取消")
                }
            }
        )
    }
    SwipeToDismissBox(state = dismissState, backgroundContent = {}) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(expense.merchant, style = MaterialTheme.typography.titleMedium)
                    if (expense.productName.isNotBlank()) {
                        Text(expense.productName, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        "$timeText · ${expense.direction.label} · ${expense.categoryName} · ${expense.payMethodLabel}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (expense.direction == TransactionDirection.INCOME) {
                        Color(0xFF1B6B4A)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        }
    }
}
