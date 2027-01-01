package com.example.crypto_tracker.ui.settings

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.example.crypto_tracker.R
import com.example.crypto_tracker.ui.components.TreeIcon
import com.example.crypto_tracker.ui.components.TreeItem
import com.example.crypto_tracker.ui.components.SwitchTree
import com.example.crypto_tracker.format.formatTimeOfDay
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.simple.textFor

/** Switch for the daily summary and, while it is on, the time it comes. */
@Composable
internal fun DailySummarySection(
    enabled: Boolean,
    minuteOfDay: Int,
    onEnabledChange: (Boolean) -> Unit,
    onTimeSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    CardGroup(modifier) {
        SwitchTree(
            icon = Icons.Outlined.Today,
            title = stringResource(R.string.summary_title),
            description = stringResource(textFor(R.string.summary_description, R.string.summary_description_bitcoin)),
            checked = enabled,
            onCheckedChange = onEnabledChange
        ) {
            TreeItem(
                title = stringResource(R.string.summary_time_title),
                description = stringResource(
                    R.string.summary_time_description,
                    formatTimeOfDay(minuteOfDay, is24Hour, appLocale())
                ),
                isLast = true,
                modifier = Modifier.clickable(role = Role.Button) { choosing = true },
                trailing = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                control = { TreeIcon(Icons.Outlined.Schedule) }
            )
        }
    }
    if (choosing) {
        TimeDialog(
            minuteOfDay = minuteOfDay,
            is24Hour = is24Hour,
            onSelected = {
                choosing = false
                onTimeSelected(it)
            },
            onDismiss = { choosing = false }
        )
    }
}

/** Typed rather than picked on a dial, which does not fit a phone in landscape. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(minuteOfDay: Int, is24Hour: Boolean, onSelected: (Int) -> Unit, onDismiss: () -> Unit) {
    val time = rememberTimePickerState(minuteOfDay / 60, minuteOfDay % 60, is24Hour)
    val haptics = rememberHaptics()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.summary_time_title)) },
        text = { TimeInput(time, modifier = Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.perform(Haptic.CONFIRM)
                    onSelected(time.hour * 60 + time.minute)
                }
            ) { Text(stringResource(R.string.dialog_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) } }
    )
}
