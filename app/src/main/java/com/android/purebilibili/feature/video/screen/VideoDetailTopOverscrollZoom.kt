package com.android.purebilibili.feature.video.screen

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.motion.ELASTIC_PULL_DRAG_MULTIPLIER
import com.android.purebilibili.core.ui.motion.resolveElasticPullStep
import com.android.purebilibili.core.ui.motion.rubberBandSlopeAtOffset
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.E
import kotlin.math.sqrt

internal const val VIDEO_DETAIL_TOP_FLING_MAX_SCALE_DELTA = 0.028f
// 视频画面放大后仍裁切在原视口内，上限为每边约 5.4% 的画面裁切。
private const val VIDEO_DETAIL_TOP_PULL_MAX_SCALE_DELTA = 0.12f
private const val VIDEO_DETAIL_TOP_PULL_RELEASE_STIFFNESS = 200f
private const val VIDEO_DETAIL_TOP_FLING_IMPULSE_STIFFNESS = 260f
private const val VIDEO_DETAIL_TOP_OVERSCROLL_HAPTIC_THRESHOLD_DP = 64f
private const val VIDEO_DETAIL_TOP_FLING_MIN_VELOCITY_DP_PER_SEC = 420f
private const val VIDEO_DETAIL_TOP_FLING_REFERENCE_VELOCITY_DP_PER_SEC = 2800f

/**
 * 惯性快速滑回顶部撞击边界时的短促弹性放大目标，速度低于阈值不触发。
 */
internal fun resolveVideoDetailTopFlingImpulseScale(
    velocityYPxPerSec: Float,
    density: Float,
): Float {
    if (!velocityYPxPerSec.isFinite() || !density.isFinite() || density <= 0f) return 1f
    val velocityDpPerSec = velocityYPxPerSec / density
    if (velocityDpPerSec <= VIDEO_DETAIL_TOP_FLING_MIN_VELOCITY_DP_PER_SEC) return 1f
    val normalized = (
        (velocityDpPerSec - VIDEO_DETAIL_TOP_FLING_MIN_VELOCITY_DP_PER_SEC) /
            (VIDEO_DETAIL_TOP_FLING_REFERENCE_VELOCITY_DP_PER_SEC - VIDEO_DETAIL_TOP_FLING_MIN_VELOCITY_DP_PER_SEC)
        ).coerceIn(0f, 1f)
    val eased = 1f - (1f - normalized) * (1f - normalized)
    return 1f + VIDEO_DETAIL_TOP_FLING_MAX_SCALE_DELTA * eased
}

/**
 * 详情页顶部封面/播放器越界物理放大状态。
 * 缩放值仅在 graphicsLayer 阶段读取，不触发组合阶段重组。
 */
