package com.android.purebilibili.core.store

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.store.player.DEFAULT_AUDIO_QUALITY_FOLLOW_LAST
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackPreferencesSettingsTest {
    @Test
    fun absentPreferencesUsePersistedDefaults() {
        val settings = SettingsManager.mapPlaybackPreferencesSettings(mutablePreferencesOf())
        assertEquals(SettingsManager.MiniPlayerMode.OFF, settings.miniPlayerMode)
        assertTrue(settings.stopPlaybackOnExit)
        assertFalse(settings.backgroundPlaybackEnabled)
        assertTrue(settings.superIslandMediaShareEnabled)
        assertTrue(settings.audioNowPlayingBarEnabled)
        assertEquals(80, settings.wifiQuality)
        assertEquals(64, settings.mobileQuality)
        assertEquals("hev1", settings.videoCodecPreference)
        assertEquals("avc1", settings.videoSecondCodecPreference)
        assertEquals(DEFAULT_AUDIO_QUALITY_FOLLOW_LAST, settings.defaultAudioQuality)
        assertEquals(SettingsManager.DataSaverMode.OFF, settings.dataSaverMode)
        assertEquals(SettingsManager.MusicPlayerUiStyle.ALBUM, settings.musicPlayerUiStyle)
    }

    @Test
    fun listenEntryResumeIsIndependentOfPlayerStartup() {
        val old = SettingsManager.mapPlaybackPreferencesSettings(mutablePreferencesOf(
            booleanPreferencesKey("startup_auto_play_enabled") to true
        ))
        assertTrue(old.startupAutoPlayEnabled)
        assertFalse(old.listenVideoAutoResume)
        val enabled = SettingsManager.mapPlaybackPreferencesSettings(mutablePreferencesOf(
            booleanPreferencesKey("listen_video_auto_resume") to true
        ))
        assertTrue(enabled.listenVideoAutoResume)
        assertFalse(enabled.startupAutoPlayEnabled)
    }

    @Test
    fun oneSnapshotPreservesIndependentMiniPlayerAndQualityChoices() {
        val settings = SettingsManager.mapPlaybackPreferencesSettings(mutablePreferencesOf(
            intPreferencesKey("mini_player_mode") to 3,
            booleanPreferencesKey("stop_playback_on_exit") to true,
            booleanPreferencesKey("background_playback_enabled") to false,
            booleanPreferencesKey("super_island_media_share_enabled") to false,
            booleanPreferencesKey("audio_now_playing_bar_enabled") to false,
            intPreferencesKey("wifi_default_quality") to 120,
            intPreferencesKey("mobile_default_quality") to 32,
            booleanPreferencesKey("auto_highest_quality") to true,
            stringPreferencesKey("video_codec_preference") to "av01",
            intPreferencesKey("default_audio_quality") to 30280,
            intPreferencesKey("data_saver_mode") to SettingsManager.DataSaverMode.OFF.value,
            intPreferencesKey("music_player_ui_style") to SettingsManager.MusicPlayerUiStyle.PODCAST.value,
        ))
        assertEquals(SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP, settings.miniPlayerMode)
        assertTrue(settings.stopPlaybackOnExit)
        assertFalse(settings.backgroundPlaybackEnabled)
        assertFalse(settings.superIslandMediaShareEnabled)
        assertFalse(settings.audioNowPlayingBarEnabled)
        assertEquals(120, settings.wifiQuality)
        assertEquals(32, settings.mobileQuality)
        assertTrue(settings.autoHighestQualityEnabled)
        assertEquals("av01", settings.videoCodecPreference)
        assertEquals(30280, settings.defaultAudioQuality)
        assertEquals(SettingsManager.DataSaverMode.OFF, settings.dataSaverMode)
        assertEquals(SettingsManager.MusicPlayerUiStyle.PODCAST, settings.musicPlayerUiStyle)
    }

    @Test
    fun unsupportedModeValuesKeepExistingFallbacks() {
        val settings = SettingsManager.mapPlaybackPreferencesSettings(mutablePreferencesOf(
            intPreferencesKey("mini_player_mode") to -1,
            intPreferencesKey("music_player_ui_style") to -1,
            intPreferencesKey("music_lyrics_ui_style") to -1,
        ))
        assertEquals(SettingsManager.MiniPlayerMode.OFF, settings.miniPlayerMode)
        assertEquals(SettingsManager.MusicPlayerUiStyle.ALBUM, settings.musicPlayerUiStyle)
        assertEquals(SettingsManager.MusicLyricsUiStyle.ARC, settings.musicLyricsUiStyle)
    }

    @Test
    fun legacyMiniPlayerModeWithoutExitFlagsPreservesPipAndBackgroundPlayback() {
        val pipOnly = SettingsManager.mapPlaybackPreferencesSettings(mutablePreferencesOf(
            intPreferencesKey("mini_player_mode") to SettingsManager.MiniPlayerMode.SYSTEM_PIP.value,
        ))
        assertEquals(SettingsManager.MiniPlayerMode.SYSTEM_PIP, pipOnly.miniPlayerMode)
        assertFalse(pipOnly.stopPlaybackOnExit)
        assertTrue(pipOnly.backgroundPlaybackEnabled)

        val both = SettingsManager.mapPlaybackPreferencesSettings(mutablePreferencesOf(
            intPreferencesKey("mini_player_mode") to SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP.value,
        ))
        assertEquals(SettingsManager.MiniPlayerMode.IN_APP_AND_SYSTEM_PIP, both.miniPlayerMode)
        assertFalse(both.stopPlaybackOnExit)
        assertTrue(both.backgroundPlaybackEnabled)

        val explicitStopStillWins = resolveStoredPlaybackExitPreferences(
            rawMiniPlayerMode = SettingsManager.MiniPlayerMode.SYSTEM_PIP.value,
            rawStopPlaybackOnExit = true,
            rawBackgroundPlaybackEnabled = null,
        )
        assertTrue(explicitStopStillWins.stopPlaybackOnExit)

        val explicitBgEnabledAlone = resolveStoredPlaybackExitPreferences(
            rawMiniPlayerMode = null,
            rawStopPlaybackOnExit = null,
            rawBackgroundPlaybackEnabled = true,
        )
        assertFalse(explicitBgEnabledAlone.stopPlaybackOnExit)
        assertTrue(explicitBgEnabledAlone.backgroundPlaybackEnabled)

        val explicitStopDisabledAlone = resolveStoredPlaybackExitPreferences(
            rawMiniPlayerMode = null,
            rawStopPlaybackOnExit = false,
            rawBackgroundPlaybackEnabled = null,
        )
        assertFalse(explicitStopDisabledAlone.stopPlaybackOnExit)
        assertTrue(explicitStopDisabledAlone.backgroundPlaybackEnabled)
    }

    @Test
    fun musicPlayerUiStyleSupportsLyricsOnlyAndCyclesThreeWays() {
        val settings = SettingsManager.mapPlaybackPreferencesSettings(
            mutablePreferencesOf(
                intPreferencesKey("music_player_ui_style") to SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY.value,
            )
        )
        assertEquals(SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY, settings.musicPlayerUiStyle)
        assertEquals(SettingsManager.MusicPlayerUiStyle.PODCAST, SettingsManager.MusicPlayerUiStyle.ALBUM.next())
        assertEquals(SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY, SettingsManager.MusicPlayerUiStyle.PODCAST.next())
        assertEquals(SettingsManager.MusicPlayerUiStyle.ALBUM, SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY.next())
    }
}
