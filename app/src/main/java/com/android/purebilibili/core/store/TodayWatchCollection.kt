package com.android.purebilibili.core.store

/** 每次重新启用或清空都产生新的采集期，旧任务不能跨期提交。 */
internal class TodayWatchCollection {
    @Volatile
    private var epoch: Any? = null

    fun setEnabled(enabled: Boolean) {
        epoch = if (enabled) Any() else null
    }

    fun invalidate() {
        if (epoch != null) epoch = Any()
    }

    fun session(
        enabled: Boolean,
        account: AccountSessionIdentity,
        historyMid: () -> Long,
    ): TodayWatchSession? {
        if (!enabled) return null
        val active = epoch ?: return null
        return TodayWatchSession(active, account, historyMid())
    }
}

internal data class TodayWatchSession(
    val epoch: Any,
    val account: AccountSessionIdentity,
    val historyMid: Long,
)

/** 只计算同一次启用、同一账号内的增量。中途开启时首次采样仅建立基线。 */
internal class TodayWatchProgress {
    private var session: TodayWatchSession? = null
    private var positionSec = 0L

    fun reset(current: TodayWatchSession?, position: Long) {
        session = current
        positionSec = if (current == null) 0L else position.coerceAtLeast(0L)
    }

    fun advance(current: TodayWatchSession?, position: Long): Long {
        val previous = positionSec
        val continuous = current != null && current == session
        reset(current, position)
        return if (continuous) (positionSec - previous).coerceIn(0L, 45L) else 0L
    }
}
