package com.android.purebilibili.feature.video.ui.overlay

import android.view.KeyEvent
import com.android.purebilibili.core.ui.adaptive.CustomKeyBinding
import com.android.purebilibili.core.ui.adaptive.CustomShortcutOverrides
import com.android.purebilibili.core.ui.adaptive.CustomShortcutSlot
import com.android.purebilibili.core.ui.adaptive.normalizeShortcutModifiers

internal enum class FullscreenShortcutKey {
    Space,
    Left,
    Right,
    ShiftLeft,
    ShiftRight,
    Up,
    Down,
    ShiftOne,
    ShiftTwo,
    Digit0,
    Digit1,
    Digit2,
    Digit3,
    Digit4,
    Digit5,
    Digit6,
    Digit7,
    Digit8,
    Digit9,
    KeyR,
    Escape,
    KeyF,
    KeyM,
    KeyD,
    KeyL,
    Other,
}

internal sealed interface FullscreenKeyboardAction {
    data object PlayPause : FullscreenKeyboardAction
    data object SeekBackward : FullscreenKeyboardAction
    data object SeekForward : FullscreenKeyboardAction
    data object SeekBackwardLong : FullscreenKeyboardAction
    data object SeekForwardLong : FullscreenKeyboardAction
    data class SeekPercent(val fraction: Float) : FullscreenKeyboardAction
    data object VolumeUp : FullscreenKeyboardAction
    data object VolumeDown : FullscreenKeyboardAction
    data object SetSpeedNormal : FullscreenKeyboardAction
    data object SetSpeedFast : FullscreenKeyboardAction
    data object TripleAction : FullscreenKeyboardAction
    data object CloseTopLayer : FullscreenKeyboardAction
    data object ToggleFullscreen : FullscreenKeyboardAction
    data object ToggleMute : FullscreenKeyboardAction
    data object ToggleDanmaku : FullscreenKeyboardAction
    data object ToggleLock : FullscreenKeyboardAction
    data object None : FullscreenKeyboardAction
}

internal fun FullscreenShortcutKey.allowsKeyRepeat(): Boolean = when (this) {
    FullscreenShortcutKey.Left,
    FullscreenShortcutKey.Right,
    FullscreenShortcutKey.ShiftLeft,
    FullscreenShortcutKey.ShiftRight,
    FullscreenShortcutKey.Up,
    FullscreenShortcutKey.Down -> true
    FullscreenShortcutKey.Space,
    FullscreenShortcutKey.ShiftOne,
    FullscreenShortcutKey.ShiftTwo,
    FullscreenShortcutKey.Digit0,
    FullscreenShortcutKey.Digit1,
    FullscreenShortcutKey.Digit2,
    FullscreenShortcutKey.Digit3,
    FullscreenShortcutKey.Digit4,
    FullscreenShortcutKey.Digit5,
    FullscreenShortcutKey.Digit6,
    FullscreenShortcutKey.Digit7,
    FullscreenShortcutKey.Digit8,
    FullscreenShortcutKey.Digit9,
    FullscreenShortcutKey.KeyR,
    FullscreenShortcutKey.Escape,
    FullscreenShortcutKey.KeyF,
    FullscreenShortcutKey.KeyM,
    FullscreenShortcutKey.KeyD,
    FullscreenShortcutKey.KeyL,
    FullscreenShortcutKey.Other -> false
}

internal fun resolveFullscreenKeyboardAction(
    key: FullscreenShortcutKey,
    isKeyDown: Boolean,
    hasCommandModifier: Boolean,
    shortcutsEnabled: Boolean,
    isScreenLocked: Boolean = false,
    repeatCount: Int = 0,
): FullscreenKeyboardAction {
    if (!isKeyDown || hasCommandModifier || !shortcutsEnabled) {
        return FullscreenKeyboardAction.None
    }
    if (isScreenLocked && key != FullscreenShortcutKey.KeyL) {
        return FullscreenKeyboardAction.None
    }
    if (repeatCount > 0 && !key.allowsKeyRepeat()) {
        return FullscreenKeyboardAction.None
    }
    return when (key) {
        FullscreenShortcutKey.Space -> FullscreenKeyboardAction.PlayPause
        FullscreenShortcutKey.Left -> FullscreenKeyboardAction.SeekBackward
        FullscreenShortcutKey.Right -> FullscreenKeyboardAction.SeekForward
        FullscreenShortcutKey.ShiftLeft -> FullscreenKeyboardAction.SeekBackwardLong
        FullscreenShortcutKey.ShiftRight -> FullscreenKeyboardAction.SeekForwardLong
        FullscreenShortcutKey.Digit0 -> FullscreenKeyboardAction.SeekPercent(0.0f)
        FullscreenShortcutKey.Digit1 -> FullscreenKeyboardAction.SeekPercent(0.1f)
        FullscreenShortcutKey.Digit2 -> FullscreenKeyboardAction.SeekPercent(0.2f)
        FullscreenShortcutKey.Digit3 -> FullscreenKeyboardAction.SeekPercent(0.3f)
        FullscreenShortcutKey.Digit4 -> FullscreenKeyboardAction.SeekPercent(0.4f)
        FullscreenShortcutKey.Digit5 -> FullscreenKeyboardAction.SeekPercent(0.5f)
        FullscreenShortcutKey.Digit6 -> FullscreenKeyboardAction.SeekPercent(0.6f)
        FullscreenShortcutKey.Digit7 -> FullscreenKeyboardAction.SeekPercent(0.7f)
        FullscreenShortcutKey.Digit8 -> FullscreenKeyboardAction.SeekPercent(0.8f)
        FullscreenShortcutKey.Digit9 -> FullscreenKeyboardAction.SeekPercent(0.9f)
        FullscreenShortcutKey.Up -> FullscreenKeyboardAction.VolumeUp
        FullscreenShortcutKey.Down -> FullscreenKeyboardAction.VolumeDown
        FullscreenShortcutKey.ShiftOne -> FullscreenKeyboardAction.SetSpeedNormal
        FullscreenShortcutKey.ShiftTwo -> FullscreenKeyboardAction.SetSpeedFast
        FullscreenShortcutKey.KeyR -> FullscreenKeyboardAction.TripleAction
        FullscreenShortcutKey.Escape -> FullscreenKeyboardAction.CloseTopLayer
        FullscreenShortcutKey.KeyF -> FullscreenKeyboardAction.ToggleFullscreen
        FullscreenShortcutKey.KeyM -> FullscreenKeyboardAction.ToggleMute
        FullscreenShortcutKey.KeyD -> FullscreenKeyboardAction.ToggleDanmaku
        FullscreenShortcutKey.KeyL -> FullscreenKeyboardAction.ToggleLock
        FullscreenShortcutKey.Other -> FullscreenKeyboardAction.None
    }
}

