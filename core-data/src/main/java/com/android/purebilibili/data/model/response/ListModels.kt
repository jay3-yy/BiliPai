package com.android.purebilibili.data.model.response

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.descriptors.element
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.encoding.decodeStructure
import kotlinx.serialization.encoding.encodeStructure
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * 核心列表模型 - 视频、推荐、热门、分区相关
 * 
 * 注意：直播、收藏夹、历史记录相关模型已拆分到独立文件：
 * - LiveModels.kt: 直播相关
 * - FavoriteModels.kt: 收藏夹和稍后再看相关
 * - HistoryModels.kt: 历史记录相关
 */

// --- 0. 通用简单响应（用于操作类接口如关注/收藏）---
@Serializable
data class SimpleApiResponse(
    val code: Int = 0,
    val message: String = "",
    val ttl: Int = 0
)

// --- 0.1 关注关系响应 ---
@Serializable
data class RelationResponse(
    val code: Int = 0,
    val message: String = "",
    val data: RelationData? = null
)

@Serializable
data class RelationData(
    val mid: Long = 0,
    val attribute: Int = 0,
    val mtime: Long = 0,
    val tag: List<Int>? = null,
    val special: Int = 0
) {
    val isFollowing: Boolean get() = attribute == 2 || attribute == 6
}

@Serializable
data class RelationTagItem(
    val tagid: Long = 0,
    val name: String = "",
    val count: Int = 0,
    val tip: String = ""
)

@Serializable
data class RelationTagsResponse(
    val code: Int = 0,
    val message: String = "",
    val ttl: Int = 0,
    val data: List<RelationTagItem> = emptyList()
)

@Serializable
data class RelationTagUserResponse(
    val code: Int = 0,
    val message: String = "",
    val ttl: Int = 0,
    val data: Map<String, String> = emptyMap()
)

@Serializable
data class RelationTagMembersResponse(
    val code: Int = 0,
    val message: String = "",
    val ttl: Int = 0,
    val data: List<RelationTagMemberItem> = emptyList()
)

@Serializable
data class RelationTagMemberItem(
    val mid: Long = 0
)

@Serializable
data class RelationBlacksResponse(
    val code: Int = 0,
    val message: String = "",
    val ttl: Int = 0,
    val data: RelationBlacksData = RelationBlacksData()
)

@Serializable
data class RelationBlacksData(
    val list: List<FollowingUser> = emptyList(),
    val total: Int = 0,
    val re_version: Int = 0
)

// --- 0.2 收藏状态响应 ---
@Serializable
data class FavouredResponse(
    val code: Int = 0,
    val message: String = "",
    val data: FavouredData? = null
)

@Serializable
data class FavouredData(
    val count: Int = 0,
    val favoured: Boolean = false
)

// --- 0.3 点赞状态响应 ---
@Serializable
data class HasLikedResponse(
    val code: Int = 0,
    val message: String = "",
    val data: Int = 0
)

// --- 0.3.1 视频交互关系响应 ---
@Serializable
data class VideoRelationResponse(
    val code: Int = 0,
    val message: String = "",
    val data: VideoRelationData? = null
)

@Serializable
data class VideoRelationData(
    val attention: Boolean = false,
    val favorite: Boolean = false,
    @SerialName("season_fav")
    val seasonFav: Boolean = false,
    val like: Boolean = false,
    val dislike: Boolean = false,
    val coin: Int = 0
)

// --- 0.4 投币状态响应 ---
@Serializable
data class HasCoinedResponse(
    val code: Int = 0,
    val message: String = "",
    val data: CoinedData? = null
)

@Serializable
data class CoinedData(
    val multiply: Int = 0
)

// --- 0.5 关注列表响应 ---
@Serializable
data class FollowingsResponse(
    val code: Int = 0,
    val message: String = "",
    val data: FollowingsData? = null
)

@Serializable
data class FollowingsData(
    val list: List<FollowingUser>? = null,
    val total: Int = 0
)

@Serializable
data class RelationTagFollowingsResponse(
    val code: Int = 0,
    val message: String = "",
    val ttl: Int = 0,
    val data: List<FollowingUser> = emptyList()
)

@Serializable
data class FollowingUser(
    val mid: Long = 0,
    val uname: String = "",
    val face: String = "",
    val sign: String = "",
    val mtime: Long = 0,
    @SerialName("official_verify")
    val officialVerify: OfficialVerify = OfficialVerify(),
    val vip: FollowingVip? = null,
)

@Serializable
data class FollowingVip(
    val vipType: Int = 0,
    val vipStatus: Int = 0,
)

