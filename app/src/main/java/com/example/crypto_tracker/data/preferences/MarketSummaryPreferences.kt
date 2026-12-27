package com.example.crypto_tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig

/** Whether Home starts with the Fear & Greed index and the market value. On until the user switches it off. */
class MarketSummaryPreferences(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_THEME, Context.MODE_PRIVATE)
    )

    var isShown: Boolean
        get() = prefs.getBoolean(KEY_SHOWN, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOWN, value).apply()

    private companion object {
        const val KEY_SHOWN = "market_summary_shown"
    }
}
