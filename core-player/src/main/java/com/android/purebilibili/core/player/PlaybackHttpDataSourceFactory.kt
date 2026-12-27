@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.core.player

import android.content.Context
import android.net.ConnectivityManager
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cronet.CronetDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.android.purebilibili.core.network.currentNetworkDnsGeneration
import com.android.purebilibili.core.network.CoreDataLog
import com.android.purebilibili.core.network.CoreNetworkRuntime
import com.android.purebilibili.core.network.FORCE_COOKIE_HEADER
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.PlaybackTransportFailure
import com.android.purebilibili.core.network.PlaybackTransportInfo
import com.android.purebilibili.core.network.PlaybackTransportRecovery
import com.android.purebilibili.core.network.PlaybackTransportRecoveryDiagnostics
import com.android.purebilibili.core.network.PlaybackTransportRecoveryFailure
import com.android.purebilibili.core.network.PlaybackTransportTrace
import com.android.purebilibili.core.network.cdn.CdnNodeCatalog
import com.android.purebilibili.core.network.policy.shouldEnableTrustAllCertificates
import com.android.purebilibili.core.network.policy.shouldUsePlaybackProxy
import com.android.purebilibili.core.store.AppDohStore
import com.android.purebilibili.core.store.NetworkProxyStore
import com.android.purebilibili.data.repository.videoPlaybackAccountScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.chromium.net.CronetEngine
import org.chromium.net.CronetProvider
import org.chromium.net.NetworkException
import org.chromium.net.UrlRequest
import okhttp3.Call
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.Executor
import javax.net.ssl.SSLException

private val cronetHistory = CronetRouteHistory(android.os.SystemClock::elapsedRealtime)

object PlaybackHttpDataSourceFactory {
    private const val TAG = "PlaybackHttpDataSource"
    private val callbackExecutor = Executor { it.run() }
    private val engine by lazy {
        NetworkModule.appContext?.let(::createBundledEngine)
    }

    private val mutableHttp3Observed = MutableStateFlow(false)
    val http3Observed = mutableHttp3Observed.asStateFlow()

    fun create(headers: Map<String, String>): DataSource.Factory {
        val useOnlyOkHttp = headers.keys.any(::isPlaybackCredentialHeader) ||
            shouldEnableTrustAllCertificates(CoreNetworkRuntime.config.debug)
        val cronetHeaders by lazy { HttpDataSource.RequestProperties().apply { set(headers) } }
        fun createOkHttpTransport(host: String?): PlaybackTransport {
            val proxySettings = NetworkProxyStore.getSync()
            val proxyLabel = if (shouldUsePlaybackProxy(proxySettings, host)) "APP_PROXY" else "DIRECT"
            val trace = PlaybackTransportTrace(proxy = proxyLabel)
            val client = NetworkModule.playbackOkHttpClient
            val factory = OkHttpDataSource.Factory(Call.Factory { request ->
                client.newCall(request.newBuilder().tag(PlaybackTransportTrace::class.java, trace).build())
            }).setDefaultRequestProperties(headers)
            return PlaybackTransport(factory.createDataSource(), details = { trace.snapshot })
        }
        return DataSource.Factory {
            PlaybackTransportDataSource { request ->
                // 在 Media3 的加载线程判定当前代理并按需初始化网络引擎。
                val context = NetworkModule.appContext
                val host = request.uri.host
                val useCronet = !useOnlyOkHttp && context != null &&
                    canUsePlaybackHttp3(
                        scheme = request.uri.scheme,
                        host = host,
                        method = request.httpMethod,
                        headerNames = request.httpRequestHeaders.keys,
                    ) &&
                    request.uri.userInfo == null &&
                    !AppDohStore.getSync().isActive &&
                    !shouldUsePlaybackProxy(NetworkProxyStore.getSync(), host)
                val route = if (useCronet && host != null) {
                    CronetRoute(currentNetworkDnsGeneration(), videoPlaybackAccountScope(), host.lowercase())
                } else null
                val cronet = if (route != null && !cronetHistory.isCooling(route) &&
                    context?.getSystemService(ConnectivityManager::class.java)?.defaultProxy == null
                ) engine else null
                if (cronet == null || route == null) {
                    createOkHttpTransport(host)
                } else {
                    val source = Http3ReportingDataSource(cronet, cronetHeaders)
                    PlaybackTransport(source, source::transportInfo, route) { createOkHttpTransport(host) }
                }
            }
        }
    }

