package com.example.crypto_tracker.notification

import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.formatShortPrice
import java.util.Date
import java.util.Locale

/**
 * Layouts of the price notification. Closed: the first coin large (logo, price, change, trend) and, with more than
 * one, a small line with the others. Open: a row per coin, or a wide chart with the day's range when there is only one,
 * and the time of the prices.
 */
internal class PriceNotificationViews(
    private val context: Context,
    /** Follows the system, while [context] is a copy that keeps the theme and text size it was made with. */
    private val systemContext: Context,
    private val locale: Locale
) {

    /** A color for each system theme, since the theme can change while the notification is on screen. */
    private class ThemedColor(val day: Int, val night: Int)

    private val dayContext = contextFor(Configuration.UI_MODE_NIGHT_NO)
    private val nightContext = contextFor(Configuration.UI_MODE_NIGHT_YES)
    private val rising = themedColor(R.color.notification_rising)
    private val falling = themedColor(R.color.notification_falling)

    private val isNight: Boolean
        get() = systemContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES

    fun collapsed(coins: List<CryptoCoin>, rows: List<NotificationRow>): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.notification_prices_collapsed)
        views.bindPrice(coins.first(), rows.first())
        views.limitTextSize(R.id.notification_price to 16f, R.id.notification_change to 14f)
        // The logo stands for the name, which only a screen reader needs.
        views.setContentDescription(R.id.notification_coin_logo, rows.first().name)
        views.setTextViewText(R.id.notification_details, others(rows))
        views.setViewVisibility(R.id.notification_details, if (rows.size > 1) View.VISIBLE else View.GONE)
        views.bindTrend(coins.first(), rows.first(), R.dimen.notification_trend_width, R.dimen.notification_trend_height)
        return views
    }

    fun expanded(coins: List<CryptoCoin>, rows: List<NotificationRow>, fetchedAtMillis: Long): RemoteViews {
        val views = if (coins.size == 1) expandedSingle(coins.first(), rows.first()) else expandedList(coins, rows)
        views.setTextViewText(R.id.notification_time, timeOf(fetchedAtMillis))
        return views
    }

    private fun expandedList(coins: List<CryptoCoin>, rows: List<NotificationRow>): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.notification_prices_expanded)
        views.removeAllViews(R.id.notification_rows) // A reused layout would otherwise keep the old rows.
        coins.zip(rows).forEach { (coin, row) ->
            val line = RemoteViews(context.packageName, R.layout.notification_price_row)
            line.bindPrice(coin, row)
            line.limitTextSize(R.id.notification_name to 14f, R.id.notification_price to 14f, R.id.notification_change to 13f)
            line.setTextViewText(R.id.notification_name, row.symbol) // Names do not fit next to a price and a chart.
            line.bindTrend(coin, row, R.dimen.notification_row_trend_width, R.dimen.notification_row_trend_height)
            views.addView(R.id.notification_rows, line)
        }
        return views
    }

    private fun expandedSingle(coin: CryptoCoin, row: NotificationRow): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.notification_price_single)
        views.bindPrice(coin, row)
        views.setTextViewText(R.id.notification_name, row.name)
        views.bindTrend(coin, row, R.dimen.notification_wide_trend_width, R.dimen.notification_wide_trend_height, sharesLine = false)
        views.bindStat(R.id.notification_low, R.string.coin_stat_low_24h, coin.shownLow24h, coin)
        views.bindStat(R.id.notification_high, R.string.coin_stat_high_24h, coin.shownHigh24h, coin)
        return views
    }

    private fun RemoteViews.bindPrice(coin: CryptoCoin, row: NotificationRow) {
        setImageViewBitmap(R.id.notification_coin_logo, CoinLogos.getOrLetter(context, coin))
        setTextViewText(R.id.notification_price, row.price)
        setTextViewText(R.id.notification_change, row.change)
        val color = colorOf(row)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setColorInt(R.id.notification_change, "setTextColor", color.day, color.night)
        } else {
            setTextColor(R.id.notification_change, current(color))
        }
    }

    /**
     * Texts that share a line grow with the user's text size only while the line still fits: "+6.2" cut from
     * "+6.27%" would read as another number. [sizes] are the sizes in the layouts.
     */
    private fun RemoteViews.limitTextSize(vararg sizes: Pair<Int, Float>) {
        val limit = AppConfig.Notifications.LINE_MAX_FONT_SCALE
        if (systemContext.resources.configuration.fontScale <= limit) return
        sizes.forEach { (view, size) -> setTextViewTextSize(view, TypedValue.COMPLEX_UNIT_DIP, size * limit) }
    }

    /** @param sharesLine The chart is next to texts, so it gives them its place when the user reads with large text. */
    private fun RemoteViews.bindTrend(
        coin: CryptoCoin,
        row: NotificationRow,
        width: Int,
        height: Int,
        sharesLine: Boolean = true
    ) {
        val resources = context.resources
        fun trend(color: Int) = trendBitmap(
            coin,
            resources.getDimensionPixelSize(width),
            resources.getDimensionPixelSize(height),
            resources.getDimension(R.dimen.notification_trend_line),
            color,
            hasDot = !sharesLine // A small chart may be squeezed, which would turn the dot into an oval.
        )
        val fits = !sharesLine ||
            systemContext.resources.configuration.fontScale <= AppConfig.Notifications.CHART_MAX_FONT_SCALE
        val hasTrend = AppConfig.Notifications.SHOW_CHART && fits && coin.priceHistory24h.isNotEmpty()
        // On a shared line it keeps its place when hidden, so prices and changes stay in columns.
        val hidden = if (sharesLine) View.INVISIBLE else View.GONE
        setViewVisibility(R.id.notification_trend, if (hasTrend) View.VISIBLE else hidden)
        if (!hasTrend) return
        val color = colorOf(row)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val day = Icon.createWithBitmap(trend(color.day))
            setIcon(R.id.notification_trend, "setImageIcon", day, Icon.createWithBitmap(trend(color.night)))
        } else {
            setImageViewBitmap(R.id.notification_trend, trend(current(color)))
        }
    }

    private fun RemoteViews.bindStat(view: Int, label: Int, value: Double?, coin: CryptoCoin) {
        setTextViewText(view, value?.let { "${context.getString(label)} ${formatShortPrice(it, coin.currency, locale)}" }.orEmpty())
    }

    /** "12:50 PM". Prices from another day (offline) also say which one. */
    private fun timeOf(fetchedAtMillis: Long): String {
        val clock = DateFormat.getTimeFormat(context).format(Date(fetchedAtMillis))
        if (DateUtils.isToday(fetchedAtMillis)) return clock
        return "${DateFormat.getDateFormat(context).format(Date(fetchedAtMillis))} $clock"
    }

    /** "ETH +4.15% · SOL -3.20%": every coin but the first, which has the line above to itself. */
    private fun others(rows: List<NotificationRow>): CharSequence = SpannableStringBuilder().apply {
        rows.drop(1).forEach { row ->
            if (isNotEmpty()) append(" · ")
            append("${row.symbol} ")
            append(row.change, ForegroundColorSpan(current(colorOf(row))), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun colorOf(row: NotificationRow) = if (row.isRising) rising else falling

    private fun current(color: ThemedColor) = if (isNight) color.night else color.day

    private fun themedColor(id: Int) = ThemedColor(dayContext.getColor(id), nightContext.getColor(id))

    private fun contextFor(nightMode: Int): Context = context.createConfigurationContext(
        Configuration(context.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightMode
        }
    )
}
