package com.android.purebilibili.core.ui.liquidglass.primitives

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppLiquidGlassScene
import com.android.purebilibili.core.ui.BottomBarReferencePressedScale
import com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.LocalFoldableChromeBackdropPaused
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.liquidglass.backdrop.AcquireBackdropConsumer
import com.android.purebilibili.core.ui.liquidglass.backdrop.BackdropGraphSource
import com.android.purebilibili.core.ui.liquidglass.backdrop.GlassNestingRole
import com.android.purebilibili.core.ui.liquidglass.backdrop.ProvideGlassNestingBoundary
import com.android.purebilibili.core.ui.liquidglass.optical.UnifiedGlassLensSpec
import com.android.purebilibili.core.ui.liquidglass.optical.unifiedGlassLens
import com.android.purebilibili.core.ui.liquidglass.physics.LiquidTrackHapticTracker
import com.android.purebilibili.core.ui.liquidglass.physics.SlotGeometryTable
import com.android.purebilibili.core.ui.liquidglass.physics.SlotWidthBasis
import com.android.purebilibili.core.ui.liquidglass.physics.SlotWidthMode
import com.android.purebilibili.core.ui.liquidglass.physics.buildSlotGeometryTable
import com.android.purebilibili.core.ui.liquidglass.physics.resolveBoundedHorizontalStretchScale
import com.android.purebilibili.core.ui.liquidglass.physics.resolveEdgeAutoScrollFraction
import com.android.purebilibili.core.ui.liquidglass.physics.resolvePixelSpaceDragReleaseIndex
import com.android.purebilibili.core.ui.liquidglass.physics.resolveSlotMeasurementLabels
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.policy.currentLiquidGlassDecision
import com.android.purebilibili.core.ui.liquidglass.policy.resolveGlassSlotWidthMode
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.core.ui.resolveMatchedLiquidIndicatorGeometry
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.material.EdgeStrokes
import com.android.purebilibili.core.ui.liquidglass.optical.drawGlassEdgeStroke
import kotlin.math.abs
import kotlin.math.roundToInt

private const val GLASS_TRACK_MIN_ASPECT_RATIO = 1.45f
private const val GLASS_TRACK_COMPACT_PADDING_DP = 8f

/**
 * 统一液态玻璃轨道控件原语（支持「真实变宽槽位」与「等宽槽位」）：
 * - 开启「动态长度」且为纯文字标签时，使用 [SlotGeometryTable] 真实变宽槽位，彻底消除首尾裁壳与负偏移补丁；
 * - 壳层宽度与滚动视口恒定，滑动变宽指示器通过固定包络 + GPU AGSL Uniform 绘制，全程 0 次重测重排；
 * - 双层文字透明度按槽位像素重叠比例 [SlotGeometryTable.overlapCoverage] 过渡，消除长短相邻标签重影；
 * - 拖拽期边缘自动滚动由轨道控制器独占，与选中态跟随滚动零冲突。
 */
