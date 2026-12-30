package com.android.purebilibili.feature.video.ui.components

import androidx.compose.ui.unit.dp
import com.android.purebilibili.data.model.response.ReplyItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SubReplyThreadRowsTest {
    @Test
    fun `reply stays visible until a later page provides its parent`() {
        val child = ReplyItem(rpid = 30L, parent = 20L)
        val sibling = ReplyItem(rpid = 40L, parent = 10L)
        val firstPage = listOf(child, sibling)

        val partial = buildSubReplyThreadRows(rootId = 10L, links = firstPage.subReplyThreadLinks())
        assertEquals(firstPage, partial.map { firstPage[it.sourceIndex] })
        assertTrue(partial.first().parentUnavailable)
        assertFalse(partial.first().showsParentElbow)
        assertTrue(partial.first().hasNextSibling)

        val parent = ReplyItem(rpid = 20L, parent = 10L)
        val loaded = firstPage + parent
        val complete = buildSubReplyThreadRows(rootId = 10L, links = loaded.subReplyThreadLinks())
        assertEquals(listOf(sibling, parent, child), complete.map { loaded[it.sourceIndex] })
        assertEquals(listOf(0, 0, 1), complete.map { it.depth })
        assertEquals(0, complete.last().continuingRails)
        assertTrue(complete.last().showsParentElbow)
        assertEquals(parent, complete.last().parentSourceIndex?.let { loaded[it] })
        assertEquals(
            listOf(sibling, parent),
            complete.visibleThreadRows(setOf(parent.rpid)).map { loaded[it.sourceIndex] },
        )
    }

    @Test
    fun `deep replies point to their direct parent without sharing its elbow`() {
        val links = listOf(
            SubReplyThreadLink(20L, 10L),
            SubReplyThreadLink(30L, 20L),
            SubReplyThreadLink(40L, 30L),
            SubReplyThreadLink(50L, 40L),
            SubReplyThreadLink(60L, 20L),
        )
        val rows = buildSubReplyThreadRows(10L, links)

        assertEquals(listOf(20L, 30L, 40L, 50L, 60L), rows.map { it.replyId })
        assertEquals(listOf(false, true, true, false, true), rows.map { it.showsParentElbow })
        assertEquals(listOf(30L, 40L), rows.subList(2, 4).map { row ->
            row.parentSourceIndex?.let { links[it].replyId }
        })
        assertEquals(listOf(false, false, false, false, false), rows.map { it.hasNextDeepBranchReply() })
    }

    @Test
    fun `deep branch continuation rail connects siblings without leaking past branch end`() {
        val links = listOf(
            SubReplyThreadLink(20L, 10L),
            SubReplyThreadLink(30L, 20L),
            SubReplyThreadLink(40L, 30L),
            SubReplyThreadLink(50L, 40L),
            SubReplyThreadLink(60L, 30L),
            SubReplyThreadLink(70L, 20L),
        )
        val rows = buildSubReplyThreadRows(10L, links)

        assertEquals(listOf(20L, 30L, 40L, 50L, 60L, 70L), rows.map { it.replyId })
        assertEquals(listOf(false, false, true, true, false, false), rows.map { it.hasNextDeepBranchReply(maxIndent = 1) })
        assertEquals(listOf(false, true, false, false, false, true), rows.map { it.showsParentElbow(maxIndent = 1) })
        assertEquals(listOf(false, false, false, false, false, false), rows.map { it.hasNextDeepBranchReply(maxIndent = 2) })
        assertEquals(listOf(false, true, true, false, true, true), rows.map { it.showsParentElbow(maxIndent = 2) })
        assertEquals(listOf(false, true, true, true, true, true), rows.map { it.showsParentElbow(maxIndent = 3) })
    }

    @Test
    fun `max thread indent scales with available panel width`() {
        assertEquals(2, resolveMaxSubReplyThreadIndent(360.dp))
        assertEquals(2, resolveMaxSubReplyThreadIndent(440.dp))
        assertEquals(3, resolveMaxSubReplyThreadIndent(520.dp))
        assertEquals(4, resolveMaxSubReplyThreadIndent(680.dp))
        assertEquals(5, resolveMaxSubReplyThreadIndent(840.dp))
    }

    @Test
    fun `opening a target reply reveals its ancestors and keeps other branches collapsed`() {
        val branch = ReplyItem(rpid = 20L, parent = 10L)
        val parent = ReplyItem(rpid = 30L, parent = branch.rpid)
        val target = ReplyItem(rpid = 40L, parent = parent.rpid)
        val otherBranch = ReplyItem(rpid = 50L, parent = 10L)
        val otherChild = ReplyItem(rpid = 60L, parent = otherBranch.rpid)
        val loaded = listOf(branch, parent, target, otherBranch, otherChild)
        val rows = buildSubReplyThreadRows(rootId = 10L, links = loaded.subReplyThreadLinks())
        val collapsed = setOf(branch.rpid, parent.rpid, otherBranch.rpid)

        assertEquals(
            listOf(branch, otherBranch),
            rows.visibleThreadRows(collapsed).map { loaded[it.sourceIndex] },
        )
        val revealed = rows.visibleThreadRows(collapsed - rows.collapsedBranchesHiding(target.rpid, collapsed))
        assertEquals(
            listOf(branch, parent, target, otherBranch),
            revealed.map { loaded[it.sourceIndex] },
        )
        assertEquals(3, resolveSubReplyTargetListIndex(10L, loaded, target.rpid, revealed))
    }

    @Test
    fun `reaction changes preserve thread links while rows show updated reply data`() {
        val reply = ReplyItem(rpid = 20L, parent = 10L, like = 2)
        val child = ReplyItem(rpid = 30L, parent = 20L, like = 3)
        val loaded = listOf(child, reply)
        val links = loaded.subReplyThreadLinks()
        val rows = buildSubReplyThreadRows(rootId = 10L, links = links)

        val updatedChild = child.copy(like = 4, action = 1)
        val updated = listOf(updatedChild, reply)
        assertEquals(links, updated.subReplyThreadLinks())
        assertEquals(listOf(reply, updatedChild), rows.map { updated[it.sourceIndex] })
    }
}
