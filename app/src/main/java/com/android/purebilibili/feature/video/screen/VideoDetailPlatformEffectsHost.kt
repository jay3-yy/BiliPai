package com.android.purebilibili.feature.video.screen

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.positionInWindow
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import com.android.purebilibili.core.util.resolveSafeAndroidPipRational
import com.android.purebilibili.core.util.trySetPictureInPictureParams
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.buildPipPlaybackRemoteActions
import com.android.purebilibili.feature.video.ui.section.shouldKeepVideoPlaybackAwake

internal fun buildVideoPictureInPictureParams(
    context: Context,
    player: Player?,
    bounds: Rect?,
    autoEnterEnabled: Boolean,
    seamlessResizeEnabled: Boolean,
): PictureInPictureParams {
    val videoWidth = player?.videoSize?.width ?: 0
    val videoHeight = player?.videoSize?.height ?: 0
    return PictureInPictureParams.Builder()
        .setAspectRatio(resolveSafeAndroidPipRational(videoWidth, videoHeight))
        .setActions(buildPipPlaybackRemoteActions(context, player))
        .apply {
            bounds?.takeUnless { it.isEmpty }?.let(::setSourceRectHint)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setAutoEnterEnabled(autoEnterEnabled)
                setSeamlessResizeEnabled(seamlessResizeEnabled)
            }
        }
        .build()
}

@Composable
internal fun Modifier.trackVideoDetailPipSourceBounds(
    videoPlayerBounds: MutableState<Rect?>,
    freezeProvider: () -> Boolean,
): Modifier = onSettledVideoPlayerPositioned(
    freezeProvider = freezeProvider,
) { coordinates ->
    val position = coordinates.positionInWindow()
    val size = coordinates.size
    if (size.width <= 0 || size.height <= 0) return@onSettledVideoPlayerPositioned
    val nextBounds = Rect(
        position.x.toInt(),
        position.y.toInt(),
        position.x.toInt() + size.width,
        position.y.toInt() + size.height,
    )
    if (!hasMeaningfulVideoPlayerBoundsChange(videoPlayerBounds.value, nextBounds)) {
        return@onSettledVideoPlayerPositioned
    }
    videoPlayerBounds.value = nextBounds
}

@Composable
internal fun VideoDetailPipParamsEffect(
    context: Context,
    activity: Activity?,
    playerBoundsProvider: () -> Rect?,
    pipModeEnabled: Boolean,
    player: Player?,
) {
    val ownerToken = remember { Any() }
    var playbackSignalTick by remember(player) { mutableIntStateOf(0) }
    var lastPipBounds by remember(player) { mutableStateOf<Rect?>(null) }
    var lastPipModeEnabled by remember(player) { mutableStateOf<Boolean?>(null) }
    var lastAutoEnterEnabled by remember(player) { mutableStateOf<Boolean?>(null) }
    var lastVideoSize by remember(player) { mutableStateOf<Pair<Int, Int>?>(null) }
    var lastPipUpdateElapsedMs by remember(player) { mutableLongStateOf(0L) }
    val latestPlayer by rememberUpdatedState(player)
    val latestPlayerBoundsProvider by rememberUpdatedState(playerBoundsProvider)
    val supportsPip = remember(activity) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            activity?.packageManager?.hasSystemFeature(
                android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE
            ) == true
    }

    // 统一监听播放状态、视频尺寸与视口边界：Activity.setPictureInPictureParams 为整包替换，
    // 禁止用仅含 autoEnterEnabled 的空 Builder 局部写入导致 sourceRectHint/比例/远程控制按钮丢失。
    DisposableEffect(activity, player, pipModeEnabled) {
        val mini = MiniPlayerManager.getInstance(context)
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playbackSignalTick++
            }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                playbackSignalTick++
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                playbackSignalTick++
            }
        }
        player?.addListener(listener)
        if (!pipModeEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsPip && activity != null) {
            lastAutoEnterEnabled = false
            activity.trySetPictureInPictureParams(
                buildVideoPictureInPictureParams(
                    context = context,
                    player = player,
                    bounds = latestPlayerBoundsProvider(),
                    autoEnterEnabled = false,
                    seamlessResizeEnabled = false,
                )
            )
        }
        onDispose {
            player?.removeListener(listener)
            mini.clearActiveVideoSourceBounds(ownerToken)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsPip && activity != null) {
                activity.trySetPictureInPictureParams(
                    PictureInPictureParams.Builder()
                        .setAutoEnterEnabled(false)
                        .build()
                )
            }
        }
    }

    LaunchedEffect(activity, player, pipModeEnabled) {
        if (!pipModeEnabled || !supportsPip || activity == null) return@LaunchedEffect
        val mini = MiniPlayerManager.getInstance(context)
        // 布局回调只更新画中画来源区域，详情根组件无需订阅几何变化。
        snapshotFlow {
            playbackSignalTick to latestPlayerBoundsProvider()?.let(::Rect)
        }.collect { (_, bounds) ->
            mini.updateActiveVideoSourceBounds(ownerToken, bounds)
            val currentPlayer = latestPlayer
            val autoEnterEnabled = pipModeEnabled && currentPlayer?.isPlaying == true && mini.shouldEnterPip()
            val currentVideoSize = (currentPlayer?.videoSize?.width ?: 0) to (currentPlayer?.videoSize?.height ?: 0)
            val modeChanged = lastPipModeEnabled == null || lastPipModeEnabled != pipModeEnabled
            val playbackStateChanged = lastAutoEnterEnabled != autoEnterEnabled || lastVideoSize != currentVideoSize
            val initialBoundsAcquired = lastPipBounds == null && bounds != null && !bounds.isEmpty
            val boundsChanged = hasMeaningfulVideoPlayerBoundsChange(lastPipBounds, bounds)
            val now = android.os.SystemClock.elapsedRealtime()
            if (!shouldApplyPipParamsUpdate(
                    pipModeEnabled = pipModeEnabled,
                    modeChanged = modeChanged,
                    boundsChanged = boundsChanged,
                    elapsedSinceLastUpdateMs = now - lastPipUpdateElapsedMs,
                    playbackStateChanged = playbackStateChanged,
                    initialBoundsAcquired = initialBoundsAcquired,
                )
            ) return@collect

            lastPipBounds = bounds?.let(::Rect)
            lastPipModeEnabled = pipModeEnabled
            lastAutoEnterEnabled = autoEnterEnabled
            lastVideoSize = currentVideoSize
            lastPipUpdateElapsedMs = now
            val params = buildVideoPictureInPictureParams(
                context = context,
                player = currentPlayer,
                bounds = bounds,
                autoEnterEnabled = autoEnterEnabled,
                seamlessResizeEnabled = true,
            )
            activity.trySetPictureInPictureParams(params)
        }
    }
}

