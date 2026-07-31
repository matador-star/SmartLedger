package com.smartledger.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartledger.core.database.entity.ExpenseEntity
import com.smartledger.core.model.CategorySpend
import kotlinx.coroutines.flow.Flow

/**
 * 方法描述:消费记录数据访问
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增 DAO
 */
@Dao
interface ExpenseDao {

    /**
     * 方法描述:插入或替换一条消费记录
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
    suspend fun upsert(entity: ExpenseEntity)

    /**
     * 方法描述:按时间倒序观察全部消费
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
    @Query("SELECT * FROM expenses ORDER BY transactionTime DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY transactionTime DESC")
    suspend fun listAll(): List<ExpenseEntity>

    /**
     * 方法描述:观察指定时间区间内的消费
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
    @Query(
        """
        SELECT * FROM expenses
        WHERE transactionTime >= :startInclusive AND transactionTime < :endExclusive
        ORDER BY transactionTime DESC
        """
    )
    fun observeInRange(startInclusive: Long, endExclusive: Long): Flow<List<ExpenseEntity>>

    /**
     * 方法描述:统计指定时间区间总金额（分）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 java.lang.Long
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    @Query(
        """
        SELECT COALESCE(SUM(COALESCE(convertedAmountFen, CASE WHEN currency = 'CNY' THEN amountFen ELSE 0 END)), 0) FROM expenses
        WHERE transactionTime >= :startInclusive AND transactionTime < :endExclusive
          AND excludedFromStatistics = 0
        """
    )
    fun observeTotalFen(startInclusive: Long, endExclusive: Long): Flow<Long>

    /**
     * 方法描述:按分类统计指定时间区间消费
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
    @Query(
        """
        SELECT e.categoryId AS categoryId,
               c.name AS categoryName,
               SUM(COALESCE(e.convertedAmountFen, CASE WHEN e.currency = 'CNY' THEN e.amountFen ELSE 0 END)) AS totalFen,
               COUNT(*) AS count
        FROM expenses e
        LEFT JOIN categories c ON c.id = e.categoryId
        WHERE e.transactionTime >= :startInclusive AND e.transactionTime < :endExclusive
          AND e.excludedFromStatistics = 0
        GROUP BY e.categoryId
        ORDER BY totalFen DESC
        """
    )
    fun observeCategorySpend(startInclusive: Long, endExclusive: Long): Flow<List<CategorySpend>>

    /**
     * 方法描述:统计指定时间区间消费笔数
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
    @Query(
        """
        SELECT COUNT(*) FROM expenses
        WHERE transactionTime >= :startInclusive AND transactionTime < :endExclusive
          AND excludedFromStatistics = 0
        """
    )
    fun observeCount(startInclusive: Long, endExclusive: Long): Flow<Int>

    @Query(
        """
        SELECT COALESCE(SUM(COALESCE(convertedAmountFen, CASE WHEN currency = 'CNY' THEN amountFen ELSE 0 END)), 0) FROM expenses
        WHERE transactionTime >= :startInclusive AND transactionTime < :endExclusive
          AND direction = :direction
          AND excludedFromStatistics = 0
        """
    )
    fun observeTotalFenByDirection(
        startInclusive: Long,
        endExclusive: Long,
        direction: String
    ): Flow<Long>

    @Query(
        """
        SELECT * FROM expenses
        WHERE transactionTime >= :startInclusive AND transactionTime < :endExclusive
        ORDER BY transactionTime DESC
        """
    )
    suspend fun listInRange(startInclusive: Long, endExclusive: Long): List<ExpenseEntity>

    @Query(
        """
        SELECT e.categoryId AS categoryId,
               c.name AS categoryName,
               SUM(COALESCE(e.convertedAmountFen, CASE WHEN e.currency = 'CNY' THEN e.amountFen ELSE 0 END)) AS totalFen,
               COUNT(*) AS count
        FROM expenses e
        LEFT JOIN categories c ON c.id = e.categoryId
        WHERE e.transactionTime >= :startInclusive AND e.transactionTime < :endExclusive
          AND e.direction = :direction
          AND e.excludedFromStatistics = 0
        GROUP BY e.categoryId
        ORDER BY totalFen DESC
        """
    )
    fun observeCategorySpendByDirection(
        startInclusive: Long,
        endExclusive: Long,
        direction: String
    ): Flow<List<CategorySpend>>

    /**
     * 方法描述:按主键删除消费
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
    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: String)

    /**
     * 方法描述:按主键查询消费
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
    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): ExpenseEntity?

    /**
     * 方法描述:按外部交易 ID 查询消费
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
    @Query("SELECT * FROM expenses WHERE externalTxnId = :externalTxnId LIMIT 1")
    suspend fun findByExternalTxnId(externalTxnId: String): ExpenseEntity?

    /**
     * 方法描述:查询去重候选（同金额 + 时间窗口）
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
    @Query(
        """
        SELECT * FROM expenses
        WHERE amountFen = :amountFen
          AND transactionTime >= :startInclusive
          AND transactionTime <= :endInclusive
        """
    )
    suspend fun findCandidatesForDedup(
        amountFen: Long,
        startInclusive: Long,
        endInclusive: Long
    ): List<ExpenseEntity>

    /**
     * 方法描述:更新消费分类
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
    @Query("UPDATE expenses SET categoryId = :categoryId WHERE id = :id")
    suspend fun updateCategory(id: String, categoryId: String)
}
