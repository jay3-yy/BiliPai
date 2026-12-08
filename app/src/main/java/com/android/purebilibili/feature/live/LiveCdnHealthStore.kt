package com.android.purebilibili.feature.live

import android.content.Context
import android.os.SystemClock
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.feature.plugin.CdnHostSpeedMemory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

internal const val LIVE_CDN_MEMORY_TTL_MS = 12L * 60L * 60L * 1000L
private const val LIVE_CDN_MAX_BUCKETS = 4
private const val LIVE_CDN_MAX_HOSTS_PER_BUCKET = 24
private const val LIVE_CDN_FLUSH_INTERVAL_MS = 45_000L

@Serializable
internal data class LiveHostMemoryRecord(
    val ewmaLatencyMs: Long,
    val updatedAtMs: Long,
)

@Serializable
internal data class LiveNetworkHealthBucket(
    val updatedAtMs: Long = 0L,
    val hosts: Map<String, LiveHostMemoryRecord> = emptyMap(),
)

@Serializable
internal data class LiveCdnMemorySnapshot(
    val buckets: Map<String, LiveNetworkHealthBucket> = emptyMap(),
)

internal data class LiveHostHealthEntry(
    val ewmaLatencyMs: Long = 0L,
    val failureStreak: Int = 0,
    val cooldownUntilMs: Long = 0L,
    val updatedAtMs: Long = 0L,
)

internal data class LiveHostProbeResult(
    val host: String,
    val reachable: Boolean,
    val latencyMs: Long? = null,
    val statusCode: Int? = null,
)

internal fun extractLiveHost(url: String): String =
    runCatching { URI(url).host?.trim()?.lowercase().orEmpty() }.getOrDefault("")

/** 连续故障退避冷却：45s -> 120s -> 300s 封顶，避免坏节点反复拖慢切换。 */
internal fun computeLiveHostCooldownMs(failureStreak: Int): Long = when {
    failureStreak <= 0 -> 0L
    failureStreak == 1 -> 45_000L
    failureStreak == 2 -> 120_000L
    else -> 300_000L
}

internal fun updateLiveEwmaLatencyMs(previousMs: Long, sampleMs: Long): Long {
    val clamped = sampleMs.coerceIn(1L, 15_000L)
    if (previousMs <= 0L) return clamped
    return ((previousMs * 65L) + (clamped * 35L)) / 100L
}

/**
 * 结合用户自定义主节点、故障冷却、实时测速与匿名历史首帧延迟对直播 CDN 候选排序。
 */
internal fun rankLiveUrlsByHealth(
    urls: List<String>,
    preferredHost: String?,
    healthByHost: Map<String, LiveHostHealthEntry>,
    probeByHost: Map<String, LiveHostProbeResult> = emptyMap(),
    nowMs: Long = System.currentTimeMillis(),
): List<String> {
    if (urls.size <= 1) return urls
    val normalizedPreferred = preferredHost?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    val indexed = urls.mapIndexed { index, url ->
        val host = extractLiveHost(url)
        val health = healthByHost[host]
        val probe = probeByHost[host]
        val cooling = health != null && health.cooldownUntilMs > nowMs
        val probeFailed = probe != null && !probe.reachable
        val rememberedLatency = health?.takeIf {
            it.ewmaLatencyMs > 0L && (nowMs - it.updatedAtMs) in 0L..LIVE_CDN_MEMORY_TTL_MS
        }?.ewmaLatencyMs
        val effectiveLatency = probe?.takeIf { it.reachable }?.latencyMs ?: rememberedLatency
        val isPreferred = normalizedPreferred != null && host == normalizedPreferred
        LiveRankedUrl(
            url = url,
            index = index,
            cooling = cooling,
            cooldownUntilMs = health?.cooldownUntilMs ?: 0L,
            probeFailed = probeFailed,
            isPreferred = isPreferred,
            effectiveLatencyMs = effectiveLatency ?: Long.MAX_VALUE,
        )
    }
    return indexed.sortedWith(
        compareBy<LiveRankedUrl> { it.cooling }
            .thenBy { it.probeFailed }
            .thenByDescending { it.isPreferred }
            .thenBy { it.effectiveLatencyMs }
            .thenBy { if (it.cooling) it.cooldownUntilMs else 0L }
            .thenBy { it.index }
    ).map { it.url }
}

