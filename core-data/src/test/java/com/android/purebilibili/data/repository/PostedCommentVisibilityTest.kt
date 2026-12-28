package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.CommentFraudStatus
import com.android.purebilibili.data.model.response.AddReplyData
import com.android.purebilibili.data.model.response.ReplyData
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ReplyResponse
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PostedCommentVisibilityTest {
    private val target = ReplyItem(oid = 11L, replyType = 1, rpid = 42L)
    private val emptyPage = ReplyResponse(data = ReplyData())
    private val found = ReplyResponse(data = ReplyData(root = target))

    @Test
    fun `accept only positive receipt IDs and preserve returned comment fields`() {
        assertNull(AddReplyData(rpid = 0, rpidStr = "-1").postedCommentReceipt())
        assertSame(target, AddReplyData(reply = target).postedCommentReceipt())
        assertEquals(target, AddReplyData(rpid = 42, reply = target.copy(rpid = 0)).postedCommentReceipt())
        assertEquals(42L, AddReplyData(rpidStr = "42").postedCommentReceipt()?.rpid)
    }

    private suspend fun checkRoot(
        latest: suspend () -> ReplyResponse = { emptyPage },
        manual: Boolean = false,
        thread: suspend (Boolean) -> ReplyResponse,
    ) = checkRootVisibility(11L, 1, 42L, manual, latest, thread, reportFailure = {})

    @Test
    fun `a guest miss needs author confirmation before reporting restricted visibility`() = runTest {
        for (code in listOf(12006, 12022)) {
            val queries = mutableListOf<Boolean>()
            val result = checkRoot { guest ->
                queries.add(guest)
                if (guest) ReplyResponse(code = code) else found
            }
            assertEquals(listOf(true, false), queries)
            assertEquals(CommentFraudStatus.SHADOW_BANNED, result)
        }
        assertEquals(CommentFraudStatus.NOT_FOUND, checkRoot { ReplyResponse(code = 12006) })
        assertEquals(CommentFraudStatus.DELETED, checkRoot { ReplyResponse(code = 12022) })
    }

    @Test
    fun `guest list outage can be resolved by direct lookup without assuming review`() = runTest {
        assertEquals(CommentFraudStatus.NORMAL, checkRoot(latest = { throw IOException() }) { guest ->
            assertTrue(guest)
            found
        })
        assertEquals(CommentFraudStatus.SHADOW_BANNED, checkRoot(latest = { ReplyResponse(code = -352) }) { guest ->
            if (guest) ReplyResponse(code = 12006) else found
        })
        assertEquals(CommentFraudStatus.UNDER_REVIEW, checkRoot { found })
        assertEquals(CommentFraudStatus.NORMAL, checkRoot(manual = true) { found })
    }

    @Test
    fun `an unavailable or mismatched lookup cannot establish a visibility restriction`() = runTest {
        for (response in listOf(
            ReplyResponse(code = -352), emptyPage,
            ReplyResponse(data = ReplyData(root = target.copy(oid = 12))),
            ReplyResponse(data = ReplyData(root = target.copy(replyType = 17))),
            ReplyResponse(data = ReplyData(root = target.copy(rpid = 41))),
            ReplyResponse(data = ReplyData(root = target.copy(root = 21))),
        )) {
            assertEquals(CommentFraudStatus.UNKNOWN, checkRoot { guest -> if (guest) response else found })
            assertEquals(CommentFraudStatus.UNKNOWN, checkRoot { guest ->
                if (guest) ReplyResponse(code = 12006) else response
            })
        }
    }

    @Test
    fun `pinned reply short circuits lookups and cancelled checks stop immediately`() = runTest {
        val pinned = ReplyResponse(data = ReplyData(topReplies = listOf(target.copy(invisible = true))))
        assertEquals(CommentFraudStatus.INVISIBLE, checkRoot(latest = { pinned }) { error("Unexpected lookup") })
        assertFailsWith<CancellationException> {
            checkRoot(latest = { throw CancellationException() }) { error("Unexpected lookup") }
        }
    }
}
