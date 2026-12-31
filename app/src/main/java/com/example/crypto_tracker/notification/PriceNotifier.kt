package com.example.crypto_tracker.notification

import com.example.crypto_tracker.data.model.CryptoCoin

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
