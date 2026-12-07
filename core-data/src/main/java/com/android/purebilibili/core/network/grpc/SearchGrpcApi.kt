package com.android.purebilibili.core.network.grpc

import com.android.purebilibili.core.store.AccountPurpose
import com.android.purebilibili.core.util.IdUtils
import com.android.purebilibili.data.model.response.BangumiSearchBadge
import com.android.purebilibili.data.model.response.BangumiSearchItem
import com.android.purebilibili.data.model.response.LiveRoomSearchItem
import com.android.purebilibili.data.model.response.MediaScore
import com.android.purebilibili.data.model.response.Owner
import com.android.purebilibili.data.model.response.SearchArticleItem
import com.android.purebilibili.data.model.response.SearchCorrectionTip
import com.android.purebilibili.data.model.response.SearchOfficialVerify
import com.android.purebilibili.data.model.response.SearchRelatedQuery
import com.android.purebilibili.data.model.response.SearchSuggestBadge
import com.android.purebilibili.data.model.response.SearchSuggestItem
import com.android.purebilibili.data.model.response.SearchSuggestItemType
import com.android.purebilibili.data.model.response.SearchSuggestPreIcon
import com.android.purebilibili.data.model.response.SearchType
import com.android.purebilibili.data.model.response.SearchUpItem
import com.android.purebilibili.data.model.response.SearchVideoItem
import com.android.purebilibili.data.model.response.Stat
import com.android.purebilibili.data.model.response.VideoContentBadge
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.model.response.cleanSearchText
import com.android.purebilibili.data.model.response.normalizeSearchImageUrl
import com.android.purebilibili.data.repository.SearchDuration
import com.android.purebilibili.data.repository.SearchOrder
import com.android.purebilibili.data.repository.SearchOrderSort
import com.android.purebilibili.data.repository.SearchUpOrder
import com.android.purebilibili.data.repository.SearchUserType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SearchGrpcAllPage(
    val videos: List<VideoItem> = emptyList(),
    val ups: List<SearchUpItem> = emptyList(),
    val bangumi: List<BangumiSearchItem> = emptyList(),
    val navCounts: Map<SearchType, Int> = emptyMap(),
    val relatedQueries: List<SearchRelatedQuery> = emptyList(),
    val correctionTip: SearchCorrectionTip? = null,
    val extraWords: List<String> = emptyList(),
    val nextCursor: String = "",
    val page: Int = 1,
    val hasMore: Boolean = false,
)

data class SearchGrpcTypePage(
    val ups: List<SearchUpItem> = emptyList(),
    val bangumi: List<BangumiSearchItem> = emptyList(),
    val liveRooms: List<LiveRoomSearchItem> = emptyList(),
    val articles: List<SearchArticleItem> = emptyList(),
    val nextCursor: String = "",
    val page: Int = 1,
    val totalPages: Int = 0,
    val hasMore: Boolean = false,
)

object SearchGrpcApi {
    internal const val PATH_SUGGEST3 = "/bilibili.app.interface.v1.Search/Suggest3"
    internal const val PATH_SEARCH_ALL = "/bilibili.polymer.app.search.v1.Search/SearchAll"
    internal const val PATH_SEARCH_BY_TYPE = "/bilibili.polymer.app.search.v1.Search/SearchByType"

    private const val SEARCH_TYPE_UP = 2
    private const val SEARCH_TYPE_LIVE = 4
    private const val SEARCH_TYPE_ARTICLE = 6
    private const val SEARCH_TYPE_BANGUMI = 7
    private const val SEARCH_TYPE_MEDIA_FT = 8

    suspend fun suggest3(keyword: String): List<SearchSuggestItem> = withContext(Dispatchers.IO) {
        val bytes = BiliGrpcClient.requestCancellable(
            path = PATH_SUGGEST3,
            message = buildSuggest3Request(keyword),
            profile = BiliGrpcClient.ANDROID_SEARCH_PROFILE,
            accountPurpose = AccountPurpose.RECOMMENDATION,
        )
        parseSuggest3Reply(bytes)
    }

    suspend fun searchAll(
        keyword: String,
        order: SearchOrder = SearchOrder.TOTALRANK,
        durations: Set<SearchDuration> = emptySet(),
        tids: Int = 0,
        pubBegin: Long? = null,
        pubEnd: Long? = null,
        cursor: String = "",
        extraWord: String = "",
        isOrgQuery: Boolean = false,
        pageSize: Int = 20,
    ): SearchGrpcAllPage = withContext(Dispatchers.IO) {
        val bytes = BiliGrpcClient.requestCancellable(
            path = PATH_SEARCH_ALL,
            message = buildSearchAllRequest(
                keyword = keyword,
                order = order,
                durations = durations,
                tids = tids,
                pubBegin = pubBegin,
                pubEnd = pubEnd,
                cursor = cursor,
                extraWord = extraWord,
                isOrgQuery = isOrgQuery,
                pageSize = pageSize,
            ),
            profile = BiliGrpcClient.ANDROID_SEARCH_PROFILE,
            accountPurpose = AccountPurpose.RECOMMENDATION,
        )
        parseSearchAllReply(bytes, requestedKeyword = keyword)
    }

