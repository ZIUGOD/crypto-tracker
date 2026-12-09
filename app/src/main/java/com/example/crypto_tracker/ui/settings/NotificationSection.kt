package com.example.crypto_tracker.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.notification.NotificationMode
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.GroupCard
import com.example.crypto_tracker.ui.components.PreferenceRow
import com.example.crypto_tracker.ui.components.groupedShape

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
 * interval card appears only for periodic, so the common case stays a single, simple choice.
 */
@Composable
internal fun NotificationSection(
    mode: NotificationMode,
    intervalMinutes: Long,
    onModeSelected: (NotificationMode) -> Unit,
    onIntervalSelected: (Long) -> Unit
) {
    val periodic = mode == NotificationMode.PERIODIC
    CardGroup {
        GroupCard(shape = groupedShape(0, if (periodic) 2 else 1)) {
            PreferenceRow(
                icon = Icons.Outlined.Notifications,
                title = stringResource(R.string.notification_mode_title),
                description = stringResource(
                    if (periodic) R.string.notification_mode_periodic_description
                    else R.string.notification_mode_fixed_description
                )
            )
            ChoicePicker(
                options = NotificationMode.entries,
                labels = NotificationMode.entries.map { stringResource(it.label) },
                selected = mode,
                onSelected = onModeSelected
            )
        }
        AnimatedVisibility(
            visible = periodic,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            GroupCard(shape = groupedShape(1, 2)) {
                PreferenceRow(
                    icon = Icons.Outlined.Schedule,
                    title = stringResource(R.string.notification_interval_title),
                    description = stringResource(R.string.notification_interval_description)
                )
                val options = AppConfig.Notifications.PERIODIC_INTERVAL_OPTIONS_MINUTES
                ChoicePicker(
                    options = options,
                    labels = options.map { intervalLabel(it) },
                    selected = intervalMinutes,
                    onSelected = onIntervalSelected
                )
            }
        }
    }
}
