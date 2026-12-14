package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.core.store.TabletCommentPanelWidthPreset
import com.android.purebilibili.core.store.TabletSecondaryDefaultTab
import com.android.purebilibili.data.model.response.ViewInfo

/**
 * Large-screen video geometry for the current application window.
 * Landscape uses a left player column and a 280–425dp side pane at the standard width.
 */
internal const val LARGE_SCREEN_VIDEO_LANDSCAPE_RATIO = 1.2f
internal const val LARGE_SCREEN_VIDEO_ASPECT_16_9 = 16f / 9f
internal const val PHONE_DETAIL_VIDEO_ASPECT_RATIO = 16f / 9f
internal const val LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP = 280f
internal const val LARGE_SCREEN_VIDEO_MAX_SIDE_PANE_DP = 425f
internal const val LARGE_SCREEN_VIDEO_SIDE_PANE_BREAKPOINT_DP = 560f
internal const val LARGE_SCREEN_VIDEO_MIN_DUAL_PANE_WIDTH_DP = 600f
internal const val LARGE_SCREEN_VIDEO_MIN_PLAYER_WIDTH_DP = 300f
internal const val LARGE_SCREEN_VIDEO_MIN_INTRO_BELOW_HEIGHT_DP = 96f
internal const val PHONE_INLINE_MAX_PLAYER_HEIGHT_FRACTION = 0.58f
internal const val PHONE_INLINE_MIN_DETAIL_HEIGHT_DP = 280f
internal const val LARGE_SCREEN_VIDEO_SQUARE_MIN_HEIGHT_FRACTION = 0.39f
internal const val LARGE_SCREEN_VIDEO_SQUARE_PLAYER_HEIGHT_FRACTION = 0.4f
internal const val LARGE_SCREEN_VIDEO_SQUARE_MAX_PLAYER_HEIGHT_FRACTION = 0.58f
internal const val FOLDABLE_COVER_COMPACT_PLAYER_HEIGHT_FRACTION = 0.5f
internal const val FOLDABLE_COVER_COLLAPSED_PLAYER_HEIGHT_FRACTION = 0.25f
internal const val FOLDABLE_COVER_COMPACT_HEIGHT_MAX_DP = 480f

internal enum class LargeScreenVideoLayoutMode {
    Phone,
    Landscape,
    Split,
    VerticalThreePane,
    AlmostSquare,
}

internal data class LargeScreenVideoMetrics(
    val mode: LargeScreenVideoLayoutMode,
    val playerWidthDp: Float,
    val playerHeightDp: Float,
    val sidePaneWidthDp: Float,
    val introBelowPlayer: Boolean,
)

/**
 * 单栏非全屏播放器的最大视口高度：
 * 平板关闭横屏适配或宽短自由窗口播放 16:9 / 4:3 视频时，不能任由按宽度推导的高度占满窗口，
 * 至少为简介与评论区保留可读视口，且首帧预览与展开/收起过渡使用同一上限。
 */
internal fun resolvePhoneInlineMaxPlayerHeightDp(windowHeightDp: Float): Float {
    if (windowHeightDp <= 0f) return Float.POSITIVE_INFINITY
    val maxByRatio = windowHeightDp * PHONE_INLINE_MAX_PLAYER_HEIGHT_FRACTION
    val maxByMinDetail = (windowHeightDp - PHONE_INLINE_MIN_DETAIL_HEIGHT_DP)
        .coerceAtLeast(windowHeightDp * FOLDABLE_COVER_COMPACT_PLAYER_HEIGHT_FRACTION)
    return minOf(maxByRatio, maxByMinDetail)
}

