package com.smartledger.app.ui.importreceipt

import com.smartledger.app.parser.ParserUtils
import com.smartledger.core.model.ExpenseSource
import com.smartledger.core.model.ParsedExpense
import com.smartledger.core.model.PayMethod
import com.smartledger.core.model.TransactionDirection
import com.smartledger.core.model.TransactionType
import java.util.Locale
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * CSV/XLSX 本地表格规则解析器。只在列语义明确时生成账单，避免把汇总行误入库。
 *
 * @author liujunjie
 * @since 2026/7/29
 */
@Singleton
class StructuredStatementParser @Inject constructor() {
    /** 本地结构化解析报告；中性资金流不作为消费导入。 @author liujunjie */
    data class ParseResult(
        val entries: List<ParsedExpense>,
        val skippedNeutralCount: Int
    )

    fun parse(text: String, source: ExpenseSource = ExpenseSource.FILE_RULE): List<ParsedExpense> =
        parseWithReport(text, source).entries

    fun parseWithReport(
        text: String,
        source: ExpenseSource = ExpenseSource.FILE_RULE
    ): ParseResult {
        val lines = text.lineSequence()
            .map(String::trim)
            .filter { it.isNotBlank() && !it.startsWith("# Sheet") }
            .toList()
        if (lines.size < 2) return ParseResult(emptyList(), 0)
        val headerMatch = lines.take(MAX_HEADER_SCAN_LINES).mapIndexedNotNull { index, line ->
            val delimiter = if (line.count { it == '\t' } >= line.count { it == ',' }) '\t' else ','
            val header = splitRow(line, delimiter).map { normalize(it) }
            Columns.from(header)?.let { Triple(index, delimiter, it) }
        }.firstOrNull() ?: return ParseResult(emptyList(), 0)
        val (headerIndex, delimiter, columns) = headerMatch
        var skippedNeutral = 0
        val entries = lines.drop(headerIndex + 1).mapNotNull { line ->
            val row = splitRow(line, delimiter)
            if (isNeutralRow(row, columns)) {
                skippedNeutral++
                null
            } else {
                parseRow(row, columns, source)
            }
        }
        return ParseResult(entries, skippedNeutral)
    }

    private fun isNeutralRow(row: List<String>, columns: Columns): Boolean {
        val direction = row.value(columns.direction)
        val type = row.value(columns.type)
        return direction in setOf("/", "中性", "中性交易") ||
            type.containsAny("提现", "信用卡还款", "零钱通存取", "理财通购买")
    }

    private fun parseRow(row: List<String>, columns: Columns, source: ExpenseSource): ParsedExpense? {
        val originalAmount = row.value(columns.amount)
        val currencyText = row.value(columns.currency)
        val detectedMoney = ParserUtils.extractMoney("$currencyText $originalAmount")
        val currency = detectedMoney?.currency ?: "CNY"
        val amountRaw = originalAmount.replace(Regex("[^0-9.,-]"), "").replace(",", "").trim()
        val amountValue = amountRaw.toBigDecimalOrNull() ?: return null
        if (amountValue.compareTo(java.math.BigDecimal.ZERO) == 0) return null
        val directionText = row.value(columns.direction)
        val typeText = row.value(columns.type)
        val direction = when {
            amountValue.signum() < 0 -> TransactionDirection.EXPENSE
            directionText.containsAny("收入", "入账", "收款", "贷", "income", "credit") -> TransactionDirection.INCOME
            directionText.containsAny("支出", "出账", "付款", "借", "expense", "debit") -> TransactionDirection.EXPENSE
            typeText.containsAny("退款", "refund") -> TransactionDirection.INCOME
            else -> TransactionDirection.EXPENSE
        }
        val transactionType = when {
            typeText.containsAny("退款", "refund") -> TransactionType.REFUND
            typeText.containsAny("手续费", "服务费", "fee") -> TransactionType.FEE
            typeText.containsAny("转账", "transfer") -> TransactionType.TRANSFER
            typeText.containsAny("消费", "购物", "purchase") -> TransactionType.PURCHASE
            else -> TransactionType.OTHER
        }
        val paymentText = row.value(columns.payment)
        val payMethod = when {
            paymentText.contains("微信", true) -> PayMethod.WECHAT
            paymentText.contains("支付宝", true) -> PayMethod.ALIPAY
            paymentText.contains("花呗", true) -> PayMethod.HUABEI
            paymentText.containsAny("银行卡", "储蓄卡", "信用卡", "bank", "card") -> PayMethod.BANK_CARD
            paymentText.containsAny("现金", "cash") -> PayMethod.CASH
            else -> PayMethod.OTHER
        }
        val amountFen = runCatching {
            com.smartledger.core.common.money.CurrencyUtils.majorToMinor(
                amountValue.abs().toPlainString(),
                currency
            )
        }.getOrNull()
            ?.takeIf { it > 0 } ?: return null
        val timeRaw = row.value(columns.time)
        return ParsedExpense(
            amountFen = amountFen,
            currency = currency,
            merchant = ParserUtils.cleanMerchant(row.value(columns.merchant).ifBlank { "未知对方" }),
            productName = row.value(columns.product),
            payMethod = payMethod,
            payMethodLabel = paymentText.ifBlank { payMethod.label },
            source = source,
            direction = direction,
            transactionType = transactionType,
            transactionTime = parseTableTime(timeRaw),
            confidence = 72,
            rawData = "{\"parser\":\"local_table\"}",
            externalTxnId = row.value(columns.externalId).ifBlank { null },
            categoryHint = row.value(columns.category).ifBlank { null },
            note = row.value(columns.note)
        )
    }

