package com.android.purebilibili.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Camera
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.BottomProgressBehavior
import com.android.purebilibili.core.store.ChapterBarPosition
import com.android.purebilibili.core.store.ChapterDisplayMode
import com.android.purebilibili.core.store.FullscreenAspectRatio
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.appSectionLabelTextStyle
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import kotlinx.coroutines.delay

internal enum class PreviewChapterSlot {
    NONE,
    TOP,
    BOTTOM,
}

@Immutable
internal data class PlayerProgressLayoutPreviewState(
    val chapterSlotWhenControlsVisible: PreviewChapterSlot,
    val chapterSlotWhenControlsHidden: PreviewChapterSlot,
    val showBottomProgressInFullscreenHidden: Boolean,
    val showBottomProgressInInlineHidden: Boolean,
    val showPeakDanmakuCurve: Boolean = false,
)

internal fun resolvePlayerProgressLayoutPreviewState(
    chapterDisplayMode: ChapterDisplayMode,
    chapterBarPosition: ChapterBarPosition,
    bottomProgressBehavior: BottomProgressBehavior,
    showPeakDanmakuCurve: Boolean = false,
): PlayerProgressLayoutPreviewState {
    val activeSlot = when (chapterBarPosition) {
        ChapterBarPosition.TOP -> PreviewChapterSlot.TOP
        ChapterBarPosition.BOTTOM -> PreviewChapterSlot.BOTTOM
    }
    return PlayerProgressLayoutPreviewState(
        chapterSlotWhenControlsVisible = if (chapterDisplayMode == ChapterDisplayMode.HIDDEN) {
            PreviewChapterSlot.NONE
        } else {
            activeSlot
        },
        chapterSlotWhenControlsHidden = if (chapterDisplayMode == ChapterDisplayMode.PERSISTENT) {
            activeSlot
        } else {
            PreviewChapterSlot.NONE
        },
        showBottomProgressInFullscreenHidden = bottomProgressBehavior == BottomProgressBehavior.ALWAYS_SHOW ||
            bottomProgressBehavior == BottomProgressBehavior.ONLY_SHOW_FULLSCREEN,
        showBottomProgressInInlineHidden = bottomProgressBehavior == BottomProgressBehavior.ALWAYS_SHOW ||
            bottomProgressBehavior == BottomProgressBehavior.ONLY_HIDE_FULLSCREEN,
        showPeakDanmakuCurve = showPeakDanmakuCurve,
    )
}

@Immutable
internal data class FullscreenAspectRatioPreviewGeometry(
    val widthFraction: Float,
    val heightFraction: Float,
    val cropsEdges: Boolean,
    val stretchesContent: Boolean,
)

/**
 * 模拟 21:9 宽屏手机播放 16:9 原片时，各画面比例模式的目标内容矩形相对视口比例。
 */
internal fun resolveFullscreenAspectRatioPreviewGeometry(
    aspectRatio: FullscreenAspectRatio,
): FullscreenAspectRatioPreviewGeometry = when (aspectRatio) {
    FullscreenAspectRatio.FIT -> FullscreenAspectRatioPreviewGeometry(
        widthFraction = 0.76f,
        heightFraction = 1f,
        cropsEdges = false,
        stretchesContent = false,
    )
    FullscreenAspectRatio.FILL -> FullscreenAspectRatioPreviewGeometry(
        widthFraction = 1f,
        heightFraction = 1.32f,
        cropsEdges = true,
        stretchesContent = false,
    )
    FullscreenAspectRatio.RATIO_16_9 -> FullscreenAspectRatioPreviewGeometry(
        widthFraction = 0.76f,
        heightFraction = 1f,
        cropsEdges = false,
        stretchesContent = false,
    )
    FullscreenAspectRatio.RATIO_4_3 -> FullscreenAspectRatioPreviewGeometry(
        widthFraction = 0.57f,
        heightFraction = 1f,
        cropsEdges = false,
        stretchesContent = false,
    )
    FullscreenAspectRatio.STRETCH -> FullscreenAspectRatioPreviewGeometry(
        widthFraction = 1f,
        heightFraction = 1f,
        cropsEdges = false,
        stretchesContent = true,
    )
    FullscreenAspectRatio.FIT_WIDTH -> FullscreenAspectRatioPreviewGeometry(
        widthFraction = 1f,
        heightFraction = 1.32f,
        cropsEdges = true,
        stretchesContent = false,
    )
    FullscreenAspectRatio.FIT_HEIGHT -> FullscreenAspectRatioPreviewGeometry(
        widthFraction = 0.76f,
        heightFraction = 1f,
        cropsEdges = false,
        stretchesContent = false,
    )
    FullscreenAspectRatio.ORIGINAL -> FullscreenAspectRatioPreviewGeometry(
        widthFraction = 0.62f,
        heightFraction = 0.80f,
        cropsEdges = false,
        stretchesContent = false,
    )
    FullscreenAspectRatio.SCALE_DOWN -> FullscreenAspectRatioPreviewGeometry(
        widthFraction = 0.68f,
        heightFraction = 0.88f,
        cropsEdges = false,
        stretchesContent = false,
    )
}

