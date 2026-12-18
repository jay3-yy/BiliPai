package com.android.purebilibili.core.plugin.web

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.ParcelFileDescriptor
import android.os.RemoteException
import android.os.SystemClock
import androidx.core.os.BundleCompat
import com.android.purebilibili.core.plugin.bpx.BpxQuickJsEngine
import com.android.purebilibili.core.plugin.bpx.BpxQuickJsExecutionRequest
import com.android.purebilibili.core.plugin.js.BiliPaiJsRuntime
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

internal object WebSandboxIpcProtocol {
    const val MSG_RUN_BPX = 1
    const val MSG_RUN_JS_PLUGIN = 2
    const val MSG_CANCEL = 3
    const val MSG_VERIFY = 4
    const val MSG_LOG = 104
    const val KEY_SLOT = "slot"
    const val KEY_NETWORK = "network"
    const val KEY_STORAGE = "storage"
    const val MSG_EMIT = 101
    const val MSG_RESULT = 102
    const val MSG_ERROR = 103

    const val KEY_RUN_ID = "run_id"
    const val KEY_DEADLINE_MS = "deadline_ms"
    const val KEY_EMIT = "emit"
    const val KEY_EXTENSION_ID = "extension_id"
    const val KEY_ALLOWED_DOMAINS = "allowed_domains"
    const val KEY_STORAGE_DIR = "storage_dir"
    const val KEY_ENTRY_FUNCTION = "entry_function"
    const val KEY_PLUGIN_ID = "plugin_id"
    const val KEY_STORAGE_ROOT = "storage_root"
    const val KEY_ERROR_MESSAGE = "error_message"
    const val KEY_SCRIPT = "script"
    const val KEY_ARG1 = "arg1"
    const val KEY_ARG2 = "arg2"
    const val KEY_EXPRESSION = "expression"
    const val KEY_PAYLOAD = "payload"

    private const val INLINE_LIMIT_BYTES = 64 * 1024
    private const val FILE_SUFFIX = "_fd"
    val requestTextKeys = arrayOf(KEY_SCRIPT, KEY_ARG1, KEY_ARG2, KEY_EXPRESSION)

    fun putText(context: Context, bundle: Bundle, key: String, value: String) {
        // Parcel encodes a String as UTF-16.
        if (value.length <= INLINE_LIMIT_BYTES / Char.SIZE_BYTES) {
            bundle.putString(key, value)
            return
        }
        val file = File.createTempFile("web_sandbox_", ".ipc", context.cacheDir)
        try {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                FileOutputStream(file).use { output ->
                    // Both descriptors are open. Transfer the payload without exposing a pathname.
                    check(file.delete()) { "Unable to unlink sandbox transfer file" }
                    output.bufferedWriter().use { it.write(value) }
                }
                bundle.putParcelable(key + FILE_SUFFIX, descriptor)
            } catch (error: Exception) {
                descriptor.close()
                throw error
            }
        } finally {
            file.delete()
        }
    }

    private fun takeFile(bundle: Bundle, key: String): ParcelFileDescriptor? {
        val fileKey = key + FILE_SUFFIX
        val descriptor = BundleCompat.getParcelable(bundle, fileKey, ParcelFileDescriptor::class.java)
        bundle.remove(fileKey)
        return descriptor
    }

    fun readText(bundle: Bundle, key: String): String {
        val descriptor = takeFile(bundle, key) ?: return bundle.getString(key).orEmpty()
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
    }

    fun closeFiles(bundle: Bundle, vararg keys: String) {
        for (key in keys) {
            takeFile(bundle, key)?.close()
        }
    }
}

