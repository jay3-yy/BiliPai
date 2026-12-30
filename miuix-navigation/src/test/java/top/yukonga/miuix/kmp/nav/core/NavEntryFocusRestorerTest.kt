package top.yukonga.miuix.kmp.nav.core

import androidx.compose.ui.focus.FocusRequester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavEntryFocusRestorerTest {

    @Test
    fun touchNavigationWithoutPriorFocusNeverArmsSpuriousRestore() {
        val restorer = NavEntryFocusRestorer()
        restorer.onTopEntryChanged(null, "home", previousStillInBackStack = false)
        restorer.registerTarget("home", "BV1", FocusRequester())

        // User tapped by touch (no focus gained) -> push video -> pop back to home.
        val push = restorer.onTopEntryChanged("home", "video-1", previousStillInBackStack = true)
        assertTrue(push.clearCurrentFocus)
        assertNull(push.restoreEntryKey)
        assertFalse(restorer.hasPendingRestore("home"))

        val pop = restorer.onTopEntryChanged("video-1", "home", previousStillInBackStack = false)
        assertTrue(pop.clearCurrentFocus)
        assertNull(pop.restoreEntryKey)
        assertFalse(restorer.tryRestore("home") { true })
    }

    @Test
    fun keyboardFocusedCardRestoresExactSemanticTargetOnBack() {
        val restorer = NavEntryFocusRestorer()
        val card1 = FocusRequester()
        val card2 = FocusRequester()
        restorer.onTopEntryChanged(null, "home", previousStillInBackStack = false)
        restorer.registerTarget("home", "BV1", card1)
        restorer.registerTarget("home", "BV2", card2)
        restorer.onTargetFocused("home", "BV2")

        // Push detail covers home -> home is armed for restore.
        restorer.onTopEntryChanged("home", "video-2", previousStillInBackStack = true)
        assertTrue(restorer.hasPendingRestore("home"))

        // Pop detail returns to home -> exact card2 requester receives focus.
        val pop = restorer.onTopEntryChanged("video-2", "home", previousStillInBackStack = false)
        assertEquals("home", pop.restoreEntryKey)
        val restored = mutableListOf<FocusRequester>()
        assertTrue(restorer.tryRestore("home") { restored += it; true })
        assertEquals(listOf(card2), restored)
        assertFalse(restorer.hasPendingRestore("home"))
    }

    @Test
    fun removedItemFallsBackToContainerOrFirstAvailableTarget() {
        val restorer = NavEntryFocusRestorer()
        val card1 = FocusRequester()
        val card2 = FocusRequester()
        val fallback = FocusRequester()
        restorer.onTopEntryChanged(null, "home", previousStillInBackStack = false)
        restorer.registerTarget("home", "BV1", card1)
        restorer.registerTarget("home", "BV2", card2)
        restorer.registerFallback("home", fallback)
        restorer.onTargetFocused("home", "BV2")

        restorer.onTopEntryChanged("home", "video-2", previousStillInBackStack = true)
        // Simulate refresh removing BV2 while detail was open.
        restorer.unregisterTarget("home", "BV2", card2)

        restorer.onTopEntryChanged("video-2", "home", previousStillInBackStack = false)
        val restored = mutableListOf<FocusRequester>()
        assertTrue(restorer.tryRestore("home") { restored += it; true })
        assertEquals(listOf(fallback), restored)
    }

    @Test
    fun lazyTargetRegisteringAfterReturnTriggersRestoreVersionBump() {
        val restorer = NavEntryFocusRestorer()
        val cardOld = FocusRequester()
        val cardRecomposed = FocusRequester()
        restorer.onTopEntryChanged(null, "home", previousStillInBackStack = false)
        restorer.registerTarget("home", "BV9", cardOld)
        restorer.onTargetFocused("home", "BV9")

        restorer.onTopEntryChanged("home", "video-9", previousStillInBackStack = true)
        restorer.unregisterTarget("home", "BV9", cardOld)
        restorer.onTopEntryChanged("video-9", "home", previousStillInBackStack = false)

        // First attempt before lazy item attaches returns false and keeps pendingRestore armed.
        assertFalse(restorer.tryRestore("home") { true })
        assertTrue(restorer.hasPendingRestore("home"))
        val versionBeforeAttach = restorer.restoreVersion

        // Lazy item recomposes and registers -> bumps restoreVersion so NavEntryHost retries.
        restorer.registerTarget("home", "BV9", cardRecomposed)
        assertTrue(restorer.restoreVersion > versionBeforeAttach)

        val restored = mutableListOf<FocusRequester>()
        assertTrue(restorer.tryRestore("home") { restored += it; true })
        assertEquals(listOf(cardRecomposed), restored)
        assertFalse(restorer.hasPendingRestore("home"))
    }

    @Test
    fun clearEntryDropsUnloadedEntryFocusState() {
        val restorer = NavEntryFocusRestorer()
        val card = FocusRequester()
        restorer.onTopEntryChanged(null, "video-1", previousStillInBackStack = false)
        restorer.registerTarget("video-1", "related-1", card)
        restorer.onTargetFocused("video-1", "related-1")
        restorer.onTopEntryChanged("video-1", "video-2", previousStillInBackStack = true)
        assertTrue(restorer.hasPendingRestore("video-1"))

        restorer.clearEntry("video-1")
        assertFalse(restorer.hasPendingRestore("video-1"))
    }

    @Test
    fun touchModeReturnConsumesPendingRestoreWithoutSpuriousFocus() {
        val restorer = NavEntryFocusRestorer()
        val card = FocusRequester()
        restorer.onTopEntryChanged(null, "home", previousStillInBackStack = false)
        restorer.registerTarget("home", "BV1", card)
        restorer.onTargetFocused("home", "BV1")

        restorer.onTopEntryChanged("home", "video-1", previousStillInBackStack = true)
        restorer.onTopEntryChanged("video-1", "home", previousStillInBackStack = false)
        assertTrue(restorer.hasPendingRestore("home"))

        // User switched to touch input before returning -> disarm without calling requestFocus.
        restorer.consumePendingRestore("home")
        assertFalse(restorer.hasPendingRestore("home"))
        assertFalse(restorer.tryRestore("home") { true })
    }
}
