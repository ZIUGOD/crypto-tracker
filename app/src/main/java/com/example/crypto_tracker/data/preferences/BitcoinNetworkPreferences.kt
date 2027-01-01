package com.example.crypto_tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig

/** Whether the network section of the Bitcoin Home is open. Closed, nothing is asked for. Open until the user closes it. */
class BitcoinNetworkPreferences(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_THEME, Context.MODE_PRIVATE)
    )

    var isOpen: Boolean
        get() = prefs.getBoolean(KEY_OPEN, true)
        set(value) = prefs.edit().putBoolean(KEY_OPEN, value).apply()

    private companion object {
        const val KEY_OPEN = "bitcoin_network_open"
    }
}
