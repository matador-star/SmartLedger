package com.smartledger.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartledger.core.database.entity.RawTransactionEntity
import kotlinx.coroutines.flow.Flow

/**
 * 方法描述:原始交易采集数据访问
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/21
 * @version: v1.0.1
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增 DAO
 * 2026/7/21    liujunjie   v1.0.1      增加诊断查询
 */
@Dao
interface RawTransactionDao {

    /**
     * 方法描述:插入原始交易记录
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
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RawTransactionEntity)

    /**
     * 方法描述:标记原始记录已解析并关联消费 ID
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
    @Query("UPDATE raw_transactions SET parsed = 1, expenseId = :expenseId WHERE id = :id")
    suspend fun markParsed(id: String, expenseId: String)

    /**
     * 方法描述:观察最近原始采集记录（诊断用）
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
    @Query("SELECT * FROM raw_transactions ORDER BY capturedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<RawTransactionEntity>>

    /**
     * 方法描述:统计原始采集条数
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/21 java.lang.Integer
     * @version: v1.0.1
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/21    liujunjie   v1.0.1      新增方法
     */
    @Query("SELECT COUNT(*) FROM raw_transactions")
    fun observeCount(): Flow<Int>

    /** 清理预览只读取来源与关联 ID，不解密正文。 @author liujunjie */
    @Query("SELECT * FROM raw_transactions")
    suspend fun listAll(): List<RawTransactionEntity>
}
