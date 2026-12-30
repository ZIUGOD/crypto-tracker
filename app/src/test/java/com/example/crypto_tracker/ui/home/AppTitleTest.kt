package com.example.crypto_tracker.ui.home

import com.example.crypto_tracker.config.AppConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AppTitleTest {
    @Test
    fun theOrnamentStandsStillWithoutAnimations() = assertEquals(0f, swayAt(-1f))

    @Test
    fun theOrnamentRocksBothWaysWithoutFallingNorJumping() {
        val steps = (0..3_000).map { swayAt(it * 0.032f) }
        assertTrue(steps.any { it > 2f } && steps.any { it < -2f })
        assertTrue(steps.all { abs(it) < AppConfig.Effects.ORNAMENT_SWAY_DEGREES + AppConfig.Effects.ORNAMENT_SHAKE_DEGREES })
        assertTrue("no jump between two steps", steps.zipWithNext().all { (a, b) -> abs(a - b) < 5f })
    }
}
