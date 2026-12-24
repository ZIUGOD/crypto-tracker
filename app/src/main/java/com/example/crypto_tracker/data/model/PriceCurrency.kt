package com.example.crypto_tracker.data.model

import java.util.Currency
import java.util.Locale

/**
 * Currencies prices can be shown in; both providers must quote it. To add one: add an entry here and its
 * name in `ui/settings/CurrencySection.kt`.
 *
 * @property code ISO 4217 code.
 */
enum class PriceCurrency(val code: String) {
    USD("USD"),
    BRL("BRL");

    companion object {
        /** Used when the device's own currency is not supported, and for unknown values. */
        val Default = USD

        fun fromCode(code: String?): PriceCurrency = entries.firstOrNull { it.code == code } ?: Default

        /** Currency of the "automatic" option: the one of the device's region, otherwise [Default]. */
        fun fromDevice(deviceLocales: List<Locale>): PriceCurrency {
            val region = deviceLocales.firstOrNull { it.country.isNotEmpty() } ?: return Default
            val code = try {
                Currency.getInstance(region)?.currencyCode
            } catch (_: IllegalArgumentException) {
                null // Not a real country, e.g. a continent code.
            }
            return fromCode(code)
        }
    }
}
