@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.feature.video.danmaku

import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.delay
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.android.purebilibili.core.store.ContentDisplayPreferences
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.adaptive.DeviceThermalBudgetState
import com.android.purebilibili.core.ui.adaptive.DeviceThermalTier
import com.android.purebilibili.core.ui.performance.LocalRuntimeVisualGuard
import com.android.purebilibili.core.util.prefersTextureVideoSurface
import com.android.purebilibili.danmaku.engine.DanmakuRefreshPreference
import com.android.purebilibili.danmaku.engine.DanmakuRenderLoad
import com.android.purebilibili.danmaku.engine.DanmakuRenderView
import com.android.purebilibili.danmaku.engine.PlaybackDisplayModeOverride
import com.android.purebilibili.danmaku.engine.findHostActivity
import com.android.purebilibili.danmaku.engine.pinnedDisplayRefreshRateHz
import com.android.purebilibili.danmaku.engine.playbackDisplayModeIdFor
import com.android.purebilibili.danmaku.engine.resolveDanmakuPlaybackRefreshRateHz
import com.android.purebilibili.danmaku.engine.resolveEffectiveUserDisplayModeId
import com.android.purebilibili.danmaku.engine.shouldLockDanmakuRefreshRate
import com.android.purebilibili.danmaku.engine.stabilizeVideoFrameRateHz
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal fun DanmakuRenderView.configureAsPassiveDanmakuOverlay() {
    // 原生视图不抢触摸；Compose 确认单击后通过 DanmakuManager.captureTap 做命中检测。
    isClickable = false
    isLongClickable = false
    isFocusable = false
    isFocusableInTouchMode = false
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    setRendererTouchable(false)
    setOnTouchListener { _, _ -> false }
}

/**
 * 判断弹幕视口是否覆盖了视频画面之外的留白区域（黑边）：
 * 独立 `DanmakuSurfaceView` 会挖空整个弹幕视口对应的窗口区域，若视口大于视频 `SurfaceView`
 * 实际绘制区，旋转或切后台/多任务切换时黑边位置会因无不透明视频面兜底而露出白色窗口底色。
 */
internal fun doesDanmakuViewportExposeLetterbox(
    viewportWidth: Int,
    viewportHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
    aspectRatio: com.android.purebilibili.feature.video.ui.components.VideoAspectRatio =
        com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.FIT,
): Boolean {
    if (aspectRatio == com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.FILL ||
        aspectRatio == com.android.purebilibili.feature.video.ui.components.VideoAspectRatio.STRETCH
    ) {
        return false
    }
    if (viewportWidth <= 0 || viewportHeight <= 0) return true
    if (videoWidth <= 0 || videoHeight <= 0) return true
    val viewportRatio = viewportWidth.toFloat() / viewportHeight.toFloat()
    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    val maxRatio = maxOf(viewportRatio, videoRatio)
    return kotlin.math.abs(viewportRatio - videoRatio) / maxRatio > 0.02f
}

/**
 * 判定弹幕层是否可以安全挂载到独立的媒体叠加 `SurfaceView`：
 * - 需 Android 11+ 的 `Surface.setFrameRate`，让独立弹幕层能提交 LTPO 帧率提示；
 * - Android 16+（API 36+，含 Android 17）的 HWUI Vulkan 管线下，后台线程 `Surface.lockHardwareCanvas()`
 *   在横竖屏切换触发 `SurfaceView.releaseSurfaces -> HardwareRenderer.destroy` 时与 RenderThread 存在
 *   `VulkanSurface::dequeueNativeBuffer` 并发崩溃风险（#1549 / #1639），且 Android 15+ 窗口绘制层
 *   `DanmakuView` 已支持 `View.setRequestedFrameRate`，因此 API 36+ 统一走窗口层 `DanmakuView`；
 * - 仅在主视频使用标准 `SurfaceView` 且未启用 Anime4K（其自身已占用 mediaOverlay Z 序）、
 *   未启用全屏氛围光、未覆盖视频外留白黑边、未处于 PiP、
 *   非 Android 13 Texture 兼容白名单设备时启用。
 */
