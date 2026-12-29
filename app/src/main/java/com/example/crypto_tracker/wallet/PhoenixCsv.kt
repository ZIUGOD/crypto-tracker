package com.example.crypto_tracker.wallet

import com.example.crypto_tracker.data.model.PriceCurrency
import java.time.Instant
import java.time.format.DateTimeParseException

/** The file is not a payment history of the Phoenix wallet. */
class NotPhoenixHistoryException(message: String) : Exception(message)

/**
 * Reads the payment history the Phoenix wallet exports (Settings > Payments export). Columns are found by name; those that
 * say who was paid and for what are never kept. A payment that cannot be read fails the whole file: leaving it out
 * would give a wrong balance without anyone noticing.
 */
object PhoenixCsv {
    fun parse(text: String): List<WalletEntry> {
        val rows = rowsOf(text.removePrefix("\uFEFF"))
        val header = rows.firstOrNull()?.map { it.trim().lowercase() } ?: throw NotPhoenixHistoryException("Empty file")
        if (!header.containsAll(REQUIRED)) throw NotPhoenixHistoryException("Unknown columns")

        return rows.drop(1).mapIndexedNotNull { index, row ->
            fun cell(name: String) = header.indexOf(name).takeIf { it >= 0 }?.let { row.getOrNull(it) }?.trim().orEmpty()
            fun number(name: String) = cell(name).ifEmpty { "0" }.toLong()
            try {
                val amount = cell("amount_msat").toLong()
                // Fee credit is kept by Phoenix for later fees: it is not in the balance, and fees paid with it do not leave it.
                val credit = number("fee_credit_msat")
                val change = if (amount >= 0) amount - credit.coerceAtLeast(0) else amount - credit.coerceAtMost(0)
                val entry = WalletEntry(
                    id = cell("id").ifEmpty { throw NotPhoenixHistoryException("No id in line $index") },
                    atMillis = Instant.parse(cell("date")).toEpochMilli(),
                    msat = change,
                    feeMsat = number("mining_fee_sat") * 1_000 + number("service_fee_msat"),
                    walletPrice = priceOf(cell("amount_fiat"), amount)
                )
                entry.takeIf { it.msat != 0L }
            } catch (e: NumberFormatException) {
                throw NotPhoenixHistoryException("Unreadable number in payment $index")
            } catch (e: DateTimeParseException) {
                throw NotPhoenixHistoryException("Unreadable date in payment $index")
            }
        }
    }

    /** "22.9998 USD" for the whole payment, as the price of one bitcoin. Null in a currency the app does not have. */
    private fun priceOf(fiat: String, amountMsat: Long): Money? {
        val value = fiat.substringBefore(' ').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } ?: return null
        val currency = PriceCurrency.entries.firstOrNull { it.code == fiat.substringAfter(' ', "") } ?: return null
        if (amountMsat == 0L) return null
        return Money(value / (Math.abs(amountMsat) / MSAT_PER_COIN), currency)
    }

    /** Fields may be quoted, and then hold commas, line breaks and doubled quotes. */
    private fun rowsOf(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        fun endRow() {
            row += field.toString()
            field.clear()
            if (row.size > 1 || row[0].isNotBlank()) rows += row
            row = mutableListOf()
        }
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
                c == '"' -> quoted = !quoted
                quoted -> field.append(c)
                c == ',' -> { row += field.toString(); field.clear() }
                c == '\n' -> endRow()
                c != '\r' -> field.append(c)
            }
            i++
        }
        if (quoted) throw NotPhoenixHistoryException("The file ends in the middle of a payment")
        endRow()
        return rows
    }

    private val REQUIRED = listOf("date", "id", "amount_msat")
}
