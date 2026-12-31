package com.example.crypto_tracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.crypto_tracker.alerts.MoveAlertPreferences
import com.example.crypto_tracker.alerts.MoveAlertStore
import com.example.crypto_tracker.alerts.updateMoveAlertSchedule
import com.example.crypto_tracker.auth.GoogleSignIn
import com.example.crypto_tracker.auth.SignInResult
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.preferences.AppLanguage
import com.example.crypto_tracker.data.preferences.CurrencyPreferences
import com.example.crypto_tracker.data.preferences.CurrencyStore
import com.example.crypto_tracker.data.preferences.InMemoryCurrencyStore
import com.example.crypto_tracker.data.preferences.InMemoryNotificationSettings
import com.example.crypto_tracker.data.preferences.LanguagePreferences
import com.example.crypto_tracker.data.preferences.LanguageStore
import com.example.crypto_tracker.data.preferences.NewsNotificationPreferences
import com.example.crypto_tracker.data.preferences.NewsNotificationStore
import com.example.crypto_tracker.data.preferences.NotificationMode
import com.example.crypto_tracker.data.preferences.NotificationPreferences
import com.example.crypto_tracker.data.preferences.NotificationSettingsStore
import com.example.crypto_tracker.data.preferences.SessionManager
import com.example.crypto_tracker.data.preferences.SessionStore
import com.example.crypto_tracker.data.preferences.ThemeMode
import com.example.crypto_tracker.data.preferences.ThemePreferences
import com.example.crypto_tracker.data.preferences.ThemeStore
import com.example.crypto_tracker.data.preferences.validPeriodicInterval
import com.example.crypto_tracker.notification.CryptoNotificationManager
import com.example.crypto_tracker.notification.DailySummaryPreferences
import com.example.crypto_tracker.notification.DailySummaryStore
import com.example.crypto_tracker.notification.NewsSync
import com.example.crypto_tracker.notification.PriceNotifier
import com.example.crypto_tracker.notification.PriceSync
import com.example.crypto_tracker.notification.WorkManagerNewsSync
import com.example.crypto_tracker.notification.WorkManagerPriceSync
import com.example.crypto_tracker.notification.updateDailySummarySchedule
import com.example.crypto_tracker.update.AppUpdateChecker
import com.example.crypto_tracker.update.PlayUpdateChecker
import com.example.crypto_tracker.update.VersionStatus
import com.example.crypto_tracker.widget.AndroidPriceWidget
import com.example.crypto_tracker.widget.PriceWidget
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AccountState {
    data object SignedOut : AccountState
    data class SignedIn(val displayName: String, val email: String) : AccountState
}

data class SettingsUiState(
    val themeMode: ThemeMode,
    val dynamicColor: Boolean,
    val language: AppLanguage,
    /** [language] was found from the device ("automatic"). */
    val isLanguageAutomatic: Boolean,
    val currency: PriceCurrency,
    val isCurrencyAutomatic: Boolean,
    val notificationMode: NotificationMode,
    val notificationIntervalMinutes: Long,
    val account: AccountState,
    val newsNotifications: Boolean = false,
    val followedTopicIds: Set<String> = emptySet(),
    val dailySummary: Boolean = false,
    val summaryMinuteOfDay: Int = AppConfig.DailySummary.DEFAULT_MINUTE_OF_DAY,
    val moveAlerts: Boolean = false,
    val movePercent: Double = AppConfig.MoveAlerts.DEFAULT_PERCENT,
    val privacyAccepted: Boolean = false,
    val isSigningIn: Boolean = false,
    val versionStatus: VersionStatus = VersionStatus.UNKNOWN
) {
    /** Sign-in requires explicit consent and must not run twice at once. */
    val canSignIn: Boolean get() = privacyAccepted && !isSigningIn
}

/** One-off messages shown as toasts by the screen, which owns their (localized) text. */
sealed interface SettingsEvent {
    data class Welcome(val displayName: String) : SettingsEvent
    data object SignInFailed : SettingsEvent
}

/**
 * Owns theme, language, currency and notification-mode choices and account/session state for the Settings screen.
 * Changing how notifications behave also re-times the background job and replaces what is on screen.
 */
