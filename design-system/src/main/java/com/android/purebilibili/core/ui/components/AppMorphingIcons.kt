package com.android.purebilibili.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.motion.AppMotionTokens

fun resolvePlayPauseMorphTarget(isPlaying: Boolean): Float = if (isPlaying) 1f else 0f

fun resolveMuteSlashTarget(isMuted: Boolean): Float = if (isMuted) 1f else 0f

/**
 * 播放 ↔ 暂停 连续矢量路径形变图标：
 * 两段对称凸四边形在播放态拼合为视觉居中偏右的播放三角，暂停态平滑分离为两条均衡竖柱；
 * 动画进度仅在 `drawBehind` 阶段读取，零重组开销。
 */
@Composable
fun AppMorphingPlayPauseIcon(
    isPlaying: Boolean,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    val morphSpec = if (reducedMotion) snap() else AppMotionTokens.spatialStandardSpec<Float>(visibilityThreshold = 0.002f)
    val progressState = animateFloatAsState(
        targetValue = resolvePlayPauseMorphTarget(isPlaying),
        animationSpec = morphSpec,
        label = "morph_play_pause",
    )
    val leftPath = remember { Path() }
    val rightPath = remember { Path() }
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
                }
            )
            .then(
                if (needsAlphaLayer) {
                    Modifier.graphicsLayer { alpha = tint.alpha }
                } else {
                    Modifier
                }
            )
            .drawBehind {
                val p = progressState.value.coerceIn(0f, 1f)
                val w = size.width
                val h = size.height

                // Left half: play left trapezoid -> pause left bar
                val lTopLeftX = lerp(0.27f, 0.23f, p) * w
                val lTopLeftY = lerp(0.18f, 0.19f, p) * h
                val lTopRightX = lerp(0.55f, 0.42f, p) * w
                val lTopRightY = lerp(0.34f, 0.19f, p) * h
                val lBottomRightX = lerp(0.55f, 0.42f, p) * w
                val lBottomRightY = lerp(0.66f, 0.81f, p) * h
                val lBottomLeftX = lerp(0.27f, 0.23f, p) * w
                val lBottomLeftY = lerp(0.82f, 0.81f, p) * h

                // Right half: play right triangle -> pause right bar
                val rTopLeftX = lerp(0.54f, 0.58f, p) * w
                val rTopLeftY = lerp(0.335f, 0.19f, p) * h
                val rTopRightX = lerp(0.82f, 0.77f, p) * w
                val rTopRightY = lerp(0.50f, 0.19f, p) * h
                val rBottomRightX = lerp(0.82f, 0.77f, p) * w
                val rBottomRightY = lerp(0.50f, 0.81f, p) * h
                val rBottomLeftX = lerp(0.54f, 0.58f, p) * w
                val rBottomLeftY = lerp(0.665f, 0.81f, p) * h

                leftPath.reset()
                leftPath.moveTo(lTopLeftX, lTopLeftY)
                leftPath.lineTo(lTopRightX, lTopRightY)
                leftPath.lineTo(lBottomRightX, lBottomRightY)
                leftPath.lineTo(lBottomLeftX, lBottomLeftY)
                leftPath.close()

                rightPath.reset()
                rightPath.moveTo(rTopLeftX, rTopLeftY)
                rightPath.lineTo(rTopRightX, rTopRightY)
                rightPath.lineTo(rBottomRightX, rBottomRightY)
                rightPath.lineTo(rBottomLeftX, rBottomLeftY)
                rightPath.close()

                val cornerStroke = Stroke(
                    width = w * 0.06f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                drawPath(leftPath, color = drawTint)
                drawPath(leftPath, color = drawTint, style = cornerStroke)
                drawPath(rightPath, color = drawTint)
                drawPath(rightPath, color = drawTint, style = cornerStroke)
            },
    )
}

/**
 * 有声 ↔ 静音 连续形变图标：
 * 静音时外层与内层声波依次收拢隐去，同时斜线从左上平滑划过喇叭；
 * 动画进度仅在 `drawBehind` 阶段读取，零重组开销。
 */
@Composable
fun AppMorphingMuteIcon(
    isMuted: Boolean,
    contentDescription: String?,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    val morphSpec = if (reducedMotion) snap() else AppMotionTokens.spatialStandardSpec<Float>(visibilityThreshold = 0.002f)
    val progressState = animateFloatAsState(
        targetValue = resolveMuteSlashTarget(isMuted),
        animationSpec = morphSpec,
        label = "morph_mute",
    )
    val speakerPath = remember { Path() }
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
                }
            )
            .then(
                if (needsAlphaLayer) {
                    Modifier.graphicsLayer { alpha = tint.alpha }
                } else {
                    Modifier
                }
            )
            .drawBehind {
                val p = progressState.value.coerceIn(0f, 1f)
                val w = size.width
                val h = size.height
                val strokeWidth = w * 0.085f
                val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

                speakerPath.reset()
                speakerPath.moveTo(0.16f * w, 0.38f * h)
                speakerPath.lineTo(0.32f * w, 0.38f * h)
                speakerPath.lineTo(0.52f * w, 0.21f * h)
                speakerPath.lineTo(0.52f * w, 0.79f * h)
                speakerPath.lineTo(0.32f * w, 0.62f * h)
                speakerPath.lineTo(0.16f * w, 0.62f * h)
                speakerPath.close()
                drawPath(speakerPath, color = drawTint)

                // Outer wave retracts first (p: 0 -> 0.55), inner wave retracts second (p: 0.2 -> 0.75)
                val outerAlpha = (1f - (p / 0.55f)).coerceIn(0f, 1f)
                if (outerAlpha > 0.01f) {
                    val outerRadius = 0.34f * w * lerp(1f, 0.75f, 1f - outerAlpha)
                    val cx = 0.52f * w
                    val cy = 0.50f * h
                    drawArc(
                        color = drawTint.copy(alpha = outerAlpha),
                        startAngle = -42f,
                        sweepAngle = 84f,
                        useCenter = false,
                        topLeft = Offset(cx - outerRadius, cy - outerRadius),
                        size = Size(outerRadius * 2f, outerRadius * 2f),
                        style = stroke,
                    )
                }
                val innerAlpha = (1f - ((p - 0.15f) / 0.55f)).coerceIn(0f, 1f)
                if (innerAlpha > 0.01f) {
                    val innerRadius = 0.19f * w * lerp(1f, 0.75f, 1f - innerAlpha)
                    val cx = 0.52f * w
                    val cy = 0.50f * h
                    drawArc(
                        color = drawTint.copy(alpha = innerAlpha),
                        startAngle = -38f,
                        sweepAngle = 76f,
                        useCenter = false,
                        topLeft = Offset(cx - innerRadius, cy - innerRadius),
                        size = Size(innerRadius * 2f, innerRadius * 2f),
                        style = stroke,
                    )
                }

                // Slash draws smoothly across from top-left to bottom-right
                if (p > 0.02f) {
                    val start = Offset(0.18f * w, 0.18f * h)
                    val end = Offset(lerp(0.18f, 0.84f, p) * w, lerp(0.18f, 0.84f, p) * h)
                    drawLine(
                        color = drawTint,
                        start = start,
                        end = end,
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                }
            },
    )
}
