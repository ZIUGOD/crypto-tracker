package com.example.crypto_tracker.format

import com.example.crypto_tracker.alerts.isWrongPriceInput
import com.example.crypto_tracker.alerts.parsePriceInput
import com.example.crypto_tracker.config.AppConfig
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Locale

/** What [coins], typed by hand, are worth at [price] each, as text for a field. Empty when it is not an amount. */
internal fun coinsToMoney(coins: String, price: Double, locale: Locale): String {
    val amount = amountOf(coins, locale) ?: return ""
    if (price <= 0.0) return ""
    val money = BigDecimal.valueOf(amount) * BigDecimal.valueOf(price)
    return with(AppConfig.Converter) { fieldText(money, MONEY_DECIMALS, MONEY_SMALL_DIGITS, locale) }
}

/** How many coins [money], typed by hand, buys at [price] each, as text for a field. Empty when it is not an amount. */
internal fun moneyToCoins(money: String, price: Double, locale: Locale): String {
    val amount = amountOf(money, locale) ?: return ""
    if (price <= 0.0) return ""
    val coins = BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(price), MathContext.DECIMAL64)
    return with(AppConfig.Converter) { fieldText(coins, COIN_DECIMALS, COIN_SMALL_DIGITS, locale) }
}

/** Whether [text] is a mistake, and not just the beginning of an amount ("0", "0.0"). */
internal fun isWrongAmount(text: String, locale: Locale): Boolean =
    isWrongPriceInput(text, locale, AppConfig.Converter.MAX_AMOUNT)

private fun amountOf(text: String, locale: Locale): Double? = parsePriceInput(text, locale, AppConfig.Converter.MAX_AMOUNT)

/** Without thousands separators, so the text can go on being edited in the same field. */
private fun fieldText(value: BigDecimal, decimals: Int, smallDigits: Int, locale: Locale): String {
    val rounded = if (value >= BigDecimal.ONE) value.setScale(decimals, RoundingMode.HALF_UP) else value.round(MathContext(smallDigits))
    val plain = rounded.stripTrailingZeros().toPlainString()
    return plain.replace('.', DecimalFormatSymbols.getInstance(locale).decimalSeparator)
}
