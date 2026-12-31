package com.example.crypto_tracker.notification

import com.example.crypto_tracker.posting.PRICE_REFRESH_RECEIVER
import com.example.crypto_tracker.posting.PRICE_RETURN_RECEIVER
import org.junit.Assert.assertEquals
import org.junit.Test

/** The notification calls its receivers by name, which the compiler does not check. */
class ReceiverNamesTest {
    @Test
    fun theNotificationNamesTheReceiversThatExist() {
        assertEquals(PriceRefreshReceiver::class.java.name, PRICE_REFRESH_RECEIVER)
        assertEquals(PriceReturnReceiver::class.java.name, PRICE_RETURN_RECEIVER)
    }
}
