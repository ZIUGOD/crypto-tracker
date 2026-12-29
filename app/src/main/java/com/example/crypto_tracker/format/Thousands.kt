package com.example.crypto_tracker.format

import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * A number being typed, as it is shown: "1234567,5" as "1.234.567,5". What was typed does not change.
 *
 * @property marksAt Places in the typed text that have a thousands mark right before them.
 */
internal class GroupedNumber(val text: String, private val marksAt: List<Int>) {
    fun toShown(typedOffset: Int): Int = typedOffset + marksAt.count { it < typedOffset }

    fun toTyped(shownOffset: Int): Int = shownOffset - marksAt.withIndex().count { (index, at) -> at + index < shownOffset }
}

/** Only bare numbers of a thousand or more. Whoever types the marks by hand sees exactly what they typed. */
private val bareNumber = Regex("""([1-9]\d{3,})([.,]\d*)?""")

internal fun groupThousands(typed: String, locale: Locale): GroupedNumber {
    val (whole, decimals) = bareNumber.matchEntire(typed)?.destructured ?: return GroupedNumber(typed, emptyList())
    val symbols = DecimalFormatSymbols.getInstance(locale)
    val marksAt = (1 until whole.length).filter { (whole.length - it) % 3 == 0 }
    val text = buildString {
        whole.forEachIndexed { index, digit ->
            if (index in marksAt) append(symbols.groupingSeparator)
            append(digit)
        }
        // Either mark is taken as the decimal one here, whatever the language, so it is shown as such.
        if (decimals.isNotEmpty()) append(symbols.decimalSeparator).append(decimals.drop(1))
    }
    return GroupedNumber(text, marksAt)
}