    suspend fun searchByType(
        searchType: SearchType,
        keyword: String,
        cursor: String = "",
        categorySort: SearchOrder = SearchOrder.TOTALRANK,
        categoryId: Int = 0,
        upOrder: SearchUpOrder = SearchUpOrder.DEFAULT,
        upOrderSort: SearchOrderSort = SearchOrderSort.DESC,
        upUserType: SearchUserType = SearchUserType.ALL,
        pageSize: Int = 20,
    ): SearchGrpcTypePage = withContext(Dispatchers.IO) {
        val typeCode = toGrpcTypeCode(searchType)
            ?: throw IllegalArgumentException("Unsupported gRPC searchType: $searchType")
        val bytes = BiliGrpcClient.requestCancellable(
            path = PATH_SEARCH_BY_TYPE,
            message = buildSearchByTypeRequest(
                typeCode = typeCode,
                keyword = keyword,
                cursor = cursor,
                categorySort = categorySort,
                categoryId = categoryId,
                upOrder = upOrder,
                upOrderSort = upOrderSort,
                upUserType = upUserType,
                pageSize = pageSize,
            ),
            profile = BiliGrpcClient.ANDROID_SEARCH_PROFILE,
            accountPurpose = AccountPurpose.RECOMMENDATION,
        )
        parseSearchByTypeReply(bytes)
    }

    private fun toGrpcTypeCode(searchType: SearchType): Int? = when (searchType) {
        SearchType.UP -> SEARCH_TYPE_UP
        SearchType.LIVE -> SEARCH_TYPE_LIVE
        SearchType.ARTICLE -> SEARCH_TYPE_ARTICLE
        SearchType.BANGUMI -> SEARCH_TYPE_BANGUMI
        SearchType.MEDIA_FT -> SEARCH_TYPE_MEDIA_FT
        else -> null
    }
}

private val BiliGrpcClient.ANDROID_SEARCH_PROFILE: BiliGrpcProfile
    get() = BiliGrpcProfile.ANDROID_SEARCH

internal fun buildSuggest3Request(keyword: String): ByteArray = ProtoWire.message(
    ProtoWire.string(1, keyword),
    ProtoWire.int32(2, 1), // highlight = 1
    ProtoWire.int32(3, 0), // teenagers_mode = 0
)

internal fun parseSuggest3Reply(bytes: ByteArray): List<SearchSuggestItem> {
    val replyFields = ProtoWire.parseFields(bytes)
    return replyFields.messages(2).mapNotNull { item ->
        val rawTitle = item.text(2)
        val rawKeyword = item.text(3).ifBlank { cleanSearchText(rawTitle) }
        if (rawKeyword.isBlank() && rawTitle.isBlank()) return@mapNotNull null

        val sugType = item.text(7)
        val termType = item.integer(8).toInt()
        val gotoType = item.text(9)
        val uri = item.text(10)
        val official = item.message(11)
        val param = item.text(12)
        val mid = item.integer(13)
        val fans = item.integer(14).toInt()
        val level = item.integer(15).toInt()
        val archives = item.integer(16).toInt()
        val seasonTypeName = item.text(18)
        val area = item.text(19)
        val style = item.text(20)
        val label = item.text(21)
        val rating = item.doubleOrZero(22)
        val vote = item.integer(23).toInt()
        val badges = item.messages(24).mapNotNull(::parseSuggestBadge)
        val styles = item.text(25).ifBlank { style }
        val liveLink = item.text(27)
        val isSeniorMember = item.integer(30) > 0L
        val showLiveIcon = item.integer(32) != 0L
        val preIcon = when (item.integer(37).toInt()) {
            1 -> SearchSuggestPreIcon.CLOCK
            2 -> SearchSuggestPreIcon.SEARCH
            else -> SearchSuggestPreIcon.DEFAULT
        }
        val showFillBackArrow = item.integer(38).toInt() == 1
        val rcmdReason = item.text(39)

        val type = when {
            termType == 7 || sugType.equals("upuser", ignoreCase = true) ||
                sugType.equals("user", ignoreCase = true) ||
                (gotoType.equals("author", ignoreCase = true) && mid > 0L) -> SearchSuggestItemType.UP

            termType == 8 || sugType.equals("bangumi", ignoreCase = true) ||
                sugType.equals("pgc", ignoreCase = true) ||
                sugType.equals("movie", ignoreCase = true) ||
                gotoType.equals("bangumi", ignoreCase = true) ||
                gotoType.equals("pgc", ignoreCase = true) -> SearchSuggestItemType.PGC

            else -> SearchSuggestItemType.KEYWORD
        }
        val seasonId = if (type == SearchSuggestItemType.PGC) {
            extractNumericId(param, uri, "ss", "season/")
        } else {
            0L
        }
        val roomId = if (type == SearchSuggestItemType.UP && showLiveIcon) {
            extractNumericId(liveLink, "", "live/", "roomid=")
        } else {
            0L
        }

        SearchSuggestItem(
            keyword = rawKeyword,
            richTitle = rawTitle.ifBlank { rawKeyword },
            type = type,
            cover = normalizeSearchImageUrl(item.text(5)),
            mid = mid,
            seasonId = seasonId,
            roomId = roomId,
            fans = fans,
            archives = archives,
            level = level,
            isSeniorMember = isSeniorMember,
            officialVerifyType = official.integerOrNull(1)?.toInt() ?: -1,
            officialVerifyDesc = official.text(2),
            showLiveIcon = showLiveIcon,
            liveLink = liveLink,
            seasonTypeName = seasonTypeName,
            area = area,
            styles = styles,
            label = label,
            rating = rating,
            vote = vote,
            badges = badges,
            preIcon = preIcon,
            showFillBackArrow = showFillBackArrow,
            rcmdReason = rcmdReason,
            uri = uri,
            gotoType = gotoType,
            param = param,
        )
    }
}

