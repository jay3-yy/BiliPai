package com.android.purebilibili.core.notification.liveupdate

import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveUpdatePolicyTest {

    @Test
    fun downloadShortTextRespectsStatusMergingCompletionAndSevenCharBudget() {
        assertEquals("准备中", formatLiveUpdateDownloadShortText(0, paused = false))
        assertEquals("48%", formatLiveUpdateDownloadShortText(48, paused = false))
        assertEquals("100%", formatLiveUpdateDownloadShortText(140, paused = false))
        assertEquals("已暂停", formatLiveUpdateDownloadShortText(48, paused = true))
        assertEquals("合并中", formatLiveUpdateDownloadShortText(92, paused = false, merging = true))
        assertEquals("已完成", formatLiveUpdateDownloadShortText(100, paused = false, completed = true))
        assertTrue(formatLiveUpdateDownloadShortText(100, paused = false).length <= 7)
        assertTrue(formatLiveUpdateDownloadShortText(92, paused = false, merging = true).length <= 7)
    }

    @Test
    fun downloadContentTextFormatsSpeedMergingAndQueueRemainder() {
        assertEquals("下载中 62%", formatLiveUpdateDownloadContentText(62, remainingCount = 1, paused = false))
        assertEquals(
            "下载中 62% · 2.50 MB/s · 队列剩余 4 项",
            formatLiveUpdateDownloadContentText(
                progressPercent = 62,
                remainingCount = 4,
                paused = false,
                speedBytesPerSec = 2_621_440L,
            ),
        )
        assertEquals(
            "已暂停 · 35% · 队列剩余 2 项",
            formatLiveUpdateDownloadContentText(35, remainingCount = 2, paused = true),
        )
        assertEquals(
            "正在合并音视频 · 90%",
            formatLiveUpdateDownloadContentText(90, remainingCount = 1, paused = false, merging = true),
        )
        assertEquals(
            "离线缓存已完成，点击立即观看",
            formatLiveUpdateDownloadContentText(100, remainingCount = 0, paused = false, completed = true),
        )
    }

    @Test
    fun transferSpeedFormattingCoversBoundaryValues() {
        assertNull(formatLiveUpdateTransferSpeed(0L))
        assertNull(formatLiveUpdateTransferSpeed(512L))
        assertEquals("512 KB/s", formatLiveUpdateTransferSpeed(512 * 1_024L))
        assertEquals("1.50 MB/s", formatLiveUpdateTransferSpeed((1.5 * 1024 * 1024).toLong()))
        assertEquals("12.5 MB/s", formatLiveUpdateTransferSpeed((12.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun downloadSegmentsSumTo100AndMarkMergePoint() {
        val active = LiveUpdateDownloadState(title = "A", progressPercent = 50, merging = false)
        val (segments, points) = resolveDownloadProgressSegments(active)
        assertEquals(100, segments.sumOf { it.length })
        assertTrue(segments.all { it.length > 0 })
        assertEquals(listOf(85), points.map { it.position })

        val done = active.copy(progressPercent = 100, completed = true)
        val (doneSegments, donePoints) = resolveDownloadProgressSegments(done)
        assertEquals(100, doneSegments.sumOf { it.length })
        assertEquals(LiveUpdateColors.SUCCESS_GREEN, doneSegments.single().colorArgb)
        assertTrue(donePoints.isEmpty())
    }

    @Test
    fun clipExportStageShortTextAndSegmentsCoverThreePhasesAndCompletion() {
        assertEquals(LiveUpdateClipStage.PREPARING, resolveClipExportStage(0))
        assertEquals(LiveUpdateClipStage.TRANSCODING, resolveClipExportStage(45))
        assertEquals(LiveUpdateClipStage.SAVING, resolveClipExportStage(96))
        assertEquals(LiveUpdateClipStage.COMPLETED, resolveClipExportStage(100, completed = true))

        val transcoding = LiveUpdateClipExportState(
            title = "高能片段",
            progressPercent = 64,
            stage = LiveUpdateClipStage.TRANSCODING,
            isAudioOnly = false,
        )
        assertEquals("64%", formatLiveUpdateClipShortText(transcoding))
        assertEquals("正在导出视频片段 · 64%", formatLiveUpdateClipContentText(transcoding))
        val (segments, points) = resolveClipProgressSegments(transcoding)
        assertEquals(100, segments.sumOf { it.length })
        assertTrue(segments.all { it.length > 0 })
        assertEquals(listOf(12, 92), points.map { it.position })

        val audioDone = LiveUpdateClipExportState(
            title = "纯音切片",
            progressPercent = 100,
            stage = LiveUpdateClipStage.COMPLETED,
            isAudioOnly = true,
        )
        assertEquals("已保存", formatLiveUpdateClipShortText(audioDone))
        assertTrue(formatLiveUpdateClipContentText(audioDone).contains("音频片段"))
    }

    @Test
    fun sleepShortTextProgressAndTickDelayCoverCountdownFadeAndAfterCurrent() {
        assertEquals("淡出中", formatLiveUpdateSleepShortText(remainingMinutes = 1, fadingOut = true))
        assertEquals("<1分", formatLiveUpdateSleepShortText(remainingMinutes = 1, fadingOut = false))
        assertEquals("25分", formatLiveUpdateSleepShortText(remainingMinutes = 25, fadingOut = false))
        assertEquals(
            "本集停",
            formatLiveUpdateSleepShortText(
                remainingMinutes = 0,
                fadingOut = false,
                mode = LiveUpdateSleepMode.AFTER_CURRENT,
            ),
        )

        val countdownState = LiveUpdateSleepTimerState(
            title = "播客",
            deadlineEpochMs = 0L,
            remainingMinutes = 15,
            totalMinutes = 30,
            remainingMs = 15 * 60_000L,
        )
        assertEquals(50, resolveSleepTimerProgressPercent(countdownState))
        val (sleepSegments, sleepPoints) = resolveSleepTimerProgressSegments(countdownState)
        assertEquals(100, sleepSegments.sumOf { it.length })
        assertEquals(listOf(90), sleepPoints.map { it.position })

        val afterCurrentState = LiveUpdateSleepTimerState(
            title = "播客",
            deadlineEpochMs = 0L,
            remainingMinutes = 0,
            mode = LiveUpdateSleepMode.AFTER_CURRENT,
            mediaProgressPercent = 72,
        )
        assertEquals(72, resolveSleepTimerProgressPercent(afterCurrentState))

        assertEquals(15_000L, resolveSleepTimerNextTickDelayMs(135_000L))
        assertEquals(60_000L, resolveSleepTimerNextTickDelayMs(120_000L))
        assertNull(resolveSleepTimerNextTickDelayMs(800L))
    }

    @Test
    fun liveUpdatePromotionRequiresApi36PermissionAndPreferenceEnabled() {
        assertTrue(resolveLiveUpdateShouldPromote(Build.VERSION_CODES.BAKLAVA, canPostPromoted = true, preferenceEnabled = true))
        assertFalse(resolveLiveUpdateShouldPromote(Build.VERSION_CODES.BAKLAVA, canPostPromoted = true, preferenceEnabled = false))
        assertFalse(resolveLiveUpdateShouldPromote(Build.VERSION_CODES.BAKLAVA, canPostPromoted = false, preferenceEnabled = true))
        assertFalse(resolveLiveUpdateShouldPromote(Build.VERSION_CODES.VANILLA_ICE_CREAM, canPostPromoted = true, preferenceEnabled = true))
    }

    @Test
    fun liveUpdateSettingsMasterSwitchGatesSubFeaturesWithoutMutatingSubFlags() {
        val disabledMaster = LiveUpdateSettings(enabled = false, castEnabled = true, sleepTimerEnabled = true)
        assertFalse(disabledMaster.isFeatureEnabled(LiveUpdateFeature.CAST))
        assertFalse(disabledMaster.isFeatureEnabled(LiveUpdateFeature.SLEEP_TIMER))
        assertTrue(disabledMaster.castEnabled)

        val partial = LiveUpdateSettings(enabled = true, castEnabled = false, sleepTimerEnabled = true)
        assertFalse(partial.isFeatureEnabled(LiveUpdateFeature.CAST))
        assertTrue(partial.isFeatureEnabled(LiveUpdateFeature.SLEEP_TIMER))
    }

    @Test
    fun castShortContentSegmentsAndSeekClampingWorkCorrectly() {
        val playing = LiveUpdateCastState(
            title = "测试视频",
            deviceLabel = "客厅电视",
            isPlaying = true,
            isBuffering = false,
            currentPositionMs = 60_000L,
            durationMs = 240_000L,
            bufferedPositionMs = 120_000L,
            canSeek = true,
        )
        assertEquals(25, resolveLiveUpdateCastProgressPercent(playing.currentPositionMs, playing.durationMs))
        assertEquals("25%", formatLiveUpdateCastShortText(playing))
        assertEquals("正在投屏 · 客厅电视 · 01:00 / 04:00", formatLiveUpdateCastContentText(playing))

        val segments = resolveCastProgressSegments(playing)
        assertEquals(100, segments.sumOf { it.length })
        assertEquals(listOf(25, 25, 50), segments.map { it.length })
        assertEquals(
            listOf(LiveUpdateColors.BILI_PINK, LiveUpdateColors.BUFFER_BLUE, LiveUpdateColors.TRACK_MUTED),
            segments.map { it.colorArgb },
        )

        assertEquals(75_000L, resolveCastSeekTargetMs(60_000L, 240_000L, 15_000L))
        assertEquals(240_000L, resolveCastSeekTargetMs(235_000L, 240_000L, 15_000L))
        assertEquals(0L, resolveCastSeekTargetMs(5_000L, 240_000L, -15_000L))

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
            canSeek = true,
        )
        assertTrue(shouldEmitCastLiveUpdateNotification(null, initial, 0L, 1_000L))
        val progressedFast = initial.copy(currentPositionMs = 11_000L)
        assertFalse(shouldEmitCastLiveUpdateNotification(initial, progressedFast, 1_000L, 1_500L))
        assertTrue(shouldEmitCastLiveUpdateNotification(initial, progressedFast, 1_000L, 3_100L))
        assertTrue(shouldEmitCastLiveUpdateNotification(initial, initial.copy(isPlaying = false), 1_000L, 1_200L))
        assertTrue(shouldEmitCastLiveUpdateNotification(initial, initial.copy(canSeek = false), 1_000L, 1_200L))
        val firstSession = initial.copy(sessionId = "session-a")
        val secondSession = firstSession.copy(sessionId = "session-b")
        assertTrue(shouldEmitCastLiveUpdateNotification(firstSession, secondSession, 1_000L, 1_200L))
    }

    @Test
    fun liveReserveTimeoutAndShortTextFormatAccurately() {
        val now = 1_000_000L
        assertEquals(10 * 60_000L, resolveLiveUpdateLiveReserveTimeoutMs(now + 10 * 60_000L, now))
        assertEquals(15_000L, resolveLiveUpdateLiveReserveTimeoutMs(now + 15_000L, now))
        assertNull(resolveLiveUpdateLiveReserveTimeoutMs(now, now))
        assertNull(resolveLiveUpdateLiveReserveTimeoutMs(now - 20 * 60_000L, now))

        assertEquals("<1分", formatLiveUpdateReserveShortText(45_000L))
        assertEquals("10分后", formatLiveUpdateReserveShortText(10 * 60_000L))
        assertTrue(formatLiveUpdateReserveShortText(120 * 60_000L).length <= 7)
    }

    @Test
    fun previewSegmentsAndShortTextAreBounded() {
        val (segments, points) = resolvePreviewProgressSegments()
        assertEquals(100, segments.sumOf { it.length })
        assertTrue(segments.all { it.length > 0 })
        assertEquals(listOf(25, 80), points.map { it.position })
        assertEquals("12秒", formatLiveUpdatePreviewShortText(LiveUpdatePreviewState(20, 12, 15)))
        assertEquals("已完成", formatLiveUpdatePreviewShortText(LiveUpdatePreviewState(100, 0, 15)))
    }
}
