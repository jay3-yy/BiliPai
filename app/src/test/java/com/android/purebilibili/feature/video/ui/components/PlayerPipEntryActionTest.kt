package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.core.store.SettingsManager
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerPipEntryActionTest {

    @Test
    fun systemPipModesUseSystemPipWhenSupported() {
        assertEquals(
            PlayerPipEntryAction.SystemPip,
            resolvePlayerPipEntryAction(
                mode = SettingsManager.MiniPlayerMode.SYSTEM_PIP,
                systemPipSupported = true,
            ),
        )
        assertEquals(
            PlayerPipEntryAction.SystemPip,
            resolvePlayerPipEntryAction(
                mode = SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP,
                systemPipSupported = true,
            ),
        )
    }

    @Test
    fun inAppModeKeepsMiniPlayerEntry() {
        assertEquals(
            PlayerPipEntryAction.InAppMini,
            resolvePlayerPipEntryAction(
                mode = SettingsManager.MiniPlayerMode.IN_APP_ONLY,
                systemPipSupported = true,
            ),
        )
        assertEquals(
            PlayerPipEntryAction.InAppMini,
            resolvePlayerPipEntryAction(
                mode = SettingsManager.MiniPlayerMode.OFF,
                systemPipSupported = true,
            ),
        )
    }

    @Test
    fun systemPipModeFallsBackToMiniWhenDeviceDoesNotSupportPip() {
        assertEquals(
            PlayerPipEntryAction.InAppMini,
            resolvePlayerPipEntryAction(
                mode = SettingsManager.MiniPlayerMode.SYSTEM_PIP,
                systemPipSupported = false,
            ),
        )
    }

    @Test
    fun systemPipModeFallsBackToMiniWhenExitStopOrBackgroundDisabled() {
        assertEquals(
            PlayerPipEntryAction.InAppMini,
            resolvePlayerPipEntryAction(
                mode = SettingsManager.MiniPlayerMode.SYSTEM_PIP,
                systemPipSupported = true,
                stopPlaybackOnExit = true,
                backgroundPlaybackEnabled = true,
            ),
        )
        assertEquals(
            PlayerPipEntryAction.InAppMini,
            resolvePlayerPipEntryAction(
                mode = SettingsManager.MiniPlayerMode.SYSTEM_PIP,
                systemPipSupported = true,
                stopPlaybackOnExit = false,
                backgroundPlaybackEnabled = false,
            ),
        )
    }
}
