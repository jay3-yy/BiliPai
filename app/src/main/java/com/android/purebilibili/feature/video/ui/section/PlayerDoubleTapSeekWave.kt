package com.android.purebilibili.feature.video.ui.section

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.MediaContrastPalette
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.feature.video.ui.overlay.DOUBLE_TAP_SEEK_WAVE_DURATION_MS
import com.android.purebilibili.feature.video.ui.overlay.FullscreenDoubleTapSeekBurst
import com.android.purebilibili.feature.video.ui.overlay.resolveSeekWaveChevronAlpha
import com.android.purebilibili.feature.video.ui.overlay.resolveSeekWaveRippleAlpha
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.roundToInt

private const val SEEK_WAVE_RIPPLE_MAX_ALPHA = 0.31f
private const val SEEK_WAVE_STATIC_HOLD_MS = 650L

/**
 * 播放器双击快进/快退波浪反馈层：
 * - 侧边半透明圆弧涟漪 + 三连错峰箭头波浪 + 等宽累加秒数（tnum）；
 * - 使用真实墙钟进度与外层隐藏计时保持同步，掉帧/低刷新率下不会半路被截断；
 * - 秒数文字与箭头共用同一锚点（宽屏/平板/横屏始终居中对齐于箭头正下方）；
 * - 进度仅在 draw / graphicsLayer 阶段读取，零重组且不拦截手势；
 * - 失活、PiP 或减少动态效果时立即停止或退回静态提示。
 */
@Composable
internal fun PlayerDoubleTapSeekWaveOverlay(
    burst: FullscreenDoubleTapSeekBurst?,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (burst == null) return
    val visualActive = rememberVisualWorkActive()
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    val latestOnFinished = rememberUpdatedState(onFinished)
    val progressAnim = remember(burst.generation) { Animatable(if (reducedMotion) 0.5f else 0f) }

    LaunchedEffect(burst.generation, visualActive, reducedMotion) {
        if (!visualActive) {
            latestOnFinished.value()
            return@LaunchedEffect
        }
        if (reducedMotion) {
            progressAnim.snapTo(0.5f)
            delay(SEEK_WAVE_STATIC_HOLD_MS)
            latestOnFinished.value()
            return@LaunchedEffect
        }
        progressAnim.snapTo(0f)
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = DOUBLE_TAP_SEEK_WAVE_DURATION_MS.toInt(),
                easing = LinearEasing,
            ),
        )
        latestOnFinished.value()
    }

    val chevronColor = MediaContrastPalette.Foreground
    val rippleColor = Color.White
    val isForward = burst.forward

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val width = size.width
                val height = size.height
                val chevronSize = 18.dp.toPx()
                val chevronSpacing = 14.dp.toPx()
                val chevronPath = Path().apply {
                    moveTo(0f, -chevronSize * 0.52f)
                    lineTo(chevronSize * 0.62f, 0f)
                    lineTo(0f, chevronSize * 0.52f)
                    close()
                }
                val centerX = if (isForward) width * 0.78f else width * 0.22f
                val centerY = height * 0.46f
                val rippleCenterX = if (isForward) width * 1.02f else -width * 0.02f
                val rippleRadius = max(width, height) * 0.44f
                val halfWidth = width * 0.5f
                val clipLeft = if (isForward) halfWidth else 0f
                val clipRight = if (isForward) width else halfWidth

                onDrawBehind {
                    val p = progressAnim.value
                    val rippleAlpha = resolveSeekWaveRippleAlpha(p)
                    clipRect(left = clipLeft, top = 0f, right = clipRight, bottom = height) {
                        drawCircle(
                            color = rippleColor.copy(alpha = rippleAlpha * SEEK_WAVE_RIPPLE_MAX_ALPHA),
                            radius = rippleRadius,
                            center = Offset(rippleCenterX, height * 0.5f),
                        )
                    }
                    withTransform({
                        translate(left = centerX, top = centerY)
                        if (!isForward) {
                            scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
                        }
                        translate(left = -chevronSpacing - chevronSize * 0.3f, top = 0f)
                    }) {
                        for (index in 0..2) {
                            val alpha = if (reducedMotion) {
                                0.85f
                            } else {
                                resolveSeekWaveChevronAlpha(p, index)
                            }
                            if (alpha > 0.01f) {
                                withTransform({ translate(left = index * chevronSpacing, top = 0f) }) {
                                    drawPath(
                                        path = chevronPath,
                                        color = chevronColor.copy(alpha = alpha),
                                    )
                                }
                            }
                        }
                    }
                }
            },
    ) {
        AppText(
            text = burst.label,
            color = chevronColor,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    val hostW = constraints.maxWidth
                    val hostH = constraints.maxHeight
                    val anchorX = if (isForward) hostW * 0.78f else hostW * 0.22f
                    val anchorY = hostH * 0.46f + 20.dp.roundToPx()
                    val edgePad = 12.dp.roundToPx()
                    val x = (anchorX - placeable.width / 2f).roundToInt()
                        .coerceIn(edgePad, (hostW - placeable.width - edgePad).coerceAtLeast(edgePad))
                    val y = anchorY.roundToInt()
                        .coerceIn(edgePad, (hostH - placeable.height - edgePad).coerceAtLeast(edgePad))
                    layout(hostW, hostH) {
                        placeable.placeRelative(x, y)
                    }
                }
                .graphicsLayer {
                    alpha = resolveSeekWaveRippleAlpha(progressAnim.value)
                },
        )
    }
}
