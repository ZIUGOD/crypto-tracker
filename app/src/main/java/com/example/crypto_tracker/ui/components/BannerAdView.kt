package com.example.crypto_tracker.ui.components

import android.content.Context
import android.util.Log
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.crypto_tracker.AppDestinations
import com.example.crypto_tracker.BuildConfig
import com.example.crypto_tracker.config.AppConfig
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import kotlinx.coroutines.delay

/**
 * The banner slot shared by every screen, with one banner of its own per screen ([screen]).
 *
 * Each screen's [AdView] (and its own ad unit, see [bannerUnitId]) is created the first time
 * the screen is shown and then kept: switching tabs shows the screen's banner again, paused while hidden,
 * instead of requesting a new ad on every switch. Standard banner size (50dp height), reserved
 * while the ad loads so content below does not jump; the slot closes when there is no ad to show. Screens outside
 * [hasBanner] have no slot at all, only the space [modifier] asks for.
 *
 * @param below Shown under the banner, apart from it, only while there is one.
 * @param canShowAds While false (consent still unanswered, see AdConsent) there is no slot and nothing is requested.
 */
@Composable
fun BannerAdView(
    screen: AppDestinations,
    canShowAds: Boolean,
    modifier: Modifier = Modifier,
    below: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val adViews = remember(context) { HashMap<AppDestinations, AdView>() }
    val failed = remember { mutableStateMapOf<AppDestinations, Boolean>() }
    val loaded = remember { HashSet<AppDestinations>() }

    DisposableEffect(adViews) {
        onDispose { adViews.values.forEach { it.destroy() } }
    }

    // No ad is created or requested here; the other screens' banners stay in adViews for the way back.
    if (!hasBanner(screen) || !canShowAds) {
        Spacer(modifier.fillMaxWidth())
        return
    }

    val adView = adViews.getOrPut(screen) {
        createAdView(context, bannerUnitId(screen)) {
            failed[screen] = it
            if (it) loaded -= screen // Tried again the next time the screen is shown.
        }
    }

    // Deferred: ad SDK work on the main thread would otherwise compete with the first frames.
    LaunchedEffect(screen) {
        if (screen !in loaded) {
            delay(AppConfig.Ads.BANNER_LOAD_DELAY_MS)
            // Marked only now: leaving the screen during the wait cancels it, and the next visit tries again.
            loaded += screen
            adView.loadAd(AdRequest.Builder().build())
        }
    }

    // Only the visible screen's banner runs, and only with the app in the foreground.
    LifecycleResumeEffect(screen) {
        adView.resume()
        onPauseOrDispose { adView.pause() }
    }

    if (failed[screen] == true) {
        Spacer(modifier.fillMaxWidth())
        return
    }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppConfig.Ads.BANNER_HEIGHT_DP.dp),
            contentAlignment = Alignment.Center
        ) {
            key(screen) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = {
                        // The banner may still be attached to the slot of the screen we just left.
                        (adView.parent as? ViewGroup)?.removeView(adView)
                        adView
                    }
                )
            }
        }
        Spacer(Modifier.height(AppConfig.Ads.BANNER_GAP_DP.dp))
        HorizontalDivider()
        below()
    }
}

private fun createAdView(context: Context, unitId: String, onFailedChange: (Boolean) -> Unit): AdView =
    AdView(context).apply {
        setAdSize(AdSize.BANNER)
        adUnitId = unitId
        adListener = object : AdListener() {
            override fun onAdLoaded() = onFailedChange(false)

            override fun onAdFailedToLoad(adError: LoadAdError) {
                Log.w("BannerAdView", "Banner failed to load: ${adError.message}")
                onFailedChange(true)
            }
        }
    }

internal fun hasBanner(screen: AppDestinations): Boolean = screen != AppDestinations.NEWS || AppConfig.Ads.BANNER_ON_NEWS

/** The real units only in production, Google's sample unit everywhere else (set in app/build.gradle.kts). */
private fun bannerUnitId(screen: AppDestinations): String = when (screen) {
    AppDestinations.HOME -> BuildConfig.ADMOB_BANNER_UNIT_HOME
    AppDestinations.PORTFOLIO -> BuildConfig.ADMOB_BANNER_UNIT_PORTFOLIO
    AppDestinations.NEWS -> BuildConfig.ADMOB_BANNER_UNIT_NEWS
    AppDestinations.SETTINGS -> BuildConfig.ADMOB_BANNER_UNIT_SETTINGS
}
