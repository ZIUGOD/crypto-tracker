package com.example.crypto_tracker.data.model

/**
 * One headline of the News tab. The app shows only the summary the publisher puts in its list and links to the
 * article, so the full text always stays on the source's own site.
 *
 * @property url Link to the article; also what tells two articles apart.
 * @property summary Plain-text lead of the article; empty when the feed has none.
 * @property publishedAtMillis Publication time, or null when the feed's date could not be read.
 * @property imageUrl Cover image (https), if the feed has one.
 */
data class NewsArticle(
    val title: String,
    val summary: String,
    val url: String,
    val source: String,
    val publishedAtMillis: Long?,
    val imageUrl: String? = null
)

/** A subject the news can be about. [coinId] is the same coin in the market list, which is where its logo comes from. */
data class NewsTopic(val id: String, val name: String, val coinId: String = id)

/** The news in one language: who publishes them ([sourceName]) and the page that lists them. [id] keeps saved ones apart. */
data class NewsEdition(val id: String, val sourceName: String, val listUrl: String)
