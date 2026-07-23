package com.smartledger.core.database.ingest

import com.smartledger.core.database.entity.ExpenseEntity
import com.smartledger.core.model.ParsedExpense

/**
 * 方法描述:去重处理结果
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增模型
 */
data class DedupResult(
    val expense: ExpenseEntity,
    val isMerge: Boolean
)

/**
 * 方法描述:去重策略接口，由 app 层 DeduplicationEngine 实现
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增接口
 */
interface DeduplicationHandler {

    /**
     * 方法描述:对解析结果执行去重并生成待持久化实体
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 com.smartledger.core.database.ingest.DedupResult
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    suspend fun deduplicate(
        parsed: ParsedExpense,
        categoryId: String,
        findByExternalTxnId: suspend (String) -> ExpenseEntity?,
        findCandidates: suspend (Long, Long, Long) -> List<ExpenseEntity>
    ): DedupResult
}
