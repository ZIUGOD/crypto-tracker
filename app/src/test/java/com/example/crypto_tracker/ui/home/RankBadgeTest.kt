package com.example.crypto_tracker.ui.home

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.theme.FallbackDarkColorScheme
import com.example.crypto_tracker.ui.theme.FallbackLightColorScheme
import com.example.crypto_tracker.ui.theme.toOled
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RankBadgeTest {

    private val top = AppConfig.Market.HIGHLIGHTED_TOP_COUNT

    @Test
    fun onlyTheTopRanksAreHighlighted() {
        assertTrue(isHighlightedRank(1))
        assertTrue(isHighlightedRank(top))
        assertFalse(isHighlightedRank(top + 1))
        assertFalse(isHighlightedRank(5_000))
        assertFalse("a coin without a rank", isHighlightedRank(0))
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    /** 4.5 is the WCAG minimum for small text. Wallpaper colors come from Android with these same roles. */
    @Test
    fun bothBadgesAreReadableInEveryTheme() {
        val themes: Map<String, ColorScheme> = mapOf(
            "light" to FallbackLightColorScheme,
            "dark" to FallbackDarkColorScheme,
            "oled" to FallbackDarkColorScheme.toOled()
        )
        themes.forEach { (name, colors) ->
            assertTrue("$name top", contrast(colors.primaryContainer, colors.onPrimaryContainer) >= 4.5f)
            assertTrue("$name others", contrast(colors.surfaceVariant, colors.onSurfaceVariant) >= 4.5f)
        }
    }
}
