package com.example.crypto_tracker.ui.news

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent

/** Only web links are ever opened, whatever a feed put in its link. */
internal fun isWebLink(url: String): Boolean = url.startsWith("https://") || url.startsWith("http://")

/**
 * Reads the article in a Chrome Custom Tab: the publisher's page in a window over the app, with the browser's own
 * reader mode, share and translate, and back leading straight to the news. [dark] matches the window to the
 * app's theme, which may differ from the system's. Without a Custom Tabs browser it opens the normal one.
 */
internal fun openArticleInApp(context: Context, url: String, dark: Boolean) {
    if (!isWebLink(url)) return
    val scheme = if (dark) CustomTabsIntent.COLOR_SCHEME_DARK else CustomTabsIntent.COLOR_SCHEME_LIGHT
    val tab = CustomTabsIntent.Builder()
        .setShowTitle(true)
        .setColorScheme(scheme)
        .build()
    try {
        tab.launchUrl(context, Uri.parse(url))
    } catch (_: ActivityNotFoundException) {
        openArticleInBrowser(context, url)
    }
}

/** Hands the article to the user's browser app. Does nothing if the device has none. */
internal fun openArticleInBrowser(context: Context, url: String) {
    if (!isWebLink(url)) return
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // No browser installed: nothing else to try.
    }
}
