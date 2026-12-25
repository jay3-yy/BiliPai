package com.android.purebilibili.core.ui.liquidglass.optical

import androidx.compose.ui.geometry.Rect
import com.android.purebilibili.core.ui.effect.BackdropRenderEffectCache
import com.android.purebilibili.core.ui.effect.resolveLiquidLensRefractionHeight
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.runtimeShaderEffect
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import java.util.WeakHashMap
import kotlin.math.ceil
import kotlin.math.max

/** 折射带不能穿过短边中心，避免紧凑胶囊或收缩中的双体法线在中线突变。 */
fun resolveUnifiedLensRefractionHeight(
    requestedHeightPx: Float,
    widthPx: Float,
    heightPx: Float,
): Float = resolveLiquidLensRefractionHeight(requestedHeightPx, widthPx, heightPx).coerceAtLeast(0f)

/** 按降采样网格向外对齐 padding，避免上下/左右色散带与融合阴影产生 1px 偏移不对称。 */
fun resolveDownscaleAlignedPaddingPx(
    requestedPaddingPx: Float,
    downscaleFactor: Float,
): Float {
    val safePadding = requestedPaddingPx.coerceAtLeast(0f)
    val safeScale = downscaleFactor.coerceAtLeast(1f)
    return ceil(safePadding / safeScale) * safeScale
}

/**
 * 统一光学镜片参数：
 * - 单胶囊（[sourceBounds] == null）：动态胶囊可通过 [primaryBounds] 在固定包络 RenderNode 内零重测滑动；
 * - 双体融合（弹窗保留零融合宽度时的两个独立轮廓）：GPU 端直接以 `smin` 融合主卡片与锚点，并输出柔和光学透射软阴影，
 *   弹窗的裁切与高光由全分辨率层负责。
 */
data class UnifiedGlassLensSpec(
    val primaryBounds: Rect,
    val primaryRadiusPx: Float,
    val refractionHeightPx: Float,
    val refractionAmountPx: Float,
    val depthEffect: Boolean = false,
    val chromaticAberration: Float = 0f,
    val chromaticEdgeBandPx: Float? = null,
    val chromaticBandHorizontal: Boolean = false,
    val sourceBounds: Rect? = null,
    val sourceRadiusPx: Float = 0f,
    val smoothBlendPx: Float = 0f,
    val shadowBlurPx: Float = 0f,
    val shadowOffsetYPx: Float = 0f,
    val shadowAlpha: Float = 0f,
    val rimHighlightAlpha: Float = 0f,
    val maskToShape: Boolean = false,
    val qualityTier: GlassQualityTier = GlassQualityTier.T3_FULL,
    val popupContour: GlassFusionContour? = null,
)

internal fun UnifiedGlassLensSpec.needsLensPass(): Boolean =
    qualityTier.allowsRealtimeBackdrop && primaryBounds.width > 0.5f && primaryBounds.height > 0.5f &&
        (maskToShape || rimHighlightAlpha > 0.001f ||
            (qualityTier.allowsRefraction && refractionHeightPx > 0f && refractionAmountPx > 0f))

/** 由全分辨率外层绘制阴影时，折射纹理不再为阴影扩边。 */
internal fun UnifiedGlassLensSpec.shadowPaddingPx(downscale: Float): Float {
    if (!maskToShape || shadowAlpha <= 0.001f || shadowBlurPx <= 0.5f * downscale ||
        sourceBounds == null || sourceBounds.width <= 0.5f || sourceBounds.height <= 0.5f ||
        smoothBlendPx <= 0.01f
    ) return 0f
    return shadowBlurPx + kotlin.math.abs(shadowOffsetYPx)
}

private val unifiedLensCaches = ThreadLocal.withInitial {
    WeakHashMap<BackdropEffectScope, MutableMap<Float, BackdropRenderEffectCache>>()
}

