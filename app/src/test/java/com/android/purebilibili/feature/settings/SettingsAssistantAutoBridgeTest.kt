package com.android.purebilibili.feature.settings

import android.os.Build
import com.android.purebilibili.core.store.SettingsShareRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsAssistantAutoBridgeTest {

    @Test
    fun shareableBooleanList_excludesLegacyMigratedKeysAndHasNoDuplicates() {
        val list = SettingsShareRegistry.listAutoWritableBooleanSettings()
        assertTrue(list.isNotEmpty())
        val keys = list.map { it.storageKey }
        assertEquals(keys.size, keys.toSet().size)
        assertFalse("card_removal_dissolve_enabled" in keys)
        assertFalse("next_watch_hint_enabled" in keys)
        assertFalse("end_screen_next_countdown_enabled" in keys)
    }

    @Test
    fun autoDiscoveredControls_mergeWithoutDuplicatesAndPreserveExplicitPrecedence() {
        val all = NativeSettingsAssistantRegistry.allControls
        val ids = all.map { it.settingId }
        assertEquals("allControls must have unique canonical settingIds", ids.size, ids.toSet().size)

        val explicitIds = NativeSettingsAssistantRegistry.explicitControls.map { it.settingId }.toSet()
        val autoIds = NativeSettingsAssistantRegistry.autoDiscoveredControls.map { it.settingId }.toSet()
        assertTrue("autoDiscoveredControls should discover additional boolean settings", autoIds.isNotEmpty())
        assertTrue(
            "autoDiscoveredControls must never shadow explicit hand-crafted controls",
            explicitIds.intersect(autoIds).isEmpty(),
        )

        val liquidGlass = NativeSettingsAssistantRegistry.findControl("appearance.liquid_glass_enabled")
        assertNotNull(liquidGlass)
        assertEquals(Build.VERSION_CODES.TIRAMISU, liquidGlass?.minSdkInt)

        val backgroundPlayback = NativeSettingsAssistantRegistry.findControl("playback.background_playback_enabled")
        assertNotNull(backgroundPlayback)
        assertTrue(backgroundPlayback?.coupledSettingIds?.isNotEmpty() == true)
    }

    @Test
    fun autoDiscoveredControls_respectSensitivityFilterAndDiscoverSafeBooleanSettings() {
        val autoControls = NativeSettingsAssistantRegistry.autoDiscoveredControls
        assertTrue(
            "Sensitive settings must never be auto-bridged",
            autoControls.none { isSensitiveSettingId(it.settingId) },
        )
        assertNull(
            "Account-related setting must remain blocked by sensitivity filter",
            NativeSettingsAssistantRegistry.findControl("navigation.sidebar_account_switcher_enabled"),
        )

        val gridCustomization = NativeSettingsAssistantRegistry.findControl("appearance.grid_column_customization_enabled")
        assertNotNull(gridCustomization)
        assertTrue(gridCustomization?.valueKind is NativeSettingValueKind.BooleanKind)

        val dynamicUpList = NativeSettingsAssistantRegistry.findControl("home.dynamic_up_list_visible")
        assertNotNull(dynamicUpList)
        assertTrue(dynamicUpList?.valueKind is NativeSettingValueKind.BooleanKind)
    }
}
