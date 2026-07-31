package com.smartledger.app.ui.detail

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartledger.core.model.TransactionDirection
import com.smartledger.core.common.money.CurrencyUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 方法描述:账单明细页（金额强调、商品、日期时间选择、分类/支付下拉）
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
 * 2026/7/22    liujunjie   v1.4.0      重做明细交互与时间选择
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpenseDetailScreen(
    expenseId: String,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: ExpenseDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var catExpanded by remember { mutableStateOf(false) }
    var payExpanded by remember { mutableStateOf(false) }
    var showNewCategory by remember { mutableStateOf(false) }
    var showNewPayment by remember { mutableStateOf(false) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var currencyExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(expenseId) { viewModel.load(expenseId) }
    LaunchedEffect(state.deleted) { if (state.deleted) onBack() }
    LaunchedEffect(state.saved) {
        if (state.saved) {
            vibrateSaveConfirmation(context)
            val feedbackJob = launch {
                snackbarHostState.showSnackbar(
                    message = "账单已保存，正在返回上级页面",
                    duration = SnackbarDuration.Indefinite
                )
            }
            delay(750)
            feedbackJob.cancel()
            onSaved()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("账单明细") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        val loading = state.expense == null && !state.deleted
        if (loading) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            ) {
                Text("加载中…")
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(20.dp)
                ) {
                    Text(
                        state.merchant.ifBlank { "未知商户" },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text("${state.payMethodLabel} · 已入账", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Text("金额", style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(
                        value = state.amountYuan,
                        onValueChange = viewModel::onAmountChange,
                        modifier = Modifier.fillMaxWidth(),
                        prefix = { Text("${CurrencyUtils.spec(state.currency).symbol} ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    ExposedDropdownMenuBox(
                        expanded = currencyExpanded,
                        onExpandedChange = { currencyExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = "${state.currency} · ${CurrencyUtils.spec(state.currency).label}",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("原币币种") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(currencyExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = currencyExpanded,
                            onDismissRequest = { currencyExpanded = false }
                        ) {
                            CurrencyUtils.commonCurrencies.forEach { currency ->
                                DropdownMenuItem(
                                    text = { Text("${currency.code} · ${currency.label}") },
                                    onClick = {
                                        viewModel.onCurrencyChange(currency.code)
                                        currencyExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    if (state.currency != "CNY") {
                        Text(
                            text = when {
                                state.exchangeRateLoading -> "正在换算人民币…"
                                state.convertedAmountYuan.isNotBlank() ->
                                    "参考折合 ¥${state.convertedAmountYuan}" +
                                        state.exchangeRateDate?.let { " · $it 汇率" }.orEmpty()
                                else -> "暂无参考汇率，不计入人民币统计"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = viewModel::refreshExchangeRate) {
                            Text("重新换算")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TransactionDirection.entries.forEach { d ->
                            FilterChip(
                                selected = state.direction == d,
                                onClick = { viewModel.onDirectionChange(d) },
                                label = { Text(d.label) }
                            )
                        }
                    }
                }

                Text("交易凭证", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = state.merchant,
                    onValueChange = viewModel::onMerchantChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("商户（收款方 / 商家）") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = state.productName,
                    onValueChange = viewModel::onProductChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("商品 / 服务（可选）") },
                    singleLine = true
                )
                if (state.productName.isBlank()) {
                    Text(
                        "未识别到购买内容，补充后可获得更准确的统计",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDate = true },
                        modifier = Modifier.weight(1f)
                    ) { Text("日期 ${state.dateText}") }
                    OutlinedButton(
                        onClick = { showTime = true },
                        modifier = Modifier.weight(1f)
                    ) { Text("时间 ${state.timeOfDayText}") }
                }

                Text("分类与支付", style = MaterialTheme.typography.titleMedium)
                val catLabel =
                    state.categories.firstOrNull { it.id == state.categoryId }?.name ?: "分类"
                ExposedDropdownMenuBox(
                    expanded = catExpanded,
                    onExpandedChange = { catExpanded = it }
                ) {
                    OutlinedTextField(
                        value = catLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("分类") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(catExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = catExpanded,
                        onDismissRequest = { catExpanded = false }
                    ) {
                        state.categories.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.name) },
                                onClick = {
                                    viewModel.onCategoryChange(c.id)
                                    catExpanded = false
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("新增分类") },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                            onClick = {
                                catExpanded = false
                                showNewCategory = true
                            }
                        )
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = payExpanded,
                    onExpandedChange = { payExpanded = it }
                ) {
                    OutlinedTextField(
                        value = state.payMethodLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("支付方式") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(payExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = payExpanded,
                        onDismissRequest = { payExpanded = false }
                    ) {
                        // 已配置的支付方式即为可用项，不再提供“关闭但仍保留”的状态。
                        state.paymentSources.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(p.name) },
                                onClick = {
                                    viewModel.onPaymentSourceChange(p.id, p.name)
                                    payExpanded = false
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("新增支付方式") },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                            onClick = {
                                payExpanded = false
                                showNewPayment = true
                            }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("不计入收支统计", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "账单仍会保留在明细中，但不进入首页、月账单和统计分析",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.excludedFromStatistics,
                        onCheckedChange = viewModel::onExcludedFromStatisticsChange
                    )
                }
                OutlinedTextField(
                    value = state.note,
                    onValueChange = viewModel::onNoteChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("备注") },
                    minLines = 2
                )
                if (state.message.isNotBlank()) {
                    Text(state.message, color = MaterialTheme.colorScheme.primary)
                }
                Button(
                    onClick = viewModel::save,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.saved
                ) {
                    Text(if (state.saved) "保存成功" else "保存并返回上级页面")
                }
                Button(
                    onClick = viewModel::delete,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) { Text("删除此笔") }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    if (showDate) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = state.transactionTime)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let(viewModel::onDatePicked)
                    showDate = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text("取消") }
            }
        ) { DatePicker(state = picker) }
    }
    if (showTime) {
        val tp = rememberTimePickerState(
            initialHour = state.hour,
            initialMinute = state.minute,
            is24Hour = true
        )
        Dialog(onDismissRequest = { showTime = false }) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("选择时间", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                TimePicker(state = tp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showTime = false }) { Text("取消") }
                    TextButton(onClick = {
                        viewModel.onTimePicked(tp.hour, tp.minute)
                        showTime = false
                    }) { Text("确定") }
                }
            }
        }
    }

    if (showNewCategory) {
        DetailNewCatalogDialog(
            title = "新增分类",
            label = "分类名称",
            onDismiss = { showNewCategory = false },
            onConfirm = {
                viewModel.addCategory(it)
                showNewCategory = false
            }
        )
    }
    if (showNewPayment) {
        DetailNewCatalogDialog(
            title = "新增支付方式",
            label = "支付方式名称",
            onDismiss = { showNewPayment = false },
            onConfirm = {
                viewModel.addPaymentSource(it)
                showNewPayment = false
            }
        )
    }
}

/** 保存成功时触发一次明确的系统级短震动。 @author liujunjie */
private fun vibrateSaveConfirmation(context: Context) {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    } ?: return
    if (!vibrator.hasVibrator()) return
    vibrator.vibrate(
        VibrationEffect.createOneShot(
            60L,
            VibrationEffect.DEFAULT_AMPLITUDE
        )
    )
}

@Composable
private fun DetailNewCatalogDialog(
    title: String,
    label: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(label) },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
