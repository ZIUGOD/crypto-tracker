package com.example.crypto_tracker.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.crypto_tracker.config.AppConfig
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.ktx.requestAppUpdateInfo
import kotlinx.coroutines.CancellationException

/** How the installed version compares with the newest one this user can get. */
enum class VersionStatus {
    /** Not checked yet, or no way to know: offline, or not installed from Google Play. */
    UNKNOWN,
    UP_TO_DATE,
    UPDATE_AVAILABLE
}

/** Tells whether a newer version of the app exists. */
fun interface AppUpdateChecker {
    suspend fun check(): VersionStatus
}

/**
 * Asks the Play Store app on the device, which knows what this user can install (testers may get a version the
 * public does not have yet). Any failure means [VersionStatus.UNKNOWN]: the check is a courtesy, never an error.
 */
class PlayUpdateChecker(context: Context) : AppUpdateChecker {
    private val manager by lazy { AppUpdateManagerFactory.create(context.applicationContext) }

    override suspend fun check(): VersionStatus = try {
        versionStatus(manager.requestAppUpdateInfo().updateAvailability())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.i("PlayUpdateChecker", "No answer from Google Play: ${e.message}")
        VersionStatus.UNKNOWN
    }
}

internal fun versionStatus(@UpdateAvailability availability: Int): VersionStatus = when (availability) {
    UpdateAvailability.UPDATE_NOT_AVAILABLE -> VersionStatus.UP_TO_DATE
    UpdateAvailability.UPDATE_AVAILABLE,
    UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> VersionStatus.UPDATE_AVAILABLE
    else -> VersionStatus.UNKNOWN
}

/** Opens the app's page in the Play Store, to update or rate it; on a phone without the Store, its web page. */
internal fun openStorePage(context: Context) {
    val page = Intent(Intent.ACTION_VIEW, Uri.parse(AppConfig.Project.STORE_PAGE_URL + context.packageName))
    for (intent in listOf(Intent(page).setPackage(AppConfig.Project.STORE_PACKAGE), page)) {
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Not on this device: try the next one.
        }
    }
}
