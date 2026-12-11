package com.android.purebilibili.data.repository

import okhttp3.HttpUrl
import okhttp3.Request
import okhttp3.Response
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit

internal class SponsorBlockServerCooldown(
    private val nowMs: () -> Long,
    private val now: () -> Instant = Instant::now,
) {
    private data class Node(val scheme: String, val host: String, val port: Int) {
        constructor(url: HttpUrl) : this(url.scheme, url.host, url.port)
    }

    private val deadlines = mutableMapOf<Node, Long>()

    suspend fun execute(request: Request, send: suspend () -> Response): Response {
        val requestedNode = Node(request.url)
        val limited = synchronized(deadlines) {
            val time = nowMs()
            deadlines.values.removeAll { it <= time }
            requestedNode in deadlines
        }
        if (limited) throw SponsorBlockRepository.SponsorBlockRequestException(429)

        return send().also { response ->
            if (response.code == 429) {
                val waitMs = sponsorBlockRetryAfterMillis(response.header("Retry-After"), now) ?: DEFAULT_WAIT_MS
                val node = Node(response.request.url)
                synchronized(deadlines) {
                    val time = nowMs()
                    val deadline = time + waitMs.coerceAtMost(Long.MAX_VALUE - time)
                    deadlines[node] = maxOf(deadlines[node] ?: time, deadline)
                    if (requestedNode != node) {
                        deadlines[requestedNode] = maxOf(deadlines[requestedNode] ?: time, deadline)
                    }
                }
            }
        }
    }

    private companion object {
        const val DEFAULT_WAIT_MS = 30_000L
    }
}

internal fun sponsorBlockRetryAfterMillis(header: String?, now: () -> Instant): Long? {
    val value = header?.trim() ?: return null
    value.toLongOrNull()?.takeIf { it >= 0L }?.let { return TimeUnit.SECONDS.toMillis(it) }
    return try {
        val deadline = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
        (deadline.toEpochMilli() - now().toEpochMilli()).coerceAtLeast(0L)
    } catch (_: DateTimeParseException) {
        null
    }
}
