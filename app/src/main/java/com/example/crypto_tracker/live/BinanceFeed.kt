package com.example.crypto_tracker.live

import com.example.crypto_tracker.config.AppConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

/** Live prices from Binance's public market stream (no account or key). Connected only while [follow] runs. */
internal class BinanceFeed(
    private val sockets: WebSocket.Factory = defaultClient(),
    private val now: () -> Long = System::currentTimeMillis,
    private val jitter: () -> Double = Random::nextDouble
) {
    private val _market = MutableStateFlow(LiveMarket())
    val market: StateFlow<LiveMarket> = _market.asStateFlow()

    /**
     * Follows [symbols] until cancelled. Connects again whenever the connection ends (Binance ends each one after 24
     * hours), waiting longer after each attempt that brought nothing.
     */
    suspend fun follow(symbols: Set<String>) {
        if (symbols.isEmpty()) return
        val url = streamUrl(symbols)
        var failures = 0
        while (true) {
            failures = if (listen(url)) 0 else failures + 1
            delay(reconnectDelayMs(failures, jitter()))
        }
    }

    /** One connection, until it ends. @return whether it brought any price. */
    private suspend fun listen(url: String): Boolean {
        val ended = CompletableDeferred<Unit>()
        val heard = AtomicBoolean(false)
        val socket = sockets.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) =
                _market.update { it.copy(connectedAtMillis = now()) }

            override fun onMessage(webSocket: WebSocket, text: String) {
                when (val message = parseStreamMessage(text, now())) {
                    is StreamMessage.Price -> {
                        heard.set(true)
                        _market.update { it.copy(tickers = it.tickers + (message.symbol to message.ticker)) }
                    }
                    StreamMessage.Closing -> ended.complete(Unit)
                    null -> Unit
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                ended.complete(Unit)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                ended.complete(Unit)
            }
        })
        try {
            ended.await()
        } finally {
            socket.cancel()
            _market.update { it.copy(connectedAtMillis = null) }
        }
        return heard.get()
    }

    private companion object {
        fun defaultClient() = OkHttpClient.Builder()
            .connectTimeout(AppConfig.Network.CONNECT_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
            // Finds out that a silent connection is dead. Silence alone proves nothing: only price changes are sent.
            .pingInterval(AppConfig.LivePrices.PING_INTERVAL_MS, TimeUnit.MILLISECONDS)
            .build()
    }
}

/** Doubles with each failure up to the limit. [jitter] (0 to 1) spreads out phones that lost the server together. */
internal fun reconnectDelayMs(failures: Int, jitter: Double): Long {
    val config = AppConfig.LivePrices
    val wait = (config.RECONNECT_MIN_MS shl failures.coerceIn(0, 10)).coerceAtMost(config.RECONNECT_MAX_MS)
    return wait / 2 + (wait / 2 * jitter).toLong()
}
