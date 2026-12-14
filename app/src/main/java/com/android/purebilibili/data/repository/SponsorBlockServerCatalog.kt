package com.android.purebilibili.data.repository

import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.CacheControl
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.URI
import kotlin.math.roundToInt

internal object SponsorBlockServerRole {
    const val PRIMARY = "primary"
    const val MIRROR = "mirror"
}

internal object SponsorBlockServerMode {
    const val READ_WRITE = "read-write"
    const val UPSTREAM_FIRST = "upstream-first"
    const val READ_ONLY = "read-only"
}

internal data class SponsorBlockServerNode(
    val baseUrl: String,
    val role: String = SponsorBlockServerRole.MIRROR,
    val region: String = "",
    val mode: String = "",
    val ipStack: String = "",
    val providerName: String = "",
    val upstreamBaseUrl: String = "",
    val referenceLatencyMs: Int? = null,
) {
    val hostLabel: String
        get() = baseUrl
            .removePrefix("https://")
            .removePrefix("http://")
            .removeSuffix("/api")

    val isPrimary: Boolean
        get() = role == SponsorBlockServerRole.PRIMARY

    val isReadOnly: Boolean
        get() = mode == SponsorBlockServerMode.READ_ONLY
}

internal data class SponsorBlockServerCatalogSnapshot(
    val nodes: List<SponsorBlockServerNode>,
    val updatedAt: String = "",
    val sourceUrl: String = "",
)

internal fun builtinSponsorBlockServerNodes(): List<SponsorBlockServerNode> = listOf(
    SponsorBlockServerNode(
        baseUrl = SponsorBlockRepository.DEFAULT_BASE_URL,
        role = SponsorBlockServerRole.PRIMARY,
        region = "SG",
        mode = SponsorBlockServerMode.READ_WRITE,
        ipStack = "All",
        providerName = "Re:BilibiliSponsorBlock",
    ),
    SponsorBlockServerNode(
        baseUrl = SponsorBlockRepository.BACKUP_BASE_URL,
        role = SponsorBlockServerRole.PRIMARY,
        region = "Cloudflare",
        mode = SponsorBlockServerMode.READ_WRITE,
        ipStack = "All",
        providerName = "Re:BilibiliSponsorBlock",
    ),
)

internal fun normalizeSponsorBlockCatalogApiUrl(raw: String): String? {
    val value = raw.trim().trimEnd('/')
    if (value.isBlank() || value.length > 2048) return null
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    if (uri.scheme !in setOf("https", "http") || uri.host.isNullOrBlank()) return null
    if (uri.rawQuery != null || uri.rawFragment != null || uri.userInfo != null) return null
    return if (uri.path.isNullOrEmpty()) "$value/api" else value
}

