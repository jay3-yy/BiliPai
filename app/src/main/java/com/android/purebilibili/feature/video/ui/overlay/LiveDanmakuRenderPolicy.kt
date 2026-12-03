package com.android.purebilibili.feature.video.ui.overlay

import androidx.lifecycle.Lifecycle

internal fun shouldKeepLiveDanmakuActiveInMultiWindow(
    pageActive: Boolean,
    lifecycleState: Lifecycle.State,
    inMultiWindowPlayback: Boolean,
): Boolean = pageActive && inMultiWindowPlayback && lifecycleState.isAtLeast(Lifecycle.State.STARTED)

internal inline fun <T> appendLiveDanmakuBatch(
    batch: List<T>,
    append: (List<T>) -> Unit
) {
    if (batch.isNotEmpty()) append(batch)
}
