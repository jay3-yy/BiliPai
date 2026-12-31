package com.android.purebilibili.feature.video.policy

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VideoDetailScrollCoordinatorTest {

    @Test
    fun slowReleaseUsesNearestEndpointAndFastReleaseFollowsDirection() {
        assertEquals(0f, playerCollapseSettleTarget(-49f, 100f, 0f, 400f))
        assertEquals(-100f, playerCollapseSettleTarget(-51f, 100f, 0f, 400f))
        assertEquals(-100f, playerCollapseSettleTarget(-12f, 100f, -600f, 400f))
        assertEquals(0f, playerCollapseSettleTarget(-88f, 100f, 600f, 400f))
        assertNull(playerCollapseSettleTarget(0f, 100f, -600f, 400f))
        assertNull(playerCollapseSettleTarget(-100f, 100f, 600f, 400f))
        assertNull(playerCollapseSettleTarget(-2f, 0f, 600f, 400f))
    }

    @Test
    fun pausedCollapseRuleLeavesPlayerAtReleasedOffsetWithoutSnapping() {
        assertFalse(
            shouldSnapPlayerCollapseOnRelease(
                collapseMode = com.android.purebilibili.core.store.PortraitPlayerCollapseMode.PAUSED_ONLY,
                usesTallRule = false,
            )
        )
        assertFalse(
            shouldSnapPlayerCollapseOnRelease(
                collapseMode = com.android.purebilibili.core.store.PortraitPlayerCollapseMode.PAUSED_ONLY,
                usesTallRule = true,
            )
        )
        assertTrue(
            shouldSnapPlayerCollapseOnRelease(
                collapseMode = com.android.purebilibili.core.store.PortraitPlayerCollapseMode.PORTRAIT_ALWAYS_LANDSCAPE_PAUSED,
                usesTallRule = true,
            )
        )
        assertFalse(
            shouldSnapPlayerCollapseOnRelease(
                collapseMode = com.android.purebilibili.core.store.PortraitPlayerCollapseMode.PORTRAIT_ALWAYS_LANDSCAPE_PAUSED,
                usesTallRule = false,
            )
        )
        assertFalse(
            shouldSnapPlayerCollapseOnRelease(
                collapseMode = com.android.purebilibili.core.store.PortraitPlayerCollapseMode.PORTRAIT_PAUSED_LANDSCAPE_ALWAYS,
                usesTallRule = true,
            )
        )
        assertTrue(
            shouldSnapPlayerCollapseOnRelease(
                collapseMode = com.android.purebilibili.core.store.PortraitPlayerCollapseMode.PORTRAIT_PAUSED_LANDSCAPE_ALWAYS,
                usesTallRule = false,
            )
        )
        assertTrue(
            shouldSnapPlayerCollapseOnRelease(
                collapseMode = com.android.purebilibili.core.store.PortraitPlayerCollapseMode.BOTH,
                usesTallRule = false,
            )
        )
    }

    @Test
    fun collapseJankSignalOnlyTracksRealOffsetMovement() {
        assertTrue(
            shouldTrackVideoDetailCollapseMotion(
                inlinePortraitScrollEnabled = true,
                previousOffsetPx = -80f,
                currentOffsetPx = -96f,
            )
        )
        assertFalse(
            shouldTrackVideoDetailCollapseMotion(
                inlinePortraitScrollEnabled = true,
                previousOffsetPx = -96f,
                currentOffsetPx = -96f,
            )
        )
        assertFalse(
            shouldTrackVideoDetailCollapseMotion(
                inlinePortraitScrollEnabled = true,
                previousOffsetPx = -96f,
                currentOffsetPx = -96.5f,
            )
        )
        assertFalse(
            shouldTrackVideoDetailCollapseMotion(
                inlinePortraitScrollEnabled = false,
                previousOffsetPx = -80f,
                currentOffsetPx = -96f,
            )
        )
    }

    @Test
    fun preScroll_doesNothingWhenInlineCollapseDisabled() {
        val update = reduceVideoDetailPreScroll(
            currentOffsetPx = -40f,
            deltaPx = -30f,
            minOffsetPx = -320f,
            inlinePortraitScrollEnabled = false,
            isPortraitFullscreen = false
        )

        assertNull(update)
    }

    @Test
    fun preScroll_consumesUpwardSwipeToCollapsePlayer() {
        val update = reduceVideoDetailPreScroll(
            currentOffsetPx = -40f,
            deltaPx = -30f,
            minOffsetPx = -320f,
            inlinePortraitScrollEnabled = true,
            isPortraitFullscreen = false
        )

        assertEquals(-70f, update?.nextOffsetPx)
        assertEquals(-30f, update?.consumedDeltaPx)
    }

    @Test
    fun preScrollLeavesRemainingDragForListAtCollapsedHeight() {
        val dragPx = -80f
        val update = requireNotNull(
            reduceVideoDetailPreScroll(
                currentOffsetPx = -290f,
                deltaPx = dragPx,
                minOffsetPx = -320f,
                inlinePortraitScrollEnabled = true,
                isPortraitFullscreen = false,
            )
        )

        assertEquals(-320f, update.nextOffsetPx)
        assertEquals(-50f, dragPx - update.consumedDeltaPx)
    }

    @Test
    fun postScroll_consumesDownwardSwipeToRestorePlayer() {
        val update = reduceVideoDetailPostScroll(
            currentOffsetPx = -80f,
            deltaPx = 25f,
            minOffsetPx = -320f,
            inlinePortraitScrollEnabled = true,
            isPortraitFullscreen = false
        )

        assertEquals(-55f, update?.nextOffsetPx)
        assertEquals(25f, update?.consumedDeltaPx)
    }

    @Test
    fun postScroll_doesNothingInPortraitFullscreen() {
        val update = reduceVideoDetailPostScroll(
            currentOffsetPx = -80f,
            deltaPx = 25f,
            minOffsetPx = -320f,
            inlinePortraitScrollEnabled = true,
            isPortraitFullscreen = true
        )

        assertNull(update)
    }

    @Test
    fun preScroll_doesNothingWhenLayoutAlreadyCollapsedByIntroThreshold() {
        val update = reduceVideoDetailPreScroll(
            currentOffsetPx = 0f,
            deltaPx = -40f,
            minOffsetPx = -320f,
            inlinePortraitScrollEnabled = true,
            isPortraitFullscreen = false,
            layoutAlreadyCollapsed = true,
        )
        assertNull(update)
        assertFalse(
            shouldSkipGesturePlayerCollapseForLayout(
                compactForIntroScroll = true,
                compactForCommentTab = false,
            )
        )
        assertFalse(
            shouldSkipGesturePlayerCollapseForLayout(
                compactForIntroScroll = false,
                compactForCommentTab = false,
            )
        )
    }

    @Test
    fun postScroll_doesNothingWhenLayoutAlreadyCollapsed() {
        val update = reduceVideoDetailPostScroll(
            currentOffsetPx = -80f,
            deltaPx = 25f,
            minOffsetPx = -320f,
            inlinePortraitScrollEnabled = true,
            isPortraitFullscreen = false,
            layoutAlreadyCollapsed = true,
        )
        assertNull(update)
    }

    @Test
    fun postScroll_restoresPortraitPlayerAfterIntroThreshold() {
        val update = reduceVideoDetailPostScroll(
            currentOffsetPx = -320f,
            deltaPx = 48f,
            minOffsetPx = -320f,
            inlinePortraitScrollEnabled = true,
            isPortraitFullscreen = false,
            layoutAlreadyCollapsed = false,
        )

        assertEquals(-272f, update?.nextOffsetPx)
        assertEquals(48f, update?.consumedDeltaPx)
    }

    @Test
    fun restoredCompactCommentsAllowTheNextCollapseGesture() {
        assertTrue(
            shouldSkipGesturePlayerCollapseForLayout(
                compactForIntroScroll = false,
                compactForCommentTab = true,
            )
        )
        val skipCollapse = shouldSkipGesturePlayerCollapseForLayout(
            compactForIntroScroll = false,
            compactForCommentTab = true,
            restoreRequested = true,
        )
        assertFalse(skipCollapse)
        val update = reduceVideoDetailPreScroll(
            currentOffsetPx = 0f,
            deltaPx = -40f,
            minOffsetPx = -320f,
            inlinePortraitScrollEnabled = true,
            isPortraitFullscreen = false,
            layoutAlreadyCollapsed = skipCollapse,
        )
        assertEquals(-40f, update?.nextOffsetPx)
    }

    @Test
    fun pausedCommentHide_continuesPastCompactFoldableLayoutAndRestoresAtTop() {
        val skipCollapse = shouldSkipGesturePlayerCollapseForLayout(
            compactForIntroScroll = false,
            compactForCommentTab = true,
            hidePausedPlayerForComments = true,
        )
        assertFalse(skipCollapse)
        val collapsed = reduceVideoDetailPreScroll(
            currentOffsetPx = -360f,
            deltaPx = -300f,
            minOffsetPx = -600f,
            inlinePortraitScrollEnabled = true,
            isPortraitFullscreen = false,
            layoutAlreadyCollapsed = skipCollapse,
        )
        assertEquals(-600f, collapsed?.nextOffsetPx)
        assertEquals(-240f, collapsed?.consumedDeltaPx)
        val restored = reduceVideoDetailPostScroll(
            currentOffsetPx = -600f,
            deltaPx = 600f,
            minOffsetPx = -600f,
            inlinePortraitScrollEnabled = true,
            isPortraitFullscreen = false,
            layoutAlreadyCollapsed = skipCollapse,
        )
        assertEquals(0f, restored?.nextOffsetPx)
        assertEquals(600f, restored?.consumedDeltaPx)
    }

    @Test
    fun collapseProgress_clampsIntoZeroToOneRange() {
        assertEquals(
            0f,
            resolveVideoDetailCollapseProgress(
                playerHeightOffsetPx = 40f,
                collapseRangePx = 320f,
                isPortraitFullscreen = false
            )
        )
        assertEquals(
            0.5f,
            resolveVideoDetailCollapseProgress(
                playerHeightOffsetPx = -160f,
                collapseRangePx = 320f,
                isPortraitFullscreen = false
            )
        )
        assertEquals(
            0f,
            resolveVideoDetailCollapseProgress(
                playerHeightOffsetPx = -160f,
                collapseRangePx = 320f,
                isPortraitFullscreen = true
            )
        )
    }
}