private fun BackdropEffectScope.unifiedLensCache(): BackdropRenderEffectCache {
    val map = unifiedLensCaches.get() ?: WeakHashMap<BackdropEffectScope, MutableMap<Float, BackdropRenderEffectCache>>().also {
        unifiedLensCaches.set(it)
    }
    val levels = map.getOrPut(this) { mutableMapOf() }
    return levels.getOrPut(downscaleFactor) { BackdropRenderEffectCache(27) }
}

/**
 * 在 `miuix-blur` 的 [BackdropEffectScope] 上应用统一 GPU SDF 光学管线。
 * - `T0_SAFE`：直接跳过，保留上层安全半透明材质；
 * - `T1_LIGHT`：跳过高带宽折射与色散，保留融合/软阴影裁切与柔和边缘光；
 * - `T2_FAST`：启用 3-tap RGB 快速色散；
 * - `T3_FULL`：启用 7-tap 光谱色散。
 */
fun BackdropEffectScope.unifiedGlassLens(spec: UnifiedGlassLensSpec) {
    if (!spec.needsLensPass() || !isRuntimeShaderSupported()) return
    val primary = spec.primaryBounds

    val sf = downscaleFactor.coerceAtLeast(1f)
    val refractionActive = spec.qualityTier.allowsRefraction &&
        spec.refractionHeightPx > 0f && spec.refractionAmountPx > 0f
    val effectiveRefractionHeight = if (refractionActive) {
        resolveUnifiedLensRefractionHeight(spec.refractionHeightPx, primary.width, primary.height)
    } else 0f
    val effectiveRefractionAmount = if (refractionActive && effectiveRefractionHeight > 0f) {
        spec.refractionAmountPx
    } else 0f

    val src = spec.sourceBounds?.takeIf {
        !it.isEmpty && (spec.popupContour != null || spec.smoothBlendPx > 0.01f)
    }
    val fusion = spec.popupContour ?: src?.let {
        GlassFusionContour(primary, spec.primaryRadiusPx, it, spec.smoothBlendPx, spec.sourceRadiusPx)
    }
    val contour = fusion?.primary ?: shape.glassGeometry(primary.size, layoutDirection, this)
    val shadowPad = spec.shadowPaddingPx(sf)
    val requestedPad = max(effectiveRefractionAmount, shadowPad)
    if (contour != null || requestedPad > padding || spec.chromaticEdgeBandPx != null || shadowPad > 0f) {
        padding = resolveDownscaleAlignedPaddingPx(max(padding, requestedPad), sf)
    }

    val dispersionActive = refractionActive &&
        spec.qualityTier.allowsDispersion &&
        spec.chromaticAberration > 0f
    val fastDispersion = dispersionActive && spec.qualityTier.usesFastDispersion
    val hasMetaball = src != null

    val shaderMode = when {
        hasMetaball -> 3f
        !dispersionActive -> 0f
        fastDispersion -> 2f
        else -> 1f
    }
    val shaderKey = when {
        hasMetaball -> "UnifiedGlassMetaballLens"
        !dispersionActive -> "UnifiedGlassLensBase"
        fastDispersion -> "UnifiedGlassLensFastDispersion"
        else -> "UnifiedGlassLensFullDispersion"
    }
    val shaderSource = when {
        hasMetaball -> UNIFIED_METABALL_LENS_SHADER
        !dispersionActive -> UNIFIED_BASE_LENS_SHADER
        fastDispersion -> UNIFIED_FAST_DISPERSION_LENS_SHADER
        else -> UNIFIED_FULL_DISPERSION_LENS_SHADER
    }

    val scaledPad = padding / sf
    val pCenterX = (primary.left + primary.width * 0.5f) / sf + scaledPad
    val pCenterY = (primary.top + primary.height * 0.5f) / sf + scaledPad
    val pHalfW = (primary.width * 0.5f) / sf
    val pHalfH = (primary.height * 0.5f) / sf
    val pRadius = spec.primaryRadiusPx.coerceIn(0f, primary.minDimension * 0.5f) / sf

    val sCenterX = if (src != null) (src.left + src.width * 0.5f) / sf + scaledPad else 0f
    val sCenterY = if (src != null) (src.top + src.height * 0.5f) / sf + scaledPad else 0f
    val sHalfW = if (src != null) (src.width * 0.5f) / sf else 0f
    val sHalfH = if (src != null) (src.height * 0.5f) / sf else 0f
    val sRadius = if (src != null) {
        spec.sourceRadiusPx.coerceIn(0f, src.minDimension * 0.5f) / sf
    } else 0f
    val blend = if (hasMetaball) spec.smoothBlendPx / sf else 0f

    val sRefractH = effectiveRefractionHeight / sf
    val sRefractAmt = -effectiveRefractionAmount / sf
    val depth = if (refractionActive && !hasMetaball && spec.depthEffect) 1f else 0f
    val chroma = if (dispersionActive) spec.chromaticAberration else 0f
    val edgeBand = if (dispersionActive && !hasMetaball) {
        spec.chromaticEdgeBandPx?.coerceAtLeast(0f)?.div(sf) ?: -1f
    } else -1f
    val bandHoriz = if (edgeBand >= 0f && spec.chromaticBandHorizontal) 1f else 0f
    val shadowBlur = if (shadowPad > 0f) spec.shadowBlurPx / sf else 0f
    val shadowOffsetY = if (shadowPad > 0f) spec.shadowOffsetYPx / sf else 0f
    val shadowAlpha = if (shadowPad > 0f) spec.shadowAlpha.coerceIn(0f, 1f) else 0f
    val rimAlpha = spec.rimHighlightAlpha.coerceIn(0f, 1f)
    val maskFlag = if (spec.maskToShape) 1f else 0f

    val cache = unifiedLensCache()
    cache[0] = shaderMode
    cache[1] = pCenterX
    cache[2] = pCenterY
    cache[3] = pHalfW
    cache[4] = pHalfH
    cache[5] = pRadius
    cache[6] = sRefractH
    cache[7] = sRefractAmt
    cache[8] = depth
    cache[9] = chroma
    cache[10] = edgeBand
    cache[11] = bandHoriz
    cache[12] = sCenterX
    cache[13] = sCenterY
    cache[14] = sHalfW
    cache[15] = sHalfH
    cache[16] = sRadius
    cache[17] = blend
    cache[18] = shadowBlur
    cache[19] = shadowOffsetY
    cache[20] = shadowAlpha
    cache[21] = rimAlpha
    cache[22] = maskFlag
    cache[23] = contour?.topLeft?.radius ?: -1f
    cache[24] = contour?.topRight?.radius ?: -1f
    cache[25] = contour?.bottomRight?.radius ?: -1f
    cache[26] = contour?.bottomLeft?.radius ?: -1f

    if (cache.needsUpdate) {
        val upstream = renderEffect
        try {
            renderEffect = null
            runtimeShaderEffect(
                key = shaderKey,
                shaderString = shaderSource,
                uniformShaderName = "content",
            ) {
                if (hasMetaball) {
                    requireNotNull(fusion).bind(this, sf, scaledPad)
                } else {
                    setGlassGeometry(contour, sf)
                    setFloatUniform("primaryCenter", pCenterX, pCenterY)
                    setFloatUniform("primaryHalfSize", pHalfW, pHalfH)
                    setFloatUniform("primaryRadius", pRadius)
                }
                setFloatUniform("refractionHeight", sRefractH)
                setFloatUniform("refractionAmount", sRefractAmt)
                if (!hasMetaball) setFloatUniform("depthEffect", depth)
                setFloatUniform("rimAlpha", rimAlpha)
                setFloatUniform("maskToShape", maskFlag)
                if (dispersionActive || hasMetaball) {
                    setFloatUniform("chromaticAberration", chroma)
                    if (!hasMetaball) {
                        setFloatUniform("chromaticEdgeBand", edgeBand)
                        setFloatUniform("chromaticBandHorizontal", bandHoriz)
                    }
                }
                if (hasMetaball) {
                    setFloatUniform("shadowBlur", shadowBlur)
                    setFloatUniform("shadowOffsetY", shadowOffsetY)
                    setFloatUniform("shadowAlpha", shadowAlpha)
                }
            }
            cache.store(renderEffect)
        } finally {
            renderEffect = upstream
        }
    }
    cache.applyTo(this)
}

