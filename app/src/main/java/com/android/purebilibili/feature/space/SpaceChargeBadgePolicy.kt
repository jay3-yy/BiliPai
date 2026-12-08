package com.android.purebilibili.feature.space

import com.android.purebilibili.data.model.response.SpaceVideoItem
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal fun resolveSpaceVideoChargeBadgeLabel(video: SpaceVideoItem): String? {
    return if (video.isChargingArc ||
        video.isUpowerExclusive ||
        video.isUpowerExclusiveWithQa ||
        video.elecArcType == 1 ||
        video.isUgcpay ||
        video.ugcPay > 0 ||
        video.ugcPayPreview > 0
    ) {
        localizedString(R.string.w14_charging_exclusive, "充电专属")
    } else {
        null
    }
}
