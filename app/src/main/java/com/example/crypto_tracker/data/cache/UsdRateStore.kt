package com.example.crypto_tracker.data.cache

import android.content.Context
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.PriceCurrency

/** How much one US dollar was worth in some currency at [fetchedAtMillis] (wall clock: it outlives the process). */
data class UsdRate(val value: Double, val fetchedAtMillis: Long)

/** Contract for the last known US dollar rates. */
interface UsdRateStore {
    fun load(currency: PriceCurrency): UsdRate?
    fun save(currency: PriceCurrency, rate: UsdRate)
}

/** Forgets everything with the process; the default for tests. */
class InMemoryUsdRateStore : UsdRateStore {
    private val rates = HashMap<PriceCurrency, UsdRate>()
    override fun load(currency: PriceCurrency) = rates[currency]
    override fun save(currency: PriceCurrency, rate: UsdRate) { rates[currency] = rate }
}

/** Kept with the coin cache, so the background worker does not ask for a rate each time it starts. */
class UsdRatePreferences(context: Context) : UsdRateStore {
    private val prefs = context.getSharedPreferences(AppConfig.Storage.PREF_NAME_COIN_CACHE, Context.MODE_PRIVATE)

    override fun load(currency: PriceCurrency): UsdRate? {
        val value = prefs.getString(KEY_RATE + currency.code, null)?.toDoubleOrNull() ?: return null
        return UsdRate(value, prefs.getLong(KEY_FETCHED_AT + currency.code, 0L))
    }

    override fun save(currency: PriceCurrency, rate: UsdRate) {
        prefs.edit()
            .putString(KEY_RATE + currency.code, rate.value.toString())
            .putLong(KEY_FETCHED_AT + currency.code, rate.fetchedAtMillis)
            .apply()
    }

    private companion object {
        const val KEY_RATE = "usd_rate_"
        const val KEY_FETCHED_AT = "usd_rate_at_"
    }
}
