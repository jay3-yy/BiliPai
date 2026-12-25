package com.android.purebilibili.feature.home.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VideoPreviewPeekPolicyTest {

    @Test
    fun liftTransform_startsAtSourceCardBoundsAndSettlesToIdentity() {
        val source = Rect(left = 20f, top = 600f, right = 220f, bottom = 750f)
        val target = Rect(left = 100f, top = 200f, right = 500f, bottom = 500f)

        val start = resolveVideoPreviewLiftTransform(progress = 0f, sourceBoundsInRoot = source, targetBoundsInRoot = target)
        assertEquals(source.center.x - target.center.x, start.translationX, 0.01f)
        assertEquals(source.center.y - target.center.y, start.translationY, 0.01f)
        assertEquals(0.5f, start.scaleX, 0.01f)
        assertEquals(0.5f, start.scaleY, 0.01f)

        val end = resolveVideoPreviewLiftTransform(progress = 1f, sourceBoundsInRoot = source, targetBoundsInRoot = target)
        assertEquals(0f, end.translationX, 0.001f)
        assertEquals(0f, end.translationY, 0.001f)
        assertEquals(1f, end.scaleX, 0.001f)
        assertEquals(1f, end.scaleY, 0.001f)
    }

    @Test
    fun releaseOutcome_alwaysKeepsPreviewOpenToAvoidAccidentalTrigger() {
        assertEquals(
            VideoPreviewReleaseOutcome.KEEP_OPEN,
            resolveVideoPreviewReleaseOutcome(hoveredItemId = "watch_later", isSlideSelectGesture = true),
        )
        assertEquals(
            VideoPreviewReleaseOutcome.KEEP_OPEN,
            resolveVideoPreviewReleaseOutcome(hoveredItemId = null, isSlideSelectGesture = true),
        )
        assertEquals(
            VideoPreviewReleaseOutcome.KEEP_OPEN,
            resolveVideoPreviewReleaseOutcome(hoveredItemId = "watch_later", isSlideSelectGesture = false),
        )
    }

    @Test
    fun peekSession_longPressReleaseDoesNotAutoTriggerMenuItems() {
        val session = VideoPreviewPeekSession()

        session.captureSource(Rect(0f, 0f, 100f, 100f))
        session.onPointerMove(Offset(150f, 180f), touchSlopPx = 12f)
        assertNull(session.activePointerRootOffset)
        session.onPointerReleased()
        assertEquals(0, session.releaseRequestSeq)
        assertFalse(session.lastReleaseWasSlideSelect)
    }
}
