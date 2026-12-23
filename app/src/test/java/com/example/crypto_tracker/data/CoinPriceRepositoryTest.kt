package com.example.crypto_tracker.data

import com.example.crypto_tracker.data.model.PriceCurrency.BRL
import com.example.crypto_tracker.data.model.PriceCurrency.USD
import com.example.crypto_tracker.data.repository.CoinPriceRepository
import com.example.crypto_tracker.data.repository.FetchState
import com.example.crypto_tracker.data.repository.HttpGet
import com.example.crypto_tracker.data.repository.HttpStatusException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoinPriceRepositoryTest {
    private val calls = mutableListOf<String>()
    private var gecko: () -> String = { """{"bitcoin":{"usd":47170,"brl":266301},"pepe":{"brl":2.216e-05,"usd":null}}""" }
    private var paprika: () -> String = {
        """[{"id":"btc-bitcoin","name":"Bitcoin","symbol":"BTC","quotes":{"USD":{"price":2.0},"BRL":{"price":10.0}}},
            {"id":"xrp-xrp","name":"XRP","symbol":"XRP","quotes":{"USD":{"price":3.0},"BRL":{"price":15.0}}}]"""
    }
    private val repository = CoinPriceRepository(
        HttpGet { url -> calls += url; if ("coingecko" in url) gecko() else paprika() }, FetchState { 0L }
    ) { _, _ -> }

    @Test
    fun asksForAllCoinsAndCurrenciesInOneRequest() = runTest {
        val prices = repository.pricesOf(linkedSetOf("bitcoin", "pepe"), linkedSetOf(USD, BRL)).getOrThrow()

        assertEquals(mapOf("bitcoin" to mapOf(USD to 47170.0, BRL to 266301.0), "pepe" to mapOf(BRL to 2.216e-05)), prices)
        assertTrue(calls.single().contains("ids=bitcoin,pepe&vs_currencies=usd,brl"))
    }

    @Test
    fun fallsBackForTheCoinsTheOtherProviderKnows() = runTest {
        gecko = { throw HttpStatusException(429, null) }
        val prices = repository.pricesOf(setOf("ripple", "pepe"), linkedSetOf(USD, BRL)).getOrThrow()

        assertEquals(mapOf("ripple" to mapOf(USD to 3.0, BRL to 15.0)), prices)
        assertTrue(calls.last().contains("quotes=USD,BRL"))
    }

    @Test
    fun failsWhenBothFailAndLeavesThemAlone() = runTest {
        gecko = { throw HttpStatusException(429, null) }
        paprika = { throw HttpStatusException(500, null) }
        assertTrue(repository.pricesOf(setOf("bitcoin"), setOf(USD)).isFailure)
        assertTrue(repository.pricesOf(setOf("bitcoin"), setOf(USD)).isFailure)
        assertEquals(2, calls.size)
    }
}
