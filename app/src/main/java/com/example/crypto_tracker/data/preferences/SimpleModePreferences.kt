package com.example.crypto_tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig

/** What the user can take out of the app in the simple mode. */
enum class HideablePart { OTHER_COINS, NEWS, PORTFOLIO, ALERTS }

/**
 * Whether the app shows less, for people who are new to crypto, and what it leaves out altogether. Off until the user
 * switches it on. A hidden part does not run either: whoever fetches or notifies asks [hides] first. What the user
 * saved in it stays.
 */
class SimpleModePreferences(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_THEME, Context.MODE_PRIVATE)
    )

    var isOn: Boolean
        get() = prefs.getBoolean(KEY_ON, false)
        set(value) = prefs.edit().putBoolean(KEY_ON, value).apply()

    /** What to hide while the mode is on. */
    var chosen: Set<HideablePart>
        get() {
            val names = prefs.getStringSet(KEY_HIDDEN, null).orEmpty()
            return HideablePart.entries.filterTo(LinkedHashSet()) { it.name in names }
        }
        set(value) = prefs.edit().putStringSet(KEY_HIDDEN, value.mapTo(HashSet()) { it.name }).apply()

    fun hides(part: HideablePart): Boolean = isOn && part in chosen

    private companion object {
        const val KEY_ON = "simple_mode"
        const val KEY_HIDDEN = "simple_mode_hidden"
    }
}

/** Of the coins the user chose, those the app works with now. */
internal fun Set<String>.withoutHidden(onlyBitcoin: Boolean): Set<String> =
    if (onlyBitcoin) filterTo(LinkedHashSet()) { it == AppConfig.Market.BITCOIN_ID } else this

/** What to save after a change made while the others were hidden: they were not on screen, so they stay chosen. */
internal fun Set<String>.withHiddenOf(stored: Set<String>, onlyBitcoin: Boolean): Set<String> =
    if (onlyBitcoin) this + (stored - AppConfig.Market.BITCOIN_ID) else this
