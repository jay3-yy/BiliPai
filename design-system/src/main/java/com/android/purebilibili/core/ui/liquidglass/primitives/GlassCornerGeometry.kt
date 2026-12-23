// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

// Modified for BiliPai: glass-only contours with fixed default extension.
package com.android.purebilibili.core.ui.liquidglass.primitives

import androidx.compose.ui.geometry.Rect
import com.android.purebilibili.core.ui.effect.LiquidLensEdgePull
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.math.abs
import kotlin.math.expm1
import kotlin.math.ln1p
import kotlin.math.pow

private const val GLASS_CORNER_EXTENSION = 1.1f

// Distance from either rectangle edge to the 45° point on a unit-radius circular corner.
private const val CIRCULAR_DIAGONAL_INSET = 0.29289323f

private const val LN_HALF = -0.6931472f
private const val HALF_CORNER_SEGMENTS = 3
private const val HALF_CORNER_POINT_COUNT = HALF_CORNER_SEGMENTS * 3 + 1
private const val CORNER_POINT_COUNT = HALF_CORNER_SEGMENTS * 2 * 3 + 1
private const val ANCHOR_COUNT = HALF_CORNER_SEGMENTS * 2 + 1
private const val FLOAT_ULP_SCALE = 1.1920929e-7f
private const val FLOAT_MIN_NORMAL = 1.1754944e-38f

/**
 * Reuse buffers and the last normalized contour across matching corners and animation frames.
 */
private class SquirclePathScratch {
    val px = FloatArray(CORNER_POINT_COUNT)
    val py = FloatArray(CORNER_POINT_COUNT)
    val hull = IntArray(CORNER_POINT_COUNT)
    val unitX = FloatArray(CORNER_POINT_COUNT)
    val unitY = FloatArray(CORNER_POINT_COUNT)
    var cachedSmoothingX = Float.NaN
    var cachedSmoothingY = Float.NaN

    fun ensureUnitCorner(smoothingX: Float, smoothingY: Float) {
        if (smoothingX == cachedSmoothingX && smoothingY == cachedSmoothingY) return
        val ex = 2f + smoothingX
        val ey = 2f + smoothingY
        val midInsetX = -expm1(LN_HALF / ex)
        val midInsetY = if (smoothingX == smoothingY) midInsetX else -expm1(LN_HALF / ey)

        writeUnitCornerHalf(
            smoothing = smoothingX,
            exponent = ex,
            otherExponent = ey,
            end = 1f - midInsetX,
            midInset = midInsetX,
            otherMidInset = midInsetY,
            forward = true,
            unitX = unitX,
            unitY = unitY,
        )
        if (smoothingX == smoothingY) {
            for (i in 0 until HALF_CORNER_POINT_COUNT - 1) {
                val mirror = CORNER_POINT_COUNT - 1 - i
                unitX[mirror] = unitY[i]
                unitY[mirror] = unitX[i]
            }
        } else {
            writeUnitCornerHalf(
                smoothing = smoothingY,
                exponent = ey,
                otherExponent = ex,
                end = 1f - midInsetY,
                midInset = midInsetY,
                otherMidInset = midInsetX,
                forward = false,
                unitX = unitX,
                unitY = unitY,
            )
        }
        cachedSmoothingX = smoothingX
        cachedSmoothingY = smoothingY
    }
}

@OptIn(ExperimentalAtomicApi::class)
private val scratchSlot = AtomicReference<SquirclePathScratch?>(SquirclePathScratch())

private fun sanitizeCornerPx(px: Float, limit: Float): Float = if (px > 0f) px.coerceAtMost(limit) else 0f

internal data class SquircleCorner(
    val radius: Float,
    val width: Float,
    val height: Float,
    val smoothingX: Float,
    val smoothingY: Float,
) {
    companion object {
        val Empty = SquircleCorner(0f, 0f, 0f, 0f, 0f)
    }
}

