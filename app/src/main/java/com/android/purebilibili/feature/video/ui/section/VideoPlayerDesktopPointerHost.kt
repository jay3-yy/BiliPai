package com.android.purebilibili.feature.video.ui.section

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import com.android.purebilibili.core.ui.adaptive.isSecondaryOrStylusActionPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.player.KEYBOARD_SEEK_SHORT_STEP_MS
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

internal sealed interface PlayerScrollWheelAction {
    data object VolumeUp : PlayerScrollWheelAction
    data object VolumeDown : PlayerScrollWheelAction
    data class SeekRelative(val deltaMs: Long) : PlayerScrollWheelAction
}

internal fun resolveVideoPlayerScrollWheelAction(
    scrollDeltaX: Float,
    scrollDeltaY: Float,
    isShiftPressed: Boolean,
    isFullscreen: Boolean,
    isScreenLocked: Boolean,
    isInPipMode: Boolean,
    hasActiveSidePanelOrComposer: Boolean,
    seekStepMs: Long = KEYBOARD_SEEK_SHORT_STEP_MS,
    allowSeek: Boolean = true,
): PlayerScrollWheelAction? {
    if (!isFullscreen || isScreenLocked || isInPipMode || hasActiveSidePanelOrComposer) return null
    val absX = abs(scrollDeltaX)
    val absY = abs(scrollDeltaY)
    if (absX < 0.01f && absY < 0.01f) return null
    if (absX > absY) {
        if (!allowSeek) return null
        return if (scrollDeltaX > 0f) {
            PlayerScrollWheelAction.SeekRelative(seekStepMs)
        } else {
            PlayerScrollWheelAction.SeekRelative(-seekStepMs)
        }
    }
    if (isShiftPressed) {
        if (!allowSeek) return null
        return if (scrollDeltaY > 0f) {
            PlayerScrollWheelAction.SeekRelative(-seekStepMs)
        } else {
            PlayerScrollWheelAction.SeekRelative(seekStepMs)
        }
    }
    // Compose Android scrollDelta.y: negative = wheel scrolled up (raise volume), positive = scrolled down.
    return if (scrollDeltaY < 0f) {
        PlayerScrollWheelAction.VolumeUp
    } else {
        PlayerScrollWheelAction.VolumeDown
    }
}

internal const val SCROLL_WHEEL_STEP_THRESHOLD = 0.95f
internal const val SCROLL_WHEEL_ACCUMULATOR_RESET_MS = 250L

/**
 * 合并触控板双指轻滑与无极滚轮的细粒度 `scrollDelta`，避免微小帧增量连续触发整档音量或 5s 跳转。
 * 标准鼠标滚轮单格（±1.0f）仍会立即响应，不会引入滞后。
 */
