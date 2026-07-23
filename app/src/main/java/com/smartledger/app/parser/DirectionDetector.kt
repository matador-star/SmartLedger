package com.smartledger.app.parser

import com.smartledger.core.model.TransactionDirection

/**
 * 方法描述:根据文本判断出入账方向
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.0      新增工具
 */
object DirectionDetector {

    private val incomeHints = listOf(
        "收款", "入账", "到账", "转入", "收到", "红包", "退款", "返还",
        "向你付款", "给你转账", "转账给你", "已收款", "收入"
    )
    private val expenseHints = listOf(
        "支付", "付款", "消费", "扣款", "支出", "转出", "代扣", "已付",
        "向.*付款", "付款给"
    )

    /**
     * 方法描述:推断交易方向，默认出账
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/22
     * @version: v1.2.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/22    liujunjie   v1.2.0      新增方法
     */
    fun detect(text: String): TransactionDirection {
        val t = text.replace("\n", "")
        val incomeScore = incomeHints.count { hint ->
            if (hint.contains(".*")) Regex(hint).containsMatchIn(t) else t.contains(hint)
        }
        val expenseScore = expenseHints.count { hint ->
            if (hint.contains(".*")) Regex(hint).containsMatchIn(t) else t.contains(hint)
        }
        return if (incomeScore > expenseScore) {
            TransactionDirection.INCOME
        } else {
            TransactionDirection.EXPENSE
        }
    }
}
