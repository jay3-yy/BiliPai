package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlin.math.roundToInt

internal fun resolveTabSelectionLeadingSpacePx(itemWidthPx: Float, viewportWidthPx: Float): Int =
    ((viewportWidthPx - itemWidthPx).coerceAtLeast(0f) / 2f).roundToInt()

internal fun resolveTabSelectionScrollOffsetPx(
    focusPosition: Float,
    itemWidthPx: Float,
    viewportWidthPx: Float,
    maxScrollPx: Int,
    contentPaddingPx: Float = 0f,
): Int {
    if (!focusPosition.isFinite() || focusPosition <= 0f || itemWidthPx <= 0f || viewportWidthPx <= 0f) {
        return 0
    }
    return (contentPaddingPx + focusPosition * itemWidthPx -
        resolveTabSelectionLeadingSpacePx(itemWidthPx, viewportWidthPx))
        .roundToInt()
        .coerceIn(0, maxScrollPx.coerceAtLeast(0))
}

internal enum class TabSelectionRailScrollMode {
    /** Indicator is mid-glide: lock-step absolute scroll so the rail tracks continuously. */
    LOCK_STEP,
    /** Idle selection/geometry change: one animated center hop. */
    ANIMATE,
    /** Idle without entrance animation. */
    INSTANT,
}

internal fun resolveTabSelectionRailScrollMode(
    continuousFollow: Boolean,
    entranceAnimationEnabled: Boolean,
): TabSelectionRailScrollMode = when {
    continuousFollow -> TabSelectionRailScrollMode.LOCK_STEP
    entranceAnimationEnabled -> TabSelectionRailScrollMode.ANIMATE
    else -> TabSelectionRailScrollMode.INSTANT
}

/** Keeps a continuously moving indicator inside the visible rail during a long drag. */
internal fun resolveScrollableTabIndicatorFollowDeltaPx(
    indicatorPosition: Float,
    itemWidthPx: Float,
    viewportWidthPx: Float,
    currentScrollPx: Float,
    contentPaddingPx: Float = 0f,
    edgePaddingPx: Float = 0f,
): Float {
    if (!indicatorPosition.isFinite() || !currentScrollPx.isFinite() ||
        itemWidthPx <= 0f || viewportWidthPx <= 0f
    ) {
        return 0f
    }
    val indicatorLeftPx = contentPaddingPx + indicatorPosition * itemWidthPx - currentScrollPx
    val indicatorRightPx = indicatorLeftPx + itemWidthPx
    return when {
        indicatorLeftPx < edgePaddingPx -> indicatorLeftPx - edgePaddingPx
        indicatorRightPx > viewportWidthPx - edgePaddingPx ->
            indicatorRightPx - (viewportWidthPx - edgePaddingPx)
        else -> 0f
    }
}

/**
 * Selection and viewport changes move the rail; manual scrolling does not re-trigger it.
 *
 * [focusPosition] is the continuous rail focus (tab index + fraction). While [continuousFollow]
 * is true the rail lock-steps to that focus so it glides with the indicator; when idle it performs
 * a single center hop (animated when entrance animation is on). With [centerSelection] disabled,
 * it preserves whole-slot alignment and scrolls only far enough to expose the selected tab.
 */
@Composable
internal fun KeepScrollableTabSelectionVisible(
    scrollState: ScrollState,
    selectedIndex: Int,
    itemWidthPx: Float,
    contentPaddingPx: Float = 0f,
    focusPosition: () -> Float = { selectedIndex.toFloat() },
    continuousFollow: () -> Boolean = { false },
    centerSelection: Boolean = true,
) {
    val initialSelectionPositioned = remember(scrollState) { object { var value = false } }
    val entranceAnimationEnabled = LocalAppThemeConfig.current.uiEntranceAnimationEnabled
    val focusPositionLatest by rememberUpdatedState(focusPosition)
    val continuousFollowLatest by rememberUpdatedState(continuousFollow)
    LaunchedEffect(scrollState, itemWidthPx, contentPaddingPx, entranceAnimationEnabled, centerSelection) {
        // maxValue is unknown before the scroll container is measured. Also follow resizes
        // without restarting this effect on every animation frame or fighting a manual swipe.
        snapshotFlow {
            MeasuredTabRailFocus(
                scrollState.maxValue, scrollState.viewportSize,
                focusPositionLatest(), continuousFollowLatest(),
            )
        }
            .filter { it.maxScrollPx != Int.MAX_VALUE && it.viewportWidthPx > 0 }
            .collectLatest { (maxScrollPx, measuredViewportPx, focus, continuous) ->
                val centeredTarget = resolveTabSelectionScrollOffsetPx(
                    focus, itemWidthPx, measuredViewportPx.toFloat(), maxScrollPx, contentPaddingPx,
                )
                val target = if (centerSelection || itemWidthPx <= 0f || !focus.isFinite()) {
                    centeredTarget
                } else {
                    // Keep whole slots at both viewport edges. Read the manual scroll
                    // offset here, outside snapshotFlow, so swiping remains user-owned.
                    val visibleCount = kotlin.math.floor(
                        ((measuredViewportPx - contentPaddingPx * 2) / itemWidthPx + 0.001f).toDouble(),
                    ).toInt().coerceAtLeast(1)
                    val first = (scrollState.value / itemWidthPx).roundToInt()
                    val selected = focus.roundToInt().coerceAtLeast(0)
                    val start = when {
                        selected < first -> selected
                        selected >= first + visibleCount -> selected - visibleCount + 1
                        else -> first
                    }
                    (start * itemWidthPx).roundToInt().coerceIn(0, maxScrollPx)
                }
                when (
                    resolveTabSelectionRailScrollMode(
                        continuousFollow = continuous,
                        entranceAnimationEnabled = entranceAnimationEnabled && initialSelectionPositioned.value,
                    )
                ) {
                    TabSelectionRailScrollMode.LOCK_STEP -> {
                        if (scrollState.value != target) scrollState.scrollTo(target)
                    }
                    TabSelectionRailScrollMode.ANIMATE -> scrollState.animateScrollTo(target)
                    TabSelectionRailScrollMode.INSTANT -> scrollState.scrollTo(target)
                }
                initialSelectionPositioned.value = true
            }
    }
}

