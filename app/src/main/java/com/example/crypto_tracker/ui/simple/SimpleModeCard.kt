package com.example.crypto_tracker.ui.simple

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CurrencyBitcoin
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.crypto_tracker.R
import com.example.crypto_tracker.ui.components.SwitchCard
import com.example.crypto_tracker.ui.components.TreeIcon
import com.example.crypto_tracker.ui.components.TreeItem
import com.example.crypto_tracker.ui.components.SwitchTree
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.components.switchHaptic

/** The switch that makes the whole app about Bitcoin alone. */
@Composable
internal fun OnlyBitcoinCard(simpleMode: SimpleModeState, shape: Shape) = SwitchCard(
    icon = Icons.Outlined.CurrencyBitcoin,
    title = stringResource(R.string.only_bitcoin_title),
    description = stringResource(R.string.only_bitcoin_description),
    checked = simpleMode.onlyBitcoin,
    onCheckedChange = { simpleMode.onlyBitcoin = it },
    shape = shape
)

/**
 * The switch of the simple mode and, while it is on, what it hides: each choice hangs from the switch by a line, like the
 * answers in a comment thread. Every tap changes the app at once.
 */
@Composable
internal fun SimpleModeCard(simpleMode: SimpleModeState, shape: Shape) {
    val isOn = simpleMode.isOn
    // With Bitcoin alone there are no coins to choose among.
    val choosesCoins = !simpleMode.onlyBitcoin
    SwitchTree(
        icon = Icons.Outlined.Spa,
        title = stringResource(R.string.simple_mode_title),
        description = stringResource(
            when {
                !isOn -> R.string.simple_mode_description
                (if (choosesCoins) simpleMode.chosen else simpleMode.chosen - HideablePart.RANKING).isEmpty() -> R.string.simple_mode_nothing
                else -> R.string.simple_mode_on
            }
        ),
        checked = isOn,
        onCheckedChange = { simpleMode.isOn = it },
        shape = shape
    ) {
        if (choosesCoins) CoinChoices(simpleMode.chosen, simpleMode::choose)
        PartChoices(simpleMode.chosen, simpleMode::choose)
    }
}

@Composable
private fun CoinChoices(chosen: Set<HideablePart>, onChoose: (Set<HideablePart>) -> Unit) {
    val haptics = rememberHaptics()
    val coins = stringResource(R.string.hide_coins)
    TreeItem(title = coins, isLast = false, hasBranches = true, control = { TreeIcon(Icons.Outlined.CurrencyBitcoin) })
    Column(modifier = Modifier.selectableGroup().semantics { contentDescription = coins }) {
        CoinChoice.entries.forEachIndexed { index, choice ->
            val isSelected = coinChoiceOf(chosen) == choice
            TreeItem(
                title = stringResource(choice.title),
                description = choice.description?.let { stringResource(it) },
                isLast = index == CoinChoice.entries.lastIndex,
                level = 2,
                passesRoot = true,
                modifier = Modifier.selectable(isSelected, role = Role.RadioButton) {
                    if (!isSelected) haptics.perform(Haptic.SELECT)
                    onChoose(chosen.withCoins(choice))
                },
                control = { RadioButton(selected = isSelected, onClick = null) }
            )
        }
    }
}

@Composable
private fun PartChoices(chosen: Set<HideablePart>, onChoose: (Set<HideablePart>) -> Unit) {
    val haptics = rememberHaptics()
    OTHER_PARTS.forEachIndexed { index, (part, title, description) ->
        val isHidden = part in chosen
        TreeItem(
            title = stringResource(title),
            description = description?.let { stringResource(it) },
            isLast = index == OTHER_PARTS.lastIndex,
            modifier = Modifier.toggleable(isHidden, role = Role.Checkbox) {
                haptics.perform(switchHaptic(it))
                onChoose(if (it) chosen + part else chosen - part)
            },
            control = { Checkbox(checked = isHidden, onCheckedChange = null) }
        )
    }
}

/** Which coins the app shows: one choice of two, while it is not about Bitcoin alone. */
internal enum class CoinChoice(val part: HideablePart?, val title: Int, val description: Int? = null) {
    ALL(null, R.string.hide_coins_none),
    OWN(HideablePart.RANKING, R.string.hide_coins_ranking, R.string.hide_coins_ranking_description)
}

internal fun coinChoiceOf(hidden: Set<HideablePart>): CoinChoice =
    if (HideablePart.RANKING in hidden) CoinChoice.OWN else CoinChoice.ALL

internal fun Set<HideablePart>.withCoins(choice: CoinChoice): Set<HideablePart> =
    this - HideablePart.RANKING + setOfNotNull(choice.part)

private val OTHER_PARTS = listOf(
    Triple(HideablePart.NUMBERS, R.string.hide_numbers, R.string.hide_numbers_description),
    Triple(HideablePart.NEWS, R.string.hide_news, null),
    Triple(HideablePart.PORTFOLIO, R.string.hide_portfolio, null),
    Triple(HideablePart.ALERTS, R.string.hide_alerts, R.string.hide_alerts_description)
)
