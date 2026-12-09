package com.example.crypto_tracker.data.cache

import android.content.Context
import android.util.Log
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.NewsArticle
import org.json.JSONArray
import org.json.JSONObject

/** The headlines of one topic as they were fetched, with the time ([savedAtMillis]) of that fetch. */
data class CachedNews(val articles: List<NewsArticle>, val savedAtMillis: Long)

/** Contract for the last successfully fetched headlines of each topic, so they can be read offline. */
interface NewsCache {
    fun load(topicId: String): CachedNews?
    fun save(topicId: String, articles: List<NewsArticle>, savedAtMillis: Long = System.currentTimeMillis())

    /** Cache that stores nothing; the default for tests and previews. */
    object None : NewsCache {
        override fun load(topicId: String): CachedNews? = null
        override fun save(topicId: String, articles: List<NewsArticle>, savedAtMillis: Long) = Unit
    }
}

/** SharedPreferences-backed [NewsCache]: a few headlines per topic, so JSON is enough. */
class NewsCachePreferences(context: Context) : NewsCache {
    private val prefs = context.getSharedPreferences(AppConfig.Storage.PREF_NAME_NEWS_CACHE, Context.MODE_PRIVATE)

    override fun load(topicId: String): CachedNews? {
        val json = prefs.getString(articlesKey(topicId), null) ?: return null
        return try {
            val articles = NewsCacheJson.decode(json)
            if (articles.isEmpty()) null else CachedNews(articles, prefs.getLong(savedAtKey(topicId), 0L))
        } catch (e: Exception) {
            Log.w(TAG, "Ignoring unreadable news cache", e)
            null
        }
    }

    override fun save(topicId: String, articles: List<NewsArticle>, savedAtMillis: Long) {
        if (articles.isEmpty()) return
        prefs.edit()
            .putString(articlesKey(topicId), NewsCacheJson.encode(articles))
            .putLong(savedAtKey(topicId), savedAtMillis)
            .apply()
    }

    private fun articlesKey(topicId: String) = "articles_$topicId"
    private fun savedAtKey(topicId: String) = "saved_at_$topicId"

    private companion object {
        const val TAG = "NewsCache"
    }
}

/** Pure (de)serialization of cached headlines; no Android types, so it is unit-testable. */
internal object NewsCacheJson {

    fun encode(articles: List<NewsArticle>): String = JSONArray().apply {
        articles.forEach { article ->
            put(JSONObject().apply {
                put("title", article.title)
                put("summary", article.summary)
                put("url", article.url)
                put("source", article.source)
                put("publishedAt", article.publishedAtMillis ?: JSONObject.NULL)
                put("image", article.imageUrl ?: JSONObject.NULL)
            })
        }
    }.toString()

    /** Entries that lack a title or a link are skipped instead of failing the whole list. */
    fun decode(json: String): List<NewsArticle> {
        val array = JSONArray(json)
        return (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index) ?: return@mapNotNull null
            val title = obj.optString("title")
            val url = obj.optString("url")
            if (title.isBlank() || url.isBlank()) return@mapNotNull null
            NewsArticle(
                title = title,
                summary = obj.optString("summary"),
                url = url,
                source = obj.optString("source"),
                publishedAtMillis = if (obj.isNull("publishedAt")) null else obj.optLong("publishedAt"),
                imageUrl = if (obj.isNull("image")) null else obj.optString("image").takeIf { it.isNotBlank() }
            )
        }
    }
}
