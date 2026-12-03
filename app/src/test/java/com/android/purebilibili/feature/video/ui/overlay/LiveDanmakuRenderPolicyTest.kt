package com.android.purebilibili.feature.video.ui.overlay

import androidx.lifecycle.Lifecycle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
    fun emptyBatchDoesNotAppendAndTextBatchRetainsMessageOrder() {
        val appended = mutableListOf<List<String>>()
        appendLiveDanmakuBatch(emptyList<String>()) { appended.add(it) }
        appendLiveDanmakuBatch(listOf("[直播表情]", "文字")) { appended.add(it) }
        assertEquals(listOf(listOf("[直播表情]", "文字")), appended)
    }
}
