package com.example.crypto_tracker.ui.home

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.SimpleModePreferences
import com.example.crypto_tracker.data.preferences.withoutHidden
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.cache.CoinCache
import com.example.crypto_tracker.data.cache.CoinCachePreferences
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.LongHistory
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.model.marketMoodOf
import com.example.crypto_tracker.data.model.sortedByRank
import com.example.crypto_tracker.data.preferences.CurrencyPreferences
import com.example.crypto_tracker.data.preferences.FavoriteCoinsStore
import com.example.crypto_tracker.data.preferences.FavoritePreferences
import com.example.crypto_tracker.data.preferences.InMemoryFavorites
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.data.repository.appCryptoRepository
import com.example.crypto_tracker.data.repository.connectionState
import com.example.crypto_tracker.portfolio.PortfolioStore
import com.example.crypto_tracker.notification.BatteryReminder
import com.example.crypto_tracker.notification.BatteryReminderStore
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
import com.example.crypto_tracker.widget.AndroidPriceWidget
import com.example.crypto_tracker.widget.PriceWidget
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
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

/** The 7 and 30 day chart of a coin. */
sealed interface LongChart {
    data object Loading : LongChart
    data class Ready(val history: LongHistory) : LongChart
    data object Failed : LongChart
}

/** One-off messages for the UI (shown once, never re-delivered on recomposition). */
sealed interface HomeEvent {
    data class PinLimitReached(val max: Int) : HomeEvent
    data class PinChanged(val pinned: Boolean) : HomeEvent

    /** The user just gave a star for the first time: say what it is for. */
    data object FirstFavorite : HomeEvent
}

/** What the Home screen has to ask the user about notifications right now. */
enum class NotificationPrompt {
    NONE,

    /** Open Android's own permission dialog. */
    SYSTEM_PERMISSION,

    /** Show the app's dialog asking to turn notifications on. */
    REMINDER,

