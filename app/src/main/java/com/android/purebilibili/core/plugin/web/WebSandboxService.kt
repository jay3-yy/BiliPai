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
import com.android.purebilibili.core.plugin.bpx.BpxSandboxRuntime
import com.android.purebilibili.core.plugin.js.BiliPaiJsRuntime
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
import java.io.File
import java.io.FileOutputStream

internal object WebSandboxIpcProtocol {
    const val MSG_RUN_BPX = 1
    const val MSG_RUN_JS_PLUGIN = 2
    const val MSG_CANCEL = 3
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
    private val runs = mutableMapOf<String, Job>()
    private var releaseWhenIdle = false
    private var acceptingRequests = true

    private val messenger = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            val data = msg.data
            val runId = data.getString(WebSandboxIpcProtocol.KEY_RUN_ID).orEmpty()
            when (msg.what) {
                WebSandboxIpcProtocol.MSG_CANCEL -> runs[runId]?.cancel()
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
        releaseWhenIdle = true
        runs.values.toList().forEach { it.cancel() }
        releaseSandboxIfIdle()
        return false
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        releaseWhenIdle = true
        releaseSandboxIfIdle()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        releaseWhenIdle = true
        releaseSandboxIfIdle()
    }

    override fun onDestroy() {
        acceptingRequests = false
        releaseWhenIdle = true
        serviceScope.cancel()
        runs.clear()
        BpxSandboxRuntime.releaseWarmSandboxLocally()
        super.onDestroy()
    }

    private fun releaseSandboxIfIdle() {
        if (releaseWhenIdle && runs.isEmpty()) {
            releaseWhenIdle = false
            BpxSandboxRuntime.releaseWarmSandboxLocally()
        }
    }

    private fun startRun(command: Int, runId: String, data: Bundle, replyTo: Messenger) {
        val job = serviceScope.launch(start = CoroutineStart.LAZY) {
            try {
                withContext(Dispatchers.IO) {
                    val remaining = data.getLong(WebSandboxIpcProtocol.KEY_DEADLINE_MS) - SystemClock.elapsedRealtime()
                    val result = try {
                        withTimeout(remaining) {
                            when (command) {
                                WebSandboxIpcProtocol.MSG_RUN_BPX -> runBpx(runId, data, replyTo, remaining)
                                else -> runJs(data, remaining)
                            }
                        }
                    } catch (_: TimeoutCancellationException) {
                        ensureActive()
                        sendError(replyTo, runId, "Sandbox execution timed out")
                        return@withContext
                    }
                    ensureActive()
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
                runs.remove(runId)
                releaseSandboxIfIdle()
            }
        }
        runs[runId] = job
        job.start()
    }

    private suspend fun runBpx(runId: String, data: Bundle, replyTo: Messenger, timeoutMs: Long): String =
        with(WebSandboxIpcProtocol) {
            BpxSandboxRuntime.executeLocallyInSandbox(
                context = applicationContext,
                extensionId = data.getString(KEY_EXTENSION_ID).orEmpty(),
                allowedDomains = data.getStringArrayList(KEY_ALLOWED_DOMAINS).orEmpty().toSet(),
                storageDir = File(data.getString(KEY_STORAGE_DIR).orEmpty()).also { it.mkdirs() },
                script = readText(data, KEY_SCRIPT),
                entryFunction = data.getString(KEY_ENTRY_FUNCTION).orEmpty(),
                arg1Json = readText(data, KEY_ARG1),
                arg2Json = readText(data, KEY_ARG2),
                timeoutMs = timeoutMs,
                onEmit = if (data.getBoolean(KEY_EMIT)) {
                    { value -> sendReply(replyTo, MSG_EMIT, runId, value) }
                } else null,
            )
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