private val PREVIEW_PEAK_CURVE_POINTS = floatArrayOf(
    0.18f, 0.25f, 0.62f, 0.35f, 0.88f, 0.95f, 0.52f, 0.30f, 0.76f, 0.42f, 0.22f,
)

private val PREVIEW_CHAPTER_BOUNDS = floatArrayOf(0f, 0.30f, 0.72f, 1f)

@Composable
internal fun PlayerProgressLayoutLivePreview(
    chapterDisplayMode: ChapterDisplayMode,
    chapterBarPosition: ChapterBarPosition,
    bottomProgressBehavior: BottomProgressBehavior,
    showPeakDanmakuCurve: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val previewState = resolvePlayerProgressLayoutPreviewState(
        chapterDisplayMode = chapterDisplayMode,
        chapterBarPosition = chapterBarPosition,
        bottomProgressBehavior = bottomProgressBehavior,
        showPeakDanmakuCurve = showPeakDanmakuCurve,
    )
    val gate = rememberDecorativeAnimationGate()
    val hasDynamicElement =
        previewState.chapterSlotWhenControlsVisible != PreviewChapterSlot.NONE ||
            previewState.chapterSlotWhenControlsHidden != PreviewChapterSlot.NONE ||
            previewState.showBottomProgressInFullscreenHidden ||
            previewState.showPeakDanmakuCurve
    val progressAnim = remember { Animatable(0.48f) }
    LaunchedEffect(gate.active, hasDynamicElement) {
        if (!gate.active || !hasDynamicElement) {
            progressAnim.snapTo(0.48f)
            return@LaunchedEffect
        }
        while (true) {
            progressAnim.snapTo(0.08f)
            progressAnim.animateTo(
                targetValue = 0.94f,
                animationSpec = tween(durationMillis = 4200, easing = LinearEasing),
            )
            delay(650)
        }
    }

    val peakCurveAlpha = animateFloatAsState(
        targetValue = if (previewState.showPeakDanmakuCurve) 1f else 0f,
        animationSpec = AppMotionTokens.standardSpec(),
        label = "peak_curve_alpha",
    )
    val chapterAccent = AppContentColors.accent()
    val bottomLineAccent = MaterialTheme.colorScheme.tertiary
    val containerColor = AppSurfaceTokens.groupedListContainer()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(gate.modifier)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
            .clip(AppShapes.container(ContainerLevel.Field))
            .background(containerColor)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppText(
            text = stringResource(R.string.pb_layout_preview_title),
            style = appSectionLabelTextStyle(),
            fontWeight = FontWeight.SemiBold,
            color = AppContentColors.primaryText(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MiniPlayerLayoutFrame(
                caption = stringResource(R.string.pb_layout_preview_controls_shown),
                controlsVisible = true,
                chapterSlot = previewState.chapterSlotWhenControlsVisible,
                showBottomThinProgress = false,
                progressProvider = { progressAnim.value },
                peakCurveAlphaProvider = { peakCurveAlpha.value },
                chapterColor = chapterAccent,
                bottomProgressColor = bottomLineAccent,
                modifier = Modifier.weight(1f),
            )
            MiniPlayerLayoutFrame(
                caption = stringResource(R.string.pb_layout_preview_controls_hidden),
                controlsVisible = false,
                chapterSlot = previewState.chapterSlotWhenControlsHidden,
                showBottomThinProgress = previewState.showBottomProgressInFullscreenHidden,
                progressProvider = { progressAnim.value },
                peakCurveAlphaProvider = { 0f },
                chapterColor = chapterAccent,
                bottomProgressColor = bottomLineAccent,
                modifier = Modifier.weight(1f),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LayoutPreviewLegendRow(
                swatch = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(3) { index ->
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(
                                        if (chapterDisplayMode == ChapterDisplayMode.HIDDEN) {
                                            AppContentColors.secondaryText().copy(alpha = 0.25f)
                                        } else if (index == 0) {
                                            chapterAccent
                                        } else {
                                            chapterAccent.copy(alpha = 0.45f)
                                        },
                                    ),
                            )
                        }
                    }
                },
                text = resolveChapterLegendText(chapterDisplayMode, chapterBarPosition),
            )
            LayoutPreviewLegendRow(
                swatch = {
                    Box(
                        modifier = Modifier
                            .width(19.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(
                                if (bottomProgressBehavior == BottomProgressBehavior.ALWAYS_HIDE) {
                                    AppContentColors.secondaryText().copy(alpha = 0.25f)
                                } else {
                                    bottomLineAccent
                                },
                            ),
                    )
                },
                text = resolveBottomProgressLegendText(bottomProgressBehavior),
            )
        }
    }
}