private data class LiveRankedUrl(
    val url: String,
    val index: Int,
    val cooling: Boolean,
    val cooldownUntilMs: Long,
    val probeFailed: Boolean,
    val isPreferred: Boolean,
    val effectiveLatencyMs: Long,
)

/**
 * 直播 CDN 节点健康度与匿名网络历史记忆：
 * - 按匿名网络指纹持久化各直播域名的历史首帧/探测延迟（不存房间号、签名或 IP）；
 * - 播放异常、意外断流或首帧超时触发节点冷却，自动切源时优先跳过冷却中的节点；
 * - 支持对当前房间候选线路发起并发轻量头探测（收到响应头即取消，零正文流量浪费）。
 */
internal object LiveCdnHealthStore {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()

    @Volatile
    private var loaded = false

    @Volatile
    private var memorySnapshot = LiveCdnMemorySnapshot()

    @Volatile
    private var lastFlushMs = 0L

    private var dirty = false
    private var activeFingerprint: String? = null
    private val runtimeCooldowns = mutableMapOf<String, LiveHostHealthEntry>()

    private val probeClientLock = Any()

    @Volatile
    private var cachedProbeClient: Pair<Long, okhttp3.OkHttpClient>? = null

    private val probeClient: okhttp3.OkHttpClient
        get() {
            val revision = com.android.purebilibili.core.store.NetworkProxyStore.revision()
            cachedProbeClient?.let { (cachedRevision, client) ->
                if (cachedRevision == revision) return client
            }
            return synchronized(probeClientLock) {
                cachedProbeClient?.let { (cachedRevision, client) ->
                    if (cachedRevision == revision) return@synchronized client
                }
                NetworkModule.playbackOkHttpClient.newBuilder()
                    .connectTimeout(2_500L, TimeUnit.MILLISECONDS)
                    .readTimeout(2_500L, TimeUnit.MILLISECONDS)
                    .callTimeout(3_000L, TimeUnit.MILLISECONDS)
                    .retryOnConnectionFailure(false)
                    .build()
                    .also { cachedProbeClient = revision to it }
            }
        }

    fun rankUrls(
        context: Context?,
        urls: List<String>,
        preferredHost: String?,
        probeByHost: Map<String, LiveHostProbeResult> = emptyMap(),
        nowMs: Long = System.currentTimeMillis(),
    ): List<String> {
        if (urls.size <= 1) return urls
        val healthMap = snapshotHealthMap(context, nowMs)
        return rankLiveUrlsByHealth(
            urls = urls,
            preferredHost = preferredHost,
            healthByHost = healthMap,
            probeByHost = probeByHost,
            nowMs = nowMs,
        )
    }

    fun isHostCooling(
        context: Context?,
        urlOrHost: String,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val host = if (urlOrHost.contains("://")) extractLiveHost(urlOrHost) else urlOrHost.trim().lowercase()
        if (host.isEmpty()) return false
        syncFingerprintIfChanged(context)
        return synchronized(lock) {
            (runtimeCooldowns[host]?.cooldownUntilMs ?: 0L) > nowMs
        }
    }

