package com.example.crypto_tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig

/** The coins the user marked with a star. Apart from the pinned ones, which are few because they fill a notification. */
interface FavoriteCoinsStore {
    /** Null until favorites are stored for the first time; an empty set counts as stored. */
    fun load(): Set<String>?

    fun save(coinIds: Set<String>)
}

class FavoritePreferences(private val prefs: SharedPreferences) : FavoriteCoinsStore {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_FAVORITES, Context.MODE_PRIVATE)
    )

    override fun load(): Set<String>? = prefs.getStringSet(KEY_IDS, null)?.toSet()

    override fun save(coinIds: Set<String>) = prefs.edit().putStringSet(KEY_IDS, coinIds).apply()

    private companion object {
        const val KEY_IDS = "favorite_coin_ids"
    }
}

/** Forgets everything with the process; the default for tests and previews. */
class InMemoryFavorites(private var coinIds: Set<String>? = null) : FavoriteCoinsStore {
    override fun load() = coinIds
    override fun save(coinIds: Set<String>) {
        this.coinIds = coinIds
    }
}
