package com.android.purebilibili.core.network

import android.os.SystemClock
import com.android.purebilibili.core.network.policy.AppDohProvider
import com.android.purebilibili.core.network.policy.AppDohSettings
import com.android.purebilibili.core.network.policy.DNS_RECORD_TYPE_A
import com.android.purebilibili.core.network.policy.DNS_RECORD_TYPE_AAAA
import com.android.purebilibili.core.network.policy.decodeDnsWireResponse
import com.android.purebilibili.core.network.policy.encodeDnsWireQuery
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.net.URI
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

private val DNS_MESSAGE_MEDIA_TYPE = "application/dns-message".toMediaType()
private const val DOH_QUERY_TIMEOUT_MS = 2_500L
private const val DOH_AAAA_GRACE_MS = 200L
private const val DOH_FAILURE_BREAKER_THRESHOLD = 3
private const val DOH_FAILURE_COOLDOWN_MS = 30_000L

/**
 * 轻量 RFC 8484 二进制 DoH 解析器：
 * - 独立连接池 + 直连 `Proxy.NO_PROXY` + 预设服务商引导 IP，防止 DNS 递归与污染；
 * - 并行发 A / AAAA 共享单一 2.5s 总截止时间，A 返回后最多额外等待 200ms 合并 IPv6，超时立刻取消在途连接；
 * - 连续失败 3 次触发 30s 短路退回系统 DNS（切网或修改设置立即重置），避免 DoH 不可达时拖慢全部请求。
 */
internal object AppDohResolver {
    private data class InFlightQuery(
        val call: Call?,
        val future: CompletableFuture<List<InetAddress>>,
    )

    private val consecutiveFailures = AtomicInteger(0)
    private val circuitOpenUntilMs = AtomicLong(0L)

    private val bootstrapMap: Map<String, List<InetAddress>> by lazy {
        AppDohProvider.entries
            .filter { it.endpointUrl.isNotEmpty() && it.bootstrapIps.isNotEmpty() }
            .mapNotNull { provider ->
                val host = runCatching { URI(provider.endpointUrl).host?.lowercase() }.getOrNull()
                    ?: return@mapNotNull null
                val addrs = provider.bootstrapIps.mapNotNull { ip ->
                    runCatching { InetAddress.getByName(ip) }.getOrNull()
                }
                if (addrs.isEmpty()) null else host to addrs
            }
            .toMap()
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .proxy(Proxy.NO_PROXY)
            .dns(
                Dns { host ->
                    bootstrapMap[host.trim().lowercase()]?.takeIf { it.isNotEmpty() }
                        ?: Dns.SYSTEM.lookup(host)
                }
            )
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectionPool(ConnectionPool(4, 3, TimeUnit.MINUTES))
            .connectTimeout(DOH_QUERY_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(DOH_QUERY_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .callTimeout(3_000L, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
            .also { NetworkModule.registerIdleConnectionPool(it.connectionPool) }
    }

    fun resetCircuitBreaker() {
        consecutiveFailures.set(0)
        circuitOpenUntilMs.set(0L)
    }

    fun resolve(hostname: String, settings: AppDohSettings): List<InetAddress>? {
        val endpoint = settings.activeEndpointUrl ?: return null
        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs < circuitOpenUntilMs.get()) return null

        val deadlineNs = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(DOH_QUERY_TIMEOUT_MS)
        val aQuery = queryRecord(endpoint, hostname, DNS_RECORD_TYPE_A)
        val aaaaQuery = queryRecord(endpoint, hostname, DNS_RECORD_TYPE_AAAA)

        return try {
            val ipv4 = awaitWithRemainingMs(aQuery.future, remainingMs(deadlineNs))
            val aaaaWaitMs = if (ipv4.isNotEmpty()) {
                minOf(DOH_AAAA_GRACE_MS, remainingMs(deadlineNs))
            } else {
                remainingMs(deadlineNs)
            }
            val ipv6 = awaitWithRemainingMs(aaaaQuery.future, aaaaWaitMs)
            val merged = (ipv4 + ipv6).distinctBy { it.address.contentHashCode() to it.hostAddress }
            if (merged.isNotEmpty()) {
                resetCircuitBreaker()
                merged
            } else {
                recordDohFailure()
                null
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } finally {
            if (!aQuery.future.isDone) aQuery.call?.cancel()
            if (!aaaaQuery.future.isDone) aaaaQuery.call?.cancel()
        }
    }

    private fun remainingMs(deadlineNs: Long): Long =
        TimeUnit.NANOSECONDS.toMillis(deadlineNs - System.nanoTime()).coerceAtLeast(0L)

    private fun awaitWithRemainingMs(
        future: CompletableFuture<List<InetAddress>>,
        timeoutMs: Long,
    ): List<InetAddress> {
        if (future.isDone) {
            return runCatching { future.getNow(emptyList()) }.getOrDefault(emptyList())
        }
        if (timeoutMs <= 0L) return emptyList()
        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (interrupted: InterruptedException) {
            throw interrupted
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun recordDohFailure() {
        if (consecutiveFailures.incrementAndGet() >= DOH_FAILURE_BREAKER_THRESHOLD) {
            circuitOpenUntilMs.set(SystemClock.elapsedRealtime() + DOH_FAILURE_COOLDOWN_MS)
            consecutiveFailures.set(0)
        }
    }

    private fun queryRecord(endpoint: String, hostname: String, recordType: Int): InFlightQuery {
        val future = CompletableFuture<List<InetAddress>>()
        val wireQuery = try {
            encodeDnsWireQuery(hostname, recordType)
        } catch (_: IllegalArgumentException) {
            future.complete(emptyList())
            return InFlightQuery(call = null, future = future)
        }
        val request = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/dns-message")
            .post(wireQuery.toRequestBody(DNS_MESSAGE_MEDIA_TYPE))
            .build()
        val call = client.newCall(request)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                future.complete(emptyList())
            }

            override fun onResponse(call: Call, response: Response) {
                val resolved = response.use { res ->
                    if (!res.isSuccessful) return@use emptyList()
                    val bodyBytes = res.body?.bytes() ?: return@use emptyList()
                    val decoded = decodeDnsWireResponse(bodyBytes) ?: return@use emptyList()
                    decoded.addresses.mapNotNull { raw ->
                        runCatching { InetAddress.getByAddress(hostname, raw) }.getOrNull()
                    }
                }
                future.complete(resolved)
            }
        })
        return InFlightQuery(call = call, future = future)
    }
}
