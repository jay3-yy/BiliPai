package com.android.purebilibili.core.ui.adaptive

import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrimaryMouseTouchScrollAdapterTest {

    @Test
    fun `rewrites full primary mouse drag gesture from down through up`() {
        val tracker = PrimaryMouseTouchGestureTracker()

        assertTrue(
            tracker.shouldRewriteToTouch(
                actionMasked = MotionEvent.ACTION_DOWN,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = MotionEvent.BUTTON_PRIMARY,
            )
        )
        assertTrue(
            tracker.shouldRewriteToTouch(
                actionMasked = MotionEvent.ACTION_MOVE,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = MotionEvent.BUTTON_PRIMARY,
            )
        )
        // ACTION_UP reports buttonState == 0 after releasing left button.
        assertTrue(
            tracker.shouldRewriteToTouch(
                actionMasked = MotionEvent.ACTION_UP,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = 0,
            )
        )
        // Subsequent stray UP without active gesture is not rewritten.
        assertFalse(
            tracker.shouldRewriteToTouch(
                actionMasked = MotionEvent.ACTION_UP,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = 0,
            )
        )
    }

    @Test
    fun `leaves secondary mouse button and finger touch untouched`() {
        val tracker = PrimaryMouseTouchGestureTracker()

        assertFalse(
            tracker.shouldRewriteToTouch(
                actionMasked = MotionEvent.ACTION_DOWN,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = MotionEvent.BUTTON_SECONDARY,
            )
        )
        assertFalse(
            tracker.shouldRewriteToTouch(
                actionMasked = MotionEvent.ACTION_UP,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = 0,
            )
        )
        assertFalse(
            tracker.shouldRewriteToTouch(
                actionMasked = MotionEvent.ACTION_DOWN,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_FINGER,
                buttonState = 0,
            )
        )
    }

    @Test
    fun `cancels active gesture if another button is pressed mid-drag`() {
        val tracker = PrimaryMouseTouchGestureTracker()

        assertTrue(
            tracker.shouldRewriteToTouch(
                actionMasked = MotionEvent.ACTION_DOWN,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = MotionEvent.BUTTON_PRIMARY,
            )
        )
        assertFalse(
            tracker.shouldRewriteToTouch(
                actionMasked = MotionEvent.ACTION_MOVE,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = MotionEvent.BUTTON_PRIMARY or MotionEvent.BUTTON_SECONDARY,
            )
        )
        assertFalse(
            tracker.shouldRewriteToTouch(
                actionMasked = MotionEvent.ACTION_UP,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = 0,
            )
        )
    }

    @Test
    fun `emits cancel before passthrough when aborted by second button or pointer`() {
        val tracker = PrimaryMouseTouchGestureTracker()
        assertEquals(
            PrimaryMouseRewriteAction.REWRITE,
            tracker.resolveAction(
                actionMasked = MotionEvent.ACTION_DOWN,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = MotionEvent.BUTTON_PRIMARY,
            ),
        )
        assertEquals(
            PrimaryMouseRewriteAction.CANCEL_SYNTHETIC_AND_PASS_THROUGH,
            tracker.resolveAction(
                actionMasked = MotionEvent.ACTION_POINTER_DOWN,
                pointerCount = 2,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = MotionEvent.BUTTON_PRIMARY,
            ),
        )
        assertEquals(
            PrimaryMouseRewriteAction.PASS_THROUGH,
            tracker.resolveAction(
                actionMasked = MotionEvent.ACTION_UP,
                pointerCount = 1,
                primaryToolType = MotionEvent.TOOL_TYPE_MOUSE,
                buttonState = 0,
            ),
        )
    }

    @Test
    fun `mouse text selection hover tracker tracks overlapping containers idempotently`() {
        val tracker = MouseTextSelectionHoverTracker()
        val outer = Any()
        val inner = Any()

        assertFalse(tracker.isMouseOverSelectionContainer)

        tracker.setHovered(outer, true)
        tracker.setHovered(outer, true) // idempotent repeat enter
        assertTrue(tracker.isMouseOverSelectionContainer)

        tracker.setHovered(inner, true)
        tracker.setHovered(outer, false)
        // Still hovering inner SelectionContainer.
        assertTrue(tracker.isMouseOverSelectionContainer)

        tracker.setHovered(inner, false)
        assertFalse(tracker.isMouseOverSelectionContainer)

        // Window focus loss clears all tokens cleanly.
        tracker.setHovered(outer, true)
        tracker.clear()
        assertFalse(tracker.isMouseOverSelectionContainer)
    }
}
