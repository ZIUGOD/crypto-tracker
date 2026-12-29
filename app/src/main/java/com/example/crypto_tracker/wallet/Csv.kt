package com.example.crypto_tracker.wallet

/** The file is not a payment history the app can read, or a part of it is unreadable. */
class UnknownHistoryException(message: String) : Exception(message)

/** A CSV file whose columns are found by name, whatever their order. */
internal class CsvTable(text: String) {
    private val all = rowsOf(text.removePrefix("\uFEFF"))
    val columns: List<String> = all.firstOrNull()?.map { it.trim().lowercase() } ?: throw UnknownHistoryException("Empty file")

    /** Without the comment lines some wallets add at the end. */
    val rows: List<CsvRow> = all.drop(1).filterNot { it[0].startsWith("#") }.mapIndexed { index, cells -> CsvRow(index, columns, cells) }

    /** Fields may be quoted, and then hold commas, line breaks and doubled quotes. */
    private fun rowsOf(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        fun endRow() {
            row += field.toString()
            field.clear()
            if (row.size > 1 || row[0].isNotBlank()) rows += row
            row = mutableListOf()
        }
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> { field.append('"'); i++ }
                c == '"' -> quoted = !quoted
                quoted -> field.append(c)
                c == ',' -> { row += field.toString(); field.clear() }
                c == '\n' -> endRow()
                c != '\r' -> field.append(c)
            }
            i++
        }
        if (quoted) throw UnknownHistoryException("The file ends in the middle of a payment")
        endRow()
        return rows
    }
}

internal class CsvRow(private val index: Int, private val columns: List<String>, private val cells: List<String>) {
    /** Empty when there is no such column. */
    operator fun get(name: String): String =
        columns.indexOf(name).takeIf { it >= 0 }?.let { cells.getOrNull(it) }?.trim().orEmpty()

    fun fail(what: String): Nothing = throw UnknownHistoryException("Unreadable $what in payment $index")
}
