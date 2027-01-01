package com.example.crypto_tracker.ui.home

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.crypto_tracker.LocalBarRoom
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.repository.FearGreed
import com.example.crypto_tracker.ui.alerts.CoinAlerts
import com.example.crypto_tracker.ui.alerts.PriceAlertsViewModel
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.portfolio.Holding
import com.example.crypto_tracker.share.shareCoin
import com.example.crypto_tracker.ui.components.UserAccountHeader
import com.example.crypto_tracker.ui.components.appLocale
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.components.switchHaptic
import com.example.crypto_tracker.ui.network.BitcoinNetworkViewModel
import com.example.crypto_tracker.ui.network.NetworkScreen
import com.example.crypto_tracker.ui.network.NetworkSection
import com.example.crypto_tracker.ui.portfolio.HoldingDialog
import com.example.crypto_tracker.ui.portfolio.PortfolioViewModel
import com.example.crypto_tracker.ui.simple.LocalHiddenParts
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.ui.tour.HoldingGuideCard
import com.example.crypto_tracker.ui.tour.LocalTourTargets
import com.example.crypto_tracker.ui.wallet.FromWalletDialog
import com.example.crypto_tracker.ui.wallet.WalletViewModel
import com.example.crypto_tracker.ui.portfolio.newHolding
import kotlinx.coroutines.launch

