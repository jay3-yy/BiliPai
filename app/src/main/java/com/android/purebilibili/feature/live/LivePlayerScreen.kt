package com.android.purebilibili.feature.live

import com.android.purebilibili.data.repository.LiveDanmakuPermission
import androidx.lifecycle.LifecycleOwner
import android.app.Activity
import com.android.purebilibili.feature.video.screen.resolveSystemPlayerOrientationOverride
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.util.toUserFriendlyMessage

import com.android.purebilibili.core.player.isInMultiWindowPlaybackMode
import com.android.purebilibili.core.player.rememberIsInMultiWindowPlaybackMode
import com.android.purebilibili.core.player.withAppVideoDecoderDiagnostics
import com.android.purebilibili.core.player.withAppVideoDecoderPreference
import com.android.purebilibili.feature.video.state.applyAppPlaybackDefaults

import com.android.purebilibili.core.ui.components.appGlassMenuSource
import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.ui.graphics.Color

import com.android.purebilibili.core.ui.components.AppDurationPicker
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.feature.video.ui.components.resolvePlayerSleepTimerPresets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.SystemClock
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import com.android.purebilibili.core.ui.LocalNavigationBackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ForwardToInbox
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Share
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.ui.components.LocalAppBulletinController
import com.android.purebilibili.core.ui.components.showOrToast
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import com.android.purebilibili.feature.video.danmaku.rememberPlayerDanmakuTargetFrameRateHz
import com.android.purebilibili.feature.video.danmaku.shouldUseIndependentDanmakuSurface
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import com.android.purebilibili.core.ui.shouldKeepPlayerDanmakuWorkForReturn
import com.android.purebilibili.core.ui.shouldRunVisualWork
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import com.android.purebilibili.core.util.BilibiliNavigationTargetParser
import com.android.purebilibili.core.ui.common.AppSelectedTextAction
import com.android.purebilibili.core.util.AnalyticsHelper
import com.android.purebilibili.core.util.CrashReporter
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.tabletopUpperViewportLayout
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.data.repository.LiveRedPocketInfo
import com.android.purebilibili.feature.video.screen.findActivity
import com.android.purebilibili.feature.live.components.LiveChatInputBar
import com.android.purebilibili.feature.live.components.rememberLiveRoomMedalControl
import com.android.purebilibili.feature.live.components.LiveContributionRankSheet
import com.android.purebilibili.feature.live.components.LiveDmBlockSheet
import com.android.purebilibili.feature.live.components.LiveEmoticonPanel
import com.android.purebilibili.feature.live.components.LivePlayerSubtitle
import com.android.purebilibili.feature.live.components.LiveReportDialog
import com.android.purebilibili.feature.live.components.LiveSendDanmakuSheet
import com.android.purebilibili.feature.live.components.LiveStreamSourceSheet
import com.android.purebilibili.feature.live.components.LiveSuperChatSection
import com.android.purebilibili.feature.live.components.LiveSuperChatFlashOverlay
import com.android.purebilibili.feature.live.components.LiveSuperChatStrip
import com.android.purebilibili.feature.live.components.LocalLiveSuperChatSelectionActions
import com.android.purebilibili.feature.live.components.LiveShareToMessageSheet
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.shouldContinuePlaybackDuringPause
import com.android.purebilibili.feature.video.state.isPlaybackActiveForLifecycle
import com.android.purebilibili.feature.video.state.shouldResumeAfterLifecyclePause
import com.android.purebilibili.feature.video.ui.overlay.shouldRebindFullscreenSurfaceOnResume
import com.android.purebilibili.feature.video.ui.section.rebindPlayerSurfaceIfNeeded
import com.android.purebilibili.feature.video.ui.section.shouldKickPlaybackAfterSurfaceRecovery
import com.android.purebilibili.feature.video.ui.overlay.LiveDanmakuOverlay
import com.android.purebilibili.feature.video.ui.overlay.shouldKeepLiveDanmakuActiveInMultiWindow
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.player.PlayerKeyAction
import com.android.purebilibili.feature.video.player.resolvePlayerKeyAction
import com.android.purebilibili.feature.video.ui.components.createVideoPlayerView
import com.android.purebilibili.feature.video.ui.section.BasicDesktopPlayerContextMenu
import com.android.purebilibili.feature.video.ui.section.rememberVideoPlayerDesktopPointerState
import com.android.purebilibili.feature.video.ui.section.withBasicDesktopPlayerPointerInteractions
import com.android.purebilibili.feature.video.ui.section.PlayerPageBackdropCapture
import com.android.purebilibili.feature.video.ui.section.PlayerPageBackdropCaptureEffect
import com.android.purebilibili.feature.video.ui.section.PlayerSurfaceGlassLayer
import com.android.purebilibili.feature.video.ui.section.playerOutputViewport
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import com.android.purebilibili.core.ui.LocalSharedTransitionScope
import com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppIconStyle
import com.android.purebilibili.core.ui.LocalAppIconStyle
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSwitch
import com.android.purebilibili.core.ui.components.AppTextButton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.lifecycle.compose.currentStateAsState
import com.android.purebilibili.feature.video.playback.session.PlaybackWindowLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.util.localizedString

private const val TAG = "LivePlayerScreen"

