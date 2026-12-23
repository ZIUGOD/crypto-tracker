package com.example.crypto_tracker.alerts

import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency

/** From which side the price has to reach the target. */
enum class AlertDirection {
    RISES,
    FALLS;

    companion object {
        /** The side [target] is on when the price is [price]. */
        fun towards(target: Double, price: Double): AlertDirection = if (target > price) RISES else FALLS
    }
}

/**
 * "Tell me when this coin reaches [target]". It fires once and then switches itself off ([active]).
 *
 * It carries everything needed to check and show it ([coinId], names, [currency]), so it does not depend on
 * the coin being in the list on screen: that list may grow, or the coin may leave it.
 *
 * @property currency Currency of [target]; it stays the same when the user picks another one in Settings.
 * @property direction Null when no recent price was known as it was switched on. The next check then only finds
 * out which side the price is on, instead of firing for a price that was already past the target.
 */
data class PriceAlert(
    val id: String,
    val coinId: String,
    val symbol: String,
    val name: String,
    val currency: PriceCurrency,
    val target: Double,
    val direction: AlertDirection?,
    val active: Boolean = true,
    val imageUrl: String? = null
) {
    fun isReachedBy(price: Double): Boolean = when (direction) {
        AlertDirection.RISES -> price >= target
        AlertDirection.FALLS -> price <= target
        null -> false
    }

    companion object {
        /** One alert per coin, currency and price: asking for the same one again replaces it. */
        fun idOf(coinId: String, currency: PriceCurrency, target: Double) = "$coinId|${currency.code}|$target"

        /** @param isPriceRecent False when [coin] comes from saved data, whose price says nothing about now. */
        fun of(coin: CryptoCoin, target: Double, isPriceRecent: Boolean) = PriceAlert(
            id = idOf(coin.id, coin.currency, target),
            coinId = coin.id,
            symbol = coin.symbol,
            name = coin.name,
            currency = coin.currency,
            target = target,
            direction = if (isPriceRecent) AlertDirection.towards(target, coin.currentPrice) else null,
            imageUrl = coin.imageUrl
        )
    }
}
