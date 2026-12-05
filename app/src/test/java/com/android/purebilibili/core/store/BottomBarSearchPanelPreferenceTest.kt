package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BottomBarSearchPanelPreferenceTest {

    @Test
    fun `bottom bar search panel is disabled by default`() {
        assertFalse(
            SettingsManager.resolveBottomBarSearchPanelEnabled(emptyPreferences())
        )
    }

    @Test
    fun `bottom bar search panel preference maps stored boolean to flow value`() {
        val key = SettingsManager.KEY_BOTTOM_BAR_SEARCH_PANEL_ENABLED

        assertTrue(
            SettingsManager.resolveBottomBarSearchPanelEnabled(preferencesOf(key to true))
        )
        assertFalse(
            SettingsManager.resolveBottomBarSearchPanelEnabled(preferencesOf(key to false))
        )
    }

    @Test
    fun `bottom bar search panel preference uses its own dedicated key`() {
        assertTrue(
            SettingsManager.KEY_BOTTOM_BAR_SEARCH_PANEL_ENABLED.name ==
                "bottom_bar_search_panel_enabled"
        )
    }
}
