package com.android.purebilibili.core.plugin.feed

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import net.dankito.readability4j.Readability4J
import net.dankito.readability4j.model.ReadabilityOptions
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

private val readMoreText = Regex(
    """(查看全文|阅读全文|阅读更多|继续阅读|Read more|Continue reading).*""",
    RegexOption.IGNORE_CASE,
)
private val htmlTagRegex = Regex("<[^>]+>")
private val trailingEllipsisRegex = Regex("\\s*[.。…]{2,}\\s*$")
private val multiWhitespaceRegex = Regex("\\s+")
private val feedBodyRemoteCueRegex = Regex(
    """(查看全文|阅读全文|阅读更多|继续阅读|read more|continue reading|全文链接)""",
    RegexOption.IGNORE_CASE,
)

fun cleanFeedSummary(text: String): String {
    if (text.isBlank()) return ""
    return text
        .replace(htmlTagRegex, " ")
        .replace("\uFFFD", "")
        .replace("\uFFFC", "")
        .replace(readMoreText, "")
        .replace(trailingEllipsisRegex, "")
        .replace(multiWhitespaceRegex, " ")
        .trim()
}

fun feedBodyNeedsRemoteFetch(item: ParsedFeedItem): Boolean {
    if (!isHttpFeedUrl(item.link)) return false
    val htmlText = feedPlainText(item.htmlContent)
    val summary = cleanFeedSummary(item.summary)
    if (feedBodyRemoteCueRegex.containsMatchIn(item.htmlContent) || feedBodyRemoteCueRegex.containsMatchIn(item.summary)) return true
    if (item.htmlContent.isBlank()) return true
    if (htmlText.length >= 180 && htmlText.length > summary.length + 80) return false
    return htmlText.trimEnd().endsWith("…") || htmlText.trimEnd().endsWith("...") ||
        (htmlText.length < 120 && summary.length > htmlText.length + 80)
}

/**
 * Adapt Instant View's extract-then-render flow to the existing native RSS reader.
 * Readability4J runs locally on downloaded HTML: no remote parsing service, WebView,
 * Telegram page model, or execution of website scripts is involved.
 */
fun extractArticleBody(pageHtml: String, baseUrl: String = ""): String? =
    extractReadableArticle(pageHtml, baseUrl)?.html

data class ReadableArticle internal constructor(
    val url: String,
    val title: String,
    val author: String,
    private val content: Element,
) {
    val html: String get() = content.html()

    internal fun readingBlocks(): List<FeedBlock> = parseFeedHtml(content, url)
}

fun extractReadableArticle(pageHtml: String, baseUrl: String): ReadableArticle? {
    if (pageHtml.isBlank() || pageHtml.length > 2 * 1024 * 1024) return null
    val document = Jsoup.parse(pageHtml, baseUrl)
    if (document.getAllElements().size > 20_000) return null
    val jsonLdArticle = extractJsonLdArticleFallback(document, baseUrl)
    document.select("script, style, noscript, nav, header, footer, aside, form, " +
        "[hidden], [aria-hidden=true], [role=navigation], [role=banner], [role=contentinfo]").remove()
    document.getAllElements().filter { element ->
        val style = element.attr("style").replace(articleWhitespace, "").lowercase()
        style.contains("display:none") || style.contains("visibility:hidden") ||
            articleNoise.containsMatchIn(element.id() + " " + element.className())
    }.forEach { it.remove() }

    // Resolve before Readability: its legacy URL resolver drops explicit ports and
    // does not consistently handle ../. The result is also cached independently of the page.
    document.select("a[href]").forEach { link ->
        resolveFeedUrl(link.attr("href"), document.baseUri())?.let { link.attr("href", it) }
            ?: link.removeAttr("href")
    }
    document.select("img").forEach { image ->
        val source = sequenceOf("data-src", "data-original", "data-lazy-src", "src")
            .map { image.attr(it) }
            .mapNotNull { resolveFeedUrl(it, document.baseUri()) }
            .firstOrNull()
            ?: image.attr("srcset").substringBefore(',').trim().substringBefore(' ')
                .let { resolveFeedUrl(it, document.baseUri()) }
        if (source != null) image.attr("src", source)
        listOf("data-src", "data-original", "data-lazy-src", "srcset").forEach { image.removeAttr(it) }
    }

    // Run against a clone; Readability mutates its DOM and the original is needed
    // for short Chinese articles and known site containers it may discard.
    val readable = runCatching {
        Readability4J(
            document.baseUri(), document.clone(),
            ReadabilityOptions(maxElemsToParse = 20_000, wordThreshold = 80),
        ).parse()
    }.getOrNull()
    val readableContent = readable?.articleContent
    // Retain known containers for short posts when Readability discards them.
    val content = if (readableContent != null && isReadableArticle(readableContent)) {
        readableContent
    } else {
        document.select(articleContainers).firstOrNull { isReadableArticle(it, minimumText = 20) }
            ?: document.body().takeIf { isReadableArticle(it, minimumText = 30, minimumParagraphs = 2) }
    } ?: return jsonLdArticle

    return ReadableArticle(
        url = baseUrl,
        title = readable?.title?.takeIf { it.isNotBlank() }
            ?: document.selectFirst("meta[property=og:title]")?.attr("content")?.takeIf { it.isNotBlank() }
            ?: document.title(),
        author = readable?.byline.orEmpty(),
        content = content,
    )
}

