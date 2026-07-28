package com.smartledger.app.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.smartledger.app.ui.theme.CompactTopBar
import com.smartledger.app.ui.theme.GlassCard
import com.smartledger.core.database.entity.PaymentSourceEntity
import com.smartledger.core.model.Category

/**
 * 设置中心的二级配置页。
 *
 * @author liujunjie
 */
@Composable
private fun SettingsDetailScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            CompactTopBar(
                title = title,
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
        ) { content() }
    }
}

@Composable
fun AppearanceSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(viewModel::importBackgroundImage) }
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::importBackgroundImage) }

    SettingsDetailScaffold(title = "外观与背景", onBack = onBack) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("背景图", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (state.backgroundImageUri == null) "当前使用系统流光背景" else "已选择自定义背景图",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Text(" 从相册选择")
                }
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("从文件选择") }
                if (state.backgroundImageUri != null) {
                    TextButton(onClick = { viewModel.setBackgroundImage(null) }) { Text("移除背景图") }
                }
            }
        }
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("背景图透明度", style = MaterialTheme.typography.titleMedium)
                    Text("${(state.backgroundImageOpacity * 100).toInt()}%")
                }
                Slider(
                    value = state.backgroundImageOpacity,
                    onValueChange = viewModel::setBackgroundImageOpacity,
                    valueRange = 0.12f..0.78f
                )
                Text("提高透明度会让背景更明显；账本内容会始终保持优先可读。", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun SmartToolsSettingsScreen(
    onBack: () -> Unit,
    onOpenLlmSettings: () -> Unit,
    onOpenImport: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsDetailScaffold(title = "智能解析与导入", onBack = onBack) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ) {
            DetailSwitchRow(
                title = "优先使用大模型解析",
                summary = if (state.llmConfigured) "已配置，解析失败时自动回落本地规则" else "未配置时使用本地规则",
                checked = state.preferLlm,
                onCheckedChange = viewModel::setPreferLlm
            )
        }
        SettingEntry(
            icon = Icons.Default.Psychology,
            title = "模型配置",
            summary = if (state.llmConfigured) "API 已配置" else "配置服务商、模型和密钥",
            onClick = onOpenLlmSettings
        )
        SettingEntry(
            icon = Icons.Default.Image,
            title = "图片账单导入",
            summary = "导入截图或凭证后解析为账单",
            onClick = onOpenImport
        )
    }
}

@Composable
fun CollectionSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    val openAccessibilitySettings = {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }
    val openNotificationSettings = {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
    fun openNextSystemAuthorization() {
        when {
            !state.systemAccessibilityOn -> openAccessibilitySettings()
            !state.notificationListenerOn -> openNotificationSettings()
            else -> viewModel.refresh()
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // 权限弹窗返回时只刷新状态，不自动拉起系统页，避免系统恢复回调造成误跳转。
        viewModel.refresh()
    }
    val ready = state.systemAccessibilityOn && state.notificationListenerOn && state.smsPermissionOn
    fun enableCollection() {
        viewModel.setAccessibilityEnabled(true)
        val permissions = buildList {
            add(Manifest.permission.RECEIVE_SMS)
            add(Manifest.permission.READ_SMS)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = permissions.any {
            ContextCompat.checkSelfPermission(context, it) != android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        if (missing) permissionLauncher.launch(permissions.toTypedArray()) else openNextSystemAuthorization()
    }

    SettingsDetailScaffold(title = "自动采集", onBack = onBack) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Text(if (ready) "自动采集已准备就绪" else "一键开启自动采集", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (ready) "通知和短信权限已授予。"
                    else "点击后会申请所需权限，并打开下一项系统授权；返回后状态会自动刷新。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = ::enableCollection, modifier = Modifier.fillMaxWidth()) {
                    Text(if (ready) "检查系统授权" else "开启自动采集")
                }
            }
        }
        Text(
            "Android 不允许应用自行授予无障碍或通知使用权；这里只保留一次连续引导。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun CategoryManagerScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CatalogManagerScreen(
        title = "分类管理",
        itemName = "分类",
        entries = state.categories,
        onBack = onBack,
        entryTitle = { it.name },
        canDelete = { !it.isSystem },
        onAdd = viewModel::addCategory,
        onDelete = { viewModel.deleteCategory(it.id) }
    )
}

@Composable
fun PaymentSourceManagerScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CatalogManagerScreen(
        title = "支付方式",
        itemName = "支付方式",
        entries = state.paymentSources,
        onBack = onBack,
        entryTitle = { it.name },
        canDelete = { it.id.startsWith("custom_") },
        onAdd = viewModel::addPay,
        onDelete = { viewModel.deletePaymentSource(it.id) }
    )
}

@Composable
private fun <T> CatalogManagerScreen(
    title: String,
    itemName: String,
    entries: List<T>,
    onBack: () -> Unit,
    entryTitle: (T) -> String,
    canDelete: (T) -> Boolean,
    onAdd: (String) -> Unit,
    onDelete: (T) -> Unit
) {
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    SettingsDetailScaffold(title = title, onBack = onBack) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                entries.forEachIndexed { index, entry ->
                    if (index > 0) HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(entryTitle(entry), modifier = Modifier.weight(1f))
                        if (canDelete(entry)) {
                            TextButton(onClick = { onDelete(entry) }) { Text("删除") }
                        }
                    }
                }
            }
        }
        Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text(" 新增$itemName")
        }
    }
    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("新增$itemName") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("${itemName}名称") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAdd(name)
                        name = ""
                        adding = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("添加") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("取消") } }
        )
    }
}

@Composable
fun BiometricSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val canUseBiometric = BiometricManager.from(context)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
    SettingsDetailScaffold(title = "生物识别", onBack = onBack) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ) {
            DetailSwitchRow(
                title = "使用指纹或面容验证",
                summary = if (canUseBiometric) "开启后仅使用系统生物识别验证，不再要求应用 PIN。" else "此设备尚未录入可用的生物识别信息。",
                checked = state.biometricEnabled,
                enabled = canUseBiometric,
                onCheckedChange = viewModel::setBiometricEnabled
            )
        }
    }
}

@Composable
private fun DetailSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
