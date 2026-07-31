package com.smartledger.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartledger.core.database.entity.DismissedExpenseEntity

/** 已删除自动账单的防恢复查询。 @author liujunjie */
@Dao
interface DismissedExpenseDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DismissedExpenseEntity)

    @Query("SELECT * FROM dismissed_expenses WHERE externalTxnId = :externalTxnId LIMIT 1")
    suspend fun findByExternalTxnId(externalTxnId: String): DismissedExpenseEntity?

    @Query(
        """
        SELECT * FROM dismissed_expenses
        WHERE amountFen = :amountFen
          AND currency = :currency
          AND direction = :direction
          AND merchantKey = :merchantKey
          AND transactionTime BETWEEN :startInclusive AND :endInclusive
        LIMIT 1
        """
    )
    suspend fun findMatching(
        amountFen: Long,
        currency: String,
        direction: String,
        merchantKey: String,
        startInclusive: Long,
        endInclusive: Long
    ): DismissedExpenseEntity?
}