internal fun buildSearchAllRequest(
    keyword: String,
    order: SearchOrder = SearchOrder.TOTALRANK,
    durations: Set<SearchDuration> = emptySet(),
    tids: Int = 0,
    pubBegin: Long? = null,
    pubEnd: Long? = null,
    cursor: String = "",
    extraWord: String = "",
    isOrgQuery: Boolean = false,
    pageSize: Int = 20,
): ByteArray {
    val sortCode = when (order) {
        SearchOrder.CLICK -> 1
        SearchOrder.PUBDATE -> 2
        SearchOrder.DM -> 3
        else -> 0 // SORT_DEFAULT
    }
    val durationList = durations
        .filter { it != SearchDuration.ALL }
        .joinToString(",") { it.value.toString() }
    val pagination = ProtoWire.message(
        ProtoWire.int32(1, pageSize.coerceAtLeast(1)),
        ProtoWire.string(2, cursor),
    )
    val fields = mutableListOf(
        ProtoWire.string(1, keyword),
        ProtoWire.int32(2, sortCode),
    )
    if (tids != 0) {
        fields += ProtoWire.string(3, tids.toString())
    }
    if (durationList.isNotEmpty()) {
        fields += ProtoWire.string(4, durationList)
    }
    if (extraWord.isNotBlank()) {
        fields += ProtoWire.string(5, extraWord)
    }
    fields += ProtoWire.string(6, "search_input")
    if (isOrgQuery) {
        fields += ProtoWire.int32(7, 1)
    }
    fields += ProtoWire.bytes(10, pagination)
    if (pubBegin != null && pubBegin > 0L) {
        fields += ProtoWire.int64(17, pubBegin)
    }
    if (pubEnd != null && pubEnd > 0L) {
        fields += ProtoWire.int64(18, pubEnd)
    }
    return ProtoWire.message(*fields.toTypedArray())
}

internal fun parseSearchAllReply(
    bytes: ByteArray,
    requestedKeyword: String = "",
): SearchGrpcAllPage {
    val fields = ProtoWire.parseFields(bytes)
    val navCounts = linkedMapOf<SearchType, Int>()
    for (nav in fields.messages(3)) {
        val navType = when (nav.integer(4).toInt()) {
            2 -> SearchType.UP
            4 -> SearchType.LIVE
            6 -> SearchType.ARTICLE
            7 -> SearchType.BANGUMI
            8 -> SearchType.MEDIA_FT
            else -> null
        }
        val total = nav.integer(2).toInt()
        if (navType != null && total >= 0) {
            navCounts[navType] = total
        }
    }

    val videos = mutableListOf<VideoItem>()
    val ups = mutableListOf<SearchUpItem>()
    val bangumi = mutableListOf<BangumiSearchItem>()
    val relatedQueries = mutableListOf<SearchRelatedQuery>()
    var correctionTip: SearchCorrectionTip? = null

    for (item in fields.messages(4)) {
        val parsed = parseSearchPolymerItem(item, requestedKeyword)
        videos += parsed.videos
        ups += parsed.ups
        bangumi += parsed.bangumi
        relatedQueries += parsed.relatedQueries
        if (correctionTip == null && parsed.correctionTip != null) {
            correctionTip = parsed.correctionTip
        }
    }

    val extraWords = buildList {
        for (ew in fields.messages(7)) {
            ew.text(1).trim().takeIf { it.isNotEmpty() }?.let(::add)
            ew.texts(2).forEach { w ->
                val trimmed = w.trim()
                if (trimmed.isNotEmpty() && trimmed.none { it.code < 0x20 }) add(trimmed)
            }
        }
        fields.text(8).trim().takeIf { it.isNotEmpty() }?.let(::add)
    }.distinct()

    val nextCursor = fields.message(11).text(1)
    val page = fields.integer(14).toInt().coerceAtLeast(1)

    return SearchGrpcAllPage(
        videos = videos,
        ups = ups,
        bangumi = bangumi,
        navCounts = navCounts,
        relatedQueries = relatedQueries.distinctBy { it.query },
        correctionTip = correctionTip,
        extraWords = extraWords,
        nextCursor = nextCursor,
        page = page,
        hasMore = nextCursor.isNotBlank(),
    )
}

internal fun buildSearchByTypeRequest(
    typeCode: Int,
    keyword: String,
    cursor: String = "",
    categorySort: SearchOrder = SearchOrder.TOTALRANK,
    categoryId: Int = 0,
    upOrder: SearchUpOrder = SearchUpOrder.DEFAULT,
    upOrderSort: SearchOrderSort = SearchOrderSort.DESC,
    upUserType: SearchUserType = SearchUserType.ALL,
    pageSize: Int = 20,
): ByteArray {
    val categorySortCode = when (categorySort) {
        SearchOrder.PUBDATE -> 1
        SearchOrder.CLICK -> 2
        SearchOrder.SCORES -> 3
        SearchOrder.STOW, SearchOrder.ATTENTION -> 4
        else -> 0
    }
    val userTypeCode = when (upUserType) {
        SearchUserType.UP -> 1
        SearchUserType.NORMAL -> 2
        SearchUserType.VERIFIED -> 3
        SearchUserType.ALL -> 0
    }
    val userSortCode = when (upOrder) {
        SearchUpOrder.DEFAULT -> 0
        SearchUpOrder.FANS -> if (upOrderSort == SearchOrderSort.ASC) 2 else 1
        SearchUpOrder.LEVEL -> if (upOrderSort == SearchOrderSort.ASC) 4 else 3
    }
    val pagination = ProtoWire.message(
        ProtoWire.int32(1, pageSize.coerceAtLeast(1)),
        ProtoWire.string(2, cursor),
    )
    val fields = mutableListOf(
        ProtoWire.int32(1, typeCode),
        ProtoWire.string(2, keyword),
        ProtoWire.int32(3, categorySortCode),
    )
    if (categoryId != 0) {
        fields += ProtoWire.int64(4, categoryId.toLong())
    }
    if (userTypeCode != 0) {
        fields += ProtoWire.int32(5, userTypeCode)
    }
    if (userSortCode != 0) {
        fields += ProtoWire.int32(6, userSortCode)
    }
    fields += ProtoWire.bytes(7, pagination)
    fields += ProtoWire.string(10, "search_input")
    return ProtoWire.message(*fields.toTypedArray())
}

