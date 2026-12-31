package com.android.purebilibili.core.ui.adaptive

import android.view.InputDevice
import android.view.MotionEvent

/**
 * Jetpack Compose 的 `Scrollable` 默认限制 `canDrag = { it.type != PointerType.Mouse }`，
 * 导致手机外接鼠标按住左键上下/左右拖动列表时无法像手指一样滑动。
 *
 * 本适配器仅在单指鼠标主键（左键）按下/拖动/抬起序列中，将 `TOOL_TYPE_MOUSE` 映射为
 * `TOOL_TYPE_FINGER`（并保留历史采样以维持惯性 fling 速度追踪），同时完全放行：
 * - 右键 / 中键 / 侧键（如播放器右键菜单）；
 * - 悬停与滚轮事件（走 `dispatchGenericMotionEvent`，不经过 `dispatchTouchEvent`）。
 */
internal class PrimaryMouseTouchGestureTracker {
    private var activePrimaryMouseGesture = false

    fun shouldRewriteToTouch(
        actionMasked: Int,
        pointerCount: Int,
        primaryToolType: Int,
        buttonState: Int,
    ): Boolean {
        if (pointerCount != 1 || primaryToolType != MotionEvent.TOOL_TYPE_MOUSE) {
            if (actionMasked == MotionEvent.ACTION_DOWN ||
                actionMasked == MotionEvent.ACTION_UP ||
                actionMasked == MotionEvent.ACTION_CANCEL
            ) {
                activePrimaryMouseGesture = false
            }
            return false
        }
        return when (actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val isPrimaryOnly = buttonState == MotionEvent.BUTTON_PRIMARY
                activePrimaryMouseGesture = isPrimaryOnly
                isPrimaryOnly
            }

            MotionEvent.ACTION_MOVE -> {
                if (!activePrimaryMouseGesture) return false
                if (buttonState != MotionEvent.BUTTON_PRIMARY) {
                    activePrimaryMouseGesture = false
                    return false
                }
                true
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                val wasActive = activePrimaryMouseGesture
                activePrimaryMouseGesture = false
                wasActive
            }

            else -> {
                activePrimaryMouseGesture = false
                false
            }
        }
    }
}

internal class PrimaryMouseTouchScrollAdapter {
    private val tracker = PrimaryMouseTouchGestureTracker()

    fun dispatch(
        event: MotionEvent,
        superDispatch: (MotionEvent) -> Boolean,
    ): Boolean {
        val shouldRewrite = tracker.shouldRewriteToTouch(
            actionMasked = event.actionMasked,
            pointerCount = event.pointerCount,
            primaryToolType = if (event.pointerCount > 0) {
                event.getToolType(0)
            } else {
                MotionEvent.TOOL_TYPE_UNKNOWN
            },
            buttonState = event.buttonState,
        )
        if (!shouldRewrite) {
            return superDispatch(event)
        }
        val rewritten = cloneAsPrimaryTouchEvent(event)
        return try {
            superDispatch(rewritten)
        } finally {
            rewritten.recycle()
        }
    }
}

internal fun cloneAsPrimaryTouchEvent(sourceEvent: MotionEvent): MotionEvent {
    val properties = arrayOf(
        MotionEvent.PointerProperties().apply {
            sourceEvent.getPointerProperties(0, this)
            toolType = MotionEvent.TOOL_TYPE_FINGER
        }
    )
    val coords = arrayOf(MotionEvent.PointerCoords())
    val historySize = sourceEvent.historySize
    if (historySize > 0) {
        sourceEvent.getHistoricalPointerCoords(0, 0, coords[0])
        val cloned = MotionEvent.obtain(
            sourceEvent.downTime,
            sourceEvent.getHistoricalEventTime(0),
            sourceEvent.action,
            1,
            properties,
            coords,
            sourceEvent.metaState,
            0,
            sourceEvent.xPrecision,
            sourceEvent.yPrecision,
            sourceEvent.deviceId,
            sourceEvent.edgeFlags,
            InputDevice.SOURCE_TOUCHSCREEN,
            sourceEvent.flags,
        )
        for (h in 1 until historySize) {
            sourceEvent.getHistoricalPointerCoords(0, h, coords[0])
            cloned.addBatch(sourceEvent.getHistoricalEventTime(h), coords, sourceEvent.metaState)
        }
        sourceEvent.getPointerCoords(0, coords[0])
        cloned.addBatch(sourceEvent.eventTime, coords, sourceEvent.metaState)
        return cloned
    }
    sourceEvent.getPointerCoords(0, coords[0])
    return MotionEvent.obtain(
        sourceEvent.downTime,
        sourceEvent.eventTime,
        sourceEvent.action,
        1,
        properties,
        coords,
        sourceEvent.metaState,
        0,
        sourceEvent.xPrecision,
        sourceEvent.yPrecision,
        sourceEvent.deviceId,
        sourceEvent.edgeFlags,
        InputDevice.SOURCE_TOUCHSCREEN,
        sourceEvent.flags,
    )
}
