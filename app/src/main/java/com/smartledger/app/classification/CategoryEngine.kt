package com.smartledger.app.classification

import com.smartledger.core.database.dao.MerchantRuleDao
import com.smartledger.core.database.entity.MerchantRuleEntity
import com.smartledger.core.database.ingest.CategoryResolver
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:消费分类引擎（商户规则 + 关键词 + 默认其他）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增引擎
 */
@Singleton
class CategoryEngine @Inject constructor(
    private val merchantRuleDao: MerchantRuleDao
) : CategoryResolver {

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
    override suspend fun resolveCategory(merchant: String, categoryHint: String?): String {
        if (!categoryHint.isNullOrBlank()) return categoryHint
        val rule = merchantRuleDao.findByMerchant(merchant.trim())
        if (rule != null) return rule.categoryId
        return matchKeyword(merchant)
    }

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
    override suspend fun saveUserRule(merchant: String, categoryId: String) {
        val normalized = merchant.trim()
        val existing = merchantRuleDao.findByMerchant(normalized)
        merchantRuleDao.upsert(
            MerchantRuleEntity(
                merchant = normalized,
                categoryId = categoryId,
                createTime = existing?.createTime ?: System.currentTimeMillis(),
                count = (existing?.count ?: 0) + 1
            )
        )
    }

    /**
     * 方法描述:关键词匹配分类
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
    fun matchKeyword(merchant: String): String {
        val text = merchant.lowercase()
        for ((keywords, categoryId) in KEYWORD_MAP) {
            if (keywords.any { text.contains(it) }) return categoryId
        }
        return CATEGORY_OTHER
    }

    companion object {
        const val CATEGORY_OTHER = "other"

        private val KEYWORD_MAP: List<Pair<List<String>, String>> = listOf(
            listOf("星巴克", "麦当劳", "肯德基", "瑞幸", "海底捞", "必胜客", "喜茶", "奈雪") to "food",
            listOf("滴滴", "地铁", "公交", "高德", "曹操", "哈啰", "12306", "铁路") to "transport",
            listOf("盒马", "永辉", "物美", "大润发", "山姆") to "grocery",
            listOf("淘宝", "天猫", "京东", "拼多多", "苏宁") to "shopping",
            listOf("美团", "饿了么") to "food",
            listOf("医院", "药房", "药店") to "medical",
            listOf("电影", "ktv", "游戏", "腾讯") to "entertainment",
            listOf("水电", "燃气", "物业", "房租") to "housing",
            listOf("苹果", "华为", "小米", "数码") to "digital"
        )
    }
}
