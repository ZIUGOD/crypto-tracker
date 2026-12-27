package com.example.crypto_tracker.data.repository

import android.content.Context
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CoinCache
import com.example.crypto_tracker.data.cache.CoinCachePreferences
import com.example.crypto_tracker.data.cache.UsdRatePreferences
import com.example.crypto_tracker.data.preferences.CurrencyPreferences

/** Production wiring shared by the screen and the background worker: prices in the chosen currency, saved to [cache]. */
fun appCryptoRepository(context: Context, cache: CoinCache = CoinCachePreferences(context)): ICryptoRepository =
    CachingCryptoRepository(
        CryptoRepository(
            currency = CurrencyPreferences(context)::getCurrency,
            rateStore = UsdRatePreferences(context),
            saved = cache::load
        ),
        cache,
        pinnedCoinCache(context)
    )

/** What the background job last saw of the pinned coins. */
fun pinnedCoinCache(context: Context): CoinCache =
    CoinCachePreferences(context, AppConfig.Storage.PREF_NAME_PINNED_CACHE)