@Composable
private fun MiniPlayerLayoutFrame(
    caption: String,
    controlsVisible: Boolean,
    chapterSlot: PreviewChapterSlot,
    showBottomThinProgress: Boolean,
    progressProvider: () -> Float,
    peakCurveAlphaProvider: () -> Float,
    chapterColor: Color,
    bottomProgressColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(AppShapes.container(ContainerLevel.Tag))
                .background(Color(0xFF1A1D26))
                .border(
                    width = 0.75.dp,
                    color = Color.White.copy(alpha = 0.12f),
                    shape = AppShapes.container(ContainerLevel.Tag),
                ),
        ) {
            if (controlsVisible) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(14.dp)
                        .background(Color.Black.copy(alpha = 0.42f))
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.55f)),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.5f)),
                    )
                }
            }

            if (chapterSlot == PreviewChapterSlot.TOP) {
                MiniAnimatedChapterStrip(
                    color = chapterColor,
                    progressProvider = progressProvider,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            top = if (controlsVisible) 16.dp else 5.dp,
                            start = 6.dp,
                            end = 6.dp,
                        ),
                )
            }

            // 字幕参考线：帮助判断底部章节条是否靠近字幕区
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (controlsVisible) 24.dp else 11.dp)
                    .fillMaxWidth(0.46f)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f)),
            )

            if (chapterSlot == PreviewChapterSlot.BOTTOM) {
                MiniAnimatedChapterStrip(
                    color = chapterColor,
                    progressProvider = progressProvider,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = if (controlsVisible) 16.dp else 6.dp,
                            start = 6.dp,
                            end = 6.dp,
                        ),
                )
            }

            if (controlsVisible) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                    ) {
                        val peakAlpha = peakCurveAlphaProvider()
                        if (peakAlpha > 0.01f) {
                            val peakPath = Path().apply {
                                val baseline = size.height - 2.dp.toPx()
                                moveTo(0f, baseline)
                                val count = PREVIEW_PEAK_CURVE_POINTS.size
                                for (i in 0 until count) {
                                    val x = size.width * i / (count - 1).coerceAtLeast(1)
                                    val y = baseline - (baseline * 0.85f * PREVIEW_PEAK_CURVE_POINTS[i])
                                    lineTo(x, y)
                                }
                                lineTo(size.width, baseline)
                                close()
                            }
                            drawPath(
                                path = peakPath,
                                color = chapterColor.copy(alpha = 0.45f * peakAlpha),
                            )
                        }
                        val barY = size.height - 2.dp.toPx()
                        val barH = 2.dp.toPx()
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.28f),
                            topLeft = Offset(0f, barY),
                            size = Size(size.width, barH),
                            cornerRadius = CornerRadius(barH / 2f, barH / 2f),
                        )
                        val progress = progressProvider().coerceIn(0f, 1f)
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.9f),
                            topLeft = Offset(0f, barY),
                            size = Size(size.width * progress, barH),
                            cornerRadius = CornerRadius(barH / 2f, barH / 2f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.65f)),
                        )
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(Color.White.copy(alpha = 0.55f)),
                        )
                    }
                }
            }

            if (showBottomThinProgress) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp),
                ) {
                    drawRect(color = bottomProgressColor.copy(alpha = 0.28f))
                    val progress = progressProvider().coerceIn(0f, 1f)
                    drawRect(
                        color = bottomProgressColor,
                        size = Size(size.width * progress, size.height),
                    )
                }
            }
        }

        AppText(
            text = caption,
            style = MaterialTheme.typography.labelSmall,
            color = AppContentColors.secondaryText(),
        )
    }
}

