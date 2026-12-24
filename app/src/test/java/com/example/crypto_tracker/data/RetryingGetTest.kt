package com.example.crypto_tracker.data

import com.example.crypto_tracker.data.repository.HttpGet
import com.example.crypto_tracker.data.repository.HttpStatusException
import com.example.crypto_tracker.data.repository.RetryingGet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class RetryingGetTest {

    private var calls = 0

    private fun failing(times: Int, error: IOException) = RetryingGet(HttpGet { if (calls++ < times) throw error else "ok" }, retries = 2)

    @Test
    fun aDroppedConnectionIsTriedAgain() {
        assertEquals("ok", failing(2, SocketException("Connection reset")).get("url"))
        assertEquals(3, calls)
    }

    @Test
    fun itGivesUpAfterTheLastRetry() {
        assertThrows(SocketException::class.java) { failing(9, SocketException("Connection reset")).get("url") }
        assertEquals(3, calls)
    }

    @Test
    fun anAnswerATimeoutOrNoNetworkIsFinal() {
        for (error in listOf(HttpStatusException(429, null), SocketTimeoutException(), UnknownHostException())) {
            calls = 0
            assertThrows(error.javaClass) { failing(9, error).get("url") }
            assertEquals(1, calls)
        }
    }
}
