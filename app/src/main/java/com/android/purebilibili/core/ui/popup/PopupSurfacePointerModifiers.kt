package com.android.purebilibili.core.ui.popup

import android.os.SystemClock
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 整面高光旁观修饰符：只在真实拖动越过手势阈值后点亮，不消费列表滚动或子控件点击。
 */
internal fun Modifier.popupDragHighlightObserver(
    opening: Boolean,
    morph: PopupMorphState,
    controller: AppGlassChoicePopupController,
    touchSlop: Float,
    scrollDrag: PopupScrollDragState,
): Modifier = if (!opening) {
    this
} else {
    this
        .pointerInput(controller, touchSlop) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var dragging = false
                controller.updateLight(morph.card.topLeft + down.position, false)
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed || event.changes.count { it.pressed } > 1) break
                        dragging = dragging || (change.position - down.position).getDistance() > touchSlop
                        controller.updateLight(morph.card.topLeft + change.position, dragging)
                    }
                } finally {
                    controller.updateLight(controller.lightPosition, false)
                }
            }
        }
        .nestedScroll(scrollDrag)
}

/**
 * 菜单手势仲裁器：统一处理交互面板嵌套拖动、长按拖选（`longPressDragSelection`）与滚动条热区避让。
 */
internal fun Modifier.popupMenuGestureArbiter(
    opening: Boolean,
    morph: PopupMorphState,
    controller: AppGlassChoicePopupController,
    interactivePanel: Boolean,
    scrollState: ScrollState,
    scrollDrag: PopupScrollDragState,
    longPressDragSelection: Boolean,
    touchSlop: Float,
): Modifier = if (!opening) {
    this
} else {
    this.pointerInput(controller, interactivePanel, scrollDrag, longPressDragSelection) {
        if (interactivePanel) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                scrollDrag.begin(
                    position = morph.card.topLeft + down.position,
                    panelBounds = morph.card,
                    interactive = true,
                    feedbackStarted = false,
                )
                var released = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            released = true
                            break
                        }
                        if (event.changes.count { it.pressed } > 1) break
                        scrollDrag.move(morph.card.topLeft + change.position)
                    }
                } finally {
                    scrollDrag.end(cancelled = !released)
                    controller.cancelPress()
                }
            }
            return@pointerInput
        }
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // 滚动条独立接管右侧窄区域，避免拖动时触发菜单项或整块玻璃形变。
            if (scrollState.maxValue in 1 until Int.MAX_VALUE &&
                down.position.x >= size.width - 24.dp.toPx()
            ) return@awaitEachGesture
            down.consume()
            if (!controller.beginPress(
                    morph.card.topLeft + down.position,
                    allowGrowth = scrollState.maxValue <= 0,
                )
            ) return@awaitEachGesture
            var released = false
            val scrollable = scrollState.maxValue > 0
            var waitingForHold = scrollable && longPressDragSelection
            var selecting = !scrollable
            val holdDeadline = down.uptimeMillis + viewConfiguration.longPressTimeoutMillis
            if (scrollable) {
                scrollDrag.begin(
                    position = morph.card.topLeft + down.position,
                    panelBounds = morph.card,
                    interactive = false,
                    feedbackStarted = true,
                )
            }
            try {
                while (true) {
                    val event = if (waitingForHold) {
                        val remaining = holdDeadline - SystemClock.uptimeMillis()
                        if (remaining > 0L) withTimeoutOrNull(remaining) {
                            awaitPointerEvent(PointerEventPass.Initial)
                        } else null
                    } else awaitPointerEvent(PointerEventPass.Initial)
                    if (event == null) {
                        waitingForHold = false
                        if (scrollDrag.canSelect) {
                            scrollDrag.end(cancelled = true)
                            selecting = true
                        }
                        continue
                    }
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null) break
                    if (event.changes.any { it.id != down.id && it.pressed }) {
                        event.changes.forEach { it.consume() }
                        waitingForHold = false
                        scrollDrag.end(cancelled = true)
                        controller.cancelPress()
                        continue
                    }
                    val position = morph.card.topLeft + change.position
                    if (!change.pressed) {
                        released = true
                        change.consume()
                        controller.releasePress(position)
                        break
                    }
                    if (waitingForHold && (change.position - down.position).getDistance() > touchSlop) {
                        waitingForHold = false
                    }
                    if (selecting) change.consume()
                    val finalEvent = awaitPointerEvent(PointerEventPass.Final)
                    val finalChange = finalEvent.changes.firstOrNull { it.id == down.id }
                    if (finalChange == null) break
                    if (selecting) controller.movePress(position)
                    else scrollDrag.move(morph.card.topLeft + finalChange.position)
                }
            } finally {
                scrollDrag.end(cancelled = !released)
                controller.cancelPress()
            }
        }
    }
}
