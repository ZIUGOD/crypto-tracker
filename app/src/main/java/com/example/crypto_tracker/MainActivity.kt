package com.example.crypto_tracker

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import com.example.crypto_tracker.alerts.WorkManagerPriceAlertSync
import com.example.crypto_tracker.ads.AdConsent
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.data.preferences.AppLocale
import com.example.crypto_tracker.data.preferences.OnboardingPreferences
import com.example.crypto_tracker.data.preferences.ThemeMode
import com.example.crypto_tracker.data.preferences.ThemePreferences
import com.example.crypto_tracker.notification.NotificationPreferences
import com.example.crypto_tracker.notification.WorkManagerNewsSync
import com.example.crypto_tracker.widget.WidgetSync
import com.example.crypto_tracker.notification.WorkManagerPriceSync
import com.example.crypto_tracker.ui.components.BannerAdView
import com.example.crypto_tracker.ui.home.HomeScreen
import com.example.crypto_tracker.ui.news.NewsScreen
import com.example.crypto_tracker.ui.onboarding.WelcomeScreen
import com.example.crypto_tracker.ui.portfolio.PortfolioScreen
import com.example.crypto_tracker.ui.settings.SettingsScreen
import com.example.crypto_tracker.ui.theme.CryptotrackerTheme

/**
 * Main Activity entry point for the Crypto Tracker Android application.
 */
class MainActivity : ComponentActivity() {

    /** Loads every resource in the language saved in Settings (English by default). */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    /**
     * Some 90/120 Hz phones keep apps at 60 Hz unless asked; picks the fastest mode that keeps the
     * current resolution (Android 11+; older versions have no per-window mode API).
     */
    private fun preferHighestRefreshRate() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val display = display ?: return
        val current = display.mode
        val fastest = display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = fastest.modeId }
    }

    /** Draws behind both system bars, with their icons matching the app theme (not just the system one). */
    private fun applySystemBars(dark: Boolean) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = SystemBarStyle.auto(transparent, transparent) { dark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    /** Topic of the news notification that was just tapped, until the News tab opens on it. */
    private var newsTopicToOpen by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        newsTopicToOpen = intent.getStringExtra(EXTRA_NEWS_TOPIC)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A recreated screen already dealt with the intent that first opened it.
        if (savedInstanceState == null) newsTopicToOpen = intent.getStringExtra(EXTRA_NEWS_TOPIC)
        enableEdgeToEdge()
        if (AppConfig.Design.REQUEST_HIGH_REFRESH_RATE) preferHighestRefreshRate()

        // Background sync runs only while a coin is pinned; this also re-arms it if the system dropped it.
        WorkManagerPriceSync(applicationContext)
            .setEnabled(NotificationPreferences(this).getSelectedCoinIds().isNotEmpty())

        // Same for the widget, the price alerts and the news, which have their own schedules.
        WidgetSync(applicationContext).update()
        WorkManagerPriceAlertSync(applicationContext).update()
        WorkManagerNewsSync(applicationContext).update()

        val themePrefs = ThemePreferences(this)
        val onboarding = OnboardingPreferences(this)
        val adConsent = AdConsent(this)

        setContent {
            var themeMode by remember { mutableStateOf(themePrefs.getThemeMode()) }
            var dynamicColor by remember { mutableStateOf(themePrefs.getDynamicColor()) }

            var welcome by rememberSaveable {
                mutableStateOf(if (onboarding.shouldShowWelcome()) Welcome.FIRST_START else Welcome.HIDDEN)
            }
            val appState = rememberSaveableStateHolder()

            val dark = themeMode.isDark(isSystemInDarkTheme())
            DisposableEffect(dark) {
                applySystemBars(dark)
                onDispose {}
            }

            CryptotrackerTheme(themeMode = themeMode, dynamicColor = dynamicColor) {
                if (welcome != Welcome.HIDDEN) {
                    val firstTime = welcome == Welcome.FIRST_START
                    // On the first start Back leaves the app and the welcome comes again next time.
                    BackHandler(enabled = !firstTime) { welcome = Welcome.HIDDEN }
                    WelcomeScreen(firstTime = firstTime, onDone = {
                        onboarding.markWelcomeSeen()
                        welcome = Welcome.HIDDEN
                    })
                } else {
                    // Only now, so the form never covers the welcome of the first start.
                    LaunchedEffect(Unit) { adConsent.gather() }
                    // Keeps the chosen tab while the welcome, opened from Settings, takes the app's place.
                    appState.SaveableStateProvider("app") {
                        CryptotrackerApp(
                            onThemeChanged = { themeMode = it },
                            onDynamicColorChanged = { dynamicColor = it },
                            // Strings are resolved when the Activity is created, so recreate it to apply the new language.
                            onLanguageChanged = { recreate() },
                            onShowWelcome = { welcome = Welcome.REOPENED },
                            canShowAds = adConsent.canShowAds,
                            onChangeAdChoice = if (adConsent.canChangeChoice) adConsent::changeChoice else null,
                            newsTopicToOpen = newsTopicToOpen,
                            onNewsTopicOpened = { newsTopicToOpen = null }
                        )
                    }
                }
            }
        }
    }

    companion object {
        /** Intent extra of a news notification: the id of the topic to show. */
        const val EXTRA_NEWS_TOPIC = "news_topic"
    }
}

