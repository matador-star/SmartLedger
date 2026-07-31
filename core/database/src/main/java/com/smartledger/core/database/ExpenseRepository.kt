package com.smartledger.core.database

import androidx.room.withTransaction
import com.smartledger.core.common.time.DayRange
import com.smartledger.core.database.dao.CategoryDao
import com.smartledger.core.database.dao.ExpenseDao
import com.smartledger.core.database.dao.DismissedExpenseDao
import com.smartledger.core.database.dao.RawTransactionDao
import com.smartledger.core.database.entity.RawTransactionEntity
import com.smartledger.core.database.entity.DismissedExpenseEntity
import com.smartledger.core.database.ingest.CategoryResolver
import com.smartledger.core.database.ingest.DeduplicationHandler
import com.smartledger.core.model.Category
import com.smartledger.core.model.CategorySpend
import com.smartledger.core.model.Expense
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
// RawTransactionEntity used by observeRecentRaw / saveRawCapture


/**
 * 方法描述:消费与分类仓储（Phase1：手动记账 + 统计查询）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增仓储
 */
@Singleton
class ExpenseRepository @Inject constructor(
    private val database: SmartLedgerDatabase,
    private val expenseDao: ExpenseDao,
    private val categoryDao: CategoryDao,
    private val rawTransactionDao: RawTransactionDao,
    private val dismissedExpenseDao: DismissedExpenseDao,
    private val categoryResolver: CategoryResolver,
    private val deduplicationHandler: DeduplicationHandler
) {

    /** 持久化结果用于区分真正新增与合并，避免重复发送“已入账”提醒。 @author liujunjie */
    data class IngestResult(
        val expenseId: String,
        val isNew: Boolean,
        val wasDismissed: Boolean = false
    )

    /**
     * 方法描述:观察全部分类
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
    fun observeCategories(): Flow<List<Category>> {
        return categoryDao.observeAll().map { list -> list.map(EntityMapper::toDomain) }
    }

    /**
     * 方法描述:观察今日消费列表（附带分类名）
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
    fun observeTodayExpenses(): Flow<List<Expense>> {
        val start = DayRange.startOfTodayMillis()
        val end = DayRange.startOfTomorrowMillis()
        return combine(
            expenseDao.observeInRange(start, end),
            categoryDao.observeAll()
        ) { expenses, categories ->
            val nameMap = categories.associate { it.id to it.name }
            expenses.map { EntityMapper.toDomain(it, nameMap[it.categoryId].orEmpty()) }
        }
    }

    /**
     * 方法描述:观察今日总支出（分）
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
    fun observeTodayTotalFen(): Flow<Long> {
        return expenseDao.observeTotalFen(
            DayRange.startOfTodayMillis(),
            DayRange.startOfTomorrowMillis()
        )
    }

    /**
     * 方法描述:观察今日分类占比数据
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
    fun observeTodayCategorySpend(): Flow<List<CategorySpend>> {
        return expenseDao.observeCategorySpend(
            DayRange.startOfTodayMillis(),
            DayRange.startOfTomorrowMillis()
        )
    }

    /**
     * 方法描述:观察今日消费笔数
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
    fun observeTodayCount(): Flow<Int> {
        return expenseDao.observeCount(
            DayRange.startOfTodayMillis(),
            DayRange.startOfTomorrowMillis()
        )
    }

    /**
     * 方法描述:新增手动记账（金额入参为分）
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
    suspend fun addManualExpense(
        amountFen: Long,
        merchant: String,
        categoryId: String,
        payMethod: PayMethod,
        payMethodId: String = payMethod.name,
        payMethodLabel: String = payMethod.label,
        note: String,
        transactionTime: Long = System.currentTimeMillis(),
        direction: TransactionDirection = TransactionDirection.EXPENSE,
        productName: String = ""
    ) {
        val now = System.currentTimeMillis()
        val expense = Expense(
            id = UUID.randomUUID().toString(),
            amountFen = amountFen,
            convertedAmountFen = amountFen,
            merchant = merchant.trim(),
            productName = productName.trim(),
            categoryId = categoryId,
            payMethod = payMethod,
            payMethodId = payMethodId,
            payMethodLabel = payMethodLabel,
            source = ExpenseSource.MANUAL,
            direction = direction,
            transactionTime = transactionTime,
            createTime = now,
            confidence = 100,
            rawData = """{"manual":true,"note":"$note"}""",
            note = note.trim()
        )
        expenseDao.upsert(EntityMapper.toEntity(expense))
    }

    /**
     * 方法描述:删除一条消费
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
    suspend fun deleteExpense(id: String) {
        database.withTransaction {
            val expense = expenseDao.findById(id)
            if (expense != null && expense.source in AUTO_CAPTURE_SOURCES) {
                dismissedExpenseDao.upsert(
                    DismissedExpenseEntity(
                        expenseId = expense.id,
                        amountFen = expense.amountFen,
                        currency = expense.currency,
                        merchantKey = merchantKey(expense.merchant),
                        direction = expense.direction,
                        transactionTime = expense.transactionTime,
                        externalTxnId = expense.externalTxnId,
                        dismissedAt = System.currentTimeMillis()
                    )
                )
            }
            expenseDao.deleteById(id)
        }
    }

    /**
     * 方法描述:按 ID 查询单条消费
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
    suspend fun getExpenseById(id: String): Expense? {
        val entity = expenseDao.findById(id) ?: return null
        val categoryName = categoryDao.findById(entity.categoryId)?.name.orEmpty()
        return EntityMapper.toDomain(entity, categoryName)
    }

    /**
     * 方法描述:保存原始采集样本（无论是否解析成功，用于诊断漏记）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21 java.lang.String
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/21    liujunjie   v1.0.1      新增方法
     */
    suspend fun saveRawCapture(source: String, payload: String): String {
        val id = UUID.randomUUID().toString()
        rawTransactionDao.insert(
            RawTransactionEntity(
                id = id,
                source = source,
                payload = payload,
                capturedAt = System.currentTimeMillis(),
                parsed = false,
                expenseId = null
            )
        )
        return id
    }

    /**
     * 方法描述:观察最近原始采集记录
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/21    liujunjie   v1.0.1      新增方法
     */
    fun observeRecentRaw(limit: Int = 50): Flow<List<RawTransactionEntity>> {
        return rawTransactionDao.observeRecent(limit)
    }

    /**
     * 方法描述:观察原始采集总数
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/21    liujunjie   v1.0.1      新增方法
     */
    fun observeRawCount(): Flow<Int> = rawTransactionDao.observeCount()

    /** 为本机清理预览提供账单和来源证据，不包含解密操作。 @author liujunjie */
    suspend fun cleanupSnapshot(): Pair<List<com.smartledger.core.database.entity.ExpenseEntity>, List<RawTransactionEntity>> =
        expenseDao.listAll() to rawTransactionDao.listAll()

    /** 用户确认后在单个事务中删除明确误采记录并写入防恢复标记。 @author liujunjie */
    suspend fun deleteConfirmedDirtyExpenses(ids: Collection<String>) {
        database.withTransaction { ids.forEach { deleteExpense(it) } }
    }

    suspend fun ingestParsedExpense(
        parsed: ParsedExpense,
        existingRawId: String? = null,
        categoryOverrideId: String? = null,
        allowFuzzyDedup: Boolean = true
    ): String = ingestParsedExpenseWithResult(
        parsed = parsed,
        existingRawId = existingRawId,
        categoryOverrideId = categoryOverrideId,
        allowFuzzyDedup = allowFuzzyDedup
    ).expenseId

    /** 返回是否新增；合并已有记录时不得再次对用户宣称“已入账”。 @author liujunjie */
    suspend fun ingestParsedExpenseWithResult(
        parsed: ParsedExpense,
        existingRawId: String? = null,
        categoryOverrideId: String? = null,
        allowFuzzyDedup: Boolean = true
    ): IngestResult {
        val rawId = existingRawId ?: run {
            val id = UUID.randomUUID().toString()
            rawTransactionDao.insert(
                RawTransactionEntity(
                    id = id,
                    source = parsed.source.name,
                    payload = parsed.rawData,
                    capturedAt = System.currentTimeMillis(),
                    parsed = false,
                    expenseId = null
                )
            )
            id
        }
        if (parsed.source.name in AUTO_CAPTURE_SOURCES) {
            val dismissed = parsed.externalTxnId?.takeIf { it.isNotBlank() }
                ?.let { dismissedExpenseDao.findByExternalTxnId(it) }
                ?: dismissedExpenseDao.findMatching(
                    amountFen = parsed.amountFen,
                    currency = parsed.currency,
                    direction = parsed.direction.name,
                    merchantKey = merchantKey(parsed.merchant),
                    startInclusive = parsed.transactionTime - DISMISSED_MATCH_WINDOW_MS,
                    endInclusive = parsed.transactionTime + DISMISSED_MATCH_WINDOW_MS
                )
            if (dismissed != null) {
                rawTransactionDao.markParsed(rawId, dismissed.expenseId)
                return IngestResult(
                    expenseId = dismissed.expenseId,
                    isNew = false,
                    wasDismissed = true
                )
            }
        }
        val categoryId = categoryOverrideId
            ?: categoryResolver.resolveCategory(parsed.merchant, parsed.categoryHint)
        val dedup = deduplicationHandler.deduplicate(
            parsed = parsed,
            categoryId = categoryId,
            findByExternalTxnId = { expenseDao.findByExternalTxnId(it) },
            findCandidates = { amount, start, end ->
                when {
                    allowFuzzyDedup -> expenseDao.findCandidatesForDedup(amount, start, end)
                    parsed.source.name in FILE_IMPORT_SOURCES -> {
                        expenseDao.findCandidatesForDedup(amount, start, end)
                            .filter {
                                it.source in AUTO_CAPTURE_SOURCES &&
                                    kotlin.math.abs(it.transactionTime - parsed.transactionTime) <=
                                    FILE_RECONCILIATION_WINDOW_MS
                            }
                    }
                    else -> emptyList()
                }
            }
        )
        expenseDao.upsert(dedup.expense)
        rawTransactionDao.markParsed(rawId, dedup.expense.id)
        return IngestResult(expenseId = dedup.expense.id, isNew = !dedup.isMerge)
    }

    /**
     * 在一个 Room 事务中确认整批导入结果；任一记录失败会回滚整批。
     *
     * @author liujunjie
     * @since 2026/7/29
     */
    suspend fun ingestParsedExpensesAtomically(
        items: List<ParsedExpense>,
        categoryOverrideIds: List<String?>
    ): List<String> {
        require(items.isNotEmpty()) { "没有可保存的账单" }
        require(items.size == categoryOverrideIds.size) { "账单与分类数量不一致" }
        return database.withTransaction {
            items.mapIndexed { index, parsed ->
                ingestParsedExpense(
                    parsed = parsed,
                    categoryOverrideId = categoryOverrideIds[index],
                    // A statement can legitimately contain two equal purchases in
                    // five minutes. External transaction IDs still deduplicate,
                    // but fuzzy matching must never collapse rows in one import.
                    allowFuzzyDedup = false
                )
            }
        }
    }

    /** 将同一交易的补充采集样本关联到已入账账单。 */
    suspend fun markRawParsed(rawId: String, expenseId: String) {
        rawTransactionDao.markParsed(rawId, expenseId)
    }

    private fun merchantKey(value: String): String = value.lowercase()
        .filter { it.isLetterOrDigit() }

    private companion object {
        val AUTO_CAPTURE_SOURCES = setOf("NOTIFICATION", "SMS", "ACCESSIBILITY")
        val FILE_IMPORT_SOURCES = setOf("FILE_RULE", "FILE_LLM")
        const val FILE_RECONCILIATION_WINDOW_MS = 15_000L
        const val DISMISSED_MATCH_WINDOW_MS = 5 * 60 * 1000L
    }

    /**
     * 方法描述:用户纠正分类并保存商户规则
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
    suspend fun correctCategory(expenseId: String, categoryId: String) {
        val expense = expenseDao.findById(expenseId) ?: return
        expenseDao.updateCategory(expenseId, categoryId)
        categoryResolver.saveUserRule(expense.merchant, categoryId)
    }

    /**
     * 方法描述:更新消费记录（手动编辑）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/21    liujunjie   v1.0.1      新增方法
     */
    suspend fun updateExpense(
        id: String,
        amountFen: Long,
        currency: String = "CNY",
        convertedAmountFen: Long? = if (currency == "CNY") amountFen else null,
        exchangeRateToCny: Double? = if (currency == "CNY") 1.0 else null,
        exchangeRateDate: String? = null,
        merchant: String,
        categoryId: String,
        payMethod: PayMethod,
        note: String,
        transactionTime: Long,
        direction: TransactionDirection = TransactionDirection.EXPENSE,
        productName: String = "",
        payMethodId: String = payMethod.name,
        payMethodLabel: String = payMethod.label,
        excludedFromStatistics: Boolean = false
    ) {
        val existing = expenseDao.findById(id) ?: return
        expenseDao.upsert(
            existing.copy(
                amountFen = amountFen,
                currency = currency,
                convertedAmountFen = convertedAmountFen,
                exchangeRateToCny = exchangeRateToCny,
                exchangeRateDate = exchangeRateDate,
                merchant = merchant.trim(),
                productName = productName.trim(),
                categoryId = categoryId,
                payMethod = payMethodId.ifBlank { payMethod.name },
                payMethodLabel = payMethodLabel.ifBlank { payMethod.label },
                direction = direction.name,
                note = note.trim(),
                transactionTime = transactionTime,
                excludedFromStatistics = excludedFromStatistics,
                confidence = 100
            )
        )
        categoryResolver.saveUserRule(merchant.trim(), categoryId)
    }

    /**
     * 方法描述:按区间拉取账单（分析用）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    suspend fun listExpensesInRange(startInclusive: Long, endExclusive: Long): List<Expense> {
        val nameMap = categoryDao.observeAll().first().associate { it.id to it.name }
        return expenseDao.listInRange(startInclusive, endExclusive).map {
            EntityMapper.toDomain(it, nameMap[it.categoryId].orEmpty())
        }
    }

    fun observeTotalFenByDirection(
        start: Long,
        end: Long,
        direction: TransactionDirection
    ): Flow<Long> = expenseDao.observeTotalFenByDirection(start, end, direction.name)

    fun observeCategorySpendByDirection(
        start: Long,
        end: Long,
        direction: TransactionDirection
    ): Flow<List<CategorySpend>> =
        expenseDao.observeCategorySpendByDirection(start, end, direction.name)

    fun observeExpensesInRange(start: Long, end: Long): Flow<List<Expense>> {
        return combine(
            expenseDao.observeInRange(start, end),
            categoryDao.observeAll()
        ) { expenses, categories ->
            val nameMap = categories.associate { it.id to it.name }
            expenses.map { EntityMapper.toDomain(it, nameMap[it.categoryId].orEmpty()) }
        }
    }
}
