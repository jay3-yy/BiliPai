package com.android.purebilibili.feature.bangumi

import androidx.media3.common.Player
import com.android.purebilibili.data.model.response.BangumiEpisode
import com.android.purebilibili.data.model.response.BangumiVideoInfo
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.feature.video.ui.overlay.PlaybackDebugInfo
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal enum class BangumiOverlayUnsupportedAction {
    LIKE,
    DISLIKE,
    COIN
}

internal fun resolveBangumiQuickSeekTargetPosition(positionMs: Long, durationMs: Long): Long? {
    if (durationMs <= 0L) return null
    return (positionMs.coerceIn(0L, durationMs) + 90_000L).coerceAtMost(durationMs)
}

internal fun resolveBangumiOverlayQualityLabel(
    currentQuality: Int,
    acceptQuality: List<Int>,
    acceptDescription: List<String>
): String {
    val currentIndex = acceptQuality.indexOf(currentQuality)
    return acceptDescription.getOrNull(currentIndex)
        ?.takeIf { it.isNotBlank() }
        ?: localizedString(R.string.w12_auto, "自动")
}

internal fun resolveBangumiOverlaySwitchableQualityIds(
    acceptQuality: List<Int>
): List<Int> {
    return acceptQuality
        .filter { it > 0 }
        .distinct()
}

internal data class BangumiQualityOptions(
    val ids: List<Int>,
    val labels: List<String>
)

internal fun resolveBangumiQualityOptions(playData: BangumiVideoInfo): BangumiQualityOptions {
    val apiLabels = playData.acceptQuality.orEmpty()
        .mapIndexedNotNull { index, quality ->
            playData.acceptDescription.orEmpty().getOrNull(index)
                ?.takeIf(String::isNotBlank)
                ?.let { quality to it }
        }
        .toMap()
    val formatLabels = playData.supportFormats.orEmpty().associate { format ->
        format.quality to listOf(format.displayDesc, format.newDescription, format.description)
            .firstOrNull(String::isNotBlank)
            .orEmpty()
    }
    val ids = (
        playData.acceptQuality.orEmpty() +
            playData.supportFormats.orEmpty().map { it.quality } +
            playData.dash?.video.orEmpty().map { it.id }
        )
        .filter { it > 0 }
        .distinct()
        .sortedDescending()
    return BangumiQualityOptions(
        ids = ids,
        labels = ids.map { quality ->
            apiLabels[quality]
                ?: formatLabels[quality]?.takeIf(String::isNotBlank)
                ?: resolveBangumiQualityFallbackLabel(quality)
        }
    )
}

private fun resolveBangumiQualityFallbackLabel(quality: Int): String = when (quality) {
    127 -> localizedString(R.string.w12_pgm_q_8k, "8K 超高清")
    126 -> localizedString(R.string.w12_pgm_q_dolby_vision, "杜比视界")
    125 -> localizedString(R.string.w12_pgm_q_hdr, "HDR 真彩")
    120 -> localizedString(R.string.w12_pgm_q_4k, "4K 超清")
    116 -> localizedString(R.string.w12_pgm_q_1080p60, "1080P 60帧")
    112 -> localizedString(R.string.w12_pgm_q_1080p_plus, "1080P 高码率")
    100 -> localizedString(R.string.w12_pgm_q_ai_restore, "智能修复")
    80 -> localizedString(R.string.w12_pgm_q_1080p, "1080P 高清")
    74 -> localizedString(R.string.w12_pgm_q_720p60, "720P 60帧")
    64 -> localizedString(R.string.w12_pgm_q_720p, "720P 高清")
    32 -> localizedString(R.string.w12_pgm_q_480p, "480P 清晰")
    16 -> localizedString(R.string.w12_pgm_q_360p, "360P 流畅")
    6 -> localizedString(R.string.w12_pgm_q_240p, "240P 极速")
    else -> localizedString(R.string.w12_live_quality_code_fmt, "画质 $quality", quality)
}

internal fun buildBangumiOverlayPages(
    episodes: List<BangumiEpisode>
): List<Page> {
    return episodes.mapIndexed { index, episode ->
        Page(
            cid = episode.cid,
            page = index + 1,
            from = "bangumi",
            part = buildBangumiOverlayEpisodeLabel(episode),
            duration = (episode.duration / 1000L).coerceAtLeast(0L)
        )
    }
}

internal fun resolveBangumiOverlayCurrentPageIndex(
    episodes: List<BangumiEpisode>,
    currentEpisodeId: Long
): Int {
    return episodes.indexOfFirst { it.id == currentEpisodeId }
        .takeIf { it >= 0 }
        ?: 0
}

internal fun resolveBangumiEpisodeForPageSelection(
    episodes: List<BangumiEpisode>,
    selectedPageIndex: Int
): BangumiEpisode? {
    return episodes.getOrNull(selectedPageIndex)
}

internal fun resolveBangumiUnsupportedOverlayActionMessage(
    action: BangumiOverlayUnsupportedAction
): String {
    return when (action) {
        BangumiOverlayUnsupportedAction.LIKE -> localizedString(R.string.w12_pgm_unsupported_like, "番剧暂不支持点赞操作")
        BangumiOverlayUnsupportedAction.DISLIKE -> localizedString(R.string.w12_pgm_unsupported_dislike, "番剧暂不支持点踩操作")
        BangumiOverlayUnsupportedAction.COIN -> localizedString(R.string.w12_pgm_unsupported_coin, "番剧暂不支持投币操作")
    }
}

