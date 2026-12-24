package com.example.crypto_tracker.ui.home

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.cache.CoinCache
import com.example.crypto_tracker.data.cache.CoinCachePreferences
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.preferences.CurrencyPreferences
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.data.repository.appCryptoRepository
import com.example.crypto_tracker.data.repository.connectionState
import com.example.crypto_tracker.notification.CryptoNotificationManager
import com.example.crypto_tracker.notification.NotificationPreferences
import com.example.crypto_tracker.notification.NotificationPromptStore
import com.example.crypto_tracker.notification.PinnedCoinsStore
import com.example.crypto_tracker.notification.PriceNotifier
import com.example.crypto_tracker.notification.InMemoryNotificationSettings
import com.example.crypto_tracker.notification.NotificationMode
import com.example.crypto_tracker.notification.NotificationSettingsStore
import com.example.crypto_tracker.notification.PriceSync
import com.example.crypto_tracker.notification.WorkManagerPriceSync
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** State of the market ranking list. */
sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Success(
        val coins: List<CryptoCoin>,
        val lastUpdated: String,
        /** True when the prices say nothing about now: saved in an earlier session, or not refreshed for a while. */
        val isStale: Boolean = false,
        val fetchedAtMillis: Long = 0L
    ) : HomeUiState
    data class Error(val reason: HomeError) : HomeUiState
}

/** Why the first load failed. The UI maps each reason to a user-facing instruction; raw errors never reach the user. */
enum class HomeError {
    /** The device is offline or the network is unreachable: the user must connect. */
    NO_CONNECTION,

    /** Any other failure (provider down, rate limit, bad payload): trying again later is the only action. */
    UNAVAILABLE
}

internal fun Throwable.toHomeError(): HomeError = when (this) {
    is UnknownHostException, is ConnectException, is SocketTimeoutException, is NoRouteToHostException ->
        HomeError.NO_CONNECTION
    else -> HomeError.UNAVAILABLE
}

/** One-off messages for the UI (shown once, never re-delivered on recomposition). */
sealed interface HomeEvent {
    data class PinLimitReached(val max: Int) : HomeEvent
    data class PinChanged(val pinned: Boolean) : HomeEvent
}

/** What the Home screen has to ask the user about notifications right now. */
enum class NotificationPrompt {
    NONE,

    /** Open Android's own permission dialog. */
    SYSTEM_PERMISSION,

    /** Show the app's dialog asking to turn notifications on. */
    REMINDER
}

/**
 * [blocked] means notifications cannot be shown right now. [awaitingFirstAnswer] is true while the
 * permission request the app opened by itself has not been answered yet.
 */
data class NotificationUiState(
    val blocked: Boolean = false,
    val prompt: NotificationPrompt = NotificationPrompt.NONE,
    val awaitingFirstAnswer: Boolean = false
) {
    /** The warning card stays for as long as notifications are blocked, but never before the user chose. */
    val showCard: Boolean get() = blocked && !awaitingFirstAnswer
}

/**
 * Owns everything the Home screen needs: market polling, which coins are pinned to the
 * notification bar, which card is expanded, and the notifications themselves.
 * The screen only renders state and forwards user actions.
 */
