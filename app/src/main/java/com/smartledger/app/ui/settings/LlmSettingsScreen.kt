package com.smartledger.app.ui.settings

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartledger.app.llm.LlmProfile
import com.smartledger.app.llm.LlmProtocol

/**
 * 模型配置列表与编辑器。列表只显示密钥已配置状态，绝不回显明文。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LlmSettingsScreen(
    onBack: () -> Unit,
    onOpenLogs: () -> Unit,
    viewModel: LlmSettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<LlmProfile?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(if (state.editorVisible) "编辑模型" else "模型 API") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = if (state.editorVisible) viewModel::closeEditor else onBack) {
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
            if (state.editorVisible) {
                ProfileEditor(state, viewModel)
            } else {
                Text(
                    "可同时保存多套配置。导入时自动使用默认配置；未配置模型时回落本地规则。",
                    style = MaterialTheme.typography.bodyMedium
                )
                state.profiles.forEach { profile ->
                    ProfileCard(
                        profile = profile,
                        testing = state.testingId == profile.id,
                        onTest = { viewModel.test(profile.id) },
                        onEdit = { viewModel.startEdit(profile.id) },
                        onDefault = { viewModel.setDefault(profile.id) },
                        onDelete = { pendingDelete = profile }
                    )
                }
                if (state.profiles.isEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("还没有模型配置", style = MaterialTheme.typography.titleMedium)
                            Text("添加后可验证端点、鉴权和模型是否有效。")
                        }
                    }
                }
                Button(onClick = viewModel::startAdd, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("添加模型配置", modifier = Modifier.padding(start = 8.dp))
                }
                OutlinedButton(onClick = viewModel::startDeepSeek, modifier = Modifier.fillMaxWidth()) {
                    Text("配置 DeepSeek（只需填写 API Key）")
                }
                OutlinedButton(onClick = onOpenLogs, modifier = Modifier.fillMaxWidth()) {
                    Text("查看大模型请求记录")
                }
                Text(
                    "支持 OpenAI Responses、OpenAI Chat Compatible、Anthropic Messages；Gemini 以后加入。",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (state.message.isNotBlank()) {
                Text(state.message, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    pendingDelete?.let { profile ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除 ${profile.name}？") },
            text = { Text("本机保存的该配置和加密密钥会一并删除。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(profile.id)
                    pendingDelete = null
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun ProfileCard(
    profile: LlmProfile,
    testing: Boolean,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onDefault: () -> Unit,
    onDelete: () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(profile.name, style = MaterialTheme.typography.titleMedium)
                        if (profile.isDefault) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = "默认",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                    }
                    Text(profile.protocol.label, style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "编辑") }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "删除") }
            }
            Text("模型 · ${profile.model}", maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(profile.baseUrl, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (profile.hasApiKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Text(
                    if (profile.hasApiKey) "密钥已安全保存 · ••••••••" else "未配置密钥",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 6.dp).weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onTest, enabled = !testing) {
                    Text(if (testing) "验证中…" else "测试有效性")
                }
                if (!profile.isDefault) {
                    OutlinedButton(onClick = onDefault) { Text("设为默认") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileEditor(state: LlmSettingsUiState, viewModel: LlmSettingsViewModel) {
    Text("API 协议", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LlmProtocol.entries.forEach { protocol ->
            FilterChip(
                selected = state.protocol == protocol,
                onClick = { viewModel.setProtocol(protocol) },
                label = { Text(protocol.label) }
            )
        }
    }
    Text(state.protocol.hint, style = MaterialTheme.typography.bodySmall)
    HorizontalDivider()
    OutlinedTextField(
        value = state.name,
        onValueChange = viewModel::setName,
        label = { Text("配置名称") },
        placeholder = { Text("例如：日常识图") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    OutlinedTextField(
        value = state.baseUrl,
        onValueChange = viewModel::setBaseUrl,
        label = { Text("Base URL") },
        supportingText = { Text("填写到版本根路径，或直接填写完整接口路径") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    OutlinedTextField(
        value = state.model,
        onValueChange = viewModel::setModel,
        label = { Text("模型名称") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    OutlinedTextField(
        value = state.apiKeyInput,
        onValueChange = viewModel::setApiKey,
        label = { Text(if (state.hasStoredApiKey) "API Key（留空则保持原密钥）" else "API Key") },
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("支持图片输入")
            Text("关闭后图片仅在本机 OCR", style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = state.visionEnabled,
            onCheckedChange = viewModel::setVisionEnabled,
            enabled = state.protocol.supportsVision
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("设为默认配置")
        Switch(checked = state.makeDefault, onCheckedChange = viewModel::setMakeDefault)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = viewModel::testEditor,
            enabled = state.testingId != LlmSettingsViewModel.EDITOR_TEST_ID,
            modifier = Modifier.weight(1f)
        ) { Text(if (state.testingId == LlmSettingsViewModel.EDITOR_TEST_ID) "验证中…" else "先测试") }
        Button(onClick = viewModel::save, enabled = !state.saving, modifier = Modifier.weight(1f)) {
            Text(if (state.saving) "保存中…" else "保存")
        }
    }
    Text("API Key 由 Android Keystore 加密，只保存在此设备。", style = MaterialTheme.typography.bodySmall)
}
