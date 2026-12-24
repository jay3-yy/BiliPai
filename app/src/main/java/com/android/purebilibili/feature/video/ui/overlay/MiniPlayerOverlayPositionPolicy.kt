package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.ui.unit.IntRect

internal data class MiniPlayerOverlayOffset(
    val x: Float,
    val y: Float
)

internal data class MiniPlayerResizeBounds(
    val minWidthDp: Float,
    val maxWidthDp: Float
)

internal fun clampMiniPlayerOverlayOffset(
    offsetX: Float,
    offsetY: Float,
    screenWidthPx: Float,
    screenHeightPx: Float,
    miniPlayerWidthPx: Float,
    miniPlayerHeightPx: Float,
    outerPaddingPx: Float,
    topInsetPx: Float,
    bottomInsetPx: Float,
    hingeSafeRegions: List<IntRect> = emptyList(),
): MiniPlayerOverlayOffset {
    val minX = outerPaddingPx
    val maxX = (screenWidthPx - miniPlayerWidthPx - outerPaddingPx).coerceAtLeast(minX)
    val minY = outerPaddingPx + topInsetPx
    val maxY = (screenHeightPx - miniPlayerHeightPx - outerPaddingPx - bottomInsetPx).coerceAtLeast(minY)
    val baseX = offsetX.coerceIn(minX, maxX)
    val baseY = offsetY.coerceIn(minY, maxY)
    if (hingeSafeRegions.size <= 1) {
        return MiniPlayerOverlayOffset(x = baseX, y = baseY)
    }
    // 折叠屏半开/遮挡铰链存在多个安全分区时，将小窗夹进距离当前中心最近且能容纳小窗的安全区，
    // 防止小窗停靠在折痕正中。
    val targetCenterX = baseX + miniPlayerWidthPx * 0.5f
    val targetCenterY = baseY + miniPlayerHeightPx * 0.5f
    val fittingRegions = hingeSafeRegions.filter { region ->
        region.width >= miniPlayerWidthPx && region.height >= miniPlayerHeightPx
    }
    val chosenRegion = (fittingRegions.ifEmpty { hingeSafeRegions }).minByOrNull { region ->
        val rMinX = maxOf(minX, region.left.toFloat() + outerPaddingPx)
        val rMaxX = minOf(maxX, region.right.toFloat() - miniPlayerWidthPx - outerPaddingPx).coerceAtLeast(rMinX)
        val rMinY = maxOf(minY, region.top.toFloat() + outerPaddingPx)
        val rMaxY = minOf(maxY, region.bottom.toFloat() - miniPlayerHeightPx - outerPaddingPx).coerceAtLeast(rMinY)
        val cx = baseX.coerceIn(rMinX, rMaxX) + miniPlayerWidthPx * 0.5f
        val cy = baseY.coerceIn(rMinY, rMaxY) + miniPlayerHeightPx * 0.5f
        val dx = cx - targetCenterX
        val dy = cy - targetCenterY
        dx * dx + dy * dy
    } ?: return MiniPlayerOverlayOffset(x = baseX, y = baseY)
    val regionMinX = maxOf(minX, chosenRegion.left.toFloat() + outerPaddingPx)
    val regionMaxX = minOf(maxX, chosenRegion.right.toFloat() - miniPlayerWidthPx - outerPaddingPx)
        .coerceAtLeast(regionMinX)
    val regionMinY = maxOf(minY, chosenRegion.top.toFloat() + outerPaddingPx)
    val regionMaxY = minOf(maxY, chosenRegion.bottom.toFloat() - miniPlayerHeightPx - outerPaddingPx)
        .coerceAtLeast(regionMinY)
    return MiniPlayerOverlayOffset(
        x = baseX.coerceIn(regionMinX, regionMaxX),
        y = baseY.coerceIn(regionMinY, regionMaxY),
    )
}

