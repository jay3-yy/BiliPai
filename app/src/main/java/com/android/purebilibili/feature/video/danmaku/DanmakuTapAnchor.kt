package com.android.purebilibili.feature.video.danmaku

/** Frozen item and player viewport in window pixels; independent of menu measurement. */
data class DanmakuTapAnchor(
    val left: Float, val top: Float, val right: Float, val bottom: Float,
    val tapX: Float,
    val likeCount: Int = 0,
    val owner: Any? = null,
    val viewportLeft: Float, val viewportTop: Float,
    val viewportRight: Float, val viewportBottom: Float,
)

/**
 * Converts renderer-local hit bounds into window coordinates clamped to the visible viewport,
 * so partially off-screen items and slop-captured taps still anchor the toolbar arrow onto
 * the visible portion of the selected danmaku.
 */
internal fun createClampedDanmakuTapAnchor(
    itemLeftLocal: Float,
    itemTopLocal: Float,
    itemRightLocal: Float,
    itemBottomLocal: Float,
    tapXLocal: Float,
    viewportOriginX: Float,
    viewportOriginY: Float,
    viewportWidth: Float,
    viewportHeight: Float,
    likeCount: Int = 0,
    owner: Any? = null,
): DanmakuTapAnchor {
    val viewportLeft = viewportOriginX
    val viewportTop = viewportOriginY
    val viewportRight = viewportOriginX + viewportWidth.coerceAtLeast(0f)
    val viewportBottom = viewportOriginY + viewportHeight.coerceAtLeast(0f)

    val rawLeft = viewportOriginX + itemLeftLocal
    val rawRight = viewportOriginX + itemRightLocal
    val rawTop = viewportOriginY + itemTopLocal
    val rawBottom = viewportOriginY + itemBottomLocal

    val clampedLeft = rawLeft.coerceIn(viewportLeft, viewportRight)
    val clampedRight = rawRight.coerceIn(clampedLeft, viewportRight)
    val clampedTop = rawTop.coerceIn(viewportTop, viewportBottom)
    val clampedBottom = rawBottom.coerceIn(clampedTop, viewportBottom)
    val clampedTapX = (viewportOriginX + tapXLocal).coerceIn(clampedLeft, clampedRight)

    return DanmakuTapAnchor(
        left = clampedLeft,
        top = clampedTop,
        right = clampedRight,
        bottom = clampedBottom,
        tapX = clampedTapX,
        likeCount = likeCount,
        owner = owner,
        viewportLeft = viewportLeft,
        viewportTop = viewportTop,
        viewportRight = viewportRight,
        viewportBottom = viewportBottom,
    )
}
