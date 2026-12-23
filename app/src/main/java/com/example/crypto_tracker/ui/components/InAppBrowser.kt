package com.example.crypto_tracker.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.luminance

/** Only web links are ever opened, whatever a feed put in its link. */
internal fun isWebLink(url: String): Boolean = url.startsWith("https://") || url.startsWith("http://")

/** Whether the app itself is dark now, which may differ from the system: pages opened over it should match. */
@Composable
internal fun isAppDark(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/**
 * Shows [url] in a Chrome Custom Tab: the page in a window over the app, with the browser's own reader mode, share
 * and translate, and back leading straight to the app. [dark] matches the window to the app's theme.
 *
 * The browser is named on purpose: otherwise Android may hand the link to another app that claims the site (the
 * GitHub app, for example), taking the user away. Without a Custom Tabs browser it opens the normal one.
 */
internal fun openInApp(context: Context, url: String, dark: Boolean) {
    if (!isWebLink(url)) return
    val scheme = if (dark) CustomTabsIntent.COLOR_SCHEME_DARK else CustomTabsIntent.COLOR_SCHEME_LIGHT
    val tab = CustomTabsIntent.Builder()
        .setShowTitle(true)
        .setColorScheme(scheme)
        .build()
    CustomTabsClient.getPackageName(context, null)?.let(tab.intent::setPackage)
    try {
        tab.launchUrl(context, Uri.parse(url))
    } catch (_: ActivityNotFoundException) {
        openInBrowser(context, url)
    }
}

/** Hands [url] to the user's browser app. Does nothing if the device has none. */
internal fun openInBrowser(context: Context, url: String) {
    if (!isWebLink(url)) return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // No browser installed: nothing else to try.
    }
}
