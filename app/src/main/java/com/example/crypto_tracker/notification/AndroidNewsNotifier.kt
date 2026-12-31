package com.example.crypto_tracker.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.crypto_tracker.MainActivity
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.preferences.AppLocale
import com.example.crypto_tracker.posting.NotificationCategory

/** Posts one notification with every new headline, on a channel of its own. The next one takes its place. */
class AndroidNewsNotifier(baseContext: Context) : NewsNotifier {
    // Localized with the language chosen in Settings, also when running from the background worker.
    private val context: Context = AppLocale.wrap(baseContext)
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannel(
            NotificationChannel(
                AppConfig.News.CHANNEL_ID,
                context.getString(R.string.news_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.news_channel_description)
                group = NotificationCategory.NEWS.ensureGroup(manager, context)
            }
        )
    }

    override fun canNotify(): Boolean = NotificationCategory.NEWS.canNotify(manager, AppConfig.News.CHANNEL_ID)

    override fun notifyNew(headlines: List<NewsHeadline>) {
        val newest = headlines.first()
        val title = if (headlines.size == 1) "${newest.topic.name} · ${newest.article.source}"
        else context.getString(R.string.news_notification_title, headlines.size)
        val style = if (headlines.size == 1) NotificationCompat.BigTextStyle().bigText(newest.article.title)
        else NotificationCompat.InboxStyle().also { inbox -> headlines.forEach { inbox.addLine(it.article.title) } }

        val notification = NotificationCompat.Builder(context, AppConfig.News.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(newest.article.title)
            .setStyle(style)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setGroup(AppConfig.News.CHANNEL_ID)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setContentIntent(openNewsIntent(newest.topic.id))
            .build()
        manager.notify(AppConfig.News.NOTIFICATION_ID, notification)
        manager.notify(AppConfig.News.GROUP_SUMMARY_ID, groupSummary(title, newest))
    }

    /**
     * Never seen next to a single notification, but it makes the group complete. Android 16+ bundles notifications
     * outside a complete group with the others of the app, which would hide the pinned prices behind the news.
     */
    private fun groupSummary(title: String, newest: NewsHeadline) =
        NotificationCompat.Builder(context, AppConfig.News.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(newest.article.title)
            .setGroup(AppConfig.News.CHANNEL_ID)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setAutoCancel(true)
            .setContentIntent(openNewsIntent(newest.topic.id))
            .build()

    /** Opens the News tab on the topic of the newest headline. */
    private fun openNewsIntent(topicId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_NEWS_TOPIC, topicId)
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return PendingIntent.getActivity(context, REQUEST_OPEN_NEWS, intent, flags)
    }

    private companion object {
        const val REQUEST_OPEN_NEWS = 4
    }
}
