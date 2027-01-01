package com.android.purebilibili.core.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppMorphingSearchStatePolicyTest {

    @Test
    fun progressDelay_preventsFlickerBefore65msElapsed() {
        assertEquals(
            AppSearchIconState.SEARCH,
            resolveDisplayedSearchIconState(
                requested = AppSearchIconState.PROGRESS,
                previousDisplayed = AppSearchIconState.SEARCH,
                progressDelayElapsed = false,
            ),
        )
        assertEquals(
            AppSearchIconState.PROGRESS,
            resolveDisplayedSearchIconState(
                requested = AppSearchIconState.PROGRESS,
                previousDisplayed = AppSearchIconState.SEARCH,
                progressDelayElapsed = true,
            ),
        )
        assertEquals(
            AppSearchIconState.BACK,
            resolveDisplayedSearchIconState(
                requested = AppSearchIconState.BACK,
                previousDisplayed = AppSearchIconState.PROGRESS,
                progressDelayElapsed = false,
            ),
        )
    }

    @Test
    fun angleAlignment_detectsTargetAngleWrapCorrectly() {
        assertEquals(-45f, resolveSearchProgressTargetAngleDeg(AppSearchIconState.SEARCH))
        assertEquals(0f, resolveSearchProgressTargetAngleDeg(AppSearchIconState.BACK))
        assertEquals(315f, normalizeAngleDeg(-45f))

        assertTrue(containsNormalizedAngle(targetDeg = 0f, fromDeg = 320f, toDeg = 380f))
        assertTrue(containsNormalizedAngle(targetDeg = -45f, fromDeg = 270f, toDeg = 330f))
        assertFalse(containsNormalizedAngle(targetDeg = -45f, fromDeg = 10f, toDeg = 120f))

        assertFalse(
            shouldFinishArcAlign(
                targetDeg = -45f,
                fromDeg = 10f,
                toDeg = 120f,
                waitedMs = 120f,
            ),
        )
        assertTrue(
            shouldFinishArcAlign(
                targetDeg = -45f,
                fromDeg = 10f,
                toDeg = 120f,
                waitedMs = SEARCH_STATE_ARC_ALIGN_MAX_WAIT_MS.toFloat(),
            ),
        )
    }
}