// --- 1. 核心通用视频模型 (UI层使用) ---
@Serializable
data class VideoItem(
    val id: Long = 0,
    val bvid: String = "",
    val dynamicId: String = "", // Home Follow 动态卡片跳转详情用
    val trackId: String = "", // 推荐流卡片追踪 ID
    val aid: Long = 0,   // [修复] 新增 aid 字段，移动端推荐流可能只返回 aid
    val cid: Long = 0,   //  明确的 CID 字段，用于播放
    val title: String = "",
    val searchHighlightedTitle: String = "",
    val pic: String = "",
    val pic43: String = "",
    val owner: Owner = Owner(),
    val stat: Stat = Stat(),
    val tid: Int = 0,
    val tname: String = "",
    val duration: Int = 0,
    val progress: Int = -1,
    val view_at: Long = 0,
    val pubdate: Long = 0,
    val isVertical: Boolean = false,  //  是否为竖屏视频
    val isFollowed: Boolean = false,  //  是否已关注该 UP 主(web 推荐接口的 is_followed)
    val isCollectionResource: Boolean = false,
    val collectionId: Long = 0,
    val collectionMid: Long = 0,
    val collectionMediaCount: Int = 0,
    val collectionSubtitle: String = "",
    val rights: VideoRights? = null,
    val recommendationFeedback: RecommendationFeedbackMetadata? = null,
    val contentType: String = "",
    val navigationUrl: String = "",
    @SerialName("is_union_video")
    @Serializable(with = FlexibleIntSerializer::class)
    val isUnionVideo: Int = 0,
    @SerialName("is_cooperation")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val cooperation: Boolean = false,
    @SerialName("is_steins")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isSteins: Boolean = false,
    @SerialName("is_lesson_video")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isLessonVideo: Boolean = false,
    @SerialName("is_charging_arc")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargingArc: Boolean = false,
    @SerialName("is_charge_video")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargeVideo: Boolean = false,
    @SerialName("is_upower_exclusive")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusive: Boolean = false,
    @SerialName("is_upower_exclusive_with_qa")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusiveWithQa: Boolean = false,
    @SerialName("elec_arc_type")
    @Serializable(with = FlexibleIntSerializer::class)
    val elecArcType: Int = 0,
    @SerialName("charging_pay")
    val chargingPay: WatchLaterChargingPay? = null,
    @SerialName("pgc_label")
    val pgcLabel: String? = null,
    val badges: List<VideoContentBadge> = emptyList(),
    val recommendationReason: String = "",
    val episodeId: Long = 0L,
    /** 收藏和稍后再看的接口可分别省略两个计数。 */
    val playbackCounts: VideoPlaybackCounts? = null,
) {
    fun resolvePlaybackCounts(): VideoPlaybackCounts = playbackCounts ?: VideoPlaybackCounts(
        view = stat.view.takeIf { it > 0 },
        danmaku = stat.danmaku.takeIf { it > 0 },
    )

    val isCooperation: Boolean
        get() = cooperation || isUnionVideo == 1 || rights?.isCooperation == 1

    val statusLabels: List<String>
        get() = resolveVideoStatusLabels(
            cooperation = isCooperation,
            interactive = isSteins || rights?.isSteinGate == 1,
            course = isLessonVideo || contentType == "ketang",
            charging = isChargingArc || isChargeVideo || isUpowerExclusive || isUpowerExclusiveWithQa ||
                elecArcType == 1 || chargingPay?.level != null ||
                (rights?.ugcPay ?: 0) > 0 || (rights?.ugcPayPreview ?: 0) > 0,
            paid = (rights?.pay ?: 0) > 0 || (rights?.arcPay ?: 0) > 0,
            serverLabels = listOfNotNull(pgcLabel) + badges.map { it.text } +
                (if (isVertical) listOf("竖屏") else emptyList()) +
                when (contentType) {
                    "live_room" -> listOf("直播")
                    "picture" -> listOf("动态")
                    "bangumi" -> listOf("番剧")
                    else -> emptyList()
                },
        )
}

@Serializable
data class VideoPlaybackCounts(
    val view: Int? = null,
    val danmaku: Int? = null,
)

@Serializable
data class RecommendationFeedbackMetadata(
    val goto: String = "",
    val param: String = "",
    val reasons: List<RecommendationFeedbackReason> = emptyList(),
    val supportsServerSync: Boolean = false,
    val trackId: String = "",
    val spmid: String = "tm.recommend.0.0",
    val creatorMid: Long = 0L,
    val rid: Long = 0L,
    val tagId: Long = 0L,
    val reportData: String = "",
)

@Serializable
data class RecommendationFeedbackReason(
    val id: Long? = null,
    val name: String = "",
    val toast: String = "",
    val type: RecommendationFeedbackType = RecommendationFeedbackType.DISLIKE,
    val localAction: RecommendationFeedbackLocalAction = RecommendationFeedbackLocalAction.VIDEO_ONLY
)

@Serializable
enum class RecommendationFeedbackType {
    DISLIKE,
    FEEDBACK
}

@Serializable
enum class RecommendationFeedbackLocalAction {
    VIDEO_ONLY,
    CREATOR,
    CATEGORY,
    SIMILAR_CONTENT
}

