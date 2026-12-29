package com.example.crypto_tracker.data.model

/**
 * One headline of the News tab. The app shows only the lead the publisher puts in its feed and links to the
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

/**
 * A subject the news can be about. [id] is also the tag of the publisher's feed for it
 * (see [NewsEdition.feedUrlTemplate]); [coinId] is the same coin
 * in the market list, which is where its logo comes from.
 */
data class NewsTopic(val id: String, val name: String, val coinId: String = id)

/**
 * The news in one language: who publishes them ([sourceName]) and where. [id] keeps the saved headlines of
 * each language apart.
 */
data class NewsEdition(val id: String, val sourceName: String, val feedUrlTemplate: String) {
    fun feedUrl(topicId: String): String = feedUrlTemplate.format(topicId)
}
