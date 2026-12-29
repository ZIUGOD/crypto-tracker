package com.example.crypto_tracker.wallet

import com.example.crypto_tracker.data.model.PriceCurrency

/** An amount of money and what it is in. */
data class Money(val value: Double, val currency: PriceCurrency)

/**
 * One payment of a Bitcoin wallet.
 *
 * @property msat What it changed in the balance, in thousandths of a satoshi: above zero received, below zero sent.
 * @property feeMsat Fees, never below zero. They are already out of what was received and inside what was sent.
 * @property walletPrice Price of one bitcoin the wallet noted down at that moment.
 * @property dayPrices Price of one bitcoin at the end of that day, in every currency it was found in.
 * @property paid Everything the user says this purchase cost; it wins over the prices.
 * @property isTransfer The user says it went to, or came from, another wallet of theirs.
 */
data class WalletEntry(
    val id: String,
    val atMillis: Long,
    val msat: Long,
    val feeMsat: Long = 0,
    val walletPrice: Money? = null,
    val dayPrices: Map<PriceCurrency, Double> = emptyMap(),
    val paid: Money? = null,
    val isTransfer: Boolean = false
) {
    val isPurchase: Boolean get() = msat > 0 && !isTransfer

    /** What this purchase cost, fees included, or null when no price is known in [currency]. */
    fun costIn(currency: PriceCurrency): Double? {
        paid?.let { return convert(it, currency) }
        val price = walletPrice?.let { convert(it, currency) } ?: dayPrices[currency] ?: return null
        return price * (msat + feeMsat) / MSAT_PER_COIN
    }

    /** With the prices of that same day, so the rate is the one of the day and not today's. */
    private fun convert(money: Money, currency: PriceCurrency): Double? {
        if (money.currency == currency) return money.value
        val from = dayPrices[money.currency] ?: return null
        val to = dayPrices[currency] ?: return null
        return money.value * to / from
    }
}

const val MSAT_PER_COIN = 100_000_000_000.0

/**
 * What a history adds up to.
 *
 * @property coins Everything the user has, also what they moved to another wallet.
 * @property inWallet The part of [coins] still in this wallet: its balance.
 * @property averagePrice Null when no purchase has a known price.
 * @property withoutPrice Purchases left out of [averagePrice] for lack of a price.
 * @property isIncomplete More was sent than received: the start of the history is missing.
 */
data class WalletPosition(
    val coins: Double,
    val inWallet: Double,
    val averagePrice: Double?,
    val withoutPrice: Int,
    val isIncomplete: Boolean
)

/**
 * Moving average: a purchase changes it; sending does not, it only takes away part of the coins and of their cost.
 * Coins moved to another wallet of the user still count, and are not counted again when they come back.
 */
fun positionOf(entries: List<WalletEntry>, currency: PriceCurrency): WalletPosition {
    var total = 0.0
    var priced = 0.0 // Coins with a known cost, and that cost.
    var cost = 0.0
    var elsewhere = 0.0
    var withoutPrice = 0
    var isIncomplete = false

    fun remove(msat: Double) {
        if (msat > total) isIncomplete = true
        val left = if (total > 0) ((total - msat) / total).coerceAtLeast(0.0) else 0.0
        total = (total - msat).coerceAtLeast(0.0)
        priced *= left
        cost *= left
        if (total == 0.0) withoutPrice = 0
    }

    for (entry in entries.sortedBy { it.atMillis }) {
        val amount = Math.abs(entry.msat).toDouble()
        val fee = entry.feeMsat.toDouble()
        when {
            entry.isPurchase -> {
                total += amount
                val paid = entry.costIn(currency)
                if (paid == null) withoutPrice++ else {
                    priced += amount
                    cost += paid
                }
            }
            entry.msat > 0 -> {
                val returned = minOf(elsewhere, amount + fee)
                elsewhere -= returned
                if (amount >= returned) total += amount - returned else remove(returned - amount)
            }
            entry.isTransfer -> {
                elsewhere += (amount - fee).coerceAtLeast(0.0)
                remove(minOf(fee, amount))
            }
            else -> remove(amount)
        }
    }
    return WalletPosition(
        coins = Math.round(total) / MSAT_PER_COIN,
        inWallet = Math.round((total - elsewhere).coerceAtLeast(0.0)) / MSAT_PER_COIN,
        averagePrice = if (priced > 0) cost / priced * MSAT_PER_COIN else null,
        withoutPrice = withoutPrice,
        isIncomplete = isIncomplete
    )
}

/** Adds [imported] to [saved], and finds what went from one wallet to another. What the user said about a payment, and prices already found, stay. */
fun mergeEntries(saved: List<WalletEntry>, imported: List<WalletEntry>): List<WalletEntry> {
    val savedById = saved.associateBy { it.id }
    val fresh = imported.associateBy { it.id }.mapValues { (id, entry) ->
        val old = savedById[id] ?: return@mapValues entry
        entry.copy(dayPrices = old.dayPrices, paid = old.paid, isTransfer = old.isTransfer, walletPrice = entry.walletPrice ?: old.walletPrice)
    }
    return markTransfers((savedById + fresh).values.toList()).sortedByDescending { it.atMillis }
}
