package com.example.crypto_tracker.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.BitcoinNetwork
import com.example.crypto_tracker.data.model.Block
import com.example.crypto_tracker.data.model.DifficultyAdjustment
import com.example.crypto_tracker.data.model.MinerShare
import com.example.crypto_tracker.data.model.NetworkFees
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** One question to Bitview. [slim] drops from the answer what the app does not use, before it is saved. */
private enum class Part(val path: String, val isDetail: Boolean, val slim: (String) -> String = { it }) {
    BLOCKS("blocks", isDetail = false, ::slimBlocks),
    FEES("fees/recommended", isDetail = false),
    ADJUSTMENT("difficulty-adjustment", isDetail = true),
    HASHRATE("mining/hashrate/3d", isDetail = true),
    MINERS("mining/pools/24h", isDetail = true)
}

/**
 * The state of the Bitcoin network, from Bitview. Each answer is kept with its tag, so asking again when nothing changed
 * brings no data, and is still there without a connection.
 */
class BitcoinNetworkRepository(
    private val prefs: SharedPreferences,
    private val http: ConditionalGet = RetryingConditionalGet(UrlConnectionGet),
    private val now: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_NETWORK_CACHE, Context.MODE_PRIVATE)
    )

    /** What is known without asking. */
    fun saved(): BitcoinNetwork {
        val blocks = read(Part.BLOCKS, ::parseBlocks)
        val fees = read(Part.FEES, ::parseFees)
        val adjustment = read(Part.ADJUSTMENT, ::parseAdjustment)
        val hashrate = read(Part.HASHRATE, ::parseHashrate)
        val miners = read(Part.MINERS, ::parseMiners)
        return BitcoinNetwork(
            blocks = blocks.orEmpty(),
            // An old fee would be a wrong one; an old block is still a block.
            fees = fees?.takeIf { now() - savedAt(Part.FEES) < AppConfig.BitcoinNetwork.FEES_MAX_AGE_MS },
            adjustment = adjustment,
            hashrate = hashrate,
            miners = miners.orEmpty(),
            summaryAtMillis = oldestOf(Part.BLOCKS.takeIf { blocks != null }, Part.FEES.takeIf { fees != null }),
            detailsAtMillis = oldestOf(
                Part.ADJUSTMENT.takeIf { adjustment != null },
                Part.HASHRATE.takeIf { hashrate != null },
                Part.MINERS.takeIf { miners != null }
            )
        )
    }

    /** Asks for the blocks and the fees, and [withDetails] for the rest. What does not answer stays as it was. */
    suspend fun refresh(withDetails: Boolean): BitcoinNetwork = withContext(dispatcher) {
        coroutineScope {
            Part.entries.filter { withDetails || !it.isDetail }.map { async { update(it) } }.awaitAll()
        }
        saved()
    }

    private fun update(part: Part) {
        if (now() - savedAt(part) in 0 until AppConfig.BitcoinNetwork.MIN_INTERVAL_MS) return
        try {
            val tag = prefs.getString(part.tagKey, null).takeIf { isReadable(part, prefs.getString(part.bodyKey, null)) }
            val answer = http.get(AppConfig.BitcoinNetwork.API_URL + part.path, tag)
            val edit = prefs.edit().putLong(part.timeKey, now())
            if (answer != null) {
                val body = part.slim(answer.body)
                if (!isReadable(part, body)) return // Only an answer that can be read replaces the saved one.
                edit.putString(part.bodyKey, body).putString(part.tagKey, answer.etag)
            }
            edit.apply()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The saved answer stays, with its time.
        }
    }

    private fun isReadable(part: Part, body: String?) = body != null && runCatching {
        when (part) {
            Part.BLOCKS -> parseBlocks(body)
            Part.FEES -> parseFees(body)
            Part.ADJUSTMENT -> parseAdjustment(body)
            Part.HASHRATE -> parseHashrate(body)
            Part.MINERS -> parseMiners(body)
        }
    }.isSuccess

    private fun <T> read(part: Part, parse: (String) -> T): T? =
        prefs.getString(part.bodyKey, null)?.let { runCatching { parse(it) }.getOrNull() }

    private fun savedAt(part: Part) = prefs.getLong(part.timeKey, 0L)

    private fun oldestOf(vararg parts: Part?): Long? = parts.filterNotNull().minOfOrNull(::savedAt)

    private val Part.bodyKey get() = "${name}_body"
    private val Part.tagKey get() = "${name}_tag"
    private val Part.timeKey get() = "${name}_at"
}

/** The same form as the answer, with only the fields [parseBlocks] reads: a tenth of the size. */
private fun slimBlocks(json: String): String {
    val all = JSONArray(json)
    val slim = JSONArray()
    for (i in 0 until all.length()) {
        val block = all.getJSONObject(i)
        if (block.optBoolean("stale")) continue // Lost the race to another block: not part of the chain.
        val extras = block.getJSONObject("extras")
        slim.put(
            JSONObject()
                .put("height", block.getInt("height"))
                .put("timestamp", block.getLong("timestamp"))
                .put("tx_count", block.getInt("tx_count"))
                .put(
                    "extras",
                    JSONObject()
                        .put("reward", extras.getLong("reward"))
                        .put("pool", JSONObject().put("name", extras.getJSONObject("pool").getString("name")))
                )
        )
    }
    return slim.toString()
}

// Each of these throws when the answer is not the expected one.

internal fun parseBlocks(json: String): List<Block> {
    val all = JSONArray(json)
    val blocks = List(all.length()) { i ->
        val block = all.getJSONObject(i)
        val extras = block.getJSONObject("extras")
        Block(
            height = block.getInt("height"),
            atMillis = TimeUnit.SECONDS.toMillis(block.getLong("timestamp")),
            transactions = block.getInt("tx_count"),
            rewardSats = extras.getLong("reward"),
            miner = extras.getJSONObject("pool").getString("name")
        )
    }.sortedByDescending { it.height }
    require(blocks.isNotEmpty() && blocks.last().height >= 0) { "No blocks" }
    return blocks
}

internal fun parseFees(json: String): NetworkFees {
    val fees = JSONObject(json)
    return NetworkFees(fees.getDouble("fastestFee"), fees.getDouble("halfHourFee"), fees.getDouble("hourFee"))
        .also { require(it.nextBlock > 0 && it.halfHour > 0 && it.hour > 0) { "Fees out of range" } }
}

internal fun parseAdjustment(json: String): DifficultyAdjustment {
    val next = JSONObject(json)
    return DifficultyAdjustment(next.getDouble("difficultyChange"), next.getLong("estimatedRetargetDate"))
}

internal fun parseHashrate(json: String): Double =
    JSONObject(json).getDouble("currentHashrate").also { require(it > 0) { "No hashrate" } }

internal fun parseMiners(json: String): List<MinerShare> {
    val pools = JSONObject(json).getJSONArray("pools")
    val miners = List(pools.length()) { i ->
        val pool = pools.getJSONObject(i)
        MinerShare(pool.getString("name"), pool.getInt("blockCount"), pool.getDouble("share"))
    }.sortedByDescending { it.blocks }
    require(miners.isNotEmpty()) { "No miners" }
    return miners
}
