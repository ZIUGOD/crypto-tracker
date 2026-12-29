package com.example.crypto_tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig

/** The decorations of the app. On until the user switches them off. */
class EffectsPreferences(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_THEME, Context.MODE_PRIVATE)
    )

    var marketColors: Boolean
        get() = prefs.getBoolean(KEY_MARKET_COLORS, true)
        set(value) = prefs.edit().putBoolean(KEY_MARKET_COLORS, value).apply()

    var seasonal: Boolean
        get() = prefs.getBoolean(KEY_SEASONAL, true)
        set(value) = prefs.edit().putBoolean(KEY_SEASONAL, value).apply()

    private companion object {
        const val KEY_MARKET_COLORS = "market_colors"
        const val KEY_SEASONAL = "seasonal_effects"
    }
}