class SettingsViewModel(
    private val themeStore: ThemeStore,
    private val languageStore: LanguageStore,
    private val sessionStore: SessionStore,
    private val notificationSettings: NotificationSettingsStore = InMemoryNotificationSettings(),
    private val notifier: PriceNotifier = object : PriceNotifier {
        override fun showPortfolioNotification(coins: List<CryptoCoin>, selectedCoinIds: Set<String>, fetchedAtMillis: Long) = Unit
    },
    private val priceSync: PriceSync = PriceSync.None,
    /** The background job only runs while a coin is pinned, so its schedule depends on this. */
    private val hasPinnedCoins: () -> Boolean = { false },
    private val currencyStore: CurrencyStore = InMemoryCurrencyStore(),
    private val updateChecker: AppUpdateChecker = AppUpdateChecker { VersionStatus.UNKNOWN },
    /** Null leaves the news notifications off. */
    private val newsStore: NewsNotificationStore? = null,
    private val newsSync: NewsSync = NewsSync.None,
    private val widget: PriceWidget = PriceWidget.None,
    /** Null leaves the alert of big moves off. */
    private val moveStore: MoveAlertStore? = null,
    private val onMoveAlertsSwitched: () -> Unit = {},
    /** Null leaves the daily summary off. */
    private val summaryStore: DailySummaryStore? = null,
    private val onSummaryChanged: () -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            themeMode = themeStore.getThemeMode(),
            dynamicColor = themeStore.getDynamicColor(),
            language = languageStore.getLanguage(),
            isLanguageAutomatic = languageStore.isAutomatic(),
            currency = currencyStore.getCurrency(),
            isCurrencyAutomatic = currencyStore.isAutomatic(),
            notificationMode = notificationSettings.getMode(),
            notificationIntervalMinutes = notificationSettings.getIntervalMinutes(),
            account = loadAccount(),
            newsNotifications = newsStore?.isEnabled() ?: false,
            followedTopicIds = newsStore?.getTopicIds().orEmpty(),
            dailySummary = summaryStore?.isEnabled() ?: false,
            summaryMinuteOfDay = summaryStore?.getMinuteOfDay() ?: AppConfig.DailySummary.DEFAULT_MINUTE_OF_DAY,
            moveAlerts = moveStore?.isEnabled() ?: false,
            movePercent = moveStore?.getPercent() ?: AppConfig.MoveAlerts.DEFAULT_PERCENT
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<SettingsEvent> = _events.asSharedFlow()

    /** Called each time Settings opens. A check without an answer keeps what the last one found. */
    fun checkForUpdate() {
        viewModelScope.launch {
            val status = updateChecker.check()
            if (status != VersionStatus.UNKNOWN) _uiState.update { it.copy(versionStatus = status) }
        }
    }

    /** Called each time Settings opens: the phone's language or region may have changed since, which moves "automatic". */
    fun refreshAutomaticChoices() {
        _uiState.update { it.copy(language = languageStore.getLanguage(), currency = currencyStore.getCurrency()) }
    }

    fun setThemeMode(mode: ThemeMode) {
        themeStore.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        themeStore.setDynamicColor(enabled)
        _uiState.update { it.copy(dynamicColor = enabled) }
    }

    /** @param language The language to use, or null to follow the device. */
    fun setLanguage(language: AppLanguage?) {
        val before = languageStore.getLanguage()
        if (language == null) languageStore.setAutomatic() else languageStore.setLanguage(language)
        _uiState.update {
            it.copy(language = languageStore.getLanguage(), isLanguageAutomatic = languageStore.isAutomatic())
        }
        if (languageStore.getLanguage() == before) return
        renewFixedNotification()
        widget.update()
    }

    /**
     * The Home screen notices the change by itself; the fixed notification has to be asked for again.
     *
     * @param currency The currency to use, or null to follow the device region.
     */
    fun setCurrency(currency: PriceCurrency?) {
        val before = currencyStore.getCurrency()
        if (currency == null) currencyStore.setAutomatic() else currencyStore.setCurrency(currency)
        val after = currencyStore.getCurrency()
        _uiState.update { it.copy(currency = after, isCurrencyAutomatic = currencyStore.isAutomatic()) }
        if (after == before) return
        renewFixedNotification()
        widget.refreshPrices()
    }

    /** The one on screen was written in the old language or currency. */
    private fun renewFixedNotification() {
        if (_uiState.value.notificationMode == NotificationMode.FIXED && hasPinnedCoins()) priceSync.refreshNow()
    }

    /**
     * Fixed -> periodic removes the ongoing notification (the next one arrives with the job); periodic -> fixed
     * brings it back right away.
     */
    fun setNotificationMode(mode: NotificationMode) {
        if (mode == _uiState.value.notificationMode) return
        notificationSettings.setMode(mode)
        _uiState.update { it.copy(notificationMode = mode) }
        priceSync.setEnabled(hasPinnedCoins())
        when (mode) {
            NotificationMode.PERIODIC -> notifier.cancel()
            NotificationMode.FIXED -> if (hasPinnedCoins()) priceSync.refreshNow()
        }
    }

    fun setNotificationInterval(minutes: Long) {
        val valid = validPeriodicInterval(minutes)
        if (valid == _uiState.value.notificationIntervalMinutes) return
        notificationSettings.setIntervalMinutes(valid)
        _uiState.update { it.copy(notificationIntervalMinutes = valid) }
        if (_uiState.value.notificationMode == NotificationMode.PERIODIC) priceSync.setEnabled(hasPinnedCoins())
    }

    fun setNewsNotifications(enabled: Boolean) {
        val store = newsStore ?: return
        store.setEnabled(enabled)
        _uiState.update { it.copy(newsNotifications = enabled) }
        newsSync.update()
    }

    /** Follows [topicId], or stops following it. */
    fun toggleNewsTopic(topicId: String) {
        val store = newsStore ?: return
        val followed = store.getTopicIds()
        store.setTopicIds(if (topicId in followed) followed - topicId else followed + topicId)
        _uiState.update { it.copy(followedTopicIds = store.getTopicIds()) }
        newsSync.update()
    }

    fun setDailySummary(enabled: Boolean) {
        val store = summaryStore ?: return
        store.setEnabled(enabled)
        _uiState.update { it.copy(dailySummary = enabled) }
        onSummaryChanged()
    }

    fun setSummaryTime(minuteOfDay: Int) {
        val store = summaryStore ?: return
        store.setMinuteOfDay(minuteOfDay)
        _uiState.update { it.copy(summaryMinuteOfDay = store.getMinuteOfDay()) }
        onSummaryChanged()
    }

    fun setMoveAlerts(enabled: Boolean) {
        val store = moveStore ?: return
        store.setEnabled(enabled)
        _uiState.update { it.copy(moveAlerts = enabled) }
        onMoveAlertsSwitched()
    }

    /** The change that sets the alert off; the next check already uses it. */
    fun setMovePercent(percent: Double) {
        val store = moveStore ?: return
        store.setPercent(percent)
        _uiState.update { it.copy(movePercent = store.getPercent()) }
    }

    fun setPrivacyAccepted(accepted: Boolean) {
        _uiState.update { it.copy(privacyAccepted = accepted) }
    }

    fun signIn(googleSignIn: GoogleSignIn) {
        if (!_uiState.value.canSignIn) return
        _uiState.update { it.copy(isSigningIn = true) }

        viewModelScope.launch {
            when (val result = googleSignIn.signIn()) {
                is SignInResult.Success -> onSignedIn(result)
                SignInResult.Failed -> _events.tryEmit(SettingsEvent.SignInFailed)
                SignInResult.Cancelled -> Unit
            }
            _uiState.update { it.copy(isSigningIn = false) }
        }
    }

    fun signOut() {
        sessionStore.clearSession()
        _uiState.update { it.copy(account = AccountState.SignedOut) }
    }

    private fun onSignedIn(result: SignInResult.Success) {
        sessionStore.savePrivacyConsent()
        sessionStore.saveUserSession(result.email, result.displayName)
        _uiState.update { it.copy(account = AccountState.SignedIn(result.displayName, result.email)) }
        _events.tryEmit(SettingsEvent.Welcome(result.displayName))
    }

    private fun loadAccount(): AccountState {
        val email = sessionStore.getUserEmail()
        if (!sessionStore.isLoggedIn() || email == null) return AccountState.SignedOut
        return AccountState.SignedIn(sessionStore.getUserName() ?: email.substringBefore("@"), email)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val notificationPrefs = NotificationPreferences(app)
                SettingsViewModel(
                    ThemePreferences(app),
                    LanguagePreferences(app),
                    SessionManager(app),
                    notificationSettings = notificationPrefs,
                    notifier = CryptoNotificationManager(app, notificationPrefs),
                    priceSync = WorkManagerPriceSync(app, notificationPrefs),
                    hasPinnedCoins = { notificationPrefs.getSelectedCoinIds().isNotEmpty() },
                    currencyStore = CurrencyPreferences(app),
                    updateChecker = PlayUpdateChecker(app),
                    newsStore = NewsNotificationPreferences(app),
                    newsSync = WorkManagerNewsSync(app),
                    widget = AndroidPriceWidget(app),
                    summaryStore = DailySummaryPreferences(app),
                    onSummaryChanged = { updateDailySummarySchedule(app) },
                    moveStore = MoveAlertPreferences(app),
                    onMoveAlertsSwitched = { updateMoveAlertSchedule(app) }
                )
            }
        }
    }
}
