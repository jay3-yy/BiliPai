@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.android.purebilibili.feature.plugin.js

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import com.android.purebilibili.R
import com.android.purebilibili.core.lifecycle.AbandonableResource
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.player.createAppAudioRenderersFactory
import com.android.purebilibili.core.player.withAppVideoDecoderDiagnostics
import com.android.purebilibili.core.player.withAppVideoDecoderPreference
import com.android.purebilibili.core.plugin.bpx.BpxExternalMediaStore
import com.android.purebilibili.core.plugin.bpx.BpxFavoriteMediaItem
import com.android.purebilibili.core.plugin.bpx.BpxInstaller
import com.android.purebilibili.core.plugin.bpx.BpxPlayerMarkerItem
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.plugin.js.BiliPaiJsPluginInstallStore
import com.android.purebilibili.core.plugin.js.BiliPaiJsRuntime
import com.android.purebilibili.core.plugin.js.ExternalMediaLaunchStore
import com.android.purebilibili.core.plugin.js.ExternalMediaPlaylistItem
import com.android.purebilibili.core.plugin.js.ExternalMediaStream
import com.android.purebilibili.core.plugin.js.ExternalMediaSubtitle
import com.android.purebilibili.core.plugin.js.InstalledBiliPaiJsPlugin
import com.android.purebilibili.core.plugin.js.toExternalStreams
import com.android.purebilibili.core.plugin.js.toExternalSubtitles
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppModalBottomSheet
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.ProvideAppHapticScene
import com.android.purebilibili.core.ui.adaptive.AppHingePaneLayout
import com.android.purebilibili.core.ui.components.AppCircularProgressIndicator
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import com.android.purebilibili.core.ui.rememberAppChevronForwardIcon
import com.android.purebilibili.core.ui.rememberAppCollectionIcon
import com.android.purebilibili.core.ui.rememberAppCommentIcon
import com.android.purebilibili.core.ui.rememberAppHapticFeedback
import com.android.purebilibili.core.ui.rememberAppHeadphonesIcon
import com.android.purebilibili.core.ui.rememberAppPlayIcon
import com.android.purebilibili.core.ui.rememberAppRefreshIcon
import com.android.purebilibili.core.ui.rememberAppSpeedIcon
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.LocalAppOrientationPolicy
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.applyPlayerRequestedOrientation
import com.android.purebilibili.core.util.layoutHinges
import com.android.purebilibili.core.util.resolveAppBaseRequestedOrientation
import com.android.purebilibili.core.util.tabletopUpperViewportLayout
import com.android.purebilibili.danmaku.engine.DanmakuRenderConfig
import com.android.purebilibili.danmaku.engine.DanmakuRenderView
import com.android.purebilibili.danmaku.engine.DanmakuWindow
import com.android.purebilibili.feature.plugin.bpx.formatMediaDuration
import com.android.purebilibili.feature.video.danmaku.rememberPlayerDanmakuTargetFrameRateHz
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuStrokeWidthPx
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuTextSizePx
import com.android.purebilibili.feature.video.player.basicPlayerKeyboardShortcuts
import com.android.purebilibili.feature.video.state.applyAppPlaybackDefaults
import com.android.purebilibili.feature.video.state.createVideoLoadControl
import com.android.purebilibili.feature.video.ui.components.GlassSpeedNumber
import com.android.purebilibili.feature.video.ui.components.SpeedSelectionMenuDialog
import com.android.purebilibili.feature.video.ui.components.createVideoPlayerView
import com.android.purebilibili.feature.video.ui.components.playerFeedbackSurface
import com.android.purebilibili.feature.video.ui.components.rememberCompatibleVideoTextureSurface
import com.android.purebilibili.feature.video.ui.gesture.GestureLevelOverlayHost
import com.android.purebilibili.feature.video.ui.overlay.VideoProgressBar
import com.android.purebilibili.feature.video.ui.overlay.resolveVideoProgressBarLayoutPolicy
import com.android.purebilibili.feature.video.ui.section.VideoGestureMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 通用外部媒体播放器（服务 BPX 外部扩展与传统 `.bilipai.js`）：
 * 全面复用 BiliPai 原生播放器 UI 与触觉设施——`createVideoPlayerView`、`VideoProgressBar`（含章节吸附）、
 * `GestureLevelOverlayHost`、`playerFeedbackSurface`、`GlassSpeedNumber`、`SpeedSelectionMenuDialog`、
 * `AppMotionTokens` 与 `AppHapticScene` 场景化震动。
 */
