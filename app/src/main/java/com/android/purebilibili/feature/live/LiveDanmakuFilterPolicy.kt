package com.android.purebilibili.feature.live

import com.android.purebilibili.data.model.response.splitLiveMessageEmotes
import com.android.purebilibili.data.repository.LiveShieldInfo

private const val FORMAL_MEMBER_RANK = 10_000

/** Applies the live shield rules that can be evaluated from each incoming message. */
internal class LiveDanmakuFilterPolicy(
    info: LiveShieldInfo = LiveShieldInfo(),
    blockImageOnlyDanmaku: Boolean = false,
) {
    private val keywords = info.keywords.map { it.keyword }.filter { it.isNotBlank() }
    private val userIds = info.users.map { it.uid }.filter { it > 0L }.toSet()
    private val level = info.level.coerceAtLeast(0)
    private val blockImageOnlyDanmaku = blockImageOnlyDanmaku
    private val blockNonFormalMembers = info.rank > 0

    fun blocks(item: LiveDanmakuItem): Boolean {
        if (item.isSelf || item.isSystem || item.isSuperChat) return false
        if (blockImageOnlyDanmaku && isImageOnlyLiveDanmaku(item)) return true
        if (item.uid in userIds) return true
        if (keywords.any { item.text.contains(it) }) return true
        val privileged = item.isAdmin || item.guardLevel > 0
        if (!privileged && level > 0 && item.userLevelKnown && item.userLevel < level) return true
        if (!privileged && blockNonFormalMembers &&
            item.userRankKnown && item.userRank < FORMAL_MEMBER_RANK
        ) return true
        return false
    }
}

/** 整条弹幕都是表情图片或表情占位，没有真实文字。 */
internal fun isImageOnlyLiveDanmaku(item: LiveDanmakuItem): Boolean {
    if (item.isSystem || item.isSuperChat) return false
    val resources = buildMap {
        putAll(item.inlineEmotes)
        item.emoticon?.takeIf { it.url.isNotBlank() }?.let { putIfAbsent(item.text, it) }
    }
    if (resources.isEmpty()) return false
    if (!item.text.isBlank()) {
        val nonEmoteText = splitLiveMessageEmotes(item.text, resources.keys)
            .filterNot { it.second }
            .joinToString("") { it.first.trim() }
        if (nonEmoteText.isNotEmpty()) return false
    }
    return true
}
