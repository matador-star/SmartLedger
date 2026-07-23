package com.smartledger.app.parser

import com.smartledger.core.model.ParsedExpense

/**
 * 方法描述:短信解析器输入上下文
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
data class SmsParseInput(
    val sender: String,
    val body: String,
    val receivedAt: Long
)

/**
 * 方法描述:短信解析器接口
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
interface SmsParser {

    /**
     * 方法描述:判断是否支持该发送方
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
    fun supports(sender: String, body: String): Boolean

    /**
     * 方法描述:解析短信为消费数据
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
    fun parse(input: SmsParseInput): ParsedExpense?
}
