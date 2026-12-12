package com.android.purebilibili.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull

// 首屏尽早可读，后续页给落后的来源更多时间追上。仅对已有可用内容的多源请求计时。
private const val INITIAL_MERGE_WINDOW_MS = 350L
private const val NEXT_PAGE_MERGE_WINDOW_MS = 2_000L

internal suspend fun <S, T> collectHomeFeeds(
    sources: List<S>,
    initial: Boolean,
    fetch: suspend (S) -> Result<List<T>>,
): List<Pair<S, Result<List<T>>>> = coroutineScope {
    val pending = sources.associateWith { source -> async { fetch(source) } }.toMutableMap()
    val received = mutableMapOf<S, Result<List<T>>>()

    suspend fun receiveNext(): Boolean {
        val (source, result) = select<Pair<S, Result<List<T>>>> {
            pending.forEach { (source, job) ->
                job.onAwait { source to it }
            }
        }
        (result.exceptionOrNull() as? CancellationException)?.let { throw it }
        pending.remove(source)
        received[source] = result
        return !result.getOrNull().isNullOrEmpty()
    }

    while (pending.isNotEmpty()) {
        if (receiveNext()) break
    }
    if (pending.isNotEmpty()) {
        withTimeoutOrNull(if (initial) INITIAL_MERGE_WINDOW_MS else NEXT_PAGE_MERGE_WINDOW_MS) {
            while (pending.isNotEmpty()) receiveNext()
        }
        pending.values.forEach { it.cancel() }
    }
    // 只合并已返回的来源。超窗不报失败，也不推进该来源的分页游标。
    sources.mapNotNull { source -> received[source]?.let { source to it } }
}
