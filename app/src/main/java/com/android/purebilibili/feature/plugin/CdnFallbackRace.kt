package com.android.purebilibili.feature.plugin

import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull

/** 只有完整通过 Range 校验的候选才可接管。失败不抢占，胜出即取消其余探测。 */
internal suspend fun <T : Any> firstVerifiedCdn(
    candidates: List<T>,
    timeoutMs: Long,
    verify: suspend (T) -> Unit,
): T? = withTimeoutOrNull(timeoutMs) {
    val pending = candidates.map { candidate ->
        async {
            try {
                verify(candidate)
                candidate
            } catch (_: IOException) {
                null
            }
        }
    }.toMutableList()
    try {
        while (pending.isNotEmpty()) {
            val (finished, candidate) = select {
                pending.forEach { job -> job.onAwait { job to it } }
            }
            pending.remove(finished)
            if (candidate != null) return@withTimeoutOrNull candidate
        }
        null
    } finally {
        pending.forEach { it.cancel() }
    }
}