/** Resolve the actual scroll target before observing it so sub-pixel changes do not remeasure the row. */
internal fun resolveLazyTabRailTarget(
    focus: Float,
    selectedIndex: Int,
    continuous: Boolean,
    geometry: TabRailGeometry,
): LazyTabRailTarget? {
    val itemWidth = geometry.itemWidthPx
    val itemCount = geometry.itemCount
    val viewportWidth = geometry.viewportWidthPx
    if (itemWidth <= 0 || itemCount <= 0 || viewportWidth <= 0) return null

    val itemStride = itemWidth + geometry.itemSpacingPx
    val contentWidth = itemCount * itemStride - geometry.itemSpacingPx +
        geometry.beforePaddingPx + geometry.afterPaddingPx
    val maxScroll = contentWidth - viewportWidth
    if (maxScroll <= 0) return null

    val position = (if (continuous && focus.isFinite()) focus else selectedIndex.toFloat())
        .coerceIn(0f, (itemCount - 1).toFloat())
    val leadingSpace = resolveTabSelectionLeadingSpacePx(itemWidth.toFloat(), viewportWidth.toFloat())
    val baseIndex = position.toInt()
    val fractionPx = ((position - baseIndex) * itemStride).roundToInt()
    val scrollPx = (baseIndex * itemStride + fractionPx + geometry.beforePaddingPx - leadingSpace)
        .coerceIn(0, maxScroll)
    val index = (scrollPx / itemStride).coerceAtMost(itemCount - 1)
    return LazyTabRailTarget(index, scrollPx - index * itemStride)
}

@Composable
internal fun KeepLazyTabSelectionVisible(
    listState: LazyListState,
    selectedIndex: Int,
    focusPosition: (() -> Float)? = null,
    continuousFollow: (() -> Boolean)? = null,
) {
    val animate = LocalAppThemeConfig.current.uiEntranceAnimationEnabled
    val selectedIndexLatest by rememberUpdatedState(selectedIndex)
    val focusPositionLatest by rememberUpdatedState(focusPosition)
    val continuousFollowLatest by rememberUpdatedState(continuousFollow)
    LaunchedEffect(listState, animate) {
        snapshotFlow {
            val info = listState.layoutInfo
            // Observe geometry, not offsets: dragging the row must remain under user control.
            val geometry = TabRailGeometry(
                viewportWidthPx = info.viewportSize.width,
                itemWidthPx = info.visibleItemsInfo.firstOrNull()?.size ?: 0,
                beforePaddingPx = info.beforeContentPadding,
                afterPaddingPx = info.afterContentPadding,
                itemSpacingPx = info.mainAxisItemSpacing,
                itemCount = info.totalItemsCount,
            )
            val followsPager = continuousFollowLatest?.invoke() == true
            val focus = if (followsPager) focusPositionLatest?.invoke() else null
            val continuous = focus?.isFinite() == true
            val selected = selectedIndexLatest
            val target = resolveLazyTabRailTarget(focus ?: selected.toFloat(), selected, continuous, geometry)
                ?: return@snapshotFlow null
            LazyTabRailRequest(
                target = target,
                mode = resolveTabSelectionRailScrollMode(continuous, animate),
                itemStridePx = geometry.itemWidthPx + geometry.itemSpacingPx,
            )
        }.collectLatest { request ->
            val (target, mode, itemStridePx) = request ?: return@collectLatest
            val indexDelta = target.index - listState.firstVisibleItemIndex
            val offsetDelta = target.offsetPx - listState.firstVisibleItemScrollOffset
            if (indexDelta == 0 && offsetDelta == 0) return@collectLatest
            when (mode) {
                // Small deltas can update placement without forcing a new list measure.
                TabSelectionRailScrollMode.LOCK_STEP ->
                    listState.scrollBy((indexDelta * itemStridePx + offsetDelta).toFloat())
                TabSelectionRailScrollMode.ANIMATE -> listState.animateScrollToItem(target.index, target.offsetPx)
                TabSelectionRailScrollMode.INSTANT -> listState.scrollToItem(target.index, target.offsetPx)
            }
        }
    }
}

private data class LazyTabRailRequest(
    val target: LazyTabRailTarget,
    val mode: TabSelectionRailScrollMode,
    val itemStridePx: Int,
)

internal data class LazyTabRailTarget(val index: Int, val offsetPx: Int)

internal data class TabRailGeometry(
    val viewportWidthPx: Int,
    val itemWidthPx: Int,
    val beforePaddingPx: Int,
    val afterPaddingPx: Int,
    val itemSpacingPx: Int,
    val itemCount: Int,
)

private data class MeasuredTabRailFocus(
    val maxScrollPx: Int,
    val viewportWidthPx: Int,
    val position: Float,
    val continuous: Boolean,
)
