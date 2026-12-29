package com.android.purebilibili.core.store

/** 小窗、音频和画质编辑共用一次存储快照；仅保存真实配置，不作为加载占位。 */
internal data class PlaybackPreferencesSettings(
    val miniPlayerMode: SettingsManager.MiniPlayerMode,
    val stopPlaybackOnExit: Boolean,
    val backgroundPlaybackEnabled: Boolean,
    val audioFocusEnabled: Boolean,
    val audioModeAutoPipEnabled: Boolean,
    val audioNowPlayingBarEnabled: Boolean,
    val audioNowPlayingBarImmersiveEnabled: Boolean,
    val audioNowPlayingBarOpensAudioMode: Boolean,
    val musicPlayerUiStyle: SettingsManager.MusicPlayerUiStyle = SettingsManager.MusicPlayerUiStyle.ALBUM,
    val musicLyricsUiStyle: SettingsManager.MusicLyricsUiStyle,
    val loudnessNormalizationEnabled: Boolean,
    val audioSpectrumEnabled: Boolean,
    val startupAutoPlayEnabled: Boolean,
    val listenVideoAutoResume: Boolean,
    val listenVideoHiddenSectionsRaw: String = "",
    val listenVideoDefaultSectionRaw: String = "",
    val wifiQuality: Int,
    val mobileQuality: Int,
    val autoHighestQualityEnabled: Boolean,
    val videoCodecPreference: String,
    val videoSecondCodecPreference: String,
    val defaultAudioQuality: Int,
    val dataSaverMode: SettingsManager.DataSaverMode,
    val playbackMediaCacheLimitPreset: PlaybackMediaCacheLimitPreset = PlaybackMediaCacheLimitPreset.MB_256,
    val playbackBandwidthLimitPreset: PlaybackBandwidthLimitPreset = PlaybackBandwidthLimitPreset.OFF,
    val playbackBandwidthLimitScope: PlaybackBandwidthLimitScope = PlaybackBandwidthLimitScope.FOLLOW_DATA_SAVER,
    val superIslandMediaShareEnabled: Boolean = true,
)

internal data class ResolvedPlaybackExitPreferences(
    val miniPlayerMode: SettingsManager.MiniPlayerMode,
    val stopPlaybackOnExit: Boolean,
    val backgroundPlaybackEnabled: Boolean,
)

internal fun resolveStoredPlaybackExitPreferences(
    rawMiniPlayerMode: Int?,
    rawStopPlaybackOnExit: Boolean?,
    rawBackgroundPlaybackEnabled: Boolean?,
): ResolvedPlaybackExitPreferences {
    val miniPlayerMode = SettingsManager.MiniPlayerMode.fromValue(
        rawMiniPlayerMode ?: SettingsManager.MiniPlayerMode.OFF.value
    )
    // 0.15.0 前 stop_playback_on_exit 默认 false、background_playback_enabled 默认 true。
    // 老用户若仅配置过小窗/画中画模式或单个开关，缺失项按旧默认值回退，避免升级后静默退化为停止播放。
    val impliesLegacyBackgroundActive =
        miniPlayerMode != SettingsManager.MiniPlayerMode.OFF ||
            rawBackgroundPlaybackEnabled == true ||
            rawStopPlaybackOnExit == false
    return ResolvedPlaybackExitPreferences(
        miniPlayerMode = miniPlayerMode,
        stopPlaybackOnExit = rawStopPlaybackOnExit ?: !impliesLegacyBackgroundActive,
        backgroundPlaybackEnabled = rawBackgroundPlaybackEnabled ?: impliesLegacyBackgroundActive,
    )
}
