package com.android.purebilibili.core.notification.liveupdate

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.store.MultiProcessPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

private val Context.liveUpdateSettingsStore
    get() = MultiProcessPreferences.get(this, "live_update_settings")

internal enum class LiveUpdateFeature {
    DOWNLOAD_AND_CLIP,
    CAST,
    SLEEP_TIMER,
    LIVE_RESERVE,
}

internal data class LiveUpdateSettings(
    val enabled: Boolean = true,
    val downloadAndClipEnabled: Boolean = true,
    val castEnabled: Boolean = true,
    val sleepTimerEnabled: Boolean = true,
    val liveReserveEnabled: Boolean = true,
) {
    fun isFeatureEnabled(feature: LiveUpdateFeature): Boolean {
        if (!enabled) return false
        return when (feature) {
            LiveUpdateFeature.DOWNLOAD_AND_CLIP -> downloadAndClipEnabled
            LiveUpdateFeature.CAST -> castEnabled
            LiveUpdateFeature.SLEEP_TIMER -> sleepTimerEnabled
            LiveUpdateFeature.LIVE_RESERVE -> liveReserveEnabled
        }
    }
}

internal object LiveUpdatePreferences {

    private val enabledKey = booleanPreferencesKey("enabled")
    private val downloadAndClipKey = booleanPreferencesKey("download_and_clip")
    private val castKey = booleanPreferencesKey("cast")
    private val sleepTimerKey = booleanPreferencesKey("sleep_timer")
    private val liveReserveKey = booleanPreferencesKey("live_reserve")

    private val cachedSettings = MutableStateFlow(LiveUpdateSettings())
    private val syncStarted = AtomicBoolean(false)

    fun startSync(context: Context) {
        if (!syncStarted.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        AppScope.ioScope.launch {
            observeSettings(appContext)
                .catch { /* 保持已有内存快照，避免后台偏好读取异常中断进程 */ }
                .collect { settings ->
                    cachedSettings.value = settings
                }
        }
    }

    fun currentSettings(context: Context): LiveUpdateSettings {
        startSync(context)
        return cachedSettings.value
    }

    fun isFeatureEnabledSync(context: Context, feature: LiveUpdateFeature): Boolean =
        currentSettings(context).isFeatureEnabled(feature)

    fun observeSettings(context: Context): Flow<LiveUpdateSettings> =
        context.applicationContext.liveUpdateSettingsStore.data.map { prefs ->
            LiveUpdateSettings(
                enabled = prefs[enabledKey] ?: true,
                downloadAndClipEnabled = prefs[downloadAndClipKey] ?: true,
                castEnabled = prefs[castKey] ?: true,
                sleepTimerEnabled = prefs[sleepTimerKey] ?: true,
                liveReserveEnabled = prefs[liveReserveKey] ?: true,
            )
        }

    suspend fun setEnabled(context: Context, enabled: Boolean) {
        val next = cachedSettings.value.copy(enabled = enabled)
        cachedSettings.value = next
        context.applicationContext.liveUpdateSettingsStore.edit { it[enabledKey] = enabled }
    }

    suspend fun setDownloadAndClipEnabled(context: Context, enabled: Boolean) {
        val next = cachedSettings.value.copy(downloadAndClipEnabled = enabled)
        cachedSettings.value = next
        context.applicationContext.liveUpdateSettingsStore.edit { it[downloadAndClipKey] = enabled }
    }

    suspend fun setCastEnabled(context: Context, enabled: Boolean) {
        val next = cachedSettings.value.copy(castEnabled = enabled)
        cachedSettings.value = next
        context.applicationContext.liveUpdateSettingsStore.edit { it[castKey] = enabled }
    }

    suspend fun setSleepTimerEnabled(context: Context, enabled: Boolean) {
        val next = cachedSettings.value.copy(sleepTimerEnabled = enabled)
        cachedSettings.value = next
        context.applicationContext.liveUpdateSettingsStore.edit { it[sleepTimerKey] = enabled }
    }

    suspend fun setLiveReserveEnabled(context: Context, enabled: Boolean) {
        val next = cachedSettings.value.copy(liveReserveEnabled = enabled)
        cachedSettings.value = next
        context.applicationContext.liveUpdateSettingsStore.edit { it[liveReserveKey] = enabled }
    }
}