internal fun shouldUseIndependentDanmakuSurface(
    useTextureVideoSurface: Boolean,
    anime4kActive: Boolean,
    isInPipMode: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT,
    preferCompatibleTextureSurface: Boolean = prefersTextureVideoSurface(),
    fullscreenAmbientGlowEnabled: Boolean = false,
    exposesLetterboxOutsideVideo: Boolean = false,
): Boolean {
    if (sdkInt < Build.VERSION_CODES.R) return false
    if (sdkInt >= Build.VERSION_CODES.BAKLAVA) return false
    if (useTextureVideoSurface || anime4kActive || isInPipMode ||
        fullscreenAmbientGlowEnabled || exposesLetterboxOutsideVideo
    ) return false
    if (preferCompatibleTextureSurface) return false
    return true
}

/**
 * 为弹幕渲染层解析 LTPO / SurfaceFlinger 帧率提示（Hz）：
 * - 暂停、隐藏或自动模式下弹幕空闲时返回 `0f`，撤销弹幕请求，显示模式交还系统；
 * - 热临界降到 `30f`；升温档位在 <=30fps 视频下对齐 `30f`、否则 `60f`；
 * - 正常播放按 [preference] 选择：自动按密度与持续掉帧调整，流畅优先最高档。
 */
internal fun resolveDanmakuTargetFrameRateHz(
    videoFrameRateHz: Float,
    playbackSpeed: Float,
    isPlaying: Boolean,
    thermalTier: DeviceThermalTier,
    pinnedDisplayRefreshRateHz: Float,
    preference: DanmakuRefreshPreference = DanmakuRefreshPreference.AUTO,
    sustainedJank: Boolean = false,
    renderLoad: DanmakuRenderLoad = DanmakuRenderLoad.ACTIVE,
    supports90Hz: Boolean = false,
): Float {
    if (renderLoad == DanmakuRenderLoad.IDLE && preference == DanmakuRefreshPreference.AUTO) return 0f
    if (!isPlaying || !pinnedDisplayRefreshRateHz.isFinite() || pinnedDisplayRefreshRateHz <= 1f) return 0f
    val safeSpeed = if (playbackSpeed.isFinite() && playbackSpeed > 0f) playbackSpeed else 1f
    val effectiveVideoFps = if (videoFrameRateHz.isFinite() && videoFrameRateHz > 1f) {
        (videoFrameRateHz * safeSpeed).coerceIn(1f, 240f)
    } else {
        0f
    }
    return when (thermalTier) {
        DeviceThermalTier.CRITICAL -> 30f
        DeviceThermalTier.ELEVATED -> if (effectiveVideoFps in 1f..31f) 30f else 60f
        DeviceThermalTier.NORMAL -> resolveDanmakuPlaybackRefreshRateHz(
            pinnedDisplayRefreshRateHz = pinnedDisplayRefreshRateHz,
            preference = preference,
            sustainedJank = sustainedJank,
            // 90Hz 只用于能均匀展示的片源（含 29.97fps），保留 24/60fps 在 120Hz 上的整数节奏。
            sparseDanmaku = renderLoad == DanmakuRenderLoad.SPARSE && effectiveVideoFps in 1f..90f &&
                kotlin.math.abs(90f / effectiveVideoFps - kotlin.math.round(90f / effectiveVideoFps)) < 0.02f,
            supports90Hz = supports90Hz,
        )
    }.coerceAtMost(pinnedDisplayRefreshRateHz)
}

private fun readPlayerVideoFrameRateHz(player: Player): Float {
    val decoderRate = (player as? ExoPlayer)?.videoFormat?.frameRate ?: 0f
    if (decoderRate.isFinite() && decoderRate > 1f) return decoderRate
    val groups = player.currentTracks.groups
    for (i in 0 until groups.size) {
        val group = groups[i]
        if (group.type != C.TRACK_TYPE_VIDEO || !group.isSelected) continue
        for (trackIndex in 0 until group.length) {
            if (!group.isTrackSelected(trackIndex)) continue
            val trackRate = group.getTrackFormat(trackIndex).frameRate
            if (trackRate.isFinite() && trackRate > 1f) return trackRate
        }
    }
    return 0f
}

