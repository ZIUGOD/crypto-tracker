package com.example.crypto_tracker.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.simple.SimpleModeState
import java.util.concurrent.TimeUnit

private class WelcomeBlock(
    val icon: ImageVector,
    val title: String,
    val text: String,
    val container: Color,
    val content: Color
)

@Composable
private fun welcomeBlocks(hidesNews: Boolean, onlyBitcoin: Boolean): List<WelcomeBlock> = with(MaterialTheme.colorScheme) {
    listOfNotNull(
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
            stringResource(if (onlyBitcoin) R.string.welcome_notifications_text_bitcoin else R.string.welcome_notifications_text),
            tertiaryContainer,
            onTertiaryContainer
        ),
        WelcomeBlock(
            Icons.AutoMirrored.Outlined.Article,
            stringResource(R.string.welcome_news_title),
            stringResource(R.string.welcome_news_text, AppConfig.News.editionFor(AppLanguage.fromTag(appLocale().toLanguageTag())).sourceName),
            surfaceVariant,
            onSurfaceVariant
        ).takeUnless { hidesNews }
    )
}

/**
 * A word of thanks and how the app works, in a few short blocks told apart by color. Shown on the first start and again from Settings.
 *
 * @param firstTime On the first start the buttons wait [AppConfig.Onboarding.BUTTON_DELAY_MS], so the screen is not
 * dismissed by a stray tap; reopened from Settings it can be closed right away.
 * @param simpleMode On the first start it asks here which coins to follow, and the answer counts at once.
 * @param onTour Closes it and shows the app step by step; [onDone] only closes it.
 */
@Composable
fun WelcomeScreen(firstTime: Boolean, simpleMode: SimpleModeState, onTour: () -> Unit, onDone: () -> Unit) {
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
                    Column(
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(if (firstTime) R.string.welcome_title else R.string.welcome_reopen),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = stringResource(R.string.welcome_thanks),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (firstTime) CoinsQuestion(simpleMode.onlyBitcoin, onAnswer = { simpleMode.onlyBitcoin = it })
                    welcomeBlocks(HideablePart.NEWS in simpleMode.hidden, simpleMode.onlyBitcoin).forEach { BlockCard(it) }
                }
                WelcomeButtons(firstTime, onTour, onDone)
            }
        }
    }
}

/** Every coin, unless the user wants only Bitcoin. Nobody has to answer it: every coin is already marked. */
@Composable
private fun CoinsQuestion(onlyBitcoin: Boolean, onAnswer: (Boolean) -> Unit) {
    val haptics = rememberHaptics()
    GroupCard(shape = groupedShape(0, 1)) {
        Column(modifier = Modifier.padding(vertical = 16.dp)) {
            Text(
                text = stringResource(R.string.welcome_coins_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() }
            )
            Column(modifier = Modifier.selectableGroup().padding(vertical = 4.dp)) {
                listOf(
                    Triple(false, R.string.welcome_coins_all, R.string.welcome_coins_all_text),
                    Triple(true, R.string.welcome_coins_bitcoin, R.string.welcome_coins_bitcoin_text)
                ).forEach { (answer, title, text) ->
                    val isSelected = answer == onlyBitcoin
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(isSelected, role = Role.RadioButton) {
                                if (!isSelected) haptics.perform(Haptic.SELECT)
                                onAnswer(answer)
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = isSelected, onClick = null)
                        Column {
                            Text(text = stringResource(title), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = stringResource(text),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Text(
                text = stringResource(R.string.welcome_coins_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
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

/**
 * The tour of the app, or going on without it. While they wait, the first one fills up from side to side, so it is
 * plain when they will work.
 */
@Composable
private fun WelcomeButtons(firstTime: Boolean, onTour: () -> Unit, onDone: () -> Unit) {
    var ready by rememberSaveable { mutableStateOf(!firstTime) }
    var progress by remember { mutableFloatStateOf(0f) }
    val haptics = rememberHaptics()

    // Counted in frames and not with an animation, which would be over at once with animations off in Android.
    LaunchedEffect(Unit) {
        if (ready) return@LaunchedEffect
        val start = withFrameMillis { it }
        while (progress < 1f) {
            progress = withFrameMillis { (it - start).toFloat() / AppConfig.Onboarding.BUTTON_DELAY_MS }.coerceAtMost(1f)
        }
        ready = true
    }

    val label = stringResource(R.string.welcome_tour)
    val waiting = stringResource(R.string.welcome_tour_waiting)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val fill = MaterialTheme.colorScheme.primaryContainer
    Column(modifier = Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Button(
            onClick = {
                haptics.perform(Haptic.CONFIRM)
                onTour()
            },
            enabled = ready,
            // While it waits, the button itself is see-through: the track and the filling are drawn behind it.
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = Color.Transparent,
                disabledContentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(ButtonDefaults.shape)
                .drawBehind {
                    if (!ready) {
                        drawRect(track)
                        drawRect(fill, size = Size(size.width * progress, size.height))
                    }
                }
                .semantics { contentDescription = if (ready) label else waiting }
        ) {
            Text(label)
        }
        TextButton(onClick = onDone, enabled = ready, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(if (firstTime) R.string.welcome_skip_tour else R.string.welcome_close))
        }
    }
}
