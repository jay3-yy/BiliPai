package com.android.purebilibili.feature.video.ui.section

import android.content.Context
import android.content.res.Configuration
import android.view.Surface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.PlayerView
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView
import com.android.purebilibili.core.ui.transition.LocalVideoCardTransitionBackgroundState
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.feature.anime4k.gl.Anime4KGLSurfaceView
import com.android.purebilibili.feature.video.ambient.AmbientPresentation
import com.android.purebilibili.feature.video.ambient.BindPlayerAmbient
import com.android.purebilibili.feature.video.ambient.PlayerAmbientGlow
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.screen.LocalCompanionVideoFillsWindow
import com.android.purebilibili.feature.video.screen.LocalContinuousPlayerCollapseMotionSupport
import com.android.purebilibili.feature.video.screen.LocalLargeScreenInWindowFullscreenMotion
import com.android.purebilibili.feature.video.screen.LocalPortraitInWindowFullscreenMotion
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.ui.components.VideoAspectRatio
import com.android.purebilibili.feature.video.ui.components.resolvePlayerHandoffContentScale
import com.android.purebilibili.feature.video.ui.components.resolvePlayerViewportAspectRatio
import com.android.purebilibili.feature.video.ui.components.resolveVideoViewportLayout
import com.android.purebilibili.feature.video.ui.components.shouldUseFillMaxPlayerViewport
import com.android.purebilibili.feature.video.ui.components.toAnime4KDisplayScaleMode
import com.android.purebilibili.feature.video.ui.overlay.InlineVideoStatusBarState
import com.android.purebilibili.feature.video.ui.overlay.LocalVideoMiniPlayerMotion
import com.android.purebilibili.feature.video.ui.overlay.LocalVideoWindowReturnCapture
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.plugin.sdk.Anime4KConfig

