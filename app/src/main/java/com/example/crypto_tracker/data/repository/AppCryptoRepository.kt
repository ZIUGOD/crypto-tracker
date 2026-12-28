package com.example.crypto_tracker.data.repository

import android.content.Context
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CoinCache
import com.example.crypto_tracker.data.cache.CoinCachePreferences
import com.example.crypto_tracker.data.cache.UsdRatePreferences
import com.example.crypto_tracker.data.preferences.CurrencyPreferences

/**
 * Production wiring shared by the screen and the background jobs: prices in the chosen currency. The ranking is saved
 * to [cache] and coins asked for by id to [focused].
 */
fun appCryptoRepository(
    context: Context,
    cache: CoinCache = CoinCachePreferences(context),
    focused: CoinCache = pinnedCoinCache(context)
): ICryptoRepository =
    CachingCryptoRepository(
        CryptoRepository(
            currency = CurrencyPreferences(context)::getCurrency,
            rateStore = UsdRatePreferences(context),
            saved = cache::load
        ),
        cache,
        focused
    )

/** What the background job last saw of the pinned coins. */
fun pinnedCoinCache(context: Context): CoinCache =
    CoinCachePreferences(context, AppConfig.Storage.PREF_NAME_PINNED_CACHE)

/** What the widget's job last saw of the favorite coins. */
fun widgetCoinCache(context: Context): CoinCache =
    CoinCachePreferences(context, AppConfig.Storage.PREF_NAME_WIDGET_CACHE)
