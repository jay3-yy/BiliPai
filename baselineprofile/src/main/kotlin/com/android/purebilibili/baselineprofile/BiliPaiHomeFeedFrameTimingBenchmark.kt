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
    fun homeFeedSlowScroll_compilationPartial() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        iterations = FRAME_TIMING_BENCHMARK_ITERATIONS,
        startupMode = WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()
        }
    ) {
        repeat(3) {
            swipeVertical(down = true, steps = 120)
            swipeVertical(down = false, steps = 120)
        }
    }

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

    private fun scrollFeed(compilationMode: CompilationMode) = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = compilationMode,
        iterations = FRAME_TIMING_BENCHMARK_ITERATIONS,
        startupMode = WARM,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()
        }
    ) {
        // Keep gesture pattern deterministic for better cross-run comparison.
        repeat(3) {
            swipeVertical(down = true)
            swipeVertical(down = false)
        }
    }

    private fun MacrobenchmarkScope.swipeVertical(down: Boolean, steps: Int = 24) {
        val x = device.displayWidth / 2
        val yFrom = if (down) (device.displayHeight * 3) / 4 else device.displayHeight / 3
        val yTo = if (down) device.displayHeight / 3 else (device.displayHeight * 3) / 4
        device.swipe(x, yFrom, x, yTo, steps)
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.awaitHomePagerTab(useNativePager: Boolean, category: String): Rect {
        val engine = if (useNativePager) "native" else "custom"
        val pager = requireNotNull(
            device.wait(Until.findObject(By.res("home_pager_${engine}_${category}")), UI_WAIT_MS)
        ) { "Expected $engine home pager to settle and commit $category with the default tab order" }
        return pager.visibleBounds
    }

    private fun MacrobenchmarkScope.recommendedFeedSwipeY(pagerBounds: Rect): Int {
        val cards = device.wait(Until.findObjects(By.res("home_pager_feed_card")), UI_WAIT_MS).orEmpty()
        val preferredY = pagerBounds.top + (pagerBounds.height() * 2) / 3
        val anchor = cards.map { it.visibleBounds }
            .filter { it.height() > 0 && it.centerY() in pagerBounds.top until pagerBounds.bottom }
            .minByOrNull { abs(it.centerY() - preferredY) }
        return requireNotNull(anchor) {
            "No visible recommendation grid card available as a horizontal swipe anchor"
        }.centerY()
    }

    private fun MacrobenchmarkScope.swipeHorizontal(bounds: Rect, y: Int, left: Boolean) {
        val start = bounds.left + bounds.width() / 5
        val end = bounds.right - bounds.width() / 5
        val swipeY = y.coerceIn(bounds.top, bounds.bottom - 1)
        device.swipe(if (left) end else start, swipeY, if (left) start else end, swipeY, 90)
    }

    private companion object {
        const val UI_WAIT_MS = 8_000L
    }
}
