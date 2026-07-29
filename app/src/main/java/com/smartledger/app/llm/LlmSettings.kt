package com.smartledger.app.llm

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 可配置的模型连接，不在公开状态或偏好 JSON 中保存明文密钥。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
data class LlmProfile(
    val id: String,
    val name: String,
    val protocol: LlmProtocol,
    val baseUrl: String,
    val model: String,
    val visionEnabled: Boolean,
    val isDefault: Boolean,
    val hasApiKey: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * 发起请求所需的完整配置。仅在内存中短暂包含 API Key。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
data class ResolvedLlmConfig(
    val profileId: String,
    val name: String,
    val protocol: LlmProtocol,
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val visionEnabled: Boolean
)

/**
 * 多模型配置仓库。配置元数据写入 SharedPreferences，密钥使用 Android Keystore 加密。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
@Singleton
class LlmSettings @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secretStore = LlmSecretStore()

    init {
        migrateLegacyConfiguration()
    }

    @Synchronized
    fun profiles(): List<LlmProfile> = readStoredProfiles().map { it.toPublic() }

    @Synchronized
    fun profile(id: String): LlmProfile? =
        readStoredProfiles().firstOrNull { it.id == id }?.toPublic()

    @Synchronized
    fun defaultProfile(): LlmProfile? {
        val all = readStoredProfiles()
        return (all.firstOrNull { it.isDefault } ?: all.firstOrNull())?.toPublic()
    }

    @Synchronized
    fun resolve(profileId: String? = null): ResolvedLlmConfig {
        val all = readStoredProfiles()
        val stored = profileId?.let { id -> all.firstOrNull { it.id == id } }
            ?: all.firstOrNull { it.isDefault }
            ?: all.firstOrNull()
        if (stored == null) {
            val protocol = LlmProtocol.OPENAI_RESPONSES
            return ResolvedLlmConfig(
                profileId = "",
                name = "",
                protocol = protocol,
                baseUrl = "",
                apiKey = "",
                model = "",
                visionEnabled = false
            )
        }
        return ResolvedLlmConfig(
            profileId = stored.id,
            name = stored.name,
            protocol = stored.protocol,
            baseUrl = stored.baseUrl.trim().trimEnd('/'),
            apiKey = decryptSecret(stored.encryptedApiKey),
            model = stored.model.trim(),
            visionEnabled = stored.visionEnabled
        )
    }

    @Synchronized
    fun saveProfile(
        profile: LlmProfile,
        newApiKey: String? = null,
        makeDefault: Boolean = profile.isDefault
    ): LlmProfile {
        require(profile.name.trim().isNotBlank()) { "请填写配置名称" }
        require(profile.baseUrl.trim().startsWith("https://")) { "Base URL 必须使用 https://" }
        require(profile.model.trim().isNotBlank()) { "请填写模型名称" }

        val now = System.currentTimeMillis()
        val current = readStoredProfiles().toMutableList()
        val old = current.firstOrNull { it.id == profile.id }
        val secret = when {
            !newApiKey.isNullOrBlank() -> secretStore.encrypt(newApiKey.trim())
            old != null -> old.encryptedApiKey
            else -> ""
        }
        require(secret.isNotBlank()) { "请填写 API Key" }

        val shouldDefault = makeDefault || current.none { it.isDefault && it.id != profile.id }
        val saved = StoredProfile(
            id = profile.id.ifBlank { UUID.randomUUID().toString() },
            name = profile.name.trim(),
            protocol = profile.protocol,
            baseUrl = profile.baseUrl.trim().trimEnd('/'),
            model = profile.model.trim(),
            visionEnabled = profile.visionEnabled && profile.protocol.supportsVision,
            isDefault = shouldDefault,
            encryptedApiKey = secret,
            createdAt = old?.createdAt ?: now,
            updatedAt = now
        )
        current.removeAll { it.id == saved.id }
        if (shouldDefault) {
            current.replaceAll { it.copy(isDefault = false) }
        }
        current += saved
        writeStoredProfiles(current)
        return saved.toPublic()
    }

    @Synchronized
    fun setDefault(profileId: String) {
        val current = readStoredProfiles()
        require(current.any { it.id == profileId }) { "配置不存在" }
        writeStoredProfiles(current.map { it.copy(isDefault = it.id == profileId) })
    }

    @Synchronized
    fun deleteProfile(profileId: String) {
        val current = readStoredProfiles().filterNot { it.id == profileId }.toMutableList()
        if (current.isNotEmpty() && current.none { it.isDefault }) {
            current[0] = current[0].copy(isDefault = true)
        }
        writeStoredProfiles(current)
    }

    fun isConfigured(): Boolean {
        val config = resolve()
        return config.baseUrl.isNotBlank() && config.model.isNotBlank() && config.apiKey.isNotBlank()
    }

    private fun readStoredProfiles(): List<StoredProfile> {
        val raw = prefs.getString(KEY_PROFILES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val protocol = runCatching {
                        LlmProtocol.valueOf(item.getString("protocol"))
                    }.getOrDefault(LlmProtocol.OPENAI_CHAT_COMPATIBLE)
                    add(
                        StoredProfile(
                            id = item.optString("id"),
                            name = item.optString("name"),
                            protocol = protocol,
                            baseUrl = item.optString("baseUrl"),
                            model = item.optString("model"),
                            visionEnabled = item.optBoolean("visionEnabled", protocol.supportsVision),
                            isDefault = item.optBoolean("isDefault"),
                            encryptedApiKey = item.optString("apiKeySecret"),
                            createdAt = item.optLong("createdAt"),
                            updatedAt = item.optLong("updatedAt")
                        )
                    )
                }
            }.filter { it.id.isNotBlank() && it.name.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun writeStoredProfiles(profiles: List<StoredProfile>) {
        val array = JSONArray()
        profiles.sortedByDescending { it.isDefault }.forEach { profile ->
            array.put(
                JSONObject()
                    .put("id", profile.id)
                    .put("name", profile.name)
                    .put("protocol", profile.protocol.name)
                    .put("baseUrl", profile.baseUrl)
                    .put("model", profile.model)
                    .put("visionEnabled", profile.visionEnabled)
                    .put("isDefault", profile.isDefault)
                    .put("apiKeySecret", profile.encryptedApiKey)
                    .put("createdAt", profile.createdAt)
                    .put("updatedAt", profile.updatedAt)
            )
        }
        check(prefs.edit().putString(KEY_PROFILES, array.toString()).commit()) {
            "模型配置保存失败"
        }
    }

    private fun decryptSecret(encrypted: String): String =
        if (encrypted.isBlank()) "" else runCatching { secretStore.decrypt(encrypted) }.getOrDefault("")

    private fun migrateLegacyConfiguration() {
        if (prefs.contains(KEY_PROFILES)) return
        val oldApiKey = prefs.getString("api_key", "").orEmpty().trim()
        val oldBaseUrl = prefs.getString("base_url", "").orEmpty().trim()
        val oldModel = prefs.getString("model", "").orEmpty().trim()
        if (oldApiKey.isBlank() && oldBaseUrl.isBlank() && oldModel.isBlank()) return
        val now = System.currentTimeMillis()
        val profile = StoredProfile(
            id = UUID.randomUUID().toString(),
            name = "原有模型配置",
            protocol = LlmProtocol.OPENAI_CHAT_COMPATIBLE,
            baseUrl = oldBaseUrl.ifBlank { LlmProtocol.OPENAI_CHAT_COMPATIBLE.defaultBaseUrl },
            model = oldModel.ifBlank { LlmProtocol.OPENAI_CHAT_COMPATIBLE.defaultModel },
            visionEnabled = prefs.getBoolean("vision", true),
            isDefault = true,
            encryptedApiKey = if (oldApiKey.isBlank()) "" else secretStore.encrypt(oldApiKey),
            createdAt = now,
            updatedAt = now
        )
        writeStoredProfiles(listOf(profile))
        prefs.edit()
            .remove("enabled")
            .remove("provider")
            .remove("base_url")
            .remove("api_key")
            .remove("model")
            .remove("vision")
            .apply()
    }

    private data class StoredProfile(
        val id: String,
        val name: String,
        val protocol: LlmProtocol,
        val baseUrl: String,
        val model: String,
        val visionEnabled: Boolean,
        val isDefault: Boolean,
        val encryptedApiKey: String,
        val createdAt: Long,
        val updatedAt: Long
    ) {
        fun toPublic(): LlmProfile = LlmProfile(
            id = id,
            name = name,
            protocol = protocol,
            baseUrl = baseUrl,
            model = model,
            visionEnabled = visionEnabled,
            isDefault = isDefault,
            hasApiKey = encryptedApiKey.isNotBlank(),
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    companion object {
        private const val PREFS_NAME = "llm_settings"
        private const val KEY_PROFILES = "profiles_v2"
    }
}
