package com.android.purebilibili.core.store

import java.text.Normalizer

const val COMMENT_BLOCK_LEVEL_OFF = -1
const val COMMENT_BLOCK_LEVEL_MIN = 0
const val COMMENT_BLOCK_LEVEL_MAX = 6

fun clampCommentBlockMaxLevel(value: Int): Int =
    if (value < COMMENT_BLOCK_LEVEL_MIN) COMMENT_BLOCK_LEVEL_OFF
    else value.coerceAtMost(COMMENT_BLOCK_LEVEL_MAX)

enum class CommentBlockMentionMode(val value: Int) {
    OFF(0),
    PURE_ONLY(1),
    TWO_OR_MORE(2),
    ANY(3);

    companion object {
        fun fromValue(value: Int): CommentBlockMentionMode =
            entries.firstOrNull { it.value == value } ?: OFF
    }
}

enum class CommentBlockRuleType {
    AUTHOR,
    NICKNAME,
    EXACT_NICKNAME,
    KEYWORD,
    ;

    fun key(value: String): String? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        return when (this) {
            AUTHOR -> trimmed.takeWhile { !it.isWhitespace() }.toLongOrNull()
                ?.takeIf { it > 0L }?.toString()
            NICKNAME, EXACT_NICKNAME -> normalizeCommentNickname(trimmed)?.let { nickname ->
                nicknameWithoutMention(nickname) ?: nickname
            }
            KEYWORD -> trimmed.lowercase()
        }
    }
}

data class CommentBlockRules(
    val enabled: Boolean = true,
    val mentionMode: CommentBlockMentionMode = CommentBlockMentionMode.OFF,
    val pureEmotionOnly: Boolean = false,
    val maxBlockedLevel: Int = COMMENT_BLOCK_LEVEL_OFF,
    val authors: Set<String> = emptySet(),
    val nicknames: Set<String> = emptySet(),
    val keywords: Set<String> = emptySet(),
    val exactNicknames: Set<String> = emptySet(),
) {
    private val authorMids = authors.mapNotNull { CommentBlockRuleType.AUTHOR.key(it)?.toLongOrNull() }.toSet()
    private val nicknameKeywords = compileCommentNicknameMatches(nicknames)
    private val exactNicknameMatches = compileCommentNicknameMatches(exactNicknames)

    val active: Boolean
        get() = enabled && (authors.isNotEmpty() || nicknameKeywords.isNotEmpty() ||
            exactNicknameMatches.isNotEmpty() || keywords.isNotEmpty() ||
            mentionMode != CommentBlockMentionMode.OFF || pureEmotionOnly ||
            maxBlockedLevel in COMMENT_BLOCK_LEVEL_MIN..COMMENT_BLOCK_LEVEL_MAX)

    fun entries(type: CommentBlockRuleType): Set<String> = when (type) {
        CommentBlockRuleType.AUTHOR -> authors
        CommentBlockRuleType.NICKNAME -> nicknames
        CommentBlockRuleType.EXACT_NICKNAME -> exactNicknames
        CommentBlockRuleType.KEYWORD -> keywords
    }

    fun blocks(mid: Long, nickname: String, body: String, authorLevel: Int = -1): Boolean {
        if (!active) return false
        if (mid in authorMids) return true
        if (maxBlockedLevel in COMMENT_BLOCK_LEVEL_MIN..COMMENT_BLOCK_LEVEL_MAX &&
            authorLevel in COMMENT_BLOCK_LEVEL_MIN..maxBlockedLevel
        ) {
            return true
        }
        if (nicknameKeywords.isNotEmpty() || exactNicknameMatches.isNotEmpty()) {
            val name = normalizeCommentNickname(nickname)
            if (name != null && (name in exactNicknameMatches || nicknameKeywords.any { name.contains(it) })) {
                return true
            }
        }
        if (mentionMode != CommentBlockMentionMode.OFF && blocksCommentsByMentions(commentBodyWithoutReplyPrefix(body))) return true
        return keywords.any { it.isNotBlank() && body.contains(it, ignoreCase = true) }
    }

    private fun blocksCommentsByMentions(body: String): Boolean {
        return when (mentionMode) {
            CommentBlockMentionMode.OFF -> false
            CommentBlockMentionMode.PURE_ONLY -> isPureMentionComment(body)
            CommentBlockMentionMode.TWO_OR_MORE -> isPureMentionComment(body) || mentions(body).take(2).count() == 2
            CommentBlockMentionMode.ANY -> mentions(body).any()
        }
    }
}

