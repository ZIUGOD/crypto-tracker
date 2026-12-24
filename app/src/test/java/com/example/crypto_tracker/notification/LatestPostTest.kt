package com.example.crypto_tracker.notification

import org.junit.Assert.assertEquals
import org.junit.Test

class LatestPostTest {

    private val latest = LatestPost()
    private val screen = mutableListOf<String>()

    @Test
    fun theNewestRequestIsShown() {
        val request = latest.begin()
        latest.finish(request) { screen += "prices" }

        assertEquals(listOf("prices"), screen)
    }

    @Test
    fun aRequestStillBeingDrawnDoesNotCoverANewerOne() {
        val slow = latest.begin()
        val quick = latest.begin()
        latest.finish(quick) { screen += "new" }
        latest.finish(slow) { screen += "old" }

        assertEquals(listOf("new"), screen)
    }

    @Test
    fun aRequestStillBeingDrawnDoesNotBringBackARemovedNotification() {
        val drawing = latest.begin()
        latest.begin { screen.clear() } // cancel()
        latest.finish(drawing) { screen += "prices" }

        assertEquals(emptyList<String>(), screen)
    }
}
