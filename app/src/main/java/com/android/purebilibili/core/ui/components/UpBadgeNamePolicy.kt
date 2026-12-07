package com.android.purebilibili.core.ui.components

import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/**
 * UP 主名字颜色规则（空间页与视频详情页统一）：
 * 有效年度大会员使用 PiliPlus 粉色，其余使用常规文字色。
 */
internal fun resolveUpNameColor(
    vipStatus: Int,
    vipType: Int,
    onSurface: Color,
    secondary: Color,
): Color = if (vipStatus > 0 && vipType == 2) secondary else onSurface

internal fun resolveUpStatsText(
    followerCount: Int?,
    videoCount: Int?,
    statFormatter: (Long) -> String = FormatUtils::formatStat,
): String? {
    val parts = mutableListOf<String>()
    val safeFollowerCount = followerCount?.takeIf { it > 0 }
    val safeVideoCount = videoCount?.takeIf { it > 0 }

    if (safeFollowerCount != null) {
        parts += localizedString(R.string.w17_fans_stat_fmt, "粉丝 ${statFormatter(safeFollowerCount.toLong())}", statFormatter(safeFollowerCount.toLong()))
    }
    if (safeVideoCount != null) {
        parts += localizedString(R.string.w17_videos_stat_fmt, "视频 ${statFormatter(safeVideoCount.toLong())}", statFormatter(safeVideoCount.toLong()))
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

internal fun shouldRenderUpBadgeTrailingSlot(
    hasTrailingContent: Boolean,
    reserveTrailingSlot: Boolean
): Boolean {
    return hasTrailingContent || reserveTrailingSlot
}

internal fun shouldRenderUserUpBadge(showUpBadge: Boolean): Boolean {
    return showUpBadge
}
