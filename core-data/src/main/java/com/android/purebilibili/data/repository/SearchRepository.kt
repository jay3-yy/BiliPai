package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.AppSignUtils
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.network.WbiKeyManager
import com.android.purebilibili.core.network.WbiUtils
import com.android.purebilibili.core.network.grpc.BiliGrpcClient
import com.android.purebilibili.core.network.grpc.SearchGrpcApi
import com.android.purebilibili.core.store.AccountPurpose
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.HotItem
import com.android.purebilibili.data.model.response.SearchDefaultData
import com.android.purebilibili.data.model.response.SearchArticleItem
import com.android.purebilibili.data.model.response.SearchCorrectionTip
import com.android.purebilibili.data.model.response.SearchLiveUserItem
import com.android.purebilibili.data.model.response.SearchPhotoItem
import com.android.purebilibili.data.model.response.SearchRelatedQuery
import com.android.purebilibili.data.model.response.SearchSuggestItem
import com.android.purebilibili.data.model.response.SearchSuggestItemType
import com.android.purebilibili.data.model.response.SearchSuggestPreIcon
import com.android.purebilibili.data.model.response.SearchSuggestTag
import com.android.purebilibili.data.model.response.SearchTopicItem
import com.android.purebilibili.data.model.response.SearchType
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.model.response.SearchUpItem
import com.android.purebilibili.data.model.response.LiveRoomSearchItem
import com.android.purebilibili.data.model.response.SearchVideoItem
import com.android.purebilibili.data.model.response.cleanSearchText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import com.android.purebilibili.data.core.R
import com.android.purebilibili.core.util.coreDataLocalizedString

data class SearchTrendingBundle(
    val pinnedItems: List<HotItem> = emptyList(),
    val items: List<HotItem> = emptyList()
) {
    val allItems: List<HotItem>
        get() = pinnedItems + items
}

data class SearchAllResults(
    val videos: List<VideoItem> = emptyList(),
    val ups: List<SearchUpItem> = emptyList(),
    val bangumi: List<com.android.purebilibili.data.model.response.BangumiSearchItem> = emptyList(),
    val matches: List<com.android.purebilibili.data.model.response.MatchContestInfo> = emptyList(),
    val pageInfo: SearchRepository.SearchPageInfo,
    val navCounts: Map<SearchType, Int> = emptyMap(),
    val relatedQueries: List<SearchRelatedQuery> = emptyList(),
    val correctionTip: SearchCorrectionTip? = null,
    val extraWords: List<String> = emptyList(),
)

internal fun buildSearchRecommendParams(
    accessToken: String?,
    accessTokenPlatform: String,
    timestampSeconds: Long
): Map<String, String> {
    val params = linkedMapOf(
        "build" to "8430300",
        "channel" to "master",
        "version" to "8.43.0",
        "c_locale" to "zh_CN",
        "mobi_app" to "android",
        "platform" to "android",
        "s_locale" to "zh_CN",
        "from" to "2",
        "ts" to timestampSeconds.toString()
    )
    accessToken?.takeIf { it.isNotBlank() }?.let { params["access_key"] = it }
    return if (!accessToken.isNullOrBlank() &&
        accessTokenPlatform == TokenManager.ACCESS_TOKEN_PLATFORM_TV
    ) {
        AppSignUtils.signForTvApi(params)
    } else {
        AppSignUtils.signForAndroidHdLogin(params)
    }
}

object SearchRepository {
    private val api = NetworkModule.searchApi
    private val searchJson = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val navApi = NetworkModule.api
    private val WBI_INVALID_CODES = setOf(-352, -403, -412)

    //  [新增] 搜索分页信息
    data class SearchPageInfo(
        val currentPage: Int,
        val totalPages: Int,
        val totalResults: Int,
        val hasMore: Boolean,
        val nextCursor: String? = null,
        val fromGrpc: Boolean = false,
    )

    private fun createPageInfo(
        requestedPage: Int,
        responsePage: Int,
        totalPages: Int,
        totalResults: Int,
        fallbackResultCount: Int,
        pageSize: Int
    ): SearchPageInfo = resolveVideoSearchPageInfo(
        requestedPage = requestedPage,
        responsePage = responsePage,
        totalPages = totalPages,
        totalResults = totalResults,
        pageSize = pageSize,
        resultCount = fallbackResultCount
    )

    private fun searchTypeParams(
        keyword: String,
        searchType: String,
        page: Int,
        extra: Map<String, String> = emptyMap()
    ): MutableMap<String, String> {
        return mutableMapOf(
            "keyword" to keyword,
            "search_type" to searchType,
            "page" to page.toString(),
            "page_size" to "30",
            "platform" to "pc",
            "web_location" to "1430654"
        ).apply { putAll(extra) }
    }

