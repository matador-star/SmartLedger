package com.smartledger.app.settings

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:采集与功能开关设置
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增设置
 */
@Singleton
class CollectorSettings @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * 方法描述:无障碍采集是否启用
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 java.lang.Boolean
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun isAccessibilityCollectorEnabled(): Boolean {
        return prefs.getBoolean(KEY_ACCESSIBILITY, false)
    }

    /**
     * 方法描述:设置无障碍采集开关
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
    fun setAccessibilityCollectorEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ACCESSIBILITY, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "collector_settings"
        private const val KEY_ACCESSIBILITY = "accessibility_collector"
    }
}
