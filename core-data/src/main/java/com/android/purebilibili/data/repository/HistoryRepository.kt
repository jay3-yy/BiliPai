package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.AccountCookieSession
import com.android.purebilibili.core.network.AccountCookieStore
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.purposeAccount
import com.android.purebilibili.core.store.AccountPurpose
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.AccountSessionStore
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.HistoryData
import com.android.purebilibili.data.model.response.HistoryCursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.android.purebilibili.data.core.R
import com.android.purebilibili.core.util.coreDataLocalizedString

/**
 * 历史记录数据结果（包含列表和游标）
 */
data class HistoryResult(
    val list: List<HistoryData>,
    val cursor: HistoryCursor?
)

data class HistoryCursorQuery(
    val max: Long?,
    val viewAt: Long?,
    val business: String?
)

data class WatchHistoryAccountScope internal constructor(
    val purposeMid: Long?,
    val mainAccount: AccountSessionIdentity?,
)

fun watchHistoryAccountScope(): WatchHistoryAccountScope {
    val purposeMid = NetworkModule.appContext?.let {
        AccountSessionStore.getPurposeAccountMid(it, AccountPurpose.WATCH_HISTORY)
    }
    return WatchHistoryAccountScope(
        purposeMid = purposeMid,
        mainAccount = if (purposeMid == null) TokenManager.accountIdentity.value else null,
    )
}

fun resolveHistoryCursorQuery(
    max: Long,
    viewAt: Long,
    business: String?
): HistoryCursorQuery {
    val normalizedBusiness = business?.trim()?.takeIf { it.isNotEmpty() }
    val hasCursor = max > 0L || viewAt > 0L || normalizedBusiness != null
    if (!hasCursor) {
        return HistoryCursorQuery(
            max = null,
            viewAt = null,
            business = null
        )
    }
    return HistoryCursorQuery(
        max = max.takeIf { it > 0L },
        viewAt = viewAt.takeIf { it > 0L },
        business = normalizedBusiness
    )
}

object HistoryRepository {
    private val api = NetworkModule.api
    private data class PlaybackHistoryKey(
        val sessionStorageKey: String,
        val bvid: String,
        val cid: Long,
    )
    private val playbackHistoryRequests = OnDemandRequestCache<PlaybackHistoryKey, Result<com.android.purebilibili.data.model.response.PlayerInfoData>>(
        maxEntries = 4,
        maxAgeMs = 0L,
    )
    private data class HistoryPageKey(
        val sessionStorageKey: String,
        val pageSize: Int,
        val cursor: HistoryCursorQuery,
        val type: String?,
    )
    private val historyPageRequests = OnDemandRequestCache<HistoryPageKey, com.android.purebilibili.data.model.response.HistoryResponse>(
        maxEntries = 4,
        maxAgeMs = 0L,
    )

