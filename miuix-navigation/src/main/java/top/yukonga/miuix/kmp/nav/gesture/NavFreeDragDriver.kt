// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package top.yukonga.miuix.kmp.nav.gesture

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Navigation-owned 2D free-drag back driver exposed to the current top entry.
 *
 * Allows an in-page recognizer (such as VideoDetail's 360° omnidirectional return drag) to drive
 * the exact same `animatedTop`, `NavGesture`, and `NavSettle` lifecycle as system predictive back
 * without introducing a second competing animation driver.
 */
@Stable
interface NavFreeDragDriver {
    /** Starts a free-drag session and acquires driver ownership; returns null when root or invalid. */
    fun begin(initialTouchX: Float, initialTouchY: Float): Long?

    /** Updates finger progress and 2D screen-space coordinates + instantaneous velocity (px/s). */
    fun update(
        sessionId: Long,
        progress: Float,
        touchX: Float,
        touchY: Float,
        initialTouchX: Float,
        initialTouchY: Float,
        velocityX: Float,
        velocityY: Float,
    )

    /** Commits back navigation, freezing the release pose and velocity for the commit settle. */
    fun commit(
        sessionId: Long,
        progress: Float,
        touchX: Float,
        touchY: Float,
        initialTouchX: Float,
        initialTouchY: Float,
        progressVelocity: Float,
        velocityX: Float,
        velocityY: Float,
    )

    /** Cancels the free-drag session and springs back to rest from the frozen release pose. */
    fun cancel(
        sessionId: Long,
        touchX: Float,
        touchY: Float,
        initialTouchX: Float,
        initialTouchY: Float,
        velocityX: Float,
        velocityY: Float,
    )
}

/** Provides the enclosing [NavDisplay]'s [NavFreeDragDriver] to entry hosts. */
val LocalNavFreeDragDriver = staticCompositionLocalOf<NavFreeDragDriver?> { null }
