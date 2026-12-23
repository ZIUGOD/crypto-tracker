package com.example.crypto_tracker.alerts

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.ui.alerts.PriceAlertsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceAlertStoreTest {

    private val pepe = CryptoCoin("pepe", 40, "PEPE", "Pepe", 0.00000393, 1.0, imageUrl = "https://x/p.png", currency = PriceCurrency.BRL)
    private fun alert(target: Double) = PriceAlert.of(pepe, target, isPriceRecent = true)

    @Test
    fun directionComesFromTheCurrentPrice() {
        assertEquals(AlertDirection.RISES, alert(0.000005).direction)
        assertEquals(AlertDirection.FALLS, alert(0.000001).direction)
        assertNull(PriceAlert.of(pepe, 1.0, isPriceRecent = false).direction)
    }

    @Test
    fun refusesMoreThanTheLimitButReplacesTheSameAlert() {
        val store = PriceAlertStore()
        val max = AppConfig.Alerts.MAX_ALERTS
        repeat(max) { assertTrue(store.add(alert(1.0 + it))) }

        assertFalse(store.add(alert(99.0)))
        store.setActive(alert(1.0).id, false)
        assertTrue(store.add(alert(1.0)))

        assertEquals(max, store.alerts.value.size)
        assertTrue(store.alerts.value.all { it.active })
    }

    @Test
    fun everyChangeIsSaved() {
        val saved = mutableListOf<List<PriceAlert>>()
        val store = PriceAlertStore { saved += it }
        store.add(alert(1.0))
        store.setActive(alert(1.0).id, false)
        store.remove(alert(1.0).id)
        assertEquals(listOf(1, 1, 0), saved.map { it.size })
    }

    @Test
    fun jsonKeepsEverything() {
        val alerts = listOf(alert(0.00000512), alert(2.0).copy(active = false, direction = null, imageUrl = null))
        assertEquals(alerts, PriceAlertJson.decode(PriceAlertJson.encode(alerts)))
    }

    @Test
    fun jsonDropsOnlyTheUnreadableAlerts() {
        val good = PriceAlertJson.encode(listOf(alert(1.0))).removeSurrounding("[", "]")
        val json = """[{"coinId":"bitcoin","currency":"XXX","target":1},{"coinId":"","currency":"USD","target":1},{"coinId":"a","currency":"USD","target":-1},7,$good]"""
        assertEquals(listOf(alert(1.0)), PriceAlertJson.decode(json))
        assertTrue(PriceAlertJson.decode(null).isEmpty())
    }

    @Test
    fun viewModelRetimesTheCheckAfterEachChange() {
        val store = PriceAlertStore()
        val active = mutableListOf<Boolean>()
        val vm = PriceAlertsViewModel(store) { active += store.hasActive }

        vm.create(pepe, 1.0, isPriceRecent = true)
        vm.setActive(vm.alerts.value.single(), false)
        vm.delete(vm.alerts.value.single())

        assertEquals(listOf(true, false, false), active)
    }
}
