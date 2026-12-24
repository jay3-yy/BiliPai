package com.android.purebilibili.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.currentAppContentColor
import com.android.purebilibili.core.ui.currentAppTextStyle
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import kotlin.math.roundToInt

private const val COUNTER_ROLL_DURATION_MS = 220

/**
 * 单节点 Canvas 滚动数字/计数文本组件。
 *
 * 仅对变化中的数字或片段做纵向滚动，静态前后缀原地不动；
 * 动画进度只在 `layout` 与 `draw` 阶段读取，期间零重组、零子 Composable 分配。
 */
@Composable
fun AppAnimatedCounterText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    style: TextStyle = currentAppTextStyle(),
    animate: Boolean = true,
    countDelta: Int? = null,
    identity: Any? = Unit,
    tabularFigures: Boolean = true,
) {
    val reducedMotion = LocalSystemReduceMotion.current || !LocalComponentMotionEnabled.current
    val resolvedColor = color.takeOrElse {
        style.color.takeOrElse { currentAppContentColor() }
    }
    val resolvedStyle = remember(style, resolvedColor, fontWeight, tabularFigures) {
        style.copy(
            color = resolvedColor,
            fontWeight = fontWeight ?: style.fontWeight,
            fontFeatureSettings = if (tabularFigures) "tnum" else style.fontFeatureSettings,
        )
    }

    var settledText by remember(identity) { mutableStateOf(text) }
    var activeDiff by remember(identity) {
        mutableStateOf(
            AppAnimatedCounterDiff(
                commonPrefix = text,
                oldChanging = "",
                newChanging = "",
                commonSuffix = "",
                direction = 0,
            ),
        )
    }
    var animationGeneration by remember(identity) { mutableIntStateOf(0) }
    val progress = remember(identity) { Animatable(1f) }

    if (text != settledText) {
        val nextDiff = resolveAnimatedCounterDiff(
            previous = settledText,
            current = text,
            countDelta = countDelta,
            animate = animate,
            reducedMotion = reducedMotion,
        )
        settledText = text
        activeDiff = nextDiff
        animationGeneration += 1
    }

    LaunchedEffect(identity, animationGeneration) {
        if (!activeDiff.hasChange) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = COUNTER_ROLL_DURATION_MS,
                easing = AppMotionEasing.M1Standard,
            ),
        )
    }

    val textMeasurer = rememberTextMeasurer(cacheSize = 8)
    val staticLayout = remember(textMeasurer, text, resolvedStyle) {
        textMeasurer.measure(
            text = text,
            style = resolvedStyle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val prefixLayout = remember(textMeasurer, activeDiff.commonPrefix, resolvedStyle) {
        activeDiff.commonPrefix.takeIf { it.isNotEmpty() }?.let {
            textMeasurer.measure(text = it, style = resolvedStyle, maxLines = 1, softWrap = false)
        }
    }
    val oldChangingLayout = remember(textMeasurer, activeDiff.oldChanging, resolvedStyle) {
        activeDiff.oldChanging.takeIf { it.isNotEmpty() }?.let {
            textMeasurer.measure(text = it, style = resolvedStyle, maxLines = 1, softWrap = false)
        }
    }
    val newChangingLayout = remember(textMeasurer, activeDiff.newChanging, resolvedStyle) {
        activeDiff.newChanging.takeIf { it.isNotEmpty() }?.let {
            textMeasurer.measure(text = it, style = resolvedStyle, maxLines = 1, softWrap = false)
        }
    }
    val suffixLayout = remember(textMeasurer, activeDiff.commonSuffix, resolvedStyle) {
        activeDiff.commonSuffix.takeIf { it.isNotEmpty() }?.let {
            textMeasurer.measure(text = it, style = resolvedStyle, maxLines = 1, softWrap = false)
        }
    }

    var constrainedStaticLayout by remember(text, resolvedStyle) { mutableStateOf<TextLayoutResult?>(null) }

    Spacer(
        modifier = modifier
            .clearAndSetSemantics { contentDescription = text }
            .layout { measurable, constraints ->
                val p = progress.value
                val animActive = activeDiff.hasChange && p < 1f
                val prefixW = prefixLayout?.size?.width ?: 0
                val suffixW = suffixLayout?.size?.width ?: 0
                val oldMidW = oldChangingLayout?.size?.width ?: 0
                val newMidW = newChangingLayout?.size?.width ?: 0
                val rawWidth = if (animActive) {
                    prefixW + (oldMidW + (newMidW - oldMidW) * p).roundToInt() + suffixW
                } else {
                    staticLayout.size.width
                }
                val rawHeight = maxOf(
                    staticLayout.size.height,
                    oldChangingLayout?.size?.height ?: 0,
                    newChangingLayout?.size?.height ?: 0,
                )
                val targetWidth = rawWidth.coerceIn(constraints.minWidth, constraints.maxWidth)
                val targetHeight = rawHeight.coerceIn(constraints.minHeight, constraints.maxHeight)
                if (!animActive && staticLayout.size.width > targetWidth && targetWidth > 0) {
                    val cached = constrainedStaticLayout
                    if (cached == null || cached.layoutInput.constraints.maxWidth != targetWidth) {
                        constrainedStaticLayout = textMeasurer.measure(
                            text = text,
                            style = resolvedStyle,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            constraints = Constraints(maxWidth = targetWidth),
                        )
                    }
                } else if (constrainedStaticLayout != null) {
                    constrainedStaticLayout = null
                }
                val placeable = measurable.measure(Constraints.fixed(targetWidth, targetHeight))
                layout(targetWidth, targetHeight) {
                    placeable.place(0, 0)
                }
            }
            .drawBehind {
                val p = progress.value
                val diff = activeDiff
                if (!diff.hasChange || p >= 1f) {
                    val layoutToDraw = constrainedStaticLayout ?: staticLayout
                    val topY = ((size.height - layoutToDraw.size.height) * 0.5f).coerceAtLeast(0f)
                    drawText(
                        textLayoutResult = layoutToDraw,
                        color = resolvedColor,
                        topLeft = Offset(0f, topY),
                    )
                    return@drawBehind
                }

                val prefixW = prefixLayout?.size?.width?.toFloat() ?: 0f
                val oldMidW = oldChangingLayout?.size?.width?.toFloat() ?: 0f
                val newMidW = newChangingLayout?.size?.width?.toFloat() ?: 0f
                val currentMidW = oldMidW + (newMidW - oldMidW) * p
                val travelY = size.height * 0.62f
                val dir = diff.direction.toFloat()

                clipRect(left = 0f, top = 0f, right = size.width, bottom = size.height) {
                    prefixLayout?.let { prefix ->
                        val topY = ((size.height - prefix.size.height) * 0.5f).coerceAtLeast(0f)
                        drawText(
                            textLayoutResult = prefix,
                            color = resolvedColor,
                            topLeft = Offset(0f, topY),
                        )
                    }

                    oldChangingLayout?.let { oldMid ->
                        val outAlpha = (1f - p * 1.35f).coerceIn(0f, 1f)
                        if (outAlpha > 0.01f) {
                            val baseTopY = ((size.height - oldMid.size.height) * 0.5f).coerceAtLeast(0f)
                            val offsetY = -dir * travelY * p
                            drawText(
                                textLayoutResult = oldMid,
                                color = resolvedColor.copy(alpha = resolvedColor.alpha * outAlpha),
                                topLeft = Offset(prefixW, baseTopY + offsetY),
                            )
                        }
                    }

                    newChangingLayout?.let { newMid ->
                        val inAlpha = ((p - 0.1f) / 0.9f).coerceIn(0f, 1f)
                        if (inAlpha > 0.01f) {
                            val baseTopY = ((size.height - newMid.size.height) * 0.5f).coerceAtLeast(0f)
                            val offsetY = dir * travelY * (1f - p)
                            drawText(
                                textLayoutResult = newMid,
                                color = resolvedColor.copy(alpha = resolvedColor.alpha * inAlpha),
                                topLeft = Offset(prefixW, baseTopY + offsetY),
                            )
                        }
                    }

                    suffixLayout?.let { suffix ->
                        val topY = ((size.height - suffix.size.height) * 0.5f).coerceAtLeast(0f)
                        drawText(
                            textLayoutResult = suffix,
                            color = resolvedColor,
                            topLeft = Offset(prefixW + currentMidW, topY),
                        )
                    }
                }
            },
    )
}
