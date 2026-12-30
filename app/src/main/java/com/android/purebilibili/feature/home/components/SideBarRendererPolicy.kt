package com.android.purebilibili.feature.home.components

import com.android.purebilibili.core.theme.AppUiStyle
import kotlin.math.abs

enum class HomeSideBarRenderer {
    LIQUID_GLASS,
    MIUIX_PLATFORM,
    MATERIAL3_NATIVE,
    FROSTED_FALLBACK,
}

/**
 * 统一决策平板/大屏首页侧边栏渲染器：
 * - 开启液态玻璃（受总开关与 BOTTOM_DOCK 场景门控）时，MD3 与 Miuix 均走液态玻璃侧向 Dock；
 * - 关闭液态玻璃时，完整保留原生 Miuix 官轨、原生 MD3 轨/抽屉与毛玻璃回退路径。
 */
fun resolveHomeSideBarRenderer(
    liquidGlassEnabled: Boolean,
    usePlatformSideRail: Boolean,
    uiStyle: AppUiStyle,
    hasUiSkinDecoration: Boolean,
    hasCustomItemColors: Boolean,
): HomeSideBarRenderer = when {
    liquidGlassEnabled -> HomeSideBarRenderer.LIQUID_GLASS
    usePlatformSideRail -> HomeSideBarRenderer.MIUIX_PLATFORM
    uiStyle == AppUiStyle.MATERIAL3 && !hasUiSkinDecoration && !hasCustomItemColors ->
        HomeSideBarRenderer.MATERIAL3_NATIVE
    else -> HomeSideBarRenderer.FROSTED_FALLBACK
}

internal data class SideBarLiquidGeometry(
    val outerWidthDp: Float,
    val shellHorizontalPaddingDp: Float,
    val shellVerticalPaddingDp: Float,
    val itemHeightDp: Float,
    val itemSpacingDp: Float,
    val indicatorHorizontalInsetDp: Float,
    val indicatorVerticalInsetDp: Float,
    val shellCornerRadiusDp: Float,
) {
    val shellWidthDp: Float
        get() = (outerWidthDp - shellHorizontalPaddingDp * 2f).coerceAtLeast(56f)

    val indicatorWidthDp: Float
        get() = (shellWidthDp - indicatorHorizontalInsetDp * 2f).coerceAtLeast(44f)

    val indicatorHeightDp: Float
        get() = (itemHeightDp - indicatorVerticalInsetDp * 2f).coerceAtLeast(40f)

    val itemSlotHeightDp: Float
        get() = itemHeightDp + itemSpacingDp
}

/**
 * 液态玻璃侧向 Dock 的几何参数：
 * - 收起态对齐 VerticalPhoneDock：64dp 壳宽、56×68dp 竖向椭圆胶囊指示器，
 *   顶部留白 = shellVerticalPaddingDp(2dp) + indicatorVerticalInsetDp(2dp) = 4dp，与左右 4dp 边沿等距同心；
 * - 展开态为大圆角液态玻璃侧栏；支持字体缩放保持可读与触控面积。
 */
internal fun resolveSideBarLiquidGeometry(
    isExpanded: Boolean,
    fontScale: Float = 1f,
): SideBarLiquidGeometry {
    val clampedScale = fontScale.coerceIn(1f, 1.35f)
    return if (isExpanded) {
        SideBarLiquidGeometry(
            outerWidthDp = 204f,
            shellHorizontalPaddingDp = 8f,
            shellVerticalPaddingDp = 6f,
            itemHeightDp = (50f * clampedScale).coerceAtLeast(50f),
            itemSpacingDp = 4f,
            indicatorHorizontalInsetDp = 6f,
            indicatorVerticalInsetDp = 2f,
            shellCornerRadiusDp = 28f,
        )
    } else {
        SideBarLiquidGeometry(
            outerWidthDp = 80f,
            shellHorizontalPaddingDp = 8f,
            shellVerticalPaddingDp = 2f,
            itemHeightDp = (72f * clampedScale).coerceAtLeast(72f),
            itemSpacingDp = 2f,
            indicatorHorizontalInsetDp = 4f,
            indicatorVerticalInsetDp = 2f,
            shellCornerRadiusDp = 32f,
        )
    }
}

internal fun resolveSideBarItemSelectionProgress(
    itemIndex: Int,
    indicatorPosition: Float,
): Float = (1f - abs(itemIndex.toFloat() - indicatorPosition)).coerceIn(0f, 1f)

/** Expanded width class gets the 0.9.3 expandable rail; Medium stays classic fixed. */
fun shouldUseExpandableMiuixSideBar(isExpandedWidthClass: Boolean): Boolean = isExpandedWidthClass

/** Official [top.yukonga.miuix.kmp.basic.NavigationRailItem] cannot host skin bitmaps. */
fun shouldUseMiuixOfficialSideBarItem(skinIconPath: String?): Boolean = skinIconPath == null

enum class HomeSideBarClickAction {
    NAVIGATE,
    HOME_DOUBLE_TAP
}

/**
 * Maps rapid successive Home taps onto the existing scroll-to-top double-tap behavior
 * when the official Miuix rail item only exposes a single [onClick].
 */
fun resolveHomeSideBarClickAction(
    item: BottomNavItem,
    nowMs: Long,
    lastHomeClickMs: Long,
    doubleTapWindowMs: Long = 300L
): HomeSideBarClickAction {
    if (item != BottomNavItem.HOME) return HomeSideBarClickAction.NAVIGATE
    if (lastHomeClickMs > 0L && nowMs - lastHomeClickMs <= doubleTapWindowMs) {
        return HomeSideBarClickAction.HOME_DOUBLE_TAP
    }
    return HomeSideBarClickAction.NAVIGATE
}

/**
 * Maps rapid successive Dynamic taps onto the dynamic double-tap scroll-to-top and refresh behavior
 * when the navigation item only exposes a single [onClick].
 */
fun resolveDynamicSideBarClickAction(
    item: BottomNavItem,
    nowMs: Long,
    lastDynamicClickMs: Long,
    doubleTapWindowMs: Long = 300L
): Boolean {
    if (item != BottomNavItem.DYNAMIC) return false
    return lastDynamicClickMs > 0L && nowMs - lastDynamicClickMs <= doubleTapWindowMs
}

