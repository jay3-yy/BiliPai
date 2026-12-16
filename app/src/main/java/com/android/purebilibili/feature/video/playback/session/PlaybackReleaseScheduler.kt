package com.android.purebilibili.feature.video.playback.session

import android.os.Handler
import android.os.Looper
import android.os.MessageQueue
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.annotation.MainThread

internal const val RELEASE_QUIET_WINDOW_MS = 120L
internal const val MAX_RELEASE_DELAY_MS = 600L
internal const val MAX_BUSY_RELEASE_DELAY_MS = 1500L

internal fun resolvePlaybackReleaseNextDelayMs(
    elapsedSinceStartMs: Long,
    elapsedSinceLastDrawMs: Long,
    interactionBusy: Boolean,
    quietWindowMs: Long = RELEASE_QUIET_WINDOW_MS,
    maxIdleDelayMs: Long = MAX_RELEASE_DELAY_MS,
    maxBusyDelayMs: Long = MAX_BUSY_RELEASE_DELAY_MS,
): Long {
    val ceilingMs = if (interactionBusy) maxBusyDelayMs else maxIdleDelayMs
    val remainingToCeiling = ceilingMs - elapsedSinceStartMs
    if (remainingToCeiling <= 0L) return 0L
    if (interactionBusy) return minOf(quietWindowMs, remainingToCeiling)
    val remainingQuiet = quietWindowMs - elapsedSinceLastDrawMs
    if (remainingQuiet > 0L) return minOf(remainingQuiet, remainingToCeiling)
    return 0L
}

/** Give the destination time to draw and settle before blocking the player's application looper. */
@MainThread
internal fun schedulePlaybackRelease(
    windowView: View?,
    isInteractionBusy: () -> Boolean = { false },
    release: () -> Unit,
) {
    val observer = windowView?.takeIf { it.isAttachedToWindow }?.viewTreeObserver
    PendingPlaybackRelease(observer, isInteractionBusy, release).start()
}

private class PendingPlaybackRelease(
    private val observer: ViewTreeObserver?,
    private val isInteractionBusy: () -> Boolean,
    private val release: () -> Unit,
) : MessageQueue.IdleHandler, ViewTreeObserver.OnDrawListener {
    private val looper = Looper.getMainLooper()
    private val handler = Handler(looper)
    private val queue = looper.queue
    private val startedAtMs = SystemClock.uptimeMillis()
    private var lastDrawAtMs = startedAtMs
    private var finished = false
    private var requestIdleScheduled = false
    private val requestIdle = Runnable {
        requestIdleScheduled = false
        if (!finished) {
            queue.removeIdleHandler(this)
            queue.addIdleHandler(this)
        }
    }
    private val deadline = Runnable { onDeadlineReached() }

    fun start() {
        if (observer?.isAlive == true) observer.addOnDrawListener(this)
        postRequestIdle(RELEASE_QUIET_WINDOW_MS)
        handler.postDelayed(deadline, MAX_RELEASE_DELAY_MS)
    }

    override fun onDraw() {
        lastDrawAtMs = SystemClock.uptimeMillis()
    }

    override fun queueIdle(): Boolean {
        if (finished) return false
        val now = SystemClock.uptimeMillis()
        val delayMs = resolvePlaybackReleaseNextDelayMs(
            elapsedSinceStartMs = now - startedAtMs,
            elapsedSinceLastDrawMs = now - lastDrawAtMs,
            interactionBusy = isInteractionBusy(),
        )
        if (delayMs > 0L) {
            postRequestIdle(delayMs)
        } else {
            finish()
        }
        return false
    }

    private fun postRequestIdle(delayMs: Long) {
        if (finished) return
        handler.removeCallbacks(requestIdle)
        requestIdleScheduled = true
        handler.postDelayed(requestIdle, delayMs)
    }

    private fun onDeadlineReached() {
        if (finished) return
        val elapsedMs = SystemClock.uptimeMillis() - startedAtMs
        val remainingBusyMs = MAX_BUSY_RELEASE_DELAY_MS - elapsedMs
        if (isInteractionBusy() && remainingBusyMs > 0L) {
            handler.postDelayed(deadline, remainingBusyMs)
            if (!requestIdleScheduled) {
                postRequestIdle(minOf(RELEASE_QUIET_WINDOW_MS, remainingBusyMs))
            }
        } else {
            finish()
        }
    }

    private fun finish() {
        if (finished) return
        finished = true
        requestIdleScheduled = false
        handler.removeCallbacks(requestIdle)
        handler.removeCallbacks(deadline)
        queue.removeIdleHandler(this)
        if (observer?.isAlive == true) observer.removeOnDrawListener(this)
        release()
    }
}
