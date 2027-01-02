// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.android.purebilibili.core.ui.effect

// Matched to compose-miuix-ui/miuix revision 5c91d5e5, component/liquid/Lens.kt.
// Adapted from Kyant0/AndroidLiquidGlass — https://github.com/Kyant0/AndroidLiquidGlass (Apache 2.0).

import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCornerGeometry
import com.android.purebilibili.core.ui.liquidglass.optical.GLASS_CONTOUR_AGSL
import com.android.purebilibili.core.ui.liquidglass.optical.glassGeometry
import com.android.purebilibili.core.ui.liquidglass.optical.setGlassGeometry
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastCoerceAtMost
import com.android.purebilibili.core.ui.adaptive.DeviceThermalBudgetState
import com.android.purebilibili.core.ui.adaptive.DeviceThermalTier
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.runtimeShaderEffect
import kotlin.math.ceil

internal fun shouldRunLiquidLens(
    refractionHeight: Float,
    refractionAmount: Float,
    qualityTier: GlassQualityTier?,
): Boolean = refractionHeight > 0f && refractionAmount > 0f &&
    (qualityTier == null || qualityTier.allowsRefraction)

internal const val LIQUID_LENS_DISPERSION_DEADZONE = 0.01f

internal fun isLiquidLensDispersionEnabled(chromaticAberration: Float): Boolean =
    chromaticAberration.isFinite() && chromaticAberration > LIQUID_LENS_DISPERSION_DEADZONE

internal fun shouldUseFastLiquidLensDispersion(
    qualityTier: GlassQualityTier?,
    thermalTier: DeviceThermalTier,
    preferFastDispersion: Boolean = false,
): Boolean = preferFastDispersion ||
    qualityTier?.usesFastDispersion == true ||
    (qualityTier == null && thermalTier != DeviceThermalTier.NORMAL)

/** 局部坐标下侧边牵引的中心、半高与有符号深度，正值从左边向内，负值从右边向内。 */
data class LiquidLensEdgePull(val centerY: Float, val halfSpan: Float, val depth: Float)

/**
 * Rounded-rect refraction lens with optional chromatic dispersion.
 *
 * @param chromaticAberration Strength of the rim chromatic dispersion. `0` disables the
 *  effect (cheaper non-dispersion shader is used). Typical values: `0.1` for subtle,
 *  `0.2` for Apple-pill-like, `0.3+` for pronounced rainbow halo. The dispersion offset
 *  scales with the refraction depth so it concentrates at the rim band's outer edge.
 */
