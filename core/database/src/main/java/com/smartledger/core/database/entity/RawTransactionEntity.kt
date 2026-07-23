package com.smartledger.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 方法描述:原始交易采集表，支持重解析
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增实体
 */
@Entity(tableName = "raw_transactions")
data class RawTransactionEntity(
    @PrimaryKey val id: String,
    val source: String,
    val payload: String,
    val capturedAt: Long,
    val parsed: Boolean,
    val expenseId: String?
)
