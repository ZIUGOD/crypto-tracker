package com.example.crypto_tracker.ui.home

import com.example.crypto_tracker.data.model.CryptoCoin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoinFilterTest {

    private fun coin(rank: Int, symbol: String, name: String) = CryptoCoin(symbol.lowercase(), rank, symbol, name, 1.0, 0.0)

    private val coins = listOf(
        coin(1, "BTC", "Bitcoin"),
        coin(2, "ETH", "Ethereum"),
        coin(3, "WBTC", "Wrapped Bitcoin"),
        coin(4, "BCH", "Bitcoin Cash"),
        coin(5, "SOL", "Solana"),
        coin(6, "MSOL", "Marinade Staked SOL"),
        coin(7, "ETHFI", "ether.fi")
    )

    private fun found(query: String, onlyIds: Set<String>? = null) = CoinFilter(query, onlyIds).applyTo(coins).map { it.symbol }

    @Test
    fun withoutAQueryTheListIsUntouched() {
        assertEquals(coins, CoinFilter().applyTo(coins))
        assertEquals(coins, CoinFilter("  ").applyTo(coins))
        assertFalse(CoinFilter("  ").isActive)
    }

    @Test
    fun theBestMatchComesFirstAndTiesFollowTheRanking() {
        assertEquals(listOf("BTC", "BCH", "WBTC"), found("bitcoin"))
        assertEquals(listOf("SOL", "MSOL"), found("sol"))
        assertEquals(listOf("ETH", "ETHFI"), found("eth"))
    }

    @Test
    fun caseAccentsAndSpacesDoNotMatter() {
        assertEquals(listOf("SOL"), found(" SOLÂNA "))
    }

    @Test
    fun nothingFoundIsAnEmptyList() {
        assertTrue(found("zzz").isEmpty())
    }

    @Test
    fun onlyPinnedCombinesWithTheSearch() {
        assertEquals(listOf("BTC", "SOL"), found("", setOf("btc", "sol")))
        assertEquals(listOf("SOL"), found("sol", setOf("btc", "sol")))
        assertTrue(CoinFilter(onlyIds = emptySet()).isActive)
    }
}