@Composable
private fun MiniAnimatedChapterStrip(
    color: Color,
    progressProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp),
    ) {
        val gap = 2.dp.toPx()
        val segmentCount = PREVIEW_CHAPTER_BOUNDS.size - 1
        val totalGaps = gap * (segmentCount - 1)
        val usableWidth = (size.width - totalGaps).coerceAtLeast(1f)
        val progress = progressProvider().coerceIn(0f, 1f)
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        var x = 0f
        for (i in 0 until segmentCount) {
            val startFrac = PREVIEW_CHAPTER_BOUNDS[i]
            val endFrac = PREVIEW_CHAPTER_BOUNDS[i + 1]
            val segWidth = usableWidth * (endFrac - startFrac)
            drawRoundRect(
                color = color.copy(alpha = 0.30f),
                topLeft = Offset(x, 0f),
                size = Size(segWidth, size.height),
                cornerRadius = radius,
            )
            val fillFrac = ((progress - startFrac) / (endFrac - startFrac)).coerceIn(0f, 1f)
            if (fillFrac > 0f) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, 0f),
                    size = Size(segWidth * fillFrac, size.height),
                    cornerRadius = radius,
                )
            }
            x += segWidth + gap
        }
    }
}

@Composable
private fun LayoutPreviewLegendRow(
    swatch: @Composable () -> Unit,
    text: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.width(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            swatch()
        }
        AppText(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = AppContentColors.secondaryText(),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun resolveChapterLegendText(
    mode: ChapterDisplayMode,
    position: ChapterBarPosition,
): String = when (mode) {
    ChapterDisplayMode.HIDDEN -> stringResource(R.string.pb_layout_preview_chapter_hidden)
    ChapterDisplayMode.WITH_CONTROLS -> when (position) {
        ChapterBarPosition.TOP -> stringResource(R.string.pb_layout_preview_chapter_top_controls)
        ChapterBarPosition.BOTTOM -> stringResource(R.string.pb_layout_preview_chapter_bottom_controls)
    }
    ChapterDisplayMode.PERSISTENT -> when (position) {
        ChapterBarPosition.TOP -> stringResource(R.string.pb_layout_preview_chapter_top_persistent)
        ChapterBarPosition.BOTTOM -> stringResource(R.string.pb_layout_preview_chapter_bottom_persistent)
    }
}

@Composable
private fun resolveBottomProgressLegendText(
    behavior: BottomProgressBehavior,
): String = when (behavior) {
    BottomProgressBehavior.ALWAYS_SHOW -> stringResource(R.string.pb_layout_preview_bottom_prog_always)
    BottomProgressBehavior.ALWAYS_HIDE -> stringResource(R.string.pb_layout_preview_bottom_prog_hide)
    BottomProgressBehavior.ONLY_SHOW_FULLSCREEN -> stringResource(R.string.pb_layout_preview_bottom_prog_fs_only)
    BottomProgressBehavior.ONLY_HIDE_FULLSCREEN -> stringResource(R.string.pb_layout_preview_bottom_prog_inline_only)
}

/**
 * 全屏画面比例实时形变示意图：在 21:9 模拟宽屏中展示 16:9 原片的裁切、留边与拉伸差异。
 */
@Composable
internal fun FullscreenAspectRatioLivePreview(
    aspectRatio: FullscreenAspectRatio,
    modifier: Modifier = Modifier,
) {
    val geometry = remember(aspectRatio) { resolveFullscreenAspectRatioPreviewGeometry(aspectRatio) }
    val animWidth = animateFloatAsState(
        targetValue = geometry.widthFraction,
        animationSpec = AppMotionTokens.standardSpec(),
        label = "aspect_preview_w",
    )
    val animHeight = animateFloatAsState(
        targetValue = geometry.heightFraction,
        animationSpec = AppMotionTokens.standardSpec(),
        label = "aspect_preview_h",
    )
    val accent = AppContentColors.accent()
    val containerColor = AppSurfaceTokens.groupedListContainer()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
            .clip(AppShapes.container(ContainerLevel.Field))
            .background(containerColor)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(106.dp)
                .height(48.dp)
                .clip(AppShapes.container(ContainerLevel.Tag))
                .background(Color(0xFF12141B))
                .border(
                    width = 0.75.dp,
                    color = Color.White.copy(alpha = 0.16f),
                    shape = AppShapes.container(ContainerLevel.Tag),
                )
                .clipToBounds()
                .clearAndSetSemantics {},
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width * animWidth.value
                val h = size.height * animHeight.value
                val left = (size.width - w) / 2f
                val top = (size.height - h) / 2f
                drawRect(
                    color = accent.copy(alpha = 0.28f),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                )
                drawRect(
                    color = accent.copy(alpha = 0.85f),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    style = Stroke(width = 1.25.dp.toPx()),
                )
                // 参考圆/椭圆：拉伸时明显变成椭圆，便于一眼辨别形变
                val rx = w * 0.22f
                val ry = h * 0.34f
                drawOval(
                    color = Color.White.copy(alpha = 0.78f),
                    topLeft = Offset(size.width / 2f - rx, size.height / 2f - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
                // 顶部/底部边缘参考点：裁剪模式时会被裁到视口外
                val markerInset = 4.dp.toPx()
                drawLine(
                    color = Color.White.copy(alpha = 0.5f),
                    start = Offset(left + w * 0.3f, top + markerInset),
                    end = Offset(left + w * 0.7f, top + markerInset),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.5f),
                    start = Offset(left + w * 0.3f, top + h - markerInset),
                    end = Offset(left + w * 0.7f, top + h - markerInset),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AppText(
                text = stringResource(R.string.pb_aspect_preview_title),
                style = appSectionLabelTextStyle(),
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
            AppText(
                text = when {
                    geometry.stretchesContent -> stringResource(R.string.pb_aspect_preview_stretch)
                    geometry.cropsEdges -> stringResource(R.string.pb_aspect_preview_crop)
                    else -> stringResource(R.string.pb_aspect_preview_fit)
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

/**
 * 全屏操控按钮（居中播放键 / 左侧锁屏 / 右侧截图）位置实时示意图。
 */
@Composable
internal fun FullscreenButtonsLayoutLivePreview(
    showCenterPlay: Boolean,
    showLock: Boolean,
    showScreenshot: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = AppContentColors.accent()
    val containerColor = AppSurfaceTokens.groupedListContainer()
    val enterAnim = fadeIn(AppMotionTokens.standardSpec()) + scaleIn(AppMotionTokens.standardSpec(), initialScale = 0.8f)
    val exitAnim = fadeOut(AppMotionTokens.standardSpec()) + scaleOut(AppMotionTokens.standardSpec(), targetScale = 0.8f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
            .clip(AppShapes.container(ContainerLevel.Field))
            .background(containerColor)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(106.dp)
                .height(60.dp)
                .clip(AppShapes.container(ContainerLevel.Tag))
                .background(Color(0xFF1A1D26))
                .border(
                    width = 0.75.dp,
                    color = Color.White.copy(alpha = 0.14f),
                    shape = AppShapes.container(ContainerLevel.Tag),
                )
                .padding(horizontal = 6.dp, vertical = 5.dp)
                .clearAndSetSemantics {},
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = showLock,
                enter = enterAnim,
                exit = exitAnim,
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(accent.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = showCenterPlay,
                enter = enterAnim,
                exit = exitAnim,
                modifier = Modifier.align(Alignment.Center),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = showScreenshot,
                enter = enterAnim,
                exit = exitAnim,
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(accent.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.Camera,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AppText(
                text = stringResource(R.string.pb_buttons_preview_title),
                style = appSectionLabelTextStyle(),
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
            AppText(
                text = stringResource(R.string.pb_buttons_preview_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}

/**
 * 全屏顶栏信息（在线观看人数 / 电量 / 时间 / 顶栏互动按钮）位置实时示意图。
 */
@Composable
internal fun FullscreenTopInfoLayoutLivePreview(
    showOnlineCount: Boolean,
    showBattery: Boolean,
    showTime: Boolean,
    showActionItems: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = AppContentColors.accent()
    val containerColor = AppSurfaceTokens.groupedListContainer()
    val enterAnim = fadeIn(AppMotionTokens.standardSpec()) + scaleIn(AppMotionTokens.standardSpec(), initialScale = 0.85f)
    val exitAnim = fadeOut(AppMotionTokens.standardSpec()) + scaleOut(AppMotionTokens.standardSpec(), targetScale = 0.85f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
            .clip(AppShapes.container(ContainerLevel.Field))
            .background(containerColor)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(112.dp)
                .height(64.dp)
                .clip(AppShapes.container(ContainerLevel.Tag))
                .background(Color(0xFF1A1D26))
                .border(
                    width = 0.75.dp,
                    color = Color.White.copy(alpha = 0.14f),
                    shape = AppShapes.container(ContainerLevel.Tag),
                )
                .padding(horizontal = 6.dp, vertical = 5.dp)
                .clearAndSetSemantics {},
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(3.5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.75f)),
                        )
                        AnimatedVisibility(
                            visible = showOnlineCount,
                            enter = enterAnim,
                            exit = exitAnim,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(accent.copy(alpha = 0.85f))
                                    .padding(horizontal = 3.dp, vertical = 1.dp),
                            ) {
                                AppText(
                                    text = "1.2k",
                                    fontSize = 6.sp,
                                    lineHeight = 7.sp,
                                    color = Color.White,
                                    tapToCopyEnabled = false,
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnimatedVisibility(
                            visible = showBattery,
                            enter = enterAnim,
                            exit = exitAnim,
                        ) {
                            AppText(
                                text = "88%",
                                fontSize = 6.5.sp,
                                lineHeight = 8.sp,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                tapToCopyEnabled = false,
                            )
                        }
                        AnimatedVisibility(
                            visible = showTime,
                            enter = enterAnim,
                            exit = exitAnim,
                        ) {
                            AppText(
                                text = "12:00",
                                fontSize = 6.5.sp,
                                lineHeight = 8.sp,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                tapToCopyEnabled = false,
                            )
                        }
                    }
                }
                AnimatedVisibility(
                    visible = showActionItems,
                    enter = enterAnim,
                    exit = exitAnim,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.82f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppIcon(
                                    imageVector = Icons.Outlined.ThumbUp,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(7.dp),
                                )
                            }
                        }
                    }
                }
            }
            // 底部控制条占位
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            AppText(
                text = stringResource(R.string.pb_top_info_preview_title),
                style = appSectionLabelTextStyle(),
                fontWeight = FontWeight.SemiBold,
                color = AppContentColors.primaryText(),
            )
            AppText(
                text = stringResource(R.string.pb_top_info_preview_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
    }
}
