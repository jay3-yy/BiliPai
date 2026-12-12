package com.android.purebilibili.core.store

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AudioModeAutoPipSettingsPolicyTest {

    @Test
    fun `audio mode auto pip toggle is enabled for modes that support system pip`() {
        assertFalse(SettingsManager.shouldEnableAudioModeAutoPipToggle(SettingsManager.MiniPlayerMode.OFF))
        assertFalse(SettingsManager.shouldEnableAudioModeAutoPipToggle(SettingsManager.MiniPlayerMode.IN_APP_ONLY))
        assertTrue(SettingsManager.shouldEnableAudioModeAutoPipToggle(SettingsManager.MiniPlayerMode.SYSTEM_PIP))
        assertTrue(SettingsManager.shouldEnableAudioModeAutoPipToggle(SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP))
    }

    @Test
    fun `pip no danmaku toggle is enabled only for modes that support system pip`() {
        assertFalse(SettingsManager.shouldEnablePipNoDanmakuToggle(SettingsManager.MiniPlayerMode.OFF))
        assertFalse(SettingsManager.shouldEnablePipNoDanmakuToggle(SettingsManager.MiniPlayerMode.IN_APP_ONLY))
        assertTrue(SettingsManager.shouldEnablePipNoDanmakuToggle(SettingsManager.MiniPlayerMode.SYSTEM_PIP))
        assertTrue(SettingsManager.shouldEnablePipNoDanmakuToggle(SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP))
    }
}