internal fun resolvePhoneInlineVideoViewportHeightDp(
    windowWidthDp: Float,
    windowHeightDp: Float,
    isFoldableCoverWindow: Boolean,
    videoAspectRatio: Float = PHONE_DETAIL_VIDEO_ASPECT_RATIO,
): Float {
    val aspectHeight = windowWidthDp.coerceAtLeast(0f) / videoAspectRatio
    if (windowHeightDp <= 0f) return aspectHeight
    if (isFoldableCoverWindow && windowHeightDp < FOLDABLE_COVER_COMPACT_HEIGHT_MAX_DP) {
        return minOf(
            aspectHeight,
            windowHeightDp * FOLDABLE_COVER_COMPACT_PLAYER_HEIGHT_FRACTION,
        )
    }
    return minOf(aspectHeight, resolvePhoneInlineMaxPlayerHeightDp(windowHeightDp))
}

/** 横向视频的内联外框随当前分 P 增高；竖向与超宽视频保留已有布局。 */
internal fun resolvePhoneInlineVideoAspectRatio(
    info: ViewInfo?,
    bvid: String,
    cid: Long,
): Float {
    if (info == null || info.bvid != bvid) return PHONE_DETAIL_VIDEO_ASPECT_RATIO
    val targetCid = cid.takeIf { it > 0L } ?: info.cid
    val pageDimension = info.pages.firstOrNull { it.cid == targetCid }?.dimension
    // 顶层 dimension 描述首 P，不能在后续分 P 缺少尺寸时沿用首 P 的比例。
    val dimension = pageDimension ?: info.dimension.takeIf {
        if (info.pages.isEmpty()) targetCid == info.cid else targetCid == info.pages.first().cid
    } ?: return PHONE_DETAIL_VIDEO_ASPECT_RATIO
    if (dimension.width <= 0 || dimension.height <= 0) return PHONE_DETAIL_VIDEO_ASPECT_RATIO
    val rotation = ((dimension.rotate % 360) + 360) % 360
    val swap = rotation == 90 || rotation == 270
    val width = if (swap) dimension.height else dimension.width
    val height = if (swap) dimension.width else dimension.height
    val ratio = width.toFloat() / height
    return if (ratio in 1f..PHONE_DETAIL_VIDEO_ASPECT_RATIO) ratio else PHONE_DETAIL_VIDEO_ASPECT_RATIO
}

internal fun shouldUseLargeScreenVideoLayout(
    windowWidthDp: Float,
    windowHeightDp: Float,
    horizontalAdaptationEnabled: Boolean,
    isFoldableCoverWindow: Boolean = false,
): Boolean {
    if (!horizontalAdaptationEnabled) return false
    if (isFoldableCoverWindow) return false
    if (windowWidthDp <= 0f || windowHeightDp <= 0f) return false
    if (windowWidthDp < LARGE_SCREEN_VIDEO_MIN_DUAL_PANE_WIDTH_DP) return false
    if (windowWidthDp / windowHeightDp >= LARGE_SCREEN_VIDEO_LANDSCAPE_RATIO) return true
    val fullWidthPlayerHeight = windowWidthDp / LARGE_SCREEN_VIDEO_ASPECT_16_9
    return fullWidthPlayerHeight >= LARGE_SCREEN_VIDEO_SQUARE_MIN_HEIGHT_FRACTION * windowHeightDp
}

internal fun shouldUseDedicatedCollectionColumn(
    availableWidthDp: Float,
    hasCollection: Boolean,
): Boolean {
    if (!hasCollection || availableWidthDp <= 0f) return false
    return availableWidthDp / 3f >= LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP
}

internal fun resolveLargeScreenLandscapePlayerWidthDp(
    windowWidthDp: Float,
    windowHeightDp: Float,
): Float {
    var width = (windowHeightDp / windowWidthDp * 1.08f).coerceIn(0.5f, 0.7f) * windowWidthDp
    if (windowWidthDp >= LARGE_SCREEN_VIDEO_SIDE_PANE_BREAKPOINT_DP) {
        val side = (windowWidthDp - width).coerceIn(
            LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP,
            LARGE_SCREEN_VIDEO_MAX_SIDE_PANE_DP,
        )
        width = windowWidthDp - side
    }
    return width
}