fun BackdropEffectScope.lens(
    refractionHeight: Float,
    refractionAmount: Float,
    depthEffect: Boolean = false,
    chromaticAberration: Float = 0f,
    /** Optional top/bottom overflow band in local pixels; zero disables gap dispersion. */
    chromaticEdgeBand: Float? = null,
    /** 仅供玻璃弹窗的局部轮廓使用；默认仍按原生组件的完整尺寸和圆角采样。 */
    outlineBounds: Rect? = null,
    outlineRadius: Float? = null,
    /** 纵向 dock 显式切到左右外溢带；默认仍沿用横向 dock 的上下外溢带。 */
    chromaticBandHorizontal: Boolean = false,
    qualityTier: GlassQualityTier? = null,
    /** 内容列表活跃滚动时优先切换 3-tap 快速色散，停手后无缝恢复 7-tap 光谱色散。 */
    preferFastDispersion: Boolean = false,
    edgePull: LiquidLensEdgePull? = null,
    continuousOutline: Boolean = false,
) {
    if (!isRuntimeShaderSupported()) return
    if (!shouldRunLiquidLens(refractionHeight, refractionAmount, qualityTier)) return

    val lensWidth = outlineBounds?.width ?: size.width
    val lensHeight = outlineBounds?.height ?: size.height
    // 折射带不能穿过短边中心，避免紧凑胶囊的上下法线在中线突变。
    val effectiveRefractionHeight = resolveLiquidLensRefractionHeight(refractionHeight, lensWidth, lensHeight)
    if (effectiveRefractionHeight <= 0f) return

    if (padding < refractionAmount) {
        padding = refractionAmount
    }

    // 圆角直接以四个标量传入 shader，避免每次效果求值分配原始与缩放数组。
    val explicitRadius = if (outlineBounds != null && outlineRadius != null) {
        outlineRadius.coerceIn(0f, outlineBounds.minDimension / 2f)
    } else null
    val contour = when {
        outlineBounds == null -> shape.glassGeometry(size, layoutDirection, this)
        continuousOutline && explicitRadius != null -> GlassCornerGeometry(
            lensWidth, lensHeight, explicitRadius, explicitRadius, explicitRadius, explicitRadius,
        )
        else -> null
    }
    val topLeft: Float
    val topRight: Float
    val bottomRight: Float
    val bottomLeft: Float
    if (contour != null) {
        topLeft = contour.topLeft.radius
        topRight = contour.topRight.radius
        bottomRight = contour.bottomRight.radius
        bottomLeft = contour.bottomLeft.radius
    } else if (explicitRadius != null) {
        topLeft = explicitRadius
        topRight = explicitRadius
        bottomRight = explicitRadius
        bottomLeft = explicitRadius
    } else {
        val cornerShape = shape as? CornerBasedShape ?: return
        val maxRadius = size.minDimension / 2f
        val isLtr = layoutDirection == LayoutDirection.Ltr
        topLeft = (if (isLtr) cornerShape.topStart else cornerShape.topEnd)
            .toPx(size, this).fastCoerceAtMost(maxRadius)
        topRight = (if (isLtr) cornerShape.topEnd else cornerShape.topStart)
            .toPx(size, this).fastCoerceAtMost(maxRadius)
        bottomRight = (if (isLtr) cornerShape.bottomEnd else cornerShape.bottomStart)
            .toPx(size, this).fastCoerceAtMost(maxRadius)
        bottomLeft = (if (isLtr) cornerShape.bottomStart else cornerShape.bottomEnd)
            .toPx(size, this).fastCoerceAtMost(maxRadius)
    }

    // A moving overflow band can cross zero on every spring/velocity reversal.
    // Keep the same shader and let its mask reach zero continuously instead of
    // replacing the whole effect chain at the track boundary.
    // 设备温热、省电或背景高速滚动期自动将 7-tap 光谱色散降阶为 3-tap RGB 色散，纹理带宽直降 57%。
    // 微小浮点误差（<= 0.01）肉眼不可见，避免静默把外壳从 1-tap 折射推入 7-tap 色散。
    val dispersionEnabled = isLiquidLensDispersionEnabled(chromaticAberration)
    val useFastDispersion = dispersionEnabled &&
        shouldUseFastLiquidLensDispersion(
            qualityTier = qualityTier,
            thermalTier = DeviceThermalBudgetState.tier,
            preferFastDispersion = preferFastDispersion,
        )
    val pull = edgePull?.takeIf { !dispersionEnabled && it.halfSpan > 0f && it.depth != 0f }
    val shaderString = when {
        pull != null -> PULLED_EDGE_REFRACTION_SHADER
        !dispersionEnabled -> ROUNDED_RECT_REFRACTION_SHADER
        useFastDispersion -> ROUNDED_RECT_REFRACTION_WITH_FAST_DISPERSION_SHADER
        else -> ROUNDED_RECT_REFRACTION_WITH_DISPERSION_SHADER
    }
    val key = when {
        pull != null -> "LiquidGlassPulledEdge"
        !dispersionEnabled -> "LiquidGlassLens"
        useFastDispersion -> "LiquidGlassLensFastDispersion"
        else -> "LiquidGlassLensDispersion"
    }
    val dispersionMode = when {
        !dispersionEnabled -> 0f
        useFastDispersion -> 2f
        else -> 1f
    }

    val sf = downscaleFactor
    if (chromaticEdgeBand != null || contour != null) {
        // Miuix records at integer scaled padding and places the texture with an
        // integer topLeft. Keep the rim's shader origin on that same grid; a
        // fractional origin shifts the top and bottom masks in opposite directions.
        // Round outwards so the lens never loses its requested sampling reach.
        padding = ceil(padding / sf) * sf
    }
    val scaledSizeW = lensWidth / sf
    val scaledSizeH = lensHeight / sf
    val scaledPadding = padding / sf
    val scaledRefractionHeight = effectiveRefractionHeight / sf
    val scaledRefractionAmount = refractionAmount / sf
    val offsetX = -scaledPadding - (outlineBounds?.left ?: 0f) / sf
    val offsetY = -scaledPadding - (outlineBounds?.top ?: 0f) / sf
    val scaledTopLeft = topLeft / sf
    val scaledTopRight = topRight / sf
    val scaledBottomRight = bottomRight / sf
    val scaledBottomLeft = bottomLeft / sf
    val depth = if (depthEffect) 1f else 0f
    val horizontalBand = if (chromaticBandHorizontal) 1f else 0f
    val edgeBand = chromaticEdgeBand?.coerceAtLeast(0f)?.div(sf) ?: -1f

    // 完整记录 shader 类型及 uniform；背景移动不改变局部光学参数时直接复用效果。
    val cache = liquidLensEffectCache()
    cache[0] = scaledSizeW
    cache[1] = scaledSizeH
    cache[2] = offsetX
    cache[3] = offsetY
    cache[4] = scaledTopLeft
    cache[5] = scaledTopRight
    cache[6] = scaledBottomRight
    cache[7] = scaledBottomLeft
    cache[8] = scaledRefractionHeight
    cache[9] = scaledRefractionAmount
    cache[10] = depth
    cache[11] = horizontalBand
    cache[12] = chromaticAberration
    cache[13] = edgeBand
    cache[14] = dispersionMode
    val pullY = if (pull == null) 0f else (pull.centerY - (outlineBounds?.top ?: 0f)) / sf
    val pullSpan = (pull?.halfSpan ?: 0f) / sf
    val pullDepth = (pull?.depth ?: 0f) / sf
    cache[15] = pullY
    cache[16] = pullSpan
    cache[17] = pullDepth
    cache[18] = if (contour != null) 1f else 0f
    if (cache.needsUpdate) {
        val input = renderEffect
        try {
            // 缓存独立镜片，不把上游模糊、调色或背景输入固化在镜片中。
            renderEffect = null
            runtimeShaderEffect(
                key = key,
                shaderString = shaderString,
                uniformShaderName = "content",
            ) {
                setGlassGeometry(contour, sf)
                setFloatUniform("size", scaledSizeW, scaledSizeH)
                setFloatUniform("offset", offsetX, offsetY)
                setFloatUniform("cornerRadii", scaledTopLeft, scaledTopRight, scaledBottomRight, scaledBottomLeft)
                setFloatUniform("refractionHeight", scaledRefractionHeight)
                setFloatUniform("refractionAmount", -scaledRefractionAmount)
                setFloatUniform("depthEffect", depth)
                if (pull != null) setFloatUniform("edgePull", pullY, pullSpan, pullDepth)
                if (dispersionEnabled) {
                    setFloatUniform("chromaticBandHorizontal", horizontalBand)
                    setFloatUniform("chromaticAberration", chromaticAberration)
                    setFloatUniform("chromaticEdgeBand", edgeBand)
                }
            }
            cache.store(renderEffect)
        } finally {
            renderEffect = input
        }
    }
    cache.applyTo(this)
}

