package com.smartledger.core.database.ingest

/**
 * 方法描述:分类解析接口，由 app 层 CategoryEngine 实现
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
interface CategoryResolver {

    /**
     * 方法描述:根据商户与提示解析分类 ID
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 java.lang.String
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    suspend fun resolveCategory(merchant: String, categoryHint: String?): String

    /**
     * 方法描述:保存用户纠正的商户分类规则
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
    suspend fun saveUserRule(merchant: String, categoryId: String)
}