/**
 * Home screen: top coins ranked by market cap, with expandable cards and per-coin notification pins.
 * Stateful entry point - collects [HomeViewModel] state and shows one-off events. All rendering
 * lives in the stateless [HomeContent].
 *
 * @param topRequests Goes up each time the user asks for the start of the list.
 * @param onStartHere Opens the answers for people who are new to crypto.
 * @param isChoosing Whether the user came from the portfolio to choose a coin for it, and is shown how.
 * @param onChosen The coin is in the portfolio. [onStopChoosing]: the user wants no more help.
 * @param networkViewModel Made only where Bitcoin is alone: nobody else sees the network.
 * @param onShowAllCoins Takes the coins out of what the user hides, and returns how to undo it.
 */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    topRequests: Int = 0,
    onStartHere: () -> Unit = {},
    isChoosing: Boolean = false,
    onChosen: () -> Unit = {},
    onStopChoosing: () -> Unit = {},
    onShowAllCoins: () -> (() -> Unit) = { {} },
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    alertsViewModel: PriceAlertsViewModel = viewModel(factory = PriceAlertsViewModel.Factory),
    portfolioViewModel: PortfolioViewModel = viewModel(factory = PortfolioViewModel.Factory),
    summaryViewModel: MarketSummaryViewModel = viewModel(factory = MarketSummaryViewModel.Factory),
    walletViewModel: WalletViewModel = viewModel(factory = WalletViewModel.Factory),
    networkViewModel: @Composable () -> BitcoinNetworkViewModel = { viewModel(factory = BitcoinNetworkViewModel.Factory) }
) {
    val isTouring = LocalTourTargets.current != null
    val showSummary by summaryViewModel.isShown.collectAsStateWithLifecycle()
    val fearGreed by summaryViewModel.index.collectAsStateWithLifecycle()
    val isFearGreedLoading by summaryViewModel.isLoading.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pinnedCoinIds by viewModel.pinnedCoinIds.collectAsStateWithLifecycle()
    val favoriteCoinIds by viewModel.favoriteCoinIds.collectAsStateWithLifecycle()
    val ownCoinIds by viewModel.ownCoinIds.collectAsStateWithLifecycle()
    val expandedCoinId by viewModel.expandedCoinId.collectAsStateWithLifecycle()
    val loadingChartId by viewModel.loadingChartId.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val alerts by alertsViewModel.alerts.collectAsStateWithLifecycle()
    val longCharts by viewModel.longCharts.collectAsStateWithLifecycle()
    val walletEntries by walletViewModel.entries.collectAsStateWithLifecycle()
    val holdings by portfolioViewModel.holdings.collectAsStateWithLifecycle()
    val hidden = LocalHiddenParts.current
    val showsNumbers = HideablePart.NUMBERS !in hidden
    val heldCoinIds = remember(holdings, hidden) {
        if (HideablePart.PORTFOLIO in hidden) emptySet() else holdings.mapTo(HashSet()) { it.coinId }
    }
    var editedCoinId by rememberSaveable { mutableStateOf<String?>(null) }

    /** The full screen of the network, over Home, which keeps its place. Another tap on Home leaves it. */
    var isNetworkOpen by rememberSaveable { mutableStateOf(false) }
    var handledTopRequests by remember { mutableIntStateOf(topRequests) }
    LaunchedEffect(topRequests) {
        if (topRequests != handledTopRequests) isNetworkOpen = false
        handledTopRequests = topRequests
    }
    val networkCoin = (uiState as? HomeUiState.Success)?.coins?.find { it.id == CoinDescriptions.BITCOIN_ID }
        ?.takeIf { isNetworkOpen && HideablePart.OTHER_COINS in hidden && !isTouring }
    val places = rememberSaveableStateHolder()

    val enableNotifications = rememberNotificationEnabler(
        // Android's question about notifications waits for the end of the tour.
        prompt = if (isTouring) NotificationPrompt.NONE else notifications.prompt,
        onAccessChecked = viewModel::onNotificationAccessChecked,
        onBatteryChecked = viewModel::onBatteryChecked,
        onPermissionRequested = viewModel::onPermissionRequested,
        onPermissionAnswered = viewModel::onPermissionAnswered,
        onDismissPrompt = viewModel::dismissNotificationPrompt,
        onBatteryRefused = viewModel::refuseBatteryPrompt
    )

    LifecycleResumeEffect(viewModel, showsNumbers) {
        viewModel.onScreenShown()
        if (showsNumbers) summaryViewModel.refresh()
        onPauseOrDispose {}
    }

    val haptics = rememberHaptics()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(viewModel, haptics, resources) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.PinChanged -> haptics.perform(switchHaptic(event.pinned))
                is HomeEvent.PinLimitReached -> {
                    haptics.perform(Haptic.REJECT)
                    // Another refusal replaces the message instead of queueing a copy of it.
                    snackbar.currentSnackbarData?.dismiss()
                    launch { snackbar.showSnackbar(resources.getString(R.string.home_pin_limit_reached, event.max)) }
                }
                HomeEvent.FirstFavorite -> launch { snackbar.showSnackbar(resources.getString(R.string.home_favorites_hint)) }
            }
        }
    }

    val context = LocalContext.current
    val locale = appLocale()
    val scope = rememberCoroutineScope()
    val shareFailed = stringResource(R.string.share_failed)
    val share: suspend (CryptoCoin) -> Unit = { coin ->
        val pricesAt = (uiState as? HomeUiState.Success)?.fetchedAtMillis ?: 0L
        // Apart, as the message is waited for until it leaves the screen.
        if (!shareCoin(context, coin, pricesAt, locale)) scope.launch { snackbar.showSnackbar(shareFailed) }
    }
    val onShare by rememberUpdatedState(share)
    val showAllCoins by rememberUpdatedState(onShowAllCoins)
    val openStartHere by rememberUpdatedState(onStartHere)

    val listActions = remember(viewModel) {
        CoinListActions(
            onToggleExpanded = viewModel::toggleExpanded,
            onTogglePinned = viewModel::togglePinned,
            onSearch = viewModel::search,
            onToggleFavorite = viewModel::toggleFavorite,
            onEditHolding = { editedCoinId = it.id },
            onShare = { onShare(it) },
            onStartHere = { openStartHere() },
            onLoadLongChart = viewModel::loadLongChart,
            onToggleOnly = viewModel::toggleOnly,
            onClearFilter = viewModel::clearFilter,
            onShowAll = {
                val undo = showAllCoins()
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val answer = snackbar.showSnackbar(
                        message = resources.getString(R.string.home_showing_all),
                        actionLabel = resources.getString(R.string.undo),
                        duration = SnackbarDuration.Short
                    )
                    if (answer == SnackbarResult.ActionPerformed) undo()
                }
            },
            onCoinsShown = viewModel::onCoinsShown,
            onChartWanted = viewModel::loadDayChart
        )
    }

    Box(modifier = modifier) {
        if (networkCoin != null) NetworkScreen(
            viewModel = networkViewModel(),
            coin = networkCoin,
            isPriceRecent = (uiState as? HomeUiState.Success)?.isStale == false && networkCoin.priceAtMillis == null,
            onBack = { isNetworkOpen = false }
        ) else places.SaveableStateProvider("home") { HomeContent(
            uiState = uiState,
            filter = filter,
            pinnedCoinIds = pinnedCoinIds,
            favoriteCoinIds = favoriteCoinIds,
            ownCoinIds = ownCoinIds,
            heldCoinIds = heldCoinIds,
            bitcoinHolding = holdings.find { it.coinId == CoinDescriptions.BITCOIN_ID },
            expandedCoinId = expandedCoinId,
            loadingChartId = loadingChartId,
            longCharts = longCharts,
            listActions = listActions,
            onRetry = viewModel::refresh,
            showNotificationWarning = notifications.showCard,
            onEnableNotifications = enableNotifications,
            topRequests = topRequests,
            // Left out of the tour: it needs the room on small screens, and it is a lot for a beginner.
            showSummary = showSummary && !isTouring && showsNumbers,
            fearGreed = fearGreed,
            isFearGreedLoading = isFearGreedLoading,
            isChoosing = isChoosing,
            network = if (isTouring) null else { coin, isPriceRecent ->
                NetworkSection(networkViewModel(), coin, isPriceRecent, onSeeAll = { isNetworkOpen = true })
            }
        ) { coin, isPriceRecent ->
            if (HideablePart.ALERTS !in hidden) CoinAlerts(
                coin = coin,
                isPriceRecent = isPriceRecent,
                // The hidden ones take no place here, as the user cannot see nor delete them.
                allAlerts = if (HideablePart.OTHER_COINS in hidden) alerts.filter { it.coinId == coin.id } else alerts,
                onCreate = { target ->
                    alertsViewModel.create(coin, target, isPriceRecent)
                    viewModel.remindIfNotificationsBlocked()
                },
                onActiveChange = alertsViewModel::setActive,
                onDelete = alertsViewModel::delete
            )
        } }
        if (isChoosing && uiState is HomeUiState.Success) {
            // With Bitcoin alone there is no coin to open first.
            HoldingGuideCard(expandedCoinId != null || HideablePart.OTHER_COINS in hidden, onStopChoosing, Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBarRoom.current))
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBarRoom.current))
    }

    (uiState as? HomeUiState.Success)?.coins?.find { it.id == editedCoinId }?.let { coin ->
        if (coin.id == WalletViewModel.BITCOIN_ID && walletEntries.isNotEmpty()) FromWalletDialog(onDismiss = { editedCoinId = null })
        else HoldingDialog(
            holding = holdings.find { it.coinId == coin.id } ?: newHolding(coin),
            coin = coin,
            onSave = {
                portfolioViewModel.save(it)
                editedCoinId = null
                if (isChoosing) onChosen()
            },
            onRemove = {
                portfolioViewModel.remove(coin.id)
                editedCoinId = null
            },
            onDismiss = { editedCoinId = null }
        )
    }
}

