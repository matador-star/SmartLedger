package com.smartledger.core.common.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * 方法描述:金额换算工具（存储用分，展示用元）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增工具
 */
object MoneyUtils {

    /**
     * 方法描述:将元字符串转换为分
     *
     * @throws NumberFormatException 非法金额
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 java.lang.Long
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun yuanToFen(yuanText: String): Long {
        val normalized = yuanText.trim().replace(",", "")
        require(normalized.isNotEmpty()) { "金额不能为空" }
        val yuan = BigDecimal(normalized).setScale(2, RoundingMode.HALF_UP)
        return yuan.multiply(BigDecimal(100)).longValueExact()
    }

    /**
     * 方法描述:将分格式化为元展示字符串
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
    fun fenToYuanText(fen: Long): String {
        val yuan = BigDecimal(fen).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
        return yuan.toPlainString()
    }

    /**
     * 方法描述:将分格式化为带货币符号的展示文案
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
    fun formatYuan(fen: Long): String {
        return String.format(Locale.CHINA, "¥%s", fenToYuanText(fen))
    }
}
