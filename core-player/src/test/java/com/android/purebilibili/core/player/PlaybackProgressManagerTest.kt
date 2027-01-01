package com.android.purebilibili.core.player

import com.android.purebilibili.core.store.AccountSessionIdentity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlaybackProgressManagerTest {
    @Test
    fun `three argument save round trips the position regardless of cid magnitude`() {
        for (mid in listOf(0L, 1001L, 2002L)) {
            val manager = PlaybackProgressManager(accountMidProvider = { mid })
            for (cid in listOf(1L, 4_999L, 5_000L, 88_888L, 9_876_543_210L)) {
                for (position in listOf(5_000L, 42_000L, 600_000L)) {
                    val case = "mid=$mid cid=$cid position=$position"
                    // 保留位置实参调用，防止重载再次将 cid 解释为播放毫秒数。
                    manager.savePosition("BV1parts", cid, position)
                    assertEquals(position, manager.getCachedPosition("BV1parts", cid), case)
                    assertEquals(position, manager.getCachedPosition("BV1parts"), case)
                    assertEquals(0L, manager.getCachedPosition("BV1parts", 2L), case)
                }
            }
        }
    }

    @Test
    fun `only an authoritative return near the start replaces an older resume point`() {
        val manager = PlaybackProgressManager(
            accountMidProvider = { 1001L },
            sessionProvider = { AccountSessionIdentity(1001L, 1L) },
        )
        val scope = manager.captureWriteScope()
        manager.savePosition("BV1parts", 2L, 60_000L)
        for ((position, expected) in listOf(0L to 0L, 4_999L to 0L, 5_000L to 5_000L, 42_000L to 42_000L)) {
            manager.savePosition("BV1parts", 1L, 90_000L)
            manager.savePosition("BV1parts", 1L, 4_999L)
            assertEquals(90_000L, manager.getCachedPosition("BV1parts", 1L))
            manager.savePosition("BV1parts", 1L, position, expectedScope = scope, clearIfNearStart = true)
            assertEquals(expected, manager.getCachedPosition("BV1parts", 1L))
            assertEquals(expected, manager.getCachedPosition("BV1parts"))
            assertEquals(60_000L, manager.getCachedPosition("BV1parts", 2L))
        }
    }

    @Test
    fun `completion clears only the account selected at the start of the save`() {
        for ((first, second) in listOf(1001L to 2002L, 0L to 1001L, 1001L to 0L)) {
            var active = first
            var switchOnRead = false
            val manager = PlaybackProgressManager(accountMidProvider = {
                active.also { if (switchOnRead) active = second }
            })
            manager.savePosition("BV1finish", 55L, 42_000L)
            active = second
            manager.savePosition("BV1finish", 55L, 65_000L)
            active = first
            switchOnRead = true
            manager.savePosition("BV1finish", 55L, 119_000L, 120_000L)
            switchOnRead = false
            assertEquals(65_000L, manager.getCachedPosition("BV1finish", 55L))
            assertEquals(65_000L, manager.getCachedPosition("BV1finish"))
            active = first
            assertEquals(0L, manager.getCachedPosition("BV1finish", 55L))
            assertEquals(0L, manager.getCachedPosition("BV1finish"))
        }
    }

    @Test
    fun `late returns cannot overwrite or clear a different history account or a new login`() {
        var historyMid = 2002L
        var session = AccountSessionIdentity(1001L, 1L)
        val manager = PlaybackProgressManager(accountMidProvider = { historyMid }, sessionProvider = { session })
        val pending = manager.captureWriteScope()
        manager.savePosition("BV1late", 55L, 42_000L, expectedScope = pending)
        for (position in listOf(0L, 30_000L, 119_000L)) {
            historyMid = 3003L
            session = pending.session
            manager.savePosition("BV1late", 55L, 65_000L)
            manager.savePosition("BV1late", 55L, position, 120_000L, pending, clearIfNearStart = true)
            assertEquals(65_000L, manager.getCachedPosition("BV1late", 55L))
            assertEquals(65_000L, manager.getCachedPosition("BV1late"))

            historyMid = 2002L
            session = pending.session.copy(generation = 3L)
            manager.savePosition("BV1late", 55L, position, 120_000L, pending, clearIfNearStart = true)
            assertEquals(42_000L, manager.getCachedPosition("BV1late", 55L))
            assertEquals(42_000L, manager.getCachedPosition("BV1late"))
        }
    }

    @Test
    fun `overflow drops the oldest writes even when read recently and preserves refreshed parts`() {
        val manager = PlaybackProgressManager(accountMidProvider = { 1001L })
        repeat(2048) { manager.savePosition("BV$it", 55L, 10_000L) }
        manager.savePosition("BV0", 55L, 80_000L)
        assertEquals(10_000L, manager.getCachedPosition("BV1", 55L))
        manager.savePosition("BVnew", 99L, 42_000L)
        assertEquals(4096, manager.getCacheSize())
        assertEquals(0L, manager.getCachedPosition("BV1", 55L))
        assertEquals(0L, manager.getCachedPosition("BV1"))
        assertEquals(80_000L, manager.getCachedPosition("BV0", 55L))
        assertEquals(80_000L, manager.getCachedPosition("BV0"))
        assertEquals(42_000L, manager.getCachedPosition("BVnew", 99L))
        assertEquals(42_000L, manager.getCachedPosition("BVnew"))
    }

    @Test
    fun `progress entries are isolated across accounts and restored when switching back`() {
        var activeMid = 1001L
        val manager = PlaybackProgressManager(accountMidProvider = { activeMid })

        manager.savePosition(bvid = "BV17x411w7KC", cid = 55L, positionMs = 42_000L, durationMs = 300_000L)
        assertEquals(42_000L, manager.getCachedPosition("BV17x411w7KC", 55L))
        assertEquals(42_000L, manager.getCachedPosition("BV17x411w7KC"))

        activeMid = 2002L
        assertEquals(0L, manager.getCachedPosition("BV17x411w7KC", 55L))
        assertEquals(0L, manager.getCachedPosition("BV17x411w7KC"))
        assertFalse(manager.hasPosition("BV17x411w7KC", 55L))

        manager.savePosition(bvid = "BV17x411w7KC", cid = 55L, positionMs = 95_000L, durationMs = 300_000L)
        assertEquals(95_000L, manager.getCachedPosition("BV17x411w7KC", 55L))

        activeMid = 0L
        assertEquals(0L, manager.getCachedPosition("BV17x411w7KC", 55L))

        activeMid = 1001L
        assertEquals(42_000L, manager.getCachedPosition("BV17x411w7KC", 55L))
        assertTrue(manager.hasPosition("BV17x411w7KC", 55L))
    }

    @Test
    fun `legacy unprefixed entries only fall back for guest and never leak into logged-in accounts`() {
        var activeMid = 0L
        val manager = PlaybackProgressManager(accountMidProvider = { activeMid })
        manager.seedLegacyEntryForTest("BV1legacy#88", 30_000L)
        manager.seedLegacyEntryForTest("BV1legacy", 30_000L)

        assertEquals(30_000L, manager.getCachedPosition("BV1legacy", 88L))

        activeMid = 1001L
        assertEquals(0L, manager.getCachedPosition("BV1legacy", 88L))
        assertEquals(0L, manager.getCachedPosition("BV1legacy"))
        manager.savePosition("BV1legacy", 88L, 60_000L)

        activeMid = 0L
        assertEquals(30_000L, manager.getCachedPosition("BV1legacy", 88L))
        manager.clearPosition("BV1legacy", 88L)
        assertEquals(0L, manager.getCachedPosition("BV1legacy", 88L))
        assertEquals(0L, manager.getCachedPosition("BV1legacy"))
        activeMid = 1001L
        assertEquals(60_000L, manager.getCachedPosition("BV1legacy", 88L))
    }

    @Test
    fun `saving guest progress replaces legacy entries without consuming extra capacity`() {
        val manager = PlaybackProgressManager(accountMidProvider = { 0L })
        manager.seedLegacyEntryForTest("BV1legacy#88", 30_000L)
        manager.seedLegacyEntryForTest("BV1legacy", 30_000L)
        manager.savePosition("BV1legacy", 88L, 45_000L)
        assertEquals(45_000L, manager.getCachedPosition("BV1legacy", 88L))
        assertEquals(45_000L, manager.getCachedPosition("BV1legacy"))
        assertEquals(2, manager.getCacheSize())
    }

    @Test
    fun `bangumi remembers last episode and progress with account isolation and bvid-less fallback`() {
        var activeMid = 1001L
        val manager = PlaybackProgressManager(accountMidProvider = { activeMid })

        // 有 bvid 的番剧集：记住 season -> epId 及标准 bvid#cid 进度
        manager.saveBangumiEpisodePosition(
            seasonId = 5001L,
            epId = 8003L,
            bvid = "BV1bangumi",
            cid = 9003L,
            positionMs = 123_000L,
            durationMs = 1_440_000L,
        )
        assertEquals(8003L, manager.getBangumiLastEpisode(5001L))
        assertEquals(123_000L, manager.getBangumiEpisodePosition(epId = 8003L, bvid = "BV1bangumi", cid = 9003L))
        assertEquals(123_000L, manager.getCachedPosition("BV1bangumi", 9003L))

        // 无 bvid 的 PGC 番剧集：通过 epId 合成键正常记忆集数与进度
        manager.saveBangumiEpisodePosition(
            seasonId = 5002L,
            epId = 8104L,
            bvid = "",
            cid = 9104L,
            positionMs = 77_000L,
            durationMs = 1_440_000L,
        )
        assertEquals(8104L, manager.getBangumiLastEpisode(5002L))
        assertEquals(77_000L, manager.getBangumiEpisodePosition(epId = 8104L, bvid = "", cid = 9104L))

        // 切号隔离，不串号
        activeMid = 2002L
        assertEquals(0L, manager.getBangumiLastEpisode(5001L))
        assertEquals(0L, manager.getBangumiEpisodePosition(epId = 8003L, bvid = "BV1bangumi", cid = 9003L))
        assertEquals(0L, manager.getBangumiLastEpisode(5002L))

        // 切回原账号完整恢复
        activeMid = 1001L
        assertEquals(8003L, manager.getBangumiLastEpisode(5001L))
        assertEquals(77_000L, manager.getBangumiEpisodePosition(epId = 8104L, bvid = "", cid = 9104L))
    }
}
