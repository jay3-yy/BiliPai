package com.android.purebilibili.feature.home.components.cards

import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.data.model.response.VideoRights

internal fun resolveVideoPremiumBadgeLabel(
    rights: VideoRights?
): String? {
    if (rights == null) return null
    if (rights.ugcPay > 0 || rights.ugcPayPreview > 0) return com.android.purebilibili.feature.home.w11HomeStr(com.android.purebilibili.R.string.w11_badge_charge_exclusive, "充电专属")
    if (rights.pay > 0 || rights.arcPay > 0) return com.android.purebilibili.feature.home.w11HomeStr(com.android.purebilibili.R.string.w11_badge_paid, "付费")
    return null
}

internal fun resolveVideoPremiumBadgeLabel(
    video: VideoItem
): String? {
    if (video.isChargingArc ||
        video.isUpowerExclusive ||
        video.isUpowerExclusiveWithQa ||
        video.elecArcType == 1 ||
        video.chargingPay?.level != null ||
        video.badges.any { it.text.contains("充电") }
    ) {
        return com.android.purebilibili.feature.home.w11HomeStr(com.android.purebilibili.R.string.w11_badge_charge_exclusive, "充电专属")
    }
    return resolveVideoPremiumBadgeLabel(video.rights)
}
