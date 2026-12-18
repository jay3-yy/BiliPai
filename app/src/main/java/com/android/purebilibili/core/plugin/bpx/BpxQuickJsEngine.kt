package com.android.purebilibili.core.plugin.bpx

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.plugin.web.SandboxHttpCalls
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.QuickJsException
import com.dokar.quickjs.QuickJsInterruptedException
import com.dokar.quickjs.binding.define
import java.io.File
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.CookieJar
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@Serializable
data class BpxHttpResponse(
    val status: Int,
    val body: String,
    val headers: Map<String, String> = emptyMap(),
)

/**
 * 隔离网络执行抽象（便于单测注入 Mock 网络层，生产走无 Cookie + 域名白名单 + SSRF 拦截的 OkHttp）。
 */
internal interface BpxHttpExecutor {
    suspend fun get(
        url: String,
        headers: Map<String, String>,
        allowedDomains: Set<String>,
        calls: SandboxHttpCalls,
    ): BpxHttpResponse

    suspend fun post(
        url: String,
        body: String,
        headers: Map<String, String>,
        allowedDomains: Set<String>,
        calls: SandboxHttpCalls,
    ): BpxHttpResponse

    suspend fun streamSse(
        url: String,
        method: String,
        body: String,
        headers: Map<String, String>,
        allowedDomains: Set<String>,
        calls: SandboxHttpCalls,
        onEvent: suspend (String) -> Unit,
    )
}

internal class OkHttpBpxHttpExecutor(
    private val clientProvider: () -> OkHttpClient,
    private val maxResponseBytes: Int = 2 * 1024 * 1024,
) : BpxHttpExecutor {

    override suspend fun get(
        url: String,
        headers: Map<String, String>,
        allowedDomains: Set<String>,
        calls: SandboxHttpCalls,
    ): BpxHttpResponse = withContext(Dispatchers.IO) {
        BpxNetworkGuard.validateUrl(url, allowedDomains)
        val req = Request.Builder()
            .url(url.trim())
            .headers(buildHeaders(headers))
            .get()
            .build()
        calls.execute(clientProvider().newCall(req)) { resp ->
            BpxHttpResponse(
                status = resp.code,
                body = readBoundedUtf8(resp.body.source(), maxResponseBytes),
                headers = resp.headers.toMap(),
            )
        }
    }

    override suspend fun post(
        url: String,
        body: String,
        headers: Map<String, String>,
        allowedDomains: Set<String>,
        calls: SandboxHttpCalls,
    ): BpxHttpResponse = withContext(Dispatchers.IO) {
        BpxNetworkGuard.validateUrl(url, allowedDomains)
        val okHeaders = buildHeaders(headers)
        val contentType = okHeaders["Content-Type"] ?: "application/json; charset=utf-8"
        val req = Request.Builder()
            .url(url.trim())
            .headers(okHeaders)
            .post(body.toRequestBody(contentType.toMediaTypeOrNull()))
            .build()
        calls.execute(clientProvider().newCall(req)) { resp ->
            BpxHttpResponse(
                status = resp.code,
                body = readBoundedUtf8(resp.body.source(), maxResponseBytes),
                headers = resp.headers.toMap(),
            )
        }
    }

    override suspend fun streamSse(
        url: String,
        method: String,
        body: String,
        headers: Map<String, String>,
        allowedDomains: Set<String>,
        calls: SandboxHttpCalls,
        onEvent: suspend (String) -> Unit,
    ) = withContext(Dispatchers.IO) {
        BpxNetworkGuard.validateUrl(url, allowedDomains)
        val okHeaders = buildHeaders(headers)
        val reqBuilder = Request.Builder().url(url.trim()).headers(okHeaders)
        if (method.equals("GET", ignoreCase = true)) {
            reqBuilder.get()
        } else {
            val contentType = okHeaders["Content-Type"] ?: "application/json; charset=utf-8"
            reqBuilder.post(body.toRequestBody(contentType.toMediaTypeOrNull()))
        }
        val call = clientProvider().newCall(reqBuilder.build())
        calls.executeSuspend(call) { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            val source = resp.body.source()
            while (!source.exhausted()) {
                currentCoroutineContext().ensureActive()
                val line = source.readUtf8LineStrict(256L * 1024L)
                if (line.startsWith("data:")) {
                    val payload = line.removePrefix("data:").trim()
                    if (payload.isNotEmpty()) {
                        onEvent(payload)
                    }
                }
            }
        }
    }

    private fun buildHeaders(raw: Map<String, String>): Headers {
        val builder = Headers.Builder()
        raw.forEach { (k, v) ->
            if (k.isNotBlank() && !k.equals("Cookie", ignoreCase = true)) {
                builder.add(k, v)
            }
        }
        if (builder["User-Agent"] == null) {
            builder.add("User-Agent", "BiliPai-BPX-QuickJS/2.0")
        }
        return builder.build()
    }

    private fun readBoundedUtf8(source: okio.BufferedSource, maxBytes: Int): String {
        var total = 0L
        val buffer = okio.Buffer()
        while (total < maxBytes) {
            val read = source.read(buffer, minOf(8192L, maxBytes - total))
            if (read == -1L) break
            total += read
        }
        require(source.exhausted()) { "响应内容超过限制" }
        return buffer.readUtf8()
    }
}