@Serializable
data class VideoRights(
    val pay: Int = 0,
    @SerialName("arc_pay")
    val arcPay: Int = 0,
    @SerialName("ugc_pay")
    val ugcPay: Int = 0,
    @SerialName("ugc_pay_preview")
    val ugcPayPreview: Int = 0,
    @SerialName("pay_free_watch")
    val payFreeWatch: Int = 0,
    @SerialName("is_cooperation")
    @Serializable(with = FlexibleIntSerializer::class)
    val isCooperation: Int = 0,
    @SerialName("is_stein_gate")
    @Serializable(with = FlexibleIntSerializer::class)
    val isSteinGate: Int = 0
)

@Serializable
data class Owner(
    val mid: Long = 0,
    val name: String = "",
    val face: String = ""
)

@Serializable(with = StatSerializer::class)
data class Stat(
    val view: Int = 0,
    val danmaku: Int = 0,
    val reply: Int = 0,
    val like: Int = 0,
    val coin: Int = 0,
    val favorite: Int = 0,
    val share: Int = 0,
    val replyKnown: Boolean = false
) {
    /** Distinguishes an explicit server zero ("reply": 0) from an omitted or default field. */
    val knownReplyCount: Int?
        get() = if (replyKnown || reply > 0) reply.coerceAtLeast(0) else null
}

object StatSerializer : KSerializer<Stat> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor(
        "com.android.purebilibili.data.model.response.Stat"
    ) {
        element<Int>("view", isOptional = true)
        element<Int>("danmaku", isOptional = true)
        element<Int>("reply", isOptional = true)
        element<Int>("like", isOptional = true)
        element<Int>("coin", isOptional = true)
        element<Int>("favorite", isOptional = true)
        element<Int>("share", isOptional = true)
    }

    override fun deserialize(decoder: Decoder): Stat {
        if (decoder is JsonDecoder) {
            val element = decoder.decodeJsonElement()
            val obj = element as? JsonObject ?: return Stat()
            fun intField(name: String): Int? {
                val raw = obj[name]
                if (raw == null || raw is JsonNull) return null
                val primitive = raw as? JsonPrimitive ?: return null
                return primitive.intOrNull ?: primitive.content.toIntOrNull()
            }
            val replyValue = intField("reply")
            return Stat(
                view = intField("view") ?: 0,
                danmaku = intField("danmaku") ?: 0,
                reply = replyValue ?: 0,
                like = intField("like") ?: 0,
                coin = intField("coin") ?: 0,
                favorite = intField("favorite") ?: 0,
                share = intField("share") ?: 0,
                replyKnown = replyValue != null,
            )
        }
        var view = 0
        var danmaku = 0
        var reply = 0
        var like = 0
        var coin = 0
        var favorite = 0
        var share = 0
        var replyKnown = false
        decoder.decodeStructure(descriptor) {
            while (true) {
                when (val index = decodeElementIndex(descriptor)) {
                    0 -> view = decodeIntElement(descriptor, 0)
                    1 -> danmaku = decodeIntElement(descriptor, 1)
                    2 -> {
                        reply = decodeIntElement(descriptor, 2)
                        replyKnown = true
                    }
                    3 -> like = decodeIntElement(descriptor, 3)
                    4 -> coin = decodeIntElement(descriptor, 4)
                    5 -> favorite = decodeIntElement(descriptor, 5)
                    6 -> share = decodeIntElement(descriptor, 6)
                    CompositeDecoder.DECODE_DONE -> break
                }
            }
        }
        return Stat(
            view = view,
            danmaku = danmaku,
            reply = reply,
            like = like,
            coin = coin,
            favorite = favorite,
            share = share,
            replyKnown = replyKnown,
        )
    }

    override fun serialize(encoder: Encoder, value: Stat) {
        encoder.encodeStructure(descriptor) {
            encodeIntElement(descriptor, 0, value.view)
            encodeIntElement(descriptor, 1, value.danmaku)
            encodeIntElement(descriptor, 2, value.reply)
            encodeIntElement(descriptor, 3, value.like)
            encodeIntElement(descriptor, 4, value.coin)
            encodeIntElement(descriptor, 5, value.favorite)
            encodeIntElement(descriptor, 6, value.share)
        }
    }
}

// --- 2. 通用列表响应包装类 ---
@Serializable
data class ListResponse<T>(
    val code: Int = 0,
    val message: String = "",
    val data: ListData<T>? = null
)

@Serializable
data class ListData<T>(
    val list: List<T>? = null,
    val medias: List<T>? = null
)

// --- 3. 推荐视频 Response ---
@Serializable
data class RecommendResponse(
    val code: Int = 0,
    val message: String = "",
    val ttl: Int = 0,
    val data: RecommendData? = null
)

@Serializable
data class RecommendData(
    val item: List<RecommendItem>? = null
)

