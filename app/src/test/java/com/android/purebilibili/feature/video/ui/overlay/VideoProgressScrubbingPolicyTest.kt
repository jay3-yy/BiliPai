package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.VideoshotData
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.progress.PbpRidgeDensity
import com.android.purebilibili.feature.video.progress.PbpRidgeSample
import com.android.purebilibili.feature.video.ui.components.FullscreenDrawerTab
import com.android.purebilibili.feature.video.ui.components.resolveEndScreenCountdownSeconds
import com.android.purebilibili.feature.video.ui.components.resolveEndScreenNextVideo
import com.android.purebilibili.feature.video.ui.components.resolveFullscreenDrawerInitialTab
import com.android.purebilibili.feature.video.ui.components.shouldShowEndScreenNextCard
import com.android.purebilibili.feature.video.ui.section.formatPinchZoomRestoreLabel
import com.android.purebilibili.feature.video.ui.section.resolveAdjacentChapterTarget
import com.android.purebilibili.feature.video.ui.section.resolveFillZoomScale
import com.android.purebilibili.core.store.LongPressSpeedSlideMode
import com.android.purebilibili.feature.video.ui.section.formatLongPressSpeedLabel
import com.android.purebilibili.feature.video.ui.section.isLongPressSpeedAnchorTick
import com.android.purebilibili.feature.video.ui.section.resolveLongPressContinuousSlideSpeed
import com.android.purebilibili.feature.video.ui.section.LONG_PRESS_CONTINUOUS_SPEED_DEADZONE_DP
import com.android.purebilibili.feature.video.ui.section.LONG_PRESS_CONTINUOUS_SPEED_STEP_DP
import com.android.purebilibili.feature.video.ui.section.resolveLongPressSlideSpeed
import com.android.purebilibili.feature.video.ui.section.resolvePinchZoomReleaseScale
import com.android.purebilibili.feature.video.ui.section.shouldTriggerPortraitSwipeDownMinimize
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VideoProgressScrubbingPolicyTest {
    @Test
    fun continuousSpeedCoversRangeWithinShortSwipeAtDifferentDensities() {
        for (density in listOf(1f, 2.75f, 4f)) {
            fun speed(dragDp: Float) = resolveLongPressContinuousSlideSpeed(
                2f, dragDp * density, LONG_PRESS_CONTINUOUS_SPEED_DEADZONE_DP * density,
                LONG_PRESS_CONTINUOUS_SPEED_STEP_DP * density,
            )
            assertEquals(2f, speed(16f))
            assertEquals(2.1f, speed(25f))
            assertEquals(0.5f, speed(-110f))
            assertEquals(5f, speed(200f))
        }
    }


    @Test
    fun `fine scrubbing enters and exits with hysteresis and respects toggle`() {
        assertFalse(
            resolveFineScrubbingActive(
                currentlyActive = false,
                enabled = false,
                upwardDragPx = 200f,
                enterThresholdPx = 100f,
                exitThresholdPx = 30f,
            )
        )
        assertTrue(
            resolveFineScrubbingActive(
                currentlyActive = false,
                enabled = true,
                upwardDragPx = 100f,
                enterThresholdPx = 100f,
                exitThresholdPx = 30f,
            )
        )
        // 已进入精准模式后在滞回带内保持激活，直到下拉低于退出阈值。
        assertTrue(
            resolveFineScrubbingActive(
                currentlyActive = true,
                enabled = true,
                upwardDragPx = 50f,
                enterThresholdPx = 100f,
                exitThresholdPx = 30f,
            )
        )
        assertFalse(
            resolveFineScrubbingActive(
                currentlyActive = true,
                enabled = true,
                upwardDragPx = 25f,
                enterThresholdPx = 100f,
                exitThresholdPx = 30f,
            )
        )
    }

    @Test
    fun `fine scrubbing scales horizontal sensitivity to 4x precision`() {
        // 400s 视频全宽在精准模式下对应 100s，滑动 10% 宽度仅移动 10s。
        val pos = resolveFineScrubPositionMs(
            anchorPositionMs = 120_000L,
            anchorTouchX = 500f,
            currentTouchX = 600f,
            containerWidthPx = 1000f,
            durationMs = 400_000L,
        )
        assertEquals(130_000L, pos)
    }

    @Test
    fun `scrubbing snaps to chapter and peak highlights and cancels at origin`() {
        val durationMs = 300_000L
        val snapPoints = extractProgressSnapPoints(
            durationMs = durationMs,
            viewPoints = listOf(ViewPoint(content = "开箱评测", from = 60, to = 120)),
            pbpRidgeSamples = listOf(
                PbpRidgeSample(0.45f, 0.3f, PbpRidgeDensity.NORMAL),
                PbpRidgeSample(0.50f, 0.9f, PbpRidgeDensity.HOT),
                PbpRidgeSample(0.55f, 0.4f, PbpRidgeDensity.NORMAL),
            ),
        )

        val chapterHit = resolveProgressScrubTarget(
            rawTargetPositionMs = 61_500L,
            originPositionMs = 10_000L,
            durationMs = durationMs,
            hasLeftOrigin = true,
            fineScrubbingActive = false,
            snapAndOriginCancelEnabled = true,
            snapPoints = snapPoints,
        )
        assertEquals(60_000L, chapterHit.positionMs)
        assertEquals(ProgressScrubSnapKind.CHAPTER, chapterHit.snapKind)
        assertEquals("开箱评测", chapterHit.snapLabel)

        val peakHit = resolveProgressScrubTarget(
            rawTargetPositionMs = 151_000L,
            originPositionMs = 10_000L,
            durationMs = durationMs,
            hasLeftOrigin = true,
            fineScrubbingActive = false,
            snapAndOriginCancelEnabled = true,
            snapPoints = snapPoints,
        )
        assertEquals(150_000L, peakHit.positionMs)
        assertEquals(ProgressScrubSnapKind.PEAK_HIGHLIGHT, peakHit.snapKind)

        val originCancel = resolveProgressScrubTarget(
            rawTargetPositionMs = 12_000L,
            originPositionMs = 10_000L,
            durationMs = durationMs,
            hasLeftOrigin = true,
            fineScrubbingActive = false,
            snapAndOriginCancelEnabled = true,
            snapPoints = snapPoints,
        )
        assertTrue(originCancel.cancelledAtOrigin)
        assertEquals(10_000L, originCancel.positionMs)

        // 关闭开关后保持原始线性位置
        val linear = resolveProgressScrubTarget(
            rawTargetPositionMs = 61_500L,
            originPositionMs = 10_000L,
            durationMs = durationMs,
            hasLeftOrigin = true,
            fineScrubbingActive = false,
            snapAndOriginCancelEnabled = false,
            snapPoints = snapPoints,
        )
        assertEquals(61_500L, linear.positionMs)
        assertEquals(ProgressScrubSnapKind.NONE, linear.snapKind)
    }

    @Test
    fun `double tap jump ahead prefers upcoming peak then chapter`() {
        val durationMs = 300_000L
        val peaks = listOf(
            PbpRidgeSample(0.18f, 0.3f, PbpRidgeDensity.NORMAL),
            PbpRidgeSample(0.20f, 0.88f, PbpRidgeDensity.HOT),
            PbpRidgeSample(0.22f, 0.4f, PbpRidgeDensity.NORMAL),
        )
        val chapters = listOf(ViewPoint(content = "总结对比", from = 90, to = 150))

        val peakCandidate = resolveDoubleTapJumpAheadCandidate(
            currentPositionMs = 30_000L,
            durationMs = durationMs,
            viewPoints = chapters,
            pbpRidgeSamples = peaks,
        )
        assertNotNull(peakCandidate)
        assertFalse(peakCandidate.isChapter)
        assertEquals(60_000L, peakCandidate.targetPositionMs)

        val chapterCandidate = resolveDoubleTapJumpAheadCandidate(
            currentPositionMs = 65_000L,
            durationMs = durationMs,
            viewPoints = chapters,
            pbpRidgeSamples = peaks,
        )
        assertNotNull(chapterCandidate)
        assertTrue(chapterCandidate.isChapter)
        assertEquals(90_000L, chapterCandidate.targetPositionMs)

        val noneCandidate = resolveDoubleTapJumpAheadCandidate(
            currentPositionMs = 200_000L,
            durationMs = durationMs,
            viewPoints = chapters,
            pbpRidgeSamples = peaks,
        )
        assertNull(noneCandidate)
    }

    @Test
    fun `long press slide speed steps through presets and clamps bounds`() {
        assertEquals(2.0f, resolveLongPressSlideSpeed(2.0f, accumulatedDragXPx = 20f, stepPx = 100f))
        assertEquals(2.5f, resolveLongPressSlideSpeed(2.0f, accumulatedDragXPx = 120f, stepPx = 100f))
        assertEquals(5.0f, resolveLongPressSlideSpeed(2.0f, accumulatedDragXPx = 900f, stepPx = 100f))
        assertEquals(1.5f, resolveLongPressSlideSpeed(2.0f, accumulatedDragXPx = -120f, stepPx = 100f))
        assertEquals(0.5f, resolveLongPressSlideSpeed(2.0f, accumulatedDragXPx = -900f, stepPx = 100f))
    }

    @Test
    fun `continuous long press slide speed honors deadzone 0_1x steps and 0_5x to 5_0x bounds`() {
        // 起手死区内保持原速，防止下滑锁速时误蹭偏倍速
        assertEquals(
            2.0f,
            resolveLongPressContinuousSlideSpeed(
                initialSpeed = 2.0f,
                accumulatedDragXPx = 18f,
                deadzonePx = 20f,
                stepPx = 15f,
            ),
        )
        // 向右跨过死区 3 步 -> 2.3x
        assertEquals(
            2.3f,
            resolveLongPressContinuousSlideSpeed(
                initialSpeed = 2.0f,
                accumulatedDragXPx = 20f + 45f,
                deadzonePx = 20f,
                stepPx = 15f,
            ),
        )
        // 向左跨过死区 12 步 -> 0.8x（支持 < 1.0x 临时慢放）
        assertEquals(
            0.8f,
            resolveLongPressContinuousSlideSpeed(
                initialSpeed = 2.0f,
                accumulatedDragXPx = -(20f + 180f),
                deadzonePx = 20f,
                stepPx = 15f,
            ),
        )
        // 上下限钳制在 0.5x ~ 5.0x
        assertEquals(
            5.0f,
            resolveLongPressContinuousSlideSpeed(
                initialSpeed = 2.0f,
                accumulatedDragXPx = 1000f,
                deadzonePx = 20f,
                stepPx = 15f,
            ),
        )
        assertEquals(
            0.5f,
            resolveLongPressContinuousSlideSpeed(
                initialSpeed = 2.0f,
                accumulatedDragXPx = -1000f,
                deadzonePx = 20f,
                stepPx = 15f,
            ),
        )
        assertTrue(isLongPressSpeedAnchorTick(2.0f))
        assertTrue(isLongPressSpeedAnchorTick(0.5f))
        assertFalse(isLongPressSpeedAnchorTick(2.3f))
        assertEquals("2.0x", formatLongPressSpeedLabel(2.0f))
        assertEquals("1.25x", formatLongPressSpeedLabel(1.25f))
        assertEquals("0.8x", formatLongPressSpeedLabel(0.8000001f))
        assertEquals(LongPressSpeedSlideMode.PRESETS, LongPressSpeedSlideMode.fromStorageValue(null, legacyEnabled = true))
        assertEquals(LongPressSpeedSlideMode.OFF, LongPressSpeedSlideMode.fromStorageValue(null, legacyEnabled = false))
        assertEquals(
            LongPressSpeedSlideMode.CONTINUOUS,
            LongPressSpeedSlideMode.fromStorageValue("continuous", legacyEnabled = false),
        )
    }

    @Test
    fun `end screen countdown triggers only near end of non-short video and skips current bvid`() {
        val next = resolveEndScreenNextVideo(
            currentBvid = "BV1current",
            relatedVideos = listOf(
                RelatedVideo(bvid = "BV1current", title = "self"),
                RelatedVideo(bvid = "BV1next", title = "next"),
            ),
        )
        assertEquals("BV1next", next?.bvid)
        // 短视频（< 30s）不弹出倒计时
        assertNull(resolveEndScreenCountdownSeconds(positionMs = 18_000L, durationMs = 20_000L))
        // 未进入最后 8 秒不弹出
        assertNull(resolveEndScreenCountdownSeconds(positionMs = 50_000L, durationMs = 60_000L))
        // 最后 5.2 秒向上取整为 6 秒
        assertEquals(6, resolveEndScreenCountdownSeconds(positionMs = 54_800L, durationMs = 60_000L))
        assertTrue(
            shouldShowEndScreenNextCard(
                enabled = true,
                isInPipMode = false,
                isScreenLocked = false,
                dismissed = false,
                nextVideo = next,
                countdownSeconds = 6,
            )
        )
        assertFalse(
            shouldShowEndScreenNextCard(
                enabled = false,
                isInPipMode = false,
                isScreenLocked = false,
                dismissed = false,
                nextVideo = next,
                countdownSeconds = 6,
            )
        )
        // 单集循环/播完暂停或存在下一分 P 时不弹片尾推荐卡片
        assertFalse(
            shouldShowEndScreenNextCard(
                enabled = true,
                isInPipMode = false,
                isScreenLocked = false,
                dismissed = false,
                nextVideo = next,
                countdownSeconds = 6,
                allowAutoNext = false,
            )
        )
        assertFalse(
            shouldShowEndScreenNextCard(
                enabled = true,
                isInPipMode = false,
                isScreenLocked = false,
                dismissed = false,
                nextVideo = next,
                countdownSeconds = 6,
                hasNextPage = true,
            )
        )
    }

    @Test
    fun `pinch zoom snaps to fill scale or resets micro zoom and formats restore badge`() {
        // 20:9 手机横屏播放 16:9 视频：铺满倍率为 (20/9)/(16/9) = 1.25f
        val fillScale = resolveFillZoomScale(
            containerWidth = 2400,
            containerHeight = 1080,
            videoWidth = 1920,
            videoHeight = 1080,
        )
        assertEquals(1.25f, fillScale, 0.01f)

        val snapped = resolvePinchZoomReleaseScale(currentScale = 1.20f, fillScale = fillScale, snapEnabled = true)
        assertTrue(snapped.snappedToFill)
        assertEquals(fillScale, snapped.scale)
        assertTrue(snapped.resetPan)

        val resetMicro = resolvePinchZoomReleaseScale(currentScale = 1.04f, fillScale = fillScale, snapEnabled = true)
        assertFalse(resetMicro.snappedToFill)
        assertEquals(1f, resetMicro.scale)
        assertTrue(resetMicro.resetPan)

        val freeZoom = resolvePinchZoomReleaseScale(currentScale = 2.4f, fillScale = fillScale, snapEnabled = true)
        assertFalse(freeZoom.snappedToFill)
        assertEquals(2.4f, freeZoom.scale)
        assertFalse(freeZoom.resetPan)

        val disabled = resolvePinchZoomReleaseScale(currentScale = 1.20f, fillScale = fillScale, snapEnabled = false)
        assertFalse(disabled.snappedToFill)
        assertEquals(1.20f, disabled.scale)

        assertEquals("2.4x · 还原", formatPinchZoomRestoreLabel(2.4f, showScaleBadge = true))
        assertEquals("还原画面", formatPinchZoomRestoreLabel(2.4f, showScaleBadge = false))
    }

    @Test
    fun `end screen prioritizes manually queued next item over related fallback`() {
        val queued = com.android.purebilibili.feature.video.player.PlaylistItem(
            bvid = "BV1queued",
            cid = 100L,
            title = "队列里的视频",
            cover = "https://example.com/q.jpg",
            owner = "UP",
            duration = 120L,
        )
        val resolved = resolveEndScreenNextVideo(
            currentBvid = "BV1current",
            relatedVideos = listOf(RelatedVideo(bvid = "BV1related", title = "推荐视频")),
            queuedNext = queued,
        )
        assertEquals("BV1queued", resolved?.bvid)
        assertEquals("队列里的视频", resolved?.title)
    }

    @Test
    fun `fullscreen drawer defaults to queue tab when only queued items exist`() {
        assertEquals(
            FullscreenDrawerTab.RELATED,
            resolveFullscreenDrawerInitialTab(hasRelatedVideos = true, hasQueuedItems = true),
        )
        assertEquals(
            FullscreenDrawerTab.QUEUE,
            resolveFullscreenDrawerInitialTab(hasRelatedVideos = false, hasQueuedItems = true),
        )
    }

    @Test
    fun `two finger chapter skip jumps to next chapter or restarts current then previous`() {
        val chapters = listOf(
            ViewPoint(content = "开场", from = 0, to = 30),
            ViewPoint(content = "核心体验", from = 30, to = 90),
            ViewPoint(content = "总结", from = 90, to = 150),
        )
        val next = resolveAdjacentChapterTarget(currentPositionMs = 45_000L, viewPoints = chapters, forward = true)
        assertNotNull(next)
        assertTrue(next.isNext)
        assertEquals(90_000L, next.positionMs)
        assertEquals("总结", next.title)

        // 在当前章播放超过 3 秒：先回到当前章起点
        val restartCurrent = resolveAdjacentChapterTarget(currentPositionMs = 45_000L, viewPoints = chapters, forward = false)
        assertNotNull(restartCurrent)
        assertFalse(restartCurrent.isNext)
        assertEquals(30_000L, restartCurrent.positionMs)

        // 刚进入当前章（<= 3 秒）：跳回上一章起点
        val prev = resolveAdjacentChapterTarget(currentPositionMs = 31_000L, viewPoints = chapters, forward = false)
        assertNotNull(prev)
        assertEquals(0L, prev.positionMs)
        assertEquals("开场", prev.title)
    }

    @Test
    fun `portrait swipe down minimize yields when reverse gesture or fullscreen is active`() {
        assertTrue(
            shouldTriggerPortraitSwipeDownMinimize(
                enabled = true,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                reverseGesture = false,
                totalDragDistanceY = 200f,
                thresholdPx = 150f,
            )
        )
        // 开启全屏手势反向时让位给下拉全屏，避免冲突
        assertFalse(
            shouldTriggerPortraitSwipeDownMinimize(
                enabled = true,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                reverseGesture = true,
                totalDragDistanceY = 200f,
                thresholdPx = 150f,
            )
        )
        assertFalse(
            shouldTriggerPortraitSwipeDownMinimize(
                enabled = false,
                isFullscreen = false,
                isPortraitFullscreen = false,
                isInPipMode = false,
                reverseGesture = false,
                totalDragDistanceY = 200f,
                thresholdPx = 150f,
            )
        )
    }

    @Test
    fun `relative drag starts from origin instead of jumping to touch position`() {
        val durationMs = 200_000L
        assertEquals(
            100_000L,
            resolveProgressDragStartPositionMs(
                relativeDragEnabled = true,
                originPositionMs = 100_000L,
                touchX = 250f,
                containerWidthPx = 1000f,
                durationMs = durationMs,
            )
        )
        assertEquals(
            50_000L,
            resolveProgressDragStartPositionMs(
                relativeDragEnabled = false,
                originPositionMs = 100_000L,
                touchX = 250f,
                containerWidthPx = 1000f,
                durationMs = durationMs,
            )
        )
    }

    @Test
    fun `relative scrub session scrubs by displacement and reanchors on bounds and fine exit`() {
        val durationMs = 400_000L
        val session = ProgressScrubSession()
        val config = VideoProgressScrubbingConfig(
            fineScrubbingEnabled = true,
            snapAndOriginCancelEnabled = false,
            relativeDragEnabled = true,
        )

        // 播放到一半（200s），手指按在 1/4（250px / 1000px）处开始拖动
        val start = session.start(
            originPositionMs = 200_000L,
            touchX = 250f,
            touchY = 100f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
            relativeDragEnabled = true,
        )
        assertEquals(200_000L, start.targetPositionMs)

        // 向右滑动 10% 宽度 -> 快进 40s 至 240s
        val forward = session.update(
            touchX = 350f,
            touchY = 100f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
            config = config,
            allowFineScrubbing = true,
            enterFinePx = 80f,
            exitFinePx = 20f,
            snapPoints = emptyList(),
        )
        assertEquals(240_000L, forward.targetPositionMs)
        assertFalse(forward.fineScrubbingActive)

        // 上滑进入精准时间轴后右滑 10% -> 按 4x 精度移动 10s（240s -> 250s）
        val fineMove = session.update(
            touchX = 450f,
            touchY = 10f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
            config = config,
            allowFineScrubbing = true,
            enterFinePx = 80f,
            exitFinePx = 20f,
            snapPoints = emptyList(),
        )
        assertTrue(fineMove.fineScrubbingActive)
        assertEquals(250_000L, fineMove.targetPositionMs)

        // 下滑退出精准时间轴并往左滑 10% -> 从 250s 连续回退 40s 至 210s，不跳变
        val exitFine = session.update(
            touchX = 350f,
            touchY = 95f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
            config = config,
            allowFineScrubbing = true,
            enterFinePx = 80f,
            exitFinePx = 20f,
            snapPoints = emptyList(),
        )
        assertFalse(exitFine.fineScrubbingActive)
        assertEquals(210_000L, exitFine.targetPositionMs)
        assertEquals(210_000L, session.resolveCommitPositionMs())
    }

    @Test
    fun `relative scrub step reanchors at boundary and supports origin cancel`() {
        val durationMs = 100_000L
        val overshoot = resolveRelativeScrubStep(
            anchorPositionMs = 90_000L,
            anchorTouchX = 200f,
            currentTouchX = 500f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
        )
        assertEquals(100_000L, overshoot.positionMs)
        assertEquals(100_000L, overshoot.nextAnchorPositionMs)
        assertEquals(500f, overshoot.nextAnchorTouchX)

        // 触顶重锚后立即左滑 5% 宽度，直接回退到 95s，无死区
        val reverse = resolveRelativeScrubStep(
            anchorPositionMs = overshoot.nextAnchorPositionMs,
            anchorTouchX = overshoot.nextAnchorTouchX,
            currentTouchX = 450f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
        )
        assertEquals(95_000L, reverse.positionMs)

        // 开启回原点取消时，离开起点后再拖回起点松手应取消跳转
        val session = ProgressScrubSession()
        val config = VideoProgressScrubbingConfig(
            fineScrubbingEnabled = true,
            snapAndOriginCancelEnabled = true,
            relativeDragEnabled = true,
        )
        session.start(
            originPositionMs = 50_000L,
            touchX = 250f,
            touchY = 100f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
            relativeDragEnabled = true,
        )
        session.update(
            touchX = 450f,
            touchY = 100f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
            config = config,
            allowFineScrubbing = true,
            enterFinePx = 80f,
            exitFinePx = 20f,
            snapPoints = emptyList(),
        )
        val backToOrigin = session.update(
            touchX = 255f,
            touchY = 100f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
            config = config,
            allowFineScrubbing = true,
            enterFinePx = 80f,
            exitFinePx = 20f,
            snapPoints = emptyList(),
        )
        assertTrue(backToOrigin.cancelledAtOrigin)
        assertNull(session.resolveCommitPositionMs())
    }

    @Test
    fun disabledFineSeekOnlyOffersOnIntentionalUpwardReleaseAndKeepsNormalTarget() {
        val session = ProgressScrubSession()
        val disabled = VideoProgressScrubbingConfig(fineScrubbingEnabled = false, snapAndOriginCancelEnabled = false)
        fun start() = session.start(20_000L, 200f, 100f, 1000f, 100_000L, false)
        fun move(y: Float, allowed: Boolean = true) = session.update(
            touchX = 600f, touchY = y, containerWidthPx = 1000f, durationMs = 100_000L,
            config = disabled, allowFineScrubbing = allowed, enterFinePx = 36f, exitFinePx = 12f,
            snapPoints = emptyList(),
        )
        start()
        move(65f)
        assertFalse(session.shouldOfferFineScrubbingOnRelease())
        val upward = move(64f)
        assertFalse(upward.fineScrubbingActive)
        assertFalse(upward.enteredFineScrubbing)
        assertTrue(session.shouldOfferFineScrubbingOnRelease())
        assertEquals(60_000L, session.resolveCommitPositionMs())
        move(80f)
        assertTrue(session.shouldOfferFineScrubbingOnRelease())
        move(88f)
        assertFalse(session.shouldOfferFineScrubbingOnRelease())
        move(0f, allowed = false)
        assertFalse(session.shouldOfferFineScrubbingOnRelease())
        move(0f)
        start()
        assertFalse(session.shouldOfferFineScrubbingOnRelease())
    }

    @Test
    fun returningToOriginCancelsBothSeekAndEnableOffer() {
        val session = ProgressScrubSession()
        session.start(50_000L, 250f, 100f, 1000f, 100_000L, true)
        fun move(x: Float) = session.update(
            touchX = x, touchY = 10f, containerWidthPx = 1000f, durationMs = 100_000L,
            config = VideoProgressScrubbingConfig(fineScrubbingEnabled = false, relativeDragEnabled = true),
            allowFineScrubbing = true, enterFinePx = 36f, exitFinePx = 12f, snapPoints = emptyList(),
        )
        move(450f)
        assertTrue(session.shouldOfferFineScrubbingOnRelease())
        move(255f)
        assertNull(session.resolveCommitPositionMs())
        assertFalse(session.shouldOfferFineScrubbingOnRelease())
    }

    @Test
    fun expiredGuideLeavesHoverAndSnapFeedbackVisible() {
        fun label(relative: Boolean, hover: Boolean = false, snap: String? = null) =
            resolveProgressSeekPreviewStatusLabel(
                isPointerHovering = hover, activeSnapLabel = snap, isFineScrubbingActive = false,
                fineScrubbingAllowed = true, relativeDragEnabled = relative, showFineScrubbingGuide = false,
            )
        assertNull(label(false))
        assertNull(label(true))
        assertEquals("松手取消跳转", label(false, snap = "松手取消跳转"))
        assertNotNull(label(false, hover = true))
    }

    @Test
    fun `seek preview status label prioritizes hover and snap before relative drag hint`() {
        assertEquals(
            "手写笔/指针悬停预览 · 点击跳转",
            resolveProgressSeekPreviewStatusLabel(
                isPointerHovering = true,
                activeSnapLabel = "开箱评测",
                isFineScrubbingActive = false,
                fineScrubbingAllowed = true,
                relativeDragEnabled = true,
            )
        )
        assertEquals(
            "松手取消跳转",
            resolveProgressSeekPreviewStatusLabel(
                isPointerHovering = false,
                activeSnapLabel = "松手取消跳转",
                isFineScrubbingActive = false,
                fineScrubbingAllowed = true,
                relativeDragEnabled = true,
            )
        )
        assertEquals(
            "相对拖动 · 上滑精准",
            resolveProgressSeekPreviewStatusLabel(
                isPointerHovering = false,
                activeSnapLabel = null,
                isFineScrubbingActive = false,
                fineScrubbingAllowed = true,
                relativeDragEnabled = true,
            )
        )
        assertEquals(
            "相对位移拖动",
            resolveProgressSeekPreviewStatusLabel(
                isPointerHovering = false,
                activeSnapLabel = null,
                isFineScrubbingActive = false,
                fineScrubbingAllowed = false,
                relativeDragEnabled = true,
            )
        )
    }

    @Test
    fun `filmstrip step ms follows videoshot timeline cadence and clamps cleanly`() {
        val shotWithTimeline = VideoshotData(
            image = listOf("https://example.com/1.jpg"),
            index = listOf(0L, 5L, 10L, 15L, 20L),
        )
        assertEquals(
            5_000L,
            resolveFilmstripStepMs(durationMs = 120_000L, videoshotData = shotWithTimeline),
        )

        val shotWithoutTimeline = VideoshotData(
            img_x_len = 10,
            img_y_len = 10,
            image = listOf("https://example.com/1.jpg"),
            index = emptyList(),
        )
        assertEquals(
            6_000L,
            resolveFilmstripStepMs(durationMs = 600_000L, videoshotData = shotWithoutTimeline),
        )

        // 无雪碧图时按 duration / 40 并限制在 2s..15s
        assertEquals(2_000L, resolveFilmstripStepMs(durationMs = 30_000L, videoshotData = null))
        assertEquals(15_000L, resolveFilmstripStepMs(durationMs = 3_600_000L, videoshotData = null))
    }

    @Test
    fun `visible filmstrip tiles translate smoothly and clamp at start and end boundaries`() {
        val stripWidth = 800f
        val tileWidth = 100f
        val stepMs = 10_000L
        val durationMs = 105_000L

        // 位于起点 0ms 时，第 0 帧左边缘对齐中心针 (400px)，左侧留空表示片头边界
        val atStart = resolveVisibleFilmstripTiles(
            centerPositionMs = 0L,
            durationMs = durationMs,
            stripWidthPx = stripWidth,
            tileWidthPx = tileWidth,
            stepMs = stepMs,
        )
        assertTrue(atStart.isNotEmpty())
        assertEquals(0, atStart.first().tileIndex)
        assertEquals(400f, atStart.first().leftPx, 0.01f)

        // 中段平移 2500ms（0.25 格）时，每个可见格向左平滑移动 25px
        val midA = resolveVisibleFilmstripTiles(
            centerPositionMs = 50_000L,
            durationMs = durationMs,
            stripWidthPx = stripWidth,
            tileWidthPx = tileWidth,
            stepMs = stepMs,
        )
        val midB = resolveVisibleFilmstripTiles(
            centerPositionMs = 52_500L,
            durationMs = durationMs,
            stripWidthPx = stripWidth,
            tileWidthPx = tileWidth,
            stepMs = stepMs,
        )
        val tile5A = midA.first { it.tileIndex == 5 }
        val tile5B = midB.first { it.tileIndex == 5 }
        assertEquals(400f, tile5A.leftPx, 0.01f)
        assertEquals(375f, tile5B.leftPx, 0.01f)

        // 末尾 105s（半格尾帧）时，最后一个 tile 宽度为 50px 且右边缘正好对齐中心针 (400px)
        val atEnd = resolveVisibleFilmstripTiles(
            centerPositionMs = durationMs,
            durationMs = durationMs,
            stripWidthPx = stripWidth,
            tileWidthPx = tileWidth,
            stepMs = stepMs,
        )
        val lastTile = atEnd.last()
        assertEquals(10, lastTile.tileIndex)
        assertEquals(50f, lastTile.widthPx, 0.01f)
        assertEquals(400f, lastTile.leftPx + lastTile.widthPx, 0.01f)
    }

    @Test
    fun `filmstrip dimensions and active chapter label resolve across viewport widths`() {
        val narrow = resolveFilmstripDimensions(containerWidthDp = 300f, videoshotData = null)
        val portrait = resolveFilmstripDimensions(containerWidthDp = 390f, videoshotData = null)
        val landscape = resolveFilmstripDimensions(containerWidthDp = 840f, videoshotData = null)
        val tablet = resolveFilmstripDimensions(containerWidthDp = 1080f, videoshotData = null)

        assertTrue(narrow.stripHeightDp < portrait.stripHeightDp)
        assertTrue(portrait.stripHeightDp < landscape.stripHeightDp)
        assertTrue(landscape.stripHeightDp < tablet.stripHeightDp)

        val portraitVideo = resolveFilmstripDimensions(
            containerWidthDp = 390f,
            videoshotData = null,
            videoAspectRatio = 9f / 16f,
        )
        assertTrue(portraitVideo.stripHeightDp > portrait.stripHeightDp)
        assertTrue(portraitVideo.tileWidthDp < portraitVideo.stripHeightDp)

        val chapters = listOf(
            ViewPoint(content = "开场白", from = 0, to = 60),
            ViewPoint(content = "核心体验", from = 60, to = 180),
            ViewPoint(content = "总结", from = 180, to = 0),
        )
        assertEquals("开场白", resolveActiveChapterLabelAtPosition(chapters, 30_000L))
        assertEquals("核心体验", resolveActiveChapterLabelAtPosition(chapters, 120_000L))
        assertEquals("总结", resolveActiveChapterLabelAtPosition(chapters, 210_000L))
        assertNull(resolveActiveChapterLabelAtPosition(emptyList(), 30_000L))
    }

    @Test
    fun `absolute scrub session reanchors smoothly when exiting fine scrubbing instead of jumping to raw touchX`() {
        val durationMs = 400_000L
        val session = ProgressScrubSession()
        val config = VideoProgressScrubbingConfig(
            fineScrubbingEnabled = true,
            snapAndOriginCancelEnabled = false,
            relativeDragEnabled = false,
        )
        // 绝对模式起手点在 50% 宽度 -> 200s
        val start = session.start(
            originPositionMs = 100_000L,
            touchX = 500f,
            touchY = 100f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
            relativeDragEnabled = false,
        )
        assertEquals(200_000L, start.targetPositionMs)

        // 上滑进入精准时间轴并向右滑 200px（宽度 20%）-> 4x 精度移动 +20s（200s -> 220s）
        val fineMove = session.update(
            touchX = 700f,
            touchY = 10f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
            config = config,
            allowFineScrubbing = true,
            enterFinePx = 80f,
            exitFinePx = 20f,
            snapPoints = emptyList(),
        )
        assertTrue(fineMove.fineScrubbingActive)
        assertEquals(220_000L, fineMove.targetPositionMs)

        // 下滑退出精准时间轴但 touchX 保持 700f：
        // 若直接切回绝对映射会瞬跳到 280s；重锚后应留在 220s
        val exitFineStationary = session.update(
            touchX = 700f,
            touchY = 95f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
            config = config,
            allowFineScrubbing = true,
            enterFinePx = 80f,
            exitFinePx = 20f,
            snapPoints = emptyList(),
        )
        assertFalse(exitFineStationary.fineScrubbingActive)
        assertEquals(220_000L, exitFineStationary.targetPositionMs)

        // 退出后继续向右滑 50px（宽度 5%）-> 从 220s 平滑增加 20s 到 240s
        val afterExitMove = session.update(
            touchX = 750f,
            touchY = 95f,
            containerWidthPx = 1000f,
            durationMs = durationMs,
            config = config,
            allowFineScrubbing = true,
            enterFinePx = 80f,
            exitFinePx = 20f,
            snapPoints = emptyList(),
        )
        assertFalse(afterExitMove.fineScrubbingActive)
        assertEquals(240_000L, afterExitMove.targetPositionMs)
    }
}
