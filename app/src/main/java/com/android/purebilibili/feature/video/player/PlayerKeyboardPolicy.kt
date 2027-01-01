package com.android.purebilibili.feature.video.player

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.media3.common.Player
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.ui.adaptive.CustomKeyBinding
import com.android.purebilibili.core.ui.adaptive.CustomShortcutOverrides
import com.android.purebilibili.core.ui.adaptive.CustomShortcutSlot
import com.android.purebilibili.core.ui.adaptive.LocalKeyboardShortcutOverrides
import com.android.purebilibili.core.ui.adaptive.normalizeShortcutModifiers
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.ui.adaptive.resolveInputDevicePolicy
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.video.usecase.togglePlayerPlaybackFromUserAction
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

sealed interface PlayerKeyAction {
    data object PlayPause : PlayerKeyAction
    data class SeekRelative(val deltaMs: Long) : PlayerKeyAction
    data class SeekPercent(val fraction: Float) : PlayerKeyAction
    data object VolumeUp : PlayerKeyAction
    data object VolumeDown : PlayerKeyAction
    data object ToggleMute : PlayerKeyAction
    data object ToggleTheaterMode : PlayerKeyAction
    data object ToggleFullscreen : PlayerKeyAction
    data object ToggleDanmaku : PlayerKeyAction
    data object ToggleLike : PlayerKeyAction
    data object Coin : PlayerKeyAction
    data object ToggleFavorite : PlayerKeyAction
    data object TripleAction : PlayerKeyAction
    data object TakeScreenshot : PlayerKeyAction
    data object ToggleScreenLock : PlayerKeyAction
    data object PreviousPart : PlayerKeyAction
    data object NextPart : PlayerKeyAction
    data class SetSpeed(val speed: Float) : PlayerKeyAction
}

internal const val KEYBOARD_SEEK_SHORT_STEP_MS = 5_000L
internal const val KEYBOARD_SEEK_LONG_STEP_MS = 10_000L

private fun CustomShortcutSlot.toPlayerKeyAction(): PlayerKeyAction? = when (this) {
    CustomShortcutSlot.PlayerPlayPause -> PlayerKeyAction.PlayPause
    CustomShortcutSlot.PlayerTheaterMode -> PlayerKeyAction.ToggleTheaterMode
    CustomShortcutSlot.PlayerFullscreen -> PlayerKeyAction.ToggleFullscreen
    CustomShortcutSlot.PlayerMute -> PlayerKeyAction.ToggleMute
    CustomShortcutSlot.PlayerDanmaku -> PlayerKeyAction.ToggleDanmaku
    CustomShortcutSlot.PlayerLike -> PlayerKeyAction.ToggleLike
    CustomShortcutSlot.PlayerCoin -> PlayerKeyAction.Coin
    CustomShortcutSlot.PlayerFavorite -> PlayerKeyAction.ToggleFavorite
    CustomShortcutSlot.PlayerTriple -> PlayerKeyAction.TripleAction
    CustomShortcutSlot.PlayerScreenshot -> PlayerKeyAction.TakeScreenshot
    CustomShortcutSlot.PlayerLock -> PlayerKeyAction.ToggleScreenLock
    CustomShortcutSlot.PlayerPreviousPart -> PlayerKeyAction.PreviousPart
    CustomShortcutSlot.PlayerNextPart -> PlayerKeyAction.NextPart
    else -> null
}

internal fun PlayerKeyAction.allowsKeyRepeat(): Boolean = when (this) {
    is PlayerKeyAction.SeekRelative,
    PlayerKeyAction.VolumeUp,
    PlayerKeyAction.VolumeDown -> true
    PlayerKeyAction.PlayPause,
    is PlayerKeyAction.SeekPercent,
    PlayerKeyAction.ToggleMute,
    PlayerKeyAction.ToggleTheaterMode,
    PlayerKeyAction.ToggleFullscreen,
    PlayerKeyAction.ToggleDanmaku,
    PlayerKeyAction.ToggleLike,
    PlayerKeyAction.Coin,
    PlayerKeyAction.ToggleFavorite,
    PlayerKeyAction.TripleAction,
    PlayerKeyAction.TakeScreenshot,
    PlayerKeyAction.ToggleScreenLock,
    PlayerKeyAction.PreviousPart,
    PlayerKeyAction.NextPart,
    is PlayerKeyAction.SetSpeed -> false
}

