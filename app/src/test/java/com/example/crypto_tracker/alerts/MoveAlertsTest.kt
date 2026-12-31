package com.example.crypto_tracker.alerts

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import com.example.crypto_tracker.data.preferences.NotificationMode
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.data.repository.ICryptoRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoveAlertsTest {

    private class FakePins(var ids: Set<String>) : PinnedCoinsStore {
        override fun hasSelection() = true
        override fun getSelectedCoinIds() = ids
        override fun setSelectedCoinIds(coinIds: Set<String>) = Unit
    }

    private class FakeNotifier(var allowed: Boolean = true) : MoveAlertNotifier {
        val told = mutableListOf<String>()
        override fun canNotify() = allowed
        override fun notifyMoved(coin: CryptoCoin) {
            told += coin.id
        }
    }

    private val day = AppConfig.MoveAlerts.REPEAT_AFTER_MS
    private var now = 10 * day
    private val store = MoveAlertPreferences(FakeSharedPreferences()).apply { setEnabled(true) }
    private val pins = FakePins(setOf("btc", "eth"))
    private val notifier = FakeNotifier()
    private val alerts = MoveAlerts(store, pins, notifier) { now }

    private fun coin(id: String, change: Double) = CryptoCoin(id, 1, id, id, 100.0, change)

    @Test
    fun startsOffAndSuggestsFivePercent() {
        val fresh = MoveAlertPreferences(FakeSharedPreferences())
        assertFalse(fresh.isEnabled())
        assertEquals(5.0, fresh.getPercent(), 0.0)
    }

    @Test
    fun bothDirectionsCount_andOnlyFromTheChosenChangeOn() {
        alerts.check(listOf(coin("btc", -5.0), coin("eth", 4.99)))
        assertEquals(listOf("btc"), notifier.told)

        alerts.check(listOf(coin("eth", 5.0)))
        assertEquals(listOf("btc", "eth"), notifier.told)
    }

    @Test
    fun whatIsShownAsFivePercentCountsAsFivePercent() {
        alerts.check(listOf(coin("btc", 4.996)))
        assertEquals(listOf("btc"), notifier.told)
    }

    @Test
    fun aCoinIsToldAboutOnceADay_evenWhenItTurnsAround() {
        alerts.check(listOf(coin("btc", 6.0)))
        now += day - 1
        alerts.check(listOf(coin("btc", -9.0)))
        assertEquals(listOf("btc"), notifier.told)

        now += 1
        alerts.check(listOf(coin("btc", -9.0)))
        assertEquals(listOf("btc", "btc"), notifier.told)
    }

    @Test
    fun aClockSetBack_doesNotSilenceTheAlert() {
        alerts.check(listOf(coin("btc", 6.0)))
        now -= 3 * day
        alerts.check(listOf(coin("btc", 6.0)))
        assertEquals(2, notifier.told.size)
    }

    @Test
    fun switchingItOffAndOn_startsAfresh() {
        alerts.check(listOf(coin("btc", 6.0)))
        store.setEnabled(false)
        alerts.check(listOf(coin("btc", 6.0)))
        assertEquals(1, notifier.told.size)

        store.setEnabled(true)
        alerts.check(listOf(coin("btc", 6.0)))
        assertEquals(2, notifier.told.size)
    }

    @Test
    fun coinsThatAreNotPinned_areIgnored() {
        alerts.check(listOf(coin("doge", 40.0)))
        assertTrue(notifier.told.isEmpty())
    }

    @Test
    fun aBlockedAlert_isNotSpentUnseen() {
        notifier.allowed = false
        alerts.check(listOf(coin("btc", 6.0)))
        notifier.allowed = true
        alerts.check(listOf(coin("btc", 6.0)))
        assertEquals(listOf("btc"), notifier.told)
    }

    @Test
    fun theChosenPercentIsKeptWithinTheLimits() {
        store.setPercent(2.54)
        assertEquals(2.5, store.getPercent(), 0.0)
        store.setPercent(0.0)
        assertEquals(AppConfig.MoveAlerts.MIN_PERCENT, store.getPercent(), 0.0)
        store.setPercent(Double.NaN)
        assertEquals(AppConfig.MoveAlerts.DEFAULT_PERCENT, store.getPercent(), 0.0)
    }

    @Test
    fun onlyPeriodicNotificationsNeedACheckOfTheirOwn() {
        assertTrue(needsOwnMoveCheck(enabled = true, hasPins = true, NotificationMode.PERIODIC))
        assertFalse(needsOwnMoveCheck(enabled = true, hasPins = true, NotificationMode.FIXED))
        assertFalse(needsOwnMoveCheck(enabled = true, hasPins = false, NotificationMode.PERIODIC))
        assertFalse(needsOwnMoveCheck(enabled = false, hasPins = true, NotificationMode.PERIODIC))
    }

    @Test
    fun theOwnCheck_asksForNothingWhileItIsOff_andForARetryWithoutPrices() = runTest {
        var calls = 0
        val offline = object : ICryptoRepository {
            override suspend fun fetchTopCryptos(focus: Set<String>): Result<List<CryptoCoin>> {
                calls++
                return Result.failure(java.io.IOException("offline"))
            }
        }
        assertFalse(checkMoves(alerts, offline, pins))
        store.setEnabled(false)
        assertTrue(checkMoves(alerts, offline, pins))
        assertEquals(1, calls)
    }

    @Test
    fun hiddenAlertsWantNoPrices() {
        val hidden = MoveAlerts(store, pins, notifier, isHidden = { true }) { now }

        hidden.check(listOf(coin("btc", 9.0)))

        assertFalse(hidden.isWanted())
        assertTrue(notifier.told.isEmpty())
        assertTrue("the choice stays", store.isEnabled())
    }
}
