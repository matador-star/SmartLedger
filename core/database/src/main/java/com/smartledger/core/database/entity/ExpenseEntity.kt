package com.smartledger.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 方法描述:账单记录表实体（amountFen 为原币最小单位）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增实体
 * 2026/7/22    liujunjie   v1.2.0      增加 direction
 * 2026/7/22    liujunjie   v1.3.0      增加 productName
 */
@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["transactionTime"]),
        Index(value = ["amountFen", "merchant", "transactionTime"]),
        Index(value = ["externalTxnId"]),
        Index(value = ["direction"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val amountFen: Long,
    val currency: String,
    val convertedAmountFen: Long? = if (currency == "CNY") amountFen else null,
    val exchangeRateToCny: Double? = if (currency == "CNY") 1.0 else null,
    val exchangeRateDate: String? = null,
    val merchant: String,
    val productName: String,
    val categoryId: String,
    val payMethod: String,
    val payMethodLabel: String,
    val source: String,
    val direction: String,
    val transactionType: String,
    val transactionTime: Long,
    val createTime: Long,
    val confidence: Int,
    val rawData: String,
    val externalTxnId: String?,
    val note: String,
    val mergedFromIds: String?,
    val excludedFromStatistics: Boolean = false
)