    fun recordSuccess(
        context: Context?,
        url: String,
        latencyMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val host = extractLiveHost(url)
        if (host.isEmpty() || latencyMs <= 0L) return
        if (context != null) ensureLoaded(context)
        val fingerprint = CdnHostSpeedMemory.cachedNetworkFingerprint(context)
        val shouldFlush = synchronized(lock) {
            updateActiveFingerprintLocked(fingerprint)
            val prevRuntime = runtimeCooldowns[host]
            val nextLatency = updateLiveEwmaLatencyMs(prevRuntime?.ewmaLatencyMs ?: 0L, latencyMs)
            runtimeCooldowns[host] = LiveHostHealthEntry(
                ewmaLatencyMs = nextLatency,
                failureStreak = 0,
                cooldownUntilMs = 0L,
                updatedAtMs = nowMs,
            )
            if (fingerprint != null) {
                val buckets = memorySnapshot.buckets.toMutableMap()
                val bucket = buckets[fingerprint] ?: LiveNetworkHealthBucket()
                val prevRecord = bucket.hosts[host]
                val persistedLatency = updateLiveEwmaLatencyMs(prevRecord?.ewmaLatencyMs ?: 0L, latencyMs)
                val updatedHosts = bucket.hosts.toMutableMap().apply {
                    put(host, LiveHostMemoryRecord(ewmaLatencyMs = persistedLatency, updatedAtMs = nowMs))
                }
                val boundedHosts = if (updatedHosts.size > LIVE_CDN_MAX_HOSTS_PER_BUCKET) {
                    updatedHosts.entries
                        .sortedByDescending { it.value.updatedAtMs }
                        .take(LIVE_CDN_MAX_HOSTS_PER_BUCKET)
                        .associate { it.key to it.value }
                } else {
                    updatedHosts
                }
                buckets[fingerprint] = LiveNetworkHealthBucket(updatedAtMs = nowMs, hosts = boundedHosts)
                val boundedBuckets = if (buckets.size > LIVE_CDN_MAX_BUCKETS) {
                    buckets.entries
                        .sortedByDescending { it.value.updatedAtMs }
                        .take(LIVE_CDN_MAX_BUCKETS)
                        .associate { it.key to it.value }
                } else {
                    buckets
                }
                memorySnapshot = LiveCdnMemorySnapshot(buckets = boundedBuckets)
                dirty = true
                nowMs - lastFlushMs >= LIVE_CDN_FLUSH_INTERVAL_MS
            } else {
                false
            }
        }
        if (shouldFlush && context != null) {
            scheduleFlush(context.applicationContext, nowMs)
        }
    }

    fun recordFailure(
        context: Context?,
        url: String,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val host = extractLiveHost(url)
        if (host.isEmpty()) return
        syncFingerprintIfChanged(context)
        synchronized(lock) {
            val prev = runtimeCooldowns[host]
            val nextStreak = (prev?.failureStreak ?: 0) + 1
            val cooldownMs = computeLiveHostCooldownMs(nextStreak)
            runtimeCooldowns[host] = LiveHostHealthEntry(
                ewmaLatencyMs = prev?.ewmaLatencyMs ?: 0L,
                failureStreak = nextStreak,
                cooldownUntilMs = nowMs + cooldownMs,
                updatedAtMs = nowMs,
            )
        }
    }

    /**
     * 对候选直播 URL 并发做轻量响应头探测（收到响应头即刻取消连接，避免消耗直播流正文流量）。
     */
    suspend fun probeCandidateUrls(
        context: Context?,
        urls: List<String>,
        headers: Map<String, String>,
    ): Map<String, LiveHostProbeResult> = withContext(Dispatchers.IO) {
        val uniqueByHost = urls
            .mapNotNull { url ->
                val host = extractLiveHost(url)
                if (host.isEmpty()) null else host to url
            }
            .distinctBy { it.first }
            .take(8)
        if (uniqueByHost.isEmpty()) return@withContext emptyMap()
        if (context != null) {
            CdnHostSpeedMemory.refreshNetworkFingerprintSync(context.applicationContext)
        }

        coroutineScope {
            uniqueByHost.map { (host, url) ->
                async {
                    val result = probeSingleUrl(host, url, headers)
                    if (result.reachable && result.latencyMs != null) {
                        recordSuccess(context, url, result.latencyMs)
                    } else {
                        recordFailure(context, url)
                    }
                    host to result
                }
            }.awaitAll().toMap()
        }
    }

