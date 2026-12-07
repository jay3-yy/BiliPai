package com.android.purebilibili.feature.bangumi

import com.android.purebilibili.data.model.response.BangumiDetail
import com.android.purebilibili.data.model.response.BangumiRights
import com.android.purebilibili.data.model.response.BangumiSection
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/**
 * 在通过 ep_id 进入详情时，路由中的 seasonId 可能是 0 或无效值。
 * 交互动作（追番、跳转播放）应优先使用详情接口返回的真实 seasonId。
 */
fun resolveBangumiActionSeasonId(routeSeasonId: Long, detailSeasonId: Long): Long {
    return if (detailSeasonId > 0) detailSeasonId else routeSeasonId
}

fun resolveBangumiDetailMetaChips(detail: BangumiDetail): List<String> {
    val chips = mutableListOf<String>()
    detail.seasonTypeName.takeIf { it.isNotBlank() }?.let(chips::add)
    detail.publish?.pubTimeShow?.takeIf { it.isNotBlank() }?.let(chips::add)
        ?: detail.publish?.pubTime?.takeIf { it.isNotBlank() }?.let(chips::add)
    detail.areas.orEmpty()
        .mapNotNull { it.name.takeIf(String::isNotBlank) }
        .take(2)
        .forEach(chips::add)
    detail.styles.orEmpty()
        .filter { it.isNotBlank() }
        .take(3)
        .forEach(chips::add)
    detail.newEp?.desc?.takeIf { it.isNotBlank() }?.let(chips::add)
    return chips.distinct()
}

fun resolveBangumiRestrictionLabels(detail: BangumiDetail): List<String> {
    val labels = mutableListOf<String>()
    val rights = detail.rights
    if (rights?.isPreview == 1) labels += localizedString(R.string.w12_pgm_badge_preview, "试看")
    if (rights?.areaLimit == 1) labels += localizedString(R.string.w12_pgm_badge_area_limit, "地区受限")
    if (rights?.allowDownload == 0) labels += localizedString(R.string.w12_pgm_badge_no_download, "不可下载")
    if (rights?.allowReview == 0) labels += localizedString(R.string.w12_pgm_badge_no_review, "暂不可点评")
    if (rights?.allowDanmaku == 0) labels += localizedString(R.string.w12_pgm_badge_no_danmaku, "无弹幕")
    detail.payment?.let { payment ->
        when {
            payment.tip.isNotBlank() -> labels += payment.tip
            payment.price.isNotBlank() -> labels += localizedString(R.string.w12_pgm_badge_paid_fmt, "付费 ${payment.price}", payment.price)
            payment.vipPrice.isNotBlank() -> labels += localizedString(R.string.w12_pgm_badge_vip_price_fmt, "大会员 ${payment.vipPrice}", payment.vipPrice)
            payment.promotion.isNotBlank() -> labels += payment.promotion
            payment.vipPromotion.isNotBlank() -> labels += payment.vipPromotion
        }
    }
    if (detail.userStatus?.vip == 1) labels += localizedString(R.string.w12_vip, "大会员")
    return labels.filter { it.isNotBlank() }.distinct()
}

fun canReviewBangumi(mediaId: Long, rights: BangumiRights?): Boolean {
    return mediaId > 0L && rights?.allowReview != 0
}

fun canShowBangumiDanmaku(rights: BangumiRights?): Boolean {
    return rights?.allowDanmaku != 0
}

fun resolveBangumiSectionTitle(section: BangumiSection, fallbackIndex: Int): String {
    return section.title.takeIf { it.isNotBlank() } ?: localizedString(R.string.w12_pgm_extra_section_fmt, "扩展内容 ${fallbackIndex + 1}", fallbackIndex + 1)
}
