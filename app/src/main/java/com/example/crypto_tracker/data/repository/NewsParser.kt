package com.example.crypto_tracker.data.repository

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.data.model.NewsArticle
import java.net.URI
import java.time.DateTimeException
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Reads the page where Bitcoin Optech lists its newsletters. The page is used because the feed exists only in English and
 * brings the full texts. It comes from outside the app, so nothing here trusts it: items without a title or a link to
 * the same site are skipped, and text is stripped of markup.
 */
object NewsParser {
    private val link = Regex("""<a class="post-link" href="([^"]+)">(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
    private val dateFormat = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

    /** @param pageUrl Address of [html], which its links are relative to. */
    fun parse(html: String, pageUrl: String, source: String, limit: Int = AppConfig.News.ARTICLES_PER_TOPIC): List<NewsArticle> =
        html.split("<span class=\"post-meta\">").drop(1)
            .mapNotNull { articleOf(it, URI(pageUrl), source) }
            .distinctBy { it.url }
            // Newest first; an article whose date could not be read goes last.
            .sortedByDescending { it.publishedAtMillis ?: Long.MIN_VALUE }
            .let { articles ->
                val oldest = (articles.firstOrNull()?.publishedAtMillis ?: 0L) - TimeUnit.DAYS.toMillis(AppConfig.News.MAX_GAP_DAYS)
                articles.filter { it.publishedAtMillis == null || it.publishedAtMillis >= oldest }
            }
            .take(limit)

    private fun articleOf(item: String, page: URI, source: String): NewsArticle? {
        val (href, titleHtml) = link.find(item)?.destructured ?: return null
        val title = textOf(titleHtml)
        val url = try {
            page.resolve(decodeHtmlEntities(href))
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (title.isEmpty() || url.scheme != "https" || url.host != page.host) return null
        return NewsArticle(
            title = title,
            summary = textOf(item.substringAfter("</h3>", "").substringBefore("</li>")).limitedTo(AppConfig.News.SUMMARY_MAX_CHARS),
            url = url.toString(),
            source = source,
            publishedAtMillis = dateOf(item.substringBefore("</span>").trim())
        )
    }

    /** Lines are broken anywhere in the page, so a break means nothing. */
    private fun textOf(html: String) = htmlToPlainText(html.replace('\n', ' '))

    /** Only the day is known: its noon keeps it the same day almost everywhere. */
    private fun dateOf(text: String): Long? = try {
        LocalDate.parse(text, dateFormat).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    } catch (_: DateTimeException) {
        null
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
