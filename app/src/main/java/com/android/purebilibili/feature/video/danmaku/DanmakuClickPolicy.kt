package com.android.purebilibili.feature.video.danmaku

/**
 * Hit testing is performed synchronously from the window input path. Keep it bounded when a
 * long video has accumulated an unusually large visible danmaku window, so a tap cannot hold
 * the main thread while the renderer searches its item list.
 */
private const val MAX_SYNCHRONOUS_DANMAKU_CLICK_ITEMS = 8_000

internal fun shouldPerformDanmakuClickHitTest(visibleItemCount: Int): Boolean =
    visibleItemCount in 0..MAX_SYNCHRONOUS_DANMAKU_CLICK_ITEMS
