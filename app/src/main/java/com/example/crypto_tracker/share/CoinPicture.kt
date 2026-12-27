package com.example.crypto_tracker.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.formatChange
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.format.roundedChange
import com.example.crypto_tracker.notification.trendBitmap
import java.util.Locale

private const val MARGIN = 72f
private const val LOGO_SIZE = 136
private const val PRICE_TEXT = 132f

/**
 * The picture of [coin] sent to others: name, price, 24h change and chart, with the moment of the price, since it will
 * be seen later. [context] is in the language of the app.
 */
internal fun coinPicture(context: Context, coin: CryptoCoin, logo: Bitmap?, priceTime: String, locale: Locale): Bitmap {
    val hasChart = coin.priceHistory24h.isNotEmpty()
    val width = AppConfig.Share.WIDTH_PX
    val height = if (hasChart) AppConfig.Share.HEIGHT_PX else AppConfig.Share.HEIGHT_WITHOUT_CHART_PX
    val room = width - MARGIN * 2
    val text = context.getColor(R.color.share_text)
    val secondary = context.getColor(R.color.share_text_secondary)
    val rises = roundedChange(coin.priceChangePercentage24h) >= 0
    val trend = context.getColor(if (rises) R.color.share_rising else R.color.share_falling)

    val picture = createBitmap(width, height)
    val canvas = Canvas(picture)
    canvas.drawColor(context.getColor(R.color.share_background))

    var x = MARGIN
    if (logo != null) {
        // Many logos are black on a transparent background.
        val backing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.share_logo_backing) }
        canvas.drawCircle(x + LOGO_SIZE / 2f, MARGIN + LOGO_SIZE / 2f, LOGO_SIZE / 2f, backing)
        canvas.drawBitmap(logo, null, android.graphics.RectF(x, MARGIN, x + LOGO_SIZE, MARGIN + LOGO_SIZE), Paint(Paint.FILTER_BITMAP_FLAG))
        x += LOGO_SIZE + 36
    }
    canvas.fitted(coin.name, x, MARGIN + 62, width - MARGIN - x, paint(64f, text, bold = true))
    canvas.fitted(coin.symbol, x, MARGIN + 122, width - MARGIN - x, paint(44f, secondary))

    canvas.fitted(formatSmartPrice(coin.currentPrice, coin.currency, locale), MARGIN, 366f, room, paint(PRICE_TEXT, text, bold = true))
    // An old price has no change of its own to tell.
    if (coin.priceAtMillis == null) {
        val change = "${if (rises) "▲" else "▼"} ${formatChange(coin.priceChangePercentage24h, locale)}"
        canvas.fitted(context.getString(R.string.share_change, change), MARGIN, 446f, room, paint(54f, trend, bold = true))
    }
    if (hasChart) {
        val chart = trendBitmap(coin, room.toInt(), 400, 8f, trend, hasDot = true)
        canvas.drawBitmap(chart, MARGIN, 500f, null)
    }

    val bottom = height - MARGIN
    canvas.fitted(context.getString(R.string.app_name), MARGIN, bottom - 46, room, paint(40f, text, bold = true))
    canvas.fitted("$priceTime · ${context.getString(R.string.powered_by_coingecko)}", MARGIN, bottom, room, paint(32f, secondary))
    return picture
}

private fun paint(size: Float, textColor: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = textColor
    textSize = size
    typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
}

/** Writes [text] with its base at [y], smaller when it would not fit in [room]. */
private fun Canvas.fitted(text: String, x: Float, y: Float, room: Float, paint: Paint) {
    val width = paint.measureText(text)
    if (width > room) paint.textSize *= room / width
    drawText(text, x, y, paint)
}
