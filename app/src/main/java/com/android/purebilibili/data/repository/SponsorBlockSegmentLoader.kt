package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Request
import okhttp3.Response
import okio.ByteString.Companion.encodeUtf8
import java.io.IOException

internal fun sponsorBlockVideoHashPrefix(bvid: String): String =
    bvid.encodeUtf8().sha256().hex().take(4)

internal class SponsorBlockSegmentLoader(
    private val primaryServer: String,
    private val backupServer: String,
    private val json: Json,
    private val nowMs: () -> Long,
    private val execute: suspend (Request) -> Response,
) {
    private data class Query(val server: String, val url: String, val directVideoId: String? = null)

    @Serializable
    private data class SegmentGroup(val videoID: String, val segments: List<JsonObject>)

    private data class RemoteSegment(val cid: Long?, val segment: SponsorSegment)
    private data class Segments(
        val byVideo: Map<String, List<RemoteSegment>>,
        val expiresAtMs: Long,
    )

    private val cache = LinkedHashMap<Query, Segments>()
    private var cacheGeneration = 0L
    private val requests = OnDemandRequestCache<Pair<Query, Long>, Segments>(
        maxEntries = CACHE_LIMIT,
        maxAgeMs = 0L,
    )

    fun clearCache() {
        synchronized(cache) {
            cacheGeneration++
            cache.clear()
        }
    }

    suspend fun load(bvid: String, cid: Long, categories: List<String>, baseUrl: String): List<SponsorSegment> {
        if (categories.isEmpty()) return emptyList()
        val server = baseUrl.trimEnd('/')
        if (server != primaryServer && server != backupServer) {
            val supportedCategories = (categories.toSet() - SponsorCategory.AIGC_CATEGORIES).sorted()
            if (supportedCategories.isEmpty()) return emptyList()
            val query = Query(server, buildSponsorBlockSegmentsUrl(server, bvid, cid, supportedCategories), bvid)
            return loadQuery(query).byVideo[bvid].orEmpty().map { it.segment }
        }

        // The hash response covers every matching video, part and category.
        val prefix = sponsorBlockVideoHashPrefix(bvid)
        val query = Query(server, "$server/skipSegments/$prefix")
        val result = loadQuery(query) {
            try {
                fetch(query)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (server != primaryServer || !isRetryable(error)) throw error
                loadQuery(Query(backupServer, "$backupServer/skipSegments/$prefix"))
            }
        }
        val selectedCategories = categories.toSet()
        return result.byVideo[bvid].orEmpty().mapNotNull { entry ->
            entry.segment.takeIf { (cid <= 0L || entry.cid == cid) && it.category in selectedCategories }
        }
    }

    private suspend fun loadQuery(query: Query, fetchSegments: suspend () -> Segments = { fetch(query) }): Segments {
        val generation = synchronized(cache) {
            cache[query]?.takeIf { it.expiresAtMs > nowMs() }?.let { return it }
            cacheGeneration
        }
        return requests.getOrLoad(query to generation) {
            synchronized(cache) {
                cache[query]?.takeIf { it.expiresAtMs > nowMs() }
            }?.let { return@getOrLoad it }

            val result = fetchSegments()
            currentCoroutineContext().ensureActive()
            synchronized(cache) {
                if (generation == cacheGeneration && result.expiresAtMs > nowMs()) {
                    cache.remove(query)
                    cache[query] = result
                    if (cache.size > CACHE_LIMIT) cache.remove(cache.keys.first())
                }
            }
            result
        }
    }

    private suspend fun fetch(query: Query): Segments {
        val request = Request.Builder().url(query.url).build()
        return execute(request).use { response ->
            val byVideo = when (response.code) {
                200 -> {
                    val body = response.body.string()
                    if (query.directVideoId == null) {
                        json.decodeFromString<List<SegmentGroup>>(body).associate { group ->
                            group.videoID to group.segments.map { entry ->
                                RemoteSegment(
                                    cid = entry["cid"]?.jsonPrimitive?.longOrNull,
                                    segment = json.decodeFromJsonElement<SponsorSegment>(entry)
                                        .copy(remoteServerBaseUrl = query.server),
                                )
                            }
                        }
                    } else {
                        mapOf(query.directVideoId to json.decodeFromString<List<SponsorSegment>>(body).map {
                            RemoteSegment(null, it.copy(remoteServerBaseUrl = query.server))
                        })
                    }
                }
                404 -> emptyMap()
                else -> throw SponsorBlockRepository.SponsorBlockRequestException(response.code, response.body.string().take(160))
            }
            val ttl = if (byVideo.values.all { it.isEmpty() }) EMPTY_TTL_MS else SEGMENTS_TTL_MS
            Segments(byVideo, if (response.cacheControl.noStore) 0L else nowMs() + ttl)
        }
    }

    private fun isRetryable(error: Exception): Boolean =
        error is IOException || error is SerializationException ||
            (error is SponsorBlockRepository.SponsorBlockRequestException && error.statusCode >= 500)

    private companion object {
        const val CACHE_LIMIT = 64
        const val SEGMENTS_TTL_MS = 5 * 60 * 1_000L
        const val EMPTY_TTL_MS = 30 * 1_000L
    }
}
