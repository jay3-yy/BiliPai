// 文件路径: feature/settings/PlaybackSettingsScreen.kt
package com.android.purebilibili.feature.settings

import com.android.purebilibili.app.StatusBarScrollableContent

import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText

import com.android.purebilibili.core.ui.components.AppSegmentOption
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.android.purebilibili.feature.settings.ui.LocalSettingsTopContentPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.android.purebilibili.R
import com.android.purebilibili.core.store.DEFAULT_DASH_SEGMENT_REQUESTS_ENABLED
import com.android.purebilibili.core.store.DEFAULT_PLAYER_DIAGNOSTIC_LOGGING_ENABLED
import com.android.purebilibili.core.store.DEFAULT_QUALITY_SWITCH_FAILURE_DIALOG_ENABLED
import com.android.purebilibili.core.store.DEFAULT_QUALITY_SWITCH_FAILURE_DIALOG_ONCE_ENABLED
import com.android.purebilibili.core.store.DEFAULT_PLAYBACK_SPEED_OPTIONS
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.audio.library.displayTitle
import com.android.purebilibili.core.util.isPictureInPicturePermissionGranted
import com.android.purebilibili.core.util.openPictureInPictureSettings
import com.android.purebilibili.core.store.LONG_PRESS_SPEED_HINT_ALPHA_MAX
import com.android.purebilibili.core.store.LONG_PRESS_SPEED_HINT_ALPHA_MIN
import com.android.purebilibili.core.store.LONG_PRESS_SPEED_HINT_SCALE_MAX
import com.android.purebilibili.core.store.LONG_PRESS_SPEED_HINT_SCALE_MIN
import com.android.purebilibili.core.store.LONG_PRESS_SPEED_HINT_STEP
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.core.store.player.DEFAULT_AUDIO_QUALITY_FOLLOW_LAST
import com.android.purebilibili.core.ui.adaptive.resolveDeviceUiProfile
import com.android.purebilibili.core.store.ChapterBarPosition
import com.android.purebilibili.core.store.ChapterDisplayMode
import com.android.purebilibili.core.store.BottomProgressBehavior
import com.android.purebilibili.core.store.FullscreenAspectRatio
import com.android.purebilibili.core.store.PlaybackCompletionBehavior
import com.android.purebilibili.core.store.PlayerCollapseRule
import com.android.purebilibili.core.store.PortraitPlayerCollapseMode
import com.android.purebilibili.core.theme.LocalSettingsLiquidGlassEnabled
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.util.LocalAppOrientationPolicy
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.feature.settings.PlaybackOrientationDisableReason
import com.android.purebilibili.feature.settings.resolvePlaybackOrientationSettingsState
import com.android.purebilibili.feature.settings.ui.SettingsPageScaffold
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.feature.screenshot.AppScreenshotCaptureMode
import com.android.purebilibili.feature.screenshot.AppScreenshotGestureMode
import com.android.purebilibili.feature.video.subtitle.SubtitleAutoPreference
import com.android.purebilibili.feature.video.subtitle.isSubtitleFeatureEnabledForUser
import com.android.purebilibili.feature.plugin.PlaybackCdnPreference
import com.android.purebilibili.feature.settings.AI_REPLY_FILTER_SETTING_ID
import com.android.purebilibili.feature.settings.AiReplyFilterPreference
import com.android.purebilibili.feature.settings.COMMENT_BLOCK_SETTING_ID
import com.android.purebilibili.feature.settings.CommentBlockPreference
import com.android.purebilibili.feature.settings.PlaybackCdnPreferenceMenu
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.core.ui.animation.EntranceGroup
import com.android.purebilibili.core.ui.animation.entrance
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.navigation.NavigationSettingsStore
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.core.ui.AppStatusPillBus

/**
 *  播放设置二级页面
 * iOS 风格设计
 */
enum class PlaybackSettingsPage(private val defaultTitle: String) {
    PLAYBACK("播放器与画质"),
    FULLSCREEN("全屏与手势"), COMMENTS("评论与内容"),
    DECODER("视频解码"), DIAGNOSTICS("播放器诊断");

    val title: String
        get() = when (this) {
            PLAYBACK -> localizedString(R.string.playback_settings_title, defaultTitle)
            FULLSCREEN -> localizedString(R.string.pb_page_fullscreen, defaultTitle)
            COMMENTS -> localizedString(R.string.pb_page_comments, defaultTitle)
            DECODER -> localizedString(R.string.pb_page_decoder, defaultTitle)
            DIAGNOSTICS -> localizedString(R.string.pb_page_diagnostics, defaultTitle)
        }
}

@Composable
private fun PlaybackSettingsPage.localizedTitle(): String = when (this) {
    PlaybackSettingsPage.PLAYBACK -> stringResource(R.string.playback_settings_title)
    PlaybackSettingsPage.FULLSCREEN -> stringResource(R.string.pb_page_fullscreen)
    PlaybackSettingsPage.COMMENTS -> stringResource(R.string.pb_page_comments)
    PlaybackSettingsPage.DECODER -> stringResource(R.string.pb_page_decoder)
    PlaybackSettingsPage.DIAGNOSTICS -> stringResource(R.string.pb_page_diagnostics)
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun PlaybackSettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onBack: () -> Unit,
    page: PlaybackSettingsPage = PlaybackSettingsPage.PLAYBACK,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val homeConfiguration = rememberSettingsHomeConfiguration()
    val navigation = rememberDetailNavigation(
        SettingsSearchTarget.PLAYBACK, onBack, playbackDetails + SettingsDetail.Network,
    )
    val screenTitle = navigation.page?.let { stringResource(it.title) } ?: page.localizedTitle()
    val backLabel = stringResource(R.string.common_back)
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    if (navigation.page == SettingsDetail.Network) {
        CompositionLocalProvider(LocalSettingsLiquidGlassEnabled provides homeConfiguration.isLiquidGlassEnabled) {
            PlaybackNetworkSettingsPage(headerBlurEnabled = state.headerBlurEnabled, onBack = navigation.back)
        }
        return
    }

    SettingsPageScaffold(
        title = screenTitle,
        onBack = navigation.back,
        backContentDescription = backLabel,
        bottomContentPadding = bottomContentPadding,
        scrollHost = SettingsPageScrollHost.External,
        externalContentHandlesTopPadding = true,
        topBarBlurEnabled = state.headerBlurEnabled,
    ) {
        CompositionLocalProvider(LocalSettingsLiquidGlassEnabled provides homeConfiguration.isLiquidGlassEnabled) {
            PlaybackSettingsContent(
                viewModel = viewModel,
                state = state,
                page = page,
                navigation = navigation,
            )
        }
    }
}

/**
 * 播放设置内容 - 可在 BottomSheet 中或分栏布局中复用
 */
