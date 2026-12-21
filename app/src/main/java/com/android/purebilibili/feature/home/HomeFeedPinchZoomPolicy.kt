package com.android.purebilibili.feature.home

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.blur.LocalAppGlassContainer
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.transition.BlurRenderEffectCache
import com.android.purebilibili.core.ui.transition.NavigationBlurBlendRegistry
import com.android.purebilibili.core.ui.transition.NavigationBlurBlendReleaseHandle
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.biliPaiFloatingDockShell
import com.android.purebilibili.feature.home.components.refreshOverlayGlassEnabled
import com.android.purebilibili.feature.home.components.resolveFloatingDockGeometryScale
import top.yukonga.miuix.kmp.blur.Backdrop
import com.android.purebilibili.core.util.WindowWidthSizeClass
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** 双指向外扩 (放大视图，减少列数) 的单档阈值 */
internal const val PINCH_ZOOM_IN_FACTOR = 1.25f

/** 双指向内捏 (缩小视图，增加列数) 的单档阈值 (1 / 1.25 = 0.80) */
internal const val PINCH_ZOOM_OUT_FACTOR = 0.80f

/** 手指轻微抖动过滤阈值，避免误触发手势 */
internal const val PINCH_ACTIVATION_THRESHOLD = 0.05f

/** 手势结束后视口/中心点弹性归位的弹簧曲线（略欠阻尼，保留一点物理回弹感）。 */
private val PINCH_SETTLE_SPRING = spring<Float>(
    dampingRatio = 0.76f,
    stiffness = Spring.StiffnessMedium,
)

/** 跨档新旧布局模糊交接的临界阻尼弹簧：收尾自然不回弹抖动，确保模糊与透明度同步干净落位。 */
private val PINCH_CROSSFADE_SPRING = spring<Float>(
    dampingRatio = 0.86f,
    stiffness = 340f,
    visibilityThreshold = 0.002f,
)

internal const val PINCH_ANTICIPATION_BLUR_MAX_DP = 3.5f
internal const val PINCH_OUTGOING_BLUR_MAX_DP = 14.0f
internal const val PINCH_INCOMING_BLUR_MAX_DP = 11.0f
private const val PINCH_OUTGOING_FADE_END = 0.68f
private const val PINCH_INCOMING_BLUR_CLEAR_END = 0.96f
private val PinchEmptyLayerSize = IntSize(1, 1)
private val PinchEmptyDensity = Density(1f)

/** 跨档双层模糊交接的逐帧光学状态。 */
internal data class PinchCrossfadeFrame(
    val outgoingAlpha: Float,
    val outgoingScale: Float,
    val outgoingBlurDp: Float,
    val incomingScale: Float,
    val incomingBlurDp: Float,
)

private fun pinchSmoothstep(edge0: Float, edge1: Float, x: Float): Float {
    if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
    val u = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return u * u * (3f - 2f * u)
}

/**
 * 换档前的连续光学预热模糊：
 * 仅在双指逼近有效换档方向（55% -> 100% 阈值区间）时施加 0 -> 3.5dp 轻柔失焦，
 * 边界橡皮筋方向（不可能换档）保持 0dp 清晰，避免无意义的发虚。
 */
internal fun resolvePinchAnticipationBlurDp(
    cumulativeZoom: Float,
    currentColumns: Int,
    bounds: IntRange,
    blurAllowed: Boolean,
): Float {
    if (!blurAllowed || !cumulativeZoom.isFinite()) return 0f
    val approachFraction = when {
        cumulativeZoom > 1.0f && currentColumns > bounds.first -> {
            ((cumulativeZoom - 1.0f) / (PINCH_ZOOM_IN_FACTOR - 1.0f)).coerceIn(0f, 1f)
        }
        cumulativeZoom < 1.0f && currentColumns < bounds.last -> {
            ((1.0f - cumulativeZoom) / (1.0f - PINCH_ZOOM_OUT_FACTOR)).coerceIn(0f, 1f)
        }
        else -> 0f
    }
    val ramp = pinchSmoothstep(0.55f, 1.0f, approachFraction)
    return PINCH_ANTICIPATION_BLUR_MAX_DP * ramp
}

