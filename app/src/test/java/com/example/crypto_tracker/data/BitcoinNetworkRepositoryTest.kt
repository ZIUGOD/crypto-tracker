package com.example.crypto_tracker.data

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.Block
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import com.example.crypto_tracker.data.repository.BitcoinNetworkRepository
import com.example.crypto_tracker.data.repository.TaggedAnswer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BitcoinNetworkRepositoryTest {

    private val saved = FakeSharedPreferences()
    private var now = 1_798_821_600_000L

    /** Path and tag of each question, and what is answered: a null body is "not changed". */
    private val asked = mutableListOf<Pair<String, String?>>()
    private var isOffline = false
    private var unchanged = false
    private val answers = mutableMapOf(
        "blocks" to "[${block(982_639, 1_798_820_876)},${block(982_640, 1_798_821_063)},${block(982_640, 1_798_821_000, stale = true)}]",
        "fees/recommended" to """{"fastestFee":2,"halfHourFee":1,"hourFee":1,"economyFee":1,"minimumFee":1}""",
        "difficulty-adjustment" to """{"difficultyChange":7.63,"estimatedRetargetDate":1799472465415,"remainingBlocks":1168}""",
        "mining/hashrate/3d" to """{"hashrates":[],"currentHashrate":973178701739571281920}""",
        "mining/pools/24h" to """{"pools":[{"name":"Foundry USA","blockCount":32,"share":0.2},{"name":"AntPool","blockCount":34,"share":0.21}]}"""
    )

    private fun block(height: Int, at: Long, stale: Boolean = false) =
        """{"id":"x","height":$height,"timestamp":$at,"tx_count":5559,"stale":$stale,"extras":{"reward":313280435,"pool":{"id":1,"name":"AntPool"}}}"""

    /** A new object each time, like a new start of the app over the same data. */
    private fun repository() = BitcoinNetworkRepository(saved, { url, etag ->
        val path = url.removePrefix(AppConfig.BitcoinNetwork.API_URL)
        synchronized(asked) { asked += path to etag }
        if (isOffline) throw IOException("offline")
        if (unchanged && etag != null) null else TaggedAnswer(answers.getValue(path), "tag-$path")
    }, { now }, Dispatchers.Unconfined)

    @Test
    fun theSummary_asksOnlyForBlocksAndFees() = runTest {
        val network = repository().refresh(withDetails = false)
        assertEquals(listOf("blocks", "fees/recommended"), asked.map { it.first }.sorted())
        assertEquals("newest first, without the one that left the chain", listOf(982_640, 982_639), network.blocks.map { it.height })
        assertEquals(Block(982_640, 1_798_821_063_000, 5_559, 313_280_435, "AntPool"), network.blocks.first())
        assertEquals(2.0, network.fees!!.nextBlock, 0.0)
        assertEquals(now, network.summaryAtMillis)
        assertNull(network.detailsAtMillis)
    }

    @Test
    fun theDetails_bringTheRest() = runTest {
        val network = repository().refresh(withDetails = true)
        assertEquals(5, asked.size)
        assertEquals(7.63, network.adjustment!!.changePercent, 0.0)
        assertEquals(9.73e20, network.hashrate!!, 1e18)
        assertEquals(listOf("AntPool", "Foundry USA"), network.miners.map { it.name })
        assertEquals(now, network.detailsAtMillis)
    }

    @Test
    fun anAnswerThatDidNotChange_countsAsNew() = runTest {
        repository().refresh(withDetails = false)
        now += 60_000
        unchanged = true
        val network = repository().refresh(withDetails = false)
        assertEquals(setOf("tag-blocks", "tag-fees/recommended"), asked.drop(2).map { it.second }.toSet())
        assertEquals(2, network.blocks.size)
        assertEquals(now, network.summaryAtMillis)
    }

    @Test
    fun rightAfterAnAnswer_itIsNotAskedAgain() = runTest {
        repository().refresh(withDetails = false)
        now += AppConfig.BitcoinNetwork.MIN_INTERVAL_MS - 1
        repository().refresh(withDetails = false)
        assertEquals(2, asked.size)
        now += 1
        repository().refresh(withDetails = false)
        assertEquals(4, asked.size)
    }

    @Test
    fun withoutConnection_keepsTheLastAnswersAndTheirTime() = runTest {
        val at = now
        repository().refresh(withDetails = true)
        isOffline = true
        now += 600_000
        val network = repository().refresh(withDetails = true)
        assertEquals(982_640, network.blocks.first().height)
        assertEquals(at, network.summaryAtMillis)
        assertNotNull(network.fees)

        now = at + AppConfig.BitcoinNetwork.FEES_MAX_AGE_MS
        assertNull("an old fee would be wrong", repository().saved().fees)
        assertEquals(2, repository().saved().blocks.size)
    }

    @Test
    fun oneThatDoesNotAnswer_doesNotTakeTheOthersWithIt() = runTest {
        answers["fees/recommended"] = "<html>busy</html>"
        val network = repository().refresh(withDetails = false)
        assertNull(network.fees)
        assertEquals(2, network.blocks.size)
    }

    @Test
    fun anAnswerItCannotRead_neverReplacesTheSavedOne() = runTest {
        repository().refresh(withDetails = true)
        for (bad in listOf("", "{}", "[]", "null", "<html>")) {
            now += 60_000
            answers.keys.forEach { answers[it] = bad }
            val network = repository().refresh(withDetails = true)
            assertEquals(bad, 982_640, network.blocks.first().height)
            assertEquals(bad, 2, network.miners.size)
            assertTrue(bad, network.hashrate != null && network.adjustment != null && network.fees != null)
        }
    }

    @Test
    fun savedDataThatBroke_isAskedForInFull() = runTest {
        repository().refresh(withDetails = false)
        saved.edit().putString("BLOCKS_body", "broken").apply()
        now += 60_000
        unchanged = true
        assertEquals(2, repository().refresh(withDetails = false).blocks.size)
        assertEquals(null, asked.last { it.first == "blocks" }.second)
    }
}