@Composable
private fun PlaybackSettingsContent(
    viewModel: SettingsViewModel,
    state: SettingsUiState,
    modifier: Modifier = Modifier,
    page: PlaybackSettingsPage = PlaybackSettingsPage.PLAYBACK,
    navigation: DetailNavigation,
) {
    val preferencesState by viewModel.playbackPreferences.collectAsStateWithLifecycle()
    val playbackPreferences = preferencesState
    if (playbackPreferences == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppCircularProgressIndicator()
        }
        return
    }
    val playerConfiguration = rememberSettingsPlayerConfiguration()
    val detail = navigation.page
    val listState = navigation.list
    StatusBarScrollableContent(listState)
    val focusRequest by SettingsSearchFocusController.request.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val warningTint = AppContentColors.warning()
    val transferStateForSummary by com.android.purebilibili.feature.plugin.CdnTransferRuntime.state.collectAsStateWithLifecycle()

    LaunchedEffect(focusRequest?.token, page, detail) {
        val request = focusRequest ?: return@LaunchedEffect
        val playbackFocusId = when (request.target) {
            SettingsSearchTarget.PLAYBACK -> request.focusId
            else -> resolveSettingsSceneDetailFocus(request.target)
                ?.takeIf { it.target == SettingsSearchTarget.PLAYBACK }
                ?.focusId
        } ?: return@LaunchedEffect
        val destination = settingsDetailFor(settingsFocusKey(request.settingId, playbackFocusId))
        if (destination != detail) return@LaunchedEffect
        val index = resolvePlaybackSettingsItemScrollIndex(
            page, playbackFocusId, request.settingId, visibleSection = detail?.keys?.first() ?: SettingsSearchFocusIds.PLAYBACK_NETWORK,
        )
        if (index == null) {
            SettingsSearchFocusController.clear(request.token)
            return@LaunchedEffect
        }
        androidx.compose.runtime.withFrameNanos { }
        if (request.settingId != null) listState.scrollToItem(index) else listState.animateScrollToItem(index)
        if (request.settingId == null) SettingsSearchFocusController.clear(request.token)
        else clearUnclaimedSettingsFocusRequest(request.token)
    }


    var showPipPermissionDialog by remember { mutableStateOf(false) }
    var showNoControlSurfaceDialog by remember { mutableStateOf(false) }
    val settingsScope = rememberCoroutineScope()
    val fullscreenBrightness = if (detail == SettingsDetail.Fullscreen || page == PlaybackSettingsPage.FULLSCREEN) {
        // 授权结果和设置写入由页面持有，滚动回收亮度所在项时仍可完成。
        rememberPlaybackSystemBrightnessControl(
            context,
            settingsScope,
            playerConfiguration.setSystemBrightnessEnabled,
        )
    } else {
        null
    }

    val miniPlayerMode = playbackPreferences.miniPlayerMode
    val stopPlaybackOnExit = playbackPreferences.stopPlaybackOnExit
    val backgroundPlaybackEnabled = playbackPreferences.backgroundPlaybackEnabled
    val modeControlsEnabled = backgroundPlaybackEnabled
    var pipPermissionGranted by remember(context) { mutableStateOf<Boolean?>(null) }
    val audioFocusEnabled = playbackPreferences.audioFocusEnabled
    val superIslandMediaShareEnabled = playbackPreferences.superIslandMediaShareEnabled
    val audioModeAutoPipEnabled = playbackPreferences.audioModeAutoPipEnabled
    val audioNowPlayingBarEnabled = playbackPreferences.audioNowPlayingBarEnabled
    val audioNowPlayingBarDeleteButton by remember(context) {
        SettingsManager.getAudioNowPlayingBarDeleteButton(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val audioNowPlayingBarImmersiveEnabled = playbackPreferences.audioNowPlayingBarImmersiveEnabled
    val audioNowPlayingBarOpensAudioMode = playbackPreferences.audioNowPlayingBarOpensAudioMode
    val musicPlayerUiStyle = playbackPreferences.musicPlayerUiStyle
    val musicLyricsUiStyle = playbackPreferences.musicLyricsUiStyle
    val loudnessNormalizationEnabled = playbackPreferences.loudnessNormalizationEnabled
    val audioSpectrumEnabled = playbackPreferences.audioSpectrumEnabled
    val startupAutoPlayEnabled = playbackPreferences.startupAutoPlayEnabled
    val playbackSpeedOptions by remember(context) { SettingsManager.getPlaybackSpeedOptions(context) }
        .collectAsStateWithLifecycle(initialValue = DEFAULT_PLAYBACK_SPEED_OPTIONS)
    val longPressSpeed = playerConfiguration.longPressSpeed
    val defaultPlaybackSpeed by remember(context) { com.android.purebilibili.core.store.SettingsManager.getDefaultPlaybackSpeed(context) }.collectAsStateWithLifecycle(initialValue = 1.0f)
    val rememberLastPlaybackSpeed by remember(context) { com.android.purebilibili.core.store.SettingsManager.getRememberLastPlaybackSpeed(context) }.collectAsStateWithLifecycle(initialValue = false)
    val longPressSpeedHintHidden = playerConfiguration.longPressSpeedHintHidden
    val longPressSpeedHintStyle = playerConfiguration.longPressSpeedHintStyle
    val longPressSpeedHintScale = playerConfiguration.longPressSpeedHintScale
    val longPressSpeedHintAlpha = playerConfiguration.longPressSpeedHintAlpha
    val videoCodecPreference = playbackPreferences.videoCodecPreference
    val videoSecondCodecPreference = playbackPreferences.videoSecondCodecPreference
    val playbackCdnPreferenceValue by remember(context) { SettingsManager.getPlaybackCdnPreference(context) }
        .collectAsStateWithLifecycle(initialValue = PlaybackCdnPreference.DEFAULT.storageValue)
    val playbackCdnPreference = remember(playbackCdnPreferenceValue) {
        PlaybackCdnPreference.fromStorageValue(playbackCdnPreferenceValue)
    }

    if (detail == SettingsDetail.Background && modeControlsEnabled && miniPlayerMode.supportsSystemPip) {
        // 权限跟随页面前台生命周期，滚动回收画中画列表项时无需重新查询系统。
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            pipPermissionGranted = isPictureInPicturePermissionGranted(context)
        }
    }

    // 权限弹窗逻辑
    if (showPipPermissionDialog) {
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { showPipPermissionDialog = false },
            title = { AppText(stringResource(R.string.pb_pip_perm_title), color = AppContentColors.primaryText()) },
            text = { AppText(stringResource(R.string.pb_pip_perm_message), color = AppContentColors.secondaryText()) },
            confirmButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    onClick = {
                        openPictureInPictureSettings(context)
                        showPipPermissionDialog = false
                    }
                ) { AppText(stringResource(R.string.pb_pip_perm_go_settings)) }
            },
            dismissButton = {
                com.android.purebilibili.core.ui.AppDialogAction(onClick = { showPipPermissionDialog = false }) {
                    AppText(stringResource(R.string.pb_pip_perm_later), color = AppContentColors.secondaryText())
                }
            }
        )
    }

    if (showNoControlSurfaceDialog) {
        DisableNowPlayingBarWithoutMiniPlayerDialog(
            onDismiss = { showNoControlSurfaceDialog = false },
            onSwitchToStopOnExit = {
                showNoControlSurfaceDialog = false
                settingsScope.launch {
                    SettingsManager.setAudioNowPlayingBarEnabled(context, false)
                    applyPlaybackExitScenarios(
                        context = context,
                        inAppExit = InAppExitBehavior.STOP,
                        appBackground = resolveAppBackgroundBehavior(
                            backgroundPlaybackEnabled = backgroundPlaybackEnabled,
                            miniPlayerMode = miniPlayerMode,
                        ),
                    )
                }
            },
            onDisableBarOnly = {
                showNoControlSurfaceDialog = false
                settingsScope.launch {
                    SettingsManager.setAudioNowPlayingBarEnabled(context, false)
                }
            },
        )
    }

    EntranceGroup {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = LocalSettingsTopContentPadding.current,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        )
    ) {

            if (page == PlaybackSettingsPage.PLAYBACK && detail == null) {
            item(key = SettingsSearchFocusIds.PLAYBACK_NETWORK + "_title") {
                Column(modifier = Modifier.entrance()) {
                    PlaybackSceneRecipesSection(viewModel)
                    AppPreferenceSectionTitle(stringResource(R.string.pb_section_network_quality))
                }
            }
            item(key = SettingsSearchFocusIds.PLAYBACK_NETWORK) {
                Box(modifier = Modifier.entrance()) {
                    val scope = rememberCoroutineScope()
                    val wifiQuality = playbackPreferences.wifiQuality
                    val mobileQuality = playbackPreferences.mobileQuality
                    val defaultAudioQuality = playbackPreferences.defaultAudioQuality
                    val autoHighestQualityEnabled = playbackPreferences.autoHighestQualityEnabled
                    val isLoggedIn = com.android.purebilibili.data.repository.VideoRepository.isPlaybackLoggedIn()
                    val isVip = com.android.purebilibili.data.repository.VideoRepository.isPlaybackVip()

                    val qualityOptions = localizeQualityOptions(resolveDefaultPlaybackQualityOptions())
                    val audioQualityOptions = localizeAudioQualityOptions(resolveDefaultAudioQualityOptions(defaultAudioQuality))
                    val normalizedDefaultAudioQuality =
                        normalizeDefaultAudioQualityOption(defaultAudioQuality)

                    fun getQualityLabel(id: Int): String = resolveSelectionLabel(
                        options = qualityOptions,
                        selectedValue = id,
                        fallbackLabel = "720P"
                    )

                    AppPreferenceGroup {
                        SettingsNavigationContainerOrigin(
                            target = com.android.purebilibili.navigation3.BiliPaiNavKey.SettingsSection(SettingsDetail.Network),
                            last = false,
                            onClick = { navigation.open(SettingsDetail.Network) },
                        ) { source, navigate ->
                            AppPreference(
                                icon = rememberSettingsVector(R.drawable.ms_router_24),
                                title = stringResource(R.string.playback_network_hub_title),
                                subtitle = stringResource(R.string.playback_network_hub_subtitle),
                                value = "${playbackCdnPreference.displayName} · ${transferStateForSummary.accelerationMode.label}",
                                contentModifier = source,
                                onClick = navigate,
                            )
                        }
                        AppPreferenceDivider()

                            SettingsItemAnchor("playback.auto_highest_quality_enabled") {
                                val dataSaverForAutoHighest = playbackPreferences.dataSaverMode
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.AUTO_HIGHEST_QUALITY),
                                title = playbackSettingTitle("playback.auto_highest_quality_enabled", context),
                                subtitle = when {
                                    autoHighestQualityEnabled &&
                                        dataSaverForAutoHighest == com.android.purebilibili.core.store.SettingsManager.DataSaverMode.ALWAYS ->
                                        stringResource(R.string.w9u_auto_highest_data_saver_always)
                                    autoHighestQualityEnabled &&
                                        dataSaverForAutoHighest == com.android.purebilibili.core.store.SettingsManager.DataSaverMode.MOBILE_ONLY ->
                                        stringResource(R.string.w9u_auto_highest_data_saver_mobile)
                                    autoHighestQualityEnabled ->
                                        stringResource(R.string.pb_auto_highest_on)
                                    else ->
                                        stringResource(R.string.pb_auto_highest_off)
                                },
                                checked = autoHighestQualityEnabled,
                                onCheckedChange = {
                                    scope.launch {
                                        com.android.purebilibili.core.store.SettingsManager
                                            .setAutoHighestQuality(context, it)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                            }

                        AppPreferenceDivider()

SettingsItemAnchor("playback.wifi_quality") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.WIFI_PLAYBACK_QUALITY),
                            title = settingItemTitle("playback.wifi_quality", context),
                            subtitle = if (autoHighestQualityEnabled) {
                                stringResource(R.string.pb_require_auto_highest_off)
                            } else {
                                resolveDefaultQualitySubtitle(
                                    rawQuality = wifiQuality,
                                    fallbackSubtitle = stringResource(R.string.pb_wifi_only_hint),
                                    isLoggedIn = isLoggedIn,
                                    isVip = isVip
                                )
                            },
                            options = qualityOptions,
                            selectedValue = wifiQuality,
                            enabled = !autoHighestQualityEnabled,
                            onSelectionChange = { qualityId ->
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager
                                        .setWifiQuality(context, qualityId)
                                }
                            }
                        )
}

                        AppPreferenceDivider()

                        // 📉 读取省流量模式，用于显示提示
                        val dataSaverModeForHint = playbackPreferences.dataSaverMode
                        val isDataSaverActive = dataSaverModeForHint != com.android.purebilibili.core.store.SettingsManager.DataSaverMode.OFF
                        val effectiveQuality = resolveEffectiveMobileQuality(
                            rawMobileQuality = mobileQuality,
                            isDataSaverActive = isDataSaverActive
                        )
                        val effectiveQualityLabel = getQualityLabel(effectiveQuality)

SettingsItemAnchor("playback.mobile_quality") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.MOBILE_PLAYBACK_QUALITY),
                            title = settingItemTitle("playback.mobile_quality", context),
                            subtitle = when {
                                autoHighestQualityEnabled ->
                                    stringResource(R.string.pb_require_auto_highest_off)
                                isDataSaverActive && mobileQuality > effectiveQuality ->
                                    stringResource(R.string.pb_mobile_data_saver_cap, effectiveQualityLabel)
                                else -> resolveDefaultQualitySubtitle(
                                    rawQuality = mobileQuality,
                                    fallbackSubtitle = stringResource(R.string.pb_mobile_only_hint),
                                    isLoggedIn = isLoggedIn,
                                    isVip = isVip
                                )
                            },
                            options = qualityOptions,
                            selectedValue = mobileQuality,
                            enabled = !autoHighestQualityEnabled,
                            onSelectionChange = { qualityId ->
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager
                                        .setMobileQuality(context, qualityId)
                                }
                            }
                        )
}

                        AppPreferenceDivider()

                        SettingsItemAnchor("playback.default_audio_quality") {
SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.AUDIO_QUALITY),
                            title = settingItemTitle("playback.default_audio_quality", context),
                            subtitle = if (
                                normalizedDefaultAudioQuality ==
                                DEFAULT_AUDIO_QUALITY_FOLLOW_LAST
                            ) {
                                stringResource(R.string.pb_audio_quality_follow_last)
                            } else {
                                stringResource(R.string.pb_audio_quality_selected)
                            },
                            options = audioQualityOptions,
                            selectedValue = normalizedDefaultAudioQuality,
                            onSelectionChange = { audioQuality ->
                                scope.launch {
                                    PlayerSettingsStore
                                        .setDefaultAudioQuality(context, audioQuality)
                                }
                            }
                        )
}

                        if (isDataSaverActive && mobileQuality > effectiveQuality) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppText(
                                    text = stringResource(R.string.pb_data_saver_cap_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.success().copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }

            }
            if (page == PlaybackSettingsPage.PLAYBACK && detail == null) {
                item(key = "playback_links", contentType = "settings_links") {
                    SettingsDetailLinks(playbackDetails, navigation.open)
                }
            }
            if (detail == SettingsDetail.Saver) {
            item(key = SettingsSearchFocusIds.PLAYBACK_DATA_SAVER + "_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(stringResource(R.string.pb_section_data_saver))
                }
            }
            item(key = SettingsSearchFocusIds.PLAYBACK_DATA_SAVER) {
                Box(modifier = Modifier.entrance()) {
                    val scope = rememberCoroutineScope()
                    val dataSaverMode = playbackPreferences.dataSaverMode
                    val homeSettings = rememberSettingsHomeConfiguration()
                    val dataSaverModeOptions = listOf(
                        AppSegmentOption(com.android.purebilibili.core.store.SettingsManager.DataSaverMode.OFF, stringResource(R.string.pb_data_saver_off)),
                        AppSegmentOption(com.android.purebilibili.core.store.SettingsManager.DataSaverMode.MOBILE_ONLY, stringResource(R.string.pb_data_saver_mobile_only)),
                        AppSegmentOption(com.android.purebilibili.core.store.SettingsManager.DataSaverMode.ALWAYS, stringResource(R.string.pb_data_saver_always))
                    )

                    AppPreferenceGroup {
SettingsItemAnchor("playback.data_saver_mode") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.DATA_SAVER_MODE),
                            title = settingItemTitle("playback.data_saver_mode", context),
                            subtitle = localizedDataSaverDescription(dataSaverMode),
                            options = dataSaverModeOptions,
                            selectedValue = dataSaverMode,
                            onSelectionChange = { mode ->
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager
                                        .setDataSaverMode(context, mode)
                                }
                            }
                        )
}

                        AppPreferenceDivider()

                            SettingsItemAnchor("playback.home_settings.low_quality_home_cover_in_data_saver") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.DATA_SAVER_COVER_QUALITY),
                                title = playbackSettingTitle("playback.home_settings.low_quality_home_cover_in_data_saver", context),
                                subtitle = if (homeSettings.lowQualityHomeCoverInDataSaver) {
                                    stringResource(R.string.pb_low_cover_on)
                                } else {
                                    stringResource(R.string.pb_low_cover_off)
                                },
                                checked = homeSettings.lowQualityHomeCoverInDataSaver,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.SettingsManager
                                            .setLowQualityHomeCoverInDataSaver(context, enabled)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                            }

                        AppPreferenceDivider()

                        val bandwidthLimitPreset = playbackPreferences.playbackBandwidthLimitPreset
                        val bandwidthLimitScope = playbackPreferences.playbackBandwidthLimitScope
                        val bandwidthPresetOptions = listOf(
                            AppSegmentOption(com.android.purebilibili.core.store.PlaybackBandwidthLimitPreset.OFF, stringResource(R.string.pb_bw_limit_off)),
                            AppSegmentOption(com.android.purebilibili.core.store.PlaybackBandwidthLimitPreset.AUTO_BITRATE, stringResource(R.string.pb_bw_limit_auto)),
                            AppSegmentOption(com.android.purebilibili.core.store.PlaybackBandwidthLimitPreset.KB_200, "200 KB/s"),
                            AppSegmentOption(com.android.purebilibili.core.store.PlaybackBandwidthLimitPreset.KB_500, "500 KB/s"),
                            AppSegmentOption(com.android.purebilibili.core.store.PlaybackBandwidthLimitPreset.MB_1, "1 MB/s"),
                            AppSegmentOption(com.android.purebilibili.core.store.PlaybackBandwidthLimitPreset.MB_2, "2 MB/s"),
                        )
                        SettingsItemAnchor("playback.bandwidth_limit_preset") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PERFORMANCE_CAPTURE),
                                title = playbackSettingTitle("playback.bandwidth_limit_preset", context),
                                subtitle = stringResource(R.string.pb_bw_limit_desc),
                                options = bandwidthPresetOptions,
                                selectedValue = bandwidthLimitPreset,
                                onSelectionChange = { preset ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.SettingsManager
                                            .setPlaybackBandwidthLimitPreset(context, preset)
                                    }
                                }
                            )
                        }

                        if (bandwidthLimitPreset != com.android.purebilibili.core.store.PlaybackBandwidthLimitPreset.OFF) {
                            AppPreferenceDivider()
                            val bandwidthScopeOptions = listOf(
                                AppSegmentOption(com.android.purebilibili.core.store.PlaybackBandwidthLimitScope.FOLLOW_DATA_SAVER, stringResource(R.string.pb_bw_scope_follow_saver)),
                                AppSegmentOption(com.android.purebilibili.core.store.PlaybackBandwidthLimitScope.MOBILE_ONLY, stringResource(R.string.pb_data_saver_mobile_only)),
                                AppSegmentOption(com.android.purebilibili.core.store.PlaybackBandwidthLimitScope.ALWAYS, stringResource(R.string.pb_data_saver_always)),
                            )
                            SettingsItemAnchor("playback.bandwidth_limit_scope") {
                                SettingsSingleChoicePreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FEED_API),
                                    title = playbackSettingTitle("playback.bandwidth_limit_scope", context),
                                    subtitle = stringResource(R.string.pb_bw_scope_desc),
                                    options = bandwidthScopeOptions,
                                    selectedValue = bandwidthLimitScope,
                                    onSelectionChange = { newScope ->
                                        scope.launch {
                                            com.android.purebilibili.core.store.SettingsManager
                                                .setPlaybackBandwidthLimitScope(context, newScope)
                                        }
                                    }
                                )
                            }
                        }

                        AppPreferenceDivider()

                        val mediaCacheLimitPreset = playbackPreferences.playbackMediaCacheLimitPreset
                        var mediaCacheUsedBytes by remember { mutableLongStateOf(-1L) }
                        LaunchedEffect(mediaCacheLimitPreset) {
                            mediaCacheUsedBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                com.android.purebilibili.core.player.PlaybackMediaCache.estimateBytes(context)
                            }
                        }
                        val mediaCacheStats = remember(mediaCacheUsedBytes, mediaCacheLimitPreset) {
                            com.android.purebilibili.core.player.PlaybackMediaCache.snapshotStats()
                        }
                        val mediaCacheSubtitle = if (mediaCacheUsedBytes >= 0L) {
                            val usedText = android.text.format.Formatter.formatShortFileSize(context, mediaCacheUsedBytes)
                            val hitRate = mediaCacheStats.hitRatePercent
                            if (hitRate != null) {
                                stringResource(R.string.pb_media_cache_usage_hit_fmt, usedText, mediaCacheLimitPreset.label, hitRate)
                            } else {
                                stringResource(R.string.pb_media_cache_usage_fmt, usedText, mediaCacheLimitPreset.label)
                            }
                        } else {
                            stringResource(R.string.pb_media_cache_limit_desc)
                        }
                        val mediaCacheOptions = com.android.purebilibili.core.store.PlaybackMediaCacheLimitPreset.entries.map {
                            AppSegmentOption(it, it.label)
                        }
                        SettingsItemAnchor("playback.media_cache_limit_mb") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.CACHE_CAPACITY_LIMIT),
                                title = playbackSettingTitle("playback.media_cache_limit_mb", context),
                                subtitle = mediaCacheSubtitle,
                                options = mediaCacheOptions,
                                selectedValue = mediaCacheLimitPreset,
                                onSelectionChange = { preset ->
                                    scope.launch {
                                        com.android.purebilibili.core.store.SettingsManager
                                            .setPlaybackMediaCacheLimitPreset(context, preset)
                                    }
                                }
                            )
                        }
                    }
                }
            }
            }

            if (detail == SettingsDetail.Speed) {
            item(key = SettingsSearchFocusIds.PLAYBACK_SPEED + "_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(stringResource(R.string.pb_section_speed))
                }
            }
            item(key = SettingsSearchFocusIds.PLAYBACK_SPEED) {
                Box(modifier = Modifier.entrance()) {
                    val scope = rememberCoroutineScope()
                    AppPreferenceGroup {
                                SettingsItemAnchor("playback.remember_last_playback_speed") {
                                    AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.REMEMBER_PLAYBACK_SPEED),
                                title = playbackSettingTitle("playback.remember_last_playback_speed", context),
                                subtitle = if (rememberLastPlaybackSpeed) {
                                    stringResource(R.string.pb_remember_speed_on)
                                } else {
                                    stringResource(R.string.pb_remember_speed_off)
                                },
                                checked = rememberLastPlaybackSpeed,
                                onCheckedChange = {
                                    scope.launch {
                                        com.android.purebilibili.core.store.SettingsManager
                                            .setRememberLastPlaybackSpeed(context, it)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                                }
                        AppPreferenceDivider()
                        val longPressSpeedLockEnabled by remember(context) {
                            SettingsManager.getLongPressSpeedLockEnabled(context)
                        }.collectAsStateWithLifecycle(
                            initialValue = remember(context) { SettingsManager.getLongPressSpeedLockEnabledSync(context) }
                        )
                        val longPressSpeedSlideMode by remember(context) {
                            SettingsManager.getLongPressSpeedSlideMode(context)
                        }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.LongPressSpeedSlideMode.PRESETS)
                        SettingsItemAnchor("playback.long_press_speed_slide_adjust_enabled") {
                            val slideBaseSubtitle = when (longPressSpeedSlideMode) {
                                com.android.purebilibili.core.store.LongPressSpeedSlideMode.OFF ->
                                    stringResource(R.string.pb_slide_adjust_off)
                                com.android.purebilibili.core.store.LongPressSpeedSlideMode.PRESETS ->
                                    stringResource(R.string.pb_slide_adjust_presets)
                                com.android.purebilibili.core.store.LongPressSpeedSlideMode.CONTINUOUS ->
                                    stringResource(R.string.pb_slide_adjust_continuous)
                            }
                            val slideSubtitle = if (
                                longPressSpeedLockEnabled &&
                                longPressSpeedSlideMode != com.android.purebilibili.core.store.LongPressSpeedSlideMode.OFF
                            ) {
                                "$slideBaseSubtitle\n${stringResource(R.string.pb_slide_adjust_lock_active_note)}"
                            } else {
                                slideBaseSubtitle
                            }
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.LONG_PRESS_SPEED_SLIDE),
                                title = playbackSettingTitle("playback.long_press_speed_slide_adjust_enabled", context),
                                subtitle = slideSubtitle,
                                options = listOf(
                                    AppSegmentOption(
                                        com.android.purebilibili.core.store.LongPressSpeedSlideMode.OFF,
                                        stringResource(R.string.pb_enum_slide_mode_off),
                                    ),
                                    AppSegmentOption(
                                        com.android.purebilibili.core.store.LongPressSpeedSlideMode.PRESETS,
                                        stringResource(R.string.pb_enum_slide_mode_presets),
                                    ),
                                    AppSegmentOption(
                                        com.android.purebilibili.core.store.LongPressSpeedSlideMode.CONTINUOUS,
                                        stringResource(R.string.pb_enum_slide_mode_continuous),
                                    ),
                                ),
                                selectedValue = longPressSpeedSlideMode,
                                onSelectionChange = { mode ->
                                    scope.launch {
                                        SettingsManager.setLongPressSpeedSlideMode(context, mode)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                            LongPressSlideSpeedLivePreview(
                                mode = longPressSpeedSlideMode,
                                hintStyle = longPressSpeedHintStyle,
                                hintAlpha = longPressSpeedHintAlpha,
                            )
                        }
                        AppPreferenceDivider()
                        SettingsItemAnchor("playback.long_press_speed_lock_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_LOCK),
                                title = playbackSettingTitle("playback.long_press_speed_lock_enabled", context),
                                subtitle = stringResource(R.string.pb_lock_speed_subtitle),
                                checked = longPressSpeedLockEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { SettingsManager.setLongPressSpeedLockEnabled(context, enabled) }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        val longPressSpeedLockFeedbackEnabled by remember(context) {
                            SettingsManager.getLongPressSpeedLockFeedbackEnabled(context)
                        }.collectAsStateWithLifecycle(
                            initialValue = remember(context) { SettingsManager.getLongPressSpeedLockFeedbackEnabledSync(context) }
                        )
                        SettingsItemAnchor("playback.long_press_speed_lock_feedback_enabled") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.LONG_PRESS_SPEED_LOCK_FEEDBACK),
                                title = playbackSettingTitle("playback.long_press_speed_lock_feedback_enabled", context),
                                subtitle = if (longPressSpeedLockFeedbackEnabled) {
                                    stringResource(R.string.pb_lock_feedback_on)
                                } else {
                                    stringResource(R.string.pb_lock_feedback_off)
                                },
                                checked = longPressSpeedLockFeedbackEnabled,
                                enabled = longPressSpeedLockEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        SettingsManager.setLongPressSpeedLockFeedbackEnabled(context, enabled)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        AppPreferenceDivider()
                        TwoFingerSpeedPreferences(context, scope)
                        AppPreferenceDivider()
                        SettingsItemAnchor("playback.long_press_speed_hint_hidden") {
                            AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.LONG_PRESS_SPEED_HINT),
                                title = playbackSettingTitle("playback.long_press_speed_hint_hidden", context),
                                subtitle = if (longPressSpeedHintHidden) {
                                    stringResource(R.string.pb_hide_speed_hint_on)
                                } else {
                                    stringResource(R.string.pb_hide_speed_hint_off)
                                },
                                checked = longPressSpeedHintHidden,
                                onCheckedChange = { hidden ->
                                    scope.launch {
                                        SettingsManager.setLongPressSpeedHintHidden(context, hidden)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        var showSpeedHintAppearance by rememberSaveable { mutableStateOf(false) }
                        AppPreferenceDivider()
                        SettingsItemAnchor("playback.long_press_speed_hint_style") {
                            SettingsSingleChoicePreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYBACK_SPEED),
                                title = playbackSettingTitle("playback.long_press_speed_hint_style", context),
                                subtitle = if (longPressSpeedHintHidden) {
                                    stringResource(R.string.pb_speed_hint_style_hidden_note)
                                } else {
                                    when (longPressSpeedHintStyle) {
                                        com.android.purebilibili.core.store.LongPressSpeedHintStyle.PILL ->
                                            stringResource(R.string.pb_speed_hint_style_pill_subtitle)
                                        com.android.purebilibili.core.store.LongPressSpeedHintStyle.RING ->
                                            stringResource(R.string.pb_speed_hint_style_ring_subtitle)
                                    }
                                },
                                options = listOf(
                                    AppSegmentOption(
                                        com.android.purebilibili.core.store.LongPressSpeedHintStyle.PILL,
                                        stringResource(R.string.pb_enum_speed_hint_style_pill),
                                    ),
                                    AppSegmentOption(
                                        com.android.purebilibili.core.store.LongPressSpeedHintStyle.RING,
                                        stringResource(R.string.pb_enum_speed_hint_style_ring),
                                    ),
                                ),
                                selectedValue = longPressSpeedHintStyle,
                                enabled = !longPressSpeedHintHidden,
                                onSelectionChange = { style ->
                                    scope.launch {
                                        SettingsManager.setLongPressSpeedHintStyle(context, style)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        if (!longPressSpeedHintHidden) {
                            AppPreferenceDivider()
                            AppPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.LONG_PRESS_SPEED_HINT),
                                title = "高级倍速提示样式",
                                subtitle = if (showSpeedHintAppearance) "收起提示大小与透明度调节" else "展开提示大小与透明度调节",
                                showChevron = false,
                                onClick = { showSpeedHintAppearance = !showSpeedHintAppearance },
                                iconTint = AppContentColors.secondaryText(),
                            )
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !longPressSpeedHintHidden && showSpeedHintAppearance,
                            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
                        ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                        AppPreferenceDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val hintScaleSteps = (
                                (LONG_PRESS_SPEED_HINT_SCALE_MAX - LONG_PRESS_SPEED_HINT_SCALE_MIN) /
                                    LONG_PRESS_SPEED_HINT_STEP
                                ).roundToInt() - 1
                            var hintScale by remember(longPressSpeedHintScale) { mutableFloatStateOf(longPressSpeedHintScale) }
                            val hintAlphaSteps = (
                                (LONG_PRESS_SPEED_HINT_ALPHA_MAX - LONG_PRESS_SPEED_HINT_ALPHA_MIN) /
                                    LONG_PRESS_SPEED_HINT_STEP
                                ).roundToInt() - 1
                            var hintAlpha by remember(longPressSpeedHintAlpha) { mutableFloatStateOf(longPressSpeedHintAlpha) }
                            LongPressSpeedHintAppearancePreview(
                                hintStyle = longPressSpeedHintStyle,
                                speed = longPressSpeed,
                                hintScale = hintScale,
                                hintAlpha = hintAlpha,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.pb_speed_hint_scale_title),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = AppContentColors.primaryText()
                                    )
                                    Text(
                                        text = stringResource(R.string.pb_speed_hint_scale_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppContentColors.secondaryText()
                                    )
                                }
                                AppSurface(
                                    shape = AppShapes.container(ContainerLevel.Pill),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${(hintScale * 100f).roundToInt()}%",
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            AppSlider(
                                value = hintScale,
                                onValueChange = { hintScale = it },
                                onValueChangeFinished = {
                                    scope.launch {
                                        SettingsManager.setLongPressSpeedHintScale(context, hintScale)
                                    }
                                },
                                valueRange = LONG_PRESS_SPEED_HINT_SCALE_MIN..LONG_PRESS_SPEED_HINT_SCALE_MAX,
                                steps = hintScaleSteps
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.pb_speed_hint_alpha_title),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = AppContentColors.primaryText()
                                    )
                                    Text(
                                        text = stringResource(R.string.pb_speed_hint_alpha_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppContentColors.secondaryText()
                                    )
                                }
                                AppSurface(
                                    shape = AppShapes.container(ContainerLevel.Pill),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${(hintAlpha * 100f).roundToInt()}%",
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            AppSlider(
                                value = hintAlpha,
                                onValueChange = { hintAlpha = it },
                                onValueChangeFinished = {
                                    scope.launch {
                                        SettingsManager.setLongPressSpeedHintAlpha(context, hintAlpha)
                                    }
                                },
                                valueRange = LONG_PRESS_SPEED_HINT_ALPHA_MIN..LONG_PRESS_SPEED_HINT_ALPHA_MAX,
                                steps = hintAlphaSteps
                            )
                        }
                        }
                        }
                        AppPreferenceDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlaybackSpeedOptionsMenuPreference(
                                options = playbackSpeedOptions,
                                defaultSpeed = defaultPlaybackSpeed,
                                onAddSpeed = { speed ->
                                    scope.launch {
                                        SettingsManager.addPlaybackSpeedOption(context, speed)
                                    }
                                },
                                onRemoveSpeed = { speed ->
                                    scope.launch {
                                        SettingsManager.removePlaybackSpeedOption(context, speed)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            AppPreferenceDivider()
                            AppSingleChoicePreference(
                                selectedValue = defaultPlaybackSpeed,
                                options = playbackSpeedOptions.map { AppChoiceOption(it, formatPlaybackSpeed(it)) },
                                presentation = AppSingleChoicePresentation.WINDOW_POPUP,
                                onValueChange = { speed ->
                                    scope.launch {
                                        SettingsManager.setDefaultPlaybackSpeed(context, speed)
                                    }
                                },
                                title = stringResource(R.string.pb_default_speed_title),
                                subtitle = stringResource(R.string.pb_default_speed_subtitle),
                                modifier = Modifier.fillMaxWidth()
                            )
                            AppPreferenceDivider()
                            LongPressSpeedPreferenceControl(
                                currentSpeed = longPressSpeed,
                                onSpeedChange = { speed ->
                                    scope.launch {
                                        SettingsManager.setLongPressSpeed(context, speed)
                                    }
                                },
                                title = stringResource(R.string.pb_long_press_speed_title),
                                subtitle = stringResource(R.string.pb_long_press_speed_subtitle),
                                titleTrailingContent = {
                                    SettingsFeaturePreviewEntry(
                                        feature = SettingsFeaturePreview.LONG_PRESS,
                                        currentEnabled = true,
                                        speed = longPressSpeed,
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }

            //  小窗播放
            }

            if (detail == SettingsDetail.Subtitles) {
                item(key = SettingsSearchFocusIds.PLAYBACK_INTERACTION + "_title") {
                    AppPreferenceSectionTitle(stringResource(R.string.pb_section_subtitles_autoplay))
                }
                item(key = SettingsSearchFocusIds.PLAYBACK_INTERACTION) {
                    PlaybackInteractionSettingsSection(
                        context = context,
                        state = state,
                        viewModel = viewModel,
                        playbackControls = true,
                    )
                }
            }
            if (detail == SettingsDetail.Background) {
            item(key = SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER + "_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(stringResource(R.string.pb_section_mini_bg))
                }
            }
            miniPlayerPreferenceGroup(PlaybackMiniPlayerGroup.BACKGROUND) {
                val currentInAppExitBehavior = resolveInAppExitBehavior(
                    stopPlaybackOnExit = stopPlaybackOnExit,
                    miniPlayerMode = miniPlayerMode,
                )
                val currentAppBackgroundBehavior = resolveAppBackgroundBehavior(
                    backgroundPlaybackEnabled = backgroundPlaybackEnabled,
                    miniPlayerMode = miniPlayerMode,
                )
                val inAppExitOptions = InAppExitBehavior.entries.map { mode ->
                    AppSegmentOption(
                        value = mode,
                        label = stringResource(mode.labelRes),
                        description = stringResource(mode.descriptionRes),
                    )
                }
                val appBackgroundOptions = AppBackgroundBehavior.entries.map { mode ->
                    AppSegmentOption(
                        value = mode,
                        label = stringResource(mode.labelRes),
                        description = stringResource(mode.descriptionRes),
                    )
                }
                SettingsItemAnchor("playback.stop_playback_on_exit") {
                    SettingsItemAnchor("playback.mini_player_mode") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.EXIT_PLAYER_MODE),
                            title = stringResource(R.string.pb_in_app_exit_title),
                            subtitle = if (
                            !audioNowPlayingBarEnabled &&
                            currentInAppExitBehavior == InAppExitBehavior.BACKGROUND_AUDIO
                        ) {
                            stringResource(
                                R.string.w20_pb_no_ctrl_exit_note_fmt,
                                stringResource(currentInAppExitBehavior.descriptionRes),
                            )
                        } else {
                            stringResource(currentInAppExitBehavior.descriptionRes)
                        },
                            options = inAppExitOptions,
                            selectedValue = currentInAppExitBehavior,
                            onSelectionChange = { behavior ->
                                settingsScope.launch {
                                    applyPlaybackExitScenarios(
                                        context = context,
                                        inAppExit = behavior,
                                        appBackground = currentAppBackgroundBehavior,
                                    )
                                }
                            },
                        )
                    }
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.background_playback_enabled") {
                    SettingsSingleChoicePreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.BACKGROUND_PLAYBACK),
                        title = stringResource(R.string.pb_app_bg_title),
                        subtitle = stringResource(currentAppBackgroundBehavior.descriptionRes),
                        options = appBackgroundOptions,
                        selectedValue = currentAppBackgroundBehavior,
                        onSelectionChange = { behavior ->
                            settingsScope.launch {
                                applyPlaybackExitScenarios(
                                    context = context,
                                    inAppExit = currentInAppExitBehavior,
                                    appBackground = behavior,
                                )
                            }
                            if (behavior.supportsSystemPip &&
                                !isPictureInPicturePermissionGranted(context)
                            ) {
                                showPipPermissionDialog = true
                            }
                        },
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.audio_focus_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.AUDIO_FOCUS),
                        title = playbackSettingTitle("playback.audio_focus_enabled", context),
                        subtitle = if (audioFocusEnabled) {
                            stringResource(R.string.pb_audio_focus_on)
                        } else {
                            stringResource(R.string.pb_audio_focus_off)
                        },
                        checked = audioFocusEnabled,
                        onCheckedChange = {
                            settingsScope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setAudioFocusEnabled(context, it)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.super_island_media_share_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.SETTINGS_SHARE),
                        title = playbackSettingTitle("playback.super_island_media_share_enabled", context),
                        subtitle = if (superIslandMediaShareEnabled) {
                            stringResource(R.string.pb_super_island_on)
                        } else {
                            stringResource(R.string.pb_super_island_off)
                        },
                        checked = superIslandMediaShareEnabled,
                        onCheckedChange = { enabled ->
                            settingsScope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setSuperIslandMediaShareEnabled(context, enabled)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
            }

            miniPlayerPreferenceGroup(PlaybackMiniPlayerGroup.NOW_PLAYING_BAR) {
                val returnHomeFromVideoChain by remember(context) {
                    NavigationSettingsStore.getReturnHomeFromVideoChain(context)
                }.collectAsStateWithLifecycle(initialValue = false)
                SettingsItemAnchor("playback.return_home_from_video_chain") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_FEED),
                        title = playbackSettingTitle("playback.return_home_from_video_chain", context),
                        subtitle = stringResource(R.string.pb_return_home_subtitle),
                        checked = returnHomeFromVideoChain,
                        onCheckedChange = { enabled ->
                            settingsScope.launch {
                                NavigationSettingsStore.setReturnHomeFromVideoChain(context, enabled)
                            }
                        },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.audio_now_playing_bar_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.NOW_PLAYING_BAR),
                        title = playbackSettingTitle("playback.audio_now_playing_bar_enabled", context),
                        subtitle = if (audioNowPlayingBarEnabled) {
                            stringResource(R.string.pb_now_playing_bar_on)
                        } else if (
                            resolveInAppExitBehavior(
                                stopPlaybackOnExit = stopPlaybackOnExit,
                                miniPlayerMode = miniPlayerMode,
                            ) == InAppExitBehavior.BACKGROUND_AUDIO
                        ) {
                            stringResource(
                                R.string.w20_pb_no_ctrl_bar_note_fmt,
                                stringResource(R.string.pb_now_playing_bar_off),
                            )
                        } else {
                            stringResource(R.string.pb_now_playing_bar_off)
                        },
                        checked = audioNowPlayingBarEnabled,
                        onCheckedChange = { enabled ->
                            val isHiddenBackgroundAudio = !enabled &&
                                resolveInAppExitBehavior(
                                    stopPlaybackOnExit = stopPlaybackOnExit,
                                    miniPlayerMode = miniPlayerMode,
                                ) == InAppExitBehavior.BACKGROUND_AUDIO
                            if (isHiddenBackgroundAudio) {
                                showNoControlSurfaceDialog = true
                            } else {
                                settingsScope.launch {
                                    com.android.purebilibili.core.store.SettingsManager
                                        .setAudioNowPlayingBarEnabled(context, enabled)
                                }
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.audio_now_playing_bar_opens_audio_mode") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.AUDIO_MODE_ENTRY),
                        title = playbackSettingTitle("playback.audio_now_playing_bar_opens_audio_mode", context),
                        subtitle = if (!audioNowPlayingBarEnabled) {
                            stringResource(R.string.w9u_require_now_playing_bar)
                        } else if (audioNowPlayingBarOpensAudioMode) {
                            stringResource(R.string.pb_now_playing_audio_on)
                        } else {
                            stringResource(R.string.pb_now_playing_audio_off)
                        },
                        checked = audioNowPlayingBarOpensAudioMode,
                        enabled = audioNowPlayingBarEnabled,
                        onCheckedChange = {
                            settingsScope.launch {
                                SettingsManager.setAudioNowPlayingBarOpensAudioMode(context, it)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
            }

            miniPlayerPreferenceGroup(PlaybackMiniPlayerGroup.AUDIO) {
                SettingsItemAnchor("playback.loudness_normalization_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.LOUDNESS_NORMALIZATION),
                        title = playbackSettingTitle("playback.loudness_normalization_enabled", context),
                        subtitle = if (loudnessNormalizationEnabled) {
                            stringResource(R.string.pb_loudness_on)
                        } else {
                            stringResource(R.string.pb_loudness_off)
                        },
                        checked = loudnessNormalizationEnabled,
                        onCheckedChange = {
                            settingsScope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setLoudnessNormalizationEnabled(context, it)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
                AppPreferenceDivider()
                val sleepTimerFadeOutEnabled by remember(context) {
                    SettingsManager.getSleepTimerFadeOutEnabled(context)
                }.collectAsStateWithLifecycle(
                    initialValue = remember(context) { SettingsManager.getSleepTimerFadeOutEnabledSync(context) }
                )
                val sleepTimerFadeDurationSec by remember(context) {
                    SettingsManager.getSleepTimerFadeDurationSec(context)
                }.collectAsStateWithLifecycle(
                    initialValue = remember(context) { SettingsManager.getSleepTimerFadeDurationSecSync(context) }
                )
                SettingsItemAnchor("playback.sleep_timer_fade_out_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.VIDEO_DURATION_BADGES),
                        title = playbackSettingTitle("playback.sleep_timer_fade_out_enabled", context),
                        subtitle = if (sleepTimerFadeOutEnabled) {
                            stringResource(R.string.pb_sleep_fade_on)
                        } else {
                            stringResource(R.string.pb_sleep_fade_off)
                        },
                        checked = sleepTimerFadeOutEnabled,
                        onCheckedChange = { enabled ->
                            settingsScope.launch { SettingsManager.setSleepTimerFadeOutEnabled(context, enabled) }
                        },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
                if (sleepTimerFadeOutEnabled) {
                    var showFadeDurationDialog by rememberSaveable { mutableStateOf(false) }
                    AppPreferenceDivider()
                    SettingsItemAnchor("playback.sleep_timer_fade_duration_sec") {
                        AppPreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.TIME_STATUS),
                            title = playbackSettingTitle("playback.sleep_timer_fade_duration_sec", context),
                            subtitle = stringResource(R.string.pb_sleep_fade_duration_subtitle),
                            value = stringResource(R.string.pb_duration_sec_spaced, sleepTimerFadeDurationSec),
                            onClick = { showFadeDurationDialog = true },
                            iconTint = AppContentColors.secondaryText(),
                        )
                    }
                    if (showFadeDurationDialog) {
                        com.android.purebilibili.feature.video.ui.components.SleepTimerFadeDurationDialog(
                            fadeDurationSec = sleepTimerFadeDurationSec,
                            onDismiss = { showFadeDurationDialog = false },
                            onConfirm = { sec ->
                                settingsScope.launch { SettingsManager.setSleepTimerFadeDurationSec(context, sec) }
                                showFadeDurationDialog = false
                            },
                        )
                    }
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.audio_spectrum_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.AUDIO_SPECTRUM),
                        title = playbackSettingTitle("playback.audio_spectrum_enabled", context),
                        subtitle = stringResource(R.string.pb_spectrum_subtitle),
                        checked = audioSpectrumEnabled,
                        onCheckedChange = {
                            settingsScope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setAudioSpectrumEnabled(context, it)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.startup_auto_play_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.STARTUP_RESUME),
                        title = playbackSettingTitle("playback.startup_auto_play_enabled", context),
                        subtitle = if (startupAutoPlayEnabled) {
                            stringResource(R.string.pb_startup_autoplay_on)
                        } else {
                            stringResource(R.string.pb_startup_autoplay_off)
                        },
                        checked = startupAutoPlayEnabled,
                        onCheckedChange = {
                            settingsScope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setStartupAutoPlayEnabled(context, it)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.listen_video_auto_resume") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.AUTO_PLAY_ON_OPEN),
                        title = playbackSettingTitle("playback.listen_video_auto_resume", context),
                        subtitle = stringResource(R.string.pb_listen_video_auto_resume_desc),
                        checked = playbackPreferences.listenVideoAutoResume,
                        onCheckedChange = { enabled ->
                            settingsScope.launch {
                                SettingsManager.setListenVideoAutoResume(context, enabled)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
                AppPreferenceDivider()
                val listenSectionPrefs = remember(
                    playbackPreferences.listenVideoHiddenSectionsRaw,
                    playbackPreferences.listenVideoDefaultSectionRaw,
                ) {
                    com.android.purebilibili.feature.audio.library.reconcileListenVideoSectionPreferences(
                        playbackPreferences.listenVideoHiddenSectionsRaw,
                        playbackPreferences.listenVideoDefaultSectionRaw,
                    )
                }
                var showListenSectionsDialog by rememberSaveable { mutableStateOf(false) }
                SettingsItemAnchor("playback.listen_video_visible_sections") {
                    AppPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.DISPLAY_STYLE),
                        title = "听歌页顶部分类",
                        subtitle = com.android.purebilibili.feature.audio.library
                            .formatListenVideoVisibleSectionsSummary(context, listenSectionPrefs.visibleSections),
                        onClick = { showListenSectionsDialog = true },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
                if (showListenSectionsDialog) {
                    com.android.purebilibili.feature.audio.screen.ListenVideoSectionsCustomizeDialog(
                        prefs = listenSectionPrefs,
                        showDefaultSectionPicker = false,
                        onSave = { nextHidden, nextDefault ->
                            settingsScope.launch {
                                val visible = com.android.purebilibili.feature.audio.library
                                    .resolveVisibleListenVideoSections(nextHidden)
                                val reconciledDefault = com.android.purebilibili.feature.audio.library
                                    .resolveDefaultListenVideoSection(nextDefault.name, visible)
                                SettingsManager.updateListenVideoSectionPreferences(
                                    context = context,
                                    hiddenSectionsRaw = com.android.purebilibili.feature.audio.library
                                        .serializeHiddenListenVideoSections(nextHidden),
                                    defaultSectionRaw = reconciledDefault.name,
                                )
                            }
                        },
                        onDismiss = { showListenSectionsDialog = false },
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.listen_video_default_section") {
                    val sectionOptions = remember(listenSectionPrefs.visibleSections, context) {
                        listenSectionPrefs.visibleSections.map { section ->
                            AppSegmentOption(
                                value = section,
                                label = section.displayTitle(context),
                            )
                        }
                    }
                    SettingsSingleChoicePreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.STARTUP_RESUME),
                        title = "听歌页默认分类",
                        subtitle = if (listenSectionPrefs.visibleSections.size <= 1) {
                            "当前仅保留「${listenSectionPrefs.defaultSection.displayTitle(context)}」"
                        } else {
                            "进入底部听歌页时默认打开「${listenSectionPrefs.defaultSection.displayTitle(context)}」"
                        },
                        options = sectionOptions,
                        selectedValue = listenSectionPrefs.defaultSection,
                        enabled = listenSectionPrefs.visibleSections.size > 1,
                        onSelectionChange = { section ->
                            settingsScope.launch {
                                SettingsManager.updateListenVideoSectionPreferences(
                                    context = context,
                                    hiddenSectionsRaw = com.android.purebilibili.feature.audio.library
                                        .serializeHiddenListenVideoSections(listenSectionPrefs.hiddenSections),
                                    defaultSectionRaw = section.name,
                                )
                            }
                        },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.music_player_ui_style") {
                    SettingsSingleChoicePreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.DISPLAY_STYLE),
                        title = settingItemTitle("playback.music_player_ui_style", context),
                        subtitle = when (musicPlayerUiStyle) {
                            SettingsManager.MusicPlayerUiStyle.ALBUM ->
                                stringResource(R.string.pb_music_ui_album_desc)
                            SettingsManager.MusicPlayerUiStyle.PODCAST ->
                                stringResource(R.string.pb_music_ui_podcast_desc)
                            SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY ->
                                stringResource(R.string.pb_music_ui_lyrics_only_desc)
                        },
                        options = listOf(
                            AppSegmentOption(
                                SettingsManager.MusicPlayerUiStyle.ALBUM,
                                stringResource(R.string.pb_enum_music_ui_album)
                            ),
                            AppSegmentOption(
                                SettingsManager.MusicPlayerUiStyle.PODCAST,
                                stringResource(R.string.pb_enum_music_ui_podcast)
                            ),
                            AppSegmentOption(
                                SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY,
                                stringResource(R.string.pb_enum_music_ui_lyrics_only)
                            ),
                        ),
                        selectedValue = musicPlayerUiStyle,
                        onSelectionChange = { style ->
                            settingsScope.launch {
                                SettingsManager.setMusicPlayerUiStyle(context, style)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.podcast_video_preview_enabled") {
                    val podcastVideoPreviewEnabled by remember(context) {
                        com.android.purebilibili.core.store.AudioLyricsSettingsStore
                            .observePodcastVideoPreviewEnabled(context)
                    }.collectAsStateWithLifecycle(initialValue = false)
                    val isPodcastStyle = musicPlayerUiStyle == SettingsManager.MusicPlayerUiStyle.PODCAST
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.PODCAST_VIDEO_PREVIEW),
                        title = settingItemTitle("playback.podcast_video_preview_enabled", context),
                        subtitle = if (isPodcastStyle) {
                            if (podcastVideoPreviewEnabled) {
                                stringResource(R.string.w9u_podcast_preview_on_full)
                            } else {
                                stringResource(R.string.w9u_podcast_preview_off_full)
                            }
                        } else {
                            stringResource(R.string.w9u_podcast_preview_requires_style)
                        },
                        checked = podcastVideoPreviewEnabled,
                        enabled = isPodcastStyle,
                        onCheckedChange = { enabled ->
                            settingsScope.launch {
                                com.android.purebilibili.core.store.AudioLyricsSettingsStore
                                    .setPodcastVideoPreviewEnabled(context, enabled)
                            }
                        },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.music_lyrics_ui_style") {
                    SettingsSingleChoicePreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.AUDIO_LYRICS),
                        title = settingItemTitle("playback.music_lyrics_ui_style", context),
                        subtitle = when (musicLyricsUiStyle) {
                            SettingsManager.MusicLyricsUiStyle.CLASSIC ->
                                stringResource(R.string.pb_music_lyrics_classic_desc)
                            SettingsManager.MusicLyricsUiStyle.IMMERSIVE ->
                                stringResource(R.string.pb_music_lyrics_immersive_desc)
                            SettingsManager.MusicLyricsUiStyle.ARC ->
                                stringResource(R.string.pb_music_lyrics_arc_desc)
                        },
                        options = listOf(
                            AppSegmentOption(
                                SettingsManager.MusicLyricsUiStyle.CLASSIC,
                                stringResource(R.string.pb_enum_lyrics_classic)
                            ),
                            AppSegmentOption(
                                SettingsManager.MusicLyricsUiStyle.IMMERSIVE,
                                stringResource(R.string.pb_enum_lyrics_immersive)
                            ),
                            AppSegmentOption(
                                SettingsManager.MusicLyricsUiStyle.ARC,
                                stringResource(R.string.pb_enum_lyrics_arc)
                            ),
                        ),
                        selectedValue = musicLyricsUiStyle,
                        onSelectionChange = { style ->
                            settingsScope.launch {
                                SettingsManager.setMusicLyricsUiStyle(context, style)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                    MusicLyricsStyleLivePreview(style = musicLyricsUiStyle)
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.music_theme_color_mode") {
                    val musicThemeColorMode by remember(context) {
                        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeThemeColorMode(context)
                    }.collectAsStateWithLifecycle(
                        initialValue = com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_COVER
                    )
                    val musicCustomHex by remember(context) {
                        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeCustomThemeColorHex(context)
                    }.collectAsStateWithLifecycle(
                        initialValue = com.android.purebilibili.core.store.AudioLyricsSettingsStore.DEFAULT_CUSTOM_THEME_COLOR_HEX
                    )
                    Column {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.AUDIO_SPECTRUM),
                            title = stringResource(R.string.pb_music_theme_color_title),
                            subtitle = when (musicThemeColorMode) {
                                com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_COVER ->
                                    stringResource(R.string.pb_music_theme_follow_cover)
                                com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_APP_THEME ->
                                    stringResource(R.string.pb_music_theme_follow_app)
                                com.android.purebilibili.core.store.MusicThemeColorMode.CUSTOM ->
                                    stringResource(R.string.pb_music_theme_custom_hex, musicCustomHex)
                                else -> stringResource(R.string.pb_music_theme_preset, localizedMusicThemeColorLabel(musicThemeColorMode))
                            },
                            options = com.android.purebilibili.core.store.MusicThemeColorMode.entries.map {
                                AppSegmentOption(it, localizedMusicThemeColorLabel(it))
                            },
                            selectedValue = musicThemeColorMode,
                            onSelectionChange = { mode ->
                                settingsScope.launch {
                                    com.android.purebilibili.core.store.AudioLyricsSettingsStore
                                        .setThemeColorMode(context, mode)
                                }
                            },
                            iconTint = AppContentColors.secondaryText(),
                        )
                        if (musicThemeColorMode == com.android.purebilibili.core.store.MusicThemeColorMode.CUSTOM) {
                            var hexInput by remember(musicCustomHex) { mutableStateOf(musicCustomHex) }
                            val previewArgb = com.android.purebilibili.core.store.AudioLyricsSettingsStore
                                .parseHexColorArgb(hexInput)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(Color(previewArgb ?: 0xFF2F7DFF))
                                )
                                com.android.purebilibili.core.ui.components.AppOutlinedTextField(
                                    value = hexInput,
                                    onValueChange = { hexInput = it.take(7) },
                                    label = { AppText(stringResource(R.string.pb_hex_color_label)) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                com.android.purebilibili.core.ui.components.AppButton(
                                    onClick = {
                                        settingsScope.launch {
                                            com.android.purebilibili.core.store.AudioLyricsSettingsStore
                                                .setCustomThemeColorHex(context, hexInput)
                                        }
                                    },
                                    enabled = previewArgb != null,
                                ) {
                                    AppText(stringResource(R.string.pb_apply))
                                }
                            }
                        }
                    }
                }
                if (musicLyricsUiStyle == SettingsManager.MusicLyricsUiStyle.ARC) {
                    val arcTiltIntensity by remember(context) {
                        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeArcTiltIntensity(context)
                    }.collectAsStateWithLifecycle(
                        initialValue = com.android.purebilibili.core.store.ArcLyricsTiltIntensity.STANDARD
                    )
                    val arcCurveDirection by remember(context) {
                        com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeArcCurveDirection(context)
                    }.collectAsStateWithLifecycle(
                        initialValue = com.android.purebilibili.core.store.ArcLyricsCurveDirection.LEFT
                    )
                    AppPreferenceDivider()
                    SettingsSingleChoicePreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.AUDIO_LYRICS_ARC_TILT),
                        title = stringResource(R.string.pb_arc_tilt_title),
                        subtitle = stringResource(R.string.pb_arc_tilt_subtitle),
                        options = com.android.purebilibili.core.store.ArcLyricsTiltIntensity.entries.map {
                            AppSegmentOption(it, localizedArcTiltLabel(it))
                        },
                        selectedValue = arcTiltIntensity,
                        onSelectionChange = { intensity ->
                            settingsScope.launch {
                                com.android.purebilibili.core.store.AudioLyricsSettingsStore.setArcTiltIntensity(
                                    context,
                                    intensity,
                                )
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                    AppPreferenceDivider()
                    SettingsSingleChoicePreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.AUDIO_LYRICS_ARC_DIRECTION),
                        title = stringResource(R.string.pb_arc_offset_title),
                        subtitle = stringResource(R.string.pb_arc_offset_subtitle),
                        options = com.android.purebilibili.core.store.ArcLyricsCurveDirection.entries.map {
                            AppSegmentOption(it, localizedArcCurveLabel(it))
                        },
                        selectedValue = arcCurveDirection,
                        onSelectionChange = { direction ->
                            settingsScope.launch {
                                com.android.purebilibili.core.store.AudioLyricsSettingsStore.setArcCurveDirection(
                                    context,
                                    direction,
                                )
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
            }

            miniPlayerPreferenceGroup(PlaybackMiniPlayerGroup.BLUETOOTH_AUDIO) {
                val bluetoothMonoAudioEnabled by remember(context) {
                    com.android.purebilibili.core.store.player.PiliPlayerMenuStore.monoAudioEnabled(context)
                }.collectAsStateWithLifecycle(initialValue = false)
                val bluetoothSafeGainEnabled by remember(context) {
                    com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothSafeGainEnabled(context)
                }.collectAsStateWithLifecycle(initialValue = true)
                val bluetoothDisconnectRewindEnabled by remember(context) {
                    com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothDisconnectRewindEnabled(context)
                }.collectAsStateWithLifecycle(initialValue = true)
                val bluetoothHeadphoneHiResPolicyEnabled by remember(context) {
                    com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothHeadphoneHiResPolicyEnabled(context)
                }.collectAsStateWithLifecycle(initialValue = false)
                val bluetoothMediaButtonBehavior by remember(context) {
                    com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothMediaButtonBehavior(context)
                }.collectAsStateWithLifecycle(
                    initialValue = com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.QUEUE_TRACK
                )
                SettingsItemAnchor("playback.bluetooth_mono_audio_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.BLUETOOTH_MONO_AUDIO),
                        title = playbackSettingTitle("playback.bluetooth_mono_audio_enabled", context),
                        subtitle = stringResource(R.string.pb_mono_subtitle),
                        checked = bluetoothMonoAudioEnabled,
                        onCheckedChange = { enabled ->
                            settingsScope.launch {
                                com.android.purebilibili.core.store.player.PiliPlayerMenuStore
                                    .setMonoAudioEnabled(context, enabled)
                            }
                        },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.bluetooth_safe_gain_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.BLUETOOTH_SAFE_GAIN),
                        title = playbackSettingTitle("playback.bluetooth_safe_gain_enabled", context),
                        subtitle = stringResource(R.string.pb_safe_gain_subtitle),
                        checked = bluetoothSafeGainEnabled,
                        onCheckedChange = { enabled ->
                            settingsScope.launch {
                                com.android.purebilibili.core.store.player.PiliPlayerMenuStore
                                    .setBluetoothSafeGainEnabled(context, enabled)
                            }
                        },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.bluetooth_disconnect_rewind_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.BLUETOOTH_DISCONNECT_REWIND),
                        title = playbackSettingTitle("playback.bluetooth_disconnect_rewind_enabled", context),
                        subtitle = stringResource(R.string.pb_disconnect_rewind_subtitle),
                        checked = bluetoothDisconnectRewindEnabled,
                        onCheckedChange = { enabled ->
                            settingsScope.launch {
                                com.android.purebilibili.core.store.player.PiliPlayerMenuStore
                                    .setBluetoothDisconnectRewindEnabled(context, enabled)
                            }
                        },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.bluetooth_headphone_hires_policy_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.BLUETOOTH_HEADPHONE_HIRES),
                        title = playbackSettingTitle("playback.bluetooth_headphone_hires_policy_enabled", context),
                        subtitle = stringResource(R.string.pb_headphone_hires_subtitle),
                        checked = bluetoothHeadphoneHiResPolicyEnabled,
                        onCheckedChange = { enabled ->
                            settingsScope.launch {
                                com.android.purebilibili.core.store.player.PiliPlayerMenuStore
                                    .setBluetoothHeadphoneHiResPolicyEnabled(context, enabled)
                            }
                        },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.bluetooth_media_button_behavior") {
                    SettingsSingleChoicePreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.BLUETOOTH_MEDIA_BUTTON),
                        title = playbackSettingTitle("playback.bluetooth_media_button_behavior", context),
                        subtitle = localizedMediaButtonBehaviorDescription(bluetoothMediaButtonBehavior),
                        options = listOf(
                            AppSegmentOption(
                                com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.QUEUE_TRACK,
                                stringResource(R.string.pb_media_btn_short_queue),
                            ),
                            AppSegmentOption(
                                com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.SMART_VIDEO_SEEK,
                                stringResource(R.string.pb_media_btn_short_smart),
                            ),
                            AppSegmentOption(
                                com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.SEEK_15S,
                                stringResource(R.string.pb_media_btn_short_seek15),
                            ),
                        ),
                        selectedValue = bluetoothMediaButtonBehavior,
                        onSelectionChange = { behavior ->
                            settingsScope.launch {
                                com.android.purebilibili.core.store.player.PiliPlayerMenuStore
                                    .setBluetoothMediaButtonBehavior(context, behavior)
                            }
                        },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
            }

            miniPlayerPreferenceGroup(PlaybackMiniPlayerGroup.PICTURE_IN_PICTURE) {
                val pipNoDanmakuEnabled = playerConfiguration.pipNoDanmakuEnabled
                val audioModeAutoPipToggleEnabled =
                    SettingsManager.shouldEnableAudioModeAutoPipToggle(miniPlayerMode) &&
                        backgroundPlaybackEnabled
                val pipDanmakuToggleEnabled =
                    SettingsManager.shouldEnablePipNoDanmakuToggle(miniPlayerMode) &&
                        backgroundPlaybackEnabled

                if (modeControlsEnabled && miniPlayerMode.supportsSystemPip && pipPermissionGranted == false) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPipPermissionDialog = true }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(
                            rememberSettingsVector(R.drawable.ph_warning_24, R.drawable.ms_warning_24),
                            contentDescription = null,
                            tint = warningTint,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))
                        Column(modifier = Modifier.weight(1f)) {
                            AppText(
                                stringResource(R.string.pb_pip_perm_not_granted),
                                style = MaterialTheme.typography.bodyMedium,
                                color = warningTint
                            )
                            AppText(
                                stringResource(R.string.pb_pip_perm_tap_to_open),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText()
                            )
                        }
                        AppIcon(
                            rememberSettingsVector(R.drawable.ph_caret_right_24, R.drawable.ms_keyboard_arrow_right_24),
                            contentDescription = null,
                            tint = AppContentColors.secondaryText().copy(alpha = 0.5f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    AppPreferenceDivider()
                }
                SettingsItemAnchor("playback.pip_no_danmaku_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.PIP_DANMAKU),
                        title = playbackSettingTitle("playback.pip_no_danmaku_enabled", context),
                        subtitle = if (!backgroundPlaybackEnabled) {
                            stringResource(R.string.pb_require_bg_play)
                        } else if (miniPlayerMode.supportsSystemPip) {
                            stringResource(if (pipNoDanmakuEnabled) R.string.pb_pip_no_danmaku_on else R.string.pb_pip_no_danmaku_off)
                        } else {
                            stringResource(R.string.pb_pip_mode_required)
                        },
                        checked = pipNoDanmakuEnabled,
                        enabled = pipDanmakuToggleEnabled,
                        onCheckedChange = {
                            if (!pipDanmakuToggleEnabled) {
                                return@AppSwitchPreference
                            }
                            settingsScope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setPipNoDanmakuEnabled(context, it)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
                AppPreferenceDivider()
                SettingsItemAnchor("playback.audio_mode_auto_pip_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.AUDIO_MODE_PIP),
                        title = playbackSettingTitle("playback.audio_mode_auto_pip_enabled", context),
                        subtitle = if (!backgroundPlaybackEnabled) {
                            stringResource(R.string.pb_require_bg_play)
                        } else if (audioModeAutoPipToggleEnabled) {
                            if (audioModeAutoPipEnabled) {
                                stringResource(R.string.pb_audio_auto_pip_on)
                            } else {
                                stringResource(R.string.pb_audio_auto_pip_off)
                            }
                        } else {
                            stringResource(R.string.pb_audio_auto_pip_requires_pip)
                        },
                        checked = audioModeAutoPipEnabled,
                        enabled = audioModeAutoPipToggleEnabled,
                        onCheckedChange = {
                            if (!audioModeAutoPipToggleEnabled) {
                                return@AppSwitchPreference
                            }
                            settingsScope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setAudioModeAutoPipEnabled(context, it)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
            }

            //  手势设置
            }
            if (detail == SettingsDetail.Background && com.android.purebilibili.feature.nearby.NEARBY_HANDOFF_ENABLED) {
                item(key = "playback_nearby_handoff_title") {
                    Box(modifier = Modifier.entrance()) {
                        AppPreferenceSectionTitle(stringResource(R.string.pb_section_cross_device))
                    }
                }
                item(key = "playback_nearby_handoff") {
                    Box(modifier = Modifier.entrance()) {
                        val nearbyHandoff = com.android.purebilibili.feature.nearby.LocalNearbyHandoff.current
                        val copy = com.android.purebilibili.feature.settings.settingsDestinationCopy(
                            com.android.purebilibili.feature.settings.SettingsSearchTarget.NEARBY_HANDOFF
                        )
                        AppPreferenceGroup {
                            SettingsItemAnchor("playback.nearby_handoff") {
                                com.android.purebilibili.core.ui.components.AppPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.NEARBY_HANDOFF),
                                    title = copy.title,
                                    subtitle = copy.summary,
                                    onClick = { nearbyHandoff?.openDeviceManager?.invoke() },
                                )
                            }
                        }
                    }
                }
            }

            if (fullscreenBrightness != null) {
                item(key = SettingsSearchFocusIds.PLAYBACK_FULLSCREEN + "_title") {
                    AppPreferenceSectionTitle(stringResource(R.string.pb_section_fullscreen_gestures))
                }
                playbackFullscreenGestureSettings(
                    context = context,
                    viewModel = viewModel,
                    scope = settingsScope,
                    brightness = fullscreenBrightness,
                )
            }
            if (detail == SettingsDetail.Comments || page == PlaybackSettingsPage.COMMENTS) {
                item(key = SettingsSearchFocusIds.PLAYBACK_COMMENTS + "_title") {
                    AppPreferenceSectionTitle(stringResource(R.string.pb_section_interaction_comments))
                }
                item(key = SettingsSearchFocusIds.PLAYBACK_COMMENTS) {
                    PlaybackInteractionSettingsSection(
                        context = context,
                        state = state,
                        viewModel = viewModel,
                        playbackControls = false,
                    )
                }
            }
            if (detail == SettingsDetail.Decoder || page == PlaybackSettingsPage.DECODER) {
            item(key = SettingsSearchFocusIds.PLAYBACK_DECODER + "_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(stringResource(R.string.pb_section_decoder))
                }
            }
            item(key = SettingsSearchFocusIds.PLAYBACK_DECODER) {
                Box(modifier = Modifier.entrance()) {
                    val scope = rememberCoroutineScope()
                    val codecOptions = listOf(
                        AppSegmentOption("avc1", "AVC"),
                        AppSegmentOption("hev1", "HEVC"),
                        AppSegmentOption("av01", "AV1")
                    )
                    fun codecDescription(codec: String): String = when (codec) {
                        "avc1" -> context.getString(R.string.pb_codec_avc_desc)
                        "hev1" -> context.getString(R.string.pb_codec_hevc_desc)
                        "av01" -> context.getString(R.string.pb_codec_av1_desc)
                        else -> context.getString(R.string.pb_codec_unknown)
                    }
                    AppPreferenceGroup {
                                SettingsItemAnchor("playback.hw_decode") {
                                    AppSwitchPreference(
                                icon = rememberSettingsSemanticIcon(SettingsIconRole.HARDWARE_DECODER),
                                title = playbackSettingTitle("playback.hw_decode", context),
                                subtitle = stringResource(R.string.pb_hw_decode_subtitle),
                                checked = state.hwDecode,
                                onCheckedChange = {
                                    viewModel.toggleHwDecode(it)
                                    //  [埋点] 设置变更追踪
                                    com.android.purebilibili.core.util.AnalyticsHelper.logSettingChange("hw_decode", it.toString())
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                                }
                        AppPreferenceDivider()
SettingsItemAnchor("playback.video_codec_preference") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.VIDEO_CODEC),
                            title = settingItemTitle("playback.video_codec_preference", context),
                            subtitle = codecDescription(videoCodecPreference),
                            options = codecOptions,
                            selectedValue = videoCodecPreference,
                            onSelectionChange = { codec ->
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager
                                        .setVideoCodec(context, codec)
                                }
                            }
                        )
}
                        AppPreferenceDivider()
SettingsItemAnchor("playback.video_second_codec_preference") {
                        SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.FALLBACK_VIDEO_CODEC),
                            title = settingItemTitle("playback.video_second_codec_preference", context),
                            subtitle = codecDescription(videoSecondCodecPreference),
                            options = codecOptions,
                            selectedValue = videoSecondCodecPreference,
                            onSelectionChange = { codec ->
                                scope.launch {
                                    com.android.purebilibili.core.store.SettingsManager
                                        .setVideoSecondCodec(context, codec)
                                }
                            }
                        )
}
                    }
                }
            }

            }

            if (detail == SettingsDetail.Diagnostics || page == PlaybackSettingsPage.DIAGNOSTICS) {
            item(key = SettingsSearchFocusIds.PLAYBACK_DEBUG + "_title") {
                Box(modifier = Modifier.entrance()) {
                    AppPreferenceSectionTitle(stringResource(R.string.pb_section_diagnostics))
                }
            }
            item(key = SettingsSearchFocusIds.PLAYBACK_DEBUG) {
                Box(modifier = Modifier.entrance()) {
                    val scope = rememberCoroutineScope()
                    PlaybackDiagnosticsSection()
                }
            }

            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
}
}
}

@Composable
private fun PlaybackInteractionSettingsSection(
    context: Context,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    playbackControls: Boolean,
) {
    if (playbackControls) {
        PlaybackControlsInteractionSettingsSection(
            context = context,
            state = state,
            viewModel = viewModel,
        )
    } else {
        PlaybackCommentsInteractionSettingsSection(
            context = context,
            state = state,
            viewModel = viewModel,
        )
    }
}

@Composable
private fun PlaybackControlsInteractionSettingsSection(
    context: Context,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    val playerConfiguration = rememberSettingsPlayerConfiguration()
    val scope = rememberCoroutineScope()
    val autoPlayEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getAutoPlay(context) }.collectAsStateWithLifecycle(initialValue = true)
    val showDetailRelatedVideos by remember(context) { SettingsManager.getShowDetailRelatedVideos(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val endScreenNextPromptMode by remember(context) {
        SettingsManager.getEndScreenNextPromptMode(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.EndScreenNextPromptMode.BOTTOM_RIGHT_COUNTDOWN
    )
    val completionKeepsakePromptEnabled by remember(context) {
        SettingsManager.getCompletionKeepsakePromptEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val externalPlaylistAutoContinueEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getExternalPlaylistAutoContinue(context) }.collectAsStateWithLifecycle(initialValue = true)
    val spaceCollectionContinueToUploadsEnabled by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getSpaceCollectionContinueToUploads(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val resumePlaybackPromptEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getResumePlaybackPromptEnabled(context) }.collectAsStateWithLifecycle(initialValue = true)
    val spacePlayedVideoLocatePromptEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getSpacePlayedVideoLocatePromptEnabled(context) }.collectAsStateWithLifecycle(initialValue = true)
    val playbackCompletionBehavior by remember(context) { com.android.purebilibili.core.store.SettingsManager.getPlaybackCompletionBehavior(context) }
        .collectAsStateWithLifecycle(initialValue = PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC)
    val subtitleFeatureEnabled = isSubtitleFeatureEnabledForUser()
    val subtitleAutoPreference = playerConfiguration.subtitleAutoPreference
    var showSubtitleAppearance by remember { mutableStateOf(false) }
    val subtitleAppearance by remember(context) {
        com.android.purebilibili.feature.video.subtitle.SubtitleToolsStore.appearance(context)
    }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.feature.video.ui.components.PlayerSubtitleAppearance())
    if (showSubtitleAppearance) {
        com.android.purebilibili.feature.video.ui.components.PlayerSubtitleSettingsPanel(
            appearance = subtitleAppearance,
            onAppearanceChange = { value -> scope.launch {
                com.android.purebilibili.feature.video.subtitle.SubtitleToolsStore.setAppearance(context, value)
            } },
            onDismiss = { showSubtitleAppearance = false },
        )
    }
    val subtitlePreferenceDescription = when (subtitleAutoPreference) {
        SubtitleAutoPreference.OFF -> stringResource(R.string.pb_sub_auto_off_desc)
        SubtitleAutoPreference.ON -> stringResource(R.string.pb_sub_auto_on_desc)
        SubtitleAutoPreference.WITHOUT_AI -> stringResource(R.string.pb_sub_auto_without_ai_desc)
        SubtitleAutoPreference.AUTO -> stringResource(R.string.pb_sub_auto_auto_desc)
        SubtitleAutoPreference.CHINESE_ONLY -> stringResource(R.string.pb_sub_auto_zh_desc)
    }

    AppPreferenceGroup {
        // --- Click to Play ---
        val clickToPlayEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getClickToPlay(context) }.collectAsStateWithLifecycle(initialValue = true)
        SettingsItemAnchor("playback.click_to_play_enabled") {
            AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.AUTO_PLAY_ON_OPEN),
                title = playbackSettingTitle("playback.click_to_play_enabled", context),
                subtitle = if (clickToPlayEnabled) {
                    stringResource(R.string.pb_click_play_on)


        } else {
                    stringResource(R.string.pb_click_play_off)
                },
                checked = clickToPlayEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setClickToPlay(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.resume_playback_prompt_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.RESUME_PLAYBACK_PROMPT),
                title = playbackSettingTitle("playback.resume_playback_prompt_enabled", context),
                subtitle = if (resumePlaybackPromptEnabled) {
                    stringResource(R.string.pb_resume_prompt_on)
                } else {
                    stringResource(R.string.pb_resume_prompt_off)
                },
                checked = resumePlaybackPromptEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setResumePlaybackPromptEnabled(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
        val showContinuePartNotice by remember(context) {
            com.android.purebilibili.core.store.SettingsManager
                .getShowContinuePartNotice(context)
        }.collectAsStateWithLifecycle(
            initialValue = remember(context) {
                com.android.purebilibili.core.store.SettingsManager
                    .getShowContinuePartNoticeSync(context)
            }
        )
        SettingsItemAnchor("playback.show_continue_part_notice") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.CONTINUE_PART_NOTICE),
                title = playbackSettingTitle("playback.show_continue_part_notice", context),
                subtitle = if (showContinuePartNotice) {
                    stringResource(R.string.pb_continue_part_on)
                } else {
                    stringResource(R.string.pb_continue_part_off)
                },
                checked = showContinuePartNotice,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setShowContinuePartNotice(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.space_played_video_locate_prompt_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.SPACE_PLAYED_VIDEO_LOCATE),
                title = playbackSettingTitle("playback.space_played_video_locate_prompt_enabled", context),
                subtitle = stringResource(R.string.pb_space_locate_subtitle),
                checked = spacePlayedVideoLocatePromptEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setSpacePlayedVideoLocatePromptEnabled(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.show_detail_related_videos") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.RECOMMEND_RETENTION),
                title = playbackSettingTitle("playback.show_detail_related_videos", context),
                subtitle = if (showDetailRelatedVideos) {
                    stringResource(R.string.pb_related_videos_on)
                } else {
                    stringResource(R.string.pb_related_videos_off)
                },
                checked = showDetailRelatedVideos,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setShowDetailRelatedVideos(context, enabled) }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.next_watch_hint_enabled") {
            val endScreenPromptOptions = listOf(
                AppSegmentOption(
                    com.android.purebilibili.core.store.EndScreenNextPromptMode.OFF,
                    stringResource(R.string.pb_enum_end_hint_off),
                ),
                AppSegmentOption(
                    com.android.purebilibili.core.store.EndScreenNextPromptMode.TOP_RIGHT_HINT,
                    stringResource(R.string.pb_enum_end_hint_top),
                ),
                AppSegmentOption(
                    com.android.purebilibili.core.store.EndScreenNextPromptMode.BOTTOM_RIGHT_COUNTDOWN,
                    stringResource(R.string.pb_enum_end_hint_bottom),
                ),
            )
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.NEXT_VIDEO_HINT),
                title = playbackSettingTitle("playback.next_watch_hint_enabled", context),
                subtitle = when (endScreenNextPromptMode) {
                    com.android.purebilibili.core.store.EndScreenNextPromptMode.OFF ->
                        stringResource(R.string.pb_end_hint_off)
                    com.android.purebilibili.core.store.EndScreenNextPromptMode.TOP_RIGHT_HINT ->
                        stringResource(R.string.pb_end_hint_top)
                    com.android.purebilibili.core.store.EndScreenNextPromptMode.BOTTOM_RIGHT_COUNTDOWN ->
                        stringResource(R.string.pb_end_hint_bottom)
                },
                options = endScreenPromptOptions,
                selectedValue = endScreenNextPromptMode,
                onSelectionChange = { mode ->
                    scope.launch { SettingsManager.setEndScreenNextPromptMode(context, mode) }
                },
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.completion_keepsake_prompt_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.COMPLETION_KEEPSAKE_PROMPT),
                title = playbackSettingTitle("playback.completion_keepsake_prompt_enabled", context),
                subtitle = if (completionKeepsakePromptEnabled) {
                    stringResource(R.string.pb_keepsake_on)
                } else {
                    stringResource(R.string.pb_keepsake_off)
                },
                checked = completionKeepsakePromptEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setCompletionKeepsakePromptEnabled(context, enabled) }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        val autoContinueControlsEnabled =
            playbackCompletionBehavior == PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC
        SettingsItemAnchor("playback.playback_completion_behavior") {
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYBACK_COMPLETION),
                title = settingItemTitle("playback.playback_completion_behavior", context),
                subtitle = stringResource(R.string.pb_completion_subtitle),
                options = playbackOrderOptions(),
                selectedValue = playbackCompletionBehavior,
                onSelectionChange = { behavior ->
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setPlaybackCompletionBehavior(context, behavior)
                    }
                }
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.auto_play_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.AUTO_PLAY_NEXT),
                title = playbackSettingTitle("playback.auto_play_enabled", context),
                subtitle = if (autoContinueControlsEnabled) {
                    stringResource(R.string.pb_autoplay_on)
                } else {
                    stringResource(R.string.pb_require_completion_auto)
                },
                checked = autoPlayEnabled,
                enabled = autoContinueControlsEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setAutoPlay(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.external_playlist_auto_continue_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYLIST_AUTO_CONTINUE),
                title = playbackSettingTitle("playback.external_playlist_auto_continue_enabled", context),
                subtitle = if (autoContinueControlsEnabled) {
                    stringResource(R.string.pb_playlist_continue_on)
                } else {
                    stringResource(R.string.pb_require_completion_auto)
                },
                checked = externalPlaylistAutoContinueEnabled,
                enabled = autoContinueControlsEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setExternalPlaylistAutoContinue(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.space_collection_continue_to_uploads_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.SPACE_COLLECTION_CONTINUE_TO_UPLOADS),
                title = playbackSettingTitle("playback.space_collection_continue_to_uploads_enabled", context),
                subtitle = if (spaceCollectionContinueToUploadsEnabled) {
                    stringResource(R.string.pb_collection_uploads_on)
                } else {
                    stringResource(R.string.pb_collection_uploads_off)
                },
                checked = spaceCollectionContinueToUploadsEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setSpaceCollectionContinueToUploads(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        if (subtitleFeatureEnabled) {
            AppPreferenceDivider()
            SettingsItemAnchor("playback.subtitle_appearance") {
                com.android.purebilibili.core.ui.components.AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.SUBTITLE),
                    title = settingItemTitle("playback.subtitle_appearance", context),
                    subtitle = stringResource(R.string.pb_subtitle_style_subtitle),
                    onClick = { showSubtitleAppearance = true },
                )
            }
            AppPreferenceDivider()
