package com.example.crypto_tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig

/** What the user can take out of the app in the simple mode. */
enum class HideablePart {
    /** The ranking in the list of Home, but for Bitcoin and the coins of the user. The others stay a tap away. */
    RANKING,

    /** Every coin but Bitcoin, in the whole app. Hidden by a choice of its own, [SimpleModePreferences.onlyBitcoin]. */
    OTHER_COINS,

    /** The summary of the market, the market numbers of a coin and its longer charts. */
    NUMBERS,
    NEWS,
    PORTFOLIO,
    ALERTS
}

/**
 * What the user takes out of the app: every coin but Bitcoin, by a switch of its own, and the parts marked under the
 * switch of the simple mode, while that is on. A hidden part does not run either: whoever fetches or notifies asks
 * [hides] first. What the user saved in it stays.
 */
class SimpleModePreferences(private val prefs: SharedPreferences) {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_THEME, Context.MODE_PRIVATE)
    )

    init {
        // Up to version 1.19 "only Bitcoin" was one of the choices of the simple mode, and counted while that was on.
        val marked = prefs.getStringSet(KEY_HIDDEN, null).orEmpty()
        if (HideablePart.OTHER_COINS.name in marked && !prefs.contains(KEY_ONLY_BITCOIN)) {
            prefs.edit()
                .putBoolean(KEY_ONLY_BITCOIN, isOn)
                .putStringSet(KEY_HIDDEN, marked - HideablePart.OTHER_COINS.name)
                .apply()
        }
    }

    /** Whether the whole app is about Bitcoin alone, with the simple mode on or off. */
    var onlyBitcoin: Boolean
        get() = prefs.getBoolean(KEY_ONLY_BITCOIN, false)
        set(value) = prefs.edit().putBoolean(KEY_ONLY_BITCOIN, value).apply()

    /** Whether the simple mode is on. */
    var isOn: Boolean
        get() = prefs.getBoolean(KEY_ON, false)
        set(value) = prefs.edit().putBoolean(KEY_ON, value).apply()

    /** What to hide while the simple mode is on: a gentle start until the user picks, the same it hid before there was a choice. */
    var chosen: Set<HideablePart>
        get() {
            val names = prefs.getStringSet(KEY_HIDDEN, null) ?: return FIRST_CHOICE
            return HideablePart.entries.filterTo(LinkedHashSet()) { it.name in names }
        }
        set(value) = prefs.edit().putStringSet(KEY_HIDDEN, value.mapTo(HashSet()) { it.name }).apply()

    fun hides(part: HideablePart): Boolean = part in hiddenParts(onlyBitcoin, isOn, chosen)

    private companion object {
        const val KEY_ONLY_BITCOIN = "only_bitcoin"
        const val KEY_ON = "simple_mode"
        const val KEY_HIDDEN = "simple_mode_hidden"
        val FIRST_CHOICE = setOf(HideablePart.RANKING, HideablePart.NUMBERS)
    }
}

internal fun hiddenParts(onlyBitcoin: Boolean, isSimple: Boolean, chosen: Set<HideablePart>): Set<HideablePart> =
    (if (isSimple) chosen else emptySet()) + setOfNotNull(HideablePart.OTHER_COINS.takeIf { onlyBitcoin })

/** Of the coins the user chose, those the app works with now. */
internal fun Set<String>.withoutHidden(onlyBitcoin: Boolean): Set<String> =
    if (onlyBitcoin) filterTo(LinkedHashSet()) { it == AppConfig.Market.BITCOIN_ID } else this

/** What to save after a change made while the others were hidden: they were not on screen, so they stay chosen. */
internal fun Set<String>.withHiddenOf(stored: Set<String>, onlyBitcoin: Boolean): Set<String> =
    if (onlyBitcoin) this + (stored - AppConfig.Market.BITCOIN_ID) else this