internal fun resolveMiniPlayerInitialOverlayOffset(
    cardLeftPx: Float?,
    entryFromLeft: Boolean,
    screenWidthPx: Float,
    screenHeightPx: Float,
    miniPlayerWidthPx: Float,
    miniPlayerHeightPx: Float,
    outerPaddingPx: Float,
    topInsetPx: Float,
    bottomInsetPx: Float,
    hingeSafeRegions: List<IntRect> = emptyList(),
): MiniPlayerOverlayOffset {
    return clampMiniPlayerOverlayOffset(
        offsetX = cardLeftPx
            ?: if (entryFromLeft) {
                outerPaddingPx
            } else {
                screenWidthPx - miniPlayerWidthPx - outerPaddingPx
            },
        offsetY = resolveMiniPlayerDockedBottomOffsetY(
            screenHeightPx = screenHeightPx,
            miniPlayerHeightPx = miniPlayerHeightPx,
            outerPaddingPx = outerPaddingPx,
            bottomInsetPx = bottomInsetPx
        ),
        screenWidthPx = screenWidthPx,
        screenHeightPx = screenHeightPx,
        miniPlayerWidthPx = miniPlayerWidthPx,
        miniPlayerHeightPx = miniPlayerHeightPx,
        outerPaddingPx = outerPaddingPx,
        topInsetPx = topInsetPx,
        bottomInsetPx = bottomInsetPx,
        hingeSafeRegions = hingeSafeRegions,
    )
}

internal fun resolveMiniPlayerOffsetAfterSizeChanged(
    offsetX: Float,
    offsetY: Float,
    screenWidthPx: Float,
    screenHeightPx: Float,
    miniPlayerWidthPx: Float,
    miniPlayerHeightPx: Float,
    outerPaddingPx: Float,
    topInsetPx: Float,
    bottomInsetPx: Float,
    hingeSafeRegions: List<IntRect> = emptyList(),
): MiniPlayerOverlayOffset {
    return clampMiniPlayerOverlayOffset(
        offsetX = offsetX,
        offsetY = offsetY,
        screenWidthPx = screenWidthPx,
        screenHeightPx = screenHeightPx,
        miniPlayerWidthPx = miniPlayerWidthPx,
        miniPlayerHeightPx = miniPlayerHeightPx,
        outerPaddingPx = outerPaddingPx,
        topInsetPx = topInsetPx,
        bottomInsetPx = bottomInsetPx,
        hingeSafeRegions = hingeSafeRegions,
    )
}

internal fun resolveMiniPlayerDockedBottomOffsetY(
    screenHeightPx: Float,
    miniPlayerHeightPx: Float,
    outerPaddingPx: Float,
    bottomInsetPx: Float
): Float {
    return screenHeightPx - miniPlayerHeightPx - outerPaddingPx - bottomInsetPx
}

internal fun resolveMiniPlayerResizeBounds(
    defaultWidthDp: Int,
    defaultHeightDp: Int,
    screenWidthDp: Int,
    screenHeightDp: Int,
    outerPaddingDp: Int,
    topInsetDp: Int,
    bottomInsetDp: Int,
    videoAspectRatio: Float = defaultWidthDp.toFloat() / defaultHeightDp.coerceAtLeast(1),
): MiniPlayerResizeBounds {
    val availableWidth = (screenWidthDp - outerPaddingDp * 2).coerceAtLeast(1).toFloat()
    val availableHeight = (screenHeightDp - outerPaddingDp * 2 - topInsetDp - bottomInsetDp)
        .coerceAtLeast(1).toFloat()
    val reference = resolveAdaptiveMiniPlayerDimensions(videoAspectRatio, defaultWidthDp.toFloat(), defaultHeightDp.toFloat())
    val maxScale = minOf(1.75f, availableWidth / reference.widthDp, availableHeight / reference.heightDp)
    val maxWidth = (defaultWidthDp * maxScale).coerceAtLeast(1f)
    return MiniPlayerResizeBounds(
        minWidthDp = (defaultWidthDp * 0.75f).coerceAtLeast(168f).coerceAtMost(maxWidth),
        maxWidthDp = maxWidth,
    )
}

