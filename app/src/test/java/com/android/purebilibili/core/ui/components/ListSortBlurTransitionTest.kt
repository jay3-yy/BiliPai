package com.android.purebilibili.core.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ListSortBlurTransitionTest {

    @Test
    fun settledOrInvalidProgress_returnsExactIdentityWithZeroBlur() {
        listOf(0f, 0.0005f, -0.5f, Float.NaN).forEach { progress ->
            val frame = resolveListSortBlurVisualFrame(
                progress = progress,
                direction = -1,
                blurAllowed = true,
            )
            assertEquals(1f, frame.alpha)
            assertEquals(0f, frame.translationYDp)
            assertEquals(1f, frame.scale)
            assertEquals(0f, frame.blurRadiusDp)
        }
    }

    @Test
    fun peakProgress_appliesSoftBlurSubtleScaleAndDirectionalShift() {
        val ascending = resolveListSortBlurVisualFrame(
            progress = 1f,
            direction = resolveListSortDirection(descending = false),
            blurAllowed = true,
            exiting = false,
        )
        val descending = resolveListSortBlurVisualFrame(
            progress = 1f,
            direction = resolveListSortDirection(descending = true),
            blurAllowed = true,
            exiting = false,
        )

        assertTrue(ascending.blurRadiusDp >= 16f)
        assertEquals(ascending.blurRadiusDp, descending.blurRadiusDp, 0.001f)
        assertTrue(ascending.alpha in 0.55f..0.65f)
        assertTrue(ascending.scale in 0.96f..0.98f)
        assertTrue(ascending.translationYDp >= 12f)
        assertEquals(-ascending.translationYDp, descending.translationYDp, 0.001f)
    }

    @Test
    fun midProgress_retainsNoticeableBlurInsteadOfCollapsingEarly() {
        val mid = resolveListSortBlurVisualFrame(
            progress = 0.5f,
            direction = 1,
            blurAllowed = true,
            exiting = false,
        )

        assertTrue(mid.blurRadiusDp >= 10f)
    }

    @Test
    fun lowBlurBudget_omitsBlurWhilePreservingAlphaScaleAndShift() {
        val frame = resolveListSortBlurVisualFrame(
            progress = 1f,
            direction = 1,
            blurAllowed = false,
            exiting = false,
        )

        assertEquals(0f, frame.blurRadiusDp)
        assertTrue(frame.alpha < 1f)
        assertTrue(frame.scale < 1f)
        assertTrue(frame.translationYDp > 0f)
    }

    @Test
    fun exitingPhase_movesOppositeToEnteringDirectionWithSmallerTravel() {
        val entering = resolveListSortBlurVisualFrame(
            progress = 0.8f,
            direction = 1,
            blurAllowed = true,
            exiting = false,
        )
        val exiting = resolveListSortBlurVisualFrame(
            progress = 0.8f,
            direction = 1,
            blurAllowed = true,
            exiting = true,
        )

        assertTrue(entering.translationYDp > 0f)
        assertTrue(exiting.translationYDp < 0f)
        assertTrue(kotlin.math.abs(exiting.translationYDp) < kotlin.math.abs(entering.translationYDp))
    }

    @Test
    fun alphaRecoversBeforeFinalBlurTailClears() {
        val tail = resolveListSortBlurVisualFrame(
            progress = 0.08f,
            direction = 1,
            blurAllowed = true,
        )

        assertEquals(1f, tail.alpha)
        assertTrue(tail.blurRadiusDp > 0f)
    }

    @Test
    fun commentSortBlurToggle_disablesTransitionWhenSettingOffOrMotionReduced() {
        assertTrue(
            resolveCommentSortBlurTransitionEnabled(
                settingEnabled = true,
                systemReduceMotion = false,
                componentMotionEnabled = true,
            )
        )
        kotlin.test.assertFalse(
            resolveCommentSortBlurTransitionEnabled(
                settingEnabled = false,
                systemReduceMotion = false,
                componentMotionEnabled = true,
            )
        )
        kotlin.test.assertFalse(
            resolveCommentSortBlurTransitionEnabled(
                settingEnabled = true,
                systemReduceMotion = true,
                componentMotionEnabled = true,
            )
        )
        kotlin.test.assertFalse(
            resolveCommentSortBlurTransitionEnabled(
                settingEnabled = true,
                systemReduceMotion = false,
                componentMotionEnabled = false,
            )
        )
    }
}
