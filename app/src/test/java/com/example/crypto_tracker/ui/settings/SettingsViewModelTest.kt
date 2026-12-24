package com.example.crypto_tracker.ui.settings

import androidx.lifecycle.viewModelScope
import com.example.crypto_tracker.auth.GoogleSignIn
import com.example.crypto_tracker.auth.SignInResult
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.data.preferences.InMemoryCurrencyStore
import com.example.crypto_tracker.notification.InMemoryNotificationSettings
import com.example.crypto_tracker.notification.NewsNotificationPreferences
import com.example.crypto_tracker.notification.NotificationMode
import com.example.crypto_tracker.notification.PriceNotifier
import com.example.crypto_tracker.notification.PriceSync
import com.example.crypto_tracker.notification.activeTopics
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import com.example.crypto_tracker.data.preferences.LanguageStore
import com.example.crypto_tracker.data.preferences.SessionStore
import com.example.crypto_tracker.data.preferences.ThemeMode
import com.example.crypto_tracker.data.preferences.ThemeStore
import com.example.crypto_tracker.update.VersionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SettingsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private class FakeThemeStore(var mode: ThemeMode = ThemeMode.SYSTEM, var dynamic: Boolean = true) : ThemeStore {
        override fun getThemeMode() = mode
        override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
        override fun getDynamicColor() = dynamic
        override fun setDynamicColor(enabled: Boolean) { dynamic = enabled }
    }

    private class FakeSessionStore(
        private var email: String? = null,
        private var name: String? = null
    ) : SessionStore {
        var consentSaved = false
        override fun isLoggedIn() = email != null
        override fun getUserName() = name
        override fun getUserEmail() = email
        override fun saveUserSession(email: String, name: String) { this.email = email; this.name = name }
        override fun savePrivacyConsent() { consentSaved = true }
        override fun clearSession() { email = null; name = null }
    }

    private class FakeLanguageStore(var stored: AppLanguage = AppLanguage.Default) : LanguageStore {
        override fun getLanguage() = stored
        private var automatic = false
        override fun isAutomatic() = automatic
        override fun setLanguage(language: AppLanguage) { stored = language; automatic = false }
        override fun setAutomatic() { stored = AppLanguage.PORTUGUESE_BRAZIL; automatic = true } // "The device" is Brazilian
    }

    private class FakeNotifier : PriceNotifier {
        var cancels = 0
        override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) = Unit
        override fun cancel() { cancels++ }
    }

    private class FakeSync : PriceSync {
        val enabled = mutableListOf<Boolean>()
        var refreshes = 0
        override fun setEnabled(enabled: Boolean) { this.enabled += enabled }
        override fun refreshNow() { refreshes++ }
    }

    private val notificationSettings = InMemoryNotificationSettings()
    private val notifier = FakeNotifier()
    private val sync = FakeSync()
    private val currencyStore = InMemoryCurrencyStore(device = PriceCurrency.BRL)
    private var pinned = true

    private fun notificationViewModel() = SettingsViewModel(
        themeStore, languageStore, sessionStore, notificationSettings, notifier, sync, hasPinnedCoins = { pinned },
        currencyStore = currencyStore
    )

    private val themeStore = FakeThemeStore()
    private val languageStore = FakeLanguageStore()
    private val sessionStore = FakeSessionStore()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(session: FakeSessionStore = sessionStore) = SettingsViewModel(themeStore, languageStore, session)

    @Test
    fun versionStatus_isUnknownUntilTheCheckAnswers() {
        val vm = SettingsViewModel(themeStore, languageStore, sessionStore, updateChecker = { VersionStatus.UPDATE_AVAILABLE })
        assertEquals(VersionStatus.UNKNOWN, vm.uiState.value.versionStatus)

        vm.checkForUpdate()
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(VersionStatus.UPDATE_AVAILABLE, vm.uiState.value.versionStatus)
    }

    @Test
    fun versionCheckWithoutAnAnswer_keepsTheLastKnownStatus() {
        var answer = VersionStatus.UP_TO_DATE
        val vm = SettingsViewModel(themeStore, languageStore, sessionStore, updateChecker = { answer })
        vm.checkForUpdate()
        dispatcher.scheduler.advanceUntilIdle()

        answer = VersionStatus.UNKNOWN // Offline now
        vm.checkForUpdate()
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(VersionStatus.UP_TO_DATE, vm.uiState.value.versionStatus)
    }

    @Test
    fun notificationsStartFixedWithTheDefaultInterval() {
        val state = notificationViewModel().uiState.value

        assertEquals(NotificationMode.FIXED, state.notificationMode)
        assertEquals(AppConfig.Notifications.DEFAULT_PERIODIC_INTERVAL_MINUTES, state.notificationIntervalMinutes)
    }

    @Test
    fun switchingToPeriodic_persistsRetimesTheJobAndRemovesTheOngoingNotification() {
        val vm = notificationViewModel()

        vm.setNotificationMode(NotificationMode.PERIODIC)

        assertEquals(NotificationMode.PERIODIC, notificationSettings.getMode())
        assertEquals(NotificationMode.PERIODIC, vm.uiState.value.notificationMode)
        assertEquals(listOf(true), sync.enabled)
        assertEquals(1, notifier.cancels)
        assertEquals(0, sync.refreshes)
    }

    @Test
    fun switchingBackToFixed_bringsTheNotificationBackRightAway() {
        val vm = notificationViewModel()
        vm.setNotificationMode(NotificationMode.PERIODIC)

        vm.setNotificationMode(NotificationMode.FIXED)

        assertEquals(NotificationMode.FIXED, notificationSettings.getMode())
        assertEquals(1, sync.refreshes)
        assertEquals(1, notifier.cancels)
    }

    @Test
    fun withNothingPinned_switchingNeverStartsTheJobOrPostsAnything() {
        pinned = false
        val vm = notificationViewModel()

        vm.setNotificationMode(NotificationMode.PERIODIC)
        vm.setNotificationMode(NotificationMode.FIXED)

        assertEquals(listOf(false, false), sync.enabled)
        assertEquals(0, sync.refreshes)
    }

    @Test
    fun choosingTheModeAlreadyActiveDoesNothing() {
        val vm = notificationViewModel()

        vm.setNotificationMode(NotificationMode.FIXED)

        assertTrue(sync.enabled.isEmpty())
        assertEquals(0, notifier.cancels)
    }

    @Test
    fun theIntervalIsPersistedAndRetimesTheJobOnlyWhilePeriodic() {
        val vm = notificationViewModel()

        vm.setNotificationInterval(180)
        assertEquals(180L, notificationSettings.getIntervalMinutes())
        assertTrue("fixed mode ignores the interval", sync.enabled.isEmpty())

        vm.setNotificationMode(NotificationMode.PERIODIC)
        vm.setNotificationInterval(360)

        assertEquals(360L, vm.uiState.value.notificationIntervalMinutes)
        assertEquals(listOf(true, true), sync.enabled)
    }

    @Test
    fun anIntervalThatIsNotOfferedIsReplacedByTheDefault() {
        val vm = notificationViewModel()
        vm.setNotificationInterval(180)

        vm.setNotificationInterval(7)

        assertEquals(AppConfig.Notifications.DEFAULT_PERIODIC_INTERVAL_MINUTES, vm.uiState.value.notificationIntervalMinutes)
    }

    @Test
    fun newsNotifications_areOffUntilSwitchedOnAndEveryChangeReachesTheSchedule() {
        val store = NewsNotificationPreferences(FakeSharedPreferences())
        val scheduled = mutableListOf<List<String>>()
        val vm = SettingsViewModel(
            themeStore, languageStore, sessionStore,
            newsStore = store, newsSync = { scheduled += store.activeTopics().map { it.id } }
        )
        assertFalse(vm.uiState.value.newsNotifications)

        vm.setNewsNotifications(true)
        vm.toggleNewsTopic("solana")
        vm.toggleNewsTopic("bitcoin")
        assertEquals(setOf("solana"), vm.uiState.value.followedTopicIds)
        vm.toggleNewsTopic("solana")
        vm.setNewsNotifications(false)

        assertEquals(
            listOf(listOf("bitcoin"), listOf("bitcoin", "solana"), listOf("solana"), emptyList(), emptyList()),
            scheduled
        )
    }

    @Test
    fun loadsSignedOutByDefault() {
        assertEquals(AccountState.SignedOut, viewModel().uiState.value.account)
    }

    @Test
    fun loadsStoredAccount() {
        val vm = viewModel(FakeSessionStore(email = "a@b.com", name = null))

        assertEquals(AccountState.SignedIn("a", "a@b.com"), vm.uiState.value.account)
    }

    @Test
    fun setDynamicColor_persistsAndUpdatesState() {
        val vm = viewModel()

        vm.setDynamicColor(false)

        assertFalse(themeStore.dynamic)
        assertFalse(vm.uiState.value.dynamicColor)
    }

    @Test
    fun setThemeMode_persistsAndUpdatesState() {
        val vm = viewModel()

        vm.setThemeMode(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, themeStore.mode)
        assertEquals(ThemeMode.DARK, vm.uiState.value.themeMode)
    }

    @Test
    fun startsInEnglishByDefault() {
        assertEquals(AppLanguage.ENGLISH, viewModel().uiState.value.language)
    }

    @Test
    fun setLanguage_persistsAndUpdatesState() {
        val vm = viewModel()

        vm.setLanguage(AppLanguage.PORTUGUESE_BRAZIL)

        assertEquals(AppLanguage.PORTUGUESE_BRAZIL, languageStore.stored)
        assertEquals(AppLanguage.PORTUGUESE_BRAZIL, vm.uiState.value.language)
    }

    @Test
    fun automaticLanguage_showsTheOneFoundAndEndsWithAnExplicitChoice() {
        val vm = viewModel()

        vm.setLanguage(null)
        assertEquals(AppLanguage.PORTUGUESE_BRAZIL, vm.uiState.value.language)
        assertTrue(vm.uiState.value.isLanguageAutomatic)

        vm.setLanguage(AppLanguage.ENGLISH)
        assertEquals(AppLanguage.ENGLISH, vm.uiState.value.language)
        assertFalse(vm.uiState.value.isLanguageAutomatic)
    }

    @Test
    fun signIn_isBlockedUntilPrivacyIsAccepted() = runTest(dispatcher) {
        val vm = viewModel()
        var called = false

        vm.signIn { called = true; SignInResult.Cancelled }
        dispatcher.scheduler.runCurrent()

        assertFalse(called)
        vm.viewModelScope.cancel()
    }

    @Test
    fun signIn_successStoresSessionAndConsent() = runTest(dispatcher) {
        val vm = viewModel()
        vm.setPrivacyAccepted(true)

        vm.signIn(GoogleSignIn { SignInResult.Success("a@b.com", "Ana") })
        dispatcher.scheduler.runCurrent()

        assertEquals(AccountState.SignedIn("Ana", "a@b.com"), vm.uiState.value.account)
        assertTrue(sessionStore.consentSaved)
        assertFalse(vm.uiState.value.isSigningIn)
        vm.viewModelScope.cancel()
    }

    @Test
    fun signIn_failureEmitsMessageAndStaysSignedOut() = runTest(dispatcher) {
        val vm = viewModel()
        vm.setPrivacyAccepted(true)
        var message: SettingsEvent? = null
        val job = launch(dispatcher) { message = vm.events.first() }
        dispatcher.scheduler.runCurrent()

        vm.signIn(GoogleSignIn { SignInResult.Failed })
        dispatcher.scheduler.runCurrent()

        assertEquals(SettingsEvent.SignInFailed, message)
        assertEquals(AccountState.SignedOut, vm.uiState.value.account)
        job.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun signOut_clearsSession() {
        val vm = viewModel(FakeSessionStore(email = "a@b.com", name = "Ana"))

        vm.signOut()

        assertEquals(AccountState.SignedOut, vm.uiState.value.account)
    }

    @Test
    fun currency_doesNotFollowTheLanguage() {
        val vm = notificationViewModel()

        vm.setLanguage(AppLanguage.PORTUGUESE_BRAZIL)

        assertEquals(PriceCurrency.USD, vm.uiState.value.currency)
        assertFalse(vm.uiState.value.isCurrencyAutomatic)
    }

    @Test
    fun aChangeInThePhonesLanguage_showsWhenSettingsOpensAgain() {
        val vm = viewModel()
        vm.setLanguage(null)
        languageStore.stored = AppLanguage.ENGLISH // The phone was switched to English

        vm.refreshAutomaticChoices()

        assertEquals(AppLanguage.ENGLISH, vm.uiState.value.language)
        assertTrue(vm.uiState.value.isLanguageAutomatic)
    }

    @Test
    fun setCurrency_persistsAndRefreshesTheFixedNotification() {
        val vm = notificationViewModel()

        vm.setCurrency(PriceCurrency.BRL)

        assertEquals(PriceCurrency.BRL, currencyStore.getCurrency())
        assertEquals(PriceCurrency.BRL, vm.uiState.value.currency)
        assertEquals(1, sync.refreshes)

        vm.setCurrency(null) // The device is Brazilian too: nothing changes on screen.
        assertTrue(vm.uiState.value.isCurrencyAutomatic)
        assertEquals(1, sync.refreshes)
    }

    @Test
    fun setCurrency_postsNothingWithoutPinsOrInPeriodicMode() {
        val vm = notificationViewModel()
        vm.setNotificationMode(NotificationMode.PERIODIC)
        vm.setCurrency(PriceCurrency.BRL)
        assertEquals(0, sync.refreshes)

        pinned = false
        vm.setNotificationMode(NotificationMode.FIXED)
        vm.setCurrency(PriceCurrency.USD)
        assertEquals(0, sync.refreshes)
    }

    @Test
    fun changingTheLanguage_renewsTheFixedNotificationOnly() {
        val vm = notificationViewModel()
        vm.setLanguage(AppLanguage.PORTUGUESE_BRAZIL)
        assertEquals(1, sync.refreshes)

        vm.setLanguage(AppLanguage.PORTUGUESE_BRAZIL) // The same one again
        assertEquals(1, sync.refreshes)

        vm.setNotificationMode(NotificationMode.PERIODIC)
        vm.setLanguage(AppLanguage.Default)
        assertEquals(1, sync.refreshes)
    }
}
