package com.example.crypto_tracker.widget

/** Contract for the home-screen widget with the pinned coins. It only shows saved prices and never fetches any. */
interface PriceWidget {
    /** Whether the user put at least one on the home screen; the others do nothing otherwise. */
    fun isPlaced(): Boolean

    /** Draws it again from the saved prices, pins and language. Returns at once. */
    fun update()

    /** The same, but returns only when it is drawn, for background work whose process may end right after. */
    suspend fun updateAndWait() = update()

    /** No widget; the default for tests and previews. */
    object None : PriceWidget {
        override fun isPlaced() = false
        override fun update() = Unit
    }
}
