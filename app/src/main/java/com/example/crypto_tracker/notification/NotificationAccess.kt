package com.example.crypto_tracker.notification

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.crypto_tracker.config.AppConfig

/** Whether Android will show the price notification, and if not, where it was switched off. */
enum class NotificationAccess {
    ALLOWED,

    /** Off for the whole app, which includes a missing Android 13+ permission, or for the category of the prices. */
    APP_BLOCKED,

    /** The app may notify, but the user switched off the price channel. */
    CHANNEL_BLOCKED
}

/** [channelImportance] is null while the channel does not exist yet, which blocks nothing. */
internal fun resolveNotificationAccess(appEnabled: Boolean, channelImportance: Int?): NotificationAccess = when {
    !appEnabled -> NotificationAccess.APP_BLOCKED
    channelImportance == NotificationManager.IMPORTANCE_NONE -> NotificationAccess.CHANNEL_BLOCKED
    else -> NotificationAccess.ALLOWED
}

fun notificationAccess(context: Context): NotificationAccess {
    val manager = context.getSystemService(NotificationManager::class.java)
    return resolveNotificationAccess(
        // Both are switched back on in the app's own page of the system settings.
        appEnabled = manager.areNotificationsEnabled() && !NotificationCategory.PRICES.isSilenced(manager),
        channelImportance = manager.getNotificationChannel(AppConfig.Notifications.CHANNEL_ID)?.importance
    )
}

/** True when Android's permission dialog is the thing missing (Android 13+). */
fun isNotificationPermissionMissing(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

/** The system settings page where [access] can be fixed. */
fun notificationSettingsIntent(context: Context, access: NotificationAccess): Intent {
    val intent = if (access == NotificationAccess.CHANNEL_BLOCKED) {
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_CHANNEL_ID, AppConfig.Notifications.CHANNEL_ID)
    } else {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    }
    return intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
}
