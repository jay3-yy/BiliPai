package com.android.purebilibili.data.model.response

import com.android.purebilibili.core.util.HtmlEntityUtils
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import com.android.purebilibili.data.core.R
import com.android.purebilibili.core.util.coreDataLocalizedString

// --- 1. 热搜模型 (保持不变) ---
@Serializable
data class HotSearchResponse(
    val code: Int = 0,
    val message: String = "",
    val data: HotSearchData? = null
)

@Serializable
data class HotSearchData(
    val trending: TrendingData? = null
)

@Serializable
data class TrendingData(
    val list: List<HotItem>? = null
)

@Serializable
data class HotItem(
    val keyword: String = "",
    val show_name: String = "",
    @Serializable(with = FlexibleImageUrlSerializer::class)
    val icon: String = "",
    val show_live_icon: Boolean = false,
    val recommend_reason: String = ""
)

@Serializable
data class SearchTrendingResponse(
    val code: Int = 0,
    val message: String = "",
    @SerialName("top_list")
    val topList: List<HotItem>? = null,
    val list: List<HotItem>? = null,
    val data: SearchTrendingData? = null
)

@Serializable
data class SearchTrendingData(
    @SerialName("top_list")
    val topList: List<HotItem>? = null,
    val list: List<HotItem>? = null
)

@Serializable
data class SearchRecommendResponse(
    val code: Int = 0,
    val message: String = "",
    val data: SearchRecommendData? = null
)

@Serializable
data class SearchRecommendData(
    val list: List<HotItem>? = null
)

// --- 1.1 默认搜索占位词 ---
@Serializable
data class SearchDefaultResponse(
    val code: Int = 0,
    val message: String = "",
    val data: SearchDefaultData? = null
)

@Serializable
data class SearchDefaultData(
    @SerialName("show_name")
    val showName: String = "",
    val url: String = "",
    val name: String = ""
) {
    // show_name may contain promotional/update suffixes; prefer name for submission.
    val keyword: String
        get() = name.trim().ifBlank { showName.trim() }

    val hint: String
        get() = showName.trim().ifBlank { keyword }
}

// --- 2. 搜索结果模型 ---
@Serializable
data class SearchResponse(
    val code: Int = 0,
    val message: String = "",
    val data: SearchData? = null
)

@Serializable
data class SearchData(
    val page: Int = 1,
    val pagesize: Int = 20,
    val numResults: Int = 0,
    val numPages: Int = 0,
    val result: List<SearchResultCategory>? = null
)

@Serializable
data class SearchResultCategory(
    val result_type: String = "",
    val data: List<SearchVideoItem>? = null
)

/** Category payloads from search/all/v2 are heterogeneous, so keep their raw objects here. */
@Serializable
data class SearchAllResponse(
    val code: Int = 0,
    val message: String = "",
    val data: SearchAllData? = null
)

@Serializable
data class SearchAllData(
    val page: Int = 1,
    val pagesize: Int = 20,
    val numResults: Int = 0,
    val numPages: Int = 0,
    val result: List<SearchAllResultCategory>? = null,
    val pageinfo: Map<String, SearchCategoryPageInfo> = emptyMap(),
    val v_voucher: String? = null
)

@Serializable
data class SearchCategoryPageInfo(
    val numResults: Int = 0,
    val total: Int = 0,
    val pages: Int = 0
)

@Serializable
data class SearchAllResultCategory(
    val result_type: String = "",
    val data: List<kotlinx.serialization.json.JsonObject>? = null
)

/** 综合搜索 esports 块：data 首元素内含 contest 列表，字段为驼峰命名（由 MatchContestInfo 备用名兼容）。 */
@Serializable
data class SearchEsportsBlock(
    val contest: List<MatchContestInfo> = emptyList()
)

/** 综合搜索 activity 块（仅保留 live.bilibili.com 直播活动，与 PiliPlus 对齐）。 */
@Serializable
data class SearchActivityItem(
    @Serializable(with = FlexibleLongSerializer::class)
    val id: Long = 0,
    val title: String = "",
    val desc: String = "",
    val cover: String = "",
    val url: String = "",
    @Serializable(with = FlexibleIntSerializer::class)
    val state: Int = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val status: Int = 0,
    val author: String = "",
) {
    fun cleanupFields(): SearchActivityItem = copy(
        title = cleanSearchText(title),
        desc = cleanSearchText(desc),
        cover = normalizeSearchImageUrl(cover),
        author = cleanSearchText(author),
    )
}

