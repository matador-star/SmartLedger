package com.smartledger.app.parser

import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 方法描述:美团/京东等平台支付通知解析器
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
class PlatformNotificationParser @Inject constructor() : NotificationParser {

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
    override fun supports(packageName: String): Boolean = packageName in SUPPORTED

    /**
     * 方法描述:解析平台通知为消费数据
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
        if (!combined.contains("支付") && !combined.contains("订单") && !combined.contains("消费")) {
            return null
        }
        val amountFen = ParserUtils.extractAmountFen(combined) ?: return null
        val platformName = when (input.packageName) {
            MEITUAN -> "美团"
            JD -> "京东"
            else -> "平台"
        }
        val merchant = Regex("""(.+?)订单""").find(input.title)?.groupValues?.getOrNull(1)
            ?: input.title.ifBlank { platformName }
        val categoryHint = when (input.packageName) {
            MEITUAN -> "food"
            JD -> "shopping"
            else -> null
        }
        return ParsedExpense(
            amountFen = amountFen,
            merchant = ParserUtils.cleanMerchant(merchant),
            payMethod = PayMethod.OTHER,
            source = ExpenseSource.NOTIFICATION,
            direction = DirectionDetector.detect(combined),
            transactionTime = ParserUtils.extractTimeMillis(combined, input.postedAt),
            confidence = 75,
            rawData = combined,
            externalTxnId = null,
            categoryHint = categoryHint
        )
    }

    companion object {
        const val MEITUAN = "com.sankuai.meituan"
        const val JD = "com.jingdong.app.mall"
        private val SUPPORTED = setOf(MEITUAN, JD)
    }
}