@Serializable
data class RecommendItem(
    val id: Long = 0,
    val bvid: String? = null,
    val cid: Long? = null,
    val goto: String? = null,
    val uri: String? = null,
    val pic: String? = null,
    @SerialName("pic_4_3") val pic43: String? = null,
    val title: String? = null,
    val duration: Int? = null,
    val pubdate: Long? = null,
    val owner: RecommendOwner? = null,
    val stat: RecommendStat? = null,
    val tid: Int = 0,
    val tname: String = "",
    //  [新增] 视频尺寸信息 (用于判断竖屏视频)
    val dimension: Dimension? = null,
    @SerialName("charging_pay") val chargingPay: WatchLaterChargingPay? = null,
    @SerialName("pgc_label") val pgcLabel: String? = null,
    val badges: List<VideoContentBadge> = emptyList(),
    val rights: VideoRights? = null,
    //  [新增] 是否已关注该 UP 主(推荐流过滤已关注豁免用; 接口返回 0/1 整数)
    @SerialName("is_followed")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isFollowed: Boolean = false,
    @SerialName("rcmd_reason")
    @Serializable(with = RecommendationReasonSerializer::class)
    val recommendationReason: String = "",
    val param: String = "",
    @SerialName("ad_info") val adInfo: kotlinx.serialization.json.JsonElement? = null,
    /** 广告卡标记，官方 App 用 "cm" 表示商业推广。 */
    @SerialName("card_type") val cardType: String = "",
    /** 商业化信息，非空通常代表广告或推广内容。 */
    @SerialName("business_info") val businessInfo: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("is_steins")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isSteins: Boolean = false,
    @SerialName("is_lesson_video")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isLessonVideo: Boolean = false,
    @SerialName("is_charging_arc")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargingArc: Boolean = false,
    @SerialName("is_charge_video")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargeVideo: Boolean = false,
    @SerialName("is_upower_exclusive")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusive: Boolean = false,
    @SerialName("is_upower_exclusive_with_qa")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusiveWithQa: Boolean = false,
    @SerialName("elec_arc_type")
    @Serializable(with = FlexibleIntSerializer::class)
    val elecArcType: Int = 0,
    @SerialName("is_union_video")
    @Serializable(with = FlexibleIntSerializer::class)
    val isUnionVideo: Int = 0,
    @SerialName("is_cooperation")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val cooperation: Boolean = false
) {
    /** 与 [MobileFeedItem.isSupportedRecommendation] 同口径：广告与非常规卡片一律丢弃。 */
    val isSupportedRecommendation: Boolean
        get() = adInfo == null &&
            businessInfo == null &&
            cardType != "cm" &&
            goto.orEmpty().ifBlank { "av" } in setOf("av", "bangumi", "picture")

    fun toVideoItem(): VideoItem {
        val type = goto.orEmpty().ifBlank { "av" }
        val episode = if (type == "bangumi") recommendationEpisodeId(param, uri.orEmpty()) else 0L
        val dynamic = if (type == "picture") recommendationDynamicId(param, uri.orEmpty()) else ""
        return VideoItem(
            id = id,
            bvid = when (type) {
                "bangumi" -> episode.takeIf { it > 0 }?.let { "bangumi:$it" }.orEmpty()
                "picture" -> dynamic.takeIf(String::isNotBlank)?.let { "dynamic:$it" }.orEmpty()
                "av" -> bvid.orEmpty()
                else -> ""
            },
            contentType = type,
            navigationUrl = uri.orEmpty(),
            episodeId = episode,
            dynamicId = dynamic,
            aid = if (type == "av") id else 0L,  // [修复] 填充 aid (id 通常就是 aid)
            cid = if (type == "av") cid ?: 0L else 0L,
            title = title ?: "",
            pic = pic ?: "",
            pic43 = pic43.orEmpty(),
            owner = Owner(mid = owner?.mid ?: 0, name = owner?.name ?: "", face = owner?.face ?: ""),
            stat = Stat(
                view = requestStatConvert(stat?.view),
                like = requestStatConvert(stat?.like),
                danmaku = requestStatConvert(stat?.danmaku),
                reply = requestStatConvert(stat?.reply)
            ),
            tid = tid,
            tname = tname,
            duration = if (type == "picture") 0 else duration ?: 0,
            pubdate = pubdate ?: 0L,
            isVertical = dimension?.isVertical == true,
            isFollowed = isFollowed || isFollowedRecommendationReason(recommendationReason),
            recommendationReason = recommendationReasonLabel(recommendationReason),
            isSteins = isSteins,
            isLessonVideo = isLessonVideo,
            isChargingArc = isChargingArc || isChargeVideo,
            isUpowerExclusive = isUpowerExclusive,
            isUpowerExclusiveWithQa = isUpowerExclusiveWithQa,
            elecArcType = elecArcType,
            isUnionVideo = isUnionVideo,
            cooperation = cooperation,
            rights = rights, chargingPay = chargingPay, pgcLabel = pgcLabel, badges = badges
        )
    }
    private fun requestStatConvert(num: Long?): Int = num?.toInt() ?: 0
}

@Serializable
data class RecommendOwner(
    val mid: Long = 0,
    val name: String = "",
    val face: String = ""
)

@Serializable
data class RecommendStat(
    val view: Long = 0,
    val like: Long = 0,
    val danmaku: Long = 0,
    val reply: Long = 0
)

