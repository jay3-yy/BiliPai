package com.android.purebilibili.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.android.purebilibili.feature.home.components.BottomNavItem
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.toLegacyRoute

/**
 * 保存局部函数引用的最新实例。
 * Kotlin 局部函数引用（`::localFun`）的 `equals` 不比较捕获的局部变量，
 * 直接传给使用结构相等策略的 `rememberUpdatedState` 会在重组后保留首帧闭包。
 */
internal class LatestNavigationCallbackRef<T>(var value: T)

@Composable
internal fun <T> rememberLatestNavigationCallback(callback: T): LatestNavigationCallbackRef<T> =
    remember { LatestNavigationCallbackRef(callback) }.apply { value = callback }

internal enum class TopLevelNavigationAction {
    SKIP,
    POP_EXISTING,
    NAVIGATE_WITH_RESTORE
}

internal enum class BottomBarSelectionAction {
    NAVIGATE,
    RESELECT
}

internal enum class AppSystemBackAction {
    RETURN_TO_ROOT_TAB,
    NAVIGATE_UP,
    FINISH_ACTIVITY
}

internal data class BottomPagerRenderBudget(
    val isTransitionRunning: Boolean,
    val forceLowBlurBudget: Boolean,
    val deferProfileImmersiveBackground: Boolean
)

internal const val BOTTOM_TAB_RENDER_BUDGET_HOLD_MILLIS = 220L
internal const val BOTTOM_BAR_MAX_VISIBLE_ITEMS = 5
internal const val OFFICIAL_VIDEO_CHILD_STALE_TIMEOUT_MS = 1_000L

internal fun shouldAllowBottomPagerBackgroundWork(
    isMainHostTop: Boolean,
    isCardTransitionIdle: Boolean,
    isPagerNavigating: Boolean,
    isNavigationSettled: Boolean = true,
): Boolean = isMainHostTop && isCardTransitionIdle && !isPagerNavigating && isNavigationSettled

internal fun shouldClearOfficialVideoChildActiveOnWindowState(
    officialVideoChildActive: Boolean,
    hostWindowFocused: Boolean,
    hostResumed: Boolean,
): Boolean = officialVideoChildActive && hostWindowFocused && hostResumed

internal fun shouldArmNavigationSettleTimeout(
    isMainHostTop: Boolean,
    isNavigationSettled: Boolean,
    isPagerNavigating: Boolean,
    isCardGestureInProgress: Boolean,
): Boolean = isMainHostTop && !isNavigationSettled && !isPagerNavigating && !isCardGestureInProgress

internal fun resolveTopLevelNavigationAction(
    currentRoute: String?,
    targetRoute: String,
    hasTargetInBackStack: Boolean
): TopLevelNavigationAction {
    if (currentRoute == targetRoute) {
        return TopLevelNavigationAction.SKIP
    }

    if (hasTargetInBackStack) {
        return TopLevelNavigationAction.POP_EXISTING
    }

    return TopLevelNavigationAction.NAVIGATE_WITH_RESTORE
}

internal fun resolveBottomBarSelectionAction(
    currentItem: BottomNavItem,
    tappedItem: BottomNavItem,
    isOnMainHost: Boolean = true,
): BottomBarSelectionAction {
    return if (isOnMainHost && currentItem == tappedItem) {
        BottomBarSelectionAction.RESELECT
    } else {
        BottomBarSelectionAction.NAVIGATE
    }
}

internal fun shouldScrollToTopOnBottomBarReselect(item: BottomNavItem): Boolean {
    return when (item) {
        BottomNavItem.HOME,
        BottomNavItem.DYNAMIC,
        BottomNavItem.HISTORY,
        BottomNavItem.PROFILE,
        BottomNavItem.FAVORITE,
        BottomNavItem.FAVORITE_SUBSCRIBED,
        BottomNavItem.SUBSCRIPTIONS,
        BottomNavItem.LIVE,
        BottomNavItem.WATCHLATER -> true
        BottomNavItem.LISTEN_VIDEO,
        BottomNavItem.SETTINGS,
        BottomNavItem.PLUGINS,
        BottomNavItem.STORY -> false
    }
}

internal fun resolveBottomBarBackTargetPage(visibleItems: List<BottomNavItem>): Int =
    visibleItems.indexOf(BottomNavItem.HOME).coerceAtLeast(0)

internal fun resolveAppSystemBackAction(
    isAtMainHostRoot: Boolean,
    currentBottomItem: BottomNavItem,
    rootBottomItem: BottomNavItem,
): AppSystemBackAction {
    if (!isAtMainHostRoot) {
        return AppSystemBackAction.NAVIGATE_UP
    }
    if (currentBottomItem != rootBottomItem) {
        return AppSystemBackAction.RETURN_TO_ROOT_TAB
    }
    return AppSystemBackAction.FINISH_ACTIVITY
}

