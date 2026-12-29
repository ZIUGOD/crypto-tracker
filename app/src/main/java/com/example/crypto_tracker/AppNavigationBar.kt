package com.example.crypto_tracker

import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.tour.TourStep
import com.example.crypto_tracker.ui.tour.tourTarget

/**
 * Material 3 navigation bar listing every [AppDestinations] entry that is not [hidden], with the selected one marked by a
 * rounded indicator. Labels can be turned off in [AppConfig.Navigation].
 */
@Composable
fun AppNavigationBar(
    current: AppDestinations,
    onSelect: (AppDestinations) -> Unit,
    hidden: Set<HideablePart>,
    modifier: Modifier = Modifier
) {
    val showLabels = AppConfig.Navigation.SHOW_NAVIGATION_LABELS
    val haptics = rememberHaptics()
    ShortNavigationBar(modifier = modifier) {
        AppDestinations.entries.filter { it.part == null || it.part !in hidden }.forEach { destination ->
            val label = stringResource(destination.labelRes)
            ShortNavigationBarItem(
                modifier = when (destination) {
                    AppDestinations.PORTFOLIO -> Modifier.tourTarget(TourStep.PORTFOLIO)
                    AppDestinations.SETTINGS -> Modifier.tourTarget(TourStep.START_HERE)
                    else -> Modifier
                },
                selected = destination == current,
                onClick = {
                    if (destination != current) haptics.perform(Haptic.NAVIGATE)
                    onSelect(destination)
                },
                icon = {
                    // The visible label already names the item to screen readers.
                    NavigationIcon(destination, destination == current, contentDescription = if (showLabels) null else label)
                },
                label = if (showLabels) {
                    {
                        val density = LocalDensity.current
                        val fontScale = density.fontScale.coerceAtMost(AppConfig.Navigation.LABEL_MAX_FONT_SCALE)
                        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else null
            )
        }
    }
}
