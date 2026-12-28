package com.android.purebilibili.feature.video.ui.overlay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TopControlBarLayoutPolicyTest {
    @Test
    fun everyMode_hasTheSameNativeHeaderGeometry() {
        for (portrait in listOf(false, true)) {
            for (fullscreen in listOf(false, true)) {
                val policy = resolveTopControlBarLayoutPolicy(portrait, fullscreen)
                assertEquals(42, policy.buttonWidthDp)
                assertEquals(34, policy.buttonHeightDp)
                assertEquals(12, policy.verticalPaddingDp)
                assertEquals(16, policy.titleFontSp)
                assertEquals(13, policy.statusFontSp)
                assertEquals(11, policy.onlineCountFontSp)
            }
        }
    }

    @Test
    fun topBar_padsOnlyWhenHostReportsVisibleStatusBar() {
        for (fullscreen in listOf(false, true)) {
            assertTrue(shouldApplyStatusBarPaddingToTopControlBar(fullscreen, statusBarVisible = true))
            assertFalse(shouldApplyStatusBarPaddingToTopControlBar(fullscreen, statusBarVisible = false))
        }
    }

    @Test
    fun portraitFullscreen_reservesTopSafetyEvenWithHiddenSystemBars() {
        assertTrue(shouldReserveHiddenPlayerStatusBar(isFullscreen = true, isPortrait = true))
        assertFalse(shouldReserveHiddenPlayerStatusBar(isFullscreen = true, isPortrait = false))
        assertFalse(shouldReserveHiddenPlayerStatusBar(isFullscreen = false, isPortrait = true))
        assertFalse(shouldReserveHiddenPlayerStatusBar(isFullscreen = false, isPortrait = false))
    }

    @Test
    fun landscapeTopBarAuthor_showsOnlyInNonSimplifiedLandscapeFullscreenWithAuthor() {
        assertTrue(
            shouldShowLandscapeTopBarAuthor(
                isFullscreen = true,
                isPortrait = false,
                simplifiedPortrait = false,
                authorName = "测试UP",
            )
        )
        assertFalse(
            shouldShowLandscapeTopBarAuthor(
                isFullscreen = false,
                isPortrait = false,
                simplifiedPortrait = false,
                authorName = "测试UP",
            )
        )
        assertFalse(
            shouldShowLandscapeTopBarAuthor(
                isFullscreen = true,
                isPortrait = true,
                simplifiedPortrait = false,
                authorName = "测试UP",
            )
        )
        assertFalse(
            shouldShowLandscapeTopBarAuthor(
                isFullscreen = true,
                isPortrait = false,
                simplifiedPortrait = true,
                authorName = "测试UP",
            )
        )
        assertFalse(
            shouldShowLandscapeTopBarAuthor(
                isFullscreen = true,
                isPortrait = false,
                simplifiedPortrait = false,
                authorName = "   ",
            )
        )
    }

    @Test
    fun landscapeEndDrawerTab_selectsUpVideosOnlyWhenOwnerAvailable() {
        assertEquals(
            LANDSCAPE_END_DRAWER_TAB_UP_VIDEOS,
            resolveLandscapeEndDrawerSelectedTab(
                initialSelectedTab = LANDSCAPE_END_DRAWER_TAB_UP_VIDEOS,
                hasSeason = true,
                showAiSummaryTab = true,
                showUpVideosTab = true,
            )
        )
        assertEquals(
            0,
            resolveLandscapeEndDrawerSelectedTab(
                initialSelectedTab = LANDSCAPE_END_DRAWER_TAB_UP_VIDEOS,
                hasSeason = true,
                showAiSummaryTab = true,
                showUpVideosTab = false,
            )
        )
    }
}
