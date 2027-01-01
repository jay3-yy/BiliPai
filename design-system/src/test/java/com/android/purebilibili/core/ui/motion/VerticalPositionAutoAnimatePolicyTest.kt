package com.android.purebilibili.core.ui.motion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VerticalPositionAutoAnimatePolicyTest {

    @Test
    fun firstLayoutAndUnchangedTop_skipAnimation() {
        assertNull(
            resolveVerticalPositionCompensationPx(
                previousTopPx = null,
                currentTopPx = 400,
                currentOffsetY = 0f,
                maxCompensationPx = 600f,
            ),
        )
        assertNull(
            resolveVerticalPositionCompensationPx(
                previousTopPx = 400,
                currentTopPx = 400,
                currentOffsetY = 0f,
                maxCompensationPx = 600f,
            ),
        )
    }

    @Test
    fun smallLayoutShift_returnsCombinedOffsetCompensation() {
        // Button jumped from y=500 to y=420 (80px upward) while 12px offset remained.
        assertEquals(
            92f,
            resolveVerticalPositionCompensationPx(
                previousTopPx = 500,
                currentTopPx = 420,
                currentOffsetY = 12f,
                maxCompensationPx = 600f,
            ),
        )
    }

    @Test
    fun orientationReducedMotionIgnoreOrOversizedJump_skipAnimation() {
        assertNull(
            resolveVerticalPositionCompensationPx(
                previousTopPx = 500,
                currentTopPx = 420,
                currentOffsetY = 0f,
                maxCompensationPx = 600f,
                orientationChanged = true,
            ),
        )
        assertNull(
            resolveVerticalPositionCompensationPx(
                previousTopPx = 500,
                currentTopPx = 420,
                currentOffsetY = 0f,
                maxCompensationPx = 600f,
                reducedMotion = true,
            ),
        )
        assertNull(
            resolveVerticalPositionCompensationPx(
                previousTopPx = 500,
                currentTopPx = 420,
                currentOffsetY = 0f,
                maxCompensationPx = 600f,
                ignoreNextLayout = true,
            ),
        )
        assertNull(
            resolveVerticalPositionCompensationPx(
                previousTopPx = 900,
                currentTopPx = 100,
                currentOffsetY = 0f,
                maxCompensationPx = 600f,
            ),
        )
    }
}
