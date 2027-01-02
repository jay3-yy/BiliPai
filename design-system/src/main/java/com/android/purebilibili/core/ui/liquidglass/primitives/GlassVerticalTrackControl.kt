package com.android.purebilibili.core.ui.liquidglass.primitives

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppLiquidGlassScene
import com.android.purebilibili.core.ui.BottomBarReferencePressedScale
import com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion
import com.android.purebilibili.core.ui.liquidglass.backdrop.AcquireBackdropConsumer
import com.android.purebilibili.core.ui.liquidglass.backdrop.BackdropGraphSource
import com.android.purebilibili.core.ui.liquidglass.backdrop.GlassNestingRole
import com.android.purebilibili.core.ui.liquidglass.physics.LiquidTrackHapticTracker
import com.android.purebilibili.core.ui.liquidglass.physics.SlotWidthMode
import com.android.purebilibili.core.ui.liquidglass.physics.buildSlotGeometryTable
import com.android.purebilibili.core.ui.liquidglass.physics.resolveBoundedHorizontalStretchScale
import com.android.purebilibili.core.ui.liquidglass.physics.resolvePixelSpaceDragReleaseIndex
import com.android.purebilibili.core.ui.liquidglass.policy.currentLiquidGlassDecision
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlin.math.roundToInt

/** 底栏与共享 Chrome 的内容滚动材质沉降时长（与规范一致：140ms 进入，420ms 退出）。 */
const val GLASS_FEED_SCROLL_ENTER_MILLIS = 140
const val GLASS_FEED_SCROLL_EXIT_MILLIS = 420

@Composable
fun rememberGlassFeedScrollReactionAlphaState(
    isFeedScrolling: Boolean,
    baseAlpha: Float,
    motionEnabled: Boolean,
    scrolledAlphaDelta: Float = 0.08f,
): State<Float> {
    val target = if (isFeedScrolling) {
        (baseAlpha + scrolledAlphaDelta).coerceIn(0f, 1f)
    } else {
        baseAlpha.coerceIn(0f, 1f)
    }
    if (!motionEnabled) return rememberUpdatedState(target)
    val duration = if (isFeedScrolling) GLASS_FEED_SCROLL_ENTER_MILLIS else GLASS_FEED_SCROLL_EXIT_MILLIS
    return animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = duration),
        label = "glassFeedScrollReaction",
    )
}

@Composable
fun rememberGlassFeedScrollReactionAlpha(
    isFeedScrolling: Boolean,
    baseAlpha: Float,
    motionEnabled: Boolean,
    scrolledAlphaDelta: Float = 0.08f,
): Float = rememberGlassFeedScrollReactionAlphaState(
    isFeedScrolling = isFeedScrolling,
    baseAlpha = baseAlpha,
    motionEnabled = motionEnabled,
    scrolledAlphaDelta = scrolledAlphaDelta,
).value

/**
 * 纵向液态玻璃轨道控件（供分区纵向侧栏与手机左右侧悬浮 Dock 复用）：
 * - 与横向 [GlassTrackControl] 共用同一份 [SlotGeometryTable]（仅交换主轴与交叉轴）；
 * - 使用像素空间拖拽、飞掷投影、有界拉伸、跨档单次触觉与四档 [GlassQualityTier] 降级。
 */
