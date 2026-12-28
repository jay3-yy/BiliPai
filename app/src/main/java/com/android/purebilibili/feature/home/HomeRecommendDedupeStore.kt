package com.android.purebilibili.feature.home

import android.content.Context
import com.android.purebilibili.core.store.home.HomeRecommendDedupeConfig
import com.android.purebilibili.core.util.IdUtils
import com.android.purebilibili.data.model.response.VideoContentBadge
import com.android.purebilibili.data.model.response.VideoItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

internal data class HomeRecommendDedupeEntry(
    val count: Int,
    val lastUpdatedSec: Long,
)

internal data class HomeRecommendDedupeFilterResult(
    val kept: List<VideoItem>,
    val hidden: List<VideoItem>,
)

/**
 * 首页推荐流按统一 av 号（aid: Long）计数与冷却的纯逻辑引擎。
 * 统一归并网页端 BV 号与手机端 av 号，支持超过冷却天数自动清零计数。
 */
internal class HomeRecommendDedupeEngine(
    private val maxEntries: Int = MAX_ENTRIES,
) {
    private val entries = LinkedHashMap<Long, HomeRecommendDedupeEntry>()

    val size: Int get() = entries.size

    fun snapshot(): Map<Long, HomeRecommendDedupeEntry> = LinkedHashMap(entries)

    fun loadEntries(loaded: Map<Long, HomeRecommendDedupeEntry>, cooldownDays: Int, nowSec: Long) {
        entries.clear()
        entries.putAll(loaded)
        pruneExpiredAndCap(cooldownDays = cooldownDays, nowSec = nowSec)
    }

    fun clear() {
        entries.clear()
    }

    fun currentCount(aid: Long, cooldownDays: Int, nowSec: Long): Int {
        if (aid <= 0L) return 0
        val entry = entries[aid] ?: return 0
        val cooldownSec = cooldownDays.coerceAtLeast(1) * SECONDS_PER_DAY
        if (nowSec - entry.lastUpdatedSec >= cooldownSec) {
            entries.remove(aid)
            return 0
        }
        return entry.count
    }

    fun filterCandidates(
        videos: List<VideoItem>,
        maxImpressions: Int,
        cooldownDays: Int,
        nowSec: Long,
    ): HomeRecommendDedupeFilterResult {
        if (videos.isEmpty() || maxImpressions <= 0 || cooldownDays <= 0) {
            return HomeRecommendDedupeFilterResult(kept = videos, hidden = emptyList())
        }
        val cooldownSec = cooldownDays.toLong() * SECONDS_PER_DAY
        val kept = ArrayList<VideoItem>(videos.size)
        val hidden = ArrayList<VideoItem>()
        for (video in videos) {
            val aid = resolveVideoDedupeAid(video)
            if (aid <= 0L) {
                kept += video
                continue
            }
            val entry = entries[aid]
            if (entry == null) {
                kept += video
            } else if (nowSec - entry.lastUpdatedSec >= cooldownSec) {
                // 超过冷却天数，自动清零计数并允许重新推荐。
                entries.remove(aid)
                kept += video
            } else if (entry.count >= maxImpressions) {
                hidden += video
            } else {
                kept += video
            }
        }
        return HomeRecommendDedupeFilterResult(kept = kept, hidden = hidden)
    }

    /**
     * 当整批候选全部命中冷却（或补拉后仍不足）时，按冷却最早到期/计数最低回填，避免出现白屏。
     */
    fun pickFallbackVideos(
        hidden: List<VideoItem>,
        neededCount: Int,
    ): List<VideoItem> {
        if (hidden.isEmpty() || neededCount <= 0) return emptyList()
        return hidden
            .sortedWith(
                compareBy<VideoItem>(
                    { entries[resolveVideoDedupeAid(it)]?.lastUpdatedSec ?: 0L },
                    { entries[resolveVideoDedupeAid(it)]?.count ?: 0 },
                )
            )
            .take(neededCount)
    }

    /**
     * 仅对最终实际展示到首页推荐流的视频累加计数。
     * 返回每个 aid 更新后的最新次数，便于直接渲染推荐次数角标。
     */
    fun recordImpressions(
        videos: List<VideoItem>,
        maxImpressions: Int,
        cooldownDays: Int,
        nowSec: Long,
    ): Map<Long, Int> {
        if (videos.isEmpty()) return emptyMap()
        val cooldownSec = cooldownDays.coerceAtLeast(1).toLong() * SECONDS_PER_DAY
        val updatedCounts = HashMap<Long, Int>(videos.size)
        val seenInBatch = HashSet<Long>(videos.size)
        for (video in videos) {
            val aid = resolveVideoDedupeAid(video)
            if (aid <= 0L || !seenInBatch.add(aid)) continue
            val existing = entries[aid]
            val nextCount = if (existing == null || nowSec - existing.lastUpdatedSec >= cooldownSec) {
                1
            } else {
                val incremented = existing.count + 1
                if (maxImpressions > 0) incremented.coerceAtMost(maxImpressions) else incremented
            }
            entries.remove(aid)
            entries[aid] = HomeRecommendDedupeEntry(count = nextCount, lastUpdatedSec = nowSec)
            updatedCounts[aid] = nextCount
        }
        pruneExpiredAndCap(cooldownDays = cooldownDays, nowSec = nowSec)
        return updatedCounts
    }

    fun pruneExpiredAndCap(cooldownDays: Int, nowSec: Long): Boolean {
        var changed = false
        val cooldownSec = cooldownDays.coerceAtLeast(1).toLong() * SECONDS_PER_DAY
        val iterator = entries.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next().value
            if (nowSec - entry.lastUpdatedSec >= cooldownSec) {
                iterator.remove()
                changed = true
            }
        }
        while (entries.size > maxEntries) {
            val oldestKey = entries.entries.firstOrNull()?.key ?: break
            entries.remove(oldestKey)
            changed = true
        }
        return changed
    }

    companion object {
        const val SECONDS_PER_DAY = 86_400L
        // 控制全内存 LinkedHashMap 与全量二进制快照的堆占用与落盘延迟（10 万条约 1.6 MB 磁盘）。
        const val MAX_ENTRIES = 100_000
        private const val COUNT_BADGE_PREFIX = "×"

        fun resolveVideoDedupeAid(video: VideoItem): Long {
            if (video.aid > 0L) return video.aid
            val raw = video.bvid.trim()
            if (raw.isEmpty()) return 0L
            if (raw.startsWith("av", ignoreCase = true)) {
                return raw.substring(2).toLongOrNull()?.takeIf { it > 0L } ?: 0L
            }
            if (raw.startsWith("BV", ignoreCase = true)) {
                return runCatching { IdUtils.bv2av(raw) }.getOrDefault(0L).takeIf { it > 0L } ?: 0L
            }
            return 0L
        }

        fun formatCountBadge(count: Int): String = "$COUNT_BADGE_PREFIX$count"

        fun isCountBadgeLabel(label: String): Boolean {
            if (!label.startsWith(COUNT_BADGE_PREFIX) || label.length <= COUNT_BADGE_PREFIX.length) {
                return false
            }
            return label.substring(COUNT_BADGE_PREFIX.length).all { it.isDigit() }
        }

        fun applyCountBadge(video: VideoItem, count: Int, showBadge: Boolean): VideoItem {
            val cleaned = video.badges.filterNot { isCountBadgeLabel(it.text) }
            val nextBadges = if (showBadge && count > 0) {
                cleaned + VideoContentBadge(text = formatCountBadge(count))
            } else {
                cleaned
            }
            return if (nextBadges == video.badges) video else video.copy(badges = nextBadges)
        }
    }
}

