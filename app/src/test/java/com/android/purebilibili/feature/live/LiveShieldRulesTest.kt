package com.android.purebilibili.feature.live

import com.android.purebilibili.data.repository.LiveShieldInfo
import com.android.purebilibili.data.repository.LiveShieldKeyword
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveShieldRulesTest {
    @Test
    fun `enable writes both rules before reading once and retains successful writes on stale response`() = runBlocking {
        val calls = mutableListOf<String>()
        val update = saveLiveShieldRules(
            linkedMapOf(LiveShieldRule.RANK to 1, LiveShieldRule.VERIFY to 1),
            write = { rule, value ->
                calls += "${rule.localLabel}=$value"
                Result.success(Unit)
            },
            read = {
                calls += "read"
                Result.success(LiveShieldInfo(keywords = listOf(LiveShieldKeyword(keyword = "广告"))))
            },
        )

        assertEquals(listOf("rank=1", "verify=1", "read"), calls)
        assertNull(update.firstFailure)
        assertTrue(update.confirmed)
        assertEquals(
            LiveShieldInfo(rank = 1, verify = 1, keywords = listOf(LiveShieldKeyword(keyword = "广告"))),
            update.mergeWith(null),
        )
    }

    @Test
    fun `partial failure with failed read changes only the saved rule`() = runBlocking {
        val failure = IllegalStateException("write failed")
        val update = saveLiveShieldRules(
            linkedMapOf(LiveShieldRule.RANK to 0, LiveShieldRule.VERIFY to 0),
            write = { rule, _ ->
                if (rule == LiveShieldRule.RANK) Result.success(Unit) else Result.failure(failure)
            },
            read = { Result.failure(IllegalStateException("read failed")) },
        )

        assertEquals(failure, update.firstFailure)
        assertTrue(update.confirmed)
        assertEquals(LiveShieldInfo(level = 12, verify = 1), update.mergeWith(LiveShieldInfo(level = 12, rank = 1, verify = 1)))
    }

    @Test
    fun `local persistence treats successful writes as confirmed`() = runBlocking {
        val update = saveLiveShieldRules(
            mapOf(LiveShieldRule.RANK to 1),
            write = { _, _ -> Result.success(Unit) },
            read = { Result.success(LiveShieldInfo(rank = 0)) },
        )

        assertTrue(update.confirmed)
    }

    @Test
    fun `saving or disabling level requires no cloud readback`() = runBlocking {
        for (level in listOf(60, 0)) {
            val update = saveLiveShieldRules(
                mapOf(LiveShieldRule.LEVEL to level),
                write = { _, _ -> Result.success(Unit) },
                read = { error("local level triggered a cloud read") },
            )

            assertTrue(update.confirmed)
            assertEquals(level, update.mergeWith(LiveShieldInfo(level = 12)).level)
        }
    }

    @Test
    fun `turning global shield off keeps independent user level threshold`() = runBlocking {
        val calls = mutableListOf<String>()
        val update = saveLiveShieldRules(
            linkedMapOf(LiveShieldRule.RANK to 0, LiveShieldRule.VERIFY to 0),
            write = { rule, value ->
                calls += "${rule.localLabel}=$value"
                Result.success(Unit)
            },
            read = {
                calls += "read"
                Result.success(LiveShieldInfo(level = 12, rank = 0, verify = 0))
            },
        )

        assertEquals(listOf("rank=0", "verify=0", "read"), calls)
        assertEquals(12, update.mergeWith(LiveShieldInfo(level = 12, rank = 1, verify = 1)).level)
    }
    @Test
    fun `a failed batch does not read back or change any rules`() = runBlocking {
        val failure = IllegalStateException("write failed")
        val update = saveLiveShieldRules(
            mapOf(LiveShieldRule.RANK to 1, LiveShieldRule.VERIFY to 1),
            write = { _, _ -> Result.failure(failure) },
            read = { error("read called after all writes failed") },
        )

        assertTrue(update.saved.isEmpty())
        assertEquals(failure, update.firstFailure)
    }

    @Test
    fun `explicit local off overrides cloud rank and verify`() {
        val flags = LiveShieldLocalFlags(rank = false, verify = false)

        assertEquals(0, flags.resolveRank(cloudRank = 1))
        assertEquals(0, flags.resolveVerify(cloudVerify = 1))
    }

    @Test
    fun `unset local flags default on while unreadable flags keep cloud values`() {
        val unset = LiveShieldLocalFlags(rank = null, verify = null)
        assertEquals(1, unset.resolveRank(cloudRank = 0))
        assertEquals(1, unset.resolveVerify(cloudVerify = 0))
        assertEquals(3, (null as LiveShieldLocalFlags?).resolveRank(cloudRank = 3))
        assertEquals(2, (null as LiveShieldLocalFlags?).resolveVerify(cloudVerify = 2))
    }
}
