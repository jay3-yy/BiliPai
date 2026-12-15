package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.data.model.response.ArchiveMajor

internal fun resolveDynamicArchiveBadgeLabel(archive: ArchiveMajor): String? {
    if (archive.isChargingExclusive) {
        return com.android.purebilibili.feature.dynamic.w11DynStr(com.android.purebilibili.R.string.w11_badge_charge_exclusive, "充电专属")
    }
    return archive.badge?.text?.trim()?.takeIf { it.isNotBlank() && it != "投稿视频" }
}