@Composable
internal fun rememberDanmakuRefreshPreference(): DanmakuRefreshPreference? {
    val context = LocalContext.current
    val mode by remember(context) { ContentDisplayPreferences.danmakuRefreshMode(context) }
        .collectAsStateWithLifecycle(initialValue = null)
    return when (mode) {
        null -> null
        ContentDisplayPreferences.DANMAKU_REFRESH_POWER_SAVING -> DanmakuRefreshPreference.POWER_SAVING
        ContentDisplayPreferences.DANMAKU_REFRESH_SMOOTH -> DanmakuRefreshPreference.SMOOTH
        else -> DanmakuRefreshPreference.AUTO
    }
}

/** 屏幕切换或分辨率变化不会必然触发布局，按实际模式重新读取同分辨率可用档位。 */
@Composable
internal fun rememberPlaybackDisplayMode(view: View): Int {
    var modeId by remember(view) { mutableIntStateOf(view.display?.mode?.modeId ?: 0) }
    DisposableEffect(view) {
        val manager = view.context.getSystemService(DisplayManager::class.java)
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                val display = view.display ?: return
                if (display.displayId == displayId) modeId = display.mode.modeId
            }
        }
        manager?.registerDisplayListener(listener, null)
        modeId = view.display?.mode?.modeId ?: 0
        onDispose { manager?.unregisterDisplayListener(listener) }
    }
    return modeId
}

internal data class ScreenDisplayModeSelection(
    val loaded: Boolean,
    val modeId: Int,
)

/**
 * 设置流的首帧不能用 0 表示「还没读到」，否则自动模式和未加载无法区分。
 * 读到之后以设置为准；读到之前才暂时相信窗口上不是本次播放写上的模式。
 */
@Composable
internal fun rememberEffectiveUserDisplayModeId(): Int {
    val context = LocalContext.current
    val hostView = LocalView.current
    val selection by remember(context) {
        SettingsManager.getScreenDisplayModeId(context).map { modeId ->
            ScreenDisplayModeSelection(loaded = true, modeId = modeId)
        }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = ScreenDisplayModeSelection(loaded = false, modeId = 0),
    )
    val activity = hostView.context.findHostActivity()
    val windowModeId = activity?.window?.attributes?.preferredDisplayModeId ?: 0
    return resolveEffectiveUserDisplayModeId(
        settingsLoaded = selection.loaded,
        settingsModeId = selection.modeId,
        windowModeId = windowModeId,
        windowModeIsPlaybackOverride = activity != null &&
            PlaybackDisplayModeOverride.isPlaybackOverride(activity, windowModeId),
    )
}

internal const val DANMAKU_DISPLAY_MODE_PAUSE_RELEASE_DELAY_MS = 5_000L

internal data class DanmakuFrameRateLockTarget(
    val targetFrameRateHz: Float = 0f,
    val pinnedDisplayRefreshRateHz: Float = 0f,
) {
    val isActive: Boolean get() = targetFrameRateHz > 0f
}

internal data class DanmakuLockUpdateDecision(
    val immediateTarget: DanmakuFrameRateLockTarget,
    val shouldDelayRelease: Boolean,
)

/**
 * 将「弹幕自身实时帧率提示」与「窗口显示模式 / ExoPlayer 交接锁」解耦：
 * - 有正目标帧率时立刻更新锁，确保省电、热降级与切档即时生效；
 * - 退出、退后台、播完或用户手动锁模式时立刻释放；
 * - 普通暂停或短暂空场先保留锁 [DANMAKU_DISPLAY_MODE_PAUSE_RELEASE_DELAY_MS]，
 *   在短时间内恢复播放时避免反复释放并重锁显示模式与 ExoPlayer 帧率策略。
 */
