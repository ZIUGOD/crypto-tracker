package com.example.crypto_tracker.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.alerts.isWrongPriceInput
import com.example.crypto_tracker.alerts.parsePriceInput
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.format.formatPercent
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.PreferenceRow
import com.example.crypto_tracker.ui.components.SwitchCard
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.rememberHaptics

/** Switch for the alert of big moves and, while it is on, the change that sets it off: a suggested one or any other. */
@Composable
internal fun MoveAlertSection(
    enabled: Boolean,
    percent: Double,
    onEnabledChange: (Boolean) -> Unit,
    onPercentSelected: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val locale = appLocale()
    CardGroup(modifier) {
        SwitchCard(
            icon = Icons.Outlined.SwapVert,
            title = stringResource(R.string.move_title),
            description = stringResource(R.string.move_description, formatPercent(percent, locale)),
            checked = enabled,
            onCheckedChange = onEnabledChange,
            shape = groupedShape(0, if (enabled) 2 else 1)
        )
        AnimatedVisibility(
            visible = enabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            GroupCard(shape = groupedShape(1, 2)) {
                PreferenceRow(
                    icon = Icons.Outlined.Percent,
                    title = stringResource(R.string.move_percent_title),
                    description = stringResource(R.string.move_percent_description)
                )
                PercentChips(percent, onPercentSelected, Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp))
            }
        }
    }
}

@Composable
private fun PercentChips(percent: Double, onSelected: (Double) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val locale = appLocale()
    val isOther = percent !in AppConfig.MoveAlerts.PERCENT_OPTIONS
    var typing by rememberSaveable { mutableStateOf(false) }

    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppConfig.MoveAlerts.PERCENT_OPTIONS.forEach { option ->
            FilterChip(
                selected = option == percent,
                onClick = {
                    haptics.perform(Haptic.SELECT)
                    onSelected(option)
                },
                label = { Text(formatPercent(option, locale)) }
            )
        }
        val other = stringResource(R.string.move_percent_other)
        FilterChip(
            selected = isOther,
            onClick = { typing = true },
            label = { Text(if (isOther) "$other: ${formatPercent(percent, locale)}" else other) }
        )
    }

    if (typing) {
        PercentDialog(
            onSelected = {
                typing = false
                haptics.perform(Haptic.CONFIRM)
                onSelected(it)
            },
            onDismiss = { typing = false }
        )
    }
}

@Composable
private fun PercentDialog(onSelected: (Double) -> Unit, onDismiss: () -> Unit) {
    val locale = appLocale()
    var text by rememberSaveable { mutableStateOf("") }
    val typed = parsePriceInput(text, locale, max = AppConfig.MoveAlerts.MAX_PERCENT)
        ?.takeIf { it >= AppConfig.MoveAlerts.MIN_PERCENT }
    // "1" may be the beginning of "15": too little is only wrong for who says it is ready.
    var isDone by remember(text) { mutableStateOf(false) }
    val isWrong = isWrongPriceInput(text, locale, max = AppConfig.MoveAlerts.MAX_PERCENT)
    val save = {
        isDone = true
        if (typed != null) onSelected(typed)
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.move_percent_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                suffix = { Text("%") },
                singleLine = true,
                isError = isWrong || isDone && typed == null,
                supportingText = {
                    Text(
                        stringResource(
                            R.string.move_percent_range,
                            formatPercent(AppConfig.MoveAlerts.MIN_PERCENT, locale),
                            formatPercent(AppConfig.MoveAlerts.MAX_PERCENT, locale)
                        )
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        },
        confirmButton = { TextButton(onClick = save, enabled = typed != null) { Text(stringResource(R.string.dialog_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) } }
    )
}
