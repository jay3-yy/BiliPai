package com.android.purebilibili.feature.settings.share

import com.android.purebilibili.core.store.SettingsManager
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BundledDefaultSettingsProfileTest {
    private fun readProfile(): SettingsShareProfile {
        val asset = sequenceOf(
            File("src/main/assets/default_settings_profile.json"),
            File("app/src/main/assets/default_settings_profile.json"),
        ).first { it.isFile }
        return Json.decodeFromString(SettingsShareProfile.serializer(), asset.readText())
    }

    @Test
    fun bundledProfileHasNoSilentlySkippedSettings() {
        val profile = readProfile()
        val preview = resolveSettingsShareImportPreview(
            profile = profile,
            definitions = SettingsManager.getShareableSettingsEntryDefinitions(),
        )
        assertTrue(preview.skippedKeys.isEmpty(), "Unrecognized defaults: ${preview.skippedKeys}")
    }

    @Test
    fun shareRegistryIncludesAutoExitFullscreenModeKey() {
        val keys = SettingsManager.getShareableSettingsEntryDefinitions().map { it.storageKey }.toSet()
        assertTrue("auto_exit_fullscreen_mode" in keys)
    }

    @Test
    fun firstInstallUsesBalancedDefaultsAndHasNoDeadKeys() {
        val profile = readProfile()
        assertTrue("video_transition_mode" !in profile.sections.appearance)
        assertTrue("bg_play" !in profile.sections.playback)

        assertEquals(JsonPrimitive(true), profile.sections.appearance["card_transition_enabled"])
        assertEquals(JsonPrimitive(true), profile.sections.appearance["ui_entrance_animation_enabled"])
        assertEquals(JsonPrimitive(true), profile.sections.appearance["video_card_long_press_action_enabled"])
        assertEquals(JsonPrimitive("THIN"), profile.sections.appearance["blur_intensity"])
        listOf(
            "live_surface_card_transition_enabled",
            "skeleton_breathing_enabled",
            "android_native_liquid_glass_enabled",
            "header_blur_enabled",
            "video_transition_realtime_blur_enabled",
            "miuix_transition_blur_enabled",
            "home_hero_carousel_autoplay_enabled",
        ).forEach { key ->
            assertEquals(JsonPrimitive(false), profile.sections.appearance[key], key)
        }

        listOf(
            "click_to_play",
            "stop_playback_on_exit",
            "hw_decode",
            "auto_play",
            "resume_playback_prompt_enabled",
            "video_ai_summary_entry_enabled",
            "video_note_enabled",
        ).forEach { key ->
            assertEquals(JsonPrimitive(true), profile.sections.playback[key], key)
        }
        listOf(
            "space_played_video_locate_prompt_enabled",
            "completion_keepsake_prompt_enabled",
            "background_playback_enabled",
            "auto_highest_quality",
            "live_auto_mini_player_enabled",
            "resilient_video_buffer",
        ).forEach { key ->
            assertEquals(JsonPrimitive(false), profile.sections.playback[key], key)
        }
        assertEquals(JsonPrimitive(0), profile.sections.playback["playback_completion_behavior"])
        assertEquals(JsonPrimitive(0), profile.sections.playback["data_saver_mode"])
        assertEquals(JsonPrimitive(2), profile.sections.playback["end_screen_next_prompt_mode"])
        assertEquals(JsonPrimitive(80), profile.sections.playback["wifi_default_quality"])
        assertEquals(JsonPrimitive(64), profile.sections.playback["mobile_default_quality"])
        assertEquals(JsonPrimitive(400), profile.sections.playback["live_wifi_quality"])
        assertEquals(JsonPrimitive(250), profile.sections.playback["live_mobile_quality"])

        assertEquals(JsonPrimitive(7), profile.sections.gesture["portrait_player_collapse_mode"])
        assertEquals(JsonPrimitive(true), profile.sections.gesture["portrait_swipe_to_fullscreen"])
        assertEquals(JsonPrimitive(2), profile.sections.navigation["home_header_collapse_mode"])
        assertEquals(JsonPrimitive(true), profile.sections.navigation["header_collapse_enabled"])
        assertEquals(JsonPrimitive(1), profile.sections.navigation["common_list_header_collapse_mode"])
    }
}