/**
 * 紧凑二进制落盘的首页推荐去重存储（每条记录固定 16 字节：aid 8B + count 4B + timestampSec 4B）。
 * 3 万条记录仅占约 480 KB，按账号隔离。
 */
internal object HomeRecommendDedupeStore {
    private const val DIR_NAME = "home_recommend_dedupe"
    private const val FILE_MAGIC = 0x42504444 // "BPDD"
    private const val FILE_VERSION = 1

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var loadedAccountKey: String? = null
    private val engine = HomeRecommendDedupeEngine()
    private var lastDisplayedBatchAids: Set<Long> = emptySet()
    private val _recordedCountFlow = MutableStateFlow(0)
    val recordedCountFlow: StateFlow<Int> = _recordedCountFlow.asStateFlow()

    private fun normalizeAccountKey(rawKey: String?): String {
        val cleaned = rawKey?.trim().orEmpty().replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return cleaned.ifBlank { "guest" }
    }

    private fun storageFile(context: Context, accountKey: String): File {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        return File(dir, "acc_${normalizeAccountKey(accountKey)}.bin")
    }

    private fun lastBatchFile(context: Context, accountKey: String): File {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        return File(dir, "acc_${normalizeAccountKey(accountKey)}.last.bin")
    }

    private fun nowSec(): Long = System.currentTimeMillis() / 1000L

