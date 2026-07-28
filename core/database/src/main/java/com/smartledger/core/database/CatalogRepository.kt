package com.smartledger.core.database

import com.smartledger.core.database.dao.CategoryDao
import com.smartledger.core.database.dao.PaymentSourceDao
import com.smartledger.core.database.entity.CategoryEntity
import com.smartledger.core.database.entity.PaymentSourceEntity
import com.smartledger.core.model.Category
import com.smartledger.core.model.PayMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:分类与支付方式可配置仓储
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.3.0      新增仓储
 */
@Singleton
class CatalogRepository @Inject constructor(
    private val categoryDao: CategoryDao,
    private val paymentSourceDao: PaymentSourceDao
) {

    fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { list -> list.map(EntityMapper::toDomain) }

    fun observePaymentSources(): Flow<List<PaymentSourceEntity>> = paymentSourceDao.observeAll()

    fun observeEnabledPaymentSources(): Flow<List<PaymentSourceEntity>> =
        paymentSourceDao.observeEnabled()

    /**
     * 方法描述:新增用户自定义分类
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
    suspend fun addCategory(name: String): Category {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "分类名不能为空" }
        val category = CategoryEntity(
            id = "user_${UUID.randomUUID()}",
            name = trimmed,
            icon = "label",
            sortOrder = 900,
            isSystem = false
        )
        categoryDao.upsert(category)
        return EntityMapper.toDomain(category)
    }

    suspend fun deleteCategory(id: String) {
        categoryDao.deleteUserCategory(id)
    }

    /**
     * 方法描述:新增自定义支付方式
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
    suspend fun addPaymentSource(name: String): PaymentSourceEntity {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "支付方式不能为空" }
        val source = PaymentSourceEntity(
            id = "custom_${UUID.randomUUID()}",
            name = trimmed,
            enabled = true,
            priority = 800
        )
        paymentSourceDao.upsert(source)
        return source
    }

    suspend fun setPaymentSourceEnabled(id: String, enabled: Boolean, name: String, priority: Int) {
        paymentSourceDao.upsert(
            PaymentSourceEntity(id = id, name = name, enabled = enabled, priority = priority)
        )
    }

    suspend fun deletePaymentSource(id: String) {
        if (PayMethod.entries.any { it.name == id }) return
        paymentSourceDao.deleteById(id)
    }

    /**
     * 方法描述:支付来源 id 映射到 PayMethod（未知自定义映射 OTHER）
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
    fun toPayMethod(sourceId: String): PayMethod {
        return runCatching { PayMethod.valueOf(sourceId) }.getOrDefault(PayMethod.OTHER)
    }
}