internal fun shouldInterceptSystemBackForAppAction(
    action: AppSystemBackAction
): Boolean {
    return action == AppSystemBackAction.RETURN_TO_ROOT_TAB
}

internal fun resolveBottomPagerPageForRoute(
    route: String?,
    visibleItems: List<BottomNavItem>
): Int? {
    val routeBase = route?.substringBefore("?") ?: return null
    return visibleItems.indexOfFirst { item -> item.route == routeBase }
        .takeIf { it >= 0 }
}

internal fun resolveStartupBottomTabRoute(startupBottomTabId: String): String? {
    val normalized = startupBottomTabId.trim()
    if (normalized.isEmpty()) return null
    return BottomNavItem.entries.find { it.name == normalized }?.route
}

/**
 * 底栏 Pager 初始页：恢复快照的底栏路由优先；其次是外部/子窗口指定的初始目的地
 * （如头像入口的“我的”）；冷启动时使用用户配置的默认启动页，最后回退到底栏首位。
 */
internal fun resolveBottomBarInitialPage(
    recoveredBottomRoute: String?,
    windowInitialRoute: String?,
    visibleItems: List<BottomNavItem>,
    startupBottomRoute: String? = null,
): Int {
    recoveredBottomRoute?.let { recovered ->
        visibleItems.indexOfFirst { item -> item.route == recovered }.takeIf { it >= 0 }
    }?.let { return it }
    resolveBottomPagerPageForRoute(
        route = windowInitialRoute,
        visibleItems = visibleItems,
    )?.let { return it }
    return resolveBottomPagerPageForRoute(
        route = startupBottomRoute,
        visibleItems = visibleItems,
    ) ?: 0
}

/**
 * 主窗口底栏或侧栏已承载目标一级入口时，优先切换应用内 Pager，
 * 不再通过系统卡片转场（含小米旧版 103）拉起独立 NavigationCardActivity，
 * 保证与普通转场一致；若目标不在底栏可见项中，或底栏永久隐藏且未启用侧栏，
 * 仍允许走系统卡片窗口转场。
 */
internal fun shouldPreferInAppBottomPagerOverSystemCardWindow(
    targetRoute: String?,
    visibleBottomBarItems: List<BottomNavItem>,
    isChildWindow: Boolean,
    bottomBarAlwaysHidden: Boolean,
    useSideNavigation: Boolean,
): Boolean {
    if (isChildWindow) return false
    if (bottomBarAlwaysHidden && !useSideNavigation) return false
    return resolveBottomPagerPageForRoute(
        route = targetRoute,
        visibleItems = visibleBottomBarItems,
    ) != null
}

internal fun shouldAllowHomeForegroundRefreshForRoute(
    topKey: BiliPaiNavKey?,
    selectedItem: BottomNavItem,
    feedPaneVisible: Boolean,
    officialVideoChildActive: Boolean,
): Boolean = topKey == BiliPaiNavKey.MainHost && selectedItem == BottomNavItem.HOME &&
    feedPaneVisible && !officialVideoChildActive

internal fun resolveBottomPagerItemForPage(
    page: Int,
    visibleItems: List<BottomNavItem>
): BottomNavItem {
    return visibleItems.getOrNull(page) ?: BottomNavItem.HOME
}

internal fun shouldResetNavigation3BackStackForBottomPager(
    currentStack: List<BiliPaiNavKey>
): Boolean {
    // Sibling tabs switch entirely inside the pager. BiliPai only needs Nav3 here when leaving a
    // secondary destination; rebuilding an existing MainHost invalidates the
    // composable that currently owns the pager mutation.
    return currentStack.size != 1 || currentStack.singleOrNull() != BiliPaiNavKey.MainHost
}

internal fun resolveVisibleBottomBarItems(
    orderedVisibleTabIds: List<String>
): List<BottomNavItem> {
    return orderedVisibleTabIds
        .mapNotNull { id -> BottomNavItem.entries.find { it.name == id } }
        .distinct()
        .take(BOTTOM_BAR_MAX_VISIBLE_ITEMS)
        .ifEmpty { listOf(BottomNavItem.HOME) }
}

internal fun resolveActiveBottomTabRoute(
    currentKey: BiliPaiNavKey?,
    currentBottomItem: BottomNavItem
): String? {
    if (currentKey == null || currentKey == BiliPaiNavKey.MainHost) {
        return currentBottomItem.route
    }
    if (currentKey is BiliPaiNavKey.Search) {
        return ScreenRoutes.Search.route
    }
    val route = currentKey.toLegacyRoute()
    return if (route == BiliPaiNavKey.MainHost.routeBase) currentBottomItem.route else route
}

