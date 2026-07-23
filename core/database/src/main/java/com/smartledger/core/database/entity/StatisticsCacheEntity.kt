package com.smartledger.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 方法描述:统计缓存表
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
@Entity(tableName = "statistics_cache")
data class StatisticsCacheEntity(
    @PrimaryKey val cacheKey: String,
    val payloadJson: String,
    val updatedAt: Long
)
