package com.android.purebilibili.data.repository

import com.android.purebilibili.core.store.CommentBlockMentionMode
import com.android.purebilibili.core.store.CommentBlockRuleType
import com.android.purebilibili.core.store.CommentBlockRules
import com.android.purebilibili.core.store.ContentFilterSnapshot
import com.android.purebilibili.core.store.ContentFilterScope
import com.android.purebilibili.core.store.editCommentBlockEntries
import com.android.purebilibili.core.store.mergeCommentFilterSnapshots
import com.android.purebilibili.core.store.removeCommentNicknameConflicts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import com.android.purebilibili.data.model.response.ReplyContent
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ReplyMember
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocalCommentBlockTest {
    @Test
    fun `author rules use author fields and survive nickname changes by uid`() {
        val rules = CommentBlockRules(authors = setOf("42 Old name"), nicknames = setOf("Alice"))
        assertTrue(rules.blocks(42, "Renamed", "a reply"))
        assertFalse(rules.blocks(43, "Old name", "a reply"))
        assertTrue(rules.blocks(43, "alice", "a reply"))
        assertTrue(rules.blocks(43, "Alice B", "a reply"))
        assertTrue(rules.blocks(43, "About Alice", "a reply"))
        assertFalse(rules.blocks(43, "Bob", "Reply to @Alice"))
        assertNull(CommentBlockRuleType.AUTHOR.key("-1 Bob"))
        assertEquals("42", CommentBlockRuleType.AUTHOR.key("42 Old name"))
    }

    @Test
    fun `copied nickname matches after removing invisible formatting and normalizing accents`() {
        val rules = CommentBlockRules(nicknames = setOf("\uFEFF＠Cafe\u0301\u200B"))
        assertTrue(rules.blocks(42, "Café", "reply"))
        assertTrue(rules.blocks(42, "Caf\u200Bé", "reply"))
        assertTrue(rules.blocks(42, "Café馆", "reply"))
        assertFalse(rules.blocks(42, "Other", "回复 @Café"))
        assertFalse(CommentBlockRules(nicknames = setOf("👩‍💻")).blocks(42, "👩💻", "reply"))
    }

    @Test
    fun `exact nicknames match the whole normalized author name alongside contains rules`() {
        val rules = CommentBlockRules(nicknames = setOf("推广"), exactNicknames = setOf("＠Alice"))
        assertTrue(rules.blocks(42, "Alice", "reply"))
        assertTrue(rules.blocks(42, "@Alice", "reply"))
        assertFalse(rules.blocks(42, "Alice B", "reply"))
        assertFalse(rules.blocks(42, "About Alice", "reply"))
        assertTrue(rules.blocks(42, "推广号", "reply"))
        assertFalse(rules.blocks(42, "Bob", "回复 @Alice 或推广"))
        assertTrue(CommentBlockRules(exactNicknames = setOf("Tester")).active)
        assertFalse(rules.copy(enabled = false).blocks(42, "Alice", "reply"))
    }

    @Test
    fun `switching nickname modes removes the equivalent rule from the other list`() {
        val existing = setOf("＠Alice", "Alice B", "推广")
        assertEquals(setOf("Alice B", "推广"), removeCommentNicknameConflicts(existing, setOf("alice")))
        assertEquals(existing, removeCommentNicknameConflicts(existing, setOf("Bob")))
    }

    @Test
    fun `mention modes hide pure or multi mention comments`() {
        val off = CommentBlockRules(mentionMode = CommentBlockMentionMode.OFF)
        assertFalse(off.blocks(1, "Tester", "普通评论"))
        assertFalse(off.blocks(1, "Tester", "@Tester 你好"))

        val pureOnly = CommentBlockRules(mentionMode = CommentBlockMentionMode.PURE_ONLY)
        assertTrue(pureOnly.blocks(1, "Tester", "@Tester"))
        assertTrue(pureOnly.blocks(1, "Tester", "[@Tester @Bob]"))
        assertTrue(pureOnly.blocks(1, "Tester", "＠Tester，＠Bob"))
        assertFalse(pureOnly.blocks(1, "Tester", "看这个 @Tester"))
        assertFalse(pureOnly.blocks(1, "Tester", "看这个@Tester"))

        val twoOrMore = CommentBlockRules(mentionMode = CommentBlockMentionMode.TWO_OR_MORE)
        assertTrue(twoOrMore.blocks(1, "Tester", "@Tester @Bob"))
        assertTrue(twoOrMore.blocks(1, "Tester", "[@Tester @Bob] 有事吗"))
        assertTrue(twoOrMore.blocks(1, "Tester", "@Tester"))
        assertFalse(twoOrMore.blocks(1, "Tester", "@Tester 你好"))
        assertFalse(twoOrMore.blocks(1, "Tester", "普通评论"))

        val twoMentionsAfterReplyPrefix = CommentBlockRules(mentionMode = CommentBlockMentionMode.TWO_OR_MORE)
        assertTrue(twoMentionsAfterReplyPrefix.blocks(1, "Tester", "回复 @A：@B @C"))
        assertFalse(twoMentionsAfterReplyPrefix.blocks(1, "Tester", "回复 @A：@B 你说得对"))
        assertFalse(CommentBlockRules(mentionMode = CommentBlockMentionMode.PURE_ONLY).blocks(1, "Tester", "回复 @A：@B 你说得对"))

        val anyMention = CommentBlockRules(mentionMode = CommentBlockMentionMode.ANY)
        assertTrue(anyMention.blocks(1, "Tester", "@Tester 你好"))
        assertTrue(anyMention.blocks(1, "Tester", "回复 @A：@B 你说得对"))
        assertFalse(anyMention.blocks(1, "Tester", "普通评论"))

        val paused = CommentBlockRules(mentionMode = CommentBlockMentionMode.TWO_OR_MORE, enabled = false)
        assertFalse(paused.blocks(1, "Tester", "@Tester @Bob"))
    }

    @Test
    fun `pure emotion comments are hidden independently from mention modes`() {
        val rules = CommentBlockRules(pureEmotionOnly = true)
        assertTrue(rules.blocks(1, "Tester", "[doge]"))
        assertTrue(rules.blocks(1, "Tester", "[doge] [热词]"))
        assertFalse(rules.blocks(1, "Tester", "[doge] 哈哈"))
        assertFalse(rules.blocks(1, "Tester", "普通评论"))
        assertFalse(CommentBlockRules(mentionMode = CommentBlockMentionMode.ANY).blocks(1, "Tester", "[doge]"))
        assertFalse(CommentBlockRules(pureEmotionOnly = true, enabled = false).blocks(1, "Tester", "[doge]"))
    }

    @Test
    fun `local rules reach the comment filter before the shared plugin starts`() = runBlocking<Unit> {
        val shared = MutableStateFlow<ContentFilterSnapshot?>(null)
        val local = MutableStateFlow<CommentBlockRules?>(CommentBlockRules(nicknames = setOf("Tester")))
        val snapshots = mergeCommentFilterSnapshots(shared, local)
        val early = withTimeout(1_000) { snapshots.first() }
        assertNull(ReplyContentFilter(early, emptySequence()).filter(reply(1, "ordinary reply")))
        assertFalse(early.keywordFilteringEnabled)

        shared.value = ContentFilterSnapshot(keywordFilteringEnabled = true, keywords = listOf("shared"))
        val ready = snapshots.first()
        assertTrue(ready.keywordFilteringEnabled)
        assertEquals(setOf("Tester"), ready.commentBlockRules.nicknames)

        local.value = CommentBlockRules()
        assertNotNull(ReplyContentFilter(snapshots.first(), emptySequence()).filter(reply(1, "ordinary reply")))
    }

    @Test
    fun `body keywords are literal and independent of shared keywords and plugin switches`() {
        val rules = ContentFilterSnapshot(commentBlockRules = CommentBlockRules(keywords = setOf("c++")))
        val filter = ReplyContentFilter(rules, emptySequence(), currentMid = 0)
        assertNull(filter.filter(reply(1, "Teaching C++")))
        assertNotNull(filter.filter(reply(1, "Teaching c")))
        assertFalse(rules.blocksText("Teaching C++", ContentFilterScope.DANMAKU))
        assertFalse(rules.blocksVideo("Teaching C++", 42))
        val paused = ReplyContentFilter(rules.copy(commentBlockRules = rules.commentBlockRules.copy(enabled = false)), emptySequence())
        assertNotNull(paused.filter(reply(1, "Teaching C++")))
    }

    @Test
    fun `top level mid is used when nested member data is missing`() {
        val rules = ContentFilterSnapshot(commentBlockRules = CommentBlockRules(authors = setOf("42")))
        val filter = ReplyContentFilter(rules, emptySequence(), currentMid = 0)
        assertNull(filter.filter(ReplyItem(rpid = 1, mid = 42)))
        assertNotNull(filter.filter(ReplyItem(rpid = 2, mid = 43)))
    }

    @Test
    fun `missing author does not match a default placeholder nickname`() {
        val missing = ReplyItem(rpid = 1)
        val filter = ReplyContentFilter(
            ContentFilterSnapshot(commentBlockRules = CommentBlockRules(nicknames = setOf(missing.member.uname))),
            emptySequence(),
        )
        assertNotNull(filter.filter(missing))
        assertNull(filter.filter(missing.copy(member = missing.member.copy(mid = "42"))))
    }

    @Test
    fun `undo only removes the specific entry while preserving other edits`() {
        val type = CommentBlockRuleType.AUTHOR
        val initial = setOf("42 First")
        val added = editCommentBlockEntries(type, initial, setOf("23 Second"), emptySet())
        assertEquals(setOf("42 First", "23 Second"), added)
        assertEquals(added, editCommentBlockEntries(type, added, setOf("23 Same account"), emptySet()))
        val withAnotherRule = added + "24 Third"
        assertEquals(setOf("42 First", "24 Third"), editCommentBlockEntries(type, withAnotherRule, emptySet(), setOf("23 Second")))
        val renamed = editCommentBlockEntries(type, added, setOf("23 Updated"), setOf("23 Second"))
        assertEquals(renamed, editCommentBlockEntries(type, renamed, emptySet(), setOf("23 Second")))
    }

    @Test
    fun `thread root keeps its identity without exposing blocked content or hiding other replies`() {
        val root = reply(100, "spam").copy(oid = 55, rcount = 2)
        val visibleChild = reply(101, "ordinary reply").copy(root = 100)
        val blockedChild = reply(102, "another spam reply").copy(root = 100)
        val filter = ReplyContentFilter(
            ContentFilterSnapshot(commentBlockRules = CommentBlockRules(keywords = setOf("spam"))), emptySequence(),
        )
        assertNull(filter.filter(root))
        val placeholder = assertNotNull(filter.filter(root, keepThreadContext = true, isThreadRoot = true))
        assertTrue(placeholder.localCommentBlocked)
        assertEquals(root.rpid, placeholder.rpid)
        assertEquals(root.oid, placeholder.oid)
        assertEquals(root.rcount, placeholder.rcount)
        assertEquals("", placeholder.content.message)
        assertEquals("", placeholder.member.uname)
        assertEquals(listOf(visibleChild), filter.filter(listOf(visibleChild, blockedChild)))
        assertEquals(listOf(visibleChild), filter.filter(reply(103, "thread").copy(replies = listOf(visibleChild, blockedChild)))?.replies)
    }

    private fun reply(id: Long, text: String): ReplyItem = ReplyItem(
        rpid = id,
        member = ReplyMember(mid = "42", uname = "Tester"),
        content = ReplyContent(message = text),
    )
}
