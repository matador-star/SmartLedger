package com.smartledger.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 加密保存的大模型请求审计元数据；正文由应用层加密。 @author liujunjie */
@Entity(tableName = "llm_request_logs", indices = [Index(value = ["requestedAt"])])
data class LlmRequestLogEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val profileName: String,
    val model: String,
    val operation: String,
    val requestedAt: Long,
    val durationMs: Long,
    val success: Boolean,
    val encryptedPrompt: String,
    val encryptedResponse: String,
    val encryptedError: String
)
