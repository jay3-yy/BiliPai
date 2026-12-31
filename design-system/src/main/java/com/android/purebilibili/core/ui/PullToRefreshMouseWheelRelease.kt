package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest

/**
 * 鼠标滚轮 / 触控板双指滚动在列表顶部上滑时，Compose 只会派发 `onPostScroll` 拉出刷新指示器，
 * 但不会像手指抬起那样派发 `onPreFling` 松手事件，导致指示器长期停留在下拉态既不刷新也不回弹。
 *
 * 本状态机仅在检测到无按压的 `PointerEventType.Scroll` 后激活：
 * - 滚轮持续滚动或平滑滚轮动画仍在派发向上超滚 `onPostScroll` 时重置静默计时；
 * - 静默满 [MOUSE_WHEEL_PULL_RELEASE_DELAY_MS] 且无指针按下、容器仍处于拉出态时，
 *   通过内层 [NestedScrollDispatcher] 补发一次 `Velocity.Zero` 的 `dispatchPreFling/PostFling`，
 *   交由 Material3 / Miuix 原生松手逻辑自行判断“达到阈值则触发刷新，未达阈值则平滑回弹”。
 */
internal class PullToRefreshMouseWheelReleaseState {
    var hasPressedPointer: Boolean = false
        private set

    var wheelScrollActive: Boolean = false
        private set

    var releaseGeneration: Int = 0
        private set

    internal val releaseSignals = MutableSharedFlow<Int>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    fun onPointerEvent(
        eventType: PointerEventType,
        anyPressed: Boolean,
    ) {
        hasPressedPointer = anyPressed
        if (anyPressed) {
            // 手指或鼠标左键按住拖动期间由真实抬手触发 onPreFling，不介入自动松手。
            wheelScrollActive = false
            return
        }
        if (eventType == PointerEventType.Scroll) {
            wheelScrollActive = true
            releaseGeneration++
            releaseSignals.tryEmit(releaseGeneration)
        }
    }

    fun onPullPostScroll(
        availableY: Float,
        source: NestedScrollSource,
    ) {
        if (wheelScrollActive &&
            !hasPressedPointer &&
            source == NestedScrollSource.UserInput &&
            availableY > 0f
        ) {
            releaseGeneration++
            releaseSignals.tryEmit(releaseGeneration)
        }
    }

    fun shouldDispatchRelease(
        enabled: Boolean,
        isRefreshing: Boolean,
        isPulled: Boolean,
    ): Boolean = wheelScrollActive && enabled && !isRefreshing && !hasPressedPointer && isPulled

    fun consumeRelease() {
        wheelScrollActive = false
    }

    companion object {
        const val MOUSE_WHEEL_PULL_RELEASE_DELAY_MS = 200L
    }
}

@Composable
internal fun rememberPullToRefreshMouseWheelReleaseModifier(
    enabled: Boolean,
    isRefreshing: Boolean,
    isPulled: () -> Boolean,
): Modifier {
    val tracker = remember { PullToRefreshMouseWheelReleaseState() }
    val dispatcher = remember { NestedScrollDispatcher() }
    val latestEnabled by rememberUpdatedState(enabled)
    val latestIsRefreshing by rememberUpdatedState(isRefreshing)
    val latestIsPulled by rememberUpdatedState(isPulled)
    val connection = remember(tracker) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                tracker.onPullPostScroll(availableY = available.y, source = source)
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(tracker, dispatcher) {
        tracker.releaseSignals.collectLatest {
            if (!tracker.wheelScrollActive) return@collectLatest
            if (!latestEnabled || latestIsRefreshing) {
                tracker.consumeRelease()
                return@collectLatest
            }
            delay(PullToRefreshMouseWheelReleaseState.MOUSE_WHEEL_PULL_RELEASE_DELAY_MS)
            if (tracker.shouldDispatchRelease(
                    enabled = latestEnabled,
                    isRefreshing = latestIsRefreshing,
                    isPulled = latestIsPulled(),
                )
            ) {
                tracker.consumeRelease()
                val preConsumed = dispatcher.dispatchPreFling(Velocity.Zero)
                dispatcher.dispatchPostFling(preConsumed, Velocity.Zero - preConsumed)
            } else if (!tracker.hasPressedPointer && !latestIsPulled()) {
                tracker.consumeRelease()
            }
        }
    }

    return remember(tracker, connection, dispatcher) {
        Modifier
            .nestedScroll(connection = connection, dispatcher = dispatcher)
            .pointerInput(tracker) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val anyPressed = event.changes.any { it.pressed }
                        if (!anyPressed &&
                            event.type == PointerEventType.Scroll &&
                            !latestIsPulled() &&
                            event.changes.all { it.scrollDelta.y >= 0f }
                        ) {
                            continue
                        }
                        tracker.onPointerEvent(
                            eventType = event.type,
                            anyPressed = anyPressed,
                        )
                    }
                }
            }
    }
}
