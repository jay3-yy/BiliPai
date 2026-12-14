package com.android.purebilibili.feature.home

import android.os.SystemClock
import androidx.compose.animation.core.animate as animateOffset
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.ui.shouldDismissStatusPillOnSwipeUp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class SleepReminderMotion {
    var pressed by mutableStateOf(false)
    var offsetY by mutableFloatStateOf(0f)
}

/** The timeout and ring use the same foreground time, independent of animation duration scale. */
@Composable
internal fun rememberSleepReminderCountdown(
    active: Boolean,
    motion: SleepReminderMotion,
    onTimeout: () -> Unit,
): State<Float>? {
    val timeout = LocalAccessibilityManager.current?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = SLEEP_REMINDER_AUTO_DISMISS_DELAY_MS,
        containsText = true,
        containsControls = true,
    ) ?: SLEEP_REMINDER_AUTO_DISMISS_DELAY_MS
    val animate = LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
    val visible = rememberVisualWorkActive()
    val running = active && visible && !motion.pressed && timeout != Long.MAX_VALUE
    val latestTimeout by rememberUpdatedState(onTimeout)
    var elapsed by rememberSaveable { mutableLongStateOf(0L) }
    val progress = remember(timeout) { mutableFloatStateOf(sleepReminderRemainingFraction(elapsed, timeout)) }
    LaunchedEffect(running, timeout, animate) {
        if (!running) return@LaunchedEffect
        val start = SystemClock.uptimeMillis()
        val previous = elapsed
        try {
            while (elapsed < timeout) {
                if (animate) withFrameNanos { } else delay(timeout - elapsed)
                elapsed = previous + (SystemClock.uptimeMillis() - start)
                progress.floatValue = sleepReminderRemainingFraction(elapsed, timeout)
            }
            if (!motion.pressed) latestTimeout()
        } finally {
            elapsed = previous + (SystemClock.uptimeMillis() - start)
        }
    }
    return progress.takeIf { animate && timeout != Long.MAX_VALUE }
}

internal fun Modifier.sleepReminderCountdownRing(progress: State<Float>?, color: Color): Modifier {
    if (progress == null) return this
    return drawBehind {
        val stroke = 1.5.dp.toPx()
        val diameter = size.minDimension - 5.dp.toPx()
        if (diameter <= 0f) return@drawBehind
        drawCircle(color.copy(alpha = 0.18f), radius = diameter / 2f, style = Stroke(stroke))
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * progress.value,
            useCenter = false,
            topLeft = center - androidx.compose.ui.geometry.Offset(diameter / 2f, diameter / 2f),
            size = androidx.compose.ui.geometry.Size(diameter, diameter),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
internal fun Modifier.sleepReminderSwipeUp(
    motion: SleepReminderMotion,
    onDismiss: () -> Unit,
): Modifier {
    val latestDismiss by rememberUpdatedState(onDismiss)
    val animate = LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current
    val spring = AppMotionTokens.spatialStandardSpec<Float>()
    return pointerInput(motion) {
        // Observe presses without consuming the settings, dark-mode or close button taps.
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            motion.pressed = true
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                } while (event.changes.any { it.pressed })
            } finally {
                motion.pressed = false
            }
        }
    }.pointerInput(motion, animate, spring) {
        val threshold = 28.dp.toPx()
        val velocity = VelocityTracker()
        coroutineScope {
            var rebound: Job? = null
            fun returnToRest() {
                if (!animate) motion.offsetY = 0f
                else rebound = launch {
                    animateOffset(motion.offsetY, 0f, animationSpec = spring) { value, _ ->
                        motion.offsetY = value.coerceAtMost(0f)
                    }
                }
            }
            detectVerticalDragGestures(
                onDragStart = {
                    rebound?.cancel()
                    velocity.resetTracking()
                },
                onVerticalDrag = { change, delta ->
                    change.consume()
                    velocity.addPosition(change.uptimeMillis, change.position)
                    motion.offsetY = (motion.offsetY + delta).coerceIn(-threshold * 2f, 0f)
                },
                onDragCancel = { returnToRest() },
                onDragEnd = {
                    if (shouldDismissStatusPillOnSwipeUp(motion.offsetY, velocity.calculateVelocity().y, threshold)) {
                        latestDismiss()
                    } else returnToRest()
                },
            )
        }
    }.graphicsLayer { translationY = motion.offsetY }
}
