package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.ui.graphics.Color
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PlaybackDebugInfo(
    val resolution: String = "",
    val videoBitrate: String = "",
    val audioBitrate: String = "",
    val videoCodec: String = "",
    val audioCodec: String = "",
    val frameRate: String = "",
    val videoDecoder: String = "",
    val videoDecoderType: String = "",
    val videoDecoderPreference: String = "",
    val videoDecoderFallbackReason: String = "",
    val videoDecoderDropWarning: String = "",
    val audioDecoder: String = "",
    val playbackState: String = "",
    val playWhenReady: String = "",
    val isPlaying: String = "",
    val firstFrame: String = "",
    val droppedFrames: String = "",
    val bandwidthEstimate: String = "",
    val playerViewport: String = "",
    val cdnHost: String = "",
    val cdnIndex: String = "",
    val networkType: String = "",
    val forwardBuffer: String = "",
    val lastLoadError: String = "",
    val lastVideoEvent: String = "",
    val lastAudioEvent: String = ""
)

data class DebugStatRow(
    val label: String,
    val value: String
)

internal enum class PlaybackInsightLevel {
    LIVE,
    ATTENTION,
    UNAVAILABLE
}

internal enum class PlaybackInsightSection(
    val title: String,
    @androidx.annotation.StringRes val titleRes: Int,
) {
    OVERVIEW("概览", com.android.purebilibili.R.string.w9v_insight_tab_overview),
    VIDEO("视频", com.android.purebilibili.R.string.w9v_insight_tab_video),
    AUDIO("音频", com.android.purebilibili.R.string.w9v_insight_tab_audio),
    RUNTIME("播放", com.android.purebilibili.R.string.w9v_insight_tab_runtime),
    EVENTS("事件", com.android.purebilibili.R.string.w9v_insight_tab_events),
}

@androidx.compose.runtime.Composable
internal fun PlaybackInsightSection.localizedTitle(): String =
    androidx.compose.ui.res.stringResource(titleRes)

internal fun isSoftwareVideoDecoderType(videoDecoderType: String): Boolean {
    val trimmed = videoDecoderType.trim()
    return trimmed == "软件解码" || trimmed == "軟體解碼" || trimmed.equals("Software", ignoreCase = true)
}

internal data class PlaybackInsightPresentation(
    val summary: String,
    val level: PlaybackInsightLevel,
    val statusText: String,
    val sections: Map<PlaybackInsightSection, List<DebugStatRow>>
)

internal data class PlaybackInsightPanelLayoutPolicy(
    val widthDp: Int,
    val maxHeightDp: Int,
    val edgePaddingDp: Int
)

internal enum class CenterLoadingReason {
    QUALITY_SWITCH,
    SEEK_BUFFERING
}

internal data class CenterLoadingUiState(
    val reason: CenterLoadingReason,
    val primaryText: String,
    val secondaryText: String? = null
)

internal data class CenterLoadingVisualState(
    val indicatorColor: Color,
    val primaryTextColor: Color,
    val secondaryTextColor: Color
)

data class ProgressBarMarkerUiState(
    val segmentId: String,
    val category: String,
    val startFraction: Float,
    val endFraction: Float,
    val color: Color
)

internal enum class PlaybackIssueType {
    STUTTER,
    BLACK_SCREEN,
    NO_RESPONSE
}

enum class PlaybackUserActionType {
    PLAY,
    PAUSE
}

internal data class PlaybackIssueSignal(
    val type: PlaybackIssueType,
    val title: String,
    val message: String
)

private const val PLAYBACK_STUTTER_THRESHOLD_MS = 10_000L
private const val PLAYBACK_BLACK_SCREEN_THRESHOLD_MS = 5_000L
private const val PLAYBACK_NO_RESPONSE_THRESHOLD_MS = 2_000L

