package com.example.crypto_tracker.alerts

import android.content.Context
import android.util.Log
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.SimpleModePreferences
import com.example.crypto_tracker.data.model.PriceCurrency
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * The user's price alerts. The screens and the background check use the same instance ([shared]), so an alert
 * that fires while the app is open changes on screen right away and neither overwrites the other's changes.
 *
 * @param isHidden Whether the user hides that alert now: it stays in the list but is not checked.
 * @param save Called with the whole list after every change.
 */
class PriceAlertStore(
    initial: List<PriceAlert> = emptyList(),
    private val isHidden: (PriceAlert) -> Boolean = { false },
    private val save: (List<PriceAlert>) -> Unit = {}
) {
    private val _alerts = MutableStateFlow(initial)
    val alerts: StateFlow<List<PriceAlert>> = _alerts.asStateFlow()

    /** The alerts to check. */
    val active: List<PriceAlert> get() = _alerts.value.filter { it.active && !isHidden(it) }

    val hasActive: Boolean get() = active.isNotEmpty()

    /** While hidden an alert is not checked, so when it comes back the price may be anywhere (see [PriceAlert.direction]). */
    @Synchronized
    fun forgetSidesOfHidden() = set(_alerts.value.map { if (isHidden(it)) it.copy(direction = null) else it })

    /** Adds [alert], or replaces the same one. Returns false when the limit was reached, not counting the hidden ones,
     * which the user could not delete to make room. */
    @Synchronized
    fun add(alert: PriceAlert): Boolean {
        val others = _alerts.value.filter { it.id != alert.id }
        if (others.count { !isHidden(it) } >= AppConfig.Alerts.MAX_ALERTS) return false
        set(others + alert)
        return true
    }

    @Synchronized
    fun remove(id: String) = set(_alerts.value.filter { it.id != id })

    /** Switching on forgets the direction: the price may be anywhere by now (see [PriceAlert.direction]). */
    @Synchronized
    fun setActive(id: String, active: Boolean) = set(
        _alerts.value.map { if (it.id == id && it.active != active) it.copy(active = active, direction = null) else it }
    )

    /**
     * Replaces [checked] with [updated], unless the user changed or deleted it while its price was being fetched.
     * Returns whether it was replaced.
     */
    @Synchronized
    fun replace(checked: PriceAlert, updated: PriceAlert): Boolean {
        if (checked !in _alerts.value) return false
        set(_alerts.value.map { if (it == checked) updated else it })
        return true
    }

    private fun set(alerts: List<PriceAlert>) {
        if (alerts == _alerts.value) return
        _alerts.value = alerts
        save(alerts)
    }

    companion object {
        private const val KEY_ALERTS = "alerts"

        @Volatile
        private var instance: PriceAlertStore? = null

        /** The instance of this process, saved in SharedPreferences (few alerts, so JSON is enough). */
        fun shared(context: Context): PriceAlertStore = instance ?: synchronized(this) {
            instance ?: run {
                val prefs = context.applicationContext
                    .getSharedPreferences(AppConfig.Storage.PREF_NAME_PRICE_ALERTS, Context.MODE_PRIVATE)
                val simpleMode = SimpleModePreferences(context.applicationContext)
                PriceAlertStore(
                    PriceAlertJson.decode(prefs.getString(KEY_ALERTS, null)),
                    isHidden = {
                        simpleMode.hides(HideablePart.ALERTS) ||
                            it.coinId != AppConfig.Market.BITCOIN_ID && simpleMode.hides(HideablePart.OTHER_COINS)
                    }
                ) { alerts ->
                    prefs.edit().putString(KEY_ALERTS, PriceAlertJson.encode(alerts)).apply()
                }.also { instance = it }
            }
        }
    }
}

/** Pure JSON mapping of the saved alerts. An unreadable alert is dropped without losing the others. */
internal object PriceAlertJson {
    fun encode(alerts: List<PriceAlert>): String = JSONArray().apply {
        alerts.forEach { alert ->
            put(
                JSONObject()
                    .put("coinId", alert.coinId)
                    .put("symbol", alert.symbol)
                    .put("name", alert.name)
                    .put("currency", alert.currency.code)
                    .put("target", alert.target)
                    .put("active", alert.active)
                    .putOpt("direction", alert.direction?.name)
                    .putOpt("imageUrl", alert.imageUrl)
            )
        }
    }.toString()

    fun decode(json: String?): List<PriceAlert> {
        if (json == null) return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { index -> alertOrNull(array.optJSONObject(index)) }
        } catch (e: Exception) {
            Log.w("PriceAlertStore", "Ignoring unreadable alerts", e)
            emptyList()
        }
    }

    private fun alertOrNull(obj: JSONObject?): PriceAlert? {
        val coinId = obj?.optString("coinId").orEmpty()
        val target = obj?.optDouble("target") ?: Double.NaN
        // An unknown currency must not fall back to another one: the same number would mean another price.
        val currency = PriceCurrency.entries.firstOrNull { it.code == obj?.optString("currency") }
        if (obj == null || coinId.isEmpty() || currency == null || !target.isFinite() || target <= 0.0) return null
        return PriceAlert(
            id = PriceAlert.idOf(coinId, currency, target),
            coinId = coinId,
            symbol = obj.optString("symbol"),
            name = obj.optString("name"),
            currency = currency,
            target = target,
            direction = AlertDirection.entries.firstOrNull { it.name == obj.optString("direction") },
            active = obj.optBoolean("active", true),
            imageUrl = obj.optString("imageUrl").takeIf { it.isNotBlank() }
        )
    }
}
