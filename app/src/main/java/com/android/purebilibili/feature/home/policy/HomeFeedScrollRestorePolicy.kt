package com.android.purebilibili.feature.home.policy

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.home.HomeCategory
import com.android.purebilibili.feature.home.PopularSubCategory

/**
 * Snapshot of the active home feed scroll so secondary routes (UP space, etc.)
 * can restore the exact viewport after return.
 */
internal data class HomeFeedScrollAnchor(
    val category: HomeCategory,
    val popularSubCategory: PopularSubCategory,
    val firstVisibleItemIndex: Int,
    val firstVisibleItemScrollOffset: Int,
    val headerOffsetPx: Float,
    val regularGrid: Boolean = true,
    val firstVisibleVideoKey: String? = null,
    val viewportWidthPx: Int = 0,
    val columns: Int = 0,
)

internal val HomeFeedScrollAnchorSaver: Saver<HomeFeedScrollAnchor?, Any> = listSaver(
    save = { anchor ->
        if (anchor == null) {
            listOf(false)
        } else {
            listOf(
                true,
                anchor.category.name,
                anchor.popularSubCategory.name,
                anchor.firstVisibleItemIndex,
                anchor.firstVisibleItemScrollOffset,
                anchor.headerOffsetPx,
                anchor.regularGrid,
                anchor.firstVisibleVideoKey.orEmpty(),
                anchor.viewportWidthPx,
                anchor.columns,
            )
        }
    },
    restore = { values ->
        if (values.isEmpty() || values[0] != true) {
            null
        } else {
            HomeFeedScrollAnchor(
                category = enumValueOf(values[1] as String),
                popularSubCategory = enumValueOf(values[2] as String),
                firstVisibleItemIndex = values[3] as Int,
                firstVisibleItemScrollOffset = values[4] as Int,
                headerOffsetPx = (values[5] as Number).toFloat(),
                // Saved anchors from the row-based feed belong to its former index space.
                regularGrid = values.getOrNull(6) as? Boolean ?: false,
                firstVisibleVideoKey = (values.getOrNull(7) as? String)?.takeIf { it.isNotBlank() },
                viewportWidthPx = values.getOrNull(8) as? Int ?: 0,
                columns = values.getOrNull(9) as? Int ?: 0,
            )
        }
    }
)

internal fun captureHomeFeedScrollAnchor(
    category: HomeCategory,
    popularSubCategory: PopularSubCategory,
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    headerOffsetPx: Float,
    regularGrid: Boolean = true,
    firstVisibleVideoKey: String? = null,
    viewportWidthPx: Int = 0,
    columns: Int = 0,
): HomeFeedScrollAnchor {
    return HomeFeedScrollAnchor(
        category = category,
        popularSubCategory = popularSubCategory,
        firstVisibleItemIndex = firstVisibleItemIndex.coerceAtLeast(0),
        firstVisibleItemScrollOffset = firstVisibleItemScrollOffset.coerceAtLeast(0),
        headerOffsetPx = headerOffsetPx,
        regularGrid = regularGrid,
        firstVisibleVideoKey = firstVisibleVideoKey,
        viewportWidthPx = viewportWidthPx,
        columns = columns,
    )
}

/** 有身份的卡片消失后保留列表自己的邻项锚点，不能拿旧索引覆盖新内容。 */
internal fun HomeFeedScrollAnchor.resolveReturnTarget(
    currentVideoIndex: Int?,
    currentRegularGrid: Boolean,
    currentViewportWidthPx: Int,
    currentColumns: Int,
): HomeFeedScrollAnchor? {
    if (firstVisibleVideoKey == null) return this
    if (currentVideoIndex == null) return null
    val sameLayout = regularGrid == currentRegularGrid && (columns == 0 || columns == currentColumns) &&
        (viewportWidthPx == 0 || currentViewportWidthPx == viewportWidthPx)
    return copy(
        regularGrid = currentRegularGrid,
        firstVisibleItemIndex = currentVideoIndex,
        firstVisibleItemScrollOffset = if (sameLayout) firstVisibleItemScrollOffset else 0,
    )
}

internal fun shouldRestoreHomeFeedScrollAnchor(
    isTopLevelActive: Boolean,
    hasSyncedPagerWithState: Boolean,
    anchor: HomeFeedScrollAnchor?
): Boolean {
    return isTopLevelActive && hasSyncedPagerWithState && anchor != null
}

internal data class HomeFeedScrollRestorePlan(
    val restoreGrid: Boolean,
    val restoreHeader: Boolean,
)

/** 顶栏和列表分别校正，避免只有顶栏漂移时重置瀑布流的各列锚点。 */
internal fun resolveHomeFeedScrollRestorePlan(
    currentIndex: Int,
    currentOffset: Int,
    currentHeaderOffsetPx: Float,
    anchor: HomeFeedScrollAnchor,
    offsetTolerancePx: Int = 1,
    headerTolerancePx: Float = 0.5f,
    currentRegularGrid: Boolean = true,
): HomeFeedScrollRestorePlan {
    return HomeFeedScrollRestorePlan(
        restoreGrid = currentRegularGrid == anchor.regularGrid && (
            currentIndex != anchor.firstVisibleItemIndex ||
                kotlin.math.abs(currentOffset - anchor.firstVisibleItemScrollOffset) > offsetTolerancePx
            ),
        restoreHeader = kotlin.math.abs(currentHeaderOffsetPx - anchor.headerOffsetPx) > headerTolerancePx,
    )
}

/**
 * Home feed should keep a stable bottom inset while the bottom bar may auto-hide
 * or briefly remount after secondary navigation. Changing contentPadding on every
 * visibility toggle reflows LazyGrid and reads as an automatic scroll jump.
 */
internal fun shouldReserveHomeBottomBarListPadding(
    useSideNavigation: Boolean,
    bottomBarVisibilityMode: SettingsManager.BottomBarVisibilityMode
): Boolean {
    if (useSideNavigation) return false
    return when (bottomBarVisibilityMode) {
        SettingsManager.BottomBarVisibilityMode.ALWAYS_HIDDEN -> false
        SettingsManager.BottomBarVisibilityMode.ALWAYS_VISIBLE,
        SettingsManager.BottomBarVisibilityMode.SCROLL_HIDE -> true
    }
}
