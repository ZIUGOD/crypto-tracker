package com.example.crypto_tracker.notification

import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.data.preferences.FakeSharedPreferences
import com.example.crypto_tracker.data.preferences.PinnedCoinsStore
import com.example.crypto_tracker.data.repository.ICryptoRepository
import com.example.crypto_tracker.format.formatTimeOfDay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class DailySummaryTest {

    private class FakePins(private val ids: Set<String>) : PinnedCoinsStore {
        override fun hasSelection() = true
        override fun getSelectedCoinIds() = ids
        override fun setSelectedCoinIds(coinIds: Set<String>) = Unit
    }

    private class FakeNotifier(var allowed: Boolean = true) : DailySummaryNotifier {
        val sent = mutableListOf<List<String>>()
        override fun canNotify() = allowed
        override fun notifySummary(coins: List<CryptoCoin>) {
            sent += coins.map { it.id }
        }
    }

    private class FakeRepository(var result: Result<List<CryptoCoin>>) : ICryptoRepository {
        var calls = 0
        override suspend fun fetchTopCryptos(focus: Set<String>): Result<List<CryptoCoin>> {
            calls++
            return result
        }
    }

    private val zone = ZoneId.of("America/Sao_Paulo")
    private fun at(day: Int, hour: Int, minute: Int = 0) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone)
    private fun coin(id: String, rank: Int) = CryptoCoin(id, rank, id, id, 100.0, 1.0)

    private val nine = 9 * 60
    private val store = DailySummaryPreferences(FakeSharedPreferences()).apply { setEnabled(true) }
    private val pins = FakePins(setOf("btc", "eth"))
    private val repository = FakeRepository(Result.success(listOf(coin("eth", 2), coin("btc", 1), coin("doge", 9))))
    private val notifier = FakeNotifier()

    private suspend fun run(now: ZonedDateTime, pinned: PinnedCoinsStore = pins) =
        sendDailySummary(store, pinned, repository, notifier, now)

    @Test
    fun startsOff_andSuggestsNineInTheMorning() {
        val fresh = DailySummaryPreferences(FakeSharedPreferences())
        assertFalse(fresh.isEnabled())
        assertEquals(nine, fresh.getMinuteOfDay())
    }

    @Test
    fun theNextOne_isTodayWhileItIsAhead_andTomorrowOnceItCame() {
        assertEquals(at(26, 9), nextSummaryAt(at(26, 8, 59), nine, null))
        assertEquals(at(27, 9), nextSummaryAt(at(26, 9), nine, null))
        // Moving the time to later on the same day does not bring a second one.
        assertEquals(at(27, 18), nextSummaryAt(at(26, 10), 18 * 60, LocalDate.of(2026, 12, 26)))
    }

    @Test
    fun theNextOne_keepsItsTimeWhenTheClocksChange() {
        val newYork = ZoneId.of("America/New_York")
        val before = ZonedDateTime.of(2027, 3, 13, 10, 0, 0, 0, newYork)
        assertEquals(ZonedDateTime.of(2027, 3, 14, 9, 0, 0, 0, newYork), nextSummaryAt(before, nine, null))
    }

    @Test
    fun sendsThePinnedCoinsByRank_onceADay() = runTest {
        assertTrue(run(at(26, 9, 3)))
        assertTrue(run(at(26, 15)))
        assertEquals(listOf(listOf("btc", "eth")), notifier.sent)

        assertTrue(run(at(27, 9)))
        assertEquals(2, notifier.sent.size)
    }

    @Test
    fun aLateOne_doesNotTakeThePlaceOfTheNextDay() = runTest {
        assertTrue(run(at(27, 0, 30)))
        assertTrue(notifier.sent.isEmpty())
        assertTrue(run(at(27, 9)))
        assertEquals(1, notifier.sent.size)
    }

    @Test
    fun withoutPrices_itIsTriedAgainAndTheDayIsNotSpent() = runTest {
        val good = repository.result
        repository.result = Result.failure(IOException("offline"))
        assertFalse(run(at(26, 9)))
        repository.result = good
        assertTrue(run(at(26, 9, 1)))
        assertEquals(1, notifier.sent.size)
    }

    @Test
    fun nothingToShowOrNobodyToSeeIt_makesNoNetworkCall() = runTest {
        assertTrue(run(at(26, 9), pinned = FakePins(emptySet())))
        notifier.allowed = false
        assertTrue(run(at(26, 9)))
        notifier.allowed = true
        store.setEnabled(false)
        assertTrue(run(at(26, 9)))
        assertEquals(0, repository.calls)
    }

    @Test
    fun theTimeFollowsTheClockOfThePhone() {
        assertEquals("18:05", formatTimeOfDay(18 * 60 + 5, is24Hour = true, Locale.US))
        assertEquals("6:05 PM", formatTimeOfDay(18 * 60 + 5, is24Hour = false, Locale.US))
    }
}
