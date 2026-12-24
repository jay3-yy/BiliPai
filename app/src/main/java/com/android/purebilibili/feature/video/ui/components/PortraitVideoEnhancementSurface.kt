@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.plugin.BuiltinPluginIds

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.Surface
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.PluginManager
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.anime4k.*
import com.android.purebilibili.feature.anime4k.gl.Anime4KDisplayScaleMode
import com.android.purebilibili.feature.anime4k.gl.Anime4KGLSurfaceView
import com.android.purebilibili.plugin.sdk.Anime4KConfig
import com.android.purebilibili.plugin.sdk.Anime4KPreset
import com.android.purebilibili.plugin.sdk.VideoEnhancementAlgorithm
import com.android.purebilibili.plugin.sdk.VideoEnhancementPluginApi
import com.android.purebilibili.feature.video.ui.section.LocalSharedDetailPlayerView
import com.android.purebilibili.feature.video.ui.section.SharedDetailPlayerViewParams
import com.android.purebilibili.feature.video.ui.section.VideoOutputRouter
import com.android.purebilibili.feature.video.ui.section.shouldReuseExistingPortraitSurfaceFrame
import com.android.purebilibili.feature.video.util.captureSurfaceViewBitmap
import com.android.purebilibili.feature.video.util.captureVideoScreenshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A shared player owns the output surfaces across pages and accepts frames for the selected media. */
@Stable
internal class PortraitVideoEnhancementSession internal constructor(
    internal val player: ExoPlayer,
    entryMediaIds: Set<String>,
) {
    var available by mutableStateOf(false)
        internal set
    var enabled by mutableStateOf(false)
        internal set
    var config by mutableStateOf(Anime4KConfig())
        internal set
    var bypassReason by mutableStateOf(Anime4KBypassReason.DISABLED)
        internal set
    internal var requested by mutableStateOf<Boolean?>(null)
    internal var failed by mutableStateOf(false)
    internal var usePipeline by mutableStateOf(false)
    internal var inputSurface by mutableStateOf<Surface?>(null)
    internal var firstFrame by mutableStateOf(false)
    internal var nativeFirstFrame by mutableStateOf(false)
    private var expectedMediaIds = entryMediaIds
    private var mediaStartTimeMs = 0L
    internal var nativeView by mutableStateOf<PlayerView?>(null)
    internal var glView by mutableStateOf<Anime4KGLSurfaceView?>(null)
    internal var videoSize by mutableStateOf(VideoSize.UNKNOWN)
    internal val router = VideoOutputRouter(player)
    internal var changeEnabled: (Boolean) -> Unit = {}
    internal var plugin: VideoEnhancementPluginApi? = null
    val pipelineActive: Boolean get() = usePipeline && inputSurface != null
    // GL 首帧属于输出面，当前媒体首帧由解码回调单独确认。
    val hasRenderedOutputFrame: Boolean
        get() = if (pipelineActive) firstFrame else nativeFirstFrame

    /** Arm the output before switching the player, including reloads with the same media ID. */
    fun expectFrameFor(mediaId: String?) {
        expectedMediaIds = if (mediaId == null) emptySet() else setOf(mediaId)
        mediaStartTimeMs = SystemClock.elapsedRealtime()
        nativeFirstFrame = false
    }

    internal fun matchesExpectedMedia(mediaId: String?): Boolean =
        mediaId != null && mediaId in expectedMediaIds

    internal fun onFrameRendered(mediaId: String, output: Any, renderTimeMs: Long): Boolean {
        if (mediaId !in expectedMediaIds || renderTimeMs < mediaStartTimeMs) return false
        if (!pipelineActive && output !== inputSurface && nativeView?.player === player) {
            nativeFirstFrame = true
        }
        return true
    }

    fun setEnabled(value: Boolean) = changeEnabled(value)
    fun setAlgorithm(value: VideoEnhancementAlgorithm) {
        failed = false
        plugin?.setAlgorithm(value)
    }
    fun setPreset(value: Anime4KPreset) {
        failed = false
        plugin?.setPreset(value)
    }
    fun setFsrSharpness(value: Float) { plugin?.setFsrSharpness(value) }

    /** Read the visible GL output, not the detached PlayerView's stale decoder surface. */
    suspend fun captureScreenshot(width: Int, height: Int): Bitmap? = withContext(Dispatchers.Main.immediate) {
        if (pipelineActive) {
            val view = glView ?: return@withContext null
            if (!firstFrame || !view.holder.surface.isValid) return@withContext null
            captureSurfaceViewBitmap(view, view.width.coerceAtLeast(1), view.height.coerceAtLeast(1))
        } else {
            nativeView?.let { captureVideoScreenshot(it, width, height) }
        }
    }
}

