package com.android.purebilibili.core.ui.liquidglass.optical

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCornerGeometry
import com.android.purebilibili.core.ui.liquidglass.primitives.SquircleCorner
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt
import top.yukonga.miuix.kmp.material.RuntimeShader

/** All coordinates are local to the fixed popup envelope, in full-resolution pixels. */
class GlassFusionContour(
    val body: Rect,
    val radius: Float,
    val source: Rect?,
    val blend: Float,
    val sourceRadius: Float = source?.minDimension?.times(0.5f) ?: 0f,
) {
    internal val primary = GlassCornerGeometry(body.width, body.height, radius, radius, radius, radius)
    private val anchor = source?.let {
        GlassCornerGeometry(it.width, it.height, sourceRadius, sourceRadius, sourceRadius, sourceRadius)
    }

    fun bodyPath(): Path = Path().also {
        primary.addPath(it)
        it.translate(body.topLeft)
    }

    /** Marching squares only needs accurate samples within one cell of the zero contour. */
    fun distance(x: Float, y: Float, cell: Float = Float.POSITIVE_INFINITY): Float {
        val reach = cell + blend * 1.25f
        val a = primary.topLeft.distance(body, x, y, reach)
        if (source == null || anchor == null) return a
        val b = anchor.topLeft.distance(source, x, y, reach)
        if (blend <= 0f) return minOf(a, b)
        val h = (1f - abs(a - b) / blend).coerceAtLeast(0f)
        return minOf(a, b) - h * h * blend * 0.25f
    }

    internal fun bind(shader: RuntimeShader, scale: Float, pad: Float = 0f) {
        shader.setCorner("bodyCorner", primary.topLeft, scale)
        shader.setCorner("anchorCorner", anchor?.topLeft ?: SquircleCorner.Empty, scale)
        shader.setFloatUniform("primaryCenter", body.center.x / scale + pad, body.center.y / scale + pad)
        shader.setFloatUniform("primaryHalfSize", body.width * 0.5f / scale, body.height * 0.5f / scale)
        val rect = source ?: Rect.Zero
        shader.setFloatUniform("sourceCenter", rect.center.x / scale + pad, rect.center.y / scale + pad)
        shader.setFloatUniform("sourceHalfSize", rect.width * 0.5f / scale, rect.height * 0.5f / scale)
        shader.setFloatUniform("smoothBlend", blend / scale)
    }
}

// Use the same power-coordinate projection as glassCornerField, including the two unequal
// exponents at capsule ends. No temporary vectors or geometry are allocated per grid point.
private fun SquircleCorner.distance(rect: Rect, x: Float, y: Float, reach: Float): Float {
    val dx = abs(x - rect.center.x) - rect.width * 0.5f
    val dy = abs(y - rect.center.y) - rect.height * 0.5f
    val edge = maxOf(dx, dy)
    val qx = dx + width
    val qy = dy + height
    if (edge > reach || qx <= 0f || qy <= 0f || radius <= 0f) return edge
    if (smoothingX == 0f && smoothingY == 0f) return sqrt(qx * qx + qy * qy) - radius
    val ex = 2f + smoothingX
    val ey = 2f + smoothingY
    val tx = (qx / width).pow(ex)
    val ty = (qy / height).pow(ey)
    val sum = tx + ty
    if (sum <= 1e-10f) return edge
    val wx = tx / sum
    val wy = ty / sum
    val bx = width * wx.pow(1f / ex)
    val by = height * wy.pow(1f / ey)
    val gx = ex * wx / maxOf(bx, 1e-6f)
    val gy = ey * wy / maxOf(by, 1e-6f)
    return ((qx - bx) * gx + (qy - by) * gy) / maxOf(sqrt(gx * gx + gy * gy), 1e-6f)
}

internal const val GLASS_FUSION_AGSL = """
$GLASS_CORNER_AGSL
uniform float2 primaryCenter;
uniform float2 primaryHalfSize;
uniform float2 sourceCenter;
uniform float2 sourceHalfSize;
uniform float4 bodyCorner;
uniform float4 anchorCorner;
uniform float smoothBlend;

float3 fusionField(float2 pos) {
    float3 a = glassCornerField(pos - primaryCenter, primaryHalfSize, bodyCorner);
    if (min(sourceHalfSize.x, sourceHalfSize.y) <= 0.0) return a;
    float2 offsetB = pos - sourceCenter;
    float2 edgeB = abs(offsetB) - sourceHalfSize;
    if (max(edgeB.x, edgeB.y) >= a.x + smoothBlend) return a;
    float3 b = glassCornerField(offsetB, sourceHalfSize, anchorCorner);
    if (smoothBlend <= 0.0) return a.x < b.x ? a : b;
    float t = clamp(0.5 + 0.5 * (a.x - b.x) / smoothBlend, 0.0, 1.0);
    float d = mix(a.x, b.x, t) - smoothBlend * t * (1.0 - t);
    float2 n = mix(a.yz, b.yz, t);
    return float3(d, n / max(length(n), 0.0001));
}
"""
