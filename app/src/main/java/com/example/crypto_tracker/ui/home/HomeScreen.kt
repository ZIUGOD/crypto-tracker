package com.example.crypto_tracker.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.ui.alerts.CoinAlerts
import com.example.crypto_tracker.ui.alerts.PriceAlertsViewModel
import com.example.crypto_tracker.ui.components.Haptic
import com.example.crypto_tracker.ui.components.UserAccountHeader
import com.example.crypto_tracker.ui.components.groupedShape
import com.example.crypto_tracker.ui.components.rememberHaptics
import com.example.crypto_tracker.ui.components.switchHaptic
import kotlinx.coroutines.launch

/**
 * Home screen: top coins ranked by market cap, with expandable cards and per-coin notification pins.
 * Stateful entry point - collects [HomeViewModel] state and shows one-off events. All rendering
 * lives in the stateless [HomeContent].
 */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    alertsViewModel: PriceAlertsViewModel = viewModel(factory = PriceAlertsViewModel.Factory)
) {
    val resources = LocalResources.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pinnedCoinIds by viewModel.pinnedCoinIds.collectAsStateWithLifecycle()
    val expandedCoinId by viewModel.expandedCoinId.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val alerts by alertsViewModel.alerts.collectAsStateWithLifecycle()

    val enableNotifications = rememberNotificationEnabler(
        prompt = notifications.prompt,
        onAccessChecked = viewModel::onNotificationAccessChecked,
        onPermissionRequested = viewModel::onPermissionRequested,
        onPermissionAnswered = viewModel::onPermissionAnswered,
        onDismissPrompt = viewModel::dismissNotificationPrompt
    )

    LifecycleResumeEffect(viewModel) {
        viewModel.onScreenShown()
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
            }
        }
    }

    Box(modifier = modifier) {
        HomeContent(
            uiState = uiState,
            pinnedCoinIds = pinnedCoinIds,
            expandedCoinId = expandedCoinId,
            onToggleExpanded = viewModel::toggleExpanded,
            onTogglePinned = viewModel::togglePinned,
            onRetry = viewModel::refresh,
            showNotificationWarning = notifications.showCard,
            onEnableNotifications = enableNotifications
        ) { coin, isPriceRecent ->
            CoinAlerts(
                coin = coin,
                isPriceRecent = isPriceRecent,
                allAlerts = alerts,
                onCreate = { target ->
                    alertsViewModel.create(coin, target, isPriceRecent)
                    viewModel.remindIfNotificationsBlocked()
                },
                onActiveChange = alertsViewModel::setActive,
                onDelete = alertsViewModel::delete
            )
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/** Stateless Home layout: the list and nothing else, unless something needs the user (blocked notifications, old prices). */
@Composable
fun HomeContent(
    uiState: HomeUiState,
    pinnedCoinIds: Set<String>,
    expandedCoinId: String?,
    onToggleExpanded: (String) -> Unit,
    onTogglePinned: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    showNotificationWarning: Boolean = false,
    onEnableNotifications: () -> Unit = {},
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

        when (uiState) {
            is HomeUiState.Loading -> LoadingState()
            is HomeUiState.Error -> ErrorState(reason = uiState.reason, onRetry = onRetry)
            is HomeUiState.Success -> CoinList(
                state = uiState,
                pinnedCoinIds = pinnedCoinIds,
                expandedCoinId = expandedCoinId,
                onToggleExpanded = onToggleExpanded,
                onTogglePinned = onTogglePinned,
                coinAlerts = coinAlerts
            )
        }
    }
}

/** Tells that the prices are old ones, and from when. It floats over the list, so the list never moves for it. */
@Composable
private fun SavedDataPill(savedAt: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.inverseSurface,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Outlined.CloudOff, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(text = stringResource(R.string.home_status_saved, savedAt), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun ColumnScope.LoadingState() {
    val description = stringResource(R.string.home_loading)
    CenteredColumn {
        CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = description })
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
            .weight(1f),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}

@Composable
private fun CoinList(
    state: HomeUiState.Success,
    pinnedCoinIds: Set<String>,
    expandedCoinId: String?,
    onToggleExpanded: (String) -> Unit,
    onTogglePinned: (String) -> Unit,
    coinAlerts: @Composable (CryptoCoin, Boolean) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(AppConfig.Design.GROUP_ITEM_GAP_DP.dp),
            // Room at the end for the pill, so it never hides the last coin.
            contentPadding = PaddingValues(top = 8.dp, bottom = if (state.isStale) 56.dp else AppConfig.Design.SCREEN_MARGIN_DP.dp)
        ) {
            itemsIndexed(items = state.coins, key = { _, coin -> coin.id }, contentType = { _, _ -> "coin" }) { index, coin ->
                CryptoRankCard(
                    coin = coin,
                    isNotified = coin.id in pinnedCoinIds,
                    isExpanded = coin.id == expandedCoinId,
                    onToggleExpand = { onToggleExpanded(coin.id) },
                    onToggleNotification = { onTogglePinned(coin.id) },
                    shape = groupedShape(index, state.coins.size),
                    alerts = { coinAlerts(coin, !state.isStale) }
                )
            }
        }
        AnimatedVisibility(
            visible = state.isStale,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
            enter = fadeIn(),
            exit = fadeOut()
        ) { SavedDataPill(state.lastUpdated) }
    }
}