internal fun parseSearchByTypeReply(bytes: ByteArray): SearchGrpcTypePage {
    val fields = ProtoWire.parseFields(bytes)
    val ups = mutableListOf<SearchUpItem>()
    val bangumi = mutableListOf<BangumiSearchItem>()
    val liveRooms = mutableListOf<LiveRoomSearchItem>()
    val articles = mutableListOf<SearchArticleItem>()

    for (item in fields.messages(6)) {
        val parsed = parseSearchPolymerItem(item, requestedKeyword = "")
        ups += parsed.ups
        bangumi += parsed.bangumi
        liveRooms += parsed.liveRooms
        articles += parsed.articles
    }

    val totalPages = fields.integer(2).toInt().coerceAtLeast(0)
    val nextCursor = fields.message(7).text(1)
    val page = fields.integer(10).toInt().coerceAtLeast(1)

    return SearchGrpcTypePage(
        ups = ups,
        bangumi = bangumi,
        liveRooms = liveRooms,
        articles = articles,
        nextCursor = nextCursor,
        page = page,
        totalPages = totalPages,
        hasMore = nextCursor.isNotBlank() || (totalPages > 0 && page < totalPages),
    )
}

private data class ParsedPolymerItem(
    val videos: List<VideoItem> = emptyList(),
    val ups: List<SearchUpItem> = emptyList(),
    val bangumi: List<BangumiSearchItem> = emptyList(),
    val liveRooms: List<LiveRoomSearchItem> = emptyList(),
    val articles: List<SearchArticleItem> = emptyList(),
    val relatedQueries: List<SearchRelatedQuery> = emptyList(),
    val correctionTip: SearchCorrectionTip? = null,
)

private val AD_AND_PROMO_CARD_NUMBERS = setOf(
    9, 11, 12, 25, 29, 40, 45, 46, 53, 66, 68, 69, 73, 78, 90,
)

private fun parseSearchPolymerItem(
    item: List<ProtoWire.Field>,
    requestedKeyword: String,
    depth: Int = 0,
): ParsedPolymerItem {
    if (depth > 3) return ParsedPolymerItem()
    if (item.any { it.number in AD_AND_PROMO_CARD_NUMBERS }) {
        return ParsedPolymerItem()
    }

    val uri = item.text(1)
    val param = item.text(2)
    val gotoType = item.text(3)

    val videos = mutableListOf<VideoItem>()
    val ups = mutableListOf<SearchUpItem>()
    val bangumi = mutableListOf<BangumiSearchItem>()
    val liveRooms = mutableListOf<LiveRoomSearchItem>()
    val articles = mutableListOf<SearchArticleItem>()
    val relatedQueries = mutableListOf<SearchRelatedQuery>()
    var correctionTip: SearchCorrectionTip? = null

    for (field in item) {
        if (field.wireType != ProtoWire.WIRE_LENGTH_DELIMITED) continue
        when (field.number) {
            // 37: AV (SearchVideoCard)
            37 -> parseVideoCard(ProtoWire.parseFields(field.bytes), uri, param, gotoType)?.let(videos::add)
            // 27: UGC_INLINE (SearchUgcInlineCard)
            27 -> parseUgcInlineCard(ProtoWire.parseFields(field.bytes), uri, param)?.let(videos::add)
            // 54: DOUBLE_COLUMN (SearchDoubleColumnCard)
            54 -> parseDoubleColumnCard(ProtoWire.parseFields(field.bytes), uri, param, gotoType)?.let(videos::add)
            // 23: AUTHOR_NEW (SearchAuthorNewCard)
            23 -> parseAuthorNewCard(ProtoWire.parseFields(field.bytes), param)?.let(ups::add)
            // 36: AUTHOR (SearchUpperCard)
            36 -> parseUpperCard(ProtoWire.parseFields(field.bytes), param)?.let(ups::add)
            // 38: BANGUMI (SearchBangumiCard)
            38 -> parseBangumiCard(ProtoWire.parseFields(field.bytes), param, uri)?.let(bangumi::add)
            // 35: OGV_INLINE (SearchOgvInlineCard)
            35 -> parseOgvInlineCard(ProtoWire.parseFields(field.bytes), param, uri)?.let(bangumi::add)
            // 65: OGV_CLUSTER_CARD -> 2=singleCard(Item)
            65 -> {
                val cluster = ProtoWire.parseFields(field.bytes)
                val nestedItem = cluster.message(2)
                if (nestedItem.isNotEmpty()) {
                    val nested = parseSearchPolymerItem(nestedItem, requestedKeyword, depth + 1)
                    videos += nested.videos
                    ups += nested.ups
                    bangumi += nested.bangumi
                    liveRooms += nested.liveRooms
                    articles += nested.articles
                }
            }
            // 10: LIVE (SearchLiveCard)
            10 -> {
                val room = parseLiveCard(ProtoWire.parseFields(field.bytes), param, uri)
                if (room != null) {
                    liveRooms += room
                    videos += room.toMixedVideoItem(uri)
                }
            }
            // 28: LIVE_INLINE (SearchLiveInlineCard)
            28 -> {
                val room = parseLiveInlineCard(ProtoWire.parseFields(field.bytes), param, uri)
                if (room != null) {
                    liveRooms += room
                    videos += room.toMixedVideoItem(uri)
                }
            }
            // 48: LIVE_MASTER (SearchLiveMaster)
            48 -> parseLiveMasterCard(ProtoWire.parseFields(field.bytes), param, uri)?.let(liveRooms::add)
            // 50: LIVE_ROOM (SearchLiveRoom)
            50 -> {
                val room = parseLiveRoomCard(ProtoWire.parseFields(field.bytes), param, uri)
                if (room != null) {
                    liveRooms += room
                    videos += room.toMixedVideoItem(uri)
                }
            }
            // 51: CHEESE (SearchCheese)
            51 -> parseCheeseCard(ProtoWire.parseFields(field.bytes), uri, param)?.let(videos::add)
            // 8 / 43: ARTICLE / ARTICLE_NEW (SearchArticleCard)
            8, 43 -> parseArticleCard(ProtoWire.parseFields(field.bytes), param)?.let(articles::add)
            // 15: SUGGEST_KEYWORD (SearchNoResultSuggestWordCard)
            15 -> correctionTip = parseCorrectionTipCard(ProtoWire.parseFields(field.bytes), requestedKeyword)
            // 52: RELATED_SEARCH (SearchRelatedSearch)
            52 -> {
                val related = ProtoWire.parseFields(field.bytes)
                for (q in related.messages(2)) {
                    val queryText = q.text(1).trim()
                    if (queryText.isNotEmpty()) {
                        relatedQueries += SearchRelatedQuery(
                            query = queryText,
                            recommendReason = q.text(3).trim(),
                        )
                    }
                }
            }
            // 13: RECOMMEND_WORD (SearchRecommendWordCard)
            13 -> {
                val rec = ProtoWire.parseFields(field.bytes)
                for (w in rec.messages(3)) {
                    val queryText = w.text(3).trim()
                    if (queryText.isNotEmpty()) {
                        relatedQueries += SearchRelatedQuery(query = queryText)
                    }
                }
            }
        }
    }

    return ParsedPolymerItem(
        videos = videos,
        ups = ups,
        bangumi = bangumi,
        liveRooms = liveRooms,
        articles = articles,
        relatedQueries = relatedQueries,
        correctionTip = correctionTip,
    )
}

