package com.smartledger.core.model

/**
 * 方法描述:交易方向（出账/入账）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.1.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.1.0      新增枚举
 */
enum class TransactionDirection(val label: String) {
    EXPENSE("出账"),
    INCOME("入账")
}