internal class ScrollWheelStepAccumulator(
    private val threshold: Float = SCROLL_WHEEL_STEP_THRESHOLD,
    private val resetTimeoutMs: Long = SCROLL_WHEEL_ACCUMULATOR_RESET_MS,
) {
    private var accumulatedX = 0f
    private var accumulatedY = 0f
    private var lastShiftPressed = false
    private var lastEventTimeMs = 0L

    fun reset() {
        accumulatedX = 0f
        accumulatedY = 0f
        lastEventTimeMs = 0L
    }

    fun consume(
        scrollDeltaX: Float,
        scrollDeltaY: Float,
        isShiftPressed: Boolean,
        eventTimeMs: Long,
        isFullscreen: Boolean,
        isScreenLocked: Boolean,
        isInPipMode: Boolean,
        hasActiveSidePanelOrComposer: Boolean,
        seekStepMs: Long = KEYBOARD_SEEK_SHORT_STEP_MS,
        allowSeek: Boolean = true,
    ): PlayerScrollWheelAction? {
        if (!isFullscreen || isScreenLocked || isInPipMode || hasActiveSidePanelOrComposer) {
            reset()
            return null
        }
        val elapsed = eventTimeMs - lastEventTimeMs
        if (lastEventTimeMs > 0L && (elapsed < 0L || elapsed > resetTimeoutMs)) {
            accumulatedX = 0f
            accumulatedY = 0f
        }
        if (lastShiftPressed != isShiftPressed) {
            accumulatedX = 0f
            accumulatedY = 0f
            lastShiftPressed = isShiftPressed
        }
        lastEventTimeMs = eventTimeMs

        val absX = abs(scrollDeltaX)
        val absY = abs(scrollDeltaY)
        if (absX < 0.01f && absY < 0.01f) return null

        val useHorizontal = absX > absY
        if (useHorizontal) {
            accumulatedY = 0f
            if ((accumulatedX > 0f && scrollDeltaX < 0f) || (accumulatedX < 0f && scrollDeltaX > 0f)) {
                accumulatedX = 0f
            }
            accumulatedX += scrollDeltaX
            if (abs(accumulatedX) < threshold) return null
            val step = if (accumulatedX > 0f) threshold else -threshold
            accumulatedX = if (abs(scrollDeltaX) >= threshold) 0f else accumulatedX - step
            return resolveVideoPlayerScrollWheelAction(
                scrollDeltaX = step,
                scrollDeltaY = 0f,
                isShiftPressed = isShiftPressed,
                isFullscreen = isFullscreen,
                isScreenLocked = isScreenLocked,
                isInPipMode = isInPipMode,
                hasActiveSidePanelOrComposer = hasActiveSidePanelOrComposer,
                seekStepMs = seekStepMs,
                allowSeek = allowSeek,
            )
        } else {
            accumulatedX = 0f
            if ((accumulatedY > 0f && scrollDeltaY < 0f) || (accumulatedY < 0f && scrollDeltaY > 0f)) {
                accumulatedY = 0f
            }
            accumulatedY += scrollDeltaY
            if (abs(accumulatedY) < threshold) return null
            val step = if (accumulatedY > 0f) threshold else -threshold
            accumulatedY = if (abs(scrollDeltaY) >= threshold) 0f else accumulatedY - step
            return resolveVideoPlayerScrollWheelAction(
                scrollDeltaX = 0f,
                scrollDeltaY = step,
                isShiftPressed = isShiftPressed,
                isFullscreen = isFullscreen,
                isScreenLocked = isScreenLocked,
                isInPipMode = isInPipMode,
                hasActiveSidePanelOrComposer = hasActiveSidePanelOrComposer,
                seekStepMs = seekStepMs,
                allowSeek = allowSeek,
            )
        }
    }
}

internal fun shouldWakeControlsOnDesktopHoverMove(
    controlsVisible: Boolean,
    isInPipMode: Boolean,
    isScreenLocked: Boolean,
    hasActiveSidePanelOrComposer: Boolean,
    distancePx: Float,
    elapsedSinceLastWakeMs: Long,
    minDistancePx: Float = 6f,
    minIntervalMs: Long = 250L,
): Boolean {
    if (controlsVisible || isInPipMode || isScreenLocked || hasActiveSidePanelOrComposer) return false
    return distancePx >= minDistancePx && elapsedSinceLastWakeMs >= minIntervalMs
}

@Stable
internal class VideoPlayerDesktopPointerState {
    var contextMenuVisible by mutableStateOf(false)
    var contextMenuOffset by mutableStateOf(DpOffset.Zero)
}

@Composable
internal fun rememberVideoPlayerDesktopPointerState(): VideoPlayerDesktopPointerState =
    remember { VideoPlayerDesktopPointerState() }

