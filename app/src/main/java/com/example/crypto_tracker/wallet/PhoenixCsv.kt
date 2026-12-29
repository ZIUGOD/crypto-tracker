package com.example.crypto_tracker.wallet

import com.example.crypto_tracker.data.model.PriceCurrency
import java.time.Instant
import java.time.format.DateTimeParseException

/**
 * Reads the payment history the Phoenix wallet exports (Settings > Payments export). Columns are found by name; those that
 * say who was paid and for what are never kept. A payment that cannot be read fails the whole file: leaving it out
 * would give a wrong balance without anyone noticing.
 */
object PhoenixCsv {
    internal fun isHistory(table: CsvTable): Boolean = table.columns.containsAll(REQUIRED)

    fun parse(text: String): List<WalletEntry> {
        val table = CsvTable(text)
        if (!isHistory(table)) throw UnknownHistoryException("Unknown columns")
        return parse(table)
    }

    internal fun parse(table: CsvTable): List<WalletEntry> =
        table.rows.mapNotNull { row ->
            fun cell(name: String) = row[name]
            fun number(name: String) = cell(name).ifEmpty { "0" }.toLong()
            try {
                val amount = cell("amount_msat").toLong()
                // Fee credit is kept by Phoenix for later fees: it is not in the balance, and fees paid with it do not leave it.
                val credit = number("fee_credit_msat")
                val change = if (amount >= 0) amount - credit.coerceAtLeast(0) else amount - credit.coerceAtMost(0)
                val entry = WalletEntry(
                    id = cell("id").ifEmpty { row.fail("id") },
                    atMillis = Instant.parse(cell("date")).toEpochMilli(),
                    msat = change,
                    feeMsat = number("mining_fee_sat") * 1_000 + number("service_fee_msat"),
                    walletPrice = priceOf(cell("amount_fiat"), amount)
                )
                entry.takeIf { it.msat != 0L }
            } catch (_: NumberFormatException) {
                row.fail("number")
            } catch (_: DateTimeParseException) {
                row.fail("date")
            }
        }

    /** "22.9998 USD" for the whole payment, as the price of one bitcoin. Null in a currency the app does not have. */
    private fun priceOf(fiat: String, amountMsat: Long): Money? {
        val value = fiat.substringBefore(' ').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } ?: return null
        val currency = PriceCurrency.entries.firstOrNull { it.code == fiat.substringAfter(' ', "") } ?: return null
        if (amountMsat == 0L) return null
        return Money(value / (Math.abs(amountMsat) / MSAT_PER_COIN), currency)
    }

    private val REQUIRED = listOf("date", "id", "amount_msat")
}
