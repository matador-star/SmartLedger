package com.smartledger.app.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 方法描述:设置页——策略开关、权限回显、分类/支付方式维护
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增页面
 * 2026/7/22    liujunjie   v1.3.0      精简设置与可配置项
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

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("解析策略", style = MaterialTheme.typography.titleMedium)
            RowSwitch(
                label = if (state.preferLlm) "大模型解析（默认）" else "本地规则解析",
                checked = state.preferLlm,
                onCheckedChange = viewModel::setPreferLlm
            )
            Text(
                if (state.llmConfigured) "大模型：已配置" else "大模型：未配置（将自动用本地规则）",
                style = MaterialTheme.typography.bodySmall
            )
            TextButton(onClick = onOpenLlmSettings, modifier = Modifier.fillMaxWidth()) {
                Text("配置大模型 API")
            }
            TextButton(onClick = onOpenImport, modifier = Modifier.fillMaxWidth()) {
                Text("图片导入账单")
            }

            Text("权限", style = MaterialTheme.typography.titleMedium)
            RowSwitch(
                label = "无障碍采集 ${if (state.systemAccessibilityOn) "·系统已开" else "·系统未开"}",
                checked = state.accessibilityAppOn,
                onCheckedChange = viewModel::setAccessibilityEnabled
            )
            OutlinedButton(
                onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("打开系统无障碍") }
            StatusRow("通知使用权", state.notificationListenerOn) {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            StatusRow("短信权限", state.smsPermissionOn, onOpenPermissions)

            Text("分类（下拉可配）", style = MaterialTheme.typography.titleMedium)
            state.categories.forEach { c ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(c.name + if (c.isSystem) "" else "（自定义）")
                    if (!c.isSystem) {
                        TextButton(onClick = { viewModel.deleteCategory(c.id) }) { Text("删") }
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
            Button(onClick = viewModel::addCategory, modifier = Modifier.fillMaxWidth()) {
                Text("添加分类")
            }

            Text("支付方式（下拉可配）", style = MaterialTheme.typography.titleMedium)
            state.paymentSources.forEach { p ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(p.name + if (p.enabled) "" else "（已关）")
                    Switch(checked = p.enabled, onCheckedChange = { viewModel.togglePay(p) })
                }
            }
            OutlinedTextField(
                value = state.newPay,
                onValueChange = viewModel::onNewPayChange,
                label = { Text("新支付方式") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Button(onClick = viewModel::addPay, modifier = Modifier.fillMaxWidth()) {
                Text("添加支付方式")
            }

            TextButton(onClick = onOpenDiagnostics, modifier = Modifier.fillMaxWidth()) {
                Text("采集诊断")
            }

            Text("应用锁", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = state.pinInput,
                onValueChange = viewModel::setPinInput,
                label = { Text("设置 4-6 位 PIN") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Button(onClick = viewModel::savePin, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.pinSet) "更新 PIN" else "设置 PIN")
            }
            if (state.pinSet) {
                RowSwitch(
                    label = "生物识别解锁",
                    checked = state.biometricEnabled,
                    onCheckedChange = viewModel::setBiometricEnabled
                )
                Button(onClick = viewModel::clearPin, modifier = Modifier.fillMaxWidth()) {
                    Text("清除应用锁")
                }
            }
            if (state.message.isNotBlank()) {
                Text(state.message, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun RowSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun StatusRow(label: String, on: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$label：${if (on) "已开" else "未开"}")
        TextButton(onClick = onClick) { Text(if (on) "管理" else "去开启") }
    }
}