@Composable
internal fun Modifier.withVideoPlayerDesktopPointerInteractions(
    pointerState: VideoPlayerDesktopPointerState,
    playerState: VideoPlayerState,
    danmakuManager: DanmakuManager,
    audioManager: AudioManager,
    isFullscreen: Boolean,
    isScreenLocked: Boolean,
    isInPipMode: Boolean,
    controlsVisible: Boolean,
    hasActiveSidePanelOrComposer: Boolean,
    onShowControls: () -> Unit,
): Modifier {
    val density = LocalDensity.current
    val currentFullscreen by rememberUpdatedState(isFullscreen)
    val currentScreenLocked by rememberUpdatedState(isScreenLocked)
    val currentInPip by rememberUpdatedState(isInPipMode)
    val currentControlsVisible by rememberUpdatedState(controlsVisible)
    val currentBlockedByPanel by rememberUpdatedState(hasActiveSidePanelOrComposer)
    val currentOnShowControls by rememberUpdatedState(onShowControls)

    return this
        .pointerInput(pointerState, density) {
            val touchSlop = viewConfiguration.touchSlop
            var lastHoverPosition: Offset? = null
            var lastHoverWakeMs = 0L
            var secondaryDownPos: Offset? = null
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val primaryChange = event.changes.firstOrNull()
                    val secondaryActive = isSecondaryOrStylusActionPressed(
                        buttons = event.buttons,
                        pointerType = primaryChange?.type,
                    )
                    when (event.type) {
                        PointerEventType.Press -> {
                            if (
                                secondaryActive &&
                                !currentInPip &&
                                !currentScreenLocked &&
                                !currentBlockedByPanel
                            ) {
                                secondaryDownPos = primaryChange?.position
                                event.changes.forEach { it.consume() }
                            } else {
                                secondaryDownPos = null
                            }
                        }

                        PointerEventType.Release -> {
                            val downPos = secondaryDownPos
                            if (downPos != null && (!secondaryActive || event.changes.none { it.pressed })) {
                                secondaryDownPos = null
                                event.changes.forEach { it.consume() }
                                val releasePos = primaryChange?.position ?: downPos
                                if (
                                    !currentInPip &&
                                    !currentScreenLocked &&
                                    !currentBlockedByPanel &&
                                    (releasePos - downPos).getDistance() <= touchSlop
                                ) {
                                    pointerState.contextMenuOffset = with(density) {
                                        DpOffset(releasePos.x.toDp(), releasePos.y.toDp())
                                    }
                                    pointerState.contextMenuVisible = true
                                }
                            }
                        }

                        PointerEventType.Move -> {
                            val change = event.changes.firstOrNull() ?: continue
                            secondaryDownPos?.let { downPos ->
                                if ((change.position - downPos).getDistance() > touchSlop) {
                                    secondaryDownPos = null
                                }
                            }
                            val isHoverPointer =
                                (change.type == PointerType.Mouse || change.type == PointerType.Stylus) &&
                                    !change.pressed
                            if (!isHoverPointer) continue
                            val previous = lastHoverPosition
                            val current = change.position
                            lastHoverPosition = current
                            if (previous != null) {
                                val distance = hypot(current.x - previous.x, current.y - previous.y)
                                val now = SystemClock.elapsedRealtime()
                                if (
                                    shouldWakeControlsOnDesktopHoverMove(
                                        controlsVisible = currentControlsVisible,
                                        isInPipMode = currentInPip,
                                        isScreenLocked = currentScreenLocked,
                                        hasActiveSidePanelOrComposer = currentBlockedByPanel,
                                        distancePx = distance,
                                        elapsedSinceLastWakeMs = now - lastHoverWakeMs,
                                    )
                                ) {
                                    lastHoverWakeMs = now
                                    currentOnShowControls()
                                }
                            }
                        }

                        PointerEventType.Exit -> {
                            lastHoverPosition = null
                            secondaryDownPos = null
                        }
                    }
                }
            }
        }
        .pointerInput(playerState, danmakuManager, audioManager) {
            val wheelAccumulator = ScrollWheelStepAccumulator()
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    if (event.type != PointerEventType.Scroll) continue
                    if (event.changes.any { it.isConsumed }) continue
                    val delta = event.changes.fold(Offset.Zero) { acc, change -> acc + change.scrollDelta }
                    val eventTimeMs = event.changes.firstOrNull()?.uptimeMillis ?: SystemClock.uptimeMillis()
                    val action = wheelAccumulator.consume(
                        scrollDeltaX = delta.x,
                        scrollDeltaY = delta.y,
                        isShiftPressed = event.keyboardModifiers.isShiftPressed,
                        eventTimeMs = eventTimeMs,
                        isFullscreen = currentFullscreen,
                        isScreenLocked = currentScreenLocked,
                        isInPipMode = currentInPip,
                        hasActiveSidePanelOrComposer = currentBlockedByPanel,
                    ) ?: continue

                    when (action) {
                        PlayerScrollWheelAction.VolumeUp -> {
                            audioManager.adjustStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                AudioManager.ADJUST_RAISE,
                                AudioManager.FLAG_SHOW_UI,
                            )
                        }

                        PlayerScrollWheelAction.VolumeDown -> {
                            audioManager.adjustStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                AudioManager.ADJUST_LOWER,
                                AudioManager.FLAG_SHOW_UI,
                            )
                        }

                        is PlayerScrollWheelAction.SeekRelative -> {
                            val player = playerState.player
                            val duration = player.duration.takeIf { it > 0L } ?: continue
                            val target = (player.currentPosition.coerceAtLeast(0L) + action.deltaMs)
                                .coerceIn(0L, duration)
                            seekPlayerFromUserAction(player, target)
                            danmakuManager.seekTo(target)
                            currentOnShowControls()
                        }
                    }
                    event.changes.forEach { it.consume() }
                }
            }
        }
}

