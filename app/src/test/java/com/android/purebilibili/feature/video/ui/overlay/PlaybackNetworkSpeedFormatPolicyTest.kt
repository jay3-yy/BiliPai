package com.android.purebilibili.feature.video.ui.overlay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlaybackNetworkSpeedFormatPolicyTest {

    @Test
    fun `unknown speed has no loading label`() {
        assertNull(formatPlaybackNetworkSpeed(null))
        assertNull(formatPlaybackNetworkSpeed(0L))
    }

    @Test
    fun `slow media loads use kilobytes per second`() {
        assertEquals("64 KB/s", formatPlaybackNetworkSpeed(64L * 1024L))
        assertEquals("5.0 KB/s", formatPlaybackNetworkSpeed(5L * 1024L))
    }

    @Test
    fun `media load speed is shown in megabytes per second`() {
        assertEquals("1.5 MB/s", formatPlaybackNetworkSpeed(1_572_864L))
    }

    @Test
    fun `player loading text keeps inline speed and falls back to zero`() {
        assertEquals("正在缓冲... 0.00 KB/s", formatPlayerLoadingText("正在缓冲", null))
        assertEquals("正在缓冲... 0.00 KB/s", formatPlayerLoadingText("正在缓冲...", 0L))
        assertEquals("正在加载... 64 KB/s", formatPlayerLoadingText("正在加载", 64L * 1024L))
        assertEquals("正在加载… 1.5 MB/s", formatPlayerLoadingText("正在加载…", 1_572_864L))
    }
}
