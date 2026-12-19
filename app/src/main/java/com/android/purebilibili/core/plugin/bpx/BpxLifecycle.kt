package com.android.purebilibili.core.plugin.bpx

import android.content.Context
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.plugin.PluginChange
import com.android.purebilibili.core.plugin.PluginEvent
import com.android.purebilibili.core.plugin.PluginFamily
import com.android.purebilibili.core.plugin.PluginLifecycle
import com.android.purebilibili.core.plugin.web.PluginSafety
import com.android.purebilibili.core.plugin.web.WebSandboxClient
import com.android.purebilibili.core.store.TokenManager
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

internal val bpxEventNames = setOf(
    PluginChange.INSTALLED, PluginChange.UPDATED, PluginChange.ENABLED, PluginChange.SETTINGS,
    PluginChange.RESTORED, PluginChange.ACCOUNT, PluginChange.RESUMED,
).mapTo(linkedSetOf()) { it.wireName }

internal val bpxPlayerEventNames = linkedSetOf(
    "player.started",
    "player.position",
    "player.paused",
    "player.ended",
    "player.rateChanged",
)

internal fun bpxChanges(
    old: InstalledBpxRecord?, next: InstalledBpxRecord?, installed: Boolean = false,
): List<PluginChange> = buildList {
    if (next == null) {
        if (old != null) add(PluginChange.REMOVED)
        return@buildList
    }
    if (old == null) add(PluginChange.INSTALLED)
    else if (installed) add(PluginChange.UPDATED)
    else if (old.settingValues != next.settingValues) add(PluginChange.SETTINGS)
    if ((old?.enabled ?: false) != next.enabled) {
        add(if (next.isTripped) PluginChange.TRIPPED else PluginChange.toggle(next.enabled))
    }
}

internal fun InstalledBpxRecord.acceptsEvent(change: PluginChange): Boolean =
    enabled && format == "js" && manifest.bpxVersion == 2 &&
        change.wireName in bpxEventNames && change.wireName in manifest.permissions.events

/** Event callbacks have no UI, networking, account identity or secret settings. */
internal object BpxLifecycle {
    private data class Delivery(
        val change: PluginChange, val sequence: Long, val id: String, val epoch: Long, val generation: Long, val safety: Long,
    )

    private val queue = Channel<Delivery>(64)
    private val epochs = mutableMapOf<String, Long>()
    private val deliveries = mutableMapOf<String, Long>()
    private val failures = mutableMapOf<String, Int>()
    private var serial = 0L
    private var running: Pair<String, Job>? = null

    fun start(app: Context) {
        AppScope.ioScope.launch {
            for (delivery in queue) {
                val task = launch(start = CoroutineStart.LAZY) {
                    try {
                        deliver(app, delivery)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (failure: Exception) {
                        synchronized(this@BpxLifecycle) {
                            if (valid(delivery)) {
                                val count = (failures[delivery.id] ?: 0) + 1
                                failures[delivery.id] = count
                                BpxRuntimeLogStore.append(delivery.id, "lifecycle", BpxLogLevel.ERROR,
                                    if (count >= 3) "事件处理连续失败，本次会话暂停回调" else "事件处理失败，请检查 onEvent")
                            }
                        }
                    }
                }
                synchronized(this@BpxLifecycle) {
                    if (valid(delivery)) running = delivery.id to task else task.cancel()
                }
                task.join()
                synchronized(this@BpxLifecycle) { running = null }
            }
        }
    }

    @Synchronized
    fun committed(old: InstalledBpxRecord?, next: InstalledBpxRecord?, installed: Boolean = false) {
        val changes = bpxChanges(old, next, installed)
        if (changes.isEmpty()) return
        val id = next?.manifest?.id ?: old?.manifest?.id ?: return
        revoke(id)
        failures.remove(id)
        AppScope.ioScope.launch { WebSandboxClient.cancelExpired() }
        if (next == null || installed) deliveries.remove(id)
        for (change in changes) {
            val event = PluginLifecycle.journal.publish(PluginFamily.BPX, id, change)
            if (next != null) enqueue(next, event)
        }
    }

    @Synchronized
    fun hostChanged(change: PluginChange) {
        val event = PluginLifecycle.journal.publish(PluginFamily.HOST, null, change)
        val records = BpxInstaller.extensionsFlow.value
        cancelPending()
        if (event.change == PluginChange.ACCOUNT) deliveries.clear()
        for (record in records) enqueue(record, event)
    }

    @Synchronized
    fun cancelPending() {
        running?.second?.cancel()
        epochs.clear()
        failures.clear()
        while (queue.tryReceive().isSuccess) Unit
    }

    private fun revoke(id: String) {
        epochs.remove(id)
        running?.takeIf { it.first == id }?.second?.cancel()
    }

    private fun enqueue(record: InstalledBpxRecord, event: PluginEvent) {
        if (!record.acceptsEvent(event.change) || PluginSafety.paused.value) return
        val id = record.manifest.id
        val epoch = epochs.getOrPut(id) { ++serial }
        val sequence = (deliveries[id] ?: 0L) + 1
        deliveries[id] = sequence
        val delivery = Delivery(event.change, sequence, id, epoch, TokenManager.accountIdentity.value.generation, PluginSafety.generation)
        if (!queue.trySend(delivery).isSuccess) {
            BpxRuntimeLogStore.append(id, "lifecycle", BpxLogLevel.WARN, "事件队列已满，本次通知已跳过")
        }
    }

    @Synchronized
    private fun valid(item: Delivery) = epochs[item.id] == item.epoch &&
        (failures[item.id] ?: 0) < 3 && item.generation == TokenManager.accountIdentity.value.generation &&
        item.safety == PluginSafety.generation && !PluginSafety.paused.value

    private suspend fun deliver(app: Context, item: Delivery) {
        val record = BpxInstaller.extensionsFlow.value.firstOrNull { it.manifest.id == item.id } ?: return
        if (!valid(item) || !record.acceptsEvent(item.change)) return
        val name = item.change.wireName
        val slot = "lifecycle.$name"
        val script = checkNotNull(BpxInstaller.readScriptSource(app, record))
        val account = TokenManager.accountIdentity.value
        val payload = buildJsonObject {
            put("type", JsonPrimitive(name))
            put("sequence", JsonPrimitive(item.sequence))
            put("version", JsonPrimitive(record.manifest.version))
        }
        currentCoroutineContext().ensureActive()
        if (!valid(item) || !BpxInstaller.isCurrent(record)) return
        WebSandboxClient.runBpx(
            context = app, extensionId = item.id, slot = slot, script = script,
            valid = { valid(item) && BpxInstaller.isCurrent(record) },
            allowedDomains = emptySet(), allowStorage = record.manifest.permissions.storage,
            storageDirPath = File(app.filesDir, "bpx_storage/${item.id}/${record.storageNamespace}/${account.mid ?: "guest"}").absolutePath,
            entryFunction = "onEvent", arg1Json = payload.toString(), arg2Json = "{}",
            timeoutMs = 2_000L, onEmit = null,
        )
        if (valid(item)) {
            synchronized(this) { if (valid(item)) failures.remove(item.id) }
            BpxSandboxRuntime.clearResults(item.id)
            BpxRuntimeLogStore.append(item.id, slot, BpxLogLevel.INFO, "事件已处理")
        }
    }
}
