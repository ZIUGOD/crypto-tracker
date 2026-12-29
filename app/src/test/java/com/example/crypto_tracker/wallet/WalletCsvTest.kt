package com.example.crypto_tracker.wallet

import com.example.crypto_tracker.data.model.PriceCurrency.BRL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/** Columns as in the source code of each wallet, read in December 2026; the Ledger lines come from its own tests. */
class WalletCsvTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private fun parse(text: String) = WalletCsv.parse(text, zone)
    private fun at(text: String) = Instant.parse(text).toEpochMilli()

    private fun check(entry: WalletEntry, sats: Long, fee: Long, time: String) {
        assertEquals(sats * 1_000, entry.msat)
        assertEquals(fee * 1_000, entry.feeMsat)
        assertEquals(at(time), entry.atMillis)
    }

    private val blueHeader = "Date,Transaction ID,Type,Amount (BTC),Amount (sats),Fee (BTC),Fee (sats),Memo,Status,Confirmations\r\n"

    @Test
    fun blueWallet() {
        val entries = parse(
            blueHeader + "2026-10-01T12:00:00.000Z,aa,Receive,0.00050000,50000,,,\"rent, \"\"May\"\"\",Confirmed,9\r\n" +
                "2026-10-02T12:00:00.000Z,bb,Send,-0.00020150,-20150,0.00000150,150,,Confirmed,5\r\n" +
                ",cc,Receive,0.00010000,10000,,,,Pending,0\r\n"
        )
        assertEquals(2, entries.size)
        check(entries[0], 50_000, 0, "2026-10-01T12:00:00Z")
        check(entries[1], -20_150, 150, "2026-10-02T12:00:00Z")
    }

    @Test
    fun blueWalletBeforeTheFeeColumn() {
        check(parse("Date,Transaction ID,Amount (BTC),Memo\n2025-10-01T12:00:00Z,aa,0.0005,x\n").single(), 50_000, 0, "2025-10-01T12:00:00Z")
    }

    @Test
    fun sparrowInBitcoinOrSatsWithItsNotesAtTheEnd() {
        val end = "\n\n# Historical USD values are taken from daily rates.\n"
        val sats = parse("Date (UTC),Label,Value (sats),Balance (sats),Fee (sats),Value (USD),Txid\n2026-10-02 12:30:00,,-20150,1,150,-10.00,bb\nUnconfirmed,,5,1,,,cc$end")
        check(sats.single(), -20_150, 150, "2026-10-02T12:30:00Z")
        val btc = parse("Date (UTC),Label,Value (BTC),Balance (BTC),Fee (BTC),Txid\n2026-10-02 12:30:00,,\"1.234,00020150\",\"1\",,aa\n")
        check(btc.single(), 123_400_020_150, 0, "2026-10-02T12:30:00Z")
    }

    @Test
    fun electrumUsesTheClockOfThePhoneAndAddsBothLayers() {
        val header = "oc_transaction_hash,ln_payment_hash,label,confirmations,amount_chain_bc,amount_lightning_bc,fiat_value,network_fee_bc,fiat_fee,timestamp\n"
        val entries = parse(header + "aa,,,9,0.0005,0.,,0.,,2026-10-01 09:00\nbb,,open channel,9,-0.0003015,0.0003,,0.0000015,,2026-10-02 09:00\n,ff,,,0.,-0.0001,,0.,,2026-10-03 09:00\n")
        check(entries[0], 50_000, 0, "2026-10-01T12:00:00Z")
        check(entries[1], -150, 150, "2026-10-02T12:00:00Z")
        check(entries[2], -10_000, 0, "2026-10-03T12:00:00Z")
    }

    private val ledgerHeader = "Operation Date,Status,Currency Ticker,Operation Type,Operation Amount,Operation Fees,Operation Hash,Account Name," +
        "Account xpub,Countervalue Ticker,Countervalue at Operation Date,Countervalue at CSV Export\r\n"

    @Test
    fun ledgerKeepsOnlyBitcoin() {
        val entries = parse(
            ledgerHeader + "2018-03-14T13:20:32.454Z,Confirmed,BTC,OUT,0.0067904,0.0000679,0F7C,Bitcoin 2,FB2A,USD,17.78,17.78\r\n" +
                "2018-03-14T11:13:42.205Z,Confirmed,BTC,IN,0.00119081,0.00001191,ADCE,Bitcoin 2,FB2A,USD,3.11,3.11\r\n" +
                "2018-03-14T11:13:42.205Z,Confirmed,ETH,IN,1.5,0.1,EEEE,Ethereum 1,0x,USD,3.11,3.11\r\n"
        )
        assertEquals(2, entries.size)
        check(entries[0], -679_040, 6_790, "2018-03-14T13:20:32.454Z")
        check(entries[1], 119_081, 0, "2018-03-14T11:13:42.205Z")
    }

    @Test
    fun trezorAddsTheLinesOfOneTransaction() {
        val header = "Timestamp,Date,Time,Type,Transaction ID,Fee,Fee unit,Address,Label,Amount,Amount unit,Fiat (USD),Other\n"
        val entries = parse(
            header + "1790856000,10/1/2026,9:00:00 AM GMT-3,RECV,aa,,,bc1,,0.0005,BTC,30.00,\n" +
                "1790942400,10/2/2026,9:00:00 AM GMT-3,SENT,bb,0.0000015,BTC,bc1,,0.0001,BTC,,\n" +
                "1790942400,10/2/2026,9:00:00 AM GMT-3,SENT,bb,,,bc1,,0.0002,BTC,,\n" +
                "1790942400,10/2/2026,9:00:00 AM GMT-3,SELF,cc,0.000002,BTC,bc1,,0.0002,BTC,,\n"
        )
        assertEquals(3, entries.size)
        check(entries[0], 50_000, 0, "2026-10-01T12:00:00Z")
        check(entries[1], -30_150, 150, "2026-10-02T12:00:00Z")
        check(entries[2], -200, 200, "2026-10-02T12:00:00Z")
        assertThrows(UnknownHistoryException::class.java) { parse(header + "1790856000,,,RECV,aa,,,0x,,1.5,ETH,,\n") }
    }

    @Test
    fun bitcoinCoreCountsWhatWentToItselfAsOnlyTheFee() {
        val header = "\"Confirmed\",\"Date\",\"Type\",\"Label\",\"Address\",\"Amount (BTC)\",\"ID\"\n"
        val entries = parse(
            header + "\"true\",\"2026-10-01T09:00:00\",\"Received with\",\"\",\"bc1\",\"0.00050000\",\"aa\"\n" +
                "\"true\",\"2026-10-02T09:00:00\",\"Sent to\",\"\",\"bc1\",\"-0.00020150\",\"bb\"\n" +
                "\"true\",\"2026-10-02T09:00:00\",\"Received with\",\"\",\"bc1\",\"0.00020000\",\"bb\"\n" +
                "\"false\",\"2026-10-03T09:00:00\",\"Received with\",\"\",\"bc1\",\"0.1\",\"cc\"\n"
        )
        assertEquals(listOf(50_000_000L, -150_000L), entries.map { it.msat })
        assertEquals(at("2026-10-01T12:00:00Z"), entries[0].atMillis)
    }

    @Test
    fun phoenixIsStillRead() {
        assertEquals(5L, parse("id,amount_msat,date\na,5,2023-02-01T16:51:12Z\n").single().msat)
    }

    @Test
    fun anUnreadablePaymentFailsTheWholeFile() {
        val good = "2026-10-01T12:00:00Z,aa,Receive,,50000,,,,Confirmed,9\n"
        val wrong = listOf(
            "", "a,b\n1,2\n",
            blueHeader + good + "yesterday,bb,Receive,,50000,,,,Confirmed,9\n",
            blueHeader + good + "2026-10-01T12:00:00Z,bb,Receive,,many,,,,Confirmed,9\n",
            blueHeader + good + "2026-10-01T12:00:00Z,bb,Receive,,0.5,,,,Confirmed,9\n", // Half a satoshi.
            blueHeader + good + "2026-10-01T12:00:00Z,,Receive,,50000,,,,Confirmed,9\n",
            ledgerHeader + "2026-10-01T12:00:00Z,Confirmed,BTC,STAKE,0.1,0,aa,,,,,\n"
        )
        wrong.forEach { assertThrows(it, UnknownHistoryException::class.java) { parse(it) } }
    }

    private val bought = blueHeader + "2026-10-01T12:00:00Z,aa,Receive,,50000,,,,Confirmed,9\n"
    private val movedOut = "2026-10-02T12:00:00Z,bb,Send,,-20150,,150,,Confirmed,9\n"
    private fun ledger(sats: String) = ledgerHeader + "2026-10-02T11:59:00Z,Confirmed,BTC,IN,$sats,0.0000015,bb,,,,,\n"

    @Test
    fun movingBetweenImportedWalletsIsNeitherASaleNorAPurchase() {
        val blue = parse(bought + movedOut)
        for (merged in listOf(mergeEntries(blue, parse(ledger("0.0002"))), mergeEntries(parse(ledger("0.0002")), blue))) {
            assertEquals(2, merged.count { it.isTransfer })
            val position = positionOf(merged, BRL)
            assertEquals(0.0004985, position.coins, 1e-12)
            assertEquals(0.0004985, position.inWallet, 1e-12)
            assertFalse(position.isIncomplete)
        }
    }

    @Test
    fun whenPartWentToSomeoneElseNothingIsAssumed() {
        assertTrue(mergeEntries(parse(bought + movedOut), parse(ledger("0.0001"))).none { it.isTransfer })
    }

    @Test
    fun theSameFileAgainAddsNothing() {
        val blue = parse(bought + movedOut)
        assertEquals(blue.toSet(), mergeEntries(blue, parse(bought + movedOut)).toSet())
    }
}
