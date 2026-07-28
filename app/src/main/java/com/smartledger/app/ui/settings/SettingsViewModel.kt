package com.smartledger.app.ui.settings

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.net.Uri
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.app.collector.ExpenseAccessibilityService
import com.smartledger.app.llm.LlmSettings
import com.smartledger.app.security.AppLockManager
import com.smartledger.app.settings.CollectorSettings
import com.smartledger.app.settings.ParseStrategy
import com.smartledger.app.settings.ParseStrategySettings
import com.smartledger.app.ui.appearance.UiAppearanceSettings
import com.smartledger.core.database.CatalogRepository
import com.smartledger.core.database.entity.PaymentSourceEntity
import com.smartledger.core.model.Category
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SettingsUiState(
    val accessibilityAppOn: Boolean = false,
    val systemAccessibilityOn: Boolean = false,
    val notificationListenerOn: Boolean = false,
    val smsPermissionOn: Boolean = false,
    val preferLlm: Boolean = true,
    val llmConfigured: Boolean = false,
    val categories: List<Category> = emptyList(),
    val paymentSources: List<PaymentSourceEntity> = emptyList(),
    val newCategory: String = "",
    val newPay: String = "",
    val pinInput: String = "",
    val pinSet: Boolean = false,
    val biometricEnabled: Boolean = false,
    val backgroundImageUri: String? = null,
    val backgroundImageOpacity: Float = 0.42f,
    val message: String = ""
)

/**
 * 方法描述:设置页 ViewModel（策略/权限回显/分类支付配置）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增 ViewModel
 * 2026/7/22    liujunjie   v1.3.0      精简设置与权限回显
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val collectorSettings: CollectorSettings,
    private val parseStrategySettings: ParseStrategySettings,
    private val llmSettings: LlmSettings,
    private val catalogRepository: CatalogRepository,
    private val appLockManager: AppLockManager,
    private val uiAppearanceSettings: UiAppearanceSettings
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            catalogRepository.observeCategories().collect { cats ->
                _uiState.update { it.copy(categories = cats) }
            }
        }
        viewModelScope.launch {
            catalogRepository.observePaymentSources().collect { pays ->
                _uiState.update { it.copy(paymentSources = pays) }
            }
        }
        viewModelScope.launch {
            uiAppearanceSettings.appearance.collect { appearance ->
                _uiState.update {
                    it.copy(
                        backgroundImageUri = appearance.backgroundImageUri,
                        backgroundImageOpacity = appearance.backgroundImageOpacity
                    )
                }
            }
        }
        refresh()
    }

    /**
     * 方法描述:刷新权限与策略状态
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun refresh() {
        val cfg = llmSettings.resolve()
        _uiState.update {
            it.copy(
                accessibilityAppOn = collectorSettings.isAccessibilityCollectorEnabled(),
                systemAccessibilityOn = isSystemAccessibilityEnabled(),
                notificationListenerOn = isNotificationListenerEnabled(),
                smsPermissionOn = hasSmsPermission(),
                preferLlm = parseStrategySettings.preferred == ParseStrategy.LLM,
                llmConfigured = cfg.apiKey.isNotBlank() &&
                    cfg.baseUrl.isNotBlank() &&
                    cfg.model.isNotBlank(),
                pinSet = appLockManager.isPinSet(),
                biometricEnabled = appLockManager.isBiometricEnabled()
            )
        }
    }

    fun setAccessibilityEnabled(enabled: Boolean) {
        collectorSettings.setAccessibilityCollectorEnabled(enabled)
        refresh()
        _uiState.update {
            it.copy(
                message = if (enabled && !it.systemAccessibilityOn) {
                    "请再打开下方系统无障碍"
                } else ""
            )
        }
    }

    fun setPreferLlm(enabled: Boolean) {
        parseStrategySettings.preferred =
            if (enabled) ParseStrategy.LLM else ParseStrategy.RULE
        refresh()
        _uiState.update {
            it.copy(
                message = if (enabled && !it.llmConfigured) {
                    "未配置大模型时自动用本地规则"
                } else "已切换解析策略"
            )
        }
    }

    fun onNewCategoryChange(v: String) = _uiState.update { it.copy(newCategory = v) }
    fun onNewPayChange(v: String) = _uiState.update { it.copy(newPay = v) }

    fun addCategory() {
        viewModelScope.launch {
            runCatching { catalogRepository.addCategory(_uiState.value.newCategory) }
                .onSuccess { _uiState.update { it.copy(newCategory = "", message = "分类已添加") } }
                .onFailure { e -> _uiState.update { it.copy(message = e.message ?: "失败") } }
        }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch { catalogRepository.deleteCategory(id) }
    }

    fun addPay() {
        viewModelScope.launch {
            runCatching { catalogRepository.addPaymentSource(_uiState.value.newPay) }
                .onSuccess { _uiState.update { it.copy(newPay = "", message = "支付方式已添加") } }
                .onFailure { e -> _uiState.update { it.copy(message = e.message ?: "失败") } }
        }
    }

    fun togglePay(source: PaymentSourceEntity) {
        viewModelScope.launch {
            catalogRepository.setPaymentSourceEnabled(
                source.id,
                !source.enabled,
                source.name,
                source.priority
            )
        }
    }

    fun setPinInput(value: String) {
        _uiState.update { it.copy(pinInput = value.filter { c -> c.isDigit() }.take(6)) }
    }

    fun savePin() {
        val pin = _uiState.value.pinInput
        if (pin.length !in 4..6) {
            _uiState.update { it.copy(message = "PIN 需 4-6 位数字") }
            return
        }
        appLockManager.setPin(pin)
        _uiState.update { it.copy(pinSet = true, pinInput = "", message = "PIN 已保存") }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        appLockManager.setBiometricEnabled(enabled)
        _uiState.update { it.copy(biometricEnabled = enabled) }
    }

    fun clearPin() {
        viewModelScope.launch {
            appLockManager.clearLock()
            _uiState.update {
                it.copy(pinSet = false, biometricEnabled = false, message = "应用锁已清除")
            }
        }
    }

    fun setBackgroundImage(uri: String?) {
        uiAppearanceSettings.setBackgroundImage(uri)
    }

    fun importBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { uiAppearanceSettings.importBackgroundImage(uri) }
            }.onSuccess {
                _uiState.update { it.copy(message = "背景图已更新") }
            }.onFailure {
                _uiState.update { it.copy(message = "背景图读取失败，请换一张图片") }
            }
        }
    }

    fun setBackgroundImageOpacity(opacity: Float) {
        uiAppearanceSettings.setBackgroundImageOpacity(opacity)
    }

    private fun isSystemAccessibilityEnabled(): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        if (!am.isEnabled) return false
        val expected = ComponentName(context, ExpenseAccessibilityService::class.java)
            .flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any {
            ComponentName.unflattenFromString(it)?.flattenToString()
                .equals(expected, ignoreCase = true)
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    private fun hasSmsPermission(): Boolean {
        val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED
        val recv = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED
        return read && recv
    }
}
