package com.smartledger.app.settings

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:解析策略：大模型优先 / 本地规则；未配大模型则回落规则
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.3.0      新增策略配置
 */
enum class ParseStrategy {
    LLM,
    RULE
}

@Singleton
class ParseStrategySettings @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("parse_strategy", Context.MODE_PRIVATE)

    /**
     * 方法描述:当前策略偏好（默认大模型）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增属性
     */
    var preferred: ParseStrategy
        get() = runCatching {
            ParseStrategy.valueOf(prefs.getString(KEY, ParseStrategy.LLM.name)!!)
        }.getOrDefault(ParseStrategy.LLM)
        set(value) = prefs.edit().putString(KEY, value.name).apply()

    companion object {
        private const val KEY = "preferred_strategy"
    }
}
