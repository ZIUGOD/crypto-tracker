package com.example.crypto_tracker.data

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.repository.NewsParser
import com.example.crypto_tracker.data.repository.decodeHtmlEntities
import com.example.crypto_tracker.data.repository.htmlToPlainText
import com.example.crypto_tracker.data.repository.limitedTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class NewsParserTest {
    private val page = "https://bitcoinops.org/pt/newsletters/"

    /** As the page of Bitcoin Optech has it. */
    private fun item(title: String = "A title", link: String = "/pt/newsletters/2026/12/11/", summary: String = "<p>Lead.</p>", date: String = "Dec 11, 2026") =
        "<li><span class=\"post-meta\">$date</span>\n    <h3>\n      <a class=\"post-link\" href=\"$link\">\n        $title\n      </a>\n    </h3>$summary\n</li>"

    private fun list(vararg items: String) = "<html><head><title>Newsletters</title></head><body><ul class=\"post-list\">${items.joinToString("")}</ul><footer><p>x</p></footer></body></html>"

    private fun parse(html: String, limit: Int = 5) = NewsParser.parse(html, page, "Source", limit)

    @Test
    fun readsTheFieldsAndJoinsBrokenLines() {
        val article = parse(list(item(title = "Newsletter #435", summary = "<p>A newsletter desta\nsemana resume <em>um</em> projeto.</p>"))).single()

        assertEquals("Newsletter #435", article.title)
        assertEquals("A newsletter desta semana resume um projeto.", article.summary)
        assertEquals("https://bitcoinops.org/pt/newsletters/2026/12/11/", article.url)
        assertEquals("Source", article.source)
        assertEquals(Instant.parse("2026-12-11T12:00:00Z").toEpochMilli(), article.publishedAtMillis)
        assertNull(article.imageUrl)
    }

    @Test
    fun aSummaryWithoutAParagraphIsRead() {
        assertEquals("Lead.", parse(list(item(summary = "Lead."))).single().summary)
        assertEquals("", parse(list(item(summary = ""))).single().summary)
    }

    @Test
    fun keepsTheNewestFirstAndOnlyTheLimit_withUndatedOnesLast() {
        val html = list(
            item("undated", "/1", date = "soon"), item("old", "/2", date = "Dec 4, 2026"),
            item("new", "/3", date = "Dec 18, 2026"), item("mid", "/4", date = "Dec 11, 2026")
        )

        assertEquals(listOf("new", "mid"), parse(html, limit = 2).map { it.title })
        assertEquals("undated", parse(html).last().title)
    }

    @Test
    fun whatIsMuchOlderThanTheNewestIsLeftOut() {
        val html = list(item("new", "/1", date = "Dec 4, 2026"), item("old", "/2", date = "Jun 6, 2025"))

        assertEquals(listOf("new"), parse(html).map { it.title })
        assertEquals(listOf("old"), parse(list(item("old", "/2", date = "Jun 6, 2025"))).map { it.title })
    }

    @Test
    fun badItemsAndLinksToOtherSitesAreSkipped() {
        val html = list(
            item("", "/1"), item("script", "javascript:alert(1)"), item("file", "file:///etc/passwd"), item("other", "https://e.com/x"),
            item("other", "//e.com/x"), item("plain", "http://bitcoinops.org/x"), item("broken", "/a b"), item("good", "/ok"), item("again", "/ok")
        )

        assertEquals(listOf("good"), parse(html).map { it.title })
    }

    @Test
    fun markupAndScriptsNeverReachTheText() {
        val article = parse(list(item("<b>Bold</b> &amp; <i>bright</i>", summary = "<p>One</p><script>alert(1)</script><p>Two &lt;3</p>"))).single()

        assertEquals("Bold & bright", article.title)
        assertEquals("One\n\nTwo <3", article.summary)
    }

    @Test
    fun aLongLeadEndsInAnEllipsisAtAWordBoundary() {
        val summary = parse(list(item(summary = "word ".repeat(400)))).single().summary

        assertTrue(summary.length <= AppConfig.News.SUMMARY_MAX_CHARS)
        assertTrue(summary.endsWith("…"))
        assertFalse(summary.dropLast(1).endsWith("wor"))
    }

    @Test
    fun anythingElseHasNoArticles() {
        listOf("", "not html", "<html><body>Blocked</body></html>", "<span class=\"post-meta\">", list()).forEach { assertTrue(it, parse(it).isEmpty()) }
    }

    @Test
    fun entitiesAreDecodedOnceOnly() {
        assertEquals("Fish & Chips", decodeHtmlEntities("Fish &amp; Chips"))
        assertEquals("&lt;", decodeHtmlEntities("&amp;lt;"))
        assertEquals("’ — …", decodeHtmlEntities("&#8217; &mdash; &#x2026;"))
        assertEquals("&unknown; &#99999999999;", decodeHtmlEntities("&unknown; &#99999999999;"))
        assertEquals("plain", decodeHtmlEntities("plain"))
    }

    @Test
    fun plainTextKeepsParagraphsAndDropsTheRest() {
        assertEquals("a\n\nb", htmlToPlainText("<p>a</p>\n<p>  b  </p>"))
        assertEquals("a\n\nb", htmlToPlainText("a<br>b"))
        assertEquals("", htmlToPlainText("<p> </p>"))
    }

    @Test
    fun limitedTextIsLeftAloneWhenShortEnough() {
        assertEquals("short", "short".limitedTo(10))
        assertEquals("exactly10!", "exactly10!".limitedTo(10))
        val cut = "alpha beta gamma delta".limitedTo(14)
        assertTrue(cut, cut.endsWith("…") && cut.length <= 14)
    }

    @Test
    fun aHugePageStillParses() {
        assertEquals(5, parse(list(*Array(2_000) { item("t$it", "/$it") })).size)
    }
}
