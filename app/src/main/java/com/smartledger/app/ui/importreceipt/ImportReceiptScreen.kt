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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartledger.core.model.PayMethod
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
            Text("支付方式", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PayMethod.entries.forEach { m ->
                    FilterChip(
                        selected = state.payMethod == m,
                        onClick = { viewModel.onPayMethodChange(m) },
                        label = { Text(m.label) }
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
}
