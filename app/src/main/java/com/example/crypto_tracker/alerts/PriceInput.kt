package com.example.crypto_tracker.alerts

import com.example.crypto_tracker.config.AppConfig
import java.math.BigDecimal
import java.math.MathContext
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Reads a price typed by hand, or null when it is not one. Both "." and "," are accepted as the decimal mark,
 * because number keyboards often offer only one of them whatever the language. [locale] only decides the
 * ambiguous case: "100.000" is a hundred thousand in Portuguese and a hundred in English. Above [max] it is refused.
 */
fun parsePriceInput(text: String, locale: Locale, max: Double = AppConfig.Alerts.MAX_TARGET_PRICE): Double? {
    val typed = text.filterNot { it.isWhitespace() }
    if (typed.none { it in '0'..'9' } || typed.any { it !in '0'..'9' && it != '.' && it != ',' }) return null

    val decimalMark = decimalMarkOf(typed, locale)
    if (decimalMark != null && typed.count { it == decimalMark } > 1) return null
    val normalized = typed
        .filter { it in '0'..'9' || it == decimalMark }
        .replace(',', '.')
    return normalized.toDoubleOrNull()?.takeIf { it > 0.0 && it <= max }
}

/** The price [percent] away from [price], as [parsePriceInput] reads it in [locale]: "94250", "0,0000037335". */
internal fun priceInputFor(price: Double, percent: Int, locale: Locale): String {
    val target = BigDecimal.valueOf(price) * BigDecimal(100 + percent).movePointLeft(2)
    return target.round(MathContext(AppConfig.Alerts.SHORTCUT_PRICE_DIGITS))
        .stripTrailingZeros()
        .toPlainString()
        .replace('.', DecimalFormatSymbols.getInstance(locale).decimalSeparator)
}

private val oneThousandsGroup = Regex("""[1-9]\d{0,2}[.,]\d{3}""")

private fun decimalMarkOf(typed: String, locale: Locale): Char? {
    val lastMark = typed.lastOrNull { it == '.' || it == ',' } ?: return null
    val hasBoth = '.' in typed && ',' in typed
    if (hasBoth) return lastMark
    if (typed.count { it == lastMark } > 1) return null // 1.000.000: only thousands can repeat
    val isLocaleGrouping = lastMark == DecimalFormatSymbols.getInstance(locale).groupingSeparator
    return if (isLocaleGrouping && oneThousandsGroup.matches(typed)) null else lastMark
}
