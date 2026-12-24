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
    /** False while Android would not show the notification, so background work can skip fetching for it. */
    fun canNotify(): Boolean = true

    /** True while the live price service keeps the notification up to date, so nobody else has to. */
    fun isLive(): Boolean = false

    /**
     * Shows one notification with the selected coins, or removes it when there are none. Returns at once.
     *
     * @param fetchedAtMillis When the prices were fetched, shown as the time of the notification.
     */
    fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long)

    /** The same, but returns only when it is on screen, for background work whose process may end right after. */
    suspend fun showAndWait(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) =
        showPortfolioNotification(coins, selectedCoinIds, fetchedAtMillis)

    /** Removes the price notification from the bar, e.g. when the user changes how it behaves. */
    fun cancel() = Unit
}