SettingsItemAnchor("playback.subtitle_auto_preference") {
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.SUBTITLE_TRACK),
                title = settingItemTitle("playback.subtitle_auto_preference", context),
                subtitle = subtitlePreferenceDescription,
                options = listOf(
                    AppSegmentOption(SubtitleAutoPreference.OFF, stringResource(R.string.pb_sub_opt_off)),
                    AppSegmentOption(SubtitleAutoPreference.ON, stringResource(R.string.pb_sub_opt_on)),
                    AppSegmentOption(SubtitleAutoPreference.WITHOUT_AI, stringResource(R.string.pb_sub_opt_without_ai)),
                    AppSegmentOption(SubtitleAutoPreference.AUTO, stringResource(R.string.pb_sub_opt_auto)),
                    AppSegmentOption(SubtitleAutoPreference.CHINESE_ONLY, stringResource(R.string.pb_sub_opt_zh))
                ),
                selectedValue = subtitleAutoPreference,
                onSelectionChange = { preference ->
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setSubtitleAutoPreference(context, preference)
                    }
                }
            )
}
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.auto_skip_op_ed") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.AUTO_SKIP_OP_ED),
                title = playbackSettingTitle("playback.auto_skip_op_ed", context),
                subtitle = if (state.autoSkipOpEd) {
                    stringResource(R.string.pb_auto_skip_on)
                } else {
                    stringResource(R.string.pb_auto_skip_off)
                },
                checked = state.autoSkipOpEd,
                onCheckedChange = {
                    viewModel.toggleAutoSkipOpEd(it)
                    com.android.purebilibili.core.util.AnalyticsHelper.logSettingChange(
                        "auto_skip_op_ed",
                        it.toString()
                    )
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
    }
}

