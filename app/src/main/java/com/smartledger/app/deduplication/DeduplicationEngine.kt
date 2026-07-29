package com.smartledger.app.deduplication

import com.smartledger.app.parser.ParserUtils
import com.smartledger.core.database.entity.ExpenseEntity
import com.smartledger.core.database.ingest.DedupResult
import com.smartledger.core.database.ingest.DeduplicationHandler
import com.smartledger.core.model.ParsedExpense
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:消费去重引擎（外部 ID + 金额商户时间窗口）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增引擎
 */
@Singleton
class DeduplicationEngine @Inject constructor() : DeduplicationHandler {

    /**
     * 方法描述:对解析结果执行去重并生成待持久化实体
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 com.smartledger.core.database.ingest.DedupResult
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    override suspend fun deduplicate(
        parsed: ParsedExpense,
        categoryId: String,
        findByExternalTxnId: suspend (String) -> ExpenseEntity?,
        findCandidates: suspend (Long, Long, Long) -> List<ExpenseEntity>
    ): DedupResult {
        val externalId = parsed.externalTxnId
        if (!externalId.isNullOrBlank()) {
            findByExternalTxnId(externalId)?.let { existing ->
                return DedupResult(
                    expense = mergeExisting(existing, parsed, categoryId),
                    isMerge = true
                )
            }
        }
        val windowMs = 5 * 60 * 1000L
        val start = parsed.transactionTime - windowMs
        val end = parsed.transactionTime + windowMs
        val candidates = findCandidates(parsed.amountFen, start, end)
        val match = candidates.firstOrNull {
            it.direction == parsed.direction.name &&
                it.currency == parsed.currency &&
                ParserUtils.isSimilarMerchant(it.merchant, parsed.merchant)
        }
        if (match != null) {
            return DedupResult(
                expense = mergeExisting(match, parsed, categoryId),
                isMerge = true
            )
        }
        return DedupResult(
            expense = buildNew(parsed, categoryId),
            isMerge = false
        )
    }

    /**
     * 方法描述:合并已有记录与新高置信度数据
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun mergeExisting(
        existing: ExpenseEntity,
        incoming: ParsedExpense,
        categoryId: String
    ): ExpenseEntity {
        val keepIncoming = incoming.confidence >= existing.confidence
        return existing.copy(
            merchant = if (keepIncoming) incoming.merchant else existing.merchant,
            currency = if (keepIncoming) incoming.currency else existing.currency,
            convertedAmountFen = if (keepIncoming) incoming.convertedAmountFen else existing.convertedAmountFen,
            exchangeRateToCny = if (keepIncoming) incoming.exchangeRateToCny else existing.exchangeRateToCny,
            exchangeRateDate = if (keepIncoming) incoming.exchangeRateDate else existing.exchangeRateDate,
            categoryId = if (existing.categoryId == "other" && categoryId != "other") {
                categoryId
            } else {
                existing.categoryId
            },
            payMethod = if (keepIncoming) {
                incoming.payMethodId.ifBlank { incoming.payMethod.name }
            } else {
                existing.payMethod
            },
            payMethodLabel = if (keepIncoming) {
                incoming.payMethodLabel.ifBlank { incoming.payMethod.label }
            } else {
                existing.payMethodLabel.ifBlank { incoming.payMethod.label }
            },
            source = if (keepIncoming) incoming.source.name else existing.source,
            direction = if (keepIncoming) incoming.direction.name else existing.direction,
            transactionType = if (keepIncoming) {
                incoming.transactionType.name
            } else {
                existing.transactionType
            },
            productName = when {
                keepIncoming && incoming.productName.isNotBlank() -> incoming.productName
                existing.productName.isNotBlank() -> existing.productName
                else -> incoming.productName
            },
            transactionTime = if (keepIncoming) incoming.transactionTime else existing.transactionTime,
            confidence = maxOf(existing.confidence, incoming.confidence),
            rawData = if (keepIncoming) incoming.rawData else existing.rawData,
            externalTxnId = existing.externalTxnId ?: incoming.externalTxnId,
            note = if (keepIncoming && incoming.note.isNotBlank()) incoming.note else existing.note
        )
    }

    /**
     * 方法描述:从解析结果构建新消费实体
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     * 2026/7/22    liujunjie   v1.3.0      写入 productName
     */
    fun buildNew(parsed: ParsedExpense, categoryId: String): ExpenseEntity {
        val now = System.currentTimeMillis()
        return ExpenseEntity(
            id = UUID.randomUUID().toString(),
            amountFen = parsed.amountFen,
            currency = parsed.currency,
            convertedAmountFen = parsed.convertedAmountFen,
            exchangeRateToCny = parsed.exchangeRateToCny,
            exchangeRateDate = parsed.exchangeRateDate,
            merchant = parsed.merchant.trim(),
            productName = parsed.productName.trim(),
            categoryId = categoryId,
            payMethod = parsed.payMethodId.ifBlank { parsed.payMethod.name },
            payMethodLabel = parsed.payMethodLabel.ifBlank { parsed.payMethod.label },
            source = parsed.source.name,
            direction = parsed.direction.name,
            transactionType = parsed.transactionType.name,
            transactionTime = parsed.transactionTime,
            createTime = now,
            confidence = parsed.confidence,
            rawData = parsed.rawData,
            externalTxnId = parsed.externalTxnId,
            note = parsed.note,
            mergedFromIds = null
        )
    }
}
