package com.android.purebilibili.feature.plugin

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.android.purebilibili.core.coroutines.AppScope
import com.android.purebilibili.core.network.cdn.CdnUrlClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

internal const val CDN_HOST_SPEED_MEMORY_TTL_MS = 12L * 60L * 60L * 1000L
internal const val CDN_HOST_SPEED_HALF_LIFE_MS = 3L * 60L * 60L * 1000L
private const val CDN_HOST_SPEED_MAX_BUCKETS = 4
private const val CDN_HOST_SPEED_MAX_HOSTS_PER_BUCKET = 16
private const val CDN_HOST_SPEED_FLUSH_INTERVAL_MS = 60_000L
private const val CDN_HOST_SPEED_MIN_BYTES_TO_REMEMBER = 128L * 1024L

@Serializable
internal data class CdnHostSpeedRecord(
    val ewmaBps: Long,
    val firstByteMs: Long? = null,
    val updatedAtMs: Long,
)

@Serializable
internal data class CdnNetworkSpeedBucket(
    val updatedAtMs: Long = 0L,
    val hosts: Map<String, CdnHostSpeedRecord> = emptyMap(),
)

@Serializable
internal data class CdnHostSpeedMemorySnapshot(
    val buckets: Map<String, CdnNetworkSpeedBucket> = emptyMap(),
)

/**
 * 计算按半衰期衰减后的有效吞吐；超过 TTL 视为失效返回 0。
 */
internal fun resolveDecayedHostSpeedBps(
    record: CdnHostSpeedRecord,
    nowMs: Long,
    ttlMs: Long = CDN_HOST_SPEED_MEMORY_TTL_MS,
    halfLifeMs: Long = CDN_HOST_SPEED_HALF_LIFE_MS,
): Long {
    val ageMs = nowMs - record.updatedAtMs
    if (ageMs < 0L || ageMs > ttlMs || record.ewmaBps <= 0L) return 0L
    val periods = (ageMs / halfLifeMs).toInt().coerceIn(0, 16)
    return record.ewmaBps ushr periods
}

internal fun hashAnonymousNetworkFingerprint(
    transportTag: String,
    dnsServers: List<String>,
    privateDnsHost: String?,
): String {
    val canonical = buildString {
        append(transportTag)
        append('|')
        append(dnsServers.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.sorted().joinToString(","))
        append('|')
        append(privateDnsHost?.trim()?.lowercase().orEmpty())
    }
    return MessageDigest.getInstance("SHA-256")
        .digest(canonical.toByteArray(Charsets.UTF_8))
        .take(8)
        .joinToString("") { "%02x".format(it) }
}

/**
 * 进程间轻量节点吞吐记忆：仅存储匿名网络哈希与受信任 CDN 域名速度，不存 SSID、IP 或签名播放 URL。
 */
internal object CdnHostSpeedMemory {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()

    @Volatile
    private var loaded = false

    @Volatile
    private var snapshot = CdnHostSpeedMemorySnapshot()

    @Volatile
    private var lastFlushMs = 0L

    @Volatile
    private var cachedFingerprint: String? = null

    @Volatile
    private var cachedFingerprintAtMs = 0L

    private var dirty = false

    fun recordSample(
        context: Context?,
        host: String,
        speedBps: Long,
        transferredBytes: Long,
        firstByteMs: Long? = null,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        if (context == null || speedBps <= 0L || transferredBytes < CDN_HOST_SPEED_MIN_BYTES_TO_REMEMBER) return
        com.android.purebilibili.core.util.NetworkQualityGuard.reportMeasuredThroughput(
            speedBps = speedBps,
            transferredBytes = transferredBytes,
        )
        val normalizedHost = CdnUrlClassifier.normalizeTrustedMediaHost(host) ?: return
        val fingerprint = resolveCurrentNetworkFingerprint(context) ?: return
        ensureLoaded(context)
        val shouldFlush = synchronized(lock) {
            val currentBuckets = snapshot.buckets.toMutableMap()
            val bucket = currentBuckets[fingerprint] ?: CdnNetworkSpeedBucket()
            val previous = bucket.hosts[normalizedHost]
            val decayedPrev = previous?.let { resolveDecayedHostSpeedBps(it, nowMs) } ?: 0L
            val nextSpeed = updateNodeEwmaBps(decayedPrev, speedBps)
            val updatedHosts = bucket.hosts.toMutableMap().apply {
                put(
                    normalizedHost,
                    CdnHostSpeedRecord(
                        ewmaBps = nextSpeed,
                        firstByteMs = firstByteMs ?: previous?.firstByteMs,
                        updatedAtMs = nowMs,
                    )
                )
            }
            val boundedHosts = if (updatedHosts.size > CDN_HOST_SPEED_MAX_HOSTS_PER_BUCKET) {
                updatedHosts.entries
                    .sortedByDescending { it.value.updatedAtMs }
                    .take(CDN_HOST_SPEED_MAX_HOSTS_PER_BUCKET)
                    .associate { it.key to it.value }
            } else {
                updatedHosts
            }
            currentBuckets[fingerprint] = CdnNetworkSpeedBucket(
                updatedAtMs = nowMs,
                hosts = boundedHosts,
            )
            val boundedBuckets = if (currentBuckets.size > CDN_HOST_SPEED_MAX_BUCKETS) {
                currentBuckets.entries
                    .sortedByDescending { it.value.updatedAtMs }
                    .take(CDN_HOST_SPEED_MAX_BUCKETS)
                    .associate { it.key to it.value }
            } else {
                currentBuckets
            }
            snapshot = CdnHostSpeedMemorySnapshot(buckets = boundedBuckets)
            dirty = true
            nowMs - lastFlushMs >= CDN_HOST_SPEED_FLUSH_INTERVAL_MS
        }
        if (shouldFlush) {
            scheduleFlush(context.applicationContext, nowMs)
        }
    }