internal fun parseSponsorBlockServerCatalog(
    rawJson: String,
    json: Json,
    sourceUrl: String = "",
): SponsorBlockServerCatalogSnapshot? {
    if (rawJson.isBlank() || rawJson.length > MAX_CATALOG_CHARS) return null
    val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() as? JsonObject ?: return null
    val servers = (root["servers"] as? JsonArray) ?: return null
    val updatedAt = root["updatedAt"]?.jsonPrimitive?.contentOrNull?.trim()?.take(32).orEmpty()

    val primaries = mutableListOf<SponsorBlockServerNode>()
    val mirrors = mutableListOf<SponsorBlockServerNode>()
    val seen = LinkedHashSet<String>()

    for (element in servers) {
        val obj = element as? JsonObject ?: continue
        val rawUrl = obj["url"]?.jsonPrimitive?.contentOrNull ?: continue
        val baseUrl = normalizeSponsorBlockCatalogApiUrl(rawUrl) ?: continue
        if (!seen.add(baseUrl)) continue

        val role = if (obj["role"]?.jsonPrimitive?.contentOrNull == SponsorBlockServerRole.PRIMARY) {
            SponsorBlockServerRole.PRIMARY
        } else {
            SponsorBlockServerRole.MIRROR
        }
        val region = obj["region"]?.jsonPrimitive?.contentOrNull?.trim()?.take(32).orEmpty()
        val rawMode = obj["mode"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val mode = rawMode.takeIf { it in VALID_SERVER_MODES }.orEmpty()
        val ipStack = obj["ipStack"]?.jsonPrimitive?.contentOrNull?.trim()?.take(16).orEmpty()
        val upstreamBaseUrl = obj["upstreamUrl"]?.jsonPrimitive?.contentOrNull
            ?.let(::normalizeSponsorBlockCatalogApiUrl)
            .orEmpty()
        val providerName = (obj["provider"] as? JsonObject)
            ?.get("name")?.jsonPrimitive?.contentOrNull?.trim()?.take(80).orEmpty()
        val referenceLatencyMs = (obj["referenceLatency"] as? JsonObject)
            ?.get("approxLatencyMs")?.jsonPrimitive?.doubleOrNull
            ?.takeIf { it.isFinite() && it >= 0.0 }
            ?.roundToInt()

        val node = SponsorBlockServerNode(
            baseUrl = baseUrl,
            role = role,
            region = region,
            mode = mode,
            ipStack = ipStack,
            providerName = providerName,
            upstreamBaseUrl = upstreamBaseUrl,
            referenceLatencyMs = referenceLatencyMs,
        )
        if (node.isPrimary) primaries += node else mirrors += node
    }

    val ordered = primaries + mirrors
    if (ordered.isEmpty()) return null
    return SponsorBlockServerCatalogSnapshot(
        nodes = ordered,
        updatedAt = updatedAt,
        sourceUrl = sourceUrl,
    )
}

internal fun pickFastestReachableSponsorServer(
    nodes: List<SponsorBlockServerNode>,
    statuses: Map<String, SponsorBlockRepository.ServerStatus>,
): SponsorBlockServerNode? {
    val reachable = nodes.mapNotNull { node ->
        val latency = statuses[node.baseUrl]?.takeIf { it.reachable }?.latencyMs ?: return@mapNotNull null
        node to latency
    }
    if (reachable.isEmpty()) return null
    val preferredPool = reachable.filterNot { (node, _) -> node.isReadOnly }.ifEmpty { reachable }
    return preferredPool.minByOrNull { (_, latency) -> latency }?.first
}

internal fun sortSponsorServerNodesByLatency(
    nodes: List<SponsorBlockServerNode>,
    statuses: Map<String, SponsorBlockRepository.ServerStatus>,
): List<SponsorBlockServerNode> {
    if (statuses.isEmpty()) return nodes
    return nodes.withIndex().sortedWith(
        compareBy<IndexedValue<SponsorBlockServerNode>>(
            { entry ->
                val status = statuses[entry.value.baseUrl]
                when {
                    status == null -> 1
                    status.reachable && status.latencyMs != null -> 0
                    status.reachable -> 0
                    else -> 2
                }
            },
            { entry ->
                statuses[entry.value.baseUrl]?.takeIf { it.reachable }?.latencyMs ?: Long.MAX_VALUE
            },
            { entry -> entry.index },
        ),
    ).map { it.value }
}

internal class SponsorBlockServerCatalogClient(
    private val json: Json,
    private val nowMs: () -> Long,
    private val catalogUrls: List<String> = DEFAULT_CATALOG_URLS,
    private val execute: suspend (Request) -> Response,
) {
    private data class CachedCatalog(
        val snapshot: SponsorBlockServerCatalogSnapshot,
        val expiresAtMs: Long,
    )

    private var cached: CachedCatalog? = null

    fun cachedSnapshot(): SponsorBlockServerCatalogSnapshot? = synchronized(this) {
        cached?.takeIf { it.expiresAtMs > nowMs() }?.snapshot
    }

    suspend fun fetchCatalog(forceRefresh: Boolean = false): Result<SponsorBlockServerCatalogSnapshot> {
        if (!forceRefresh) {
            cachedSnapshot()?.let { return Result.success(it) }
        }
        var lastError: Throwable? = null
        for (url in catalogUrls) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .apply { if (forceRefresh) cacheControl(CacheControl.FORCE_NETWORK) }
                    .get()
                    .build()
                execute(request).use { response ->
                    if (!response.isSuccessful) {
                        lastError = SponsorBlockRepository.SponsorBlockRequestException(
                            response.code,
                            response.body.string().take(160),
                        )
                    } else {
                        val raw = response.body.string()
                        val snapshot = parseSponsorBlockServerCatalog(raw, json, sourceUrl = url)
                        if (snapshot != null) {
                            synchronized(this) {
                                cached = CachedCatalog(snapshot, nowMs() + CATALOG_TTL_MS)
                            }
                            return Result.success(snapshot)
                        }
                        lastError = IOException("Invalid community server catalog")
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                lastError = error
            }
        }
        return Result.failure(lastError ?: IOException("Failed to fetch community server catalog"))
    }

    suspend fun probeServer(baseUrl: String): SponsorBlockRepository.ServerStatus {
        val server = baseUrl.trimEnd('/')
        val readyOutcome = probeEndpoint("$server/ready")
        if (readyOutcome.statusCode == 404 || readyOutcome.statusCode == 405) {
            return probeEndpoint("$server/status/uptime").status
        }
        return readyOutcome.status
    }

    suspend fun benchmarkServers(
        baseUrls: List<String>,
        maxConcurrency: Int = DEFAULT_BENCHMARK_CONCURRENCY,
        onResult: suspend (String, SponsorBlockRepository.ServerStatus) -> Unit = { _, _ -> },
    ): Map<String, SponsorBlockRepository.ServerStatus> {
        val uniqueUrls = baseUrls.map { it.trimEnd('/') }.filter { it.isNotBlank() }.distinct()
        if (uniqueUrls.isEmpty()) return emptyMap()
        val semaphore = Semaphore(maxConcurrency.coerceAtLeast(1))
        return coroutineScope {
            uniqueUrls.map { url ->
                async {
                    val status = semaphore.withPermit { probeServer(url) }
                    onResult(url, status)
                    url to status
                }
            }.awaitAll().toMap()
        }
    }

    private data class ProbeOutcome(
        val status: SponsorBlockRepository.ServerStatus,
        val statusCode: Int? = null,
    )

    private suspend fun probeEndpoint(url: String): ProbeOutcome {
        val startedAt = nowMs()
        return try {
            val request = Request.Builder()
                .url(url)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .get()
                .build()
            execute(request).use { response ->
                val elapsed = (nowMs() - startedAt).coerceAtLeast(0L)
                if (response.isSuccessful) {
                    ProbeOutcome(
                        status = SponsorBlockRepository.ServerStatus(
                            reachable = true,
                            message = localizedString(R.string.w17_srv_healthy, "服务正常"),
                            latencyMs = elapsed,
                        ),
                        statusCode = response.code,
                    )
                } else {
                    ProbeOutcome(
                        status = SponsorBlockRepository.ServerStatus(
                            reachable = false,
                            message = "HTTP ${response.code}",
                        ),
                        statusCode = response.code,
                    )
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: SponsorBlockRepository.SponsorBlockRequestException) {
            ProbeOutcome(
                status = SponsorBlockRepository.ServerStatus(
                    reachable = false,
                    message = "HTTP ${error.statusCode}",
                ),
                statusCode = error.statusCode,
            )
        } catch (_: IOException) {
            ProbeOutcome(
                status = SponsorBlockRepository.ServerStatus(
                    reachable = false,
                    message = localizedString(R.string.w17_cannot_connect, "无法连接"),
                ),
            )
        }
    }

    internal companion object {
        const val COMMUNITY_CATALOG_URL = "https://nkbe.top/bilisponsorblock/servers.v4.json"
        const val UPSTREAM_CATALOG_URL = "https://raw.githubusercontent.com/BilibiliSponsorBlock/server_list/main/data/servers.json"
        val DEFAULT_CATALOG_URLS = listOf(COMMUNITY_CATALOG_URL, UPSTREAM_CATALOG_URL)
        private const val CATALOG_TTL_MS = 10 * 60 * 1_000L
        private const val DEFAULT_BENCHMARK_CONCURRENCY = 4
    }
}

private const val MAX_CATALOG_CHARS = 128 * 1024
private val VALID_SERVER_MODES = setOf(
    SponsorBlockServerMode.READ_WRITE,
    SponsorBlockServerMode.UPSTREAM_FIRST,
    SponsorBlockServerMode.READ_ONLY,
)
