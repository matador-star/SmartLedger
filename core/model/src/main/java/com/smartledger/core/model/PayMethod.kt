package com.smartledger.core.model

/**
 * 方法描述:支付方式枚举
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增枚举
 */
enum class PayMethod(val label: String) {
    WECHAT("微信"),
    ALIPAY("支付宝"),
    BANK_CARD("银行卡"),
    HUABEI("花呗"),
    CREDIT_BUY("信用购"),
    CREDIT_CARD("信用卡"),
    CASH("现金"),
    OTHER("其他")
}
