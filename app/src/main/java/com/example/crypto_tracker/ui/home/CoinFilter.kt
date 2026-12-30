package com.example.crypto_tracker.ui.home

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import java.text.Normalizer
import java.util.Locale

/** The coins of the user the list can be narrowed down to. */
enum class CoinGroup { FAVORITES, PINNED }

/**
 * What the user narrowed the list down to.
 *
 * @property onlyIds The coins that were in [group] when the user asked to see only those, or null for all.
 */
data class CoinFilter(val query: String = "", val onlyIds: Set<String>? = null, val group: CoinGroup? = null) {
    val isActive: Boolean get() = query.isNotBlank() || onlyIds != null

    /**
     * Without a search, the top of the ranking and the coins of [ownIds] (pinned, favorite, open...) wherever they are
     * in it. A search looks at all of them, the best matches first: the symbol itself, then what starts with the text,
     * then what contains it; each by rank.
     *
     * @param isShort Of the ranking, only Bitcoin: what the list starts with while the user hides the ranking.
     */
    fun applyTo(coins: List<CryptoCoin>, ownIds: Set<String> = emptySet(), isShort: Boolean = false): List<CryptoCoin> {
        val candidates = if (onlyIds == null) coins else coins.filter { it.id in onlyIds }
        val text = query.searchable()
        if (text.isEmpty() && onlyIds != null) return candidates
        if (text.isEmpty()) return candidates.filter {
            val isListed = if (isShort) it.id == CoinDescriptions.BITCOIN_ID else it.rank in 1..AppConfig.Market.LISTED_COINS_COUNT
            isListed || it.id in ownIds
        }
        return candidates.mapNotNull { coin -> matchOf(coin, text)?.let { it to coin } }
            .sortedBy { (match, _) -> match } // Stable: equal matches keep the order of the ranking.
            .map { (_, coin) -> coin }
    }

    private fun matchOf(coin: CryptoCoin, text: String): Int? {
        val symbol = coin.symbol.searchable()
        val name = coin.name.searchable()
        return when {
            symbol == text || name == text -> 0
            symbol.startsWith(text) || name.startsWith(text) -> 1
            " $text" in name -> 2
            text in symbol || text in name -> 3
            else -> null
        }
    }
}

/** Without case, accents or spaces around it, so "  Decentraländ" finds "Decentraland". */
private fun String.searchable(): String =
    Normalizer.normalize(trim(), Normalizer.Form.NFD).replace(MARKS, "").lowercase(Locale.ROOT)

private val MARKS = Regex("\\p{Mn}+")
