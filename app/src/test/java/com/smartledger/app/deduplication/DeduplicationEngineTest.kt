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
import kotlin.test.assertTrue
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

    @Test
    fun `wechat file replaces sparse auto capture within fifteen seconds`() = runBlocking {
        val existing = entity(
            direction = TransactionDirection.EXPENSE,
            type = TransactionType.PURCHASE,
            source = ExpenseSource.ACCESSIBILITY,
            merchant = "微信支付",
            transactionTime = 1_000_000
        )
        val incoming = parsed(
            direction = TransactionDirection.EXPENSE,
            type = TransactionType.PURCHASE,
            source = ExpenseSource.FILE_RULE,
            merchant = "详细收款方",
            productName = "详细商品",
            transactionTime = 1_010_000
        )

        val result = engine.deduplicate(incoming, "food", { null }) { _, _, _ -> listOf(existing) }

        assertTrue(result.isMerge)
        assertEquals(existing.id, result.expense.id)
        assertEquals("详细收款方", result.expense.merchant)
        assertEquals("详细商品", result.expense.productName)
        assertEquals(ExpenseSource.FILE_RULE.name, result.expense.source)
    }

    @Test
    fun `auto captures within fifteen seconds keep the first record`() = runBlocking {
        val existing = entity(
            direction = TransactionDirection.EXPENSE,
            type = TransactionType.PURCHASE,
            source = ExpenseSource.NOTIFICATION,
            merchant = "先采集",
            transactionTime = 1_000_000
        )
        val incoming = parsed(
            direction = TransactionDirection.EXPENSE,
            type = TransactionType.PURCHASE,
            source = ExpenseSource.SMS,
            merchant = "后采集",
            transactionTime = 1_015_000
        )

        val result = engine.deduplicate(incoming, "other", { null }) { _, _, _ -> listOf(existing) }

        assertTrue(result.isMerge)
        assertEquals("先采集", result.expense.merchant)
        assertEquals(ExpenseSource.NOTIFICATION.name, result.expense.source)
        assertEquals(1_000_000L, result.expense.transactionTime)
    }

    @Test
    fun `different merchants beyond fifteen seconds remain separate`() = runBlocking {
        val existing = entity(
            direction = TransactionDirection.EXPENSE,
            type = TransactionType.PURCHASE,
            source = ExpenseSource.ACCESSIBILITY,
            merchant = "自动采集",
            transactionTime = 1_000_000
        )
        val incoming = parsed(
            direction = TransactionDirection.EXPENSE,
            type = TransactionType.PURCHASE,
            source = ExpenseSource.FILE_RULE,
            merchant = "微信账单商户",
            transactionTime = 1_015_001
        )

        val result = engine.deduplicate(incoming, "other", { null }) { _, _, _ -> listOf(existing) }

        assertFalse(result.isMerge)
    }

    private fun parsed(
        direction: TransactionDirection,
        type: TransactionType,
        source: ExpenseSource = ExpenseSource.FILE_LLM,
        merchant: String = "测试商户",
        productName: String = "",
        transactionTime: Long = 1_000_000
    ) = ParsedExpense(
        amountFen = 1_000,
        merchant = merchant,
        productName = productName,
        payMethod = PayMethod.OTHER,
        source = source,
        direction = direction,
        transactionType = type,
        transactionTime = transactionTime,
        confidence = 90,
        rawData = "{}"
    )

    private fun entity(
        direction: TransactionDirection,
        type: TransactionType,
        source: ExpenseSource = ExpenseSource.MANUAL,
        merchant: String = "测试商户",
        transactionTime: Long = 1_000_000
    ) = ExpenseEntity(
        id = "existing",
        amountFen = 1_000,
        currency = "CNY",
        merchant = merchant,
        productName = "",
        categoryId = "other",
        payMethod = PayMethod.OTHER.name,
        payMethodLabel = PayMethod.OTHER.label,
        source = source.name,
        direction = direction.name,
        transactionType = type.name,
        transactionTime = transactionTime,
        createTime = 1_000_000,
        confidence = 60,
        rawData = "{}",
        externalTxnId = null,
        note = "",
        mergedFromIds = null
    )
}
