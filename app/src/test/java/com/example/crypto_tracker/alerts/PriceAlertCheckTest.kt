package com.example.crypto_tracker.alerts

import org.junit.Assert.assertNull
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.repository.CoinPriceSource
import com.example.crypto_tracker.data.repository.CoinPrices
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceAlertCheckTest {

    private class FakeNotifier(var allowed: Boolean = true) : PriceAlertNotifier {
        val reached = mutableListOf<Pair<String, Double>>()
        override fun canNotify() = allowed
        override fun notifyReached(alert: PriceAlert, price: Double) { reached += alert.coinId to price }
    }

    private class FakePrices(var answer: Result<CoinPrices>) : CoinPriceSource {
        val requests = mutableListOf<Pair<Set<String>, Set<PriceCurrency>>>()
        var beforeAnswer: () -> Unit = {}
        override suspend fun pricesOf(coinIds: Set<String>, currencies: Set<PriceCurrency>): Result<CoinPrices> {
            requests += coinIds to currencies
            beforeAnswer()
            return answer
        }
    }

    private val notifier = FakeNotifier()

    private fun usd(vararg prices: Pair<String, Double>) =
        FakePrices(Result.success(prices.associate { (id, price) -> id to mapOf(PriceCurrency.USD to price) }))

    private fun alert(target: Double, now: Double = 100.0, id: String = "bitcoin", currency: PriceCurrency = PriceCurrency.USD) =
        PriceAlert.of(CryptoCoin(id, 1, "BTC", "Bitcoin", now, 0.0, currency = currency), target, isPriceRecent = true)

    @Test
    fun hiddenAlertsLeaveRoomForOthers() {
        var isHidden = true
        val full = (1..AppConfig.Alerts.MAX_ALERTS).map { alert(100.0 + it, id = "coin$it") }
        val store = PriceAlertStore(full, isHidden = { isHidden && it.coinId != "bitcoin" })
        assertTrue(store.add(alert(500.0, id = "bitcoin")))
        assertEquals("none was lost", full.size + 1, store.alerts.value.size)
        isHidden = false
        assertEquals(false, store.add(alert(600.0, id = "bitcoin")))
    }

    @Test
    fun risingAlertFiresOnceAndSwitchesOff() = runTest {
        val store = PriceAlertStore(listOf(alert(target = 110.0)))

        assertTrue(checkPriceAlerts(store, usd("bitcoin" to 109.99), notifier))
        assertTrue(notifier.reached.isEmpty())

        checkPriceAlerts(store, usd("bitcoin" to 110.0), notifier)
        checkPriceAlerts(store, usd("bitcoin" to 120.0), notifier)

        assertEquals(listOf("bitcoin" to 110.0), notifier.reached)
        assertFalse(store.hasActive)
        assertEquals(1, store.alerts.value.size)
    }

    @Test
    fun fallingAlertFiresAtOrBelowTheTarget() = runTest {
        val store = PriceAlertStore(listOf(alert(target = 90.0)))

        checkPriceAlerts(store, usd("bitcoin" to 95.0), notifier)
        assertTrue(notifier.reached.isEmpty())
        checkPriceAlerts(store, usd("bitcoin" to 80.0), notifier)
        assertEquals(listOf("bitcoin" to 80.0), notifier.reached)
    }

    @Test
    fun noActiveAlertMakesNoRequest() = runTest {
        val prices = usd("bitcoin" to 1.0)
        assertTrue(checkPriceAlerts(PriceAlertStore(listOf(alert(110.0).copy(active = false))), prices, notifier))
        assertTrue(prices.requests.isEmpty())
    }

    @Test
    fun blockedNotificationsKeepTheAlertOn() = runTest {
        notifier.allowed = false
        val store = PriceAlertStore(listOf(alert(110.0)))
        val prices = usd("bitcoin" to 200.0)

        assertTrue(checkPriceAlerts(store, prices, notifier))
        assertTrue(prices.requests.isEmpty())
        assertTrue(store.hasActive)
    }

    @Test
    fun aFailedRequestAsksForARetry() = runTest {
        val store = PriceAlertStore(listOf(alert(110.0)))
        assertFalse(checkPriceAlerts(store, FakePrices(Result.failure(Exception("offline"))), notifier))
        assertTrue(store.hasActive)
    }

    @Test
    fun switchedOnAgainPastTheTarget_waitsForTheNextCrossing() = runTest {
        val store = PriceAlertStore(listOf(alert(110.0)))
        checkPriceAlerts(store, usd("bitcoin" to 115.0), notifier)
        store.setActive(store.alerts.value.single().id, true)

        checkPriceAlerts(store, usd("bitcoin" to 116.0), notifier) // only learns that the price is above
        assertEquals(1, notifier.reached.size)
        assertEquals(AlertDirection.FALLS, store.alerts.value.single().direction)

        checkPriceAlerts(store, usd("bitcoin" to 109.0), notifier)
        assertEquals(2, notifier.reached.size)
    }

    @Test
    fun eachAlertIsComparedInItsOwnCurrencyWithOneRequest() = runTest {
        val store = PriceAlertStore(listOf(alert(110.0), alert(600.0, now = 500.0, currency = PriceCurrency.BRL)))
        val prices = FakePrices(Result.success(mapOf("bitcoin" to mapOf(PriceCurrency.USD to 105.0, PriceCurrency.BRL to 610.0))))

        checkPriceAlerts(store, prices, notifier)

        assertEquals(listOf(setOf("bitcoin") to setOf(PriceCurrency.USD, PriceCurrency.BRL)), prices.requests)
        assertEquals(listOf("bitcoin" to 610.0), notifier.reached)
    }

    @Test
    fun pricesAtHand_fireOnlyTheAlertsOfTheirCoinAndCurrency() = runTest {
        val store = PriceAlertStore(listOf(
            alert(110.0), alert(120.0, currency = PriceCurrency.BRL), alert(110.0, id = "ethereum")
        ))
        val live = CryptoCoin("bitcoin", 1, "BTC", "Bitcoin", 130.0, 0.0, currency = PriceCurrency.USD)

        checkPriceAlerts(store, listOf(live), notifier)
        checkPriceAlerts(store, listOf(live), notifier)

        assertEquals(listOf("bitcoin" to 130.0), notifier.reached)
        assertEquals(2, store.alerts.value.count { it.active })
    }

    @Test
    fun aCoinWithoutAPriceKeepsWaitingAndDoesNotStopTheOthers() = runTest {
        val store = PriceAlertStore(listOf(alert(110.0, id = "unlisted"), alert(110.0)))
        assertTrue(checkPriceAlerts(store, usd("bitcoin" to 111.0), notifier))
        assertEquals(listOf("bitcoin" to 111.0), notifier.reached)
        assertTrue(store.alerts.value.single { it.coinId == "unlisted" }.active)
    }

    @Test
    fun anAlertDeletedDuringTheRequestDoesNotFireNorComeBack() = runTest {
        val store = PriceAlertStore(listOf(alert(110.0)))
        val prices = usd("bitcoin" to 200.0)
        prices.beforeAnswer = { store.remove(store.alerts.value.single().id) }

        checkPriceAlerts(store, prices, notifier)

        assertTrue(notifier.reached.isEmpty())
        assertTrue(store.alerts.value.isEmpty())
    }

    @Test
    fun aHiddenAlertIsNotEvenAskedFor_andStartsAfreshWhenItComesBack() = runTest {
        var isHidden = true
        val store = PriceAlertStore(listOf(alert(target = 110.0).copy(direction = AlertDirection.RISES)), isHidden = { isHidden })
        assertFalse(store.hasActive)

        assertTrue(checkPriceAlerts(store, { _, _ -> error("must not ask") }, notifier))
        store.forgetSidesOfHidden()
        isHidden = false

        assertTrue(store.hasActive)
        assertNull(store.alerts.value.single().direction)
    }
}