internal fun resolveLargeScreenVideoMetrics(
    windowWidthDp: Float,
    windowHeightDp: Float,
    isVerticalVideo: Boolean,
    enableVerticalExpand: Boolean = false,
    commentWidthPreset: TabletCommentPanelWidthPreset = TabletCommentPanelWidthPreset.STANDARD,
): LargeScreenVideoMetrics {
    val base = resolveStandardLargeScreenVideoMetrics(
        windowWidthDp, windowHeightDp, isVerticalVideo, enableVerticalExpand,
    )
    if (base.mode == LargeScreenVideoLayoutMode.Phone) return base
    if (base.mode == LargeScreenVideoLayoutMode.AlmostSquare ||
        base.mode == LargeScreenVideoLayoutMode.VerticalThreePane
    ) {
        val sideSpace = if (base.mode == LargeScreenVideoLayoutMode.AlmostSquare) {
            windowWidthDp
        } else {
            windowWidthDp - base.playerWidthDp
        }
        val sideWidth = resolveLargeScreenCommentPaneWidthDp(
            standardWidthDp = sideSpace / 2f,
            availableWidthDp = sideSpace,
            preset = commentWidthPreset,
            minOppositePaneWidthDp = LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP,
        )
        return base.copy(sidePaneWidthDp = sideWidth)
    }
    if (commentWidthPreset == TabletCommentPanelWidthPreset.STANDARD) return base
    val sideWidth = resolveLargeScreenCommentPaneWidthDp(
        standardWidthDp = base.sidePaneWidthDp,
        availableWidthDp = windowWidthDp,
        preset = commentWidthPreset,
        // 全高竖屏舞台可能天然窄于 300dp，较宽的右栏预设不能反而把舞台撑宽。
        minOppositePaneWidthDp = minOf(base.playerWidthDp, LARGE_SCREEN_VIDEO_MIN_PLAYER_WIDTH_DP),
    )
    val playerWidth = windowWidthDp - sideWidth
    val playerAspect = if (isVerticalVideo && base.mode == LargeScreenVideoLayoutMode.Split) {
        1f / LARGE_SCREEN_VIDEO_ASPECT_16_9
    } else {
        LARGE_SCREEN_VIDEO_ASPECT_16_9
    }
    val playerHeight = playerWidth / playerAspect
    val introBelow = base.introBelowPlayer &&
        windowHeightDp - playerHeight >= LARGE_SCREEN_VIDEO_MIN_INTRO_BELOW_HEIGHT_DP
    return base.copy(
        mode = if (introBelow) LargeScreenVideoLayoutMode.Landscape else LargeScreenVideoLayoutMode.Split,
        playerWidthDp = playerWidth,
        playerHeightDp = minOf(playerHeight, windowHeightDp),
        sidePaneWidthDp = sideWidth,
        introBelowPlayer = introBelow,
    )
}

internal fun resolveLargeScreenCommentPaneWidthDp(
    standardWidthDp: Float,
    availableWidthDp: Float,
    preset: TabletCommentPanelWidthPreset,
    minOppositePaneWidthDp: Float = LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP,
): Float {
    val minSidePaneWidth = minOf(
        standardWidthDp,
        TabletCommentPanelWidthPreset.COMPACT.scaleWidth(LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP),
    )
    val maxSidePaneWidth = maxOf(
        minSidePaneWidth,
        availableWidthDp - minOppositePaneWidthDp,
    )
    return preset.scaleWidth(standardWidthDp).coerceIn(minSidePaneWidth, maxSidePaneWidth)
}