internal fun resolveBangumiOverlayShareTitle(
    title: String,
    subtitle: String
): String {
    return listOf(title.trim(), subtitle.trim())
        .filter { it.isNotBlank() }
        .joinToString(separator = " ")
        .ifBlank { localizedString(R.string.w12_pgm_channel_bangumi, "番剧") }
}

internal fun shouldShowBangumiOverlayDislikeAction(): Boolean = false

/**
 * 番剧手动起播待播态判定：
 * - 关闭自动播放且未手动点播时，从入页 Loading 到媒体就绪全程保持待播态，避免先露 00:00 控制栏再切封面；
 * - 加载失败或不可播放时让位给错误提示层，不再叠加待播按钮。
 */
internal fun resolveBangumiWaitingForManualStart(
    isLoadFailed: Boolean,
    playWhenReady: Boolean,
    currentPositionMs: Long,
    autoPlayEnabled: Boolean,
    hasManualStartPlaybackIntent: Boolean,
    hasPlayedCurrentMedia: Boolean,
): Boolean {
    if (isLoadFailed) return false
    return com.android.purebilibili.feature.video.ui.section.shouldKeepCoverForManualStart(
        playWhenReady = playWhenReady,
        currentPositionMs = currentPositionMs,
        autoPlayEnabled = autoPlayEnabled,
        hasManualStartPlaybackIntent = hasManualStartPlaybackIntent,
        hasPlayedCurrentMedia = hasPlayedCurrentMedia,
    )
}

/**
 * 番剧播放控制栏可见性：
 * 媒体尚未就绪（例如入页 Loading 阶段）或处于手动待播态时隐藏 00:00/00:00 控制栏。
 */
internal fun shouldShowBangumiPlayerControls(
    showControls: Boolean,
    waitingForManualStart: Boolean,
    mediaReady: Boolean,
    gestureActive: Boolean,
    isInPipMode: Boolean,
): Boolean = showControls && !waitingForManualStart && mediaReady && !gestureActive && !isInPipMode

/**
 * 番剧心跳写入本地进度门控：
 * 未实际起播前不得把 0ms 写入本地进度缓存，防止覆盖用户原有的续播位置。
 */
internal fun shouldSaveBangumiLocalProgressOnHeartbeat(
    bvid: String,
    isPlaying: Boolean,
    requirePlaying: Boolean,
    currentPositionMs: Long,
    epId: Long = 0L,
): Boolean {
    if (bvid.isBlank() && epId <= 0L) return false
    if (isPlaying) return true
    return !requirePlaying && currentPositionMs > 0L
}

internal data class BangumiPlaybackDebugSnapshot(
    val episodeId: Long = 0L,
    val cid: Long = 0L,
    val playbackState: Int = Player.STATE_IDLE,
    val playWhenReady: Boolean = false,
    val isPlaying: Boolean = false,
    val firstFrameRendered: Boolean = false,
    val lastVideoEvent: String = ""
) {
    fun resetForEpisode(
        episodeId: Long,
        cid: Long
    ): BangumiPlaybackDebugSnapshot {
        return BangumiPlaybackDebugSnapshot(
            episodeId = episodeId,
            cid = cid,
            lastVideoEvent = "waiting first frame"
        )
    }
}

internal fun resolveBangumiPlaybackDebugInfo(
    snapshot: BangumiPlaybackDebugSnapshot
): PlaybackDebugInfo {
    return PlaybackDebugInfo(
        playbackState = resolveBangumiPlaybackStateName(snapshot.playbackState),
        playWhenReady = snapshot.playWhenReady.toString(),
        isPlaying = snapshot.isPlaying.toString(),
        firstFrame = if (snapshot.firstFrameRendered) "rendered" else "",
        lastVideoEvent = buildBangumiPlaybackDebugEvent(snapshot)
    )
}

private fun resolveBangumiPlaybackStateName(playbackState: Int): String {
    return when (playbackState) {
        Player.STATE_IDLE -> "IDLE"
        Player.STATE_BUFFERING -> "BUFFERING"
        Player.STATE_READY -> "READY"
        Player.STATE_ENDED -> "ENDED"
        else -> "UNKNOWN"
    }
}

private fun buildBangumiPlaybackDebugEvent(
    snapshot: BangumiPlaybackDebugSnapshot
): String {
    val event = snapshot.lastVideoEvent.ifBlank {
        if (snapshot.firstFrameRendered) "first frame rendered" else "waiting first frame"
    }
    return "episode=${snapshot.episodeId} cid=${snapshot.cid} $event"
}

internal fun updateBangumiSuccessInteractionState(
    state: BangumiPlayerState.Success,
    isLiked: Boolean,
    coinCount: Int
): BangumiPlayerState.Success {
    return state.copy(
        isLiked = isLiked,
        coinCount = coinCount.coerceIn(0, 2)
    )
}

internal fun applyBangumiCoinResult(
    state: BangumiPlayerState.Success,
    coinDelta: Int,
    alsoLike: Boolean
): BangumiPlayerState.Success {
    return updateBangumiSuccessInteractionState(
        state = state,
        isLiked = state.isLiked || alsoLike,
        coinCount = state.coinCount + coinDelta
    )
}

private fun buildBangumiOverlayEpisodeLabel(
    episode: BangumiEpisode
): String {
    val primary = episode.title.trim()
    val secondary = episode.longTitle.trim()
    return listOf(primary, secondary)
        .filter { it.isNotBlank() }
        .joinToString(separator = " ")
        .ifBlank { localizedString(R.string.w12_pgm_ep_number_fmt, "第${episode.id}集", episode.id) }
}