private fun parseVideoCard(
    card: List<ProtoWire.Field>,
    uri: String,
    param: String,
    gotoType: String,
): VideoItem? {
    val rawTitle = card.text(1)
    if (rawTitle.isBlank()) return null
    val aid = extractNumericId(param, uri, "av", "video/")
    val bvid = if (aid > 0L) IdUtils.av2bv(aid) else extractBvid(uri, param)
    if (bvid.isBlank() && aid <= 0L) return null

    val rcmd = card.message(3).text(1).trim()
    val badgeTexts = buildList {
        if (rcmd.isNotEmpty()) add(rcmd)
        card.messages(4).forEach { it.text(1).trim().takeIf(String::isNotEmpty)?.let(::add) }
        card.messages(18).forEach { it.text(1).trim().takeIf(String::isNotEmpty)?.let(::add) }
        card.messages(13).forEach { it.text(1).trim().takeIf(String::isNotEmpty)?.let(::add) }
        card.messages(19).forEach { it.text(1).trim().takeIf(String::isNotEmpty)?.let(::add) }
        card.message(31).text(1).trim().takeIf(String::isNotEmpty)?.let(::add)
    }.distinct().map { VideoContentBadge(text = it) }

    return VideoItem(
        id = aid,
        aid = aid,
        bvid = bvid,
        title = cleanSearchText(rawTitle),
        searchHighlightedTitle = rawTitle,
        pic = normalizeSearchImageUrl(card.text(2)),
        owner = Owner(
            mid = card.integer(14),
            name = cleanSearchText(card.text(10)),
            face = normalizeSearchImageUrl(card.text(22)),
        ),
        stat = Stat(
            view = card.integer(8).toInt(),
            danmaku = card.integer(9).toInt(),
        ),
        duration = parseDurationSeconds(card.text(12)),
        pubdate = card.integer(23),
        contentType = gotoType.ifBlank { "av" },
        navigationUrl = uri,
        badges = badgeTexts,
    )
}

private fun parseUgcInlineCard(
    card: List<ProtoWire.Field>,
    uri: String,
    param: String,
): VideoItem? {
    val rawTitle = card.text(1)
    if (rawTitle.isBlank()) return null
    val inline = card.message(9)
    val inlineUri = inline.text(1).ifBlank { uri }
    val inlineParam = inline.text(30).ifBlank { param }
    val argsAid = inline.message(5).integer(9)
    val aid = argsAid.takeIf { it > 0L } ?: extractNumericId(inlineParam, inlineUri, "av", "video/")
    val bvid = if (aid > 0L) IdUtils.av2bv(aid) else extractBvid(inlineUri, inlineParam)
    if (bvid.isBlank() && aid <= 0L) return null

    return VideoItem(
        id = aid,
        aid = aid,
        bvid = bvid,
        title = cleanSearchText(rawTitle),
        searchHighlightedTitle = rawTitle,
        pic = normalizeSearchImageUrl(card.text(2).ifBlank { inline.text(8) }),
        owner = Owner(
            mid = card.integer(7),
            name = cleanSearchText(card.text(3)),
        ),
        stat = Stat(
            view = card.integer(8).toInt(),
            danmaku = card.integer(4).toInt(),
        ),
        duration = parseDurationSeconds(inline.text(24)),
        contentType = "av",
        navigationUrl = inlineUri,
    )
}

