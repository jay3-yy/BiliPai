package com.android.purebilibili.feature.settings

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.android.purebilibili.core.store.KEY_THEME_SELECTION
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.theme.AppUiStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppearanceRecipeStoreTest {
    @Test
    fun undoGlassRestoresBlurAndColorWithoutRevertingOtherEdits() = with(SettingsManager) {
        val preferences = mutablePreferencesOf(
            KEY_THEME_SELECTION to AppUiStyle.MIUIX.name,
            KEY_HEADER_BLUR_ENABLED to true,
            KEY_BOTTOM_BAR_BLUR_ENABLED to true,
            KEY_MD3_COLOR_SOURCE to Md3ColorSource.CUSTOM.name,
        )
        val before = preferences.toMutablePreferences()
        val undo = assertNotNull(applyAppearancePreferences(preferences, AppearanceSceneRecipe.LIQUID_GLASS))
        assertEquals(AppUiStyle.MIUIX.name, preferences[KEY_THEME_SELECTION])
        assertEquals(true, preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED])
        assertEquals(false, preferences[KEY_HEADER_BLUR_ENABLED])
        assertEquals(false, preferences[KEY_BOTTOM_BAR_BLUR_ENABLED])
        assertEquals(Md3ColorSource.FOLLOW_WALLPAPER.name, preferences[KEY_MD3_COLOR_SOURCE])
        preferences[KEY_DARK_SCHEDULE_START] = 1200
        assertTrue(undo.restore(preferences))
        before[KEY_DARK_SCHEDULE_START] = 1200
        assertEquals(before.asMap(), preferences.asMap())
    }

    @Test
    fun undoDoesNotReactivateHeaderBlurOverNewProgressiveBlur() = with(SettingsManager) {
        val preferences = mutablePreferencesOf(KEY_HEADER_BLUR_ENABLED to true)
        val undo = assertNotNull(applyAppearancePreferences(preferences, AppearanceSceneRecipe.LIQUID_GLASS))
        preferences[KEY_PROGRESSIVE_TOP_BLUR_ENABLED] = true
        val edited = preferences.toPreferences()
        assertFalse(undo.restore(preferences))
        assertEquals(edited, preferences)
    }

    @Test
    fun nightRecipeKeepsScheduleTimesAndRestoresMissingKeys() = with(SettingsManager) {
        val preferences = mutablePreferencesOf(
            KEY_DARK_SCHEDULE_ENABLED to true,
            KEY_DARK_SCHEDULE_START to 1260,
            KEY_DARK_SCHEDULE_END to 360,
        )
        val before = preferences.toPreferences()
        val undo = assertNotNull(applyAppearancePreferences(preferences, AppearanceSceneRecipe.MIDNIGHT_AMOLED))
        assertEquals(false, preferences[KEY_DARK_SCHEDULE_ENABLED])
        assertEquals(1260, preferences[KEY_DARK_SCHEDULE_START])
        assertEquals(DarkThemeStyle.AMOLED.value, preferences[KEY_DARK_THEME_STYLE])
        assertNull(applyAppearancePreferences(preferences, AppearanceSceneRecipe.MIDNIGHT_AMOLED))
        assertTrue(undo.restore(preferences))
        assertEquals(before, preferences)
    }

    @Test
    fun changingStyleAfterPresetBlocksTheEntireUndo() = with(SettingsManager) {
        val preferences = mutablePreferencesOf(KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED to true)
        val undo = assertNotNull(applyAppearancePreferences(preferences, AppearanceSceneRecipe.NATIVE_MD3))
        assertEquals(AppUiStyle.MATERIAL3.name, preferences[KEY_THEME_SELECTION])
        applyAppearancePreferences(preferences, AppearanceSceneRecipe.FLUID_MIUIX)
        assertFalse(undo.restore(preferences))
        assertEquals(AppUiStyle.MIUIX.name, preferences[KEY_THEME_SELECTION])
        assertEquals(false, preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED])
    }
}
