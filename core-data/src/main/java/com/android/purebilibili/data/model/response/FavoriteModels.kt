// 文件路径: data/model/response/FavoriteModels.kt
package com.android.purebilibili.data.model.response

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

/**
 * 收藏夹和稍后再看相关数据模型
 * 从 ListModels.kt 拆分出来，提高代码可维护性
 */

@Serializable
enum class FavFolderSource {
    OWNED,
    SUBSCRIBED
}

// --- 收藏夹列表响应 ---
@Serializable
data class FavFolderResponse(
    val code: Int = 0,
    val message: String = "",
    val data: FavFolderList? = null
)

// --- 收藏夹内容响应 (支持分页) ---
@Serializable
data class FavoriteResourceResponse(
    val code: Int = 0,
    val message: String = "",
    val data: FavoriteResourceData? = null
)

@Serializable
data class FavoriteResourceData(
    val info: FavoriteInfo? = null,
    val medias: List<FavoriteData>? = null,
    val has_more: Boolean = false,
    val ttl: Int = 0
)

@Serializable
data class FavoriteInfoResponse(
    val code: Int = 0,
    val message: String = "",
    val data: FavoriteInfo? = null
)

@Serializable
data class FavoriteInfo(
    val id: Long = 0,
    val fid: Long = 0,
    val mid: Long = 0,
    val title: String = "",
    val cover: String = "",
    val intro: String = "",
    val media_count: Int = 0,
    val attr: Int = 0,
    val fav_state: Int = 0,
    val upper: Upper? = null
)

@Serializable
data class FavFolderList(
    val count: Int = 0,
    val list: List<FavFolder>? = null
)

@Serializable
data class FavFolder(
    val id: Long = 0,
    val fid: Long = 0,
    val mid: Long = 0,
    val title: String = "",
    val cover: String = "",
    val intro: String = "",
    val media_count: Int = 0,
    val attr: Int = 0,
    val fav_state: Int = 0,
    val type: Int = 0,
    val upper: Upper? = null,
    val source: FavFolderSource = FavFolderSource.OWNED
)

/**
 * 收藏内容用于「历史卡时间行」的展示时间戳（Unix 秒）。
 *
 * 收藏夹接口 `x/v3/fav/resource/list` 的 medias 项不返回 `view_at`，
 * 只返回 `fav_time`（收藏时间，秒）。历史卡读取 `VideoItem.view_at`，
 * 因此收藏搜索结果需要把服务端实际给出的时间归一到该字段；
 * 若服务端确实返回了 `view_at` 则优先使用，兼容字段缺失/为 0 的情况。
 */
fun resolveFavoriteDisplayTimeSeconds(viewAt: Long, favTime: Long): Long {
    return viewAt.takeIf { it > 0L } ?: favTime.takeIf { it > 0L } ?: 0L
}

// --- 收藏夹内容单项 ---
@Serializable
data class FavoriteData(
    val id: Long = 0,
    val type: Int = 0,
    val attr: Int = 0,
    val title: String = "",
    val cover: String = "",
    val intro: String = "",
    val media_count: Int = 0,
    val season_id: Long = 0,
    val bv_id: String = "",
    val bvid: String = "",
    val duration: Int = 0,
    val progress: Int = 0,
    val view_at: Long = 0,
    // 收藏时间（Unix 秒），收藏夹接口返回的真实时间字段。
    val fav_time: Long = 0,
    val upper: Upper? = null,
    val cnt_info: CntInfo? = null,
    val ugc: FavoriteUgc? = null,
    val rights: VideoRights? = null,
    @SerialName("is_charging_arc")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargingArc: Boolean = false,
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
    /** 历史卡时间行可用的时间戳（秒）；view_at 缺失时回退到 fav_time。 */
    fun resolveDisplayTimeSeconds(): Long = resolveFavoriteDisplayTimeSeconds(view_at, fav_time)

    /**
     * 收藏搜索结果专用映射：与历史卡共用 `VideoItem.view_at` 时间行，
     * 因此把 [resolveDisplayTimeSeconds] 归一到该字段；普通收藏列表仍用 [toVideoItem]。
     */
    fun toSearchResultVideoItem(): VideoItem =
        toVideoItem().copy(view_at = resolveDisplayTimeSeconds())

    fun toVideoItem(
        ownerFallbackMid: Long = 0L,
        ownerFallbackName: String = "",
        ownerFallbackFace: String = ""
    ): VideoItem {
        val resolvedOwnerMid = upper?.mid?.takeIf { it > 0L } ?: ownerFallbackMid
        val resolvedOwnerName = upper?.name?.takeIf { it.isNotBlank() } ?: ownerFallbackName
        val resolvedOwnerFace = upper?.face?.takeIf { it.isNotBlank() } ?: ownerFallbackFace
        if (type == 21) {
            val resolvedCollectionId = season_id.takeIf { it > 0L } ?: id
            return VideoItem(
                id = id,
                title = title,
                pic = cover,
                owner = Owner(mid = resolvedOwnerMid, name = resolvedOwnerName, face = resolvedOwnerFace),
                stat = Stat(favorite = cnt_info?.collect ?: 0),
                isCollectionResource = true,
                collectionId = resolvedCollectionId,
                collectionMid = resolvedOwnerMid,
                collectionMediaCount = media_count,
                collectionSubtitle = intro
            )
        }
        val resolvedBvid = bvid.ifBlank { bv_id }
        return VideoItem(
            id = id,
            aid = id, // [Fix] FavoriteData.id is equivalent to aid, required for removing favorite
            bvid = resolvedBvid,
            cid = ugc?.first_cid ?: 0L,
            title = title,
            pic = cover,
            owner = Owner(mid = resolvedOwnerMid, name = resolvedOwnerName, face = resolvedOwnerFace),
            stat = Stat(view = cnt_info?.play ?: 0, danmaku = cnt_info?.danmaku ?: 0),
            playbackCounts = VideoPlaybackCounts(view = cnt_info?.play, danmaku = cnt_info?.danmaku),
            duration = duration,
            progress = progress,
            view_at = view_at,
            rights = rights,
            isChargingArc = isChargingArc,
            isUpowerExclusive = isUpowerExclusive,
            isUpowerExclusiveWithQa = isUpowerExclusiveWithQa,
            elecArcType = elecArcType,
            chargingPay = chargingPay,
            pgcLabel = pgcLabel,
            badges = badges,
            isVertical = resolveFavoriteVideoVertical(
                dimension = ugc?.dimension,
                coverUrl = cover
            )
        )
    }
}

