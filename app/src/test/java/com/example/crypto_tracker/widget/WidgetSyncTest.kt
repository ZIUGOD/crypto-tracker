package com.example.crypto_tracker.widget

import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.repository.ICryptoRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The widget lives on the favorites alone: neither pins nor notifications have a part here. */
class WidgetSyncTest {

    private class FakeRepository(private val result: Result<List<CryptoCoin>>) : ICryptoRepository {
        val asked = mutableListOf<Set<String>>()
        override suspend fun fetchTopCryptos(focus: Set<String>) = result
        override suspend fun fetchCoins(coinIds: Set<String>): Result<List<CryptoCoin>> {
            asked += coinIds
            return result
        }
    }

    private class FakeWidget(private val placed: Boolean = true) : PriceWidget {
        var drawn = 0
        override fun isPlaced() = placed
        override fun update() { drawn++ }
    }

    private val repository = FakeRepository(Result.success(listOf(CryptoCoin("a", 1, "A", "A", 1.0, 1.0))))

    @Test
    fun asksForTheFavoritesOnly_andDraws() = runTest {
        val widget = FakeWidget()

        assertTrue(syncWidget(repository, setOf("a", "b"), widget))
        assertEquals(listOf(setOf("a", "b")), repository.asked)
        assertEquals(1, widget.drawn)
    }

    @Test
    fun itShowsTheCoinsWithAStar_orBitcoinWithoutOneWhileItIsAlone() {
        assertEquals(setOf("a", "b"), widgetCoins(setOf("a", "b"), onlyBitcoin = false))
        assertEquals(emptySet<String>(), widgetCoins(null, onlyBitcoin = false))
        assertEquals(setOf("bitcoin"), widgetCoins(null, onlyBitcoin = true))
        assertEquals(setOf("bitcoin"), widgetCoins(emptySet(), onlyBitcoin = true))
    }

    @Test
    fun withoutAWidgetOrACoin_nothingIsAsked() = runTest {
        assertTrue(syncWidget(repository, setOf("a"), FakeWidget(placed = false)))
        assertTrue(syncWidget(repository, emptySet(), FakeWidget()))
        assertTrue(repository.asked.isEmpty())
    }

    @Test
    fun aFailureKeepsTheLastPrices_andIsTriedAgain() = runTest {
        val widget = FakeWidget()
        val failing = FakeRepository(Result.failure(Exception("offline")))

        assertFalse(syncWidget(failing, setOf("a"), widget))
        assertEquals(0, widget.drawn)
    }
}
