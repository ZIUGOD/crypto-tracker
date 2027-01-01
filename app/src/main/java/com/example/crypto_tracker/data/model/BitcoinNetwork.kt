package com.example.crypto_tracker.data.model

import com.example.crypto_tracker.config.AppConfig

/** One block of the chain. [rewardSats] is all the miner got: the new coins and the fees. */
data class Block(val height: Int, val atMillis: Long, val transactions: Int, val rewardSats: Long, val miner: String)

/** What it costs to send now, in satoshis for each virtual byte, from the fastest to the cheapest. */
data class NetworkFees(val nextBlock: Double, val halfHour: Double, val hour: Double)

/** The next change of the mining difficulty, which keeps the blocks about ten minutes apart. */
data class DifficultyAdjustment(val changePercent: Double, val atMillis: Long)

/** How many of the blocks of the last 24 hours [name] found. [share] goes from 0 to 1. */
data class MinerShare(val name: String, val blocks: Int, val share: Double)

/**
 * The Bitcoin network as it was last seen. What did not come is null or empty.
 *
 * @param blocks The latest ones, newest first.
 * @param hashrate Attempts for each second of all the miners together.
 * @param summaryAtMillis When the blocks and the fees were last confirmed, and [detailsAtMillis] the rest.
 */
data class BitcoinNetwork(
    val blocks: List<Block> = emptyList(),
    val fees: NetworkFees? = null,
    val adjustment: DifficultyAdjustment? = null,
    val hashrate: Double? = null,
    val miners: List<MinerShare> = emptyList(),
    val summaryAtMillis: Long? = null,
    val detailsAtMillis: Long? = null
)

/** What follows from the height of the last block alone, by the rules of Bitcoin: no service is asked for it. */
class Issuance(height: Int) {
    private val halvings = height / BLOCKS_PER_HALVING

    /** New coins of each block now, in satoshis, and after the next halving. */
    val subsidySats: Long = subsidyAfter(halvings)
    val nextSubsidySats: Long = subsidyAfter(halvings + 1)

    val blocksToHalving: Int = (halvings + 1) * BLOCKS_PER_HALVING - height

    /** Every coin issued until this block, the first one (height 0) included. */
    val issuedSats: Long =
        (0 until halvings).sumOf { subsidyAfter(it) * BLOCKS_PER_HALVING } + subsidySats * (height % BLOCKS_PER_HALVING + 1)

    /** From 0 to 1. */
    val issuedShare: Float = (issuedSats.toDouble() / MAX_SUPPLY_SATS).toFloat()

    /** Blocks are ten minutes apart on average, so this is an estimate. */
    fun halvingAtMillis(nowMillis: Long): Long = nowMillis + blocksToHalving * AppConfig.BitcoinNetwork.BLOCK_INTERVAL_MS

    private fun subsidyAfter(halvings: Int): Long = if (halvings >= 64) 0L else FIRST_SUBSIDY_SATS shr halvings

    companion object {
        const val SATS_PER_COIN = 100_000_000L
        const val MAX_COINS = 21_000_000L
        private const val MAX_SUPPLY_SATS = MAX_COINS * SATS_PER_COIN
        private const val BLOCKS_PER_HALVING = 210_000
        private const val FIRST_SUBSIDY_SATS = 50 * SATS_PER_COIN
    }
}

/** What a simple transfer costs at [satsPerByte], in bitcoins. */
fun transferCost(satsPerByte: Double): Double =
    satsPerByte * AppConfig.BitcoinNetwork.TRANSFER_SIZE_VBYTES / Issuance.SATS_PER_COIN
