package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import top.yukonga.miuix.kmp.basic.ScrollBarAdapter
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import kotlin.math.abs

@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun AppLazyVerticalStaggeredGrid(
    columns: StaggeredGridCells,
    modifier: Modifier = Modifier,
    state: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    reverseLayout: Boolean = false,
    verticalItemSpacing: Dp = 0.dp,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(0.dp),
    flingBehavior: FlingBehavior = ScrollableDefaults.flingBehavior(),
    userScrollEnabled: Boolean = true,
    overscrollEffect: OverscrollEffect? = rememberOverscrollEffect(),
    content: LazyStaggeredGridScope.() -> Unit,
) {
    val parentAuxiliaryWorkAllowed = LocalListAuxiliaryWorkAllowed.current
    val listAuxiliaryWorkAllowed = remember(parentAuxiliaryWorkAllowed, state) {
        derivedStateOf { parentAuxiliaryWorkAllowed.value && !state.isScrollInProgress }
    }
    Box(modifier, propagateMinConstraints = true) {
        CompositionLocalProvider(
            LocalListAuxiliaryWorkAllowed provides listAuxiliaryWorkAllowed,
        ) {
            LazyVerticalStaggeredGrid(
                modifier = if (userScrollEnabled) {
                    Modifier.appScrollBoundaryHaptics(state, reverseLayout)
                } else Modifier,
                columns = columns, state = state, contentPadding = contentPadding,
                reverseLayout = reverseLayout, verticalItemSpacing = verticalItemSpacing,
                horizontalArrangement = horizontalArrangement, flingBehavior = flingBehavior,
                userScrollEnabled = userScrollEnabled, overscrollEffect = overscrollEffect, content = content,
            )
        }
        if (LocalAppUiStyle.current == AppUiStyle.MIUIX && userScrollEnabled && LocalScrollBarAllowed.current) {
            val density = LocalDensity.current
            val direction = LocalLayoutDirection.current
            val horizontalPadding = with(density) {
                contentPadding.calculateStartPadding(direction).roundToPx() +
                    contentPadding.calculateEndPadding(direction).roundToPx()
            }
            val columnSpacing = with(density) { horizontalArrangement.spacing.roundToPx() }
            val estimate = remember(state, columns, density, horizontalPadding, columnSpacing, verticalItemSpacing) {
                mutableStateOf<StaggeredGridScrollEstimate?>(null)
            }
            LaunchedEffect(estimate) {
                snapshotFlow {
                    val layout = state.layoutInfo
                    layout.viewportSize.takeIf { layout.visibleItemsInfo.isNotEmpty() }
                }
                    .distinctUntilChanged()
                    .collect { viewport ->
                    if (viewport == null) {
                        estimate.value = null
                    } else {
                        val width = (viewport.width - horizontalPadding).coerceAtLeast(0)
                        val lanes = with(columns) { density.calculateCrossAxisCellSizes(width, columnSpacing).size }
                        val layout = state.layoutInfo
                        val items = layout.visibleItemsInfo
                        // A spanning header or footer must not determine the typical card height.
                        val cards = if (lanes > 1) items.filter { it.size.width < width } else items
                        val sample = cards.ifEmpty { items }
                        val mean = sample.sumOf { it.size.height.toDouble() } / sample.size
                        estimate.value = StaggeredGridScrollEstimate(
                            viewport,
                            ((mean + layout.mainAxisItemSpacing) / lanes).coerceAtLeast(1.0),
                        )
                    }
                }
            }
            val adapter = remember(state, estimate, reverseLayout) {
                StaggeredGridScrollBarAdapter(state, reverseLayout) { estimate.value?.itemAdvance ?: 1.0 }
            }
            Box(Modifier.matchParentSize()) {
                AppListScrollBar(
                    state = state,
                    adapter = adapter,
                    itemCount = { state.layoutInfo.totalItemsCount },
                    viewport = { estimate.value?.viewport ?: IntSize.Zero },
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    trackPadding = contentPadding, reverseLayout = reverseLayout,
                )
            }
        }
    }
}

private data class StaggeredGridScrollEstimate(val viewport: IntSize, val itemAdvance: Double)

/**
 * Estimate distance once per viewport so cards entering the viewport cannot change the seek scale.
 * Short drags scroll by pixels and long drags can seek within the loaded items.
 */
@OptIn(ExperimentalScrollBarApi::class)
private class StaggeredGridScrollBarAdapter(
    private val state: LazyStaggeredGridState,
    private val reverseLayout: Boolean,
    private val itemAdvance: () -> Double,
) : ScrollBarAdapter {
    override val viewportSize: Double get() = state.layoutInfo.viewportSize.height.toDouble()
    override val contentSize: Double
        get() {
            if (!state.canScrollBackward && !state.canScrollForward) return viewportSize
            val layout = state.layoutInfo
            return (layout.totalItemsCount * itemAdvance() + layout.beforeContentPadding + layout.afterContentPadding)
                .coerceAtLeast(viewportSize + 1.0)
        }
    private val maxScroll: Double get() = (contentSize - viewportSize).coerceAtLeast(0.0)

    private val logicalOffset: Double
        get() {
            if (!state.canScrollBackward) return 0.0
            if (!state.canScrollForward) return maxScroll
            return (state.firstVisibleItemIndex * itemAdvance() + state.firstVisibleItemScrollOffset.toDouble())
                .coerceIn(0.0, maxScroll)
        }

    override val scrollOffset: Double get() = if (reverseLayout) maxScroll - logicalOffset else logicalOffset

    override suspend fun scrollTo(scrollOffset: Double) {
        val count = state.layoutInfo.totalItemsCount
        if (count == 0) return
        val maxOffset = maxScroll
        val target = (if (reverseLayout) maxOffset - scrollOffset else scrollOffset).coerceIn(0.0, maxOffset)
        val delta = target - logicalOffset
        when {
            target == 0.0 -> state.scrollToItem(0)
            target == maxOffset -> state.scrollToItem(count - 1)
            abs(delta) <= viewportSize -> state.scrollBy(delta.toFloat())
            else -> {
                val advance = itemAdvance().coerceAtLeast(1.0)
                val index = (target / advance).toInt().coerceIn(0, count - 1)
                val offset = (target - index * advance).toInt().coerceAtLeast(0)
                state.scrollToItem(index, offset)
            }
        }
    }
}