// --- 4. 热门视频 Response ---
@Serializable
data class PopularResponse(
    val code: Int = 0,
    val message: String = "",
    val data: PopularData? = null
)

@Serializable
data class PopularData(
    val list: List<PopularItem>? = null,
    val no_more: Boolean = false
)

@Serializable
data class PopularItem(
    val aid: Long = 0,
    val bvid: String = "",
    val cid: Long = 0,
    val tid: Int = 0,
    val tname: String = "",
    val pic: String = "",
    @SerialName("cover43") val cover43: String = "",
    val title: String = "",
    val duration: Int = 0,
    val pubdate: Long = 0,
    val owner: Owner = Owner(),
    val stat: PopularStat = PopularStat(),
    val rights: VideoRights? = null,
    @SerialName("is_charging_arc")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargingArc: Boolean = false,
    @SerialName("is_charge_video")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargeVideo: Boolean = false,
    @SerialName("is_upower_exclusive")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusive: Boolean = false,
    @SerialName("is_upower_exclusive_with_qa")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusiveWithQa: Boolean = false,
    @SerialName("elec_arc_type")
    @Serializable(with = FlexibleIntSerializer::class)
    val elecArcType: Int = 0,
    @SerialName("charging_pay") val chargingPay: WatchLaterChargingPay? = null,
    @SerialName("pgc_label") val pgcLabel: String? = null,
    val badges: List<VideoContentBadge> = emptyList()
) {
    fun toVideoItem(): VideoItem {
        val resolvedAid = if (aid > 0) aid else cid
        return VideoItem(
            id = resolvedAid,
            bvid = bvid,
            aid = resolvedAid,
            cid = cid,
            title = title,
            pic = pic,
            pic43 = cover43,
            owner = owner,
            stat = Stat(
                view = stat.view,
                like = stat.like,
                danmaku = stat.danmaku,
                reply = stat.reply,
                coin = stat.coin,
                favorite = stat.favorite,
                share = stat.share
            ),
            tid = tid,
            tname = tname,
            duration = duration,
            pubdate = pubdate,
            isChargingArc = isChargingArc || isChargeVideo,
            isUpowerExclusive = isUpowerExclusive,
            isUpowerExclusiveWithQa = isUpowerExclusiveWithQa,
            elecArcType = elecArcType,
            rights = rights, chargingPay = chargingPay, pgcLabel = pgcLabel, badges = badges
        )
    }
}

@Serializable
data class PopularStat(
    val view: Int = 0,
    val like: Int = 0,
    val danmaku: Int = 0,
    val reply: Int = 0,
    val coin: Int = 0,
    val favorite: Int = 0,
    val share: Int = 0
)

@Serializable
data class RankingResponse(
    val code: Int = 0,
    val message: String = "",
    val data: RankingData? = null
)

@Serializable
data class RankingData(
    val note: String = "",
    val list: List<PopularItem>? = null
)

@Serializable
data class PopularPreciousResponse(
    val code: Int = 0,
    val message: String = "",
    val data: PopularPreciousData? = null
)

@Serializable
data class PopularPreciousData(
    val title: String = "",
    val media_id: Long = 0,
    val explain: String = "",
    val list: List<PopularItem>? = null
)

@Serializable
data class PopularSeriesListResponse(
    val code: Int = 0,
    val message: String = "",
    val data: PopularSeriesListData? = null
)

@Serializable
data class PopularSeriesListData(
    val list: List<PopularSeriesPeriod>? = null
)

@Serializable
data class PopularSeriesPeriod(
    val number: Int = 0,
    val subject: String = "",
    val status: Int = 0,
    val name: String = ""
)

@Serializable
data class PopularSeriesOneResponse(
    val code: Int = 0,
    val message: String = "",
    val data: PopularSeriesOneData? = null
)

@Serializable
data class PopularSeriesOneData(
    val config: PopularSeriesConfig? = null,
    val reminder: String = "",
    val list: List<PopularItem>? = null
)

@Serializable
data class PopularSeriesConfig(
    val id: Long = 0,
    val type: String = "",
    val number: Int = 0,
    val subject: String = "",
    val stime: Long = 0,
    val etime: Long = 0,
    val status: Int = 0,
    val name: String = "",
    val label: String = "",
    val hint: String = "",
    val color: Int = 0,
    val cover: String = "",
    val share_title: String = "",
    val share_subtitle: String = "",
    val media_id: Long = 0
)

// --- 5. 分区视频 Response ---
@Serializable
data class DynamicRegionResponse(
    val code: Int = 0,
    val message: String = "",
    val data: DynamicRegionData? = null
)

@Serializable
data class DynamicRegionData(
    val archives: List<DynamicRegionItem>? = null
)

