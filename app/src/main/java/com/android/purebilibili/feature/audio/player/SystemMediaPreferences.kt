package com.android.purebilibili.feature.audio.player

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset
import com.android.purebilibili.core.store.MultiProcessPreferences
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.dataStore
import com.android.purebilibili.core.store.player.PiliPlayerMenuStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

internal data class BackgroundAudioEffectPreferences(
    val preset: PlayerAudioEffectPreset = PlayerAudioEffectPreset.OFF,
    val amplification: Float = 1f,
    val devicePresets: Map<String, PlayerAudioEffectPreset> = emptyMap(),
    val bluetoothSafeGainEnabled: Boolean = true,
    val monoAudioEnabled: Boolean = false,
    val bluetoothDisconnectRewindEnabled: Boolean = true,
    val bluetoothMediaButtonBehavior: com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior =
        com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.QUEUE_TRACK,
    val loudnessNormalizationEnabled: Boolean = false,
    val audioFocusEnabled: Boolean = true,
)

/** 主进程读取设置，音频进程只读镜像，避免跨进程同时打开单进程设置 DataStore。 */
internal object SystemMediaPreferences {
    private val libraryProtectionKey = booleanPreferencesKey("protected_library")
    private val privateHistory = booleanPreferencesKey("private_history")
    private val audioEffectPresetKey = stringPreferencesKey("audio_effect_preset")
    private val audioAmplificationKey = floatPreferencesKey("audio_amplification")
    private val devicePresetsKey = stringPreferencesKey("device_audio_presets")
    private val bluetoothSafeGainKey = booleanPreferencesKey("bt_safe_gain_enabled")
    private val devicePresetsSerializer = MapSerializer(String.serializer(), String.serializer())
    private val monoAudioEnabledKey = booleanPreferencesKey("mono_audio_enabled")
    private val bluetoothDisconnectRewindKey = booleanPreferencesKey("bt_disconnect_rewind_enabled")
    private val bluetoothMediaButtonBehaviorKey = stringPreferencesKey("bt_media_button_behavior")
    private val headphoneHiResPolicyKey = booleanPreferencesKey("bt_headphone_hires_policy_enabled")
    private val superIslandMediaShareKey = booleanPreferencesKey("super_island_media_share_enabled")
    private val loudnessNormalizationKey = booleanPreferencesKey("loudness_normalization_enabled")
    private val audioFocusEnabledKey = booleanPreferencesKey("audio_focus_enabled")
    private val sleepTimerFadeEnabledKey = booleanPreferencesKey("sleep_timer_fade_out_enabled")
    private val sleepTimerFadeDurationSecKey = intPreferencesKey("sleep_timer_fade_duration_sec")

