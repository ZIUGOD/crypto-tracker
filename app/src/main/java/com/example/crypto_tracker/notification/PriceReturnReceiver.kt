package com.example.crypto_tracker.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.cache.CoinCache
import com.example.crypto_tracker.data.cache.CoinCachePreferences
import com.example.crypto_tracker.data.preferences.NotificationPreferences
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.data.repository.pinnedCoinCache
import com.example.crypto_tracker.posting.CryptoNotificationManager
import com.example.crypto_tracker.posting.PriceNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Brings the price notification back, in both modes, shortly after the user swiped it away, the phone restarted or
 * the app was updated (Android removes it in all three). The way to be rid of it is to unpin the coins. Works with
 * the app closed, since Android starts the process for the broadcast.
 */
class PriceReturnReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        // Only the swipe comes without an action. After the others the saved prices may be hours old: ask for new ones.
        if (intent.action != null && NotificationPreferences(app).getSelectedCoinIds().isNotEmpty()) {
            WorkManagerPriceSync(app).refreshNow()
        }
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val notifier = CryptoNotificationManager(app)
                val caches = listOf(CoinCachePreferences(app), pinnedCoinCache(app))
                bringBack(caches, NotificationPreferences(app), notifier, notifier::isShowing)
            } finally {
                result.finish()
            }
        }
    }
}

/** Shows the last known prices again, with the time they are from; no network is used. */
internal suspend fun bringBack(
    caches: List<CoinCache>,
    pinnedStore: PinnedCoinsStore,
    notifier: PriceNotifier,
    isShowing: () -> Boolean
) {
    delay(AppConfig.Notifications.RETURN_DELAY_MS)
    // Everything is read after the wait: coins may have been unpinned, or newer prices already shown.
    val pinned = pinnedStore.getSelectedCoinIds()
    if (pinned.isEmpty() || !notifier.canNotify() || isShowing()) return
    val saved = newestWith(pinned, caches.mapNotNull { it.load() }) ?: return
    // The one time shown is that of the oldest price.
    val oldest = saved.coins.filter { it.id in pinned }.minOf { it.priceAtMillis ?: saved.savedAtMillis }
    notifier.showAndWait(saved.coins, pinned, oldest)
}

/** Of the saved lists, the one that knows the most pinned coins; among equals the newest. Null when none knows any. */
internal fun newestWith(pinned: Set<String>, saved: List<CachedCoins>): CachedCoins? {
    fun known(list: CachedCoins) = list.coins.count { it.id in pinned }
    return saved.filter { known(it) > 0 }.maxWithOrNull(compareBy(::known, CachedCoins::savedAtMillis))
}
