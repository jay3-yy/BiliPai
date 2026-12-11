// 文件路径: feature/video/ui/components/VideoSettingsPanel.kt
package com.android.purebilibili.feature.video.ui.components.glass

import com.android.purebilibili.feature.video.ui.components.*

import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.feature.settings.SettingsSingleChoicePreference
import com.android.purebilibili.core.store.ChapterBarPosition
import com.android.purebilibili.core.store.ChapterDisplayMode
import com.android.purebilibili.feature.settings.playbackSettingTitle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.feature.video.screen.AudioModeSleepTimerDialog
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.motion.folmeExpandEnterTransition
import com.android.purebilibili.core.ui.motion.folmeExpandExitTransition
import com.android.purebilibili.core.ui.components.AppSingleChoiceRow
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Close
import com.android.purebilibili.feature.video.ui.components.PanelAction
import com.android.purebilibili.feature.video.ui.components.PlayerDetailPanel
import androidx.compose.material.icons.filled.PhotoCamera
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.ui.rememberAppCodecIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.core.ui.rememberAppFlipHorizontalIcon
import com.android.purebilibili.core.ui.rememberAppFlipVerticalIcon
import com.android.purebilibili.core.ui.rememberAppGestureTapIcon
import com.android.purebilibili.core.ui.rememberAppCommentIcon
import com.android.purebilibili.core.ui.rememberAppHeadphonesIcon
import com.android.purebilibili.core.ui.rememberAppSettingsIcon
import com.android.purebilibili.core.ui.rememberAppMusicIcon
import com.android.purebilibili.core.ui.rememberAppPhotoIcon
import com.android.purebilibili.core.ui.rememberAppQualityIcon
import com.android.purebilibili.core.ui.rememberAppRefreshIcon
import com.android.purebilibili.core.ui.rememberAppSpeedIcon
import com.android.purebilibili.core.ui.rememberAppTimerIcon
import com.android.purebilibili.core.ui.rememberAppWifiIcon
import com.android.purebilibili.core.ui.components.PlaybackSpeedPreferenceControl
import com.android.purebilibili.core.ui.components.LongPressSpeedPreferenceControl
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppPreference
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
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.feature.video.ui.components.playerOptionContainerColor
import com.android.purebilibili.feature.video.ui.components.playerOptionContentColor
import com.android.purebilibili.feature.video.ui.components.playerOptionShape
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.feature.settings.SettingsIconRole
import com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoSettingsPanelHost(
    isFullscreen: Boolean,
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    dragHandle: @Composable (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val windowSize = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    if (isFullscreen && windowSize.width > windowSize.height && LocalPlayerPanelViewport.current != null) {
        PlayerDetailPanel(
            title = stringResource(R.string.w9v_more_actions),
            isFullscreen = true,
            playerBounds = null,
            onDismiss = onDismissRequest,
            modifier = modifier,
            useGlassSurface = true,
        ) { requestDismiss ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(45.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(stringResource(R.string.w9v_more_actions), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                PanelAction(Icons.Default.Close, stringResource(R.string.w9v_close), requestDismiss)
            }
            content()
        }
    } else {
        AppModalBottomSheet(
            modifier = modifier,
            onDismissRequest = onDismissRequest,
            sheetState = sheetState,
            dragHandle = dragHandle,
            content = content,
        )
    }
}

/** 横屏全屏使用侧面板，其他模式保留底部弹窗。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoSettingsPanel(
    // 定时关闭
    sleepTimerMinutes: Int?,
    onSleepTimerChange: (Int?) -> Unit,
    abLoopState: com.android.purebilibili.feature.video.playback.policy.VideoAbLoopState =
        com.android.purebilibili.feature.video.playback.policy.VideoAbLoopState(),
    onSetAbLoopPointA: () -> Unit = {},
    onSetAbLoopPointB: () -> Unit = {},
    onClearAbLoop: () -> Unit = {},
    isFullscreen: Boolean = false,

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
    onCodecChange: (String) -> Unit = {},
    currentSecondCodec: String = "avc1",
    onSecondCodecChange: (String) -> Unit = {},
    currentAudioQuality: Int = -1,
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

    chapterDisplayMode: ChapterDisplayMode = ChapterDisplayMode.WITH_CONTROLS,
    onChapterDisplayModeChange: ((ChapterDisplayMode) -> Unit)? = null,
    chapterBarPosition: ChapterBarPosition = ChapterBarPosition.BOTTOM,
    onChapterBarPositionChange: ((ChapterBarPosition) -> Unit)? = null,
    // 两种方向与材质共用已有的诊断显示设置；未接入的调用方不显示此入口。
    playerDiagnosticsEnabled: Boolean = false,
    onPlayerDiagnosticsChange: ((Boolean) -> Unit)? = null,
    // 关闭面板
    onDismiss: () -> Unit
) {
    val controlCenterMotion = rememberVideoControlCenterMotion()
    // Glass opens fully so its header can stretch the groups upward without competing
    // with a half-expanded anchor. Non-glass retains the original partial-sheet behavior.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = controlCenterMotion != null)
    var showTransformDetails by remember { mutableStateOf(false) }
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
    val usesTonalContainerTreatment = rememberAppPlayerChromeProfile()
        .effects
        .usesTonalContainerTreatment
    val context = androidx.compose.ui.platform.LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val actionPolicy = remember(configuration.screenWidthDp) {
        resolveVideoSettingsPanelActionPolicy(widthDp = configuration.screenWidthDp)
    }
    val scope = rememberCoroutineScope()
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
    val twoFingerVerticalSpeedEnabled by com.android.purebilibili.core.store.SettingsManager
        .getTwoFingerVerticalSpeedEnabled(context)
        .collectAsStateWithLifecycle(initialValue = false
        )
    val twoFingerHorizontalSpeedEnabled by com.android.purebilibili.core.store.SettingsManager
        .getTwoFingerHorizontalSpeedEnabled(context)
        .collectAsStateWithLifecycle(initialValue = false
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
    val visibleTopBarItems by remember(context) {
        com.android.purebilibili.core.store.FullscreenTopBarSettings.getVisibleItems(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    val visibleActionCounts by remember(context) {
        com.android.purebilibili.core.store.FullscreenActionCountSettings.getVisibleCounts(context)
    }.collectAsStateWithLifecycle(initialValue = null)
    var showTopBarItemsDetails by remember { mutableStateOf(false) }
    var showActionCountsDetails by remember { mutableStateOf(false) }
    val timerIcon = rememberAppTimerIcon()
    val refreshIcon = rememberAppRefreshIcon()
    val photoIcon = rememberAppPhotoIcon()
    val downloadIcon = rememberAppDownloadIcon()
    val musicIcon = rememberAppMusicIcon()
    val flipHorizontalIcon = rememberAppFlipHorizontalIcon()
    val flipVerticalIcon = rememberAppFlipVerticalIcon()
    val headphonesIcon = rememberAppHeadphonesIcon()
    val qualityIcon = rememberAppQualityIcon()
    val codecIcon = rememberAppCodecIcon()
    val wifiIcon = rememberAppWifiIcon()
    val speedIcon = rememberAppSpeedIcon()
    val gestureTapIcon = rememberAppGestureTapIcon()
    val settingsIcon = rememberAppSettingsIcon()

    VideoSettingsPanelHost(
        isFullscreen = isFullscreen,
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // Glass alone supplies a gesture header; native hosts keep their original handle.
        dragHandle = if (controlCenterMotion != null) null else {
            { BottomSheetDefaults.DragHandle() }
        },
    ) {
        if (controlCenterMotion != null) {
            VideoControlCenterHandle(
                motion = controlCenterMotion,
                onDismiss = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val nearbyHandoff = com.android.purebilibili.feature.nearby.LocalNearbyHandoff.current
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(
                if (useMiuixNonGlassPresentation) {
                    AppSpacingTokens.ExtraSmall
                } else if (usesTonalContainerTreatment) {
                    4.dp
                } else {
                    8.dp
                }
            )
        ) {
            val groups = VideoControlCenterGroups(this, controlCenterMotion)
            if (nearbyHandoff != null && com.android.purebilibili.feature.nearby.NEARBY_HANDOFF_ENABLED) {
                groups.item {
                    SettingsItem(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.NEARBY_HANDOFF),
                        title = stringResource(R.string.w9v_nearby_handoff_title),
                        subtitle = stringResource(R.string.w9v_nearby_handoff_sub),
                        onClick = {
                            onDismiss()
                            nearbyHandoff.openDevices()
                        },
                    )
                    SettingsDivider()
                }
            }
            onPlayerDiagnosticsChange?.let { change ->
                groups.item {
                    VideoSettingsSwitchRow(
                        icon = com.android.purebilibili.feature.settings.rememberSettingsSemanticIcon(
                            com.android.purebilibili.feature.settings.SettingsIconRole.PLAYER_DIAGNOSTICS
                        ),
                        title = stringResource(R.string.w9v_entry_diagnostics),
                        subtitle = stringResource(R.string.w9v_diagnostics_sub),
                        checked = playerDiagnosticsEnabled,
                        onCheckedChange = change,
                    )
                    SettingsDivider()
                }
            }

            if (onChapterDisplayModeChange != null) {
                groups.item {
                    SettingsSingleChoicePreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.CHAPTER_DISPLAY),
                        title = playbackSettingTitle("playback.chapter_display_mode"),
                        subtitle = chapterDisplayMode.description,
                        options = ChapterDisplayMode.entries.map { AppSegmentOption(it, it.label) },
                        selectedValue = chapterDisplayMode,
                        onSelectionChange = onChapterDisplayModeChange,
                    )
                    SettingsDivider()
                }
            }

            if (onChapterBarPositionChange != null && chapterDisplayMode != ChapterDisplayMode.HIDDEN) {
                groups.item {
                    SettingsSingleChoicePreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.PARTITION_RAIL_POSITION),
                        title = stringResource(R.string.pb_title_chapter_bar_position),
                        subtitle = chapterBarPosition.description,
                        options = ChapterBarPosition.entries.map { AppSegmentOption(it, it.label) },
                        selectedValue = chapterBarPosition,
                        onSelectionChange = onChapterBarPositionChange,
                    )
                    SettingsDivider()
                }
            }

            //  定时关闭 - 垂直布局，选项在下一行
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
                            imageVector = timerIcon,
                            contentDescription = null,
                            tint = if (usesTonalContainerTreatment) {
                                AppSurfaceTokens.onSurfaceVariantActions()
                            } else {
                                AppContentColors.secondaryText()
                            },
                            modifier = Modifier.size(panelSpec.iconSize)
                        )
                        Spacer(modifier = Modifier.width(panelSpec.iconGap))
                        VideoSettingsPanelText(
                            text = stringResource(R.string.w9v_entry_sleep_timer),
                            role = VideoSettingsPanelTextRole.TITLE,

                            legacyFontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText()
                        )
                    }
                    Spacer(modifier = Modifier.height(customTitleToOptionsGap))
                    // 定时选项按钮组 - 支持横向滚动
                    SleepTimerOptions(
                        currentMinutes = sleepTimerMinutes,
                        onSelect = onSleepTimerChange
                    )
                }
                SettingsDivider()
            }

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
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(
                                imageVector = refreshIcon,
                                contentDescription = null,
                                tint = if (abLoopState.isActive) AppContentColors.accent() else AppContentColors.secondaryText(),
                                modifier = Modifier.size(panelSpec.iconSize),
                            )
                            Spacer(modifier = Modifier.width(panelSpec.iconGap))
                            VideoSettingsPanelText(
                                text = stringResource(R.string.w9v_entry_ab_loop),
                                role = VideoSettingsPanelTextRole.TITLE,
                                legacyFontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText(),
                            )
                        }
                        VideoSettingsPanelText(
                            text = com.android.purebilibili.feature.video.playback.policy.formatAbLoopSummary(abLoopState),
                            role = VideoSettingsPanelTextRole.BODY,
                            color = if (abLoopState.isActive) AppContentColors.accent() else AppContentColors.secondaryText(),
                        )
                    }
                    Spacer(modifier = Modifier.height(customTitleToOptionsGap))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(panelSpec.chipSpacing),
                    ) {
                        AppSurface(
                            onClick = onSetAbLoopPointA,
                            shape = RoundedCornerShape(panelSpec.chipCornerRadius),
                            color = if (abLoopState.pointAMs != null) AppContentColors.accent().copy(alpha = 0.18f)
                                else AppSurfaceTokens.surfaceContainerHigh().copy(alpha = 0.7f),
                            modifier = Modifier.height(panelSpec.chipHeight),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = panelSpec.chipHorizontalPadding),
                            ) {
                                VideoSettingsPanelText(
                                    text = stringResource(R.string.w9v_ab_set_a_short),
                                    role = VideoSettingsPanelTextRole.OPTION,
                                    color = if (abLoopState.pointAMs != null) AppContentColors.accent() else AppContentColors.primaryText(),
                                )
                            }
                        }
                        AppSurface(
                            onClick = onSetAbLoopPointB,
                            shape = RoundedCornerShape(panelSpec.chipCornerRadius),
                            color = if (abLoopState.pointBMs != null) AppContentColors.accent().copy(alpha = 0.18f)
                                else AppSurfaceTokens.surfaceContainerHigh().copy(alpha = 0.7f),
                            modifier = Modifier.height(panelSpec.chipHeight),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = panelSpec.chipHorizontalPadding),
                            ) {
                                VideoSettingsPanelText(
                                    text = stringResource(R.string.w9v_ab_set_b_short),
                                    role = VideoSettingsPanelTextRole.OPTION,
                                    color = if (abLoopState.pointBMs != null) AppContentColors.accent() else AppContentColors.primaryText(),
                                )
                            }
                        }
                        if (abLoopState.hasAnyPoint) {
                            AppSurface(
                                onClick = onClearAbLoop,
                                shape = RoundedCornerShape(panelSpec.chipCornerRadius),
                                color = AppSurfaceTokens.surfaceContainerHigh().copy(alpha = 0.7f),
                                modifier = Modifier.height(panelSpec.chipHeight),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = panelSpec.chipHorizontalPadding),
                                ) {
                                    VideoSettingsPanelText(
                                        text = stringResource(R.string.w9v_clear_short),
                                        role = VideoSettingsPanelTextRole.OPTION,
                                        color = AppContentColors.primaryText(),
                                    )
                                }
                            }
                        }
                    }
                }
                SettingsDivider()
            }

            if (isFullscreen) {
                groups.item {
                    SettingsItem(
                        icon = settingsIcon,
                        title = com.android.purebilibili.core.store.FullscreenTopBarSettings.TITLE,
                        subtitle = visibleTopBarItems?.let {
                            stringResource(R.string.w9v_shown_ratio_fmt, it.size, com.android.purebilibili.core.store.FullscreenTopBarItem.entries.size)
                        } ?: stringResource(R.string.w9v_default),
                        onClick = { showTopBarItemsDetails = !showTopBarItemsDetails },
                    )
                    if (showTopBarItemsDetails) {
                        com.android.purebilibili.core.store.FullscreenTopBarItem.entries.forEach { item ->
                            VideoSettingsSwitchRow(
                                icon = settingsIcon,
                                title = item.title,
                                subtitle = item.group.title,
                                checked = visibleTopBarItems?.contains(item) == true,
                                enabled = visibleTopBarItems != null,
                                onCheckedChange = { visible ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.FullscreenTopBarSettings.setVisible(context, item, visible)
                                    }
                                },
                            )
                        }
                        if (visibleTopBarItems != null &&
                            visibleTopBarItems != com.android.purebilibili.core.store.FullscreenTopBarSettings.defaultVisibleItems
                        ) {
                            SettingsItem(
                                icon = refreshIcon,
                                title = stringResource(R.string.w9v_reset_default),
                                onClick = {
                                    scope.launch {
                                        com.android.purebilibili.core.store.FullscreenTopBarSettings.resetDefaults(context)
                                    }
                                },
                            )
                        }
                    }
                    SettingsDivider()
                }

                groups.item {
                    SettingsItem(
                        icon = qualityIcon,
                        title = com.android.purebilibili.core.store.FullscreenActionCountSettings.TITLE,
                        subtitle = visibleActionCounts?.let {
                            stringResource(R.string.w9v_shown_ratio_fmt, it.size, com.android.purebilibili.core.store.FullscreenActionCount.entries.size)
                        } ?: stringResource(R.string.w9v_default),
                        onClick = { showActionCountsDetails = !showActionCountsDetails },
                    )
                    if (showActionCountsDetails) {
                        com.android.purebilibili.core.store.FullscreenActionCount.entries.forEach { count ->
                            VideoSettingsSwitchRow(
                                icon = qualityIcon,
                                title = count.title,
                                subtitle = null,
                                checked = visibleActionCounts?.contains(count) == true,
                                enabled = visibleActionCounts != null,
                                onCheckedChange = { visible ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.FullscreenActionCountSettings.setVisible(context, count, visible)
                                    }
                                },
                            )
                        }
                    }
                    SettingsDivider()
                }
            }

            groups.item {
                //  重载视频
                SettingsItem(
                    icon = refreshIcon,
                    title = stringResource(R.string.w9v_entry_reload),
                    onClick = {
                        onReload()
                        onDismiss()
                    }
                )
                SettingsDivider()
            }

            groups.item {
                SettingsItem(
                    icon = settingsIcon,
                    title = stringResource(R.string.w9v_danmaku_settings_title),
                    onClick = onDanmakuSettingsClick,
                )
                SettingsDivider()
            }

            if (onShowDanmakuPool != null) {
                groups.item {
                    SettingsItem(
                        icon = rememberAppCommentIcon(),
                        title = stringResource(R.string.w9v_view_danmaku_list),
                        subtitle = stringResource(R.string.w9v_danmaku_list_sub),
                        onClick = {
                            onDismiss()
                            onShowDanmakuPool()
                        },
                    )
                    SettingsDivider()
                }
            }

            groups.item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    VideoSettingsSwitchRow(
                        icon = qualityIcon,
                        title = stringResource(R.string.w9v_entry_enhancement),
                        subtitle = resolveAnime4KSettingsSubtitle(
                            enabled = anime4kEnabled,
                            available = anime4kAvailable,
                            bypassReason = anime4kBypassReason
                        ),
                        checked = anime4kEnabled && anime4kAvailable,
                        onCheckedChange = { enabled ->
                            if (anime4kAvailable) onAnime4kToggle(enabled)
                        }
                    )
                    AnimatedVisibility(
                        visible = anime4kEnabled && anime4kAvailable
                    ) {
                        Column(
                            modifier = Modifier.padding(
                                horizontal = AppSpacingTokens.Large,
                                vertical = AppSpacingTokens.Small,
                            ),
                            verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)
                        ) {
                            VideoEnhancementAlgorithmOptions(
                                algorithm = videoEnhancementAlgorithm,
                                onAlgorithmChange = onVideoEnhancementAlgorithmChange
                            )
                            if (videoEnhancementAlgorithm == VideoEnhancementAlgorithm.ANIME4K) {
                                Anime4KPresetOptions(
                                    preset = anime4kPreset,
                                    onPresetChange = onAnime4kPresetChange
                                )
                            } else {
                                FsrSharpnessOptions(
                                    sharpness = fsrSharpness,
                                    onSharpnessChange = onFsrSharpnessChange
                                )
                            }
                        }
                    }
                }
                SettingsDivider()
            }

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
                            icon = photoIcon,
                            label = stringResource(R.string.w9v_entry_save_cover),
                            onClick = {
                                onSaveCover()
                                onDismiss()
                            },
                            policy = actionPolicy
                        )
                        SettingsActionPill(
                            icon = Icons.Filled.PhotoCamera,
                            label = stringResource(R.string.w9v_video_screenshot),
                            onClick = {
                                onCaptureScreenshot()
                                onDismiss()
                            },
                            policy = actionPolicy
                        )
                        SettingsActionPill(
                            icon = musicIcon,
                            label = stringResource(R.string.w9v_download_audio),
                            onClick = {
                                onDownloadAudio()
                                onDismiss()
                            },
                            policy = actionPolicy
                        )
                    }
                }
                SettingsDivider()
            }

            groups.item {
                SettingsItem(
                    icon = flipHorizontalIcon,
                    title = stringResource(R.string.w9v_entry_transform),
                    subtitle = buildList {
                        if (isFlippedHorizontal) add(stringResource(R.string.w9v_flip_horizontal))
                        if (isFlippedVertical) add(stringResource(R.string.w9v_flip_vertical))
                        if (kotlin.math.abs(videoScale - 1f) >= 0.01f) add("${(videoScale * 100).toInt()}%")
                    }.joinToString("、").ifEmpty { stringResource(R.string.w9v_default) },
                    onClick = { showTransformDetails = !showTransformDetails },
                )
                if (showTransformDetails) {
                    VideoSettingsSwitchRow(flipHorizontalIcon, stringResource(R.string.w9v_flip_horizontal), null, isFlippedHorizontal) { onFlipHorizontal() }
                    VideoSettingsSwitchRow(flipVerticalIcon, stringResource(R.string.w9v_flip_vertical), null, isFlippedVertical) { onFlipVertical() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = customSectionHorizontalPadding,
                                vertical = AppSpacingTokens.Small,
                            ),
                        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VideoSettingsPanelText(stringResource(R.string.w9v_video_zoom), VideoSettingsPanelTextRole.TITLE, color = AppContentColors.primaryText())
                            VideoSettingsPanelText(
                                "${(videoScale * 100).toInt()}%",
                                VideoSettingsPanelTextRole.BODY,
                                color = if (kotlin.math.abs(videoScale - 1f) >= 0.01f) AppContentColors.accent() else AppContentColors.secondaryText(),
                            )
                        }
                        com.android.purebilibili.core.ui.components.AppSlider(
                            value = videoScale.coerceIn(0.5f, 2.0f),
                            onValueChange = { onVideoScaleChange((it * 20f).toInt() / 20f) },
                            valueRange = 0.5f..2.0f,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(panelSpec.chipSpacing),
                        ) {
                            listOf(0.75f to "75%", 1.0f to "100%", 1.15f to "115%", 1.33f to "21:9", 1.5f to "150%").forEach { (preset, label) ->
                                val selected = kotlin.math.abs(videoScale - preset) < 0.02f
                                AppSurface(
                                    onClick = { onVideoScaleChange(preset) },
                                    shape = RoundedCornerShape(panelSpec.chipCornerRadius),
                                    color = if (selected) AppContentColors.accent().copy(alpha = 0.18f)
                                        else AppSurfaceTokens.surfaceContainerHigh().copy(alpha = 0.7f),
                                    modifier = Modifier.height(panelSpec.chipHeight),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = panelSpec.chipHorizontalPadding),
                                    ) {
                                        VideoSettingsPanelText(
                                            text = label,
                                            role = VideoSettingsPanelTextRole.OPTION,
                                            color = if (selected) AppContentColors.accent() else AppContentColors.primaryText(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (isFlippedHorizontal || isFlippedVertical || kotlin.math.abs(videoScale - 1f) >= 0.01f) {
                        SettingsItem(
                            icon = refreshIcon,
                            title = stringResource(R.string.w9v_reset_default),
                            onClick = {
                                if (isFlippedHorizontal) onFlipHorizontal()
                                if (isFlippedVertical) onFlipVertical()
                                if (kotlin.math.abs(videoScale - 1f) >= 0.01f) onVideoScaleChange(1f)
                            },
                        )
                    }
                }
                SettingsDivider()
            }

            //  选择画质 - 内联选择
            if (qualityLabels.isNotEmpty()) {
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
                                imageVector = qualityIcon,
                                contentDescription = null,
                                tint = AppContentColors.secondaryText(),
                                modifier = Modifier.size(customSectionIconSize)
                            )
                            Spacer(modifier = Modifier.width(customSectionIconGap))
                            VideoSettingsPanelText(
                                text = stringResource(R.string.w9v_entry_quality),
                                role = VideoSettingsPanelTextRole.TITLE,

                                legacyFontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText()
                            )
                            Spacer(modifier = Modifier.width(customInlineTextGap))
                            VideoSettingsPanelText(
                                text = stringResource(R.string.w9v_current_value, currentQualityLabel),
                                role = VideoSettingsPanelTextRole.BODY,

                                color = AppContentColors.secondaryText()
                            )
                        }
                        Spacer(modifier = Modifier.height(customTitleToOptionsGap))
                        // 画质选项
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(panelSpec.chipSpacing)
                ) {
                            qualityLabels.forEachIndexed { index, label ->
                                val isSelected = label == currentQualityLabel
                                val qualityId = qualityIds.getOrNull(index) ?: 0
                                val isSwitchable = qualityId in switchableQualityIds
                                // Shared by glass, MD3 and Miuix: an actual server stream
                                // remains selectable even when local membership is stale.
                                val isEnabled = isSwitchable
                                val containerColor = when {
                                    isSelected -> videoSettingsChipContainerColor(true)
                                    isEnabled -> videoSettingsChipContainerColor(false)
                                    else -> videoSettingsChipContainerColor(false).copy(alpha = 0.55f)
                                }
                                val contentColor = when {
                                    isSelected -> videoSettingsChipContentColor(true)
                                    isEnabled -> videoSettingsChipContentColor(false)
                                    else -> videoSettingsChipContentColor(false).copy(alpha = 0.45f)
                                }

                                AppSurface(
                                    onClick = {
                                        if (!isSelected && isEnabled) {
                                            onQualitySelected(index)
                                        }
                                    },
                                    enabled = isSelected || isEnabled,
                                    shape = playerOptionShape(RoundedCornerShape(panelSpec.chipCornerRadius)),
                                    color = containerColor,
                                    modifier = Modifier.height(panelSpec.chipHeight)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = panelSpec.chipHorizontalPadding)
                                    ) {
                                        VideoSettingsPanelText(
                                            text = label,
                                            role = VideoSettingsPanelTextRole.OPTION,

                                            color = contentColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                    SettingsDivider()
                }
            }

            // [New] 编码格式选择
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
                            text = stringResource(R.string.w9v_codec_title),
                            role = VideoSettingsPanelTextRole.TITLE,

                            legacyFontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText()
                        )
                        Spacer(modifier = Modifier.width(customInlineTextGap))

                        val codecLabel = when(currentCodec) {
                            "avc1" -> stringResource(R.string.w9v_codec_avc_compat)
                            "hev1" -> stringResource(R.string.w9v_codec_hevc_rec)
                            "av01" -> stringResource(R.string.w9v_codec_av1_ult)
                            else -> stringResource(R.string.w9v_unknown)
                        }
                        VideoSettingsPanelText(
                            text = codecLabel,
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
                            val isSelected = currentCodec == codec
                            AppSurface(
                                onClick = { onCodecChange(codec) },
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

            // 音质入口始终保留，具体选项仍以当前播放资源真实返回的数据为准。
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
                            imageVector = musicIcon,
                            contentDescription = null,
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(customSectionIconSize)
                        )
                        Spacer(modifier = Modifier.width(customSectionIconGap))
                        VideoSettingsPanelText(
                            text = stringResource(R.string.w9v_audio_quality_panel_title),
                            role = VideoSettingsPanelTextRole.TITLE,

                            legacyFontWeight = FontWeight.Medium,
                            color = AppContentColors.primaryText()
                        )
                        Spacer(modifier = Modifier.width(customInlineTextGap))

                        val audioLabel = availableAudioQualities
                            .firstOrNull { it.preferenceId == currentAudioQuality }
                            ?.label
                            ?: stringResource(R.string.w9v_auto)
                        VideoSettingsPanelText(
                            text = audioLabel,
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
                        availableAudioQualities.forEach { option ->
                            val isSelected = currentAudioQuality == option.preferenceId
                            AppSurface(
                                onClick = { onAudioQualityChange(option.preferenceId) },
                                shape = playerOptionShape(AppShapes.container(ContainerLevel.Card)),
                                color = playerOptionContainerColor(isSelected,
                                    if (isSelected) AppContentColors.accent() else MaterialTheme.colorScheme.surfaceVariant),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    VideoSettingsPanelText(
                                        text = option.label,
                                        role = VideoSettingsPanelTextRole.OPTION,

                                        color = playerOptionContentColor(isSelected,
                                            if (isSelected) AppContentColors.onAccent() else AppContentColors.secondaryText())
                                    )
                                    if (option.isHiRes) {
                                        HiResBadge()
                                    }
                                    if (option.isDolby) {
                                        DolbyBadge()
                                    }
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

            // CDN 设置始终可见；候选线路由当前 playurl 会话提供。
            if (cdnCount > 0) {
                groups.item {
                    val diagnosticsByIndex = cdnLineDiagnostics.associateBy { it.index }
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
                                imageVector = wifiIcon,
                                contentDescription = null,
                                tint = AppContentColors.secondaryText(),
                                modifier = Modifier.size(customSectionIconSize)
                            )
                            Spacer(modifier = Modifier.width(customSectionIconGap))
                            VideoSettingsPanelText(
                                text = stringResource(R.string.w9v_playback_lines_title),
                                role = VideoSettingsPanelTextRole.TITLE,

                                legacyFontWeight = FontWeight.Medium,
                                color = AppContentColors.primaryText()
                            )
                            Spacer(modifier = Modifier.width(customInlineTextGap))
                            VideoSettingsPanelText(
                                text = diagnosticsByIndex[currentCdnIndex]?.displayName
                                    ?: stringResource(R.string.w9v_cdn_current_line_fmt, currentCdnIndex + 1),
                                role = VideoSettingsPanelTextRole.BODY,

                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(customTitleToOptionsGap))
                        var showDiagnostics by remember { mutableStateOf(false) }
                        AppButton(
                            onClick = { showDiagnostics = !showDiagnostics },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppText(stringResource(if (showDiagnostics) R.string.w9v_cdn_hide_diag else R.string.w9v_cdn_show_diag))
                        }
                        Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
                        if (showDiagnostics) {
                            PlaybackCdnDiagnostics(
                                diagnostics = cdnLineDiagnostics,
                                checking = isCdnProbing,
                                canCheck = cdnCount > 0,
                                onCheck = onProbeCdnCandidates,
                                onSwitchTo = onSwitchCdnTo,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
                        AppText(stringResource(R.string.w9v_cdn_switch_hint))
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)) {
                            repeat(cdnCount) { index ->
                                val diagnostic = diagnosticsByIndex[index]
                                CdnLineRow(
                                    index = index,
                                    isSelected = index == currentCdnIndex,
                                    diagnostic = diagnostic,
                                    onClick = {
                                        com.android.purebilibili.feature.plugin.CdnTransferRuntime.preferHost(diagnostic?.host)
                                        if (index != currentCdnIndex) onSwitchCdnTo(index)
                                    }
                                )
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
                        title = stringResource(R.string.w9v_default_speed_title),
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
                        title = null,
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
                Column(modifier = Modifier.fillMaxWidth()) {
                    VideoSettingsSwitchRow(
                        icon = flipVerticalIcon,
                        title = stringResource(R.string.w9v_two_finger_v_speed_title),
                        subtitle = stringResource(R.string.w9v_two_finger_fs_exclusive_sub),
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
                        subtitle = stringResource(R.string.w9v_two_finger_fs_exclusive_sub),
                        checked = twoFingerHorizontalSpeedEnabled,
                        onCheckedChange = { checked ->
                            scope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setTwoFingerHorizontalSpeedEnabled(context, checked)
                            }
                        }
                    )
                }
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
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    AppPreference(
        icon = icon,
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        iconTint = AppSurfaceTokens.onSurfaceVariantActions(),
        showChevron = trailing == null,
        trailingContent = trailing,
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

@Composable
private fun CdnLineRow(
    index: Int,
    isSelected: Boolean,
    diagnostic: CdnLineDiagnostic?,
    onClick: () -> Unit
) {
    val status = listOfNotNull(diagnostic?.sourceLabel, diagnostic?.statusLabel ?: stringResource(R.string.w9v_cdn_not_tested))
        .joinToString(" · ")
    val host = diagnostic?.host ?: stringResource(R.string.w9v_cdn_line_compact_fmt, index + 1)
    val displayName = diagnostic?.displayName ?: stringResource(R.string.w9v_cdn_line_compact_fmt, index + 1)
    val metric = buildString {
        diagnostic?.latencyMs?.let { append("${it}ms") }
        diagnostic?.speedKbps?.let {
            if (isNotEmpty()) append(" · ")
            append("${it / 1024}Mbps")
        }
        if ((diagnostic?.errorCount ?: 0) > 0) {
            if (isNotEmpty()) append(" · ")
            append(stringResource(R.string.w9v_cdn_fail_count_fmt, diagnostic?.errorCount ?: 0))
        }
        if ((diagnostic?.bufferingCount ?: 0) > 0) {
            if (isNotEmpty()) append(" · ")
            append(stringResource(R.string.w9v_cdn_buffer_count_fmt, diagnostic?.bufferingCount ?: 0))
        }
    }.ifBlank { stringResource(R.string.w9v_cdn_manual_test_hint) }

    AppSingleChoiceRow(
        selected = isSelected,
        onClick = onClick,
        shape = AppShapes.container(ContainerLevel.Chip),
        modifier = Modifier.fillMaxWidth()
    ) {
            Column(modifier = Modifier.weight(1f)) {
                VideoSettingsPanelText(
                    text = displayName,
                    role = VideoSettingsPanelTextRole.BODY,

                    legacyFontWeight = FontWeight.Medium,
                    color = AppSurfaceTokens.onSurfaceContainerHigh()
                )
                VideoSettingsPanelText(
                    text = "$status · $host",
                    role = VideoSettingsPanelTextRole.DIAGNOSTIC,

                    color = AppSurfaceTokens.onSurfaceVariantSummary(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                VideoSettingsPanelText(
                    text = metric,
                    role = VideoSettingsPanelTextRole.DIAGNOSTIC,

                    color = AppSurfaceTokens.onSurfaceVariantSummary(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
    }
}

/**
 * 定时关闭选项
 */
@Composable
private fun SleepTimerOptions(
    currentMinutes: Int?,
    onSelect: (Int?) -> Unit
) {
    var showCustomTimer by remember { mutableStateOf(false) }
    if (showCustomTimer) {
        AudioModeSleepTimerDialog(
            currentMinutes = currentMinutes,
            onDismiss = { showCustomTimer = false },
            onSelectPreset = { onSelect(it); showCustomTimer = false },
            onConfirmCustom = { onSelect(it); showCustomTimer = false },
        )
    }
    val spec = rememberVideoSettingsPanelVisualSpec()
    val options = listOf(
        null to stringResource(R.string.w9v_disabled_off),
        15 to stringResource(R.string.w9v_sleep_15m),
        30 to stringResource(R.string.w9v_sleep_30m),
        60 to stringResource(R.string.w9v_sleep_1h),
        90 to stringResource(R.string.w9v_sleep_1_5h),
    )

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(spec.chipSpacing)
    ) {
        options.forEach { (minutes, label) ->
            val isSelected = currentMinutes == minutes
            AppSurface(
                onClick = { onSelect(minutes) },
                shape = playerOptionShape(RoundedCornerShape(spec.chipCornerRadius)),
                color = videoSettingsChipContainerColor(isSelected),
                modifier = Modifier.height(spec.chipHeight)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = spec.chipHorizontalPadding)
                ) {
                    VideoSettingsPanelText(
                        text = label,
                        role = VideoSettingsPanelTextRole.OPTION,

                        color = videoSettingsChipContentColor(isSelected)
                    )
                }
            }
        }
        AppTextButton(onClick = { showCustomTimer = true }) {
            AppText(stringResource(R.string.w9v_custom))
        }
    }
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

/**
 * 翻转/模式切换按钮
 */
@Composable
private fun FlipButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    policy: VideoSettingsPanelActionPolicy
) {
    val spec = rememberVideoSettingsPanelVisualSpec()
    AppSurface(
        onClick = onClick,
        shape = RoundedCornerShape(policy.pillHeightDp.dp),
        color = if (isActive) videoSettingsChipContainerColor(true) else videoSettingsChipContainerColor(false).copy(alpha = 0.78f),
        border = if (isActive) null else null,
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
                tint = if (isActive)
                    videoSettingsChipContentColor(true)
                else
                    videoSettingsChipContentColor(false),
                modifier = Modifier.size(policy.pillIconSizeDp.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            VideoSettingsPanelText(
                text = label,
                role = VideoSettingsPanelTextRole.OPTION,

                legacyFontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                color = if (isActive)
                    videoSettingsChipContentColor(true)
                else
                    videoSettingsChipContentColor(false)
            )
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
