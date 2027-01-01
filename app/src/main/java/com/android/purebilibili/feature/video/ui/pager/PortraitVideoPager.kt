@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.android.purebilibili.feature.video.ui.pager

import com.android.purebilibili.core.store.withDislikedVideoFeedback
import com.android.purebilibili.feature.video.ui.overlay.rememberPlayerQualityOptions
import com.android.purebilibili.feature.video.ui.components.GlassSpeedNumber
import com.android.purebilibili.feature.video.ui.components.PlayerFeedbackNumber
import com.android.purebilibili.feature.video.ui.components.playerFeedbackSurface
import androidx.compose.foundation.layout.navigationBarsPadding
import com.android.purebilibili.feature.video.ui.section.PlayerSurfaceGlassLayer
import com.android.purebilibili.core.util.toUserFriendlyMessage

import com.android.purebilibili.feature.download.downloadAudioBackupUrls
import com.android.purebilibili.core.player.isInMultiWindowPlaybackMode
import com.android.purebilibili.core.player.rememberVisiblePlaybackWorkActive
import com.android.purebilibili.core.player.withAppVideoDecoderDiagnostics
import com.android.purebilibili.core.player.withAppVideoDecoderPreference
import com.android.purebilibili.feature.video.state.applyAppPlaybackDefaults

import com.android.purebilibili.feature.video.ui.gesture.detectPlayerTapGestures
import com.android.purebilibili.feature.video.danmaku.resolvePortraitDanmakuUpperRegion
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuLayerLineHeightPx
import com.android.purebilibili.feature.video.danmaku.resolveDanmakuTextSizePx
import com.android.purebilibili.feature.video.ui.section.DanmakuViewportHost

import com.android.purebilibili.data.repository.playableVideoQualityIds
import com.android.purebilibili.data.repository.advertisedVideoQualityIds
import com.android.purebilibili.feature.video.playback.next.NextWatchSuggestion
import com.android.purebilibili.feature.video.playback.next.isSeasonEpisode
import com.android.purebilibili.feature.video.playback.next.resolveCollectionNextWatch
import com.android.purebilibili.feature.video.ui.overlay.NextWatchOverlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import com.android.purebilibili.feature.video.screen.VideoDetailDanmakuContextMenu
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.flow.first
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import com.android.purebilibili.core.ui.components.AppButton
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.LocalAppBulletinController
import com.android.purebilibili.core.ui.components.appScrollBoundaryHaptics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowInsetsControllerCompat
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppWindowSystemUiController
import com.android.purebilibili.feature.video.screen.VideoDetailHiddenSystemBars
import com.android.purebilibili.feature.video.screen.VideoDetailSystemBarsApplySpec
import com.android.purebilibili.feature.video.screen.applyVideoDetailSystemBarsSpec
import com.android.purebilibili.feature.video.screen.findActivity
import com.android.purebilibili.feature.video.screen.resolveVideoDetailSystemBarsApplySpec
import com.android.purebilibili.feature.video.screen.resolveVideoDetailSystemBarsVisibilityPolicy
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.PlaybackException
import com.android.purebilibili.feature.video.ui.section.requiresHdrSurfaceOutput
import com.android.purebilibili.feature.video.ui.section.isPlayerViewportZoomed
import com.android.purebilibili.feature.video.ui.section.shouldKeepVideoPlaybackAwake
import com.android.purebilibili.feature.video.ui.section.shouldShowLongPressSpeedFeedback
import com.android.purebilibili.feature.video.ui.section.shouldShowLongPressSpeedHintCloseButton
import com.android.purebilibili.feature.video.ui.section.shouldUseTextureSurfaceForFlip
import com.android.purebilibili.feature.video.ui.section.resolveHorizontalSeekDeltaMs
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.android.purebilibili.core.network.NetworkModule
import android.os.SystemClock
import com.android.purebilibili.core.player.HiResCompatibleRenderersFactory
import com.android.purebilibili.core.player.SeekTickHapticPolicy
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.core.util.NetworkUtils
import com.android.purebilibili.core.util.VideoTrackCapabilities
import com.android.purebilibili.plugin.sdk.PlaybackCdnPlugin
import com.android.purebilibili.feature.plugin.PlaybackCdnPreference
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.PlaybackCompletionBehavior
import com.android.purebilibili.core.store.PortraitDanmakuDisplayAreaMode
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.core.util.AppImageLoadPriority
import com.android.purebilibili.core.util.BackgroundLane
import com.android.purebilibili.core.util.backgroundImagePreload
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.model.response.Dash
import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.Stat
import com.android.purebilibili.data.model.response.UgcSeason
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.PlayerBackgroundPlaybackSessions
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.danmaku.rememberIsolatedDanmakuManager
import com.android.purebilibili.feature.video.playback.session.PlaybackSeekSessionState
import com.android.purebilibili.feature.video.playback.session.SEEK_PLAYBACK_RECOVERY_DELAY_MS
import com.android.purebilibili.feature.video.playback.session.shouldAttemptPlaybackRecoveryAfterSeek
import com.android.purebilibili.feature.video.playback.session.shouldShowPlaybackRecoveryUiAfterSeek
import com.android.purebilibili.feature.video.playback.session.cancelPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.finishPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.shouldUsePlaybackSeekSessionPosition
import com.android.purebilibili.feature.video.playback.session.startPlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.session.syncPlaybackSeekSession
import com.android.purebilibili.feature.video.playback.session.updatePlaybackSeekInteraction
import com.android.purebilibili.feature.video.playback.audio.AudioQualityOption
import com.android.purebilibili.feature.video.playback.audio.collectAudioStreamCandidates
import com.android.purebilibili.feature.video.playback.audio.resolveRequestedAudioQuality
import com.android.purebilibili.feature.video.ui.overlay.PlayerProgress
import com.android.purebilibili.feature.video.ui.components.UpPreviewSheet
import com.android.purebilibili.feature.video.ui.components.UP_PREVIEW_SHEET_HEIGHT_FRACTION
import com.android.purebilibili.feature.video.ui.components.resolvePortraitOverlaySheetExpansion
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.resolveSafeVideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.toDanmakuMaskScaleMode
import com.android.purebilibili.feature.video.ui.overlay.FullscreenDoubleTapAction
import com.android.purebilibili.feature.video.ui.overlay.PortraitSubtitleHost
import com.android.purebilibili.feature.video.ui.overlay.nextFullscreenSeekFeedbackEvent
import com.android.purebilibili.feature.video.ui.overlay.resolveFullscreenDoubleTapAction
import com.android.purebilibili.feature.video.ui.overlay.resolvePortraitLetterboxBarHeightPx
import com.android.purebilibili.feature.video.ui.overlay.rememberPlaybackNetworkSpeed
import com.android.purebilibili.feature.video.subtitle.SubtitleAutoPreference
import com.android.purebilibili.feature.video.subtitle.isSubtitleFeatureEnabledForUser
import com.android.purebilibili.feature.video.player.resolveHandleAudioFocusByPolicy
import com.android.purebilibili.feature.video.ui.section.FOREGROUND_SURFACE_RECOVERY_DELAY_MS
import com.android.purebilibili.feature.video.ui.section.resolveLongPressPlaybackParameters
import com.android.purebilibili.feature.video.ui.section.rebindPlayerSurfaceIfNeeded
import com.android.purebilibili.feature.video.ui.section.recoverPausedVideoOutput
import com.android.purebilibili.feature.video.ui.section.resolveRelativeSeekTargetPosition
import com.android.purebilibili.feature.video.ui.section.shouldKickPlaybackAfterSurfaceRecovery
import com.android.purebilibili.feature.video.ui.section.DANMAKU_DURATION_READY_WAIT_INTERVAL_MS
import com.android.purebilibili.feature.video.ui.section.DANMAKU_DURATION_READY_WAIT_MAX_MS
import com.android.purebilibili.feature.video.ui.section.resolveDanmakuDurationHintMs
import com.android.purebilibili.feature.video.ui.section.shouldWaitForDanmakuDuration
import com.android.purebilibili.feature.video.viewmodel.PlaybackEndAction
import com.android.purebilibili.feature.video.viewmodel.CommentSubjectKey
import com.android.purebilibili.feature.video.viewmodel.resolveReplyCount
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoCommentViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoComposerViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementViewModel
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementUiState
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementEvent
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementSeed
import com.android.purebilibili.feature.video.viewmodel.VideoSubjectSnapshot
import com.android.purebilibili.feature.video.viewmodel.VideoSupplementViewModel
import com.android.purebilibili.feature.video.viewmodel.toEngagementSeed
import com.android.purebilibili.feature.video.viewmodel.toSupplementSeed
import com.android.purebilibili.feature.video.viewmodel.resolvePlaybackCompletionRepeatMode
import com.android.purebilibili.feature.video.viewmodel.resolvePlaybackEndAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R


internal enum class PortraitFavoriteAction {
    ToggleFavorite,
    OpenFavoriteFolders
}

internal enum class PortraitDanmakuSurfaceMode {
    VideoViewport,
    Page,
    FullScreen,
}

private data class PortraitPrefetchWindowState(
    val anchorPage: Int,
    val candidatePage: Int?,
    val warmAnchor: Boolean,
    val pageCount: Int,
)

private data class PortraitPlaybackRecoverySnapshot(
    val bvid: String,
    val cid: Long,
    val positionMs: Long,
    val playWhenReady: Boolean,
)

private data class PortraitPlaybackFailure(
    val generation: Int,
    val snapshot: PortraitPlaybackRecoverySnapshot,
    val message: String,
    val isPlayerError: Boolean = false,
)

@androidx.compose.runtime.Immutable
private data class PortraitVideoSurfaceHostParams(
    val session: com.android.purebilibili.feature.video.ui.components.PortraitVideoEnhancementSession,
    val preferTexture: Boolean,
    val resizeMode: Int,
    val keepScreenOn: Boolean,
    val flippedHorizontal: Boolean,
    val flippedVertical: Boolean,
    val surfaceVisible: Boolean,
    val contentAspectRatio: Float,
    val onPlayerViewChanged: (PlayerView?) -> Unit,
)

/**
 * 竖屏无缝滑动播放页面 (TikTok Style)
 * 
 * @param initialBvid 初始视频 BVID
 * @param initialInfo 初始视频详情
 * @param recommendations 推荐视频列表
 * @param onBack 返回回调
 * @param onVideoChange 切换视频回调 (当滑动到新视频时通知外部)
 */

