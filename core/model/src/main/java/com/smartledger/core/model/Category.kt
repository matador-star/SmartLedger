package com.smartledger.core.model

/**
 * 方法描述:消费分类领域模型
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
data class Category(
    val id: String,
    val name: String,
    val icon: String = "",
    val sortOrder: Int = 0,
    val isSystem: Boolean = true
)
