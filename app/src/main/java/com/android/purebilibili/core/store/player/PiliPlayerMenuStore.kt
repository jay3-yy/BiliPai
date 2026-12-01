package com.android.purebilibili.core.store.player

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.store.settingsDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Player amplification is independent of Android's music-stream volume. */
object PiliPlayerMenuStore {
    private val amplificationKey = floatPreferencesKey("pili_player_amplification")
    private val audioEffectPresetKey = stringPreferencesKey("pili_player_audio_effect_preset")
    private val monoAudioEnabledKey = booleanPreferencesKey("pili_player_mono_audio_enabled")
    private val bluetoothSafeGainEnabledKey = booleanPreferencesKey("pili_bt_safe_gain_enabled")
    private val bluetoothDisconnectRewindEnabledKey = booleanPreferencesKey("pili_bt_disconnect_rewind_enabled")
    private val bluetoothHeadphoneHiResPolicyKey = booleanPreferencesKey("pili_bt_headphone_hires_policy")
    private val bluetoothMediaButtonBehaviorKey = stringPreferencesKey("pili_bt_media_button_behavior")
    private val exitAppKey = booleanPreferencesKey("pili_sleep_exit_app")
    // 与设置页共用同一个 key。原先播放界面单独存 "pili_player_cdn_service"，
    // 和设置页的 "playback_cdn_preference" 互不相通，表现为「设置里选了 ali，
    // 播放界面仍然显示基础URL，而且只有播放界面里的选择真正生效」。
    private val cdnServiceKey = stringPreferencesKey("playback_cdn_preference")

    fun cdnService(context: Context): Flow<String> = context.settingsDataStore.data.map {
        cdnServiceStorageToName(
            it[cdnServiceKey] ?: com.android.purebilibili.feature.plugin.PlaybackCdnPreference.DEFAULT.storageValue
        )
    }

    suspend fun setCdnService(context: Context, service: String) {
        context.settingsDataStore.edit { it[cdnServiceKey] = cdnServiceNameToStorage(service) }
    }

    /** 设置页存的 storageValue → 播放界面使用的枚举名。 */
    private fun cdnServiceStorageToName(value: String): String = when (value) {
        "base_url" -> "BASE"
        "backup_url" -> "BACKUP"
        "08c" -> "HW_08C"
        "08h" -> "HW_08H"
        "08ct" -> "HW_08CT"
        "tf_hw" -> "TF_HW"
        "tf_tx" -> "TF_TX"
        "hk_bcache" -> "HK_BCACHE"
        else -> value.uppercase()
    }

    /** 播放界面的枚举名 → 设置页使用的 storageValue。 */
    private fun cdnServiceNameToStorage(name: String): String = when (name) {
        "BASE" -> "base_url"
        "BACKUP" -> "backup_url"
        "HW_08C" -> "08c"
        "HW_08H" -> "08h"
        "HW_08CT" -> "08ct"
        "TF_HW" -> "tf_hw"
        "TF_TX" -> "tf_tx"
        "HK_BCACHE" -> "hk_bcache"
        else -> name.lowercase()
    }