internal fun resolvePlayerKeyAction(
    event: KeyEvent,
    isScreenLocked: Boolean = false,
    isInPipMode: Boolean = false,
    isTextInputActive: Boolean = false,
    overrides: CustomShortcutOverrides = CustomShortcutOverrides(),
): PlayerKeyAction? {
    if (event.type != KeyEventType.KeyDown) return null
    if (isInPipMode || isTextInputActive) return null

    // Do not intercept system-level shortcuts (Ctrl, Alt, Meta/Cmd)
    if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) {
        return null
    }

    val nativeEvent = event.nativeKeyEvent
    val isRepeat = nativeEvent.repeatCount > 0
    val pressed = CustomKeyBinding(
        keyCode = nativeEvent.keyCode,
        modifiers = normalizeShortcutModifiers(nativeEvent.metaState),
    )

    // Screen locked: only the configured lock/unlock key is accepted (no key repeat)
    if (isScreenLocked) {
        return if (!isRepeat && pressed == overrides.bindingFor(CustomShortcutSlot.PlayerLock)) {
            PlayerKeyAction.ToggleScreenLock
        } else {
            null
        }
    }

    fun accept(action: PlayerKeyAction): PlayerKeyAction? =
        if (!isRepeat || action.allowsKeyRepeat()) action else null

    // 优先匹配所有可自定义播放器键位槽（含默认与用户自定义覆写）
    for (slot in CustomShortcutSlot.entries) {
        val action = slot.toPlayerKeyAction() ?: continue
        if (pressed == overrides.bindingFor(slot)) {
            return accept(action)
        }
    }

    val shift = event.isShiftPressed

    if (shift) {
        val shiftAction = when (event.key) {
            Key.DirectionLeft -> PlayerKeyAction.SeekRelative(-KEYBOARD_SEEK_LONG_STEP_MS)
            Key.DirectionRight -> PlayerKeyAction.SeekRelative(KEYBOARD_SEEK_LONG_STEP_MS)
            Key.One, Key.NumPad1 -> PlayerKeyAction.SetSpeed(1.0f)
            Key.Two, Key.NumPad2 -> PlayerKeyAction.SetSpeed(2.0f)
            else -> null
        }
        return shiftAction?.let(::accept)
    }

    val matched = when (event.key) {
        Key.K -> if (!overrides.isCustomized(CustomShortcutSlot.PlayerPlayPause)) PlayerKeyAction.PlayPause else null
        Key.Enter, Key.NumPadEnter ->
            if (!overrides.isCustomized(CustomShortcutSlot.PlayerFullscreen)) PlayerKeyAction.ToggleFullscreen else null
        Key.DirectionLeft -> PlayerKeyAction.SeekRelative(-KEYBOARD_SEEK_SHORT_STEP_MS)
        Key.DirectionRight -> PlayerKeyAction.SeekRelative(KEYBOARD_SEEK_SHORT_STEP_MS)
        Key.J -> PlayerKeyAction.SeekRelative(-KEYBOARD_SEEK_LONG_STEP_MS)
        Key.DirectionUp -> PlayerKeyAction.VolumeUp
        Key.DirectionDown -> PlayerKeyAction.VolumeDown
        Key.Zero, Key.NumPad0 -> PlayerKeyAction.SeekPercent(0.0f)
        Key.One, Key.NumPad1 -> PlayerKeyAction.SeekPercent(0.1f)
        Key.Two, Key.NumPad2 -> PlayerKeyAction.SeekPercent(0.2f)
        Key.Three, Key.NumPad3 -> PlayerKeyAction.SeekPercent(0.3f)
        Key.Four, Key.NumPad4 -> PlayerKeyAction.SeekPercent(0.4f)
        Key.Five, Key.NumPad5 -> PlayerKeyAction.SeekPercent(0.5f)
        Key.Six, Key.NumPad6 -> PlayerKeyAction.SeekPercent(0.6f)
        Key.Seven, Key.NumPad7 -> PlayerKeyAction.SeekPercent(0.7f)
        Key.Eight, Key.NumPad8 -> PlayerKeyAction.SeekPercent(0.8f)
        Key.Nine, Key.NumPad9 -> PlayerKeyAction.SeekPercent(0.9f)
        else -> null
    }
    return matched?.let(::accept)
}