private fun parseDoubleColumnCard(
    card: List<ProtoWire.Field>,
    uri: String,
    param: String,
    gotoType: String,
): VideoItem? {
    val rawTitle = card.text(1)
    if (rawTitle.isBlank()) return null
    val aid = extractNumericId(param, uri, "av", "video/")
    val bvid = if (aid > 0L) IdUtils.av2bv(aid) else extractBvid(uri, param)
    if (bvid.isBlank() && aid <= 0L) return null

    return VideoItem(
        id = aid,
        aid = aid,
        bvid = bvid,
        title = cleanSearchText(rawTitle),
        searchHighlightedTitle = rawTitle,
        pic = normalizeSearchImageUrl(card.text(2)),
        owner = Owner(
            mid = card.integer(10),
            name = cleanSearchText(card.text(7)),
            face = normalizeSearchImageUrl(card.text(14)),
        ),
        stat = Stat(
            view = card.integer(5).toInt(),
            danmaku = card.integer(6).toInt(),
        ),
        duration = parseDurationSeconds(card.text(9)),
        pubdate = card.integer(15),
        contentType = gotoType.ifBlank { "av" },
        navigationUrl = uri,
    )
}

private fun parseAuthorNewCard(card: List<ProtoWire.Field>, param: String): SearchUpItem? {
    val mid = card.integer(11).takeIf { it > 0L } ?: param.toLongOrNull() ?: 0L
    val name = card.text(1)
    if (mid <= 0L && name.isBlank()) return null
    val official = card.message(14)
    val avItems = card.messages(21).mapNotNull { av -> parseEmbeddedAvItem(av, mid, name) }
    val liveStatus = card.integer(28).toInt()
    return SearchUpItem(
        mid = mid,
        uname = name,
        usign = card.text(8),
        upic = card.text(2),
        fans = card.integer(6).toInt(),
        videos = card.integer(10).toInt(),
        level = card.integer(7).toInt(),
        official_verify = if (official.isNotEmpty()) {
            SearchOfficialVerify(
                type = official.integerOrNull(1)?.toInt() ?: -1,
                desc = official.text(2),
            )
        } else null,
        is_senior_member = card.integer(17).toInt(),
        is_live = if (liveStatus > 0) 1 else 0,
        room_id = card.integer(12).takeIf { it > 0L },
        res = avItems.takeIf { it.isNotEmpty() },
    ).cleanupFields()
}

private fun parseUpperCard(card: List<ProtoWire.Field>, param: String): SearchUpItem? {
    val mid = param.toLongOrNull() ?: 0L
    val name = card.text(1)
    if (mid <= 0L && name.isBlank()) return null
    val official = card.message(8)
    val avItems = card.messages(11).mapNotNull { av -> parseEmbeddedAvItem(av, mid, name) }
    val liveStatus = card.integer(6).toInt()
    return SearchUpItem(
        mid = mid,
        uname = name,
        usign = card.text(3),
        upic = card.text(2),
        fans = card.integer(4).toInt(),
        videos = card.integer(5).toInt(),
        level = card.integer(14).toInt(),
        official_verify = if (official.isNotEmpty()) {
            SearchOfficialVerify(
                type = official.integerOrNull(1)?.toInt() ?: -1,
                desc = official.text(2),
            )
        } else null,
        is_senior_member = card.integer(15).toInt(),
        is_live = if (liveStatus > 0) 1 else 0,
        room_id = card.integer(7).takeIf { it > 0L },
        res = avItems.takeIf { it.isNotEmpty() },
    ).cleanupFields()
}

private fun parseEmbeddedAvItem(
    av: List<ProtoWire.Field>,
    mid: Long,
    authorName: String,
): SearchVideoItem? {
    val title = av.text(1)
    val avUri = av.text(3)
    val avParam = av.text(10)
    val aid = extractNumericId(avParam, avUri, "av", "video/")
    val bvid = if (aid > 0L) IdUtils.av2bv(aid) else extractBvid(avUri, avParam)
    if (title.isBlank() || (bvid.isBlank() && aid <= 0L)) return null
    return SearchVideoItem(
        type = av.text(9).ifBlank { "video" },
        id = aid,
        bvid = bvid,
        arcurl = avUri,
        title = title,
        pic = normalizeSearchImageUrl(av.text(2)),
        author = cleanSearchText(authorName),
        play = av.integer(6).toInt(),
        video_review = av.integer(7).toInt(),
        duration = av.text(5),
        pubdate = av.integer(8),
        mid = mid,
    )
}

private fun parseBangumiCard(
    card: List<ProtoWire.Field>,
    param: String,
    uri: String,
): BangumiSearchItem? {
    val rawTitle = card.text(1)
    val seasonId = card.integer(20).takeIf { it > 0L }
        ?: extractNumericId(param, uri, "ss", "season/")
    if (rawTitle.isBlank() || seasonId <= 0L) return null
    val rating = card.doubleOrZero(9).toFloat()
    val vote = card.integer(10).toInt()
    val badges = (card.messages(32) + card.messages(24)).mapNotNull(::parseBangumiBadge)
    return BangumiSearchItem(
        seasonId = seasonId,
        pgcSeasonId = seasonId,
        title = cleanSearchText(rawTitle),
        cover = normalizeSearchImageUrl(card.text(2)),
        areas = card.text(5),
        styles = card.text(33).ifBlank { card.text(7) }.ifBlank { card.text(6) },
        cv = card.text(8),
        staff = card.text(12),
        seasonTypeName = card.text(15),
        mediaType = card.integer(3).toInt(),
        pubTime = card.integer(14),
        mediaScore = if (rating > 0f) MediaScore(score = rating, userCount = vote) else null,
        badges = badges.takeIf { it.isNotEmpty() },
        gotoUrl = uri,
        indexShow = card.text(19),
    )
}

