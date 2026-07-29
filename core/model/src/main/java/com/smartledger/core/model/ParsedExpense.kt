package com.smartledger.core.model

/**
 * 方法描述:解析后的待入库账单（amountFen 为原币最小单位）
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
data class ParsedExpense(
    val amountFen: Long,
    /** ISO 4217 原币代码；amountFen 表示该币种最小单位。 */
    val currency: String = "CNY",
    /** 折合人民币分；外币汇率暂不可用时为 null，不进入人民币统计。 */
    val convertedAmountFen: Long? = if (currency == "CNY") amountFen else null,
    val exchangeRateToCny: Double? = if (currency == "CNY") 1.0 else null,
    val exchangeRateDate: String? = null,
    val merchant: String,
    val productName: String = "",
    val payMethod: PayMethod,
    /** 保留用户从可配置支付方式中选中的原始 ID 与显示名。 */
    val payMethodId: String = payMethod.name,
    val payMethodLabel: String = payMethod.label,
    val source: ExpenseSource,
    val direction: TransactionDirection = TransactionDirection.EXPENSE,
    val transactionType: TransactionType = TransactionType.PURCHASE,
    val transactionTime: Long,
    val confidence: Int,
    val rawData: String,
    val externalTxnId: String? = null,
    val categoryHint: String? = null,
    val note: String = ""
)
