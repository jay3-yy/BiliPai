package com.android.purebilibili.feature.video.ui.overlay

import com.android.purebilibili.feature.live.LiveDanmakuItem
import com.android.purebilibili.feature.video.danmaku.CompiledDanmakuBlockRules
import com.android.purebilibili.feature.video.danmaku.DanmakuTypeFilterSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveDanmakuPerformancePolicyTest {

    @Test
    fun `embedded fullscreen dense live danmaku caps frame rate at 60hz with hysteresis`() {
        // Below enter threshold: stays at 120Hz.
        val (hzLow, throttledLow) = resolveLiveEmbeddedDanmakuTargetFrameRateHz(
            baseTargetFrameRateHz = 120f,
            useIndependentSurface = false,
            isFullscreen = true,
            activeDanmakuCount = LIVE_DENSE_DANMAKU_ENTER_COUNT - 1,
            currentlyThrottled = false,
        )
        assertEquals(120f, hzLow, 0.01f)
        assertFalse(throttledLow)

        // At enter threshold: caps to 60Hz.
        val (hzEnter, throttledEnter) = resolveLiveEmbeddedDanmakuTargetFrameRateHz(
            baseTargetFrameRateHz = 120f,
            useIndependentSurface = false,
            isFullscreen = true,
            activeDanmakuCount = LIVE_DENSE_DANMAKU_ENTER_COUNT,
            currentlyThrottled = false,
        )
        assertEquals(60f, hzEnter, 0.01f)
        assertTrue(throttledEnter)

        // Hysteresis band: stays at 60Hz until <= exit threshold.
        val (hzHold, throttledHold) = resolveLiveEmbeddedDanmakuTargetFrameRateHz(
            baseTargetFrameRateHz = 120f,
            useIndependentSurface = false,
            isFullscreen = true,
            activeDanmakuCount = LIVE_DENSE_DANMAKU_EXIT_COUNT + 1,
            currentlyThrottled = true,
        )
        assertEquals(60f, hzHold, 0.01f)
        assertTrue(throttledHold)

        val (hzExit, throttledExit) = resolveLiveEmbeddedDanmakuTargetFrameRateHz(
            baseTargetFrameRateHz = 120f,
            useIndependentSurface = false,
            isFullscreen = true,
            activeDanmakuCount = LIVE_DENSE_DANMAKU_EXIT_COUNT,
            currentlyThrottled = true,
        )
        assertEquals(120f, hzExit, 0.01f)
        assertFalse(throttledExit)
    }

    @Test
    fun `independent surface or portrait never applies embedded fullscreen cap`() {
        val (hzSurface, throttledSurface) = resolveLiveEmbeddedDanmakuTargetFrameRateHz(
            baseTargetFrameRateHz = 120f,
            useIndependentSurface = true,
            isFullscreen = true,
            activeDanmakuCount = 100,
            currentlyThrottled = false,
        )
        assertEquals(120f, hzSurface, 0.01f)
        assertFalse(throttledSurface)

        val (hzPortrait, throttledPortrait) = resolveLiveEmbeddedDanmakuTargetFrameRateHz(
            baseTargetFrameRateHz = 120f,
            useIndependentSurface = false,
            isFullscreen = false,
            activeDanmakuCount = 100,
            currentlyThrottled = false,
        )
        assertEquals(120f, hzPortrait, 0.01f)
        assertFalse(throttledPortrait)
    }

    @Test
    fun `duplicate merger collapses same-batch and window spam while keeping self and special items`() {
        val merger = LiveDanmakuDuplicateMerger()

        // Same-batch duplicates collapse with ×N suffix; self danmaku passes through untouched.
        val firstBatch = merger.mergeBatch(
            items = listOf(
                LiveDanmakuItem(text = "666"),
                LiveDanmakuItem(text = "  666 "),
                LiveDanmakuItem(text = "666", isSelf = true),
                LiveDanmakuItem(text = "哈哈哈"),
            ),
            nowMs = 1_000L,
            enabled = true,
            windowMs = 4_000L,
        )
        assertEquals(listOf("666 ×2", "666", "哈哈哈"), firstBatch.map { it.text })

        // Within window: duplicates are suppressed.
        val secondBatch = merger.mergeBatch(
            items = listOf(
                LiveDanmakuItem(text = "666"),
                LiveDanmakuItem(text = "666"),
            ),
            nowMs = 2_000L,
            enabled = true,
            windowMs = 4_000L,
        )
        assertTrue(secondBatch.isEmpty())

        // After window expires: next duplicate flushes accumulated count.
        val thirdBatch = merger.mergeBatch(
            items = listOf(LiveDanmakuItem(text = "666")),
            nowMs = 5_100L,
            enabled = true,
            windowMs = 4_000L,
        )
        assertEquals(listOf("666 ×3"), thirdBatch.map { it.text })
    }

    @Test
    fun `duplicate merger preserves pure image emote text and respects disabled toggle`() {
        val merger = LiveDanmakuDuplicateMerger()

        val emoteBatch = merger.mergeBatch(
            items = listOf(
                LiveDanmakuItem(text = "[赞]", emoticonUrl = "https://example.com/zan.png"),
                LiveDanmakuItem(text = "[赞]", emoticonUrl = "https://example.com/zan.png"),
            ),
            nowMs = 1_000L,
            enabled = true,
            windowMs = 4_000L,
        )
        assertEquals(1, emoteBatch.size)
        assertEquals("[赞]", emoteBatch.first().text)

        val disabledBatch = merger.mergeBatch(
            items = listOf(
                LiveDanmakuItem(text = "666"),
                LiveDanmakuItem(text = "666"),
            ),
            nowMs = 1_500L,
            enabled = false,
            windowMs = 4_000L,
        )
        assertEquals(2, disabledBatch.size)
    }

    @Test
    fun `dense window excludes stale history items outside recent live window`() {
        val nowMs = 20_000L
        assertFalse(isWithinLiveDenseDanmakuWindow(showAtTimeMs = nowMs - LIVE_DENSE_DANMAKU_WINDOW_MS - 1L, currentTimeMs = nowMs))
        assertTrue(isWithinLiveDenseDanmakuWindow(showAtTimeMs = nowMs - LIVE_DENSE_DANMAKU_WINDOW_MS, currentTimeMs = nowMs))
        assertTrue(isWithinLiveDenseDanmakuWindow(showAtTimeMs = nowMs + 50L, currentTimeMs = nowMs))
    }

    @Test
    fun `duplicate merger caps vod default 15s window to live realtime ceiling`() {
        val merger = LiveDanmakuDuplicateMerger()
        val first = merger.mergeBatch(
            items = listOf(LiveDanmakuItem(text = "草")),
            nowMs = 1_000L,
            enabled = true,
            windowMs = 15_000L,
        )
        assertEquals(listOf("草"), first.map { it.text })

        val suppressed = merger.mergeBatch(
            items = listOf(LiveDanmakuItem(text = "草")),
            nowMs = 2_500L,
            enabled = true,
            windowMs = 15_000L,
        )
        assertTrue(suppressed.isEmpty())

        // 超过直播上限 4s 即放行汇总，不会因点播 15s 默认值长时间静默吞弹幕。
        val flushed = merger.mergeBatch(
            items = listOf(LiveDanmakuItem(text = "草")),
            nowMs = 1_000L + LiveDanmakuDuplicateMerger.MAX_LIVE_WINDOW_MS,
            enabled = true,
            windowMs = 15_000L,
        )
        assertEquals(listOf("草 ×2"), flushed.map { it.text })
    }

    @Test
    fun `live overlay filter snapshot enforces active state type filter and precompiled block rules`() {
        val compiledRules = CompiledDanmakuBlockRules.compile(
            listOf("剧透", "regex:跨年\\d{4}", "hash:42")
        )
        val activeSnapshot = LiveDanmakuFilterSnapshot(
            renderingActive = true,
            typeFilter = DanmakuTypeFilterSettings(
                allowScroll = true,
                allowTop = false,
                allowBottom = true,
                allowColorful = true,
                allowSpecial = false,
            ),
            blockRules = compiledRules,
        )

        assertFalse(
            shouldAcceptLiveOverlayDanmaku(
                item = LiveDanmakuItem(text = "正常弹幕"),
                snapshot = activeSnapshot.copy(renderingActive = false),
            )
        )
        assertFalse(
            shouldAcceptLiveOverlayDanmaku(
                item = LiveDanmakuItem(text = "SC", isSuperChat = true),
                snapshot = activeSnapshot,
            )
        )
        assertFalse(
            shouldAcceptLiveOverlayDanmaku(
                item = LiveDanmakuItem(text = "顶部弹幕", mode = 5),
                snapshot = activeSnapshot,
            )
        )
        assertFalse(
            shouldAcceptLiveOverlayDanmaku(
                item = LiveDanmakuItem(text = "有剧透"),
                snapshot = activeSnapshot,
            )
        )
        assertFalse(
            shouldAcceptLiveOverlayDanmaku(
                item = LiveDanmakuItem(text = "跨年2027"),
                snapshot = activeSnapshot,
            )
        )
        assertFalse(
            shouldAcceptLiveOverlayDanmaku(
                item = LiveDanmakuItem(text = "普通内容", uid = 42L),
                snapshot = activeSnapshot,
            )
        )
        assertTrue(
            shouldAcceptLiveOverlayDanmaku(
                item = LiveDanmakuItem(text = "新年快乐", uid = 7L),
                snapshot = activeSnapshot,
            )
        )
    }
}