internal fun resolvePlaybackDebugRows(
    info: PlaybackDebugInfo,
    context: android.content.Context? = null,
): List<DebugStatRow> {
    val candidates = listOf(
        DebugStatRow("Resolution", info.resolution),
        DebugStatRow("Video bitrate", info.videoBitrate),
        DebugStatRow("Audio bitrate", info.audioBitrate),
        DebugStatRow("Video codec", info.videoCodec),
        DebugStatRow("Audio codec", info.audioCodec),
        DebugStatRow("Frame rate", info.frameRate),
        DebugStatRow("Video decoder", info.videoDecoder),
        DebugStatRow("Video decoder type", info.videoDecoderType),
        DebugStatRow("Video decoder preference", info.videoDecoderPreference),
        DebugStatRow(context?.getString(com.android.purebilibili.R.string.w9v_stat_decoder_fallback) ?: "解码方式说明", info.videoDecoderFallbackReason),
        DebugStatRow(context?.getString(com.android.purebilibili.R.string.w9v_stat_drop_diag) ?: "掉帧诊断", info.videoDecoderDropWarning),
        DebugStatRow("Audio decoder", info.audioDecoder),
        DebugStatRow("Playback state", info.playbackState),
        DebugStatRow("Play when ready", info.playWhenReady),
        DebugStatRow("Is playing", info.isPlaying),
        DebugStatRow("First frame", info.firstFrame),
        DebugStatRow("Dropped frames", info.droppedFrames),
        DebugStatRow("Bandwidth", info.bandwidthEstimate),
        DebugStatRow("Player viewport", info.playerViewport),
        DebugStatRow("CDN host", info.cdnHost),
        DebugStatRow("CDN index", info.cdnIndex),
        DebugStatRow("Network type", info.networkType),
        DebugStatRow("Forward buffer", info.forwardBuffer),
        DebugStatRow("Last load error", info.lastLoadError),
        DebugStatRow("Last video event", info.lastVideoEvent),
        DebugStatRow("Last audio event", info.lastAudioEvent)
    )
    return candidates.filter { it.value.isNotBlank() }
}

/** Cheap visibility projection; does not build formatted diagnostic rows or sections. */
internal fun resolvePlaybackInsightLevel(info: PlaybackDebugInfo): PlaybackInsightLevel {
    val decoder = info.videoDecoder.lowercase(Locale.ROOT)
    return when {
        (info.droppedFrames.toIntOrNull() ?: 0) > 0 || isSoftwareVideoDecoderType(info.videoDecoderType) || (info.videoDecoderType.isBlank() &&
            (decoder.contains("software") || decoder.contains("omx.google") || decoder.contains("c2.android"))) -> PlaybackInsightLevel.ATTENTION
        info == PlaybackDebugInfo() -> PlaybackInsightLevel.UNAVAILABLE
        else -> PlaybackInsightLevel.LIVE
    }
}

