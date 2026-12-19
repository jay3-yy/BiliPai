package com.android.purebilibili.core.plugin.bpx

import android.content.Context
import com.android.purebilibili.core.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

@Serializable
internal data class BpxDevCommand(
    val cmd: String = "",
    val id: String? = null,
    val source: String? = null,
    val token: String = "",
)

@Serializable
internal data class BpxDevExtensionSummary(
    val id: String,
    val name: String,
    val version: String,
    val enabled: Boolean,
    val trippedCount: Int,
    val lastError: String? = null,
)

@Serializable
internal data class BpxDevLogItem(
    val timestampMs: Long,
    val slot: String,
    val level: String,
    val message: String,
    val durationMs: Long? = null,
)

@Serializable
internal data class BpxDevResponse(
    val ok: Boolean,
    val message: String = "",
    val engine: String? = null,
    val id: String? = null,
    val version: String? = null,
    val extensions: List<BpxDevExtensionSummary>? = null,
    val logs: List<BpxDevLogItem>? = null,
)

/** Debug-only loopback session. Push stages a preview; installation always requires local approval. */
object BpxDevServer {
    const val DEFAULT_PORT = 42691
    private const val TAG = "BpxDevServer"
    private const val MAX_LINE_CHARS = 256 * 1024

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pairing = MutableStateFlow<String?>(null)
    internal val token = pairing.asStateFlow()
    private val pending = MutableStateFlow<BpxPreviewPackage?>(null)
    internal val preview = pending.asStateFlow()
    internal fun consume(value: BpxPreviewPackage) = pending.compareAndSet(value, null)
    private var expiry: Job? = null
    private val _runningFlow = MutableStateFlow(false)
    val runningFlow: StateFlow<Boolean> = _runningFlow.asStateFlow()

    @Volatile
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var acceptJob: Job? = null

