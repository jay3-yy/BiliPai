package com.android.purebilibili.core.plugin

import android.content.Context
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.plugin.bpx.BpxLifecycle
import com.android.purebilibili.core.plugin.bpx.BpxRuntimeLogStore
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.store.TokenManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal enum class PluginFamily { BUILTIN, JS, BPX, RULE, HOST }

internal enum class PluginChange(val wireName: String) {
    INSTALLED("installed"), UPDATED("updated"), ENABLED("enabled"), DISABLED("disabled"),
    REMOVED("uninstalled"), SETTINGS("settingsChanged"), TRIPPED("tripped"),
    ACCOUNT("accountChanged"), PAUSED("paused"), RESUMED("resumed"), RESTORED("restored");

    companion object {
        fun toggle(enabled: Boolean) = if (enabled) ENABLED else DISABLED
    }
}

// The journal never retains settings, script source, account identifiers, or content.
internal data class PluginEvent(
    val sequence: Long, val timestampMs: Long, val family: PluginFamily,
    val pluginId: String?, val change: PluginChange,
)

internal class PluginEventJournal(private val capacity: Int = 80) {
    private val history = MutableStateFlow<List<PluginEvent>>(emptyList())
    val events = history.asStateFlow()
    private var sequence = 0L

    @Synchronized
    fun publish(family: PluginFamily, id: String?, change: PluginChange): PluginEvent {
        val event = PluginEvent(++sequence, System.currentTimeMillis(), family, id, change)
        val previous = if (change == PluginChange.ACCOUNT) emptyList() else history.value
        history.value = (previous + event).takeLast(capacity)
        return event
    }
}

internal object PluginLifecycle {
    val journal = PluginEventJournal()
    private var started = false

    @Synchronized
    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        BpxLifecycle.start(app)
        AppScope.ioScope.launch {
            TokenManager.sessionRestored.first { it }
            var last = TokenManager.accountIdentity.value
            TokenManager.accountIdentity.collect { identity ->
                if (identity == last) return@collect
                last = identity
                BpxRuntimeLogStore.clearAll()
                hostChanged(PluginChange.ACCOUNT)
                com.android.purebilibili.core.plugin.web.WebSandboxClient.cancelExpired()
            }
        }
    }

    fun hostChanged(change: PluginChange) {
        if (change != PluginChange.RESTORED) BpxSandboxRuntime.clearAllCaches()
        BpxLifecycle.hostChanged(change)
    }
}
