package com.smartledger.app.parser

import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense

/**
 * 方法描述:通知解析器输入上下文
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
data class NotificationParseInput(
    val packageName: String,
    val notificationKey: String = "",
    val title: String,
    val text: String,
    val bigText: String,
    val postedAt: Long
)

/**
 * 方法描述:通知解析器接口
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
interface NotificationParser {

    /**
     * 方法描述:判断是否支持该包名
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
    fun supports(packageName: String): Boolean

    /**
     * 方法描述:解析通知为消费数据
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
    fun parse(input: NotificationParseInput): ParsedExpense?
}
