// 文件路径: data/repository/SponsorBlockRepository.kt
package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.BuildConfig
import com.android.purebilibili.data.model.response.SponsorCategory
import com.android.purebilibili.data.model.response.SponsorSegment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resumeWithException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.TimeUnit
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/** The request belongs to its caller, including cancellation while the response is queued. */
internal suspend fun Call.awaitSponsorResponse(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, error: IOException) {
            continuation.resumeWithException(error)
        }
        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response) { _, resource, _ -> resource.close() }
        }
    })
}

internal fun buildSponsorBlockHttpClient(baseClient: OkHttpClient): OkHttpClient {
    return baseClient.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        // Run after the shared interceptors so the Bilibili Origin is replaced.
        .addInterceptor { chain ->
            chain.proceed(buildSponsorBlockClientRequest(chain.request(), BuildConfig.VERSION_NAME))
        }
        .build()
}

internal fun buildSponsorBlockClientRequest(request: Request, versionName: String): Request =
    request.newBuilder()
        .header("Origin", "https://github.com/jay3-yy/BiliPai")
        .header("x-ext-version", versionName)
        .header("User-Agent", "BiliPai/$versionName")
        .build()

internal fun buildSponsorBlockSegmentsUrl(
    baseUrl: String,
    bvid: String,
    cid: Long = 0L,
    categories: List<String>
): String {
    return "$baseUrl/skipSegments".toHttpUrl().newBuilder()
        .addQueryParameter("videoID", bvid)
        .apply {
            if (cid > 0L) addQueryParameter("cid", cid.toString())
            categories.forEach { addQueryParameter("category", it) }
        }
        .build()
        .toString()
}

internal fun decodeSponsorBlockHashedLink(json: Json, body: String, bvid: String, cid: Long): String? =
    json.decodeFromString<List<JsonObject>>(body).firstOrNull { link ->
        link["bvID"]?.jsonPrimitive?.contentOrNull == bvid &&
            link["cid"]?.jsonPrimitive?.longOrNull == cid
    }?.let { readSponsorBlockLinkField(it, "ytbID") }

private fun readSponsorBlockLinkField(link: JsonObject, key: String): String =
    link[key]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank)
        ?: throw SerializationException(localizedString(R.string.w17_sb_incomplete_bind, "社区服务器返回的绑定信息不完整"))

internal fun buildSponsorBlockVoteBody(
    userId: String,
    segmentId: String,
    voteType: Int? = null,
    category: String? = null,
): String {
    require((voteType == null) != (category == null))
    // API types: 0 = downvote, 1 = upvote, 20 = undo vote.
    require(voteType == null || voteType in setOf(0, 1, 20))
    return buildJsonObject {
        put("UUID", segmentId)
        put("userID", userId)
        voteType?.let { put("type", it) }
        category?.let { put("category", it) }
    }.toString()
}

/**
 * 空降助手 (BilibiliSponsorBlock) 数据仓库
 */
object SponsorBlockRepository {
    const val DEFAULT_BASE_URL = "https://bsb.prts.cc/api"
    internal const val BACKUP_BASE_URL = "https://bsb.mugendaimewtype.com/api"
    private const val TAG = "SponsorBlock"
    private val _linkedVideos = MutableSharedFlow<Pair<String, Long>>(extraBufferCapacity = 1)
    internal val linkedVideos = _linkedVideos.asSharedFlow()
    private val client = buildSponsorBlockHttpClient(NetworkModule.okHttpClient)
    private val cooldown = SponsorBlockServerCooldown(android.os.SystemClock::elapsedRealtime)
    private val router = SponsorBlockServerRouter(android.os.SystemClock::elapsedRealtime)
    @Volatile
    private var configuredFallbackServers: List<String> = emptyList()

    private suspend fun execute(request: Request): Response =
        cooldown.execute(request) { client.newCall(request).awaitSponsorResponse() }

    private val json = Json { 
        ignoreUnknownKeys = true 
        isLenient = true
    }

