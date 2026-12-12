package com.android.purebilibili.core.store

import android.content.Context
import com.android.purebilibili.core.network.policy.AppHttpProxySettings
import com.android.purebilibili.core.network.policy.ProxyRouteMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicLong

/**
 * Sync-readable HTTP proxy prefs for OkHttp [ProxySelector].
 * SharedPreferences only — must be available before network clients are first used.
 */
object NetworkProxyStore {
    private const val PREFS = "network_proxy_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_HOST = "host"
    private const val KEY_PORT = "port"
    private const val KEY_ROUTE_MODE = "route_mode"
    private const val KEY_PROXIED_DOMAINS = "proxied_domains"
    private const val KEY_PROXY_MEDIA_ENABLED = "proxy_media_enabled"

    @Volatile
    private var cached: AppHttpProxySettings = AppHttpProxySettings()

    @Volatile
    private var initialized: Boolean = false

    private val mutableSettings = MutableStateFlow(AppHttpProxySettings())
    private val proxyRevision = AtomicLong(0L)

    val settings: StateFlow<AppHttpProxySettings> = mutableSettings.asStateFlow()

    fun revision(): Long = proxyRevision.get()

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        val loaded = load(context.applicationContext)
        cached = loaded
        mutableSettings.value = loaded
        initialized = true
    }

    /** 网络工作线程首个请求可能早于后台预热，必须先恢复配置再选路。UI 订阅 settings。 */
    fun getSync(): AppHttpProxySettings {
        if (!initialized) com.android.purebilibili.core.network.NetworkModule.appContext?.let(::init)
        return cached
    }

    fun getSync(context: Context): AppHttpProxySettings {
        if (!initialized) {
            init(context)
        }
        return cached
    }

    @Synchronized
    fun save(context: Context, settings: AppHttpProxySettings) {
        val appContext = context.applicationContext
        val normalized = settings.copy(
            host = settings.host.trim(),
            portText = settings.portText.trim(),
            proxiedDomains = settings.proxiedDomains.map { it.trim().lowercase() }.filter { it.isNotEmpty() },
        )
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, normalized.enabled)
            .putString(KEY_HOST, normalized.host)
            .putString(KEY_PORT, normalized.portText)
            .putString(KEY_ROUTE_MODE, normalized.routeMode.name)
            .putStringSet(KEY_PROXIED_DOMAINS, normalized.proxiedDomains.toSet())
            .putBoolean(KEY_PROXY_MEDIA_ENABLED, normalized.proxyMediaEnabled)
            .apply()
        cached = normalized
        mutableSettings.value = normalized
        initialized = true
        proxyRevision.incrementAndGet()
        com.android.purebilibili.core.network.NetworkModule.onProxySettingsChanged()
    }

    private fun load(context: Context): AppHttpProxySettings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return AppHttpProxySettings(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            host = prefs.getString(KEY_HOST, "").orEmpty(),
            portText = prefs.getString(KEY_PORT, "").orEmpty(),
            routeMode = runCatching {
                ProxyRouteMode.valueOf(prefs.getString(KEY_ROUTE_MODE, null).orEmpty())
            }.getOrDefault(ProxyRouteMode.GLOBAL),
            proxiedDomains = prefs.getStringSet(KEY_PROXIED_DOMAINS, emptySet())
                .orEmpty()
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .sorted(),
            proxyMediaEnabled = prefs.getBoolean(KEY_PROXY_MEDIA_ENABLED, false),
        )
    }
}