    @Synchronized
    fun start(context: Context, port: Int = DEFAULT_PORT): Result<Int> = runCatching {
        check(com.android.purebilibili.BuildConfig.DEBUG) { "仅限调试版本" }
        if (_runningFlow.value && serverSocket?.isClosed == false) {
            return@runCatching serverSocket?.localPort ?: port
        }
        val appContext = context.applicationContext
        val socket = ServerSocket(port, 8, InetAddress.getByName("127.0.0.1"))
        serverSocket = socket
        val session = java.util.UUID.randomUUID().toString()
        pairing.value = session
        expiry = scope.launch {
            kotlinx.coroutines.delay(10 * 60_000L)
            synchronized(this@BpxDevServer) { if (pairing.value == session) stop() }
        }
        _runningFlow.value = true
        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                try {
                    handleClient(appContext, client, session)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Exception) {
                    Logger.w(TAG, "开发连接已断开 (${error.javaClass.simpleName})")
                }
            }
        }
        Logger.i(TAG, "Started BPX DevServer on 127.0.0.1:${socket.localPort}")
        socket.localPort
    }.onFailure { err ->
        stop()
        Logger.w(TAG, "Failed to start BPX DevServer: ${err.message}")
    }

    @Synchronized
    fun stop() {
        pairing.value = null
        pending.value = null
        expiry?.cancel()
        expiry = null
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _runningFlow.value = false
    }

    private suspend fun handleClient(appContext: Context, socket: Socket, session: String) {
        socket.use { client ->
            client.soTimeout = 10_000
            val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
            val writer = OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8)
            val input = StringBuilder()
            while (input.length <= MAX_LINE_CHARS) {
                val ch = reader.read()
                if (ch == -1 || ch == 10) break
                input.append(ch.toChar())
            }
            val line = input.toString()
            val responseJson = if (line.length > MAX_LINE_CHARS) {
                json.encodeToString(BpxDevResponse(ok = false, message = "请求体积超过 256 KiB 上限"))
            } else {
                dispatchCommandJson(
                    rawJson = line,
                    expectedToken = session.takeIf { it == pairing.value }.orEmpty(),
                    listExtensions = {
                        BpxInstaller.ensureLoaded(appContext)
                        BpxInstaller.extensionsFlow.value
                    },
                    pushSource = { rawSource ->
                        val preview = BpxOfflineCodec.parseBpxSource(
                            rawSource = rawSource,
                            sourceOrigin = "dev_server",
                            trustStatus = BpxTrustStatus.LOCAL_UNVERIFIED,
                        ).getOrThrow()
                        synchronized(this@BpxDevServer) {
                            check(pairing.value == session && pending.compareAndSet(null, preview)) { "会话已过期或仍有待审扩展" }
                        }
                        preview.manifest
                    },
                    reloadExtension = { id ->
                        BpxInstaller.ensureLoaded(appContext)
                        val rec = BpxInstaller.extensionsFlow.value.firstOrNull { it.manifest.id == id }
                            ?: throw IllegalArgumentException("未找到扩展: $id")
                        if (rec.format == "js") {
                            val script = BpxInstaller.readScriptSource(appContext, rec)
                                ?: throw IllegalStateException("找不到源码文件")
                            BpxSandboxRuntime.verifySyntax(appContext, script)
                        }
                        BpxSandboxRuntime.invalidateCache(id)
                        rec
                    },
                    readLogs = { id -> BpxRuntimeLogStore.logsFor(id) },
                )
            }
            if (pairing.value != session) return
            writer.write(responseJson)
            writer.write("\n")
            writer.flush()
        }
    }

    internal suspend fun dispatchCommandJson(
        rawJson: String,
        expectedToken: String,
        listExtensions: suspend () -> List<InstalledBpxRecord>,
        pushSource: suspend (source: String) -> BpxManifest,
        reloadExtension: suspend (id: String) -> InstalledBpxRecord,
        readLogs: (id: String) -> List<BpxLogEntry>,
    ): String {
        val response = try {
            val command = json.decodeFromString(BpxDevCommand.serializer(), rawJson.trim())
            require(expectedToken.isNotEmpty() && java.security.MessageDigest.isEqual(
                command.token.toByteArray(), expectedToken.toByteArray()
            )) { "配对凭证无效或已失效" }
            when (command.cmd.lowercase().trim()) {
                "ping" -> BpxDevResponse(ok = true, message = "pong", engine = "quickjs")
                "list" -> BpxDevResponse(
                    ok = true,
                    extensions = listExtensions().map { rec ->
                        BpxDevExtensionSummary(
                            id = rec.manifest.id,
                            name = rec.manifest.name,
                            version = rec.manifest.version,
                            enabled = rec.enabled,
                            trippedCount = rec.trippedCount,
                            lastError = rec.lastError,
                        )
                    },
                )
                "push" -> {
                    val src = command.source?.takeIf { it.isNotBlank() }
                        ?: throw IllegalArgumentException("缺少 source 字段")
                    val manifest = pushSource(src)
                    BpxDevResponse(
                        ok = true,
                        message = "请在插件中心确认安装 ${manifest.name}",
                        id = manifest.id,
                        version = manifest.version,
                    )
                }
                "reload" -> {
                    val id = command.id?.takeIf { it.isNotBlank() }
                        ?: throw IllegalArgumentException("缺少 id 字段")
                    val rec = reloadExtension(id)
                    BpxDevResponse(
                        ok = true,
                        message = "已清缓存并校验 ${rec.manifest.name}",
                        id = rec.manifest.id,
                        version = rec.manifest.version,
                    )
                }
                "logs" -> {
                    val id = command.id?.takeIf { it.isNotBlank() }
                        ?: throw IllegalArgumentException("缺少 id 字段")
                    BpxDevResponse(
                        ok = true,
                        id = id,
                        logs = readLogs(id).map { entry ->
                            BpxDevLogItem(
                                timestampMs = entry.timestampMs,
                                slot = entry.slot,
                                level = entry.level.name,
                                message = entry.message,
                                durationMs = entry.durationMs,
                            )
                        },
                    )
                }
                else -> BpxDevResponse(ok = false, message = "不支持的指令: ${command.cmd}")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            BpxDevResponse(ok = false, message = err.message ?: err.javaClass.simpleName)
        }
        return json.encodeToString(response)
    }
}