private fun parseOgvInlineCard(
    card: List<ProtoWire.Field>,
    param: String,
    uri: String,
): BangumiSearchItem? {
    val rawTitle = card.text(1)
    val inline = card.message(10)
    val inlineUri = inline.text(1).ifBlank { uri }
    val inlineParam = inline.text(30).ifBlank { param }
    val seasonId = extractNumericId(inlineParam, inlineUri, "ss", "season/")
    if (rawTitle.isBlank() || seasonId <= 0L) return null
    val rating = card.text(13).toFloatOrNull() ?: 0f
    val badges = card.messages(15).mapNotNull(::parseBangumiBadge)
    return BangumiSearchItem(
        seasonId = seasonId,
        pgcSeasonId = seasonId,
        title = cleanSearchText(rawTitle),
        cover = normalizeSearchImageUrl(card.text(2).ifBlank { inline.text(8) }),
        desc = card.text(5),
        mediaScore = if (rating > 0f) MediaScore(score = rating) else null,
        badges = badges.takeIf { it.isNotEmpty() },
        gotoUrl = inlineUri,
    )
}

private fun parseLiveCard(
    card: List<ProtoWire.Field>,
    param: String,
    uri: String,
): LiveRoomSearchItem? {
    val roomId = card.integer(17).takeIf { it > 0L }
        ?: extractNumericId(param, uri, "live/", "roomid=")
    val title = card.text(1)
    if (roomId <= 0L && title.isBlank()) return null
    return LiveRoomSearchItem(
        roomid = roomId,
        title = title,
        uname = card.text(4),
        cover = card.text(2),
        online = card.integer(5).toInt(),
        live_status = 1,
        area_v2_name = card.text(6).ifBlank { card.text(10) },
    ).cleanupFields()
}

private fun parseLiveInlineCard(
    card: List<ProtoWire.Field>,
    param: String,
    uri: String,
): LiveRoomSearchItem? {
    val roomId = card.integer(5).takeIf { it > 0L }
        ?: extractNumericId(param, uri, "live/", "roomid=")
    val title = card.text(1)
    if (roomId <= 0L && title.isBlank()) return null
    val inline = card.message(7)
    val uname = inline.message(5).text(6).ifBlank { inline.message(23).text(2) }
    return LiveRoomSearchItem(
        roomid = roomId,
        uid = card.integer(3),
        title = title,
        uname = uname,
        cover = card.text(2).ifBlank { inline.text(8) },
        online = inline.message(5).integer(1).toInt(),
        live_status = 1,
        area_v2_name = inline.message(5).text(4),
    ).cleanupFields()
}

private fun parseLiveRoomCard(
    card: List<ProtoWire.Field>,
    param: String,
    uri: String,
): LiveRoomSearchItem? {
    val roomId = card.integer(7).takeIf { it > 0L }
        ?: extractNumericId(param, uri, "live/", "roomid=")
    val title = card.text(1)
    if (roomId <= 0L && title.isBlank()) return null
    return LiveRoomSearchItem(
        roomid = roomId,
        uid = card.integer(12),
        title = title,
        uname = card.text(2),
        cover = card.text(3),
        online = card.integer(11).toInt(),
        live_status = card.integer(13).toInt().takeIf { it > 0 } ?: 1,
        short_id = card.integer(8).toInt(),
        area_v2_name = card.text(10),
    ).cleanupFields()
}

private fun parseLiveMasterCard(
    card: List<ProtoWire.Field>,
    param: String,
    uri: String,
): LiveRoomSearchItem? {
    val roomId = card.integer(16).takeIf { it > 0L }
        ?: extractNumericId(param, uri, "live/", "roomid=")
    val title = card.text(1).ifBlank { card.text(2) }
    if (roomId <= 0L && title.isBlank()) return null
    return LiveRoomSearchItem(
        roomid = roomId,
        uid = card.integer(17),
        title = title,
        uname = card.text(2),
        uface = card.text(6).ifBlank { card.text(3) },
        cover = card.text(3).ifBlank { card.text(6) },
        online = card.integer(18).toInt(),
        live_status = card.integer(19).toInt(),
        area_v2_name = card.text(21),
        area_v2_parent_name = card.text(20),
    ).cleanupFields()
}

private fun LiveRoomSearchItem.toMixedVideoItem(uri: String): VideoItem = VideoItem(
    id = roomid,
    bvid = "",
    title = title,
    searchHighlightedTitle = title,
    pic = cover.ifBlank { uface },
    owner = Owner(mid = uid, name = uname, face = uface),
    stat = Stat(view = online),
    contentType = "live_room",
    navigationUrl = uri,
    badges = listOf(VideoContentBadge(text = "直播")),
)

private fun parseCheeseCard(
    card: List<ProtoWire.Field>,
    uri: String,
    param: String,
): VideoItem? {
    val seasonId = card.integer(1).takeIf { it > 0L }
        ?: extractNumericId(param, uri, "ss", "season/")
    val rawTitle = card.text(2)
    if (rawTitle.isBlank() || seasonId <= 0L) return null
    val resolvedUri = card.text(5).ifBlank { uri }.ifBlank {
        "https://www.bilibili.com/cheese/play/ss$seasonId"
    }
    return VideoItem(
        id = seasonId,
        bvid = "",
        title = cleanSearchText(rawTitle),
        searchHighlightedTitle = rawTitle,
        pic = normalizeSearchImageUrl(card.text(3)),
        owner = Owner(name = cleanSearchText(card.text(4))),
        contentType = "ketang",
        navigationUrl = resolvedUri,
        isLessonVideo = true,
        badges = listOf(VideoContentBadge(text = "课堂")),
    )
}