internal class GlassCornerGeometry(
    val width: Float,
    val height: Float,
    topLeftRadius: Float,
    topRightRadius: Float,
    bottomRightRadius: Float,
    bottomLeftRadius: Float,
) {
    private val scale = GLASS_CORNER_EXTENSION
    private val halfWidth = width * 0.5f
    private val halfHeight = height * 0.5f

    val topLeft: SquircleCorner
    val topRight: SquircleCorner
    val bottomRight: SquircleCorner
    val bottomLeft: SquircleCorner

    init {
        val halfMin = minOf(halfWidth, halfHeight)
        val tl = sanitizeCornerPx(topLeftRadius, halfMin)
        val tr = sanitizeCornerPx(topRightRadius, halfMin)
        val br = sanitizeCornerPx(bottomRightRadius, halfMin)
        val bl = sanitizeCornerPx(bottomLeftRadius, halfMin)
        val smoothing = smoothingForScale(scale)
        topLeft = resolveCorner(tl, smoothing)
        topRight = if (tr == tl) topLeft else resolveCorner(tr, smoothing)
        bottomRight = if (br == tl) topLeft else resolveCorner(br, smoothing)
        bottomLeft = if (bl == tl) topLeft else resolveCorner(bl, smoothing)
    }

    private fun resolveCorner(radius: Float, smoothing: Float): SquircleCorner {
        if (radius == 0f) return SquircleCorner.Empty
        val desiredSpan = radius * scale
        // Keep half the room between each circular tangent and the middle of its edge.
        // At a capsule tip the short-axis span reaches the midpoint with a quadratic term.
        val x = glassCornerSpan(halfWidth, radius)
        val y = glassCornerSpan(halfHeight, radius)
        val smoothingX = if (x == desiredSpan) smoothing else smoothingForScale(x / radius)
        val smoothingY = when (y) {
            x -> smoothingX
            desiredSpan -> smoothing
            else -> smoothingForScale(y / radius)
        }
        return SquircleCorner(
            radius = radius,
            width = x,
            height = y,
            smoothingX = smoothingX,
            smoothingY = smoothingY,
        )
    }

    fun addPath(path: Path, pull: LiquidLensEdgePull? = null) {
        val w = width
        val h = height
        val tl = topLeft
        val tr = topRight
        val br = bottomRight
        val bl = bottomLeft
        @OptIn(ExperimentalAtomicApi::class)
        val scratch = scratchSlot.exchange(null) ?: SquirclePathScratch()
        try {
            path.moveTo(tl.width, 0f)
            path.lineTo(w - tr.width, 0f)
            path.addCorner(tr, ox = w, oy = 0f, sx = -tr.width, sy = tr.height, horizontalFirst = true, scratch)
            if (pull != null && pull.depth < 0f) path.addPulledSide(w, pull, pull.halfSpan)
            path.lineTo(w, h - br.height)
            path.addCorner(br, ox = w, oy = h, sx = -br.width, sy = -br.height, horizontalFirst = false, scratch)
            path.lineTo(bl.width, h)
            path.addCorner(bl, ox = 0f, oy = h, sx = bl.width, sy = -bl.height, horizontalFirst = true, scratch)
            if (pull != null && pull.depth > 0f) path.addPulledSide(0f, pull, -pull.halfSpan)
            path.lineTo(0f, tl.height)
            path.addCorner(tl, ox = 0f, oy = 0f, sx = tl.width, sy = tl.height, horizontalFirst = false, scratch)
            path.close()
        } finally {
            @OptIn(ExperimentalAtomicApi::class)
            scratchSlot.store(scratch)
        }
    }
}

// Set each term of the implicit contour to 1/2 at the circular corner's 45° point.
private fun smoothingForScale(scale: Float): Float = if (scale > 1f) {
    (LN_HALF / ln1p(-CIRCULAR_DIAGONAL_INSET / scale) - 2f).coerceAtLeast(0f)
} else {
    0f
}

/**
 * Maps the cached normalized 6-cubic G1 contour onto the outer rectangle vertex `(ox, oy)` so
 * straight-edge endpoints experience zero cancellation, then projects sub-ULP Float32 rounding
 * jitter onto the clockwise convex hull required by Skia's zero-tolerance `Path.isConvex`.
 */
