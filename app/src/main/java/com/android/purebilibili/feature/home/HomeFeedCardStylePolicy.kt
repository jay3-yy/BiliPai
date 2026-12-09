package com.android.purebilibili.feature.home

import androidx.compose.ui.layout.ContentScale
import com.android.purebilibili.core.store.HomeFeedCardStyle
import com.android.purebilibili.core.store.SingleColumnCardStyle
import com.android.purebilibili.core.util.WindowWidthSizeClass

internal data class HomeFeedCardLayout(
    val coverAspectRatio: Float,
    val outerPaddingDp: Int,
    val itemSpacingDp: Int,
    val verticalItemSpacingDp: Int = itemSpacingDp,
    val storyCardHorizontalPaddingDp: Int,
    val density: HomeFeedCardDensityPolicy,
    val cardCornerOverrideDp: Int? = null,
) {
    val compactMetadata: Boolean get() = density.compactMetadata
    val titleMinLines: Int get() = density.titleMinLines
    val titleMaxLines: Int get() = density.titleMaxLines
    val compactStatsOnCover: Boolean get() = density.compactStatsOnCover
}

/** 4:3 列表框，等比铺满封面。 */
internal const val HOME_FEED_OFFICIAL_COVER_ASPECT_RATIO = 4f / 3f

/** 16:10，介于 16:9 与 4:3 之间。 */
internal const val HOME_FEED_BILIPAI_COVER_ASPECT_RATIO = 16f / 10f

/** 完整显示档的封面框比例。 */
internal const val HOME_FEED_FULL_COVER_ASPECT_RATIO = 16f / 9f

/** @deprecated 使用 [HOME_FEED_FULL_COVER_ASPECT_RATIO] */
internal const val HOME_FEED_CURRENT_COVER_ASPECT_RATIO = HOME_FEED_FULL_COVER_ASPECT_RATIO

internal fun resolveHomeFeedCoverContentScale(coverAspectRatio: Float): ContentScale =
    if (coverAspectRatio == HOME_FEED_FULL_COVER_ASPECT_RATIO) ContentScale.Fit else ContentScale.Crop

/**
 * 解析首页/相关推荐等视频卡封面框比例。
 */
@Suppress("UNUSED_PARAMETER") // Column count and window size affect layout, never the selected cover ratio.
internal fun resolveHomeFeedCoverAspectRatio(
    style: HomeFeedCardStyle,
    gridColumns: Int = 2,
    widthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact,
): Float {
    return when (style) {
        HomeFeedCardStyle.CURRENT -> HOME_FEED_FULL_COVER_ASPECT_RATIO
        HomeFeedCardStyle.OFFICIAL -> HOME_FEED_OFFICIAL_COVER_ASPECT_RATIO
        HomeFeedCardStyle.BILIPAI -> HOME_FEED_BILIPAI_COVER_ASPECT_RATIO
    }
}

/** 4:3 官方紧凑比例下卡片采用克制的小圆角（8dp），减少对封面四角的裁切。 */
internal const val HOME_FEED_OFFICIAL_CARD_CORNER_DP = 8

/** 列数为 1 时是否使用左封面右文字。大封面继续走通栏封面在上的网格卡片。 */
internal fun useHorizontalSingleColumnCard(
    columns: Int,
    style: SingleColumnCardStyle,
): Boolean = columns == 1 && style == SingleColumnCardStyle.HORIZONTAL

internal fun resolveHomeFeedCardLayout(
    style: HomeFeedCardStyle,
    gridColumns: Int = 2,
    widthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact,
    nativeMiuix: Boolean = false,
): HomeFeedCardLayout {
    val coverAspectRatio = resolveHomeFeedCoverAspectRatio(
        style = style,
        gridColumns = gridColumns,
        widthSizeClass = widthSizeClass,
    )
    val density = resolveHomeFeedCardDensityPolicy(
        style = style,
        gridColumns = gridColumns,
        widthSizeClass = widthSizeClass,
    )
    // 网格采用应用的 4dp 间距刻度。原生 Miuix 的外边距和卡间距统一，
    // 其他样式保留既有紧凑网格。
    val gridSpacingDp = if (nativeMiuix) 8 else 6
    return HomeFeedCardLayout(
        coverAspectRatio = coverAspectRatio,
        outerPaddingDp = gridSpacingDp,
        itemSpacingDp = gridSpacingDp,
        storyCardHorizontalPaddingDp = when (style) {
            HomeFeedCardStyle.CURRENT -> 16
            HomeFeedCardStyle.OFFICIAL -> 0
            HomeFeedCardStyle.BILIPAI -> 8
        },
        density = density,
        cardCornerOverrideDp = if (style == HomeFeedCardStyle.OFFICIAL) HOME_FEED_OFFICIAL_CARD_CORNER_DP else null,
    )
}
