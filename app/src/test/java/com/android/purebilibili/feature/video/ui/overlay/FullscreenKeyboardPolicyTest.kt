package com.android.purebilibili.feature.video.ui.overlay

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class FullscreenKeyboardPolicyTest {

    @Test
    fun lockedScreen_allowsOnlyToggleLockAndBlocksAllOtherKeys() {
        assertEquals(
            FullscreenKeyboardAction.ToggleLock,
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.KeyL,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
                isScreenLocked = true,
            ),
        )
        listOf(
            FullscreenShortcutKey.Space,
            FullscreenShortcutKey.Left,
            FullscreenShortcutKey.Right,
            FullscreenShortcutKey.ShiftLeft,
            FullscreenShortcutKey.ShiftRight,
            FullscreenShortcutKey.Up,
            FullscreenShortcutKey.Down,
            FullscreenShortcutKey.ShiftOne,
            FullscreenShortcutKey.ShiftTwo,
            FullscreenShortcutKey.Escape,
            FullscreenShortcutKey.KeyF,
            FullscreenShortcutKey.KeyM,
            FullscreenShortcutKey.KeyD,
        ).forEach { key ->
            assertEquals(
                FullscreenKeyboardAction.None,
                resolveFullscreenKeyboardAction(
                    key = key,
                    isKeyDown = true,
                    hasCommandModifier = false,
                    shortcutsEnabled = true,
                    isScreenLocked = true,
                ),
            )
        }
    }

    @Test
    fun repeatedKeyDown_allowsSeekAndVolumeOnly() {
        assertEquals(
            FullscreenKeyboardAction.SeekBackward,
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.Left,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
                repeatCount = 1,
            ),
        )
        assertEquals(
            FullscreenKeyboardAction.SeekForward,
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.Right,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
                repeatCount = 2,
            ),
        )
        assertEquals(
            FullscreenKeyboardAction.SeekBackwardLong,
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.ShiftLeft,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
                repeatCount = 1,
            ),
        )
        assertEquals(
            FullscreenKeyboardAction.VolumeUp,
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.Up,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
                repeatCount = 1,
            ),
        )
        assertEquals(
            FullscreenKeyboardAction.VolumeDown,
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.Down,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
                repeatCount = 1,
            ),
        )
        listOf(
            FullscreenShortcutKey.Space,
            FullscreenShortcutKey.ShiftOne,
            FullscreenShortcutKey.ShiftTwo,
            FullscreenShortcutKey.Escape,
            FullscreenShortcutKey.KeyF,
            FullscreenShortcutKey.KeyM,
            FullscreenShortcutKey.KeyD,
            FullscreenShortcutKey.KeyL,
        ).forEach { key ->
            assertEquals(
                FullscreenKeyboardAction.None,
                resolveFullscreenKeyboardAction(
                    key = key,
                    isKeyDown = true,
                    hasCommandModifier = false,
                    shortcutsEnabled = true,
                    repeatCount = 1,
                ),
            )
        }
    }

    @Test
    fun fullscreenShortcutKey_mapsVolumeLongSeekAndSpeedShortcuts() {
        assertEquals(FullscreenShortcutKey.Up, resolveFullscreenShortcutKey(KeyEvent.KEYCODE_DPAD_UP, 0))
        assertEquals(FullscreenShortcutKey.Down, resolveFullscreenShortcutKey(KeyEvent.KEYCODE_DPAD_DOWN, 0))
        assertEquals(FullscreenShortcutKey.ShiftLeft, resolveFullscreenShortcutKey(KeyEvent.KEYCODE_J, 0))
        assertEquals(
            FullscreenShortcutKey.ShiftLeft,
            resolveFullscreenShortcutKey(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.META_SHIFT_ON),
        )
        assertEquals(
            FullscreenShortcutKey.ShiftRight,
            resolveFullscreenShortcutKey(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.META_SHIFT_ON),
        )
        assertEquals(
            FullscreenShortcutKey.ShiftOne,
            resolveFullscreenShortcutKey(KeyEvent.KEYCODE_1, KeyEvent.META_SHIFT_ON),
        )
        assertEquals(
            FullscreenShortcutKey.ShiftTwo,
            resolveFullscreenShortcutKey(KeyEvent.KEYCODE_2, KeyEvent.META_SHIFT_ON),
        )
        assertEquals(FullscreenShortcutKey.Digit0, resolveFullscreenShortcutKey(KeyEvent.KEYCODE_0, 0))
        assertEquals(FullscreenShortcutKey.Digit5, resolveFullscreenShortcutKey(KeyEvent.KEYCODE_5, 0))
        assertEquals(FullscreenShortcutKey.Digit9, resolveFullscreenShortcutKey(KeyEvent.KEYCODE_NUMPAD_9, 0))
        assertEquals(FullscreenShortcutKey.KeyR, resolveFullscreenShortcutKey(KeyEvent.KEYCODE_R, 0))

        assertEquals(
            FullscreenKeyboardAction.SeekPercent(0.5f),
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.Digit5,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
            ),
        )
        assertEquals(
            FullscreenKeyboardAction.TripleAction,
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.KeyR,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
            ),
        )
        // Digit percent seek & Triple are blocked on repeat and when screen locked.
        assertEquals(
            FullscreenKeyboardAction.None,
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.Digit5,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
                repeatCount = 1,
            ),
        )
        assertEquals(
            FullscreenKeyboardAction.None,
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.KeyR,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
                repeatCount = 1,
            ),
        )
        assertEquals(
            FullscreenKeyboardAction.None,
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.Digit5,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
                isScreenLocked = true,
            ),
        )
        assertEquals(
            FullscreenKeyboardAction.None,
            resolveFullscreenKeyboardAction(
                key = FullscreenShortcutKey.KeyR,
                isKeyDown = true,
                hasCommandModifier = false,
                shortcutsEnabled = true,
                isScreenLocked = true,
            ),
        )
    }
}
