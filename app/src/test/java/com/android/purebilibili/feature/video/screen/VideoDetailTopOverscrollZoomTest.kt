package com.android.purebilibili.feature.video.screen

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.android.purebilibili.core.ui.motion.rubberBandDistance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VideoDetailTopOverscrollZoomTest {

    @Test
    fun `top pull follows asymptotic rubber-band curve and consumes the gesture`() = runTest {
        val state = VideoDetailTopOverscrollZoomState(this, density = 1f, viewportHeightPx = { 200f })
        assertEquals(0f, state.accumulateTopOverscroll(40f, NestedScrollSource.SideEffect))
        assertEquals(1f, state.scale)
        assertEquals(40f, state.accumulateTopOverscroll(40f, NestedScrollSource.UserInput))
        val expectedPull = rubberBandDistance(40f, 200f * 0.12f)
        assertEquals(1f + expectedPull / 200f, state.scale, 0.0001f)

        val firstDelta = state.scale - 1f
        state.accumulateTopOverscroll(40f, NestedScrollSource.UserInput)
        val secondDelta = (state.scale - 1f) - firstDelta
        assertTrue(secondDelta > 0f && secondDelta < firstDelta, "progressive resistance must tighten smoothly")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a quick release carries the downward motion into the rebound without a jump`() = runTest {
        val frameClock = object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                delay(16)
                return onFrame(testScheduler.currentTime * 1_000_000)
            }
        }
        val state = VideoDetailTopOverscrollZoomState(
            CoroutineScope(coroutineContext + frameClock),
            density = 1f,
            viewportHeightPx = { 200f },
        )
        state.accumulateTopOverscroll(24f, NestedScrollSource.UserInput)
        val heldScale = state.scale
        state.releaseDragIfActive(velocityY = 200f)
        assertEquals(heldScale, state.scale)

        advanceTimeBy(40)
        assertTrue(state.scale > heldScale)
        assertTrue(state.scale <= 1.12f)

        advanceUntilIdle()
        assertEquals(1f, state.scale)
    }

    @Test
    fun `reversing after asymptotic overpull reduces zoom immediately and hands unused drag back`() = runTest {
        val state = VideoDetailTopOverscrollZoomState(this, density = 1f, viewportHeightPx = { 200f })
        state.accumulateTopOverscroll(48f, NestedScrollSource.UserInput)
        val stretchedScale = state.scale
        assertTrue(stretchedScale > 1f && stretchedScale < 1.12f)

        assertEquals(-16f, state.consumeReverseDrag(-16f, NestedScrollSource.UserInput), 0.0001f)
        assertTrue(state.scale < stretchedScale && state.scale > 1f)
        assertEquals(-32f, state.consumeReverseDrag(-120f, NestedScrollSource.UserInput), 0.01f)
        assertEquals(1f, state.scale)
    }

    @Test
    fun `top fling impulse ignores slow velocities and caps at max delta`() {
        assertEquals(1f, resolveVideoDetailTopFlingImpulseScale(300f, density = 3f))
        val medium = resolveVideoDetailTopFlingImpulseScale(3600f, density = 3f)
        val extreme = resolveVideoDetailTopFlingImpulseScale(30000f, density = 3f)
        assertTrue(medium > 1f)
        assertTrue(medium < extreme)
        assertEquals(1f + VIDEO_DETAIL_TOP_FLING_MAX_SCALE_DELTA, extreme, 0.0001f)
    }
}