// 全部几何与距离场坐标强制使用 float，避免大屏或中低端 GPU 下 half 坐标出现圆角锯齿与精度溢出。
private const val UNIFIED_SDF_COMMON = """
float sdRoundBox(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - (halfSize - float2(radius));
    if (min(q.x, q.y) <= 0.0) return max(q.x, q.y) - radius;
    return length(q) - radius;
}

float2 gradRoundBox(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - (halfSize - float2(radius));
    if (q.x > 0.0 || q.y > 0.0) {
        float2 m = max(q, 0.0);
        float len = length(m);
        return len > 1e-4 ? sign(p) * (m / len) : float2(0.0);
    }
    float blend = smoothstep(-1.0, 1.0, q.x - q.y);
    float2 g = float2(blend, 1.0 - blend);
    float len = length(g);
    return len > 1e-4 ? sign(p) * (g / len) : float2(0.0);
}

float circleMap(float x) {
    float c = clamp(x, 0.0, 1.0);
    return 1.0 - sqrt(max(0.0, 1.0 - c * c));
}

float2 safeRefractGrad(float2 p, float2 halfSize, float radius, float depth) {
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 g = gradRoundBox(p, halfSize, gradRadius);
    if (depth <= 0.0 && p.x != 0.0 && p.y != 0.0) return g;
    if (depth > 0.0) {
        float dLen = length(p);
        if (dLen > 1e-4) g += depth * (p / dLen);
    }
    float len = length(g);
    return len > 1e-4 ? g / len : float2(0.0);
}
"""

