package com.android.purebilibili.core.performance

import kotlin.test.Test
import kotlin.test.assertEquals

class PerformanceSceneTimelineTest {
    @Test
    fun `fling events extend scrolling window and become idle after tail`() {
        val timeline = PerformanceSceneTimeline(0, "home", false)
        timeline.scroll(10_000_000)
        timeline.scroll(100_000_000)
        assertEquals("scroll", timeline.sceneAt(150_000_000, 160_000_000).interaction)
        assertEquals("idle", timeline.sceneAt(221_000_000, 230_000_000).interaction)
    }

    @Test
    fun `navigation takes priority over scrolling and includes boundary frame`() {
        val timeline = PerformanceSceneTimeline(0, "home", false)
        timeline.scroll(1)
        timeline.boundary(10, "settings", true)
        timeline.boundary(30, "settings", false)
        assertEquals(PerformanceScene("settings", "transition"), timeline.sceneAt(5, 15))
        assertEquals("transition", timeline.sceneAt(20, 35).interaction)
        assertEquals("scroll", timeline.sceneAt(40, 50).interaction)
    }

    @Test
    fun `evicted frame context is unknown instead of attributed to current page`() {
        val timeline = PerformanceSceneTimeline(0, "home", false)
        repeat(300) { index -> timeline.boundary(index + 1L, "page$index", false) }
        assertEquals(PerformanceScene("unknown", "unknown"), timeline.sceneAt(1, 2))
    }

    @Test
    fun `delayed frame uses its original page and scene instead of callback time`() {
        val timeline = PerformanceSceneTimeline(0, "home", false)
        timeline.boundary(100, "settings", true)
        timeline.boundary(200, "settings", false)
        assertEquals(PerformanceScene("home", "idle"), timeline.sceneAt(10, 20))
        assertEquals(PerformanceScene("settings", "transition"), timeline.sceneAt(110, 120))
        assertEquals(PerformanceScene("settings", "idle"), timeline.sceneAt(210, 220))
    }

    @Test
    fun `home pager is attributed without nested scroll and keeps its original frame boundary`() {
        val timeline = PerformanceSceneTimeline(0, "home", false)
        timeline.homeInteraction(PerformanceHomeSignal.TOP_PAGER, true, 10)
        timeline.homeInteraction(PerformanceHomeSignal.TOP_PAGER, false, 20)
        timeline.homeInteraction(PerformanceHomeSignal.TOP_PAGER, true, 30)

        assertEquals(listOf(PerformanceHomeSignal.TOP_PAGER), timeline.sceneAt(5, 15).homeSignals)
        assertEquals(emptyList(), timeline.sceneAt(21, 29).homeSignals)
        assertEquals(listOf(PerformanceHomeSignal.TOP_PAGER), timeline.sceneAt(31, 40).homeSignals)
    }

    @Test
    fun `refresh and vertical scrolling can overlap while non-home scrolls never add home tags`() {
        val timeline = PerformanceSceneTimeline(0, "settings", false)
        timeline.scroll(10_000_000, vertical = true)
        timeline.boundary(20_000_000, "home", false)
        timeline.homeInteraction(PerformanceHomeSignal.FEED_REFRESH, true, 25_000_000)
        assertEquals(listOf(PerformanceHomeSignal.FEED_REFRESH), timeline.sceneAt(30_000_000, 35_000_000).homeSignals)

        timeline.scroll(40_000_000, vertical = true)
        timeline.homeInteraction(PerformanceHomeSignal.FEED_REFRESH, false, 50_000_000)
        assertEquals(
            listOf(PerformanceHomeSignal.VERTICAL_SCROLL, PerformanceHomeSignal.FEED_REFRESH),
            timeline.sceneAt(40_000_000, 55_000_000).homeSignals,
        )
        assertEquals(listOf(PerformanceHomeSignal.VERTICAL_SCROLL), timeline.sceneAt(51_000_000, 55_000_000).homeSignals)
    }
}