    internal val cidReplacement by lazy {
        val migrationClient = client.newBuilder()
            .followRedirects(false)
            .retryOnConnectionFailure(false)
            .cookieJar(okhttp3.CookieJar.NO_COOKIES)
            .cache(null)
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
        SponsorBlockCidReplacementApi(json, android.os.SystemClock::elapsedRealtime) { request, timeoutSeconds ->
            cooldown.execute(request) {
                val call = migrationClient.newCall(request)
                call.timeout().timeout(timeoutSeconds, TimeUnit.SECONDS)
                call.awaitSponsorResponse()
            }
        }
    }

    private val segments = SponsorBlockSegmentLoader(
        primaryServer = DEFAULT_BASE_URL,
        backupServer = BACKUP_BASE_URL,
        json = json,
        nowMs = android.os.SystemClock::elapsedRealtime,
        router = router,
        fallbackServersProvider = { configuredFallbackServers },
        execute = ::execute,
    )

    private val serverCatalog = SponsorBlockServerCatalogClient(
        json = json,
        nowMs = android.os.SystemClock::elapsedRealtime,
        execute = ::execute,
    )

    fun clearCache() = segments.clearCache()

    internal val feedBadgeRevision get() = segments.feedRevision

    internal fun peekFeedBadge(bvid: String, baseUrl: String): Boolean? =
        segments.peekFeedBadge(bvid, baseUrl)

    internal fun feedBadgeRefreshDelayMs(bvid: String, baseUrl: String): Long? =
        segments.feedBadgeRefreshDelayMs(bvid, baseUrl)

    internal suspend fun hasFeedBadge(bvid: String, baseUrl: String): Boolean =
        segments.hasFeedBadge(bvid, baseUrl)

    internal fun syncFallbackServers(servers: List<String>) {
        val normalized = servers
            .map { it.trimEnd('/') }
            .filter { it.isNotBlank() }
            .distinct()
        if (configuredFallbackServers != normalized) {
            configuredFallbackServers = normalized
            clearCache()
        }
    }

    internal fun serverRouterStatus(urls: List<String>): Map<String, SponsorBlockNodeRouterStatus> =
        router.statusSnapshot(urls)

    internal fun resetServerRouter(baseUrl: String? = null) {
        router.reset(baseUrl)
    }

    @Serializable
    data class SegmentSubmission(
        val segment: List<Float>,
        val category: String,
        val actionType: String = "skip"
    )

    @Serializable
    private data class SegmentSubmissionRequest(
        val videoID: String,
        val cid: String,
        val userID: String,
        val videoDuration: Float,
        val userAgent: String,
        val segments: List<SegmentSubmission>
    )

    data class ServerStatus(
        val reachable: Boolean,
        val message: String,
        val latencyMs: Long? = null,
    )

    data class CommunityUserInfo(
        val userName: String = "",
        val viewCount: Long = 0L,
        val minutesSaved: Double = 0.0,
        val segmentCount: Int = 0
    )

    class SponsorBlockRequestException(
        val statusCode: Int,
        detail: String? = null,
    ) : IllegalStateException(
        when (statusCode) {
            400 -> "参数错误"
            403 -> localizedString(R.string.w17_sb_srv_rejected, "被服务器自动审核机制拒绝")
            404 -> localizedString(R.string.w17_data_not_found, "未找到数据")
            409 -> localizedString(R.string.w17_dup_submit, "重复提交")
            429 -> localizedString(R.string.w17_submit_too_fast, "提交太快，请稍后重试")
            500 -> localizedString(R.string.w17_srv_unhandled, "服务器无法处理请求")
            else -> detail?.takeIf { it.isNotBlank() } ?: localizedString(R.string.w17_srv_http_err_fmt, "服务器错误（HTTP $statusCode）", statusCode)
        }
    )
    
    /** Compatibility API for callers that do not distinguish failure from absent data. */
    suspend fun getSegments(
        bvid: String,
        cid: Long = 0L,
        categories: List<String> = SponsorCategory.ALL_CATEGORIES,
        baseUrl: String = DEFAULT_BASE_URL
    ): List<SponsorSegment> = try {
        loadSegments(bvid, cid, categories, baseUrl)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.e(TAG, "获取空降片段失败: ${e.message}")
        emptyList()
    }