private const val SINGLE_LENS_FIELD = """
$GLASS_CONTOUR_AGSL
float3 primaryField(float2 p) {
    if (glassTL.z > 0.0) return glassField(p, primaryHalfSize);
    return float3(sdRoundBox(p, primaryHalfSize, primaryRadius), 0.0, 0.0);
}

float2 primaryGradient(float2 p, float2 normal) {
    if (glassTL.z > 0.0) return glassRefraction(p, normal, depthEffect);
    return safeRefractGrad(p, primaryHalfSize, primaryRadius, depthEffect);
}
"""

private const val UNIFIED_BASE_LENS_SHADER = """
uniform shader content;
uniform float2 primaryCenter;
uniform float2 primaryHalfSize;
uniform float primaryRadius;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float rimAlpha;
uniform float maskToShape;

$UNIFIED_SDF_COMMON
$SINGLE_LENS_FIELD

half4 main(float2 coord) {
    float2 p = coord - primaryCenter;
    float3 field = primaryField(p);
    float sd = field.x;
    float mask = maskToShape > 0.5 ? (1.0 - smoothstep(-0.75, 0.75, sd)) : 1.0;
    if (mask <= 0.001) return half4(0.0);

    float2 sampleCoord = coord;
    if (refractionHeight > 0.001 && -sd < refractionHeight) {
        float clampedSd = min(sd, 0.0);
        float d = circleMap(1.0 - -clampedSd / refractionHeight) * refractionAmount;
        float2 grad = primaryGradient(p, field.yz);
        sampleCoord = coord + d * grad;
    }
    half4 color = content.eval(sampleCoord);
    if (rimAlpha > 0.001) {
        float rim = smoothstep(-2.5, 0.0, sd) * (1.0 - smoothstep(0.0, 0.75, sd));
        color.rgb += half3(rim * rimAlpha) * color.a;
    }
    return color * half(mask);
}
"""

