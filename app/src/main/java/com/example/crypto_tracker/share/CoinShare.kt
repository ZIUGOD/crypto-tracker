package com.example.crypto_tracker.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.example.crypto_tracker.R
import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.CryptoCoin
import com.example.crypto_tracker.format.formatSmartPrice
import com.example.crypto_tracker.notification.CoinLogos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Opens Android's share sheet with a picture of [coin] and a link to the app. False when the picture could not be made.
 *
 * @param pricesAtMillis When the prices on screen came; a coin with an older price has its own time.
 */
suspend fun shareCoin(context: Context, coin: CryptoCoin, pricesAtMillis: Long, locale: Locale): Boolean {
    val picture = try {
        withContext(Dispatchers.IO) {
            val logo = withTimeoutOrNull(AppConfig.Notifications.LOGO_TIMEOUT_MS) {
                coin.imageUrl?.let { CoinLogos.loadRound(context, it, 256) }
            }
            val time = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
                .format(Date(coin.priceAtMillis ?: pricesAtMillis))
            save(context, coinPicture(context, coin, logo, time, locale), coin.id)
        }
    } catch (e: IOException) {
        Log.w("CoinShare", "The picture could not be saved", e)
        return false
    }
    val price = formatSmartPrice(coin.currentPrice, coin.currency, locale)
    val message = context.getString(R.string.share_message, coin.name, price, AppConfig.Project.STORE_PAGE_URL + context.packageName)
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, picture)
        .putExtra(Intent.EXTRA_TEXT, message)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, picture) // Shows the picture in the sheet itself.
    context.startActivity(Intent.createChooser(send, null))
    return true
}

private fun save(context: Context, picture: Bitmap, coinId: String): Uri {
    val now = System.currentTimeMillis()
    val folder = File(context.cacheDir, AppConfig.Share.FOLDER).apply { mkdirs() }
    folder.listFiles()?.filter { now - it.lastModified() > AppConfig.Share.KEEP_MS }?.forEach { it.delete() }
    // A name of its own each time: another app may still be reading the last one.
    val file = File(folder, "${coinId.filter { it.isLetterOrDigit() || it == '-' }}-$now.png")
    file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return FileProvider.getUriForFile(context, context.packageName + AppConfig.Share.AUTHORITY_SUFFIX, file)
}