@Serializable
data class DynamicRegionItem(
    val aid: Long = 0,
    val bvid: String = "",
    val cid: Long = 0,
    val tid: Int = 0,
    val tname: String = "",
    val pic: String = "",
    @SerialName("cover43") val cover43: String = "",
    val title: String = "",
    val duration: Int = 0,
    val pubdate: Long = 0,
    val owner: Owner = Owner(),
    val stat: DynamicRegionStat = DynamicRegionStat(),
    @SerialName("is_charging_arc")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargingArc: Boolean = false,
    @SerialName("is_charge_video")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargeVideo: Boolean = false,
    @SerialName("is_upower_exclusive")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusive: Boolean = false,
    @SerialName("is_upower_exclusive_with_qa")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusiveWithQa: Boolean = false,
    @SerialName("elec_arc_type")
    @Serializable(with = FlexibleIntSerializer::class)
    val elecArcType: Int = 0,
    @SerialName("charging_pay") val chargingPay: WatchLaterChargingPay? = null,
    @SerialName("pgc_label") val pgcLabel: String? = null,
    val badges: List<VideoContentBadge> = emptyList(),
    val rights: VideoRights? = null
) {
     fun toVideoItem(): VideoItem {
        return VideoItem(
            id = cid,
            bvid = bvid,
            aid = aid,  // [修复] 使用实际的 aid 字段
            cid = cid,
            title = title,
            pic = pic,
            pic43 = cover43,
            owner = owner,
            stat = Stat(
                view = stat.view,
                like = stat.like,
                danmaku = stat.danmaku,
                reply = stat.reply,
                coin = stat.coin,
                favorite = stat.favorite,
                share = stat.share
            ),
            tid = tid,
            tname = tname,
            duration = duration,
            pubdate = pubdate,
            isChargingArc = isChargingArc || isChargeVideo,
            isUpowerExclusive = isUpowerExclusive,
            isUpowerExclusiveWithQa = isUpowerExclusiveWithQa,
            elecArcType = elecArcType,
            rights = rights, chargingPay = chargingPay, pgcLabel = pgcLabel, badges = badges
        )
    }
}

@Serializable
data class DynamicRegionStat(
    val view: Int = 0,
    val like: Int = 0,
    val danmaku: Int = 0,
    val reply: Int = 0,
    val coin: Int = 0,
    val favorite: Int = 0,
    val share: Int = 0
)

// --- 6. 旧版分区 Response (兼容) ---
@Serializable
data class RegionVideosResponse(
    val code: Int = 0,
    val message: String = "",
    val data: RegionVideosData? = null
)

@Serializable
data class RegionVideosData(
    val archives: List<PopularItem>? = null,
    val page: RegionPage? = null
)

@Serializable
data class RegionPage(
    val count: Int = 0,
    val num: Int = 1,
    val size: Int = 30
)

// --- 7. 移动端推荐流 Response ---
@Serializable
data class MobileFeedResponse(
    val code: Int = 0,
    val message: String = "",
    val data: MobileFeedData? = null
)

@Serializable
data class MobileFeedData(
    val items: List<MobileFeedItem>? = null,
    val config: MobileFeedConfig? = null,
)

/** 服务端回显的当前批次封面形态：column 与 small_cover_wh_ratio（1.33=4:3，1.77778=16:9）。 */
@Serializable
data class MobileFeedConfig(
    val column: Int = 0,
    @SerialName("small_cover_wh_ratio")
    val smallCoverWhRatio: Double = 0.0,
)

