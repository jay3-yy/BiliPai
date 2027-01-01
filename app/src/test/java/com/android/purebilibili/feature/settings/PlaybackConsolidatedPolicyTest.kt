package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.theme.AppUiScalePreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackConsolidatedPolicyTest {

    @Test
    fun exitBehavior_mapsLegacyFlagCombinationsConsistently() {
        // stopOnExit=true 或 backgroundPlayback=false 均视为停止播放
        assertEquals(
            PlaybackExitBehavior.STOP,
            resolvePlaybackExitBehavior(
                stopPlaybackOnExit = true,
                backgroundPlaybackEnabled = true,
                miniPlayerMode = SettingsManager.MiniPlayerMode.SYSTEM_PIP,
            ),
        )
        assertEquals(
            PlaybackExitBehavior.STOP,
            resolvePlaybackExitBehavior(
                stopPlaybackOnExit = false,
                backgroundPlaybackEnabled = false,
                miniPlayerMode = SettingsManager.MiniPlayerMode.IN_APP_ONLY,
            ),
        )
        assertEquals(
            PlaybackExitBehavior.BACKGROUND_AUDIO,
            resolvePlaybackExitBehavior(
                stopPlaybackOnExit = false,
                backgroundPlaybackEnabled = true,
                miniPlayerMode = SettingsManager.MiniPlayerMode.OFF,
            ),
        )
        assertEquals(
            PlaybackExitBehavior.IN_APP_MINI,
            resolvePlaybackExitBehavior(
                stopPlaybackOnExit = false,
                backgroundPlaybackEnabled = true,
                miniPlayerMode = SettingsManager.MiniPlayerMode.IN_APP_ONLY,
            ),
        )
        assertEquals(
            PlaybackExitBehavior.SYSTEM_PIP,
            resolvePlaybackExitBehavior(
                stopPlaybackOnExit = false,
                backgroundPlaybackEnabled = true,
                miniPlayerMode = SettingsManager.MiniPlayerMode.SYSTEM_PIP,
            ),
        )
        assertEquals(
            PlaybackExitBehavior.IN_APP_AND_PIP,
            resolvePlaybackExitBehavior(
                stopPlaybackOnExit = false,
                backgroundPlaybackEnabled = true,
                miniPlayerMode = SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP,
            ),
        )
        assertTrue(PlaybackExitBehavior.SYSTEM_PIP.supportsSystemPip)
        assertTrue(PlaybackExitBehavior.IN_APP_AND_PIP.supportsSystemPip)
        assertFalse(PlaybackExitBehavior.IN_APP_MINI.supportsSystemPip)
    }

    @Test
    fun splitPlaybackScenarios_roundTripAllNineIndependentCombinations() {
        for (inApp in InAppExitBehavior.entries) {
            for (appBg in AppBackgroundBehavior.entries) {
                val stored = resolveStoredPlaybackExitTriple(inApp, appBg)
                assertEquals(
                    inApp,
                    resolveInAppExitBehavior(
                        stopPlaybackOnExit = stored.stopPlaybackOnExit,
                        miniPlayerMode = stored.miniPlayerMode,
                    ),
                    "inApp mismatch for ($inApp, $appBg) -> $stored",
                )
                assertEquals(
                    appBg,
                    resolveAppBackgroundBehavior(
                        backgroundPlaybackEnabled = stored.backgroundPlaybackEnabled,
                        miniPlayerMode = stored.miniPlayerMode,
                    ),
                    "appBg mismatch for ($inApp, $appBg) -> $stored",
                )
            }
        }
    }

    @Test
    fun splitPlaybackScenarios_supportOfficialStopOnHomeWithAppBackgroundAudioAndPip() {
        val officialAudio = resolveStoredPlaybackExitTriple(
            inAppExit = InAppExitBehavior.STOP,
            appBackground = AppBackgroundBehavior.BACKGROUND_AUDIO,
        )
        assertTrue(officialAudio.stopPlaybackOnExit)
        assertTrue(officialAudio.backgroundPlaybackEnabled)
        assertEquals(SettingsManager.MiniPlayerMode.OFF, officialAudio.miniPlayerMode)

        val officialPip = resolveStoredPlaybackExitTriple(
            inAppExit = InAppExitBehavior.STOP,
            appBackground = AppBackgroundBehavior.SYSTEM_PIP,
        )
        assertTrue(officialPip.stopPlaybackOnExit)
        assertTrue(officialPip.backgroundPlaybackEnabled)
        assertEquals(SettingsManager.MiniPlayerMode.SYSTEM_PIP, officialPip.miniPlayerMode)

        val inAppMiniOnly = resolveStoredPlaybackExitTriple(
            inAppExit = InAppExitBehavior.IN_APP_MINI,
            appBackground = AppBackgroundBehavior.STOP,
        )
        assertFalse(inAppMiniOnly.stopPlaybackOnExit)
        assertFalse(inAppMiniOnly.backgroundPlaybackEnabled)
        assertEquals(SettingsManager.MiniPlayerMode.IN_APP_ONLY, inAppMiniOnly.miniPlayerMode)
    }

    @Test
    fun twoFingerSpeedMode_enforcesMutualExclusion() {
        assertEquals(TwoFingerSpeedGestureMode.OFF, resolveTwoFingerSpeedGestureMode(false, false))
        assertEquals(TwoFingerSpeedGestureMode.VERTICAL, resolveTwoFingerSpeedGestureMode(true, false))
        assertEquals(TwoFingerSpeedGestureMode.HORIZONTAL, resolveTwoFingerSpeedGestureMode(false, true))
        // 旧配置两项同时为 true 时优先垂直方向，避免状态歧义
        assertEquals(TwoFingerSpeedGestureMode.VERTICAL, resolveTwoFingerSpeedGestureMode(true, true))
    }

    @Test
    fun videoNoteDisplayMode_mergesEnableAndCollapseStates() {
        assertEquals(VideoNoteDisplayMode.OFF, resolveVideoNoteDisplayMode(noteEnabled = false, defaultCollapsed = false))
        assertEquals(VideoNoteDisplayMode.COLLAPSED, resolveVideoNoteDisplayMode(noteEnabled = true, defaultCollapsed = true))
        assertEquals(VideoNoteDisplayMode.EXPANDED, resolveVideoNoteDisplayMode(noteEnabled = true, defaultCollapsed = false))
    }

    @Test
    fun unifiedDisplayScale_preservesLegacyPresetAndDpiOverride() {
        assertEquals(
            UnifiedDisplayScaleOption.STANDARD,
            resolveUnifiedDisplayScaleOption(AppUiScalePreset.STANDARD, dpiOverridePercent = 0),
        )
        assertEquals(
            UnifiedDisplayScaleOption.PERCENT_90,
            resolveUnifiedDisplayScaleOption(AppUiScalePreset.COMPACT, dpiOverridePercent = 0),
        )
        assertEquals(
            UnifiedDisplayScaleOption.PERCENT_105,
            resolveUnifiedDisplayScaleOption(AppUiScalePreset.COMFORTABLE, dpiOverridePercent = 0),
        )
        assertEquals(
            UnifiedDisplayScaleOption.PERCENT_115,
            resolveUnifiedDisplayScaleOption(AppUiScalePreset.LARGE, dpiOverridePercent = 0),
        )
        assertEquals(
            UnifiedDisplayScaleOption.PERCENT_95,
            resolveUnifiedDisplayScaleOption(AppUiScalePreset.LARGE, dpiOverridePercent = 95),
        )
        assertEquals(
            UnifiedDisplayScaleOption.PERCENT_110,
            resolveUnifiedDisplayScaleOption(AppUiScalePreset.STANDARD, dpiOverridePercent = 110),
        )
    }

    @Test
    fun bottomBarScrollDisplayMode_unifiesVisibilityAndScrollCompactFlags() {
        assertEquals(
            BottomBarScrollDisplayMode.ALWAYS_EXPANDED,
            resolveBottomBarScrollDisplayMode(
                visibilityMode = SettingsManager.BottomBarVisibilityMode.ALWAYS_VISIBLE,
                scrollCompactEnabled = false,
                linkedDockMergeEnabled = false,
            ),
        )
        assertEquals(
            BottomBarScrollDisplayMode.SCROLL_COMPACT,
            resolveBottomBarScrollDisplayMode(
                visibilityMode = SettingsManager.BottomBarVisibilityMode.ALWAYS_VISIBLE,
                scrollCompactEnabled = true,
                linkedDockMergeEnabled = false,
            ),
        )
        assertEquals(
            BottomBarScrollDisplayMode.SCROLL_HIDE,
            resolveBottomBarScrollDisplayMode(
                visibilityMode = SettingsManager.BottomBarVisibilityMode.SCROLL_HIDE,
                scrollCompactEnabled = true,
                linkedDockMergeEnabled = true,
            ),
        )
        assertEquals(
            BottomBarScrollDisplayMode.ALWAYS_HIDE,
            resolveBottomBarScrollDisplayMode(
                visibilityMode = SettingsManager.BottomBarVisibilityMode.ALWAYS_HIDDEN,
                scrollCompactEnabled = false,
                linkedDockMergeEnabled = false,
            ),
        )
    }
}