@OptIn(UnstableApi::class, ExperimentalSharedTransitionApi::class)
@kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LivePlayerScreen(
    roomId: String,
    title: String,
    uname: String,
    onBack: () -> Unit,
    onUserClick: (Long) -> Unit,
    viewModel: LivePlayerViewModel = viewModel(),
    siteId: String = "bilibili",
    startFullscreen: Boolean = false,
    onOpenWeb: ((String) -> Unit)? = null,
    onSearchSelectedText: ((String) -> Unit)? = null,
    onOpenSelectedVideo: ((BilibiliNavigationTarget.Video) -> Unit)? = null,
    onSwitchLiveRoom: ((Long, String, String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val settingsStyle = LocalAppUiStyle.current
    val settingsIconStyle = LocalAppIconStyle.current
    LiveRoomTheme {
        com.android.purebilibili.core.ui.popup.AppGlassPopupHost(
            glassAvailable = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.popupGlassEnabled &&
                com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass(android.os.Build.VERSION.SDK_INT),
            tuning = com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig.current.tuning,
        ) {
            val config = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
            androidx.compose.runtime.CompositionLocalProvider(
                com.android.purebilibili.core.ui.LocalAppThemeConfig provides config.copy(liquidGlassEnabled = config.playerGlassEnabled),
                LocalLiveSuperChatSelectionActions provides { selection ->
                    buildList {
                        if (onOpenSelectedVideo != null) {
                            val video = BilibiliNavigationTargetParser.parse(selection) as? BilibiliNavigationTarget.Video
                            if (video != null) add(AppSelectedTextAction(context.getString(R.string.sm_live_action_video)) {
                                onOpenSelectedVideo(video)
                            })
                        }
                        if (onSearchSelectedText != null) {
                            add(AppSelectedTextAction(context.getString(R.string.common_search), onSearchSelectedText))
                        }
                    }
                },
            ) {
                LiveRoomScreen(
                    roomId, title, uname, onBack, onUserClick, viewModel, siteId, startFullscreen,
                    settingsStyle, settingsIconStyle, onOpenWeb, onSwitchLiveRoom,
                )
            }
        }
    }
}

@OptIn(UnstableApi::class, ExperimentalSharedTransitionApi::class)
@kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun LiveRoomScreen(
    roomId: String,
    title: String,
    uname: String,
    onBack: () -> Unit,
    onUserClick: (Long) -> Unit,
    viewModel: LivePlayerViewModel,
    siteId: String,
    startFullscreen: Boolean,
    settingsStyle: AppUiStyle,
    settingsIconStyle: AppIconStyle,
    onOpenWeb: ((String) -> Unit)?,
    onSwitchLiveRoom: ((Long, String, String) -> Unit)?,
) {
    val sharedSurfaceVisible = com.android.purebilibili.navigation3.LocalNavigationSharedSurfaceVisible.current
    val sharedTextureSurfaceVisible =
        com.android.purebilibili.navigation3.LocalNavigationSharedTextureSurfaceVisible.current
    val bilibiliRoomId = roomId.toLongOrNull() ?: 0L
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    // 📺 [新增] 获取小窗管理器
    val miniPlayerManager = remember { MiniPlayerManager.getInstance(context) }
    val configuration = LocalConfiguration.current
    val windowSizeClass = LocalWindowSizeClass.current
    val hingeAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val displayContext = hingeAdaptiveInfo.displayContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val liveSnackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val showLiveFeedback: (String) -> Unit = { feedbackMessage ->
        if (feedbackMessage.isNotBlank()) {
            coroutineScope.launch {
                liveSnackbarHostState.currentSnackbarData?.dismiss()
                liveSnackbarHostState.showSnackbar(
                    message = feedbackMessage,
                    duration = androidx.compose.material3.SnackbarDuration.Short,
                )
            }
        }
    }
    // Shared Element Transition Scopes
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val roomAccount by com.android.purebilibili.core.store.TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val canInteractWithRoom = (roomAccount.mid ?: 0L) > 0L
    val roomColorTokens = resolveLiveBiliPaiRoomColorTokens()

    val panels = key(roomId, siteId, roomAccount) { rememberLiveRoomPanels() }
    val liveDanmakuSettingsSource = com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
    val liveInteractionWindowSource = com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
    fun openDanmakuInput(showEmoticons: Boolean = false) {
        if (siteId == "bilibili" && !canInteractWithRoom) {
            showLiveFeedback(context.getString(R.string.sm_live_not_logged_in))
            return
        }
        panels.showEmoticonSheet = showEmoticons
        panels.showSendDanmakuSheet = true
    }
    var fullscreenRequested by rememberSaveable { mutableStateOf(startFullscreen) }
    var manualFullscreenRequested by rememberSaveable { mutableStateOf(startFullscreen) }
    var manualPortraitHoldActive by rememberSaveable { mutableStateOf(false) }
    var retainLandscapeFullscreen by rememberSaveable(roomId, siteId) { mutableStateOf(false) }
    val controls = rememberLiveRoomControlState(roomId, siteId)
    val playback = remember(roomId, siteId) { LivePlaybackSignals() }
    val chatState = key(roomId, siteId) { rememberLiveChatState() }
    val isPipRequestedState = remember { mutableStateOf(false) }
    var isPipRequested by isPipRequestedState
    val resumePlaybackOnForegroundState = remember { mutableStateOf(false) }
    var resumePlaybackOnForeground by resumePlaybackOnForegroundState
    val playerViewRefState = remember { mutableStateOf<PlayerView?>(null) }
    var playerViewRef by playerViewRefState
    var trackSelectionBeforeAudioOnly by remember { mutableStateOf<TrackSelectionParameters?>(null) }
    var shutdownAtMillis by rememberSaveable(roomId, siteId) { mutableStateOf<Long?>(null) }
    var shutdownMinutes by rememberSaveable(roomId, siteId) { mutableStateOf<Int?>(null) }
    var shutdownExitsApp by rememberSaveable(roomId, siteId) { mutableStateOf(false) }
    val showLivePipButton = remember(activity) {
        shouldShowLivePipButton(android.os.Build.VERSION.SDK_INT) &&
            activity?.packageManager?.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE) == true
    }
    var isInSystemPip by remember(activity) { mutableStateOf(activity?.isInPictureInPictureMode == true) }
    DisposableEffect(activity) {
        val host = activity as? androidx.activity.ComponentActivity
        val listener = androidx.core.util.Consumer<androidx.core.app.PictureInPictureModeChangedInfo> { info ->
            isInSystemPip = info.isInPictureInPictureMode
            isPipRequested = false
        }
        host?.addOnPictureInPictureModeChangedListener(listener)
        onDispose { host?.removeOnPictureInPictureModeChangedListener(listener) }
    }
    val pipPresentation = isInSystemPip || isPipRequested
    val successState = uiState as? LivePlayerState.Success
    val isLiveAudioOnly = successState?.isAudioOnly == true
    val switchingAudioOnly by viewModel.switchingAudioOnly.collectAsStateWithLifecycle()
    val canEnterLivePip = successState != null && !isLiveAudioOnly && !switchingAudioOnly
    val roomInfo = successState?.roomInfo ?: RoomInfo()
    val anchorInfo = successState?.anchorInfo ?: AnchorInfo()
    var medalRefreshTrigger by remember(roomId, siteId, roomAccount) { mutableIntStateOf(0) }
    var liveLikeBurstCount by remember(roomId, siteId, roomAccount) { mutableIntStateOf(0) }
    val medalContent = key(roomId, siteId, roomAccount, anchorInfo.uid) {
        if (siteId == "bilibili" && canInteractWithRoom && anchorInfo.uid > 0L) {
            rememberLiveRoomMedalControl(
                userId = roomAccount.mid ?: 0L,
                anchorId = anchorInfo.uid,
                panelVisibleState = panels.medalVisible,
                onUserClick = onUserClick,
                refreshTrigger = medalRefreshTrigger,
            )
        } else {
            null
        }
    }
    val isPortraitLive = shouldPresentLiveAsPortrait(
        isPortraitStream = roomInfo.isPortrait,
        fullscreenRequested = fullscreenRequested,
        retainLandscapeFullscreen = retainLandscapeFullscreen,
    )
    val liveRoomTitle = roomInfo.title.ifBlank { title }
    val liveCoverForUi = roomInfo.background.ifBlank { roomInfo.cover }
    val currentQualityDesc = successState
        ?.qualityList
        ?.find { it.qn == successState.currentQuality }
        ?.desc
        ?: context.getString(R.string.sm_live_quality_auto)

    // 直播布局只看当前可用窗口，分屏/自由窗口不会沿用物理平板布局。
    val isTablet = windowSizeClass.isTablet
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val isLiveActivityInMultiWindowMode = activity?.let {
        com.android.purebilibili.feature.video.screen.isActivityInMultiWindowOrFloatingMode(
            activity = it,
            displayContext = displayContext,
        )
    } ?: displayContext.isInMultiWindowMode
    val appOrientationPolicy = com.android.purebilibili.core.util.LocalAppOrientationPolicy.current
    val isLiveOrientationDriven =
        appOrientationPolicy != com.android.purebilibili.core.store.AppOrientationPolicy.LOCK_LANDSCAPE &&
            com.android.purebilibili.core.util.shouldUsePhonePlayerOrientation(displayContext) &&
            !displayContext.usesInWindowFullscreen
    val liveRequestedOrientationMode = resolveLiveRequestedOrientationMode(
        displayContext = displayContext,
        isFullscreen = fullscreenRequested,
        isPortraitLive = isPortraitLive,
        isInMultiWindowMode = isLiveActivityInMultiWindowMode,
        appOrientationPolicy = appOrientationPolicy,
    )
    val isFullscreen = shouldPresentLiveFullscreen(
        fullscreenRequested = fullscreenRequested,
        isLandscape = isLandscape,
        orientationMode = liveRequestedOrientationMode,
        waitForOrientationMatch = isLiveOrientationDriven,
    )
    LaunchedEffect(fullscreenRequested, isLandscape, liveRequestedOrientationMode, pipPresentation) {
        if (fullscreenRequested && isLandscape && !pipPresentation &&
            liveRequestedOrientationMode == LiveRequestedOrientationMode.SensorLandscape
        ) {
            retainLandscapeFullscreen = true
        }
    }
    val liveLayoutMode = resolveLiveRoomLayoutMode(
        isLandscape = isLandscape,
        isTablet = isTablet,
        isFullscreen = isFullscreen,
        isPortraitLive = isPortraitLive,
        hasObstructingHinge = hingeAdaptiveInfo.shouldAvoidHinge,
    )
    val liveVisualWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val preferences = rememberLiveRoomPreferences(roomId, siteId, isLandscape, isFullscreen)
    LivePreferenceEffects(preferences, viewModel)
    // 先请求目标方向，布局按真实窗口方向提交；竖向直播与窗口内全屏保持各自策略。
    fun toggleFullscreen() {
        val targetFullscreen = !fullscreenRequested
        if (!targetFullscreen) controls.interactionRequested = false
        manualFullscreenRequested = targetFullscreen
        manualPortraitHoldActive = !targetFullscreen && isLiveOrientationDriven && !isPortraitLive &&
            !isLiveActivityInMultiWindowMode
        val orientationMode = resolveLiveRequestedOrientationMode(
            displayContext = displayContext,
            isFullscreen = targetFullscreen,
            isPortraitLive = isPortraitLive,
            isInMultiWindowMode = isLiveActivityInMultiWindowMode,
            appOrientationPolicy = appOrientationPolicy,
        )
        retainLandscapeFullscreen = targetFullscreen &&
            orientationMode == LiveRequestedOrientationMode.SensorLandscape &&
            (roomInfo.isVideoOrientationConfirmed || isLandscape)
        val requestedOrientation = orientationMode.toActivityOrientation()
        val effectiveOrientation = if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
            com.android.purebilibili.feature.video.screen.resolveCurrentExactLandscapeOrientation(
                activity?.requestedOrientation
            ) ?: requestedOrientation
        } else {
            requestedOrientation
        }
        activity?.applyPlayerRequestedOrientation(
            requestedOrientation = effectiveOrientation,
            displayContext = displayContext,
        )
        fullscreenRequested = targetFullscreen
    }

    fun toggleLiveDanmaku() {
        val current = successState?.isDanmakuEnabled ?: preferences.enabled
        val next = !current
        viewModel.setDanmakuEnabled(next)
        coroutineScope.launch { SettingsManager.setLiveDanmakuEnabled(context, next) }
    }

    fun toggleLiveFollow() {
        if (siteId == "bilibili" && !canInteractWithRoom) {
            showLiveFeedback(context.getString(R.string.sm_live_not_logged_in))
            return
        }
        if (successState?.isFollowing == true) {
            panels.showUnfollowConfirmDialog = true
            return
        }
        viewModel.toggleFollow()
    }

    LaunchedEffect(roomId, preferences.enabled, successState?.playUrl) {
        if (successState != null) viewModel.setDanmakuEnabled(preferences.enabled)
    }

    fun exitLiveRoom() {
        // The visible back affordance means leave the room. Toggling fullscreen here first
        // briefly selects LandscapeSplit on tablets/foldables and exposes its chat column.
        // System back remains responsible for the conventional exit-fullscreen-first flow.
        // 导航层统一决定转入小窗或停播，按钮与系统返回使用同一退出策略。
        onBack()
    }

    val captureAndShareScreenshot = com.android.purebilibili.feature.video.ui.components.rememberVideoScreenshotAction()
    fun captureLiveScreenshot() {
        val playerView = playerViewRef
        if (playerView == null) {
            showLiveFeedback(context.getString(R.string.sm_live_screenshot_not_ready))
        } else {
            captureAndShareScreenshot(playerView, 0, 0, liveRoomTitle)
        }
    }

    fun copyLiveUrl() {
        val liveUrl = "https://live.bilibili.com/$roomId"
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.sm_live_room_link_label), liveUrl))
        showLiveFeedback(context.getString(R.string.sm_live_room_link_copied))
    }

    fun shareLiveUrl() {
        val liveUrl = "https://live.bilibili.com/$roomId"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, liveUrl)
        }
        context.startActivity(Intent.createChooser(sendIntent, context.getString(R.string.sm_live_share_room)))
    }

    fun openLiveUrl() {
        val liveUrl = "https://live.bilibili.com/$roomId"
        if (onOpenWeb != null) onOpenWeb(liveUrl)
        else context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(liveUrl)))
    }

    fun openBlockSettings() {
        if (canInteractWithRoom) panels.showBlockDialog = true
        else showLiveFeedback(context.getString(R.string.sm_live_not_logged_in))
    }

    fun openRedPocket(info: LiveRedPocketInfo) {
        val url = info.h5Url
        if (url.isBlank()) {
            showLiveFeedback(context.getString(R.string.sm_live_red_pocket_unavailable))
            return
        }
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    fun shareLiveToMessage() {
        panels.showShareMessageSheet = true
    }


    fun addLiveBlockKeyword(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isBlank()) return
        coroutineScope.launch {
            val scope = if (isLandscape) DanmakuSettingsScope.LANDSCAPE else DanmakuSettingsScope.PORTRAIT
            val currentRaw = SettingsManager.getDanmakuBlockRulesRaw(context, scope).first()
            val nextRaw = listOf(currentRaw, trimmed)
                .filter { it.isNotBlank() }
                .joinToString(separator = "\n")
            SettingsManager.setDanmakuBlockRulesRaw(context, nextRaw, scope)
            showLiveFeedback(context.getString(R.string.sm_live_block_word_added))
        }
    }

    fun enterLivePip() {
        if (!showLivePipButton || !canEnterLivePip || pipPresentation) return
        val hostActivity = activity ?: return
        try {
            isPipRequested = true
            miniPlayerManager.updatePlaybackRoutePipRequest(true)
            val sourceRatio = if (playback.videoSize.width > 0 && playback.videoSize.height > 0) {
                playback.videoSize.width * playback.videoSize.pixelWidthHeightRatio / playback.videoSize.height
            } else if (isPortraitLive) 9f / 16f else 16f / 9f
            val pipRatio = sourceRatio.coerceIn(1f / 2.39f, 2.39f)
            val paramsBuilder = android.app.PictureInPictureParams.Builder()
                .setAspectRatio(android.util.Rational((pipRatio * 10_000).roundToInt(), 10_000))
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                paramsBuilder.setSeamlessResizeEnabled(true)
            }
            if (hostActivity.enterPictureInPictureMode(paramsBuilder.build())) return
        } catch (e: RuntimeException) {
            Logger.w(TAG, "进入画中画失败", e)
        }
        isPipRequested = false
        miniPlayerManager.updatePlaybackRoutePipRequest(false)
        showLiveFeedback(context.getString(R.string.sm_live_pip_failed))
    }

    val likeBulletinController by rememberUpdatedState(
        LocalAppBulletinController.current.takeUnless { pipPresentation },
    )
    LiveRoomEventEffect(
        viewModel = viewModel,
        panels = panels,
        showLiveFeedback = showLiveFeedback,
        onDanmakuSent = { medalRefreshTrigger++ },
    ) { event ->
        likeBulletinController.showOrToast(
            context = context,
            message = event.message,
            tone = com.android.purebilibili.core.ui.components.AppBulletinTone.Success,
            compact = true,
            durationMs = 1_200L,
        )
    }

    // 全屏返回先恢复直播间布局。
    LocalNavigationBackHandler(enabled = fullscreenRequested) { toggleFullscreen() }

    DisposableEffect(roomId) {
        miniPlayerManager.resetNavigationFlag()
        CrashReporter.setLastScreen("live_player")
        CrashReporter.markLiveSessionStart(roomId = bilibiliRoomId, title = title, uname = uname)
        CrashReporter.markLivePlaybackStage("screen_enter")
        onDispose {
            CrashReporter.markLiveSessionEnd("screen_dispose")
        }
    }

    val assistLiveRoomId = successState?.roomInfo?.roomId?.takeIf { it > 0L } ?: bilibiliRoomId
    com.android.purebilibili.feature.video.assist.BindAssistPageContext(
        context = com.android.purebilibili.feature.video.assist.AssistPageContext.Live(
            roomId = assistLiveRoomId,
            siteId = siteId,
            title = successState?.roomInfo?.title?.takeIf { it.isNotBlank() } ?: title,
            hostName = anchorInfo.uname.takeIf { it.isNotBlank() } ?: uname,
            coverUrl = successState?.roomInfo?.cover,
        ),
    )

    val exoPlayer = rememberLivePlayer(roomId, miniPlayerManager)
    val backgroundSession = com.android.purebilibili.feature.video.player.rememberPlayerBackgroundPlaybackSession(exoPlayer, "live:$bilibiliRoomId")
    com.android.purebilibili.feature.video.screen.VideoDetailKeepScreenOnEffect(
        window = activity?.window,
        player = exoPlayer,
        enabled = !isLiveAudioOnly,
    )
    val liveHdrSurfaceRequired = com.android.purebilibili.feature.video.ui.components.rememberVideoSurfaceHdrRequired(exoPlayer)
    // 横竖屏播放器共用玻璃采样；关闭玻璃后不改变原生控件布局。
    val liveGlassRuntimeSupported =
        com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass(android.os.Build.VERSION.SDK_INT) &&
            !liveHdrSurfaceRequired && !isLiveAudioOnly && !pipPresentation
    val livePageGlassSupported =
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled &&
            liveGlassRuntimeSupported
    val liveBackdropSupported =
        (com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled ||
            com.android.purebilibili.core.ui.LocalAppThemeConfig.current.popupGlassEnabled) &&
            liveGlassRuntimeSupported
    val liveHostLifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    LaunchedEffect(liveHostLifecycleState, pipPresentation, exoPlayer) {
        // 从系统小窗直接关闭时，页面已经暂停，需在窗口结束后重新应用后台播放开关。
        if (liveHostLifecycleState == Lifecycle.State.CREATED && !pipPresentation &&
            !miniPlayerManager.isMiniMode && !miniPlayerManager.shouldContinueBackgroundAudio() &&
            exoPlayer.playWhenReady
        ) {
            resumePlaybackOnForeground = true
            exoPlayer.pause()
            viewModel.setLivePlaybackRequested(false)
        }
    }
    val livePageActive = LocalVisualWorkAllowed.current
    val liveInMultiWindowPlayback = rememberIsInMultiWindowPlaybackMode() ||
        (isLiveActivityInMultiWindowMode && !pipPresentation)
    val liveDanmakuInVisibleMultiWindow = shouldKeepLiveDanmakuActiveInMultiWindow(
        pageActive = livePageActive,
        lifecycleState = liveHostLifecycleState,
        inMultiWindowPlayback = liveInMultiWindowPlayback,
    )
    val liveChatWorkActive = liveVisualWorkActive || liveDanmakuInVisibleMultiWindow
    val landscapeInteractionAvailable = isLandscape &&
        (isFullscreen || liveLayoutMode == LiveRoomLayoutMode.LandscapeOverlay)
    val landscapeInteractionVisible = controls.interactionRequested && landscapeInteractionAvailable &&
        liveChatWorkActive && !miniPlayerManager.isMiniMode && !pipPresentation &&
        controls.danmakuInteractive
    LocalNavigationBackHandler(enabled = landscapeInteractionVisible) { controls.interactionRequested = false }
    val liveNavigationScope = com.android.purebilibili.core.ui.LocalVideoDetailNavigationTransitionScope.current
    val keepLiveDanmakuForReturn = liveNavigationScope?.let {
        shouldKeepPlayerDanmakuWorkForReturn(it.gestureActive, it.isRemoving)
    } == true
    val liveTransitionCapturePaused by remember(liveNavigationScope) {
        derivedStateOf {
            liveNavigationScope?.let {
                it.isRunning || it.isRemoving || it.relativeDepth != 0f
            } == true
        }
    }
    val liveFreeDragRegion = com.android.purebilibili.navigation3.LocalVideoFreeDragRegionState.current
    val liveFreeDragNestedScrollObserver = remember(liveFreeDragRegion) {
        liveFreeDragRegion?.let {
            com.android.purebilibili.navigation3.createVideoFreeDragNestedScrollObserver(it)
        }
    }
    val hasContainerTransition = LocalLiveCardContainerActive.current
    val hasFreeDragDestination = liveFreeDragRegion != null
    val sessionTextureRequest = remember(
        roomId,
        siteId,
        hasFreeDragDestination,
        sharedTransitionScope != null,
        animatedVisibilityScope != null,
        hasContainerTransition,
    ) {
        hasFreeDragDestination || shouldUseTextureSurfaceForLivePlayer(
            hasSharedTransitionScope = sharedTransitionScope != null,
            hasAnimatedVisibilityScope = animatedVisibilityScope != null,
            hasContainerTransition = hasContainerTransition,
        )
    }
    val useTextureSurfaceForLivePlayer = com.android.purebilibili.feature.video.ui.section.shouldUsePlayerPageTexture(
        hdr = liveHdrSurfaceRequired,
        glassSupported = livePageGlassSupported,
        existingTextureRequest = sessionTextureRequest && !liveHdrSurfaceRequired,
    )
    val effectiveSharedSurfaceVisible =
        com.android.purebilibili.navigation3.resolveEffectiveSharedSurfaceVisible(
            sharedSurfaceVisible = sharedSurfaceVisible,
            sharedTextureSurfaceVisible = sharedTextureSurfaceVisible,
            useTextureSurface = useTextureSurfaceForLivePlayer && !isLiveAudioOnly,
            anime4kActive = false,
            firstFrameReady = playback.firstFrameReady,
        )
    val sharedLiveTextureState =
        com.android.purebilibili.navigation3.LocalNavigationSharedLiveTextureState.current
    val liveTextureMorphReady = !isFullscreen &&
        !pipPresentation &&
        !isLiveAudioOnly &&
        useTextureSurfaceForLivePlayer &&
        effectiveSharedSurfaceVisible &&
        playback.firstFrameReady
    SideEffect {
        sharedLiveTextureState?.active = liveTextureMorphReady
    }
    DisposableEffect(sharedLiveTextureState) {
        onDispose {
            sharedLiveTextureState?.active = false
        }
    }
    val livePlayerBackdrop = remember { PlayerPageBackdropCapture() }
    val glassMenuActive = com.android.purebilibili.core.ui.components.LocalAppGlassMenuActive.current
    PlayerPageBackdropCaptureEffect(
        capture = livePlayerBackdrop,
        glassSupported = liveBackdropSupported,
        visualWorkActive = liveVisualWorkActive,
        miniMode = miniPlayerManager.isMiniMode,
        overlaysSuppressed = liveTransitionCapturePaused || !effectiveSharedSurfaceVisible ||
            com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced(),
        requestCapture = { controls.backdropRequired || landscapeInteractionVisible || glassMenuActive },
        hasTextureView = { playerViewRef?.videoSurfaceView is android.view.TextureView },
        drawVideoDirectly = true,
    )

    val liveCover = roomInfo.cover.ifBlank { roomInfo.background }
    val liveTitle = liveRoomTitle
    LiveRoomAudioTimerAndNearbyEffects(
        context = context,
        activity = activity,
        exoPlayer = exoPlayer,
        viewModel = viewModel,
        miniPlayerManager = miniPlayerManager,
        playerViewRefProvider = { playerViewRef },
        isLiveAudioOnly = isLiveAudioOnly,
        trackSelectionBeforeAudioOnlyProvider = { trackSelectionBeforeAudioOnly },
        onTrackSelectionBeforeAudioOnlyChange = { trackSelectionBeforeAudioOnly = it },
        shutdownAtMillis = shutdownAtMillis,
        shutdownExitsApp = shutdownExitsApp,
        onShutdownTimerFired = {
            shutdownAtMillis = null
            shutdownMinutes = null
            resumePlaybackOnForeground = false
        },
        showLiveFeedback = showLiveFeedback,
        bilibiliRoomId = bilibiliRoomId,
        liveTitle = liveTitle,
        liveCover = liveCover,
        uname = uname,
        siteId = siteId,
        successState = successState,
        liveDanmakuEnabledPreference = preferences.enabled,
        currentQualityDesc = currentQualityDesc,
    )

    LiveRoomPlaybackEffects(
        exoPlayer, viewModel, miniPlayerManager, playback, playerViewRefState,
        livePlayerBackdrop, liveHdrSurfaceRequired, successState, roomId, siteId,
        title, uname, fullscreenRequested, ::toggleFullscreen,
    )

    LivePlaybackWindowLifecycleEffect(
        lifecycleOwner = lifecycleOwner,
        activity = activity,
        exoPlayer = exoPlayer,
        miniPlayerManager = miniPlayerManager,
        viewModel = viewModel,
        isLiveAudioOnly = isLiveAudioOnly,
        bilibiliRoomId = bilibiliRoomId,
        fullscreenRequested = { fullscreenRequested },
        isPipRequestedState = isPipRequestedState,
        resumePlaybackOnForegroundState = resumePlaybackOnForegroundState,
        playerViewRefState = playerViewRefState,
    )

    LiveRoomSystemBars(activity, isLandscape, liveLayoutMode, isFullscreen)
    LiveRoomOrientationEffects(
        activity = activity,
        displayContext = displayContext,
        appOrientationPolicy = appOrientationPolicy,
        liveRequestedOrientationMode = liveRequestedOrientationMode,
        pipPresentation = pipPresentation,
        isPortraitLive = isPortraitLive,
        isScreenLocked = controls.locked,
        isLiveOrientationDriven = isLiveOrientationDriven,
        fullscreenRequested = fullscreenRequested,
        isFullscreen = isFullscreen,
        manualFullscreenRequested = manualFullscreenRequested,
        manualPortraitHoldActive = manualPortraitHoldActive,
        isLiveActivityInMultiWindowMode = isLiveActivityInMultiWindowMode,
        onReleaseManualPortraitHold = { manualPortraitHoldActive = false },
        onClearManualFullscreenRequest = { manualFullscreenRequested = false },
        onSensorEnterLandscape = { fullscreenRequested = true },
        onSensorExitToPortrait = {
            controls.interactionRequested = false
            retainLandscapeFullscreen = false
            fullscreenRequested = false
        },
    )

    // 布局结构
    val superChatOverlayEnabled = preferences.superChatEnabled && preferences.flashEnabled
    val showFullscreenSuperChat = shouldShowLiveSuperChatFlash(
        showMediaOverlays = isFullscreen && !pipPresentation && successState != null,
        isLandscape = isLandscape,
        isDanmakuEnabled = successState?.isDanmakuEnabled == true,
        flashEnabled = superChatOverlayEnabled,
    )
    val onSuperChatCountdownPauseChange: (LiveDanmakuItem, Boolean) -> Unit = { item, paused ->
        viewModel.setSuperChatMenuOpen(successState?.roomInfo?.roomId?.takeIf { it > 0L } ?: bilibiliRoomId, item.superChatId, paused)
    }
    val onSuperChatReport: (LiveDanmakuItem) -> Unit = { item ->
        if (canInteractWithRoom) panels.reportTarget = item
        else showLiveFeedback(context.getString(R.string.sm_live_not_logged_in))
    }
    // 弹幕是画面内容，打开菜单/弹层或在系统分屏/自由小窗可见时不因失焦暂停，进后台后停止。
    val liveDanmakuVisualWorkActive = {
        com.android.purebilibili.feature.video.ui.overlay.shouldRunLiveDanmakuRenderWork(
            pageActive = livePageActive,
            lifecycleState = liveHostLifecycleState,
            isInPipMode = pipPresentation,
            inMultiWindowPlayback = liveInMultiWindowPlayback,
            keepForReturn = keepLiveDanmakuForReturn,
        )
    }

    val superChatStrip: @Composable (Modifier) -> Unit = { modifier ->
        key(roomId, siteId) {
            LiveRoomUpdates(viewModel.superChatItems) { items ->
                LiveSuperChatStrip(
                    items = items,
                    persistent = preferences.persistent,
                    countdownEnabled = !miniPlayerManager.isMiniMode,
                    remainingSeconds = viewModel::superChatRemainingSeconds,
                    maxCardWidthDp = preferences.flashStyle.value.width,
                    opacity = preferences.flashStyle.value.opacity,
                    scale = preferences.flashStyle.value.scale,
                    onUserClick = onUserClick,
                    onReport = onSuperChatReport,
                    onCountdownPauseChange = onSuperChatCountdownPauseChange,
                    onDialogWindowChanged = panels::onSuperChatWindow,
                    modifier = modifier,
                )
            }
        }
    }

    val durationClock = rememberLiveDurationClock(roomInfo.liveStartTime, liveVisualWorkActive)
    val playerContent = @Composable {
        val liveDesktopPointerState = rememberVideoPlayerDesktopPointerState()
        LiveRoomPlayerFrame(
            controls = controls,
            panels = panels,
            liveFreeDragRegion = liveFreeDragRegion,
            background = roomColorTokens.baseBackgroundColor,
            liveDesktopPointerState = liveDesktopPointerState,
            exoPlayer = exoPlayer,
            isFullscreen = isFullscreen,
            pipPresentation = pipPresentation,
            landscapeInteractionVisible = landscapeInteractionVisible,
            transition = if (useTextureSurfaceForLivePlayer && sharedTransitionScope != null && animatedVisibilityScope != null) {
                with(sharedTransitionScope) {
                    Modifier.sharedElement(
                        sharedContentState = rememberSharedContentState(
                            key = com.android.purebilibili.core.ui.transition.liveCoverSharedElementKey(bilibiliRoomId),
                        ),
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
                }
            } else Modifier,
        ) {
            LiveRoomViewport(
                controls, playback, livePlayerBackdrop, exoPlayer, playerViewRefState,
                useTextureSurfaceForLivePlayer, isLiveAudioOnly, effectiveSharedSurfaceVisible,
                isFullscreen, pipPresentation, liveLayoutMode, liveCover,
            )

            LiveRoomDanmakuLayer(
                preferences, controls, playback, viewModel, exoPlayer, playerViewRefState,
                livePlayerBackdrop, "$siteId:$roomId", successState?.isDanmakuEnabled == true,
                isLiveAudioOnly, effectiveSharedSurfaceVisible, liveLayoutMode, isFullscreen, pipPresentation,
                liveDanmakuVisualWorkActive, liveVisualWorkActive, miniPlayerManager,
                useTextureSurfaceForLivePlayer, liveHdrSurfaceRequired, onUserClick,
                onReport = { item ->
                    if (canInteractWithRoom) panels.reportTarget = item
                    else showLiveFeedback(context.getString(R.string.sm_live_login_required))
                },
            )

            if (!pipPresentation) LiveRoomPlayerControls(
                controls = controls,
                panels = panels,
                viewModel = viewModel,
                exoPlayer = exoPlayer,
                mediaKey = "live:$siteId:$roomId",
                successState = successState,
                livePlayerBackdrop = livePlayerBackdrop,
                livePageGlassSupported = livePageGlassSupported,
                playback = playback,
                isFullscreen = isFullscreen,
                fullscreenRequested = fullscreenRequested,
                liveLayoutMode = liveLayoutMode,
                liveRoomTitle = liveRoomTitle,
                hostName = anchorInfo.uname.ifBlank { uname },
                durationClock = durationClock,
                currentQualityDesc = currentQualityDesc,
                liveDanmakuSettingsSource = liveDanmakuSettingsSource,
                liveInteractionWindowSource = liveInteractionWindowSource,
                landscapeInteractionAvailable = landscapeInteractionAvailable,
                landscapeInteractionVisible = landscapeInteractionVisible,
                switchingAudioOnly = switchingAudioOnly,
                backgroundSession = backgroundSession,
                showLiveFeedback = showLiveFeedback,
                roomScope = coroutineScope,
                showLivePipButton = showLivePipButton,
                canEnterLivePip = canEnterLivePip,
                showFollowButton = siteId == "bilibili" && anchorInfo.uid > 0L,
                isFollowing = successState?.isFollowing == true,
                onToggleFollow = ::toggleLiveFollow,
                onOpenMoreRooms = if (siteId == "bilibili" && onSwitchLiveRoom != null) {
                    { panels.showMoreRoomsSheet = true }
                } else null,
                shareLiveUrl = ::shareLiveUrl,
                toggleFullscreen = ::toggleFullscreen,
                exitLiveRoom = ::exitLiveRoom,
                toggleLiveDanmaku = ::toggleLiveDanmaku,
                openBlockSettings = ::openBlockSettings,
                openDanmakuInput = { openDanmakuInput() },
                enterLivePip = ::enterLivePip,
                captureLiveScreenshot = ::captureLiveScreenshot,
            )

            if (showFullscreenSuperChat && isLandscape && controls.danmakuInteractive) {
                BoxWithConstraints(Modifier.matchParentSize().safeDrawingPadding()) {
                    superChatStrip(Modifier.padding(top = maxOf(72.dp, maxHeight * 0.34f)))
                }
            }

            BasicDesktopPlayerContextMenu(
                pointerState = liveDesktopPointerState,
                isPlaying = playback.playWhenReady,
                isFullscreen = isFullscreen,
                danmakuEnabled = successState?.isDanmakuEnabled ?: true,
                onTogglePlayPause = {
                    if (exoPlayer.playWhenReady) exoPlayer.pause() else exoPlayer.play()
                },
                onToggleFullscreen = { toggleFullscreen() },
                onToggleDanmaku = { toggleLiveDanmaku() },
                onPipClick = if (canEnterLivePip && !pipPresentation) ({ enterLivePip() }) else null,
                onScreenshotClick = { captureLiveScreenshot() },
                copyLinkLabel = liveRoomTitle,
                copyLinkUrlProvider = {
                    if (bilibiliRoomId > 0L) "https://live.bilibili.com/$bilibiliRoomId" else null
                },
                onCopyLinkFeedback = showLiveFeedback,
            )

            LivePlaybackStatus(exoPlayer, uiState, roomColorTokens, viewModel::retry)
        }
    }

    val interactionInput: @Composable () -> Unit = {
        LiveChatInputBar(
            compact = landscapeInteractionAvailable,
            isOverlay = true,
            isDanmakuEnabled = successState?.isDanmakuEnabled ?: true,
            onToggleDanmaku = { toggleLiveDanmaku() },
            onLike = { count ->
                viewModel.clickLike(count) {
                    // 点赞是点亮灰勋章的直接途径；提交成功后立刻回读房间勋章状态。
                    medalRefreshTrigger++
                }
            },
            onOpenEmote = { openDanmakuInput(showEmoticons = true) },
            onOpenSend = { openDanmakuInput() },
            selectedPage = chatState.selectedTab,
            showPageIndicator = preferences.superChatEnabled && preferences.panelEnabled,
            canLike = canInteractWithRoom,
            onLikeUnavailable = {
                likeBulletinController.showOrToast(context, context.getString(R.string.sm_live_not_logged_in))
            },
            medalContent = medalContent,
            onLikeCountChange = { count ->
                if (liveLikeBurstCount != count) liveLikeBurstCount = count
            },
        )
    }

    val interactionContent: @Composable (Boolean, Boolean) -> Unit = { isOverlay, includeFooter ->
        LivePrimaryInteractionPanel(
            compact = landscapeInteractionAvailable,
            isOverlay = isOverlay,
            selectedTab = chatState.selectedTab,
            showSuperChat = preferences.superChatEnabled && preferences.panelEnabled,
            superChats = viewModel.superChatItems,
            onSelectedTab = { chatState.selectedTab = it },
            chatContent = {
                LiveChatHistoryPane(
                    state = chatState,
                    viewModel = viewModel,
                    preferences = preferences,
                    panels = panels,
                    anchorUid = anchorInfo.uid,
                    canInteractWithRoom = canInteractWithRoom,
                    isOverlay = isOverlay,
                    compact = landscapeInteractionAvailable,
                    landscapeInteractionVisible = landscapeInteractionVisible,
                    active = liveChatWorkActive && !miniPlayerManager.isMiniMode && !pipPresentation &&
                        !isFullscreen && liveLayoutMode != LiveRoomLayoutMode.LandscapeOverlay,
                    onUserClick = onUserClick,
                    openDanmakuInput = { openDanmakuInput() },
                    addLiveBlockKeyword = ::addLiveBlockKeyword,
                    onChatMenuWindowChanged = panels::onChatMenuWindow,
                )
            },
            persistentFooter = if (includeFooter) interactionInput else null,
            superChatContent = {
                LiveRoomUpdates(viewModel.superChatItems, subscribed = chatState.selectedTab == 1) { superChatItems ->
                    LiveSuperChatSection(
                        items = superChatItems,
                        active = chatState.selectedTab == 1 && liveChatWorkActive &&
                            !isFullscreen && liveLayoutMode != LiveRoomLayoutMode.LandscapeOverlay &&
                            (!landscapeInteractionAvailable || !chatState.collapsed),
                        listState = chatState.superChats,
                        onCountdownPauseChange = onSuperChatCountdownPauseChange,
                        persistent = preferences.persistent,
                        modifier = Modifier.fillMaxSize(),
                        remainingSeconds = viewModel::superChatRemainingSeconds,
                        onUserClick = onUserClick,
                        onReport = onSuperChatReport,
                    )
                }
            },
        )
    }

    val keyboardModifier = liveRoomKeyboardModifier(
        preferences = preferences,
        panels = panels,
        liveLayoutMode = liveLayoutMode,
        pipPresentation = pipPresentation,
        isFullscreen = isFullscreen,
        isScreenLocked = controls.locked,
        onToggleScreenLock = {
            if (isFullscreen || controls.locked) {
                controls.locked = !controls.locked
            }
        },
        exoPlayer = exoPlayer,
        toggleFullscreen = ::toggleFullscreen,
        toggleLiveDanmaku = ::toggleLiveDanmaku,
        captureLiveScreenshot = ::captureLiveScreenshot,
        onLike = { count ->
            viewModel.clickLike(count) {
                medalRefreshTrigger++
            }
        },
    )

    val roomAppBar: @Composable () -> Unit = {
        val barStats by viewModel.liveRoomStats.collectAsStateWithLifecycle()
        val topViewers by viewModel.topRankViewers.collectAsStateWithLifecycle()
        val barClock = durationClock.value
        val watchedDisplay = barStats.watchedText.ifBlank { roomInfo.watchedText }
        val onlineRankDisplay = barStats.onlineRankText.ifBlank { roomInfo.onlineRankText }
        val onlineCountBadge = barStats.onlineRankCountText.ifBlank {
            formatLiveViewerCount(roomInfo.online).takeUnless { it == "-" }.orEmpty()
        }
        val barDuration = remember(roomInfo.liveStartTime, barClock) {
            formatLiveDuration(roomInfo.liveStartTime, barClock)
        }
        val canOpenMoreRooms = siteId == "bilibili" && onSwitchLiveRoom != null
        val redPocket = successState?.redPocketInfo
        androidx.compose.runtime.CompositionLocalProvider(
            com.android.purebilibili.core.ui.components.LocalAppGlassMenuBackdrop provides
                livePlayerBackdrop.readyBackdrop,
        ) {
            LivePortraitOverlayAppBar(
                roomTitle = liveRoomTitle,
                anchorInfo = anchorInfo,
                watchedText = watchedDisplay,
                durationText = barDuration,
                showFollowButton = siteId == "bilibili" && anchorInfo.uid > 0L,
                isFollowing = successState?.isFollowing == true,
                onToggleFollow = ::toggleLiveFollow,
                inSplitSidebar = shouldPlaceLiveHeaderInSplitSidebar(liveLayoutMode, isFullscreen),
                showQuickChipsRow = shouldShowLiveQuickChipsRow(liveLayoutMode, isFullscreen),
                topRankViewers = if (siteId == "bilibili") topViewers else emptyList(),
                showRankShortcuts = siteId == "bilibili" && roomInfo.roomId > 0L && anchorInfo.uid > 0L,
                redPocketText = redPocket?.let { stringResource(R.string.w12_live_red_pocket) },
                onOpenRedPocket = redPocket?.let { info -> { openRedPocket(info) } },
                onOpenMoreRooms = if (canOpenMoreRooms) ({ panels.showMoreRoomsSheet = true }) else null,
                onBack = { exitLiveRoom() },
                onUserClick = onUserClick,
                onOpenFansPanel = if (siteId == "bilibili" && canInteractWithRoom &&
                    roomInfo.roomId > 0L && anchorInfo.uid > 0L
                ) {
                    {
                        val liveId = roomInfo.roomId
                        val anchorId = anchorInfo.uid
                        panels.fansPanelUrl = "https://live.bilibili.com/p/html/live-app-fanspanel/index.html" +
                            "?roomId=$liveId&anchorId=$anchorId&room_id=$liveId&anchor_id=$anchorId"
                    }
                } else {
                    null
                },
                onCopyLink = { copyLiveUrl() },
                onShare = { shareLiveUrl() },
                onShareToMessage = { shareLiveToMessage() },
                onOpenBrowser = { openLiveUrl() },
                onlineRankText = onlineRankDisplay,
                onlineCountBadge = onlineCountBadge,
                onOpenRank = { type ->
                    panels.contributionRankInitialType = type
                    panels.showContributionRankSheet = true
                },
            )
        }
    }

    LiveFreeDragCoordinator(
        liveFreeDragRegion, !isFullscreen && !pipPresentation && !isLandscape && !controls.locked,
        liveLayoutMode, panels,
    )

    // 统一容器承载直播布局和页面级浮层。
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (liveFreeDragNestedScrollObserver != null) {
                    Modifier.nestedScroll(liveFreeDragNestedScrollObserver)
                } else Modifier
            )
            .then(keyboardModifier)

    ) {
    LiveRoomLayout(
        mode = if (pipPresentation) LiveRoomLayoutMode.LandscapeOverlay else liveLayoutMode,
        isFullscreen = isFullscreen || pipPresentation,
        backgroundUrl = when (liveLayoutMode) {
            LiveRoomLayoutMode.PortraitPanel, LiveRoomLayoutMode.PortraitVerticalOverlay -> roomInfo.appBackground
            else -> roomInfo.background
        },
        coverUrl = liveCoverForUi,
        verticalControlsVisible = controls.visible && !controls.locked,
        hasObstructingHinge = hingeAdaptiveInfo.shouldAvoidHinge,
        modifier = Modifier.fillMaxSize(),
        header = roomAppBar,
        player = playerContent,
        interaction = interactionContent,
        inputFooter = interactionInput,
        superChat = if (!isFullscreen && !pipPresentation &&
            liveLayoutMode != LiveRoomLayoutMode.LandscapeOverlay &&
            successState != null && superChatOverlayEnabled
        ) {
            {
                val splitSidebar = shouldPlaceLiveHeaderInSplitSidebar(liveLayoutMode, isFullscreen)
                superChatStrip(
                    if (splitSidebar) Modifier
                    else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                )
            }
        } else null,
    )

    if (!pipPresentation && liveLikeBurstCount > 0) {
        val burstScale = remember { Animatable(0.84f) }
        val burstAlpha = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            burstAlpha.animateTo(1f, tween(durationMillis = 120))
        }
        LaunchedEffect(liveLikeBurstCount) {
            burstScale.snapTo(if (liveLikeBurstCount == 1) 0.84f else 1.14f)
            burstScale.animateTo(1f, tween(durationMillis = 140))
        }
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(120f),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = burstScale.value
                        scaleY = burstScale.value
                        alpha = burstAlpha.value
                    }
                    .background(
                        roomColorTokens.baseBackgroundColor.copy(alpha = 0.42f),
                        androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                    )
                    .padding(horizontal = 28.dp, vertical = 18.dp),
            ) {
                AppText(
                    text = "❤ x$liveLikeBurstCount",
                    style = MaterialTheme.typography.displaySmall,
                    color = androidx.compose.ui.graphics.Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (landscapeInteractionVisible) {
        com.android.purebilibili.feature.live.components.LiveLandscapeInteractionWindow(
            roomKey = "$siteId:$roomId",
            glass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.popupGlassEnabled,
            source = liveInteractionWindowSource,
            backdrop = livePlayerBackdrop.readyBackdrop,
            windowAlpha = preferences.interactionWindowAlpha,
            onCycleAlpha = {
                val nextAlpha = nextLiveInteractionWindowAlpha(preferences.interactionWindowAlpha)
                coroutineScope.launch {
                    withContext(NonCancellable) {
                        SettingsManager.setLiveInteractionWindowAlpha(context, nextAlpha)
                    }
                }
                showLiveFeedback(
                    context.getString(
                        R.string.w12_live_interact_win_alpha_state_fmt,
                        (nextAlpha * 100f).roundToInt(),
                    )
                )
            },
            onResetPositionFeedback = {
                showLiveFeedback(context.getString(R.string.w12_live_interact_win_reset_pos))
            },
            onClose = { controls.interactionRequested = false },
            modifier = Modifier.fillMaxSize(),
            onCollapsedChange = { chatState.collapsed = it },
            headerAction = {
                LiveRoomCountUpdates(viewModel.superChatItems) { superChatCount ->
                    if (preferences.superChatEnabled && preferences.panelEnabled &&
                        (superChatCount > 0 || chatState.selectedTab == 1)
                    ) {
                        AppTextButton(onClick = { chatState.selectedTab = if (chatState.selectedTab == 0) 1 else 0 }) {
                            AppText(
                                if (chatState.selectedTab == 1) stringResource(R.string.sm_live_danmaku_short) else stringResource(R.string.sm_live_sc_count, if (superChatCount > 99) "99+" else superChatCount.toString()),
                                maxLines = 1,
                            )
                        }
                    }
                }
            },
        ) { interactionContent(true, true) }
    }

    if (showFullscreenSuperChat && !isLandscape) {
        LiveFlashStyleContent(preferences.flashStyle) { style ->
            LiveSuperChatFlashOverlay(
                flashFlow = viewModel.superChatFlashFlow,
                onCountdownPauseChange = onSuperChatCountdownPauseChange,
                onUserClick = onUserClick,
                onReport = onSuperChatReport,
                persistUntilDismiss = preferences.persistent,
                maxWidthDp = style.width,
                opacity = style.opacity,
                cardScale = style.scale,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    LivePlaybackDialogs(
        viewModel = viewModel,
        exoPlayer = exoPlayer,
        isLandscape = isLandscape,
        showVolumeDialogState = panels.showVolumeDialogState,
        showPlaybackPreferencesState = panels.showPlaybackPreferencesState,
    )

    LiveDanmakuPreferencesDialog(
        context, coroutineScope, viewModel, preferences, panels, successState?.isDanmakuEnabled ?: true,
        settingsStyle, settingsIconStyle, liveDanmakuSettingsSource, livePlayerBackdrop,
        onToggleLiveDanmaku = { toggleLiveDanmaku() },
        onOpenBlockSettings = { openBlockSettings() },
        showLiveFeedback = showLiveFeedback,
    )
    LiveModerationDialogs(
        viewModel = viewModel,
        showBlockDialogState = panels.showBlockDialogState,
        reportTargetState = panels.reportTargetState,
        blockImageOnlyDanmaku = preferences.blockImages,
        onBlockImageOnlyDanmakuChange = { enabled ->
            viewModel.setBlockImageOnlyDanmaku(enabled)
            // 用户可能切换开关后立刻退出播放页；保存必须脱离 Compose scope 的取消链。
            coroutineScope.launch {
                withContext(NonCancellable) {
                    SettingsManager.setBlockLiveImageOnlyDanmaku(context, enabled)
                }
            }
        },
    )
    LiveRoomSheetDialogs(
        panels = panels,
        isLandscape = isLandscape,
        successState = successState,
        playback = playback,
        showLiveFeedback = showLiveFeedback,
        bilibiliRoomId = bilibiliRoomId,
        liveRoomTitle = liveRoomTitle,
        currentQualityDesc = currentQualityDesc,
        controls = controls,
        shutdownAtMillis = shutdownAtMillis,
        shutdownMinutes = shutdownMinutes,
        shutdownExitsApp = shutdownExitsApp,
        onShutdownExitsAppChange = { shutdownExitsApp = it },
        onApplyShutdownMinutes = { minutes ->
            shutdownMinutes = minutes.takeIf { it > 0 }
            shutdownAtMillis = shutdownMinutes?.let { SystemClock.elapsedRealtime() + it * 60_000L }
            panels.showShutdownTimerDialog = false
            val message = if (minutes == 0) {
                context.getString(R.string.sm_live_timer_cancelled)
            } else if (shutdownExitsApp) {
                context.getString(R.string.sm_live_timer_exit_app_in, minutes)
            } else {
                context.getString(R.string.sm_live_timer_pause_in, minutes)
            }
            showLiveFeedback(message)
        },
        anchorInfo = anchorInfo,
        roomInfo = roomInfo,
        onUserClick = onUserClick,
        onSwitchLiveRoom = onSwitchLiveRoom,
        onOnlineTopViewersLoaded = { items ->
            viewModel.updateTopRankViewers(roomInfo.roomId, anchorInfo.uid, items)
        },
        liveCoverForUi = liveCoverForUi,
    )

    LaunchedEffect(roomInfo.roomId, anchorInfo.uid, successState?.isFollowing) {
        if (panels.showUnfollowConfirmDialog && successState?.isFollowing != true) {
            panels.showUnfollowConfirmDialog = false
        }
    }
    if (panels.showUnfollowConfirmDialog) {
        val targetName = anchorInfo.uname.ifBlank { liveRoomTitle }
        com.android.purebilibili.core.ui.AppAlertDialog(
            onDismissRequest = { panels.showUnfollowConfirmDialog = false },
            title = { AppText(stringResource(R.string.w8s_unfollow_title)) },
            text = {
                AppText(
                    text = stringResource(R.string.w8s_unfollow_confirm_body, targetName),
                    color = com.android.purebilibili.core.ui.AppContentColors.secondaryText(),
                )
            },
            confirmButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    tone = com.android.purebilibili.core.ui.AppDialogActionTone.DESTRUCTIVE,
                    onClick = {
                        panels.showUnfollowConfirmDialog = false
                        if (successState?.isFollowing == true) {
                            viewModel.toggleFollow()
                        }
                    }
                ) {
                    AppText(
                        text = stringResource(R.string.w8s_unfollow_title),
                    )
                }
            },
            dismissButton = {
                com.android.purebilibili.core.ui.AppDialogAction(
                    onClick = { panels.showUnfollowConfirmDialog = false }
                ) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    LiveDanmakuInputSheetHost(
        viewModel = viewModel,
        danmakuPermission = successState?.danmakuPermission,
        medalContent = medalContent,
        showLiveFeedback = showLiveFeedback,
        showSendDanmakuSheetState = panels.showSendDanmakuSheetState,
        showEmoticonSheetState = panels.showEmoticonSheetState,
        danmakuDraftState = panels.danmakuDraftState,
    )

    LiveStreamSourceSheetHost(
        viewModel = viewModel,
        showLiveFeedback = showLiveFeedback,
        showStreamSourceSheetState = panels.showStreamSourceSheetState,
    )

    if (!pipPresentation) {
        com.android.purebilibili.core.ui.components.AppSnackbarHost(
            hostState = liveSnackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        )
    }
    }
}

@Composable
private fun LiveRoomAudioTimerAndNearbyEffects(
    context: android.content.Context,
    activity: android.app.Activity?,
    exoPlayer: ExoPlayer,
    viewModel: LivePlayerViewModel,
    miniPlayerManager: MiniPlayerManager,
    playerViewRefProvider: () -> PlayerView?,
    isLiveAudioOnly: Boolean,
    trackSelectionBeforeAudioOnlyProvider: () -> androidx.media3.common.TrackSelectionParameters?,
    onTrackSelectionBeforeAudioOnlyChange: (androidx.media3.common.TrackSelectionParameters?) -> Unit,
    shutdownAtMillis: Long?,
    shutdownExitsApp: Boolean,
    onShutdownTimerFired: () -> Unit,
    showLiveFeedback: (String) -> Unit,
    bilibiliRoomId: Long,
    liveTitle: String,
    liveCover: String,
    uname: String,
    siteId: String,
    successState: LivePlayerState.Success?,
    liveDanmakuEnabledPreference: Boolean,
    currentQualityDesc: String,
) {
    LaunchedEffect(exoPlayer, isLiveAudioOnly) {
        if (isLiveAudioOnly) {
            if (trackSelectionBeforeAudioOnlyProvider() == null) {
                onTrackSelectionBeforeAudioOnlyChange(exoPlayer.trackSelectionParameters)
            }
            exoPlayer.trackSelectionParameters = resolveLiveTrackSelectionParametersForAudioOnly(
                currentTrackSelectionParameters = exoPlayer.trackSelectionParameters,
                isAudioOnly = true,
            )
            exoPlayer.clearVideoSurface()
            playerViewRefProvider()?.player = null
            CrashReporter.markLivePlaybackStage("audio_only_video_disabled")
        } else {
            trackSelectionBeforeAudioOnlyProvider()?.let { originalParams ->
                exoPlayer.trackSelectionParameters = originalParams
                onTrackSelectionBeforeAudioOnlyChange(null)
                CrashReporter.markLivePlaybackStage("audio_only_video_restored")
            }
            playerViewRefProvider()?.player = exoPlayer
        }
    }

    LaunchedEffect(shutdownAtMillis, exoPlayer) {
        val target = shutdownAtMillis ?: return@LaunchedEffect
        delay((target - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
        if (shutdownAtMillis != target) return@LaunchedEffect
        onShutdownTimerFired()
        exoPlayer.pause()
        viewModel.setLivePlaybackRequested(false)
        if (shutdownExitsApp) {
            miniPlayerManager.markLeavingByNavigation(forceStop = true)
            activity?.finishAffinity()
        } else {
            showLiveFeedback(context.getString(R.string.sm_live_timer_paused_toast))
        }
    }

    LaunchedEffect(exoPlayer, liveCover, liveTitle, uname) {
        miniPlayerManager.setLiveInfo(
            roomId = bilibiliRoomId,
            title = liveTitle,
            cover = liveCover,
            uname = uname,
            externalPlayer = exoPlayer,
        )
    }

    val nearbyLiveQualityId = successState?.currentQuality ?: 0
    val nearbyLiveDanmakuEnabled = successState?.isDanmakuEnabled ?: liveDanmakuEnabledPreference
    val nearbyLiveAvailableQualities = remember(successState?.qualityList) {
        successState?.qualityList?.map { it.qn }.orEmpty()
    }
    DisposableEffect(
        exoPlayer,
        bilibiliRoomId,
        liveTitle,
        uname,
        liveCover,
        siteId,
        nearbyLiveQualityId,
        currentQualityDesc,
        nearbyLiveDanmakuEnabled,
        nearbyLiveAvailableQualities,
    ) {
        if (siteId == "bilibili" && bilibiliRoomId > 0L) {
            com.android.purebilibili.feature.nearby.NearbyPlaybackBridge.bindLive(
                roomId = bilibiliRoomId,
                title = liveTitle,
                uname = uname,
                cover = liveCover,
                player = exoPlayer,
                qualityId = nearbyLiveQualityId,
                qualityLabel = currentQualityDesc.takeUnless { it == context.getString(R.string.sm_live_quality_auto) }.orEmpty(),
                danmakuEnabled = nearbyLiveDanmakuEnabled,
                availableQualityIds = nearbyLiveAvailableQualities,
                onChangeQuality = { viewModel.changeQuality(it) },
            )
        }
        onDispose {
            com.android.purebilibili.feature.nearby.NearbyPlaybackBridge.unbindLive(exoPlayer)
        }
    }
}

@Composable
private fun LiveDanmakuPreferencesDialog(
    context: Context,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    viewModel: LivePlayerViewModel,
    preferences: LiveRoomPreferences,
    panels: LiveRoomPanels,
    danmakuEnabled: Boolean,
    settingsStyle: AppUiStyle,
    settingsIconStyle: AppIconStyle,
    liveDanmakuSettingsSource: com.android.purebilibili.core.ui.components.AppGlassMenuSource,
    livePlayerBackdrop: PlayerPageBackdropCapture,
    onToggleLiveDanmaku: () -> Unit,
    onOpenBlockSettings: () -> Unit,
    showLiveFeedback: (String) -> Unit,
) {
    if (panels.showDanmakuSettingsDialog) {
        DisposableEffect(preferences) { onDispose { preferences.discardPreview() } }
        val liveDanmakuSettings = preferences.danmaku
        val onDismissDanmakuSettingsDialog = { panels.showDanmakuSettingsDialog = false }
        LiveDanmakuSettingsDialog(
            uiStyle = settingsStyle,
            iconStyle = settingsIconStyle,
            isFullscreen = preferences.isFullscreen,
            source = liveDanmakuSettingsSource,
            backdrop = livePlayerBackdrop.readyBackdrop,
            danmakuEnabled = danmakuEnabled,
            displayArea = liveDanmakuSettings.displayArea,
            normalFontScale = preferences.preview[LiveDanmakuStyleOption.NormalFontScale] ?: preferences.normal.fontScale,
            fullscreenFontScale = preferences.preview[LiveDanmakuStyleOption.FullscreenFontScale] ?: preferences.fullscreen.fontScale,
            advancedSettings = liveDanmakuSettings,
            opacity = liveDanmakuSettings.opacity,
            speed = liveDanmakuSettings.speed,
            allowScroll = liveDanmakuSettings.allowScroll,
            allowTop = liveDanmakuSettings.allowTop,
            allowBottom = liveDanmakuSettings.allowBottom,
            allowColorful = liveDanmakuSettings.allowColorful,
            mergeDuplicates = liveDanmakuSettings.mergeDuplicates,
            superChatEnabled = preferences.superChatEnabled,
            onSuperChatEnabledChange = { enabled ->
                coroutineScope.launch { SettingsManager.setLiveSuperChatEnabled(context, enabled) }
            },
            superChatPanelEnabled = preferences.panelEnabled,
            onToggleSuperChatPanel = {
                coroutineScope.launch { SettingsManager.setLiveSuperChatPanelEnabled(context, !preferences.panelEnabled) }
            },
            superChatFlashEnabled = preferences.flashEnabled,
            superChatPersistent = preferences.persistent,
            superChatMaxWidthDp = preferences.flashStyle.value.width,
            superChatOpacity = preferences.flashStyle.value.opacity,
            superChatScale = preferences.flashStyle.value.scale,
            keyboardControlsEnabled = preferences.keyboardEnabled,
            onToggleDanmaku = onToggleLiveDanmaku,
            onStylePreview = preferences::previewStyle,
            onStyleChanged = { option, value ->
                preferences.commitStyle(option, value, context, coroutineScope, showLiveFeedback)
            },
            onMassiveModeChanged = { value ->
                coroutineScope.launch { SettingsManager.setDanmakuMassiveMode(context, value, preferences.scope) }
            },
            onTextColorChanged = { color ->
                coroutineScope.launch { SettingsManager.setDanmakuTextColor(context, color, preferences.scope) }
            },
            onStaticToScrollChanged = { value ->
                coroutineScope.launch { SettingsManager.setDanmakuStaticToScroll(context, value, preferences.scope) }
            },
            onFixedVelocityChanged = { value ->
                coroutineScope.launch { SettingsManager.setDanmakuScrollFixedVelocity(context, value, preferences.scope) }
            },
            onToggleAllowScroll = {
                coroutineScope.launch {
                    SettingsManager.setDanmakuAllowScroll(context, !liveDanmakuSettings.allowScroll, preferences.scope)
                }
            },
            onToggleAllowTop = {
                coroutineScope.launch {
                    SettingsManager.setDanmakuAllowTop(context, !liveDanmakuSettings.allowTop, preferences.scope)
                }
            },
            onToggleAllowBottom = {
                coroutineScope.launch {
                    SettingsManager.setDanmakuAllowBottom(context, !liveDanmakuSettings.allowBottom, preferences.scope)
                }
            },
            onToggleAllowColorful = {
                coroutineScope.launch {
                    SettingsManager.setDanmakuAllowColorful(context, !liveDanmakuSettings.allowColorful, preferences.scope)
                }
            },
            onMergeDuplicatesChanged = { enabled ->
                coroutineScope.launch {
                    SettingsManager.setDanmakuMergeDuplicates(context, enabled, preferences.scope)
                }
            },
            onToggleSuperChatFlash = {
                coroutineScope.launch {
                    SettingsManager.setLiveSuperChatFlashEnabled(context, !preferences.flashEnabled)
                }
            },
            onToggleSuperChatPersistent = {
                viewModel.setSuperChatPersistence(!preferences.persistent)
                coroutineScope.launch {
                    SettingsManager.setLiveSuperChatPersistent(context, !preferences.persistent)
                }
            },
            onToggleKeyboardControls = {
                coroutineScope.launch {
                    SettingsManager.setLiveKeyboardControlsEnabled(context, !preferences.keyboardEnabled)
                }
            },
            onOpenBlock = {
                onDismissDanmakuSettingsDialog()
                onOpenBlockSettings()
            },
            onDismiss = onDismissDanmakuSettingsDialog,
        )
    }
}

@Composable
private fun LiveRoomSheetDialogs(
    panels: LiveRoomPanels,
    isLandscape: Boolean,
    successState: LivePlayerState.Success?,
    playback: LivePlaybackSignals,
    showLiveFeedback: (String) -> Unit,
    bilibiliRoomId: Long,
    liveRoomTitle: String,
    currentQualityDesc: String,
    controls: LiveRoomControlState,
    shutdownAtMillis: Long?,
    shutdownMinutes: Int?,
    shutdownExitsApp: Boolean,
    onShutdownExitsAppChange: (Boolean) -> Unit,
    onApplyShutdownMinutes: (Int) -> Unit,
    anchorInfo: AnchorInfo,
    roomInfo: RoomInfo,
    onUserClick: (Long) -> Unit,
    onSwitchLiveRoom: ((Long, String, String) -> Unit)?,
    onOnlineTopViewersLoaded: (List<com.android.purebilibili.data.model.response.LiveContributionRankItem>) -> Unit = {},
    liveCoverForUi: String,
) {
    if (panels.showPlayerInfoDialog) {
        LivePlayerInfoDialog(
            roomId = bilibiliRoomId,
            roomTitle = liveRoomTitle,
            currentQuality = currentQualityDesc,
            videoFit = localizedVideoAspectRatioLabel(controls.aspectRatio),
            isAudioOnly = successState?.isAudioOnly ?: false,
            isPlaying = playback.playing,
            playUrl = successState?.playUrl.orEmpty(),
            isLandscape = isLandscape,
            onDismiss = { panels.showPlayerInfoDialog = false },
        )
    }

    if (panels.showShutdownTimerDialog) {
        LiveShutdownTimerDialog(
            activeTargetMillis = shutdownAtMillis,
            selectedMinutes = shutdownMinutes,
            exitApp = shutdownExitsApp,
            isLandscape = isLandscape,
            onExitAppChange = onShutdownExitsAppChange,
            onSetMinutes = onApplyShutdownMinutes,
            onDismiss = { panels.showShutdownTimerDialog = false },
        )
    }

    if (panels.showContributionRankSheet) {
        LiveContributionRankSheet(
            roomTitle = liveRoomTitle,
            anchorInfo = anchorInfo,
            roomInfo = roomInfo,
            initialRankType = panels.contributionRankInitialType,
            onUserClick = onUserClick,
            onOnlineTopViewersLoaded = onOnlineTopViewersLoaded,
            onDismiss = { panels.showContributionRankSheet = false },
        )
    }

    if (panels.showMoreRoomsSheet && onSwitchLiveRoom != null) {
        com.android.purebilibili.feature.live.components.LiveMoreRoomsSheet(
            roomInfo = roomInfo,
            currentRoomId = roomInfo.roomId.takeIf { it > 0L } ?: bilibiliRoomId,
            onSelectRoom = { room ->
                onSwitchLiveRoom(room.roomid, room.title, room.uname)
            },
            onDismiss = { panels.showMoreRoomsSheet = false },
        )
    }

    panels.fansPanelUrl?.let { url ->
        com.android.purebilibili.feature.web.WebViewScreen(
            url = url,
            title = stringResource(R.string.sm_live_fans_club),
            onBack = { panels.fansPanelUrl = null },
            mobileUserAgent = true,
            sheetHeightFraction = 0.8f,
        )
    }

    if (panels.showShareMessageSheet) {
        LiveShareToMessageSheet(
            roomId = bilibiliRoomId,
            roomTitle = liveRoomTitle,
            cover = liveCoverForUi,
            author = anchorInfo.uname,
            authorId = anchorInfo.uid,
            onDismiss = { panels.showShareMessageSheet = false },
            onResult = { _, message -> showLiveFeedback(message) },
        )
    }
}

@Composable
private fun LivePortraitOverlayAppBar(
    roomTitle: String,
    anchorInfo: AnchorInfo,
    watchedText: String,
    durationText: String,
    showFollowButton: Boolean,
    isFollowing: Boolean,
    onToggleFollow: () -> Unit,
    inSplitSidebar: Boolean,
    showQuickChipsRow: Boolean,
    topRankViewers: List<com.android.purebilibili.data.model.response.LiveContributionRankItem>,
    showRankShortcuts: Boolean,
    redPocketText: String?,
    onOpenRedPocket: (() -> Unit)?,
    onOpenMoreRooms: (() -> Unit)?,
    onBack: () -> Unit,
    onUserClick: (Long) -> Unit,
    onOpenFansPanel: (() -> Unit)?,
    onCopyLink: () -> Unit,
    onShare: () -> Unit,
    onShareToMessage: () -> Unit,
    onOpenBrowser: () -> Unit,
    onlineRankText: String,
    onlineCountBadge: String,
    onOpenRank: (com.android.purebilibili.data.repository.LiveContributionRankType) -> Unit,
    modifier: Modifier = Modifier
) {
    val roomColorTokens = resolveLiveBiliPaiRoomColorTokens()
    val backIcon = rememberAppBackIcon()
    val glass = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val density = androidx.compose.ui.platform.LocalDensity.current
    val configuration = LocalConfiguration.current
    val audienceAvatarLimit = resolveLiveHeaderAudienceAvatarCount(
        widthDp = configuration.screenWidthDp.toFloat(),
        fontScale = density.fontScale,
        inSplitSidebar = inSplitSidebar,
    )
    val rankShownInQuickRow = showQuickChipsRow && showRankShortcuts
    val showAudienceAvatars = audienceAvatarLimit > 0 && topRankViewers.isNotEmpty()
    val moveMetaBelowHeader = showQuickChipsRow && (watchedText.isNotBlank() || durationText.isNotBlank())
    val outerModifier = modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .then(
            if (inSplitSidebar) Modifier
            else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        )
    val moreSource = com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
    Column(modifier = outerModifier) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (moveMetaBelowHeader) 50.dp else 56.dp)
            .padding(horizontal = if (inSplitSidebar) 8.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (inSplitSidebar) 6.dp else 4.dp),
    ) {
        if (!inSplitSidebar) {
            LiveRoomHeaderGlassButton(glass = glass) {
                AppIconButton(
                    onClick = onBack,
                    modifier = if (glass) Modifier.size(34.dp) else Modifier.width(40.dp).height(48.dp)
                ) {
                    AppIcon(
                        backIcon,
                        contentDescription = stringResource(R.string.common_back),
                        tint = roomColorTokens.inputOverlayColor
                    )
                }
            }
        }

        Row(
            modifier = Modifier.weight(1f).padding(horizontal = 2.dp)
                .clickable(enabled = anchorInfo.uid > 0L) { onUserClick(anchorInfo.uid) }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PageAwareAsyncImage(
                model = anchorInfo.face,
                contentDescription = stringResource(R.string.sm_live_streamer_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(if (inSplitSidebar) 32.dp else 34.dp).clip(CircleShape),
            )
            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppText(
                        anchorInfo.uname.ifBlank { roomTitle },
                        modifier = Modifier.weight(1f, fill = false),
                        color = LiveStatusPalette.MediaContent,
                        style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (!showAudienceAvatars && !rankShownInQuickRow && onlineRankText.isNotBlank()) {
                        com.android.purebilibili.core.ui.components.AppAnimatedCounterText(
                            text = onlineRankText,
                            modifier = Modifier.clickable {
                                onOpenRank(com.android.purebilibili.data.repository.LiveContributionRankType.ONLINE)
                            },
                            color = LiveStatusPalette.MediaContent,
                            style = MaterialTheme.typography.labelSmall,
                            identity = anchorInfo.uid,
                            tabularFigures = true,
                        )
                    }
                }
                if (!moveMetaBelowHeader) {
                    val subtitleColor = LiveStatusPalette.MediaContent.copy(alpha = 0.75f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (watchedText.isNotBlank()) {
                            com.android.purebilibili.core.ui.components.AppAnimatedCounterText(
                                text = watchedText,
                                color = subtitleColor,
                                style = MaterialTheme.typography.labelSmall,
                                identity = anchorInfo.uid,
                                tabularFigures = true,
                            )
                        }
                        if (durationText.isNotBlank()) {
                            AppText(
                                durationText,
                                modifier = Modifier.weight(1f),
                                color = subtitleColor,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        if (showFollowButton) {
            LiveFollowChip(
                isFollowing = isFollowing,
                onClick = onToggleFollow,
                compact = glass || inSplitSidebar || configuration.screenWidthDp < 420,
            )
        }
        if (showAudienceAvatars) {
            LiveHeaderAudiencePill(
                viewers = topRankViewers,
                avatarLimit = audienceAvatarLimit,
                onlineBadgeText = onlineCountBadge,
                onClick = { onOpenRank(com.android.purebilibili.data.repository.LiveContributionRankType.ONLINE) },
            )
        }
        LiveRoomHeaderGlassButton(
            glass = glass,
            modifier = if (glass) Modifier.appGlassMenuSource(moreSource) else Modifier,
        ) {
            val nearbyHandoff = com.android.purebilibili.feature.nearby.LocalNearbyHandoff.current
            AppWindowActionMenu(
                compact = glass,
                source = moreSource.takeIf { glass },
                sourceCapturedByParent = glass,
                anchorModifier = if (glass) Modifier.size(34.dp) else Modifier.width(40.dp).height(48.dp),
                modifier = if (glass) Modifier.size(34.dp) else Modifier.width(40.dp).height(48.dp),
                groups = listOf(
                    buildList {
                        if (nearbyHandoff != null && com.android.purebilibili.feature.nearby.NEARBY_HANDOFF_ENABLED) {
                            add(AppWindowAction(
                                label = com.android.purebilibili.feature.nearby.NEARBY_TITLE,
                                icon = Icons.Outlined.Devices,
                                onClick = nearbyHandoff.openDevices,
                            ))
                        }
                        if (onOpenMoreRooms != null) add(AppWindowAction(
                            label = stringResource(R.string.w12_live_more_rooms),
                            icon = Icons.Outlined.LiveTv,
                            onClick = onOpenMoreRooms,
                        ))
                        if (onOpenFansPanel != null) add(AppWindowAction(
                            label = stringResource(R.string.sm_live_fans_club),
                            icon = Icons.Outlined.Groups,
                            onClick = onOpenFansPanel,
                        ))
                        add(AppWindowAction(
                            label = stringResource(R.string.sm_live_copy_link),
                            icon = Icons.Outlined.ContentCopy,
                            onClick = onCopyLink,
                        ))
                        add(AppWindowAction(
                            label = stringResource(R.string.sm_live_share_room),
                            icon = Icons.Outlined.Share,
                            onClick = onShare,
                        ))
                        add(AppWindowAction(
                            label = stringResource(R.string.sm_live_open_in_browser),
                            icon = Icons.Outlined.OpenInBrowser,
                            onClick = onOpenBrowser,
                        ))
                        add(AppWindowAction(
                            label = stringResource(R.string.sm_live_share_to_chat),
                            icon = Icons.AutoMirrored.Outlined.ForwardToInbox,
                            onClick = onShareToMessage,
                        ))
                    },
                ),
            ) {
                AppIcon(
                    Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.sm_live_more_actions),
                    tint = roomColorTokens.inputOverlayColor
                )
            }
        }
    }
    if (showQuickChipsRow && (showRankShortcuts || onOpenMoreRooms != null || !redPocketText.isNullOrBlank() || moveMetaBelowHeader)) {
        LiveQuickChipsRow(
            showRankShortcuts = showRankShortcuts,
            showMoreRooms = onOpenMoreRooms != null,
            redPocketText = redPocketText,
            onlineCountBadge = if (!showAudienceAvatars) onlineCountBadge else "",
            metaContent = if (moveMetaBelowHeader) ({
                val subtitleColor = LiveStatusPalette.MediaContent.copy(alpha = 0.75f)
                if (watchedText.isNotBlank()) {
                    com.android.purebilibili.core.ui.components.AppAnimatedCounterText(
                        text = watchedText,
                        color = subtitleColor,
                        style = MaterialTheme.typography.labelSmall,
                        identity = anchorInfo.uid,
                        tabularFigures = true,
                    )
                }
                if (watchedText.isNotBlank() && durationText.isNotBlank()) {
                    AppText(
                        text = "·",
                        color = subtitleColor.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (durationText.isNotBlank()) {
                    AppText(
                        text = durationText,
                        modifier = Modifier.weight(1f, fill = false),
                        color = subtitleColor,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }) else null,
            onOpenRank = onOpenRank,
            onOpenRedPocket = onOpenRedPocket,
            onOpenMoreRooms = { onOpenMoreRooms?.invoke() },
        )
    }
    }
}

/** 顶栏只有两个操作键拥有玻璃表面，主播信息区不附加材质或形变。 */
@Composable
private fun LiveRoomHeaderGlassButton(
    glass: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!glass) {
        content()
        return
    }
    com.android.purebilibili.feature.home.components.BottomBarMatchedReusableLiquidDock(
        shape = CircleShape,
        modifier = modifier.size(34.dp),
        backdrop = LocalLiveRoomHeaderBackdrop.current,
        reuseEnabled = true,
        elasticFeedbackEnabled = true,
        useNeutralLiquidContainer = true,
        shellLensIntensity = com.android.purebilibili.feature.home.components.resolveFloatingDockGeometryScale(34f),
        captureShellForContent = false,
    ) {
        CompositionLocalProvider(
            com.android.purebilibili.core.ui.components.LocalAppIconButtonGlassSurfaceProvided provides true,
            com.android.purebilibili.core.ui.components.LocalAppTopBarIconDecorationEnabled provides false,
        ) { content() }
    }
}

@Composable
@kotlin.OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun LiveDanmakuSettingsDialog(
    uiStyle: AppUiStyle,
    iconStyle: AppIconStyle,
    isFullscreen: Boolean,
    source: com.android.purebilibili.core.ui.components.AppGlassMenuSource?,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    danmakuEnabled: Boolean,
    displayArea: Float,
    normalFontScale: Float,
    fullscreenFontScale: Float,
    advancedSettings: DanmakuSettings,
    opacity: Float,
    speed: Float,
    allowScroll: Boolean,
    allowTop: Boolean,
    allowBottom: Boolean,
    allowColorful: Boolean,
    mergeDuplicates: Boolean,
    superChatEnabled: Boolean,
    onSuperChatEnabledChange: (Boolean) -> Unit,
    superChatPanelEnabled: Boolean,
    onToggleSuperChatPanel: () -> Unit,
    superChatFlashEnabled: Boolean,
    superChatPersistent: Boolean,
    superChatMaxWidthDp: Int,
    superChatOpacity: Float,
    superChatScale: Float,
    keyboardControlsEnabled: Boolean,
    onToggleDanmaku: () -> Unit,
    onStylePreview: (LiveDanmakuStyleOption, Float) -> Unit,
    onStyleChanged: (LiveDanmakuStyleOption, Float) -> Unit,
    onTextColorChanged: (Int) -> Unit = {},
    onMassiveModeChanged: (Boolean) -> Unit,
    onStaticToScrollChanged: (Boolean) -> Unit,
    onFixedVelocityChanged: (Boolean) -> Unit,
    onToggleAllowScroll: () -> Unit,
    onToggleAllowTop: () -> Unit,
    onToggleAllowBottom: () -> Unit,
    onToggleAllowColorful: () -> Unit,
    onMergeDuplicatesChanged: (Boolean) -> Unit,
    onToggleSuperChatFlash: () -> Unit,
    onToggleSuperChatPersistent: () -> Unit,
    onToggleKeyboardControls: () -> Unit,
    onOpenBlock: () -> Unit,
    onDismiss: () -> Unit
) = LiveRoomTheme(uiStyle = uiStyle, iconStyle = iconStyle, popupBackdrop = backdrop) {
    var section by remember { mutableIntStateOf(0) }
    val configuration = LocalConfiguration.current
    val layoutPolicy = com.android.purebilibili.feature.video.ui.components.resolveDanmakuSettingsPanelLayoutPolicy(
        isFullscreen = isFullscreen,
        screenWidthDp = configuration.screenWidthDp,
        screenHeightDp = configuration.screenHeightDp,
    )
    com.android.purebilibili.feature.video.ui.components.DanmakuSettingsPanelHost(
        isFullscreen = isFullscreen,
        layoutPolicy = layoutPolicy,
        onDismiss = onDismiss,
        source = source,
        uiStyle = uiStyle,
    ) { requestDismiss ->
        com.android.purebilibili.feature.video.ui.components.DanmakuSettingsPanelFrame(
            layoutPolicy = layoutPolicy,
            containerColor = AppSurfaceTokens.surface(),
        ) {
            // 玻璃页在同一面板内进入和返回；原生材质保留分区栏。
            val glass = com.android.purebilibili.feature.video.ui.components.LocalPlayerGlassSettingsSurface.current
            val sectionScrollStates = List(3) { rememberScrollState() }
            com.android.purebilibili.feature.video.ui.components.DanmakuSettingsPanelBody(
                onDismiss = requestDismiss,
                title = if (glass) when (section) {
                    1 -> stringResource(R.string.sm_live_dm_title_adv)
                    2 -> stringResource(R.string.sm_live_dm_title_opts)
                    else -> stringResource(R.string.sm_live_dm_title_basic)
                } else stringResource(R.string.sm_live_dm_title_basic),
                onBack = if (glass && section != 0) ({ section = 0 }) else null,
                scrollState = sectionScrollStates[section],
                navigation = {
                    if (!glass) AppThemeAdaptiveTabRow(
                        options = listOf(stringResource(R.string.sm_live_dm_tab_basic), stringResource(R.string.sm_live_dm_tab_style), stringResource(R.string.sm_live_dm_tab_live)).mapIndexed { index, label -> AppSegmentOption(index, label) },
                        selectedValue = section,
                        onSelectionChange = { section = it },
                        role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        miuixBackdrop = if (glass) com.android.purebilibili.core.ui.components.LocalAppGlassMenuBackdrop.current else null,
                        liquidGlassAdaptIndicatorToLabel = !glass,
                    )
                },
            ) {
                when (section) {
                    0 -> {
                        LiveSettingSwitchRow(
                            title = stringResource(R.string.sm_live_dm_display_toggle),
                            checked = danmakuEnabled,
                            onCheckedChange = { onToggleDanmaku() }
                        )
                        LiveDanmakuAreaSelector(
                            currentArea = displayArea,
                            onPreview = { onStylePreview(LiveDanmakuStyleOption.DisplayArea, it) },
                            onAreaSelected = { onStyleChanged(LiveDanmakuStyleOption.DisplayArea, it) }
                        )
                        LiveDanmakuStyleSliderRow(
                            label = stringResource(R.string.sm_live_dm_normal_size),
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = normalFontScale,
                            valueRange = 0.5f..2.5f,
                            steps = 199,
                            defaultValue = DanmakuSettings().fontScale,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.NormalFontScale, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.NormalFontScale, it) }
                        )
                        LiveDanmakuStyleSliderRow(
                            label = stringResource(R.string.sm_live_dm_full_size),
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = fullscreenFontScale,
                            valueRange = 0.5f..2.5f,
                            steps = 199,
                            defaultValue = DanmakuSettings().fontScale,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.FullscreenFontScale, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.FullscreenFontScale, it) }
                        )
                        LiveDanmakuStyleSliderRow(
                            label = stringResource(R.string.sm_live_dm_opacity),
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = opacity,
                            valueRange = 0f..1f,
                            steps = 99,
                            defaultValue = DanmakuSettings().opacity,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.Opacity, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.Opacity, it) }
                        )
                        LiveDanmakuStyleSliderRow(
                            label = stringResource(R.string.sm_live_dm_speed),
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = speed,
                            valueRange = 0.5f..3.0f,
                            steps = 249,
                            defaultValue = DanmakuSettings().speed,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.Speed, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.Speed, it) }
                        )
                        AppText(stringResource(R.string.sm_live_dm_filter_type), style = com.android.purebilibili.core.ui.appSectionLabelTextStyle())
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.android.purebilibili.core.ui.components.AppFilterChip(!allowScroll, onToggleAllowScroll, label = { AppText(stringResource(R.string.sm_live_dm_scroll)) })
                            com.android.purebilibili.core.ui.components.AppFilterChip(!allowTop, onToggleAllowTop, label = { AppText(stringResource(R.string.sm_live_dm_top)) })
                            com.android.purebilibili.core.ui.components.AppFilterChip(!allowBottom, onToggleAllowBottom, label = { AppText(stringResource(R.string.sm_live_dm_bottom)) })
                            com.android.purebilibili.core.ui.components.AppFilterChip(!allowColorful, onToggleAllowColorful, label = { AppText(stringResource(R.string.sm_live_dm_color)) })
                        }
                        LiveSettingSwitchRow(
                            title = stringResource(R.string.vp_dm_merge_duplicates),
                            checked = mergeDuplicates,
                            onCheckedChange = onMergeDuplicatesChanged,
                        )
                    }
                    1 -> LiveDanmakuAdvancedSettings(
                        settings = advancedSettings,
                        scrollEnabled = false,
                        onStyleChanged = onStyleChanged,
                        onStylePreview = onStylePreview,
                        onTextColorChanged = onTextColorChanged,
                        onMassiveModeChanged = onMassiveModeChanged,
                        onStaticToScrollChanged = onStaticToScrollChanged,
                        onFixedVelocityChanged = onFixedVelocityChanged,
                    )
                    else -> {
                        if (glass) com.android.purebilibili.feature.video.ui.components.DanmakuSettingsSectionTitle(stringResource(R.string.sm_live_sc_section))
                        LiveSettingSwitchRow(
                            title = stringResource(R.string.sm_live_sc_show),
                            checked = superChatEnabled,
                            onCheckedChange = onSuperChatEnabledChange,
                        )
                        LiveSettingSwitchRow(
                            title = stringResource(R.string.sm_live_sc_chat_tab),
                            checked = superChatPanelEnabled,
                            onCheckedChange = { onToggleSuperChatPanel() },
                        )
                        LiveSettingSwitchRow(
                            title = stringResource(R.string.sm_live_sc_banner_popup),
                            checked = superChatFlashEnabled,
                            onCheckedChange = { onToggleSuperChatFlash() }
                        )
                        LiveSettingSwitchRow(
                            title = stringResource(R.string.sm_live_sc_sticky),
                            checked = superChatPersistent,
                            onCheckedChange = { onToggleSuperChatPersistent() }
                        )
                        com.android.purebilibili.feature.live.components.LiveSuperChatPreview(
                            maxWidthDp = superChatMaxWidthDp,
                            opacity = superChatOpacity,
                            cardScale = superChatScale,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        LiveDanmakuStyleSliderRow(
                            label = stringResource(R.string.sm_live_sc_width),
                            valueText = { "${it.roundToInt()} dp" },
                            value = superChatMaxWidthDp.toFloat(),
                            valueRange = 260f..640f,
                            steps = 18,
                            defaultValue = 360f,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.SuperChatWidth, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.SuperChatWidth, it) }
                        )
                        LiveDanmakuStyleSliderRow(
                            label = stringResource(R.string.sm_live_sc_opacity),
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = superChatOpacity,
                            valueRange = 0.1f..1f,
                            steps = 17,
                            defaultValue = 1f,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.SuperChatOpacity, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.SuperChatOpacity, it) },
                        )
                        LiveDanmakuStyleSliderRow(
                            label = stringResource(R.string.sm_live_sc_scale),
                            valueText = { "${(it * 100).roundToInt()}%" },
                            value = superChatScale,
                            valueRange = 0.1f..1f,
                            steps = 17,
                            defaultValue = 1f,
                            onValuePreview = { onStylePreview(LiveDanmakuStyleOption.SuperChatScale, it) },
                            onValueChangeFinished = { onStyleChanged(LiveDanmakuStyleOption.SuperChatScale, it) },
                        )
                        AppTextButton(
                            enabled = superChatMaxWidthDp != 360 || superChatOpacity != 1f || superChatScale != 1f,
                            onClick = {
                                onStyleChanged(LiveDanmakuStyleOption.SuperChatWidth, 360f)
                                onStyleChanged(LiveDanmakuStyleOption.SuperChatOpacity, 1f)
                                onStyleChanged(LiveDanmakuStyleOption.SuperChatScale, 1f)
                            },
                        ) { AppText(stringResource(R.string.sm_live_sc_reset)) }
                        if (glass) com.android.purebilibili.feature.video.ui.components.DanmakuSettingsSectionTitle(stringResource(R.string.sm_live_section_actions))
                        LiveSettingSwitchRow(
                            title = stringResource(R.string.sm_live_keyboard_controls),
                            checked = keyboardControlsEnabled,
                            onCheckedChange = { onToggleKeyboardControls() }
                        )
                        if (keyboardControlsEnabled) {
                            AppText(
                                stringResource(R.string.sm_live_keyboard_desc),
                                color = AppContentColors.secondaryText(),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                if (glass && section == 0) {
                    com.android.purebilibili.feature.video.ui.components.DanmakuSettingsAction(
                        title = stringResource(R.string.sm_live_adv_settings), onClick = { section = 1 },
                    )
                    com.android.purebilibili.feature.video.ui.components.DanmakuSettingsAction(
                        title = stringResource(R.string.sm_live_dm_title_opts), onClick = { section = 2 },
                    )
                }
                com.android.purebilibili.feature.video.ui.components.DanmakuSettingsAction(
                    title = stringResource(R.string.sm_live_block_manager),
                    onClick = onOpenBlock,
                )
            }
        }
    }
}

@Composable
internal fun LiveDanmakuStyleSliderRow(
    label: String,
    valueText: (Float) -> String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    defaultValue: Float,
    onValuePreview: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    com.android.purebilibili.feature.video.ui.components.DanmakuSettingsSlider(
        label = label, valueText = valueText, value = value, valueRange = valueRange,
        steps = steps, defaultValue = defaultValue, onValuePreview = onValuePreview,
        onValueChangeFinished = onValueChangeFinished, modifier = modifier,
    )
}

@Composable
private fun LiveDanmakuAreaSelector(
    currentArea: Float,
    onPreview: (Float) -> Unit,
    onAreaSelected: (Float) -> Unit
) {
    com.android.purebilibili.feature.video.ui.components.DanmakuSettingsSlider(
        label = stringResource(R.string.sm_live_display_area),
        value = currentArea,
        valueRange = 0.25f..1f,
        steps = 2,
        defaultValue = 0.5f,
        valueText = { "${(it * 100).roundToInt()}%" },
        onValuePreview = onPreview,
        onValueChangeFinished = onAreaSelected,
    )
}

@Composable
private fun LiveSettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppSpacingTokens.TripleExtraLarge),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppText(title, modifier = Modifier.weight(1f))
        AppSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LivePlayerInfoDialog(
    roomId: Long,
    roomTitle: String,
    currentQuality: String,
    videoFit: String,
    isAudioOnly: Boolean,
    isPlaying: Boolean,
    playUrl: String,
    isLandscape: Boolean,
    onDismiss: () -> Unit,
) {
    val configuration = LocalConfiguration.current
    com.android.purebilibili.feature.live.components.LiveRoomSharpSheet(
        isLandscape = isLandscape,
        onDismissRequest = onDismiss,
    ) { isSideSheet ->
        val contentModifier = if (isSideSheet) {
            Modifier.fillMaxWidth().weight(1f)
        } else {
            Modifier.fillMaxWidth().heightIn(max = (configuration.screenHeightDp * 0.72f).dp)
        }
        val bottomInsetModifier = if (isSideSheet) Modifier else Modifier.navigationBarsPadding()
        Column(Modifier.fillMaxWidth().then(bottomInsetModifier)) {
            com.android.purebilibili.feature.live.components.LiveRoomSheetHeader(
                title = stringResource(R.string.sm_live_info_title),
                isSideSheet = isSideSheet,
                onClose = onDismiss,
            )
            Column(
                modifier = contentModifier
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = AppSpacingTokens.Large),
            ) {
                com.android.purebilibili.core.ui.components.AppPreferenceGroup {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = AppSpacingTokens.Large,
                                vertical = AppSpacingTokens.Medium,
                            ),
                        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
                    ) {
                        LiveInfoLine(stringResource(R.string.sm_live_info_room), roomId.toString())
                        LiveInfoLine(stringResource(R.string.sm_live_info_title_field), roomTitle.ifBlank { "-" })
                        LiveInfoLine(stringResource(R.string.sm_live_info_quality), currentQuality)
                        LiveInfoLine(stringResource(R.string.sm_live_info_ratio), videoFit)
                        LiveInfoLine(
                            stringResource(R.string.sm_live_info_mode),
                            stringResource(if (isAudioOnly) R.string.sm_live_info_mode_audio else R.string.sm_live_info_mode_video),
                        )
                        LiveInfoLine(
                            stringResource(R.string.sm_live_info_state),
                            stringResource(if (isPlaying) R.string.sm_live_info_state_playing else R.string.sm_live_info_state_paused),
                        )
                        LiveInfoLine(stringResource(R.string.sm_live_info_url), playUrl.take(160).ifBlank { "-" })
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveInfoLine(
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.Top) {
        AppText(
            text = label,
            color = AppContentColors.secondaryText(),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(
                AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.ExtraLarge
            )
        )
        AppText(
            text = value,
            color = AppContentColors.primaryText(),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveShutdownTimerDialog(
    activeTargetMillis: Long?,
    selectedMinutes: Int?,
    exitApp: Boolean,
    isLandscape: Boolean,
    onExitAppChange: (Boolean) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val configuration = LocalConfiguration.current
    var customMinutes by rememberSaveable(selectedMinutes) { mutableIntStateOf(selectedMinutes ?: 30) }
    var editingCustomTime by rememberSaveable { mutableStateOf(false) }
    val remainingSeconds by produceState<Long?>(null, activeTargetMillis) {
        val target = activeTargetMillis
        if (target == null) {
            value = null
            return@produceState
        }
        while (true) {
            val remaining = (target - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            value = (remaining + 999L) / 1_000L
            if (remaining == 0L) break
            delay(minOf(1_000L, remaining))
        }
    }
    com.android.purebilibili.feature.live.components.LiveRoomSharpSheet(
        isLandscape = isLandscape,
        onDismissRequest = onDismiss,
    ) { isSideSheet ->
        val contentModifier = if (isSideSheet) {
            Modifier.fillMaxWidth().weight(1f)
        } else {
            Modifier.fillMaxWidth().heightIn(max = (configuration.screenHeightDp * 0.78f).dp)
        }
        val bottomInsetModifier = if (isSideSheet) Modifier else Modifier.navigationBarsPadding()
        Column(Modifier.fillMaxWidth().then(bottomInsetModifier)) {
            com.android.purebilibili.feature.live.components.LiveRoomSheetHeader(
                title = stringResource(R.string.sm_live_timer_title),
                isSideSheet = isSideSheet,
                onClose = onDismiss,
            )
            Column(
                modifier = contentModifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = AppSpacingTokens.Large),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
            ) {
                remainingSeconds?.let { seconds ->
                    val minutes = seconds / 60
                    val secondsWithinMinute = (seconds % 60).toString().padStart(2, '0')
                    AppText(
                        stringResource(R.string.sm_live_timer_remaining, minutes, secondsWithinMinute),
                        color = AppContentColors.accent(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = AppSpacingTokens.ExtraSmall),
                    )
                }
                resolvePlayerSleepTimerPresets(selectedMinutes).forEach { minutes ->
                    val selected = (selectedMinutes ?: 0) == minutes
                    com.android.purebilibili.core.ui.components.AppSingleChoiceRow(
                        selected = selected,
                        onClick = { onSetMinutes(minutes) },
                    ) {
                        AppText(
                            text = if (minutes == 0) {
                                stringResource(R.string.sm_live_timer_disabled)
                            } else {
                                stringResource(R.string.sm_live_timer_minutes, minutes)
                            },
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                AppTextButton(onClick = { editingCustomTime = !editingCustomTime }) {
                    AppText(stringResource(R.string.common_custom))
                }
                if (editingCustomTime) {
                    AppDurationPicker(
                        minutes = customMinutes,
                        onMinutesChange = { customMinutes = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        com.android.purebilibili.core.ui.components.AppButton(
                            enabled = customMinutes > 0,
                            onClick = { onSetMinutes(customMinutes) },
                        ) {
                            AppText(stringResource(R.string.sm_live_apply))
                        }
                    }
                }
                Spacer(Modifier.height(AppSpacingTokens.ExtraSmall))
                AppText(
                    stringResource(R.string.sm_live_timer_end_action),
                    style = MaterialTheme.typography.labelLarge,
                    color = AppContentColors.secondaryText(),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)) {
                    AppFilterChip(
                        selected = !exitApp,
                        onClick = { onExitAppChange(false) },
                        label = { AppText(stringResource(R.string.sm_live_timer_pause_live)) },
                    )
                    AppFilterChip(
                        selected = exitApp,
                        onClick = { onExitAppChange(true) },
                        label = { AppText(stringResource(R.string.sm_live_timer_exit_app)) },
                    )
                }
            }
        }
    }
}


@Composable
internal fun localizedVideoAspectRatioLabel(
    ratio: com.android.purebilibili.feature.video.ui.components.VideoAspectRatio,
): String = when (ratio) {
    com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.FIT -> stringResource(R.string.sm_live_ratio_fit)
    com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.FILL -> stringResource(R.string.sm_live_ratio_fill)
    com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.STRETCH -> stringResource(R.string.sm_live_ratio_stretch)
    com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.FIT_WIDTH -> stringResource(R.string.sm_live_ratio_fit_width)
    com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.FIT_HEIGHT -> stringResource(R.string.sm_live_ratio_fit_height)
    com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.ORIGINAL -> stringResource(R.string.sm_live_ratio_original)
    com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.SCALE_DOWN -> stringResource(R.string.sm_live_ratio_scale_down)
    else -> ratio.displayName
}

@Composable
private fun LivePlaybackWindowLifecycleEffect(
    lifecycleOwner: LifecycleOwner,
    activity: Activity?,
    exoPlayer: ExoPlayer,
    miniPlayerManager: MiniPlayerManager,
    viewModel: LivePlayerViewModel,
    isLiveAudioOnly: Boolean,
    bilibiliRoomId: Long,
    fullscreenRequested: () -> Boolean,
    isPipRequestedState: MutableState<Boolean>,
    resumePlaybackOnForegroundState: MutableState<Boolean>,
    playerViewRefState: MutableState<PlayerView?>,
) {
    var isPipRequested by isPipRequestedState
    var resumePlaybackOnForeground by resumePlaybackOnForegroundState
    var playerViewRef by playerViewRefState

    // 生命周期管理
    val currentIsLiveAudioOnly by rememberUpdatedState(isLiveAudioOnly)
    DisposableEffect(exoPlayer, miniPlayerManager) {
        miniPlayerManager.retainPlayerForPage(exoPlayer)
        onDispose {
            miniPlayerManager.releasePlayerFromPage(exoPlayer)
        }
    }
    DisposableEffect(lifecycleOwner, activity, exoPlayer) {
        val playbackLifecycle = PlaybackWindowLifecycle()
        val observer = LifecycleEventObserver { _, event ->
            val keepVisiblePlayback = activity.isInMultiWindowPlaybackMode() ||
                com.android.purebilibili.feature.web.WebSheetWindows.contains(activity)
            when (playbackLifecycle.playbackEvent(event, keepVisiblePlayback)) {
                Lifecycle.Event.ON_PAUSE -> {
                    val isInPictureInPictureMode =
                        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
                            (activity?.isInPictureInPictureMode == true)
                    val isBackgroundAudioEnabled = miniPlayerManager.shouldContinueBackgroundAudio()
                    val wasPlaybackActive = isPlaybackActiveForLifecycle(
                        isPlaying = exoPlayer.isPlaying,
                        playWhenReady = exoPlayer.playWhenReady,
                        playbackState = exoPlayer.playbackState
                    )
                    val shouldKeepPlayingInBackground = shouldContinuePlaybackDuringPause(
                        isMiniMode = miniPlayerManager.isMiniMode,
                        isPip = isInPictureInPictureMode || isPipRequested ||
                            miniPlayerManager.shouldKeepPlaybackForPipTransition(),
                        isBackgroundAudio = isBackgroundAudioEnabled,
                        wasPlaybackActive = wasPlaybackActive
                    )
                    val shouldPausePlayback = shouldPauseLivePlaybackOnPause(
                        isInPictureInPictureMode = isInPictureInPictureMode,
                        isPipRequested = isPipRequested,
                        shouldKeepPlayingInBackground = shouldKeepPlayingInBackground
                    )
                    // 只有页面主动暂停的播放才需要在返回时恢复。
                    resumePlaybackOnForeground = shouldPausePlayback &&
                        (resumePlaybackOnForeground || wasPlaybackActive)
                    if (shouldPausePlayback) {
                        exoPlayer.pause()
                        viewModel.setLivePlaybackRequested(false)
                        CrashReporter.markLivePlaybackStage("lifecycle_pause")
                    } else {
                        if (isBackgroundAudioEnabled && wasPlaybackActive) {
                            miniPlayerManager.refreshMediaSessionBinding()
                        }
                        CrashReporter.markLivePlaybackStage("lifecycle_pause_keep_playing")
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (activity?.isInPictureInPictureMode != true) {
                        isPipRequested = false
                        miniPlayerManager.updatePlaybackRoutePipRequest(false)
                    }
                    val shouldResumePlayback = shouldResumeAfterLifecyclePause(
                        wasPlaybackActive = resumePlaybackOnForeground,
                        isPlaying = exoPlayer.isPlaying,
                        playWhenReady = exoPlayer.playWhenReady,
                        playbackState = exoPlayer.playbackState
                    )
                    resumePlaybackOnForeground = false
                    Logger.d(TAG, "ON_RESUME live policy: shouldResume=$shouldResumePlayback")
                    val view = playerViewRef
                    if (!currentIsLiveAudioOnly && shouldRebindFullscreenSurfaceOnResume(
                            hasPlayerView = view != null,
                            hasPlayer = true
                        )
                    ) {
                        rebindPlayerSurfaceIfNeeded(
                            playerView = view!!,
                            player = exoPlayer
                        )
                        Logger.d(TAG, "🎬 ON_RESUME live surface rebind applied")
                    }
                    if (shouldResumePlayback) {
                        exoPlayer.play()
                    } else if (shouldKickPlaybackAfterSurfaceRecovery(
                            suppressionReason = exoPlayer.playbackSuppressionReason,
                            playWhenReady = exoPlayer.playWhenReady,
                            isPlaying = exoPlayer.isPlaying,
                            playbackState = exoPlayer.playbackState
                        )
                    ) {
                        exoPlayer.play()
                        Logger.d(TAG, "▶️ ON_RESUME live playback kicked after surface recovery")
                    }
                    viewModel.setLivePlaybackRequested(exoPlayer.playWhenReady)
                    CrashReporter.markLivePlaybackStage("lifecycle_resume")
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isPipRequested) miniPlayerManager.updatePlaybackRoutePipRequest(false)
            playerViewRef = null
            // 📺 [修改] 仅当 MiniPlayerManager 未持有该播放器时才释放
            if (!miniPlayerManager.isPlayerManaged(exoPlayer)) {
                exoPlayer.release()
                Logger.d(TAG, "📺 播放器未被小窗持有，释放")
            } else {
                // 交出播放器进入应用内小窗时记录退出前的全屏状态，供重新展开时恢复方向。
                miniPlayerManager.noteLiveRestoreFullscreen(bilibiliRoomId, fullscreenRequested())
                Logger.d(TAG, "📺 播放器被小窗持有，保留")
            }
            activity?.window?.let(com.android.purebilibili.feature.video.screen.AppWindowKeepScreenOnCoordinator::clearIfIdle)
            viewModel.pauseLiveHeartbeat()
        }
    }
}

@Composable
private fun LivePlaybackDialogs(
    viewModel: LivePlayerViewModel,
    exoPlayer: ExoPlayer,
    isLandscape: Boolean,
    showVolumeDialogState: MutableState<Boolean>,
    showPlaybackPreferencesState: MutableState<Boolean>,
) {
    var showVolumeDialog by showVolumeDialogState
    var showPlaybackPreferences by showPlaybackPreferencesState

    if (showPlaybackPreferences) {
        com.android.purebilibili.feature.live.components.LivePlaybackPreferencesDialog(
            isLandscape = isLandscape,
            onDismiss = { showPlaybackPreferences = false },
            onQualityChanged = viewModel::reloadPlaybackPreferences,
        )
    }

    if (showVolumeDialog) {
        LiveVolumeSheet(
            exoPlayer = exoPlayer,
            isLandscape = isLandscape,
            onDismiss = { showVolumeDialog = false },
        )
    }
}

@Composable
private fun LiveVolumeSheet(
    exoPlayer: ExoPlayer,
    isLandscape: Boolean,
    onDismiss: () -> Unit,
) {
    var volume by remember(exoPlayer) { mutableFloatStateOf(exoPlayer.volume) }
    com.android.purebilibili.feature.live.components.LiveRoomSharpSheet(
        isLandscape = isLandscape,
        onDismissRequest = onDismiss,
    ) { isSideSheet ->
        val bottomInsetModifier = if (isSideSheet) Modifier else Modifier.navigationBarsPadding()
        Column(Modifier.fillMaxWidth().then(bottomInsetModifier)) {
            com.android.purebilibili.feature.live.components.LiveRoomSheetHeader(
                title = stringResource(R.string.sm_live_volume_title, (volume * 100).roundToInt()),
                isSideSheet = isSideSheet,
                onClose = onDismiss,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = AppSpacingTokens.Small, bottom = AppSpacingTokens.Large),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
            ) {
                AppSlider(
                    value = volume,
                    onValueChange = {
                        volume = it
                        exoPlayer.volume = it
                    },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    com.android.purebilibili.core.ui.components.AppButton(onClick = onDismiss) {
                        AppText(stringResource(R.string.common_done))
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveModerationDialogs(
    viewModel: LivePlayerViewModel,
    showBlockDialogState: MutableState<Boolean>,
    reportTargetState: MutableState<LiveDanmakuItem?>,
    blockImageOnlyDanmaku: Boolean,
    onBlockImageOnlyDanmakuChange: (Boolean) -> Unit,
) {
    var showBlockDialog by showBlockDialogState
    var reportTarget by reportTargetState

    if (showBlockDialog) {
        val shieldInfo by viewModel.shieldInfo.collectAsStateWithLifecycle()
        val updatingRules by viewModel.isUpdatingShieldRules.collectAsStateWithLifecycle()
        LiveDmBlockSheet(
            shieldInfo = shieldInfo,
            isLoggedIn = com.android.purebilibili.core.store.TokenManager.midCache != null,
            isUpdatingRules = updatingRules,
            onAddKeyword = { keyword -> viewModel.addShieldKeyword(keyword) },
            onAddUser = viewModel::shieldUser,
            onDeleteKeyword = { keyword -> viewModel.deleteShieldKeyword(keyword) },
            onUnblockUser = { user -> viewModel.unshieldUser(user.uid) },
            onSetRule = viewModel::setSilentRule,
            onSetGlobalEnabled = viewModel::setGlobalShieldEnabled,
            blockImageOnlyDanmaku = blockImageOnlyDanmaku,
            onBlockImageOnlyDanmakuChange = onBlockImageOnlyDanmakuChange,
            onDismiss = { showBlockDialog = false }
        )
    }

    reportTarget?.let { target ->
        LiveReportDialog(
            target = target,
            onDismiss = { reportTarget = null },
            onReport = { reason ->
                viewModel.reportDanmaku(target, reason)
                reportTarget = null
            }
        )
    }
}

@Composable
private fun LiveDanmakuInputSheetHost(
    viewModel: LivePlayerViewModel,
    danmakuPermission: LiveDanmakuPermission?,
    medalContent: (@Composable () -> Unit)?,
    showLiveFeedback: (String) -> Unit,
    showSendDanmakuSheetState: MutableState<Boolean>,
    showEmoticonSheetState: MutableState<Boolean>,
    danmakuDraftState: MutableState<TextFieldValue>,
) {
    val context = LocalContext.current
    var showSendDanmakuSheet by showSendDanmakuSheetState
    var showEmoticonSheet by showEmoticonSheetState
    var danmakuDraft by danmakuDraftState

    if (showSendDanmakuSheet) {
        val replyTarget by viewModel.replyTarget.collectAsStateWithLifecycle()
        val isSending by viewModel.isSending.collectAsStateWithLifecycle()
        val emoticonPackages by viewModel.emoticonPackages.collectAsStateWithLifecycle()
        LiveSendDanmakuSheet(
            onDismiss = {
                showSendDanmakuSheet = false
                showEmoticonSheet = false
            },
            onSend = { message, color, mode ->
                viewModel.sendDanmaku(message, color, mode)
            },
            message = danmakuDraft,
            emoticonPackages = emoticonPackages,
            onMessageChange = { danmakuDraft = it },
            permission = danmakuPermission ?: LiveDanmakuPermission(),
            replyTarget = replyTarget,
            isSending = isSending,
            onClearReply = viewModel::clearReplyTarget,
            onOpenEmote = { showEmoticonSheet = !showEmoticonSheet },
            medalContent = medalContent,
            emoticonContent = if (showEmoticonSheet) ({
                LiveEmoticonPanel(
                    packages = emoticonPackages,
                    enabled = !isSending && (danmakuPermission?.canSend != false),
                    onInsertText = { item ->
                        val maxLength = danmakuPermission?.maxLength?.takeIf { it > 0 } ?: 40
                        insertLiveTextEmoticon(danmakuDraft, item, maxLength)
                            .onSuccess { danmakuDraft = it }
                            .onFailure { showLiveFeedback(it.toUserFriendlyMessage(context.getString(R.string.sm_live_emoji_failed))) }
                    },
                    onSendEmoticon = viewModel::sendEmoticon,
                )
            }) else null,
        )
    }
}

@Composable
private fun LiveStreamSourceSheetHost(
    viewModel: LivePlayerViewModel,
    showLiveFeedback: (String) -> Unit,
    showStreamSourceSheetState: MutableState<Boolean>,
) {
    val context = LocalContext.current
    var showStreamSourceSheet by showStreamSourceSheetState

    if (showStreamSourceSheet) {
        val candidates = viewModel.playbackCandidatesSnapshot()
        val (activeCandidateIndex, activeUrlIndex) = viewModel.currentPlaybackPosition()
        val liveSourceProbes by viewModel.liveSourceProbes.collectAsStateWithLifecycle()
        val isProbingLiveSources by viewModel.isProbingLiveSources.collectAsStateWithLifecycle()
        if (candidates.isNotEmpty()) {
            LiveStreamSourceSheet(
                candidates = candidates,
                activeCandidateIndex = activeCandidateIndex,
                activeUrlIndex = activeUrlIndex,
                probeResults = liveSourceProbes,
                isProbing = isProbingLiveSources,
                onProbeSources = viewModel::probeLiveSources,
                onApplyFastest = {
                    if (viewModel.selectFastestProbedSource()) {
                        showStreamSourceSheet = false
                        showLiveFeedback(context.getString(R.string.live_switched_route))
                    } else {
                        showLiveFeedback(context.getString(R.string.live_already_fastest))
                    }
                },
                onSelect = { candidateIndex, urlIndex ->
                    viewModel.switchPlaybackCandidate(candidateIndex, urlIndex)
                    showStreamSourceSheet = false
                },
                onDismiss = { showStreamSourceSheet = false }
            )
        } else {
            // 无候选时直接关闭并提示
            LaunchedEffect(Unit) {
                showLiveFeedback(context.getString(R.string.sm_live_no_route_available))
                showStreamSourceSheet = false
            }
        }
    }
}

@Composable
private fun LiveRoomOrientationEffects(
    activity: Activity?,
    displayContext: com.android.purebilibili.core.util.AppDisplayContext,
    appOrientationPolicy: com.android.purebilibili.core.store.AppOrientationPolicy,
    liveRequestedOrientationMode: LiveRequestedOrientationMode,
    pipPresentation: Boolean,
    isPortraitLive: Boolean,
    isScreenLocked: Boolean,
    isLiveOrientationDriven: Boolean,
    fullscreenRequested: Boolean,
    isFullscreen: Boolean,
    manualFullscreenRequested: Boolean,
    manualPortraitHoldActive: Boolean,
    isLiveActivityInMultiWindowMode: Boolean,
    onReleaseManualPortraitHold: () -> Unit,
    onClearManualFullscreenRequest: () -> Unit,
    onSensorEnterLandscape: () -> Unit,
    onSensorExitToPortrait: () -> Unit,
) {
    val context = LocalContext.current
    val autoRotateEnabled by remember(context) {
        SettingsManager.getAutoRotateEnabled(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) { SettingsManager.isAutoRotateEnabledSync(context) }
    )
    val landscapeHoldEnabled by remember(context) {
        SettingsManager.getLandscapeHoldEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val rotationSensitivity by remember(context) {
        com.android.purebilibili.core.store.ContentDisplayPreferences.rotationSensitivity(context)
    }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.util.PlayerRotationSensitivity.STANDARD)
    val systemAutoRotateEnabled by com.android.purebilibili.feature.video.screen.rememberSystemAutoRotateEnabled(context)
    var previousLiveDisplayRole by remember {
        mutableStateOf(displayContext.foldableDisplayRole)
    }
    LaunchedEffect(activity, displayContext.foldableDisplayRole) {
        if (
            com.android.purebilibili.core.util.shouldReleaseOrientationLockOnDisplayRoleChange(
                previousRole = previousLiveDisplayRole,
                nextRole = displayContext.foldableDisplayRole,
            )
        ) {
            onReleaseManualPortraitHold()
            activity?.applyPlayerRequestedOrientation(
                requestedOrientation = com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation(
                    appOrientationPolicy
                ),
                displayContext = displayContext,
            )
        }
        previousLiveDisplayRole = displayContext.foldableDisplayRole
    }
    val systemOrientation = resolveSystemPlayerOrientationOverride(
        policy = appOrientationPolicy,
        systemAutoRotateEnabled = systemAutoRotateEnabled,
        orientationDriven = isLiveOrientationDriven && !isPortraitLive && !isLiveActivityInMultiWindowMode &&
            !pipPresentation && displayContext.foldPosture != com.android.purebilibili.core.util.AppFoldPosture.Tabletop,
        manualFullscreenRequested = manualFullscreenRequested,
        manualPortraitHoldActive = manualPortraitHoldActive,
        isScreenLocked = isScreenLocked,
    )
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(systemOrientation, landscape, isScreenLocked) {
        if (!isScreenLocked && landscape != fullscreenRequested &&
            systemOrientation == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        ) {
            if (landscape) onSensorEnterLandscape() else onSensorExitToPortrait()
        }
    }
    LaunchedEffect(activity, displayContext, liveRequestedOrientationMode, pipPresentation, isScreenLocked, systemOrientation) {
        if (pipPresentation) return@LaunchedEffect
        val targetOrientation = if (isScreenLocked) {
            ActivityInfo.SCREEN_ORIENTATION_LOCKED
        } else {
            systemOrientation ?: liveRequestedOrientationMode.toActivityOrientation()
        }
        val effectiveOrientation = if (targetOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
            com.android.purebilibili.feature.video.screen.resolveCurrentExactLandscapeOrientation(
                activity?.requestedOrientation
            ) ?: targetOrientation
        } else {
            targetOrientation
        }
        activity?.applyPlayerRequestedOrientation(
            requestedOrientation = effectiveOrientation,
            displayContext = displayContext,
        )
    }

    com.android.purebilibili.feature.video.screen.PhoneAutoRotateSensorEffect(
        appOrientationPolicy = appOrientationPolicy,
        activity = activity,
        displayContext = displayContext,
        enabled = !pipPresentation && !isPortraitLive && !isScreenLocked,
        autoRotateEnabled = com.android.purebilibili.core.util.resolveEffectiveAutoRotateSensorEnabled(
            autoRotateEnabled = autoRotateEnabled,
            appOrientationPolicy = appOrientationPolicy,
        ),
        systemAutoRotateEnabled = systemAutoRotateEnabled,
        isOrientationDrivenFullscreen = isLiveOrientationDriven,
        fullscreenMode = com.android.purebilibili.core.store.FullscreenMode.AUTO,
        isFullscreenMode = isFullscreen,
        manualFullscreenRequested = manualFullscreenRequested,
        manualPortraitHoldActive = manualPortraitHoldActive,
        isInMultiWindowMode = isLiveActivityInMultiWindowMode,
        isInPictureInPictureMode = pipPresentation,
        landscapeHoldEnabled = landscapeHoldEnabled,
        rotationSensitivity = rotationSensitivity,
        onReleaseManualPortraitHold = onReleaseManualPortraitHold,
        onClearManualFullscreenRequest = onClearManualFullscreenRequest,
        onSensorEnterLandscape = onSensorEnterLandscape,
        onSensorExitToPortrait = onSensorExitToPortrait,
    )
}

@OptIn(UnstableApi::class)
@Composable
private fun LivePlayerSurface(
    exoPlayer: ExoPlayer,
    useTextureSurfaceForLivePlayer: Boolean,
    isLiveAudioOnly: Boolean,
    sharedSurfaceVisible: Boolean,
    resizeModeValue: Int,
    playerViewRefState: MutableState<PlayerView?>,
    viewportModifier: Modifier,
) {
    var playerViewRef by playerViewRefState
    key(exoPlayer, useTextureSurfaceForLivePlayer) {
        AndroidView(
            factory = { ctx ->
                createVideoPlayerView(ctx, useTextureSurfaceForLivePlayer).apply {
                    if (!useTextureSurfaceForLivePlayer) setEnableComposeSurfaceSyncWorkaround(true)
                    player = if (shouldBindLivePlayerViewForAudioOnly(isLiveAudioOnly)) exoPlayer else null
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    resizeMode = resizeModeValue
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { playerView ->
                playerView.player = if (shouldBindLivePlayerViewForAudioOnly(isLiveAudioOnly)) exoPlayer else null
                if (playerView.resizeMode != resizeModeValue) {
                    playerView.resizeMode = resizeModeValue
                }
                playerView.visibility = if (sharedSurfaceVisible) android.view.View.VISIBLE else android.view.View.INVISIBLE
                playerView.alpha = if (sharedSurfaceVisible) 1f else 0f
                playerView.videoSurfaceView?.alpha = if (sharedSurfaceVisible) 1f else 0f
                playerViewRef = playerView
            },
            onRelease = { view ->
                if (playerViewRef === view) playerViewRef = null
                view.player = null
            },
            modifier = viewportModifier,
        )
    }
}

@Composable
private fun LiveFreeDragCoordinator(
    liveFreeDragRegion: com.android.purebilibili.navigation3.VideoFreeDragRegionState?,
    pageAllowsDrag: Boolean,
    liveLayoutMode: LiveRoomLayoutMode,
    panels: LiveRoomPanels,
) {
    val liveFreeDragPageAllowed = pageAllowsDrag && !panels.blocksPlayerInput
    val liveFreeDragInPanelMode = liveFreeDragPageAllowed &&
        liveLayoutMode == LiveRoomLayoutMode.PortraitPanel
    SideEffect {
        liveFreeDragRegion?.let { region ->
            region.enabled = liveFreeDragPageAllowed
            region.allowHorizontalSwipe = liveFreeDragInPanelMode
            region.allowPullDown = liveFreeDragInPanelMode
            region.allowBottomSwipeUp = liveFreeDragPageAllowed
        }
    }
    DisposableEffect(liveFreeDragRegion) {
        onDispose { liveFreeDragRegion?.clear() }
    }
}


@Composable
private fun LiveFlashStyleContent(style: State<LiveFlashStyle>, content: @Composable (LiveFlashStyle) -> Unit) {
    content(style.value)
}

@Composable
private fun rememberLiveDurationClock(start: Long, active: Boolean): State<Long> =
    produceState(System.currentTimeMillis(), start, active) {
        if (!active || start <= 0L) return@produceState
        while (true) {
            value = System.currentTimeMillis()
            delay(30_000L)
        }
    }

@Composable
internal fun LiveControlsSubtitle(
    viewModel: LivePlayerViewModel,
    room: RoomInfo,
    host: String,
    clock: State<Long>,
): LivePlayerSubtitle {
    val stats by viewModel.liveRoomStats.collectAsStateWithLifecycle()
    val now = clock.value
    return remember(host, stats, room, now) {
        LivePlayerSubtitle(
            host = host,
            watched = stats.watchedText.ifBlank { room.watchedText },
            rank = stats.onlineRankText.ifBlank { room.onlineRankText },
            duration = formatLiveDuration(room.liveStartTime, now),
        )
    }
}


@Stable
internal class LivePlaybackSignals {
    var playing by mutableStateOf(false)
    var playWhenReady by mutableStateOf(true)
    var videoSize by mutableStateOf(androidx.media3.common.VideoSize.UNKNOWN)
    var firstFrameReady by mutableStateOf(false)
}

@OptIn(UnstableApi::class)
@Composable
private fun rememberLivePlayer(roomId: String, miniPlayerManager: MiniPlayerManager): ExoPlayer {
    val context = LocalContext.current
    val dataSourceFactory = remember(roomId) {
        val sessData = com.android.purebilibili.core.store.TokenManager.sessDataCache ?: ""
        val buvid3 = com.android.purebilibili.core.store.TokenManager.buvid3Cache ?: ""
        val cookies = "SESSDATA=$sessData; buvid3=$buvid3"

        // 直播流切至共享 playbackOkHttpClient，复用 AppDns、Happy Eyeballs、连接池及媒体分流代理策略。
        OkHttpDataSource.Factory(
            okhttp3.Call.Factory { request ->
                com.android.purebilibili.core.network.NetworkModule.playbackOkHttpClient.newCall(request)
            }
        )
            .setDefaultRequestProperties(mapOf(
                "Referer" to "https://live.bilibili.com/$roomId",
                "User-Agent" to "Mozilla/5.0 (Linux; Android 11; Pixel 5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36",
                "Cookie" to cookies
            ))
    }

    return remember(dataSourceFactory) {
        // 与视频/番剧/小窗播放器一致：统一使用应用音频渲染工厂、音频焦点、拔耳机暂停与唤醒锁策略，
        // 避免熄屏后台听直播断流及缺失响度均衡 / FFmpeg 扩展音频解码。
        val liveExtractorsFactory = androidx.media3.extractor.DefaultExtractorsFactory()
            .setFragmentedMp4ExtractorFlags(
                androidx.media3.extractor.mp4.FragmentedMp4Extractor.FLAG_WORKAROUND_IGNORE_EDIT_LISTS
            )
        val created = ExoPlayer.Builder(context)
            .setLoadControl(com.android.purebilibili.feature.video.state.createLiveLoadControl())
            .setLivePlaybackSpeedControl(
                androidx.media3.exoplayer.DefaultLivePlaybackSpeedControl.Builder()
                    .setFallbackMinPlaybackSpeed(1.0f)
                    .setFallbackMaxPlaybackSpeed(1.0f)
                    .build()
            )
            .setRenderersFactory(
                com.android.purebilibili.core.player.createAppAudioRenderersFactory(context)
                    .setExtensionRendererMode(
                        androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                    )
                    .withAppVideoDecoderPreference(context)
            )
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory, liveExtractorsFactory))
            // Media3 1.11+ 默认开启动态调度；直播流对低延迟追帧更敏感，显式关闭以保留固定轮询追帧节奏。
            .experimentalSetDynamicSchedulingEnabled(false)
            .applyAppPlaybackDefaults(
                context = context,
                applyFastSeek = false,
            )
            .build()
            .withAppVideoDecoderDiagnostics(context)
            .apply { playWhenReady = true }
        com.android.purebilibili.core.lifecycle.AbandonableResource(created) {
            if (!miniPlayerManager.isPlayerManaged(it)) it.release()
        }
    }.value
}

@OptIn(UnstableApi::class)
@Composable
private fun LiveRoomPlaybackEffects(
    exoPlayer: ExoPlayer,
    viewModel: LivePlayerViewModel,
    miniPlayerManager: MiniPlayerManager,
    playback: LivePlaybackSignals,
    playerViewRefState: State<PlayerView?>,
    livePlayerBackdrop: PlayerPageBackdropCapture,
    liveHdrSurfaceRequired: Boolean,
    successState: LivePlayerState.Success?,
    roomId: String,
    siteId: String,
    title: String,
    uname: String,
    fullscreenRequested: Boolean,
    toggleFullscreen: () -> Unit,
) {
    val context = LocalContext.current
    val bilibiliRoomId = roomId.toLongOrNull() ?: 0L
    val roomInfo = successState?.roomInfo ?: RoomInfo()
    val liveTitle = roomInfo.title.ifBlank { title }
    val liveCover = roomInfo.cover.ifBlank { roomInfo.background }
    val requested by rememberUpdatedState(fullscreenRequested)
    val currentToggleFullscreen by rememberUpdatedState(toggleFullscreen)
    val autoEnterFullscreenEnabled by remember(context) {
        SettingsManager.getAutoEnterFullscreen(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val autoExitFullscreenEnabled by remember(context) {
        SettingsManager.getAutoExitFullscreen(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    var didAutoEnterFullscreen by rememberSaveable(roomId, siteId) { mutableStateOf(false) }
    val currentIsRoomLive by rememberUpdatedState(roomInfo.liveStatus == 1)
    val currentIsRoomConfirmedEnded by rememberUpdatedState(successState != null && roomInfo.liveStatus != 1)
    val currentAutoEnterFullscreen by rememberUpdatedState(autoEnterFullscreenEnabled)
    val currentAutoExitFullscreen by rememberUpdatedState(autoExitFullscreenEnabled)
    val playUrl = successState?.playUrl
    val currentPlaybackRevision = successState?.playbackRevision ?: 0L
    val currentPlayUrlState by rememberUpdatedState(playUrl)
    val currentPlaybackRevisionState by rememberUpdatedState(currentPlaybackRevision)
    var liveReadySourceKey by remember(exoPlayer) { mutableStateOf<Pair<String, Long>?>(null) }
    val hasPlaybackReadyForCurrentSource =
        !playUrl.isNullOrEmpty() && liveReadySourceKey == (playUrl to currentPlaybackRevision)
    com.android.purebilibili.feature.video.ambient.rememberStandaloneAmbientPresentation(
        player = exoPlayer,
        playerView = playerViewRefState.value,
        identity = liveReadySourceKey ?: roomId,
        quality = 0,
        width = playback.videoSize.width,
        height = playback.videoSize.height,
        enabled = false,
        firstFrameReady = hasPlaybackReadyForCurrentSource,
        hdr = liveHdrSurfaceRequired,
        anime4k = false,
        glassFrame = livePlayerBackdrop.surfaceFrame,
    )

    DisposableEffect(exoPlayer, viewModel, playback) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                playback.videoSize = videoSize
                viewModel.updateVideoOrientation(videoSize.width, videoSize.height, videoSize.pixelWidthHeightRatio)
            }

            override fun onRenderedFirstFrame() {
                playback.firstFrameReady = true
                currentPlayUrlState?.takeIf { it.isNotEmpty() }?.let { activeUrl ->
                    liveReadySourceKey = activeUrl to currentPlaybackRevisionState
                }
                viewModel.onFirstFrameRendered()
                CrashReporter.markLivePlaybackStage("first_frame_rendered")
                Logger.d("LiveStartup", "room=$bilibiliRoomId stage=first_frame rev=$currentPlaybackRevisionState")
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                playback.firstFrameReady = false
                val httpResponseCode = generateSequence<Throwable>(error) { it.cause }
                    .filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()
                    ?.responseCode
                when (resolveLivePlaybackErrorRecovery(error.errorCode, httpResponseCode)) {
                    LivePlaybackErrorRecovery.SEEK_TO_LIVE_EDGE -> {
                        CrashReporter.markLivePlaybackStage("recover_live_edge")
                        Logger.w(TAG, "直播播放落后于可用窗口，回到直播边缘")
                        exoPlayer.seekToDefaultPosition()
                        exoPlayer.prepare()
                    }
                    LivePlaybackErrorRecovery.TRY_NEXT_SOURCE -> {
                        CrashReporter.markLivePlaybackStage("recover_next_source")
                        Logger.w(
                            TAG,
                            localizedString(R.string.w12_live_source_failed_switch_fmt, "直播源播放失败，切换备用线路：code=%1\$s", (httpResponseCode ?: error.errorCode).toString())
                        )
                        viewModel.tryNextUrl()
                    }
                    LivePlaybackErrorRecovery.NONE -> {
                        Logger.e(TAG, "ExoPlayer Error: ${error.message}")
                        CrashReporter.markLivePlaybackStage("player_error")
                        CrashReporter.reportLiveError(
                            roomId = bilibiliRoomId,
                            errorType = "exo_player_error",
                            errorMessage = error.message ?: "unknown",
                            exception = error
                        )
                    }
                }
            }
            override fun onIsPlayingChanged(playing: Boolean) {
                playback.playing = playing
                if (playing) {
                    currentPlayUrlState?.takeIf { it.isNotEmpty() }?.let { activeUrl ->
                        liveReadySourceKey = activeUrl to currentPlaybackRevisionState
                    }
                    viewModel.onPlaybackStarted()
                    if (currentAutoEnterFullscreen && !didAutoEnterFullscreen) {
                        didAutoEnterFullscreen = true
                        if (!requested) currentToggleFullscreen()
                    }
                }
                CrashReporter.markLivePlaybackStage(if (playing) "playing" else "not_playing")
            }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playback.playWhenReady = playWhenReady
                viewModel.setLivePlaybackRequested(playWhenReady)
            }
            // 📺 [新增] 直播流结束时自动关闭小窗
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    currentPlayUrlState?.takeIf { it.isNotEmpty() }?.let { activeUrl ->
                        liveReadySourceKey = activeUrl to currentPlaybackRevisionState
                    }
                }
                val isMiniLiveMode = miniPlayerManager.isMiniMode && miniPlayerManager.isLiveMode
                if (playbackState == Player.STATE_ENDED && isMiniLiveMode) {
                    Logger.d(TAG, "📺 直播流结束，自动关闭小窗")
                    miniPlayerManager.dismiss()
                } else if (shouldRecoverUnexpectedLiveEnd(
                        playbackState = playbackState,
                        playWhenReady = exoPlayer.playWhenReady,
                        isRoomLive = currentIsRoomLive,
                        isMiniLiveMode = isMiniLiveMode
                    )
                ) {
                    Logger.w(TAG, "直播流意外结束，尝试切换播放源")
                    viewModel.tryNextUrl()
                } else if (shouldAutoExitLiveFullscreenOnEnded(
                        playbackState = playbackState,
                        autoExitFullscreenEnabled = currentAutoExitFullscreen,
                        isRoomConfirmedEnded = currentIsRoomConfirmedEnded,
                        fullscreenRequested = requested,
                    )
                ) {
                    currentToggleFullscreen()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // 慢源首帧等待预算：连得上但迟迟不出首帧且仍有备用线路时主动换源，避免死等 15s 读超时。
    LaunchedEffect(
        exoPlayer,
        playUrl,
        currentPlaybackRevision,
        playback.playWhenReady,
        hasPlaybackReadyForCurrentSource,
    ) {
        if (!shouldScheduleLiveFirstFrameTimeout(
                playUrl = playUrl,
                playWhenReady = playback.playWhenReady,
                hasPlaybackReady = hasPlaybackReadyForCurrentSource,
                hasAlternativeSource = viewModel.hasAlternativeLiveSource(),
            )
        ) {
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(LIVE_FIRST_FRAME_TIMEOUT_MS)
        if (exoPlayer.playWhenReady &&
            exoPlayer.playbackState != Player.STATE_READY &&
            !exoPlayer.isPlaying &&
            viewModel.hasAlternativeLiveSource()
        ) {
            CrashReporter.markLivePlaybackStage("recover_first_frame_timeout")
            Logger.w(
                "LiveStartup",
                "room=$bilibiliRoomId stage=first_frame_timeout_switch rev=$currentPlaybackRevision timeoutMs=$LIVE_FIRST_FRAME_TIMEOUT_MS"
            )
            viewModel.tryNextUrl()
        }
    }

    // 播放 URL 管理
    LaunchedEffect(siteId, roomId) {
        val savedQuality = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            SettingsManager.getLivePreferredQuality(
                context, com.android.purebilibili.core.util.NetworkUtils.isWifi(context),
            ).first()
        }
        viewModel.loadLiveStream(bilibiliRoomId, qn = savedQuality)
    }
    // 刷新地址即使返回相同 URL，也需要重新 prepare 已失败的播放源。
    LaunchedEffect(exoPlayer, playUrl, successState?.playbackRevision) {
        playback.firstFrameReady = false
        if (!playUrl.isNullOrEmpty()) {
            CrashReporter.markLivePlaybackStage("prepare_media_source")
            try {
                // 切换画质（如切到原画）或线路前先 stop，清空旧流 AudioTrack 缓冲与主时钟，
                // 防止残留音频帧导致新流音画不同步。
                exoPlayer.stop()
                // 交给已配置的 DefaultMediaSourceFactory 按 URL/响应识别 HLS、fMP4 或 FLV；
                // 非 m3u8 地址不再被一律强制标记成 FLV。
                exoPlayer.setMediaItem(buildLiveMediaItem(playUrl))
                exoPlayer.prepare()
                miniPlayerManager.updateMediaMetadata(
                    title = liveTitle.ifBlank { context.getString(R.string.sm_live_status_streaming) },
                    artist = uname.ifBlank { context.getString(R.string.sm_live_generic) },
                    coverUrl = liveCover
                )
                CrashReporter.markLivePlaybackStage("media_source_prepared")
            } catch (e: Exception) {
                Logger.e(TAG, "Play failed", e)
                CrashReporter.markLivePlaybackStage("prepare_media_source_failed")
                CrashReporter.reportLiveError(
                    roomId = bilibiliRoomId,
                    errorType = "media_prepare_failed",
                    errorMessage = e.message ?: "play failed",
                    exception = e
                )
            }
            // 埋点
            AnalyticsHelper.logLivePlay(bilibiliRoomId, title, uname)
        } else {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun LiveRoomViewport(
    controls: LiveRoomControlState,
    playback: LivePlaybackSignals,
    livePlayerBackdrop: PlayerPageBackdropCapture,
    exoPlayer: ExoPlayer,
    playerViewRefState: MutableState<PlayerView?>,
    useTextureSurfaceForLivePlayer: Boolean,
    isLiveAudioOnly: Boolean,
    sharedSurfaceVisible: Boolean,
    isFullscreen: Boolean,
    pipPresentation: Boolean,
    liveLayoutMode: LiveRoomLayoutMode,
    liveCover: String,
) {
    val hingeAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
    // Video View：全屏悬停态收进上半屏，控制条留于下半屏触控区。
    val liveTabletopFullscreen = isFullscreen && !pipPresentation &&
        hingeAdaptiveInfo.posture == AppFoldPosture.Tabletop
    Box(
        modifier = Modifier
            .tabletopUpperViewportLayout(
                enabled = liveTabletopFullscreen,
                adaptiveInfo = hingeAdaptiveInfo,
            )
            .fillMaxSize()
            .clipToBounds()
            .then(livePlayerBackdrop.videoModifier),
        contentAlignment = Alignment.Center
    ) {
        PlayerSurfaceGlassLayer(livePlayerBackdrop)
        val viewportAspectRatio = controls.aspectRatio
        val displayVideoSize = remember(playback.videoSize) {
            androidx.media3.common.VideoSize(
                (playback.videoSize.width * playback.videoSize.pixelWidthHeightRatio).roundToInt(),
                playback.videoSize.height,
            )
        }
        val viewportModifier = Modifier
            .graphicsLayer {
                scaleX = controls.scale
                scaleY = controls.scale
                val extra = (controls.scale - 1f).coerceAtLeast(0f) / 2f
                translationX = controls.translation.x.coerceIn(-size.width * extra, size.width * extra)
                translationY = controls.translation.y.coerceIn(-size.height * extra, size.height * extra)
            }
            .playerOutputViewport(viewportAspectRatio, displayVideoSize)

        com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView(
            active = !useTextureSurfaceForLivePlayer,
        )
        LivePlayerSurface(
            exoPlayer, useTextureSurfaceForLivePlayer, isLiveAudioOnly, sharedSurfaceVisible,
            viewportAspectRatio.playerResizeMode, playerViewRefState, viewportModifier,
        )
        // 封面常驻就绪，避免侧滑或点击返回隐藏 PlayerView 首帧才异步挂载封面造成闪黑。
        if (liveCover.isNotBlank()) {
            PageAwareAsyncImage(
                model = com.android.purebilibili.core.util.FormatUtils.fixImageUrl(liveCover),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = if (!sharedSurfaceVisible) 1f else 0f }
                    .background(Color.Black),
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun LiveRoomDanmakuLayer(
    preferences: LiveRoomPreferences,
    controls: LiveRoomControlState,
    playback: LivePlaybackSignals,
    viewModel: LivePlayerViewModel,
    exoPlayer: ExoPlayer,
    playerViewRefState: State<PlayerView?>,
    livePlayerBackdrop: PlayerPageBackdropCapture,
    sessionKey: String,
    enabled: Boolean,
    isLiveAudioOnly: Boolean,
    sharedSurfaceVisible: Boolean,
    liveLayoutMode: LiveRoomLayoutMode,
    isFullscreen: Boolean,
    pipPresentation: Boolean,
    liveDanmakuVisualWorkActive: () -> Boolean,
    liveVisualWorkActive: Boolean,
    miniPlayerManager: MiniPlayerManager,
    useTextureSurfaceForLivePlayer: Boolean,
    liveHdrSurfaceRequired: Boolean,
    onUserClick: (Long) -> Unit,
    onReport: (LiveDanmakuItem) -> Unit,
) {
    val liveDanmakuLayerEnabled =
        !(pipPresentation && preferences.hideInPip) &&
        shouldRenderLiveDanmakuOverlayForAudioOnly(
            isDanmakuEnabled = enabled,
            isAudioOnly = isLiveAudioOnly,
        )
    val showLiveDanmakuOverlay = sharedSurfaceVisible &&
        (liveLayoutMode != LiveRoomLayoutMode.PortraitVerticalOverlay || isFullscreen || pipPresentation)
    val liveHdrPresentation = com.android.purebilibili.feature.video.playback.policy.rememberVideoHdrPresentationEffect(
        requiresHdrSurface = liveHdrSurfaceRequired,
        controlsVisible = { controls.visible && !pipPresentation },
        shouldShowDanmakuLayer = liveDanmakuLayerEnabled && showLiveDanmakuOverlay,
    )
    val liveDanmakuBrightnessFactorState =
        com.android.purebilibili.feature.video.playback.policy.rememberHdrDanmakuBrightnessFactor(liveHdrPresentation)
    val liveDanmakuInPip = pipPresentation
    if (liveDanmakuLayerEnabled) {
        val liveDanmakuActive = showLiveDanmakuOverlay && (
            (liveDanmakuVisualWorkActive() && !miniPlayerManager.isMiniMode) ||
                (liveDanmakuInPip && !preferences.hideInPip)
            )
        val useIndependentLiveDanmakuSurface = shouldUseIndependentDanmakuSurface(
            useTextureVideoSurface = useTextureSurfaceForLivePlayer,
            anime4kActive = false,
            isInPipMode = liveDanmakuInPip,
            exposesLetterboxOutsideVideo = isFullscreen,
        )
        // 隐藏时保留渲染器并暂停，恢复后跟随直播时间；画中画沿用弹幕显示偏好。
        LiveDanmakuOverlay(
            danmakuFlow = viewModel.danmakuFlow,
            sessionKey = sessionKey,
            active = liveDanmakuActive,
            interactionEnabled = controls.danmakuInteractive && liveVisualWorkActive &&
                !liveDanmakuInPip && !miniPlayerManager.isMiniMode,
            onCaptureReady = { controls.captureTap = it },
            onUserClick = onUserClick,
            onReport = onReport,
            isFullscreen = isFullscreen,
            displayArea = preferences.danmaku.displayArea,
            danmakuSettings = preferences.danmaku,
            useIndependentSurface = useIndependentLiveDanmakuSurface,
            surfaceVisible = showLiveDanmakuOverlay,
            brightnessFactor = liveDanmakuBrightnessFactorState.value,
            videoSurfaceView = playerViewRefState.value?.videoSurfaceView,
            targetFrameRate = { view ->
                rememberPlayerDanmakuTargetFrameRateHz(
                    player = exoPlayer,
                    isPlaying = playback.playing && liveDanmakuActive,
                    videoSurfaceView = playerViewRefState.value?.videoSurfaceView,
                    danmakuRenderLoad = view?.danmakuRenderLoad,
                )
            },
            modifier = Modifier.fillMaxSize()
                .then(livePlayerBackdrop.danmakuModifier)
                .graphicsLayer {
                    alpha = if (showLiveDanmakuOverlay) 1f else 0f
                },
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun LiveRoomPlayerFrame(
    controls: LiveRoomControlState,
    panels: LiveRoomPanels,
    liveFreeDragRegion: com.android.purebilibili.navigation3.VideoFreeDragRegionState?,
    background: Color,
    liveDesktopPointerState: com.android.purebilibili.feature.video.ui.section.VideoPlayerDesktopPointerState,
    exoPlayer: ExoPlayer,
    isFullscreen: Boolean,
    pipPresentation: Boolean,
    landscapeInteractionVisible: Boolean,
    transition: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                liveFreeDragRegion?.playerBottomPx = (coordinates.positionInRoot().y + coordinates.size.height).roundToInt()
            }
            .background(background)
            .withBasicDesktopPlayerPointerInteractions(
                pointerState = liveDesktopPointerState,
                player = exoPlayer,
                isFullscreen = isFullscreen,
                isScreenLocked = controls.locked,
                isInPipMode = pipPresentation,
                controlsVisible = controls.visible,
                hasActiveOverlay = panels.blocksPlayerInput || landscapeInteractionVisible,
                allowSeek = false,
            )
            .then(transition),
        content = content,
    )
}

@OptIn(UnstableApi::class)
@Composable
private fun BoxScope.LivePlaybackStatus(
    exoPlayer: ExoPlayer,
    uiState: LivePlayerState,
    roomColorTokens: LiveBiliPaiRoomColorTokens,
    retry: () -> Unit,
) {
    val successState = uiState as? LivePlayerState.Success
    if (successState?.isAudioOnly == true) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .clip(AppShapes.container(ContainerLevel.Pill))
                .background(roomColorTokens.baseBackgroundColor.copy(alpha = 0.46f))
                .padding(
                    horizontal = AppSpacingTokens.Large,
                    vertical = AppSpacingTokens.Medium
                )
        ) {
            AppText(
                text = stringResource(R.string.sm_live_audio_only),
                color = roomColorTokens.inputOverlayColor,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    // Loading/Error Indicator
    if (uiState is LivePlayerState.Loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            com.android.purebilibili.feature.video.ui.overlay.BiliTvAnimatedBufferingIndicator(tint = AppContentColors.accent())
        }
    } else if (successState != null) {
        com.android.purebilibili.feature.video.ui.overlay.PlayerBufferingIndicator(
            player = exoPlayer, modifier = Modifier.align(Alignment.Center),
        )
    }
    if (uiState is LivePlayerState.Error) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AppText(
                    uiState.message,
                    color = roomColorTokens.inputOverlayColor
                )
                AppButton(onClick = { retry() }) { AppText(stringResource(R.string.common_retry)) }
            }
        }
    }
}

@Composable
private fun LiveRoomSystemBars(
    activity: Activity?,
    isLandscape: Boolean,
    liveLayoutMode: LiveRoomLayoutMode,
    isFullscreen: Boolean,
) {
    // 横屏时隐藏系统栏
    val hideGlobalStatusBar = com.android.purebilibili.core.ui.LocalHideGlobalStatusBar.current
    LaunchedEffect(activity, isLandscape, liveLayoutMode, isFullscreen, hideGlobalStatusBar) {
        val window = activity?.window ?: return@LaunchedEffect
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.isAppearanceLightStatusBars = false
        windowInsetsController.isAppearanceLightNavigationBars = false

        if (
            liveLayoutMode == LiveRoomLayoutMode.LandscapeOverlay ||
            (liveLayoutMode == LiveRoomLayoutMode.PortraitVerticalOverlay && isFullscreen)
        ) {
            // 隐藏状态栏和导航栏
            windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            // 恢复显示
            com.android.purebilibili.core.ui.showSystemBarsRespectingGlobalPolicy(
                insetsController = windowInsetsController,
                hideGlobalStatusBar = hideGlobalStatusBar,
            )
        }
    }

    val hideGlobalStatusBarOnExit = com.android.purebilibili.core.ui.LocalHideGlobalStatusBar.current
    //  [修复] 离开直播间时恢复系统栏：横屏沉浸只由上方 LaunchedEffect 的翻转分支解除，
    //  此前 onDispose 不恢复，经小窗/深链等非翻转路径离开会泄漏隐藏的系统栏。
    DisposableEffect(activity, hideGlobalStatusBarOnExit) {
        val roomWindow = activity?.window
        val barController = roomWindow?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val previousLightStatus = barController?.isAppearanceLightStatusBars
        val previousLightNavigation = barController?.isAppearanceLightNavigationBars
        onDispose {
            val exitWindow = activity?.window ?: return@onDispose
            val exitController = WindowCompat.getInsetsController(exitWindow, exitWindow.decorView)
            com.android.purebilibili.core.ui.showSystemBarsRespectingGlobalPolicy(
                insetsController = exitController,
                hideGlobalStatusBar = hideGlobalStatusBarOnExit,
            )
            previousLightStatus?.let { exitController.isAppearanceLightStatusBars = it }
            previousLightNavigation?.let { exitController.isAppearanceLightNavigationBars = it }
        }
    }
}

@Composable
private fun LiveRoomEventEffect(
    viewModel: LivePlayerViewModel,
    panels: LiveRoomPanels,
    showLiveFeedback: (String) -> Unit,
    onDanmakuSent: () -> Unit = {},
    onLike: (LivePlayerEvent.LikeFeedback) -> Unit,
) {
    val latestFeedback by rememberUpdatedState(showLiveFeedback)
    val latestDanmakuSent by rememberUpdatedState(onDanmakuSent)
    val latestLike by rememberUpdatedState(onLike)
    LaunchedEffect(viewModel, panels) {
        viewModel.events.collect { event ->
            when (event) {
                is LivePlayerEvent.Toast -> {
                    latestFeedback(event.message)
                }
                is LivePlayerEvent.LikeFeedback -> latestLike(event)
                is LivePlayerEvent.DanmakuSent -> {
                    panels.acknowledgeMessage(event.message)
                    latestDanmakuSent()
                }
                LivePlayerEvent.EmoticonSent -> {
                    // 表情发送结束同样关闭输入，不能因收起表情面板而重新弹出键盘。
                    panels.closeInput()
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun liveRoomKeyboardModifier(
    preferences: LiveRoomPreferences,
    panels: LiveRoomPanels,
    liveLayoutMode: LiveRoomLayoutMode,
    pipPresentation: Boolean,
    isFullscreen: Boolean,
    isScreenLocked: Boolean,
    onToggleScreenLock: () -> Unit,
    exoPlayer: ExoPlayer,
    toggleFullscreen: () -> Unit,
    toggleLiveDanmaku: () -> Unit,
    captureLiveScreenshot: () -> Unit,
    onLike: (Int) -> Unit,
): Modifier {
    val context = LocalContext.current
    val liveKeyboardFocusRequester = remember { FocusRequester() }
    val latestIsFullscreen by rememberUpdatedState(isFullscreen)
    val latestIsScreenLocked by rememberUpdatedState(isScreenLocked)
    val latestToggleScreenLock by rememberUpdatedState(onToggleScreenLock)

    LaunchedEffect(preferences.keyboardEnabled, liveLayoutMode) {
        if (preferences.keyboardEnabled) liveKeyboardFocusRequester.requestFocus()
    }

    val liveKeyboardShortcutOverrides = com.android.purebilibili.core.ui.adaptive.LocalKeyboardShortcutOverrides.current
    return if (preferences.keyboardEnabled) {
        Modifier
            .focusRequester(liveKeyboardFocusRequester)
            .focusGroup()
            .onKeyEvent { event ->
                if (panels.blocksPlayerInput) return@onKeyEvent false
                val action = resolvePlayerKeyAction(
                    event = event,
                    isScreenLocked = latestIsScreenLocked,
                    isInPipMode = pipPresentation,
                    isTextInputActive = false,
                    overrides = liveKeyboardShortcutOverrides,
                ) ?: return@onKeyEvent false
                when (action) {
                    PlayerKeyAction.ToggleScreenLock -> {
                        if (latestIsFullscreen || latestIsScreenLocked) {
                            latestToggleScreenLock()
                            true
                        } else {
                            false
                        }
                    }
                    PlayerKeyAction.PlayPause -> {
                        if (exoPlayer.playWhenReady) exoPlayer.pause() else exoPlayer.play()
                        true
                    }
                    PlayerKeyAction.VolumeUp, PlayerKeyAction.VolumeDown -> {
                        val direction = if (action == PlayerKeyAction.VolumeUp) {
                            android.media.AudioManager.ADJUST_RAISE
                        } else {
                            android.media.AudioManager.ADJUST_LOWER
                        }
                        (context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager)
                            ?.adjustStreamVolume(
                                android.media.AudioManager.STREAM_MUSIC,
                                direction,
                                android.media.AudioManager.FLAG_SHOW_UI,
                            )
                        true
                    }
                    PlayerKeyAction.ToggleMute -> {
                        com.android.purebilibili.core.player.PlayerVolumeController.toggleMuted(exoPlayer)
                        true
                    }
                    PlayerKeyAction.ToggleFullscreen -> {
                        toggleFullscreen()
                        true
                    }
                    PlayerKeyAction.ToggleDanmaku -> {
                        toggleLiveDanmaku()
                        true
                    }
                    PlayerKeyAction.ToggleLike -> {
                        onLike(1)
                        true
                    }
                    PlayerKeyAction.TakeScreenshot -> {
                        captureLiveScreenshot()
                        true
                    }
                    else -> false
                }
            }
            .focusable()
    } else {
        Modifier
    }
}
