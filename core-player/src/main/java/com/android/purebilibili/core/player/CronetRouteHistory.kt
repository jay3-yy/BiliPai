package com.android.purebilibili.core.player

/** 只记同一条线路上由 OkHttp 成功接管的连接错误，不保存带签名的媒体地址。 */
internal data class CronetRoute(val networkGeneration: Long, val accountScope: String, val host: String)

internal class CronetRouteHistory(private val nowMs: () -> Long) {
    private data class Sample(val atMs: Long, val cooling: Boolean)

    private val samples = object : LinkedHashMap<CronetRoute, Sample>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CronetRoute, Sample>?): Boolean =
            size > 32
    }

    @Synchronized
    fun isCooling(route: CronetRoute): Boolean {
        val sample = samples[route] ?: return false
        if (nowMs() - sample.atMs >= WINDOW_MS) {
            samples.remove(route)
            return false
        }
        return sample.cooling
    }

    @Synchronized
    fun recoveredByOkHttp(route: CronetRoute) {
        val now = nowMs()
        val previous = samples[route]
        val repeated = previous != null && now - previous.atMs < WINDOW_MS
        if (repeated && previous.cooling) return
        samples[route] = Sample(now, cooling = repeated)
    }

    @Synchronized
    fun cronetOpened(route: CronetRoute) {
        samples.remove(route)
    }

    private companion object {
        const val WINDOW_MS = 60_000L
    }
}