internal fun shouldShowBottomBarForNavigation(
    activeRoute: String?,
    visibleBottomBarRoutes: Set<String>,
    useSideNavigation: Boolean,
    shouldHideBottomBarOnTablet: Boolean,
    shouldDeferReveal: Boolean,
    isChildWindow: Boolean = false,
): Boolean {
    if (isChildWindow) return false
    return !activeRoute.orEmpty().startsWith("story") &&
        activeRoute in visibleBottomBarRoutes &&
        !useSideNavigation &&
        !shouldHideBottomBarOnTablet &&
        !shouldDeferReveal
}

internal fun shouldMountSidebarForNavigation(
    routeAllowsSidebar: Boolean,
    isVideoDetailDestination: Boolean
): Boolean = routeAllowsSidebar && !isVideoDetailDestination

internal fun resolveVideoCardSourceRouteForNavigation(
    currentRoute: String?,
    videoBvid: String,
    lastClickedVideoSourceKey: String?,
    visibleBottomBarRoutes: Set<String>
): String? {
    if (videoBvid.isBlank() || lastClickedVideoSourceKey.isNullOrBlank()) return null
    val routeBase = normalizeVideoCardNavigationSourceRoute(currentRoute)
    val currentRouteMatch = routeBase
        ?.takeIf { route -> lastClickedVideoSourceKey == "$route:$videoBvid" }
    if (currentRouteMatch != null) return currentRouteMatch

    // Bottom-bar tabs first (MainHost top is not the card host).
    visibleBottomBarRoutes.firstOrNull { route ->
        lastClickedVideoSourceKey == "$route:$videoBvid"
    }?.let { return it }

    // Search / Space / History / video-related / collection hosts are not bottom-bar routes.
    // Still honor the recorded card key so predictive-back sharedBounds land on the same route.
    return resolveClickedVideoSourceRoute(lastClickedVideoSourceKey, videoBvid)
}

private fun normalizeVideoCardNavigationSourceRoute(route: String?): String? {
    val normalized = route?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return if (normalized.startsWith("home?category=")) {
        ScreenRoutes.Home.route
    } else {
        normalized.substringBefore("?")
    }
}

private fun resolveClickedVideoSourceRoute(
    lastClickedVideoSourceKey: String,
    videoBvid: String
): String? {
    val expectedSuffix = ":$videoBvid"
    return lastClickedVideoSourceKey
        .takeIf { it.endsWith(expectedSuffix) }
        ?.removeSuffix(expectedSuffix)
        ?.takeIf { it.isNotBlank() }
}

internal fun resolveBottomPagerSaveableStateKey(item: BottomNavItem): String {
    return "bottom:${item.route}"
}

internal fun resolveBottomPagerLayoutKey(page: Int, visibleItems: List<BottomNavItem>): String {
    // 设置缩减底栏时，退出中的内容仍可能持有已移除的槽位。
    // 临时空槽必须有独立键，不能复用首页键造成重复。
    return visibleItems.getOrNull(page)?.let(::resolveBottomPagerSaveableStateKey)
        ?: "bottom:removed-slot:$page"
}

internal fun resolveBottomPagerNavigationDurationMillis(pageDistance: Int): Int {
    val distance = pageDistance.coerceAtLeast(2)
    return distance * 100 + 100
}

internal fun resolveBottomPagerRenderBudget(isNavigating: Boolean): BottomPagerRenderBudget {
    return BottomPagerRenderBudget(
        isTransitionRunning = isNavigating,
        forceLowBlurBudget = isNavigating,
        deferProfileImmersiveBackground = isNavigating
    )
}

internal fun shouldBypassNavigationDebounceForRoute(targetRoute: String): Boolean {
    return BottomNavItem.entries.any { item -> item.route == targetRoute }
}

internal fun canProceedWithNavigation(
    currentTimeMillis: Long,
    lastNavigationTimeMillis: Long,
    debounceWindowMillis: Long,
    bypassDebounce: Boolean
): Boolean {
    return bypassDebounce || currentTimeMillis - lastNavigationTimeMillis > debounceWindowMillis
}

internal fun shouldPreserveProfileStackForShortcut(targetRoute: String): Boolean {
    return targetRoute == ScreenRoutes.Settings.route ||
        targetRoute == ScreenRoutes.History.route ||
        targetRoute == ScreenRoutes.Favorite.route ||
        targetRoute == ScreenRoutes.LikedVideos.route ||
        targetRoute == ScreenRoutes.WatchLater.route ||
        targetRoute == ScreenRoutes.DownloadList.route ||
        targetRoute == ScreenRoutes.Inbox.route ||
        targetRoute == ScreenRoutes.Following.route ||
        targetRoute.startsWith("following/")
}