internal fun resolvePlaybackInsightPresentation(
    info: PlaybackDebugInfo,
    context: android.content.Context? = null,
): PlaybackInsightPresentation {
    fun lbl(@androidx.annotation.StringRes id: Int, fallback: String): String =
        context?.getString(id) ?: fallback
    val summaryParts = listOf(info.resolution, info.videoCodec, info.frameRate)
        .filter { it.isNotBlank() }
        .take(3)
    val droppedFrames = info.droppedFrames.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val usesSoftwareVideoDecoder = isSoftwareVideoDecoderType(info.videoDecoderType) ||
        (info.videoDecoderType.isBlank() && info.videoDecoder.lowercase(Locale.ROOT).let { decoder ->
            decoder.contains("software") || decoder.contains("omx.google") || decoder.contains("c2.android")
        })
    val rows = resolvePlaybackDebugRows(info, context)
    val (level, statusText) = when {
        rows.isEmpty() -> PlaybackInsightLevel.UNAVAILABLE to lbl(com.android.purebilibili.R.string.w9v_insight_waiting_data, "等待播放器数据")
        info.videoDecoderDropWarning.isNotBlank() -> PlaybackInsightLevel.ATTENTION to info.videoDecoderDropWarning
        droppedFrames > 0 -> PlaybackInsightLevel.ATTENTION to (context?.getString(com.android.purebilibili.R.string.w9v_insight_dropped_frames_fmt, droppedFrames) ?: "已记录 $droppedFrames 个掉帧")
        usesSoftwareVideoDecoder -> PlaybackInsightLevel.ATTENTION to lbl(com.android.purebilibili.R.string.w9v_insight_sw_decoder_active, "当前使用软件视频解码")
        else -> PlaybackInsightLevel.LIVE to lbl(com.android.purebilibili.R.string.w9v_insight_live_data, "实时数据")
    }
    val sections = linkedMapOf(
        PlaybackInsightSection.OVERVIEW to listOf(
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_resolution, "分辨率"), info.resolution),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_video_bitrate, "视频码率"), info.videoBitrate),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_audio_bitrate, "音频码率"), info.audioBitrate),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_bandwidth, "带宽估算"), info.bandwidthEstimate),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_viewport, "播放器视口"), info.playerViewport),
            DebugStatRow("CDN", listOf(info.cdnHost, info.cdnIndex).filter { it.isNotBlank() }.joinToString(" · ")),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_network, "网络"), info.networkType),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_forward_buffer, "前向缓冲"), info.forwardBuffer)
        ),
        PlaybackInsightSection.VIDEO to listOf(
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_video_codec, "视频编码"), info.videoCodec),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_frame_rate, "帧率"), info.frameRate),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_video_decoder, "视频解码器"), info.videoDecoder),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_actual_decoder_type, "实际解码类型"), info.videoDecoderType),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_decoder_pref, "创建时解码偏好"), info.videoDecoderPreference),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_decoder_fallback, "解码方式说明"), info.videoDecoderFallbackReason),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_drop_diag, "掉帧诊断"), info.videoDecoderDropWarning),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_dropped_frames, "掉帧"), info.droppedFrames)
        ),
        PlaybackInsightSection.AUDIO to listOf(
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_audio_codec, "音频编码"), info.audioCodec),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_audio_decoder, "音频解码器"), info.audioDecoder)
        ),
        PlaybackInsightSection.RUNTIME to listOf(
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_playback_state, "播放状态"), info.playbackState),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_play_when_ready, "准备播放"), info.playWhenReady),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_is_playing, "正在播放"), info.isPlaying),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_first_frame, "首帧"), info.firstFrame)
        ),
        PlaybackInsightSection.EVENTS to listOf(
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_last_load_error, "最近加载错误"), info.lastLoadError),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_last_video_event, "最近视频事件"), info.lastVideoEvent),
            DebugStatRow(lbl(com.android.purebilibili.R.string.w9v_stat_last_audio_event, "最近音频事件"), info.lastAudioEvent)
        )
    ).mapValues { (_, sectionRows) -> sectionRows.filter { it.value.isNotBlank() } }
        .filterValues { it.isNotEmpty() }

    return PlaybackInsightPresentation(
        summary = summaryParts.joinToString(" · ").ifBlank {
            info.playbackState.ifBlank { lbl(com.android.purebilibili.R.string.w9v_insight_waiting_data, "等待播放器数据") }
        },
        level = level,
        statusText = statusText,
        sections = sections
    )
}

internal fun shouldShowPlaybackInsightHud(
    mode: PlayerSettingsStore.PlayerInsightMode,
    hasMeasuredData: Boolean,
    controlsVisible: Boolean,
    screenLocked: Boolean,
    level: PlaybackInsightLevel
): Boolean {
    if (mode == PlayerSettingsStore.PlayerInsightMode.OFF ||
        !hasMeasuredData ||
        screenLocked
    ) {
        return false
    }
    return controlsVisible ||
        mode == PlayerSettingsStore.PlayerInsightMode.ALWAYS ||
        level == PlaybackInsightLevel.ATTENTION
}

internal fun resolvePlaybackInsightPanelLayoutPolicy(
    screenWidthDp: Int,
    screenHeightDp: Int
): PlaybackInsightPanelLayoutPolicy {
    val edgePaddingDp = 16
    val availableWidthDp = (screenWidthDp - edgePaddingDp * 2).coerceAtLeast(0)
    val availableHeightDp = (screenHeightDp - edgePaddingDp * 2).coerceAtLeast(0)
    val isLandscape = screenWidthDp > screenHeightDp
    val targetWidthDp = if (isLandscape) {
        (screenWidthDp * 0.42f).toInt().coerceIn(320, 440)
    } else {
        availableWidthDp.coerceAtMost(440)
    }
    val targetMaxHeightDp = if (isLandscape) {
        availableHeightDp.coerceAtMost(360)
    } else {
        (screenHeightDp * 0.68f).toInt().coerceAtMost(520)
    }
    return PlaybackInsightPanelLayoutPolicy(
        widthDp = targetWidthDp.coerceAtMost(availableWidthDp),
        maxHeightDp = targetMaxHeightDp.coerceAtMost(availableHeightDp),
        edgePaddingDp = edgePaddingDp
    )
}

