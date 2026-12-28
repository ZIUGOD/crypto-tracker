package com.example.crypto_tracker.data.model

/**
 * Data model representing a cryptocurrency item in the global market rankings.
 *
 * @property id Unique identifier string for the coin (e.g., "bitcoin", "ethereum").
 * @property rank Global market capitalization rank (e.g., 1 for #1 coin), or 0 when the provider gives none.
 * @property symbol Uppercase trading symbol (e.g., "BTC", "ETH").
 * @property name Display name of the cryptocurrency (e.g., "Bitcoin", "Ethereum").
 * @property currentPrice Current spot price, in [currency] like every other amount here.
 * @property priceChangePercentage24h Price percentage change over the last 24 hours.
 * @property imageUrl Image URL of the coin logo (e.g., "https://assets.coingecko.com/.../bitcoin.png").
 * @property high24h Highest price reached in the last 24 hours.
 * @property low24h Lowest price reached in the last 24 hours.
 * @property marketCap Total market capitalization.
 * @property totalVolume Total 24h trading volume.
 * @property priceHistory24h Hourly prices of the last 24 hours, oldest first; empty until it was asked for
 * (see AppConfig.Market.SHOW_PRICE_CHART) or when the provider has none.
 * @property currency Currency of every amount in this coin. It travels with them so a value can never be shown
 * with the wrong symbol.
 * @property priceAtMillis When the price was true, for one older than the list it is in: the provider that answered does
 * not know the coin. Null for all the others.
 * @property priceChangePercentage30d Price percentage change over the last 30 days, or null for a younger coin.
 */
data class CryptoCoin(
    val id: String,
    val rank: Int,
    val symbol: String,
    val name: String,
    val currentPrice: Double,
    val priceChangePercentage24h: Double,
    val imageUrl: String? = null,
    val high24h: Double? = null,
    val low24h: Double? = null,
    val marketCap: Double? = null,
    val totalVolume: Double? = null,
    val priceHistory24h: List<Double> = emptyList(),
    val currency: PriceCurrency = PriceCurrency.Default,
    val priceAtMillis: Long? = null,
    val priceChangePercentage30d: Double? = null
) {
    /** [high24h] and [low24h] as shown: the provider updates them later than the price, which may already be past them. */
    val shownHigh24h: Double? get() = high24h?.let { maxOf(it, currentPrice) }
    val shownLow24h: Double? get() = low24h?.let { minOf(it, currentPrice) }
}

/** By rank, with the coins that have none at the end. */
fun List<CryptoCoin>.sortedByRank(): List<CryptoCoin> = sortedBy { if (it.rank > 0) it.rank else Int.MAX_VALUE }
