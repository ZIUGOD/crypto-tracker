package com.example.crypto_tracker.wallet

import android.content.Context
import android.util.Log
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.PriceCurrency
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** The imported payments, newest first, on this phone only. Every screen uses the same instance ([shared]). */
class WalletStore(initial: List<WalletEntry> = emptyList(), private val save: (List<WalletEntry>) -> Unit = {}) {
    private val _entries = MutableStateFlow(initial)
    val entries: StateFlow<List<WalletEntry>> = _entries.asStateFlow()

    @Synchronized
    fun set(entries: List<WalletEntry>) {
        _entries.value = entries
        save(entries)
    }

    companion object {
        private const val KEY_ENTRIES = "entries"

        @Volatile
        private var instance: WalletStore? = null

        fun shared(context: Context): WalletStore = instance ?: synchronized(this) {
            instance ?: run {
                val prefs = context.applicationContext
                    .getSharedPreferences(AppConfig.Storage.PREF_NAME_WALLET, Context.MODE_PRIVATE)
                WalletStore(WalletJson.decode(prefs.getString(KEY_ENTRIES, null))) { entries ->
                    prefs.edit().putString(KEY_ENTRIES, WalletJson.encode(entries)).apply()
                }.also { instance = it }
            }
        }
    }
}

/** Pure JSON mapping of the saved payments. */
internal object WalletJson {
    fun encode(entries: List<WalletEntry>): String = JSONArray().apply {
        entries.forEach { entry ->
            put(
                JSONObject()
                    .put("id", entry.id)
                    .put("at", entry.atMillis)
                    .put("msat", entry.msat)
                    .put("fee", entry.feeMsat)
                    .putOpt("price", entry.walletPrice?.let(::moneyJson))
                    .putOpt("paid", entry.paid?.let(::moneyJson))
                    .put("transfer", entry.isTransfer)
                    .put("day", JSONObject().apply { entry.dayPrices.forEach { (currency, price) -> put(currency.code, price) } })
            )
        }
    }.toString()

    /** All or nothing: without one of the payments the balance would be wrong. */
    fun decode(
        json: String?,
        log: (Exception) -> Unit = { Log.w("WalletStore", "Ignoring unreadable wallet history", it) }
    ): List<WalletEntry> {
        if (json == null) return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { entryOf(array.getJSONObject(it)) }
        } catch (e: Exception) {
            log(e)
            emptyList()
        }
    }

    private fun entryOf(obj: JSONObject): WalletEntry {
        val day = obj.optJSONObject("day") ?: JSONObject()
        return WalletEntry(
            id = obj.getString("id"),
            atMillis = obj.getLong("at"),
            msat = obj.getLong("msat"),
            feeMsat = obj.getLong("fee"),
            walletPrice = moneyOf(obj.optJSONObject("price")),
            dayPrices = PriceCurrency.entries.filter { day.has(it.code) }.associateWith { day.getDouble(it.code) },
            paid = moneyOf(obj.optJSONObject("paid")),
            isTransfer = obj.getBoolean("transfer")
        )
    }

    private fun moneyJson(money: Money) = JSONObject().put("value", money.value).put("currency", money.currency.code)

    private fun moneyOf(obj: JSONObject?): Money? {
        val currency = PriceCurrency.entries.firstOrNull { it.code == obj?.optString("currency") } ?: return null
        return obj?.optDouble("value")?.takeIf { it.isFinite() && it > 0 }?.let { Money(it, currency) }
    }
}