internal fun appendPlaybackDiagnosticEvent(
    current: List<String>,
    event: String,
    maxEntries: Int = 40
): List<String> {
    val normalizedEvent = event.trim()
    if (normalizedEvent.isBlank()) return current

    val next = buildList {
        addAll(current.takeLast((maxEntries - 1).coerceAtLeast(0)))
        if (current.lastOrNull() != normalizedEvent) {
            add(normalizedEvent)
        }
    }
    return next.takeLast(maxEntries)
}

internal fun resolvePlaybackDiagnosticEvents(
    current: List<String>,
    event: String,
    diagnosticsEnabled: Boolean,
    maxEntries: Int = 40
): List<String> {
    if (!diagnosticsEnabled) return current
    return appendPlaybackDiagnosticEvent(
        current = current,
        event = event,
        maxEntries = maxEntries
    )
}

internal fun shouldMonitorPlaybackIssues(
    diagnosticsEnabled: Boolean,
    bufferingStartedAtMs: Long,
    waitingFirstFrameStartedAtMs: Long,
    hasPendingUserAction: Boolean
): Boolean {
    return diagnosticsEnabled &&
        (bufferingStartedAtMs > 0L || waitingFirstFrameStartedAtMs > 0L || hasPendingUserAction)
}

internal fun buildPlaybackDiagnosticReport(
    title: String,
    bvid: String,
    cid: Long,
    currentPositionMs: Long,
    bufferedPositionMs: Long,
    debugInfo: PlaybackDebugInfo,
    recentEvents: List<String>,
    generatedAtMillis: Long = System.currentTimeMillis()
): String {
    val generatedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())
        .format(Date(generatedAtMillis))
    val debugRows = resolvePlaybackDebugRows(debugInfo)

    return buildString {
        appendLine("BiliPai Player Diagnostics")
        appendLine("Generated at: $generatedAt")
        if (title.isNotBlank()) appendLine("Title: $title")
        if (bvid.isNotBlank()) appendLine("BVID: $bvid")
        if (cid > 0L) appendLine("CID: $cid")
        appendLine("Position: ${FormatUtils.formatDuration(currentPositionMs)}")
        appendLine("Buffered: ${FormatUtils.formatDuration(bufferedPositionMs)}")
        if (debugRows.isNotEmpty()) {
            appendLine()
            appendLine("Playback stats:")
            debugRows.forEach { row ->
                appendLine("${row.label}: ${row.value}")
            }
        }
        if (recentEvents.isNotEmpty()) {
            appendLine()
            appendLine("Recent events:")
            recentEvents.forEach { event ->
                appendLine("- $event")
            }
        }
    }.trim()
}

internal fun resolvePlaybackIssueSignal(
    playbackState: Int,
    playWhenReady: Boolean,
    firstFrameRendered: Boolean,
    bufferingDurationMs: Long,
    waitingFirstFrameDurationMs: Long,
    context: android.content.Context? = null,
): PlaybackIssueSignal? {
    if (!playWhenReady) return null

    if (playbackState == androidx.media3.common.Player.STATE_BUFFERING &&
        bufferingDurationMs >= PLAYBACK_STUTTER_THRESHOLD_MS
    ) {
        return PlaybackIssueSignal(
            type = PlaybackIssueType.STUTTER,
            title = context?.getString(com.android.purebilibili.R.string.w9v_issue_stutter_title) ?: "检测到播放卡顿",
            message = context?.getString(com.android.purebilibili.R.string.w9v_issue_stutter_msg) ?: "播放器长时间处于缓冲状态，可以一键导出诊断日志。"
        )
    }

    if (playbackState == androidx.media3.common.Player.STATE_READY &&
        !firstFrameRendered &&
        waitingFirstFrameDurationMs >= PLAYBACK_BLACK_SCREEN_THRESHOLD_MS
    ) {
        return PlaybackIssueSignal(
            type = PlaybackIssueType.BLACK_SCREEN,
            title = context?.getString(com.android.purebilibili.R.string.w9v_issue_black_title) ?: "检测到疑似黑屏",
            message = context?.getString(com.android.purebilibili.R.string.w9v_issue_black_msg) ?: "播放器已经准备完成但首帧迟迟未出现，可以一键导出诊断日志。"
        )
    }

    return null
}

