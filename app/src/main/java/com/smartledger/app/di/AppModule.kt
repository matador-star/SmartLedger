package com.smartledger.app.di

import com.smartledger.app.classification.CategoryEngine
import com.smartledger.app.collector.ExpenseIngestPipeline
import com.smartledger.app.collector.TransactionCorrelationCoordinator
import com.smartledger.app.deduplication.DeduplicationEngine
import com.smartledger.core.database.ingest.CategoryResolver
import com.smartledger.core.database.ingest.DeduplicationHandler
import dagger.Binds
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * 方法描述:应用层 Hilt 绑定模块
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增模块
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    /**
     * 方法描述:绑定分类引擎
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
    @Binds
    abstract fun bindCategoryResolver(impl: CategoryEngine): CategoryResolver

    /**
     * 方法描述:绑定去重引擎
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
    @Binds
    abstract fun bindDeduplicationHandler(impl: DeduplicationEngine): DeduplicationHandler
}

/**
 * 方法描述:BroadcastReceiver 等非 Hilt 组件注入入口
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增入口
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface CollectorEntryPoint {
    fun expenseIngestPipeline(): ExpenseIngestPipeline
    fun transactionCorrelationCoordinator(): TransactionCorrelationCoordinator
}
