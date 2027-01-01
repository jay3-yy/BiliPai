package com.android.purebilibili.core.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 计算悬浮控件垂直布局跳变后的瞬时补偿位移：
 * - 首帧、转屏、显式跳过、位移为零、减少动态效果或超阈值（视为容器重置）时返回 null；
 * - 其余情形保留当前未收敛的偏移并叠加 `previousTopPx - currentTopPx`，由弹簧平滑拉回 0。
 */
fun resolveVerticalPositionCompensationPx(
    previousTopPx: Int?,
    currentTopPx: Int,
    currentOffsetY: Float,
    maxCompensationPx: Float,
    orientationChanged: Boolean = false,
    reducedMotion: Boolean = false,
    ignoreNextLayout: Boolean = false,
): Float? {
    if (reducedMotion || orientationChanged || ignoreNextLayout) return null
    val previous = previousTopPx ?: return null
    if (previous == currentTopPx) return null
    val deltaPx = (previous - currentTopPx).toFloat()
    if (abs(deltaPx) > maxCompensationPx) return null
    return currentOffsetY + deltaPx
}

/**
 * 当底栏显隐、提示条弹出或输入栏增高导致悬浮控件在父容器内的 `top` 发生变化时，
 * 自动通过无过冲弹簧平滑过渡，消除瞬间跳动。
 *
 * 注意：比较的是相对父容器的布局坐标（而非窗口坐标），列表滚动不会误触发。
 */
@Composable
fun Modifier.verticalPositionAutoAnimate(
    enabled: Boolean = true,
    maxCompensationDp: Dp = 320.dp,
): Modifier {
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val maxCompensationPx = with(density) { maxCompensationDp.toPx() }
    val offsetY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val previousTopRef = remember { arrayOfNulls<Int>(1) }
    val lastOrientation = remember { mutableIntStateOf(configuration.orientation) }
    val latestOrientation = rememberUpdatedState(configuration.orientation)
    val ignoreNextRef = remember { mutableStateOf(false) }
    val latestEnabled = rememberUpdatedState(enabled)
    val latestReduced = rememberUpdatedState(reducedMotion)

    LaunchedEffect(enabled, reducedMotion) {
        if (!enabled || reducedMotion) {
            previousTopRef[0] = null
            offsetY.snapTo(0f)
        }
    }

    val settleSpec = softLandingSpring<Float>()
    return this
        .onPlaced { coordinates ->
            val currentTop = coordinates.positionInParent().y.roundToInt()
            val currentOrientation = latestOrientation.value
            val orientationChanged = lastOrientation.intValue != currentOrientation
            if (orientationChanged) {
                lastOrientation.intValue = currentOrientation
                previousTopRef[0] = currentTop
                ignoreNextRef.value = false
                scope.launch { offsetY.snapTo(0f) }
                return@onPlaced
            }
            val previousTop = previousTopRef[0]
            previousTopRef[0] = currentTop
            if (!latestEnabled.value) return@onPlaced
            val ignoreNext = ignoreNextRef.value
            if (ignoreNext) ignoreNextRef.value = false
            val compensation = resolveVerticalPositionCompensationPx(
                previousTopPx = previousTop,
                currentTopPx = currentTop,
                currentOffsetY = offsetY.value,
                maxCompensationPx = maxCompensationPx,
                orientationChanged = false,
                reducedMotion = latestReduced.value,
                ignoreNextLayout = ignoreNext,
            ) ?: return@onPlaced
            scope.launch {
                offsetY.snapTo(compensation)
                offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = settleSpec,
                )
            }
        }
        .graphicsLayer {
            translationY = offsetY.value
        }
}