internal fun resolvePlaybackActionNoResponseSignal(
    actionType: PlaybackUserActionType,
    actionAgeMs: Long,
    hasPlayerResponded: Boolean,
    context: android.content.Context? = null,
): PlaybackIssueSignal? {
    if (hasPlayerResponded || actionAgeMs < PLAYBACK_NO_RESPONSE_THRESHOLD_MS) return null

    val actionLabel = when (actionType) {
        PlaybackUserActionType.PLAY -> context?.getString(com.android.purebilibili.R.string.w9v_play) ?: "播放"
        PlaybackUserActionType.PAUSE -> context?.getString(com.android.purebilibili.R.string.w9v_pause) ?: "暂停"
    }
    return PlaybackIssueSignal(
        type = PlaybackIssueType.NO_RESPONSE,
        title = context?.getString(com.android.purebilibili.R.string.w9v_issue_unresponsive_title) ?: "检测到点击无响应",
        message = context?.getString(com.android.purebilibili.R.string.w9v_issue_unresponsive_msg_fmt, actionLabel)
            ?: "用户点击${actionLabel}后播放器状态没有及时变化，可以一键导出诊断日志。"
    )
}

internal fun resolveCenterLoadingUiState(
    isBuffering: Boolean,
    isQualitySwitching: Boolean,
    isSeekTransitionPending: Boolean,
    playWhenReady: Boolean,
    isPlaying: Boolean,
    bandwidthEstimate: String,
    playbackState: Int = androidx.media3.common.Player.STATE_READY,
    context: android.content.Context? = null,
): CenterLoadingUiState? {
    if (playbackState == androidx.media3.common.Player.STATE_ENDED) return null
    val bandwidthLabel = bandwidthEstimate.trim().ifBlank { null }
    return when {
        isBuffering && isQualitySwitching -> {
            val switching = context?.getString(com.android.purebilibili.R.string.w9v_loading_switching_quality) ?: "正在切换清晰度..."
            CenterLoadingUiState(
                reason = CenterLoadingReason.QUALITY_SWITCH,
                primaryText = bandwidthLabel ?: switching,
                secondaryText = bandwidthLabel?.let { switching }
            )
        }
        isSeekTransitionPending && playWhenReady && !isPlaying -> {
            CenterLoadingUiState(
                reason = CenterLoadingReason.SEEK_BUFFERING,
                primaryText = if (isBuffering) {
                    bandwidthLabel ?: (context?.getString(com.android.purebilibili.R.string.w9v_loading_buffering) ?: "正在缓冲...")
                } else {
                    context?.getString(com.android.purebilibili.R.string.w9v_loading_resuming) ?: "正在恢复播放..."
                },
                secondaryText = if (isBuffering) {
                    context?.getString(com.android.purebilibili.R.string.w9v_loading_seeking) ?: "正在定位新进度..."
                } else {
                    context?.getString(com.android.purebilibili.R.string.w9v_loading_catching_up) ?: "正在等待视频重新跟上进度..."
                }
            )
        }
        else -> null
    }
}

internal fun resolveCenterLoadingVisualState(
    themePrimary: Color
): CenterLoadingVisualState {
    return CenterLoadingVisualState(
        indicatorColor = themePrimary,
        primaryTextColor = themePrimary,
        secondaryTextColor = Color.White.copy(alpha = 0.76f)
    )
}

internal sealed interface CenterBufferingSlotState {
    data object Rebuffering : CenterBufferingSlotState
    data class DetailedLoading(
        val primaryText: String,
        val secondaryText: String? = null,
    ) : CenterBufferingSlotState
}

/**
 * 统一解析播放器中央的单一缓冲指示器槽位：
 * - 首帧前（`!hasRenderedFirstFrame`）或外层起播 Loading 活跃（`startupLoadingActive`）时返回 `null`，
 *   避免与 [VideoPlayerSection] 的起播加载指示器重叠；
 * - 居中播放按钮可见（`showCenterPlaybackControl`）时返回 `null`，由按钮自身展示加载态；
 * - 其余状态按 `centerLoadingUiState > isQualitySwitching > showRebufferingIndicator` 互斥收敛为单一视图。
 */
