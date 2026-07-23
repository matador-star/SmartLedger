package com.smartledger.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartledger.core.database.entity.PaymentSourceEntity
import kotlinx.coroutines.flow.Flow

/**
 * 方法描述:支付方式配置数据访问
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.3.0      新增 DAO
 */
@Dao
interface PaymentSourceDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<PaymentSourceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PaymentSourceEntity)

    @Query("SELECT * FROM payment_sources ORDER BY priority ASC")
    fun observeAll(): Flow<List<PaymentSourceEntity>>

    @Query("SELECT * FROM payment_sources WHERE enabled = 1 ORDER BY priority ASC")
    fun observeEnabled(): Flow<List<PaymentSourceEntity>>

    @Query("SELECT COUNT(*) FROM payment_sources")
    suspend fun count(): Int

    @Query("DELETE FROM payment_sources WHERE id = :id")
    suspend fun deleteById(id: String)
}
