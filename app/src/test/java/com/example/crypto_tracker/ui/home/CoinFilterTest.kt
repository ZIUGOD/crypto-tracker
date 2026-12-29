package com.example.crypto_tracker.ui.home

import com.example.crypto_tracker.config.AppConfig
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
    fun theListEndsAtTheTopButKeepsTheCoinsOfTheUser() {
        val last = coin(AppConfig.Market.LISTED_COINS_COUNT, "LAST", "Last")
        val beyond = coin(AppConfig.Market.LISTED_COINS_COUNT + 1, "NEXT", "Next")
        val unranked = coin(0, "NEW", "New")
        val all = listOf(last, beyond, unranked)

        assertEquals(listOf(last), CoinFilter().applyTo(all))
        assertEquals(all, CoinFilter().applyTo(all, ownIds = setOf("next", "new")))
        assertEquals(listOf(beyond), CoinFilter("next").applyTo(all))
        assertEquals(listOf(beyond), CoinFilter(onlyIds = setOf("next")).applyTo(all))
    }

    @Test
    fun theShortListIsBitcoinAndTheCoinsOfTheUser_butASearchFindsAll() {
        val bitcoin = coin(2, "BTC", "Bitcoin").copy(id = CoinDescriptions.BITCOIN_ID)
        val all = listOf(coin(1, "ETH", "Ethereum"), bitcoin, coin(3, "SOL", "Solana"))

        assertEquals(listOf("BTC"), CoinFilter().applyTo(all, isShort = true).map { it.symbol })
        assertEquals(listOf("BTC", "SOL"), CoinFilter().applyTo(all, ownIds = setOf("sol"), isShort = true).map { it.symbol })
        assertEquals(listOf("ETH"), CoinFilter("eth").applyTo(all, isShort = true).map { it.symbol })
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