internal fun resolveCenterBufferingSlotState(
    loadingIndicatorsActive: Boolean,
    showCenterPlaybackControl: Boolean,
    startupLoadingActive: Boolean,
    hasRenderedFirstFrame: Boolean,
    showRebufferingIndicator: Boolean,
    centerLoadingUiState: CenterLoadingUiState?,
    isQualitySwitching: Boolean,
    context: android.content.Context? = null,
): CenterBufferingSlotState? {
    if (!loadingIndicatorsActive || showCenterPlaybackControl || startupLoadingActive || !hasRenderedFirstFrame) {
        return null
    }
    return when {
        centerLoadingUiState != null -> CenterBufferingSlotState.DetailedLoading(
            primaryText = centerLoadingUiState.primaryText,
            secondaryText = centerLoadingUiState.secondaryText,
        )
        isQualitySwitching -> CenterBufferingSlotState.DetailedLoading(
            primaryText = context?.getString(com.android.purebilibili.R.string.w9v_loading_switching_quality) ?: "正在切换清晰度...",
        )
        showRebufferingIndicator -> CenterBufferingSlotState.Rebuffering
        else -> null
    }
}

internal fun resolveSponsorProgressBarMarkers(
    durationMs: Long,
    markers: List<SponsorProgressMarker>
): List<ProgressBarMarkerUiState> {
    if (durationMs <= 0L || markers.isEmpty()) return emptyList()
    return markers.mapNotNull { marker ->
        val startFraction = (marker.startTimeMs.toFloat() / durationMs).coerceIn(0f, 1f)
        val endFraction = (marker.endTimeMs.toFloat() / durationMs).coerceIn(0f, 1f)
        if (endFraction <= startFraction) {
            null
        } else {
            ProgressBarMarkerUiState(
                segmentId = marker.segmentId,
                category = marker.category,
                startFraction = startFraction,
                endFraction = endFraction,
                color = resolveSponsorProgressMarkerColor(marker.category, marker.colorHex)
            )
        }
    }
}

internal fun resolveSponsorMarkerAtSeekPosition(
    positionMs: Long,
    durationMs: Long,
    markers: List<SponsorProgressMarker>,
): SponsorProgressMarker? {
    if (positionMs < 0L || markers.isEmpty()) return null
    val rangeMatch = markers.firstOrNull { marker ->
        marker.actionType != com.android.purebilibili.data.model.response.SponsorActionType.FULL &&
            marker.endTimeMs > marker.startTimeMs &&
            positionMs in marker.startTimeMs..marker.endTimeMs
    }
    if (rangeMatch != null) return rangeMatch
    val poiToleranceMs = if (durationMs > 0L) maxOf(1_500L, durationMs / 120L) else 1_500L
    return markers.firstOrNull { marker ->
        marker.actionType == com.android.purebilibili.data.model.response.SponsorActionType.POI &&
            kotlin.math.abs(positionMs - marker.startTimeMs) <= poiToleranceMs
    }
}

internal fun formatSponsorSeekPreviewLabel(marker: SponsorProgressMarker): String {
    val categoryName = SponsorCategory.getCategoryName(marker.category)
    return if (marker.actionType == com.android.purebilibili.data.model.response.SponsorActionType.POI ||
        marker.endTimeMs <= marker.startTimeMs
    ) {
        "$categoryName · ${formatCompactSponsorTime(marker.startTimeMs)}"
    } else {
        "$categoryName · ${formatCompactSponsorTime(marker.startTimeMs)}-${formatCompactSponsorTime(marker.endTimeMs)}"
    }
}

private fun formatCompactSponsorTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds.coerceAtLeast(0L)) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(java.util.Locale.ROOT, hours, minutes, seconds)
    } else {
        "%02d:%02d".format(java.util.Locale.ROOT, minutes, seconds)
    }
}

private fun resolveSponsorProgressMarkerColor(category: String, colorHex: String?): Color {
    colorHex?.let { hex ->
        runCatching { return Color(android.graphics.Color.parseColor(hex)) }
    }
    return if (category == SponsorCategory.SPONSOR) {
        Color(0xFFFF8A65)
    } else {
        Color(0xFFFDE68A).copy(alpha = 0.72f)
    }
}
