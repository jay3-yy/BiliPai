// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// Modified for BiliPai: use the lens contour and its analytic normal for the bevel.
package com.android.purebilibili.core.ui.liquidglass.optical

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import com.android.purebilibili.core.ui.liquidglass.policy.GlassQualityTier
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sqrt
import top.yukonga.miuix.kmp.material.DefaultRuntimeShaderCache
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.RuntimeShader
import top.yukonga.miuix.kmp.material.asBrush
import top.yukonga.miuix.kmp.material.drawEdgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

private val rimShaders = DefaultRuntimeShaderCache()

fun DrawScope.drawGlassEdgeStroke(shape: Shape, stroke: EdgeStroke, alpha: Float) {
    if (alpha <= 0f || stroke.width.value <= 0f || size.isEmpty() || !isRuntimeShaderSupported()) return
    val contour = shape.glassGeometry(size, layoutDirection, this)
    if (contour == null) {
        drawEdgeStroke(shape, stroke, alpha)
        return
    }
    val shader = rimShaders.obtainRuntimeShader("BiliPaiGlassContourRim", GLASS_RIM_AGSL)
    shader.setGlassGeometry(contour, 1f)
    shader.setFloatUniform("extent", size.width * 0.5f, size.height * 0.5f)
    shader.setFloatUniform("band", minOf(stroke.width.toPx() + 0.5f, size.minDimension * 0.5f), stroke.bevel.toPx() + 0.5f)
    val color = stroke.color
    shader.setFloatUniform("tint", color.red, color.green, color.blue, color.alpha)
    shader.setFloatUniform("opacity", alpha)
    shader.setFloatUniform("peakMode", when (stroke.peak) {
        EdgePeak.Vertical -> 0f
        EdgePeak.Axial -> 1f
        EdgePeak.Dual -> 2f
    })
    shader.setRimLight("lightA", "rgbA", stroke.primary)
    shader.setRimLight("lightB", "rgbB", stroke.secondary)
    drawRect(brush = shader.asBrush(), blendMode = stroke.blendMode)
}

private fun RuntimeShader.setRimLight(direction: String, rgb: String, light: EdgeLightSource) {
    val x = light.x - 0.5f
    val y = light.y - 0.7f
    val z = light.z
    val length = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f)
    val color = light.color
    setFloatUniform(direction, x / length, y / length, z / length, color.alpha * light.intensity)
    setFloatUniform(rgb, color.red, color.green, color.blue)
}

private const val GLASS_RIM_AGSL = """
$GLASS_CONTOUR_AGSL
uniform float2 extent;
uniform float2 band;
uniform float4 tint;
uniform float opacity;
uniform float peakMode;
uniform float4 lightA;
uniform float4 lightB;
uniform float3 rgbA;
uniform float3 rgbB;

float rimLight(float3 n, float4 light, float side) {
    float projection = dot(n.xy, light.xy);
    if (peakMode > 1.5) return projection * projection * light.w;
    float gate = side * n.y;
    if (peakMode > 0.5) {
        float len = length(light.xy);
        if (len > 0.001) gate = max(projection / len, 0.0);
    }
    float value = clamp(dot(n, light.xyz) * gate, 0.0, 1.0);
    return value * value * light.w;
}

half4 main(float2 coord) {
    float2 p = coord - extent;
    float inner = max(0.5, band.y);
    float width = max(0.75, band.x);
    float reach = max(width, inner);
    float2 gap = extent - abs(p);
    if (min(gap.x, gap.y) > reach &&
        (gap.x > max(max(glassTL.x, glassTR.x), max(glassBL.x, glassBR.x)) ||
         gap.y > max(max(glassTL.y, glassTR.y), max(glassBL.y, glassBR.y)))) return half4(0.0);
    float3 field = glassField(p, extent);
    float d = field.x;
    if (d <= -reach || d >= 0.5) return half4(0.0);
    float strip = smoothstep(-width, 1.0 - width, d);
    float3 rgb = tint.rgb * (tint.a * strip * strip);
    float tilt = clamp(1.0 + d / inner, 0.0, 1.0);
    float lift = smoothstep(-inner, 0.0, d);
    float3 n = float3(field.yz * tilt * inner, -sqrt(max(0.0, inner * inner - lift * lift)));
    n /= max(length(n), 0.0001);
    rgb += rgbA * rimLight(n, lightA, -1.0) + rgbB * rimLight(n, lightB, 1.0);
    rgb *= opacity * clamp(0.5 - d, 0.0, 1.0);
    return half4(half3(rgb), half(clamp(max(max(rgb.r, rgb.g), rgb.b), 0.0, 1.0)));
}
"""

/** Shade only the full-resolution vector stroke. No extra layer or background read. */
fun DrawScope.drawFusionRim(
    contour: GlassFusionContour,
    outline: Outline,
    dark: Boolean,
    opacity: Float,
    widthPx: Float,
    quality: GlassQualityTier,
) {
    if (opacity <= 0f || contour.body.isEmpty || widthPx <= 0f) return
    val stroke = Stroke(widthPx)
    val base = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.14f)
    if (!quality.allowsRefraction || !isRuntimeShaderSupported()) {
        drawOutline(outline, color = base, alpha = opacity, style = stroke)
        return
    }
    val shader = rimShaders.obtainRuntimeShader("BiliPaiFusionRim", FUSION_RIM_AGSL)
    contour.bind(shader, 1f)
    shader.setFloatUniform("rimBase", base.red, base.green, base.blue, base.alpha)
    shader.setFloatUniform("opacity", opacity)
    drawOutline(outline, brush = shader.asBrush(), style = stroke)
}

private const val FUSION_RIM_AGSL = """
$GLASS_FUSION_AGSL
uniform float4 rimBase;
uniform float opacity;

half4 main(float2 coord) {
    float3 field = fusionField(coord);
    float lit = max(dot(field.yz, float2(-0.6, -0.8)), 0.0);
    float glint = lit * lit * 0.22;
    float alpha = rimBase.a * (1.0 - glint) + glint;
    float3 color = rimBase.rgb * (rimBase.a * (1.0 - glint)) + float3(glint);
    return half4(half3(color * opacity), half(alpha * opacity));
}
"""
