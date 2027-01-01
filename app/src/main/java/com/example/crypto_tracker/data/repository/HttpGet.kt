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

/** An answer and the tag to ask later whether it is still the current one. */
class TaggedAnswer(val body: String, val etag: String?)

/** A GET that brings nothing when the answer did not change. */
fun interface ConditionalGet {
    /** Null when the answer tagged [etag] is still the current one. Throws like [HttpGet.get]. */
    fun get(url: String, etag: String?): TaggedAnswer?
}

/** A non-200 answer. [retryAfterMs] is the server's `Retry-After` hint, when it sent one. */
class HttpStatusException(val code: Int, val retryAfterMs: Long?) : IOException("HTTP $code")

/** Sends the request again when the connection drops halfway. An answer, a timeout or no network is final. */
internal class RetryingGet(
    private val delegate: HttpGet,
    private val retries: Int = AppConfig.Network.DROPPED_CONNECTION_RETRIES
) : HttpGet {
    override fun get(url: String): String = retryingDrops(retries) { delegate.get(url) }
}

/** The same for a [ConditionalGet]. */
internal class RetryingConditionalGet(
    private val delegate: ConditionalGet,
    private val retries: Int = AppConfig.Network.DROPPED_CONNECTION_RETRIES
) : ConditionalGet {
    override fun get(url: String, etag: String?): TaggedAnswer? = retryingDrops(retries) { delegate.get(url, etag) }
}

private inline fun <T> retryingDrops(retries: Int, request: () -> T): T {
    repeat(retries) {
        try {
            return request()
        } catch (e: IOException) {
            if (!e.isDroppedConnection()) throw e
        }
    }
    return request()
}

private fun IOException.isDroppedConnection() = (this is SocketException && this !is ConnectException) || this is SSLException

object UrlConnectionGet : HttpGet, ConditionalGet {
    override fun get(url: String): String = checkNotNull(get(url, etag = null)).body

    override fun get(url: String, etag: String?): TaggedAnswer? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = AppConfig.Network.CONNECT_TIMEOUT_MS
            readTimeout = AppConfig.Network.READ_TIMEOUT_MS
            // JSON from the price providers, RSS from the news feed.
            setRequestProperty("Accept", "application/json, application/rss+xml;q=0.9, */*;q=0.5")
            setRequestProperty("User-Agent", "CryptoTracker-Android")
            if (etag != null) setRequestProperty("If-None-Match", etag)
        }
        try {
            if (etag != null && connection.responseCode == HttpURLConnection.HTTP_NOT_MODIFIED) return null
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                val retryAfterSeconds = connection.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
                throw HttpStatusException(connection.responseCode, retryAfterSeconds?.let { it * 1_000 })
            }
            // Read to the end and left open, the connection serves the next request without a new handshake.
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return TaggedAnswer(body, connection.getHeaderField("ETag"))
        } catch (e: IOException) {
            connection.disconnect()
            throw e
        }
    }
}
