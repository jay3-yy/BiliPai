// 文件路径: feature/video/ui/components/VideoSettingsPanel.kt
package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.ui.components.AppTextButton as TextButton
import com.android.purebilibili.core.ui.components.AppSlider as Slider
import com.android.purebilibili.core.ui.AppAlertDialog as AlertDialog

import com.android.purebilibili.core.store.FullscreenActionCount
import com.android.purebilibili.core.store.FullscreenActionCountSettings
import com.android.purebilibili.core.store.ChapterBarPosition
import com.android.purebilibili.core.store.ChapterDisplayMode
import com.android.purebilibili.core.store.player.PlayerMenuConfiguration
import com.android.purebilibili.core.store.player.PlayerMenuStore
import com.android.purebilibili.feature.video.ui.components.FullscreenMoreMenuEntry.*
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppRadioButton
import com.android.purebilibili.core.ui.motion.folmeExpandEnterTransition
import com.android.purebilibili.core.ui.motion.folmeExpandExitTransition
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoCamera
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.ui.rememberAppCodecIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.rememberAppFlipHorizontalIcon
import com.android.purebilibili.core.ui.rememberAppFlipVerticalIcon
import com.android.purebilibili.core.ui.rememberAppGestureTapIcon
import com.android.purebilibili.core.ui.rememberAppSettingsIcon
import com.android.purebilibili.core.ui.rememberAppMusicIcon
import com.android.purebilibili.core.ui.rememberAppQualityIcon
import com.android.purebilibili.core.ui.rememberAppSpeedIcon
import com.android.purebilibili.core.ui.components.PlaybackSpeedPreferenceControl
import com.android.purebilibili.core.ui.components.LongPressSpeedPreferenceControl
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitchPreference
import com.android.purebilibili.core.ui.components.formatPlaybackSpeed
import com.android.purebilibili.data.model.response.AiAudioInfo
import com.android.purebilibili.plugin.sdk.CdnLineDiagnostic
import com.android.purebilibili.feature.anime4k.Anime4KBypassReason
import com.android.purebilibili.plugin.sdk.Anime4KPreset
import com.android.purebilibili.plugin.sdk.DEFAULT_FSR_SHARPNESS
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.viewmodel.normalizeCodecFamilyKey
import com.android.purebilibili.feature.video.ui.overlay.resolvePiliCodecPreferenceOptions
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.feature.settings.SettingsIconRole
import com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@Composable
private fun piliCodecLabel(codec: String?): String = when (normalizeCodecFamilyKey(codec)) {
    "avc1" -> "AVC (H.264)"
    "hev1" -> "HEVC (H.265)"
    "av01" -> "AV1"
    "dvh1", "dvhe" -> "Dolby Vision"
    else -> codec ?: stringResource(R.string.w9v_unknown)
}

private enum class VideoSettingsPanelTextRole {
    TITLE,
    BODY,
    OPTION,
    DIAGNOSTIC,
}

@Composable
private fun VideoSettingsPanelText(
    text: String,
    role: VideoSettingsPanelTextRole,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    legacyFontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    val style = when (role) {
        VideoSettingsPanelTextRole.TITLE -> MaterialTheme.typography.titleSmall
        VideoSettingsPanelTextRole.BODY -> MaterialTheme.typography.bodySmall
        VideoSettingsPanelTextRole.OPTION -> MaterialTheme.typography.labelMedium
        VideoSettingsPanelTextRole.DIAGNOSTIC -> MaterialTheme.typography.labelSmall
    }
    AppText(
        text = text,
        modifier = modifier,
        color = color,
        style = style,
        fontWeight = legacyFontWeight,
        maxLines = maxLines,
        overflow = overflow,
    )
}

internal data class VideoSettingsPanelVisualSpec(
    val rowHorizontalPadding: androidx.compose.ui.unit.Dp,
    val rowVerticalPadding: androidx.compose.ui.unit.Dp,
    val rowMinHeight: androidx.compose.ui.unit.Dp,
    val iconSize: androidx.compose.ui.unit.Dp,
    val iconGap: androidx.compose.ui.unit.Dp,
    val dividerHorizontalPadding: androidx.compose.ui.unit.Dp,
    val dividerAlpha: Float,
    val chipHeight: androidx.compose.ui.unit.Dp,
    val chipCornerRadius: androidx.compose.ui.unit.Dp,
    val chipHorizontalPadding: androidx.compose.ui.unit.Dp,
    val chipSpacing: androidx.compose.ui.unit.Dp
)

internal fun resolveVideoSettingsPanelVisualSpec(
    usesTonalContainerTreatment: Boolean,
    useMiuixNonGlassPresentation: Boolean,
): VideoSettingsPanelVisualSpec {
    return if (useMiuixNonGlassPresentation) {
        VideoSettingsPanelVisualSpec(
            rowHorizontalPadding = AppSpacingTokens.Large,
            rowVerticalPadding = AppSpacingTokens.Medium,
            rowMinHeight = 56.dp,
            iconSize = 20.dp,
            iconGap = AppSpacingTokens.Medium,
            dividerHorizontalPadding = AppSpacingTokens.Large,
            dividerAlpha = 0.18f,
            chipHeight = 36.dp,
            chipCornerRadius = 10.dp,
            chipHorizontalPadding = AppSpacingTokens.Medium,
            chipSpacing = 9.dp,
        )
    } else if (usesTonalContainerTreatment) {
        VideoSettingsPanelVisualSpec(
            rowHorizontalPadding = 16.dp,
            rowVerticalPadding = 12.dp,
            rowMinHeight = 56.dp,
            iconSize = 20.dp,
            iconGap = 12.dp,
            dividerHorizontalPadding = 16.dp,
            dividerAlpha = 0.18f,
            chipHeight = 34.dp,
            chipCornerRadius = 17.dp,
            chipHorizontalPadding = 13.dp,
            chipSpacing = 7.dp
        )
    } else {
        VideoSettingsPanelVisualSpec(
            rowHorizontalPadding = 16.dp,
            rowVerticalPadding = 14.dp,
            rowMinHeight = 52.dp,
            iconSize = 24.dp,
            iconGap = 16.dp,
            dividerHorizontalPadding = 16.dp,
            dividerAlpha = 0.5f,
            chipHeight = 32.dp,
            chipCornerRadius = 16.dp,
            chipHorizontalPadding = 12.dp,
            chipSpacing = 8.dp
        )
    }
}

@Composable
private fun rememberVideoSettingsPanelVisualSpec(): VideoSettingsPanelVisualSpec {
    val useMiuixNonGlassPresentation = isMiuixNonGlassEnabled()
    val usesTonalContainerTreatment = rememberAppPlayerChromeProfile()
        .effects
        .usesTonalContainerTreatment
    return remember(usesTonalContainerTreatment, useMiuixNonGlassPresentation) {
        resolveVideoSettingsPanelVisualSpec(
            usesTonalContainerTreatment = usesTonalContainerTreatment,
            useMiuixNonGlassPresentation = useMiuixNonGlassPresentation,
        )
    }
}

@Composable
private fun videoSettingsChipContainerColor(isSelected: Boolean): Color {
    if (isMiuixNonGlassEnabled()) return playerOptionContainerColor(isSelected, AppSurfaceTokens.surfaceContainerHigh())
    val usesTonalContainerTreatment = rememberAppPlayerChromeProfile()
        .effects
        .usesTonalContainerTreatment
    return if (usesTonalContainerTreatment) {
        if (isSelected) AppSurfaceTokens.secondaryContainer() else AppSurfaceTokens.surfaceContainerHigh()
    } else {
        if (isSelected) AppContentColors.accent() else MaterialTheme.colorScheme.surfaceVariant
    }
}

@Composable
private fun videoSettingsChipContentColor(isSelected: Boolean): Color {
    if (isMiuixNonGlassEnabled()) return playerOptionContentColor(isSelected, AppContentColors.secondaryText())
    val usesTonalContainerTreatment = rememberAppPlayerChromeProfile()
        .effects
        .usesTonalContainerTreatment
    return if (usesTonalContainerTreatment) {
        if (isSelected) AppSurfaceTokens.onSecondaryContainer() else AppSurfaceTokens.onSurfaceVariantSummary()
    } else {
        if (isSelected) AppContentColors.onAccent() else AppContentColors.secondaryText()
    }
}