@Composable
fun GlassVerticalTrackControl(
    itemCount: Int,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scene: AppLiquidGlassScene = AppLiquidGlassScene.BOTTOM_DOCK,
    backdrop: Backdrop? = null,
    backdropSource: BackdropGraphSource? = null,
    shellColor: Color,
    indicatorSurfaceColor: Color,
    dockWidth: Dp = 64.dp,
    slotHeight: Dp = 56.dp,
    indicatorWidth: Dp = 52.dp,
    indicatorHeight: Dp = 48.dp,
    trackVerticalPadding: Dp = 6.dp,
    enabled: Boolean = true,
    dragSelectionEnabled: Boolean = true,
    isFeedScrolling: Boolean = false,
    scrollState: ScrollState = rememberScrollState(),
    blurRadius: Dp = 18.dp,
    itemContent: @Composable BoxScope.(index: Int, selected: Boolean) -> Unit,
) {
    if (itemCount <= 0) return

    val safeSelected = selectedIndex.coerceIn(0, itemCount - 1)
    val decision = currentLiquidGlassDecision(scene = scene)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = rememberAppHapticFeedback(AppHapticScene.NAVIGATION)
    val hapticTracker = remember { LiquidTrackHapticTracker(safeSelected) }

    val slotHeightPx = with(density) { slotHeight.toPx() }
    val trackPadPx = with(density) { trackVerticalPadding.toPx() }
    val geometry = remember(itemCount, slotHeightPx, trackPadPx) {
        buildSlotGeometryTable(
            mode = SlotWidthMode.EQUAL,
            measuredContentWidthsPx = List(itemCount) { slotHeightPx },
            preferredSlotHorizontalPaddingPx = 0f,
            compactSlotHorizontalPaddingPx = 0f,
            trackHorizontalPaddingPx = trackPadPx,
            minSlotWidthPx = slotHeightPx,
            availableWidthPx = Float.POSITIVE_INFINITY,
        )
    }

    val positionAnim = remember { Animatable(safeSelected.toFloat(), 0.001f) }
    val pressAnim = remember { Animatable(0f, 0.001f) }
    var isDragging by remember { mutableStateOf(false) }
    val dragVelocityAnim = remember(scope) { com.android.purebilibili.core.ui.animation.LiquidIndicatorVelocity(scope) }

    val latestSelected by rememberUpdatedState(safeSelected)
    val latestOnSelected by rememberUpdatedState(onSelected)
    val latestGeometry by rememberUpdatedState(geometry)

    LaunchedEffect(safeSelected, decision.motionEnabled) {
        if (!isDragging) {
            if (decision.motionEnabled) {
                positionAnim.animateTo(safeSelected.toFloat(), LiquidIndicatorMotion.positionSpec())
            } else {
                positionAnim.snapTo(safeSelected.toFloat())
            }
        }
    }

    AcquireBackdropConsumer(source = backdropSource, active = backdrop == null || backdrop === backdropSource?.backdrop)
    val resolvedBackdrop = backdrop ?: backdropSource?.backdrop
    val reactedShellAlphaState = rememberGlassFeedScrollReactionAlphaState(
        isFeedScrolling = isFeedScrolling,
        baseAlpha = shellColor.alpha,
        motionEnabled = decision.motionEnabled,
    )
    val shellColorProvider = remember(shellColor, reactedShellAlphaState) {
        { shellColor.copy(alpha = reactedShellAlphaState.value) }
    }
    val totalHeightDp = with(density) { geometry.totalTrackWidthPx.toDp() }
    val dockShape = GlassCapsuleShape
    val indicatorWidthPx = with(density) { indicatorWidth.toPx() }
    val indicatorHeightPx = with(density) { indicatorHeight.toPx() }
    val dockWidthPx = with(density) { dockWidth.toPx() }
    val maxBloomPx = with(density) { 14.dp.toPx() }
    val refVelocityPx = with(density) { 1200.dp.toPx() }

    val dragModifier = if (!dragSelectionEnabled || !enabled || itemCount <= 1) {
        Modifier
    } else {
        Modifier.pointerInput(decision.motionEnabled) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val velocityTracker = VelocityTracker()
                var startedDrag = false
                var completed = false
                try {
                    val dragChange = awaitVerticalTouchSlopOrCancellation(down.id) { change, over ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        startedDrag = true
                        isDragging = true
                        hapticTracker.begin(latestSelected)
                        if (decision.motionEnabled) {
                            scope.launch { pressAnim.animateTo(1f, LiquidIndicatorMotion.pressSpec()) }
                        }
                        val currentCenter = latestGeometry.indicatorRectAt(positionAnim.value).centerPx
                        val nextPos = latestGeometry.pxToPosition(currentCenter + over)
                            .coerceIn(-0.18f, latestGeometry.lastIndex + 0.18f)
                        scope.launch { positionAnim.snapTo(nextPos) }
                    }
                    if (dragChange != null) {
                        completed = verticalDrag(dragChange.id) { change ->
                            val dy = change.position.y - change.previousPosition.y
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val currentCenter = latestGeometry.indicatorRectAt(positionAnim.value).centerPx
                            val nextPos = latestGeometry.pxToPosition(currentCenter + dy)
                                .coerceIn(-0.18f, latestGeometry.lastIndex + 0.18f)
                            dragVelocityAnim.updateTarget(velocityTracker.calculateVelocity().y)
                            scope.launch { positionAnim.snapTo(nextPos) }
                            val candidate = nextPos.roundToInt().coerceIn(0, latestGeometry.lastIndex)
                            if (hapticTracker.onPositionChanged(candidate, latestGeometry.count)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                } finally {
                    if (startedDrag) {
                        val finalVel = if (completed) velocityTracker.calculateVelocity().y else 0f
                        isDragging = false
                        dragVelocityAnim.updateTarget(0f)
                        hapticTracker.end()
                        val targetIndex = resolvePixelSpaceDragReleaseIndex(
                            currentPosition = positionAnim.value,
                            velocityPxPerSecond = finalVel,
                            geometry = latestGeometry,
                        )
                        scope.launch {
                            if (decision.motionEnabled) {
                                launch { pressAnim.animateTo(0f, LiquidIndicatorMotion.pressSpec()) }
                                positionAnim.animateTo(targetIndex.toFloat(), LiquidIndicatorMotion.positionSpec())
                            } else {
                                pressAnim.snapTo(0f)
                                positionAnim.snapTo(targetIndex.toFloat())
                            }
                        }
                        if (targetIndex != latestSelected) {
                            latestOnSelected(targetIndex)
                        }
                    }
                }
            }
        }
    }

    GlassSurface(
        modifier = modifier.width(dockWidth),
        backdrop = resolvedBackdrop,
        shape = dockShape,
        containerColor = shellColor,
        containerColorProvider = shellColorProvider,
        blurRadius = blurRadius,
        nestingRole = GlassNestingRole.SHELL,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(dockShape)
                .verticalScroll(scrollState, enabled = !isDragging)
                .then(dragModifier),
        ) {
            Box(
                modifier = Modifier
                    .width(dockWidth)
                    .height(totalHeightDp),
            ) {
                // 纵向单一胶囊指示器：静止为柔和胶囊底色，拖拽/过渡时激活 1x 裁切透镜与细描边。
                val edgeInsetPx = with(density) { 2.dp.toPx() }
                val resolveVerticalBounds: () -> Rect = remember(
                    geometry, dockWidthPx, indicatorWidthPx, indicatorHeightPx, decision.motionEnabled, maxBloomPx, refVelocityPx, edgeInsetPx,
                ) {
                    {
                        val span = geometry.indicatorRectAt(positionAnim.value)
                        val press = if (decision.motionEnabled) pressAnim.value.coerceIn(0f, 1f) else 0f
                        val baseScale = 1f + (minOf(BottomBarReferencePressedScale, 1.15f) - 1f) * press
                        val stretchY = if (decision.motionEnabled && press > 0.01f) {
                            resolveBoundedHorizontalStretchScale(
                                capsuleWidthPx = indicatorHeightPx,
                                baseScaleX = baseScale,
                                velocityPxPerSecond = dragVelocityAnim.value,
                                referenceVelocityPxPerSecond = refVelocityPx,
                                maxAdditionalBloomPx = maxBloomPx,
                            )
                        } else baseScale
                        val drawH = (indicatorHeightPx * stretchY).coerceAtMost(
                            (geometry.totalTrackWidthPx - edgeInsetPx * 2f).coerceAtLeast(indicatorHeightPx),
                        )
                        val stretchRatio = (stretchY / baseScale.coerceAtLeast(1f)).coerceAtLeast(1f)
                        val drawW = (indicatorWidthPx * baseScale / kotlin.math.sqrt(stretchRatio)).coerceAtMost(
                            (dockWidthPx - edgeInsetPx * 2f).coerceAtLeast(indicatorWidthPx),
                        )
                        val left = (dockWidthPx - drawW) * 0.5f
                        val minTop = edgeInsetPx
                        val maxTop = (geometry.totalTrackWidthPx - edgeInsetPx - drawH).coerceAtLeast(minTop)
                        val top = (span.centerPx - drawH * 0.5f).coerceIn(minTop, maxTop)
                        Rect(left, top, left + drawW, top + drawH)
                    }
                }
                val opticalActive = rememberTrackLensActive(
                    motionEnabled = decision.motionEnabled && resolvedBackdrop != null,
                    position = { positionAnim.value },
                    press = { pressAnim.value },
                    interacting = { isDragging },
                )
                GlassTrackLens(
                    modifier = Modifier.width(dockWidth).height(totalHeightDp),
                    backdrop = resolvedBackdrop.takeIf { opticalActive },
                    indicatorSurfaceColor = indicatorSurfaceColor,
                    bounds = resolveVerticalBounds,
                    position = { positionAnim.value },
                    press = { pressAnim.value },
                    vertical = true,
                )

                // 纵向槽位内容层
                Layout(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    content = {
                        for (index in 0 until itemCount) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = index == safeSelected,
                                        enabled = enabled,
                                        role = Role.Tab,
                                        onClick = {
                                            if (enabled && index != latestSelected) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                latestOnSelected(index)
                                            }
                                        },
                                    )
                                    .semantics { selected = index == safeSelected },
                                contentAlignment = Alignment.Center,
                            ) {
                                itemContent(index, index == safeSelected)
                            }
                        }
                    },
                ) { measurables, constraints ->
                    val width = constraints.maxWidth.coerceAtLeast(0)
                    val totalHeight = geometry.totalTrackWidthPx.roundToInt().coerceAtLeast(0)
                    val placeables = measurables.mapIndexed { i, measurable ->
                        val h = geometry.slotSpan(i).widthPx.roundToInt().coerceAtLeast(0)
                        measurable.measure(Constraints.fixed(width, h))
                    }
                    layout(width, totalHeight) {
                        placeables.forEachIndexed { i, placeable ->
                            placeable.placeRelative(0, geometry.slotSpan(i).leftPx.roundToInt())
                        }
                    }
                }
            }
        }
    }
}
