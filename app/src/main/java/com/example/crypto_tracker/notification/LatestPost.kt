package com.example.crypto_tracker.notification

/**
 * Lets only the newest request reach the screen. Drawing a notification takes a moment, and meanwhile a newer one
 * may be asked for, or all of them called off; the older one must then not appear on top.
 */
internal class LatestPost {
    private var newest = 0

    /** Number of the newest request so far. */
    @Synchronized
    fun current(): Int = newest

    /** Starts a request, which makes every earlier one old, and runs [action] in the same step. */
    @Synchronized
    fun begin(action: () -> Unit = {}): Int {
        newest++
        action()
        return newest
    }

    /** Runs [action] only if [request] is still the newest one. */
    @Synchronized
    fun finish(request: Int, action: () -> Unit) {
        if (request == newest) action()
    }
}
