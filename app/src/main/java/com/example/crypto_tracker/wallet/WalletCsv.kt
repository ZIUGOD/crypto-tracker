package com.example.crypto_tracker.wallet

import java.math.BigDecimal
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Reads the Bitcoin history exported by the wallets of [readers], told apart by the names of the columns. These come from
 * the source code of each wallet, read in December 2026. As in [PhoenixCsv], who was paid and for what is never kept, and a payment
 * that cannot be read fails the whole file. Payments not confirmed yet are left out: they come with the next file.
 */
object WalletCsv {
    /** Shown to the user, in this order. */
    val WALLETS = listOf("Phoenix", "BlueWallet", "Sparrow", "Electrum", "Ledger", "Trezor", "Bitcoin Core")

    private class Reader(val id: String, val columns: Set<String>, val read: (CsvRow, ZoneId) -> Payment?)

    /** @property sats What it changed in the balance, with the fee inside what was sent. */
    private class Payment(val txId: String, val atMillis: Long, val sats: Long, val feeSats: Long = 0)

    private val readers = listOf(
        Reader("bluewallet", setOf("date", "transaction id", "amount (sats)", "status")) { row, zone ->
            if (row["status"] !in setOf("Confirmed", "Complete")) null
            else Payment(row["transaction id"], row.time("date", zone), row.sats("amount (sats)", "sats"), row.sats("fee (sats)", "sats"))
        },
        // BlueWallet until 2026: no fee and no status.
        Reader("bluewallet", setOf("date", "transaction id", "amount (btc)")) { row, zone ->
            Payment(row["transaction id"], row.time("date", zone), row.sats("amount (btc)", "btc"))
        },
        sparrow("btc"),
        sparrow("sats"),
        Reader("electrum", setOf("oc_transaction_hash", "amount_chain_bc", "timestamp")) { row, zone ->
            Payment(
                txId = row["oc_transaction_hash"].ifEmpty { row["ln_payment_hash"] },
                atMillis = row.time("timestamp", zone),
                sats = row.sats("amount_chain_bc", "btc") + row.sats("amount_lightning_bc", "btc"),
                feeSats = row.sats("network_fee_bc", "btc")
            )
        },
        Reader("ledger", setOf("operation date", "currency ticker", "operation type", "operation amount", "operation hash")) { row, zone ->
            val amount = row.sats("operation amount", "btc")
            fun payment(sats: Long, fee: Long) = Payment(row["operation hash"], row.time("operation date", zone), sats, fee)
            when {
                row["currency ticker"] != "BTC" || row["status"] == "Failed" -> null
                row["operation type"] == "IN" -> payment(amount, 0)
                row["operation type"] == "OUT" -> payment(-amount, row.sats("operation fees", "btc"))
                else -> row.fail("type")
            }
        },
        // One line for each address paid; the fee only in the first one.
        Reader("trezor", setOf("timestamp", "type", "transaction id", "fee unit", "amount unit")) { row, _ ->
            val amount = row.sats("amount", "btc")
            val fee = row.sats("fee", "btc")
            val seconds = row["timestamp"]
            fun payment(sats: Long, feeSats: Long) =
                Payment(row["transaction id"], (seconds.toLongOrNull() ?: row.fail("date")) * 1_000, sats, feeSats)
            when {
                row["amount unit"].ifEmpty { "BTC" } != "BTC" -> row.fail("coin")
                seconds.isEmpty() || seconds == "0" -> null
                row["type"] == "RECV" -> payment(amount, 0)
                row["type"] == "SENT" -> payment(-amount - fee, fee)
                row["type"] == "SELF" -> payment(-fee, fee)
                else -> row.fail("type")
            }
        },
        core("btc"),
        core("mbtc"),
        core("satoshi (sat)", "sats")
    )

    private fun sparrow(unit: String) = Reader("sparrow", setOf("date (utc)", "value ($unit)", "txid")) { row, _ ->
        if (row["date (utc)"] == "Unconfirmed") null
        else Payment(row["txid"], row.time("date (utc)", ZoneOffset.UTC), row.sats("value ($unit)", unit), row.sats("fee ($unit)", unit))
    }

