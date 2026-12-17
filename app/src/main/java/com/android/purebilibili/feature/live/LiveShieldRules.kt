package com.android.purebilibili.feature.live

import com.android.purebilibili.data.repository.LiveShieldInfo

internal enum class LiveShieldRule(val localLabel: String) {
    LEVEL("level"),
    RANK("rank"),
    VERIFY("verify");

    fun valueIn(info: LiveShieldInfo): Int = when (this) {
        LEVEL -> info.level
        RANK -> info.rank
        VERIFY -> info.verify
    }

    fun update(info: LiveShieldInfo, value: Int): LiveShieldInfo = when (this) {
        LEVEL -> info.copy(level = value)
        RANK -> info.copy(rank = value)
        VERIFY -> info.copy(verify = value)
    }
}

internal data class LiveShieldRuleUpdate(
    val saved: Map<LiveShieldRule, Int>,
    val firstFailure: Throwable?,
    val refreshed: LiveShieldInfo?,
) {
    /** 所有规则均已本地持久化；只要有成功写入即视为确认。 */
    val confirmed: Boolean get() = saved.isNotEmpty()

    /** 云端回读只用于补充关键词/用户列表；规则值以本地写入为准。 */
    fun mergeWith(previous: LiveShieldInfo?): LiveShieldInfo =
        saved.entries.fold(refreshed ?: previous ?: LiveShieldInfo()) { info, (rule, value) ->
            rule.update(info, value)
        }
}

internal suspend fun saveLiveShieldRules(
    changes: Map<LiveShieldRule, Int>,
    write: suspend (LiveShieldRule, Int) -> Result<Unit>,
    read: suspend () -> Result<LiveShieldInfo>,
): LiveShieldRuleUpdate {
    val saved = mutableMapOf<LiveShieldRule, Int>()
    var firstFailure: Throwable? = null
    for ((rule, value) in changes) {
        write(rule, value).fold(
            onSuccess = { saved[rule] = value },
            onFailure = { if (firstFailure == null) firstFailure = it },
        )
    }
    // 等级阈值完全本地化；rank/verify 变更后仍读取一次云端以刷新关键词和屏蔽用户列表。
    val refreshed = if (saved.keys.any { it != LiveShieldRule.LEVEL }) read().getOrNull() else null
    return LiveShieldRuleUpdate(saved, firstFailure, refreshed)
}