    fun recommendedPreference(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
    ): PlaybackCdnPreference? {
        ensureLoaded(context)
        val fingerprint = resolveCurrentNetworkFingerprint(context) ?: return null
        val bucket = synchronized(lock) { snapshot.buckets[fingerprint] } ?: return null
        val bestHost = bucket.hosts.entries
            .map { (host, record) -> host to resolveDecayedHostSpeedBps(record, nowMs) }
            .filter { it.second > 0L }
            .maxByOrNull { it.second }
            ?.first
            ?: return null
        return PlaybackCdnPreference.entries.firstOrNull { pref ->
            pref.host != null && pref.host.equals(bestHost, ignoreCase = true)
        }
    }

    fun rememberedSpeedBps(
        context: Context,
        host: String,
        nowMs: Long = System.currentTimeMillis(),
    ): Long {
        ensureLoaded(context)
        val fingerprint = resolveCurrentNetworkFingerprint(context) ?: return 0L
        val normalizedHost = host.trim().lowercase()
        val record = synchronized(lock) { snapshot.buckets[fingerprint]?.hosts?.get(normalizedHost) } ?: return 0L
        return resolveDecayedHostSpeedBps(record, nowMs)
    }

    fun clear(context: Context? = null) {
        synchronized(lock) {
            snapshot = CdnHostSpeedMemorySnapshot()
            dirty = false
            loaded = true
        }
        context?.let { ctx ->
            runCatching { storageFile(ctx.applicationContext).delete() }
        }
    }

    /** 在 IO 线程（如插件初始化期间）同步预热历史测速记忆，确保冷启动首条视频即可命中。 */
    fun preloadSync(context: Context) {
        val appContext = context.applicationContext
        val loadedSnapshot = runCatching {
            val file = storageFile(appContext)
            if (!file.exists()) return@runCatching null
            json.decodeFromString<CdnHostSpeedMemorySnapshot>(file.readText())
        }.getOrNull()
        synchronized(lock) {
            if (loadedSnapshot != null && snapshot.buckets.isEmpty()) {
                snapshot = loadedSnapshot
            }
            loaded = true
        }
        refreshNetworkFingerprintSync(appContext)
    }

    /**
     * 主线程安全：仅返回内存中缓存的匿名网络指纹，过期时在后台 IO 异步刷新，
     * 绝不在主线程执行 ConnectivityManager 同步 Binder IPC。
     */
    internal fun cachedNetworkFingerprint(context: Context?): String? {
        if (context == null) return cachedFingerprint
        val now = android.os.SystemClock.elapsedRealtime()
        val current = cachedFingerprint
        if (current == null || now - cachedFingerprintAtMs >= 15_000L) {
            val appContext = context.applicationContext
            cachedFingerprintAtMs = now
            AppScope.ioScope.launch(Dispatchers.IO) {
                refreshNetworkFingerprintSync(appContext)
            }
        }
        return current
    }

    internal fun refreshNetworkFingerprintSync(context: Context): String? {
        val resolved = resolveCurrentNetworkFingerprint(context)
        cachedFingerprint = resolved
        cachedFingerprintAtMs = android.os.SystemClock.elapsedRealtime()
        return resolved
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
                json.decodeFromString<CdnHostSpeedMemorySnapshot>(file.readText())
            }.getOrNull() ?: return@launch
            synchronized(lock) {
                if (snapshot.buckets.isEmpty()) {
                    snapshot = loadedSnapshot
                }
            }
        }
    }

    private fun scheduleFlush(appContext: Context, nowMs: Long) {
        val toWrite = synchronized(lock) {
            if (!dirty) return
            dirty = false
            lastFlushMs = nowMs
            snapshot
        }
        AppScope.ioScope.launch(Dispatchers.IO) {
            runCatching {
                val file = storageFile(appContext)
                file.parentFile?.mkdirs()
                file.writeText(json.encodeToString(toWrite))
            }
        }
    }

    internal fun resolveCurrentNetworkFingerprint(context: Context): String? {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val network = manager.activeNetwork ?: return null
        val capabilities = manager.getNetworkCapabilities(network) ?: return null
        val transportTag = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
            else -> "other"
        }
        val linkProperties = manager.getLinkProperties(network)
        val dnsServers = linkProperties?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty()
        val privateDnsHost = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProperties?.privateDnsServerName
        } else {
            null
        }
        return hashAnonymousNetworkFingerprint(transportTag, dnsServers, privateDnsHost)
    }

    private fun storageFile(context: Context): File =
        File(context.cacheDir, "cdn_host_speed_memory.json")
}