private fun parseArticleCard(
    card: List<ProtoWire.Field>,
    param: String,
): SearchArticleItem? {
    val id = card.integer(9).takeIf { it > 0L } ?: param.toLongOrNull() ?: 0L
    val title = card.text(1)
    if (id <= 0L && title.isBlank()) return null
    val images = card.texts(6).ifEmpty {
        card.text(2).takeIf { it.isNotBlank() }?.let { listOf(it) }.orEmpty()
    }
    return SearchArticleItem(
        id = id,
        mid = card.integer(10),
        title = title,
        description = card.text(12),
        view = card.integer(13).takeIf { it > 0L }?.toInt() ?: card.integer(3).toInt(),
        reply = card.integer(5).toInt(),
        like = card.integer(4).toInt(),
        imageUrls = images,
        categoryName = card.text(15),
        templateId = card.integer(8).toInt(),
    ).cleanupFields()
}

private fun parseCorrectionTipCard(
    card: List<ProtoWire.Field>,
    requestedKeyword: String,
): SearchCorrectionTip? {
    val prefix = card.text(5)
    val content = card.text(6).ifBlank { card.text(1) }
    val suffix = card.text(7)
    if (content.isBlank() && prefix.isBlank()) return null
    return SearchCorrectionTip(
        prefix = prefix,
        content = content,
        suffix = suffix,
        originalQuery = requestedKeyword,
        isQueryCorrect = card.integer(3).toInt() != 0,
    )
}

private fun parseSuggestBadge(fields: List<ProtoWire.Field>): SearchSuggestBadge? {
    val text = fields.text(1).trim()
    if (text.isEmpty()) return null
    return SearchSuggestBadge(
        text = text,
        textColor = fields.text(2),
        textColorNight = fields.text(3),
        bgColor = fields.text(4),
        bgColorNight = fields.text(5),
        borderColor = fields.text(6),
        borderColorNight = fields.text(7),
        bgStyle = fields.integer(8).toInt(),
    )
}

private fun parseBangumiBadge(fields: List<ProtoWire.Field>): BangumiSearchBadge? {
    val text = fields.text(1).trim()
    if (text.isEmpty()) return null
    return BangumiSearchBadge(
        text = text,
        textColor = fields.text(2),
        textColorNight = fields.text(3),
        bgColor = fields.text(4),
        bgColorNight = fields.text(5),
        borderColor = fields.text(6),
        borderColorNight = fields.text(7),
        bgStyle = fields.integer(8).toInt(),
    )
}

private fun parseDurationSeconds(raw: String): Int {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return 0
    if (trimmed.all { it.isDigit() }) return trimmed.toIntOrNull() ?: 0
    val parts = trimmed.split(":")
    return when (parts.size) {
        2 -> (parts[0].toIntOrNull() ?: 0) * 60 + (parts[1].toIntOrNull() ?: 0)
        3 -> (parts[0].toIntOrNull() ?: 0) * 3600 +
            (parts[1].toIntOrNull() ?: 0) * 60 +
            (parts[2].toIntOrNull() ?: 0)
        else -> 0
    }
}

private val BVID_IN_TEXT_REGEX = Regex("""BV[0-9A-Za-z]{10}""")
private fun extractBvid(uri: String, param: String): String {
    return BVID_IN_TEXT_REGEX.find(param)?.value
        ?: BVID_IN_TEXT_REGEX.find(uri)?.value
        ?: ""
}

private fun extractNumericId(primary: String, fallbackUri: String, vararg prefixes: String): Long {
    primary.trim().toLongOrNull()?.takeIf { it > 0L }?.let { return it }
    for (prefix in prefixes) {
        val regex = Regex("""(?:$prefix)(\d+)""", RegexOption.IGNORE_CASE)
        regex.find(primary)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }?.let { return it }
        regex.find(fallbackUri)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }?.let { return it }
    }
    val trailingSegment = Regex("""/(\d+)(?:[?#]|$)""")
    return trailingSegment.find(primary)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
        ?: trailingSegment.find(fallbackUri)?.groupValues?.getOrNull(1)?.toLongOrNull()
        ?: 0L
}

private fun List<ProtoWire.Field>.text(number: Int): String =
    firstOrNull { it.number == number && it.wireType == ProtoWire.WIRE_LENGTH_DELIMITED }
        ?.let(ProtoWire::stringValue)
        .orEmpty()

private fun List<ProtoWire.Field>.texts(number: Int): List<String> =
    filter { it.number == number && it.wireType == ProtoWire.WIRE_LENGTH_DELIMITED }
        .map(ProtoWire::stringValue)
        .filter { it.isNotBlank() }

private fun List<ProtoWire.Field>.integer(number: Int): Long =
    firstOrNull { it.number == number && it.wireType == ProtoWire.WIRE_VARINT }?.varint ?: 0L

private fun List<ProtoWire.Field>.integerOrNull(number: Int): Long? =
    firstOrNull { it.number == number && it.wireType == ProtoWire.WIRE_VARINT }?.varint

private fun List<ProtoWire.Field>.doubleOrZero(number: Int): Double =
    firstOrNull { it.number == number && it.wireType == ProtoWire.WIRE_FIXED64 }
        ?.let(ProtoWire::doubleValue)
        ?: 0.0

private fun List<ProtoWire.Field>.message(number: Int): List<ProtoWire.Field> =
    firstOrNull { it.number == number && it.wireType == ProtoWire.WIRE_LENGTH_DELIMITED }
        ?.let { ProtoWire.parseFields(it.bytes) }
        .orEmpty()

private fun List<ProtoWire.Field>.messages(number: Int): List<List<ProtoWire.Field>> =
    filter { it.number == number && it.wireType == ProtoWire.WIRE_LENGTH_DELIMITED }
        .map { ProtoWire.parseFields(it.bytes) }