//  [新增] 分类搜索响应 (search/type API)
@Serializable
data class SearchTypeResponse(
    val code: Int = 0,
    val message: String = "",
    val data: SearchTypeData? = null
)

@Serializable
data class SearchTypeData(
    val page: Int = 1,
    val pagesize: Int = 20,
    val numResults: Int = 0,
    val numPages: Int = 0,
    val result: List<SearchVideoItem>? = null,  // 直接返回视频列表
    val v_voucher: String? = null
)

@Serializable
data class SearchVideoItem(
    val type: String = "",
    @Serializable(with = FlexibleLongSerializer::class)
    val id: Long = 0,
    @Serializable(with = FlexibleLongSerializer::class)
    val aid: Long = 0,
    @Serializable(with = FlexibleLongSerializer::class)
    val roomid: Long = 0,
    val bvid: String = "",
    val arcurl: String = "",
    val title: String = "",
    val pic: String = "",
    val author: String = "",
    val upic: String = "",
    @Serializable(with = FlexibleIntSerializer::class)
    val play: Int = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val danmaku: Int = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val video_review: Int = 0,
    @Serializable(with = FlexibleStringSerializer::class)
    val duration: String = "",
    //  新增：发布时间戳（秒）
    @Serializable(with = FlexibleLongSerializer::class)
    val pubdate: Long = 0,
    //  [修复] 添加 mid 字段，用于屏蔽过滤
    @Serializable(with = FlexibleLongSerializer::class)
    val mid: Long = 0,
    // 视频分区 id，外部歌单匹配时用于过滤不相关分区
    @SerialName("typeid")
    @Serializable(with = FlexibleIntSerializer::class)
    val typeId: Int = 0,
    @SerialName("is_union_video")
    @Serializable(with = FlexibleIntSerializer::class)
    val isUnionVideo: Int = 0,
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
    @SerialName("is_pay")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isPay: Boolean = false,
    @Serializable(with = FlexibleBooleanSerializer::class)
    val badgepay: Boolean = false,
    @SerialName("is_upower_exclusive")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusive: Boolean = false,
    @SerialName("is_upower_exclusive_with_qa")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isUpowerExclusiveWithQa: Boolean = false,
    @SerialName("elec_arc_type")
    @Serializable(with = FlexibleIntSerializer::class)
    val elecArcType: Int = 0,
    val rights: VideoRights? = null,
    @SerialName("charging_pay") val chargingPay: WatchLaterChargingPay? = null,
    @SerialName("pgc_label") val pgcLabel: String? = null,
    val badges: List<VideoContentBadge> = emptyList()
) {
    fun toVideoItem(): VideoItem {
        val resolvedId = when {
            type == "live_room" && roomid > 0L -> roomid
            id > 0L -> id
            else -> aid
        }
        val resolvedDanmaku = if (danmaku > 0) danmaku else video_review
        val resolvedBadges = badges.ifEmpty {
            when {
                type == "ketang" -> listOf(VideoContentBadge(text = "课堂"))
                type == "live_room" -> listOf(VideoContentBadge(text = "直播"))
                isUnionVideo == 1 -> listOf(VideoContentBadge(text = "合作"))
                else -> emptyList()
            }
        }
        return VideoItem(
            id = resolvedId,
            aid = aid.takeIf { it > 0L } ?: id,
            bvid = bvid,
            title = cleanSearchText(title),
            searchHighlightedTitle = title,

            pic = normalizeSearchImageUrl(pic),
            owner = Owner(mid = mid, name = author, face = normalizeSearchImageUrl(upic)),
            stat = Stat(view = play, danmaku = resolvedDanmaku),
            duration = parseSearchDurationSeconds(duration),
            //  传递发布时间
            pubdate = pubdate,
            contentType = type,
            navigationUrl = arcurl,
            isUnionVideo = isUnionVideo,
            isSteins = isSteins,
            isLessonVideo = isLessonVideo || type == "ketang",
            isChargingArc = isChargingArc || isChargeVideo,
            isUpowerExclusive = isUpowerExclusive,
            isUpowerExclusiveWithQa = isUpowerExclusiveWithQa,
            elecArcType = elecArcType,
            rights = rights ?: if (isPay || badgepay) VideoRights(pay = 1) else null,
            chargingPay = chargingPay,
            pgcLabel = pgcLabel,
            badges = resolvedBadges,
            tid = typeId
        )
    }
}

