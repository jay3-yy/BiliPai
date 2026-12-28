package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.data.model.response.MentionSearchUser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CommentMentionTest {
    private val user = MentionSearchUser(uid = 5000000001L, name = "小明")
    private val other = MentionSearchUser(uid = 21L, name = "小明同学")

    @Test
    fun `multi select keeps numeric IDs across draft restore and surrounding edits`() {
        val inserted = "😀@小明 @小明同学 "
        val mentions = editCommentMentions(emptyList(), "😀@小", inserted, inserted.length, listOf(user, other))
        val text = "你好$inserted"
        val shifted = editCommentMentions(mentions, inserted, text, 2)
        val draft = CommentComposerDraft(text, emptyList(), mentions = shifted)
        val opened = CommentComposerDraftState().open()
        val restored = opened.update(opened.sessionId, 55L, draft).open().drafts[55L]
        assertEquals(mapOf("小明" to user.uid, "小明同学" to other.uid), restored.mentionIdsFor(text.trim()))
        assertTrue(restored.mentionIdsFor("另一条评论").isEmpty())
        val edited = editCommentMentions(shifted, text, "你好😀@小明仔 @小明同学 ", 8)
        assertEquals(listOf(other.uid), edited.map { it.uid })
    }

    @Test
    fun `typing the same name after deleting a selection does not restore the UID`() {
        val text = "@小明 @小明 "
        val mentions = editCommentMentions(emptyList(), "@小明 ", text, 4, listOf(user))
        assertEquals(listOf(CommentMention(0, user.name, user.uid)), mentions)
        val removed = editCommentMentions(mentions, text, "@小明 ", 0)
        assertTrue(removed.isEmpty())
        assertTrue(editCommentMentions(removed, "@小明 ", text, 4).isEmpty())
    }

    @Test
    fun `selecting a replacement name changes the identity even if the text is unchanged`() {
        val text = "@小明 "
        val mentions = editCommentMentions(listOf(CommentMention(0, "小明", 1)), text, text, text.length, listOf(user))
        assertEquals(listOf(CommentMention(0, "小明", user.uid)), mentions)
    }
}
