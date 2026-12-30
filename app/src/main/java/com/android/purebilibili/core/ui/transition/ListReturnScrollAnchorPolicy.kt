package com.android.purebilibili.core.ui.transition

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.yield
import kotlin.math.abs
import top.yukonga.miuix.kmp.nav.core.LocalNavEntryContentVisible

/**
 * 列表页离开前冻结的滚动锚点，用于二级详情页（如 VideoDetail）一镜到底返回后
 * 抵消底栏/padding 重测或轻微刷新引起的视口漂移，保住源卡片锚点可用性。
 */
internal data class ListReturnScrollAnchor(
    val firstVisibleItemIndex: Int,
    val firstVisibleItemScrollOffset: Int,
    val accountGeneration: Long,
    val scrollOwnerIdentity: Any,
    val anchorItemKey: Any? = null,
    val anchorItemViewportY: Int? = null,
)

internal const val LIST_RETURN_SCROLL_OFFSET_DRIFT_TOLERANCE_PX = 24

internal data class VisibleReturnAnchorItem(
    val index: Int,
    val key: Any?,
    val viewportY: Int,
)

internal fun captureListReturnScrollAnchor(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    accountGeneration: Long,
    scrollOwnerIdentity: Any,
    anchorItemKey: Any? = null,
    anchorItemViewportY: Int? = null,
): ListReturnScrollAnchor? {
    if (firstVisibleItemIndex < 0 || firstVisibleItemScrollOffset < 0) return null
    if (firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0) return null
    return ListReturnScrollAnchor(
        firstVisibleItemIndex = firstVisibleItemIndex,
        firstVisibleItemScrollOffset = firstVisibleItemScrollOffset,
        accountGeneration = accountGeneration,
        scrollOwnerIdentity = scrollOwnerIdentity,
        anchorItemKey = anchorItemKey,
        anchorItemViewportY = anchorItemViewportY,
    )
}

/**
 * 瀑布流返回时优先按可见锚点项的视口纵坐标增量校准，避免调用
 * [LazyStaggeredGridState.scrollToItem] 触发 `laneInfo.reset()` 把原本在右列的卡片重排到左列。
 * 返回 null 表示锚点项已滚出当前可见区，需要回退到 `scrollToItem`。
 */
internal fun resolveStaggeredGridReturnScrollDeltaPx(
    anchor: ListReturnScrollAnchor,
    visibleItems: List<VisibleReturnAnchorItem>,
    tolerancePx: Int = LIST_RETURN_SCROLL_OFFSET_DRIFT_TOLERANCE_PX,
): Int? {
    val savedY = anchor.anchorItemViewportY ?: return null
    val current = anchor.anchorItemKey?.let { key ->
        visibleItems.firstOrNull { it.key == key }
    } ?: visibleItems.firstOrNull { it.index == anchor.firstVisibleItemIndex }
        ?: return null
    val delta = current.viewportY - savedY
    return if (abs(delta) > tolerancePx) delta else 0
}

internal fun shouldRestoreListReturnScrollAnchor(
    anchor: ListReturnScrollAnchor?,
    currentIndex: Int,
    currentOffset: Int,
    totalItemsCount: Int,
    isScrollInProgress: Boolean,
    currentAccountGeneration: Long,
    currentScrollOwnerIdentity: Any,
): Boolean {
    if (anchor == null) return false
    if (isScrollInProgress) return false
    if (anchor.accountGeneration != currentAccountGeneration) return false
    if (anchor.scrollOwnerIdentity !== currentScrollOwnerIdentity) return false
    if (anchor.firstVisibleItemIndex !in 0 until totalItemsCount) return false
    if (anchor.firstVisibleItemIndex != currentIndex) return true
    return abs(anchor.firstVisibleItemScrollOffset - currentOffset) > LIST_RETURN_SCROLL_OFFSET_DRIFT_TOLERANCE_PX
}

