@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.android.purebilibili.core.player

import android.content.Context
import android.net.ConnectivityManager
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cronet.CronetDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.android.purebilibili.core.network.CoreDataLog
import com.android.purebilibili.core.network.CoreNetworkRuntime
import com.android.purebilibili.core.network.FORCE_COOKIE_HEADER
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.policy.shouldEnableTrustAllCertificates
import com.android.purebilibili.core.store.NetworkProxyStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.chromium.net.CronetEngine
import org.chromium.net.CronetProvider
import org.chromium.net.UrlRequest
import java.util.concurrent.Executor

object PlaybackHttpDataSourceFactory {
    private const val TAG = "PlaybackHttpDataSource"
    private val callbackExecutor = Executor { it.run() }
    private val engine by lazy {
        NetworkModule.appContext?.let(::createBundledEngine)
    }

    private val mutableHttp3Observed = MutableStateFlow(false)
    val http3Observed = mutableHttp3Observed.asStateFlow()

    fun create(headers: Map<String, String>): DataSource.Factory {
        val okHttpFactory = OkHttpDataSource.Factory(NetworkModule.playbackOkHttpClient)
            .setDefaultRequestProperties(headers)
        if (headers.keys.any(::isPlaybackCredentialHeader) ||
            shouldEnableTrustAllCertificates(CoreNetworkRuntime.config.debug)
        ) {
            return okHttpFactory
        }

        val cronetHeaders by lazy { HttpDataSource.RequestProperties().apply { set(headers) } }
        return DataSource.Factory {
            PlaybackTransportDataSource { request ->
                // 在 Media3 的加载线程判定当前代理并按需初始化网络引擎。
                val context = NetworkModule.appContext
                val useCronet = context != null &&
                    canUsePlaybackHttp3(
                        scheme = request.uri.scheme,
                        host = request.uri.host,
                        method = request.httpMethod,
                        headerNames = request.httpRequestHeaders.keys,
                    ) &&
                    request.uri.userInfo == null &&
                    !NetworkProxyStore.getSync().enabled &&
                    context.getSystemService(ConnectivityManager::class.java)?.defaultProxy == null
                val cronet = if (useCronet) engine else null
                if (cronet == null) okHttpFactory.createDataSource()
                else Http3ReportingDataSource(cronet, cronetHeaders)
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
    }

    private fun createBundledEngine(context: Context): CronetEngine? {
        try {
            val provider = CronetProvider.getAllProviders(context).firstOrNull {
                it.name == CronetProvider.PROVIDER_NAME_APP_PACKAGED && it.isEnabled
            } ?: return null
            return provider.createBuilder()
                .enableHttp2(true)
                .enableQuic(true)
                .enableHttpCache(CronetEngine.Builder.HTTP_CACHE_DISABLED, 0L)
                .build()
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
        cdnHost == "bilivideo.cn" || cdnHost.endsWith(".bilivideo.cn")) &&
        headerNames.none(::isPlaybackCredentialHeader)
}

private fun isPlaybackCredentialHeader(name: String): Boolean =
    name.equals("Cookie", ignoreCase = true) ||
        name.equals(FORCE_COOKIE_HEADER, ignoreCase = true) ||
        name.equals("Authorization", ignoreCase = true) ||
        name.equals("Proxy-Authorization", ignoreCase = true)

private class PlaybackTransportDataSource(
    private val createUpstream: (DataSpec) -> DataSource,
) : DataSource {
    private val listeners = LinkedHashSet<TransferListener>()
    private var upstream: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        if (listeners.add(transferListener)) upstream?.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val source = createUpstream(dataSpec)
        listeners.forEach(source::addTransferListener)
        upstream = source
        return source.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        checkNotNull(upstream).read(buffer, offset, length)

    override fun getUri() = upstream?.uri

    override fun getResponseHeaders() = upstream?.responseHeaders.orEmpty()

    override fun close() {
        val source = upstream
        upstream = null
        source?.close()
    }
}