internal fun resolveDanmakuFrameRateLockUpdate(
    previous: DanmakuFrameRateLockTarget,
    requestedTargetFrameRateHz: Float,
    requestedPinnedDisplayRefreshRateHz: Float,
    releaseImmediately: Boolean,
): DanmakuLockUpdateDecision {
    if (releaseImmediately) {
        return DanmakuLockUpdateDecision(
            immediateTarget = DanmakuFrameRateLockTarget(),
            shouldDelayRelease = false,
        )
    }
    if (requestedTargetFrameRateHz > 0f) {
        return DanmakuLockUpdateDecision(
            immediateTarget = DanmakuFrameRateLockTarget(
                targetFrameRateHz = requestedTargetFrameRateHz,
                pinnedDisplayRefreshRateHz = requestedPinnedDisplayRefreshRateHz,
            ),
            shouldDelayRelease = false,
        )
    }
    return if (previous.isActive) {
        DanmakuLockUpdateDecision(
            immediateTarget = previous,
            shouldDelayRelease = true,
        )
    } else {
        DanmakuLockUpdateDecision(
            immediateTarget = DanmakuFrameRateLockTarget(),
            shouldDelayRelease = false,
        )
    }
}

internal fun shouldReleaseDanmakuFrameRateLockImmediately(
    hasPlayer: Boolean,
    settingsLoaded: Boolean,
    effectiveUserLock: Int,
    hostStarted: Boolean,
    playbackState: Int,
): Boolean = !hasPlayer || !settingsLoaded || effectiveUserLock != 0 || !hostStarted ||
    playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE

@Composable
internal fun rememberHeldDanmakuFrameRateLock(
    player: Player?,
    hostView: View,
    activeTargetFrameRateHz: Float,
    pinnedDisplayRefreshRateHz: Float,
    effectiveUserLock: Int,
    releaseImmediately: Boolean,
): DanmakuFrameRateLockTarget {
    val activeDisplay = hostView.display
    val displayIdentity = activeDisplay?.let { display ->
        val mode = display.mode
        "${display.displayId}:${mode.physicalWidth}x${mode.physicalHeight}"
    }
    var held by remember(player, displayIdentity) { mutableStateOf(DanmakuFrameRateLockTarget()) }
    val decision = resolveDanmakuFrameRateLockUpdate(
        previous = held,
        requestedTargetFrameRateHz = activeTargetFrameRateHz,
        requestedPinnedDisplayRefreshRateHz = pinnedDisplayRefreshRateHz,
        releaseImmediately = releaseImmediately,
    )
    val effectiveHeld = decision.immediateTarget
    SideEffect {
        if (held != effectiveHeld) {
            held = effectiveHeld
        }
    }
    LaunchedEffect(player, displayIdentity, decision.shouldDelayRelease) {
        if (!decision.shouldDelayRelease) return@LaunchedEffect
        delay(DANMAKU_DISPLAY_MODE_PAUSE_RELEASE_DELAY_MS)
        held = DanmakuFrameRateLockTarget()
    }
    return effectiveHeld
}

/**
 * 正常播放按用户选择的刷新率档位提交，高帧率片源和热档位仍随视频帧率、倍速调整。
 * 监听播放器事件、解码器输入格式和热档，不逐帧轮询。
 * 弹幕正在投票时收回视频画面自己的片源帧率投票，避免 24fps 把整块屏幕拉回 24Hz。
 */