/** 结合自定义快捷键覆写解析全屏覆层按键，支持单键与 Shift 组合自定义。 */
internal fun resolveFullscreenShortcutKey(
    keyCode: Int,
    modifiers: Int,
    overrides: CustomShortcutOverrides = CustomShortcutOverrides(),
): FullscreenShortcutKey {
    val normalized = normalizeShortcutModifiers(modifiers)
    if (
        (normalized and (KeyEvent.META_CTRL_ON or KeyEvent.META_ALT_ON or KeyEvent.META_META_ON)) != 0
    ) {
        return FullscreenShortcutKey.Other
    }
    val pressed = CustomKeyBinding(keyCode = keyCode, modifiers = normalized)
    return when {
        pressed == overrides.bindingFor(CustomShortcutSlot.PlayerPlayPause) -> FullscreenShortcutKey.Space
        pressed == overrides.bindingFor(CustomShortcutSlot.PlayerFullscreen) -> FullscreenShortcutKey.KeyF
        pressed == overrides.bindingFor(CustomShortcutSlot.PlayerMute) -> FullscreenShortcutKey.KeyM
        pressed == overrides.bindingFor(CustomShortcutSlot.PlayerDanmaku) -> FullscreenShortcutKey.KeyD
        pressed == overrides.bindingFor(CustomShortcutSlot.PlayerLock) -> FullscreenShortcutKey.KeyL
        pressed == overrides.bindingFor(CustomShortcutSlot.PlayerTriple) -> FullscreenShortcutKey.KeyR
        normalized == KeyEvent.META_SHIFT_ON -> when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> FullscreenShortcutKey.ShiftLeft
            KeyEvent.KEYCODE_DPAD_RIGHT -> FullscreenShortcutKey.ShiftRight
            KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1 -> FullscreenShortcutKey.ShiftOne
            KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2 -> FullscreenShortcutKey.ShiftTwo
            else -> FullscreenShortcutKey.Other
        }
        normalized != 0 -> FullscreenShortcutKey.Other
        keyCode == KeyEvent.KEYCODE_ESCAPE -> FullscreenShortcutKey.Escape
        keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> FullscreenShortcutKey.Left
        keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> FullscreenShortcutKey.Right
        keyCode == KeyEvent.KEYCODE_DPAD_UP -> FullscreenShortcutKey.Up
        keyCode == KeyEvent.KEYCODE_DPAD_DOWN -> FullscreenShortcutKey.Down
        keyCode == KeyEvent.KEYCODE_J -> FullscreenShortcutKey.ShiftLeft
        keyCode == KeyEvent.KEYCODE_0 || keyCode == KeyEvent.KEYCODE_NUMPAD_0 -> FullscreenShortcutKey.Digit0
        keyCode == KeyEvent.KEYCODE_1 || keyCode == KeyEvent.KEYCODE_NUMPAD_1 -> FullscreenShortcutKey.Digit1
        keyCode == KeyEvent.KEYCODE_2 || keyCode == KeyEvent.KEYCODE_NUMPAD_2 -> FullscreenShortcutKey.Digit2
        keyCode == KeyEvent.KEYCODE_3 || keyCode == KeyEvent.KEYCODE_NUMPAD_3 -> FullscreenShortcutKey.Digit3
        keyCode == KeyEvent.KEYCODE_4 || keyCode == KeyEvent.KEYCODE_NUMPAD_4 -> FullscreenShortcutKey.Digit4
        keyCode == KeyEvent.KEYCODE_5 || keyCode == KeyEvent.KEYCODE_NUMPAD_5 -> FullscreenShortcutKey.Digit5
        keyCode == KeyEvent.KEYCODE_6 || keyCode == KeyEvent.KEYCODE_NUMPAD_6 -> FullscreenShortcutKey.Digit6
        keyCode == KeyEvent.KEYCODE_7 || keyCode == KeyEvent.KEYCODE_NUMPAD_7 -> FullscreenShortcutKey.Digit7
        keyCode == KeyEvent.KEYCODE_8 || keyCode == KeyEvent.KEYCODE_NUMPAD_8 -> FullscreenShortcutKey.Digit8
        keyCode == KeyEvent.KEYCODE_9 || keyCode == KeyEvent.KEYCODE_NUMPAD_9 -> FullscreenShortcutKey.Digit9
        keyCode == KeyEvent.KEYCODE_K && !overrides.isCustomized(CustomShortcutSlot.PlayerPlayPause) ->
            FullscreenShortcutKey.Space
        (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) &&
            !overrides.isCustomized(CustomShortcutSlot.PlayerFullscreen) ->
            FullscreenShortcutKey.KeyF
        else -> FullscreenShortcutKey.Other
    }
}
