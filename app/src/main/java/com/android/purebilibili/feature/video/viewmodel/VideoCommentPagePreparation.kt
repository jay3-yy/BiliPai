package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.data.model.response.ReplyData
import com.android.purebilibili.data.model.response.ReplyItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

internal class VideoCommentPage(
    val data: ReplyData,
    val previous: List<ReplyItem>,
    val replies: ImmutableList<ReplyItem>,
    val pinned: ImmutableSet<Long>?,
    val reactions: VideoCommentReactions,
)

internal fun prepareVideoCommentPage(
    data: ReplyData,
    page: Int,
    previous: List<ReplyItem>,
): VideoCommentPage {
    val top = if (page == 1) data.collectTopReplies() else emptyList()
    val roots = if (page == 1) top + data.hots.orEmpty() else previous
    val merged = (roots + data.replies.orEmpty()).distinctBy { it.rpid }.toImmutableList()
    return VideoCommentPage(
        data, previous, merged,
        if (page == 1) top.map { it.rpid }.toImmutableSet() else null,
        VideoCommentReactions(if (merged.size > VIDEO_COMMENT_MAX_ITEMS) merged.take(VIDEO_COMMENT_MAX_ITEMS) else merged),
    )
}

/** 服务端反应只替换本页出现的 ID，提交时再叠加用户最新的操作。 */
internal class VideoCommentReactions(roots: List<ReplyItem>) {
    private val loaded = hashSetOf<Long>()
    private val likes = hashSetOf<Long>()
    private val dislikes = hashSetOf<Long>()

    init {
        for (root in roots) {
            add(root)
            for (child in root.replies.orEmpty()) add(child)
        }
    }

    private fun add(item: ReplyItem) {
        loaded.add(item.rpid)
        when (item.action) {
            1 -> likes.add(item.rpid)
            2 -> dislikes.add(item.rpid)
        }
    }

    fun resolve(existing: Set<Long>, overrides: Map<Long, Int>, action: Int): ImmutableSet<Long> {
        val result = existing.filterNotTo(mutableSetOf()) { it in loaded }
        result.addAll(if (action == 1) likes else dislikes)
        for ((id, value) in overrides) {
            if (value == action) result.add(id) else result.remove(id)
        }
        return result.toImmutableSet()
    }
}
