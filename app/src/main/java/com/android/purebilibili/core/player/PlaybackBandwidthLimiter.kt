package com.android.purebilibili.core.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.android.purebilibili.core.store.PlaybackBandwidthLimitPreset
import com.android.purebilibili.core.store.PlaybackBandwidthLimitScope
import com.android.purebilibili.feature.download.computeDownloadThrottlePauseMillis
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToLong

internal const val AUTO_BANDWIDTH_BITRATE_MULTIPLIER = 1.35
internal const val AUTO_BANDWIDTH_MIN_BYTES_PER_SEC = 256L * 1024L
internal const val AUTO_BANDWIDTH_FALLBACK_BYTES_PER_SEC = 1024L * 1024L

internal fun isPlaybackBandwidthLimitActive(
    preset: PlaybackBandwidthLimitPreset,
    scope: PlaybackBandwidthLimitScope,
    isDataSaverActive: Boolean,
    isOnWifi: Boolean,
): Boolean {
    if (preset == PlaybackBandwidthLimitPreset.OFF) return false
    return when (scope) {
        PlaybackBandwidthLimitScope.FOLLOW_DATA_SAVER -> isDataSaverActive
        PlaybackBandwidthLimitScope.MOBILE_ONLY -> !isOnWifi
        PlaybackBandwidthLimitScope.ALWAYS -> true
    }
}

internal fun resolveEffectivePlaybackBandwidthLimitBytesPerSec(
    preset: PlaybackBandwidthLimitPreset,
    scope: PlaybackBandwidthLimitScope,
    isDataSaverActive: Boolean,
    isOnWifi: Boolean,
    activeMediaBitrateBps: Long,
): Long {
    if (!isPlaybackBandwidthLimitActive(preset, scope, isDataSaverActive, isOnWifi)) {
        return 0L
    }
    if (preset == PlaybackBandwidthLimitPreset.AUTO_BITRATE) {
        if (activeMediaBitrateBps <= 0L) {
            return AUTO_BANDWIDTH_FALLBACK_BYTES_PER_SEC
        }
        val target = ((activeMediaBitrateBps / 8.0) * AUTO_BANDWIDTH_BITRATE_MULTIPLIER).roundToLong()
        return target.coerceAtLeast(AUTO_BANDWIDTH_MIN_BYTES_PER_SEC)
    }
    return preset.bytesPerSec.coerceAtLeast(0L)
}

internal data class PlaybackBandwidthSnapshot(
    val effectiveLimitBytesPerSec: Long,
    val realtimeBytesPerSec: Long,
    val isActive: Boolean,
)

/**
 * 播放器媒体流专用令牌桶限速器：仅挂在 [PlaybackMediaCache] 的上游网络数据源层，
 * 命中本地分片缓存的读取不受限，弹幕/评论/封面/接口请求亦不受影响。
 */
internal object PlaybackBandwidthLimiter {
    private val nextSlotNanoTime = AtomicLong(0L)

    @Volatile
    private var preset: PlaybackBandwidthLimitPreset = PlaybackBandwidthLimitPreset.OFF

    @Volatile
    private var scope: PlaybackBandwidthLimitScope = PlaybackBandwidthLimitScope.FOLLOW_DATA_SAVER

    @Volatile
    private var isDataSaverActive: Boolean = false

    @Volatile
    private var isOnWifi: Boolean = true

    @Volatile
    private var activeMediaBitrateBps: Long = 0L

    private val speedLock = Any()
    private var windowStartMs: Long = 0L
    private var windowBytes: Long = 0L
    @Volatile
    private var lastSampledBytesPerSec: Long = 0L
    @Volatile
    private var lastTransferElapsedMs: Long = 0L

    fun updateConfig(
        preset: PlaybackBandwidthLimitPreset,
        scope: PlaybackBandwidthLimitScope,
    ) {
        this.preset = preset
        this.scope = scope
    }

    fun updateNetworkState(
        isDataSaverActive: Boolean,
        isOnWifi: Boolean,
    ) {
        this.isDataSaverActive = isDataSaverActive
        this.isOnWifi = isOnWifi
    }