private fun resolveStandardLargeScreenVideoMetrics(
    windowWidthDp: Float,
    windowHeightDp: Float,
    isVerticalVideo: Boolean,
    enableVerticalExpand: Boolean,
): LargeScreenVideoMetrics {
    if (windowWidthDp <= 0f || windowHeightDp <= 0f ||
        windowWidthDp < LARGE_SCREEN_VIDEO_MIN_DUAL_PANE_WIDTH_DP
    ) {
        return LargeScreenVideoMetrics(
            mode = LargeScreenVideoLayoutMode.Phone,
            playerWidthDp = windowWidthDp,
            playerHeightDp = resolvePhoneInlineVideoViewportHeightDp(
                windowWidthDp = windowWidthDp,
                windowHeightDp = windowHeightDp,
                isFoldableCoverWindow = false,
            ),
            sidePaneWidthDp = 0f,
            introBelowPlayer = true,
        )
    }
    val landscape = windowWidthDp / windowHeightDp >= LARGE_SCREEN_VIDEO_LANDSCAPE_RATIO
    // 竖屏视频中央舞台：两侧都容得下 280dp 时用 VerticalThreePane 居中；只够一侧时用 Split；
    // 连单侧 280dp 都不够时回退后续常规横屏或 AlmostSquare，避免任一侧栏不可读。
    if (enableVerticalExpand && isVerticalVideo) {
        val stagePlayerWidth = windowHeightDp / LARGE_SCREEN_VIDEO_ASPECT_16_9
        val remainingWidth = windowWidthDp - stagePlayerWidth
        if (remainingWidth / 2f >= LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP) {
            return LargeScreenVideoMetrics(
                mode = LargeScreenVideoLayoutMode.VerticalThreePane,
                playerWidthDp = stagePlayerWidth,
                playerHeightDp = windowHeightDp,
                sidePaneWidthDp = remainingWidth / 2f,
                introBelowPlayer = false,
            )
        }
        if (remainingWidth >= LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP) {
            return LargeScreenVideoMetrics(
                mode = LargeScreenVideoLayoutMode.Split,
                playerWidthDp = stagePlayerWidth,
                playerHeightDp = windowHeightDp,
                sidePaneWidthDp = remainingWidth,
                introBelowPlayer = false,
            )
        }
    }
    if (landscape) {
        val playerWidth = resolveLargeScreenLandscapePlayerWidthDp(windowWidthDp, windowHeightDp)
        val playerHeight = playerWidth / LARGE_SCREEN_VIDEO_ASPECT_16_9
        if (playerHeight > windowHeightDp ||
            windowHeightDp - playerHeight < LARGE_SCREEN_VIDEO_MIN_INTRO_BELOW_HEIGHT_DP
        ) {
            val splitHeight = windowHeightDp
            val splitWidth = minOf(
                splitHeight * LARGE_SCREEN_VIDEO_ASPECT_16_9,
                windowWidthDp - LARGE_SCREEN_VIDEO_MIN_SIDE_PANE_DP,
            ).coerceAtLeast(0f)
            return LargeScreenVideoMetrics(
                mode = LargeScreenVideoLayoutMode.Split,
                playerWidthDp = splitWidth,
                playerHeightDp = splitHeight,
                sidePaneWidthDp = (windowWidthDp - splitWidth).coerceAtLeast(0f),
                introBelowPlayer = false,
            )
        }
        return LargeScreenVideoMetrics(
            mode = LargeScreenVideoLayoutMode.Landscape,
            playerWidthDp = playerWidth,
            playerHeightDp = playerHeight,
            sidePaneWidthDp = (windowWidthDp - playerWidth).coerceAtLeast(0f),
            introBelowPlayer = true,
        )
    }
    val fullWidthPlayerHeight = windowWidthDp / LARGE_SCREEN_VIDEO_ASPECT_16_9
    if (fullWidthPlayerHeight < LARGE_SCREEN_VIDEO_SQUARE_MIN_HEIGHT_FRACTION * windowHeightDp) {
        return LargeScreenVideoMetrics(
            mode = LargeScreenVideoLayoutMode.Phone,
            playerWidthDp = windowWidthDp,
            playerHeightDp = fullWidthPlayerHeight,
            sidePaneWidthDp = 0f,
            introBelowPlayer = true,
        )
    }
    // 近方形/大屏伴随分栏右侧拉宽时，播放器高度应随 16:9 满宽高度同步增长，
    // 避免高度固定在 0.4H 导致左右出现大块黑边；同时上限 0.58H 保证下方简介与评论可读。
    val squareMinHeight = windowHeightDp * LARGE_SCREEN_VIDEO_SQUARE_PLAYER_HEIGHT_FRACTION
    val squareMaxHeight = windowHeightDp * LARGE_SCREEN_VIDEO_SQUARE_MAX_PLAYER_HEIGHT_FRACTION
    val squareHeight = if (isVerticalVideo) {
        squareMinHeight
    } else {
        fullWidthPlayerHeight.coerceIn(squareMinHeight, squareMaxHeight)
    }
    return LargeScreenVideoMetrics(
        mode = LargeScreenVideoLayoutMode.AlmostSquare,
        playerWidthDp = windowWidthDp,
        playerHeightDp = squareHeight,
        sidePaneWidthDp = 0f,
        introBelowPlayer = true,
    )
}