/**
 *  视频设置面板 - 竖屏模式下的高级设置底部弹窗
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoSettingsPanel(
    // 定时关闭
    sleepTimerMinutes: Int?,
    onSleepTimerChange: (Int?) -> Unit,
    abLoopState: com.android.purebilibili.feature.video.playback.policy.VideoAbLoopState =
        com.android.purebilibili.feature.video.playback.policy.VideoAbLoopState(),
    onSetAbLoopPointA: () -> Unit = {},
    onSetAbLoopPointB: () -> Unit = {},
    onClearAbLoop: () -> Unit = {},
    isFullscreen: Boolean = false,
    playerBounds: androidx.compose.ui.unit.IntRect? = null,

    // 视频控制
    onReload: () -> Unit,
    onDanmakuSettingsClick: () -> Unit = {},
    onShowDanmakuPool: (() -> Unit)? = null,

    // 画质 - 内联选择
    currentQualityLabel: String,
    qualityLabels: List<String> = emptyList(),
    qualityIds: List<Int> = emptyList(),
    switchableQualityIds: List<Int> = emptyList(),
    isLoggedIn: Boolean = false,
    isVip: Boolean = false,
    onQualitySelected: (Int) -> Unit = {},

    // 倍速
    currentSpeed: Float = 1.0f,
    onSpeedChange: (Float) -> Unit = {},

    // 镜像翻转与缩放
    isFlippedHorizontal: Boolean = false,
    isFlippedVertical: Boolean = false,
    videoScale: Float = 1f,
    onFlipHorizontal: () -> Unit = {},
    onFlipVertical: () -> Unit = {},
    onVideoScaleChange: (Float) -> Unit = {},

    // 音频模式
    isAudioOnly: Boolean = false,
    onAudioOnlyToggle: () -> Unit = {},

    //  CDN 线路切换
    currentCdnIndex: Int = 0,
    cdnCount: Int = 1,
    cdnLineDiagnostics: List<CdnLineDiagnostic> = emptyList(),
    isCdnProbing: Boolean = false,
    onSwitchCdn: () -> Unit = {},
    onSwitchCdnTo: (Int) -> Unit = {},
    onProbeCdnCandidates: () -> Unit = {},

    // [New] Codec & Audio Quality
    // Passed from VideoPlaybackViewModel/SettingsManager
    currentCodec: String = "hev1",
    playingVideoCodec: String? = null,
    onCodecChange: (String) -> Unit = {},
    currentSecondCodec: String = "avc1",
    onSecondCodecChange: (String) -> Unit = {},
    currentAudioQuality: Int = -1,
    audioQualityValue: String? = null,
    availableAudioQualities: List<AudioQualityOption> = emptyList(),
    onAudioQualityChange: (Int) -> Unit = {},
    anime4kEnabled: Boolean = false,
    anime4kAvailable: Boolean = false,
    anime4kBypassReason: Anime4KBypassReason = Anime4KBypassReason.DISABLED,
    videoEnhancementAlgorithm: VideoEnhancementAlgorithm = VideoEnhancementAlgorithm.ANIME4K,
    anime4kPreset: Anime4KPreset = Anime4KPreset.FAST,
    fsrSharpness: Float = DEFAULT_FSR_SHARPNESS,
    onAnime4kToggle: (Boolean) -> Unit = {},
    onVideoEnhancementAlgorithmChange: (VideoEnhancementAlgorithm) -> Unit = {},
    onAnime4kPresetChange: (Anime4KPreset) -> Unit = {},
    onFsrSharpnessChange: (Float) -> Unit = {},
    // [New] 音频语言 (AI Translation)
    aiAudioInfo: AiAudioInfo? = null,
    currentAudioLang: String? = null,
    onAudioLangChange: (String) -> Unit = {},

    // 资源下载
    onSaveCover: () -> Unit = {},
    onCaptureScreenshot: () -> Unit = {},
    onDownloadAudio: () -> Unit = {},
    onOpenClipStudio: (() -> Unit)? = null,
    onOpenInAdjacentWindow: (() -> Unit)? = null,

    onWatchLater: (() -> Unit)? = null,
    onShowNotes: (() -> Unit)? = null,
    onDownloadVideo: (() -> Unit)? = null,
    onEditPlayUrl: (() -> Unit)? = null,
    onSubtitleSettings: (() -> Unit)? = null,
    subtitleValue: String? = null,
    onLoadSubtitle: (() -> Unit)? = null,
    onSaveSubtitle: (() -> Unit)? = null,
    onShowPlaybackInfo: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null,
    onCast: (() -> Unit)? = null,
    onEnterPip: (() -> Unit)? = null,
    enterPipLabel: String? = null,
    onShare: (() -> Unit)? = null,
    playbackOrderLabel: String = stringResource(R.string.w9v_order_sequential_default),
    playbackOrderOptions: List<String> = emptyList(),
    onPlaybackOrderChange: ((Int) -> Unit)? = null,
    playerVolume: Float = 1f,
    onPlayerVolumeChange: ((Float) -> Unit)? = null,
    playerVolumeUnavailableReason: String? = null,
    audioEffectPreset: com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset =
        com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.OFF,
    onAudioEffectPresetChange: ((com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset) -> Unit)? = null,
    spatialAudioBadge: String? = null,
    audioOutputBadge: String? = null,
    audioOutputIdentity: String? = null,
    monoAudioEnabled: Boolean = false,
    onMonoAudioEnabledChange: ((Boolean) -> Unit)? = null,
    bluetoothSafeGainEnabled: Boolean = true,
    onBluetoothSafeGainEnabledChange: ((Boolean) -> Unit)? = null,
    bluetoothDisconnectRewindEnabled: Boolean = true,
    onBluetoothDisconnectRewindEnabledChange: ((Boolean) -> Unit)? = null,
    bluetoothMediaButtonBehavior: com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior =
        com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.QUEUE_TRACK,
    onBluetoothMediaButtonBehaviorChange: ((com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior) -> Unit)? = null,
    audioSyncOffsetMs: Int = 0,
    onAudioSyncOffsetMsChange: ((Int) -> Unit)? = null,
    bluetoothHeadphoneHiResPolicyEnabled: Boolean = false,
    onBluetoothHeadphoneHiResPolicyEnabledChange: ((Boolean) -> Unit)? = null,
    initialOpenAudioDialog: Boolean = false,
    isBackgroundPlaybackEnabled: Boolean = false,
    onBackgroundPlaybackChange: ((Boolean) -> Unit)? = null,
    availableCodecIds: List<String> = emptyList(),
    sleepWaitForCurrentVideoEnd: Boolean = false,
    onSleepWaitForCurrentVideoEndChange: ((Boolean) -> Unit)? = null,
    sleepExitApp: Boolean = false,
    onSleepExitAppChange: ((Boolean) -> Unit)? = null,
    cdnServiceLabels: List<String> = emptyList(),
    currentCdnServiceIndex: Int = 0,
    onCdnServiceSelected: ((Int) -> Unit)? = null,
    chapterDisplayMode: ChapterDisplayMode = ChapterDisplayMode.WITH_CONTROLS,
    onChapterDisplayModeChange: ((ChapterDisplayMode) -> Unit)? = null,
    chapterBarPosition: ChapterBarPosition = ChapterBarPosition.BOTTOM,
    onChapterBarPositionChange: ((ChapterBarPosition) -> Unit)? = null,
    // 两种方向与材质共用已有的诊断显示设置；未接入的调用方不显示此入口。
    playerDiagnosticsEnabled: Boolean = false,
    onPlayerDiagnosticsChange: ((Boolean) -> Unit)? = null,
    uiStyle: AppUiStyle = LocalAppUiStyle.current,
    customizeFullscreenMoreMenu: Boolean = false,
    menuConfiguration: PlayerMenuConfiguration? = null,
    topShortcutOnBar: FullscreenMoreMenuEntry? = null,
    bottomControlOverflowEntries: Set<FullscreenMoreMenuEntry> = emptySet(),
    onOpenMovedQualityMenu: (() -> Unit)? = null,
    onOpenMovedSpeedMenu: (() -> Unit)? = null,
    onBpxActions: (() -> Unit)? = null,
    // 关闭面板
    onDismiss: () -> Unit
) {
    PlayerNativeMenuTheme(uiStyle) {
    var page by remember(customizeFullscreenMoreMenu) { mutableStateOf("main") }
    // 编辑页与普通页切换时不能重建退出守卫，否则未保存修改会被静默丢弃。
    val editorExitGuard = remember { PlayerMenuEditorExitGuard() }
    var showPlayerVolumeDialog by remember(initialOpenAudioDialog) { mutableStateOf(initialOpenAudioDialog) }
    val controlCenterMotion: VideoControlCenterMotion? = null
    val useMiuixNonGlassPresentation = isMiuixNonGlassEnabled()
    val panelSpec = rememberVideoSettingsPanelVisualSpec()
    val customSectionHorizontalPadding = if (useMiuixNonGlassPresentation) {
        panelSpec.rowHorizontalPadding
    } else {
        16.dp
    }
    val customSectionVerticalPadding = if (useMiuixNonGlassPresentation) {
        panelSpec.rowVerticalPadding
    } else {
        12.dp
    }
    val customSectionIconSize = if (useMiuixNonGlassPresentation) panelSpec.iconSize else 24.dp
    val customSectionIconGap = if (useMiuixNonGlassPresentation) panelSpec.iconGap else 16.dp
    val customInlineTextGap = if (useMiuixNonGlassPresentation) AppSpacingTokens.Small else 8.dp
    val customTitleToOptionsGap = if (useMiuixNonGlassPresentation) AppSpacingTokens.Medium else 12.dp
    val nearbyHandoff = com.android.purebilibili.feature.nearby.LocalNearbyHandoff.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val codecChoices = remember(availableCodecIds) {
        resolvePiliCodecPreferenceOptions(availableCodecIds)
    }
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val actionPolicy = remember(configuration.screenWidthDp) {
        resolveVideoSettingsPanelActionPolicy(widthDp = configuration.screenWidthDp)
    }
    val scope = rememberCoroutineScope()
    val hideCenterPlayback = com.android.purebilibili.feature.video.ui.overlay.rememberHideCenterPlayback()
    val visibleActionCounts by remember(context) { FullscreenActionCountSettings.getVisibleCounts(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    val visibleTopBarItems by remember(context) {
        com.android.purebilibili.core.store.FullscreenTopBarSettings.getVisibleItems(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    val seekForwardSeconds by com.android.purebilibili.core.store.SettingsManager
        .getSeekForwardSeconds(context)
        .collectAsStateWithLifecycle(initialValue = 10
        )
    val seekBackwardSeconds by com.android.purebilibili.core.store.SettingsManager
        .getSeekBackwardSeconds(context)
        .collectAsStateWithLifecycle(initialValue = 10
        )
    val longPressSpeed by com.android.purebilibili.core.store.SettingsManager
        .getLongPressSpeed(context)
        .collectAsStateWithLifecycle(initialValue = 2.0f
        )
    val playbackSpeedOptions by com.android.purebilibili.core.store.SettingsManager
        .getPlaybackSpeedOptions(context)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val longPressSpeedLockEnabled by com.android.purebilibili.core.store.SettingsManager
        .getLongPressSpeedLockEnabled(context)
        .collectAsStateWithLifecycle(initialValue = false
        )
    val longPressSpeedLockFeedbackEnabled by com.android.purebilibili.core.store.SettingsManager
        .getLongPressSpeedLockFeedbackEnabled(context)
        .collectAsStateWithLifecycle(initialValue = true
        )
    val defaultPlaybackSpeed by com.android.purebilibili.core.store.SettingsManager
        .getDefaultPlaybackSpeed(context)
        .collectAsStateWithLifecycle(initialValue = 1.0f
        )
    val rememberLastPlaybackSpeed by com.android.purebilibili.core.store.SettingsManager
        .getRememberLastPlaybackSpeed(context)
        .collectAsStateWithLifecycle(initialValue = false
        )
    val progressPeakDanmakuEnabled by com.android.purebilibili.core.store.SettingsManager
        .getProgressPeakDanmakuEnabled(context)
        .collectAsStateWithLifecycle(initialValue = false
        )
    val danmakuHotBarEnabled by com.android.purebilibili.core.store.SettingsManager
        .getDanmakuHotBarEnabled(context)
        .collectAsStateWithLifecycle(initialValue = true
        )
    val downloadIcon = rememberAppDownloadIcon()
    val musicIcon = rememberAppMusicIcon()
    val flipHorizontalIcon = rememberAppFlipHorizontalIcon()
    val flipVerticalIcon = rememberAppFlipVerticalIcon()
    val qualityIcon = rememberAppQualityIcon()
    val codecIcon = rememberAppCodecIcon()
    val speedIcon = rememberAppSpeedIcon()
    val gestureTapIcon = rememberAppGestureTapIcon()
    val settingsIcon = rememberAppSettingsIcon()

    val canOpenAudioDialog = onPlayerVolumeChange != null ||
        onAudioEffectPresetChange != null ||
        onMonoAudioEnabledChange != null ||
        onBluetoothSafeGainEnabledChange != null ||
        onBluetoothDisconnectRewindEnabledChange != null ||
        onBluetoothMediaButtonBehaviorChange != null ||
        onAudioSyncOffsetMsChange != null

    if (showPlayerVolumeDialog && canOpenAudioDialog) key(audioOutputIdentity) {
        PlayerAudioBluetoothDialog(
            playerVolume = playerVolume,
            onPlayerVolumeChange = onPlayerVolumeChange,
            audioEffectPreset = audioEffectPreset,
            onAudioEffectPresetChange = onAudioEffectPresetChange,
            spatialAudioBadge = spatialAudioBadge,
            audioOutputBadge = audioOutputBadge,
            monoAudioEnabled = monoAudioEnabled,
            onMonoAudioEnabledChange = onMonoAudioEnabledChange,
            bluetoothSafeGainEnabled = bluetoothSafeGainEnabled,
            onBluetoothSafeGainEnabledChange = onBluetoothSafeGainEnabledChange,
            bluetoothDisconnectRewindEnabled = bluetoothDisconnectRewindEnabled,
            onBluetoothDisconnectRewindEnabledChange = onBluetoothDisconnectRewindEnabledChange,
            bluetoothHeadphoneHiResPolicyEnabled = bluetoothHeadphoneHiResPolicyEnabled,
            onBluetoothHeadphoneHiResPolicyEnabledChange = onBluetoothHeadphoneHiResPolicyEnabledChange,
            bluetoothMediaButtonBehavior = bluetoothMediaButtonBehavior,
            onBluetoothMediaButtonBehaviorChange = onBluetoothMediaButtonBehaviorChange,
            audioSyncOffsetMs = audioSyncOffsetMs,
            onAudioSyncOffsetMsChange = onAudioSyncOffsetMsChange,
            onDismiss = { showPlayerVolumeDialog = false },
            audioEffectUnavailableReason = playerVolumeUnavailableReason,
        )
    }
    PlayerNativeSettingsHost(
        onDismiss = onDismiss,
        allowUserDismiss = { page != "editMenu" || editorExitGuard.allowDismiss(onDismiss) },
        isFullscreen = isFullscreen,
        playerBounds = playerBounds,
    ) {
        val dispatchAfterDismiss = com.android.purebilibili.core.ui.components.LocalAppGlassPanelDismissAction.current
        fun dismissWithAction(action: () -> Unit) {
            val finish = { onDismiss(); action() }
            // 下一层弹窗必须等共用玻璃宿主释放；原生面板保留原来的执行顺序。
            if (dispatchAfterDismiss != null) dispatchAfterDismiss(finish) else finish()
        }
        val mainRows = if (page == "main" || page == "editMenu" || page == "playbackSettings") {
            buildMap<FullscreenMoreMenuEntry, @Composable () -> Unit> {
                nearbyHandoff?.takeIf { com.android.purebilibili.feature.nearby.NEARBY_HANDOFF_ENABLED }?.let { controller ->
                    put(NEARBY_HANDOFF) { PlayerSettingsRow(NEARBY_HANDOFF.title) { dismissWithAction(controller.openDevices) } }
                }
                onWatchLater?.let { action ->
                    put(WATCH_LATER) { PlayerSettingsRow(WATCH_LATER.localizedTitle()) { dismissWithAction(action) } }
                }
                onShowNotes?.let { action ->
                    put(NOTES) { PlayerSettingsRow(NOTES.localizedTitle()) { dismissWithAction(action) } }
                }
                onDownloadVideo?.let { action ->
                    put(DOWNLOAD) { PlayerSettingsRow(DOWNLOAD.localizedTitle()) { dismissWithAction(action) } }
                }
                put(SAVE_COVER) { PlayerSettingsRow(SAVE_COVER.localizedTitle()) { dismissWithAction(onSaveCover) } }
                put(SLEEP_TIMER) {
                    PlayerSettingsRow(
                        SLEEP_TIMER.localizedTitle(),
                        if (sleepWaitForCurrentVideoEnd) stringResource(R.string.w9v_sleep_wait_current_end)
                        else formatPlayerMenuTimerValue(sleepTimerMinutes, context),
                    ) { page = "sleep" }
                }
                put(AB_LOOP) {
                    PlayerSettingsRow(
                        AB_LOOP.localizedTitle(),
                        com.android.purebilibili.feature.video.playback.policy.formatAbLoopSummary(abLoopState),
                    ) { page = "abLoop" }
                }
                onEditPlayUrl?.let { action ->
                    put(PLAY_URL) { PlayerSettingsRow(PLAY_URL.localizedTitle()) { dismissWithAction(action) } }
                }
                onChapterDisplayModeChange?.let { onModeChange ->
                    put(CHAPTERS) {
                        PlayerSettingsPopupRow(
                            title = CHAPTERS.localizedTitle(),
                            current = chapterDisplayMode.label,
                            options = ChapterDisplayMode.entries.map { it.label },
                        ) { index -> onModeChange(ChapterDisplayMode.entries[index]) }
                        if (onChapterBarPositionChange != null && chapterDisplayMode != ChapterDisplayMode.HIDDEN) {
                            PlayerSettingsPopupRow(
                                title = stringResource(R.string.pb_title_chapter_bar_position),
                                current = chapterBarPosition.label,
                                options = ChapterBarPosition.entries.map { it.label },
                            ) { index -> onChapterBarPositionChange(ChapterBarPosition.entries[index]) }
                        }
                    }
                }
                put(CENTER_PLAYBACK) {
                    PlayerSettingsToggleRow(
                        title = CENTER_PLAYBACK.localizedTitle(),
                        checked = !hideCenterPlayback,
                        onCheckedChange = { visible ->
                            scope.launch {
                                com.android.purebilibili.core.store.player.PlayerSettingsStore
                                    .setHideCenterPlayback(context, !visible)
                            }
                        },
                    )
                }
                put(RELOAD) { PlayerSettingsRow(RELOAD.localizedTitle()) { dismissWithAction(onReload) } }
                put(ENHANCEMENT) {
                    PlayerSettingsRow(
                        ENHANCEMENT.localizedTitle(),
                        resolveAnime4KSettingsSubtitle(anime4kEnabled, anime4kAvailable, anime4kBypassReason),
                    ) { page = "enhancement" }
                }
                if (canOpenAudioDialog) {
                    val audioSummary = buildList {
                        if (onPlayerVolumeChange != null) {
                            add("${(playerVolume * 100).toInt()}%")
                        }
                        if (onAudioEffectPresetChange != null &&
                            audioEffectPreset != com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.OFF
                        ) {
                            add(audioEffectPreset.label)
                        }
                        if (monoAudioEnabled) {
                            add(stringResource(R.string.w9v_mono_short))
                        }
                        com.android.purebilibili.core.player.audio.formatBluetoothAvSyncBadge(audioSyncOffsetMs)?.let(::add)
                        if (!spatialAudioBadge.isNullOrBlank()) {
                            add(spatialAudioBadge)
                        }
                    }.joinToString(" · ").ifBlank { audioOutputBadge ?: stringResource(R.string.w9v_audio_settings_title) }
                    put(VOLUME) {
                        PlayerSettingsRow(VOLUME.localizedTitle(), audioSummary) { showPlayerVolumeDialog = true }
                    }
                } else if (playerVolumeUnavailableReason != null) {
                    put(VOLUME) { PlayerSettingsRow(VOLUME.localizedTitle(), playerVolumeUnavailableReason, onClick = null) }
                }
                if (cdnCount > 0 || cdnServiceLabels.isNotEmpty()) {
                    put(CDN) {
                        val service = cdnServiceLabels.getOrNull(currentCdnServiceIndex) ?: stringResource(R.string.w9v_cdn_line_fmt, currentCdnIndex + 1)
                        PlayerSettingsRow(CDN.localizedTitle(), service) { page = "cdn" }
                    }
                }
                put(TRANSFORM) {
                    val transform = buildList {
                        if (isFlippedHorizontal) add(stringResource(R.string.w9v_flip_horizontal))
                        if (isFlippedVertical) add(stringResource(R.string.w9v_flip_vertical))
                        if (kotlin.math.abs(videoScale - 1f) >= 0.01f) add("${(videoScale * 100).toInt()}%")
                    }.joinToString("、").ifEmpty { stringResource(R.string.w9v_default) }
                    PlayerSettingsRow(TRANSFORM.localizedTitle(), transform) { page = "transform" }
                }
                if (qualityLabels.isNotEmpty()) {
                    put(QUALITY) {
                        PlayerSettingsRow(QUALITY.localizedTitle(), currentQualityLabel.ifBlank { stringResource(R.string.w9v_unknown) }) {
                            if (onOpenMovedQualityMenu != null) {
                                dismissWithAction(onOpenMovedQualityMenu)
                            } else {
                                page = "quality"
                            }
                        }
                    }
                }
                if (availableAudioQualities.isNotEmpty()) {
                    put(AUDIO_QUALITY) {
                        PlayerSettingsRow(AUDIO_QUALITY.localizedTitle(), audioQualityValue ?: stringResource(R.string.w9v_unknown)) { page = "audio" }
                    }
                }
                put(CODEC) {
                    PlayerSettingsRow(CODEC.localizedTitle(), stringResource(R.string.w9v_codec_summary_fmt, piliCodecLabel(currentCodec), piliCodecLabel(playingVideoCodec))) { page = "codec" }
                }
                onPlaybackOrderChange?.let { change ->
                    put(PLAYBACK_ORDER) {
                        PlayerSettingsPopupRow(PLAYBACK_ORDER.localizedTitle(), playbackOrderLabel, playbackOrderOptions, onSelected = change)
                    }
                }
                onShowDanmakuPool?.let { action ->
                    put(DANMAKU_LIST) { PlayerSettingsRow(DANMAKU_LIST.localizedTitle()) { dismissWithAction(action) } }
                }
                put(DANMAKU_SETTINGS) { PlayerSettingsRow(DANMAKU_SETTINGS.localizedTitle()) { dismissWithAction(onDanmakuSettingsClick) } }
                onSubtitleSettings?.let { action ->
                    put(SUBTITLE_SETTINGS) { PlayerSettingsRow(SUBTITLE_SETTINGS.localizedTitle(), subtitleValue) { dismissWithAction(action) } }
                }
                onLoadSubtitle?.let { action ->
                    put(LOAD_SUBTITLES) { PlayerSettingsRow(LOAD_SUBTITLES.localizedTitle()) { dismissWithAction(action) } }
                }
                onSaveSubtitle?.let { action ->
                    put(SAVE_SUBTITLES) { PlayerSettingsRow(SAVE_SUBTITLES.localizedTitle()) { dismissWithAction(action) } }
                }
                onShowPlaybackInfo?.let { action ->
                    put(PLAYBACK_INFO) { PlayerSettingsRow(PLAYBACK_INFO.localizedTitle()) { dismissWithAction(action) } }
                }
                onPlayerDiagnosticsChange?.let { change ->
                    put(DIAGNOSTICS) {
                        PlayerSettingsToggleRow(DIAGNOSTICS.localizedTitle(), playerDiagnosticsEnabled, change)
                    }
                }
                onReport?.let { action ->
                    put(REPORT) { PlayerSettingsRow(REPORT.localizedTitle()) { dismissWithAction(action) } }
                }
                if (isFullscreen) {
                    put(TOP_BAR_ITEMS) {
                        val summary = visibleTopBarItems?.let {
                            "${it.size}/${com.android.purebilibili.core.store.FullscreenTopBarItem.entries.size}"
                        }
                        PlayerSettingsRow(TOP_BAR_ITEMS.localizedTitle(), summary) { page = "topBarItems" }
                    }
                    put(ACTION_COUNTS) { PlayerSettingsRow(ACTION_COUNTS.localizedTitle()) { page = "actionCounts" } }
                }
                put(ADVANCED) { PlayerSettingsRow(ADVANCED.localizedTitle()) { page = "advanced" } }
                if (onOpenMovedSpeedMenu != null) {
                    put(SPEED) {
                        PlayerSettingsRow(SPEED.localizedTitle(), PlaybackSpeed.formatSpeedFull(currentSpeed)) {
                            dismissWithAction(onOpenMovedSpeedMenu)
                        }
                    }
                }
            }
        } else emptyMap()
        // 同窗玻璃菜单自行避让系统栏，原生面板仍保留导航栏内边距。
        val menuModifier = Modifier.fillMaxWidth().then(
            if (LocalPlayerGlassSettingsSurface.current) Modifier else Modifier.navigationBarsPadding()
        )
        val fullscreenMainListState = rememberLazyListState()
        val playbackSettingsListState = rememberLazyListState()
        val settingsListState = rememberLazyListState()
        if (page == "editMenu") {
            PlayerMenuEditor(
                configuration = menuConfiguration,
                defaultEntries = fullscreenMoreMenuEntries,
                availableEntries = mainRows.keys + SPEED,
                onBack = { page = "main" },
                onSave = { PlayerMenuStore.FULLSCREEN.save(context, it) },
                onSaved = { page = "main" },
                exitGuard = editorExitGuard,
                modifier = menuModifier,
                topShortcutEntries = fullscreenTopShortcutEntries,
                bottomControlOptions = fullscreenBottomControlOptions,
                playbackSettingsEntries = fullscreenPlaybackSettingsEntries,
            )
            return@PlayerNativeSettingsHost
        }
        val visibleEntries = if (customizeFullscreenMoreMenu) {
            (menuConfiguration ?: PlayerMenuConfiguration())
                .visibleEntries(fullscreenMoreMenuEntries, mainRows.keys, bottomControlOverflowEntries)
                .filterNot { it == topShortcutOnBar }
        } else emptyList()
        val playbackSettingsEntries = visibleEntries.filter { it in fullscreenPlaybackSettingsEntries }
        LazyColumn(
            modifier = menuModifier,
            state = when {
                page == "main" && customizeFullscreenMoreMenu -> fullscreenMainListState
                page == "playbackSettings" -> playbackSettingsListState
                else -> settingsListState
            },
            contentPadding = PaddingValues(vertical = if (LocalPlayerGlassSettingsSurface.current) 6.dp else 14.dp),
        ) {
            if (page == "main") {
                if (customizeFullscreenMoreMenu) {
                    item(key = "edit_menu") {
                        PlayerSettingsRow(
                            stringResource(R.string.w9v_menu_editor_title),
                            onClick = { page = "editMenu" },
                        )
                    }
                    val firstPlaybackSetting = playbackSettingsEntries.firstOrNull()
                    visibleEntries.forEach { entry ->
                        when {
                            entry == firstPlaybackSetting -> item(key = "playback_settings") {
                                PlayerSettingsRow(stringResource(R.string.w9v_entry_playback_settings)) { page = "playbackSettings" }
                            }
                            entry !in fullscreenPlaybackSettingsEntries -> item(key = entry.id) {
                                mainRows.getValue(entry)()
                            }
                        }
                    }
                    item(key = "gesture_guide_entry") {
                        PlayerSettingsRow(stringResource(R.string.w9v_gesture_guide_title), stringResource(R.string.w9v_gesture_guide_subtitle)) { page = "gestureGuide" }
                    }
                } else {
                    item {
                        mainRows.values.forEach { row -> row() }
                        PlayerSettingsRow(stringResource(R.string.w9v_gesture_guide_title), stringResource(R.string.w9v_gesture_guide_subtitle)) { page = "gestureGuide" }
                    }
                }
                if (onBpxActions != null) {
                    item(key = "bpx_actions", contentType = "bpx_actions") {
                        PlayerSettingsRow(stringResource(R.string.bpx_actions), onClick = onBpxActions)
                    }
                }
            } else if (page == "playbackSettings") {
                item {
                    PlayerSettingsRow(stringResource(R.string.w9v_back)) { page = "main" }
                    AppText(
                        stringResource(R.string.w9v_entry_playback_settings),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                items(playbackSettingsEntries, key = { it.id }) { entry -> mainRows.getValue(entry)() }
                item(key = "playback_gesture_guide_entry") {
                    PlayerSettingsRow(stringResource(R.string.w9v_gesture_guide_title), stringResource(R.string.w9v_gesture_guide_subtitle)) { page = "gestureGuide" }
                }
            } else if (page != "advanced") {
                item {
                    PlayerSettingsRow(stringResource(R.string.w9v_back)) {
                        page = when (page) {
                            "cdnAdvanced" -> "cdn"
                            "abLoop", "enhancement", "cdn", "transform", "audio", "codec" ->
                                if (customizeFullscreenMoreMenu) "playbackSettings" else "main"
                            else -> "main"
                        }
                    }
                    val submenuTitle = when (page) {
                        "quality" -> stringResource(R.string.w9v_entry_quality)
                        "audio" -> stringResource(R.string.w9v_entry_audio_quality)
                        "codec" -> stringResource(R.string.w9v_entry_codec)
                        "cdn", "cdnAdvanced" -> stringResource(R.string.w9v_entry_cdn)
                        "transform" -> stringResource(R.string.w9v_entry_transform)
                        "abLoop" -> stringResource(R.string.w9v_entry_ab_loop)
                        "enhancement" -> stringResource(R.string.w9v_entry_enhancement)
                        "gestureGuide" -> stringResource(R.string.w9v_gesture_guide_title)
                        "actionCounts" -> stringResource(R.string.w9v_entry_action_counts)
                        "topBarItems" -> stringResource(R.string.w9v_entry_top_bar_items)
                        else -> null
                    }
                    submenuTitle?.let { title ->
                        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                            AppText(title, style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
                        }
                    }
                    when (page) {
                        "gestureGuide" -> {
                            val doubleTapLikeEnabled by remember(context) {
                                com.android.purebilibili.core.store.SettingsManager.getDoubleTapLike(context)
                            }.collectAsStateWithLifecycle(initialValue = true)
                            val longPressSlideMode by remember(context) {
                                com.android.purebilibili.core.store.SettingsManager.getLongPressSpeedSlideMode(context)
                            }.collectAsStateWithLifecycle(
                                initialValue = com.android.purebilibili.core.store.LongPressSpeedSlideMode.PRESETS,
                            )
                            AppText(
                                text = stringResource(R.string.w9v_quick_toggles),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                                color = AppContentColors.secondaryText(),
                            )
                            VideoSettingsSwitchRow(
                                icon = Icons.Outlined.ThumbUp,
                                title = stringResource(R.string.w9v_double_tap_like_title),
                                subtitle = stringResource(R.string.w9v_double_tap_like_sub),
                                checked = doubleTapLikeEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.SettingsManager
                                            .setDoubleTapLike(context, enabled)
                                    }
                                },
                            )
                            PlayerSettingsRow(
                                title = stringResource(R.string.w9v_long_press_slide_title_fmt, longPressSlideMode.label),
                                subtitle = when (longPressSlideMode) {
                                    com.android.purebilibili.core.store.LongPressSpeedSlideMode.OFF ->
                                        stringResource(R.string.w9v_long_press_slide_fixed)
                                    com.android.purebilibili.core.store.LongPressSpeedSlideMode.PRESETS ->
                                        stringResource(R.string.w9v_long_press_slide_stepped)
                                    com.android.purebilibili.core.store.LongPressSpeedSlideMode.CONTINUOUS ->
                                        stringResource(R.string.w9v_long_press_slide_continuous)
                                },
                                onClick = {
                                    val nextMode = when (longPressSlideMode) {
                                        com.android.purebilibili.core.store.LongPressSpeedSlideMode.OFF ->
                                            com.android.purebilibili.core.store.LongPressSpeedSlideMode.PRESETS
                                        com.android.purebilibili.core.store.LongPressSpeedSlideMode.PRESETS ->
                                            com.android.purebilibili.core.store.LongPressSpeedSlideMode.CONTINUOUS
                                        com.android.purebilibili.core.store.LongPressSpeedSlideMode.CONTINUOUS ->
                                            com.android.purebilibili.core.store.LongPressSpeedSlideMode.OFF
                                    }
                                    scope.launch {
                                        com.android.purebilibili.core.store.SettingsManager
                                            .setLongPressSpeedSlideMode(context, nextMode)
                                    }
                                },
                            )
                            AppText(
                                text = stringResource(R.string.w9v_gesture_cheat_sheet),
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                                style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                                color = AppContentColors.secondaryText(),
                            )
                            val gestureCheatSheet = remember(context) {
                                listOf(
                                    context.getString(R.string.w9v_gesture_swipe_lr) to context.getString(R.string.w9v_gesture_swipe_lr_desc),
                                    context.getString(R.string.w9v_gesture_swipe_left_ud) to context.getString(R.string.w9v_gesture_swipe_left_ud_desc),
                                    context.getString(R.string.w9v_gesture_swipe_right_ud) to context.getString(R.string.w9v_gesture_swipe_right_ud_desc),
                                    context.getString(R.string.w9v_gesture_long_press) to context.getString(R.string.w9v_gesture_long_press_desc),
                                    context.getString(R.string.w9v_gesture_pinch) to context.getString(R.string.w9v_gesture_pinch_desc),
                                    context.getString(R.string.w9v_gesture_swipe_bottom_up) to context.getString(R.string.w9v_gesture_swipe_bottom_up_desc),
                                )
                            }
                            gestureCheatSheet.forEach { (gestureTitle, gestureDesc) ->
                                PlayerSettingsRow(title = gestureTitle, subtitle = gestureDesc, onClick = null)
                            }
                        }
                        "topBarItems" -> {
                            com.android.purebilibili.core.store.FullscreenTopBarItemGroup.entries.forEach { group ->
                                AppText(
                                    text = group.title,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppContentColors.secondaryText(),
                                )
                                com.android.purebilibili.core.store.FullscreenTopBarItem.entries
                                    .filter { it.group == group }
                                    .forEach { item ->
                                        PlayerSettingsToggleRow(
                                            title = item.title,
                                            modifier = Modifier.fillMaxWidth(),
                                            checked = visibleTopBarItems?.contains(item) == true,
                                            enabled = visibleTopBarItems != null,
                                            onCheckedChange = { visible ->
                                                scope.launch {
                                                    com.android.purebilibili.core.store.FullscreenTopBarSettings.setVisible(context, item, visible)
                                                }
                                            },
                                        )
                                    }
                            }
                            if (visibleTopBarItems != null &&
                                visibleTopBarItems != com.android.purebilibili.core.store.FullscreenTopBarSettings.defaultVisibleItems
                            ) {
                                PlayerSettingsRow(stringResource(R.string.w9v_reset_default)) {
                                    scope.launch {
                                        com.android.purebilibili.core.store.FullscreenTopBarSettings.resetDefaults(context)
                                    }
                                }
                            }
                        }
                        "actionCounts" -> {
                            FullscreenActionCount.entries.forEach { count ->
                                PlayerSettingsToggleRow(
                                    title = count.title,
                                    modifier = Modifier.fillMaxWidth(),
                                    checked = visibleActionCounts?.contains(count) == true,
                                    enabled = visibleActionCounts != null,
                                    onCheckedChange = { visible ->
                                        scope.launch { FullscreenActionCountSettings.setVisible(context, count, visible) }
                                    },
                                )
                            }
                        }
                        "abLoop" -> {
                            PlayerSettingsRow(
                                stringResource(R.string.w9v_ab_current_range),
                                com.android.purebilibili.feature.video.playback.policy.formatAbLoopSummary(abLoopState),
                                onClick = null,
                            )
                            PlayerSettingsRow(stringResource(R.string.w9v_ab_set_a)) { onSetAbLoopPointA() }
                            PlayerSettingsRow(stringResource(R.string.w9v_ab_set_b)) { onSetAbLoopPointB() }
                            if (abLoopState.hasAnyPoint) {
                                PlayerSettingsRow(stringResource(R.string.w9v_ab_clear)) { onClearAbLoop() }
                            }
                        }
                        "transform" -> {
                            VideoSettingsSwitchRow(flipHorizontalIcon, stringResource(R.string.w9v_flip_horizontal), null, isFlippedHorizontal) { onFlipHorizontal() }
                            VideoSettingsSwitchRow(flipVerticalIcon, stringResource(R.string.w9v_flip_vertical), null, isFlippedVertical) { onFlipVertical() }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppSpacingTokens.Large, vertical = AppSpacingTokens.Small),
                                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    VideoSettingsPanelText(stringResource(R.string.w9v_video_zoom), VideoSettingsPanelTextRole.TITLE)
                                    VideoSettingsPanelText(
                                        "${(videoScale * 100).toInt()}%",
                                        VideoSettingsPanelTextRole.BODY,
                                        color = if (kotlin.math.abs(videoScale - 1f) >= 0.01f) AppContentColors.accent() else AppContentColors.secondaryText(),
                                    )
                                }
                                Slider(
                                    value = videoScale.coerceIn(0.5f, 2.0f),
                                    onValueChange = { onVideoScaleChange((it * 20f).toInt() / 20f) },
                                    valueRange = 0.5f..2.0f,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(0.75f to "75%", 1.0f to "100%", 1.15f to "115%", 1.33f to "21:9", 1.5f to "150%").forEach { (preset, label) ->
                                        val selected = kotlin.math.abs(videoScale - preset) < 0.02f
                                        AppSurface(
                                            onClick = { onVideoScaleChange(preset) },
                                            shape = AppShapes.container(ContainerLevel.Chip),
                                            color = if (selected) AppContentColors.accent().copy(alpha = 0.18f)
                                                else AppSurfaceTokens.surfaceContainerHigh().copy(alpha = 0.65f),
                                        ) {
                                            VideoSettingsPanelText(
                                                text = label,
                                                role = VideoSettingsPanelTextRole.OPTION,
                                                color = if (selected) AppContentColors.accent() else AppContentColors.primaryText(),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            if (isFlippedHorizontal || isFlippedVertical || kotlin.math.abs(videoScale - 1f) >= 0.01f) {
                                PlayerSettingsRow(stringResource(R.string.w9v_reset_default)) {
                                    if (isFlippedHorizontal) onFlipHorizontal()
                                    if (isFlippedVertical) onFlipVertical()
                                    if (kotlin.math.abs(videoScale - 1f) >= 0.01f) onVideoScaleChange(1f)
                                }
                            }
                        }
                        "enhancement" -> {
                            VideoSettingsSwitchRow(
                                icon = qualityIcon,
                                title = stringResource(R.string.w9v_entry_enhancement),
                                subtitle = resolveAnime4KSettingsSubtitle(anime4kEnabled, anime4kAvailable, anime4kBypassReason),
                                checked = anime4kEnabled && anime4kAvailable,
                                enabled = anime4kAvailable,
                                onCheckedChange = { enabled ->
                                    if (anime4kAvailable) onAnime4kToggle(enabled)
                                },
                            )
                            if (anime4kEnabled && anime4kAvailable) {
                                Column(
                                    modifier = Modifier.padding(
                                        horizontal = AppSpacingTokens.Large,
                                        vertical = AppSpacingTokens.Small,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                                ) {
                                    VideoEnhancementAlgorithmOptions(videoEnhancementAlgorithm, onVideoEnhancementAlgorithmChange)
                                    if (videoEnhancementAlgorithm == VideoEnhancementAlgorithm.ANIME4K) {
                                        Anime4KPresetOptions(anime4kPreset, onAnime4kPresetChange)
                                    } else {
                                        FsrSharpnessOptions(fsrSharpness, onFsrSharpnessChange)
                                    }
                                }
                            }
                        }
                        "sleep" -> PlayerSleepTimerSettings(
                            sleepTimerMinutes, onSleepTimerChange,
                            sleepWaitForCurrentVideoEnd, onSleepWaitForCurrentVideoEndChange,
                            sleepExitApp, onSleepExitAppChange, onDismiss,
                        )
                        "quality" -> qualityLabels.forEachIndexed { index, label ->
                            val id = qualityIds.getOrNull(index)
                            PlayerSettingsSelectionRow(
                                title = label,
                                selected = label == currentQualityLabel,
                                enabled = id != null && id in switchableQualityIds,
                            ) { if (label != currentQualityLabel) { onQualitySelected(index); onDismiss() } }
                        }
                        "audio" -> availableAudioQualities.forEach { option ->
                            PlayerSettingsSelectionRow(
                                option.label, option.preferenceId == currentAudioQuality,
                                subtitle = option.codecDescription.takeIf { it.isNotBlank() },
                            ) {
                                onAudioQualityChange(option.preferenceId)
                                onDismiss()
                            }
                        }
                        "codec" -> codecChoices.forEach { family ->
                            val selected = family == normalizeCodecFamilyKey(currentCodec)
                            PlayerSettingsSelectionRow(piliCodecLabel(family), selected) {
                                onCodecChange(family)
                                onDismiss()
                            }
                        }
                        "cdn", "cdnAdvanced" -> {
                            if (page == "cdn") onCdnServiceSelected?.let { select ->
                                cdnServiceLabels.forEachIndexed { index, label ->
                                    PlayerSettingsSelectionRow(label, index == currentCdnServiceIndex) { select(index); onDismiss() }
                                }
                            }
                            if (cdnServiceLabels.isNotEmpty() && page == "cdn") PlayerSettingsRow(stringResource(R.string.w9v_cdn_diagnostics)) { page = "cdnAdvanced" }
                            if (cdnServiceLabels.isEmpty() || page == "cdnAdvanced") {
                            repeat(cdnCount) { index ->
                                val diagnostic = cdnLineDiagnostics.firstOrNull { it.index == index }
                                PlayerSettingsRow(diagnostic?.displayName ?: stringResource(R.string.w9v_cdn_line_fmt, index + 1), if (index == currentCdnIndex) stringResource(R.string.w9v_current) else null) {
                                    com.android.purebilibili.feature.plugin.CdnTransferRuntime.preferHost(diagnostic?.host)
                                    onSwitchCdnTo(index)
                                }
                            }
                            PlaybackCdnDiagnostics(cdnLineDiagnostics, isCdnProbing, cdnCount > 0, onProbeCdnCandidates, onSwitchCdnTo, Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            } else {
                item { PlayerSettingsRow(stringResource(R.string.w9v_back)) { page = "main" } }
                item {
                    onCast?.let { action -> PlayerSettingsRow(stringResource(R.string.w9v_entry_cast)) { dismissWithAction(action) } }
                    onEnterPip?.let { action ->
                        PlayerSettingsRow(enterPipLabel ?: stringResource(R.string.w9v_entry_pip)) {
                            dismissWithAction(action)
                        }
                    }
                    onShare?.let { action -> PlayerSettingsRow(stringResource(R.string.w9v_share)) { dismissWithAction(action) } }
                }
            val groups = VideoControlCenterGroups(this, controlCenterMotion)


            // [New] 资源下载
            groups.item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = customSectionHorizontalPadding,
                            vertical = customSectionVerticalPadding,
                        )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(
                            imageVector = downloadIcon,
                            contentDescription = null,
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(customSectionIconSize)
                        )
                        Spacer(modifier = Modifier.width(customSectionIconGap))
                        VideoSettingsPanelText(
                            text = stringResource(R.string.w9v_resource_download),
                            role = VideoSettingsPanelTextRole.TITLE,

                            legacyFontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText()
                        )
                    }
                    Spacer(modifier = Modifier.height(customTitleToOptionsGap))

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(actionPolicy.rowItemSpacingDp.dp)
                    ) {
                        SettingsActionPill(
                            icon = Icons.Filled.PhotoCamera,
                            label = stringResource(R.string.w9v_video_screenshot),
                            onClick = { dismissWithAction(onCaptureScreenshot) },
                            policy = actionPolicy
                        )
                        SettingsActionPill(
                            icon = musicIcon,
                            label = stringResource(R.string.w9v_download_audio),
                            onClick = { dismissWithAction(onDownloadAudio) },
                            policy = actionPolicy
                        )
                        if (onOpenClipStudio != null) {
                            SettingsActionPill(
                                icon = Icons.Outlined.PlayCircle,
                                label = stringResource(R.string.w9v_clip_segment),
                                onClick = { dismissWithAction(onOpenClipStudio) },
                                policy = actionPolicy
                            )
                        }
                        if (onOpenInAdjacentWindow != null) {
                            SettingsActionPill(
                                icon = Icons.Outlined.PlayCircle,
                                label = stringResource(R.string.w9v_side_by_side_window),
                                onClick = { dismissWithAction(onOpenInAdjacentWindow) },
                                policy = actionPolicy
                            )
                        }
                    }
                }
                SettingsDivider()
            }

            // [New] 次选编码格式选择
            groups.item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = customSectionHorizontalPadding,
                            vertical = customSectionVerticalPadding,
                        )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(
                            imageVector = codecIcon,
                            contentDescription = null,
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(customSectionIconSize)
                        )
                        Spacer(modifier = Modifier.width(customSectionIconGap))
                        VideoSettingsPanelText(
                            text = stringResource(R.string.w9v_secondary_codec),
                            role = VideoSettingsPanelTextRole.TITLE,

                            legacyFontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText()
                        )
                        Spacer(modifier = Modifier.width(customInlineTextGap))

                        val secondCodecLabel = when(currentSecondCodec) {
                            "avc1" -> stringResource(R.string.w9v_codec_avc_compat)
                            "hev1" -> stringResource(R.string.w9v_codec_hevc_eff)
                            "av01" -> stringResource(R.string.w9v_codec_av1_comp)
                            else -> stringResource(R.string.w9v_unknown)
                        }
                        VideoSettingsPanelText(
                            text = secondCodecLabel,
                            role = VideoSettingsPanelTextRole.BODY,

                            color = AppContentColors.secondaryText()
                        )
                    }
                    Spacer(modifier = Modifier.height(customTitleToOptionsGap))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(
                            if (useMiuixNonGlassPresentation) panelSpec.chipSpacing else 8.dp
                        )
                    ) {
                        val codecs = listOf("avc1" to "AVC (H.264)", "hev1" to "HEVC (H.265)", "av01" to "AV1")
                        codecs.forEach { (codec, label) ->
                            val isSelected = currentSecondCodec == codec
                            AppSurface(
                                onClick = { onSecondCodecChange(codec) },
                                shape = playerOptionShape(AppShapes.container(ContainerLevel.Card)),
                                color = playerOptionContainerColor(isSelected,
                                    if (isSelected) AppContentColors.accent() else MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.height(
                                    if (useMiuixNonGlassPresentation) panelSpec.chipHeight else 32.dp
                                )
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(
                                        horizontal = if (useMiuixNonGlassPresentation) {
                                            panelSpec.chipHorizontalPadding
                                        } else {
                                            12.dp
                                        },
                                    ),
                                ) {
                                    VideoSettingsPanelText(
                                        text = label,
                                        role = VideoSettingsPanelTextRole.OPTION,

                                        color = playerOptionContentColor(isSelected,
                                            if (isSelected) AppContentColors.onAccent() else AppContentColors.secondaryText())
                                    )
                                }
                            }
                        }
                    }
                }
                SettingsDivider()
            }

             // [New] 音频语言选择 (AI Translation)
            if (aiAudioInfo?.items?.isNotEmpty() == true) {
                groups.item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = customSectionHorizontalPadding,
                                vertical = customSectionVerticalPadding,
                            )
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            VideoSettingsPanelText(
                                text = stringResource(R.string.w9v_ai_native_translation),
                                role = VideoSettingsPanelTextRole.TITLE,

                                legacyFontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText()
                            )
                            Spacer(modifier = Modifier.width(customInlineTextGap))

                            val currentLangItem = aiAudioInfo.items.find { it.langCode == currentAudioLang }
                            val langLabel = currentLangItem?.langDoc ?: stringResource(R.string.w9v_original_audio)

                            VideoSettingsPanelText(
                                text = langLabel,
                                role = VideoSettingsPanelTextRole.BODY,

                                color = AppContentColors.secondaryText()
                            )
                        }
                        Spacer(modifier = Modifier.height(customTitleToOptionsGap))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(
                                if (useMiuixNonGlassPresentation) panelSpec.chipSpacing else 8.dp
                            )
                        ) {
                            aiAudioInfo.items.forEach { item ->
                                val isSelected = currentAudioLang == item.langCode
                                AppSurface(
                                    onClick = { onAudioLangChange(item.langCode) },
                                    shape = playerOptionShape(AppShapes.container(ContainerLevel.Card)),
                                    color = playerOptionContainerColor(isSelected,
                                    if (isSelected) AppContentColors.accent() else MaterialTheme.colorScheme.surfaceVariant),
                                    modifier = Modifier.height(
                                        if (useMiuixNonGlassPresentation) panelSpec.chipHeight else 32.dp
                                    )
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(
                                            horizontal = if (useMiuixNonGlassPresentation) {
                                                panelSpec.chipHorizontalPadding
                                            } else {
                                                12.dp
                                            },
                                        ),
                                    ) {
                                        VideoSettingsPanelText(
                                            text = item.langDoc,
                                            role = VideoSettingsPanelTextRole.OPTION,

                                            color = playerOptionContentColor(isSelected,
                                            if (isSelected) AppContentColors.onAccent() else AppContentColors.secondaryText())
                                        )
                                    }
                                }
                            }
                        }
                    }
                    SettingsDivider()
                }
            }

            //  播放倍速 - 内联选择
            groups.item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = customSectionHorizontalPadding,
                            vertical = customSectionVerticalPadding,
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(
                            imageVector = speedIcon,
                            contentDescription = null,
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(customSectionIconSize)
                        )
                        Spacer(modifier = Modifier.width(customSectionIconGap))
                        VideoSettingsPanelText(
                            text = stringResource(R.string.w9v_entry_speed),
                            role = VideoSettingsPanelTextRole.TITLE,

                            legacyFontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText()
                        )
                        Spacer(modifier = Modifier.width(customInlineTextGap))
                        VideoSettingsPanelText(
                            text = PlaybackSpeed.formatSpeedFull(currentSpeed),
                            role = VideoSettingsPanelTextRole.BODY,

                            color = AppContentColors.secondaryText()
                        )
                    }
                    Spacer(modifier = Modifier.height(customTitleToOptionsGap))
                    SpeedOptions(
                        currentSpeed = currentSpeed,
                        options = playbackSpeedOptions,
                        onSelect = onSpeedChange
                    )
                    Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
                    VideoSettingsPanelText(
                        text = stringResource(R.string.w9v_speed_list_hint),
                        role = VideoSettingsPanelTextRole.BODY,

                        color = AppContentColors.secondaryText()
                    )
                }
                SettingsDivider()
            }

            groups.item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    VideoSettingsSwitchRow(
                        icon = settingsIcon,
                        title = stringResource(R.string.w9v_remember_last_speed),
                        subtitle = if (rememberLastPlaybackSpeed) {
                            stringResource(R.string.w9v_remember_last_speed_on_sub)
                        } else {
                            stringResource(R.string.w9v_default_speed_fmt, formatPlaybackSpeed(defaultPlaybackSpeed))
                        },
                        checked = rememberLastPlaybackSpeed,
                        onCheckedChange = { checked ->
                            scope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setRememberLastPlaybackSpeed(context, checked)
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))

                    PlaybackSpeedPreferenceControl(
                        currentSpeed = defaultPlaybackSpeed,
                        options = remember(playbackSpeedOptions, defaultPlaybackSpeed) {
                            if (defaultPlaybackSpeed in playbackSpeedOptions) playbackSpeedOptions
                            else (playbackSpeedOptions + defaultPlaybackSpeed).sorted()
                        },
                        onSpeedChange = { speed ->
                            scope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setDefaultPlaybackSpeed(context, speed)
                            }
                        },
                        title = stringResource(R.string.w9v_default_speed_title),
                        subtitle = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    )
                }
                SettingsDivider()
            }

            //  [新增] 双击跳转秒数设置 (带开关)
            groups.item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val doubleTapSeekEnabled by com.android.purebilibili.core.store.SettingsManager
                        .getDoubleTapSeekEnabled(context)
                        .collectAsStateWithLifecycle(initialValue = false)

                    VideoSettingsSwitchRow(
                        icon = speedIcon,
                        title = stringResource(R.string.w9v_double_tap_seek_title),
                        subtitle = if (doubleTapSeekEnabled) {
                            stringResource(R.string.w9v_double_tap_seek_fmt, seekForwardSeconds, seekBackwardSeconds)
                        } else {
                            stringResource(R.string.w9v_already_off)
                        },
                        checked = doubleTapSeekEnabled,
                        onCheckedChange = { checked ->
                            scope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setDoubleTapSeekEnabled(context, checked)
                            }
                        }
                    )

                    // 仅当开启时显示秒数选项
                    AnimatedVisibility(
                        visible = doubleTapSeekEnabled,
                        enter = folmeExpandEnterTransition(useMiuixNonGlassPresentation),
                        exit = folmeExpandExitTransition(useMiuixNonGlassPresentation)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = customSectionHorizontalPadding)) {
                            Spacer(modifier = Modifier.height(customTitleToOptionsGap))

                            // 快进秒数选择
                            VideoSettingsPanelText(
                                text = stringResource(R.string.w9v_seek_forward_sec_label),
                                role = VideoSettingsPanelTextRole.BODY,

                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.padding(bottom = AppSpacingTokens.Small)
                            )
                            SeekSecondsOptions(
                                currentSeconds = seekForwardSeconds,
                                onSelect = { seconds ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.SettingsManager.setSeekForwardSeconds(context, seconds)
                                    }
                                }
                            )

                            Spacer(modifier = Modifier.height(customTitleToOptionsGap))

                            // 后退秒数选择
                            VideoSettingsPanelText(
                                text = stringResource(R.string.w9v_seek_backward_sec_label),
                                role = VideoSettingsPanelTextRole.BODY,

                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.padding(bottom = AppSpacingTokens.Small)
                            )
                            SeekSecondsOptions(
                                currentSeconds = seekBackwardSeconds,
                                onSelect = { seconds ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.SettingsManager.setSeekBackwardSeconds(context, seconds)
                                    }
                                }
                            )
                        }
                    }
                }
                SettingsDivider()
            }

            //  [新增] 长按倍速设置
            groups.item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = customSectionHorizontalPadding,
                            vertical = if (useMiuixNonGlassPresentation) {
                                AppSpacingTokens.Medium
                            } else {
                                8.dp
                            },
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(
                            imageVector = gestureTapIcon,
                            contentDescription = null,
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(customSectionIconSize)
                        )
                        Spacer(modifier = Modifier.width(customSectionIconGap))
                        Column(modifier = Modifier.weight(1f)) {
                            VideoSettingsPanelText(
                                text = stringResource(R.string.w9v_long_press_speed_section),
                                role = VideoSettingsPanelTextRole.TITLE,

                                legacyFontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(customTitleToOptionsGap))
                    LongPressSpeedPreferenceControl(
                        currentSpeed = longPressSpeed,
                        onSpeedChange = { speed ->
                            scope.launch {
                                com.android.purebilibili.core.store.SettingsManager.setLongPressSpeed(context, speed)
                            }
                        },
                        title = null,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                SettingsDivider()
            }

            groups.item {
                VideoSettingsSwitchRow(
                    icon = gestureTapIcon,
                    title = stringResource(R.string.w9v_long_press_speed_lock_title),
                    subtitle = stringResource(R.string.w9v_long_press_speed_lock_sub),
                    checked = longPressSpeedLockEnabled,
                    onCheckedChange = { checked ->
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager
                                .setLongPressSpeedLockEnabled(context, checked)
                            if (checked) {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setLongPressSpeedLockHintShown(context, true)
                            }
                        }
                    }
                )
                SettingsDivider()
            }

            groups.item {
                VideoSettingsSwitchRow(
                    icon = gestureTapIcon,
                    title = stringResource(R.string.w9v_speed_lock_toast_title),
                    subtitle = stringResource(R.string.w9v_speed_lock_toast_sub),
                    checked = longPressSpeedLockFeedbackEnabled,
                    onCheckedChange = { checked ->
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager
                                .setLongPressSpeedLockFeedbackEnabled(context, checked)
                        }
                    }
                )
                SettingsDivider()
            }

            groups.item {
                PlayerTwoFingerSpeedRows(context, scope, flipVerticalIcon, flipHorizontalIcon)
                SettingsDivider()
            }

            groups.item {
                VideoSettingsSwitchRow(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESS_PEAK_DANMAKU),
                    title = stringResource(R.string.w9v_heatmap_trend_title),
                    subtitle = stringResource(if (progressPeakDanmakuEnabled) R.string.w9v_heatmap_trend_on else R.string.w9v_heatmap_trend_off),
                    checked = progressPeakDanmakuEnabled,
                    onCheckedChange = { checked ->
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager
                                .setProgressPeakDanmakuEnabled(context, checked)
                        }
                    }
                )
                SettingsDivider()
            }

            groups.item {
                VideoSettingsSwitchRow(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESS_PEAK_DANMAKU),
                    title = stringResource(R.string.w9v_hot_danmaku_title),
                    subtitle = stringResource(if (danmakuHotBarEnabled) R.string.w9v_hot_danmaku_on else R.string.w9v_hot_danmaku_off),
                    checked = danmakuHotBarEnabled,
                    onCheckedChange = { checked ->
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager
                                .setDanmakuHotBarEnabled(context, checked)
                        }
                    }
                )
                SettingsDivider()
            }
            }
        }
    }
    }
}

/**
 * 设置项组件
 */
