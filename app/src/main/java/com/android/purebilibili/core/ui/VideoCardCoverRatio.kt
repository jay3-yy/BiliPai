package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf

/** 默认全局视频卡片封面比例（16:10）。 */
internal const val DEFAULT_VIDEO_CARD_COVER_ASPECT_RATIO = 16f / 10f

/** Selected video-cover ratio shared by global video cards (both grid and horizontal lists).
 * Poster, article and collection artwork keep their explicit content-specific ratios.
 */
internal val LocalVideoCardCoverAspectRatio = compositionLocalOf { DEFAULT_VIDEO_CARD_COVER_ASPECT_RATIO }

@Composable
@ReadOnlyComposable
internal fun videoCardCoverAspectRatio(): Float = LocalVideoCardCoverAspectRatio.current

/**
 * 相关推荐与横向列表封面比例：16:10 / 16:9 宽屏档位正常跟随；
 * 4:3 仅用于首页等网格卡片，此处保持默认 16:10，避免横卡被压窄或触发额外 cover43 请求。
 */
internal fun resolveNonGridVideoCardCoverAspectRatio(
    globalAspectRatio: Float,
): Float {
    if (!globalAspectRatio.isFinite() || globalAspectRatio <= 0f) {
        return DEFAULT_VIDEO_CARD_COVER_ASPECT_RATIO
    }
    return if (globalAspectRatio < 1.5f) {
        DEFAULT_VIDEO_CARD_COVER_ASPECT_RATIO
    } else {
        globalAspectRatio
    }
}

@Composable
@ReadOnlyComposable
internal fun nonGridVideoCardCoverAspectRatio(): Float =
    resolveNonGridVideoCardCoverAspectRatio(LocalVideoCardCoverAspectRatio.current)
