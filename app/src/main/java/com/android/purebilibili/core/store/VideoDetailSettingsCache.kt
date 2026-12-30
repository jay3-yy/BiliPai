package com.android.purebilibili.core.store

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.store.player.PlayerMenuConfiguration
import com.android.purebilibili.core.store.player.PlayerMenuStore
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.core.util.Logger
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

internal data class VideoPlayerChromeSettings(
    val overlay: SettingsManager.PlayerOverlaySettings,
    val fullscreenMenu: PlayerMenuConfiguration,
    val portraitMenu: PlayerMenuConfiguration = PlayerMenuConfiguration(hidden = PlayerMenuStore.PORTRAIT.defaultHidden),
    val hideCenterPlayback: Boolean,
)

/** 只保留设备级显示偏好。正文与播放器分开发布，修改一侧不会让另一侧重组。 */
internal class VideoDetailSettingsCache {
    private val headerState = MutableStateFlow<SettingsManager.VideoDetailHeaderSettings?>(null)
    private val playerState = MutableStateFlow<VideoPlayerChromeSettings?>(null)
    val header = headerState.asStateFlow()
    val player = playerState.asStateFlow()
    private var observer: Job? = null

    @Synchronized
    internal fun start(scope: CoroutineScope, preferences: Flow<Preferences>) {
        if (observer?.isActive == true) return
        observer = scope.launch {
            preferences.catch { error ->
                if (error !is IOException) throw error
                Logger.w("VideoDetailSettings", "读取详情显示设置失败，保留可用布局", error)
                // 首次读取失败时仍允许操作；下一次进入页面可重新订阅。
                if (headerState.value == null) emit(emptyPreferences())
            }.collect { snapshot ->
                headerState.value = SettingsManager.mapVideoDetailHeaderSettings(snapshot)
                playerState.value = VideoPlayerChromeSettings(
                    overlay = SettingsManager.mapPlayerOverlaySettings(snapshot),
                    fullscreenMenu = PlayerMenuStore.FULLSCREEN.readConfiguration(snapshot),
                    portraitMenu = PlayerMenuStore.PORTRAIT.readConfiguration(snapshot),
                    hideCenterPlayback = PlayerSettingsStore.readHideCenterPlayback(snapshot),
                )
            }
        }
    }

    companion object {
        private val processCache = VideoDetailSettingsCache()

        fun get(context: Context): VideoDetailSettingsCache {
            val app = context.applicationContext
            processCache.start(AppScope.ioScope, flow { emitAll(app.settingsDataStore.data) })
            return processCache
        }
    }
}
