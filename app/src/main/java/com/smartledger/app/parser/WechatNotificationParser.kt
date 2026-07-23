package com.smartledger.app.parser

import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:微信支付通知解析器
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
class WechatNotificationParser @Inject constructor() : NotificationParser {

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
     * 方法描述:解析微信通知为消费数据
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
        // 有金额即尝试入库；关键字仅用于提高置信度，不再作为硬门槛
        val hitKeyword = listOf("支付", "付款", "消费", "已付", "收款", "交易", "成功")
            .any { combined.contains(it) }
        val merchant = extractMerchant(combined)
        val txnId = Regex("""交易单号[:：]?\s*(\w+)""").find(combined)?.groupValues?.get(1)
        return ParsedExpense(
            amountFen = amountFen,
            merchant = merchant,
            payMethod = PayMethod.WECHAT,
            source = ExpenseSource.NOTIFICATION,
            direction = DirectionDetector.detect(combined),
            transactionTime = ParserUtils.extractTimeMillis(combined, input.postedAt),
            confidence = if (hitKeyword) 85 else 60,
            rawData = combined,
            externalTxnId = txnId,
            categoryHint = null
        )
    }

    private fun extractMerchant(text: String): String {
        val patterns = listOf(
            Regex("""向(.+?)付款"""),
            Regex("""付款给(.+?)"""),
            Regex("""商户[:：](.+)"""),
            Regex("""收款方[:：](.+)""")
        )
        for (p in patterns) {
            p.find(text)?.groupValues?.getOrNull(1)?.let {
                return ParserUtils.cleanMerchant(it)
            }
        }
        val title = text.lines().firstOrNull().orEmpty().trim()
        // “微信支付”是支付渠道而非商户；没有收款方时保留未知，交由入账补全提示处理。
        return if (title in setOf("微信支付", "微信付款", "支付成功", "付款成功")) {
            "未知商户"
        } else {
            ParserUtils.cleanMerchant(title)
        }
    }

    companion object {
        const val PACKAGE = "com.tencent.mm"
    }
}