private val articleWhitespace = Regex("\\s+")

private val articleNoise = Regex(
    """(?:^|[\s_-])(comment(?:s)?|related|recommend(?:ations)?|sidebar|share|social|advert(?:isement)?|ads|cookie-banner)(?:$|[\s_-])""",
    RegexOption.IGNORE_CASE,
)

private const val articleContainers = ".article__main__content, .article-body, .entry-content, " +
    ".post-content, .post-body, .article-content, #js_content, .rich_media_content, " +
    ".markdown-body, [itemprop=articleBody], .story-body, .post__content, .content-body, article, main"

private fun isReadableArticle(
    element: Element,
    minimumText: Int = 40,
    minimumParagraphs: Int = 1,
): Boolean {
    val textLength = element.text().length
    if (textLength <= minimumText) return false
    val linkLength = element.select("a").sumOf { it.text().length }
    if (linkLength.toDouble() / textLength > 0.5) return false
    return element.select("p, pre, blockquote").count { it.text().isNotBlank() } >= minimumParagraphs
}

/**
 * Detects client-side SPA / interactive app shells (e.g. Vue/React/Vite `#app` / `#root`)
 * that contain no static article body and must be opened in a full browser instead of retrying.
 */
internal fun detectClientRenderedSpaTitle(pageHtml: String): String? {
    if (pageHtml.isBlank() || pageHtml.length > 2 * 1024 * 1024) return null
    val document = Jsoup.parse(pageHtml)
    val hasScript = document.selectFirst("script[src], script[type=module]") != null
    if (!hasScript) return null
    val hasSpaRoot = document.selectFirst("#app, #root, #__next, #__nuxt, [data-reactroot]") != null
    val bodyClone = document.body().clone()
    bodyClone.select("script, style, noscript, aside, [hidden], [aria-hidden=true]").remove()
    val visibleText = bodyClone.text().trim()
    if (!hasSpaRoot && visibleText.length >= 60) return null
    if (visibleText.length >= 120) return null
    return document.selectFirst("meta[property=og:title]")?.attr("content")?.trim()?.takeIf(String::isNotBlank)
        ?: document.title().trim()
}

private fun extractJsonLdArticleFallback(document: Document, baseUrl: String): ReadableArticle? {
    val scripts = document.select("script[type=application/ld+json]")
    if (scripts.isEmpty()) return null
    for (script in scripts) {
        val raw = script.data().trim()
        if (raw.isEmpty() || raw.length > 512 * 1024) continue
        val root = runCatching { Json.parseToJsonElement(raw) }.getOrNull() ?: continue
        val candidate = findJsonLdArticleObject(root) ?: continue
        val body = (candidate["articleBody"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        if (body.length < 60) continue
        val title = (candidate["headline"] as? JsonPrimitive)?.contentOrNull?.trim()
            ?.takeIf(String::isNotBlank)
            ?: (candidate["name"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotBlank)
            ?: document.selectFirst("meta[property=og:title]")?.attr("content")?.trim()?.takeIf(String::isNotBlank)
            ?: document.title().trim()
        val author = extractJsonLdAuthor(candidate["author"])
        val paragraphs = body.split(Regex("\\r?\\n+")).map(String::trim).filter(String::isNotBlank)
        if (paragraphs.isEmpty()) continue
        val articleElement = Element("article").apply {
            paragraphs.forEach { line -> appendElement("p").text(line) }
        }
        return ReadableArticle(
            url = baseUrl,
            title = title,
            author = author,
            content = articleElement,
        )
    }
    return null
}

private fun findJsonLdArticleObject(element: JsonElement): JsonObject? = when (element) {
    is JsonObject -> {
        val body = (element["articleBody"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        if (body.length >= 60) {
            element
        } else {
            (element["@graph"] as? JsonArray)?.firstNotNullOfOrNull(::findJsonLdArticleObject)
        }
    }
    is JsonArray -> element.firstNotNullOfOrNull(::findJsonLdArticleObject)
    else -> null
}

private fun extractJsonLdAuthor(element: JsonElement?): String = when (element) {
    is JsonPrimitive -> element.contentOrNull.orEmpty().trim()
    is JsonObject -> (element["name"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
    is JsonArray -> element.firstNotNullOfOrNull { item -> extractJsonLdAuthor(item).takeIf(String::isNotBlank) }.orEmpty()
    else -> ""
}
