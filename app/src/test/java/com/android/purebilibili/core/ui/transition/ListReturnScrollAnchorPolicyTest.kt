package com.android.purebilibili.core.ui.transition

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListReturnScrollAnchorPolicyTest {

    @Test
    fun `top position at zero produces no anchor while scrolled position freezes anchor`() {
        val owner = Any()
        assertNull(captureListReturnScrollAnchor(0, 0, accountGeneration = 1L, scrollOwnerIdentity = owner))
        val anchor = captureListReturnScrollAnchor(6, 120, accountGeneration = 1L, scrollOwnerIdentity = owner)
        assertNotNull(anchor)
    }

    @Test
    fun `restores only when drifted beyond tolerance for same owner and account generation`() {
        val owner = Any()
        val otherOwner = Any()
        val anchor = captureListReturnScrollAnchor(5, 100, accountGeneration = 2L, scrollOwnerIdentity = owner)!!

        // Minor layout jitter within tolerance does not trigger scroll jump.
        assertFalse(
            shouldRestoreListReturnScrollAnchor(
                anchor = anchor,
                currentIndex = 5,
                currentOffset = 112,
                totalItemsCount = 20,
                isScrollInProgress = false,
                currentAccountGeneration = 2L,
                currentScrollOwnerIdentity = owner,
            )
        )
        // Offset drift beyond tolerance restores cleanly.
        assertTrue(
            shouldRestoreListReturnScrollAnchor(
                anchor = anchor,
                currentIndex = 5,
                currentOffset = 160,
                totalItemsCount = 20,
                isScrollInProgress = false,
                currentAccountGeneration = 2L,
                currentScrollOwnerIdentity = owner,
            )
        )
        // Index drift restores cleanly.
        assertTrue(
            shouldRestoreListReturnScrollAnchor(
                anchor = anchor,
                currentIndex = 4,
                currentOffset = 0,
                totalItemsCount = 20,
                isScrollInProgress = false,
                currentAccountGeneration = 2L,
                currentScrollOwnerIdentity = owner,
            )
        )
        // Guard rails: active drag, account change, owner swap, or shrunk list skip restore.
        assertFalse(
            shouldRestoreListReturnScrollAnchor(
                anchor = anchor,
                currentIndex = 0,
                currentOffset = 0,
                totalItemsCount = 20,
                isScrollInProgress = true,
                currentAccountGeneration = 2L,
                currentScrollOwnerIdentity = owner,
            )
        )
        assertFalse(
            shouldRestoreListReturnScrollAnchor(
                anchor = anchor,
                currentIndex = 0,
                currentOffset = 0,
                totalItemsCount = 20,
                isScrollInProgress = false,
                currentAccountGeneration = 3L,
                currentScrollOwnerIdentity = owner,
            )
        )
        assertFalse(
            shouldRestoreListReturnScrollAnchor(
                anchor = anchor,
                currentIndex = 0,
                currentOffset = 0,
                totalItemsCount = 20,
                isScrollInProgress = false,
                currentAccountGeneration = 2L,
                currentScrollOwnerIdentity = otherOwner,
            )
        )
        assertFalse(
            shouldRestoreListReturnScrollAnchor(
                anchor = anchor,
                currentIndex = 0,
                currentOffset = 0,
                totalItemsCount = 3,
                isScrollInProgress = false,
                currentAccountGeneration = 2L,
                currentScrollOwnerIdentity = owner,
            )
        )
    }
}
