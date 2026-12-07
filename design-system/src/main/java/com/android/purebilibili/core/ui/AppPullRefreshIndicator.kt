package com.android.purebilibili.core.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.motion.rubberBandDistance

internal enum class AppPullRefreshIndicatorRenderer {
    MATERIAL3,
    MIUIX,
}

enum class AppPullRefreshMotionStyle { CUPERTINO, PLATFORM }

enum class AppPullRefreshIndicatorStyle {
    CUPERTINO,
    MATERIAL_DEFAULT,
    MATERIAL_SCREENSHOT_HANDLE,
    MIUIX_NATIVE,
}

data class AppPullRefreshProfile(
    val motionStyle: AppPullRefreshMotionStyle,
    val indicatorStyle: AppPullRefreshIndicatorStyle,
)

fun resolveAppPullRefreshProfile(
    renderer: PresetPrimitiveRenderer,
): AppPullRefreshProfile = when (renderer) {
    PresetPrimitiveRenderer.MIUIX_BRIDGED -> AppPullRefreshProfile(
        AppPullRefreshMotionStyle.PLATFORM,
        AppPullRefreshIndicatorStyle.MIUIX_NATIVE,
    )
    PresetPrimitiveRenderer.MATERIAL3 -> AppPullRefreshProfile(
        AppPullRefreshMotionStyle.PLATFORM,
        AppPullRefreshIndicatorStyle.MATERIAL_DEFAULT,
    )
}

@Composable
fun rememberAppPullRefreshProfile(): AppPullRefreshProfile =
    resolveAppPullRefreshProfile(rememberPresetPrimitiveRenderer())

internal fun resolveAppPullRefreshIndicatorRenderer(
    uiStyle: AppUiStyle,
): AppPullRefreshIndicatorRenderer = when (uiStyle) {
    AppUiStyle.MIUIX -> AppPullRefreshIndicatorRenderer.MIUIX
    AppUiStyle.MATERIAL3 -> AppPullRefreshIndicatorRenderer.MATERIAL3
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPullRefreshLoadingIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    when (rememberPresetPrimitiveRenderer()) {
        PresetPrimitiveRenderer.MATERIAL3 -> PullToRefreshDefaults.Indicator(
            state = state,
            isRefreshing = isRefreshing,
            modifier = modifier,
            color = AppContentColors.accent(),
        )

        PresetPrimitiveRenderer.MIUIX_BRIDGED -> {
            MiuixContinuousPullRefreshIndicator(
                state = state,
                isRefreshing = isRefreshing,
                color = AppContentColors.accent(),
                modifier = modifier,
            )
        }
    }
}

/** Miuix 下拉弧线张力扫角：拉距 0..1 连续生长至 280°，越界继续按渐近橡皮筋逼近 305°。 */
fun resolveMiuixPullArcSweepDegrees(
    distanceFraction: Float,
    isRefreshing: Boolean,
): Float {
    if (isRefreshing) return 270f
    if (!distanceFraction.isFinite() || distanceFraction <= 0f) return 0f
    if (distanceFraction <= 1f) return 280f * distanceFraction
    return 280f + rubberBandDistance(
        rawDistancePx = (distanceFraction - 1f) * 45f,
        maxOffsetPx = 25f,
    )
}

/** Miuix 下拉指示器缩放：随拉距从 0.55x 生长至 1.0x，越界轻度蓄力微胀至 < 1.08x，刷新态平滑回落 1.0x。 */
fun resolveMiuixPullIndicatorScale(
    distanceFraction: Float,
    isRefreshing: Boolean,
): Float {
    if (isRefreshing) return 1f
    if (!distanceFraction.isFinite() || distanceFraction <= 0f) return 0f
    if (distanceFraction <= 1f) return 0.55f + 0.45f * distanceFraction
    return 1f + rubberBandDistance(
        rawDistancePx = (distanceFraction - 1f) * 0.14f,
        maxOffsetPx = 0.08f,
    )
}

/**
 * 单一绘制节点的 Miuix 连续下拉刷新指示器：
 * 下拉拉伸与松手旋转共享同一个弧线节点，消除“松手硬切组件”造成的闪跳；
 * 仅在 `isRefreshing && visualWorkActive` 期间运行旋转动画，静止与隐藏时零开销。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MiuixContinuousPullRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val visualWorkActive = rememberVisualWorkActive()
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    val spinActive = isRefreshing && visualWorkActive && !reducedMotion
    // 保持 State 引用仅在 drawBehind 阶段读取，避免刷新旋转期间每帧触发组合期重组。
    val spinAngleState: State<Float>? = if (spinActive) {
        val transition = rememberInfiniteTransition(label = "miuix_pull_refresh_spin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 820, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "miuix_pull_refresh_angle",
        )
    } else {
        null
    }
    Box(
        modifier = modifier
            .padding(top = 12.dp)
            .size(36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    val fraction = state.distanceFraction
                    val scale = resolveMiuixPullIndicatorScale(fraction, isRefreshing)
                    scaleX = scale
                    scaleY = scale
                    alpha = if (isRefreshing) 1f else (fraction * 1.4f).coerceIn(0f, 1f)
                }
                .drawBehind {
                    val fraction = state.distanceFraction
                    if (!isRefreshing && fraction <= 0.01f) return@drawBehind
                    val strokeWidth = 2.4.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)
                    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    drawArc(
                        color = color.copy(alpha = 0.16f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke,
                    )
                    val sweep = resolveMiuixPullArcSweepDegrees(fraction, isRefreshing)
                    val startAngle = if (isRefreshing) {
                        -90f + (spinAngleState?.value ?: 0f)
                    } else {
                        -90f + fraction.coerceAtLeast(0f) * 120f
                    }
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke,
                    )
                },
        )
    }
}

@Composable
fun AppPullRefreshLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = AppSurfaceTokens.primary(),
) {
    when (rememberPresetPrimitiveRenderer()) {
        PresetPrimitiveRenderer.MIUIX_BRIDGED -> AdaptiveLoadingIndicator(
            modifier = modifier,
            size = AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro,
            color = color,
            strokeWidth = AppSpacingTokens.Micro,
        )
        PresetPrimitiveRenderer.MATERIAL3 -> AdaptiveLoadingIndicator(
            modifier = modifier,
            size = AppSpacingTokens.DoubleExtraLarge + AppSpacingTokens.ExtraSmall,
            color = color,
            density = AdaptiveLoadingDensity.PAGE,
        )
    }
}
