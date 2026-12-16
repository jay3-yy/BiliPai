package com.android.purebilibili.navigation3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import kotlinx.coroutines.awaitCancellation
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope

/** 预测返回只锁住页面状态，不录制或替换整页像素。 */
internal val LocalVideoDetailPredictiveBackFrozen = compositionLocalOf { false }

internal fun shouldFreezeVideoDetailPredictiveBack(key: BiliPaiNavKey): Boolean =
    key is BiliPaiNavKey.VideoDetail || key is BiliPaiNavKey.BangumiPlayer

internal fun shouldLatchVideoDetailPredictiveBackFreeze(
    gestureActive: Boolean,
    transitionRunning: Boolean,
    wasLatched: Boolean,
): Boolean = gestureActive || (transitionRunning && wasLatched)

private class VideoDetailPredictiveBackFreezeSession {
    var latched: Boolean = false
}

@Composable
internal fun FreezeScrollableDuringPredictiveBack(state: ScrollableState) {
    val frozen = LocalVideoDetailPredictiveBackFrozen.current
    LaunchedEffect(frozen, state) {
        if (frozen) {
            state.scroll(MutatePriority.PreventUserInput) { awaitCancellation() }
        }
    }
}

@Composable
internal fun VideoDetailPredictiveBackFreezeHost(
    enabled: Boolean,
    scope: NavTransitionScope,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        Box(modifier = modifier) { content() }
        return
    }
    val session = remember(scope) { VideoDetailPredictiveBackFreezeSession() }
    val gestureActive by remember(scope) {
        derivedStateOf(structuralEqualityPolicy()) { scope.gesture != null }
    }
    val freeze = shouldLatchVideoDetailPredictiveBackFreeze(
        gestureActive = gestureActive,
        transitionRunning = scope.isRunning,
        wasLatched = session.latched,
    )
    session.latched = freeze
    CompositionLocalProvider(LocalVideoDetailPredictiveBackFrozen provides freeze) {
        Box(modifier = modifier) {
            content()
        }
    }
}
