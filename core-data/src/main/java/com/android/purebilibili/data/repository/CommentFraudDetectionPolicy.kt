package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.CommentFraudStatus
import com.android.purebilibili.data.model.response.ReplyResponse
import kotlinx.coroutines.CancellationException

data class CommentPresenceProbe(
    val requestSucceeded: Boolean,
    val found: Boolean,
    val deletedHint: Boolean = false,
    val invisible: Boolean = false,
    val notFoundHint: Boolean = false,
)

internal fun ReplyResponse.targetProbe(oid: Long, type: Int, root: Long, rpid: Long): CommentPresenceProbe {
    if (code == 12006) return CommentPresenceProbe(true, false, notFoundHint = true)
    if (code == 12022) return CommentPresenceProbe(true, false, deletedHint = true)
    val target = data?.root
    if (code != 0 || target == null || target.rpid != rpid || target.oid != oid ||
        target.replyType != type || target.root != root
    ) return CommentPresenceProbe(false, false)
    return CommentPresenceProbe(true, true, invisible = target.invisible)
}

fun resolveReplyFraudStatus(
    guestProbe: CommentPresenceProbe,
    authProbe: CommentPresenceProbe,
    confirmedNotFoundAfterRetry: Boolean
): CommentFraudStatus {
    if (guestProbe.requestSucceeded && guestProbe.found) {
        return if (guestProbe.invisible) {
            CommentFraudStatus.INVISIBLE
        } else {
            CommentFraudStatus.NORMAL
        }
    }

    if (authProbe.requestSucceeded && authProbe.found) {
        // 自己被拉黑/评论被标记隐身时，auth 侧同样能读到 invisible 标记
        if (authProbe.invisible) {
            return CommentFraudStatus.INVISIBLE
        }
        return if (guestProbe.requestSucceeded) {
            CommentFraudStatus.SHADOW_BANNED
        } else {
            CommentFraudStatus.UNKNOWN
        }
    }

    if (!authProbe.requestSucceeded) {
        return CommentFraudStatus.UNKNOWN
    }

    if (authProbe.notFoundHint) return CommentFraudStatus.NOT_FOUND
    if (authProbe.deletedHint || confirmedNotFoundAfterRetry) {
        return CommentFraudStatus.DELETED
    }

    return CommentFraudStatus.UNKNOWN
}

fun resolveRootFraudStatus(
    guestSeekProbe: CommentPresenceProbe,
    authSeekProbe: CommentPresenceProbe,
    guestReplyPageVisible: Boolean?,
    confirmedNotFoundAfterRetry: Boolean,
    manual: Boolean = false,
): CommentFraudStatus {
    if (guestSeekProbe.requestSucceeded && guestSeekProbe.found) {
        return if (guestSeekProbe.invisible) CommentFraudStatus.INVISIBLE else CommentFraudStatus.NORMAL
    }
    // 列表请求失败和列表中未出现是两种结果。仅后者有依据提示疑似审核中。
    if (guestReplyPageVisible == true) {
        return if (manual || !guestSeekProbe.requestSucceeded) CommentFraudStatus.NORMAL
        else CommentFraudStatus.UNDER_REVIEW
    }
    return resolveReplyFraudStatus(
        guestProbe = CommentPresenceProbe(requestSucceeded = guestReplyPageVisible == false, found = false),
        authProbe = authSeekProbe,
        confirmedNotFoundAfterRetry = confirmedNotFoundAfterRetry,
    )
}

internal suspend fun checkRootVisibility(
    oid: Long,
    type: Int,
    rpid: Long,
    manual: Boolean,
    readLatest: suspend () -> ReplyResponse,
    readThread: suspend (guest: Boolean) -> ReplyResponse,
    reportFailure: (String) -> Unit,
): CommentFraudStatus {
    val latest = try {
        val response = readLatest()
        if (response.code != 0) reportFailure("guest latest code=${response.code}")
        response.data?.takeIf { response.code == 0 }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        reportFailure("guest latest failed: ${error.javaClass.simpleName}")
        null
    }
    val listed = latest?.replies?.firstOrNull { it.rpid == rpid }
        ?: latest?.collectTopReplies()?.firstOrNull { it.rpid == rpid }
    if (listed != null) return if (listed.invisible) CommentFraudStatus.INVISIBLE else CommentFraudStatus.NORMAL

    suspend fun probe(guest: Boolean): CommentPresenceProbe {
        val response = readThread(guest)
        val result = response.targetProbe(oid, type, 0L, rpid)
        if (!result.found) reportFailure("root guest=$guest code=${response.code}")
        return result
    }
    val public = probe(true)
    if (!public.requestSucceeded) return CommentFraudStatus.UNKNOWN
    if (public.invisible) return CommentFraudStatus.INVISIBLE
    val author = if (public.found) CommentPresenceProbe(false, false) else probe(false)
    return resolveRootFraudStatus(
        guestSeekProbe = CommentPresenceProbe(requestSucceeded = latest != null, found = false),
        authSeekProbe = author,
        guestReplyPageVisible = public.found,
        confirmedNotFoundAfterRetry = false,
        manual = manual,
    )
}
