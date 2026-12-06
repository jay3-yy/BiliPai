package com.android.purebilibili.feature.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.common.HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER
import com.android.purebilibili.core.ui.common.PagerGestureDirection
import com.android.purebilibili.core.ui.common.resolveVerticalPriorityPagerGestureDirection

internal fun Modifier.homeHeroCarouselDrawerGesture(
    pagerState: PagerState,
    onBackwardSwipe: (() -> Boolean)?,
): Modifier {
    if (onBackwardSwipe == null) return this
    return composed {
        val openDrawer = rememberUpdatedState(onBackwardSwipe)
        val backwardSign = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
        pointerInput(pagerState, backwardSign) {
            val touchSlop = viewConfiguration.touchSlop
            val openDistance = touchSlop + 16.dp.toPx()
            awaitEachGesture gesture@{
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (pagerState.canScrollBackward) return@gesture

                // The outer home pager yields to the carousel for this whole pointer sequence.
                var drag = Offset.Zero
                var horizontal = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: return@gesture
                    if (!change.pressed || change.isConsumed || event.changes.count { it.pressed } > 1) return@gesture
                    drag += change.positionChange()
                    val backwardDistance = drag.x * backwardSign
                    if (!horizontal) {
                        when (resolveVerticalPriorityPagerGestureDirection(
                            totalX = drag.x,
                            totalY = drag.y,
                            touchSlop = touchSlop,
                            horizontalLockSlopMultiplier = HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER,
                        )) {
                            PagerGestureDirection.UNDECIDED -> continue
                            PagerGestureDirection.VERTICAL -> return@gesture
                            PagerGestureDirection.HORIZONTAL -> {
                                if (backwardDistance <= 0f) return@gesture
                                horizontal = true
                            }
                        }
                    }
                    if (backwardDistance >= openDistance) {
                        if (pagerState.canScrollBackward || !openDrawer.value()) return@gesture
                        change.consume()
                        break
                    }
                }
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
            }
        }
    }
}
