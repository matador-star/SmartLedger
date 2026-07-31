package com.smartledger.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.smartledger.core.database.dao.CategoryDao
import com.smartledger.core.database.dao.ExpenseDao
import com.smartledger.core.database.dao.DismissedExpenseDao
import com.smartledger.core.database.dao.LlmRequestLogDao
import com.smartledger.core.database.dao.MerchantRuleDao
import com.smartledger.core.database.dao.PaymentSourceDao
import com.smartledger.core.database.dao.RawTransactionDao
import com.smartledger.core.database.entity.CategoryEntity
import com.smartledger.core.database.entity.ExpenseEntity
import com.smartledger.core.database.entity.DismissedExpenseEntity
import com.smartledger.core.database.entity.LlmRequestLogEntity
import com.smartledger.core.database.entity.MerchantRuleEntity
import com.smartledger.core.database.entity.PaymentSourceEntity
import com.smartledger.core.database.entity.RawTransactionEntity
import com.smartledger.core.database.entity.StatisticsCacheEntity

/**
 * 方法描述:本地 Room 数据库（Phase1 明文；后续可接入 SQLCipher 加密）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增数据库
 * 2026/7/22    liujunjie   v1.2.1      约定用 DatabaseMigrations 升级，不清库
 * 2026/7/22    liujunjie   v1.3.0      version=3 productName
 * 2026/7/22    liujunjie   v1.4.0      version=4 payMethodLabel
 */
@Database(
    entities = [
        ExpenseEntity::class,
        CategoryEntity::class,
        MerchantRuleEntity::class,
        PaymentSourceEntity::class,
        RawTransactionEntity::class,
        StatisticsCacheEntity::class,
        DismissedExpenseEntity::class,
        LlmRequestLogEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class SmartLedgerDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun categoryDao(): CategoryDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun rawTransactionDao(): RawTransactionDao
    abstract fun paymentSourceDao(): PaymentSourceDao
    abstract fun dismissedExpenseDao(): DismissedExpenseDao
    abstract fun llmRequestLogDao(): LlmRequestLogDao
}
