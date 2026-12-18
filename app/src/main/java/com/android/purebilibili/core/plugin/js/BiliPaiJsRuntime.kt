package com.android.purebilibili.core.plugin.js

import android.content.Context
import com.android.purebilibili.R
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.plugin.bpx.BpxHtmlSession
import com.android.purebilibili.core.plugin.bpx.BpxLogLevel
import com.android.purebilibili.core.plugin.bpx.BpxNetworkGuard
import com.android.purebilibili.core.plugin.bpx.BpxOfflineCodec
import com.android.purebilibili.core.plugin.bpx.BpxRuntimeLogStore
import com.android.purebilibili.core.plugin.web.PluginSafety
import com.android.purebilibili.core.plugin.web.PluginsPaused
import com.android.purebilibili.core.plugin.web.SandboxHttpCalls
import com.android.purebilibili.core.plugin.web.WebSandboxClient
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.data.repository.videoMetadataAccountScope
import com.android.purebilibili.plugin.sdk.PluginCapability
import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.QuickJsException
import com.dokar.quickjs.QuickJsInterruptedException
import com.dokar.quickjs.binding.define
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.CookieJar
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * 传统 `.bilipai.js`（`window.BiliPaiPlugin`）运行时的 QuickJS 统一引擎：
 * - 预览和执行均经独立脚本进程，使用每次调用的授权快照；
 * - 注入完整兼容的 `window` / `globalThis.BiliPai`（`http.{get,post}`、Jsoup `dom.parse`、`storage`、`log`）；
 * - 强制校验 `PluginCapability.NETWORK` / `PluginCapability.PLUGIN_STORAGE`（预览阶段默认双关）；
 * - 独立无 Cookie 网络栈 + SSRF 内网/回环地址拦截 + 24 MiB 内存与原生 CPU 超时中断。
 */