    /** 404 is a successful empty result; transport, HTTP and parsing failures propagate. */
    suspend fun loadSegments(
        bvid: String,
        cid: Long = 0L,
        categories: List<String> = SponsorCategory.ALL_CATEGORIES,
        baseUrl: String = DEFAULT_BASE_URL
    ): List<SponsorSegment> = withContext(Dispatchers.IO) {
        segments.load(bvid, cid, categories, baseUrl)
    }

    internal suspend fun loadPlaybackSegments(
        bvid: String,
        cid: Long,
        categories: List<String>,
        baseUrl: String,
        includeOtherParts: Boolean,
        refreshAfterMigration: Boolean = false,
    ): SponsorBlockPlaybackSegments = withContext(Dispatchers.IO) {
        segments.loadPlayback(bvid, cid, categories, baseUrl, includeOtherParts, refreshAfterMigration)
    }

    internal fun cachedCommunityServerCatalog(): SponsorBlockServerCatalogSnapshot? =
        serverCatalog.cachedSnapshot()

    internal suspend fun fetchCommunityServerCatalog(
        forceRefresh: Boolean = false,
    ): Result<SponsorBlockServerCatalogSnapshot> = withContext(Dispatchers.IO) {
        serverCatalog.fetchCatalog(forceRefresh = forceRefresh)
    }

    suspend fun checkServerStatus(baseUrl: String): ServerStatus = withContext(Dispatchers.IO) {
        serverCatalog.probeServer(baseUrl).also { status ->
            router.recordProbeResult(baseUrl, status.reachable)
        }
    }

    internal suspend fun benchmarkServers(
        baseUrls: List<String>,
        onResult: suspend (String, ServerStatus) -> Unit = { _, _ -> },
    ): Map<String, ServerStatus> = withContext(Dispatchers.IO) {
        serverCatalog.benchmarkServers(baseUrls = baseUrls) { url, status ->
            router.recordProbeResult(url, status.reachable)
            onResult(url, status)
        }
    }