    suspend fun observe(context: Context) {
        val baseFlow = combine(
            SettingsManager.getPrivacyContentAuthenticationEnabled(context),
            SettingsManager.getPrivacyModeEnabled(context),
            context.dataStore.data.map { it[androidx.datastore.preferences.core.longPreferencesKey("session_mid")] }.distinctUntilChanged(),
            PiliPlayerMenuStore.audioEffectPreset(context),
            PiliPlayerMenuStore.amplification(context),
        ) { locked, privacy, accountMid, preset, amplification ->
            AudioMirrorSnapshot(locked, privacy, accountMid, preset, amplification)
        }
        var loudnessBackfilled = false
        combine(
            baseFlow,
            SettingsManager.getSuperIslandMediaShareEnabled(context),
            PiliPlayerMenuStore.monoAudioEnabled(context),
            PiliPlayerMenuStore.bluetoothDisconnectRewindEnabled(context),
            PiliPlayerMenuStore.bluetoothMediaButtonBehavior(context),
        ) { mirror, superIslandShare, monoEnabled, disconnectRewind, mediaButtonBehavior ->
            mirror.copy(
                superIslandMediaShareEnabled = superIslandShare,
                monoAudioEnabled = monoEnabled,
                bluetoothDisconnectRewindEnabled = disconnectRewind,
                bluetoothMediaButtonBehavior = mediaButtonBehavior,
            )
        }.combine(PiliPlayerMenuStore.deviceAudioEffectPresets(context)) { mirror, presets ->
            mirror.copy(devicePresets = presets)
        }.combine(PiliPlayerMenuStore.bluetoothSafeGainEnabled(context)) { mirror, enabled ->
            mirror.copy(bluetoothSafeGainEnabled = enabled)
        }.combine(PiliPlayerMenuStore.bluetoothHeadphoneHiResPolicyEnabled(context)) { mirror, enabled ->
            mirror.copy(headphoneHiResPolicyEnabled = enabled)
        }.combine(SettingsManager.getLoudnessNormalizationEnabled(context)) { mirror, enabled ->
            mirror.copy(loudnessNormalizationEnabled = enabled)
        }.combine(SettingsManager.getAudioFocusEnabled(context)) { mirror, enabled ->
            mirror.copy(audioFocusEnabled = enabled)
        }.combine(SettingsManager.observeSleepTimerFadeConfig(context)) { mirror, fadeConfig ->
            mirror.copy(
                sleepTimerFadeEnabled = fadeConfig.fadeEnabled,
                sleepTimerFadeDurationSec = fadeConfig.fadeDurationSec,
            )
        }.distinctUntilChanged()
            .collect { mirror ->
                if (!loudnessBackfilled) {
                    loudnessBackfilled = true
                    // 存量升级回填：仅在启动首轮校验，避免后续变更时与写入方竞态抖动。
                    val miniPlayerPrefs = context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
                    if (miniPlayerPrefs.getBoolean("loudness_normalization_enabled", false) != mirror.loudnessNormalizationEnabled) {
                        miniPlayerPrefs.edit().putBoolean("loudness_normalization_enabled", mirror.loudnessNormalizationEnabled).apply()
                    }
                }
                MultiProcessPreferences.get(context, "system_media_preferences").edit {
                    it[libraryProtectionKey] = mirror.locked
                    it[privateHistory] = mirror.privacy
                    it[audioEffectPresetKey] = mirror.preset.storageKey
                    it[audioAmplificationKey] = mirror.amplification
                    it[devicePresetsKey] = Json.encodeToString(
                        devicePresetsSerializer, mirror.devicePresets.mapValues { entry -> entry.value.storageKey },
                    )
                    it[bluetoothSafeGainKey] = mirror.bluetoothSafeGainEnabled
                    it[monoAudioEnabledKey] = mirror.monoAudioEnabled
                    it[bluetoothDisconnectRewindKey] = mirror.bluetoothDisconnectRewindEnabled
                    it[bluetoothMediaButtonBehaviorKey] = mirror.bluetoothMediaButtonBehavior.storageKey
                    it[headphoneHiResPolicyKey] = mirror.headphoneHiResPolicyEnabled
                    it[superIslandMediaShareKey] = mirror.superIslandMediaShareEnabled
                    it[loudnessNormalizationKey] = mirror.loudnessNormalizationEnabled
                    it[audioFocusEnabledKey] = mirror.audioFocusEnabled
                    it[sleepTimerFadeEnabledKey] = mirror.sleepTimerFadeEnabled
                    it[sleepTimerFadeDurationSecKey] = mirror.sleepTimerFadeDurationSec
                }
                com.android.purebilibili.feature.widget.PlaybackWidgetProvider.requestUpdate(context)
                com.android.purebilibili.feature.widget.WatchLaterBangumiWidgetProvider.requestUpdate(context)
                com.android.purebilibili.feature.tile.BackgroundAudioTileService.requestListeningState(context)
                com.android.purebilibili.feature.tile.IncognitoModeTileService.requestListeningState(context)
            }
    }

