package com.android.purebilibili.core.plugin.web

import android.content.Context
import com.android.purebilibili.core.plugin.PluginChange
import com.android.purebilibili.core.plugin.PluginLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Owned by the main process. A dead script process must not restart on each feed refresh. */
internal object PluginSafety {
    private val state = MutableStateFlow(false)
    val paused = state.asStateFlow()
    @Volatile private var initialized = false
    @Volatile var generation = 0L
        private set

    suspend fun isPaused(context: Context): Boolean {
        if (!initialized) withContext(Dispatchers.IO) {
            synchronized(this@PluginSafety) {
                if (!initialized) {
                    state.value = prefs(context).getBoolean("paused", false)
                    initialized = true
                }
            }
        }
        return state.value
    }

    suspend fun setPaused(context: Context, value: Boolean) = withContext(Dispatchers.IO) {
        synchronized(this@PluginSafety) {
            val saved = prefs(context).edit().putBoolean("paused", value).commit()
            if ((saved || value) && state.value != value) {
                generation++
                state.value = value
                initialized = true
                PluginLifecycle.hostChanged(if (value) PluginChange.PAUSED else PluginChange.RESUMED)
            }
            saved
        }.also {
            if (value) WebSandboxClient.cancelAll()
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("plugin_safety", Context.MODE_PRIVATE)
}

internal class PluginsPaused : IllegalStateException("外部脚本已暂停，请在插件中心恢复")
