package com.android.purebilibili.feature.video.viewmodel

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.purebilibili.core.store.AccountSessionIdentity
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.repository.CommentRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val LocalReplyPreviewReactions = compositionLocalOf<ReplyPreviewReactionViewModel?> { null }

internal data class PreviewReplyReaction(val action: Int, val likeCount: Int)

/** 根层持有；预览和回复详情共用操作结果，离开单条评论不会取消已提交的点赞。 */
internal class ReplyPreviewReactionViewModel : ViewModel() {
    private data class Key(val account: AccountSessionIdentity, val oid: Long, val type: Int, val rpid: Long)
    private val reactions = mutableStateMapOf<Key, PreviewReplyReaction>()
    private val reactionOrder = ArrayDeque<Key>()
    private val pending = mutableSetOf<Key>()

    private fun recordReaction(key: Key, value: PreviewReplyReaction) {
        reactions[key] = value
        reactionOrder.remove(key)
        reactionOrder.addLast(key)
        while (reactions.size > MAX_CACHED_REACTIONS && reactionOrder.isNotEmpty()) {
            val evicted = reactionOrder.removeFirst()
            if (evicted != key && evicted !in pending) {
                reactions.remove(evicted)
            }
        }
    }

    fun reaction(item: ReplyItem, account: AccountSessionIdentity): PreviewReplyReaction? =
        reactions[Key(account, item.oid, item.replyType, item.rpid)]

    fun react(
        item: ReplyItem,
        account: AccountSessionIdentity,
        like: Boolean,
        onError: (String) -> Unit,
        onLikeConfirmed: (Boolean) -> Unit = {},
    ) {
        if (TokenManager.accountIdentity.value != account) return
        val key = Key(account, item.oid, item.replyType, item.rpid)
        if (!pending.add(key)) return
        val before = reactions[key] ?: PreviewReplyReaction(item.action, item.like)
        val target = if (like) 1 else 2
        val action = if (before.action == target) 0 else target
        val count = before.likeCount + (if (action == 1) 1 else 0) - (if (before.action == 1) 1 else 0)
        recordReaction(key, PreviewReplyReaction(action, count))
        viewModelScope.launch {
            try {
                val result = if (like) {
                    CommentRepository.likeCommentForSubject(item.oid, item.replyType, item.rpid, action == 1)
                } else {
                    CommentRepository.hateCommentForSubject(item.oid, item.replyType, item.rpid, action == 2)
                }
                result.onSuccess {
                    if (like && TokenManager.accountIdentity.value == account) onLikeConfirmed(action == 1)
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    recordReaction(key, before)
                    if (TokenManager.accountIdentity.value == account) onError(error.message ?: w10bStr(com.android.purebilibili.R.string.w10b_op_failed_retry, "操作失败，请重试"))
                }
            } catch (cancelled: CancellationException) {
                recordReaction(key, before)
                throw cancelled
            } finally {
                pending.remove(key)
            }
        }
    }

    private companion object {
        const val MAX_CACHED_REACTIONS = 512
    }
}
