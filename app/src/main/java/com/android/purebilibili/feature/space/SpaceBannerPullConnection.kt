package com.android.purebilibili.feature.space

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.android.purebilibili.core.ui.motion.resolveElasticPullStep
import com.android.purebilibili.core.ui.motion.rubberBandSlopeAtOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.sqrt

internal class SpaceBannerPullConnection(
    private val scope: CoroutineScope,
    private val maxPullPx: Float,
    private val density: Float,
    private val canPull: () -> Boolean,
) : NestedScrollConnection {
    var offsetPx by mutableFloatStateOf(0f)
        private set
    private var settleJob: Job? = null

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y >= 0f || offsetPx <= 0f) {
            return Offset.Zero
        }
        settleJob?.cancel()
        val step = resolveElasticPullStep(offsetPx, available.y, maxPullPx)
        offsetPx = step.offsetPx
        return Offset(0f, step.consumedDragPx)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0f || !canPull()) {
            return Offset.Zero
        }
        settleJob?.cancel()
        val step = resolveElasticPullStep(offsetPx, available.y, maxPullPx)
        offsetPx = step.offsetPx
        return Offset(0f, step.consumedDragPx)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (offsetPx <= 0f) return Velocity.Zero
        settle(available.y.coerceAtLeast(0f))
        // 已经拉伸时，只有向下的速度交给封面，向上甩动仍由列表处理。
        return Velocity(0f, available.y.coerceAtLeast(0f))
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (settleJob?.isActive == true || available.y < 420f * density || !canPull()) {
            return Velocity.Zero
        }
        settle(available.y)
        return Velocity(0f, available.y)
    }

    private fun settle(velocityY: Float) {
        settleJob?.cancel()
        val initialOffset = offsetPx
        // 到顶惯性按当前拉伸张力切线斜率折算初速度，避免快速甩动拉满整个封面行程。
        val maxVelocity = (maxPullPx - initialOffset) * sqrt(Spring.StiffnessMediumLow) * 0.55f
        val tangentSlope = rubberBandSlopeAtOffset(initialOffset, maxPullPx)
        settleJob = scope.launch {
            animate(
                initialValue = initialOffset,
                targetValue = 0f,
                initialVelocity = (velocityY * tangentSlope).coerceAtMost(maxVelocity),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                    visibilityThreshold = 0.1f,
                ),
            ) { value, _ -> offsetPx = value.coerceIn(0f, maxPullPx) }
            offsetPx = 0f
        }
    }

    fun cancel() {
        settleJob?.cancel()
        offsetPx = 0f
    }
}
