package com.example.crypto_tracker.ui.effects

import androidx.annotation.DrawableRes
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.crypto_tracker.R
import java.time.LocalDate

/**
 * A time of the year with a decoration of its own. To add one: an entry here and its dates in [seasonOn], and its ornament in res/drawable.
 *
 * @property symbols What falls over the screen, or none for the snow of Christmas and the [Fireworks] of the New Year.
 * @property ornament What sits on the logo at the top of Home, drawn in the units of the logo.
 */
enum class Season(val symbols: List<String>, @DrawableRes val ornament: Int) {
    CHRISTMAS(emptyList(), R.drawable.logo_christmas),
    NEW_YEAR(emptyList(), R.drawable.logo_new_year),
    CARNIVAL(listOf("🎭", "🎉", "🎊"), R.drawable.logo_carnival),
    VALENTINE(listOf("❤️", "💕", "🌹"), R.drawable.logo_valentine),
    EASTER(listOf("🐰", "🥚", "🍫"), R.drawable.logo_easter),
    PIZZA_DAY(listOf("🍕"), R.drawable.logo_pizza),
    JUNE_FESTIVAL(listOf("🌽", "🔥", "🎏"), R.drawable.logo_june),
    HALLOWEEN(listOf("🎃", "👻", "🦇"), R.drawable.logo_halloween)
}

/** The season the app is decorated for: null on an ordinary day, or if the user switched the decorations off. */
val LocalSeason = staticCompositionLocalOf<Season?> { null }

/** The season of [date], or null on an ordinary day. [country] is the region of the phone: some dates are local. */
fun seasonOn(date: LocalDate, country: String): Season? {
    val inBrazil = country == "BR"
    val day = date.monthValue * 100 + date.dayOfMonth
    val toEaster = date.toEpochDay() - easterOf(date.year).toEpochDay()
    return when {
        day == 1231 || day == 101 -> Season.NEW_YEAR
        day >= 1201 || day <= 106 -> Season.CHRISTMAS
        inBrazil && toEaster in -50..-46 -> Season.CARNIVAL // From Saturday to Ash Wednesday.
        day in (if (inBrazil) 610..612 else 212..214) -> Season.VALENTINE
        toEaster in -7..1 -> Season.EASTER
        day == 522 -> Season.PIZZA_DAY // Two pizzas for 10,000 bitcoins, in 2010.
        inBrazil && day in 620..629 -> Season.JUNE_FESTIVAL
        day in 1025..1031 -> Season.HALLOWEEN
        else -> null
    }
}

/** Easter Sunday of the Gregorian calendar (Meeus/Jones/Butcher). */
internal fun easterOf(year: Int): LocalDate {
    val a = year % 19
    val b = year / 100
    val c = year % 100
    val h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30
    val l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7
    val m = (a + 11 * h + 22 * l) / 451
    val n = h + l - 7 * m + 114
    return LocalDate.of(year, n / 31, n % 31 + 1)
}
