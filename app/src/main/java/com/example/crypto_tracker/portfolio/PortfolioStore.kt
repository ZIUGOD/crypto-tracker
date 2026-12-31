package com.example.crypto_tracker.portfolio

import android.content.Context
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.preferences.SavedList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The coins the user has, on this phone only. Every screen uses the same instance ([shared]).
 *
 * @param save Called with the whole list after every change.
 */
class PortfolioStore(initial: List<Holding> = emptyList(), private val save: (List<Holding>) -> Unit = {}) {
    private val _holdings = MutableStateFlow(initial)
    val holdings: StateFlow<List<Holding>> = _holdings.asStateFlow()

    /** Adds [holding], or takes the place of the one of the same coin. */
    @Synchronized
    fun put(holding: Holding) = set(_holdings.value.filter { it.coinId != holding.coinId } + holding)

    @Synchronized
    fun remove(coinId: String) = set(_holdings.value.filter { it.coinId != coinId })

    private fun set(holdings: List<Holding>) {
        _holdings.value = holdings
        save(holdings)
    }

    companion object {
        private const val KEY_HOLDINGS = "holdings"
        private const val FORMAT = 1

        @Volatile
        private var instance: PortfolioStore? = null

        fun shared(context: Context): PortfolioStore = instance ?: synchronized(this) {
            instance ?: run {
                val prefs = context.applicationContext
                    .getSharedPreferences(AppConfig.Storage.PREF_NAME_PORTFOLIO, Context.MODE_PRIVATE)
                val saved = SavedList(prefs, KEY_HOLDINGS, FORMAT, HoldingJson::encode, HoldingJson::decode)
                PortfolioStore(saved.load(), saved::save).also { instance = it }
            }
        }
    }
}

/** Pure JSON mapping of the saved holdings. An unreadable one is dropped without losing the others. */
internal object HoldingJson {
    fun encode(holdings: List<Holding>): String = JSONArray().apply {
        holdings.forEach {
            put(
                JSONObject()
                    .put("coinId", it.coinId)
                    .put("symbol", it.symbol)
                    .put("name", it.name)
                    .put("amount", it.amount)
                    .putOpt("averagePrice", it.averagePrice)
                    .put("currency", it.currency.code)
                    .putOpt("imageUrl", it.imageUrl)
            )
        }
    }.toString()

    /** @param onUnreadable Told about each holding, or part of one, that is left out. */
    fun decode(json: String?, onUnreadable: (Exception) -> Unit): List<Holding> {
        if (json == null) return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { index ->
                holdingOrNull(array.optJSONObject(index), onUnreadable)
                    .also { if (it == null) onUnreadable(JSONException("Holding $index has no coin or amount")) }
            }
        } catch (e: Exception) {
            onUnreadable(e)
            emptyList()
        }
    }

    private fun holdingOrNull(obj: JSONObject?, onUnreadable: (Exception) -> Unit): Holding? {
        val coinId = obj?.optString("coinId").orEmpty()
        val amount = obj?.optDouble("amount") ?: Double.NaN
        if (obj == null || coinId.isEmpty() || !amount.isFinite() || amount <= 0.0) return null
        // In an unknown currency the price would mean another amount, so only the price is forgotten.
        val currency = PriceCurrency.entries.firstOrNull { it.code == obj.optString("currency") }
        if (currency == null && obj.has("averagePrice")) onUnreadable(JSONException("Average price in an unknown currency"))
        return Holding(
            coinId = coinId,
            symbol = obj.optString("symbol"),
            name = obj.optString("name"),
            amount = amount,
            averagePrice = obj.optDouble("averagePrice").takeIf { currency != null && it.isFinite() && it > 0.0 },
            currency = currency ?: PriceCurrency.Default,
            imageUrl = obj.optString("imageUrl").takeIf { it.isNotBlank() }
        )
    }
}