@Stable
internal class VideoDetailTopOverscrollZoomState(
    private val scope: CoroutineScope,
    private val density: Float,
    private val viewportHeightPx: () -> Float,
    private val haptic: HapticFeedback? = null,
) {
    private var pullPx by mutableFloatStateOf(0f)
    private var dragging = false
    private var hapticTriggeredInGesture: Boolean = false
    private var settleJob: Job? = null

    val scale: Float
        get() {
            val height = viewportHeightPx()
            if (height <= 0f) return 1f
            return 1f + (pullPx / height).coerceIn(0f, VIDEO_DETAIL_TOP_PULL_MAX_SCALE_DELTA)
        }

    val isZoomed: Boolean
        get() = scale > 1.0001f

    private val hapticThresholdPx: Float
        get() = VIDEO_DETAIL_TOP_OVERSCROLL_HAPTIC_THRESHOLD_DP * density.coerceAtLeast(1f) *
            ELASTIC_PULL_DRAG_MULTIPLIER

    /** 反向向上推时优先回收已产生的越界拉伸，保持手指跟手。 */
    fun consumeReverseDrag(deltaY: Float, source: NestedScrollSource): Float {
        if (source != NestedScrollSource.UserInput || deltaY >= 0f || pullPx <= 0f) return 0f
        val height = viewportHeightPx()
        if (height <= 0f) return 0f
        settleJob?.cancel()
        val maxPullPx = height * VIDEO_DETAIL_TOP_PULL_MAX_SCALE_DELTA
        val current = pullPx.coerceAtMost(maxPullPx)
        val step = resolveElasticPullStep(current, deltaY, maxPullPx)
        pullPx = step.offsetPx
        dragging = pullPx > 0f
        if (!dragging) hapticTriggeredInGesture = false
        return step.consumedDragPx
    }

    /** 到顶后按渐近橡皮筋曲线跟手，视口高度作为拉伸行程的基准。 */
    fun accumulateTopOverscroll(availableY: Float, source: NestedScrollSource): Float {
        if (source != NestedScrollSource.UserInput || availableY <= 0f) return 0f
        val height = viewportHeightPx()
        if (height <= 0f) return 0f
        settleJob?.cancel()
        val maxPullPx = height * VIDEO_DETAIL_TOP_PULL_MAX_SCALE_DELTA
        val step = resolveElasticPullStep(pullPx, availableY, maxPullPx)
        pullPx = step.offsetPx
        dragging = true
        if (!hapticTriggeredInGesture && pullPx >= minOf(hapticThresholdPx, maxPullPx)) {
            hapticTriggeredInGesture = true
            haptic?.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
        return step.consumedDragPx
    }

    /** 松手或惯性回顶撞击顶部边界时执行弹簧回弹 / 连续临界阻尼冲量回弹。 */
    fun onFlingAtTop(remainingVelocityY: Float, allowFlingImpulse: Boolean) {
        if (dragging) {
            releaseDragIfActive(remainingVelocityY)
            return
        }
        if (!allowFlingImpulse || settleJob?.isActive == true) return
        val peakScale = resolveVideoDetailTopFlingImpulseScale(remainingVelocityY, density)
        if (peakScale <= 1.0005f) return
        val height = viewportHeightPx()
        if (height <= 0f) return
        val peakPull = (peakScale - 1f) * height
        val impulseVelocity = peakPull * sqrt(VIDEO_DETAIL_TOP_FLING_IMPULSE_STIFFNESS) * E.toFloat()
        haptic?.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        settleJob = scope.launch {
            animate(
                initialValue = 0f,
                targetValue = 0f,
                initialVelocity = impulseVelocity,
                animationSpec = spring(
                    dampingRatio = 1f,
                    stiffness = VIDEO_DETAIL_TOP_FLING_IMPULSE_STIFFNESS,
                    visibilityThreshold = 0.1f,
                ),
            ) { value, _ ->
                pullPx = value.coerceAtLeast(0f)
            }
        }
    }

    fun releaseDragIfActive(velocityY: Float) {
        hapticTriggeredInGesture = false
        if (!dragging) return
        dragging = false
        settleJob?.cancel()
        val maxPull = viewportHeightPx() * VIDEO_DETAIL_TOP_PULL_MAX_SCALE_DELTA
        val initialPull = pullPx.coerceIn(0f, maxPull)
        pullPx = initialPull
        val frequency = sqrt(VIDEO_DETAIL_TOP_PULL_RELEASE_STIFFNESS)
        val tangentSlope = rubberBandSlopeAtOffset(initialPull, maxPull)
        val initialVelocity = (velocityY * tangentSlope)
            .coerceIn(-initialPull * frequency, (maxPull - initialPull) * frequency)
        settleJob = scope.launch {
            animate(
                initialValue = initialPull,
                targetValue = 0f,
                initialVelocity = initialVelocity,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = VIDEO_DETAIL_TOP_PULL_RELEASE_STIFFNESS,
                    visibilityThreshold = 0.1f,
                ),
            ) { value, _ ->
                pullPx = value
            }
        }
    }

    fun resetImmediate() {
        settleJob?.cancel()
        pullPx = 0f
        hapticTriggeredInGesture = false
        dragging = false
    }
}

@Composable
internal fun rememberVideoDetailTopOverscrollZoomState(
    enabled: Boolean,
    density: Float,
    viewportSize: State<IntSize>,
): VideoDetailTopOverscrollZoomState {
    val scope = rememberCoroutineScope()
    val haptic = rememberAppHapticFeedback(AppHapticScene.REFRESH)
    val state = remember(scope, density, viewportSize, haptic) {
        VideoDetailTopOverscrollZoomState(
            scope = scope,
            density = density,
            viewportHeightPx = { viewportSize.value.height.toFloat() },
            haptic = haptic,
        )
    }
    LaunchedEffect(state, enabled) {
        if (!enabled) state.resetImmediate()
    }
    return state
}

/** 在绘制层放大封面和播放器，裁切到原视口。 */
internal fun Modifier.videoDetailTopOverscrollZoom(
    state: VideoDetailTopOverscrollZoomState,
): Modifier = this
    .graphicsLayer {
        clip = state.isZoomed
    }
    .graphicsLayer {
        val currentScale = state.scale
        if (currentScale > 1.0001f) {
            scaleX = currentScale
            scaleY = currentScale
            transformOrigin = TransformOrigin.Center
        }
    }