private const val ROUNDED_RECT_SDF = """
$GLASS_CONTOUR_AGSL
float radiusAt(float2 coord, float4 radii) {
    if (coord.x >= 0.0) {
        if (coord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (coord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (min(cornerCoord.x, cornerCoord.y) <= 0.0) {
        return max(cornerCoord.x, cornerCoord.y) - radius;
    }
    return length(cornerCoord) - radius;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x > 0.0 || cornerCoord.y > 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float blend = smoothstep(-1.0, 1.0, cornerCoord.x - cornerCoord.y);
        return sign(coord) * normalize(float2(blend, 1.0 - blend));
    }
}

float2 refractionGradient(float2 coord, float2 halfSize, float radius, float depth) {
    float2 grad = gradSdRoundedRect(coord, halfSize, radius);
    if (depth > 0.0) {
        float centerLength = length(coord);
        if (centerLength > 0.0) grad += depth * coord / centerLength;
    }
    float gradLength = length(grad);
    // 中心及轮廓连接点的零梯度保持原位采样，不能归一化为无效坐标。
    if (gradLength == 0.0) return float2(0.0);
    return grad / gradLength;
}
"""

private const val LENS_HEADER = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;

$ROUNDED_RECT_SDF

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

"""

private const val LENS_MAIN = """
half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
"""

private const val LENS_DISTANCE = """
    float radius = radiusAt(centeredCoord, cornerRadii);
    bool continuous = glassTL.z > 0.0;
    float3 field = continuous ? glassField(centeredCoord, halfSize)
                             : float3(sdRoundedRect(centeredCoord, halfSize, radius), 0.0, 0.0);
    if (-field.x >= refractionHeight) return content.eval(coord);
    float sd = min(field.x, 0.0);
    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = continuous ? glassRefraction(centeredCoord, field.yz, depthEffect)
                             : refractionGradient(centeredCoord, halfSize, gradRadius, depthEffect);

