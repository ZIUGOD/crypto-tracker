package com.example.crypto_tracker.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.cache.CoinCachePreferences
import com.example.crypto_tracker.data.preferences.AppLocale
import com.example.crypto_tracker.data.preferences.FavoritePreferences
import com.example.crypto_tracker.data.repository.pinnedCoinCache
import com.example.crypto_tracker.data.repository.widgetCoinCache
import com.example.crypto_tracker.notification.CoinLogos
import com.example.crypto_tracker.notification.savedPricesOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Told by Android when a widget is placed or resized, the phone restarts or the app is updated. */
class PriceWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // The saved prices may be hours old by now, and the schedule may not exist yet.
        WidgetSync(context).apply {
            update()
            refreshNow()
        }
        redraw(context)
    }

    override fun onDisabled(context: Context) = WidgetSync(context).update()

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        redraw(context)

    private fun redraw(context: Context) {
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                AndroidPriceWidget(context).updateAndWait()
            } finally {
                result.finish()
            }
        }
    }
}

/** Draws every placed widget from what the app has already saved. */
class AndroidPriceWidget(context: Context) : PriceWidget {
    private val app: Context = context.applicationContext

    /** Null on devices without widgets. */
    private val manager: AppWidgetManager? = AppWidgetManager.getInstance(app)
    private val favorites = FavoritePreferences(app)

    // Also the prices of the pinned coins: those that have a star too may be newer there.
    private val caches = listOf(CoinCachePreferences(app), widgetCoinCache(app), pinnedCoinCache(app))

    override fun isPlaced(): Boolean = placedIds().isNotEmpty()

    override fun update() {
        scope.launch { updateAndWait() }
    }

    override fun refreshPrices() = WidgetSync(app).refreshNow()

    override fun onCoinsChanged() {
        WidgetSync(app).update()
        update()
    }

    override suspend fun updateAndWait() = withContext(Dispatchers.Default) {
        if (!isPlaced()) return@withContext
        // Before drawing, or logos would turn into letters for a moment each time the process starts.
        withTimeoutOrNull(AppConfig.Notifications.LOGO_TIMEOUT_MS) {
            savedPrices()?.let { CoinLogos.load(app, it.coins) }
        }
        // One at a time and read inside, so the last one to draw always has the newest state.
        drawing.withLock {
            val prices = savedPrices()
            val views = PriceWidgetViews(AppLocale.wrap(app), app.resources.configuration.fontScale)
            placedIds().forEach { id -> manager?.updateAppWidget(id, views.build(prices, manager.getAppWidgetOptions(id))) }
        }
    }

    private fun placedIds(): IntArray =
        manager?.getAppWidgetIds(ComponentName(app, PriceWidgetProvider::class.java)) ?: IntArray(0)

    private fun savedPrices(): CachedCoins? =
        savedPricesOf(favorites.load().orEmpty(), caches.mapNotNull { it.load() }, AppConfig.Widget.MAX_COINS)

    private companion object {
        // Shared by every instance (screens, worker and provider), as they all draw the same widgets.
        val drawing = Mutex()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
