package com.android.purebilibili.core.store

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.android.purebilibili.core.coroutines.AppScope
import kotlinx.coroutines.launch

/** 进程级省流量与默认网络快照：系统查询只用于初始化，后续由设置与网络回调更新。 */
internal class DataSaverState private constructor(context: Context) {
    private lateinit var preferences: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var mode = SettingsManager.DataSaverMode.ALWAYS
    @Volatile
    private var defaultNetwork: Network? = null
    val currentNetwork: Network?
        get() = defaultNetwork
    @Volatile private var capabilities: NetworkCapabilities? = null
    private val cellular: Boolean
        get() = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

    /** 播放器创建只读取当前快照，不在入场组合中重复查询系统服务。 */
    val isOnWifi: Boolean
        get() = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

    /** 仅在纯 Wi-Fi（非蜂窝）下成立的只读快照，避免主线程重复触发 ConnectivityManager Binder IPC。 */
    val isOnWifiWithoutCellular: Boolean
        get() = capabilities?.let {
            it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !it.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        } == true
    private val activeState = mutableStateOf(resolveActive())
    val active: State<Boolean> = activeState

    // SharedPreferences 只弱引用监听器；由进程级 holder 保留其强引用。
    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "mode" ||
            key == "playback_bandwidth_limit_preset" ||
            key == "playback_bandwidth_limit_scope" ||
            key == "playback_media_cache_limit_mb" ||
            key == null
        ) {
            if (Looper.myLooper() == Looper.getMainLooper()) {
                refreshMode()
            } else {
                handler.post { refreshMode() }
            }
        }
    }
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            defaultNetwork = network
            // 等待紧随其后的 capabilities 再发布，避免先发一次假非蜂窝状态导致图片重载。
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            if (network == defaultNetwork) {
                this@DataSaverState.capabilities = capabilities
                com.android.purebilibili.core.util.NetworkQualityGuard.updateNetworkCapabilities(
                    networkKey = network,
                    linkDownstreamBandwidthKbps = capabilities.linkDownstreamBandwidthKbps,
                )
                publish()
            }
        }

        override fun onLost(network: Network) {
            if (network == defaultNetwork) {
                defaultNetwork = null
                capabilities = null
                com.android.purebilibili.core.util.NetworkQualityGuard.onNetworkLost()
                publish()
            }
        }
    }

    // Until the first snapshot is ready, avoid large cover requests and Wi-Fi prefetches.
    // Constructing the singleton from an early UI consumer never waits for Binder or disk.
    internal val initialization = AppScope.ioScope.launch {
        val connectivity = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
        defaultNetwork = connectivity.activeNetwork
        capabilities = connectivity.getNetworkCapabilities(defaultNetwork)
        preferences = context.getSharedPreferences("data_saver", Context.MODE_PRIVATE)
        // Finish disk loading on IO before registering the preference listener.
        preferences.contains("mode")
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        // Close the gap between reading the preference and installing its listener.
        refreshMode()
        com.android.purebilibili.core.util.NetworkQualityGuard.updateNetworkCapabilities(
            networkKey = defaultNetwork,
            linkDownstreamBandwidthKbps = capabilities?.linkDownstreamBandwidthKbps,
        )
        connectivity.registerDefaultNetworkCallback(networkCallback, handler)
    }

    private fun resolveActive(): Boolean = when (mode) {
        SettingsManager.DataSaverMode.OFF -> false
        SettingsManager.DataSaverMode.ALWAYS -> true
        SettingsManager.DataSaverMode.MOBILE_ONLY -> cellular
    }

    private fun publish() {
        val activeNow = resolveActive()
        activeState.value = activeNow
        com.android.purebilibili.core.player.PlaybackBandwidthLimiter.updateNetworkState(
            isDataSaverActive = activeNow,
            isOnWifi = isOnWifi,
        )
    }

    @Synchronized
    private fun refreshMode() {
        mode = SettingsManager.DataSaverMode.fromValue(
            preferences.getInt("mode", SettingsManager.DataSaverMode.OFF.value)
        )
        val bandwidthPreset = PlaybackBandwidthLimitPreset.fromValue(
            preferences.getInt("playback_bandwidth_limit_preset", PlaybackBandwidthLimitPreset.OFF.value)
        )
        val bandwidthScope = PlaybackBandwidthLimitScope.fromValue(
            preferences.getInt("playback_bandwidth_limit_scope", PlaybackBandwidthLimitScope.FOLLOW_DATA_SAVER.value)
        )
        com.android.purebilibili.core.player.PlaybackBandwidthLimiter.updateConfig(
            preset = bandwidthPreset,
            scope = bandwidthScope,
        )
        val cacheLimitPreset = PlaybackMediaCacheLimitPreset.fromLimitMb(
            preferences.getInt("playback_media_cache_limit_mb", PlaybackMediaCacheLimitPreset.DEFAULT_LIMIT_MB)
        )
        com.android.purebilibili.core.player.PlaybackMediaCache.updateMaxBytes(cacheLimitPreset.maxBytes)
        publish()
    }

    companion object {
        @Volatile private var instance: DataSaverState? = null

        fun get(context: Context): DataSaverState = instance ?: synchronized(this) {
            instance ?: DataSaverState(context.applicationContext).also { instance = it }
        }
    }
}