private const val UNIFIED_FAST_DISPERSION_LENS_SHADER = """
uniform shader content;
uniform float2 primaryCenter;
uniform float2 primaryHalfSize;
uniform float primaryRadius;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float rimAlpha;
uniform float maskToShape;
uniform float chromaticAberration;
uniform float chromaticEdgeBand;
uniform float chromaticBandHorizontal;

$UNIFIED_SDF_COMMON
$SINGLE_LENS_FIELD

half4 main(float2 coord) {
    float2 p = coord - primaryCenter;
    float3 field = primaryField(p);
    float sd = field.x;
    float mask = maskToShape > 0.5 ? (1.0 - smoothstep(-0.75, 0.75, sd)) : 1.0;
    if (mask <= 0.001) return half4(0.0);

    if (refractionHeight <= 0.001 || -sd >= refractionHeight) {
        return content.eval(coord) * half(mask);
    }
    float clampedSd = min(sd, 0.0);
    float d = circleMap(1.0 - -clampedSd / refractionHeight) * refractionAmount;
    float2 grad = primaryGradient(p, field.yz);
    float2 refracted = coord + d * grad;

    float weight = (p.x * p.y) / max(primaryHalfSize.x * primaryHalfSize.y, 1.0);
    if (chromaticEdgeBand >= 0.0) {
        float edgeDist = chromaticBandHorizontal > 0.5
            ? primaryHalfSize.x - abs(p.x)
            : primaryHalfSize.y - abs(p.y);
        weight = 1.0 - smoothstep(chromaticEdgeBand - 1.0, chromaticEdgeBand, edgeDist);
    }
    half4 color;
    if (abs(weight) <= 0.001) {
        color = content.eval(refracted);
    } else {
        float2 disp = d * grad * (chromaticAberration * weight);
        if (length(disp) <= 0.15) {
            color = content.eval(refracted);
        } else {
        half4 r = content.eval(refracted + disp);
        half4 g = content.eval(refracted);
        half4 b = content.eval(refracted - disp);
        color = half4(r.r, g.g, b.b, (r.a + g.a + b.a) / 3.0);
        }
    }
    if (rimAlpha > 0.001) {
        float rim = smoothstep(-2.5, 0.0, sd) * (1.0 - smoothstep(0.0, 0.75, sd));
        color.rgb += half3(rim * rimAlpha) * color.a;
    }
    return color * half(mask);
}
"""

private const val UNIFIED_FULL_DISPERSION_LENS_SHADER = """
uniform shader content;
uniform float2 primaryCenter;
uniform float2 primaryHalfSize;
uniform float primaryRadius;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float rimAlpha;
uniform float maskToShape;
uniform float chromaticAberration;
uniform float chromaticEdgeBand;
uniform float chromaticBandHorizontal;

$UNIFIED_SDF_COMMON
$SINGLE_LENS_FIELD

half4 main(float2 coord) {
    float2 p = coord - primaryCenter;
    float3 field = primaryField(p);
    float sd = field.x;
    float mask = maskToShape > 0.5 ? (1.0 - smoothstep(-0.75, 0.75, sd)) : 1.0;
    if (mask <= 0.001) return half4(0.0);

    if (refractionHeight <= 0.001 || -sd >= refractionHeight) {
        return content.eval(coord) * half(mask);
    }
    float clampedSd = min(sd, 0.0);
    float d = circleMap(1.0 - -clampedSd / refractionHeight) * refractionAmount;
    float2 grad = primaryGradient(p, field.yz);
    float2 refracted = coord + d * grad;

    float weight = (p.x * p.y) / max(primaryHalfSize.x * primaryHalfSize.y, 1.0);
    if (chromaticEdgeBand >= 0.0) {
        float edgeDist = chromaticBandHorizontal > 0.5
            ? primaryHalfSize.x - abs(p.x)
            : primaryHalfSize.y - abs(p.y);
        weight = 1.0 - smoothstep(chromaticEdgeBand - 1.0, chromaticEdgeBand, edgeDist);
    }
    half4 color = half4(0.0);
    if (abs(weight) <= 0.001) {
        color = content.eval(refracted);
    } else {
        float2 disp = d * grad * (chromaticAberration * weight);
        float dispLen = length(disp);
        if (dispLen <= 0.15) {
            color = content.eval(refracted);
        } else if (dispLen <= 0.85) {
            // 亚像素级色散过渡带 3-tap 与 7-tap 经双线性滤波几乎等价，省 57% 纹理采样带宽。
            half4 r = content.eval(refracted + disp);
            half4 g = content.eval(refracted);
            half4 b = content.eval(refracted - disp);
            color = half4(r.r, g.g, b.b, (r.a + g.a + b.a) / 3.0);
        } else {
            half4 c0 = content.eval(refracted + disp);
            half4 c1 = content.eval(refracted + disp * (2.0 / 3.0));
            half4 c2 = content.eval(refracted + disp * (1.0 / 3.0));
            half4 c3 = content.eval(refracted);
            half4 c4 = content.eval(refracted - disp * (1.0 / 3.0));
            half4 c5 = content.eval(refracted - disp * (2.0 / 3.0));
            half4 c6 = content.eval(refracted - disp);
            color.r = (c0.r + c1.r + c2.r) / 3.5 + c6.r / 7.0;
            color.g = c1.g / 7.0 + (c2.g + c3.g + c4.g) / 3.5;
            color.b = (c4.b + c5.b + c6.b) / 3.0;
            color.a = (c0.a + c1.a + c2.a + c3.a + c4.a + c5.a + c6.a) / 7.0;
        }
    }
    if (rimAlpha > 0.001) {
        float rim = smoothstep(-2.5, 0.0, sd) * (1.0 - smoothstep(0.0, 0.75, sd));
        color.rgb += half3(rim * rimAlpha) * color.a;
    }
    return color * half(mask);
}
"""

