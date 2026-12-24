package com.example.crypto_tracker.data.repository

import com.example.crypto_tracker.config.AppConfig
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketException
import java.net.URL
import javax.net.ssl.SSLException

/** Minimal HTTP GET so the repository can be tested without a network. */
fun interface HttpGet {
    /** @throws IOException on connection problems; [HttpStatusException] on any non-200 response. */
    fun get(url: String): String
}

/** A non-200 answer. [retryAfterMs] is the server's `Retry-After` hint, when it sent one. */
class HttpStatusException(val code: Int, val retryAfterMs: Long?) : IOException("HTTP $code")

/** Sends the request again when the connection drops halfway. An answer, a timeout or no network is final. */
internal class RetryingGet(
    private val delegate: HttpGet,
    private val retries: Int = AppConfig.Network.DROPPED_CONNECTION_RETRIES
) : HttpGet {
    override fun get(url: String): String {
        repeat(retries) {
            try {
                return delegate.get(url)
            } catch (e: IOException) {
                if (!e.isDroppedConnection()) throw e
            }
        }
        return delegate.get(url)
    }

    private fun IOException.isDroppedConnection() = (this is SocketException && this !is ConnectException) || this is SSLException
}

object UrlConnectionGet : HttpGet {
    override fun get(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = AppConfig.Network.CONNECT_TIMEOUT_MS
            readTimeout = AppConfig.Network.READ_TIMEOUT_MS
            // JSON from the price providers, RSS from the news feed.
            setRequestProperty("Accept", "application/json, application/rss+xml;q=0.9, */*;q=0.5")
            setRequestProperty("User-Agent", "CryptoTracker-Android")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                val retryAfterSeconds = connection.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
                throw HttpStatusException(connection.responseCode, retryAfterSeconds?.let { it * 1_000 })
            }
            // Read to the end and left open, the connection serves the next request without a new handshake.
            return connection.inputStream.bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            connection.disconnect()
            throw e
        }
    }
}
