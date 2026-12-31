package com.example.crypto_tracker.data.preferences

import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.portfolio.Holding
import com.example.crypto_tracker.portfolio.HoldingJson
import com.example.crypto_tracker.wallet.WalletEntry
import com.example.crypto_tracker.wallet.WalletJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedListTest {

    private val prefs = FakeSharedPreferences()
    private val holdings = SavedList(prefs, "holdings", 1, HoldingJson::encode, HoldingJson::decode) {}
    private val entries = SavedList(prefs, "entries", 1, WalletJson::encode, WalletJson::decode) {}
    private val bitcoin = Holding("bitcoin", "BTC", "Bitcoin", 0.5, 300_000.0, PriceCurrency.BRL)
    private val payment = WalletEntry("1", 1_000L, 5_000L)

    private fun store(key: String, json: String) = prefs.edit().putString(key, json).apply()
    private fun aside(key: String) = prefs.all.filterKeys { it.startsWith("${key}_unreadable_") }.values.toList()

    @Test
    fun whatIsReadableIsReadWithoutACopy() {
        assertTrue(holdings.load().isEmpty())
        holdings.save(listOf(bitcoin))
        assertEquals(listOf(bitcoin), holdings.load())
        assertTrue(aside("holdings").isEmpty())
        assertEquals(1, prefs.getInt("holdings_format", 0))
    }

    @Test
    fun aPortfolioSavedBeforeTheFormatHadANumberIsRead() {
        store("holdings", HoldingJson.encode(listOf(bitcoin)))
        assertEquals(listOf(bitcoin), holdings.load())
    }

    @Test
    fun anUnreadableListSurvivesTheNextSave() {
        store("holdings", "not json")
        assertTrue(holdings.load().isEmpty())
        holdings.save(listOf(bitcoin))
        assertEquals(listOf<Any?>("not json"), aside("holdings"))
    }

    @Test
    fun aListReadOnlyInPartIsKeptWholeToo() {
        val json = HoldingJson.encode(listOf(bitcoin)).dropLast(1) + ",{\"coinId\":\"eth\"}]"
        store("holdings", json)
        assertEquals(listOf(bitcoin), holdings.load())
        assertEquals(listOf<Any?>(json), aside("holdings"))
    }

    @Test
    fun oneBadPaymentDoesNotLoseTheHistory() {
        val json = WalletJson.encode(listOf(payment)).dropLast(1) + ",{}]"
        store("entries", json)
        assertTrue(entries.load().isEmpty())
        entries.save(listOf(payment))
        assertEquals(listOf<Any?>(json), aside("entries"))
    }

    @Test
    fun theSameTextIsKeptOnceAndAnotherBesideIt() {
        store("holdings", "first")
        repeat(3) { holdings.load() }
        store("holdings", "second")
        holdings.load()
        assertEquals(setOf<Any?>("first", "second"), aside("holdings").toSet())
        assertEquals(2, aside("holdings").size)
    }

    @Test
    fun removingEverythingAlsoRemovesTheCopies() {
        store("holdings", "broken")
        holdings.load()
        holdings.save(emptyList())
        assertTrue(aside("holdings").isEmpty())
    }
}
