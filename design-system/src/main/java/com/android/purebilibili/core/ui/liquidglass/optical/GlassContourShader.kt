package com.android.purebilibili.core.ui.liquidglass.optical

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleRectShape
import com.android.purebilibili.core.ui.liquidglass.primitives.GlassContour
import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCornerGeometry
import com.android.purebilibili.core.ui.liquidglass.primitives.SquircleCorner
import top.yukonga.miuix.kmp.material.RuntimeShader

/** Only keep numbers. A moving track lens can reuse its profile across translations. */
private val lastGeometry = ThreadLocal<GlassCornerGeometry>()

internal fun Shape.glassGeometry(size: Size, direction: LayoutDirection, density: Density): GlassCornerGeometry? {
    if (size.isEmpty()) return null
    val limit = size.minDimension * 0.5f
    val tl: Float
    val tr: Float
    val br: Float
    val bl: Float
    when (this) {
        is GlassCapsuleRectShape -> {
            tl = limit
            tr = limit
            br = limit
            bl = limit
        }
        is GlassContour -> {
            val ltr = direction == LayoutDirection.Ltr
            val leftTop = (if (ltr) topStart else topEnd).toPx(size, density)
            val rightTop = (if (ltr) topEnd else topStart).toPx(size, density)
            val leftBottom = (if (ltr) bottomStart else bottomEnd).toPx(size, density)
            val rightBottom = (if (ltr) bottomEnd else bottomStart).toPx(size, density)
            // Match CornerBasedShape normalization before applying the contour's half-size cap.
            val leftScale = size.minDimension / maxOf(size.minDimension, leftTop + leftBottom)
            val rightScale = size.minDimension / maxOf(size.minDimension, rightTop + rightBottom)
            tl = minOf(limit, leftTop * leftScale)
            tr = minOf(limit, rightTop * rightScale)
            br = minOf(limit, rightBottom * rightScale)
            bl = minOf(limit, leftBottom * leftScale)
        }
        else -> return null
    }
    val cached = lastGeometry.get()
    if (cached != null && cached.width == size.width && cached.height == size.height &&
        cached.topLeft.radius == tl && cached.topRight.radius == tr &&
        cached.bottomRight.radius == br && cached.bottomLeft.radius == bl
    ) return cached
    return GlassCornerGeometry(size.width, size.height, tl, tr, br, bl).also { lastGeometry.set(it) }
}

internal fun RuntimeShader.setGlassGeometry(geometry: GlassCornerGeometry?, scale: Float) {
    // Zero exponent selects the original circular lens, including after a cached shader was reused.
    if (geometry == null) {
        setFloatUniform("glassTL", 0f, 0f, 0f, 0f)
        return
    }
    setCorner("glassTL", geometry.topLeft, scale)
    setCorner("glassTR", geometry.topRight, scale)
    setCorner("glassBR", geometry.bottomRight, scale)
    setCorner("glassBL", geometry.bottomLeft, scale)
}

internal fun RuntimeShader.setCorner(name: String, corner: SquircleCorner, scale: Float) {
    setFloatUniform(name, corner.width / scale, corner.height / scale, 2f + corner.smoothingX, 2f + corner.smoothingY)
}

// xy = corner spans in shader pixels, zw = independent superellipse powers.
// Field x is local signed distance, yz the outward unit normal. Straight edges skip pow().
internal const val GLASS_CORNER_AGSL = """
float3 glassCornerField(float2 p, float2 extent, float4 c) {
    float2 edge = abs(p) - extent;
    float2 q = edge + c.xy;
    if (min(q.x, q.y) <= 0.0 || min(c.x, c.y) <= 0.0) {
        return edge.x > edge.y ? float3(edge.x, sign(p.x), 0.0) : float3(edge.y, 0.0, sign(p.y));
    }
    if (c.z == 2.0 && c.w == 2.0 && c.x == c.y) {
        float len = length(q);
        return float3(len - c.x, sign(p) * q / max(len, 0.000001));
    }
    // Project in power coordinates onto u.x^ex + u.y^ey = 1. Projecting first
    // keeps the normal finite inside the bend and matches both straight tangents.
    float2 terms = pow(q / c.xy, c.zw);
    float sum = terms.x + terms.y;
    if (sum <= 1e-10) return float3(max(edge.x, edge.y), 0.0, 0.0);
    float2 weights = terms / sum;
    float2 boundary = c.xy * pow(weights, float2(1.0) / c.zw);
    float2 g = c.zw * weights / max(boundary, float2(0.000001));
    float2 n = g / max(length(g), 0.000001);
    float d = dot(q - boundary, n);
    return float3(d, sign(p) * n);
}

"""

internal const val GLASS_CONTOUR_AGSL = """
$GLASS_CORNER_AGSL
uniform float4 glassTL;
uniform float4 glassTR;
uniform float4 glassBR;
uniform float4 glassBL;

float3 glassField(float2 p, float2 extent) {
    float4 c = p.y < 0.0 ? (p.x < 0.0 ? glassTL : glassTR) : (p.x < 0.0 ? glassBL : glassBR);
    return glassCornerField(p, extent, c);
}

float2 glassRefraction(float2 p, float2 normal, float depth) {
    if (depth > 0.0) normal += depth * p / max(length(p), 0.0001);
    return normal / max(length(normal), 0.0001);
}
"""
