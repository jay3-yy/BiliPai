package com.android.purebilibili.core.plugin.web

/**
 * Decouples single-extension IPC timeouts and isolated crashes from pausing all extensions.
 *
 * - Normal completion or explicit server errors reset the failure streak.
 * - A single IPC timeout cancels and blames only the offending call so its own circuit breaker trips.
 * - Global safety pause engages only after repeated crashes/timeouts within the same safety generation.
 */
internal class SandboxFailurePolicy(
    private val maxConsecutiveDisconnects: Int = 2,
    private val maxConsecutiveTimeoutsPerOwner: Int = 2,
) {
    private var trackedGeneration: Long = -1L
    private var consecutiveDisconnects: Int = 0
    private val consecutiveTimeoutsByOwner = mutableMapOf<String, Int>()

    private fun syncGeneration(generation: Long) {
        if (trackedGeneration != generation) {
            trackedGeneration = generation
            consecutiveDisconnects = 0
            consecutiveTimeoutsByOwner.clear()
        }
    }

    @Synchronized
    fun recordHealthyResponse(generation: Long, ownerId: String) {
        syncGeneration(generation)
        consecutiveDisconnects = 0
        if (ownerId.isNotBlank()) {
            consecutiveTimeoutsByOwner.remove(ownerId)
        }
    }

    /** Returns true when repeated timeouts warrant pausing the whole sandbox. */
    @Synchronized
    fun recordTimeout(generation: Long, ownerId: String): Boolean {
        syncGeneration(generation)
        if (ownerId.isBlank()) {
            return ++consecutiveDisconnects >= maxConsecutiveDisconnects
        }
        val count = (consecutiveTimeoutsByOwner[ownerId] ?: 0) + 1
        consecutiveTimeoutsByOwner[ownerId] = count
        return count >= maxConsecutiveTimeoutsPerOwner
    }

    /** Returns true when repeated disconnects warrant pausing the whole sandbox. */
    @Synchronized
    fun recordDisconnect(generation: Long, soleOwnerId: String?): Boolean {
        syncGeneration(generation)
        consecutiveDisconnects += 1
        if (!soleOwnerId.isNullOrBlank()) {
            consecutiveTimeoutsByOwner[soleOwnerId] = (consecutiveTimeoutsByOwner[soleOwnerId] ?: 0) + 1
        }
        return consecutiveDisconnects >= maxConsecutiveDisconnects
    }

    @Synchronized
    fun reset(generation: Long) {
        trackedGeneration = generation
        consecutiveDisconnects = 0
        consecutiveTimeoutsByOwner.clear()
    }
}
