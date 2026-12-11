package com.android.purebilibili.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/** Null outside the home feed: other lists retain their existing page-level policy. */
internal val LocalHomeCardCoverLoadingAllowed = androidx.compose.runtime.compositionLocalOf<Boolean?> { null }

internal const val HOME_CARD_AUXILIARY_WORK_SETTLE_MS = 180L

/** Visible covers resume immediately; optional work waits for a quiet page. */
@Composable
internal fun rememberHomeCardAuxiliaryWorkAllowed(
    pageActive: Boolean,
    isScrolling: Boolean,
    visualWorkActive: Boolean = true,
): Boolean {
    val workActive = pageActive && visualWorkActive
    // New motion invalidates readiness synchronously, before effects are cancelled.
    // A subsequent idle period always gets its own cancellable settling window.
    var ready by remember(workActive, isScrolling) { mutableStateOf(false) }
    LaunchedEffect(workActive, isScrolling) {
        if (workActive && !isScrolling) {
            delay(HOME_CARD_AUXILIARY_WORK_SETTLE_MS)
            ready = true
        }
    }
    return workActive && !isScrolling && ready
}

/**
 * Deferred State variant of [rememberHomeCardAuxiliaryWorkAllowed]: reads [isScrollingProvider]
 * only inside [snapshotFlow] and [derivedStateOf] so scroll start/stop and settle transitions
 * do not recompose the hosting page or card slots.
 */
@Composable
internal fun rememberHomeCardAuxiliaryWorkAllowedState(
    pageActive: Boolean,
    isScrollingProvider: () -> Boolean,
    visualWorkActive: Boolean = true,
): State<Boolean> {
    val workActive = pageActive && visualWorkActive
    val latestScrollingProvider = rememberUpdatedState(isScrollingProvider)
    val settledState = remember { mutableStateOf(false) }
    LaunchedEffect(workActive) {
        settledState.value = false
        if (!workActive) return@LaunchedEffect
        snapshotFlow { latestScrollingProvider.value() }
            .distinctUntilChanged()
            .collectLatest { scrolling ->
                settledState.value = false
                if (!scrolling) {
                    delay(HOME_CARD_AUXILIARY_WORK_SETTLE_MS)
                    settledState.value = true
                }
            }
    }
    return remember(workActive) {
        derivedStateOf { workActive && !latestScrollingProvider.value() && settledState.value }
    }
}

/** 普通封面请求仅覆盖可见范围；离屏封面由可取消的串行预加载入口处理。 */
internal fun resolveHomeCoverLoadRange(
    firstVisibleVideoIndex: Int?,
    lastVisibleVideoIndex: Int?,
    itemCount: Int,
): IntRange? {
    val first = firstVisibleVideoIndex ?: return null
    val last = lastVisibleVideoIndex ?: return null
    if (itemCount <= 0 || first !in 0 until itemCount || last !in first until itemCount) return null
    return first..last
}