private val searchEpisodeCountPrefix = Regex("""^共[0-9]+集\s*""")

internal fun parseSearchDurationSeconds(raw: String): Int {
    // 多分集投稿会附带集数，例如「共3集 135:32」，两段格式的分钟数可以超过 59。
    val parts = searchEpisodeCountPrefix.replaceFirst(raw.trim(), "").split(':')
    if (parts.size > 3) return 0
    val total = parts.fold(0L) { seconds, part ->
        val value = part.toIntOrNull()?.takeIf { it >= 0 } ?: return 0
        seconds * 60 + value
    }
    return if (total <= Int.MAX_VALUE) total.toInt() else 0
}

fun cleanSearchText(raw: String): String {
    return HtmlEntityUtils.unescape(raw.replace(Regex("<.*?>"), "")).trim()
}

fun normalizeSearchImageUrl(raw: String): String {
    val text = raw.trim()
    return when {
        text.startsWith("//") -> "https:$text"
        text.startsWith("http://") -> text.replace("http://", "https://")
        else -> text
    }
}

private fun parseFlexibleNumber(raw: String): Double? {
    val text = raw.trim().replace(",", "")
    if (text.isEmpty()) return null
    return when {
        text.endsWith("万") -> text.removeSuffix("万").toDoubleOrNull()?.times(10_000.0)
        text.endsWith("亿") -> text.removeSuffix("亿").toDoubleOrNull()?.times(100_000_000.0)
        else -> text.toDoubleOrNull()
    }
}

object FlexibleLongSerializer : KSerializer<Long> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleLong", PrimitiveKind.LONG)

    override fun serialize(encoder: Encoder, value: Long) {
        encoder.encodeLong(value)
    }

    override fun deserialize(decoder: Decoder): Long {
        if (decoder !is JsonDecoder) return decoder.decodeLong()
        val element = decoder.decodeJsonElement()
        val primitive = element as? JsonPrimitive ?: return 0L
        val content = runCatching { primitive.content }.getOrNull() ?: return 0L
        content.trim().replace(",", "").toLongOrNull()?.let { return it }
        return parseFlexibleNumber(content)?.toLong() ?: 0L
    }
}

object FlexibleIntSerializer : KSerializer<Int> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleInt", PrimitiveKind.INT)

    override fun serialize(encoder: Encoder, value: Int) {
        encoder.encodeInt(value)
    }

    override fun deserialize(decoder: Decoder): Int {
        if (decoder !is JsonDecoder) return decoder.decodeInt()
        val element = decoder.decodeJsonElement()
        val primitive = element as? JsonPrimitive ?: return 0
        val content = runCatching { primitive.content }.getOrNull() ?: return 0
        return parseFlexibleNumber(content)?.toInt() ?: 0
    }
}

object FlexibleStringSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleString", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }

    override fun deserialize(decoder: Decoder): String {
        if (decoder !is JsonDecoder) return decoder.decodeString()
        val element = decoder.decodeJsonElement()
        val primitive = element as? JsonPrimitive ?: return ""
        return runCatching { primitive.content }.getOrNull() ?: ""
    }
}

object FlexibleImageUrlSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleImageUrl", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }

    override fun deserialize(decoder: Decoder): String {
        if (decoder !is JsonDecoder) return decoder.decodeString()
        val element = decoder.decodeJsonElement()
        return extractFlexibleImageUrl(element) ?: ""
    }
}

private val PREFERRED_IMAGE_KEYS = listOf(
    "day", "night", "light", "dark",
    "image", "image_small", "img", "img_url", "url", "src", "default"
)

private fun extractFlexibleImageUrl(element: JsonElement?, depth: Int = 0): String? {
    if (element == null || depth > 8) return null
    return when (element) {
        is JsonPrimitive -> normalizeImageUrlCandidate(runCatching { element.content }.getOrNull())
        is JsonObject -> {
            PREFERRED_IMAGE_KEYS.firstNotNullOfOrNull { key ->
                extractFlexibleImageUrl(element[key], depth + 1)
            } ?: element.values.firstNotNullOfOrNull { child ->
                extractFlexibleImageUrl(child, depth + 1)
            }
        }
        is JsonArray -> element.firstNotNullOfOrNull { child ->
            extractFlexibleImageUrl(child, depth + 1)
        }
        else -> null
    }
}

