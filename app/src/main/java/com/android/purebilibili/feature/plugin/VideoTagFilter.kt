package com.android.purebilibili.feature.plugin

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

internal class VideoTagLookupException(
    val code: Int,
    message: String,
) : Exception(message) {
    val isRateLimited: Boolean
        get() = code == 403 || code == 412 || code == 429 ||
            code == -412 || code == -429 || code in 500..599
}

/** Looks up actual archive tags only when the user has configured tag keywords. */
internal class VideoTagFilter(
    private val loadTags: suspend (String) -> List<String>,
    private val onFailure: (String, Exception) -> Unit = { _, _ -> },
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val maxCacheEntries: Int = 512,
    private val cacheTtlMs: Long = 30 * 60 * 1000L,
    private val batchTimeoutMs: Long = 4_000L,
    private val maxConcurrentRequests: Int = 2,
    private val requestIntervalMs: Long = 250L,
    private val failureBaseCooldownMs: Long = 30_000L,
    private val failureMaxCooldownMs: Long = 10 * 60 * 1000L,
    private val rateLimitBaseCooldownMs: Long = 2 * 60 * 1000L,
    private val rateLimitMaxCooldownMs: Long = 10 * 60 * 1000L,
    private val maxPendingRequests: Int = 32,
    private val requestScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val shouldNotifyOnCacheUpdate: (List<String>) -> Boolean = { true },
    private val onCacheUpdated: (String) -> Unit = {},
) {
    private data class CacheEntry(val tags: List<String>, val loadedAtMs: Long)
    private data class FailureEntry(val retryAtMs: Long, val attempts: Int)

    private class InFlight(
        val deferred: CompletableDeferred<List<String>?>,
    ) {
        var job: Job? = null
    }

    private sealed interface LookupPlan {
        data class Ready(val tags: List<String>) : LookupPlan
        data object Unavailable : LookupPlan
        data class Wait(val deferred: CompletableDeferred<List<String>?>) : LookupPlan
        data class Start(val entry: InFlight) : LookupPlan
    }

    private val stateMutex = Mutex()
    private val requestGate = Mutex()
    private val requests = Semaphore(maxConcurrentRequests.coerceAtLeast(1))
    private val cache = LinkedHashMap<String, CacheEntry>(16, 0.75f, true)
    private val failures = LinkedHashMap<String, FailureEntry>(16, 0.75f, true)
    private val inFlight = HashMap<String, InFlight>()
    private var pendingCacheNotify = false
    private var nextRequestAtMs = 0L
    private var circuitOpenUntilMs = 0L
    private var consecutiveRateLimits = 0

    suspend fun <T> filter(
        items: List<T>,
        keywords: List<String>,
        bvid: (T) -> String,
        onBlocked: (T, String) -> Unit = { _, _ -> },
    ): List<T> {
        if (items.isEmpty() || keywords.isEmpty()) return items
        val normalizedKeywords = keywords.map(String::trim).filter(String::isNotEmpty).distinct()
        if (normalizedKeywords.isEmpty()) return items
        val matches = arrayOfNulls<String>(items.size)
        // The feed is already available: an auxiliary endpoint must not hold it for many
        // sequential network timeouts. Completed matches survive; unfinished lookups stay visible.
        // Only this deadline is consumed here; cancellation by the screen owner still propagates.
        withTimeoutOrNull(batchTimeoutMs) {
            coroutineScope {
                items.mapIndexed { index, item ->
                    async {
                        val id = bvid(item)
                        if (id.isNotBlank()) {
                            val tags = tagsFor(id) ?: return@async
                            matches[index] = normalizedKeywords.firstOrNull { keyword ->
                                tags.any { tag -> tag.contains(keyword, ignoreCase = true) }
                            }
                        }
                    }
                }.awaitAll()
            }
        }
        if (matches.all { it == null }) return items
        return items.filterIndexed { index, item ->
            val keyword = matches[index]
            if (keyword != null) onBlocked(item, keyword)
            keyword == null
        }
    }

    suspend fun <T> filterCached(
        items: List<T>,
        keywords: List<String>,
        bvid: (T) -> String,
        onBlocked: (T, String) -> Unit = { _, _ -> },
    ): List<T> = filterFromCache(
        items = items,
        keywords = keywords,
        bvid = bvid,
        prefetchMissing = false,
        onBlocked = onBlocked,
    )

    suspend fun <T> filterCachedAndPrefetch(
        items: List<T>,
        keywords: List<String>,
        bvid: (T) -> String,
        onBlocked: (T, String) -> Unit = { _, _ -> },
    ): List<T> = filterFromCache(
        items = items,
        keywords = keywords,
        bvid = bvid,
        prefetchMissing = true,
        onBlocked = onBlocked,
    )

    private suspend fun <T> filterFromCache(
        items: List<T>,
        keywords: List<String>,
        bvid: (T) -> String,
        prefetchMissing: Boolean,
        onBlocked: (T, String) -> Unit,
    ): List<T> {
        if (items.isEmpty() || keywords.isEmpty()) return items
        val normalizedKeywords = keywords.map(String::trim).filter(String::isNotEmpty).distinct()
        if (normalizedKeywords.isEmpty()) return items
        val matches = arrayOfNulls<String>(items.size)
        val missingIds = LinkedHashSet<String>()
        stateMutex.withLock {
            val now = nowMs()
            items.forEachIndexed { index, item ->
                val id = bvid(item)
                if (id.isBlank()) return@forEachIndexed
                val entry = cache[id]
                if (entry != null && now - entry.loadedAtMs >= cacheTtlMs) {
                    cache.remove(id)
                }
                val usableEntry = cache[id]
                if (usableEntry != null) {
                    matches[index] = normalizedKeywords.firstOrNull { keyword ->
                        usableEntry.tags.any { tag -> tag.contains(keyword, ignoreCase = true) }
                    }
                } else if (prefetchMissing) {
                    missingIds += id
                }
            }
        }
        missingIds.forEach { id ->
            prefetch(id)
        }
        if (matches.all { it == null }) return items
        return items.filterIndexed { index, item ->
            val keyword = matches[index]
            if (keyword != null) onBlocked(item, keyword)
            keyword == null
        }
    }

    internal suspend fun cancelPending() {
        val pending = stateMutex.withLock {
            val snapshot = inFlight.values.toList()
            inFlight.clear()
            snapshot
        }
        pending.forEach { entry ->
            entry.job?.cancel()
            entry.deferred.complete(null)
        }
    }

    private suspend fun planLookup(bvid: String): LookupPlan {
        return stateMutex.withLock {
            val now = nowMs()
            cache[bvid]?.let { entry ->
                if (now - entry.loadedAtMs < cacheTtlMs) {
                    return@withLock LookupPlan.Ready(entry.tags)
                }
                cache.remove(bvid)
            }
            if (circuitOpenUntilMs > now) {
                return@withLock LookupPlan.Unavailable
            }
            failures[bvid]?.let { failure ->
                if (failure.retryAtMs > now) {
                    return@withLock LookupPlan.Unavailable
                }
                failures.remove(bvid)
            }
            inFlight[bvid]?.let { entry ->
                return@withLock LookupPlan.Wait(entry.deferred)
            }
            if (inFlight.size >= maxPendingRequests.coerceAtLeast(1)) {
                return@withLock LookupPlan.Unavailable
            }
            val entry = InFlight(CompletableDeferred())
            inFlight[bvid] = entry
            LookupPlan.Start(entry)
        }
    }

    private suspend fun tagsFor(bvid: String): List<String>? {
        val plan = planLookup(bvid)
        return when (plan) {
            is LookupPlan.Ready -> plan.tags
            LookupPlan.Unavailable -> null
            is LookupPlan.Wait -> plan.deferred.await()
            is LookupPlan.Start -> {
                startLookup(bvid, plan.entry)
                plan.entry.deferred.await()
            }
        }
    }

    private suspend fun prefetch(bvid: String) {
        val plan = planLookup(bvid)
        if (plan is LookupPlan.Start) {
            startLookup(bvid, plan.entry)
        }
    }

    private suspend fun startLookup(bvid: String, entry: InFlight) {
        val job = requestScope.launch(start = CoroutineStart.LAZY) {
            performLookup(bvid, entry)
        }
        val shouldStart = stateMutex.withLock {
            entry.job = job
            if (inFlight[bvid] !== entry) {
                job.cancel()
                false
            } else {
                true
            }
        }
        if (!shouldStart) {
            entry.deferred.complete(null)
            return
        }
        job.start()
        if (job.isCancelled) {
            stateMutex.withLock {
                if (inFlight[bvid] === entry) inFlight.remove(bvid)
            }
            entry.deferred.complete(null)
        }
    }

    private suspend fun performLookup(bvid: String, entry: InFlight) {
        var matchedForNotify = false
        try {
            val tags = requests.withPermit {
                paceRequestStart()
                loadTags(bvid)
            }
            matchedForNotify = runCatching { shouldNotifyOnCacheUpdate(tags) }.getOrDefault(true)
            stateMutex.withLock {
                val now = nowMs()
                cache[bvid] = CacheEntry(tags, now)
                while (cache.size > maxCacheEntries.coerceAtLeast(1)) {
                    val oldest = cache.entries.iterator()
                    oldest.next()
                    oldest.remove()
                }
                failures.remove(bvid)
                if (now >= circuitOpenUntilMs) {
                    consecutiveRateLimits = 0
                    circuitOpenUntilMs = 0L
                }
            }
            entry.deferred.complete(tags)
        } catch (cancelled: CancellationException) {
            entry.deferred.complete(null)
            throw cancelled
        } catch (error: Exception) {
            runCatching { onFailure(bvid, error) }
            recordFailure(bvid, error)
            entry.deferred.complete(null)
        } finally {
            var shouldEmitBatch = false
            stateMutex.withLock {
                if (inFlight[bvid] === entry) inFlight.remove(bvid)
                if (matchedForNotify) pendingCacheNotify = true
                if (pendingCacheNotify && inFlight.isEmpty()) {
                    pendingCacheNotify = false
                    shouldEmitBatch = true
                }
            }
            if (shouldEmitBatch) {
                runCatching { onCacheUpdated(bvid) }
            }
        }
    }

    private suspend fun paceRequestStart() {
        requestGate.withLock {
            val waitMs = (nextRequestAtMs - nowMs()).coerceAtLeast(0L)
            if (waitMs > 0L) delay(waitMs)
            nextRequestAtMs = nowMs() + requestIntervalMs.coerceAtLeast(0L)
        }
    }

    private suspend fun recordFailure(bvid: String, error: Exception) {
        stateMutex.withLock {
            val now = nowMs()
            val attempts = (failures[bvid]?.attempts ?: 0) + 1
            failures[bvid] = FailureEntry(
                retryAtMs = now + exponentialBackoff(
                    baseMs = failureBaseCooldownMs,
                    maxMs = failureMaxCooldownMs,
                    attempt = attempts,
                ),
                attempts = attempts,
            )
            while (failures.size > MAX_FAILURE_ENTRIES) {
                val oldest = failures.entries.iterator()
                oldest.next()
                oldest.remove()
            }
            if ((error as? VideoTagLookupException)?.isRateLimited == true) {
                consecutiveRateLimits = (consecutiveRateLimits + 1).coerceAtMost(8)
                val cooldown = exponentialBackoff(
                    baseMs = rateLimitBaseCooldownMs,
                    maxMs = rateLimitMaxCooldownMs,
                    attempt = consecutiveRateLimits,
                )
                circuitOpenUntilMs = maxOf(circuitOpenUntilMs, now + cooldown)
            }
        }
    }

    private fun exponentialBackoff(baseMs: Long, maxMs: Long, attempt: Int): Long {
        if (baseMs <= 0L || maxMs <= 0L) return 0L
        val shift = (attempt - 1).coerceIn(0, 20)
        val multiplier = 1L shl shift
        return if (baseMs > maxMs / multiplier) {
            maxMs
        } else {
            (baseMs * multiplier).coerceAtMost(maxMs)
        }
    }

    private companion object {
        const val MAX_FAILURE_ENTRIES = 256
    }
}