@Serializable
data class FavoriteUgc(
    val first_cid: Long = 0,
    val dimension: Dimension? = null
)

@Serializable
data class Upper(
    val mid: Long = 0,
    val name: String = "",
    val face: String = ""
)

@Serializable
data class CntInfo(
    val play: Int? = null,
    val danmaku: Int? = null,
    val collect: Int = 0
)

// --- 稍后再看 Response ---
@Serializable
data class WatchLaterResponse(
    val code: Int = 0,
    val message: String = "",
    val data: WatchLaterData? = null
)

@Serializable
data class WatchLaterData(
    val count: Int = 0,
    val ps: Int = 0,
    val list: List<WatchLaterItem>? = null
)

@Serializable
data class WatchLaterItem(
    val aid: Long = 0,
    val bvid: String? = null,
    val cid: Long? = null,
    val title: String? = null,
    val pic: String? = null,
    val duration: Int? = null,
    val progress: Int? = null,
    val pubdate: Long? = null,
    val owner: WatchLaterOwner? = null,
    val stat: WatchLaterStat? = null,
    @SerialName("redirect_url") val redirectUrl: String? = null,
    @SerialName("is_pgc") val isPgc: Boolean? = null,
    @SerialName("pgc_label") val pgcLabel: String? = null,
    @SerialName("is_pugv") val isPugv: Boolean? = null,
    @SerialName("is_charging_arc")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isChargingArc: Boolean = false,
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
    val rights: WatchLaterRights? = null,
) {
    fun toVideoItem(): VideoItem = VideoItem(
        id = aid,
        aid = aid,
        bvid = bvid.orEmpty(),
        cid = cid ?: 0L,
        title = title.orEmpty(),
        pic = pic.orEmpty(),
        duration = duration ?: 0,
        progress = progress ?: -1,
        owner = Owner(
            mid = owner?.mid ?: 0L,
            name = owner?.name.orEmpty(),
            face = owner?.face.orEmpty(),
        ),
        stat = Stat(
            view = stat?.view ?: 0,
            danmaku = stat?.danmaku ?: 0,
            reply = stat?.reply ?: 0,
            like = stat?.like ?: 0,
            coin = stat?.coin ?: 0,
            favorite = stat?.favorite ?: 0,
            share = stat?.share ?: 0,
        ),
        playbackCounts = VideoPlaybackCounts(view = stat?.view, danmaku = stat?.danmaku),
        pubdate = pubdate ?: 0L,
        rights = VideoRights(
            pay = rights?.pay ?: 0,
            arcPay = rights?.arcPay ?: 0,
            ugcPay = rights?.ugcPay ?: 0,
            ugcPayPreview = rights?.ugcPayPreview ?: 0,
            isCooperation = rights?.isCooperation ?: 0,
            isSteinGate = rights?.isSteinGate ?: 0,
        ),
        isLessonVideo = isPugv == true,
        isChargingArc = isChargingArc,
        isUpowerExclusive = isUpowerExclusive,
        isUpowerExclusiveWithQa = isUpowerExclusiveWithQa,
        elecArcType = elecArcType,
        chargingPay = chargingPay,
        pgcLabel = pgcLabel,
        navigationUrl = redirectUrl.orEmpty(),
    )
}

@Serializable
data class WatchLaterChargingPay(val level: Int? = null)

@Serializable
data class WatchLaterRights(
    val pay: Int? = null,
    @SerialName("arc_pay") val arcPay: Int? = null,
    @SerialName("ugc_pay") val ugcPay: Int? = null,
    @SerialName("ugc_pay_preview") val ugcPayPreview: Int? = null,
    @SerialName("is_cooperation") val isCooperation: Int? = null,
    @SerialName("is_stein_gate") val isSteinGate: Int? = null,
)

@Serializable
data class WatchLaterOwner(
    val mid: Long? = null,
    val name: String? = null,
    val face: String? = null
)

@Serializable
data class WatchLaterStat(
    val view: Int? = null,
    val danmaku: Int? = null,
    val reply: Int? = null,
    val like: Int? = null,
    val coin: Int? = null,
    val favorite: Int? = null,
    val share: Int? = null
)