@Composable
private fun PlaybackCommentsInteractionSettingsSection(
    context: Context,
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    val playerConfiguration = rememberSettingsPlayerConfiguration()
    val scope = rememberCoroutineScope()
    val danmakuTapInteractionEnabled by remember(context) { SettingsManager.getDanmakuTapInteractionEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val hideInteractiveCommandDanmaku by remember(context) { com.android.purebilibili.core.store.SettingsManager.getDanmakuHideInteractiveCommands(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val videoAiSummaryEntryEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getVideoAiSummaryEntryEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val videoDetailBgmVisible by remember(context) { com.android.purebilibili.core.store.SettingsManager.getVideoDetailBgmVisible(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val videoNoteEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getVideoNoteEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val videoNoteDefaultCollapsed by remember(context) { com.android.purebilibili.core.store.SettingsManager.getVideoNoteDefaultCollapsed(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val videoInfoDefaultExpanded by remember(context) { com.android.purebilibili.core.store.SettingsManager.getVideoInfoDefaultExpanded(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val videoArgueMsgShown by remember(context) { com.android.purebilibili.core.store.SettingsManager.getVideoArgueMsgShown(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val showVideoDetailCommentCount by remember(context) { SettingsManager.getShowVideoDetailCommentCount(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val commentFraudDetectionEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getCommentFraudDetectionEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val commentAvatarPushEnabled by remember(context) { SettingsManager.getCommentAvatarPushEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val subReplyPreviewLikesEnabled by remember(context) { SettingsManager.getSubReplyPreviewLikesEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val commentMemberDecorationsEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getCommentMemberDecorationsEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val commentHideSearchKeywords by remember(context) { SettingsManager.getCommentHideSearchKeywords(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val commentPictureBadgeEnabled by remember(context) { SettingsManager.getCommentPictureBadgeEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val commentIpLocationEnabled by remember(context) { SettingsManager.getCommentIpLocationEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val commentSexEnabled by remember(context) { SettingsManager.getCommentSexEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val detailedCommentTimeEnabled by remember(context) { SettingsManager.getDetailedCommentTimeEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val subReplyThreadedEnabled by remember(context) { SettingsManager.getSubReplyThreadedEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val subReplyLoadedCountEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getSubReplyLoadedCountEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val imagePreviewLongPressSaveEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getImagePreviewLongPressSaveEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val imagePreview3dPageEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getImagePreview3dPageEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val commentCollapsedReplyPreviewLimit by remember(context) { com.android.purebilibili.core.store.SettingsManager.getCommentCollapsedReplyPreviewLimit(context) }
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.SettingsManager
                .DEFAULT_COMMENT_COLLAPSED_REPLY_PREVIEW_LIMIT
        )

    AppPreferenceGroup {
        SettingsItemAnchor("playback.danmaku_tap_interaction_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.DANMAKU_TAP),
                title = playbackSettingTitle("playback.danmaku_tap_interaction_enabled", context),
                subtitle = stringResource(R.string.pb_danmaku_tap_subtitle),
                checked = danmakuTapInteractionEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setDanmakuTapInteractionEnabled(context, enabled) }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.hide_interactive_command_danmaku") {
    AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.INTERACTIVE_COMMANDS),
                title = playbackSettingTitle("playback.hide_interactive_command_danmaku", context),
                subtitle = if (hideInteractiveCommandDanmaku) {
                    stringResource(R.string.pb_hide_interactive_on)
                } else {
                    stringResource(R.string.pb_hide_interactive_off)
                },
                checked = hideInteractiveCommandDanmaku,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setDanmakuHideInteractiveCommands(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
}
        AppPreferenceDivider()
        SettingsItemAnchor("playback.video_info_default_expanded") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.VIDEO_DESCRIPTION),
                title = playbackSettingTitle("playback.video_info_default_expanded", context),
                subtitle = if (videoInfoDefaultExpanded) {
                    stringResource(R.string.pb_info_expanded_on)
                } else {
                    stringResource(R.string.pb_info_expanded_off)
                },
                checked = videoInfoDefaultExpanded,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setVideoInfoDefaultExpanded(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.video_argue_msg_shown") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.VIDEO_CONTENT_NOTICE),
                title = playbackSettingTitle("playback.video_argue_msg_shown", context),
                subtitle = if (videoArgueMsgShown) {
                    stringResource(R.string.pb_argue_msg_on)
                } else {
                    stringResource(R.string.pb_argue_msg_off)
                },
                checked = videoArgueMsgShown,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setVideoArgueMsgShown(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()

        SettingsItemAnchor("playback.comment_ip_location_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_IP_LOCATION),
                title = playbackSettingTitle("playback.comment_ip_location_enabled", context),
                subtitle = stringResource(R.string.pb_ip_location_subtitle),
                checked = commentIpLocationEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        SettingsManager.setCommentIpLocationEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.comment_sex_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_GENDER),
                title = playbackSettingTitle("playback.comment_sex_enabled", context),
                subtitle = if (commentSexEnabled) {
                    stringResource(R.string.pb_sex_on)
                } else {
                    stringResource(R.string.pb_sex_off)
                },
                checked = commentSexEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        SettingsManager.setCommentSexEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.detailed_comment_time_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_EXACT_TIME),
                title = playbackSettingTitle("playback.detailed_comment_time_enabled", context),
                subtitle = stringResource(R.string.pb_comment_time_subtitle),
                checked = detailedCommentTimeEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        SettingsManager.setDetailedCommentTimeEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.show_video_detail_comment_count") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.INTERACTION_COMMENT),
                title = playbackSettingTitle("playback.show_video_detail_comment_count", context),
                subtitle = if (showVideoDetailCommentCount) {
                    stringResource(R.string.pb_comment_count_on)
                } else {
                    stringResource(R.string.pb_comment_count_off)
                },
                checked = showVideoDetailCommentCount,
                onCheckedChange = { enabled ->
                    scope.launch {
                        SettingsManager.setShowVideoDetailCommentCount(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        val videoTagSizePreset by remember(context) { com.android.purebilibili.core.store.SettingsManager.getVideoTagSizePreset(context) }
            .collectAsStateWithLifecycle(
                initialValue = com.android.purebilibili.core.ui.components.AppTagChipSize.STANDARD
            )
SettingsItemAnchor("playback.video_tag_size_preset") {
        SettingsSingleChoicePreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.VIDEO_TAG_SIZE),
            title = settingItemTitle("playback.video_tag_size_preset", context),
            subtitle = stringResource(R.string.pb_tag_size_subtitle),
            options = localizeVideoTagSizeOptions(resolveVideoTagSizeSegmentOptions()),
            selectedValue = videoTagSizePreset,
            onSelectionChange = { size ->
                scope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setVideoTagSizePreset(context, size)
                }
            }
        )
}
        AppPreferenceDivider()
        SettingsItemAnchor("playback.video_detail_bgm_visible") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.VIDEO_DETAIL_BGM),
                title = playbackSettingTitle("playback.video_detail_bgm_visible", context),
                subtitle = if (videoDetailBgmVisible) {
                    stringResource(R.string.pb_bgm_on)
                } else {
                    stringResource(R.string.pb_bgm_off)
                },
                checked = videoDetailBgmVisible,
                onCheckedChange = { visible ->
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setVideoDetailBgmVisible(context, visible)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.video_ai_summary_entry_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.AI_SUMMARY),
                title = playbackSettingTitle("playback.video_ai_summary_entry_enabled", context),
                subtitle = if (videoAiSummaryEntryEnabled) {
                    stringResource(R.string.pb_ai_summary_on)
                } else {
                    stringResource(R.string.pb_ai_summary_off)
                },
                checked = videoAiSummaryEntryEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setVideoAiSummaryEntryEnabled(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.video_note_enabled") {
            SettingsItemAnchor("playback.video_note_default_collapsed") {
                val noteDisplayMode = resolveVideoNoteDisplayMode(
                    noteEnabled = videoNoteEnabled,
                    defaultCollapsed = videoNoteDefaultCollapsed,
                )
                val noteOptions = remember {
                    VideoNoteDisplayMode.entries.map { mode ->
                        AppSegmentOption(mode, mode.label, description = mode.description)
                    }
                }
                SettingsSingleChoicePreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.VIDEO_NOTE),
                    title = playbackSettingTitle("playback.video_note_enabled", context),
                    subtitle = noteDisplayMode.description,
                    options = noteOptions,
                    selectedValue = noteDisplayMode,
                    onSelectionChange = { mode ->
                        scope.launch {
                            applyVideoNoteDisplayMode(context, mode)
                        }
                    },
                )
            }
        }

        AppPreferenceDivider()
        SettingsItemAnchor("playback.double_tap_like") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.LIKE_INTERACTION),
                title = playbackSettingTitle("playback.double_tap_like", context),
                subtitle = stringResource(R.string.pb_double_tap_like_subtitle),
                checked = playerConfiguration.doubleTapLikeEnabled,
                onCheckedChange = {
                    viewModel.toggleDoubleTapLike(it)
                    //  [埋点] 设置变更追踪
                    com.android.purebilibili.core.util.AnalyticsHelper.logSettingChange("double_tap_like", it.toString())
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        val likeFeedbackBannerEnabled by remember(context) {
            com.android.purebilibili.core.store.SettingsManager
                .getLikeFeedbackBannerEnabled(context)
        }.collectAsStateWithLifecycle(initialValue = false)
        SettingsItemAnchor("playback.like_feedback_banner_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.LONG_PRESS_SPEED_LOCK_FEEDBACK),
                title = playbackSettingTitle("playback.like_feedback_banner_enabled", context),
                subtitle = "点赞或取消点赞后在屏幕底部弹出提示横条",
                checked = likeFeedbackBannerEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setLikeFeedbackBannerEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        val favoriteQuickSaveDefaultFolder by remember(context) {
            com.android.purebilibili.core.store.FavoriteInteractionSettingsStore
                .getQuickSaveDefaultFolder(context)
        }.collectAsStateWithLifecycle(initialValue = false)
        SettingsItemAnchor("playback.favorite_quick_save_default_folder") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.FAVORITE_TAP_MODE),
                title = playbackSettingTitle("playback.favorite_quick_save_default_folder", context),
                subtitle = if (favoriteQuickSaveDefaultFolder) {
                    stringResource(R.string.pb_quick_save_on)
                } else {
                    stringResource(R.string.pb_quick_save_off)
                },
                checked = favoriteQuickSaveDefaultFolder,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.FavoriteInteractionSettingsStore
                            .setQuickSaveDefaultFolder(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()

SettingsItemAnchor("playback.comment_collapsed_reply_preview_limit") {
        SettingsSingleChoicePreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_REPLY_PREVIEW),
            title = settingItemTitle("playback.comment_collapsed_reply_preview_limit", context),
            subtitle = stringResource(R.string.pb_reply_limit_subtitle),
            options = listOf(
                AppSegmentOption(3, stringResource(R.string.pb_reply_limit_count, 3)),
                AppSegmentOption(5, stringResource(R.string.pb_reply_limit_count, 5)),
                AppSegmentOption(8, stringResource(R.string.pb_reply_limit_count, 8)),
                AppSegmentOption(10, stringResource(R.string.pb_reply_limit_count, 10))
            ),
            selectedValue = commentCollapsedReplyPreviewLimit,
            onSelectionChange = { limit ->
                scope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setCommentCollapsedReplyPreviewLimit(context, limit)
                }
            }
        )
}
        AppPreferenceDivider()
        SettingsItemAnchor(COMMENT_BLOCK_SETTING_ID) {
            CommentBlockPreference()
        }
        AppPreferenceDivider()
        SettingsItemAnchor(AI_REPLY_FILTER_SETTING_ID) {
            AiReplyFilterPreference()
        }
        AppPreferenceDivider()
        SettingsItemAnchor(SUB_REPLY_STYLE_SETTING_ID) {
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.SUB_REPLY_THREADED),
                title = stringResource(R.string.sub_reply_style_title),
                subtitle = stringResource(R.string.sub_reply_style_summary),
                options = listOf(
                    AppSegmentOption(true, stringResource(R.string.sub_reply_style_tree)),
                    AppSegmentOption(false, stringResource(R.string.sub_reply_style_classic)),
                ),
                selectedValue = subReplyThreadedEnabled,
                onSelectionChange = { threaded ->
                    scope.launch { SettingsManager.setSubReplyThreadedEnabled(context, threaded) }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.sub_reply_loaded_count_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.SUB_REPLY_LOADED_COUNT),
                title = playbackSettingTitle("playback.sub_reply_loaded_count_enabled", context),
                subtitle = stringResource(R.string.pb_reply_loaded_subtitle),
                checked = subReplyLoadedCountEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setSubReplyLoadedCountEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.comment_fraud_detection_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_VISIBILITY_CHECK),
                    title = playbackSettingTitle("playback.comment_fraud_detection_enabled", context),
                    subtitle = stringResource(R.string.pb_comment_fraud_subtitle),
                    checked = commentFraudDetectionEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager
                                .setCommentFraudDetectionEnabled(context, enabled)
                        }
                    },
                    iconTint = AppContentColors.secondaryText()
                )
            }
            val pushCommentHistory = LocalSettingsSectionPush.current
            if (commentFraudDetectionEnabled && pushCommentHistory != null) {
                AppPreferenceDivider()
                AppPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_CHECK_HISTORY),
                    title = stringResource(R.string.privacy_comment_check_history_title),
                    subtitle = stringResource(R.string.privacy_comment_check_history_summary),
                    onClick = {
                        pushCommentHistory(com.android.purebilibili.navigation3.BiliPaiNavKey.CommentFraudHistorySettings)
                    },
                    iconTint = AppContentColors.secondaryText(),
                )
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.comment_hide_search_keywords") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_SEARCH_KEYWORDS),
                    title = playbackSettingTitle("playback.comment_hide_search_keywords", context),
                    subtitle = if (commentHideSearchKeywords) {
                        stringResource(R.string.pb_hide_search_kw_on)
                    } else {
                        stringResource(R.string.pb_hide_search_kw_off)
                    },
                    checked = commentHideSearchKeywords,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            SettingsManager.setCommentHideSearchKeywords(context, enabled)
                        }
                    },
                    iconTint = AppContentColors.secondaryText()
                )
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.comment_picture_badge_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_PICTURE_BADGE),
                    title = playbackSettingTitle("playback.comment_picture_badge_enabled", context),
                    subtitle = if (commentPictureBadgeEnabled) {
                        stringResource(R.string.pb_comment_picture_badge_on)
                    } else {
                        stringResource(R.string.pb_comment_picture_badge_off)
                    },
                    checked = commentPictureBadgeEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            SettingsManager.setCommentPictureBadgeEnabled(context, enabled)
                        }
                    },
                    iconTint = AppContentColors.secondaryText()
                )
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.image_preview_long_press_save_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.IMAGE_LONG_PRESS_ACTION),
                title = playbackSettingTitle("playback.image_preview_long_press_save_enabled", context),
                subtitle = if (imagePreviewLongPressSaveEnabled) {
                    stringResource(R.string.pb_img_long_press_on)
                } else {
                    stringResource(R.string.pb_img_long_press_off)
                },
                checked = imagePreviewLongPressSaveEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setImagePreviewLongPressSaveEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
        var showCommentVisualTweaks by rememberSaveable { mutableStateOf(false) }
        AppPreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_DECORATION),
            title = "更多评论与图片微调",
            subtitle = if (showCommentVisualTweaks) "收起头像推挤、楼中楼点赞、装扮与立体翻页" else "展开头像推挤、楼中楼点赞、装扮与立体翻页",
            showChevron = false,
            onClick = { showCommentVisualTweaks = !showCommentVisualTweaks },
            iconTint = AppContentColors.secondaryText(),
        )
        if (showCommentVisualTweaks) {
            AppPreferenceDivider()
            SettingsItemAnchor("playback.comment_avatar_push_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_AVATAR_PUSH),
                    title = playbackSettingTitle("playback.comment_avatar_push_enabled", context),
                    subtitle = stringResource(R.string.pb_avatar_push_subtitle),
                    checked = commentAvatarPushEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch { SettingsManager.setCommentAvatarPushEnabled(context, enabled) }
                    },
                    iconTint = AppContentColors.secondaryText()
                )
            }
            AppPreferenceDivider()
            SettingsItemAnchor("playback.sub_reply_preview_likes_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.SUB_REPLY_PREVIEW_LIKES),
                    title = playbackSettingTitle("playback.sub_reply_preview_likes_enabled", context),
                    subtitle = stringResource(R.string.pb_preview_likes_subtitle),
                    checked = subReplyPreviewLikesEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch { SettingsManager.setSubReplyPreviewLikesEnabled(context, enabled) }
                    },
                    iconTint = AppContentColors.secondaryText()
                )
            }
            AppPreferenceDivider()
            SettingsItemAnchor("playback.comment_member_decorations_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.COMMENT_DECORATION),
                    title = playbackSettingTitle("playback.comment_member_decorations_enabled", context),
                    subtitle = stringResource(R.string.pb_member_decor_subtitle),
                    checked = commentMemberDecorationsEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager
                                .setCommentMemberDecorationsEnabled(context, enabled)
                        }
                    },
                    iconTint = AppContentColors.secondaryText()
                )
            }
            AppPreferenceDivider()
            SettingsItemAnchor("playback.image_preview3d_page_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.IMAGE_3D_PAGE),
                    title = playbackSettingTitle("playback.image_preview3d_page_enabled", context),
                    subtitle = if (imagePreview3dPageEnabled) {
                        stringResource(R.string.pb_img_3d_on)
                    } else {
                        stringResource(R.string.pb_img_3d_off)
                    },
                    checked = imagePreview3dPageEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager
                                .setImagePreview3dPageEnabled(context, enabled)
                        }
                    },
                    titleTrailingContent = {
                        SettingsFeaturePreviewEntry(
                            feature = SettingsFeaturePreview.IMAGE_PAGE,
                            currentEnabled = imagePreview3dPageEnabled,
                        )
                    },
                    iconTint = AppContentColors.secondaryText()
                )
            }
        }
    }
}

