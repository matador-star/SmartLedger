package com.smartledger.core.common.time

import java.util.Calendar

/**
 * 方法描述:本地日界与统计区间时间工具
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增工具
 * 2026/7/22    liujunjie   v1.3.0      增加月/季/年区间
 */
object DayRange {

    fun startOfTodayMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfTomorrowMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfTodayMillis(now)
        cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    /**
     * 方法描述:本月起始（含）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.Long
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun startOfMonthMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfTodayMillis(now)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.timeInMillis
    }

    /**
     * 方法描述:下月起始（不含）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.Long
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun startOfNextMonthMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfMonthMillis(now)
        cal.add(Calendar.MONTH, 1)
        return cal.timeInMillis
    }

    /**
     * 方法描述:本季度起始（含）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.Long
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun startOfQuarterMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfMonthMillis(now)
        val month = cal.get(Calendar.MONTH)
        cal.set(Calendar.MONTH, month / 3 * 3)
        return cal.timeInMillis
    }

    /**
     * 方法描述:下季度起始（不含）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.Long
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun startOfNextQuarterMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfQuarterMillis(now)
        cal.add(Calendar.MONTH, 3)
        return cal.timeInMillis
    }

    /**
     * 方法描述:本年起始（含）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.Long
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun startOfYearMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfTodayMillis(now)
        cal.set(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    /**
     * 方法描述:下年起始（不含）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.Long
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun startOfNextYearMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfYearMillis(now)
        cal.add(Calendar.YEAR, 1)
        return cal.timeInMillis
    }
}
