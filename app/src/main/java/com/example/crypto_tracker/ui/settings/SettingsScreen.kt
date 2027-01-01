package com.example.crypto_tracker.ui.settings

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Gradient
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.crypto_tracker.R
import com.example.crypto_tracker.auth.GoogleSignInClient
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.data.preferences.BitcoinNetworkPreferences
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.MarketSummaryPreferences
import com.example.crypto_tracker.data.preferences.RatingReminder
import com.example.crypto_tracker.data.preferences.ThemeMode
import com.example.crypto_tracker.posting.isNotificationPermissionMissing
import com.example.crypto_tracker.screenEndRoom
import com.example.crypto_tracker.ui.alerts.PriceAlertsSection
import com.example.crypto_tracker.ui.alerts.PriceAlertsViewModel
import com.example.crypto_tracker.ui.components.CardGroup
import com.example.crypto_tracker.ui.components.Footnote
import com.example.crypto_tracker.ui.components.ScreenHeader
import com.example.crypto_tracker.ui.components.SectionHeader
import com.example.crypto_tracker.ui.components.SwitchCard
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.effects.EffectsState
import com.example.crypto_tracker.ui.simple.OnlyBitcoinCard
import com.example.crypto_tracker.ui.simple.SimpleModeCard
import com.example.crypto_tracker.ui.simple.SimpleModeState
import com.example.crypto_tracker.ui.simple.textFor
import com.example.crypto_tracker.ui.theme.supportsDynamicColor
import com.example.crypto_tracker.update.openStorePage
import java.util.concurrent.TimeUnit