@Composable
internal fun rememberPlayerDanmakuTargetFrameRateHz(
    player: Player?,
    isPlaying: Boolean,
    videoSurfaceView: View? = null,
    danmakuRenderLoad: StateFlow<DanmakuRenderLoad>?,
): Float {
    val hostView = LocalView.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val hostStarted = lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val thermalTier by DeviceThermalBudgetState.tierFlow.collectAsStateWithLifecycle()
    val refreshPreference = rememberDanmakuRefreshPreference()
    val effectiveUserLock = rememberEffectiveUserDisplayModeId()
    val displayMode = if (isPlaying) rememberPlaybackDisplayMode(hostView) else null
    val pinnedDisplayRefreshRateHz = remember(hostView, displayMode, effectiveUserLock) {
        if (displayMode == null) 0f else hostView.pinnedDisplayRefreshRateHz(effectiveUserLock)
    }
    val auto = isPlaying && refreshPreference == DanmakuRefreshPreference.AUTO
    val supports90Hz = remember(hostView, displayMode, effectiveUserLock, auto) {
        auto && effectiveUserLock == 0 && pinnedDisplayRefreshRateHz > 91.5f &&
            hostView.playbackDisplayModeIdFor(90f, effectiveUserLock) != 0
    }
    val load = if (auto && danmakuRenderLoad != null) {
        key(danmakuRenderLoad) { danmakuRenderLoad.collectAsStateWithLifecycle().value }
    } else if (auto) DanmakuRenderLoad.IDLE else DanmakuRenderLoad.ACTIVE
    var videoFrameRateHz by remember(player) {
        mutableFloatStateOf(player?.let(::readPlayerVideoFrameRateHz) ?: 0f)
    }
    var playbackSpeed by remember(player) {
        mutableFloatStateOf(player?.playbackParameters?.speed ?: 1f)
    }
    var playbackState by remember(player) {
        mutableIntStateOf(player?.playbackState ?: Player.STATE_IDLE)
    }
    DisposableEffect(player) {
        if (player == null) return@DisposableEffect onDispose {}
        videoFrameRateHz = stabilizeVideoFrameRateHz(videoFrameRateHz, readPlayerVideoFrameRateHz(player))
        playbackSpeed = player.playbackParameters.speed
        playbackState = player.playbackState
        val listener = object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                videoFrameRateHz = stabilizeVideoFrameRateHz(videoFrameRateHz, readPlayerVideoFrameRateHz(player))
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoFrameRateHz = stabilizeVideoFrameRateHz(videoFrameRateHz, readPlayerVideoFrameRateHz(player))
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                playbackSpeed = playbackParameters.speed
            }

            override fun onPlaybackStateChanged(state: Int) {
                playbackState = state
                if (state == Player.STATE_READY) {
                    videoFrameRateHz = stabilizeVideoFrameRateHz(videoFrameRateHz, readPlayerVideoFrameRateHz(player))
                }
            }
        }
        val analytics = (player as? ExoPlayer)?.let { exoPlayer ->
            object : AnalyticsListener {
                override fun onVideoInputFormatChanged(
                    eventTime: AnalyticsListener.EventTime,
                    format: Format,
                    decoderReuseEvaluation: DecoderReuseEvaluation?,
                ) {
                    videoFrameRateHz = stabilizeVideoFrameRateHz(videoFrameRateHz, format.frameRate)
                }
            }.also(exoPlayer::addAnalyticsListener)
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            analytics?.let { (player as? ExoPlayer)?.removeAnalyticsListener(it) }
        }
    }
    val targetFrameRateHz = resolveDanmakuTargetFrameRateHz(
        videoFrameRateHz = videoFrameRateHz,
        playbackSpeed = playbackSpeed,
        isPlaying = isPlaying && refreshPreference != null,
        thermalTier = thermalTier,
        pinnedDisplayRefreshRateHz = pinnedDisplayRefreshRateHz,
        preference = refreshPreference ?: DanmakuRefreshPreference.AUTO,
        sustainedJank = auto && LocalRuntimeVisualGuard.current.value.downgraded,
        renderLoad = load,
        supports90Hz = supports90Hz,
    )
    val heldLock = rememberHeldDanmakuFrameRateLock(
        player = player,
        hostView = hostView,
        activeTargetFrameRateHz = targetFrameRateHz,
        pinnedDisplayRefreshRateHz = pinnedDisplayRefreshRateHz,
        effectiveUserLock = effectiveUserLock,
        releaseImmediately = shouldReleaseDanmakuFrameRateLockImmediately(
            hasPlayer = player != null,
            settingsLoaded = refreshPreference != null,
            effectiveUserLock = effectiveUserLock,
            hostStarted = hostStarted,
            playbackState = playbackState,
        ),
    )
    val videoSurface = videoSurfaceView as? SurfaceView
    PlayerVideoFrameRateHandoffEffect(
        player = player,
        surfaceView = videoSurface,
        holdVideoFrameRate = heldLock.isActive,
    )
    PlaybackDanmakuDisplayModeEffect(
        targetFrameRateHz = heldLock.targetFrameRateHz,
        pinnedDisplayRefreshRateHz = heldLock.pinnedDisplayRefreshRateHz,
        effectiveUserLock = effectiveUserLock,
    )
    return targetFrameRateHz
}

