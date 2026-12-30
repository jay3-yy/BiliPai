package com.android.purebilibili.baselineprofile

import android.os.SystemClock
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import java.util.regex.Pattern
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device-only macrobenchmarks covering portrait <-> landscape video playback stability and frame
 * timing for phone SDR/HDR streams as well as foldable/tablet split-screen in-window fullscreen.
 *
 * Instrumentation arguments:
 * - `benchmark.sdrBvid`: Optional SDR fixture bvid (defaults to [DEFAULT_BENCHMARK_BVID]).
 * - `benchmark.hdrBvid`: Pinned HDR10 / Dolby Vision / HDR Vivid bvid (required for HDR gate).
 * - `benchmark.foldableSplit`: Set to `"true"` on unfolded foldable / large-screen split runs.
 */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMetricApi::class)
class BiliPaiOrientationPlaybackFrameTimingBenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    /** Phone SDR portrait <-> landscape fullscreen button round-trips (TextureView / SurfaceView). */
    @Test
    fun phoneSdrLandscapeFullscreenRoundTrip_compilationPartial() {
        val bvid = argument("benchmark.sdrBvid").ifBlank { DEFAULT_BENCHMARK_BVID }
        benchmarkPhoneFullscreenRoundTrips(bvid = bvid, rounds = FULLSCREEN_ROUND_TRIPS)
    }

    /** Phone HDR / Dolby Vision (forced SurfaceView) portrait <-> landscape round-trips. */
    @Test
    fun phoneHdrLandscapeFullscreenRoundTrip_compilationPartial() {
        val hdrBvid = argument("benchmark.hdrBvid")
        assumeTrue("Set benchmark.hdrBvid to a pinned HDR10 / Dolby Vision fixture", hdrBvid.isNotBlank())
        benchmarkPhoneFullscreenRoundTrips(bvid = hdrBvid, rounds = FULLSCREEN_ROUND_TRIPS)
    }

    /** Rapid physical orientation transitions (left -> natural -> right -> natural) on phone. */
    @Test
    fun phoneRapidOrientationSensorToggle_compilationPartial() {
        val bvid = argument("benchmark.sdrBvid").ifBlank { DEFAULT_BENCHMARK_BVID }
        benchmarkRule.measureRepeated(
            packageName = TARGET_PACKAGE_NAME,
            metrics = orientationMetrics(),
            compilationMode = CompilationMode.Partial(),
            iterations = ORIENTATION_BENCHMARK_ITERATIONS,
            setupBlock = {
                device.setOrientationNatural()
                killProcess()
                startVideoDetailActivity(bvid)
                waitForVideoDetailReady()
            },
        ) {
            try {
                device.setOrientationLeft()
                waitForLandscapeBounds()
                SystemClock.sleep(ROTATION_SETTLE_SAMPLE_MS)

                device.setOrientationNatural()
                waitForPortraitBounds()
                SystemClock.sleep(ROTATION_SETTLE_SAMPLE_MS)

                device.setOrientationRight()
                waitForLandscapeBounds()
                SystemClock.sleep(ROTATION_SETTLE_SAMPLE_MS)

                device.setOrientationNatural()
                waitForPortraitBounds()
                SystemClock.sleep(ROTATION_SETTLE_SAMPLE_MS)
            } finally {
                device.unfreezeRotation()
            }
        }
    }

    /**
     * Unfolded foldable / tablet split-screen in-window fullscreen round-trips.
     * Verifies fullscreen toggles stay inside the current window without forcing screen rotation.
     */
    @Test
    fun foldableSplitScreenInWindowFullscreenRoundTrip_compilationPartial() {
        val splitEnabled = argument("benchmark.foldableSplit").equals("true", ignoreCase = true)
        val bvid = argument("benchmark.sdrBvid").ifBlank { DEFAULT_BENCHMARK_BVID }
        benchmarkRule.measureRepeated(
            packageName = TARGET_PACKAGE_NAME,
            metrics = orientationMetrics(),
            compilationMode = CompilationMode.Partial(),
            iterations = ORIENTATION_BENCHMARK_ITERATIONS,
            setupBlock = {
                val minSidePx = minOf(device.displayWidth, device.displayHeight)
                assumeTrue(
                    "Requires unfolded foldable / large display or benchmark.foldableSplit=true",
                    splitEnabled || minSidePx >= LARGE_DISPLAY_MIN_SIDE_PX,
                )
                killProcess()
                startVideoDetailActivity(bvid)
                waitForVideoDetailReady()
            },
        ) {
            val initialLandscape = device.displayWidth > device.displayHeight
            repeat(FULLSCREEN_ROUND_TRIPS) {
                toggleFullscreenControl(enter = true)
                SystemClock.sleep(IN_WINDOW_SETTLE_SAMPLE_MS)
                check((device.displayWidth > device.displayHeight) == initialLandscape) {
                    "In-window fullscreen must not rotate the physical display axis"
                }

                toggleFullscreenControl(enter = false)
                SystemClock.sleep(IN_WINDOW_SETTLE_SAMPLE_MS)
                check((device.displayWidth > device.displayHeight) == initialLandscape) {
                    "Exiting in-window fullscreen must keep the physical display axis unchanged"
                }
            }
        }
    }

    private fun benchmarkPhoneFullscreenRoundTrips(
        bvid: String,
        rounds: Int,
    ) = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE_NAME,
        metrics = orientationMetrics(),
        compilationMode = CompilationMode.Partial(),
        iterations = ORIENTATION_BENCHMARK_ITERATIONS,
        setupBlock = {
            device.setOrientationNatural()
            waitForPortraitBounds()
            device.unfreezeRotation()
            killProcess()
            startVideoDetailActivity(bvid)
            waitForVideoDetailReady()
        },
    ) {
        try {
            repeat(rounds) {
                toggleFullscreenControl(enter = true)
                waitForLandscapeBounds()
                SystemClock.sleep(ROTATION_SETTLE_SAMPLE_MS)

                toggleFullscreenControl(enter = false)
                waitForPortraitBounds()
                SystemClock.sleep(ROTATION_SETTLE_SAMPLE_MS)
            }
        } finally {
            device.unfreezeRotation()
        }
    }

    private fun MacrobenchmarkScope.startVideoDetailActivity(bvid: String) {
        device.executeShellCommand(
            "am start -W -n $TARGET_PACKAGE_NAME/.feature.video.VideoActivity --es bvid $bvid"
        )
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.waitForVideoDetailReady() {
        requireNotNull(device.wait(Until.findObject(By.desc("返回")), UI_WAIT_TIMEOUT_MS)) {
            "Video detail top bar did not appear"
        }
        SystemClock.sleep(INITIAL_PLAYBACK_SETTLE_MS)
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.toggleFullscreenControl(enter: Boolean) {
        val targetPattern = if (enter) ENTER_FULLSCREEN_DESC_PATTERN else EXIT_FULLSCREEN_DESC_PATTERN
        val expectedAfterPattern = if (enter) EXIT_FULLSCREEN_DESC_PATTERN else ENTER_FULLSCREEN_DESC_PATTERN
        var control = device.findObject(By.desc(targetPattern))
        if (control == null) {
            val tapY = if (enter) (device.displayHeight * 22) / 100 else device.displayHeight / 2
            device.click(device.displayWidth / 2, tapY)
            control = device.wait(Until.findObject(By.desc(targetPattern)), CONTROL_WAIT_TIMEOUT_MS)
        }
        checkNotNull(control) { "Fullscreen control matching '${targetPattern.pattern()}' was not found" }.click()
        device.wait(Until.hasObject(By.desc(expectedAfterPattern)), UI_WAIT_TIMEOUT_MS)
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.waitForLandscapeBounds() {
        val deadline = SystemClock.uptimeMillis() + UI_WAIT_TIMEOUT_MS
        while (SystemClock.uptimeMillis() < deadline) {
            if (device.displayWidth > device.displayHeight) return
            SystemClock.sleep(50L)
        }
        check(device.displayWidth > device.displayHeight) {
            "Display did not settle into landscape bounds (${device.displayWidth}x${device.displayHeight})"
        }
    }

    private fun MacrobenchmarkScope.waitForPortraitBounds() {
        val deadline = SystemClock.uptimeMillis() + UI_WAIT_TIMEOUT_MS
        while (SystemClock.uptimeMillis() < deadline) {
            if (device.displayHeight > device.displayWidth) return
            SystemClock.sleep(50L)
        }
        check(device.displayHeight > device.displayWidth) {
            "Display did not settle into portrait bounds (${device.displayWidth}x${device.displayHeight})"
        }
    }

    private fun argument(name: String): String =
        InstrumentationRegistry.getArguments().getString(name).orEmpty().trim()

    private fun orientationMetrics() = listOf(
        FrameTimingMetric(),
        MemoryUsageMetric(MemoryUsageMetric.Mode.Last),
        TraceSectionMetric("Choreographer#doFrame", label = "doFrame"),
    )

    private companion object {
        const val ORIENTATION_BENCHMARK_ITERATIONS = 3
        const val FULLSCREEN_ROUND_TRIPS = 3
        const val UI_WAIT_TIMEOUT_MS = 8_000L
        const val CONTROL_WAIT_TIMEOUT_MS = 3_000L
        const val INITIAL_PLAYBACK_SETTLE_MS = 1_200L
        const val ROTATION_SETTLE_SAMPLE_MS = 900L
        const val IN_WINDOW_SETTLE_SAMPLE_MS = 750L
        const val LARGE_DISPLAY_MIN_SIDE_PX = 1_500
        val ENTER_FULLSCREEN_DESC_PATTERN: Pattern = Pattern.compile("^(横屏|全屏)$")
        val EXIT_FULLSCREEN_DESC_PATTERN: Pattern = Pattern.compile("^(退出横屏|退出全屏)$")
    }
}