    fun amplification(context: Context): Flow<Float> = context.settingsDataStore.data.map {
        (it[amplificationKey] ?: 1f).coerceIn(1f, 3f)
    }
    suspend fun setAmplification(context: Context, value: Float) {
        context.settingsDataStore.edit { it[amplificationKey] = value.coerceIn(1f, 3f) }
    }
    fun audioEffectPreset(context: Context): Flow<com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset> =
        context.settingsDataStore.data.map {
            com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.fromStorageKey(it[audioEffectPresetKey])
        }
    suspend fun setAudioEffectPreset(
        context: Context,
        preset: com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset,
    ) {
        context.settingsDataStore.edit { it[audioEffectPresetKey] = preset.storageKey }
    }
    fun monoAudioEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[monoAudioEnabledKey] ?: false }
    suspend fun setMonoAudioEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[monoAudioEnabledKey] = enabled }
    }
    fun bluetoothSafeGainEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[bluetoothSafeGainEnabledKey] ?: true }
    suspend fun setBluetoothSafeGainEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[bluetoothSafeGainEnabledKey] = enabled }
    }
    fun bluetoothDisconnectRewindEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[bluetoothDisconnectRewindEnabledKey] ?: true }
    suspend fun setBluetoothDisconnectRewindEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[bluetoothDisconnectRewindEnabledKey] = enabled }
    }
    fun bluetoothHeadphoneHiResPolicyEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[bluetoothHeadphoneHiResPolicyKey] ?: false }
    suspend fun setBluetoothHeadphoneHiResPolicyEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[bluetoothHeadphoneHiResPolicyKey] = enabled }
    }
    fun bluetoothMediaButtonBehavior(context: Context): Flow<com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior> =
        context.settingsDataStore.data.map {
            com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.fromStorageKey(
                it[bluetoothMediaButtonBehaviorKey]
            )
        }
    suspend fun setBluetoothMediaButtonBehavior(
        context: Context,
        behavior: com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior,
    ) {
        context.settingsDataStore.edit { it[bluetoothMediaButtonBehaviorKey] = behavior.storageKey }
    }
    internal fun deviceAudioEffectPresets(context: Context):
        Flow<Map<String, com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset>> =
        context.settingsDataStore.data.map { preferences ->
            preferences.asMap().mapNotNull { (key, value) ->
                if (!key.name.startsWith("pili_device_audio_preset_") || value !is String) null
                else key.name.removePrefix("pili_device_audio_preset_") to
                    com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.fromStorageKey(value)
            }.toMap()
        }

    internal fun audioEffectPresetForRoute(
        context: Context,
        deviceKey: String?,
    ): Flow<com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset> =
        kotlinx.coroutines.flow.combine(audioEffectPreset(context), deviceAudioEffectPresets(context)) { fallback, presets ->
            deviceKey?.let(presets::get) ?: fallback
        }

    suspend fun setDeviceAudioEffectPreset(
        context: Context,
        deviceKey: String,
        preset: com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset,
    ) {
        context.settingsDataStore.edit {
            it[stringPreferencesKey("pili_device_audio_preset_$deviceKey")] = preset.storageKey
        }
    }
    internal fun audioSyncOffsets(context: Context): Flow<Map<String, Int>> =
        context.settingsDataStore.data.map { preferences ->
            preferences.asMap().mapNotNull { (key, value) ->
                if (!key.name.startsWith("pili_device_av_sync_ms_") || value !is Int) null
                else key.name.removePrefix("pili_device_av_sync_ms_") to
                    com.android.purebilibili.core.player.audio.clampBluetoothAvSyncOffsetMs(value)
            }.toMap()
        }

    fun deviceAudioSyncOffsetMs(
        context: Context,
        deviceKey: String,
    ): Flow<Int> =
        context.settingsDataStore.data.map { prefs ->
            com.android.purebilibili.core.player.audio.clampBluetoothAvSyncOffsetMs(
                prefs[intPreferencesKey("pili_device_av_sync_ms_$deviceKey")] ?: 0
            )
        }
    suspend fun setDeviceAudioSyncOffsetMs(
        context: Context,
        deviceKey: String,
        offsetMs: Int,
    ) {
        val clamped = com.android.purebilibili.core.player.audio.clampBluetoothAvSyncOffsetMs(offsetMs)
        context.settingsDataStore.edit {
            it[intPreferencesKey("pili_device_av_sync_ms_$deviceKey")] = clamped
        }
    }
    fun sleepExitApp(context: Context): Flow<Boolean> = context.settingsDataStore.data.map { it[exitAppKey] ?: false }
    suspend fun setSleepExitApp(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[exitAppKey] = value }
    }
    fun reversedPages(context: Context, bvid: String): Flow<Boolean> =
        context.settingsDataStore.data.map { it[booleanPreferencesKey("pili_player_reverse_$bvid")] ?: false }
    suspend fun setReversedPages(context: Context, bvid: String, value: Boolean) {
        context.settingsDataStore.edit { it[booleanPreferencesKey("pili_player_reverse_$bvid")] = value }
    }
}
