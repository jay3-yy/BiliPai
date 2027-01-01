package com.android.purebilibili.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.sin

const val SEARCH_STATE_PROGRESS_DELAY_MS = 65L
internal const val SEARCH_STATE_ARC_ALIGN_MAX_WAIT_MS = 260L
private const val SEARCH_STATE_MORPH_DURATION_MS = 320
private const val SEARCH_STATE_SPINNER_CYCLE_MS = 1_100f
private const val SEARCH_STATE_BASE_START_DEG = 180f

enum class AppSearchIconState {
    SEARCH,
    BACK,
    PROGRESS,
}

internal fun resolveSearchProgressTargetAngleDeg(target: AppSearchIconState): Float = when (target) {
    AppSearchIconState.SEARCH -> -45f
    AppSearchIconState.BACK -> 0f
    AppSearchIconState.PROGRESS -> 180f
}

internal fun resolveDisplayedSearchIconState(
    requested: AppSearchIconState,
    previousDisplayed: AppSearchIconState,
    progressDelayElapsed: Boolean,
): AppSearchIconState {
    if (requested != AppSearchIconState.PROGRESS) return requested
    return if (progressDelayElapsed) AppSearchIconState.PROGRESS else previousDisplayed
}

internal fun normalizeAngleDeg(angle: Float): Float {
    val mod = angle % 360f
    return if (mod < 0f) mod + 360f else mod
}

internal fun containsNormalizedAngle(targetDeg: Float, fromDeg: Float, toDeg: Float): Boolean {
    val span = (toDeg - fromDeg).coerceIn(0f, 360f)
    if (span >= 360f) return true
    val relTarget = normalizeAngleDeg(targetDeg - fromDeg)
    return relTarget <= span
}

internal fun shouldFinishArcAlign(
    targetDeg: Float,
    fromDeg: Float,
    toDeg: Float,
    waitedMs: Float,
    maxWaitMs: Long = SEARCH_STATE_ARC_ALIGN_MAX_WAIT_MS,
): Boolean = waitedMs >= maxWaitMs || containsNormalizedAngle(targetDeg, fromDeg, toDeg)

/**
 * 搜索态单图标三态形变（放大镜 ⇄ 返回箭头 ⇄ 加载圈）：
 * - 进入 [AppSearchIconState.PROGRESS] 前延迟 65ms，过滤本地/缓存快搜的瞬时闪烁；
 * - 退出加载态时先等弧线扫过目标方向角（搜索 -45°、返回 0°）再平滑收拢变形；
 * - 所有动画值仅在 `drawBehind` 阶段读取，零重组；失活或减少动态效果时停止旋转循环。
 */
@Composable
fun AppMorphingSearchStateIcon(
    state: AppSearchIconState,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    strokeWidthDp: Dp = 1.6.dp,
) {
    val visualActive = rememberVisualWorkActive()
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current

    var progressDelayElapsed by remember { mutableStateOf(false) }
    var fromState by remember { mutableStateOf(state) }
    var displayedState by remember { mutableStateOf(state) }
    var waitingForArcAlign by remember { mutableStateOf(false) }

    val morphProgress = remember { Animatable(1f) }
    val spinnerHeadAngle = remember { mutableFloatStateOf(SEARCH_STATE_BASE_START_DEG) }
    val spinnerSweepAngle = remember { mutableFloatStateOf(90f) }

    LaunchedEffect(state) {
        if (state == AppSearchIconState.PROGRESS) {
            if (waitingForArcAlign) {
                waitingForArcAlign = false
                morphProgress.snapTo(1f)
            }
            progressDelayElapsed = false
            delay(SEARCH_STATE_PROGRESS_DELAY_MS)
            progressDelayElapsed = true
        } else {
            progressDelayElapsed = false
        }
    }

    val nextDisplayed = resolveDisplayedSearchIconState(
        requested = state,
        previousDisplayed = displayedState,
        progressDelayElapsed = progressDelayElapsed,
    )

    LaunchedEffect(nextDisplayed, reducedMotion) {
        if (nextDisplayed == displayedState) return@LaunchedEffect
        val leavingProgress = displayedState == AppSearchIconState.PROGRESS &&
            nextDisplayed != AppSearchIconState.PROGRESS
        fromState = displayedState
        displayedState = nextDisplayed
        if (reducedMotion) {
            waitingForArcAlign = false
            morphProgress.snapTo(1f)
            return@LaunchedEffect
        }
        waitingForArcAlign = leavingProgress
        morphProgress.snapTo(0f)
        if (!leavingProgress) {
            morphProgress.animateTo(1f, continuityTween(SEARCH_STATE_MORPH_DURATION_MS))
        }
    }

    val needsSpinnerLoop = visualActive && !reducedMotion &&
        (displayedState == AppSearchIconState.PROGRESS || waitingForArcAlign)

    LaunchedEffect(needsSpinnerLoop, displayedState, waitingForArcAlign) {
        if (!needsSpinnerLoop) {
            if (waitingForArcAlign) {
                waitingForArcAlign = false
                morphProgress.animateTo(1f, continuityTween(SEARCH_STATE_MORPH_DURATION_MS))
            }
            return@LaunchedEffect
        }
        val targetAngle = resolveSearchProgressTargetAngleDeg(displayedState)
        var elapsedMs = 0f
        var alignWaitMs = 0f
        var lastFrameNanos = 0L
        while (true) {
            val frameNanos = withFrameNanos { it }
            if (lastFrameNanos != 0L) {
                val rawDt = (frameNanos - lastFrameNanos) / 1_000_000f
                val dt = rawDt.coerceIn(0f, 32f)
                elapsedMs += dt
                if (waitingForArcAlign) alignWaitMs += dt
            }
            lastFrameNanos = frameNanos
            val cycle = (elapsedMs / SEARCH_STATE_SPINNER_CYCLE_MS) % 1f
            val baseAngle = SEARCH_STATE_BASE_START_DEG + cycle * 360f
            val sweep = 42f + 228f * (0.5f - 0.5f * sin(cycle * Math.PI * 2.0 + Math.PI / 2.0).toFloat())
            spinnerHeadAngle.floatValue = baseAngle
            spinnerSweepAngle.floatValue = sweep
            if (waitingForArcAlign &&
                shouldFinishArcAlign(
                    targetDeg = targetAngle,
                    fromDeg = baseAngle,
                    toDeg = baseAngle + sweep,
                    waitedMs = alignWaitMs,
                )
            ) {
                waitingForArcAlign = false
                morphProgress.animateTo(1f, continuityTween(SEARCH_STATE_MORPH_DURATION_MS))
                break
            }
        }
    }

    val needsAlphaLayer = tint.alpha < 0.999f
    val drawTint = if (needsAlphaLayer) tint.copy(alpha = 1f) else tint
    Spacer(
        modifier = modifier
            .size(24.dp)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics {
                        this.contentDescription = contentDescription
                        this.role = Role.Image
                    }
                } else {
                    Modifier
                },
            )
            .then(
                if (needsAlphaLayer) {
                    Modifier.graphicsLayer { alpha = tint.alpha }
                } else {
                    Modifier
                },
            )
            .drawBehind {
                drawMorphingSearchState(
                    fromState = fromState,
                    toState = displayedState,
                    progress = if (waitingForArcAlign) 0f else morphProgress.value.coerceIn(0f, 1f),
                    spinnerStartAngle = spinnerHeadAngle.floatValue,
                    spinnerSweepAngle = spinnerSweepAngle.floatValue,
                    tint = drawTint,
                    strokeWidthPx = strokeWidthDp.toPx(),
                )
            },
    )
}

