package com.android.purebilibili.feature.home

import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.data.model.response.VideoItem

private const val HOME_PUBLISH_TIME_PREFETCH_ROWS = 1

/** 预取视口相邻一行发布时间；避免整页铺开详情请求。 */
internal fun resolveHomePublishTimePrefetchRange(
    visibleRange: IntRange?,
    totalCount: Int,
    columns: Int,
    backward: Boolean,
): IntRange? {
    if (visibleRange == null || totalCount <= 0) return null
    val lastIndex = totalCount - 1
    val first = visibleRange.first.coerceIn(0, lastIndex)
    val last = visibleRange.last.coerceIn(first, lastIndex)
    val rowSize = columns.coerceAtLeast(1) * HOME_PUBLISH_TIME_PREFETCH_ROWS
    return if (backward) {
        val start = (first - rowSize).coerceAtLeast(0)
        if (start >= first) null else start until first
    } else {
        val end = (last + rowSize).coerceAtMost(lastIndex)
        if (end <= last) null else last + 1..end
    }
}

internal fun publishTimePrefetchKey(accountIdentity: AccountSessionIdentity, video: VideoItem): String =
    "${accountIdentity.mid ?: -1L}:${accountIdentity.generation}:${video.bvid.trim()}:${video.aid}"

internal object HomePublishTimePrefetchMemory {
    private const val MAX_ATTEMPTS = 512
    private val attempted = object : LinkedHashMap<String, Boolean>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean =
            size > MAX_ATTEMPTS
    }

    @Synchronized
    fun shouldPrefetch(key: String): Boolean = !attempted.containsKey(key)

    @Synchronized
    fun markPrefetched(key: String) {
        attempted[key] = true
    }
}