    private fun ensureLoadedLocked(context: Context, accountKey: String, cooldownDays: Int) {
        val key = normalizeAccountKey(accountKey)
        if (loadedAccountKey == key) return
        loadedAccountKey = key
        val file = storageFile(context, key)
        val loaded = readBinaryFile(file)
        engine.loadEntries(loaded, cooldownDays = cooldownDays, nowSec = nowSec())
        lastDisplayedBatchAids = readLastBatchFile(lastBatchFile(context, key))
        _recordedCountFlow.value = engine.size
    }

    fun getRecordedCount(context: Context, accountKey: String, cooldownDays: Int): Int {
        synchronized(lock) {
            ensureLoadedLocked(context, accountKey, cooldownDays)
            return engine.size
        }
    }

    fun filterCandidates(
        context: Context,
        accountKey: String,
        videos: List<VideoItem>,
        config: HomeRecommendDedupeConfig,
    ): HomeRecommendDedupeFilterResult {
        if (!config.dedupeEnabled || videos.isEmpty()) {
            return HomeRecommendDedupeFilterResult(kept = videos, hidden = emptyList())
        }
        synchronized(lock) {
            ensureLoadedLocked(context, accountKey, config.cooldownDays)
            val result = engine.filterCandidates(
                videos = videos,
                maxImpressions = config.maxImpressions,
                cooldownDays = config.cooldownDays,
                nowSec = nowSec(),
            )
            _recordedCountFlow.value = engine.size
            return result
        }
    }

    fun pickFallbackVideos(
        context: Context,
        accountKey: String,
        hidden: List<VideoItem>,
        neededCount: Int,
        cooldownDays: Int,
    ): List<VideoItem> {
        synchronized(lock) {
            ensureLoadedLocked(context, accountKey, cooldownDays)
            return engine.pickFallbackVideos(hidden, neededCount)
        }
    }

    fun recordImpressionsAndDecorate(
        context: Context,
        accountKey: String,
        videos: List<VideoItem>,
        config: HomeRecommendDedupeConfig,
        allowCountAlreadyDisplayedInLastBatch: Boolean = true,
        alreadyOnScreenAids: Set<Long> = emptySet(),
    ): List<VideoItem> {
        if (videos.isEmpty()) return videos
        if (!config.trackingEnabled) {
            return videos.map { HomeRecommendDedupeEngine.applyCountBadge(it, 0, showBadge = false) }
        }
        val appContext = context.applicationContext
        val key = normalizeAccountKey(accountKey)
        val now = nowSec()
        val snapshotToSave: Map<Long, HomeRecommendDedupeEntry>?
        val batchToSave: Set<Long>
        val resolvedCounts = HashMap<Long, Int>(videos.size)
        synchronized(lock) {
            ensureLoadedLocked(appContext, key, config.cooldownDays)
            val skipAids = if (allowCountAlreadyDisplayedInLastBatch) {
                alreadyOnScreenAids
            } else {
                alreadyOnScreenAids + lastDisplayedBatchAids
            }
            val videosToIncrement = ArrayList<VideoItem>(videos.size)
            val nextBatchAids = LinkedHashSet<Long>(videos.size)
            for (video in videos) {
                val aid = HomeRecommendDedupeEngine.resolveVideoDedupeAid(video)
                if (aid <= 0L) continue
                nextBatchAids += aid
                if (aid !in skipAids) {
                    videosToIncrement += video
                }
            }
            val incremented = if (videosToIncrement.isNotEmpty()) {
                engine.recordImpressions(
                    videos = videosToIncrement,
                    maxImpressions = config.maxImpressions,
                    cooldownDays = config.cooldownDays,
                    nowSec = now,
                )
            } else {
                emptyMap()
            }
            for (aid in nextBatchAids) {
                resolvedCounts[aid] = incremented[aid] ?: engine.currentCount(aid, config.cooldownDays, now)
            }
            lastDisplayedBatchAids = nextBatchAids
            batchToSave = nextBatchAids
            _recordedCountFlow.value = engine.size
            snapshotToSave = if (videosToIncrement.isNotEmpty()) engine.snapshot() else null
        }
        ioScope.launch {
            snapshotToSave?.let { writeBinaryFile(storageFile(appContext, key), it) }
            writeLastBatchFile(lastBatchFile(appContext, key), batchToSave)
        }
        return videos.map { video ->
            val aid = HomeRecommendDedupeEngine.resolveVideoDedupeAid(video)
            val count = resolvedCounts[aid] ?: 0
            HomeRecommendDedupeEngine.applyCountBadge(video, count, showBadge = config.showCountBadge)
        }
    }