private fun DrawScope.drawMorphingSearchState(
    fromState: AppSearchIconState,
    toState: AppSearchIconState,
    progress: Float,
    spinnerStartAngle: Float,
    spinnerSweepAngle: Float,
    tint: Color,
    strokeWidthPx: Float,
) {
    val mn = min(size.width, size.height)
    val ox = (size.width - mn) * 0.5f
    val oy = (size.height - mn) * 0.5f
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val stroke = Stroke(
        width = strokeWidthPx,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
    )

    val searchValue = weightFor(AppSearchIconState.SEARCH, fromState, toState, progress)
    val backValue = weightFor(AppSearchIconState.BACK, fromState, toState, progress)
    val progressValue = weightFor(AppSearchIconState.PROGRESS, fromState, toState, progress)

    if (searchValue > 0.01f) {
        val radius = mn * 0.208f * searchValue
        val circleCenter = Offset(
            x = ox + lerp(0.25f, 0.444f, searchValue) * mn,
            y = oy + lerp(0.5f, 0.444f, searchValue) * mn,
        )
        drawCircle(
            color = tint.copy(alpha = searchValue),
            radius = radius,
            center = circleCenter,
            style = stroke,
        )
    }

    if (searchValue > 0.01f || backValue > 0.01f) {
        val startX = ox + mn * (0.914f * searchValue + 0.7638f * backValue + 0.2409f * progressValue)
        val endX = ox + mn * (0.625f * searchValue + 0.2409f * backValue + 0.2409f * progressValue)
        rotate(degrees = searchValue * 45f, pivot = Offset(cx, cy)) {
            drawLine(
                color = tint.copy(alpha = (searchValue + backValue).coerceIn(0f, 1f)),
                start = Offset(startX, cy),
                end = Offset(endX, cy),
                strokeWidth = strokeWidthPx,
                cap = StrokeCap.Round,
            )
        }
    }

    if (backValue > 0.01f) {
        val anchorX = ox + mn * 0.2409f
        val wingX = anchorX + mn * 0.2452f * backValue
        val topY = oy + lerp(0.5f, 0.25f, backValue) * mn
        val bottomY = oy + lerp(0.5f, 0.75f, backValue) * mn
        rotate(degrees = searchValue * 45f, pivot = Offset(cx, cy)) {
            drawLine(
                color = tint.copy(alpha = backValue),
                start = Offset(wingX, topY),
                end = Offset(anchorX, cy),
                strokeWidth = strokeWidthPx,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint.copy(alpha = backValue),
                start = Offset(anchorX, cy),
                end = Offset(wingX, bottomY),
                strokeWidth = strokeWidthPx,
                cap = StrokeCap.Round,
            )
        }
    }

    if (progressValue > 0.01f) {
        val diameter = mn * 0.50f
        drawArc(
            color = tint.copy(alpha = progressValue),
            startAngle = spinnerStartAngle,
            sweepAngle = spinnerSweepAngle * progressValue,
            useCenter = false,
            topLeft = Offset(cx - diameter * 0.5f, cy - diameter * 0.5f),
            size = Size(diameter, diameter),
            style = stroke,
        )
    }
}

private fun weightFor(
    target: AppSearchIconState,
    from: AppSearchIconState,
    to: AppSearchIconState,
    progress: Float,
): Float = when {
    from == target && to == target -> 1f
    to == target -> progress
    from == target -> 1f - progress
    else -> 0f
}
