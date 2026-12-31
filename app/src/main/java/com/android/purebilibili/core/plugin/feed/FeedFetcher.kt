package com.android.purebilibili.core.plugin.feed

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

private const val FEED_BODY_LIMIT_BYTES = 2 * 1024 * 1024
private const val FEED_REQUEST_TIMEOUT_MS = 10_000L
private const val FEED_PER_HOST_CONCURRENCY = 2
private const val FEED_MAX_ITEMS_PER_SOURCE = 30
private const val FEED_MAX_ITEM_HTML_CHARS = 40_000
private const val FEED_SNAPSHOT_PUBLISH_INTERVAL_MS = 220L
private const val ARTICLE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
private val htmlMetaCharsetRegex = Regex(
    """<meta[^>]+charset\s*=\s*["']?\s*([A-Za-z0-9._-]+)""",
    RegexOption.IGNORE_CASE,
)

internal fun decodeHtmlBytes(bytes: ByteArray, headerCharset: Charset?): String {
    val charset = headerCharset ?: detectHtmlMetaCharset(bytes) ?: Charsets.UTF_8
    return String(bytes, charset).removePrefix("\uFEFF")
}

private fun detectHtmlMetaCharset(bytes: ByteArray): Charset? {
    if (bytes.isEmpty()) return null
    val head = String(bytes, 0, minOf(bytes.size, 4096), Charsets.ISO_8859_1)
    val declared = htmlMetaCharsetRegex.find(head)?.groupValues?.getOrNull(1)?.trim() ?: return null
    return runCatching { Charset.forName(declared) }.getOrNull()
}

internal class NativeArticleRedirect(val targetUrl: String) : java.io.IOException(localizedString(R.string.w17_art_use_native_bili, "此链接应由 B 站原生页面打开"))
internal class ArticleHttpFailure(val statusCode: Int) : java.io.IOException(localizedString(R.string.w17_art_http_err_fmt, "原文请求失败 $statusCode", statusCode))
internal class ArticleContentUnavailable(val userMessage: String) : java.io.IOException(userMessage)
internal class InteractiveWebPageUnavailable(val finalUrl: String, val pageTitle: String) : java.io.IOException("Interactive web page")

suspend fun fetchArticleHtml(url: String): Result<String> = fetchReadableArticle(url).map { it.html }

suspend fun fetchReadableArticle(url: String): Result<ReadableArticle> = withContext(Dispatchers.IO) {
    val call = if (isHttpFeedUrl(url)) {
        // 使用通用移动端浏览器标识，避免站点拒绝 OkHttp 默认 UA 或自定义阅读器标识。
        publicContentHttpClient.newCall(
            Request.Builder()
                .url(url.trim())
                .header("User-Agent", ARTICLE_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()
        )
    } else null
    if (call == null) return@withContext Result.failure(IllegalArgumentException(localizedString(R.string.w17_art_bad_url, "原文地址无效")))
    runCatching {
        // Keep cancellation attached until the body has been read and parsed, so
        // leaving the article interrupts both waiting for headers and reading data.
        suspendCancellableCoroutine<ReadableArticle> { continuation ->
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, error: java.io.IOException) {
                    continuation.resumeWith(Result.failure(error))
                }

                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    val result = runCatching {
                        response.use {
                            val finalUrl = sanitizePublicContentUrl(response.request.url)
                            if (com.android.purebilibili.core.util.isBilibiliWebHost(finalUrl.host)) {
                                throw NativeArticleRedirect(finalUrl.toString())
                            }
                            if (!response.isSuccessful) throw ArticleHttpFailure(response.code)
                            val mediaType = response.body.contentType()
                            if (mediaType != null && mediaType.subtype != "html" && mediaType.subtype != "xhtml+xml") {
                                throw ArticleContentUnavailable(localizedString(R.string.w17_art_not_webpage, "此链接不是可阅读的网页"))
                            }
                            val stream = response.body.byteStream()
                            val buffer = ByteArray(8 * 1024)
                            val output = ByteArrayOutputStream()
                            while (continuation.isActive) {
                                val read = stream.read(buffer)
                                if (read < 0) break
                                if (output.size() + read > FEED_BODY_LIMIT_BYTES) {
                                    throw ArticleContentUnavailable(localizedString(R.string.w17_art_too_large, "原文内容超过 2MB"))
                                }
                                output.write(buffer, 0, read)
                            }
                            if (!continuation.isActive) throw kotlinx.coroutines.CancellationException()
                            val page = decodeHtmlBytes(
                                bytes = output.toByteArray(),
                                headerCharset = response.body.contentType()?.charset(),
                            )
                            extractReadableArticle(page, finalUrl.toString())
                                ?: detectClientRenderedSpaTitle(page)?.let { spaTitle ->
                                    throw InteractiveWebPageUnavailable(finalUrl.toString(), spaTitle)
                                }
                                ?: throw ArticleContentUnavailable(localizedString(R.string.w17_art_extract_fail, "暂时无法提取原文正文"))
                        }
                    }
                    continuation.resumeWith(result)
                }
            })
        }
    }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
}