/** 播放及缓冲保留常亮，暂停、结束和空闲立即释放常亮资格。 */
@Composable
internal fun rememberVideoPlaybackKeepAwake(player: Player): Boolean {
    val shouldKeepAwake by produceState(
        initialValue = shouldKeepVideoPlaybackAwake(
            playWhenReady = player.playWhenReady,
            isPlaying = player.isPlaying,
            playbackState = player.playbackState,
        ),
        key1 = player,
    ) {
        fun update() {
            value = shouldKeepVideoPlaybackAwake(
                playWhenReady = player.playWhenReady,
                isPlaying = player.isPlaying,
                playbackState = player.playbackState,
            )
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = update()
            override fun onPlaybackStateChanged(playbackState: Int) = update()
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = update()
        }
        player.addListener(listener)
        update()
        awaitDispose { player.removeListener(listener) }
    }
    return shouldKeepAwake
}

/**
 * 按 Window 维度以租约（引用计数）协调 FLAG_KEEP_SCREEN_ON。
 * 多个播放页面或覆盖层在转场重叠时各自持有独立 token：
 * 只要仍有任一活跃租约就不清标志，最后一个租约释放时立刻清标志，避免后退场误清先入场或残留常亮。
 */
internal class WindowKeepScreenOnCoordinator<W : Any>(
    private val addFlag: (W) -> Unit,
    private val clearFlag: (W) -> Unit,
) {
    private val activeLeases = java.util.WeakHashMap<W, MutableSet<Any>>()

    fun acquire(window: W, token: Any) {
        val leases = activeLeases.getOrPut(window) { LinkedHashSet() }
        val wasEmpty = leases.isEmpty()
        leases.add(token)
        if (wasEmpty) {
            addFlag(window)
        }
    }

    fun release(window: W, token: Any) {
        val leases = activeLeases[window] ?: return
        if (!leases.remove(token)) return
        if (leases.isEmpty()) {
            activeLeases.remove(window)
            clearFlag(window)
        }
    }

    fun hasActiveLeases(window: W): Boolean =
        activeLeases[window]?.isNotEmpty() == true

    fun clearIfIdle(window: W) {
        if (!hasActiveLeases(window)) {
            clearFlag(window)
        }
    }
}

internal val AppWindowKeepScreenOnCoordinator = WindowKeepScreenOnCoordinator<Window>(
    addFlag = { it.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) },
    clearFlag = { it.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) },
)

@Composable
internal fun WindowKeepScreenOnEffect(
    window: Window?,
    keepAwake: Boolean,
) {
    val leaseToken = remember { Any() }
    DisposableEffect(window, keepAwake) {
        if (window != null && keepAwake) {
            AppWindowKeepScreenOnCoordinator.acquire(window, leaseToken)
        }
        onDispose {
            if (window != null && keepAwake) {
                AppWindowKeepScreenOnCoordinator.release(window, leaseToken)
            }
        }
    }
}

@Composable
internal fun VideoDetailKeepScreenOnEffect(
    window: Window?,
    player: Player,
    enabled: Boolean = true,
) {
    val shouldKeepAwake = enabled && rememberVideoPlaybackKeepAwake(player)
    WindowKeepScreenOnEffect(
        window = window,
        keepAwake = shouldKeepAwake,
    )
}

@Composable
internal fun VideoDetailSystemBarsEffect(
    view: View,
    window: Window?,
    insetsController: WindowInsetsControllerCompat?,
    isScreenActive: Boolean,
    spec: VideoDetailSystemBarsApplySpec,
    reapplyGeneration: Int = 0,
    playerBackdropDarkIcons: State<Boolean>? = null,
) {
    // The generation re-commits the same policy after a cancelled return or a retained route
    // becomes topmost again.
    val darkIcons = playerBackdropDarkIcons?.value == true
    val effectiveSpec = remember(spec, reapplyGeneration, darkIcons) {
        if (darkIcons) spec.copy(lightStatusBars = true) else spec
    }
    SideEffect {
        if (view.isInEditMode || !isScreenActive || window == null || insetsController == null) return@SideEffect
        applyVideoDetailSystemBarsSpec(window, insetsController, effectiveSpec)
    }
}
