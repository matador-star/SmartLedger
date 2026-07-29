package com.smartledger.core.model

/**
 * 方法描述:账单数据来源枚举
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增枚举
 * 2026/7/22    liujunjie   v1.2.0      增加截图导入来源
 */
enum class ExpenseSource(val label: String) {
    NOTIFICATION("通知"),
    SMS("短信"),
    ACCESSIBILITY("无障碍"),
    MANUAL("手动"),
    IMAGE_RULE("截图规则"),
    IMAGE_LLM("截图AI"),
    FILE_RULE("文件规则"),
    FILE_LLM("文件AI")
}
