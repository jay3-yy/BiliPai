package com.android.purebilibili.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NetworkQualityGuardTest {

    @Test
    fun lowLinkBandwidthMarksSlowAndIgnoresUnknownZeroBandwidth() {
        val engine = NetworkQualityGuardEngine()
        assertFalse(engine.updateNetworkCapabilities("wifi-1", 0, nowMs = 1_000L))
        assertFalse(engine.updateNetworkCapabilities("wifi-1", 10_000, nowMs = 1_000L))
        assertTrue(engine.updateNetworkCapabilities("wifi-1", 1_200, nowMs = 2_000L))
        assertFalse(engine.updateNetworkCapabilities("wifi-1", 5_000, nowMs = 3_000L))
    }

    @Test
    fun measuredThroughputRequiresConsecutiveModerateSlowOrSingleSevereSlowAndRecoversQuickly() {
        val engine = NetworkQualityGuardEngine(holdDurationMs = 60_000L)
        engine.updateNetworkCapabilities("wifi-1", 50_000, nowMs = 0L)

        // 小块传输样本不触发误判。
        assertFalse(engine.reportMeasuredThroughput(speedBps = 50L * 1024L, transferredBytes = 16L * 1024L, nowMs = 1_000L))
        // 单次轻度偏慢（200 KB/s）不立即触发，连续两次才触发。
        assertFalse(engine.reportMeasuredThroughput(speedBps = 200L * 1024L, transferredBytes = 256L * 1024L, nowMs = 2_000L))
        assertTrue(engine.reportMeasuredThroughput(speedBps = 200L * 1024L, transferredBytes = 256L * 1024L, nowMs = 3_000L))
        // 实测高速立即解除弱网态。
        assertFalse(engine.reportMeasuredThroughput(speedBps = 800L * 1024L, transferredBytes = 256L * 1024L, nowMs = 4_000L))

        // 单次极慢（100 KB/s）立即触发，并在 TTL 到期后自动恢复。
        assertTrue(engine.reportMeasuredThroughput(speedBps = 100L * 1024L, transferredBytes = 256L * 1024L, nowMs = 10_000L))
        assertTrue(engine.isSlowNetwork(nowMs = 69_999L))
        assertFalse(engine.isSlowNetwork(nowMs = 70_000L))
    }

    @Test
    fun networkSwitchAndPlaybackRecoveryClearStaleSlowState() {
        val engine = NetworkQualityGuardEngine(holdDurationMs = 60_000L)
        engine.updateNetworkCapabilities("slow-wifi", 50_000, nowMs = 1_000L)
        assertTrue(engine.reportPlaybackStall(nowMs = 2_000L))

        // 切到另一张高速网络时立即重置旧网络的卡顿窗口。
        assertFalse(engine.updateNetworkCapabilities("fast-wifi", 50_000, nowMs = 3_000L))

        // 播放期卡顿触发后，流畅播放恢复也能解除。
        assertTrue(engine.reportPlaybackStall(nowMs = 4_000L))
        assertFalse(engine.reportPlaybackRecovered(nowMs = 5_000L))
    }

    @Test
    fun listImageQualityCapsModeratelyOnSlowNetworkWithoutOverridingDataSaverOrLowerUserChoice() {
        assertEquals(
            BiliImageQualityPolicy.HIGH_QUALITY,
            resolveEffectiveBiliListImageQuality(dataSaver = false, listQuality = 100, slowNetwork = false),
        )
        assertEquals(
            BiliImageQualityPolicy.SLOW_NETWORK_QUALITY,
            resolveEffectiveBiliListImageQuality(dataSaver = false, listQuality = 100, slowNetwork = true),
        )
        assertEquals(
            BiliImageQualityPolicy.SLOW_NETWORK_QUALITY,
            resolveEffectiveBiliListImageQuality(dataSaver = false, listQuality = 70, slowNetwork = true),
        )
        assertEquals(
            40,
            resolveEffectiveBiliListImageQuality(dataSaver = false, listQuality = 40, slowNetwork = true),
        )
        assertEquals(
            BiliImageQualityPolicy.DATA_SAVER_QUALITY,
            resolveEffectiveBiliListImageQuality(dataSaver = true, listQuality = 100, slowNetwork = true),
        )
    }
}
