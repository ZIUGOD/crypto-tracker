package com.example.crypto_tracker.live

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import org.json.JSONException
import org.json.JSONObject

private const val DOLLAR = "USDT"

/** Price now and 24 hours ago, and when it arrived. */
internal data class Ticker(val price: Double, val price24hAgo: Double, val atMillis: Long) {
    /** 1.1 after a rise of 10%. */
    val growth: Double get() = price / price24hAgo
}

/**
 * What the stream has told so far, by symbol ("BTCUSDT").
 *
 * @property connectedAtMillis Since when the connection is up, or null while it is down.
 */
internal data class LiveMarket(val tickers: Map<String, Ticker> = emptyMap(), val connectedAtMillis: Long? = null) {

    /**
     * [coin] with the live price in its own currency, and when that price was true; null when there is none. While
     * connected a price holds until the next message, as Binance only sends changes. Tether counts as a dollar.
     *
     * @param usdRate What a dollar is worth in the coin's currency for the provider of the list. Binance's own price
     * of Tether in reais is often almost 1% away from it: the price would jump with nothing having happened, and set
     * off alerts. It only tells how much the dollar changed in 24 hours.
     */
    fun priceOf(coin: CryptoCoin, nowMillis: Long, usdRate: Double): Pair<CryptoCoin, Long>? {
        val used = symbolsFor(coin).ifEmpty { return null }.map { tickers[it] ?: return null }
        val price = used.first().price * usdRate
        val inDollars = used.first().growth
        val ofCurrency = used.getOrNull(1)?.growth ?: 1.0
        val change = if (coin.currency.isQuotedInDollars) inDollars / ofCurrency else inDollars * ofCurrency
        val at = used.minOf { if (isCurrent(it)) nowMillis else it.atMillis }
        if (nowMillis - at !in 0..AppConfig.LivePrices.MAX_AGE_MS) return null
        return coin.copy(currentPrice = price, priceChangePercentage24h = (change - 1) * 100, priceAtMillis = null) to at
    }

    /** Whether this connection has already told everything Binance can about [coins]. */
    fun covers(coins: Collection<CryptoCoin>): Boolean =
        coins.flatMap(::symbolsFor).all { symbol -> tickers[symbol]?.let(::isCurrent) == true }

    private fun isCurrent(ticker: Ticker) = connectedAtMillis != null && ticker.atMillis >= connectedAtMillis
}

/** The symbol of [coin] in dollars and, for another currency, the one of the dollar; none when Binance does not trade it. */
private fun symbolsFor(coin: CryptoCoin): List<String> = symbolsFor(coin.id, coin.currency)

private fun symbolsFor(coinId: String, currency: PriceCurrency): List<String> {
    val symbol = binanceSymbolByCoinId[coinId] ?: return emptyList()
    val ofCurrency = when {
        currency == PriceCurrency.USD -> null
        currency.isQuotedInDollars -> currency.code + DOLLAR
        else -> DOLLAR + currency.code
    }
    return listOfNotNull(symbol + DOLLAR, ofCurrency)
}

/** Binance tells how many dollars a euro is worth (EURUSDT), but how many reais a dollar is worth (USDTBRL). */
private val PriceCurrency.isQuotedInDollars: Boolean get() = this == PriceCurrency.EUR

/** Every symbol needed for the prices of [coinIds] in [currency]. */
internal fun symbolsFor(coinIds: Set<String>, currency: PriceCurrency): Set<String> =
    coinIds.flatMapTo(sortedSetOf()) { symbolsFor(it, currency) }

internal fun streamUrl(symbols: Set<String>): String =
    AppConfig.LivePrices.STREAM_URL + symbols.joinToString("/") { "${it.lowercase()}@miniTicker" }

internal sealed interface StreamMessage {
    data class Price(val symbol: String, val ticker: Ticker) : StreamMessage

    /** The server is about to close; a new connection avoids a gap. */
    data object Closing : StreamMessage
}

/** Null for any other message and for one that cannot be read or has no valid price. */
internal fun parseStreamMessage(text: String, nowMillis: Long): StreamMessage? = try {
    val message = JSONObject(text)
    val data = message.optJSONObject("data") ?: message
    when (data.optString("e")) {
        "24hrMiniTicker" -> {
            val ticker = Ticker(data.getString("c").toDouble(), data.getString("o").toDouble(), nowMillis)
            if (ticker.price > 0 && ticker.price24hAgo > 0) StreamMessage.Price(data.getString("s"), ticker) else null
        }
        "serverShutdown" -> StreamMessage.Closing
        else -> null
    }
} catch (_: JSONException) {
    null
} catch (_: NumberFormatException) {
    null
}
