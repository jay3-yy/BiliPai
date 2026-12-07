package com.android.purebilibili.data.repository

import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.BangumiReviewItem
import com.android.purebilibili.data.model.response.BangumiReviewType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

data class BangumiReviewPage(
    val items: List<BangumiReviewItem>,
    val next: String,
    val count: Int?,
    val hasMore: Boolean
)

object BangumiReviewRepository {
    suspend fun getReviews(
        mediaId: Long,
        type: BangumiReviewType,
        cursor: String = "",
        sort: Int = 0
    ): Result<BangumiReviewPage> = withContext(Dispatchers.IO) {
        runCatching {
            val response = if (type == BangumiReviewType.SHORT) {
                NetworkModule.bangumiApi.getBangumiShortReviews(
                    mediaId = mediaId,
                    sort = sort,
                    cursor = cursor
                )
            } else {
                NetworkModule.bangumiApi.getBangumiLongReviews(
                    mediaId = mediaId,
                    sort = sort,
                    cursor = cursor
                )
            }
            if (response.code != 0) {
                error(response.message.ifBlank { localizedString(R.string.w12_pgm_review_load_failed, "点评加载失败") })
            }
            val data = response.data ?: error(localizedString(R.string.w17_rev_empty, "点评为空"))
            val count = data.count ?: data.total
            BangumiReviewPage(
                items = data.list,
                next = data.next,
                count = count,
                hasMore = data.list.isNotEmpty() && data.next.isNotBlank() && data.next != cursor
            )
        }
    }

    suspend fun likeReview(mediaId: Long, reviewId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val csrf = TokenManager.csrfCache.orEmpty()
            if (csrf.isBlank()) error(localizedString(R.string.w11_please_login, "请先登录"))
            val response = NetworkModule.bangumiApi.likeBangumiReview(
                mediaId = mediaId,
                reviewId = reviewId,
                csrf = csrf
            )
            if (response.code != 0) {
                error(response.message.ifBlank { localizedString(R.string.w15_like_fail, "点赞失败") })
            }
        }
    }

    suspend fun postShortReview(
        mediaId: Long,
        score: Int,
        content: String,
        shareFeed: Boolean = false,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val csrf = TokenManager.csrfCache.orEmpty()
            if (csrf.isBlank()) error(localizedString(R.string.w11_please_login, "请先登录"))
            val response = NetworkModule.bangumiApi.postBangumiShortReview(
                mediaId = mediaId,
                score = score.coerceIn(2, 10),
                content = content.trim(),
                shareFeed = if (shareFeed) 1 else 0,
                csrf = csrf
            )
            if (response.code != 0) {
                error(response.message.ifBlank { localizedString(R.string.w11_publish_failed, "发布失败") })
            }
        }
    }

    suspend fun dislikeReview(mediaId: Long, reviewId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val csrf = TokenManager.csrfCache.orEmpty().ifBlank { error(localizedString(R.string.w11_please_login, "请先登录")) }
            val response = NetworkModule.bangumiApi.dislikeBangumiReview(mediaId, reviewId = reviewId, csrf = csrf)
            if (response.code != 0) error(response.message.ifBlank { localizedString(R.string.w11_op_failed, "操作失败") })
        }
    }

    suspend fun modifyShortReview(mediaId: Long, reviewId: Long, score: Int, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val csrf = TokenManager.csrfCache.orEmpty().ifBlank { error(localizedString(R.string.w11_please_login, "请先登录")) }
            val response = NetworkModule.bangumiApi.modifyBangumiShortReview(mediaId, reviewId, score.coerceIn(2, 10), content.trim(), csrf)
            if (response.code != 0) error(response.message.ifBlank { localizedString(R.string.w11_edit_failed, "编辑失败") })
        }
    }

    suspend fun deleteShortReview(mediaId: Long, reviewId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val csrf = TokenManager.csrfCache.orEmpty().ifBlank { error(localizedString(R.string.w11_please_login, "请先登录")) }
            val response = NetworkModule.bangumiApi.deleteBangumiShortReview(mediaId, reviewId, csrf)
            if (response.code != 0) error(response.message.ifBlank { localizedString(R.string.w11_delete_failed, "删除失败") })
        }
    }
}
