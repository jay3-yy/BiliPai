package com.android.purebilibili.core.ui.transition

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationReturnLandingTest {
    @Test
    fun landingPressureCompressesAndReleasesWithoutStartingASecondBounce() {
        val animation = TargetBasedAnimation(
            animationSpec = navigationReturnLandingPressureSpec(),
            typeConverter = Float.VectorConverter,
            initialValue = 0f,
            targetValue = 0f,
        )
        val frameValues = (0..270).map { animation.getValueFromNanos(it * 1_000_000L) }
        val mostCompressed = frameValues.indexOf(frameValues.max())
        val mostReleased = frameValues.indexOf(frameValues.min())

        assertTrue(mostCompressed in 1 until mostReleased)
        assertTrue(mostReleased < frameValues.lastIndex)
        assertTrue(frameValues.take(mostCompressed + 1).zipWithNext().all { (a, b) -> a <= b })
        assertTrue(frameValues.subList(mostCompressed, mostReleased + 1).zipWithNext().all { (a, b) -> a >= b })
        assertTrue(frameValues.drop(mostReleased).zipWithNext().all { (a, b) -> a <= b && b <= 0f })
        assertEquals(0f, frameValues.last(), 0f)
    }

    @Test
    fun compactControlAndWideCardLimitTheirPhysicalEdgeTravel() {
        fun edgeTravel(width: Float, pressure: Float): Float =
            (1f - resolveNavigationReturnLandingScale(width, edgeTravelLimitPx = 1.5f, pressure = pressure)) *
                width / 2f

        assertEquals(1.2f, edgeTravel(40f, 1f), 0.01f)
        assertEquals(1.5f, edgeTravel(400f, 1f), 0.01f)
        assertEquals(-0.105f, edgeTravel(400f, -0.07f), 0.01f)
        assertEquals(0f, edgeTravel(400f, 0f), 0f)
    }

    @Test
    fun videoCardLandingResolvesLayoutTravelAndKeepsControlFallback() {
        // 视频卡片按布局取与引擎一致的振幅：双列瓦片在 360dp 下是 1.45dp，而非额外放大。
        assertEquals(
            1.45f,
            resolveNavigationReturnLandingEdgeTravelDp(
                NavigationReturnLandingStyle.VIDEO_CARD,
                longestEdgeDp = 360f,
                sourceLayout = VideoCardSourceLayout.STACKED,
            ),
            0.0001f,
        )
        // 未携带布局的系统接口调用回落到样式固定值；CONTROL 永远保持固定行程。
        assertEquals(
            2.4f,
            resolveNavigationReturnLandingEdgeTravelDp(
                NavigationReturnLandingStyle.VIDEO_CARD,
                longestEdgeDp = 360f,
                sourceLayout = null,
            ),
            0.0001f,
        )
        assertEquals(
            2.6f,
            resolveNavigationReturnLandingEdgeTravelDp(
                NavigationReturnLandingStyle.CONTROL,
                longestEdgeDp = 360f,
                sourceLayout = VideoCardSourceLayout.STACKED,
            ),
            0.0001f,
        )
        assertEquals(
            1.8f,
            resolveNavigationReturnLandingEdgeTravelDp(
                NavigationReturnLandingStyle.SETTINGS_ROW,
                longestEdgeDp = 360f,
                sourceLayout = null,
            ),
            0.0001f,
        )
    }

    @Test
    fun onlyCommittedVideoCardsPrimeTheirLandingCompression() {
        assertTrue(
            shouldPrimeVideoCardLanding(
                style = NavigationReturnLandingStyle.VIDEO_CARD,
                sourceLayout = VideoCardSourceLayout.STACKED,
                triggerImmediately = true,
            ),
        )
        assertFalse(
            shouldPrimeVideoCardLanding(
                style = NavigationReturnLandingStyle.VIDEO_CARD,
                sourceLayout = VideoCardSourceLayout.STACKED,
                triggerImmediately = false,
            ),
        )
        assertFalse(
            shouldPrimeVideoCardLanding(
                style = NavigationReturnLandingStyle.CONTROL,
                sourceLayout = VideoCardSourceLayout.STACKED,
                triggerImmediately = true,
            ),
        )
        assertFalse(
            shouldPrimeVideoCardLanding(
                style = NavigationReturnLandingStyle.VIDEO_CARD,
                sourceLayout = VideoCardSourceLayout.STACKED,
                triggerImmediately = true,
                primeCompression = false,
            ),
        )
    }

    @Test
    fun iosCushionSpringReachesUnitPeakAndSettlesCleanlyWithoutJellyOscillation() {
        for (style in NavigationReturnLandingStyle.entries) {
            val initialVelocity = resolveNavigationReturnLandingInitialVelocity(style, releaseVelocity = 0f)
            val animation = TargetBasedAnimation(
                animationSpec = navigationReturnLandingSpringSpec(style),
                typeConverter = Float.VectorConverter,
                initialValue = 0f,
                targetValue = 0f,
                initialVelocity = initialVelocity,
            )
            val durationMs = (animation.durationNanos / 1_000_000L).toInt()
            val samples = (0..durationMs).map { animation.getValueFromNanos(it * 1_000_000L) }
            val peakCompression = samples.max()
            val peakRebound = samples.min()

            assertEquals("style=$style reaches unit peak", 1f, peakCompression, 0.05f)
            // iOS 软着陆高阻尼：几乎无反向过冲（不超过 5%），避免多次果冻抖动。
            assertTrue("style=$style avoids excessive rebound ($peakRebound)", peakRebound >= -0.05f)
            assertEquals(0f, samples.last(), 0.01f)
        }
    }

    @Test
    fun anisotropicLandingSquashesMainAxisAndExpandsCrossAxisWithPoissonPreservation() {
        assertEquals(
            NavigationLandingAxis.VERTICAL,
            resolveNavigationLandingDominantAxis(sourceWidth = 360f, sourceHeight = 64f, hostWidth = 400f, hostHeight = 900f),
        )
        assertEquals(
            NavigationLandingAxis.HORIZONTAL,
            resolveNavigationLandingDominantAxis(sourceWidth = 90f, sourceHeight = 420f, hostWidth = 400f, hostHeight = 900f),
        )
        assertEquals(
            NavigationLandingAxis.UNIFORM,
            resolveNavigationLandingDominantAxis(sourceWidth = 200f, sourceHeight = 450f, hostWidth = 400f, hostHeight = 900f),
        )

        val squashed = resolveNavigationReturnLandingAnisotropicScale(
            widthPx = 300f,
            heightPx = 100f,
            edgeTravelLimitPx = 6f,
            pressure = 1f,
            style = NavigationReturnLandingStyle.CONTROL,
            dominantAxis = NavigationLandingAxis.VERTICAL,
        )
        assertTrue(squashed.scaleY < 1f)
        assertTrue(squashed.scaleX > 1f)

        val rebounded = resolveNavigationReturnLandingAnisotropicScale(
            widthPx = 300f,
            heightPx = 100f,
            edgeTravelLimitPx = 6f,
            pressure = -0.18f,
            style = NavigationReturnLandingStyle.CONTROL,
            dominantAxis = NavigationLandingAxis.VERTICAL,
        )
        assertTrue(rebounded.scaleY > 1f)
        assertTrue(rebounded.scaleX < 1f)
    }

    @Test
    fun fasterFlickVelocityScalesLandingImpulseWithinBounds() {
        assertEquals(1f, resolveNavigationLandingVelocityScale(0f), 0.001f)
        assertEquals(1f, resolveNavigationLandingVelocityScale(Float.NaN), 0.001f)
        assertTrue(resolveNavigationLandingVelocityScale(2.5f) > 1.2f)
        assertEquals(1.38f, resolveNavigationLandingVelocityScale(10f), 0.001f)
    }

    @Test
    fun finishingAnInterruptedReturnCannotDiscardTheNextReturn() {
        val landing = NavigationReturnLanding()
        landing.request()
        val first = checkNotNull(landing.event)
        landing.request()
        val second = checkNotNull(landing.event)

        landing.complete(first)
        assertSame(second, landing.event)
        landing.complete(second)
        assertNull(landing.event)
    }

    @Test
    fun immediateReturnLandingPlaysWhileReturningParentIsStillCoveredNearTop() {
        // 提交返回在 open=0.025 交接瞬间，父页 relativeDepth=+0.025 仍为 NavRole.Covered (isTop=false)，
        // 必须直接触发果冻落位弹簧而非误判为被遮挡而丢弃。
        assertEquals(
            NavigationReturnLandingDecision.PLAY,
            resolveNavigationReturnLandingDecision(
                motionEnabled = true,
                triggerImmediately = true,
                entryIsRunning = true,
                entryIsTop = false,
                entryIsRemoving = false,
                entryRelativeDepth = 0.025f,
                sharedBoundsReleased = false,
            ),
        )
        // 真正静止被深层页面遮挡（relativeDepth=1.0, !isRunning）时才丢弃。
        assertEquals(
            NavigationReturnLandingDecision.DISCARD,
            resolveNavigationReturnLandingDecision(
                motionEnabled = true,
                triggerImmediately = true,
                entryIsRunning = false,
                entryIsTop = false,
                entryIsRemoving = false,
                entryRelativeDepth = 1f,
                sharedBoundsReleased = true,
            ),
        )
        assertEquals(
            NavigationReturnLandingDecision.DISCARD,
            resolveNavigationReturnLandingDecision(
                motionEnabled = false,
                triggerImmediately = true,
                entryIsRunning = false,
                entryIsTop = true,
                entryIsRemoving = false,
                entryRelativeDepth = 0f,
                sharedBoundsReleased = true,
            ),
        )
        assertEquals(
            NavigationReturnLandingDecision.DISCARD,
            resolveNavigationReturnLandingDecision(
                motionEnabled = true,
                triggerImmediately = false,
                entryIsRunning = true,
                entryIsTop = false,
                entryIsRemoving = false,
                entryRelativeDepth = 0.02f,
                sharedBoundsReleased = false,
            ),
        )
    }
}
