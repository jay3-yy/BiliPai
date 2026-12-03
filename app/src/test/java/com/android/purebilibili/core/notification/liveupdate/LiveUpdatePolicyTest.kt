package com.android.purebilibili.core.notification.liveupdate

import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveUpdatePolicyTest {

    @Test
    fun downloadShortTextRespectsStatusAndSevenCharBudget() {
        assertEquals("准备中", formatLiveUpdateDownloadShortText(0, paused = false))
        assertEquals("48%", formatLiveUpdateDownloadShortText(48, paused = false))
        assertEquals("100%", formatLiveUpdateDownloadShortText(140, paused = false))
        assertEquals("已暂停", formatLiveUpdateDownloadShortText(48, paused = true))
        assertTrue(formatLiveUpdateDownloadShortText(100, paused = false).length <= 7)
    }

    @Test
    fun downloadContentTextIncludesQueueRemainderOnlyWhenMultipleTasksExist() {
        assertEquals("下载中 62%", formatLiveUpdateDownloadContentText(62, remainingCount = 1, paused = false))
        assertEquals("下载中 62% · 队列剩余 4 项", formatLiveUpdateDownloadContentText(62, remainingCount = 4, paused = false))
        assertEquals("已暂停 · 35% · 队列剩余 2 项", formatLiveUpdateDownloadContentText(35, remainingCount = 2, paused = true))
    }

    @Test
    fun sleepShortTextFormatsCountdownAndFadeState() {
        assertEquals("淡出中", formatLiveUpdateSleepShortText(remainingMinutes = 1, fadingOut = true))
        assertEquals("<1分", formatLiveUpdateSleepShortText(remainingMinutes = 1, fadingOut = false))
        assertEquals("25分", formatLiveUpdateSleepShortText(remainingMinutes = 25, fadingOut = false))
    }

    @Test
    fun liveUpdatePromotionRequiresApi36AndSystemPermission() {
        assertTrue(resolveLiveUpdateShouldPromote(Build.VERSION_CODES.BAKLAVA, canPostPromoted = true))
        assertFalse(resolveLiveUpdateShouldPromote(Build.VERSION_CODES.BAKLAVA, canPostPromoted = false))
        assertFalse(resolveLiveUpdateShouldPromote(Build.VERSION_CODES.VANILLA_ICE_CREAM, canPostPromoted = true))
    }

    @Test
    fun castShortAndContentTextReflectPlaybackProgressAndState() {
        val playing = LiveUpdateCastState(
            title = "测试视频",
            deviceLabel = "客厅电视",
            isPlaying = true,
            isBuffering = false,
            currentPositionMs = 60_000L,
            durationMs = 240_000L,
        )
        assertEquals(25, resolveLiveUpdateCastProgressPercent(playing.currentPositionMs, playing.durationMs))
        assertEquals("25%", formatLiveUpdateCastShortText(playing))
        assertEquals("正在投屏 · 客厅电视 · 01:00 / 04:00", formatLiveUpdateCastContentText(playing))

        val paused = playing.copy(isPlaying = false)
        assertEquals("已暂停", formatLiveUpdateCastShortText(paused))
        assertEquals("已暂停 · 客厅电视 · 01:00 / 04:00", formatLiveUpdateCastContentText(paused))

        val unknownDuration = playing.copy(durationMs = 0L)
        assertEquals("投屏中", formatLiveUpdateCastShortText(unknownDuration))
        assertEquals("正在投屏 · 客厅电视", formatLiveUpdateCastContentText(unknownDuration))

        val buffering = playing.copy(isBuffering = true)
        assertEquals("缓冲中", formatLiveUpdateCastShortText(buffering))
    }

    @Test
    fun castNotificationEmissionThrottlesProgressButFlushesStateTransitions() {
        val initial = LiveUpdateCastState(
            title = "A",
            deviceLabel = "TV",
            isPlaying = true,
            isBuffering = false,
            currentPositionMs = 10_000L,
            durationMs = 100_000L,
        )
        assertTrue(shouldEmitCastLiveUpdateNotification(null, initial, 0L, 1_000L))
        // 仅 500ms 内进度变 1% -> 节流跳过
        val progressedFast = initial.copy(currentPositionMs = 11_000L)
        assertFalse(shouldEmitCastLiveUpdateNotification(initial, progressedFast, 1_000L, 1_500L))
        // 超过 2 秒节流窗口且进度变化 -> 刷新
        assertTrue(shouldEmitCastLiveUpdateNotification(initial, progressedFast, 1_000L, 3_100L))
        // 播放/暂停切换立即刷新
        assertTrue(shouldEmitCastLiveUpdateNotification(initial, initial.copy(isPlaying = false), 1_000L, 1_200L))
        // 即使标题、设备和进度相同，切换会话也要立即更新按钮。
        val firstSession = initial.copy(sessionId = "session-a")
        val secondSession = firstSession.copy(sessionId = "session-b")
        assertTrue(shouldEmitCastLiveUpdateNotification(firstSession, secondSession, 1_000L, 1_200L))
    }

    @Test
    fun liveReserveExpiresAtTheScheduledStart() {
        val now = 1_000_000L
        assertEquals(10 * 60_000L, resolveLiveUpdateLiveReserveTimeoutMs(now + 10 * 60_000L, now))
        assertEquals(15_000L, resolveLiveUpdateLiveReserveTimeoutMs(now + 15_000L, now))
        assertNull(resolveLiveUpdateLiveReserveTimeoutMs(now, now))
        assertNull(resolveLiveUpdateLiveReserveTimeoutMs(now - 20 * 60_000L, now))
    }
}
