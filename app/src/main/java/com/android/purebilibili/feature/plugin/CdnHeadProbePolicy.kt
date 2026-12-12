package com.android.purebilibili.feature.plugin

/** 慢网络放宽首包等待，已在传输的首段保留原有的完整读取窗口。 */
internal fun resolveFallbackProbeTimeoutMs(medianFirstByteMs: Long): Long =
    if (medianFirstByteMs <= 0L) 2_000L
    else maxOf(1_200L, (medianFirstByteMs * 5L).coerceAtMost(3_000L))

internal fun remainingCdnHeadProbeMs(elapsedMs: Long, medianFirstByteMs: Long, receiving: Boolean): Long {
    val budget = if (receiving) 6_000L else resolveFallbackProbeTimeoutMs(medianFirstByteMs)
    return (budget - elapsedMs).coerceAtLeast(0L)
}
