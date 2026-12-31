package com.android.purebilibili.feature.video.screen

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateTo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.feature.video.policy.playerCollapseSettleTarget

@Composable
internal fun rememberPlayerCollapseFlingConnection(
    scroll: NestedScrollConnection,
    state: InlinePortraitPlayerCollapseState,
    rangePx: Float,
    enabled: Boolean,
    snapOnRelease: Boolean = true,
): NestedScrollConnection {
    if (!enabled || rangePx <= 0f) return scroll
    val density = LocalDensity.current.density
    val spec = if (LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current) null
        else AppMotionTokens.spatialStandardSpec<Float>()
    val connection = remember(scroll, state, rangePx, density, spec, snapOnRelease) {
        PlayerCollapseFlingConnection(scroll, state, rangePx, 400f * density, spec, snapOnRelease)
    }
    DisposableEffect(connection) {
        onDispose { connection.detach() }
    }
    return connection
}

/** Let the list use its normal fling first. Only settle travel consumed by the player. */
internal class PlayerCollapseFlingConnection(
    private val scroll: NestedScrollConnection,
    private val state: InlinePortraitPlayerCollapseState,
    private val rangePx: Float,
    private val threshold: Float,
    private val spec: FiniteAnimationSpec<Float>?,
    private val snapOnRelease: Boolean = true,
) : NestedScrollConnection {
    private var attached = true
    private var startOffset: Float? = null
    private var generation = -1L
    private var releaseVelocity: Float? = null
    private var moved = false

    fun detach() {
        attached = false
    }

    private fun clearDrag() {
        startOffset = null
        releaseVelocity = null
        moved = false
    }

    private fun accept(source: NestedScrollSource, deltaY: Float): Boolean {
        if (!attached) return false
        if (generation != state.gestureGeneration) clearDrag()
        if (source != NestedScrollSource.UserInput) {
            // Ignore programmatic scrolling and momentum from a former tab or window.
            return releaseVelocity != null
        }
        if (deltaY != 0f && (startOffset == null || releaseVelocity != null)) {
            clearDrag()
            startOffset = state.dragStartOffset()
            state.gestureGeneration++
            generation = state.gestureGeneration
        }
        return true
    }

    private fun track(delta: Offset, before: Float): Offset {
        if (state.offsetPx != before) moved = true
        generation = state.gestureGeneration
        return delta
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!accept(source, available.y)) return Offset.Zero
        val before = state.offsetPx
        return track(scroll.onPreScroll(available, source), before)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (!accept(source, available.y)) return Offset.Zero
        val before = state.offsetPx
        return track(scroll.onPostScroll(consumed, available, source), before)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!attached || generation != state.gestureGeneration || startOffset == null) return Velocity.Zero
        releaseVelocity = available.y
        return scroll.onPreFling(available)
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val velocity = releaseVelocity ?: return Velocity.Zero
        val origin = startOffset ?: return Velocity.Zero
        val token = generation
        if (!attached || token != state.gestureGeneration) return Velocity.Zero
        val used = scroll.onPostFling(consumed, available)
        if (!attached || token != state.gestureGeneration) return used
        val settle = moved && !state.restoreRequested && !state.layoutReconciled
        clearDrag()
        if (!settle) return used

        val start = state.offsetPx
        val target = if (snapOnRelease) {
            playerCollapseSettleTarget(start, rangePx, velocity, threshold)
        } else {
            null
        }
        if (target != null && spec != null) {
            AnimationState(initialValue = start).animateTo(target, spec) {
                if (!attached || token != state.gestureGeneration) {
                    cancelAnimation()
                } else {
                    state.updateOffset(value.coerceIn(-rangePx, 0f))
                    if (state.offsetPx == target) cancelAnimation()
                }
            }
        }
        if (!attached || token != state.gestureGeneration) return used
        if (target != null) state.updateOffset(target)
        // Only a completed change of endpoint can affect playback.
        if (state.offsetPx == -rangePx && origin > -rangePx) state.onSettled?.invoke(true)
        if (state.offsetPx == 0f && origin < 0f) state.onSettled?.invoke(false)
        return used
    }
}
