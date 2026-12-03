package com.android.purebilibili.core.util

import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppRichHapticPattern
import kotlin.test.Test
import kotlin.test.assertEquals

class LegacyHapticPatternPolicyTest {

    @Test
    fun lightAndSelectionAdaptToNavigationMenusAndSeekScenes() {
        assertEquals(
            AppRichHapticPattern.NAVIGATION_TAP,
            resolveLegacyHapticPattern(AppHapticScene.NAVIGATION, HapticType.LIGHT),
        )
        assertEquals(
            AppRichHapticPattern.MENU_TICK,
            resolveLegacyHapticPattern(AppHapticScene.MENUS, HapticType.LIGHT),
        )
        assertEquals(
            AppRichHapticPattern.SEEK_TICK,
            resolveLegacyHapticPattern(AppHapticScene.PLAYER_SEEK, HapticType.GESTURE_STEP),
        )
        assertEquals(
            AppRichHapticPattern.CONTROL_TAP,
            resolveLegacyHapticPattern(AppHapticScene.CONTROLS, HapticType.LIGHT),
        )
    }

    @Test
    fun mediumAndHeavyDistinguishLongPressFromResultErrors() {
        assertEquals(
            AppRichHapticPattern.SEEK_SNAP,
            resolveLegacyHapticPattern(AppHapticScene.PLAYER_GESTURES, HapticType.MEDIUM),
        )
        assertEquals(
            AppRichHapticPattern.ACTION_CONFIRM,
            resolveLegacyHapticPattern(AppHapticScene.VIDEO_ACTIONS, HapticType.MEDIUM),
        )
        assertEquals(
            AppRichHapticPattern.LONG_PRESS_SNAP,
            resolveLegacyHapticPattern(AppHapticScene.LONG_PRESS, HapticType.HEAVY),
        )
        assertEquals(
            AppRichHapticPattern.ERROR_REJECT,
            resolveLegacyHapticPattern(AppHapticScene.RESULTS, HapticType.HEAVY),
        )
    }
}
