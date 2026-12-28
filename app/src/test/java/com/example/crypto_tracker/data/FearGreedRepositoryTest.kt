package com.example.crypto_tracker.data

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import com.example.crypto_tracker.data.repository.FearGreedRepository
import com.example.crypto_tracker.data.repository.Mood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class FearGreedRepositoryTest {

    private val today = 1_798_329_600_000L
    private var now = today + 1_000
    private val saved = FakeSharedPreferences()
    private var calls = 0
    private var answer: () -> String = { json(16, "Extreme Fear") }

    private fun json(value: Int, name: String, at: Long = today, secondsLeft: Int = 3_600) =
        """{"data":[{"value":"$value","value_classification":"$name","timestamp":"${at / 1_000}","time_until_update":"$secondsLeft"}]}"""

    /** A new object each time, like a new start of the app over the same data. */
    private fun repository() = FearGreedRepository(saved, { calls++; answer() }, { now }, Dispatchers.Unconfined)

    @Test
    fun readsTheAnswer_andAsksAgainOnlyWhenANewOneIsDue() = runTest {
        val index = repository().current()
        assertEquals(16, index?.value)
        assertEquals(Mood.EXTREME_FEAR, index?.mood)

        now += 3_599_000
        repository().current()
        assertEquals(1, calls)

        now += 2_000
        answer = { json(55, "Greed") }
        assertEquals(Mood.GREED, repository().current()?.mood)
        assertEquals(2, calls)
    }

    @Test
    fun withoutAnAnswer_keepsTheLastOneUntilItIsOld() = runTest {
        repository().current()
        answer = { throw IOException("offline") }
        now += 4_000_000
        assertEquals(16, repository().current()?.value)

        now = today + AppConfig.FearGreed.MAX_AGE_HOURS * 3_600_000
        assertNull(repository().saved())
        assertNull(repository().current())
    }

    @Test
    fun anAnswerItCannotRead_isIgnored() = runTest {
        for (bad in listOf("", "{}", """{"data":[]}""", json(101, "Greed"), json(50, "Panic"), "<html>")) {
            answer = { bad }
            assertNull(bad, repository().current())
        }
    }

    @Test
    fun doesNotInsistWhileTheSourceDoesNotAnswer() = runTest {
        answer = { throw IOException("offline") }
        val repository = repository()
        repeat(5) { repository.current() }
        assertEquals(1, calls)

        now += AppConfig.FearGreed.RETRY_INTERVAL_MS
        repository.current()
        assertEquals(2, calls)
    }
}