/** 供番剧、直播等通用播放器复用的桌面鼠标悬停唤醒、全屏滚轮音量/进度与右键菜单入口。 */
@Composable
internal fun Modifier.withBasicDesktopPlayerPointerInteractions(
    pointerState: VideoPlayerDesktopPointerState,
    player: Player,
    isFullscreen: Boolean,
    isScreenLocked: Boolean,
    isInPipMode: Boolean,
    controlsVisible: Boolean,
    hasActiveOverlay: Boolean = false,
    allowSeek: Boolean = true,
    onShowControls: (() -> Unit)? = null,
    onSeekCommitted: ((Long) -> Unit)? = null,
): Modifier {
    val context = LocalContext.current
    val density = LocalDensity.current
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    val currentFullscreen by rememberUpdatedState(isFullscreen)
    val currentScreenLocked by rememberUpdatedState(isScreenLocked)
    val currentInPip by rememberUpdatedState(isInPipMode)
    val currentControlsVisible by rememberUpdatedState(controlsVisible)
    val currentBlocked by rememberUpdatedState(hasActiveOverlay)
    val currentAllowSeek by rememberUpdatedState(allowSeek)
    val currentOnShowControls by rememberUpdatedState(onShowControls)
    val currentOnSeekCommitted by rememberUpdatedState(onSeekCommitted)

    return this
        .pointerInput(pointerState, density) {
            val touchSlop = viewConfiguration.touchSlop
            var lastHoverPosition: Offset? = null
            var lastHoverWakeMs = 0L
            var secondaryDownPos: Offset? = null
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val primaryChange = event.changes.firstOrNull()
                    val secondaryActive = isSecondaryOrStylusActionPressed(
                        buttons = event.buttons,
                        pointerType = primaryChange?.type,
                    )
                    when (event.type) {
                        PointerEventType.Press -> {
                            if (
                                secondaryActive &&
                                !currentInPip &&
                                !currentScreenLocked &&
                                !currentBlocked
                            ) {
                                secondaryDownPos = primaryChange?.position
                                event.changes.forEach { it.consume() }
                            } else {
                                secondaryDownPos = null
                            }
                        }

                        PointerEventType.Release -> {
                            val downPos = secondaryDownPos
                            if (downPos != null && (!secondaryActive || event.changes.none { it.pressed })) {
                                secondaryDownPos = null
                                event.changes.forEach { it.consume() }
                                val releasePos = primaryChange?.position ?: downPos
                                if (
                                    !currentInPip &&
                                    !currentScreenLocked &&
                                    !currentBlocked &&
                                    (releasePos - downPos).getDistance() <= touchSlop
                                ) {
                                    pointerState.contextMenuOffset = with(density) {
                                        DpOffset(releasePos.x.toDp(), releasePos.y.toDp())
                                    }
                                    pointerState.contextMenuVisible = true
                                }
                            }
                        }

                        PointerEventType.Move -> {
                            val change = event.changes.firstOrNull() ?: continue
                            secondaryDownPos?.let { downPos ->
                                if ((change.position - downPos).getDistance() > touchSlop) {
                                    secondaryDownPos = null
                                }
                            }
                            val showHandler = currentOnShowControls ?: continue
                            val isHoverPointer =
                                (change.type == PointerType.Mouse || change.type == PointerType.Stylus) &&
                                    !change.pressed
                            if (!isHoverPointer) continue
                            val previous = lastHoverPosition
                            val current = change.position
                            lastHoverPosition = current
                            if (previous != null) {
                                val distance = hypot(current.x - previous.x, current.y - previous.y)
                                val now = SystemClock.elapsedRealtime()
                                if (
                                    shouldWakeControlsOnDesktopHoverMove(
                                        controlsVisible = currentControlsVisible,
                                        isInPipMode = currentInPip,
                                        isScreenLocked = currentScreenLocked,
                                        hasActiveSidePanelOrComposer = currentBlocked,
                                        distancePx = distance,
                                        elapsedSinceLastWakeMs = now - lastHoverWakeMs,
                                    )
                                ) {
                                    lastHoverWakeMs = now
                                    showHandler()
                                }
                            }
                        }

                        PointerEventType.Exit -> {
                            lastHoverPosition = null
                            secondaryDownPos = null
                        }
                    }
                }
            }
        }
        .pointerInput(player, audioManager) {
            val wheelAccumulator = ScrollWheelStepAccumulator()
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    if (event.type != PointerEventType.Scroll) continue
                    if (event.changes.any { it.isConsumed }) continue
                    val delta = event.changes.fold(Offset.Zero) { acc, change -> acc + change.scrollDelta }
                    val eventTimeMs = event.changes.firstOrNull()?.uptimeMillis ?: SystemClock.uptimeMillis()
                    val action = wheelAccumulator.consume(
                        scrollDeltaX = delta.x,
                        scrollDeltaY = delta.y,
                        isShiftPressed = event.keyboardModifiers.isShiftPressed,
                        eventTimeMs = eventTimeMs,
                        isFullscreen = currentFullscreen,
                        isScreenLocked = currentScreenLocked,
                        isInPipMode = currentInPip,
                        hasActiveSidePanelOrComposer = currentBlocked,
                        allowSeek = currentAllowSeek,
                    ) ?: continue

                    when (action) {
                        PlayerScrollWheelAction.VolumeUp -> {
                            audioManager?.adjustStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                AudioManager.ADJUST_RAISE,
                                AudioManager.FLAG_SHOW_UI,
                            )
                        }

                        PlayerScrollWheelAction.VolumeDown -> {
                            audioManager?.adjustStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                AudioManager.ADJUST_LOWER,
                                AudioManager.FLAG_SHOW_UI,
                            )
                        }

                        is PlayerScrollWheelAction.SeekRelative -> {
                            val duration = player.duration.takeIf { it > 0L } ?: continue
                            val target = (player.currentPosition.coerceAtLeast(0L) + action.deltaMs)
                                .coerceIn(0L, duration)
                            seekPlayerFromUserAction(player, target)
                            currentOnSeekCommitted?.invoke(target)
                            currentOnShowControls?.invoke()
                        }
                    }
                    event.changes.forEach { it.consume() }
                }
            }
        }
}

