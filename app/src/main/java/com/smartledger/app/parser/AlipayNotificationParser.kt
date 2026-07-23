package com.smartledger.app.parser

import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:支付宝支付通知解析器
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增解析器
 */
@Singleton
class AlipayNotificationParser @Inject constructor() : NotificationParser {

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
    override fun supports(packageName: String): Boolean = packageName == PACKAGE

    /**
     * 方法描述:解析支付宝通知为消费数据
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
    override fun parse(input: NotificationParseInput): ParsedExpense? {
        val combined = listOf(input.title, input.text, input.bigText).joinToString("\n")
        val amountFen = ParserUtils.extractAmountFen(combined) ?: return null
        val hitKeyword = listOf("支付", "付款", "消费", "已付", "成功", "花呗").any { combined.contains(it) }
        val merchant = Regex("""(.+?)付款成功""").find(input.title)?.groupValues?.getOrNull(1)
            ?: Regex("""商户[:：](.+)""").find(combined)?.groupValues?.getOrNull(1)
            ?: input.title.takeUnless { it.isBlank() || it in setOf("支付宝", "支付宝支付", "支付成功", "付款成功") }
            ?: "未知商户"
        val payMethod = if (combined.contains("花呗")) PayMethod.HUABEI else PayMethod.ALIPAY
        val txnId = Regex("""订单号[:：]?\s*(\w+)""").find(combined)?.groupValues?.get(1)
        return ParsedExpense(
            amountFen = amountFen,
            merchant = ParserUtils.cleanMerchant(merchant),
            payMethod = payMethod,
            source = ExpenseSource.NOTIFICATION,
            direction = DirectionDetector.detect(combined),
            transactionTime = ParserUtils.extractTimeMillis(combined, input.postedAt),
            confidence = if (hitKeyword) 85 else 60,
            rawData = combined,
            externalTxnId = txnId,
            categoryHint = null
        )
    }

    companion object {
        const val PACKAGE = "com.eg.android.AlipayGphone"
    }
}