    /** Show the app's dialog about battery optimization, which can stop the fixed notification. */
    BATTERY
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
    private val cache: CoinCache = CoinCache.None,
    /** Turns the background sync on while at least one coin is pinned and off otherwise. */
    private val priceSync: PriceSync = PriceSync.None,
    private val promptStore: NotificationPromptStore = NotificationPromptStore.None,
    /** Decides whether the app itself keeps the notification fresh (fixed) or leaves it to the background job. */
    private val notificationSettings: NotificationSettingsStore = InMemoryNotificationSettings(),
    /** The currency chosen in Settings; [repository] already answers in it. */
    private val currency: () -> PriceCurrency = { PriceCurrency.Default },
    /** The state of the connection now, then its changes. */
    private val isOnline: Flow<Boolean> = emptyFlow(),
    /** Shows the favorite coins from the saved prices, so it is told when either changes. */
    private val widget: PriceWidget = PriceWidget.None,
    private val batteryReminder: BatteryReminderStore = BatteryReminderStore.None,
    private val favoriteStore: FavoriteCoinsStore = InMemoryFavorites(),
    /** The coins the user has: listed and priced whatever their rank. */
    private val portfolio: PortfolioStore = PortfolioStore(),
    /** Whether the user hides a part of the app now. What is hidden is neither shown nor asked for. */
    private val hides: (HideablePart) -> Boolean = { false },
    private val now: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private val _uiState = MutableStateFlow(cache.load()?.toState()?.withoutHidden() ?: HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _pinnedCoinIds = MutableStateFlow(pinnedStore.getSelectedCoinIds())
    val pinnedCoinIds: StateFlow<Set<String>> = _pinnedCoinIds.asStateFlow()

    private val _favoriteCoinIds = MutableStateFlow(storedFavorites())
    val favoriteCoinIds: StateFlow<Set<String>> = _favoriteCoinIds.asStateFlow()

    private val _expandedCoinId = MutableStateFlow<String?>(null)
    val expandedCoinId: StateFlow<String?> = _expandedCoinId.asStateFlow()

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    private val _notifications = MutableStateFlow(NotificationUiState())
    val notifications: StateFlow<NotificationUiState> = _notifications.asStateFlow()

    /** The unprompted question is asked once per session; this ViewModel outlives tab switches and rotations. */
    private var launchPromptHandled = false
    private var batteryPromptHandled = false
    private var isBatteryOptimized = false

    private val _loadingChartId = MutableStateFlow<String?>(null)

    /** The open coin whose chart is on its way, so its place can be kept. */
    val loadingChartId: StateFlow<String?> = _loadingChartId.asStateFlow()

    private var chartJob: Job? = null

    /** Coins on screen and the next ones, once the list rests. */
    private val shownCoinIds = MutableStateFlow<List<String>>(emptyList())

    private val _filter = MutableStateFlow(CoinFilter())
    val filter: StateFlow<CoinFilter> = _filter.asStateFlow()

    /** Changes each time the user hides or brings back a part of the app. */
    private val hiddenChanges = MutableStateFlow(0)

    /** Coins listed whatever their rank: those the user chose, and the open one, so its card never vanishes under a tap. */
    val ownCoinIds: StateFlow<Set<String>> =
        combine(_pinnedCoinIds, _favoriteCoinIds, _expandedCoinId, portfolio.holdings, hiddenChanges) { pinned, favorites, open, _, _ ->
            pinned + favorites + heldCoinIds() + setOfNotNull(open)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, _pinnedCoinIds.value + _favoriteCoinIds.value + heldCoinIds())

    /** How the coins the user chose did in 30 days, for the colors behind the screens; see [marketMoodOf]. */
    val marketMood: StateFlow<Double?> =
        combine(_uiState, _pinnedCoinIds, _favoriteCoinIds, portfolio.holdings, hiddenChanges) { state, pinned, favorites, _, _ ->
            (state as? HomeUiState.Success)?.let { marketMoodOf(it.coins, pinned + favorites + heldCoinIds()) }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _longCharts = MutableStateFlow<Map<String, LongChart>>(emptyMap())

    /** The longer charts asked for in this session, by coin id. */
    val longCharts: StateFlow<Map<String, LongChart>> = _longCharts.asStateFlow()

    private val fetchMutex = Mutex()

    init {
        viewModelScope.launch {
            isAppActive.distinctUntilChanged().collectLatest { active ->
                if (!active) return@collectLatest
                coroutineScope {
                    launch { refreshWhenConnectionReturns() }
                    launch { loadShownCharts() }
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

    /** Call when the user hid a part of the app or brought it back: stops or restarts what depends on it, at once. */
    fun onHiddenChanged() {
        _pinnedCoinIds.value = pinnedStore.getSelectedCoinIds()
        _favoriteCoinIds.value = favoriteStore.load().orEmpty()
        hiddenChanges.update { it + 1 }
        if (hides(HideablePart.OTHER_COINS)) startChoosing()
        val shown = (_uiState.value as? HomeUiState.Success)?.let { it.withoutHidden() ?: HomeUiState.Loading }
        if (shown != null) _uiState.value = shown
        priceSync.setEnabled(_pinnedCoinIds.value.isNotEmpty())
        if (_pinnedCoinIds.value.isEmpty()) notifier.cancel() else postFreshPrices()
        widget.onCoinsChanged()
        // Several taps in a row are not several requests: only other coins need new prices.
        val needed = hiddenCoins()
        if (needed != askedWithHidden) {
            // The saved ones first, so the list does not wait for the network to come back.
            if (HideablePart.OTHER_COINS in askedWithHidden && HideablePart.OTHER_COINS !in needed) {
                cache.load()?.toState()?.let { _uiState.value = it }
            }
            refresh()
        }
        askedWithHidden = needed
    }

    private fun hiddenCoins() = setOf(HideablePart.OTHER_COINS, HideablePart.PORTFOLIO).filter(hides)

    private var askedWithHidden = hiddenCoins()

    /** Null when nothing is left to show. */
    private fun HomeUiState.Success.withoutHidden(): HomeUiState.Success? =
        if (!hides(HideablePart.OTHER_COINS)) this
        else copy(coins = coins.filter { it.id == CoinDescriptions.BITCOIN_ID }).takeIf { it.coins.isNotEmpty() }

    /** Manual refresh or retry. */
    fun refresh() {
        viewModelScope.launch { fetchCryptos() }
    }

    /** Accordion behaviour: expanding a card collapses the previous one. */
    fun toggleExpanded(coinId: String) {
        val opened = coinId.takeIf { it != _expandedCoinId.value }
        _expandedCoinId.value = opened
        chartJob?.cancel()
        _loadingChartId.value = null
        if (opened != null) chartJob = viewModelScope.launch { loadChart(opened) }
    }

    /** The list comes without charts. The one of a coin that was just opened is asked for, together with its neighbours'. */
    private suspend fun loadChart(coinId: String) {
        if (!isMissingChart(coinId)) return
        _loadingChartId.value = coinId
        delay(AppConfig.Market.PRICE_HISTORY_DELAY_MS)
        for (wait in AppConfig.Market.PRICE_HISTORY_RETRY_DELAYS_MS + null) {
            // It may have come meanwhile, with the page on screen or a refresh of the list.
            if (!isMissingChart(coinId) || loadCharts(pageFrom(coinId), needed = coinId) || wait == null) break
            delay(wait)
        }
        _loadingChartId.value = null
    }

    /** What the user has in view, first to last. Its charts come in one request, before any card is opened. */
    fun onCoinsShown(coinIds: List<String>) {
        shownCoinIds.value = coinIds
    }

    private suspend fun loadShownCharts() = shownCoinIds.collectLatest { shown ->
        delay(AppConfig.Market.PRICE_HISTORY_REST_MS)
        val first = shown.firstOrNull(::isMissingChart) ?: return@collectLatest
        delay((nextPageAt - now()).coerceIn(0, AppConfig.Market.PRICE_HISTORY_PAGE_INTERVAL_MS))
        nextPageAt = now() + AppConfig.Market.PRICE_HISTORY_PAGE_INTERVAL_MS
        // On its own: scrolling on must not throw away an answer that is already on its way.
        viewModelScope.launch { loadCharts(pageFrom(first)) }
    }

    private var nextPageAt = 0L

    /** Coins the provider has no history of; asking again would bring nothing. */
    private val withoutChart = HashSet<String>()

    private fun isMissingChart(coinId: String) = AppConfig.Market.SHOW_PRICE_CHART && coinId !in withoutChart &&
        listedCoin(coinId)?.priceHistory24h?.isEmpty() == true

    /** [coinId] and the coins after it in the list, those without a chart only. */
    private fun pageFrom(coinId: String): List<CryptoCoin> {
        val state = _uiState.value as? HomeUiState.Success ?: return emptyList()
        return _filter.value.applyTo(state.coins, ownCoinIds.value).dropWhile { it.id != coinId }
            .ifEmpty { listOfNotNull(listedCoin(coinId)) }
            .filter { isMissingChart(it.id) }
            .take(AppConfig.Market.PRICE_HISTORY_PAGE_SIZE)
    }

    /** Whether there is an answer about [needed], even if it is that the coin has no history. */
    private suspend fun loadCharts(coins: List<CryptoCoin>, needed: String? = null): Boolean {
        if (coins.isEmpty()) return false
        val histories = repository.fetchHistories(coins)
        withoutChart += histories.filterValues { it.isEmpty() }.keys
        addHistories(coins.first().currency, histories.filterValues { it.isNotEmpty() })
        return needed in histories
    }

    /** Call when the user wants to see more than a day of [coin]. What is known stays on screen while it is renewed. */
    fun loadLongChart(coin: CryptoCoin) {
        val shown = _longCharts.value[coin.id]
        if (shown == LongChart.Loading) return
        val known = (shown as? LongChart.Ready)?.takeIf { it.history.currency == coin.currency }
        if (known == null) _longCharts.update { it + (coin.id to LongChart.Loading) }
        viewModelScope.launch {
            val history = repository.fetchLongHistory(coin)
            _longCharts.update { it + (coin.id to (history?.let(LongChart::Ready) ?: known ?: LongChart.Failed)) }
        }
    }

    private fun heldCoinIds(): Set<String> =
        if (hides(HideablePart.PORTFOLIO)) emptySet()
        else portfolio.holdings.value.mapTo(HashSet()) { it.coinId }.withoutHidden(hides(HideablePart.OTHER_COINS))

    /** The same for a coin that was just pinned, whose notification shows a chart. */
    private fun loadPinnedChart(coinId: String) {
        if (!AppConfig.Notifications.SHOW_CHART || !isMissingChart(coinId)) return
        viewModelScope.launch {
            loadCharts(pageFrom(coinId))
            val state = _uiState.value as? HomeUiState.Success ?: return@launch
            val hasChart = listedCoin(coinId)?.priceHistory24h?.isNotEmpty() == true
            if (hasChart && coinId in _pinnedCoinIds.value) updateNotification(state, _pinnedCoinIds.value)
        }
    }

    private fun listedCoin(coinId: String): CryptoCoin? =
        (_uiState.value as? HomeUiState.Success)?.coins?.find { it.id == coinId }

    /** The list may have changed since they were asked for: histories in another currency no longer fit it. */
    private fun addHistories(currency: PriceCurrency, histories: Map<String, List<Double>>) {
        val state = _uiState.value as? HomeUiState.Success ?: return
        if (histories.isEmpty()) return
        _uiState.value = state.copy(coins = state.coins.map { coin ->
            histories[coin.id]?.takeIf { coin.currency == currency }?.let { coin.copy(priceHistory24h = it) } ?: coin
        })
    }

    /** Shows only the coins whose name or symbol matches [query]. */
    fun search(query: String) = _filter.update { it.copy(query = query) }

    /**
     * Shows only the coins of [group], or all again. A coin taken out of it meanwhile stays in view until then, so a
     * tap by mistake can be undone.
     */
    fun toggleOnly(group: CoinGroup) = _filter.update {
        if (it.group == group) it.copy(onlyIds = null, group = null) else it.copy(onlyIds = coinsOf(group), group = group)
    }

    private fun coinsOf(group: CoinGroup) = when (group) {
        CoinGroup.FAVORITES -> _favoriteCoinIds.value
        CoinGroup.PINNED -> _pinnedCoinIds.value
    }

    fun toggleFavorite(coinId: String) {
        val current = _favoriteCoinIds.value
        val changed = if (coinId in current) current - coinId else current + coinId
        _favoriteCoinIds.value = changed
        favoriteStore.save(changed)
        widget.onCoinsChanged()
        if (coinId in changed && favoriteStore.takeHint()) _events.tryEmit(HomeEvent.FirstFavorite)
    }

    /**
     * Up to version 1.11 there were only pinned coins; the first start after it makes them favorites too, once. On a
     * new installation nothing is saved yet, and [chooseDefaultCoins] does it.
     */
    private fun storedFavorites(): Set<String> = favoriteStore.load()
        ?: if (pinnedStore.hasSelection()) pinnedStore.getSelectedCoinIds().also(favoriteStore::save) else emptySet()

    /** The ranking does not bring these, so they are asked for by id. The others come with it, without a chart. */
    private fun ownCoinsOutsideTheRanking(): Set<String> = (_favoriteCoinIds.value + heldCoinIds()).filterTo(HashSet()) {
        (listedCoin(it)?.rank ?: 0) !in 1..AppConfig.Market.TOP_COINS_COUNT
    }

    fun clearFilter() {
        _filter.value = CoinFilter()
    }

    /** The whole list with every card closed, for whoever comes to choose a coin. */
    fun startChoosing() {
        clearFilter()
        _expandedCoinId.value?.let(::toggleExpanded)
    }

    /** Pins or unpins [coinId], enforcing [AppConfig.Notifications.MAX_NOTIFIED_COINS]. */
    fun togglePinned(coinId: String) {
        val pinned = _pinnedCoinIds.value
        val current = if (pinned.size < AppConfig.Notifications.MAX_NOTIFIED_COINS) pinned else pinnedCoinsStillListed()
        val max = AppConfig.Notifications.MAX_NOTIFIED_COINS
        when {
            coinId in current -> {
                savePinned(current - coinId)
                _events.tryEmit(HomeEvent.PinChanged(pinned = false))
            }
            current.size >= max -> _events.tryEmit(HomeEvent.PinLimitReached(max))
            else -> {
                savePinned(current + coinId)
                loadPinnedChart(coinId)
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
            _notifications.update { NotificationUiState(prompt = it.prompt.takeIf { shown -> shown == NotificationPrompt.BATTERY } ?: NotificationPrompt.NONE) }
            // Show the prices now instead of waiting for the next refresh.
            if (wasBlocked) {
                postFreshPrices()
                priceSync.setEnabled(_pinnedCoinIds.value.isNotEmpty())
            }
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

    /** Called every time the screen is resumed, after [onNotificationAccessChecked]. */
    fun onBatteryChecked(optimized: Boolean) {
        isBatteryOptimized = optimized
        if (!optimized && _notifications.value.prompt == NotificationPrompt.BATTERY) dismissNotificationPrompt()
        warnAboutBattery()
    }

    /** Once per session, and only when there is a fixed notification to lose. */
    private fun warnAboutBattery() {
        val shown = _notifications.value
        if (batteryPromptHandled || !isBatteryOptimized || !batteryReminder.isDue()) return
        if (shown.blocked || shown.prompt != NotificationPrompt.NONE || _pinnedCoinIds.value.isEmpty()) return
        if (notificationSettings.getMode() != NotificationMode.FIXED) return
        batteryPromptHandled = true
        batteryReminder.markShown()
        _notifications.update { it.copy(prompt = NotificationPrompt.BATTERY) }
    }

    fun refuseBatteryPrompt() {
        batteryReminder.markRefused()
        dismissNotificationPrompt()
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
     * Pinned coins that are in the list on screen. A pinned coin outside the ranking is listed too, but one that no
     * longer exists has no card to unpin and would use up the limit forever; it is forgotten once the limit is hit.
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
     * Fixed mode: the app refreshes the ongoing notification whenever it has new prices, unless the live price service does. Periodic mode: only the
     * background job posts, on its own interval, so browsing the app never produces notifications. Unpinning the
     * last coin removes the notification in both.
     */
    private fun updateNotification(prices: HomeUiState.Success, pinned: Set<String>) {
        if (pinned.isEmpty()) return notifier.cancel()
        if (notificationSettings.getMode() != NotificationMode.FIXED || notifier.isLive()) return
        // The fallback provider does not know every coin: keep the last prices, which show their own time.
        val current = prices.coins.filter { it.priceAtMillis == null }
        if (current.none { it.id in pinned }) return
        notifier.showPortfolioNotification(current, pinned, prices.fetchedAtMillis)
    }

    /** Serialized so a manual refresh never overlaps a polling tick. */
    private suspend fun fetchCryptos() = fetchMutex.withLock {
        // Only show the full loading state while there is no data yet.
        if (_uiState.value !is HomeUiState.Success) {
            _uiState.update { HomeUiState.Loading }
        }

        val prices = if (hides(HideablePart.OTHER_COINS)) fetchBitcoin() else repository.fetchTopCryptos(_pinnedCoinIds.value + setOfNotNull(_expandedCoinId.value) + ownCoinsOutsideTheRanking())
        prices
            .onSuccess(::onMarketDataLoaded)
            .onFailure(::onMarketDataFailed)
    }

    /** The whole list is not even asked for. Saved here, as the repository keeps coins asked for by id elsewhere. */
    private suspend fun fetchBitcoin(): Result<List<CryptoCoin>> =
        repository.fetchCoins(setOf(CoinDescriptions.BITCOIN_ID))
            .mapCatching { it.ifEmpty { throw IOException("No price for Bitcoin") } }
            .onSuccess { cache.save(withSavedOthers(it), now()) }

    /** The hidden coins keep their last prices, marked as old, to be there when they are shown again, even offline. */
    private fun withSavedOthers(bitcoin: List<CryptoCoin>): List<CryptoCoin> {
        val saved = cache.load() ?: return bitcoin
        val others = saved.coins.filter { it.id != CoinDescriptions.BITCOIN_ID && it.currency == bitcoin.first().currency }
        return bitcoin + others.map { it.copy(priceAtMillis = it.priceAtMillis ?: saved.savedAtMillis) }
    }

    private fun onMarketDataLoaded(coins: List<CryptoCoin>) {
        val fetchedAt = now()
        // Asked for before the other coins were hidden, it may bring them all.
        val loaded = HomeUiState.Success(coins, timeLabel(fetchedAt), fetchedAtMillis = fetchedAt).withoutHidden() ?: return
        _uiState.value = loaded
        if (!pinnedStore.hasSelection() && coins.isNotEmpty()) {
            chooseDefaultCoins(coins)
        } else {
            updateNotification(loaded, _pinnedCoinIds.value)
        }
        widget.update()
    }

    /**
     * First launch: starts with the top-ranked coin(s) pinned and starred, so the notification and the widget have
     * something to show; the user is free to change either.
     */
    private fun chooseDefaultCoins(coins: List<CryptoCoin>) {
        val top = coins.sortedByRank().take(AppConfig.Notifications.DEFAULT_PINNED_TOP_COINS)
        val ids = top.mapTo(LinkedHashSet()) { it.id }
        // Before the pins: a star the user gave while the first list loaded stays.
        if (favoriteStore.load() == null) {
            _favoriteCoinIds.value = ids
            favoriteStore.save(ids)
            widget.onCoinsChanged()
        }
        savePinned(ids)
        top.forEach { loadPinnedChart(it.id) }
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
                    isOnline = connectionState(app),
                    widget = AndroidPriceWidget(app),
                    batteryReminder = BatteryReminder(app),
                    favoriteStore = FavoritePreferences(app),
                    portfolio = PortfolioStore.shared(app),
                    hides = SimpleModePreferences(app)::hides
                )
            }
        }
    }
}