@Composable
internal fun rememberPortraitVideoEnhancementSession(
    player: ExoPlayer,
    mediaIdentity: Any,
    entryMediaIds: Set<String>,
    requiresHdrSurfaceOutput: Boolean,
    isInPipMode: Boolean = false,
    isAudioOnly: Boolean = false,
    onMatchingMediaFrame: () -> Unit,
): PortraitVideoEnhancementSession {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateAsState()
    val started = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val scope = rememberCoroutineScope()
    val session = remember(player) { PortraitVideoEnhancementSession(player, entryMediaIds) }
    val latestOnMatchingMediaFrame by rememberUpdatedState(onMatchingMediaFrame)
    var lastIdentity by remember(session) { mutableStateOf(mediaIdentity) }
    LaunchedEffect(session, mediaIdentity) {
        if (lastIdentity != mediaIdentity) {
            lastIdentity = mediaIdentity
            session.failed = false
            session.requested = null
        }
    }
    val plugins by PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    val info = plugins.firstOrNull { it.plugin.id == BuiltinPluginIds.VIDEO_ENHANCEMENT }
    val plugin = PluginManager.getPlugin(VideoEnhancementPluginApi::class)
    val config = if (plugin != null) plugin.configState.collectAsStateWithLifecycle().value else Anime4KConfig()
    val glesAvailable = remember(context) { isAnime4KGles3Available(context) }
    var inputFormat by remember(player) { mutableStateOf(player.videoFormat) }
    DisposableEffect(session) {
        val frameListener = object : AnalyticsListener {
            private val window = Timeline.Window()

            override fun onRenderedFirstFrame(
                eventTime: AnalyticsListener.EventTime,
                output: Any,
                renderTimeMs: Long,
            ) {
                if (eventTime.windowIndex in 0 until eventTime.timeline.windowCount) {
                    val mediaId = eventTime.timeline.getWindow(eventTime.windowIndex, window).mediaItem.mediaId
                    if (session.onFrameRendered(mediaId, output, renderTimeMs)) latestOnMatchingMediaFrame()
                }
            }
        }
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) { session.videoSize = videoSize }
            override fun onEvents(player: Player, events: Player.Events) {
                inputFormat = session.player.videoFormat
            }
        }
        session.videoSize = player.videoSize
        player.addAnalyticsListener(frameListener)
        player.addListener(listener)
        onDispose {
            player.removeAnalyticsListener(frameListener)
            player.removeListener(listener)
            session.usePipeline = false
            session.router.release()
            session.nativeView?.takeIf { it.player === player }?.player = null
            session.inputSurface = null
            session.glView = null
        }
    }
    val requested = session.requested ?: resolveInitialVideoEnhancementEnabled(info?.enabled == true, config)
    val enabled = info?.enabled == true && requested
    val decision = resolveAnime4KOutputDecision(
        pluginEnabled = enabled,
        glAvailable = glesAvailable && !session.failed,
        colorTransfer = if (requiresHdrSurfaceOutput) C.COLOR_TRANSFER_ST2084 else inputFormat?.colorInfo?.colorTransfer ?: 0,
        sampleMimeType = inputFormat?.sampleMimeType,
        isInPipMode = isInPipMode,
        isAudioOnly = isAudioOnly,
        hostLifecycleStarted = started,
    )
    val available = plugin != null && glesAvailable && !session.failed &&
        !requiresHdrSurfaceOutput && !isAnime4kHdrOrDolbyVision(
            inputFormat?.colorInfo?.colorTransfer ?: 0, inputFormat?.sampleMimeType,
        ) && !isInPipMode && !isAudioOnly
    SideEffect {
        session.config = config
        session.plugin = plugin
        session.enabled = enabled
        session.available = available
        session.bypassReason = decision.bypassReason
        session.usePipeline = decision.shouldUsePipeline
        session.changeEnabled = { value ->
            session.requested = value
            session.failed = false
            scope.launch {
                if (value && info?.enabled != true) PluginManager.setEnabled(BuiltinPluginIds.VIDEO_ENHANCEMENT, true)
                plugin?.rememberCurrentVideoEnabled(value)
            }
        }
    }
    LaunchedEffect(session, session.nativeView, session.inputSurface, session.usePipeline, started) {
        val view = session.nativeView
        if (session.pipelineActive) session.nativeFirstFrame = false
        if (!session.pipelineActive && view != null && view.player !== player) {
            session.nativeFirstFrame = false
            view.player = player
        }
        session.router.update(view, session.inputSurface, true, session.usePipeline)
    }
    LaunchedEffect(session, session.glView, session.usePipeline, started) {
        session.glView?.let { if (session.usePipeline && started) it.onResume() else it.onPause() }
    }
    com.android.purebilibili.core.ui.performance.VideoSurfaceFrameRateEffect(
        player = player,
        surfaceView = session.glView,
        active = session.pipelineActive && started,
    )
    LaunchedEffect(session, session.pipelineActive) {
        if (!session.pipelineActive) return@LaunchedEffect
        var startedAt: Long? = null
        while (isActive && !session.firstFrame) {
            delay(120L)
            if (!player.playWhenReady || player.mediaItemCount == 0) {
                startedAt = null
                continue
            }
            val now = android.os.SystemClock.elapsedRealtime()
            val beginning = startedAt ?: now.also { startedAt = it }
            if (shouldFallbackAnime4KBeforeFirstFrame(true, session.inputSurface != null,
                    session.firstFrame, player.playWhenReady, player.mediaItemCount, now - beginning)) {
                session.failed = true
                break
            }
        }
    }
    return session
}

