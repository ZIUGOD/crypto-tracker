package com.example.crypto_tracker.data

import com.example.crypto_tracker.data.model.Issuance
import com.example.crypto_tracker.data.model.transferCost
import org.junit.Assert.assertEquals
import org.junit.Test

class BitcoinNetworkTest {

    @Test
    fun theFirstBlock_hasFiftyCoins() {
        val first = Issuance(0)
        assertEquals(50 * Issuance.SATS_PER_COIN, first.issuedSats)
        assertEquals(210_000, first.blocksToHalving)
    }

    @Test
    fun theHalving_changesTheRewardOnItsOwnBlock() {
        val before = Issuance(839_999)
        assertEquals(1, before.blocksToHalving)
        assertEquals(625_000_000L, before.subsidySats)
        assertEquals(312_500_000L, before.nextSubsidySats)
        assertEquals(19_687_500 * Issuance.SATS_PER_COIN, before.issuedSats)

        val after = Issuance(840_000)
        assertEquals(312_500_000L, after.subsidySats)
        assertEquals(210_000, after.blocksToHalving)
        assertEquals(before.issuedSats + 312_500_000L, after.issuedSats)
    }

    @Test
    fun aBlockOfToday() {
        val now = Issuance(982_640)
        assertEquals(67_360, now.blocksToHalving)
        assertEquals(20_133_253L, now.issuedSats / Issuance.SATS_PER_COIN)
        assertEquals(0.9587f, now.issuedShare, 0.0001f)
        assertEquals(67_360 * 600_000L, now.halvingAtMillis(0))
    }

    @Test
    fun theLastCoins_neverPassTheLimit() {
        val end = Issuance(210_000 * 70)
        assertEquals(0L, end.subsidySats)
        assertEquals(20_999_999L, end.issuedSats / Issuance.SATS_PER_COIN)
    }

    @Test
    fun aFeeBecomesTheCostOfASimpleTransfer() = assertEquals(0.0000028, transferCost(2.0), 1e-12)
}
