package com.smartledger.app.llm

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:大模型配置本地存储
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.0      新增配置
 */
@Singleton
class LlmSettings @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("llm_settings", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

    var provider: String
        get() = prefs.getString(KEY_PROVIDER, LlmProviderPreset.CUSTOM.name) ?: LlmProviderPreset.CUSTOM.name
        set(value) = prefs.edit().putString(KEY_PROVIDER, value).apply()

    var baseUrl: String
        get() = prefs.getString(KEY_BASE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_BASE, value.trim()).apply()

    var apiKey: String
        get() = prefs.getString(KEY_API, "") ?: ""
        set(value) = prefs.edit().putString(KEY_API, value.trim()).apply()

    var model: String
        get() = prefs.getString(KEY_MODEL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_MODEL, value.trim()).apply()

    var visionEnabled: Boolean
        get() = prefs.getBoolean(KEY_VISION, false)
        set(value) = prefs.edit().putBoolean(KEY_VISION, value).apply()

    /**
     * 方法描述:应用预设并写入默认 URL/Model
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
    fun applyPreset(preset: LlmProviderPreset) {
        provider = preset.name
        baseUrl = preset.baseUrl
        model = preset.defaultModel
        visionEnabled = preset.supportsVision
    }

    /**
     * 方法描述:解析当前有效配置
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
    fun resolve(): ResolvedLlmConfig {
        val preset = runCatching { LlmProviderPreset.valueOf(provider) }
            .getOrDefault(LlmProviderPreset.CUSTOM)
        return ResolvedLlmConfig(
            preset = preset,
            baseUrl = baseUrl.ifBlank { preset.baseUrl }.trimEnd('/'),
            apiKey = apiKey,
            model = model.ifBlank { preset.defaultModel },
            visionEnabled = visionEnabled
        )
    }

    companion object {
        private const val KEY_ENABLED = "enabled"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_BASE = "base_url"
        private const val KEY_API = "api_key"
        private const val KEY_MODEL = "model"
        private const val KEY_VISION = "vision"
    }
}

/**
 * 方法描述:解析后的大模型连接配置
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.0      新增数据类
 */
data class ResolvedLlmConfig(
    val preset: LlmProviderPreset,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val visionEnabled: Boolean
)
