package com.android.purebilibili.core.plugin.bpx

/**
 * 轻量内存 TTL 结果缓存：
 * 避免 `home.lens` / `community.craft` / `player.track` 在相同视频与配置下重复触发 QuickJS 执行。
 * 扩展更新、设置变更、开关切换或卸载时按 extensionId 立即失效。
 */
internal class BpxSlotResultCache(
    private val maxEntries: Int = 64,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) {
    private data class CacheEntry(
        val extensionId: String,
        val payloadJson: String,
        val expiresAtMs: Long,
    )

    private val entries = object : LinkedHashMap<String, CacheEntry>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?): Boolean {
            return size > maxEntries
        }
    }

    @Synchronized
    fun get(cacheKey: String): String? {
        val entry = entries[cacheKey] ?: return null
        if (nowProvider() > entry.expiresAtMs) {
            entries.remove(cacheKey)
            return null
        }
        return entry.payloadJson
    }

    @Synchronized
    fun put(extensionId: String, cacheKey: String, payloadJson: String, ttlMs: Long) {
        if (ttlMs <= 0L) return
        entries[cacheKey] = CacheEntry(
            extensionId = extensionId,
            payloadJson = payloadJson,
            expiresAtMs = nowProvider() + ttlMs,
        )
    }

    @Synchronized
    fun invalidateExtension(extensionId: String) {
        val it = entries.entries.iterator()
        while (it.hasNext()) {
            if (it.next().value.extensionId == extensionId) {
                it.remove()
            }
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
