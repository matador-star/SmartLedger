package com.smartledger.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartledger.core.database.entity.LlmRequestLogEntity
import kotlinx.coroutines.flow.Flow

/** 大模型请求审计日志访问。 @author liujunjie */
@Dao
interface LlmRequestLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(entity: LlmRequestLogEntity)

    @Query("SELECT * FROM llm_request_logs ORDER BY requestedAt DESC")
    fun observeAll(): Flow<List<LlmRequestLogEntity>>

    @Query("SELECT * FROM llm_request_logs WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): LlmRequestLogEntity?
}