    private fun splitRow(line: String, delimiter: Char): List<String> {
        if (delimiter == '\t') return line.split('\t')
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' && quoted && index + 1 < line.length && line[index + 1] == '"' -> {
                    current.append('"')
                    index++
                }
                char == '"' -> quoted = !quoted
                char == delimiter && !quoted -> {
                    result += current.toString().trim()
                    current.clear()
                }
                else -> current.append(char)
            }
            index++
        }
        result += current.toString().trim()
        return result
    }

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT).replace(Regex("[\\s_()（）/\\-]"), "")

    private fun parseTableTime(raw: String): Long {
        val serial = raw.trim().toDoubleOrNull()
        if (serial != null && serial in 1.0..2_958_465.0) {
            val wholeDays = serial.toLong()
            val fractionMillis = ((serial - wholeDays) * 86_400_000L).toLong()
            return LocalDate.of(1899, 12, 30)
                .plusDays(wholeDays)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli() + fractionMillis
        }
        val normalizedDate = raw.trim().replace('/', '-')
        runCatching {
            return LocalDate.parse(normalizedDate)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }
        return if (FULL_DATE_TIME_PATTERN.containsMatchIn(raw)) {
            ParserUtils.extractTimeMillis(raw, 0L)
        } else {
            0L
        }
    }

    private fun List<String>.value(index: Int): String = getOrNull(index).orEmpty().trim()

    private fun String.containsAny(vararg words: String): Boolean = words.any { contains(it, true) }

    private data class Columns(
        val amount: Int,
        val currency: Int,
        val time: Int,
        val merchant: Int,
        val product: Int,
        val direction: Int,
        val type: Int,
        val payment: Int,
        val category: Int,
        val externalId: Int,
        val note: Int
    ) {
        companion object {
            fun from(header: List<String>): Columns? {
                fun find(vararg names: String): Int = header.indexOfFirst { cell ->
                    names.any { name -> cell.contains(name, true) }
                }
                val amount = find("金额", "交易金额", "amount")
                if (amount < 0) return null
                val result = Columns(
                    amount = amount,
                    currency = find("币种", "货币", "currency"),
                    time = find("交易时间", "记账时间", "日期", "时间", "date", "time"),
                    merchant = find("交易对方", "商户", "对方", "merchant", "payee"),
                    product = find("商品", "摘要", "用途", "product", "item", "description"),
                    direction = find("收支", "方向", "借贷", "direction", "收入支出"),
                    type = find("交易类型", "类型", "type"),
                    payment = find("支付方式", "付款方式", "账户", "payment", "account"),
                    category = find("分类", "category"),
                    externalId = find("交易号", "订单号", "流水号", "transactionid", "orderid"),
                    note = find("备注", "note", "memo")
                )
                val semanticColumns = listOf(result.time, result.merchant, result.direction, result.type)
                    .count { it >= 0 }
                return result.takeIf { semanticColumns >= 1 }
            }
        }
    }

    private companion object {
        const val MAX_HEADER_SCAN_LINES = 80
        val FULL_DATE_TIME_PATTERN = Regex(
            """\d{4}[-/年]\d{1,2}[-/月]\d{1,2}[日\s]+\d{1,2}:\d{2}"""
        )
    }
}
