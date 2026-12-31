package com.android.purebilibili.feature.video.screen

import android.content.pm.ActivityInfo
import android.view.Surface
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhoneInWindowLandscapeRotationMotionTest {

    private val portraitWindow = Size(1080f, 2400f)
    private val inline16By9 = Rect(0f, 100f, 1080f, 708f)

    @Test
    fun defaultGateDisablesInWindowPreRotationToAvoidSystemDoubleRotation() {
        assertFalse(
            shouldUsePhoneInWindowLandscapeRotation(
                continuousFullscreenTransitionEnabled = true,
                useTabletLayout = false,
                isLandscape = false,
                isFullscreenMode = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                enterSinglePortrait = false,
                reducedMotion = false,
                surfaceTransformSupported = true,
                inlineBounds = inline16By9,
                rootSize = portraitWindow,
            ),
        )
    }

    @Test
    fun gateRequiresTextureViewPortraitPhoneAndNonReducedMotion() {
        assertTrue(
            shouldUsePhoneInWindowLandscapeRotation(
                continuousFullscreenTransitionEnabled = true,
                useTabletLayout = false,
                isLandscape = false,
                isFullscreenMode = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                enterSinglePortrait = false,
                reducedMotion = false,
                surfaceTransformSupported = true,
                inlineBounds = inline16By9,
                rootSize = portraitWindow,
                jumpcutSystemRotationSupported = true,
            ),
        )
        // HDR / SurfaceView / Anime4K 自动无损回退
        assertFalse(
            shouldUsePhoneInWindowLandscapeRotation(
                continuousFullscreenTransitionEnabled = true,
                useTabletLayout = false,
                isLandscape = false,
                isFullscreenMode = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                enterSinglePortrait = false,
                reducedMotion = false,
                surfaceTransformSupported = false,
                inlineBounds = inline16By9,
                rootSize = portraitWindow,
                jumpcutSystemRotationSupported = true,
            ),
        )
        // 减少动态效果、平板、已横屏或单视频竖屏全屏不走 90° 同窗旋转
        assertFalse(
            shouldUsePhoneInWindowLandscapeRotation(
                continuousFullscreenTransitionEnabled = true,
                useTabletLayout = false,
                isLandscape = false,
                isFullscreenMode = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                enterSinglePortrait = false,
                reducedMotion = true,
                surfaceTransformSupported = true,
                inlineBounds = inline16By9,
                rootSize = portraitWindow,
                jumpcutSystemRotationSupported = true,
            ),
        )
        assertFalse(
            shouldUsePhoneInWindowLandscapeRotation(
                continuousFullscreenTransitionEnabled = true,
                useTabletLayout = true,
                isLandscape = false,
                isFullscreenMode = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                enterSinglePortrait = false,
                reducedMotion = false,
                surfaceTransformSupported = true,
                inlineBounds = inline16By9,
                rootSize = portraitWindow,
                jumpcutSystemRotationSupported = true,
            ),
        )
        assertFalse(
            shouldUsePhoneInWindowLandscapeRotation(
                continuousFullscreenTransitionEnabled = true,
                useTabletLayout = false,
                isLandscape = false,
                isFullscreenMode = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                enterSinglePortrait = true,
                reducedMotion = false,
                surfaceTransformSupported = true,
                inlineBounds = inline16By9,
                rootSize = portraitWindow,
                jumpcutSystemRotationSupported = true,
            ),
        )
    }

    @Test
    fun rotationFrameReachesCenteredUniformLandscapeFitAtProgressOne() {
        assertEquals(
            PhoneLandscapeRotationLayerFrame.Identity,
            resolvePhoneLandscapeRotationFrame(inline16By9, portraitWindow, progress = 0f),
        )

        val end = resolvePhoneLandscapeRotationFrame(
            inlineBounds = inline16By9,
            windowSize = portraitWindow,
            progress = 1f,
            targetDegrees = resolvePhoneLandscapeRotationTargetDegrees(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE),
        )
        assertEquals(90f, end.rotationZ, 0.001f)
        // 旋转 90° 后高度变成横向宽度：1080 / 608 ≈ 1.776，缩放后完美贴满竖屏宽 1080 且高度 1918 <= 2400
        assertEquals(portraitWindow.width / inline16By9.height, end.scale, 0.001f)
        assertEquals(portraitWindow.width / 2f - inline16By9.center.x, end.translationXPx, 0.01f)
        assertEquals(portraitWindow.height / 2f - inline16By9.center.y, end.translationYPx, 0.01f)
        assertEquals(1f, end.backdropAlpha, 0.001f)
        assertEquals(0f, end.chromeAlpha, 0.001f)

        val reverseDegrees = resolvePhoneLandscapeRotationTargetDegrees(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE)
        assertEquals(-90f, reverseDegrees, 0.001f)
    }

    @Test
    fun exactOrientationLocksSingleLandscapeDirectionAndInsetAdjustsPivotAndScale() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            resolveExactPhoneLandscapeRotationOrientation(
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                currentDisplayRotation = Surface.ROTATION_0,
            ),
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
            resolveExactPhoneLandscapeRotationOrientation(
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                currentDisplayRotation = Surface.ROTATION_270,
            ),
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
            resolveExactPhoneLandscapeRotationOrientation(
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
                currentDisplayRotation = Surface.ROTATION_0,
            ),
        )

        // 含 120px 状态栏占位的外壳（总高 728 = 120 + 608），扣除 inset 后真实视频高 608，缩放与轴心精确对齐真横屏
        val boundsWithStatusBar = Rect(0f, 0f, 1080f, 728f)
        val frame = resolvePhoneLandscapeRotationFrame(
            inlineBounds = boundsWithStatusBar,
            windowSize = portraitWindow,
            progress = 1f,
            targetDegrees = 90f,
            inlineTopInsetPx = 120f,
            videoAspect = 16f / 9f,
        )
        assertTrue(frame.pivotFractionY > 0.55f)
        // 纯视频 1080x608 -> 横屏 2400x1080 内 16:9 视频宽 1920，缩放比应为 1920 / 1080 = 1.7778
        assertEquals((1080f * (16f / 9f)) / 1080f, frame.scale, 0.01f)
        assertEquals(portraitWindow.height / 2f - (120f + 608f / 2f), frame.translationYPx, 0.01f)
    }
}
