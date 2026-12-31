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
internal enum class PrimaryMouseRewriteAction {
    PASS_THROUGH,
    REWRITE,
    CANCEL_SYNTHETIC_AND_PASS_THROUGH,
}

internal class PrimaryMouseTouchGestureTracker {
    private var activePrimaryMouseGesture = false

    fun resolveAction(
        actionMasked: Int,
        pointerCount: Int,
        primaryToolType: Int,
        buttonState: Int,
        allowRewrite: Boolean = true,
    ): PrimaryMouseRewriteAction {
        if (!allowRewrite || pointerCount != 1 || primaryToolType != MotionEvent.TOOL_TYPE_MOUSE) {
            val wasActive = activePrimaryMouseGesture
            activePrimaryMouseGesture = false
            return if (wasActive) {
                PrimaryMouseRewriteAction.CANCEL_SYNTHETIC_AND_PASS_THROUGH
            } else {
                PrimaryMouseRewriteAction.PASS_THROUGH
            }
        }
        return when (actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val isPrimaryOnly = buttonState == MotionEvent.BUTTON_PRIMARY
                activePrimaryMouseGesture = isPrimaryOnly
                if (isPrimaryOnly) PrimaryMouseRewriteAction.REWRITE else PrimaryMouseRewriteAction.PASS_THROUGH
            }

            MotionEvent.ACTION_MOVE -> {
                if (!activePrimaryMouseGesture) return PrimaryMouseRewriteAction.PASS_THROUGH
                if (buttonState != MotionEvent.BUTTON_PRIMARY) {
                    activePrimaryMouseGesture = false
                    return PrimaryMouseRewriteAction.CANCEL_SYNTHETIC_AND_PASS_THROUGH
                }
                PrimaryMouseRewriteAction.REWRITE
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                val wasActive = activePrimaryMouseGesture
                activePrimaryMouseGesture = false
                if (wasActive) PrimaryMouseRewriteAction.REWRITE else PrimaryMouseRewriteAction.PASS_THROUGH
            }

            else -> {
                val wasActive = activePrimaryMouseGesture
                activePrimaryMouseGesture = false
                if (wasActive) {
                    PrimaryMouseRewriteAction.CANCEL_SYNTHETIC_AND_PASS_THROUGH
                } else {
                    PrimaryMouseRewriteAction.PASS_THROUGH
                }
            }
        }
    }

    fun shouldRewriteToTouch(
        actionMasked: Int,
        pointerCount: Int,
        primaryToolType: Int,
        buttonState: Int,
    ): Boolean = resolveAction(
        actionMasked = actionMasked,
        pointerCount = pointerCount,
        primaryToolType = primaryToolType,
        buttonState = buttonState,
    ) == PrimaryMouseRewriteAction.REWRITE
}

internal class PrimaryMouseTouchScrollAdapter {
    private val tracker = PrimaryMouseTouchGestureTracker()

    fun dispatch(
        event: MotionEvent,
        allowRewrite: Boolean = true,
        superDispatch: (MotionEvent) -> Boolean,
    ): Boolean {
        val action = tracker.resolveAction(
            actionMasked = event.actionMasked,
            pointerCount = event.pointerCount,
            primaryToolType = if (event.pointerCount > 0) {
                event.getToolType(0)
            } else {
                MotionEvent.TOOL_TYPE_UNKNOWN
            },
            buttonState = event.buttonState,
            allowRewrite = allowRewrite,
        )
        return when (action) {
            PrimaryMouseRewriteAction.PASS_THROUGH -> superDispatch(event)
            PrimaryMouseRewriteAction.CANCEL_SYNTHETIC_AND_PASS_THROUGH -> {
                val cancelEvent = cloneAsPrimaryTouchEvent(event, overrideAction = MotionEvent.ACTION_CANCEL)
                try {
                    superDispatch(cancelEvent)
                } finally {
                    cancelEvent.recycle()
                }
                superDispatch(event)
            }
            PrimaryMouseRewriteAction.REWRITE -> {
                val rewritten = cloneAsPrimaryTouchEvent(event)
                try {
                    superDispatch(rewritten)
                } finally {
                    rewritten.recycle()
                }
            }
        }
    }
}

internal fun cloneAsPrimaryTouchEvent(
    sourceEvent: MotionEvent,
    overrideAction: Int = sourceEvent.action,
): MotionEvent {
    val properties = arrayOf(
        MotionEvent.PointerProperties().apply {
            sourceEvent.getPointerProperties(0, this)
            toolType = MotionEvent.TOOL_TYPE_FINGER
        }
    )
    val coords = arrayOf(MotionEvent.PointerCoords())
    val historySize = if (overrideAction == MotionEvent.ACTION_CANCEL) 0 else sourceEvent.historySize
    if (historySize > 0) {
        sourceEvent.getHistoricalPointerCoords(0, 0, coords[0])
        val cloned = MotionEvent.obtain(
            sourceEvent.downTime,
            sourceEvent.getHistoricalEventTime(0),
            overrideAction,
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
        overrideAction,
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
