package com.android.purebilibili.core.network

import java.net.InetAddress
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** 查询失败由解析器转换为空列表。只有拿到可用地址才缩短另一地址族的等待时间。 */
internal fun awaitDohAddresses(
    a: CompletableFuture<List<InetAddress>>,
    aaaa: CompletableFuture<List<InetAddress>>,
    deadlineNs: Long,
    graceMs: Long = 200L,
): List<InetAddress> {
    fun remainingNs() = (deadlineNs - System.nanoTime()).coerceAtLeast(0L)
    try {
        CompletableFuture.anyOf(a, aaaa).get(remainingNs(), TimeUnit.NANOSECONDS)
        val ipv4Ready = a.isDone
        val first = (if (ipv4Ready) a else aaaa).get()
        val other = if (ipv4Ready) aaaa else a
        val waitNs = if (first.isEmpty()) remainingNs()
            else minOf(remainingNs(), TimeUnit.MILLISECONDS.toNanos(graceMs))
        return (first + other.get(waitNs, TimeUnit.NANOSECONDS)).distinct()
    } catch (_: TimeoutException) {
        return (a.getNow(emptyList()) + aaaa.getNow(emptyList())).distinct()
    }
}
