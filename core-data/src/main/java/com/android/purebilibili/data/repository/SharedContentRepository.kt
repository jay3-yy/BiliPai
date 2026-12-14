package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.WbiKeyManager
import com.android.purebilibili.core.network.WbiUtils
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.RecommendResponse
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.model.response.UgcEpisode
import com.android.purebilibili.data.model.response.resolveCollectionEpisodeAccessLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.android.purebilibili.data.core.R
import com.android.purebilibili.core.util.coreDataLocalizedString

class ContentRedirectException(val url: String) : Exception(coreDataLocalizedString(R.string.cd_open_in_bangumi, "该内容应在番剧详情页打开"))

class ContentRequestException(val code: Int, message: String) : Exception(
    when (code) {
        -101 -> coreDataLocalizedString(R.string.cd_sess_expired, "登录已失效，请重新扫码登录")
        -403 -> message.ifBlank { coreDataLocalizedString(R.string.cd_no_access, "当前账号没有访问权限") }
        -404 -> coreDataLocalizedString(R.string.cd_content_deleted, "内容不存在或已被删除")
        -412 -> coreDataLocalizedString(R.string.cd_req_throttled, "请求暂时受限，请稍后重试")
        else -> message.ifBlank { coreDataLocalizedString(R.string.cd_req_fail_code_fmt, "请求失败（$code）", code) }
    },
) {
    val apiMessage: String = message
}

/** Shared calls used by both frontends; mobile retains its feed merge/filter policies. */
object SharedContentRepository {
    private val collectionAccessRequests = Semaphore(3)

    /** 仅展示缺少角标的条目时查询，复用详情缓存和请求合并，不批量预取整个合集。 */
    suspend fun collectionEpisodeAccessLabel(episode: UgcEpisode): String? {
        episode.accessLabel?.let { return it }
        if (episode.bvid.isBlank() && episode.aid <= 0) return null
        return collectionAccessRequests.withPermit {
            val info = detail(episode.bvid, episode.aid).getOrNull()
            resolveCollectionEpisodeAccessLabel(episode, info)
        }
    }

    private data class DetailKey(val accountScope: String, val bvid: String, val aid: Long)
    private val detailCache = OnDemandRequestCache<DetailKey, Result<ViewInfo>>(
        maxEntries = 48,
        maxAgeMs = 120_000L,
        canCache = { it.isSuccess }
    )
    suspend fun recommendationResponse(signedParams: Map<String, String>): RecommendResponse =
        NetworkModule.api.getRecommendParams(signedParams)

    suspend fun recommendations(page: Int): Result<List<VideoItem>> = dataRequest {
        val keys = WbiKeyManager.getWbiKeys().getOrThrow()
        val params = mapOf(
            "ps" to "20", "fresh_idx" to page.coerceAtLeast(1).toString(),
            "fresh_idx_1h" to page.coerceAtLeast(1).toString(), "feed_version" to "V8",
            "fresh_type" to "3", "homepage_ver" to "1", "web_location" to "1430650",
        )
        val response = recommendationResponse(WbiUtils.sign(params, keys.first, keys.second))
        if (response.code != 0) throw ContentRequestException(response.code, response.message)
        response.data?.item.orEmpty()
            .filter { it.goto == "av" || it.goto.isNullOrBlank() }
            .map { it.toVideoItem() }
            .filter { it.bvid.isNotBlank() || it.aid > 0L }
    }

    suspend fun detail(bvid: String, aid: Long = 0, requestedCid: Long = 0): Result<ViewInfo> = dataRequest {
        val lookup = resolveVideoInfoLookupInput(bvid, aid) ?: error(coreDataLocalizedString(R.string.cd_bad_bvid, "无效的视频标识"))
        TokenManager.awaitRestore()
        val accountScope = videoMetadataAccountScope()
        val key = DetailKey(accountScope, lookup.bvid, lookup.aid)
        val info = detailCache.getOrLoad(key) {
            dataRequest {
                val response = if (lookup.bvid.isNotEmpty()) NetworkModule.api.getVideoInfo(lookup.bvid)
                else NetworkModule.api.getVideoInfoByAid(lookup.aid)
                if (response.code != 0) throw ContentRequestException(response.code, response.message)
                check(accountScope == videoMetadataAccountScope()) { coreDataLocalizedString(R.string.cd_acct_sw_reload, "账号已切换，请重新加载") }
                response.data ?: error(coreDataLocalizedString(R.string.cd_video_det_empty, "视频详情为空"))
            }
        }.getOrThrow()
        check(accountScope == videoMetadataAccountScope()) { coreDataLocalizedString(R.string.cd_acct_sw_reload, "账号已切换，请重新加载") }
        info.redirectUrl?.takeIf { it.isNotBlank() }?.let { throw ContentRedirectException(it) }
        val cid = resolveRequestedVideoCid(requestedCid, info.cid, info.pages)
        check(cid > 0) { coreDataLocalizedString(R.string.cd_no_playable_part, "未找到可播放的分 P") }
        info.copy(cid = cid)
    }

    fun cachedDetailInfo(bvid: String, aid: Long = 0L): ViewInfo? {
        val lookup = resolveVideoInfoLookupInput(bvid, aid) ?: return null
        return detailCache.peek(DetailKey(videoMetadataAccountScope(), lookup.bvid, lookup.aid))
            ?.getOrNull()
    }

    fun cachedDetailCid(bvid: String, aid: Long = 0L): Long =
        cachedDetailInfo(bvid, aid)?.cid?.coerceAtLeast(0L) ?: 0L

    fun invalidateDetail(bvid: String, aid: Long = 0L) {
        val lookup = resolveVideoInfoLookupInput(bvid, aid) ?: return
        detailCache.invalidate(DetailKey(videoMetadataAccountScope(), lookup.bvid, lookup.aid))
    }

    /** 仅独立纯听进程使用。与播放队列保留的上一首、当前、下一首对应。 */
    fun limitDetailsForAudioProcess() {
        detailCache.limitCompletedEntries(3)
    }

    fun clearDetailCache() {
        detailCache.clearCompleted()
    }
}

internal suspend fun <T> dataRequest(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
    try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }
}
