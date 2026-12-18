package com.android.purebilibili

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private const val SPLASH_WAVE_FONT_SIZE_SP = 38f
private const val SPLASH_WAVE_LETTER_SPACING_SP = -1.14f
private const val SPLASH_WAVE_EQUALIZER_BAR_WIDTH_DP = 6
private const val SPLASH_WAVE_EQUALIZER_BAR_HEIGHT_DP = 24
private const val SPLASH_WAVE_EQUALIZER_BAR_GAP_DP = 6
private const val SPLASH_WAVE_EQUALIZER_TOP_GAP_DP = 14

/**
 * 冷启动全屏开屏「音浪跳字 · 幕布上移」(Wave Wordmark Splash)：
 * 纯黑全屏底（浅色模式为纯白），不含任何 App 图标；
 * 小写粗圆体 "bilipai"（bili 白、pai 品牌粉）逐字波浪跳起，下方五根粉白音浪条淡入并持续律动，
 * 停留片刻后幕布底部亮起品牌粉圆角把手，整层以缓入缓出曲线上移露出首页，
 * 首页在幕布下方从 1.04 倍、下移 12dp 轻轻落稳。
 *
 * 性能：只修改 graphicsLayer 的 alpha / translationY / scaleY（RenderNode 属性），
 * 无渐变重绘、无 RenderEffect 实时模糊、无额外图层；退场结束后由调用方移除整层，稳态零开销。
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
    val neutralBar = if (isDark) Color.White else Color(0xFF1A1A1A)
    val density = LocalDensity.current
    val letterOffsetPx = with(density) { 1.dp.toPx() }
    val letterStyle = TextStyle(
        fontSize = SPLASH_WAVE_FONT_SIZE_SP.sp,
        lineHeight = SPLASH_WAVE_FONT_SIZE_SP.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = SPLASH_WAVE_LETTER_SPACING_SP.sp,
        color = wordmarkColor,
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                // 幕布整层上移（向屏幕上方移出），背景与内容一起离开。
                val lift = splashCurtainLiftFraction(exitProgress.value)
                translationY = -lift * size.height * SPLASH_CURTAIN_LIFT_FRACTION
            }
            .background(baseColor),
    ) {
        // 字标 + 音浪：整体顶部位于屏幕 44% 高度，水平居中。
        Column(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val width = constraints.maxWidth
                    val height = constraints.maxHeight
                    layout(width, height) {
                        val x = ((width - placeable.width) / 2).coerceAtLeast(0)
                        val y = (height * SPLASH_WORDMARK_TOP_RATIO)
                            .roundToInt()
                            .coerceIn(0, height)
                        placeable.placeRelative(x, y)
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center,
            ) {
                for (index in 0 until SPLASH_WAVE_LETTER_COUNT) {
                    val letter = SPLASH_WAVE_TEXT.substring(index, index + 1)
                    val letterColor = if (index >= SPLASH_WAVE_PINK_START_INDEX) {
                        brandPink
                    } else {
                        wordmarkColor
                    }
                    Text(
                        text = letter,
                        style = letterStyle,
                        color = letterColor,
                        modifier = Modifier.graphicsLayer {
                            val local = splashWaveLetterProgress(introProgress.value, index)
                            alpha = splashWaveLetterOpacity(local)
                            translationY = letterOffsetPx * splashWaveLetterOffsetDp(local)
                        },
                    )
                }
            }
            Spacer(modifier = Modifier.height(SPLASH_WAVE_EQUALIZER_TOP_GAP_DP.dp))
            // 音浪条：5 根粉白交替，底边对齐向上伸缩；dwell 与退场期间持续律动。
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(SPLASH_WAVE_EQUALIZER_BAR_GAP_DP.dp),
            ) {
                val eqAlpha = splashEqualizerAlpha(introProgress.value)
                val eqElapsedMs = splashWaveElapsedMs(introProgress.value) +
                    dwellProgress.value * splashBrandDwellDurationMs() +
                    exitProgress.value * splashBrandExitDurationMs()
                for (barIndex in 0 until SPLASH_EQUALIZER_BAR_COUNT) {
                    val barColor = if (barIndex == 1 || barIndex == 3) {
                        neutralBar
                    } else {
                        brandPink
                    }
                    Box(
                        modifier = Modifier
                            .size(
                                width = SPLASH_WAVE_EQUALIZER_BAR_WIDTH_DP.dp,
                                height = SPLASH_WAVE_EQUALIZER_BAR_HEIGHT_DP.dp,
                            )
                            .graphicsLayer {
                                alpha = eqAlpha
                                transformOrigin = TransformOrigin(0.5f, 1f)
                                scaleY = splashEqualizerBarScaleAt(eqElapsedMs, barIndex)
                            }
                            .background(barColor, RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
        // 幕布底边的品牌粉圆角把手。
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(
                    width = SPLASH_CURTAIN_HANDLE_WIDTH_DP.dp,
                    height = SPLASH_CURTAIN_HANDLE_HEIGHT_DP.dp,
                )
                .graphicsLayer {
                    alpha = splashCurtainHandleAlpha(introProgress.value)
                }
                .background(
                    color = brandPink,
                    shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                ),
        )
    }
}
