package com.example.crypto_tracker

import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.tour.TourStep
import com.example.crypto_tracker.ui.tour.tourTarget

/**
 * Room the floating bar takes at the bottom of a screen, which goes on behind it. Whatever scrolls ends this much earlier,
 * and whatever sits at the bottom is raised by it.
 */
val LocalBarRoom = compositionLocalOf { 0.dp }

/** Room to leave after the last thing of a screen that scrolls. */
@Composable
fun screenEndRoom(): Dp = LocalBarRoom.current + AppConfig.Design.SCREEN_MARGIN_DP.dp

/**
 * A floating bar only as wide as what it shows: an icon for every [AppDestinations] entry that is not [hidden], and the
 * name of the open one. It grows and shrinks as the user changes screens or hides parts of the app.
 */
@Composable
fun AppNavigationBar(
    current: AppDestinations,
    onSelect: (AppDestinations) -> Unit,
    hidden: Set<HideablePart>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(horizontal = 8.dp)
            .padding(top = 8.dp, bottom = AppConfig.Navigation.BAR_MARGIN_DP.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHighest, shadowElevation = 6.dp) {
            Row(modifier = Modifier.padding(6.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                AppDestinations.entries.forEach { destination ->
                    AnimatedVisibility(
                        visible = destination.part == null || destination.part !in hidden,
                        enter = expandHorizontally(WidthSpec) + fadeIn(),
                        exit = shrinkHorizontally(WidthSpec) + fadeOut()
                    ) { Tab(destination, isOpen = destination == current, onSelect = { onSelect(destination) }) }
                }
            }
        }
    }
}

@Composable
private fun Tab(destination: AppDestinations, isOpen: Boolean, onSelect: () -> Unit) {
    val haptics = rememberHaptics()
    val label = stringResource(destination.labelRes)
    val open = MaterialTheme.colorScheme.secondaryContainer
    val color by animateColorAsState(if (isOpen) open else open.copy(alpha = 0f), label = "tab")
    Row(
        modifier = when (destination) {
            AppDestinations.PORTFOLIO -> Modifier.tourTarget(TourStep.PORTFOLIO)
            AppDestinations.SETTINGS -> Modifier.tourTarget(TourStep.START_HERE)
            else -> Modifier
        }
            .clip(CircleShape)
            .background(color)
            .selectable(isOpen, role = Role.Tab) {
                if (!isOpen) haptics.perform(Haptic.NAVIGATE)
                onSelect()
            }
            .height(AppConfig.Navigation.TAB_HEIGHT_DP.dp)
            // An icon alone makes a tab as wide as it is tall.
            .padding(horizontal = ((AppConfig.Navigation.TAB_HEIGHT_DP - AppConfig.Navigation.ICON_SIZE_DP) / 2).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavigationIcon(destination, isOpen, contentDescription = label)
        AnimatedVisibility(
            visible = isOpen,
            enter = expandHorizontally(WidthSpec) + fadeIn(),
            exit = shrinkHorizontally(WidthSpec) + fadeOut()
        ) {
            val density = LocalDensity.current
            val fontScale = density.fontScale.coerceAtMost(AppConfig.Navigation.LABEL_MAX_FONT_SCALE)
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    // The icon already names the tab to screen readers.
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp).clearAndSetSemantics {}
                )
            }
        }
    }
}

/** Quick, with a slight overshoot. The tab that opens and the one that closes move together. */
private val WidthSpec = spring<IntSize>(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)