@Composable
fun ExternalMediaPlayerScreen(
    launchId: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findPlayerActivity() }
    val appOrientationPolicy = LocalAppOrientationPolicy.current
    val appWindowAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val uiStyle = LocalAppUiStyle.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val scope = rememberCoroutineScope()
    val externalInteractionSettings by remember(context) {
        com.android.purebilibili.core.store.SettingsManager.getPlayerInteractionSettings(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember { com.android.purebilibili.core.store.PlayerInteractionSettings() }
    )
    val externalIsDarkTheme = com.android.purebilibili.core.ui.isAppInDarkTheme()
    val externalVolumeCapHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val externalVolumeCapSession = remember { com.android.purebilibili.feature.video.ui.section.VolumeGestureCapSession() }
    val request = remember(launchId) { ExternalMediaLaunchStore.get(launchId) }

    val controlHaptic = rememberAppHapticFeedback(AppHapticScene.CONTROLS)
    val gestureHaptic = rememberAppHapticFeedback(AppHapticScene.PLAYER_GESTURES)
    val seekHaptic = rememberAppHapticFeedback(AppHapticScene.PLAYER_SEEK)
    val menuHaptic = rememberAppHapticFeedback(AppHapticScene.MENUS)
    val actionHaptic = rememberAppHapticFeedback(AppHapticScene.VIDEO_ACTIONS)
    val refreshHaptic = rememberAppHapticFeedback(AppHapticScene.REFRESH)

    if (request == null) {
        AppScaffold(
            topBar = {
                AppTopBar(
                    title = stringResource(R.string.w15_ext_media_title),
                    navigationIcon = {
                        AppIconButton(onClick = onBack) {
                            AppIcon(rememberAppBackIcon(), contentDescription = stringResource(R.string.w15_back))
                        }
                    },
                )
            },
        ) { padding ->
            Box(modifier = Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                AppText(text = stringResource(R.string.w15_ext_req_expired), color = AppContentColors.secondaryText())
            }
        }
        return
    }

    LaunchedEffect(context) {
        withContext(Dispatchers.IO) { BpxExternalMediaStore.ensureLoaded(context) }
    }
    val mediaStoreState by BpxExternalMediaStore.stateFlow.collectAsState()

    var currentPlaylistIndex by remember(request.launchId) { mutableIntStateOf(request.currentPlaylistIndex) }
    val activePlaylistItem = request.playlist.getOrNull(currentPlaylistIndex)
    val bpxExtensionId = request.bpxResolver?.extensionId.orEmpty()
    val activeMediaId = activePlaylistItem?.mediaId ?: request.mediaId ?: activePlaylistItem?.id.orEmpty()
    val activeEpisodeId = activePlaylistItem?.episodeId ?: request.episodeId.orEmpty()
    val activeItemKey = activePlaylistItem?.id?.takeIf { it.isNotBlank() } ?: activeMediaId

    var resolvedTitle by remember(request.launchId, currentPlaylistIndex) {
        mutableStateOf(activePlaylistItem?.title ?: request.title)
    }
    var resolvedSubtitle by remember(request.launchId, currentPlaylistIndex) {
        mutableStateOf(activePlaylistItem?.subtitle ?: request.subtitle)
    }
    var resolvedIsLive by remember(request.launchId, currentPlaylistIndex) {
        mutableStateOf(activePlaylistItem?.isLive ?: request.isLive)
    }
    var activeStreams by remember(request.launchId, currentPlaylistIndex) {
        val initial = when {
            activePlaylistItem != null && activePlaylistItem.streams.isNotEmpty() -> activePlaylistItem.streams
            currentPlaylistIndex == request.currentPlaylistIndex -> request.streams
            else -> emptyList()
        }
        mutableStateOf(initial)
    }
    var selectedStreamIndex by remember(request.launchId, currentPlaylistIndex) {
        mutableIntStateOf(if (currentPlaylistIndex == request.currentPlaylistIndex) request.selectedStreamIndex else 0)
    }
    var activeSubtitles by remember(request.launchId, currentPlaylistIndex) {
        mutableStateOf(if (currentPlaylistIndex == request.currentPlaylistIndex) request.subtitles else emptyList())
    }
    var selectedSubtitleIndex by remember(request.launchId, currentPlaylistIndex, activeSubtitles) {
        mutableIntStateOf(activeSubtitles.indexOfFirst { it.isDefault })
    }
    var activeChapters by remember(request.launchId, currentPlaylistIndex) {
        mutableStateOf(if (currentPlaylistIndex == request.currentPlaylistIndex) request.chapters else emptyList())
    }
    var danmakuItems by remember(request.launchId, currentPlaylistIndex) {
        mutableStateOf(
            if (currentPlaylistIndex == request.currentPlaylistIndex) mapBpxDanmakuToItems(request.danmakuItems)
            else emptyList()
        )
    }
    var danmakuEnabled by remember(request.launchId) { mutableStateOf(true) }
    var backgroundPlaybackEnabled by remember(request.launchId) { mutableStateOf(false) }
    var playbackSpeed by remember(request.launchId) { mutableFloatStateOf(1.0f) }
    var isFullscreen by remember(request.launchId) { mutableStateOf(false) }
    var isInPipMode by remember(activity) {
        mutableStateOf(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity?.isInPictureInPictureMode == true)
    }
    var controlsVisible by remember(request.launchId) { mutableStateOf(true) }
    var controlsInteractionTick by remember(request.launchId) { mutableIntStateOf(0) }
    var isLongPressBoosting by remember(request.launchId) { mutableStateOf(false) }
    val supportsSystemPip = remember(context) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }
    var showPlaylistSheet by remember(request.launchId) { mutableStateOf(false) }
    var showSubtitleSheet by remember(request.launchId) { mutableStateOf(false) }
    var showSpeedDialog by remember(request.launchId) { mutableStateOf(false) }
    var resolving by remember(request.launchId, currentPlaylistIndex) { mutableStateOf(false) }
    var resolveError by remember(request.launchId, currentPlaylistIndex) { mutableStateOf<String?>(null) }
    var playbackError by remember(request.launchId, currentPlaylistIndex) { mutableStateOf<String?>(null) }
    var autoReResolveCount by remember(request.launchId, currentPlaylistIndex) { mutableIntStateOf(0) }
    var resolveTrigger by remember(request.launchId, currentPlaylistIndex) { mutableIntStateOf(0) }
    var playbackPositionMs by remember(request.launchId) { mutableLongStateOf(0L) }
    var playbackDurationMs by remember(request.launchId) { mutableLongStateOf(0L) }
    var bufferedPositionMs by remember(request.launchId) { mutableLongStateOf(0L) }
    var isScrubbingProgress by remember(request.launchId) { mutableStateOf(false) }
    var scrubDisplayPositionMs by remember(request.launchId) { mutableLongStateOf(0L) }
    var pendingResumePositionMs by remember(request.launchId, currentPlaylistIndex) { mutableStateOf<Long?>(null) }
    var resumeConsumed by remember(request.launchId, currentPlaylistIndex) { mutableStateOf(false) }

    // 原生亮度/音量手势浮层状态（复用 GestureLevelOverlayHost）与快进反馈胶囊状态。
    var activeGestureMode by remember(request.launchId) { mutableStateOf(VideoGestureMode.None) }
    var activeGesturePercent by remember(request.launchId) { mutableFloatStateOf(0f) }
    var seekFeedbackText by remember(request.launchId) { mutableStateOf<String?>(null) }

    val activeStream = activeStreams.getOrNull(selectedStreamIndex)
    val activeSubtitle = activeSubtitles.getOrNull(selectedSubtitleIndex)
    val effectiveIsLive = resolvedIsLive || activeStream?.isLive == true

    val isCurrentFavorited = remember(mediaStoreState.favorites, bpxExtensionId, activeItemKey) {
        bpxExtensionId.isNotBlank() && activeItemKey.isNotBlank() &&
            mediaStoreState.favorites.any { it.extensionId == bpxExtensionId && it.itemId == activeItemKey }
    }
    val favoriteIds = remember(mediaStoreState.favorites, bpxExtensionId) {
        mediaStoreState.favorites.filter { it.extensionId == bpxExtensionId }.map { it.itemId }.toSet()
    }

    // 读取断点续播位置。
    LaunchedEffect(bpxExtensionId, activeMediaId, activeEpisodeId, effectiveIsLive) {
        if (bpxExtensionId.isBlank() || activeMediaId.isBlank() || effectiveIsLive) {
            pendingResumePositionMs = null
            return@LaunchedEffect
        }
        pendingResumePositionMs = withContext(Dispatchers.IO) {
            BpxExternalMediaStore.getResumePositionMs(context, bpxExtensionId, activeMediaId, activeEpisodeId)
        }
    }

    val player = remember(context) {
        val created = ExoPlayer.Builder(context)
            .setLoadControl(createVideoLoadControl(context))
            .setRenderersFactory(
                createAppAudioRenderersFactory(context)
                    .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
                    .withAppVideoDecoderPreference(context)
            )
            .experimentalSetDynamicSchedulingEnabled(true)
            .applyAppPlaybackDefaults(context)
            .build()
            .withAppVideoDecoderDiagnostics(context)
        AbandonableResource(created) { it.release() }
    }.value

    val useTextureSurface = rememberCompatibleVideoTextureSurface(player)
    val latestTitle by rememberUpdatedState(resolvedTitle)
    val latestSubtitle by rememberUpdatedState(resolvedSubtitle)
    val latestIsLive by rememberUpdatedState(effectiveIsLive)
    val latestBackgroundPlayback by rememberUpdatedState(backgroundPlaybackEnabled)
    val latestIsInPip by rememberUpdatedState(isInPipMode)

    DisposableEffect(activity) {
        val componentActivity = activity as? ComponentActivity ?: return@DisposableEffect onDispose {}
        val listener = Consumer<PictureInPictureModeChangedInfo> { info ->
            isInPipMode = info.isInPictureInPictureMode
        }
        componentActivity.addOnPictureInPictureModeChangedListener(listener)
        onDispose { componentActivity.removeOnPictureInPictureModeChangedListener(listener) }
    }

    fun enterSystemPip() {
        if (!supportsSystemPip) return
        val hostActivity = activity ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        controlHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
        val size = player.videoSize
        val ratio = if (size.width > 0 && size.height > 0) {
            val raw = size.width.toFloat() / size.height.toFloat()
            when {
                raw < 0.5f -> Rational(1, 2)
                raw > 2.39f -> Rational(239, 100)
                else -> Rational(size.width, size.height)
            }
        } else {
            Rational(16, 9)
        }
        runCatching {
            val params = PictureInPictureParams.Builder().setAspectRatio(ratio).build()
            if (hostActivity.enterPictureInPictureMode(params)) {
                isInPipMode = true
            }
        }
    }

    fun persistCurrentVodProgress() {
        if (latestIsLive || bpxExtensionId.isBlank() || activeMediaId.isBlank()) return
        val pos = player.currentPosition
        val dur = player.duration.takeIf { it > 0L } ?: 0L
        val cover = activePlaylistItem?.coverUrl ?: request.coverUrl
        val kind = activePlaylistItem?.mediaKind ?: request.mediaKind
        val meta = activePlaylistItem?.meta?.takeIf { it.isNotEmpty() } ?: request.meta
        scope.launch(Dispatchers.IO) {
            BpxExternalMediaStore.saveProgress(
                context = context,
                extensionId = bpxExtensionId,
                mediaId = activeMediaId,
                episodeId = activeEpisodeId,
                title = latestTitle,
                subtitle = latestSubtitle,
                coverUrl = cover,
                mediaKind = kind,
                positionMs = pos,
                durationMs = dur,
                meta = meta,
            )
        }
    }

    fun toggleCurrentFavorite() {
        if (bpxExtensionId.isBlank() || activeItemKey.isBlank()) return
        actionHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
        scope.launch(Dispatchers.IO) {
            val added = BpxExternalMediaStore.toggleFavorite(
                context = context,
                item = BpxFavoriteMediaItem(
                    extensionId = bpxExtensionId,
                    itemId = activeItemKey,
                    mediaId = activeMediaId.takeIf { it.isNotBlank() },
                    title = latestTitle,
                    subtitle = latestSubtitle,
                    coverUrl = activePlaylistItem?.coverUrl ?: request.coverUrl,
                    mediaKind = activePlaylistItem?.mediaKind ?: request.mediaKind,
                    isLive = latestIsLive,
                    meta = activePlaylistItem?.meta?.takeIf { it.isNotEmpty() } ?: request.meta,
                    savedAtMs = System.currentTimeMillis(),
                ),
            )
            withContext(Dispatchers.Main) {
                AppStatusPillBus.showOrToast(context, if (added) "已收藏「$latestTitle」" else "已取消收藏")
            }
        }
    }

    fun toggleFullscreen(target: Boolean) {
        gestureHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
        isFullscreen = target
        controlsVisible = true
        controlsInteractionTick++
    }

    LaunchedEffect(isFullscreen, isInPipMode, activity, appOrientationPolicy) {
        val hostActivity = activity ?: return@LaunchedEffect
        if (isInPipMode) return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(hostActivity.window, hostActivity.window.decorView)
        if (isFullscreen) {
            hostActivity.applyPlayerRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            hostActivity.applyPlayerRequestedOrientation(resolveAppBaseRequestedOrientation(appOrientationPolicy))
        }
    }
    DisposableEffect(activity) {
        onDispose {
            val hostActivity = activity ?: return@onDispose
            WindowCompat.getInsetsController(hostActivity.window, hostActivity.window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }
    BackHandler(enabled = isFullscreen) { toggleFullscreen(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var resumePlaybackOnForeground by remember { mutableStateOf(false) }
    val danmakuRenderView = remember(context) { DanmakuRenderView(context) }
    DisposableEffect(danmakuRenderView) {
        onDispose { danmakuRenderView.releaseRenderer() }
    }
    DisposableEffect(player, lifecycleOwner, danmakuRenderView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    persistCurrentVodProgress()
                    val keepPlaying = latestBackgroundPlayback || latestIsInPip ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity?.isInPictureInPictureMode == true)
                    if (!keepPlaying) {
                        resumePlaybackOnForeground = player.playWhenReady
                        player.playWhenReady = false
                        player.pause()
                    }
                    danmakuRenderView.engine.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (resumePlaybackOnForeground) {
                        resumePlaybackOnForeground = false
                        if (player.playbackState == Player.STATE_IDLE && player.currentMediaItem != null) {
                            player.prepare()
                        }
                        player.playWhenReady = true
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            persistCurrentVodProgress()
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }

    // BPX 按需播放源解析。
    LaunchedEffect(request.launchId, currentPlaylistIndex, resolveTrigger) {
        val resolver = request.bpxResolver ?: return@LaunchedEffect
        val needsResolve = resolveTrigger > 0 || activeStreams.isEmpty() ||
            activeStreams.getOrNull(selectedStreamIndex)?.let { isStreamExpired(it, System.currentTimeMillis()) } == true
        if (!needsResolve) return@LaunchedEffect
        val targetMediaId = activeMediaId.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        resolving = true
        resolveError = null
        playbackError = null
        withContext(Dispatchers.IO) { BpxInstaller.ensureLoaded(context) }
        val record = BpxInstaller.extensionsFlow.value.firstOrNull {
            it.manifest.id == resolver.extensionId && it.enabled
        }
        val mount = record?.manifest?.mounts?.firstOrNull { m ->
            m.slot == "media.resolve" && (resolver.resolveMountId.isNullOrBlank() || m.id == resolver.resolveMountId)
        }
        if (record == null || mount == null) {
            resolving = false
            resolveError = "未找到可用的媒体解析扩展或扩展已停用"
            return@LaunchedEffect
        }
        val itemMeta = activePlaylistItem?.meta?.takeIf { it.isNotEmpty() } ?: request.meta
        BpxSandboxRuntime.runMediaResolve(
            context = context,
            record = record,
            mount = mount,
            mediaId = targetMediaId,
            episodeId = activeEpisodeId.takeIf { it.isNotBlank() },
            itemTitle = activePlaylistItem?.title ?: request.title,
            mediaKind = activePlaylistItem?.mediaKind ?: request.mediaKind,
            isLive = activePlaylistItem?.isLive ?: request.isLive,
            meta = itemMeta,
        ).onSuccess { result ->
            result.title?.takeIf { it.isNotBlank() }?.let { resolvedTitle = it }
            result.subtitle?.takeIf { it.isNotBlank() }?.let { resolvedSubtitle = it }
            resolvedIsLive = result.isLive || (activePlaylistItem?.isLive ?: request.isLive)
            val streams = result.toExternalStreams()
            activeStreams = streams
            selectedStreamIndex = result.defaultStreamIndex.coerceIn(0, streams.lastIndex.coerceAtLeast(0))
            activeSubtitles = result.toExternalSubtitles()
            activeChapters = result.chapters
            if (result.danmaku.isNotEmpty()) {
                danmakuItems = mapBpxDanmakuToItems(result.danmaku)
            }
            resolveError = null
        }.onFailure { err ->
            resolveError = err.message ?: "播放地址解析失败"
        }
        resolving = false
    }

    // 兼容传统 JS 第三方弹幕。
    val jsStore = remember(context) { BiliPaiJsPluginInstallStore.createDefault(context) }
    val jsRuntime = remember(context) { BiliPaiJsRuntime(context) }
    var legacyDanmakuPlugin by remember(request.danmakuPluginId) { mutableStateOf<InstalledBiliPaiJsPlugin?>(null) }
    LaunchedEffect(request.danmakuPluginId) {
        val pluginId = request.danmakuPluginId
        legacyDanmakuPlugin = if (pluginId.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            jsStore.readInstalled(pluginId)?.takeIf { it.enabled && it.manifest.supportsDanmaku }
        }
    }
    LaunchedEffect(legacyDanmakuPlugin, resolvedTitle) {
        val plugin = legacyDanmakuPlugin ?: return@LaunchedEffect
        if (resolvedTitle.isBlank()) return@LaunchedEffect
        jsRuntime.loadDanmuComments(installed = plugin, title = resolvedTitle).onSuccess { comments ->
            danmakuItems = mapJsDanmuCommentsToItems(comments)
        }
    }

    val systemDensity = context.resources.displayMetrics.density
    val danmakuRenderConfig = remember(systemDensity, isFullscreen) {
        val textSizePx = resolveDanmakuTextSizePx(systemDensity, fontScale = 1f, isFullscreen = isFullscreen)
        DanmakuRenderConfig(
            textSizePx = textSizePx,
            strokeWidthPx = resolveDanmakuStrokeWidthPx(systemDensity, strokeWidth = 1.5f),
            lineHeightPx = textSizePx * (64f / 48f),
        )
    }
    var externalVideoSurface by remember { mutableStateOf<View?>(null) }
    var externalPlaying by remember { mutableStateOf(player.isPlaying) }
    var isBuffering by remember { mutableStateOf(false) }
    val externalDanmakuHolding = danmakuEnabled && danmakuItems.isNotEmpty() && externalPlaying && !isInPipMode
    val externalTargetFrameRateHz = rememberPlayerDanmakuTargetFrameRateHz(
        danmakuRenderLoad = danmakuRenderView.danmakuRenderLoad,
        player = player,
        isPlaying = externalDanmakuHolding,
        videoSurfaceView = externalVideoSurface,
    )
    val externalTargetFrameRateState = rememberUpdatedState(externalTargetFrameRateHz)

    LaunchedEffect(danmakuItems, danmakuEnabled, activeStream?.url) {
        val engine = danmakuRenderView.engine
        if (danmakuEnabled && danmakuItems.isNotEmpty()) {
            engine.replaceWindow(
                DanmakuWindow(anchorSegment = 0, segmentIndices = listOf(0), items = danmakuItems),
                player.currentPosition,
            )
            if (player.isPlaying) engine.start(player.currentPosition) else engine.pause()
        } else {
            engine.clear()
        }
    }
    LaunchedEffect(externalTargetFrameRateHz, danmakuEnabled, danmakuItems.isNotEmpty()) {
        val engine = danmakuRenderView.engine
        engine.setTargetFrameRateHz(if (!danmakuEnabled || danmakuItems.isEmpty()) 0f else externalTargetFrameRateHz)
    }

    // 播放进度与内嵌字幕统一轮询（低频 250ms，避免重复循环）。
    val activeInlineCues = activeSubtitle?.takeIf { it.url.isNullOrBlank() && it.cues.isNotEmpty() }?.cues.orEmpty()
    LaunchedEffect(externalPlaying, controlsVisible, activeInlineCues, isScrubbingProgress) {
        if (!externalPlaying && !controlsVisible && activeInlineCues.isEmpty()) return@LaunchedEffect
        while (isActive) {
            playbackPositionMs = player.currentPosition.coerceAtLeast(0L)
            playbackDurationMs = player.duration.takeIf { it > 0L } ?: 0L
            bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L)
            if (!isScrubbingProgress) scrubDisplayPositionMs = playbackPositionMs
            delay(if (activeInlineCues.isNotEmpty() || controlsVisible) 250L else 1_000L)
        }
    }

    // 控制层播放中自动隐藏（3.5 秒）。
    LaunchedEffect(controlsVisible, controlsInteractionTick, externalPlaying, isScrubbingProgress) {
        if (controlsVisible && externalPlaying && !isScrubbingProgress) {
            delay(3_500L)
            controlsVisible = false
        }
    }

    // 定期落盘点播进度（每 8 秒）。
    LaunchedEffect(externalPlaying, effectiveIsLive, bpxExtensionId, activeMediaId, activeEpisodeId) {
        if (!externalPlaying || effectiveIsLive || bpxExtensionId.isBlank() || activeMediaId.isBlank()) return@LaunchedEffect
        while (isActive) {
            delay(8_000L)
            persistCurrentVodProgress()
        }
    }

    val latestCurrentPlaylistIndex by rememberUpdatedState(currentPlaylistIndex)
    val latestHasResolver by rememberUpdatedState(request.bpxResolver != null)
    val latestRetryCount by rememberUpdatedState(autoReResolveCount)
    DisposableEffect(player, danmakuEnabled, danmakuItems.isNotEmpty()) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                externalPlaying = isPlaying
                if (isPlaying) playbackError = null
                if (!danmakuEnabled || danmakuItems.isEmpty()) return
                if (isPlaying) {
                    danmakuRenderView.engine.start(player.currentPosition)
                    danmakuRenderView.engine.setTargetFrameRateHz(externalTargetFrameRateState.value)
                } else {
                    danmakuRenderView.engine.pause()
                    danmakuRenderView.engine.setTargetFrameRateHz(0f)
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                playbackPositionMs = newPosition.positionMs.coerceAtLeast(0L)
                if (!isScrubbingProgress) scrubDisplayPositionMs = playbackPositionMs
                if (!danmakuEnabled || danmakuItems.isEmpty()) return
                danmakuRenderView.engine.seekTo(newPosition.positionMs)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playbackDurationMs = player.duration.takeIf { it > 0L } ?: 0L
                }
                if (playbackState == Player.STATE_ENDED) {
                    persistCurrentVodProgress()
                    val nextIdx = resolveNextPlaylistIndex(
                        playlist = request.playlist,
                        currentIndex = latestCurrentPlaylistIndex,
                        isLive = latestIsLive,
                    )
                    if (nextIdx != null) {
                        currentPlaylistIndex = nextIdx
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                val detail = error.cause?.message?.takeIf { it.isNotBlank() } ?: error.errorCodeName
                if (shouldAttemptAutoReResolve(latestHasResolver, latestRetryCount)) {
                    autoReResolveCount += 1
                    resolveTrigger += 1
                } else {
                    playbackError = "播放失败：$detail"
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(playbackSpeed, effectiveIsLive, isLongPressBoosting) {
        val rate = when {
            effectiveIsLive -> 1.0f
            isLongPressBoosting -> maxOf(2.0f, playbackSpeed)
            else -> playbackSpeed
        }
        player.playbackParameters = PlaybackParameters(rate)
    }

    LaunchedEffect(activeStream, activeSubtitle?.url, activeSubtitle?.mimeType, activeSubtitle?.language) {
        val current = activeStream ?: return@LaunchedEffect
        playbackError = null
        val savedResume = if (!effectiveIsLive && !resumeConsumed) pendingResumePositionMs else null
        val resumePos = when {
            savedResume != null && savedResume > 0L -> {
                resumeConsumed = true
                AppStatusPillBus.showOrToast(context, "已从 ${formatMediaDuration(savedResume / 1000L)} 续播")
                savedResume
            }
            !effectiveIsLive && player.currentPosition > 0L && player.currentMediaItem != null -> player.currentPosition
            else -> C.TIME_UNSET
        }
        val remoteSubtitle = activeSubtitle?.takeIf { !it.url.isNullOrBlank() }
        val mediaSource = buildExternalMediaSource(
            context = context,
            title = resolvedTitle,
            stream = current,
            remoteSubtitle = remoteSubtitle,
        )
        player.setMediaSource(mediaSource)
        if (resumePos != C.TIME_UNSET) {
            player.seekTo(resumePos)
        }
        player.prepare()
        player.playWhenReady = true
    }

    val inlineSubtitleText = remember(activeInlineCues, playbackPositionMs) {
        findActiveInlineSubtitleText(activeInlineCues, playbackPositionMs)
    }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val progressLayoutPolicy = remember(screenWidthDp) { resolveVideoProgressBarLayoutPolicy(screenWidthDp) }
    val chapterViewPoints = remember(activeChapters, playbackDurationMs) {
        mapBpxChaptersToViewPoints(activeChapters, playbackDurationMs / 1000L)
    }
    val chromeFadeSpec = remember(uiStyle) { AppMotionTokens.resolveStandardSpec<Float>(uiStyle) }

    val externalMediaSurface: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .basicPlayerKeyboardShortcuts(player = player)
                .background(Color.Black),
        ) {
            val isTabletopPosture = appWindowAdaptiveInfo.posture == AppFoldPosture.Tabletop
            var videoHostTopInWindowPx by remember { mutableIntStateOf(0) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { coordinates ->
                        val topPx = coordinates.boundsInWindow().top.roundToInt()
                        if (videoHostTopInWindowPx != topPx) videoHostTopInWindowPx = topPx
                    }
                    .tabletopUpperViewportLayout(
                        enabled = isTabletopPosture,
                        adaptiveInfo = appWindowAdaptiveInfo,
                        hostTopInWindowPxProvider = { videoHostTopInWindowPx },
                    )
                    .pointerInput(player, effectiveIsLive, isInPipMode) {
                        if (isInPipMode) return@pointerInput
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                                controlsInteractionTick++
                            },
                            onDoubleTap = { offset ->
                                if (effectiveIsLive || player.duration <= 0L) {
                                    controlHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    if (player.isPlaying) player.pause() else player.play()
                                } else {
                                    val third = size.width / 3f
                                    when {
                                        offset.x < third -> {
                                            seekHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val target = (player.currentPosition - 10_000L).coerceAtLeast(0L)
                                            player.seekTo(target)
                                            seekFeedbackText = "-10s · ${formatMediaDuration(target / 1000L)}"
                                            scope.launch {
                                                delay(700L)
                                                if (seekFeedbackText?.startsWith("-10s") == true) seekFeedbackText = null
                                            }
                                        }
                                        offset.x > third * 2f -> {
                                            seekHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val target = (player.currentPosition + 10_000L).coerceAtMost(player.duration)
                                            player.seekTo(target)
                                            seekFeedbackText = "+10s · ${formatMediaDuration(target / 1000L)}"
                                            scope.launch {
                                                delay(700L)
                                                if (seekFeedbackText?.startsWith("+10s") == true) seekFeedbackText = null
                                            }
                                        }
                                        else -> {
                                            controlHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            if (player.isPlaying) player.pause() else player.play()
                                        }
                                    }
                                }
                            },
                            onLongPress = {
                                if (!effectiveIsLive && player.isPlaying) {
                                    gestureHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    isLongPressBoosting = true
                                }
                            },
                            onPress = {
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    if (isLongPressBoosting) {
                                        isLongPressBoosting = false
                                    }
                                }
                            },
                        )
                    }
                    .pointerInput(player, effectiveIsLive, activity, audioManager, isInPipMode, externalInteractionSettings, externalIsDarkTheme) {
                        if (isInPipMode) return@pointerInput
                        var mode = VideoGestureMode.None
                        var pendingSeekMs = 0L
                        var maxVolume = 15
                        var volumeFraction = 0f
                        var lastAppliedVolumeStep = -1
                        var currentBrightness = 0.5f
                        detectDragGestures(
                            onDragStart = { offset ->
                                if (offset.x < 24f || offset.x > size.width - 24f) {
                                    mode = VideoGestureMode.None
                                    return@detectDragGestures
                                }
                                mode = VideoGestureMode.None
                                pendingSeekMs = player.currentPosition.coerceAtLeast(0L)
                                maxVolume = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
                                val startVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                                volumeFraction = (startVol.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                                lastAppliedVolumeStep = startVol
                                externalVolumeCapSession.onStart(volumeFraction)
                                val attrBright = activity?.window?.attributes?.screenBrightness ?: -1f
                                currentBrightness = if (attrBright in 0f..1f) attrBright else 0.5f
                            },
                            onDrag = { change, dragAmount ->
                                if (mode == VideoGestureMode.None) {
                                    if (abs(dragAmount.x) > abs(dragAmount.y) && abs(dragAmount.x) > 8f) {
                                        if (!effectiveIsLive && player.duration > 0L) {
                                            mode = VideoGestureMode.Seek
                                            seekHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    } else if (abs(dragAmount.y) > 8f) {
                                        mode = if (change.position.x < size.width / 2f) {
                                            VideoGestureMode.Brightness
                                        } else {
                                            VideoGestureMode.Volume
                                        }
                                    }
                                }
                                when (mode) {
                                    VideoGestureMode.Seek -> {
                                        val durationMs = player.duration.coerceAtLeast(1L)
                                        val deltaMs = (dragAmount.x / size.width.coerceAtLeast(1)) * 90_000f
                                        pendingSeekMs = (pendingSeekMs + deltaMs.toLong()).coerceIn(0L, durationMs)
                                        scrubDisplayPositionMs = pendingSeekMs
                                        isScrubbingProgress = true
                                        seekFeedbackText = "${formatMediaDuration(pendingSeekMs / 1000L)} / ${formatMediaDuration(durationMs / 1000L)}"
                                    }
                                    VideoGestureMode.Brightness -> {
                                        val hostWindow = activity?.window ?: return@detectDragGestures
                                        val delta = -dragAmount.y / size.height.coerceAtLeast(1)
                                        currentBrightness = (currentBrightness + delta).coerceIn(0.02f, 1f)
                                        val lp = hostWindow.attributes
                                        lp.screenBrightness = currentBrightness
                                        hostWindow.attributes = lp
                                        activeGestureMode = VideoGestureMode.Brightness
                                        activeGesturePercent = currentBrightness
                                    }
                                    VideoGestureMode.Volume -> {
                                        val manager = audioManager ?: return@detectDragGestures
                                        val proposedFraction = com.android.purebilibili.feature.video.ui.section
                                            .resolveIncrementalLevelGestureValue(
                                                currentFraction = volumeFraction,
                                                dragDeltaY = dragAmount.y,
                                                gestureHeightPx = size.height.coerceAtLeast(1).toFloat(),
                                                gestureSensitivity = externalInteractionSettings.gestureSensitivity,
                                            )
                                        val capFraction = com.android.purebilibili.feature.video.ui.section
                                            .resolveEffectiveVolumeGestureCapFraction(
                                                maxPercent = externalInteractionSettings.volumeGestureMaxPercent,
                                                darkCapEnabled = externalInteractionSettings.volumeGestureDarkCapEnabled,
                                                darkMaxPercent = externalInteractionSettings.volumeGestureDarkMaxPercent,
                                                isDarkTheme = externalIsDarkTheme,
                                            )
                                        val nextFraction = externalVolumeCapSession.applyDrag(
                                            currentFraction = volumeFraction,
                                            proposedFraction = proposedFraction,
                                            capFraction = capFraction,
                                            context = context,
                                            scope = scope,
                                            haptic = externalVolumeCapHaptic,
                                            isStillInVolumeGesture = { mode == VideoGestureMode.Volume },
                                        )
                                        volumeFraction = nextFraction
                                        val nextVol = com.android.purebilibili.feature.video.ui.section
                                            .resolveVolumeStreamStepFromContinuousFraction(
                                                volumeFraction = nextFraction,
                                                maxVolumeStep = maxVolume,
                                            )
                                        if (nextVol != lastAppliedVolumeStep) {
                                            manager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                            lastAppliedVolumeStep = nextVol
                                        }
                                        activeGestureMode = VideoGestureMode.Volume
                                        activeGesturePercent = nextFraction
                                    }
                                    else -> Unit
                                }
                            },
                            onDragEnd = {
                                externalVolumeCapSession.onEnd(mode == VideoGestureMode.Volume)
                                if (mode == VideoGestureMode.Seek && !effectiveIsLive) {
                                    seekHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    player.seekTo(pendingSeekMs)
                                }
                                mode = VideoGestureMode.None
                                isScrubbingProgress = false
                                activeGestureMode = VideoGestureMode.None
                                seekFeedbackText = null
                            },
                            onDragCancel = {
                                externalVolumeCapSession.onCancel()
                                mode = VideoGestureMode.None
                                isScrubbingProgress = false
                                activeGestureMode = VideoGestureMode.None
                                seekFeedbackText = null
                            },
                        )
                    },
            ) {
                ReportActiveFoldableSurfaceView(active = true)
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        createVideoPlayerView(viewContext, useTextureSurface).apply {
                            this.player = player
                            useController = false
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { view ->
                        view.player = player
                        view.useController = false
                        externalVideoSurface = view.videoSurfaceView
                    },
                )
                if (!isInPipMode && danmakuEnabled && danmakuItems.isNotEmpty()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = {
                            danmakuRenderView.apply {
                                setRendererTouchable(false)
                                engine.updateConfig(danmakuRenderConfig)
                            }
                        },
                        update = { view -> view.engine.updateConfig(danmakuRenderConfig) },
                    )
                }

                // 复用 BiliPai 原生亮度 / 音量手势浮层（含三材质玻璃与线性马达刻度震动）。
                GestureLevelOverlayHost(
                    visible = !isInPipMode && (activeGestureMode == VideoGestureMode.Brightness || activeGestureMode == VideoGestureMode.Volume),
                    mode = activeGestureMode,
                    percentProvider = { activeGesturePercent },
                    compact = !isFullscreen,
                )

                // 复用 BiliPai 原生玻璃反馈胶囊：长按 2.0x 倍速与拖动/双击快进提示。
                if (!isInPipMode && isLongPressBoosting) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 20.dp)
                            .playerFeedbackSurface(RoundedCornerShape(999.dp), Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GlassSpeedNumber(
                            speed = maxOf(2.0f, playbackSpeed),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                        AppText("倍速播放中", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                if (!isInPipMode && !seekFeedbackText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .playerFeedbackSurface(RoundedCornerShape(14.dp), Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        AppText(
                            text = seekFeedbackText.orEmpty(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }

                if (!inlineSubtitleText.isNullOrBlank()) {
                    AppSurface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = if (controlsVisible && !isInPipMode) 72.dp else 22.dp),
                    ) {
                        AppText(
                            text = inlineSubtitleText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                // 原生风格播放器覆盖控制层（复用 VideoProgressBar 与 AppMotionTokens 动效）。
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isInPipMode && controlsVisible && !resolving && resolveError == null && playbackError == null,
                    enter = fadeIn(chromeFadeSpec),
                    exit = fadeOut(chromeFadeSpec),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    ExternalNativePlayerOverlay(
                        isFullscreen = isFullscreen,
                        isLive = effectiveIsLive,
                        isPlaying = externalPlaying,
                        title = resolvedTitle,
                        positionMs = playbackPositionMs,
                        displayPositionMs = if (isScrubbingProgress) scrubDisplayPositionMs else playbackPositionMs,
                        durationMs = playbackDurationMs,
                        bufferedPositionMs = bufferedPositionMs,
                        isScrubbing = isScrubbingProgress,
                        progressLayoutPolicy = progressLayoutPolicy,
                        chapterViewPoints = chapterViewPoints,
                        canFavorite = bpxExtensionId.isNotBlank() && activeItemKey.isNotBlank(),
                        isFavorited = isCurrentFavorited,
                        playlistCount = request.playlist.size,
                        onBackFromFullscreen = { toggleFullscreen(false) },
                        onToggleFavorite = ::toggleCurrentFavorite,
                        onOpenPlaylist = {
                            menuHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showPlaylistSheet = true
                        },
                        onTogglePlayPause = {
                            controlHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            controlsInteractionTick++
                            if (player.isPlaying) player.pause() else player.play()
                        },
                        onSeek = { targetMs ->
                            isScrubbingProgress = false
                            controlsInteractionTick++
                            player.seekTo(targetMs)
                        },
                        onSeekDragStart = { pos ->
                            isScrubbingProgress = true
                            scrubDisplayPositionMs = pos
                            controlsInteractionTick++
                        },
                        onSeekDragUpdate = { pos -> scrubDisplayPositionMs = pos },
                        onSeekDragCancel = { isScrubbingProgress = false },
                        onSeekLiveEdge = {
                            seekHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            controlsInteractionTick++
                            player.seekToDefaultPosition()
                            player.playWhenReady = true
                        },
                        onToggleFullscreen = { toggleFullscreen(!isFullscreen) },
                    )
                }

                if (resolving || (isBuffering && !isInPipMode)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (resolving) Color.Black.copy(alpha = 0.55f) else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AppCircularProgressIndicator(modifier = Modifier.size(32.dp))
                            if (resolving) {
                                AppText("正在解析播放源…", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            }
                        }
                    }
                }

                val visibleError = resolveError ?: playbackError
                if (visibleError != null && !resolving) {
                    ExternalMediaErrorOverlay(
                        message = visibleError,
                        hasFallbackLine = activeStreams.size > 1,
                        canReResolve = request.bpxResolver != null,
                        onRetry = {
                            refreshHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            playbackError = null
                            resolveError = null
                            if (request.bpxResolver != null) {
                                resolveTrigger += 1
                            } else {
                                player.prepare()
                                player.playWhenReady = true
                            }
                        },
                        onSwitchNextLine = {
                            if (activeStreams.size > 1) {
                                menuHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedStreamIndex = (selectedStreamIndex + 1) % activeStreams.size
                            }
                        },
                    )
                }
            }
            if (!isFullscreen && !isInPipMode) {
                ExternalMediaControlsStrip(
                    isLive = effectiveIsLive,
                    subtitle = resolvedSubtitle,
                    streams = activeStreams,
                    selectedStreamIndex = selectedStreamIndex,
                    onSelectStream = { idx ->
                        menuHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedStreamIndex = idx
                    },
                    chapters = if (effectiveIsLive) emptyList() else activeChapters,
                    onSeekChapter = { sec ->
                        seekHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        player.seekTo((sec * 1000.0).toLong().coerceAtLeast(0L))
                    },
                    hasSubtitles = activeSubtitles.isNotEmpty(),
                    activeSubtitleLabel = activeSubtitle?.label,
                    onOpenSubtitles = {
                        menuHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showSubtitleSheet = true
                    },
                    playbackSpeed = playbackSpeed,
                    onOpenSpeed = {
                        menuHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showSpeedDialog = true
                    },
                    hasDanmaku = danmakuItems.isNotEmpty() || legacyDanmakuPlugin != null,
                    danmakuEnabled = danmakuEnabled,
                    onToggleDanmaku = {
                        controlHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        danmakuEnabled = !danmakuEnabled
                    },
                    backgroundPlaybackEnabled = backgroundPlaybackEnabled,
                    onToggleBackgroundPlayback = {
                        controlHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        backgroundPlaybackEnabled = !backgroundPlaybackEnabled
                        AppStatusPillBus.showOrToast(
                            context,
                            if (backgroundPlaybackEnabled) "已开启后台继续播放" else "已关闭后台继续播放",
                        )
                    },
                    supportsSystemPip = supportsSystemPip,
                    onEnterPip = ::enterSystemPip,
                    canRefreshStream = request.bpxResolver != null,
                    onRefreshStream = {
                        refreshHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        autoReResolveCount = 0
                        resolveTrigger += 1
                    },
                    onSeekLiveEdge = {
                        seekHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        player.seekToDefaultPosition()
                        player.playWhenReady = true
                    },
                    playlistCount = request.playlist.size,
                    hasNextEpisode = resolveNextPlaylistIndex(request.playlist, currentPlaylistIndex, effectiveIsLive) != null,
                    onOpenPlaylist = {
                        menuHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showPlaylistSheet = true
                    },
                    onNextEpisode = {
                        menuHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        persistCurrentVodProgress()
                        resolveNextPlaylistIndex(request.playlist, currentPlaylistIndex, effectiveIsLive)?.let {
                            currentPlaylistIndex = it
                        }
                    },
                    onEnterFullscreen = { toggleFullscreen(true) },
                )
            }
        }
    }

    val latestExternalMediaSurface = rememberUpdatedState(externalMediaSurface)
    val movableExternalMediaSurface = remember {
        androidx.compose.runtime.movableContentOf { latestExternalMediaSurface.value() }
    }

    if (isFullscreen || isInPipMode) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            movableExternalMediaSurface()
        }
    } else {
        AppScaffold(
            topBar = {
                AppTopBar(
                    title = resolvedTitle.ifBlank { stringResource(R.string.w15_ext_media_title) },
                    navigationIcon = {
                        AppIconButton(onClick = onBack) {
                            AppIcon(rememberAppBackIcon(), contentDescription = stringResource(R.string.w15_back))
                        }
                    },
                    actions = {
                        if (bpxExtensionId.isNotBlank() && activeItemKey.isNotBlank()) {
                            AppIconButton(onClick = ::toggleCurrentFavorite) {
                                AppIcon(
                                    rememberAppBookmarkIcon(),
                                    contentDescription = if (isCurrentFavorited) "取消收藏" else "收藏",
                                    tint = if (isCurrentFavorited) AppContentColors.accent() else AppContentColors.primaryText(),
                                )
                            }
                        }
                        if (request.playlist.size > 1) {
                            AppIconButton(
                                onClick = {
                                    menuHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showPlaylistSheet = true
                                },
                            ) {
                                AppIcon(
                                    rememberAppCollectionIcon(),
                                    contentDescription = if (effectiveIsLive) "频道列表" else "选集列表",
                                )
                            }
                        }
                        AppIconButton(onClick = { toggleFullscreen(true) }) {
                            AppIcon(Icons.Rounded.Fullscreen, contentDescription = "全屏播放")
                        }
                    },
                )
            },
        ) { padding ->
            Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                if (appWindowAdaptiveInfo.foldingFeature.layoutHinges().any { it.isOccluding }) {
                    AppHingePaneLayout(
                        modifier = Modifier.fillMaxSize(),
                        primaryContent = movableExternalMediaSurface,
                    )
                } else {
                    movableExternalMediaSurface()
                }
            }
        }
    }

    if (showPlaylistSheet && request.playlist.isNotEmpty()) {
        ProvideAppHapticScene(AppHapticScene.MENUS) {
            ExternalMediaPlaylistSheet(
                title = if (effectiveIsLive) "频道列表（${request.playlist.size}）" else "选集列表（${request.playlist.size}）",
                items = request.playlist,
                currentIndex = currentPlaylistIndex,
                favoriteIds = favoriteIds,
                onSelect = { index ->
                    menuHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    showPlaylistSheet = false
                    if (index != currentPlaylistIndex) {
                        persistCurrentVodProgress()
                        currentPlaylistIndex = index
                    }
                },
                onDismiss = { showPlaylistSheet = false },
            )
        }
    }

    if (showSubtitleSheet && activeSubtitles.isNotEmpty()) {
        ProvideAppHapticScene(AppHapticScene.MENUS) {
            ExternalMediaOptionSheet(
                title = "外挂字幕",
                options = listOf("关闭字幕") + activeSubtitles.map { it.label },
                selectedIndex = selectedSubtitleIndex + 1,
                onSelect = { idx ->
                    menuHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    selectedSubtitleIndex = idx - 1
                    showSubtitleSheet = false
                },
                onDismiss = { showSubtitleSheet = false },
            )
        }
    }

    // 复用 BiliPai 原生倍速选择弹窗（自动适配 MD3 / Miuix / 液态玻璃与触觉）。
    if (showSpeedDialog && !effectiveIsLive) {
        SpeedSelectionMenuDialog(
            currentSpeed = playbackSpeed,
            onSpeedSelected = { speed ->
                menuHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                playbackSpeed = speed
                showSpeedDialog = false
            },
            onDismiss = { showSpeedDialog = false },
        )
    }
}

@Composable
private fun ExternalNativePlayerOverlay(
    isFullscreen: Boolean,
    isLive: Boolean,
    isPlaying: Boolean,
    title: String,
    positionMs: Long,
    displayPositionMs: Long,
    durationMs: Long,
    bufferedPositionMs: Long,
    isScrubbing: Boolean,
    progressLayoutPolicy: com.android.purebilibili.feature.video.ui.overlay.VideoProgressBarLayoutPolicy,
    chapterViewPoints: List<com.android.purebilibili.data.model.response.ViewPoint>,
    canFavorite: Boolean,
    isFavorited: Boolean,
    playlistCount: Int,
    onBackFromFullscreen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenPlaylist: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekDragStart: (Long) -> Unit,
    onSeekDragUpdate: (Long) -> Unit,
    onSeekDragCancel: () -> Unit,
    onSeekLiveEdge: () -> Unit,
    onToggleFullscreen: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (isFullscreen) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent))
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppIconButton(onClick = onBackFromFullscreen) {
                    AppIcon(rememberAppBackIcon(), contentDescription = "退出全屏", tint = Color.White)
                }
                if (isLive) ExternalMediaLiveBadge()
                AppText(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (canFavorite) {
                    AppIconButton(onClick = onToggleFavorite) {
                        AppIcon(
                            rememberAppBookmarkIcon(),
                            contentDescription = if (isFavorited) "取消收藏" else "收藏",
                            tint = if (isFavorited) Color(0xFFFFD54F) else Color.White,
                        )
                    }
                }
                if (playlistCount > 1) {
                    AppTextButton(onClick = onOpenPlaylist) {
                        AppText(if (isLive) "换台" else "选集", color = Color.White)
                    }
                }
            }
        }

        // 中央播放/暂停按钮（复用玻璃反馈表面）
        AppSurface(
            onClick = onTogglePlayPause,
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.45f),
            modifier = Modifier.align(Alignment.Center).size(54.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                AppIcon(
                    imageVector = if (isPlaying) Icons.Outlined.Pause else rememberAppPlayIcon(),
                    contentDescription = if (isPlaying) "暂停" else "播放",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        // 底部控制栏（复用 BiliPai 原生 VideoProgressBar）
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (!isLive && durationMs > 0L) {
                VideoProgressBar(
                    currentPosition = positionMs,
                    displayPositionMs = displayPositionMs,
                    duration = durationMs,
                    bufferedPosition = bufferedPositionMs,
                    isSeekScrubbing = isScrubbing,
                    layoutPolicy = progressLayoutPolicy,
                    onSeek = onSeek,
                    onSeekDragStart = onSeekDragStart,
                    onSeekDragUpdate = onSeekDragUpdate,
                    onSeekDragCancel = onSeekDragCancel,
                    viewPoints = chapterViewPoints,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppIconButton(onClick = onTogglePlayPause) {
                    AppIcon(
                        imageVector = if (isPlaying) Icons.Outlined.Pause else rememberAppPlayIcon(),
                        contentDescription = if (isPlaying) "暂停" else "播放",
                        tint = Color.White,
                    )
                }
                if (isLive) {
                    ExternalMediaLiveBadge()
                    AppTextButton(onClick = onSeekLiveEdge) {
                        AppText("回到实时", color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                } else {
                    AppText(
                        text = "${formatMediaDuration(displayPositionMs / 1000L)} / ${formatMediaDuration(durationMs / 1000L)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                }
                AppIconButton(onClick = onToggleFullscreen) {
                    AppIcon(
                        imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = if (isFullscreen) "退出全屏" else "全屏播放",
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

private fun buildExternalMediaSource(
    context: Context,
    title: String,
    stream: ExternalMediaStream,
    remoteSubtitle: ExternalMediaSubtitle?,
): MediaSource {
    val httpFactory = OkHttpDataSource.Factory(NetworkModule.externalMediaOkHttpClient)
        .setDefaultRequestProperties(stream.headers)
    val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
    val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

    val metadata = MediaMetadata.Builder().setTitle(title).build()
    val videoItemBuilder = MediaItem.Builder()
        .setUri(stream.url)
        .setMediaMetadata(metadata)
        .setMimeType(resolveExternalMediaMimeType(stream.url, stream.mimeType))

    if (remoteSubtitle != null && !remoteSubtitle.url.isNullOrBlank()) {
        val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(remoteSubtitle.url))
            .setMimeType(resolveExternalSubtitleMimeType(remoteSubtitle.url, remoteSubtitle.mimeType))
            .setLanguage(remoteSubtitle.language ?: "und")
            .setLabel(remoteSubtitle.label)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        videoItemBuilder.setSubtitleConfigurations(listOf(subConfig))
    }

    val videoSource = mediaSourceFactory.createMediaSource(videoItemBuilder.build())
    val audioUrl = stream.audioUrl?.takeIf { it.isNotBlank() } ?: return videoSource
    val audioItem = MediaItem.Builder()
        .setUri(audioUrl)
        .setMimeType(resolveExternalMediaMimeType(audioUrl, null))
        .build()
    val audioSource = mediaSourceFactory.createMediaSource(audioItem)
    return MergingMediaSource(true, videoSource, audioSource)
}

@Composable
private fun ExternalMediaLiveBadge() {
    AppSurface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE53935)) {
        AppText(
            text = "LIVE",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ExternalMediaErrorOverlay(
    message: String,
    hasFallbackLine: Boolean,
    canReResolve: Boolean,
    onRetry: () -> Unit,
    onSwitchNextLine: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppText(text = message, style = MaterialTheme.typography.bodyMedium, color = Color.White, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppPrimaryButton(text = if (canReResolve) "重新解析" else "重试", onClick = onRetry)
                if (hasFallbackLine) {
                    AppTextButton(onClick = onSwitchNextLine) { AppText("切换备用线路", color = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun ExternalMediaControlsStrip(
    isLive: Boolean,
    subtitle: String?,
    streams: List<ExternalMediaStream>,
    selectedStreamIndex: Int,
    onSelectStream: (Int) -> Unit,
    chapters: List<BpxPlayerMarkerItem>,
    onSeekChapter: (Double) -> Unit,
    hasSubtitles: Boolean,
    activeSubtitleLabel: String?,
    onOpenSubtitles: () -> Unit,
    playbackSpeed: Float,
    onOpenSpeed: () -> Unit,
    hasDanmaku: Boolean,
    danmakuEnabled: Boolean,
    onToggleDanmaku: () -> Unit,
    backgroundPlaybackEnabled: Boolean,
    onToggleBackgroundPlayback: () -> Unit,
    supportsSystemPip: Boolean,
    onEnterPip: () -> Unit,
    canRefreshStream: Boolean,
    onRefreshStream: () -> Unit,
    onSeekLiveEdge: () -> Unit,
    playlistCount: Int,
    hasNextEpisode: Boolean,
    onOpenPlaylist: () -> Unit,
    onNextEpisode: () -> Unit,
    onEnterFullscreen: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isLive || !subtitle.isNullOrBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isLive) ExternalMediaLiveBadge()
                if (!subtitle.isNullOrBlank()) {
                    AppText(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isLive) {
                AppFilterChip(selected = false, onClick = onSeekLiveEdge, label = { AppText("回到实时") })
            }
            if (canRefreshStream) {
                AppFilterChip(
                    selected = false,
                    onClick = onRefreshStream,
                    leadingIcon = { AppIcon(rememberAppRefreshIcon(), contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { AppText("刷新源") },
                )
            }
            if (playlistCount > 1) {
                AppFilterChip(
                    selected = false,
                    onClick = onOpenPlaylist,
                    label = { AppText(if (isLive) "频道 ($playlistCount)" else "选集 ($playlistCount)") },
                )
            }
            if (hasNextEpisode) {
                AppFilterChip(
                    selected = false,
                    onClick = onNextEpisode,
                    leadingIcon = { AppIcon(rememberAppChevronForwardIcon(), contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { AppText("下一集") },
                )
            }
            if (!isLive) {
                AppFilterChip(
                    selected = playbackSpeed != 1.0f,
                    onClick = onOpenSpeed,
                    leadingIcon = { AppIcon(rememberAppSpeedIcon(), contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { AppText("${playbackSpeed}x") },
                )
            }
            if (hasSubtitles) {
                AppFilterChip(
                    selected = activeSubtitleLabel != null,
                    onClick = onOpenSubtitles,
                    leadingIcon = { AppIcon(rememberAppCommentIcon(), contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { AppText(activeSubtitleLabel ?: "字幕") },
                )
            }
            if (hasDanmaku) {
                AppFilterChip(
                    selected = danmakuEnabled,
                    onClick = onToggleDanmaku,
                    label = { AppText(stringResource(R.string.w15_danmaku)) },
                )
            }
            AppFilterChip(
                selected = backgroundPlaybackEnabled,
                onClick = onToggleBackgroundPlayback,
                leadingIcon = { AppIcon(rememberAppHeadphonesIcon(), contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { AppText("后台播") },
            )
            if (supportsSystemPip) {
                AppFilterChip(selected = false, onClick = onEnterPip, label = { AppText("画中画") })
            }
            AppFilterChip(
                selected = false,
                onClick = onEnterFullscreen,
                leadingIcon = { AppIcon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { AppText("全屏") },
            )
        }
        if (streams.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                streams.forEachIndexed { index, mediaStream ->
                    val suffix = if (!mediaStream.audioUrl.isNullOrBlank()) " · 音画合成" else ""
                    val label = mediaStream.title.ifBlank {
                        mediaStream.quality ?: stringResource(R.string.w15_line_n_fmt, index + 1)
                    } + suffix
                    AppFilterChip(
                        selected = index == selectedStreamIndex,
                        onClick = { onSelectStream(index) },
                        label = { AppText(label) },
                    )
                }
            }
        }
        if (chapters.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                chapters.forEach { chapter ->
                    val label = "${formatMediaDuration(chapter.startSec.toLong())} ${chapter.label}".trim()
                    AppFilterChip(selected = false, onClick = { onSeekChapter(chapter.startSec) }, label = { AppText(label) })
                }
            }
        }
    }
}

@Composable
private fun ExternalMediaPlaylistSheet(
    title: String,
    items: List<ExternalMediaPlaylistItem>,
    currentIndex: Int,
    favoriteIds: Set<String>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.72f
    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppText(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AppContentColors.primaryText())
            LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(
                    items = items,
                    key = { idx, item -> "${item.id}:$idx" },
                    contentType = { _, _ -> "external_playlist_item" },
                ) { index, item ->
                    val selected = index == currentIndex
                    val isFav = item.id in favoriteIds || (item.mediaId != null && item.mediaId in favoriteIds)
                    AppSurface(
                        onClick = { onSelect(index) },
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                AppText(
                                    text = if (isFav) "★ ${item.title}" else item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else AppContentColors.primaryText(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                item.subtitle?.takeIf { it.isNotBlank() }?.let { sub ->
                                    AppText(sub, style = MaterialTheme.typography.labelSmall, color = AppContentColors.secondaryText(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            item.badge?.takeIf { it.isNotBlank() }?.let { badge ->
                                AppText(badge, style = MaterialTheme.typography.labelSmall, color = AppContentColors.accent())
                            }
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                AppTextButton(onClick = onDismiss) { AppText("关闭") }
            }
        }
    }
}

@Composable
private fun ExternalMediaOptionSheet(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppText(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = AppContentColors.primaryText(), modifier = Modifier.padding(bottom = 4.dp))
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                AppSurface(
                    onClick = { onSelect(index) },
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppText(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else AppContentColors.primaryText(),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(1.dp))
        }
    }
}

private tailrec fun Context.findPlayerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findPlayerActivity()
    else -> null
}
