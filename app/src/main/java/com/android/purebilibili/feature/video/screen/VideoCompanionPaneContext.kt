package com.android.purebilibili.feature.video.screen

import androidx.compose.runtime.compositionLocalOf

/** 外层已提供列表/详情分栏时，详情内部使用纵向简介与相关推荐。 */
internal val LocalVideoCompanionPane = compositionLocalOf { false }

/** 仅在来源页与视频可分栏时提供外层实际采用的占屏模式。手动单栏无需等待展开。 */
internal val LocalCompanionVideoFillsWindow = compositionLocalOf<Boolean?> { null }

/** 大屏伴随分栏当前正在右栏播放的视频 BVID，供左栏列表实时高亮正在播放卡片。 */
internal val LocalCompanionActiveVideoBvid = compositionLocalOf<String?> { null }

internal fun isCompanionActiveVideoCard(
    activeBvid: String?,
    cardBvid: String,
): Boolean = !activeBvid.isNullOrBlank() && activeBvid == cardBvid

/**
 * 伴随右栏连续切换普通视频时复用详情宿主（ViewModel/ExoPlayer/PlayerView/弹幕宿主），
 * 仅做页内换片避免整棵组合重建与 PlaybackService 反复启停。
 * 含特殊直达模式（听视频/自动竖屏/直达评论楼层/全屏直入/显式跳转时间戳）仍新建宿主会话。
 */
internal fun shouldReuseCompanionVideoDetailHost(
    hasPreviousHost: Boolean,
    previousUsesSpecialEntryMode: Boolean,
    incomingUsesSpecialEntryMode: Boolean,
    incomingHasExplicitLinkSeek: Boolean,
    incomingOpenId: Long,
): Boolean = hasPreviousHost &&
    !previousUsesSpecialEntryMode &&
    !incomingUsesSpecialEntryMode &&
    !incomingHasExplicitLinkSeek &&
    incomingOpenId == 0L
