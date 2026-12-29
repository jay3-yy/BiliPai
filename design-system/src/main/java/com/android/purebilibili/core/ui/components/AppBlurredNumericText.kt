package com.android.purebilibili.core.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.blur.LocalAppLowBlurBudgetForced
import com.android.purebilibili.core.ui.currentAppTextStyle
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import kotlin.math.roundToInt

private const val BLURRED_NUMERIC_DURATION_MS = 220
private const val BLURRED_NUMERIC_BLUR_STEPS = 8

/**
 * 仅对同结构文案中的变化数字段执行方向性光学模糊切换（例如 `全部(5) → 全部(4)`、`03:12 → 03:13`、`2 → 1`）：
 * - 静止态直接渲染单节点 [AppText]，零额外布局层级、零离屏层开销，完整保留原有测量与 `onTextLayout`；
 * - 数值减小时旧数字向下散焦淡出、新数字从上方聚焦落位；数值增大时反向运动；
 * - 全部位移、缩放、透明度与预缓存 [BlurEffect] 均延后到 `graphicsLayer` 阶段读取，零逐帧重组；
 * - 减弱动态效果、组件动效关闭、低模糊预算或 Android 12 以下自动平滑降级。
 */
@Composable
fun AppBlurredNumericText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    colorProducer: ColorProducer? = null,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    style: TextStyle = currentAppTextStyle(),
    maxLines: Int = 1,
    softWrap: Boolean = false,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    tapToCopyEnabled: Boolean = false,
    animate: Boolean = true,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    val lowBlurBudgetForced = LocalAppLowBlurBudgetForced.current.value
    val blurAllowed = !reducedMotion && !lowBlurBudgetForced && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val settledTextRef = remember { arrayOf(text) }
    var activeDiff by remember { mutableStateOf<AppAnimatedCounterDiff?>(null) }
    val progress = remember { Animatable(1f) }

    val pendingDiff = remember(text, animate, reducedMotion) {
        val previous = settledTextRef[0]
        if (previous == text) {
            null
        } else {
            resolveNumericOnlyBlurredDiff(
                previous = previous,
                current = text,
                animate = animate,
                reducedMotion = reducedMotion,
            ).takeIf { it.hasChange }
        }
    }
    SideEffect { settledTextRef[0] = text }

    LaunchedEffect(text, pendingDiff) {
        if (pendingDiff == null) {
            activeDiff = null
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        activeDiff = pendingDiff
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = BLURRED_NUMERIC_DURATION_MS,
                easing = AppMotionEasing.Continuity,
            ),
        )
        activeDiff = null
    }

    val diff = activeDiff
    if (diff == null) {
        RenderNumericSegmentText(
            text = text,
            color = color,
            colorProducer = colorProducer,
            fontSize = fontSize,
            fontWeight = fontWeight,
            style = style,
            maxLines = maxLines,
            softWrap = softWrap,
            overflow = overflow,
            tapToCopyEnabled = tapToCopyEnabled,
            onTextLayout = onTextLayout,
            modifier = modifier,
        )
        return
    }

    val density = LocalDensity.current
    val blurEffects = remember(density, blurAllowed) {
        if (!blurAllowed) {
            emptyList()
        } else {
            val maxRadiusPx = with(density) { 4.2.dp.toPx() }
            List<RenderEffect?>(BLURRED_NUMERIC_BLUR_STEPS + 1) { step ->
                if (step == 0) null
                else {
                    val radius = maxRadiusPx * (step.toFloat() / BLURRED_NUMERIC_BLUR_STEPS.toFloat())
                    BlurEffect(radius, radius, TileMode.Decal)
                }
            }
        }
    }

    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = text },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (diff.commonPrefix.isNotEmpty()) {
            val prefixModifier = if (overflow == TextOverflow.Ellipsis && diff.commonSuffix.isEmpty()) {
                Modifier.weight(1f, fill = false)
            } else {
                Modifier
            }
            RenderNumericSegmentText(
                text = diff.commonPrefix,
                color = color,
                colorProducer = colorProducer,
                fontSize = fontSize,
                fontWeight = fontWeight,
                style = style,
                maxLines = 1,
                softWrap = false,
                overflow = if (overflow == TextOverflow.Ellipsis && diff.commonSuffix.isEmpty()) {
                    TextOverflow.Ellipsis
                } else {
                    TextOverflow.Clip
                },
                tapToCopyEnabled = false,
                onTextLayout = null,
                modifier = prefixModifier,
            )
        }

        Box(contentAlignment = Alignment.Center) {
            RenderNumericSegmentText(
                text = diff.oldChanging,
                color = color,
                colorProducer = colorProducer,
                fontSize = fontSize,
                fontWeight = fontWeight,
                style = style,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                tapToCopyEnabled = false,
                onTextLayout = null,
                modifier = Modifier.graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    val travelPx = 8.dp.toPx()
                    translationY = -diff.direction * travelPx * p
                    alpha = (1f - p * 1.45f).coerceIn(0f, 1f)
                    val scale = 1f - 0.14f * p
                    scaleX = scale
                    scaleY = scale
                    renderEffect = if (blurEffects.isEmpty()) {
                        null
                    } else {
                        val idx = (p * BLURRED_NUMERIC_BLUR_STEPS).roundToInt().coerceIn(0, BLURRED_NUMERIC_BLUR_STEPS)
                        blurEffects[idx]
                    }
                },
            )
            RenderNumericSegmentText(
                text = diff.newChanging,
                color = color,
                colorProducer = colorProducer,
                fontSize = fontSize,
                fontWeight = fontWeight,
                style = style,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                tapToCopyEnabled = false,
                onTextLayout = null,
                modifier = Modifier.graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    val travelPx = 8.dp.toPx()
                    translationY = diff.direction * travelPx * (1f - p)
                    alpha = ((p - 0.08f) / 0.82f).coerceIn(0f, 1f)
                    val scale = 0.88f + 0.12f * p
                    scaleX = scale
                    scaleY = scale
                    renderEffect = if (blurEffects.isEmpty()) {
                        null
                    } else {
                        val idx = ((1f - p) * BLURRED_NUMERIC_BLUR_STEPS).roundToInt().coerceIn(0, BLURRED_NUMERIC_BLUR_STEPS)
                        blurEffects[idx]
                    }
                },
            )
        }

        if (diff.commonSuffix.isNotEmpty()) {
            val suffixModifier = if (overflow == TextOverflow.Ellipsis) {
                Modifier.weight(1f, fill = false)
            } else {
                Modifier
            }
            RenderNumericSegmentText(
                text = diff.commonSuffix,
                color = color,
                colorProducer = colorProducer,
                fontSize = fontSize,
                fontWeight = fontWeight,
                style = style,
                maxLines = 1,
                softWrap = false,
                overflow = if (overflow == TextOverflow.Ellipsis) TextOverflow.Ellipsis else TextOverflow.Clip,
                tapToCopyEnabled = false,
                onTextLayout = null,
                modifier = suffixModifier,
            )
        }
    }
}

@Composable
private fun RenderNumericSegmentText(
    text: String,
    color: Color,
    colorProducer: ColorProducer?,
    fontSize: TextUnit,
    fontWeight: FontWeight?,
    style: TextStyle,
    maxLines: Int,
    softWrap: Boolean,
    overflow: TextOverflow,
    tapToCopyEnabled: Boolean,
    onTextLayout: ((TextLayoutResult) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (colorProducer != null) {
        AppText(
            text = text,
            modifier = modifier,
            color = colorProducer,
            fontSize = fontSize,
            fontWeight = fontWeight,
            style = style,
            maxLines = maxLines,
            softWrap = softWrap,
            overflow = overflow,
            tapToCopyEnabled = tapToCopyEnabled,
            onTextLayout = onTextLayout,
        )
    } else {
        AppText(
            text = text,
            modifier = modifier,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            style = style,
            maxLines = maxLines,
            softWrap = softWrap,
            overflow = overflow,
            tapToCopyEnabled = tapToCopyEnabled,
            onTextLayout = onTextLayout,
        )
    }
}
