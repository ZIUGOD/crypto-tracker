package com.example.crypto_tracker.ui.news

import java.util.concurrent.TimeUnit

/** How long ago an article came out, in the unit a reader thinks in. The UI turns each case into text. */
sealed interface NewsAge {
    data object JustNow : NewsAge
    data class Minutes(val count: Int) : NewsAge
    data class Hours(val count: Int) : NewsAge
    data class Days(val count: Int) : NewsAge
}

/** Null when the article has no date. A date in the future (wrong clock) reads as "just now". */
fun newsAge(publishedAtMillis: Long?, nowMillis: Long): NewsAge? {
    if (publishedAtMillis == null) return null
    val minutes = TimeUnit.MILLISECONDS.toMinutes(nowMillis - publishedAtMillis)
    return when {
        minutes < 1 -> NewsAge.JustNow
        minutes < 60 -> NewsAge.Minutes(minutes.toInt())
        minutes < 24 * 60 -> NewsAge.Hours((minutes / 60).toInt())
        else -> NewsAge.Days((minutes / (24 * 60)).toInt())
    }
}
