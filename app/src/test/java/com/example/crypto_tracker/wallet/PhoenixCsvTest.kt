package com.example.crypto_tracker.wallet

import com.example.crypto_tracker.data.model.PriceCurrency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant

/** The lines come from Phoenix's own tests (CsvWriterTests.kt), so they are what the wallet really writes. */
class PhoenixCsvTest {
    private val header = "date,id,type,amount_msat,amount_fiat,fee_credit_msat,mining_fee_sat,mining_fee_fiat,service_fee_msat," +
        "service_fee_fiat,payment_hash,tx_id,confirmed_at,destination,description\n"
    private val swapIn = "2023-02-01T16:51:12.445Z,7149cca7-d1d7-428d-8ee1-d9f43e44e9d8,swap_in,100000000,22.9998 USD,0,4000,0.9199 USD," +
        "0,0.0000 USD,,343a4bfa,2023-02-01T16:51:13Z,,Via Lightning network\n"
    private val sent = "2023-02-01T17:00:26.945Z,2886283a-a250-444a-9dd7-2f22656c4c9b,lightning_sent,-103010,0.0236 USD,0,0,0.0000 USD," +
        "3010,0.0006 USD,81568b,,,03be9f,\"1 Blockaccino\n---\nThis \"\"note\"\", um:\nBrie\"\n"

    @Test
    fun readsWhatPhoenixWrites() {
        val (received, paid) = PhoenixCsv.parse(header + swapIn + sent)
        assertEquals("7149cca7-d1d7-428d-8ee1-d9f43e44e9d8", received.id)
        assertEquals(Instant.parse("2023-02-01T16:51:12.445Z").toEpochMilli(), received.atMillis)
        assertEquals(100_000_000L, received.msat)
        assertEquals(4_000_000L, received.feeMsat)
        assertEquals(PriceCurrency.USD, received.walletPrice!!.currency)
        assertEquals(22_999.83, received.walletPrice.value, 0.1)
        assertEquals(-103_010L, paid.msat) // The fee is already inside.
        assertEquals(3_010L, paid.feeMsat)
    }

    @Test
    fun windowsLinesAMarkAtTheStartAndOtherColumnOrdersAreFine() {
        val text = "\uFEFFid,amount_msat,date\r\na,5,2023-02-01T16:51:12Z\r\n"
        val entry = PhoenixCsv.parse(text).single()
        assertEquals(5L, entry.msat)
        assertNull(entry.walletPrice)
    }

    @Test
    fun anUnsupportedCurrencyHasNoPrice() {
        assertNull(PhoenixCsv.parse(header + swapIn.replace("22.9998 USD", "22.9998 JPY")).single().walletPrice)
    }

    @Test
    fun feeCreditIsNotPartOfTheBalance() {
        fun change(amount: Long, credit: Long) =
            PhoenixCsv.parse("id,date,amount_msat,fee_credit_msat\na,2023-02-01T16:51:12Z,$amount,$credit\n").singleOrNull()?.msat
        assertNull(change(1_000, 1_000)) // All of it became credit.
        assertEquals(600L, change(1_000, 400))
        assertEquals(-600L, change(-1_000, -400)) // Part of the fee was paid with credit.
    }

    @Test
    fun anythingElseIsRefusedAsAWhole() {
        val wrong = listOf("", "a,b\n1,2\n", header + swapIn.replace("100000000", "x"), header + swapIn + "yesterday,b,c,1\n", header + sent.dropLast(3))
        wrong.forEach { assertThrows(it, NotPhoenixHistoryException::class.java) { PhoenixCsv.parse(it) } }
        assertEquals(emptyList<WalletEntry>(), PhoenixCsv.parse(header))
    }
}
