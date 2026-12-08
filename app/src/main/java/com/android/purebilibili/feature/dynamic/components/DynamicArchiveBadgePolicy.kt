package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.data.model.response.ArchiveMajor

internal fun resolveDynamicArchiveBadgeLabel(archive: ArchiveMajor): String? {
    archive.badge?.text?.trim()
        ?.takeIf { it.isNotBlank() && it != "投稿视频" }
        ?.let { return it }
    return if (archive.isChargingArc ||
        archive.isUpowerExclusive ||
        archive.isUpowerExclusiveWithQa ||
        archive.elecArcType == 1 ||
        archive.isUgcpay ||
        archive.ugcPay > 0 ||
        archive.ugcPayPreview > 0
    ) {
        com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_badge_charge_exclusive, "充电专属")
    } else {
        null
    }
}
