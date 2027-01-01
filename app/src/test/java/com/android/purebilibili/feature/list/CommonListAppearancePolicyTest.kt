package com.android.purebilibili.feature.list

import java.io.File
import com.android.purebilibili.core.store.HomeHeaderBlurMode
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.ui.AppSemanticIconFamily
import com.android.purebilibili.core.ui.AppTopChromePolicy
import com.android.purebilibili.core.ui.AppTopTabPresentation
import com.android.purebilibili.core.ui.CompactCapsuleChromeSpec
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CommonListAppearancePolicyTest {
    @Test
    fun historyLiquidReuse_usesTransparentFloatingHeaderChrome() {
        assertTrue(
            shouldUseFloatingCommonListHeaderChrome(
                isHistoryPage = true,
                globalLiquidGlassReuseEnabled = true,
            )
        )
        assertFalse(
            shouldUseFloatingCommonListHeaderChrome(
                isHistoryPage = true,
                globalLiquidGlassReuseEnabled = false,
            )
        )
        assertFalse(
            shouldUseFloatingCommonListHeaderChrome(
                isHistoryPage = false,
                globalLiquidGlassReuseEnabled = true,
            )
        )
        assertTrue(
            shouldUseFloatingCommonListHeaderChrome(
                isHistoryPage = false,
                isFavoritePage = true,
                globalLiquidGlassReuseEnabled = true,
            )
        )
        assertFalse(
            shouldUseFloatingCommonListHeaderChrome(
                isHistoryPage = false,
                isFavoritePage = true,
                globalLiquidGlassReuseEnabled = false,
            )
        )
    }

    @Test
    fun collapsibleListModesCollapseTitleDownToStatusBarInset() {
        assertEquals(
            0f,
            resolveCommonListHeaderMaxCollapsePxForMode(
                collapseMode = com.android.purebilibili.core.store.CommonListHeaderCollapseMode.ALWAYS_VISIBLE,
                fixedTopBarHeightPx = 96,
                statusBarHeightPx = 24f,
            ),
        )
        assertEquals(
            72f,
            resolveCommonListHeaderMaxCollapsePxForMode(
                collapseMode = com.android.purebilibili.core.store.CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL,
                fixedTopBarHeightPx = 96,
                statusBarHeightPx = 24f,
            ),
        )
        assertEquals(
            72f,
            resolveCommonListHeaderMaxCollapsePxForMode(
                collapseMode = com.android.purebilibili.core.store.CommonListHeaderCollapseMode.SHOW_AT_TOP_ONLY,
                fixedTopBarHeightPx = 96,
                statusBarHeightPx = 24f,
            ),
        )
    }

    @Test
    fun historyHeaderCollapse_movesTitleBarAndPinsBothFloatingDocks() {
        assertEquals(
            180f,
            resolveCommonListHeaderMaxCollapsePx(
                headerHeightPx = 320,
                pinnedDockHeightPx = 92,
                topInsetPx = 48f,
                retainPinnedDock = true,
            ),
        )
        assertEquals(
            320f,
            resolveCommonListHeaderMaxCollapsePx(
                headerHeightPx = 320,
                pinnedDockHeightPx = 92,
                topInsetPx = 48f,
                retainPinnedDock = false,
            ),
        )

        val source = listOf(
            File("app/src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt"),
            File("src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt")
        ).first { it.exists() }.readText()
        assertTrue(source.contains("(headerHeightPx.toFloat() - statusBarHeightPx).coerceAtLeast(0f)"))
        assertTrue(source.contains("placeable.placeRelative(0, y)"))
        assertTrue(source.contains("if (constraints.hasBoundedWidth)"))
        assertTrue(source.contains("maxWidth = boundedMaxWidth"))
        assertEquals(
            -96,
            resolveHistoryTitleOffsetPx(
                headerOffsetPx = -48f,
                maxCollapsePx = 48f,
                titleHeightPx = 96,
            ),
        )
    }


    @Test
    fun commonListGridWidth_preservesPhoneDensityAndTabletReadability() {
        assertEquals(170.dp, resolveCommonListGridMinColumnWidth(isExpandedScreen = false))
        assertEquals(240.dp, resolveCommonListGridMinColumnWidth(isExpandedScreen = true))
    }

    @Test
    fun favoritePreviewWidth_isOwnedByLayoutPolicy() {
        assertEquals(112.dp, resolveFavoriteSubscribedFolderPreviewWidth())
    }

    @Test
    fun followPreset_keepsHeaderBlurForCommonList() {
        val enabled = resolveCommonListHeaderBlurEnabled(
            homeSettings = HomeSettings(
                headerBlurMode = HomeHeaderBlurMode.FOLLOW_PRESET
            ),
        )

        assertTrue(enabled)
    }

    @Test
    fun alwaysOff_disablesHeaderBlurForCommonList() {
        val enabled = resolveCommonListHeaderBlurEnabled(
            homeSettings = HomeSettings(
                headerBlurMode = HomeHeaderBlurMode.ALWAYS_OFF
            ),
        )

        assertFalse(enabled)
    }

    @Test
    fun commonListVideoCardAppearance_followsHomeChromeToggles() {
        val appearance = resolveCommonListVideoCardAppearance(
            homeSettings = HomeSettings(
                headerBlurMode = HomeHeaderBlurMode.FOLLOW_PRESET,
                isBottomBarBlurEnabled = false,
                isTopBarLiquidGlassEnabled = false,
                isBottomBarLiquidGlassEnabled = false,
                showHomeCoverGlassBadges = true,
                showHomeInfoGlassBadges = true
            ),
            liquidGlassEnabled = false,
        )

        assertFalse(appearance.glassEnabled)
        assertTrue(appearance.blurEnabled)
        assertFalse(appearance.showCoverGlassBadges)
        assertFalse(appearance.showInfoGlassBadges)
    }

    @Test
    fun commonListHeaderLocalBlur_isDisabledWhenGlobalWallpaperIsVisible() {
        assertFalse(
            shouldUseCommonListHeaderLocalBlur(
                headerBlurEnabled = true,
                globalWallpaperVisible = true
            )
        )
    }

    @Test
    fun commonListHeaderLocalBlur_remainsEnabledWithoutGlobalWallpaper() {
        assertTrue(
            shouldUseCommonListHeaderLocalBlur(
                headerBlurEnabled = true,
                globalWallpaperVisible = false
            )
        )
    }

    @Test
    fun commonListViewportTopPadding_keepsScrollableContentBelowHeader() {
        assertEquals(148.dp, resolveCommonListViewportTopPadding(148.dp))
        assertEquals(0.dp, resolveCommonListViewportTopPadding((-12).dp))
    }

    @Test
    fun commonListTopBar_usesHeaderBlurBudget() {
        val source = listOf(
            File("app/src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt"),
            File("src/main/java/com/android/purebilibili/feature/list/CommonListScreen.kt")
        ).first { it.exists() }.readText()

        assertTrue(source.contains("surfaceType = BlurSurfaceType.HEADER"))
    }


    @Test
    fun movingCapsuleFavoriteHeaderLayout_prefersCompactSearchAndChips() {
        val layout = resolveCommonListFavoriteHeaderLayout(
            topChromePolicy = testTopChromePolicy(
                presentation = AppTopTabPresentation.MOVING_CAPSULE,
                primaryHeightDp = 44,
                chipHeightDp = 36,
                compactChipHeightDp = 32,
            ),
        )

        assertEquals(44, layout.searchBarHeightDp)
        assertEquals(44, layout.browseToggleHeightDp)
        assertEquals(30, layout.browseToggleIndicatorHeightDp)
        assertEquals(14, layout.browseToggleLabelFontSizeSp)
        assertEquals(32, layout.folderChipMinHeightDp)
        assertTrue(layout.headerBackgroundAlphaMultiplier < 1f)
    }

    @Test
    fun materialUnderlineFavoriteHeaderLayout_staysCompactWithoutBecomingTiny() {
        val layout = resolveCommonListFavoriteHeaderLayout(
            topChromePolicy = testTopChromePolicy(
                presentation = AppTopTabPresentation.MATERIAL_UNDERLINE,
                primaryHeightDp = 56,
                chipHeightDp = 32,
                compactChipHeightDp = 28,
            ),
        )

        assertEquals(56, layout.searchBarHeightDp)
        assertEquals(30, layout.browseToggleIndicatorHeightDp)
        assertEquals(14, layout.browseToggleLabelFontSizeSp)
        assertEquals(32, layout.folderChipMinHeightDp)
        assertTrue(layout.headerBackgroundAlphaMultiplier < 1f)
    }

    @Test
    fun alwaysVisibleMode_neverHidesListTabsAtTopOrDuringScroll() {
        assertTrue(
            resolveCommonListTabsVisibleOnScroll(
                firstVisibleItem = 0,
                scrollOffset = 0,
                lastFirstVisibleItem = 0,
                lastScrollOffset = 0,
                mode = com.android.purebilibili.core.store.CommonListHeaderCollapseMode.ALWAYS_VISIBLE,
                currentVisible = true,
            )
        )
        assertTrue(
            resolveCommonListTabsVisibleOnScroll(
                firstVisibleItem = 5,
                scrollOffset = 300,
                lastFirstVisibleItem = 2,
                lastScrollOffset = 0,
                mode = com.android.purebilibili.core.store.CommonListHeaderCollapseMode.ALWAYS_VISIBLE,
                currentVisible = false,
            )
        )
        assertFalse(
            resolveCommonListTabsVisibleOnScroll(
                firstVisibleItem = 5,
                scrollOffset = 300,
                lastFirstVisibleItem = 2,
                lastScrollOffset = 0,
                mode = com.android.purebilibili.core.store.CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL,
                currentVisible = true,
            )
        )
        assertTrue(
            resolveCommonListTabsVisibleOnScroll(
                firstVisibleItem = 2,
                scrollOffset = 0,
                lastFirstVisibleItem = 5,
                lastScrollOffset = 300,
                mode = com.android.purebilibili.core.store.CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL,
                currentVisible = false,
            )
        )
        assertFalse(
            resolveCommonListTabsVisibleOnScroll(
                firstVisibleItem = 1,
                scrollOffset = 0,
                lastFirstVisibleItem = 3,
                lastScrollOffset = 200,
                mode = com.android.purebilibili.core.store.CommonListHeaderCollapseMode.SHOW_AT_TOP_ONLY,
                currentVisible = true,
            )
        )
    }

    @Test
    fun wideHeaderLayout_boundsSearchWidthAndHidesCompactManualRefresh() {
        assertEquals(null, resolveCommonListWideHeaderSearchMaxWidth(360))
        assertEquals(null, resolveCommonListWideHeaderSearchMaxWidth(839))
        assertEquals(360.dp, resolveCommonListWideHeaderSearchMaxWidth(840))
        assertFalse(shouldUseWideInlineListHeader(700))
        assertTrue(shouldUseWideInlineListHeader(840))
        assertFalse(shouldShowCompactManualRefreshAction(360))
        assertTrue(shouldShowCompactManualRefreshAction(600))
    }

    private fun testTopChromePolicy(
        presentation: AppTopTabPresentation,
        primaryHeightDp: Int,
        chipHeightDp: Int,
        compactChipHeightDp: Int,
    ) = AppTopChromePolicy(
        tabPresentation = presentation,
        iconFamily = AppSemanticIconFamily.MATERIAL,
        compactChromeSpec = CompactCapsuleChromeSpec(
            primaryHeightDp = primaryHeightDp,
            secondaryButtonSizeDp = 48,
            chipHeightDp = chipHeightDp,
            compactChipHeightDp = compactChipHeightDp,
            primaryCornerRadiusDp = primaryHeightDp / 2,
            secondaryButtonCornerRadiusDp = 24,
            chipCornerRadiusDp = chipHeightDp / 2,
            compactChipCornerRadiusDp = compactChipHeightDp / 2,
            iconSizeDp = 20,
            smallIconSizeDp = 16,
            inputHorizontalPaddingDp = 12,
            chipHorizontalPaddingDp = 12,
            compactChipHorizontalPaddingDp = 10,
            standardGapDp = 8,
        ),
    )

}
