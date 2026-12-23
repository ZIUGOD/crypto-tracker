package com.example.crypto_tracker.data.preferences

import android.content.Context
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.PriceCurrency

/** Contract for persisting the currency prices are shown in. Independent from the language. */
interface CurrencyStore {
    /** The currency to use now, with "automatic" already resolved. */
    fun getCurrency(): PriceCurrency

    /** True when the user asked the app to follow the device region. */
    fun isAutomatic(): Boolean

    fun setCurrency(currency: PriceCurrency)
    fun setAutomatic()
}

/** SharedPreferences-backed [CurrencyStore]; [PriceCurrency.Default] until the user chooses. */
class CurrencyPreferences(context: Context) : CurrencyStore {
    private val prefs = context.getSharedPreferences(AppConfig.Storage.PREF_NAME_CURRENCY, Context.MODE_PRIVATE)

    override fun getCurrency(): PriceCurrency =
        if (isAutomatic()) PriceCurrency.fromDevice(deviceLocales()) else PriceCurrency.fromCode(stored())

    override fun isAutomatic(): Boolean = stored() == AUTOMATIC

    override fun setCurrency(currency: PriceCurrency) = store(currency.code)

    override fun setAutomatic() = store(AUTOMATIC)

    private fun stored(): String? = prefs.getString(KEY_CURRENCY, null)

    private fun store(value: String) = prefs.edit().putString(KEY_CURRENCY, value).apply()

    private companion object {
        const val KEY_CURRENCY = "currency_code"
    }
}

/** Forgets everything with the process; the default for tests and previews. "Automatic" finds [device]. */
class InMemoryCurrencyStore(private val device: PriceCurrency = PriceCurrency.Default) : CurrencyStore {
    private var chosen: PriceCurrency? = PriceCurrency.Default
    override fun getCurrency() = chosen ?: device
    override fun isAutomatic() = chosen == null
    override fun setCurrency(currency: PriceCurrency) { chosen = currency }
    override fun setAutomatic() { chosen = null }
}
