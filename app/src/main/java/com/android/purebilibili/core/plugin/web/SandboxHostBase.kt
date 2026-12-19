package com.android.purebilibili.core.plugin.web

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.plugin.bpx.BpxLogLevel
import com.android.purebilibili.core.plugin.bpx.BpxNetworkGuard
import com.android.purebilibili.core.plugin.bpx.BpxRuntimeLogStore
import com.dokar.quickjs.binding.ObjectBindingScope
import com.android.purebilibili.core.plugin.bpx.BpxHtmlSession
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.CookieJar
import okhttp3.Headers
import okhttp3.OkHttpClient
import okio.Buffer
import okio.BufferedSource

/**
 * Shared network, HTML bridge, and logging base for both BPX v2 (`BpxQuickJsEngine`)
 * and legacy `.bilipai.js` (`BiliPaiJsRuntime`).
 */
internal object SandboxHostBase {
    const val NETWORK_ERROR_PREFIX = "网络请求失败: "

    val sharedHttpClient: OkHttpClient by lazy {
        BpxNetworkGuard.restrict(OkHttpClient.Builder())
            .cookieJar(CookieJar.NO_COOKIES)
            .protocols(NetworkModule.resolveSharedNetworkProtocols())
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
            .also { NetworkModule.registerIdleConnectionPool(it.connectionPool) }
    }

    fun parseHeadersMap(json: Json, rawJson: String?): Map<String, String> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        val obj = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull() ?: return emptyMap()
        val result = LinkedHashMap<String, String>()
        obj.forEach { (k, v) ->
            (v as? JsonPrimitive)?.content?.takeIf { k.isNotBlank() }?.let { result[k] = it }
        }
        return result
    }

    fun buildHeaders(raw: Map<String, String>, defaultUserAgent: String): Headers {
        val builder = Headers.Builder()
        raw.forEach { (k, v) ->
            if (k.isNotBlank() && !k.equals("Cookie", ignoreCase = true)) {
                builder.add(k, v)
            }
        }
        if (builder["User-Agent"] == null) {
            builder.add("User-Agent", defaultUserAgent)
        }
        return builder.build()
    }

    fun readBoundedUtf8(source: BufferedSource, maxBytes: Int, overflowMessage: String = "响应内容超过限制"): String {
        var total = 0L
        val buffer = Buffer()
        while (total < maxBytes) {
            val read = source.read(buffer, minOf(8192L, maxBytes - total))
            if (read == -1L) break
            total += read
        }
        require(source.exhausted()) { overflowMessage }
        return buffer.readUtf8()
    }

    fun wrapNetworkFailure(err: IOException): IOException =
        IOException("$NETWORK_ERROR_PREFIX${err.message ?: err.javaClass.simpleName}", err)

    fun parseLogLevel(raw: String): BpxLogLevel = when (raw.uppercase().trim()) {
        "DEBUG" -> BpxLogLevel.DEBUG
        "WARN", "WARNING" -> BpxLogLevel.WARN
        "ERROR", "ERR" -> BpxLogLevel.ERROR
        else -> BpxLogLevel.INFO
    }

    fun appendLog(ownerId: String, slot: String, level: BpxLogLevel, message: String) {
        if (!slot.startsWith("lifecycle.")) {
            BpxRuntimeLogStore.append(ownerId, slot, level, message)
        }
    }

    fun ObjectBindingScope.bindHtmlFunctions(
        htmlSession: BpxHtmlSession,
        prefix: String,
        fragmentSuffix: String,
        defaultLimit: Int,
    ) {
        function("${prefix}Parse") { args ->
            val html = args.getOrNull(0)?.toString().orEmpty()
            val baseUri = args.getOrNull(1)?.toString().orEmpty()
            htmlSession.parse(html, baseUri)
        }
        function("${prefix}Select") { args ->
            val docId = requireDocId(args.getOrNull(0))
            val selector = args.getOrNull(1)?.toString().orEmpty()
            val limit = (args.getOrNull(2) as? Number)?.toInt() ?: defaultLimit
            htmlSession.select(docId, selector, limit)
        }
        function("${prefix}SelectOne") { args ->
            val docId = requireDocId(args.getOrNull(0))
            val selector = args.getOrNull(1)?.toString().orEmpty()
            htmlSession.selectOne(docId, selector)
        }
        function("${prefix}Select${fragmentSuffix}") { args ->
            val fragment = args.getOrNull(0)?.toString().orEmpty()
            val selector = args.getOrNull(1)?.toString().orEmpty()
            val limit = (args.getOrNull(2) as? Number)?.toInt() ?: defaultLimit
            htmlSession.selectFragment(fragment, selector, limit)
        }
        function("${prefix}SelectOne${fragmentSuffix}") { args ->
            val fragment = args.getOrNull(0)?.toString().orEmpty()
            val selector = args.getOrNull(1)?.toString().orEmpty()
            htmlSession.selectOneFragment(fragment, selector)
        }
    }

    private fun requireDocId(raw: Any?): Int =
        (raw as? Number)?.toInt()
            ?: raw?.toString()?.toIntOrNull()
            ?: throw IllegalArgumentException("无效的 HTML docId")
}
