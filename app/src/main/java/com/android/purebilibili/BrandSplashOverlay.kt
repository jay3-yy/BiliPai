package com.android.purebilibili

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val TWO_PI = 6.2831855f
private const val SPLASH_DUST_SEED = 729

private class SplashDustParticle(
    val angle: Float,
    val radiusRatio: Float,
    val spin: Float,
    val weight: Float,
    val sizeRatio: Float,
    val pink: Boolean,
    val phase: Float,
)

/**
 * 冷启动全屏开屏「星尘汇聚」(Stardust Convergence)：
 * 纯黑全屏底（浅色模式为纯白），不含任何 App 图标；
 * 细碎星尘（品牌粉 + 中性白）从四周螺旋汇聚到屏幕中心的一团品牌粉微光，停留轻呼吸后散开，
 * 品牌字标 "BiliPai" 自下而上淡入；首页就绪后整层轻推淡出，由首页内容淡入承接。
 *
 * 性能：粒子参数在 remember 中一次性预计算，每帧只做三角函数与 drawCircle，零对象分配；
 * 微光渐变使用 drawWithCache 静态缓存；图层动画只修改 alpha / scale / translationY，
 * 不使用 RenderEffect 模糊或额外图层；退场结束后由调用方从组合中移除整层，稳态零开销。
 */
@Composable
internal fun BrandSplashOverlay(
    introProgress: Animatable<Float, AnimationVector1D>,
    dwellProgress: Animatable<Float, AnimationVector1D>,
    exitProgress: Animatable<Float, AnimationVector1D>,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val baseColor = colorResource(R.color.splash_background)
    val brandPink = colorResource(R.color.bili_pink)
    val wordmarkColor = MaterialTheme.colorScheme.onSurface
    val neutralDust = if (isDark) Color.White else Color(0xFF1A1A1A)
    val coreAlpha = if (isDark) 0.5f else 0.24f
    val density = LocalDensity.current
    val wordmarkRisePx = with(density) { SPLASH_BRAND_WORDMARK_RISE_DP.dp.toPx() }
    val particles = remember {
        val random = Random(SPLASH_DUST_SEED)
        List(SPLASH_DUST_COUNT) {
            SplashDustParticle(
                angle = random.nextFloat() * TWO_PI,
                radiusRatio = 0.45f + random.nextFloat() * 0.65f,
                spin = 0.6f + random.nextFloat() * 0.9f,
                weight = 0.4f + random.nextFloat() * 0.6f,
                sizeRatio = 0.0018f + random.nextFloat() * 0.0036f,
                pink = random.nextFloat() < 0.55f,
                phase = random.nextFloat() * TWO_PI,
            )
        }
    }

    Box(
        modifier = modifier
            .background(baseColor)
            .graphicsLayer {
                val exit = exitProgress.value
                alpha = splashBrandExitAlpha(exit)
                val zoom = splashBrandExitScale(exit)
                scaleX = zoom
                scaleY = zoom
            },
    ) {
        // 汇聚中心微光：静态径向渐变缓存，仅动画 alpha / scale。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val intro = introProgress.value
                    alpha = splashBrandCoreAlpha(intro) *
                        (1f - 0.25f * splashBrandBreathWave(dwellProgress.value))
                    val scale = splashBrandCoreScale(intro)
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, SPLASH_DUST_CENTER_Y_RATIO)
                }
                .drawWithCache {
                    val radius = size.minDimension * SPLASH_DUST_CORE_RADIUS_RATIO
                    val center = Offset(
                        size.width * 0.5f,
                        size.height * SPLASH_DUST_CENTER_Y_RATIO,
                    )
                    val brush = Brush.radialGradient(
                        colors = listOf(
                            brandPink.copy(alpha = coreAlpha),
                            brandPink.copy(alpha = coreAlpha * 0.32f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = radius,
                    )
                    onDrawBehind { drawCircle(brush = brush, radius = radius, center = center) }
                },
        )
        // 星尘粒子：预计算参数，帧内零分配；只读取 Animatable 值触发重绘，不触发重组。
        Canvas(modifier = Modifier.fillMaxSize()) {
            val intro = introProgress.value
            val dustAlpha = splashDustAlpha(intro)
            if (dustAlpha <= 0.001f) return@Canvas
            val gather = splashDustGather(intro)
            val scatter = splashDustScatter(intro)
            val centerX = size.width * 0.5f
            val centerY = size.height * SPLASH_DUST_CENTER_Y_RATIO
            val baseRadius = size.maxDimension * SPLASH_DUST_SPREAD_RATIO
            val minDimension = size.minDimension
            for (particle in particles) {
                val radius = baseRadius * particle.radiusRatio *
                    splashDustRadiusScale(gather, scatter, particle.weight)
                val angle = particle.angle + intro * particle.spin * 3.4f + particle.phase
                val x = centerX + cos(angle) * radius
                val y = centerY + sin(angle) * radius * 0.9f
                val twinkle = splashDustTwinkle(intro, particle.weight, particle.phase)
                val alpha = (dustAlpha * twinkle * (0.35f + 0.65f * (1f - gather * 0.4f)))
                    .coerceIn(0f, 1f)
                val color = (if (particle.pink) brandPink else neutralDust).copy(alpha = alpha)
                drawCircle(
                    color = color,
                    radius = minDimension * particle.sizeRatio * (1f + gather * 0.3f),
                    center = Offset(x, y),
                )
            }
        }
        // 品牌字标：位于屏幕 57% 高度，汇聚完成后自下而上淡入。
        Column(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val width = constraints.maxWidth
                    val height = constraints.maxHeight
                    layout(width, height) {
                        val x = ((width - placeable.width) / 2).coerceAtLeast(0)
                        val y = (height * SPLASH_BRAND_WORDMARK_CENTER_Y_RATIO -
                            placeable.height * 0.5f).roundToInt().coerceAtLeast(0)
                        placeable.placeRelative(x, y)
                    }
                }
                .graphicsLayer {
                    val intro = introProgress.value
                    alpha = splashBrandWordmarkAlpha(intro)
                    translationY = wordmarkRisePx * splashBrandWordmarkRise(intro)
                    val scale = splashBrandWordmarkScale(intro)
                    scaleX = scale
                    scaleY = scale
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "BiliPai",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.4.sp,
                color = wordmarkColor,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "OPEN SOURCE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Normal,
                letterSpacing = 3.2.sp,
                color = wordmarkColor.copy(alpha = 0.45f),
            )
        }
    }
}
