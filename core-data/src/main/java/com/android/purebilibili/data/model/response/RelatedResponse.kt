package com.android.purebilibili.data.model.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RelatedResponse(
    val data: List<RelatedVideo>? = null,
    val code: Int = 0,
    val message: String = "",
)

@Serializable
data class RelatedVideo(
    val aid: Long = 0,
    val bvid: String = "",
    val cid: Long = 0,
    val title: String = "",
    val pic: String = "",
    val owner: Owner = Owner(),
    val stat: Stat = Stat(),
    val duration: Int = 0, // 视频时长(秒)
    val pubdate: Long = 0,
    /** null means the lightweight source did not expose trustworthy dimensions. */
    val isVertical: Boolean? = null,
    val rights: VideoRights? = null,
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
) {
    val statusLabels: List<String>
        get() = resolveVideoStatusLabels(
            cooperation = cooperation || isUnionVideo == 1 || rights?.isCooperation == 1,
            interactive = isSteins || rights?.isSteinGate == 1,
            course = isLessonVideo,
            charging = isChargingArc || isUpowerExclusive || isUpowerExclusiveWithQa ||
                elecArcType == 1 || chargingPay?.level != null ||
                (rights?.ugcPay ?: 0) > 0 || (rights?.ugcPayPreview ?: 0) > 0,
            paid = (rights?.pay ?: 0) > 0 || (rights?.arcPay ?: 0) > 0,
            serverLabels = listOfNotNull(pgcLabel) + badges.map { it.text },
        )
}

/** 相关推荐条目与通用 VideoItem 的映射，供目录/详情列表消费。 */
fun RelatedVideo.toVideoItem(): VideoItem = VideoItem(
    id = aid, bvid = bvid, aid = aid, cid = cid, title = title, pic = pic,
    owner = owner, stat = stat, duration = duration, pubdate = pubdate,
    isVertical = isVertical == true,
    rights = rights,
    isUnionVideo = isUnionVideo,
    cooperation = cooperation,
    isSteins = isSteins,
    isLessonVideo = isLessonVideo,
    isChargingArc = isChargingArc,
    isUpowerExclusive = isUpowerExclusive,
    isUpowerExclusiveWithQa = isUpowerExclusiveWithQa,
    elecArcType = elecArcType,
    chargingPay = chargingPay,
    pgcLabel = pgcLabel,
    badges = badges,
)
