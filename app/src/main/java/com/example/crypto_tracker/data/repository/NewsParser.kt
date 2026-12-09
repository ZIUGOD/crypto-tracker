package com.example.crypto_tracker.data.repository

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.NewsArticle
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Reads an RSS 2.0 feed into [NewsArticle]s. Feeds come from outside the app, so nothing here trusts them:
 * items without a title or a web link are skipped, text is stripped of markup and only https images are kept.
 */
object NewsParser {

    /** @throws Exception when [xml] is not a well-formed feed; the caller reports the load as failed. */
    fun parse(xml: String, source: String, limit: Int = AppConfig.News.ARTICLES_PER_TOPIC): List<NewsArticle> {
        val items = documentOf(xml).getElementsByTagName("item")
        val articles = (0 until items.length)
            .mapNotNull { articleOf(items.item(it) as Element, source) }
            .distinctBy { it.url }
        // Newest first; an article whose date could not be read goes last.
        return articles.sortedByDescending { it.publishedAtMillis ?: Long.MIN_VALUE }.take(limit)
    }

    private fun documentOf(xml: String) = DocumentBuilderFactory.newInstance().apply {
        // No DTDs or external entities: a feed must not be able to make the app read files or open connections.
        // Not every parser knows every switch, so each is best effort.
        trySet("http://apache.org/xml/features/disallow-doctype-decl", true)
        trySet("http://xml.org/sax/features/external-general-entities", false)
        trySet("http://xml.org/sax/features/external-parameter-entities", false)
        isExpandEntityReferences = false
    }.newDocumentBuilder().parse(InputSource(StringReader(xml)))

    private fun DocumentBuilderFactory.trySet(feature: String, value: Boolean) {
        try {
            setFeature(feature, value)
        } catch (_: Exception) {
            // Unsupported on this parser.
        }
    }

    private fun articleOf(item: Element, source: String): NewsArticle? {
        val title = htmlToPlainText(item.childText("title")).replace('\n', ' ')
        val url = item.childText("link").trim()
        if (title.isBlank() || !(url.startsWith("https://") || url.startsWith("http://"))) return null

        val description = item.childText("description")
        return NewsArticle(
            title = title,
            summary = htmlToPlainText(description).limitedTo(AppConfig.News.SUMMARY_MAX_CHARS),
            url = url,
            source = source,
            publishedAtMillis = parseRssDate(item.childText("pubDate")),
            imageUrl = imageOf(item, description)
        )
    }

    /** Direct children only: a nested element of the same name (media credits, say) must not be picked up. */
    private fun Element.childText(name: String): String {
        var node: Node? = firstChild
        while (node != null) {
            if (node is Element && node.nodeName == name) return node.textContent.orEmpty()
            node = node.nextSibling
        }
        return ""
    }

    private fun Element.childAttribute(name: String, attribute: String): String? {
        var node: Node? = firstChild
        while (node != null) {
            if (node is Element && node.nodeName == name) return node.getAttribute(attribute).takeIf { it.isNotBlank() }
            node = node.nextSibling
        }
        return null
    }

    private val imageInDescription = Regex("""<img[^>]+src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

    private fun imageOf(item: Element, description: String): String? {
        val candidates = sequenceOf(
            item.childAttribute("media:content", "url"),
            item.childAttribute("enclosure", "url"),
            imageInDescription.find(description)?.groupValues?.get(1)
        )
        return candidates.filterNotNull().map { decodeHtmlEntities(it.trim()) }.firstOrNull { it.startsWith("https://") }
    }

    private val rssDateFormats = listOf("EEE, dd MMM yyyy HH:mm:ss Z", "dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm Z")

    /** RFC 822 dates as RSS uses them; null when the text is none of the known shapes. */
    internal fun parseRssDate(text: String): Long? {
        val value = text.trim()
        if (value.isEmpty()) return null
        return rssDateFormats.firstNotNullOfOrNull { pattern ->
            try {
                SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(value)?.time
            } catch (_: Exception) {
                null
            }
        }
    }
}

/** Cuts [this] to at most [max] characters at a word end, with an ellipsis; shorter text is left alone. */
internal fun String.limitedTo(max: Int): String {
    if (length <= max) return this
    val cut = take(max - 1)
    val atWord = cut.lastIndexOf(' ').takeIf { it > max / 2 } ?: cut.length
    return cut.take(atWord).trimEnd(' ', ',', ';', ':', '.', '-') + "…"
}

/** Markup removed, entities decoded, paragraphs kept as blank-line separated text. */
internal fun htmlToPlainText(html: String): String {
    val withBreaks = html
        .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
        .replace(Regex("(?i)<br\\s*/?>|</p\\s*>|</div\\s*>|</li\\s*>"), "\n")
        .replace(Regex("<[^>]*>"), "")
    return decodeHtmlEntities(withBreaks)
        .lines()
        .map { it.replace(Regex("[ \\t\\u00A0]+"), " ").trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n\n")
}

private val namedEntities = mapOf(
    "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
    "rsquo" to "’", "lsquo" to "‘", "rdquo" to "”", "ldquo" to "“", "ndash" to "–", "mdash" to "—", "hellip" to "…"
)

/** Decodes the entities a feed uses; `&amp;` goes last so `&amp;lt;` becomes `&lt;` and not `<`. */
internal fun decodeHtmlEntities(text: String): String {
    if ('&' !in text) return text
    val decoded = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|[a-zA-Z]+);").replace(text) { match ->
        val body = match.groupValues[1]
        when {
            body.startsWith("#x") || body.startsWith("#X") ->
                body.drop(2).toIntOrNull(16)?.let(::codePointString) ?: match.value
            body.startsWith("#") -> body.drop(1).toIntOrNull()?.let(::codePointString) ?: match.value
            body == "amp" -> match.value
            else -> namedEntities[body] ?: match.value
        }
    }
    return decoded.replace("&amp;", "&")
}

private fun codePointString(code: Int): String? =
    if (Character.isValidCodePoint(code) && code != 0) String(Character.toChars(code)) else null
