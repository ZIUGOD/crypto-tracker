package com.example.crypto_tracker.data.repository

import com.example.crypto_tracker.data.cache.CoinCache
import com.example.crypto_tracker.data.model.CryptoCoin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Decorator that stores every successful fetch, so any caller keeps the saved prices up to date: the ranking in
 * [cache] and an answer with only some coins in [fewCoinsCache], which would otherwise replace the whole list.
 */
class CachingCryptoRepository(
    private val delegate: ICryptoRepository,
    private val cache: CoinCache,
    private val fewCoinsCache: CoinCache = CoinCache.None
) : ICryptoRepository {

    override suspend fun fetchTopCryptos(focus: Set<String>): Result<List<CryptoCoin>> =
        delegate.fetchTopCryptos(focus).also { cache.store(it) }

    override suspend fun fetchCoins(coinIds: Set<String>): Result<List<CryptoCoin>> =
        delegate.fetchCoins(coinIds).also { fewCoinsCache.store(it) }

    override suspend fun fetchHistory(coin: CryptoCoin): List<Double> = delegate.fetchHistory(coin)

    /** Off the caller's thread, which is the one that draws the screen: a long list takes a while to encode. */
    private suspend fun CoinCache.store(result: Result<List<CryptoCoin>>) {
        val coins = result.getOrNull() ?: return
        withContext(Dispatchers.Default) { save(coins) }
    }
}