private const val UNIFIED_METABALL_LENS_SHADER = """
uniform shader content;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float rimAlpha;
uniform float maskToShape;
uniform float chromaticAberration;
uniform float shadowBlur;
uniform float shadowOffsetY;
uniform float shadowAlpha;

$UNIFIED_SDF_COMMON
$GLASS_FUSION_AGSL

half4 main(float2 coord) {
    float3 field = fusionField(coord);
    float sd = field.x;
    float mask = maskToShape > 0.5 ? (1.0 - smoothstep(-0.75, 0.75, sd)) : 1.0;

    half4 shadowColor = half4(0.0);
    if (maskToShape > 0.5 && shadowAlpha > 0.001 && shadowBlur > 0.5 && mask < 0.999) {
        float shadowSd = shadowOffsetY == 0.0 ? sd : fusionField(coord - float2(0.0, shadowOffsetY)).x;
        float falloff = exp(-max(shadowSd, 0.0) / max(shadowBlur * 0.45, 1.0));
        float sAlpha = clamp(falloff * shadowAlpha, 0.0, 1.0) * (1.0 - mask);
        shadowColor = half4(0.0, 0.0, 0.0, half(sAlpha));
    }

    if (mask <= 0.001) return shadowColor;

    float2 sampleCoord = coord;
    half4 bodyColor;
    if (refractionHeight > 0.001 && -sd < refractionHeight) {
        float clampedSd = min(sd, 0.0);
        float d = circleMap(1.0 - -clampedSd / refractionHeight) * refractionAmount;
        float2 grad = field.yz;
        sampleCoord = coord + d * grad;
        if (chromaticAberration > 0.001) {
            float2 disp = d * grad * chromaticAberration * 0.5;
            if (length(disp) <= 0.15) {
                bodyColor = content.eval(sampleCoord);
            } else {
            half4 r = content.eval(sampleCoord + disp);
            half4 g = content.eval(sampleCoord);
            half4 b = content.eval(sampleCoord - disp);
            bodyColor = half4(r.r, g.g, b.b, (r.a + g.a + b.a) / 3.0);
            }
        } else {
            bodyColor = content.eval(sampleCoord);
        }
    } else {
        bodyColor = content.eval(sampleCoord);
    }

    if (rimAlpha > 0.001) {
        float rim = smoothstep(-2.5, 0.0, sd) * (1.0 - smoothstep(0.0, 0.75, sd));
        bodyColor.rgb += half3(rim * rimAlpha) * bodyColor.a;
    }

    half4 premulBody = bodyColor * half(mask);
    return maskToShape > 0.5 ? (premulBody + shadowColor * (half(1.0) - premulBody.a)) : premulBody;
}
"""
