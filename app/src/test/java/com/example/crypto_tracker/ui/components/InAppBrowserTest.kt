package com.example.crypto_tracker.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InAppBrowserTest {

    @Test
    fun onlyWebLinksCanBeOpened() {
        assertTrue(isWebLink("https://cointelegraph.com/news/a"))
        assertTrue(isWebLink("http://example.com"))
        listOf("", "javascript:alert(1)", "file:///etc/passwd", "intent://x#Intent;end", "content://a/b", "tel:123", "HTTPS-ish").forEach {
            assertFalse("'$it'", isWebLink(it))
        }
    }
}