// 搜索先定位懒列表分组，再由组内的设置行处理高亮和精确滚动。
internal enum class PlaybackMiniPlayerGroup(
    private val defaultSectionTitle: String?,
    @androidx.annotation.StringRes val sectionTitleRes: Int?,
    private vararg val settingIds: String,
) {
    BACKGROUND(
        null,
        null,
        "playback.stop_playback_on_exit",
        "playback.background_playback_enabled",
        "playback.audio_focus_enabled",
        "playback.super_island_media_share_enabled",
        "playback.mini_player_mode",
    ),
    NOW_PLAYING_BAR(
        "底部播放条",
        R.string.w9u_mini_group_now_playing_bar,
        "playback.return_home_from_video_chain",
        "playback.audio_now_playing_bar_enabled",
        "playback.audio_now_playing_bar_opens_audio_mode",
        "playback.audio_now_playing_bar_delete_button",
        "playback.audio_now_playing_bar_immersive_enabled",
    ),
    AUDIO(
        "听视频与音效",
        R.string.w9u_mini_group_audio,
        "playback.loudness_normalization_enabled",
        "playback.sleep_timer_fade_out_enabled",
        "playback.sleep_timer_fade_duration_sec",
        "playback.audio_spectrum_enabled",
        "playback.startup_auto_play_enabled",
        "playback.listen_video_auto_resume",
        "playback.listen_video_visible_sections",
        "playback.listen_video_default_section",
        "playback.music_player_ui_style",
        "playback.podcast_video_preview_enabled",
        "playback.music_lyrics_ui_style",
        "playback.music_theme_color_mode",
    ),
    BLUETOOTH_AUDIO(
        "耳机与蓝牙",
        R.string.w9u_mini_group_bluetooth_audio,
        "playback.bluetooth_mono_audio_enabled",
        "playback.bluetooth_safe_gain_enabled",
        "playback.bluetooth_disconnect_rewind_enabled",
        "playback.bluetooth_headphone_hires_policy_enabled",
        "playback.bluetooth_media_button_behavior",
    ),
    PICTURE_IN_PICTURE(
        "画中画",
        R.string.w9u_mini_group_pip,
        "playback.pip_no_danmaku_enabled",
        "playback.audio_mode_auto_pip_enabled",
    );

    val itemKey: String
        get() = if (this == BACKGROUND) SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER
        else "${SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER}_${name.lowercase()}"

    companion object {
        fun forSetting(settingId: String?): PlaybackMiniPlayerGroup =
            entries.firstOrNull { settingId != null && settingId in it.settingIds } ?: BACKGROUND
    }
}

private fun LazyListScope.miniPlayerPreferenceGroup(
    group: PlaybackMiniPlayerGroup,
    content: @Composable ColumnScope.() -> Unit,
) {
    item(key = group.itemKey, contentType = "settings_preference_group") {
        Column(modifier = Modifier.entrance()) {
            group.sectionTitleRes?.let { AppPreferenceSectionTitle(stringResource(it)) }
            AppPreferenceGroup(content = content)
        }
    }
}

internal enum class PlaybackFullscreenGroup(private vararg val settingIds: String) {
    DOUBLE_TAP(
        "playback.seek_forward_seconds",
        "playback.seek_backward_seconds",
        "playback.double_tap_jump_ahead_enabled",
        "playback.two_finger_chapter_skip_enabled",
    ),
    PORTRAIT(
        "playback.portrait_player_collapse_mode",
        "playback.video_detail_chrome_scroll_hide_enabled",
        "playback.pause_on_player_collapse_enabled",
        "playback.portrait_swipe_to_fullscreen_enabled",
        "playback.portrait_single_tap_action",
        "playback.video_page_story",
        "playback.direct_portrait_story_entry",
        "playback.portrait_only_vertical_recommendations",
        "playback.launch_to_portrait_feed_on_startup",
        "playback.portrait_swipe_down_minimize_enabled",
    ),
    SWIPE(
        "playback.collection_swipe_switch_enabled",
        "playback.center_swipe_to_fullscreen_enabled",
        "playback.slide_volume_brightness_enabled",
        "playback.set_system_brightness_enabled",
        "playback.volume_gesture_max_percent",
        "playback.volume_gesture_dark_cap_enabled",
        "playback.volume_gesture_dark_max_percent",
        "playback.fullscreen_swipe_seek_enabled",
        "playback.swipe_seek_seconds",
        "playback.fullscreen_swipe_up_more_enabled",
        "playback.pinch_zoom_snap_and_badge_enabled",
    ),
    ORIENTATION(
        "playback.auto_rotate_enabled",
        "playback.landscape_hold_enabled",
        "playback.horizontal_adaptation_enabled",
        "playback.landscape_back_shows_comments",
    ),
    CONTROLS(
        "playback.player_control_visibility.show_cast_button",
        "playback.player_control_visibility.show_follow_button",
        "playback.player_control_visibility.show_phone_theater_button",
        "playback.player_control_visibility.compact_player_chrome",
        ContentDisplaySetting.REMEMBER_PLAYER_ADJUSTMENTS,
        ContentDisplaySetting.ROTATION_SENSITIVITY,
        ContentDisplaySetting.PLAYER_CONTROLS_TIMEOUT,
        ContentDisplaySetting.DANMAKU_REFRESH,
    ),
    LAYOUT(
        "playback.tablet_comment_panel_width_preset",
        "playback.tablet_secondary_default_tab",
        "playback.tablet_secondary_danmaku_actions_enabled",
        "playback.fullscreen_mode",
        "playback.fullscreen_aspect_ratio",
        "playback.fullscreen_gesture_reverse",
    ),
    AMBIENT_AND_AUTO_FULLSCREEN(
        "playback.video_ambient_settings.enabled",
        "playback.video_ambient_settings.strength",
        "playback.video_ambient_settings.power_saving",
        "playback.hdr_softening_enabled",
        "playback.portrait_letterbox_ambient_haze",
        "playback.immersive_video_page_status_bar",
        "playback.auto_enter_fullscreen",
        "playback.auto_exit_fullscreen_mode",
    ),
    BUTTONS_AND_SCREENSHOT(
        "playback.show_center_playback_button",
        "playback.show_fullscreen_lock_button",
        "playback.show_fullscreen_screenshot_button",
        "playback.app_gesture_screenshot_enabled",
        "playback.app_screenshot_gesture_mode",
        "playback.app_screenshot_capture_mode",
        "playback.app_screenshot_watermark_enabled",
        "playback.global_screenshot_share_overlay_enabled",
    ),
    PLAYBACK_INFO(
        "playback.show_online_count",
        "playback.show_fullscreen_battery_level",
        "playback.show_fullscreen_time",
        "playback.fullscreen_action_counts",
        "playback.show_fullscreen_action_items",
    ),
    PROGRESS(
        "playback.chapter_display_mode",
        "playback.chapter_bar_position",
        "playback.bottom_progress_behavior",
        "playback.progress_peak_danmaku_enabled",
        "playback.progress_fine_scrubbing_enabled",
        "playback.progress_snap_and_origin_cancel_enabled",
        "playback.progress_relative_drag_enabled",
    );

    val itemKey: String
        get() = if (this == DOUBLE_TAP) SettingsSearchFocusIds.PLAYBACK_FULLSCREEN
        else "${SettingsSearchFocusIds.PLAYBACK_FULLSCREEN}_${name.lowercase()}"

    companion object {
        fun forSetting(settingId: String?): PlaybackFullscreenGroup =
            entries.firstOrNull { settingId != null && settingId in it.settingIds } ?: DOUBLE_TAP
    }
}

private class PlaybackSystemBrightnessControl(
    val canWriteSystemSettings: Boolean,
    val onCheckedChange: (Boolean) -> Unit,
)

@Composable
private fun rememberPlaybackSystemBrightnessControl(
    context: Context,
    scope: CoroutineScope,
    setSystemBrightnessEnabled: Boolean,
): PlaybackSystemBrightnessControl {
    val lifecycleOwner = LocalLifecycleOwner.current
    var canWriteSystemSettings by remember(context) {
        mutableStateOf(Settings.System.canWrite(context))
    }
    var showSystemBrightnessPermissionDialog by rememberSaveable { mutableStateOf(false) }
    var awaitingSystemBrightnessPermission by rememberSaveable { mutableStateOf(false) }
    fun persistSystemBrightnessSetting(enabled: Boolean) {
        scope.launch {
            com.android.purebilibili.core.store.SettingsManager
                .setSetSystemBrightnessEnabled(context, enabled)
        }
    }
    fun refreshSystemBrightnessPermission(resolvePendingRequest: Boolean) {
        val granted = Settings.System.canWrite(context)
        canWriteSystemSettings = granted
        when {
            resolvePendingRequest -> persistSystemBrightnessSetting(granted)
            setSystemBrightnessEnabled && !granted -> persistSystemBrightnessSetting(false)
        }
    }
    val systemBrightnessPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        refreshSystemBrightnessPermission(resolvePendingRequest = awaitingSystemBrightnessPermission)
        awaitingSystemBrightnessPermission = false
    }
    LaunchedEffect(setSystemBrightnessEnabled, canWriteSystemSettings) {
        val normalizedSetting = normalizeSystemBrightnessSetting(
            storedEnabled = setSystemBrightnessEnabled,
            canWriteSystemSettings = canWriteSystemSettings
        )
        if (normalizedSetting != setSystemBrightnessEnabled) {
            com.android.purebilibili.core.store.SettingsManager
                .setSetSystemBrightnessEnabled(context, normalizedSetting)
        }
    }
    DisposableEffect(
        lifecycleOwner,
        context,
        setSystemBrightnessEnabled,
        awaitingSystemBrightnessPermission
    ) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val resolvePendingRequest = awaitingSystemBrightnessPermission
                refreshSystemBrightnessPermission(resolvePendingRequest)
                if (resolvePendingRequest) {
                    awaitingSystemBrightnessPermission = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    if (showSystemBrightnessPermissionDialog) {
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { showSystemBrightnessPermissionDialog = false },
            title = {
                AppText(
                    stringResource(R.string.pb_sys_brightness_title),
                    color = AppContentColors.primaryText()
                )
            },
            text = {
                AppText(
                    stringResource(R.string.pb_sys_brightness_message),
                    color = AppContentColors.secondaryText()
                )
            },
            confirmButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    onClick = {
                        showSystemBrightnessPermissionDialog = false
                        awaitingSystemBrightnessPermission = true
                        val intent = Intent(
                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        )
                        runCatching {
                            systemBrightnessPermissionLauncher.launch(intent)
                        }.onFailure {
                            awaitingSystemBrightnessPermission = false
                            persistSystemBrightnessSetting(false)
                        }
                    }
                ) { AppText(stringResource(R.string.pb_sys_brightness_grant)) }
            },
            dismissButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    onClick = { showSystemBrightnessPermissionDialog = false }
                ) {
                    AppText(
                        stringResource(R.string.common_cancel),
                        color = AppContentColors.secondaryText()
                    )
                }
            }
        )
    }

    return PlaybackSystemBrightnessControl(canWriteSystemSettings) { requestedEnabled ->
        when (
            resolveSystemBrightnessToggleAction(
                requestedEnabled = requestedEnabled,
                canWriteSystemSettings = Settings.System.canWrite(context)
            )
        ) {
            SystemBrightnessToggleAction.ENABLE -> {
                canWriteSystemSettings = true
                persistSystemBrightnessSetting(true)
            }
            SystemBrightnessToggleAction.DISABLE -> {
                persistSystemBrightnessSetting(false)
            }
            SystemBrightnessToggleAction.REQUEST_PERMISSION -> {
                canWriteSystemSettings = false
                showSystemBrightnessPermissionDialog = true
            }
        }
    }
}

private fun LazyListScope.fullscreenPreferenceGroup(
    group: PlaybackFullscreenGroup,
    content: @Composable ColumnScope.() -> Unit,
) {
    item(key = group.itemKey, contentType = "fullscreen_preference_group") {
        val segment = when (group) {
            PlaybackFullscreenGroup.DOUBLE_TAP -> AppPreferenceGroupSegment.FIRST
            PlaybackFullscreenGroup.PROGRESS -> AppPreferenceGroupSegment.LAST
            else -> AppPreferenceGroupSegment.MIDDLE
        }
        AppPreferenceGroup(segment = segment, content = content)
    }
}

private fun LazyListScope.playbackFullscreenGestureSettings(
    context: Context,
    viewModel: SettingsViewModel,
    scope: CoroutineScope,
    brightness: PlaybackSystemBrightnessControl,
) {
    fullscreenPreferenceGroup(PlaybackFullscreenGroup.DOUBLE_TAP) {
        val playerConfiguration = rememberSettingsPlayerConfiguration()
        val doubleTapSeekEnabled = playerConfiguration.doubleTapSeekEnabled
        val seekForwardSeconds = playerConfiguration.seekForwardSeconds
        val seekBackwardSeconds = playerConfiguration.seekBackwardSeconds

        AppSliderDialogPreference(
            title = stringResource(R.string.pb_gesture_sens_title),
            subtitle = stringResource(R.string.pb_gesture_sens_subtitle),
            value = playerConfiguration.gestureSensitivity,
            onValueChange = viewModel::setGestureSensitivity,
            valueRange = 0.5f..2.0f,
            steps = 5,
            icon = rememberSettingsVector(R.drawable.ph_scribble_loop_24, R.drawable.ms_gesture_24),
            iconTint = AppContentColors.warning(),
            valueFormatter = { value -> "${(value * 100f).roundToInt()}%" },
        )
        AppPreferenceDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = stringResource(R.string.pb_double_tap_seek_title),
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppContentColors.primaryText()
                    )
                    AppText(
                        text = if (doubleTapSeekEnabled) {
                            stringResource(R.string.pb_double_tap_seek_on, seekForwardSeconds, seekBackwardSeconds)
                        } else {
                            stringResource(R.string.pb_double_tap_seek_off)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                }
                AppAdaptiveSwitch(
                    checked = doubleTapSeekEnabled,
                    onCheckedChange = {
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager
                                .setDoubleTapSeekEnabled(context, it)
                        }
                    }
                )
            }
            if (doubleTapSeekEnabled) {
                val doubleTapSeekOptions = listOf(
                    AppSegmentOption(5, stringResource(R.string.pb_seconds_short, 5)),
                    AppSegmentOption(10, stringResource(R.string.pb_seconds_short, 10)),
                    AppSegmentOption(15, stringResource(R.string.pb_seconds_short, 15)),
                    AppSegmentOption(30, stringResource(R.string.pb_seconds_short, 30)),
                    AppSegmentOption(60, stringResource(R.string.pb_seconds_short, 60))
                )
                AppPreferenceDivider()
SettingsItemAnchor("playback.seek_forward_seconds") {
                SettingsSingleChoicePreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.SEEK_FORWARD),
                    title = settingItemTitle("playback.seek_forward_seconds", context),
                    subtitle = stringResource(R.string.pb_seek_forward_subtitle),
                    options = doubleTapSeekOptions,
                    selectedValue = seekForwardSeconds,
                    onSelectionChange = { seconds ->
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager
                                .setSeekForwardSeconds(context, seconds)
                        }
                    }
                )
}
                AppPreferenceDivider()
