package com.android.purebilibili.feature.video.ui.gesture

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GlassGestureLevelHapticPolicyTest {
    @Test
    fun followsActualMarksInBothDirectionsWithoutRoundingEarly() {
        val policy = GlassGestureLevelHapticPolicy()
        assertNull(policy.update(0.346f, 0))
        assertEquals(GlassLevelFeedback.Tick, policy.update(0.35f, 80))
        assertNull(policy.update(0.399f, 160))
        assertEquals(GlassLevelFeedback.Major, policy.update(0.40f, 180))
        assertNull(policy.update(0.401f, 260))
        assertNull(policy.update(0.399f, 340))
        assertEquals(GlassLevelFeedback.Tick, policy.update(0.35f, 420))
        assertEquals(GlassLevelFeedback.Major, policy.update(0.20f, 500))
    }

    @Test
    fun fastDragCoalescesMarksAndNeverReplaysWhileStationary() {
        val policy = GlassGestureLevelHapticPolicy()
        assertNull(policy.update(0.21f, 0))
        assertEquals(GlassLevelFeedback.Tick, policy.update(0.25f, 10))
        assertNull(policy.update(0.30f, 30))
        assertEquals(GlassLevelFeedback.Tick, policy.update(0.35f, 60))
        assertEquals(GlassLevelFeedback.Major, policy.update(0.46f, 110))
        assertNull(policy.update(0.50f, 125))
        assertNull(policy.update(0.50f, 400))
        assertEquals(GlassLevelFeedback.Major, policy.update(0.34f, 500))
    }

    @Test
    fun limitsOverrideCooldownAndRearmOnlyAfterMovingAway() {
        for (limit in listOf(0f, 1f)) {
            val policy = GlassGestureLevelHapticPolicy()
            fun distance(value: Float) = if (limit == 0f) value else 1f - value
            assertNull(policy.update(distance(0.06f), 0))
            assertEquals(GlassLevelFeedback.Tick, policy.update(distance(0.05f), 20))
            assertEquals(GlassLevelFeedback.Boundary, policy.update(limit, 25))
            assertNull(policy.update(distance(0.02f), 120))
            assertNull(policy.update(limit, 200))
            assertNull(policy.update(distance(0.03f), 260))
            assertEquals(GlassLevelFeedback.Boundary, policy.update(limit, 340))
        }
    }
}
