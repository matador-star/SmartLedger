package com.smartledger.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartledger.app.llm.LlmProfile
import com.smartledger.app.llm.LlmProtocol
import com.smartledger.app.llm.LlmReceiptClient
import com.smartledger.app.llm.LlmSettings
import com.smartledger.app.llm.ResolvedLlmConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * 多模型配置页状态，API Key 输入不会进入已保存配置列表。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
data class LlmSettingsUiState(
    val profiles: List<LlmProfile> = emptyList(),
    val editorVisible: Boolean = false,
    val editingId: String = "",
    val name: String = "",
    val protocol: LlmProtocol = LlmProtocol.OPENAI_RESPONSES,
    val baseUrl: String = LlmProtocol.OPENAI_RESPONSES.defaultBaseUrl,
    val model: String = LlmProtocol.OPENAI_RESPONSES.defaultModel,
    val apiKeyInput: String = "",
    val hasStoredApiKey: Boolean = false,
    val visionEnabled: Boolean = true,
    val makeDefault: Boolean = false,
    val saving: Boolean = false,
    val testingId: String? = null,
    val message: String = ""
)

/**
 * 大模型配置管理和连通性测试。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
@HiltViewModel
class LlmSettingsViewModel @Inject constructor(
    private val llmSettings: LlmSettings,
    private val llmClient: LlmReceiptClient
) : ViewModel() {
    private val _uiState = MutableStateFlow(LlmSettingsUiState())
    val uiState: StateFlow<LlmSettingsUiState> = _uiState.asStateFlow()

    init {
        reload()
    }

    fun startAdd() {
        val protocol = LlmProtocol.OPENAI_RESPONSES
        _uiState.update {
            it.copy(
                editorVisible = true,
                editingId = "",
                name = "",
                protocol = protocol,
                baseUrl = protocol.defaultBaseUrl,
                model = protocol.defaultModel,
                apiKeyInput = "",
                hasStoredApiKey = false,
                visionEnabled = protocol.supportsVision,
                makeDefault = it.profiles.isEmpty(),
                message = ""
            )
        }
    }

    /** DeepSeek 官方 OpenAI 兼容接口预设，用户只需填写 API Key。 @author liujunjie */
    fun startDeepSeek() {
        _uiState.update {
            it.copy(
                editorVisible = true,
                editingId = "",
                name = "DeepSeek",
                protocol = LlmProtocol.OPENAI_CHAT_COMPATIBLE,
                baseUrl = "https://api.deepseek.com",
                model = "deepseek-chat",
                apiKeyInput = "",
                hasStoredApiKey = false,
                visionEnabled = false,
                makeDefault = true,
                message = "只需填写 DeepSeek API Key"
            )
        }
    }

    fun startEdit(profileId: String) {
        val profile = llmSettings.profile(profileId) ?: return
        _uiState.update {
            it.copy(
                editorVisible = true,
                editingId = profile.id,
                name = profile.name,
                protocol = profile.protocol,
                baseUrl = profile.baseUrl,
                model = profile.model,
                apiKeyInput = "",
                hasStoredApiKey = profile.hasApiKey,
                visionEnabled = profile.visionEnabled,
                makeDefault = profile.isDefault,
                message = ""
            )
        }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editorVisible = false, apiKeyInput = "", message = "") }
    }

    fun setName(value: String) = _uiState.update { it.copy(name = value) }
    fun setBaseUrl(value: String) = _uiState.update { it.copy(baseUrl = value) }
    fun setModel(value: String) = _uiState.update { it.copy(model = value) }
    fun setApiKey(value: String) = _uiState.update { it.copy(apiKeyInput = value) }
    fun setVisionEnabled(value: Boolean) = _uiState.update { it.copy(visionEnabled = value) }
    fun setMakeDefault(value: Boolean) = _uiState.update { it.copy(makeDefault = value) }

    fun setProtocol(protocol: LlmProtocol) {
        _uiState.update {
            it.copy(
                protocol = protocol,
                baseUrl = protocol.defaultBaseUrl,
                model = protocol.defaultModel,
                visionEnabled = protocol.supportsVision,
                message = ""
            )
        }
    }

    fun save() {
        val state = _uiState.value
        _uiState.update { it.copy(saving = true, message = "") }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    llmSettings.saveProfile(
                        profile = state.asProfile(),
                        newApiKey = state.apiKeyInput.takeIf { it.isNotBlank() },
                        makeDefault = state.makeDefault
                    )
                }
            }.onSuccess {
                reload("已安全保存")
                _uiState.update { current ->
                    current.copy(editorVisible = false, apiKeyInput = "", saving = false)
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(saving = false, message = error.message ?: "保存失败")
                }
            }
        }
    }

    fun delete(profileId: String) {
        runCatching { llmSettings.deleteProfile(profileId) }
            .onSuccess { reload("配置已删除") }
            .onFailure { error -> _uiState.update { it.copy(message = error.message ?: "删除失败") } }
    }

    fun setDefault(profileId: String) {
        runCatching { llmSettings.setDefault(profileId) }
            .onSuccess { reload("默认模型已更新") }
            .onFailure { error -> _uiState.update { it.copy(message = error.message ?: "设置失败") } }
    }

    fun test(profileId: String) {
        _uiState.update { it.copy(testingId = profileId, message = "正在验证…") }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { llmClient.testConnection(llmSettings.resolve(profileId)) }
            }
            result.onSuccess { test ->
                _uiState.update { it.copy(testingId = null, message = test.message) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(testingId = null, message = error.message ?: "连接测试失败")
                }
            }
        }
    }

    fun testEditor() {
        val state = _uiState.value
        val key = state.apiKeyInput.takeIf { it.isNotBlank() }
            ?: state.editingId.takeIf { it.isNotBlank() }?.let { llmSettings.resolve(it).apiKey }
            .orEmpty()
        val config = ResolvedLlmConfig(
            profileId = state.editingId,
            name = state.name,
            protocol = state.protocol,
            baseUrl = state.baseUrl.trim().trimEnd('/'),
            apiKey = key,
            model = state.model.trim(),
            visionEnabled = state.visionEnabled
        )
        _uiState.update { it.copy(testingId = EDITOR_TEST_ID, message = "正在验证…") }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { llmClient.testConnection(config) }
            }
            result.onSuccess { test ->
                _uiState.update { it.copy(testingId = null, message = test.message) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(testingId = null, message = error.message ?: "连接测试失败")
                }
            }
        }
    }

    private fun reload(message: String = "") {
        _uiState.update { it.copy(profiles = llmSettings.profiles(), message = message) }
    }

    private fun LlmSettingsUiState.asProfile(): LlmProfile {
        val old = editingId.takeIf { it.isNotBlank() }?.let(llmSettings::profile)
        val now = System.currentTimeMillis()
        return LlmProfile(
            id = editingId,
            name = name,
            protocol = protocol,
            baseUrl = baseUrl,
            model = model,
            visionEnabled = visionEnabled,
            isDefault = makeDefault,
            hasApiKey = hasStoredApiKey || apiKeyInput.isNotBlank(),
            createdAt = old?.createdAt ?: now,
            updatedAt = now
        )
    }

    companion object {
        const val EDITOR_TEST_ID = "__editor__"
    }
}