@Composable
fun GlassTrackControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    measurementBasis: SlotWidthBasis = SlotWidthBasis.ExactLabel,
    scene: AppLiquidGlassScene = AppLiquidGlassScene.OTHER_COMPONENTS,
    backdrop: Backdrop? = null,
    backdropSource: BackdropGraphSource? = null,
    shellColor: Color,
    shellColorProvider: (() -> Color)? = null,
    indicatorSurfaceColor: Color,
    selectedTextColor: Color,
    unselectedTextColor: Color,
    height: Dp = 44.dp,
    indicatorHeight: Dp = Dp.Unspecified,
    labelFontSize: TextUnit = TextUnit.Unspecified,
    preferredSlotHorizontalPadding: Dp = 16.dp,
    trackHorizontalPadding: Dp = 4.dp,
    minSlotWidth: Dp = 48.dp,
    forceEqualWidth: Boolean = false,
    fillAvailableWidthWhenFitting: Boolean = false,
    allowScroll: Boolean = true,
    enabled: Boolean = true,
    dragSelectionEnabled: Boolean = true,
    indicatorPositionProvider: (() -> Float)? = null,
    isPagerScrollingProvider: () -> Boolean = { false },
    isFeedScrolling: Boolean = false,
    onItemReselected: (() -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    blurRadius: Dp = 18.dp,
    /** 可选外部同源玻璃外壳修饰符（如底栏的 vibrancy + blur + shellLens + 高光），保证与关闭动态长度时材质完全一致。 */
    shellSurfaceModifier: Modifier? = null,
) {
    if (labels.isEmpty()) return

    val safeSelected = selectedIndex.coerceIn(0, labels.lastIndex)
    val decision = currentLiquidGlassDecision(scene = scene)
    val slotMode = resolveGlassSlotWidthMode(
        useGlassSurface = decision.useGlassSurface,
        dynamicLengthEnabled = decision.dynamicIndicatorLength,
        forceEqualWidth = forceEqualWidth,
        hasFixedIconLayout = false,
    )
    val matchedGeometry = remember(height, indicatorHeight) {
        resolveMatchedLiquidIndicatorGeometry(
            dockHeightDp = height.value,
            indicatorHeightDp = if (indicatorHeight == Dp.Unspecified) {
                0f
            } else {
                indicatorHeight.value
            },
        )
    }
    val resolvedIndicatorHeight = matchedGeometry.indicatorHeightDp.dp
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val baseStyle = MaterialTheme.typography.labelLarge
    val labelStyle = remember(baseStyle, labelFontSize) {
        baseStyle.copy(
            fontSize = if (labelFontSize != TextUnit.Unspecified) labelFontSize else baseStyle.fontSize,
            fontWeight = FontWeight.Bold,
        )
    }
    val measurementLabels = remember(labels, measurementBasis) {
        resolveSlotMeasurementLabels(labels, measurementBasis)
    }
    val measuredContentWidthsPx = remember(measurementLabels, labelStyle, textMeasurer) {
        measurementLabels.map { text ->
            textMeasurer.measure(
                text = AnnotatedString(text),
                style = labelStyle,
                maxLines = 1,
                softWrap = false,
            ).size.width.toFloat()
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

    BoxWithConstraints(modifier = modifier.height(height)) {
        val availableWidthPx = if (constraints.hasBoundedWidth) {
            constraints.maxWidth.toFloat()
        } else {
            Float.POSITIVE_INFINITY
        }
        val minSlotPx = with(density) {
            maxOf(
                minSlotWidth.toPx(),
                resolvedIndicatorHeight.toPx() * GLASS_TRACK_MIN_ASPECT_RATIO,
            )
        }
        val geometry = remember(
            slotMode,
            measuredContentWidthsPx,
            preferredSlotHorizontalPadding,
            trackHorizontalPadding,
            minSlotPx,
            availableWidthPx,
            fillAvailableWidthWhenFitting,
            allowScroll,
            density,
        ) {
            buildSlotGeometryTable(
                mode = slotMode,
                measuredContentWidthsPx = measuredContentWidthsPx,
                preferredSlotHorizontalPaddingPx = with(density) { preferredSlotHorizontalPadding.toPx() },
                compactSlotHorizontalPaddingPx = with(density) { GLASS_TRACK_COMPACT_PADDING_DP.dp.toPx() },
                trackHorizontalPaddingPx = with(density) { trackHorizontalPadding.toPx() },
                minSlotWidthPx = minSlotPx,
                availableWidthPx = availableWidthPx,
                fillAvailableWidthWhenFitting = fillAvailableWidthWhenFitting,
                allowScroll = allowScroll,
            )
        }
        val viewportWidthPx = if (geometry.needsHorizontalScroll && availableWidthPx.isFinite()) {
            availableWidthPx
        } else {
            geometry.totalTrackWidthPx
        }

        GlassTrackBody(
            labels = labels,
            selectedIndex = safeSelected,
            onSelected = onSelected,
            onItemReselected = onItemReselected,
            geometry = geometry,
            viewportWidthPx = viewportWidthPx,
            height = height,
            indicatorHeight = resolvedIndicatorHeight,
            pressedScale = matchedGeometry.pressedScale.coerceAtMost(BottomBarReferencePressedScale),
            labelStyle = labelStyle,
            backdrop = resolvedBackdrop,
            shellColor = shellColor,
            shellColorProvider = shellColorProvider,
            indicatorSurfaceColor = indicatorSurfaceColor,
            selectedTextColor = selectedTextColor,
            unselectedTextColor = unselectedTextColor,
            blurRadius = blurRadius,
            enabled = enabled,
            motionEnabled = decision.motionEnabled,
            dragSelectionEnabled = dragSelectionEnabled && enabled && labels.size > 1,
            indicatorPositionProvider = indicatorPositionProvider,
            isPagerScrollingProvider = isPagerScrollingProvider,
            scrollState = scrollState,
            shellSurfaceModifier = shellSurfaceModifier,
        )
    }
}

@Composable
private fun GlassTrackBody(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    onItemReselected: (() -> Unit)?,
    geometry: SlotGeometryTable,
    viewportWidthPx: Float,
    height: Dp,
    indicatorHeight: Dp,
    pressedScale: Float,
    labelStyle: TextStyle,
    backdrop: Backdrop?,
    shellColor: Color,
    shellColorProvider: (() -> Color)? = null,
    indicatorSurfaceColor: Color,
    selectedTextColor: Color,
    unselectedTextColor: Color,
    blurRadius: Dp,
    enabled: Boolean,
    motionEnabled: Boolean,
    dragSelectionEnabled: Boolean,
    indicatorPositionProvider: (() -> Float)?,
    isPagerScrollingProvider: () -> Boolean,
    scrollState: ScrollState,
    shellSurfaceModifier: Modifier?,
) {
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val scope = rememberCoroutineScope()
    val haptic = rememberAppHapticFeedback(AppHapticScene.NAVIGATION)
    val hapticTracker = remember { LiquidTrackHapticTracker(selectedIndex) }

    val positionAnim = remember { Animatable(selectedIndex.toFloat(), 0.001f) }
    val pressAnim = remember { Animatable(0f, 0.001f) }
    var isDragging by remember { mutableStateOf(false) }
    val dragVelocityAnim = remember(scope) { com.android.purebilibili.core.ui.animation.LiquidIndicatorVelocity(scope) }

    val latestSelected by rememberUpdatedState(selectedIndex)
    val latestOnSelected by rememberUpdatedState(onSelected)
    val latestOnReselected by rememberUpdatedState(onItemReselected)
    val latestGeometry by rememberUpdatedState(geometry)
    val latestExternalPosition by rememberUpdatedState(indicatorPositionProvider)
    val latestPagerScrolling by rememberUpdatedState(isPagerScrollingProvider)

    LaunchedEffect(selectedIndex, motionEnabled) {
        if (!isDragging) {
            if (motionEnabled) {
                positionAnim.animateTo(selectedIndex.toFloat(), LiquidIndicatorMotion.positionSpec())
            } else {
                positionAnim.snapTo(selectedIndex.toFloat())
            }
        }
    }

    // 单一非拖拽滚动所有者：动态长度热切换、字号变化、点击选中或 Pager 滑动时静默把目标项滚入视口。
    LaunchedEffect(selectedIndex, geometry, viewportWidthPx, isDragging) {
        if (!isDragging && geometry.needsHorizontalScroll) {
            val edgePadPx = with(density) { 12.dp.toPx() }
            val targetScroll = geometry.reconcileScrollOffsetPx(
                targetIndex = selectedIndex,
                viewportWidthPx = viewportWidthPx,
                currentScrollPx = scrollState.value.toFloat(),
                edgePaddingPx = edgePadPx,
            ).roundToInt()
            if (abs(targetScroll - scrollState.value) > 1) {
                if (motionEnabled) {
                    scrollState.animateScrollTo(targetScroll)
                } else {
                    scrollState.scrollTo(targetScroll)
                }
            }
        }
    }

    LaunchedEffect(geometry, viewportWidthPx, isDragging) {
        if (isDragging || !geometry.needsHorizontalScroll) return@LaunchedEffect
        val edgePadPx = with(density) { 12.dp.toPx() }
        snapshotFlow {
            if (latestPagerScrolling()) {
                latestExternalPosition?.invoke()?.coerceIn(0f, geometry.lastIndex.toFloat())
            } else null
        }.collect { pagerPos ->
            if (pagerPos != null) {
                val targetScroll = geometry.reconcileScrollOffsetPx(
                    targetIndex = pagerPos.roundToInt(),
                    viewportWidthPx = viewportWidthPx,
                    currentScrollPx = scrollState.value.toFloat(),
                    edgePaddingPx = edgePadPx,
                ).roundToInt()
                if (abs(targetScroll - scrollState.value) > 1) {
                    scrollState.scrollTo(targetScroll)
                }
            }
        }
    }

    // 拖拽贴边自动滚动协程：仅在拖拽态激活，独占 scrollState 更新。
    LaunchedEffect(isDragging, geometry.needsHorizontalScroll, viewportWidthPx) {
        if (!isDragging || !geometry.needsHorizontalScroll) return@LaunchedEffect
        val edgeZonePx = with(density) { 44.dp.toPx() }
        val maxSpeedPxPerSec = with(density) { 420.dp.toPx() }
        var lastNanos = 0L
        while (isActive && isDragging) {
            val now = withFrameNanos { it }
            if (lastNanos != 0L) {
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                val centerPx = latestGeometry.indicatorRectAt(positionAnim.value).centerPx
                val centerInViewport = centerPx - scrollState.value
                val fraction = resolveEdgeAutoScrollFraction(centerInViewport, viewportWidthPx, edgeZonePx)
                if (abs(fraction) > 0.001f) {
                    val delta = fraction * maxSpeedPxPerSec * dt
                    val consumed = scrollState.dispatchRawDelta(delta)
                    if (abs(consumed) > 0.01f) {
                        val nextPos = latestGeometry.pxToPosition(centerPx + consumed)
                            .coerceIn(0f, latestGeometry.lastIndex.toFloat())
                        positionAnim.snapTo(nextPos)
                    }
                }
            }
            lastNanos = now
        }
    }

    val livePositionProvider: () -> Float = {
        val external = latestExternalPosition?.invoke()
        if (!isDragging && external != null && latestPagerScrolling()) {
            external.coerceIn(0f, latestGeometry.lastIndex.toFloat())
        } else {
            positionAnim.value
        }
    }

    val viewportWidthDp = with(density) { viewportWidthPx.toDp() }
    val trackWidthDp = with(density) { geometry.totalTrackWidthPx.toDp() }
    val scrollModifier = if (geometry.needsHorizontalScroll) {
        Modifier.horizontalScroll(scrollState, enabled = !isDragging)
    } else {
        Modifier
    }

    val dragModifier = if (!dragSelectionEnabled) {
        Modifier
    } else {
        Modifier.pointerInput(isLtr, motionEnabled) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val velocityTracker = VelocityTracker()
                var startedDrag = false
                var completed = false
                try {
                    val dragChange = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        startedDrag = true
                        isDragging = true
                        hapticTracker.begin(latestSelected)
                        if (motionEnabled) {
                            scope.launch { pressAnim.animateTo(1f, LiquidIndicatorMotion.pressSpec()) }
                        }
                        val currentCenter = latestGeometry.indicatorRectAt(positionAnim.value).centerPx
                        val signedOver = if (isLtr) over else -over
                        val nextPos = latestGeometry.pxToPosition(currentCenter + signedOver)
                            .coerceIn(-0.18f, latestGeometry.lastIndex + 0.18f)
                        scope.launch { positionAnim.snapTo(nextPos) }
                    }
                    if (dragChange != null) {
                        completed = horizontalDrag(dragChange.id) { change ->
                            val dx = change.position.x - change.previousPosition.x
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val signedDx = if (isLtr) dx else -dx
                            val currentCenter = latestGeometry.indicatorRectAt(positionAnim.value).centerPx
                            val nextPos = latestGeometry.pxToPosition(currentCenter + signedDx)
                                .coerceIn(-0.18f, latestGeometry.lastIndex + 0.18f)
                            val nextVelocityPx = if (isLtr) {
                                velocityTracker.calculateVelocity().x
                            } else {
                                -velocityTracker.calculateVelocity().x
                            }
                            dragVelocityAnim.updateTarget(nextVelocityPx)
                            scope.launch { positionAnim.snapTo(nextPos) }
                            val candidate = nextPos.roundToInt().coerceIn(0, latestGeometry.lastIndex)
                            if (hapticTracker.onPositionChanged(candidate, latestGeometry.count)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                } finally {
                    if (startedDrag) {
                        val finalVel = if (completed) {
                            val raw = velocityTracker.calculateVelocity().x
                            if (isLtr) raw else -raw
                        } else 0f
                        isDragging = false
                        dragVelocityAnim.updateTarget(0f)
                        hapticTracker.end()
                        val targetIndex = resolvePixelSpaceDragReleaseIndex(
                            currentPosition = positionAnim.value,
                            velocityPxPerSecond = finalVel,
                            geometry = latestGeometry,
                        )
                        scope.launch {
                            if (motionEnabled) {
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

    // 录制与镜片共用一个开关。静止时标签直接绘制，移动时背景和文字共用一次录制。
    val opticalActive = rememberTrackLensActive(
        motionEnabled = motionEnabled,
        position = livePositionProvider,
        press = { pressAnim.value },
        interacting = { isDragging || latestPagerScrolling() },
    )
    val trackContentBackdrop = if (opticalActive) rememberChromeBackdropSource() else null
    val shellModifier = if (shellSurfaceModifier != null) {
        Modifier
            .width(viewportWidthDp)
            .height(height)
            .then(shellSurfaceModifier)
    } else {
        Modifier
            .width(viewportWidthDp)
            .height(height)
    }

    Box(
        modifier = Modifier
            .width(viewportWidthDp)
            .height(height),
    ) {
        // 底层壳 + 未选中标签一起录制成轨道内容背景，供上方滑动镜片实时折射标签文字（与底栏 contentBackdrop 同源，兄弟节点无自采样）。
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(trackContentBackdrop?.modifier ?: Modifier),
        ) {
            if (shellSurfaceModifier != null) {
                Box(modifier = shellModifier)
            } else {
                GlassSurface(
                    modifier = Modifier.matchParentSize(),
                    backdrop = backdrop,
                    shape = GlassCapsuleShape,
                    containerColor = shellColor,
                    containerColorProvider = shellColorProvider,
                    blurRadius = blurRadius,
                    nestingRole = GlassNestingRole.SHELL,
                ) {}
            }
            Box(
                modifier = Modifier
                    .width(viewportWidthDp)
                    .fillMaxHeight()
                    .clip(GlassCapsuleShape)
                    .then(scrollModifier),
            ) {
                Box(
                    modifier = Modifier
                        .width(trackWidthDp)
                        .fillMaxHeight(),
                ) {
                    GlassTrackLabelsRow(
                        labels = labels,
                        geometry = geometry,
                        selectedIndex = selectedIndex,
                        labelStyle = remember(labelStyle) { labelStyle.copy(fontWeight = FontWeight.Medium) },
                        textColor = unselectedTextColor,
                        enabled = enabled,
                        isActiveOverlay = false,
                        livePositionProvider = livePositionProvider,
                        onClickSlot = null,
                    )
                }
            }
        }

        // 交互与前景层（兄弟节点）：负责点击/拖拽、单胶囊指示器透镜与选中高亮前景文字。
        ProvideGlassNestingBoundary(
            enabled = true,
            backdrop = backdrop,
            ownsDeformation = false,
            role = GlassNestingRole.SHELL,
        ) {
            Box(
                modifier = Modifier
                    .width(viewportWidthDp)
                    .fillMaxHeight()
                    .clip(GlassCapsuleShape)
                    .then(scrollModifier)
                    .then(dragModifier),
            ) {
                Box(
                    modifier = Modifier
                        .width(trackWidthDp)
                        .fillMaxHeight(),
                ) {
                    // 1) 透明点击语义层，确保每个槽位按准确变宽边界响应点击与无障碍焦点。
                    GlassTrackSlotHitTargets(
                        labels = labels,
                        geometry = geometry,
                        selectedIndex = selectedIndex,
                        enabled = enabled,
                        onClickSlot = { idx ->
                            if (!enabled) return@GlassTrackSlotHitTargets
                            if (idx == latestSelected) {
                                latestOnReselected?.invoke()
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnSelected(idx)
                            }
                        },
                    )

                    // 2) 静止态为纯净柔和胶囊；拖动/滑动过渡时激活通透水滴折射镜片，直接折射轨道内容与标签。
                    GlassTrackIndicatorOverlay(
                        geometry = geometry,
                        height = height,
                        indicatorHeight = indicatorHeight,
                        pressedScale = pressedScale,
                        backdrop = trackContentBackdrop?.takeIf { it.isReady }?.backdrop,
                        indicatorSurfaceColor = indicatorSurfaceColor,
                        motionEnabled = motionEnabled,
                        isLtr = isLtr,
                        livePositionProvider = livePositionProvider,
                        pressProgressProvider = { pressAnim.value },
                        velocityPxProvider = { dragVelocityAnim.value },
                    )

                    // 3) 选中高亮前景文字层：实时裁剪至胶囊区间，确保文字清晰锐利。
                    GlassTrackLabelsRow(
                        labels = labels,
                        geometry = geometry,
                        selectedIndex = selectedIndex,
                        labelStyle = labelStyle,
                        textColor = selectedTextColor,
                        enabled = enabled,
                        isActiveOverlay = true,
                        livePositionProvider = livePositionProvider,
                        isLtr = isLtr,
                        onClickSlot = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassTrackSlotHitTargets(
    labels: List<String>,
    geometry: SlotGeometryTable,
    selectedIndex: Int,
    enabled: Boolean,
    onClickSlot: (Int) -> Unit,
) {
    Layout(
        modifier = Modifier
            .fillMaxHeight()
            .selectableGroup(),
        content = {
            labels.forEachIndexed { index, _ ->
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .selectable(
                            selected = index == selectedIndex,
                            enabled = enabled,
                            role = Role.Tab,
                            onClick = { onClickSlot(index) },
                        )
                        .semantics { selected = index == selectedIndex },
                )
            }
        },
    ) { measurables, constraints ->
        val totalWidth = geometry.totalTrackWidthPx.roundToInt().coerceAtLeast(0)
        val rowHeight = constraints.maxHeight.coerceAtLeast(0)
        val placeables = measurables.mapIndexed { index, measurable ->
            val slotW = geometry.slotSpan(index).widthPx.roundToInt().coerceAtLeast(0)
            measurable.measure(Constraints.fixed(slotW, rowHeight))
        }
        layout(totalWidth, rowHeight) {
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(geometry.slotSpan(index).leftPx.roundToInt(), 0)
            }
        }
    }
}

@Composable
private fun GlassTrackLabelsRow(
    labels: List<String>,
    geometry: SlotGeometryTable,
    selectedIndex: Int,
    labelStyle: TextStyle,
    textColor: Color,
    enabled: Boolean,
    isActiveOverlay: Boolean,
    livePositionProvider: () -> Float,
    isLtr: Boolean = true,
    onClickSlot: ((Int) -> Unit)?,
) {
    val clipModifier = if (isActiveOverlay) {
        Modifier.drawWithContent {
            val span = geometry.indicatorRectAt(livePositionProvider())
            val visualLeft = geometry.toVisualLeftPx(span.leftPx, span.widthPx, isLtr)
            clipRect(left = visualLeft, top = 0f, right = visualLeft + span.widthPx, bottom = size.height) {
                this@drawWithContent.drawContent()
            }
        }
    } else {
        Modifier
    }

    Layout(
        modifier = Modifier
            .fillMaxHeight()
            .then(clipModifier),
        content = {
            labels.forEachIndexed { index, label ->
                val slotModifier = if (!isActiveOverlay) {
                    Modifier
                        .fillMaxHeight()
                        .graphicsLayer {
                            val span = geometry.indicatorRectAt(livePositionProvider())
                            val cov = geometry.overlapCoverage(index, span.leftPx, span.rightPx)
                            alpha = (1f - cov).coerceIn(0f, 1f) * if (enabled) 1f else 0.48f
                        }
                } else {
                    Modifier
                        .fillMaxHeight()
                        .graphicsLayer { alpha = if (enabled) 1f else 0.48f }
                }
                Box(modifier = slotModifier, contentAlignment = Alignment.Center) {
                    AppText(
                        text = label,
                        style = labelStyle,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val totalWidth = geometry.totalTrackWidthPx.roundToInt().coerceAtLeast(0)
        val rowHeight = constraints.maxHeight.coerceAtLeast(0)
        val placeables = measurables.mapIndexed { index, measurable ->
            val slotW = geometry.slotSpan(index).widthPx.roundToInt().coerceAtLeast(0)
            measurable.measure(Constraints.fixed(slotW, rowHeight))
        }
        layout(totalWidth, rowHeight) {
            placeables.forEachIndexed { index, placeable ->
                val x = geometry.slotSpan(index).leftPx.roundToInt()
                placeable.placeRelative(x, 0)
            }
        }
    }
}

private fun Path.addGlassCapsule(rect: Rect) {
    val radius = rect.minDimension * 0.5f
    GlassCornerGeometry(rect.width, rect.height, radius, radius, radius, radius).addPath(this)
}

internal data class GlassCapsuleRectShape(
    val rect: Rect,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (rect.isEmpty) return Outline.Generic(Path())
        val path = Path()
        path.addGlassCapsule(rect)
        path.translate(rect.topLeft)
        return Outline.Generic(path)
    }
}

@Composable
private fun GlassTrackIndicatorOverlay(
    geometry: SlotGeometryTable,
    height: Dp,
    indicatorHeight: Dp,
    pressedScale: Float,
    backdrop: Backdrop?,
    indicatorSurfaceColor: Color,
    motionEnabled: Boolean,
    isLtr: Boolean,
    livePositionProvider: () -> Float,
    pressProgressProvider: () -> Float,
    velocityPxProvider: () -> Float,
) {
    val density = LocalDensity.current
    val trackWidthDp = with(density) { geometry.totalTrackWidthPx.toDp() }
    val indicatorHeightPx = with(density) { indicatorHeight.toPx() }
    val heightPx = with(density) { height.toPx() }
    val edgeInsetPx = with(density) { 2.dp.toPx() }
    val maxBloomPx = with(density) { 10.dp.toPx() }
    val refVelocityPx = with(density) { 1400.dp.toPx() }
    val clampedPressedScale = pressedScale.coerceIn(1f, 1.15f)

    val latestLivePos by rememberUpdatedState(livePositionProvider)
    val latestPress by rememberUpdatedState(pressProgressProvider)
    val latestVelocity by rememberUpdatedState(velocityPxProvider)

    // 单一胶囊边界源：透镜、半透明填充与 1x 细描边严格共享同一 Rect，彻底杜绝双重指示器与首尾不对称裁切。
    val resolveBounds: () -> Rect = remember(
        geometry, heightPx, indicatorHeightPx, isLtr, motionEnabled, edgeInsetPx, maxBloomPx, refVelocityPx, clampedPressedScale,
    ) {
        {
            val pos = latestLivePos()
            val press = if (motionEnabled) latestPress().coerceIn(0f, 1f) else 0f
            val span = geometry.indicatorRectAt(pos)
            val baseScale = 1f + (clampedPressedScale - 1f) * press
            val stretchX = if (motionEnabled && press > 0.01f) {
                resolveBoundedHorizontalStretchScale(
                    capsuleWidthPx = span.widthPx,
                    baseScaleX = baseScale,
                    velocityPxPerSecond = latestVelocity(),
                    referenceVelocityPxPerSecond = refVelocityPx,
                    maxAdditionalBloomPx = maxBloomPx,
                )
            } else {
                baseScale
            }
            val maxDrawWidth = (geometry.totalTrackWidthPx - edgeInsetPx * 2f).coerceAtLeast(span.widthPx)
            val drawW = (span.widthPx * stretchX).coerceAtMost(maxDrawWidth)
            val stretchRatio = (stretchX / baseScale.coerceAtLeast(1f)).coerceAtLeast(1f)
            val maxDrawHeight = (heightPx - edgeInsetPx * 2f).coerceAtLeast(indicatorHeightPx)
            val drawH = (indicatorHeightPx * baseScale / kotlin.math.sqrt(stretchRatio)).coerceAtMost(maxDrawHeight)
            val visualCenterX = geometry.toVisualLeftPx(span.leftPx, span.widthPx, isLtr) + span.widthPx * 0.5f
            val minLeft = edgeInsetPx
            val maxLeft = (geometry.totalTrackWidthPx - edgeInsetPx - drawW).coerceAtLeast(minLeft)
            val left = (visualCenterX - drawW * 0.5f).coerceIn(minLeft, maxLeft)
            val top = (heightPx - drawH) * 0.5f
            Rect(left = left, top = top, right = left + drawW, bottom = top + drawH)
        }
    }

    GlassTrackLens(
        modifier = Modifier.width(trackWidthDp).height(height),
        backdrop = backdrop,
        indicatorSurfaceColor = indicatorSurfaceColor,
        bounds = resolveBounds,
        position = latestLivePos,
        press = latestPress,
        vertical = false,
    )
}

internal fun trackLensRequested(position: Float, press: Float, interacting: Boolean): Boolean =
    interacting || resolveTrackLensStrength(position, press) > 0.01f

internal fun resolveTrackLensStrength(position: Float, press: Float): Float {
    val safePosition = if (position.isFinite()) position else 0f
    val safePress = if (press.isFinite()) press else 0f
    val travel = (abs(safePosition - safePosition.roundToInt()) * 4f).coerceIn(0f, 1f)
    return maxOf(safePress.coerceIn(0f, 1f), travel * 0.85f)
}

@Composable
internal fun rememberTrackLensActive(
    motionEnabled: Boolean,
    position: () -> Float,
    press: () -> Float,
    interacting: () -> Boolean,
): Boolean {
    if (!motionEnabled || !LocalChromeBackdropRecordingAllowed.current ||
        LocalFoldableChromeBackdropPaused.current || !rememberVisualWorkActive()
    ) return false
    val tier = LocalGlassQualityTier.current
    val currentPosition by rememberUpdatedState(position)
    val currentPress by rememberUpdatedState(press)
    val currentInteraction by rememberUpdatedState(interacting)
    return remember(tier) {
        androidx.compose.runtime.derivedStateOf {
            tier.value.allowsRefraction &&
                trackLensRequested(currentPosition(), currentPress(), currentInteraction())
        }
    }.value
}

/** 横纵轨道共用一份实时轮廓和光学强度，几何只在绘制阶段读取。 */
@Composable
internal fun GlassTrackLens(
    modifier: Modifier,
    backdrop: Backdrop?,
    indicatorSurfaceColor: Color,
    bounds: () -> Rect,
    position: () -> Float,
    press: () -> Float,
    vertical: Boolean,
) {
    if (backdrop == null) {
        val path = remember { Path() }
        Box(modifier.drawWithContent {
            val rect = bounds()
            if (!rect.isEmpty) {
                path.rewind()
                path.addGlassCapsule(rect)
                translate(rect.left, rect.top) { drawPath(path, indicatorSurfaceColor) }
            }
        })
        return
    }
    val isDark = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val tier = LocalGlassQualityTier.current
    val capsule by remember(bounds) {
        androidx.compose.runtime.derivedStateOf { GlassCapsuleRectShape(bounds()) }
    }
    val strength by remember(position, press) {
        androidx.compose.runtime.derivedStateOf {
            resolveTrackLensStrength(position(), press())
        }
    }
    Box(
        modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { capsule },
            effects = {
                val optical = strength
                val quality = tier.value
                if (optical <= 0.01f || !quality.allowsRefraction) return@drawBackdrop
                val rect = capsule.rect
                val amount = 12.dp.toPx() * optical
                padding = maxOf(padding, amount)
                unifiedGlassLens(
                    UnifiedGlassLensSpec(
                        primaryBounds = rect,
                        primaryRadiusPx = rect.minDimension * 0.5f,
                        refractionHeightPx = 8.dp.toPx() * optical,
                        refractionAmountPx = amount,
                        chromaticAberration = 0.2f * optical,
                        chromaticBandHorizontal = vertical,
                        qualityTier = quality,
                    ),
                )
            },
            onDrawSurface = {
                val optical = strength
                val idleAlpha = indicatorSurfaceColor.alpha * (1f - optical)
                if (idleAlpha > 0.001f) drawRect(indicatorSurfaceColor.copy(alpha = idleAlpha))
                if (optical > 0.01f) {
                    // 与主底栏一致：浅色模式轻微压暗增强水滴立体边界，深色模式轻度提亮。
                    val tintColor = if (isDark) {
                        Color.White.copy(alpha = 0.06f * optical)
                    } else {
                        Color.Black.copy(alpha = 0.03f * optical)
                    }
                    drawRect(tintColor)
                }
            },
        ).drawGlassFrontRim {
            val optical = strength
            if (optical > 0.01f && !capsule.rect.isEmpty) {
                val rect = capsule.rect
                inset(rect.left, rect.top, size.width - rect.right, size.height - rect.bottom) {
                    drawGlassEdgeStroke(GlassCapsuleShape, EdgeStrokes.MiddleLight, 0.55f * optical)
                }
            }
        },
    )
}
