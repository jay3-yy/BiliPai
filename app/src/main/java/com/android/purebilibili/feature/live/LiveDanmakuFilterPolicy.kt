package com.android.purebilibili.feature.live

import com.android.purebilibili.data.repository.LiveShieldInfo

private const val FORMAL_MEMBER_RANK = 10_000

/** Applies the live shield rules that can be evaluated from each incoming message. */
internal class LiveDanmakuFilterPolicy(info: LiveShieldInfo = LiveShieldInfo()) {
    private val keywords = info.keywords.map { it.keyword }.filter { it.isNotBlank() }
    private val userIds = info.users.map { it.uid }.filter { it > 0L }.toSet()
    private val level = info.level.coerceAtLeast(0)
    private val blockNonFormalMembers = info.rank > 0

    fun blocks(item: LiveDanmakuItem): Boolean {
        if (item.isSelf || item.isSystem || item.isSuperChat) return false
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
