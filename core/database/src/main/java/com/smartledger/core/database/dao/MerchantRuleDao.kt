package com.smartledger.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartledger.core.database.entity.MerchantRuleEntity

/**
 * 方法描述:商户分类规则数据访问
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
interface MerchantRuleDao {

    /**
     * 方法描述:插入或更新商户规则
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
    suspend fun upsert(entity: MerchantRuleEntity)

    /**
     * 方法描述:按商户名查询规则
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
    @Query("SELECT * FROM merchant_rules WHERE merchant = :merchant LIMIT 1")
    suspend fun findByMerchant(merchant: String): MerchantRuleEntity?

    /**
     * 方法描述:删除商户规则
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
    @Query("DELETE FROM merchant_rules WHERE merchant = :merchant")
    suspend fun deleteByMerchant(merchant: String)

    /**
     * 方法描述:观察全部商户规则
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
    @Query("SELECT * FROM merchant_rules ORDER BY count DESC")
    suspend fun findAll(): List<MerchantRuleEntity>
}
