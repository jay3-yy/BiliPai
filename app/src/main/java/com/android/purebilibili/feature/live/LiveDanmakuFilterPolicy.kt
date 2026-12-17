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

    /** 返回命中的规则；null 表示放行。用于过滤历史只记录关键词/用户命中。 */
    fun matchedRule(item: LiveDanmakuItem): LiveDanmakuMatchedRule? {
        if (item.isSelf || item.isSystem || item.isSuperChat) return null
        if (blockImageOnlyDanmaku && isImageOnlyLiveDanmaku(item)) {
            return LiveDanmakuMatchedRule.ImageOnly
        }
        if (item.uid in userIds) return LiveDanmakuMatchedRule.User(item.uid)
        keywords.firstOrNull { item.text.contains(it) }
            ?.let { return LiveDanmakuMatchedRule.Keyword(it) }
        val privileged = item.isAdmin || item.guardLevel > 0
        if (!privileged && level > 0 && item.userLevelKnown && item.userLevel < level) {
            return LiveDanmakuMatchedRule.Level(level)
        }
        if (!privileged && blockNonFormalMembers &&
            item.userRankKnown && item.userRank < FORMAL_MEMBER_RANK
        ) {
            return LiveDanmakuMatchedRule.Rank
        }
        return null
    }

    fun blocks(item: LiveDanmakuItem): Boolean = matchedRule(item) != null
}

/** 直播弹幕命中类型；过滤历史当前只展示关键词和屏蔽用户。 */
internal sealed interface LiveDanmakuMatchedRule {
    data class Keyword(val word: String) : LiveDanmakuMatchedRule
    data class User(val uid: Long) : LiveDanmakuMatchedRule
    data class Level(val threshold: Int) : LiveDanmakuMatchedRule
    data object Rank : LiveDanmakuMatchedRule
    data object ImageOnly : LiveDanmakuMatchedRule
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
