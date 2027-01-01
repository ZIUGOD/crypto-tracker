package com.example.crypto_tracker.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.NotificationMode
import com.example.crypto_tracker.ui.components.Branches
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.TreeCard
import com.example.crypto_tracker.ui.components.TreeIcon
import com.example.crypto_tracker.ui.components.TreeItem
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.simple.textFor

@get:StringRes
private val NotificationMode.label: Int
    get() = when (this) {
        NotificationMode.FIXED -> R.string.notification_mode_fixed
        NotificationMode.PERIODIC -> R.string.notification_mode_periodic
    }

/** "30 min", "1 h", "12 h": whole hours from an hour up, minutes below. */
@Composable
private fun intervalLabel(minutes: Long): String =
    if (minutes % 60L == 0L) stringResource(R.string.notification_interval_hours, (minutes / 60).toInt())
    else stringResource(R.string.notification_interval_minutes, minutes.toInt())

/**
 * Notification behavior: a fixed notification that stays in the bar (default), or a periodic one. The
 * interval hangs from the periodic one and appears only with it, so the common case stays a single, simple choice.
 */
@Composable
internal fun NotificationSection(
    mode: NotificationMode,
    intervalMinutes: Long,
    onModeSelected: (NotificationMode) -> Unit,
    onIntervalSelected: (Long) -> Unit
) {
    val haptics = rememberHaptics()
    CardGroup {
        TreeCard(icon = Icons.Outlined.Notifications, title = stringResource(R.string.notification_mode_title), isOpen = true) {
            Column(modifier = Modifier.selectableGroup()) {
                NotificationMode.entries.forEachIndexed { index, option ->
                    val isSelected = option == mode
                    val isPeriodic = option == NotificationMode.PERIODIC
                    val isLast = index == NotificationMode.entries.lastIndex
                    TreeItem(
                        title = stringResource(option.label),
                        description = stringResource(
                            if (isPeriodic) R.string.notification_mode_periodic_description
                            else textFor(R.string.notification_mode_fixed_description, R.string.notification_mode_fixed_description_bitcoin)
                        ),
                        isLast = isLast,
                        hasBranches = isPeriodic && isSelected,
                        modifier = Modifier.selectable(isSelected, role = Role.RadioButton) {
                            if (!isSelected) haptics.perform(Haptic.SELECT)
                            onModeSelected(option)
                        },
                        control = { RadioButton(selected = isSelected, onClick = null) }
                    )
                    if (isPeriodic) Branches(isSelected) {
                        Column {
                            TreeItem(
                                title = stringResource(R.string.notification_interval_title),
                                description = stringResource(R.string.notification_interval_description),
                                isLast = true,
                                level = 2,
                                passesRoot = !isLast,
                                control = { TreeIcon(Icons.Outlined.Schedule) },
                                below = {
                                    val options = AppConfig.Notifications.PERIODIC_INTERVAL_OPTIONS_MINUTES
                                    ChoicePicker(
                                        options = options,
                                        labels = options.map { intervalLabel(it) },
                                        selected = intervalMinutes,
                                        onSelected = onIntervalSelected,
                                        margin = 0.dp
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