internal enum class MiniPlayerEdgeStashSide { LEFT, RIGHT }

internal const val MINI_PLAYER_FLING_PROJECTION_SECONDS = 0.22f
internal const val MINI_PLAYER_MAX_RELEASE_VELOCITY_PX_PER_SEC = 4200f
internal const val MINI_PLAYER_FLING_STASH_VELOCITY_DP_PER_SEC = 1350f
private const val MINI_PLAYER_FLING_STASH_EDGE_PROXIMITY_MULTIPLIER = 1.5f
private const val MINI_PLAYER_FLING_STASH_HORIZONTAL_DOMINANCE = 1.25f

internal data class MiniPlayerReleaseDecision(
    val targetX: Float,
    val targetY: Float,
    val initialVelocityX: Float,
    val initialVelocityY: Float,
    val stashSide: MiniPlayerEdgeStashSide?,
)

/** Ordinary edge docking never arms hiding. Pull outward; a smaller release threshold avoids flicker. */
internal fun resolveMiniPlayerEdgeStashSide(
    rawOffsetX: Float,
    minOffsetX: Float,
    maxOffsetX: Float,
    thresholdPx: Float,
    previousSide: MiniPlayerEdgeStashSide? = null,
): MiniPlayerEdgeStashSide? {
    if (!rawOffsetX.isFinite() || !minOffsetX.isFinite() || !maxOffsetX.isFinite() ||
        !thresholdPx.isFinite() || thresholdPx <= 0f || maxOffsetX < minOffsetX) return null
    val leftThreshold = thresholdPx * if (previousSide == MiniPlayerEdgeStashSide.LEFT) 0.65f else 1f
    val rightThreshold = thresholdPx * if (previousSide == MiniPlayerEdgeStashSide.RIGHT) 0.65f else 1f
    return when {
        minOffsetX - rawOffsetX >= leftThreshold -> MiniPlayerEdgeStashSide.LEFT
        rawOffsetX - maxOffsetX >= rightThreshold -> MiniPlayerEdgeStashSide.RIGHT
        else -> null
    }
}

/**
 * 2D 惯性落点投影 + 快甩藏边决策。
 *
 * 松手时沿 `(vx, vy)` 外推落点：轻甩即可跨中线飞向对侧边缘并携带纵向惯性滑行，
 * 贴边处向外快甩直接触发藏边，全程遵守安全内边距与折叠屏铰链避让。
 */