@Composable
internal fun BasicDesktopPlayerContextMenu(
    pointerState: VideoPlayerDesktopPointerState,
    isPlaying: Boolean,
    isFullscreen: Boolean,
    danmakuEnabled: Boolean,
    onTogglePlayPause: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleDanmaku: () -> Unit,
    seekStepSeconds: Int? = null,
    onSeekRelative: ((Long) -> Unit)? = null,
    onPipClick: (() -> Unit)? = null,
    onScreenshotClick: (() -> Unit)? = null,
    copyLinkLabel: String? = null,
    copyLinkUrlProvider: (() -> String?)? = null,
    onCopyLinkFeedback: ((String) -> Unit)? = null,
) {
    if (!pointerState.contextMenuVisible) return
    val context = LocalContext.current
    AppDropdownMenu(
        expanded = pointerState.contextMenuVisible,
        onDismissRequest = { pointerState.contextMenuVisible = false },
        offset = pointerState.contextMenuOffset,
    ) {
        AppDropdownMenuItem(
            text = { AppText(stringResource(if (isPlaying) R.string.vp_ov_pause else R.string.vp_ov_play)) },
            onClick = {
                pointerState.contextMenuVisible = false
                onTogglePlayPause()
            },
        )
        if (seekStepSeconds != null && onSeekRelative != null) {
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.vp_ov_seek_backward_sec, seekStepSeconds)) },
                onClick = {
                    pointerState.contextMenuVisible = false
                    onSeekRelative(-seekStepSeconds * 1_000L)
                },
            )
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.vp_ov_seek_forward_sec, seekStepSeconds)) },
                onClick = {
                    pointerState.contextMenuVisible = false
                    onSeekRelative(seekStepSeconds * 1_000L)
                },
            )
        }
        AppDropdownMenuItem(
            text = { AppText(stringResource(if (isFullscreen) R.string.vp_ov_exit_fullscreen else R.string.w9v_fs_enter)) },
            onClick = {
                pointerState.contextMenuVisible = false
                onToggleFullscreen()
            },
        )
        AppDropdownMenuItem(
            text = { AppText(stringResource(if (danmakuEnabled) R.string.w9v_danmaku_turn_off else R.string.w9v_danmaku_turn_on)) },
            onClick = {
                pointerState.contextMenuVisible = false
                onToggleDanmaku()
            },
        )
        if (onPipClick != null) {
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.w9v_entry_pip)) },
                onClick = {
                    pointerState.contextMenuVisible = false
                    onPipClick()
                },
            )
        }
        if (onScreenshotClick != null) {
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.vp_ov_screenshot)) },
                onClick = {
                    pointerState.contextMenuVisible = false
                    onScreenshotClick()
                },
            )
        }
        if (copyLinkUrlProvider != null) {
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.w10b_copy_link)) },
                onClick = {
                    pointerState.contextMenuVisible = false
                    val url = copyLinkUrlProvider()?.takeIf { it.isNotBlank() } ?: return@AppDropdownMenuItem
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText(copyLinkLabel.orEmpty(), url))
                    onCopyLinkFeedback?.invoke(context.getString(R.string.w10b_copy_link))
                },
            )
        }
    }
}