/** Whether the welcome screen takes the place of the app, and why. */
private enum class Welcome { HIDDEN, FIRST_START, REOPENED }

/**
 * Top-level application composable managing the bottom navigation scaffold and destination screens.
 *
 * @param onThemeChanged Callback invoked when theme mode changes.
 * @param onDynamicColorChanged Callback invoked when wallpaper colors are switched on or off.
 * @param onLanguageChanged Callback invoked after the user picks another language.
 * @param onShowWelcome Callback invoked when the user asks how the app works.
 * @param canShowAds False until the user's region and consent allow ads.
 * @param onChangeAdChoice Opens the ad consent form again, or null where the user has no such choice.
 * @param newsTopicToOpen Topic the News tab should open on right away, or null to leave the user where they are.
 * @param onNewsTopicOpened Callback invoked once [newsTopicToOpen] is on screen.
 */
@PreviewScreenSizes
@Composable
fun CryptotrackerApp(
    onThemeChanged: (ThemeMode) -> Unit = {},
    onDynamicColorChanged: (Boolean) -> Unit = {},
    onLanguageChanged: (AppLanguage) -> Unit = {},
    onShowWelcome: () -> Unit = {},
    canShowAds: Boolean = false,
    onChangeAdChoice: (() -> Unit)? = null,
    newsTopicToOpen: String? = null,
    onNewsTopicOpened: () -> Unit = {}
) {
    // Retains selected destination state across configuration changes
    var currentDestination by rememberSaveable { mutableStateOf(AppDestinations.HOME) }

    /** Counts the taps on Home while it is already open: each takes the list back to its start. */
    var homeTaps by remember { mutableIntStateOf(0) }

    LaunchedEffect(newsTopicToOpen) {
        if (newsTopicToOpen != null) currentDestination = AppDestinations.NEWS
    }

    // Back from News/Settings returns to Home; from Home it falls through and closes the app.
    BackHandler(enabled = currentDestination != AppDestinations.HOME) {
        currentDestination = AppDestinations.HOME
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            // Pinned banner slot: stays fixed while content scrolls. Each screen has its own banner,
            // kept alive so it is not reloaded on every tab switch.
            BannerAdView(
                screen = currentDestination,
                canShowAds = canShowAds,
                modifier = Modifier.statusBarsPadding()
            )
        },
        bottomBar = {
            AppNavigationBar(
                current = currentDestination,
                onSelect = {
                    if (it == AppDestinations.HOME && currentDestination == it) homeTaps++
                    currentDestination = it
                }
            )
        }
    ) { innerPadding ->
        // Content stays centered and readable on wide windows (tablets, landscape).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                // Already includes the display cutout; without this it would be counted twice, off-center in landscape.
                .consumeWindowInsets(innerPadding)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.TopCenter
        ) {
            val screenModifier = Modifier.widthIn(max = AppConfig.Design.MAX_CONTENT_WIDTH_DP.dp)
            when (currentDestination) {
                AppDestinations.HOME -> HomeScreen(modifier = screenModifier, topRequests = homeTaps)
                AppDestinations.PORTFOLIO -> PortfolioScreen(
                    onChooseCoin = { currentDestination = AppDestinations.HOME },
                    modifier = screenModifier
                )
                AppDestinations.NEWS -> NewsScreen(
                    modifier = screenModifier,
                    topicToOpen = newsTopicToOpen,
                    onTopicOpened = onNewsTopicOpened
                )
                AppDestinations.SETTINGS -> SettingsScreen(
                    modifier = screenModifier,
                    onThemeChanged = onThemeChanged,
                    onDynamicColorChanged = onDynamicColorChanged,
                    onLanguageChanged = onLanguageChanged,
                    onShowWelcome = onShowWelcome,
                    onChangeAdChoice = onChangeAdChoice
                )
            }
        }
    }
}

/**
 * Enumeration of main top-level navigation destinations in the application.
 *
 * @property labelRes String resource with the localized label of the bottom navigation item.
 * @property icon Material icon of the bottom navigation item.
 */
enum class AppDestinations(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    HOME(R.string.nav_home, Icons.Outlined.Home),
    PORTFOLIO(R.string.nav_portfolio, Icons.Outlined.AccountBalanceWallet),
    NEWS(R.string.nav_news, Icons.AutoMirrored.Outlined.Article),
    SETTINGS(R.string.nav_settings, Icons.Outlined.Settings),
}
