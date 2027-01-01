package com.example.crypto_tracker.ui.network

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.Issuance
import com.example.crypto_tracker.data.model.transferCost
import com.example.crypto_tracker.format.formatPrice
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.ui.components.appLocale
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// How the numbers of the network are written, the same on Home and on the full screen.

private const val HASHES_PER_EXAHASH = 1e18
private const val CENT = 0.01

internal fun formatCount(value: Number, locale: Locale): String = NumberFormat.getIntegerInstance(locale).format(value)

/** "3.133 BTC". Four decimals at most: the rest says nothing here. */
internal fun formatCoins(sats: Long, locale: Locale): String =
    NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 4 }.format(sats.toDouble() / Issuance.SATS_PER_COIN) + " BTC"

internal fun formatShare(share: Double, decimals: Int, locale: Locale): String =
    String.format(locale, "%.${decimals}f", share * 100) + "%"

internal fun formatHashrate(hashesPerSecond: Double, locale: Locale): String =
    formatCount(Math.round(hashesPerSecond / HASHES_PER_EXAHASH), locale) + " EH/s"

internal fun formatFeeRate(satsPerByte: Double, locale: Locale): String =
    NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }.format(satsPerByte) + " sat/vB"

/** What a simple transfer costs in the user's currency, or null with an old price, which would make it wrong. */
internal fun formatTransferCost(satsPerByte: Double, coin: CryptoCoin, isPriceRecent: Boolean, locale: Locale): String? {
    if (!isPriceRecent) return null
    val cost = transferCost(satsPerByte) * coin.currentPrice
    return "≈ " + if (cost >= CENT) formatPrice(cost, coin.currency, locale) else formatSmartPrice(cost, coin.currency, locale)
}

/** A date with the fields of [skeleton] in the order of the language: "MMMy" is "Apr 2028" or "abr. de 2028". */
@Composable
internal fun dateText(atMillis: Long, skeleton: String): String {
    val locale = appLocale()
    return SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(Date(atMillis))
}
