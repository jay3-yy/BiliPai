package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ClosedCaptionOff
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.ViewSidebar
import com.android.purebilibili.feature.video.screen.LocalTabletTheaterModeController
import androidx.compose.runtime.*
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.player.resolveProgressFraction as resolveSharedProgressFraction
import com.android.purebilibili.data.model.response.AiAudioInfo
import com.android.purebilibili.data.model.response.SponsorProgressMarker
import com.android.purebilibili.plugin.sdk.Anime4KPreset
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import com.android.purebilibili.feature.video.playback.policy.resolveDisplayedPlaybackTransitionPosition
import com.android.purebilibili.feature.video.progress.PbpRidgeSample
import com.android.purebilibili.feature.video.subtitle.SubtitleDisplayMode
import com.android.purebilibili.feature.video.subtitle.SubtitleTrackOption
import com.android.purebilibili.feature.video.ui.components.PlayerListPopupPlacement
import com.android.purebilibili.feature.video.ui.components.PlayerSelectionItem
import com.android.purebilibili.feature.video.ui.components.PlayerSelectionPopup
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.feature.video.ui.components.localizedDisplayName

data class PlayerProgress(
    val current: Long = 0L,
    val duration: Long = 0L,
    val buffered: Long = 0L
)

internal fun resolveSeekableDurationMs(
    playbackDurationMs: Long,
    fallbackDurationMs: Long
): Long {
    return if (playbackDurationMs > 0L) {
        playbackDurationMs
    } else {
        fallbackDurationMs.coerceAtLeast(0L)
    }
}

internal fun resolveDisplayedPlayerProgress(
    progress: PlayerProgress,
    previewPositionMs: Long?,
    previewActive: Boolean,
    playbackTransitionPositionMs: Long? = null
): PlayerProgress {
    val safeDuration = progress.duration.coerceAtLeast(0L)
    if (previewActive && previewPositionMs != null) {
        val resolvedCurrent = if (safeDuration > 0L) {
            previewPositionMs.coerceIn(0L, safeDuration)
        } else {
            previewPositionMs.coerceAtLeast(0L)
        }
        return progress.copy(current = resolvedCurrent)
    }

    val heldCurrent = resolveDisplayedPlaybackTransitionPosition(
        playerPositionMs = progress.current,
        transitionPositionMs = playbackTransitionPositionMs
    )
    val resolvedCurrent = if (safeDuration > 0L) {
        heldCurrent.coerceIn(0L, safeDuration)
    } else {
        heldCurrent.coerceAtLeast(0L)
    }
    return progress.copy(current = resolvedCurrent)
}

internal fun resolveDisplayedPlayerProgressWithOverride(
    progress: PlayerProgress,
    overridePositionMs: Long?
): PlayerProgress {
    val resolvedCurrent = overridePositionMs ?: return progress
    val safeDuration = progress.duration.coerceAtLeast(0L)
    val clampedCurrent = if (safeDuration > 0L) {
        resolvedCurrent.coerceIn(0L, safeDuration)
    } else {
        resolvedCurrent.coerceAtLeast(0L)
    }
    return progress.copy(current = clampedCurrent)
}

internal fun resolveSeekPreviewTargetPositionMs(
    displayPositionMs: Long,
    dragTargetPositionMs: Long,
    isSeekScrubbing: Boolean
): Long {
    return if (isSeekScrubbing) {
        dragTargetPositionMs.coerceAtLeast(0L)
    } else {
        displayPositionMs.coerceAtLeast(0L)
    }
}

internal fun resolveSeekDragCommitPositionMs(
    dragStartPositionMs: Long,
    latestDragPositionMs: Long
): Long {
    return if (latestDragPositionMs >= 0L) {
        latestDragPositionMs
    } else {
        dragStartPositionMs.coerceAtLeast(0L)
    }
}

internal fun resolveProgressFraction(
    positionMs: Long,
    durationMs: Long
): Float {
    return resolveSharedProgressFraction(positionMs, durationMs)
}

internal fun resolveSeekPositionFromTouch(
    touchX: Float,
    containerWidthPx: Float,
    durationMs: Long
): Long {
    if (durationMs <= 0L || containerWidthPx <= 0f) return 0L
    val fraction = (touchX / containerWidthPx).coerceIn(0f, 1f)
    return (durationMs.toFloat() * fraction).roundToInt().toLong().coerceIn(0L, durationMs)
}