SettingsItemAnchor("playback.seek_backward_seconds") {
                SettingsSingleChoicePreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.SEEK_BACKWARD),
                    title = settingItemTitle("playback.seek_backward_seconds", context),
                    subtitle = stringResource(R.string.pb_seek_backward_subtitle),
                    options = doubleTapSeekOptions,
                    selectedValue = seekBackwardSeconds,
                    onSelectionChange = { seconds ->
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager
                                .setSeekBackwardSeconds(context, seconds)
                        }
                    }
                )
}
                val doubleTapJumpAheadEnabled by remember(context) {
                    SettingsManager.getDoubleTapJumpAheadEnabled(context)
                }.collectAsStateWithLifecycle(initialValue = true)
                AppPreferenceDivider()
                SettingsItemAnchor("playback.double_tap_jump_ahead_enabled") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.DOUBLE_TAP_JUMP_AHEAD),
                        title = playbackSettingTitle("playback.double_tap_jump_ahead_enabled", context),
                        subtitle = if (doubleTapJumpAheadEnabled) {
                            stringResource(R.string.pb_jump_ahead_on)
                        } else {
                            stringResource(R.string.pb_jump_ahead_off)
                        },
                        checked = doubleTapJumpAheadEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                SettingsManager.setDoubleTapJumpAheadEnabled(context, enabled)
                            }
                        },
                        iconTint = AppContentColors.secondaryText(),
                    )
                }
            }
            val twoFingerChapterSkipEnabled by remember(context) {
                SettingsManager.getTwoFingerChapterSkipEnabled(context)
            }.collectAsStateWithLifecycle(initialValue = true)
            AppPreferenceDivider()
            SettingsItemAnchor("playback.two_finger_chapter_skip_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.TWO_FINGER_CHAPTER_SKIP),
                    title = playbackSettingTitle("playback.two_finger_chapter_skip_enabled", context),
                    subtitle = if (twoFingerChapterSkipEnabled) {
                        stringResource(R.string.pb_two_finger_chapter_on)
                    } else {
                        stringResource(R.string.pb_two_finger_chapter_off)
                    },
                    checked = twoFingerChapterSkipEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            SettingsManager.setTwoFingerChapterSkipEnabled(context, enabled)
                        }
                    },
                    iconTint = AppContentColors.secondaryText(),
                )
            }
        }
    }

    fullscreenPreferenceGroup(PlaybackFullscreenGroup.PORTRAIT) {
        val playerConfiguration = rememberSettingsPlayerConfiguration()
        val portraitPlayerCollapseMode by remember(context) {
            SettingsManager.getPortraitPlayerCollapseMode(context)
        }.collectAsStateWithLifecycle(initialValue = PortraitPlayerCollapseMode.BOTH)
        val videoDetailChromeScrollHideEnabled by remember(context) { SettingsManager.getVideoDetailChromeScrollHideEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = true)
        val portraitSwipeToFullscreenEnabled = playerConfiguration.portraitSwipeToFullscreenEnabled
        val portraitSingleTapAction = playerConfiguration.portraitSingleTapAction
        val directPortraitStoryEntry = playerConfiguration.directPortraitStoryEntry
        val portraitOnlyVerticalRecommendations by remember(context) { com.android.purebilibili.core.store.SettingsManager.getPortraitOnlyVerticalRecommendations(context) }
        .collectAsStateWithLifecycle(initialValue = false)
        val launchToPortraitFeedOnStartup = playerConfiguration.launchToPortraitFeedOnStartup

        AppPreferenceDivider()
        SettingsItemAnchor("playback.portrait_player_collapse_mode") {
            PlayerCollapsePreferences(portraitPlayerCollapseMode) { vertical, rule ->
                scope.launch { SettingsManager.setPlayerCollapseRule(context, vertical, rule) }
            }
        }

        AppPreferenceDivider()
        SettingsItemAnchor("playback.video_detail_chrome_scroll_hide_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.HOME_HEADER_COLLAPSE),
                title = playbackSettingTitle("playback.video_detail_chrome_scroll_hide_enabled", context),
                subtitle = if (videoDetailChromeScrollHideEnabled) {
                    stringResource(R.string.pb_scroll_hide_chrome_on)
                } else {
                    stringResource(R.string.pb_scroll_hide_chrome_off)
                },
                checked = videoDetailChromeScrollHideEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        SettingsManager.setVideoDetailChromeScrollHideEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }

        val pauseOnPlayerCollapseEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getPauseOnPlayerCollapseEnabled(context) }
            .collectAsStateWithLifecycle(initialValue = false)
        AppPreferenceDivider()
        SettingsItemAnchor("playback.pause_on_player_collapse_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYER_COLLAPSE_PAUSE),
                title = playbackSettingTitle("playback.pause_on_player_collapse_enabled", context),
                enabled = portraitPlayerCollapseMode.allowsAutoPause,
                subtitle = if (!portraitPlayerCollapseMode.allowsAutoPause) {
                    stringResource(R.string.pb_collapse_pause_disabled)
                } else if (pauseOnPlayerCollapseEnabled) {
                    stringResource(R.string.pb_pause_collapse_on)
                } else {
                    stringResource(R.string.pb_pause_collapse_off)
                },
                checked = pauseOnPlayerCollapseEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setPauseOnPlayerCollapseEnabled(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }

        AppPreferenceDivider()
            SettingsItemAnchor("playback.portrait_swipe_to_fullscreen_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PORTRAIT_SWIPE_FULLSCREEN),
                title = playbackSettingTitle("playback.portrait_swipe_to_fullscreen_enabled", context),
                subtitle = if (portraitSwipeToFullscreenEnabled) {
                    stringResource(R.string.pb_portrait_swipe_fs_on)
                } else {
                    stringResource(R.string.pb_portrait_swipe_fs_off)
                },
                checked = portraitSwipeToFullscreenEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setPortraitSwipeToFullscreenEnabled(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }

        AppPreferenceDivider()
        SettingsItemAnchor("playback.portrait_single_tap_action") {
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PORTRAIT_SINGLE_TAP),
                title = playbackSettingTitle("playback.portrait_single_tap_action", context),
                subtitle = when (portraitSingleTapAction) {
                    com.android.purebilibili.core.store.PortraitSingleTapAction.TOGGLE_CONTROLS ->
                        stringResource(R.string.pb_portrait_single_tap_controls_desc)
                    com.android.purebilibili.core.store.PortraitSingleTapAction.TOGGLE_PLAY_PAUSE ->
                        stringResource(R.string.pb_portrait_single_tap_play_pause_desc)
                },
                options = listOf(
                    AppSegmentOption(
                        com.android.purebilibili.core.store.PortraitSingleTapAction.TOGGLE_CONTROLS,
                        stringResource(R.string.pb_enum_portrait_tap_controls),
                    ),
                    AppSegmentOption(
                        com.android.purebilibili.core.store.PortraitSingleTapAction.TOGGLE_PLAY_PAUSE,
                        stringResource(R.string.pb_enum_portrait_tap_play_pause),
                    ),
                ),
                selectedValue = portraitSingleTapAction,
                onSelectionChange = { action ->
                    scope.launch {
                        SettingsManager.setPortraitSingleTapAction(context, action)
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }

        AppPreferenceDivider()
        SettingsItemAnchor("playback.video_page_story") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PORTRAIT_STORY_ENTRY),
                title = playbackSettingTitle("playback.video_page_story", context),
                subtitle = stringResource(R.string.pb_video_page_story_desc),
                checked = playerConfiguration.videoPageStoryEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setVideoPageStoryEnabled(context, enabled) }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }

        AppPreferenceDivider()
        SettingsItemAnchor("playback.direct_portrait_story_entry") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_GESTURE),
                title = playbackSettingTitle("playback.direct_portrait_story_entry", context),
                enabled = playerConfiguration.videoPageStoryEnabled,
                subtitle = if (!playerConfiguration.videoPageStoryEnabled) {
                    stringResource(R.string.pb_story_direct_disabled)
                } else if (directPortraitStoryEntry) {
                    stringResource(R.string.pb_story_direct_on)
                } else {
                    stringResource(R.string.pb_story_direct_off)
                },
                checked = directPortraitStoryEntry,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setAutoPortraitFullscreen(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }

        AppPreferenceDivider()
        SettingsItemAnchor("playback.portrait_only_vertical_recommendations") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.VERTICAL_RECOMMENDATIONS),
                title = playbackSettingTitle("playback.portrait_only_vertical_recommendations", context),
                subtitle = if (portraitOnlyVerticalRecommendations) {
                    stringResource(R.string.pb_story_vertical_only_on)
                } else {
                    stringResource(R.string.pb_story_vertical_only_off)
                },
                checked = portraitOnlyVerticalRecommendations,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setPortraitOnlyVerticalRecommendations(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }

        AppPreferenceDivider()
        SettingsItemAnchor("playback.launch_to_portrait_feed_on_startup") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.STARTUP_PORTRAIT_FEED),
                title = playbackSettingTitle("playback.launch_to_portrait_feed_on_startup", context),
                subtitle = if (launchToPortraitFeedOnStartup) {
                    stringResource(R.string.pb_startup_story_on)
                } else {
                    stringResource(R.string.pb_startup_story_off)
                },
                checked = launchToPortraitFeedOnStartup,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setLaunchToPortraitFeedOnStartup(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        val portraitSwipeDownMinimizeEnabled by remember(context) {
            SettingsManager.getPortraitSwipeDownMinimizeEnabled(context)
        }.collectAsStateWithLifecycle(initialValue = true)
        AppPreferenceDivider()
        SettingsItemAnchor("playback.portrait_swipe_down_minimize_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PORTRAIT_SWIPE_DOWN_MINIMIZE),
                title = playbackSettingTitle("playback.portrait_swipe_down_minimize_enabled", context),
                subtitle = if (portraitSwipeDownMinimizeEnabled) {
                    stringResource(R.string.pb_portrait_swipe_down_on)
                } else {
                    stringResource(R.string.pb_portrait_swipe_down_off)
                },
                checked = portraitSwipeDownMinimizeEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setPortraitSwipeDownMinimizeEnabled(context, enabled) }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }

    }

    fullscreenPreferenceGroup(PlaybackFullscreenGroup.SWIPE) {
        val playerConfiguration = rememberSettingsPlayerConfiguration()
        val collectionSwipeSwitchEnabled by remember(context) {
            SettingsManager.getCollectionSwipeSwitchEnabled(context)
        }.collectAsStateWithLifecycle(initialValue = false)
        val centerSwipeToFullscreenEnabled = playerConfiguration.centerSwipeToFullscreenEnabled
        val slideVolumeBrightnessEnabled = playerConfiguration.slideVolumeBrightnessEnabled
        val setSystemBrightnessEnabled = playerConfiguration.setSystemBrightnessEnabled
        val fullscreenSwipeSeekEnabled = playerConfiguration.fullscreenSwipeSeekEnabled

        AppPreferenceDivider()
        SettingsItemAnchor("playback.collection_swipe_switch_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.COLLECTION_SWIPE_SWITCH),
                title = playbackSettingTitle("playback.collection_swipe_switch_enabled", context),
                subtitle = if (collectionSwipeSwitchEnabled) {
                    stringResource(R.string.pb_collection_swipe_switch_on)
                } else {
                    stringResource(R.string.pb_collection_swipe_switch_off)
                },
                checked = collectionSwipeSwitchEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setCollectionSwipeSwitchEnabled(context, enabled) }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }

        AppPreferenceDivider()
            SettingsItemAnchor("playback.center_swipe_to_fullscreen_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.CENTER_SWIPE_FULLSCREEN),
                title = playbackSettingTitle("playback.center_swipe_to_fullscreen_enabled", context),
                subtitle = if (centerSwipeToFullscreenEnabled) {
                    stringResource(R.string.pb_center_swipe_fs_on)
                } else {
                    stringResource(R.string.pb_center_swipe_fs_off)
                },
                checked = centerSwipeToFullscreenEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setCenterSwipeToFullscreenEnabled(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }

        AppPreferenceDivider()
            SettingsItemAnchor("playback.slide_volume_brightness_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.SLIDE_VOLUME_BRIGHTNESS),
                title = playbackSettingTitle("playback.slide_volume_brightness_enabled", context),
                subtitle = if (slideVolumeBrightnessEnabled) {
                    stringResource(R.string.pb_slide_vb_on)
                } else {
                    stringResource(R.string.pb_slide_vb_off)
                },
                checked = slideVolumeBrightnessEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setSlideVolumeBrightnessEnabled(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.set_system_brightness_enabled") {
                AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.SYSTEM_BRIGHTNESS),
                title = playbackSettingTitle("playback.set_system_brightness_enabled", context),
                subtitle = when {
                    !slideVolumeBrightnessEnabled -> stringResource(R.string.pb_sys_brightness_need_slide)
                    setSystemBrightnessEnabled && brightness.canWriteSystemSettings ->
                        stringResource(
                            R.string.w20_pb_sys_bright_on_note_fmt,
                            stringResource(R.string.pb_sys_brightness_on),
                        )
                    else -> stringResource(R.string.pb_sys_brightness_off)
                },
                checked = setSystemBrightnessEnabled && brightness.canWriteSystemSettings,
                enabled = slideVolumeBrightnessEnabled,
                onCheckedChange = { requestedEnabled ->
                    if (!slideVolumeBrightnessEnabled) return@AppSwitchPreference
                    brightness.onCheckedChange(requestedEnabled)
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
        VolumeGestureCapSettingsBlock(
            context = context,
            scope = scope,
            enabled = slideVolumeBrightnessEnabled,
            maxPercent = playerConfiguration.volumeGestureMaxPercent,
            darkCapEnabled = playerConfiguration.volumeGestureDarkCapEnabled,
            darkMaxPercent = playerConfiguration.volumeGestureDarkMaxPercent,
        )

        AppPreferenceDivider()
        SettingsItemAnchor("playback.fullscreen_swipe_seek_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.SWIPE_SEEK),
                title = playbackSettingTitle("playback.fullscreen_swipe_seek_enabled", context),
                subtitle = if (fullscreenSwipeSeekEnabled) {
                    stringResource(R.string.pb_swipe_seek_fixed, playerConfiguration.swipeSeekSeconds)
                } else {
                    stringResource(R.string.pb_swipe_seek_dynamic)
                },
                checked = fullscreenSwipeSeekEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setFullscreenSwipeSeekEnabled(context, it)
                    }
                },
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.swipe_seek_seconds") {
            SettingsSingleChoicePreference(
                title = playbackSettingTitle("playback.swipe_seek_seconds", context),
                subtitle = stringResource(R.string.pb_swipe_seek_sec_subtitle),
                enabled = fullscreenSwipeSeekEnabled,
                options = listOf(5, 10, 15, 30, 60, 90, 120, 300).map { AppSegmentOption(it, stringResource(R.string.pb_seconds_short, it)) },
                selectedValue = playerConfiguration.swipeSeekSeconds,
                onSelectionChange = { seconds ->
                    scope.launch { SettingsManager.setSwipeSeekSeconds(context, seconds) }
                },
            )
        }
        val fullscreenSwipeUpMoreEnabled by remember(context) {
            SettingsManager.getFullscreenSwipeUpMoreEnabled(context)
        }.collectAsStateWithLifecycle(initialValue = true)
        AppPreferenceDivider()
        SettingsItemAnchor("playback.fullscreen_swipe_up_more_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_SWIPE_UP_MORE),
                title = playbackSettingTitle("playback.fullscreen_swipe_up_more_enabled", context),
                subtitle = if (fullscreenSwipeUpMoreEnabled) {
                    stringResource(R.string.pb_fs_swipe_up_more_on)
                } else {
                    stringResource(R.string.pb_fs_swipe_up_more_off)
                },
                checked = fullscreenSwipeUpMoreEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setFullscreenSwipeUpMoreEnabled(context, enabled) }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        val pinchZoomSnapAndBadgeEnabled by remember(context) {
            SettingsManager.getPinchZoomSnapAndBadgeEnabled(context)
        }.collectAsStateWithLifecycle(initialValue = true)
        AppPreferenceDivider()
        SettingsItemAnchor("playback.pinch_zoom_snap_and_badge_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PINCH_ZOOM_SNAP_BADGE),
                title = playbackSettingTitle("playback.pinch_zoom_snap_and_badge_enabled", context),
                subtitle = if (pinchZoomSnapAndBadgeEnabled) {
                    stringResource(R.string.pb_pinch_snap_on)
                } else {
                    stringResource(R.string.pb_pinch_snap_off)
                },
                checked = pinchZoomSnapAndBadgeEnabled,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setPinchZoomSnapAndBadgeEnabled(context, enabled) }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
    }

    fullscreenPreferenceGroup(PlaybackFullscreenGroup.ORIENTATION) {
        val (orientationState, autoRotateEnabled, horizontalAdaptationEnabled) = playbackOrientationPreferences(context)
        val landscapeHoldEnabled by remember(context) { SettingsManager.getLandscapeHoldEnabled(context) }
            .collectAsStateWithLifecycle(initialValue = false)
        val landscapeBackShowsComments by remember(context) { SettingsManager.getLandscapeBackShowsComments(context) }
            .collectAsStateWithLifecycle(initialValue = false)
        val autoRotateSubtitle = when (orientationState.autoRotateDisableReason) {
            PlaybackOrientationDisableReason.GLOBAL_LOCK_LANDSCAPE ->
                stringResource(R.string.pb_auto_rotate_paused_lock_landscape)
            PlaybackOrientationDisableReason.GLOBAL_FOLLOW_SYSTEM ->
                stringResource(R.string.pb_auto_rotate_paused_follow_system)
            else -> if (orientationState.orientationDrivenFullscreenCapable) {
                stringResource(R.string.pb_auto_rotate_fullscreen)
            } else {
                stringResource(R.string.pb_auto_rotate_playback)
            }
        }
        val landscapeHoldSubtitle = when (orientationState.landscapeHoldDisableReason) {
            PlaybackOrientationDisableReason.GLOBAL_LOCK_LANDSCAPE ->
                stringResource(R.string.pb_auto_rotate_paused_lock_landscape)
            PlaybackOrientationDisableReason.GLOBAL_FOLLOW_SYSTEM ->
                stringResource(R.string.pb_auto_rotate_paused_follow_system)
            PlaybackOrientationDisableReason.AUTO_ROTATE_DISABLED ->
                stringResource(R.string.pb_landscape_hold_require_auto_rotate)
            PlaybackOrientationDisableReason.NON_ORIENTATION_DRIVEN_DEVICE_OR_LAYOUT ->
                stringResource(R.string.pb_landscape_hold_non_phone_orientation)
            PlaybackOrientationDisableReason.NONE ->
                stringResource(R.string.pb_landscape_hold_subtitle)
        }
        val horizontalAdaptationSubtitle = when {
            orientationState.horizontalAdaptationForcedByGlobalLock ->
                stringResource(R.string.pb_horz_adapt_forced_lock_landscape)
            horizontalAdaptationEnabled ->
                stringResource(R.string.pb_horz_adapt_on)
            else ->
                stringResource(R.string.pb_horz_adapt_off)
        }

        AppPreferenceDivider()
            SettingsItemAnchor("playback.auto_rotate_enabled") {
                AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_ORIENTATION),
                title = playbackSettingTitle("playback.auto_rotate_enabled", context),
                subtitle = autoRotateSubtitle,
                checked = autoRotateEnabled,
                enabled = orientationState.autoRotateDisableReason == PlaybackOrientationDisableReason.NONE,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setAutoRotateEnabled(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.landscape_hold_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.LANDSCAPE_HOLD),
                    title = playbackSettingTitle("playback.landscape_hold_enabled", context),
                    subtitle = landscapeHoldSubtitle,
                    checked = landscapeHoldEnabled,
                    enabled = orientationState.landscapeHoldEffective,
                    onCheckedChange = {
                        scope.launch {
                            com.android.purebilibili.core.store.SettingsManager
                                .setLandscapeHoldEnabled(context, it)
                        }
                    },
                )
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.horizontal_adaptation_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.HORIZONTAL_ADAPTATION),
                title = playbackSettingTitle("playback.horizontal_adaptation_enabled", context),
                subtitle = horizontalAdaptationSubtitle,
                checked = horizontalAdaptationEnabled,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setHorizontalAdaptationEnabled(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.landscape_back_shows_comments") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.LANDSCAPE_BACK_COMMENTS),
                title = playbackSettingTitle("playback.landscape_back_shows_comments", context),
                subtitle = stringResource(R.string.pb_landscape_back_subtitle),
                checked = landscapeBackShowsComments,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setLandscapeBackShowsComments(context, enabled) }
                },
            )
        }
    }

    fullscreenPreferenceGroup(PlaybackFullscreenGroup.CONTROLS) {
        val playerControlVisibility by remember(context) { SettingsManager.getPlayerControlVisibilitySettings(context) }
            .collectAsStateWithLifecycle(
                initialValue = com.android.purebilibili.core.store.PlayerControlVisibilitySettings()
            )
        val sensitivityOrientationState = playbackOrientationPreferences(context).state
        val rotationSensitivityDisabledSubtitle = when (sensitivityOrientationState.rotationSensitivityDisableReason) {
            PlaybackOrientationDisableReason.GLOBAL_LOCK_LANDSCAPE ->
                stringResource(R.string.pb_rot_sens_paused_lock_landscape)
            PlaybackOrientationDisableReason.GLOBAL_FOLLOW_SYSTEM ->
                stringResource(R.string.pb_rot_sens_paused_follow_system)
            PlaybackOrientationDisableReason.NON_ORIENTATION_DRIVEN_DEVICE_OR_LAYOUT ->
                stringResource(R.string.pb_rot_sens_non_phone_orientation)
            PlaybackOrientationDisableReason.AUTO_ROTATE_DISABLED,
            PlaybackOrientationDisableReason.NONE -> null
        }

        AppPreferenceDivider()
        SettingsItemAnchor("playback.player_control_visibility.show_cast_button") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.CAST_BUTTON),
                title = playbackSettingTitle("playback.player_control_visibility.show_cast_button", context),
                subtitle = stringResource(R.string.pb_show_cast_subtitle),
                checked = playerControlVisibility.showCastButton,
                onCheckedChange = {
                    scope.launch {
                        SettingsManager.setShowPlayerCastButton(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        com.android.purebilibili.feature.settings.PlayerAdjustmentPersistencePreference()
        AppPreferenceDivider()
        com.android.purebilibili.feature.settings.PlayerRotationSensitivityPreference(
            enabled = sensitivityOrientationState.rotationSensitivityEffective,
            disabledSubtitle = rotationSensitivityDisabledSubtitle,
        )
        AppPreferenceDivider()
        com.android.purebilibili.feature.settings.PlayerControlsTimeoutPreference()
        AppPreferenceDivider()
        com.android.purebilibili.feature.settings.PlayerDanmakuRefreshPreference()
        AppPreferenceDivider()
        SettingsItemAnchor("playback.player_control_visibility.show_follow_button") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.FOLLOW_BUTTON),
                title = playbackSettingTitle("playback.player_control_visibility.show_follow_button", context),
                subtitle = stringResource(R.string.pb_show_follow_subtitle),
                checked = playerControlVisibility.showFollowButton,
                onCheckedChange = {
                    scope.launch {
                        SettingsManager.setShowVideoFollowButton(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.player_control_visibility.show_phone_theater_button") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PHONE_THEATER_BUTTON),
                title = playbackSettingTitle("playback.player_control_visibility.show_phone_theater_button", context),
                subtitle = stringResource(R.string.pb_show_phone_theater_subtitle),
                checked = playerControlVisibility.showPhoneTheaterButton,
                onCheckedChange = {
                    scope.launch {
                        SettingsManager.setShowPhoneTheaterButton(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.player_control_visibility.compact_player_chrome") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.COMPACT_PLAYER_CONTROLS),
                title = playbackSettingTitle("playback.player_control_visibility.compact_player_chrome", context),
                subtitle = stringResource(R.string.pb_compact_chrome_subtitle),
                checked = playerControlVisibility.compactPlayerChrome,
                onCheckedChange = {
                    scope.launch {
                        SettingsManager.setCompactPlayerChrome(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
    }

    fullscreenPreferenceGroup(PlaybackFullscreenGroup.LAYOUT) {
        val playerConfiguration = rememberSettingsPlayerConfiguration()
        val fullscreenGestureReverse = playerConfiguration.fullscreenGestureReverse
        val preferences = playbackOrientationPreferences(context)
        val layoutOrientationState = preferences.state
        val rightPaneSettingsEnabled = layoutOrientationState.tabletRightPaneSettingsEnabled
        val tabletCommentPanelWidthPreset = playerConfiguration.tabletCommentPanelWidthPreset
        val tabletSecondaryDefaultTab by remember(context) { com.android.purebilibili.core.store.SettingsManager.getTabletSecondaryDefaultTab(context) }
            .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.TabletSecondaryDefaultTab.RELATED)
        val tabletSecondaryDanmakuActionsEnabled by remember(context) {
            com.android.purebilibili.core.store.SettingsManager.getTabletSecondaryDanmakuActionsEnabled(context)
        }.collectAsStateWithLifecycle(initialValue = true)
        val fullscreenMode = preferences.fullscreenMode
        val fullscreenAspectRatio = playerConfiguration.fixedFullscreenAspectRatio
        val baseFullscreenModeDesc = localizedFullscreenModeDescription(fullscreenMode)
        val fullscreenModeSubtitle = when {
            !layoutOrientationState.effectiveAutoRotateEnabled -> baseFullscreenModeDesc
            !layoutOrientationState.orientationDrivenFullscreenCapable ->
                stringResource(R.string.pb_fs_mode_manual, baseFullscreenModeDesc)
            else ->
                stringResource(R.string.pb_fs_mode_auto, baseFullscreenModeDesc)
        }

        AppPreferenceDivider()
SettingsItemAnchor("playback.tablet_comment_panel_width_preset") {
        SettingsSingleChoicePreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.TABLET_COMMENT_PANEL_WIDTH),
            title = settingItemTitle("playback.tablet_comment_panel_width_preset", context),
            subtitle = if (rightPaneSettingsEnabled) {
                stringResource(R.string.pb_tablet_panel_width_on)
            } else {
                stringResource(R.string.pb_require_horz_adapt)
            },
            options = localizeTabletPanelWidthOptions(resolveTabletCommentPanelWidthSegmentOptions()),
            selectedValue = tabletCommentPanelWidthPreset,
            enabled = rightPaneSettingsEnabled,
            onSelectionChange = { preset ->
                scope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setTabletCommentPanelWidthPreset(context, preset)
                }
            }
        )
}
        AppPreferenceDivider()
SettingsItemAnchor("playback.tablet_secondary_default_tab") {
        SettingsSingleChoicePreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.TABLET_SECONDARY_TAB),
            title = settingItemTitle("playback.tablet_secondary_default_tab", context),
            subtitle = if (rightPaneSettingsEnabled) {
                stringResource(R.string.pb_tablet_default_tab_on)
            } else {
                stringResource(R.string.pb_require_horz_adapt)
            },
            options = localizeTabletSecondaryTabOptions(resolveTabletSecondaryDefaultTabOptions()),
            selectedValue = tabletSecondaryDefaultTab,
            enabled = rightPaneSettingsEnabled,
            onSelectionChange = { tab ->
                scope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setTabletSecondaryDefaultTab(context, tab)
                }
            }
        )
}
        AppPreferenceDivider()
SettingsItemAnchor("playback.tablet_secondary_danmaku_actions_enabled") {
        AppSwitchPreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.TABLET_SECONDARY_DANMAKU_ACTIONS),
            title = settingItemTitle("playback.tablet_secondary_danmaku_actions_enabled", context),
            subtitle = if (rightPaneSettingsEnabled) {
                stringResource(R.string.pb_tablet_danmaku_off_hint)
            } else {
                stringResource(R.string.pb_require_horz_adapt)
            },
            checked = tabletSecondaryDanmakuActionsEnabled,
            enabled = rightPaneSettingsEnabled,
            onCheckedChange = { enabled ->
                scope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setTabletSecondaryDanmakuActionsEnabled(context, enabled)
                }
            }
        )
}
        AppPreferenceDivider()
SettingsItemAnchor("playback.fullscreen_mode") {
        SettingsSingleChoicePreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_ORIENTATION),
            title = settingItemTitle("playback.fullscreen_mode", context),
            subtitle = fullscreenModeSubtitle,
            options = localizeFullscreenModeOptions(resolveFullscreenModeSegmentOptions()),
            selectedValue = fullscreenMode,
            onSelectionChange = { mode ->
                scope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setFullscreenMode(context, mode)
                }
            }
        )
}
        AppPreferenceDivider()
        FullscreenAspectRatioLivePreview(aspectRatio = fullscreenAspectRatio)
SettingsItemAnchor("playback.fullscreen_aspect_ratio") {
        SettingsSingleChoicePreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.HORIZONTAL_ADAPTATION),
            title = settingItemTitle("playback.fullscreen_aspect_ratio", context),
            subtitle = localizedFullscreenAspectRatioDescription(fullscreenAspectRatio),
            options = localizeFullscreenAspectRatioOptions(resolveFullscreenAspectRatioSegmentOptions()),
            selectedValue = fullscreenAspectRatio,
            onSelectionChange = { ratio ->
                scope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setFullscreenAspectRatio(context, ratio)
                }
            }
        )
}
        AppPreferenceDivider()
            SettingsItemAnchor("playback.fullscreen_gesture_reverse") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_GESTURE_REVERSE),
                title = playbackSettingTitle("playback.fullscreen_gesture_reverse", context),
                subtitle = stringResource(R.string.pb_gesture_reverse_subtitle),
                checked = fullscreenGestureReverse,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setFullscreenGestureReverse(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
    }

    fullscreenPreferenceGroup(PlaybackFullscreenGroup.AMBIENT_AND_AUTO_FULLSCREEN) {
        val playerConfiguration = rememberSettingsPlayerConfiguration()
        val autoEnterFullscreen = playerConfiguration.autoEnterFullscreenEnabled
        val videoAmbientSettings by remember(context) { SettingsManager.getVideoAmbientSettings(context) }
            .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.feature.video.ambient.AmbientSettings())
        val hdrSofteningEnabled by remember(context) { SettingsManager.getHdrSofteningEnabled(context) }
            .collectAsStateWithLifecycle(initialValue = true)
        val immersiveVideoPageStatusBar by remember(context) { com.android.purebilibili.core.store.SettingsManager.getHideVideoPageStatusBar(context) }
            .collectAsStateWithLifecycle(initialValue = false)

        AppPreferenceDivider()
        SettingsItemAnchor("playback.hdr_softening_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.HDR_SOFTENING),
                title = playbackSettingTitle("playback.hdr_softening_enabled", context),
                subtitle = stringResource(R.string.pb_hdr_softening_subtitle),
                checked = hdrSofteningEnabled,
                onCheckedChange = { enabled -> scope.launch { SettingsManager.setHdrSofteningEnabled(context, enabled) } },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.video_ambient_settings.enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.VIDEO_AMBIENT_LIGHT),
                title = playbackSettingTitle("playback.video_ambient_settings.enabled", context),
                subtitle = stringResource(R.string.pb_ambient_subtitle),
                checked = videoAmbientSettings.enabled,
                onCheckedChange = { enabled -> scope.launch { SettingsManager.setVideoAmbientEnabled(context, enabled) } },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        val animateAmbientOptions = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
            !com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion()
        androidx.compose.animation.AnimatedVisibility(
            visible = videoAmbientSettings.enabled,
            enter = if (animateAmbientOptions) androidx.compose.animation.expandVertically(
                animationSpec = com.android.purebilibili.core.ui.motion.continuityTween(180),
            ) else androidx.compose.animation.EnterTransition.None,
            exit = if (animateAmbientOptions) androidx.compose.animation.shrinkVertically(
                animationSpec = com.android.purebilibili.core.ui.motion.continuityTween(140),
            ) else androidx.compose.animation.ExitTransition.None,
        ) {
            Column {
            AppPreferenceDivider()
SettingsItemAnchor("playback.video_ambient_settings.strength") {
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.AMBIENT_STRENGTH),
                title = settingItemTitle("playback.video_ambient_settings.strength", context),
                subtitle = stringResource(R.string.pb_ambient_strength_subtitle),
                options = listOf(
                    com.android.purebilibili.core.ui.components.AppSegmentOption(0, stringResource(R.string.pb_ambient_soft)),
                    com.android.purebilibili.core.ui.components.AppSegmentOption(1, stringResource(R.string.pb_ambient_standard)),
                    com.android.purebilibili.core.ui.components.AppSegmentOption(2, stringResource(R.string.pb_ambient_strong)),
                ),
                selectedValue = videoAmbientSettings.strength,
                onSelectionChange = { value -> scope.launch { SettingsManager.setVideoAmbientStrength(context, value) } },
            )
}
            AppPreferenceDivider()
