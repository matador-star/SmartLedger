package com.smartledger.app.ocr

import com.smartledger.app.parser.DirectionDetector
import com.smartledger.app.parser.ParserUtils
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:OCR 文本规则解析（用户自配规则路径的默认实现）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/22
 * @version: v1.2.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/22    liujunjie   v1.2.0      新增解析器
 */
@Singleton
class RuleBasedReceiptParser @Inject constructor() {

    /**
     * 方法描述:从 OCR 全文按规则抽取账单字段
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
    fun parse(ocrText: String): ParsedExpense? {
        if (ocrText.isBlank()) return null
        val amountFen = ParserUtils.extractAmountFen(ocrText) ?: return null
        val direction = DirectionDetector.detect(ocrText)
        val payMethod = when {
            ocrText.contains("微信") -> PayMethod.WECHAT
            ocrText.contains("支付宝") || ocrText.contains("花呗") -> {
                if (ocrText.contains("花呗")) PayMethod.HUABEI else PayMethod.ALIPAY
            }
            ocrText.contains("抖音") || ocrText.contains("月付") -> PayMethod.OTHER
            ocrText.contains("银行") || ocrText.contains("储蓄卡") -> PayMethod.BANK_CARD
            else -> PayMethod.OTHER
        }
        val merchant = extractMerchant(ocrText, direction)
        val categoryHint = if (direction == TransactionDirection.INCOME) "transfer" else null
        return ParsedExpense(
            amountFen = amountFen,
            merchant = merchant,
            payMethod = payMethod,
            source = ExpenseSource.IMAGE_RULE,
            direction = direction,
            transactionTime = ParserUtils.extractTimeMillis(ocrText),
            confidence = 65,
            rawData = ocrText,
            categoryHint = categoryHint,
            note = "截图规则识别"
        )
    }

    private fun extractMerchant(text: String, direction: TransactionDirection): String {
        val patterns = if (direction == TransactionDirection.INCOME) {
            listOf(
                Regex("""来自[:：]\s*(.+)"""),
                Regex("""(.+?)向你付款"""),
                Regex("""(.+?)给你转账"""),
                Regex("""付款方[:：]\s*(.+)"""),
                Regex("""转账人[:：]\s*(.+)""")
            )
        } else {
            listOf(
                Regex("""商户[:：]\s*(.+)"""),
                Regex("""收款方[:：]\s*(.+)"""),
                Regex("""向(.+?)付款"""),
                Regex("""付款给(.+)"""),
                Regex("""在(.+?)(?:消费|支付)""")
            )
        }
        for (p in patterns) {
            p.find(text)?.groupValues?.getOrNull(1)?.let {
                return ParserUtils.cleanMerchant(it.lines().first())
            }
        }
        return ParserUtils.cleanMerchant(
            text.lineSequence().firstOrNull { it.length in 2..20 }.orEmpty().ifBlank { "未知对方" }
        )
    }
}
