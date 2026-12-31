package com.android.purebilibili.core.ui

import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PullToRefreshMouseWheelReleaseTest {

    @Test
    fun `wheel scroll arms auto release when pulled and no pointer is pressed`() {
        val state = PullToRefreshMouseWheelReleaseState()

        state.onPointerEvent(PointerEventType.Scroll, anyPressed = false)

        assertTrue(state.wheelScrollActive)
        assertEquals(1, state.releaseGeneration)
        assertTrue(
            state.shouldDispatchRelease(
                enabled = true,
                isRefreshing = false,
                isPulled = true,
            )
        )
    }

    @Test
    fun `animated pull post scroll extends debounce generation only while wheel scroll is active`() {
        val state = PullToRefreshMouseWheelReleaseState()

        // Touch/idle post-scroll without prior wheel event must not arm wheel release.
        state.onPullPostScroll(availableY = 32f, source = NestedScrollSource.UserInput)
        assertFalse(state.wheelScrollActive)
        assertEquals(0, state.releaseGeneration)

        state.onPointerEvent(PointerEventType.Scroll, anyPressed = false)
        assertEquals(1, state.releaseGeneration)

        // Positive UserInput overpull extends generation.
        state.onPullPostScroll(availableY = 24f, source = NestedScrollSource.UserInput)
        assertEquals(2, state.releaseGeneration)

        // Downward scroll or SideEffect does not extend generation.
        state.onPullPostScroll(availableY = -12f, source = NestedScrollSource.UserInput)
        state.onPullPostScroll(availableY = 24f, source = NestedScrollSource.SideEffect)
        assertEquals(2, state.releaseGeneration)
    }

    @Test
    fun `pressing touch or mouse button cancels pending wheel auto release`() {
        val state = PullToRefreshMouseWheelReleaseState()

        state.onPointerEvent(PointerEventType.Scroll, anyPressed = false)
        assertTrue(state.wheelScrollActive)

        state.onPointerEvent(PointerEventType.Press, anyPressed = true)
        assertTrue(state.hasPressedPointer)
        assertFalse(state.wheelScrollActive)
        assertFalse(
            state.shouldDispatchRelease(
                enabled = true,
                isRefreshing = false,
                isPulled = true,
            )
        )

        // Releasing finger does not re-arm wheel release.
        state.onPointerEvent(PointerEventType.Release, anyPressed = false)
        assertFalse(state.hasPressedPointer)
        assertFalse(state.wheelScrollActive)
    }

    @Test
    fun `disabled, already refreshing, or unpulled states suppress release dispatch`() {
        val state = PullToRefreshMouseWheelReleaseState()
        state.onPointerEvent(PointerEventType.Scroll, anyPressed = false)

        assertFalse(state.shouldDispatchRelease(enabled = false, isRefreshing = false, isPulled = true))
        assertFalse(state.shouldDispatchRelease(enabled = true, isRefreshing = true, isPulled = true))
        assertFalse(state.shouldDispatchRelease(enabled = true, isRefreshing = false, isPulled = false))

        state.consumeRelease()
        assertFalse(state.wheelScrollActive)
        assertFalse(state.shouldDispatchRelease(enabled = true, isRefreshing = false, isPulled = true))
    }
}
