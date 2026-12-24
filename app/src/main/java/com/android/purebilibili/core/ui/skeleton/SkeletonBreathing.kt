package com.android.purebilibili.core.ui.skeleton

import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import com.android.purebilibili.core.ui.LocalAppThemeConfig

private val SKELETON_GRADIENT_STOPS = floatArrayOf(0.1f, 0.3f, 0.5f, 0.7f)
private val SKELETON_GRADIENT_STOP_LIST = listOf(0.1f, 0.3f, 0.5f, 0.7f)

@Composable
fun rememberSkeletonBreathingEnabled(): Boolean =
    LocalAppThemeConfig.current.skeletonBreathingEnabled

/** NaN 表示静态占位；只有开关开启且页面可见、允许动态效果时才创建动画。 */
@Composable
fun rememberSkeletonSweepState(
    animated: Boolean = true,
    initialPosition: Float = -0.5f,
    durationMillis: Int = 1000,
): State<Float> {
    val enabled = rememberSkeletonBreathingEnabled()
    val active = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val reduceMotion = com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
    val highPriorityMotion = com.android.purebilibili.core.ui.HighPriorityMotionLock.isActive.collectAsState()
    if (!animated || !enabled || !active || reduceMotion || highPriorityMotion.value) {
        return rememberUpdatedState(Float.NaN)
    }
    return rememberInfiniteTransition(label = "skeletonSweep").animateFloat(
        initialValue = initialPosition,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skeletonSweepPosition",
    )
}

/**
 * 保留颜色 provider 的调用契约，同时携带绘制阶段才读取的扫光位置。
 * invoke 仅提供静态底色；骨架绘制器通过 skeletonBrush 获取渐变，普通固定色不启动动画。
 * MD3、Miuix 与玻璃路径共用绘制效果，各自的布局、材质背景和圆角保持原样。
 */
private class SkeletonFill(
    val base: Color,
    val highlight: Color,
    val position: () -> Float,
) : () -> Color {
    val gradientColors: List<Color> = listOf(base, highlight, highlight, base)
    val gradientColorInts: IntArray = intArrayOf(
        base.toArgb(),
        highlight.toArgb(),
        highlight.toArgb(),
        base.toArgb(),
    )

    override fun invoke(): Color = base
}

internal fun skeletonFill(
    base: Color,
    highlight: Color,
    position: () -> Float,
): () -> Color = SkeletonFill(base, highlight, position)

internal fun (() -> Color).skeletonBrush(size: Size): Brush {
    val fill = this as? SkeletonFill ?: return SolidColor(invoke())
    val position = fill.position()
    if (!position.isFinite() || size.width <= 0f) return SolidColor(fill.base)
    val offset = size.width * position
    val from = Offset(offset, size.height * 0.35f)
    val to = Offset(offset + size.width, size.height * 0.95f)
    return object : ShaderBrush() {
        override fun createShader(size: Size): Shader = LinearGradientShader(
            from = from,
            to = to,
            colors = fill.gradientColors,
            colorStops = SKELETON_GRADIENT_STOP_LIST,
        )
    }
}

internal fun Modifier.skeletonBackground(color: () -> Color): Modifier =
    skeletonBackground(color, shape = null)

// 在同一个绘制节点缓存轮廓与渐变，避免为每个占位块单独创建裁切图层。
internal fun Modifier.skeletonBackground(color: () -> Color, shape: Shape?): Modifier =
    drawWithCache {
        val outline = shape?.createOutline(size, layoutDirection, this)
        val fill = color as? SkeletonFill
        if (fill == null) {
            onDrawBehind {
                if (outline == null) drawRect(color = color()) else drawOutline(outline, color = color())
            }
        } else if (size.width <= 0f || size.height <= 0f) {
            onDrawBehind { }
        } else {
            val shader = LinearGradient(
                0f,
                size.height * 0.35f,
                size.width,
                size.height * 0.95f,
                fill.gradientColorInts,
                SKELETON_GRADIENT_STOPS,
                Shader.TileMode.CLAMP,
            )
            val matrix = Matrix()
            val brush = object : ShaderBrush() {
                override fun createShader(size: Size): Shader = shader
            }
            onDrawBehind {
                val position = fill.position()
                if (!position.isFinite()) {
                    if (outline == null) drawRect(color = fill.base) else drawOutline(outline, color = fill.base)
                } else {
                    matrix.setTranslate(size.width * position, 0f)
                    shader.setLocalMatrix(matrix)
                    if (outline == null) drawRect(brush = brush) else drawOutline(outline, brush = brush)
                }
            }
        }
    }
