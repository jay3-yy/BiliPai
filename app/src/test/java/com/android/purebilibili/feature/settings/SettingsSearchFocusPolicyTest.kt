package com.android.purebilibili.feature.settings

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsSearchFocusPolicyTest {

    @Test
    fun concreteDecoderResultResolvesItsCardKey() {
        assertEquals(SettingsSearchFocusIds.PLAYBACK_DECODER, resolveSettingsItemScrollKey("playback.hw_decode"))
        assertNull(resolveSettingsItemScrollKey(null))
        assertNull(resolveSettingsItemScrollKey("missing.setting"))
    }

    @Test
    fun searchResolvesDetailsAndTheirLocalPositions() {
        fun check(id: String, detail: SettingsDetail, index: Int = 0) {
            assertEquals(detail, settingsDetailFor(settingsFocusKey(id, "")), id)
            assertEquals(index, resolveSettingsSectionFocusIndex(detail.keys, id, ""), id)
        }
        check("appearance.home_publish_time_visible", SettingsDetail.Cards)
        check(ContentDisplaySetting.KEEP_RECOMMEND, SettingsDetail.Refresh)
        check("appearance.grid_column_count", SettingsDetail.Layout)
        check("glass.popup_motion_style", SettingsDetail.Glass, 1)
        check("glass.progressive_blur_radius", SettingsDetail.Glass, 1)
        check("animation.progressive_top_blur_enabled", SettingsDetail.Blur)
        check("animation.bottom_bar_blur_enabled", SettingsDetail.Blur, 1)
        check("animation.predictive_back_enabled", SettingsDetail.Return)
        check("animation.card_transition_enabled", SettingsDetail.Transition, 1)
        check(HAPTIC_TEXTURE_SETTING_ID, SettingsDetail.Touch)
        check(OFFICIAL_VIBRATION_TRACK_SETTING_ID, SettingsDetail.Touch)
        check("appearance.app_orientation_policy", SettingsDetail.Display)
        check(SETTINGS_ICON_GLYPHS_SETTING_ID, SettingsDetail.Controls)
        assertNull(resolveSettingsSectionFocusIndex(SettingsDetail.Glass.keys, "animation.bottom_bar_blur_enabled", "animation_glass"))
    }

    @Test
    fun commonSwitchesRemainOnTheCategoryPage() {
        for (id in listOf("appearance.ui_style", "appearance.md3_color_source",
            "appearance.effective_liquid_glass_enabled", "animation.haptic_feedback_enabled")) {
            assertNull(settingsDetailFor(settingsFocusKey(id, "")), id)
        }
        assertEquals(SettingsDetail.Colors, settingsDetailFor(settingsFocusKey(null, "appearance.dark_theme_schedule")))
    }

    @Test
    fun pageTimeoutDoesNotClearRowThatAlreadyOwnsRequest() {
        try {
            SettingsSearchFocusController.submit(SettingsSearchTarget.PLAYBACK, SettingsSearchFocusIds.PLAYBACK_DECODER, "playback.hw_decode")
            val request = assertNotNull(SettingsSearchFocusController.request.value)
            assertTrue(SettingsSearchFocusController.claim(request.token))
            SettingsSearchFocusController.clearIfUnclaimed(request.token)
            assertEquals(request, SettingsSearchFocusController.request.value)
            SettingsSearchFocusController.clear(request.token)
            assertNull(SettingsSearchFocusController.request.value)
        } finally {
            SettingsSearchFocusController.clear()
        }
    }

    @Test
    fun oldRequestCannotClaimOrClearNewSearch() {
        try {
            SettingsSearchFocusController.submit(SettingsSearchTarget.PLAYBACK, SettingsSearchFocusIds.PLAYBACK_DECODER, "playback.hw_decode")
            val oldRequest = assertNotNull(SettingsSearchFocusController.request.value)
            SettingsSearchFocusController.submit(SettingsSearchTarget.PLAYBACK, SettingsSearchFocusIds.PLAYBACK_SPEED, "playback.remember_last_playback_speed")
            val newRequest = assertNotNull(SettingsSearchFocusController.request.value)
            assertFalse(SettingsSearchFocusController.claim(oldRequest.token))
            SettingsSearchFocusController.clearIfUnclaimed(oldRequest.token)
            assertEquals(newRequest, SettingsSearchFocusController.request.value)
            SettingsSearchFocusController.clearIfUnclaimed(newRequest.token)
            assertNull(SettingsSearchFocusController.request.value)
        } finally {
            SettingsSearchFocusController.clear()
        }
    }

    @Test
    fun appearanceFocusIndex_noLongerHostsTabletNavigationSection() {
        assertNull(
            resolveAppearanceSettingsScrollIndex(
                focusId = SettingsSearchFocusIds.APPEARANCE_TABLET,
                isTablet = true
            )
        )
        assertNull(resolveAppearanceSettingsScrollIndex(SettingsSearchFocusIds.HOME_OVERVIEW, isTablet = true))
        assertEquals(0, resolveHomeSettingsScrollIndex(SettingsSearchFocusIds.HOME_OVERVIEW))
    }

    @Test
    fun playbackSearchLocatesMiniPlayerGroupsAndLaterSections() {
        val page = PlaybackSettingsPage.PLAYBACK
        val focusId = SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER
        assertEquals(1, resolvePlaybackSettingsItemScrollIndex(page, SettingsSearchFocusIds.PLAYBACK_NETWORK, null))
        assertEquals(9, resolvePlaybackSettingsItemScrollIndex(page, focusId, "playback.mini_player_mode"))
        assertEquals(10, resolvePlaybackSettingsItemScrollIndex(page, focusId, "playback.audio_now_playing_bar_delete_button"))
        assertEquals(11, resolvePlaybackSettingsItemScrollIndex(page, focusId, "playback.music_lyrics_ui_style"))
        assertEquals(12, resolvePlaybackSettingsItemScrollIndex(page, focusId, "playback.bluetooth_mono_audio_enabled"))
        assertEquals(13, resolvePlaybackSettingsItemScrollIndex(page, focusId, "playback.audio_mode_auto_pip_enabled"))
        assertEquals(28, resolvePlaybackSettingsItemScrollIndex(page, SettingsSearchFocusIds.PLAYBACK_COMMENTS, null))
        assertEquals(32, resolvePlaybackSettingsItemScrollIndex(page, SettingsSearchFocusIds.PLAYBACK_DEBUG, null))
    }

    @Test
    fun fullscreenSearchLocatesOffscreenItemsInBothPlaybackPages() {
        val focusId = SettingsSearchFocusIds.PLAYBACK_FULLSCREEN
        assertEquals(17, resolvePlaybackSettingsItemScrollIndex(PlaybackSettingsPage.PLAYBACK, focusId, null))
        assertEquals(1, resolvePlaybackSettingsItemScrollIndex(PlaybackSettingsPage.FULLSCREEN, focusId, null))
        assertEquals(19, resolvePlaybackSettingsItemScrollIndex(
            PlaybackSettingsPage.PLAYBACK, focusId, "playback.set_system_brightness_enabled"
        ))
        assertEquals(10, resolvePlaybackSettingsItemScrollIndex(
            PlaybackSettingsPage.FULLSCREEN, focusId, "playback.progress_peak_danmaku_enabled"
        ))
        assertNull(resolvePlaybackSettingsItemScrollIndex(
            PlaybackSettingsPage.COMMENTS, focusId, "playback.progress_peak_danmaku_enabled"
        ))
    }

    @Test
    fun bottomBarFocusIndex_mapsAvailableItemsSection() {
        assertEquals(0, resolveBottomBarSettingsScrollIndex(SettingsSearchFocusIds.BOTTOM_BAR_START))
        assertEquals(1, resolveBottomBarSettingsScrollIndex(SettingsSearchFocusIds.BOTTOM_BAR_BEHAVIOR))
        assertEquals(7, resolveBottomBarSettingsScrollIndex(SettingsSearchFocusIds.BOTTOM_BAR_SEARCH_TABS))
        assertEquals(9, resolveBottomBarSettingsScrollIndex(SettingsSearchFocusIds.BOTTOM_BAR_TABLET))
        assertEquals(13, resolveBottomBarSettingsScrollIndex(SettingsSearchFocusIds.BOTTOM_BAR_AVAILABLE))
    }

    @Test
    fun animationFocusIndex_mapsVisualEffectsSection() {
        assertEquals(0, resolveAnimationSettingsScrollIndex(SettingsSearchFocusIds.ANIMATION_START))
        assertEquals(
            4,
            resolveAnimationSettingsScrollIndex(SettingsSearchFocusIds.ANIMATION_VISUAL_EFFECTS)
        )
    }

    @Test
    fun functionLevelSearchResult_carriesFocusId() {
        val results = resolveSettingsSearchResults("画中画")

        assertTrue(
            results.any {
                it.target == SettingsSearchTarget.PLAYBACK &&
                    it.focusId == SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER
            }
        )
    }

    @Test
    fun sceneSearchTargetsResolveToExistingDetailFocus() {
        assertEquals(
            SettingsSceneDetailFocus(
                target = SettingsSearchTarget.HOME_FEED,
                focusId = SettingsSearchFocusIds.HOME_OVERVIEW
            ),
            resolveSettingsSceneDetailFocus(SettingsSearchTarget.HOME_FEED)
        )
        assertEquals(
            SettingsSceneDetailFocus(
                target = SettingsSearchTarget.BOTTOM_BAR,
                focusId = SettingsSearchFocusIds.BOTTOM_BAR_TOP_TABS
            ),
            resolveSettingsSceneDetailFocus(SettingsSearchTarget.NAVIGATION)
        )
        assertEquals(
            SettingsSceneDetailFocus(
                target = SettingsSearchTarget.PLAYBACK,
                focusId = SettingsSearchFocusIds.PLAYBACK_NETWORK
            ),
            resolveSettingsSceneDetailFocus(SettingsSearchTarget.PLAYBACK_QUALITY)
        )
        assertEquals(
            SettingsSceneDetailFocus(
                target = SettingsSearchTarget.PLAYBACK,
                focusId = SettingsSearchFocusIds.PLAYBACK_FULLSCREEN
            ),
            resolveSettingsSceneDetailFocus(SettingsSearchTarget.FULLSCREEN_GESTURE)
        )
        assertEquals(
            SettingsSceneDetailFocus(
                target = SettingsSearchTarget.PLAYBACK,
                focusId = SettingsSearchFocusIds.PLAYBACK_COMMENTS
            ),
            resolveSettingsSceneDetailFocus(SettingsSearchTarget.INTERACTION_COMMENT)
        )
        assertEquals(
            SettingsSceneDetailFocus(
                target = SettingsSearchTarget.PLAYBACK,
                focusId = SettingsSearchFocusIds.PLAYBACK_DEBUG
            ),
            resolveSettingsSceneDetailFocus(SettingsSearchTarget.DIAGNOSTICS)
        )
    }

    @Test
    fun playbackScrollIndexAccountsForNearbyHandoffSectionWhenEnabled() {
        val withoutNearby = resolvePlaybackSettingsItemScrollIndex(
            page = PlaybackSettingsPage.PLAYBACK,
            focusId = SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
            settingId = null,
            includeNearbyHandoff = false,
        )
        val withNearby = resolvePlaybackSettingsItemScrollIndex(
            page = PlaybackSettingsPage.PLAYBACK,
            focusId = SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
            settingId = null,
            includeNearbyHandoff = true,
        )
        val nearbyIndex = resolvePlaybackSettingsItemScrollIndex(
            page = PlaybackSettingsPage.PLAYBACK,
            focusId = "playback_nearby_handoff",
            settingId = "playback.nearby_handoff",
            includeNearbyHandoff = true,
        )

        assertNotNull(withoutNearby)
        assertNotNull(withNearby)
        assertNotNull(nearbyIndex)
        assertEquals(withoutNearby + 2, withNearby)
        assertEquals(withNearby - 2, nearbyIndex)
    }
}
