package com.example.crypto_tracker.notification

import com.example.crypto_tracker.data.model.CryptoCoin

/**
 * Persistence contract for the coins the user pinned to the notification bar.
 * Lets ViewModels depend on an abstraction instead of SharedPreferences.
 */
interface PinnedCoinsStore {
    /** False until a selection is stored for the first time; an empty selection counts as stored. */
    fun hasSelection(): Boolean

    /** Pure read: never writes. */
    fun getSelectedCoinIds(): Set<String>

    /** Stores [coinIds], capped at the configured maximum. */
    fun setSelectedCoinIds(coinIds: Set<String>)
}

/** Remembers whether the Android notification permission was already asked for. */
interface NotificationPromptStore {
    fun wasPermissionRequested(): Boolean
    fun markPermissionRequested()

    companion object {
        /** Remembers nothing; the default for tests and previews. */
        val None = object : NotificationPromptStore {
            override fun wasPermissionRequested() = false
            override fun markPermissionRequested() = Unit
        }
    }
}

/** Presentation contract for live-price notifications. */
interface PriceNotifier {
    /** Gets what the notification needs from the network, for callers whose process may end right after posting. */
    suspend fun prepare(coins: List<CryptoCoin>, selectedCoinIds: Set<String>) = Unit

    /**
     * Shows one notification with the selected coins, or removes it when there are none.
     *
     * @param fetchedAtMillis When the prices were fetched, shown as the time of the notification.
     */
    fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long)

    /** Removes the price notification from the bar, e.g. when the user changes how it behaves. */
    fun cancel() = Unit
}