/**
 * 计算跨档无缝交接帧：
 * - 上层旧快照顺着捏合惯性继续延展并失焦淡出（0 -> 0.68 归零），杜绝重排硬跳；
 * - 下层新网格保持不透明（总覆盖率恒为 100%，中间帧不透底发灰），从反向补偿比例带散焦脉冲平滑聚焦至 1.0x 清晰态。
 */
internal fun resolvePinchCrossfadeFrame(
    progress: Float,
    expandedCards: Boolean,
    outgoingStartScale: Float,
    blurAllowed: Boolean,
): PinchCrossfadeFrame {
    val t = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 1f
    val safeOutgoingStart = if (outgoingStartScale.isFinite()) {
        outgoingStartScale.coerceIn(0.70f, 1.35f)
    } else {
        1.0f
    }
    val fadeOut = pinchSmoothstep(0f, PINCH_OUTGOING_FADE_END, t)
    val outgoingAlpha = (1f - fadeOut).coerceIn(0f, 1f)
    val outgoingTargetScale = if (expandedCards) {
        (safeOutgoingStart + 0.14f).coerceAtMost(1.42f)
    } else {
        (safeOutgoingStart - 0.10f).coerceAtLeast(0.66f)
    }
    val outgoingScale = safeOutgoingStart + (outgoingTargetScale - safeOutgoingStart) * fadeOut
    val incomingStartScale = if (expandedCards) 0.86f else 1.14f
    val incomingScale = incomingStartScale + (1.0f - incomingStartScale) * t

    val outgoingBlurDp = if (blurAllowed && outgoingAlpha > 0.001f) {
        PINCH_ANTICIPATION_BLUR_MAX_DP +
            (PINCH_OUTGOING_BLUR_MAX_DP - PINCH_ANTICIPATION_BLUR_MAX_DP) * fadeOut
    } else {
        0f
    }
    val incomingBlurDp = if (blurAllowed && t < PINCH_INCOMING_BLUR_CLEAR_END) {
        val focusOut = 1f - pinchSmoothstep(0f, PINCH_INCOMING_BLUR_CLEAR_END, t)
        PINCH_INCOMING_BLUR_MAX_DP * focusOut * focusOut
    } else {
        0f
    }

    return PinchCrossfadeFrame(
        outgoingAlpha = outgoingAlpha,
        outgoingScale = outgoingScale,
        outgoingBlurDp = outgoingBlurDp,
        incomingScale = incomingScale,
        incomingBlurDp = incomingBlurDp,
    )
}

/** 持有双缓冲硬件图层与模糊缓存，平时不录制、空闲与退后台时立即归还离屏 DisplayList。 */
private class PinchZoomTransitionLayers(
    var liveLayer: GraphicsLayer,
    var outgoingLayer: GraphicsLayer,
) {
    val blurCache = BlurRenderEffectCache()
    var hasOutgoingSnapshot: Boolean = false
    var outgoingExpandedCards: Boolean = false
    var outgoingStartScale: Float = 1.0f
    var outgoingCentroidX: Float = 0.5f
    var outgoingCentroidY: Float = 0.5f

    fun captureCurrentAsOutgoing(
        startScale: Float,
        centroidX: Float,
        centroidY: Float,
        expandedCards: Boolean,
    ): Boolean {
        val currentLive = liveLayer
        if (currentLive.isReleased || currentLive.size.width <= 1 || currentLive.size.height <= 1) {
            return false
        }
        // 双缓冲交换引用：零额外重绘、零同步 GPU 回读。
        liveLayer = outgoingLayer
        outgoingLayer = currentLive
        outgoingStartScale = startScale
        outgoingCentroidX = centroidX
        outgoingCentroidY = centroidY
        outgoingExpandedCards = expandedCards
        hasOutgoingSnapshot = true
        return true
    }

    fun releaseOutgoing() {
        hasOutgoingSnapshot = false
        clearLayer(outgoingLayer)
    }

    fun releaseAll() {
        hasOutgoingSnapshot = false
        clearLayer(outgoingLayer)
        clearLayer(liveLayer)
        blurCache.clear()
    }

    private fun clearLayer(layer: GraphicsLayer) {
        if (layer.isReleased) return
        layer.renderEffect = null
        layer.alpha = 1f
        layer.scaleX = 1f
        layer.scaleY = 1f
        if (layer.size.width > 1 || layer.size.height > 1) {
            layer.record(PinchEmptyDensity, LayoutDirection.Ltr, PinchEmptyLayerSize) {}
        }
    }
}