@UnstableApi
@Composable
fun PortraitVideoPager(
    initialBvid: String,
    initialInfo: ViewInfo,
    recommendations: List<RelatedVideo>,
    recommendationsManagedExternally: Boolean = false,
    recommendationLoadInProgress: Boolean = false,
    recommendationLoadError: String? = null,
    onLoadMoreRecommendations: () -> Unit = {},
    onlyVerticalRecommendations: Boolean = true,
    isActive: Boolean = true,
    collectDanmakuReceipts: Boolean = true,
    entryTransitionInProgress: Boolean = false,
    ownsSystemBars: Boolean = true,
    onBack: () -> Unit,
    onHomeClick: () -> Unit = onBack,
    onVideoChange: (String) -> Unit,
    /** 播放器准备切换媒体时同步：(bvid, requested/resolved cid, coverUrl)。 */
    onPlaybackIdentityChange: (String, Long, String) -> Unit = { _, _, _ -> },
    viewModel: VideoPlaybackViewModel,
    engagementViewModel: VideoEngagementViewModel,
    sharedPlayer: ExoPlayer? = null,
    useTextureSurfaceForNavigation: Boolean = false,
    isPlayerSurfaceReady: Boolean = true,
    /**
     * 系统小窗（PiP）：竖屏流只保留播放面。窗口由系统接管触摸，装饰层（标题 / 互动 /
     * 进度条 / 下一集提示）在小窗里既不可用也不该跟随缩放，因此整体不合成。
     */
    isInPipMode: Boolean = false,
    initialStartPositionMs: Long = 0L,
    /**
     * 竖屏流进度同步：(bvid, positionMs, cid, coverUrl)。
     * cover 必须是当前页封面，供切回横屏时避免闪成路由首个视频封面。
     */
    onProgressUpdate: (String, Long, Long, String) -> Unit = { _, _, _, _ -> },
    /** 离开竖屏前快照：(bvid, positionMs, cid, coverUrl)。 */
    onExitSnapshot: (String, Long, Long, String) -> Unit = { _, _, _, _ -> },
    onSearchClick: () -> Unit = {},
    onUserClick: (Long) -> Unit,
    onExitFullscreen: () -> Unit,
    menuActions: com.android.purebilibili.feature.video.ui.overlay.PiliPlayerMenuActions =
        com.android.purebilibili.feature.video.ui.overlay.PiliPlayerMenuActions(),
    onOpenBilibiliLink: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val favoriteQuickSaveDefaultFolder by com.android.purebilibili.core.store.FavoriteInteractionSettingsStore
        .getQuickSaveDefaultFolder(context)
        .collectAsStateWithLifecycle(initialValue = false)
    val activity = remember(context) { context.findActivity() }
    val window = activity?.window
    val insetsController = remember(window, view) {
        if (window != null) WindowInsetsControllerCompat(window, view) else null
    }
    val hideGlobalStatusBar = com.android.purebilibili.core.ui.LocalHideGlobalStatusBar.current
    // 独立竖屏流自行管理系统栏；详情内的播放器由详情页统一管理。
    PortraitPagerSystemBarsEffect(
        ownsSystemBars = ownsSystemBars,
        isActive = isActive,
        window = window,
        insetsController = insetsController,
        hideGlobalStatusBar = hideGlobalStatusBar,
    )
    val composerViewModel: VideoComposerViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(key = "portrait_composer_$initialBvid")
    val supplementViewModel: VideoSupplementViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(key = "portrait_supplement_$initialBvid")
    val commentViewModel: VideoCommentViewModel =
        androidx.lifecycle.viewmodel.compose.viewModel(
            key = "portrait_comments_$initialBvid"
        )
    val playbackDomainState by viewModel.uiState.collectAsStateWithLifecycle()
    val knownEngagementState by engagementViewModel.uiState.collectAsStateWithLifecycle()
    val subjectSnapshot by viewModel.subjectSnapshot.collectAsStateWithLifecycle()
    val supplementSeed = (playbackDomainState as? VideoPlaybackUiState.Success)?.toSupplementSeed()
    LaunchedEffect(subjectSnapshot) {
        subjectSnapshot?.let(composerViewModel::bindSubject)
    }
    LaunchedEffect(subjectSnapshot, supplementSeed, isActive) {
        val subject = subjectSnapshot ?: return@LaunchedEffect
        val seed = supplementSeed ?: return@LaunchedEffect
        supplementViewModel.bindSubject(subject, seed)
        supplementViewModel.setVisible(isActive)
    }
    val useSharedPlayer = sharedPlayer != null
    val entryStartPositionMs = remember(initialBvid) { initialStartPositionMs.coerceAtLeast(0L) }
    val scope = rememberCoroutineScope()
    val engagementAccount by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val engagementSession = engagementAccount to TokenManager.sessDataCache
    val coinSuccessHaptic = rememberUpdatedState(
        com.android.purebilibili.feature.video.ui.components.rememberVideoActionSuccessHaptic(isActive)
    )
    val likeBulletinController by rememberUpdatedState(
        LocalAppBulletinController.current.takeIf { isActive && !isInPipMode },
    )
    val engagementOwner = remember(engagementSession, viewModel, engagementViewModel) {
        PortraitVideoEngagementStore(
            parentScope = scope,
            onState = { state -> engagementViewModel.recordExternalVideoEngagement(state, engagementSession) },
            onEvent = { _, event ->
                when (event) {
                    is VideoEngagementEvent.Message -> {
                        val bulletin = likeBulletinController
                        if (event.isLikeFeedback && bulletin != null) {
                            bulletin.show(message = event.text)
                        } else {
                            viewModel.toast(event.text)
                        }
                    }
                    is VideoEngagementEvent.CoinSucceeded -> {
                        // store 仅转发当前活动视频的事件；账号仍需按消费时身份校验。
                        if (com.android.purebilibili.feature.video.viewmodel.matchesVideoEngagementAccount(event.accountSession)) {
                            coinSuccessHaptic.value()
                        }
                    }
                    is VideoEngagementEvent.OpenFollowGroups -> viewModel.showFollowGroupDialogForUser(event.mid)
                    VideoEngagementEvent.InvalidateFavoriteFolders -> viewModel.invalidateFavoriteFolderCache()
                    is VideoEngagementEvent.LoadVideo -> onVideoChange(event.bvid)
                }
            },
            modelFactory = { VideoEngagementViewModel().apply { initWithContext(context) } },
        )
    }
    DisposableEffect(engagementOwner) { onDispose { engagementOwner.close() } }
    LaunchedEffect(engagementOwner) {
        engagementViewModel.setCoinDialogVisible(false)
        viewModel.dismissFavoriteFolderDialog()
    }
    val latestLoadMoreRecommendations by rememberUpdatedState(onLoadMoreRecommendations)
    val latestOnlyVerticalRecommendations by rememberUpdatedState(onlyVerticalRecommendations)
    val portraitVerticalVideoRatio by remember(context) {
        SettingsManager.getVerticalVideoRatio(context)
    }.collectAsStateWithLifecycle(
        initialValue = SettingsManager.getCurrentVerticalVideoRatio()
    )
    val latestVerticalVideoRatio by rememberUpdatedState(portraitVerticalVideoRatio)
    val collectionSwipeSwitchEnabled by remember(context) {
        SettingsManager.getCollectionSwipeSwitchEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val latestCollectionSwipeSwitchEnabled by rememberUpdatedState(collectionSwipeSwitchEnabled)
    val danmakuManager = rememberIsolatedDanmakuManager(
        sessionKey = "portrait_danmaku_$initialBvid"
    )
    val danmakuScope = DanmakuSettingsScope.LANDSCAPE
    PortraitDanmakuMenuHost(viewModel, danmakuManager, isActive, useSharedPlayer, scope)

    val loadedDanmakuSettings by produceState<DanmakuSettings?>(
        initialValue = com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
            .getCachedDanmakuSettings(danmakuScope),
        context,
        danmakuScope
    ) {
        SettingsManager.getDanmakuSettings(context, danmakuScope).collect { value = it }
    }
    val danmakuSettingsLoaded = loadedDanmakuSettings != null
    val danmakuSettings = loadedDanmakuSettings ?: DanmakuSettings()
    val danmakuEnabled = danmakuSettingsLoaded && danmakuSettings.enabled
    val danmakuOpacity = danmakuSettings.opacity
    val danmakuFontScale = danmakuSettings.fontScale
    val danmakuSpeed = danmakuSettings.speed
    val danmakuDisplayArea = danmakuSettings.displayArea
    val portraitDanmakuDisplayAreaMode = danmakuSettings.portraitDisplayAreaMode
    val danmakuMergeDuplicates = danmakuSettings.mergeDuplicates
    val danmakuDuplicateMergeWindowMs = danmakuSettings.duplicateMergeWindowMs
    val danmakuDuplicateMergeCountThreshold = danmakuSettings.duplicateMergeCountThreshold
    val danmakuAllowScroll = danmakuSettings.allowScroll
    val danmakuAllowTop = danmakuSettings.allowTop
    val danmakuAllowBottom = danmakuSettings.allowBottom
    val danmakuAllowColorful = danmakuSettings.allowColorful
    val danmakuAllowSpecial = danmakuSettings.allowSpecial
    val danmakuBlockRules = danmakuSettings.blockRules
    val danmakuSmartOcclusion = danmakuSettings.smartOcclusion
    val autoPlayEnabled by remember(context) {
        SettingsManager.getAutoPlay(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val externalPlaylistAutoContinueEnabled by remember(context) {
        SettingsManager.getExternalPlaylistAutoContinue(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val playbackCompletionBehavior by remember(context) {
        SettingsManager.getPlaybackCompletionBehavior(context)
    }.collectAsStateWithLifecycle(initialValue = PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC)
    val prefetchVideoEnabled by remember(context) {
        SettingsManager.getPrefetchVideo(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val portraitPlayerSettings by remember(context) {
        SettingsManager.getPortraitPlayerSettings(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            SettingsManager.PortraitPlayerSettings(
                longPressSpeedHintCloseEnabled = SettingsManager.getLongPressSpeedHintCloseEnabledSync(context),
                longPressSpeedHintHidden = SettingsManager.getLongPressSpeedHintHiddenSync(context),
                longPressSpeedHintStyle = SettingsManager.getLongPressSpeedHintStyleSync(context),
                longPressSpeedHintScale = SettingsManager.getLongPressSpeedHintScaleSync(context),
                longPressSpeedHintAlpha = SettingsManager.getLongPressSpeedHintAlphaSync(context),
                letterboxAmbientHazeEnabled = SettingsManager.getPortraitLetterboxAmbientHazeSync(context),
            )
        },
    )
    val portraitWifiAvailable by remember(context) { portraitWifiAvailability(context.applicationContext) }
        .collectAsStateWithLifecycle(initialValue = false)
    // Align portrait pager playurl qn with detail-page playable default (Wi‑Fi / VIP / auto-highest).
    // 默认画质解析含 SP 与 ConnectivityManager 读取,不能在组合期同步执行;
    // 先以 0 占位,首个播放请求由占位守卫挡下,待解析完成后补发。
    var portraitSelectedQuality by remember { mutableIntStateOf(0) }
    var portraitDisplayedQuality by remember { mutableIntStateOf(0) }
    var portraitAvailableQualityIds by remember { mutableStateOf(listOf<Int>()) }
    var portraitSwitchableQualityIds by remember { mutableStateOf(listOf<Int>()) }
    LaunchedEffect(context) {
        val defaultQuality = withContext(Dispatchers.IO) {
            NetworkUtils.getPlayableDefaultQualityId(
                context = context,
                isLoggedIn = VideoRepository.isPlaybackLoggedIn(),
                isVip = VideoRepository.isPlaybackVip()
            )
        }
        if (portraitSelectedQuality <= 0) {
            val resolved = resolvePortraitPlaybackTargetQuality(defaultQuality)
            portraitSelectedQuality = resolved
            if (portraitDisplayedQuality <= 0) {
                portraitDisplayedQuality = resolved
            }
            if (portraitAvailableQualityIds.isEmpty()) {
                portraitAvailableQualityIds = listOf(resolved)
            }
        }
    }
    val portraitQualityLabel = remember(portraitDisplayedQuality) {
        resolvePortraitQualityLabel(portraitDisplayedQuality)
    }
    val portraitInitialRememberedAudioQuality = remember(context) {
        PlayerSettingsStore.getCachedLastSelectedAudioQuality(context)
    }
    val portraitInitialAudioQuality = remember(context, portraitInitialRememberedAudioQuality) {
        resolveRequestedAudioQuality(
            defaultAudioQuality = PlayerSettingsStore.getCachedDefaultAudioQuality(context),
            rememberedAudioQuality = portraitInitialRememberedAudioQuality
        )
    }
    var portraitRememberedAudioQuality by remember {
        mutableIntStateOf(portraitInitialRememberedAudioQuality)
    }
    var portraitRequestedAudioQuality by remember {
        mutableIntStateOf(portraitInitialAudioQuality)
    }
    var portraitSelectedAudioQuality by remember { mutableIntStateOf(-1) }
    var portraitAvailableAudioQualities by remember {
        mutableStateOf<List<AudioQualityOption>>(emptyList())
    }
    var portraitAiAudio by remember {
        mutableStateOf<com.android.purebilibili.data.model.response.AiAudioInfo?>(null)
    }
    var portraitAudioLanguage by remember { mutableStateOf<String?>(null) }
    var portraitAspectRatio by remember { mutableStateOf(VideoAspectRatio.FIT) }
    var portraitAudioOnly by rememberSaveable { mutableStateOf(false) }
    val isPortraitLoggedIn = VideoRepository.isPlaybackLoggedIn()
    val isPortraitVip = VideoRepository.isPlaybackVip()
    val portraitMediaSourceFactory = remember(context) {
        buildPortraitCachedMediaSourceFactory(context)
    }
    val portraitCdnPreferenceValue by remember(context) { SettingsManager.getPlaybackCdnPreference(context) }
        .collectAsStateWithLifecycle(initialValue = PlaybackCdnPreference.DEFAULT.storageValue)
    val portraitCdnPreference = PlaybackCdnPreference.fromStorageValue(portraitCdnPreferenceValue)
    val portraitPlaybackCdnPlugin = remember {
        PluginManager.getEnabledPlugins(PlaybackCdnPlugin::class).firstOrNull()
    }
    val recommendationShuffleSeed = remember(initialInfo.bvid, initialInfo.aid) {
        resolvePortraitRecommendationShuffleSeed(
            initialBvid = initialInfo.bvid,
            initialAid = initialInfo.aid
        )
    }

    val initialPageIndex = remember(initialBvid, initialInfo.bvid, recommendations) {
        resolvePortraitInitialPageIndex(
            initialBvid = initialBvid,
            initialInfoBvid = initialInfo.bvid,
            recommendations = recommendations
        )
    }
    // Stable lists: seed once, then only append (Story load-more / discovery / watch-later).
    // Do not recreate on every parent recommendations update — that resets page order mid-swipe.
    val recommendationItems = remember(initialInfo.bvid) {
        mutableStateListOf<RelatedVideo>()
    }
    val pageItems = remember(initialInfo.bvid) {
        mutableStateListOf<Any>(initialInfo)
    }
    // Immutable per-slot keys for VerticalPager: in-place enrichPortraitPageItemWithLoadedInfo
    // updates cid/bvid without changing the page's key, so PagerState never snaps back to page 0.
    val pageSlotIds = remember(initialInfo.bvid) {
        mutableStateListOf(0L)
    }
    var nextPageSlotId by remember(initialInfo.bvid) { mutableLongStateOf(1L) }
    fun resetPortraitPageItems(newItems: List<Any>) {
        pageItems.clear()
        pageSlotIds.clear()
        newItems.forEachIndexed { idx, entry ->
            pageItems.add(entry)
            pageSlotIds.add(if (idx == 0) 0L else nextPageSlotId++)
        }
    }
    fun appendPortraitPageItems(newItems: List<Any>) {
        newItems.forEach { entry ->
            pageItems.add(entry)
            pageSlotIds.add(nextPageSlotId++)
        }
    }
    fun insertPortraitPageItems(index: Int, newItems: List<Any>) {
        val safeIndex = index.coerceIn(0, pageItems.size)
        val ids = List(newItems.size) { nextPageSlotId++ }
        pageItems.addAll(safeIndex, newItems)
        pageSlotIds.addAll(safeIndex, ids)
    }
    var seededInitialRecommendations by remember(
        initialInfo.bvid,
        onlyVerticalRecommendations,
    ) { mutableStateOf(false) }
    val knownVideoAspectRatios = remember(initialInfo.bvid) {
        mutableStateMapOf<String, Float>().apply {
            resolveAspectRatioFromDimension(initialInfo.dimension)?.let { aspectRatio ->
                put(initialInfo.bvid, aspectRatio)
            }
        }
    }
    var watchLaterVideos by remember { mutableStateOf<List<RelatedVideo>>(emptyList()) }
    var isLoadingMoreRecommendations by remember { mutableStateOf(false) }
    val appendedRecommendationSeeds = remember { mutableStateListOf<String>() }
    var recommendationFeedCursor by rememberSaveable(initialInfo.bvid) { mutableIntStateOf(0) }
    var storyRecommendationDisplayId by rememberSaveable(initialInfo.bvid) { mutableIntStateOf(2) }
    var appliedExternalRecommendations by remember(initialInfo.bvid) {
        mutableStateOf<Pair<List<RelatedVideo>, Boolean>?>(null)
    }
    var emptyExternalRecommendationBatches by remember(initialInfo.bvid) { mutableIntStateOf(0) }
    var lastLoadedCollectionInfo by remember(initialInfo.bvid) {
        mutableStateOf<ViewInfo?>(null)
    }
    val activatedCollectionSeasonIds = remember(initialInfo.bvid) {
        mutableSetOf<Long>().apply {
            initialInfo.ugc_season?.id?.takeIf { it > 0L }?.let(::add)
        }
    }

    LaunchedEffect(
        initialInfo.bvid,
        recommendations,
        onlyVerticalRecommendations,
        portraitVerticalVideoRatio,
        recommendationsManagedExternally
    ) {
        if (!seededInitialRecommendations && onlyVerticalRecommendations && pageItems.size > 1) {
            recommendationItems.clear()
            resetPortraitPageItems(listOf(initialInfo))
        }
        val filteredRecommendations = filterPortraitOnlyVerticalRecommendations(
            recommendations = recommendations,
            enabled = onlyVerticalRecommendations,
            minVerticalRatio = portraitVerticalVideoRatio,
        )
        if (!seededInitialRecommendations) {
            val seeded = if (recommendationsManagedExternally) {
                filteredRecommendations.distinctBy { it.bvid }
            } else withContext(Dispatchers.Default) {
                shufflePortraitRecommendations(
                    seed = recommendationShuffleSeed,
                    recommendations = filteredRecommendations,
                    precedingOwnerMid = initialInfo.owner.mid
                )
            }
            if (pageItems.size <= 1) {
                recommendationItems.clear()
                recommendationItems.addAll(seeded)
                appendPortraitPageItems(seeded)
            } else {
                val existingBvids = snapshotPortraitPageBvids(pageItems)
                val dedupedSeeded = seeded.filter { it.bvid.isNotBlank() && it.bvid !in existingBvids }
                if (dedupedSeeded.isNotEmpty()) {
                    recommendationItems.addAll(dedupedSeeded)
                    appendPortraitPageItems(dedupedSeeded)
                }
            }
            seededInitialRecommendations = true
            if (recommendationsManagedExternally) {
                appliedExternalRecommendations = recommendations to onlyVerticalRecommendations
                emptyExternalRecommendationBatches = if (seeded.isEmpty()) 1 else 0
            }
            return@LaunchedEffect
        }
        val existingBvids = snapshotPortraitPageBvids(pageItems)
        val appendItems = resolvePortraitExternalRecommendationAppendItems(
            currentInitialBvid = initialInfo.bvid,
            existingBvids = existingBvids,
            externalRecommendations = filteredRecommendations
        )
        if (appendItems.isEmpty()) {
            if (recommendationsManagedExternally) {
                appliedExternalRecommendations = recommendations to onlyVerticalRecommendations
                emptyExternalRecommendationBatches += 1
            }
            return@LaunchedEffect
        }
        val lastOwnerMid = pageItems.lastOrNull()?.let(::resolvePortraitPageOwnerMid) ?: 0L
        val shuffledAppend = if (recommendationsManagedExternally) appendItems else withContext(Dispatchers.Default) {
            shufflePortraitRecommendations(
                seed = resolvePortraitRecommendationAppendSeed(
                    baseSeed = recommendationShuffleSeed,
                    currentBvid = initialInfo.bvid
                ),
                recommendations = appendItems,
                precedingOwnerMid = lastOwnerMid
            )
        }
        recommendationItems.addAll(shuffledAppend)
        appendPortraitPageItems(shuffledAppend)
        if (recommendationsManagedExternally) {
            appliedExternalRecommendations = recommendations to onlyVerticalRecommendations
            emptyExternalRecommendationBatches = 0
        }
    }

    LaunchedEffect(Unit) {
        if (TokenManager.sessDataCache.isNullOrEmpty()) {
            watchLaterVideos = emptyList()
            return@LaunchedEffect
        }
        runCatching { NetworkModule.api.getWatchLaterList() }
            .onSuccess { response ->
                if (response.code == 0) {
                    watchLaterVideos = response.data?.list
                        .orEmpty()
                        .mapNotNull(::toRelatedVideoFromWatchLater)
                        .distinctBy { it.bvid }
                }
            }
            .onFailure { error ->
                if (error is CancellationException) throw error
                watchLaterVideos = emptyList()
            }
    }

    LaunchedEffect(watchLaterVideos, onlyVerticalRecommendations, recommendationsManagedExternally) {
        if (recommendationsManagedExternally) return@LaunchedEffect
        if (watchLaterVideos.isEmpty()) return@LaunchedEffect
        val existingBvids = withContext(Dispatchers.Main.immediate) {
            snapshotPortraitPageBvids(pageItems)
        }
        val appendItems = filterPortraitOnlyVerticalRecommendations(
            recommendations = watchLaterVideos.filter { it.bvid !in existingBvids },
            enabled = onlyVerticalRecommendations,
            minVerticalRatio = portraitVerticalVideoRatio,
        )
        if (appendItems.isNotEmpty()) {
            val (tailBvid, tailOwnerMid) = withContext(Dispatchers.Main.immediate) {
                val tail = pageItems.lastOrNull()
                (tail?.let(::resolvePortraitPagePlaybackIdentity)?.bvid.orEmpty()) to
                    (tail?.let(::resolvePortraitPageOwnerMid) ?: 0L)
            }
            val shuffledWatchLater = withContext(Dispatchers.Default) {
                shufflePortraitRecommendations(
                    seed = resolvePortraitRecommendationAppendSeed(
                        baseSeed = recommendationShuffleSeed,
                        currentBvid = tailBvid
                    ),
                    recommendations = appendItems,
                    precedingOwnerMid = tailOwnerMid
                )
            }
            withContext(Dispatchers.Main.immediate) {
                appendPortraitPageItems(shuffledWatchLater)
            }
        }
    }

    val pagerState = rememberPagerState(initialPage = initialPageIndex) {
        pageItems.size
    }
    LaunchedEffect(initialInfo.bvid, onlyVerticalRecommendations, recommendationsManagedExternally) {
        if (recommendationsManagedExternally) return@LaunchedEffect
        val discoveryRecommendations = VideoRepository.getHomeVideos(idx = 0)
            .getOrNull()
            .orEmpty()
            .mapNotNull(::toRelatedVideoForPortraitRecommendation)
        if (discoveryRecommendations.isEmpty()) return@LaunchedEffect

        val filteredDiscoveryRecommendations = filterPortraitOnlyVerticalRecommendations(
            recommendations = discoveryRecommendations,
            enabled = onlyVerticalRecommendations,
            minVerticalRatio = portraitVerticalVideoRatio,
        )
        val (existingBvids, existingRecommendations) = withContext(Dispatchers.Main.immediate) {
            recommendationFeedCursor = 1
            snapshotPortraitPageBvids(pageItems) to recommendationItems.toList()
        }
        val insertion = withContext(Dispatchers.Default) {
            val shuffledDiscoveryRecommendations = shufflePortraitRecommendations(
                seed = resolvePortraitRecommendationAppendSeed(
                    baseSeed = recommendationShuffleSeed,
                    currentBvid = initialInfo.bvid
                ),
                recommendations = filteredDiscoveryRecommendations,
                precedingOwnerMid = initialInfo.owner.mid
            )
            mergePortraitRecommendationAppendItems(
                currentBvid = initialInfo.bvid,
                existingBvids = existingBvids,
                existingRecommendations = existingRecommendations,
                fetchedRecommendations = shuffledDiscoveryRecommendations
            )
        }
        if (insertion.isEmpty()) return@LaunchedEffect

        withContext(Dispatchers.Main.immediate) {
            val insertNearHead = pagerState.currentPage == 0 && !pagerState.isScrollInProgress
            if (insertNearHead) {
                recommendationItems.addAll(0, insertion)
                insertPortraitPageItems(1, insertion)
            } else {
                recommendationItems.addAll(insertion)
                appendPortraitPageItems(insertion)
            }
        }
    }

    // [重构] 优先复用主播放器；仅在未传入 sharedPlayer 时才创建页内播放器
    val exoPlayer = rememberPortraitExoPlayer(context = context, sharedPlayer = sharedPlayer)
    LaunchedEffect(exoPlayer, playbackCompletionBehavior) {
        exoPlayer.repeatMode = resolvePlaybackCompletionRepeatMode(playbackCompletionBehavior)
    }
    val portraitPreferredCodec by viewModel.videoCodecPreference.collectAsStateWithLifecycle()
    val portraitSecondPreferredCodec by viewModel.videoSecondCodecPreference.collectAsStateWithLifecycle()
    val wifiPreloadQueue = remember(exoPlayer, portraitMediaSourceFactory, portraitPlaybackCdnPlugin) {
        PortraitWifiPreloadQueue(context.applicationContext, exoPlayer, portraitMediaSourceFactory, portraitPlaybackCdnPlugin)
    }
    var portraitPreloadSpeed by remember(exoPlayer) { mutableFloatStateOf(exoPlayer.playbackParameters.speed) }
    DisposableEffect(exoPlayer, wifiPreloadQueue) {
        val listener = object : Player.Listener {
            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                portraitPreloadSpeed = playbackParameters.speed
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            wifiPreloadQueue.close()
        }
    }

    val playbackManager = remember(context) { MiniPlayerManager.getInstance(context) }
    if (!useSharedPlayer) {
        DisposableEffect(exoPlayer) {
            onDispose {
                wifiPreloadQueue.close()
                exoPlayer.release()
            }
        }
    }

    val portraitHistory = rememberPortraitPlaybackHistory(context, exoPlayer)
    val sharedPlayerEntryMediaIds = remember(useSharedPlayer, initialBvid, initialInfo.cid) {
        if (useSharedPlayer) {
            setOf(initialBvid, resolvePortraitMediaId(initialBvid, initialInfo.cid))
        } else emptySet()
    }
    val sharedPlayerHasFrameAtEntry = remember(sharedPlayerEntryMediaIds, exoPlayer) {
        exoPlayer.currentMediaItem?.mediaId?.let(sharedPlayerEntryMediaIds::contains) == true &&
            exoPlayer.videoSize.width > 0 &&
            exoPlayer.videoSize.height > 0
    }

    val sharedPlayerShouldResumeAtEntry = remember(useSharedPlayer, exoPlayer) {
        useSharedPlayer && (exoPlayer.playWhenReady || exoPlayer.isPlaying)
    }

    // [状态] 当前播放的视频 URL
    var currentPlayingBvid by remember(initialBvid, useSharedPlayer) {
        mutableStateOf(
            resolvePortraitInitialPlayingBvid(
                useSharedPlayer = useSharedPlayer,
                initialBvid = initialBvid
            )
        )
    }
    var currentPlayingCid by remember(initialInfo.cid, useSharedPlayer) {
        mutableLongStateOf(if (useSharedPlayer) initialInfo.cid else 0L)
    }
    var currentPlayingAid by remember(initialInfo.aid, useSharedPlayer) {
        mutableLongStateOf(if (useSharedPlayer) initialInfo.aid else 0L)
    }
    val portraitHdrSurfaceRequired =
        com.android.purebilibili.feature.video.ui.components.rememberVideoSurfaceHdrRequired(
            exoPlayer, portraitSelectedQuality,
        )
    var portraitCachedDash by remember { mutableStateOf<Dash?>(null) }
    val portraitAvailableCodecIds = remember(portraitCachedDash) {
        com.android.purebilibili.feature.video.ui.overlay.resolvePiliAvailableCodecIds(portraitCachedDash?.video.orEmpty())
    }
    var portraitCurrentVideoUrl by remember { mutableStateOf("") }
    var portraitCurrentAudioUrl by remember { mutableStateOf("") }
    var portraitVideoUrlCandidates by remember { mutableStateOf<List<String>>(emptyList()) }
    var portraitAudioUrlCandidates by remember { mutableStateOf<List<String>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var lastCommittedPage by remember(useSharedPlayer) {
        mutableIntStateOf(if (useSharedPlayer) 0 else -1)
    }
    var activeLoadGeneration by remember { mutableIntStateOf(0) }
    var playbackLoadJob by remember { mutableStateOf<Job?>(null) }
    var requestedPlaybackMediaId by remember { mutableStateOf<String?>(null) }
    var requestedPlaybackSnapshot by remember {
        mutableStateOf<PortraitPlaybackRecoverySnapshot?>(
            if (useSharedPlayer) currentPlayingBvid?.let { bvid ->
                PortraitPlaybackRecoverySnapshot(
                    bvid, currentPlayingCid, exoPlayer.currentPosition.coerceAtLeast(0L), exoPlayer.playWhenReady
                )
            } else null
        )
    }
    var inactivitySnapshot by remember { mutableStateOf<PortraitPlaybackRecoverySnapshot?>(null) }
    var playbackFailure by remember { mutableStateOf<PortraitPlaybackFailure?>(null) }
    var hasAppliedSharedEntryResume by remember { mutableStateOf(false) }
    val pagePlaybackSnapshots = remember(initialBvid) { linkedMapOf<String, Pair<Long, Boolean>>() }
    var hasConsumedInitialSeek by remember(useSharedPlayer) { mutableStateOf(useSharedPlayer) }
    var pendingAutoPlayGeneration by remember { mutableIntStateOf(-1) }
    var renderedFirstFrameGeneration by remember(useSharedPlayer, sharedPlayerHasFrameAtEntry) {
        mutableIntStateOf(
            resolvePortraitInitialRenderedFirstFrameGeneration(
                useSharedPlayer = useSharedPlayer,
                sharedPlayerHasFrameAtEntry = sharedPlayerHasFrameAtEntry
            )
        )
    }
    val portraitEnhancement =
        com.android.purebilibili.feature.video.ui.components.rememberPortraitVideoEnhancementSession(
            player = exoPlayer,
            mediaIdentity = currentPlayingBvid to currentPlayingCid,
            entryMediaIds = sharedPlayerEntryMediaIds,
            requiresHdrSurfaceOutput = portraitHdrSurfaceRequired,
            isInPipMode = isInPipMode,
            isAudioOnly = portraitAudioOnly,
            onMatchingMediaFrame = {
                renderedFirstFrameGeneration = activeLoadGeneration
                isLoading = false
            },
        )
    var lastAutoAdvancedGeneration by remember(exoPlayer) { mutableIntStateOf(-1) }
    var pendingAutoAdvanceSlot by remember(exoPlayer) { mutableStateOf<Long?>(null) }
    var portraitOverlayVisible by rememberSaveable(initialInfo.bvid) { mutableStateOf(true) }
    var portraitCleanScreen by rememberSaveable(initialInfo.bvid) { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var canPlayInVisibleWindow by remember(lifecycleOwner, activity) {
        val currentState = lifecycleOwner.lifecycle.currentState
        mutableStateOf(
            currentState.isAtLeast(Lifecycle.State.RESUMED) ||
                (currentState.isAtLeast(Lifecycle.State.STARTED) && activity.isInMultiWindowPlaybackMode())
        )
    }
    // 「后台播放」豁免：与横屏详情链路（VideoPlayerState.resolvePlaybackPauseDecision）
    // 共用 MiniPlayerManager.shouldContinueBackgroundAudio 的同一套策略，
    // 覆盖后台播放开关、退出即停、PiP 与导航离开等条件。
    var continueInBackgroundAudio by remember(lifecycleOwner) { mutableStateOf(false) }
    val isPortraitPlaybackAllowed = shouldAllowPortraitPlayback(
        isCurrentStoryTab = isActive,
        isLifecycleResumed = canPlayInVisibleWindow,
        continueInBackgroundAudio = continueInBackgroundAudio
    )
    com.android.purebilibili.feature.video.screen.VideoDetailKeepScreenOnEffect(
        window = activity?.window,
        player = exoPlayer,
        enabled = isActive && canPlayInVisibleWindow && !portraitAudioOnly,
    )
    fun publishPortraitPlaybackMetadata(info: ViewInfo, cid: Long, cover: String) {
        playbackManager.updatePagePlaybackMetadata(
            expectedPlayer = exoPlayer,
            bvid = info.bvid,
            cid = cid,
            aid = info.aid,
            title = info.title,
            owner = info.owner.name,
            coverUrl = cover,
        )
    }

    if (!useSharedPlayer && isActive) {
        DisposableEffect(exoPlayer, playbackManager) {
            playbackManager.beginPageOwnedPlayback(exoPlayer, useManagedQueue = false)
            lastLoadedCollectionInfo?.takeIf {
                it.bvid == currentPlayingBvid &&
                    exoPlayer.currentMediaItem?.mediaId == resolvePortraitMediaId(it.bvid, currentPlayingCid)
            }?.let { publishPortraitPlaybackMetadata(it, currentPlayingCid, it.pic) }
            onDispose { playbackManager.endPageOwnedPlayback(exoPlayer) }
        }
    }

    val latestCurrentPlayingBvid by rememberUpdatedState(currentPlayingBvid)
    val latestCurrentPlayingCid by rememberUpdatedState(currentPlayingCid)
    val latestPortraitPageActive by rememberUpdatedState(isActive)
    fun canPlayPortraitNow(): Boolean = shouldAllowPortraitPlayback(
        isCurrentStoryTab = latestPortraitPageActive,
        isLifecycleResumed = canPlayInVisibleWindow,
        continueInBackgroundAudio = continueInBackgroundAudio && playbackManager.player === exoPlayer,
    )

    fun capturePortraitInactivitySnapshot() {
        if (inactivitySnapshot != null) return
        val bvid = currentPlayingBvid ?: return
        val mediaId = exoPlayer.currentMediaItem?.mediaId
        inactivitySnapshot = if (mediaId == resolvePortraitMediaId(bvid, currentPlayingCid) ||
            (useSharedPlayer && mediaId == bvid)
        ) {
            PortraitPlaybackRecoverySnapshot(
                bvid, currentPlayingCid, exoPlayer.currentPosition.coerceAtLeast(0L), exoPlayer.playWhenReady
            )
        } else requestedPlaybackSnapshot?.takeIf { it.bvid == bvid }
    }

    PortraitPagerPlayerLifecycleEffects(
        context = context,
        lifecycleOwner = lifecycleOwner,
        activity = activity,
        exoPlayer = exoPlayer,
        playbackManager = playbackManager,
        danmakuManager = danmakuManager,
        flushPortraitHistory = { portraitHistory.flush() },
        portraitAudioOnly = portraitAudioOnly,
        useSharedPlayer = useSharedPlayer,
        sharedPlayerShouldResumeAtEntry = sharedPlayerShouldResumeAtEntry,
        isPortraitPlaybackAllowed = isPortraitPlaybackAllowed,
        activeLoadGeneration = activeLoadGeneration,
        onAdvanceLoadGeneration = { activeLoadGeneration += 1 },
        playbackLoadJobProvider = { playbackLoadJob },
        onCancelPlaybackLoad = {
            playbackLoadJob?.cancel()
            requestedPlaybackMediaId = null
            pendingAutoPlayGeneration = -1
            isLoading = false
        },
        isLoadingProvider = { isLoading },
        onLoadingChange = { isLoading = it },
        pendingAutoPlayGenerationProvider = { pendingAutoPlayGeneration },
        onPendingAutoPlayGenerationChange = { pendingAutoPlayGeneration = it },
        onVisibilityLifecycleChange = { canPlay, continueBg ->
            canPlayInVisibleWindow = canPlay
            continueInBackgroundAudio = continueBg
        },
        capturePortraitInactivitySnapshot = ::capturePortraitInactivitySnapshot,
        canPlayPortraitNow = ::canPlayPortraitNow,
        requestedPlaybackSnapshotProvider = { requestedPlaybackSnapshot },
        onRequestedPlaybackSnapshotChange = { requestedPlaybackSnapshot = it },
        currentPlayingBvidProvider = { currentPlayingBvid },
        currentPlayingCidProvider = { currentPlayingCid },
        latestCurrentPlayingBvidProvider = { latestCurrentPlayingBvid },
        latestCurrentPlayingCidProvider = { latestCurrentPlayingCid },
        playbackFailureProvider = { playbackFailure },
        onPlaybackFailureChange = { playbackFailure = it },
        hasAppliedSharedEntryResumeProvider = { hasAppliedSharedEntryResume },
        onMarkAppliedSharedEntryResume = { hasAppliedSharedEntryResume = true },
        inactivitySnapshotProvider = { inactivitySnapshot },
    )

    fun resolvePortraitTargetPage(
        targetBvid: String,
        targetCid: Long,
        collectionContext: UgcSeason?,
        sourcePage: Int,
    ): Int? {
        val normalizedBvid = targetBvid.trim()
        if (normalizedBvid.isEmpty()) return null
        val targetIndex = resolvePortraitCollectionPageIndex(
            pageItems = pageItems,
            targetBvid = normalizedBvid,
            targetCid = targetCid,
        )
        if (targetIndex >= 0) {
            pageItems[targetIndex] = buildPortraitCollectionPageItem(
                existing = pageItems[targetIndex],
                targetBvid = normalizedBvid,
                targetCid = targetCid,
                collectionContext = collectionContext,
            )
            return targetIndex
        }
        val inserted = buildPortraitCollectionPageItem(
            existing = null,
            targetBvid = normalizedBvid,
            targetCid = targetCid,
            collectionContext = collectionContext,
        )
        val identity = resolvePortraitPagePlaybackIdentity(inserted) ?: return null
        val key = portraitCollectionIdentityKey(identity.bvid, identity.cid)
        val existingIndex = pageItems.indexOfFirst { candidate ->
            val current = resolvePortraitPagePlaybackIdentity(candidate) ?: return@indexOfFirst false
            portraitCollectionIdentityKey(current.bvid, current.cid) == key
        }
        if (existingIndex >= 0) return existingIndex
        val insertAt = (sourcePage + 1).coerceIn(0, pageItems.size)
        insertPortraitPageItems(insertAt, listOf(inserted))
        return insertAt
    }

    fun jumpToPortraitPageForVideo(targetBvid: String, targetCid: Long, collectionContext: UgcSeason?) {
        collectionContext?.id?.takeIf { it > 0L }?.let { activatedCollectionSeasonIds += it }
        val targetPage = resolvePortraitTargetPage(targetBvid, targetCid, collectionContext, pagerState.currentPage)
            ?: return
        scope.launch { pagerState.animateScrollToPage(targetPage) }
    }

    fun hasActiveExternalPlaylist(): Boolean =
        PlaylistManager.isExternalPlaylist.value &&
            PlaylistManager.playlist.value.any { it.bvid == currentPlayingBvid }

    fun currentSeasonPlaybackInfo(externalPlaylist: Boolean = hasActiveExternalPlaylist()): ViewInfo? =
        resolvePortraitActiveSeasonPlaybackInfo(
            lastLoadedCollectionInfo = lastLoadedCollectionInfo,
            currentPlayingBvid = currentPlayingBvid,
            currentPlayingCid = currentPlayingCid,
            initialEntryBvid = initialInfo.bvid,
            activatedSeasonIds = activatedCollectionSeasonIds,
            isExternalPlaylist = externalPlaylist,
        )

    fun resolvePortraitSeasonTarget(info: ViewInfo): NextWatchSuggestion? =
        resolveCollectionNextWatch(
            info,
            loopAtEnd = playbackCompletionBehavior == PlaybackCompletionBehavior.LOOP_PLAYLIST,
            respectSeasonDisplayOrder = false,
        )

    fun playPortraitSeasonTarget(target: NextWatchSuggestion, season: UgcSeason?) {
        // 循环回到播完的剧集时从头开始，否则会恢复到上次记录的片尾。
        pagePlaybackSnapshots.remove(resolvePortraitMediaId(target.bvid, target.cid))
        jumpToPortraitPageForVideo(target.bvid, target.cid, season)
    }

    fun switchPortraitAudioQuality(audioQuality: Int): Boolean {
        val dash = portraitCachedDash ?: return false
        val videoUrl = portraitCurrentVideoUrl.takeIf { it.isNotBlank() } ?: return false
        val activeBvid = currentPlayingBvid?.takeIf { it.isNotBlank() } ?: return false
        val result = switchPortraitPlaybackAudioSource(
            player = exoPlayer,
            mediaSourceFactory = portraitMediaSourceFactory,
            dash = dash,
            currentVideoUrl = videoUrl,
            requestedAudioQuality = audioQuality,
            targetVideoQuality = resolvePortraitPlaybackTargetQuality(portraitSelectedQuality),
            mediaId = resolvePortraitMediaId(activeBvid, currentPlayingCid),
            cdnPlugin = portraitPlaybackCdnPlugin,
            preference = portraitCdnPreference,
        )
            ?: return false
        portraitCurrentVideoUrl = result.videoUrl
        portraitCurrentAudioUrl = result.audioUrl
        portraitAudioUrlCandidates = result.selection.selected?.track?.let { track ->
            (listOf(track.getValidUrl()) + track.backupUrl.orEmpty()).filter { it.isNotBlank() }.distinct()
        }.orEmpty()
        portraitRequestedAudioQuality = audioQuality
        portraitSelectedAudioQuality = result.selection.selectedPreferenceId
        portraitAvailableAudioQualities = result.selection.availableOptions
        portraitRememberedAudioQuality = audioQuality
        scope.launch {
            SettingsManager.setAudioQuality(context, audioQuality)
        }
        return true
    }

    fun requestPortraitPlaybackForPage(
        targetPage: Int,
        applyInitialSeekOnFirstPage: Boolean,
        forceReload: Boolean = false,
        resumePositionMs: Long? = null,
        playWhenReadyOverride: Boolean? = null,
        useMeasuredCdn: Boolean = true,
        fromPlaybackEnd: Boolean = false,
    ): Boolean {
        val item = pageItems.getOrNull(targetPage) ?: return false
        val playbackIdentity = resolvePortraitPagePlaybackIdentity(item) ?: return false
        val bvid = playbackIdentity.bvid
        val aid = playbackIdentity.aid
        val requestedCid = playbackIdentity.cid
        val requestedMediaId = resolvePortraitMediaId(bvid, requestedCid)
        val targetCover = when (item) {
            is ViewInfo -> item.pic
            is RelatedVideo -> item.pic
            else -> ""
        }
        val targetQuality = resolvePortraitPlaybackTargetQuality(portraitSelectedQuality)
        val targetAudioQuality = if (forceReload) {
            portraitRequestedAudioQuality
        } else {
            resolveRequestedAudioQuality(
                defaultAudioQuality = PlayerSettingsStore.getCachedDefaultAudioQuality(context),
                rememberedAudioQuality = portraitRememberedAudioQuality
            )
        }
        val targetAudioLanguage = if (forceReload) portraitAudioLanguage else null
        val targetCodec = viewModel.videoCodecPreference.value
        val targetSecondCodec = viewModel.videoSecondCodecPreference.value

        if (!canPlayPortraitNow()) {
            pendingAutoPlayGeneration = -1
            isLoading = false
            return false
        }

        if (portraitSelectedQuality <= 0) {
            // 默认画质尚未异步解析完成,解析完成后由 PortraitDefaultQualityEffect 补发请求。
            isLoading = false
            return false
        }

        if (!forceReload && requestedPlaybackMediaId == requestedMediaId) {
            val loadedMediaId = resolvePortraitMediaId(bvid, currentPlayingCid)
            if (playbackLoadJob?.isActive == true ||
                (currentPlayingBvid == bvid && exoPlayer.currentMediaItem?.mediaId == loadedMediaId &&
                    exoPlayer.playbackState != Player.STATE_IDLE)
            ) return false
        }
        if (!forceReload && playbackFailure?.snapshot?.let {
                it.bvid == bvid && (requestedCid <= 0L || it.cid == requestedCid)
            } == true
        ) return false

        if (
            !forceReload &&
            shouldSkipPortraitReloadForCurrentMedia(
                currentPlayingBvid = currentPlayingBvid,
                targetBvid = bvid,
                currentPlayerMediaId = exoPlayer.currentMediaItem?.mediaId,
                targetCid = requestedCid,
                currentPlayingCid = currentPlayingCid
            )
        ) {
            isLoading = false
            return false
        }

        portraitHistory.flush()
        currentPlayingBvid?.takeIf { it.isNotBlank() && exoPlayer.currentMediaItem != null }?.let { playingBvid ->
            val mediaId = resolvePortraitMediaId(playingBvid, currentPlayingCid)
            if (fromPlaybackEnd) {
                pagePlaybackSnapshots.remove(mediaId)
            } else {
                pagePlaybackSnapshots[mediaId] = exoPlayer.currentPosition.coerceAtLeast(0L) to exoPlayer.playWhenReady
            }
            if (pagePlaybackSnapshots.size > 128) {
                pagePlaybackSnapshots.remove(pagePlaybackSnapshots.keys.first())
            }
        }
        val targetSnapshot = pagePlaybackSnapshots[requestedMediaId].takeUnless { fromPlaybackEnd }
        val resumePlayback = playWhenReadyOverride ?: if (forceReload) exoPlayer.playWhenReady else targetSnapshot?.second ?: true
        val seekResumeMs = resumePositionMs
            ?.coerceAtLeast(0L)
            ?: if (forceReload) exoPlayer.currentPosition.coerceAtLeast(0L) else targetSnapshot?.first
        val useEntryPosition = (seekResumeMs ?: 0L) == 0L && applyInitialSeekOnFirstPage &&
            entryStartPositionMs > 0L && !hasConsumedInitialSeek
        val plannedPositionMs = if (useEntryPosition) entryStartPositionMs else seekResumeMs ?: 0L
        val preparedPlayback = if (!forceReload && portraitWifiAvailable && targetAudioLanguage == null) {
            wifiPreloadQueue.claim(
                playbackIdentity, targetQuality, targetAudioQuality, exoPlayer.playbackParameters.speed,
                targetCodec, targetSecondCodec, portraitCdnPreference,
            )
        } else null
        if (preparedPlayback == null) wifiPreloadQueue.clear(force = true)

        activeLoadGeneration += 1
        val requestGeneration = activeLoadGeneration
        playbackLoadJob?.cancel()
        portraitEnhancement.expectFrameFor(null)
        requestedPlaybackMediaId = requestedMediaId
        requestedPlaybackSnapshot = PortraitPlaybackRecoverySnapshot(bvid, requestedCid, plannedPositionMs, resumePlayback)
        playbackFailure = null

        fun failPlayback(message: String) {
            if (!shouldApplyLoadResult(requestGeneration, activeLoadGeneration, bvid, currentPlayingBvid)) return
            playbackFailure = PortraitPlaybackFailure(
                requestGeneration,
                requestedPlaybackSnapshot
                    ?: PortraitPlaybackRecoverySnapshot(bvid, requestedCid, plannedPositionMs, resumePlayback),
                message
            )
            pendingAutoPlayGeneration = -1
            isLoading = false
        }

        if (preparedPlayback == null) {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        }
        danmakuManager.clearForVideoChange()
        isLoading = true
        currentPlayingBvid = bvid
        portraitAvailableQualityIds = emptyList()
        portraitSwitchableQualityIds = emptyList()
        portraitAiAudio = null
        portraitCurrentVideoUrl = ""
        portraitCurrentAudioUrl = ""
        portraitVideoUrlCandidates = emptyList()
        portraitAudioUrlCandidates = emptyList()
        portraitAvailableAudioQualities = emptyList()
        currentPlayingCid = 0L
        currentPlayingAid = 0L
        onPlaybackIdentityChange(bvid, requestedCid, targetCover)
        pendingAutoPlayGeneration = if (resumePlayback) requestGeneration else -1
        renderedFirstFrameGeneration = -1

        if (fromPlaybackEnd && preparedPlayback == null) {
            // Wi-Fi 预加载可能让播放器在上一条片尾暂停，取地址时也要能接收暂停指令。
            exoPlayer.playWhenReady = resumePlayback
        }
        val timerVersion = PlayerBackgroundPlaybackSessions.timerPauseVersion(exoPlayer)
        val load = scope.launch(Dispatchers.Main.immediate, start = CoroutineStart.LAZY) {
            try {
                val result = preparedPlayback?.let { Result.success(it.info to it.playData) }
                    ?: VideoRepository.getPortraitPlaybackDetails(
                    bvid = bvid,
                    aid = aid,
                    requestedCid = requestedCid,
                    targetQuality = targetQuality,
                    audioLang = targetAudioLanguage,
                )

                result.fold(
                    onSuccess = { (info, playData) ->
                        if (!shouldApplyLoadResult(
                                requestGeneration = requestGeneration,
                                activeGeneration = activeLoadGeneration,
                                expectedBvid = bvid,
                                currentPlayingBvid = currentPlayingBvid
                            )
                        ) return@fold
                        val selectionSpeed = exoPlayer.playbackParameters.speed
                        val dolbyAudioSupported = preparedPlayback == null &&
                            com.android.purebilibili.core.util.MediaUtils.isDolbyAtmosAudioSupported()
                        val streamUrls = preparedPlayback?.streamUrls ?: withContext(Dispatchers.Default) {
                            resolvePortraitPlaybackStreamUrls(
                                playData = playData,
                                targetQuality = targetQuality,
                                isHevcSupported = com.android.purebilibili.core.util.MediaUtils.isHevcSupportedForPlayback(context),
                                isAv1Supported = com.android.purebilibili.core.util.MediaUtils.isAv1SupportedForPlayback(context),
                                isDolbyVisionSupported = com.android.purebilibili.core.util.MediaUtils.isDolbyVisionSupported(context),
                                isDolbyAudioSupported = dolbyAudioSupported,
                                requestedAudioQuality = targetAudioQuality,
                                playbackSpeed = selectionSpeed,
                                preferCodec = targetCodec,
                                secondPreferCodec = targetSecondCodec,
                                videoTrackFilter = { VideoTrackCapabilities.filterForPlayback(context, it) },
                            )
                        } ?: run {
                            failPlayback(context.getString(R.string.w10v_no_playable_stream_retry))
                            return@fold
                        }
                        if (!shouldApplyLoadResult(
                                requestGeneration = requestGeneration,
                                activeGeneration = activeLoadGeneration,
                                expectedBvid = bvid,
                                currentPlayingBvid = currentPlayingBvid,
                            )
                        ) return@fold
                        val resolvedUrls = preparedPlayback?.resolvedUrls ?: resolvePortraitPlaybackCdnUrls(
                            streamUrls = streamUrls,
                            cachedDashVideos = playData.dash?.video.orEmpty(),
                            cachedDashAudios = playData.dash
                                ?.let { collectAudioStreamCandidates(it, isDolbyAudioSupported = dolbyAudioSupported) }
                                ?.map { it.track }
                                .orEmpty(),
                            targetQuality = targetQuality,
                            cdnPlugin = portraitPlaybackCdnPlugin,
                            preference = portraitCdnPreference,
                            measuredPreference = if (useMeasuredCdn) {
                                com.android.purebilibili.feature.plugin.CdnSpeedTest.recommendedPreference()
                            } else {
                                null
                            },
                        )
                        val dashVideoIds = playData.playableVideoQualityIds()
                        portraitSwitchableQualityIds = dashVideoIds
                        val availableQualityIds = resolvePortraitAvailableQualityIds(
                            acceptQualities = playData.advertisedVideoQualityIds(),
                            dashVideoIds = dashVideoIds
                        )
                        if (availableQualityIds.isNotEmpty()) {
                            portraitAvailableQualityIds = availableQualityIds
                        }
                        portraitDisplayedQuality = streamUrls.videoQualityId ?: resolvePortraitDisplayedQualityId(
                            requestedQuality = targetQuality,
                            returnedQuality = playData.quality,
                            dashVideoIds = dashVideoIds
                        )

                        val resolvedCid = info.cid.takeIf { it > 0L } ?: requestedCid
                        val mediaId = resolvePortraitMediaId(bvid, resolvedCid)

                        if (!shouldApplyLoadResult(
                                requestGeneration = requestGeneration,
                                activeGeneration = activeLoadGeneration,
                                expectedBvid = bvid,
                                currentPlayingBvid = currentPlayingBvid
                            )
                        ) {
                            com.android.purebilibili.core.util.Logger.d(
                                "PortraitVideoPager",
                                "Discarded stale video load for $bvid (request=$requestGeneration, active=$activeLoadGeneration, current=$currentPlayingBvid)"
                            )
                            return@fold
                        }

                        resolveAspectRatioFromDimension(info.dimension)?.let { aspectRatio ->
                            knownVideoAspectRatios[bvid] = aspectRatio
                            trimPortraitMetadataMap(knownVideoAspectRatios, keepKeys = setOf(bvid))
                        }
                        portraitCachedDash = playData.dash
                        portraitAiAudio = playData.aiAudio
                        portraitAudioLanguage = playData.curLanguage ?: targetAudioLanguage
                        portraitCurrentVideoUrl = resolvedUrls.videoUrl
                        portraitCurrentAudioUrl = resolvedUrls.audioUrl.orEmpty()
                        portraitRequestedAudioQuality = targetAudioQuality
                        portraitSelectedAudioQuality =
                            streamUrls.audioSelection?.selectedPreferenceId ?: -1
                        portraitAvailableAudioQualities =
                            streamUrls.audioSelection?.availableOptions.orEmpty()
                        portraitVideoUrlCandidates = playData.dash?.video
                            ?.firstOrNull { it.getValidUrl() == streamUrls.videoUrl }?.let { track ->
                                (listOf(track.getValidUrl()) + track.backupUrl.orEmpty())
                                    .filter { it.isNotBlank() }.distinct()
                            } ?: listOf(resolvedUrls.videoUrl)
                        portraitAudioUrlCandidates = streamUrls.audioSelection?.selected?.track?.let { track ->
                            (listOf(track.getValidUrl()) + track.backupUrl.orEmpty())
                                .filter { it.isNotBlank() }.distinct()
                        }.orEmpty()
                        currentPlayingCid = resolvedCid
                        currentPlayingAid = info.aid
                        requestedPlaybackSnapshot = requestedPlaybackSnapshot?.copy(cid = resolvedCid)
                        onPlaybackIdentityChange(bvid, resolvedCid, info.pic.ifBlank { targetCover })

                        // Inject previous & follow-up multi-P / UGC season items around the current page
                        // when collection swipe switching is enabled; swiping past the last item
                        // naturally continues into the recommendation stream.
                        var currentPageIndex = pageItems.indexOfFirst { candidate ->
                            val identity = resolvePortraitPagePlaybackIdentity(candidate)
                            identity?.bvid == bvid &&
                                (requestedCid <= 0L || identity.cid == requestedCid || identity.cid <= 0L)
                        }.takeIf { it >= 0 } ?: pagerState.currentPage
                        // Story / 竖屏直达 seed 常无 owner；用详情回填，避免只显示 `@`
                        pageItems.getOrNull(currentPageIndex)?.let { existing ->
                            pageItems[currentPageIndex] = enrichPortraitPageItemWithLoadedInfo(
                                existing = existing,
                                loaded = info
                            )
                        }
                        val effectiveSeason = info.ugc_season
                            ?: (pageItems.getOrNull(currentPageIndex) as? ViewInfo)?.ugc_season
                        val infoWithSeason = if (info.ugc_season != null) info else info.copy(
                            ugc_season = effectiveSeason,
                        )
                        val includeSeason = shouldExpandPortraitSeasonQueue(
                            currentBvid = bvid,
                            initialEntryBvid = initialInfo.bvid,
                            seasonId = effectiveSeason?.id,
                            activatedSeasonIds = activatedCollectionSeasonIds,
                        )
                        if (includeSeason) {
                            effectiveSeason?.id?.takeIf { it > 0L }?.let { activatedCollectionSeasonIds += it }
                        }
                        val seasonReversed = if (latestCollectionSwipeSwitchEnabled && includeSeason && effectiveSeason != null) {
                            SettingsManager.getCollectionSortMode(
                                context,
                                com.android.purebilibili.feature.video.ui.components.resolveCollectionSubscriptionId(effectiveSeason),
                            ).first() == com.android.purebilibili.feature.video.ui.components.CollectionSortMode.DESCENDING
                        } else {
                            false
                        }
                        val neighbors = resolvePortraitCollectionNeighbors(
                            info = infoWithSeason,
                            currentCid = resolvedCid,
                            enabled = latestCollectionSwipeSwitchEnabled,
                            reverseSeason = seasonReversed,
                            includeSeason = includeSeason,
                        )
                        val injectionPlan = resolvePortraitCollectionBidirectionalInjectionPlan(
                            pageItems = pageItems.toList(),
                            currentPage = currentPageIndex,
                            neighbors = neighbors,
                        )
                        if (injectionPlan.previous.isNotEmpty() &&
                            !pagerState.isScrollInProgress &&
                            pagerState.currentPage == currentPageIndex
                        ) {
                            val prependAt = currentPageIndex.coerceIn(0, pageItems.size)
                            insertPortraitPageItems(prependAt, injectionPlan.previous)
                            currentPageIndex += injectionPlan.previous.size
                            if (pagerState.currentPage != currentPageIndex) {
                                pagerState.scrollToPage(currentPageIndex)
                            }
                        }
                        if (injectionPlan.followUps.isNotEmpty()) {
                            val insertAt = (currentPageIndex + 1).coerceIn(0, pageItems.size)
                            insertPortraitPageItems(insertAt, injectionPlan.followUps)
                        }
                        lastLoadedCollectionInfo = infoWithSeason

                        // A pause while the address request was in flight supersedes its original autoplay.
                        val shouldPlay = canPlayPortraitNow() &&
                            PlayerBackgroundPlaybackSessions.timerPauseVersion(exoPlayer) == timerVersion &&
                            (requestedPlaybackSnapshot?.playWhenReady ?: resumePlayback)
                        if (!shouldPlay) pendingAutoPlayGeneration = -1
                        portraitHistory.bind(bvid, resolvedCid, info.aid, mediaId)
                        exoPlayer.playWhenReady = shouldPlay
                        portraitEnhancement.expectFrameFor(mediaId)
                        val reusedPreparedMedia = preparedPlayback?.let {
                            wifiPreloadQueue.playClaimed(it, plannedPositionMs)
                        } == true
                        if (!reusedPreparedMedia) {
                            val finalSource = preparedPlayback?.source ?: createPortraitMediaSource(
                                factory = portraitMediaSourceFactory,
                                mediaId = mediaId,
                                urls = resolvedUrls,
                            )
                            val startPositionMs = plannedPositionMs.takeIf { it > 0L } ?: C.TIME_UNSET
                            exoPlayer.setMediaSource(finalSource, startPositionMs)
                            exoPlayer.prepare()
                        }
                        if (useEntryPosition) hasConsumedInitialSeek = true

                        if (shouldPlay) {
                            exoPlayer.play()
                            if (fromPlaybackEnd && !canPlayInVisibleWindow) onVideoChange(bvid)
                        }
                        publishPortraitPlaybackMetadata(info, resolvedCid, info.pic.ifBlank { targetCover })
                    },
                    onFailure = {
                        failPlayback(context.getString(R.string.w10v_video_load_failed_retry))
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                failPlayback(context.getString(R.string.w10v_video_load_failed_retry))
            }
        }
        playbackLoadJob = load
        playbackManager.keepServiceForVideoContinuation(exoPlayer, load, fromPlaybackEnd = fromPlaybackEnd)
        load.start()
        return true
    }

    DisposableEffect(
        exoPlayer, pagerState, autoPlayEnabled, externalPlaylistAutoContinueEnabled,
        playbackCompletionBehavior, isPortraitPlaybackAllowed, portraitSelectedQuality,
    ) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && exoPlayer.playbackState == Player.STATE_ENDED &&
                    exoPlayer.playWhenReady
                ) handlePlaybackEnd()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                    !exoPlayer.playWhenReady && exoPlayer.playbackState != Player.STATE_IDLE
                ) handlePlaybackEnd()
            }

            private fun handlePlaybackEnd() {
                if (!canPlayPortraitNow() || playbackLoadJob?.isActive == true) return
                val playingBvid = currentPlayingBvid ?: return
                if (playbackManager.finishSleepAfterCurrent(exoPlayer, playingBvid, currentPlayingCid)) {
                    wifiPreloadQueue.clear(force = true)
                    return
                }
                val pendingPage = pendingAutoAdvanceSlot?.let(pageSlotIds::indexOf)?.takeIf { it >= 0 }
                if (pendingPage == null && canPlayInVisibleWindow && pagerState.isScrollInProgress) {
                    wifiPreloadQueue.clear(force = true)
                    return
                }
                val currentPage = pendingPage ?: pagerState.settledPage
                val isExternalPlaylist = hasActiveExternalPlaylist()
                val seasonInfo = currentSeasonPlaybackInfo(isExternalPlaylist)
                val seasonTarget = seasonInfo?.let(::resolvePortraitSeasonTarget)
                val hasNextPage = if (seasonInfo != null) {
                    seasonTarget?.pageIndex != null
                } else {
                    shouldPortraitAutoContinueToNextItem(
                        pageItems.getOrNull(currentPage),
                        pageItems.getOrNull(currentPage + 1),
                    )
                }
                val action = resolvePlaybackEndAction(
                    behavior = playbackCompletionBehavior,
                    autoPlayEnabled = autoPlayEnabled,
                    isExternalPlaylist = isExternalPlaylist,
                    externalPlaylistAutoContinueEnabled = externalPlaylistAutoContinueEnabled,
                    hasNextPage = hasNextPage,
                    hasNextSeasonEpisode = seasonTarget != null && !hasNextPage,
                )
                when (action) {
                    PlaybackEndAction.STOP -> wifiPreloadQueue.clear(force = true)
                    PlaybackEndAction.REPEAT_CURRENT -> {
                        exoPlayer.seekTo(0)
                        exoPlayer.play()
                    }
                    PlaybackEndAction.PLAY_NEXT_IN_PLAYLIST,
                    PlaybackEndAction.PLAY_NEXT_IN_PLAYLIST_LOOP,
                    PlaybackEndAction.AUTO_CONTINUE -> {
                        if (lastAutoAdvancedGeneration == activeLoadGeneration) return
                        lastAutoAdvancedGeneration = activeLoadGeneration
                        val nextPage = if (seasonInfo != null) {
                            val target = seasonTarget ?: return
                            resolvePortraitTargetPage(target.bvid, target.cid, seasonInfo.ugc_season, currentPage)
                        } else {
                            resolveNextPortraitPageAfterPlaybackEnd(action, currentPage, pageItems.lastIndex)
                        } ?: return
                        val slot = pageSlotIds[nextPage]
                        if (requestPortraitPlaybackForPage(
                                targetPage = nextPage,
                                applyInitialSeekOnFirstPage = false,
                                playWhenReadyOverride = true,
                                fromPlaybackEnd = true,
                            )
                        ) {
                            pendingAutoAdvanceSlot = slot
                        }
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // 续播由播放器发起，界面可见后再同步到当前播放条目。
    LaunchedEffect(pagerState, canPlayInVisibleWindow, pendingAutoAdvanceSlot) {
        val slot = pendingAutoAdvanceSlot ?: return@LaunchedEffect
        if (!canPlayInVisibleWindow) return@LaunchedEffect
        val page = pageSlotIds.indexOf(slot)
        try {
            if (page >= 0) pagerState.animateScrollToPage(page)
        } finally {
            if (canPlayInVisibleWindow && pendingAutoAdvanceSlot == slot) pendingAutoAdvanceSlot = null
        }
    }

    LaunchedEffect(
        exoPlayer, wifiPreloadQueue, portraitWifiAvailable, isPortraitPlaybackAllowed, canPlayInVisibleWindow,
        portraitSelectedQuality, portraitRequestedAudioQuality, portraitPreloadSpeed, activeLoadGeneration, isLoading,
        portraitPreferredCodec, portraitSecondPreferredCodec, portraitCdnPreference,
    ) {
        if (!portraitWifiAvailable || !isPortraitPlaybackAllowed || !canPlayInVisibleWindow || portraitSelectedQuality <= 0 || isLoading) {
            wifiPreloadQueue.clear()
            exoPlayer.setPreloadConfiguration(ExoPlayer.PreloadConfiguration.DEFAULT)
            return@LaunchedEffect
        }
        snapshotFlow {
            val settledPage = pagerState.settledPage
            val scrollingElsewhere = pagerState.isScrollInProgress &&
                pagerState.currentPage !in settledPage..(settledPage + 1)
            if (scrollingElsewhere || playbackFailure != null) null
            else pageItems.getOrNull(settledPage + 1)?.let(::resolvePortraitPagePlaybackIdentity)
        }.distinctUntilChanged().collectLatest { target ->
            if (target == null) {
                wifiPreloadQueue.clear()
                return@collectLatest
            }
            wifiPreloadQueue.warm(
                target, resolvePortraitPlaybackTargetQuality(portraitSelectedQuality),
                portraitRequestedAudioQuality, portraitPreloadSpeed,
                portraitPreferredCodec, portraitSecondPreferredCodec, portraitCdnPreference,
                onPreparedInfo = { info ->
                    resolveAspectRatioFromDimension(info.dimension)?.let { aspect ->
                        knownVideoAspectRatios[info.bvid] = aspect
                    }
                },
            )
        }
    }

    LaunchedEffect(isPortraitPlaybackAllowed, portraitSelectedQuality) {
        if (!isPortraitPlaybackAllowed || portraitSelectedQuality <= 0) return@LaunchedEffect
        val snapshot = inactivitySnapshot ?: return@LaunchedEffect
        inactivitySnapshot = null
        hasAppliedSharedEntryResume = true
        val page = pendingAutoAdvanceSlot?.let(pageSlotIds::indexOf)?.takeIf { it >= 0 } ?: pagerState.settledPage
        val identity = pageItems.getOrNull(page)?.let(::resolvePortraitPagePlaybackIdentity) ?: return@LaunchedEffect
        if (identity.bvid != snapshot.bvid || (identity.cid > 0L && snapshot.cid > 0L && identity.cid != snapshot.cid)) {
            return@LaunchedEffect
        }
        if (playbackFailure?.snapshot?.let {
                it.bvid == identity.bvid && (identity.cid <= 0L || it.cid <= 0L || identity.cid == it.cid)
            } == true
        ) return@LaunchedEffect
        val mediaId = exoPlayer.currentMediaItem?.mediaId
        val matchingMedia = mediaId == resolvePortraitMediaId(snapshot.bvid, snapshot.cid) ||
            (useSharedPlayer && mediaId == snapshot.bvid)
        if (matchingMedia && exoPlayer.playerError == null) {
            if (exoPlayer.playbackState == Player.STATE_IDLE) {
                if (snapshot.positionMs > 0L) {
                    exoPlayer.seekTo(snapshot.positionMs)
                }
                exoPlayer.prepare()
            }
            exoPlayer.playWhenReady = snapshot.playWhenReady
            if (snapshot.playWhenReady) exoPlayer.play() else exoPlayer.pause()
        } else {
            requestPortraitPlaybackForPage(
                targetPage = page,
                applyInitialSeekOnFirstPage = false,
                forceReload = true,
                resumePositionMs = snapshot.positionMs,
                playWhenReadyOverride = snapshot.playWhenReady
            )
        }
    }

    PortraitNextCoverPrefetch(
        pagerState = pagerState,
        pageItems = pageItems,
        allowed = isPortraitPlaybackAllowed && canPlayInVisibleWindow && !isLoading &&
            renderedFirstFrameGeneration == activeLoadGeneration && playbackFailure == null,
    )

    PortraitPagerPrefetchWindowEffect(
        context = context,
        pagerState = pagerState,
        pageItems = pageItems,
        portraitSelectedQuality = portraitSelectedQuality,
        portraitRequestedAudioQuality = portraitRequestedAudioQuality,
        prefetchVideoEnabled = prefetchVideoEnabled,
        portraitWifiAvailable = portraitWifiAvailable,
        isPortraitPlaybackAllowed = isPortraitPlaybackAllowed,
        canPlayInVisibleWindow = canPlayInVisibleWindow,
        portraitPlaybackCdnPlugin = portraitPlaybackCdnPlugin,
        portraitCdnPreference = portraitCdnPreference,
        portraitPreferredCodec = portraitPreferredCodec,
        portraitSecondPreferredCodec = portraitSecondPreferredCodec,
        hasPlaybackFailureProvider = { playbackFailure != null },
    )

    // 拖动期间仅预取；停稳后才替换媒体，回撤不会打断原视频。
    // 默认画质就绪后重新检查当前页。共享播放器的 BVID 是入口种子，
    // 不能据此认定媒体已准备；复用与在途请求去重由播放请求内部判断。
    LaunchedEffect(pagerState, pageItems, isPortraitPlaybackAllowed, portraitSelectedQuality) {
        snapshotFlow {
            if (pagerState.isScrollInProgress || pendingAutoAdvanceSlot != null) null else pagerState.settledPage
        }
            .filterNotNull()
            .collect { committedPage ->
                if (pendingAutoAdvanceSlot != null) return@collect
                val pageChanged = lastCommittedPage != committedPage
                lastCommittedPage = committedPage
                val item = pageItems.getOrNull(committedPage) ?: return@collect
                val playbackIdentity = resolvePortraitPagePlaybackIdentity(item) ?: return@collect
                val bvid = playbackIdentity.bvid

                if (pageChanged) {
                    commentViewModel.clearForVideoChange()
                    onVideoChange(bvid)
                }

                if (!isPortraitPlaybackAllowed) {
                    pendingAutoPlayGeneration = -1
                    isLoading = false
                    return@collect
                }

                val onlyVerticalEnabled = latestOnlyVerticalRecommendations
                val verticalRatioThreshold = latestVerticalVideoRatio
                if (
                    !recommendationsManagedExternally &&
                    shouldLoadMorePortraitRecommendations(
                        committedPage = committedPage,
                        totalItemsCount = pageItems.size,
                        isLoadingMoreRecommendations = isLoadingMoreRecommendations,
                        prefetchThreshold = resolvePortraitRecommendationPrefetchThreshold(
                            onlyVerticalRecommendations = onlyVerticalEnabled,
                        ),
                    ) &&
                    bvid !in appendedRecommendationSeeds
                ) {
                    appendedRecommendationSeeds.add(bvid)
                    if (appendedRecommendationSeeds.size > PORTRAIT_MAX_CACHED_PAGE_METADATA) {
                        appendedRecommendationSeeds.removeAt(0)
                    }
                    isLoadingMoreRecommendations = true
                    launch {
                        try {
                            val batchRequest = withContext(Dispatchers.Main.immediate) {
                                PortraitRecommendationBatchRequest(
                                    currentBvid = bvid,
                                    currentAid = currentPlayingAid,
                                    startingStoryDisplayId = storyRecommendationDisplayId,
                                    startingHomeFeedCursor = recommendationFeedCursor,
                                    onlyVertical = onlyVerticalEnabled,
                                    minVerticalRatio = verticalRatioThreshold,
                                    recommendationShuffleSeed = recommendationShuffleSeed,
                                    existingBvids = snapshotPortraitPageBvids(pageItems),
                                    existingRecommendations = recommendationItems.toList(),
                                    precedingOwnerMid = pageItems.lastOrNull()?.let(::resolvePortraitPageOwnerMid) ?: 0L,
                                )
                            }
                            val batchResult = fetchPortraitRecommendationAppendBatch(batchRequest)
                            withContext(Dispatchers.Main.immediate) {
                                storyRecommendationDisplayId = batchResult.nextStoryDisplayId
                                recommendationFeedCursor = batchResult.nextHomeFeedCursor
                                if (batchResult.appendItems.isNotEmpty()) {
                                    recommendationItems.addAll(batchResult.appendItems)
                                    appendPortraitPageItems(batchResult.appendItems)
                                }
                            }
                        } finally {
                            withContext(Dispatchers.Main.immediate) {
                                isLoadingMoreRecommendations = false
                            }
                        }
                    }
                }

                requestPortraitPlaybackForPage(
                    targetPage = committedPage,
                    applyInitialSeekOnFirstPage = committedPage == 0
                )
            }
    }

    LaunchedEffect(
        pagerState, recommendationsManagedExternally, recommendationLoadInProgress,
        recommendationLoadError, onlyVerticalRecommendations, recommendations, emptyExternalRecommendationBatches
    ) {
        if (!recommendationsManagedExternally || recommendationLoadInProgress || recommendationLoadError != null ||
            emptyExternalRecommendationBatches >= 3
        ) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val playbackPage = pendingAutoAdvanceSlot?.let(pageSlotIds::indexOf)?.takeIf { it >= 0 }
            if ((playbackPage == null && pagerState.isScrollInProgress) ||
                appliedExternalRecommendations != (recommendations to onlyVerticalRecommendations)
            ) null else ((playbackPage ?: pagerState.settledPage) to pageItems.size)
        }.filterNotNull().collect { (page, count) ->
            if (shouldLoadMorePortraitRecommendations(
                    committedPage = page,
                    totalItemsCount = count,
                    isLoadingMoreRecommendations = false,
                    prefetchThreshold = resolvePortraitRecommendationPrefetchThreshold(onlyVerticalRecommendations)
                )
            ) latestLoadMoreRecommendations()
        }
    }

    LaunchedEffect(danmakuManager, currentPlayingCid, currentPlayingAid, danmakuEnabled, danmakuSettingsLoaded, exoPlayer) {
        if (shouldLoadPortraitDanmaku(danmakuSettingsLoaded, currentPlayingCid, danmakuEnabled)) {
            danmakuManager.updateSettings(danmakuSettings)
            danmakuManager.isEnabled = true
            var durationMs = resolveDanmakuDurationHintMs(
                playerDurationMs = exoPlayer.duration,
                metadataDurationMs = 0L,
            )
            if (shouldWaitForDanmakuDuration(
                    cid = currentPlayingCid,
                    danmakuEnabled = danmakuEnabled,
                    hasCachedData = danmakuManager.hasCachedDanmaku(currentPlayingCid),
                    durationHintMs = durationMs,
                )
            ) {
                var waitedMs = 0L
                while (waitedMs < DANMAKU_DURATION_READY_WAIT_MAX_MS) {
                    delay(DANMAKU_DURATION_READY_WAIT_INTERVAL_MS)
                    waitedMs += DANMAKU_DURATION_READY_WAIT_INTERVAL_MS
                    durationMs = exoPlayer.duration.takeIf { it > 0L } ?: 0L
                    if (durationMs > 0L) break
                }
            }
            danmakuManager.loadDanmaku(
                currentPlayingCid,
                currentPlayingAid,
                durationMs.coerceAtLeast(0L),
                currentPlayingBvid.orEmpty()
            )
        } else {
            danmakuManager.isEnabled = false
        }
    }

    if (isActive && collectDanmakuReceipts) {
        com.android.purebilibili.feature.video.screen.LocalDanmakuSentEffect(viewModel, danmakuManager) {
            currentPlayingCid
        }
    }

    LaunchedEffect(
        danmakuManager,
        danmakuSettings,
        danmakuSettingsLoaded
    ) {
        if (!danmakuSettingsLoaded) return@LaunchedEffect
        danmakuManager.updateSettings(danmakuSettings)
    }

    var portraitCommentOverlayActive by remember { mutableStateOf(false) }
    var portraitUpPreviewActive by remember { mutableStateOf(false) }
    val lockOwner = pageItems.getOrNull(pagerState.currentPage)
        ?.let(::resolvePortraitPagePlaybackIdentity)
        ?.let { "${it.bvid}:${it.cid}" }
    var lockedVideo by rememberSaveable { mutableStateOf<String?>(null) }
    val pagerLocked = lockedVideo != null && lockedVideo == lockOwner && !isInPipMode
    LaunchedEffect(pagerState.currentPage) {
        portraitCommentOverlayActive = false
        portraitUpPreviewActive = false
    }
    LaunchedEffect(lockOwner, isInPipMode) {
        lockedVideo = retainedPortraitLock(lockedVideo, lockOwner, isInPipMode)
    }

    val latestOnUserClick by rememberUpdatedState(onUserClick)
    val handlePortraitUserClick = remember(onUserClick) {
        { mid: Long ->
            capturePortraitInactivitySnapshot()
            latestOnUserClick(mid)
        }
    }
    val pagerAdaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
    val portraitPagerContent: @Composable () -> Unit = {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusable(enabled = pagerAdaptiveInfo.hardwareKeyboardConnected)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown ||
                    portraitCommentOverlayActive ||
                    portraitUpPreviewActive ||
                    pagerLocked
                ) {
                    return@onPreviewKeyEvent false
                }
                when (event.key) {
                    Key.DirectionUp, Key.PageUp -> {
                        val target = (pagerState.currentPage - 1).coerceAtLeast(0)
                        if (target != pagerState.currentPage) {
                            scope.launch { pagerState.animateScrollToPage(target) }
                        }
                        true
                    }
                    Key.DirectionDown, Key.PageDown -> {
                        val target = (pagerState.currentPage + 1).coerceAtMost((pageItems.size - 1).coerceAtLeast(0))
                        if (target != pagerState.currentPage) {
                            scope.launch { pagerState.animateScrollToPage(target) }
                        }
                        true
                    }
                    Key.Spacebar, Key.K -> {
                        com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction(exoPlayer)
                        true
                    }
                    else -> false
                }
            }
    ) {
    val resolvedPortraitMenuActions = remember(
        menuActions,
        portraitVideoUrlCandidates,
        portraitAudioUrlCandidates,
    ) {
        menuActions.copy(
            videoUrlCandidates = portraitVideoUrlCandidates,
            audioUrlCandidates = portraitAudioUrlCandidates,
        )
    }
    val latestRequestPortraitPlayback = rememberUpdatedState { targetPage: Int, forceReload: Boolean ->
        requestPortraitPlaybackForPage(
            targetPage = targetPage,
            applyInitialSeekOnFirstPage = false,
            forceReload = forceReload,
        )
    }
    val latestSwitchPortraitAudioQuality = rememberUpdatedState(::switchPortraitAudioQuality)
    val latestJumpToPortraitPageForVideo = rememberUpdatedState(::jumpToPortraitPageForVideo)
    val handleReloadPlayback = remember(pagerState) {
        {
            latestRequestPortraitPlayback.value(pagerState.currentPage, true)
            Unit
        }
    }
    val handleAudioLanguageSelected = remember(pagerState) {
        { language: String ->
            portraitAudioLanguage = language.takeUnless { it.isBlank() }
            latestRequestPortraitPlayback.value(pagerState.currentPage, true)
            Unit
        }
    }
    val handleCodecSelected = remember(viewModel, pagerState) {
        { codec: String ->
            viewModel.setVideoCodec(codec)
            latestRequestPortraitPlayback.value(pagerState.currentPage, true)
            Unit
        }
    }
    val handleSecondCodecSelected = remember(viewModel, pagerState) {
        { codec: String ->
            viewModel.setVideoSecondCodec(codec)
            latestRequestPortraitPlayback.value(pagerState.currentPage, true)
            Unit
        }
    }
    val handleAudioOnlyToggle = remember {
        { portraitAudioOnly = !portraitAudioOnly }
    }
    val handleQualitySelected = remember(pagerState) {
        { qualityId: Int ->
            if (qualityId > 0 && qualityId != portraitSelectedQuality) {
                portraitSelectedQuality = qualityId
                portraitDisplayedQuality = qualityId
                latestRequestPortraitPlayback.value(pagerState.currentPage, true)
            }
        }
    }
    val handleAudioQualitySelected = remember {
        { audioQuality: Int ->
            latestSwitchPortraitAudioQuality.value(audioQuality)
            Unit
        }
    }
    val handlePlaybackSpeedSelected = remember(exoPlayer) {
        { speed: Float ->
            val normalizedSpeed = speed.coerceAtLeast(0.1f)
            exoPlayer.playbackParameters = PlaybackParameters(normalizedSpeed, 1.0f)
        }
    }
    val handleAspectRatioChange = remember {
        { ratio: VideoAspectRatio ->
            // Runtime safety is applied per-page from actual video aspect.
            portraitAspectRatio = ratio
        }
    }
    val handleRequestVideoChange = remember {
        { targetBvid: String ->
            val normalizedBvid = targetBvid.trim()
            if (normalizedBvid.isNotEmpty()) {
                // UpPreview / detail picks may sit outside the current portrait pager.
                // jumpToPortraitPageForVideo scrolls when present and inserts when missing.
                latestJumpToPortraitPageForVideo.value(normalizedBvid, 0L, null)
            }
        }
    }
    val handleRequestCollectionItem = remember {
        { targetBvid: String, targetCid: Long, season: UgcSeason? ->
            latestJumpToPortraitPageForVideo.value(targetBvid, targetCid, season)
        }
    }
    // 整个竖屏流共用单个 PlayerView 宿主，上下切页只迁移不销毁重建。
    val sharedPortraitVideoSurface = remember {
        androidx.compose.runtime.movableContentOf<PortraitVideoSurfaceHostParams> { params ->
            com.android.purebilibili.feature.video.ui.components.PortraitVideoEnhancementSurface(
                session = params.session,
                preferTexture = params.preferTexture,
                resizeMode = params.resizeMode,
                keepScreenOn = params.keepScreenOn,
                flippedHorizontal = params.flippedHorizontal,
                flippedVertical = params.flippedVertical,
                surfaceVisible = params.surfaceVisible,
                contentAspectRatio = params.contentAspectRatio,
                onPlayerViewChanged = params.onPlayerViewChanged,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
    VerticalPager(
        state = pagerState,
        key = { index -> pageSlotIds.getOrNull(index) ?: (-index.toLong() - 1L) },
        userScrollEnabled = !entryTransitionInProgress && shouldEnablePortraitPagerUserScroll(
            commentOverlayActive = portraitCommentOverlayActive,
            upPreviewActive = portraitUpPreviewActive,
            screenLocked = pagerLocked,
        ),
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .appScrollBoundaryHaptics(pagerState)
    ) { page ->
        val item = pageItems.getOrNull(page)
        val handleUserClick = handlePortraitUserClick

        if (item != null) {
            val itemBvid = when (item) {
                is ViewInfo -> item.bvid
                is RelatedVideo -> item.bvid
                else -> ""
            }
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize().background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                val stageWidthDp = com.android.purebilibili.feature.video.screen
                    .resolvePortraitPagerStageWidthDp(
                        containerWidthDp = maxWidth.value,
                        containerHeightDp = maxHeight.value,
                        isInPipMode = isInPipMode,
                    )
            VideoPageItem(
                item = item,
                isCurrentPage = page == pagerState.settledPage,
                onBack = onBack,
                onHomeClick = onHomeClick,
                viewModel = viewModel,
                commentViewModel = commentViewModel,
                engagementOwner = engagementOwner,
                knownEngagementState = knownEngagementState,
                favoriteQuickSaveDefaultFolder = favoriteQuickSaveDefaultFolder,
                exoPlayer = exoPlayer, // [核心] 传递共享播放器
                useTextureSurfaceForNavigation = useTextureSurfaceForNavigation,
                isPlayerSurfaceReady = isPlayerSurfaceReady,
                isInPipMode = isInPipMode,
                entryTransitionInProgress = entryTransitionInProgress,
                currentPlayingBvid = currentPlayingBvid, // [修复] 传递当前播放的 BVID 用于校验
                currentPlayingCid = currentPlayingCid,
                currentPlayingAid = currentPlayingAid,
                isPortraitPlaybackAllowed = isPortraitPlaybackAllowed,
                isLoading = if (page == pagerState.currentPage) isLoading else false, // 只有当前页显示 Loading
                danmakuManager = danmakuManager,
                danmakuEnabled = danmakuEnabled,
                danmakuSmartOcclusion = danmakuSmartOcclusion,
                portraitDanmakuDisplayAreaMode = portraitDanmakuDisplayAreaMode,
                onExitSnapshot = { bvid, position, cid, cover ->
                    portraitHistory.flush()
                    onExitSnapshot(bvid, position, cid, cover)
                },
                onSearchClick = onSearchClick,
                onUserClick = handleUserClick,
                onOpenBilibiliLink = onOpenBilibiliLink,
                onExitFullscreen = onExitFullscreen,
                onProgressUpdate = onProgressUpdate,
                watchLaterVideos = watchLaterVideos,
                recommendationVideos = recommendationItems,
                knownVideoAspectRatio = knownVideoAspectRatios[itemBvid]
                    ?: (item as? ViewInfo)?.dimension?.let(::resolveAspectRatioFromDimension),
                loadedPageInfo = lastLoadedCollectionInfo
                    ?.takeIf { loadedInfo -> loadedInfo.bvid == itemBvid },
                qualityLabel = portraitQualityLabel,
                selectedQualityId = portraitSelectedQuality,
                availableQualityIds = portraitAvailableQualityIds,
                switchableQualityIds = portraitSwitchableQualityIds,
                requestedAudioQuality = portraitRequestedAudioQuality,
                selectedAudioQuality = portraitSelectedAudioQuality,
                availableAudioQualities = portraitAvailableAudioQualities,
                videoUrl = portraitCurrentVideoUrl,
                audioUrl = portraitCurrentAudioUrl,
                enhancement = portraitEnhancement,
                menuActions = resolvedPortraitMenuActions,
                availableCodecIds = portraitAvailableCodecIds,
                onReloadPlayback = handleReloadPlayback,
                aiAudioInfo = portraitAiAudio,
                currentAudioLanguage = portraitAudioLanguage,
                onAudioLanguageSelected = handleAudioLanguageSelected,
                onCodecSelected = handleCodecSelected,
                onSecondCodecSelected = handleSecondCodecSelected,
                aspectRatio = portraitAspectRatio,
                isAudioOnly = portraitAudioOnly,
                onAudioOnlyToggle = handleAudioOnlyToggle,
                isLoggedIn = isPortraitLoggedIn,
                isVip = isPortraitVip,
                onQualitySelected = handleQualitySelected,
                onAudioQualitySelected = handleAudioQualitySelected,
                onPlaybackSpeedSelected = handlePlaybackSpeedSelected,
                onAspectRatioChange = handleAspectRatioChange,
                hasRenderedFirstFrame = (renderedFirstFrameGeneration == activeLoadGeneration),
                initialProgressPositionMs = resolvePortraitInitialProgressPosition(
                    isFirstPage = page == 0,
                    initialStartPositionMs = entryStartPositionMs
                ),
                onCommentOverlayActiveChange = { active ->
                    if (page == pagerState.currentPage) {
                        portraitCommentOverlayActive = active
                    }
                },
                onUpPreviewActiveChange = { active ->
                    if (page == pagerState.currentPage) {
                        portraitUpPreviewActive = active
                    }
                },
                portraitPlayerSettings = portraitPlayerSettings,
                portraitOverlayVisible = portraitOverlayVisible,
                portraitCleanScreen = portraitCleanScreen,
                portraitScreenLocked = pagerLocked && page == pagerState.currentPage,
                onTogglePortraitLock = {
                    if (page == pagerState.currentPage && !isInPipMode) {
                        lockedVideo = if (lockedVideo == lockOwner) null else lockOwner
                    }
                },
                onPortraitCleanScreenChange = { clean ->
                    if (page == pagerState.currentPage) {
                        portraitCleanScreen = clean
                        portraitOverlayVisible = !clean
                    }
                },
                onPortraitOverlayVisibleChange = { visible ->
                    if (page == pagerState.currentPage) {
                        portraitOverlayVisible = visible
                        if (visible) portraitCleanScreen = false
                    }
                },
                onRequestVideoChange = handleRequestVideoChange,
                onRequestCollectionItem = handleRequestCollectionItem,
                onNotInterested = { targetBvid, targetTitle, creatorMid, creatorName ->
                    val normalizedBvid = targetBvid.trim()
                    if (normalizedBvid.isNotBlank()) {
                        val appContext = context.applicationContext
                        scope.launch(Dispatchers.IO) {
                            val currentSnapshot = com.android.purebilibili.core.store.TodayWatchFeedbackStore
                                .getSnapshot(appContext)
                            val updated = currentSnapshot.withDislikedVideoFeedback(
                                video = com.android.purebilibili.core.store.TodayWatchDislikedVideoSnapshot(
                                    bvid = normalizedBvid,
                                    title = targetTitle,
                                    creatorMid = creatorMid,
                                    creatorName = creatorName,
                                    dislikedAtMillis = System.currentTimeMillis(),
                                ),
                                keywords = emptySet(),
                                includeCreatorSignal = false,
                            )
                            com.android.purebilibili.core.store.TodayWatchFeedbackStore.saveSnapshot(appContext, updated)
                        }
                    }
                    val nextPage = page + 1
                    if (nextPage < pageItems.size) {
                        scope.launch { pagerState.animateScrollToPage(nextPage) }
                    } else if (recommendationsManagedExternally) {
                        onLoadMoreRecommendations()
                    }
                },
                sharedVideoSurface = sharedPortraitVideoSurface,
                stageWidthDp = stageWidthDp,
            )
            }
        }
    }

        PortraitPagerFailureAndNextWatchOverlays(
            context = context,
            scope = scope,
            pagerState = pagerState,
            pageItems = pageItems,
            exoPlayer = exoPlayer,
            playbackFailure = playbackFailure,
            activeLoadGeneration = activeLoadGeneration,
            isPortraitPlaybackAllowed = isPortraitPlaybackAllowed,
            isInPipMode = isInPipMode,
            isLoading = isLoading,
            portraitCommentOverlayActive = portraitCommentOverlayActive,
            portraitUpPreviewActive = portraitUpPreviewActive,
            canPlayPortraitNow = ::canPlayPortraitNow,
            onRetryFailure = { page, failure, identity ->
                VideoRepository.invalidateVideoLoadCaches(identity.bvid, identity.aid, failure.snapshot.cid)
                requestPortraitPlaybackForPage(
                    targetPage = page,
                    applyInitialSeekOnFirstPage = false,
                    forceReload = true,
                    resumePositionMs = failure.snapshot.positionMs,
                    playWhenReadyOverride = failure.snapshot.playWhenReady,
                    useMeasuredCdn = false,
                )
            },
            recommendationsManagedExternally = recommendationsManagedExternally,
            recommendationLoadError = recommendationLoadError,
            emptyExternalRecommendationBatches = emptyExternalRecommendationBatches,
            recommendationLoadInProgress = recommendationLoadInProgress,
            onRetryExternalRecommendations = {
                emptyExternalRecommendationBatches = 0
                latestLoadMoreRecommendations()
            },
            currentPlayingBvid = currentPlayingBvid,
            currentPlayingCid = currentPlayingCid,
            playbackCompletionBehavior = playbackCompletionBehavior,
            hasActiveExternalPlaylist = ::hasActiveExternalPlaylist,
            currentSeasonPlaybackInfo = { currentSeasonPlaybackInfo() },
            resolvePortraitSeasonTarget = ::resolvePortraitSeasonTarget,
            playPortraitSeasonTarget = ::playPortraitSeasonTarget,
        )
    }
    }
    val latestPortraitPagerContent = rememberUpdatedState(portraitPagerContent)
    val movablePortraitPagerContent = remember {
        androidx.compose.runtime.movableContentOf {
            latestPortraitPagerContent.value()
        }
    }
    // 折叠屏 Book/Tabletop 存在铰链时将 9:16 短视频收进首个安全屏，避免画面从正中被折痕切开；
    // 通过 movableContentOf 保持 Pager 与播放器实例连续，避免半折↔全展销毁重建导致封面闪现。
    if (pagerAdaptiveInfo.shouldAvoidHinge && !isInPipMode) {
        com.android.purebilibili.core.ui.adaptive.AppHingePaneLayout(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            primaryContent = movablePortraitPagerContent,
        )
    } else {
        movablePortraitPagerContent()
    }

}

@Composable
private fun PortraitPagerSystemBarsEffect(
    ownsSystemBars: Boolean,
    isActive: Boolean,
    window: android.view.Window?,
    insetsController: WindowInsetsControllerCompat?,
    hideGlobalStatusBar: Boolean,
) {
    DisposableEffect(ownsSystemBars, isActive, window, insetsController, hideGlobalStatusBar) {
        if (!ownsSystemBars || !isActive || window == null || insetsController == null) {
            return@DisposableEffect onDispose {}
        }
        AppWindowSystemUiController.ensureEdgeToEdge(window)
        val snapshot = AppWindowSystemUiController.capture(window)
        val immersiveSpec = resolveVideoDetailSystemBarsApplySpec(
            visibilityPolicy = resolveVideoDetailSystemBarsVisibilityPolicy(
                isFullscreenMode = false,
                hideVideoPageStatusBar = false,
                isInPipMode = false,
                isScreenActive = true,
                isPortraitFullscreen = true,
                hideGlobalStatusBar = hideGlobalStatusBar,
            ),
            useTabletLayout = false,
            isLightBackground = false,
            backgroundColor = ComposeColor.Black.toArgb(),
            transparentColor = ComposeColor.Transparent.toArgb(),
            blackColor = ComposeColor.Black.toArgb(),
            transientBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE,
        )
        applyVideoDetailSystemBarsSpec(window, insetsController, immersiveSpec)
        onDispose {
            applyVideoDetailSystemBarsSpec(
                window,
                insetsController,
                VideoDetailSystemBarsApplySpec(
                    hiddenBars = if (hideGlobalStatusBar) {
                        VideoDetailHiddenSystemBars.STATUS_BARS
                    } else {
                        VideoDetailHiddenSystemBars.NONE
                    },
                    systemBarsBehavior = if (hideGlobalStatusBar) {
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    } else {
                        WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                    },
                    statusBarColor = snapshot.statusBarColor,
                    navigationBarColor = snapshot.navigationBarColor,
                    lightStatusBars = snapshot.lightStatusBars,
                    lightNavigationBars = snapshot.lightNavigationBars,
                ),
            )
        }
    }
}

@Composable
private fun rememberPortraitExoPlayer(
    context: android.content.Context,
    sharedPlayer: ExoPlayer?,
): ExoPlayer = sharedPlayer ?: remember(context) {
    val createdPlayer = ExoPlayer.Builder(context)
        .setLoadControl(com.android.purebilibili.feature.video.state.createVideoLoadControl(context))
        .setRenderersFactory(
            com.android.purebilibili.core.player.createAppAudioRenderersFactory(context)
                .setExtensionRendererMode(
                    androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                )
                .withAppVideoDecoderPreference(context)
        )
        .applyAppPlaybackDefaults(context)
        .experimentalSetDynamicSchedulingEnabled(true)
        .build().withAppVideoDecoderDiagnostics(context)
        .apply {
            repeatMode = resolvePortraitPagerRepeatMode()
            volume = com.android.purebilibili.core.player.PlayerVolumeController
                .preferredVolumeSync()
            setPlaybackSpeed(SettingsManager.getPreferredPlaybackSpeedSync(context))
        }
    com.android.purebilibili.core.lifecycle.AbandonableResource(createdPlayer) { it.release() }
}.value

@Composable
private fun PortraitPagerPlayerLifecycleEffects(
    context: android.content.Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    activity: android.app.Activity?,
    exoPlayer: ExoPlayer,
    playbackManager: MiniPlayerManager,
    danmakuManager: com.android.purebilibili.feature.video.danmaku.DanmakuManager,
    flushPortraitHistory: () -> Unit,
    portraitAudioOnly: Boolean,
    useSharedPlayer: Boolean,
    sharedPlayerShouldResumeAtEntry: Boolean,
    isPortraitPlaybackAllowed: Boolean,
    activeLoadGeneration: Int,
    onAdvanceLoadGeneration: () -> Unit,
    playbackLoadJobProvider: () -> kotlinx.coroutines.Job?,
    onCancelPlaybackLoad: () -> Unit,
    isLoadingProvider: () -> Boolean,
    onLoadingChange: (Boolean) -> Unit,
    pendingAutoPlayGenerationProvider: () -> Int,
    onPendingAutoPlayGenerationChange: (Int) -> Unit,
    onVisibilityLifecycleChange: (Boolean, Boolean) -> Unit,
    capturePortraitInactivitySnapshot: () -> Unit,
    canPlayPortraitNow: () -> Boolean,
    requestedPlaybackSnapshotProvider: () -> PortraitPlaybackRecoverySnapshot?,
    onRequestedPlaybackSnapshotChange: (PortraitPlaybackRecoverySnapshot?) -> Unit,
    currentPlayingBvidProvider: () -> String?,
    currentPlayingCidProvider: () -> Long,
    latestCurrentPlayingBvidProvider: () -> String?,
    latestCurrentPlayingCidProvider: () -> Long,
    playbackFailureProvider: () -> PortraitPlaybackFailure?,
    onPlaybackFailureChange: (PortraitPlaybackFailure?) -> Unit,
    hasAppliedSharedEntryResumeProvider: () -> Boolean,
    onMarkAppliedSharedEntryResume: () -> Unit,
    inactivitySnapshotProvider: () -> PortraitPlaybackRecoverySnapshot?,
) {
    DisposableEffect(exoPlayer, portraitAudioOnly) {
        val videoTrackType = androidx.media3.common.C.TRACK_TYPE_VIDEO
        val wasDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(videoTrackType)
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(videoTrackType, portraitAudioOnly)
            .build()
        onDispose {
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(videoTrackType, wasDisabled)
                .build()
        }
    }

    DisposableEffect(lifecycleOwner, activity, exoPlayer, playbackManager) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    onVisibilityLifecycleChange(true, false)
                }
                Lifecycle.Event.ON_START -> {
                    if (activity.isInMultiWindowPlaybackMode()) {
                        onVisibilityLifecycleChange(true, false)
                    }
                }
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY -> {
                    if (event == Lifecycle.Event.ON_PAUSE &&
                        activity.isInMultiWindowPlaybackMode()
                    ) return@LifecycleEventObserver
                    flushPortraitHistory()
                    val canContinue = playbackManager.player === exoPlayer &&
                        playbackManager.shouldContinueBackgroundAudio()
                    if (canContinue && (exoPlayer.isPlaying || exoPlayer.playWhenReady)) {
                        playbackManager.refreshMediaSessionBinding()
                    }
                    onVisibilityLifecycleChange(false, canContinue)
                    if (!canContinue) {
                        capturePortraitInactivitySnapshot()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(danmakuManager, exoPlayer) {
        danmakuManager.attachPlayer(exoPlayer)
        onDispose { danmakuManager.detachPlayer(exoPlayer) }
    }

    LaunchedEffect(exoPlayer, isPortraitPlaybackAllowed) {
        if (isPortraitPlaybackAllowed) return@LaunchedEffect
        capturePortraitInactivitySnapshot()
        if (playbackLoadJobProvider()?.isActive == true ||
            (isLoadingProvider() && pendingAutoPlayGenerationProvider() >= 0)
        ) {
            onAdvanceLoadGeneration()
        }
        onCancelPlaybackLoad()
        exoPlayer.playWhenReady = false
        exoPlayer.pause()
    }

    DisposableEffect(exoPlayer, activeLoadGeneration, isPortraitPlaybackAllowed) {
        val listenerGeneration = activeLoadGeneration
        val autoPlayListener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!canPlayPortraitNow() ||
                    (reason != Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST &&
                        reason != Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)
                ) return
                val snapshot = requestedPlaybackSnapshotProvider() ?: return
                if (snapshot.bvid != currentPlayingBvidProvider()) return
                onRequestedPlaybackSnapshotChange(snapshot.copy(playWhenReady = playWhenReady))
                if (!playWhenReady) onPendingAutoPlayGenerationChange(-1)
            }

            override fun onPlayerError(error: PlaybackException) {
                if (listenerGeneration != activeLoadGeneration) return
                val bvid = currentPlayingBvidProvider() ?: return
                val currentCid = currentPlayingCidProvider()
                val mediaId = exoPlayer.currentMediaItem?.mediaId ?: return
                if (mediaId != resolvePortraitMediaId(bvid, currentCid) && !(useSharedPlayer && mediaId == bvid)) return
                val intent = requestedPlaybackSnapshotProvider()?.playWhenReady ?: exoPlayer.playWhenReady
                onPlaybackFailureChange(
                    PortraitPlaybackFailure(
                        listenerGeneration,
                        PortraitPlaybackRecoverySnapshot(bvid, currentCid, exoPlayer.currentPosition.coerceAtLeast(0L), intent),
                        context.getString(R.string.w10v_video_play_failed_retry),
                        isPlayerError = true,
                    )
                )
                onPendingAutoPlayGenerationChange(-1)
                onLoadingChange(false)
            }

            override fun onEvents(player: Player, events: Player.Events) {
                val failure = playbackFailureProvider() ?: return
                if (!failure.isPlayerError ||
                    failure.generation != listenerGeneration || listenerGeneration != activeLoadGeneration ||
                    player.playbackState != Player.STATE_READY || player.playerError != null
                ) return

                val (bvid, cid) = failure.snapshot
                if (bvid != currentPlayingBvidProvider() || cid != currentPlayingCidProvider()) return
                val mediaId = player.currentMediaItem?.mediaId
                if (mediaId != resolvePortraitMediaId(bvid, cid) && !(useSharedPlayer && mediaId == bvid)) return

                onPlaybackFailureChange(null)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val bvid = latestCurrentPlayingBvidProvider()
                    val mediaId = exoPlayer.currentMediaItem?.mediaId
                    val matchingMedia = bvid != null && mediaId != null &&
                        (mediaId == resolvePortraitMediaId(bvid, latestCurrentPlayingCidProvider()) ||
                            (useSharedPlayer && mediaId == bvid))
                    if (matchingMedia) {
                        onLoadingChange(false)
                    }
                }
                if (playbackState == Player.STATE_READY &&
                    pendingAutoPlayGenerationProvider() == activeLoadGeneration &&
                    listenerGeneration == activeLoadGeneration &&
                    requestedPlaybackSnapshotProvider()?.playWhenReady == true &&
                    isPortraitPlaybackAllowed &&
                    !exoPlayer.isPlaying
                ) {
                    exoPlayer.playWhenReady = true
                    exoPlayer.play()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && pendingAutoPlayGenerationProvider() == activeLoadGeneration) {
                    onPendingAutoPlayGenerationChange(-1)
                }
            }
        }
        exoPlayer.addListener(autoPlayListener)
        onDispose {
            exoPlayer.removeListener(autoPlayListener)
        }
    }

    LaunchedEffect(useSharedPlayer, sharedPlayerShouldResumeAtEntry, isPortraitPlaybackAllowed) {
        if (useSharedPlayer && sharedPlayerShouldResumeAtEntry && isPortraitPlaybackAllowed &&
            !hasAppliedSharedEntryResumeProvider() && inactivitySnapshotProvider() == null
        ) {
            onMarkAppliedSharedEntryResume()
            exoPlayer.playWhenReady = true
            if (!exoPlayer.isPlaying) {
                exoPlayer.play()
            }
        }
    }
}

@Composable
private fun PortraitNextCoverPrefetch(
    pagerState: androidx.compose.foundation.pager.PagerState,
    pageItems: List<Any>,
    allowed: Boolean,
) {
    val context = LocalContext.current
    if (!allowed || !com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current ||
        SettingsManager.isDataSaverActive(context)
    ) return
    LaunchedEffect(context, pagerState, pageItems) {
        snapshotFlow {
            when (val item = pageItems.getOrNull(pagerState.settledPage + 1)) {
                is ViewInfo -> item.pic
                is RelatedVideo -> item.pic
                else -> ""
            }
        }.distinctUntilChanged().collectLatest { rawCover ->
            val url = FormatUtils.fixImageUrl(rawCover)
            if (url.isBlank()) return@collectLatest
            AppImageLoadPriority.background(BackgroundLane.NEAR) {
                coil3.SingletonImageLoader.get(context).execute(
                    coil3.request.ImageRequest.Builder(context)
                        .data(url)
                        .size(720, 1280)
                        .backgroundImagePreload()
                        .build()
                )
            }
        }
    }
}

@Composable
private fun PortraitPagerPrefetchWindowEffect(
    context: android.content.Context,
    pagerState: androidx.compose.foundation.pager.PagerState,
    pageItems: List<Any>,
    portraitSelectedQuality: Int,
    portraitRequestedAudioQuality: Int,
    prefetchVideoEnabled: Boolean,
    portraitWifiAvailable: Boolean,
    isPortraitPlaybackAllowed: Boolean,
    canPlayInVisibleWindow: Boolean,
    portraitPlaybackCdnPlugin: PlaybackCdnPlugin?,
    portraitCdnPreference: PlaybackCdnPreference,
    portraitPreferredCodec: String,
    portraitSecondPreferredCodec: String,
    hasPlaybackFailureProvider: () -> Boolean,
) {
    LaunchedEffect(
        pagerState,
        pageItems,
        portraitSelectedQuality,
        portraitRequestedAudioQuality,
        prefetchVideoEnabled,
        portraitWifiAvailable,
        isPortraitPlaybackAllowed,
        canPlayInVisibleWindow,
        portraitPlaybackCdnPlugin,
        portraitCdnPreference,
        portraitPreferredCodec,
        portraitSecondPreferredCodec,
    ) {
        if (portraitSelectedQuality <= 0 || !isPortraitPlaybackAllowed || !canPlayInVisibleWindow) return@LaunchedEffect
        if (!portraitWifiAvailable && !prefetchVideoEnabled) return@LaunchedEffect
        val prefetchExecutor = PortraitPrefetchWindowExecutor<PortraitPagePlaybackIdentity> {
            resolvePortraitMediaId(it.bvid, it.cid)
        }
        val targetQuality = resolvePortraitPlaybackTargetQuality(portraitSelectedQuality)
        try {
            snapshotFlow {
                val anchorPage = pagerState.currentPage
                val settledPage = pagerState.settledPage
                val candidatePage = resolvePortraitSwipePrefetchTargetPage(
                    isScrollInProgress = pagerState.isScrollInProgress,
                    currentPage = anchorPage,
                    currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                    lastPageIndex = pageItems.lastIndex,
                )
                PortraitPrefetchWindowState(
                    anchorPage = anchorPage,
                    candidatePage = candidatePage,
                    warmAnchor = pagerState.isScrollInProgress && anchorPage != settledPage,
                    pageCount = pageItems.size,
                )
            }.distinctUntilChanged().collect { window ->
                val pageSnapshot = pageItems.toList()
                val preloadCount = resolvePortraitPlayUrlPreloadCount(
                    prefetchVideoEnabled = prefetchVideoEnabled,
                    isWifi = com.android.purebilibili.core.store.DataSaverState.get(context).isOnWifi,
                    availableTargets = (pageSnapshot.size - window.anchorPage - 1).coerceAtLeast(0),
                )
                val wifiQueuedNextMediaId = if (portraitWifiAvailable && !hasPlaybackFailureProvider()) {
                    pageSnapshot.getOrNull(pagerState.settledPage + 1)
                        ?.let(::resolvePortraitPagePlaybackIdentity)
                        ?.let { resolvePortraitMediaId(it.bvid, it.cid) }
                } else {
                    null
                }
                val targets = resolvePortraitPrefetchWindowTargets(
                    anchorPage = window.anchorPage,
                    pageItems = pageSnapshot,
                    preloadCount = preloadCount,
                    swipeTargetPage = window.candidatePage,
                    warmAnchor = window.warmAnchor,
                ).filterNot { target ->
                    wifiQueuedNextMediaId != null &&
                        resolvePortraitMediaId(target.bvid, target.cid) == wifiQueuedNextMediaId
                }
                prefetchExecutor.updateTargets(scope = this, targets = targets) { target ->
                    val key = resolvePortraitMediaId(target.bvid, target.cid)
                    launch(Dispatchers.IO) {
                        try {
                            val playData = VideoRepository.preloadPortraitPlayUrl(
                                bvid = target.bvid,
                                cid = target.cid,
                                aid = target.aid,
                                targetQuality = targetQuality,
                            ) ?: return@launch
                            val dolbyAudioSupported = com.android.purebilibili.core.util.MediaUtils.isDolbyAtmosAudioSupported()
                            val streamUrls = resolvePortraitPlaybackStreamUrls(
                                playData = playData,
                                targetQuality = targetQuality,
                                isHevcSupported = com.android.purebilibili.core.util.MediaUtils.isHevcSupportedForPlayback(context),
                                isAv1Supported = com.android.purebilibili.core.util.MediaUtils.isAv1SupportedForPlayback(context),
                                isDolbyVisionSupported = com.android.purebilibili.core.util.MediaUtils.isDolbyVisionSupported(context),
                                isDolbyAudioSupported = dolbyAudioSupported,
                                requestedAudioQuality = portraitRequestedAudioQuality,
                                preferCodec = portraitPreferredCodec,
                                secondPreferCodec = portraitSecondPreferredCodec,
                                videoTrackFilter = { VideoTrackCapabilities.filterForPlayback(context, it) },
                            ) ?: return@launch
                            val resolvedUrls = resolvePortraitPlaybackCdnUrls(
                                streamUrls = streamUrls,
                                cachedDashVideos = playData.dash?.video.orEmpty(),
                                cachedDashAudios = playData.dash
                                    ?.let { collectAudioStreamCandidates(it, isDolbyAudioSupported = dolbyAudioSupported) }
                                    ?.map { it.track }.orEmpty(),
                                targetQuality = targetQuality,
                                cdnPlugin = portraitPlaybackCdnPlugin,
                                preference = portraitCdnPreference,
                            )
                            prefetchPortraitPlaybackHead(context, resolvedUrls)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            com.android.purebilibili.core.util.Logger.w(
                                "PortraitVideoPager", "预取未完成: $key ${error.message}"
                            )
                        }
                    }
                }
            }
        } finally {
            prefetchExecutor.cancelAll()
        }
    }
}

@Composable
private fun BoxScope.PortraitPagerFailureAndNextWatchOverlays(
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
    pagerState: androidx.compose.foundation.pager.PagerState,
    pageItems: List<Any>,
    exoPlayer: ExoPlayer,
    playbackFailure: PortraitPlaybackFailure?,
    activeLoadGeneration: Int,
    isPortraitPlaybackAllowed: Boolean,
    isInPipMode: Boolean,
    isLoading: Boolean,
    portraitCommentOverlayActive: Boolean,
    portraitUpPreviewActive: Boolean,
    canPlayPortraitNow: () -> Boolean,
    onRetryFailure: (Int, PortraitPlaybackFailure, PortraitPagePlaybackIdentity) -> Unit,
    recommendationsManagedExternally: Boolean,
    recommendationLoadError: String?,
    emptyExternalRecommendationBatches: Int,
    recommendationLoadInProgress: Boolean,
    onRetryExternalRecommendations: () -> Unit,
    currentPlayingBvid: String?,
    currentPlayingCid: Long,
    playbackCompletionBehavior: com.android.purebilibili.core.store.PlaybackCompletionBehavior,
    hasActiveExternalPlaylist: () -> Boolean,
    currentSeasonPlaybackInfo: () -> ViewInfo?,
    resolvePortraitSeasonTarget: (ViewInfo) -> NextWatchSuggestion?,
    playPortraitSeasonTarget: (NextWatchSuggestion, UgcSeason?) -> Unit,
) {
    val visiblePlaybackIdentity = pageItems.getOrNull(pagerState.settledPage)
        ?.let(::resolvePortraitPagePlaybackIdentity)
    val visiblePlaybackFailure = playbackFailure?.takeIf { failure ->
        failure.generation == activeLoadGeneration &&
            visiblePlaybackIdentity != null && visiblePlaybackIdentity.bvid == failure.snapshot.bvid &&
            (visiblePlaybackIdentity.cid <= 0L || failure.snapshot.cid <= 0L ||
                visiblePlaybackIdentity.cid == failure.snapshot.cid)
    }
    if (visiblePlaybackFailure != null && isPortraitPlaybackAllowed && !pagerState.isScrollInProgress &&
        !portraitCommentOverlayActive && !portraitUpPreviewActive
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center)
                .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppText(visiblePlaybackFailure.message, color = Color.White)
            AppButton(onClick = {
                val failure = playbackFailure ?: return@AppButton
                val page = pagerState.settledPage
                val identity = pageItems.getOrNull(page)?.let(::resolvePortraitPagePlaybackIdentity)
                    ?: return@AppButton
                if (failure.generation != activeLoadGeneration || identity.bvid != failure.snapshot.bvid ||
                    (identity.cid > 0L && failure.snapshot.cid > 0L && identity.cid != failure.snapshot.cid) ||
                    pagerState.isScrollInProgress || !canPlayPortraitNow()
                ) return@AppButton
                onRetryFailure(page, failure, identity)
            }) {
                AppText(stringResource(R.string.w10v_retry_play))
            }
        }
    }

    if (recommendationsManagedExternally && pagerState.currentPage == pageItems.lastIndex &&
        (recommendationLoadError != null || emptyExternalRecommendationBatches >= 3) &&
        !recommendationLoadInProgress && !portraitCommentOverlayActive && !portraitUpPreviewActive
    ) {
        AppButton(
            onClick = onRetryExternalRecommendations,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        ) {
            AppText(stringResource(R.string.w10v_load_more_rec_retry))
        }
    }

    NextWatchOverlay(
        player = exoPlayer,
        mediaKey = "portrait:$currentPlayingBvid:$currentPlayingCid",
        eligible = isPortraitPlaybackAllowed && !isInPipMode && !isLoading && !pagerState.isScrollInProgress &&
            !portraitCommentOverlayActive && !portraitUpPreviewActive &&
            playbackCompletionBehavior != com.android.purebilibili.core.store.PlaybackCompletionBehavior.REPEAT_ONE,
        fallbackFromCountdown = true,
        resolve = resolve@{
            currentSeasonPlaybackInfo()?.let {
                return@resolve resolvePortraitSeasonTarget(it)
            }
            val targetPage = if (pagerState.currentPage < pageItems.lastIndex) pagerState.currentPage + 1
                else if (playbackCompletionBehavior == com.android.purebilibili.core.store.PlaybackCompletionBehavior.LOOP_PLAYLIST) 0 else -1
            val next = pageItems.getOrNull(targetPage)
            val info = when (next) {
                is ViewInfo -> next
                is RelatedVideo -> toViewInfoForPortraitDetail(next)
                else -> null
            }
            if (info != null && info.bvid.isNotBlank() &&
                (info.bvid != currentPlayingBvid || info.cid != currentPlayingCid)
            ) {
                NextWatchSuggestion(
                    currentPlayingBvid.orEmpty(), currentPlayingCid, info.bvid, info.cid,
                    info.title, info.pic,
                    context.getString(if (hasActiveExternalPlaylist()) R.string.w10v_up_next else R.string.w10v_rec_watch),
                    playlistIndex = targetPage,
                )
            } else null
        },
        play = play@{ target ->
            if (target.sourceBvid != currentPlayingBvid || target.sourceCid != currentPlayingCid) return@play false
            currentSeasonPlaybackInfo()?.let { info ->
                if (target != resolvePortraitSeasonTarget(info)) return@play false
                playPortraitSeasonTarget(target, info.ugc_season)
                return@play true
            }
            val next = pageItems.getOrNull(target.playlistIndex ?: -1)
            val info = when (next) {
                is ViewInfo -> next
                is RelatedVideo -> toViewInfoForPortraitDetail(next)
                else -> null
            }
            if (info != null && info.bvid == target.bvid && info.cid == target.cid && target.playlistIndex != null) {
                scope.launch { pagerState.animateScrollToPage(target.playlistIndex) }
                true
            } else false
        },
    )
}

@UnstableApi
@Composable
private fun VideoPageItem(
    item: Any,
    isCurrentPage: Boolean,
    onBack: () -> Unit,
    onHomeClick: () -> Unit,
    viewModel: VideoPlaybackViewModel,
    commentViewModel: VideoCommentViewModel,
    engagementOwner: PortraitVideoEngagementStore,
    knownEngagementState: VideoEngagementUiState,
    favoriteQuickSaveDefaultFolder: Boolean,
    exoPlayer: ExoPlayer,
    useTextureSurfaceForNavigation: Boolean,
    isPlayerSurfaceReady: Boolean,
    /** 系统小窗：只保留播放面与弹幕（受「小窗和画中画中不显示弹幕」约束）。 */
    isInPipMode: Boolean = false,
    entryTransitionInProgress: Boolean = false,
    currentPlayingBvid: String?, // [新增]
    currentPlayingCid: Long,
    currentPlayingAid: Long,
    isPortraitPlaybackAllowed: Boolean,
    isLoading: Boolean,
    danmakuManager: DanmakuManager,
    danmakuEnabled: Boolean,
    danmakuSmartOcclusion: Boolean,
    portraitDanmakuDisplayAreaMode: PortraitDanmakuDisplayAreaMode,
    onExitSnapshot: (String, Long, Long, String) -> Unit,
    onSearchClick: () -> Unit,
    onUserClick: (Long) -> Unit,
    onOpenBilibiliLink: ((String) -> Unit)?,
    onExitFullscreen: () -> Unit,
    onProgressUpdate: (String, Long, Long, String) -> Unit,
    watchLaterVideos: List<RelatedVideo>,
    recommendationVideos: List<RelatedVideo>,
    knownVideoAspectRatio: Float?,
    loadedPageInfo: ViewInfo?,
    qualityLabel: String,
    selectedQualityId: Int,
    availableQualityIds: List<Int>,
    switchableQualityIds: List<Int>,
    requestedAudioQuality: Int,
    selectedAudioQuality: Int,
    availableAudioQualities: List<AudioQualityOption>,
    aspectRatio: VideoAspectRatio,
    isLoggedIn: Boolean,
    isVip: Boolean,
    onQualitySelected: (Int) -> Unit,
    onAudioQualitySelected: (Int) -> Unit,
    onPlaybackSpeedSelected: (Float) -> Unit,
    onAspectRatioChange: (VideoAspectRatio) -> Unit,
    isAudioOnly: Boolean,
    onAudioOnlyToggle: () -> Unit,
    aiAudioInfo: com.android.purebilibili.data.model.response.AiAudioInfo?,
    currentAudioLanguage: String?,
    onAudioLanguageSelected: (String) -> Unit,
    onCodecSelected: (String) -> Unit,
    onSecondCodecSelected: (String) -> Unit,
    availableCodecIds: List<String>,
    videoUrl: String,
    audioUrl: String,
    menuActions: com.android.purebilibili.feature.video.ui.overlay.PiliPlayerMenuActions,
    onReloadPlayback: () -> Unit,
    enhancement: com.android.purebilibili.feature.video.ui.components.PortraitVideoEnhancementSession,
    hasRenderedFirstFrame: Boolean,
    initialProgressPositionMs: Long,
    onCommentOverlayActiveChange: (Boolean) -> Unit = {},
    onUpPreviewActiveChange: (Boolean) -> Unit,
    portraitOverlayVisible: Boolean,
    portraitCleanScreen: Boolean,
    portraitScreenLocked: Boolean,
    onTogglePortraitLock: () -> Unit,
    portraitPlayerSettings: SettingsManager.PortraitPlayerSettings,
    onPortraitCleanScreenChange: (Boolean) -> Unit,
    onPortraitOverlayVisibleChange: (Boolean) -> Unit,
    onRequestVideoChange: (String) -> Unit,
    onRequestCollectionItem: (bvid: String, cid: Long, collectionContext: UgcSeason?) -> Unit,
    onNotInterested: (bvid: String, title: String, creatorMid: Long, creatorName: String) -> Unit = { _, _, _, _ -> },
    sharedVideoSurface: @Composable (PortraitVideoSurfaceHostParams) -> Unit,
    stageWidthDp: Float? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val portraitSnackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val favoriteSnackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val showPortraitFeedback: (String) -> Unit = { feedbackMessage ->
        if (feedbackMessage.isNotBlank()) {
            scope.launch {
                portraitSnackbarHostState.currentSnackbarData?.dismiss()
                portraitSnackbarHostState.showSnackbar(
                    message = feedbackMessage,
                    duration = androidx.compose.material3.SnackbarDuration.Short,
                )
            }
        }
    }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var portraitPageInViewport by remember { mutableStateOf(false) }
    val portraitVisualWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive() &&
        portraitPageInViewport
    val portraitPlaybackWorkActive = rememberVisiblePlaybackWorkActive() && portraitPageInViewport
    val surfaceHdrRequired = if (isCurrentPage) {
        com.android.purebilibili.feature.video.ui.components.rememberVideoSurfaceHdrRequired(
            exoPlayer, selectedQualityId,
        )
    } else requiresHdrSurfaceOutput(selectedQualityId)
    val playerGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.playerGlassEnabled
    val portraitGlassSupported = com.android.purebilibili.feature.video.ui.section.supportsPlayerPageGlass(
        liquidGlassEnabled = playerGlassEnabled,
        fullscreen = true,
        portraitFullscreen = true,
        hdr = surfaceHdrRequired,
        anime4k = enhancement.pipelineActive,
        audioOnly = isAudioOnly,
        pip = isInPipMode,
    )

    val longPressSpeed = portraitPlayerSettings.longPressSpeed
    val longPressSpeedHintCloseEnabled = portraitPlayerSettings.longPressSpeedHintCloseEnabled
    val longPressSpeedHintHidden = portraitPlayerSettings.longPressSpeedHintHidden
    val longPressSpeedHintStyle = portraitPlayerSettings.longPressSpeedHintStyle
    val longPressSpeedHintScale = portraitPlayerSettings.longPressSpeedHintScale
    val longPressSpeedHintAlpha = portraitPlayerSettings.longPressSpeedHintAlpha
    val doubleTapSeekEnabled = portraitPlayerSettings.doubleTapSeekEnabled
    val seekForwardSeconds = portraitPlayerSettings.seekForwardSeconds
    val seekBackwardSeconds = portraitPlayerSettings.seekBackwardSeconds
    val playerInteractionSettings by remember(context) {
        SettingsManager.getPlayerInteractionSettings(context)
    }.collectAsStateWithLifecycle(
        initialValue = remember(context) {
            com.android.purebilibili.core.store.PlayerInteractionSettings(
                portraitSingleTapAction = SettingsManager.getPortraitSingleTapActionSync(context),
            )
        }
    )
    // 竖屏流此前没有小窗概念，弹幕会无条件跟随；进入 PiP 后与播放器共用同一套
    // 「小窗和画中画中不显示弹幕」设置，避免两条播放面在小窗里策略不一致。
    val pipNoDanmakuEnabled = portraitPlayerSettings.pipNoDanmakuEnabled
    val pipDanmakuVisible = !(isInPipMode && pipNoDanmakuEnabled)
    val currentAudioQuality = requestedAudioQuality
    val bvid = if (item is ViewInfo) item.bvid else (item as RelatedVideo).bvid
    val itemCid = if (item is ViewInfo) item.cid else (item as RelatedVideo).cid
    val itemAid = if (item is ViewInfo) item.aid else (item as RelatedVideo).aid
    val currentUiState = viewModel.uiState.collectAsStateWithLifecycle().value
    val currentSuccess = currentUiState as? VideoPlaybackUiState.Success
    
    // [修复] 手动监听 ExoPlayer 播放状态，确保 UI 及时更新
    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var portraitSubtitleControls by remember(bvid) {
        mutableStateOf(com.android.purebilibili.feature.video.ui.overlay.SubtitleControlUiState())
    }
    var portraitSubtitleCallbacks by remember(bvid) {
        mutableStateOf(com.android.purebilibili.feature.video.ui.overlay.SubtitleControlCallbacks())
    }
    val portraitLockHaptic = com.android.purebilibili.core.util.rememberHapticFeedback(
        com.android.purebilibili.core.ui.AppHapticScene.PLAYER_GESTURES
    )
    var portraitFlippedHorizontal by rememberSaveable(bvid) { mutableStateOf(false) }
    var portraitFlippedVertical by rememberSaveable(bvid) { mutableStateOf(false) }
    val capturePortraitScreenshot =
        com.android.purebilibili.feature.video.ui.components.rememberVideoScreenshotAction(
            captureBitmap = { _, width, height -> enhancement.captureScreenshot(width, height) }
        )
    val portraitShareMenuSource = com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
    var pendingPortraitShare by remember(bvid, currentPlayingCid) {
        mutableStateOf<com.android.purebilibili.feature.video.share.VideoSharePayload?>(null)
    }
    com.android.purebilibili.feature.video.share.VideoShareSheetHost(
        payload = pendingPortraitShare.takeIf { isCurrentPage },
        glassSource = portraitShareMenuSource,
        onDismiss = { pendingPortraitShare = null },
    )
    var portraitPlayerMenuVisible by remember(bvid) { mutableStateOf(false) }
    var showPortraitExternalPlaylist by rememberSaveable(bvid) { mutableStateOf(false) }
    val portraitExternalPlaylist by PlaylistManager.playlist.collectAsStateWithLifecycle()
    val portraitHasExternalPlaylist by PlaylistManager.isExternalPlaylist.collectAsStateWithLifecycle()
    var portraitEngagementModalVisible by remember(bvid) { mutableStateOf(false) }
    val portraitAnyMenuVisible = pendingPortraitShare != null || portraitPlayerMenuVisible || showPortraitExternalPlaylist || portraitEngagementModalVisible
    val portraitViewPoints by viewModel.viewPoints.collectAsStateWithLifecycle()
    val portraitPbpData by viewModel.pbpProgressData.collectAsStateWithLifecycle()
    val portraitDanmakuScope = DanmakuSettingsScope.LANDSCAPE
    val portraitDanmakuSettings by remember(context, portraitDanmakuScope) {
        SettingsManager.getDanmakuSettings(context, portraitDanmakuScope)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
            .getCachedDanmakuSettings(portraitDanmakuScope)
            ?: DanmakuSettings()
    )
    val portraitCodec by viewModel.videoCodecPreference.collectAsStateWithLifecycle()
    val portraitSecondCodec by viewModel.videoSecondCodecPreference.collectAsStateWithLifecycle()
    val portraitPlayMode by PlaylistManager.playMode.collectAsStateWithLifecycle()
    val portraitPbpRidgeSamples = remember(portraitPbpData, exoPlayer.duration) {
        portraitPbpData?.let {
            com.android.purebilibili.feature.video.progress.buildPbpRidgeSamples(
                it, exoPlayer.duration.coerceAtLeast(0L)
            )
        }.orEmpty()
    }
    val subtitleAutoPreference = portraitPlayerSettings.subtitleAutoPreference
    var keepPortraitPagerAwake by remember(exoPlayer) {
        mutableStateOf(
            shouldKeepVideoPlaybackAwake(
                playWhenReady = exoPlayer.playWhenReady,
                isPlaying = exoPlayer.isPlaying,
                playbackState = exoPlayer.playbackState
            )
        )
    }
    val isPlayerReadyForThisVideo = bvid == currentPlayingBvid &&
        (itemCid <= 0L || itemCid == currentPlayingCid)
    var currentVideoAspect by remember(
        bvid, itemCid, currentPlayingBvid, currentPlayingCid, isCurrentPage, knownVideoAspectRatio,
    ) {
        mutableFloatStateOf(
            resolvePortraitInitialVideoAspectRatio(
                itemBvid = bvid,
                currentPlayingBvid = currentPlayingBvid.takeIf {
                    isPlayerReadyForThisVideo && shouldSkipPortraitReloadForCurrentMedia(
                        currentPlayingBvid, bvid, exoPlayer.currentMediaItem?.mediaId,
                        currentPlayingCid, currentPlayingCid,
                    )
                },
                playerVideoWidth = exoPlayer.videoSize.width,
                playerVideoHeight = exoPlayer.videoSize.height,
                pixelWidthHeightRatio = exoPlayer.videoSize.pixelWidthHeightRatio,
                unappliedRotationDegrees = exoPlayer.videoSize.unappliedRotationDegrees,
                knownVideoAspectRatio = knownVideoAspectRatio
            )
        )
    }
    
    PortraitPlayerObservation(
        exoPlayer, bvid, itemCid, isCurrentPage, currentPlayingBvid, currentPlayingCid,
        knownVideoAspectRatio, aspectRatio, isPlayerReadyForThisVideo,
        viewProvider = { playerViewRef },
        onPlaying = { isPlaying = it },
        onAwake = { keepPortraitPagerAwake = it },
        onAspect = { currentVideoAspect = it },
    )

    // 同一 BVID 的分 P 也要等对应媒体接管输出。
    val pageVideoSize = if (isCurrentPage && isPlayerReadyForThisVideo && shouldSkipPortraitReloadForCurrentMedia(
            currentPlayingBvid, bvid, exoPlayer.currentMediaItem?.mediaId,
            currentPlayingCid, currentPlayingCid,
        )
    ) exoPlayer.videoSize else VideoSize.UNKNOWN
    val displayedVideoSize = resolveDisplayedVideoPixelSize(
        width = pageVideoSize.width,
        height = pageVideoSize.height,
        pixelWidthHeightRatio = pageVideoSize.pixelWidthHeightRatio,
        unappliedRotationDegrees = pageVideoSize.unappliedRotationDegrees,
    )
    val shouldKeepPortraitPagerItemAwake = isPortraitPlaybackAllowed &&
        keepPortraitPagerAwake &&
        isPlayerReadyForThisVideo
    val snapshotCid = if (isPlayerReadyForThisVideo && currentPlayingCid > 0L) {
        currentPlayingCid
    } else {
        0L
    }
    com.android.purebilibili.feature.video.ui.section.PortraitExitSource(
        view = playerViewRef.takeIf {
            isCurrentPage && isPlayerReadyForThisVideo && enhancement.hasRenderedOutputFrame &&
                !surfaceHdrRequired && !enhancement.pipelineActive && !isInPipMode && !isAudioOnly
        },
        bvid = bvid,
        cid = snapshotCid,
    )
    val activeAid = resolvePortraitActiveAid(
        isPlayerReadyForThisVideo = isPlayerReadyForThisVideo,
        itemAid = itemAid,
        currentPlayingAid = currentPlayingAid
    )
    val currentComposerCid by rememberUpdatedState(snapshotCid.takeIf { isCurrentPage })
    var portraitComposerVisible by rememberSaveable(bvid, snapshotCid) { mutableStateOf(false) }
    var portraitComposerSending by remember(bvid, snapshotCid) { mutableStateOf(false) }
    var portraitComposerText by rememberSaveable(bvid, snapshotCid) { mutableStateOf("") }
    var portraitComposerAttention by rememberSaveable(bvid, snapshotCid) { mutableStateOf(false) }
    var portraitComposerColor by rememberSaveable(bvid, snapshotCid) { mutableIntStateOf(16777215) }
    var portraitComposerMode by rememberSaveable(bvid, snapshotCid) { mutableIntStateOf(1) }
    var portraitComposerFontSize by rememberSaveable(bvid, snapshotCid) { mutableIntStateOf(25) }
    DisposableEffect(exoPlayer, portraitComposerVisible, bvid, snapshotCid) {
        val mediaId = exoPlayer.currentMediaItem?.mediaId
        val resumePlayback = portraitComposerVisible && isCurrentPage && exoPlayer.isPlaying
        if (portraitComposerVisible && isCurrentPage) exoPlayer.pause()
        onDispose {
            if (resumePlayback && exoPlayer.currentMediaItem?.mediaId == mediaId) {
                exoPlayer.play()
            }
        }
    }

    LaunchedEffect(
        playerViewRef,
        isCurrentPage,
        isPlayerReadyForThisVideo,
        currentPlayingBvid,
        enhancement.pipelineActive,
    ) {
        if (enhancement.pipelineActive) return@LaunchedEffect
        val view = playerViewRef ?: return@LaunchedEffect
        if (!shouldRebindSharedPlayerSurfaceOnAttach(
                isCurrentPage = isCurrentPage,
                isPlayerReadyForThisVideo = isPlayerReadyForThisVideo,
                hasPlayerView = true,
            )
        ) {
            return@LaunchedEffect
        }

        // 接管播放器输出。尺寸变化只更新视口，避免解绑正在出画的表面。
        rebindPlayerSurfaceIfNeeded(playerView = view, player = exoPlayer)
    }

    val directPortraitVideo by rememberUpdatedState(!isInPipMode && !isAudioOnly && !enhancement.pipelineActive)
    DisposableEffect(
        lifecycleOwner,
        danmakuManager,
        exoPlayer,
        playerViewRef,
        isCurrentPage,
        isPlayerReadyForThisVideo,
        enhancement.pipelineActive,
    ) {
        var hasObservedHostPause = false
        var recoveryJob: kotlinx.coroutines.Job? = null
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                hasObservedHostPause = true
                recoveryJob?.cancel()
                return@LifecycleEventObserver
            }
            if (event != androidx.lifecycle.Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver
            // Registering a new observer immediately delivers the current lifecycle state.
            // Surface/page changes are handled above and must not trigger foreground recovery.
            if (!hasObservedHostPause) return@LifecycleEventObserver
            hasObservedHostPause = false
            val view = playerViewRef
            if (enhancement.pipelineActive) return@LifecycleEventObserver
            if (
                !shouldRecoverPortraitPagerSurfaceOnResume(
                    isCurrentPage = isCurrentPage,
                    isPlayerReadyForThisVideo = isPlayerReadyForThisVideo,
                    hasPlayerView = view != null
                )
            ) {
                return@LifecycleEventObserver
            }

            recoveryJob?.cancel()
            if (view != null && directPortraitVideo && !exoPlayer.playWhenReady) {
                danmakuManager.recoverAfterForeground(
                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                    playWhenReady = false,
                    playbackState = exoPlayer.playbackState,
                    preserveTimeline = true,
                )
                recoveryJob = scope.launch {
                    recoverPausedVideoOutput(
                        player = exoPlayer,
                        view = view,
                        active = { directPortraitVideo && playerViewRef === view },
                        rebind = { rebindPlayerSurfaceIfNeeded(view, exoPlayer) },
                    )
                }
                return@LifecycleEventObserver
            }
            view?.let { playerView ->
                rebindPlayerSurfaceIfNeeded(playerView = playerView, player = exoPlayer)
            }
            recoveryJob = scope.launch {
                delay(FOREGROUND_SURFACE_RECOVERY_DELAY_MS)
                val retryView = playerViewRef ?: return@launch
                if (enhancement.pipelineActive) return@launch
                if (
                    !shouldRecoverPortraitPagerSurfaceOnResume(
                        isCurrentPage = isCurrentPage,
                        isPlayerReadyForThisVideo = isPlayerReadyForThisVideo,
                        hasPlayerView = true
                    )
                ) {
                    return@launch
                }

                rebindPlayerSurfaceIfNeeded(playerView = retryView, player = exoPlayer)
                if (
                    shouldKickPlaybackAfterSurfaceRecovery(
                        suppressionReason = exoPlayer.playbackSuppressionReason,
                        playWhenReady = exoPlayer.playWhenReady,
                        isPlaying = exoPlayer.isPlaying,
                        playbackState = exoPlayer.playbackState
                    )
                ) {
                    exoPlayer.play()
                }
                danmakuManager.recoverAfterForeground(
                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                    playWhenReady = exoPlayer.playWhenReady,
                    playbackState = exoPlayer.playbackState,
                    preserveTimeline = true
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            recoveryJob?.cancel()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val title = if (item is ViewInfo) item.title else (item as RelatedVideo).title
    val cover = if (item is ViewInfo) item.pic else (item as RelatedVideo).pic
    val seedAuthorName = if (item is ViewInfo) item.owner.name else (item as RelatedVideo).owner.name
    val seedAuthorFace = if (item is ViewInfo) item.owner.face else (item as RelatedVideo).owner.face
    val seedAuthorMid = if (item is ViewInfo) item.owner.mid else (item as RelatedVideo).owner.mid

    // 提取时长
    val initialDuration = if (item is RelatedVideo) {
        item.duration * 1000L
    } else if (item is ViewInfo) {
        (item.pages.firstOrNull()?.duration ?: 0L) * 1000L
    } else {
        0L
    }

    // 互动状态
    var showCommentSheet by remember(bvid) { mutableStateOf(false) }
    var showDetailSheet by remember(bvid) { mutableStateOf(false) }
    var detailSheetTransitionActive by remember(bvid) { mutableStateOf(false) }
    var showUpPreview by remember(bvid) { mutableStateOf(false) }
    // 保持 MutableFloatState 引用而非委托直读，使评论/UP 半屏弹窗展开动画只触发 graphicsLayer 更新，
    // 不在每帧引发整页 VideoPageItem 重组与 LaunchedEffect 重启。
    val commentSheetVisibilityProgressState = remember(bvid) { mutableFloatStateOf(0f) }
    val upPreviewVisibilityProgressState = remember(bvid) { mutableFloatStateOf(0f) }
    val commentSheetExpanding by remember(bvid) {
        derivedStateOf { commentSheetVisibilityProgressState.floatValue > 0.001f }
    }
    val upPreviewExpanding by remember(bvid) {
        derivedStateOf { upPreviewVisibilityProgressState.floatValue > 0.001f }
    }
    val anyOverlaySheetExpanding by remember(bvid) {
        derivedStateOf { commentSheetExpanding || upPreviewExpanding }
    }
    val commentSheetSubtitleCompact by remember(bvid) {
        derivedStateOf { commentSheetVisibilityProgressState.floatValue > 0.35f }
    }
    val portraitCommentStateHandle = commentViewModel.commentState.collectAsStateWithLifecycle()
    val subReplyState by commentViewModel.subReplyState.collectAsStateWithLifecycle()
    var portraitPageWidthPx by remember { mutableIntStateOf(0) }
    var portraitPageHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val isVerticalContent = currentVideoAspect < 1f
    val portraitPagerFillContainer = resolvePortraitPagerFillContainer(
        aspectRatio = aspectRatio,
        isVerticalContent = isVerticalContent
    )
    val portraitPagerViewportAspect = resolvePortraitPagerViewportAspect(
        aspectRatio = aspectRatio,
        currentVideoAspect = currentVideoAspect,
        isVerticalContent = isVerticalContent
    )
    val portraitPagerResizeMode = resolvePortraitPagerResizeMode(
        aspectRatio = aspectRatio,
        isVerticalContent = isVerticalContent
    )
    val portraitContentFrameAspect = if (
        portraitPagerResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT
    ) {
        // 外框可选固定比例，内部视频仍按片源比例适配。
        currentVideoAspect
    } else {
        0f
    }
    val portraitViewportVerticalOffsetPx = with(density) {
        resolvePortraitVideoViewportVerticalOffsetDp(
            currentVideoAspect = portraitPagerViewportAspect,
            fillContainer = portraitPagerFillContainer,
            isLandscape = portraitPageWidthPx > portraitPageHeightPx,
            liquidGlassEnabled = playerGlassEnabled,
        ).dp.toPx()
    }
    val danmakuInputVisible by viewModel.showDanmakuInputDialog.collectAsStateWithLifecycle()
    val commentInputVisible by viewModel.showCommentDialog.collectAsStateWithLifecycle()
    // 评论、预览和播放器菜单打开时暂停底层画面手势。
    val playerGesturesEnabled =
        !anyOverlaySheetExpanding &&
            !showCommentSheet && !subReplyState.visible && !showUpPreview &&
            !showDetailSheet && !detailSheetTransitionActive && !portraitAnyMenuVisible && !portraitScreenLocked && !portraitComposerVisible &&
            !danmakuInputVisible && !commentInputVisible

    LaunchedEffect(isCurrentPage, bvid) {
        if (!isCurrentPage) {
            showCommentSheet = false
            showDetailSheet = false
            detailSheetTransitionActive = false
            showUpPreview = false
            pendingPortraitShare = null
            showPortraitExternalPlaylist = false
            portraitComposerVisible = false
            commentSheetVisibilityProgressState.floatValue = 0f
            upPreviewVisibilityProgressState.floatValue = 0f
            onCommentOverlayActiveChange(false)
            onUpPreviewActiveChange(false)
        }
    }

    LaunchedEffect(
        isCurrentPage,
        showCommentSheet,
        showDetailSheet,
        detailSheetTransitionActive,
        commentInputVisible,
        danmakuInputVisible,
        subReplyState.visible,
        commentSheetExpanding,
        portraitAnyMenuVisible,
        portraitScreenLocked,
        portraitComposerVisible,
    ) {
        onCommentOverlayActiveChange(
            isCurrentPage && (
                portraitAnyMenuVisible || portraitScreenLocked || portraitComposerVisible ||
                    commentInputVisible || danmakuInputVisible ||
                    shouldBlockPortraitPagerScrollForCommentOverlay(
                        commentSheetVisible = showCommentSheet,
                        subReplyVisible = subReplyState.visible,
                        commentVisibilityProgress = if (commentSheetExpanding) 1f else 0f,
                        detailSheetVisible = showDetailSheet || detailSheetTransitionActive,
                    )
                )
        )
    }

    LaunchedEffect(isCurrentPage, showUpPreview, upPreviewExpanding) {
        // 收起动画中 progress 仍 >0，继续挡竖滑，避免半屏回弹时被 pager 抢走手势
        onUpPreviewActiveChange(
            isCurrentPage && (showUpPreview || upPreviewExpanding)
        )
    }

    // 进度状态 (从播放器获取)
    val portraitProgress = remember(bvid, snapshotCid, initialDuration, initialProgressPositionMs) {
        mutableStateOf(
            PlayerProgress(
                current = initialProgressPositionMs.coerceAtLeast(0L),
                duration = initialDuration,
                buffered = initialProgressPositionMs.coerceAtLeast(0L)
            )
        )
    }
    var progressState by portraitProgress
    val progressDuration by remember(portraitProgress) {
        derivedStateOf { portraitProgress.value.duration }
    }
    var seekSession by remember(bvid, snapshotCid, initialProgressPositionMs) {
        mutableStateOf(
            syncPlaybackSeekSession(
                state = PlaybackSeekSessionState(),
                playbackPositionMs = initialProgressPositionMs.coerceAtLeast(0L)
            )
        )
    }
    
    // 进度提交节流：避免每 200ms 把位置写回详情页巨型状态。
    var lastProgressCommitBvid by remember(bvid) { mutableStateOf<String?>(null) }
    var lastProgressCommitCid by remember(bvid) { mutableLongStateOf(0L) }
    var lastProgressCommitPositionMs by remember(bvid) { mutableLongStateOf(-1L) }
    // 将交互标志与持续变化的播放位置分开，页面只观察低频状态。
    val seekSliderMoving by remember(bvid, snapshotCid, initialProgressPositionMs) {
        derivedStateOf { seekSession.isSliderMoving }
    }
    val pendingSeekPosition by remember(bvid, snapshotCid, initialProgressPositionMs) {
        derivedStateOf { seekSession.pendingSeekPositionMs }
    }

    com.android.purebilibili.feature.video.ui.overlay.VideoPlayerProgressEffect(
        player = exoPlayer,
        bvid = bvid,
        cid = snapshotCid,
        videoDuration = initialDuration,
        controlsVisible = portraitOverlayVisible,
        samplingActive = isCurrentPage && isPortraitPlaybackAllowed &&
            isPlayerReadyForThisVideo && portraitPlaybackWorkActive,
        hasPendingSeekResume = pendingSeekPosition != null,
        highFrequencyProgressActive = false,
        onProgress = { sample ->
            val effectivePosition = if (sample.current == 0L &&
                progressState.current > 0L && !hasRenderedFirstFrame
            ) progressState.current else sample.current
            seekSession = syncPlaybackSeekSession(
                state = seekSession,
                playbackPositionMs = effectivePosition,
                hasPlaybackResumedAfterPendingSeek = exoPlayer.isPlaying,
                playbackEnded = exoPlayer.playbackState == Player.STATE_ENDED,
            )
            progressState = if (sample.current == seekSession.sliderPositionMs) sample
                else sample.copy(current = seekSession.sliderPositionMs)
            if ((exoPlayer.isPlaying || effectivePosition > 0L) &&
                shouldCommitPortraitProgressToDetailState(
                    previousBvid = lastProgressCommitBvid,
                    previousCid = lastProgressCommitCid,
                    previousPositionMs = lastProgressCommitPositionMs,
                    nextBvid = bvid,
                    nextCid = snapshotCid,
                    nextPositionMs = effectivePosition,
                )
            ) {
                lastProgressCommitBvid = bvid
                lastProgressCommitCid = snapshotCid
                lastProgressCommitPositionMs = effectivePosition
                onProgressUpdate(bvid, effectivePosition, snapshotCid, cover)
            }
        },
    )

    PortraitSeekRecoveryEffect(
        exoPlayer, pendingSeekPosition, isCurrentPage, isPortraitPlaybackAllowed,
        session = { seekSession },
    )

    // 手势调整进度状态
    var isSeekGesture by remember { mutableStateOf(false) }
    // 中央横滑调进度的刻度触感：拖起轻振，跨过整秒时走速度自适应衰减刻度。
    val seekGestureHaptic = rememberHapticFeedback(AppHapticScene.PLAYER_SEEK)
    val portraitZoomDetentRichHaptic = com.android.purebilibili.core.ui.rememberRichHapticFeedback(AppHapticScene.PLAYER_GESTURES)
    val latestPortraitZoomDetentRichHaptic by rememberUpdatedState(portraitZoomDetentRichHaptic)
    val seekAdaptiveTickHaptic = com.android.purebilibili.core.ui.rememberVelocityAdaptiveTickHaptic(
        scene = AppHapticScene.PLAYER_SEEK,
        pattern = com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_TICK,
        minIntervalMs = com.android.purebilibili.feature.video.ui.overlay.SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS,
        crispIntervalMs = com.android.purebilibili.feature.video.ui.overlay.SEEK_ADAPTIVE_TICK_CRISP_INTERVAL_MS,
    )
    val latestSeekAdaptiveTickHaptic by rememberUpdatedState(seekAdaptiveTickHaptic)
    val seekGestureHapticPolicy = remember {
        SeekTickHapticPolicy(
            minIntervalMs = com.android.purebilibili.feature.video.ui.overlay.SEEK_ADAPTIVE_TICK_MIN_INTERVAL_MS,
        )
    }
    var seekStartPosition by remember { mutableLongStateOf(0L) }
    var seekTargetPosition by remember { mutableLongStateOf(0L) }
    var isLongPressing by remember { mutableStateOf(false) }
    var longPressSpeedLocked by remember(bvid) { mutableStateOf(false) }
    var longPressOriginPlaybackParameters by remember { mutableStateOf(PlaybackParameters.DEFAULT) }
    var effectiveLongPressSpeed by remember { mutableFloatStateOf(longPressSpeed) }
    var longPressSlideBaseSpeed by remember(bvid) { mutableFloatStateOf(longPressSpeed) }
    var longPressStartX by remember(bvid) { mutableFloatStateOf(0f) }
    var longPressStartY by remember(bvid) { mutableFloatStateOf(0f) }
    var longPressStartedAt by remember(bvid) { mutableLongStateOf(0L) }
    var longPressLockedAtGestureStart by remember(bvid) { mutableStateOf(false) }
    var longPressSlideAccumulatedX by remember(bvid) { mutableFloatStateOf(0f) }
    var longPressSlideAccumulatedY by remember(bvid) { mutableFloatStateOf(0f) }
    val longPressSlideSession = remember(bvid) {
        com.android.purebilibili.feature.video.ui.section.LongPressSlideSpeedSessionState(
            initialSpeed = longPressSpeed,
            initialObservedSpeed = exoPlayer.playbackParameters.speed,
        )
    }
    val portraitSlideHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var showLongPressSpeedFeedback by remember { mutableStateOf(false) }
    var longPressSpeedHintDismissed by remember(bvid) { mutableStateOf(false) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var seekFeedbackVisible by remember { mutableStateOf(false) }
    var seekFeedbackGeneration by remember { mutableLongStateOf(0L) }
    val zoomController = com.android.purebilibili.feature.video.ui.section.rememberViewportZoomController(bvid)
    var scale by zoomController.scaleState
    var panX by zoomController.panXState
    var panY by zoomController.panYState
    val viewportZoomed by remember(bvid) { derivedStateOf { isPlayerViewportZoomed(scale) } }

    fun resetViewportTransform() = zoomController.reset()

    fun applyPortraitTemporaryPlaybackParameters(parameters: PlaybackParameters) {
        // 临时倍速作用于当前竖屏页面的播放器，松手或解锁时还原原始参数。
        exoPlayer.playbackParameters = parameters
    }

    val latestPlayerInteractionSettings = rememberUpdatedState(playerInteractionSettings)
    fun unlockPortraitLongPressSpeed(showFeedbackToast: Boolean = false) {
        if (!isLongPressing && !longPressSpeedLocked) return
        longPressSpeedLocked = false
        isLongPressing = false
        showLongPressSpeedFeedback = false
        longPressSpeedHintDismissed = false
        longPressSlideAccumulatedX = 0f
        longPressSlideAccumulatedY = 0f
        applyPortraitTemporaryPlaybackParameters(longPressOriginPlaybackParameters)
        longPressSlideSession.onLongPressEnd(restoredSpeed = longPressOriginPlaybackParameters.speed)
        if (showFeedbackToast && latestPlayerInteractionSettings.value.longPressSpeedLockFeedbackEnabled) {
            showPortraitFeedback(context.getString(R.string.w10v_speed_unlocked))
        }
    }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            resetViewportTransform()
        }
    }

    LaunchedEffect(isCurrentPage, isLongPressing, longPressSpeedLocked, longPressOriginPlaybackParameters) {
        if (shouldRestorePortraitLongPressSpeed(
                isLongPressing = isLongPressing || longPressSpeedLocked,
                isCurrentPage = isCurrentPage,
            )
        ) {
            unlockPortraitLongPressSpeed(showFeedbackToast = false)
        }
    }

    LaunchedEffect(playerInteractionSettings.longPressSpeedLockEnabled, portraitScreenLocked) {
        if ((!playerInteractionSettings.longPressSpeedLockEnabled || portraitScreenLocked) &&
            (isLongPressing || longPressSpeedLocked)
        ) {
            unlockPortraitLongPressSpeed(showFeedbackToast = false)
        }
    }

    LaunchedEffect(
        isLongPressing,
        longPressSpeedLocked,
        playerInteractionSettings.longPressSpeedSlideMode,
        effectiveLongPressSpeed,
        currentAudioQuality,
    ) {
        if (
            isLongPressing &&
            !longPressSpeedLocked &&
            playerInteractionSettings.longPressSpeedSlideMode ==
                com.android.purebilibili.core.store.LongPressSpeedSlideMode.CONTINUOUS &&
            kotlin.math.abs(effectiveLongPressSpeed - longPressSlideSession.lastAppliedSpeed) > 0.001f
        ) {
            delay(com.android.purebilibili.feature.video.ui.section.LONG_PRESS_CONTINUOUS_SPEED_APPLY_THROTTLE_MS)
            if (
                isLongPressing &&
                !longPressSpeedLocked &&
                kotlin.math.abs(effectiveLongPressSpeed - longPressSlideSession.lastAppliedSpeed) > 0.001f
            ) {
                val applied = resolveLongPressPlaybackParameters(
                    requestedSpeed = effectiveLongPressSpeed,
                    currentAudioQuality = currentAudioQuality,
                )
                applyPortraitTemporaryPlaybackParameters(applied)
                longPressSlideSession.lastAppliedSpeed = effectiveLongPressSpeed
                longPressSlideSession.lastAppliedAtMs = android.os.SystemClock.elapsedRealtime()
            }
        }
    }

    val playerLifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    val controlsOverlayOpen = showCommentSheet || subReplyState.visible || showDetailSheet || detailSheetTransitionActive ||
        showUpPreview || anyOverlaySheetExpanding ||
        portraitAnyMenuVisible || portraitScreenLocked || portraitComposerVisible ||
        danmakuInputVisible || commentInputVisible
    val portraitOverlayControlsVisible = isCurrentPage && !portraitCleanScreen &&
        resolvePortraitOverlayControlsVisible(
            portraitOverlayVisible = portraitOverlayVisible,
            showDetailSheet = showDetailSheet || detailSheetTransitionActive,
            otherSheetVisible = showCommentSheet || subReplyState.visible || showUpPreview ||
                anyOverlaySheetExpanding,
        )
    // 后台音频许可不作为采集许可；仅当前页聚焦且玻璃控件实际可见时录制背景，评论/详情弹窗遮挡或清屏时暂停录制。
    val sampleSurface = playerViewRef?.videoSurfaceView is android.view.SurfaceView && isPlayerReadyForThisVideo
    val longPressFeedbackVisible = shouldShowLongPressSpeedFeedback(
        isLongPressing = isLongPressing || longPressSpeedLocked,
        isPlaybackSurfaceActive = isCurrentPage,
        hintDismissed = longPressSpeedHintDismissed && !longPressSpeedLocked,
        hintHidden = longPressSpeedHintHidden && !longPressSpeedLocked,
    )
    val glassFeedbackVisible = isSeekGesture || seekFeedbackVisible || longPressFeedbackVisible
    val portraitPageBackdrop = rememberPortraitPageBackdrop(
        sampleSurface = sampleSurface,
        glassSupported = portraitGlassSupported,
        active = portraitVisualWorkActive && isCurrentPage && isPortraitPlaybackAllowed &&
            !isInPipMode && !entryTransitionInProgress,
        controlsVisible = portraitOverlayControlsVisible || glassFeedbackVisible,
    )
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(
        enabled = isCurrentPage && portraitCleanScreen && !controlsOverlayOpen && !isInPipMode,
    ) {
        onPortraitCleanScreenChange(false)
    }
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(
        enabled = isCurrentPage && portraitScreenLocked && !isInPipMode,
    ) {
        onPortraitOverlayVisibleChange(true)
        showPortraitFeedback(context.getString(R.string.vp_ov_locked))
    }
    val latestOnPortraitOverlayVisibleChange by rememberUpdatedState(onPortraitOverlayVisibleChange)
    LaunchedEffect(bvid, isCurrentPage) {
        if (isCurrentPage) latestOnPortraitOverlayVisibleChange(!portraitCleanScreen)
    }

    val latestIsLongPressing by rememberUpdatedState(isLongPressing)
    val latestLongPressSpeedLocked by rememberUpdatedState(longPressSpeedLocked)
    val latestLongPressOriginPlaybackParameters by rememberUpdatedState(longPressOriginPlaybackParameters)
    DisposableEffect(exoPlayer) {
        onDispose {
            if (latestIsLongPressing || latestLongPressSpeedLocked) {
                exoPlayer.playbackParameters = latestLongPressOriginPlaybackParameters
            }
        }
    }

    // 横屏视频在竖屏页上下 letterbox 黑边：动态采样模糊（默认开，设置可关）
    val letterboxAmbientHazeEnabled = portraitPlayerSettings.letterboxAmbientHazeEnabled
    val letterboxViewportSize = remember(
        portraitPageWidthPx,
        portraitPageHeightPx,
        portraitPagerViewportAspect,
        portraitPagerFillContainer,
    ) {
        resolvePortraitVideoViewportSize(
            containerWidth = portraitPageWidthPx,
            containerHeight = portraitPageHeightPx,
            currentVideoAspect = portraitPagerViewportAspect,
            fillContainer = portraitPagerFillContainer,
        )
    }
    val letterboxBarHeightPx = resolvePortraitLetterboxBarHeightPx(
        containerHeightPx = portraitPageHeightPx,
        viewportHeightPx = letterboxViewportSize.height,
        fillContainer = portraitPagerFillContainer,
    )
    val shouldCaptureLetterboxAmbient = shouldCapturePortraitLetterboxAmbientFrame(
        isCurrentPage = isCurrentPage,
        letterboxAmbientHazeEnabled = letterboxAmbientHazeEnabled,
        letterboxBarHeightPx = letterboxBarHeightPx,
        isPlayerReadyForThisVideo = isPlayerReadyForThisVideo,
    )
    val portraitGlassFrame = if (portraitPageBackdrop != null && sampleSurface) {
        remember(bvid, snapshotCid, playerViewRef) {
            mutableStateOf<com.android.purebilibili.feature.video.ambient.AmbientRenderFrame?>(null)
        }
    } else null
    val portraitGlassReady by remember(portraitGlassFrame) {
        derivedStateOf { portraitGlassFrame?.value?.videoBoundsInWindow != null }
    }
    val portraitAmbient = com.android.purebilibili.feature.video.ambient.rememberStandaloneAmbientPresentation(
        glassFrame = portraitGlassFrame,
        player = exoPlayer,
        playerView = playerViewRef,
        identity = bvid to snapshotCid,
        quality = selectedQualityId,
        width = letterboxViewportSize.width,
        height = letterboxViewportSize.height,
        enabled = shouldCaptureLetterboxAmbient && isPortraitPlaybackAllowed && !isInPipMode && !isAudioOnly,
        firstFrameReady = hasRenderedFirstFrame && isPlayerSurfaceReady,
        hdr = surfaceHdrRequired,
        anime4k = enhancement.pipelineActive,
    )

    val danmakuTapCoordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val latestPortraitOverlayVisible = rememberUpdatedState(portraitOverlayVisible)
    val latestPortraitCleanScreen = rememberUpdatedState(portraitCleanScreen)
    val latestDanmakuEnabled = rememberUpdatedState(danmakuEnabled)
    val latestDoubleTapSeekEnabled = rememberUpdatedState(doubleTapSeekEnabled)
    val latestSeekForwardSeconds = rememberUpdatedState(seekForwardSeconds)
    val latestSeekBackwardSeconds = rememberUpdatedState(seekBackwardSeconds)
    val latestLongPressSpeed = rememberUpdatedState(longPressSpeed)
    val latestCurrentAudioQuality = rememberUpdatedState(currentAudioQuality)
    val latestProgressDuration = rememberUpdatedState(progressDuration)
    val portraitGestureCallbacks = remember(exoPlayer, danmakuManager, bvid, zoomController, longPressSlideSession) {
        PortraitPageGestureCallbacks(
            getScale = { scale },
            setScale = { scale = it },
            getPanX = { panX },
            setPanX = { panX = it },
            getPanY = { panY },
            setPanY = { panY = it },
            isLongPressing = { isLongPressing },
            onCancelLongPress = {
                if (!longPressSpeedLocked) {
                    applyPortraitTemporaryPlaybackParameters(longPressOriginPlaybackParameters)
                    showLongPressSpeedFeedback = false
                }
                isLongPressing = false
                longPressSlideAccumulatedX = 0f
                longPressSlideAccumulatedY = 0f
                longPressSlideSession.onLongPressEnd(
                    restoredSpeed = if (!longPressSpeedLocked) longPressOriginPlaybackParameters.speed else null,
                )
            },
            onStartLongPress = { origin, applied, startOffset ->
                val nowMs = android.os.SystemClock.elapsedRealtime()
                longPressStartX = startOffset.x
                longPressStartY = startOffset.y
                longPressStartedAt = nowMs
                longPressLockedAtGestureStart = longPressSpeedLocked
                longPressSlideAccumulatedX = 0f
                longPressSlideAccumulatedY = 0f
                if (!longPressSpeedLocked) {
                    longPressOriginPlaybackParameters = origin
                    longPressSlideBaseSpeed = applied.speed
                    effectiveLongPressSpeed = applied.speed
                    applyPortraitTemporaryPlaybackParameters(applied)
                }
                longPressSlideSession.onLongPressStart(
                    appliedSpeed = effectiveLongPressSpeed,
                    nowMs = nowMs,
                )
                isLongPressing = true
                portraitLockHaptic(HapticType.MEDIUM)
                longPressSpeedHintDismissed = false
                showLongPressSpeedFeedback = true
            },
            onLongPressDrag = { position, delta, containerWidthPx, containerHeightPx ->
                val settings = latestPlayerInteractionSettings.value
                longPressSlideAccumulatedX += delta.x
                longPressSlideAccumulatedY += delta.y
                val slideMode = settings.longPressSpeedSlideMode
                if (
                    !longPressSpeedLocked &&
                    slideMode != com.android.purebilibili.core.store.LongPressSpeedSlideMode.OFF
                ) {
                    longPressSlideSession.handleSlide(
                        mode = slideMode,
                        baseSpeed = longPressSlideBaseSpeed,
                        currentSpeed = effectiveLongPressSpeed,
                        accumulatedDragXPx = longPressSlideAccumulatedX,
                        accumulatedDragYPx = longPressSlideAccumulatedY,
                        axisLockThresholdPx = with(density) {
                            com.android.purebilibili.feature.video.ui.section.LONG_PRESS_SLIDE_AXIS_LOCK_DP.dp.toPx()
                        },
                        allowVerticalSlide = !settings.longPressSpeedLockEnabled,
                        deadzonePx = with(density) {
                            com.android.purebilibili.feature.video.ui.section.LONG_PRESS_CONTINUOUS_SPEED_DEADZONE_DP.dp.toPx()
                        },
                        continuousStepPx = with(density) {
                            com.android.purebilibili.feature.video.ui.section.LONG_PRESS_CONTINUOUS_SPEED_STEP_DP.dp.toPx()
                        },
                        presetStepPx = with(density) {
                            com.android.purebilibili.feature.video.ui.section.LONG_PRESS_SLIDE_SPEED_STEP_DP.dp.toPx()
                        },
                        nowMs = android.os.SystemClock.elapsedRealtime(),
                        haptic = portraitSlideHaptic,
                        onSpeedChanged = { requestedSpeed ->
                            val applied = resolveLongPressPlaybackParameters(
                                requestedSpeed = requestedSpeed,
                                currentAudioQuality = latestCurrentAudioQuality.value,
                            )
                            effectiveLongPressSpeed = applied.speed
                        },
                        applySpeed = { requestedSpeed ->
                            val applied = resolveLongPressPlaybackParameters(
                                requestedSpeed = requestedSpeed,
                                currentAudioQuality = latestCurrentAudioQuality.value,
                            )
                            applyPortraitTemporaryPlaybackParameters(applied)
                        },
                    )
                }
                if (settings.longPressSpeedLockEnabled) {
                    val sensitivityPolicy = com.android.purebilibili.feature.video.ui.section
                        .resolveLongPressSpeedLockSensitivityPolicy(isFullscreen = true)
                    val lockZonePx = with(density) { sensitivityPolicy.lockZoneHeightDp.dp.toPx() }
                    val minDragPx = with(density) { sensitivityPolicy.minDragDistanceDp.dp.toPx() }
                    if (
                        com.android.purebilibili.feature.video.ui.section
                            .shouldUnlockLockedLongPressSpeed(
                                longPressSpeedLocked = longPressSpeedLocked,
                                isLongPressing = isLongPressing,
                                lockedAtGestureStart = longPressLockedAtGestureStart,
                                startX = longPressStartX,
                                startY = longPressStartY,
                                currentY = position.y,
                                containerWidthPx = containerWidthPx,
                                containerHeightPx = containerHeightPx,
                                lockZoneHeightPx = lockZonePx,
                                accumulatedDragYPx = longPressSlideAccumulatedY,
                                holdDurationMs = android.os.SystemClock.elapsedRealtime() - longPressStartedAt,
                                minDragDistancePx = minDragPx,
                            )
                    ) {
                        portraitLockHaptic(HapticType.MEDIUM)
                        unlockPortraitLongPressSpeed(showFeedbackToast = true)
                    } else if (
                        com.android.purebilibili.feature.video.ui.section
                            .shouldLockLongPressSpeedInTargetZone(
                                isLongPressing = isLongPressing,
                                alreadyLocked = longPressSpeedLocked,
                                currentPointerY = position.y,
                                containerHeightPx = containerHeightPx,
                                lockZoneHeightPx = lockZonePx,
                                accumulatedDragYPx = longPressSlideAccumulatedY,
                                minDragDistancePx = minDragPx,
                            )
                    ) {
                        longPressSpeedLocked = true
                        longPressSlideSession.flushPendingSpeedIfNeeded(effectiveLongPressSpeed) { requestedSpeed ->
                            val applied = resolveLongPressPlaybackParameters(
                                requestedSpeed = requestedSpeed,
                                currentAudioQuality = latestCurrentAudioQuality.value,
                            )
                            applyPortraitTemporaryPlaybackParameters(applied)
                        }
                        portraitLockHaptic(HapticType.MEDIUM)
                        if (settings.longPressSpeedLockFeedbackEnabled) {
                            val spdLabel = com.android.purebilibili.feature.video.ui.section
                                .formatLongPressSpeedLabel(effectiveLongPressSpeed)
                            showPortraitFeedback(
                                context.getString(R.string.w13_offline_speed_locked_fmt, spdLabel)
                            )
                        }
                    }
                }
            },
            onZoomSnappedToFill = {
                portraitLockHaptic(HapticType.MEDIUM)
                showPortraitFeedback(context.getString(R.string.w10v_zoom_fill_toast))
            },
            onZoomDetentCrossed = { cue ->
                latestPortraitZoomDetentRichHaptic(
                    when (cue) {
                        com.android.purebilibili.feature.video.ui.section.PlayerPinchDetentCue.ResetToOriginal ->
                            com.android.purebilibili.core.ui.AppRichHapticPattern.SEEK_SNAP
                        com.android.purebilibili.feature.video.ui.section.PlayerPinchDetentCue.MaxBoundary ->
                            com.android.purebilibili.core.ui.AppRichHapticPattern.BOUNDARY_SNAP
                    },
                )
            },
            onCancelZoomSettle = { zoomController.cancelSettle() },
            onAnimateZoomRelease = { targetScale, targetPanX, targetPanY ->
                zoomController.animateTo(targetScale, targetPanX, targetPanY)
            },
            onToggleOverlay = { visible -> latestOnPortraitOverlayVisibleChange(visible) },
            onExitCleanScreen = { onPortraitCleanScreenChange(false) },
            onSeekCommitted = { newPos -> progressState = progressState.copy(current = newPos) },
            onSeekFeedback = { deltaSeconds ->
                val feedback = nextFullscreenSeekFeedbackEvent(
                    previousGeneration = seekFeedbackGeneration,
                    deltaSeconds = deltaSeconds,
                )
                seekFeedbackGeneration = feedback.generation
                seekFeedbackText = feedback.text
                seekFeedbackVisible = true
            },
            isSeekGestureActive = { isSeekGesture },
            setSeekGestureActive = { isSeekGesture = it },
            getSeekStartPosition = { seekStartPosition },
            setSeekStartPosition = { seekStartPosition = it },
            getSeekTargetPosition = { seekTargetPosition },
            setSeekTargetPosition = { seekTargetPosition = it },
            triggerSeekHaptic = { type ->
                if (type == HapticType.GESTURE_STEP) {
                    latestSeekAdaptiveTickHaptic()
                } else {
                    seekGestureHaptic(type)
                }
            },
            triggerLockHaptic = { portraitLockHaptic(it) },
        )
    }
    // Overlay & Interaction state shared by the inner portrait stage and outer sheets.
    val isCurrentModelVideo = (currentUiState as? VideoPlaybackUiState.Success)?.info?.bvid == bvid
    val hasMatchingPageState = isCurrentModelVideo && currentSuccess?.info?.cid == snapshotCid
    com.android.purebilibili.feature.video.screen.VideoOnlineCountVisibilityEffect(
        viewModel = viewModel,
        bvid = bvid,
        cid = snapshotCid,
        pageActive = isCurrentPage && isPortraitPlaybackAllowed && !isInPipMode,
    )
    val portraitSupplementActive = isCurrentPage && isPortraitPlaybackAllowed &&
        portraitVisualWorkActive && !isInPipMode && !entryTransitionInProgress
    val portraitSubtitleDataActive = isCurrentPage && isPortraitPlaybackAllowed &&
        portraitPlaybackWorkActive && !isInPipMode && !entryTransitionInProgress
    val portraitPagePlayerInfo by rememberPortraitPagePlayerInfo(
        bvid = bvid,
        cid = snapshotCid,
        active = portraitSubtitleDataActive,
        hasSharedState = hasMatchingPageState,
    )
    val portraitHeatmapEnabled = portraitPlayerSettings.portraitHeatmapEnabled
    val portraitPagePbp by rememberPortraitPageHeatmap(
        bvid = bvid,
        cid = snapshotCid,
        aid = activeAid,
        durationMs = progressDuration,
        enabled = portraitHeatmapEnabled,
        active = portraitSupplementActive,
        hasSharedState = hasMatchingPageState,
    )
    val displayedPortraitRidgeSamples = remember(
        portraitHeatmapEnabled, hasMatchingPageState, portraitPbpRidgeSamples, portraitPagePbp, progressDuration,
    ) {
        if (!portraitHeatmapEnabled) emptyList()
        else if (hasMatchingPageState) portraitPbpRidgeSamples else portraitPagePbp?.let {
            com.android.purebilibili.feature.video.progress.buildPbpRidgeSamples(it, progressDuration)
        }.orEmpty()
    }
    val stat = if (item is ViewInfo) item.stat else (item as RelatedVideo).stat
    val fallbackDetailInfo = when (item) {
        is ViewInfo -> item
        is RelatedVideo -> toViewInfoForPortraitDetail(item)
        else -> null
    }
    val portraitDetailInfo = resolvePortraitDetailInfo(
        targetBvid = bvid,
        sharedInfo = currentSuccess?.info,
        loadedPageInfo = loadedPageInfo,
        fallbackInfo = fallbackDetailInfo,
    )
    val engagementSubject = VideoSubjectSnapshot(
        bvid = bvid, cid = snapshotCid, aid = activeAid, ownerMid = seedAuthorMid,
        title = title, coverUrl = cover, durationMs = progressDuration, generation = 1L,
    )
    val loadedEngagementInfo = loadedPageInfo?.takeIf {
        resolvePortraitEngagementSubject(engagementSubject, it) != null
    } ?: currentSuccess?.info?.takeIf {
        resolvePortraitEngagementSubject(engagementSubject, it) != null
    }
    val initialOwnerMid = loadedEngagementInfo?.owner?.mid?.takeIf { it > 0L }
        ?: portraitDetailInfo?.owner?.mid?.takeIf { it > 0L } ?: seedAuthorMid
    val pageEngagementSession = engagementOwner.session(
        subject = VideoSubjectSnapshot(
            bvid = bvid, cid = snapshotCid, aid = activeAid, ownerMid = initialOwnerMid,
            title = title, coverUrl = cover, durationMs = progressDuration,
            isRepost = loadedEngagementInfo?.isRepost ?: false, generation = 1L,
        ),
        info = loadedEngagementInfo,
        seed = resolvePortraitEngagementSeed(
            bvid, activeAid, initialOwnerMid, loadedEngagementInfo, stat,
            currentSuccess, knownEngagementState,
        ),
    )
    val pageEngagementState by pageEngagementSession.model.uiState.collectAsStateWithLifecycle()
    val ownerInfo = pageEngagementSession.resolvedInfo ?: portraitDetailInfo
    val authorName = ownerInfo?.owner?.name?.takeIf { it.isNotBlank() } ?: seedAuthorName
    val authorFace = ownerInfo?.owner?.face?.takeIf { it.isNotBlank() } ?: seedAuthorFace
    val authorMid = pageEngagementState.subject?.ownerMid?.takeIf { it > 0L } ?: initialOwnerMid
    val engagementToken = remember(bvid, snapshotCid) { Any() }
    val latestEngagementNavigation by rememberUpdatedState(onRequestVideoChange)
    DisposableEffect(engagementOwner, pageEngagementSession, engagementToken, isCurrentPage) {
        if (isCurrentPage) {
            engagementOwner.activate(engagementToken, pageEngagementSession) { latestEngagementNavigation(it) }
        }
        onDispose { engagementOwner.deactivate(engagementToken) }
    }
    BindPortraitDanmaku(danmakuManager, authorMid, aspectRatio, isCurrentPage)
    val followStatusKnown = pageEngagementState.followStatusKnown
    val isFollowing = pageEngagementState.isFollowing
    val detailVideoList = remember(bvid, watchLaterVideos, recommendationVideos) {
        buildPortraitDetailVideoList(
            currentBvid = bvid,
            watchLaterVideos = watchLaterVideos,
            recommendationVideos = recommendationVideos
        )
    }
    val upPreviewSeedVideos = remember(detailVideoList.videos, authorMid, bvid) {
        detailVideoList.videos.filter { candidate ->
            candidate.owner.mid == authorMid && candidate.bvid != bvid
        }
    }
    val toggleDanmaku: () -> Unit = {
        val next = !danmakuEnabled
        danmakuManager.isEnabled = next
        scope.launch {
            SettingsManager.setDanmakuEnabled(
                context,
                next,
                portraitDanmakuScope
            )
        }
        Unit
    }
    val canHandlePortraitInteraction = shouldHandlePortraitVideoInteraction(
        isCurrentPage = isCurrentPage,
        aid = activeAid,
        bvid = bvid
    )
    val latestCanHandlePortraitInteraction by rememberUpdatedState(canHandlePortraitInteraction)
    val latestPageEngagementSession by rememberUpdatedState(pageEngagementSession)
    fun canShowFavoriteFeedback(): Boolean =
        latestCanHandlePortraitInteraction && latestPageEngagementSession === pageEngagementSession

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
    val useSideCommentPane = stageWidthDp != null && maxWidth >= 840.dp && !isInPipMode
    val sideCommentWidthDp = (maxWidth * 0.36f).coerceIn(360.dp, 440.dp)
    val stageShiftXState = animateDpAsState(
        targetValue = if (useSideCommentPane && showCommentSheet) -(sideCommentWidthDp / 2f) else 0.dp,
        animationSpec = tween(durationMillis = 240),
        label = "portraitStageShiftX",
    )
    Box(
        modifier = (if (stageWidthDp != null) {
            Modifier
                .align(Alignment.Center)
                .offset { IntOffset(stageShiftXState.value.roundToPx(), 0) }
                .width(stageWidthDp.dp)
                .fillMaxHeight()
        } else {
            Modifier.fillMaxSize()
        })
            .background(Color.Black)
            .onGloballyPositioned {
                danmakuTapCoordinates.value = it
                val bounds = it.boundsInWindow()
                val rootBounds = it.findRootCoordinates().boundsInWindow()
                portraitPageInViewport = it.isAttached && bounds.width > 0f && bounds.height > 0f &&
                    bounds.overlaps(rootBounds)
            }
            .onSizeChanged { size ->
                portraitPageWidthPx = size.width
                portraitPageHeightPx = size.height
            }
    ) {
        // The portrait pager hides system bars for immersive playback. In that state the
        // visible status-bar inset becomes zero even though the camera cutout still occupies
        // the top edge. Keep the danmaku page surface below the largest relevant safe inset.
        val pageDanmakuTopInset = with(density) {
            resolvePortraitDanmakuTopInsetPx(
                visibleStatusBarTopPx = WindowInsets.statusBars.getTop(this),
                statusBarsIgnoringVisibilityTopPx =
                    WindowInsets.statusBarsIgnoringVisibility.getTop(this),
                displayCutoutTopPx = WindowInsets.displayCutout.getTop(this),
            ).toDp()
        }

        // 画面手势只处理视频层的触点，控件层独立接收点击与拖动。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (sampleSurface) Modifier else portraitPageBackdrop?.modifier ?: Modifier)
                .portraitPageGestures(
                    context = context,
                    bvid = bvid,
                    exoPlayer = exoPlayer,
                    danmakuManager = danmakuManager,
                    danmakuTapCoordinates = danmakuTapCoordinates,
                    isCurrentPage = isCurrentPage,
                    playerGesturesEnabled = playerGesturesEnabled,
                    seekGestureHapticPolicy = seekGestureHapticPolicy,
                    overlayVisibleState = latestPortraitOverlayVisible,
                    cleanScreenState = latestPortraitCleanScreen,
                    danmakuEnabledState = latestDanmakuEnabled,
                    doubleTapSeekEnabledState = latestDoubleTapSeekEnabled,
                    seekForwardSecondsState = latestSeekForwardSeconds,
                    seekBackwardSecondsState = latestSeekBackwardSeconds,
                    longPressSpeedState = latestLongPressSpeed,
                    currentAudioQualityState = latestCurrentAudioQuality,
                    progressDurationState = latestProgressDuration,
                    playerInteractionSettingsState = latestPlayerInteractionSettings,
                    callbacks = portraitGestureCallbacks,
                ),
        ) {
        if (portraitPageBackdrop != null && portraitGlassFrame != null) {
            PlayerSurfaceGlassLayer(portraitPageBackdrop, portraitGlassFrame)
        }
        val mediaLayerModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                // 在 graphicsLayer 阶段延迟读取半屏弹窗进度，动画期间零组合期重组。
                val commentProgress = commentSheetVisibilityProgressState.floatValue
                val upProgress = upPreviewVisibilityProgressState.floatValue
                val expansion = resolvePortraitOverlaySheetExpansion(
                    commentVisibilityProgress = commentProgress,
                    upPreviewVisibilityProgress = upProgress,
                    commentSheetHeightFraction = 0.60f,
                    upPreviewSheetHeightFraction = UP_PREVIEW_SHEET_HEIGHT_FRACTION,
                )
                val upDominates = upProgress >= commentProgress && upProgress > 0.001f
                val transform = resolvePortraitCommentPlayerTransform(
                    commentVisibilityProgress = expansion.progress,
                    containerWidthPx = portraitPageWidthPx,
                    containerHeightPx = portraitPageHeightPx,
                    currentVideoAspect = portraitPagerViewportAspect,
                    viewportVerticalOffsetPx = portraitViewportVerticalOffsetPx,
                    fillContainer = portraitPagerFillContainer,
                    commentSheetHeightFraction = expansion.sheetHeightFraction,
                    fitToAvailableBand = upDominates,
                )
                scaleX = transform.scale
                scaleY = transform.scale
                translationY = transform.translationYPx
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
        val danmakuVideoViewport = resolvePortraitPlayerViewportSize(
            containerWidth = portraitPageWidthPx,
            containerHeight = portraitPageHeightPx,
            currentVideoAspect = portraitPagerViewportAspect,
            fillContainer = portraitPagerFillContainer,
            aspectRatio = aspectRatio,
            videoWidth = exoPlayer.videoSize.width,
            videoHeight = exoPlayer.videoSize.height,
            liquidGlassEnabled = playerGlassEnabled,
        )
        val safeTopPx = with(density) { pageDanmakuTopInset.roundToPx() }
        val danmakuMinimumHeightPx = resolveDanmakuLayerLineHeightPx(
            fontSize = resolveDanmakuTextSizePx(
                context.resources.displayMetrics.density,
                portraitDanmakuSettings.fontScale,
                isFullscreen = true,
            ),
            lineHeightMultiplier = portraitDanmakuSettings.lineHeight,
        )
        // 延迟读取双指缩放/平移状态，避免捏合缩放与拖动每帧触发整页 VideoPageItem 重组。
        val upperDanmakuRegionProvider = remember(
            portraitPageWidthPx,
            portraitPageHeightPx,
            danmakuVideoViewport,
            exoPlayer.videoSize.width,
            exoPlayer.videoSize.height,
            portraitPagerFillContainer,
            portraitViewportVerticalOffsetPx,
            safeTopPx,
            danmakuMinimumHeightPx,
        ) {
            {
                resolvePortraitDanmakuUpperRegion(
                    containerWidthPx = portraitPageWidthPx,
                    containerHeightPx = portraitPageHeightPx,
                    videoViewportWidthPx = danmakuVideoViewport.width,
                    videoViewportHeightPx = danmakuVideoViewport.height,
                    videoWidth = exoPlayer.videoSize.width,
                    videoHeight = exoPlayer.videoSize.height,
                    fitVideoInsideViewport = !portraitPagerFillContainer,
                    viewportOffsetYPx = portraitViewportVerticalOffsetPx,
                    safeTopPx = safeTopPx,
                    minimumHeightPx = danmakuMinimumHeightPx,
                    videoScale = scale,
                    videoTranslationYPx = panY,
                )
            }
        }
        val upperRegionAvailable by remember(upperDanmakuRegionProvider) {
            derivedStateOf { upperDanmakuRegionProvider() != null }
        }
        val danmakuSurfaceMode = resolvePortraitDanmakuSurfaceMode(
            upperRegionAvailable = upperRegionAvailable,
            displayAreaMode = portraitDanmakuDisplayAreaMode
        )
        val viewportTransformModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = panX
                translationY = panY
            }


        // 留白与横屏共用动态环境光，仅在视频边缘外扩散，不再放大整帧模糊填充。
        if (portraitAmbient != null) {
            com.android.purebilibili.feature.video.ambient.PlayerAmbientGlow(
                presentation = portraitAmbient,
                fullscreen = true,
                modifier = mediaLayerModifier.zIndex(0f),
            )
        }

        // Wait for persisted surface settings while retaining format-aware HDR selection.
        val portraitFullscreenMotion =
            com.android.purebilibili.feature.video.screen.LocalPortraitInWindowFullscreenMotion.current
        val preferTexture = com.android.purebilibili.feature.video.ui.section.shouldUsePlayerPageTexture(
            hdr = surfaceHdrRequired,
            inWindowFullscreenHost = !enhancement.pipelineActive && portraitFullscreenMotion != null,
            glassSupported = portraitGlassSupported,
            existingTextureRequest = shouldUseTextureSurfaceForFlip(
                isFlippedHorizontal = portraitFlippedHorizontal && !surfaceHdrRequired,
                isFlippedVertical = portraitFlippedVertical && !surfaceHdrRequired,
                // 详情共用的播放器在竖屏全屏入场结束时继续使用导航选定的纹理面。
                navigationTransformEnabled = useTextureSurfaceForNavigation,
                requiresHdrSurfaceOutput = surfaceHdrRequired,
            ),
        )
        androidx.compose.runtime.SideEffect {
            if (isCurrentPage) {
                portraitFullscreenMotion?.surfaceTransformSupported =
                    preferTexture && !enhancement.pipelineActive
                val videoSize = exoPlayer.videoSize
                if (videoSize.width > 0 && videoSize.height > 0) {
                    portraitFullscreenMotion?.videoAspect = videoSize.width.toFloat() / videoSize.height.toFloat()
                }
            }
        }
        val portraitDanmakuVisible = danmakuEnabled && pipDanmakuVisible && !portraitCleanScreen
        val portraitHdrPresentation = com.android.purebilibili.feature.video.playback.policy.rememberVideoHdrPresentationEffect(
            requiresHdrSurface = surfaceHdrRequired,
            controlsVisible = { portraitOverlayControlsVisible || glassFeedbackVisible },
            shouldShowDanmakuLayer = portraitDanmakuVisible,
            active = isCurrentPage,
        )
        val portraitDanmakuBrightnessFactorState =
            com.android.purebilibili.feature.video.playback.policy.rememberHdrDanmakuBrightnessFactor(portraitHdrPresentation)
        val portraitDanmakuBrightnessFactor = portraitDanmakuBrightnessFactorState.value
        val portraitDanmakuPaused = !isCurrentPage || !portraitVisualWorkActive ||
            !portraitDanmakuVisible || !isPortraitPlaybackAllowed
        val portraitDanmakuTargetFrameRateHz = com.android.purebilibili.feature.video.danmaku
            .rememberPlayerDanmakuTargetFrameRateHz(
                danmakuRenderLoad = danmakuManager.danmakuRenderLoad,
                player = exoPlayer,
                isPlaying = isPlaying && !portraitDanmakuPaused,
                videoSurfaceView = playerViewRef?.videoSurfaceView,
            )
        val portraitAdaptiveLightBackground = com.android.purebilibili.feature.video.danmaku
            .rememberDanmakuAdaptiveLightBackground(
                enabled = portraitDanmakuVisible &&
                    !portraitDanmakuPaused &&
                    com.android.purebilibili.feature.video.danmaku.isDanmakuAutoContrastColor(portraitDanmakuSettings.textColor),
                videoSurfaceView = playerViewRef?.videoSurfaceView,
                displayAreaRatio = portraitDanmakuSettings.displayArea,
            )
        androidx.compose.runtime.SideEffect {
            danmakuManager.updateAdaptiveLightBackground(portraitAdaptiveLightBackground)
        }
        val useIndependentPortraitDanmakuSurface = com.android.purebilibili.feature.video.danmaku
            .shouldUseIndependentDanmakuSurface(
                useTextureVideoSurface = preferTexture,
                anime4kActive = enhancement.pipelineActive,
                isInPipMode = isInPipMode,
                fullscreenAmbientGlowEnabled = portraitAmbient?.layoutEnabled == true,
                exposesLetterboxOutsideVideo = !portraitPagerFillContainer ||
                    (aspectRatio != VideoAspectRatio.FILL && aspectRatio != VideoAspectRatio.STRETCH),
            ) && !isAudioOnly
        val portraitDanmakuSurfaceVisible = portraitDanmakuVisible && (
            !useIndependentPortraitDanmakuSurface ||
                (!anyOverlaySheetExpanding && !viewportZoomed)
            )
        val handlePlayerViewChanged = remember {
            { view: PlayerView? -> playerViewRef = view }
        }
        if (isCurrentPage && isPlayerSurfaceReady && !isAudioOnly) {
            PortraitVideoViewportContainer(
                currentVideoAspect = portraitPagerViewportAspect,
                modifier = mediaLayerModifier,
                fillContainer = portraitPagerFillContainer,
                aspectRatio = aspectRatio,
                videoWidth = displayedVideoSize.first,
                videoHeight = displayedVideoSize.second,
            ) {
                Box(
                    modifier = viewportTransformModifier
                ) {
                    sharedVideoSurface(
                        PortraitVideoSurfaceHostParams(
                            session = enhancement,
                            preferTexture = preferTexture,
                            resizeMode = portraitPagerResizeMode,
                            keepScreenOn = shouldKeepPortraitPagerItemAwake,
                            flippedHorizontal = portraitFlippedHorizontal && !surfaceHdrRequired,
                            flippedVertical = portraitFlippedVertical && !surfaceHdrRequired,
                            surfaceVisible = isPlayerReadyForThisVideo,
                            contentAspectRatio = portraitContentFrameAspect,
                            onPlayerViewChanged = handlePlayerViewChanged,
                        )
                    )

                    if (shouldComposePortraitDanmakuOverlay(
                            danmakuEnabled = portraitDanmakuVisible,
                            surfaceMode = danmakuSurfaceMode,
                            expectedMode = PortraitDanmakuSurfaceMode.VideoViewport,
                            isCurrentPage = isCurrentPage,
                            isPlayerReadyForThisVideo = isPlayerReadyForThisVideo,
                        )
                    ) {
                        PortraitDanmakuOverlay(
                            danmakuManager = danmakuManager,
                            renderingPaused = portraitDanmakuPaused,
                            useIndependentSurface = useIndependentPortraitDanmakuSurface,
                            surfaceVisible = portraitDanmakuSurfaceVisible,
                            targetFrameRateHz = portraitDanmakuTargetFrameRateHz,
                            brightnessFactor = portraitDanmakuBrightnessFactor,
                            // 沉浸时挖孔仍占顶部边缘：与 Page 表面共用同一安全 inset，
                            // 首行弹幕不得被屏幕边缘/挖孔裁切。
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = pageDanmakuTopInset)
                        )
                    }
                }
            }
        }

        if (
            shouldComposePortraitDanmakuOverlay(
                danmakuEnabled = portraitDanmakuVisible,
                surfaceMode = danmakuSurfaceMode,
                expectedMode = PortraitDanmakuSurfaceMode.Page,
                isCurrentPage = isCurrentPage,
                isPlayerReadyForThisVideo = isPlayerReadyForThisVideo,
            )
        ) {
            Box(modifier = mediaLayerModifier) {
                PortraitUpperRegionDanmakuHost(
                    regionProvider = upperDanmakuRegionProvider,
                    danmakuManager = danmakuManager,
                    renderingPaused = portraitDanmakuPaused,
                    useIndependentSurface = useIndependentPortraitDanmakuSurface,
                    surfaceVisible = portraitDanmakuSurfaceVisible,
                    targetFrameRateHz = portraitDanmakuTargetFrameRateHz,
                    brightnessFactor = portraitDanmakuBrightnessFactor,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }

        if (
            shouldComposePortraitDanmakuOverlay(
                danmakuEnabled = portraitDanmakuVisible,
                surfaceMode = danmakuSurfaceMode,
                expectedMode = PortraitDanmakuSurfaceMode.FullScreen,
                isCurrentPage = isCurrentPage,
                isPlayerReadyForThisVideo = isPlayerReadyForThisVideo,
            )
        ) {
            Box(modifier = mediaLayerModifier) {
                PortraitDanmakuOverlay(
                    danmakuManager = danmakuManager,
                    renderingPaused = portraitDanmakuPaused,
                    useIndependentSurface = useIndependentPortraitDanmakuSurface,
                    surfaceVisible = portraitDanmakuSurfaceVisible,
                    targetFrameRateHz = portraitDanmakuTargetFrameRateHz,
                    brightnessFactor = portraitDanmakuBrightnessFactor,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = pageDanmakuTopInset),
                )
            }
        }

        // 当前媒体首帧和输出面都就绪后才移除封面。
        val showCover = !isPlayerSurfaceReady || shouldShowPortraitCover(
            isLoading = isLoading,
            isCurrentPage = isCurrentPage,
            isPlayerReadyForThisVideo = isPlayerReadyForThisVideo,
            hasRenderedFirstFrame = hasRenderedFirstFrame,
            hasRenderedSurfaceFrame = enhancement.hasRenderedOutputFrame,
        )
        val portraitHandoffFrame = if (isCurrentPage && !isAudioOnly && !surfaceHdrRequired && !enhancement.pipelineActive) {
            com.android.purebilibili.feature.video.ui.section.LocalPortraitTransitionHandoff.current
                ?.matchingFrame(exoPlayer)
        } else {
            null
        }
        PortraitVideoCoverLayer(
            visible = isAudioOnly || showCover,
            animateReveal = preferTexture && !enhancement.pipelineActive && portraitVisualWorkActive &&
                isCurrentPage && !isInPipMode && !com.android.purebilibili.core.ui.LocalSystemReduceMotion.current,
            cover = cover,
            handoffFrame = portraitHandoffFrame,
            currentVideoAspect = currentVideoAspect,
            viewportAspect = portraitPagerViewportAspect,
            fillContainer = portraitPagerFillContainer,
            aspectRatio = aspectRatio,
            resizeMode = portraitPagerResizeMode,
            videoWidth = displayedVideoSize.first,
            videoHeight = displayedVideoSize.second,
            showBuffering = showCover && isLoading && isCurrentPage && !portraitOverlayVisible,
            player = exoPlayer,
            modifier = mediaLayerModifier,
        )

        } // media backdrop source

        PortraitZoomResetPill(
            visible = isCurrentPage && viewportZoomed && portraitOverlayVisible &&
                !portraitCleanScreen && !controlsOverlayOpen && !isInPipMode && !entryTransitionInProgress,
            scale = { scale },
            onReset = {
                portraitLockHaptic(HapticType.LIGHT)
                resetViewportTransform()
            },
            showScaleBadge = playerInteractionSettings.pinchZoomSnapAndBadgeEnabled,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        val portraitFeedbackBackdrop = portraitPageBackdrop?.takeIf {
                it.isReady && (!isPlayerReadyForThisVideo || portraitGlassReady ||
                    playerViewRef?.videoSurfaceView is android.view.TextureView)
            }?.backdrop
        // 滑动进度提示
        if (isSeekGesture && progressDuration > 0) {
            val gestureVideoshotData = currentSuccess?.videoshotData
            if (gestureVideoshotData != null && gestureVideoshotData.isValid) {
                val previewConfiguration = androidx.compose.ui.platform.LocalConfiguration.current
                val gesturePreviewSize = remember(
                    gestureVideoshotData.img_x_size,
                    gestureVideoshotData.img_y_size,
                    previewConfiguration.screenWidthDp,
                    previewConfiguration.screenHeightDp,
                    currentVideoAspect,
                ) {
                    com.android.purebilibili.feature.video.ui.components.resolveCompactSeekPreviewSize(
                        sourceWidthPx = gestureVideoshotData.img_x_size,
                        sourceHeightPx = gestureVideoshotData.img_y_size,
                        screenWidthDp = previewConfiguration.screenWidthDp,
                        // 使用真实视频宽比：横屏内容预览不再被强行裁成 9:16
                        videoAspectRatio = currentVideoAspect,
                        containerHeightDp = previewConfiguration.screenHeightDp,
                    )
                }
                val previewWidthPx = with(density) { gesturePreviewSize.widthDp.dp.toPx() }
                val previewProgress = (
                    seekTargetPosition / progressDuration.toFloat()
                ).coerceIn(0f, 1f)
                val previewOffsetX =
                    com.android.purebilibili.feature.video.ui.components.resolveSeekPreviewBubbleOffsetPx(
                        placement = com.android.purebilibili.feature.video.ui.components.SeekPreviewBubblePlacement.Anchored,
                        offsetX = portraitPageWidthPx * previewProgress,
                        containerWidth = portraitPageWidthPx.toFloat(),
                        bubbleWidthPx = previewWidthPx
                    )
                val previewBottomOffsetPx = with(density) {
                    (if (previewConfiguration.screenHeightDp < 320) 64.dp else 120.dp).roundToPx()
                }
                CompositionLocalProvider(
                    com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop provides portraitFeedbackBackdrop,
                ) {
                    com.android.purebilibili.feature.video.ui.components.CompactSeekPreview(
                        videoshotData = gestureVideoshotData,
                        targetPositionMs = seekTargetPosition,
                        durationMs = progressDuration,
                        videoAspectRatio = currentVideoAspect,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset {
                                androidx.compose.ui.unit.IntOffset(
                                    x = previewOffsetX,
                                    y = -previewBottomOffsetPx
                                )
                            }
                    )
                }
            } else {
                val targetTimeText = FormatUtils.formatDuration(seekTargetPosition)
                val totalTimeText = FormatUtils.formatDuration(progressDuration)
                val deltaMs = seekTargetPosition - seekStartPosition
                val deltaText = if (deltaMs >= 0) {
                    "+${FormatUtils.formatDuration(deltaMs)}"
                } else {
                    "-${FormatUtils.formatDuration(-deltaMs)}"
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .playerFeedbackSurface(
                            AppShapes.container(ContainerLevel.Card), Color.Black.copy(alpha = 0.7f),
                            source = portraitFeedbackBackdrop,
                        )
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PlayerFeedbackNumber(
                        value = seekTargetPosition / 1000L,
                        text = "$targetTimeText / $totalTimeText",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    PlayerFeedbackNumber(
                        value = deltaMs / 1000L,
                        text = deltaText,
                        color = com.android.purebilibili.core.ui.MediaContrastPalette.Foreground,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        val partResumeNotice = currentSuccess?.partResumeNotice
        if (partResumeNotice != null && partResumeNotice.bvid == bvid &&
            isCurrentPage && isPlayerReadyForThisVideo && isPlayerSurfaceReady &&
            hasRenderedFirstFrame && !isLoading &&
            !isInPipMode && !portraitScreenLocked
        ) {
            com.android.purebilibili.feature.video.ui.section.PartResumeNoticeChip(
                notice = partResumeNotice,
                onJump = viewModel::jumpToLastPlayedPart,
                onDismiss = viewModel::dismissPartResumeNotice,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = (pageDanmakuTopInset + 56.dp).coerceAtLeast(72.dp))
                    .zIndex(118f),
            )
        }

        // 竖屏单击暂停态中央播放图标提示
        PortraitPausedCenterIndicator(
            visible = isCurrentPage &&
                !isPlaying &&
                !exoPlayer.playWhenReady &&
                exoPlayer.playbackState != Player.STATE_BUFFERING &&
                !isLoading &&
                !isInPipMode &&
                !isSeekGesture &&
                !isLongPressing &&
                !seekFeedbackVisible &&
                !portraitCleanScreen,
            backdrop = portraitFeedbackBackdrop,
            modifier = Modifier.align(Alignment.Center),
        )

        // 双击左右区快进/后退视觉反馈
        LaunchedEffect(seekFeedbackGeneration) {
            if (seekFeedbackGeneration > 0L) {
                delay(800)
                seekFeedbackVisible = false
            }
        }
        AnimatedVisibility(
            visible = seekFeedbackVisible && isCurrentPage && !isSeekGesture,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(animationSpec = tween(120)),
            exit = fadeOut(animationSpec = tween(180))
        ) {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .playerFeedbackSurface(AppShapes.container(ContainerLevel.Floating), Color.Black.copy(alpha = 0.75f), source = portraitFeedbackBackdrop),
                contentAlignment = Alignment.Center
            ) {
                PlayerFeedbackNumber(
                    value = seekFeedbackText?.removeSuffix("s")?.toLongOrNull() ?: 0L,
                    text = seekFeedbackText.orEmpty(),
                    color = com.android.purebilibili.core.ui.MediaContrastPalette.Foreground,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        val portraitGestureMotionSpec = remember {
            com.android.purebilibili.feature.video.ui.section.resolveVideoGestureMotionSpec()
        }
        com.android.purebilibili.feature.video.ui.section.PlayerSpeedLockZones(
            visible = playerInteractionSettings.longPressSpeedLockEnabled &&
                isLongPressing &&
                !longPressSpeedLocked &&
                isCurrentPage &&
                !isInPipMode,
            longPressSpeedLockSensitivity = com.android.purebilibili.feature.video.ui.section
                .resolveLongPressSpeedLockSensitivityPolicy(isFullscreen = true),
            gestureMotionSpec = portraitGestureMotionSpec,
            modifier = Modifier.matchParentSize(),
        )

        PortraitLongPressSpeedFeedback(
            visible = longPressFeedbackVisible,
            longPressSpeedLocked = longPressSpeedLocked,
            effectiveLongPressSpeed = effectiveLongPressSpeed,
            longPressSpeedHintAlpha = longPressSpeedHintAlpha,
            longPressSpeedHintScale = longPressSpeedHintScale,
            longPressSpeedHintCloseEnabled = longPressSpeedHintCloseEnabled,
            playerGlassEnabled = playerGlassEnabled,
            slideMode = playerInteractionSettings.longPressSpeedSlideMode,
            isSlidingSpeed = longPressSlideSession.isSlidingSpeed,
            hintStyle = longPressSpeedHintStyle,
            longPressSpeedLockEnabled = playerInteractionSettings.longPressSpeedLockEnabled,
            isLongPressing = isLongPressing,
            pageDanmakuTopInset = pageDanmakuTopInset,
            backdrop = portraitFeedbackBackdrop,
            onDismiss = {
                if (longPressSpeedLocked) {
                    portraitLockHaptic(HapticType.MEDIUM)
                    unlockPortraitLongPressSpeed(showFeedbackToast = true)
                } else {
                    longPressSpeedHintDismissed = true
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )

    com.android.purebilibili.feature.video.ui.components.PlaybackHttp3Notice(
        enabled = isCurrentPage && isPlaying && isPortraitPlaybackAllowed && !isInPipMode &&
            !entryTransitionInProgress && !controlsOverlayOpen && !portraitCleanScreen,
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 88.dp),
    )

    val favoriteFolderMenuAnchor = com.android.purebilibili.feature.video.ui.components.rememberFavoriteFolderMenuAnchor()
    PortraitVideoEngagementUi(
        session = pageEngagementSession,
        favoriteFolderAnchor = favoriteFolderMenuAnchor,
        visible = isCurrentPage && !isInPipMode,
        onModalVisibilityChanged = { portraitEngagementModalVisible = it },
    )

    CompositionLocalProvider(
        com.android.purebilibili.feature.video.ui.components.LocalFavoriteFolderMenuAnchor provides favoriteFolderMenuAnchor,
        com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop provides
            portraitFeedbackBackdrop,
    ) {
    // 系统小窗不合成竖屏流装饰层：标题 / 互动 / 进度条 / 旋转等控件在小窗里无法操作，
    // 缩放后只会变成错误渲染，播放面本身仍在下方正常输出。
    // 设备接力入口保留在右上角操作栏，不在顶部居中叠加胶囊，避免重复及与挖孔屏冲突。
    if (!isInPipMode && !entryTransitionInProgress) {
        val portraitPlaybackRecovering by remember(
            bvid, snapshotCid, initialProgressPositionMs, exoPlayer, isCurrentPage,
            isPlaying, exoPlayer.playWhenReady, exoPlayer.playbackState,
        ) {
            derivedStateOf {
                isCurrentPage && shouldShowPlaybackRecoveryUiAfterSeek(
                    state = seekSession,
                    playWhenReady = exoPlayer.playWhenReady,
                    isPlaying = exoPlayer.isPlaying,
                    playbackState = exoPlayer.playbackState,
                )
            }
        }
        val diagnosticLoggingEnabled = portraitPlayerSettings.diagnosticLoggingEnabled
        val displayedCommentCount by remember(
            portraitCommentStateHandle, activeAid, bvid, portraitDetailInfo,
        ) {
            derivedStateOf {
                portraitCommentStateHandle.value.resolveReplyCount(
                    subject = CommentSubjectKey(activeAid),
                    detailCount = portraitDetailInfo?.takeIf { it.bvid == bvid }?.stat?.knownReplyCount,
                )
            }
        }
        val portraitSubtitleTracks = remember(hasMatchingPageState, currentSuccess?.subtitleTracks, portraitPagePlayerInfo) {
            if (hasMatchingPageState) currentSuccess?.subtitleTracks.orEmpty() else
                com.android.purebilibili.feature.video.subtitle.mapPlayerInfoSubtitleTracks(
                    portraitPagePlayerInfo?.subtitle?.subtitles.orEmpty()
                )
        }
        val portraitOverlaySubtitleState = com.android.purebilibili.feature.video.ui.overlay.rememberPlayerOverlaySubtitleState(
            controlState = portraitSubtitleControls,
            tracks = portraitSubtitleTracks,
            acquireNativeSubtitles = !hasMatchingPageState,
            nativeSubtitleTracksKnown = hasMatchingPageState || portraitPagePlayerInfo != null,
            nativeSubtitleAcquisitionActive = portraitSubtitleDataActive && portraitPagePlayerInfo != null,
        )
        val portraitOverlayPlaylistState = com.android.purebilibili.feature.video.ui.overlay.rememberPlayerOverlayPlaylistState(
            pages = portraitDetailInfo?.pages.orEmpty(),
            currentPageIndex = portraitDetailInfo?.pages?.indexOfFirst { it.cid == snapshotCid }
                ?.coerceAtLeast(0) ?: 0,
            relatedVideos = recommendationVideos,
            ugcSeason = portraitDetailInfo?.ugc_season,
            hasExternalPlaylist = portraitHasExternalPlaylist && portraitExternalPlaylist.isNotEmpty(),
            currentPlayMode = portraitPlayMode,
        )
        val portraitOverlayEngagementState = com.android.purebilibili.feature.video.ui.overlay.PlayerOverlayEngagementState(
            isLoggedIn = isLoggedIn,
            isVip = isVip,
            isFollowed = isFollowing,
            followStatusKnown = followStatusKnown,
            isLiked = pageEngagementState.isLiked,
            likeStatusKnown = pageEngagementState.likeStatusKnown,
            isCoined = pageEngagementState.coinCount > 0,
            isFavorited = pageEngagementState.isFavorited,
            isDisliked = pageEngagementState.isDisliked,
            commentCount = displayedCommentCount?.toLong(),
            engagementCountsKnown = portraitDetailInfo?.bvid == bvid,
            likeCount = pageEngagementState.likeCount.toLong(),
            favoriteCount = pageEngagementState.favoriteCount.toLong(),
            totalCoinCount = pageEngagementState.totalCoinCount.toLong(),
            shareCount = portraitDetailInfo?.stat?.share?.toLong() ?: 0L,
            coinCount = pageEngagementState.coinCount,
        )
        val portraitOverlayMediaMetaState = com.android.purebilibili.feature.video.ui.overlay.rememberPlayerOverlayMediaMetaState(
            currentCodec = portraitCodec,
            availableCodecIds = availableCodecIds,
            currentSecondCodec = portraitSecondCodec,
            currentAudioQuality = requestedAudioQuality,
            selectedAudioQuality = selectedAudioQuality,
            availableAudioQualities = availableAudioQualities,
            aiAudioInfo = aiAudioInfo,
            currentAudioLang = currentAudioLanguage,
            videoshotData = currentSuccess?.takeIf { hasMatchingPageState }?.videoshotData,
            viewPoints = if (hasMatchingPageState) portraitViewPoints else portraitPagePlayerInfo?.viewPoints.orEmpty(),
            pbpRidgeSamples = displayedPortraitRidgeSamples,
        )
        val portraitOverlayState = com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlayState(
                player = exoPlayer,
                title = title,
                playerDiagnosticLoggingEnabled = diagnosticLoggingEnabled && isCurrentPage &&
                    isPlayerReadyForThisVideo && isPortraitPlaybackAllowed &&
                    playerLifecycleState.isAtLeast(Lifecycle.State.RESUMED) &&
                    !isInPipMode && !entryTransitionInProgress,
                debugInfo = com.android.purebilibili.feature.video.ui.overlay.PlaybackDebugInfo(
                    firstFrame = if (hasRenderedFirstFrame) "rendered" else "",
                ),
                isVisible = portraitOverlayControlsVisible,
                isFullscreen = true,
                playerViewportSize = androidx.compose.ui.unit.IntSize(portraitPageWidthPx, portraitPageHeightPx),
                currentQualityLabel = qualityLabel,
                qualityOptions = rememberPlayerQualityOptions(
                    remember(availableQualityIds) { resolvePortraitQualityMenuLabels(availableQualityIds) },
                    availableQualityIds, switchableQualityIds,
                ),
                subtitleState = portraitOverlaySubtitleState,
                playlistState = portraitOverlayPlaylistState,
                engagementState = portraitOverlayEngagementState,
                mediaMetaState = portraitOverlayMediaMetaState,
                bvid = bvid,
                cid = snapshotCid,
                currentAid = activeAid,
                videoOwnerName = authorName,
                videoOwnerFace = authorFace,
                videoOwnerMid = authorMid,
                videoTitle = title,
                videoDuration = progressDuration,
                coverUrl = cover,
                currentQuality = selectedQualityId,
                currentVideoUrl = videoUrl,
                currentAudioUrl = audioUrl,
                isScreenLocked = portraitScreenLocked,
                isFlippedHorizontal = portraitFlippedHorizontal && !surfaceHdrRequired,
                isFlippedVertical = portraitFlippedVertical && !surfaceHdrRequired,
                isAudioOnly = isAudioOnly,
                currentAspectRatio = aspectRatio,
                isVerticalVideo = currentVideoAspect < 1f,
                isSeekScrubbing = seekSliderMoving,
                progressSource = portraitProgress,
                progressSamplingActive = isCurrentPage && isPortraitPlaybackAllowed,
                highFrequencyProgressActive = false,
                hasPendingSeekResume = portraitPlaybackRecovering,
                // This route owns the cover/gestures; shared chrome owns playback and recovery feedback.
                isBuffering = false,
                hasRenderedFirstFrame = hasRenderedFirstFrame,
                suppressTransientOverlaysForTransition = true,
                danmakuEnabled = danmakuEnabled,
                danmakuSettingsScope = portraitDanmakuScope,
                danmakuOpacity = portraitDanmakuSettings.opacity,
                danmakuFontScale = portraitDanmakuSettings.fontScale,
                danmakuFontWeight = portraitDanmakuSettings.fontWeight,
                danmakuSpeed = portraitDanmakuSettings.speed,
                danmakuDisplayArea = portraitDanmakuSettings.displayArea,
                danmakuStrokeWidth = portraitDanmakuSettings.strokeWidth,
                danmakuTextColor = portraitDanmakuSettings.textColor,
                danmakuLineHeight = portraitDanmakuSettings.lineHeight,
                danmakuScrollDurationSeconds = portraitDanmakuSettings.scrollDurationSeconds,
                danmakuStaticDurationSeconds = portraitDanmakuSettings.staticDurationSeconds,
                danmakuScrollFixedVelocity = portraitDanmakuSettings.scrollFixedVelocity,
                danmakuStaticToScroll = portraitDanmakuSettings.staticDanmakuToScroll,
                danmakuMassiveMode = portraitDanmakuSettings.massiveMode,
                danmakuMergeDuplicates = portraitDanmakuSettings.mergeDuplicates,
                danmakuDuplicateMergeWindowMs = portraitDanmakuSettings.duplicateMergeWindowMs,
                danmakuDuplicateMergeCountThreshold = portraitDanmakuSettings.duplicateMergeCountThreshold,
                danmakuAllowScroll = portraitDanmakuSettings.allowScroll,
                danmakuAllowTop = portraitDanmakuSettings.allowTop,
                danmakuAllowBottom = portraitDanmakuSettings.allowBottom,
                danmakuAllowColorful = portraitDanmakuSettings.allowColorful,
                danmakuAllowSpecial = portraitDanmakuSettings.allowSpecial,
                danmakuWeightFilterLevel = portraitDanmakuSettings.weightFilterLevel,
                danmakuHideInteractiveCommands = portraitDanmakuSettings.hideInteractiveCommands,
                danmakuBlockRulesRaw = portraitDanmakuSettings.blockRulesRaw,
                danmakuFullscreenPanelWidthMode = portraitDanmakuSettings.fullscreenPanelWidthMode,
                portraitDanmakuDisplayAreaMode = portraitDanmakuSettings.portraitDisplayAreaMode,
                danmakuSmartOcclusion = portraitDanmakuSettings.smartOcclusion,
                onlineCount = currentSuccess?.takeIf { hasMatchingPageState }?.onlineCount
                    ?.takeIf { it.isNotBlank() }
                    ?: portraitPagePlayerInfo?.onlineCount?.let { stringResource(R.string.w10v_watching_now_fmt, it) }.orEmpty(),
                danmakuComposerVisible = portraitComposerVisible,
                isSendingDanmakuComposer = portraitComposerSending,
                danmakuComposerInitialText = portraitComposerText,
                danmakuComposerInitialAttentionCommand = portraitComposerAttention,
                danmakuComposerInitialColor = portraitComposerColor,
                danmakuComposerInitialMode = portraitComposerMode,
                danmakuComposerInitialFontSize = portraitComposerFontSize,
                anime4kAvailable = enhancement.available,
                anime4kEnabled = enhancement.enabled,
                anime4kBypassReason = enhancement.bypassReason,
                videoEnhancementAlgorithm = enhancement.config.algorithm,
                anime4kPreset = enhancement.config.preset,
                fsrSharpness = enhancement.config.fsrSharpness,
                portraitSingleTapAction = playerInteractionSettings.portraitSingleTapAction,
            )
        val portraitOverlayActions = com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlayActions(
                onToggleVisible = null,
                onEnterCleanScreen = {
                    onPortraitCleanScreenChange(true)
                    showPortraitFeedback(context.getString(R.string.w10v_clean_screen_toast))
                },
                onTogglePortraitSingleTapAction = {
                    val nextAction = if (
                        playerInteractionSettings.portraitSingleTapAction ==
                        com.android.purebilibili.core.store.PortraitSingleTapAction.TOGGLE_CONTROLS
                    ) {
                        com.android.purebilibili.core.store.PortraitSingleTapAction.TOGGLE_PLAY_PAUSE
                    } else {
                        com.android.purebilibili.core.store.PortraitSingleTapAction.TOGGLE_CONTROLS
                    }
                    scope.launch {
                        SettingsManager.setPortraitSingleTapAction(context, nextAction)
                        showPortraitFeedback(
                            context.getString(R.string.w9v_portrait_single_tap_switched_fmt, nextAction.label),
                        )
                    }
                },
                onOpenVideoDetails = { showDetailSheet = true },
                onOpenAuthorPreview = portraitDetailInfo?.takeIf { it.owner.mid > 0L }?.let {
                    { showUpPreview = true }
                },
                onOpenLiveRoom = onOpenBilibiliLink,
                onQualitySelected = { index -> availableQualityIds.getOrNull(index)?.let(onQualitySelected) },
                onQualityChange = onQualitySelected,
                onAudioQualityChange = onAudioQualitySelected,
                onPlaybackSpeedChange = { speed ->
                    if (longPressSpeedLocked) {
                        longPressSpeedLocked = false
                        isLongPressing = false
                        showLongPressSpeedFeedback = false
                        longPressSlideSession.onLongPressEnd()
                    }
                    onPlaybackSpeedSelected(speed)
                },
                onAspectRatioChange = onAspectRatioChange,
                onCodecChange = onCodecSelected,
                onSecondCodecChange = onSecondCodecSelected,
                onAudioLangChange = onAudioLanguageSelected,
                onFloatingPanelVisibilityChange = { portraitPlayerMenuVisible = it },
                onDislike = {
                    if (canHandlePortraitInteraction) {
                        pageEngagementSession.toggleDislike()
                    }
                },
                onNotInterested = {
                    val creatorMid = portraitDetailInfo?.owner?.mid?.takeIf { it > 0L } ?: authorMid
                    val creatorName = portraitDetailInfo?.owner?.name?.takeIf { it.isNotBlank() } ?: authorName
                    showPortraitFeedback(context.getString(R.string.w11_marked_not_interested))
                    onNotInterested(bvid, title, creatorMid, creatorName)
                },
                onPipClick = {
                    val hostActivity = context.findActivity()
                    if (android.os.Build.VERSION.SDK_INT >= 26 && hostActivity != null &&
                        hostActivity.packageManager.hasSystemFeature(
                            android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE
                        )
                    ) {
                        try {
                            val params = android.app.PictureInPictureParams.Builder()
                                .setAspectRatio(com.android.purebilibili.core.util.resolveSafeAndroidPipRational(
                                    exoPlayer.videoSize.width, exoPlayer.videoSize.height
                                )).build()
                            if (!hostActivity.enterPictureInPictureMode(params)) {
                                showPortraitFeedback(context.getString(R.string.w10v_pip_perm_err))
                            }
                        } catch (_: IllegalStateException) {
                            showPortraitFeedback(context.getString(R.string.w10v_pip_temp_unavail))
                        } catch (_: IllegalArgumentException) {
                            showPortraitFeedback(context.getString(R.string.w10v_pip_params_unsupported))
                        }
                    } else {
                        showPortraitFeedback(context.getString(R.string.w10v_pip_unsupported))
                    }
                },
                onLockToggle = {
                    portraitLockHaptic(com.android.purebilibili.core.util.HapticType.LIGHT)
                    onTogglePortraitLock()
                },
                onFlipHorizontal = {
                    if (surfaceHdrRequired) {
                        showPortraitFeedback(context.getString(R.string.w10v_hdr_flip_unsupported))
                    } else portraitFlippedHorizontal = !portraitFlippedHorizontal
                },
                onFlipVertical = {
                    if (surfaceHdrRequired) {
                        showPortraitFeedback(context.getString(R.string.w10v_hdr_flip_unsupported))
                    } else portraitFlippedVertical = !portraitFlippedVertical
                },
                onAudioOnlyToggle = onAudioOnlyToggle,
                onCaptureScreenshot = {
                    val playerView = playerViewRef
                    if (playerView == null) {
                        showPortraitFeedback(context.getString(R.string.w10v_screenshot_player_not_ready))
                    } else {
                        capturePortraitScreenshot(
                            playerView,
                            exoPlayer.videoSize.width,
                            exoPlayer.videoSize.height,
                            title,
                        )
                    }
                },
                onReloadVideo = onReloadPlayback,
                onAnime4kToggle = enhancement::setEnabled,
                onVideoEnhancementAlgorithmChange = enhancement::setAlgorithm,
                onAnime4kPresetChange = enhancement::setPreset,
                onFsrSharpnessChange = enhancement::setFsrSharpness,
                menuActions = menuActions.copy(
                    onWatchLater = null,
                    onShowNotes = menuActions.onShowNotes.takeIf { hasMatchingPageState },
                    onDownloadVideo = menuActions.onDownloadVideo.takeIf { hasMatchingPageState },
                    onReplacePlaybackSources = null,
                ),
                onTripleAction = {
                    if (canHandlePortraitInteraction) pageEngagementSession.tripleAction()
                },
                onQuickFavorite = {
                    if (canHandlePortraitInteraction) pageEngagementSession.openFavoriteFolders()
                },
                onSaveCover = {
                    scope.launch {
                        val saved = com.android.purebilibili.feature.download.DownloadManager
                            .saveImageToGallery(context, cover, title)
                        showPortraitFeedback(context.getString(if (saved) R.string.w10v_cover_saved else R.string.w10v_save_failed))
                    }
                },
                onDownloadAudio = {
                    if (audioUrl.isBlank()) {
                        showPortraitFeedback(context.getString(R.string.w10v_audio_url_missing))
                    } else {
                        viewModel.enqueueAudioDownload(
                            com.android.purebilibili.feature.download.DownloadTask(
                                bvid = bvid,
                                cid = snapshotCid,
                                title = title,
                                cover = cover,
                                ownerName = authorName,
                                ownerFace = authorFace,
                                duration = (progressDuration / 1000L).toInt(),
                                quality = 0,
                                qualityDesc = context.getString(R.string.w10v_audio),
                                videoUrl = "",
                                audioUrl = audioUrl,
                                audioBackupUrls = currentSuccess?.takeIf { hasMatchingPageState }
                                    ?.cachedDashAudios.orEmpty().downloadAudioBackupUrls(audioUrl),
                                isAudioOnly = true,
                                isVerticalVideo = currentVideoAspect < 1f,
                            )
                        )
                    }
                },
                onDanmakuOpacityChange = { SettingsManager.saveDanmakuOpacity(context, it, portraitDanmakuScope) },
                onDanmakuFontScaleChange = { scope.launch { SettingsManager.setDanmakuFontScale(context, it, portraitDanmakuScope) } },
                onDanmakuFontWeightChange = { scope.launch { SettingsManager.setDanmakuFontWeight(context, it, portraitDanmakuScope) } },
                onDanmakuSpeedChange = { scope.launch { SettingsManager.setDanmakuSpeed(context, it, portraitDanmakuScope) } },
                onDanmakuDisplayAreaChange = { scope.launch { SettingsManager.setDanmakuArea(context, it, portraitDanmakuScope) } },
                onDanmakuStrokeWidthChange = { scope.launch { SettingsManager.setDanmakuStrokeWidth(context, it, portraitDanmakuScope) } },
                onDanmakuTextColorChange = { scope.launch { SettingsManager.setDanmakuTextColor(context, it, portraitDanmakuScope) } },
                onDanmakuLineHeightChange = { scope.launch { SettingsManager.setDanmakuLineHeight(context, it, portraitDanmakuScope) } },
                onDanmakuScrollDurationSecondsChange = {
                    scope.launch { SettingsManager.setDanmakuScrollDurationSeconds(context, it, portraitDanmakuScope) }
                },
                onDanmakuStaticDurationSecondsChange = {
                    scope.launch { SettingsManager.setDanmakuStaticDurationSeconds(context, it, portraitDanmakuScope) }
                },
                onDanmakuScrollFixedVelocityChange = {
                    scope.launch { SettingsManager.setDanmakuScrollFixedVelocity(context, it, portraitDanmakuScope) }
                },
                onDanmakuStaticToScrollChange = { scope.launch { SettingsManager.setDanmakuStaticToScroll(context, it, portraitDanmakuScope) } },
                onDanmakuMassiveModeChange = { scope.launch { SettingsManager.setDanmakuMassiveMode(context, it, portraitDanmakuScope) } },
                onDanmakuMergeDuplicatesChange = { scope.launch { SettingsManager.setDanmakuMergeDuplicates(context, it, portraitDanmakuScope) } },
                onDanmakuDuplicateMergeWindowMsChange = {
                    scope.launch { SettingsManager.setDanmakuDuplicateMergeWindowMs(context, it, portraitDanmakuScope) }
                },
                onDanmakuDuplicateMergeCountThresholdChange = {
                    scope.launch { SettingsManager.setDanmakuDuplicateMergeCountThreshold(context, it, portraitDanmakuScope) }
                },
                onDanmakuAllowScrollChange = { scope.launch { SettingsManager.setDanmakuAllowScroll(context, it, portraitDanmakuScope) } },
                onDanmakuAllowTopChange = { scope.launch { SettingsManager.setDanmakuAllowTop(context, it, portraitDanmakuScope) } },
                onDanmakuAllowBottomChange = { scope.launch { SettingsManager.setDanmakuAllowBottom(context, it, portraitDanmakuScope) } },
                onDanmakuAllowColorfulChange = { scope.launch { SettingsManager.setDanmakuAllowColorful(context, it, portraitDanmakuScope) } },
                onDanmakuAllowSpecialChange = { scope.launch { SettingsManager.setDanmakuAllowSpecial(context, it, portraitDanmakuScope) } },
                onDanmakuWeightFilterLevelChange = {
                    danmakuManager.weightFilterLevel = it
                    scope.launch { SettingsManager.setDanmakuWeightFilterLevel(context, it) }
                },
                onDanmakuHideInteractiveCommandsChange = {
                    scope.launch { SettingsManager.setDanmakuHideInteractiveCommands(context, it) }
                },
                onDanmakuBlockRulesRawChange = { scope.launch { SettingsManager.setDanmakuBlockRulesRaw(context, it, portraitDanmakuScope) } },
                onDanmakuSmartOcclusionChange = { scope.launch { SettingsManager.setDanmakuSmartOcclusion(context, it) } },
                onDanmakuFullscreenPanelWidthModeChange = {
                    scope.launch { SettingsManager.setDanmakuFullscreenPanelWidthMode(context, it) }
                },
                onPortraitDanmakuDisplayAreaModeChange = {
                    scope.launch { SettingsManager.setPortraitDanmakuDisplayAreaMode(context, it) }
                },
                onBack = {
                    onExitSnapshot(bvid, exoPlayer.currentPosition, snapshotCid, cover)
                    onBack()
                },
                onHomeClick = {
                    onExitSnapshot(bvid, exoPlayer.currentPosition, snapshotCid, cover)
                    onHomeClick()
                },
                onToggleFullscreen = {
                    onExitSnapshot(bvid, exoPlayer.currentPosition, snapshotCid, cover)
                    onExitFullscreen()
                },
                onPortraitFullscreen = {
                    onExitSnapshot(bvid, exoPlayer.currentPosition, snapshotCid, cover)
                    onExitFullscreen()
                },
                onLandscapeCommentClick = { showCommentSheet = true },
                onDanmakuToggle = toggleDanmaku,
                onDanmakuInputClick = {
                    when {
                        !isLoggedIn -> showPortraitFeedback(context.getString(R.string.w10v_please_login))
                        com.android.purebilibili.data.repository.DanmakuRepository.isDanmakuServerDisabled(snapshotCid) ->
                            showPortraitFeedback(context.getString(R.string.w10v_up_disabled_danmaku))
                        isCurrentPage && snapshotCid > 0L -> portraitComposerVisible = true
                        else -> showPortraitFeedback(context.getString(R.string.w10v_video_not_loaded))
                    }
                },
                onDismissDanmakuComposer = { portraitComposerVisible = false },
                onDanmakuComposerDraftChange = { text, attention ->
                    portraitComposerText = text
                    portraitComposerAttention = attention
                },
                onDanmakuComposerSelectionChange = { color, mode, fontSize ->
                    portraitComposerColor = color
                    portraitComposerMode = mode
                    portraitComposerFontSize = fontSize
                },
                onSendDanmakuComposer = { message, color, mode, fontSize, attention ->
                    if (!portraitComposerSending && isCurrentPage && snapshotCid > 0L) {
                        val sendAccount = TokenManager.accountIdentity.value
                        val requestCid = snapshotCid
                        val requestAid = activeAid
                        val positionMs = exoPlayer.currentPosition
                        val requestMediaId = exoPlayer.currentMediaItem?.mediaId
                        portraitComposerSending = true
                        scope.launch {
                            try {
                                val gradual = color == com.android.purebilibili.feature.video.ui.components.DANMAKU_SEND_VIP_GRADUAL_COLOR
                                val actualColor = if (gradual) 16777215 else color
                                val result = if (attention) {
                                    com.android.purebilibili.data.repository.DanmakuRepository.sendAttentionCommandDanmaku(
                                        aid = requestAid, cid = requestCid, progress = positionMs,
                                    ).map { Unit }
                                } else {
                                    com.android.purebilibili.data.repository.DanmakuRepository.sendDanmaku(
                                        aid = requestAid,
                                        cid = requestCid,
                                        message = message,
                                        progress = positionMs,
                                        color = actualColor,
                                        fontSize = fontSize,
                                        mode = mode,
                                        colorful = gradual,
                                    ).map { Unit }
                                }
                                if (sendAccount != TokenManager.accountIdentity.value ||
                                    currentComposerCid != requestCid ||
                                    exoPlayer.currentMediaItem?.mediaId != requestMediaId
                                ) return@launch
                                result.onSuccess {
                                    portraitComposerText = ""
                                    portraitComposerAttention = false
                                    portraitComposerVisible = false
                                    if (!attention) {
                                        danmakuManager.addLocalDanmaku(
                                            text = message, color = actualColor, mode = mode,
                                            fontSize = fontSize, isVipGradualColor = gradual,
                                        )
                                    }
                                    showPortraitFeedback(context.getString(R.string.w10v_send_success))
                                }.onFailure { error ->
                                    showPortraitFeedback(error.toUserFriendlyMessage(context.getString(R.string.w10v_send_failed)))
                                }
                            } finally {
                                portraitComposerSending = false
                            }
                        }
                    }
                },
                subtitleControlCallbacks = portraitSubtitleCallbacks,
                onSeekStart = { danmakuManager.prepareForSeekScrub() },
                onSeekDragStart = { position ->
                    seekSession = startPlaybackSeekInteraction(
                        state = seekSession,
                        player = exoPlayer,
                        positionMs = position,
                    )
                },
                onSeekDragUpdate = { position ->
                    seekSession = updatePlaybackSeekInteraction(seekSession, position)
                },
                onSeekDragCancel = {
                    seekSession = cancelPlaybackSeekInteraction(seekSession)
                    danmakuManager.cancelSeekScrub()
                },
                onSeekTo = { requestedPosition ->
                    if (isCurrentPage) {
                        val targetPosition = resolvePortraitCommittedSeekPosition(
                            requestedPositionMs = requestedPosition,
                            durationMs = progressDuration.takeIf { it > 0L }
                                ?: exoPlayer.duration.coerceAtLeast(0L),
                        )
                        val commitResult = finishPlaybackSeekInteraction(
                            updatePlaybackSeekInteraction(seekSession, targetPosition)
                        )
                        seekSession = commitResult.state
                        progressState = progressState.copy(current = commitResult.committedPositionMs)
                        seekPlayerFromUserAction(
                            player = exoPlayer,
                            positionMs = commitResult.committedPositionMs,
                            shouldResumePlaybackOverride = commitResult.shouldResumePlayback,
                        )
                        danmakuManager.seekTo(commitResult.committedPositionMs)
                    }
                },
                progressDisplayOverridePositionProvider = {
                    if (seekSliderMoving) seekSession.sliderPositionMs else progressState.current
                },
                onPlayModeClick = { PlaylistManager.togglePlayMode() },
                onExternalPlaylistClick = { showPortraitExternalPlaylist = true },
                onPageSelect = { index ->
                    portraitDetailInfo?.pages?.getOrNull(index)?.let { page ->
                        onRequestCollectionItem(bvid, page.cid, portraitDetailInfo.ugc_season)
                    }
                },
                onDrawerVideoClick = { targetBvid, options ->
                    val targetCid = options?.getLong(
                        com.android.purebilibili.feature.video.screen.VIDEO_NAV_TARGET_CID_KEY
                    ) ?: 0L
                    onRequestCollectionItem(targetBvid, targetCid, portraitDetailInfo?.ugc_season)
                },
                onToggleFollow = {
                    if (canHandlePortraitInteraction) pageEngagementSession.toggleFollow()
                },
                onToggleLike = {
                    if (canHandlePortraitInteraction) {
                        pageEngagementSession.toggleLike()
                    }
                },
                onCoin = { if (canHandlePortraitInteraction) pageEngagementSession.openCoinDialog() },
                onToggleFavorite = {
                    if (canHandlePortraitInteraction) {
                        when (resolvePortraitFavoriteAction(false, favoriteQuickSaveDefaultFolder)) {
                            PortraitFavoriteAction.ToggleFavorite -> {
                                pageEngagementSession.quickSaveFavorite { _, accountSession ->
                                    scope.launch {
                                        if (!canShowFavoriteFeedback()) return@launch
                                        favoriteSnackbarHostState.currentSnackbarData?.dismiss()
                                        val result = favoriteSnackbarHostState.showSnackbar(
                                            message = context.getString(R.string.w10v_favorited_default_folder),
                                            actionLabel = context.getString(R.string.w10v_change),
                                            duration = androidx.compose.material3.SnackbarDuration.Short,
                                        )
                                        if (result == androidx.compose.material3.SnackbarResult.ActionPerformed &&
                                            canShowFavoriteFeedback() &&
                                            com.android.purebilibili.feature.video.viewmodel.matchesVideoEngagementAccount(accountSession)
                                        ) {
                                            pageEngagementSession.openFavoriteFolders()
                                        }
                                    }
                                }
                            }
                            PortraitFavoriteAction.OpenFavoriteFolders -> pageEngagementSession.openFavoriteFolders()
                        }
                    }
                },
                shareMenuSource = portraitShareMenuSource,
                onShare = {
                    val info = currentSuccess?.info
                    pendingPortraitShare = com.android.purebilibili.feature.video.share.buildVideoSharePayload(
                        title = title, bvid = bvid, coverUrl = info?.pic.orEmpty(),
                        upName = info?.owner?.name.orEmpty(), authorId = info?.owner?.mid ?: 0L,
                        page = info?.pages?.indexOfFirst { it.cid == currentPlayingCid }?.coerceAtLeast(0)?.plus(1) ?: 1,
                        positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                    )
                },
            )
        // 竖屏与横屏共用功能组件，玻璃材质在控制栏内部适配。
        if (isCurrentPage && !portraitCleanScreen) {
            val portraitOverlayMotion =
                com.android.purebilibili.feature.video.screen.LocalPortraitInWindowFullscreenMotion.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = portraitOverlayMotion?.enterChromeAlpha() ?: 1f
                    },
            ) {
                com.android.purebilibili.feature.video.ui.overlay.VideoPlayerOverlay(
                    state = portraitOverlayState,
                    actions = portraitOverlayActions,
                )
            }
            PortraitPlaybackWarnings(
                exoPlayer, bvid, snapshotCid, selectedQualityId, portraitOverlayState.qualityOptions,
                portraitScreenLocked, playerGlassEnabled, seekSliderMoving, onQualitySelected, onReloadPlayback,
            )
        }
    }

    }

        if (showPortraitExternalPlaylist && isCurrentPage && !isInPipMode) {
            com.android.purebilibili.feature.video.ui.components.PlayerSelectionPopup(
                title = stringResource(R.string.w10v_playlist),
                onDismissRequest = { showPortraitExternalPlaylist = false },
                maxHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.6f).dp,
                minWidth = 220.dp,
                maxWidth = 360.dp,
            ) {
                portraitExternalPlaylist.forEach { entry ->
                    com.android.purebilibili.feature.video.ui.components.PlayerSelectionItem(
                        text = entry.title,
                        selected = entry.bvid == bvid && (entry.cid == snapshotCid || entry.cid <= 0L),
                        onClick = {
                            showPortraitExternalPlaylist = false
                            onRequestCollectionItem(entry.bvid, entry.cid, null)
                        },
                    )
                }
            }
        }

        val pageCidForSubtitle = snapshotCid.takeIf { it > 0L }
            ?: portraitDetailInfo?.cid
            ?: 0L
        // 与播放器字幕叠层保持同一条策略：小窗里不合成字幕（shouldKeepSubtitleOverlayMounted）。
        if (!isInPipMode) {
        PortraitSubtitleHost(
            success = currentSuccess,
            player = exoPlayer,
            pageBvid = bvid,
            pageCid = pageCidForSubtitle,
            isCurrentPage = isCurrentPage,
            controlsVisible = resolvePortraitOverlayControlsVisible(
                portraitOverlayVisible = portraitOverlayVisible,
                showDetailSheet = showDetailSheet || detailSheetTransitionActive,
                otherSheetVisible = showCommentSheet || subReplyState.visible || showUpPreview ||
                    anyOverlaySheetExpanding,
            ),
            commentExpansionProgress = if (commentSheetSubtitleCompact) 1f else 0f,
            subtitleAutoPreference = subtitleAutoPreference,
            isMuted = exoPlayer.volume <= 0f,
            onSubtitleTrackSelected = { trackKey ->
                viewModel.selectSubtitleTrack(trackKey)
            },
            onControlsChange = { controls, callbacks ->
                portraitSubtitleControls = controls
                portraitSubtitleCallbacks = callbacks
            },
        )
        }
        } // inner portrait stage Box


        val portraitReplyShareContext = remember(
            bvid,
            currentSuccess?.info?.title,
            currentSuccess?.info?.pic,
            currentSuccess?.info?.pages,
            currentPlayingCid,
            title,
            cover,
        ) {
            com.android.purebilibili.feature.share.videoReplyShareContext(
                bvid = bvid,
                title = currentSuccess?.info?.title?.ifBlank { null } ?: title,
                cover = currentSuccess?.info?.pic?.ifBlank { null } ?: cover,
                page = currentSuccess?.info?.pages?.indexOfFirst { it.cid == currentPlayingCid }
                    ?.coerceAtLeast(0)?.plus(1) ?: 1,
            )
        }
        CompositionLocalProvider(
            com.android.purebilibili.feature.share.LocalReplyShareContext provides portraitReplyShareContext,
        ) {
            PortraitCommentSheet(
                visible = showCommentSheet,
                active = isCurrentPage,
                onDismiss = {
                    showCommentSheet = false
                },
                onVisibilityProgressChange = { progress ->
                    commentSheetVisibilityProgressState.floatValue = progress
                },
                commentViewModel = commentViewModel,
                aid = activeAid,
                upMid = authorMid,
                expectedReplyCount = if (isCurrentModelVideo && currentSuccess != null) currentSuccess.info.stat.knownReplyCount else stat.knownReplyCount,
                emoteMap = currentSuccess?.emoteMap ?: emptyMap(),
                maxTimestampMs = currentSuccess?.videoDurationMs?.takeIf { it > 0L }
                    ?: progressDuration.takeIf { it > 0L },
                onRootCommentClick = { viewModel.openRootCommentComposer() },
                onReplyClick = { reply ->
                    viewModel.setReplyingTo(reply)
                    viewModel.showCommentInputDialog()
                },
                onUserClick = onUserClick,
                onOpenBilibiliLink = onOpenBilibiliLink,
                preferEndSideSheet = useSideCommentPane,
                bpxVideoContextProvider = { portraitComposerContext(viewModel) },
            )
        }

        if (isCurrentPage) {
            PortraitCommentComposer(
                viewModel, commentViewModel, activeAid, portraitCommentStateHandle, exoPlayer,
            )
        }
        
        PortraitDetailSheet(
            visible = isCurrentPage && showDetailSheet,
            modifier = Modifier.fillMaxSize(),
            onActiveChange = { detailSheetTransitionActive = it },
            onDismiss = {
                showDetailSheet = false
            },
            info = portraitDetailInfo,
            tags = currentSuccess?.takeIf { it.info.bvid == portraitDetailInfo?.bvid }?.videoTags.orEmpty(),
            currentCid = currentPlayingCid.takeIf { isCurrentPage } ?: portraitDetailInfo?.cid ?: 0L,
            recommendationTitle = detailVideoList.title,
            recommendations = detailVideoList.videos,
            onRecommendationClick = { targetBvid ->
                showDetailSheet = false
                onRequestVideoChange(targetBvid)
            },
            onCollectionItemClick = { targetBvid, targetCid ->
                showDetailSheet = false
                onRequestCollectionItem(
                    targetBvid,
                    targetCid,
                    portraitDetailInfo?.ugc_season,
                )
            },
            onAuthorClick = { mid ->
                showDetailSheet = false
                onExitSnapshot(bvid, exoPlayer.currentPosition, snapshotCid, cover)
                onUserClick(mid)
            },
            onOpenLiveRoom = onOpenBilibiliLink,
            danmakuEnabled = danmakuEnabled,
            onDanmakuToggle = toggleDanmaku
        )

        portraitDetailInfo?.takeIf { it.owner.mid > 0L }?.let { info ->
            val ownerStats = currentSuccess?.takeIf { it.info.owner.mid == info.owner.mid }
            UpPreviewSheet(
                visible = isCurrentPage && showUpPreview,
                owner = info.owner,
                isFollowing = isFollowing,
                followStatusKnown = followStatusKnown,
                followerCount = ownerStats?.ownerFollowerCount,
                videoCount = ownerStats?.ownerVideoCount,
                seedVideos = upPreviewSeedVideos,
                onDismiss = {
                    showUpPreview = false
                },
                onFollowClick = {
                    if (canHandlePortraitInteraction) pageEngagementSession.toggleFollow()
                },
                onEnterSpace = { mid ->
                    showUpPreview = false
                    onUpPreviewActiveChange(false)
                    onExitSnapshot(bvid, exoPlayer.currentPosition, snapshotCid, cover)
                    onUserClick(mid)
                },
                onVideoClick = { targetBvid, _ ->
                    showUpPreview = false
                    onUpPreviewActiveChange(false)
                    onRequestVideoChange(targetBvid)
                },
                onVisibilityProgressChange = { progress ->
                    upPreviewVisibilityProgressState.floatValue = progress
                },
            )
        }
        if (isCurrentPage) {
            com.android.purebilibili.core.ui.components.AppSnackbarHost(
                hostState = favoriteSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
            )
        }
        com.android.purebilibili.feature.video.ui.section.PlayerFeedbackSnackbarHost(
            hostState = portraitSnackbarHostState,
            hintAlpha = longPressSpeedHintAlpha,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        )
    }
}

internal fun resolvePortraitInitialPageIndex(
    initialBvid: String,
    initialInfoBvid: String,
    recommendations: List<RelatedVideo>
): Int {
    if (initialBvid == initialInfoBvid) return 0
    val recommendationIndex = recommendations.indexOfFirst { it.bvid == initialBvid }
    if (recommendationIndex < 0) return 0
    return recommendationIndex + 1
}

internal fun shouldHandlePortraitVideoInteraction(
    isCurrentPage: Boolean,
    aid: Long,
    bvid: String
): Boolean {
    return isCurrentPage && aid > 0L && bvid.isNotBlank()
}

internal fun resolvePortraitActiveAid(
    isPlayerReadyForThisVideo: Boolean,
    itemAid: Long,
    currentPlayingAid: Long
): Long {
    // 切换开始时播放器先清空 AID；此时列表身份仍有效，不能用未知值覆盖。
    return if (isPlayerReadyForThisVideo && currentPlayingAid > 0L) currentPlayingAid
        else itemAid.coerceAtLeast(0L)
}

internal fun resolvePortraitOverlayControlsVisible(
    portraitOverlayVisible: Boolean,
    showDetailSheet: Boolean,
    otherSheetVisible: Boolean = false,
): Boolean {
    return portraitOverlayVisible && !showDetailSheet && !otherSheetVisible
}

internal fun resolvePortraitOverlayVisibilityAfterTap(currentlyVisible: Boolean): Boolean {
    return !currentlyVisible
}

@Composable
private fun PortraitPausedCenterIndicator(
    visible: Boolean,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(animationSpec = tween(120)),
        exit = fadeOut(animationSpec = tween(120)),
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .playerFeedbackSurface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    fallback = Color.Black.copy(alpha = 0.45f),
                    source = backdrop,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                imageVector = com.android.purebilibili.core.ui.rememberAppPlayIcon(),
                contentDescription = stringResource(R.string.vp_ov_play),
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(36.dp),
            )
        }
    }
}

internal fun resolvePortraitFavoriteAction(
    isLongPress: Boolean,
    quickSaveDefaultFolder: Boolean,
): PortraitFavoriteAction {
    return when {
        isLongPress -> PortraitFavoriteAction.OpenFavoriteFolders
        quickSaveDefaultFolder -> PortraitFavoriteAction.ToggleFavorite
        else -> PortraitFavoriteAction.OpenFavoriteFolders
    }
}



@Composable
private fun PortraitUpperRegionDanmakuHost(
    regionProvider: () -> com.android.purebilibili.feature.video.danmaku.PortraitDanmakuUpperRegion?,
    danmakuManager: DanmakuManager,
    renderingPaused: Boolean,
    useIndependentSurface: Boolean,
    surfaceVisible: Boolean,
    targetFrameRateHz: Float,
    brightnessFactor: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val region = regionProvider() ?: return
    val density = LocalDensity.current
    PortraitDanmakuOverlay(
        danmakuManager = danmakuManager,
        renderingPaused = renderingPaused,
        useIndependentSurface = useIndependentSurface,
        surfaceVisible = surfaceVisible,
        targetFrameRateHz = targetFrameRateHz,
        brightnessFactor = brightnessFactor,
        fillDisplayArea = true,
        modifier = modifier
            .offset { IntOffset(0, region.topPx) }
            .fillMaxWidth()
            .height(with(density) { region.heightPx.toDp() }),
    )
}

@Composable
private fun PortraitDanmakuOverlay(
    danmakuManager: DanmakuManager,
    renderingPaused: Boolean,
    useIndependentSurface: Boolean,
    surfaceVisible: Boolean,
    targetFrameRateHz: Float,
    brightnessFactor: Float = 1f,
    fillDisplayArea: Boolean = false,
    modifier: Modifier = Modifier
) {
    DanmakuViewportHost(modifier, fillDisplayArea = fillDisplayArea) { viewport ->
        com.android.purebilibili.feature.video.ui.section.VideoDanmakuRenderSurface(
            manager = danmakuManager,
            viewport = viewport,
            useFullscreenTextSize = false,
            renderingPaused = renderingPaused,
            preserveFrameOnPause = surfaceVisible,
            brightnessFactor = brightnessFactor,
            useIndependentSurface = useIndependentSurface,
            surfaceVisible = surfaceVisible,
            targetFrameRateHz = targetFrameRateHz,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

internal fun resolvePortraitPagerRepeatMode(): Int = Player.REPEAT_MODE_OFF

internal fun resolvePortraitDanmakuSurfaceMode(
    upperRegionAvailable: Boolean,
    displayAreaMode: PortraitDanmakuDisplayAreaMode
): PortraitDanmakuSurfaceMode {
    return when (displayAreaMode) {
        PortraitDanmakuDisplayAreaMode.FULL_SCREEN -> PortraitDanmakuSurfaceMode.FullScreen
        PortraitDanmakuDisplayAreaMode.SCREEN_TOP -> {
            if (upperRegionAvailable) PortraitDanmakuSurfaceMode.Page
            else PortraitDanmakuSurfaceMode.VideoViewport
        }
        PortraitDanmakuDisplayAreaMode.VIDEO_VIEWPORT -> PortraitDanmakuSurfaceMode.VideoViewport
    }
}


/**
 * Resolves the top safe inset for the page-level portrait danmaku surface.
 *
 * During immersive fullscreen, [WindowInsets.statusBars] reports zero because the bar is
 * hidden. The ignoring-visibility and display-cutout insets preserve the physical area that
 * can still be covered by system chrome or a camera hole/notch.
 */
internal fun resolvePortraitDanmakuTopInsetPx(
    visibleStatusBarTopPx: Int,
    statusBarsIgnoringVisibilityTopPx: Int,
    displayCutoutTopPx: Int,
): Int = maxOf(
    visibleStatusBarTopPx,
    statusBarsIgnoringVisibilityTopPx,
    displayCutoutTopPx,
    0,
)

internal fun shouldLoadPortraitDanmaku(
    settingsLoaded: Boolean,
    cid: Long,
    danmakuEnabled: Boolean
): Boolean {
    return settingsLoaded && cid > 0L && danmakuEnabled
}

/**
 * Letterbox ambient capture is settings-driven and only for the active ready page.
 * Dual-host composition must already be gone before this can run on the main thread.
 */
internal fun shouldCapturePortraitLetterboxAmbientFrame(
    isCurrentPage: Boolean,
    letterboxAmbientHazeEnabled: Boolean,
    letterboxBarHeightPx: Int,
    isPlayerReadyForThisVideo: Boolean,
): Boolean {
    return isCurrentPage &&
        letterboxAmbientHazeEnabled &&
        letterboxBarHeightPx > 0 &&
        isPlayerReadyForThisVideo
}

internal fun shouldComposePortraitDanmakuOverlay(
    danmakuEnabled: Boolean,
    surfaceMode: PortraitDanmakuSurfaceMode,
    expectedMode: PortraitDanmakuSurfaceMode,
    isCurrentPage: Boolean,
    isPlayerReadyForThisVideo: Boolean,
): Boolean {
    return danmakuEnabled &&
        surfaceMode == expectedMode &&
        isCurrentPage &&
        isPlayerReadyForThisVideo
}

internal data class PortraitVideoViewportSize(
    val width: Int,
    val height: Int
)

internal fun resolvePortraitVideoViewportSize(
    containerWidth: Int,
    containerHeight: Int,
    currentVideoAspect: Float,
    fillContainer: Boolean
): PortraitVideoViewportSize {
    val safeWidth = containerWidth.coerceAtLeast(1)
    val safeHeight = containerHeight.coerceAtLeast(1)
    if (fillContainer) {
        return PortraitVideoViewportSize(width = safeWidth, height = safeHeight)
    }
    val safeAspect = currentVideoAspect.coerceAtLeast(0.1f)
    val containerAspect = safeWidth.toFloat() / safeHeight.toFloat()
    return if (safeAspect > containerAspect) {
        PortraitVideoViewportSize(
            width = safeWidth,
            height = (safeWidth / safeAspect).roundToInt().coerceIn(1, safeHeight)
        )
    } else {
        PortraitVideoViewportSize(
            width = (safeHeight * safeAspect).roundToInt().coerceIn(1, safeWidth),
            height = safeHeight
        )
    }
}

internal fun resolvePortraitPagerFillContainer(
    aspectRatio: VideoAspectRatio = VideoAspectRatio.FIT,
    isVerticalContent: Boolean = true
): Boolean {
    val safe = resolveSafeVideoAspectRatio(
        preferred = aspectRatio,
        isVerticalVideo = isVerticalContent
    )
    return safe == VideoAspectRatio.FILL || safe == VideoAspectRatio.STRETCH
}

/**
 * Viewport aspect used when not filling the whole page.
 * Fixed 16:9 / 4:3 modes force that frame (parity with landscape fullscreen).
 * FIT uses the source video aspect so letterboxing stays natural.
 */
internal fun resolvePortraitPagerViewportAspect(
    aspectRatio: VideoAspectRatio = VideoAspectRatio.FIT,
    currentVideoAspect: Float,
    isVerticalContent: Boolean = true
): Float {
    val safe = resolveSafeVideoAspectRatio(
        preferred = aspectRatio,
        isVerticalVideo = isVerticalContent
    )
    val fixed = safe.targetAspectRatio?.takeIf { it.isFinite() && it > 0f }
    if (fixed != null) return fixed
    return currentVideoAspect.coerceAtLeast(0.1f)
}

internal fun resolvePortraitPagerResizeMode(
    aspectRatio: VideoAspectRatio = VideoAspectRatio.FIT,
    isVerticalContent: Boolean = true
): Int {
    return resolveSafeVideoAspectRatio(
        preferred = aspectRatio,
        isVerticalVideo = isVerticalContent
    ).playerResizeMode
}

internal fun shouldAllowPortraitPlayback(
    isCurrentStoryTab: Boolean,
    isLifecycleResumed: Boolean,
    continueInBackgroundAudio: Boolean = false
): Boolean {
    if (continueInBackgroundAudio) return isCurrentStoryTab
    return isCurrentStoryTab && isLifecycleResumed
}

/** 预组合的相邻页无需背景图层。当前页保留到控制条淡出结束，离屏立即撤下。 */
@Composable
private fun rememberPortraitPageBackdrop(
    sampleSurface: Boolean,
    glassSupported: Boolean,
    active: Boolean,
    controlsVisible: Boolean,
): com.android.purebilibili.core.ui.blur.ChromeBackdropSource? {
    if (!glassSupported || !active ||
        !com.android.purebilibili.feature.video.ui.section.playerBackdropRecordingAllowed()
    ) return null
    val visibility = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (controlsVisible) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(
            com.android.purebilibili.feature.video.ui.overlay.PLAYER_GLASS_VISIBILITY_DURATION_MS,
        ),
        label = "portraitPlayerGlassCapture",
    )
    val exitVisible by remember(visibility) { derivedStateOf { visibility.value > 0f } }
    val capturing = controlsVisible || exitVisible
    return androidx.compose.runtime.key(sampleSurface) {
        com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(
            recordingEnabled = capturing,
            drawContentToScreen = !sampleSurface,
            drawScreenContentDirectly = true,
        )
    }.takeIf { capturing }
}

internal fun resolvePortraitVideoViewportVerticalOffsetDp(
    currentVideoAspect: Float,
    fillContainer: Boolean,
    isLandscape: Boolean = false,
    liquidGlassEnabled: Boolean = false,
): Int {
    if (!liquidGlassEnabled || fillContainer || isLandscape) return 0
    return if (currentVideoAspect > 1f) -48 else 0
}

internal fun resolvePortraitPlayerViewportSize(
    containerWidth: Int,
    containerHeight: Int,
    currentVideoAspect: Float,
    fillContainer: Boolean,
    aspectRatio: VideoAspectRatio?,
    videoWidth: Int,
    videoHeight: Int,
    liquidGlassEnabled: Boolean,
): PortraitVideoViewportSize {
    // Without decoded dimensions, retain the current item's known aspect. The native
    // viewport helper otherwise defaults to landscape and moves the poster at first frame.
    return if (aspectRatio != null && !liquidGlassEnabled && videoWidth > 0 && videoHeight > 0) {
        com.android.purebilibili.feature.video.ui.components.resolveVideoViewportLayout(
            containerWidth = containerWidth,
            containerHeight = containerHeight,
            aspectRatio = aspectRatio,
            videoWidth = videoWidth,
            videoHeight = videoHeight,
        ).let { PortraitVideoViewportSize(it.width, it.height) }
    } else {
        resolvePortraitVideoViewportSize(
            containerWidth = containerWidth,
            containerHeight = containerHeight,
            currentVideoAspect = currentVideoAspect,
            fillContainer = fillContainer,
        )
    }
}

@Composable
internal fun PortraitVideoViewportContainer(
    currentVideoAspect: Float,
    modifier: Modifier = Modifier,
    viewportModifier: Modifier = Modifier,
    fillContainer: Boolean = false,
    aspectRatio: VideoAspectRatio? = null,
    videoWidth: Int = 0,
    videoHeight: Int = 0,
    content: @Composable BoxScope.() -> Unit
) {
    val liquidGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.playerGlassEnabled
    BoxWithConstraints(modifier = modifier.clipToBounds()) {
        val density = LocalDensity.current
        val viewportSize = with(density) {
            resolvePortraitPlayerViewportSize(
                containerWidth = maxWidth.roundToPx(),
                containerHeight = maxHeight.roundToPx(),
                currentVideoAspect = currentVideoAspect,
                fillContainer = fillContainer,
                aspectRatio = aspectRatio,
                videoWidth = videoWidth,
                videoHeight = videoHeight,
                liquidGlassEnabled = liquidGlassEnabled,
            )
        }
        val isLandscape = maxWidth > maxHeight

        Box(
            modifier = viewportModifier
                .align(Alignment.Center)
                .requiredSize(
                    width = with(density) { viewportSize.width.toDp() },
                    height = with(density) { viewportSize.height.toDp() }
                )
                .offset(
                    y = resolvePortraitVideoViewportVerticalOffsetDp(
                        currentVideoAspect = currentVideoAspect,
                        fillContainer = fillContainer,
                        isLandscape = isLandscape,
                        liquidGlassEnabled = liquidGlassEnabled,
                    ).dp
                )
        ) {
            content()
        }
    }
}

/** 同向偏差超过该比例时，沿用片源比例，避免个别设备把竖屏画面报得过窄。 */
internal const val PORTRAIT_PLAYER_ASPECT_DRIFT = 0.12f

/**
 * 与 Media3 PlayerView 一致：先乘像素宽高比。未应用到 Surface 的 90/270 度旋转再取倒数。
 */
internal fun resolveDisplayedPlayerVideoAspect(
    width: Int,
    height: Int,
    pixelWidthHeightRatio: Float = 1f,
    unappliedRotationDegrees: Int = 0,
): Float? {
    if (width <= 0 || height <= 0) return null
    val ratio = pixelWidthHeightRatio.takeIf { it.isFinite() && it > 0f } ?: 1f
    val rawAspect = width * ratio / height
    val aspect = if (unappliedRotationDegrees == 90 || unappliedRotationDegrees == 270) {
        1f / rawAspect
    } else {
        rawAspect
    }
    return aspect.takeIf { it.isFinite() && it > 0f }
}

internal fun resolveDisplayedVideoPixelSize(
    width: Int,
    height: Int,
    pixelWidthHeightRatio: Float = 1f,
    unappliedRotationDegrees: Int = 0,
): Pair<Int, Int> {
    val aspect = resolveDisplayedPlayerVideoAspect(
        width = width,
        height = height,
        pixelWidthHeightRatio = pixelWidthHeightRatio,
        unappliedRotationDegrees = unappliedRotationDegrees,
    ) ?: return 0 to 0
    val rotated = unappliedRotationDegrees == 90 || unappliedRotationDegrees == 270
    val displayHeight = (if (rotated) width else height).coerceAtLeast(1)
    val displayWidth = (displayHeight * aspect).roundToInt().coerceAtLeast(1)
    return displayWidth to displayHeight
}

internal fun resolvePortraitInitialVideoAspectRatio(
    itemBvid: String,
    currentPlayingBvid: String?,
    playerVideoWidth: Int,
    playerVideoHeight: Int,
    knownVideoAspectRatio: Float? = null,
    pixelWidthHeightRatio: Float = 1f,
    unappliedRotationDegrees: Int = 0,
): Float {
    // 共享播放器进场时可能已出画，后续不会再次通知相同的视频尺寸。
    if (itemBvid != currentPlayingBvid) return knownVideoAspectRatio?.takeIf { it > 0f } ?: (9f / 16f)
    return resolvePortraitRuntimeVideoAspectRatio(
        knownVideoAspectRatio, playerVideoWidth, playerVideoHeight,
        pixelWidthHeightRatio, unappliedRotationDegrees,
    )
}

internal fun resolvePortraitRuntimeVideoAspectRatio(
    knownVideoAspectRatio: Float?,
    playerVideoWidth: Int,
    playerVideoHeight: Int,
    pixelWidthHeightRatio: Float = 1f,
    unappliedRotationDegrees: Int = 0,
): Float {
    val safeKnownAspect = knownVideoAspectRatio?.takeIf { it > 0f }
    val playerAspect = resolveDisplayedPlayerVideoAspect(
        width = playerVideoWidth,
        height = playerVideoHeight,
        pixelWidthHeightRatio = pixelWidthHeightRatio,
        unappliedRotationDegrees = unappliedRotationDegrees,
    )
    if (playerAspect == null) return safeKnownAspect ?: (9f / 16f)
    if (safeKnownAspect == null) return playerAspect
    val knownPortrait = safeKnownAspect < 1f
    val playerPortrait = playerAspect < 1f
    if (knownPortrait != playerPortrait) return safeKnownAspect
    val drift = kotlin.math.abs(playerAspect - safeKnownAspect) / safeKnownAspect
    return if (drift > PORTRAIT_PLAYER_ASPECT_DRIFT) safeKnownAspect else playerAspect
}

internal fun resolvePortraitInitialRenderedFirstFrameGeneration(
    useSharedPlayer: Boolean,
    sharedPlayerHasFrameAtEntry: Boolean
): Int {
    return if (useSharedPlayer && sharedPlayerHasFrameAtEntry) 0 else -1
}

internal fun resolveAspectRatioFromDimension(
    dimension: com.android.purebilibili.data.model.response.Dimension?
): Float? {
    val source = dimension ?: return null
    if (source.width <= 0 || source.height <= 0) return null
    val normalizedRotate = ((source.rotate % 360) + 360) % 360
    val shouldSwap = source.rotate == 1 || normalizedRotate == 90 || normalizedRotate == 270
    val effectiveWidth = if (shouldSwap) source.height else source.width
    val effectiveHeight = if (shouldSwap) source.width else source.height
    if (effectiveWidth <= 0 || effectiveHeight <= 0) return null
    return effectiveWidth.toFloat() / effectiveHeight.toFloat()
}

internal fun shouldRebindSharedPlayerSurfaceOnAttach(
    isCurrentPage: Boolean,
    isPlayerReadyForThisVideo: Boolean,
    hasPlayerView: Boolean,
): Boolean {
    return isCurrentPage && isPlayerReadyForThisVideo && hasPlayerView
}

@Composable
private fun BindPortraitDanmaku(
    danmakuManager: DanmakuManager,
    authorMid: Long,
    aspectRatio: VideoAspectRatio,
    isCurrentPage: Boolean,
) {
    // UP 主弹幕徽章：详情就绪后绑定 owner.mid（seed 进场无 owner 时会在详情回填后重新绑定）
    LaunchedEffect(danmakuManager, authorMid) {
        danmakuManager.bindUpOwnerMid(authorMid)
    }
    LaunchedEffect(danmakuManager, aspectRatio, isCurrentPage) {
        if (isCurrentPage) {
            danmakuManager.updateMaskScaleMode(aspectRatio.toDanmakuMaskScaleMode())
        }
    }
}

@Composable
private fun PortraitDanmakuMenuHost(
    viewModel: VideoPlaybackViewModel,
    danmakuManager: DanmakuManager,
    isActive: Boolean,
    useSharedPlayer: Boolean,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    val context = LocalContext.current
    val danmakuScope = DanmakuSettingsScope.LANDSCAPE
    val selectedDanmakuMenu by viewModel.danmakuMenuState.collectAsStateWithLifecycle()
    LaunchedEffect(danmakuManager, selectedDanmakuMenu.visible) {
        if (!selectedDanmakuMenu.visible) danmakuManager.clearTapSelection()
    }
    LaunchedEffect(danmakuManager, selectedDanmakuMenu, danmakuManager.isTapSelectionActive, danmakuManager.tapInteractionEnabled) {
        if (selectedDanmakuMenu.visible &&
            selectedDanmakuMenu.tapAnchor?.owner === danmakuManager.tapSelectionOwner
        ) {
            if (!danmakuManager.tapInteractionEnabled) viewModel.hideDanmakuMenu()
            else if (selectedDanmakuMenu.expandedActions) danmakuManager.clearTapSelection()
            else if (!danmakuManager.isTapSelectionActive) viewModel.hideDanmakuMenu()
        }
    }
    DisposableEffect(danmakuManager) {
        onDispose { danmakuManager.clearTapSelection() }
    }
    DisposableEffect(danmakuManager, viewModel, isActive) {
        if (isActive) {
            danmakuManager.setOnDanmakuClickListener { text, dmid, userHash, isSelf, anchor ->
                viewModel.showDanmakuMenu(dmid, text, userHash, isSelf, anchor)
            }
        }
        onDispose { danmakuManager.setOnDanmakuClickListener(null) }
    }
    // 详情页内的竖屏播放器复用外层菜单；独立竖屏视频页在这里承载菜单。
    if (!useSharedPlayer) {
        val blockRulesRaw by remember(context, danmakuScope) {
            SettingsManager.getDanmakuBlockRulesRaw(context, danmakuScope)
        }.collectAsStateWithLifecycle(initialValue = "")
        VideoDetailDanmakuContextMenu(
            context = context,
            viewModel = viewModel,
            activeDanmakuBlockRulesRaw = blockRulesRaw,
            activeDanmakuScope = danmakuScope,
            sortPreferenceScope = scope
        )
    }
}

@Composable
private fun PortraitSeekRecoveryEffect(
    exoPlayer: ExoPlayer,
    pendingSeekPosition: Long?,
    isCurrentPage: Boolean,
    isPortraitPlaybackAllowed: Boolean,
    session: () -> PlaybackSeekSessionState,
) {
    val latestSession by rememberUpdatedState(session)
    LaunchedEffect(
        exoPlayer,
        pendingSeekPosition,
        exoPlayer.playWhenReady,
        exoPlayer.isPlaying,
        exoPlayer.playbackState,
        isCurrentPage,
        isPortraitPlaybackAllowed
    ) {
        if (!isCurrentPage || !isPortraitPlaybackAllowed) return@LaunchedEffect
        if (!shouldAttemptPlaybackRecoveryAfterSeek(
                state = latestSession(),
                playWhenReady = exoPlayer.playWhenReady,
                isPlaying = exoPlayer.isPlaying,
                playbackState = exoPlayer.playbackState
            )
        ) {
            return@LaunchedEffect
        }

        delay(SEEK_PLAYBACK_RECOVERY_DELAY_MS)
        if (!shouldAttemptPlaybackRecoveryAfterSeek(
                state = latestSession(),
                playWhenReady = exoPlayer.playWhenReady,
                isPlaying = exoPlayer.isPlaying,
                playbackState = exoPlayer.playbackState
            )
        ) {
            return@LaunchedEffect
        }

        if (exoPlayer.playbackState == Player.STATE_IDLE && exoPlayer.mediaItemCount > 0) {
            exoPlayer.prepare()
        }
        exoPlayer.playWhenReady = true
        exoPlayer.play()
    }
}


@UnstableApi
@Composable
private fun BoxScope.PortraitPlaybackWarnings(
    exoPlayer: ExoPlayer,
    bvid: String,
    snapshotCid: Long,
    selectedQualityId: Int,
    qualityOptions: com.android.purebilibili.feature.video.ui.overlay.PlayerQualityOptions,
    portraitScreenLocked: Boolean,
    playerGlassEnabled: Boolean,
    seekSliderMoving: Boolean,
    onQualitySelected: (Int) -> Unit,
    onReloadPlayback: () -> Unit,
) {
    val portraitDecoderContext = androidx.compose.ui.platform.LocalContext.current
    val portraitDecoderState by remember(exoPlayer) {
        com.android.purebilibili.core.player.VideoDecoderDiagnostics.observe(exoPlayer)
    }.collectAsStateWithLifecycle()
    val portraitDebugInfo = remember(portraitDecoderContext, portraitDecoderState) {
        com.android.purebilibili.feature.video.ui.overlay.PlaybackDebugInfo(
            videoDecoder = portraitDecoderState.decoderName,
            videoDecoderType = portraitDecoderState.kind.localizedLabel(portraitDecoderContext),
            videoDecoderPreference = portraitDecoderState.preference,
            videoDecoderFallbackReason = portraitDecoderState.fallbackReason,
            videoDecoderDropWarning = portraitDecoderState.dropRateWarning,
        )
    }
    val availableQualityIds = qualityOptions.ids
    val portraitQualityLabels = qualityOptions.labels
    val switchableQualityIds = qualityOptions.switchableIds
    var portraitSoftwareOverloadVisible by remember(bvid, snapshotCid) { mutableStateOf(false) }
    val portraitBannerUseGlass = playerGlassEnabled &&
        com.android.purebilibili.feature.video.ui.overlay.LocalPlayerPageBackdrop.current != null
    val portraitBannerModifier = Modifier
        .align(Alignment.TopStart)
        .statusBarsPadding()
        .padding(top = 56.dp, start = 12.dp, end = 12.dp)
    com.android.purebilibili.feature.video.ui.overlay.SoftwareDecodeOverloadOverlayHost(
        bvid = bvid,
        cid = snapshotCid,
        debugInfo = portraitDebugInfo,
        currentQuality = selectedQualityId,
        qualityIds = availableQualityIds,
        qualityLabels = portraitQualityLabels,
        switchableQualityIds = switchableQualityIds,
        isScreenLocked = portraitScreenLocked,
        suppressTransientOverlays = false,
        onQualitySelected = { index ->
            availableQualityIds.getOrNull(index)?.let(onQualitySelected)
        },
        onReloadVideo = onReloadPlayback,
        useGlass = portraitBannerUseGlass,
        onVisibilityChanged = { portraitSoftwareOverloadVisible = it },
        modifier = portraitBannerModifier,
    )
    com.android.purebilibili.feature.video.ui.overlay.WeakNetworkDegradeOverlayHost(
        player = exoPlayer,
        mediaKey = "portrait:$bvid:$snapshotCid",
        currentQuality = selectedQualityId,
        qualityIds = availableQualityIds,
        qualityLabels = portraitQualityLabels,
        switchableQualityIds = switchableQualityIds,
        isScreenLocked = portraitScreenLocked,
        suppressedByHigherPriorityBanner = portraitSoftwareOverloadVisible,
        isBufferingSuppressed = seekSliderMoving,
        onSelectLowerQuality = { target -> onQualitySelected(target.qualityId) },
        useGlass = portraitBannerUseGlass,
        modifier = portraitBannerModifier,
    )
}

private fun portraitComposerContext(
    viewModel: VideoPlaybackViewModel,
): com.android.purebilibili.core.plugin.bpx.BpxComposerVideoContext? {
    val info = (viewModel.uiState.value as? VideoPlaybackUiState.Success)?.info ?: return null
    return com.android.purebilibili.core.plugin.bpx.BpxComposerVideoContext(
        bvid = info.bvid,
        aid = info.aid,
        cid = info.cid,
        title = info.title,
        desc = info.desc,
        ownerName = info.owner.name,
        ownerMid = info.owner.mid,
        durationSec = info.pages.firstOrNull { it.cid == info.cid }?.duration ?: 0L,
        url = if (info.bvid.isNotBlank()) "https://www.bilibili.com/video/${info.bvid}" else "",
    )
}

@Composable
private fun PortraitCommentComposer(
    viewModel: VideoPlaybackViewModel,
    commentViewModel: VideoCommentViewModel,
    activeAid: Long,
    portraitCommentStateHandle: androidx.compose.runtime.State<com.android.purebilibili.feature.video.viewmodel.CommentUiState>,
    exoPlayer: ExoPlayer,
) {
    val showCommentInput by viewModel.showCommentDialog.collectAsStateWithLifecycle()
    val isSendingComment by viewModel.isSendingComment.collectAsStateWithLifecycle()
    val replyingToComment by viewModel.replyingToComment.collectAsStateWithLifecycle()
    val emotePackages by viewModel.emotePackages.collectAsStateWithLifecycle()
    val mentionSearchState by viewModel.commentMentionSearchState.collectAsStateWithLifecycle()
    val composerDrafts by viewModel.composerDrafts.collectAsStateWithLifecycle()
    val draftVideoId = composerDrafts.videoId
    val draftSessionId = composerDrafts.comments.sessionId
    val draftReplyRpid = replyingToComment?.rpid
    val draftKey = remember(draftVideoId, draftSessionId, draftReplyRpid) {
        "$draftVideoId:$draftReplyRpid:$draftSessionId"
    }
    val commentDraft = composerDrafts.comments.drafts[
        com.android.purebilibili.feature.video.viewmodel.commentComposerDraftKey(draftReplyRpid)
    ] ?: com.android.purebilibili.feature.video.viewmodel.CommentComposerDraft()
    val commentState by portraitCommentStateHandle
    LaunchedEffect(activeAid) {
        viewModel.commentSentEvent.collect { event ->
            commentViewModel.onExternalCommentSent(
                aid = event.aid,
                newReply = event.reply,
                senderAccount = event.account,
            )
        }
    }

    com.android.purebilibili.feature.video.ui.components.CommentInputDialog(
        visible = showCommentInput,
        draftKey = draftKey,
        onDismiss = {
            val current = viewModel.composerDrafts.value
            if (current.videoId == draftVideoId && current.comments.sessionId == draftSessionId) {
                viewModel.hideCommentInputDialog()
            }
        },
        isSending = isSendingComment,
        replyToName = replyingToComment?.member?.uname,
        inputHint = if (replyingToComment != null) commentState.childInputHint else commentState.rootInputHint,
        canInputComment = commentState.canInputComment,
        emotePackages = emotePackages,
        mentionUsers = mentionSearchState.users,
        isMentionSearching = mentionSearchState.isLoading,
        mentionSearchError = mentionSearchState.errorMessage,
        onMentionSearchQueryChange = viewModel::searchCommentMentionUsers,
        initialText = commentDraft.text,
        initialMentions = commentDraft.mentions,
        initialImageUris = commentDraft.imageUris,
        initialSyncToDynamic = commentDraft.syncToDynamic,
        onDraftChange = { text, images, sync, mentions ->
            viewModel.updateCommentDraft(draftVideoId, draftSessionId, draftReplyRpid, text, images, sync, mentions)
        },
        currentVideoPositionMsProvider = { exoPlayer.currentPosition.coerceAtLeast(0L) },
        bpxVideoContextProvider = { portraitComposerContext(viewModel) },
        onSend = { message, imageUris, syncToDynamic ->
            val current = viewModel.composerDrafts.value
            if (current.videoId == draftVideoId && current.comments.sessionId == draftSessionId &&
                viewModel.replyingToComment.value?.rpid == draftReplyRpid &&
                viewModel.showCommentDialog.value
            ) {
                viewModel.sendComment(
                    inputMessage = message,
                    imageUris = imageUris,
                    syncToDynamic = syncToDynamic,
                    targetAid = activeAid
                )
            }
        }
    )
}

@UnstableApi
@Composable
private fun PortraitPlayerObservation(
    exoPlayer: ExoPlayer,
    bvid: String,
    itemCid: Long,
    isCurrentPage: Boolean,
    currentPlayingBvid: String?,
    currentPlayingCid: Long,
    knownVideoAspectRatio: Float?,
    aspectRatio: VideoAspectRatio,
    isPlayerReadyForThisVideo: Boolean,
    viewProvider: () -> PlayerView?,
    onPlaying: (Boolean) -> Unit,
    onAwake: (Boolean) -> Unit,
    onAspect: (Float) -> Unit,
) {
    DisposableEffect(
        exoPlayer,
        bvid,
        itemCid,
        isCurrentPage,
        currentPlayingBvid,
        currentPlayingCid,
        knownVideoAspectRatio,
        aspectRatio,
    ) {
        fun updateAwakeState() {
            onAwake(shouldKeepVideoPlaybackAwake(
                playWhenReady = exoPlayer.playWhenReady,
                isPlaying = exoPlayer.isPlaying,
                playbackState = exoPlayer.playbackState
            ))
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying_: Boolean) {
                onPlaying(isPlaying_)
                updateAwakeState()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                updateAwakeState()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                updateAwakeState()
            }

            override fun onEvents(player: Player, events: Player.Events) {
                // 在 PlayerView 处理完尺寸事件后同步修正，避免旧页面的 post 写入已迁移的视图。
                if (!events.contains(Player.EVENT_VIDEO_SIZE_CHANGED)) return
                val videoSize = player.videoSize
                if (isCurrentPage && isPlayerReadyForThisVideo && shouldSkipPortraitReloadForCurrentMedia(
                        currentPlayingBvid, bvid, exoPlayer.currentMediaItem?.mediaId,
                        currentPlayingCid, currentPlayingCid,
                    ) && videoSize.width > 0 && videoSize.height > 0
                ) {
                    val aspect = resolvePortraitRuntimeVideoAspectRatio(
                        knownVideoAspectRatio = knownVideoAspectRatio,
                        playerVideoWidth = videoSize.width,
                        playerVideoHeight = videoSize.height,
                        pixelWidthHeightRatio = videoSize.pixelWidthHeightRatio,
                        unappliedRotationDegrees = videoSize.unappliedRotationDegrees,
                    )
                    onAspect(aspect)
                    val view = viewProvider() ?: return
                    if (view.player === player && aspectRatio.playerResizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
                        view.findViewById<AspectRatioFrameLayout>(
                            androidx.media3.ui.R.id.exo_content_frame,
                        )?.setAspectRatio(aspect)
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        updateAwakeState()
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }
}
