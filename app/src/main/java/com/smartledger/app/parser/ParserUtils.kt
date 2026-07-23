package com.smartledger.app.parser

import com.smartledger.core.common.money.MoneyUtils
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.regex.Pattern

/**
 * 方法描述:解析器通用工具（金额、时间、文本清洗）
 *
 * @throws
 * @Function:
 * @author liujunjie
 * @updateTime 2026/7/20
 * @version: v1.0.0
 * Modification History:
 * Date         Author      Version     Description
 * -------------------------------------------------------------*
 * 2026/7/20    liujunjie   v1.0.0      新增工具
 */
object ParserUtils {

    private val AMOUNT_PATTERNS = listOf(
        Pattern.compile("""[¥￥]\s*(\d+(?:,\d{3})*(?:\.\d{1,2})?)"""),
        Pattern.compile("""RMB\s*(\d+(?:,\d{3})*(?:\.\d{1,2})?)""", Pattern.CASE_INSENSITIVE),
        Pattern.compile("""人民币\s*(\d+(?:,\d{3})*(?:\.\d{1,2})?)"""),
        Pattern.compile("""(\d+(?:,\d{3})*(?:\.\d{1,2})?)\s*元"""),
        Pattern.compile("""金额[:：]?\s*(\d+(?:,\d{3})*(?:\.\d{1,2})?)"""),
        Pattern.compile("""消费[:：]?\s*(\d+(?:,\d{3})*(?:\.\d{1,2})?)"""),
        Pattern.compile("""支出[:：]?\s*(\d+(?:,\d{3})*(?:\.\d{1,2})?)"""),
        Pattern.compile("""扣款[:：]?\s*(\d+(?:,\d{3})*(?:\.\d{1,2})?)"""),
        Pattern.compile("""交易[:：]?\s*(\d+(?:,\d{3})*(?:\.\d{1,2})?)"""),
        Pattern.compile("""(\d+(?:,\d{3})*(?:\.\d{1,2})?)\s*人民币""")
    )

    private val TIME_PATTERNS = listOf(
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA),
        SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.CHINA),
        SimpleDateFormat("MM月dd日 HH:mm", Locale.CHINA),
        SimpleDateFormat("HH:mm", Locale.CHINA)
    )

    /**
     * 方法描述:从文本中提取金额（分）
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 java.lang.Long
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun extractAmountFen(text: String): Long? {
        for (pattern in AMOUNT_PATTERNS) {
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                val raw = (matcher.group(1) ?: return null).replace(",", "")
                return runCatching { MoneyUtils.yuanToFen(raw) }.getOrNull()
            }
        }
        return null
    }

    /**
     * 方法描述:从文本中提取交易时间戳
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 java.lang.Long
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun extractTimeMillis(text: String, fallback: Long = System.currentTimeMillis()): Long {
        val regex = Regex("""(\d{4}[-/年]\d{1,2}[-/月]\d{1,2}[日\s]+\d{1,2}:\d{2}(?::\d{2})?)""")
        regex.find(text)?.groupValues?.getOrNull(1)?.let { raw ->
            val normalized = raw
                .replace("年", "-").replace("月", "-").replace("日", " ")
                .replace("/", "-")
            for (fmt in TIME_PATTERNS.take(2)) {
                runCatching { return fmt.parse(normalized.trim())?.time ?: fallback }.getOrNull()
            }
        }
        Regex("""(\d{1,2}:\d{2})""").find(text)?.groupValues?.getOrNull(1)?.let { hm ->
            runCatching {
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(java.util.Date(fallback))
                return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                    .parse("$today $hm")?.time ?: fallback
            }
        }
        return fallback
    }

    /**
     * 方法描述:清洗商户名称
     *
     * @throws
     * @Function:
     * @author liujunjie
     * @updateTime 2026/7/20 java.lang.String
     * @version: v1.0.0
     * Modification History:
     * Date         Author      Version     Description
     * -------------------------------------------------------------*
     * 2026/7/20    liujunjie   v1.0.0      新增方法
     */
    fun cleanMerchant(raw: String): String {
        return raw.trim()
            .replace(Regex("""[\[\]【】]"""), "")
            .replace(Regex("""^(商户[:：]?|向|付款给|收款方[:：]?)"""), "")
            .trim()
            .ifBlank { "未知商户" }
    }

    /**
     * 方法描述:判断两商户名称是否相似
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
    fun isSimilarMerchant(a: String, b: String): Boolean {
        val na = a.trim().lowercase()
        val nb = b.trim().lowercase()
        if (na == nb) return true
        if (na.length >= 2 && nb.contains(na)) return true
        if (nb.length >= 2 && na.contains(nb)) return true
        return false
    }
}
