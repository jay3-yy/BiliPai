// 文件路径: feature/video/ui/overlay/ViewPointSegmentBar.kt
package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.data.model.response.ViewPoint

/**
 * 全宽按时间比例铺满的紧凑章节分段条：
 * - 单画布绘制 15dp 半透明灰底与 2dp 通高黑色半透明分隔缝；
 * - 10sp 纯白标题按段宽水平居中，超出段宽时整段等比缩放适配而不截断；
 * - 点击按横向位置比例直接命中对应章节并跳转至章节起点。
 */
@Composable
@Suppress("UNUSED_PARAMETER")
fun ViewPointSegmentBar(
    viewPoints: List<ViewPoint>,
    durationMs: Long,
    currentPositionMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    positionProvider: (() -> Long)? = null,
    onChapterListClick: (() -> Unit)? = null,
    isPlacedAtTop: Boolean = false,
    onTogglePosition: (() -> Unit)? = null,
) {
    val selectionHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.PLAYER_SEEK)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestPosition = rememberUpdatedState(currentPositionMs)
    val latestPositionProvider = rememberUpdatedState(positionProvider)
    val displayedPosition = remember {
        { latestPositionProvider.value?.invoke() ?: latestPosition.value }
    }
    val segments = remember(viewPoints, durationMs) {
        normalizeViewPointSegments(viewPoints, durationMs)
    }
    if (segments.isEmpty() || durationMs <= 0L) return

    val textMeasurer = rememberTextMeasurer()
    val labelTextStyle = remember {
        TextStyle(
            color = Color.White,
            fontSize = 10.sp,
            lineHeight = 10.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }
    val measuredLabels = remember(segments, textMeasurer, labelTextStyle) {
        segments.map { segment ->
            textMeasurer.measure(
                text = segment.content,
                style = labelTextStyle,
                maxLines = 1,
                softWrap = false,
            )
        }
    }

    val barBackgroundColor = Color(0xFF757575).copy(alpha = 0.45f)
    val dividerColor = Color.Black.copy(alpha = 0.50f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ViewPointSegmentBarDefaultHeight)
            .then(
                if (interactive) {
                    Modifier.pointerInput(segments, durationMs) {
                        detectTapGestures { tapOffset ->
                            if (size.width <= 0) return@detectTapGestures
                            val tapFraction = (tapOffset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val tapMs = (tapFraction * durationMs).toLong()
                            val target = findViewPointSegmentAt(segments, tapMs) ?: return@detectTapGestures
                            if (findViewPointSegmentAt(segments, displayedPosition()) != target) {
                                selectionHaptic(HapticType.LIGHT)
                            }
                            latestOnSeek(target.seekStartMs)
                        }
                    }
                } else {
                    Modifier
                }
            )
            .drawBehind {
                val width = size.width
                val height = size.height
                if (width <= 0f || height <= 0f) return@drawBehind

                // 全宽半透明灰底条
                drawRect(color = barBackgroundColor, size = Size(width, height))

                val dividerWidthPx = 2.dp.toPx()
                val durationFloat = durationMs.toFloat()
                var prevEnd = 0f

                segments.forEachIndexed { index, segment ->
                    val startX = maxOf(prevEnd, (segment.fromMs / durationFloat).coerceIn(0f, 1f) * width)
                    val endX = (segment.toMs / durationFloat).coerceIn(0f, 1f) * width

                    // 每段末尾绘制 2dp 通高黑色半透明分隔缝
                    if (endX < width) {
                        drawRect(
                            color = dividerColor,
                            topLeft = Offset(endX, 0f),
                            size = Size(dividerWidthPx, height),
                        )
                    }

                    val segmentWidth = (endX - startX).coerceAtLeast(0f)
                    val textLayout = measuredLabels[index]
                    val textWidth = textLayout.size.width.toFloat()
                    val textHeight = textLayout.size.height.toFloat()

                    if (segmentWidth > 0f && textWidth > 0f) {
                        if (textWidth > segmentWidth) {
                            val scale = segmentWidth / textWidth
                            val drawTop = (height - textHeight * scale) / 2f
                            withTransform({
                                translate(left = startX, top = drawTop)
                                scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
                            }) {
                                drawText(
                                    textLayoutResult = textLayout,
                                    color = Color.White,
                                    topLeft = Offset.Zero,
                                )
                            }
                        } else {
                            val drawLeft = startX + (segmentWidth - textWidth) / 2f
                            val drawTop = (height - textHeight) / 2f
                            drawText(
                                textLayoutResult = textLayout,
                                color = Color.White,
                                topLeft = Offset(drawLeft, drawTop),
                            )
                        }
                    }

                    prevEnd = endX + dividerWidthPx
                }
            },
    )
}
