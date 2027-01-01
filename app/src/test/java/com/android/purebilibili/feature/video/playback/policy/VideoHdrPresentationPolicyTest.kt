package com.android.purebilibili.feature.video.playback.policy

import androidx.media3.common.C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoHdrPresentationPolicyTest {

    @Test
    fun recognizesPqAndHlgAsHdrColorTransfers() {
        assertTrue(isHdrColorTransfer(C.COLOR_TRANSFER_ST2084))
        assertTrue(isHdrColorTransfer(C.COLOR_TRANSFER_HLG))
        assertFalse(isHdrColorTransfer(C.COLOR_TRANSFER_SDR))
        assertFalse(isHdrColorTransfer(0))
    }

    @Test
    fun sdrOrDisabledSofteningLeavesHeadroomAndDanmakuUnchanged() {
        val sdr = resolveVideoHdrPresentationState(
            isHdrContent = false,
            controlsVisible = true,
            danmakuVisible = true,
        )
        assertEquals(0f, sdr.desiredHdrHeadroom, 0.001f)
        assertEquals(1f, sdr.danmakuBrightnessFactor, 0.001f)

        val disabled = resolveVideoHdrPresentationState(
            isHdrContent = true,
            controlsVisible = true,
            danmakuVisible = true,
            softenEnabled = false,
        )
        assertEquals(0f, disabled.desiredHdrHeadroom, 0.001f)
        assertEquals(1f, disabled.danmakuBrightnessFactor, 0.001f)
    }

    @Test
    fun hdrSoftensDanmakuAndReleasesHeadroomDuringPureCinemaPlayback() {
        val withDanmaku = resolveVideoHdrPresentationState(
            isHdrContent = true,
            controlsVisible = false,
            danmakuVisible = true,
        )
        assertTrue(withDanmaku.danmakuBrightnessFactor < 1f)
        assertTrue(withDanmaku.desiredHdrHeadroom > 1f)

        val pureCinema = resolveVideoHdrPresentationState(
            isHdrContent = true,
            controlsVisible = false,
            danmakuVisible = false,
        )
        assertEquals(0f, pureCinema.desiredHdrHeadroom, 0.001f)
        assertEquals(1f, pureCinema.danmakuBrightnessFactor, 0.001f)

        val controlsAndDanmaku = resolveVideoHdrPresentationState(
            isHdrContent = true,
            controlsVisible = true,
            danmakuVisible = true,
        )
        assertEquals(1.6f, controlsAndDanmaku.desiredHdrHeadroom, 0.001f)
        assertEquals(0.78f, controlsAndDanmaku.danmakuBrightnessFactor, 0.001f)

        val controlsOnly = resolveVideoHdrPresentationState(
            isHdrContent = true,
            controlsVisible = true,
            danmakuVisible = false,
        )
        assertEquals(1.8f, controlsOnly.desiredHdrHeadroom, 0.001f)
        assertEquals(1f, controlsOnly.danmakuBrightnessFactor, 0.001f)
    }

    @Test
    fun staleOwnerReleaseDoesNotClearNewActivePageHeadroom() {
        val coordinator = WindowHdrHeadroomCoordinator<Any>()
        val window = Any()
        val oldPage = Any()
        val newPage = Any()
        var appliedHeadroom = 0f

        coordinator.apply(window, oldPage, 1.6f) { _, value -> appliedHeadroom = value }
        assertEquals(1.6f, appliedHeadroom, 0.001f)

        // 新页面先接管窗口 headroom，随后旧页面 onDispose 释放：不得把新页面 headroom 清零
        coordinator.apply(window, newPage, 2.5f) { _, value -> appliedHeadroom = value }
        coordinator.release(window, oldPage) { _, value -> appliedHeadroom = value }
        assertEquals(2.5f, appliedHeadroom, 0.001f)

        // 新页面自身退出时正常恢复 0f
        coordinator.release(window, newPage) { _, value -> appliedHeadroom = value }
        assertEquals(0f, appliedHeadroom, 0.001f)
    }
}
