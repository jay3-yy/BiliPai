package com.android.purebilibili.core.util

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal const val SLOW_NETWORK_LINK_DOWNSTREAM_KBPS_THRESHOLD = 1_500
internal const val SLOW_NETWORK_SINGLE_THROUGHPUT_BPS = 150L * 1024L
internal const val SLOW_NETWORK_CONSECUTIVE_THROUGHPUT_BPS = 250L * 1024L
internal const val SLOW_NETWORK_HEALTHY_RECOVER_BPS = 600L * 1024L
internal const val SLOW_NETWORK_MIN_SAMPLE_BYTES = 128L * 1024L
internal const val SLOW_NETWORK_HOLD_DURATION_MS = 120_000L

/**
 * 弱网（含慢速 Wi-Fi）滞回状态机：
 * - 综合系统下行带宽能力、真实媒体流实测吞吐与播放期真实网络欠载卡顿；
 * - 切网、高速实测或保护窗口到期自动恢复，避免把慢网状态永久遗留到高速网络。
 */
internal class NetworkQualityGuardEngine(
    private val lowLinkKbpsThreshold: Int = SLOW_NETWORK_LINK_DOWNSTREAM_KBPS_THRESHOLD,
    private val singleSlowBps: Long = SLOW_NETWORK_SINGLE_THROUGHPUT_BPS,
    private val consecutiveSlowBps: Long = SLOW_NETWORK_CONSECUTIVE_THROUGHPUT_BPS,
    private val healthyRecoverBps: Long = SLOW_NETWORK_HEALTHY_RECOVER_BPS,
    private val minSampleBytes: Long = SLOW_NETWORK_MIN_SAMPLE_BYTES,
    private val holdDurationMs: Long = SLOW_NETWORK_HOLD_DURATION_MS,
) {
    private val lock = Any()
    private var lastNetworkKey: Any? = null
    private var lowLinkBandwidth: Boolean = false
    private var slowUntilMs: Long = 0L
    private var consecutiveSlowSamples: Int = 0

    fun updateNetworkCapabilities(
        networkKey: Any?,
        linkDownstreamBandwidthKbps: Int?,
        nowMs: Long,
    ): Boolean = synchronized(lock) {
        if (networkKey != lastNetworkKey) {
            lastNetworkKey = networkKey
            slowUntilMs = 0L
            consecutiveSlowSamples = 0
        }
        lowLinkBandwidth = linkDownstreamBandwidthKbps != null &&
            linkDownstreamBandwidthKbps in 1..lowLinkKbpsThreshold
        resolveSlowLocked(nowMs)
    }

    fun onNetworkLost(): Boolean = synchronized(lock) {
        lastNetworkKey = null
        lowLinkBandwidth = false
        slowUntilMs = 0L
        consecutiveSlowSamples = 0
        false
    }

    fun reportMeasuredThroughput(
        speedBps: Long,
        transferredBytes: Long,
        nowMs: Long,
    ): Boolean = synchronized(lock) {
        if (speedBps <= 0L || transferredBytes < minSampleBytes) {
            return resolveSlowLocked(nowMs)
        }
        when {
            speedBps >= healthyRecoverBps -> {
                consecutiveSlowSamples = 0
                slowUntilMs = 0L
            }
            speedBps < singleSlowBps -> {
                consecutiveSlowSamples = 2
                slowUntilMs = maxOf(slowUntilMs, nowMs + holdDurationMs)
            }
            speedBps < consecutiveSlowBps -> {
                consecutiveSlowSamples += 1
                if (consecutiveSlowSamples >= 2) {
                    slowUntilMs = maxOf(slowUntilMs, nowMs + holdDurationMs)
                }
            }
            else -> {
                consecutiveSlowSamples = 0
            }
        }
        resolveSlowLocked(nowMs)
    }

    fun reportPlaybackStall(nowMs: Long): Boolean = synchronized(lock) {
        slowUntilMs = maxOf(slowUntilMs, nowMs + holdDurationMs)
        resolveSlowLocked(nowMs)
    }

    fun reportPlaybackRecovered(nowMs: Long): Boolean = synchronized(lock) {
        consecutiveSlowSamples = 0
        slowUntilMs = 0L
        resolveSlowLocked(nowMs)
    }

    fun isSlowNetwork(nowMs: Long): Boolean = synchronized(lock) {
        resolveSlowLocked(nowMs)
    }

    private fun resolveSlowLocked(nowMs: Long): Boolean {
        if (slowUntilMs > 0L && nowMs >= slowUntilMs) {
            slowUntilMs = 0L
            consecutiveSlowSamples = 0
        }
        return lowLinkBandwidth || (slowUntilMs > 0L && nowMs < slowUntilMs)
    }
}

/** 进程级低网速守卫，供列表图片降质、预加载门控与播放器弱网缓冲共享。 */
internal object NetworkQualityGuard {
    private val engine = NetworkQualityGuardEngine()
    private val _slowNetworkFlow = MutableStateFlow(false)
    val slowNetworkFlow: StateFlow<Boolean> = _slowNetworkFlow.asStateFlow()

    fun isSlowNetwork(nowMs: Long = SystemClock.elapsedRealtime()): Boolean {
        val slow = engine.isSlowNetwork(nowMs)
        if (_slowNetworkFlow.value != slow) {
            _slowNetworkFlow.value = slow
        }
        return slow
    }

    fun updateNetworkCapabilities(
        networkKey: Any?,
        linkDownstreamBandwidthKbps: Int?,
        nowMs: Long = SystemClock.elapsedRealtime(),
    ) {
        _slowNetworkFlow.value = engine.updateNetworkCapabilities(
            networkKey = networkKey,
            linkDownstreamBandwidthKbps = linkDownstreamBandwidthKbps,
            nowMs = nowMs,
        )
    }

    fun onNetworkLost() {
        _slowNetworkFlow.value = engine.onNetworkLost()
    }

    fun reportMeasuredThroughput(
        speedBps: Long,
        transferredBytes: Long,
        nowMs: Long = SystemClock.elapsedRealtime(),
    ) {
        _slowNetworkFlow.value = engine.reportMeasuredThroughput(
            speedBps = speedBps,
            transferredBytes = transferredBytes,
            nowMs = nowMs,
        )
    }

    fun reportPlaybackStall(nowMs: Long = SystemClock.elapsedRealtime()) {
        _slowNetworkFlow.value = engine.reportPlaybackStall(nowMs)
    }

    fun reportPlaybackRecovered(nowMs: Long = SystemClock.elapsedRealtime()) {
        _slowNetworkFlow.value = engine.reportPlaybackRecovered(nowMs)
    }
}
