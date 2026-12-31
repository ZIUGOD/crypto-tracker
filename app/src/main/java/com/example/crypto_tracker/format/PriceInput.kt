package com.example.crypto_tracker.format

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.PriceCurrency
import java.math.BigDecimal
import java.math.MathContext
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Reads a price typed by hand, or null when it is not one. Both "." and "," are accepted as the decimal mark,
 * because number keyboards often offer only one of them whatever the language. [locale] only decides the
 * ambiguous case: "100.000" is a hundred thousand in Portuguese and a hundred in English. A currency pasted with it is
 * left out ("R$ 1.234,56", "0.5 USD"). Above [max] it is refused.
 */
fun parsePriceInput(text: String, locale: Locale, max: Double = AppConfig.Alerts.MAX_TARGET_PRICE): Double? {
    val typed = text.withoutCurrency()
    if (typed.none { it in '0'..'9' } || typed.any { it !in '0'..'9' && it != '.' && it != ',' }) return null

    val decimalMark = decimalMarkOf(typed, locale)
    if (decimalMark != null && typed.count { it == decimalMark } > 1) return null
    val normalized = typed
        .filter { it in '0'..'9' || it == decimalMark }
        .replace(',', '.')
    return normalized.toDoubleOrNull()?.takeIf { it > 0.0 && it <= max }
}

/** Whether [text] is a mistake, and not just the beginning of a number ("0", "0,0", "R$"), which is no time to complain. */
internal fun isWrongPriceInput(text: String, locale: Locale, max: Double = AppConfig.Alerts.MAX_TARGET_PRICE): Boolean =
    parsePriceInput(text, locale, max) == null && text.withoutCurrency().any { it != '0' && it != '.' && it != ',' }

private val currency = PriceCurrency.entries.joinToString("|") { it.code }
    .let { codes -> Regex("""^([A-Z]{0,2}\p{Sc}|$codes)|(\p{Sc}|$codes)$""", RegexOption.IGNORE_CASE) }

private fun String.withoutCurrency(): String = filterNot { it.isWhitespace() }.replace(currency, "")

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
