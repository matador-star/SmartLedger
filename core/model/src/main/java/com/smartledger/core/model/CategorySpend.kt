package com.smartledger.core.model

/**
 * 方法描述:分类消费汇总（金额单位：分）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增模型
 */
data class CategorySpend(
    val categoryId: String,
    val categoryName: String,
    val totalFen: Long,
    val count: Int
)
