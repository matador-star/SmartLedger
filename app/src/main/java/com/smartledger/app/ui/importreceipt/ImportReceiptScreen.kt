package com.smartledger.app.ui.importreceipt

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartledger.core.common.money.MoneyUtils
import com.smartledger.core.model.TransactionDirection
import com.smartledger.core.model.TransactionType
import java.util.Locale

/**
 * 账单导入页：选择、显式解析、批次审阅、逐项修正、原子确认。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImportReceiptScreen(
    onDone: () -> Unit,
    onOpenLlmSettings: () -> Unit,
    viewModel: ImportReceiptViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showNewCategory by remember { mutableStateOf(false) }
    var showNewPayment by remember { mutableStateOf(false) }
    var showExtractedText by remember { mutableStateOf(false) }

    LaunchedEffect(state.saved) {
        if (state.saved) onDone()
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(viewModel::selectDocument) }
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        viewModel.selectDocument(uri)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("账单导入") },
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
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ImportSourceCard(
                state = state,
                onPickImage = {
                    imagePicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onPickFile = {
                    filePicker.launch(
                        arrayOf(
                            "image/*",
                            "application/pdf",
                            "text/csv",
                            "application/vnd.ms-excel",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        )
                    )
                },
                onClear = viewModel::clearSelection,
                onParse = viewModel::parseSelected
            )

            if (state.stage == ImportStage.REVIEW || state.stage == ImportStage.SAVING) {
                BatchOverview(state = state, onSelect = viewModel::selectDraft)
                state.selectedDraft?.let { draft ->
                    DraftEditor(
                        state = state,
                        draft = draft,
                        viewModel = viewModel,
                        onNewCategory = { showNewCategory = true },
                        onNewPayment = { showNewPayment = true }
                    )
                }
                if (state.extractedTextPreview.isNotBlank()) {
                    TextButton(onClick = { showExtractedText = !showExtractedText }) {
                        Text(if (showExtractedText) "收起本地提取文本" else "查看本地提取文本")
                    }
                    if (showExtractedText) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                state.extractedTextPreview,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                if (state.structuredImport) {
                    OutlinedButton(
                        onClick = viewModel::runAiCorrection,
                        enabled = state.modelReady && !state.aiCorrecting && state.stage != ImportStage.SAVING,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.aiCorrecting) {
                            CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                            Text("AI 分批纠偏中…", modifier = Modifier.padding(start = 8.dp))
                        } else {
                            Text(if (state.modelReady) "AI 纠偏（不改金额与时间）" else "配置大模型后可 AI 纠偏")
                        }
                    }
                }
                Button(
                    onClick = viewModel::confirmBatch,
                    enabled = state.stage != ImportStage.SAVING && !state.aiCorrecting && state.drafts.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.stage == ImportStage.SAVING) "正在入库…" else "确认 ${state.drafts.size} 笔并入库")
                }
            }

            if (state.message.isNotBlank()) {
                ImportFeedbackBanner(state.message, state.messageType)
            }
            Spacer(Modifier.height(28.dp))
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

/** 蓝色成功块、红色错误块和普通进度块，明确区分“解析完成”与“已正式入库”。 @author liujunjie */
@Composable
private fun ImportFeedbackBanner(message: String, type: ImportMessageType) {
    val containerColor: Color
    val contentColor: Color
    val icon = when (type) {
        ImportMessageType.SUCCESS -> {
            containerColor = Color(0xFFD8EAFE)
            contentColor = Color(0xFF0B57D0)
            Icons.Default.CheckCircle
        }
        ImportMessageType.ERROR -> {
            containerColor = MaterialTheme.colorScheme.errorContainer
            contentColor = MaterialTheme.colorScheme.onErrorContainer
            Icons.Default.ErrorOutline
        }
        ImportMessageType.INFO -> {
            containerColor = MaterialTheme.colorScheme.secondaryContainer
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            Icons.Default.Info
        }
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = contentColor)
            Text(message, color = contentColor, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ImportSourceCard(
    state: ImportUiState,
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
    onClear: () -> Unit,
    onParse: () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("导入来源", style = MaterialTheme.typography.titleMedium)
            Text(state.modelStatus, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPickImage, enabled = state.stage != ImportStage.PARSING, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Text("相册图片", modifier = Modifier.padding(start = 6.dp))
                }
                OutlinedButton(onClick = onPickFile, enabled = state.stage != ImportStage.PARSING, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Text("文件", modifier = Modifier.padding(start = 6.dp))
                }
            }
            state.document?.let { document ->
                HorizontalDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(document.displayName, fontWeight = FontWeight.Medium)
                        val size = document.sizeBytes?.let(::formatFileSize).orEmpty()
                        Text("${document.kind.label}${if (size.isBlank()) "" else " · $size"}", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = onClear, enabled = state.stage != ImportStage.PARSING) { Text("移除") }
                }
                Button(
                    onClick = onParse,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.stage != ImportStage.PARSING && state.stage != ImportStage.SAVING
                ) {
                    if (state.stage == ImportStage.PARSING) {
                        CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp)
                        Text("解析中…", modifier = Modifier.padding(start = 8.dp))
                    } else {
                        Text(if (state.stage == ImportStage.REVIEW) "重新解析" else "开始解析")
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchOverview(state: ImportUiState, onSelect: (Int) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.76f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("批次概览", style = MaterialTheme.typography.titleMedium)
                    Text("${state.drafts.size} 笔 · ${state.parserLabel}", style = MaterialTheme.typography.bodySmall)
                }
                val expenseFen = state.drafts.filter { it.direction == TransactionDirection.EXPENSE }
                    .sumOf { runCatching { MoneyUtils.yuanToFen(it.amountYuan) }.getOrDefault(0) }
                Text("支出 ${MoneyUtils.formatYuan(expenseFen)}", fontWeight = FontWeight.SemiBold)
            }
            state.batchWarnings.forEach { warning ->
                Text("• $warning", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            state.drafts.forEachIndexed { index, draft ->
                val selected = index == state.selectedIndex
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { onSelect(index) },
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${index + 1}", modifier = Modifier.padding(end = 10.dp), fontWeight = FontWeight.Bold)
                        Column(Modifier.weight(1f)) {
                            Text(draft.merchant.ifBlank { "未知对方" }, maxLines = 1)
                            Text(
                                "${draft.transactionTimeText} · ${draft.transactionType.label}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            (if (draft.direction == TransactionDirection.EXPENSE) "−" else "+") +
                                MoneyUtils.formatYuan(runCatching { MoneyUtils.yuanToFen(draft.amountYuan) }.getOrDefault(0)),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DraftEditor(
    state: ImportUiState,
    draft: ImportTransactionDraft,
    viewModel: ImportReceiptViewModel,
    onNewCategory: () -> Unit,
    onNewPayment: () -> Unit
) {
    var categoryExpanded by remember(draft.id) { mutableStateOf(false) }
    var paymentExpanded by remember(draft.id) { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("修正第 ${state.selectedIndex + 1} 笔", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = viewModel::previousDraft, enabled = state.selectedIndex > 0) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "上一笔")
                }
                Text("${state.selectedIndex + 1}/${state.drafts.size}")
                IconButton(onClick = viewModel::nextDraft, enabled = state.selectedIndex < state.drafts.lastIndex) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "下一笔")
                }
            }
            if (draft.sourceReference.isNotBlank()) {
                Text("来源：${draft.sourceReference}", style = MaterialTheme.typography.bodySmall)
            }
            draft.warnings.forEach { warning ->
                Text("• $warning", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Text("资金方向", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionDirection.entries.forEach { direction ->
                    FilterChip(
                        selected = draft.direction == direction,
                        onClick = { viewModel.updateDirection(direction) },
                        label = { Text(direction.label) }
                    )
                }
            }
            Text("交易类型", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { type ->
                    FilterChip(
                        selected = draft.transactionType == type,
                        onClick = { viewModel.updateTransactionType(type) },
                        label = { Text(type.label) }
                    )
                }
            }
            OutlinedTextField(
                value = draft.amountYuan,
                onValueChange = viewModel::updateAmount,
                label = { Text("金额（${draft.currency}）") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = draft.merchant,
                onValueChange = viewModel::updateMerchant,
                label = { Text("交易对方/商户") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = draft.productName,
                onValueChange = viewModel::updateProduct,
                label = { Text("商品/服务") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = draft.transactionTimeText,
                onValueChange = viewModel::updateTime,
                label = { Text("交易时间") },
                supportingText = { Text("格式：yyyy-MM-dd HH:mm") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            val categoryLabel = state.categories.firstOrNull { it.id == draft.categoryId }?.name ?: "请选择分类"
            ExposedDropdownMenuBox(expanded = categoryExpanded, onExpandedChange = { categoryExpanded = it }) {
                OutlinedTextField(
                    value = categoryLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("分类") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                    state.categories.forEach { category ->
                        DropdownMenuItem(text = { Text(category.name) }, onClick = {
                            viewModel.updateCategory(category.id)
                            categoryExpanded = false
                        })
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("新增分类") },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                        onClick = {
                            categoryExpanded = false
                            onNewCategory()
                        }
                    )
                }
            }
            ExposedDropdownMenuBox(expanded = paymentExpanded, onExpandedChange = { paymentExpanded = it }) {
                OutlinedTextField(
                    value = draft.payMethodLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("支付方式") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(paymentExpanded) },
                    modifier = Modifier.menuAnchor().fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = paymentExpanded, onDismissRequest = { paymentExpanded = false }) {
                    state.paymentSources.forEach { source ->
                        DropdownMenuItem(text = { Text(source.name) }, onClick = {
                            viewModel.updatePayment(source)
                            paymentExpanded = false
                        })
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("新增支付方式") },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                        onClick = {
                            paymentExpanded = false
                            onNewPayment()
                        }
                    )
                }
            }
            OutlinedTextField(
                value = draft.note,
                onValueChange = viewModel::updateNote,
                label = { Text("备注") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("原始置信度 ${draft.confidence}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = viewModel::removeSelectedDraft) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Text("移除此笔")
                }
            }
        }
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

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> String.format(Locale.CHINA, "%.1f MB", bytes / 1024f / 1024f)
    bytes >= 1024 -> String.format(Locale.CHINA, "%.1f KB", bytes / 1024f)
    else -> "$bytes B"
}
