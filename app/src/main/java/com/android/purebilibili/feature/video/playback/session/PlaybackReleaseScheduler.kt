package com.android.purebilibili.feature.video.playback.session

import android.os.Handler
import android.os.Looper
import android.os.MessageQueue
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.annotation.MainThread

private const val RELEASE_QUIET_WINDOW_MS = 64L
private const val MAX_RELEASE_DELAY_MS = 500L

/** Give the destination time to draw and settle before blocking the player's application looper. */
@MainThread
internal fun schedulePlaybackRelease(windowView: View?, release: () -> Unit) {
    val observer = windowView?.takeIf { it.isAttachedToWindow }?.viewTreeObserver
    PendingPlaybackRelease(observer, release).start()
}

private class PendingPlaybackRelease(
    private val observer: ViewTreeObserver?,
    private val release: () -> Unit,
) : MessageQueue.IdleHandler, ViewTreeObserver.OnDrawListener {
    private val looper = Looper.getMainLooper()
    private val handler = Handler(looper)
    private val queue = looper.queue
    private var lastDrawAtMs = SystemClock.uptimeMillis()
    private val requestIdle = Runnable { queue.addIdleHandler(this) }
    private val deadline = Runnable { finish() }

    fun start() {
        if (observer?.isAlive == true) observer.addOnDrawListener(this)
        handler.postDelayed(requestIdle, RELEASE_QUIET_WINDOW_MS)
        handler.postDelayed(deadline, MAX_RELEASE_DELAY_MS)
    }

    override fun onDraw() {
        lastDrawAtMs = SystemClock.uptimeMillis()
    }

    override fun queueIdle(): Boolean {
        val remainingMs = lastDrawAtMs + RELEASE_QUIET_WINDOW_MS - SystemClock.uptimeMillis()
        if (remainingMs > 0) handler.postDelayed(requestIdle, remainingMs)
        else finish()
        return false
    }

    private fun finish() {
        handler.removeCallbacks(requestIdle)
        handler.removeCallbacks(deadline)
        queue.removeIdleHandler(this)
        if (observer?.isAlive == true) observer.removeOnDrawListener(this)
        release()
    }
}
