package com.example.crypto_tracker.data

import com.example.crypto_tracker.data.cache.CoinCacheJson
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import org.junit.Assert.assertEquals
import org.junit.Test

class CoinCacheJsonTest {

    @Test
    fun roundTripKeepsEveryField() {
        val full = CryptoCoin(
            id = "bitcoin", rank = 1, symbol = "BTC", name = "Bitcoin",
            currentPrice = 65000.5, priceChangePercentage24h = -1.25,
            imageUrl = "https://img/btc.png", high24h = 66000.0, low24h = 64000.0,
            marketCap = 1.2e12, totalVolume = 3.4e10,
            priceHistory24h = List(24) { 64000.0 + it },
            currency = PriceCurrency.BRL,
            priceAtMillis = 1_800_000_000_000L
        )
        val minimal = CryptoCoin("eth", 2, "ETH", "Ethereum", 3000.0, 0.5)

        val decoded = CoinCacheJson.decode(CoinCacheJson.encode(listOf(full, minimal)))

        assertEquals(listOf(full, minimal), decoded)
    }

    @Test
    fun aCacheWithoutCurrencyIsReadAsDollars() {
        val old = """[{"id":"bitcoin","rank":1,"symbol":"BTC","name":"Bitcoin","price":1.0,"change24h":0.0}]"""

        assertEquals(PriceCurrency.USD, CoinCacheJson.decode(old).single().currency)
    }
}
