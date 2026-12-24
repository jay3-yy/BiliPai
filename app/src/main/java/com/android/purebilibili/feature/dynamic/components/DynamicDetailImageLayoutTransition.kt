package com.android.purebilibili.feature.dynamic.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import coil3.network.httpHeaders
import coil3.request.crossfade
import com.android.purebilibili.core.store.SettingsManager.DynamicDetailImageLayout
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.motion.continuityTween
import com.android.purebilibili.core.ui.motion.emphasizedEnterTween
import com.android.purebilibili.core.ui.motion.emphasizedExitTween
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.data.model.response.OpusContentBlock
import com.android.purebilibili.data.model.response.OpusPic
import kotlin.math.roundToInt

private const val DETAIL_LAYOUT_ICON_TRANSITION_MS = 180
private const val DETAIL_LAYOUT_CONTENT_ENTER_MS = 220
private const val DETAIL_LAYOUT_CONTENT_EXIT_MS = 140
private const val DETAIL_LAYOUT_SIZE_TRANSITION_MS = 260
private const val MORPH_SPRING_DAMPING = 0.88f
private const val MORPH_SPRING_STIFFNESS = 320f
private const val MORPH_VISIBILITY_THRESHOLD = 0.0005f

private val MorphProgressSpring = spring<Float>(
    dampingRatio = MORPH_SPRING_DAMPING,
    stiffness = MORPH_SPRING_STIFFNESS,
    visibilityThreshold = MORPH_VISIBILITY_THRESHOLD,
)

@Immutable
internal data class DynamicImageMorphFrame(
    val totalHeightPx: Int,
    val itemBounds: List<IntRect>,
)

@Immutable
internal data class ContiguousOpusImageRun(
    val prefixBlocks: List<OpusContentBlock>,
    val images: List<OpusPic>,
    val suffixBlocks: List<OpusContentBlock>,
)

/**
 * 若图文正文中的所有图片块构成单一连续区间（无穿插文字/带图分割线），
 * 则拆为「静止前文 + 可无缝形变图片组 + 静止后文」，避免切换排版时连带文字一起闪烁或缩放。
 */
internal fun extractContiguousOpusImageRun(
    blocks: List<OpusContentBlock>,
): ContiguousOpusImageRun? {
    if (blocks.isEmpty()) return null
    var firstImage = -1
    var lastImage = -1
    val images = mutableListOf<OpusPic>()
    for (index in blocks.indices) {
        when (val block = blocks[index]) {
            is OpusContentBlock.Image -> {
                if (firstImage == -1) firstImage = index
                if (lastImage != -1 && index != lastImage + 1) return null
                lastImage = index
                images.add(block.pic)
            }
            is OpusContentBlock.Divider -> if (block.pic != null) return null
            else -> Unit
        }
    }
    if (images.isEmpty() || firstImage < 0 || lastImage < firstImage) return null
    return ContiguousOpusImageRun(
        prefixBlocks = blocks.subList(0, firstImage),
        images = images,
        suffixBlocks = blocks.subList(lastImage + 1, blocks.size),
    )
}

/**
 * 计算宫格（progress = 0）与竖排全宽大图（progress = 1）之间的连续几何插值。
 * 与 [DrawGridV2] 和展开列表的几何规则严格一致，保证起止两帧像素对齐。
 */