class BiliPaiJsRuntime(
    context: Context,
    private val storageRoot: File = File(context.filesDir, "bilipai_js_plugin_storage"),
    private val timeoutMillis: Long = 15_000L,
    private val moduleCache: BiliPaiJsModuleResultCache = BiliPaiJsModuleResultCache.createDefault(context),
) {
    private val appContext = context.applicationContext
    private val store = BiliPaiJsPluginInstallStore.createDefault(context)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun previewManifest(script: String): Result<BiliPaiJsPluginManifest> = runCatching {
        val payload = runScriptInQuickJs(
            pluginId = "preview",
            script = script,
            expression = buildBiliPaiJsPreviewExpression(),
            allowNetwork = false,
            allowStorage = false,
        )
        val manifest = json.decodeFromString(BiliPaiJsPluginManifest.serializer(), payload)
        validateBiliPaiJsPluginManifest(manifest)?.let { error ->
            throw IllegalArgumentException(error)
        }
        manifest
    }.onFailure { if (it is CancellationException) throw it }

    private suspend fun <T> loadForAccount(
        installed: InstalledBiliPaiJsPlugin,
        load: suspend (String, String, () -> Boolean) -> T,
    ): Result<T> = withContext(Dispatchers.IO) {
        runCatching {
            if (PluginSafety.isPaused(appContext)) throw PluginsPaused()
            val generation = PluginSafety.generation
            val identity = TokenManager.accountIdentity.value
            val scope = videoMetadataAccountScope()
            check(store.readInstalled(installed.manifest.id) == installed) { "插件授权已变更，请重新打开" }
            val prefix = "$scope/${identity.generation}/${installed.activationId}/${installed.installedAtMillis}/${installed.sourceSha256}/"
            fun valid() = identity == TokenManager.accountIdentity.value && scope == videoMetadataAccountScope() &&
                generation == PluginSafety.generation && store.readInstalled(installed.manifest.id) == installed
            val result = load(prefix, identity.mid?.toString() ?: "guest", ::valid)
            check(valid()) { "插件会话已变化，请重新打开" }
            result
        }
    }

    suspend fun loadModuleItems(
        installed: InstalledBiliPaiJsPlugin,
        module: BiliPaiJsModule,
        paramsJson: String = "{}",
        dryRun: Boolean = false,
    ): Result<List<BiliPaiJsMediaItem>> = loadForAccount(installed) { cacheScope, owner, valid ->
        if (dryRun) {
            val script = store.readScript(installed).getOrThrow()
            return@loadForAccount decodeMediaItems(runScriptInQuickJs(
                pluginId = installed.manifest.id, owner = owner, valid = valid, script = script,
                expression = buildBiliPaiJsModuleExpression(module.functionName, paramsJson),
                allowNetwork = false, allowStorage = false,
            ))
        }
        check(installed.enabled) { "插件已停用" }
        val normalizedParams = paramsJson.ifBlank { "{}" }
        val moduleId = module.id.ifBlank { module.functionName }
        moduleCache.read(
            pluginId = installed.manifest.id,
            moduleId = cacheScope + moduleId,
            paramsJson = normalizedParams,
            cacheDurationSeconds = module.cacheDuration,
        )?.let { cachedPayload ->
            return@loadForAccount decodeMediaItems(cachedPayload)
        }
        val script = store.readScript(installed).getOrThrow()
        val expression = buildBiliPaiJsModuleExpression(
            functionName = module.functionName,
            paramsJson = normalizedParams,
        )
        val payload = runScriptInQuickJs(
            pluginId = installed.manifest.id,
            owner = owner,
            valid = valid,
            script = script,
            expression = expression,
            allowNetwork = PluginCapability.NETWORK in installed.grantedCapabilities,
            allowStorage = PluginCapability.PLUGIN_STORAGE in installed.grantedCapabilities,
        )
        check(valid()) { "插件会话已变化，请重新打开" }
        moduleCache.write(
            pluginId = installed.manifest.id,
            moduleId = cacheScope + moduleId,
            paramsJson = normalizedParams,
            cacheDurationSeconds = module.cacheDuration,
            payload = payload,
        )
        decodeMediaItems(payload)
    }.onFailure { if (it is CancellationException) throw it }

    fun clearPluginCache(pluginId: String) {
        require(pluginId.isNotBlank() && pluginId.safeStorageName() == pluginId)
        moduleCache.clearPlugin(pluginId)
    }

    internal fun clearRemovedPlugin(pluginId: String) {
        clearPluginCache(pluginId)
        File(storageRoot, pluginId).takeIf { dir -> dir.listFiles()?.all { it.isFile } == true }?.deleteRecursively()
        storageRoot.listFiles().orEmpty().filter { it.isDirectory }.forEach { owner ->
            owner.listFiles().orEmpty().filter { it.isDirectory }.forEach { version ->
                File(version, pluginId).deleteRecursively()
            }
        }
    }

    suspend fun loadDetailItems(
        installed: InstalledBiliPaiJsPlugin,
        link: String,
    ): Result<List<BiliPaiJsMediaItem>> = loadForAccount(installed) { cacheScope, owner, valid ->
        check(installed.enabled) { "插件已停用" }
        val functionName = installed.manifest.detailFunctionName
        if (functionName.isBlank()) {
            throw IllegalArgumentException(localizedString(R.string.w17_js_no_detail_fn, "插件未声明详情函数（detailFunctionName）"))
        }
        val cacheKey = """{"link":${Json.encodeToString(link)}}"""
        moduleCache.read(
            pluginId = installed.manifest.id,
            moduleId = cacheScope + DETAIL_CACHE_MODULE_ID,
            paramsJson = cacheKey,
            cacheDurationSeconds = installed.manifest.detailCacheDuration,
        )?.let { cachedPayload ->
            return@loadForAccount decodeMediaItems(cachedPayload)
        }
        val script = store.readScript(installed).getOrThrow()
        val expression = buildBiliPaiJsModuleExpression(
            functionName = functionName,
            paramsJson = cacheKey,
        )
        val payload = runScriptInQuickJs(
            pluginId = installed.manifest.id,
            owner = owner,
            valid = valid,
            script = script,
            expression = expression,
            allowNetwork = PluginCapability.NETWORK in installed.grantedCapabilities,
            allowStorage = PluginCapability.PLUGIN_STORAGE in installed.grantedCapabilities,
        )
        check(valid()) { "插件会话已变化，请重新打开" }
        moduleCache.write(
            pluginId = installed.manifest.id,
            moduleId = cacheScope + DETAIL_CACHE_MODULE_ID,
            paramsJson = cacheKey,
            cacheDurationSeconds = installed.manifest.detailCacheDuration,
            payload = payload,
        )
        decodeMediaItems(payload)
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun loadDanmuComments(
        installed: InstalledBiliPaiJsPlugin,
        title: String,
    ): Result<List<BiliPaiJsDanmuComment>> = loadForAccount(installed) { cacheScope, owner, valid ->
        check(installed.enabled) { "插件已停用" }
        val functionName = installed.manifest.danmakuFunctionName
        if (functionName.isBlank()) {
            throw IllegalArgumentException(localizedString(R.string.w17_js_no_dm_fn, "插件未声明弹幕函数（danmakuFunctionName）"))
        }
        if (PluginCapability.DANMAKU_STREAM !in installed.grantedCapabilities) {
            throw SecurityException(localizedString(R.string.w17_js_no_dm_perm, "插件未获得 DANMAKU_STREAM 弹幕流权限"))
        }
        val cacheKey = """{"title":${Json.encodeToString(title)}}"""
        moduleCache.read(
            pluginId = installed.manifest.id,
            moduleId = cacheScope + DANMAKU_CACHE_MODULE_ID,
            paramsJson = cacheKey,
            cacheDurationSeconds = installed.manifest.danmakuCacheDuration,
        )?.let { cachedPayload ->
            return@loadForAccount decodeDanmuComments(cachedPayload)
        }
        val script = store.readScript(installed).getOrThrow()
        val expression = buildBiliPaiJsModuleExpression(
            functionName = functionName,
            paramsJson = cacheKey,
        )
        val payload = runScriptInQuickJs(
            pluginId = installed.manifest.id,
            owner = owner,
            valid = valid,
            script = script,
            expression = expression,
            allowNetwork = PluginCapability.NETWORK in installed.grantedCapabilities,
            allowStorage = PluginCapability.PLUGIN_STORAGE in installed.grantedCapabilities,
        )
        check(valid()) { "插件会话已变化，请重新打开" }
        moduleCache.write(
            pluginId = installed.manifest.id,
            moduleId = cacheScope + DANMAKU_CACHE_MODULE_ID,
            paramsJson = cacheKey,
            cacheDurationSeconds = installed.manifest.danmakuCacheDuration,
            payload = payload,
        )
        decodeDanmuComments(payload)
    }.onFailure { if (it is CancellationException) throw it }

    private suspend fun runScriptInQuickJs(
        pluginId: String,
        owner: String = "preview",
        valid: () -> Boolean = { true },
        script: String,
        expression: String,
        allowNetwork: Boolean,
        allowStorage: Boolean,
    ): String = WebSandboxClient.runJsPlugin(
        context = appContext,
        valid = valid,
        pluginId = pluginId,
        storageRootPath = File(storageRoot, "$owner/${BpxOfflineCodec.sha256Hex(script.toByteArray())}").absolutePath,
        script = script,
        expression = expression,
        timeoutMs = timeoutMillis,
        allowNetwork = allowNetwork,
        allowStorage = allowStorage,
    )

    internal suspend fun runScriptLocally(
        pluginId: String,
        script: String,
        expression: String,
        allowNetwork: Boolean,
        allowStorage: Boolean,
    ): String {
        val calls = SandboxHttpCalls()
        val htmlSession = BpxHtmlSession()
        val storageDir = File(storageRoot, pluginId.safeStorageName())
        val quickJs = QuickJs.create(jobDispatcher = Dispatchers.Default).apply {
            memoryLimit = 24L * 1024L * 1024L
            maxStackSize = 1024L * 1024L
            evaluationTimeoutMillis = timeoutMillis.coerceAtLeast(1_000L)
        }
        val cancellation = Job(currentCoroutineContext().job)
        cancellation.invokeOnCompletion { calls.cancel() }
        try {
            quickJs.define("__LegacyHost") {
                function("httpGet") { args ->
                    if (!allowNetwork) throw SecurityException("插件未授予 NETWORK 联网权限")
                    val url = args.getOrNull(0)?.toString().orEmpty()
                    val headersJson = args.getOrNull(1)?.toString().orEmpty()
                    executeHttpGet(url, headersJson, calls)
                }
                function("httpPost") { args ->
                    if (!allowNetwork) throw SecurityException("插件未授予 NETWORK 联网权限")
                    val url = args.getOrNull(0)?.toString().orEmpty()
                    val body = args.getOrNull(1)?.toString().orEmpty()
                    val headersJson = args.getOrNull(2)?.toString().orEmpty()
                    executeHttpPost(url, body, headersJson, calls)
                }
                function("domParse") { args ->
                    htmlSession.parse(args.getOrNull(0)?.toString().orEmpty())
                }
                function("domSelect") { args ->
                    val docId = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                    val sel = args.getOrNull(1)?.toString().orEmpty()
                    htmlSession.select(docId, sel, 200)
                }
                function("domSelectOne") { args ->
                    val docId = (args.getOrNull(0) as? Number)?.toInt() ?: 0
                    val sel = args.getOrNull(1)?.toString().orEmpty()
                    htmlSession.selectOne(docId, sel)
                }
                function("domSelectFrag") { args ->
                    val frag = args.getOrNull(0)?.toString().orEmpty()
                    val sel = args.getOrNull(1)?.toString().orEmpty()
                    htmlSession.selectFragment(frag, sel, 200)
                }
                function("domSelectOneFrag") { args ->
                    val frag = args.getOrNull(0)?.toString().orEmpty()
                    val sel = args.getOrNull(1)?.toString().orEmpty()
                    htmlSession.selectOneFragment(frag, sel)
                }
                function("storageGet") { args ->
                    if (!allowStorage) throw SecurityException("插件未授予 PLUGIN_STORAGE 存储权限")
                    val key = args.getOrNull(0)?.toString().orEmpty()
                    if (key.isBlank()) return@function null
                    val f = File(storageDir, key.safeStorageName())
                    if (f.isFile) runCatching { f.readText(Charsets.UTF_8) }.getOrNull() else null
                }
                function("storageSet") { args ->
                    if (!allowStorage) throw SecurityException("插件未授予 PLUGIN_STORAGE 存储权限")
                    val key = args.getOrNull(0)?.toString().orEmpty()
                    val value = args.getOrNull(1)?.toString().orEmpty()
                    if (key.isBlank()) return@function Unit
                    require(value.toByteArray(Charsets.UTF_8).size <= 64 * 1024) { "存储值超过 64 KiB 上限" }
                    storageDir.mkdirs()
                    File(storageDir, key.safeStorageName()).writeText(value, Charsets.UTF_8)
                    Unit
                }
                function("storageRemove") { args ->
                    if (!allowStorage) throw SecurityException("插件未授予 PLUGIN_STORAGE 存储权限")
                    val key = args.getOrNull(0)?.toString().orEmpty()
                    if (key.isNotBlank()) File(storageDir, key.safeStorageName()).delete()
                    Unit
                }
                function("log") { args ->
                    val msg = args.getOrNull(0)?.toString().orEmpty()
                    BpxRuntimeLogStore.append(pluginId, "legacy.js", BpxLogLevel.INFO, msg)
                    Unit
                }
            }

            val harness = buildBiliPaiJsQuickJsHarness(script, expression)
            return withTimeout(timeoutMillis) {
                quickJs.evaluate<String?>(
                    code = harness,
                    filename = "$pluginId.bilipai.js",
                    asModule = false,
                ) ?: "null"
            }
        } catch (_: TimeoutCancellationException) {
            quickJs.interruptEvaluation()
            currentCoroutineContext().ensureActive()
            throw IllegalStateException(
                localizedString(
                    R.string.w17_js_exec_timeout_fmt,
                    "执行超时（${timeoutMillis / 1000} 秒）：数据源未在时限内返回，请检查网络或数据源地址是否可达",
                    timeoutMillis / 1000,
                )
            )
        } catch (_: QuickJsInterruptedException) {
            throw IllegalStateException(
                localizedString(
                    R.string.w17_js_exec_timeout_fmt,
                    "执行超时（${timeoutMillis / 1000} 秒）：数据源未在时限内返回，请检查网络或数据源地址是否可达",
                    timeoutMillis / 1000,
                )
            )
        } catch (cancelled: CancellationException) {
            quickJs.interruptEvaluation()
            throw cancelled
        } catch (err: QuickJsException) {
            throw IllegalStateException(err.message?.ifBlank { null } ?: localizedString(R.string.w17_js_exec_fail, "JS 插件执行失败"), err)
        } finally {
            cancellation.complete()
            calls.cancel()
            htmlSession.close()
            quickJs.close()
        }
    }

    private fun executeHttpGet(url: String, headersJson: String, calls: SandboxHttpCalls): String {
        validatePublicHttpUrl(url)
        val req = Request.Builder()
            .url(url.trim())
            .headers(parseHeaders(headersJson))
            .get()
            .build()
        return executeOkHttp(req, calls)
    }

    private fun executeHttpPost(url: String, body: String, headersJson: String, calls: SandboxHttpCalls): String {
        validatePublicHttpUrl(url)
        val headers = parseHeaders(headersJson)
        val contentType = headers["Content-Type"] ?: "application/json; charset=utf-8"
        val req = Request.Builder()
            .url(url.trim())
            .headers(headers)
            .post(body.toRequestBody(contentType.toMediaTypeOrNull()))
            .build()
        return executeOkHttp(req, calls)
    }

    private fun executeOkHttp(request: Request, calls: SandboxHttpCalls): String {
        return calls.execute(isolatedHttpClient.newCall(request)) { response ->
            val headers = LinkedHashMap<String, String>()
            for (i in 0 until response.headers.size) {
                headers[response.headers.name(i)] = response.headers.value(i)
            }
            json.encodeToString(
                HttpResponse(
                    code = response.code,
                    body = response.body.source().let { source ->
                        require(!source.request(4L * 1024 * 1024 + 1)) { "响应超过 4 MiB" }
                        response.body.string()
                    },
                    headers = headers,
                )
            )
        }
    }

    private fun validatePublicHttpUrl(rawUrl: String) {
        val parsed = rawUrl.trim().toHttpUrlOrNull()
            ?: throw SecurityException("JS 插件仅允许访问合法的 HTTP/HTTPS 地址")
        if (parsed.scheme != "http" && parsed.scheme != "https") {
            throw SecurityException("JS 插件仅允许 HTTP/HTTPS 协议: ${parsed.scheme}")
        }
        val host = parsed.host.lowercase()
        if (BpxNetworkGuard.isBlockedHostName(host)) {
            throw SecurityException("JS 插件禁止访问本机或内网地址: $host")
        }
    }

    private fun parseHeaders(headersJson: String): Headers {
        val builder = Headers.Builder()
        val obj = runCatching { json.parseToJsonElement(headersJson) as? JsonObject }.getOrNull()
        obj?.forEach { (k, v) ->
            val value = (v as? JsonPrimitive)?.content
            if (k.isNotBlank() && value != null && !k.equals("Cookie", ignoreCase = true)) {
                builder.add(k, value)
            }
        }
        if (builder["User-Agent"] == null) {
            builder.add("User-Agent", DEFAULT_USER_AGENT)
        }
        return builder.build()
    }

    private fun decodeMediaItems(payload: String): List<BiliPaiJsMediaItem> =
        json.decodeFromString(ListSerializer(BiliPaiJsMediaItem.serializer()), payload)

    private fun decodeDanmuComments(payload: String): List<BiliPaiJsDanmuComment> =
        json.decodeFromString(ListSerializer(BiliPaiJsDanmuComment.serializer()), payload)

    @Serializable
    private data class HttpResponse(
        val code: Int,
        val body: String,
        val headers: Map<String, String>,
    )

    private companion object {
        const val DETAIL_CACHE_MODULE_ID = "__detail__"
        const val DANMAKU_CACHE_MODULE_ID = "__danmaku__"
        const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 BiliPai/QuickJS"

        val isolatedHttpClient: OkHttpClient by lazy {
            BpxNetworkGuard.restrict(OkHttpClient.Builder())
                .cookieJar(CookieJar.NO_COOKIES)
                .protocols(NetworkModule.resolveSharedNetworkProtocols())
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .build()
                .also { NetworkModule.registerIdleConnectionPool(it.connectionPool) }
        }
    }
}

private fun String.safeStorageName(): String =
    replace(Regex("[^A-Za-z0-9_.-]"), "_").take(96).also { require(it != "." && it != "..") }

internal fun buildBiliPaiJsPreviewExpression(): String {
    return """
        const plugin = window.BiliPaiPlugin || globalThis.BiliPaiPlugin;
        if (!plugin) {
          throw new Error('未找到 BiliPaiPlugin，请使用 BiliPai 原生 JS 插件格式');
        }
        return plugin;
    """.trimIndent()
}

internal fun buildBiliPaiJsModuleExpression(
    functionName: String,
    paramsJson: String,
): String {
    return """
        const plugin = window.BiliPaiPlugin || globalThis.BiliPaiPlugin || {};
        const functionName = ${Json.encodeToString(functionName)};
        const fn = plugin[functionName] || window[functionName] || globalThis[functionName];
        if (typeof fn !== 'function') {
          throw new Error('未找到模块函数: ' + functionName);
        }
        return fn(${paramsJson.ifBlank { "{}" }});
    """.trimIndent()
}

internal fun buildBiliPaiJsQuickJsHarness(
    pluginScript: String,
    expression: String,
): String {
    return """
        await (async function() {
          globalThis.window = globalThis;
          function __wrapDomNode(raw) {
            if (!raw) return null;
            return {
              tagName: raw.tagName || '',
              text: raw.text || '',
              html: raw.html || '',
              attr: function(name) {
                const k = String(name || '');
                return (raw.attrs && Object.prototype.hasOwnProperty.call(raw.attrs, k)) ? raw.attrs[k] : null;
              },
              select: function(selector) {
                const list = JSON.parse(__LegacyHost.domSelectFrag(raw.html || '', String(selector || '')));
                return Array.isArray(list) ? list.map(__wrapDomNode) : [];
              },
              selectOne: function(selector) {
                const one = JSON.parse(__LegacyHost.domSelectOneFrag(raw.html || '', String(selector || '')));
                return __wrapDomNode(one);
              }
            };
          }
          globalThis.BiliPai = {
            http: {
              get: function(url, headers) {
                return JSON.parse(__LegacyHost.httpGet(String(url), JSON.stringify(headers || {})));
              },
              post: function(url, body, headers) {
                return JSON.parse(__LegacyHost.httpPost(String(url), String(body == null ? '' : body), JSON.stringify(headers || {})));
              }
            },
            dom: {
              parse: function(html) {
                const meta = JSON.parse(__LegacyHost.domParse(String(html == null ? '' : html)));
                const docId = meta.docId;
                const docWrapper = {
                  title: meta.title || '',
                  text: meta.text || '',
                  html: String(html == null ? '' : html),
                  select: function(selector) {
                    const list = JSON.parse(__LegacyHost.domSelect(docId, String(selector || '')));
                    return Array.isArray(list) ? list.map(__wrapDomNode) : [];
                  },
                  selectOne: function(selector) {
                    const one = JSON.parse(__LegacyHost.domSelectOne(docId, String(selector || '')));
                    return __wrapDomNode(one);
                  }
                };
                docWrapper.body = docWrapper.selectOne('body') || docWrapper;
                return docWrapper;
              }
            },
            storage: {
              get: function(key) { return __LegacyHost.storageGet(String(key || '')); },
              set: function(key, value) { __LegacyHost.storageSet(String(key || ''), String(value == null ? '' : value)); },
              remove: function(key) { __LegacyHost.storageRemove(String(key || '')); }
            },
            log: function(message) { __LegacyHost.log(String(message == null ? '' : message)); }
          };
          globalThis.window.BiliPai = globalThis.BiliPai;
          $pluginScript
          const __value = (function() {
            $expression
          })();
          const __resolved = await Promise.resolve(__value);
          return JSON.stringify(__resolved == null ? null : __resolved);
        })();
    """.trimIndent()
}