    /** One line for each address too, with the fee inside the first one sent. */
    private fun core(label: String, unit: String = label) = Reader("core", setOf("confirmed", "date", "amount ($label)", "id")) { row, zone ->
        if (row["confirmed"] != "true") null else Payment(row["id"], row.time("date", zone), row.sats("amount ($label)", unit))
    }

    /** @param zone The one of wallets that write the time of the clock on the wall. */
    fun parse(text: String, zone: ZoneId = ZoneId.systemDefault()): List<WalletEntry> {
        val table = CsvTable(text)
        if (PhoenixCsv.isHistory(table)) return PhoenixCsv.parse(table)
        val reader = readers.firstOrNull { table.columns.containsAll(it.columns) } ?: throw UnknownHistoryException("Unknown columns")
        return table.rows
            .mapNotNull { row -> reader.read(row, zone)?.also { if (it.txId.isEmpty()) row.fail("id") } }
            // Lines of one transaction are one payment, but what one account sent and another received are two.
            // Bitcoin Core has a single one, which may write to itself.
            .groupBy { it.txId to (reader.id != "core" && it.sats > 0) }
            .map { (key, lines) ->
                val sats = lines.sumOf { it.sats }
                WalletEntry(
                    id = "${reader.id}:${key.first}:$sats",
                    atMillis = lines.first().atMillis,
                    msat = sats * 1_000,
                    // What a sender paid is no cost of who received.
                    feeMsat = if (sats < 0) lines.sumOf { it.feeSats } * 1_000 else 0
                )
            }
            .filter { it.msat != 0L }
    }

    private fun CsvRow.sats(column: String, unit: String): Long {
        val text = this[column].filterNot { it.isWhitespace() || it == '\'' }
        if (text.isEmpty()) return 0
        // The last mark is the decimal one: "0,00100000" and "1,234.50000000" both appear, depending on the settings.
        val decimal = text.indexOfLast { it == '.' || it == ',' }
        val plain = text.filterIndexed { index, c -> index == decimal || (c != '.' && c != ',') }.replace(',', '.')
        val places = when (unit) { "btc" -> 8; "mbtc" -> 5; else -> 0 }
        return try {
            BigDecimal(plain).movePointRight(places).longValueExact()
        } catch (_: ArithmeticException) {
            fail("amount")
        } catch (_: NumberFormatException) {
            fail("amount")
        }
    }

    /** "2026-12-01T10:00:00.000Z", or the same without a zone, with a space in the middle or without seconds. */
    private fun CsvRow.time(column: String, zone: ZoneId): Long {
        val text = this[column].replace(' ', 'T')
        return try {
            if (text.endsWith("Z")) Instant.parse(text).toEpochMilli()
            else LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
        } catch (_: DateTimeException) {
            fail("date")
        }
    }
}

/** Transaction of a payment read by [WalletCsv]; null for Phoenix, which has ids of its own. */
private val WalletEntry.txId: String? get() = id.split(':').takeIf { it.size == 3 }?.get(1)

/**
 * Marks what went from one imported wallet to another, so it counts neither as spent nor as bought. Only when all of
 * it arrived: if another person was paid in the same transaction, the user has to tell.
 */
internal fun markTransfers(entries: List<WalletEntry>): List<WalletEntry> {
    val changed = HashMap<String, WalletEntry>()
    entries.filter { it.txId != null }.groupBy { it.txId }.values.forEach { parts ->
        val sent = parts.singleOrNull { it.msat < 0 } ?: return@forEach
        val received = parts.filter { it.msat > 0 }
        if (received.isEmpty() || received.sumOf { it.msat } != -sent.msat - sent.feeMsat) return@forEach
        changed[sent.id] = sent.copy(isTransfer = true)
        // Never before it was sent, as each wallet may note a different time.
        received.forEach { changed[it.id] = it.copy(isTransfer = true, atMillis = maxOf(it.atMillis, sent.atMillis + 1)) }
    }
    return entries.map { changed[it.id] ?: it }
}
