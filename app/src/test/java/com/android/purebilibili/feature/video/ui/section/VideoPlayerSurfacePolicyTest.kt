package com.android.purebilibili.feature.video.ui.section

import android.view.SurfaceView
import android.view.TextureView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.ui.PlayerView
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoPlayerSurfacePolicyTest {

    @Test
    fun freeDragNeedsAnActualOutputOrHandoffFrameBeforeUncoveringVideo() {
        assertFalse(canRevealFreeDragOutput(true, true, false, false))
        assertTrue(canRevealFreeDragOutput(true, true, false, true))
        assertTrue(canRevealFreeDragOutput(true, true, true, false))
        assertFalse(canRevealFreeDragOutput(false, true, true, true))
        assertTrue(canRevealFreeDragOutput(true, false, false, false))
    }

    @Test
    fun freeDragPreparesInlineSdrOutputWithoutChangingOtherPlaybackModes() {
        fun request(free: Boolean = true, portrait: Boolean = false, audio: Boolean = false, anime: Boolean = false) =
            shouldPrepareFreeDragTexture(free, portrait, audio, anime)
        assertTrue(request())
        assertFalse(request(free = false))
        assertFalse(request(portrait = true))
        assertFalse(request(audio = true))
        assertFalse(request(anime = true))
        for (hdr in listOf(false, true)) {
            assertEquals(!hdr, shouldUseTextureSurfaceForFlip(
                isFlippedHorizontal = false,
                isFlippedVertical = false,
                navigationTransformEnabled = request(),
                requiresHdrSurfaceOutput = hdr,
                preferCompatibleTextureSurface = false,
            ))
        }
    }

    @Test
    fun `flip disabled keeps default surface type`() {
        assertFalse(
            shouldUseTextureSurfaceForFlip(
                isFlippedHorizontal = false,
                isFlippedVertical = false,
                preferCompatibleTextureSurface = false,
            )
        )
    }

    @Test
    fun `horizontal flip requires texture surface`() {
        assertTrue(
            shouldUseTextureSurfaceForFlip(
                isFlippedHorizontal = true,
                isFlippedVertical = false,
                preferCompatibleTextureSurface = false,
            )
        )
    }

    @Test
    fun `vertical flip requires texture surface`() {
        assertTrue(
            shouldUseTextureSurfaceForFlip(
                isFlippedHorizontal = false,
                isFlippedVertical = true,
                preferCompatibleTextureSurface = false,
            )
        )
    }

    @Test
    fun `live back preview requires texture surface`() {
        assertTrue(
            shouldUseTextureSurfaceForFlip(
                isFlippedHorizontal = false,
                isFlippedVertical = false,
                liveBackPreview = true,
                preferCompatibleTextureSurface = false,
            )
        )
    }

    @Test
    fun `navigation transform requires texture surface before back starts`() {
        assertTrue(
            shouldUseTextureSurfaceForFlip(
                isFlippedHorizontal = false,
                isFlippedVertical = false,
                navigationTransformEnabled = true,
                preferCompatibleTextureSurface = false,
            )
        )
    }

    @Test
    fun `hdr output forces surface view even when navigation transform is enabled`() {
        assertFalse(
            shouldUseTextureSurfaceForFlip(
                isFlippedHorizontal = false,
                isFlippedVertical = false,
                navigationTransformEnabled = true,
                requiresHdrSurfaceOutput = true,
                preferCompatibleTextureSurface = true,
            )
        )
        // 请求翻转也不能让 HDR 输出降为纹理合成的 SDR。
        assertFalse(
            shouldUseTextureSurfaceForFlip(
                isFlippedHorizontal = true,
                isFlippedVertical = false,
                navigationTransformEnabled = true,
                requiresHdrSurfaceOutput = true,
                preferCompatibleTextureSurface = true,
            )
        )
        assertFalse(
            shouldUseTextureSurfaceForFlip(
                isFlippedHorizontal = false,
                isFlippedVertical = true,
                liveBackPreview = true,
                requiresHdrSurfaceOutput = true,
                preferCompatibleTextureSurface = true,
            )
        )
    }

    @Test
    fun `live surface switch gates navigation texture request`() {
        assertTrue(
            resolveNavigationLiveSurfaceTextureEnabled(
                cardTransitionEnabled = true,
                liveSurfaceCardTransitionEnabled = true,
            )
        )
        assertFalse(
            resolveNavigationLiveSurfaceTextureEnabled(
                cardTransitionEnabled = true,
                liveSurfaceCardTransitionEnabled = false,
            )
        )
        assertFalse(
            resolveNavigationLiveSurfaceTextureEnabled(
                cardTransitionEnabled = false,
                liveSurfaceCardTransitionEnabled = true,
            )
        )
    }

    @Test
    fun `live player shared element never attaches under hdr`() {
        assertTrue(
            resolveAllowLivePlayerSharedElementForMorph(
                cardTransitionEnabled = true,
                liveSurfaceCardTransitionEnabled = true,
                requiresHdrSurfaceOutput = false,
            )
        )
        assertFalse(
            resolveAllowLivePlayerSharedElementForMorph(
                cardTransitionEnabled = true,
                liveSurfaceCardTransitionEnabled = true,
                requiresHdrSurfaceOutput = true,
            )
        )
        assertFalse(
            resolveAllowLivePlayerSharedElementForMorph(
                cardTransitionEnabled = true,
                liveSurfaceCardTransitionEnabled = false,
            )
        )
    }

    @Test
    fun `hdr surface required for quality 125 126 and pq hlg transfer`() {
        assertTrue(requiresHdrSurfaceOutput(currentQualityId = 125))
        assertTrue(requiresHdrSurfaceOutput(currentQualityId = 126))
        assertTrue(requiresHdrSurfaceOutput(currentQualityId = 129))
        assertTrue(requiresHdrSurfaceOutput(currentQualityId = 80, colorTransfer = 6))
        assertTrue(requiresHdrSurfaceOutput(currentQualityId = 80, colorTransfer = 7))
        assertFalse(requiresHdrSurfaceOutput(currentQualityId = 80, colorTransfer = 0))
        assertFalse(requiresHdrSurfaceOutput(currentQualityId = 120, colorTransfer = 0))
    }

    @Test
    fun `player surface stays hidden until smooth reveal starts`() {
        val spec = resolveVideoPlayerSurfaceRevealSpec(
            forceCoverDuringReturnAnimation = false,
            shouldKeepCoverForManualStart = false,
            hasStartedSmoothReveal = false
        )

        assertEquals(0f, spec.alpha)
    }

    @Test
    fun `player surface animates to fully visible when smooth reveal starts`() {
        val spec = resolveVideoPlayerSurfaceRevealSpec(
            forceCoverDuringReturnAnimation = false,
            shouldKeepCoverForManualStart = false,
            hasStartedSmoothReveal = true
        )

        assertEquals(1f, spec.alpha)
    }

    @Test
    fun `forced return and manual start keep player surface hidden`() {
        val forcedReturnSpec = resolveVideoPlayerSurfaceRevealSpec(
            forceCoverDuringReturnAnimation = true,
            shouldKeepCoverForManualStart = false,
            hasStartedSmoothReveal = true
        )
        val manualStartSpec = resolveVideoPlayerSurfaceRevealSpec(
            forceCoverDuringReturnAnimation = false,
            shouldKeepCoverForManualStart = true,
            hasStartedSmoothReveal = true
        )

        assertEquals(0f, forcedReturnSpec.alpha)
        assertEquals(0f, manualStartSpec.alpha)
    }

    @Test
    fun `inline player view stays visible under manual start cover`() {
        // CoverFirst 只叠封面，不得 INVISIBLE PlayerView，否则首帧事件永不触发。
        assertTrue(
            shouldShowInlinePlayerView(
                isPortraitFullscreen = false,
                forceCoverDuringReturnAnimation = false,
                shouldKeepCoverForManualStart = true
            )
        )
        assertTrue(
            shouldShowInlinePlayerView(
                isPortraitFullscreen = false,
                forceCoverDuringReturnAnimation = false,
                shouldKeepCoverForManualStart = false
            )
        )
        assertFalse(
            shouldShowInlinePlayerView(
                isPortraitFullscreen = false,
                forceCoverDuringReturnAnimation = true,
                shouldKeepCoverForManualStart = false
            )
        )
    }

    @Test
    fun `collection switch waits when success arrives before paused player output`() {
        assertEquals(
            MediaSwitchSurfaceRebindAction.WAIT_FOR_OUTPUT,
            resolveMediaSwitchSurfaceRebindAction(
                hasSuccessPlaybackIdentity = true,
                shouldBindInlinePlayerView = true,
                isInPipMode = false,
                hasPlayerView = true,
                mediaItemCount = 0
            )
        )
    }

    @Test
    fun `collection switch rebinds once player view and media item are ready`() {
        assertEquals(
            MediaSwitchSurfaceRebindAction.REBIND,
            resolveMediaSwitchSurfaceRebindAction(
                hasSuccessPlaybackIdentity = true,
                shouldBindInlinePlayerView = true,
                isInPipMode = false,
                hasPlayerView = true,
                mediaItemCount = 1
            )
        )
    }

    @Test
    fun `collection switch surface recovery skips pip and stale success`() {
        assertEquals(
            MediaSwitchSurfaceRebindAction.SKIP,
            resolveMediaSwitchSurfaceRebindAction(
                hasSuccessPlaybackIdentity = true,
                shouldBindInlinePlayerView = true,
                isInPipMode = true,
                hasPlayerView = true,
                mediaItemCount = 1
            )
        )
        assertEquals(
            MediaSwitchSurfaceRebindAction.SKIP,
            resolveMediaSwitchSurfaceRebindAction(
                hasSuccessPlaybackIdentity = false,
                shouldBindInlinePlayerView = true,
                isInPipMode = false,
                hasPlayerView = true,
                mediaItemCount = 1
            )
        )
    }

    @Test
    fun `collection switch retries surface when ready playback still has no first frame`() {
        assertTrue(
            shouldRetryMediaSwitchSurfaceRebind(
                hasRenderedFirstFrame = false,
                shouldBindInlinePlayerView = true,
                isInPipMode = false,
                hasPlayerView = true,
                playWhenReady = true,
                playbackState = Player.STATE_READY
            )
        )
    }

    @Test
    fun `collection switch stops surface retries after frame or outside active host`() {
        assertFalse(
            shouldRetryMediaSwitchSurfaceRebind(
                hasRenderedFirstFrame = true,
                shouldBindInlinePlayerView = true,
                isInPipMode = false,
                hasPlayerView = true,
                playWhenReady = true,
                playbackState = Player.STATE_READY
            )
        )
        assertFalse(
            shouldRetryMediaSwitchSurfaceRebind(
                hasRenderedFirstFrame = false,
                shouldBindInlinePlayerView = true,
                isInPipMode = true,
                hasPlayerView = true,
                playWhenReady = true,
                playbackState = Player.STATE_READY
            )
        )
        assertFalse(
            shouldRetryMediaSwitchSurfaceRebind(
                hasRenderedFirstFrame = false,
                shouldBindInlinePlayerView = true,
                isInPipMode = false,
                hasPlayerView = true,
                playWhenReady = false,
                playbackState = Player.STATE_READY
            )
        )
        assertFalse(
            shouldRetryMediaSwitchSurfaceRebind(
                hasRenderedFirstFrame = false,
                shouldBindInlinePlayerView = true,
                isInPipMode = false,
                hasPlayerView = true,
                playWhenReady = true,
                playbackState = Player.STATE_BUFFERING
            )
        )
    }

    @Test
    fun `surface rebind skips on timeout error and avoids redundant clear before reasserting`() {
        assertEquals(
            PlayerSurfaceRebindMode.SKIP_AFTER_TIMEOUT_ERROR,
            resolvePlayerSurfaceRebindMode(
                playerViewAlreadyBoundToPlayer = true,
                hasPlayerTimeoutError = true,
            )
        )
        assertEquals(
            PlayerSurfaceRebindMode.ASSIGN_PLAYER_TO_VIEW,
            resolvePlayerSurfaceRebindMode(
                playerViewAlreadyBoundToPlayer = false,
                hasPlayerTimeoutError = false,
            )
        )
        assertEquals(
            PlayerSurfaceRebindMode.REASSERT_VIDEO_SURFACE,
            resolvePlayerSurfaceRebindMode(
                playerViewAlreadyBoundToPlayer = true,
                hasPlayerTimeoutError = false,
            )
        )
    }

    @Test
    fun `rebindPlayerSurfaceIfNeeded skips surface detach when player hit timeout error`() {
        val playerView = mockk<PlayerView>(relaxed = true)
        val surfaceView = mockk<SurfaceView>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        val timeoutError = PlaybackException(
            "Unexpected runtime error",
            IllegalStateException("Detaching surface timed out."),
            PlaybackException.ERROR_CODE_TIMEOUT,
        )
        every { playerView.player } returns player
        every { playerView.videoSurfaceView } returns surfaceView
        every { player.playerError } returns timeoutError

        rebindPlayerSurfaceIfNeeded(playerView = playerView, player = player, sdkInt = 36)

        verify(exactly = 0) { player.clearVideoSurfaceView(any()) }
        verify(exactly = 0) { player.setVideoSurfaceView(any()) }
        verify(exactly = 0) { playerView.player = any() }
    }

    @Test
    fun `rebindPlayerSurfaceIfNeeded reasserts surface directly without null detach on same view`() {
        val playerView = mockk<PlayerView>(relaxed = true)
        val surfaceView = mockk<SurfaceView>(relaxed = true)
        val textureView = mockk<TextureView>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        every { player.playerError } returns null
        every { player.videoSize } returns VideoSize.UNKNOWN

        every { playerView.player } returns player
        every { playerView.videoSurfaceView } returns surfaceView
        rebindPlayerSurfaceIfNeeded(playerView = playerView, player = player, sdkInt = 36)
        verify(exactly = 0) { player.clearVideoSurfaceView(any()) }
        verify(exactly = 0) { playerView.player = null }
        verify(exactly = 1) { player.setVideoSurfaceView(surfaceView) }

        every { playerView.videoSurfaceView } returns textureView
        rebindPlayerSurfaceIfNeeded(playerView = playerView, player = player, sdkInt = 36)
        verify(exactly = 0) { player.clearVideoTextureView(any()) }
        verify(exactly = 0) { playerView.player = null }
        verify(exactly = 1) { player.setVideoTextureView(textureView) }
    }

    @Test
    fun `rebindPlayerSurfaceIfNeeded delegates initial attachment to playerView without duplicate set`() {
        val playerView = mockk<PlayerView>(relaxed = true)
        val surfaceView = mockk<SurfaceView>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        every { player.playerError } returns null
        every { player.videoSize } returns VideoSize.UNKNOWN
        every { playerView.player } returns null
        every { playerView.videoSurfaceView } returns surfaceView

        rebindPlayerSurfaceIfNeeded(playerView = playerView, player = player, sdkInt = 36)

        verify(exactly = 0) { player.clearVideoSurfaceView(any()) }
        verify(exactly = 1) { playerView.player = player }
        verify(exactly = 0) { player.setVideoSurfaceView(any()) }
    }

    @Test
    fun `in-window fullscreen rebuilds SurfaceView for HDR Dolby Vision without touching SDR or phones`() {
        // 平板同窗全屏 + 杜比视界/HDR (SurfaceView)：随全屏状态切换 key，避免 SurfaceControl 停留在旧分栏尺寸。
        assertFalse(
            resolveSurfaceViewFullscreenRebuildKey(
                useTextureSurface = false,
                isInWindowFullscreenHost = true,
                companionFillsWindow = null,
                isFullscreen = false,
            )
        )
        assertTrue(
            resolveSurfaceViewFullscreenRebuildKey(
                useTextureSurface = false,
                isInWindowFullscreenHost = true,
                companionFillsWindow = null,
                isFullscreen = true,
            )
        )
        // 伴随分栏 + SurfaceView：仅在伴随宿主真正占满窗口时切换 key，不抢在 AwaitingPane 前重建。
        assertFalse(
            resolveSurfaceViewFullscreenRebuildKey(
                useTextureSurface = false,
                isInWindowFullscreenHost = true,
                companionFillsWindow = false,
                isFullscreen = true,
            )
        )
        assertTrue(
            resolveSurfaceViewFullscreenRebuildKey(
                useTextureSurface = false,
                isInWindowFullscreenHost = true,
                companionFillsWindow = true,
                isFullscreen = true,
            )
        )
        // SDR (TextureView) 与手机旋转全屏均不触发额外重建。
        assertFalse(
            resolveSurfaceViewFullscreenRebuildKey(
                useTextureSurface = true,
                isInWindowFullscreenHost = true,
                companionFillsWindow = null,
                isFullscreen = true,
            )
        )
        assertFalse(
            resolveSurfaceViewFullscreenRebuildKey(
                useTextureSurface = false,
                isInWindowFullscreenHost = false,
                companionFillsWindow = null,
                isFullscreen = true,
            )
        )
        // 手机竖屏同窗全屏 + SurfaceView：进入/退出全屏随宿主状态重建 PlayerView，
        // 避免复用 BLAST SurfaceControl 停留在旧内联区域或退出时裁切。
        assertFalse(
            resolveSurfaceViewFullscreenRebuildKey(
                useTextureSurface = false,
                isInWindowFullscreenHost = false,
                companionFillsWindow = null,
                isFullscreen = false,
                isPortraitWindow = true,
            )
        )
        assertTrue(
            resolveSurfaceViewFullscreenRebuildKey(
                useTextureSurface = false,
                isInWindowFullscreenHost = false,
                companionFillsWindow = null,
                isFullscreen = true,
                isPortraitWindow = true,
            )
        )
        assertFalse(
            resolveSurfaceViewFullscreenRebuildKey(
                useTextureSurface = true,
                isInWindowFullscreenHost = false,
                companionFillsWindow = null,
                isFullscreen = true,
                isPortraitWindow = true,
            )
        )
    }
}