data class BpxQuickJsExecutionRequest(
    val extensionId: String,
    val slot: String,
    val script: String,
    val entryFunction: String,
    val arg1Json: String,
    val arg2Json: String,
    val allowedDomains: Set<String>,
    val allowStorage: Boolean,
    val storageDir: File,
    val timeoutMs: Long,
    val memoryLimitBytes: Long = DEFAULT_MEMORY_LIMIT_BYTES,
    val onLog: ((String) -> Unit)? = null,
    val onEmit: ((String) -> Unit)? = null,
) {
    companion object {
        const val DEFAULT_MEMORY_LIMIT_BYTES = 24L * 1024L * 1024L
        const val DEFAULT_STACK_LIMIT_BYTES = 1024L * 1024L
    }
}

/**
 * 轻量级 QuickJS 沙盒引擎（BPX v2）：
 * - 在独立扩展进程内执行，按调用创建和关闭引擎；
 * - 按扩展 ID 独立加锁，不同扩展并发执行互不阻塞；
 * - 硬内存上限（24 MiB）、栈上限（1 MiB）、原生 CPU 超时中断（`evaluationTimeoutMillis`）；
 * - 严格按声明校验 `permissions.networkDomains` 与 `permissions.storage`，默认物理无 Cookie；
 * - 原生桥接 `BiliPai.http.{get,post,streamSse}`、`BiliPai.html.parse`（Jsoup）、
 *   `BiliPai.crypto`、`BiliPai.storage`、`BiliPai.log` 与 `console.*`。
 */
