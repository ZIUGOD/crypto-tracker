package com.example.crypto_tracker.ui.simple

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CurrencyBitcoin
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.ui.components.AppSwitch
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.PreferenceRow
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.components.switchHaptic

/**
 * The switch of the simple mode and, while it is on, what it hides: each choice hangs from the switch by a line, like the
 * answers in a comment thread. Every tap changes the app at once.
 */
@Composable
internal fun SimpleModeCard(simpleMode: SimpleModeState, shape: Shape) {
    val haptics = rememberHaptics()
    val isOn = simpleMode.isOn
    val line = MaterialTheme.colorScheme.outline
    GroupCard(shape = shape) {
        PreferenceRow(
            icon = Icons.Outlined.Spa,
            title = stringResource(R.string.simple_mode_title),
            description = stringResource(
                when {
                    !isOn -> R.string.simple_mode_description
                    simpleMode.chosen.isEmpty() -> R.string.simple_mode_nothing
                    else -> R.string.simple_mode_on
                }
            ),
            modifier = Modifier
                .toggleable(isOn, role = Role.Switch) {
                    haptics.perform(switchHaptic(it))
                    simpleMode.isOn = it
                }
                .then(if (isOn) Modifier.trunkFrom(TRUNK, AppConfig.Design.ICON_BADGE_SIZE_DP.dp / 2, line) else Modifier),
            trailing = { AppSwitch(isOn, onCheckedChange = null) }
        )
        AnimatedVisibility(
            visible = isOn,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) { Choices(simpleMode.chosen, simpleMode::choose, line) }
    }
}

@Composable
private fun Choices(chosen: Set<HideablePart>, onChoose: (Set<HideablePart>) -> Unit, line: Color) {
    val haptics = rememberHaptics()
    val coins = stringResource(R.string.hide_coins)
    Column(modifier = Modifier.padding(bottom = 8.dp)) {
        ChoiceRow(
            title = coins,
            modifier = Modifier.branch(TRUNK, isLast = false, line).trunkFrom(SUB_TRUNK, CONTROL / 2, line),
            start = SUB_TRUNK - CONTROL / 2
        ) {
            Icon(
                imageVector = Icons.Outlined.CurrencyBitcoin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(CONTROL)
            )
        }
        Column(modifier = Modifier.selectableGroup().semantics { contentDescription = coins }) {
            CoinChoice.entries.forEachIndexed { index, choice ->
                val isSelected = coinChoiceOf(chosen) == choice
                ChoiceRow(
                    title = stringResource(choice.title),
                    description = choice.description?.let { stringResource(it) },
                    modifier = Modifier
                        .selectable(isSelected, role = Role.RadioButton) {
                            if (!isSelected) haptics.perform(Haptic.SELECT)
                            onChoose(chosen.withCoins(choice))
                        }
                        .passing(TRUNK, line)
                        .branch(SUB_TRUNK, isLast = index == CoinChoice.entries.lastIndex, line),
                    start = SUB_TRUNK + BRANCH
                ) { RadioButton(selected = isSelected, onClick = null) }
            }
        }
        OTHER_PARTS.forEachIndexed { index, (part, title, description) ->
            val isHidden = part in chosen
            ChoiceRow(
                title = stringResource(title),
                description = description?.let { stringResource(it) },
                modifier = Modifier
                    .toggleable(isHidden, role = Role.Checkbox) {
                        haptics.perform(switchHaptic(it))
                        onChoose(if (it) chosen + part else chosen - part)
                    }
                    .branch(TRUNK, isLast = index == OTHER_PARTS.lastIndex, line),
                start = SUB_TRUNK - CONTROL / 2
            ) { Checkbox(checked = isHidden, onCheckedChange = null) }
        }
    }
}

/** [control] only shows the choice: the whole row takes the tap. */
@Composable
private fun ChoiceRow(
    title: String,
    modifier: Modifier,
    start: Dp,
    description: String? = null,
    control: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(modifier)
            .heightIn(min = 48.dp)
            .padding(start = start, end = 16.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        control()
        Column {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (description != null) Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** From the edge of the card to the line under the icon of the switch. */
private val TRUNK = 12.dp + AppConfig.Design.ICON_BADGE_SIZE_DP.dp / 2

/** From a line to what hangs from it. */
private val BRANCH = 20.dp

/** Radio buttons, checkboxes and the icon between them take the same room. */
private val CONTROL = 20.dp

/** The line under the icon of the coins. */
private val SUB_TRUNK = TRUNK + BRANCH + CONTROL / 2

/** Starts a line at [x] under an icon of radius [radius], down to the next row. */
private fun Modifier.trunkFrom(x: Dp, radius: Dp, color: Color) = drawBehind {
    drawLine(color, Offset(x.toPx(), size.height / 2 + radius.toPx()), Offset(x.toPx(), size.height), LINE.toPx())
}

/** A line at [x] that only goes by this row. */
private fun Modifier.passing(x: Dp, color: Color) = drawBehind {
    drawLine(color, Offset(x.toPx(), 0f), Offset(x.toPx(), size.height), LINE.toPx())
}

/** Hangs this row from the line at [x], which ends here when [isLast]. */
private fun Modifier.branch(x: Dp, isLast: Boolean, color: Color): Modifier =
    (if (isLast) this else passing(x, color)).drawBehind {
        val left = x.toPx()
        val middle = size.height / 2
        val bend = BEND.toPx()
        val path = Path().apply {
            moveTo(left, 0f)
            lineTo(left, middle - bend)
            quadraticTo(left, middle, left + bend, middle)
            lineTo((x + BRANCH - 4.dp).toPx(), middle)
        }
        drawPath(path, color, style = Stroke(LINE.toPx(), cap = StrokeCap.Round))
    }

private val LINE = AppConfig.News.THREAD_LINE_DP.dp
private val BEND = 10.dp

/** Which coins the app shows: one choice of three, so they never contradict each other. */
internal enum class CoinChoice(val part: HideablePart?, val title: Int, val description: Int? = null) {
    ALL(null, R.string.hide_coins_none),
    OWN(HideablePart.RANKING, R.string.hide_coins_ranking, R.string.hide_coins_ranking_description),
    BITCOIN(HideablePart.OTHER_COINS, R.string.hide_coins_others, R.string.hide_coins_others_description)
}

internal fun coinChoiceOf(hidden: Set<HideablePart>): CoinChoice = when {
    HideablePart.OTHER_COINS in hidden -> CoinChoice.BITCOIN
    HideablePart.RANKING in hidden -> CoinChoice.OWN
    else -> CoinChoice.ALL
}

internal fun Set<HideablePart>.withCoins(choice: CoinChoice): Set<HideablePart> =
    this - setOf(HideablePart.RANKING, HideablePart.OTHER_COINS) + setOfNotNull(choice.part)

private val OTHER_PARTS = listOf(
    Triple(HideablePart.NUMBERS, R.string.hide_numbers, R.string.hide_numbers_description),
    Triple(HideablePart.NEWS, R.string.hide_news, null),
    Triple(HideablePart.PORTFOLIO, R.string.hide_portfolio, null),
    Triple(HideablePart.ALERTS, R.string.hide_alerts, R.string.hide_alerts_description)
)
