package com.android.purebilibili.feature.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.common.HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER
import com.android.purebilibili.core.ui.common.PAGER_RELEASE_MIN_FLING_VELOCITY_DP
import com.android.purebilibili.core.ui.common.PagerGestureDirection
import com.android.purebilibili.core.ui.common.resolveVerticalPriorityPagerGestureDirection

/** Observe direction without consuming pointer events. Only use scroll left over at the pager boundary. */
internal fun Modifier.homeNativePagerDrawerGesture(
    canStart: () -> Boolean,
    isAtStart: () -> Boolean,
    shouldYield: () -> Boolean,
    onOpen: () -> Unit,
): Modifier = composed {
    val canStartNow by rememberUpdatedState(canStart)
    val isAtStartNow by rememberUpdatedState(isAtStart)
    val shouldYieldNow by rememberUpdatedState(shouldYield)
    val openDrawer by rememberUpdatedState(onOpen)
    val backwardSign = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    val threshold = with(LocalDensity.current) { 16.dp.toPx() }
    val minFlingVelocity = with(LocalDensity.current) { PAGER_RELEASE_MIN_FLING_VELOCITY_DP.dp.toPx() }
    val configuration = LocalViewConfiguration.current
    val baseTouchSlop = (configuration as? HomePagerViewConfiguration)?.base?.touchSlop ?: configuration.touchSlop
    val gesture = remember(backwardSign, threshold) {
        HomeDrawerEdgeDrag(backwardSign, threshold)
    }
    val connection = remember(gesture) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || !isAtStartNow() || shouldYieldNow()) return Offset.Zero
                if (!gesture.consumeRemaining(available.x)) return Offset.Zero
                openDrawer()
                return Offset(available.x, 0f)
            }
        }
    }
    nestedScroll(connection).pointerInput(gesture, baseTouchSlop, minFlingVelocity) {
        val velocityTracker = VelocityTracker()
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!canStartNow()) return@awaitEachGesture
            gesture.start()
            velocityTracker.resetTracking()
            velocityTracker.addPointerInputChange(first)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == first.id } ?: break
                    if (event.changes.count { it.pressed } > 1 || shouldYieldNow()) break
                    velocityTracker.addPointerInputChange(change)
                    if (change.changedToUpIgnoreConsumed()) {
                        val maxVelocity = viewConfiguration.maximumFlingVelocity
                        val velocity = velocityTracker.calculateVelocity(Velocity(maxVelocity, maxVelocity))
                        if (isAtStartNow() && gesture.shouldOpenOnRelease(velocity.x, minFlingVelocity)) openDrawer()
                        break
                    }
                    gesture.observe(change.positionChangeIgnoreConsumed(), baseTouchSlop)
                }
            } finally {
                gesture.finish()
            }
        }
    }
}

private class HomeDrawerEdgeDrag(
    private val backwardSign: Float,
    private val thresholdPx: Float,
) {
    private var tracking = false
    private var locked = false
    private var position = Offset.Zero
    private var remainingPx = 0f

    fun start() {
        tracking = true
        locked = false
        position = Offset.Zero
        remainingPx = 0f
    }

    fun observe(delta: Offset, touchSlop: Float) {
        if (!tracking || locked) return
        position += delta
        when (resolveVerticalPriorityPagerGestureDirection(
            position.x, position.y, touchSlop,
            horizontalLockSlopMultiplier = HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER,
        )) {
            PagerGestureDirection.UNDECIDED -> Unit
            PagerGestureDirection.VERTICAL -> finish()
            PagerGestureDirection.HORIZONTAL -> {
                locked = position.x * backwardSign > 0f
                if (!locked) finish()
            }
        }
    }

    fun consumeRemaining(horizontal: Float): Boolean {
        if (!tracking || !locked) return false
        remainingPx = (remainingPx + horizontal * backwardSign).coerceAtLeast(0f)
        if (remainingPx < thresholdPx) return false
        finish()
        return true
    }

    fun shouldOpenOnRelease(horizontalVelocity: Float, minVelocity: Float): Boolean =
        tracking && locked && remainingPx > 0f && horizontalVelocity * backwardSign >= minVelocity

    fun finish() {
        tracking = false
    }
}