internal fun resolveMiniPlayerReleaseTarget(
    offsetX: Float,
    offsetY: Float,
    velocityXPxPerSec: Float,
    velocityYPxPerSec: Float,
    screenWidthPx: Float,
    screenHeightPx: Float,
    miniPlayerWidthPx: Float,
    miniPlayerHeightPx: Float,
    outerPaddingPx: Float,
    topInsetPx: Float,
    bottomInsetPx: Float,
    edgeStashThresholdPx: Float,
    flingStashVelocityPxPerSec: Float,
    currentEdgeStashSide: MiniPlayerEdgeStashSide? = null,
    hingeSafeRegions: List<IntRect> = emptyList(),
): MiniPlayerReleaseDecision {
    val safeX = if (offsetX.isFinite()) offsetX else outerPaddingPx
    val safeY = if (offsetY.isFinite()) offsetY else outerPaddingPx + topInsetPx
    if (currentEdgeStashSide != null) {
        return MiniPlayerReleaseDecision(
            targetX = safeX,
            targetY = safeY,
            initialVelocityX = 0f,
            initialVelocityY = 0f,
            stashSide = currentEdgeStashSide,
        )
    }

    val vx = if (velocityXPxPerSec.isFinite()) {
        velocityXPxPerSec.coerceIn(-MINI_PLAYER_MAX_RELEASE_VELOCITY_PX_PER_SEC, MINI_PLAYER_MAX_RELEASE_VELOCITY_PX_PER_SEC)
    } else {
        0f
    }
    val vy = if (velocityYPxPerSec.isFinite()) {
        velocityYPxPerSec.coerceIn(-MINI_PLAYER_MAX_RELEASE_VELOCITY_PX_PER_SEC, MINI_PLAYER_MAX_RELEASE_VELOCITY_PX_PER_SEC)
    } else {
        0f
    }

    val minX = outerPaddingPx
    val maxX = (screenWidthPx - miniPlayerWidthPx - outerPaddingPx).coerceAtLeast(minX)
    val minY = outerPaddingPx + topInsetPx
    val maxY = (screenHeightPx - miniPlayerHeightPx - outerPaddingPx - bottomInsetPx).coerceAtLeast(minY)

    if (flingStashVelocityPxPerSec.isFinite() && flingStashVelocityPxPerSec > 0f &&
        edgeStashThresholdPx.isFinite() && edgeStashThresholdPx > 0f
    ) {
        val edgeProximity = edgeStashThresholdPx * MINI_PLAYER_FLING_STASH_EDGE_PROXIMITY_MULTIPLIER
        val horizontalDominant = kotlin.math.abs(vx) >= kotlin.math.abs(vy) * MINI_PLAYER_FLING_STASH_HORIZONTAL_DOMINANCE
        if (horizontalDominant) {
            if (safeX <= minX + edgeProximity && vx <= -flingStashVelocityPxPerSec) {
                return MiniPlayerReleaseDecision(safeX, safeY, 0f, 0f, MiniPlayerEdgeStashSide.LEFT)
            }
            if (safeX >= maxX - edgeProximity && vx >= flingStashVelocityPxPerSec) {
                return MiniPlayerReleaseDecision(safeX, safeY, 0f, 0f, MiniPlayerEdgeStashSide.RIGHT)
            }
        }
    }

    val projectedCenterX = safeX + miniPlayerWidthPx * 0.5f + vx * MINI_PLAYER_FLING_PROJECTION_SECONDS
    val rawTargetX = if (projectedCenterX < screenWidthPx * 0.5f) minX else maxX
    val rawTargetY = safeY + vy * MINI_PLAYER_FLING_PROJECTION_SECONDS
    val clamped = clampMiniPlayerOverlayOffset(
        offsetX = rawTargetX,
        offsetY = rawTargetY,
        screenWidthPx = screenWidthPx,
        screenHeightPx = screenHeightPx,
        miniPlayerWidthPx = miniPlayerWidthPx,
        miniPlayerHeightPx = miniPlayerHeightPx,
        outerPaddingPx = outerPaddingPx,
        topInsetPx = topInsetPx,
        bottomInsetPx = bottomInsetPx,
        hingeSafeRegions = hingeSafeRegions,
    )

    val effectiveVx = sanitizeMiniPlayerSpringVelocity(
        current = safeX,
        target = clamped.x,
        velocity = vx,
        minBound = minX,
        maxBound = maxX,
    )
    val effectiveVy = sanitizeMiniPlayerSpringVelocity(
        current = safeY,
        target = clamped.y,
        velocity = vy,
        minBound = minY,
        maxBound = maxY,
    )

    return MiniPlayerReleaseDecision(
        targetX = clamped.x,
        targetY = clamped.y,
        initialVelocityX = effectiveVx,
        initialVelocityY = effectiveVy,
        stashSide = null,
    )
}

private fun sanitizeMiniPlayerSpringVelocity(
    current: Float,
    target: Float,
    velocity: Float,
    minBound: Float,
    maxBound: Float,
): Float {
    if (velocity == 0f) return 0f
    val delta = target - current
    if (kotlin.math.abs(delta) < 1f) {
        val pushingPastWall = (target <= minBound + 1f && velocity < 0f) ||
            (target >= maxBound - 1f && velocity > 0f)
        return if (pushingPastWall) 0f else velocity
    }
    // 铰链避让等约束把目标折向反方向时，清零反向初速度避免先反向弹跳再折回。
    return if (delta * velocity < 0f) 0f else velocity
}