class HomeViewModel(
    private val repository: ICryptoRepository,
    private val pinnedStore: PinnedCoinsStore,
    private val notifier: PriceNotifier,
    /** Emits true while the app is in the foreground; polling pauses otherwise to save battery and data. */
    private val isAppActive: Flow<Boolean>,
    /** Read once at start so the last known list shows instantly, even offline. */
    cache: CoinCache = CoinCache.None,
    /** Turns the background sync on while at least one coin is pinned and off otherwise. */
    private val priceSync: PriceSync = PriceSync.None,
    private val promptStore: NotificationPromptStore = NotificationPromptStore.None,
    /** Decides whether the app itself keeps the notification fresh (fixed) or leaves it to the background job. */
    private val notificationSettings: NotificationSettingsStore = InMemoryNotificationSettings(),
    /** The currency chosen in Settings; [repository] already answers in it. */
    private val currency: () -> PriceCurrency = { PriceCurrency.Default },
    /** The state of the connection now, then its changes. */
    private val isOnline: Flow<Boolean> = emptyFlow(),
    private val now: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(cache.load()?.toState() ?: HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _pinnedCoinIds = MutableStateFlow(pinnedStore.getSelectedCoinIds())
    val pinnedCoinIds: StateFlow<Set<String>> = _pinnedCoinIds.asStateFlow()

    private val _expandedCoinId = MutableStateFlow<String?>(null)
    val expandedCoinId: StateFlow<String?> = _expandedCoinId.asStateFlow()

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    private val _notifications = MutableStateFlow(NotificationUiState())
    val notifications: StateFlow<NotificationUiState> = _notifications.asStateFlow()

    /** The unprompted question is asked once per session; this ViewModel outlives tab switches and rotations. */
    private var launchPromptHandled = false

    private val fetchMutex = Mutex()

    init {
        viewModelScope.launch {
            isAppActive.distinctUntilChanged().collectLatest { active ->
                if (!active) return@collectLatest
                coroutineScope {
                    launch { refreshWhenConnectionReturns() }
                    pollWhileActive()
                }
            }
        }
    }

    private suspend fun refreshWhenConnectionReturns() {
        isOnline.distinctUntilChanged().drop(1).filter { it }.collect { fetchCryptos() }
    }

    /** Fetches immediately, then every [AppConfig.Timing.UI_POLLING_INTERVAL_MS], until cancelled. */
    private suspend fun pollWhileActive() {
        markStaleIfOld() // The app may come back hours later, with the prices it had when it was left.
        while (true) {
            fetchCryptos()
            delay(AppConfig.Timing.UI_POLLING_INTERVAL_MS)
        }
    }

    /**
     * Called every time the screen is shown. After a currency change the old prices stay, in their own currency
     * and marked as saved data, until the new ones arrive (or for as long as there is no connection).
     */
    fun onScreenShown() {
        val shown = _uiState.value as? HomeUiState.Success ?: return
        if (shown.coins.all { it.currency == currency() }) return
        _uiState.value = shown.asStale()
        refresh()
    }

    /** Manual refresh or retry. */
    fun refresh() {
        viewModelScope.launch { fetchCryptos() }
    }

    /** Accordion behaviour: expanding a card collapses the previous one. */
    fun toggleExpanded(coinId: String) {
        _expandedCoinId.update { current -> if (current == coinId) null else coinId }
    }

    /** Pins or unpins [coinId], enforcing [AppConfig.Notifications.MAX_NOTIFIED_COINS]. */
    fun togglePinned(coinId: String) {
        val current = pinnedCoinsStillListed()
        val max = AppConfig.Notifications.MAX_NOTIFIED_COINS
        when {
            coinId in current -> {
                savePinned(current - coinId)
                _events.tryEmit(HomeEvent.PinChanged(pinned = false))
            }
            current.size >= max -> _events.tryEmit(HomeEvent.PinLimitReached(max))
            else -> {
                savePinned(current + coinId)
                _events.tryEmit(HomeEvent.PinChanged(pinned = true))
                remindIfNotificationsBlocked()
            }
        }
    }

    /** Call when the user just asked for something that arrives as a notification: Android may not show it. */
    fun remindIfNotificationsBlocked() {
        _notifications.update { if (it.blocked) it.copy(prompt = NotificationPrompt.REMINDER) else it }
    }

    /**
     * Called every time the screen is resumed, so it also catches changes made in the system settings.
     *
     * @param blocked Whether the price notification cannot be shown.
     * @param canRequestPermission Whether the Android 13+ notification permission is still missing.
     */
    fun onNotificationAccessChecked(blocked: Boolean, canRequestPermission: Boolean) {
        val wasBlocked = _notifications.value.blocked
        if (!blocked) {
            _notifications.value = NotificationUiState()
            // Show the prices now instead of waiting for the next refresh.
            if (wasBlocked) postFreshPrices()
            return
        }
        if (launchPromptHandled) {
            _notifications.update { it.copy(blocked = true) }
            return
        }
        launchPromptHandled = true
        val prompt = launchPrompt(canRequestPermission)
        _notifications.value = NotificationUiState(
            blocked = true,
            prompt = prompt,
            awaitingFirstAnswer = prompt == NotificationPrompt.SYSTEM_PERMISSION
        )
    }

    /** The system permission dialog is about to be opened. */
    fun onPermissionRequested() {
        promptStore.markPermissionRequested()
        dismissNotificationPrompt()
    }

    /** The system permission dialog was closed, whatever the user chose. */
    fun onPermissionAnswered() {
        _notifications.update { it.copy(awaitingFirstAnswer = false) }
    }

    fun dismissNotificationPrompt() {
        _notifications.update { it.copy(prompt = NotificationPrompt.NONE) }
    }

    private fun launchPrompt(canRequestPermission: Boolean) = when {
        canRequestPermission && !promptStore.wasPermissionRequested() -> NotificationPrompt.SYSTEM_PERMISSION
        AppConfig.Notifications.REMIND_BLOCKED_ON_LAUNCH -> NotificationPrompt.REMINDER
        else -> NotificationPrompt.NONE
    }

    private fun postFreshPrices() {
        val state = _uiState.value as? HomeUiState.Success ?: return
        if (!state.isStale) updateNotification(state, _pinnedCoinIds.value)
    }

    /**
     * Pinned coins that are in the list on screen. A pinned coin that dropped out of the ranking has no card to
     * unpin and would otherwise use up the limit forever; it is forgotten on the user's next pin change.
     */
    private fun pinnedCoinsStillListed(): Set<String> {
        val pinned = _pinnedCoinIds.value
        val listed = (_uiState.value as? HomeUiState.Success)?.coins?.mapTo(HashSet()) { it.id } ?: return pinned
        return pinned.filterTo(LinkedHashSet()) { it in listed }
    }

    private fun savePinned(coinIds: Set<String>) {
        _pinnedCoinIds.value = coinIds
        pinnedStore.setSelectedCoinIds(coinIds)
        priceSync.setEnabled(coinIds.isNotEmpty())
        (_uiState.value as? HomeUiState.Success)?.let { updateNotification(it, coinIds) }
    }

    /**
     * Fixed mode: the app refreshes the ongoing notification whenever it has new prices. Periodic mode: only the
     * background job posts, on its own interval, so browsing the app never produces notifications. Unpinning the
     * last coin removes the notification in both.
     */
    private fun updateNotification(prices: HomeUiState.Success, pinned: Set<String>) {
        if (pinned.isEmpty()) return notifier.cancel()
        if (notificationSettings.getMode() != NotificationMode.FIXED) return
        notifier.showPortfolioNotification(prices.coins, pinned, prices.fetchedAtMillis)
    }

    /** Serialized so a manual refresh never overlaps a polling tick. */
    private suspend fun fetchCryptos() = fetchMutex.withLock {
        // Only show the full loading state while there is no data yet.
        if (_uiState.value !is HomeUiState.Success) {
            _uiState.update { HomeUiState.Loading }
        }

        repository.fetchTopCryptos()
            .onSuccess(::onMarketDataLoaded)
            .onFailure(::onMarketDataFailed)
    }

    private fun onMarketDataLoaded(coins: List<CryptoCoin>) {
        val fetchedAt = now()
        val loaded = HomeUiState.Success(coins, timeLabel(fetchedAt), fetchedAtMillis = fetchedAt)
        _uiState.value = loaded
        if (!pinnedStore.hasSelection() && coins.isNotEmpty()) {
            pinDefaultCoins(coins)
        } else {
            updateNotification(loaded, _pinnedCoinIds.value)
        }
    }

    /** First launch: starts with the top-ranked coin(s) pinned; the user is free to unpin them. */
    private fun pinDefaultCoins(coins: List<CryptoCoin>) {
        val top = coins.sortedBy { it.rank }.take(AppConfig.Notifications.DEFAULT_PINNED_TOP_COINS)
        savePinned(top.mapTo(LinkedHashSet()) { it.id })
    }

    private fun onMarketDataFailed(error: Throwable) {
        // Keep showing the last good data when a refresh fails, but not as if it were current.
        if (_uiState.value is HomeUiState.Success) markStaleIfOld()
        else _uiState.value = HomeUiState.Error(error.toHomeError())
    }

    private fun markStaleIfOld() {
        val shown = _uiState.value as? HomeUiState.Success ?: return
        if (!isRecent(shown.fetchedAtMillis)) _uiState.value = shown.asStale()
    }

    /** A time in the future (clock changed) cannot be trusted, so it counts as old. */
    private fun isRecent(fetchedAtMillis: Long) = now() - fetchedAtMillis in 0 until AppConfig.Timing.PRICES_RECENT_FOR_MS

    private fun HomeUiState.Success.asStale() = copy(isStale = true, lastUpdated = timeLabel(fetchedAtMillis))

    /** The time alone, or with the date when it was on another day. */
    private fun timeLabel(millis: Long): String {
        val day = SimpleDateFormat("yyyyMMdd", Locale.US)
        val sameDay = day.format(Date(millis)) == day.format(Date(now()))
        val pattern = if (sameDay) AppConfig.Timing.LAST_UPDATED_TIME_PATTERN else AppConfig.Timing.CACHED_DATE_TIME_PATTERN
        // Made each time: the language or the time zone may have changed since the last one.
        return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
    }

    /** The background job may have saved these a moment ago, in which case they are not marked as saved data. */
    private fun CachedCoins.toState() =
        HomeUiState.Success(coins, timeLabel(savedAtMillis), isStale = !isRecent(savedAtMillis), fetchedAtMillis = savedAtMillis)

    companion object {
        private fun appInForeground(): Flow<Boolean> =
            ProcessLifecycleOwner.get().lifecycle.currentStateFlow
                .map { it.isAtLeast(Lifecycle.State.STARTED) }

        /** Production wiring. Tests construct [HomeViewModel] directly with fakes. */
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val cache = CoinCachePreferences(app)
                val notificationPrefs = NotificationPreferences(app)
                HomeViewModel(
                    repository = appCryptoRepository(app, cache),
                    pinnedStore = notificationPrefs,
                    notifier = CryptoNotificationManager(app),
                    isAppActive = appInForeground(),
                    cache = cache,
                    priceSync = WorkManagerPriceSync(app),
                    promptStore = notificationPrefs,
                    notificationSettings = notificationPrefs,
                    currency = CurrencyPreferences(app)::getCurrency,
                    isOnline = connectionState(app)
                )
            }
        }
    }
}
