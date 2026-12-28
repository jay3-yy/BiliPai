package com.bytedance.danmaku.render.engine.touch

import com.bytedance.danmaku.render.engine.data.DanmakuData
import com.bytedance.danmaku.render.engine.render.draw.DrawItem

internal const val MIN_HIT_SLOP_Y_PX = 6f
internal const val MAX_HIT_SLOP_Y_PX = 24f
internal const val HIT_SLOP_Y_RATIO = 0.35f

internal const val MIN_HIT_SLOP_X_PX = 6f
internal const val MAX_HIT_SLOP_X_PX = 20f
internal const val HIT_SLOP_X_RATIO = 0.25f

internal fun verticalHitSlopPx(itemHeightPx: Float): Float =
    (itemHeightPx.coerceAtLeast(0f) * HIT_SLOP_Y_RATIO).coerceIn(MIN_HIT_SLOP_Y_PX, MAX_HIT_SLOP_Y_PX)

internal fun horizontalHitSlopPx(itemHeightPx: Float): Float =
    (itemHeightPx.coerceAtLeast(0f) * HIT_SLOP_X_RATIO).coerceIn(MIN_HIT_SLOP_X_PX, MAX_HIT_SLOP_X_PX)

/**
 * Evaluates hit proximity for a point against an item's bounding rect:
 * - `0f`: exact hit inside the rect
 * - positive finite value: squared Euclidean distance to the rect within touch slop
 * - `Float.POSITIVE_INFINITY`: outside touch slop or invalid geometry
 */
internal fun danmakuHitDistanceSquared(
    pointX: Float,
    pointY: Float,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
): Float {
    val width = right - left
    val height = bottom - top
    if (width <= 0f || height <= 0f) return Float.POSITIVE_INFINITY
    val dx = when {
        pointX < left -> left - pointX
        pointX > right -> pointX - right
        else -> 0f
    }
    val dy = when {
        pointY < top -> top - pointY
        pointY > bottom -> pointY - bottom
        else -> 0f
    }
    if (dx == 0f && dy == 0f) return 0f
    val slopX = horizontalHitSlopPx(height)
    val slopY = verticalHitSlopPx(height)
    if (dx > slopX || dy > slopY) return Float.POSITIVE_INFINITY
    return dx * dx + dy * dy
}

internal fun drawItemHitDistanceSquared(
    item: DrawItem<DanmakuData>,
    pointX: Float,
    pointY: Float,
): Float {
    if (!item.isVisible) return Float.POSITIVE_INFINITY
    return danmakuHitDistanceSquared(
        pointX = pointX,
        pointY = pointY,
        left = item.x,
        top = item.y,
        right = item.x + item.width,
        bottom = item.y + item.height,
    )
}
