package com.android.purebilibili.core.store.player

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.store.settingsDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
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

    fun amplification(context: Context): Flow<Float> = context.settingsDataStore.data
        .map { (it[amplificationKey] ?: 1f).coerceIn(1f, 3f) }
        .distinctUntilChanged()
    suspend fun setAmplification(context: Context, value: Float) {
        context.settingsDataStore.edit { it[amplificationKey] = value.coerceIn(1f, 3f) }
    }
    fun audioEffectPreset(context: Context): Flow<com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset> =
        context.settingsDataStore.data
            .map {
                com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.fromStorageKey(it[audioEffectPresetKey])
            }
            .distinctUntilChanged()
    suspend fun setAudioEffectPreset(
        context: Context,
        preset: com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset,
    ) {
        context.settingsDataStore.edit { it[audioEffectPresetKey] = preset.storageKey }
    }
    fun monoAudioEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[monoAudioEnabledKey] ?: false }.distinctUntilChanged()
    suspend fun setMonoAudioEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[monoAudioEnabledKey] = enabled }
    }
    fun bluetoothSafeGainEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[bluetoothSafeGainEnabledKey] ?: true }.distinctUntilChanged()
    suspend fun setBluetoothSafeGainEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[bluetoothSafeGainEnabledKey] = enabled }
    }
    fun bluetoothDisconnectRewindEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[bluetoothDisconnectRewindEnabledKey] ?: true }.distinctUntilChanged()
    suspend fun setBluetoothDisconnectRewindEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[bluetoothDisconnectRewindEnabledKey] = enabled }
    }
    fun bluetoothHeadphoneHiResPolicyEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[bluetoothHeadphoneHiResPolicyKey] ?: false }.distinctUntilChanged()
    suspend fun setBluetoothHeadphoneHiResPolicyEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[bluetoothHeadphoneHiResPolicyKey] = enabled }
    }
    fun bluetoothMediaButtonBehavior(context: Context): Flow<com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior> =
        context.settingsDataStore.data
            .map {
                com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior.fromStorageKey(
                    it[bluetoothMediaButtonBehaviorKey]
                )
            }
            .distinctUntilChanged()
    suspend fun setBluetoothMediaButtonBehavior(
        context: Context,
        behavior: com.android.purebilibili.core.player.audio.BluetoothMediaButtonBehavior,
    ) {
        context.settingsDataStore.edit { it[bluetoothMediaButtonBehaviorKey] = behavior.storageKey }
    }
    internal fun deviceAudioEffectPresets(context: Context):
        Flow<Map<String, com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset>> =
        context.settingsDataStore.data
            .map { preferences ->
                preferences.asMap().mapNotNull { (key, value) ->
                    if (!key.name.startsWith("pili_device_audio_preset_") || value !is String) null
                    else key.name.removePrefix("pili_device_audio_preset_") to
                        com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.fromStorageKey(value)
                }.toMap()
            }
            .distinctUntilChanged()

    internal fun audioEffectPresetForRoute(
        context: Context,
        deviceKey: String?,
    ): Flow<com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset> {
        val routeKey = deviceKey?.let { stringPreferencesKey("pili_device_audio_preset_$it") }
        return context.settingsDataStore.data
            .map { prefs ->
                val raw = routeKey?.let { prefs[it] } ?: prefs[audioEffectPresetKey]
                com.android.purebilibili.core.player.audio.PlayerAudioEffectPreset.fromStorageKey(raw)
            }
            .distinctUntilChanged()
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
        context.settingsDataStore.data
            .map { preferences ->
                preferences.asMap().mapNotNull { (key, value) ->
                    if (!key.name.startsWith("pili_device_av_sync_ms_") || value !is Int) null
                    else key.name.removePrefix("pili_device_av_sync_ms_") to
                        com.android.purebilibili.core.player.audio.clampBluetoothAvSyncOffsetMs(value)
                }.toMap()
            }
            .distinctUntilChanged()

    fun deviceAudioSyncOffsetMs(
        context: Context,
        deviceKey: String,
    ): Flow<Int> {
        val key = intPreferencesKey("pili_device_av_sync_ms_$deviceKey")
        return context.settingsDataStore.data
            .map { prefs ->
                com.android.purebilibili.core.player.audio.clampBluetoothAvSyncOffsetMs(prefs[key] ?: 0)
            }
            .distinctUntilChanged()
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
    fun sleepExitApp(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[exitAppKey] ?: false }.distinctUntilChanged()
    suspend fun setSleepExitApp(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[exitAppKey] = value }
    }
    fun reversedPages(context: Context, bvid: String): Flow<Boolean> {
        val key = booleanPreferencesKey("pili_player_reverse_$bvid")
        return context.settingsDataStore.data.map { it[key] ?: false }.distinctUntilChanged()
    }
    suspend fun setReversedPages(context: Context, bvid: String, value: Boolean) {
        context.settingsDataStore.edit { it[booleanPreferencesKey("pili_player_reverse_$bvid")] = value }
    }
}
