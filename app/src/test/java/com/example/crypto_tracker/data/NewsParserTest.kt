package com.example.crypto_tracker.data

import com.example.crypto_tracker.data.repository.NewsParser
import com.example.crypto_tracker.data.repository.decodeHtmlEntities
import com.example.crypto_tracker.data.repository.htmlToPlainText
import com.example.crypto_tracker.data.repository.limitedTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsParserTest {

    private fun feed(vararg items: String) = """<?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/" xmlns:content="http://purl.org/rss/1.0/modules/content/">
        <channel><title>Feed</title>${items.joinToString("")}</channel></rss>"""

    private fun item(
        title: String = "A title",
        link: String = "https://example.com/a",
        description: String = "<p>Lead.</p>",
        date: String = "Wed, 09 Dec 2026 11:05:16 +0000",
        extra: String = ""
    ) = """<item><title>$title</title><link><![CDATA[$link]]></link>
        <description><![CDATA[$description]]></description><pubDate>$date</pubDate>$extra</item>"""

    private fun parse(xml: String, limit: Int = 5) = NewsParser.parse(xml, "Source", limit)

    @Test
    fun readsTheFieldsOfAnArticle() {
        val article = parse(feed(item())).single()

        assertEquals("A title", article.title)
        assertEquals("Lead.", article.summary)
        assertEquals("https://example.com/a", article.url)
        assertEquals("Source", article.source)
        assertEquals(1_796_814_316_000L, article.publishedAtMillis)
    }

    @Test
    fun theFeedOfTheRealPublisherShapeWorks() {
        val html = """<p style="float:right; margin:0 0 10px 15px; width:240px;"><img src="https://img.example/cover.webp" alt="x" class="type:primaryImage"></p><p>Bitcoin’s realized price began falling in early November.</p>"""
        val xml = feed(
            item(
                title = "Bitcoin’s realized price fell",
                description = html,
                extra = """<media:content url="https://img.example/cover.webp" type="image/webp"><credit>Cointelegraph</credit></media:content>
                    <enclosure url="https://img.example/cover.webp" type="image/webp"/>"""
            )
        )

        val article = parse(xml).single()

        assertEquals("Bitcoin’s realized price began falling in early November.", article.summary)
        assertEquals("https://img.example/cover.webp", article.imageUrl)
    }

    @Test
    fun keepsTheNewestFirstAndOnlyTheLimit() {
        val xml = feed(
            item(title = "old", link = "https://e.com/1", date = "Mon, 07 Dec 2026 10:00:00 +0000"),
            item(title = "new", link = "https://e.com/2", date = "Wed, 09 Dec 2026 10:00:00 +0000"),
            item(title = "mid", link = "https://e.com/3", date = "Tue, 08 Dec 2026 10:00:00 +0000")
        )

        assertEquals(listOf("new", "mid"), parse(xml, limit = 2).map { it.title })
    }

    @Test
    fun anArticleWithoutADateGoesLastButIsKept() {
        val xml = feed(
            item(title = "undated", link = "https://e.com/1", date = ""),
            item(title = "dated", link = "https://e.com/2")
        )

        val articles = parse(xml)

        assertEquals(listOf("dated", "undated"), articles.map { it.title })
        assertNull(articles.last().publishedAtMillis)
    }

    @Test
    fun badItemsAreSkippedWithoutFailingTheRest() {
        val xml = feed(
            item(title = "", link = "https://e.com/1"),
            item(title = "no link", link = ""),
            item(title = "javascript link", link = "javascript:alert(1)"),
            item(title = "file link", link = "file:///etc/passwd"),
            item(title = "good", link = "https://e.com/ok")
        )

        assertEquals(listOf("good"), parse(xml).map { it.title })
    }

    @Test
    fun theSameLinkTwiceCountsOnce() {
        val xml = feed(item(title = "a", link = "https://e.com/1"), item(title = "b", link = "https://e.com/1"))

        assertEquals(1, parse(xml).size)
    }

    @Test
    fun onlyHttpsImagesAreKept() {
        val http = feed(item(extra = """<media:content url="http://img.example/a.jpg"/>"""))
        val data = feed(item(description = """<img src="data:image/png;base64,AAAA">"""))

        assertNull(parse(http).single().imageUrl)
        assertNull(parse(data).single().imageUrl)
    }

    @Test
    fun markupAndScriptsNeverReachTheText() {
        val xml = feed(item(title = "<b>Bold</b> &amp; <i>bright</i>", description = "<p>One</p><script>alert(1)</script><p>Two &lt;3</p>"))

        val article = parse(xml).single()

        assertEquals("Bold & bright", article.title)
        assertEquals("One\n\nTwo <3", article.summary)
        assertFalse(article.summary.contains("alert"))
    }

    @Test
    fun aLongLeadEndsInAnEllipsisAtAWordBoundary() {
        val long = "word ".repeat(400)

        val summary = parse(feed(item(description = long))).single().summary

        assertTrue(summary.length <= 500)
        assertTrue(summary.endsWith("…"))
        assertFalse(summary.dropLast(1).endsWith("wor"))
    }

    @Test
    fun aFeedWithoutItemsIsEmptyNotAnError() {
        assertTrue(parse(feed()).isEmpty())
    }

    @Test
    fun brokenXmlFailsLoudlyInsteadOfShowingGarbage() {
        listOf("", "not xml", "<rss><channel><item><title>x</title>", "<html><body>Blocked</body></html>").forEach {
            try {
                parse(it).also { articles -> assertTrue("'$it' gave $articles", articles.isEmpty()) }
            } catch (_: Exception) {
                // Failing is the expected answer for malformed input.
            }
        }
    }

    @Test
    fun aDoctypeWithAnExternalEntityNeverLeaksAFile() {
        val xml = """<?xml version="1.0"?><!DOCTYPE rss [<!ENTITY xxe SYSTEM "file:///etc/hostname">]>
            <rss><channel><item><title>&xxe;</title><link>https://e.com/x</link></item></channel></rss>"""

        val result = try {
            parse(xml).joinToString { it.title }
        } catch (_: Exception) {
            "rejected"
        }

        assertTrue("got '$result'", result == "rejected" || result.isBlank())
    }

    @Test
    fun datesInTheKnownShapesAreRead() {
        assertEquals(1_796_814_316_000L, NewsParser.parseRssDate("Wed, 09 Dec 2026 11:05:16 +0000"))
        assertEquals(1_796_814_316_000L, NewsParser.parseRssDate("Wed, 09 Dec 2026 12:05:16 +0100"))
        assertEquals(1_796_814_316_000L, NewsParser.parseRssDate("09 Dec 2026 11:05:16 +0000"))
        assertNull(NewsParser.parseRssDate(""))
        assertNull(NewsParser.parseRssDate("yesterday"))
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
    fun aHugeFeedStillParses() {
        val xml = feed(*Array(2_000) { item(title = "t$it", link = "https://e.com/$it") })

        assertEquals(5, parse(xml).size)
    }
}
