package com.android.purebilibili.feature.video.ui.feedback

import android.content.Context
import com.android.purebilibili.R

fun resolveTripleActionFeedbackMessage(
    likeSuccess: Boolean,
    coinSuccess: Boolean,
    favoriteSuccess: Boolean,
    coinFailureMessage: String?,
    context: Context? = null,
): String {
    if (likeSuccess && coinSuccess && favoriteSuccess) {
        return context?.getString(R.string.w9v_triple_done) ?: "三连完成"
    }

    val parts = buildList {
        if (likeSuccess) add(context?.getString(R.string.w9v_liked) ?: "已点赞")
        if (coinSuccess) add(context?.getString(R.string.w9v_triple_coin_success) ?: "投币成功")
        if (favoriteSuccess) add(context?.getString(R.string.w9v_favorited) ?: "已收藏")
    }

    if (parts.isNotEmpty()) {
        return parts.joinToString(" ")
    }

    return coinFailureMessage?.takeIf { it.isNotBlank() } ?: (context?.getString(R.string.w9v_triple_failed) ?: "三连失败")
}
