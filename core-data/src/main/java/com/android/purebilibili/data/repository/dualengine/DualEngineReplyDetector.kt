package com.android.purebilibili.data.repository.dualengine

import com.android.purebilibili.data.model.response.ReplyItem

data class DualEngineScanResult(
    val foldedRpids: Set<Long>,
)

internal fun ReplyItem.dualEngineAuthorMid(): Long =
    mid.takeIf { it > 0L } ?: member.mid.toLongOrNull() ?: 0L

object DualEngineReplyDetector {
    fun scan(
        replies: Sequence<ReplyItem>,
        exemptMids: Set<Long>,
        blockingAi: Boolean,
        config: DualEngineFilterConfig = DualEngineFilterConfig(),
    ): DualEngineScanResult {
        val normalized = config.normalized()
        DualEngineAiStore.activeConfig = normalized
        val folded = hashSetOf<Long>()
        val gray = ArrayList<DualEngineGrayComment>()
        val seen = hashSetOf<Long>()

        fun visit(reply: ReplyItem) {
            if (reply.rpid > 0L && !reply.invisible && seen.add(reply.rpid)) {
                val mid = reply.dualEngineAuthorMid()
                if (mid !in exemptMids) {
                    val fingerprint = DualEngineAiStore.fingerprint(reply)
                    val cached = DualEngineAiStore.cachedBlocked(fingerprint, normalized.aiThreshold)
                    if (cached == true) {
                        folded += reply.rpid
                    } else if (cached != false) {
                        val meta = reply.toCommentMeta()
                        val evaluation = CommentFilterEngine.evaluateHybrid(meta, normalized)
                        when {
                            evaluation.blocked -> folded += reply.rpid
                            evaluation.inAiGrayZone -> gray += DualEngineGrayComment(
                                rpid = reply.rpid,
                                fingerprint = fingerprint,
                                meta = meta,
                                evaluation = evaluation,
                            )
                        }
                    }
                }
            }
            reply.replies.orEmpty().forEach(::visit)
        }
        replies.forEach(::visit)

        if (gray.isNotEmpty()) {
            if (blockingAi) {
                DualEngineAiStore.evaluateBlocking(gray, normalized)
            } else {
                DualEngineAiStore.enqueue(gray, normalized)
            }
            for (comment in gray) {
                if (DualEngineAiStore.cachedBlocked(comment.fingerprint, normalized.aiThreshold) == true) {
                    folded += comment.rpid
                }
            }
        }
        return DualEngineScanResult(folded)
    }

    internal fun ReplyItem.toCommentMeta(): CommentMeta = CommentMeta(
        authorName = member.uname,
        message = content.message,
        authorLevel = member.levelInfo.currentLevel,
        likeCount = like.toLong(),
        isSenior = member.isSeniorMember != 0,
        authorMid = dualEngineAuthorMid(),
    )
}
