package com.smartledger.core.model

/**
 * 方法描述:统一账单领域模型（金额单位：分，含出入账与商品）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增模型
 * 2026/7/22    liujunjie   v1.2.0      增加交易方向
 * 2026/7/22    liujunjie   v1.3.0      增加商品信息
 */
data class Expense(
    val id: String,
    val amountFen: Long,
    val currency: String = "CNY",
    val merchant: String,
    val productName: String = "",
    val categoryId: String,
    val categoryName: String = "",
    val payMethod: PayMethod,
    val payMethodId: String = payMethod.name,
    val payMethodLabel: String = payMethod.label,
    val source: ExpenseSource,
    val direction: TransactionDirection = TransactionDirection.EXPENSE,
    val transactionType: TransactionType = TransactionType.PURCHASE,
    val transactionTime: Long,
    val createTime: Long,
    val confidence: Int,
    val rawData: String = "",
    val externalTxnId: String? = null,
    val note: String = ""
)