    private data class AudioMirrorSnapshot(
        val locked: Boolean,
        val privacy: Boolean,
        val accountMid: Long?,
        val preset: PlayerAudioEffectPreset,
        val amplification: Float,
        val devicePresets: Map<String, PlayerAudioEffectPreset> = emptyMap(),
        val bluetoothSafeGainEnabled: Boolean = true,
        val monoAudioEnabled: Boolean = false,
        val bluetoothDisconnectRewindEnabled: Boolean = true,
        val bluetoothMediaButtonBehavior: com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior =
            com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.QUEUE_TRACK,
        val superIslandMediaShareEnabled: Boolean = true,
        val headphoneHiResPolicyEnabled: Boolean = false,
        val loudnessNormalizationEnabled: Boolean = false,
        val audioFocusEnabled: Boolean = true,
        val sleepTimerFadeEnabled: Boolean = true,
        val sleepTimerFadeDurationSec: Int = SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC,
    )

    fun observeSleepTimerFadePreferences(context: Context): Flow<SleepTimerFadeConfig> =
        MultiProcessPreferences.get(context, "system_media_preferences").data.map { prefs ->
            SleepTimerFadeConfig(
                fadeEnabled = prefs[sleepTimerFadeEnabledKey] ?: true,
                fadeDurationSec = normalizeSleepTimerFadeDurationSec(
                    prefs[sleepTimerFadeDurationSecKey] ?: SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC
                ),
            )
        }.distinctUntilChanged()

    fun observeHeadphoneHiResPolicyEnabled(context: Context): Flow<Boolean> =
        MultiProcessPreferences.get(context, "system_media_preferences").data
            .map { it[headphoneHiResPolicyKey] ?: false }
            .distinctUntilChanged()

    fun observeSuperIslandMediaShareEnabled(context: Context): Flow<Boolean> =
        MultiProcessPreferences.get(context, "system_media_preferences").data
            .map { prefs -> prefs[superIslandMediaShareKey] ?: true }
            .distinctUntilChanged()

    fun observeAudioEffectPreferences(context: Context): Flow<BackgroundAudioEffectPreferences> =
        MultiProcessPreferences.get(context, "system_media_preferences").data.map { prefs ->
            BackgroundAudioEffectPreferences(
                preset = PlayerAudioEffectPreset.fromStorageKey(prefs[audioEffectPresetKey]),
                amplification = (prefs[audioAmplificationKey] ?: 1f).coerceIn(1f, 3f),
                devicePresets = prefs[devicePresetsKey]?.let { encoded ->
                    runCatching { Json.decodeFromString(devicePresetsSerializer, encoded) }.getOrNull()
                }.orEmpty().mapValues { PlayerAudioEffectPreset.fromStorageKey(it.value) },
                bluetoothSafeGainEnabled = prefs[bluetoothSafeGainKey] ?: true,
                monoAudioEnabled = prefs[monoAudioEnabledKey] ?: false,
                bluetoothDisconnectRewindEnabled = prefs[bluetoothDisconnectRewindKey] ?: true,
                bluetoothMediaButtonBehavior = com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior
                    .fromStorageKey(prefs[bluetoothMediaButtonBehaviorKey]),
                loudnessNormalizationEnabled = prefs[loudnessNormalizationKey] ?: false,
                audioFocusEnabled = prefs[audioFocusEnabledKey] ?: true,
            )
        }.distinctUntilChanged()

    suspend fun audioFocusEnabled(context: Context): Boolean =
        MultiProcessPreferences.get(context, "system_media_preferences").data.first()[audioFocusEnabledKey] ?: true

    suspend fun updatePrivateHistory(context: Context, privateEnabled: Boolean) {
        MultiProcessPreferences.get(context, "system_media_preferences").edit {
            it[privateHistory] = privateEnabled
        }
    }

    suspend fun libraryProtected(context: Context): Boolean =
        MultiProcessPreferences.get(context, "system_media_preferences").data.first()[libraryProtectionKey] ?: true

    suspend fun reportHistory(context: Context): Boolean =
        MultiProcessPreferences.get(context, "system_media_preferences").data.first()[privateHistory] == false
}
