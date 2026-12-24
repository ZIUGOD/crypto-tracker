package com.example.crypto_tracker.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.rememberHaptics
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

private class WelcomeBlock(
    val icon: ImageVector,
    val title: String,
    val text: String,
    val container: Color,
    val content: Color
)

@Composable
private fun welcomeBlocks(): List<WelcomeBlock> = with(MaterialTheme.colorScheme) {
    listOf(
        WelcomeBlock(
            Icons.AutoMirrored.Outlined.ShowChart,
            stringResource(R.string.welcome_prices_title),
            stringResource(
                R.string.welcome_prices_text,
                TimeUnit.MILLISECONDS.toMinutes(AppConfig.Timing.UI_POLLING_INTERVAL_MS).toInt()
            ),
            primaryContainer,
            onPrimaryContainer
        ),
        WelcomeBlock(
            Icons.Outlined.Lock,
            stringResource(R.string.welcome_data_title),
            stringResource(R.string.welcome_data_text),
            secondaryContainer,
            onSecondaryContainer
        ),
        WelcomeBlock(
            Icons.Outlined.Notifications,
            stringResource(R.string.welcome_notifications_title),
            stringResource(R.string.welcome_notifications_text),
            tertiaryContainer,
            onTertiaryContainer
        ),
        WelcomeBlock(
            Icons.AutoMirrored.Outlined.Article,
            stringResource(R.string.welcome_news_title),
            stringResource(R.string.welcome_news_text, AppConfig.News.SOURCE_NAME),
            surfaceVariant,
            onSurfaceVariant
        )
    )
}

/**
 * How the app works, in four short blocks told apart by color. Shown on the first start and again from Settings.
 *
 * @param firstTime On the first start the button waits [AppConfig.Onboarding.BUTTON_DELAY_MS], so the screen is not
 * dismissed by a stray tap; reopened from Settings it can be closed right away.
 */
@Composable
fun WelcomeScreen(firstTime: Boolean, onDone: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = AppConfig.Design.MAX_CONTENT_WIDTH_DP.dp)
                    .fillMaxSize()
                    .padding(horizontal = AppConfig.Design.SCREEN_MARGIN_DP.dp)
            ) {
                // Only the blocks scroll: the button stays in view with large fonts and small screens.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(if (firstTime) R.string.welcome_title else R.string.welcome_reopen),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .padding(start = 4.dp, bottom = 12.dp)
                            .semantics { heading() }
                    )
                    welcomeBlocks().forEach { BlockCard(it) }
                }
                DoneButton(firstTime, onDone)
            }
        }
    }
}

@Composable
private fun BlockCard(block: WelcomeBlock) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = groupedShape(0, 1),
        color = block.container,
        contentColor = block.content
    ) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(imageVector = block.icon, contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = block.title, style = MaterialTheme.typography.titleMedium)
                Text(text = block.text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** While the button waits, a bar above it fills up, so it does not look broken. */
@Composable
private fun DoneButton(firstTime: Boolean, onDone: () -> Unit) {
    var ready by rememberSaveable { mutableStateOf(!firstTime) }
    val progress = remember { Animatable(0f) }
    val haptics = rememberHaptics()

    // The wait is timed on its own: with animations off in Android the bar would be full at once.
    LaunchedEffect(Unit) {
        if (!ready) {
            delay(AppConfig.Onboarding.BUTTON_DELAY_MS)
            ready = true
        }
    }
    LaunchedEffect(Unit) {
        if (!ready) progress.animateTo(1f, tween(AppConfig.Onboarding.BUTTON_DELAY_MS.toInt(), easing = LinearEasing))
    }

    val label = stringResource(if (firstTime) R.string.welcome_start else R.string.welcome_close)
    val waiting = stringResource(R.string.welcome_start_waiting)
    Column(modifier = Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LinearProgressIndicator(
            progress = { progress.value },
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (ready) 0f else 1f) // Keeps its space, so nothing jumps
                .clearAndSetSemantics {}
        )
        Button(
            onClick = {
                haptics.perform(Haptic.CONFIRM)
                onDone()
            },
            enabled = ready,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = if (ready) label else waiting }
        ) {
            Text(label)
        }
    }
}
