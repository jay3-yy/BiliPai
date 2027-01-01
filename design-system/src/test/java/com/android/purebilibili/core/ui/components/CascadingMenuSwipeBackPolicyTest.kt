package com.android.purebilibili.core.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CascadingMenuSwipeBackPolicyTest {

    @Test
    fun swipeLock_requiresDominantRightwardDragPastTouchSlop() {
        assertFalse(shouldLockCascadingSwipeBack(totalDx = 6f, totalDy = 0f, touchSlop = 8f))
        assertFalse(shouldLockCascadingSwipeBack(totalDx = -24f, totalDy = 0f, touchSlop = 8f))
        assertFalse(shouldLockCascadingSwipeBack(totalDx = 20f, totalDy = 18f, touchSlop = 8f))
        assertTrue(shouldLockCascadingSwipeBack(totalDx = 24f, totalDy = 10f, touchSlop = 8f))
    }

    @Test
    fun progressAndReleaseDecision_handleHalfThresholdAndRightwardFling() {
        assertEquals(1f, resolveCascadingSwipeProgress(dragDistanceX = -20f, containerWidthPx = 200f), 0.001f)
        assertEquals(0.5f, resolveCascadingSwipeProgress(dragDistanceX = 100f, containerWidthPx = 200f), 0.001f)
        assertEquals(0f, resolveCascadingSwipeProgress(dragDistanceX = 280f, containerWidthPx = 200f), 0.001f)

        assertFalse(shouldPopCascadingMenuOnRelease(progress = 0.7f, velocityX = 100f, flingThresholdPxPerSec = 900f))
        assertTrue(shouldPopCascadingMenuOnRelease(progress = 0.5f, velocityX = 0f, flingThresholdPxPerSec = 900f))
        assertTrue(shouldPopCascadingMenuOnRelease(progress = 0.85f, velocityX = 1200f, flingThresholdPxPerSec = 900f))
    }

    @Test
    fun transformAndGenerationGuard_keepParallaxDepthAndRejectStalePop() {
        val open = resolveCascadingSwipeTransform(progress = 1f, containerWidthPx = 200f)
        assertEquals(0f, open.foregroundTranslationX, 0.001f)
        assertEquals(-70f, open.backgroundTranslationX, 0.001f)
        assertEquals(0.95f, open.backgroundScale, 0.001f)
        assertEquals(0.16f, open.backgroundDimAlpha, 0.001f)

        val popped = resolveCascadingSwipeTransform(progress = 0f, containerWidthPx = 200f)
        assertEquals(200f, popped.foregroundTranslationX, 0.001f)
        assertEquals(0f, popped.backgroundTranslationX, 0.001f)
        assertEquals(1f, popped.backgroundScale, 0.001f)
        assertEquals(0f, popped.backgroundDimAlpha, 0.001f)

        assertTrue(resolveCascadingPopGenerationMatch(1, 1, 3, 3))
        assertFalse(resolveCascadingPopGenerationMatch(2, 1, 3, 3))
        assertFalse(resolveCascadingPopGenerationMatch(1, 1, 3, 4))
    }
}
