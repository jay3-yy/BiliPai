package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DanmakuSettingsMappingPolicyTest {

    private val portraitScope = DanmakuSettingsScope.PORTRAIT
    private val landscapeScope = DanmakuSettingsScope.LANDSCAPE

    @Test
    fun disablingTapOperationsAppliesToBothScopesWithoutHidingDanmaku() {
        val prefs = mutablePreferencesOf()
        for (scope in listOf(portraitScope, landscapeScope)) {
            assertTrue(mapDanmakuSettingsFromPreferences(prefs, scope).tapInteractionEnabled)
        }
        prefs[booleanPreferencesKey("danmaku_tap_interaction_enabled")] = false
        for (scope in listOf(portraitScope, landscapeScope)) {
            val settings = mapDanmakuSettingsFromPreferences(prefs, scope)
            assertFalse(settings.tapInteractionEnabled)
            assertTrue(settings.enabled)
            assertFalse(settings.hideInteractiveCommands)
        }
        prefs[booleanPreferencesKey("danmaku_tap_interaction_enabled")] = true
        for (scope in listOf(portraitScope, landscapeScope)) {
            assertTrue(mapDanmakuSettingsFromPreferences(prefs, scope).tapInteractionEnabled)
        }
    }

    @Test
    fun arbitraryDisplayAreaValues_preservePiliSelections() {
        assertEquals(0.1f, normalizeDanmakuDisplayArea(0f))
        assertEquals(0.33f, normalizeDanmakuDisplayArea(0.33f))
        assertEquals(0.6f, normalizeDanmakuDisplayArea(0.6f))
        assertEquals(0.63f, normalizeDanmakuDisplayArea(0.63f))
        assertEquals(1f, normalizeDanmakuDisplayArea(2f))
        assertEquals(0.5f, normalizeDanmakuDisplayArea(Float.NaN))
    }

    @Test
    fun populatedPreferences_normalizeFullscreenPanelWidthToThird() {
        val prefs = mutablePreferencesOf(
            booleanPreferencesKey("danmaku_enabled") to false,
            floatPreferencesKey("danmaku_opacity") to 0.3f,
            floatPreferencesKey("danmaku_font_scale") to 1.3f,
            floatPreferencesKey("danmaku_speed") to 1.6f,
            floatPreferencesKey("danmaku_area") to 0.75f,
            intPreferencesKey("danmaku_font_weight") to 8,
            floatPreferencesKey("danmaku_stroke_width") to 4.2f,
            intPreferencesKey("danmaku_text_color") to 0x00FFD86F,
            floatPreferencesKey("danmaku_line_height") to 2.1f,
            floatPreferencesKey("danmaku_scroll_duration_seconds") to 12.5f,
            floatPreferencesKey("danmaku_static_duration_seconds") to 9.5f,
            booleanPreferencesKey("danmaku_scroll_fixed_velocity") to true,
            booleanPreferencesKey("danmaku_static_to_scroll") to true,
            booleanPreferencesKey("danmaku_massive_mode") to true,
            booleanPreferencesKey("danmaku_merge_duplicates") to false,
            intPreferencesKey("danmaku_duplicate_merge_window_ms") to 1200,
            intPreferencesKey("danmaku_duplicate_merge_count_threshold") to 4,
            booleanPreferencesKey("danmaku_allow_scroll") to false,
            booleanPreferencesKey("danmaku_allow_top") to false,
            booleanPreferencesKey("danmaku_allow_bottom") to false,
            booleanPreferencesKey("danmaku_allow_colorful") to false,
            booleanPreferencesKey("danmaku_allow_special") to false,
            booleanPreferencesKey("danmaku_block_attention_commands") to true,
            booleanPreferencesKey("danmaku_smart_occlusion") to true,
            intPreferencesKey("danmaku_fullscreen_panel_width_mode") to DanmakuPanelWidthMode.HALF.value,
            stringPreferencesKey("danmaku_block_rules") to "剧透\n广告\n  \n测试"
        )

        val result = mapDanmakuSettingsFromPreferences(prefs, portraitScope)

        assertFalse(result.enabled)
        assertEquals(0.3f, result.opacity)
        assertEquals(1.3f, result.fontScale)
        assertEquals(1.6f, result.speed)
        assertEquals(0.75f, result.displayArea)
        assertFalse(result.mergeDuplicates)
        assertFalse(result.allowScroll)
        assertFalse(result.allowTop)
        assertFalse(result.allowBottom)
        assertFalse(result.allowColorful)
        assertFalse(result.allowSpecial)
        assertTrue(result.hideInteractiveCommands)
        assertTrue(result.blockAttentionCommands)
        assertTrue(result.smartOcclusion)
        assertEquals(DanmakuPanelWidthMode.THIRD, result.fullscreenPanelWidthMode)
        assertEquals("剧透\n广告\n  \n测试", result.blockRulesRaw)
        assertEquals(listOf("剧透", "广告", "测试"), result.blockRules)
        assertEquals(8, propertyValue<Int>(result, "fontWeight"))
        assertEquals(4.2f, propertyValue<Float>(result, "strokeWidth"))
        assertEquals(0xFFFFD86F.toInt(), propertyValue<Int>(result, "textColor"))
        assertEquals(2.1f, propertyValue<Float>(result, "lineHeight"))
        assertEquals(12.5f, propertyValue<Float>(result, "scrollDurationSeconds"))
        assertEquals(9.5f, propertyValue<Float>(result, "staticDurationSeconds"))
        assertEquals(1200, propertyValue<Int>(result, "duplicateMergeWindowMs"))
        assertEquals(4, propertyValue<Int>(result, "duplicateMergeCountThreshold"))
        assertTrue(propertyValue<Boolean>(result, "scrollFixedVelocity"))
        assertTrue(propertyValue<Boolean>(result, "staticDanmakuToScroll"))
        assertTrue(propertyValue<Boolean>(result, "massiveMode"))
    }

    @Test
    fun persistedFontScale_supportsPiliMinimum() {
        val prefs = mutablePreferencesOf(
            floatPreferencesKey("danmaku_font_scale") to 0.2f
        )

        val result = mapDanmakuSettingsFromPreferences(prefs, portraitScope)

        assertEquals(0.5f, result.fontScale)
    }

    @Test
    fun persistedMergeWindow_supportsLongWindowsAndCapsTheUpperBoundary() {
        val longWindow = mapDanmakuSettingsFromPreferences(
            mutablePreferencesOf(intPreferencesKey("danmaku_duplicate_merge_window_ms") to 9_000),
            portraitScope
        )
        val oversizedWindow = mapDanmakuSettingsFromPreferences(
            mutablePreferencesOf(intPreferencesKey("danmaku_duplicate_merge_window_ms") to 20_000),
            portraitScope
        )

        assertEquals(9_000, longWindow.duplicateMergeWindowMs)
        assertEquals(15_000, oversizedWindow.duplicateMergeWindowMs)
    }

    @Test
    fun legacySubsecondMergeWindow_isRaisedToOneSecond() {
        val prefs = mutablePreferencesOf(
            intPreferencesKey("danmaku_duplicate_merge_window_ms") to 100
        )

        val result = mapDanmakuSettingsFromPreferences(prefs, portraitScope)

        assertEquals(1_000, result.duplicateMergeWindowMs)
    }

    @Test
    fun persistedDisplayArea_preservesSelectedValue() {
        val prefs = mutablePreferencesOf(
            floatPreferencesKey("danmaku_area") to 0.33f
        )

        val result = mapDanmakuSettingsFromPreferences(prefs, portraitScope)

        assertEquals(0.33f, result.displayArea)
    }

    @Test
    fun invalidFullscreenPanelWidthMode_fallsBackToThirdWidth() {
        val prefs = mutablePreferencesOf(
            intPreferencesKey("danmaku_fullscreen_panel_width_mode") to 99
        )

        val result = mapDanmakuSettingsFromPreferences(prefs, portraitScope)

        assertEquals(DanmakuPanelWidthMode.THIRD, result.fullscreenPanelWidthMode)
    }

    @Test
    fun smartOcclusion_preservesOptInAcrossPlaybackProfiles() {
        val inlineOnly = mutablePreferencesOf(
            booleanPreferencesKey("danmaku_portrait_smart_occlusion") to true,
            booleanPreferencesKey("danmaku_landscape_smart_occlusion") to false,
        )
        val fullscreenOnly = mutablePreferencesOf(
            booleanPreferencesKey("danmaku_portrait_smart_occlusion") to false,
            booleanPreferencesKey("danmaku_landscape_smart_occlusion") to true,
        )
        val sharedDisabled = mutablePreferencesOf(
            booleanPreferencesKey("danmaku_smart_occlusion") to false,
        )
        for (profile in DanmakuSettingsScope.entries) {
            assertTrue(mapDanmakuSettingsFromPreferences(inlineOnly, profile).smartOcclusion)
            assertTrue(mapDanmakuSettingsFromPreferences(fullscreenOnly, profile).smartOcclusion)
            assertFalse(mapDanmakuSettingsFromPreferences(sharedDisabled, profile).smartOcclusion)
        }
    }

    @Test
    fun portraitDisplayAreaMode_survivesInlineAndFullscreenProfileSelection() {
        val screenTopPrefs = mutablePreferencesOf(
            intPreferencesKey("danmaku_portrait_display_area_mode") to
                PortraitDanmakuDisplayAreaMode.SCREEN_TOP.value
        )
        val videoViewportPrefs = mutablePreferencesOf(
            intPreferencesKey("danmaku_portrait_display_area_mode") to
                PortraitDanmakuDisplayAreaMode.VIDEO_VIEWPORT.value
        )
        val fullScreenPrefs = mutablePreferencesOf(
            intPreferencesKey("danmaku_portrait_display_area_mode") to
                PortraitDanmakuDisplayAreaMode.FULL_SCREEN.value
        )

        for (profile in DanmakuSettingsScope.entries) {
            assertEquals(
                PortraitDanmakuDisplayAreaMode.SCREEN_TOP,
                mapDanmakuSettingsFromPreferences(screenTopPrefs, profile).portraitDisplayAreaMode
            )
            assertEquals(
                PortraitDanmakuDisplayAreaMode.VIDEO_VIEWPORT,
                mapDanmakuSettingsFromPreferences(videoViewportPrefs, profile).portraitDisplayAreaMode
            )
            assertEquals(
                PortraitDanmakuDisplayAreaMode.FULL_SCREEN,
                mapDanmakuSettingsFromPreferences(fullScreenPrefs, profile).portraitDisplayAreaMode
            )
        }
    }

    @Test
    fun portraitScope_fallsBackToLegacyPreferences_whenScopedKeysAreMissing() {
        val prefs = mutablePreferencesOf(
            booleanPreferencesKey("danmaku_enabled") to false,
            floatPreferencesKey("danmaku_opacity") to 0.42f,
            floatPreferencesKey("danmaku_font_scale") to 1.4f,
            floatPreferencesKey("danmaku_speed") to 1.6f,
            floatPreferencesKey("danmaku_area") to 0.75f,
            booleanPreferencesKey("danmaku_merge_duplicates") to false,
            booleanPreferencesKey("danmaku_allow_scroll") to false,
            booleanPreferencesKey("danmaku_allow_top") to false,
            booleanPreferencesKey("danmaku_allow_bottom") to false,
            booleanPreferencesKey("danmaku_allow_colorful") to false,
            booleanPreferencesKey("danmaku_allow_special") to false,
            booleanPreferencesKey("danmaku_smart_occlusion") to true,
            stringPreferencesKey("danmaku_block_rules") to "剧透\n测试"
        )

        val result = mapDanmakuSettingsFromPreferences(prefs, portraitScope)

        assertFalse(result.enabled)
        assertEquals(0.42f, result.opacity)
        assertEquals(1.4f, result.fontScale)
        assertEquals(1.6f, result.speed)
        assertEquals(0.75f, result.displayArea)
        assertFalse(result.mergeDuplicates)
        assertFalse(result.allowScroll)
        assertFalse(result.allowTop)
        assertFalse(result.allowBottom)
        assertFalse(result.allowColorful)
        assertFalse(result.allowSpecial)
        assertTrue(result.smartOcclusion)
        assertEquals(listOf("剧透", "测试"), result.blockRules)
    }

    @Test
    fun landscapeScope_fallsBackToLegacyPreferences_whenScopedKeysAreMissing() {
        val prefs = mutablePreferencesOf(
            floatPreferencesKey("danmaku_opacity") to 0.61f,
            floatPreferencesKey("danmaku_font_scale") to 1.8f,
            floatPreferencesKey("danmaku_speed") to 0.8f,
            floatPreferencesKey("danmaku_area") to 1.0f
        )

        val result = mapDanmakuSettingsFromPreferences(prefs, landscapeScope)

        assertEquals(0.61f, result.opacity)
        assertEquals(1.8f, result.fontScale)
        assertEquals(0.8f, result.speed)
        assertEquals(1.0f, result.displayArea)
    }

    @Test
    fun opacityFollowsTheSavedModeWhenTheOtherModeHasNoOverride() {
        for (savedScope in DanmakuSettingsScope.entries) {
            val prefs = mutablePreferencesOf(
                floatPreferencesKey("danmaku_opacity") to 0.8f,
                floatPreferencesKey("danmaku_${savedScope.keyPrefix}_opacity") to 0f,
            )

            assertEquals(0f, mapDanmakuSettingsFromPreferences(prefs, portraitScope).opacity)
            assertEquals(0f, mapDanmakuSettingsFromPreferences(prefs, landscapeScope).opacity)
        }
    }

    @Test
    fun sharedPreferences_keepFontScaleIndependentWhileSharingEnabledLineHeightAndArea() {
        val prefs = mutablePreferencesOf(
            booleanPreferencesKey("danmaku_portrait_enabled") to true,
            booleanPreferencesKey("danmaku_landscape_enabled") to false,
            floatPreferencesKey("danmaku_portrait_font_scale") to 0.9f,
            floatPreferencesKey("danmaku_landscape_font_scale") to 1.6f,
            floatPreferencesKey("danmaku_portrait_line_height") to 1.6f,
            floatPreferencesKey("danmaku_landscape_line_height") to 1.1f,
            floatPreferencesKey("danmaku_portrait_area") to 0.25f,
            floatPreferencesKey("danmaku_landscape_area") to 0.75f,
            floatPreferencesKey("danmaku_opacity") to 0.4f,
            floatPreferencesKey("danmaku_portrait_opacity") to 0.55f,
            floatPreferencesKey("danmaku_landscape_opacity") to 0.72f,
            floatPreferencesKey("danmaku_portrait_stroke_width") to 1.2f,
            floatPreferencesKey("danmaku_landscape_stroke_width") to 3.8f,
            intPreferencesKey("danmaku_portrait_font_weight") to 3,
            intPreferencesKey("danmaku_landscape_font_weight") to 7,
            intPreferencesKey("danmaku_portrait_text_color") to 0xFF00FF00.toInt(),
            intPreferencesKey("danmaku_landscape_text_color") to 0xFFFF6699.toInt(),
            stringPreferencesKey("danmaku_portrait_block_rules") to "竖屏",
            stringPreferencesKey("danmaku_landscape_block_rules") to "横屏"
        )

        val portrait = mapDanmakuSettingsFromPreferences(prefs, portraitScope)
        val landscape = mapDanmakuSettingsFromPreferences(prefs, landscapeScope)

        assertFalse(portrait.enabled)
        assertFalse(landscape.enabled)
        assertEquals(0.9f, portrait.fontScale)
        assertEquals(1.6f, landscape.fontScale)
        assertEquals(1.1f, portrait.lineHeight)
        assertEquals(1.1f, landscape.lineHeight)
        assertEquals(0.75f, portrait.displayArea)
        assertEquals(0.75f, landscape.displayArea)
        assertEquals(0.55f, portrait.opacity)
        assertEquals(0.72f, landscape.opacity)
        assertEquals(3.8f, propertyValue<Float>(portrait, "strokeWidth"))
        assertEquals(3.8f, propertyValue<Float>(landscape, "strokeWidth"))
        assertEquals(7, propertyValue<Int>(portrait, "fontWeight"))
        assertEquals(7, propertyValue<Int>(landscape, "fontWeight"))
        assertEquals(0xFFFF6699.toInt(), propertyValue<Int>(portrait, "textColor"))
        assertEquals(0xFFFF6699.toInt(), propertyValue<Int>(landscape, "textColor"))
        assertEquals(listOf("竖屏"), portrait.blockRules)
        assertEquals(listOf("横屏"), landscape.blockRules)
    }

    @Test
    fun firstFontScaleEditPreservesTheOtherOrientationForEveryLegacySource() {
        for (editedScope in DanmakuSettingsScope.entries) {
            for (legacyKey in listOf(
                "danmaku_font_scale",
                "danmaku_portrait_font_scale",
                "danmaku_landscape_font_scale",
            )) {
                val prefs = mutablePreferencesOf(floatPreferencesKey(legacyKey) to 1.4f)
                SettingsManager.updateDanmakuFontScalePreferences(prefs, 0.8f, editedScope)
                val otherScope = if (editedScope == portraitScope) landscapeScope else portraitScope
                assertEquals(0.8f, mapDanmakuSettingsFromPreferences(prefs, editedScope).fontScale)
                assertEquals(1.4f, mapDanmakuSettingsFromPreferences(prefs, otherScope).fontScale)
                SettingsManager.updateDanmakuFontScalePreferences(prefs, 1.7f, otherScope)
                assertEquals(0.8f, mapDanmakuSettingsFromPreferences(prefs, editedScope).fontScale)
                assertEquals(1.7f, mapDanmakuSettingsFromPreferences(prefs, otherScope).fontScale)
            }
        }
    }

    @Test
    fun firstFontScaleEditKeepsDefaultForUntouchedOrientationAndClampsEditedValue() {
        for (editedScope in DanmakuSettingsScope.entries) {
            val prefs = mutablePreferencesOf()
            val otherScope = if (editedScope == portraitScope) landscapeScope else portraitScope
            SettingsManager.updateDanmakuFontScalePreferences(prefs, 5f, editedScope)
            assertEquals(2.5f, mapDanmakuSettingsFromPreferences(prefs, editedScope).fontScale)
            assertEquals(1f, mapDanmakuSettingsFromPreferences(prefs, otherScope).fontScale)
            SettingsManager.updateDanmakuFontScalePreferences(prefs, Float.NaN, editedScope)
            assertEquals(1f, mapDanmakuSettingsFromPreferences(prefs, editedScope).fontScale)
            assertEquals(1f, mapDanmakuSettingsFromPreferences(prefs, otherScope).fontScale)
        }
    }

    @Test
    fun sharedPreferences_fallBackToLegacyPortraitValues_whenLandscapeValueMissing() {
        val prefs = mutablePreferencesOf(
            booleanPreferencesKey("danmaku_portrait_enabled") to false,
            floatPreferencesKey("danmaku_portrait_font_scale") to 1.4f,
            floatPreferencesKey("danmaku_portrait_line_height") to 1.3f,
            floatPreferencesKey("danmaku_portrait_area") to 0.75f
        )

        val portrait = mapDanmakuSettingsFromPreferences(prefs, portraitScope)
        val landscape = mapDanmakuSettingsFromPreferences(prefs, landscapeScope)

        assertFalse(portrait.enabled)
        assertFalse(landscape.enabled)
        assertEquals(1.4f, portrait.fontScale)
        assertEquals(1.4f, landscape.fontScale)
        assertEquals(1.3f, portrait.lineHeight)
        assertEquals(1.3f, landscape.lineHeight)
        assertEquals(0.75f, portrait.displayArea)
        assertEquals(0.75f, landscape.displayArea)
    }

    @Test
    fun removeLegacyDanmakuCloudSyncPreference_deletesOnlyRetiredKey() {
        val prefs = mutablePreferencesOf(
            booleanPreferencesKey("danmaku_cloud_sync_enabled") to true,
            floatPreferencesKey("danmaku_opacity") to 0.7f
        )

        assertTrue(SettingsManager.removeLegacyDanmakuCloudSyncPreference(prefs))
        assertFalse(prefs.contains(booleanPreferencesKey("danmaku_cloud_sync_enabled")))
        assertEquals(0.7f, prefs[floatPreferencesKey("danmaku_opacity")])
        assertFalse(SettingsManager.removeLegacyDanmakuCloudSyncPreference(prefs))
    }

    @Test
    fun emptyPreferences_alignOutOfBoxDefaultsAcrossSettingsAndEngineConfig() {
        val prefs = mutablePreferencesOf()
        val mapped = mapDanmakuSettingsFromPreferences(prefs, portraitScope)
        val modelDefaults = DanmakuSettings()
        val engineDefaults = com.android.purebilibili.feature.video.danmaku.DanmakuConfig()

        assertEquals(modelDefaults, mapped)
        assertEquals(0.8f, mapped.opacity)
        assertEquals(1.0f, mapped.fontScale)
        assertEquals(1.0f, mapped.speed)
        assertEquals(0.5f, mapped.displayArea)
        assertEquals(5, mapped.fontWeight)
        assertEquals(1.0f, mapped.strokeWidth)
        assertEquals(0, mapped.textColor)
        assertEquals(1.2f, mapped.lineHeight)
        assertEquals(8.0f, mapped.scrollDurationSeconds)
        assertEquals(4.0f, mapped.staticDurationSeconds)
        assertTrue(mapped.mergeDuplicates)

        assertEquals(mapped.opacity, engineDefaults.opacity)
        assertEquals(mapped.fontScale, engineDefaults.fontScale)
        assertEquals(mapped.speed, engineDefaults.speedFactor)
        assertEquals(mapped.displayArea, engineDefaults.displayAreaRatio)
        assertEquals(mapped.fontWeight, engineDefaults.fontWeight)
        assertEquals(mapped.strokeWidth, engineDefaults.strokeWidth)
        assertEquals(mapped.textColor, engineDefaults.textColor)
        assertEquals(mapped.lineHeight, engineDefaults.lineHeight)
        assertEquals(mapped.scrollDurationSeconds, engineDefaults.scrollDurationSeconds)
        assertEquals(mapped.staticDurationSeconds, engineDefaults.staticDurationSeconds)
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> propertyValue(instance: Any, name: String): T {
        val upperName = name.replaceFirstChar { it.uppercase() }
        val getter = instance.javaClass.methods.firstOrNull {
            it.name == "get$upperName" || it.name == "is$upperName"
        }
        assertNotNull(getter, "Expected property `$name` to exist on ${instance.javaClass.simpleName}")
        return getter.invoke(instance) as T
    }
}
