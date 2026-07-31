package com.smartledger.app.llm

import com.smartledger.app.privacy.PayloadCrypto
import com.smartledger.core.database.dao.LlmRequestLogDao
import com.smartledger.core.database.entity.LlmRequestLogEntity
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 负责请求正文的设备端加解密，API Key 从不进入日志。 @author liujunjie */
@Singleton
class LlmRequestLogRepository @Inject constructor(
    private val dao: LlmRequestLogDao,
    private val crypto: PayloadCrypto
) {
    data class Log(
        val id: String,
        val profileName: String,
        val model: String,
        val operation: String,
        val requestedAt: Long,
        val durationMs: Long,
        val success: Boolean,
        val prompt: String = "",
        val response: String = "",
        val error: String = ""
    )

    fun record(
        config: ResolvedLlmConfig,
        operation: String,
        requestedAt: Long,
        durationMs: Long,
        prompt: String,
        response: String,
        error: String
    ) {
        dao.insert(
            LlmRequestLogEntity(
                id = UUID.randomUUID().toString(),
                profileId = config.profileId,
                profileName = config.name.ifBlank { "未命名配置" },
                model = config.model,
                operation = operation,
                requestedAt = requestedAt,
                durationMs = durationMs,
                success = error.isBlank(),
                encryptedPrompt = crypto.encryptAtRest(prompt),
                encryptedResponse = crypto.encryptAtRest(response),
                encryptedError = crypto.encryptAtRest(error)
            )
        )
    }

    fun observeAll(): Flow<List<Log>> = dao.observeAll().map { rows ->
        rows.map { it.toLog(includeContent = false) }
    }

    suspend fun find(id: String): Log? = dao.findById(id)?.toLog(includeContent = true)

    private fun LlmRequestLogEntity.toLog(includeContent: Boolean): Log = Log(
        id = id,
        profileName = profileName,
        model = model,
        operation = operation,
        requestedAt = requestedAt,
        durationMs = durationMs,
        success = success,
        prompt = if (includeContent) decrypt(encryptedPrompt) else "",
        response = if (includeContent) decrypt(encryptedResponse) else "",
        error = if (includeContent) decrypt(encryptedError) else ""
    )

    private fun decrypt(value: String): String = runCatching { crypto.decryptAtRest(value) }
        .getOrDefault("内容解密失败")
}
