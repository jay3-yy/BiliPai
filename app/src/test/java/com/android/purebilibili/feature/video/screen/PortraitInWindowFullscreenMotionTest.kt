package com.android.purebilibili.feature.video.screen

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.android.purebilibili.feature.video.ui.section.shouldReuseExistingPortraitSurfaceFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortraitInWindowFullscreenMotionTest {

    @Test
    fun `enter frame uses uniform scale with viewport clip rect and finishes at identity`() {
        val inlineBounds = Rect(left = 0f, top = 120f, right = 1080f, bottom = 1080f)
        val windowSize = Size(width = 1080f, height = 2400f)

        val start = resolvePortraitFullscreenEnterFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 0f,
            reducedMotion = false,
            videoAspect = 16f / 9f,
        )
        assertEquals(1f, start.scaleX, 0.001f)
        assertEquals(start.scaleX, start.scaleY, 0.001f)
        assertEquals(0f, start.translationXPx, 0.001f)
        assertEquals(600f - 1200f, start.translationYPx, 0.001f)
        assertTrue(start.clip)
        assertTrue(start.cornerRadiusDp > 0f)
        val clipRect = requireNotNull(start.clipRect)
        assertEquals(960f, clipRect.height, 0.5f)
        assertEquals(1080f, clipRect.width, 0.5f)

        val verticalStart = resolvePortraitFullscreenEnterFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 0f,
            reducedMotion = false,
            videoAspect = 9f / 16f,
        )
        assertEquals(verticalStart.scaleX, verticalStart.scaleY, 0.001f)
        assertEquals((960f * 9f / 16f) / 1080f, verticalStart.scaleX, 0.001f)

        val end = resolvePortraitFullscreenEnterFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 1f,
            reducedMotion = false,
            videoAspect = 16f / 9f,
        )
        assertEquals(PortraitFullscreenLayerFrame.Identity, end)
    }

    @Test
    fun `exit frame uses uniform scale without stretching and settles back into inline slot`() {
        val inlineBounds = Rect(left = 0f, top = 120f, right = 1080f, bottom = 1080f)
        val windowSize = Size(width = 1080f, height = 2400f)

        val landscapeStart = resolvePortraitFullscreenExitFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 0f,
            reducedMotion = false,
            videoAspect = 16f / 9f,
        )
        assertEquals(1f, landscapeStart.scaleX, 0.001f)
        assertEquals(landscapeStart.scaleX, landscapeStart.scaleY, 0.001f)
        assertEquals(0f, landscapeStart.translationXPx, 0.001f)
        assertEquals(1200f - 600f, landscapeStart.translationYPx, 0.001f)
        assertFalse(landscapeStart.clip)

        val verticalStart = resolvePortraitFullscreenExitFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 0f,
            reducedMotion = false,
            videoAspect = 9f / 16f,
        )
        assertEquals(verticalStart.scaleX, verticalStart.scaleY, 0.001f)
        assertEquals(1080f / (960f * 9f / 16f), verticalStart.scaleX, 0.001f)

        val end = resolvePortraitFullscreenExitFrame(
            inlineBounds = inlineBounds,
            windowSize = windowSize,
            progress = 1f,
            reducedMotion = false,
            videoAspect = 16f / 9f,
        )
        assertEquals(PortraitFullscreenLayerFrame.Identity, end)
    }

    @Test
    fun `exit backdrop alpha fades out symmetrically and stays zero when reduced motion or idle`() {
        assertEquals(
            1f,
            resolvePortraitFullscreenExitBackdropAlpha(
                direction = PortraitFullscreenMorphDirection.Exiting,
                progress = 0f,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            0.5f,
            resolvePortraitFullscreenExitBackdropAlpha(
                direction = PortraitFullscreenMorphDirection.Exiting,
                progress = 0.5f,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            0f,
            resolvePortraitFullscreenExitBackdropAlpha(
                direction = PortraitFullscreenMorphDirection.Exiting,
                progress = 1f,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            0f,
            resolvePortraitFullscreenExitBackdropAlpha(
                direction = PortraitFullscreenMorphDirection.Exiting,
                progress = 0f,
                reducedMotion = true,
            ),
            0.001f,
        )
        assertEquals(
            0f,
            resolvePortraitFullscreenExitBackdropAlpha(
                direction = PortraitFullscreenMorphDirection.Entering,
                progress = 0f,
                reducedMotion = false,
            ),
            0.001f,
        )
    }

    @Test
    fun `reduced motion disables geometric transform and reveals chrome immediately`() {
        val inlineBounds = Rect(left = 0f, top = 120f, right = 1080f, bottom = 1080f)
        val windowSize = Size(width = 1080f, height = 2400f)

        assertEquals(
            PortraitFullscreenLayerFrame.Identity,
            resolvePortraitFullscreenEnterFrame(inlineBounds, windowSize, 0.25f, reducedMotion = true),
        )
        assertEquals(
            PortraitFullscreenLayerFrame.Identity,
            resolvePortraitFullscreenExitFrame(inlineBounds, windowSize, 0.25f, reducedMotion = true),
        )
        assertEquals(
            1f,
            resolvePortraitFullscreenEnterChromeAlpha(
                direction = PortraitFullscreenMorphDirection.Entering,
                progress = 0f,
                reducedMotion = true,
            ),
            0.001f,
        )
        assertEquals(
            1f,
            resolvePortraitFullscreenExitChromeAlpha(
                direction = PortraitFullscreenMorphDirection.Exiting,
                progress = 0f,
                reducedMotion = true,
            ),
            0.001f,
        )
    }

    @Test
    fun `chrome alpha stays hidden during initial morph and fades in on tail half`() {
        assertEquals(
            0f,
            resolvePortraitFullscreenEnterChromeAlpha(
                direction = PortraitFullscreenMorphDirection.Entering,
                progress = 0.2f,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertTrue(
            resolvePortraitFullscreenEnterChromeAlpha(
                direction = PortraitFullscreenMorphDirection.Entering,
                progress = 0.65f,
                reducedMotion = false,
            ) in 0.4f..0.6f,
        )
        assertEquals(
            0f,
            resolvePortraitFullscreenExitChromeAlpha(
                direction = PortraitFullscreenMorphDirection.Exiting,
                progress = 0.1f,
                reducedMotion = false,
            ),
            0.001f,
        )
        assertEquals(
            1f,
            resolvePortraitFullscreenExitChromeAlpha(
                direction = PortraitFullscreenMorphDirection.Exiting,
                progress = 1f,
                reducedMotion = false,
            ),
            0.001f,
        )
    }

    @Test
    fun `animation policy blocks direct entry initial frame and unsupported HDR surface transforms`() {
        val inlineBounds = Rect(left = 0f, top = 120f, right = 1080f, bottom = 1080f)
        val rootSize = Size(width = 1080f, height = 2400f)

        assertFalse(
            shouldAnimatePortraitInWindowFullscreen(
                enabled = true,
                previousPortraitFullscreen = null,
                isPortraitFullscreen = true,
                reducedMotion = false,
                surfaceTransformSupported = true,
                inlineBounds = inlineBounds,
                rootSize = rootSize,
            )
        )
        assertFalse(
            shouldAnimatePortraitInWindowFullscreen(
                enabled = true,
                previousPortraitFullscreen = false,
                isPortraitFullscreen = true,
                reducedMotion = false,
                surfaceTransformSupported = false,
                inlineBounds = inlineBounds,
                rootSize = rootSize,
            )
        )
        assertTrue(
            shouldAnimatePortraitInWindowFullscreen(
                enabled = true,
                previousPortraitFullscreen = false,
                isPortraitFullscreen = true,
                reducedMotion = false,
                surfaceTransformSupported = true,
                inlineBounds = inlineBounds,
                rootSize = rootSize,
            )
        )
    }

    @Test
    fun `layer phase resolves Start on first transition frame before LaunchedEffect begins`() {
        assertEquals(
            PortraitFullscreenLayerPhase.Start,
            resolvePortraitFullscreenLayerPhase(
                transitionEnabled = true,
                surfaceTransformSupported = true,
                reducedMotion = false,
                previousPortraitFullscreen = false,
                direction = PortraitFullscreenMorphDirection.None,
                targetPortraitFullscreen = true,
            )
        )
        assertEquals(
            PortraitFullscreenLayerPhase.Identity,
            resolvePortraitFullscreenLayerPhase(
                transitionEnabled = true,
                surfaceTransformSupported = false,
                reducedMotion = false,
                previousPortraitFullscreen = false,
                direction = PortraitFullscreenMorphDirection.None,
                targetPortraitFullscreen = true,
            )
        )
    }

    @Test
    fun `host policy enables only for phone shared-player portrait experience outside PiP and landscape`() {
        assertTrue(
            shouldEnablePortraitInWindowFullscreenHost(
                portraitExperienceEnabled = true,
                useTabletLayout = false,
                useSharedPortraitPlayer = true,
                isInPipMode = false,
                isLandscapeFullscreen = false,
            )
        )
        assertFalse(
            shouldEnablePortraitInWindowFullscreenHost(
                portraitExperienceEnabled = true,
                useTabletLayout = true,
                useSharedPortraitPlayer = true,
                isInPipMode = false,
                isLandscapeFullscreen = false,
            )
        )
        assertFalse(
            shouldEnablePortraitInWindowFullscreenHost(
                portraitExperienceEnabled = true,
                useTabletLayout = false,
                useSharedPortraitPlayer = true,
                isInPipMode = true,
                isLandscapeFullscreen = false,
            )
        )
    }

    @Test
    fun `shared surface frame reuse requires matching player reference and media`() {
        val player = java.lang.reflect.Proxy.newProxyInstance(
            androidx.media3.common.Player::class.java.classLoader,
            arrayOf(androidx.media3.common.Player::class.java),
        ) { _, _, _ -> null } as androidx.media3.common.Player
        val otherPlayer = java.lang.reflect.Proxy.newProxyInstance(
            androidx.media3.common.Player::class.java.classLoader,
            arrayOf(androidx.media3.common.Player::class.java),
        ) { _, _, _ -> null } as androidx.media3.common.Player

        assertTrue(
            shouldReuseExistingPortraitSurfaceFrame(
                viewPlayer = player,
                targetPlayer = player,
                matchesCurrentMedia = true,
            )
        )
        assertFalse(
            shouldReuseExistingPortraitSurfaceFrame(
                viewPlayer = otherPlayer,
                targetPlayer = player,
                matchesCurrentMedia = true,
            )
        )
        assertFalse(
            shouldReuseExistingPortraitSurfaceFrame(
                viewPlayer = player,
                targetPlayer = player,
                matchesCurrentMedia = false,
            )
        )
        assertFalse(
            shouldReuseExistingPortraitSurfaceFrame(
                viewPlayer = null,
                targetPlayer = player,
                matchesCurrentMedia = true,
            )
        )
    }
}