private fun normalizeImageUrlCandidate(raw: String?): String? {
    val text = raw?.trim().orEmpty()
    if (text.isBlank()) return null
    if (text.equals("null", ignoreCase = true)) return null
    return if (
        text.startsWith("http://") ||
        text.startsWith("https://") ||
        text.startsWith("//") ||
        text.startsWith("/") ||
        text.contains("/")
    ) {
        text
    } else {
        null
    }
}

//  [新增] UP主搜索响应模型
@Serializable
data class SearchUpResponse(
    val code: Int = 0,
    val message: String = "",
    val data: SearchUpData? = null
)

@Serializable
data class SearchArticleResponse(
    val code: Int = 0,
    val message: String = "",
    val data: SearchArticleData? = null
)

@Serializable
data class SearchArticleData(
    val page: Int = 1,
    val pagesize: Int = 20,
    val numResults: Int = 0,
    val numPages: Int = 0,
    val result: List<SearchArticleItem>? = null,
    val v_voucher: String? = null
)

@Serializable
data class SearchArticleItem(
    @Serializable(with = FlexibleLongSerializer::class)
    val id: Long = 0,
    @Serializable(with = FlexibleLongSerializer::class)
    val mid: Long = 0,
    val title: String = "",
    @SerialName("desc")
    val description: String = "",
    @SerialName("pub_time")
    @Serializable(with = FlexibleLongSerializer::class)
    val pubTime: Long = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val view: Int = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val reply: Int = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val like: Int = 0,
    @SerialName("image_urls")
    val imageUrls: List<String> = emptyList(),
    @SerialName("category_name")
    val categoryName: String = "",
    @SerialName("category_id")
    @Serializable(with = FlexibleIntSerializer::class)
    val categoryId: Int = 0,
    @SerialName("templateId")
    @Serializable(with = FlexibleIntSerializer::class)
    val templateId: Int = 0
) {
    fun cleanupFields(): SearchArticleItem {
        return copy(
            title = cleanSearchText(title),
            imageUrls = imageUrls.mapNotNull { url ->
                normalizeImageUrlCandidate(url)?.let { normalized ->
                    normalizeSearchImageUrl(normalized)
                }
            }
        )
    }
}

@Serializable
data class SearchUpData(
    val page: Int = 1,
    val pagesize: Int = 20,
    val numResults: Int = 0,
    val numPages: Int = 0,
    val result: List<SearchUpItem>? = null,
    val v_voucher: String? = null
)

// --- 3.  UP主 搜索结果模型 ---
@Serializable
data class SearchUpItem(
    @Serializable(with = FlexibleLongSerializer::class)
    val mid: Long = 0,
    val uname: String = "",
    val usign: String = "", // 个性签名
    val upic: String = "", // 头像
    @Serializable(with = FlexibleIntSerializer::class)
    val fans: Int = 0, // 粉丝数
    @Serializable(with = FlexibleIntSerializer::class)
    val videos: Int = 0, // 视频数
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 0, // 等级
    val official_verify: SearchOfficialVerify? = null,
    val vip: SearchUpVip? = null,
    @Serializable(with = FlexibleIntSerializer::class)
    val is_senior_member: Int = 0, // 是否硬核会员
    @Serializable(with = FlexibleIntSerializer::class)
    val is_live: Int? = null,
    @Serializable(with = FlexibleLongSerializer::class)
    val room_id: Long? = null,
    val res: List<SearchVideoItem>? = null
) {
    fun cleanupFields(): SearchUpItem {
        val cleanedName = cleanSearchText(uname)
        return this.copy(
            uname = cleanedName,
            usign = cleanSearchText(usign),
            upic = normalizeSearchImageUrl(upic),
            // UP 主搜索附带的视频可能省略作者信息，沿用所属 UP 主补齐。
            res = res?.map { video ->
                video.copy(
                    author = video.author.ifBlank { cleanedName },
                    mid = video.mid.takeIf { it > 0 } ?: mid
                )
            }
        )
    }
}

@Serializable
data class SearchUpVip(
    val type: Int = 0,
    val status: Int = 0,
)

@Serializable
data class SearchTopicResponse(
    val code: Int = 0,
    val message: String = "",
    val data: SearchTopicData? = null
)

@Serializable
data class SearchTopicData(
    val page: Int = 1,
    val pagesize: Int = 20,
    val numResults: Int = 0,
    val numPages: Int = 0,
    val result: List<SearchTopicItem>? = null,
    val v_voucher: String? = null
)

