package com.android.purebilibili.core.cache

import java.net.URI

internal fun resolvePlayUrlCacheExpiresAt(
    timestampMs: Long,
    maxAgeMs: Long,
    urls: List<String>,
    safetyMarginMs: Long = 30_000L
): Long {
    val deadlineMs = resolvePlayUrlDeadlineMs(urls)
    val maxExpiresAtMs = timestampMs + maxAgeMs
    return if (deadlineMs == null) maxExpiresAtMs
    else minOf(maxExpiresAtMs, deadlineMs - safetyMarginMs)
}

/** 签名地址的 deadline 已过：此时的 403 是地址过期，应直接重取 playurl 而不是换线。 */
internal fun isPlayUrlDeadlineExpired(
    urls: List<String>,
    nowMs: Long = System.currentTimeMillis(),
): Boolean {
    val deadlineMs = resolvePlayUrlDeadlineMs(urls) ?: return false
    return nowMs >= deadlineMs
}

private fun resolvePlayUrlDeadlineMs(urls: List<String>): Long? = urls.mapNotNull { url ->
    runCatching {
        URI(url).rawQuery?.split('&')?.firstNotNullOfOrNull { parameter ->
            if (parameter.substringBefore('=') != "deadline") return@firstNotNullOfOrNull null
            parameter.substringAfter('=', "").toLongOrNull()
                ?.takeIf { it in 1L..(Long.MAX_VALUE / 1000L) }
                ?.times(1000L)
        }
    }.getOrNull()
}.minOrNull()