@Serializable
data class MobileFeedItem(
    val idx: Long = 0,
    @SerialName("param") val param: String = "",  // 这是 bvid 或 aid
    val goto: String = "",  // "av" 表示视频
    val uri: String = "",
    val cover: String = "",
    val title: String = "",
    val duration: Long = 0,
    val pubdate: Long = 0,
    val args: MobileFeedArgs? = null,
    @SerialName("player_args") val playerArgs: MobileFeedPlayerArgs? = null,
    @SerialName("three_point_v2") val threePointV2: List<MobileFeedThreePoint> = emptyList(),
    @SerialName("cover_left_text_1") val coverLeftText1: String = "",  // 播放量
    @SerialName("cover_left_text_2") val coverLeftText2: String = "",  // 弹幕数
    @SerialName("cover_right_text") val coverRightText: String = "",
    val rights: VideoRights? = null,
    @SerialName("charging_pay") val chargingPay: WatchLaterChargingPay? = null,
    val badges: List<VideoContentBadge> = emptyList(),
    @SerialName("rcmd_reason")
    @Serializable(with = RecommendationReasonSerializer::class)
    val recommendationReason: String = "",
    @SerialName("card_goto") val cardGoto: String = "",
    @SerialName("track_id") val trackId: String = "",
    @SerialName("dislike_report_data") val dislikeReportData: String = "",
    @SerialName("ad_info") val adInfo: kotlinx.serialization.json.JsonElement? = null,
    /** 广告卡标记，官方 App 用 "cm" 表示商业推广。 */
    @SerialName("card_type") val cardType: String = "",
    /** 商业化信息，非空通常代表广告或推广内容。 */
    @SerialName("business_info") val businessInfo: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("desc_button") val descButton: MobileFeedDescButton? = null,
    @SerialName("is_steins")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isSteins: Boolean = false,
    @SerialName("is_lesson_video")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isLessonVideo: Boolean = false,
    @SerialName("is_charging_arc")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargingArc: Boolean = false,
    @SerialName("is_charge_video")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargeVideo: Boolean = false,
    @SerialName("is_upower_exclusive")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusive: Boolean = false,
    @SerialName("is_upower_exclusive_with_qa")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusiveWithQa: Boolean = false,
    @SerialName("elec_arc_type")
    @Serializable(with = FlexibleIntSerializer::class)
    val elecArcType: Int = 0,
    @SerialName("is_union_video")
    @Serializable(with = FlexibleIntSerializer::class)
    val isUnionVideo: Int = 0,
    @SerialName("is_cooperation")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val cooperation: Boolean = false
) {
    val recommendationType: String get() = cardGoto.ifBlank { goto }.ifBlank { "av" }
    val isSupportedRecommendation: Boolean
        get() = adInfo == null &&
            businessInfo == null &&
            cardType != "cm" &&
            recommendationType in setOf("av", "bangumi", "picture")

    fun toVideoItem(): VideoItem {
        val type = recommendationType
        val episode = if (type == "bangumi") recommendationEpisodeId(param, uri) else 0L
        val dynamic = if (type == "picture") recommendationDynamicId(param, uri) else ""
        // [修复] 改进 bvid 提取逻辑
        // 1. 优先从 uri 提取 (格式: bilibili://video/BV1xxx)
        // 2. 如果 param 以 "BV" 开头，使用 param
        // 3. 否则 bvid 置空，依赖 aid 回退
        // uri 可能带 query（?player_width=...），必须先剥离再取路径末段，
        // 否则 bvid 会被污染成 "BV1xx?player_width=1080&..."，后续所有接口请求都失效。
        val extractedBvid = uri.substringAfterLast("/").substringBefore("?")
            .takeIf { it.startsWith("BV") }
            ?: param.takeIf { it.startsWith("BV") }
            ?: ""
        
        // [修复] 获取 aid：优先使用 playerArgs.aid，其次 args.aid，最后尝试解析 param
        val extractedAid = playerArgs?.aid 
            ?: args?.aid 
            ?: param.toLongOrNull() 
            ?: 0L
        
        return VideoItem(
            id = idx,
            // Non-video keys remain distinct for feed diffing; never send them to the AV player.
            bvid = when (type) {
                "bangumi" -> episode.takeIf { it > 0 }?.let { "bangumi:$it" }.orEmpty()
                "picture" -> dynamic.takeIf(String::isNotBlank)?.let { "dynamic:$it" }.orEmpty()
                "av" -> extractedBvid.ifBlank { extractedAid.takeIf { it > 0 }?.let { "av$it" }.orEmpty() }
                else -> ""
            },
            contentType = type,
            navigationUrl = uri,
            episodeId = episode,
            dynamicId = dynamic,
            trackId = trackId,
            aid = if (type == "av") extractedAid else 0L,  // [修复] 填充 aid，用于 bvid 为空时的回退
            cid = if (type == "av") playerArgs?.cid ?: 0L else 0L,
            title = title,
            pic = cover,
            owner = Owner(
                mid = args?.upId ?: 0,
                name = if (type == "av") args?.upName.orEmpty() else descButton?.text.orEmpty().ifBlank { args?.upName.orEmpty() },
                face = args?.upFace ?: ""
            ),
            stat = Stat(
                like = parseRecommendationLikeCount(recommendationReason) ?: 0,
                view = parseStatText(coverLeftText1),
                danmaku = parseStatText(coverLeftText2)
            ),
            // App 端推荐流 args 中 rid/rname 才是真实分区，tid/tname 是视频的首个标签名/标签 ID，不能混作分区。
            tid = args?.rid?.takeIf { it > 0 } ?: 0,
            tname = args?.rname.orEmpty(),
            duration = if (type == "picture") 0 else (playerArgs?.duration?.takeIf { it > 0 } ?: duration).toInt(),
            pubdate = pubdate.takeIf { it > 0L } ?: 0L,
            // App 端推荐的 uri 自带播放尺寸，列表阶段就能确定横竖屏；
            // 详情页首帧据此直接进入正确布局，不必等播放器接口回包。
            isVertical = resolveVerticalVideoFromFeedUri(uri) ?: false,
            isSteins = isSteins,
            isLessonVideo = isLessonVideo,
            isChargingArc = isChargingArc || isChargeVideo,
            isUpowerExclusive = isUpowerExclusive,
            isUpowerExclusiveWithQa = isUpowerExclusiveWithQa,
            elecArcType = elecArcType,
            isUnionVideo = isUnionVideo,
            cooperation = cooperation,
            rights = rights,
            chargingPay = chargingPay,
            // On AV cards this field is duration, not a badge. PiliPlus also gates it by goto.
            pgcLabel = coverRightText.takeIf { type == "bangumi" && it.isNotBlank() },
            badges = badges,
            isFollowed = isFollowedRecommendationReason(recommendationReason),
            recommendationReason = recommendationReasonLabel(recommendationReason),
            recommendationFeedback = run {
                val feedbackGoto = cardGoto.ifBlank { goto }
                val feedbackParam = param.trim().ifBlank {
                    extractedAid.takeIf { type == "av" && it > 0L }?.toString().orEmpty()
                }
                RecommendationFeedbackMetadata(
                    goto = feedbackGoto,
                    param = feedbackParam,
                    trackId = trackId,
                    creatorMid = args?.upId ?: 0L,
                    rid = (args?.rid ?: 0).toLong(),
                    tagId = (args?.tid ?: 0).toLong(),
                    reportData = dislikeReportData,
                    reasons = threePointV2.flatMap { group ->
                        val type = when (group.type) {
                            "feedback" -> RecommendationFeedbackType.FEEDBACK
                            "dislike" -> RecommendationFeedbackType.DISLIKE
                            else -> null
                        } ?: return@flatMap emptyList()
                        group.reasons.mapNotNull { reason ->
                            reason.name.takeIf { it.isNotBlank() }?.let {
                                RecommendationFeedbackReason(
                                    id = reason.id,
                                    name = it,
                                    toast = reason.toast,
                                    type = type,
                                    localAction = resolveRecommendationFeedbackLocalAction(
                                        type = type,
                                        reasonId = reason.id,
                                        reasonName = it
                                    )
                                )
                            }
                        }
                    },
                    supportsServerSync = feedbackGoto.isNotBlank() && feedbackParam.isNotBlank()
                )
            }
        )
    }
    
    // 解析 "123.4万" -> 1234000
    private fun parseStatText(text: String): Int {
        return try {
            when {
                text.contains("万") -> (text.replace("万", "").replace(",", "").toFloat() * 10000).toInt()
                text.contains("亿") -> (text.replace("亿", "").replace(",", "").toFloat() * 100000000).toInt()
                else -> text.replace(",", "").toIntOrNull() ?: 0
            }
        } catch (_: NumberFormatException) { 0 }
    }
}