    internal suspend fun getWrapped(
        baseUrl: String,
        userId: String,
        year: Int,
    ): Result<SponsorBlockWrapped> = withContext(Dispatchers.IO) {
        val trimmedUserId = userId.trim()
        if (trimmedUserId.length !in 30..256 || year < SPONSOR_BLOCK_WRAPPED_FIRST_YEAR) {
            return@withContext Result.failure(SponsorBlockRequestException(400))
        }
        val pool = router.resolveCandidatePool(
            primaryUrl = baseUrl,
            fallbackUrls = configuredFallbackServers,
            defaultPrimaryUrl = DEFAULT_BASE_URL,
            defaultBackupUrl = BACKUP_BASE_URL,
        )
        val candidates = router.selectReadCandidates(pool)
        var lastError: Throwable? = null
        for (candidate in candidates) {
            try {
                val url = "$candidate/wrapped".toHttpUrl().newBuilder()
                    .addQueryParameter("userID", trimmedUserId)
                    .addQueryParameter("year", year.toString())
                    .build()
                val request = Request.Builder()
                    .url(url)
                    .cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
                    .get()
                    .build()
                execute(request).use { response ->
                    val body = response.body.string()
                    when {
                        response.isSuccessful -> {
                            val parsed = parseSponsorBlockWrapped(body, json)
                                ?: throw SerializationException("Invalid wrapped payload")
                            router.recordSuccess(candidate, pool)
                            return@withContext Result.success(parsed)
                        }
                        response.code >= 500 -> {
                            val err = SponsorBlockRequestException(response.code, body.take(160))
                            router.recordFailure(candidate)
                            lastError = err
                        }
                        else -> {
                            return@withContext Result.failure(
                                SponsorBlockRequestException(response.code, body.take(160))
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: IOException) {
                router.recordFailure(candidate)
                lastError = error
            } catch (error: SerializationException) {
                router.recordFailure(candidate)
                lastError = error
            } catch (error: SponsorBlockRequestException) {
                if (error.statusCode >= 500) {
                    router.recordFailure(candidate)
                    lastError = error
                } else {
                    return@withContext Result.failure(error)
                }
            }
        }
        Result.failure(lastError ?: IOException("Failed to fetch SponsorBlock wrapped"))
    }

    suspend fun getCommunityUserInfo(
        baseUrl: String,
        userId: String
    ): Result<CommunityUserInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val url = okhttp3.HttpUrl.Builder()
                .scheme(baseUrl.substringBefore("://"))
                .host(java.net.URI(baseUrl).host)
                .apply {
                    val port = java.net.URI(baseUrl).port
                    if (port != -1) port(port)
                    java.net.URI(baseUrl).path.trim('/').split('/').filter(String::isNotBlank).forEach(::addPathSegment)
                    addPathSegment("userInfo")
                    addQueryParameter("userID", userId)
                    addQueryParameter("values", "[\"userName\",\"viewCount\",\"minutesSaved\",\"segmentCount\"]")
                }
                .build()
            val response = execute(Request.Builder().url(url).get().build())
            response.use {
                val body = it.body.string()
                if (!it.isSuccessful) throw SponsorBlockRequestException(it.code, body.take(160))
                val payload = json.parseToJsonElement(body).jsonObject
                CommunityUserInfo(
                    userName = payload["userName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    viewCount = payload["viewCount"]?.jsonPrimitive?.longOrNull ?: 0L,
                    minutesSaved = payload["minutesSaved"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                    segmentCount = payload["segmentCount"]?.jsonPrimitive?.intOrNull ?: 0
                )
            }
        }.onFailure { if (it is CancellationException) throw it }
    }

    suspend fun uploadViewedSegment(baseUrl: String, segmentId: String): Result<Unit> = postJson(
        url = "${resolveWritableServer(baseUrl)}/viewedVideoSponsorTime",
        body = "{\"UUID\":${json.encodeToString(segmentId)}}"
    ).map { }

    suspend fun getLinkedYouTubeVideo(baseUrl: String, bvid: String, cid: Long): Result<String?> =
        withContext(Dispatchers.IO) {
            val pool = router.resolveCandidatePool(
                primaryUrl = baseUrl,
                fallbackUrls = configuredFallbackServers,
                defaultPrimaryUrl = DEFAULT_BASE_URL,
                defaultBackupUrl = BACKUP_BASE_URL,
            )
            val candidates = router.selectReadCandidates(pool)
            var lastError: Throwable? = null
            for (server in candidates) {
                try {
                    val hashed = segments.supportsHashQueries(server)
                    val url = if (hashed) {
                        "$server/portVideo/${sponsorBlockVideoHashPrefix(bvid)}".toHttpUrl()
                    } else {
                        "$server/portVideo".toHttpUrl().newBuilder()
                            .addQueryParameter("videoID", bvid)
                            .addQueryParameter("cid", cid.toString())
                            .build()
                    }
                    val request = Request.Builder().url(url).build()
                    execute(request).use { response ->
                        val body = response.body.string()
                        when {
                            response.code == 200 -> {
                                val linked = if (hashed) decodeSponsorBlockHashedLink(json, body, bvid, cid)
                                else readSponsorBlockLinkField(json.parseToJsonElement(body).jsonObject, "ytbID")
                                router.recordSuccess(server, pool)
                                return@withContext Result.success(linked)
                            }
                            response.code == 404 -> {
                                router.recordSuccess(server, pool)
                                return@withContext Result.success(null)
                            }
                            response.code >= 500 -> {
                                router.recordFailure(server)
                                lastError = SponsorBlockRequestException(response.code, body.take(160))
                            }
                            else -> {
                                return@withContext Result.failure(
                                    SponsorBlockRequestException(response.code, body.take(160))
                                )
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: IOException) {
                    router.recordFailure(server)
                    lastError = error
                } catch (error: SerializationException) {
                    router.recordFailure(server)
                    lastError = error
                } catch (error: Exception) {
                    return@withContext Result.failure(error)
                }
            }
            Result.failure(lastError ?: IOException("Failed to fetch linked video"))
        }

    suspend fun linkYouTubeVideo(
        baseUrl: String,
        bvid: String,
        cid: Long,
        youtubeId: String,
        userId: String,
        durationSeconds: Long,
    ): Result<String> = postJson(
        url = "${resolveWritableServer(baseUrl)}/portVideo",
        body = buildJsonObject {
            put("bvID", bvid)
            put("cid", cid.toString())
            put("ytbID", youtubeId)
            put("userID", userId)
            put("biliDuration", durationSeconds)
        }.toString(),
    ).mapCatching { body ->
        val uuid = readSponsorBlockLinkField(json.parseToJsonElement(body).jsonObject, "UUID")
        clearCache()
        _linkedVideos.emit(bvid to cid)
        uuid
    }

    suspend fun submitSegments(
        baseUrl: String,
        bvid: String,
        cid: Long,
        userId: String,
        videoDurationSeconds: Float,
        segments: List<SegmentSubmission>
    ): Result<List<SponsorSegment>> = postJson(
        url = "${resolveWritableServer(baseUrl)}/skipSegments",
        body = json.encodeToString(SegmentSubmissionRequest(
            videoID = bvid,
            cid = cid.toString(),
            userID = userId,
            videoDuration = videoDurationSeconds,
            userAgent = "BiliPai",
            segments = segments,
        )),
    ).mapCatching { body ->
        val submittedSegments = json.decodeFromString<List<SponsorSegment>>(body)
        clearCache()
        submittedSegments
    }

    suspend fun voteOnSegment(
        baseUrl: String,
        userId: String,
        segmentId: String,
        voteType: Int? = null,
        category: String? = null,
    ): Result<Unit> {
        val body = buildSponsorBlockVoteBody(userId, segmentId, voteType, category)
        return postJson("${resolveWritableServer(baseUrl)}/voteOnSponsorTime", body).map { }
    }

    private fun resolveWritableServer(baseUrl: String): String {
        val knownNodes = serverCatalog.cachedSnapshot()?.nodes ?: builtinSponsorBlockServerNodes()
        return router.resolveWritableServer(
            primaryUrl = baseUrl,
            fallbackUrls = configuredFallbackServers,
            knownNodes = knownNodes,
            defaultPrimaryUrl = DEFAULT_BASE_URL,
            defaultBackupUrl = BACKUP_BASE_URL,
        )
    }

    private suspend fun postJson(url: String, body: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            execute(request).use { response ->
                val responseBody = response.body.string()
                if (!response.isSuccessful) {
                    throw SponsorBlockRequestException(response.code, responseBody.take(160))
                }
                Result.success(responseBody)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: IOException) {
            Result.failure(error)
        } catch (error: SponsorBlockRequestException) {
            Result.failure(error)
        }
    }
    
    /**
     * 检查当前播放位置是否在某个空降片段内
     * @param segments 片段列表
     * @param currentPositionMs 当前播放位置（毫秒）
     * @return 匹配的片段，没有则返回 null
     */
    fun findSegmentAtPosition(
        segments: List<SponsorSegment>,
        currentPositionMs: Long
    ): SponsorSegment? {
        val currentSeconds = currentPositionMs / 1000f
        return segments.find { segment ->
            currentSeconds >= segment.startTime && currentSeconds < segment.endTime - 0.5f
        }
    }
    
    /**
     * 获取下一个即将到来的空降片段
     * @param segments 片段列表
     * @param currentPositionMs 当前播放位置（毫秒）
     * @param lookAheadMs 提前多少毫秒提示
     * @return 即将到来的片段，没有则返回 null
     */
    fun findUpcomingSegment(
        segments: List<SponsorSegment>,
        currentPositionMs: Long,
        lookAheadMs: Long = 2000
    ): SponsorSegment? {
        val currentSeconds = currentPositionMs / 1000f
        val lookAheadSeconds = lookAheadMs / 1000f
        
        return segments.find { segment ->
            val timeToStart = segment.startTime - currentSeconds
            timeToStart > 0 && timeToStart <= lookAheadSeconds
        }
    }
}
