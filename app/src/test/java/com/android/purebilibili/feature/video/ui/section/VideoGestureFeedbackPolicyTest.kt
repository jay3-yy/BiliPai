package com.android.purebilibili.feature.video.ui.section

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.ui.AppTopTabPresentation
import com.android.purebilibili.feature.video.ui.components.GesturePercentTransitionDirection
import com.android.purebilibili.feature.video.ui.components.resolveGesturePercentTransitionDirection
import com.android.purebilibili.feature.video.ui.components.shouldTriggerGesturePercentHaptic
import com.android.purebilibili.feature.video.ui.gesture.glassDigitBlurFactor
import com.android.purebilibili.feature.video.ui.gesture.glassIncomingDigitAlpha
import com.android.purebilibili.feature.video.ui.gesture.resolveGlassDigitRollDecision
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoGestureFeedbackPolicyTest {
    @Test
    fun timeAndSpeedRespectSignedValuesAndRapidDirectionChanges() {
        val hour = resolveGlassDigitRollDecision(3599L, 3600L, 80L, false)
        assertEquals(1, hour.direction)
        assertEquals(0f, hour.initialProgress)
        assertEquals(-1, resolveGlassDigitRollDecision(-5L, -6L, 80L, false).direction)
        val faster = resolveGlassDigitRollDecision(100L, 125L, 80L, false, unitsPerStep = 100L)
        assertEquals(0f, faster.initialProgress)
        val reverse = resolveGlassDigitRollDecision(125L, 100L, 16L, false, unitsPerStep = 100L)
        assertEquals(-1, reverse.direction)
        assertEquals(1f, glassIncomingDigitAlpha(reverse.initialProgress))
    }


    @Test
    fun `resolveGestureIndicatorLabel returns brightness label`() {
        assertEquals("亮度", resolveGestureIndicatorLabel(VideoGestureMode.Brightness))
    }

    @Test
    fun `resolveGestureIndicatorLabel returns volume label`() {
        assertEquals("音量", resolveGestureIndicatorLabel(VideoGestureMode.Volume))
    }

    @Test
    fun `resolveGestureIndicatorLabel returns empty for non level mode`() {
        assertEquals("", resolveGestureIndicatorLabel(VideoGestureMode.Seek))
    }

    @Test
    fun `resolveGestureLevelIconStyle maps three distinct themes`() {
        assertEquals(
            GestureLevelIconStyle.Md3,
            resolveGestureLevelIconStyle(AppTopTabPresentation.MATERIAL_UNDERLINE)
        )
        assertEquals(
            GestureLevelIconStyle.Ios,
            resolveGestureLevelIconStyle(AppTopTabPresentation.MOVING_CAPSULE)
        )
        assertEquals(
            GestureLevelIconStyle.Miuix,
            resolveGestureLevelIconStyle(AppTopTabPresentation.TONAL_CAPSULE)
        )
    }

    @Test
    fun `resolveGestureDisplayIcon maps brightness level for md3`() {
        assertEquals(
            Icons.Filled.BrightnessLow,
            resolveGestureDisplayIcon(
                mode = VideoGestureMode.Brightness,
                percent = 0.2f,
                fallbackIcon = null,
                iconStyle = GestureLevelIconStyle.Md3
            )
        )
        assertEquals(
            Icons.Filled.BrightnessMedium,
            resolveGestureDisplayIcon(
                mode = VideoGestureMode.Brightness,
                percent = 0.52f,
                fallbackIcon = null,
                iconStyle = GestureLevelIconStyle.Md3
            )
        )
        assertEquals(
            Icons.Filled.BrightnessHigh,
            resolveGestureDisplayIcon(
                mode = VideoGestureMode.Brightness,
                percent = 0.92f,
                fallbackIcon = null,
                iconStyle = GestureLevelIconStyle.Md3
            )
        )
    }

    @Test
    fun `resolveGestureDisplayIcon maps volume level for md3`() {
        assertEquals(
            Icons.AutoMirrored.Filled.VolumeOff,
            resolveGestureDisplayIcon(
                mode = VideoGestureMode.Volume,
                percent = 0f,
                fallbackIcon = null,
                iconStyle = GestureLevelIconStyle.Md3
            )
        )
        assertEquals(
            Icons.AutoMirrored.Filled.VolumeMute,
            resolveGestureDisplayIcon(
                mode = VideoGestureMode.Volume,
                percent = 0.2f,
                fallbackIcon = null,
                iconStyle = GestureLevelIconStyle.Md3
            )
        )
        assertEquals(
            Icons.AutoMirrored.Filled.VolumeDown,
            resolveGestureDisplayIcon(
                mode = VideoGestureMode.Volume,
                percent = 0.5f,
                fallbackIcon = null,
                iconStyle = GestureLevelIconStyle.Md3
            )
        )
        assertEquals(
            Icons.AutoMirrored.Filled.VolumeUp,
            resolveGestureDisplayIcon(
                mode = VideoGestureMode.Volume,
                percent = 0.9f,
                fallbackIcon = null,
                iconStyle = GestureLevelIconStyle.Md3
            )
        )
    }

    @Test
    fun `resolveGestureDisplayIcon maps miuix volume and brightness ladders`() {
        assertEquals(
            Icons.AutoMirrored.Filled.VolumeOff,
            resolveVolumeGestureIcon(
                percent = 0f,
                iconStyle = GestureLevelIconStyle.Miuix
            )
        )
        assertEquals(
            Icons.AutoMirrored.Filled.VolumeUp,
            resolveVolumeGestureIcon(
                percent = 0.9f,
                iconStyle = GestureLevelIconStyle.Miuix
            )
        )
        assertEquals(
            Icons.Filled.Brightness4,
            resolveBrightnessGestureIcon(
                percent = 0.1f,
                iconStyle = GestureLevelIconStyle.Miuix
            )
        )
        assertEquals(
            Icons.Filled.Brightness7,
            resolveBrightnessGestureIcon(
                percent = 0.9f,
                iconStyle = GestureLevelIconStyle.Miuix
            )
        )
    }

    @Test
    fun `resolveGestureDisplayIcon falls back for unsupported mode`() {
        assertEquals(
            Icons.Filled.BrightnessHigh,
            resolveGestureDisplayIcon(
                mode = VideoGestureMode.Seek,
                percent = 0.5f,
                fallbackIcon = null,
                iconStyle = GestureLevelIconStyle.Md3
            )
        )
    }

    @Test
    fun `shouldTriggerFullscreenBySwipe follows default direction`() {
        assertEquals(
            true,
            shouldTriggerFullscreenBySwipe(
                isFullscreen = false,
                reverseGesture = false,
                totalDragDistanceY = -80f,
                thresholdPx = 50f
            )
        )
        assertEquals(
            true,
            shouldTriggerFullscreenBySwipe(
                isFullscreen = true,
                reverseGesture = false,
                totalDragDistanceY = 80f,
                thresholdPx = 50f
            )
        )
    }

    @Test
    fun `shouldTriggerFullscreenBySwipe supports reverse direction`() {
        assertEquals(
            true,
            shouldTriggerFullscreenBySwipe(
                isFullscreen = false,
                reverseGesture = true,
                totalDragDistanceY = 80f,
                thresholdPx = 50f
            )
        )
        assertEquals(
            true,
            shouldTriggerFullscreenBySwipe(
                isFullscreen = true,
                reverseGesture = true,
                totalDragDistanceY = -80f,
                thresholdPx = 50f
            )
        )
    }

    @Test
    fun disabledStoryEntryKeepsVerticalSwipeInSingleVideoPlayer() {
        assertEquals(
            false,
            shouldEnterPortraitFullscreenBySwipe(
                isFullscreen = false,
                isPortraitFullscreen = false,
                isVerticalVideo = true,
                isPortraitOrientation = true,
                videoPageStoryEnabled = false,
            )
        )
    }

    @Test
    fun `shouldEnterPortraitFullscreenBySwipe only routes inline portrait vertical videos to portrait fullscreen`() {
        assertEquals(
            true,
            shouldEnterPortraitFullscreenBySwipe(
                isFullscreen = false,
                isPortraitFullscreen = false,
                isVerticalVideo = true,
                isPortraitOrientation = true,
            )
        )
        assertEquals(
            false,
            shouldEnterPortraitFullscreenBySwipe(
                isFullscreen = false,
                isPortraitFullscreen = false,
                isVerticalVideo = false,
                isPortraitOrientation = true,
            )
        )
        assertEquals(
            false,
            shouldEnterPortraitFullscreenBySwipe(
                isFullscreen = true,
                isPortraitFullscreen = false,
                isVerticalVideo = true,
                isPortraitOrientation = true,
            )
        )
        assertEquals(
            false,
            shouldEnterPortraitFullscreenBySwipe(
                isFullscreen = false,
                isPortraitFullscreen = true,
                isVerticalVideo = true,
                isPortraitOrientation = true,
            )
        )
        assertEquals(
            false,
            shouldEnterPortraitFullscreenBySwipe(
                isFullscreen = false,
                isPortraitFullscreen = false,
                isVerticalVideo = true,
                isPortraitOrientation = false,
            )
        )
    }

    @Test
    fun `resolveVerticalGestureMode uses portrait swipe setting for upward entry`() {
        assertEquals(
            VideoGestureMode.SwipeToFullscreen,
            resolveVerticalGestureMode(
                isFullscreen = false,
                isSwipeUp = true,
                startX = 500f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = true,
                centerSwipeToFullscreenEnabled = false
            )
        )
    }

    @Test
    fun `resolveVerticalGestureMode keeps edge volume brightness ahead of portrait fullscreen`() {
        assertEquals(
            VideoGestureMode.Brightness,
            resolveVerticalGestureMode(
                isFullscreen = false,
                isSwipeUp = true,
                startX = 120f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = true,
                centerSwipeToFullscreenEnabled = false
            )
        )
        assertEquals(
            VideoGestureMode.Volume,
            resolveVerticalGestureMode(
                isFullscreen = false,
                isSwipeUp = true,
                startX = 920f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = true,
                centerSwipeToFullscreenEnabled = false
            )
        )
    }

    @Test
    fun `resolveVerticalGestureMode uses center setting in fullscreen independently`() {
        assertEquals(
            VideoGestureMode.SwipeToFullscreen,
            resolveVerticalGestureMode(
                isFullscreen = true,
                isSwipeUp = false,
                startX = 500f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = false,
                centerSwipeToFullscreenEnabled = true
            )
        )
    }

    @Test
    fun `resolveVerticalGestureMode returns none when center swipe disabled`() {
        assertEquals(
            VideoGestureMode.None,
            resolveVerticalGestureMode(
                isFullscreen = true,
                isSwipeUp = false,
                startX = 500f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = false,
                centerSwipeToFullscreenEnabled = false
            )
        )
    }

    @Test
    fun `resolveVerticalGestureMode disables brightness volume when setting off`() {
        assertEquals(
            VideoGestureMode.None,
            resolveVerticalGestureMode(
                isFullscreen = true,
                isSwipeUp = false,
                startX = 120f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = false,
                centerSwipeToFullscreenEnabled = false,
                slideVolumeBrightnessEnabled = false
            )
        )
        assertEquals(
            VideoGestureMode.None,
            resolveVerticalGestureMode(
                isFullscreen = true,
                isSwipeUp = false,
                startX = 920f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = false,
                centerSwipeToFullscreenEnabled = false,
                slideVolumeBrightnessEnabled = false
            )
        )
    }

    @Test
    fun `shouldShowDanmakuLayers respects pip no danmaku setting`() {
        assertEquals(
            true,
            shouldShowDanmakuLayers(
                isInPipMode = true,
                danmakuEnabled = true,
                isPortraitFullscreen = false,
                pipNoDanmakuEnabled = false,
                hostLifecycleStarted = true
            )
        )
        assertEquals(
            false,
            shouldShowDanmakuLayers(
                isInPipMode = true,
                danmakuEnabled = true,
                isPortraitFullscreen = false,
                pipNoDanmakuEnabled = true,
                hostLifecycleStarted = true
            )
        )
        assertEquals(
            false,
            shouldShowDanmakuLayers(
                isInPipMode = false,
                danmakuEnabled = false,
                isPortraitFullscreen = false,
                pipNoDanmakuEnabled = false,
                hostLifecycleStarted = true
            )
        )
    }

    @Test
    fun `resolveGesturePercentTransitionDirection follows value delta`() {
        assertEquals(
            GesturePercentTransitionDirection.Increase,
            resolveGesturePercentTransitionDirection(previousPercent = 40, currentPercent = 41)
        )
        assertEquals(
            GesturePercentTransitionDirection.Decrease,
            resolveGesturePercentTransitionDirection(previousPercent = 41, currentPercent = 40)
        )
        assertEquals(
            GesturePercentTransitionDirection.None,
            resolveGesturePercentTransitionDirection(previousPercent = 40, currentPercent = 40)
        )
    }

    @Test
    fun `shouldTriggerGesturePercentHaptic only ticks crossed steps and endpoints`() {
        assertFalse(shouldTriggerGesturePercentHaptic(previousPercent = 41, currentPercent = 42))
        assertTrue(shouldTriggerGesturePercentHaptic(previousPercent = 44, currentPercent = 45))
        assertTrue(shouldTriggerGesturePercentHaptic(previousPercent = 46, currentPercent = 45))
        assertTrue(shouldTriggerGesturePercentHaptic(previousPercent = 98, currentPercent = 100))
        assertTrue(shouldTriggerGesturePercentHaptic(previousPercent = 2, currentPercent = 0))
    }

    @Test
    fun `resolveGestureLevelOverlayVisualPolicy returns warm accent for brightness`() {
        val policy = resolveGestureLevelOverlayVisualPolicy(
            mode = VideoGestureMode.Brightness,
            percent = 0.3f
        )

        assertEquals(Color(0xFFFFD54F), policy.accentColor)
        // Scrim must stay opaque enough for white text over bright video frames.
        assertTrue(policy.containerAlpha >= 0.70f)
    }

    @Test
    fun `resolveGestureLevelOverlayVisualPolicy returns cool accent for volume`() {
        val policy = resolveGestureLevelOverlayVisualPolicy(
            mode = VideoGestureMode.Volume,
            percent = 0.8f
        )

        assertEquals(Color(0xFF80DEEA), policy.accentColor)
        assertTrue(policy.glowAlpha > 0.3f)
        assertTrue(policy.containerAlpha >= 0.70f)
    }

    @Test
    fun `resolveGestureRenderProgress clamps to safe range`() {
        assertEquals(0f, resolveGestureRenderProgress(-0.3f))
        assertEquals(0.6f, resolveGestureRenderProgress(0.6f))
        assertEquals(1f, resolveGestureRenderProgress(1.4f))
    }

    @Test
    fun `resolveVerticalGestureMode honors reverseGesture for portrait swipe entry`() {
        assertEquals(
            VideoGestureMode.SwipeToFullscreen,
            resolveVerticalGestureMode(
                isFullscreen = false,
                isSwipeUp = false,
                startX = 500f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = true,
                centerSwipeToFullscreenEnabled = false,
                reverseGesture = true,
            )
        )
        assertEquals(
            VideoGestureMode.None,
            resolveVerticalGestureMode(
                isFullscreen = false,
                isSwipeUp = true,
                startX = 500f,
                leftZoneEnd = 300f,
                rightZoneStart = 700f,
                portraitSwipeToFullscreenEnabled = true,
                centerSwipeToFullscreenEnabled = false,
                reverseGesture = true,
            )
        )
    }

    @Test
    fun `resolveVerticalLevelGestureHeightPx floors inline viewport without shrinking fullscreen`() {
        assertEquals(660f, resolveVerticalLevelGestureHeightPx(containerHeightPx = 420f, minBaselinePx = 660f))
        assertEquals(1080f, resolveVerticalLevelGestureHeightPx(containerHeightPx = 1080f, minBaselinePx = 660f))
        assertEquals(1f, resolveVerticalLevelGestureHeightPx(containerHeightPx = 0f, minBaselinePx = 0f))
    }

    @Test
    fun `resolvePortraitSwipeDownMinimizeHintFraction tracks downward drag only when eligible`() {
        assertEquals(
            0.5f,
            resolvePortraitSwipeDownMinimizeHintFraction(
                enabled = true,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                reverseGesture = false,
                totalDragDistanceY = 32f,
                thresholdPx = 64f,
            )
        )
        assertEquals(
            0f,
            resolvePortraitSwipeDownMinimizeHintFraction(
                enabled = true,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                reverseGesture = false,
                totalDragDistanceY = -40f,
                thresholdPx = 64f,
            )
        )
        assertEquals(
            0f,
            resolvePortraitSwipeDownMinimizeHintFraction(
                enabled = true,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                reverseGesture = true,
                totalDragDistanceY = 80f,
                thresholdPx = 64f,
            )
        )
        assertEquals(
            0f,
            resolvePortraitSwipeDownMinimizeHintFraction(
                enabled = true,
                isFullscreen = true,
                isPortraitFullscreen = false,
                isInPipMode = false,
                reverseGesture = false,
                totalDragDistanceY = 80f,
                thresholdPx = 64f,
            )
        )
    }

    @Test
    fun `shouldActivatePinchOverTwoFingerSpeed prevents slight finger spread from hijacking speed slide`() {
        assertTrue(
            shouldActivatePinchOverTwoFingerSpeed(
                pinchDeltaPx = 25f,
                panDistancePx = 50f,
                touchSlopPx = 24f,
                speedCompeting = false,
            )
        )
        assertFalse(
            shouldActivatePinchOverTwoFingerSpeed(
                pinchDeltaPx = 26f,
                panDistancePx = 60f,
                touchSlopPx = 24f,
                speedCompeting = true,
            )
        )
        assertTrue(
            shouldActivatePinchOverTwoFingerSpeed(
                pinchDeltaPx = 40f,
                panDistancePx = 20f,
                touchSlopPx = 24f,
                speedCompeting = true,
            )
        )
    }

    @Test
    fun `resolveGlassScrollingTickSpec illuminates left ticks dims right ticks and hides out of span`() {
        val leftActive = com.android.purebilibili.feature.video.ui.gesture.resolveGlassScrollingTickSpec(
            index = 8,
            tickCount = 21,
            progress = 0.5f,
        )
        val rightInactive = com.android.purebilibili.feature.video.ui.gesture.resolveGlassScrollingTickSpec(
            index = 12,
            tickCount = 21,
            progress = 0.5f,
        )
        val outOfSpan = com.android.purebilibili.feature.video.ui.gesture.resolveGlassScrollingTickSpec(
            index = 20,
            tickCount = 21,
            progress = 0.5f,
        )
        assertTrue(leftActive.visible)
        assertEquals(1f, leftActive.activeWeight)
        assertTrue(leftActive.normalizedOffset < 0f)
        assertTrue(rightInactive.visible)
        assertEquals(0f, rightInactive.activeWeight)
        assertTrue(rightInactive.normalizedOffset > 0f)
        assertFalse(outOfSpan.visible)
        assertEquals(0f, outOfSpan.alpha)
        assertTrue(leftActive.displayAlpha(0.58f) > rightInactive.displayAlpha(0.58f))
        assertEquals(0f, outOfSpan.displayAlpha(0.58f))
    }

    @Test
    fun `resolveGlassScrollingTickSpec aligns 4 ticks per side and boundary emptiness at 0 11 18 51 72 91 and 100`() {
        val tickCount = com.android.purebilibili.feature.video.ui.gesture.GLASS_TICK_RULER_COUNT
        fun visibleSpecs(progress: Float) = (0 until tickCount).map {
            com.android.purebilibili.feature.video.ui.gesture.resolveGlassScrollingTickSpec(
                index = it,
                tickCount = tickCount,
                progress = progress,
            )
        }.filter { it.visible }

        val atZero = visibleSpecs(0f)
        assertTrue(atZero.none { it.normalizedOffset < -0.001f })
        val rightAtZero = atZero.filter { it.normalizedOffset > 0.01f }
        assertEquals(4, rightAtZero.size)
        assertTrue(rightAtZero.first().alpha > rightAtZero.last().alpha)
        assertTrue(rightAtZero.last().isMajor)
        assertTrue(rightAtZero.last().heightFraction > rightAtZero.first().heightFraction)
        val minorTicksAtZero = rightAtZero.filterNot { it.isMajor }
        assertEquals(3, minorTicksAtZero.size)
        assertTrue(minorTicksAtZero.first().heightFraction > minorTicksAtZero.last().heightFraction)

        val atFull = visibleSpecs(1f)
        assertTrue(atFull.none { it.normalizedOffset > 0.001f })
        val leftAtFull = atFull.filter { it.normalizedOffset < -0.01f }
        assertEquals(4, leftAtFull.size)
        assertTrue(leftAtFull.all { it.activeWeight > 0.95f })

        // 11 has 3 left ticks (0, 5, 10) and 4 right ticks (15, 20, 25, 30).
        val at11 = visibleSpecs(0.11f)
        assertEquals(3, at11.count { it.normalizedOffset < -0.01f })
        assertEquals(4, at11.count { it.normalizedOffset > 0.01f })

        // 18, 51, 72 fill both sides (~4-5 ticks per side depending on fractional 5-unit phase).
        for (p in listOf(0.18f, 0.51f, 0.72f)) {
            val specs = visibleSpecs(p).filter { it.alpha > 0.01f }
            assertTrue(specs.count { it.normalizedOffset < -0.01f } in 4..5)
            assertTrue(specs.count { it.normalizedOffset > 0.01f } in 4..5)
        }

        // 91 fills left side and leaves only 2 right ticks (95, 100).
        val at91 = visibleSpecs(0.91f).filter { it.alpha > 0.01f }
        assertTrue(at91.count { it.normalizedOffset < -0.01f } in 4..5)
        assertEquals(2, at91.count { it.normalizedOffset > 0.01f })
    }

    @Test
    fun `resolveGlassScrollingTickSpec keeps alpha continuous across center needle without flicker dip`() {
        val tickCount = com.android.purebilibili.feature.video.ui.gesture.GLASS_TICK_RULER_COUNT
        // Sweep progress smoothly across tick index 10 (0.50f) through the inner core (|offset| <= 0.30):
        // alpha must remain 1.0 throughout with zero drop/cliff near center.
        val sampleProgresses = listOf(0.46f, 0.48f, 0.495f, 0.50f, 0.505f, 0.52f, 0.54f)
        for (p in sampleProgresses) {
            val tick = com.android.purebilibili.feature.video.ui.gesture.resolveGlassScrollingTickSpec(
                index = 10,
                tickCount = tickCount,
                progress = p,
            )
            assertTrue(tick.visible)
            assertEquals(1f, tick.alpha, 0.0001f)
        }
        // Color weight switches right around the center needle (not prematurely on inactive side).
        val justRight = com.android.purebilibili.feature.video.ui.gesture.resolveGlassScrollingTickSpec(
            index = 10,
            tickCount = tickCount,
            progress = 0.48f,
        )
        val justLeft = com.android.purebilibili.feature.video.ui.gesture.resolveGlassScrollingTickSpec(
            index = 10,
            tickCount = tickCount,
            progress = 0.52f,
        )
        assertEquals(0f, justRight.activeWeight, 0.0001f)
        assertEquals(1f, justLeft.activeWeight, 0.0001f)
    }

    @Test
    fun `resolveGlassScrollingTickSpec distinguishes major and minor ticks with center proximity lift`() {
        val tickCount = com.android.purebilibili.feature.video.ui.gesture.GLASS_TICK_RULER_COUNT
        val majorTick = com.android.purebilibili.feature.video.ui.gesture.resolveGlassScrollingTickSpec(
            index = 8,
            tickCount = tickCount,
            progress = 0.40f,
        )
        val minorNearCenter = com.android.purebilibili.feature.video.ui.gesture.resolveGlassScrollingTickSpec(
            index = 9,
            tickCount = tickCount,
            progress = 0.45f,
        )
        val minorAwayFromCenter = com.android.purebilibili.feature.video.ui.gesture.resolveGlassScrollingTickSpec(
            index = 9,
            tickCount = tickCount,
            progress = 0.30f,
        )

        assertTrue(majorTick.isMajor)
        assertFalse(minorNearCenter.isMajor)
        assertTrue(majorTick.heightFraction > minorNearCenter.heightFraction)
        assertTrue(minorNearCenter.centerProximity > minorAwayFromCenter.centerProximity)
        assertTrue(minorNearCenter.heightFraction > minorAwayFromCenter.heightFraction)
    }

    @Test
    fun `resolveGlassDigitRollDecision keeps blur roll active during fine and rapid drags and respects reduceMotion`() {
        val slowUp = resolveGlassDigitRollDecision(
            previousValue = 72,
            currentValue = 73,
            elapsedMs = 80L,
            reduceMotion = false,
        )
        assertEquals(1, slowUp.direction)
        assertTrue(slowUp.shouldAnimate)
        assertEquals(0f, slowUp.initialProgress, 0.0001f)

        val slowDown = resolveGlassDigitRollDecision(
            previousValue = 73,
            currentValue = 72,
            elapsedMs = 80L,
            reduceMotion = false,
        )
        assertEquals(-1, slowDown.direction)
        assertTrue(slowDown.shouldAnimate)
        assertEquals(0f, slowDown.initialProgress, 0.0001f)

        val rapidDrag = resolveGlassDigitRollDecision(
            previousValue = 40,
            currentValue = 41,
            elapsedMs = 16L,
            reduceMotion = false,
        )
        assertEquals(1, rapidDrag.direction)
        assertTrue(rapidDrag.shouldAnimate)
        assertEquals(1f, glassIncomingDigitAlpha(rapidDrag.initialProgress))
        assertTrue(rapidDrag.initialProgress < 1f)

        val reverse = resolveGlassDigitRollDecision(100, 99, elapsedMs = 16L, reduceMotion = false)
        assertEquals(-1, reverse.direction)
        assertEquals(1f, glassIncomingDigitAlpha(reverse.initialProgress))
        assertTrue(reverse.initialProgress < 1f)

        val jump = resolveGlassDigitRollDecision(9, 12, elapsedMs = 80L, reduceMotion = false)
        assertEquals(1f, glassIncomingDigitAlpha(jump.initialProgress))
        assertEquals(0f, glassIncomingDigitAlpha(slowUp.initialProgress))
        assertTrue(glassIncomingDigitAlpha(0.3f) in 0.1f..0.9f)
        assertEquals(1f, glassIncomingDigitAlpha(1f))

        val reduced = resolveGlassDigitRollDecision(
            previousValue = 72,
            currentValue = 73,
            elapsedMs = 120L,
            reduceMotion = true,
        )
        assertFalse(reduced.shouldAnimate)
    }

    @Test
    fun `rapid digits remain blurred at full opacity and settle independently of travel`() {
        val rapid = resolveGlassDigitRollDecision(49, 50, elapsedMs = 16L, reduceMotion = false)
        val start = rapid.initialProgress
        assertEquals(1f, glassIncomingDigitAlpha(start))
        val peak = glassDigitBlurFactor(start, 0f)
        assertTrue(peak >= 0.6f)
        val halfway = glassDigitBlurFactor(start, 0.5f)
        assertTrue(halfway > 0f && halfway < peak)
        assertEquals(0f, glassDigitBlurFactor(start, 1f))
        assertEquals(0f, glassDigitBlurFactor(0f, 1f))
    }

    @Test
    fun `resolveGlassVolumeIconLevel maps 0 low medium and high icon tiers`() {
        assertEquals(
            com.android.purebilibili.feature.video.ui.gesture.GlassVolumeIconLevel.Muted,
            com.android.purebilibili.feature.video.ui.gesture.resolveGlassVolumeIconLevel(0),
        )
        assertEquals(
            com.android.purebilibili.feature.video.ui.gesture.GlassVolumeIconLevel.Low,
            com.android.purebilibili.feature.video.ui.gesture.resolveGlassVolumeIconLevel(11),
        )
        assertEquals(
            com.android.purebilibili.feature.video.ui.gesture.GlassVolumeIconLevel.Low,
            com.android.purebilibili.feature.video.ui.gesture.resolveGlassVolumeIconLevel(18),
        )
        assertEquals(
            com.android.purebilibili.feature.video.ui.gesture.GlassVolumeIconLevel.Medium,
            com.android.purebilibili.feature.video.ui.gesture.resolveGlassVolumeIconLevel(51),
        )
        assertEquals(
            com.android.purebilibili.feature.video.ui.gesture.GlassVolumeIconLevel.High,
            com.android.purebilibili.feature.video.ui.gesture.resolveGlassVolumeIconLevel(65),
        )
    }

    @Test
    fun `resolveFineScrubFilmstripSinkDp reclaims track and hidden bottom controls space`() {
        assertEquals(
            androidx.compose.ui.unit.Dp(51f),
            com.android.purebilibili.feature.video.ui.overlay.resolveFineScrubFilmstripSinkDp(
                baseHeightDp = androidx.compose.ui.unit.Dp(14f),
                hiddenBottomControlsHeightDp = androidx.compose.ui.unit.Dp(41f),
            ),
        )
        assertEquals(
            androidx.compose.ui.unit.Dp(0f),
            com.android.purebilibili.feature.video.ui.overlay.resolveFineScrubFilmstripSinkDp(
                baseHeightDp = androidx.compose.ui.unit.Dp(2f),
                hiddenBottomControlsHeightDp = androidx.compose.ui.unit.Dp(0f),
            ),
        )
    }

    @Test
    fun `releasing temporary long press speed does not emit manual speed feedback`() {
        val session = LongPressSlideSpeedSessionState(initialSpeed = 2.0f, initialObservedSpeed = 1.0f)
        session.hasObservedInitialManualSpeed = true
        session.lastObservedManualSpeed = 1.0f

        session.onLongPressStart(appliedSpeed = 2.0f, nowMs = 100L)
        assertEquals(
            ManualSpeedFeedbackDecision.SuppressWhileLongPressing,
            resolveManualSpeedFeedbackDecision(
                hasObservedInitial = session.hasObservedInitialManualSpeed,
                isLongPressing = true,
                longPressSpeedLocked = false,
                observedSpeed = 2.0f,
                lastObservedManualSpeed = session.lastObservedManualSpeed,
                suppressedTransientSpeed = session.suppressedTransientSpeed,
            ),
        )

        session.onLongPressEnd(restoredSpeed = 1.0f)
        // Even if ExoPlayer emits 1-frame stale 2.0f right after release, do not show manual feedback.
        assertEquals(
            ManualSpeedFeedbackDecision.IgnoreStaleLongPressSpeed,
            resolveManualSpeedFeedbackDecision(
                hasObservedInitial = session.hasObservedInitialManualSpeed,
                isLongPressing = false,
                longPressSpeedLocked = false,
                observedSpeed = 2.0f,
                lastObservedManualSpeed = session.lastObservedManualSpeed,
                suppressedTransientSpeed = session.suppressedTransientSpeed,
            ),
        )
        // Once restored to 1.0f, stays silent.
        assertEquals(
            ManualSpeedFeedbackDecision.NoChange,
            resolveManualSpeedFeedbackDecision(
                hasObservedInitial = session.hasObservedInitialManualSpeed,
                isLongPressing = false,
                longPressSpeedLocked = false,
                observedSpeed = 1.0f,
                lastObservedManualSpeed = session.lastObservedManualSpeed,
                suppressedTransientSpeed = session.suppressedTransientSpeed,
            ),
        )
        session.suppressedTransientSpeed = null
        // Subsequent real manual change shows feedback.
        assertEquals(
            ManualSpeedFeedbackDecision.ShowFeedback,
            resolveManualSpeedFeedbackDecision(
                hasObservedInitial = session.hasObservedInitialManualSpeed,
                isLongPressing = false,
                longPressSpeedLocked = false,
                observedSpeed = 1.5f,
                lastObservedManualSpeed = session.lastObservedManualSpeed,
                suppressedTransientSpeed = session.suppressedTransientSpeed,
            ),
        )
    }

    @Test
    fun `long press slide preserves high configured base speed above 5x in continuous and preset modes`() {
        val noOpHaptic = object : androidx.compose.ui.hapticfeedback.HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: androidx.compose.ui.hapticfeedback.HapticFeedbackType) = Unit
        }
        val continuousSession = LongPressSlideSpeedSessionState(initialSpeed = 6.0f, initialObservedSpeed = 1.0f)
        continuousSession.onLongPressStart(appliedSpeed = 6.0f, nowMs = 0L)
        var currentSpeed = 6.0f
        var appliedSpeed = 6.0f
        // 在死区内轻微滑动不应把 6.0x 截断回 5.0x
        continuousSession.handleHorizontalSlide(
            mode = com.android.purebilibili.core.store.LongPressSpeedSlideMode.CONTINUOUS,
            baseSpeed = 6.0f,
            currentSpeed = currentSpeed,
            accumulatedDragXPx = 5f,
            deadzonePx = 18f,
            continuousStepPx = 6f,
            presetStepPx = 44f,
            nowMs = 100L,
            haptic = noOpHaptic,
            onSpeedChanged = { currentSpeed = it },
            applySpeed = { appliedSpeed = it },
        )
        assertEquals(6.0f, currentSpeed, 0.001f)
        assertEquals(6.0f, appliedSpeed, 0.001f)

        // 向右继续滑动仍维持上限 6.0x，而不是掉回 5.0x
        continuousSession.handleHorizontalSlide(
            mode = com.android.purebilibili.core.store.LongPressSpeedSlideMode.CONTINUOUS,
            baseSpeed = 6.0f,
            currentSpeed = currentSpeed,
            accumulatedDragXPx = 40f,
            deadzonePx = 18f,
            continuousStepPx = 6f,
            presetStepPx = 44f,
            nowMs = 200L,
            haptic = noOpHaptic,
            onSpeedChanged = { currentSpeed = it },
            applySpeed = { appliedSpeed = it },
        )
        assertEquals(6.0f, currentSpeed, 0.001f)

        // 档位模式下起点为 6.0x，未跨出一档时不掉到 5.0x，向左跨一档切到 5.0x
        val presetSession = LongPressSlideSpeedSessionState(initialSpeed = 6.0f, initialObservedSpeed = 1.0f)
        presetSession.onLongPressStart(appliedSpeed = 6.0f, nowMs = 0L)
        var presetSpeed = 6.0f
        presetSession.handleHorizontalSlide(
            mode = com.android.purebilibili.core.store.LongPressSpeedSlideMode.PRESETS,
            baseSpeed = 6.0f,
            currentSpeed = presetSpeed,
            accumulatedDragXPx = 10f,
            deadzonePx = 18f,
            continuousStepPx = 6f,
            presetStepPx = 44f,
            nowMs = 100L,
            haptic = noOpHaptic,
            onSpeedChanged = { presetSpeed = it },
            applySpeed = { },
        )
        assertEquals(6.0f, presetSpeed, 0.001f)

        presetSession.handleHorizontalSlide(
            mode = com.android.purebilibili.core.store.LongPressSpeedSlideMode.PRESETS,
            baseSpeed = 6.0f,
            currentSpeed = presetSpeed,
            accumulatedDragXPx = -50f,
            deadzonePx = 18f,
            continuousStepPx = 6f,
            presetStepPx = 44f,
            nowMs = 200L,
            haptic = noOpHaptic,
            onSpeedChanged = { presetSpeed = it },
            applySpeed = { },
        )
        assertEquals(5.0f, presetSpeed, 0.001f)
    }

    @Test
    fun `applyPlayerPinchRubberBandScale damps overshoot below 1x and above 5x`() {
        val belowOne = applyPlayerPinchRubberBandScale(currentScale = 1.0f, zoomFactor = 0.8f)
        assertTrue(belowOne in 0.86f..0.99f)
        val clampedFloor = applyPlayerPinchRubberBandScale(currentScale = 0.86f, zoomFactor = 0.5f)
        assertEquals(0.86f, clampedFloor, 0.001f)

        val aboveFive = applyPlayerPinchRubberBandScale(currentScale = 5.0f, zoomFactor = 1.1f)
        assertTrue(aboveFive in 5.01f..5.35f)
        val clampedCeiling = applyPlayerPinchRubberBandScale(currentScale = 5.35f, zoomFactor = 1.5f)
        assertEquals(5.35f, clampedCeiling, 0.001f)
    }
}