private fun Path.addCorner(
    corner: SquircleCorner,
    ox: Float,
    oy: Float,
    sx: Float,
    sy: Float,
    horizontalFirst: Boolean,
    scratch: SquirclePathScratch,
) {
    if (corner.width == 0f) return
    scratch.ensureUnitCorner(corner.smoothingX, corner.smoothingY)
    val unitX = scratch.unitX
    val unitY = scratch.unitY
    val px = scratch.px
    val py = scratch.py
    if (horizontalFirst) {
        for (i in 0 until CORNER_POINT_COUNT) {
            px[i] = ox + sx * unitX[i]
            py[i] = oy + sy * unitY[i]
        }
    } else {
        for (i in 0 until CORNER_POINT_COUNT) {
            val src = CORNER_POINT_COUNT - 1 - i
            px[i] = ox + sx * unitX[src]
            py[i] = oy + sy * unitY[src]
        }
    }
    enforceConvexCorner(px, py, scratch.hull)
    for (i in 1 until CORNER_POINT_COUNT step 3) {
        cubicTo(px[i], py[i], px[i + 1], py[i + 1], px[i + 2], py[i + 2])
    }
}

/**
 * Evaluates one 45° normalized half-corner from its straight edge (`u = 0`) to the shared diagonal
 * midpoint into `(unitX, unitY)` ordered from the horizontal tangent `(1, 0)` to `(0, 1)`.
 */
private fun writeUnitCornerHalf(
    smoothing: Float,
    exponent: Float,
    otherExponent: Float,
    end: Float,
    midInset: Float,
    otherMidInset: Float,
    forward: Boolean,
    unitX: FloatArray,
    unitY: FloatArray,
) {
    fun setUnit(halfIndex: Int, alongInset: Float, edgeInset: Float) {
        if (forward) {
            unitX[halfIndex] = alongInset
            unitY[halfIndex] = edgeInset
        } else {
            val target = CORNER_POINT_COUNT - 1 - halfIndex
            unitX[target] = edgeInset
            unitY[target] = alongInset
        }
    }

    setUnit(0, alongInset = 1f, edgeInset = 0f)
    var q = 0f
    var inset = 0f
    var slope = 0f
    for (step in 1..HALF_CORNER_SEGMENTS) {
        val isMid = step == HALF_CORNER_SEGMENTS
        val nextQ = if (isMid) end else end * (step.toFloat() / HALF_CORNER_SEGMENTS)
        val nextInset = if (isMid) otherMidInset else cornerInset(nextQ, exponent, otherExponent)
        val nextSlope = cornerInsetSlope(nextQ, nextInset, exponent, otherExponent)
        val u1: Float
        val d1: Float
        val u2: Float
        val d2: Float
        if (step == 1 && smoothing > 0f) {
            val joinU = if (nextSlope > 0f) (nextQ - nextInset / nextSlope).coerceIn(0f, nextQ) else nextQ * (2f / 3f)
            val midD = nextInset * 0.125f
            val exactMidU = if (midD > 0f) (-expm1(otherExponent * ln1p(-midD))).pow(1f / exponent) else 0f
            u1 = ((8f * exactMidU - nextQ) / 3f - joinU).coerceIn(0f, joinU)
            d1 = 0f
            u2 = joinU
            d2 = 0f
        } else {
            val handle = (nextQ - q) / 3f
            val apexU = if (nextSlope > slope) {
                ((nextInset - inset + slope * q - nextSlope * nextQ) / (slope - nextSlope)).coerceIn(q, nextQ)
            } else {
                (q + nextQ) * 0.5f
            }
            val h1 = minOf(handle, apexU - q)
            val h2 = minOf(handle, nextQ - apexU)
            u1 = q + h1
            d1 = (inset + h1 * slope).coerceIn(inset, nextInset)
            u2 = nextQ - h2
            d2 = (nextInset - h2 * nextSlope).coerceIn(inset, nextInset)
        }
        val base = (step - 1) * 3
        setUnit(base + 1, 1f - u1, d1)
        setUnit(base + 2, 1f - u2, d2)
        if (!isMid) {
            setUnit(base + 3, 1f - nextQ, nextInset)
        } else if (forward) {
            setUnit(base + 3, midInset, nextInset)
        }
        q = nextQ
        inset = nextInset
        slope = nextSlope
    }
}

