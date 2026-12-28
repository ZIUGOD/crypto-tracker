package com.example.crypto_tracker.notification

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.chartHeights
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.util.concurrent.ConcurrentHashMap

/** Round coin logos as bitmaps, the only form a notification accepts. Kept in memory for the whole process. */
internal object CoinLogos {
    private val logos = ConcurrentHashMap<String, Bitmap>()

    /** The logo if it was already loaded, or the coin's first letter on a circle. */
    fun getOrLetter(context: Context, coin: CryptoCoin): Bitmap =
        coin.imageUrl?.let(logos::get) ?: letterBadge(context, coin.symbol.take(1))

    fun missing(coins: List<CryptoCoin>): List<CryptoCoin> =
        coins.filter { !it.imageUrl.isNullOrBlank() && !logos.containsKey(it.imageUrl) }

    /** Loads the logos of [coins] through the app's image cache. One that fails is simply not there. */
    suspend fun load(context: Context, coins: List<CryptoCoin>) {
        coroutineScope { missing(coins).map { async { loadOne(context, it.imageUrl!!) } }.awaitAll() }
    }

    private suspend fun loadOne(context: Context, url: String) {
        logos[url] = loadRound(context, url, context.resources.getDimensionPixelSize(R.dimen.notification_logo)) ?: return
    }

    /** The logo at [url], round and [size] pixels wide, or null when it cannot be had. */
    suspend fun loadRound(context: Context, url: String, size: Int): Bitmap? {
        val request = ImageRequest.Builder(context).data(url).size(size).allowHardware(false).build()
        val image = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image ?: return null
        return circle(image.toBitmap(), size)
    }

    private fun circle(source: Bitmap, size: Int): Bitmap {
        val result = createBitmap(size, size)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(source.scale(size, size), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        Canvas(result).drawCircle(size / 2f, size / 2f, size / 2f, paint)
        return result
    }

    private fun letterBadge(context: Context, letter: String): Bitmap {
        val size = context.resources.getDimensionPixelSize(R.dimen.notification_logo)
        val result = createBitmap(size, size)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.notification_badge) }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        paint.color = context.getColor(R.color.notification_badge_letter)
        paint.textSize = size * 0.55f
        paint.textAlign = Paint.Align.CENTER
        paint.isFakeBoldText = true
        canvas.drawText(letter, size / 2f, size / 2f - (paint.ascent() + paint.descent()) / 2, paint)
        return result
    }
}

/** The app's 24h chart as a bitmap in [color], ending at the current price. Needs a coin with history. */
internal fun trendBitmap(coin: CryptoCoin, widthPx: Int, heightPx: Int, linePx: Float, color: Int, hasDot: Boolean): Bitmap {
    val heights = chartHeights(coin.priceHistory24h + coin.currentPrice)
    val dot = linePx * 1.5f // Inset by the dot radius so nothing is cut at the edges.
    val xs = heights.indices.map { dot + (widthPx - dot * 2) * it / (heights.size - 1) }
    val ys = heights.map { dot + (heightPx - dot * 2) * (1f - it) }
    val line = Path().apply {
        moveTo(xs.first(), ys.first())
        for (i in 1 until xs.size) lineTo(xs[i], ys[i])
    }
    val fill = Path(line).apply {
        lineTo(xs.last(), heightPx.toFloat())
        lineTo(xs.first(), heightPx.toFloat())
        close()
    }
    val result = createBitmap(widthPx, heightPx)
    val canvas = Canvas(result)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val top = ColorUtils.setAlphaComponent(color, (255 * AppConfig.Design.PRICE_CHART_FILL_ALPHA).toInt())
    paint.shader = LinearGradient(0f, 0f, 0f, heightPx.toFloat(), top, ColorUtils.setAlphaComponent(color, 0), Shader.TileMode.CLAMP)
    canvas.drawPath(fill, paint)
    paint.shader = null
    paint.color = color
    if (hasDot) canvas.drawCircle(xs.last(), ys.last(), dot, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = linePx
    paint.strokeCap = Paint.Cap.ROUND
    paint.strokeJoin = Paint.Join.ROUND
    canvas.drawPath(line, paint)
    return result
}