private fun compileCommentNicknameMatches(entries: Set<String>): Set<String> = buildSet {
    for (entry in entries) {
        val nickname = normalizeCommentNickname(entry) ?: continue
        add(nickname)
        val nameWithoutMention = nicknameWithoutMention(nickname) ?: continue
        add(nameWithoutMention)
        add("@$nameWithoutMention")
        add("＠$nameWithoutMention")
    }
}

private fun nicknameWithoutMention(nickname: String): String? =
    if (nickname.startsWith('@') || nickname.startsWith('＠')) {
        nickname.drop(1).trimStart().takeIf(String::isNotEmpty)
    } else null

internal fun removeCommentNicknameConflicts(current: Set<String>, added: Set<String>): Set<String> {
    val keys = added.mapNotNull(CommentBlockRuleType.NICKNAME::key).toSet()
    return current.filterNot { CommentBlockRuleType.NICKNAME.key(it) in keys }.toSet()
}

private fun normalizeCommentNickname(value: String): String? {
    // Keep joiners and variation selectors that are part of an actual emoji or name.
    val visibleText = value.filterNot { it in "\u200B\u200E\u200F\u2060\uFEFF" }.trim()
    return visibleText.takeIf(String::isNotEmpty)?.let {
        Normalizer.normalize(it, Normalizer.Form.NFC).lowercase()
    }
}

internal fun editCommentBlockEntries(
    type: CommentBlockRuleType,
    current: Set<String>,
    added: Set<String>,
    removed: Set<String>,
): Set<String> {
    val rules = current.mapNotNull { value -> type.key(value)?.let { it to value } }.toMap().toMutableMap()
    for (value in removed) type.key(value)?.let { rules.remove(it, value.trim()) }
    for (value in added) type.key(value)?.let { rules.putIfAbsent(it, value.trim()) }
    return rules.values.toSet()
}

private val COMMENT_MENTION_REGEX = Regex("""[@＠][^@＠\s\[\],，。．、:：!?！？;；]+""")
private val COMMENT_REPLY_PREFIX_REGEX = Regex("""^\s*回复\s*[@＠][^@＠:：\r\n]+[:：]""")
private val EMAIL_DOMAIN = Regex("""@[a-zA-Z0-9-]+(?:\.[a-zA-Z0-9-]+)+""")

internal fun commentBodyWithoutReplyPrefix(body: String): String =
    COMMENT_REPLY_PREFIX_REGEX.find(body)?.let { body.substring(it.range.last + 1) } ?: body

private fun mentions(body: String) = COMMENT_MENTION_REGEX.findAll(body).filterNot { match ->
    val start = match.range.first
    start > 0 && body[start - 1].isLetterOrDigit() && EMAIL_DOMAIN.matchesAt(body, start)
}

private fun isPureMentionComment(body: String): Boolean {
    var cursor = 0
    var hasMention = false
    while (cursor < body.length) {
        val current = body[cursor]
        if (current.isWhitespace() || current == '[' || current == ']' || current == ',' || current == '，' || current == '。' || current == '．' || current == '、') {
            cursor++
            continue
        }
        val match = COMMENT_MENTION_REGEX.matchAt(body, cursor) ?: return false
        cursor += match.value.length
        hasMention = true
    }
    return hasMention
}
