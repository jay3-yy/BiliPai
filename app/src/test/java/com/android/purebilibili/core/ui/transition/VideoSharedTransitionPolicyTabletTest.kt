package com.android.purebilibili.core.ui.transition

import androidx.compose.ui.geometry.Rect
import com.android.purebilibili.core.ui.adaptive.AdaptiveFoldPosture
import com.android.purebilibili.core.util.WindowWidthSizeClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoSharedTransitionPolicyTabletTest {

    @Test
    fun durationScalesUpOnExpandedWidth() {
        val speedSettings = VideoSharedTransitionSpeedSettings(speed = VideoSharedTransitionSpeed.STANDARD)
        val compact = resolveVideoSharedTransitionDurationMillis(
            speedSettings,
            VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.Compact)
        )
        val expanded = resolveVideoSharedTransitionDurationMillis(
            speedSettings,
            VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.Expanded)
        )
        val extraLarge = resolveVideoSharedTransitionDurationMillis(
            speedSettings,
            VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.ExtraLarge)
        )

        assertEquals(360, compact)
        assertTrue(expanded > compact, "Expanded should be slower than Compact")
        assertTrue(extraLarge > expanded, "ExtraLarge should be slower than Expanded")
    }

    @Test
    fun durationScalesDownOnFoldPosture() {
        val speedSettings = VideoSharedTransitionSpeedSettings(speed = VideoSharedTransitionSpeed.STANDARD)
        val flat = resolveVideoSharedTransitionDurationMillis(
            speedSettings,
            VideoTransitionAdaptiveInfo(
                widthSizeClass = WindowWidthSizeClass.Expanded,
                foldPosture = AdaptiveFoldPosture.Flat
            )
        )
        val book = resolveVideoSharedTransitionDurationMillis(
            speedSettings,
            VideoTransitionAdaptiveInfo(
                widthSizeClass = WindowWidthSizeClass.Expanded,
                foldPosture = AdaptiveFoldPosture.Book
            )
        )
        val tabletop = resolveVideoSharedTransitionDurationMillis(
            speedSettings,
            VideoTransitionAdaptiveInfo(
                widthSizeClass = WindowWidthSizeClass.Expanded,
                foldPosture = AdaptiveFoldPosture.Tabletop
            )
        )

        assertTrue(book < flat, "Book posture should reduce duration")
        assertTrue(tabletop < flat, "Tabletop posture should reduce duration")
        assertEquals(book, tabletop, "Book and Tabletop should share the same reduction factor")
    }

    @Test
    fun coverSharedBoundsDisabledOnFoldPosture() {
        val visualSpecFlat = resolveVideoSharedTransitionVisualSpec(
            sourceRoute = "home",
            adaptiveInfo = VideoTransitionAdaptiveInfo(foldPosture = AdaptiveFoldPosture.Flat)
        )
        val visualSpecBook = resolveVideoSharedTransitionVisualSpec(
            sourceRoute = "home",
            adaptiveInfo = VideoTransitionAdaptiveInfo(foldPosture = AdaptiveFoldPosture.Book)
        )
        val visualSpecTabletop = resolveVideoSharedTransitionVisualSpec(
            sourceRoute = "home",
            adaptiveInfo = VideoTransitionAdaptiveInfo(foldPosture = AdaptiveFoldPosture.Tabletop)
        )

        assertTrue(visualSpecFlat.useCoverSharedBounds)
        assertFalse(visualSpecBook.useCoverSharedBounds)
        assertFalse(visualSpecTabletop.useCoverSharedBounds)
    }

    @Test
    fun motionSpecInheritsAdaptiveDuration() {
        val speedSettings = VideoSharedTransitionSpeedSettings(speed = VideoSharedTransitionSpeed.STANDARD)
        val compactMotion = resolveVideoCardSharedTransitionMotionSpec(
            sourceRoute = "home",
            transitionEnabled = true,
            speedSettings = speedSettings,
            adaptiveInfo = VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.Compact)
        )
        val largeMotion = resolveVideoCardSharedTransitionMotionSpec(
            sourceRoute = "home",
            transitionEnabled = true,
            speedSettings = speedSettings,
            adaptiveInfo = VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.Large)
        )

        assertTrue(largeMotion.durationMillis > compactMotion.durationMillis)
        assertEquals(
            resolveVideoSharedTransitionDurationMillis(
                speedSettings,
                VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.Large)
            ),
            largeMotion.durationMillis
        )
    }

    @Test
    fun morphSpringResponseScaleAdaptsToLargeScreenAndFoldPosture() {
        val compact = resolveVideoCardMorphResponseScale(
            adaptiveInfo = VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.Compact),
        )
        val expanded = resolveVideoCardMorphResponseScale(
            adaptiveInfo = VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.Expanded),
        )
        val extraLarge = resolveVideoCardMorphResponseScale(
            adaptiveInfo = VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.ExtraLarge),
        )
        val tabletop = resolveVideoCardMorphResponseScale(
            adaptiveInfo = VideoTransitionAdaptiveInfo(
                widthSizeClass = WindowWidthSizeClass.Expanded,
                foldPosture = AdaptiveFoldPosture.Tabletop,
            ),
        )
        val longTravel = resolveVideoCardMorphResponseScale(
            adaptiveInfo = VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.Expanded),
            sourceBounds = Rect(0f, 0f, 220f, 180f),
            targetBounds = Rect(0f, 0f, 1280f, 800f),
            density = 1f,
        )

        assertEquals(1f, compact)
        assertTrue(expanded > compact)
        assertTrue(extraLarge > expanded)
        assertTrue(longTravel > expanded)
        assertTrue(longTravel <= 1.20f)
        assertTrue(tabletop < compact)
    }

    @Test
    fun geometryRatioDifferentiatesLargeScreenCrossWindowTravel() {
        val phoneRatio = resolveVideoSharedTransitionGeometryRatio(
            sourceBounds = Rect(0f, 0f, 180f, 160f),
            targetBounds = Rect(0f, 0f, 390f, 844f),
            density = 1f,
        )
        val tabletRatio = resolveVideoSharedTransitionGeometryRatio(
            sourceBounds = Rect(0f, 0f, 220f, 180f),
            targetBounds = Rect(0f, 0f, 1280f, 800f),
            density = 1f,
        )

        assertTrue(tabletRatio > phoneRatio)
        assertEquals(VideoHeroMotionTokens.GEOMETRY_MAX_RATIO, tabletRatio, 0.001f)
    }

    @Test
    fun heroMotionSpecPropagatesSpeedSettingsWithoutDoubleScalingAdaptiveDevices() {
        val compactInfo = VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.Compact)
        val expandedInfo = VideoTransitionAdaptiveInfo(widthSizeClass = WindowWidthSizeClass.Expanded)
        val fastDuration = resolveVideoSharedTransitionDurationMillis(
            VideoSharedTransitionSpeedSettings(VideoSharedTransitionSpeed.FAST),
            compactInfo,
        )
        val standardDuration = resolveVideoSharedTransitionDurationMillis(
            VideoSharedTransitionSpeedSettings(VideoSharedTransitionSpeed.STANDARD),
            compactInfo,
        )
        val slowDuration = resolveVideoSharedTransitionDurationMillis(
            VideoSharedTransitionSpeedSettings(VideoSharedTransitionSpeed.SLOW),
            compactInfo,
        )
        val fastSpec = resolveVideoHeroMotionSpec(fastDuration, adaptiveInfo = compactInfo)
        val standardSpec = resolveVideoHeroMotionSpec(standardDuration, adaptiveInfo = compactInfo)
        val slowSpec = resolveVideoHeroMotionSpec(slowDuration, adaptiveInfo = compactInfo)
        assertEquals(1f, standardSpec.springResponseScale, 0.001f)
        assertTrue(fastSpec.springResponseScale < standardSpec.springResponseScale)
        assertTrue(slowSpec.springResponseScale > standardSpec.springResponseScale)

        // 大屏标准档时长已含 widthFactor，换算 springResponseScale 时不得重复放大。
        val expandedStandardDuration = resolveVideoSharedTransitionDurationMillis(
            VideoSharedTransitionSpeedSettings(VideoSharedTransitionSpeed.STANDARD),
            expandedInfo,
        )
        val expandedSpec = resolveVideoHeroMotionSpec(expandedStandardDuration, adaptiveInfo = expandedInfo)
        val expectedDeviceScale = resolveVideoCardMorphResponseScale(adaptiveInfo = expandedInfo)
        assertEquals(expectedDeviceScale, expandedSpec.springResponseScale, 0.001f)
    }
}
