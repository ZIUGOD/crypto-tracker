package com.example.crypto_tracker.ads

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig

/** The hours without ads the user earns with one video. It lives on this phone only. */
class AdFreePass(private val prefs: SharedPreferences, private val now: () -> Long = System::currentTimeMillis) {
    constructor(context: Context) :
        this(context.getSharedPreferences(AppConfig.Storage.PREF_NAME_AD_FREE, Context.MODE_PRIVATE))

    /** Time left, or 0. Never more than one pass, so a clock set back does not make it last longer than it should. */
    fun remainingMs(): Long =
        (prefs.getLong(KEY_UNTIL, 0L) - now()).takeIf { it in 1..AppConfig.Ads.AD_FREE_MS } ?: 0L

    fun start() = prefs.edit().putLong(KEY_UNTIL, now() + AppConfig.Ads.AD_FREE_MS).apply()

    private companion object {
        const val KEY_UNTIL = "until"
    }
}