/**
 * Repairs Float32 rounding at collinear G1 joins so every distinct consecutive triple turns strictly
 * clockwise (or stays collinear on an axis-aligned rectangle edge), guaranteeing `Path.isConvex`
 * across FMA and non-FMA pipelines while preserving corner anchors by adjusting neighboring handles.
 */
private fun enforceConvexCorner(
    px: FloatArray,
    py: FloatArray,
    hull: IntArray,
) {
    val last = CORNER_POINT_COUNT - 1
    val xAsc = px[last] >= px[0]
    val yAsc = py[last] >= py[0]
    for (i in 1 until last) {
        px[i] = if (xAsc) px[i].coerceIn(px[i - 1], px[last]) else px[i].coerceIn(px[last], px[i - 1])
        py[i] = if (yAsc) py[i].coerceIn(py[i - 1], py[last]) else py[i].coerceIn(py[last], py[i - 1])
    }

    enforceAnchorHull(px, py, hull)

    repeat(CORNER_POINT_COUNT) {
        var m = 0
        for (i in 0..last) {
            if (m > 0 && px[i] == px[hull[m - 1]] && py[i] == py[hull[m - 1]]) {
                if (i % 3 == 0) hull[m - 1] = i
                continue
            }
            hull[m++] = i
        }

        var collapsed = false
        var k = 0
        while (k <= m - 3) {
            val a = hull[k]
            val b = hull[k + 1]
            val c = hull[k + 2]
            if (isConvexTurn(px[a], py[a], px[b], py[b], px[c], py[c])) {
                k++
                continue
            }
            if (b % 3 == 0) {
                val fixed = (a % 3 != 0 && pullHandleInward(px, py, hull, m, k, beforeAnchor = true)) ||
                    (c % 3 != 0 && pullHandleInward(px, py, hull, m, k + 2, beforeAnchor = false))
                if (fixed) {
                    k++
                    continue
                }
                when {
                    a % 3 != 0 -> replaceHandle(px, py, a, px[b], py[b])

                    c % 3 != 0 -> replaceHandle(px, py, c, px[b], py[b])

                    else -> {
                        for (idx in (a + 1) until c) {
                            px[idx] = px[a]
                            py[idx] = py[a]
                        }
                    }
                }
            } else {
                val segStart = (b / 3) * 3
                val anchorIdx = if (b - segStart == 1) segStart else segStart + 3
                replaceHandle(px, py, b, px[anchorIdx], py[anchorIdx])
            }
            collapsed = true
            break
        }
        if (!collapsed) return
    }
}

/**
 * Projects the 7 anchors onto their clockwise convex hull while tracking duplicate-anchor spans in
 * `hull[0 until n]` (start) and `hull[ANCHOR_COUNT until ANCHOR_COUNT + n]` (end), so coinciding
 * neighbor anchors under Float32 quantization never flatten adjacent valid segments.
 */
private fun enforceAnchorHull(px: FloatArray, py: FloatArray, hull: IntArray) {
    val last = CORNER_POINT_COUNT - 1
    var n = 0
    for (a in 0..last step 3) {
        val xi = px[a]
        val yi = py[a]
        if (n > 0 && xi == px[hull[n - 1]] && yi == py[hull[n - 1]]) {
            hull[ANCHOR_COUNT + n - 1] = a
            continue
        }
        while (n >= 2 && !isConvexTurn(px[hull[n - 2]], py[hull[n - 2]], px[hull[n - 1]], py[hull[n - 1]], xi, yi)) {
            n--
        }
        hull[n] = a
        hull[ANCHOR_COUNT + n] = a
        n++
    }
    for (i in 0 until n - 1) {
        val curEnd = hull[ANCHOR_COUNT + i]
        val nxtStart = hull[i + 1]
        if (nxtStart > curEnd + 3) {
            val cx = px[curEnd]
            val cy = py[curEnd]
            for (j in (curEnd + 1) until nxtStart) {
                px[j] = cx
                py[j] = cy
            }
        }
    }
}

