package com.example.crypto_tracker.ui.effects

import com.example.crypto_tracker.config.AppConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FireworksTest {
    private val period = AppConfig.Effects.FIREWORK_SECONDS

    @Test
    fun theLaunchersTakeTurns() {
        assertNotNull(Launcher(0).at(0f))
        assertNull(Launcher(1).at(0f))
        assertNotNull(Launcher(1).at(period))
    }

    @Test
    fun aFireworkStaysTheSameUntilTheNextOne() {
        val launcher = Launcher(0)
        val (first, _) = launcher.at(0.1f)!!
        val (same, age) = launcher.at(period - 0.1f)!!
        val (next, newAge) = launcher.at(period + 0.1f)!!
        assertSame(first, same)
        assertEquals(period - 0.1f, age, 0.001f)
        assertNotSame(first, next)
        assertEquals(0.1f, newAge, 0.001f)
    }

    @Test
    fun everyBurstIsOnTheUpperPartOfTheScreen() {
        repeat(200) { number ->
            val (firework, _) = Launcher(0).at(number * period + 1f)!!
            assertTrue(firework.x in 0.1f..0.9f)
            assertTrue(firework.top in 0.1f..0.5f)
        }
    }
}