    /** 综合页按站点 search/all/v2 返回的分类结构，优先展示视频、UP 主和番剧。 */
    suspend fun searchAll(keyword: String, page: Int = 1): Result<SearchAllResults> = withContext(Dispatchers.IO) {
        try {
            val baseParams = mapOf(
                "keyword" to keyword,
                "search_type" to "all",
                "page" to page.toString(),
                "page_size" to "20",
                "platform" to "pc",
                "web_location" to "1430654"
            )
            val response = withWbiRetry(baseParams, { api.searchAll(it) }, { it.code })
            if (response.code != 0) {
                return@withContext Result.failure(createSearchError(response.code, response.message))
            }
            requireSearchPayload(response.data != null, response.data?.v_voucher)
            val categories = response.data?.result.orEmpty()
            val videos = categories.firstOrNull { it.result_type == "video" }
                ?.data.orEmpty()
                .mapNotNull { runCatching { searchJson.decodeFromJsonElement<SearchVideoItem>(it).toVideoItem() }.getOrNull() }
            // 综合页只展示接口返回的用户卡片，不从用户分类追加匹配项。
            val ups = categories.filter { it.result_type == "bili_user" }
                .flatMap { it.data.orEmpty() }
                .map { searchJson.decodeFromJsonElement<SearchUpItem>(it).cleanupFields() }
            val bangumi = categories.filter { it.result_type == "media_bangumi" || it.result_type == "media_ft" }
                .flatMap { it.data.orEmpty() }
                .mapNotNull { runCatching { searchJson.decodeFromJsonElement<com.android.purebilibili.data.model.response.BangumiSearchItem>(it) }.getOrNull() }
                .map { item ->
                    item.copy(
                        title = com.android.purebilibili.data.model.response.cleanSearchText(item.title),
                        cover = com.android.purebilibili.data.model.response.normalizeSearchImageUrl(item.cover)
                    )
                }
            // 综合搜索读取首个赛事块中的全部比赛，页面将首场置顶、其余保留在 UP 主后。
            val matches = categories.firstOrNull { it.result_type == "esports" }
                ?.data.orEmpty()
                .firstOrNull()
                ?.let { element ->
                    runCatching {
                        searchJson.decodeFromJsonElement<com.android.purebilibili.data.model.response.SearchEsportsBlock>(element)
                    }.getOrNull()?.contest.orEmpty()
                }
                .orEmpty()
            val pageInfo = createPageInfo(
                requestedPage = page,
                responsePage = response.data?.page ?: page,
                totalPages = response.data?.numPages ?: 0,
                totalResults = response.data?.numResults ?: videos.size + ups.size + bangumi.size + matches.size,
                fallbackResultCount = videos.size + ups.size + bangumi.size + matches.size,
                pageSize = response.data?.pagesize ?: 20
            )
            val navCounts = buildMap<SearchType, Int> {
                val infoMap = response.data?.pageinfo.orEmpty()
                infoMap["media_bangumi"]?.numResults?.takeIf { it >= 0 }?.let { put(SearchType.BANGUMI, it) }
                infoMap["media_ft"]?.numResults?.takeIf { it >= 0 }?.let { put(SearchType.MEDIA_FT, it) }
                infoMap["live_room"]?.numResults?.takeIf { it >= 0 }?.let { put(SearchType.LIVE, it) }
                infoMap["bili_user"]?.numResults?.takeIf { it >= 0 }?.let { put(SearchType.UP, it) }
                infoMap["article"]?.numResults?.takeIf { it >= 0 }?.let { put(SearchType.ARTICLE, it) }
            }
            Result.success(
                SearchAllResults(
                    videos = videos,
                    ups = ups,
                    bangumi = bangumi,
                    matches = matches,
                    pageInfo = pageInfo,
                    navCounts = navCounts,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    //  视频搜索 - 支持排序、时长/分区/发布时间过滤和分页
    suspend fun search(
        keyword: String,
        order: SearchOrder = SearchOrder.TOTALRANK,
        duration: SearchDuration = SearchDuration.ALL,
        tids: Int = 0,
        page: Int = 1,
        pubBegin: Long? = null,
        pubEnd: Long? = null
    ): Result<Pair<List<VideoItem>, SearchPageInfo>> = withContext(Dispatchers.IO) {
        try {
            val params = mutableMapOf(
                "keyword" to keyword,
                "search_type" to "video",
                "order" to order.value,
                "duration" to duration.value.toString(),
                "page" to page.toString(),
                "page_size" to "30",
                "platform" to "pc",
                "web_location" to "1430654"
            )
            if (tids != 0) {
                params["tids"] = tids.toString()
            }
            if (pubBegin != null) {
                params["pubtime_begin_s"] = pubBegin.toString()
            }
            if (pubEnd != null) {
                params["pubtime_end_s"] = pubEnd.toString()
            }

            com.android.purebilibili.core.network.CoreDataLog.d(
                "SearchRepo",
                " search(video): keyword=$keyword, order=${order.value}, duration=${duration.value}, tids=$tids, pubBegin=$pubBegin, pubEnd=$pubEnd, page=$page"
            )

            val response = withWbiRetry(params, { api.search(it) }, { it.code })
            if (response.code != 0) {
                return@withContext Result.failure(createSearchError(response.code, response.message))
            }
            requireSearchPayload(response.data != null, response.data?.v_voucher)

            val videoList = response.data?.result
                ?.map { it.toVideoItem() }
                ?: emptyList()
            val pageInfo = resolveVideoSearchPageInfo(
                requestedPage = page,
                responsePage = response.data?.page ?: page,
                totalPages = response.data?.numPages ?: 0,
                totalResults = response.data?.numResults ?: videoList.size,
                pageSize = response.data?.pagesize ?: 20,
                resultCount = videoList.size
            )
            
            com.android.purebilibili.core.network.CoreDataLog.d(
                "SearchRepo",
                " search(video) result: size=${videoList.size}, page=${pageInfo.currentPage}/${pageInfo.totalPages}, hasMore=${pageInfo.hasMore}"
            )

            Result.success(Pair(videoList, pageInfo))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            com.android.purebilibili.core.network.CoreDataLog.e("SearchRepo", "search(video) failed", e)
            Result.failure(e)
        }
    }

    suspend fun searchWithDurations(
        keyword: String,
        order: SearchOrder = SearchOrder.TOTALRANK,
        durations: Set<SearchDuration> = emptySet(),
        tids: Int = 0,
        page: Int = 1,
        pubBegin: Long? = null,
        pubEnd: Long? = null
    ): Result<Pair<List<VideoItem>, SearchPageInfo>> {
        val requests = resolveSearchDurationRequests(durations)
        if (requests.size == 1) {
            return search(
                keyword = keyword,
                order = order,
                duration = requests.single(),
                tids = tids,
                page = page,
                pubBegin = pubBegin,
                pubEnd = pubEnd
            )
        }

        val pages = coroutineScope {
            requests.map { duration ->
                async {
                    search(
                        keyword = keyword,
                        order = order,
                        duration = duration,
                        tids = tids,
                        page = page,
                        pubBegin = pubBegin,
                        pubEnd = pubEnd
                    )
                }
            }.awaitAll()
        }
        val successfulPages = mutableListOf<Pair<List<VideoItem>, SearchPageInfo>>()
        var firstFailure: Throwable? = null
        for (result in pages) {
            result.fold(
                onSuccess = { successfulPages += it },
                onFailure = { error ->
                    if (firstFailure == null) firstFailure = error
                }
            )
        }

        return if (successfulPages.isNotEmpty()) {
            Result.success(mergeSearchDurationResultPages(successfulPages))
        } else {
            Result.failure(firstFailure ?: IllegalStateException(coreDataLocalizedString(R.string.cd_srch_fail, "搜索失败")))
        }
    }

    /** 仅当持有 App access_token 或处于未登录游客态时走 gRPC；仅有 SESSDATA 时走 Web WBI 以保留登录个性化。 */
    private fun shouldPreferGrpcSearch(): Boolean {
        val snapshot = runCatching {
            BiliGrpcClient.snapshotAccountCredentials(
                includeAccount = true,
                accountPurpose = AccountPurpose.RECOMMENDATION,
            )
        }.getOrNull() ?: return true
        return !snapshot.accessToken.isNullOrBlank() || snapshot.sessData.isNullOrBlank()
    }

    /** 综合页优先走官方 App gRPC SearchAll（支持官方排序与游标分页），失败或 Web 独有排序自动回退 Web WBI。 */
    suspend fun searchAllPage(
        keyword: String,
        page: Int = 1,
        order: SearchOrder = SearchOrder.TOTALRANK,
        durations: Set<SearchDuration> = emptySet(),
        tids: Int = 0,
        pubBegin: Long? = null,
        pubEnd: Long? = null,
        cursor: String? = null,
        isOrgQuery: Boolean = false,
    ): Result<SearchAllResults> {
        val grpcSupportedOrder = order == SearchOrder.TOTALRANK ||
            order == SearchOrder.CLICK ||
            order == SearchOrder.PUBDATE ||
            order == SearchOrder.DM
        if (grpcSupportedOrder && shouldPreferGrpcSearch() && (page == 1 || !cursor.isNullOrBlank())) {
            try {
                val grpc = SearchGrpcApi.searchAll(
                    keyword = keyword,
                    order = order,
                    durations = durations,
                    tids = tids,
                    pubBegin = pubBegin,
                    pubEnd = pubEnd,
                    cursor = cursor.orEmpty(),
                    isOrgQuery = isOrgQuery,
                )
                val hasContent = grpc.videos.isNotEmpty() ||
                    grpc.ups.isNotEmpty() ||
                    grpc.bangumi.isNotEmpty() ||
                    grpc.correctionTip != null ||
                    grpc.relatedQueries.isNotEmpty() ||
                    grpc.hasMore
                if (hasContent || page > 1) {
                    val count = grpc.videos.size + grpc.ups.size + grpc.bangumi.size
                    return Result.success(
                        SearchAllResults(
                            videos = grpc.videos,
                            ups = grpc.ups,
                            bangumi = grpc.bangumi,
                            matches = emptyList(),
                            pageInfo = SearchPageInfo(
                                currentPage = page,
                                totalPages = if (grpc.hasMore) page + 1 else page,
                                totalResults = count,
                                hasMore = grpc.hasMore,
                                nextCursor = grpc.nextCursor.ifBlank { null },
                                fromGrpc = true,
                            ),
                            navCounts = grpc.navCounts,
                            relatedQueries = grpc.relatedQueries,
                            correctionTip = grpc.correctionTip,
                            extraWords = grpc.extraWords,
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                com.android.purebilibili.core.network.CoreDataLog.w(
                    "SearchRepo",
                    "gRPC searchAll failed, falling back to Web WBI: ${e.message}"
                )
            }
        }
        val hasVideoFilters = order != SearchOrder.TOTALRANK || durations.isNotEmpty() ||
            tids != 0 || pubBegin != null || pubEnd != null
        if (!hasVideoFilters && page == 1) return searchAll(keyword, page)

        return searchWithDurations(
            keyword = keyword,
            order = order,
            durations = durations,
            tids = tids,
            page = page,
            pubBegin = pubBegin,
            pubEnd = pubEnd,
        ).map { (videos, pageInfo) -> SearchAllResults(videos = videos, pageInfo = pageInfo) }
    }
    
    //  UP主 搜索
    suspend fun searchUp(
        keyword: String,
        page: Int = 1,
        order: SearchUpOrder = SearchUpOrder.DEFAULT,
        orderSort: SearchOrderSort = SearchOrderSort.DESC,
        userType: SearchUserType = SearchUserType.ALL,
        cursor: String? = null,
    ): Result<Pair<List<SearchUpItem>, SearchPageInfo>> = withContext(Dispatchers.IO) {
        if (shouldPreferGrpcSearch() && (page == 1 || !cursor.isNullOrBlank())) {
            try {
                val grpc = SearchGrpcApi.searchByType(
                    searchType = SearchType.UP,
                    keyword = keyword,
                    cursor = cursor.orEmpty(),
                    upOrder = order,
                    upOrderSort = orderSort,
                    upUserType = userType,
                )
                if (grpc.ups.isNotEmpty() || grpc.hasMore || page > 1) {
                    return@withContext Result.success(
                        grpc.ups to SearchPageInfo(
                            currentPage = page,
                            totalPages = maxOf(grpc.totalPages, if (grpc.hasMore) page + 1 else page),
                            totalResults = grpc.ups.size,
                            hasMore = grpc.hasMore,
                            nextCursor = grpc.nextCursor.ifBlank { null },
                            fromGrpc = true,
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                com.android.purebilibili.core.network.CoreDataLog.w(
                    "SearchRepo",
                    "gRPC searchUp failed, falling back to Web WBI: ${e.message}"
                )
            }
        }
        try {
            val params = searchTypeParams(
                keyword = keyword,
                searchType = "bili_user",
                page = page,
                extra = mapOf(
                    "order" to order.value,
                    "order_sort" to orderSort.value.toString(),
                    "user_type" to userType.value.toString()
                )
            )

            val response = withWbiRetry(params, { api.searchUp(it) }, { it.code })
            if (response.code != 0) {
                return@withContext Result.failure(createSearchError(response.code, response.message))
            }
            requireSearchPayload(response.data != null, response.data?.v_voucher)
            
            val upList = response.data?.result
                ?.map { it.cleanupFields() }
                ?: emptyList()

            val pageInfo = createPageInfo(
                requestedPage = page,
                responsePage = response.data?.page ?: page,
                totalPages = response.data?.numPages ?: 0,
                totalResults = response.data?.numResults ?: upList.size,
                fallbackResultCount = upList.size,
                pageSize = response.data?.pagesize ?: 0
            )
            
            com.android.purebilibili.core.network.CoreDataLog.d(
                "SearchRepo",
                " search(up): size=${upList.size}, page=${pageInfo.currentPage}/${pageInfo.totalPages}, hasMore=${pageInfo.hasMore}"
            )

            Result.success(Pair(upList, pageInfo))
        } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            e.printStackTrace()
            com.android.purebilibili.core.network.CoreDataLog.e("SearchRepo", "UP Search failed", e)
            Result.failure(e)
        }
    }

    // 默认搜索占位词
    suspend fun getDefaultSearchHint(): Result<SearchDefaultData> = withContext(Dispatchers.IO) {
        try {
            val signedParams = signWithWbi(emptyMap())
            val wbiResp = api.getDefaultSearch(signedParams)
            if (wbiResp.code == 0) {
                val hint = wbiResp.data
                if (hint != null && hint.keyword.isNotEmpty()) {
                    return@withContext Result.success(hint)
                }
            }

            val legacyResp = api.getDefaultSearchLegacy()
            if (legacyResp.code == 0) {
                val hint = legacyResp.data
                if (hint != null && hint.keyword.isNotEmpty()) {
                    return@withContext Result.success(hint)
                }
            }

            Result.failure(Exception(coreDataLocalizedString(R.string.cd_srch_def_fail, "获取默认搜索词失败")))
        } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(e)
        }
    }

    //  热搜榜单（BiliPai 同源）
    suspend fun getTrendingKeywords(limit: Int = 30): Result<SearchTrendingBundle> = withContext(Dispatchers.IO) {
        try {
            val wbiResponse = runCatching {
                api.getHotSearch(
                    signWithWbi(
                        mapOf("limit" to limit.toString())
                    )
                )
            }.getOrNull()
            if (wbiResponse?.code == 0) {
                val wbiItems = wbiResponse.data
                    ?.trending
                    ?.list
                    ?.filter { item -> item.keyword.isNotBlank() || item.show_name.isNotBlank() }
                    .orEmpty()
                if (wbiItems.isNotEmpty()) {
                    return@withContext Result.success(
                        SearchTrendingBundle(items = wbiItems.take(limit))
                    )
                }
            }

            val response = api.getTrendingList(limit)
            if (response.code != 0) {
                return@withContext Result.failure(createSearchError(response.code, response.message))
            }
            val pinnedItems = response.topList ?: response.data?.topList ?: emptyList()
            val items = response.list ?: response.data?.list ?: emptyList()
            Result.success(
                SearchTrendingBundle(
                    pinnedItems = pinnedItems,
                    items = items
                )
            )
        } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            e.printStackTrace()
            Result.failure(e)
        }
    }
    
    //  [新增] 番剧搜索
    suspend fun searchBangumi(
        keyword: String,
        page: Int = 1,
        cursor: String? = null,
    ): Result<Pair<List<com.android.purebilibili.data.model.response.BangumiSearchItem>, SearchPageInfo>> = withContext(Dispatchers.IO) {
        if (shouldPreferGrpcSearch() && (page == 1 || !cursor.isNullOrBlank())) {
            try {
                val grpc = SearchGrpcApi.searchByType(
                    searchType = SearchType.BANGUMI,
                    keyword = keyword,
                    cursor = cursor.orEmpty(),
                )
                if (grpc.bangumi.isNotEmpty() || grpc.hasMore || page > 1) {
                    return@withContext Result.success(
                        grpc.bangumi to SearchPageInfo(
                            currentPage = page,
                            totalPages = maxOf(grpc.totalPages, if (grpc.hasMore) page + 1 else page),
                            totalResults = grpc.bangumi.size,
                            hasMore = grpc.hasMore,
                            nextCursor = grpc.nextCursor.ifBlank { null },
                            fromGrpc = true,
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                com.android.purebilibili.core.network.CoreDataLog.w(
                    "SearchRepo",
                    "gRPC searchBangumi failed, falling back to Web WBI: ${e.message}"
                )
            }
        }
        try {
            val params = searchTypeParams(
                keyword = keyword,
                searchType = "media_bangumi",
                page = page
            )

            val response = withWbiRetry(params, { api.searchBangumi(it) }, { it.code })
            if (response.code != 0) {
                return@withContext Result.failure(createSearchError(response.code, response.message))
            }
            requireSearchPayload(response.data != null, response.data?.v_voucher)
            
            val bangumiList = response.data?.result?.map { item ->
                // 清理 HTML 标签
                item.copy(
                    title = com.android.purebilibili.data.model.response.cleanSearchText(item.title),
                    cover = com.android.purebilibili.data.model.response.normalizeSearchImageUrl(item.cover)
                )
            } ?: emptyList()
            
            val pageInfo = createPageInfo(
                requestedPage = page,
                responsePage = response.data?.page ?: page,
                totalPages = response.data?.numPages ?: 0,
                totalResults = response.data?.numResults ?: bangumiList.size,
                fallbackResultCount = bangumiList.size,
                pageSize = response.data?.pageSize ?: 0
            )
            
            com.android.purebilibili.core.network.CoreDataLog.d("SearchRepo", "🔍 Bangumi search result: ${bangumiList.size} items, page ${pageInfo.currentPage}/${pageInfo.totalPages}")

            Result.success(Pair(bangumiList, pageInfo))
        } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            e.printStackTrace()
            Result.failure(e)
        }
    }

    //  [新增] 影视搜索
    suspend fun searchMediaFt(
        keyword: String,
        page: Int = 1,
        cursor: String? = null,
    ): Result<Pair<List<com.android.purebilibili.data.model.response.BangumiSearchItem>, SearchPageInfo>> = withContext(Dispatchers.IO) {
        if (shouldPreferGrpcSearch() && (page == 1 || !cursor.isNullOrBlank())) {
            try {
                val grpc = SearchGrpcApi.searchByType(
                    searchType = SearchType.MEDIA_FT,
                    keyword = keyword,
                    cursor = cursor.orEmpty(),
                )
                if (grpc.bangumi.isNotEmpty() || grpc.hasMore || page > 1) {
                    return@withContext Result.success(
                        grpc.bangumi to SearchPageInfo(
                            currentPage = page,
                            totalPages = maxOf(grpc.totalPages, if (grpc.hasMore) page + 1 else page),
                            totalResults = grpc.bangumi.size,
                            hasMore = grpc.hasMore,
                            nextCursor = grpc.nextCursor.ifBlank { null },
                            fromGrpc = true,
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                com.android.purebilibili.core.network.CoreDataLog.w(
                    "SearchRepo",
                    "gRPC searchMediaFt failed, falling back to Web WBI: ${e.message}"
                )
            }
        }
        try {
            val params = searchTypeParams(
                keyword = keyword,
                searchType = "media_ft",
                page = page
            )

            val response = withWbiRetry(params, { api.searchMediaFt(it) }, { it.code })
            if (response.code != 0) {
                return@withContext Result.failure(createSearchError(response.code, response.message))
            }
            requireSearchPayload(response.data != null, response.data?.v_voucher)

            val resultList = response.data?.result?.map { item ->
                item.copy(
                    title = com.android.purebilibili.data.model.response.cleanSearchText(item.title),
                    cover = com.android.purebilibili.data.model.response.normalizeSearchImageUrl(item.cover)
                )
            } ?: emptyList()

            val pageInfo = createPageInfo(
                requestedPage = page,
                responsePage = response.data?.page ?: page,
                totalPages = response.data?.numPages ?: 0,
                totalResults = response.data?.numResults ?: resultList.size,
                fallbackResultCount = resultList.size,
                pageSize = response.data?.pageSize ?: 0
            )

            com.android.purebilibili.core.network.CoreDataLog.d(
                "SearchRepo",
                "🔍 MediaFT search result: ${resultList.size} items, page ${pageInfo.currentPage}/${pageInfo.totalPages}"
            )

            Result.success(Pair(resultList, pageInfo))
        } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            e.printStackTrace()
            Result.failure(e)
        }
    }
    
    //  [新增] 直播搜索
    suspend fun searchLive(
        keyword: String,
        page: Int = 1,
        order: SearchLiveOrder = SearchLiveOrder.ONLINE,
        cursor: String? = null,
    ): Result<Pair<List<LiveRoomSearchItem>, SearchPageInfo>> = withContext(Dispatchers.IO) {
        if (order == SearchLiveOrder.ONLINE && shouldPreferGrpcSearch() && (page == 1 || !cursor.isNullOrBlank())) {
            try {
                val grpc = SearchGrpcApi.searchByType(
                    searchType = SearchType.LIVE,
                    keyword = keyword,
                    cursor = cursor.orEmpty(),
                )
                if (grpc.liveRooms.isNotEmpty() || grpc.hasMore || page > 1) {
                    return@withContext Result.success(
                        grpc.liveRooms to SearchPageInfo(
                            currentPage = page,
                            totalPages = maxOf(grpc.totalPages, if (grpc.hasMore) page + 1 else page),
                            totalResults = grpc.liveRooms.size,
                            hasMore = grpc.hasMore,
                            nextCursor = grpc.nextCursor.ifBlank { null },
                            fromGrpc = true,
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                com.android.purebilibili.core.network.CoreDataLog.w(
                    "SearchRepo",
                    "gRPC searchLive failed, falling back to Web WBI: ${e.message}"
                )
            }
        }
        try {
            val params = searchTypeParams(
                keyword = keyword,
                searchType = "live_room",
                page = page,
                extra = mapOf("order" to order.value)
            )

            val response = withWbiRetry(params, { api.searchLive(it) }, { it.code })
            if (response.code != 0) {
                return@withContext Result.failure(createSearchError(response.code, response.message))
            }
            requireSearchPayload(response.data != null, response.data?.v_voucher)
            
            val liveList = response.data?.result?.map { it.cleanupFields() } ?: emptyList()
            
            val pageInfo = createPageInfo(
                requestedPage = page,
                responsePage = response.data?.page ?: page,
                totalPages = response.data?.numPages ?: 0,
                totalResults = response.data?.numResults ?: liveList.size,
                fallbackResultCount = liveList.size,
                pageSize = response.data?.pagesize ?: 0
            )
            
            com.android.purebilibili.core.network.CoreDataLog.d("SearchRepo", "🔍 Live search result: ${liveList.size} rooms, page ${pageInfo.currentPage}/${pageInfo.totalPages}")

            Result.success(Pair(liveList, pageInfo))
        } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            e.printStackTrace()
            Result.failure(e)
        }
    }

    suspend fun searchArticle(
        keyword: String,
        page: Int = 1,
        order: SearchOrder = SearchOrder.TOTALRANK,
        categoryId: Int = 0,
        cursor: String? = null,
    ): Result<Pair<List<SearchArticleItem>, SearchPageInfo>> = withContext(Dispatchers.IO) {
        if (shouldPreferGrpcSearch() && (page == 1 || !cursor.isNullOrBlank())) {
            try {
                val grpc = SearchGrpcApi.searchByType(
                    searchType = SearchType.ARTICLE,
                    keyword = keyword,
                    cursor = cursor.orEmpty(),
                    categorySort = order,
                    categoryId = categoryId,
                )
                if (grpc.articles.isNotEmpty() || grpc.hasMore || page > 1) {
                    return@withContext Result.success(
                        grpc.articles to SearchPageInfo(
                            currentPage = page,
                            totalPages = maxOf(grpc.totalPages, if (grpc.hasMore) page + 1 else page),
                            totalResults = grpc.articles.size,
                            hasMore = grpc.hasMore,
                            nextCursor = grpc.nextCursor.ifBlank { null },
                            fromGrpc = true,
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                com.android.purebilibili.core.network.CoreDataLog.w(
                    "SearchRepo",
                    "gRPC searchArticle failed, falling back to Web WBI: ${e.message}"
                )
            }
        }
        try {
            val params = searchTypeParams(
                keyword = keyword,
                searchType = "article",
                page = page,
                extra = mapOf(
                    "order" to order.value,
                    "category_id" to categoryId.toString()
                )
            )

            val response = withWbiRetry(params, { api.searchArticle(it) }, { it.code })
            if (response.code != 0) {
                return@withContext Result.failure(createSearchError(response.code, response.message))
            }
            requireSearchPayload(response.data != null, response.data?.v_voucher)

            val articleList = response.data?.result
                ?.map { it.cleanupFields() }
                ?: emptyList()

            val pageInfo = createPageInfo(
                requestedPage = page,
                responsePage = response.data?.page ?: page,
                totalPages = response.data?.numPages ?: 0,
                totalResults = response.data?.numResults ?: articleList.size,
                fallbackResultCount = articleList.size,
                pageSize = response.data?.pagesize ?: 0
            )

            Result.success(Pair(articleList, pageInfo))
        } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            e.printStackTrace()
            Result.failure(e)
        }
    }

    suspend fun searchLiveUser(
        keyword: String,
        page: Int = 1
    ): Result<Pair<List<SearchLiveUserItem>, SearchPageInfo>> = withContext(Dispatchers.IO) {
        try {
            val params = searchTypeParams(keyword, "live_user", page)
            val response = withWbiRetry(params, { api.searchLiveUser(it) }, { it.code })
            if (response.code != 0) {
                return@withContext Result.failure(createSearchError(response.code, response.message))
            }
            requireSearchPayload(response.data != null, response.data?.v_voucher)
            val items = response.data?.result?.map { it.cleanupFields() } ?: emptyList()
            val pageInfo = createPageInfo(
                requestedPage = page,
                responsePage = response.data?.page ?: page,
                totalPages = response.data?.numPages ?: 0,
                totalResults = response.data?.numResults ?: items.size,
                fallbackResultCount = items.size,
                pageSize = response.data?.pagesize ?: 0
            )
            Result.success(Pair(items, pageInfo))
        } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            e.printStackTrace()
            Result.failure(e)
        }
    }

    suspend fun searchTopic(
        keyword: String,
        page: Int = 1
    ): Result<Pair<List<SearchTopicItem>, SearchPageInfo>> = withContext(Dispatchers.IO) {
        try {
            val params = searchTypeParams(keyword, "topic", page)
            val response = withWbiRetry(params, { api.searchTopic(it) }, { it.code })
            if (response.code != 0) {
                return@withContext Result.failure(createSearchError(response.code, response.message))
            }
            requireSearchPayload(response.data != null, response.data?.v_voucher)
            val items = response.data?.result?.map { it.cleanupFields() } ?: emptyList()
            val pageInfo = createPageInfo(
                requestedPage = page,
                responsePage = response.data?.page ?: page,
                totalPages = response.data?.numPages ?: 0,
                totalResults = response.data?.numResults ?: items.size,
                fallbackResultCount = items.size,
                pageSize = response.data?.pagesize ?: 0
            )
            Result.success(Pair(items, pageInfo))
        } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            e.printStackTrace()
            Result.failure(e)
        }
    }

    suspend fun searchPhoto(
        keyword: String,
        page: Int = 1,
        order: SearchOrder = SearchOrder.TOTALRANK,
        categoryId: Int = 0
    ): Result<Pair<List<SearchPhotoItem>, SearchPageInfo>> = withContext(Dispatchers.IO) {
        try {
            val params = searchTypeParams(
                keyword = keyword,
                searchType = "photo",
                page = page,
                extra = mapOf(
                    "order" to order.value,
                    "category_id" to categoryId.toString()
                )
            )
            val response = withWbiRetry(params, { api.searchPhoto(it) }, { it.code })
            if (response.code != 0) {
                return@withContext Result.failure(createSearchError(response.code, response.message))
            }
            requireSearchPayload(response.data != null, response.data?.v_voucher)
            val items = response.data?.result?.map { it.cleanupFields() } ?: emptyList()
            val pageInfo = createPageInfo(
                requestedPage = page,
                responsePage = response.data?.page ?: page,
                totalPages = response.data?.numPages ?: 0,
                totalResults = response.data?.numResults ?: items.size,
                fallbackResultCount = items.size,
                pageSize = response.data?.pagesize ?: 0
            )
            Result.success(Pair(items, pageInfo))
        } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            e.printStackTrace()
            Result.failure(e)
        }
    }
    
    private val richSuggestions = SuggestionRequests<SearchSuggestItem>(timeoutMs = 3_000L)
    private val webSuggestions = SuggestionRequests<SearchSuggestTag>(timeoutMs = 1_800L)

    private data class SuggestionSession(val generation: Long, val scope: String) {
        fun isCurrent(): Boolean =
            TokenManager.accountIdentity.value.generation == generation && recommendationAccountScope() == scope
    }

    private suspend fun <T> loadSuggestions(
        keyword: String,
        requests: SuggestionRequests<T>,
        fetch: suspend (SuggestionSession) -> Result<List<T>>,
    ): Result<List<T>> = withContext(Dispatchers.IO) {
        if (keyword.isBlank()) return@withContext Result.success(emptyList())
        val session = SuggestionSession(TokenManager.accountIdentity.value.generation, recommendationAccountScope())
        requests.load(keyword, session.generation, session.scope, session::isCurrent) { fetch(session) }
    }

    //  搜索建议/联想（官方 App gRPC Suggest3 优先，失败或空结果回退 Web Suggest）
    suspend fun getSuggestRich(keyword: String): Result<List<SearchSuggestItem>> = loadSuggestions(keyword, richSuggestions) { session ->
        if (shouldPreferGrpcSearch()) {
            try {
                val grpcItems = kotlinx.coroutines.withTimeoutOrNull(1_200L) { SearchGrpcApi.suggest3(keyword) }.orEmpty()
                if (grpcItems.isNotEmpty()) {
                    return@loadSuggestions Result.success(grpcItems)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                com.android.purebilibili.core.network.CoreDataLog.w(
                    "SearchRepo",
                    "gRPC suggest3 failed, falling back to Web suggest: ${e.message}"
                )
            }
        }
        // 回退沿用输入时的会话，不能在切号后以新身份重发旧查询。
        webSuggestions.load(keyword, session.generation, session.scope, session::isCurrent) {
            fetchWebSuggestions(keyword)
        }.map { tags ->
            tags.map { tag ->
                val resolved = tag.term.ifBlank { tag.value.ifBlank { cleanSearchText(tag.name) } }
                SearchSuggestItem(
                    keyword = resolved,
                    richTitle = tag.name.ifBlank { resolved },
                    type = SearchSuggestItemType.KEYWORD,
                    preIcon = SearchSuggestPreIcon.SEARCH,
                    showFillBackArrow = true,
                )
            }
        }
    }
    //  搜索建议/联想
    suspend fun getSuggest(keyword: String): Result<List<SearchSuggestTag>> =
        loadSuggestions(keyword, webSuggestions) { fetchWebSuggestions(keyword) }

    private suspend fun fetchWebSuggestions(keyword: String): Result<List<SearchSuggestTag>> {
        return try {
            val response = api.getSearchSuggest(keyword)
            if (response.code != 0) {
                return Result.failure(createSearchError(response.code, coreDataLocalizedString(R.string.cd_srch_sug_fail, "搜索建议加载失败")))
            }
            val suggestions = response.result?.tag
                ?.filter { tag ->
                    tag.term.isNotBlank() || tag.value.isNotBlank() || tag.name.isNotBlank()
                }
                ?: emptyList()
            Result.success(suggestions)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            e.printStackTrace()
            Result.failure(e)
        }
    }

    // 保持官方推荐的原始顺序；关闭个性化时只使用公开热搜，不请求推荐接口。
    suspend fun getSearchRecommend(personalizedEnabled: Boolean): Result<List<HotItem>> {
        if (!personalizedEnabled) {
            return getTrendingKeywords(limit = 12).map { bundle -> bundle.allItems.take(12) }
        }
        return withContext(Dispatchers.IO) {
            try {
                TokenManager.awaitRestore()
                val response = api.getSearchRecommend(
                    buildSearchRecommendParams(
                        accessToken = TokenManager.accessTokenCache,
                        accessTokenPlatform = TokenManager.accessTokenPlatformCache,
                        timestampSeconds = AppSignUtils.getTimestamp()
                    )
                )
                if (response.code != 0) {
                    return@withContext Result.failure(createSearchError(response.code, response.message))
                }
                Result.success(response.data?.list.orEmpty().filter { item ->
                    item.keyword.isNotBlank() || item.show_name.isNotBlank()
                })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private suspend fun signWithWbi(params: Map<String, String>): Map<String, String> {
        val keys = WbiKeyManager.getWbiKeys().getOrNull()
            ?: WbiKeyManager.refreshKeys().getOrNull()
        if (keys == null) {
            throw IllegalStateException("WBI keys unavailable")
        }
        return WbiUtils.sign(params, keys.first, keys.second)
    }

    private suspend fun <T> withWbiRetry(
        params: Map<String, String>,
        call: suspend (Map<String, String>) -> T,
        codeOf: (T) -> Int,
    ): T {
        var signed = signWithWbi(params)
        var response = call(signed)
        if (codeOf(response) in WBI_INVALID_CODES) {
            com.android.purebilibili.core.network.CoreDataLog.w("SearchRepo", "WBI invalid code=${codeOf(response)}, refreshing keys and retrying")
            WbiKeyManager.invalidateCache()
            WbiKeyManager.refreshKeys()
            signed = signWithWbi(params)
            response = call(signed)
        }
        return response
    }

    private fun createSearchError(code: Int, message: String): Exception {
        val readable = when (code) {
            -352, -403 -> coreDataLocalizedString(R.string.cd_srch_sign_exp, "搜索签名失效，请重试")
            -412 -> coreDataLocalizedString(R.string.cd_srch_blocked, "搜索请求被拦截，请稍后重试")
            -400 -> coreDataLocalizedString(R.string.cd_srch_bad_args, "搜索参数错误")
            -404 -> coreDataLocalizedString(R.string.cd_srch_no_api, "搜索接口不存在")
            -1200 -> coreDataLocalizedString(R.string.cd_srch_bad_type, "搜索类型不存在或参数被降级过滤")
            else -> message.ifBlank { coreDataLocalizedString(R.string.cd_srch_fail_code_fmt, "搜索失败 ($code)", code) }
        }
        return Exception(readable)
    }
}

//  搜索排序选项
enum class SearchOrder(val value: String, private val defaultDisplayName: String) {
    TOTALRANK("totalrank", "综合排序"),
    PUBDATE("pubdate", "最新发布"),
    CLICK("click", "播放最多"),
    DM("dm", "弹幕最多"),
    STOW("stow", "收藏最多"),
    SCORES("scores", "评论最多"),
    ATTENTION("attention", "喜欢最多");

    val displayName: String
        get() = when (this) {
            TOTALRANK -> R.string.cd_bgm_sort_comp
            PUBDATE -> R.string.cd_sort_newest
            CLICK -> R.string.cd_srch_most_plays
            DM -> R.string.cd_srch_most_dm
            STOW -> R.string.cd_srch_most_favs
            SCORES -> R.string.cd_srch_most_cmts
            ATTENTION -> R.string.cd_srch_most_likes
            else -> null
        }?.let { coreDataLocalizedString(it, defaultDisplayName) } ?: defaultDisplayName}

enum class SearchArticleCategory(val value: Int, private val defaultDisplayName: String) {
    ALL(0, "全部分区"),
    GAME(1, "游戏"),
    ANIMATION(2, "动画"),
    LIFE(3, "生活"),
    LIGHT_NOVEL(16, "轻小说"),
    TECHNOLOGY(17, "科技"),
    MOVIE(28, "影视"),
    INTEREST(29, "兴趣");

    val displayName: String
        get() = when (this) {
            ALL -> R.string.cd_all_regions
            GAME -> R.string.cd_cat_game
            ANIMATION -> R.string.cd_cat_anime
            LIFE -> R.string.cd_cat_life
            LIGHT_NOVEL -> R.string.cd_cat_ln
            TECHNOLOGY -> R.string.cd_bgm_tag_tech
            MOVIE -> R.string.cd_cinema
            INTEREST -> R.string.cd_cat_interest
            else -> null
        }?.let { coreDataLocalizedString(it, defaultDisplayName) } ?: defaultDisplayName}

enum class SearchPhotoCategory(val value: Int, private val defaultDisplayName: String) {
    ALL(0, "全部分区"),
    ILLUSTRATION(1, "画友"),
    PHOTOGRAPHY(2, "摄影");

    val displayName: String
        get() = when (this) {
            ALL -> R.string.cd_all_regions
            ILLUSTRATION -> R.string.cd_cat_art
            PHOTOGRAPHY -> R.string.cd_cat_photo
            else -> null
        }?.let { coreDataLocalizedString(it, defaultDisplayName) } ?: defaultDisplayName}

//  搜索时长筛选
enum class SearchDuration(val value: Int, private val defaultDisplayName: String) {
    ALL(0, "全部时长"),
    UNDER_10MIN(1, "10分钟以下"),
    TEN_TO_30MIN(2, "10-30分钟"),
    THIRTY_TO_60MIN(3, "30-60分钟"),
    OVER_60MIN(4, "60分钟以上");

    val displayName: String
        get() = when (this) {
            ALL -> R.string.cd_dur_all
            UNDER_10MIN -> R.string.cd_dur_u10
            TEN_TO_30MIN -> R.string.cd_dur_10_30
            THIRTY_TO_60MIN -> R.string.cd_dur_30_60
            OVER_60MIN -> R.string.cd_dur_o60
            else -> null
        }?.let { coreDataLocalizedString(it, defaultDisplayName) } ?: defaultDisplayName}

enum class SearchUpOrder(val value: String, private val defaultDisplayName: String) {
    DEFAULT("0", "默认排序"),
    FANS("fans", "粉丝数"),
    LEVEL("level", "用户等级");

    val displayName: String
        get() = when (this) {
            DEFAULT -> R.string.cd_sort_default
            FANS -> R.string.cd_sort_fans
            LEVEL -> R.string.cd_sort_level
            else -> null
        }?.let { coreDataLocalizedString(it, defaultDisplayName) } ?: defaultDisplayName}

enum class SearchOrderSort(val value: Int, private val defaultDisplayName: String) {
    DESC(0, "从高到低"),
    ASC(1, "从低到高");

    val displayName: String
        get() = when (this) {
            DESC -> R.string.cd_order_desc
            ASC -> R.string.cd_order_asc
            else -> null
        }?.let { coreDataLocalizedString(it, defaultDisplayName) } ?: defaultDisplayName}

enum class SearchUserType(val value: Int, private val defaultDisplayName: String) {
    ALL(0, "全部类型"),
    UP(1, "仅UP主"),
    NORMAL(2, "普通用户"),
    VERIFIED(3, "认证用户");

    val displayName: String
        get() = when (this) {
            ALL -> R.string.cd_bgm_all_types
            UP -> R.string.cd_user_creators
            NORMAL -> R.string.cd_user_normal
            VERIFIED -> R.string.cd_user_verified
            else -> null
        }?.let { coreDataLocalizedString(it, defaultDisplayName) } ?: defaultDisplayName}

enum class SearchLiveOrder(val value: String, private val defaultDisplayName: String) {
    ONLINE("online", "人气直播"),
    LIVE_TIME("live_time", "最新开播");

    val displayName: String
        get() = when (this) {
            ONLINE -> R.string.cd_live_popular
            LIVE_TIME -> R.string.cd_live_newest
            else -> null
        }?.let { coreDataLocalizedString(it, defaultDisplayName) } ?: defaultDisplayName}
