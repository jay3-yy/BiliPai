package com.android.purebilibili.core.store

import android.content.Context
import com.android.purebilibili.core.network.clearAppDnsCache
import com.android.purebilibili.core.network.policy.AppDohProvider
import com.android.purebilibili.core.network.policy.AppDohSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 同步可读的应用内 DoH 配置存储。
 * 位于 SharedPreferences，供 OkHttp [buildAppDns] 与播放器传输判定在首次联网前直接读取。
 */
object AppDohStore {
    private const val PREFS = "network_doh_prefs"
    private const val KEY_PROVIDER = "provider"
    private const val KEY_CUSTOM_ENDPOINT = "custom_endpoint"

    @Volatile
    private var cached: AppDohSettings = AppDohSettings()

    @Volatile
    private var initialized: Boolean = false

    private val mutableSettings = MutableStateFlow(AppDohSettings())

    val settings: StateFlow<AppDohSettings> = mutableSettings.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        val loaded = load(context.applicationContext)
        cached = loaded
        mutableSettings.value = loaded
        initialized = true
    }

    /** 网络工作线程首个请求可能早于后台预热，必须先恢复配置再选路。UI 订阅 settings。 */
    fun getSync(): AppDohSettings {
        if (!initialized) com.android.purebilibili.core.network.NetworkModule.appContext?.let(::init)
        return cached
    }

    fun getSync(context: Context): AppDohSettings {
        if (!initialized) init(context)
        return cached
    }

    @Synchronized
    fun save(context: Context, settings: AppDohSettings) {
        val normalized = settings.copy(customEndpoint = settings.customEndpoint.trim())
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROVIDER, normalized.provider.storageValue)
            .putString(KEY_CUSTOM_ENDPOINT, normalized.customEndpoint)
            .apply()
        cached = normalized
        mutableSettings.value = normalized
        initialized = true
        // 切换 DoH 配置后立即失效旧 DNS 缓存，使新解析器即时生效。
        clearAppDnsCache()
    }

    private fun load(context: Context): AppDohSettings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return AppDohSettings(
            provider = AppDohProvider.fromStorageValue(prefs.getString(KEY_PROVIDER, null)),
            customEndpoint = prefs.getString(KEY_CUSTOM_ENDPOINT, "").orEmpty(),
        )
    }
}
