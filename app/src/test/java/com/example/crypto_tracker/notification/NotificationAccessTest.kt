package com.example.crypto_tracker.notification

import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationAccessTest {

    @Test
    fun appSwitchedOff_isBlockedWhateverTheChannelSays() {
        assertEquals(
            NotificationAccess.APP_BLOCKED,
            resolveNotificationAccess(appEnabled = false, channelImportance = NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    @Test
    fun channelSwitchedOff_isBlocked() {
        assertEquals(
            NotificationAccess.CHANNEL_BLOCKED,
            resolveNotificationAccess(appEnabled = true, channelImportance = NotificationManager.IMPORTANCE_NONE)
        )
    }

    @Test
    fun enabledAppWithALowOrMissingChannel_isAllowed() {
        assertEquals(
            NotificationAccess.ALLOWED,
            resolveNotificationAccess(appEnabled = true, channelImportance = NotificationManager.IMPORTANCE_LOW)
        )
        assertEquals(NotificationAccess.ALLOWED, resolveNotificationAccess(appEnabled = true, channelImportance = null))
    }
}
