package com.example.crypto_tracker.format

import com.example.crypto_tracker.data.model.PriceCurrency
import java.math.BigDecimal
import java.math.MathContext
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

/** Unit suffixes for [formatCompactPrice]; translated per language (e.g. "tri", "bi", "mi"). */
data class CompactSuffixes(
    val trillion: String = "T",
    val billion: String = "B",
    val million: String = "M"
)

/**
 * Formats large values compactly (e.g. $1.25B, $850.50M; "US$1,25 bi" in pt-BR).
 * Separators and the currency symbol follow [locale]; [suffixes] carry the translated units.
 */
fun formatCompactPrice(
    value: Double,
    currency: PriceCurrency = PriceCurrency.Default,
    locale: Locale = Locale.US,
    suffixes: CompactSuffixes = CompactSuffixes()
): String {
    val (divisor, suffix, decimals) = when {
        value >= 1_000_000_000_000 -> Triple(1_000_000_000_000.0, suffixes.trillion, 2)
        value >= 1_000_000_000 -> Triple(1_000_000_000.0, suffixes.billion, 2)
        value >= 1_000_000 -> Triple(1_000_000.0, suffixes.million, 2)
        else -> Triple(1.0, "", 0)
    }
    val number = String.format(locale, "%.${decimals}f", value / divisor) + suffix
    val symbol = symbolOf(currency, locale)
    return if (symbolComesLast(locale)) number + NBSP + symbol else symbol + number
}

/** Price in [currency] with grouping and cents, using the separators and symbol of [locale]. */
fun formatPrice(value: Double, currency: PriceCurrency = PriceCurrency.Default, locale: Locale = Locale.US): String =
    priceFormats.get()!!.getOrPut(currency to locale) { currencyFormat(currency, locale) }.format(value).withoutLeadingSpace()

/** The 24h change as it is shown, with two decimals: a tiny fall is no change, not a red "-0.00%". */
fun roundedChange(percent: Double): Double = Math.round(percent * 100) / 100.0

/** Signed change, e.g. "+2.50%". */
fun formatChange(percent: Double, locale: Locale = Locale.US): String {
    val shown = roundedChange(percent)
    return (if (shown >= 0) "+" else "") + String.format(locale, "%.2f", shown) + "%"
}

/** "18:05", or "6:05 PM" on a phone set to 12 hours. */
fun formatTimeOfDay(minuteOfDay: Int, is24Hour: Boolean, locale: Locale): String =
    LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
        .format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", locale))

/** A percentage chosen by the user, with a decimal only when it has one: "5%", "2,5%". */
fun formatPercent(percent: Double, locale: Locale = Locale.US): String =
    NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }.format(percent) + "%"

/** Like [formatPrice] but never rounds, for a price typed by the user. */
fun formatExactPrice(value: Double, currency: PriceCurrency = PriceCurrency.Default, locale: Locale = Locale.US): String {
    val format = currencyFormat(currency, locale)
    format.maximumFractionDigits = MAX_PRICE_DECIMALS
    return format.format(BigDecimal.valueOf(value)).withoutLeadingSpace()
}

/** Like [formatPrice], but below 1 it keeps four significant digits, so a cheap coin does not become "$0.00". */
fun formatSmartPrice(value: Double, currency: PriceCurrency = PriceCurrency.Default, locale: Locale = Locale.US): String =
    if (value >= 1.0) formatPrice(value, currency, locale)
    else formatExactPrice(BigDecimal.valueOf(value).round(MathContext(4)).toDouble(), currency, locale)

/** Like [formatSmartPrice], but without cents from 10,000 up, where they mean little and room is short. */
fun formatShortPrice(value: Double, currency: PriceCurrency = PriceCurrency.Default, locale: Locale = Locale.US): String {
    if (value < NO_CENTS_FROM) return formatSmartPrice(value, currency, locale)
    val format = currencyFormat(currency, locale)
    format.maximumFractionDigits = 0
    return format.format(value).withoutLeadingSpace()
}

/** Money won or lost, with its sign: "+$1,250.00", "-$3.20". */
fun formatGain(value: Double, currency: PriceCurrency = PriceCurrency.Default, locale: Locale = Locale.US): String =
    (if (value < 0) "-" else "+") + formatPrice(Math.abs(value), currency, locale)

/** How many coins, with every decimal the user typed: "1,250.5", "0.00012345". */
fun formatAmount(value: Double, locale: Locale = Locale.US): String =
    NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = MAX_AMOUNT_DECIMALS }.format(BigDecimal.valueOf(value))

/** [value] as it is typed in a field: every digit, without thousands separators. */
fun inputText(value: Double, locale: Locale = Locale.US): String =
    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.', DecimalFormatSymbols.getInstance(locale).decimalSeparator)

private const val MAX_AMOUNT_DECIMALS = 18
private const val NO_CENTS_FROM = 10_000.0
private const val MAX_PRICE_DECIMALS = 12

/** Dollars are "$" in English and "US$" in pt-BR; Spanish has no symbol for reais, only the code. */
private fun symbolOf(currency: PriceCurrency, locale: Locale): String =
    Currency.getInstance(currency.code).getSymbol(locale).takeIf { it != currency.code } ?: currency.symbol

private fun currencyFormat(currency: PriceCurrency, locale: Locale): DecimalFormat {
    val format = NumberFormat.getCurrencyInstance(locale) as DecimalFormat
    format.currency = Currency.getInstance(currency.code)
    format.decimalFormatSymbols = format.decimalFormatSymbols.apply { currencySymbol = symbolOf(currency, locale) }
    return format
}

/** Spanish writes "10,50 €", the other languages "€10.50". */
private fun symbolComesLast(locale: Locale): Boolean =
    (NumberFormat.getCurrencyInstance(locale) as DecimalFormat).toPattern().substringBefore(';').endsWith('¤')

/** The space after a leading symbol is dropped so wide prices still fit in the coin card. */
private fun String.withoutLeadingSpace(): String = if (last().isDigit()) replace(NBSP, "") else this

private const val NBSP = " "

// NumberFormat is costly to build and not thread-safe; the UI and the background worker both
// format prices, so each thread keeps its own instances.
private val priceFormats = object : ThreadLocal<MutableMap<Pair<PriceCurrency, Locale>, NumberFormat>>() {
    override fun initialValue(): MutableMap<Pair<PriceCurrency, Locale>, NumberFormat> = HashMap()
}
