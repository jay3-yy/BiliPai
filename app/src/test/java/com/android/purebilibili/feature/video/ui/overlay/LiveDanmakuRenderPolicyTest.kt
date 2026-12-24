package com.android.purebilibili.feature.video.ui.overlay

import android.app.Application
import androidx.lifecycle.Lifecycle
import com.android.purebilibili.core.store.DanmakuSettings
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE, application = Application::class)
class LiveDanmakuRenderPolicyTest {
    @Test
    fun visibleMultiWindowKeepsDanmakuActiveFromStartedUntilStopped() {
        assertTrue(shouldKeepLiveDanmakuActiveInMultiWindow(true, Lifecycle.State.RESUMED, true))
        assertTrue(shouldKeepLiveDanmakuActiveInMultiWindow(true, Lifecycle.State.STARTED, true))
        assertFalse(shouldKeepLiveDanmakuActiveInMultiWindow(true, Lifecycle.State.CREATED, true))
    }

    @Test
    fun multiWindowExceptionRequiresActivePageAndMultiWindowPlayback() {
        assertFalse(shouldKeepLiveDanmakuActiveInMultiWindow(false, Lifecycle.State.STARTED, true))
        assertFalse(shouldKeepLiveDanmakuActiveInMultiWindow(true, Lifecycle.State.STARTED, false))
    }

    @Test
    fun liveDanmakuContinuesWhileResumedOrVisibleInMultiWindowAndStopsInBackground() {
        // Opening a popup/menu/sheet keeps lifecycle RESUMED even when window focus is lost.
        assertTrue(
            shouldRunLiveDanmakuRenderWork(
                pageActive = true,
                lifecycleState = Lifecycle.State.RESUMED,
                isInPipMode = false,
                inMultiWindowPlayback = false,
            )
        )
        // System floating/multi-window keeps danmaku running while STARTED.
        assertTrue(
            shouldRunLiveDanmakuRenderWork(
                pageActive = true,
                lifecycleState = Lifecycle.State.STARTED,
                isInPipMode = false,
                inMultiWindowPlayback = true,
            )
        )
        // Backgrounded (CREATED / stopped) pauses danmaku even in multi-window.
        assertFalse(
            shouldRunLiveDanmakuRenderWork(
                pageActive = true,
                lifecycleState = Lifecycle.State.CREATED,
                isInPipMode = false,
                inMultiWindowPlayback = true,
            )
        )
    }

    @Test
    fun liveDanmakuDisplayAreaRestrictsLineCountAndBottomMargin() {
        val settings = DanmakuSettings(fontScale = 1.0f, lineHeight = 1.2f)
        val quarter = resolveLiveDanmakuRenderConfig(
            danmakuSettings = settings,
            displayArea = 0.25f,
            isFullscreen = true,
            density = 3f,
            viewportWidthPx = 2400,
            viewportHeightPx = 1080,
        )
        val half = resolveLiveDanmakuRenderConfig(
            danmakuSettings = settings,
            displayArea = 0.5f,
            isFullscreen = true,
            density = 3f,
            viewportWidthPx = 2400,
            viewportHeightPx = 1080,
        )
        val full = resolveLiveDanmakuRenderConfig(
            danmakuSettings = settings,
            displayArea = 1.0f,
            isFullscreen = true,
            density = 3f,
            viewportWidthPx = 2400,
            viewportHeightPx = 1080,
        )

        assertEquals(810f, quarter.bottomMarginPx, 0.01f)
        assertEquals(540f, half.bottomMarginPx, 0.01f)
        assertEquals(0f, full.bottomMarginPx, 0.01f)
        assertTrue(quarter.lineCount < half.lineCount)
        assertTrue(half.lineCount < full.lineCount)
        assertTrue(quarter.lineCount * quarter.lineHeightPx <= 1080f * 0.25f + quarter.lineHeightPx)
    }

    @Test
    fun emptyBatchDoesNotAppendAndTextBatchRetainsMessageOrder() {
        val appended = mutableListOf<List<String>>()
        appendLiveDanmakuBatch(emptyList<String>()) { appended.add(it) }
        appendLiveDanmakuBatch(listOf("[直播表情]", "文字")) { appended.add(it) }
        assertEquals(listOf(listOf("[直播表情]", "文字")), appended)
    }
}
