package com.example.crypto_tracker.data.repository

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.model.PriceCurrency
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure JSON-to-model mapping for each supported provider. No I/O, so it is trivially unit-testable.
 * When a provider changes its payload, this is the only file that needs to change.
 */
object CoinParser {

    /** [currency] is the one the list was requested in. The price history still comes in US dollars. */
    fun fromCoinGecko(json: String, currency: PriceCurrency = PriceCurrency.Default): List<CryptoCoin> {
        val array = JSONArray(json)
        return (0 until array.length())
            .map { index -> coinGeckoCoin(array.getJSONObject(index), index + 1, currency) }
            .sortedBy { it.rank }
    }

    /** Dollar rate of [currency] from CoinGecko's price of Bitcoin in both; throws when either is missing or absurd. */
    fun usdRate(json: String, currency: PriceCurrency): Double {
        val bitcoin = JSONObject(json).getJSONObject("bitcoin")
        val rate = bitcoin.getDouble(currency.code.lowercase()) / bitcoin.getDouble("usd")
        require(rate.isFinite() && rate > 0.0) { "Invalid dollar rate" }
        return rate
    }

    /** Price of each coin id in each currency. Coins or currencies without a usable price are left out. */
    fun pricesById(json: String, currencies: Collection<PriceCurrency>): Map<String, Map<PriceCurrency, Double>> {
        val root = JSONObject(json)
        return root.keys().asSequence().associateWith { id ->
            val quotes = root.getJSONObject(id)
            currencies.mapNotNull { currency ->
                val price = quotes.optDoubleOrNull(currency.code.lowercase())
                if (price != null && price.isFinite() && price > 0.0) currency to price else null
            }.toMap()
        }
    }

    fun fromCoinPaprika(json: String, currency: PriceCurrency = PriceCurrency.Default): List<CryptoCoin> {
        val array = JSONArray(json)
        return (0 until array.length())
            .map { index -> coinPaprikaCoin(array.getJSONObject(index), index + 1, currency) }
            .sortedBy { it.rank }
    }

    /** CoinPaprika ids are `<symbol>-<slug>`; the app keys coins by the CoinGecko id (pins, descriptions, links). */
    private val paprikaSlugToCoinGeckoId = mapOf(
        "binance-coin" to "binancecoin",
        "xrp" to "ripple"
    )

    private fun coinGeckoIdOf(paprikaId: String, symbol: String): String {
        val slug = paprikaId.removePrefix("${symbol.lowercase()}-")
        return paprikaSlugToCoinGeckoId[slug] ?: slug
    }

    private fun coinGeckoCoin(obj: JSONObject, fallbackRank: Int, currency: PriceCurrency): CryptoCoin {
        val id = obj.getString("id")
        val name = obj.getString("name")
        val symbol = obj.getString("symbol").uppercase()
        return CryptoCoin(
            id = id,
            rank = obj.optInt("market_cap_rank", fallbackRank),
            symbol = symbol,
            name = name,
            currentPrice = obj.getDouble("current_price"),
            priceChangePercentage24h = obj.optDouble("price_change_percentage_24h", 0.0),
            imageUrl = obj.optString("image").takeIf { it.isNotBlank() },
            high24h = obj.optDoubleOrNull("high_24h"),
            low24h = obj.optDoubleOrNull("low_24h"),
            marketCap = obj.optDoubleOrNull("market_cap"),
            totalVolume = obj.optDoubleOrNull("total_volume"),
            // CoinGecko sends 7 days of hourly prices; only the last 24 hours are kept.
            priceHistory24h = priceHistoryOf(obj.optJSONObject("sparkline_in_7d")?.optJSONArray("price")),
            currency = currency
        )
    }

    private fun coinPaprikaCoin(obj: JSONObject, fallbackRank: Int, currency: PriceCurrency): CryptoCoin {
        val paprikaId = obj.getString("id")
        val symbol = obj.getString("symbol").uppercase()
        val quote = obj.getJSONObject("quotes").getJSONObject(currency.code)
        return CryptoCoin(
            id = coinGeckoIdOf(paprikaId, symbol),
            rank = obj.optInt("rank", fallbackRank),
            symbol = symbol,
            name = obj.getString("name"),
            currentPrice = quote.getDouble("price"),
            priceChangePercentage24h = quote.optDouble("percent_change_24h", 0.0),
            imageUrl = AppConfig.Network.coinpaprikaIconUrl(paprikaId),
            marketCap = quote.optDoubleOrNull("market_cap"),
            totalVolume = quote.optDoubleOrNull("volume_24h"),
            currency = currency
        )
    }

    /** Null when the key is missing or JSON null (unlike [JSONObject.optDouble], which would yield 0.0/NaN). */
    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) getDouble(key) else null
}
