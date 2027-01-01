package com.android.purebilibili.feature.video.danmaku

import android.os.Build
import com.android.purebilibili.core.ui.adaptive.DeviceThermalTier
import com.android.purebilibili.danmaku.engine.DanmakuRefreshPreference
import com.android.purebilibili.danmaku.engine.DanmakuRenderLoad
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DanmakuSurfacePolicyTest {

    @Test
    fun `enables independent SurfaceView on Android 11 to 15 during clean SurfaceView playback and disables on Android 16 plus`() {
        assertTrue(
            shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = false,
                anime4kActive = false,
                isInPipMode = false,
                sdkInt = Build.VERSION_CODES.R,
                preferCompatibleTextureSurface = false,
            )
        )
        assertTrue(
            shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = false,
                anime4kActive = false,
                isInPipMode = false,
                sdkInt = Build.VERSION_CODES.VANILLA_ICE_CREAM,
                preferCompatibleTextureSurface = false,
            )
        )
        // Android 16 (API 36) / Android 17 (API 37): avoid VulkanSurface::dequeueNativeBuffer crash on detach/rotation
        assertFalse(
            shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = false,
                anime4kActive = false,
                isInPipMode = false,
                sdkInt = Build.VERSION_CODES.BAKLAVA,
                preferCompatibleTextureSurface = false,
            )
        )
        assertFalse(
            shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = false,
                anime4kActive = false,
                isInPipMode = false,
                sdkInt = 37,
                preferCompatibleTextureSurface = false,
            )
        )
    }

    @Test
    fun `disables independent SurfaceView when incompatible with TextureView, Anime4K, PiP, or older SDK`() {
        assertFalse(
            shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = true,
                anime4kActive = false,
                isInPipMode = false,
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                preferCompatibleTextureSurface = false,
            )
        )
        assertFalse(
            shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = false,
                anime4kActive = true,
                isInPipMode = false,
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                preferCompatibleTextureSurface = false,
            )
        )
        assertFalse(
            shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = false,
                anime4kActive = false,
                isInPipMode = true,
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                preferCompatibleTextureSurface = false,
            )
        )
        assertFalse(
            shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = false,
                anime4kActive = false,
                isInPipMode = false,
                sdkInt = Build.VERSION_CODES.Q,
                preferCompatibleTextureSurface = false,
            )
        )
        assertFalse(
            shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = false,
                anime4kActive = false,
                isInPipMode = false,
                sdkInt = Build.VERSION_CODES.TIRAMISU,
                preferCompatibleTextureSurface = true,
            )
        )
    }

    @Test
    fun `fullscreen ambient glow keeps danmaku in the window drawing layer`() {
        assertFalse(
            shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = false,
                anime4kActive = false,
                isInPipMode = false,
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                preferCompatibleTextureSurface = false,
                fullscreenAmbientGlowEnabled = true,
            )
        )
    }

    @Test
    fun `letterboxed viewport disables independent SurfaceView to prevent hole-punch white bars`() {
        assertTrue(
            doesDanmakuViewportExposeLetterbox(
                viewportWidth = 2400,
                viewportHeight = 1080,
                videoWidth = 1920,
                videoHeight = 1080,
                aspectRatio = com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.FIT,
            )
        )
        assertFalse(
            doesDanmakuViewportExposeLetterbox(
                viewportWidth = 1920,
                viewportHeight = 1080,
                videoWidth = 1920,
                videoHeight = 1080,
                aspectRatio = com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.FIT,
            )
        )
        assertFalse(
            doesDanmakuViewportExposeLetterbox(
                viewportWidth = 2400,
                viewportHeight = 1080,
                videoWidth = 1920,
                videoHeight = 1080,
                aspectRatio = com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.FILL,
            )
        )
        assertFalse(
            doesDanmakuViewportExposeLetterbox(
                viewportWidth = 2400,
                viewportHeight = 1080,
                videoWidth = 1920,
                videoHeight = 1080,
                aspectRatio = com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.STRETCH,
            )
        )
        assertTrue(
            doesDanmakuViewportExposeLetterbox(
                viewportWidth = 2400,
                viewportHeight = 1080,
                videoWidth = 0,
                videoHeight = 0,
                aspectRatio = com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.FIT,
            )
        )
        assertFalse(
            shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = false,
                anime4kActive = false,
                isInPipMode = false,
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                preferCompatibleTextureSurface = false,
                fullscreenAmbientGlowEnabled = false,
                exposesLetterboxOutsideVideo = true,
            )
        )
    }

    @Test
    fun `resolves LTPO target frame rate across playback states, video fps, and thermal tiers`() {
        // Paused / hidden releases frame rate lock for LTPO idle drop
        assertEquals(
            0f,
            resolveDanmakuTargetFrameRateHz(
                videoFrameRateHz = 60f,
                playbackSpeed = 1f,
                isPlaying = false,
                thermalTier = DeviceThermalTier.NORMAL,
                pinnedDisplayRefreshRateHz = 120f,
            ),
        )
        // 24/30/60fps all use the 120Hz peak. Power saving is what locks 60Hz.
        listOf(24f, 30f, 60f).forEach { videoFps ->
            assertEquals(
                120f,
                resolveDanmakuTargetFrameRateHz(
                    videoFrameRateHz = videoFps,
                    playbackSpeed = 1f,
                    isPlaying = true,
                    thermalTier = DeviceThermalTier.NORMAL,
                    pinnedDisplayRefreshRateHz = 120f,
                ),
            )
        }
        assertEquals(
            60f,
            resolveDanmakuTargetFrameRateHz(
                videoFrameRateHz = 24f,
                playbackSpeed = 1f,
                isPlaying = true,
                thermalTier = DeviceThermalTier.NORMAL,
                pinnedDisplayRefreshRateHz = 120f,
                preference = DanmakuRefreshPreference.POWER_SAVING,
            ),
        )
        assertEquals(
            120f,
            resolveDanmakuTargetFrameRateHz(
                videoFrameRateHz = 30f,
                playbackSpeed = 1f,
                isPlaying = true,
                thermalTier = DeviceThermalTier.NORMAL,
                pinnedDisplayRefreshRateHz = 120f,
                preference = DanmakuRefreshPreference.SMOOTH,
            ),
        )
        assertEquals(
            120f,
            resolveDanmakuTargetFrameRateHz(
                videoFrameRateHz = 60f,
                playbackSpeed = 2f,
                isPlaying = true,
                thermalTier = DeviceThermalTier.NORMAL,
                pinnedDisplayRefreshRateHz = 120f,
            ),
        )
        // A user-locked 60Hz mode stays at 60Hz instead of the panel's other 120Hz mode.
        assertEquals(
            60f,
            resolveDanmakuTargetFrameRateHz(
                videoFrameRateHz = 24f,
                playbackSpeed = 1f,
                isPlaying = true,
                thermalTier = DeviceThermalTier.NORMAL,
                pinnedDisplayRefreshRateHz = 60f,
            ),
        )
        assertEquals(
            0f,
            resolveDanmakuTargetFrameRateHz(
                videoFrameRateHz = 60f,
                playbackSpeed = 1f,
                isPlaying = true,
                thermalTier = DeviceThermalTier.NORMAL,
                pinnedDisplayRefreshRateHz = 0f,
            ),
        )
        // Elevated thermal caps 30fps video to 30Hz and 60fps video to 60Hz
        assertEquals(
            30f,
            resolveDanmakuTargetFrameRateHz(
                videoFrameRateHz = 30f,
                playbackSpeed = 1f,
                isPlaying = true,
                thermalTier = DeviceThermalTier.ELEVATED,
                pinnedDisplayRefreshRateHz = 120f,
            ),
        )
        assertEquals(
            60f,
            resolveDanmakuTargetFrameRateHz(
                videoFrameRateHz = 60f,
                playbackSpeed = 1f,
                isPlaying = true,
                thermalTier = DeviceThermalTier.ELEVATED,
                pinnedDisplayRefreshRateHz = 120f,
            ),
        )
        // Critical thermal forces 30Hz cap
        assertEquals(
            30f,
            resolveDanmakuTargetFrameRateHz(
                videoFrameRateHz = 60f,
                playbackSpeed = 1f,
                isPlaying = true,
                thermalTier = DeviceThermalTier.CRITICAL,
                pinnedDisplayRefreshRateHz = 120f,
            ),
        )
    }

    @Test
    fun `auto preserves even video pacing and smooth ignores jank but respects thermal caps`() {
        fun target(
            fps: Float,
            speed: Float = 1f,
            preference: DanmakuRefreshPreference = DanmakuRefreshPreference.AUTO,
            jank: Boolean = false,
            thermal: DeviceThermalTier = DeviceThermalTier.NORMAL,
            peak: Float = 120f,
        ) = resolveDanmakuTargetFrameRateHz(
            videoFrameRateHz = fps,
            playbackSpeed = speed,
            isPlaying = true,
            thermalTier = thermal,
            pinnedDisplayRefreshRateHz = peak,
            preference = preference,
            sustainedJank = jank,
            renderLoad = DanmakuRenderLoad.SPARSE,
            supports90Hz = true,
        )

        assertEquals(90f, target(29.97f))
        assertEquals(90f, target(30f))
        assertEquals(120f, target(24f))
        assertEquals(120f, target(30f, speed = 2f))
        assertEquals(120f, target(0f))
        assertEquals(60f, target(30f, jank = true))
        assertEquals(120f, target(30f, preference = DanmakuRefreshPreference.SMOOTH, jank = true))
        assertEquals(30f, target(30f, preference = DanmakuRefreshPreference.SMOOTH, thermal = DeviceThermalTier.CRITICAL))
        assertEquals(48f, target(60f, thermal = DeviceThermalTier.ELEVATED, peak = 48f))
    }

    @Test
    fun `idle auto releases the vote even without a 90 Hz mode and explicit choices remain intact`() {
        fun rate(load: DanmakuRenderLoad, preference: DanmakuRefreshPreference) =
            resolveDanmakuTargetFrameRateHz(
                videoFrameRateHz = 30f,
                playbackSpeed = 1f,
                isPlaying = true,
                thermalTier = DeviceThermalTier.NORMAL,
                pinnedDisplayRefreshRateHz = 120f,
                preference = preference,
                renderLoad = load,
                supports90Hz = false,
            )

        assertEquals(0f, rate(DanmakuRenderLoad.IDLE, DanmakuRefreshPreference.AUTO))
        assertEquals(120f, rate(DanmakuRenderLoad.ACTIVE, DanmakuRefreshPreference.AUTO))
        assertEquals(120f, rate(DanmakuRenderLoad.SPARSE, DanmakuRefreshPreference.AUTO))
        assertEquals(60f, rate(DanmakuRenderLoad.IDLE, DanmakuRefreshPreference.POWER_SAVING))
        assertEquals(120f, rate(DanmakuRenderLoad.IDLE, DanmakuRefreshPreference.SMOOTH))
    }

    @Test
    fun `display mode lock holds briefly across pause and releases immediately on hard boundaries`() {
        val active120 = DanmakuFrameRateLockTarget(
            targetFrameRateHz = 120f,
            pinnedDisplayRefreshRateHz = 120f,
        )
        // Normal pause or brief idle gap retains the existing lock and schedules delayed release
        val pauseDecision = resolveDanmakuFrameRateLockUpdate(
            previous = active120,
            requestedTargetFrameRateHz = 0f,
            requestedPinnedDisplayRefreshRateHz = 0f,
            releaseImmediately = false,
        )
        assertEquals(active120, pauseDecision.immediateTarget)
        assertTrue(pauseDecision.shouldDelayRelease)

        // Resuming inside the hold window keeps the lock without releasing or re-locking
        val resumeDecision = resolveDanmakuFrameRateLockUpdate(
            previous = active120,
            requestedTargetFrameRateHz = 120f,
            requestedPinnedDisplayRefreshRateHz = 120f,
            releaseImmediately = false,
        )
        assertEquals(active120, resumeDecision.immediateTarget)
        assertFalse(resumeDecision.shouldDelayRelease)

        // Switching to power saving or thermal cap applies immediately without waiting
        val capDecision = resolveDanmakuFrameRateLockUpdate(
            previous = active120,
            requestedTargetFrameRateHz = 60f,
            requestedPinnedDisplayRefreshRateHz = 120f,
            releaseImmediately = false,
        )
        assertEquals(DanmakuFrameRateLockTarget(60f, 120f), capDecision.immediateTarget)
        assertFalse(capDecision.shouldDelayRelease)

        // Leaving an already-inactive lock stays released with no delay timer
        val idleDecision = resolveDanmakuFrameRateLockUpdate(
            previous = DanmakuFrameRateLockTarget(),
            requestedTargetFrameRateHz = 0f,
            requestedPinnedDisplayRefreshRateHz = 0f,
            releaseImmediately = false,
        )
        assertFalse(idleDecision.immediateTarget.isActive)
        assertFalse(idleDecision.shouldDelayRelease)

        // Backgrounding, user lock, missing player/settings, or ended/idle state release immediately
        val hardRelease = resolveDanmakuFrameRateLockUpdate(
            previous = active120,
            requestedTargetFrameRateHz = 120f,
            requestedPinnedDisplayRefreshRateHz = 120f,
            releaseImmediately = true,
        )
        assertFalse(hardRelease.immediateTarget.isActive)
        assertFalse(hardRelease.shouldDelayRelease)

        assertFalse(
            shouldReleaseDanmakuFrameRateLockImmediately(
                hasPlayer = true,
                settingsLoaded = true,
                effectiveUserLock = 0,
                hostStarted = true,
                playbackState = androidx.media3.common.Player.STATE_READY,
            )
        )
        assertTrue(
            shouldReleaseDanmakuFrameRateLockImmediately(
                hasPlayer = false,
                settingsLoaded = true,
                effectiveUserLock = 0,
                hostStarted = true,
                playbackState = androidx.media3.common.Player.STATE_READY,
            )
        )
        assertTrue(
            shouldReleaseDanmakuFrameRateLockImmediately(
                hasPlayer = true,
                settingsLoaded = false,
                effectiveUserLock = 0,
                hostStarted = true,
                playbackState = androidx.media3.common.Player.STATE_READY,
            )
        )
        assertTrue(
            shouldReleaseDanmakuFrameRateLockImmediately(
                hasPlayer = true,
                settingsLoaded = true,
                effectiveUserLock = 2,
                hostStarted = true,
                playbackState = androidx.media3.common.Player.STATE_READY,
            )
        )
        assertTrue(
            shouldReleaseDanmakuFrameRateLockImmediately(
                hasPlayer = true,
                settingsLoaded = true,
                effectiveUserLock = 0,
                hostStarted = false,
                playbackState = androidx.media3.common.Player.STATE_READY,
            )
        )
        assertTrue(
            shouldReleaseDanmakuFrameRateLockImmediately(
                hasPlayer = true,
                settingsLoaded = true,
                effectiveUserLock = 0,
                hostStarted = true,
                playbackState = androidx.media3.common.Player.STATE_ENDED,
            )
        )
        assertTrue(
            shouldReleaseDanmakuFrameRateLockImmediately(
                hasPlayer = true,
                settingsLoaded = true,
                effectiveUserLock = 0,
                hostStarted = true,
                playbackState = androidx.media3.common.Player.STATE_IDLE,
            )
        )
    }
}
