package com.example.crypto_tracker.data.preferences

/**
 * Persistence contract for the coins the user pinned to the notification bar.
 * Lets ViewModels depend on an abstraction instead of SharedPreferences.
 */
interface PinnedCoinsStore {
    /** False until a selection is stored for the first time; an empty selection counts as stored. */
    fun hasSelection(): Boolean

    /** Pure read: never writes. */
    fun getSelectedCoinIds(): Set<String>

    /** Stores [coinIds], capped at the configured maximum. */
    fun setSelectedCoinIds(coinIds: Set<String>)
}

/** Remembers whether the Android notification permission was already asked for. */
interface NotificationPromptStore {
    fun wasPermissionRequested(): Boolean
    fun markPermissionRequested()

    companion object {
        /** Remembers nothing; the default for tests and previews. */
        val None = object : NotificationPromptStore {
            override fun wasPermissionRequested() = false
            override fun markPermissionRequested() = Unit
        }
    }
}
