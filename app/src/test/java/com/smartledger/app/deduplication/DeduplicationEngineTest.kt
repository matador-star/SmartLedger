package com.smartledger.app.deduplication

import com.smartledger.core.database.entity.ExpenseEntity
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import com.smartledger.core.model.TransactionType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking

/** 去重必须保留方向与交易业务类型，且不可把退款合并到消费。 @author liujunjie */
class DeduplicationEngineTest {
    private val engine = DeduplicationEngine()

    @Test
    fun `opposite directions never fuzzy merge`() = runBlocking {
        val existing = entity(direction = TransactionDirection.EXPENSE, type = TransactionType.PURCHASE)
        val incoming = parsed(direction = TransactionDirection.INCOME, type = TransactionType.REFUND)

        val result = engine.deduplicate(
            parsed = incoming,
            categoryId = "other",
            findByExternalTxnId = { null },
            findCandidates = { _, _, _ -> listOf(existing) }
        )

        assertFalse(result.isMerge)
        assertEquals(TransactionType.REFUND.name, result.expense.transactionType)
    }

    @Test
    fun `higher confidence merge carries transaction type`() {
        val existing = entity(direction = TransactionDirection.INCOME, type = TransactionType.OTHER)
        val incoming = parsed(direction = TransactionDirection.INCOME, type = TransactionType.REFUND)

        val merged = engine.mergeExisting(existing, incoming, "other")

        assertEquals(TransactionType.REFUND.name, merged.transactionType)
    }

    private fun parsed(
        direction: TransactionDirection,
        type: TransactionType
    ) = ParsedExpense(
        amountFen = 1_000,
        merchant = "测试商户",
        payMethod = PayMethod.OTHER,
        source = ExpenseSource.FILE_LLM,
        direction = direction,
        transactionType = type,
        transactionTime = 1_000_000,
        confidence = 90,
        rawData = "{}"
    )

    private fun entity(
        direction: TransactionDirection,
        type: TransactionType
    ) = ExpenseEntity(
        id = "existing",
        amountFen = 1_000,
        currency = "CNY",
        merchant = "测试商户",
        productName = "",
        categoryId = "other",
        payMethod = PayMethod.OTHER.name,
        payMethodLabel = PayMethod.OTHER.label,
        source = ExpenseSource.MANUAL.name,
        direction = direction.name,
        transactionType = type.name,
        transactionTime = 1_000_000,
        createTime = 1_000_000,
        confidence = 60,
        rawData = "{}",
        externalTxnId = null,
        note = "",
        mergedFromIds = null
    )
}