"""

private const val LENS_SAMPLE = """
    float2 refractedCoord = coord + d * grad;
    return content.eval(refractedCoord);
}
"""

private const val ROUNDED_RECT_REFRACTION_SHADER = LENS_HEADER + LENS_MAIN + LENS_DISTANCE + LENS_SAMPLE

// 三次曲线的纵向控制点等距，横向位移与 smoothstep 一致。斜率同时修正折射法线。
private const val PULLED_EDGE_REFRACTION_SHADER = """
$LENS_HEADER
uniform float3 edgePull;
$LENS_MAIN
    float slope = 0.0;
    float t = (coord.y + offset.y - edgePull.x) / edgePull.y;
    if (abs(t) < 1.0 && centeredCoord.x * edgePull.z < 0.0) {
        centeredCoord.x -= edgePull.z * (1.0 - smoothstep(0.0, 1.0, abs(t)));
        slope = -6.0 * edgePull.z * t * (1.0 - abs(t)) / edgePull.y;
    }
$LENS_DISTANCE
    if (slope != 0.0) {
        grad.y -= grad.x * slope;
        grad /= max(length(grad), 0.0001);
    }
$LENS_SAMPLE
"""

private const val ROUNDED_RECT_REFRACTION_WITH_DISPERSION_SHADER = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;
uniform float chromaticEdgeBand;
uniform float chromaticBandHorizontal;

$ROUNDED_RECT_SDF

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
$LENS_DISTANCE

    float2 refractedCoord = coord + d * grad;
    // 普通透镜保留原光谱权重；dock 指示器只在选定轴超出轨道的区域色散。
    float dispersionWeight = (centeredCoord.x * centeredCoord.y) / (halfSize.x * halfSize.y);
    if (chromaticEdgeBand >= 0.0) {
        if (chromaticBandHorizontal > 0.5) {
            // 竖向胶囊沿左右凸出圆弧色散（与横向顶/底栏旋转 90° 对称）：
            // 用法线横向分量过滤上下壳内边缘，保留完整折射带深度，避免 3.8dp 矩形裁切把壳边漏掉。
            float sideMask = smoothstep(0.25, 0.75, abs(grad.x));
            if (sideMask <= 0.0 || chromaticEdgeBand <= 0.0) return content.eval(refractedCoord);
            float verticalSign = clamp(centeredCoord.y / max(halfSize.y * 0.3, 1.0), -1.0, 1.0);
            dispersionWeight = sideMask * (grad.x >= 0.0 ? 1.0 : -1.0) * verticalSign;
        } else {
            float edgeDistance = halfSize.y - abs(centeredCoord.y);
            // A fixed local-pixel feather makes subpixel bands fade in from zero.
            // Shrinking feather with the band made the outermost pixel jump straight
            // to full dispersion for any positive band (and degenerate at zero).
            float feather = 1.0;
            float bandMask = 1.0 - smoothstep(chromaticEdgeBand - feather, chromaticEdgeBand, edgeDistance);
            if (bandMask <= 0.0) return content.eval(refractedCoord);
            float horizontalSign = clamp(centeredCoord.x / max(halfSize.x * 0.35, 1.0), -1.0, 1.0);
            dispersionWeight = bandMask * (centeredCoord.y >= 0.0 ? 1.0 : -1.0) * horizontalSign;
        }
    }
    float dispersionIntensity = chromaticAberration * dispersionWeight;
    float2 dispersedCoord = d * grad * dispersionIntensity;
    if (length(dispersedCoord) <= 0.15) return content.eval(refractedCoord);

    half4 color = half4(0.0);

    half4 red = content.eval(refractedCoord + dispersedCoord);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;

    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;

    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;

    half4 green = content.eval(refractedCoord);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;

    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;

    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;

    half4 purple = content.eval(refractedCoord - dispersedCoord);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;

    return color;
}
"""

