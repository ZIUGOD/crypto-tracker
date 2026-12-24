package com.example.crypto_tracker.notification

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/** Whether Android limits what the app does in the background to save battery, which can stop the fixed notification. */
fun isBatteryOptimized(context: Context): Boolean =
    !context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

/**
 * Opens where the user can change that, in either direction: the battery page of the app, or the closest one the phone
 * has. Android's one-tap question needs a permission that Google Play reserves for a few kinds of app.
 */
fun openBatterySettings(context: Context) {
    val app = Uri.fromParts("package", context.packageName, null)
    val pages = listOfNotNull(
        Intent(APP_BATTERY_PAGE, app).takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.S },
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).takeIf { Build.VERSION.SDK_INT < Build.VERSION_CODES.S },
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)
    )
    for (page in pages) {
        try {
            return context.startActivity(page)
        } catch (_: ActivityNotFoundException) {
            // Not every phone has every page.
        } catch (_: SecurityException) {
            // Or lets apps open it.
        }
    }
}

/** Not a public constant of Android, though its settings have had the page since Android 12. */
private const val APP_BATTERY_PAGE = "android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL"