internal fun resolveShowRelatedInIntro(mode: LargeScreenVideoLayoutMode): Boolean {
    return mode == LargeScreenVideoLayoutMode.AlmostSquare
}

/** 左侧播放器下方有独立简介栏时（横屏分栏 / 三栏），直接展示简介预览与标签，避免左下角大面积留白。 */
internal fun resolveShowSupportingInfoInIntro(mode: LargeScreenVideoLayoutMode): Boolean {
    return mode == LargeScreenVideoLayoutMode.VerticalThreePane ||
        mode == LargeScreenVideoLayoutMode.Landscape
}

internal enum class LargeScreenIntroSecondaryStream {
    None,
    HotComments,
    RelatedPreview,
}

/**
 * 双栏拆分下左栏底部与右栏默认 Tab 形成互补：
 * 右栏默认「相关推荐」时左栏展示热门评论精选；右栏默认「评论」时左栏展示推荐预览；
 * 三栏/近似方形（简介自带推荐）保持 None，避免两栏同时重复同一列表。
 */
internal fun resolveLargeScreenIntroSecondaryStream(
    showSupportingInfo: Boolean,
    showRelatedInIntro: Boolean,
    useThreePaneLayout: Boolean,
    relatedTabFirstInSecondary: Boolean,
    detailRelatedVisible: Boolean,
): LargeScreenIntroSecondaryStream {
    if (!showSupportingInfo || useThreePaneLayout || showRelatedInIntro) {
        return LargeScreenIntroSecondaryStream.None
    }
    if (relatedTabFirstInSecondary) {
        return LargeScreenIntroSecondaryStream.HotComments
    }
    return if (detailRelatedVisible) {
        LargeScreenIntroSecondaryStream.RelatedPreview
    } else {
        LargeScreenIntroSecondaryStream.None
    }
}

internal fun resolveLargeScreenTheaterAvailable(
    windowWidthDp: Float,
    windowHeightDp: Float,
    mode: LargeScreenVideoLayoutMode,
): Boolean = windowWidthDp > windowHeightDp && when (mode) {
    LargeScreenVideoLayoutMode.Landscape,
    LargeScreenVideoLayoutMode.Split,
    LargeScreenVideoLayoutMode.VerticalThreePane -> true
    else -> false
}

internal fun resolveIncludeRelatedTabInSecondary(mode: LargeScreenVideoLayoutMode): Boolean {
    return mode != LargeScreenVideoLayoutMode.AlmostSquare
}

internal fun resolveRelatedTabFirstInSecondary(
    mode: LargeScreenVideoLayoutMode,
    defaultTab: TabletSecondaryDefaultTab,
): Boolean = resolveIncludeRelatedTabInSecondary(mode) &&
    defaultTab == TabletSecondaryDefaultTab.RELATED

// 近方形内屏的播放器已受高度限制；紧凑态将下方空间让给并排的简介和评论。
internal fun resolveStackedCompactHeightDp(expandedHeightDp: Float, windowHeightDp: Float): Float =
    minOf(expandedHeightDp, (windowHeightDp * FOLDABLE_COVER_COLLAPSED_PLAYER_HEIGHT_FRACTION).coerceAtLeast(56f))
