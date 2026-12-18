package com.android.purebilibili.data.repository

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class FollowingPageResult(
    val mids: List<Long>,
    val total: Int,
)

data class FollowingMidsResult(
    val mids: Set<Long>,
    val complete: Boolean,
)

/** 失败页由调用方返回 null。部分结果可用于当前展示，只有完整快照能刷新缓存。 */
suspend fun fetchFollowingMidsPaged(
    pageSize: Int = 50,
    maxConcurrency: Int = 3,
    maxPages: Int = 100,
    ensureSessionValid: suspend () -> Unit = {},
    fetchPage: suspend (page: Int) -> FollowingPageResult?,
): FollowingMidsResult {
    require(pageSize > 0 && maxConcurrency > 0 && maxPages > 0)
    suspend fun load(page: Int): FollowingPageResult? {
        ensureSessionValid()
        val result = fetchPage(page)
        ensureSessionValid()
        return result
    }

    val first = load(1) ?: return FollowingMidsResult(emptySet(), complete = false)
    val mids = first.mids.toMutableSet()
    if (first.total > 0) {
        if (first.mids.isEmpty()) return FollowingMidsResult(emptySet(), complete = false)
        val pageCount = (first.total - 1) / pageSize + 1
        val permits = Semaphore(maxConcurrency)
        val pages = coroutineScope {
            (2..minOf(pageCount, maxPages)).map { page ->
                async { permits.withPermit { load(page) } }
            }.awaitAll()
        }
        for (page in pages) if (page != null) mids.addAll(page.mids)
        return FollowingMidsResult(
            mids,
            complete = pageCount <= maxPages && pages.none { it == null } && mids.size == first.total,
        )
    }

    // total 未知时，只有成功读到不足一页的数据才能确认已到结尾。
    var last = first
    var page = 1
    while (last.mids.size >= pageSize && page < maxPages) {
        last = load(++page) ?: return FollowingMidsResult(mids, complete = false)
        mids.addAll(last.mids)
    }
    return FollowingMidsResult(mids, complete = last.mids.size < pageSize)
}