@Composable
internal fun VideoPlayerDesktopContextMenu(
    pointerState: VideoPlayerDesktopPointerState,
    context: Context,
    bvid: String,
    videoTitle: String,
    playerState: VideoPlayerState,
    danmakuManager: DanmakuManager,
    settingsScope: CoroutineScope,
    isPlaying: Boolean,
    isFullscreen: Boolean,
    isInPipMode: Boolean,
    seekBackwardSeconds: Int,
    seekForwardSeconds: Int,
    playerViewRef: PlayerView?,
    videoSizeState: Pair<Int, Int>,
    onToggleFullscreen: () -> Unit,
    onPipClick: () -> Unit,
    captureScreenshot: (PlayerView, Int, Int, String) -> Unit,
    showPlayerFeedback: (String) -> Unit,
) {
    if (!pointerState.contextMenuVisible) return
    val danmakuEnabled = danmakuManager.isEnabled
    AppDropdownMenu(
        expanded = pointerState.contextMenuVisible,
        onDismissRequest = { pointerState.contextMenuVisible = false },
        offset = pointerState.contextMenuOffset,
    ) {
        AppDropdownMenuItem(
            text = { AppText(stringResource(if (isPlaying) R.string.vp_ov_pause else R.string.vp_ov_play)) },
            onClick = {
                pointerState.contextMenuVisible = false
                togglePlayerPlaybackFromUserAction(playerState.player)
            },
        )
        AppDropdownMenuItem(
            text = { AppText(stringResource(R.string.vp_ov_seek_backward_sec, seekBackwardSeconds)) },
            onClick = {
                pointerState.contextMenuVisible = false
                val target = (playerState.player.currentPosition - seekBackwardSeconds * 1_000L).coerceAtLeast(0L)
                seekPlayerFromUserAction(playerState.player, target)
                danmakuManager.seekTo(target)
            },
        )
        AppDropdownMenuItem(
            text = { AppText(stringResource(R.string.vp_ov_seek_forward_sec, seekForwardSeconds)) },
            onClick = {
                pointerState.contextMenuVisible = false
                val durationLimit = playerState.player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                val target = (playerState.player.currentPosition + seekForwardSeconds * 1_000L).coerceAtMost(durationLimit)
                seekPlayerFromUserAction(playerState.player, target)
                danmakuManager.seekTo(target)
            },
        )
        AppDropdownMenuItem(
            text = { AppText(stringResource(if (isFullscreen) R.string.vp_ov_exit_fullscreen else R.string.w9v_fs_enter)) },
            onClick = {
                pointerState.contextMenuVisible = false
                onToggleFullscreen()
            },
        )
        AppDropdownMenuItem(
            text = { AppText(stringResource(if (danmakuEnabled) R.string.w9v_danmaku_turn_off else R.string.w9v_danmaku_turn_on)) },
            onClick = {
                pointerState.contextMenuVisible = false
                val newState = !danmakuManager.isEnabled
                danmakuManager.isEnabled = newState
                if (!newState) danmakuManager.clear()
                settingsScope.launch {
                    SettingsManager.setDanmakuEnabled(context, newState)
                }
                showPlayerFeedback(context.getString(if (newState) R.string.w10v_danmaku_is_on else R.string.w10v_danmaku_is_off))
            },
        )
        if (!isInPipMode) {
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.w9v_entry_pip)) },
                onClick = {
                    pointerState.contextMenuVisible = false
                    onPipClick()
                },
            )
        }
        if (playerViewRef != null) {
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.vp_ov_screenshot)) },
                onClick = {
                    pointerState.contextMenuVisible = false
                    captureScreenshot(playerViewRef, videoSizeState.first, videoSizeState.second, videoTitle)
                },
            )
        }
        if (bvid.isNotBlank()) {
            AppDropdownMenuItem(
                text = { AppText(stringResource(R.string.w10b_copy_link)) },
                onClick = {
                    pointerState.contextMenuVisible = false
                    val positionSec = (playerState.player.currentPosition / 1_000L).coerceAtLeast(0L)
                    val url = if (positionSec > 0L) {
                        "https://www.bilibili.com/video/$bvid?t=$positionSec"
                    } else {
                        "https://www.bilibili.com/video/$bvid"
                    }
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText(videoTitle.ifBlank { bvid }, url))
                    showPlayerFeedback(context.getString(R.string.w10b_copy_link))
                },
            )
        }
    }
}
