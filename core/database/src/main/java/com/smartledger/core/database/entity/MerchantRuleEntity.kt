package com.smartledger.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 方法描述:商户分类学习规则表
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
@Entity(tableName = "merchant_rules")
data class MerchantRuleEntity(
    @PrimaryKey val merchant: String,
    val categoryId: String,
    val createTime: Long,
    val count: Int
)