internal fun calculateSeekTargetPositionMs(
    currentPositionMs: Long,
    durationMs: Long,
    action: PlayerKeyAction,
): Long? {
    if (durationMs <= 0L) return null
    val current = currentPositionMs.coerceAtLeast(0L)
    return when (action) {
        is PlayerKeyAction.SeekRelative -> {
            (current + action.deltaMs).coerceIn(0L, durationMs)
        }
        is PlayerKeyAction.SeekPercent -> {
            (durationMs * action.fraction).toLong().coerceIn(0L, durationMs)
        }
        else -> null
    }
}

internal const val PLAYER_KEYBOARD_FOCUS_STABLE_HOLD_MS = 350L
internal const val PLAYER_KEYBOARD_FOCUS_MAX_SETTLE_MS = 1_500L
internal const val PLAYER_KEYBOARD_FOCUS_RETRY_INTERVAL_MS = 80L
internal const val PLAYER_KEYBOARD_FOCUS_MAX_ATTEMPTS = 12

internal enum class PlayerKeyboardFocusSettleStep {
    REQUEST_FOCUS,
    WAIT_STABILITY,
    SETTLED,
}

internal fun resolvePlayerKeyboardFocusSettleStep(
    hasFocus: Boolean,
    elapsedMs: Long,
    heldFocusMs: Long,
    attempts: Int,
): PlayerKeyboardFocusSettleStep {
    if (hasFocus && heldFocusMs >= PLAYER_KEYBOARD_FOCUS_STABLE_HOLD_MS) {
        return PlayerKeyboardFocusSettleStep.SETTLED
    }
    if (elapsedMs >= PLAYER_KEYBOARD_FOCUS_MAX_SETTLE_MS ||
        attempts >= PLAYER_KEYBOARD_FOCUS_MAX_ATTEMPTS
    ) {
        return PlayerKeyboardFocusSettleStep.SETTLED
    }
    return if (hasFocus) {
        PlayerKeyboardFocusSettleStep.WAIT_STABILITY
    } else {
        PlayerKeyboardFocusSettleStep.REQUEST_FOCUS
    }
}

internal class PlayerKeyboardFocusHandle(
    val focusRequester: FocusRequester,
    internal val onFocusChanged: (Boolean) -> Unit,
)

internal fun Modifier.playerKeyboardFocusTarget(
    handle: PlayerKeyboardFocusHandle,
): Modifier = this
    .focusRequester(handle.focusRequester)
    .onFocusChanged { focusState ->
        handle.onFocusChanged(focusState.hasFocus)
    }

@Composable
internal fun rememberPlayerKeyboardFocusHandle(shouldRequestFocus: Boolean): PlayerKeyboardFocusHandle {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val effectiveShouldRequestFocus = shouldRequestFocus && windowFocused
    var hasFocus by remember(focusRequester) { mutableStateOf(false) }
    val handle = remember(focusRequester) {
        PlayerKeyboardFocusHandle(
            focusRequester = focusRequester,
            onFocusChanged = { focused -> hasFocus = focused },
        )
    }
    LaunchedEffect(focusRequester, effectiveShouldRequestFocus) {
        if (!effectiveShouldRequestFocus) return@LaunchedEffect
        withFrameNanos { }
        val startedAtMs = SystemClock.uptimeMillis()
        var focusHeldSinceMs: Long? = if (hasFocus) startedAtMs else null
        var attempts = 0
        while (true) {
            val nowMs = SystemClock.uptimeMillis()
            if (hasFocus) {
                if (focusHeldSinceMs == null) focusHeldSinceMs = nowMs
            } else {
                focusHeldSinceMs = null
            }
            val heldMs = focusHeldSinceMs?.let { (nowMs - it).coerceAtLeast(0L) } ?: 0L
            when (
                resolvePlayerKeyboardFocusSettleStep(
                    hasFocus = hasFocus,
                    elapsedMs = (nowMs - startedAtMs).coerceAtLeast(0L),
                    heldFocusMs = heldMs,
                    attempts = attempts,
                )
            ) {
                PlayerKeyboardFocusSettleStep.SETTLED -> break
                PlayerKeyboardFocusSettleStep.REQUEST_FOCUS -> {
                    attempts += 1
                    runCatching { focusRequester.requestFocus() }
                    keyboardController?.hide()
                    withFrameNanos { }
                    if (!hasFocus) {
                        val remainingBudgetMs =
                            (PLAYER_KEYBOARD_FOCUS_MAX_SETTLE_MS - (SystemClock.uptimeMillis() - startedAtMs))
                                .coerceAtLeast(0L)
                        val waitMs = minOf(PLAYER_KEYBOARD_FOCUS_RETRY_INTERVAL_MS, remainingBudgetMs)
                        if (waitMs > 0L) {
                            withTimeoutOrNull(waitMs) {
                                snapshotFlow { hasFocus }.first { it }
                            }
                        }
                    }
                    if (hasFocus && focusHeldSinceMs == null) {
                        focusHeldSinceMs = SystemClock.uptimeMillis()
                    }
                }
                PlayerKeyboardFocusSettleStep.WAIT_STABILITY -> {
                    val remainingStableMs =
                        (PLAYER_KEYBOARD_FOCUS_STABLE_HOLD_MS - heldMs).coerceAtLeast(1L)
                    val remainingBudgetMs =
                        (PLAYER_KEYBOARD_FOCUS_MAX_SETTLE_MS - (nowMs - startedAtMs)).coerceAtLeast(1L)
                    val waitMs = minOf(remainingStableMs, remainingBudgetMs)
                    val lostFocus = withTimeoutOrNull(waitMs) {
                        snapshotFlow { hasFocus }.first { !it }
                    } != null
                    if (lostFocus) {
                        focusHeldSinceMs = null
                        delay(16L)
                    }
                }
            }
        }
    }
    return handle
}

