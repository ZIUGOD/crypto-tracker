package com.example.crypto_tracker.ui.home

import androidx.lifecycle.viewModelScope
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.config.AppConfig.Timing
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.cache.CoinCache
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.LongHistory
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.preferences.BatteryReminderStore
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import com.example.crypto_tracker.data.preferences.FavoritePreferences
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.InMemoryFavorites
import com.example.crypto_tracker.data.preferences.InMemoryNotificationSettings
import com.example.crypto_tracker.data.preferences.NotificationMode
import com.example.crypto_tracker.data.preferences.NotificationPromptStore
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.notification.PriceNotifier
import com.example.crypto_tracker.notification.PriceSync
import com.example.crypto_tracker.portfolio.Holding
import com.example.crypto_tracker.portfolio.PortfolioStore
import com.example.crypto_tracker.widget.PriceWidget
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.UnknownHostException
import java.util.TimeZone

class HomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private class FakeRepository(var result: Result<List<CryptoCoin>>) : ICryptoRepository {
        var calls = 0
        val focuses = mutableListOf<Set<String>>()
        val historiesAsked = mutableListOf<List<String>>()
        override suspend fun fetchTopCryptos(focus: Set<String>): Result<List<CryptoCoin>> {
            calls++
            focuses += focus
            return result
        }

        /** One entry per request. */
        override suspend fun fetchHistories(coins: List<CryptoCoin>): Map<String, List<Double>> {
            historiesAsked += coins.map { it.id }
            return if (refusals-- > 0) emptyMap() else coins.associate { it.id to history }
        }

        var refusals = 0
        var history: List<Double> = emptyList()