SettingsItemAnchor("playback.video_ambient_settings.power_saving") {
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.AMBIENT_POWER_SAVING),
                title = settingItemTitle("playback.video_ambient_settings.power_saving", context),
                subtitle = stringResource(R.string.pb_ambient_power_subtitle),
                options = listOf(
                    com.android.purebilibili.core.ui.components.AppSegmentOption(false, stringResource(R.string.pb_ambient_power_auto)),
                    com.android.purebilibili.core.ui.components.AppSegmentOption(true, stringResource(R.string.pb_ambient_power_eco)),
                ),
                selectedValue = videoAmbientSettings.powerSaving,
                onSelectionChange = { value -> scope.launch { SettingsManager.setVideoAmbientPowerSaving(context, value) } },
            )
}
                AppPreferenceDivider()
                val portraitLetterboxAmbientHaze = playerConfiguration.portraitLetterboxAmbientHaze
                SettingsItemAnchor("playback.portrait_letterbox_ambient_haze") {
                    AppSwitchPreference(
                        icon = rememberSettingsSemanticIcon(SettingsIconRole.PORTRAIT_AMBIENT_HAZE),
                        title = playbackSettingTitle("playback.portrait_letterbox_ambient_haze", context),
                        subtitle = if (portraitLetterboxAmbientHaze) {
                            stringResource(R.string.pb_portrait_ambient_on)
                        } else {
                            stringResource(R.string.pb_portrait_ambient_off)
                        },
                        checked = portraitLetterboxAmbientHaze,
                        onCheckedChange = {
                            scope.launch {
                                com.android.purebilibili.core.store.SettingsManager
                                    .setPortraitLetterboxAmbientHaze(context, it)
                            }
                        },
                        iconTint = AppContentColors.secondaryText()
                    )
                }
        }
        }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.immersive_video_page_status_bar") {
                AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.IMMERSIVE_STATUS_BAR),
                title = playbackSettingTitle("playback.immersive_video_page_status_bar", context),
                subtitle = if (immersiveVideoPageStatusBar) {
                    stringResource(R.string.pb_status_bar_blur)
                } else {
                    stringResource(R.string.pb_status_bar_black)
                },
                checked = immersiveVideoPageStatusBar,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setHideVideoPageStatusBar(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.auto_enter_fullscreen") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.AUTO_ENTER_FULLSCREEN),
                title = playbackSettingTitle("playback.auto_enter_fullscreen", context),
                subtitle = stringResource(R.string.pb_auto_enter_fs_subtitle),
                checked = autoEnterFullscreen,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setAutoEnterFullscreen(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
        val autoExitFullscreenMode = playerConfiguration.autoExitFullscreenMode
            SettingsItemAnchor("playback.auto_exit_fullscreen_mode") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.AUTO_EXIT_FULLSCREEN),
                title = playbackSettingTitle("playback.auto_exit_fullscreen_mode", context),
                subtitle = localizedAutoExitSubtitle(autoExitFullscreenMode),
                checked = autoExitFullscreenMode !=
                    com.android.purebilibili.core.store.AutoExitFullscreenMode.OFF,
                onCheckedChange = { enabled ->
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager.setAutoExitFullscreenMode(
                            context,
                            if (enabled) {
                                com.android.purebilibili.core.store.AutoExitFullscreenMode.ALL_PARTS
                            } else {
                                com.android.purebilibili.core.store.AutoExitFullscreenMode.OFF
                            },
                        )
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        if (
            autoExitFullscreenMode !=
            com.android.purebilibili.core.store.AutoExitFullscreenMode.OFF
        ) {
            AppPreferenceDivider()
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.AUTO_EXIT_FULLSCREEN),
                title = stringResource(R.string.pb_auto_exit_title, localizedAutoExitLabel(autoExitFullscreenMode)),
                subtitle = localizedAutoExitSubtitle(autoExitFullscreenMode),
                options = listOf(
                    AppSegmentOption(
                        com.android.purebilibili.core.store.AutoExitFullscreenMode.CURRENT_PART,
                        stringResource(R.string.pb_auto_exit_cur),
                    ),
                    AppSegmentOption(
                        com.android.purebilibili.core.store.AutoExitFullscreenMode.ALL_PARTS,
                        stringResource(R.string.pb_auto_exit_all),
                    ),
                ),
                selectedValue = autoExitFullscreenMode,
                onSelectionChange = { mode ->
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setAutoExitFullscreenMode(context, mode)
                    }
                },
            )
        }
    }

    fullscreenPreferenceGroup(PlaybackFullscreenGroup.BUTTONS_AND_SCREENSHOT) {
        val hideCenterPlayback by remember(context) {
            com.android.purebilibili.core.store.player.PlayerSettingsStore.getHideCenterPlayback(context)
        }.collectAsStateWithLifecycle(initialValue = true)
        val showFullscreenLockButton by remember(context) { com.android.purebilibili.core.store.SettingsManager.getShowFullscreenLockButton(context) }.collectAsStateWithLifecycle(initialValue = true)
        val showFullscreenScreenshotButton by remember(context) { com.android.purebilibili.core.store.SettingsManager.getShowFullscreenScreenshotButton(context) }.collectAsStateWithLifecycle(initialValue = true)
        val appGestureScreenshotEnabled by remember(context) { SettingsManager.getAppGestureScreenshotEnabled(context) }.collectAsStateWithLifecycle(initialValue = false)
        val appScreenshotGestureMode by remember(context) { SettingsManager.getAppScreenshotGestureMode(context) }
            .collectAsStateWithLifecycle(initialValue = AppScreenshotGestureMode.TOP_RIGHT_TWO_FINGER_LONG_PRESS)
        val appScreenshotCaptureMode by remember(context) { SettingsManager.getAppScreenshotCaptureMode(context) }
            .collectAsStateWithLifecycle(initialValue = AppScreenshotCaptureMode.FULL_WINDOW)
        val appScreenshotWatermarkEnabled by remember(context) {
            SettingsManager.getAppScreenshotWatermarkEnabled(context)
        }.collectAsStateWithLifecycle(initialValue = false)
        val globalScreenshotShareOverlayEnabled by remember(context) {
            SettingsManager.getGlobalScreenshotShareOverlayEnabled(context)
        }.collectAsStateWithLifecycle(initialValue = true)

        FullscreenButtonsLayoutLivePreview(
            showCenterPlay = !hideCenterPlayback,
            showLock = showFullscreenLockButton,
            showScreenshot = showFullscreenScreenshotButton,
        )
        AppPreferenceDivider()
        SettingsItemAnchor("playback.show_center_playback_button") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYBACK),
                title = playbackSettingTitle("playback.show_center_playback_button", context),
                subtitle = stringResource(R.string.pb_center_play_subtitle),
                checked = !hideCenterPlayback,
                onCheckedChange = { visible ->
                    scope.launch {
                        com.android.purebilibili.core.store.player.PlayerSettingsStore
                            .setHideCenterPlayback(context, !visible)
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.show_fullscreen_lock_button") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_LOCK),
                title = playbackSettingTitle("playback.show_fullscreen_lock_button", context),
                subtitle = stringResource(R.string.pb_fs_lock_subtitle),
                checked = showFullscreenLockButton,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setShowFullscreenLockButton(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.show_fullscreen_screenshot_button") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.FULLSCREEN_SCREENSHOT),
                title = playbackSettingTitle("playback.show_fullscreen_screenshot_button", context),
                subtitle = stringResource(R.string.pb_fs_shot_subtitle),
                checked = showFullscreenScreenshotButton,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setShowFullscreenScreenshotButton(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.app_gesture_screenshot_enabled") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.CLEAN_SCREENSHOT),
                title = playbackSettingTitle("playback.app_gesture_screenshot_enabled", context),
                subtitle = stringResource(R.string.pb_app_shot_subtitle),
                checked = appGestureScreenshotEnabled,
                onCheckedChange = {
                    scope.launch {
                        SettingsManager.setAppGestureScreenshotEnabled(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
SettingsItemAnchor("playback.app_screenshot_gesture_mode") {
        SettingsSingleChoicePreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.SCREENSHOT_GESTURE),
            title = settingItemTitle("playback.app_screenshot_gesture_mode", context),
            subtitle = if (appGestureScreenshotEnabled) {
                localizedScreenshotGestureDescription(appScreenshotGestureMode)
            } else {
                stringResource(R.string.pb_require_app_shot)
            },
            options = localizeScreenshotGestureOptions(resolveAppScreenshotGestureModeSegmentOptions()),
            selectedValue = appScreenshotGestureMode,
            enabled = appGestureScreenshotEnabled,
            onSelectionChange = { mode ->
                scope.launch {
                    SettingsManager.setAppScreenshotGestureMode(context, mode)
                }
            }
        )
}
        AppPreferenceDivider()
SettingsItemAnchor("playback.app_screenshot_capture_mode") {
        SettingsSingleChoicePreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.APP_SCREENSHOT),
            title = settingItemTitle("playback.app_screenshot_capture_mode", context),
            subtitle = if (appGestureScreenshotEnabled) {
                localizedScreenshotCaptureDescription(appScreenshotCaptureMode)
            } else {
                stringResource(R.string.pb_require_app_shot)
            },
            options = localizeScreenshotCaptureOptions(resolveAppScreenshotCaptureModeSegmentOptions()),
            selectedValue = appScreenshotCaptureMode,
            enabled = appGestureScreenshotEnabled,
            onSelectionChange = { mode ->
                scope.launch {
                    SettingsManager.setAppScreenshotCaptureMode(context, mode)
                }
            }
        )
}
        AppPreferenceDivider()
        SettingsItemAnchor("playback.app_screenshot_watermark_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.APP_SCREENSHOT_WATERMARK),
                title = playbackSettingTitle("playback.app_screenshot_watermark_enabled", context),
                subtitle = if (appGestureScreenshotEnabled) {
                    stringResource(R.string.pb_watermark_on)
                } else {
                    stringResource(R.string.pb_require_app_shot)
                },
                checked = appScreenshotWatermarkEnabled,
                enabled = appGestureScreenshotEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        SettingsManager.setAppScreenshotWatermarkEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.global_screenshot_share_overlay_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.SETTINGS_SHARE),
                title = playbackSettingTitle("playback.global_screenshot_share_overlay_enabled", context),
                subtitle = stringResource(R.string.pb_global_shot_subtitle),
                checked = globalScreenshotShareOverlayEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        SettingsManager.setGlobalScreenshotShareOverlayEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
        }
    }

    fullscreenPreferenceGroup(PlaybackFullscreenGroup.PLAYBACK_INFO) {
        val showFullscreenBatteryLevel by remember(context) { com.android.purebilibili.core.store.SettingsManager.getShowFullscreenBatteryLevel(context) }.collectAsStateWithLifecycle(initialValue = true)
        val showFullscreenTime by remember(context) { com.android.purebilibili.core.store.SettingsManager.getShowFullscreenTime(context) }.collectAsStateWithLifecycle(initialValue = true)
        val showFullscreenActionItems by remember(context) { com.android.purebilibili.core.store.SettingsManager.getShowFullscreenActionItems(context) }.collectAsStateWithLifecycle(initialValue = true)
        val showOnlineCount by remember(context) { com.android.purebilibili.core.store.SettingsManager.getShowOnlineCount(context) }.collectAsStateWithLifecycle(initialValue = false)

        FullscreenTopInfoLayoutLivePreview(
            showOnlineCount = showOnlineCount,
            showBattery = showFullscreenBatteryLevel,
            showTime = showFullscreenTime,
            showActionItems = showFullscreenActionItems,
        )
        AppPreferenceDivider()
        SettingsItemAnchor("playback.show_online_count") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.ONLINE_COUNT),
                title = playbackSettingTitle("playback.show_online_count", context),
                subtitle = stringResource(R.string.pb_online_count_subtitle),
                checked = showOnlineCount,
                onCheckedChange = { enabled ->
                    scope.launch { SettingsManager.setShowOnlineCount(context, enabled) }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.show_fullscreen_battery_level") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.BATTERY_STATUS),
                title = playbackSettingTitle("playback.show_fullscreen_battery_level", context),
                subtitle = stringResource(R.string.pb_fs_battery_subtitle),
                checked = showFullscreenBatteryLevel,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setShowFullscreenBatteryLevel(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.show_fullscreen_time") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.TIME_STATUS),
                title = playbackSettingTitle("playback.show_fullscreen_time", context),
                subtitle = stringResource(R.string.pb_fs_time_subtitle),
                checked = showFullscreenTime,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setShowFullscreenTime(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.fullscreen_action_counts") {
                com.android.purebilibili.feature.settings.FullscreenActionCountPreference()
            }
        AppPreferenceDivider()
            SettingsItemAnchor("playback.show_fullscreen_action_items") {
                AppSwitchPreference(
                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYER_ACTIONS),
                title = playbackSettingTitle("playback.show_fullscreen_action_items", context),
                subtitle = if (showFullscreenActionItems) {
                    stringResource(R.string.pb_fs_action_on)
                } else {
                    stringResource(R.string.pb_fs_action_off)
                },
                checked = showFullscreenActionItems,
                onCheckedChange = {
                    scope.launch {
                        com.android.purebilibili.core.store.SettingsManager
                            .setShowFullscreenActionItems(context, it)
                    }
                },
                iconTint = AppContentColors.secondaryText()
            )
            }
    }

    fullscreenPreferenceGroup(PlaybackFullscreenGroup.PROGRESS) {
        val chapterDisplayMode by remember(context) { SettingsManager.getChapterDisplayMode(context) }
            .collectAsStateWithLifecycle(initialValue = ChapterDisplayMode.WITH_CONTROLS)
        val chapterBarPosition by remember(context) { SettingsManager.getChapterBarPosition(context) }
            .collectAsStateWithLifecycle(initialValue = ChapterBarPosition.BOTTOM)
        val bottomProgressBehavior by remember(context) { com.android.purebilibili.core.store.SettingsManager.getBottomProgressBehavior(context) }
            .collectAsStateWithLifecycle(initialValue = BottomProgressBehavior.ALWAYS_HIDE)
        val progressPeakDanmakuEnabled by remember(context) { SettingsManager.getProgressPeakDanmakuEnabled(context) }
            .collectAsStateWithLifecycle(initialValue = false)
        val progressFineScrubbingEnabled by remember(context) { SettingsManager.getProgressFineScrubbingEnabled(context) }
            .collectAsStateWithLifecycle(initialValue = true)
        val progressSnapAndOriginCancelEnabled by remember(context) { SettingsManager.getProgressSnapAndOriginCancelEnabled(context) }
            .collectAsStateWithLifecycle(initialValue = true)
        val progressRelativeDragEnabled by remember(context) { SettingsManager.getProgressRelativeDragEnabled(context) }
            .collectAsStateWithLifecycle(initialValue = false)

        PlayerProgressLayoutLivePreview(
            chapterDisplayMode = chapterDisplayMode,
            chapterBarPosition = chapterBarPosition,
            bottomProgressBehavior = bottomProgressBehavior,
            showPeakDanmakuCurve = progressPeakDanmakuEnabled,
        )
        AppPreferenceDivider()
        SettingsItemAnchor("playback.chapter_display_mode") {
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.CHAPTER_DISPLAY),
                title = playbackSettingTitle("playback.chapter_display_mode", context),
                subtitle = localizedChapterDisplayDescription(chapterDisplayMode),
                options = ChapterDisplayMode.entries.map { AppSegmentOption(it, localizedChapterDisplayLabel(it)) },
                selectedValue = chapterDisplayMode,
                onSelectionChange = { mode ->
                    scope.launch { SettingsManager.setChapterDisplayMode(context, mode) }
                },
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.chapter_bar_position") {
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PARTITION_RAIL_POSITION),
                title = stringResource(R.string.pb_title_chapter_bar_position),
                enabled = chapterDisplayMode != ChapterDisplayMode.HIDDEN,
                subtitle = if (chapterDisplayMode == ChapterDisplayMode.HIDDEN) {
                    stringResource(R.string.pb_enum_chapter_hidden_desc)
                } else localizedChapterBarPositionDescription(chapterBarPosition),
                options = ChapterBarPosition.entries.map { AppSegmentOption(it, localizedChapterBarPositionLabel(it)) },
                selectedValue = chapterBarPosition,
                onSelectionChange = { position ->
                    scope.launch { SettingsManager.setChapterBarPosition(context, position) }
                },
            )
        }
        AppPreferenceDivider()
SettingsItemAnchor("playback.bottom_progress_behavior") {
        SettingsSingleChoicePreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.BOTTOM_PROGRESS),
            title = settingItemTitle("playback.bottom_progress_behavior", context),
            subtitle = localizedBottomProgressDescription(bottomProgressBehavior),
            options = listOf(
                AppSegmentOption(BottomProgressBehavior.ALWAYS_SHOW, stringResource(R.string.pb_bottom_prog_always_show)),
                AppSegmentOption(BottomProgressBehavior.ALWAYS_HIDE, stringResource(R.string.pb_bottom_prog_always_hide)),
                AppSegmentOption(BottomProgressBehavior.ONLY_SHOW_FULLSCREEN, stringResource(R.string.pb_bottom_prog_only_fs)),
                AppSegmentOption(BottomProgressBehavior.ONLY_HIDE_FULLSCREEN, stringResource(R.string.pb_bottom_prog_hide_fs))
            ),
            selectedValue = bottomProgressBehavior,
            onSelectionChange = { behavior ->
                scope.launch {
                    com.android.purebilibili.core.store.SettingsManager
                        .setBottomProgressBehavior(context, behavior)
                }
            }
        )
}
        AppPreferenceDivider()
        SettingsItemAnchor("playback.progress_peak_danmaku_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESS_PEAK_DANMAKU),
                title = playbackSettingTitle("playback.progress_peak_danmaku_enabled", context),
                subtitle = if (progressPeakDanmakuEnabled) {
                    stringResource(R.string.pb_peak_danmaku_on)
                } else {
                    stringResource(R.string.pb_peak_danmaku_off)
                },
                checked = progressPeakDanmakuEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        SettingsManager.setProgressPeakDanmakuEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.progress_fine_scrubbing_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESS_FINE_SCRUBBING),
                title = playbackSettingTitle("playback.progress_fine_scrubbing_enabled", context),
                subtitle = if (progressFineScrubbingEnabled) {
                    stringResource(R.string.pb_fine_scrub_on)
                } else {
                    stringResource(R.string.pb_fine_scrub_off)
                },
                checked = progressFineScrubbingEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        SettingsManager.setProgressFineScrubbingEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.progress_snap_and_origin_cancel_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESS_SNAP_CANCEL),
                title = playbackSettingTitle("playback.progress_snap_and_origin_cancel_enabled", context),
                subtitle = if (progressSnapAndOriginCancelEnabled) {
                    stringResource(R.string.pb_snap_origin_on)
                } else {
                    stringResource(R.string.pb_snap_origin_off)
                },
                checked = progressSnapAndOriginCancelEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        SettingsManager.setProgressSnapAndOriginCancelEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
        AppPreferenceDivider()
        SettingsItemAnchor("playback.progress_relative_drag_enabled") {
            AppSwitchPreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.PROGRESS_RELATIVE_DRAG),
                title = playbackSettingTitle("playback.progress_relative_drag_enabled", context),
                subtitle = if (progressRelativeDragEnabled) {
                    stringResource(R.string.pb_relative_drag_on)
                } else {
                    stringResource(R.string.pb_relative_drag_off)
                },
                checked = progressRelativeDragEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        SettingsManager.setProgressRelativeDragEnabled(context, enabled)
                    }
                },
                iconTint = AppContentColors.secondaryText(),
            )
        }
    }
}

@Composable
internal fun PlaybackDiagnosticsSection() {
    val context = LocalContext.current
    val playbackInsightScope = rememberCoroutineScope()
    val scope = playbackInsightScope
    val playerInsightMode by remember(context) { SettingsManager.getPlayerInsightMode(context) }
        .collectAsStateWithLifecycle(initialValue = remember(context) { SettingsManager.getPlayerInsightModeSync(context) })
    val playerDiagnosticLoggingEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getPlayerDiagnosticLoggingEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = DEFAULT_PLAYER_DIAGNOSTIC_LOGGING_ENABLED)
    val dashSegmentRequestsEnabled by remember(context) { com.android.purebilibili.core.store.SettingsManager.getDashSegmentRequestsEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = DEFAULT_DASH_SEGMENT_REQUESTS_ENABLED)
    val qualitySwitchFailureDialogEnabled by remember(context) { SettingsManager.getQualitySwitchFailureDialogEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = DEFAULT_QUALITY_SWITCH_FAILURE_DIALOG_ENABLED)
    val qualitySwitchFailureDialogOnceEnabled by remember(context) { SettingsManager.getQualitySwitchFailureDialogOnceEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = DEFAULT_QUALITY_SWITCH_FAILURE_DIALOG_ONCE_ENABLED)
    AppPreferenceGroup {
SettingsItemAnchor("playback.player_insight_mode") {
                            SettingsSingleChoicePreference(
                            icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYER_STATS),
                            title = settingItemTitle("playback.player_insight_mode", context),
                            subtitle = when (playerInsightMode) {
                                PlayerSettingsStore.PlayerInsightMode.OFF -> stringResource(R.string.pb_insight_off_desc)
                                PlayerSettingsStore.PlayerInsightMode.SMART -> stringResource(R.string.pb_insight_smart_desc)
                                PlayerSettingsStore.PlayerInsightMode.ALWAYS -> stringResource(R.string.pb_insight_always_desc)
                            },
                            options = listOf(
                                AppSegmentOption(PlayerSettingsStore.PlayerInsightMode.OFF, stringResource(R.string.pb_insight_off)),
                                AppSegmentOption(PlayerSettingsStore.PlayerInsightMode.SMART, stringResource(R.string.pb_insight_smart)),
                                AppSegmentOption(PlayerSettingsStore.PlayerInsightMode.ALWAYS, stringResource(R.string.pb_insight_always)),
                            ),
                            selectedValue = playerInsightMode,
                            onSelectionChange = { mode ->
                                playbackInsightScope.launch {
                                    SettingsManager.setPlayerInsightMode(context, mode)
                                }
                            },
                            iconTint = AppContentColors.secondaryText(),
                        )
}
                        AppPreferenceDivider()
                            SettingsItemAnchor("playback.player_diagnostic_logging_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.PLAYER_DIAGNOSTIC_LOGS),
                                title = playbackSettingTitle("playback.player_diagnostic_logging_enabled", context),
                                subtitle = stringResource(R.string.pb_diag_log_subtitle),
                                checked = playerDiagnosticLoggingEnabled,
                                onCheckedChange = {
                                    scope.launch {
                                        SettingsManager.setPlayerDiagnosticLoggingEnabled(context, it)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                            }
                        AppPreferenceDivider()
                            SettingsItemAnchor("playback.dash_segment_requests_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.SEGMENT_LOADING_COMPATIBILITY),
                                title = playbackSettingTitle("playback.dash_segment_requests_enabled", context),
                                subtitle = if (dashSegmentRequestsEnabled) {
                                    stringResource(R.string.pb_dash_seg_on)
                                } else {
                                    stringResource(R.string.pb_dash_seg_off)
                                },
                                checked = dashSegmentRequestsEnabled,
                                onCheckedChange = {
                                    scope.launch {
                                        SettingsManager.setDashSegmentRequestsEnabled(context, it)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                            }
                        AppPreferenceDivider()
                            SettingsItemAnchor("playback.quality_switch_failure_dialog_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.QUALITY_WARNING),
                                title = playbackSettingTitle("playback.quality_switch_failure_dialog_enabled", context),
                                subtitle = stringResource(R.string.pb_quality_fail_subtitle),
                                checked = qualitySwitchFailureDialogEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        SettingsManager.setQualitySwitchFailureDialogEnabled(context, enabled)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                            }
                        AppPreferenceDivider()
                            SettingsItemAnchor("playback.quality_switch_failure_dialog_once_enabled") {
                                AppSwitchPreference(
                                    icon = rememberSettingsSemanticIcon(SettingsIconRole.QUALITY_WARNING_ONCE),
                                title = playbackSettingTitle("playback.quality_switch_failure_dialog_once_enabled", context),
                            enabled = qualitySwitchFailureDialogEnabled,
                                subtitle = if (qualitySwitchFailureDialogEnabled) {
                                    stringResource(R.string.pb_quality_once_on)
                                } else {
                                    stringResource(R.string.pb_quality_once_off)
                                },
                                checked = qualitySwitchFailureDialogOnceEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        SettingsManager.setQualitySwitchFailureDialogOnceEnabled(context, enabled)
                                    }
                                },
                                iconTint = AppContentColors.secondaryText()
                            )
                            }
                    }
}

