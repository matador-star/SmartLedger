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

    private val strongExpensePatterns = listOf(
        Regex("付款成功|支付成功|已付款|已支付|消费|扣款|支出|转出|代扣|还款|付款给"),
        Regex("向(?!你).{1,40}(?:付款|转账)")
    )
    private val strongIncomePatterns = listOf(
        Regex("收款成功|已收款|工资|退款|返还|转入|给你转账|向你付款|转账给你")
    )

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
        if (strongExpensePatterns.any { it.containsMatchIn(t) }) return TransactionDirection.EXPENSE
        if (strongIncomePatterns.any { it.containsMatchIn(t) }) return TransactionDirection.INCOME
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