internal class BpxQuickJsEngine(
    private val httpExecutor: BpxHttpExecutor = defaultHttpExecutor(),
    private val logStore: BpxRuntimeLogStore = BpxRuntimeLogStore,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val extensionLocks = ConcurrentHashMap<String, Mutex>()

    /**
     * 静态编译期语法校验（仅编译字节码，不执行用户代码）。
     */
    fun verifySyntax(script: String, filename: String = "extension.bpx.js"): Result<Unit> = runCatching {
        val quickJs = QuickJs.create(jobDispatcher = Dispatchers.Default)
        try {
            quickJs.memoryLimit = 8L * 1024L * 1024L
            quickJs.maxStackSize = 512L * 1024L
            quickJs.compile(code = script, filename = filename, asModule = false)
        } finally {
            quickJs.close()
        }
    }

    suspend fun execute(request: BpxQuickJsExecutionRequest): String {
        val lock = extensionLocks.computeIfAbsent(request.extensionId) { Mutex() }
        return lock.withLock {
            executeUnlocked(request)
        }
    }

    private suspend fun executeUnlocked(request: BpxQuickJsExecutionRequest): String {
        val startedAt = System.nanoTime()
        val calls = SandboxHttpCalls()
        val htmlSession = BpxHtmlSession()
        val quickJs = QuickJs.create(jobDispatcher = Dispatchers.Default).apply {
            memoryLimit = request.memoryLimitBytes
            maxStackSize = BpxQuickJsExecutionRequest.DEFAULT_STACK_LIMIT_BYTES
            evaluationTimeoutMillis = request.timeoutMs.coerceAtLeast(500L)
        }
        val cancellation = Job(currentCoroutineContext().job)
        cancellation.invokeOnCompletion { calls.cancel() }
        try {
            bindHostBridge(
                quickJs = quickJs,
                request = request,
                calls = calls,
                htmlSession = htmlSession,
            )
            val harness = buildHarnessScript(
                userScript = request.script,
                entryFunction = request.entryFunction,
                arg1Json = request.arg1Json,
                arg2Json = request.arg2Json,
            )
            val resultJson = withTimeout(request.timeoutMs) {
                quickJs.evaluate<String?>(
                    code = harness,
                    filename = "${request.extensionId}.bpx.js",
                    asModule = false,
                )
            } ?: "{}"
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
            logStore.append(
                extensionId = request.extensionId,
                slot = request.slot,
                level = BpxLogLevel.INFO,
                message = "${request.entryFunction}() 执行完成",
                durationMs = elapsedMs,
            )
            return resultJson
        } catch (timeout: TimeoutCancellationException) {
            quickJs.interruptEvaluation()
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
            val msg = "脚本执行超时（>${request.timeoutMs}ms）"
            logStore.append(request.extensionId, request.slot, BpxLogLevel.ERROR, msg, elapsedMs)
            throw IllegalStateException(msg, timeout)
        } catch (interrupted: QuickJsInterruptedException) {
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
            val msg = "脚本运行超时或被中止（>${request.timeoutMs}ms）"
            logStore.append(request.extensionId, request.slot, BpxLogLevel.ERROR, msg, elapsedMs)
            throw IllegalStateException(msg, interrupted)
        } catch (cancelled: CancellationException) {
            quickJs.interruptEvaluation()
            throw cancelled
        } catch (jsErr: QuickJsException) {
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
            val loc = jsErr.lineNumber?.let { line -> " (line $line)" }.orEmpty()
            val msg = "${jsErr.message ?: "JS 执行异常"}$loc"
            logStore.append(request.extensionId, request.slot, BpxLogLevel.ERROR, msg, elapsedMs)
            throw IllegalStateException(msg, jsErr)
        } catch (other: Exception) {
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
            val msg = other.message ?: other.javaClass.simpleName
            logStore.append(request.extensionId, request.slot, BpxLogLevel.ERROR, msg, elapsedMs)
            throw other
        } finally {
            cancellation.complete()
            calls.cancel()
            htmlSession.close()
            quickJs.close()
        }
    }

    private fun bindHostBridge(
        quickJs: QuickJs,
        request: BpxQuickJsExecutionRequest,
        calls: SandboxHttpCalls,
        htmlSession: BpxHtmlSession,
    ) {
        quickJs.define("__BpxHost") {
            asyncFunction("httpGet") { args ->
                val url = args.getOrNull(0)?.toString().orEmpty()
                val headers = parseHeadersMap(args.getOrNull(1)?.toString())
                val resp = httpExecutor.get(url, headers, request.allowedDomains, calls)
                json.encodeToString(resp)
            }
            asyncFunction("httpPost") { args ->
                val url = args.getOrNull(0)?.toString().orEmpty()
                val body = args.getOrNull(1)?.toString().orEmpty()
                val headers = parseHeadersMap(args.getOrNull(2)?.toString())
                val resp = httpExecutor.post(url, body, headers, request.allowedDomains, calls)
                json.encodeToString(resp)
            }
            asyncFunction("httpStreamSse") { args ->
                val cbId = args.getOrNull(0)?.toString().orEmpty()
                val url = args.getOrNull(1)?.toString().orEmpty()
                val initJson = args.getOrNull(2)?.toString().orEmpty()
                val initObj = runCatching { json.parseToJsonElement(initJson) as? JsonObject }.getOrNull()
                val method = (initObj?.get("method") as? JsonPrimitive)?.content ?: "POST"
                val body = (initObj?.get("body") as? JsonPrimitive)?.content.orEmpty()
                val headers = parseHeadersMap(initObj?.get("headers")?.toString())
                httpExecutor.streamSse(
                    url = url,
                    method = method,
                    body = body,
                    headers = headers,
                    allowedDomains = request.allowedDomains,
                    calls = calls,
                    onEvent = { payload ->
                        val jsDispatch = "globalThis.__bpxOnSseEvent && globalThis.__bpxOnSseEvent(${json.encodeToString(cbId)}, ${json.encodeToString(payload)});"
                        quickJs.evaluate<Unit>(jsDispatch)
                    },
                )
                ""
            }
            function("htmlParse") { args ->
                val html = args.getOrNull(0)?.toString().orEmpty()
                val baseUri = args.getOrNull(1)?.toString().orEmpty()
                htmlSession.parse(html, baseUri)
            }
            function("htmlSelect") { args ->
                val docId = (args.getOrNull(0) as? Number)?.toInt()
                    ?: args.getOrNull(0)?.toString()?.toIntOrNull()
                    ?: throw IllegalArgumentException("无效的 HTML docId")
                val selector = args.getOrNull(1)?.toString().orEmpty()
                val limit = (args.getOrNull(2) as? Number)?.toInt() ?: 100
                htmlSession.select(docId, selector, limit)
            }
            function("htmlSelectOne") { args ->
                val docId = (args.getOrNull(0) as? Number)?.toInt()
                    ?: args.getOrNull(0)?.toString()?.toIntOrNull()
                    ?: throw IllegalArgumentException("无效的 HTML docId")
                val selector = args.getOrNull(1)?.toString().orEmpty()
                htmlSession.selectOne(docId, selector)
            }
            function("htmlSelectFragment") { args ->
                val fragment = args.getOrNull(0)?.toString().orEmpty()
                val selector = args.getOrNull(1)?.toString().orEmpty()
                val limit = (args.getOrNull(2) as? Number)?.toInt() ?: 100
                htmlSession.selectFragment(fragment, selector, limit)
            }
            function("htmlSelectOneFragment") { args ->
                val fragment = args.getOrNull(0)?.toString().orEmpty()
                val selector = args.getOrNull(1)?.toString().orEmpty()
                htmlSession.selectOneFragment(fragment, selector)
            }
            function("storageGet") { args ->
                requireStoragePermission(request)
                val key = args.getOrNull(0)?.toString().orEmpty()
                if (key.isBlank()) return@function null
                val file = File(request.storageDir, key.safeStorageKey())
                if (file.isFile) runCatching { file.readText(Charsets.UTF_8) }.getOrNull() else null
            }
            function("storageSet") { args ->
                requireStoragePermission(request)
                val key = args.getOrNull(0)?.toString().orEmpty()
                val value = args.getOrNull(1)?.toString().orEmpty()
                require(key.isNotBlank()) { "存储 key 不能为空" }
                require(value.toByteArray(Charsets.UTF_8).size <= MAX_STORAGE_VALUE_BYTES) {
                    "单条存储值超过 64 KiB 限制"
                }
                request.storageDir.mkdirs()
                val existingFiles = request.storageDir.listFiles { f -> f.isFile }.orEmpty()
                val target = File(request.storageDir, key.safeStorageKey())
                if (!target.exists() && existingFiles.size >= MAX_STORAGE_KEYS) {
                    throw IllegalStateException("扩展存储键数量超过上限（$MAX_STORAGE_KEYS）")
                }
                target.writeText(value, Charsets.UTF_8)
                Unit
            }
            function("storageRemove") { args ->
                requireStoragePermission(request)
                val key = args.getOrNull(0)?.toString().orEmpty()
                if (key.isNotBlank()) {
                    File(request.storageDir, key.safeStorageKey()).delete()
                }
                Unit
            }
            function("md5") { args -> digestHex("MD5", args.getOrNull(0)?.toString().orEmpty()) }
            function("sha256") { args -> digestHex("SHA-256", args.getOrNull(0)?.toString().orEmpty()) }
            function("hmacSha256") { args ->
                val key = args.getOrNull(0)?.toString().orEmpty()
                val message = args.getOrNull(1)?.toString().orEmpty()
                val mac = Mac.getInstance("HmacSHA256")
                mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
                mac.doFinal(message.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
            }
            function("base64Encode") { args ->
                Base64.getEncoder().encodeToString(args.getOrNull(0)?.toString().orEmpty().toByteArray(Charsets.UTF_8))
            }
            function("base64Decode") { args ->
                String(Base64.getDecoder().decode(args.getOrNull(0)?.toString().orEmpty()), Charsets.UTF_8)
            }
            function("emit") { args ->
                val payload = args.getOrNull(0)?.toString().orEmpty()
                if (payload.isNotBlank()) {
                    request.onEmit?.invoke(payload)
                }
                Unit
            }
            function("log") { args ->
                val rawLevel = args.getOrNull(0)?.toString().orEmpty()
                val rawMsg = args.getOrNull(1)?.toString()
                val (level, message) = if (rawMsg == null) {
                    BpxLogLevel.INFO to rawLevel
                } else {
                    parseLogLevel(rawLevel) to rawMsg
                }
                if (!request.slot.startsWith("lifecycle.")) {
                    logStore.append(request.extensionId, request.slot, level, message)
                    request.onLog?.invoke(message)
                }
                Unit
            }
        }
    }

    private fun buildHarnessScript(
        userScript: String,
        entryFunction: String,
        arg1Json: String,
        arg2Json: String,
    ): String {
        val fnName = json.encodeToString(entryFunction)
        return """
        await (async function() {
          const __sseCallbacks = Object.create(null);
          globalThis.__bpxOnSseEvent = function(cbId, dataStr) {
            const fn = __sseCallbacks[cbId];
            if (typeof fn === 'function') {
              try { fn({ data: dataStr }); } catch (_) {}
            }
          };
          function __wrapHtmlElement(raw) {
            if (!raw) return null;
            return {
              tagName: raw.tagName || '',
              text: raw.text || '',
              html: raw.html || '',
              attrs: raw.attrs || {},
              attr: function(name) {
                const key = String(name || '');
                return (raw.attrs && Object.prototype.hasOwnProperty.call(raw.attrs, key)) ? raw.attrs[key] : null;
              },
              select: function(selector, limit) {
                const list = JSON.parse(__BpxHost.htmlSelectFragment(raw.html || '', String(selector || ''), Number(limit || 100)));
                return Array.isArray(list) ? list.map(__wrapHtmlElement) : [];
              },
              selectOne: function(selector) {
                const item = JSON.parse(__BpxHost.htmlSelectOneFragment(raw.html || '', String(selector || '')));
                return __wrapHtmlElement(item);
              }
            };
          }
          globalThis.console = {
            debug: (...a) => __BpxHost.log('DEBUG', a.map(String).join(' ')),
            log: (...a) => __BpxHost.log('INFO', a.map(String).join(' ')),
            info: (...a) => __BpxHost.log('INFO', a.map(String).join(' ')),
            warn: (...a) => __BpxHost.log('WARN', a.map(String).join(' ')),
            error: (...a) => __BpxHost.log('ERROR', a.map(String).join(' '))
          };
          globalThis.BiliPai = Object.freeze({
            http: Object.freeze({
              get: async (url, headers) => JSON.parse(await __BpxHost.httpGet(String(url), JSON.stringify(headers || {}))),
              post: async (url, body, headers) => JSON.parse(await __BpxHost.httpPost(String(url), String(body == null ? '' : body), JSON.stringify(headers || {}))),
              streamSse: async (url, init, onEvent) => {
                const cbId = 'sse_' + Math.random().toString(36).slice(2);
                __sseCallbacks[cbId] = onEvent;
                try {
                  await __BpxHost.httpStreamSse(cbId, String(url), JSON.stringify(init || {}));
                } finally {
                  delete __sseCallbacks[cbId];
                }
              }
            }),
            html: Object.freeze({
              parse: (html, baseUri) => {
                const meta = JSON.parse(__BpxHost.htmlParse(String(html == null ? '' : html), String(baseUri || '')));
                const docId = meta.docId;
                return {
                  title: meta.title || '',
                  text: meta.text || '',
                  select: (selector, limit) => {
                    const list = JSON.parse(__BpxHost.htmlSelect(docId, String(selector || ''), Number(limit || 100)));
                    return Array.isArray(list) ? list.map(__wrapHtmlElement) : [];
                  },
                  selectOne: (selector) => {
                    const item = JSON.parse(__BpxHost.htmlSelectOne(docId, String(selector || '')));
                    return __wrapHtmlElement(item);
                  }
                };
              }
            }),
            crypto: Object.freeze({
              md5: (s) => String(__BpxHost.md5(String(s == null ? '' : s))),
              sha256: (s) => String(__BpxHost.sha256(String(s == null ? '' : s))),
              hmacSha256: (k, m) => String(__BpxHost.hmacSha256(String(k == null ? '' : k), String(m == null ? '' : m))),
              base64Encode: (s) => String(__BpxHost.base64Encode(String(s == null ? '' : s))),
              base64Decode: (s) => String(__BpxHost.base64Decode(String(s == null ? '' : s)))
            }),
            storage: Object.freeze({
              get: async (k) => __BpxHost.storageGet(String(k == null ? '' : k)),
              set: async (k, v) => { __BpxHost.storageSet(String(k == null ? '' : k), String(v == null ? '' : v)); },
              remove: async (k) => { __BpxHost.storageRemove(String(k == null ? '' : k)); }
            }),
            log: (levelOrMsg, maybeMsg) => {
              if (maybeMsg === undefined) {
                __BpxHost.log('INFO', String(levelOrMsg == null ? '' : levelOrMsg));
              } else {
                __BpxHost.log(String(levelOrMsg || 'INFO'), String(maybeMsg == null ? '' : maybeMsg));
              }
            }
          });
          globalThis.BPX = undefined;
          $userScript
          const pkg = globalThis.BPX;
          const fn = pkg && pkg.handlers && pkg.handlers[$fnName];
          if (typeof fn !== 'function') {
            throw new Error('未找到插槽处理函数: ' + $fnName);
          }
          const emit = (doc) => __BpxHost.emit(JSON.stringify(doc == null ? {} : doc));
          const out = await fn($arg1Json, $arg2Json, emit);
          return JSON.stringify(out == null ? {} : out);
        })();
        """.trimIndent()
    }

    private fun requireStoragePermission(request: BpxQuickJsExecutionRequest) {
        if (!request.allowStorage) {
            throw SecurityException("拦截未授权存储访问：请在 permissions.storage 中声明 true")
        }
    }

    private fun parseHeadersMap(rawJson: String?): Map<String, String> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        val obj = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull() ?: return emptyMap()
        val result = LinkedHashMap<String, String>()
        obj.forEach { (k, v) ->
            (v as? JsonPrimitive)?.content?.takeIf { k.isNotBlank() }?.let { result[k] = it }
        }
        return result
    }

    private fun parseLogLevel(raw: String): BpxLogLevel = when (raw.uppercase().trim()) {
        "DEBUG" -> BpxLogLevel.DEBUG
        "WARN", "WARNING" -> BpxLogLevel.WARN
        "ERROR", "ERR" -> BpxLogLevel.ERROR
        else -> BpxLogLevel.INFO
    }

    private fun digestHex(algorithm: String, text: String): String =
        MessageDigest.getInstance(algorithm)
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun String.safeStorageKey(): String =
        replace(Regex("[^A-Za-z0-9_.-]"), "_").take(96).also { require(it != "." && it != "..") }

    companion object {
        private const val MAX_STORAGE_VALUE_BYTES = 64 * 1024
        private const val MAX_STORAGE_KEYS = 128

        private val sharedIsolatedClient by lazy {
            BpxNetworkGuard.restrict(OkHttpClient.Builder())
                .cookieJar(CookieJar.NO_COOKIES)
                .protocols(NetworkModule.resolveSharedNetworkProtocols())
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .build()
                .also { NetworkModule.registerIdleConnectionPool(it.connectionPool) }
        }

        internal fun defaultHttpExecutor(): BpxHttpExecutor =
            OkHttpBpxHttpExecutor(clientProvider = { sharedIsolatedClient })
    }
}
