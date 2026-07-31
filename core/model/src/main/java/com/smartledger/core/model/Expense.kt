package com.smartledger.core.model

/**
 * 方法描述:统一账单领域模型（amountFen 为原币最小单位，含人民币换算值）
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
    val convertedAmountFen: Long? = if (currency == "CNY") amountFen else null,
    val exchangeRateToCny: Double? = if (currency == "CNY") 1.0 else null,
    val exchangeRateDate: String? = null,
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
    val note: String = "",
    val excludedFromStatistics: Boolean = false
) {
    /** 人民币统计口径；用户排除的记录和无可靠汇率外币不混入合计。 @author liujunjie */
    val statisticsAmountFen: Long
        get() = if (excludedFromStatistics) {
            0L
        } else {
            convertedAmountFen ?: if (currency == "CNY") amountFen else 0L
        }
}
