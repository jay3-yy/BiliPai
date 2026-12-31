package com.android.purebilibili.core.plugin.feed

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class FeedReadingSnapshot(
    val items: List<ParsedFeedItem> = emptyList(),
    val readKeys: List<String> = emptyList(),
    val fullBodies: Map<String, String> = emptyMap(),
    //  [回顾] key→已读时间戳(ms) 与 阅读进度(0-100)，供"今日/七天/一月"回顾与续读。
    val readTimestamps: Map<String, Long> = emptyMap(),
    val readProgress: Map<String, Int> = emptyMap(),
)

internal fun updateReadTimestamps(
    timestamps: Map<String, Long>,
    key: String,
    read: Boolean,
    atMs: Long,
): Map<String, Long> {
    val next = timestamps.filterNot { it.key == key }
    return if (read) (next + (key to atMs)).toList().sortedByDescending { it.second }.take(2_000).toMap()
    else next
}

internal fun updateReadProgress(progress: Map<String, Int>, key: String, percent: Int): Map<String, Int> {
    val clamped = percent.coerceIn(0, 100)
    val next = progress.filterNot { it.key == key }
    if (clamped <= 0) return next
    return (next + (key to clamped)).toList().takeLast(200).toMap()
}

internal fun feedItemKey(item: ParsedFeedItem): String = "${item.sourceId}\u001f${item.id}"

internal fun updateReadKeys(keys: List<String>, key: String, read: Boolean): List<String> =
    (keys.filterNot { it == key } + if (read) listOf(key) else emptyList()).takeLast(2_000)

private const val MAX_CACHED_FEED_ITEMS = 180
private const val PER_SOURCE_FLOOR_ITEMS = 8

internal fun trimCachedFeedItems(
    sortedItems: List<ParsedFeedItem>,
    maxItems: Int = MAX_CACHED_FEED_ITEMS,
    perSourceFloor: Int = PER_SOURCE_FLOOR_ITEMS,
): List<ParsedFeedItem> {
    if (sortedItems.size <= maxItems) return sortedItems
    val bySource = sortedItems.groupBy { it.sourceId }
    val effectiveFloor = (maxItems / bySource.size.coerceAtLeast(1))
        .coerceIn(1, perSourceFloor)
    // 先为每个启用的订阅源保留最近若干条，避免单个高频源挤光低频博客；
    // 源数特别多时动态调低每源保底，且至少每源保留 1 条，避免存盘时把低频源全部截断。
    val guaranteed = bySource.values.flatMap { it.take(effectiveFloor) }
    val guaranteedKeys = guaranteed.mapTo(HashSet(), ::feedItemKey)
    val remaining = (maxItems - guaranteed.size).coerceAtLeast(0)
    val extra = sortedItems.filterNot { feedItemKey(it) in guaranteedKeys }.take(remaining)
    return (guaranteed + extra)
        .sortedWith(
            compareBy<ParsedFeedItem> { it.publishedEpochSec == null }
                .thenByDescending { it.publishedEpochSec ?: 0L },
        )
}

internal fun mergeCachedFeedItems(
    cached: List<ParsedFeedItem>,
    fresh: List<ParsedFeedItem>,
    enabledSourceIds: Set<String>,
): List<ParsedFeedItem> {
    val deduped = (fresh + cached)
        .filter { it.sourceId in enabledSourceIds }
        .distinctBy(::feedItemKey)
        .sortedWith(
            compareBy<ParsedFeedItem> { it.publishedEpochSec == null }
                .thenByDescending { it.publishedEpochSec ?: 0L },
        )
    return trimCachedFeedItems(deduped)
}

object FeedReadingStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val progressMutex = Mutex()
    // 进程内记录“已尝试抓取原文但结果并未比现有内容更长”的文章键，避免重复进文反复联网。
    private val bodyFetchNoImprovementKeys = LinkedHashSet<String>()

    fun hasBodyFetchNoImprovement(key: String): Boolean = synchronized(bodyFetchNoImprovementKeys) {
        key in bodyFetchNoImprovementKeys
    }

    fun markBodyFetchNoImprovement(key: String) = synchronized(bodyFetchNoImprovementKeys) {
        bodyFetchNoImprovementKeys.remove(key)
        bodyFetchNoImprovementKeys.add(key)
        while (bodyFetchNoImprovementKeys.size > 200) {
            val iterator = bodyFetchNoImprovementKeys.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
    }

    fun clearBodyFetchNoImprovement(key: String) = synchronized(bodyFetchNoImprovementKeys) {
        bodyFetchNoImprovementKeys.remove(key)
    }

    suspend fun load(context: Context): FeedReadingSnapshot = lockedIo { read(context) }

    suspend fun saveItems(context: Context, items: List<ParsedFeedItem>) = lockedIo {
        val previous = read(context)
        val compact = trimCachedFeedItems(items).map { item ->
            if (item.htmlContent.length > 40_000) item.copy(htmlContent = item.summary) else item
        }
        write(context, previous.copy(items = compact))
    }

    suspend fun setRead(context: Context, key: String, read: Boolean) = lockedIo {
        val previous = read(context)
        write(context, previous.copy(readKeys = updateReadKeys(previous.readKeys, key, read)))
    }

    /** 打开/标记已读时记录时间戳，供回顾板块按今日/七天/一月统计。 */
    suspend fun recordRead(context: Context, key: String, atMs: Long = System.currentTimeMillis()) = lockedIo {
        val previous = read(context)
        write(
            context,
            previous.copy(
                readKeys = updateReadKeys(previous.readKeys, key, true),
                readTimestamps = updateReadTimestamps(previous.readTimestamps, key, true, atMs),
            ),
        )
    }

    /** 批量标记当前可见/列表文章为已读，单次原子写入。 */
    suspend fun markAllRead(
        context: Context,
        items: List<ParsedFeedItem>,
        atMs: Long = System.currentTimeMillis(),
    ) = lockedIo {
        if (items.isEmpty()) return@lockedIo
        val previous = read(context)
        val newKeys = items.mapTo(LinkedHashSet(items.size), ::feedItemKey)
        val nextKeys = buildList(previous.readKeys.size + newKeys.size) {
            previous.readKeys.forEach { if (it !in newKeys) add(it) }
            addAll(newKeys)
        }.takeLast(2_000)
        val mergedTimestamps = LinkedHashMap<String, Long>(previous.readTimestamps.size + newKeys.size)
        previous.readTimestamps.forEach { (k, v) -> if (k !in newKeys) mergedTimestamps[k] = v }
        newKeys.forEach { mergedTimestamps[it] = atMs }
        val nextTimestamps = mergedTimestamps.entries
            .sortedByDescending { it.value }
            .take(2_000)
            .associate { it.key to it.value }
        write(context, previous.copy(readKeys = nextKeys, readTimestamps = nextTimestamps))
    }

    /** 删除订阅源时清理对应文章与全文缓存。 */
    suspend fun removeForSources(context: Context, removedSourceIds: Set<String>) = lockedIo {
        if (removedSourceIds.isEmpty()) return@lockedIo
        val previous = read(context)
        val nextItems = previous.items.filterNot { it.sourceId in removedSourceIds }
        val nextBodies = previous.fullBodies.filterKeys { key ->
            val sourceId = key.substringBefore('\u001f')
            sourceId !in removedSourceIds
        }
        if (nextItems.size != previous.items.size || nextBodies.size != previous.fullBodies.size) {
            write(context, previous.copy(items = nextItems, fullBodies = nextBodies))
        }
    }

    suspend fun recordProgress(context: Context, key: String, percent: Int) {
        val fileExists = lockedProgressIo { progressFile(context).baseFile.exists() }
        val legacySeed = if (!fileExists) lockedIo { read(context).readProgress } else emptyMap()
        lockedProgressIo {
            val current = if (progressFile(context).baseFile.exists()) {
                readProgressMap(context)
            } else {
                legacySeed
            }
            val updated = updateReadProgress(current, key, percent)
            if (updated != current || !progressFile(context).baseFile.exists()) {
                writeProgressMap(context, updated)
            }
        }
    }

    /** 按时间倒序返回窗口内已读条目（key→readAtMs）。 */
    suspend fun recentReads(context: Context, windowStartMs: Long): List<Pair<String, Long>> = lockedIo {
        read(context).readTimestamps
            .filterValues { it >= windowStartMs }
            .toList()
            .sortedByDescending { it.second }
    }

    suspend fun readProgress(context: Context, key: String): Int {
        val separate = lockedProgressIo {
            val file = progressFile(context)
            if (file.baseFile.exists()) readProgressMap(context)[key] ?: 0 else null
        }
        if (separate != null) return separate
        return lockedIo { read(context).readProgress[key] ?: 0 }
    }

    suspend fun loadTimestamps(context: Context): Map<String, Long> =
        lockedIo { read(context).readTimestamps }

    suspend fun saveFullBody(context: Context, key: String, html: String) = lockedIo {
        if (html.length <= 100_000) {
            val previous = read(context)
            val bodies = (previous.fullBodies.toList().filterNot { it.first == key } + (key to html))
                .takeLast(20).toMap()
            write(context, previous.copy(fullBodies = bodies))
        }
    }

    private suspend fun <T> lockedIo(block: () -> T): T {
        mutex.lock()
        try {
            return withContext(Dispatchers.IO) { block() }
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun <T> lockedProgressIo(block: () -> T): T {
        progressMutex.lock()
        try {
            return withContext(Dispatchers.IO) { block() }
        } finally {
            progressMutex.unlock()
        }
    }

    private fun readProgressMap(context: Context): Map<String, Int> {
        val file = progressFile(context)
        if (!file.baseFile.exists()) return emptyMap()
        return runCatching {
            file.openRead().bufferedReader().use { json.decodeFromString<Map<String, Int>>(it.readText()) }
        }.getOrDefault(emptyMap())
    }

    private fun writeProgressMap(context: Context, progress: Map<String, Int>) {
        val file = progressFile(context)
        file.baseFile.parentFile?.mkdirs()
        val stream = file.startWrite()
        try {
            stream.writer(Charsets.UTF_8).apply { write(json.encodeToString(progress)); flush() }
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    private fun read(context: Context): FeedReadingSnapshot {
        val file = file(context)
        if (!file.baseFile.exists()) return FeedReadingSnapshot()
        return runCatching {
            file.openRead().bufferedReader().use { json.decodeFromString<FeedReadingSnapshot>(it.readText()) }
        }.getOrDefault(FeedReadingSnapshot())
    }

    private fun write(context: Context, data: FeedReadingSnapshot) {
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
        AtomicFile(File(context.filesDir, "plugin/subscription_reading.json"))

    private fun progressFile(context: Context): AtomicFile =
        AtomicFile(File(context.filesDir, "plugin/subscription_progress.json"))
}
