// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package top.yukonga.miuix.kmp.nav.transition

import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import top.yukonga.miuix.kmp.nav.runtime.NavDriverSpec
import top.yukonga.miuix.kmp.nav.runtime.NavProgrammaticEasing

/**
 * Timing curve of one settle phase of the shared `animatedTop` driver.
 *
 * Structured (rather than a raw `AnimationSpec`) so the runtime can reason about it: the
 * no-overshoot velocity floor needs [Spring.stiffness], and a velocity-carrying settle must
 * detect a [Tween] (which cannot seed velocity) to fall back to a spring.
 */
@Stable
sealed interface NavSettleSpec {

    /**
     * A physical spring. The defaults reproduce the established navigation feel (critically
     * damped, low stiffness on the entry-index axis, roughly half a second for a full step).
     *
     * @param dampingRatio damping ratio; `1f` (critical) never oscillates. Values `< 1`
     *   (underdamped) overshoot by construction and require [clampOvershoot] `= false`.
     * @param stiffness spring stiffness on the depth axis (units = entries).
     * @param clampOvershoot when `true` (default), a commit settle floors its seed velocity at
     *   the exact no-overshoot bound, so a flung release never bounces past the rest position.
     *   Pass `false` to keep the full release velocity (and, with `dampingRatio < 1`, a visible
     *   velocity-scaled bounce).
     */
    @Immutable
    data class Spring(
        val dampingRatio: Float = NavDriverSpec.DAMPING_RATIO,
        val stiffness: Float = NavDriverSpec.STIFFNESS,
        val clampOvershoot: Boolean = true,
        /** Position tolerance passed directly to Compose's spring; defaults preserve existing routes. */
        val visibilityThreshold: Float = NavDriverSpec.VISIBILITY_THRESHOLD,
    ) : NavSettleSpec {
        init {
            require(dampingRatio >= 1f || !clampOvershoot) {
                "An underdamped spring (dampingRatio = $dampingRatio) overshoots by construction; " +
                    "pass clampOvershoot = false to acknowledge the bounce."
            }
        }
    }

    /**
     * A fixed-duration tween. Completes in exactly [durationMillis] regardless of distance, but
     * cannot seed a release velocity: a gesture-commit tween starts from the commit point with a
     * velocity discontinuity unless [matchReleaseVelocity] opts into a bounded velocity curve.
     * A velocity-carrying programmatic settle falls back to a spring (see `NavMotion.programmatic`).
     */
    @Stable
    data class Tween(
        val durationMillis: Int,
        val easing: Easing,
        /** 松手收敛时按释放速度计算有界曲线；默认保留普通页面的固定缓动。 */
        val matchReleaseVelocity: Boolean = false,
    ) : NavSettleSpec
}

/**
 * The settle physics a [NavTransition] declares for the phases it governs. The host resolves the
 * motion from the topmost presented entry's governing transition (per-route overrides win), so a
 * preset carries its own feel together with its geometry.
 *
 * @param commit curve of a gesture-release commit (predictive back and edge swipe), seeded with
 *   the release velocity when it is a [NavSettleSpec.Spring].
 * @param cancel curve of a gesture-release cancel. The host pins the rest position as an upper
 *   bound during cancel settles, so even an underdamped cancel spring never crosses into the
 *   covered regime (input blocking and boundary ownership live there).
 * @param programmatic curve of a from-rest, full-step programmatic push/pop (multi-step
 *   included). Settles that carry velocity or cover a partial distance use [commit] when it is a
 *   spring, else the default spring — a tween cannot continue a velocity.
 */
@Stable
class NavMotion(
    val commit: NavSettleSpec = NavSettleSpec.Spring(),
    val cancel: NavSettleSpec = NavSettleSpec.Spring(),
    val programmatic: NavSettleSpec = NavSettleSpec.Tween(
        durationMillis = NavDriverSpec.PROGRAMMATIC_DURATION_MILLIS,
        easing = NavProgrammaticEasing,
    ),
    /** Portion of visual depth available before release. Gesture decisions use raw travel. */
    val previewFraction: Float = 1f,
) {
    internal fun previewScale(anchor: Float): Float {
        if (previewFraction == 1f) return 1f
        val safeAnchor = if (anchor.isFinite()) anchor.coerceAtLeast(0f) else 0f
        return (previewFraction - safeAnchor).coerceAtLeast(0f)
    }

    companion object {
        /** Shared default instance: the established navigation feel, no overshoot anywhere. */
        val Default: NavMotion = NavMotion()
    }
}