/**
 * 根据屏幕尺寸档位与内容宽度解析双指捏合允许调节的网格列数上下限。
 */
internal fun resolveHomeFeedPinchColumnBounds(
    widthSizeClass: WindowWidthSizeClass,
    contentWidthDp: Int,
    displayMode: Int = 0,
): IntRange {
    if (displayMode == 1) {
        // 单列沉浸模式固定 1 列
        return 1..1
    }
    val minColumns = if (contentWidthDp >= 900) 2 else 1
    val maxColumns = when {
        contentWidthDp >= 1200 -> 7
        contentWidthDp >= 840 -> 6
        contentWidthDp >= 600 -> 5
        contentWidthDp >= 380 -> 4
        contentWidthDp >= 300 -> 2
        // 极窄分屏优先保留可读卡片；只限制当前显示，不写回用户的列数偏好。
        else -> 1
    }
    return minColumns..maxColumns
}

/**
 * 计算单步缩放后的目标列数与重置后的累积缩放比例。
 *
 * @param currentColumns 当前已生效的列数
 * @param cumulativeZoom 当前手势周期内累积的缩放比率
 * @param bounds 允许调节的最小/最大列数范围
 * @return Pair(新目标列数, 重置或钳位后的累积缩放值)
 */
internal fun calculatePinchStepColumns(
    currentColumns: Int,
    cumulativeZoom: Float,
    bounds: IntRange,
): Pair<Int, Float> {
    if (cumulativeZoom >= PINCH_ZOOM_IN_FACTOR) {
        // 向外撑开：列数减少 (卡片变大)
        val target = (currentColumns - 1).coerceIn(bounds)
        return Pair(target, 1.0f)
    }
    if (cumulativeZoom <= PINCH_ZOOM_OUT_FACTOR) {
        // 向内捏合：列数增加 (卡片变小)
        val target = (currentColumns + 1).coerceIn(bounds)
        return Pair(target, 1.0f)
    }
    // 未越过换档阈值，保持当前列数，累积比率保留 (防止极端累积)
    return Pair(currentColumns, cumulativeZoom.coerceIn(0.5f, 2.0f))
}

/**
 * 计算手势过程中的实时直接操纵（Direct Manipulation）视觉缩放比例。
 * 当处于列数临界极值（最小/最大列）时施加物理阻尼，提供真实的边界张力感。
 */
internal fun calculatePinchVisualScale(
    cumulativeZoom: Float,
    currentColumns: Int,
    bounds: IntRange,
): Float {
    return if (cumulativeZoom >= 1.0f) {
        if (currentColumns <= bounds.first) {
            // 已达最小列数（单列/最大卡片），向外撑开施加橡皮筋阻尼
            (1.0f + (cumulativeZoom - 1.0f) * 0.25f).coerceIn(1.0f, 1.15f)
        } else {
            cumulativeZoom.coerceIn(0.70f, 1.35f)
        }
    } else {
        if (currentColumns >= bounds.last) {
            // 已达最大列数（最紧凑网格），向内捏合施加橡皮筋阻尼
            (1.0f - (1.0f - cumulativeZoom) * 0.25f).coerceIn(0.85f, 1.0f)
        } else {
            cumulativeZoom.coerceIn(0.70f, 1.35f)
        }
    }
}