/**
 * Slides handle at [hPos] minimally toward its in-segment neighbor using the closed-form root of
 * the linear turn cross-product `c0 + rate * t > 0` and local Float32 ULP step size, keeping
 * `hull[0 until m]` deduplicated so the caller can continue fixing subsequent anchors in one pass.
 */
private fun pullHandleInward(
    px: FloatArray,
    py: FloatArray,
    hull: IntArray,
    m: Int,
    hPos: Int,
    beforeAnchor: Boolean,
): Boolean {
    val dir = if (beforeAnchor) -1 else 1
    val tPos = hPos + dir
    if (tPos !in 0 until m) return false
    val oPos = hPos + dir * 2
    val h = hull[hPos]
    val target = hull[tPos]
    val anchor = hull[hPos - dir]
    val other = hull[hPos - dir * 2]
    val outer = if (oPos in 0 until m) hull[oPos] else -1
    val hx = px[h]
    val hy = py[h]
    val tx = px[target]
    val ty = py[target]
    val ax = px[anchor]
    val ay = py[anchor]
    val ox = px[other]
    val oy = py[other]

    val vx = ox - ax
    val vy = oy - ay
    val sign = -dir.toFloat()
    val dx = tx - hx
    val dy = ty - hy
    val rate = sign * (-dx * vy + dy * vx)
    if (!(rate > 0f)) return false
    val c0 = sign * ((ax - hx) * vy - (ay - hy) * vx)
    val tCross = if (c0 < 0f) -c0 / rate else 0f
    if (!(tCross < 1f)) return false

    fun valid(qx: Float, qy: Float): Boolean {
        if ((qx == tx && qy == ty) || (qx == ax && qy == ay)) return false
        return if (beforeAnchor) {
            (outer < 0 || isConvexTurn(px[outer], py[outer], tx, ty, qx, qy)) &&
                isConvexTurn(tx, ty, qx, qy, ax, ay) &&
                isConvexTurn(qx, qy, ax, ay, ox, oy)
        } else {
            isConvexTurn(ox, oy, ax, ay, qx, qy) &&
                isConvexTurn(ax, ay, qx, qy, tx, ty) &&
                (outer < 0 || isConvexTurn(qx, qy, tx, ty, px[outer], py[outer]))
        }
    }

    fun lerpClamped(a: Float, b: Float, t: Float): Float {
        val v = a + (b - a) * t
        return if (a <= b) v.coerceIn(a, b) else v.coerceIn(b, a)
    }

    val absDx = abs(dx)
    val absDy = abs(dy)
    val ulpX = if (absDx > 0f) maxOf(abs(hx) * FLOAT_ULP_SCALE, FLOAT_MIN_NORMAL) / absDx else Float.POSITIVE_INFINITY
    val ulpY = if (absDy > 0f) maxOf(abs(hy) * FLOAT_ULP_SCALE, FLOAT_MIN_NORMAL) / absDy else Float.POSITIVE_INFINITY
    var lo = 0f
    var hi = 1f
    var bestX = Float.NaN
    var bestY = Float.NaN
    var t = maxOf(tCross * 0.5f, minOf(minOf(ulpX, ulpY) * 0.5f, 0.25f), 1e-7f)
    var found = false
    while (t < 1f) {
        val qx = lerpClamped(hx, tx, t)
        val qy = lerpClamped(hy, ty, t)
        if (valid(qx, qy)) {
            hi = t
            bestX = qx
            bestY = qy
            found = true
            break
        }
        if (qx == tx && qy == ty) break
        lo = t
        val nextT = if (t < 0.5f) t * 2f else (t + 1f) * 0.5f
        if (nextT <= t) break
        t = nextT
    }
    if (!found) return false

    repeat(3) {
        val mid = (lo + hi) * 0.5f
        if (mid <= lo || mid >= hi) return@repeat
        val qx = lerpClamped(hx, tx, mid)
        val qy = lerpClamped(hy, ty, mid)
        if (valid(qx, qy)) {
            hi = mid
            bestX = qx
            bestY = qy
        } else {
            lo = mid
        }
    }
    replaceHandle(px, py, h, bestX, bestY)
    return true
}

