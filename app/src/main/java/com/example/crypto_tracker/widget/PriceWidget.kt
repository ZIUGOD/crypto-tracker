package com.example.crypto_tracker.widget

/** Contract for the home-screen widget with the favorite coins. It only shows saved prices; [WidgetSync] fetches them. */
interface PriceWidget {
    /** Whether the user put at least one on the home screen; the others do nothing otherwise. */
    fun isPlaced(): Boolean

    /** Draws it again from the saved prices, favorites and language. Returns at once. */
    fun update()

    /** Asks for new prices now, for example in another currency. */
    fun refreshPrices() = Unit

    /** The user changed the favorites: also asks for new prices only while there are some. */
    fun onCoinsChanged() = update()

    /** The same, but returns only when it is drawn, for background work whose process may end right after. */
    suspend fun updateAndWait() = update()

    /** No widget; the default for tests and previews. */
    object None : PriceWidget {
        override fun isPlaced() = false
        override fun update() = Unit
    }
}
