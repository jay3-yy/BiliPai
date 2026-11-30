package com.android.purebilibili.core.performance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** 观察子列表和 Pager 已消费的真实位移，不消费手势、不读逐帧 Compose 状态。 */
@Composable
internal fun Modifier.performanceCaptureScroll(): Modifier {
    val windowOwner = LocalView.current.rootView
    val observer = remember(windowOwner) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed != Offset.Zero) {
                    PerformanceCapture.onScroll(windowOwner, vertical = consumed.y != 0f)
                }
                return Offset.Zero
            }
        }
    }
    return nestedScroll(observer)
}

@Composable
internal fun TrackPerformanceHomeInteraction(signal: PerformanceHomeSignal, isActive: () -> Boolean) {
    val windowOwner = LocalView.current.rootView
    val latestIsActive by rememberUpdatedState(isActive)
    LaunchedEffect(windowOwner, signal) {
        PerformanceCapture.interactionTimelines
            .map { it[windowOwner] }
            .distinctUntilChanged()
            .collectLatest { timeline ->
                if (timeline == null) return@collectLatest
                try {
                    snapshotFlow { latestIsActive() }.collect { active ->
                        timeline.homeInteraction(signal, active, System.nanoTime())
                    }
                } finally {
                    timeline.homeInteraction(signal, false, System.nanoTime())
                }
            }
    }
}
