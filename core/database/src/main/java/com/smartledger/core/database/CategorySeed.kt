package com.smartledger.core.database

import com.smartledger.core.database.entity.CategoryEntity

/**
 * 方法描述:系统默认分类种子数据
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增种子
 */
object CategorySeed {

    /**
     * 方法描述:返回默认分类列表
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
    fun defaults(): List<CategoryEntity> {
        return listOf(
            CategoryEntity("food", "餐饮", "restaurant", 1, true),
            CategoryEntity("transport", "交通", "directions_car", 2, true),
            CategoryEntity("shopping", "购物", "shopping_bag", 3, true),
            CategoryEntity("grocery", "生鲜", "local_grocery_store", 4, true),
            CategoryEntity("housing", "居住", "home", 5, true),
            CategoryEntity("utility", "水电煤", "bolt", 6, true),
            CategoryEntity("digital", "数码", "devices", 7, true),
            CategoryEntity("medical", "医疗", "local_hospital", 8, true),
            CategoryEntity("education", "教育", "school", 9, true),
            CategoryEntity("entertainment", "娱乐", "sports_esports", 10, true),
            CategoryEntity("transfer", "转账", "swap_horiz", 11, true),
            CategoryEntity("other", "其他", "more_horiz", 99, true)
        )
    }
}
