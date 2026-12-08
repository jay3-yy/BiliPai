package com.android.purebilibili.core.plugin.web

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.SystemClock
import com.android.purebilibili.core.coroutines.AppScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID

internal object WebSandboxClient {
    private const val BIND_TIMEOUT_MS = 5_000L
    private const val IDLE_UNBIND_DELAY_MS = 15_000L

    private class Reply(val what: Int, val data: Bundle) {
        fun close() = WebSandboxIpcProtocol.closeFiles(data, WebSandboxIpcProtocol.KEY_PAYLOAD)
    }

    // Binding identity, outstanding calls, and the idle timer share one lock.
    private val lock = Any()
    private val pendingCalls = mutableMapOf<String, Channel<Reply>>()
    private var binding: Binding? = null
    private var idleUnbindJob: Job? = null
    private var idleUnbindGeneration = 0
    private var releaseWhenIdle = false

    private val replyMessenger = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            val reply = Reply(msg.what, msg.data)
            val runId = reply.data.getString(WebSandboxIpcProtocol.KEY_RUN_ID)
            val calls = synchronized(lock) { runId?.let(pendingCalls::get) }
            if (calls?.trySend(reply)?.isSuccess != true) reply.close()
        }
    })

    private class Binding(val context: Context) : ServiceConnection {
        val ready = CompletableDeferred<Messenger>()

        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            ready.complete(Messenger(service))
        }

        override fun onServiceDisconnected(name: ComponentName) = disconnect(this)
        override fun onBindingDied(name: ComponentName) = disconnect(this)
        override fun onNullBinding(name: ComponentName) = disconnect(this)
    }

    private fun disconnect(connection: Binding) {
        AppScope.ioScope.launch {
            synchronized(lock) {
                if (binding !== connection) return@synchronized
                val error = IllegalStateException("WebSandboxService disconnected")
                connection.ready.completeExceptionally(error)
                pendingCalls.values.forEach { it.close(error) }
                unbind()
            }
        }
    }

    private fun bind(context: Context): Binding {
        binding?.let { return it }
        val connection = Binding(context)
        val intent = Intent(context, WebSandboxService::class.java)
        if (!context.bindService(intent, connection, Context.BIND_AUTO_CREATE)) {
            error("Unable to bind WebSandboxService")
        }
        binding = connection
        return connection
    }

    private fun unbind() {
        idleUnbindJob?.cancel()
        idleUnbindJob = null
        val connection = binding ?: return
        binding = null
        connection.ready.cancel()
        connection.context.unbindService(connection)
    }

    private fun scheduleUnbind() {
        if (pendingCalls.isNotEmpty()) return
        if (releaseWhenIdle || binding?.ready?.isCompleted == false) {
            unbind()
        } else if (binding != null) {
            idleUnbindJob?.cancel()
            val generation = ++idleUnbindGeneration
            idleUnbindJob = AppScope.ioScope.launch {
                delay(IDLE_UNBIND_DELAY_MS)
                synchronized(lock) {
                    if (generation == idleUnbindGeneration && pendingCalls.isEmpty()) unbind()
                }
            }
        }
    }

    fun release() {
        AppScope.ioScope.launch {
            synchronized(lock) {
                if (binding == null) return@synchronized
                releaseWhenIdle = true
                scheduleUnbind()
            }
        }
    }

    suspend fun runBpx(
        context: Context,
        extensionId: String,
        allowedDomains: Set<String>,
        storageDirPath: String,
        script: String,
        entryFunction: String,
        arg1Json: String,
        arg2Json: String,
        timeoutMs: Long,
        onEmit: ((String) -> Unit)?,
    ): String = execute(
        context = context,
        command = WebSandboxIpcProtocol.MSG_RUN_BPX,
        timeoutMs = timeoutMs,
        text = mapOf(
            WebSandboxIpcProtocol.KEY_SCRIPT to script,
            WebSandboxIpcProtocol.KEY_ARG1 to arg1Json,
            WebSandboxIpcProtocol.KEY_ARG2 to arg2Json,
        ),
        onEmit = onEmit,
    ) {
        putString(WebSandboxIpcProtocol.KEY_EXTENSION_ID, extensionId)
        putStringArrayList(WebSandboxIpcProtocol.KEY_ALLOWED_DOMAINS, ArrayList(allowedDomains))
        putString(WebSandboxIpcProtocol.KEY_STORAGE_DIR, storageDirPath)
        putString(WebSandboxIpcProtocol.KEY_ENTRY_FUNCTION, entryFunction)
    }

    suspend fun runJsPlugin(
        context: Context,
        pluginId: String,
        storageRootPath: String,
        script: String,
        expression: String,
        timeoutMs: Long,
    ): String = execute(
        context = context,
        command = WebSandboxIpcProtocol.MSG_RUN_JS_PLUGIN,
        timeoutMs = timeoutMs,
        text = mapOf(
            WebSandboxIpcProtocol.KEY_SCRIPT to script,
            WebSandboxIpcProtocol.KEY_EXPRESSION to expression,
        ),
    ) {
        putString(WebSandboxIpcProtocol.KEY_PLUGIN_ID, pluginId)
        putString(WebSandboxIpcProtocol.KEY_STORAGE_ROOT, storageRootPath)
    }

    private suspend fun execute(
        context: Context,
        command: Int,
        timeoutMs: Long,
        text: Map<String, String>,
        onEmit: ((String) -> Unit)? = null,
        fill: Bundle.() -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val runId = UUID.randomUUID().toString()
        val replies = Channel<Reply>(Channel.UNLIMITED, onUndeliveredElement = Reply::close)
        var remote: Messenger? = null
        var requestSent = false
        var terminalReceived = false
        try {
            val connection = synchronized(lock) {
                if (pendingCalls.isEmpty()) releaseWhenIdle = false
                pendingCalls[runId] = replies
                idleUnbindJob?.cancel()
                idleUnbindJob = null
                bind(context.applicationContext)
            }
            val service = withTimeout(BIND_TIMEOUT_MS) { connection.ready.await() }
            remote = service
            val deadline = SystemClock.elapsedRealtime() + timeoutMs
            withTimeout(timeoutMs) {
                val request = Bundle()
                try {
                    request.fill()
                    request.putString(WebSandboxIpcProtocol.KEY_RUN_ID, runId)
                    request.putLong(WebSandboxIpcProtocol.KEY_DEADLINE_MS, deadline)
                    request.putBoolean(WebSandboxIpcProtocol.KEY_EMIT, onEmit != null)
                    for ((key, value) in text) {
                        WebSandboxIpcProtocol.putText(context, request, key, value)
                    }
                    ensureActive()
                    service.send(Message.obtain(null, command).apply {
                        data = request
                        replyTo = replyMessenger
                    })
                    requestSent = true
                } finally {
                    WebSandboxIpcProtocol.closeFiles(request, *text.keys.toTypedArray())
                }
                for (reply in replies) {
                    try {
                        when (reply.what) {
                            WebSandboxIpcProtocol.MSG_EMIT -> {
                                val value = WebSandboxIpcProtocol.readText(reply.data, WebSandboxIpcProtocol.KEY_PAYLOAD)
                                ensureActive()
                                onEmit?.invoke(value)
                            }
                            WebSandboxIpcProtocol.MSG_RESULT -> {
                                terminalReceived = true
                                return@withTimeout WebSandboxIpcProtocol.readText(reply.data, WebSandboxIpcProtocol.KEY_PAYLOAD)
                            }
                            WebSandboxIpcProtocol.MSG_ERROR -> {
                                terminalReceived = true
                                error(reply.data.getString(WebSandboxIpcProtocol.KEY_ERROR_MESSAGE).orEmpty())
                            }
                        }
                    } finally {
                        reply.close()
                    }
                }
                error("WebSandboxService disconnected")
            }
        } finally {
            if (requestSent && !terminalReceived) {
                val cancel = Message.obtain(null, WebSandboxIpcProtocol.MSG_CANCEL).apply {
                    data = Bundle().apply { putString(WebSandboxIpcProtocol.KEY_RUN_ID, runId) }
                }
                try {
                    remote?.send(cancel)
                } catch (_: android.os.RemoteException) {
                    // A dead service has already lost the run.
                }
            }
            synchronized(lock) {
                pendingCalls.remove(runId)
                scheduleUnbind()
            }
            replies.cancel()
        }
    }
}
