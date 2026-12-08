// 文件路径: feature/video/ui/overlay/ViewPointSegmentBar.kt
package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.List
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.data.model.response.ViewPoint

/**
 * 按章节显示名称及已播放填充，点击章节跳到起点。
 * - 章节较少时按时长比例铺满（短章节保底最小可读宽度）；
 * - 章节过多/过密时自动切换为横向可滚动胶囊条，并自动居中跟随当前播放章节，尾部固定快捷打开全部章节入口；
 * - 横屏支持尾部一键切换顶部/底部位置；
 * - 进度填充在绘制阶段读取，不创建独立动画任务也不触发逐帧重组。
 */
@Composable
fun ViewPointSegmentBar(
    viewPoints: List<ViewPoint>,
    durationMs: Long,
    currentPositionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    positionProvider: (() -> Long)? = null,
    onChapterListClick: (() -> Unit)? = null,
    isPlacedAtTop: Boolean = false,
    onTogglePosition: (() -> Unit)? = null,
) {
    val selectionHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestOnChapterListClick by rememberUpdatedState(onChapterListClick)
    val latestOnTogglePosition by rememberUpdatedState(onTogglePosition)
    val latestPosition = rememberUpdatedState(currentPositionMs)
    val latestPositionProvider = rememberUpdatedState(positionProvider)
    val displayedPosition = remember {
        { latestPositionProvider.value?.invoke() ?: latestPosition.value }
    }
    val segments = remember(viewPoints, durationMs) {
        normalizeViewPointSegments(viewPoints, durationMs)
    }
    if (segments.isEmpty() || durationMs <= 0L) return

    val activeIndex by remember(segments) {
        derivedStateOf { findViewPointSegmentIndexAt(segments, displayedPosition()) }
    }
    val accentColor = AppContentColors.accent()
    val density = LocalDensity.current
    val minChipWidthPx = with(density) { ViewPointSegmentBarMinChipWidth.toPx() }
    val maxChipWidthPx = with(density) { ViewPointSegmentBarScrollableMaxChipWidth.toPx() }
    val charWidthPx = with(density) { 11.sp.toPx() }
    val chipHorizontalPaddingPx = with(density) { 12.dp.toPx() }
    val proportionalSpacingPx = with(density) { ViewPointSegmentBarProportionalSpacing.toPx() }
    val viewConfiguration = LocalViewConfiguration.current
    val chapterViewConfiguration = remember(viewConfiguration) {
        object : ViewConfiguration by viewConfiguration {
            // The adjacent chapter and the underlying scrub track must retain their own hit bounds.
            override val minimumTouchTargetSize = DpSize.Zero
        }
    }
    val scrollableListState = rememberLazyListState()

    val onSegmentClick = remember(segments, selectionHaptic) {
        { segment: NormalizedViewPointSegment ->
            if (findViewPointSegmentAt(segments, displayedPosition()) != segment) {
                selectionHaptic(HapticType.LIGHT)
            }
            latestOnSeek(segment.seekStartMs)
        }
    }

    SubcomposeLayout(
        modifier = modifier
            .fillMaxWidth()
            .height(ViewPointSegmentBarDefaultHeight),
    ) { constraints ->
        val barWidthPx = constraints.maxWidth.toFloat()
        val layoutMode = resolveViewPointSegmentBarLayoutMode(
            segments = segments,
            durationMs = durationMs,
            barWidthPx = barWidthPx,
            minChipWidthPx = minChipWidthPx,
            spacingPx = proportionalSpacingPx,
            charWidthPx = charWidthPx,
            horizontalPaddingPx = chipHorizontalPaddingPx,
            maxChipWidthPx = maxChipWidthPx,
        )
        @Suppress("ComposableLambdaInMeasurePolicy")
        val placeable = subcompose(layoutMode) {
            CompositionLocalProvider(LocalViewConfiguration provides chapterViewConfiguration) {
                when (layoutMode) {
                    ViewPointSegmentBarLayoutMode.PROPORTIONAL -> {
                        val effectiveWidthPx =
                            (barWidthPx - proportionalSpacingPx * (segments.size - 1)).coerceAtLeast(0f)
                        ProportionalViewPointRow(
                            segments = segments,
                            durationMs = durationMs,
                            effectiveWidthPx = effectiveWidthPx,
                            minChipWidthPx = minChipWidthPx,
                            activeIndex = activeIndex,
                            accentColor = accentColor,
                            displayedPosition = displayedPosition,
                            interactive = interactive,
                            onSegmentClick = onSegmentClick,
                        )
                    }
                    ViewPointSegmentBarLayoutMode.SCROLLABLE -> {
                        ScrollableViewPointRow(
                            segments = segments,
                            activeIndex = activeIndex,
                            accentColor = accentColor,
                            displayedPosition = displayedPosition,
                            interactive = interactive,
                            listState = scrollableListState,
                            onSegmentClick = onSegmentClick,
                            onChapterListClick = if (interactive && latestOnChapterListClick != null) {
                                {
                                    selectionHaptic(HapticType.LIGHT)
                                    latestOnChapterListClick?.invoke()
                                }
                            } else null,
                        )
                    }
                }
            }
        }.first().measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }
}