        var longHistory: LongHistory? = null
        override suspend fun fetchLongHistory(coin: CryptoCoin) = longHistory
    }

    /** [initial] null means the user never chose (first launch); the default is "chose nothing". */
    private class FakeStore(initial: Set<String>? = emptySet()) : PinnedCoinsStore {
        private var ids = initial
        override fun hasSelection() = ids != null
        override fun getSelectedCoinIds() = ids.orEmpty()
        override fun setSelectedCoinIds(coinIds: Set<String>) {
            ids = coinIds
        }
    }

    private class FakePromptStore(var requested: Boolean = false) : NotificationPromptStore {
        override fun wasPermissionRequested() = requested
        override fun markPermissionRequested() {
            requested = true
        }
    }

    private class FakeNotifier : PriceNotifier {
        val shown = mutableListOf<Set<String>>()
        val times = mutableListOf<Long>()
        override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) {
            shown += selectedCoinIds
            times += fetchedAtMillis
        }

        var cancels = 0
        override fun cancel() { cancels++ }
    }

    private fun coin(id: String, rank: Int) = CryptoCoin(id, rank, id.uppercase(), id, 100.0, 1.0)

    private val coins = (1..8).map { coin("coin$it", it) }
    private val repository = FakeRepository(Result.success(coins))
    private val notifier = FakeNotifier()
    private val appActive = MutableStateFlow(true)

    private fun viewModel(store: PinnedCoinsStore = FakeStore(), repo: ICryptoRepository = repository) =
        HomeViewModel(repo, store, notifier, appActive)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun HomeViewModel.settle() {
        dispatcher.scheduler.runCurrent()
    }

    @Test
    fun startsLoading() {
        val vm = viewModel()
        assertTrue(vm.uiState.value is HomeUiState.Loading)
        vm.viewModelScope.cancel()
    }

    @Test
    fun emitsSuccessWithCoins() = runTest(dispatcher) {
        val vm = viewModel()
        vm.settle()

        assertEquals(coins, (vm.uiState.value as HomeUiState.Success).coins)
        vm.viewModelScope.cancel()
    }

    @Test
    fun coinsOfThePortfolioAreListedAndPricedWhateverTheirRank() = runTest(dispatcher) {
        val portfolio = PortfolioStore()
        val vm = HomeViewModel(repository, FakeStore(), notifier, appActive, portfolio = portfolio)
        portfolio.put(Holding("far", "FAR", "Far", 1.0))
        portfolio.put(Holding("coin1", "COIN1", "coin1", 1.0))
        vm.settle()
        assertEquals(setOf("far", "coin1"), vm.ownCoinIds.value)

        vm.refresh()
        vm.settle()
        assertEquals(setOf("far"), repository.focuses.last()) // The other one comes with the ranking.
        vm.viewModelScope.cancel()
    }

    @Test
    fun theLongChartCanFailAndThenArrive() = runTest(dispatcher) {
        val vm = viewModel()
        vm.settle()

        vm.loadLongChart(coins[0])
        assertEquals(LongChart.Loading, vm.longCharts.value["coin1"])
        vm.settle()
        assertEquals(LongChart.Failed, vm.longCharts.value["coin1"])

        val history = LongHistory(listOf(1L), listOf(1.0), PriceCurrency.USD)
        repository.longHistory = history
        vm.loadLongChart(coins[0])
        vm.settle()
        assertEquals(LongChart.Ready(history), vm.longCharts.value["coin1"])

        // One that is known is not lost when it cannot be renewed.
        repository.longHistory = null
        vm.loadLongChart(coins[0])
        vm.settle()
        assertEquals(LongChart.Ready(history), vm.longCharts.value["coin1"])
        vm.viewModelScope.cancel()
    }

    @Test
    fun emitsErrorWhenFirstLoadFails() = runTest(dispatcher) {
        val vm = viewModel(repo = FakeRepository(Result.failure(Exception("boom"))))
        vm.settle()

        assertEquals(HomeUiState.Error(HomeError.UNAVAILABLE), vm.uiState.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun reportsNoConnectionWhenTheDeviceIsOffline() = runTest(dispatcher) {
        val vm = viewModel(repo = FakeRepository(Result.failure(UnknownHostException("api.coingecko.com"))))
        vm.settle()

        assertEquals(HomeUiState.Error(HomeError.NO_CONNECTION), vm.uiState.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun serverFailuresAreNotReportedAsNoConnection() {
        assertEquals(HomeError.UNAVAILABLE, java.io.IOException("HTTP 429 from https://x").toHomeError())
        assertEquals(HomeError.NO_CONNECTION, java.net.SocketTimeoutException().toHomeError())
    }

    @Test
    fun keepsLastDataWhenARefreshFails() = runTest(dispatcher) {
        val repo = FakeRepository(Result.success(coins))
        val vm = viewModel(repo = repo)
        vm.settle()

        repo.result = Result.failure(Exception("offline"))
        vm.refresh()
        vm.settle()

        assertTrue(vm.uiState.value is HomeUiState.Success)
        vm.viewModelScope.cancel()
    }

    @Test
    fun pinsOnlyTheTopRankedCoinOnFirstLaunch() = runTest(dispatcher) {
        val store = FakeStore(initial = null)
        val sync = FakePriceSync()
        val shuffled = FakeRepository(Result.success(coins.reversed()))
        val vm = HomeViewModel(shuffled, store, notifier, appActive, priceSync = sync)
        vm.settle()

        assertEquals(setOf("coin1"), vm.pinnedCoinIds.value)
        assertEquals(setOf("coin1"), store.getSelectedCoinIds())
        assertEquals(listOf(setOf("coin1")), notifier.shown)
        assertEquals(listOf(true), sync.states)
        vm.viewModelScope.cancel()
    }

    @Test
    fun doesNotPinAgainAfterTheUserUnpinsEverything() = runTest(dispatcher) {
        val store = FakeStore(initial = null)
        val vm = viewModel(store = store)
        vm.settle()

        vm.togglePinned("coin1")
        vm.refresh()
        vm.settle()

        assertEquals(emptySet<String>(), vm.pinnedCoinIds.value)
        assertTrue(store.hasSelection())
        vm.viewModelScope.cancel()
    }

    @Test
    fun waitsForALoadedListBeforePinningTheDefault() = runTest(dispatcher) {
        val store = FakeStore(initial = null)
        val repo = FakeRepository(Result.failure(Exception("offline")))
        val vm = viewModel(store = store, repo = repo)
        vm.settle()
        assertTrue(!store.hasSelection())

        repo.result = Result.success(coins)
        vm.refresh()
        vm.settle()

        assertEquals(setOf("coin1"), store.getSelectedCoinIds())
        vm.viewModelScope.cancel()
    }

    private fun viewModelWithPrompts(prompts: NotificationPromptStore, pinned: Set<String> = emptySet()) =
        HomeViewModel(repository, FakeStore(pinned), notifier, appActive, promptStore = prompts)

    @Test
    fun blockedOnTheVeryFirstLaunch_asksForTheSystemPermissionOnce() {
        val prompts = FakePromptStore()
        val vm = viewModelWithPrompts(prompts)

        vm.onNotificationAccessChecked(blocked = true, canRequestPermission = true)
        assertEquals(NotificationPrompt.SYSTEM_PERMISSION, vm.notifications.value.prompt)

        vm.onPermissionRequested()
        vm.onNotificationAccessChecked(blocked = true, canRequestPermission = true)
        vm.onPermissionAnswered()

        assertTrue(prompts.requested)
        assertEquals(NotificationUiState(blocked = true), vm.notifications.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun theWarningCardWaitsForTheAnswerToTheFirstPermissionRequest() {
        val vm = viewModelWithPrompts(FakePromptStore())

        vm.onNotificationAccessChecked(blocked = true, canRequestPermission = true)
        assertTrue(!vm.notifications.value.showCard)

        vm.onPermissionRequested()
        vm.onNotificationAccessChecked(blocked = true, canRequestPermission = true)
        assertTrue(!vm.notifications.value.showCard)

        vm.onPermissionAnswered()
        assertTrue(vm.notifications.value.showCard)
        vm.viewModelScope.cancel()
    }

    @Test
    fun theWarningCardStaysWhileTheUserAsksAgainFromIt() {
        val vm = viewModelWithPrompts(FakePromptStore(requested = true))
        vm.onNotificationAccessChecked(blocked = true, canRequestPermission = true)

        vm.onPermissionRequested()

        assertTrue(vm.notifications.value.showCard)
        vm.viewModelScope.cancel()
    }

    @Test
    fun blockedOnALaterLaunch_showsTheReminderOncePerSession() {
        val vm = viewModelWithPrompts(FakePromptStore(requested = true))

        vm.onNotificationAccessChecked(blocked = true, canRequestPermission = true)
        assertEquals(NotificationPrompt.REMINDER, vm.notifications.value.prompt)

        vm.dismissNotificationPrompt()
        vm.onNotificationAccessChecked(blocked = true, canRequestPermission = true)

        assertEquals(NotificationUiState(blocked = true), vm.notifications.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun optimizedBattery_isExplainedOncePerSession_andSurvivesARotation() {
        val vm = viewModelWithBattery()
        fun resume(optimized: Boolean) {
            vm.onNotificationAccessChecked(blocked = false, canRequestPermission = false)
            vm.onBatteryChecked(optimized)
        }

        resume(optimized = true)
        assertEquals(NotificationPrompt.BATTERY, vm.notifications.value.prompt)
        resume(optimized = true)
        assertEquals("still open after a rotation", NotificationPrompt.BATTERY, vm.notifications.value.prompt)

        vm.dismissNotificationPrompt()
        resume(optimized = true)
        assertEquals(NotificationPrompt.NONE, vm.notifications.value.prompt)
        vm.viewModelScope.cancel()
    }

    private class FakeBatteryReminder(var due: Boolean = true) : BatteryReminderStore {
        var shown = 0
        var refused = 0
        override fun isDue() = due
        override fun markShown() { shown++ }
        override fun markRefused() { refused++ }
    }

    private fun viewModelWithBattery(
        reminder: BatteryReminderStore = FakeBatteryReminder(),
        pinned: Set<String> = setOf("coin1"),
        mode: NotificationMode = NotificationMode.FIXED
    ) = HomeViewModel(
        repository, FakeStore(pinned), notifier, appActive,
        promptStore = FakePromptStore(requested = true),
        notificationSettings = InMemoryNotificationSettings(mode),
        batteryReminder = reminder
    )

    @Test
    fun optimizedBattery_isNotMentionedWhileTheNotificationNeverStopped() {
        val reminder = FakeBatteryReminder(due = false)
        val vm = viewModelWithBattery(reminder)
        vm.onNotificationAccessChecked(blocked = false, canRequestPermission = false)
        vm.onBatteryChecked(optimized = true)

        assertEquals(NotificationPrompt.NONE, vm.notifications.value.prompt)
        assertEquals(0, reminder.shown)

        reminder.due = true
        vm.onBatteryChecked(optimized = true)
        assertEquals(NotificationPrompt.BATTERY, vm.notifications.value.prompt)
        vm.refuseBatteryPrompt()
        assertEquals(NotificationPrompt.NONE, vm.notifications.value.prompt)
        assertEquals(1 to 1, reminder.shown to reminder.refused)
        vm.viewModelScope.cancel()
    }

    @Test
    fun optimizedBattery_isNotMentionedWithoutAFixedNotificationToLose() {
        val nothingPinned = viewModelWithBattery(pinned = emptySet())
        nothingPinned.onBatteryChecked(optimized = true)
        assertEquals(NotificationPrompt.NONE, nothingPinned.notifications.value.prompt)
        nothingPinned.viewModelScope.cancel()

        val periodic = viewModelWithBattery(mode = NotificationMode.PERIODIC)
        periodic.onBatteryChecked(optimized = true)
        assertEquals(NotificationPrompt.NONE, periodic.notifications.value.prompt)
        periodic.viewModelScope.cancel()

        val blocked = viewModelWithBattery()
        blocked.onNotificationAccessChecked(blocked = true, canRequestPermission = false)
        blocked.onBatteryChecked(optimized = true)
        assertEquals("one question at a time", NotificationPrompt.REMINDER, blocked.notifications.value.prompt)
        blocked.viewModelScope.cancel()
    }

    @Test
    fun optimizationTurnedOff_closesTheExplanation() {
        val vm = viewModelWithBattery()
        vm.onBatteryChecked(optimized = true)
        vm.onBatteryChecked(optimized = false)

        assertEquals(NotificationPrompt.NONE, vm.notifications.value.prompt)
        vm.viewModelScope.cancel()
    }

    @Test
    fun blockedInSystemSettings_showsTheReminderInsteadOfAPermissionRequest() {
        val vm = viewModelWithPrompts(FakePromptStore())

        vm.onNotificationAccessChecked(blocked = true, canRequestPermission = false)

        assertEquals(NotificationPrompt.REMINDER, vm.notifications.value.prompt)
        vm.viewModelScope.cancel()
    }

    @Test
    fun pinningWhileBlocked_remindsButUnpinningDoesNot() {
        val vm = viewModelWithPrompts(FakePromptStore(requested = true))
        vm.onNotificationAccessChecked(blocked = true, canRequestPermission = false)
        vm.dismissNotificationPrompt()

        vm.togglePinned("coin2")
        assertEquals(NotificationPrompt.REMINDER, vm.notifications.value.prompt)

        vm.dismissNotificationPrompt()
        vm.togglePinned("coin2")
        assertEquals(NotificationPrompt.NONE, vm.notifications.value.prompt)
        vm.viewModelScope.cancel()
    }

    @Test
    fun unblockingNotifications_postsThePinnedPricesRightAway() = runTest(dispatcher) {
        val vm = viewModelWithPrompts(FakePromptStore(requested = true), pinned = setOf("coin1"))
        vm.settle()
        vm.onNotificationAccessChecked(blocked = true, canRequestPermission = true)
        notifier.shown.clear()

        vm.onNotificationAccessChecked(blocked = false, canRequestPermission = false)

        assertEquals(NotificationUiState(), vm.notifications.value)
        assertEquals(listOf(setOf("coin1")), notifier.shown)
        vm.viewModelScope.cancel()
    }

    @Test
    fun keepsTheUsersSelectionAfterFirstLaunch() = runTest(dispatcher) {
        val vm = viewModel(store = FakeStore(initial = setOf("coin5")))
        vm.settle()

        assertEquals(setOf("coin5"), vm.pinnedCoinIds.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun togglePinned_addsAndRemoves() = runTest(dispatcher) {
        val store = FakeStore(initial = setOf("coin1"))
        val vm = viewModel(store = store)
        vm.settle()

        vm.togglePinned("coin2")
        assertEquals(setOf("coin1", "coin2"), store.getSelectedCoinIds())

        vm.togglePinned("coin1")
        assertEquals(setOf("coin2"), vm.pinnedCoinIds.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun togglePinned_refreshesNotifications() = runTest(dispatcher) {
        val vm = viewModel(store = FakeStore(setOf("coin1")))
        vm.settle()
        notifier.shown.clear()

        vm.togglePinned("coin2")

        assertEquals(listOf(setOf("coin1", "coin2")), notifier.shown)
        vm.viewModelScope.cancel()
    }

    @Test
    fun togglePinned_rejectsBeyondTheLimitAndEmitsEvent() = runTest(dispatcher) {
        val max = AppConfig.Notifications.MAX_NOTIFIED_COINS
        val full = coins.take(max).map { it.id }.toSet()
        val vm = viewModel(store = FakeStore(initial = full))
        vm.settle()

        var event: HomeEvent? = null
        val job = launch(dispatcher) { event = vm.events.first() }
        dispatcher.scheduler.runCurrent()

        vm.togglePinned("coin8")
        dispatcher.scheduler.runCurrent()

        assertEquals(full, vm.pinnedCoinIds.value)
        assertEquals(HomeEvent.PinLimitReached(max), event)
        job.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun pinningAndUnpinning_tellTheScreenWhatHappened() = runTest(dispatcher) {
        val vm = viewModel(store = FakeStore(setOf("coin1")))
        vm.settle()
        val events = mutableListOf<HomeEvent>()
        val job = launch(dispatcher) { vm.events.collect { events += it } }
        dispatcher.scheduler.runCurrent()

        vm.togglePinned("coin5")
        dispatcher.scheduler.runCurrent()
        vm.togglePinned("coin5")
        dispatcher.scheduler.runCurrent()

        assertEquals(listOf(HomeEvent.PinChanged(pinned = true), HomeEvent.PinChanged(pinned = false)), events)
        job.cancel()
        vm.viewModelScope.cancel()
    }

    private class FakePriceSync : PriceSync {
        val states = mutableListOf<Boolean>()
        override fun setEnabled(enabled: Boolean) {
            states += enabled
        }
    }

    @Test
    fun backgroundSync_isOnWhileSomethingIsPinnedAndOffOtherwise() = runTest(dispatcher) {
        val sync = FakePriceSync()
        val vm = HomeViewModel(repository, FakeStore(), notifier, appActive, priceSync = sync)
        vm.settle()

        vm.togglePinned("coin1")
        vm.togglePinned("coin2")
        vm.togglePinned("coin1")
        vm.togglePinned("coin2")

        assertEquals(listOf(true, true, true, false), sync.states)
        vm.viewModelScope.cancel()
    }

    @Test
    fun periodicMode_theAppNeverPostsTheNotificationItself() = runTest(dispatcher) {
        val settings = InMemoryNotificationSettings(NotificationMode.PERIODIC)
        val vm = HomeViewModel(repository, FakeStore(), notifier, appActive, notificationSettings = settings)
        vm.settle()

        vm.togglePinned("coin1")
        vm.refresh()
        vm.settle()

        assertTrue(notifier.shown.isEmpty())
        vm.viewModelScope.cancel()
    }

    @Test
    fun periodicMode_pinningStillArmsTheBackgroundJob() = runTest(dispatcher) {
        val sync = FakePriceSync()
        val settings = InMemoryNotificationSettings(NotificationMode.PERIODIC)
        val vm = HomeViewModel(repository, FakeStore(), notifier, appActive, priceSync = sync, notificationSettings = settings)
        vm.settle()

        vm.togglePinned("coin1")

        assertTrue(sync.states.contains(true))
        vm.viewModelScope.cancel()
    }

    @Test
    fun fixedMode_theAppKeepsPostingTheNotification() = runTest(dispatcher) {
        val vm = HomeViewModel(repository, FakeStore(), notifier, appActive)
        vm.settle()

        vm.togglePinned("coin1")

        assertTrue(notifier.shown.isNotEmpty())
        vm.viewModelScope.cancel()
    }

    @Test
    fun aPinnedCoinThatLeftTheRanking_doesNotUseUpTheLimit() = runTest(dispatcher) {
        val max = AppConfig.Notifications.MAX_NOTIFIED_COINS
        val store = FakeStore(initial = (coins.take(max - 1).map { it.id } + "gone").toSet())
        val vm = viewModel(store = store)
        vm.settle()

        vm.togglePinned("coin8")

        assertEquals((coins.take(max - 1).map { it.id } + "coin8").toSet(), store.getSelectedCoinIds())
        vm.viewModelScope.cancel()
    }

    @Test
    fun startChoosing_closesTheOpenCoinAndShowsTheWholeList() {
        val vm = viewModel()

        vm.toggleExpanded("coin1")
        vm.search("bit")
        vm.startChoosing()

        assertNull(vm.expandedCoinId.value)
        assertFalse(vm.filter.value.isActive)

        vm.startChoosing()
        assertNull(vm.expandedCoinId.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun toggleExpanded_isAnAccordion() {
        val vm = viewModel()

        vm.toggleExpanded("coin1")
        assertEquals("coin1", vm.expandedCoinId.value)

        vm.toggleExpanded("coin2")
        assertEquals("coin2", vm.expandedCoinId.value)

        vm.toggleExpanded("coin2")
        assertNull(vm.expandedCoinId.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun polls_everyIntervalWhileTheAppIsActive() = runTest(dispatcher) {
        val repo = FakeRepository(Result.success(coins))
        val vm = viewModel(repo = repo)
        vm.settle()
        assertEquals(1, repo.calls)

        dispatcher.scheduler.advanceTimeBy(Timing.UI_POLLING_INTERVAL_MS + 1)
        dispatcher.scheduler.runCurrent()

        assertEquals(2, repo.calls)
        vm.viewModelScope.cancel()
    }

    @Test
    fun polling_pausesInBackgroundAndResumesInForeground() = runTest(dispatcher) {
        val repo = FakeRepository(Result.success(coins))
        val vm = viewModel(repo = repo)
        vm.settle()

        appActive.value = false
        vm.settle()
        dispatcher.scheduler.advanceTimeBy(Timing.UI_POLLING_INTERVAL_MS * 3)
        dispatcher.scheduler.runCurrent()
        assertEquals(1, repo.calls)

        appActive.value = true
        vm.settle()
        assertEquals(2, repo.calls)
        vm.viewModelScope.cancel()
    }

    private class FakeCache(var cached: CachedCoins?) : CoinCache {
        var saved: List<CryptoCoin>? = null
        override fun load() = cached
        override fun save(coins: List<CryptoCoin>, savedAtMillis: Long) {
            saved = coins
        }
    }

    /** Long before now, so prices saved then count as old. */
    private val hoursAgo = System.currentTimeMillis() - 5 * 60 * 60 * 1000L

    private fun viewModelWithCache(cache: CoinCache, repo: ICryptoRepository = repository) =
        HomeViewModel(repo, FakeStore(), notifier, appActive, cache)

    @Test
    fun showsOldCachedCoinsImmediatelyAsStale() {
        val cached = coins.take(3)
        val vm = viewModelWithCache(FakeCache(CachedCoins(cached, hoursAgo)))

        val state = vm.uiState.value as HomeUiState.Success
        assertEquals(cached, state.coins)
        assertTrue(state.isStale)
        vm.viewModelScope.cancel()
    }

    @Test
    fun replacesCachedCoinsWithFreshOnesAfterFetch() = runTest(dispatcher) {
        val vm = viewModelWithCache(FakeCache(CachedCoins(coins.take(3), hoursAgo)))
        vm.settle()

        val state = vm.uiState.value as HomeUiState.Success
        assertEquals(coins, state.coins)
        assertTrue(!state.isStale)
        vm.viewModelScope.cancel()
    }

    @Test
    fun keepsCachedCoinsWhenTheFirstFetchFails() = runTest(dispatcher) {
        val cached = coins.take(3)
        val vm = viewModelWithCache(
            FakeCache(CachedCoins(cached, hoursAgo)),
            FakeRepository(Result.failure(Exception("offline")))
        )
        vm.settle()

        val state = vm.uiState.value as HomeUiState.Success
        assertEquals(cached, state.coins)
        assertTrue(state.isStale)
        vm.viewModelScope.cancel()
    }

    @Test
    fun oldPricesStopCountingAsCurrentWhenRefreshesKeepFailing() = runTest(dispatcher) {
        var time = 1_000_000L
        val repo = FakeRepository(Result.success(coins))
        val vm = HomeViewModel(repo, FakeStore(), notifier, appActive, now = { time })
        vm.settle()

        repo.result = Result.failure(UnknownHostException())
        time += Timing.PRICES_RECENT_FOR_MS - 1
        vm.refresh()
        vm.settle()
        assertEquals(false, (vm.uiState.value as HomeUiState.Success).isStale)

        time += 1
        vm.refresh()
        vm.settle()
        assertTrue((vm.uiState.value as HomeUiState.Success).isStale)

        repo.result = Result.success(coins)
        vm.refresh()
        vm.settle()
        assertEquals(false, (vm.uiState.value as HomeUiState.Success).isStale)
        vm.viewModelScope.cancel()
    }

    @Test
    fun comingBackAfterAWhile_marksThePricesAsSavedBeforeTheAnswerArrives() = runTest(dispatcher) {
        var time = 1_000_000L
        val answer = CompletableDeferred<Unit>()
        var calls = 0
        val repo = object : ICryptoRepository {
            override suspend fun fetchTopCryptos(focus: Set<String>): Result<List<CryptoCoin>> {
                if (++calls > 1) answer.await()
                return Result.success(coins)
            }
        }
        val vm = HomeViewModel(repo, FakeStore(), notifier, appActive, now = { time })
        vm.settle()
        appActive.value = false
        vm.settle()

        time += 3_600_000L
        appActive.value = true
        vm.settle()
        assertEquals(2, calls)
        assertTrue((vm.uiState.value as HomeUiState.Success).isStale)

        answer.complete(Unit)
        vm.settle()
        assertEquals(false, (vm.uiState.value as HomeUiState.Success).isStale)
        vm.viewModelScope.cancel()
    }

    @Test
    fun pinningOnSavedData_showsWhenThePricesWereFetched() = runTest(dispatcher) {
        val vm = HomeViewModel(
            FakeRepository(Result.failure(UnknownHostException())), FakeStore(), notifier, appActive,
            FakeCache(CachedCoins(coins, savedAtMillis = 5_000L)), now = { 9_000_000L }
        )
        vm.settle()

        vm.togglePinned("coin1")

        assertEquals(listOf(5_000L), notifier.times)
        vm.viewModelScope.cancel()
    }

    @Test
    fun aCurrencyChange_keepsTheOldPricesAsSavedDataUntilNewOnesArrive() = runTest(dispatcher) {
        var chosen = PriceCurrency.USD
        val vm = HomeViewModel(repository, FakeStore(), notifier, appActive, currency = { chosen })
        vm.settle()
        vm.onScreenShown()
        assertEquals(1, repository.calls)

        chosen = PriceCurrency.BRL
        repository.result = Result.failure(UnknownHostException())
        vm.onScreenShown()
        vm.settle()
        val offline = vm.uiState.value as HomeUiState.Success
        assertTrue(offline.isStale)
        assertTrue(offline.coins.all { it.currency == PriceCurrency.USD })

        repository.result = Result.success(coins.map { it.copy(currency = PriceCurrency.BRL) })
        vm.onScreenShown()
        vm.settle()
        val online = vm.uiState.value as HomeUiState.Success
        assertEquals(false, online.isStale)
        assertTrue(online.coins.all { it.currency == PriceCurrency.BRL })
        vm.viewModelScope.cancel()
    }

    @Test
    fun unpinningTheLastCoin_removesTheNotificationInBothModes() = runTest(dispatcher) {
        for (mode in NotificationMode.entries) {
            val before = notifier.cancels
            val vm = HomeViewModel(
                repository, FakeStore(setOf("coin1")), notifier, appActive,
                notificationSettings = InMemoryNotificationSettings(mode)
            )
            vm.settle()

            vm.togglePinned("coin1")

            assertEquals(mode.name, before + 1, notifier.cancels)
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun theTimeOfThePricesFollowsTheCurrentTimeZone() = runTest(dispatcher) {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val vm = HomeViewModel(repository, FakeStore(), notifier, appActive, now = { 1_766_563_200_000L }) // 08:00 UTC
            vm.settle()
            assertTrue((vm.uiState.value as HomeUiState.Success).lastUpdated.startsWith("08:00"))

            TimeZone.setDefault(TimeZone.getTimeZone("GMT-3"))
            vm.refresh()
            vm.settle()
            assertTrue((vm.uiState.value as HomeUiState.Success).lastUpdated.startsWith("05:00"))
            vm.viewModelScope.cancel()
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun theConnectionComingBack_refreshesWithoutWaitingForTheNextPoll() = runTest(dispatcher) {
        val online = MutableStateFlow(true)
        val vm = HomeViewModel(repository, FakeStore(), notifier, appActive, isOnline = online)
        vm.settle()
        val before = repository.calls

        online.value = false
        vm.settle()
        assertEquals(before, repository.calls)

        online.value = true
        vm.settle()
        assertEquals(before + 1, repository.calls)
        vm.viewModelScope.cancel()
    }

    @Test
    fun aPricePastTheProvidersRange_movesTheShownRange() {
        val rising = coin("a", 1).copy(currentPrice = 110.0, high24h = 105.0, low24h = 90.0)
        assertEquals(110.0, rising.shownHigh24h!!, 0.0)
        assertEquals(90.0, rising.shownLow24h!!, 0.0)
        assertEquals(80.0, rising.copy(currentPrice = 80.0).shownLow24h!!, 0.0)
    }

    @Test
    fun pricesSavedAMomentAgo_areNotMarkedAsSavedData() {
        val saved = CachedCoins(coins, savedAtMillis = 1_000_000L)
        fun isStaleAt(time: Long): Boolean {
            val vm = HomeViewModel(repository, FakeStore(), notifier, appActive, cache = FakeCache(saved), now = { time })
            return (vm.uiState.value as HomeUiState.Success).isStale.also { vm.viewModelScope.cancel() }
        }

        assertEquals(false, isStaleAt(1_000_000L + 10_000))
        assertEquals(true, isStaleAt(1_000_000L + AppConfig.Timing.PRICES_RECENT_FOR_MS))
    }

    private fun HomeViewModel.historyOf(id: String) =
        (uiState.value as HomeUiState.Success).coins.single { it.id == id }.priceHistory24h

    @Test
    fun openingACoin_loadsItsChartAndKeepsItsPlaceMeanwhile() = runTest(dispatcher) {
        repository.history = listOf(1.0, 2.0)
        val vm = viewModel()
        vm.settle()

        vm.toggleExpanded("coin3")
        vm.settle()
        assertEquals("coin3", vm.loadingChartId.value)
        advanceTimeBy(AppConfig.Market.PRICE_HISTORY_DELAY_MS + 1)

        assertEquals(listOf(1.0, 2.0), vm.historyOf("coin3"))
        assertNull(vm.loadingChartId.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun flickingThroughCoins_asksOnlyForTheLastChart() = runTest(dispatcher) {
        val vm = viewModel()
        vm.settle()

        listOf("coin2", "coin3", "coin4").forEach { vm.toggleExpanded(it); vm.settle() }
        advanceTimeBy(AppConfig.Market.PRICE_HISTORY_DELAY_MS + 1)

        assertEquals(listOf(listOf("coin4", "coin5", "coin6", "coin7", "coin8")), repository.historiesAsked)
        assertNull("without a chart its place closes", vm.loadingChartId.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun openingTheNextCoin_asksForNothingMore() = runTest(dispatcher) {
        repository.history = listOf(1.0, 2.0)
        val vm = viewModel()
        vm.settle()
        vm.toggleExpanded("coin1")
        advanceTimeBy(AppConfig.Market.PRICE_HISTORY_DELAY_MS + 1)

        vm.toggleExpanded("coin2")
        vm.settle()

        assertNull(vm.loadingChartId.value)
        assertEquals(1, repository.historiesAsked.size)
        vm.viewModelScope.cancel()
    }

    @Test
    fun aChartThatDidNotCome_isAskedAgainWhileTheCardIsOpen() = runTest(dispatcher) {
        repository.history = listOf(1.0, 2.0)
        repository.refusals = 1
        val vm = viewModel()
        vm.settle()

        vm.toggleExpanded("coin3")
        advanceTimeBy(AppConfig.Market.PRICE_HISTORY_DELAY_MS + 1)
        assertEquals("coin3", vm.loadingChartId.value)
        advanceTimeBy(AppConfig.Market.PRICE_HISTORY_RETRY_DELAYS_MS.first())

        assertEquals(listOf(1.0, 2.0), vm.historyOf("coin3"))
        assertNull(vm.loadingChartId.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun coinsOnScreen_getTheirChartsInOneRequestOnceTheListRests() = runTest(dispatcher) {
        repository.history = listOf(1.0, 2.0)
        val vm = viewModel()
        vm.settle()

        vm.onCoinsShown(listOf("coin1", "coin2"))
        advanceTimeBy(AppConfig.Market.PRICE_HISTORY_REST_MS / 2)
        vm.onCoinsShown(listOf("coin3", "coin4"))
        advanceTimeBy(AppConfig.Market.PRICE_HISTORY_REST_MS + 1)

        assertEquals(listOf((3..8).map { "coin$it" }), repository.historiesAsked)
        vm.onCoinsShown(listOf("coin5", "coin6"))
        advanceTimeBy(AppConfig.Market.PRICE_HISTORY_PAGE_INTERVAL_MS * 2)
        assertEquals("they are already there", 1, repository.historiesAsked.size)
        vm.viewModelScope.cancel()
    }

    @Test
    fun aRefresh_asksForThePinnedAndTheOpenCoins() = runTest(dispatcher) {
        val vm = viewModel(store = FakeStore(setOf("coin1", "outside")))
        vm.settle()
        vm.toggleExpanded("coin5")
        vm.refresh()
        vm.settle()

        assertEquals(setOf("coin1", "outside"), repository.focuses.first())
        assertEquals(setOf("coin1", "outside", "coin5"), repository.focuses.last())
        vm.viewModelScope.cancel()
    }

    @Test
    fun pinningACoin_postsAgainOnceItsChartArrives() = runTest(dispatcher) {
        repository.history = listOf(1.0, 2.0)
        val vm = viewModel()
        vm.settle()

        vm.togglePinned("coin3")
        assertEquals(1, notifier.shown.size)
        vm.settle()

        assertEquals(2, notifier.shown.size)
        vm.viewModelScope.cancel()
    }

    @Test
    fun aPinnedCoinOutsideTheRanking_isKeptWhileThereIsRoom() = runTest(dispatcher) {
        val store = FakeStore(setOf("outside"))
        val vm = viewModel(store = store)
        vm.settle()

        vm.togglePinned("coin2")

        assertEquals(setOf("outside", "coin2"), store.getSelectedCoinIds())
        vm.viewModelScope.cancel()
    }

    @Test
    fun pricesWithoutAnyPinnedCoin_leaveTheNotificationAlone() = runTest(dispatcher) {
        val vm = viewModel(store = FakeStore(setOf("outside")))
        vm.settle()

        assertTrue(notifier.shown.isEmpty())
        assertEquals(0, notifier.cancels)
        vm.viewModelScope.cancel()
    }

    @Test
    fun onlyPinned_keepsACoinInViewAfterItIsUnpinned() = runTest(dispatcher) {
        val vm = viewModel(store = FakeStore(setOf("coin1", "coin2")))
        vm.settle()

        vm.toggleOnly(CoinGroup.PINNED)
        vm.togglePinned("coin2")
        assertEquals(setOf("coin1", "coin2"), vm.filter.value.onlyIds)

        vm.toggleOnly(CoinGroup.PINNED)
        assertNull(vm.filter.value.onlyIds)
        vm.viewModelScope.cancel()
    }

    private fun viewModelWithFavorites(favorites: InMemoryFavorites, pinned: Set<String> = emptySet()) =
        HomeViewModel(repository, FakeStore(pinned), notifier, appActive, favoriteStore = favorites)

    @Test
    fun pinnedCoinsBecomeFavoritesOnce_andLiveApartFromThen() = runTest(dispatcher) {
        val favorites = InMemoryFavorites()
        val vm = viewModelWithFavorites(favorites, pinned = setOf("coin1", "coin2"))
        vm.settle()
        assertEquals(setOf("coin1", "coin2"), vm.favoriteCoinIds.value)

        vm.toggleFavorite("coin1")
        assertEquals(setOf("coin1", "coin2"), vm.pinnedCoinIds.value)
        vm.viewModelScope.cancel()

        val next = viewModelWithFavorites(favorites, pinned = setOf("coin1", "coin2"))
        assertEquals(setOf("coin2"), next.favoriteCoinIds.value)
        next.viewModelScope.cancel()
    }

    @Test
    fun theFirstLaunch_pinsAndStarsTheTopCoin_andEachGoesItsOwnWay() = runTest(dispatcher) {
        val favorites = InMemoryFavorites()
        val vm = HomeViewModel(repository, FakeStore(initial = null), notifier, appActive, favoriteStore = favorites)
        vm.settle()

        assertEquals(setOf("coin1"), vm.pinnedCoinIds.value)
        assertEquals(setOf("coin1"), vm.favoriteCoinIds.value)
        assertEquals(setOf("coin1"), favorites.load())

        vm.togglePinned("coin1")
        assertEquals("the star stays without the bell", setOf("coin1"), vm.favoriteCoinIds.value)
        vm.togglePinned("coin2")
        assertEquals("a bell gives no star", setOf("coin1"), vm.favoriteCoinIds.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun aStarTellsTheWidget_andExplainsItselfOnce() = runTest(dispatcher) {
        var changes = 0
        val widget = object : PriceWidget {
            override fun isPlaced() = true
            override fun update() = Unit
            override fun onCoinsChanged() { changes++ }
        }
        val vm = HomeViewModel(
            repository, FakeStore(), notifier, appActive, favoriteStore = FavoritePreferences(FakeSharedPreferences()), widget = widget
        )
        val events = mutableListOf<HomeEvent>()
        val collecting = launch { vm.events.collect { events += it } }
        vm.settle()

        vm.toggleFavorite("coin1")
        vm.toggleFavorite("coin2")
        vm.toggleFavorite("coin2")
        vm.settle()

        assertEquals(3, changes)
        assertEquals(listOf<HomeEvent>(HomeEvent.FirstFavorite), events)
        collecting.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun favorites_haveNoLimitAndNeverTouchTheNotification() = runTest(dispatcher) {
        val vm = viewModel()
        vm.settle()
        coins.forEach { vm.toggleFavorite(it.id) }

        assertTrue(vm.favoriteCoinIds.value.size > AppConfig.Notifications.MAX_NOTIFIED_COINS)
        assertTrue(notifier.shown.isEmpty())
        vm.viewModelScope.cancel()
    }

    @Test
    fun showingOneGroup_replacesTheOther() = runTest(dispatcher) {
        val vm = viewModelWithFavorites(InMemoryFavorites(setOf("coin3")), pinned = setOf("coin1"))
        vm.settle()

        vm.toggleOnly(CoinGroup.PINNED)
        vm.toggleOnly(CoinGroup.FAVORITES)
        assertEquals(CoinFilter(onlyIds = setOf("coin3"), group = CoinGroup.FAVORITES), vm.filter.value)
        vm.toggleOnly(CoinGroup.FAVORITES)
        assertEquals(CoinFilter(), vm.filter.value)
        vm.viewModelScope.cancel()
    }

    @Test
    fun onlyFavoritesOutsideTheRanking_areAskedForById() = runTest(dispatcher) {
        repository.result = Result.success(coins + coin("far", 400))
        val vm = viewModelWithFavorites(InMemoryFavorites(setOf("coin3", "far")))
        vm.settle()
        vm.refresh()
        vm.settle()

        assertEquals(setOf("far"), repository.focuses.last())
        vm.viewModelScope.cancel()
    }

    @Test
    fun anOldPriceStaysOutOfTheNotification() = runTest(dispatcher) {
        val repo = FakeRepository(Result.success(listOf(coin("coin1", 1).copy(priceAtMillis = 1L), coin("coin2", 2))))
        val vm = viewModel(FakeStore(setOf("coin1")), repo)
        vm.settle()

        assertEquals(2, (vm.uiState.value as HomeUiState.Success).coins.size)
        assertTrue(notifier.shown.isEmpty())
        vm.viewModelScope.cancel()
    }

    /** Answers for single coins apart from the whole list. */
    private class BitcoinRepository(private val all: List<CryptoCoin>) : ICryptoRepository {
        val requests = mutableListOf<String>()
        override suspend fun fetchTopCryptos(focus: Set<String>): Result<List<CryptoCoin>> {
            requests += "all"
            return Result.success(all)
        }

        override suspend fun fetchCoins(coinIds: Set<String>): Result<List<CryptoCoin>> {
            requests += coinIds.joinToString()
            return Result.success(all.filter { it.id in coinIds })
        }
    }

    @Test
    fun hidingTheOtherCoinsLeavesAndAsksForBitcoinAlone_andShowingThemBringsAllBack() = runTest(dispatcher) {
        val hidden = mutableSetOf<HideablePart>()
        val all = listOf(coin("bitcoin", 1), coin("coin2", 2))
        val repo = BitcoinRepository(all)
        val sync = FakePriceSync()
        val pins = FakeStore(setOf("coin2"))
        val portfolio = PortfolioStore(listOf(Holding("coin2", "C2", "c2", 1.0)))
        val vm = HomeViewModel(repo, pins, notifier, appActive, priceSync = sync, portfolio = portfolio, favoriteStore = InMemoryFavorites(emptySet()), hides = { it in hidden })
        try {
            vm.settle()
            assertEquals(all, (vm.uiState.value as HomeUiState.Success).coins)

            hidden += HideablePart.OTHER_COINS
            pins.setSelectedCoinIds(emptySet()) // As the real store answers now.
            vm.onHiddenChanged()

            assertEquals("at once", listOf("bitcoin"), (vm.uiState.value as HomeUiState.Success).coins.map { it.id })
            assertEquals(false, sync.states.last())
            assertTrue(notifier.cancels > 0)
            vm.settle()
            assertEquals(listOf("all", "bitcoin"), repo.requests)
            assertEquals(emptySet<String>(), vm.ownCoinIds.value)

            hidden.clear()
            vm.onHiddenChanged()
            vm.settle()

            assertEquals("all", repo.requests.last())
            assertEquals(all, (vm.uiState.value as HomeUiState.Success).coins)
            assertEquals(setOf("coin2"), vm.ownCoinIds.value)

            val requests = repo.requests.size
            hidden += HideablePart.NUMBERS
            vm.onHiddenChanged()
            assertEquals("the coins are the same", requests, repo.requests.size)
        } finally {
            vm.viewModelScope.cancel() // Or a failure would go on polling for ever.
        }
    }

    @Test
    fun hiddenCoinsKeepTheirSavedPrices_andComeBackWithoutTheNetwork() = runTest(dispatcher) {
        val hidden = mutableSetOf(HideablePart.OTHER_COINS)
        val all = listOf(coin("bitcoin", 1), coin("coin2", 2))
        val cache = object : CoinCache {
            var saved = CachedCoins(all, 5_000L)
            override fun load() = saved
            override fun save(coins: List<CryptoCoin>, savedAtMillis: Long) {
                saved = CachedCoins(coins, savedAtMillis)
            }
        }
        val repo = object : ICryptoRepository by BitcoinRepository(all) {
            override suspend fun fetchTopCryptos(focus: Set<String>): Result<List<CryptoCoin>> = Result.failure(java.io.IOException())
        }
        val vm = HomeViewModel(repo, FakeStore(), notifier, appActive, cache, favoriteStore = InMemoryFavorites(emptySet()), hides = { it in hidden })
        try {
            vm.settle()
            assertEquals(listOf("bitcoin"), (vm.uiState.value as HomeUiState.Success).coins.map { it.id })
            assertEquals(listOf(null, 5_000L), cache.saved.coins.map { it.priceAtMillis })

            hidden.clear()
            vm.onHiddenChanged()
            vm.settle()

            assertEquals(listOf("bitcoin", "coin2"), (vm.uiState.value as HomeUiState.Success).coins.map { it.id })
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun coinsOfAHiddenPortfolioAreNotAskedFor() = runTest(dispatcher) {
        val portfolio = PortfolioStore(listOf(Holding("far", "FAR", "Far", 1.0)))
        val vm = HomeViewModel(repository, FakeStore(), notifier, appActive, portfolio = portfolio, hides = { it == HideablePart.PORTFOLIO })
        vm.settle()

        assertEquals(listOf(emptySet<String>()), repository.focuses)
        assertEquals(emptySet<String>(), vm.ownCoinIds.value)
        vm.viewModelScope.cancel()
    }
}
