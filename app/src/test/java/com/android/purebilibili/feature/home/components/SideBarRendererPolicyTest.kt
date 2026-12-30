package com.android.purebilibili.feature.home.components

import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.PresetPrimitiveRenderer
import com.android.purebilibili.core.ui.resolveAppNavigationCapabilities
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SideBarRendererPolicyTest {

    @Test
    fun miuixVariantRoutesToOfficialNavigationRail() {
        assertEquals(
            true,
            resolveAppNavigationCapabilities(PresetPrimitiveRenderer.MIUIX_BRIDGED).usePlatformSideRail
        )
    }

    @Test
    fun materialKeepsFrostedSideBar() {
        assertEquals(
            false,
            resolveAppNavigationCapabilities(PresetPrimitiveRenderer.MATERIAL3).usePlatformSideRail
        )
    }

    @Test
    fun expandableRailOnlyOnExpandedWidthClass() {
        assertTrue(shouldUseExpandableMiuixSideBar(isExpandedWidthClass = true))
        assertFalse(shouldUseExpandableMiuixSideBar(isExpandedWidthClass = false))
    }

    @Test
    fun officialSideBarItemRequiresNoSkinBitmap() {
        assertTrue(shouldUseMiuixOfficialSideBarItem(skinIconPath = null))
        assertFalse(shouldUseMiuixOfficialSideBarItem(skinIconPath = "/skin/home.png"))
    }

    @Test
    fun homeDoubleTapMapsFromRapidSuccessiveClicks() {
        assertEquals(
            HomeSideBarClickAction.NAVIGATE,
            resolveHomeSideBarClickAction(
                item = BottomNavItem.HOME,
                nowMs = 1_000L,
                lastHomeClickMs = 0L
            )
        )
        assertEquals(
            HomeSideBarClickAction.HOME_DOUBLE_TAP,
            resolveHomeSideBarClickAction(
                item = BottomNavItem.HOME,
                nowMs = 1_200L,
                lastHomeClickMs = 1_000L
            )
        )
        assertEquals(
            HomeSideBarClickAction.NAVIGATE,
            resolveHomeSideBarClickAction(
                item = BottomNavItem.DYNAMIC,
                nowMs = 1_200L,
                lastHomeClickMs = 1_000L
            )
        )
    }

    @Test
    fun dynamicDoubleTapMapsFromRapidSuccessiveClicks() {
        assertFalse(
            resolveDynamicSideBarClickAction(
                item = BottomNavItem.DYNAMIC,
                nowMs = 1_000L,
                lastDynamicClickMs = 0L
            )
        )
        assertTrue(
            resolveDynamicSideBarClickAction(
                item = BottomNavItem.DYNAMIC,
                nowMs = 1_200L,
                lastDynamicClickMs = 1_000L
            )
        )
        assertFalse(
            resolveDynamicSideBarClickAction(
                item = BottomNavItem.HOME,
                nowMs = 1_200L,
                lastDynamicClickMs = 1_000L
            )
        )
        assertFalse(
            resolveDynamicSideBarClickAction(
                item = BottomNavItem.DYNAMIC,
                nowMs = 1_400L,
                lastDynamicClickMs = 1_000L
            )
        )
    }

    @Test
    fun frostedSideBarSourceRoutesMiuixBranchToOfficialRail() {
        val source = File("src/main/java/com/android/purebilibili/feature/home/components/SideBar.kt")
            .takeIf { it.exists() }
            ?.readText()
            ?: File("app/src/main/java/com/android/purebilibili/feature/home/components/SideBar.kt").readText()

        assertTrue(source.contains("rememberAppNavigationCapabilities()"))
        assertTrue(source.contains("AppPlatformNavigationRail("))
        assertTrue(source.contains("AppPlatformNavigationRailItem("))
        assertTrue(source.contains("expanded = expandable"))
        assertTrue(source.contains("initiallyExpanded = sidebarExpanded"))
        assertTrue(source.contains("onExpandedChange = onSidebarExpandedChange"))
        assertTrue(source.contains("shouldUseExpandableMiuixSideBar("))
        assertTrue(source.contains("shouldUseMiuixOfficialSideBarItem(skinIconPath)"))
        assertTrue(source.contains("MiuixSideBarSkinItem("))
        assertTrue(source.contains("label = \"\${item.name}_miuix_side_bar\""))
        assertTrue(source.contains("modifier = animatedItemModifier"))
        assertTrue(source.contains("SideBarAccountSwitchButton("))
        assertTrue(source.contains("onAccountSwitchClick"))
        assertTrue(source.contains("resolveHomeSideBarClickAction("))
        assertFalse(source.contains("import top.yukonga.miuix.kmp.basic.NavigationRail as MiuixNavigationRail"))
        assertFalse(source.contains("import top.yukonga.miuix.kmp.basic.NavigationRailItem as MiuixNavigationRailItem"))
    }

    @Test
    fun materialSideBarUsesMd3IconPairsWithSharedSelectionTransform() {
        val source = File("src/main/java/com/android/purebilibili/feature/home/components/SideBar.kt")
            .takeIf { it.exists() }
            ?.readText()
            ?: File("app/src/main/java/com/android/purebilibili/feature/home/components/SideBar.kt").readText()
        val materialSideBarSource = source.substringAfter("private fun FrostedSideBarContent(")

        assertTrue(source.contains("FrostedSideBarBlendedMaterialIcon("))
        assertTrue(source.contains("resolveMaterialBottomBarIcon(item, selected = false)"))
        assertTrue(source.contains("resolveMaterialBottomBarIcon(item, selected = true)"))
        assertTrue(materialSideBarSource.contains("FrostedSideBarBlendedMaterialIcon("))
        assertFalse(materialSideBarSource.contains("resolveHomeNavigationBarIcon("))
        assertTrue(materialSideBarSource.contains("rememberNavigationSelectionTransform("))
        assertTrue(materialSideBarSource.contains("rotationZ = selectionTransform.rotationDegrees()"))
        assertTrue(materialSideBarSource.contains("scaleX = selectionTransform.scale()"))
    }

    @Test
    fun liquidGlassEnabledRoutesBothMd3AndMiuixToLiquidGlassSideBar() {
        assertEquals(
            HomeSideBarRenderer.LIQUID_GLASS,
            resolveHomeSideBarRenderer(
                liquidGlassEnabled = true,
                usePlatformSideRail = true,
                uiStyle = AppUiStyle.MIUIX,
                hasUiSkinDecoration = false,
                hasCustomItemColors = false,
            ),
        )
        assertEquals(
            HomeSideBarRenderer.LIQUID_GLASS,
            resolveHomeSideBarRenderer(
                liquidGlassEnabled = true,
                usePlatformSideRail = false,
                uiStyle = AppUiStyle.MATERIAL3,
                hasUiSkinDecoration = false,
                hasCustomItemColors = false,
            ),
        )
    }

    @Test
    fun liquidGlassDisabledPreservesNativeMiuixMd3AndFrostedPaths() {
        assertEquals(
            HomeSideBarRenderer.MIUIX_PLATFORM,
            resolveHomeSideBarRenderer(
                liquidGlassEnabled = false,
                usePlatformSideRail = true,
                uiStyle = AppUiStyle.MIUIX,
                hasUiSkinDecoration = false,
                hasCustomItemColors = false,
            ),
        )
        assertEquals(
            HomeSideBarRenderer.MATERIAL3_NATIVE,
            resolveHomeSideBarRenderer(
                liquidGlassEnabled = false,
                usePlatformSideRail = false,
                uiStyle = AppUiStyle.MATERIAL3,
                hasUiSkinDecoration = false,
                hasCustomItemColors = false,
            ),
        )
        assertEquals(
            HomeSideBarRenderer.FROSTED_FALLBACK,
            resolveHomeSideBarRenderer(
                liquidGlassEnabled = false,
                usePlatformSideRail = false,
                uiStyle = AppUiStyle.MATERIAL3,
                hasUiSkinDecoration = true,
                hasCustomItemColors = false,
            ),
        )
    }

    @Test
    fun liquidSideBarGeometryStaysWithinShellAndScalesWithFontSize() {
        val collapsed = resolveSideBarLiquidGeometry(isExpanded = false, fontScale = 1f)
        val expanded = resolveSideBarLiquidGeometry(isExpanded = true, fontScale = 1f)
        val largeFontCollapsed = resolveSideBarLiquidGeometry(isExpanded = false, fontScale = 2.0f)

        assertTrue(collapsed.indicatorWidthDp < collapsed.shellWidthDp)
        // 收起态指示器为竖向椭圆胶囊（高 > 宽），且顶部净边距与左右边距一致（4dp）。
        assertTrue(collapsed.indicatorHeightDp > collapsed.indicatorWidthDp)
        assertEquals(
            collapsed.indicatorHorizontalInsetDp,
            collapsed.shellVerticalPaddingDp + collapsed.indicatorVerticalInsetDp,
        )
        assertTrue(expanded.indicatorWidthDp < expanded.shellWidthDp)
        assertTrue(expanded.outerWidthDp > collapsed.outerWidthDp)
        assertTrue(collapsed.itemHeightDp >= 48f)
        assertTrue(expanded.itemHeightDp >= 48f)
        assertTrue(largeFontCollapsed.itemHeightDp > collapsed.itemHeightDp)
        assertEquals(
            resolveSideBarLiquidGeometry(isExpanded = false, fontScale = 1.35f).itemHeightDp,
            largeFontCollapsed.itemHeightDp,
        )
    }

    @Test
    fun sideBarItemSelectionProgressInterpolatesBetweenAdjacentSlots() {
        assertEquals(1f, resolveSideBarItemSelectionProgress(itemIndex = 1, indicatorPosition = 1f))
        assertEquals(0.5f, resolveSideBarItemSelectionProgress(itemIndex = 1, indicatorPosition = 1.5f))
        assertEquals(0f, resolveSideBarItemSelectionProgress(itemIndex = 0, indicatorPosition = 1.5f))
    }

    @Test
    fun verticalIndicatorExpandsHorizontalChromaticBandWhenPressed() {
        // 横向底栏在 gapOnlyDispersion = false 时保持原有 null（沿用 shader 四角权重）。
        assertEquals(
            null,
            resolveHomeIndicatorChromaticEdgeBandDp(
                restHeightDp = 56f,
                progress = 1f,
                gapBandDp = 4f,
                chromaticAberration = 0.5f,
                chromaticBandHorizontal = false,
                gapOnlyDispersion = false,
            ),
        )
        // 纵向侧栏按压放大时显式启用左右边缘色散带，避免 y=0 中段色散归零。
        val verticalPressedBand = resolveHomeIndicatorChromaticEdgeBandDp(
            restHeightDp = 44f,
            progress = 1f,
            gapBandDp = 3f,
            chromaticAberration = 0.5f,
            chromaticBandHorizontal = true,
            gapOnlyDispersion = false,
        )
        assertTrue(verticalPressedBand != null && verticalPressedBand >= 9f)
        // 纵向侧栏静止时不激活色散带。
        assertEquals(
            0f,
            resolveHomeIndicatorChromaticEdgeBandDp(
                restHeightDp = 44f,
                progress = 0f,
                gapBandDp = 0f,
                chromaticAberration = 0.5f,
                chromaticBandHorizontal = true,
                gapOnlyDispersion = false,
            ),
        )
    }
}
