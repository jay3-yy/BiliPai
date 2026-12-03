package com.android.purebilibili.baselineprofile

import android.graphics.Rect
import androidx.benchmark.macro.BaselineProfileMode.Require
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode.WARM
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import java.util.regex.Pattern
import kotlin.math.abs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BiliPaiHomeFeedFrameTimingBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun homeFeedScroll_compilationNone() = scrollFeed(CompilationMode.None())

    @Test
    fun homeFeedScroll_compilationPartial() = scrollFeed(CompilationMode.Partial())

    @Test
    fun homeFeedScroll_compilationFull() = scrollFeed(CompilationMode.Full())

    @Test
    fun homeFeedSlowScroll_compilationPartial() = scrollFeed(CompilationMode.Partial(), steps = 120)

    @Test
    fun homeCategoryHorizontalDrag_compilationPartial() = benchmarkCategoryDrag(useNativePager = false)

    @Test
    fun homeCategoryHorizontalDragNativePager_compilationPartial() = benchmarkCategoryDrag(useNativePager = true)

    private fun benchmarkCategoryDrag(useNativePager: Boolean) {
        lateinit var recommendSwipeAnchor: Pair<Rect, Int>
        benchmarkRule.measureRepeated(
            packageName = TARGET_PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = CompilationMode.Partial(baselineProfileMode = Require),
            iterations = FRAME_TIMING_BENCHMARK_ITERATIONS,
            startupMode = WARM,
            setupBlock = {
                pressHome()
                startActivityAndWait { it.putExtra("benchmark.homeNativePager", useNativePager) }
                val pagerBounds = awaitHomePagerTab(useNativePager, "RECOMMEND")
                recommendSwipeAnchor = pagerBounds to recommendedFeedSwipeY(pagerBounds)
            }
        ) {
            val (recommendBounds, swipeY) = recommendSwipeAnchor
            repeat(3) {
                swipeHorizontal(recommendBounds, swipeY, left = true)
                val followBounds = awaitHomePagerTab(useNativePager, "FOLLOW")
                swipeHorizontal(followBounds, swipeY, left = false)
                awaitHomePagerTab(useNativePager, "RECOMMEND")
            }
        }
    }

    private fun scrollFeed(compilationMode: CompilationMode, steps: Int = 24) {
        lateinit var pagerBounds: Rect
        lateinit var before: List<FeedCardPosition>
        benchmarkRule.measureRepeated(
            packageName = TARGET_PACKAGE_NAME,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = compilationMode,
            iterations = FRAME_TIMING_BENCHMARK_ITERATIONS,
            startupMode = WARM,
            setupBlock = {
                pressHome()
                startActivityAndWait { it.putExtra("benchmark.homeNativePager", false) }
                pagerBounds = awaitHomePagerTab(useNativePager = false, category = "RECOMMEND")
                before = awaitRecommendedFeedCards(pagerBounds)
            }
        ) {
            val start = recommendedFeedSwipeAnchor(pagerBounds, before)
            val endY = (pagerBounds.top + pagerBounds.height() / 4).coerceAtMost(start.centerY() - 1)
            check(device.swipe(start.centerX(), start.centerY(), start.centerX(), endY, steps)) {
                "Could not swipe the recommendation grid"
            }
            device.waitForIdle()
            val after = awaitRecommendedFeedCards(pagerBounds)
            val previousByIndex = before.associateBy { it.index }
            check(after.maxOf { it.index } > before.maxOf { it.index } || after.any { card ->
                val previous = previousByIndex[card.index]
                previous != null && (card.bounds.top < previous.bounds.top || card.bounds.bottom < previous.bounds.bottom)
            }) { "The recommendation grid did not scroll forward" }
        }
    }

    private fun MacrobenchmarkScope.awaitHomePagerTab(useNativePager: Boolean, category: String): Rect {
        val engine = if (useNativePager) "native" else "custom"
        val pager = requireNotNull(
            device.wait(Until.findObject(By.res("home_pager_${engine}_${category}")), UI_WAIT_MS)
        ) { "Expected $engine home pager to settle and commit $category with the default tab order" }
        return pager.visibleBounds
    }

    private fun MacrobenchmarkScope.recommendedFeedSwipeY(pagerBounds: Rect): Int =
        recommendedFeedSwipeAnchor(pagerBounds, awaitRecommendedFeedCards(pagerBounds)).centerY()

    private fun MacrobenchmarkScope.awaitRecommendedFeedCards(pagerBounds: Rect): List<FeedCardPosition> {
        val cards = device.wait(Until.findObjects(By.res(FEED_CARD_RESOURCE)), UI_WAIT_MS).orEmpty()
        val visibleCards = cards.mapNotNull { card ->
            val index = card.resourceName?.substringAfterLast('_')?.toIntOrNull() ?: return@mapNotNull null
            val bounds = card.visibleBounds
            if (!bounds.intersect(pagerBounds)) return@mapNotNull null
            FeedCardPosition(index, bounds)
        }
        check(visibleCards.isNotEmpty()) { "No visible recommendation grid cards" }
        return visibleCards
    }

    private fun recommendedFeedSwipeAnchor(pagerBounds: Rect, cards: List<FeedCardPosition>): Rect {
        val preferredY = pagerBounds.top + (pagerBounds.height() * 2) / 3
        return cards.minBy { abs(it.bounds.centerY() - preferredY) }.bounds
    }

    private data class FeedCardPosition(val index: Int, val bounds: Rect)

    private fun MacrobenchmarkScope.swipeHorizontal(bounds: Rect, y: Int, left: Boolean) {
        val start = bounds.left + bounds.width() / 5
        val end = bounds.right - bounds.width() / 5
        val swipeY = y.coerceIn(bounds.top, bounds.bottom - 1)
        device.swipe(if (left) end else start, swipeY, if (left) start else end, swipeY, 90)
    }

    private companion object {
        const val UI_WAIT_MS = 8_000L
        val FEED_CARD_RESOURCE: Pattern = Pattern.compile("home_pager_feed_card_[0-9]+")
    }
}