@Composable
internal fun StaggeredGridReturnScrollAnchorEffect(
    isActive: Boolean,
    sessionGeneration: Long,
    gridStateProvider: () -> LazyStaggeredGridState?,
) {
    // 独立导航页的 isActive 可始终为 true，仍需观察详情遮挡和返回露出。
    val exposed = isActive && LocalNavEntryContentVisible.current
    val latestProvider by rememberUpdatedState(gridStateProvider)
    var frozenAnchor by remember(sessionGeneration) { mutableStateOf<ListReturnScrollAnchor?>(null) }
    var wasActive by remember(sessionGeneration) { mutableStateOf(exposed) }
    LaunchedEffect(exposed, sessionGeneration) {
        val previouslyExposed = wasActive
        wasActive = exposed
        if (previouslyExposed && !exposed) {
            val gridState = latestProvider()
            frozenAnchor = gridState?.let {
                val anchorIndex = it.firstVisibleItemIndex
                val anchorInfo = it.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                    item.index == anchorIndex
                }
                captureListReturnScrollAnchor(
                    firstVisibleItemIndex = anchorIndex,
                    firstVisibleItemScrollOffset = it.firstVisibleItemScrollOffset,
                    accountGeneration = sessionGeneration,
                    scrollOwnerIdentity = it,
                    anchorItemKey = anchorInfo?.key,
                    anchorItemViewportY = anchorInfo?.offset?.y,
                )
            }
        } else if (!previouslyExposed && exposed) {
            val anchor = frozenAnchor
            if (anchor != null) {
                yield()
                if (frozenAnchor === anchor) {
                    val gridState = latestProvider()
                    if (gridState != null && shouldRestoreListReturnScrollAnchor(
                            anchor = anchor,
                            currentIndex = gridState.firstVisibleItemIndex,
                            currentOffset = gridState.firstVisibleItemScrollOffset,
                            totalItemsCount = gridState.layoutInfo.totalItemsCount,
                            isScrollInProgress = gridState.isScrollInProgress,
                            currentAccountGeneration = sessionGeneration,
                            currentScrollOwnerIdentity = gridState,
                        )
                    ) {
                        val visibleDelta = resolveStaggeredGridReturnScrollDeltaPx(
                            anchor = anchor,
                            visibleItems = gridState.layoutInfo.visibleItemsInfo.map { item ->
                                VisibleReturnAnchorItem(
                                    index = item.index,
                                    key = item.key,
                                    viewportY = item.offset.y,
                                )
                            },
                        )
                        if (visibleDelta != null) {
                            if (visibleDelta != 0) {
                                gridState.scrollBy(visibleDelta.toFloat())
                            }
                        } else {
                            gridState.scrollToItem(
                                anchor.firstVisibleItemIndex,
                                anchor.firstVisibleItemScrollOffset,
                            )
                        }
                    }
                    frozenAnchor = null
                }
            }
        }
    }
}

@Composable
internal fun LazyListReturnScrollAnchorEffect(
    isActive: Boolean,
    sessionGeneration: Long,
    listStateProvider: () -> LazyListState?,
) {
    // 独立导航页的 isActive 可始终为 true，仍需观察详情遮挡和返回露出。
    val exposed = isActive && LocalNavEntryContentVisible.current
    val latestProvider by rememberUpdatedState(listStateProvider)
    var frozenAnchor by remember(sessionGeneration) { mutableStateOf<ListReturnScrollAnchor?>(null) }
    var wasActive by remember(sessionGeneration) { mutableStateOf(exposed) }
    LaunchedEffect(exposed, sessionGeneration) {
        val previouslyExposed = wasActive
        wasActive = exposed
        if (previouslyExposed && !exposed) {
            val listState = latestProvider()
            frozenAnchor = listState?.let {
                captureListReturnScrollAnchor(
                    firstVisibleItemIndex = it.firstVisibleItemIndex,
                    firstVisibleItemScrollOffset = it.firstVisibleItemScrollOffset,
                    accountGeneration = sessionGeneration,
                    scrollOwnerIdentity = it,
                )
            }
        } else if (!previouslyExposed && exposed) {
            val anchor = frozenAnchor
            if (anchor != null) {
                yield()
                if (frozenAnchor === anchor) {
                    val listState = latestProvider()
                    if (listState != null && shouldRestoreListReturnScrollAnchor(
                            anchor = anchor,
                            currentIndex = listState.firstVisibleItemIndex,
                            currentOffset = listState.firstVisibleItemScrollOffset,
                            totalItemsCount = listState.layoutInfo.totalItemsCount,
                            isScrollInProgress = listState.isScrollInProgress,
                            currentAccountGeneration = sessionGeneration,
                            currentScrollOwnerIdentity = listState,
                        )
                    ) {
                        listState.scrollToItem(
                            anchor.firstVisibleItemIndex,
                            anchor.firstVisibleItemScrollOffset,
                        )
                    }
                    frozenAnchor = null
                }
            }
        }
    }
}
