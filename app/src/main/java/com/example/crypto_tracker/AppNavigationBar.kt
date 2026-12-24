package com.example.crypto_tracker

import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.rememberHaptics

/**
 * Material 3 navigation bar listing every [AppDestinations] entry, with the selected one marked by a
 * rounded indicator. Labels can be turned off in [AppConfig.Navigation].
 */
@Composable
fun AppNavigationBar(
    current: AppDestinations,
    onSelect: (AppDestinations) -> Unit,
    modifier: Modifier = Modifier
) {
    val showLabels = AppConfig.Navigation.SHOW_NAVIGATION_LABELS
    val haptics = rememberHaptics()
    ShortNavigationBar(modifier = modifier) {
        AppDestinations.entries.forEach { destination ->
            val label = stringResource(destination.labelRes)
            ShortNavigationBarItem(
                selected = destination == current,
                onClick = {
                    if (destination != current) haptics.perform(Haptic.NAVIGATE)
                    onSelect(destination)
                },
                icon = {
                    // The visible label already names the item to screen readers.
                    Icon(imageVector = destination.icon, contentDescription = if (showLabels) null else label)
                },
                label = if (showLabels) {
                    { Text(label) }
                } else null
            )
        }
    }
}
