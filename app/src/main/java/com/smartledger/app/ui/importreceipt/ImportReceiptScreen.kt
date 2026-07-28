package com.smartledger.app.ui.importreceipt

import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartledger.core.model.TransactionDirection

/**
 * 方法描述:图片导入页（默认大模型，可切本地规则）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.4.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.0      新增页面
 * 2026/7/22    liujunjie   v1.4.0      去除 OCR 入口语义
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImportReceiptScreen(
    onDone: () -> Unit,
    onOpenLlmSettings: () -> Unit,
    viewModel: ImportReceiptViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var categoryExpanded by remember { mutableStateOf(false) }
    var paymentExpanded by remember { mutableStateOf(false) }
    var showNewCategory by remember { mutableStateOf(false) }
    var showNewPayment by remember { mutableStateOf(false) }

    LaunchedEffect(state.saved) {
        if (state.saved) onDone()
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bitmap = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
        viewModel.analyzeBitmap(bitmap)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("图片导入") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("解析方式", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.mode == ImportParseMode.RULE,
                    onClick = { viewModel.setMode(ImportParseMode.RULE) },
                    label = { Text("本地规则") }
                )
                FilterChip(
                    selected = state.mode == ImportParseMode.LLM,
                    onClick = { viewModel.setMode(ImportParseMode.LLM) },
                    label = { Text("大模型") }
                )
            }
            if (state.mode == ImportParseMode.LLM) {
                Text(viewModel.llmHint(), style = MaterialTheme.typography.bodySmall)
                Button(onClick = onOpenLlmSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("配置大模型 API")
                }
            }
            Button(
                onClick = {
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.loading
            ) {
                Text(if (state.loading) "识别中…" else "选择图片")
            }
            if (state.multiCount > 1) {
                Text("识别到 ${state.multiCount} 笔，确认后全部入库", style = MaterialTheme.typography.bodyMedium)
            }
            if (state.ocrText.isNotBlank()) {
                Text("识别原文（已脱敏传输）", style = MaterialTheme.typography.titleSmall)
                Text(state.ocrText.take(800), style = MaterialTheme.typography.bodySmall)
            }
            Text("方向", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionDirection.entries.forEach { d ->
                    FilterChip(
                        selected = state.direction == d,
                        onClick = { viewModel.onDirectionChange(d) },
                        label = { Text(d.label) }
                    )
                }
            }
            OutlinedTextField(
                value = state.amountYuan,
                onValueChange = viewModel::onAmountChange,
                label = { Text("金额（元）") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )
            OutlinedTextField(
                value = state.merchant,
                onValueChange = viewModel::onMerchantChange,
                label = { Text("对方/商户") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = state.productName,
                onValueChange = viewModel::onProductChange,
                label = { Text("商品/服务") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            val categoryLabel = state.categories.firstOrNull { it.id == state.categoryId }?.name ?: "请选择分类"
            ExposedDropdownMenuBox(
                expanded = categoryExpanded,
                onExpandedChange = { categoryExpanded = it }
            ) {
                OutlinedTextField(
                    value = categoryLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("分类") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = categoryExpanded,
                    onDismissRequest = { categoryExpanded = false }
                ) {
                    state.categories.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(category.name) },
                            onClick = {
                                viewModel.onCategoryChange(category.id)
                                categoryExpanded = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("新增分类") },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                        onClick = {
                            categoryExpanded = false
                            showNewCategory = true
                        }
                    )
                }
            }
            ExposedDropdownMenuBox(
                expanded = paymentExpanded,
                onExpandedChange = { paymentExpanded = it }
            ) {
                OutlinedTextField(
                    value = state.payMethodLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("支付方式") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(paymentExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = paymentExpanded,
                    onDismissRequest = { paymentExpanded = false }
                ) {
                    state.paymentSources.forEach { source ->
                        DropdownMenuItem(
                            text = { Text(source.name) },
                            onClick = {
                                viewModel.onPaymentSourceChange(source)
                                paymentExpanded = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("新增支付方式") },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                        onClick = {
                            paymentExpanded = false
                            showNewPayment = true
                        }
                    )
                }
            }
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::onNoteChange,
                label = { Text("备注") },
                modifier = Modifier.fillMaxWidth()
            )
            if (state.confidence > 0) {
                Text("置信度 ${state.confidence}", style = MaterialTheme.typography.bodySmall)
            }
            if (state.message.isNotBlank()) {
                Text(state.message, color = MaterialTheme.colorScheme.primary)
            }
            Button(
                onClick = viewModel::confirmSave,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.loading && state.amountYuan.isNotBlank()
            ) {
                Text("确认保存")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showNewCategory) {
        ImportNewCatalogDialog(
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
        ImportNewCatalogDialog(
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

@Composable
private fun ImportNewCatalogDialog(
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
