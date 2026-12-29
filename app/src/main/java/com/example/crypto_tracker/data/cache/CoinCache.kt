package com.example.crypto_tracker.data.cache

import android.content.Context
import android.util.Log
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.repository.priceHistoryOf
import org.json.JSONArray
import org.json.JSONObject

/** A market snapshot stored locally, with the time ([savedAtMillis]) it was fetched. */
data class CachedCoins(val coins: List<CryptoCoin>, val savedAtMillis: Long)

/** Contract for the last successfully fetched market list. */
interface CoinCache {
    fun load(): CachedCoins?
    fun save(coins: List<CryptoCoin>, savedAtMillis: Long = System.currentTimeMillis())

    /** Cache that stores nothing; the default for tests and previews. */
    object None : CoinCache {
        override fun load(): CachedCoins? = null
        override fun save(coins: List<CryptoCoin>, savedAtMillis: Long) = Unit
    }
}

/**
 * SharedPreferences-backed [CoinCache], as JSON: the longest list (see [AppConfig.Market.TOP_COINS_COUNT]) takes some
 * 70 KB. Each [file] holds one list.
 */
class CoinCachePreferences(
    context: Context,
    file: String = AppConfig.Storage.PREF_NAME_COIN_CACHE
) : CoinCache {
    private val prefs = context.getSharedPreferences(file, Context.MODE_PRIVATE)

    override fun load(): CachedCoins? {
        val json = prefs.getString(KEY_COINS, null) ?: return null
        return try {
            val coins = CoinCacheJson.decode(json)
            if (coins.isEmpty()) null else CachedCoins(coins, prefs.getLong(KEY_SAVED_AT, 0L))
        } catch (e: Exception) {
            Log.w(TAG, "Ignoring unreadable coin cache", e)
            null
        }
    }

    override fun save(coins: List<CryptoCoin>, savedAtMillis: Long) {
        if (coins.isEmpty()) return
        prefs.edit()
            .putString(KEY_COINS, CoinCacheJson.encode(coins))
            .putLong(KEY_SAVED_AT, savedAtMillis)
            .apply()
    }

    private companion object {
        const val TAG = "CoinCache"
        const val KEY_COINS = "coins_json"
        const val KEY_SAVED_AT = "saved_at"
    }
}

/** Pure (de)serialization of the cached list; no Android types, so it is unit-testable. */
internal object CoinCacheJson {

    fun encode(coins: List<CryptoCoin>): String = JSONArray().apply {
        coins.forEach { coin ->
            put(JSONObject().apply {
                put("id", coin.id)
                put("rank", coin.rank)
                put("symbol", coin.symbol)
                put("name", coin.name)
                put("price", coin.currentPrice)
                put("change24h", coin.priceChangePercentage24h)
                put("image", coin.imageUrl ?: JSONObject.NULL)
                put("high24h", coin.high24h ?: JSONObject.NULL)
                put("low24h", coin.low24h ?: JSONObject.NULL)
                put("marketCap", coin.marketCap ?: JSONObject.NULL)
                put("volume", coin.totalVolume ?: JSONObject.NULL)
                put("history24h", JSONArray(coin.priceHistory24h))
                put("currency", coin.currency.code)
                put("priceAt", coin.priceAtMillis ?: JSONObject.NULL)
                put("change30d", coin.priceChangePercentage30d ?: JSONObject.NULL)
            })
        }
    }.toString()

    fun decode(json: String): List<CryptoCoin> {
        val array = JSONArray(json)
        return (0 until array.length()).map { index ->
            val obj = array.getJSONObject(index)
            CryptoCoin(
                id = obj.getString("id"),
                rank = obj.getInt("rank"),
                symbol = obj.getString("symbol"),
                name = obj.getString("name"),
                currentPrice = obj.getDouble("price"),
                priceChangePercentage24h = obj.getDouble("change24h"),
                imageUrl = obj.optStringOrNull("image"),
                high24h = obj.optDoubleOrNull("high24h"),
                low24h = obj.optDoubleOrNull("low24h"),
                marketCap = obj.optDoubleOrNull("marketCap"),
                totalVolume = obj.optDoubleOrNull("volume"),
                priceHistory24h = priceHistoryOf(obj.optJSONArray("history24h")), // Absent in older caches
                currency = PriceCurrency.fromCode(obj.optString("currency")), // Older caches are all in dollars
                priceAtMillis = if (obj.isNull("priceAt")) null else obj.getLong("priceAt"),
                priceChangePercentage30d = obj.optDoubleOrNull("change30d")
            )
        }
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else getString(key)

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (isNull(key)) null else getDouble(key)
}