    private suspend fun probeSingleUrl(
        host: String,
        url: String,
        headers: Map<String, String>,
    ): LiveHostProbeResult = suspendCancellableCoroutine { continuation ->
        val requestBuilder = Request.Builder().url(url).get()
        headers.forEach { (k, v) -> requestBuilder.header(k, v) }
        val call = probeClient.newCall(requestBuilder.build())
        val startMs = SystemClock.elapsedRealtime()
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) {
                    continuation.resume(LiveHostProbeResult(host = host, reachable = false))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val result = response.use { res ->
                    val latency = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
                    val code = res.code
                    val ok = code in 200..299 || code == 206
                    // 收到响应头后立刻取消流式正文，零多余下载。
                    call.cancel()
                    LiveHostProbeResult(
                        host = host,
                        reachable = ok,
                        latencyMs = if (ok) latency else null,
                        statusCode = code,
                    )
                }
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }
        })
    }

    fun clear(context: Context? = null) {
        synchronized(lock) {
            memorySnapshot = LiveCdnMemorySnapshot()
            runtimeCooldowns.clear()
            dirty = false
            loaded = true
        }
        context?.let { ctx ->
            runCatching { storageFile(ctx.applicationContext).delete() }
        }
    }

    private fun snapshotHealthMap(context: Context?, nowMs: Long): Map<String, LiveHostHealthEntry> {
        if (context != null) ensureLoaded(context)
        val fingerprint = CdnHostSpeedMemory.cachedNetworkFingerprint(context)
        return synchronized(lock) {
            updateActiveFingerprintLocked(fingerprint)
            val combined = mutableMapOf<String, LiveHostHealthEntry>()
            val bucket = fingerprint?.let { memorySnapshot.buckets[it] }
            bucket?.hosts?.forEach { (host, record) ->
                if ((nowMs - record.updatedAtMs) in 0L..LIVE_CDN_MEMORY_TTL_MS) {
                    combined[host] = LiveHostHealthEntry(
                        ewmaLatencyMs = record.ewmaLatencyMs,
                        updatedAtMs = record.updatedAtMs,
                    )
                }
            }
            runtimeCooldowns.forEach { (host, runtime) ->
                val existing = combined[host]
                combined[host] = LiveHostHealthEntry(
                    ewmaLatencyMs = runtime.ewmaLatencyMs.takeIf { it > 0L } ?: (existing?.ewmaLatencyMs ?: 0L),
                    failureStreak = runtime.failureStreak,
                    cooldownUntilMs = runtime.cooldownUntilMs,
                    updatedAtMs = maxOf(runtime.updatedAtMs, existing?.updatedAtMs ?: 0L),
                )
            }
            combined
        }
    }

    private fun syncFingerprintIfChanged(context: Context?) {
        val fingerprint = CdnHostSpeedMemory.cachedNetworkFingerprint(context)
        synchronized(lock) { updateActiveFingerprintLocked(fingerprint) }
    }

    private fun updateActiveFingerprintLocked(fingerprint: String?) {
        if (fingerprint != null && activeFingerprint != null && fingerprint != activeFingerprint) {
            runtimeCooldowns.clear()
        }
        if (fingerprint != null) activeFingerprint = fingerprint
    }

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        val appContext = context.applicationContext
        synchronized(lock) {
            if (loaded) return
            loaded = true
        }
        AppScope.ioScope.launch {
            val loadedSnapshot = runCatching {
                val file = storageFile(appContext)
                if (!file.exists()) return@runCatching null
                json.decodeFromString<LiveCdnMemorySnapshot>(file.readText())
            }.getOrNull() ?: return@launch
            synchronized(lock) {
                if (memorySnapshot.buckets.isEmpty()) {
                    memorySnapshot = loadedSnapshot
                }
            }
        }
    }

    private fun scheduleFlush(appContext: Context, nowMs: Long) {
        val toWrite = synchronized(lock) {
            if (!dirty) return
            dirty = false
            lastFlushMs = nowMs
            memorySnapshot
        }
        AppScope.ioScope.launch(Dispatchers.IO) {
            runCatching {
                val file = storageFile(appContext)
                file.parentFile?.mkdirs()
                file.writeText(json.encodeToString(toWrite))
            }
        }
    }

    private fun storageFile(context: Context): File =
        File(context.cacheDir, "live_cdn_host_memory.json")
}
