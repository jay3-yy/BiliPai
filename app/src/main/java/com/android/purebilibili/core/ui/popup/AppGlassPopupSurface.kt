package com.android.purebilibili.core.ui.popup

import com.android.purebilibili.core.ui.liquidglass.optical.GlassFusionContour
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

internal fun popupUnionBounds(a: Rect, b: Rect): Rect = Rect(
    min(a.left, b.left), min(a.top, b.top), max(a.right, b.right), max(a.bottom, b.bottom),
)

internal fun glassPopupSurfaceBounds(card: Rect, anchor: Rect, density: Float): Rect {
    val bounds = if (anchor.isEmpty) card else popupUnionBounds(card, anchor)
    val dragEnvelope = card.minDimension * 7f / 32f * 1.35f + 32f * density
    // 两侧各预留最大拉伸增量与有界位移，强拖拽时不裁断磨砂和边缘。
    val expanded = bounds.inflate(max(dragEnvelope, 32f * density + (card.width + card.height) * 0.25f))
    return Rect(floor(expanded.left), floor(expanded.top), ceil(expanded.right), ceil(expanded.bottom))
}

internal fun AppGlassPopupFrame.popupContour(origin: Offset): GlassFusionContour =
    GlassFusionContour(
        body = rect.translate(-origin),
        radius = radius,
        source = sourceRect?.takeUnless { it.isEmpty }?.translate(-origin),
        blend = surfaceBlend,
    )

/** 同一帧的联合轮廓供采样、描边和阴影复用；稳态不执行等值线采样。 */
internal class PopupSurfaceOutlineCache {
    private var previous: AppGlassPopupFrame? = null
    private var previousOrigin = Offset.Unspecified
    private var previousDensity = 0f
    private var cachedGeometry: GlassFusionContour? = null
    private var outlinedGeometry: GlassFusionContour? = null
    private var outline: Outline = Outline.Rectangle(Rect.Zero)
    private var field = FloatArray(0)
    private var linkA = IntArray(0)
    private var linkB = IntArray(0)
    private var pointX = FloatArray(0)
    private var pointY = FloatArray(0)
    private var visited = BooleanArray(0)
    private val crossing = IntArray(4)

    fun geometry(frame: AppGlassPopupFrame, origin: Offset): GlassFusionContour {
        val before = previous
        if (before != null && before.rect == frame.rect && before.radius == frame.radius &&
            before.sourceRect == frame.sourceRect && before.surfaceBlend == frame.surfaceBlend &&
            previousOrigin == origin
        ) return requireNotNull(cachedGeometry)
        previous = frame
        previousOrigin = origin
        return frame.popupContour(origin).also { cachedGeometry = it }
    }

    fun outline(frame: AppGlassPopupFrame, origin: Offset, density: Float): Outline {
        val geometry = geometry(frame, origin)
        if (geometry === outlinedGeometry && previousDensity == density) return outline
        val source = geometry.source
        val inner = geometry.body.deflate(geometry.radius + geometry.blend)
        val contained = source == null || (!inner.isEmpty && source.left >= inner.left &&
            source.right <= inner.right && source.top >= inner.top && source.bottom <= inner.bottom)
        outline = when {
            geometry.body.isEmpty -> Outline.Rectangle(Rect.Zero)
            contained -> Outline.Generic(geometry.bodyPath())
            else -> Outline.Generic(contour(geometry, density))
        }
        outlinedGeometry = geometry
        previousDensity = density
        return outline
    }

    private fun connect(a: Int, b: Int) {
        if (linkA[a] < 0) linkA[a] = b else linkB[a] = b
        if (linkA[b] < 0) linkA[b] = a else linkB[b] = a
    }

    private fun crosses(id: Int, a: Float, b: Float, ax: Float, ay: Float, bx: Float, by: Float): Boolean {
        if ((a < 0f) == (b < 0f)) return false
        val t = (a / (a - b)).coerceIn(0f, 1f)
        pointX[id] = ax + (bx - ax) * t
        pointY[id] = ay + (by - ay) * t
        return true
    }

    private fun contour(geometry: GlassFusionContour, density: Float): Path {
        val bounds = popupUnionBounds(geometry.body, requireNotNull(geometry.source)).inflate(geometry.blend / 4f + density * 2f)
        // 64 档网格在 ~250ms 融合动画下轮廓误差 < 0.5dp（叠加 0.7dp 描边不可辨），采样量降约 55%。
        val step = max(2f * density, max(bounds.width, bounds.height) / 64f)
        val nx = ceil(bounds.width / step).toInt().coerceAtLeast(2)
        val ny = ceil(bounds.height / step).toInt().coerceAtLeast(2)
        val dx = bounds.width / nx
        val dy = bounds.height / ny
        val stride = nx + 1
        val horizontal = nx * (ny + 1)
        val edges = horizontal + (nx + 1) * ny
        val samples = stride * (ny + 1)
        if (field.size < samples) field = FloatArray(samples)
        if (linkA.size < edges) {
            linkA = IntArray(edges)
            linkB = IntArray(edges)
            pointX = FloatArray(edges)
            pointY = FloatArray(edges)
            visited = BooleanArray(edges)
        }
        linkA.fill(-1, 0, edges)
        linkB.fill(-1, 0, edges)
        visited.fill(false, 0, edges)
        for (y in 0..ny) for (x in 0..nx) {
            field[y * stride + x] = geometry.distance(bounds.left + x * dx, bounds.top + y * dy, step)
        }
        for (y in 0 until ny) for (x in 0 until nx) {
            val tl = field[y * stride + x]
            val tr = field[y * stride + x + 1]
            val bl = field[(y + 1) * stride + x]
            val br = field[(y + 1) * stride + x + 1]
            var count = 0
            val left = bounds.left + x * dx
            val top = bounds.top + y * dy
            val topEdge = y * nx + x
            val rightEdge = horizontal + y * stride + x + 1
            val bottomEdge = (y + 1) * nx + x
            val leftEdge = horizontal + y * stride + x
            if (crosses(topEdge, tl, tr, left, top, left + dx, top)) crossing[count++] = topEdge
            if (crosses(rightEdge, tr, br, left + dx, top, left + dx, top + dy)) crossing[count++] = rightEdge
            if (crosses(bottomEdge, bl, br, left, top + dy, left + dx, top + dy)) crossing[count++] = bottomEdge
            if (crosses(leftEdge, tl, bl, left, top, left, top + dy)) crossing[count++] = leftEdge
            if (count == 2) connect(crossing[0], crossing[1])
            if (count == 4) {
                val centerInside = (tl + tr + bl + br) < 0f
                if ((tl < 0f) == centerInside) {
                    connect(crossing[0], crossing[1])
                    connect(crossing[2], crossing[3])
                } else {
                    connect(crossing[0], crossing[3])
                    connect(crossing[1], crossing[2])
                }
            }
        }
        return Path().apply {
            for (start in 0 until edges) {
                if (visited[start] || linkA[start] < 0) continue
                moveTo(pointX[start], pointY[start])
                var previousEdge = -1
                var current = start
                var remaining = edges
                do {
                    visited[current] = true
                    val next = if (linkA[current] != previousEdge) linkA[current] else linkB[current]
                    if (next < 0) break
                    previousEdge = current
                    current = next
                    lineTo(pointX[current], pointY[current])
                } while (current != start && !visited[current] && --remaining > 0)
                if (current == start) close()
            }
        }
    }
}
