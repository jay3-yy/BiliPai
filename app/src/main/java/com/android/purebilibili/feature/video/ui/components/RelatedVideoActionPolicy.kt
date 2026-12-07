package com.android.purebilibili.feature.video.ui.components

import com.android.purebilibili.data.model.response.RecommendationFeedbackLocalAction
import com.android.purebilibili.data.model.response.RecommendationFeedbackReason
import com.android.purebilibili.data.model.response.RecommendationFeedbackType
import com.android.purebilibili.data.model.response.RelatedVideo

/**
 * Official-style related-video ⋮ sheet sections (watch later + feedback chips + dislike chips).
 */
internal data class RelatedVideoActionSheetModel(
    val feedbackReasons: List<RecommendationFeedbackReason>,
    val dislikeReasons: List<RecommendationFeedbackReason>
)

internal fun resolveRelatedVideoActionSheetModel(
    video: RelatedVideo,
    context: android.content.Context? = null,
): RelatedVideoActionSheetModel {
    fun s(@androidx.annotation.StringRes id: Int, fallback: String) = context?.getString(id) ?: fallback
    val ownerLabel = video.owner.name.ifBlank {
        if (video.owner.mid > 0L) context?.getString(com.android.purebilibili.R.string.w10v_up_with_mid_fmt, video.owner.mid) ?: context?.getString(com.android.purebilibili.R.string.w10v_up_with_mid_fmt, video.owner.mid) ?: "UP主${video.owner.mid}" else s(com.android.purebilibili.R.string.w10v_up_short, "UP主")
    }
    return RelatedVideoActionSheetModel(
        feedbackReasons = listOf(
            RecommendationFeedbackReason(
                name = s(com.android.purebilibili.R.string.w10v_fb_gore, "恐怖血腥"),
                toast = s(com.android.purebilibili.R.string.w10v_fb_improve_rec, "将优化此类推荐"),
                type = RecommendationFeedbackType.FEEDBACK,
                localAction = RecommendationFeedbackLocalAction.VIDEO_ONLY
            ),
            RecommendationFeedbackReason(
                name = s(com.android.purebilibili.R.string.w10v_fb_vulgar, "色情低俗"),
                toast = s(com.android.purebilibili.R.string.w10v_fb_improve_rec, "将优化此类推荐"),
                type = RecommendationFeedbackType.FEEDBACK,
                localAction = RecommendationFeedbackLocalAction.VIDEO_ONLY
            ),
            RecommendationFeedbackReason(
                name = s(com.android.purebilibili.R.string.w10v_fb_clickbait_cover, "封面恶心"),
                toast = s(com.android.purebilibili.R.string.w10v_fb_improve_rec, "将优化此类推荐"),
                type = RecommendationFeedbackType.FEEDBACK,
                localAction = RecommendationFeedbackLocalAction.VIDEO_ONLY
            ),
            RecommendationFeedbackReason(
                name = s(com.android.purebilibili.R.string.w10v_fb_clickbait, "标题党/封面党"),
                toast = s(com.android.purebilibili.R.string.w10v_fb_improve_rec, "将优化此类推荐"),
                type = RecommendationFeedbackType.FEEDBACK,
                localAction = RecommendationFeedbackLocalAction.VIDEO_ONLY
            )
        ),
        dislikeReasons = listOf(
            RecommendationFeedbackReason(
                name = context?.getString(com.android.purebilibili.R.string.w10v_fb_up_fmt, ownerLabel) ?: "UP主：$ownerLabel",
                toast = s(com.android.purebilibili.R.string.w10v_fb_reduce_up, "将减少该UP主的推荐"),
                type = RecommendationFeedbackType.DISLIKE,
                localAction = RecommendationFeedbackLocalAction.CREATOR
            ),
            RecommendationFeedbackReason(
                name = s(com.android.purebilibili.R.string.w10v_fb_irrelevant, "和当前视频无关"),
                toast = s(com.android.purebilibili.R.string.w10v_fb_reduce_similar, "将减少相似推荐"),
                type = RecommendationFeedbackType.DISLIKE,
                localAction = RecommendationFeedbackLocalAction.SIMILAR_CONTENT
            ),
            RecommendationFeedbackReason(
                name = s(com.android.purebilibili.R.string.w10v_fb_not_interested, "不感兴趣"),
                toast = s(com.android.purebilibili.R.string.w10v_fb_reduce_this, "将减少此类推荐"),
                type = RecommendationFeedbackType.DISLIKE,
                localAction = RecommendationFeedbackLocalAction.VIDEO_ONLY
            )
        )
    )
}

internal fun shouldRemoveRelatedVideoAfterFeedback(
    reason: RecommendationFeedbackReason
): Boolean {
    // Feedback chips optimize ranking; dislike chips hide the card immediately.
    return reason.type == RecommendationFeedbackType.DISLIKE
}

internal fun resolveRelatedFeedbackToast(
    reason: RecommendationFeedbackReason,
    context: android.content.Context? = null,
): String {
    return reason.toast.ifBlank {
        when (reason.type) {
            RecommendationFeedbackType.FEEDBACK -> context?.getString(com.android.purebilibili.R.string.w10v_fb_improve_rec) ?: "将优化此类推荐"
            RecommendationFeedbackType.DISLIKE -> context?.getString(com.android.purebilibili.R.string.w10v_fb_reduce_similar) ?: "将减少相似推荐"
        }
    }
}

internal fun filterRelatedVideosByHiddenBvids(
    videos: List<RelatedVideo>,
    hiddenBvids: Set<String>
): List<RelatedVideo> {
    if (hiddenBvids.isEmpty()) return videos
    val normalized = hiddenBvids.map { it.trim() }.filter { it.isNotBlank() }.toSet()
    if (normalized.isEmpty()) return videos
    return videos.filter { it.bvid.trim() !in normalized }
}

internal fun extractRelatedFeedbackKeywords(title: String): Set<String> {
    if (title.isBlank()) return emptySet()
    val normalized = title.lowercase()
    val stopWords = setOf("视频", "合集", "最新", "一个", "我们", "你们", "今天", "真的", "这个")
    val zhTokens = Regex("[\\u4e00-\\u9fa5]{2,6}")
        .findAll(normalized)
        .map { it.value }
        .filter { it !in stopWords }
        .take(6)
        .toList()
    val enTokens = Regex("[a-z0-9]{3,}")
        .findAll(normalized)
        .map { it.value }
        .take(4)
        .toList()
    return (zhTokens + enTokens).toSet()
}