private const val ROUNDED_RECT_REFRACTION_WITH_FAST_DISPERSION_SHADER = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;
uniform float chromaticEdgeBand;
uniform float chromaticBandHorizontal;

$ROUNDED_RECT_SDF

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
$LENS_DISTANCE

    float2 refractedCoord = coord + d * grad;
    float dispersionWeight = (centeredCoord.x * centeredCoord.y) / (halfSize.x * halfSize.y);
    if (chromaticEdgeBand >= 0.0) {
        if (chromaticBandHorizontal > 0.5) {
            float sideMask = smoothstep(0.25, 0.75, abs(grad.x));
            if (sideMask <= 0.0 || chromaticEdgeBand <= 0.0) return content.eval(refractedCoord);
            float verticalSign = clamp(centeredCoord.y / max(halfSize.y * 0.3, 1.0), -1.0, 1.0);
            dispersionWeight = sideMask * (grad.x >= 0.0 ? 1.0 : -1.0) * verticalSign;
        } else {
            float edgeDistance = halfSize.y - abs(centeredCoord.y);
            float feather = 1.0;
            float bandMask = 1.0 - smoothstep(chromaticEdgeBand - feather, chromaticEdgeBand, edgeDistance);
            if (bandMask <= 0.0) return content.eval(refractedCoord);
            float horizontalSign = clamp(centeredCoord.x / max(halfSize.x * 0.35, 1.0), -1.0, 1.0);
            dispersionWeight = bandMask * (centeredCoord.y >= 0.0 ? 1.0 : -1.0) * horizontalSign;
        }
    }
    float2 dispersedCoord = d * grad * (chromaticAberration * dispersionWeight);
    if (length(dispersedCoord) <= 0.15) return content.eval(refractedCoord);

    half4 red = content.eval(refractedCoord + dispersedCoord);
    half4 green = content.eval(refractedCoord);
    half4 blue = content.eval(refractedCoord - dispersedCoord);
    return half4(red.r, green.g, blue.b, (red.a + green.a + blue.a) / 3.0);
}
"""
