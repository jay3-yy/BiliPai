package com.android.purebilibili.feature.dynamic

internal data class DynamicTabSpec(
    val id: String,
    val title: String,
    val logicalIndex: Int,
    @androidx.annotation.StringRes val titleRes: Int,
) {
    @androidx.compose.runtime.Composable
    fun localizedTitle(): String = androidx.compose.ui.res.stringResource(titleRes)
    fun localizedTitle(context: android.content.Context?): String = context?.getString(titleRes) ?: title
}

internal data class DynamicPagerInvalidPageKey(
    val page: Int
)

internal val allDynamicTabSpecs: List<DynamicTabSpec> = listOf(
    DynamicTabSpec(id = "all", title = "全部", logicalIndex = 0, titleRes = com.android.purebilibili.R.string.w11_tab_all),
    DynamicTabSpec(id = "video", title = "投稿", logicalIndex = 1, titleRes = com.android.purebilibili.R.string.w11_tab_video),
    DynamicTabSpec(id = "pgc", title = "番剧", logicalIndex = 2, titleRes = com.android.purebilibili.R.string.w11_bangumi),
    DynamicTabSpec(id = "article", title = "专栏", logicalIndex = 3, titleRes = com.android.purebilibili.R.string.w11_tab_article)
)

internal val defaultDynamicTabVisibleIds: Set<String> = allDynamicTabSpecs.map { it.id }.toSet()

internal fun resolveDynamicVisibleTabs(
    visibleTabIds: Set<String>,
    tabOrder: List<String> = emptyList()
): List<DynamicTabSpec> {
    val visibleTabs = allDynamicTabSpecs
        .filter { it.id in visibleTabIds }
        .sortedWith(
            compareBy(
                { spec -> tabOrder.indexOf(spec.id).takeIf { it >= 0 } ?: tabOrder.size },
                { it.logicalIndex }
            )
        )
    return if (visibleTabs.isNotEmpty()) {
        visibleTabs
    } else {
        listOf(allDynamicTabSpecs.first())
    }
}

internal fun resolveDynamicSelectedTabWithinVisibleTabs(
    selectedTab: Int,
    visibleTabs: List<DynamicTabSpec>
): Int {
    if (visibleTabs.isEmpty()) return 0
    return visibleTabs.firstOrNull { it.logicalIndex == selectedTab }?.logicalIndex
        ?: visibleTabs.first().logicalIndex
}

internal fun resolveDynamicSelectedVisibleTabIndex(
    selectedTab: Int,
    visibleTabs: List<DynamicTabSpec>
): Int {
    if (visibleTabs.isEmpty()) return 0
    val visibleIndex = visibleTabs.indexOfFirst { it.logicalIndex == selectedTab }
    return if (visibleIndex >= 0) visibleIndex else 0
}

internal fun resolveDynamicVisibleTabIdsAfterToggle(
    currentVisibleTabIds: Set<String>,
    targetTabId: String
): Set<String> {
    val normalizedCurrent = currentVisibleTabIds
        .filter { id -> allDynamicTabSpecs.any { it.id == id } }
        .toSet()
        .ifEmpty { defaultDynamicTabVisibleIds }

    return if (targetTabId in normalizedCurrent) {
        if (normalizedCurrent.size <= 1) {
            normalizedCurrent
        } else {
            normalizedCurrent - targetTabId
        }
    } else {
        normalizedCurrent + targetTabId
    }
}

internal fun shouldAllowDynamicTabVisibilityToggleOff(
    currentVisibleTabIds: Set<String>,
    targetTabId: String
): Boolean {
    return !(targetTabId in currentVisibleTabIds && currentVisibleTabIds.size <= 1)
}

internal fun resolveDynamicSettledLogicalTab(
    settledPage: Int,
    visibleTabs: List<DynamicTabSpec>
): Int? {
    return visibleTabs.getOrNull(settledPage)?.logicalIndex
}

internal fun resolveDynamicPagerTabKey(
    visibleTabs: List<DynamicTabSpec>,
    page: Int
): Any {
    return visibleTabs.getOrNull(page)?.logicalIndex ?: DynamicPagerInvalidPageKey(page)
}

internal fun resolveDynamicPagerIndicatorPosition(
    currentPage: Int,
    currentPageOffsetFraction: Float,
    pageCount: Int
): Float {
    if (pageCount <= 0) return 0f
    return (currentPage + currentPageOffsetFraction)
        .coerceIn(0f, (pageCount - 1).toFloat())
}

internal enum class DynamicTabReselectAction {
    SWITCH_TAB,
    SCROLL_TO_TOP
}

internal fun resolveDynamicTabReselectAction(
    currentVisibleIndex: Int,
    tappedVisibleIndex: Int
): DynamicTabReselectAction {
    return if (currentVisibleIndex == tappedVisibleIndex) {
        DynamicTabReselectAction.SCROLL_TO_TOP
    } else {
        DynamicTabReselectAction.SWITCH_TAB
    }
}
