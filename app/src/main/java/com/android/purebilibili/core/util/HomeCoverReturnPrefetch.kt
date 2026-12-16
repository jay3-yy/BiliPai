package com.android.purebilibili.core.util

import android.content.Context
import coil3.BitmapImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 首页封面「返回预热」注册表。
 *
 * 详情页停留期间首页 scene 被 Nav3 卸掉，Coil 可能因内存压力逐出首页封面缓存；
 * 返回落位瞬间首页 live 恢复，封面若需重新解码（网络/磁盘）会出现
 * 「冻结帧有图 → live 占位 → 图加载完成」的闪变窗口。
 *
 * 卡片进入可见工作范围或封面请求变化时上报身份与解码尺寸；
 * 返回时优先预热源卡，使用与列表相同的请求身份与尺寸。
 */
internal data class HomeCoverReturnPrefetchEntry(
    val bvid: String,
    val url: String,
    val cacheKey: String,
    val decodeWidthPx: Int = 0,
    val decodeHeightPx: Int = 0,
)

internal const val HOME_COVER_RETURN_PREFETCH_MAX_BYTES = 16L * 1024 * 1024

/** 按 ARGB 上限估算；未测量的封面不得触发原图预热。 */
internal fun HomeCoverReturnPrefetchEntry.estimatedDecodeBytes(): Long? {
    if (decodeWidthPx <= 0 || decodeHeightPx <= 0) return null
    val pixels = decodeWidthPx.toLong() * decodeHeightPx
    return if (pixels > Long.MAX_VALUE / 4L) null else pixels * 4L
}

/** 每个导航宿主独立记录当前可见的卡片实例，同一封面可以出现在多个位置。 */
internal class HomeCoverViewport {
    private val visible = LinkedHashMap<Any, HomeCoverReturnPrefetchEntry>()

    fun register(entry: HomeCoverReturnPrefetchEntry): Any {
        val owner = Any()
        visible[owner] = entry
        return owner
    }

    fun unregister(owner: Any) {
        visible.remove(owner)
    }

    fun snapshot(): List<HomeCoverReturnPrefetchEntry> = visible.values.toList().asReversed()
}

internal object HomeCoverReturnPrefetchRegistry {

    private const val MAX_REGISTERED_ENTRIES = 64

    // 插入序 = 最近可见序（LRU 语义）。dispose 不清除：详情打开后首页 scene
    // 被卸掉，返回时注册表必须仍保有「打开详情前可视」的快照。
    private val entries = LinkedHashMap<String, HomeCoverReturnPrefetchEntry>()

    /** 首页卡片可见时上报。幂等：同 cacheKey 重复上报只刷新顺序，不产生重复项。 */
    @Synchronized
    fun onCardVisible(entry: HomeCoverReturnPrefetchEntry) {
        if (entry.url.isBlank() || entry.cacheKey.isBlank()) return
        if (entry.estimatedDecodeBytes() == null) return
        // Maintain oldest-first order in O(1); reverse only when a return requests a snapshot.
        entries.remove(entry.cacheKey)
        entries[entry.cacheKey] = entry
        while (entries.size > MAX_REGISTERED_ENTRIES) {
            val oldest = entries.entries.iterator()
            oldest.next()
            oldest.remove()
        }
    }

    @Synchronized
    fun snapshot(): List<HomeCoverReturnPrefetchEntry> = entries.values.toList().asReversed()

    @Synchronized
    internal fun clearForTest() {
        entries.clear()
    }
}

/**
 * 返回预热候选决策：源卡优先，其余按最近可见序，按数量和解码字节预算截断。
 * 纯函数，便于单测锁定。
 */
