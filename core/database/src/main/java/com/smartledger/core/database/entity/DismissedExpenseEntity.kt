package com.smartledger.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 用户主动删除的自动采集记录，用于阻止同一旧事件被通知重放恢复。 @author liujunjie */
@Entity(
    tableName = "dismissed_expenses",
    indices = [
        Index(value = ["externalTxnId"]),
        Index(value = ["amountFen", "currency", "direction", "transactionTime"])
    ]
)
data class DismissedExpenseEntity(
    @PrimaryKey val expenseId: String,
    val amountFen: Long,
    val currency: String,
    val merchantKey: String,
    val direction: String,
    val transactionTime: Long,
    val externalTxnId: String?,
    val dismissedAt: Long
)
