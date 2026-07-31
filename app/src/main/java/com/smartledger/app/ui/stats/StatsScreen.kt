package com.smartledger.app.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartledger.app.stats.NamedAmount
import com.smartledger.app.ui.theme.CompactTopBar
import com.smartledger.app.ui.theme.GlassCard
import com.smartledger.core.common.money.MoneyUtils
import com.smartledger.core.common.money.CurrencyUtils
import com.smartledger.core.model.Expense
import com.smartledger.core.model.TransactionDirection
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

/**
 * Statistics dashboard with a compact period navigator and multi-dimensional
 * local analysis. All amounts shown here use the selected period's same query.
 *
 * @author liujunjie
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    onExpenseClick: (String) -> Unit = {},
    onOpenCleanup: () -> Unit = {},
    viewModel: StatsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDayPicker by remember { mutableStateOf(false) }
    var showRangePicker by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            CompactTopBar(
                title = "统计分析",
                subtitle = "多维了解每一笔收支",
                prominent = true
            )
        }
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PeriodNavigator(
                    state = state,
                    onPeriodSelected = { period ->
                        if (period == StatsPeriod.CUSTOM) showRangePicker = true
                        else viewModel.setPeriod(period)
                    },
                    onMove = viewModel::movePeriod,
                    onPickDate = {
                        if (state.period == StatsPeriod.DAY) showDayPicker = true
                        else showRangePicker = true
                    }
                )
            }
            item { OverviewCard(state, viewModel::setTransactionFilter) }
            item {
                OutlinedButton(onClick = onOpenCleanup, modifier = Modifier.fillMaxWidth()) {
                    Text("预览脏数据清理")
                }
            }
            val analysisLabel = if (state.analysisDirection == TransactionDirection.INCOME) "收入" else "支出"
            item { TrendCard(analysisLabel, state.analysis?.dailyTrend.orEmpty()) }
            item {
                Text(
                    "${analysisLabel}分布",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            item {
                DistributionCard(
                    title = if (state.analysisDirection == TransactionDirection.INCOME) "收入分类" else "消费分类",
                    subtitle = if (state.analysisDirection == TransactionDirection.INCOME) "收入主要来自哪里" else "钱主要花在了哪里",
                    items = state.analysis?.categoryBreakdown.orEmpty()
                )
            }
            item {
                DistributionCard(
                    title = if (state.analysisDirection == TransactionDirection.INCOME) "收款方式" else "支付方式",
                    subtitle = if (state.analysisDirection == TransactionDirection.INCOME) "银行卡、微信等入账方式占比" else "支付宝、微信、银行卡等来源占比",
                    items = state.analysis?.paymentBreakdown.orEmpty(),
                    colorShift = 2
                )
            }
            item {
                DistributionCard(
                    title = if (state.analysisDirection == TransactionDirection.INCOME) "入账时段" else "消费时段",
                    subtitle = "夜间包含 23:00–06:00",
                    items = state.analysis?.hourBuckets.orEmpty(),
                    colorShift = 4
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (state.period == StatsPeriod.DAY) "当日明细" else "本期账单明细",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TransactionListFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = state.transactionFilter == filter,
                                onClick = { viewModel.setTransactionFilter(filter) },
                                label = { Text(filter.label) }
                            )
                        }
                    }
                }
            }
            val visibleTransactions = state.transactions.filter { transaction ->
                when (state.transactionFilter) {
                    TransactionListFilter.ALL -> true
                    TransactionListFilter.EXPENSE -> transaction.direction == TransactionDirection.EXPENSE
                    TransactionListFilter.INCOME -> transaction.direction == TransactionDirection.INCOME
                }
            }
            if (visibleTransactions.isEmpty()) {
                item { EmptyCard("当前周期没有${state.transactionFilter.takeIf { it != TransactionListFilter.ALL }?.label.orEmpty()}账单") }
            } else {
                val groups = visibleTransactions.groupBy { transaction ->
                    Instant.ofEpochMilli(transaction.transactionTime)
                        .atZone(ZoneId.systemDefault()).toLocalDate()
                }
                groups.forEach { (date, transactions) ->
                    if (state.period != StatsPeriod.DAY) {
                        item(key = "date-$date") {
                            val summaryDirection = if (state.transactionFilter == TransactionListFilter.INCOME) {
                                TransactionDirection.INCOME
                            } else {
                                TransactionDirection.EXPENSE
                            }
                            val amount = transactions
                                .filter { it.direction == summaryDirection }
                                .sumOf { it.statisticsAmountFen }
                            Text(
                                "${date.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA))} · ${transactions.size}笔 · ${summaryDirection.label}${MoneyUtils.formatYuan(amount)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(transactions, key = { it.id }) { transaction ->
                        DailyTransactionCard(
                            transaction = transaction,
                            onClick = { onExpenseClick(transaction.id) }
                        )
                    }
                }
            }
            item { InsightCard(state, viewModel::requestLlmSummary) }
            item { Spacer(modifier = Modifier.height(104.dp)) }
        }
    }

    if (showDayPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = StatsDateRanges.localStartToPickerDate(state.startInclusive)
        )
        DatePickerDialog(
            onDismissRequest = { showDayPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let(viewModel::setDayFromPicker)
                    showDayPicker = false
                }) { Text("查看这一天") }
            },
            dismissButton = { TextButton(onClick = { showDayPicker = false }) { Text("取消") } }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showRangePicker) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = StatsDateRanges.localStartToPickerDate(state.startInclusive),
            initialSelectedEndDateMillis = StatsDateRanges.localStartToPickerDate(state.endExclusive - 1)
        )
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedStartDateMillis != null && pickerState.selectedEndDateMillis != null,
                    onClick = {
                        val start = pickerState.selectedStartDateMillis
                        val end = pickerState.selectedEndDateMillis
                        if (start != null && end != null) viewModel.setCustomRangeFromPicker(start, end)
                        showRangePicker = false
                    }
                ) { Text("应用区间") }
            },
            dismissButton = { TextButton(onClick = { showRangePicker = false }) { Text("取消") } }
        ) {
            DateRangePicker(state = pickerState, modifier = Modifier.height(520.dp))
        }
    }
}

@Composable
private fun PeriodNavigator(
    state: StatsUiState,
    onPeriodSelected: (StatsPeriod) -> Unit,
    onMove: (Int) -> Unit,
    onPickDate: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    OutlinedButton(onClick = { expanded = true }) {
                        Text(state.period.label)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = "切换统计周期")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        StatsPeriod.entries.forEach { period ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        period.label,
                                        fontWeight = if (period == state.period) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    expanded = false
                                    onPeriodSelected(period)
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = { onMove(-1) }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "上一周期")
                }
                IconButton(onClick = { onMove(1) }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "下一周期")
                }
            }
            Surface(
                onClick = onPickDate,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.66f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(periodRangeLabel(state), style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (state.period == StatsPeriod.DAY) "点此选择任意日期" else "点此自定义日期范围",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewCard(
    state: StatsUiState,
    onFilterSelected: (TransactionListFilter) -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.primaryContainer
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("收支总览", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    "${state.transactions.size} 笔",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OverviewMetric(
                    label = "支出",
                    amountFen = state.expenseFen,
                    color = MaterialTheme.colorScheme.tertiary,
                    selected = state.transactionFilter == TransactionListFilter.EXPENSE,
                    onClick = { onFilterSelected(TransactionListFilter.EXPENSE) },
                    modifier = Modifier.weight(1f)
                )
                OverviewMetric(
                    label = "收入",
                    amountFen = state.incomeFen,
                    color = MaterialTheme.colorScheme.primary,
                    selected = state.transactionFilter == TransactionListFilter.INCOME,
                    onClick = { onFilterSelected(TransactionListFilter.INCOME) },
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            val balance = state.incomeFen - state.expenseFen
            Text(
                "本期结余  ${if (balance >= 0) "+" else "−"}${MoneyUtils.formatYuan(kotlin.math.abs(balance))}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (balance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
private fun OverviewMetric(
    label: String,
    amountFen: Long,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) color.copy(alpha = 0.12f) else Color.Transparent
    ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            MoneyUtils.formatYuan(amountFen),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
    }
}

@Composable
private fun TrendCard(directionLabel: String, points: List<NamedAmount>) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("${directionLabel}趋势", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (points.isEmpty() || points.none { it.amountFen > 0 }) {
                Text(
                    "当前周期暂无${directionLabel}趋势",
                    modifier = Modifier.padding(vertical = 28.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val lineColor = MaterialTheme.colorScheme.primary
                val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                Canvas(modifier = Modifier.fillMaxWidth().height(142.dp)) {
                    val chartBottom = size.height - 8.dp.toPx()
                    val chartTop = 8.dp.toPx()
                    repeat(3) { row ->
                        val y = chartTop + (chartBottom - chartTop) * row / 2f
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                    val maxValue = max(1L, points.maxOf { it.amountFen }).toFloat()
                    val divisor = max(1, points.lastIndex)
                    val coordinates = points.mapIndexed { index, point ->
                        val x = if (points.size == 1) size.width / 2f else size.width * index / divisor
                        val y = chartBottom - (chartBottom - chartTop) * (point.amountFen / maxValue)
                        Offset(x, y)
                    }
                    coordinates.zipWithNext().forEach { (start, end) ->
                        drawLine(lineColor, start, end, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    }
                    coordinates.forEach { point -> drawCircle(lineColor, radius = 3.5.dp.toPx(), center = point) }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(points.first().name, style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.weight(1f))
                    if (points.size > 2) Text(points[points.size / 2].name, style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.weight(1f))
                    Text(points.last().name, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun DistributionCard(
    title: String,
    subtitle: String,
    items: List<NamedAmount>,
    colorShift: Int = 0
) {
    val segments = compactSegments(items)
    val total = segments.sumOf { it.amountFen }
    val palette = chartPalette().let { colors -> List(colors.size) { colors[(it + colorShift) % colors.size] } }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (total <= 0L) {
                Text(
                    "当前周期暂无可展示数据",
                    modifier = Modifier.padding(vertical = 22.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(modifier = Modifier.size(116.dp)) {
                        var startAngle = -90f
                        segments.forEachIndexed { index, item ->
                            val sweep = item.amountFen.toFloat() / total.toFloat() * 360f
                            drawArc(
                                color = palette[index % palette.size],
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }
                    Spacer(modifier = Modifier.width(18.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        segments.forEachIndexed { index, item ->
                            LegendRow(
                                item = item,
                                totalFen = total,
                                color = palette[index % palette.size]
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendRow(item: NamedAmount, totalFen: Long, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            item.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            "${item.amountFen * 100 / totalFen}%",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun InsightCard(state: StatsUiState, onRequestAi: () -> Unit) {
    val analysis = state.analysis
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.tertiaryContainer
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("消费洞察", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Text("规则洞察", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (analysis?.ruleInsights.isNullOrEmpty()) {
                Text("数据积累后，这里会总结结构、时段和高频消费。", style = MaterialTheme.typography.bodyMedium)
            } else {
                analysis?.ruleInsights.orEmpty().forEach { insight ->
                    Text("• $insight", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (!analysis?.topMerchants.isNullOrEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                RankedInsight("高频商户", analysis?.topMerchants.orEmpty())
            }
            if (!analysis?.topProducts.isNullOrEmpty()) {
                RankedInsight("商品偏好", analysis?.topProducts.orEmpty())
            }
            Button(
                onClick = onRequestAi,
                enabled = !state.llmLoading && analysis != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (state.llmLoading) "正在生成深度分析…" else "AI 深度分析")
            }
            if (state.llmSummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f)
                ) {
                    Text(state.llmSummary, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (state.message.isNotBlank()) {
                Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun RankedInsight(title: String, items: List<NamedAmount>) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        items.take(3).forEachIndexed { index, item ->
            Text(
                "${index + 1}. ${item.name} · ${item.count} 笔 · ${MoneyUtils.formatYuan(item.amountFen)}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailyTransactionCard(transaction: Expense, onClick: () -> Unit) {
    val zoneId = ZoneId.systemDefault()
    val time = remember(transaction.transactionTime) {
        Instant.ofEpochMilli(transaction.transactionTime).atZone(zoneId).format(DateTimeFormatter.ofPattern("HH:mm"))
    }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Icon(
                    Icons.Default.ReceiptLong,
                    contentDescription = null,
                    modifier = Modifier.padding(9.dp),
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(transaction.merchant.ifBlank { "未命名账单" }, style = MaterialTheme.typography.titleSmall)
                val detail = listOf(
                    time,
                    transaction.categoryName,
                    transaction.payMethodLabel,
                    if (transaction.excludedFromStatistics) "不计入统计" else ""
                )
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                "${if (transaction.direction == TransactionDirection.INCOME) "+" else "−"}${if (transaction.currency == "CNY") MoneyUtils.formatYuan(transaction.amountFen) else CurrencyUtils.format(transaction.amountFen, transaction.currency)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (transaction.direction == TransactionDirection.INCOME) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.tertiary
                }
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = "编辑账单",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyCard(message: String) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            message,
            modifier = Modifier.padding(22.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun chartPalette(): List<Color> = listOf(
    MaterialTheme.colorScheme.primary,
    MaterialTheme.colorScheme.tertiary,
    MaterialTheme.colorScheme.secondary,
    MaterialTheme.colorScheme.primary.copy(alpha = 0.62f),
    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.62f),
    MaterialTheme.colorScheme.secondary.copy(alpha = 0.62f)
)

private fun compactSegments(items: List<NamedAmount>): List<NamedAmount> {
    val populated = items.filter { it.amountFen > 0 }.sortedByDescending { it.amountFen }
    if (populated.size <= 5) return populated
    val visible = populated.take(4)
    val rest = populated.drop(4)
    return visible + NamedAmount("其他", rest.sumOf { it.amountFen }, rest.sumOf { it.count })
}

private fun periodRangeLabel(state: StatsUiState): String {
    val zoneId = ZoneId.systemDefault()
    val start = Instant.ofEpochMilli(state.startInclusive).atZone(zoneId).toLocalDate()
    val end = Instant.ofEpochMilli(state.endExclusive).atZone(zoneId).toLocalDate().minusDays(1)
    val full = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)
    return when (state.period) {
        StatsPeriod.DAY -> start.format(DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA))
        StatsPeriod.WEEK -> "${start.format(full)} – ${end.format(full)}"
        StatsPeriod.MONTH -> start.format(DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA))
        StatsPeriod.QUARTER -> "${start.year}年 第${(start.monthValue - 1) / 3 + 1}季度"
        StatsPeriod.YEAR -> "${start.year}年"
        StatsPeriod.CUSTOM -> "${start.format(full)} – ${end.format(full)}"
    }
}