internal fun resolveHomeCoverReturnPrefetchCandidates(
    visibleEntries: List<HomeCoverReturnPrefetchEntry>,
    sourceBvid: String?,
    maxCount: Int = 24,
    maxDecodeBytes: Long = HOME_COVER_RETURN_PREFETCH_MAX_BYTES,
    clickedCover: HomeCoverReturnPrefetchEntry? = null,
): List<HomeCoverReturnPrefetchEntry> {
    if (maxCount <= 0 || maxDecodeBytes <= 0L) return emptyList()
    val normalizedSourceBvid = sourceBvid?.trim()?.takeIf { it.isNotEmpty() }
    val result = LinkedHashMap<String, HomeCoverReturnPrefetchEntry>()
    var remainingBytes = maxDecodeBytes
    fun addWithinBudget(entry: HomeCoverReturnPrefetchEntry) {
        if (entry.url.isBlank() || entry.cacheKey.isBlank() || result.containsKey(entry.cacheKey)) return
        val bytes = entry.estimatedDecodeBytes() ?: return
        if (bytes > remainingBytes) return
        result[entry.cacheKey] = entry
        remainingBytes -= bytes
    }
    if (clickedCover != null && clickedCover.bvid == normalizedSourceBvid) {
        addWithinBudget(clickedCover)
    }
    val sourceEntry = if (result.isNotEmpty()) null else visibleEntries.firstOrNull {
        it.bvid == normalizedSourceBvid && it.url.isNotBlank() && it.cacheKey.isNotBlank() &&
            it.estimatedDecodeBytes()?.let { bytes -> bytes <= maxDecodeBytes } == true
    }
    if (sourceEntry != null) {
        addWithinBudget(sourceEntry)
    }
    for (entry in visibleEntries) {
        if (entry.url.isBlank() || entry.cacheKey.isBlank()) continue
        if (result.size >= maxCount) break
        addWithinBudget(entry)
    }
    return result.values.toList()
}

/**
 * Caller owns cancellation. Limit outstanding decodes instead of enqueueing all covers in the
 * input callback; sized cards retain their exact decode size and cache identity.
 */
internal suspend fun prefetchHomeCoverImages(
    context: Context,
    entries: List<HomeCoverReturnPrefetchEntry>,
    imageLoader: ImageLoader? = null,
    cacheOnly: Boolean = false,
) {
    if (entries.isEmpty()) return
    val app = context.applicationContext
    val loader = imageLoader ?: SingletonImageLoader.get(app)
    // 返回手势只提交任务；候选筛选、请求构造和缓存查找不占用 UI 帧。
    withContext(returnCoverPreparationDispatcher) {
        val boundedEntries = resolveHomeCoverReturnPrefetchCandidates(entries, sourceBvid = null)
        prefetchHomeCoversWithBudget(boundedEntries) { entry ->
            val request = ImageRequest.Builder(app)
                .data(entry.url)
                .size(entry.decodeWidthPx, entry.decodeHeightPx)
                .homeCoverDecodePolicy()
                .memoryCacheKey(entry.cacheKey)
                .diskCacheKey(entry.cacheKey)
                .apply {
                    // 预测手势可能撤销，缺失的封面由实际露出的列表按需加载。
                    if (cacheOnly) networkCachePolicy(CachePolicy.DISABLED)
                }
                .build()
                .withBiliImageQuality(targetWidthPx = entry.decodeWidthPx)
            // 使用与显示路径一致的画质和宽度桶。小图是否为原尺寸、动图能否复用仍由 Coil 判断。
            val key = MemoryCache.Key(entry.cacheKey, request.memoryCacheKeyExtras)
            val cached = loader.memoryCache?.get(key)?.image as? BitmapImage
            if (cached == null || cached.width < entry.decodeWidthPx || cached.height < entry.decodeHeightPx) {
                loader.execute(request)
            }
        }
    }
}

// 保持源卡先提交。首个请求挂起后，另一条协程仍可继续准备相邻封面。
private val returnCoverPreparationDispatcher = Dispatchers.Default.limitedParallelism(1)
internal const val HOME_COVER_RETURN_PREFETCH_PARALLELISM = 2

internal suspend fun prefetchHomeCoversWithBudget(
    entries: List<HomeCoverReturnPrefetchEntry>,
    load: suspend (HomeCoverReturnPrefetchEntry) -> Unit,
) {
    val nextIndex = AtomicInteger()
    coroutineScope {
        repeat(minOf(entries.size, HOME_COVER_RETURN_PREFETCH_PARALLELISM)) {
            launch {
                while (isActive) {
                    val entry = entries.getOrNull(nextIndex.getAndIncrement()) ?: break
                    load(entry)
                }
            }
        }
    }
}

/** 一次返回手势和它的提交只启动一批。撤销后允许下一次重新预热。主线程调用。 */
internal class HomeCoverReturnPrefetch {
    private var job: Job? = null

    fun start(scope: CoroutineScope, load: suspend () -> Unit) {
        if (job != null) return
        job = scope.launch { load() }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }
}