internal fun shouldCancelSeekDragOnPointerInputCompletion(
    dragInProgress: Boolean
): Boolean = dragInProgress

/**
 * Seek tap/drag must live on a shared outer container that wraps both the chapter label and the
 * track. Placing gestures on a track sibling loses pointer DOWN to the chapter [clickable].
 */
enum class VideoProgressBarSeekGestureHost {
    SharedOuterContainer
}

internal fun resolveVideoProgressBarSeekGestureHost(
    @Suppress("UNUSED_PARAMETER") hasChapterLabel: Boolean
): VideoProgressBarSeekGestureHost {
    // Always use a shared outer host. Chapter videos previously broke scrubbing when seek
    // gestures lived on a track sibling under the chapter label's clickable hit target.
    return VideoProgressBarSeekGestureHost.SharedOuterContainer
}





internal fun resolveSubtitlePanelTrackOptions(trackOptions: List<SubtitleTrackOption>): List<SubtitleTrackOption> =
    trackOptions.filter { it.trackKey.isNotBlank() && it.label.isNotBlank() }.distinctBy { it.trackKey }

/**
 * PiliPlus' single bottom layout in all four modes. Optional entries follow content capabilities,
 * not material. Only ratio/quality have the reference fullscreen-or-500dp visibility gate.
 */
