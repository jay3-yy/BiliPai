package com.android.purebilibili.navigation3

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.motion.softLandingSpring
import kotlin.math.sqrt
import com.android.purebilibili.core.ui.transition.resolveNavigationLandingVelocityScale
import kotlin.math.exp
import kotlin.math.min

internal const val CONTROL_NEIGHBOR_JELLY_DAMPING = 0.36f
internal const val CONTROL_NEIGHBOR_JELLY_STIFFNESS = 300f

/** 支点固定在远离入口的一侧，邻项的受力方向不随展开/返回阶段翻转。 */
internal fun controlNeighborPressurePivot(direction: Float): Float = when {
    direction > 0f -> 1f
    direction < 0f -> 0f
    else -> 0.5f
}

internal fun controlNeighborPressureDisplacement(pressure: Float, axisSize: Float, maxTravel: Float): Float =
    pressure * min(axisSize * 0.08f, maxTravel)

/** 邻项按与落点中心的物理间距做指数衰减，避免远端控件产生过度摆动。 */
internal fun resolveNeighborWaveAttenuation(distancePx: Float, density: Float): Float {
    if (!distancePx.isFinite() || !density.isFinite() || density <= 0f) return 1f
    val distanceDp = (distancePx / density).coerceAtLeast(0f)
    return exp(-distanceDp / 260f).coerceIn(0.42f, 1f)
}

internal fun controlNeighborJellyLandingSpring(): SpringSpec<Float> = spring(
    dampingRatio = CONTROL_NEIGHBOR_JELLY_DAMPING,
    stiffness = CONTROL_NEIGHBOR_JELLY_STIFFNESS,
    visibilityThreshold = 0.001f,
)

/** 距离衰减已包含在当前位移里。交接只沿回位方向释放，不重新向外挤压。 */
internal fun resolveControlNeighborLandingInitialVelocity(
    releaseVelocity: Float,
    existingPressure: Float,
): Float = -existingPressure * sqrt(CONTROL_NEIGHBOR_JELLY_STIFFNESS) *
    resolveNavigationLandingVelocityScale(releaseVelocity)

/** 玻璃、MD3 和 Miuix 使用同一受力模型，不改变组件槽位与系统来源几何。 */
internal fun GraphicsLayerScope.applyControlNeighborPressure(
    pressure: Float,
    direction: Offset,
    maxTravelDp: Float = 7f,
) {
    val landing = direction == Offset.Zero
    if (landing) {
        // 落点自身短暂收紧，保持中心与返回落点对齐。
        scaleX = 1f - pressure * 0.032f
        scaleY = scaleX
        translationX = 0f
        translationY = 0f
        transformOrigin = TransformOrigin.Center
        return
    }
    val horizontal = direction.x != 0f
    val axisSize = if (horizontal) size.width else size.height
    if (axisSize <= 1f) return
    // 长搜索框与宽设置行不按整条宽度压扁文字；最大压缩量与让位距离都以 dp 限定。
    val compression = min(0.095f, 9.dp.toPx() / axisSize)
    val axialScale = (1f - pressure * compression).coerceIn(0.88f, 1.08f)
    val transverseScale = (1f + pressure * compression * 0.55f).coerceIn(0.92f, 1.08f)
    scaleX = if (horizontal) axialScale else transverseScale
    scaleY = if (horizontal) transverseScale else axialScale
    val displacement = controlNeighborPressureDisplacement(pressure, axisSize, maxTravelDp.dp.toPx())
    translationX = direction.x * displacement
    translationY = direction.y * displacement
    transformOrigin = TransformOrigin(
        controlNeighborPressurePivot(direction.x),
        controlNeighborPressurePivot(direction.y),
    )
}

/** 加载受力时不越过目标；释放时允许轻微反向形变，再衰减回到平衡位置。 */
internal fun controlNeighborPressureSpring(loading: Boolean): SpringSpec<Float> =
    if (loading) spring(dampingRatio = 1f, stiffness = 700f) else softLandingSpring()
