package com.android.purebilibili.feature.live

import com.android.purebilibili.data.repository.LiveShieldInfo

internal class LiveDanmakuFilterPolicy(info: LiveShieldInfo = LiveShieldInfo()) {
    private val keywords = info.keywords.map { it.keyword }.filter { it.isNotBlank() }
    private val userIds = info.users.map { it.uid }.filter { it > 0L }.toSet()
    private val minimumLevel = info.level

    fun blocks(item: LiveDanmakuItem): Boolean =
        !item.isSelf && !item.isSystem && !item.isSuperChat &&
            (item.uid in userIds || keywords.any { item.text.contains(it) } ||
                (minimumLevel > 0 && item.userLevel != null && item.userLevel in 0 until minimumLevel))
}
