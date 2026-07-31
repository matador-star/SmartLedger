package com.smartledger.core.database.di

import android.content.Context
import androidx.room.Room
import com.smartledger.core.database.CategorySeed
import com.smartledger.core.database.DatabaseMigrations
import com.smartledger.core.database.PaymentSourceSeed
import com.smartledger.core.database.SmartLedgerDatabase
import com.smartledger.core.database.dao.CategoryDao
import com.smartledger.core.database.dao.ExpenseDao
import com.smartledger.core.database.dao.DismissedExpenseDao
import com.smartledger.core.database.dao.LlmRequestLogDao
import com.smartledger.core.database.dao.MerchantRuleDao
import com.smartledger.core.database.dao.PaymentSourceDao
import com.smartledger.core.database.dao.RawTransactionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Singleton

/**
 * 方法描述:数据库与 DAO 的 Hilt 注入模块
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增模块
 * 2026/7/22    liujunjie   v1.2.1      使用显式迁移，禁止清库
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /**
     * 方法描述:提供 Room 数据库单例并写入默认分类
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.2.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     * 2026/7/22    liujunjie   v1.2.1      去掉破坏性迁移，改为 MIGRATION_1_2
     */
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SmartLedgerDatabase {
        val db = Room.databaseBuilder(
            context,
            SmartLedgerDatabase::class.java,
            "smart_ledger.db"
        ).addMigrations(*DatabaseMigrations.ALL).build()
        CoroutineScope(Dispatchers.IO).launch {
            if (db.categoryDao().count() == 0) {
                db.categoryDao().insertAll(CategorySeed.defaults())
            }
            if (db.paymentSourceDao().count() == 0) {
                db.paymentSourceDao().insertAll(PaymentSourceSeed.defaults())
            }
        }
        return db
    }

    /**
     * 方法描述:提供 ExpenseDao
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
    @Provides
    fun provideExpenseDao(db: SmartLedgerDatabase): ExpenseDao = db.expenseDao()

    /** 提供用户删除记录 DAO。 @author liujunjie */
    @Provides
    fun provideDismissedExpenseDao(db: SmartLedgerDatabase): DismissedExpenseDao =
        db.dismissedExpenseDao()

    /** 提供大模型请求日志 DAO。 @author liujunjie */
    @Provides
    fun provideLlmRequestLogDao(db: SmartLedgerDatabase): LlmRequestLogDao = db.llmRequestLogDao()

    /**
     * 方法描述:提供 CategoryDao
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
    @Provides
    fun provideCategoryDao(db: SmartLedgerDatabase): CategoryDao = db.categoryDao()

    /**
     * 方法描述:提供 MerchantRuleDao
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
    @Provides
    fun provideMerchantRuleDao(db: SmartLedgerDatabase): MerchantRuleDao = db.merchantRuleDao()

    /**
     * 方法描述:提供 RawTransactionDao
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
    @Provides
    fun provideRawTransactionDao(db: SmartLedgerDatabase): RawTransactionDao = db.rawTransactionDao()

    @Provides
    fun providePaymentSourceDao(db: SmartLedgerDatabase): PaymentSourceDao = db.paymentSourceDao()
}
