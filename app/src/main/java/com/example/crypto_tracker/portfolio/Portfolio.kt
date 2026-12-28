package com.example.crypto_tracker.portfolio

import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency

/**
 * How much of a coin the user has, as they typed it. The name, symbol and logo are kept so it can be shown without prices.
 *
 * @property averagePrice What each coin cost on average, in [currency], or null when the user did not say.
 */
data class Holding(
    val coinId: String,
    val symbol: String,
    val name: String,
    val amount: Double,
    val averagePrice: Double? = null,
    val currency: PriceCurrency = PriceCurrency.Default,
    val imageUrl: String? = null
)

/** Money won (or lost, below zero), also as a percentage of what it is compared with. */
data class Gain(val money: Double, val percent: Double)

/** A holding at the price of [coin]. Without a price there is no [value], rather than a value of zero. */
data class HoldingValue(val holding: Holding, val coin: CryptoCoin?) {
    val value: Double? = coin?.let { it.currentPrice * holding.amount }

    /** What it cost. Null in another currency than the price: today's rate says nothing about the day it was bought. */
    val cost: Double? = holding.averagePrice?.takeIf { coin != null && coin.currency == holding.currency }?.let { it * holding.amount }

    val gain: Gain? = if (value != null && cost != null) gainOf(value, cost) else null
}

/**
 * The whole portfolio, the most valuable coins first.
 *
 * @property total Null when no coin has a price.
 * @property dayGain Change of the last 24 hours, of the coins whose price is a current one.
 * @property gain Profit over the purchase price, of the coins that have one.
 * @property isGainPartial Whether [gain] leaves out a coin.
 * @property withoutPrice Coins that are not in [total].
 */
data class PortfolioSummary(
    val items: List<HoldingValue>,
    val currency: PriceCurrency,
    val total: Double?,
    val dayGain: Gain?,
    val gain: Gain?,
    val isGainPartial: Boolean,
    val withoutPrice: List<Holding>
)

fun summaryOf(holdings: List<Holding>, coins: List<CryptoCoin>): PortfolioSummary {
    val coinsById = coins.associateBy { it.id }
    val items = holdings.map { HoldingValue(it, coinsById[it.coinId]) }
        .sortedWith(compareByDescending<HoldingValue> { it.value ?: -1.0 }.thenBy { it.holding.name })
    val priced = items.filter { it.value != null }
    val current = priced.filter { it.coin?.priceAtMillis == null && it.coin!!.priceChangePercentage24h > -100 }
    val withCost = priced.filter { it.cost != null }
    return PortfolioSummary(
        items = items,
        currency = priced.firstOrNull()?.coin?.currency ?: PriceCurrency.Default,
        total = priced.takeIf { it.isNotEmpty() }?.sumOf { it.value!! },
        dayGain = current.takeIf { it.isNotEmpty() }?.let { now ->
            gainOf(now.sumOf { it.value!! }, now.sumOf { it.value!! / (1 + it.coin!!.priceChangePercentage24h / 100) })
        },
        gain = withCost.takeIf { it.isNotEmpty() }?.let { known -> gainOf(known.sumOf { it.value!! }, known.sumOf { it.cost!! }) },
        isGainPartial = withCost.size < items.size,
        withoutPrice = items.filter { it.value == null }.map { it.holding }
    )
}

private fun gainOf(value: Double, before: Double) =
    Gain(value - before, if (before > 0) (value - before) / before * 100 else 0.0)