@Serializable
data class MobileFeedDescButton(val text: String = "")

@Serializable
data class MobileFeedArgs(
    @SerialName("up_id") val upId: Long = 0,
    @SerialName("up_name") val upName: String = "",
    @SerialName("up_face") val upFace: String = "",
    val aid: Long = 0,
    val rid: Int = 0,
    val rname: String = "",
    val tid: Int = 0,
    val tname: String = ""
)

@Serializable
data class MobileFeedThreePoint(
    val title: String = "",
    val type: String = "",
    val reasons: List<MobileFeedFeedbackReason> = emptyList()
)

@Serializable
data class MobileFeedFeedbackReason(
    val id: Long = 0,
    val name: String = "",
    val toast: String = ""
)

fun resolveRecommendationFeedbackLocalAction(
    type: RecommendationFeedbackType,
    reasonId: Long,
    reasonName: String = ""
): RecommendationFeedbackLocalAction {
    if (type == RecommendationFeedbackType.FEEDBACK) {
        return RecommendationFeedbackLocalAction.VIDEO_ONLY
    }
    return when (reasonId) {
        4L -> RecommendationFeedbackLocalAction.CREATOR
        2L, 3L -> RecommendationFeedbackLocalAction.CATEGORY
        12L -> RecommendationFeedbackLocalAction.SIMILAR_CONTENT
        // 服务端 reason id 可能变更；用文案再推断一次，避免全部退化为“仅当前视频”。
        else -> inferRecommendationFeedbackLocalActionFromName(reasonName)
    }
}

fun inferRecommendationFeedbackLocalActionFromName(
    reasonName: String
): RecommendationFeedbackLocalAction {
    val normalized = reasonName.trim().lowercase()
    if (normalized.isBlank()) return RecommendationFeedbackLocalAction.VIDEO_ONLY
    return when {
        normalized.contains("up主") ||
            normalized.startsWith("up:") ||
            normalized.startsWith("up：") ||
            normalized.contains("up主:") ||
            normalized.contains("up主：") -> RecommendationFeedbackLocalAction.CREATOR
        normalized.contains("分区") -> RecommendationFeedbackLocalAction.CATEGORY
        normalized.contains("此类") ||
            normalized.contains("相似") ||
            normalized.contains("过多") ||
            normalized.contains("同类") -> RecommendationFeedbackLocalAction.SIMILAR_CONTENT
        else -> RecommendationFeedbackLocalAction.VIDEO_ONLY
    }
}

@Serializable
data class MobileFeedPlayerArgs(
    val aid: Long = 0,
    val cid: Long = 0,
    val duration: Long = 0
)

// --- 8. App 详情接口（/x/v2/view）：带 cover43 4:3 封面素材 ---
@Serializable
data class AppVideoDetailResponse(
    val code: Int = 0,
    val message: String = "",
    val data: AppVideoDetailData? = null,
)

@Serializable
data class AppVideoDetailData(
    val aid: Long = 0,
    val bvid: String = "",
    val pic: String = "",
    val cover43: String = "",
)
