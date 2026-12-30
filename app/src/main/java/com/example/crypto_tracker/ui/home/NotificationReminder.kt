package com.example.crypto_tracker.ui.home

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.notification.NotificationAccess
import com.example.crypto_tracker.notification.isBatteryOptimized
import com.example.crypto_tracker.notification.isNotificationPermissionMissing
import com.example.crypto_tracker.notification.notificationAccess
import com.example.crypto_tracker.notification.notificationSettingsIntent
import com.example.crypto_tracker.notification.openBatterySettings
import com.example.crypto_tracker.notification.opensAppInfoForBattery
import com.example.crypto_tracker.ui.components.GroupCard
import java.util.concurrent.TimeUnit

/**
 * Connects the Home screen to Android's notification settings: reports the access state on every
 * resume, shows whatever [prompt] asks for, and returns the action behind "Turn on notifications".
 *
 * That action opens Android's permission dialog while the system still offers it, and the matching
 * settings page otherwise.
 */
// The permission is only requested when isNotificationPermissionMissing is true, i.e. on Android 13+.
@SuppressLint("InlinedApi")
@Composable
internal fun rememberNotificationEnabler(
    prompt: NotificationPrompt,
    onAccessChecked: (blocked: Boolean, canRequestPermission: Boolean) -> Unit,
    onBatteryChecked: (optimized: Boolean) -> Unit,
    onPermissionRequested: () -> Unit,
    onPermissionAnswered: () -> Unit,
    onDismissPrompt: () -> Unit,
    onBatteryRefused: () -> Unit
): () -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    // Set when the user taps the button: if Android then refuses without asking, open the settings.
    var settingsIfSilentlyDenied by rememberSaveable { mutableStateOf(false) }

    fun report() {
        onAccessChecked(notificationAccess(context) != NotificationAccess.ALLOWED, isNotificationPermissionMissing(context))
        onBatteryChecked(isBatteryOptimized(context))
    }

    fun openSettings() = context.startActivity(notificationSettingsIntent(context, notificationAccess(context)))

    fun shouldShowRationale() = activity != null &&
        ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // No rationale before nor after a denial means the system no longer shows its dialog.
        if (!granted && settingsIfSilentlyDenied && !shouldShowRationale()) openSettings()
        settingsIfSilentlyDenied = false
        // Report first: after "Allow" the card must not appear for a moment before the new state arrives.
        report()
        onPermissionAnswered()
    }

    fun requestPermission(fromButton: Boolean) {
        settingsIfSilentlyDenied = fromButton && !shouldShowRationale()
        onPermissionRequested()
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val enable: () -> Unit = {
        onDismissPrompt()
        if (isNotificationPermissionMissing(context)) requestPermission(fromButton = true) else openSettings()
    }

    LifecycleResumeEffect(Unit) {
        report()
        onPauseOrDispose {}
    }

    LaunchedEffect(prompt) {
        if (prompt == NotificationPrompt.SYSTEM_PERMISSION) requestPermission(fromButton = false)
    }

    if (prompt == NotificationPrompt.REMINDER) {
        NotificationsOffDialog(onEnable = enable, onDismiss = onDismissPrompt)
    }
    if (prompt == NotificationPrompt.BATTERY) {
        BatteryDialog(
            onOpenSettings = {
                onDismissPrompt()
                openBatterySettings(context)
            },
            onDismiss = onBatteryRefused
        )
    }

    return enable
}

/** One line that stays on the Home screen for as long as notifications are blocked. The dialog explains why. */
@Composable
internal fun NotificationsOffCard(onEnable: () -> Unit, modifier: Modifier = Modifier) {
    GroupCard(modifier = modifier, color = MaterialTheme.colorScheme.errorContainer) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Outlined.NotificationsOff, contentDescription = null)
            Text(
                text = stringResource(R.string.notifications_off_title),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onEnable,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer)
            ) {
                Text(stringResource(R.string.notifications_enable_short))
            }
        }
    }
}

@Composable
private fun NotificationsOffDialog(onEnable: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(imageVector = Icons.Outlined.NotificationsActive, contentDescription = null) },
        title = { Text(stringResource(R.string.notifications_off_title)) },
        text = { Text(stringResource(R.string.notifications_off_body)) },
        confirmButton = {
            TextButton(onClick = onEnable) { Text(stringResource(R.string.notifications_enable)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.notifications_not_now)) }
        }
    )
}

@Composable
private fun BatteryDialog(onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(AppConfig.LivePrices.UPDATE_INTERVAL_MS).toInt()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(imageVector = Icons.Outlined.BatteryAlert, contentDescription = null) },
        title = { Text(stringResource(R.string.battery_alert_title)) },
        text = { Text(stringResource(if (opensAppInfoForBattery()) R.string.battery_alert_body_app_info else R.string.battery_alert_body, minutes)) },
        confirmButton = {
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.battery_open_settings)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.notifications_not_now)) }
        }
    )
}