/** Only the video output branch; viewport, gestures, danmaku and paging stay with the host. */
@Composable
internal fun PortraitVideoEnhancementSurface(
    session: PortraitVideoEnhancementSession,
    preferTexture: Boolean,
    resizeMode: Int,
    keepScreenOn: Boolean,
    flippedHorizontal: Boolean,
    flippedVertical: Boolean,
    onPlayerViewChanged: (PlayerView?) -> Unit,
    modifier: Modifier = Modifier,
    surfaceVisible: Boolean = true,
    contentAspectRatio: Float = 0f,
) {
    val latestViewChanged by rememberUpdatedState(onPlayerViewChanged)
    val scaleMode = when (resizeMode) {
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> Anime4KDisplayScaleMode.STRETCH
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> Anime4KDisplayScaleMode.CROP
        else -> Anime4KDisplayScaleMode.FIT
    }
    com.android.purebilibili.core.ui.foldable.ReportActiveFoldableSurfaceView(
        active = !preferTexture || session.usePipeline,
    )
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val expectedWidth = containerSize.width
    val expectedHeight = containerSize.height
    val sharedDetailPlayerView = LocalSharedDetailPlayerView.current
    val lastViewportRefreshState = remember { arrayOfNulls<Any>(7) }
    val nativeModifier = Modifier.fillMaxSize().graphicsLayer {
        scaleX = if (flippedHorizontal) -1f else 1f
        scaleY = if (flippedVertical) -1f else 1f
    }
    val onUpdateNativeView: (PlayerView) -> Unit = { view ->
        session.nativeView = view
        latestViewChanged(view)
        view.alpha = 1f
        view.videoSurfaceView?.alpha = 1f
        view.setKeepContentOnPlayerReset(true)
        if (!session.pipelineActive) {
            if (shouldReuseExistingPortraitSurfaceFrame(
                    viewPlayer = view.player,
                    targetPlayer = session.player,
                    matchesCurrentMedia = session.matchesExpectedMedia(session.player.currentMediaItem?.mediaId) &&
                        session.player.videoSize.width > 0 &&
                        session.player.videoSize.height > 0,
                )
            ) {
                // 原地迁移已出画的共享 PlayerView：直接标记首帧就绪，不闪回静态封面。
                session.nativeFirstFrame = true
            } else if (view.player !== session.player) {
                session.nativeFirstFrame = false
                view.player = session.player
            }
        }
        view.keepScreenOn = keepScreenOn
        // 原生布局完成及视频格式变化都需要恢复视口；仅在实际参数变化时调度刷新，
        // 避免父级重组每帧重复触发 PlayerView 重排。
        val videoWidth = session.videoSize.width
        val videoHeight = session.videoSize.height
        val frameAspect = contentAspectRatio.takeIf { it.isFinite() && it > 0f }
        if (lastViewportRefreshState[0] !== view ||
            lastViewportRefreshState[1] != resizeMode ||
            lastViewportRefreshState[2] != videoWidth ||
            lastViewportRefreshState[3] != videoHeight ||
            lastViewportRefreshState[4] != expectedWidth ||
            lastViewportRefreshState[5] != expectedHeight ||
            lastViewportRefreshState[6] != frameAspect
        ) {
            lastViewportRefreshState[0] = view
            lastViewportRefreshState[1] = resizeMode
            lastViewportRefreshState[2] = videoWidth
            lastViewportRefreshState[3] = videoHeight
            lastViewportRefreshState[4] = expectedWidth
            lastViewportRefreshState[5] = expectedHeight
            lastViewportRefreshState[6] = frameAspect
            if (frameAspect != null &&
                resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT
            ) {
                view.findViewById<AspectRatioFrameLayout>(
                    androidx.media3.ui.R.id.exo_content_frame,
                )?.setAspectRatio(frameAspect)
            }
            schedulePlayerViewViewportRefresh(
                playerView = view,
                resizeMode = resizeMode,
                expectedWidth = expectedWidth,
                expectedHeight = expectedHeight,
                videoWidth = videoWidth,
                videoHeight = videoHeight,
            )
        }
        val shouldHideNative = !surfaceVisible || (session.pipelineActive && session.firstFrame)
        val targetVisibility = if (shouldHideNative) View.INVISIBLE else View.VISIBLE
        if (view.visibility != targetVisibility) {
            view.visibility = targetVisibility
        }
    }
    val onResetNativeView: (PlayerView) -> Unit = { view ->
        lastViewportRefreshState.fill(null)
        cancelPlayerViewViewportRefresh(view)
    }
    val onReleaseNativeView: (PlayerView) -> Unit = { view ->
        lastViewportRefreshState.fill(null)
        cancelPlayerViewViewportRefresh(view)
        if (session.nativeView === view) {
            session.nativeFirstFrame = false
            session.nativeView = null
            latestViewChanged(null)
        }
    }
    Box(modifier.onSizeChanged { containerSize = it }) {
        if (sharedDetailPlayerView != null) {
            sharedDetailPlayerView(
                SharedDetailPlayerViewParams(
                    useTextureSurface = preferTexture,
                    modifier = nativeModifier,
                    onFactoryCreated = { view ->
                        session.nativeFirstFrame = false
                        session.nativeView = view
                        latestViewChanged(view)
                        view.player = if (!session.pipelineActive) session.player else null
                        view.setKeepContentOnPlayerReset(true)
                    },
                    onUpdate = onUpdateNativeView,
                    onReset = onResetNativeView,
                    onRelease = onReleaseNativeView,
                )
            )
        } else key(session.player, preferTexture) {
            AndroidView(
                factory = { ctx ->
                    val view = if (preferTexture) LayoutInflater.from(ctx)
                        .inflate(R.layout.view_player_texture, null, false) as PlayerView else PlayerView(ctx)
                    view.apply {
                        setEnableComposeSurfaceSyncWorkaround(true)
                        session.nativeFirstFrame = false
                        session.nativeView = this
                        latestViewChanged(this)
                        player = if (!session.pipelineActive) session.player else null
                        useController = false
                        setKeepContentOnPlayerReset(true)
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    }
                },
                // 跨页通过 movableContentOf 迁移同一 PlayerView 时保留底层播放器绑定，避免切页重建 Surface。
                onReset = onResetNativeView,
                update = onUpdateNativeView,
                onRelease = { view ->
                    onReleaseNativeView(view)
                    view.player = null
                },
                modifier = nativeModifier,
            )
        }
        if (session.usePipeline) key(session) {
            AndroidView(
                factory = { ctx ->
                    Anime4KGLSurfaceView(ctx, initialConfig = session.config).apply {
                        session.firstFrame = false
                        session.glView = this
                        onInputSurfaceChanged = { surface ->
                            if (session.glView === this) {
                                session.inputSurface = surface
                                if (surface == null) session.firstFrame = false
                            }
                        }
                        this.onFirstFrameRendered = {
                            if (session.glView === this) {
                                session.firstFrame = true
                            }
                        }
                        onPipelineError = { error ->
                            if (session.glView === this) {
                                Logger.e("PortraitEnhancement", "GL output failed; restoring native output", error)
                                session.failed = true
                            }
                        }
                    }
                },
                update = { view ->
                    view.updateConfig(session.config)
                    view.updateInputSize(session.videoSize.width, session.videoSize.height)
                    view.updateFlip(flippedHorizontal, flippedVertical)
                    view.updateDisplayScaleMode(scaleMode)
                },
                onRelease = { view ->
                    view.onInputSurfaceChanged = {}
                    view.onFirstFrameRendered = {}
                    view.onPipelineError = {}
                    if (session.glView === view) {
                        session.router.update(session.nativeView, null, true, false)
                        session.glView = null
                        session.inputSurface = null
                        session.firstFrame = false
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
