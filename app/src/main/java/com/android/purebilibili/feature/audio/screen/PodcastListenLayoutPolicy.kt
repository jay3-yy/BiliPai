package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.feature.video.player.PlayMode
import java.util.Locale
import kotlin.math.roundToInt
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal const val PODCAST_SEEK_STEP_MS = 15_000L

internal fun resolvePodcastSeekTargetMs(
    currentPositionMs: Long,
    deltaMs: Long,
    durationMs: Long,
): Long {
    val maxDuration = if (durationMs > 0L) durationMs else Long.MAX_VALUE
    return (currentPositionMs.coerceAtLeast(0L) + deltaMs).coerceIn(0L, maxDuration)
}

internal fun formatPodcastActionCount(
    count: Int,
    fallbackLabel: String,
    statFormatter: (Long) -> String = FormatUtils::formatStat,
): String {
    if (count <= 0) return fallbackLabel
    return statFormatter(count.toLong())
}

internal fun formatPodcastSpeedLabel(speed: Float): String {
    val safeSpeed = speed.takeIf { it.isFinite() && it > 0f } ?: 1f
    val hundredths = (safeSpeed * 100f).roundToInt()
    val tenths = hundredths / 10
    return when {
        hundredths % 100 == 0 -> "${hundredths / 100}.0x"
        hundredths % 10 == 0 -> "${tenths / 10}.${tenths % 10}x"
        else -> String.format(Locale.US, "%.2fx", hundredths / 100f)
    }
}

internal fun resolvePodcastPlayModeShortLabel(
    mode: PlayMode,
    shuffleEnabled: Boolean,
): String = when {
    shuffleEnabled || mode == PlayMode.SHUFFLE -> localizedString(R.string.w13_aud_mode_shuffle, "随机")
    mode == PlayMode.REPEAT_ONE -> localizedString(R.string.w13_aud_mode_repeat_one, "单曲")
    mode == PlayMode.REPEAT_ALL -> localizedString(R.string.w13_aud_mode_repeat_all, "循环")
    else -> localizedString(R.string.w13_aud_mode_order, "顺序")
}

internal fun resolveNextPodcastPlayMode(
    mode: PlayMode,
    shuffleEnabled: Boolean,
): Pair<PlayMode, Boolean> = when {
    shuffleEnabled || mode == PlayMode.SHUFFLE -> PlayMode.REPEAT_ONE to false
    mode == PlayMode.REPEAT_ONE -> PlayMode.REPEAT_ALL to false
    mode == PlayMode.REPEAT_ALL -> PlayMode.SEQUENTIAL to false
    else -> PlayMode.SHUFFLE to true
}

internal fun resolvePodcastSleepTimerShortLabel(sleepTimerValue: String?): String {
    val trimmed = sleepTimerValue?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed == "未开启" || trimmed == "关闭") return "定时"
    if (trimmed.contains("播完")) return "播完停"
    return trimmed
        .replace("分钟", "分")
        .replace("小时", "时")
        .take(6)
}

internal fun resolvePodcastAuthorDisplay(artist: String): String {
    val trimmed = artist.trim()
    if (trimmed.isEmpty()) return localizedString(R.string.w13_aud_unknown_up_handle, "@未知UP主")
    return if (trimmed.startsWith("@")) trimmed else "@$trimmed"
}

internal fun shouldShowPodcastTitleExpandToggle(
    titleOverflow: Boolean,
    description: String,
): Boolean = titleOverflow || description.isNotBlank()

internal fun resolvePodcastArtworkWidthDp(
    availableWidthDp: Int,
    availableHeightDp: Int,
    isExpandedLayout: Boolean,
): Int {
    if (availableWidthDp <= 0 || availableHeightDp <= 0) return 0
    val horizontalReserved = if (isExpandedLayout) 48 else 44
    val maxByWidth = (availableWidthDp - horizontalReserved).coerceAtLeast(160)
    // 为顶部栏与底部信息+互动+进度+5键控制区保留约 360dp 垂直空间，避免矮屏挤压裁切
    val verticalBudgetForCard = (availableHeightDp - if (isExpandedLayout) 300 else 360).coerceAtLeast(120)
    val maxByHeight = (verticalBudgetForCard * 16f / 10f).roundToInt()
    val ceiling = if (isExpandedLayout) 420 else 390
    return minOf(maxByWidth, maxByHeight, ceiling).coerceAtLeast(160)
}

internal enum class PodcastVerticalSyncAction {
    NONE,
    ANIMATE_ADJACENT,
    SNAP_WITH_DIRECTIONAL_SLIDE,
}

internal data class PodcastVerticalSyncDecision(
    val action: PodcastVerticalSyncAction,
    val directionSign: Int,
)