    /** 进度使用观看记录账号实时读取，不复用取流账号或播放地址缓存。 */
    suspend fun getPlaybackHistory(bvid: String, cid: Long): Result<com.android.purebilibili.data.model.response.PlayerInfoData> =
        withContext(Dispatchers.IO) {
            try {
                val account = com.android.purebilibili.core.network.purposeAccount(com.android.purebilibili.core.store.AccountPurpose.WATCH_HISTORY)
                val session = account?.let(com.android.purebilibili.core.network.AccountCookieSession::from)
                    ?: com.android.purebilibili.core.network.AccountCookieSession.main()
                if (session.sessData.isBlank()) {
                    return@withContext Result.success(com.android.purebilibili.data.model.response.PlayerInfoData())
                }
                val normalizedBvid = bvid.trim()
                val key = PlaybackHistoryKey(session.storageKey, normalizedBvid, cid)
                playbackHistoryRequests.getOrLoad(key) {
                    dataRequest {
                        val keys = com.android.purebilibili.core.network.WbiKeyManager.getWbiKeys().getOrThrow()
                        val params = com.android.purebilibili.core.network.WbiUtils.sign(
                            mapOf("bvid" to normalizedBvid, "cid" to cid.toString()), keys.first, keys.second,
                        )
                        val response = api.getPlaybackHistory(params, session)
                        if (response.code != 0) throw ContentRequestException(response.code, response.message)
                        response.data ?: error(coreDataLocalizedString(R.string.cd_hist_empty, "播放历史信息为空"))
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * 获取历史记录列表（支持游标分页）
     * @param ps 每页数量
     * @param max 游标: 上一页最后一条的 oid (首次请求传 0)
     * @param viewAt 游标: 上一页最后一条的 view_at (首次请求传 0)
     */
    suspend fun getHistoryList(
        ps: Int = 30,
        max: Long = 0,
        viewAt: Long = 0,
        business: String? = null,
        type: String? = null,
        session: AccountCookieSession? = null,
    ): Result<HistoryResult> {
        return withContext(Dispatchers.IO) {
            try {
                val cursorQuery = resolveHistoryCursorQuery(
                    max = max,
                    viewAt = viewAt,
                    business = business
                )
                val typeQuery = type?.trim()?.takeIf { it.isNotEmpty() && !it.equals("all", ignoreCase = true) }
                com.android.purebilibili.core.network.CoreDataLog.d(
                    "HistoryRepo",
                    "🔴 Fetching history: ps=$ps, max=${cursorQuery.max}, viewAt=${cursorQuery.viewAt}, business=${cursorQuery.business}, type=$typeQuery"
                )
                suspend fun fetchPage() = api.getHistoryList(
                    ps = ps,
                    max = cursorQuery.max,
                    viewAt = cursorQuery.viewAt,
                    business = cursorQuery.business,
                    type = typeQuery,
                    session = session,
                    cacheControl = session?.let { okhttp3.CacheControl.FORCE_NETWORK.toString() },
                )
                val response = if (session == null) {
                    fetchPage()
                } else {
                    historyPageRequests.getOrLoad(
                        HistoryPageKey(session.storageKey, ps, cursorQuery, typeQuery),
                        ::fetchPage,
                    )
                }
                com.android.purebilibili.core.network.CoreDataLog.d("HistoryRepo", "🔴 Response code=${response.code}, items=${response.data?.list?.size ?: 0}")
                
                if (response.code == 0) {
                    val list = response.data?.list ?: emptyList()
                    val cursor = response.data?.cursor
                    com.android.purebilibili.core.network.CoreDataLog.d(
                        "HistoryRepo",
                        "🔴 Cursor: max=${cursor?.max}, view_at=${cursor?.view_at}, business=${cursor?.business}"
                    )
                    Result.success(HistoryResult(list, cursor))
                } else {
                    Result.failure(Exception(response.message))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.e("HistoryRepo", " Error: ${e.message}")
                Result.failure(e)
            }
        }
    }

    suspend fun searchHistory(page: Int, keyword: String): Result<HistoryResult> =
        withContext(Dispatchers.IO) {
            try {
                val response = api.searchHistory(page = page, keyword = keyword.trim())
                if (response.code == 0) {
                    Result.success(
                        HistoryResult(
                            list = response.data?.list.orEmpty(),
                            cursor = response.data?.cursor,
                        )
                    )
                } else {
                    Result.failure(ContentRequestException(response.code, response.message))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(e)
            }
        }

    suspend fun deleteHistoryItem(
        kid: String,
        csrf: String
    ): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = api.deleteHistoryItem(kid = kid, csrf = csrf)
                if (response.code == 0) {
                    Result.success(Unit)
                } else {
                    Result.failure(ContentRequestException(response.code, response.message))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(e)
            }
        }
    }

    suspend fun clearHistory(csrf: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = api.clearHistory(csrf = csrf)
                if (response.code == 0) {
                    Result.success(Unit)
                } else {
                    Result.failure(ContentRequestException(response.code, response.message))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(e)
            }
        }
    }

    suspend fun getHistoryPaused(): Result<Boolean> {
        return withContext(Dispatchers.IO) {
            try {
                val response = api.getHistoryShadow()
                if (response.code == 0) {
                    Result.success(response.data)
                } else {
                    Result.failure(ContentRequestException(response.code, response.message))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(e)
            }
        }
    }

    suspend fun reportPlayback(
        bvid: String, cid: Long, playedTime: Long = 0, realPlayedTime: Long = playedTime,
        startTsSec: Long = System.currentTimeMillis() / 1000L, aid: Long = 0,
        epid: Long = 0, sid: Long = 0, videoType: Int = 3, subType: Int? = null,
        videoDurationSec: Long = 0L, lastProgressSec: Long = 0L,
        maxProgressSec: Long = 0L, session: String = "",
        isAudioPlay: Boolean = false,
    ): Result<Unit> = dataRequest {
        val context = com.android.purebilibili.core.network.NetworkModule.appContext
        if (context != null && com.android.purebilibili.core.network.CoreNetworkRuntime.config.isPrivacyModeEnabled(context)) return@dataRequest
        // 官方客户端心跳（appkey+ts+sign 签名）。
        val fields = buildPlaybackHeartbeatFields(
            aid = aid, cid = cid,
            mid = com.android.purebilibili.core.store.TokenManager.midCache,
            positionSec = lastProgressSec.takeIf { it > 0L } ?: playedTime,
            actualPlayedSec = realPlayedTime,
            startTsSec = startTsSec, epid = epid, sid = sid,
            videoType = videoType, subType = subType,
            videoDurationSec = videoDurationSec, maxProgressSec = maxProgressSec,
            session = session,
            csrf = com.android.purebilibili.core.store.TokenManager.csrfCache.orEmpty(),
            isAudioPlay = isAudioPlay,
        )
        val ts = com.android.purebilibili.core.network.AppSignUtils.getTimestamp()
        val signed = com.android.purebilibili.core.network.AppSignUtils.signForAndroidApi(
            fields + mapOf(
                "appkey" to com.android.purebilibili.core.network.AppSignUtils.ANDROID_APP_KEY,
                "ts" to ts.toString(),
            )
        )
        val response = api.reportHeartbeat(signed)
        com.android.purebilibili.core.util.CoreLogger.d(
            "Heartbeat",
            "mobile response code=${response.code} msg=${response.message} bvid=$bvid cid=$cid",
        )
        if (response.code != 0) throw ContentRequestException(response.code, response.message)
    }

    /**
     * 上报视频观看进度。推荐系统判断「已看过」靠的是这个接口，
     * 而不是 click-interface 那套心跳（官方客户端已不再请求它）。
     */
    suspend fun reportVideoProgress(
        aid: Long,
        cid: Long,
        progressMs: Long,
        durationMs: Long,
        startTsSec: Long,
        scene: String = "front",
        expectedAccount: WatchHistoryAccountScope? = null,
    ): Result<Unit> = dataRequest {
        val context = com.android.purebilibili.core.network.NetworkModule.appContext
        if (context != null && com.android.purebilibili.core.network.CoreNetworkRuntime.config.isPrivacyModeEnabled(context)) return@dataRequest
        val session = expectedAccount?.let { expected ->
            if (watchHistoryAccountScope() != expected) return@dataRequest
            val resolved = if (expected.purposeMid == null) {
                AccountCookieSession.main()
            } else {
                purposeAccount(AccountPurpose.WATCH_HISTORY)
                    ?.takeIf { it.mid == expected.purposeMid }
                    ?.let { AccountCookieSession.from(it) }
                    ?: return@dataRequest
            }
            if (watchHistoryAccountScope() != expected || resolved.sessData.isBlank()) return@dataRequest
            resolved
        }
        val csrf = if (session == null) {
            TokenManager.csrfCache.orEmpty()
        } else {
            AccountCookieStore.read(context, session)["bili_jct"].orEmpty()
        }
        val fields = buildVideoHistoryReportFields(
            aid = aid,
            cid = cid,
            progressMs = progressMs,
            durationMs = durationMs,
            startTsSec = startTsSec,
            deviceTsSec = System.currentTimeMillis() / 1000L,
            csrf = csrf,
            scene = scene,
        )
        if (fields == null) return@dataRequest
        val response = api.reportHistory(fields, session)
        com.android.purebilibili.core.util.CoreLogger.d("HistoryReport",
            "response code=${response.code} msg=${response.message} aid=$aid cid=$cid",
        )
        if (response.code != 0) throw ContentRequestException(response.code, response.message)
    }

    suspend fun reportArticleView(articleId: Long): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val context = com.android.purebilibili.core.network.NetworkModule.appContext
                if (
                    context != null &&
                    com.android.purebilibili.core.network.CoreNetworkRuntime.config.isPrivacyModeEnabled(context)
                ) {
                    return@withContext Result.success(Unit)
                }
                val fields = buildArticleHistoryReportFields(
                    articleId = articleId,
                    csrf = com.android.purebilibili.core.store.TokenManager.csrfCache.orEmpty()
                ) ?: return@withContext Result.success(Unit)
                val response = api.reportHistory(fields)
                if (response.code == 0) {
                    Result.success(Unit)
                } else {
                    Result.failure(ContentRequestException(response.code, response.message))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(e)
            }
        }
    }

    suspend fun setHistoryPaused(
        paused: Boolean,
        csrf: String
    ): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val response = api.setHistoryShadow(shadowSwitch = paused, csrf = csrf)
                if (response.code == 0) {
                    Result.success(Unit)
                } else {
                    Result.failure(ContentRequestException(response.code, response.message))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Result.failure(e)
            }
        }
    }
}
