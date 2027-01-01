package com.android.purebilibili.core.theme

import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ThemeSwitchTransitionPolicyTest {

    @Test
    fun `storage parsing falls back to radial reveal for unknown values`() {
        assertEquals(
            ThemeSwitchTransitionStyle.RADIAL_REVEAL,
            ThemeSwitchTransitionStyle.fromStorageValue("radial_reveal"),
        )
        assertEquals(
            ThemeSwitchTransitionStyle.CROSSFADE,
            ThemeSwitchTransitionStyle.fromStorageValue("crossfade"),
        )
        assertEquals(
            ThemeSwitchTransitionStyle.NONE,
            ThemeSwitchTransitionStyle.fromStorageValue("none"),
        )
        assertEquals(
            ThemeSwitchTransitionStyle.RADIAL_REVEAL,
            ThemeSwitchTransitionStyle.fromStorageValue("unknown_value"),
        )
        assertEquals(
            ThemeSwitchTransitionStyle.RADIAL_REVEAL,
            ThemeSwitchTransitionStyle.fromStorageValue(null),
        )
    }

    @Test
    fun `reduced motion or disabled animations force immediate switch`() {
        assertEquals(
            ThemeSwitchTransitionStyle.NONE,
            resolveEffectiveThemeSwitchTransitionStyle(
                preferred = ThemeSwitchTransitionStyle.RADIAL_REVEAL,
                animationsEnabled = false,
                systemReduceMotion = false,
            ),
        )
        assertEquals(
            ThemeSwitchTransitionStyle.NONE,
            resolveEffectiveThemeSwitchTransitionStyle(
                preferred = ThemeSwitchTransitionStyle.CROSSFADE,
                animationsEnabled = true,
                systemReduceMotion = true,
            ),
        )
        assertEquals(
            ThemeSwitchTransitionStyle.RADIAL_REVEAL,
            resolveEffectiveThemeSwitchTransitionStyle(
                preferred = ThemeSwitchTransitionStyle.RADIAL_REVEAL,
                animationsEnabled = true,
                systemReduceMotion = false,
            ),
        )
    }

    @Test
    fun `radial reveal max radius reaches farthest corner`() {
        assertEquals(500f, resolveRadialRevealMaxRadius(Offset(0f, 0f), 300f, 400f), 0.01f)
        assertEquals(250f, resolveRadialRevealMaxRadius(Offset(150f, 200f), 300f, 400f), 0.01f)
        assertEquals(0f, resolveRadialRevealMaxRadius(Offset(10f, 10f), 0f, 400f), 0.01f)
    }

    @Test
    fun `snapshot overlay alpha reaches zero at completion`() {
        assertEquals(1f, resolveSnapshotOverlayAlpha(ThemeSwitchTransitionStyle.CROSSFADE, 0f), 0.001f)
        assertEquals(0.5f, resolveSnapshotOverlayAlpha(ThemeSwitchTransitionStyle.CROSSFADE, 0.5f), 0.001f)
        assertEquals(0f, resolveSnapshotOverlayAlpha(ThemeSwitchTransitionStyle.CROSSFADE, 1f), 0.001f)

        assertEquals(1f, resolveSnapshotOverlayAlpha(ThemeSwitchTransitionStyle.RADIAL_REVEAL, 0.8f), 0.001f)
        assertEquals(0f, resolveSnapshotOverlayAlpha(ThemeSwitchTransitionStyle.RADIAL_REVEAL, 1f), 0.001f)
        assertEquals(0f, resolveSnapshotOverlayAlpha(ThemeSwitchTransitionStyle.NONE, 0f), 0.001f)
    }

    @Test
    fun `disabled reason distinguishes reduce motion, animations off, and explicit none`() {
        assertNull(
            resolveThemeSwitchTransitionDisabledReason(
                preferred = ThemeSwitchTransitionStyle.NONE,
                animationsEnabled = false,
                systemReduceMotion = true,
            ),
        )
        assertEquals(
            ThemeSwitchTransitionDisabledReason.SYSTEM_REDUCE_MOTION,
            resolveThemeSwitchTransitionDisabledReason(
                preferred = ThemeSwitchTransitionStyle.RADIAL_REVEAL,
                animationsEnabled = false,
                systemReduceMotion = true,
            ),
        )
        assertEquals(
            ThemeSwitchTransitionDisabledReason.ANIMATIONS_DISABLED,
            resolveThemeSwitchTransitionDisabledReason(
                preferred = ThemeSwitchTransitionStyle.CROSSFADE,
                animationsEnabled = false,
                systemReduceMotion = false,
            ),
        )
        assertNull(
            resolveThemeSwitchTransitionDisabledReason(
                preferred = ThemeSwitchTransitionStyle.RADIAL_REVEAL,
                animationsEnabled = true,
                systemReduceMotion = false,
            ),
        )
    }

    @Test
    fun `awaitThemeStateCommit waits for delayed state change and times out safely when unchanged`() = runBlocking {
        val stateFlow = MutableStateFlow<Any>("light")
        val emitter = launch {
            delay(40)
            stateFlow.value = "dark"
        }
        val committed = awaitThemeStateCommit(
            beforeKey = "light",
            currentKeyFlow = stateFlow,
            timeoutMs = 300L,
        )
        emitter.join()
        assertTrue(committed)

        val unchanged = awaitThemeStateCommit(
            beforeKey = "dark",
            currentKeyFlow = stateFlow,
            timeoutMs = 40L,
        )
        assertFalse(unchanged)

        val skippedWhenUnspecified = awaitThemeStateCommit(
            beforeKey = Unit,
            currentKeyFlow = stateFlow,
            timeoutMs = 300L,
        )
        assertFalse(skippedWhenUnspecified)
    }
}