internal fun computeDynamicImageMorphFrame(
    containerWidthPx: Int,
    images: List<OpusPic>,
    gridSpacingPx: Int,
    expandedSpacingPx: Int,
    progress: Float,
): DynamicImageMorphFrame {
    if (containerWidthPx <= 0 || images.isEmpty()) {
        return DynamicImageMorphFrame(totalHeightPx = 0, itemBounds = emptyList())
    }
    val clamped = progress.coerceIn(0f, 1f)
    val count = images.size
    val columns = resolveDrawGridColumnCount(count)
    val isSingle = count == 1

    val cellSizePx = if (isSingle) {
        containerWidthPx
    } else {
        ((containerWidthPx - gridSpacingPx * (columns - 1)).coerceAtLeast(1)) / columns
    }

    var expandedY = 0
    val bounds = ArrayList<IntRect>(count)
    var gridTotalHeight = 0

    for (index in images.indices) {
        val pic = images[index]
        val gx: Int
        val gy: Int
        val gw: Int
        val gh: Int
        if (isSingle) {
            val widthFraction = resolveSingleImageWidthFraction(pic.width, pic.height)
            val aspectRatio = resolveSingleImageAspectRatio(pic.width, pic.height)
            gx = 0
            gy = 0
            gw = (containerWidthPx * widthFraction).roundToInt().coerceAtLeast(1)
            gh = (gw / aspectRatio).roundToInt().coerceAtLeast(1)
            gridTotalHeight = gh
        } else {
            val row = index / columns
            val col = index % columns
            gx = col * (cellSizePx + gridSpacingPx)
            gy = row * (cellSizePx + gridSpacingPx)
            gw = cellSizePx
            gh = cellSizePx
            val rowBottom = gy + gh
            if (rowBottom > gridTotalHeight) gridTotalHeight = rowBottom
        }

        val expandedAspect = if (pic.width > 0 && pic.height > 0) {
            pic.width.toFloat() / pic.height.toFloat()
        } else {
            4f / 3f
        }
        val ex = 0
        val ey = expandedY
        val ew = containerWidthPx
        val eh = (containerWidthPx / expandedAspect).roundToInt().coerceAtLeast(1)
        expandedY += eh + if (index < count - 1) expandedSpacingPx else 0

        val x = lerpInt(gx, ex, clamped)
        val y = lerpInt(gy, ey, clamped)
        val w = lerpInt(gw, ew, clamped).coerceAtLeast(1)
        val h = lerpInt(gh, eh, clamped).coerceAtLeast(1)
        bounds.add(IntRect(left = x, top = y, right = x + w, bottom = y + h))
    }

    val totalHeight = lerpInt(gridTotalHeight, expandedY, clamped).coerceAtLeast(0)
    return DynamicImageMorphFrame(totalHeightPx = totalHeight, itemBounds = bounds)
}

