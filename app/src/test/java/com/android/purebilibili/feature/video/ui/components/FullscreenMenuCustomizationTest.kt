package com.android.purebilibili.feature.video.ui.components

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.store.player.PlayerBottomControlPlacement
import com.android.purebilibili.core.store.player.PlayerMenuConfiguration
import com.android.purebilibili.core.store.player.PlayerMenuStore
import com.android.purebilibili.feature.video.ui.overlay.PlayerControlAnchor
import com.android.purebilibili.feature.video.ui.overlay.resolveBottomActionOverflow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FullscreenMenuCustomizationTest {
    @Test
    fun bottomOverflowOnlyMovesTheActionsNeededToFit() {
        assertEquals(emptySet(), resolveBottomActionOverflow(390, 390, 58, 44))
        assertEquals(
            setOf(PlayerControlAnchor.QUALITY),
            resolveBottomActionOverflow(332, 390, 58, 44),
        )
        assertEquals(
            setOf(PlayerControlAnchor.QUALITY, PlayerControlAnchor.SPEED),
            resolveBottomActionOverflow(331, 390, 58, 44),
        )
        assertEquals(setOf(PlayerControlAnchor.SPEED), resolveBottomActionOverflow(320, 332, null, 44))
    }

    @Test
    fun overflowKeepsHiddenAndBottomOnlyControlsReachable() {
        val quality = FullscreenMoreMenuEntry.QUALITY
        val speed = FullscreenMoreMenuEntry.SPEED
        val entries = listOf(quality, speed)
        val config = PlayerMenuConfiguration(
            hidden = setOf(quality.id),
            bottomControlPlacements = mapOf(speed.id to PlayerBottomControlPlacement.BOTTOM_BAR),
        )
        assertEquals(emptyList(), config.visibleEntries(entries, entries.toSet()))
        assertEquals(entries, config.visibleEntries(entries, entries.toSet(), entries.toSet()))
        assertEquals(listOf(speed), config.visibleEntries(entries, setOf(speed), entries.toSet()))
    }

    @Test
    fun dirtyDraftStaysOpenUntilDiscardIsConfirmedAndCannotCloseDuringSave() {
        val guard = PlayerMenuEditorExitGuard()
        var closed = false
        val close = { closed = true }
        assertTrue(guard.allowDismiss(close))
        guard.dirty = true
        assertFalse(guard.allowDismiss(close))
        guard.resolve(discard = false)
        assertFalse(closed)
        assertTrue(guard.dirty)

        guard.saving = true
        guard.request(close)
        guard.resolve(discard = true)
        assertFalse(closed)

        guard.saving = false
        guard.request(close)
        guard.resolve(discard = true)
        assertTrue(closed)
        assertFalse(guard.dirty)
    }

    @Test
    fun portraitMenuStoreCachesSavedConfigurationAndRespectsEmptyHiddenAfterSave() {
        PlayerMenuStore.PORTRAIT.clearCachedForTest()
        val initial = PlayerMenuStore.PORTRAIT.readConfiguration(emptyPreferences())
        assertEquals(PlayerMenuStore.PORTRAIT.defaultHidden, initial.hidden)
        assertEquals(initial, PlayerMenuStore.PORTRAIT.peekCached())

        // Once order has been saved, missing/empty hidden set must not fall back to defaultHidden.
        val savedWithAllVisible = mutablePreferencesOf(
            stringPreferencesKey("portrait_more_menu_order") to "player_settings,like,favorite",
        )
        val restored = PlayerMenuStore.PORTRAIT.readConfiguration(savedWithAllVisible)
        assertEquals(listOf("player_settings", "like", "favorite"), restored.order)
        assertEquals(emptySet(), restored.hidden)
        assertEquals(restored, PlayerMenuStore.PORTRAIT.peekCached())
    }
}
