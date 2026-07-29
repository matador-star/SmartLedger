package com.smartledger.core.model

/**
 * 交易业务类型。方向描述资金流向，类型描述交易语义，两者不可互相替代。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
enum class TransactionType(val label: String) {
    PURCHASE("消费"),
    REFUND("退款"),
    TRANSFER("转账"),
    FEE("手续费"),
    OTHER("其他")
}
