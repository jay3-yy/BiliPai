package com.android.purebilibili.app

internal const val STARTUP_RECOVERY_THRESHOLD = 2
internal const val STARTUP_RECOVERY_WINDOW_MS = 5 * 60_000L
internal const val STARTUP_STABLE_FOREGROUND_MS = 2_500L
private const val MARKER_FORMAT_VERSION = "v1"

internal data class StartupRecoveryDecision(val failedAttempts: Int, val recover: Boolean)

internal data class StartupRecoveryMarker(
    val buildKey: String,
    val attempts: Int,
    val pending: Boolean,
    val recovery: Boolean,
    val attemptAt: Long,
)

internal fun encodeStartupRecoveryMarker(marker: StartupRecoveryMarker): ByteArray {
    val sanitizedBuildKey = marker.buildKey.replace('\n', '_').replace('\r', '_')
    val pendingFlag = if (marker.pending) 1 else 0
    val recoveryFlag = if (marker.recovery) 1 else 0
    return "$MARKER_FORMAT_VERSION|${marker.attempts}|$pendingFlag|$recoveryFlag|${marker.attemptAt}|$sanitizedBuildKey\n"
        .toByteArray(Charsets.UTF_8)
}

internal fun decodeStartupRecoveryMarker(raw: String?): StartupRecoveryMarker? {
    val line = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val parts = line.split('|', limit = 6)
    if (parts.size != 6 || parts[0] != MARKER_FORMAT_VERSION) return null
    val attempts = parts[1].toIntOrNull() ?: return null
    val pending = when (parts[2]) {
        "1" -> true
        "0" -> false
        else -> return null
    }
    val recovery = when (parts[3]) {
        "1" -> true
        "0" -> false
        else -> return null
    }
    val attemptAt = parts[4].toLongOrNull() ?: return null
    val buildKey = parts[5]
    return StartupRecoveryMarker(
        buildKey = buildKey,
        attempts = attempts,
        pending = pending,
        recovery = recovery,
        attemptAt = attemptAt,
    )
}

/** An interrupted foreground startup is evidence of failure, not proof of a Java crash. */
internal fun resolveStartupRecovery(
    previousAttempts: Int,
    previousAttemptPending: Boolean,
    recoveryLatched: Boolean,
    sameBuild: Boolean,
    previousAttemptAt: Long,
    now: Long,
): StartupRecoveryDecision {
    if (!sameBuild) return StartupRecoveryDecision(0, false)
    if (recoveryLatched) return StartupRecoveryDecision(STARTUP_RECOVERY_THRESHOLD, true)
    val recent = now >= previousAttemptAt && now - previousAttemptAt <= STARTUP_RECOVERY_WINDOW_MS
    val failures = if (previousAttemptPending && recent) {
        previousAttempts.coerceIn(0, STARTUP_RECOVERY_THRESHOLD)
    } else 0
    return StartupRecoveryDecision(failures, failures >= STARTUP_RECOVERY_THRESHOLD)
}
