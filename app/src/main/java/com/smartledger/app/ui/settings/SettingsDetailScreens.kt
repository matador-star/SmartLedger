package com.smartledger.app.ui.settings

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.smartledger.app.ui.theme.CompactTopBar
import com.smartledger.app.ui.theme.GlassCard
import com.smartledger.app.ui.appearance.BuiltInBackground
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
    onOpenGallery: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
                    if (state.backgroundImageUri == null) {
                        BuiltInBackground.fromId(state.builtInBackgroundId)?.let { "当前：${it.displayName}" }
                            ?: "当前使用系统流光背景"
                    } else {
                        "当前：自定义背景图"
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BuiltInBackgroundPicker(
                    selectedId = state.builtInBackgroundId,
                    onSelect = viewModel::setBuiltInBackground
                )
                Button(
                    onClick = onOpenGallery,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Text(" 打开应用内相册")
                }
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("从文件选择") }
                if (state.backgroundImageUri != null) {
                    TextButton(
                        onClick = {
                            viewModel.setBuiltInBackground(BuiltInBackground.default.id)
                        }
                    ) { Text("恢复默认背景") }
                }
            }
        }
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CloudDownload, contentDescription = null)
                Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                    Text("在线图库（规划中）", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "TODO：按风格浏览网络图片、预览来源与授权信息后设为背景。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("暂不可用", style = MaterialTheme.typography.labelMedium)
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

/** Four bundled background choices that remain available without network access. @author liujunjie */
@Composable
private fun BuiltInBackgroundPicker(
    selectedId: String?,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BuiltInBackground.entries.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { background ->
                    val selected = selectedId == background.id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1.45f)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelect(background.id) }
                    ) {
                        Image(
                            painter = painterResource(background.drawableResId),
                            contentDescription = background.displayName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Text(
                            text = background.displayName,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.42f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (rowItems.size == 1) Box(Modifier.weight(1f))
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

/**
 * 将分类与支付方式收拢到一个可扩展的账目配置入口。
 *
 * @author liujunjie
 */
@Composable
fun LedgerCatalogSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var section by remember { mutableStateOf(CatalogSection.CATEGORY) }
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val itemName = if (section == CatalogSection.CATEGORY) "分类" else "支付方式"

    SettingsDetailScaffold(title = "账目配置", onBack = onBack) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CatalogSection.entries.forEach { candidate ->
                    FilterChip(
                        selected = section == candidate,
                        onClick = { section = candidate },
                        label = { Text(candidate.label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                if (section == CatalogSection.CATEGORY) {
                    state.categories.forEachIndexed { index, category ->
                        if (index > 0) HorizontalDivider()
                        CatalogEntryRow(
                            title = category.name,
                            canDelete = !category.isSystem,
                            onDelete = { viewModel.deleteCategory(category.id) }
                        )
                    }
                } else {
                    state.paymentSources.forEachIndexed { index, payment ->
                        if (index > 0) HorizontalDivider()
                        CatalogEntryRow(
                            title = payment.name,
                            canDelete = payment.id.startsWith("custom_"),
                            onDelete = { viewModel.deletePaymentSource(payment.id) }
                        )
                    }
                }
            }
        }
        Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text(" 新增$itemName")
        }
        Text(
            "这里配置的项目会自动出现在手动记账、导入修正和账单编辑的下拉选择中。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
                        if (section == CatalogSection.CATEGORY) viewModel.addCategory(name)
                        else viewModel.addPay(name)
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

/** @author liujunjie */
private enum class CatalogSection(val label: String) {
    CATEGORY("消费分类"),
    PAYMENT("支付方式")
}

@Composable
private fun CatalogEntryRow(title: String, canDelete: Boolean, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, modifier = Modifier.weight(1f))
        if (canDelete) TextButton(onClick = onDelete) { Text("删除") }
        else Text("系统默认", style = MaterialTheme.typography.labelSmall)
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
    val activity = context.findFragmentActivity()
    val authenticators = supportedLockAuthenticators()
    var biometricStatus by remember {
        mutableIntStateOf(BiometricManager.from(context).canAuthenticate(authenticators))
    }
    val canUseBiometric = biometricStatus == BiometricManager.BIOMETRIC_SUCCESS
    var authenticationMessage by remember { mutableStateOf("") }
    var enablePromptInFlight by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        biometricStatus = BiometricManager.from(context).canAuthenticate(authenticators)
        viewModel.refresh()
    }

    fun requestEnable() {
        if (enablePromptInFlight) return
        val host = activity ?: run {
            authenticationMessage = "当前页面无法启动系统验证，请重新进入设置"
            return
        }
        enablePromptInFlight = true
        val prompt = BiometricPrompt(
            host,
            ContextCompat.getMainExecutor(host),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    enablePromptInFlight = false
                    authenticationMessage = "验证成功，应用锁已开启"
                    viewModel.setBiometricEnabled(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    enablePromptInFlight = false
                    authenticationMessage = errString.toString()
                }

                override fun onAuthenticationFailed() {
                    authenticationMessage = "未识别，请重试"
                }
            }
        )
        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle("开启智能记账应用锁")
            .setSubtitle("请先验证已录入的指纹或系统凭据")
            .setAllowedAuthenticators(authenticators)
        if (Build.VERSION.SDK_INT < 30) infoBuilder.setNegativeButtonText("取消")
        prompt.authenticate(infoBuilder.build())
    }

    SettingsDetailScaffold(title = "生物识别", onBack = onBack) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ) {
            DetailSwitchRow(
                title = "使用系统生物识别解锁",
                summary = if (canUseBiometric) {
                    "冷启动需要验证；离开应用超过 3 分钟后再次验证。开启前会先确认一次身份。"
                } else {
                    "此设备尚未录入可用的指纹或系统解锁凭据。"
                },
                checked = state.biometricEnabled,
                enabled = !enablePromptInFlight && (canUseBiometric || state.biometricEnabled),
                onCheckedChange = { enabled ->
                    if (enabled) requestEnable() else viewModel.setBiometricEnabled(false)
                }
            )
        }
        if (!canUseBiometric) {
            OutlinedButton(
                onClick = {
                    val intent = if (Build.VERSION.SDK_INT >= 30) {
                        Intent(Settings.ACTION_BIOMETRIC_ENROLL).putExtra(
                            Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                            BiometricManager.Authenticators.BIOMETRIC_STRONG
                        )
                    } else {
                        Intent(Settings.ACTION_SECURITY_SETTINGS)
                    }
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("前往系统录入指纹") }
        }
        if (authenticationMessage.isNotBlank()) {
            Text(
                authenticationMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** @author liujunjie */
private fun supportedLockAuthenticators(): Int =
    if (Build.VERSION.SDK_INT >= 30) {
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
    } else {
        BiometricManager.Authenticators.BIOMETRIC_STRONG
    }

/** @author liujunjie */
private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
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
