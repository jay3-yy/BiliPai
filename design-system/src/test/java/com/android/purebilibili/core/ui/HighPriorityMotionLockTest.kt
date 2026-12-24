package com.android.purebilibili.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HighPriorityMotionLockTest {

    @Test
    fun nestedTokens_keepLockActiveUntilLastTokenReleases() {
        val controller = HighPriorityMotionLockController()
        val transitionToken = Any()
        val previewToken = Any()

        assertFalse(controller.isActive.value)
        assertTrue(controller.acquire(transitionToken))
        assertTrue(controller.isActive.value)
        assertEquals(1, controller.activeCount)

        // Duplicate acquire for same token is idempotent.
        assertFalse(controller.acquire(transitionToken))
        assertEquals(1, controller.activeCount)

        assertTrue(controller.acquire(previewToken))
        assertEquals(2, controller.activeCount)

        assertTrue(controller.release(transitionToken))
        assertTrue(controller.isActive.value)
        assertEquals(1, controller.activeCount)

        // Releasing unknown or already-released token is a safe no-op.
        assertFalse(controller.release(transitionToken))
        assertTrue(controller.isActive.value)

        assertTrue(controller.release(previewToken))
        assertFalse(controller.isActive.value)
        assertEquals(0, controller.activeCount)
    }

    @Test
    fun clear_resetsAllHeldTokens() {
        val controller = HighPriorityMotionLockController()
        controller.acquire(Any())
        controller.acquire(Any())
        assertTrue(controller.isActive.value)

        controller.clear()
        assertFalse(controller.isActive.value)
        assertEquals(0, controller.activeCount)
    }
}