@Composable
private fun LongPressSpeedHintAppearancePreview(
    hintStyle: com.android.purebilibili.core.store.LongPressSpeedHintStyle,
    speed: Float,
    hintScale: Float,
    hintAlpha: Float,
) {
    val previewShape = AppShapes.container(ContainerLevel.Field)
    val stageGradient = remember {
        androidx.compose.ui.graphics.Brush.linearGradient(
            listOf(Color(0xFF1A2230), Color(0xFF283548), Color(0xFF18202C)),
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(previewShape)
            .background(stageGradient)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), previewShape),
        contentAlignment = Alignment.Center,
    ) {
        if (hintStyle == com.android.purebilibili.core.store.LongPressSpeedHintStyle.RING) {
            com.android.purebilibili.feature.video.ui.section.LongPressSpeedRingBadge(
                speed = speed,
                locked = false,
                isSlidingSpeed = false,
                scale = hintScale,
                alpha = hintAlpha,
                glass = false,
                reduceMotion = true,
                contentDescription = com.android.purebilibili.feature.video.ui.section
                    .formatLongPressSpeedLabel(speed),
            )
        } else {
            val pillShape = AppShapes.scaledContainer(ContainerLevel.Field, hintScale)
            val tint = Color.Black.copy(alpha = (hintAlpha * 1.12f).coerceIn(0.32f, 0.90f))
            AppSurface(
                shape = pillShape,
                color = tint,
                contentColor = Color.White,
                tonalElevation = 0.dp,
                modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), pillShape),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp * hintScale),
                    modifier = Modifier.padding(
                        horizontal = 10.dp * hintScale,
                        vertical = 6.dp * hintScale,
                    ),
                ) {
                    AppText(
                        text = stringResource(R.string.w10v_fast_playback),
                        maxLines = 1,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = MaterialTheme.typography.bodyMedium.fontSize * hintScale,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = Color.White.copy(alpha = 0.88f),
                    )
                    AppText(
                        text = com.android.purebilibili.feature.video.ui.section
                            .formatLongPressSpeedLabel(speed),
                        maxLines = 1,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = MaterialTheme.typography.bodyMedium.fontSize * hintScale,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun LongPressSlideSpeedLivePreview(
    mode: com.android.purebilibili.core.store.LongPressSpeedSlideMode,
    hintStyle: com.android.purebilibili.core.store.LongPressSpeedHintStyle =
        com.android.purebilibili.core.store.LongPressSpeedHintStyle.RING,
    hintAlpha: Float = 0.65f,
) {
    val enabled = mode != com.android.purebilibili.core.store.LongPressSpeedSlideMode.OFF
    val isContinuous = mode == com.android.purebilibili.core.store.LongPressSpeedSlideMode.CONTINUOUS
    androidx.compose.animation.AnimatedVisibility(visible = enabled) {
        val gate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
        val phaseState = remember { androidx.compose.animation.core.Animatable(0.35f) }
        var previewSpeed by remember(mode) { mutableFloatStateOf(2.0f) }
        LaunchedEffect(gate.active, mode) {
            if (!gate.active) {
                phaseState.snapTo(0.35f)
                previewSpeed = 2.0f
                return@LaunchedEffect
            }
            if (isContinuous) {
                val waypoints = listOf(2.0f, 3.4f, 4.6f, 2.3f, 0.8f, 1.5f)
                var idx = 0
                while (true) {
                    val next = waypoints[idx % waypoints.size]
                    idx += 1
                    val start = previewSpeed
                    val steps = kotlin.math.abs(kotlin.math.round((next - start) * 10f).toInt()).coerceAtLeast(1)
                    val targetFraction = ((next - 0.5f) / 4.5f).coerceIn(0f, 1f)
                    val startFraction = phaseState.value
                    for (step in 1..steps) {
                        val t = step.toFloat() / steps.toFloat()
                        val stepped = kotlin.math.round((start + (next - start) * t) * 10f) / 10f
                        previewSpeed = stepped.coerceIn(0.5f, 5.0f)
                        phaseState.animateTo(
                            targetValue = startFraction + (targetFraction - startFraction) * t,
                            animationSpec = androidx.compose.animation.core.tween(95),
                        )
                    }
                    kotlinx.coroutines.delay(420)
                }
            } else {
                val presetStops = listOf(2.0f, 3.0f, 5.0f, 2.5f, 1.5f, 0.5f, 1.25f)
                var idx = 0
                while (true) {
                    val target = presetStops[idx % presetStops.size]
                    idx += 1
                    previewSpeed = target
                    phaseState.animateTo(
                        targetValue = ((target - 0.5f) / 4.5f).coerceIn(0f, 1f),
                        animationSpec = androidx.compose.animation.core.spring(
                            dampingRatio = 0.78f,
                            stiffness = 380f,
                        ),
                    )
                    kotlinx.coroutines.delay(560)
                }
            }
        }
        val primary = MaterialTheme.colorScheme.primary
        val onPrimary = MaterialTheme.colorScheme.onPrimary
        val containerColor = AppSurfaceTokens.groupedListContainer()
        val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        val previewShape = AppShapes.container(ContainerLevel.Field)
        val scaleLabels = remember { listOf("0.5x", "1.5x", "2.5x", "4.0x", "5.0x") }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(gate.modifier)
                .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 12.dp)
                .clip(previewShape)
                .background(containerColor)
                .border(1.dp, borderColor, previewShape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stringResource(if (isContinuous) R.string.pb_speed_gesture_continuous else R.string.pb_speed_gesture_presets),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (hintStyle == com.android.purebilibili.core.store.LongPressSpeedHintStyle.RING) {
                        com.android.purebilibili.feature.video.ui.section.LongPressSpeedRingBadge(
                            speed = previewSpeed,
                            locked = false,
                            isSlidingSpeed = false,
                            scale = 0.82f,
                            alpha = hintAlpha,
                            glass = false,
                            reduceMotion = !gate.active,
                            contentDescription = com.android.purebilibili.feature.video.ui.section
                                .formatLongPressSpeedLabel(previewSpeed),
                        )
                    } else {
                        com.android.purebilibili.feature.video.ui.section.AnimatedBlurredSpeedText(
                            speed = previewSpeed,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = primary,
                        )
                    }
                }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val trackWidthPx = constraints.maxWidth.toFloat()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(primary.copy(alpha = 0.18f))
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val tickCount = if (isContinuous) 11 else 5
                        repeat(tickCount) {
                            Box(
                                modifier = Modifier
                                    .size(if (isContinuous) 4.dp else 6.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(primary.copy(alpha = if (isContinuous) 0.34f else 0.44f))
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                val maxTravelPx = (trackWidthPx - size.width).coerceAtLeast(0f)
                                translationX = phaseState.value.coerceIn(0f, 1f) * maxTravelPx
                            }
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(primary)
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        AppText(
                            text = stringResource(if (isContinuous) R.string.pb_speed_chip_continuous else R.string.pb_speed_chip_presets),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = onPrimary,
                            maxLines = 1,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    scaleLabels.forEach { label ->
                        AppText(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText().copy(alpha = 0.78f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicLyricsStyleLivePreview(style: SettingsManager.MusicLyricsUiStyle) {
    val gate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    val sweepState = remember { androidx.compose.animation.core.Animatable(0.55f) }
    LaunchedEffect(gate.active, style) {
        if (!gate.active) {
            sweepState.snapTo(0.65f)
            return@LaunchedEffect
        }
        while (true) {
            sweepState.snapTo(0f)
            sweepState.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(2200),
            )
            kotlinx.coroutines.delay(350)
        }
    }
    val isArc = style == SettingsManager.MusicLyricsUiStyle.ARC
    val isClassic = style == SettingsManager.MusicLyricsUiStyle.CLASSIC
    val previewBg = Color(0xFF151822)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(gate.modifier)
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .clip(AppShapes.container(ContainerLevel.Field))
            .background(previewBg)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    if (isArc) {
                        rotationY = 14f
                        cameraDistance = 12f * density
                    }
                },
            horizontalAlignment = if (isClassic) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppText(
                text = stringResource(R.string.pb_lyrics_prev),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.32f),
            )
            Box(
                modifier = Modifier.graphicsLayer {
                    if (!isClassic) {
                        translationY = -2.dp.toPx() * sweepState.value
                    }
                }
            ) {
                AppText(
                    text = when (style) {
                        SettingsManager.MusicLyricsUiStyle.CLASSIC -> stringResource(R.string.pb_lyrics_cur_classic)
                        SettingsManager.MusicLyricsUiStyle.IMMERSIVE -> stringResource(R.string.pb_lyrics_cur_immersive)
                        SettingsManager.MusicLyricsUiStyle.ARC -> stringResource(R.string.pb_lyrics_cur_arc)
                    },
                    style = if (isClassic) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.45f),
                )
                AppText(
                    text = when (style) {
                        SettingsManager.MusicLyricsUiStyle.CLASSIC -> stringResource(R.string.pb_lyrics_cur_classic)
                        SettingsManager.MusicLyricsUiStyle.IMMERSIVE -> stringResource(R.string.pb_lyrics_cur_immersive)
                        SettingsManager.MusicLyricsUiStyle.ARC -> stringResource(R.string.pb_lyrics_cur_arc)
                    },
                    style = if (isClassic) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    modifier = Modifier.graphicsLayer {
                        alpha = 0.55f + 0.45f * sweepState.value
                    },
                )
            }
            AppText(
                text = stringResource(R.string.pb_lyrics_next),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.32f),
            )
        }
    }
}

@Composable
private fun PlayerCollapsePreferences(
    mode: PortraitPlayerCollapseMode,
    onChange: (Boolean, PlayerCollapseRule) -> Unit,
) {
    PortraitPlayerCollapseLivePreview(mode)
    val options = PlayerCollapseRule.entries.map { AppSegmentOption(it, stringResource(it.labelRes)) }
    SettingsSingleChoicePreference(
        title = stringResource(R.string.pb_collapse_portrait),
        options = options,
        selectedValue = mode.portrait,
        onSelectionChange = { onChange(true, it) },
    )
    AppPreferenceDivider(startIndent = 16.dp)
    SettingsSingleChoicePreference(
        title = stringResource(R.string.pb_collapse_landscape),
        options = options,
        selectedValue = mode.landscape,
        onSelectionChange = { onChange(false, it) },
    )
}

@Composable
private fun PortraitPlayerCollapseLivePreview(mode: PortraitPlayerCollapseMode) {
    val animatesCollapse = mode != PortraitPlayerCollapseMode.OFF
    val gate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate()
    val animateActive = gate.active && animatesCollapse
    val collapseState = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(animateActive, mode) {
        if (!animateActive) {
            collapseState.snapTo(if (animatesCollapse) 0.7f else 0f)
            return@LaunchedEffect
        }
        while (true) {
            collapseState.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(900),
            )
            kotlinx.coroutines.delay(550)
            collapseState.animateTo(
                targetValue = 0f,
                animationSpec = androidx.compose.animation.core.tween(800),
            )
            kotlinx.coroutines.delay(550)
        }
    }
    val accent = AppContentColors.accent()
    val containerColor = AppSurfaceTokens.groupedListContainer()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(gate.modifier)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .clip(AppShapes.container(ContainerLevel.Field))
            .background(containerColor)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 微型手机示意图：上方视频区随评论上滑平滑缩小
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 68.dp)
                .clip(AppShapes.container(ContainerLevel.Tag))
                .background(Color(0xFF1A1D26))
                .padding(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .graphicsLayer {
                        val factor = 1f - 0.55f * collapseState.value
                        scaleY = factor
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                    }
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                    .background(accent.copy(alpha = 0.85f))
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = -12.dp.toPx() * collapseState.value
                    },
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color.White.copy(alpha = 0.55f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(5.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color.White.copy(alpha = 0.35f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(5.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color.White.copy(alpha = 0.25f))
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AppText(
                text = stringResource(R.string.pb_title_portrait_player_collapse_mode),
                style = com.android.purebilibili.core.ui.appSectionLabelTextStyle(),
                color = AppContentColors.primaryText(),
            )
            AppText(
                text = stringResource(
                    when {
                        !animatesCollapse -> R.string.pb_collapse_preview_off
                        !mode.allowsAutoPause -> R.string.pb_collapse_paused_hint
                        mode == PortraitPlayerCollapseMode.BOTH -> R.string.pb_collapse_both_hint
                        mode.portrait == PlayerCollapseRule.ALWAYS -> R.string.pb_collapse_hint
                        else -> R.string.pb_collapse_wide_hint
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}


@Composable
private fun localizedMiniPlayerLabel(mode: SettingsManager.MiniPlayerMode): String = when (mode) {
    SettingsManager.MiniPlayerMode.OFF -> stringResource(R.string.pb_enum_mini_off_label)
    SettingsManager.MiniPlayerMode.IN_APP_ONLY -> stringResource(R.string.pb_enum_mini_in_app_label)
    SettingsManager.MiniPlayerMode.SYSTEM_PIP -> stringResource(R.string.pb_enum_mini_pip_label)
    SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP -> stringResource(R.string.pb_enum_mini_both_label)
}

@Composable
private fun localizedMiniPlayerDescription(mode: SettingsManager.MiniPlayerMode): String = when (mode) {
    SettingsManager.MiniPlayerMode.OFF -> stringResource(R.string.pb_enum_mini_off_desc)
    SettingsManager.MiniPlayerMode.IN_APP_ONLY -> stringResource(R.string.pb_enum_mini_in_app_desc)
    SettingsManager.MiniPlayerMode.SYSTEM_PIP -> stringResource(R.string.pb_enum_mini_pip_desc)
    SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP -> stringResource(R.string.pb_enum_mini_both_desc)
}

@Composable
private fun localizedMediaButtonBehaviorDescription(
    behavior: com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior,
): String = when (behavior) {
    com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.QUEUE_TRACK ->
        stringResource(R.string.pb_enum_media_btn_queue_desc)
    com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.SMART_VIDEO_SEEK ->
        stringResource(R.string.pb_enum_media_btn_smart_desc)
    com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.SEEK_15S ->
        stringResource(R.string.pb_enum_media_btn_seek_desc)
}

@Composable
private fun localizedMusicThemeColorLabel(mode: com.android.purebilibili.core.store.MusicThemeColorMode): String =
    when (mode) {
        com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_COVER -> stringResource(R.string.pb_enum_theme_cover)
        com.android.purebilibili.core.store.MusicThemeColorMode.FOLLOW_APP_THEME -> stringResource(R.string.pb_enum_theme_app)
        com.android.purebilibili.core.store.MusicThemeColorMode.MIDNIGHT_BLUE -> stringResource(R.string.pb_enum_theme_blue)
        com.android.purebilibili.core.store.MusicThemeColorMode.SAKURA_ROSE -> stringResource(R.string.pb_enum_theme_sakura)
        com.android.purebilibili.core.store.MusicThemeColorMode.EMERALD_MIST -> stringResource(R.string.pb_enum_theme_emerald)
        com.android.purebilibili.core.store.MusicThemeColorMode.AMBER_GLOW -> stringResource(R.string.pb_enum_theme_amber)
        com.android.purebilibili.core.store.MusicThemeColorMode.VIOLET_DUSK -> stringResource(R.string.pb_enum_theme_violet)
        com.android.purebilibili.core.store.MusicThemeColorMode.OBSIDIAN_PURE -> stringResource(R.string.pb_enum_theme_obsidian)
        com.android.purebilibili.core.store.MusicThemeColorMode.CUSTOM -> stringResource(R.string.pb_enum_theme_custom)
    }

@Composable
private fun localizedArcTiltLabel(intensity: com.android.purebilibili.core.store.ArcLyricsTiltIntensity): String =
    when (intensity) {
        com.android.purebilibili.core.store.ArcLyricsTiltIntensity.SOFT -> stringResource(R.string.pb_enum_arc_tilt_soft)
        com.android.purebilibili.core.store.ArcLyricsTiltIntensity.STANDARD -> stringResource(R.string.pb_enum_arc_tilt_standard)
        com.android.purebilibili.core.store.ArcLyricsTiltIntensity.VIVID -> stringResource(R.string.pb_enum_arc_tilt_vivid)
    }

@Composable
private fun localizedArcCurveLabel(direction: com.android.purebilibili.core.store.ArcLyricsCurveDirection): String =
    when (direction) {
        com.android.purebilibili.core.store.ArcLyricsCurveDirection.LEFT -> stringResource(R.string.pb_enum_arc_curve_left)
        com.android.purebilibili.core.store.ArcLyricsCurveDirection.RIGHT -> stringResource(R.string.pb_enum_arc_curve_right)
    }

@Composable
private fun localizedDataSaverDescription(mode: SettingsManager.DataSaverMode): String = when (mode) {
    SettingsManager.DataSaverMode.OFF -> stringResource(R.string.pb_enum_data_saver_off_desc)
    SettingsManager.DataSaverMode.MOBILE_ONLY -> stringResource(R.string.pb_enum_data_saver_mobile_desc)
    SettingsManager.DataSaverMode.ALWAYS -> stringResource(R.string.pb_enum_data_saver_always_desc)
}

@Composable
private fun localizeQualityOptions(options: List<AppSegmentOption<Int>>): List<AppSegmentOption<Int>> =
    options.map { opt ->
        when (opt.value) {
            126 -> opt.copy(label = stringResource(R.string.pb_opt_quality_dolby_vision))
            else -> opt
        }
    }

@Composable
private fun localizeAudioQualityOptions(options: List<AppSegmentOption<Int>>): List<AppSegmentOption<Int>> =
    options.map { opt ->
        when (opt.value) {
            DEFAULT_AUDIO_QUALITY_FOLLOW_LAST -> opt.copy(label = stringResource(R.string.pb_opt_audio_follow_last))
            30251 -> opt.copy(label = stringResource(R.string.pb_opt_audio_hires))
            30250 -> opt.copy(label = stringResource(R.string.pb_opt_audio_dolby))
            else -> opt
        }
    }

@Composable
private fun localizeVideoTagSizeOptions(
    options: List<AppSegmentOption<AppTagChipSize>>,
): List<AppSegmentOption<AppTagChipSize>> = options.map { opt ->
    val label = when (opt.value) {
        AppTagChipSize.STANDARD -> stringResource(R.string.pb_opt_tag_standard)
        AppTagChipSize.COMPACT -> stringResource(R.string.pb_opt_tag_compact)
        AppTagChipSize.SMALL -> stringResource(R.string.pb_opt_tag_small)
    }
    opt.copy(label = label)
}

@Composable
private fun localizeTabletPanelWidthOptions(
    options: List<AppSegmentOption<com.android.purebilibili.core.store.TabletCommentPanelWidthPreset>>,
): List<AppSegmentOption<com.android.purebilibili.core.store.TabletCommentPanelWidthPreset>> = options.map { opt ->
    val label = when (opt.value) {
        com.android.purebilibili.core.store.TabletCommentPanelWidthPreset.COMPACT -> stringResource(R.string.pb_opt_width_compact)
        com.android.purebilibili.core.store.TabletCommentPanelWidthPreset.STANDARD -> stringResource(R.string.pb_opt_width_standard)
        com.android.purebilibili.core.store.TabletCommentPanelWidthPreset.WIDE -> stringResource(R.string.pb_opt_width_wide)
        com.android.purebilibili.core.store.TabletCommentPanelWidthPreset.ULTRA_WIDE -> stringResource(R.string.pb_opt_width_ultra_wide)
    }
    opt.copy(label = label)
}

@Composable
private fun localizeTabletSecondaryTabOptions(
    options: List<AppSegmentOption<com.android.purebilibili.core.store.TabletSecondaryDefaultTab>>,
): List<AppSegmentOption<com.android.purebilibili.core.store.TabletSecondaryDefaultTab>> = options.map { opt ->
    val label = when (opt.value) {
        com.android.purebilibili.core.store.TabletSecondaryDefaultTab.RELATED -> stringResource(R.string.pb_opt_tab_related)
        com.android.purebilibili.core.store.TabletSecondaryDefaultTab.COMMENTS -> stringResource(R.string.pb_opt_tab_comments)
    }
    opt.copy(label = label)
}

@Composable
private fun localizedFullscreenModeDescription(mode: com.android.purebilibili.core.store.FullscreenMode): String =
    when (mode) {
        com.android.purebilibili.core.store.FullscreenMode.AUTO -> stringResource(R.string.pb_opt_fs_desc_auto)
        com.android.purebilibili.core.store.FullscreenMode.NONE -> stringResource(R.string.pb_opt_fs_desc_none)
        com.android.purebilibili.core.store.FullscreenMode.VERTICAL -> stringResource(R.string.pb_opt_fs_desc_vertical)
        com.android.purebilibili.core.store.FullscreenMode.HORIZONTAL -> stringResource(R.string.pb_opt_fs_desc_horizontal)
    }

@Composable
private fun localizeFullscreenModeOptions(
    options: List<AppSegmentOption<com.android.purebilibili.core.store.FullscreenMode>>,
): List<AppSegmentOption<com.android.purebilibili.core.store.FullscreenMode>> = options.map { opt ->
    val label = when (opt.value) {
        com.android.purebilibili.core.store.FullscreenMode.AUTO -> stringResource(R.string.pb_opt_fs_auto)
        com.android.purebilibili.core.store.FullscreenMode.NONE -> stringResource(R.string.pb_opt_fs_none)
        com.android.purebilibili.core.store.FullscreenMode.VERTICAL -> stringResource(R.string.pb_opt_fs_vertical)
        com.android.purebilibili.core.store.FullscreenMode.HORIZONTAL -> stringResource(R.string.pb_opt_fs_horizontal)
    }
    opt.copy(label = label)
}

@Composable
private fun localizedFullscreenAspectRatioDescription(ratio: FullscreenAspectRatio): String = when (ratio) {
    FullscreenAspectRatio.FIT -> stringResource(R.string.pb_opt_ratio_desc_fit)
    FullscreenAspectRatio.FILL -> stringResource(R.string.pb_opt_ratio_desc_fill)
    FullscreenAspectRatio.RATIO_16_9 -> stringResource(R.string.pb_opt_ratio_desc_16_9)
    FullscreenAspectRatio.RATIO_4_3 -> stringResource(R.string.pb_opt_ratio_desc_4_3)
    FullscreenAspectRatio.STRETCH -> stringResource(R.string.pb_opt_ratio_desc_stretch)
    else -> ratio.description
}

@Composable
private fun localizeFullscreenAspectRatioOptions(
    options: List<AppSegmentOption<FullscreenAspectRatio>>,
): List<AppSegmentOption<FullscreenAspectRatio>> = options.map { opt ->
    when (opt.value) {
        FullscreenAspectRatio.FIT -> opt.copy(label = stringResource(R.string.pb_opt_ratio_fit))
        FullscreenAspectRatio.FILL -> opt.copy(label = stringResource(R.string.pb_opt_ratio_fill))
        FullscreenAspectRatio.STRETCH -> opt.copy(label = stringResource(R.string.pb_opt_ratio_stretch))
        else -> opt
    }
}

@Composable
private fun localizedAutoExitLabel(mode: com.android.purebilibili.core.store.AutoExitFullscreenMode): String =
    when (mode) {
        com.android.purebilibili.core.store.AutoExitFullscreenMode.OFF -> stringResource(R.string.pb_enum_auto_exit_off_label)
        com.android.purebilibili.core.store.AutoExitFullscreenMode.CURRENT_PART -> stringResource(R.string.pb_enum_auto_exit_cur_label)
        com.android.purebilibili.core.store.AutoExitFullscreenMode.ALL_PARTS -> stringResource(R.string.pb_enum_auto_exit_all_label)
    }

@Composable
private fun localizedAutoExitSubtitle(mode: com.android.purebilibili.core.store.AutoExitFullscreenMode): String =
    when (mode) {
        com.android.purebilibili.core.store.AutoExitFullscreenMode.OFF -> stringResource(R.string.pb_enum_auto_exit_off_sub)
        com.android.purebilibili.core.store.AutoExitFullscreenMode.CURRENT_PART -> stringResource(R.string.pb_enum_auto_exit_cur_sub)
        com.android.purebilibili.core.store.AutoExitFullscreenMode.ALL_PARTS -> stringResource(R.string.pb_enum_auto_exit_all_sub)
    }

@Composable
private fun localizedScreenshotGestureDescription(mode: AppScreenshotGestureMode): String = when (mode) {
    AppScreenshotGestureMode.TOP_RIGHT_TWO_FINGER_LONG_PRESS -> stringResource(R.string.pb_opt_shot_desc_top_right)
    AppScreenshotGestureMode.THREE_FINGER_SWIPE_DOWN -> stringResource(R.string.pb_opt_shot_desc_three_finger)
    AppScreenshotGestureMode.DISABLED -> stringResource(R.string.pb_opt_shot_desc_disabled)
}

@Composable
private fun localizeScreenshotGestureOptions(
    options: List<AppSegmentOption<AppScreenshotGestureMode>>,
): List<AppSegmentOption<AppScreenshotGestureMode>> = options.map { opt ->
    val label = when (opt.value) {
        AppScreenshotGestureMode.TOP_RIGHT_TWO_FINGER_LONG_PRESS -> stringResource(R.string.pb_opt_shot_top_right)
        AppScreenshotGestureMode.THREE_FINGER_SWIPE_DOWN -> stringResource(R.string.pb_opt_shot_three_finger)
        AppScreenshotGestureMode.DISABLED -> stringResource(R.string.pb_opt_shot_disabled)
    }
    opt.copy(label = label)
}

@Composable
private fun localizedScreenshotCaptureDescription(mode: AppScreenshotCaptureMode): String = when (mode) {
    AppScreenshotCaptureMode.FULL_WINDOW -> stringResource(R.string.pb_opt_cap_desc_full)
    AppScreenshotCaptureMode.SELECT_REGION -> stringResource(R.string.pb_opt_cap_desc_region)
}

@Composable
private fun localizeScreenshotCaptureOptions(
    options: List<AppSegmentOption<AppScreenshotCaptureMode>>,
): List<AppSegmentOption<AppScreenshotCaptureMode>> = options.map { opt ->
    val label = when (opt.value) {
        AppScreenshotCaptureMode.FULL_WINDOW -> stringResource(R.string.pb_opt_cap_full)
        AppScreenshotCaptureMode.SELECT_REGION -> stringResource(R.string.pb_opt_cap_region)
    }
    opt.copy(label = label)
}

@Composable
private fun localizedChapterDisplayLabel(mode: ChapterDisplayMode): String = when (mode) {
    ChapterDisplayMode.HIDDEN -> stringResource(R.string.pb_enum_chapter_hidden_label)
    ChapterDisplayMode.WITH_CONTROLS -> stringResource(R.string.pb_enum_chapter_controls_label)
    ChapterDisplayMode.PERSISTENT -> stringResource(R.string.pb_enum_chapter_persistent_label)
}

@Composable
private fun localizedChapterDisplayDescription(mode: ChapterDisplayMode): String = when (mode) {
    ChapterDisplayMode.HIDDEN -> stringResource(R.string.pb_enum_chapter_hidden_desc)
    ChapterDisplayMode.WITH_CONTROLS -> stringResource(R.string.pb_enum_chapter_controls_desc)
    ChapterDisplayMode.PERSISTENT -> stringResource(R.string.pb_enum_chapter_persistent_desc)
}

@Composable
private fun localizedChapterBarPositionLabel(position: ChapterBarPosition): String = when (position) {
    ChapterBarPosition.BOTTOM -> stringResource(R.string.pb_enum_chapter_pos_bottom_label)
    ChapterBarPosition.TOP -> stringResource(R.string.pb_enum_chapter_pos_top_label)
}

@Composable
private fun localizedChapterBarPositionDescription(position: ChapterBarPosition): String = when (position) {
    ChapterBarPosition.BOTTOM -> stringResource(R.string.pb_enum_chapter_pos_bottom_desc)
    ChapterBarPosition.TOP -> stringResource(R.string.pb_enum_chapter_pos_top_desc)
}

@Composable
private fun localizedBottomProgressDescription(mode: BottomProgressBehavior): String = when (mode) {
    BottomProgressBehavior.ALWAYS_SHOW -> stringResource(R.string.pb_enum_bottom_prog_show_desc)
    BottomProgressBehavior.ALWAYS_HIDE -> stringResource(R.string.pb_enum_bottom_prog_hide_desc)
    BottomProgressBehavior.ONLY_SHOW_FULLSCREEN -> stringResource(R.string.pb_enum_bottom_prog_fs_show_desc)
    BottomProgressBehavior.ONLY_HIDE_FULLSCREEN -> stringResource(R.string.pb_enum_bottom_prog_fs_hide_desc)
}

@Composable
private fun playbackOrderOptions(): List<AppSegmentOption<PlaybackCompletionBehavior>> = listOf(
    AppSegmentOption(PlaybackCompletionBehavior.STOP_AFTER_CURRENT, stringResource(R.string.pb_comp_stop)),
    AppSegmentOption(PlaybackCompletionBehavior.PLAY_IN_ORDER, stringResource(R.string.pb_comp_order)),
    AppSegmentOption(PlaybackCompletionBehavior.REPEAT_ONE, stringResource(R.string.pb_comp_repeat_one)),
    AppSegmentOption(PlaybackCompletionBehavior.LOOP_PLAYLIST, stringResource(R.string.pb_comp_loop_list)),
    AppSegmentOption(PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC, stringResource(R.string.pb_comp_auto))
)

@Composable
private fun TwoFingerSpeedPreferences(context: Context, scope: CoroutineScope) {
    val twoFingerVerticalSpeedEnabled by remember(context) {
        SettingsManager.getTwoFingerVerticalSpeedEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val twoFingerHorizontalSpeedEnabled by remember(context) {
        SettingsManager.getTwoFingerHorizontalSpeedEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val currentMode = resolveTwoFingerSpeedGestureMode(
        verticalEnabled = twoFingerVerticalSpeedEnabled,
        horizontalEnabled = twoFingerHorizontalSpeedEnabled,
    )
    val options = remember {
        TwoFingerSpeedGestureMode.entries.map { mode ->
            AppSegmentOption(mode, mode.label, description = mode.description)
        }
    }
    SettingsItemAnchor("playback.two_finger_vertical_speed_enabled") {
        SettingsItemAnchor("playback.two_finger_horizontal_speed_enabled") {
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.TWO_FINGER_VERTICAL_SPEED),
                title = "双指滑动调速",
                subtitle = currentMode.description,
                options = options,
                selectedValue = currentMode,
                onSelectionChange = { mode ->
                    scope.launch {
                        applyTwoFingerSpeedGestureMode(context, mode)
                    }
                },
            )
        }
    }
}

private data class PlaybackOrientationPreferences(
    val state: com.android.purebilibili.feature.settings.PlaybackOrientationSettingsState,
    val autoRotate: Boolean,
    val horizontalAdaptation: Boolean,
    val fullscreenMode: com.android.purebilibili.core.store.FullscreenMode,
)

@Composable
private fun playbackOrientationPreferences(context: Context): PlaybackOrientationPreferences {
    val display = LocalAppWindowAdaptiveInfo.current.displayContext
    val policy = LocalAppOrientationPolicy.current
    val autoRotate by remember(context) { SettingsManager.getAutoRotateEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    val horizontal by remember(context) { SettingsManager.getHorizontalAdaptationEnabled(context) }
        .collectAsStateWithLifecycle(initialValue = LocalWindowSizeClass.current.isTabletDevice || display.isKnownFoldableDevice)
    val mode by remember(context) { SettingsManager.getFullscreenMode(context) }
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.FullscreenMode.AUTO)
    return remember(display, policy, horizontal, autoRotate, mode) {
        PlaybackOrientationPreferences(
            resolvePlaybackOrientationSettingsState(display, policy, horizontal, autoRotate, mode),
            autoRotate, horizontal, mode,
        )
    }
}

@Composable
private fun VolumeGestureCapSettingsBlock(
    context: Context,
    scope: CoroutineScope,
    enabled: Boolean,
    maxPercent: Int,
    darkCapEnabled: Boolean,
    darkMaxPercent: Int,
) {
    val unlimitedLabel = stringResource(R.string.w20_pb_vol_cap_unlimited)
    val unlimitedOptDesc = stringResource(R.string.w20_pb_vol_cap_opt_unlimited_desc)
    val capOptions = listOf(100, 90, 80, 70, 60, 50, 40, 30, 20).map { pct ->
        AppSegmentOption(
            value = pct,
            label = if (pct >= 100) unlimitedLabel else "$pct%",
            description = if (pct >= 100) {
                unlimitedOptDesc
            } else {
                stringResource(R.string.w20_pb_vol_cap_opt_pct_desc_fmt, pct)
            },
        )
    }
    SettingsItemAnchor("playback.volume_gesture_max_percent") {
        SettingsSingleChoicePreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.SLIDE_VOLUME_BRIGHTNESS),
            title = playbackSettingTitle("playback.volume_gesture_max_percent", context),
            subtitle = when {
                !enabled -> stringResource(R.string.w20_pb_vol_cap_need_slide)
                maxPercent >= 100 -> stringResource(R.string.w20_pb_vol_cap_sub_unlimited)
                else -> stringResource(R.string.w20_pb_vol_cap_sub_pct_fmt, maxPercent)
            },
            options = capOptions,
            selectedValue = capOptions.minByOrNull { kotlin.math.abs(it.value - maxPercent) }?.value ?: 100,
            enabled = enabled,
            onSelectionChange = { selected ->
                scope.launch {
                    SettingsManager.setVolumeGestureMaxPercent(context, selected)
                }
            },
        )
    }
    AppPreferenceDivider()
    SettingsItemAnchor("playback.volume_gesture_dark_cap_enabled") {
        AppSwitchPreference(
            icon = rememberSettingsSemanticIcon(SettingsIconRole.SYSTEM_BRIGHTNESS),
            title = playbackSettingTitle("playback.volume_gesture_dark_cap_enabled", context),
            subtitle = when {
                !enabled -> stringResource(R.string.w20_pb_vol_cap_need_slide)
                darkCapEnabled -> stringResource(
                    R.string.w20_pb_vol_cap_dark_on_fmt,
                    if (darkMaxPercent >= 100) unlimitedLabel else "$darkMaxPercent%",
                )
                else -> stringResource(R.string.w20_pb_vol_cap_dark_off)
            },
            checked = darkCapEnabled,
            enabled = enabled,
            onCheckedChange = { checked ->
                scope.launch {
                    SettingsManager.setVolumeGestureDarkCapEnabled(context, checked)
                }
            },
            iconTint = AppContentColors.secondaryText(),
        )
    }
    if (darkCapEnabled) {
        AppPreferenceDivider()
        SettingsItemAnchor("playback.volume_gesture_dark_max_percent") {
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.SLIDE_VOLUME_BRIGHTNESS),
                title = playbackSettingTitle("playback.volume_gesture_dark_max_percent", context),
                subtitle = if (darkMaxPercent >= 100) {
                    stringResource(R.string.w20_pb_vol_cap_dark_val_unlimited)
                } else {
                    stringResource(R.string.w20_pb_vol_cap_dark_val_pct_fmt, darkMaxPercent)
                },
                options = capOptions,
                selectedValue = capOptions.minByOrNull { kotlin.math.abs(it.value - darkMaxPercent) }?.value ?: 50,
                enabled = enabled,
                onSelectionChange = { selected ->
                    scope.launch {
                        SettingsManager.setVolumeGestureDarkMaxPercent(context, selected)
                    }
                },
            )
        }
    }
}

@Composable
private fun DisableNowPlayingBarWithoutMiniPlayerDialog(
    onDismiss: () -> Unit,
    onSwitchToStopOnExit: () -> Unit,
    onDisableBarOnly: () -> Unit,
) {
    com.android.purebilibili.core.ui.AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            AppText(
                text = stringResource(R.string.w20_pb_no_ctrl_dlg_title),
                color = AppContentColors.primaryText(),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(
                    text = stringResource(R.string.w20_pb_no_ctrl_dlg_msg),
                    color = AppContentColors.secondaryText(),
                )
                com.android.purebilibili.core.ui.components.AppTextButton(
                    onClick = onDisableBarOnly,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    AppText(
                        stringResource(R.string.w20_pb_no_ctrl_keep_bg),
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
        },
        confirmButton = {
            com.android.purebilibili.core.ui.AppDialogAction(onClick = onSwitchToStopOnExit) {
                AppText(stringResource(R.string.w20_pb_no_ctrl_switch_stop))
            }
        },
        dismissButton = {
            com.android.purebilibili.core.ui.AppDialogAction(onClick = onDismiss) {
                AppText(stringResource(R.string.common_cancel), color = AppContentColors.secondaryText())
            }
        },
    )
}
