package com.android.purebilibili.core.ui.transition

import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import com.android.purebilibili.core.ui.adaptive.MotionTier
import kotlin.math.round
import kotlin.math.roundToInt

private const val QUANTIZED_NAVIGATION_BLUR_MAX_DP_DARK = 18f
private const val QUANTIZED_NAVIGATION_BLUR_MAX_DP_LIGHT = 16f
private const val QUANTIZED_NAVIGATION_BLUR_QUANTUM_DP = 2f
private const val QUANTIZED_NAVIGATION_BLUR_MAX_PX = 72f

internal data class NavigationBlurBlendFrame(
    val radiusPx: Float,
    val alpha: Float,
    val contentScale: Float = 1f,
    val scrimAlpha: Float = 0f,
    val pivotFraction: Offset = Offset(0.5f, 0.5f),
)

private fun navigationBlurSmoothstep(value: Float): Float {
    val u = value.coerceIn(0f, 1f)
    return u * u * (3f - 2f * u)
}

/**
 * 按屏幕密度换算最大半径，并在超过最小量化步长后以 alpha=1f 绘制真半径模糊，
 * 避免半透明模糊层透出下层清晰文字；仅在贴近 0 的尾段通过权重平滑收尾。
 */
internal fun resolveQuantizedNavigationBlurBlendFrame(
    progress: Float,
    density: Float,
    motionTier: MotionTier = MotionTier.Normal,
    isLightBackground: Boolean = false,
    sdkInt: Int = Build.VERSION.SDK_INT,
    contentScale: Float = 1f,
    scrimAlpha: Float = 0f,
    pivotFraction: Offset = Offset(0.5f, 0.5f),
    radiusScale: Float = 1f,
): NavigationBlurBlendFrame {
    val clampedProgress = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val safeDensity = if (density.isFinite()) density.coerceAtLeast(1f) else 1f
    val maxBlurRadiusDp = if (isLightBackground) {
        QUANTIZED_NAVIGATION_BLUR_MAX_DP_LIGHT
    } else {
        QUANTIZED_NAVIGATION_BLUR_MAX_DP_DARK
    }
    val maxBlurRadiusPx = (maxBlurRadiusDp * safeDensity * radiusScale)
        .coerceIn(4f, QUANTIZED_NAVIGATION_BLUR_MAX_PX)
    val blurQuantumPx = (QUANTIZED_NAVIGATION_BLUR_QUANTUM_DP * safeDensity).coerceIn(4f, maxBlurRadiusPx)
    val rawRadiusPx = maxBlurRadiusPx * clampedProgress
    // 将最大半径均分为整数档，避免自定义强度在满糊端点跳到另一档。
    val step = if (radiusScale == 1f) blurQuantumPx else {
        maxBlurRadiusPx / (maxBlurRadiusPx / blurQuantumPx).roundToInt().coerceAtLeast(1)
    }
    val radiusPx = if (rawRadiusPx <= 0.01f) 0f else {
        (round(rawRadiusPx / step) * step).coerceIn(step, maxBlurRadiusPx)
    }
    val blurAlpha = if (radiusPx == 0f) 0f else {
        val ratio = (rawRadiusPx / step).coerceIn(0f, 1f)
        if (ratio < 1f) navigationBlurSmoothstep(ratio) else 1f
    }
    return resolveNavigationBlurBlendFrame(
        progress = blurAlpha,
        motionTier = motionTier,
        isLightBackground = isLightBackground,
        sdkInt = sdkInt,
        maxBlurRadiusPx = radiusPx,
        contentScale = contentScale,
        scrimAlpha = scrimAlpha,
        pivotFraction = pivotFraction,
    )
}

