package com.android.purebilibili.core.util

import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement

/**
 * 统一平板导航模式判定，避免不同页面断点不一致导致底栏/侧栏显示冲突。
 * 用户选定的竖栏优先。桌面姿态的横向铰链会禁用侧栏。
 */
internal fun shouldUseSidebarNavigationForLayout(
    windowSizeClass: WindowSizeClass,
    tabletUseSidebar: Boolean,
    foldPosture: AppFoldPosture = AppFoldPosture.None,
    dockPlacement: PhoneDockPlacement = PhoneDockPlacement.Horizontal,
): Boolean {
    // Tabletop posture (horizontal hinge across the vertical rail) disables the side rail.
    // Book posture has a vertical hinge in the screen center; the side rail stays safely
    // on the far-left edge in the natural thumb zone away from the crease.
    if (foldPosture == AppFoldPosture.Tabletop) {
        return false
    }
    return dockPlacement == PhoneDockPlacement.Horizontal &&
        tabletUseSidebar && windowSizeClass.shouldUseSideNavigation
}

/**
 * 首页侧边抽屉仅在底栏导航模式下启用，避免与平板侧栏模式叠层冲突。
 */
internal fun shouldEnableHomeDrawer(useSideNavigation: Boolean): Boolean {
    return !useSideNavigation
}

/**
 * 是否使用展开式 NavigationRail（仅 Large/ExtraLarge 且无折叠姿态）。
 */
internal fun shouldUseExpandedNavigationRailForLayout(
    windowSizeClass: WindowSizeClass,
    foldPosture: AppFoldPosture = AppFoldPosture.None
): Boolean {
    if (foldPosture == AppFoldPosture.Book || foldPosture == AppFoldPosture.Tabletop) {
        return false
    }
    return windowSizeClass.shouldUseExpandedNavigationRail
}

/** 竖栏沿窗口外缘放置。窄窗、低窗和横向铰链姿态回到底部布局。 */
internal fun resolveDockPlacementForLayout(
    windowSizeClass: WindowSizeClass,
    foldPosture: AppFoldPosture = AppFoldPosture.None,
    requestedPlacement: PhoneDockPlacement,
): PhoneDockPlacement {
    val canUseVerticalDock = windowSizeClass.widthDp >= 240.dp &&
        windowSizeClass.heightSizeClass != WindowHeightSizeClass.Compact &&
        foldPosture != AppFoldPosture.Tabletop
    return if (canUseVerticalDock) requestedPlacement else PhoneDockPlacement.Horizontal
}