internal fun resolvePodcastVerticalSyncDecision(
    currentPage: Int,
    targetIndex: Int,
    itemCount: Int,
): PodcastVerticalSyncDecision {
    if (itemCount <= 0 || targetIndex !in 0 until itemCount || targetIndex == currentPage) {
        return PodcastVerticalSyncDecision(PodcastVerticalSyncAction.NONE, 0)
    }
    val delta = targetIndex - currentPage
    if (kotlin.math.abs(delta) == 1) {
        return PodcastVerticalSyncDecision(
            action = PodcastVerticalSyncAction.ANIMATE_ADJACENT,
            directionSign = if (delta > 0) 1 else -1,
        )
    }
    val directionSign = when {
        currentPage == itemCount - 1 && targetIndex == 0 -> 1
        currentPage == 0 && targetIndex == itemCount - 1 -> -1
        delta > 0 -> 1
        else -> -1
    }
    return PodcastVerticalSyncDecision(
        action = PodcastVerticalSyncAction.SNAP_WITH_DIRECTIONAL_SLIDE,
        directionSign = directionSign,
    )
}

internal data class PodcastVerticalPageVisualState(
    val scale: Float,
    val alpha: Float,
)

internal fun resolvePodcastVerticalPageVisualState(
    pageOffset: Float,
): PodcastVerticalPageVisualState {
    val distance = kotlin.math.abs(pageOffset).coerceIn(0f, 1f)
    return PodcastVerticalPageVisualState(
        scale = 1f - 0.06f * distance,
        alpha = 1f - 0.28f * distance,
    )
}

internal fun resolvePodcastTabletopArtworkWidthDp(
    availableWidthDp: Int,
    upperHeightDp: Int,
): Int {
    if (availableWidthDp <= 0 || upperHeightDp <= 0) return 0
    val maxByWidth = ((availableWidthDp - 68) / 2f * 0.92f).roundToInt().coerceAtLeast(120)
    val maxByHeight = ((upperHeightDp - 24).coerceAtLeast(80) * 16f / 10f).roundToInt()
    return minOf(maxByWidth, maxByHeight, 360).coerceAtLeast(120)
}

internal data class PodcastMediaCardSizeDp(
    val widthDp: Int,
    val heightDp: Int,
    val aspectRatio: Float,
)

internal fun resolvePodcastMediaCardAspectRatio(
    videoWidth: Int,
    videoHeight: Int,
): Float {
    if (videoWidth <= 0 || videoHeight <= 0) return 16f / 10f
    val raw = videoWidth.toFloat() / videoHeight.toFloat()
    return if (videoHeight > videoWidth) {
        raw.coerceIn(9f / 16f, 0.85f)
    } else {
        raw.coerceIn(1f, 16f / 9f)
    }
}

internal fun resolvePodcastMediaCardSizeDp(
    availableWidthDp: Int,
    availableHeightDp: Int,
    videoWidth: Int,
    videoHeight: Int,
    isExpandedLayout: Boolean = false,
): PodcastMediaCardSizeDp {
    if (availableWidthDp <= 0 || availableHeightDp <= 0) {
        return PodcastMediaCardSizeDp(0, 0, 16f / 10f)
    }
    val aspectRatio = resolvePodcastMediaCardAspectRatio(videoWidth, videoHeight)
    val isPortrait = videoHeight > videoWidth && videoWidth > 0
    val horizontalReserved = if (isExpandedLayout) 32 else 24
    val verticalReserved = if (isPortrait) 12 else 20
    val maxWidthDp = minOf(
        (availableWidthDp - horizontalReserved).coerceAtLeast(120),
        if (isExpandedLayout) 440 else 400,
    )
    val maxHeightDp = (availableHeightDp - verticalReserved).coerceAtLeast(120)
    val widthDp: Int
    val heightDp: Int
    if (maxWidthDp / aspectRatio <= maxHeightDp) {
        widthDp = maxWidthDp
        heightDp = (maxWidthDp / aspectRatio).roundToInt().coerceAtLeast(100)
    } else {
        heightDp = maxHeightDp
        widthDp = (maxHeightDp * aspectRatio).roundToInt().coerceAtLeast(100)
    }
    return PodcastMediaCardSizeDp(
        widthDp = widthDp,
        heightDp = heightDp,
        aspectRatio = aspectRatio,
    )
}

/**
 * 播客随听封面/视频卡片底部的单行字幕浮层显隐策略：
 * 并排已展示右侧滚动字幕/歌词面板时自动隐藏，避免与右侧重复；单栏模式下服从用户开关。
 */
internal fun resolvePodcastCardSubtitleOverlayVisible(
    overlayEnabledByUser: Boolean,
    hasAdjacentLyricsPane: Boolean,
): Boolean = overlayEnabledByUser && !hasAdjacentLyricsPane