@Composable
internal fun PlaybackDanmakuDisplayModeEffect(
    targetFrameRateHz: Float,
    pinnedDisplayRefreshRateHz: Float,
    effectiveUserLock: Int,
) {
    val hostView = LocalView.current
    val displayModeOwner = remember { Any() }
    val hostActivity = hostView.context.findHostActivity()
    val displayModeId = if (
        effectiveUserLock == 0 &&
        shouldLockDanmakuRefreshRate(targetFrameRateHz, pinnedDisplayRefreshRateHz)
    ) {
        hostView.playbackDisplayModeIdFor(targetFrameRateHz, effectiveUserLock)
    } else {
        0
    }
    SideEffect {
        val activity = hostActivity ?: return@SideEffect
        if (effectiveUserLock != 0) {
            PlaybackDisplayModeOverride.abandon(activity)
        } else {
            PlaybackDisplayModeOverride.update(activity, displayModeOwner, displayModeId, targetFrameRateHz)
        }
    }
    DisposableEffect(displayModeOwner) {
        onDispose {
            hostView.context.findHostActivity()?.let { PlaybackDisplayModeOverride.clear(it, displayModeOwner) }
        }
    }
}

/**
 * 弹幕投票期间关掉 Media3 的片源帧率投票，并清掉已经写在视频 Surface 上的 24fps 锁定。
 * 多个弹幕宿主共用同一个播放器时按持有数交接，最后一个退出后再把投票交还视频。
 */
@Composable
internal fun PlayerVideoFrameRateHandoffEffect(
    player: Player?,
    surfaceView: SurfaceView?,
    holdVideoFrameRate: Boolean,
) {
    DisposableEffect(player, surfaceView, holdVideoFrameRate) {
        val exoPlayer = player as? ExoPlayer
        if (exoPlayer == null || !holdVideoFrameRate) {
            return@DisposableEffect onDispose {}
        }
        PlayerVideoFrameRateHandoff.acquire(exoPlayer, surfaceView)
        if (surfaceView == null) {
            return@DisposableEffect onDispose { PlayerVideoFrameRateHandoff.release(exoPlayer) }
        }
        val clearAgain = Runnable { clearDisplayedVideoFrameRate(surfaceView.holder.surface) }
        val callback = object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
                clearDisplayedVideoFrameRate(holder.surface)
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

            override fun surfaceDestroyed(holder: SurfaceHolder) = Unit
        }
        surfaceView.holder.addCallback(callback)
        // 关掉片源帧率投票的消息在渲染线程处理。晚一帧再清一次，避免清完又被写回 24fps。
        surfaceView.post(clearAgain)
        onDispose {
            surfaceView.removeCallbacks(clearAgain)
            surfaceView.holder.removeCallback(callback)
            PlayerVideoFrameRateHandoff.release(exoPlayer)
        }
    }
}

private object PlayerVideoFrameRateHandoff {
    private val holders = HashMap<ExoPlayer, Int>()

    fun acquire(player: ExoPlayer, surfaceView: SurfaceView?) {
        val next = (holders[player] ?: 0) + 1
        holders[player] = next
        if (next == 1) {
            player.setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
        }
        val surface = surfaceView?.holder?.surface ?: return
        clearDisplayedVideoFrameRate(surface)
    }

    fun release(player: ExoPlayer) {
        val next = (holders[player] ?: 0) - 1
        if (next <= 0) {
            holders.remove(player)
            player.setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS)
        } else {
            holders[player] = next
        }
    }
}

private fun clearDisplayedVideoFrameRate(surface: Surface) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !surface.isValid) return
    surface.setFrameRate(0f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
}
