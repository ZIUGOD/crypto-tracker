package com.example.crypto_tracker.ui.effects

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class SeasonTest {
    private fun on(date: String, country: String = "US") = seasonOn(LocalDate.parse(date), country)

    @Test
    fun easterFallsOnTheKnownSundays() {
        val known = listOf("2024-03-31", "2025-04-20", "2026-04-05", "2027-03-28", "2028-04-16", "2038-04-25")
        known.forEach { assertEquals(LocalDate.parse(it), easterOf(it.take(4).toInt())) }
    }

    @Test
    fun christmasGoesOverTheYearWithNewYearInside() {
        assertNull(on("2026-11-30"))
        listOf("2026-12-01", "2026-12-28", "2027-01-02", "2027-01-06").forEach { assertEquals(it, Season.CHRISTMAS, on(it)) }
        listOf("2026-12-31", "2027-01-01").forEach { assertEquals(it, Season.NEW_YEAR, on(it)) }
        assertNull(on("2027-01-07"))
    }

    @Test
    fun easterLastsAWeekAndIsForEveryone() {
        assertNull(on("2027-03-20"))
        listOf("2027-03-21", "2027-03-28", "2027-03-29").forEach { assertEquals(it, Season.EASTER, on(it, "BR")) }
        assertNull(on("2027-03-30"))
    }

    @Test
    fun someDatesDependOnTheCountry() {
        assertEquals(Season.VALENTINE, on("2027-02-14"))
        assertEquals(Season.VALENTINE, on("2027-06-12", "BR"))
        assertNull(on("2027-06-12"))
        assertEquals(Season.CARNIVAL, on("2027-02-09", "BR")) // Shrove Tuesday.
        assertNull(on("2027-02-09"))
        assertEquals(Season.JUNE_FESTIVAL, on("2027-06-24", "BR"))
        assertNull(on("2027-06-24"))
    }

    @Test
    fun theRestOfTheYear() {
        assertEquals(Season.PIZZA_DAY, on("2027-05-22"))
        assertEquals(Season.HALLOWEEN, on("2027-10-31"))
        assertNull(on("2027-08-15", "BR"))
    }
}
