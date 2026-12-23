package com.example.crypto_tracker.update

import com.google.android.play.core.install.model.UpdateAvailability
import org.junit.Assert.assertEquals
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun playAnswersBecomeAStatus() {
        assertEquals(VersionStatus.UP_TO_DATE, versionStatus(UpdateAvailability.UPDATE_NOT_AVAILABLE))
        assertEquals(VersionStatus.UPDATE_AVAILABLE, versionStatus(UpdateAvailability.UPDATE_AVAILABLE))
        assertEquals(
            VersionStatus.UPDATE_AVAILABLE,
            versionStatus(UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS)
        )
        assertEquals(VersionStatus.UNKNOWN, versionStatus(UpdateAvailability.UNKNOWN))
    }
}
