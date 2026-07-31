package com.smartledger.app.stats

import android.content.Context
import com.smartledger.app.collector.LedgerNotifications
import com.smartledger.app.collector.PaymentPrivacyFilter
import com.smartledger.core.database.EntityMapper
import com.smartledger.core.database.ExpenseRepository
import com.smartledger.core.model.Expense
import javax.inject.Inject
import javax.inject.Singleton
import dagger.hilt.android.qualifiers.ApplicationContext

/** 仅自动选择有强营销证据的旧自动采集账单；文件和手动证据始终受保护。 @author liujunjie */
@Singleton
class LedgerCleanupService @Inject constructor(
    private val repository: ExpenseRepository,
    @ApplicationContext private val context: Context
) {
    data class Candidate(
        val expense: Expense,
        val reason: String,
        val evidenceSources: List<String>
    )

    data class Preview(
        val confirmedDirty: List<Candidate>,
        val protectedCount: Int,
        val reviewItems: List<Candidate>
    ) {
        val confirmedAmountFen: Long get() = confirmedDirty.sumOf { it.expense.statisticsAmountFen }
        val reviewCount: Int get() = reviewItems.size
    }

    suspend fun preview(): Preview {
        val (expenses, raw) = repository.cleanupSnapshot()
        val fileBackedIds = raw.filter { it.source in FILE_SOURCES }.mapNotNull { it.expenseId }.toSet()
        val confirmed = mutableListOf<Candidate>()
        var protected = 0
        val review = mutableListOf<Candidate>()
        expenses.forEach { entity ->
            val evidence = raw.filter { it.expenseId == entity.id }.map { it.source }.distinct()
            val isProtected = entity.source in PROTECTED_SOURCES || entity.id in fileBackedIds ||
                entity.confidence >= 100
            val isAuto = entity.source in AUTO_SOURCES
            val adText = listOf(entity.merchant, entity.productName, entity.note).joinToString(" ")
            when {
                isProtected -> protected++
                isAuto && PaymentPrivacyFilter.isLikelyAdvertisement(adText) ->
                    confirmed += Candidate(
                        expense = EntityMapper.toDomain(entity),
                        reason = "命中明确营销文案",
                        evidenceSources = evidence.ifEmpty { listOf(entity.source) }
                    )
                isAuto -> review += Candidate(
                    expense = EntityMapper.toDomain(entity),
                    reason = "自动采集且没有微信文件证据",
                    evidenceSources = evidence.ifEmpty { listOf(entity.source) }
                )
                else -> protected++
            }
        }
        return Preview(confirmed, protected, review)
    }

    suspend fun clean(expenseIds: Collection<String>) {
        repository.deleteConfirmedDirtyExpenses(expenseIds)
        expenseIds.forEach { LedgerNotifications.cancelEntry(context, it) }
    }

    private companion object {
        val AUTO_SOURCES = setOf("NOTIFICATION", "SMS", "ACCESSIBILITY")
        val FILE_SOURCES = setOf("FILE_RULE", "FILE_LLM")
        val PROTECTED_SOURCES = FILE_SOURCES + "MANUAL"
    }
}