@Serializable
data class SearchTopicItem(
    @SerialName("tp_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val topicId: Long = 0,
    val title: String = "",
    val description: String = "",
    val cover: String = "",
    val author: String = "",
    @SerialName("click")
    @Serializable(with = FlexibleIntSerializer::class)
    val view: Int = 0,
    @Serializable(with = FlexibleLongSerializer::class)
    val pubdate: Long = 0
) {
    fun cleanupFields(): SearchTopicItem {
        return copy(
            title = cleanSearchText(title),
            description = cleanSearchText(description),
            cover = normalizeSearchImageUrl(cover),
            author = cleanSearchText(author)
        )
    }
}

@Serializable
data class SearchPhotoResponse(
    val code: Int = 0,
    val message: String = "",
    val data: SearchPhotoData? = null
)

@Serializable
data class SearchPhotoData(
    val page: Int = 1,
    val pagesize: Int = 20,
    val numResults: Int = 0,
    val numPages: Int = 0,
    val result: List<SearchPhotoItem>? = null,
    val v_voucher: String? = null
)

@Serializable
data class SearchPhotoItem(
    @Serializable(with = FlexibleLongSerializer::class)
    val id: Long = 0,
    @Serializable(with = FlexibleLongSerializer::class)
    val mid: Long = 0,
    val title: String = "",
    val cover: String = "",
    val uname: String = "",
    @Serializable(with = FlexibleIntSerializer::class)
    val count: Int = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val view: Int = 0,
    @Serializable(with = FlexibleIntSerializer::class)
    val like: Int = 0
) {
    fun cleanupFields(): SearchPhotoItem {
        return copy(
            title = cleanSearchText(title),
            cover = normalizeSearchImageUrl(cover),
            uname = cleanSearchText(uname)
        )
    }
}

@Serializable
data class SearchLiveUserResponse(
    val code: Int = 0,
    val message: String = "",
    val data: SearchLiveUserData? = null
)

@Serializable
data class SearchLiveUserData(
    val page: Int = 1,
    val pagesize: Int = 20,
    val numResults: Int = 0,
    val numPages: Int = 0,
    val result: List<SearchLiveUserItem>? = null,
    val v_voucher: String? = null
)

@Serializable
data class SearchLiveUserItem(
    @Serializable(with = FlexibleLongSerializer::class)
    val uid: Long = 0,
    @Serializable(with = FlexibleLongSerializer::class)
    val roomid: Long = 0,
    val uname: String = "",
    val uface: String = "",
    @SerialName("live_status")
    @Serializable(with = FlexibleIntSerializer::class)
    val liveStatus: Int = 0,
    @SerialName("is_live")
    val isLive: Boolean = false,
    @Serializable(with = FlexibleIntSerializer::class)
    val attentions: Int = 0,
    val live_time: String = "",
    @SerialName("area_name") val areaName: String = "",
    val tags: String = ""
) {
    fun cleanupFields(): SearchLiveUserItem {
        return copy(
            uname = cleanSearchText(uname),
            uface = normalizeSearchImageUrl(uface),
            tags = cleanSearchText(tags),
            areaName = cleanSearchText(areaName)
        )
    }
}

@Serializable
data class SearchOfficialVerify(
    val type: Int = -1, // 0: 个人, 1: 机构, -1: 无
    val desc: String = ""
)

// --- 4.  搜索类型枚举 ---
enum class SearchType(val value: String, private val defaultDisplayName: String) {
    ALL("all", "综合"),
    VIDEO("video", "视频"),
    UP("bili_user", "UP主"),
    BANGUMI("media_bangumi", "番剧"),
    MEDIA_FT("media_ft", "影视"),
    LIVE("live_room", "直播间"),
    LIVE_USER("live_user", "主播"),
    ARTICLE("article", "专栏"),
    TOPIC("topic", "话题"),
    PHOTO("photo", "相簿");
    
    val displayName: String
        get() = when (this) {
            ALL -> R.string.cd_srch_all
            VIDEO -> R.string.cd_video
            UP -> R.string.cd_up_creator
            BANGUMI -> R.string.cd_bangumi
            MEDIA_FT -> R.string.cd_cinema
            LIVE -> R.string.cd_live_room
            LIVE_USER -> R.string.cd_streamer
            ARTICLE -> R.string.cd_opus_col
            TOPIC -> R.string.cd_topic
            PHOTO -> R.string.cd_photo_album
            else -> null
        }?.let { coreDataLocalizedString(it, defaultDisplayName) } ?: defaultDisplayName

    companion object {
        fun fromValue(value: String): SearchType {
            return entries.find { it.value == value } ?: VIDEO
        }
    }}

// --- 5.  搜索建议模型 ---
@Serializable
data class SearchSuggestResponse(
    val code: Int = 0,
    val result: SearchSuggestResult? = null
)

@Serializable
data class SearchSuggestResult(
    val tag: List<SearchSuggestTag>? = null
)

@Serializable
data class SearchSuggestTag(
    val term: String = "",
    val value: String = "",    // 搜索建议词
    val name: String = "",     // 显示名称 (可能包含高亮)
    val ref: Int = 0,
    val spid: Int = 0
)

@Serializable
data class SearchSuggestBadge(
    val text: String = "",
    val textColor: String = "",
    val textColorNight: String = "",
    val bgColor: String = "",
    val bgColorNight: String = "",
    val borderColor: String = "",
    val borderColorNight: String = "",
    val bgStyle: Int = 0,
)

enum class SearchSuggestItemType {
    KEYWORD,
    UP,
    PGC,
}

enum class SearchSuggestPreIcon {
    DEFAULT,
    CLOCK,
    SEARCH,
}

data class SearchSuggestItem(
    val keyword: String,
    val richTitle: String = keyword,
    val type: SearchSuggestItemType = SearchSuggestItemType.KEYWORD,
    val cover: String = "",
    val mid: Long = 0L,
    val seasonId: Long = 0L,
    val roomId: Long = 0L,
    val fans: Int = 0,
    val archives: Int = 0,
    val level: Int = 0,
    val isSeniorMember: Boolean = false,
    val officialVerifyType: Int = -1,
    val officialVerifyDesc: String = "",
    val showLiveIcon: Boolean = false,
    val liveLink: String = "",
    val seasonTypeName: String = "",
    val area: String = "",
    val styles: String = "",
    val label: String = "",
    val rating: Double = 0.0,
    val vote: Int = 0,
    val badges: List<SearchSuggestBadge> = emptyList(),
    val preIcon: SearchSuggestPreIcon = SearchSuggestPreIcon.DEFAULT,
    val showFillBackArrow: Boolean = false,
    val rcmdReason: String = "",
    val uri: String = "",
    val gotoType: String = "",
    val param: String = "",
)

data class SearchRelatedQuery(
    val query: String,
    val recommendReason: String = "",
)

data class SearchCorrectionTip(
    val prefix: String = "",
    val content: String = "",
    val suffix: String = "",
    val originalQuery: String = "",
    val isQueryCorrect: Boolean = true,
)

// --- 6. [新增] 直播搜索结果模型 ---
@Serializable
data class LiveRoomSearchResponse(
    val code: Int = 0,
    val message: String = "",
    val data: LiveRoomSearchData? = null
)

@Serializable
data class LiveRoomSearchData(
    val page: Int = 1,
    val pagesize: Int = 20,
    val numResults: Int = 0,
    val numPages: Int = 0,
    val result: List<LiveRoomSearchItem>? = null,
    val v_voucher: String? = null
)

@Serializable
data class LiveRoomSearchItem(
    val roomid: Long = 0,           // 房间号
    val uid: Long = 0,              // 主播 UID
    val title: String = "",         // 直播标题
    val uname: String = "",         // 主播名
    val uface: String = "",         // 主播头像
    val cover: String = "",         // 直播封面 (user_cover)
    val user_cover: String = "",
    val online: Int = 0,            // 在线人数
    val live_status: Int = 0,       // 直播状态 0=未开播 1=直播中 2=轮播
    val short_id: Int = 0,          // 短号
    val area_v2_name: String = "",  // 分区名
    val area_v2_parent_name: String = "", // 父分区名
    val cate_name: String = "",     // 分类名 (备用)
    val tags: String = "",          // 标签
    @SerialName("watched_show") val watchedShow: WatchedShow? = null,
    val hit_columns: List<String>? = null  // 高亮字段
) {
    fun cleanupFields(): LiveRoomSearchItem {
        return this.copy(
            title = cleanSearchText(title),
            uname = cleanSearchText(uname),
            uface = normalizeSearchImageUrl(uface),
            cover = normalizeSearchImageUrl(cover.ifBlank { user_cover }),
            user_cover = normalizeSearchImageUrl(user_cover)
        )
    }
}
