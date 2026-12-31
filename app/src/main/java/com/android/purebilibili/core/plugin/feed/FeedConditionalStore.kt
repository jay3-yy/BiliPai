package com.android.purebilibili.core.plugin.feed

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

internal const val AUTO_FEED_REFRESH_INTERVAL_MS = 10 * 60 * 1000L
internal const val EMPTY_SOURCE_RETRY_INTERVAL_MS = 60 * 1000L
internal const val FAILED_SOURCE_RETRY_INTERVAL_MS = 5 * 60 * 1000L

@Serializable
data class FeedConditionalValidators(
    val etag: String? = null,
    val lastModified: String? = null,
    val lastFetchedAtMs: Long = 0L,
    val lastFailedAtMs: Long = 0L,
)

/**
 * 筛选本轮需要发起网络请求的订阅源：
 * - 手动刷新：请求所有启用源；若本轮手动刷新曾因离页中断并带有开始时间戳，则跳过已在本轮内拉取成功的源；
 * - 自动进入/切回：跳过近期失败处于退避冷却期的死链，仅请求从未拉过、超过冷却期，或本地缓存缺失且超过短冷却期的源。
 */
internal fun selectSourcesDueForRefresh(
    sources: List<FeedSource>,
    validators: Map<String, FeedConditionalValidators>,
    cachedItems: List<ParsedFeedItem>,
    nowMs: Long,
    manualRefresh: Boolean,
    manualRefreshStartedAtMs: Long = 0L,
    autoRefreshIntervalMs: Long = AUTO_FEED_REFRESH_INTERVAL_MS,
    emptySourceRetryIntervalMs: Long = EMPTY_SOURCE_RETRY_INTERVAL_MS,
    failedSourceRetryIntervalMs: Long = FAILED_SOURCE_RETRY_INTERVAL_MS,
): List<FeedSource> {
    if (sources.isEmpty()) return emptyList()
    if (manualRefresh) {
        if (manualRefreshStartedAtMs <= 0L) return sources
        return sources.filter { source ->
            val lastFetchedAt = validators[source.url]?.lastFetchedAtMs ?: 0L
            lastFetchedAt < manualRefreshStartedAtMs
        }
    }
    val cachedSourceIds = cachedItems.mapTo(HashSet()) { it.sourceId }
    return sources.filter { source ->
        val validator = validators[source.url]
        val lastFailedAt = validator?.lastFailedAtMs ?: 0L
        if (lastFailedAt > 0L && (nowMs - lastFailedAt).coerceAtLeast(0L) < failedSourceRetryIntervalMs) {
            return@filter false
        }
        val lastFetchedAt = validator?.lastFetchedAtMs ?: 0L
        if (lastFetchedAt <= 0L) return@filter true
        val elapsed = (nowMs - lastFetchedAt).coerceAtLeast(0L)
        if (elapsed >= autoRefreshIntervalMs) return@filter true
        source.id !in cachedSourceIds && elapsed >= emptySourceRetryIntervalMs
    }
}

/**
 * 仅对本地缓存中已有条目的源发送 ETag / Last-Modified。
 * 若某源在本地缓存中已无任何条目，跳过条件头以强制 200 恢复文章，避免 304 + 空缓存导致文章永久缺失。
 */
internal fun resolveEffectiveFeedValidators(
    sources: List<FeedSource>,
    validators: Map<String, FeedConditionalValidators>,
    cachedItems: List<ParsedFeedItem>,
): Map<String, FeedConditionalValidators> {
    if (validators.isEmpty() || sources.isEmpty()) return emptyMap()
    val cachedSourceIds = cachedItems.mapTo(HashSet()) { it.sourceId }
    return buildMap {
        sources.forEach { source ->
            if (source.id in cachedSourceIds) {
                validators[source.url]?.let { put(source.url, it) }
            }
        }
    }
}

/** Per-URL HTTP validators (ETag / Last-Modified) that let feed refreshes take the 304 fast path. */
object FeedConditionalStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    suspend fun load(context: Context): Map<String, FeedConditionalValidators> = lockedIo { read(context) }

    suspend fun update(context: Context, entries: Map<String, FeedConditionalValidators>) = lockedIo {
        if (entries.isEmpty()) return@lockedIo
        write(context, read(context) + entries)
    }

    suspend fun clear(context: Context, urls: Set<String>) = lockedIo {
        if (urls.isEmpty()) return@lockedIo
        write(context, read(context) - urls)
    }

    private suspend fun <T> lockedIo(block: () -> T): T {
        mutex.lock()
        try {
            return withContext(Dispatchers.IO) { block() }
        } finally {
            mutex.unlock()
        }
    }

    private fun read(context: Context): Map<String, FeedConditionalValidators> {
        val file = file(context)
        if (!file.baseFile.exists()) return emptyMap()
        return runCatching {
            file.openRead().bufferedReader().use { json.decodeFromString<Map<String, FeedConditionalValidators>>(it.readText()) }
        }.getOrDefault(emptyMap())
    }

    private fun write(context: Context, data: Map<String, FeedConditionalValidators>) {
        val file = file(context)
        file.baseFile.parentFile?.mkdirs()
        val stream = file.startWrite()
        try {
            stream.writer(Charsets.UTF_8).apply { write(json.encodeToString(data)); flush() }
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    private fun file(context: Context): AtomicFile =
        AtomicFile(File(context.filesDir, "plugin/feed_validators.json"))
}