private fun lerpFloat(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction

private fun lerpInt(start: Int, end: Int, fraction: Float): Int =
    (start + (end - start) * fraction).roundToInt()

/** 动态详情右上角图片排版切换图标：固定居中无容器尺寸抖动。 */
@Composable
internal fun DynamicDetailImageLayoutIconTransition(
    layout: DynamicDetailImageLayout,
    content: @Composable (DynamicDetailImageLayout) -> Unit,
) {
    val motionEnabled = LocalComponentMotionEnabled.current && !rememberSystemReduceMotion()
    if (!motionEnabled) {
        content(layout)
        return
    }
    AnimatedContent(
        targetState = layout,
        contentAlignment = Alignment.Center,
        transitionSpec = {
            (fadeIn(animationSpec = emphasizedEnterTween(DETAIL_LAYOUT_ICON_TRANSITION_MS)) +
                scaleIn(
                    initialScale = 0.86f,
                    animationSpec = emphasizedEnterTween(DETAIL_LAYOUT_ICON_TRANSITION_MS),
                )) togetherWith
                (fadeOut(animationSpec = emphasizedExitTween(DETAIL_LAYOUT_ICON_TRANSITION_MS)) +
                    scaleOut(
                        targetScale = 0.86f,
                        animationSpec = emphasizedExitTween(DETAIL_LAYOUT_ICON_TRANSITION_MS),
                    )) using null
        },
        label = "dynamicDetailImageLayoutIcon",
    ) { targetLayout ->
        content(targetLayout)
    }
}

/**
 * 同一组 [PageAwareAsyncImage] 实例在宫格与竖排大图之间做连续几何形变：
 * - 不销毁、不重建图片节点，不重新触发 Coil crossfade；
 * - 无模糊脉冲与缩放双影；
 * - 进度只在 layout/graphicsLayer 阶段读取，避免逐帧重组。
 */
@Composable
internal fun DynamicOpusImageLayoutMorph(
    images: List<OpusPic>,
    layout: DynamicDetailImageLayout,
    enabled: Boolean,
    contentDescription: String,
    gridCornerRadiusDp: Float,
    expandedCornerRadiusDp: Float,
    expandedSpacing: Dp,
    previewSourceRects: MutableMap<Int, androidx.compose.ui.geometry.Rect>,
    onImageClick: (index: Int, anchor: ImagePreviewSourceAnchor?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (images.isEmpty()) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val motionEnabled = enabled && LocalComponentMotionEnabled.current && !rememberSystemReduceMotion()
    val targetProgress = if (layout == DynamicDetailImageLayout.EXPANDED) 1f else 0f
    val progressState = if (motionEnabled) {
        animateFloatAsState(
            targetValue = targetProgress,
            animationSpec = MorphProgressSpring,
            label = "dynamicImageLayoutMorphProgress",
        )
    } else {
        remember(targetProgress) { androidx.compose.runtime.mutableFloatStateOf(targetProgress) }
    }
    val gridSpacingPx = with(density) { resolveDrawGridSpacingDp().dp.roundToPx() }
    val expandedSpacingPx = with(density) { expandedSpacing.roundToPx() }
    val galleryRects = remember(images) { mutableMapOf<Int, androidx.compose.ui.geometry.Rect>() }
    val isSingleImage = images.size == 1

    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            images.forEachIndexed { index, pic ->
                val imageRectState = rememberImagePreviewSourceRect()
                val cacheKey = remember(pic.url) {
                    resolveImagePreviewPlaceholderCacheKey(pic.url) ?: pic.url
                }
                val imageRequest = remember(context, cacheKey) {
                    coil3.request.ImageRequest.Builder(context)
                        .data(cacheKey)
                        .memoryCacheKey(cacheKey)
                        .placeholderMemoryCacheKey(cacheKey)
                        .httpHeaders(DYNAMIC_BILIBILI_REFERER_HEADERS)
                        .crossfade(false)
                        .build()
                }
                val sourceHidden = isImagePreviewSourceHidden(sourceKey = cacheKey) { imageRectState.value }
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            val radiusDp = lerpFloat(
                                gridCornerRadiusDp,
                                expandedCornerRadiusDp,
                                progressState.value,
                            )
                            shape = RoundedCornerShape(radiusDp.dp)
                            clip = true
                        }
                        .imagePreviewSourceBounds(imageRectState)
                        .imagePreviewGallerySourceBounds(
                            target = previewSourceRects,
                            pageIndex = index,
                        )
                        .imagePreviewGallerySourceBounds(
                            target = galleryRects,
                            pageIndex = index,
                        )
                        .alpha(if (sourceHidden) 0f else 1f)
                        .appActionClickable(
                            interactionSource = null,
                            indication = null,
                            enabled = !sourceHidden,
                        ) {
                            val currentCorner = lerpFloat(
                                gridCornerRadiusDp,
                                expandedCornerRadiusDp,
                                progressState.value,
                            )
                            val anchor = imageRectState.value?.let { rect ->
                                ImagePreviewSourceAnchor(
                                    rect = rect,
                                    cornerRadiusDp = currentCorner,
                                    galleryRects = galleryRects.toMap(),
                                    sourceKey = cacheKey,
                                )
                            }
                            prepareImagePreviewSourceTransition(anchor?.rect, cacheKey)
                            onImageClick(index, anchor)
                        },
                ) {
                    PageAwareAsyncImage(
                        dimInDarkTheme = true,
                        model = imageRequest,
                        contentDescription = contentDescription,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = if (isSingleImage) ContentScale.Fit else ContentScale.Crop,
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val widthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
        val frame = computeDynamicImageMorphFrame(
            containerWidthPx = widthPx,
            images = images,
            gridSpacingPx = gridSpacingPx,
            expandedSpacingPx = expandedSpacingPx,
            progress = progressState.value,
        )
        val placeables = measurables.mapIndexed { index, measurable ->
            val rect = frame.itemBounds.getOrNull(index)
            val childW = rect?.width ?: 1
            val childH = rect?.height ?: 1
            measurable.measure(Constraints.fixed(childW, childH))
        }
        layout(width = widthPx, height = frame.totalHeightPx) {
            placeables.forEachIndexed { index, placeable ->
                val rect = frame.itemBounds.getOrNull(index) ?: return@forEachIndexed
                placeable.placeRelative(rect.left, rect.top)
            }
        }
    }
}

/**
 * 图文混排（图片被文字/带图分割线打断）回退过渡容器：
 * 仅做顶部对齐的纯净交叉淡入淡出与同步高度伸缩，不再叠加量化模糊脉冲和缩放重影。
 */
@Composable
internal fun DynamicDetailImageLayoutContentTransition(
    layout: DynamicDetailImageLayout,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(DynamicDetailImageLayout) -> Unit,
) {
    val motionEnabled = enabled && LocalComponentMotionEnabled.current && !rememberSystemReduceMotion()
    if (!motionEnabled) {
        Column(modifier = modifier.fillMaxWidth()) {
            content(layout)
        }
        return
    }
    AnimatedContent(
        targetState = layout,
        contentAlignment = Alignment.TopStart,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            fadeIn(animationSpec = continuityTween(DETAIL_LAYOUT_CONTENT_ENTER_MS)) togetherWith
                fadeOut(animationSpec = emphasizedExitTween(DETAIL_LAYOUT_CONTENT_EXIT_MS)) using
                SizeTransform(
                    clip = true,
                    sizeAnimationSpec = { _, _ -> continuityTween(DETAIL_LAYOUT_SIZE_TRANSITION_MS) },
                )
        },
        label = "dynamicDetailImageLayoutContent",
    ) { targetLayout ->
        Column(modifier = Modifier.fillMaxWidth()) {
            content(targetLayout)
        }
    }
}
