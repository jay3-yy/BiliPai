package com.android.purebilibili.feature.live

import com.android.purebilibili.data.repository.LiveShieldInfo

internal enum class LiveShieldRule(val apiType: String) {
    LEVEL("level"),
    RANK("rank"),
    VERIFY("verify");

    val isCloudSynced: Boolean get() = this != LEVEL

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
    val confirmed: Boolean
        get() = saved.all { (rule, value) ->
            !rule.isCloudSynced || refreshed?.let(rule::valueIn) == value
        }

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
    val refreshed = if (saved.keys.any { it.isCloudSynced }) read().getOrNull() else null
    return LiveShieldRuleUpdate(saved, firstFailure, refreshed)
}