sealed interface FeedFetchOutcome {
    data class Modified(
        val xml: String,
        val etag: String? = null,
        val lastModified: String? = null,
    ) : FeedFetchOutcome

    data object NotModified : FeedFetchOutcome
}

suspend fun fetchFeedXml(url: String): Result<String> =
    fetchFeedXmlConditional(url).map { outcome ->
        when (outcome) {
            is FeedFetchOutcome.Modified -> outcome.xml
            FeedFetchOutcome.NotModified -> error(localizedString(R.string.w17_feed_not_modified, "订阅内容未变化"))
        }
    }

suspend fun fetchFeedXmlConditional(
    url: String,
    etag: String? = null,
    lastModified: String? = null,
): Result<FeedFetchOutcome> = withContext(Dispatchers.IO) {
    if (!isHttpFeedUrl(url)) {
        return@withContext Result.failure(IllegalArgumentException(localizedString(R.string.w17_feed_http_only, "只接受 http 或 https 订阅地址")))
    }
    val request = Request.Builder()
        .url(url.trim())
        .header("User-Agent", "BiliPai Feed")
        .header("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9, */*;q=0.8")
        .apply {
            etag?.takeIf { it.isNotBlank() }?.let { header("If-None-Match", it) }
            lastModified?.takeIf { it.isNotBlank() }?.let { header("If-Modified-Since", it) }
        }
        .build()
    val call = publicContentHttpClient.newCall(request)
    coroutineContext[Job]?.invokeOnCompletion { call.cancel() }
    try {
        withTimeout(FEED_REQUEST_TIMEOUT_MS) {
            runCatching {
                call.execute().use { response ->
                    if (response.code == 304) return@use FeedFetchOutcome.NotModified
                    if (!response.isSuccessful) error(localizedString(R.string.w17_feed_http_err_fmt, "订阅请求失败 ${response.code}", response.code))
                    val stream = response.body.byteStream()
                    val buffer = ByteArray(8 * 1024)
                    val output = ByteArrayOutputStream()
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        if (output.size() + read > FEED_BODY_LIMIT_BYTES) error(localizedString(R.string.w17_feed_too_large, "订阅内容超过 2MB"))
                        output.write(buffer, 0, read)
                    }
                    val bytes = output.toByteArray()
                    val declaration = bytes.copyOfRange(0, minOf(bytes.size, 256)).toString(Charsets.ISO_8859_1)
                    val declaredCharset = Regex("""encoding\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                        .find(declaration)?.groupValues?.getOrNull(1)
                        ?.let { runCatching { Charset.forName(it) }.getOrNull() }
                    val charset = response.body.contentType()?.charset() ?: declaredCharset ?: Charsets.UTF_8
                    FeedFetchOutcome.Modified(
                        xml = String(bytes, charset).removePrefix("\uFEFF"),
                        etag = response.header("ETag"),
                        lastModified = response.header("Last-Modified"),
                    )
                }
            }.onFailure { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                if (!coroutineContext.isActive) throw kotlinx.coroutines.CancellationException("Feed fetch cancelled", error)
            }
        }
    } catch (_: TimeoutCancellationException) {
        call.cancel()
        Result.failure(IllegalStateException(localizedString(R.string.w17_conn_timeout, "连接超时")))
    }
}

internal fun friendlyFeedError(sourceTitle: String, error: Throwable): String {
    val raw = error.message.orEmpty()
    val reason = when {
        raw.contains("超时") || raw.contains(localizedString(R.string.w17_conn_timeout, "连接超时")) || raw.contains("timeout", ignoreCase = true) -> localizedString(R.string.w17_conn_timeout, "连接超时")
        raw.contains("订阅请求失败") -> localizedString(R.string.w17_req_fail_detail_fmt, "请求失败 ${raw.substringAfter("订阅请求失败").trim()}", raw.substringAfter("订阅请求失败").trim())
        raw.contains(localizedString(R.string.w17_feed_req_fail_prefix, "订阅请求失败")) -> localizedString(R.string.w17_req_fail_detail_fmt, "请求失败", raw.substringAfter(localizedString(R.string.w17_feed_req_fail_prefix, "订阅请求失败")).trim())
        raw.contains("failed to connect", ignoreCase = true) ||
            raw.contains("unable to resolve", ignoreCase = true) -> localizedString(R.string.w17_cannot_reach, "连不上")
        raw.isBlank() -> localizedString(R.string.w11_load_failed, "加载失败")
        else -> localizedString(R.string.w17_temp_unavail, "暂时打不开")
    }
    return "$sourceTitle：$reason"
}

internal fun resolveFeedFetchConcurrency(sourceCount: Int): Int = when {
    sourceCount <= 0 -> 1
    sourceCount <= 4 -> sourceCount
    sourceCount <= 15 -> 8
    sourceCount <= 47 -> 12
    else -> 16
}

/**
 * 按域名轮询交错排布订阅源，避免同域名源（例如多个 RSSHub 订阅）连续扎堆阻塞队列。
 */
internal fun interleaveFeedSourcesByHost(sources: List<FeedSource>): List<FeedSource> {
    if (sources.size <= 2) return sources
    val queues = LinkedHashMap<String, ArrayDeque<FeedSource>>()
    sources.forEach { source ->
        val host = feedSourceHostKey(source.url)
        queues.getOrPut(host) { ArrayDeque() }.addLast(source)
    }
    if (queues.size <= 1) return sources
    val result = ArrayList<FeedSource>(sources.size)
    while (result.size < sources.size) {
        val iterator = queues.values.iterator()
        while (iterator.hasNext()) {
            val queue = iterator.next()
            val next = queue.removeFirstOrNull()
            if (next != null) {
                result.add(next)
            }
            if (queue.isEmpty()) {
                iterator.remove()
            }
        }
    }
    return result
}

private fun feedSourceHostKey(url: String): String =
    runCatching { java.net.URI(url.trim()).host?.lowercase() }.getOrNull().orEmpty().ifBlank { url }

private fun compactParsedSourceItems(items: List<ParsedFeedItem>): List<ParsedFeedItem> {
    if (items.isEmpty()) return emptyList()
    val sorted = if (items.size > FEED_MAX_ITEMS_PER_SOURCE) {
        items.sortedWith(
            compareBy<ParsedFeedItem> { it.publishedEpochSec == null }
                .thenByDescending { it.publishedEpochSec ?: 0L },
        ).take(FEED_MAX_ITEMS_PER_SOURCE)
    } else {
        items
    }
    return sorted.map { item ->
        if (item.htmlContent.length > FEED_MAX_ITEM_HTML_CHARS) {
            item.copy(htmlContent = item.summary)
        } else {
            item
        }
    }
}

suspend fun loadFeedSources(
    sources: List<FeedSource>,
    validators: Map<String, FeedConditionalValidators> = emptyMap(),
    nowMs: () -> Long = System::currentTimeMillis,
    onUpdate: (FeedLoadSnapshot) -> Unit = {},
): FeedLoadSnapshot = supervisorScope {
    if (sources.isEmpty()) {
        return@supervisorScope FeedLoadSnapshot(
            items = emptyList(),
            errors = emptyList(),
            validators = emptyMap(),
            completedSources = 0,
            totalSources = 0,
            sourceErrors = emptyList(),
            itemsChanged = false,
        )
    }
    val orderedSources = interleaveFeedSourcesByHost(sources)
    val items = mutableListOf<ParsedFeedItem>()
    val errors = mutableListOf<String>()
    val sourceErrors = mutableListOf<FeedSourceError>()
    val updatedValidators = mutableMapOf<String, FeedConditionalValidators>()
    var completedSources = 0
    var hasUnpublishedItemChanges = false
    var lastPublishAtMs = 0L
    val cachedSortedItems = AtomicReference<List<ParsedFeedItem>>(emptyList())

    fun buildSnapshot(
        rawItemsCopy: List<ParsedFeedItem>?,
        errorsCopy: List<String>,
        sourceErrorsCopy: List<FeedSourceError>,
        validatorsCopy: Map<String, FeedConditionalValidators>,
        completed: Int,
        itemsChanged: Boolean,
    ): FeedLoadSnapshot {
        val sorted = if (rawItemsCopy != null) {
            rawItemsCopy.sortedWith(
                compareBy<ParsedFeedItem> { it.publishedEpochSec == null }
                    .thenByDescending { it.publishedEpochSec ?: 0L },
            ).also { cachedSortedItems.set(it) }
        } else {
            cachedSortedItems.get()
        }
        return FeedLoadSnapshot(
            items = sorted,
            errors = errorsCopy,
            validators = validatorsCopy,
            completedSources = completed,
            totalSources = sources.size,
            sourceErrors = sourceErrorsCopy,
            itemsChanged = itemsChanged,
        )
    }

    val globalGate = Semaphore(resolveFeedFetchConcurrency(orderedSources.size))
    val hostGates = ConcurrentHashMap<String, Semaphore>()
    orderedSources.map { source ->
        async(Dispatchers.IO) {
            val saved = validators[source.url]
            val hostGate = hostGates.computeIfAbsent(feedSourceHostKey(source.url)) {
                Semaphore(FEED_PER_HOST_CONCURRENCY)
            }
            // 先获取单域名许可再进入总并发池，防止同域名源扎堆占满全局并发槽导致其他域名饥饿。
            val outcome = hostGate.withPermit {
                globalGate.withPermit {
                    fetchFeedXmlConditional(source.url, saved?.etag, saved?.lastModified).mapCatching { result ->
                        when (result) {
                            FeedFetchOutcome.NotModified -> null
                            is FeedFetchOutcome.Modified -> {
                                val parsed = parseFeedDocument(result.xml, source.id, source.title, source.url)
                                compactParsedSourceItems(parsed.items) to
                                    FeedConditionalValidators(result.etag, result.lastModified)
                            }
                        }
                    }
                }
            }
            var rawItemsForSort: List<ParsedFeedItem>? = null
            var errorsCopy: List<String> = emptyList()
            var sourceErrorsCopy: List<FeedSourceError> = emptyList()
            var validatorsCopy: Map<String, FeedConditionalValidators> = emptyMap()
            var completedSnapshot = 0
            var itemsChangedForPublish = false
            var shouldPublish = false

            synchronized(items) {
                completedSources += 1
                outcome
                    .onSuccess { parsed ->
                        val fetchedAt = nowMs()
                        if (parsed == null) {
                            // 304：内容未变，沿用旧校验器并刷新最近拉取时间，条目继续走本地缓存
                            updatedValidators[source.url] = (saved ?: FeedConditionalValidators())
                                .copy(lastFetchedAtMs = fetchedAt, lastFailedAtMs = 0L)
                        } else {
                            if (parsed.first.isNotEmpty()) {
                                items += parsed.first
                                hasUnpublishedItemChanges = true
                            }
                            updatedValidators[source.url] = parsed.second
                                .copy(lastFetchedAtMs = fetchedAt, lastFailedAtMs = 0L)
                        }
                    }
                    .onFailure { error ->
                        val friendly = friendlyFeedError(source.title, error)
                        errors += friendly
                        sourceErrors += FeedSourceError(
                            sourceId = source.id,
                            sourceTitle = source.title,
                            message = friendly,
                        )
                        updatedValidators[source.url] = (saved ?: FeedConditionalValidators())
                            .copy(lastFailedAtMs = nowMs())
                    }
                val now = nowMs()
                val isFinal = completedSources == orderedSources.size
                if (isFinal || lastPublishAtMs == 0L || now - lastPublishAtMs >= FEED_SNAPSHOT_PUBLISH_INTERVAL_MS) {
                    shouldPublish = true
                    lastPublishAtMs = now
                    completedSnapshot = completedSources
                    errorsCopy = errors.toList()
                    sourceErrorsCopy = sourceErrors.toList()
                    validatorsCopy = updatedValidators.toMap()
                    if (hasUnpublishedItemChanges) {
                        rawItemsForSort = items.toList()
                        itemsChangedForPublish = true
                        hasUnpublishedItemChanges = false
                    }
                }
            }
            if (shouldPublish) {
                val snapshot = buildSnapshot(
                    rawItemsCopy = rawItemsForSort,
                    errorsCopy = errorsCopy,
                    sourceErrorsCopy = sourceErrorsCopy,
                    validatorsCopy = validatorsCopy,
                    completed = completedSnapshot,
                    itemsChanged = itemsChangedForPublish,
                )
                withContext(Dispatchers.Main.immediate) { onUpdate(snapshot) }
            }
        }
    }.awaitAll()

    val finalRawItems = synchronized(items) {
        if (hasUnpublishedItemChanges || (cachedSortedItems.get().isEmpty() && items.isNotEmpty())) {
            hasUnpublishedItemChanges = false
            items.toList()
        } else {
            null
        }
    }
    val (finalErrors, finalSourceErrors, finalValidators, finalCompleted) = synchronized(items) {
        Quadruple(errors.toList(), sourceErrors.toList(), updatedValidators.toMap(), completedSources)
    }
    withContext(Dispatchers.Default) {
        buildSnapshot(
            rawItemsCopy = finalRawItems,
            errorsCopy = finalErrors,
            sourceErrorsCopy = finalSourceErrors,
            validatorsCopy = finalValidators,
            completed = finalCompleted,
            itemsChanged = finalRawItems != null,
        )
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
