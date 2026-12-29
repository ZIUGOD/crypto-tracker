package com.example.crypto_tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig

/** The coins the user marked with a star, which the widget shows. Apart from the pinned ones, those of the notification. */
interface FavoriteCoinsStore {
    /** Null until favorites are stored for the first time; an empty set counts as stored. */
    fun load(): Set<String>?

    fun save(coinIds: Set<String>)

    /** True only the first time: whether to explain now what a star is for. */
    fun takeHint(): Boolean = false
}

/** @param onlyBitcoin Whether the user hides the other coins now. */
class FavoritePreferences(
    private val prefs: SharedPreferences,
    private val onlyBitcoin: () -> Boolean = { false }
) : FavoriteCoinsStore {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_FAVORITES, Context.MODE_PRIVATE),
        onlyBitcoin = { SimpleModePreferences(context).hides(HideablePart.OTHER_COINS) }
    )

    private fun stored(): Set<String>? = prefs.getStringSet(KEY_IDS, null)?.toSet()

    override fun load(): Set<String>? = stored()?.withoutHidden(onlyBitcoin())

    override fun save(coinIds: Set<String>) =
        prefs.edit().putStringSet(KEY_IDS, coinIds.withHiddenOf(stored().orEmpty(), onlyBitcoin())).apply()

    override fun takeHint(): Boolean {
        if (prefs.getBoolean(KEY_HINT_SHOWN, false)) return false
        prefs.edit().putBoolean(KEY_HINT_SHOWN, true).apply()
        return true
    }

    /**
     * Up to version 1.14 the widget showed the pinned coins. Once, they get a star where a widget would otherwise
     * change by itself, or where there is no favorite to show.
     *
     * @param pinned Null on a new installation, where nothing was chosen yet.
     */
    fun migrateWidget(pinned: Set<String>?, isWidgetPlaced: () -> Boolean) {
        if (prefs.getBoolean(KEY_WIDGET_MIGRATED, false)) return
        if (pinned != null && (load().isNullOrEmpty() || isWidgetPlaced())) save(load().orEmpty() + pinned)
        prefs.edit().putBoolean(KEY_WIDGET_MIGRATED, true).apply()
    }

    private companion object {
        const val KEY_IDS = "favorite_coin_ids"
        const val KEY_HINT_SHOWN = "favorite_hint_shown"
        const val KEY_WIDGET_MIGRATED = "widget_shows_favorites"
    }
}

/** Forgets everything with the process; the default for tests and previews. */
class InMemoryFavorites(private var coinIds: Set<String>? = null) : FavoriteCoinsStore {
    override fun load() = coinIds
    override fun save(coinIds: Set<String>) {
        this.coinIds = coinIds
    }
}
