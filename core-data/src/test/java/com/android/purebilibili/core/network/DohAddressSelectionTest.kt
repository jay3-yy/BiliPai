package com.android.purebilibili.core.network

import java.net.InetAddress
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class DohAddressSelectionTest {
    private val v4 = InetAddress.getByName("192.0.2.1")
    private val v6 = InetAddress.getByName("2001:db8::1")

    @Test
    fun eitherFamilyCanFinishWithoutWaitingForTheFullDeadline() {
        for (first in listOf(v4, v6)) {
            val ready = CompletableFuture.completedFuture(listOf(first))
            val missing = CompletableFuture<List<InetAddress>>()
            val result = CompletableFuture.supplyAsync {
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
                if (first == v6) awaitDohAddresses(missing, ready, deadline, graceMs = 0)
                else awaitDohAddresses(ready, missing, deadline, graceMs = 0)
            }
            assertEquals(listOf(first), result.get(1, TimeUnit.SECONDS))
        }
    }

    @Test
    fun completedAnswersSurviveDeadlineAndDuplicatesAreRemoved() {
        val a = CompletableFuture.completedFuture(listOf(v4, v4))
        val aaaa = CompletableFuture.completedFuture(listOf(v6))
        assertEquals(listOf(v4, v6), awaitDohAddresses(a, aaaa, System.nanoTime()))
        assertEquals(emptyList(), awaitDohAddresses(CompletableFuture(), CompletableFuture(), System.nanoTime()))
    }
}
