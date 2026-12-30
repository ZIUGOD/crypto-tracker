package com.example.crypto_tracker.notification

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.HideablePart
import com.example.crypto_tracker.data.preferences.SimpleModePreferences
import com.example.crypto_tracker.data.model.NewsTopic

/** Persistence contract for the news notifications: whether they are on, the topics followed and what was already sent. */
interface NewsNotificationStore {
    fun isEnabled(): Boolean
    fun setEnabled(enabled: Boolean)

    /** Whether the user hides the news now; [isEnabled] keeps the choice for when they come back. */
    fun isHidden(): Boolean = false

    /** Ids of the followed topics, all of them known to the app. */
    fun getTopicIds(): Set<String>
    fun setTopicIds(topicIds: Set<String>)

    /** Keys of the last headlines notified, whatever the topic: one article can belong to several. */
    fun notifiedKeys(): List<String>
    fun rememberNotified(keys: List<String>)
}

/** What the background check has to look at; empty means it should not even be scheduled. */
fun NewsNotificationStore.activeTopics(topics: List<NewsTopic> = AppConfig.News.TOPICS): List<NewsTopic> {
    if (!isEnabled() || isHidden()) return emptyList()
    // With a single topic there is nothing to choose, whatever was followed in older versions.
    if (topics.size == 1) return topics
    val followed = getTopicIds()
    return topics.filter { it.id in followed }
}

/** SharedPreferences-backed [NewsNotificationStore]. Off by default; the default topic is followed until the user picks. */
class NewsNotificationPreferences(
    private val prefs: SharedPreferences,
    private val hidden: () -> Boolean = { false }
) : NewsNotificationStore {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_NEWS_NOTIFICATIONS, Context.MODE_PRIVATE),
        hidden = { SimpleModePreferences(context).hides(HideablePart.NEWS) }
    )

    override fun isHidden(): Boolean = hidden()

    /** Whoever had taken every topic out, when there were several to pick, wanted no news: the single one is not forced on them. */
    override fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false) && !hasNoTopic()

    override fun setEnabled(enabled: Boolean) {
        val forgetsTopics = enabled && hasNoTopic()
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply { if (forgetsTopics) remove(KEY_TOPICS) }.apply()
    }

    private fun hasNoTopic(): Boolean = AppConfig.News.TOPICS.size == 1 && prefs.getStringSet(KEY_TOPICS, null)?.isEmpty() == true

    override fun getTopicIds(): Set<String> =
        prefs.getStringSet(KEY_TOPICS, null)?.toSet() ?: setOf(AppConfig.News.DEFAULT_TOPIC_ID)

    override fun setTopicIds(topicIds: Set<String>) = prefs.edit().putStringSet(KEY_TOPICS, topicIds).apply()

    override fun notifiedKeys(): List<String> = prefs.getString(KEY_NOTIFIED, null)?.split('\n').orEmpty()

    override fun rememberNotified(keys: List<String>) {
        val all = (keys + notifiedKeys()).distinct().take(AppConfig.News.NOTIFIED_MEMORY)
        prefs.edit().putString(KEY_NOTIFIED, all.joinToString("\n")).apply()
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_TOPICS = "topic_ids"
        const val KEY_NOTIFIED = "notified_keys"
    }
}
