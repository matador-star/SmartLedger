package com.smartledger.core.database

import com.smartledger.core.database.entity.CategoryEntity
import com.smartledger.core.database.entity.ExpenseEntity
import com.smartledger.core.model.Category
import com.smartledger.core.model.Expense
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import com.smartledger.core.model.TransactionType

/**
 * 方法描述:数据库实体与领域模型互转
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.4.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增映射
 * 2026/7/22    liujunjie   v1.4.0      映射 payMethodLabel
 */
object EntityMapper {

    /**
     * 方法描述:ExpenseEntity 转 Expense
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      回显自定义支付方式名
     */
    fun toDomain(entity: ExpenseEntity, categoryName: String = ""): Expense {
        val method = runCatching { PayMethod.valueOf(entity.payMethod) }
            .getOrDefault(PayMethod.OTHER)
        val label = entity.payMethodLabel.ifBlank { method.label }
        return Expense(
            id = entity.id,
            amountFen = entity.amountFen,
            currency = entity.currency,
            convertedAmountFen = entity.convertedAmountFen,
            exchangeRateToCny = entity.exchangeRateToCny,
            exchangeRateDate = entity.exchangeRateDate,
            merchant = entity.merchant,
            productName = entity.productName,
            categoryId = entity.categoryId,
            categoryName = categoryName,
            payMethod = method,
            payMethodId = entity.payMethod,
            payMethodLabel = label,
            source = runCatching { ExpenseSource.valueOf(entity.source) }
                .getOrDefault(ExpenseSource.MANUAL),
            direction = runCatching { TransactionDirection.valueOf(entity.direction) }
                .getOrDefault(TransactionDirection.EXPENSE),
            transactionType = runCatching { TransactionType.valueOf(entity.transactionType) }
                .getOrDefault(TransactionType.PURCHASE),
            transactionTime = entity.transactionTime,
            createTime = entity.createTime,
            confidence = entity.confidence,
            rawData = entity.rawData,
            externalTxnId = entity.externalTxnId,
            note = entity.note,
            excludedFromStatistics = entity.excludedFromStatistics
        )
    }

    /**
     * 方法描述:Expense 转 ExpenseEntity
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.4.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.4.0      写入 payMethodLabel
     */
    fun toEntity(expense: Expense): ExpenseEntity {
        return ExpenseEntity(
            id = expense.id,
            amountFen = expense.amountFen,
            currency = expense.currency,
            convertedAmountFen = expense.convertedAmountFen,
            exchangeRateToCny = expense.exchangeRateToCny,
            exchangeRateDate = expense.exchangeRateDate,
            merchant = expense.merchant,
            productName = expense.productName,
            categoryId = expense.categoryId,
            payMethod = expense.payMethodId.ifBlank { expense.payMethod.name },
            payMethodLabel = expense.payMethodLabel.ifBlank { expense.payMethod.label },
            source = expense.source.name,
            direction = expense.direction.name,
            transactionType = expense.transactionType.name,
            transactionTime = expense.transactionTime,
            createTime = expense.createTime,
            confidence = expense.confidence,
            rawData = expense.rawData,
            externalTxnId = expense.externalTxnId,
            note = expense.note,
            mergedFromIds = null,
            excludedFromStatistics = expense.excludedFromStatistics
        )
    }

    fun toDomain(entity: CategoryEntity): Category {
        return Category(
            id = entity.id,
            name = entity.name,
            icon = entity.icon,
            sortOrder = entity.sortOrder,
            isSystem = entity.isSystem
        )
    }
}