/**
 * Settings screen: appearance, language, currency, Google account and app information.
 * Stateful entry point; each section is a stateless composable in its own file.
 *
 * @param onThemeChanged Lets the activity re-theme immediately when the mode changes.
 * @param onDynamicColorChanged Same, when wallpaper colors are switched on or off.
 * @param onLanguageChanged Lets the activity reload its resources when the language changes.
 * @param onShowWelcome Opens the screen that explains how the app works.
 * @param onStartHere Opens the answers for people who are new to crypto.
 * @param onChangeAdChoice Opens the ad consent form again, or null where the user has no such choice.
 * @param onSignedOut Invoked after the user signs out.
 */
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onThemeChanged: (ThemeMode) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit = {},
    onLanguageChanged: (AppLanguage) -> Unit = {},
    onShowWelcome: () -> Unit = {},
    onStartHere: () -> Unit = {},
    onChangeAdChoice: (() -> Unit)? = null,
    effects: EffectsState,
    simpleMode: SimpleModeState,
    /** Whether nothing, such as an ad, is between this screen and the status bar. */
    isAtTop: Boolean = false,
    onSignedOut: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
    alertsViewModel: PriceAlertsViewModel = viewModel(factory = PriceAlertsViewModel.Factory)
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val alerts by alertsViewModel.alerts.collectAsStateWithLifecycle()
    val loginEnabled = AppConfig.Account.LOGIN_ENABLED
    val webClientId = stringResource(R.string.google_web_client_id)
    val googleSignIn = remember(context, webClientId, loginEnabled) {
        if (loginEnabled) GoogleSignInClient(context, webClientId) else null
    }

    val ratingReminder = remember(context) { RatingReminder(context) }
    var showRating by remember(ratingReminder) { mutableStateOf(ratingReminder.shouldShow()) }

    // Nothing to do with the answer: while it is no, the Home screen shows how to turn notifications on.
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LaunchedEffect(viewModel) {
        viewModel.refreshAutomaticChoices()
        viewModel.checkForUpdate()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.Welcome -> Toast.makeText(
                    context,
                    resources.getString(R.string.toast_welcome, event.displayName),
                    Toast.LENGTH_SHORT
                ).show()
                SettingsEvent.SignInFailed -> Toast.makeText(
                    context,
                    resources.getString(R.string.sign_in_failed),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val rate = {
        ratingReminder.markAnswered()
        showRating = false
        openStorePage(context)
    }
    val dismissRating = {
        ratingReminder.markAnswered()
        showRating = false
    }
    // In a low window, such as a phone on its side, it would take the room of the settings: there it scrolls with them.
    val hangsRating = LocalConfiguration.current.screenHeightDp >= AppConfig.Rating.HANGING_MIN_HEIGHT_DP
    Column(modifier = modifier.fillMaxSize()) {
        // It leaves upwards, where it hangs from, and the settings follow it.
        AnimatedVisibility(
            visible = showRating && hangsRating,
            exit = shrinkVertically(shrinkTowards = Alignment.Bottom, clip = false)
        ) { RatingCard(isAtTop = isAtTop, onRate = rate, onDismiss = dismissRating) }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppConfig.Design.SCREEN_MARGIN_DP.dp)
                .padding(bottom = screenEndRoom())
        ) {
            if (showRating && !hangsRating) RatingCard(isAtTop = false, onRate = rate, onDismiss = dismissRating)
            ScreenHeader(title = stringResource(R.string.settings_title), modifier = Modifier.padding(bottom = 8.dp))
            CardGroup {
                StartHereCard(onStartHere, shape = groupedShape(0, 3))
                OnlyBitcoinCard(simpleMode, shape = groupedShape(1, 3))
                SimpleModeCard(simpleMode, shape = groupedShape(2, 3))
            }

            SectionHeader(stringResource(R.string.settings_section_display))
            CardGroup {
                val cards = if (supportsDynamicColor) 4 else 3
                ThemeSection(
                    selected = uiState.themeMode,
                    onSelected = { mode ->
                        viewModel.setThemeMode(mode)
                        onThemeChanged(mode)
                    },
                    shape = groupedShape(0, cards)
                )
                // Wallpaper colors do not exist before Android 12, so the option is not offered there.
                if (supportsDynamicColor) {
                    SwitchCard(
                        icon = Icons.Outlined.Palette,
                        title = stringResource(R.string.dynamic_color_title),
                        description = stringResource(R.string.dynamic_color_description),
                        checked = uiState.dynamicColor,
                        onCheckedChange = { enabled ->
                            viewModel.setDynamicColor(enabled)
                            onDynamicColorChanged(enabled)
                        },
                        shape = groupedShape(1, cards)
                    )
                }
                SwitchCard(
                    icon = Icons.Outlined.Gradient,
                    title = stringResource(R.string.market_colors_title),
                    description = stringResource(textFor(R.string.market_colors_description, R.string.market_colors_description_bitcoin)),
                    checked = effects.marketColors,
                    onCheckedChange = { effects.marketColors = it },
                    shape = groupedShape(cards - 2, cards)
                )
                SwitchCard(
                    icon = Icons.Outlined.AcUnit,
                    title = stringResource(R.string.seasonal_effects_title),
                    description = stringResource(R.string.seasonal_effects_description),
                    checked = effects.seasonal,
                    onCheckedChange = { effects.seasonal = it },
                    shape = groupedShape(cards - 1, cards)
                )
            }

            SectionHeader(stringResource(R.string.settings_section_general))
            CardGroup {
                // With the numbers hidden the summary is out, so there is nothing to choose.
                val showsNumbers = HideablePart.NUMBERS !in simpleMode.hidden
                // The network is a part of the Bitcoin Home alone.
                val showsNetwork = HideablePart.OTHER_COINS in simpleMode.hidden
                val cards = 2 + (if (showsNumbers) 1 else 0) + (if (showsNetwork) 1 else 0)
                LanguageSection(
                    current = uiState.language,
                    isAutomatic = uiState.isLanguageAutomatic,
                    onSelected = { choice ->
                        val before = uiState.language
                        viewModel.setLanguage(choice)
                        val after = viewModel.uiState.value.language
                        if (after != before) onLanguageChanged(after)
                    },
                    shape = groupedShape(0, cards)
                )
                CurrencySection(
                    current = uiState.currency,
                    isAutomatic = uiState.isCurrencyAutomatic,
                    onSelected = viewModel::setCurrency,
                    shape = groupedShape(1, cards)
                )
                val summary = remember(context) { MarketSummaryPreferences(context) }
                var showSummary by remember { mutableStateOf(summary.isShown) }
                Connected(showsNumbers) {
                    SwitchCard(
                        icon = Icons.Outlined.Speed,
                        title = stringResource(R.string.market_summary_title),
                        description = stringResource(textFor(R.string.market_summary_description, R.string.market_summary_description_bitcoin), AppConfig.Market.LISTED_COINS_COUNT),
                        checked = showSummary,
                        onCheckedChange = {
                            summary.isShown = it
                            showSummary = it
                        },
                        shape = groupedShape(2, cards)
                    )
                }
                val network = remember(context) { BitcoinNetworkPreferences(context) }
                var isNetworkOpen by remember { mutableStateOf(network.isOpen) }
                Connected(showsNetwork) {
                    SwitchCard(
                        icon = Icons.Outlined.Hub,
                        title = stringResource(R.string.network_title),
                        description = stringResource(R.string.network_setting_description),
                        checked = isNetworkOpen,
                        onCheckedChange = {
                            network.isOpen = it
                            isNetworkOpen = it
                        },
                        shape = groupedShape(cards - 1, cards)
                    )
                }
            }

            SectionHeader(stringResource(R.string.settings_section_notifications))
            NotificationSection(
                mode = uiState.notificationMode,
                intervalMinutes = uiState.notificationIntervalMinutes,
                onModeSelected = viewModel::setNotificationMode,
                onIntervalSelected = viewModel::setNotificationInterval
            )
            Footnote(
                stringResource(
                    R.string.settings_prices_note,
                    TimeUnit.MILLISECONDS.toMinutes(AppConfig.Timing.UI_POLLING_INTERVAL_MS).toInt(),
                    TimeUnit.MILLISECONDS.toMinutes(AppConfig.LivePrices.UPDATE_INTERVAL_MS).toInt()
                )
            )
            DailySummarySection(
                enabled = uiState.dailySummary,
                minuteOfDay = uiState.summaryMinuteOfDay,
                onEnabledChange = { enabled ->
                    viewModel.setDailySummary(enabled)
                    if (enabled && isNotificationPermissionMissing(context)) {
                        askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onTimeSelected = viewModel::setSummaryTime
            )
            SectionHeader(stringResource(R.string.settings_section_battery))
            BatterySection()

            val hidden = simpleMode.hidden
            val showsAlerts = HideablePart.ALERTS !in hidden
            val showsNews = HideablePart.NEWS !in hidden
            Connected(showsAlerts || showsNews) {
                SectionHeader(
                    stringResource(
                        when {
                            !showsNews -> R.string.settings_section_only_alerts
                            !showsAlerts -> R.string.news_title
                            else -> R.string.settings_section_alerts
                        }
                    )
                )
            }
            Connected(showsAlerts) {
                Column {
                    PriceAlertsSection(
                        alerts = if (HideablePart.OTHER_COINS in hidden) alerts.filter { it.coinId == AppConfig.Market.BITCOIN_ID } else alerts,
                        onActiveChange = alertsViewModel::setActive,
                        onDelete = alertsViewModel::delete,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    MoveAlertSection(
                        enabled = uiState.moveAlerts,
                        percent = uiState.movePercent,
                        onEnabledChange = { enabled ->
                            viewModel.setMoveAlerts(enabled)
                            if (enabled && isNotificationPermissionMissing(context)) {
                                askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onPercentSelected = viewModel::setMovePercent,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
            Connected(showsNews) {
                NewsNotificationSection(
                    enabled = uiState.newsNotifications,
                    followedTopicIds = uiState.followedTopicIds,
                    onEnabledChange = { enabled ->
                        viewModel.setNewsNotifications(enabled)
                        if (enabled && isNotificationPermissionMissing(context)) {
                            askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onTopicToggled = viewModel::toggleNewsTopic,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            if (googleSignIn != null) {
                AccountSection(
                    account = uiState.account,
                    privacyAccepted = uiState.privacyAccepted,
                    isSigningIn = uiState.isSigningIn,
                    canSignIn = uiState.canSignIn,
                    onPrivacyAcceptedChange = viewModel::setPrivacyAccepted,
                    onSignIn = { viewModel.signIn(googleSignIn) },
                    onSignOut = {
                        viewModel.signOut()
                        onSignedOut()
                    }
                )
            }

            ProjectSection(
                language = uiState.language,
                versionStatus = uiState.versionStatus,
                onShowWelcome = onShowWelcome,
                onRate = rate,
                onChangeAdChoice = onChangeAdChoice
            )
        }
    }
}

/** Settings of a part the simple mode can hide: they leave and come back with it, before the eyes of the user. */
@Composable
private fun ColumnScope.Connected(isShown: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(visible = isShown, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { content() }
}
