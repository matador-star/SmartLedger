package com.smartledger.app.ui.settings

import androidx.lifecycle.ViewModel
import com.smartledger.app.llm.LlmProviderPreset
import com.smartledger.app.llm.LlmSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * 方法描述:大模型配置页状态
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.0      新增状态
 */
data class LlmSettingsUiState(
    val enabled: Boolean = false,
    val provider: String = LlmProviderPreset.CUSTOM.name,
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
    val visionEnabled: Boolean = false,
    val hint: String = "",
    val message: String = ""
)

/**
 * 方法描述:大模型配置 ViewModel
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.0      新增 ViewModel
 */
@HiltViewModel
class LlmSettingsViewModel @Inject constructor(
    private val llmSettings: LlmSettings
) : ViewModel() {

    private val _uiState = MutableStateFlow(LlmSettingsUiState())
    val uiState: StateFlow<LlmSettingsUiState> = _uiState.asStateFlow()

    init {
        reload()
    }

    private fun reload() {
        val preset = runCatching { LlmProviderPreset.valueOf(llmSettings.provider) }
            .getOrDefault(LlmProviderPreset.CUSTOM)
        _uiState.update {
            it.copy(
                enabled = llmSettings.enabled,
                provider = llmSettings.provider,
                baseUrl = llmSettings.baseUrl.ifBlank { preset.baseUrl },
                apiKey = llmSettings.apiKey,
                model = llmSettings.model.ifBlank { preset.defaultModel },
                visionEnabled = llmSettings.visionEnabled,
                hint = preset.hint
            )
        }
    }

    fun setEnabled(v: Boolean) {
        _uiState.update { it.copy(enabled = v) }
    }

    fun applyPreset(preset: LlmProviderPreset) {
        _uiState.update {
            it.copy(
                provider = preset.name,
                baseUrl = preset.baseUrl,
                model = preset.defaultModel,
                visionEnabled = preset.supportsVision,
                hint = preset.hint
            )
        }
    }

    fun setBaseUrl(v: String) {
        _uiState.update { it.copy(baseUrl = v) }
    }

    fun setApiKey(v: String) {
        _uiState.update { it.copy(apiKey = v) }
    }

    fun setModel(v: String) {
        _uiState.update { it.copy(model = v) }
    }

    fun setVisionEnabled(v: Boolean) {
        _uiState.update { it.copy(visionEnabled = v) }
    }

    /**
     * 方法描述:保存大模型配置到本地
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.2.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.2.0      新增方法
     */
    fun save() {
        val s = _uiState.value
        llmSettings.enabled = s.enabled
        llmSettings.provider = s.provider
        llmSettings.baseUrl = s.baseUrl
        llmSettings.apiKey = s.apiKey
        llmSettings.model = s.model
        llmSettings.visionEnabled = s.visionEnabled
        _uiState.update { it.copy(message = "已保存") }
    }
}
