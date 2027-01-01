package com.example.crypto_tracker.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.os.BundleCompat
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.cache.CachedCoins
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.posting.CoinLogos
import com.example.crypto_tracker.posting.notificationRow
import com.example.crypto_tracker.posting.openAppIntent
import com.example.crypto_tracker.posting.refreshIntent

/**
 * Layouts of the widget. Colors come from the resources, so they follow the system theme without a redraw.
 *
 * @param context In the app's language.
 * @param fontScale The system's text size.
 * @param onlyBitcoin Whether Bitcoin is the only coin of the app, so its price can be larger.
 */
internal class PriceWidgetViews(private val context: Context, private val fontScale: Float, private val onlyBitcoin: Boolean) {
    private val locale = context.resources.configuration.locales[0]

    /** [prices] for each size the home screen may show the widget in, or what to do while there are none. */
    fun build(prices: CachedCoins?, options: Bundle): RemoteViews {
        if (prices == null) return message()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizes = BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            if (!sizes.isNullOrEmpty()) return RemoteViews(sizes.associateWith { prices(prices, it.width, it.height) })
        }
        fun size(key: String) = options.getInt(key).toFloat()
        return RemoteViews(
            prices(prices, size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH), size(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)),
            prices(prices, size(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), size(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))
        )
    }

    private fun message() = RemoteViews(context.packageName, R.layout.widget_message).apply {
        setTextViewText(R.id.widget_message, context.getString(if (onlyBitcoin) R.string.widget_empty_bitcoin else R.string.widget_empty))
        setOnClickPendingIntent(android.R.id.background, openAppIntent(context))
    }

    private fun prices(prices: CachedCoins, widthDp: Float, heightDp: Float): RemoteViews {
        val layout = WidgetLayout(widthDp, heightDp, fontScale)
        val views = RemoteViews(context.packageName, R.layout.widget_prices)
        val pattern = DateFormat.getBestDateTimePattern(locale, widgetTimeSkeleton(DateFormat.is24HourFormat(context)))
        val time = widgetTime(prices.savedAtMillis, pattern, locale)
        views.setTextViewText(R.id.widget_time, time)
        views.setContentDescription(R.id.widget_time, context.getString(R.string.widget_time_description, time))
        views.setTextSize(R.id.widget_time, AppConfig.Widget.TIME_TEXT_DP * layout.textScale)
        views.setContentDescription(R.id.widget_refresh, context.getString(R.string.notification_action_refresh))
        views.setOnClickPendingIntent(R.id.widget_refresh, refreshIntent(context))
        views.setOnClickPendingIntent(android.R.id.background, openAppIntent(context))
        views.removeAllViews(R.id.widget_rows) // A reused layout would otherwise keep the old rows.
        prices.coins.take(layout.rows).forEach { views.addView(R.id.widget_rows, row(it, layout)) }
        return views
    }

    private fun row(coin: CryptoCoin, layout: WidgetLayout): RemoteViews {
        val row = notificationRow(coin, locale)
        val views = RemoteViews(context.packageName, if (layout.isWide) R.layout.widget_row else R.layout.widget_row_stacked)
        views.setImageViewBitmap(R.id.widget_logo, CoinLogos.getOrLetter(context, coin))
        views.setTextViewText(R.id.widget_symbol, row.symbol)
        views.setTextSize(R.id.widget_symbol, AppConfig.Widget.PRICE_TEXT_DP * layout.textScale)
        views.setTextViewText(R.id.widget_price, row.price)
        views.setTextSize(R.id.widget_price, layout.priceTextSizeDp(row.price, isAlone = onlyBitcoin))
        // One view per direction, each with its color from the resources.
        val change = if (row.isRising) R.id.widget_rising else R.id.widget_falling
        views.setViewVisibility(R.id.widget_rising, View.GONE)
        views.setViewVisibility(R.id.widget_falling, View.GONE)
        views.setViewVisibility(change, View.VISIBLE)
        views.setTextViewText(change, "${if (row.isRising) "▲" else "▼"} ${row.change}")
        views.setContentDescription(change, row.change)
        views.setTextSize(change, AppConfig.Widget.CHANGE_TEXT_DP * layout.textScale)
        return views
    }

    private fun RemoteViews.setTextSize(view: Int, sizeDp: Float) =
        setTextViewTextSize(view, TypedValue.COMPLEX_UNIT_DIP, sizeDp)
}