@Composable
internal fun rememberPlayerKeyboardFocusRequester(shouldRequestFocus: Boolean): FocusRequester {
    return rememberPlayerKeyboardFocusHandle(shouldRequestFocus).focusRequester
}

/**
 * 为番剧、离线等独立播放页面提供统一的硬件键盘快捷键支持（空格播放/暂停、
 * 方向键快进退/音量、M 静音、F/Enter 全屏、D 弹幕、Shift+1/2 倍速、0-9 进度跳转）。
 */
@Composable
internal fun Modifier.basicPlayerKeyboardShortcuts(
    player: Player?,
    isInPipMode: Boolean = false,
    isTextInputActive: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null,
    onToggleDanmaku: (() -> Unit)? = null,
): Modifier {
    val context = LocalContext.current
    val pageActive = rememberVisualWorkActive()
    val keyboardConnected = LocalAppWindowAdaptiveInfo.current.hardwareKeyboardConnected
    val focusHandle = rememberPlayerKeyboardFocusHandle(
        shouldRequestFocus = pageActive && keyboardConnected && player != null &&
            !isInPipMode && !isTextInputActive,
    )
    val currentPlayer by rememberUpdatedState(player)
    val currentInPip by rememberUpdatedState(isInPipMode)
    val currentTextInputActive by rememberUpdatedState(isTextInputActive)
    val currentToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    val currentToggleDanmaku by rememberUpdatedState(onToggleDanmaku)
    val currentOverrides by rememberUpdatedState(LocalKeyboardShortcutOverrides.current)

    return this
        .playerKeyboardFocusTarget(focusHandle)
        .onKeyEvent { event ->
            val targetPlayer = currentPlayer ?: return@onKeyEvent false
            val action = resolvePlayerKeyAction(
                event = event,
                isInPipMode = currentInPip,
                isTextInputActive = currentTextInputActive,
                overrides = currentOverrides,
            ) ?: return@onKeyEvent false

            when (action) {
                PlayerKeyAction.PlayPause -> {
                    togglePlayerPlaybackFromUserAction(targetPlayer)
                    true
                }
                is PlayerKeyAction.SeekRelative,
                is PlayerKeyAction.SeekPercent -> {
                    val targetPosition = calculateSeekTargetPositionMs(
                        currentPositionMs = targetPlayer.currentPosition,
                        durationMs = targetPlayer.duration,
                        action = action,
                    ) ?: return@onKeyEvent false
                    seekPlayerFromUserAction(targetPlayer, targetPosition)
                    true
                }
                PlayerKeyAction.VolumeUp -> {
                    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    audioManager?.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_RAISE,
                        AudioManager.FLAG_SHOW_UI,
                    )
                    true
                }
                PlayerKeyAction.VolumeDown -> {
                    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    audioManager?.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_LOWER,
                        AudioManager.FLAG_SHOW_UI,
                    )
                    true
                }
                PlayerKeyAction.ToggleMute -> {
                    com.android.purebilibili.core.player.PlayerVolumeController.toggleMuted(targetPlayer)
                    true
                }
                PlayerKeyAction.ToggleFullscreen -> {
                    currentToggleFullscreen?.invoke() != null
                }
                PlayerKeyAction.ToggleDanmaku -> {
                    currentToggleDanmaku?.invoke() != null
                }
                is PlayerKeyAction.SetSpeed -> {
                    targetPlayer.setPlaybackSpeed(action.speed)
                    true
                }
                else -> false
            }
        }
        .focusable()
}