@Composable
fun BottomControlBar(
    progress: PlayerProgress = PlayerProgress(),
    isFullscreen: Boolean,
    onSeek: (Long) -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    viewportWidthDpOverride: Int? = null,
    viewportIsLandscape: Boolean = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE,
    currentSpeed: Float = 1f,
    currentRatio: VideoAspectRatio = VideoAspectRatio.FIT,
    currentQualityLabel: String = "",
    onSpeedClick: () -> Unit = {},
    onPortraitFullscreen: (() -> Unit)? = null,
    onRatioClick: () -> Unit = {},
    onQualityClick: () -> Unit = {},
    hasEpisodeEntry: Boolean = false,
    onEpisodeClick: () -> Unit = {},
    onPreviousEpisodeClick: () -> Unit = {},
    onNextEpisodeClick: () -> Unit = {},
    onActionBoundsChanged: (PlayerControlAnchor, IntRect) -> Unit = { _, _ -> },
    onActionSourceChanged: (PlayerControlAnchor, com.android.purebilibili.core.ui.components.AppGlassMenuSource) -> Unit = { _, _ -> },
    subtitleControlState: SubtitleControlUiState = SubtitleControlUiState(),
    subtitleControlCallbacks: SubtitleControlCallbacks = SubtitleControlCallbacks(),
    aiAudioInfo: AiAudioInfo? = null,
    currentAudioLang: String? = null,
    onAudioLangChange: (String) -> Unit = {},
    anime4kAvailable: Boolean = false,
    anime4kEnabled: Boolean = false,
    videoEnhancementAlgorithm: VideoEnhancementAlgorithm = VideoEnhancementAlgorithm.ANIME4K,
    anime4kPreset: Anime4KPreset = Anime4KPreset.FAST,
    onAnime4kToggle: (Boolean) -> Unit = {},
    onVideoEnhancementAlgorithmChange: (VideoEnhancementAlgorithm) -> Unit = {},
    onAnime4kPresetChange: (Anime4KPreset) -> Unit = {},
    heatmapEnabled: Boolean = true,
    onHeatmapToggle: () -> Unit = {},
    showViewPoints: Boolean = true,
    showChapterSegmentBar: Boolean = true,
    onViewPointsToggle: () -> Unit = {},
    videoshotData: com.android.purebilibili.data.model.response.VideoshotData? = null,
    videoAspectRatio: Float? = null,
    viewPoints: List<com.android.purebilibili.data.model.response.ViewPoint> = emptyList(),
    sponsorMarkers: List<SponsorProgressMarker> = emptyList(),
    pbpRidgeSamples: List<PbpRidgeSample> = emptyList(),
    abLoopPointAMs: Long? = null,
    abLoopPointBMs: Long? = null,
    onChapterClick: () -> Unit = {},
    onChapterSeek: (Long) -> Unit = onSeek,
    onToggleChapterBarPosition: (() -> Unit)? = null,
    onSeekStart: () -> Unit = {},
    onSeekDragStart: (Long) -> Unit = {},
    onSeekDragUpdate: (Long) -> Unit = {},
    onSeekDragCancel: () -> Unit = {},
    seekPositionMs: Long = progress.current,
    isSeekScrubbing: Boolean = false,
    seekPositionProvider: (() -> Long)? = null,
    progressProvider: () -> PlayerProgress = { progress },
    onFloatingPanelVisibilityChange: (Boolean) -> Unit = {},
    simplifiedPortrait: Boolean = false,
    portraitFullscreenChrome: Boolean = isFullscreen && simplifiedPortrait,
    menuRequest: PlayerControlAnchor? = null,
    onMenuRequestConsumed: () -> Unit = {},
    showPlayPauseButton: Boolean = false,
    isPlaying: Boolean = false,
    onPlayPauseClick: () -> Unit = {},
    isMuted: Boolean = false,
    onMuteToggle: (() -> Unit)? = null,
    danmakuEnabled: Boolean = true,
    onDanmakuToggle: () -> Unit = {},
    onSendDanmakuClick: () -> Unit = {},
    showFullscreenSpeedAction: Boolean = true,
    showFullscreenQualityAction: Boolean = true,
    onBottomActionOverflow: ((Set<PlayerControlAnchor>) -> Unit)? = null,
) {
    val glass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    // 玻璃时间和文字胶囊对齐圆形按钮；MD3、Miuix 保留原生 30dp 控件高度。
    val controlContentHeight = if (glass) PlayerGlassIconButtonSize else 30.dp

    val menuSources = PlayerControlAnchor.entries.associateWith {
        com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
    }
    val widthDp = viewportWidthDpOverride ?: LocalConfiguration.current.screenWidthDp
    val compactInline = !isFullscreen &&
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    val slotWidth = if (viewportIsLandscape && isFullscreen) 42.dp else 35.dp
    val showExtendedOptions = isFullscreen || widthDp >= 500
    // 画面宽高描述视频视口，不代表页面方向；竖屏页面播放横向视频也属于内嵌控制栏。
    val showInlineQuality = !isFullscreen
    val displayPosition = { (seekPositionProvider?.invoke() ?: seekPositionMs).coerceAtLeast(0L) }
    val progressLayout = remember(widthDp) {
        resolveVideoProgressBarLayoutPolicy(widthDp).copy(
            baseHeightWithoutChapterDp = 14,
            baseHeightWithChapterDp = 14,
            touchContainerHeightDp = 14,
            trackHeightDp = 3.5f,
            thumbIdleSizeDp = 14,
            thumbDraggingSizeDp = 14,
        )
    }
    val bounds = remember(isFullscreen, viewportIsLandscape) {
        mutableStateMapOf<PlayerControlAnchor, IntRect>()
    }
    var localMenu by remember(isFullscreen, viewportIsLandscape) { mutableStateOf<PlayerControlAnchor?>(null) }
    LaunchedEffect(menuRequest) {
        if (menuRequest != null) {
            localMenu = menuRequest
            onMenuRequestConsumed()
        }
    }
    val latestVisibility by rememberUpdatedState(onFloatingPanelVisibilityChange)
    LaunchedEffect(localMenu) { latestVisibility(localMenu != null) }
    DisposableEffect(Unit) { onDispose { latestVisibility(false) } }
    fun anchor(action: PlayerControlAnchor, tag: String): Modifier =
        Modifier.testTag(tag).playerActionBounds {
            bounds[action] = it
            onActionBoundsChanged(action, it)
            onActionSourceChanged(action, menuSources.getValue(action))
        }.appGlassMenuSource(menuSources.getValue(action))
    val density = LocalDensity.current
    // 竖屏全屏使用独立布局；内嵌、横屏与小窗竖向全屏保留原有参数、槽位与菜单行为。
    if (portraitFullscreenChrome) {
        // 进度条继承播放器采样许可，按钮行仍沿用竖屏原生布局。
        val portraitControlsTheme = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
        var fineScrubbingActive by remember { mutableStateOf(false) }
        LaunchedEffect(isSeekScrubbing) {
            if (!isSeekScrubbing) fineScrubbingActive = false
        }
        val reducedMotion = com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
        val bottomControlsAlpha by animateFloatAsState(
            targetValue = if (fineScrubbingActive) 0f else 1f,
            animationSpec = tween(durationMillis = if (reducedMotion) 0 else 130),
            label = "portrait_bottom_controls_fine_scrub_alpha",
        )
        Column(
            modifier = modifier
                .fillMaxWidth()
                .semantics { testTagsAsResourceId = true }
                .windowInsetsPadding(playerControlHorizontalInsets(true, true))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 4.dp, vertical = 8.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(40.dp)) {
                PlayerControlProgressBar(
                    progressProvider = progressProvider,
                    displayPositionProvider = displayPosition,
                    isSeekScrubbing = isSeekScrubbing,
                    layoutPolicy = progressLayout.copy(
                        trackHeightDp = if (isSeekScrubbing) 5f else 2f,
                        thumbIdleSizeDp = 0,
                        thumbDraggingSizeDp = 12,
                    ),
                    seekAreaHeight = 40.dp,
                    horizontalSeekOnly = true,
                    fineScrubBottomOffsetDp = PILI_PLAYER_BOTTOM_ROW_HEIGHT_DP.dp,
                    onFineScrubbingChanged = { fineScrubbingActive = it },
                    onSeek = onSeek,
                    onSeekStart = onSeekStart,
                    onSeekDragStart = onSeekDragStart,
                    onSeekDragUpdate = onSeekDragUpdate,
                    onSeekDragCancel = onSeekDragCancel,
                    videoshotData = videoshotData,
                    videoAspectRatio = videoAspectRatio,
                    viewPoints = if (showViewPoints) viewPoints else emptyList(),
                    sponsorMarkers = sponsorMarkers,
                    pbpRidgeSamples = if (heatmapEnabled) pbpRidgeSamples else emptyList(),
                    abLoopPointAMs = abLoopPointAMs,
                    abLoopPointBMs = abLoopPointBMs,
                    currentChapterProvider = { null },
                    onChapterClick = onChapterClick,
                    modifier = Modifier
                        .align(androidx.compose.ui.Alignment.BottomCenter)
                        .testTag("player_progress")
                        .wrapContentHeight(androidx.compose.ui.Alignment.Bottom, unbounded = true),
                )
            }
            CompositionLocalProvider(
                com.android.purebilibili.core.ui.LocalAppThemeConfig provides portraitControlsTheme.copy(liquidGlassEnabled = false),
                LocalPlayerControlGlassEnabled provides false,
            ) {
                PortraitPlaybackControls(
                    isPlaying = isPlaying,
                    onPlayPause = onPlayPauseClick,
                    positionProvider = displayPosition,
                    durationProvider = { progressProvider().duration },
                    speed = currentSpeed,
                    quality = currentQualityLabel,
                    onSpeedClick = onSpeedClick,
                    onQualityClick = onQualityClick,
                    speedModifier = anchor(PlayerControlAnchor.SPEED, "player_speed_action")
                        .appElasticPress(enabled = false, immediatePress = false),
                    qualityModifier = anchor(PlayerControlAnchor.QUALITY, "player_quality_action")
                        .appElasticPress(enabled = false, immediatePress = false),
                    danmakuEnabled = danmakuEnabled,
                    onDanmakuToggle = onDanmakuToggle,
                    onSendDanmakuClick = onSendDanmakuClick,
                    subtitleControlState = subtitleControlState,
                    onSubtitleClick = { localMenu = PlayerControlAnchor.SUBTITLE },
                    subtitleModifier = anchor(PlayerControlAnchor.SUBTITLE, "player_subtitle_action"),
                    isMuted = isMuted,
                    onMuteToggle = onMuteToggle,
                    onExitFullscreen = onToggleFullscreen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = bottomControlsAlpha }
                        .testTag("player_control_row"),
                )
            }
        }
    } else {
        // Reference player chrome uses fixed 13sp labels; menus still respect system font scaling.
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f)) {
            var fineScrubbingActive by remember { mutableStateOf(false) }
            LaunchedEffect(isSeekScrubbing) {
                if (!isSeekScrubbing) fineScrubbingActive = false
            }
            val reducedMotion = com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
            val bottomControlsAlpha by animateFloatAsState(
                targetValue = if (fineScrubbingActive) 0f else 1f,
                animationSpec = tween(durationMillis = if (reducedMotion) 0 else 130),
                label = "bottom_controls_fine_scrub_alpha",
            )
            val progressGapDp = if (compactInline) 2 else PILI_PLAYER_PROGRESS_GAP_DP
            Column(
                modifier = modifier.fillMaxWidth()
                    .semantics { testTagsAsResourceId = true }
                    .windowInsetsPadding(playerControlHorizontalInsets(isFullscreen, !viewportIsLandscape))
                    .padding(vertical = PILI_PLAYER_BOTTOM_VERTICAL_PADDING_DP.dp),
            ) {
                val seekInsets = WindowInsets.systemGestures.only(WindowInsetsSides.Horizontal).union(
                    WindowInsets(left = 20.dp, right = 20.dp),
                )
                val hasSegments = showViewPoints && showChapterSegmentBar && viewPoints.isNotEmpty()
                val progressSlotHeight = if (hasSegments) PILI_PLAYER_CHAPTER_PROGRESS_HEIGHT_DP
                    else PILI_PLAYER_PROGRESS_HEIGHT_DP
                val seekAreaHeightDp = if (hasSegments) PILI_PLAYER_CHAPTER_PROGRESS_HEIGHT_DP
                    else PILI_PLAYER_PROGRESS_TOUCH_HEIGHT_DP
                val chapterTop = (seekAreaHeightDp - progressSlotHeight).coerceAtLeast(0)
                Box(
                    Modifier.windowInsetsPadding(seekInsets)
                        .padding(bottom = progressGapDp.dp)
                        .height(progressSlotHeight.dp),
                ) {
                    PlayerControlProgressBar(
                        progressProvider = progressProvider,
                        displayPositionProvider = displayPosition,
                        isSeekScrubbing = isSeekScrubbing,
                        layoutPolicy = progressLayout,
                        seekAreaHeight = seekAreaHeightDp.dp,
                        fineScrubBottomOffsetDp = (PILI_PLAYER_BOTTOM_ROW_HEIGHT_DP + progressGapDp).dp,
                        onFineScrubbingChanged = { fineScrubbingActive = it },
                        onSeek = onSeek,
                        onSeekStart = onSeekStart,
                        onSeekDragStart = onSeekDragStart,
                        onSeekDragUpdate = onSeekDragUpdate,
                        onSeekDragCancel = onSeekDragCancel,
                        videoshotData = videoshotData,
                        videoAspectRatio = videoAspectRatio,
                        viewPoints = if (showViewPoints) viewPoints else emptyList(),
                        sponsorMarkers = sponsorMarkers,
                        pbpRidgeSamples = if (heatmapEnabled) pbpRidgeSamples else emptyList(),
                        abLoopPointAMs = abLoopPointAMs,
                        abLoopPointBMs = abLoopPointBMs,
                        currentChapterProvider = { null },
                        onChapterClick = onChapterClick,
                        chapterBar = if (hasSegments) ({
                            PlayerControlViewPointSegments(
                                progressProvider = progressProvider,
                                positionProvider = displayPosition,
                                viewPoints = viewPoints,
                                onSeek = onChapterSeek,
                                spacing = 0.dp,
                                onChapterListClick = onChapterClick,
                                isPlacedAtTop = false,
                                onTogglePosition = onToggleChapterBarPosition,
                                modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter)
                                    .padding(top = chapterTop.dp)
                                    .height(PILI_PLAYER_CHAPTER_BAR_HEIGHT_DP.dp)
                                    .testTag("player_viewpoint_segments"),
                            )
                        }) else null,
                        // 进度条槽位固定为 14dp；预览按完整高度向上展开，不能被槽位压缩到按钮区。
                        // 横竖屏与玻璃开关共用该槽位，控件行的位置不随拖动改变。
                        modifier = Modifier
                            .align(androidx.compose.ui.Alignment.BottomCenter)
                            .testTag("player_progress")
                            .wrapContentHeight(androidx.compose.ui.Alignment.Bottom, unbounded = true),
                    )
                }
                PiliPlayerBar(
                    groupGlassControls = false,
                    // 竖屏按时间与工具分组收口，两种材质均不将空隙摊到每个按钮之间。
                    distributeActions = !isFullscreen && !compactInline,
                    onBottomActionOverflow = onBottomActionOverflow,
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .height(PILI_PLAYER_BOTTOM_ROW_HEIGHT_DP.dp)
                        .graphicsLayer { alpha = bottomControlsAlpha }
                        .testTag("player_control_row"),
                    left = {
                        if (showPlayPauseButton) {
                            PlayerControlIconAction(
                                icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                description = stringResource(if (isPlaying) R.string.w9v_play_pause else R.string.w9v_play_start),
                                width = slotWidth,
                                height = 30.dp,
                                onClick = onPlayPauseClick,
                                modifier = Modifier.testTag("player_play_pause"),
                            )
                        }
                        PlayerControlGlassDock(enabled = glass, shape = androidx.compose.foundation.shape.RoundedCornerShape(50)) {
                            ProgressTimeText(
                                positionProvider = displayPosition,
                                durationProvider = { progressProvider().duration },
                                modifier = Modifier
                                    .heightIn(min = controlContentHeight)
                                    .padding(horizontal = 8.dp)
                                    .testTag("player_time_viewport"),
                            )
                        }
                        if (onMuteToggle != null) {
                            PlayerControlMuteAction(
                                isMuted = isMuted,
                                description = stringResource(if (isMuted) R.string.w9v_entry_unmute else R.string.w9v_entry_mute),
                                stateText = stringResource(if (isMuted) R.string.w9v_mute_state_on else R.string.w9v_mute_state_off),
                                width = slotWidth,
                                height = 30.dp,
                                onClick = onMuteToggle,
                                modifier = Modifier.testTag("player_mute_toggle"),
                            )
                        }
                        if (!simplifiedPortrait && hasEpisodeEntry) {
                            PlayerControlIconAction(
                                icon = Icons.Filled.SkipPrevious, description = stringResource(R.string.w9v_entry_previous_episode),
                                width = slotWidth, height = 30.dp, onClick = onPreviousEpisodeClick,
                                modifier = Modifier.testTag("player_previous_episode"),
                            )
                            PlayerControlIconAction(
                                icon = Icons.Filled.SkipNext, description = stringResource(R.string.w9v_entry_next_episode),
                                width = slotWidth, height = 30.dp, onClick = onNextEpisodeClick,
                                modifier = Modifier.testTag("player_next_episode"),
                            )
                        }
                    },
                    right = {
                        // 竖屏内嵌控制栏优先提供画质入口，热度曲线仍按原设置绘制。
                        if (showInlineQuality) {
                            PlayerControlTextAction(
                                height = controlContentHeight,
                                text = currentQualityLabel.ifBlank { stringResource(R.string.w9v_quality_short) },
                                description = stringResource(R.string.w9v_quality_short),
                                onClick = onQualityClick,
                                modifier = anchor(PlayerControlAnchor.QUALITY, "player_quality_action"),
                            )
                        } else if (!simplifiedPortrait && pbpRidgeSamples.isNotEmpty()) {
                            PlayerControlIconAction(
                                icon = Icons.Filled.ShowChart, description = stringResource(R.string.w9v_entry_heatmap),
                                width = slotWidth, height = 30.dp, onClick = onHeatmapToggle,
                                selected = heatmapEnabled, dimmed = !heatmapEnabled,
                                modifier = Modifier.testTag("player_heatmap_action"),
                            )
                        }
                        if (!simplifiedPortrait && anime4kAvailable) {
                            PlayerControlTextAction(
                                height = controlContentHeight,
                                text = stringResource(if (!anime4kEnabled) R.string.w9v_sr_off else if (anime4kPreset == Anime4KPreset.FAST) R.string.w9v_sr_fast else R.string.w9v_sr_quality),
                                description = stringResource(R.string.w9v_super_res),
                                modifier = anchor(PlayerControlAnchor.ENHANCEMENT, "player_enhancement_action"),
                                onClick = { localMenu = PlayerControlAnchor.ENHANCEMENT },
                            )
                        }
                        if (!simplifiedPortrait && viewPoints.isNotEmpty()) {
                            PlayerControlIconAction(
                                icon = Icons.AutoMirrored.Filled.ViewList, description = stringResource(R.string.w9v_chapters_title),
                                width = slotWidth, height = 30.dp, onClick = onChapterClick,
                                onLongClick = onViewPointsToggle,
                                dimmed = !showViewPoints, selected = showViewPoints,
                                modifier = anchor(PlayerControlAnchor.CHAPTERS, "player_chapter_action"),
                            )
                        }
                        if (!simplifiedPortrait && hasEpisodeEntry) {
                            PlayerControlIconAction(
                                icon = Icons.AutoMirrored.Filled.PlaylistPlay, description = stringResource(R.string.w9v_episodes),
                                width = slotWidth, height = 30.dp, onClick = onEpisodeClick,
                                modifier = anchor(PlayerControlAnchor.EPISODES, "player_episode_action"),
                            )
                        }
                        if (!simplifiedPortrait && showExtendedOptions) {
                            PlayerControlTextAction(
                                height = controlContentHeight,
                                text = currentRatio.localizedDisplayName(), description = stringResource(R.string.w9v_aspect_ratio), onClick = onRatioClick,
                                modifier = anchor(PlayerControlAnchor.RATIO, "player_ratio_action"),
                            )
                        }
                        if (!simplifiedPortrait && !aiAudioInfo?.items.isNullOrEmpty()) {
                            PlayerControlIconAction(
                                icon = Icons.Filled.Translate, description = stringResource(R.string.w9v_entry_translation),
                                width = slotWidth, height = 30.dp, iconSize = 18.dp,
                                onClick = { localMenu = PlayerControlAnchor.TRANSLATION },
                                modifier = anchor(PlayerControlAnchor.TRANSLATION, "player_translation_action"),
                            )
                        }
                        if ((!simplifiedPortrait || !portraitFullscreenChrome) && subtitleControlState.trackAvailable) {
                            PlayerControlIconAction(
                                icon = if (subtitleControlState.enabled) Icons.Filled.ClosedCaption else Icons.Outlined.ClosedCaptionOff,
                                description = stringResource(R.string.w9v_entry_subtitles), width = slotWidth, height = 30.dp,
                                selected = subtitleControlState.enabled,
                                selectedTint = com.android.purebilibili.core.ui.AppContentColors.accent(),
                                onClick = { localMenu = PlayerControlAnchor.SUBTITLE },
                                modifier = anchor(PlayerControlAnchor.SUBTITLE, "player_subtitle_action"),
                            )
                        }
                        if (!isFullscreen || showFullscreenSpeedAction) {
                            PlayerControlTextAction(
                                height = controlContentHeight,
                                text = "${currentSpeed}X", description = stringResource(R.string.w9v_speed_short), onClick = onSpeedClick,
                                modifier = anchor(PlayerControlAnchor.SPEED, "player_speed_action").layoutId(PlayerControlAnchor.SPEED),
                            )
                        }
                        // 竖屏详情入口共用同一动作，玻璃与原生只由按钮材质决定外观。
                        if (!isFullscreen && LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT) {
                            onPortraitFullscreen?.let { enterPortrait ->
                                PlayerControlTextAction(
                                    height = controlContentHeight,
                                    text = stringResource(R.string.w9v_entry_portrait), description = stringResource(R.string.w9v_entry_portrait_play), onClick = enterPortrait,
                                    modifier = Modifier.testTag("player_portrait_fullscreen"),
                                )
                            }
                        }
                        if (!showInlineQuality && showFullscreenQualityAction &&
                            (simplifiedPortrait || showExtendedOptions) && currentQualityLabel.isNotEmpty()
                        ) {
                            PlayerControlTextAction(
                                height = controlContentHeight,
                                text = currentQualityLabel, description = stringResource(R.string.w9v_quality_short), onClick = onQualityClick,
                                modifier = anchor(PlayerControlAnchor.QUALITY, "player_quality_action")
                                    .layoutId(PlayerControlAnchor.QUALITY),
                            )
                        }
                        val theaterController = LocalTabletTheaterModeController.current
                        if (!isFullscreen && theaterController != null && theaterController.showToggleButton) {
                            PlayerControlIconAction(
                                icon = if (theaterController.isActive) Icons.Outlined.ViewSidebar else Icons.Outlined.AspectRatio,
                                description = stringResource(if (theaterController.isActive) R.string.w9v_theater_exit else R.string.w9v_theater_enter),
                                width = slotWidth, height = 30.dp, iconSize = 22.dp,
                                onClick = theaterController.toggle,
                                modifier = Modifier.testTag("player_theater_toggle"),
                            )
                        }
                        if (shouldShowBottomFullscreenToggle(
                                isFullscreen = isFullscreen,
                                viewportIsLandscape = viewportIsLandscape,
                                portraitFullscreenChrome = portraitFullscreenChrome,
                            )
                        ) {
                            PlayerControlIconAction(
                                icon = if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                description = stringResource(if (isFullscreen) R.string.w9v_fs_exit else R.string.w9v_fs_enter),
                                width = slotWidth, height = 30.dp, iconSize = 24.dp,
                                onClick = onToggleFullscreen, modifier = Modifier.testTag("player_fullscreen_toggle"),
                            )
                        }
                    },
                )
            }
        }
    }
    localMenu?.let { menu ->
        // 竖屏内嵌字幕仍有实际 CC 按钮，定位与玻璃过渡均使用该按钮。
        // 只有竖屏全屏从更多菜单打开、没有对应按钮时才保持居中。
        val useControlAnchor = !simplifiedPortrait || bounds[menu] != null
        PlayerSelectionPopup(
            title = when (menu) {
                PlayerControlAnchor.SUBTITLE -> stringResource(R.string.w9v_entry_subtitles)
                PlayerControlAnchor.TRANSLATION -> stringResource(R.string.w9v_entry_translation)
                else -> stringResource(R.string.w9v_super_res)
            },
            showTitle = false,
            placement = if (useControlAnchor) PlayerListPopupPlacement.ANCHOR_END else PlayerListPopupPlacement.CENTER,
            anchorBounds = bounds[menu],
            source = if (useControlAnchor) menuSources[menu] else null,
            onDismissRequest = { localMenu = null },
        ) {
            when (menu) {
                PlayerControlAnchor.SUBTITLE -> {
                    val tracks = resolveSubtitlePanelTrackOptions(subtitleControlState.trackOptions)
                    if (!subtitleControlState.trackAvailable) {
                        PlayerSelectionItem(
                            index = 0, optionCount = 1,
                            text = stringResource(R.string.w9v_subtitle_none_available), selected = false, enabled = false,
                            onClick = {},
                        )
                    } else {
                        PlayerSelectionItem(
                            index = 0, optionCount = tracks.size + 1,
                            text = stringResource(R.string.w9v_subtitle_turn_off), selected = !subtitleControlState.enabled,
                            onClick = {
                                localMenu = null
                                subtitleControlCallbacks.onDisplayModeChange(SubtitleDisplayMode.OFF)
                            },
                        )
                        tracks.forEachIndexed { index, track ->
                            PlayerSelectionItem(
                                index = index + 1, optionCount = tracks.size + 1,
                                text = track.label, selected = subtitleControlState.enabled && track.selected,
                                onClick = {
                                    localMenu = null
                                    subtitleControlCallbacks.onTrackSelected(track.trackKey)
                                    subtitleControlCallbacks.onDisplayModeChange(SubtitleDisplayMode.PRIMARY_ONLY)
                                },
                            )
                        }
                    }
                }
                PlayerControlAnchor.TRANSLATION -> {
                    val languages = aiAudioInfo?.items.orEmpty()
                    PlayerSelectionItem(
                        index = 0, optionCount = languages.size + 1,
                        text = stringResource(R.string.w9v_translation_turn_off), selected = currentAudioLang.isNullOrBlank(),
                        onClick = { localMenu = null; onAudioLangChange("") },
                    )
                    languages.forEachIndexed { index, language ->
                        PlayerSelectionItem(
                            index = index + 1, optionCount = languages.size + 1,
                            text = language.langDoc,
                            selected = currentAudioLang == language.langCode,
                            onClick = { localMenu = null; onAudioLangChange(language.langCode) },
                        )
                    }
                }
                PlayerControlAnchor.ENHANCEMENT -> {
                    listOf(stringResource(R.string.w9v_sr_off), stringResource(R.string.w9v_sr_fast), stringResource(R.string.w9v_sr_quality)).forEachIndexed { index, label ->
                        PlayerSelectionItem(
                            index = index, optionCount = 3,
                            text = label,
                            selected = if (index == 0) !anime4kEnabled else anime4kEnabled &&
                                videoEnhancementAlgorithm == VideoEnhancementAlgorithm.ANIME4K &&
                                anime4kPreset == if (index == 1) Anime4KPreset.FAST else Anime4KPreset.QUALITY,
                            onClick = {
                                localMenu = null
                                if (index == 0) {
                                    onAnime4kToggle(false)
                                } else {
                                    onVideoEnhancementAlgorithmChange(VideoEnhancementAlgorithm.ANIME4K)
                                    onAnime4kPresetChange(if (index == 1) Anime4KPreset.FAST else Anime4KPreset.QUALITY)
                                    onAnime4kToggle(true)
                                }
                            },
                        )
                    }
                }
                else -> Unit
            }
        }
    }
}