@Composable
private fun ProportionalViewPointRow(
    segments: List<NormalizedViewPointSegment>,
    durationMs: Long,
    effectiveWidthPx: Float,
    minChipWidthPx: Float,
    activeIndex: Int,
    accentColor: Color,
    displayedPosition: () -> Long,
    interactive: Boolean,
    onSegmentClick: (NormalizedViewPointSegment) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(ViewPointSegmentBarProportionalSpacing),
    ) {
        var cursorMs = 0L
        segments.forEachIndexed { index, segment ->
            if (segment.fromMs > cursorMs) {
                // 章节之间的空隙保持透明占位
                Box(
                    modifier = Modifier
                        .weight((segment.fromMs - cursorMs).toFloat() / durationMs)
                        .fillMaxHeight()
                )
            }
            val isActive = index == activeIndex
            val chipFraction = (segment.toMs - segment.fromMs).toFloat() / durationMs
            val chipSizingModifier = if (
                effectiveWidthPx > 0f && chipFraction * effectiveWidthPx < minChipWidthPx
            ) {
                Modifier.width(ViewPointSegmentBarMinChipWidth)
            } else {
                Modifier.weight(chipFraction)
            }
            ViewPointSegmentChip(
                segment = segment,
                isActive = isActive,
                accentColor = accentColor,
                displayedPosition = displayedPosition,
                interactive = interactive,
                onClick = { onSegmentClick(segment) },
                modifier = chipSizingModifier.fillMaxHeight(),
            )
            cursorMs = segment.toMs
        }
    }
}

