package com.example.crypto_tracker

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.crypto_tracker.ads.AdConsent
import com.example.crypto_tracker.ads.AdFreeOffer
import com.example.crypto_tracker.alerts.WorkManagerPriceAlertSync
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.data.preferences.AppLocale
import com.example.crypto_tracker.data.preferences.EffectsPreferences
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.NotificationPreferences
import com.example.crypto_tracker.data.preferences.OnboardingPreferences
import com.example.crypto_tracker.data.preferences.SimpleModePreferences
import com.example.crypto_tracker.data.preferences.ThemeMode
import com.example.crypto_tracker.data.preferences.ThemePreferences
import com.example.crypto_tracker.data.preferences.deviceLocales
import com.example.crypto_tracker.notification.WorkManagerNewsSync
import com.example.crypto_tracker.notification.WorkManagerPriceSync
import com.example.crypto_tracker.notification.applyHiddenParts
import com.example.crypto_tracker.ui.components.AdFreeStrip
import com.example.crypto_tracker.ui.components.BannerAdView
import com.example.crypto_tracker.ui.effects.EffectsState
import com.example.crypto_tracker.ui.effects.Fireworks
import com.example.crypto_tracker.ui.effects.LocalSeason
import com.example.crypto_tracker.ui.effects.LocalSeeThroughCards
import com.example.crypto_tracker.ui.effects.MarketBackground
import com.example.crypto_tracker.ui.effects.Season
import com.example.crypto_tracker.ui.effects.SeasonalEffect
import com.example.crypto_tracker.ui.effects.seasonOn
import com.example.crypto_tracker.ui.home.CoinDescriptions
import com.example.crypto_tracker.ui.home.HomeScreen
import com.example.crypto_tracker.ui.home.HomeUiState
import com.example.crypto_tracker.ui.home.HomeViewModel
import com.example.crypto_tracker.ui.news.NewsScreen
import com.example.crypto_tracker.ui.onboarding.StartHereScreen
import com.example.crypto_tracker.ui.onboarding.WelcomeScreen
import com.example.crypto_tracker.ui.portfolio.PortfolioScreen
import com.example.crypto_tracker.ui.settings.SettingsScreen
import com.example.crypto_tracker.ui.simple.CoinChoice
import com.example.crypto_tracker.ui.simple.LocalHiddenParts
import com.example.crypto_tracker.ui.simple.SimpleModeState
import com.example.crypto_tracker.ui.simple.coinChoiceOf
import com.example.crypto_tracker.ui.simple.withCoins
import com.example.crypto_tracker.ui.theme.CryptotrackerTheme
import com.example.crypto_tracker.ui.tour.LocalTourTargets
import com.example.crypto_tracker.ui.tour.TourOverlay
import com.example.crypto_tracker.ui.tour.TourStep
import com.example.crypto_tracker.ui.tour.TourTargets
import com.example.crypto_tracker.widget.WidgetSync
import kotlinx.coroutines.delay
import java.time.LocalDate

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
        sharedFile = sharedFileOf(intent)
    }

    /** Address of the wallet history another app just shared, until the Portfolio tab reads it. */
    private var sharedFile by mutableStateOf<String?>(null)

    private fun sharedFileOf(intent: Intent): String? =
        if (!BuildConfig.WALLET_IMPORT || intent.action != Intent.ACTION_SEND) null
        else IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.toString()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A recreated screen already dealt with the intent that first opened it.
        if (savedInstanceState == null) {
            newsTopicToOpen = intent.getStringExtra(EXTRA_NEWS_TOPIC)
            sharedFile = sharedFileOf(intent)
        }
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
        val adFree = AdFreeOffer(this)

        setContent {
            var themeMode by remember { mutableStateOf(themePrefs.getThemeMode()) }
            var dynamicColor by remember { mutableStateOf(themePrefs.getDynamicColor()) }

            var cover by rememberSaveable {
                mutableStateOf(if (onboarding.shouldShowWelcome()) Cover.FIRST_START else Cover.NONE)
            }
            var tourStep by rememberSaveable { mutableStateOf<TourStep?>(null) }
            val appState = rememberSaveableStateHolder()

            val dark = themeMode.isDark(isSystemInDarkTheme())
            DisposableEffect(dark) {
                applySystemBars(dark)
                onDispose {}
            }

            CryptotrackerTheme(themeMode = themeMode, dynamicColor = dynamicColor) {
                if (cover == Cover.START_HERE) {
                    BackHandler { cover = Cover.NONE }
                    val market by viewModel<HomeViewModel>(factory = HomeViewModel.Factory).uiState.collectAsStateWithLifecycle()
                    StartHereScreen(bitcoin = bitcoinWithRecentPrice(market), onDone = { cover = Cover.NONE })
                } else if (cover != Cover.NONE) {
                    val firstTime = cover == Cover.FIRST_START
                    val close = {
                        onboarding.markWelcomeSeen()
                        cover = Cover.NONE
                    }
                    // On the first start Back leaves the app and the welcome comes again next time.
                    BackHandler(enabled = !firstTime) { cover = Cover.NONE }
                    WelcomeScreen(
                        firstTime = firstTime,
                        onTour = {
                            tourStep = TourStep.entries.first()
                            close()
                        },
                        onDone = close
                    )
                } else {
                    // Only now, so the form never covers the welcome of the first start nor the tour.
                    LaunchedEffect(tourStep == null) { if (tourStep == null) adConsent.gather() }
                    // Keeps the chosen tab while a screen opened from Settings takes the app's place.
                    appState.SaveableStateProvider("app") {
                        CryptotrackerApp(
                            onThemeChanged = { themeMode = it },
                            onDynamicColorChanged = { dynamicColor = it },
                            // Strings are resolved when the Activity is created, so recreate it to apply the new language.
                            onLanguageChanged = { recreate() },
                            onShowWelcome = { cover = Cover.REOPENED },
                            onStartHere = { cover = Cover.START_HERE },
                            tourStep = tourStep,
                            onTourStep = { tourStep = it },
                            canShowAds = adConsent.canShowAds,
                            adFree = adFree,
                            onChangeAdChoice = if (adConsent.canChangeChoice) adConsent::changeChoice else null,
                            newsTopicToOpen = newsTopicToOpen,
                            onNewsTopicOpened = { newsTopicToOpen = null },
                            sharedFile = sharedFile,
                            onSharedFileRead = { sharedFile = null }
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

/** What takes the place of the app: the welcome, on the first start or reopened from Settings, or the help for beginners. */
private enum class Cover { NONE, FIRST_START, REOPENED, START_HERE }

/** Bitcoin, unless its price is an old one: an example with it would be wrong. */
private fun bitcoinWithRecentPrice(market: HomeUiState): CryptoCoin? =
    (market as? HomeUiState.Success)?.takeIf { !it.isStale }?.coins
        ?.find { it.id == CoinDescriptions.BITCOIN_ID && it.priceAtMillis == null }

/**
 * Top-level application composable managing the bottom navigation scaffold and destination screens.
 *
 * @param onThemeChanged Callback invoked when theme mode changes.
 * @param onDynamicColorChanged Callback invoked when wallpaper colors are switched on or off.
 * @param onLanguageChanged Callback invoked after the user picks another language.
 * @param onShowWelcome Callback invoked when the user asks how the app works.
 * @param onStartHere Callback invoked when the user asks for the answers to who is new to crypto.
 * @param tourStep What the tour is showing, or null when there is no tour. No ad is shown while it runs.
 * @param onTourStep Callback invoked to go to another step of the tour, or to end it with null.
 * @param canShowAds False until the user's region and consent allow ads.
 * @param adFree Offers a video for hours without ads, during which there are none. Null in previews.
 * @param onChangeAdChoice Opens the ad consent form again, or null where the user has no such choice.
 * @param newsTopicToOpen Topic the News tab should open on right away, or null to leave the user where they are.
 * @param onNewsTopicOpened Callback invoked once [newsTopicToOpen] is on screen.
 * @param sharedFile Address of a wallet history to import in the Portfolio tab right away, or null.
 * @param onSharedFileRead Callback invoked once the import of [sharedFile] started.
 */
@PreviewScreenSizes
@Composable
fun CryptotrackerApp(
    onThemeChanged: (ThemeMode) -> Unit = {},
    onDynamicColorChanged: (Boolean) -> Unit = {},
    onLanguageChanged: (AppLanguage) -> Unit = {},
    onShowWelcome: () -> Unit = {},
    onStartHere: () -> Unit = {},
    tourStep: TourStep? = null,
    onTourStep: (TourStep?) -> Unit = {},
    canShowAds: Boolean = false,
    adFree: AdFreeOffer? = null,
    onChangeAdChoice: (() -> Unit)? = null,
    newsTopicToOpen: String? = null,
    onNewsTopicOpened: () -> Unit = {},
    sharedFile: String? = null,
    onSharedFileRead: () -> Unit = {}
) {
    val context = LocalContext.current
    val effects = remember(context) { EffectsState(EffectsPreferences(context)) }
    val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
    val simpleMode = remember(context, homeViewModel) {
        SimpleModeState(SimpleModePreferences(context)) {
            applyHiddenParts(context.applicationContext)
            homeViewModel.onHiddenChanged()
        }
    }
    val hidden = simpleMode.hidden
    // Whoever asks for the other coins changes the choice itself, so Settings never says otherwise.
    val showAllCoins = {
        val before = coinChoiceOf(simpleMode.chosen)
        simpleMode.choose(simpleMode.chosen.withCoins(CoinChoice.ALL));
        { simpleMode.choose(simpleMode.chosen.withCoins(before)) }
    }
    val mood by homeViewModel.marketMood.collectAsStateWithLifecycle()
    // Worked out again on every return to the app, which may stay open for days.
    var season by remember { mutableStateOf<Season?>(null) }
    LifecycleResumeEffect(Unit) {
        season = seasonOn(LocalDate.now(), deviceLocales().firstOrNull()?.country.orEmpty())
        onPauseOrDispose {}
    }

    // Retains selected destination state across configuration changes
    var currentDestination by rememberSaveable { mutableStateOf(AppDestinations.HOME) }

    /** From "Choose a coin" in an empty portfolio until a coin is in it, or the user goes elsewhere. */
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(currentDestination) {
        if (currentDestination != AppDestinations.HOME) isChoosing = false
    }

    /** Counts the taps on Home while it is already open: each takes the list back to its start. */
    var homeTaps by remember { mutableIntStateOf(0) }

    LaunchedEffect(newsTopicToOpen) {
        if (newsTopicToOpen == null) return@LaunchedEffect
        if (HideablePart.NEWS in hidden) onNewsTopicOpened() else currentDestination = AppDestinations.NEWS
    }
    LaunchedEffect(sharedFile) {
        if (sharedFile == null) return@LaunchedEffect
        // Whoever sends a file to the portfolio wants it back.
        if (HideablePart.PORTFOLIO in hidden) {
            simpleMode.choose(simpleMode.chosen - HideablePart.PORTFOLIO)
            Toast.makeText(context, R.string.portfolio_is_back, Toast.LENGTH_LONG).show()
        }
        currentDestination = AppDestinations.PORTFOLIO
    }

    val isTouring = tourStep != null
    val tourTargets = remember(isTouring) { if (isTouring) TourTargets() else null }
    LaunchedEffect(isTouring) {
        if (isTouring) currentDestination = AppDestinations.HOME
    }

    if (adFree != null) {
        LifecycleResumeEffect(adFree) {
            adFree.refresh()
            onPauseOrDispose {}
        }
        // The ads come back when the time is up, also with the app open.
        LaunchedEffect(adFree.remainingMs) {
            if (adFree.isAdFree) {
                delay(adFree.remainingMs)
                adFree.refresh()
            }
        }
    }

    // Back from News/Settings returns to Home; from Home it falls through and closes the app, unless the user came
    // from the portfolio to choose a coin.
    BackHandler(enabled = currentDestination != AppDestinations.HOME || isChoosing) {
        currentDestination = if (isChoosing) AppDestinations.PORTFOLIO else AppDestinations.HOME
    }

    CompositionLocalProvider(
        LocalSeeThroughCards provides effects.marketColors,
        LocalHiddenParts provides hidden,
        LocalSeason provides season.takeIf { effects.seasonal },
        LocalTourTargets provides tourTargets
    ) {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (effects.marketColors) MarketBackground(mood)
            Scaffold(
                // Screen readers get only the tour while it runs, like everyone else.
                modifier = Modifier.fillMaxSize().then(if (isTouring) Modifier.clearAndSetSemantics {} else Modifier),
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                topBar = {
                    // Pinned banner slot: stays fixed while content scrolls. Each screen has its own banner,
                    // kept alive so it is not reloaded on every tab switch.
                    BannerAdView(
                        screen = currentDestination,
                        canShowAds = canShowAds && adFree?.isAdFree != true && !isTouring,
                        modifier = Modifier.statusBarsPadding(),
                        below = { if (adFree?.isAvailable == true) AdFreeStrip(adFree) }
                    )
                },
                bottomBar = {
                    AppNavigationBar(
                        current = currentDestination,
                        hidden = hidden,
                        onSelect = {
                            if (it == AppDestinations.HOME && currentDestination == it) homeTaps++
                            currentDestination = it
                        }
                    )
                }
            ) { innerPadding ->
                // Content stays centered and readable on wide windows (tablets, landscape).
                // The bar floats over the end of each screen, which leaves room for it (LocalBarRoom).
                val aroundScreen = PaddingValues(top = innerPadding.calculateTopPadding())
                CompositionLocalProvider(LocalBarRoom provides innerPadding.calculateBottomPadding()) { Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(aroundScreen)
                        .consumeWindowInsets(aroundScreen)
                        // In landscape the buttons of Android may be at the side.
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val screenModifier = Modifier.widthIn(max = AppConfig.Design.MAX_CONTENT_WIDTH_DP.dp)
                    if (LocalSeason.current == Season.NEW_YEAR) Fireworks()
                    when (currentDestination) {
                        AppDestinations.HOME -> HomeScreen(
                            modifier = screenModifier,
                            topRequests = homeTaps,
                            onStartHere = onStartHere,
                            isChoosing = isChoosing,
                            onChosen = { currentDestination = AppDestinations.PORTFOLIO },
                            onStopChoosing = { isChoosing = false },
                            onShowAllCoins = showAllCoins
                        )
                        AppDestinations.PORTFOLIO -> PortfolioScreen(
                            onChooseCoin = {
                                isChoosing = true
                                currentDestination = AppDestinations.HOME
                            },
                            onShowAllCoins = { showAllCoins() },
                            sharedFile = sharedFile,
                            onSharedFileRead = onSharedFileRead,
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
                            onStartHere = onStartHere,
                            onChangeAdChoice = onChangeAdChoice,
                            effects = effects,
                            simpleMode = simpleMode,
                            isAtTop = innerPadding.calculateTopPadding() <= WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                        )
                    }
                    // Here and not over the whole window: nothing may cover the ad above.
                    LocalSeason.current?.let { if (it != Season.NEW_YEAR) SeasonalEffect(it) }
                } }
            }
            if (tourStep != null && tourTargets != null) {
                TourOverlay(
                    step = tourStep,
                    targets = tourTargets,
                    simpleMode = simpleMode,
                    onNext = {
                        val next = tourStep.next
                        // What is hidden cannot be pointed at.
                        onTourStep(if (next == TourStep.PORTFOLIO && HideablePart.PORTFOLIO in hidden) next.next else next)
                    },
                    onSkip = { onTourStep(null) },
                    onStartHere = {
                        onTourStep(null)
                        onStartHere()
                    }
                )
            }
        }
    }
}

/**
 * Enumeration of main top-level navigation destinations in the application.
 *
 * @property labelRes String resource with the localized label of the bottom navigation item.
 * @property icon Material icon of the bottom navigation item, and [selectedIcon] the filled one while it is open.
 * @property motion What the icon does when it is chosen.
 * @property part What the user hides to take it out, or null when it is always there.
 */
enum class AppDestinations(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val motion: IconMotion,
    val part: HideablePart? = null
) {
    HOME(R.string.nav_home, Icons.Outlined.Home, Icons.Filled.Home, IconMotion.HOP),
    PORTFOLIO(R.string.nav_portfolio, Icons.Outlined.AccountBalanceWallet, Icons.Filled.AccountBalanceWallet, IconMotion.TILT, HideablePart.PORTFOLIO),
    NEWS(R.string.nav_news, Icons.AutoMirrored.Outlined.Article, Icons.AutoMirrored.Filled.Article, IconMotion.SHAKE, HideablePart.NEWS),
    SETTINGS(R.string.nav_settings, Icons.Outlined.Settings, Icons.Filled.Settings, IconMotion.TURN),
}
