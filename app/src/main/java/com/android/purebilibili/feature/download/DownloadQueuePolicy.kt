package com.android.purebilibili.feature.download

import java.util.concurrent.atomic.AtomicLong

internal fun isDownloadTaskActive(task: DownloadTask): Boolean {
    return when (task.status) {
        DownloadStatus.PENDING,
        DownloadStatus.DOWNLOADING,
        DownloadStatus.MERGING -> true
        else -> false
    }
}

/** 默认并发下载数：WorkManager 每个任务独立 worker，串行仅由调度策略保证 */
internal const val DEFAULT_MAX_CONCURRENT_DOWNLOADS = 2

internal fun resolveNextQueuedDownloadTaskIds(
    tasks: Collection<DownloadTask>,
    maxConcurrent: Int = DEFAULT_MAX_CONCURRENT_DOWNLOADS
): List<String> {
    val slots = (maxConcurrent - tasks.count(::isDownloadTaskActive)).coerceAtLeast(0)
    if (slots == 0) return emptyList()

    return tasks
        .asSequence()
        .filter { it.status == DownloadStatus.QUEUED && !it.isWaitingForRetry }
        .sortedWith(
            compareByDescending<DownloadTask> { it.queuePriority }
                .thenBy { it.createdAt }
                .thenBy { it.id }
        )
        .take(slots)
        .map { it.id }
        .toList()
}

/**
 * 批量任务串行排队，入队时解析的 DASH 地址可能几小时后才被消费；
 * 距任务创建超过阈值时，执行前先刷新一次播放地址。
 */
internal fun shouldRefreshStaleDownloadUrls(
    createdAtMs: Long,
    nowMs: Long,
    thresholdMs: Long = STALE_DOWNLOAD_URL_REFRESH_THRESHOLD_MS
): Boolean = createdAtMs in 1 until nowMs && (nowMs - createdAtMs) >= thresholdMs

internal const val STALE_DOWNLOAD_URL_REFRESH_THRESHOLD_MS = 30L * 60_000L

internal fun computeDownloadThrottlePauseMillis(
    bytesRead: Int,
    bytesPerSecLimit: Long,
    nowNanos: Long,
    nextSlotNanoTime: AtomicLong,
): Long {
    if (bytesRead <= 0 || bytesPerSecLimit <= 0L) return 0L
    val transferNanos = ((bytesRead.toLong() * 1_000_000_000L) / bytesPerSecLimit).coerceAtLeast(1L)
    while (true) {
        val currentSlot = nextSlotNanoTime.get()
        // 不积累过长的空闲信用窗口，避免长时间空闲后瞬间突发超出限速。
        val baseSlot = maxOf(currentSlot, nowNanos - 250_000_000L)
        val targetSlot = baseSlot + transferNanos
        if (nextSlotNanoTime.compareAndSet(currentSlot, targetSlot)) {
            return ((targetSlot - nowNanos) / 1_000_000L).coerceAtLeast(0L)
        }
    }
}

internal object DownloadBandwidthLimiter {
    private val nextSlotNanoTime = AtomicLong(0L)

    @Volatile
    var bytesPerSecLimitProvider: () -> Long = { 0L }

    fun throttle(bytesRead: Int, checkActive: () -> Unit) {
        val limit = bytesPerSecLimitProvider()
        if (limit <= 0L || bytesRead <= 0) return
        var remainingMs = computeDownloadThrottlePauseMillis(
            bytesRead = bytesRead,
            bytesPerSecLimit = limit,
            nowNanos = System.nanoTime(),
            nextSlotNanoTime = nextSlotNanoTime,
        )
        while (remainingMs > 0L) {
            checkActive()
            val sleepMs = remainingMs.coerceAtMost(40L)
            try {
                Thread.sleep(sleepMs)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                checkActive()
                return
            }
            remainingMs -= sleepMs
        }
    }
}