/**
 * 平板双栏/大屏布局中，当焦点落在右侧评论/推荐或简介列表时，允许不与列表焦点导航
 * 冲突的媒体快捷键冒泡回落到播放器（方向键与 Enter 保留给列表滚动及卡片确认）。
 */
internal fun isSafeTwoPaneFallbackPlayerKeyAction(
    event: KeyEvent,
    action: PlayerKeyAction,
): Boolean {
    if (
        event.key == Key.DirectionUp ||
        event.key == Key.DirectionDown ||
        event.key == Key.DirectionLeft ||
        event.key == Key.DirectionRight ||
        event.key == Key.Enter ||
        event.key == Key.NumPadEnter
    ) {
        return false
    }
    return when (action) {
        PlayerKeyAction.PlayPause,
        PlayerKeyAction.ToggleMute,
        PlayerKeyAction.ToggleFullscreen,
        PlayerKeyAction.ToggleDanmaku,
        is PlayerKeyAction.SeekRelative,
        is PlayerKeyAction.SeekPercent,
        is PlayerKeyAction.SetSpeed -> true
        else -> false
    }
}

@Composable
internal fun Modifier.twoPanePlayerKeyboardFallback(
    player: Player?,
    isInPipMode: Boolean = false,
    isTextInputActive: Boolean = false,
    onToggleFullscreen: (() -> Unit)? = null,
    onToggleDanmaku: (() -> Unit)? = null,
    onSeekCommitted: ((Long) -> Unit)? = null,
    onSpeedChanged: ((Float) -> Unit)? = null,
): Modifier {
    val inputDevicePolicy = resolveInputDevicePolicy(LocalAppWindowAdaptiveInfo.current)
    if (!inputDevicePolicy.enableKeyboardNavigation) return this
    val currentPlayer by rememberUpdatedState(player)
    val currentInPip by rememberUpdatedState(isInPipMode)
    val currentTextInputActive by rememberUpdatedState(isTextInputActive)
    val currentToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    val currentToggleDanmaku by rememberUpdatedState(onToggleDanmaku)
    val currentOnSeekCommitted by rememberUpdatedState(onSeekCommitted)
    val currentOnSpeedChanged by rememberUpdatedState(onSpeedChanged)
    val currentOverrides by rememberUpdatedState(LocalKeyboardShortcutOverrides.current)

    return this.onKeyEvent { event ->
        val targetPlayer = currentPlayer ?: return@onKeyEvent false
        val action = resolvePlayerKeyAction(
            event = event,
            isInPipMode = currentInPip,
            isTextInputActive = currentTextInputActive,
            overrides = currentOverrides,
        ) ?: return@onKeyEvent false
        if (!isSafeTwoPaneFallbackPlayerKeyAction(event, action)) return@onKeyEvent false

        when (action) {
            PlayerKeyAction.PlayPause -> {
                togglePlayerPlaybackFromUserAction(targetPlayer)
                true
            }
            is PlayerKeyAction.SeekRelative,
            is PlayerKeyAction.SeekPercent -> {
                val targetPosition = calculateSeekTargetPositionMs(
                    currentPositionMs = targetPlayer.currentPosition,
                    durationMs = targetPlayer.duration,
                    action = action,
                ) ?: return@onKeyEvent false
                seekPlayerFromUserAction(targetPlayer, targetPosition)
                currentOnSeekCommitted?.invoke(targetPosition)
                true
            }
            PlayerKeyAction.ToggleMute -> {
                com.android.purebilibili.core.player.PlayerVolumeController.toggleMuted(targetPlayer)
                true
            }
            PlayerKeyAction.ToggleFullscreen -> {
                currentToggleFullscreen?.invoke() != null
            }
            PlayerKeyAction.ToggleDanmaku -> {
                currentToggleDanmaku?.invoke() != null
            }
            is PlayerKeyAction.SetSpeed -> {
                val handler = currentOnSpeedChanged
                if (handler != null) handler(action.speed) else targetPlayer.setPlaybackSpeed(action.speed)
                true
            }
            else -> false
        }
    }
}
