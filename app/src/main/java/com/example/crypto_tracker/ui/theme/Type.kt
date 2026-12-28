package com.example.crypto_tracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** The native Material 3 type scale in the system font. */
val Typography = Typography()

/**
 * Styles for prices, percentages and market figures: the type scale with tabular digits, so numbers
 * keep their width when they update and line up with each other.
 */
object FinancialText {
    private fun TextStyle.tabular(weight: FontWeight = FontWeight.Medium) =
        copy(fontWeight = weight, fontFeatureSettings = "tnum")

    val Price: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.titleMedium.tabular()
    val Change: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelMedium.tabular()
    val Stat: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.bodyMedium.tabular()
    val Rank: TextStyle
        @Composable @ReadOnlyComposable get() = MaterialTheme.typography.labelMedium.tabular()
}

/** Credit to the source of the data. 10 is the smallest size CoinGecko's terms allow. */
val CreditText = TextStyle(fontSize = 10.sp, lineHeight = 14.sp)
