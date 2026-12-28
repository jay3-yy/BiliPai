package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.data.model.response.MentionSearchUser

/** 只记录选人面板插入的 @，位置与 TextFieldValue 一样使用 UTF-16 偏移。 */
data class CommentMention(val start: Int, val name: String, val uid: Long) {
    val end: Int get() = start + 1 + name.length

    fun matches(text: String): Boolean =
        uid > 0L && name.isNotBlank() && text.startsWith("@$name", start) &&
            (end == text.length || text[end].isWhitespace())
}

internal fun editCommentMentions(
    mentions: List<CommentMention>,
    before: String,
    after: String,
    cursor: Int,
    selected: List<MentionSearchUser> = emptyList(),
): List<CommentMention> {
    if (selected.isEmpty() && (mentions.isEmpty() || before == after)) return mentions
    // 用新光标限定公共前缀，避免在重复文本中把已删除的 @ 移到另一个同名文本。
    val prefixLimit = cursor.coerceIn(0, minOf(before.length, after.length))
    var prefix = 0
    while (prefix < prefixLimit && before[prefix] == after[prefix]) prefix++
    var suffix = 0
    while (suffix < minOf(before.length, after.length) - prefix &&
        before[before.lastIndex - suffix] == after[after.lastIndex - suffix]
    ) suffix++
    val insertedStart = cursor - selected.sumOf { it.name.length + 2 }
    val updated = buildList<CommentMention> {
        for (old in mentions) {
            val moved = when {
                old.end <= prefix -> old
                old.start >= before.length - suffix -> old.copy(start = old.start + after.length - before.length)
                else -> continue
            }
            if (selected.isNotEmpty() && moved.end > insertedStart && moved.start < cursor) continue
            if (moved.matches(after)) add(moved)
        }
        var offset = insertedStart
        for (user in selected) {
            val mention = CommentMention(offset, user.name, user.uid)
            if (mention.matches(after)) add(mention)
            offset = mention.end + 1
        }
    }
    return if (selected.isEmpty()) updated else updated.sortedBy { it.start }
}

internal fun CommentComposerDraft?.mentionIdsFor(message: String): Map<String, Long> {
    if (this == null || mentions.isEmpty() || text.trim() != message.trim()) return emptyMap()
    return buildMap {
        for (mention in mentions) {
            if (mention.matches(text)) putIfAbsent(mention.name, mention.uid)
        }
    }
}
