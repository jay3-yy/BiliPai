package com.android.purebilibili.data.repository

import kotlin.math.min

internal enum class SponsorBlockNodeHealthState {
    AVAILABLE,
    OPEN,
    RECOVERING,
}

internal data class SponsorBlockNodeRouterStatus(
    val baseUrl: String,
    val active: Boolean,
    val healthState: SponsorBlockNodeHealthState,
    val openUntilMs: Long = 0L,
    val backoffLevel: Int = 0,
)

/**
 * Multi-node failover and circuit-breaking router modeled after BilibiliSponsorBlock's serverRouter.
 * Tracks per-node exponential backoff on transport/5xx failures and filters read-only mirrors on writes.
 */
internal class SponsorBlockServerRouter(
    private val nowMs: () -> Long,
    private val backoffScheduleMs: List<Long> = DEFAULT_BACKOFF_SCHEDULE_MS,
) {
    private data class NodeHealth(
        var openUntilMs: Long = 0L,
        var backoffLevel: Int = 0,
    )

    private val lock = Any()
    private val healthByUrl = mutableMapOf<String, NodeHealth>()
    private val activeByPool = mutableMapOf<List<String>, String>()

    fun resolveCandidatePool(
        primaryUrl: String,
        fallbackUrls: List<String>,
        defaultPrimaryUrl: String,
        defaultBackupUrl: String,
    ): List<String> {
        val primary = primaryUrl.trimEnd('/')
        if (primary.isBlank()) return emptyList()
        val configuredFallbacks = fallbackUrls
            .map { it.trimEnd('/') }
            .filter { it.isNotBlank() && it != primary }
            .distinct()
        val effectiveFallbacks = if (configuredFallbacks.isEmpty() && primary == defaultPrimaryUrl.trimEnd('/')) {
            listOf(defaultBackupUrl.trimEnd('/')).filter { it.isNotBlank() && it != primary }
        } else {
            configuredFallbacks
        }
        return listOf(primary) + effectiveFallbacks
    }

    fun selectReadCandidates(candidates: List<String>): List<String> {
        val unique = candidates.map { it.trimEnd('/') }.filter { it.isNotBlank() }.distinct()
        if (unique.size <= 1) return unique

        return synchronized(lock) {
            val time = nowMs()
            val ordered = prioritizeActive(unique)
            val ready = mutableListOf<String>()
            val open = mutableListOf<Pair<String, Long>>()

            for (url in ordered) {
                val health = healthByUrl[url]
                if (health == null || health.openUntilMs <= time) {
                    ready += url
                } else {
                    open += url to health.openUntilMs
                }
            }

            if (ready.isNotEmpty()) {
                ready
            } else {
                // Every configured node is currently open; still try the one closest to expiring.
                open.sortedBy { it.second }.map { it.first }
            }
        }
    }

    fun resolveWritableServer(
        primaryUrl: String,
        fallbackUrls: List<String>,
        knownNodes: List<SponsorBlockServerNode>,
        defaultPrimaryUrl: String,
        defaultBackupUrl: String,
    ): String {
        val pool = resolveCandidatePool(primaryUrl, fallbackUrls, defaultPrimaryUrl, defaultBackupUrl)
        if (pool.isEmpty()) return primaryUrl.trimEnd('/')

        val readOnlyUrls = knownNodes.asSequence()
            .filter { it.isReadOnly }
            .map { it.baseUrl.trimEnd('/') }
            .toSet()

        val writable = pool.filterNot { it in readOnlyUrls }
        if (writable.isEmpty()) {
            // If all configured nodes are read-only mirrors, route writes to the primary official node if known.
            val officialWritable = knownNodes.firstOrNull { it.isPrimary && !it.isReadOnly }?.baseUrl?.trimEnd('/')
            return officialWritable ?: pool.first()
        }
        return selectReadCandidates(writable).firstOrNull() ?: writable.first()
    }

    fun recordSuccess(
        baseUrl: String,
        pool: List<String> = emptyList(),
        updateActive: Boolean = pool.size > 1,
    ) {
        val normalized = baseUrl.trimEnd('/')
        if (normalized.isBlank()) return
        val normalizedPool = pool.map { it.trimEnd('/') }.filter { it.isNotBlank() }.distinct()
        synchronized(lock) {
            healthByUrl.remove(normalized)
            if (updateActive && normalizedPool.size > 1 && normalized in normalizedPool) {
                activeByPool[normalizedPool] = normalized
            }
        }
    }

    fun recordFailure(baseUrl: String) {
        val normalized = baseUrl.trimEnd('/')
        if (normalized.isBlank()) return
        synchronized(lock) {
            val time = nowMs()
            val health = healthByUrl.getOrPut(normalized) { NodeHealth() }
            val scheduleIndex = min(health.backoffLevel, backoffScheduleMs.lastIndex.coerceAtLeast(0))
            val delayMs = backoffScheduleMs.getOrElse(scheduleIndex) { DEFAULT_BACKOFF_SCHEDULE_MS.first() }
            health.backoffLevel = (health.backoffLevel + 1).coerceAtMost(backoffScheduleMs.size)
            health.openUntilMs = time + delayMs.coerceAtMost(Long.MAX_VALUE - time)
            activeByPool.entries.removeAll { it.value == normalized }
        }
    }

    fun recordProbeResult(baseUrl: String, reachable: Boolean) {
        val normalized = baseUrl.trimEnd('/')
        if (normalized.isBlank()) return
        synchronized(lock) {
            if (reachable) {
                healthByUrl.remove(normalized)
            } else {
                val time = nowMs()
                val health = healthByUrl.getOrPut(normalized) { NodeHealth() }
                if (health.openUntilMs <= time) {
                    val delayMs = backoffScheduleMs.firstOrNull() ?: DEFAULT_BACKOFF_SCHEDULE_MS.first()
                    health.backoffLevel = maxOf(health.backoffLevel, 1)
                    health.openUntilMs = time + delayMs.coerceAtMost(Long.MAX_VALUE - time)
                }
            }
        }
    }

    fun reset(baseUrl: String? = null) {
        synchronized(lock) {
            if (baseUrl == null) {
                healthByUrl.clear()
                activeByPool.clear()
            } else {
                val normalized = baseUrl.trimEnd('/')
                healthByUrl.remove(normalized)
                activeByPool.entries.removeAll { it.value == normalized }
            }
        }
    }

    fun statusSnapshot(urls: List<String>): Map<String, SponsorBlockNodeRouterStatus> {
        val unique = urls.map { it.trimEnd('/') }.filter { it.isNotBlank() }.distinct()
        return synchronized(lock) {
            val time = nowMs()
            val activeNodes = activeByPool.values.toSet()
            unique.associateWith { url ->
                val health = healthByUrl[url]
                val state = when {
                    health == null -> SponsorBlockNodeHealthState.AVAILABLE
                    health.openUntilMs > time -> SponsorBlockNodeHealthState.OPEN
                    health.backoffLevel > 0 -> SponsorBlockNodeHealthState.RECOVERING
                    else -> SponsorBlockNodeHealthState.AVAILABLE
                }
                SponsorBlockNodeRouterStatus(
                    baseUrl = url,
                    active = url in activeNodes,
                    healthState = state,
                    openUntilMs = health?.openUntilMs ?: 0L,
                    backoffLevel = health?.backoffLevel ?: 0,
                )
            }
        }
    }

    private fun prioritizeActive(unique: List<String>): List<String> {
        val currentActive = activeByPool[unique]?.takeIf { it in unique } ?: return unique
        return listOf(currentActive) + unique.filterNot { it == currentActive }
    }

    internal companion object {
        val DEFAULT_BACKOFF_SCHEDULE_MS = listOf(
            5 * 60 * 1_000L,
            15 * 60 * 1_000L,
            60 * 60 * 1_000L,
            6 * 60 * 60 * 1_000L,
        )
    }
}
