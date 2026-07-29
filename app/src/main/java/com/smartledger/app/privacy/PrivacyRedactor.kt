package com.smartledger.app.privacy

import java.util.regex.Pattern

/**
 * 方法描述:送大模型前脱敏手机号/证件/卡号，降低隐私风险
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.3.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.3.0      新增脱敏
 */
object PrivacyRedactor {

    private val PHONE = Pattern.compile("""(?<!\d)(1[3-9]\d)\d{4}(\d{4})(?!\d)""")
    private val ID_CARD = Pattern.compile("""(?<!\d)(\d{6})\d{8}(\d{3}[\dXx])(?!\d)""")
    private val BANK = Pattern.compile("""(?<!\d)(\d{4})\d{8,12}(\d{4})(?!\d)""")

    /**
     * 方法描述:脱敏文本中的敏感数字串
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22 java.lang.String
     * @version: v1.3.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.3.0      新增方法
     */
    fun redact(raw: String): String {
        var t = raw
        t = PHONE.matcher(t).replaceAll("$1****$2")
        t = ID_CARD.matcher(t).replaceAll("$1********$2")
        t = BANK.matcher(t).replaceAll("$1****$2")
        // 脱敏只改变敏感字段，不在此处隐式丢弃业务数据；调用方负责按具体模型能力分批或限长。
        return t
    }
}