/**
 * 首页/网格双指缩放调整列数修饰符（无缝双缓冲快照 + 光学模糊脉冲版）。
 *
 * 特性：
 * 1. 单指操作 (上下滚动、水平划切 Tab、点击卡片) 100% 放行，零干扰；
 * 2. 平时零离屏层与零 RenderEffect 开销；手势激活后启用双缓冲硬件图层实时 120Hz 跟随；
 * 3. 跨档瞬间零阻塞交换旧网格快照，旧层顺势缩放失焦淡出、新层带聚焦模糊脉冲弹簧落位；
 * 4. 低版本系统、低模糊预算与减少动态效果自动降级；空闲与退后台即时归还离屏图层。
 */
@Composable
internal fun Modifier.homeFeedPinchZoom(
    enabled: Boolean = true,
    currentColumns: Int,
    bounds: IntRange,
    onColumnsChange: (Int) -> Unit,
    onGestureEnd: (Int) -> Unit,
): Modifier {
    if (!enabled) return this

    val currentColumnsState = rememberUpdatedState(currentColumns)
    val boundsState = rememberUpdatedState(bounds)
    val onColumnsChangeState = rememberUpdatedState(onColumnsChange)
    val onGestureEndState = rememberUpdatedState(onGestureEnd)
    val reduceMotionState = rememberUpdatedState(LocalSystemReduceMotion.current)
    val blurAllowedState = rememberUpdatedState(
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !LocalSystemReduceMotion.current &&
            !isLowBlurBudgetForced(),
    )

    val layerA = rememberGraphicsLayer()
    val layerB = rememberGraphicsLayer()
    val layers = remember(layerA, layerB) { PinchZoomTransitionLayers(layerA, layerB) }

    // 仅在 draw 阶段读取，拖拽期间直接赋值避免触发 Compose 重组。
    var pinchActive by remember { mutableStateOf(false) }
    var settling by remember { mutableStateOf(false) }
    var crossfadeActive by remember { mutableStateOf(false) }
    var liveScale by remember { mutableFloatStateOf(1.0f) }
    var anticipationBlurDp by remember { mutableFloatStateOf(0f) }
    var crossfadeProgress by remember { mutableFloatStateOf(1.0f) }
    var centroidX by remember { mutableFloatStateOf(0.5f) }
    var centroidY by remember { mutableFloatStateOf(0.5f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var crossfadeJob by remember { mutableStateOf<Job?>(null) }
    var settleToken by remember { mutableStateOf(0L) }
    var crossfadeToken by remember { mutableStateOf(0L) }
    val coroutineScope = rememberCoroutineScope()

    DisposableEffect(layers) {
        val releaseHandle = NavigationBlurBlendReleaseHandle {
            crossfadeToken += 1L
            crossfadeJob?.cancel()
            crossfadeJob = null
            crossfadeActive = false
            crossfadeProgress = 1.0f
            anticipationBlurDp = 0f
            layers.releaseAll()
        }
        NavigationBlurBlendRegistry.register(releaseHandle)
        onDispose {
            NavigationBlurBlendRegistry.unregister(releaseHandle)
            settleToken += 1L
            crossfadeToken += 1L
            settleJob?.cancel()
            crossfadeJob?.cancel()
            layers.releaseAll()
        }
    }

    return this
        .drawWithContent {
            val active = pinchActive || settling || crossfadeActive
            if (!active) {
                drawContent()
                return@drawWithContent
            }
            val blurAllowed = blurAllowedState.value
            val frame = if (crossfadeActive) {
                resolvePinchCrossfadeFrame(
                    progress = crossfadeProgress,
                    expandedCards = layers.outgoingExpandedCards,
                    outgoingStartScale = layers.outgoingStartScale,
                    blurAllowed = blurAllowed,
                )
            } else null

            val effectiveScale = (liveScale * (frame?.incomingScale ?: 1.0f)).coerceIn(0.72f, 1.38f)
            val incomingBlurDp = maxOf(anticipationBlurDp, frame?.incomingBlurDp ?: 0f)
            val liveLayer = layers.liveLayer
            if (liveLayer.isReleased) {
                drawContent()
                return@drawWithContent
            }

            liveLayer.record {
                this@drawWithContent.drawContent()
            }
            liveLayer.alpha = 1f
            liveLayer.scaleX = effectiveScale
            liveLayer.scaleY = effectiveScale
            liveLayer.pivotOffset = Offset(size.width * centroidX, size.height * centroidY)
            liveLayer.renderEffect = if (blurAllowed && incomingBlurDp > 0.05f) {
                layers.blurCache.resolve(incomingBlurDp * density)
            } else {
                null
            }

            clipRect {
                drawLayer(liveLayer)
                if (frame != null && layers.hasOutgoingSnapshot && frame.outgoingAlpha > 0.002f) {
                    val outgoingLayer = layers.outgoingLayer
                    if (!outgoingLayer.isReleased &&
                        outgoingLayer.size.width > 1 &&
                        outgoingLayer.size.height > 1
                    ) {
                        outgoingLayer.alpha = frame.outgoingAlpha
                        outgoingLayer.scaleX = frame.outgoingScale
                        outgoingLayer.scaleY = frame.outgoingScale
                        outgoingLayer.pivotOffset = Offset(
                            size.width * layers.outgoingCentroidX,
                            size.height * layers.outgoingCentroidY,
                        )
                        outgoingLayer.renderEffect = if (blurAllowed && frame.outgoingBlurDp > 0.05f) {
                            layers.blurCache.resolve(frame.outgoingBlurDp * density)
                        } else {
                            null
                        }
                        drawLayer(outgoingLayer)
                    }
                }
            }
        }
        .pointerInput(enabled) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var cumulativeZoom = 1.0f
                var isPinchActive = false
                var committedColumns = currentColumnsState.value

                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pressedPointers = event.changes.filter { it.pressed }

                    if (pressedPointers.size >= 2) {
                        val zoomChange = event.calculateZoom()
                        cumulativeZoom *= zoomChange

                        if (!isPinchActive && abs(cumulativeZoom - 1.0f) > PINCH_ACTIVATION_THRESHOLD) {
                            isPinchActive = true
                            pinchActive = true
                            settling = false
                            committedColumns = currentColumnsState.value
                            settleToken += 1L
                            settleJob?.cancel()
                            settleJob = null
                            val initialCentroid = event.calculateCentroid(useCurrent = true)
                            if (initialCentroid.isSpecified && size.width > 0 && size.height > 0) {
                                centroidX = (initialCentroid.x / size.width).coerceIn(0f, 1f)
                                centroidY = (initialCentroid.y / size.height).coerceIn(0f, 1f)
                            }
                        }

                        if (isPinchActive) {
                            event.changes.forEach { it.consume() }

                            val visualScale = calculatePinchVisualScale(
                                cumulativeZoom = cumulativeZoom,
                                currentColumns = committedColumns,
                                bounds = boundsState.value,
                            )
                            liveScale = visualScale
                            anticipationBlurDp = resolvePinchAnticipationBlurDp(
                                cumulativeZoom = cumulativeZoom,
                                currentColumns = committedColumns,
                                bounds = boundsState.value,
                                blurAllowed = blurAllowedState.value,
                            )
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (centroid.isSpecified && size.width > 0 && size.height > 0) {
                                val targetX = (centroid.x / size.width).coerceIn(0f, 1f)
                                val targetY = (centroid.y / size.height).coerceIn(0f, 1f)
                                centroidX += (targetX - centroidX) * 0.25f
                                centroidY += (targetY - centroidY) * 0.25f
                            }

                            val (nextColumns, resetZoom) = calculatePinchStepColumns(
                                currentColumns = committedColumns,
                                cumulativeZoom = cumulativeZoom,
                                bounds = boundsState.value,
                            )
                            cumulativeZoom = resetZoom

                            if (nextColumns != committedColumns) {
                                val expandedCards = nextColumns < committedColumns
                                val currentFrameScale = if (crossfadeActive) {
                                    val activeFrame = resolvePinchCrossfadeFrame(
                                        progress = crossfadeProgress,
                                        expandedCards = layers.outgoingExpandedCards,
                                        outgoingStartScale = layers.outgoingStartScale,
                                        blurAllowed = false,
                                    )
                                    (liveScale * activeFrame.incomingScale).coerceIn(0.72f, 1.38f)
                                } else {
                                    liveScale
                                }
                                committedColumns = nextColumns
                                val reduceMotion = reduceMotionState.value
                                if (!reduceMotion) {
                                    layers.captureCurrentAsOutgoing(
                                        startScale = currentFrameScale,
                                        centroidX = centroidX,
                                        centroidY = centroidY,
                                        expandedCards = expandedCards,
                                    )
                                }
                                onColumnsChangeState.value(nextColumns)
                                liveScale = 1.0f
                                anticipationBlurDp = 0f

                                crossfadeToken += 1L
                                val myCrossfadeToken = crossfadeToken
                                crossfadeJob?.cancel()
                                if (reduceMotion) {
                                    crossfadeActive = false
                                    crossfadeProgress = 1.0f
                                    layers.releaseOutgoing()
                                } else {
                                    crossfadeProgress = 0f
                                    crossfadeActive = true
                                    crossfadeJob = coroutineScope.launch {
                                        try {
                                            Animatable(0f).animateTo(
                                                targetValue = 1.0f,
                                                animationSpec = PINCH_CROSSFADE_SPRING,
                                            ) {
                                                if (myCrossfadeToken == crossfadeToken) {
                                                    crossfadeProgress = value
                                                }
                                            }
                                        } finally {
                                            if (myCrossfadeToken == crossfadeToken) {
                                                crossfadeProgress = 1.0f
                                                crossfadeActive = false
                                                layers.releaseOutgoing()
                                                if (!pinchActive && !settling) {
                                                    layers.releaseAll()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (isPinchActive) {
                        event.changes.forEach { it.consume() }
                    }
                } while (event.changes.any { it.pressed })

                if (isPinchActive) {
                    pinchActive = false
                    onGestureEndState.value(committedColumns)
                    settleToken += 1L
                    val mySettleToken = settleToken
                    settleJob?.cancel()
                    val startScale = liveScale
                    val startBlur = anticipationBlurDp
                    val startCx = centroidX
                    val startCy = centroidY
                    settling = true
                    settleJob = coroutineScope.launch {
                        try {
                            Animatable(0f).animateTo(1f, PINCH_SETTLE_SPRING) {
                                if (mySettleToken == settleToken) {
                                    liveScale = startScale + (1.0f - startScale) * value
                                    anticipationBlurDp = startBlur * (1f - value).coerceIn(0f, 1f)
                                    centroidX = startCx + (0.5f - startCx) * value
                                    centroidY = startCy + (0.5f - startCy) * value
                                }
                            }
                        } finally {
                            if (mySettleToken == settleToken) {
                                liveScale = 1.0f
                                anticipationBlurDp = 0f
                                centroidX = 0.5f
                                centroidY = 0.5f
                                settling = false
                                if (!pinchActive && !crossfadeActive) {
                                    layers.releaseAll()
                                }
                            }
                        }
                    }
                }
            }
        }
}

/**
 * 双指缩放网格列数提示 HUD 胶囊组件。
 * 遵循应用设计规范：在 Material 3 主题下使用原生 MD3 组件（Surface + CircleShape）；在 MIUIX 主题下使用 MIUIX Squircle 容器。
 */
@Composable
internal fun GridPinchColumnHudPill(
    visible: Boolean,
    columns: Int,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
) {
    val hudContainerColor = AppSurfaceTokens.searchContainer()
    val hudContentColor = AppSurfaceTokens.searchContent()
    val glassBackdrop = backdrop?.takeIf { refreshOverlayGlassEnabled() }
    val hudShape = when (LocalAppUiStyle.current) {
        AppUiStyle.MATERIAL3 -> CircleShape
        AppUiStyle.MIUIX -> AppShapes.container(ContainerLevel.Pill)
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(150)) + scaleIn(
            initialScale = 0.85f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
        ),
        exit = fadeOut(animationSpec = tween(200)) + scaleOut(
            targetScale = 0.85f,
            animationSpec = tween(200)
        ),
        modifier = modifier.zIndex(92f)
    ) {
        if (glassBackdrop != null) {
            // 玻璃只采样调用方放在胶囊之外的内容源，字阶和形状仍跟随当前设计语言。
            CompositionLocalProvider(LocalAppGlassContainer provides null) {
                Box(
                    modifier = Modifier.biliPaiFloatingDockShell(
                        backdrop = glassBackdrop,
                        shape = hudShape,
                        containerColor = AppSurfaceTokens.cardContainer(),
                        pressProgress = 0f,
                        lensIntensity = resolveFloatingDockGeometryScale(40f),
                        liquidGlassTuning = LocalLiquidGlassRenderConfig.current.tuning,
                    ),
                ) {
                    GridPinchColumnHudContent(
                        columns = columns,
                        color = AppContentColors.primaryText(),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        } else when (LocalAppUiStyle.current) {
            AppUiStyle.MATERIAL3 -> {
                // Material 3 原生 HUD 药丸：MD3 Surface + CircleShape + MD3 语义配色与排版
                androidx.compose.material3.Surface(
                    shape = CircleShape,
                    color = hudContainerColor,
                    contentColor = hudContentColor,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                ) {
                    GridPinchColumnHudContent(columns = columns, color = hudContentColor, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
            AppUiStyle.MIUIX -> {
                // MIUIX 风格 HUD 胶囊：Miuix 连续曲率 Squircle 药丸容器
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Pill),
                    color = hudContainerColor,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                ) {
                    GridPinchColumnHudContent(columns = columns, color = hudContentColor, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
        }
    }
}

/** 列数数字滚动动画：换档瞬间数字沿捏合方向滑入滑出，而不是整块文字跳变。 */
@Composable
private fun GridPinchColumnHudContent(
    columns: Int,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    androidx.compose.animation.AnimatedContent(
        targetState = columns,
        transitionSpec = {
            val direction = if (targetState > initialState) -1 else 1
            (fadeIn(animationSpec = tween(120)) +
                androidx.compose.animation.slideInVertically(animationSpec = tween(160)) { it / 2 * direction }) togetherWith
                (fadeOut(animationSpec = tween(120)) +
                    androidx.compose.animation.slideOutVertically(animationSpec = tween(160)) { -it / 2 * direction })
        },
        label = "pinchColumnHudCount",
    ) { columnCount ->
        androidx.compose.foundation.layout.Row(modifier = modifier) {
            if (LocalAppUiStyle.current == AppUiStyle.MIUIX) {
                AppText(
                    text = androidx.compose.ui.res.stringResource(com.android.purebilibili.R.string.w8h_grid_columns_hud, columnCount),
                    style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                    color = color,
                )
            } else {
                androidx.compose.material3.Text(
                    text = androidx.compose.ui.res.stringResource(com.android.purebilibili.R.string.w8h_grid_columns_hud, columnCount),
                    style = MaterialTheme.typography.labelLarge,
                    color = color,
                )
            }
        }
    }
}