private fun replaceHandle(px: FloatArray, py: FloatArray, h: Int, newX: Float, newY: Float) {
    val hx = px[h]
    val hy = py[h]
    val segStart = (h / 3) * 3
    for (idx in (segStart + 1)..(segStart + 2)) {
        if (px[idx] == hx && py[idx] == hy) {
            px[idx] = newX
            py[idx] = newY
        }
    }
}

private fun isConvexTurn(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float): Boolean {
    if ((ay == by && by == cy) || (ax == bx && bx == cx)) return true
    val dx1 = bx - ax
    val dy1 = by - ay
    val dx2 = cx - bx
    val dy2 = cy - by
    return dx1 * dy2 - dy1 * dx2 > 0f
}

// The shared contour is qx^ex + qy^ey = 1. Evaluating inset = 1 - qy via expm1/ln1p preserves full
// mantissa precision near q = 0 where 1f - q.pow(ex) would suffer catastrophic cancellation.
private fun cornerInset(q: Float, exponent: Float, otherExponent: Float): Float = if (q <= 0f) 0f else -expm1(ln1p(-q.pow(exponent)) / otherExponent)

private fun cornerInsetSlope(q: Float, inset: Float, exponent: Float, otherExponent: Float): Float = if (q <= 0f) 0f else exponent * q.pow(exponent - 1f) / (otherExponent * (1f - inset).pow(otherExponent - 1f))

/** Rebuild a local contour in a caller-owned path, keeping any edge pull in window coordinates. */
fun Path.setGlassRoundRect(bounds: Rect, radius: Float, pull: LiquidLensEdgePull? = null) {
    rewind()
    if (bounds.isEmpty) return
    val geometry = GlassCornerGeometry(bounds.width, bounds.height, radius, radius, radius, radius)
    geometry.addPath(this, pull?.copy(centerY = pull.centerY - bounds.top))
    translate(bounds.topLeft)
}

fun glassVerticalCornerSpan(bounds: Rect, radius: Float): Float {
    if (bounds.isEmpty) return 0f
    val r = radius.coerceIn(0f, bounds.minDimension * 0.5f)
    return glassCornerSpan(bounds.height * 0.5f, r)
}

private fun glassCornerSpan(halfExtent: Float, radius: Float): Float =
    minOf(radius * GLASS_CORNER_EXTENSION, radius + (halfExtent - radius) * 0.5f)

private fun Path.addPulledSide(x: Float, pull: LiquidLensEdgePull, h: Float) {
    val y = pull.centerY
    val tip = x + pull.depth
    lineTo(x, y - h)
    cubicTo(x, y - h * 2f / 3f, tip, y - h / 3f, tip, y)
    cubicTo(tip, y + h / 3f, x, y + h * 2f / 3f, x, y + h)
}

/** Resolve physical corners in screen space before undoing a transition layer's scale. */
fun scaledGlassOutline(
    width: Float, height: Float,
    topLeft: Float, topRight: Float, bottomRight: Float, bottomLeft: Float,
    scaleX: Float = 1f, scaleY: Float = 1f,
): Outline {
    if (width <= 0f || height <= 0f) return Outline.Rectangle(Rect.Zero)
    val path = Path()
    GlassCornerGeometry(width, height, topLeft, topRight, bottomRight, bottomLeft).addPath(path)
    if (scaleX != 1f || scaleY != 1f) path.transform(Matrix().apply { scale(1f / scaleX, 1f / scaleY) })
    return Outline.Generic(path)
}