/** 半径在当次主题内保持固定；连续进度只改变模糊层的混合权重。 */
internal fun resolveNavigationBlurBlendFrame(
    progress: Float,
    motionTier: MotionTier = MotionTier.Normal,
    isLightBackground: Boolean = false,
    sdkInt: Int = Build.VERSION.SDK_INT,
    maxBlurRadiusPx: Float = resolvePredictiveBackMaxBlurRadiusPx(isLightBackground),
    contentScale: Float = 1f,
    scrimAlpha: Float = 0f,
    pivotFraction: Offset = Offset(0.5f, 0.5f),
): NavigationBlurBlendFrame {
    val alpha = if (sdkInt >= Build.VERSION_CODES.S && motionTier != MotionTier.Reduced && progress.isFinite()) {
        progress.coerceIn(0f, 1f)
    } else 0f
    val safePivot = if (motionTier == MotionTier.Reduced || !pivotFraction.x.isFinite() || !pivotFraction.y.isFinite()) {
        Offset(0.5f, 0.5f)
    } else {
        Offset(pivotFraction.x.coerceIn(0f, 1f), pivotFraction.y.coerceIn(0f, 1f))
    }
    return NavigationBlurBlendFrame(
        radiusPx = if (alpha > 0f && maxBlurRadiusPx.isFinite()) maxBlurRadiusPx.coerceAtLeast(0f) else 0f,
        alpha = alpha,
        contentScale = if (motionTier == MotionTier.Reduced || !contentScale.isFinite()) 1f else contentScale.coerceAtLeast(1f),
        scrimAlpha = if (scrimAlpha.isFinite()) scrimAlpha.coerceIn(0f, 1f) else 0f,
        pivotFraction = safePivot,
    )
}

/** 按实际纹理宽高补偿取整，奇数尺寸的右边和下边也要与原图对齐。 */
internal class NavigationBlurRaster(viewport: Size, val scale: Float) {
    val size = resolveVideoCardBlurRasterSize(viewport, scale)
    val scaleX = size.width / viewport.width
    val scaleY = size.height / viewport.height
}

/** 清晰底图始终使用原始尺寸，仅模糊层降采样。两层引用同一份实时页面。 */
internal fun Modifier.navigationBlurBlend(
    frameProvider: () -> NavigationBlurBlendFrame,
): Modifier {
    return drawWithCache {
        // 页面可能始终只用缩放和遮罩。首次真正模糊时才向当前绘制缓存申请图层。
        val source by lazy(LazyThreadSafetyMode.NONE) { obtainGraphicsLayer() }
        val blurred by lazy(LazyThreadSafetyMode.NONE) { obtainGraphicsLayer() }
        val effects by lazy(LazyThreadSafetyMode.NONE) { VideoCardTransitionBlurEffectCache() }
        var raster: NavigationBlurRaster? = null
        var lastRadius = 0f
        onDrawWithContent {
            val frame = frameProvider()
            val useBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                frame.alpha > 0f && frame.radiusPx.isFinite() && frame.radiusPx > 0.01f &&
                size.width > 0f && size.height > 0f
            if (!useBlur) {
                if (raster != null) {
                    if (!blurred.isReleased) {
                        blurred.renderEffect = null
                        blurred.record(this, layoutDirection, IntSize(1, 1)) {}
                    }
                    if (!source.isReleased) source.record(this, layoutDirection, IntSize(1, 1)) {}
                    effects.clear()
                    raster = null
                    lastRadius = 0f
                }
            } else {
                source.record { this@onDrawWithContent.drawContent() }
                val radiusPx = frame.radiusPx.roundToInt().coerceAtLeast(1).toFloat()
                val rasterScale = resolveVideoCardBlurRasterScale(radiusPx, size)
                if (raster?.scale != rasterScale) {
                    val target = NavigationBlurRaster(size, rasterScale)
                    blurred.record(this, layoutDirection, target.size) {
                        scale(target.scaleX, target.scaleY, pivot = Offset.Zero) { drawLayer(source) }
                    }
                    blurred.pivotOffset = Offset.Zero
                    blurred.scaleX = 1f / target.scaleX
                    blurred.scaleY = 1f / target.scaleY
                    raster = target
                }
                val effectRadius = radiusPx * rasterScale
                if (lastRadius != effectRadius) {
                    blurred.renderEffect = effects.resolve(effectRadius)
                    lastRadius = effectRadius
                }
                blurred.alpha = frame.alpha
            }
            val zoom = frame.contentScale > 1.0001f
            val canvas = drawContext.canvas
            if (zoom) {
                canvas.save()
                canvas.clipRect(0f, 0f, size.width, size.height)
                val zoomPivot = Offset(
                    size.width * frame.pivotFraction.x,
                    size.height * frame.pivotFraction.y,
                )
                drawContext.transform.scale(frame.contentScale, frame.contentScale, zoomPivot)
            }
            try {
                if (useBlur) {
                    if (frame.alpha < 1f) drawLayer(source)
                    drawLayer(blurred)
                } else {
                    drawContent()
                }
            } finally {
                if (zoom) canvas.restore()
            }
            if (frame.scrimAlpha > 0.001f) drawRect(Color.Black.copy(alpha = frame.scrimAlpha))
        }
    }.graphicsLayer()
}