class WebSandboxService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val engine = BpxQuickJsEngine()
    private val watchdog = Handler(Looper.getMainLooper())
    private val runs = mutableMapOf<String, Job>()
    private var acceptingRequests = true

    private val messenger = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            val data = msg.data
            val runId = data.getString(WebSandboxIpcProtocol.KEY_RUN_ID).orEmpty()
            when (msg.what) {
                WebSandboxIpcProtocol.MSG_CANCEL -> runs[runId]?.cancel()
                WebSandboxIpcProtocol.MSG_VERIFY,
                WebSandboxIpcProtocol.MSG_RUN_BPX,
                WebSandboxIpcProtocol.MSG_RUN_JS_PLUGIN -> {
                    val replyTo = msg.replyTo
                    if (!acceptingRequests || replyTo == null || runId.isBlank() || runId in runs) {
                        WebSandboxIpcProtocol.closeFiles(data, *WebSandboxIpcProtocol.requestTextKeys)
                    } else {
                        startRun(msg.what, runId, data, replyTo)
                    }
                }
                else -> super.handleMessage(msg)
            }
        }
    })

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    override fun onUnbind(intent: Intent?): Boolean {
        runs.values.toList().forEach { it.cancel() }
        return false
    }

    override fun onDestroy() {
        acceptingRequests = false
        serviceScope.cancel()
        runs.clear()
        super.onDestroy()
    }

    private fun startRun(command: Int, runId: String, data: Bundle, replyTo: Messenger) {
        // Native evaluation and synchronous host callbacks may outlive cooperative cancellation.
        val deadline = data.getLong(WebSandboxIpcProtocol.KEY_DEADLINE_MS)
        val hardStop = Runnable {
            if (com.android.purebilibili.feature.message.notification.isPluginProcess(this)) {
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
        watchdog.postDelayed(hardStop, (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0L) + 2_000L)
        val job = serviceScope.launch(start = CoroutineStart.LAZY) {
            try {
                withContext(Dispatchers.IO) {
                    val remaining = data.getLong(WebSandboxIpcProtocol.KEY_DEADLINE_MS) - SystemClock.elapsedRealtime()
                    val result = try {
                        withTimeout(remaining) {
                            when (command) {
                                WebSandboxIpcProtocol.MSG_RUN_BPX -> runBpx(runId, data, replyTo, remaining)
                                WebSandboxIpcProtocol.MSG_VERIFY -> {
                                    engine.verifySyntax(WebSandboxIpcProtocol.readText(data, WebSandboxIpcProtocol.KEY_SCRIPT)).getOrThrow()
                                    "ok"
                                }
                                else -> runJs(data, remaining)
                            }
                        }
                    } catch (_: TimeoutCancellationException) {
                        ensureActive()
                        sendError(replyTo, runId, "Sandbox execution timed out")
                        return@withContext
                    }
                    ensureActive()
                    require(result.length <= 2 * 1024 * 1024) { "扩展返回内容过大" }
                    sendReply(replyTo, WebSandboxIpcProtocol.MSG_RESULT, runId, result)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: RemoteException) {
                // The caller process has gone away.
            } catch (error: Exception) {
                sendError(replyTo, runId, error.message ?: error.javaClass.simpleName)
            } finally {
                WebSandboxIpcProtocol.closeFiles(data, *WebSandboxIpcProtocol.requestTextKeys)
                watchdog.removeCallbacks(hardStop)
                runs.remove(runId)
            }
        }
        runs[runId] = job
        job.start()
    }

    private suspend fun runBpx(runId: String, data: Bundle, reply: Messenger, timeout: Long): String =
        with(WebSandboxIpcProtocol) {
            var logs = 0
            var emits = 0
            engine.execute(BpxQuickJsExecutionRequest(
                extensionId = data.getString(KEY_EXTENSION_ID).orEmpty(),
                slot = data.getString(KEY_SLOT).orEmpty(),
                script = readText(data, KEY_SCRIPT),
                entryFunction = data.getString(KEY_ENTRY_FUNCTION).orEmpty(),
                arg1Json = readText(data, KEY_ARG1),
                arg2Json = readText(data, KEY_ARG2),
                allowedDomains = data.getStringArrayList(KEY_ALLOWED_DOMAINS).orEmpty().toSet(),
                allowStorage = data.getBoolean(KEY_STORAGE),
                storageDir = File(requireNotNull(data.getString(KEY_STORAGE_DIR))),
                timeoutMs = timeout,
                onLog = { line -> if (++logs <= 32) sendReply(reply, MSG_LOG, runId, line.take(800)) },
                onEmit = if (!data.getBoolean(KEY_EMIT)) null else { value ->
                    if (++emits <= 256 && value.length <= 128 * 1024) sendReply(reply, MSG_EMIT, runId, value)
                },
            ))
        }

    private suspend fun runJs(data: Bundle, timeoutMs: Long): String = with(WebSandboxIpcProtocol) {
        BiliPaiJsRuntime(
            context = applicationContext,
            storageRoot = File(data.getString(KEY_STORAGE_ROOT).orEmpty()),
            timeoutMillis = timeoutMs,
        ).runScriptLocally(
            pluginId = data.getString(KEY_PLUGIN_ID).orEmpty(),
            script = readText(data, KEY_SCRIPT),
            expression = readText(data, KEY_EXPRESSION),
            allowNetwork = data.getBoolean(KEY_NETWORK),
            allowStorage = data.getBoolean(KEY_STORAGE),
        )
    }

    private fun sendReply(replyTo: Messenger, what: Int, runId: String, value: String) {
        val data = Bundle()
        try {
            data.putString(WebSandboxIpcProtocol.KEY_RUN_ID, runId)
            WebSandboxIpcProtocol.putText(applicationContext, data, WebSandboxIpcProtocol.KEY_PAYLOAD, value)
            replyTo.send(Message.obtain(null, what).apply { this.data = data })
        } finally {
            WebSandboxIpcProtocol.closeFiles(data, WebSandboxIpcProtocol.KEY_PAYLOAD)
        }
    }

    private fun sendError(replyTo: Messenger, runId: String, error: String) {
        val reply = Message.obtain(null, WebSandboxIpcProtocol.MSG_ERROR).apply {
            data = Bundle().apply {
                putString(WebSandboxIpcProtocol.KEY_RUN_ID, runId)
                putString(WebSandboxIpcProtocol.KEY_ERROR_MESSAGE, error.take(1024))
            }
        }
        try {
            replyTo.send(reply)
        } catch (_: RemoteException) {
            // The caller process has gone away.
        }
    }
}