    private class Http3ReportingDataSource(
        engine: CronetEngine,
        headers: HttpDataSource.RequestProperties,
    ) : CronetDataSource(
        engine,
        callbackExecutor,
        UrlRequest.Builder.REQUEST_PRIORITY_MEDIUM,
        15_000,
        20_000,
        true, // Reset the connection timeout on a redirect.
        false,
        null,
        headers,
        null,
        false,
        32 * 1024, // Media3's default read buffer.
    ) {
        override fun open(dataSpec: DataSpec): Long {
            val length = super.open(dataSpec)
            if (!mutableHttp3Observed.value && responseCode in 200..299 &&
                isNegotiatedHttp3(getCurrentUrlResponseInfo()?.negotiatedProtocol)
            ) {
                mutableHttp3Observed.value = true
            }
            return length
        }

        fun transportInfo(): PlaybackTransportInfo {
            val response = getCurrentUrlResponseInfo()
            return PlaybackTransportInfo(
                engine = "Cronet",
                protocol = response?.negotiatedProtocol,
                host = response?.url?.let { android.net.Uri.parse(it).host },
                status = response?.httpStatusCode,
            )
        }
    }

    private fun createBundledEngine(context: Context): CronetEngine? {
        try {
            val provider = CronetProvider.getAllProviders(context).firstOrNull {
                it.name == CronetProvider.PROVIDER_NAME_APP_PACKAGED && it.isEnabled
            } ?: return null
            val builder = provider.createBuilder()
                .enableHttp2(true)
                .enableQuic(true)
            val quicStorageDir = File(context.cacheDir, "cronet_quic_storage")
            val hasStorage = quicStorageDir.exists() || quicStorageDir.mkdirs()
            if (hasStorage) {
                // 仅持久化 QUIC ServerInfo / Alt-Svc / 0-RTT token，不缓存 HTTP 媒体响应体，避免与 SimpleCache 重复占盘。
                builder
                    .setStoragePath(quicStorageDir.absolutePath)
                    .enableHttpCache(CronetEngine.Builder.HTTP_CACHE_DISK_NO_HTTP, 2L * 1024L * 1024L)
            } else {
                builder.enableHttpCache(CronetEngine.Builder.HTTP_CACHE_DISABLED, 0L)
            }
            CdnNodeCatalog.http3HintHosts.forEach { host ->
                builder.addQuicHint(host, 443, 443)
            }
            return builder.build()
        } catch (error: IllegalStateException) {
            CoreDataLog.w(TAG, "Bundled playback transport unavailable", error)
        } catch (error: UnsatisfiedLinkError) {
            CoreDataLog.w(TAG, "Bundled playback transport native library unavailable", error)
        }
        return null
    }
}

internal fun isNegotiatedHttp3(protocol: String?): Boolean =
    protocol == "h3" || protocol?.startsWith("h3-") == true

internal fun canUsePlaybackHttp3(
    scheme: String?,
    host: String?,
    method: Int,
    headerNames: Set<String>,
): Boolean {
    if (!"https".equals(scheme, ignoreCase = true) || method != DataSpec.HTTP_METHOD_GET) return false
    val cdnHost = host?.lowercase() ?: return false
    return (cdnHost == "bilivideo.com" || cdnHost.endsWith(".bilivideo.com") ||
        cdnHost == "bilivideo.cn" || cdnHost.endsWith(".bilivideo.cn") ||
        cdnHost == "bilivideo.net" || cdnHost.endsWith(".bilivideo.net") ||
        cdnHost == "akamaized.net" || cdnHost.endsWith(".akamaized.net")) &&
        headerNames.none(::isPlaybackCredentialHeader)
}

private fun isPlaybackCredentialHeader(name: String): Boolean =
    name.equals("Cookie", ignoreCase = true) ||
        name.equals(FORCE_COOKIE_HEADER, ignoreCase = true) ||
        name.equals("Authorization", ignoreCase = true) ||
        name.equals("Proxy-Authorization", ignoreCase = true)

internal fun cronetOpenFallbackReason(failure: IOException): String? {
    val causes = generateSequence<Throwable>(failure) { it.cause }.toList()
    if (causes.any {
            it is HttpDataSource.InvalidResponseCodeException ||
                (it is InterruptedIOException && it !is SocketTimeoutException) ||
                it is InterruptedException || it is java.util.concurrent.CancellationException
        }
    ) return null
    return when {
        causes.any { it is UnknownHostException } -> "DNS"
        causes.any { it is SSLException } -> "TLS"
        causes.any { it is SocketTimeoutException } -> "timeout"
        causes.any { it is ConnectException || it is NoRouteToHostException || it is NetworkException } -> "connect"
        else -> null
    }
}

