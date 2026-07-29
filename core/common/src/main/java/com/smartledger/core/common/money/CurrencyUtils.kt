package com.smartledger.core.common.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** 常见 ISO 4217 币种的识别、最小单位换算与显示规则。 @author liujunjie */
object CurrencyUtils {
    data class CurrencySpec(
        val code: String,
        val label: String,
        val symbol: String,
        val fractionDigits: Int
    )

    val commonCurrencies = listOf(
        CurrencySpec("CNY", "人民币", "¥", 2),
        CurrencySpec("USD", "美元", "$", 2),
        CurrencySpec("JPY", "日元", "¥", 0),
        CurrencySpec("EUR", "欧元", "€", 2),
        CurrencySpec("GBP", "英镑", "£", 2),
        CurrencySpec("HKD", "港币", "HK$", 2),
        CurrencySpec("AUD", "澳元", "A$", 2),
        CurrencySpec("CAD", "加元", "C$", 2),
        CurrencySpec("KRW", "韩元", "₩", 0),
        CurrencySpec("SGD", "新加坡元", "S$", 2),
        CurrencySpec("THB", "泰铢", "฿", 2)
    )

    fun spec(code: String): CurrencySpec = commonCurrencies.firstOrNull {
        it.code == code.uppercase(Locale.ROOT)
    } ?: CurrencySpec(code.uppercase(Locale.ROOT), code.uppercase(Locale.ROOT), code.uppercase(Locale.ROOT), 2)

    fun majorToMinor(amount: String, currency: String): Long {
        val digits = spec(currency).fractionDigits
        return BigDecimal(amount.trim().replace(",", ""))
            .setScale(digits, RoundingMode.HALF_UP)
            .movePointRight(digits)
            .longValueExact()
    }

    fun minorToMajorText(amountMinor: Long, currency: String): String {
        val digits = spec(currency).fractionDigits
        return BigDecimal(amountMinor).movePointLeft(digits)
            .setScale(digits, RoundingMode.HALF_UP)
            .toPlainString()
    }

    fun format(amountMinor: Long, currency: String): String {
        val item = spec(currency)
        return "${item.symbol}${minorToMajorText(amountMinor, currency)} ${item.code}"
    }

    fun convertToCnyFen(amountMinor: Long, currency: String, rateToCny: Double): Long {
        val major = BigDecimal(amountMinor).movePointLeft(spec(currency).fractionDigits)
        return major.multiply(BigDecimal.valueOf(rateToCny))
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }
}
