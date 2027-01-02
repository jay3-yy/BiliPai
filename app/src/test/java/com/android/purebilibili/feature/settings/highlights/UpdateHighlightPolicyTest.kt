package com.android.purebilibili.feature.settings.highlights

import com.android.purebilibili.core.store.AppThemeSettings
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.SeedPaletteStyle
import com.android.purebilibili.feature.settings.Md3ColorSource
import com.materialkolor.PaletteStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateHighlightPolicyTest {
    @Test
    fun upgradeFrom704Offers0159HighlightsOnceAndKeepsManualReviewAvailable() {
        val upgraded = prepareUpdateHighlights(UpdateHighlightHistory(lastVersionCode = 704), 705, true)
        val entries = latestReleaseHighlights(705)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 705 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertEquals(1, entries.count { it.action == UpdateHighlightAction.OPEN_APPEARANCE_SETTINGS })
        assertEquals(1, entries.count { it.action == UpdateHighlightAction.OPEN_LISTEN_VIDEO })
        assertEquals(1, entries.count { it.action == UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS })
        assertEquals(entries, resolveAutomaticReleaseHighlights(705, upgraded.pendingIds, AppThemeSettings()))
        val handled = upgraded.copy(pendingIds = emptySet(), handledIds = upgraded.pendingIds)
        assertEquals(handled, prepareUpdateHighlights(handled, 705, true))
        assertTrue(resolveAutomaticReleaseHighlights(705, handled.pendingIds, AppThemeSettings()).isEmpty())
        assertEquals(entries, latestReleaseHighlights(705))
    }

    @Test
    fun upgradeFrom703Offers0158HighlightsOnceAndKeepsManualReviewAvailable() {
        val upgraded = prepareUpdateHighlights(UpdateHighlightHistory(lastVersionCode = 703), 704, true)
        val entries = latestReleaseHighlights(704)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 704 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertEquals(1, entries.count { it.action == UpdateHighlightAction.OPEN_PLAYBACK_SETTINGS })
        assertEquals(1, entries.count { it.action == UpdateHighlightAction.OPEN_APPEARANCE_SETTINGS })
        assertEquals(entries, resolveAutomaticReleaseHighlights(704, upgraded.pendingIds, AppThemeSettings()))
        val handled = upgraded.copy(pendingIds = emptySet(), handledIds = upgraded.pendingIds)
        assertEquals(handled, prepareUpdateHighlights(handled, 704, true))
        assertTrue(resolveAutomaticReleaseHighlights(704, handled.pendingIds, AppThemeSettings()).isEmpty())
        assertEquals(entries, latestReleaseHighlights(704))
    }

    @Test
    fun upgradeFrom701OffersTheNewFeaturesOnceAndKeepsManualReviewAvailable() {
        val upgraded = prepareUpdateHighlights(UpdateHighlightHistory(lastVersionCode = 701), 702, true)
        val entries = latestReleaseHighlights(702)
        assertEquals(7, entries.size)
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertEquals(1, entries.count { it.action == UpdateHighlightAction.REVIEW_AGREEMENT })
        assertEquals(1, entries.count { it.action == UpdateHighlightAction.OPEN_LISTEN_VIDEO })
        assertEquals(entries, resolveAutomaticReleaseHighlights(702, upgraded.pendingIds, AppThemeSettings()))
        val handled = upgraded.copy(pendingIds = emptySet(), handledIds = upgraded.pendingIds)
        assertEquals(handled, prepareUpdateHighlights(handled, 702, true))
        assertTrue(resolveAutomaticReleaseHighlights(702, handled.pendingIds, AppThemeSettings()).isEmpty())
        assertEquals(entries, latestReleaseHighlights(702))
        assertTrue(prepareUpdateHighlights(UpdateHighlightHistory(), 702, false).pendingIds.isEmpty())
    }

    @Test
    fun upgradeFrom700ShowsSupportFirstAndHighlightsFor0156() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 700,
                pendingIds = emptySet(),
            ),
            currentVersionCode = 701,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(701)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 701 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("ai_assistant_companion_notes_") })
        assertTrue(entries.any { it.id.startsWith("danmaku_adaptive_contrast_stroke_") })
        assertTrue(entries.any { it.id.startsWith("global_zero_frame_recomposition_") })
        assertTrue(entries.any { it.id.startsWith("player_cache_repair_and_anime4k_") })
        assertTrue(entries.any { it.id.startsWith("home_dedupe_filter_dynamic_fixes_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(701, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun automaticUpdateHighlightsTimingGatesTriggerAndVisibilitySeparately() {
        assertTrue(
            shouldTriggerAutomaticUpdateHighlights(
                allowAutomatic = true,
                isResumed = true,
                isWindowFocused = true,
                isFeedScrolling = false,
                isCompanionActive = false,
                isOverlayOrSearchActive = false,
            )
        )
        assertFalse(
            shouldTriggerAutomaticUpdateHighlights(
                allowAutomatic = true,
                isResumed = true,
                isWindowFocused = false,
            )
        )
        assertFalse(
            shouldTriggerAutomaticUpdateHighlights(
                allowAutomatic = true,
                isResumed = true,
                isWindowFocused = true,
                isFeedScrolling = true,
            )
        )
        assertFalse(
            shouldTriggerAutomaticUpdateHighlights(
                allowAutomatic = true,
                isResumed = true,
                isWindowFocused = true,
                isCompanionActive = true,
            )
        )
        assertFalse(
            shouldTriggerAutomaticUpdateHighlights(
                allowAutomatic = true,
                isResumed = true,
                isWindowFocused = true,
                isOverlayOrSearchActive = true,
            )
        )
        assertTrue(
            shouldKeepAutomaticUpdateHighlightsVisible(
                allowAutomatic = true,
                isResumed = true,
                isCompanionActive = false,
                isOverlayOrSearchActive = false,
            )
        )
        assertFalse(
            shouldKeepAutomaticUpdateHighlightsVisible(
                allowAutomatic = true,
                isResumed = true,
                isCompanionActive = true,
            )
        )
        assertFalse(
            shouldKeepAutomaticUpdateHighlightsVisible(
                allowAutomatic = false,
                isResumed = true,
            )
        )
    }

    @Test
    fun upgradeFrom697ShowsSupportFirstAndHighlightsFor0155() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 697,
                pendingIds = emptySet(),
            ),
            currentVersionCode = 700,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(700)
        assertEquals(5, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 700 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("sub_reply_style_toggle_and_clear_video_") })
        assertTrue(entries.any { it.id.startsWith("predictive_back_zero_recomposition_") })
        assertTrue(entries.any { it.id.startsWith("miuix_docked_bar_sink_fix_") })
        assertTrue(entries.any { it.id.startsWith("player_403_expired_refetch_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(700, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom696ShowsSupportFirstAndChristmasSpecialHighlightsFor0154() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 696,
                pendingIds = emptySet(),
            ),
            currentVersionCode = 697,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(697)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 697 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("christmas_special_greeting_") })
        assertTrue(entries.any { it.id.startsWith("adaptive_layout_and_nav_sink_") })
        assertTrue(entries.any { it.id.startsWith("global_blur_glass_perf_") })
        assertTrue(entries.any { it.id.startsWith("live_filter_dynamic_sleep_repeat_") })
        assertTrue(entries.any { it.id.startsWith("player_cdn_decode_portrait_fixes_") })
        assertEquals("圣诞节特别更新", resolveReleaseEditionLabel("0.15.4"))
        assertEquals(entries, resolveAutomaticReleaseHighlights(697, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom695ShowsSupportFirstAndFeatureHighlightsFor0153() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 695,
                pendingIds = emptySet(),
            ),
            currentVersionCode = 696,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(696)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 696 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("portrait_in_window_fullscreen_") })
        assertTrue(entries.any { it.id.startsWith("theme_skin_account_sync_") })
        assertTrue(entries.any { it.id.startsWith("audio_loudness_effect_fix_") })
        assertTrue(entries.any { it.id.startsWith("portrait_filmstrip_and_pip_") })
        assertTrue(entries.any { it.id.startsWith("non_grid_card_ratio_polish_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(696, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom693ShowsSupportFirstAndFeatureHighlightsFor0152() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 693,
                pendingIds = emptySet(),
            ),
            currentVersionCode = 694,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(694)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 694 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("scroll_transition_perf_") })
        assertTrue(entries.any { it.id.startsWith("home_not_interested_undo_") })
        assertTrue(entries.any { it.id.startsWith("search_reset_friendly_error_") })
        assertTrue(entries.any { it.id.startsWith("live_danmaku_companion_fix_") })
        assertTrue(entries.any { it.id.startsWith("music_queue_settings_scroll_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(694, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom692ShowsSupportFirstAndFeatureHighlightsFor0151() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 692,
                pendingIds = emptySet(),
            ),
            currentVersionCode = 693,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(693)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 693 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("glass_contour_material_") })
        assertTrue(entries.any { it.id.startsWith("official_cover43_home_") })
        assertTrue(entries.any { it.id.startsWith("free_drag_page_policy_") })
        assertTrue(entries.any { it.id.startsWith("player_mute_live_sheet_") })
        assertTrue(entries.any { it.id.startsWith("portrait_fs_sponsor_badge_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(693, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom691ShowsSupportFirstAndFeatureHighlightsFor0150() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 691,
                pendingIds = emptySet(),
            ),
            currentVersionCode = 692,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(692)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 692 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("official_vibration_track_") })
        assertTrue(entries.any { it.id.startsWith("free_drag_return_morph_") })
        assertTrue(entries.any { it.id.startsWith("settings_consolidate_exit_") })
        assertTrue(entries.any { it.id.startsWith("player_gesture_elevation_") })
        assertTrue(entries.any { it.id.startsWith("home_missing_token_notice_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(692, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom689ShowsSupportFirstAndFeatureHighlightsFor0149() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 689,
                pendingIds = emptySet(),
            ),
            currentVersionCode = 690,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(690)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 690 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("collection_swipe_switch_") })
        assertTrue(entries.any { it.id.startsWith("dark_wallpaper_sliders_") })
        assertTrue(entries.any { it.id.startsWith("live_area_block_") })
        assertTrue(entries.any { it.id.startsWith("pinch_zoom_crossfade_") })
        assertTrue(entries.any { it.id.startsWith("network_backdrop_perf_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(690, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom687ShowsSupportFirstAndFeatureHighlightsFor0147() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 687,
                pendingIds = emptySet(),
            ),
            currentVersionCode = 688,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(688)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 688 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("ai_settings_assistant_") })
        assertTrue(entries.any { it.id.startsWith("dual_engine_filter_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(688, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom686ShowsSupportFirstAndFeatureHighlightsFor0146() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 686,
                pendingIds = emptySet(),
            ),
            currentVersionCode = 687,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(687)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 687 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("bpx_p1_slots_") })
        assertTrue(entries.any { it.id.startsWith("annual_report_banner_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(687, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom685ShowsSupportFirstAndFeatureHighlightsFor0145() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 685,
                pendingIds = emptySet(),
            ),
            currentVersionCode = 686,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(686)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 686 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("bpx_marketplace_") })
        assertTrue(entries.any { it.id.startsWith("comment_composer_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(686, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom682ShowsSupportFirstAndFeatureHighlightsFor0143() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 682,
                pendingIds = setOf("support_author_polish_682"),
            ),
            currentVersionCode = 683,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(683)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 683 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("settings_preview_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(683, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom681ShowsSupportFirstAndFeatureHighlightsFor0142() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(
                lastVersionCode = 681,
                pendingIds = setOf("support_author_polish_681"),
            ),
            currentVersionCode = 682,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(682)
        assertEquals(6, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 682 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertTrue(entries.any { it.id.startsWith("side_dock_actions_") })
        assertEquals(entries, resolveAutomaticReleaseHighlights(682, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom677ShowsSupportFirstAndFourFeatureHighlightsFor0140() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 677, pendingIds = setOf("support_author_polish_677")),
            currentVersionCode = 678,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(678)
        assertEquals(5, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 678 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertEquals(entries, resolveAutomaticReleaseHighlights(678, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom676ShowsSupportFirstAndSixFeatureHighlightsFor0139() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 676, pendingIds = setOf("support_author_polish_676")),
            currentVersionCode = 677,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(677)
        assertEquals(7, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 677 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertEquals(entries, resolveAutomaticReleaseHighlights(677, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom675ShowsSupportFirstAndSevenFeatureHighlightsFor0138() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 675, pendingIds = setOf("support_author_polish_675")),
            currentVersionCode = 676,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(676)
        assertEquals(8, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 676 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertEquals(entries, resolveAutomaticReleaseHighlights(676, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom674ShowsSupportFirstAndSevenFeatureHighlightsFor0137() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 674, pendingIds = setOf("support_author_polish_672")),
            currentVersionCode = 675,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(675)
        assertEquals(8, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 675 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertEquals(entries, resolveAutomaticReleaseHighlights(675, upgraded.pendingIds, AppThemeSettings()))
    }

    @Test
    fun upgradeFrom671ShowsSupportFirstAndSevenFeatureHighlights() {
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 671, pendingIds = setOf("support_author_polish_669")),
            currentVersionCode = 672,
            isExistingInstall = true,
        )
        val entries = latestReleaseHighlights(672)
        assertEquals(8, entries.size)
        assertEquals(entries.size, entries.map { it.id }.distinct().size)
        assertTrue(entries.all { it.introducedVersionCode == 672 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, entries.first().action)
        assertTrue(entries.drop(1).none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertEquals(entries, resolveAutomaticReleaseHighlights(672, upgraded.pendingIds, AppThemeSettings()))
    }

    private val feature = updateHighlightCatalog.first { it.id == "cmf_spec_2026" }

    @Test
    fun newInstallationEstablishesBaselineWithoutInvitations() {
        val result = prepareUpdateHighlights(UpdateHighlightHistory(), feature.introducedVersionCode, false)
        assertTrue(result.pendingIds.isEmpty())
        assertTrue(feature.id in result.handledIds)
        assertEquals(feature.introducedVersionCode, result.lastVersionCode)
    }

    @Test
    fun existingInstallCanReceiveTheFirstReleaseAndReentryDoesNotRequeueHandledItems() {
        val initial = prepareUpdateHighlights(UpdateHighlightHistory(), feature.introducedVersionCode, true)
        assertEquals(setOf(feature.id), initial.pendingIds)
        val dismissed = initial.copy(pendingIds = emptySet(), handledIds = setOf(feature.id))
        assertEquals(dismissed, prepareUpdateHighlights(dismissed, feature.introducedVersionCode, true))
        assertTrue(prepareUpdateHighlights(dismissed, feature.introducedVersionCode + 1, true).pendingIds.isEmpty())
    }

    @Test
    fun skippedVersionsMergeNewFeaturesAndDowngradesRetainTheHighWaterMark() {
        val catalog = (100..104).map { UpdateHighlight("feature_$it", it, "Title", "Description") }
        val result = prepareUpdateHighlights(UpdateHighlightHistory(lastVersionCode = 99), 104, true, catalog)
        assertEquals(catalog.map { it.id }.toSet(), result.pendingIds)
        assertEquals(result, prepareUpdateHighlights(result, 102, true, catalog))
        assertEquals(listOf(catalog.last()), latestReleaseHighlights(104, catalog))
        assertEquals(listOf(catalog[2]), latestReleaseHighlights(102, catalog))
    }

    @Test
    fun eligibilityNeverChangesTheUsersStyleOrColorSource() {
        val base = AppThemeSettings(uiStyle = AppUiStyle.MATERIAL3, md3ColorSource = Md3ColorSource.CUSTOM)
        assertTrue(canPreviewUpdateHighlight(feature, base))
        assertFalse(canPreviewUpdateHighlight(feature, base.copy(uiStyle = AppUiStyle.MIUIX)))
        assertFalse(canPreviewUpdateHighlight(feature, base.copy(md3ColorSource = Md3ColorSource.FOLLOW_WALLPAPER)))
        assertTrue(isUpdateHighlightAlreadyEnabled(feature, base.copy(colorStyle = PaletteStyle.Cmf())))
        assertFalse(isUpdateHighlightAlreadyEnabled(feature, base.copy(
            uiStyle = AppUiStyle.MIUIX, colorStyle = PaletteStyle.Cmf(),
        )))
        assertFalse(isUpdateHighlightAlreadyEnabled(feature, base.copy(
            colorStyle = PaletteStyle.Cmf(), seedPaletteStyle = SeedPaletteStyle.CandyPop,
        )))
    }

    @Test
    fun stableFeatureIdsAreUniqueAndReleaseOverviewIsBounded() {
        assertEquals(updateHighlightCatalog.size, updateHighlightCatalog.map { it.id }.toSet().size)
        val catalog = (0..12).map { UpdateHighlight("item_$it", 486, "Title", "Description") }
        assertEquals(MAX_RELEASE_HIGHLIGHTS, latestReleaseHighlights(486, catalog).size)
    }

    @Test
    fun newerReleaseReplacesPreviousHighlightsInAutomaticAndManualPreview() {
        val baseSettings = AppThemeSettings(uiStyle = AppUiStyle.MIUIX)
        val currentHighlights = latestReleaseHighlights(617)
        assertEquals(
            listOf(
                "donate_qr_refresh_617",
                "cdn_parallel_chunk_617",
                "offline_cache_refresh_617",
                "custom_icon_zero_diff_617",
                "listen_ambient_winddown_617",
                "personal_recap_keepsake_617",
                "mealtime_gacha_watchlater_617",
                "custom_push_nearby_617",
                "appearance_scene_recipes_617",
            ),
            currentHighlights.map { it.id },
        )

        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 616),
            currentVersionCode = 617,
            isExistingInstall = true,
        )
        val auto617 = resolveAutomaticReleaseHighlights(617, upgraded.pendingIds, baseSettings)
        assertEquals(currentHighlights.map { it.id }, auto617.map { it.id })

        val nextReleaseCatalog = updateHighlightCatalog + UpdateHighlight(
            id = "next_release_618",
            introducedVersionCode = 618,
            title = "下一版本新能力",
            description = "替换上一版本的更新要点。",
            action = UpdateHighlightAction.OPEN_SETTINGS,
        )
        val upgradedNext = prepareUpdateHighlights(
            history = upgraded,
            currentVersionCode = 618,
            isExistingInstall = true,
            catalog = nextReleaseCatalog,
        )
        val auto618 = resolveAutomaticReleaseHighlights(618, upgradedNext.pendingIds, baseSettings, nextReleaseCatalog)
        assertEquals(listOf("next_release_618"), auto618.map { it.id })
    }

    @Test
    fun build640OffersAllReleaseHighlightsAfterUpgradeFrom638Or639() {
        val manual = latestReleaseHighlights(640)
        assertEquals(9, manual.size)
        assertTrue(manual.all { it.introducedVersionCode == 640 })
        assertEquals(latestReleaseHighlights(638), latestReleaseHighlights(639))

        val previousReleaseIds = manual.map { it.id.removeSuffix("_640") + "_639" }.toSet()
        val histories = listOf(
            UpdateHighlightHistory(lastVersionCode = 638),
            UpdateHighlightHistory(lastVersionCode = 639, handledIds = previousReleaseIds),
        )
        for (history in histories) {
            val upgraded = prepareUpdateHighlights(history, 640, isExistingInstall = true)
            val automatic = resolveAutomaticReleaseHighlights(640, upgraded.pendingIds, AppThemeSettings())
            assertEquals(manual, automatic)
        }
    }

    @Test
    fun build634ShowsFullReleaseWhenEarlierHighlightsWereAlreadyRead() {
        val carriedOverIds = listOf(
            "foldable_hinge_frost_633",
            "gesture_back_blur_633",
            "tablet_video_companion_633",
            "listen_video_audio_polish_633",
            "card_up_space_shortcut_633",
        )
        val fixId = "liquid_switch_edge_tap_634"
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 633, handledIds = carriedOverIds.toSet()),
            currentVersionCode = 634,
            isExistingInstall = true,
        )
        assertEquals(setOf(fixId), upgraded.pendingIds)

        val settings = AppThemeSettings(uiStyle = AppUiStyle.MIUIX)
        val visible = resolveAutomaticReleaseHighlights(634, upgraded.pendingIds, settings)
        assertEquals(carriedOverIds + fixId, visible.map { it.id })
        assertTrue(resolveAutomaticReleaseHighlights(634, emptySet(), settings).isEmpty())
    }

    @Test
    fun build635ShowsRelease0113HighlightsAfterUpgradeFrom634() {
        val expected635Ids = listOf(
            "foldable_hinge_unfold_fix_635",
            "foldable_large_screen_parity_635",
            "player_backdrop_resume_635",
        )
        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 634),
            currentVersionCode = 635,
            isExistingInstall = true,
        )
        assertEquals(expected635Ids.toSet(), upgraded.pendingIds)

        val settings = AppThemeSettings(uiStyle = AppUiStyle.MIUIX)
        val visible = resolveAutomaticReleaseHighlights(635, upgraded.pendingIds, settings)
        assertEquals(expected635Ids, visible.map { it.id })
        assertTrue(resolveAutomaticReleaseHighlights(635, emptySet(), settings).isEmpty())
    }

    @Test
    fun automaticHighlightsRecognizeNavigation3MainHostHomeTabAndRejectOtherDestinations() {
        assertTrue(
            isHomeRouteForAutomaticHighlights(
                isMainHostTop = true,
                isHomeBottomTab = true,
                currentRoute = "main_host",
                homeRoute = "home",
            )
        )
        assertFalse(
            isHomeRouteForAutomaticHighlights(
                isMainHostTop = true,
                isHomeBottomTab = false,
                currentRoute = "main_host",
                homeRoute = "home",
            )
        )
        assertFalse(
            isHomeRouteForAutomaticHighlights(
                isMainHostTop = false,
                isHomeBottomTab = true,
                currentRoute = "settings",
                homeRoute = "home",
            )
        )
        assertTrue(
            isHomeRouteForAutomaticHighlights(
                isMainHostTop = false,
                isHomeBottomTab = false,
                currentRoute = "home",
                homeRoute = "home",
            )
        )
    }

    @Test
    fun release622HighlightsExcludePinnedDonateAndUseDistinctSemanticIcons() {
        val highlights = latestReleaseHighlights(622)
        assertEquals(6, highlights.size)
        assertTrue(highlights.none { it.action == UpdateHighlightAction.OPEN_DONATE })
        val icons = highlights.map { it.icon }
        assertTrue(icons.all { it != null })
        assertEquals(highlights.size, icons.toSet().size)
    }

    @Test
    fun release623HighlightsExcludePinnedDonateAndUseDistinctSemanticIcons() {
        val highlights = latestReleaseHighlights(623)
        assertEquals(4, highlights.size)
        assertTrue(highlights.none { it.action == UpdateHighlightAction.OPEN_DONATE })
        val icons = highlights.map { it.icon }
        assertTrue(icons.all { it != null })
        assertEquals(highlights.size, icons.toSet().size)
    }

    @Test
    fun release624HighlightsExcludePinnedDonateAndUseDistinctSemanticIcons() {
        val highlights = latestReleaseHighlights(624)
        assertEquals(6, highlights.size)
        assertTrue(highlights.none { it.action == UpdateHighlightAction.OPEN_DONATE })
        val icons = highlights.map { it.icon }
        assertTrue(icons.all { it != null })
        assertEquals(highlights.size, icons.toSet().size)
    }

    @Test
    fun release626HighlightsExcludePinnedDonateAndUseDistinctSemanticIcons() {
        val highlights = latestReleaseHighlights(626)
        assertEquals(5, highlights.size)
        assertTrue(highlights.all { it.introducedVersionCode == 626 })
        assertTrue(highlights.none { it.action == UpdateHighlightAction.OPEN_DONATE })
        assertEquals("一周年特别纪念版", resolveReleaseEditionLabel("0.10.7"))
        val icons = highlights.map { it.icon }
        assertTrue(icons.all { it != null })
        assertEquals(highlights.size, icons.toSet().size)
    }

    @Test
    fun formatDisplayVersionNameStripsBuildVariantSuffix() {
        assertEquals("0.10.6", formatDisplayVersionName("0.10.6-debug"))
        assertEquals("0.10.6", formatDisplayVersionName("0.10.6-dev"))
        assertEquals("0.10.6", formatDisplayVersionName("0.10.6"))
    }

    @Test
    fun upgradeFrom715Shows0166HighlightsFor716() {
        val highlights = latestReleaseHighlights(716)
        assertEquals(5, highlights.size)
        assertTrue(highlights.all { it.introducedVersionCode == 716 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, highlights.first().action)
        val icons = highlights.map { it.icon }
        assertTrue(icons.all { it != null })
        assertEquals(highlights.size, icons.toSet().size)

        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 715),
            currentVersionCode = 716,
            isExistingInstall = true,
        )
        assertEquals(
            highlights,
            resolveAutomaticReleaseHighlights(716, upgraded.pendingIds, AppThemeSettings()),
        )
    }

    @Test
    fun upgradeFrom713Shows0165HighlightsFor714() {
        val highlights = latestReleaseHighlights(714)
        assertEquals(5, highlights.size)
        assertTrue(highlights.all { it.introducedVersionCode == 714 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, highlights.first().action)
        val icons = highlights.map { it.icon }
        assertTrue(icons.all { it != null })
        assertEquals(highlights.size, icons.toSet().size)

        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 713),
            currentVersionCode = 714,
            isExistingInstall = true,
        )
        assertEquals(
            highlights,
            resolveAutomaticReleaseHighlights(714, upgraded.pendingIds, AppThemeSettings()),
        )
    }

    @Test
    fun upgradeFrom712Shows0164HighlightsFor713() {
        val highlights = latestReleaseHighlights(713)
        assertEquals(5, highlights.size)
        assertTrue(highlights.all { it.introducedVersionCode == 713 })
        assertEquals(UpdateHighlightAction.OPEN_DONATE, highlights.first().action)
        val icons = highlights.map { it.icon }
        assertTrue(icons.all { it != null })
        assertEquals(highlights.size, icons.toSet().size)

        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 712),
            currentVersionCode = 713,
            isExistingInstall = true,
        )
        assertEquals(
            highlights,
            resolveAutomaticReleaseHighlights(713, upgraded.pendingIds, AppThemeSettings()),
        )
    }

    @Test
    fun upgradeFrom711ShowsNewYear2027HighlightsAndEditionLabelFor0163() {
        val highlights = latestReleaseHighlights(712)
        assertEquals(5, highlights.size)
        assertTrue(highlights.all { it.introducedVersionCode == 712 })
        assertTrue(highlights.first().title.contains("2027"))
        assertEquals(UpdateHighlightAction.OPEN_DONATE, highlights[1].action)
        assertEquals("2027 新年祝福", resolveReleaseEditionLabel("0.16.3"))
        val icons = highlights.map { it.icon }
        assertTrue(icons.all { it != null })
        assertEquals(highlights.size, icons.toSet().size)

        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 711),
            currentVersionCode = 712,
            isExistingInstall = true,
        )
        assertEquals(
            highlights,
            resolveAutomaticReleaseHighlights(712, upgraded.pendingIds, AppThemeSettings()),
        )
    }

    @Test
    fun build659ShowsSupportFirstAfterUpgradingFromEither0127Build() {
        val highlights = latestReleaseHighlights(659)
        assertEquals(UpdateHighlightAction.OPEN_DONATE, highlights.first().action)
        assertTrue(highlights.all { it.introducedVersionCode == 659 })

        for (previousVersion in listOf(657, 658)) {
            val upgraded = prepareUpdateHighlights(
                history = UpdateHighlightHistory(lastVersionCode = previousVersion),
                currentVersionCode = 659,
                isExistingInstall = true,
            )
            assertEquals(
                highlights,
                resolveAutomaticReleaseHighlights(659, upgraded.pendingIds, AppThemeSettings()),
            )
        }
    }

    @Test
    fun recentBuildsShowSupportFirstEvenAfterPreviousHighlightsWereRead() {
        for (versionCode in listOf(661, 662, 663, 664, 665, 669)) {
            val highlights = latestReleaseHighlights(versionCode)
            assertEquals(UpdateHighlightAction.OPEN_DONATE, highlights.first().action)
            assertTrue(highlights.all { it.introducedVersionCode == versionCode })
            val previousCode = versionCode - 1
            val upgraded = prepareUpdateHighlights(
                history = UpdateHighlightHistory(
                    lastVersionCode = previousCode,
                    handledIds = latestReleaseHighlights(previousCode).map { it.id }.toSet(),
                ),
                currentVersionCode = versionCode,
                isExistingInstall = true,
            )
            assertEquals(
                highlights,
                resolveAutomaticReleaseHighlights(versionCode, upgraded.pendingIds, AppThemeSettings()),
            )
        }
    }

    @Test
    fun build641OffersReleaseHighlightsWithDistinctIconsAndNoCdnTopics() {
        val highlights = latestReleaseHighlights(641)
        assertEquals(7, highlights.size)
        assertTrue(highlights.all { it.introducedVersionCode == 641 })
        val icons = highlights.map { it.icon }
        assertTrue(icons.all { it != null })
        assertEquals(highlights.size, icons.toSet().size)
        assertTrue(
            highlights.none {
                it.title.contains("cdn", ignoreCase = true) ||
                    it.description.contains("cdn", ignoreCase = true)
            }
        )

        val upgraded = prepareUpdateHighlights(
            history = UpdateHighlightHistory(lastVersionCode = 640),
            currentVersionCode = 641,
            isExistingInstall = true,
        )
        val automatic = resolveAutomaticReleaseHighlights(641, upgraded.pendingIds, AppThemeSettings())
        assertEquals(highlights, automatic)
    }
}
