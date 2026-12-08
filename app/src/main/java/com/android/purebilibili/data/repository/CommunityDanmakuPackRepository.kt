package com.android.purebilibili.data.repository

import com.android.purebilibili.BuildConfig
import com.android.purebilibili.R
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.buildAppDns
import com.android.purebilibili.core.util.localizedString
import com.android.purebilibili.feature.video.danmaku.COMMUNITY_DANMAKU_PACK_BASE_URL
import com.android.purebilibili.feature.video.danmaku.CommunityDanmakuPack
import com.android.purebilibili.feature.video.danmaku.CommunityDanmakuPackPage
import com.android.purebilibili.feature.video.danmaku.CommunityDanmakuSort
import com.android.purebilibili.feature.video.danmaku.parseCommunityDanmakuPackJson
import com.android.purebilibili.feature.video.danmaku.parseCommunityDanmakuPackPageJson
import com.android.purebilibili.feature.video.danmaku.parseCommunityDanmakuTagsJson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 社区弹幕屏蔽词包仓库（对接公开只读分享站点 harrynull.tech/bilibili/）。
 * 使用不带任何 B 站鉴权头/Cookie 的独立 OkHttpClient，确保账号凭证不会外泄。
 */
object CommunityDanmakuPackRepository {

    private data class ShareListKey(
        val page: Int,
        val tag: String,
        val sort: CommunityDanmakuSort,
    )

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dispatcher(NetworkModule.okHttpClient.dispatcher)
            .connectionPool(NetworkModule.okHttpClient.connectionPool)
            .dns(buildAppDns())
            .proxySelector(NetworkModule.buildAppProxySelector())
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "BiliPai/${BuildConfig.VERSION_NAME}")
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    private val tagsCache = OnDemandRequestCache<Unit, Result<List<String>>>(
        maxEntries = 1,
        maxAgeMs = 10 * 60_000L,
        canCache = { it.isSuccess },
    )

    private val shareListCache = OnDemandRequestCache<ShareListKey, Result<CommunityDanmakuPackPage>>(
        maxEntries = 24,
        maxAgeMs = 2 * 60_000L,
        canCache = { it.isSuccess },
    )

    private val packDetailCache = OnDemandRequestCache<String, Result<CommunityDanmakuPack>>(
        maxEntries = 48,
        maxAgeMs = 5 * 60_000L,
        canCache = { it.isSuccess },
    )

    suspend fun getTags(): Result<List<String>> = tagsCache.getOrLoad(Unit) {
        fetchJson("$COMMUNITY_DANMAKU_PACK_BASE_URL/tags").mapCatching(::parseCommunityDanmakuTagsJson)
    }

    suspend fun getShareList(
        page: Int,
        tag: String = "",
        sort: CommunityDanmakuSort = CommunityDanmakuSort.USAGE,
    ): Result<CommunityDanmakuPackPage> {
        val safePage = page.coerceAtLeast(1)
        val normalizedTag = tag.trim()
        return shareListCache.getOrLoad(ShareListKey(safePage, normalizedTag, sort)) {
            val url = "$COMMUNITY_DANMAKU_PACK_BASE_URL/sharelist".toHttpUrl().newBuilder()
                .addQueryParameter("page", safePage.toString())
                .addQueryParameter("filter", normalizedTag)
                .addQueryParameter("sort", sort.apiValue)
                .addQueryParameter("dir", "desc")
                .build()
                .toString()
            fetchJson(url).mapCatching(::parseCommunityDanmakuPackPageJson)
        }
    }

    suspend fun getPackDetail(packId: String): Result<CommunityDanmakuPack> {
        val normalizedId = packId.trim()
        if (normalizedId.isEmpty()) {
            return Result.failure(
                IllegalArgumentException(localizedString(R.string.vp_dm_community_link_invalid, "请输入有效的词包链接或 ID")),
            )
        }
        return packDetailCache.getOrLoad(normalizedId) {
            val url = "$COMMUNITY_DANMAKU_PACK_BASE_URL/list".toHttpUrl().newBuilder()
                .addQueryParameter("id", normalizedId)
                .build()
                .toString()
            fetchJson(url).mapCatching { raw ->
                parseCommunityDanmakuPackJson(raw)
                    ?: throw IOException(localizedString(R.string.vp_dm_community_pack_not_found, "未找到该弹幕屏蔽词包"))
            }
        }
    }

    private suspend fun fetchJson(url: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).awaitResponse().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException(
                            localizedString(
                                R.string.vp_dm_community_http_error_fmt,
                                "请求失败 (HTTP ${response.code})",
                                response.code,
                            ),
                        ),
                    )
                }
                if (body.isBlank()) {
                    return@withContext Result.failure(
                        IOException(localizedString(R.string.vp_dm_community_empty_response, "返回内容为空")),
                    )
                }
                Result.success(body)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

private suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (continuation.isActive) continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response) { _, resource, _ -> resource.close() }
        }
    })
}
