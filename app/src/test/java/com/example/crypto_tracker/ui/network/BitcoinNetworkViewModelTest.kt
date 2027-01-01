package com.example.crypto_tracker.ui.network

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.BitcoinNetworkPreferences
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import com.example.crypto_tracker.data.repository.BitcoinNetworkRepository
import com.example.crypto_tracker.data.repository.TaggedAnswer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class BitcoinNetworkViewModelTest {

    private val start = 1_798_821_600_000L
    private val cache = FakeSharedPreferences()
    private val choices = FakeSharedPreferences()
    private val connected = MutableStateFlow(true)
    private var blockQuestions = 0

    private fun TestScope.viewModel(): BitcoinNetworkViewModel {
        val now = { start + currentTime }
        val repository = BitcoinNetworkRepository(cache, { url, _ ->
            if (url.endsWith("blocks")) blockQuestions++
            if (!connected.value) throw IOException("offline")
            when {
                url.endsWith("blocks") ->
                    TaggedAnswer("""[{"height":982640,"timestamp":1798821063,"tx_count":1,"extras":{"reward":1,"pool":{"name":"AntPool"}}}]""", null)
                url.endsWith("recommended") -> TaggedAnswer("""{"fastestFee":2,"halfHourFee":1,"hourFee":1}""", null)
                else -> throw IOException("busy")
            }
        }, now, StandardTestDispatcher(testScheduler))
        return BitcoinNetworkViewModel(repository, BitcoinNetworkPreferences(choices), connected, now)
    }

    @Test
    fun itAsksNothingUntilItIsOnScreen_thenOnceAMinute_andStopsWhenItLeaves() = runTest {
        val viewModel = viewModel()
        advanceTimeBy(600_000)
        assertEquals(0, blockQuestions)

        val onScreen = launch { viewModel.keepFresh(withDetails = false) }
        runCurrent()
        assertEquals(1, blockQuestions)
        assertEquals(982_640, viewModel.state.value.network.blocks.first().height)
        advanceTimeBy(2 * AppConfig.BitcoinNetwork.POLL_INTERVAL_MS + 1)
        assertEquals(3, blockQuestions)

        onScreen.cancel()
        advanceTimeBy(600_000)
        assertEquals(3, blockQuestions)
    }

    @Test
    fun theConnectionBack_isNotWaitedForAMinute() = runTest {
        connected.value = false
        val viewModel = viewModel()
        val onScreen = launch { viewModel.keepFresh(withDetails = false) }
        runCurrent()
        assertTrue(viewModel.state.value.summaryFailed)

        connected.value = true
        runCurrent()
        assertFalse(viewModel.state.value.summaryFailed)
        assertEquals(982_640, viewModel.state.value.network.blocks.first().height)
        onScreen.cancel()
    }

    @Test
    fun whatIsSaved_saysSinceWhenOnlyAfterItIsOld() = runTest {
        val viewModel = viewModel()
        val onScreen = launch { viewModel.keepFresh(withDetails = false) }
        runCurrent()
        connected.value = false
        runCurrent()
        assertNull(viewModel.state.value.staleSince(withDetails = false))
        advanceTimeBy(AppConfig.BitcoinNetwork.RECENT_FOR_MS + AppConfig.BitcoinNetwork.POLL_INTERVAL_MS)
        assertEquals(start, viewModel.state.value.staleSince(withDetails = false))
        assertEquals(982_640, viewModel.state.value.network.blocks.first().height)
        onScreen.cancel()
    }

    @Test
    fun theDetailsMayFailAlone() = runTest {
        val viewModel = viewModel()
        val onScreen = launch { viewModel.keepFresh(withDetails = true) }
        runCurrent()
        assertTrue(viewModel.state.value.detailsFailed)
        assertFalse(viewModel.state.value.summaryFailed)
        onScreen.cancel()
    }

    @Test
    fun theChoiceIsRemembered_andTheOneOfSettingsIsFollowed() = runTest {
        val viewModel = viewModel()
        assertTrue("open until the user closes it", viewModel.isOpen.value)
        viewModel.setOpen(false)
        assertFalse(viewModel().isOpen.value)

        BitcoinNetworkPreferences(choices).isOpen = true
        viewModel.readChoice()
        assertTrue(viewModel.isOpen.value)
    }
}
