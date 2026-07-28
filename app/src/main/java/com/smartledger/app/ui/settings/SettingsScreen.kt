package com.smartledger.app.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartledger.app.ui.theme.CompactTopBar
import com.smartledger.app.ui.theme.GlassCard

/**
 * 设置页：维护外观、解析策略、权限与账本配置。
 *
 * @author liujunjie
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenPermissions: () -> Unit,
    onOpenDiagnostics: () -> Unit = {},
    onOpenImport: () -> Unit = {},
    onOpenLlmSettings: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    fun saveBackgroundImage(uri: Uri?) {
        uri ?: return
        viewModel.importBackgroundImage(uri)
    }
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> saveBackgroundImage(uri) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> saveBackgroundImage(uri) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            CompactTopBar(
                title = "设置",
                navigationIcon = onBack?.let { back ->
                    {
                        IconButton(onClick = back) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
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
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.padding(start = 10.dp)) {
                            Text("流光玻璃外观", style = MaterialTheme.typography.titleMedium)
                            Text("背景图会自适应裁切，所有页面同步生效", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null)
                            Text(" 从相册选择")
                        }
                        TextButton(onClick = { filePicker.launch(arrayOf("image/*")) }) {
                            Text("从文件选择")
                        }
                        if (state.backgroundImageUri != null) {
                            TextButton(onClick = { viewModel.setBackgroundImage(null) }) { Text("移除") }
                        }
                    }
                    Text(
                        if (state.backgroundImageUri == null) "当前使用系统流光背景"
                        else "已选择自定义背景图",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("背景图透明度", style = MaterialTheme.typography.labelLarge)
                            Text("${(state.backgroundImageOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        }
                        Slider(
                            value = state.backgroundImageOpacity,
                            onValueChange = viewModel::setBackgroundImageOpacity,
                            valueRange = 0.12f..0.78f
                        )
                    }
                }
            }

            SettingsSection(title = "解析与导入", containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                RowSwitch(
                    label = if (state.preferLlm) "大模型解析" else "本地规则解析",
                    description = if (state.llmConfigured) "API 已配置" else "未配置时自动回落本地规则",
                    checked = state.preferLlm,
                    onCheckedChange = viewModel::setPreferLlm
                )
                SettingsAction("配置大模型 API", onOpenLlmSettings)
                SettingsAction("图片导入账单", onOpenImport)
            }

            SettingsSection(title = "授权与采集", containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                RowSwitch(
                    label = "无障碍采集",
                    description = if (state.systemAccessibilityOn) "系统服务已开启" else "需到系统设置开启服务",
                    checked = state.accessibilityAppOn,
                    onCheckedChange = viewModel::setAccessibilityEnabled
                )
                SettingsAction("打开系统无障碍") {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                StatusRow("通知使用权", state.notificationListenerOn) {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
                StatusRow("短信权限", state.smsPermissionOn, onOpenPermissions)
                SettingsAction("采集诊断", onOpenDiagnostics)
            }

            SettingsSection(title = "分类") {
                state.categories.forEachIndexed { index, category ->
                    if (index > 0) HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(category.name + if (category.isSystem) "" else " · 自定义")
                        if (!category.isSystem) {
                            TextButton(onClick = { viewModel.deleteCategory(category.id) }) { Text("删除") }
                        }
                    }
                }
                OutlinedTextField(
                    value = state.newCategory,
                    onValueChange = viewModel::onNewCategoryChange,
                    label = { Text("新分类名") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedButton(onClick = viewModel::addCategory, modifier = Modifier.fillMaxWidth()) {
                    Text("添加分类")
                }
            }

            SettingsSection(title = "支付方式") {
                state.paymentSources.forEachIndexed { index, source ->
                    if (index > 0) HorizontalDivider()
                    RowSwitch(
                        label = source.name,
                        description = if (source.enabled) "已启用" else "已停用",
                        checked = source.enabled,
                        onCheckedChange = { viewModel.togglePay(source) }
                    )
                }
                OutlinedTextField(
                    value = state.newPay,
                    onValueChange = viewModel::onNewPayChange,
                    label = { Text("新支付方式") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedButton(onClick = viewModel::addPay, modifier = Modifier.fillMaxWidth()) {
                    Text("添加支付方式")
                }
            }

            SettingsSection(title = "应用锁") {
                OutlinedTextField(
                    value = state.pinInput,
                    onValueChange = viewModel::setPinInput,
                    label = { Text(if (state.pinSet) "更新 4-6 位 PIN" else "设置 4-6 位 PIN") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Button(onClick = viewModel::savePin, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.pinSet) "更新 PIN" else "设置 PIN")
                }
                if (state.pinSet) {
                    RowSwitch(
                        label = "生物识别解锁",
                        description = "使用指纹或面容快速解锁",
                        checked = state.biometricEnabled,
                        onCheckedChange = viewModel::setBiometricEnabled
                    )
                    TextButton(onClick = viewModel::clearPin, modifier = Modifier.fillMaxWidth()) {
                        Text("清除应用锁")
                    }
                }
            }
            if (state.message.isNotBlank()) {
                Text(
                    state.message,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    containerColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = containerColor ?: MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun RowSwitch(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsAction(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(label) }
}

@Composable
private fun StatusRow(label: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label)
            Text(
                if (enabled) "已开启" else "未开启",
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onClick) { Text(if (enabled) "管理" else "去开启") }
    }
}
