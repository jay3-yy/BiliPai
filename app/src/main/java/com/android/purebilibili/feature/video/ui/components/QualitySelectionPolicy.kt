package com.android.purebilibili.feature.video.ui.components

import android.content.Context
import com.android.purebilibili.R

internal fun qualityUnavailableReason(
    qualityId: Int,
    playableQualityIds: List<Int>,
    isLoggedIn: Boolean,
    isVip: Boolean,
    context: Context? = null,
): String? = when {
    qualityId > 0 && qualityId in playableQualityIds -> null
    (qualityId == 100 || qualityId >= 112) && !isVip ->
        context?.getString(R.string.w9v_quality_requires_vip) ?: "需要大会员"
    qualityId >= 80 && !isLoggedIn ->
        context?.getString(R.string.w9v_quality_requires_login) ?: "登录后可用"
    else ->
        context?.getString(R.string.w9v_quality_unavailable) ?: "当前视频不可切换"
}
