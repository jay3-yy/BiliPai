package com.android.purebilibili.data.repository

import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** 联想只在当前输入有效期间共享，完成后不保留关键词或结果。 */
internal class SuggestionRequests<T>(private val timeoutMs: Long) {
    private val inFlight = OnDemandRequestCache<Key, Result<List<T>>>(maxEntries = 1, maxAgeMs = 0)
    private data class Key(val query: String, val generation: Long, val recommendationScope: String)

    suspend fun load(
        query: String,
        generation: Long,
        recommendationScope: String,
        isCurrent: () -> Boolean,
        fetch: suspend () -> Result<List<T>>,
    ): Result<List<T>> {
        val result = inFlight.getOrLoad(Key(query, generation, recommendationScope)) {
            if (!isCurrent()) throw CancellationException("Suggestion session changed")
            withTimeoutOrNull(timeoutMs) { fetch() }
                ?: Result.failure(SocketTimeoutException("Suggestion request timed out"))
        }
        if (!isCurrent()) throw CancellationException("Suggestion session changed")
        return result
    }
}