    fun updateActiveBitrateBps(bitrateBps: Long) {
        activeMediaBitrateBps = bitrateBps.coerceAtLeast(0L)
    }

    fun currentLimitBytesPerSec(): Long = resolveEffectivePlaybackBandwidthLimitBytesPerSec(
        preset = preset,
        scope = scope,
        isDataSaverActive = isDataSaverActive,
        isOnWifi = isOnWifi,
        activeMediaBitrateBps = activeMediaBitrateBps,
    )

    fun recordUpstreamBytes(bytesRead: Int, nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime()) {
        if (bytesRead <= 0) return
        synchronized(speedLock) {
            lastTransferElapsedMs = nowElapsedMs
            if (windowStartMs == 0L || nowElapsedMs - windowStartMs >= 1_000L) {
                val elapsed = (nowElapsedMs - windowStartMs).coerceAtLeast(1L)
                if (windowStartMs != 0L && elapsed <= 5_000L && windowBytes > 0L) {
                    val sample = (windowBytes * 1_000L) / elapsed
                    lastSampledBytesPerSec = if (lastSampledBytesPerSec <= 0L) {
                        sample
                    } else {
                        ((lastSampledBytesPerSec * 3L) + (sample * 7L)) / 10L
                    }
                }
                windowStartMs = nowElapsedMs
                windowBytes = bytesRead.toLong()
            } else {
                windowBytes += bytesRead.toLong()
                val elapsed = (nowElapsedMs - windowStartMs).coerceAtLeast(200L)
                val instant = (windowBytes * 1_000L) / elapsed
                if (lastSampledBytesPerSec <= 0L) {
                    lastSampledBytesPerSec = instant
                }
            }
        }
    }

    fun snapshotRealtimeBytesPerSec(nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime()): Long {
        val lastAt = lastTransferElapsedMs
        if (lastAt == 0L || nowElapsedMs - lastAt > 3_000L) return 0L
        return synchronized(speedLock) {
            val elapsed = (nowElapsedMs - windowStartMs).coerceAtLeast(1L)
            if (windowStartMs != 0L && windowBytes > 0L && elapsed >= 250L) {
                (windowBytes * 1_000L) / elapsed
            } else {
                lastSampledBytesPerSec
            }
        }
    }

    fun snapshot(nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime()): PlaybackBandwidthSnapshot {
        val limit = currentLimitBytesPerSec()
        return PlaybackBandwidthSnapshot(
            effectiveLimitBytesPerSec = limit,
            realtimeBytesPerSec = snapshotRealtimeBytesPerSec(nowElapsedMs),
            isActive = limit > 0L,
        )
    }

    fun throttle(bytesRead: Int, isClosed: () -> Boolean) {
        if (bytesRead <= 0) return
        recordUpstreamBytes(bytesRead)
        val limit = currentLimitBytesPerSec()
        if (limit <= 0L) return
        var remainingMs = computeDownloadThrottlePauseMillis(
            bytesRead = bytesRead,
            bytesPerSecLimit = limit,
            nowNanos = System.nanoTime(),
            nextSlotNanoTime = nextSlotNanoTime,
        )
        while (remainingMs > 0L && !isClosed() && !Thread.currentThread().isInterrupted) {
            val sleepMs = remainingMs.coerceAtMost(25L)
            try {
                Thread.sleep(sleepMs)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return
            }
            remainingMs -= sleepMs
        }
    }
}

@UnstableApi
internal class ThrottledMediaDataSource(
    private val upstream: DataSource,
) : DataSource {
    @Volatile
    private var closed = false

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        closed = false
        return upstream.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val limit = PlaybackBandwidthLimiter.currentLimitBytesPerSec()
        // 限速开启时把单次读取块压到 <= 16KB，让节流更平滑、seek/切集打断延迟更低。
        val effectiveLength = if (limit > 0L) length.coerceAtMost(16 * 1024) else length
        val bytesRead = upstream.read(buffer, offset, effectiveLength)
        if (bytesRead > 0) {
            PlaybackBandwidthLimiter.throttle(bytesRead) { closed }
        }
        return bytesRead
    }

    override fun getUri(): Uri? = upstream.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        closed = true
        upstream.close()
    }
}