@Stable
internal class VideoPlayerOutputStageParams(
    val context: Context,
    val playerState: VideoPlayerState,
    val uiState: VideoPlaybackUiState,
    val bvid: String,
    val currentPlaybackIdentity: String,
    val currentQualityId: Int,
    val requiresHdrSurface: Boolean,
    val useTextureSurface: Boolean,
    val effectiveSharedSurfaceVisible: Boolean,
    val sharedSurfaceVisible: Boolean,
    val isPlayerSurfaceReady: Boolean,
    val isFullscreen: Boolean,
    val isPortraitFullscreen: Boolean,
    val isInPipMode: Boolean,
    val isAudioOnly: Boolean,
    val hostLifecycleStarted: Boolean,
    val playerVisualWorkActive: Boolean,
    val hasCurrentOutputFrame: Boolean,
    val playing: Boolean,
    val hasCurrentOutputFrameState: MutableState<Boolean>,
    val outputHandoffFrame: ImageBitmap?,
    val outputHandoffFrameState: MutableState<ImageBitmap?>,
    val shouldUseAnime4kPipeline: Boolean,
    val shouldBindDirectPlayerView: Boolean,
    val shouldBindInlinePlayerView: Boolean,
    val forceCoverDuringReturnAnimation: Boolean,
    val liveBackPreview: Boolean,
    val ambientFlipSettling: Boolean,
    val isFirstFrameRendered: Boolean,
    val hasStartedSmoothReveal: Boolean,
    val shouldCaptureStatusBarAmbientFrame: Boolean,
    val statusBarBackdrop: InlineVideoStatusBarState?,
    val ambientPresentation: AmbientPresentation?,
    val videoSizeState: Pair<Int, Int>,
    val effectiveFlippedHorizontal: Boolean,
    val effectiveFlippedVertical: Boolean,
    val currentAspectRatio: VideoAspectRatio,
    val playerContentModifier: Modifier,
    val pageGlassSupported: Boolean,
    val pageBackdropCapture: PlayerPageBackdropCapture,
    val playerSurfaceAlpha: State<Float>,
    val playerViewState: MutableState<PlayerView?>,
    val measuredPlayerViewportSize: MutableState<IntSize>,
    val viewportPlacement: PlayerViewportPlacement,
    val keepVideoPlaybackAwakeState: State<Boolean>,
    val anime4kFrameVisible: Boolean,
    val keepCoverForManualStart: Boolean,
    val scaleProvider: () -> Float,
    val panXProvider: () -> Float,
    val panYProvider: () -> Float,
    val anime4kConfig: Anime4KConfig,
    val currentAnime4kSurfaceViewRef: () -> Anime4KGLSurfaceView?,
    val onAnime4kSurfaceViewRefChange: (Anime4KGLSurfaceView?) -> Unit,
    val onAnime4kInputSurfaceChanged: (Surface?) -> Unit,
    val onAnime4kFirstFrameRendered: () -> Unit,
    val onAnime4kPipelineFailed: () -> Unit,
    val onReleaseAnime4kSurfaceView: (Anime4KGLSurfaceView) -> Unit,
    val mediaSwitchMotionState: PlayerMediaSwitchMotionState? = null,
    val reducedMotionProvider: () -> Boolean = { false },
)

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun VideoPlayerOutputStage(
    params: VideoPlayerOutputStageParams,
) {
    val context = params.context
    val playerState = params.playerState
    val playerViewRef = params.playerViewState.value
    androidx.compose.runtime.DisposableEffect(playerViewRef) {
        com.android.purebilibili.feature.video.companion.ActiveDetailPlayerViewRegistry.bind(playerViewRef)
        onDispose {
            com.android.purebilibili.feature.video.companion.ActiveDetailPlayerViewRegistry.unbind(playerViewRef)
        }
    }
    val fullscreenMotion = LocalLargeScreenInWindowFullscreenMotion.current
    val portraitFullscreenMotion = LocalPortraitInWindowFullscreenMotion.current
    val collapseMotionSupport = LocalContinuousPlayerCollapseMotionSupport.current
    SideEffect {
        val transformSupported = params.useTextureSurface && !params.shouldUseAnime4kPipeline
        fullscreenMotion?.surfaceTransformSupported = transformSupported
        portraitFullscreenMotion?.surfaceTransformSupported = transformSupported
        collapseMotionSupport?.surfaceTransformSupported = transformSupported
        val videoSize = playerState.player.videoSize
        if (videoSize.width > 0 && videoSize.height > 0) {
            val aspect = videoSize.width.toFloat() / videoSize.height.toFloat()
            fullscreenMotion?.videoAspect = aspect
            portraitFullscreenMotion?.videoAspect = aspect
            collapseMotionSupport?.videoAspect = aspect
        }
    }

    // 诊断日志开关变化频率极低；在此局部收集，只影响本区域的重组。
    val playerDiagnosticLoggingEnabled by remember(context) {
        SettingsManager.getPlayerDiagnosticLoggingEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val currentVideoInfo = (params.uiState as? VideoPlaybackUiState.Success)?.info
    val miniPlayerMotion = LocalVideoMiniPlayerMotion.current
    val returnFrameCapture = miniPlayerMotion ?: LocalVideoWindowReturnCapture.current
    val miniMotionCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val miniMotionSource = playerViewRef?.takeIf {
        params.playerVisualWorkActive && params.hasCurrentOutputFrame && !params.requiresHdrSurface &&
            !params.shouldUseAnime4kPipeline && !params.isInPipMode && !params.isAudioOnly
    }
    val miniHandoff = miniPlayerMotion?.handoff?.takeIf { it.ownsSource(playerViewRef) }
    val handingOffToMiniPlayer = miniHandoff != null && miniHandoff.preview == null
    val miniPlayerPreviewCoversVideo = miniHandoff?.preview != null

    DisposableEffect(
        returnFrameCapture,
        miniMotionSource,
        params.effectiveFlippedHorizontal,
        params.effectiveFlippedVertical,
    ) {
        if (miniMotionSource != null) {
            returnFrameCapture?.addSource(miniMotionSource) {
                if (params.scaleProvider() == 1f && params.panXProvider() == 0f && params.panYProvider() == 0f &&
                    !params.effectiveFlippedHorizontal && !params.effectiveFlippedVertical
                ) {
                    miniMotionCoordinates[0]
                } else null
            }
        }
        onDispose {
            if (miniMotionSource != null) returnFrameCapture?.removeSource(miniMotionSource)
        }
    }

    BindPlayerAmbient(
        player = playerState.player,
        playerView = playerViewRef,
        identity = params.currentPlaybackIdentity,
        quality = params.currentQualityId,
        width = params.videoSizeState.first,
        height = params.videoSizeState.second,
        foreground = params.hostLifecycleStarted,
        excluded = params.isInPipMode || params.isPortraitFullscreen || params.isAudioOnly ||
            MiniPlayerManager.getInstance(context).isMiniMode,
        hdr = params.requiresHdrSurface,
        anime4k = params.shouldUseAnime4kPipeline,
        transitioning = params.forceCoverDuringReturnAnimation || params.liveBackPreview ||
            params.ambientFlipSettling,
        firstFrameReady = params.isFirstFrameRendered && params.hasStartedSmoothReveal,
        statusBar = params.statusBarBackdrop != null && params.shouldCaptureStatusBarAmbientFrame &&
            params.playerVisualWorkActive && params.hasCurrentOutputFrame &&
            currentVideoInfo != null && currentVideoInfo.bvid == params.bvid &&
            currentVideoInfo.cid == params.statusBarBackdrop.targetCid,
        diagnosticLogging = playerDiagnosticLoggingEnabled,
        statusBarCollapseProgress = params.statusBarBackdrop?.collapseProgress,
        statusBarFrame = params.statusBarBackdrop?.ambientFrame,
        glassFrame = params.pageBackdropCapture.surfaceFrame,
    )

    // 退出竖屏全屏保留 PlayerView，由 AndroidView.update 接回共享播放器。
    // 同窗全屏（平板/伴随分栏或手机竖屏单视频全屏）下使用 SurfaceView 时，切全屏按宿主状态重建
    // PlayerView 以创建全新 SurfaceControl，避免停留在旧视口位置或退出裁切。
    val isPortraitWindow = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    val isInWindowFullscreenHost = fullscreenMotion != null ||
        LocalAppWindowAdaptiveInfo.current.displayContext.usesInWindowFullscreen
    val surfaceViewFullscreenKey = resolveSurfaceViewFullscreenRebuildKey(
        useTextureSurface = params.useTextureSurface,
        isInWindowFullscreenHost = isInWindowFullscreenHost,
        companionFillsWindow = LocalCompanionVideoFillsWindow.current,
        isFullscreen = params.isFullscreen,
        isPortraitWindow = isPortraitWindow,
        awaitingLandscapeRotation = collapseMotionSupport?.awaitingLandscapeRotation == true,
    )
    var lastSurfaceViewFullscreenKey by remember { mutableStateOf(surfaceViewFullscreenKey) }
    var awaitingSurfaceRebuildFirstFrame by remember { mutableStateOf(false) }
    LaunchedEffect(surfaceViewFullscreenKey) {
        if (lastSurfaceViewFullscreenKey != surfaceViewFullscreenKey) {
            lastSurfaceViewFullscreenKey = surfaceViewFullscreenKey
            awaitingSurfaceRebuildFirstFrame = true
            delay(350L)
            awaitingSurfaceRebuildFirstFrame = false
        }
    }
    LaunchedEffect(params.hasCurrentOutputFrame) {
        if (params.hasCurrentOutputFrame && awaitingSurfaceRebuildFirstFrame) {
            awaitingSurfaceRebuildFirstFrame = false
        }
    }
    key(
        params.effectiveFlippedHorizontal,
        params.effectiveFlippedVertical,
        params.useTextureSurface,
        surfaceViewFullscreenKey,
    ) {
        val viewportAspectRatio = resolvePlayerViewportAspectRatio(
            isFullscreen = params.isFullscreen,
            selectedAspectRatio = params.currentAspectRatio,
        )
        val playerVideoSize = playerState.player.videoSize
        var containerViewportSize by remember { mutableStateOf(IntSize.Zero) }
        // Avoid BoxWithConstraints (SubcomposeLayout) around AndroidView: moving VideoPlayerSection
        // via movableContentOf deactivates SubcomposeLayout with NoOpSlotReusePolicy, which triggers
        // AndroidView.onRelease (detaching player) + factory rebuild instead of onReset reuse.
        Box(
            modifier = params.playerContentModifier
                .clipToBounds()
                .onSizeChanged { containerViewportSize = it }
                .then(if (params.pageGlassSupported) params.pageBackdropCapture.videoModifier else Modifier)
                // Fade the entire video plane, including its black backing. Fading only
                // PlayerView leaves this backing opaque over the source-cover underlay.
                // Shared by glass, MD3 and Miuix; their viewport geometry stays unchanged.
                .graphicsLayer {
                    alpha = if (params.isPlayerSurfaceReady && params.effectiveSharedSurfaceVisible) {
                        params.playerSurfaceAlpha.value
                    } else 0f
                }
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            PlayerSurfaceGlassLayer(params.pageBackdropCapture)
            val viewportLayout = remember(
                containerViewportSize,
                viewportAspectRatio,
                playerVideoSize.width,
                playerVideoSize.height,
            ) {
                resolveVideoViewportLayout(
                    containerWidth = containerViewportSize.width,
                    containerHeight = containerViewportSize.height,
                    aspectRatio = viewportAspectRatio,
                    videoWidth = playerVideoSize.width,
                    videoHeight = playerVideoSize.height,
                )
            }
            if (params.isFullscreen && params.ambientPresentation != null) {
                PlayerAmbientGlow(
                    params.ambientPresentation,
                    fullscreen = true,
                    modifier = Modifier.matchParentSize(),
                )
            }
            val fillMaxViewport = shouldUseFillMaxPlayerViewport(viewportAspectRatio)
            val targetResizeMode = viewportAspectRatio.playerResizeMode
            val transitionBackgroundState = LocalVideoCardTransitionBackgroundState.current
            val isTransitionActiveState = remember(transitionBackgroundState) {
                derivedStateOf {
                    val phase = transitionBackgroundState.phaseProvider()
                    phase == VideoCardTransitionBackgroundPhase.OPENING ||
                        phase == VideoCardTransitionBackgroundPhase.RETURNING ||
                        transitionBackgroundState.isReturnGestureInProgressProvider() ||
                        transitionBackgroundState.isGestureRestoreInProgressProvider()
                }
            }

            VideoPlayerViewportSyncEffect(
                playerViewRef = playerViewRef,
                player = playerState.player,
                viewportWidth = if (containerViewportSize != IntSize.Zero) viewportLayout.width else 0,
                viewportHeight = if (containerViewportSize != IntSize.Zero) viewportLayout.height else 0,
                targetResizeMode = targetResizeMode,
                isFullscreen = params.isFullscreen,
                isPortraitFullscreen = params.isPortraitFullscreen,
                videoWidth = playerVideoSize.width,
                videoHeight = playerVideoSize.height,
                measuredPlayerViewportSize = params.measuredPlayerViewportSize,
                viewportPlacement = params.viewportPlacement,
                isTransitionActive = isTransitionActiveState.value,
            )

            ReportActiveFoldableSurfaceView(
                active = params.isPlayerSurfaceReady && (!params.useTextureSurface || params.shouldUseAnime4kPipeline),
            )

            // Keep the viewport and cover mounted while the persisted surface choice loads.
            if (params.isPlayerSurfaceReady) VideoPlayerNativeOutput(
                playerState = playerState,
                playerViewState = params.playerViewState,
                hasCurrentOutputFrameState = params.hasCurrentOutputFrameState,
                outputHandoffFrameState = params.outputHandoffFrameState,
                measuredPlayerViewportSize = params.measuredPlayerViewportSize,
                useTextureSurface = params.useTextureSurface,
                surfaceRebuildKey = surfaceViewFullscreenKey,
                isFullscreen = params.isFullscreen,
                isPortraitFullscreen = params.isPortraitFullscreen,
                shouldBindDirectPlayerView = params.shouldBindDirectPlayerView,
                forceCoverDuringReturnAnimation = params.forceCoverDuringReturnAnimation,
                isTransitionActive = isTransitionActiveState,
                sharedSurfaceVisible = params.sharedSurfaceVisible,
                targetResizeMode = targetResizeMode,
                keepVideoPlaybackAwakeState = params.keepVideoPlaybackAwakeState,
                effectiveSharedSurfaceVisible = params.effectiveSharedSurfaceVisible,
                miniPlayerPreviewCoversVideo = miniPlayerPreviewCoversVideo,
                handingOffToMiniPlayer = handingOffToMiniPlayer,
                anime4kFrameVisible = params.anime4kFrameVisible,
                keepCoverForManualStart = params.keepCoverForManualStart,
                modifier = run {
                    val sizeModifier = if (fillMaxViewport) {
                        Modifier.fillMaxSize()
                    } else {
                        Modifier.playerOutputViewport(viewportAspectRatio, playerVideoSize)
                    }
                    sizeModifier
                        .onSizeChanged { params.measuredPlayerViewportSize.value = it }
                        .then(
                            if (returnFrameCapture != null || params.viewportPlacement.source == PlayerViewportSource.Placed) {
                                Modifier.onGloballyPositioned { coordinates ->
                                    if (returnFrameCapture != null) miniMotionCoordinates[0] = coordinates
                                    params.viewportPlacement.onPlaced(coordinates.size)
                                }
                            } else Modifier,
                        )
                        .graphicsLayer {
                            val s = params.scaleProvider()
                            scaleX = if (params.effectiveFlippedHorizontal) -s else s
                            scaleY = if (params.effectiveFlippedVertical) -s else s
                            translationX = params.panXProvider()
                            translationY = params.panYProvider()
                        }
                        .then(
                            params.mediaSwitchMotionState?.let { switchState ->
                                Modifier.playerMediaSwitchLayer(
                                    state = switchState,
                                    surfaceTransformSupportedProvider = {
                                        params.useTextureSurface && !params.shouldUseAnime4kPipeline
                                    },
                                    reducedMotionProvider = params.reducedMotionProvider,
                                )
                            } ?: Modifier,
                        )
                },
            )

            val syncPortraitHandoff = LocalPortraitTransitionHandoff.current
            val syncPortraitHandoffEntry = if (!params.isPortraitFullscreen && !params.isInPipMode &&
                !params.isAudioOnly && !params.requiresHdrSurface && !params.shouldUseAnime4kPipeline
            ) {
                syncPortraitHandoff?.matchingFrameEntry(playerState.player)
            } else {
                null
            }
            val syncPortraitHandoffFrame = syncPortraitHandoffEntry?.image
            val clearDecision = if (syncPortraitHandoffEntry != null) {
                resolveHandoffFrameClearDecision(
                    capturedInFullscreen = syncPortraitHandoffEntry.capturedInFullscreen,
                    currentFullscreen = params.isFullscreen,
                    hasCurrentOutputFrame = params.hasCurrentOutputFrame,
                    isPlaying = params.playing,
                    hasValidSurface = hasValidVideoSurface(playerViewRef),
                )
            } else null
            LaunchedEffect(syncPortraitHandoff, syncPortraitHandoffEntry, clearDecision) {
                if (syncPortraitHandoff == null || syncPortraitHandoffEntry == null) return@LaunchedEffect
                when (clearDecision) {
                    HandoffFrameClearDecision.CLEAR_AFTER_DRAW -> {
                        if (!params.hasCurrentOutputFrameState.value && !params.playing) {
                            delay(80L)
                        }
                        androidx.compose.runtime.withFrameNanos { }
                        androidx.compose.runtime.withFrameNanos { }
                        // applyChanges 阶段 PlayerView detach 后会把 hasCurrentOutputFrame 归零；
                        // 撤图前按最新表面状态二次确认，防止旧宿主脏 true 把垫底帧提前撤掉。
                        val canClearNow = resolveHandoffFrameClearDecision(
                            capturedInFullscreen = syncPortraitHandoffEntry.capturedInFullscreen,
                            currentFullscreen = params.isFullscreen,
                            hasCurrentOutputFrame = params.hasCurrentOutputFrameState.value,
                            isPlaying = params.playing,
                            hasValidSurface = hasValidVideoSurface(playerViewRef),
                        ) == HandoffFrameClearDecision.CLEAR_AFTER_DRAW
                        if (canClearNow && syncPortraitHandoff.handoffFrame === syncPortraitHandoffEntry) {
                            syncPortraitHandoff.clear()
                        }
                    }
                    HandoffFrameClearDecision.KEEP_AWAITING_TARGET_HOST,
                    HandoffFrameClearDecision.KEEP_AWAITING_FIRST_FRAME,
                    -> {
                        // 超时安全兜底，防止系统拒绝旋转或异常停帧导致静态交接图长期覆盖。
                        delay(900L)
                        if (syncPortraitHandoff.handoffFrame === syncPortraitHandoffEntry) {
                            syncPortraitHandoff.clear()
                        }
                    }
                    null -> Unit
                }
            }
            (syncPortraitHandoffFrame ?: portraitExitPreview(params) ?: params.outputHandoffFrame)?.let { frame ->
                Image(
                    bitmap = frame,
                    contentDescription = null,
                    contentScale = resolvePlayerHandoffContentScale(viewportAspectRatio),
                    modifier = Modifier
                        .playerOutputViewport(viewportAspectRatio, playerVideoSize)
                        .graphicsLayer {
                            val s = params.scaleProvider()
                            scaleX = if (params.effectiveFlippedHorizontal) -s else s
                            scaleY = if (params.effectiveFlippedVertical) -s else s
                            translationX = params.panXProvider()
                            translationY = params.panYProvider()
                        }
                        .then(
                            params.mediaSwitchMotionState?.let { switchState ->
                                Modifier.playerMediaSwitchLayer(
                                    state = switchState,
                                    surfaceTransformSupportedProvider = {
                                        params.useTextureSurface && !params.shouldUseAnime4kPipeline
                                    },
                                    reducedMotionProvider = params.reducedMotionProvider,
                                )
                            } ?: Modifier,
                        ),
                )
            }
            // HDR/杜比视界同窗切全屏重建 SurfaceView 期间，用缓存封面短暂垫底至新 Surface 首帧落画，消除黑闪。
            if (awaitingSurfaceRebuildFirstFrame && !params.hasCurrentOutputFrame && params.outputHandoffFrame == null) {
                val rebuildCoverUrl = currentVideoInfo?.pic?.takeIf { it.isNotBlank() }
                if (rebuildCoverUrl != null) {
                    com.android.purebilibili.core.ui.components.PageAwareAsyncImage(
                        model = rebuildCoverUrl,
                        contentDescription = null,
                        contentScale = resolvePlayerHandoffContentScale(viewportAspectRatio),
                        modifier = Modifier.playerOutputViewport(viewportAspectRatio, playerVideoSize),
                    )
                }
            }

            if (params.isPlayerSurfaceReady && params.shouldUseAnime4kPipeline) {
                VideoPlayerAnime4kSurfaceHost(
                    playerState = playerState,
                    anime4kConfig = params.anime4kConfig,
                    videoSizeState = params.videoSizeState,
                    effectiveFlippedHorizontal = params.effectiveFlippedHorizontal,
                    effectiveFlippedVertical = params.effectiveFlippedVertical,
                    displayScaleMode = viewportAspectRatio.toAnime4KDisplayScaleMode(),
                    sharedSurfaceVisible = params.sharedSurfaceVisible,
                    viewportWidthPx = viewportLayout.width,
                    viewportHeightPx = viewportLayout.height,
                    scaleProvider = params.scaleProvider,
                    panXProvider = params.panXProvider,
                    panYProvider = params.panYProvider,
                    currentSurfaceViewRef = params.currentAnime4kSurfaceViewRef,
                    onSurfaceViewRefChange = params.onAnime4kSurfaceViewRefChange,
                    onInputSurfaceChanged = params.onAnime4kInputSurfaceChanged,
                    onFirstFrameRendered = params.onAnime4kFirstFrameRendered,
                    onPipelineFailed = params.onAnime4kPipelineFailed,
                    onReleaseSurfaceView = params.onReleaseAnime4kSurfaceView,
                )
            }
        }
    }
}