@Composable
private fun ScrollableViewPointRow(
    segments: List<NormalizedViewPointSegment>,
    activeIndex: Int,
    accentColor: Color,
    displayedPosition: () -> Long,
    interactive: Boolean,
    listState: LazyListState,
    onSegmentClick: (NormalizedViewPointSegment) -> Unit,
    onChapterListClick: (() -> Unit)? = null,
) {
    val density = LocalDensity.current
    val fallbackItemWidthPx = remember(density) { with(density) { 96.dp.roundToPx() } }
    LaunchedEffect(activeIndex, segments) {
        if (activeIndex !in segments.indices) return@LaunchedEffect
        // 等待视口完成首次测量，避免首次展开时 viewportWidth == 0 导致无法居中滚动。
        val viewportWidth = snapshotFlow { listState.layoutInfo.viewportSize.width }
            .first { it > 0 }
        if (listState.isScrollInProgress) {
            snapshotFlow { !listState.isScrollInProgress }.first { it }
        }
        val visibleItem = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeIndex }
        val itemWidth = visibleItem?.size ?: fallbackItemWidthPx
        val targetOffset = -((viewportWidth - itemWidth) / 2).coerceAtLeast(0)
        listState.animateScrollToItem(index = activeIndex, scrollOffset = targetOffset)
    }

    val canScrollBackward by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val canScrollForward by remember(listState) { derivedStateOf { listState.canScrollForward } }

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LazyRow(
            state = listState,
            userScrollEnabled = interactive,
            horizontalArrangement = Arrangement.spacedBy(ViewPointSegmentBarScrollableSpacing),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fadeWidthPx = 18.dp.toPx().coerceAtMost(size.width * 0.25f)
                    if (canScrollBackward && fadeWidthPx > 0f) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, Color.Black),
                                startX = 0f,
                                endX = fadeWidthPx,
                            ),
                            topLeft = Offset.Zero,
                            size = Size(fadeWidthPx, size.height),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                    if (canScrollForward && fadeWidthPx > 0f) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Black, Color.Transparent),
                                startX = size.width - fadeWidthPx,
                                endX = size.width,
                            ),
                            topLeft = Offset(size.width - fadeWidthPx, 0f),
                            size = Size(fadeWidthPx, size.height),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
        ) {
            itemsIndexed(
                items = segments,
                key = { index, segment -> "${segment.fromMs}_${segment.toMs}_$index" },
                contentType = { _, _ -> "viewpoint_chip" },
            ) { index, segment ->
                ViewPointSegmentChip(
                    segment = segment,
                    isActive = index == activeIndex,
                    accentColor = accentColor,
                    displayedPosition = displayedPosition,
                    interactive = interactive,
                    onClick = { onSegmentClick(segment) },
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(
                            min = ViewPointSegmentBarScrollableMinChipWidth,
                            max = ViewPointSegmentBarScrollableMaxChipWidth,
                        ),
                )
            }
        }
        if (onChapterListClick != null) {
            Spacer(modifier = Modifier.width(5.dp))
            ViewPointUtilityPill(
                onClick = onChapterListClick,
                modifier = Modifier.fillMaxHeight(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.List,
                        contentDescription = stringResource(R.string.w9v_view_full_chapters),
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(12.dp),
                    )
                    AppText(
                        text = stringResource(R.string.pb_chapter_bar_all),
                        color = Color.White.copy(alpha = 0.94f),
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewPointUtilityPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val pillShape = remember { RoundedCornerShape(6.dp) }
    val backingColor = Color.Black.copy(alpha = 0.48f)
    val tintColor = Color.White.copy(alpha = 0.14f)
    val borderColor = Color.White.copy(alpha = 0.24f)
    Box(
        modifier = modifier
            .clip(pillShape)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .drawBehind {
                val cornerRadiusPx = 6.dp.toPx()
                drawRect(backingColor)
                drawRect(tintColor)
                val strokeWidthPx = 0.6.dp.toPx()
                val inset = strokeWidthPx / 2f
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(inset, inset),
                    size = Size(
                        (size.width - strokeWidthPx).coerceAtLeast(0f),
                        (size.height - strokeWidthPx).coerceAtLeast(0f),
                    ),
                    cornerRadius = CornerRadius((cornerRadiusPx - inset).coerceAtLeast(0f)),
                    style = Stroke(width = strokeWidthPx),
                )
            }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun ViewPointSegmentChip(
    segment: NormalizedViewPointSegment,
    isActive: Boolean,
    accentColor: Color,
    displayedPosition: () -> Long,
    interactive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chipShape = remember { RoundedCornerShape(6.dp) }
    val backingColor = Color.Black.copy(alpha = if (isActive) 0.48f else 0.42f)
    val unplayedTint = Color.White.copy(alpha = 0.10f)
    val activeFillColor = accentColor.copy(alpha = 0.72f)
    val completedFillColor = accentColor.copy(alpha = 0.40f)
    val borderColor = Color.White.copy(alpha = if (isActive) 0.48f else 0.16f)
    val textColor = Color.White.copy(alpha = if (isActive) 1f else 0.86f)

    Box(
        modifier = modifier
            .clip(chipShape)
            .then(
                if (interactive) {
                    Modifier.clickable(
                        interactionSource = null,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .drawBehind {
                val cornerRadiusPx = 6.dp.toPx()
                drawRect(backingColor)
                drawRect(unplayedTint)
                val fill = viewPointSegmentFillFraction(segment, displayedPosition())
                if (fill > 0f) {
                    val fillColor = if (isActive) activeFillColor else completedFillColor
                    drawRect(fillColor, size = Size(size.width * fill, size.height))
                }
                val strokeWidthPx = (if (isActive) 0.8.dp else 0.5.dp).toPx()
                val inset = strokeWidthPx / 2f
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(inset, inset),
                    size = Size(
                        (size.width - strokeWidthPx).coerceAtLeast(0f),
                        (size.height - strokeWidthPx).coerceAtLeast(0f),
                    ),
                    cornerRadius = CornerRadius((cornerRadiusPx - inset).coerceAtLeast(0f)),
                    style = Stroke(width = strokeWidthPx),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = segment.content,
            color = textColor,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}
