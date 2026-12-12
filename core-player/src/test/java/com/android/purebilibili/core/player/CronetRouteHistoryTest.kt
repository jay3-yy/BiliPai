package com.android.purebilibili.core.player

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CronetRouteHistoryTest {
    private val route = CronetRoute(7, "A", "cdn.example")

    @Test
    fun repeatedRecoveryIsScopedAndLateReportsDoNotExtendCooldown() {
        var now = 0L
        val history = CronetRouteHistory { now }
        history.recoveredByOkHttp(route)
        assertFalse(history.isCooling(route))
        now = 1_000
        history.recoveredByOkHttp(route)
        assertTrue(history.isCooling(route))
        assertFalse(history.isCooling(route.copy(networkGeneration = 8)))
        assertFalse(history.isCooling(route.copy(accountScope = "B")))
        assertFalse(history.isCooling(route.copy(host = "other.example")))
        now = 60_999
        history.recoveredByOkHttp(route)
        assertTrue(history.isCooling(route))
        now++
        assertFalse(history.isCooling(route))
    }

    @Test
    fun interveningSuccessOrLongGapBreaksTheFailureStreak() {
        var now = 0L
        val history = CronetRouteHistory { now }
        history.recoveredByOkHttp(route)
        history.cronetOpened(route)
        history.recoveredByOkHttp(route)
        assertFalse(history.isCooling(route))
        now += 60_000
        history.recoveredByOkHttp(route)
        assertFalse(history.isCooling(route))
    }
}
