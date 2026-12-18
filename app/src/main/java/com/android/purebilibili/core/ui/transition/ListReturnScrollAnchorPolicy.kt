package com.android.purebilibili.core.ui.transition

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
)

internal const val LIST_RETURN_SCROLL_OFFSET_DRIFT_TOLERANCE_PX = 24

internal fun captureListReturnScrollAnchor(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    accountGeneration: Long,
    scrollOwnerIdentity: Any,
): ListReturnScrollAnchor? {
    if (firstVisibleItemIndex < 0 || firstVisibleItemScrollOffset < 0) return null
    if (firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0) return null
    return ListReturnScrollAnchor(
        firstVisibleItemIndex = firstVisibleItemIndex,
        firstVisibleItemScrollOffset = firstVisibleItemScrollOffset,
        accountGeneration = accountGeneration,
        scrollOwnerIdentity = scrollOwnerIdentity,
    )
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
                        gridState.scrollToItem(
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