/** Stateless Home layout: the list with its search, or Bitcoin alone when the user hides the other coins, and nothing else, unless something needs the user (blocked notifications, old prices). */
@Composable
fun HomeContent(
    uiState: HomeUiState,
    filter: CoinFilter,
    pinnedCoinIds: Set<String>,
    favoriteCoinIds: Set<String>,
    ownCoinIds: Set<String>,
    heldCoinIds: Set<String>,
    expandedCoinId: String?,
    loadingChartId: String?,
    longCharts: Map<String, LongChart>,
    listActions: CoinListActions,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    showNotificationWarning: Boolean = false,
    onEnableNotifications: () -> Unit = {},
    topRequests: Int = 0,
    showSummary: Boolean = false,
    fearGreed: FearGreed? = null,
    isFearGreedLoading: Boolean = false,
    isChoosing: Boolean = false,
    bitcoinHolding: Holding? = null,
    network: (@Composable (coin: CryptoCoin, isPriceRecent: Boolean) -> Unit)? = null,
    coinAlerts: @Composable (coin: CryptoCoin, isPriceRecent: Boolean) -> Unit = { _, _ -> }
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = AppConfig.Design.SCREEN_MARGIN_DP.dp)
    ) {
        if (AppConfig.Account.LOGIN_ENABLED) UserAccountHeader()

        if (showNotificationWarning) {
            NotificationsOffCard(onEnable = onEnableNotifications, modifier = Modifier.padding(top = 8.dp))
        }

        val onlyBitcoin = HideablePart.OTHER_COINS in LocalHiddenParts.current
        when (uiState) {
            is HomeUiState.Loading -> if (onlyBitcoin) BitcoinHomeSkeleton() else CoinListSkeleton(showSummary, hasIndex = fearGreed != null || isFearGreedLoading)
            is HomeUiState.Error -> {
                AppTitle()
                ErrorState(reason = uiState.reason, onRetry = onRetry)
            }
            is HomeUiState.Success -> if (onlyBitcoin) {
                val bitcoin = uiState.coins.find { it.id == CoinDescriptions.BITCOIN_ID }
                // Missing only for the moment between hiding the others and its first price.
                if (bitcoin == null) BitcoinHomeSkeleton() else {
                    val isPriceRecent = !uiState.isStale && bitcoin.priceAtMillis == null
                    BitcoinHome(
                        state = uiState,
                        coin = bitcoin,
                        isNotified = bitcoin.id in pinnedCoinIds,
                        isFavorite = bitcoin.id in favoriteCoinIds,
                        holding = bitcoinHolding,
                        isChartLoading = bitcoin.id == loadingChartId,
                        longChart = longCharts[bitcoin.id],
                        isPriceRecent = isPriceRecent,
                        onToggleNotification = { listActions.onTogglePinned(bitcoin.id) },
                        onChartWanted = { listActions.onChartWanted(bitcoin.id) },
                        actions = CoinCardActions(
                            onToggleFavorite = { listActions.onToggleFavorite(bitcoin.id) },
                            onEditHolding = { listActions.onEditHolding(bitcoin) },
                            onShare = { listActions.onShare(bitcoin) },
                            onStartHere = listActions.onStartHere,
                            onLoadLongChart = { listActions.onLoadLongChart(bitcoin) }
                        ),
                        topRequests = topRequests,
                        showSummary = showSummary,
                        fearGreed = fearGreed,
                        isFearGreedLoading = isFearGreedLoading,
                        isChoosing = isChoosing,
                        network = network?.let { section -> { section(bitcoin, isPriceRecent) } },
                        alerts = { coinAlerts(bitcoin, isPriceRecent) }
                    )
                }
            } else CoinList(
                state = uiState,
                filter = filter,
                pinnedCoinIds = pinnedCoinIds,
                favoriteCoinIds = favoriteCoinIds,
                ownCoinIds = ownCoinIds,
                heldCoinIds = heldCoinIds,
                expandedCoinId = expandedCoinId,
                loadingChartId = loadingChartId,
                longCharts = longCharts,
                actions = listActions,
                topRequests = topRequests,
                showSummary = showSummary,
                fearGreed = fearGreed,
                isFearGreedLoading = isFearGreedLoading,
                isChoosing = isChoosing,
                coinAlerts = coinAlerts
            )
        }
    }
}

@Composable
private fun ColumnScope.ErrorState(reason: HomeError, onRetry: () -> Unit) {
    val title = when (reason) {
        HomeError.NO_CONNECTION -> stringResource(R.string.home_error_no_connection_title)
        HomeError.UNAVAILABLE -> stringResource(R.string.home_error_unavailable_title)
    }
    CenteredColumn {
        Icon(
            imageVector = Icons.Outlined.CloudOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(40.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text(text = stringResource(R.string.home_try_again))
        }
    }
}

/** Fills the remaining height and centers its content. */
@Composable
private fun ColumnScope.CenteredColumn(content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(bottom = LocalBarRoom.current),
        contentAlignment = Alignment.Center
    ) {
        // It scrolls where the window is too low for the button.
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}
