package com.android.purebilibili.feature.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.android.purebilibili.core.store.HomeCardInfoGlassMode
import com.android.purebilibili.core.store.HomeWallpaperEffectMode
import com.android.purebilibili.core.store.HomeWallpaperEffectScope
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.toLegacyRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeGlassVisualPolicyTest {

    @Test
    fun prefersLightStructuralTintWhenGlassAndBlurAreEnabled() {
        val style = resolveHomeGlassChromeStyle(
            glassEnabled = true,
            blurEnabled = true
        )

        assertEquals(0.16f, style.containerAlpha)
        assertEquals(0.22f, style.highlightAlpha)
        assertEquals(0.18f, style.borderAlpha)
    }

    @Test
    fun fallsBackToDenserChromeWhenBlurIsDisabled() {
        val style = resolveHomeGlassChromeStyle(
            glassEnabled = true,
            blurEnabled = false
        )

        assertTrue(style.containerAlpha > 0.8f)
        assertEquals(0.08f, style.highlightAlpha)
        assertEquals(0.10f, style.borderAlpha)
    }

    @Test
    fun givesPillsStrongerFillThanChromeToProtectReadability() {
        val chromeStyle = resolveHomeGlassChromeStyle(
            glassEnabled = true,
            blurEnabled = true
        )
        val pillStyle = resolveHomeGlassPillStyle(
            glassEnabled = true,
            blurEnabled = true,
            emphasized = false
        )

        assertTrue(pillStyle.containerAlpha > chromeStyle.containerAlpha)
        assertEquals(0.24f, pillStyle.containerAlpha)
        assertEquals(0.16f, pillStyle.borderAlpha)
    }

    @Test
    fun emphasizedPillsGetSlightlyStrongerHighlight() {
        val normal = resolveHomeGlassPillStyle(
            glassEnabled = true,
            blurEnabled = true,
            emphasized = false
        )
        val emphasized = resolveHomeGlassPillStyle(
            glassEnabled = true,
            blurEnabled = true,
            emphasized = true
        )

        assertTrue(emphasized.highlightAlpha > normal.highlightAlpha)
        assertEquals(0.20f, emphasized.highlightAlpha)
    }

    @Test
    fun coverOverlayPillsStayDarkToProtectThumbnailContrast() {
        val baseColor = resolveHomeGlassCoverPillBaseColor()

        assertEquals(Color.Black, baseColor)
        assertTrue(baseColor.luminance() < 0.01f)
    }

    @Test
    fun refreshTipUsesPlainMaterialStyleWhenGlassAndBlurAreDisabled() {
        val appearance = resolveHomeRefreshTipAppearance(
            liquidGlassEnabled = false,
            blurEnabled = false
        )

        assertEquals(HomeRefreshTipSurfaceStyle.PLAIN, appearance.surfaceStyle)
        assertEquals(0f, appearance.borderWidthDp)
        assertEquals(1f, appearance.shadowElevationDp)
    }

    @Test
    fun refreshTipUsesPlainMaterialStyleWhenLiquidGlassIsDisabledEvenIfBlurIsActive() {
        val appearance = resolveHomeRefreshTipAppearance(
            liquidGlassEnabled = false,
            blurEnabled = true
        )

        assertEquals(HomeRefreshTipSurfaceStyle.PLAIN, appearance.surfaceStyle)
        assertEquals(0f, appearance.borderWidthDp)
        assertEquals(1f, appearance.tonalElevationDp)
        assertEquals(1f, appearance.shadowElevationDp)
    }

    @Test
    fun refreshTipUsesPlainMaterialStyleWhenLiquidGlassIsEnabledButBlurIsDisabled() {
        val appearance = resolveHomeRefreshTipAppearance(
            liquidGlassEnabled = true,
            blurEnabled = false
        )

        assertEquals(HomeRefreshTipSurfaceStyle.PLAIN, appearance.surfaceStyle)
        assertEquals(0f, appearance.borderWidthDp)
        assertEquals(1f, appearance.tonalElevationDp)
        assertEquals(1f, appearance.shadowElevationDp)
    }

    @Test
    fun refreshTipKeepsGlassStyleWhenLiquidGlassAndBlurAreEnabled() {
        val appearance = resolveHomeRefreshTipAppearance(
            liquidGlassEnabled = true,
            blurEnabled = true
        )

        assertEquals(HomeRefreshTipSurfaceStyle.GLASS, appearance.surfaceStyle)
        assertEquals(0.8f, appearance.borderWidthDp)
        assertEquals(0f, appearance.tonalElevationDp)
        assertEquals(0f, appearance.shadowElevationDp)
    }

    @Test
    fun homeWallpaperBackdropIsDisabledWithoutWallpaper() {
        val appearance = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = false,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false
        )

        assertEquals(false, appearance.visible)
        assertEquals(1f, appearance.baseBackgroundAlpha)
        assertEquals(0f, appearance.detailAlpha)
    }

    @Test
    fun homeWallpaperBackdropKeepsReadableScrimInLightTheme() {
        val appearance = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false
        )

        assertEquals(true, appearance.visible)
        assertEquals(0.22f, appearance.baseBackgroundAlpha)
        assertEquals(0.32f, appearance.detailAlpha)
        assertTrue(appearance.scrimAlpha <= 0.08f)
        assertTrue(appearance.blurRadiusDp in 16f..28f)
    }

    @Test
    fun homeWallpaperBackdropUsesConservativeTintInDataSaver() {
        val normal = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false
        )
        val dataSaver = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = true
        )

        assertTrue(dataSaver.detailAlpha < normal.detailAlpha)
        assertTrue(dataSaver.baseBackgroundAlpha > normal.baseBackgroundAlpha)
    }

    @Test
    fun homeWallpaperBackdropCanUseOriginalWallpaperWithoutBlur() {
        val appearance = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.ORIGINAL,
            isDarkTheme = false,
            isDataSaverActive = false
        )

        assertEquals(true, appearance.visible)
        assertEquals(0f, appearance.blurRadiusDp)
        assertTrue(appearance.baseBackgroundAlpha < 0.2f)
    }

    @Test
    fun homeWallpaperBackdropCanUseStrongBlur() {
        val softBlur = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false
        )
        val strongBlur = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.STRONG_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false
        )

        assertTrue(strongBlur.blurRadiusDp > softBlur.blurRadiusDp)
        assertTrue(strongBlur.blurRadiusDp >= 56f)
        assertTrue(strongBlur.detailAlpha < softBlur.detailAlpha)
        assertTrue(strongBlur.baseBackgroundAlpha > softBlur.baseBackgroundAlpha)
    }

    @Test
    fun homeWallpaperCustomBlurInterpolatesBetweenPresetsAndRespectsDataSaver() {
        val original = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.ORIGINAL,
            isDarkTheme = false,
            isDataSaverActive = false,
        )
        val soft = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false,
        )
        val strong = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.STRONG_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false,
        )
        val atZero = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false,
            customBlurRadiusDp = 0f,
        )
        val atSoft = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.ORIGINAL,
            isDarkTheme = false,
            isDataSaverActive = false,
            customBlurRadiusDp = soft.blurRadiusDp,
        )
        val mid = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false,
            customBlurRadiusDp = 11f,
        )
        val cappedInDataSaver = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = true,
            customBlurRadiusDp = 50f,
        )
        val off = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.OFF,
            isDarkTheme = false,
            isDataSaverActive = false,
            customBlurRadiusDp = 30f,
            customDimPercent = 50,
        )

        assertEquals(original, atZero)
        assertEquals(soft, atSoft)
        assertEquals(11f, mid.blurRadiusDp)
        assertTrue(mid.baseBackgroundAlpha in original.baseBackgroundAlpha..soft.baseBackgroundAlpha)
        assertEquals(18f, cappedInDataSaver.blurRadiusDp)
        assertEquals(false, off.visible)
        assertTrue(strong.blurRadiusDp > mid.blurRadiusDp)
    }

    @Test
    fun homeWallpaperCustomDimOverridesScrimWithoutChangingBlur() {
        val appearance = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = true,
            isDataSaverActive = false,
            customBlurRadiusDp = 28f,
            customDimPercent = 60,
        )

        assertEquals(28f, appearance.blurRadiusDp)
        assertTrue(kotlin.math.abs(appearance.baseBackgroundAlpha - 0.51f) < 0.001f)
        assertTrue(kotlin.math.abs(appearance.scrimAlpha - 0.39f) < 0.001f)
        assertTrue(kotlin.math.abs(appearance.bottomScrimAlpha - 0.48f) < 0.001f)
    }

    @Test
    fun homeWallpaperCustomSliderSanitizationClampsOutOfRangeValues() {
        assertEquals(
            com.android.purebilibili.core.store.UNSET_HOME_WALLPAPER_BLUR_DP,
            com.android.purebilibili.core.store.sanitizeHomeWallpaperCustomBlurDp(Float.NaN),
        )
        assertEquals(
            com.android.purebilibili.core.store.UNSET_HOME_WALLPAPER_BLUR_DP,
            com.android.purebilibili.core.store.sanitizeHomeWallpaperCustomBlurDp(-5f),
        )
        assertEquals(
            com.android.purebilibili.core.store.MAX_HOME_WALLPAPER_BLUR_DP,
            com.android.purebilibili.core.store.sanitizeHomeWallpaperCustomBlurDp(120f),
        )
        assertEquals(
            com.android.purebilibili.core.store.UNSET_HOME_WALLPAPER_DIM_PERCENT,
            com.android.purebilibili.core.store.sanitizeHomeWallpaperDimPercent(-1),
        )
        assertEquals(
            com.android.purebilibili.core.store.MAX_HOME_WALLPAPER_DIM_PERCENT,
            com.android.purebilibili.core.store.sanitizeHomeWallpaperDimPercent(99),
        )
    }

    @Test
    fun staticWallpaperKeepsBlurUnderLowBlurBudgetAndDynamicNeverDropsToOriginal() {
        // 静态壁纸不受滚动触发的低模糊预算影响，始终保持设定模糊半径。
        assertEquals(
            24f,
            resolveEffectiveHomeWallpaperBlurRadiusDp(
                requestedBlurRadiusDp = 24f,
                isStaticWallpaper = true,
                lowBlurBudgetForced = true,
            ),
        )
        assertEquals(
            60f,
            resolveEffectiveHomeWallpaperBlurRadiusDp(
                requestedBlurRadiusDp = 60f,
                isStaticWallpaper = true,
                lowBlurBudgetForced = true,
            ),
        )
        // 动态壁纸在低预算下折半并保留下限，不退化回 0dp 原图。
        assertEquals(
            30f,
            resolveEffectiveHomeWallpaperBlurRadiusDp(
                requestedBlurRadiusDp = 60f,
                isStaticWallpaper = false,
                lowBlurBudgetForced = true,
            ),
        )
        assertEquals(
            12f,
            resolveEffectiveHomeWallpaperBlurRadiusDp(
                requestedBlurRadiusDp = 24f,
                isStaticWallpaper = false,
                lowBlurBudgetForced = true,
            ),
        )
        assertEquals(
            10f,
            resolveEffectiveHomeWallpaperBlurRadiusDp(
                requestedBlurRadiusDp = 16f,
                isStaticWallpaper = false,
                lowBlurBudgetForced = true,
            ),
        )
        assertEquals(
            8f,
            resolveEffectiveHomeWallpaperBlurRadiusDp(
                requestedBlurRadiusDp = 8f,
                isStaticWallpaper = false,
                lowBlurBudgetForced = true,
            ),
        )
        // 正常预算下动态壁纸保持原半径；原图模式（0dp）始终为 0dp。
        assertEquals(
            24f,
            resolveEffectiveHomeWallpaperBlurRadiusDp(
                requestedBlurRadiusDp = 24f,
                isStaticWallpaper = false,
                lowBlurBudgetForced = false,
            ),
        )
        assertEquals(
            0f,
            resolveEffectiveHomeWallpaperBlurRadiusDp(
                requestedBlurRadiusDp = 0f,
                isStaticWallpaper = false,
                lowBlurBudgetForced = true,
            ),
        )
    }

    @Test
    fun wallpaperScopesDifferentiateBrowsingSettingsOwnedHeadersAndMedia() {
        val browsingRoutes = listOf(
            "home", "dynamic", "subscriptions", "history", "personal_recap", "personal_recap_ups",
            "favorite", "favorite_subscribed", "watch_later", "inbox", "message/reply_me",
            "chat/123/1?name=UP主", "search?keyword=壁纸", "bangumi", "category/1?name=动画",
            "fans/123", "live_match", "match_info/123", "space_web_videos/123",
            "upower_rank", "member_guard", "js_plugin/demo",
        )
        browsingRoutes.forEach { route ->
            assertTrue(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.BROWSING, route), route)
            assertTrue(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.GLOBAL, route), route)
            assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.HOME_ONLY, route), route)
        }

        val settingsRoutes = listOf(
            "settings", "settings_search", "settings_category/HOME", "appearance_settings", "custom_push_settings",
            "builtin_plugin_settings/demo", "json_plugin_editor/demo", "plugin_skin_catalog",
            "blocked_list_settings", "comment_fraud_history_settings", "profile_account_edit",
            "keyboard_shortcuts_settings", "open_source_licenses", "performance_history",
        )
        settingsRoutes.forEach { route ->
            HomeWallpaperEffectScope.entries.forEach { scope ->
                assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(scope, route), route)
            }
        }

        val detailRoutes = listOf(
            "dynamic_detail/123?openComments=true", "article/123", "article_collection/123",
            "comment_detail/123/456?type=1", "bangumi/12345", "bangumi_review/12345",
            "bgm_detail/m1", "music/123", "account_ledger/coin", "aicu/123",
        )
        detailRoutes.forEach { route ->
            assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.BROWSING, route), route)
            assertTrue(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.GLOBAL, route), route)
            assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.HOME_ONLY, route), route)
        }

        // 自带头图页（我的、UP 主空间）与沉浸播放/独立画布均不叠加首页壁纸。
        listOf(
            null, "", "main_host", "profile", "space/123",
            "video/BV1", "story", "listen_video", "audio_mode", "native_music",
            "live/123", "bangumi/play/1/2", "offline_video/1", "external_media/123",
            "web", "login", "onboarding", "unknown",
        ).forEach { route ->
            assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.BROWSING, route), route)
            assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.GLOBAL, route), route)
        }

        assertTrue(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.BROWSING, "main_host", "home"))
        assertTrue(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.BROWSING, "main_host", "dynamic"))
        assertTrue(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.BROWSING, "main_host", "subscriptions"))
        assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.GLOBAL, "main_host", "profile"))
        assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.GLOBAL, "main_host", "story"))
        assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.GLOBAL, "main_host", "listen_video"))
        assertTrue(shouldExposeGlobalHomeWallpaperChrome(HomeWallpaperEffectScope.BROWSING, true, "history"))
        assertFalse(shouldExposeGlobalHomeWallpaperChrome(HomeWallpaperEffectScope.BROWSING, false, "history"))
        assertEquals("home", resolveGlobalHomeWallpaperRoute("main_host", "home"))
        assertEquals("video/BV1", resolveGlobalHomeWallpaperRoute("video/BV1", "home"))
    }

    @Test
    fun settingsTabUsesThemeBackgroundWhileContentSearchRetainsWallpaper() {
        for (scope in HomeWallpaperEffectScope.entries) {
            assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(scope, "main_host", "settings"))
            assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(scope, BiliPaiNavKey.MainHost, BiliPaiNavKey.Settings))
            assertFalse(shouldExposeGlobalHomeWallpaperChrome(scope, true, BiliPaiNavKey.Settings))
            assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(scope, BiliPaiNavKey.SettingsSearch))
            val settingsVisible = shouldRenderGlobalHomeWallpaperBackdrop(scope, "appearance_settings")
            assertFalse(shouldRenderRootHomeWallpaperMedia(true, false, settingsVisible))
        }
        for (scope in listOf(HomeWallpaperEffectScope.BROWSING, HomeWallpaperEffectScope.GLOBAL)) {
            assertTrue(shouldRenderGlobalHomeWallpaperBackdrop(scope, "main_host", "search"))
            assertTrue(shouldRenderGlobalHomeWallpaperBackdrop(scope, "search?keyword=test"))
            assertTrue(shouldRenderGlobalHomeWallpaperBackdrop(scope, BiliPaiNavKey.SearchTrending))
            assertTrue(shouldExposeGlobalHomeWallpaperChrome(scope, true, "history_search"))
            assertTrue(shouldExposeGlobalHomeWallpaperChrome(scope, true, "favorite_search"))
        }
    }

    @Test
    fun typedNavKeyWallpaperZonesMatchLegacyRouteZones() {
        val sampleKeys = listOf(
            BiliPaiNavKey.Home,
            BiliPaiNavKey.Dynamic,
            BiliPaiNavKey.Subscriptions,
            BiliPaiNavKey.PersonalRecap,
            BiliPaiNavKey.Bangumi(),
            BiliPaiNavKey.BangumiDetail(seasonId = 100L),
            BiliPaiNavKey.BangumiReview(mediaId = 200L),
            BiliPaiNavKey.BangumiPlayer(seasonId = 100L, epId = 1L),
            BiliPaiNavKey.Settings,
            BiliPaiNavKey.CustomPushSettings,
            BiliPaiNavKey.BuiltinPluginSettings("p1"),
            BiliPaiNavKey.JsonPluginEditor("p1"),
            BiliPaiNavKey.PluginSkinCatalog,
            BiliPaiNavKey.BlockedListSettings,
            BiliPaiNavKey.CommentFraudHistorySettings,
            BiliPaiNavKey.ProfileAccountEdit,
            BiliPaiNavKey.ArticleDetail(articleId = 1L),
            BiliPaiNavKey.DynamicDetail(dynamicId = "1"),
            BiliPaiNavKey.Profile,
            BiliPaiNavKey.Space(mid = 1L),
            BiliPaiNavKey.SpaceWebVideos(mid = 1L, ownerName = "UP"),
            BiliPaiNavKey.VideoDetail(bvid = "BV1"),
            BiliPaiNavKey.ListenVideo,
            BiliPaiNavKey.Story(),
            BiliPaiNavKey.Web(url = "https://example.com"),
        )
        sampleKeys.forEach { key ->
            assertEquals(
                resolveWallpaperPageZone(key),
                resolveWallpaperPageZone(key.toLegacyRoute()),
                "Zone mismatch for $key (${key.toLegacyRoute()})",
            )
        }
        assertTrue(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.BROWSING, BiliPaiNavKey.Bangumi()))
        assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.BROWSING, BiliPaiNavKey.BangumiDetail(100L)))
        assertTrue(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.GLOBAL, BiliPaiNavKey.BangumiDetail(100L)))
        assertFalse(shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.GLOBAL, BiliPaiNavKey.BangumiPlayer(100L, 1L)))
    }

    @Test
    fun movingWallpaperStaysMountedAcrossEligibleRoutes() {
        val wallpaperRoutes = listOf("home", "chat/123/1", "dynamic", "article/123", "search?keyword=test")
        wallpaperRoutes.forEach { route ->
            val usesWallpaper = shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.GLOBAL, route)
            assertTrue(shouldRenderRootHomeWallpaperMedia(true, false, usesWallpaper), route)
        }
        val usesWallpaper = shouldRenderGlobalHomeWallpaperBackdrop(HomeWallpaperEffectScope.GLOBAL, "video/BV1")
        assertFalse(shouldRenderRootHomeWallpaperMedia(true, false, usesWallpaper))
        assertTrue(shouldRenderRootHomeWallpaperMedia(true, true, usesWallpaper))
        assertFalse(shouldRenderRootHomeWallpaperMedia(false, true, activeRouteUsesWallpaper = true))
    }

    @Test
    fun globalHomeWallpaperDoesNotFollowVideoCardDepth() {
        assertFalse(
            shouldApplyVideoCardDepthToGlobalHomeWallpaper(
                wallpaperVisible = true,
                phase = VideoCardTransitionBackgroundPhase.IDLE,
            )
        )
        assertFalse(
            shouldApplyVideoCardDepthToGlobalHomeWallpaper(
                wallpaperVisible = true,
                phase = VideoCardTransitionBackgroundPhase.OPENING,
            )
        )
        assertFalse(
            shouldApplyVideoCardDepthToGlobalHomeWallpaper(
                wallpaperVisible = true,
                phase = VideoCardTransitionBackgroundPhase.HELD,
            )
        )
        assertFalse(
            shouldApplyVideoCardDepthToGlobalHomeWallpaper(
                wallpaperVisible = true,
                phase = VideoCardTransitionBackgroundPhase.RETURNING,
            )
        )
        assertFalse(
            shouldApplyVideoCardDepthToGlobalHomeWallpaper(
                wallpaperVisible = false,
                phase = VideoCardTransitionBackgroundPhase.OPENING,
            )
        )
    }

    @Test
    fun globalHomeWallpaperBackdropUsesWeakPresenceProtection() {
        val homeOnly = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false
        )
        val global = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false,
            globalWallpaper = true
        )

        assertTrue(global.baseBackgroundAlpha > homeOnly.baseBackgroundAlpha)
        assertTrue(global.scrimAlpha > homeOnly.scrimAlpha)
        assertTrue(global.blurRadiusDp < homeOnly.blurRadiusDp)
        assertTrue(global.blurRadiusDp <= 14f)
    }

    @Test
    fun globalHomeWallpaperBackdropGetsMoreConservativeInDataSaver() {
        val normal = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false,
            globalWallpaper = true
        )
        val dataSaver = resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = true,
            effectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = true,
            globalWallpaper = true
        )

        assertTrue(dataSaver.baseBackgroundAlpha > normal.baseBackgroundAlpha)
        assertTrue(dataSaver.detailAlpha < normal.detailAlpha)
        assertTrue(dataSaver.blurRadiusDp <= 8f)
    }

    @Test
    fun homeWallpaperDecodeSizeCapsLargeScreensAndDataSaver() {
        assertEquals(
            1080 to 1920,
            resolveHomeWallpaperDecodeSizePx(
                screenWidthDp = 1200,
                screenHeightDp = 900,
                density = 3f,
                isDataSaverActive = false
            )
        )
        assertEquals(
            720 to 1280,
            resolveHomeWallpaperDecodeSizePx(
                screenWidthDp = 1200,
                screenHeightDp = 900,
                density = 3f,
                isDataSaverActive = true
            )
        )
        assertEquals(
            540 to 960,
            resolveHomeWallpaperDecodeSizePx(
                screenWidthDp = 1200,
                screenHeightDp = 900,
                density = 3f,
                isDataSaverActive = false,
                blurRadiusDp = 24f
            )
        )
    }

    @Test
    fun cardInfoSurfaceLetsWallpaperTintThroughWhenEnabled() {
        val appearance = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false
        )

        assertEquals(true, appearance.useTintedSurface)
        assertEquals(0.16f, appearance.containerAlpha)
        assertTrue(appearance.borderAlpha > 0f)
    }

    @Test
    fun cardInfoSurfaceGetsDenserInDarkThemeAndDataSaver() {
        val light = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false
        )
        val dark = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = true,
            isDataSaverActive = false
        )
        val dataSaver = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = true
        )

        assertTrue(dark.containerAlpha > light.containerAlpha)
        assertTrue(dataSaver.containerAlpha > light.containerAlpha)
    }

    @Test
    fun originalWallpaperModeKeepsReadableCardInfoSurfaceWithoutHidingWallpaper() {
        val softBlur = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false
        )
        val original = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.ORIGINAL,
            isDarkTheme = false,
            isDataSaverActive = false
        )

        assertTrue(original.containerAlpha < softBlur.containerAlpha)
        assertTrue(original.containerAlpha > 0.10f)
        assertTrue(original.borderAlpha > softBlur.borderAlpha)
    }

    @Test
    fun strongBlurUsesDenserCardInfoSurfaceThanSoftBlur() {
        val softBlur = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false
        )
        val strongBlur = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.STRONG_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false
        )

        assertTrue(strongBlur.containerAlpha > softBlur.containerAlpha)
    }

    @Test
    fun cardInfoRealtimeBlurAndLiquidGlassAreIndependent() {
        val blurOnly = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false,
            infoGlassMode = HomeCardInfoGlassMode.REALTIME_BLUR,
            hasWallpaperHazeState = true,
            hasLayerBackdrop = true,
            blurEnabled = true
        )
        val liquidOnly = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false,
            infoGlassMode = HomeCardInfoGlassMode.REALTIME_LIQUID_GLASS,
            hasWallpaperHazeState = true,
            hasLayerBackdrop = true,
            blurEnabled = true
        )
        val both = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false,
            infoGlassMode = HomeCardInfoGlassMode.BLUR_AND_LIQUID,
            hasWallpaperHazeState = true,
            hasLayerBackdrop = true,
            blurEnabled = true
        )
        assertTrue(blurOnly.useRealtimeHaze)
        assertFalse(blurOnly.useRealtimeLiquidGlass)
        assertFalse(liquidOnly.useRealtimeHaze)
        assertTrue(liquidOnly.useRealtimeLiquidGlass)
        assertTrue(both.useRealtimeHaze)
        assertTrue(both.useRealtimeLiquidGlass)
        // Keep fill light so frosted wallpaper is visible (was invisible before).
        assertTrue(blurOnly.containerAlpha <= 0.14f)
    }

    @Test
    fun cardInfoRealtimeBlurRequiresWallpaperHazeState() {
        val appearance = resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = true,
            wallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
            isDarkTheme = false,
            isDataSaverActive = false,
            infoGlassMode = HomeCardInfoGlassMode.REALTIME_BLUR,
            hasWallpaperHazeState = false,
            hasLayerBackdrop = true,
            blurEnabled = true
        )
        assertFalse(appearance.useRealtimeHaze)
        assertEquals(0.16f, appearance.containerAlpha)
    }

    @Test
    fun cardInfoLiquidGlassRequiresLayerBackdrop() {
        assertFalse(
            shouldUseRealtimeHomeCardInfoLiquidGlass(
                infoGlassMode = HomeCardInfoGlassMode.REALTIME_LIQUID_GLASS,
                hasLayerBackdrop = false,
                blurEnabled = true,
                isDataSaverActive = false
            )
        )
        assertTrue(
            shouldUseRealtimeHomeCardInfoLiquidGlass(
                infoGlassMode = HomeCardInfoGlassMode.REALTIME_LIQUID_GLASS,
                hasLayerBackdrop = true,
                blurEnabled = true,
                isDataSaverActive = false
            )
        )
    }

    @Test
    fun cardInfoRealtimeEffectsDisabledInDataSaver() {
        assertFalse(
            shouldUseRealtimeHomeCardInfoBlur(
                infoGlassMode = HomeCardInfoGlassMode.BLUR_AND_LIQUID,
                hasWallpaperHazeState = true,
                blurEnabled = true,
                isDataSaverActive = true
            )
        )
        assertFalse(
            shouldUseRealtimeHomeCardInfoLiquidGlass(
                infoGlassMode = HomeCardInfoGlassMode.BLUR_AND_LIQUID,
                hasLayerBackdrop = true,
                blurEnabled = true,
                isDataSaverActive = true
            )
        )
    }

    @Test
    fun homeWallpaperUriPrefersDedicatedHomeWallpaper() {
        val resolved = resolveHomeWallpaperUri(
            homeWallpaperUri = "content://home-wallpaper",
            splashWallpaperUri = "file://splash-wallpaper"
        )

        assertEquals("content://home-wallpaper", resolved)
    }

    @Test
    fun homeWallpaperUriFallsBackToSplashWallpaperUntilConfigured() {
        val resolved = resolveHomeWallpaperUri(
            homeWallpaperUri = "",
            splashWallpaperUri = "file://splash-wallpaper"
        )

        assertEquals("file://splash-wallpaper", resolved)
    }

    @Test
    fun homeWallpaperUriCanBeEmptyWhenNoWallpaperExists() {
        val resolved = resolveHomeWallpaperUri(
            homeWallpaperUri = " ",
            splashWallpaperUri = ""
        )

        assertEquals("", resolved)
    }
}