/**
 * Cronet/OkHttp 读到响应体提前结束时只返回 END_OF_INPUT；CacheDataSource 会把这个位置当成文件总长
 * 永久写进缓存，之后同一轨（缓存键不含 host）在任何线路上都读不过这里。
 */
internal fun playbackEndOfInput(bytesRemaining: Long): Int {
    if (bytesRemaining > 0) throw IOException("Playback response ended $bytesRemaining bytes early")
    return C.RESULT_END_OF_INPUT
}

private class PlaybackTransport(
    val source: DataSource,
    val details: () -> PlaybackTransportInfo,
    val cronetRoute: CronetRoute? = null,
    val fallback: (() -> PlaybackTransport)? = null,
)

private class PlaybackTransportDataSource(
    private val createUpstream: (DataSpec) -> PlaybackTransport,
) : DataSource {
    private val listeners = LinkedHashSet<TransferListener>()
    private var upstream: PlaybackTransport? = null
    private var bytesRemaining = C.LENGTH_UNSET.toLong()

    override fun addTransferListener(transferListener: TransferListener) {
        if (listeners.add(transferListener)) upstream?.source?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val transport = createUpstream(dataSpec)
        val route = transport.cronetRoute ?: return openTransport(transport, dataSpec)
        val account = route.accountScope
        try {
            return openTransport(transport, dataSpec).also { cronetHistory.cronetOpened(route) }
        } catch (failure: IOException) {
            val fallbackFactory = transport.fallback ?: throw failure
            val reason = cronetOpenFallbackReason(failure) ?: throw failure
            if (account != videoPlaybackAccountScope() ||
                Thread.currentThread().isInterrupted || transport.details().status != null
            ) throw failure
            try {
                close()
            } catch (closeFailure: IOException) {
                failure.addSuppressed(closeFailure)
                throw failure
            }
            if (Thread.currentThread().isInterrupted || account != videoPlaybackAccountScope()) throw failure
            val fallback = fallbackFactory()
            fun record(result: PlaybackTransportRecovery) {
                if (account != videoPlaybackAccountScope() || Thread.currentThread().isInterrupted) return
                if (result.succeeded && route.networkGeneration == currentNetworkDnsGeneration()) {
                    cronetHistory.recoveredByOkHttp(route)
                }
                PlaybackTransportRecoveryDiagnostics.record(
                    dataSpec.uri.toString(), account, result,
                )
            }
            return try {
                openTransport(fallback, dataSpec).also {
                    record(PlaybackTransportRecovery(reason, succeeded = true, transport = fallback.details()))
                }
            } catch (fallbackFailure: IOException) {
                val result = PlaybackTransportRecovery(reason, succeeded = false, transport = fallback.details())
                fallbackFailure.addSuppressed(failure)
                fallbackFailure.addSuppressed(PlaybackTransportRecoveryFailure(result))
                if (fallbackFailure !is InterruptedIOException || fallbackFailure is SocketTimeoutException) {
                    record(result)
                }
                throw fallbackFailure
            }
        }
    }

    private fun openTransport(transport: PlaybackTransport, dataSpec: DataSpec): Long {
        listeners.forEach(transport.source::addTransferListener)
        upstream = transport
        return withTransportDetails(transport) { transport.source.open(dataSpec) }.also { bytesRemaining = it }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val transport = checkNotNull(upstream)
        return withTransportDetails(transport) {
            val read = transport.source.read(buffer, offset, length)
            when {
                read == C.RESULT_END_OF_INPUT -> playbackEndOfInput(bytesRemaining)
                bytesRemaining != C.LENGTH_UNSET.toLong() -> read.also { bytesRemaining -= it }
                else -> read
            }
        }
    }

    private inline fun <T> withTransportDetails(transport: PlaybackTransport, read: () -> T): T = try {
        read()
    } catch (failure: IOException) {
        failure.addSuppressed(PlaybackTransportFailure(transport.details()))
        throw failure
    }

    override fun getUri() = upstream?.source?.uri

    override fun getResponseHeaders() = upstream?.source?.responseHeaders.orEmpty()

    override fun close() {
        val source = upstream
        upstream = null
        bytesRemaining = C.LENGTH_UNSET.toLong()
        source?.source?.close()
    }
}