    fun decorateExistingVideos(
        context: Context,
        accountKey: String,
        videos: List<VideoItem>,
        config: HomeRecommendDedupeConfig,
    ): List<VideoItem> {
        if (videos.isEmpty()) return videos
        if (!config.showCountBadge) {
            return videos.map { HomeRecommendDedupeEngine.applyCountBadge(it, 0, showBadge = false) }
        }
        val now = nowSec()
        synchronized(lock) {
            ensureLoadedLocked(context, accountKey, config.cooldownDays)
            return videos.map { video ->
                val aid = HomeRecommendDedupeEngine.resolveVideoDedupeAid(video)
                val count = engine.currentCount(aid, config.cooldownDays, now)
                HomeRecommendDedupeEngine.applyCountBadge(video, count, showBadge = true)
            }
        }
    }

    fun clearAll(context: Context) {
        val appContext = context.applicationContext
        synchronized(lock) {
            engine.clear()
            lastDisplayedBatchAids = emptySet()
            loadedAccountKey = null
            _recordedCountFlow.value = 0
        }
        ioScope.launch {
            runCatching {
                File(appContext.filesDir, DIR_NAME).deleteRecursively()
            }
        }
    }

    private fun readLastBatchFile(file: File): Set<Long> {
        if (!file.isFile) return emptySet()
        return runCatching {
            DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
                val count = input.readInt().coerceIn(0, 512)
                val set = LinkedHashSet<Long>(count)
                repeat(count) {
                    val aid = input.readLong()
                    if (aid > 0L) set += aid
                }
                set
            }
        }.getOrDefault(emptySet())
    }

    private fun writeLastBatchFile(file: File, aids: Set<Long>) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            DataOutputStream(BufferedOutputStream(tmp.outputStream())).use { output ->
                val bounded = aids.take(512)
                output.writeInt(bounded.size)
                for (aid in bounded) {
                    output.writeLong(aid)
                }
                output.flush()
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    private fun readBinaryFile(file: File): Map<Long, HomeRecommendDedupeEntry> {
        if (!file.isFile) return emptyMap()
        return runCatching {
            DataInputStream(BufferedInputStream(file.inputStream())).use { input ->
                val magic = input.readInt()
                val version = input.readInt()
                if (magic != FILE_MAGIC || version != FILE_VERSION) return emptyMap()
                val count = input.readInt().coerceIn(0, HomeRecommendDedupeEngine.MAX_ENTRIES)
                val map = LinkedHashMap<Long, HomeRecommendDedupeEntry>(count)
                repeat(count) {
                    val aid = input.readLong()
                    val seenCount = input.readInt()
                    val tsSec = input.readInt().toLong() and 0xFFFFFFFFL
                    if (aid > 0L && seenCount > 0) {
                        map[aid] = HomeRecommendDedupeEntry(count = seenCount, lastUpdatedSec = tsSec)
                    }
                }
                map
            }
        }.getOrDefault(emptyMap())
    }

    private fun writeBinaryFile(file: File, snapshot: Map<Long, HomeRecommendDedupeEntry>) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            DataOutputStream(BufferedOutputStream(tmp.outputStream())).use { output ->
                output.writeInt(FILE_MAGIC)
                output.writeInt(FILE_VERSION)
                output.writeInt(snapshot.size)
                for ((aid, entry) in snapshot) {
                    output.writeLong(aid)
                    output.writeInt(entry.count)
                    output.writeInt(entry.lastUpdatedSec.toInt())
                }
                output.flush()
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }
}