@Composable
private fun VideoSettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    AppSwitchPreference(
        icon = icon,
        title = title,
        subtitle = subtitle,
        checked = checked,
        enabled = enabled,
        onCheckedChange = onCheckedChange,
        iconTint = AppSurfaceTokens.onSurfaceVariantActions(),
    )
}


@Composable
private fun SettingsDivider() {
    val spec = rememberVideoSettingsPanelVisualSpec()
    AppHorizontalDivider(
        modifier = Modifier.padding(horizontal = spec.dividerHorizontalPadding),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = spec.dividerAlpha)
    )
}

/**
 * 播放倍速选项
 */
@Composable
private fun SpeedOptions(
    currentSpeed: Float,
    options: List<Float>,
    onSelect: (Float) -> Unit
) {
    val spec = rememberVideoSettingsPanelVisualSpec()
    val displayOptions = remember(options, currentSpeed) {
        if (currentSpeed in options) options else (options + currentSpeed).sorted()
    }

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(spec.chipSpacing)
    ) {
        displayOptions.forEach { speed ->
            val isSelected = currentSpeed == speed
            AppSurface(
                onClick = { onSelect(speed) },
                shape = playerOptionShape(RoundedCornerShape(spec.chipCornerRadius)),
                color = videoSettingsChipContainerColor(isSelected),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = spec.chipHorizontalPadding)
                ) {
                    VideoSettingsPanelText(
                        text = PlaybackSpeed.formatSpeedFull(speed),
                        role = VideoSettingsPanelTextRole.OPTION,

                        color = videoSettingsChipContentColor(isSelected),
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    policy: VideoSettingsPanelActionPolicy
) {
    val usesTonalContainerTreatment = rememberAppPlayerChromeProfile()
        .effects
        .usesTonalContainerTreatment
    AppSurface(
        onClick = onClick,
        shape = RoundedCornerShape(policy.pillHeightDp.dp),
        color = if (usesTonalContainerTreatment) {
            AppSurfaceTokens.secondaryContainer()
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        modifier = Modifier
            .height(policy.pillHeightDp.dp)
            .defaultMinSize(minWidth = policy.pillMinWidthDp.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = policy.pillHorizontalPaddingDp.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(policy.pillIconSizeDp.dp)
            )
            Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
            VideoSettingsPanelText(
                text = label,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                role = VideoSettingsPanelTextRole.OPTION,

                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 双击跳转秒数选项
 */
@Composable
private fun SeekSecondsOptions(
    currentSeconds: Int,
    onSelect: (Int) -> Unit
) {
    val spec = rememberVideoSettingsPanelVisualSpec()
    val options = listOf(5, 10, 15, 20, 30)

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(spec.chipSpacing)
    ) {
        options.forEach { seconds ->
            val isSelected = currentSeconds == seconds
            AppSurface(
                onClick = { onSelect(seconds) },
                shape = playerOptionShape(RoundedCornerShape(spec.chipCornerRadius)),
                color = videoSettingsChipContainerColor(isSelected),
                modifier = Modifier.height(spec.chipHeight)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = spec.chipHorizontalPadding)
                ) {
                    VideoSettingsPanelText(
                        text = "${seconds}s",
                        role = VideoSettingsPanelTextRole.OPTION,

                        color = videoSettingsChipContentColor(isSelected)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerTwoFingerSpeedRows(
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    flipVerticalIcon: ImageVector,
    flipHorizontalIcon: ImageVector,
) {
    val twoFingerVerticalSpeedEnabled by com.android.purebilibili.core.store.SettingsManager
        .getTwoFingerVerticalSpeedEnabled(context)
        .collectAsStateWithLifecycle(initialValue = false)
    val twoFingerHorizontalSpeedEnabled by com.android.purebilibili.core.store.SettingsManager
        .getTwoFingerHorizontalSpeedEnabled(context)
        .collectAsStateWithLifecycle(initialValue = false)
    Column(modifier = Modifier.fillMaxWidth()) {
        VideoSettingsSwitchRow(
            icon = flipVerticalIcon,
            title = stringResource(R.string.w9v_two_finger_v_speed_title),
            subtitle = stringResource(R.string.w9v_two_finger_v_speed_sub),
            checked = twoFingerVerticalSpeedEnabled,
            onCheckedChange = { checked ->
                scope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setTwoFingerVerticalSpeedEnabled(context, checked)
                }
            }
        )

        VideoSettingsSwitchRow(
            icon = flipHorizontalIcon,
            title = stringResource(R.string.w9v_two_finger_h_speed_title),
            subtitle = stringResource(R.string.w9v_two_finger_h_speed_sub),
            checked = twoFingerHorizontalSpeedEnabled,
            onCheckedChange = { checked ->
                scope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setTwoFingerHorizontalSpeedEnabled(context, checked)
                }
            }
        )
    }
}
