package com.android.purebilibili.feature.video.danmaku

/**
 * Hit testing is performed synchronously from the window input path against currently active
 * on-screen items (not the entire cached timeline window). Keep the active count bounded so
 * a pathological burst cannot hold the main thread while scanning render lines.
 */
private const val MAX_SYNCHRONOUS_DANMAKU_CLICK_ITEMS = 8_000

internal fun shouldPerformDanmakuClickHitTest(activeItemCount: Int): Boolean =
    activeItemCount in 0..MAX_SYNCHRONOUS_DANMAKU_CLICK_ITEMS
