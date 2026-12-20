package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.plugin.BuiltinPluginIds
import com.android.purebilibili.core.plugin.BuiltinPluginRegistry
import com.android.purebilibili.core.plugin.resolvePluginDefaultEnabled
import com.android.purebilibili.navigation3.*
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsAssistantNavigationTest {
    @Test
    fun pluginSwitchHidesEntryAndRemainsOffAfterRegistration() = runTest {
        var stored: Boolean? = null
        fun registry() = BuiltinPluginRegistry(
            readEnabled = { stored ?: resolvePluginDefaultEnabled(it) },
            writeEnabled = { _, enabled -> stored = enabled },
            onFailure = { _, error -> throw error },
            onEnabledChanged = { _, _ -> },
        )
        val first = registry()
        first.register(SettingsAssistantPlugin)
        assertEquals(true, settingsAssistantEnabled(first.pluginsFlow.value))
        first.setEnabled(BuiltinPluginIds.SETTINGS_ASSISTANT, false)
        assertEquals(false, settingsAssistantEnabled(first.pluginsFlow.value))
        val restored = registry()
        restored.register(SettingsAssistantPlugin)
        assertEquals(false, settingsAssistantEnabled(restored.pluginsFlow.value))
        restored.setEnabled(BuiltinPluginIds.SETTINGS_ASSISTANT, true)
        assertEquals(true, settingsAssistantEnabled(restored.pluginsFlow.value))
    }

    @Test
    fun assistantReturnsToItsSourceAfterVisitingConfigOrCategory() {
        val assistant = BiliPaiNavKey.SettingsAssistant
        assertEquals(assistant, legacyRouteToBiliPaiNavKey(assistant.toLegacyRoute()))
        assertEquals(BiliPaiNavEntryContentRole.SETTINGS_ASSISTANT, resolveBiliPaiNavEntryContentRole(assistant))
        assertTrue(isSettingsNavHierarchyTransition("settings", assistant.routeBase))
        for (owner in listOf(BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings)) {
            val stack = pushBiliPaiNavKey(listOf(owner), assistant)
            assertTrue(isSettingsContainerBoundary(true, stack, assistant, owner))
            val config = BiliPaiNavKey.BuiltinPluginSettings(BuiltinPluginIds.SETTINGS_ASSISTANT)
            assertEquals(stack, popBiliPaiNavKey(pushBiliPaiNavKey(stack, config)))
            val category = BiliPaiNavKey.SettingsCategory(SettingsRootCategory.STORAGE_BACKUP)
            assertEquals(stack, popBiliPaiNavKey(pushOrReplaceSettingsCategoryNavKey(stack, category)))
            assertEquals(listOf(owner), popBiliPaiNavKey(stack))
        }
    }

    @Test
    fun settingsSearchFindsAssistantAndNavigatesDirectly() {
        val matches = resolveSettingsSearchResults("MCP", maxResults = 10, includeFoldableUnfoldSettings = false)
        val assistant = matches.firstOrNull { it.settingId == SETTINGS_ASSISTANT_SETTING_ID }
        assertTrue(assistant != null, "Expected MCP query to match AI settings assistant")
        assertEquals(BiliPaiNavKey.SettingsAssistant, resolveSettingsSearchNavigation(assistant))
    }
}
