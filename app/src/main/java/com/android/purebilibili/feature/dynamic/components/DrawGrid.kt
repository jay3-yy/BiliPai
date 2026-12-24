// 文件路径: feature/dynamic/components/DrawGrid.kt
package com.android.purebilibili.feature.dynamic.components

import com.android.purebilibili.core.ui.AppContentColors

import coil3.network.NetworkHeaders
import coil3.network.httpHeaders

import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppIcon

import com.android.purebilibili.core.ui.AppSpacingTokens

import com.android.purebilibili.core.ui.MediaContrastPalette
import com.android.purebilibili.core.ui.rememberAppSparklesIcon

import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.components.appActionClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
//  Material Icons
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import coil3.ImageLoader
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import coil3.imageLoader
import com.android.purebilibili.data.model.response.DrawItem
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.R

/**
 *  图片九宫格V2（支持GIF + 点击预览）
 *  🎨 [优化] 更大圆角、单图大尺寸、多图角标
 *  📍 [新增] 支持返回图片位置用于展开动画
 */
@Composable
fun DrawGridV2(
    items: List<DrawItem>,
    gifImageLoader: ImageLoader,
    maxDisplayImages: Int? = DYNAMIC_FEED_PREVIEW_MAX_IMAGES,
    onImageClick: (Int, Rect?) -> Unit = { _, _ -> },
    onImagePreviewClick: ((Int, ImagePreviewSourceAnchor?) -> Unit)? = null,
) {
    if (items.isEmpty()) return

    val context = LocalContext.current
    val defaultImageLoader = context.imageLoader
    // Plain map of LayoutCoordinates: bounds are resolved lazily on click so scrolling
    // never walks the coordinate tree on every frame.
    val galleryCoords = remember(items) { mutableMapOf<Int, LayoutCoordinates>() }
    val totalCount = items.size  //  保存总图片数
    val displayCount = resolveDrawGridDisplayCount(
        totalImages = totalCount,
        maxDisplayImages = maxDisplayImages
    )
    val displayItems = items.take(displayCount)
    val columns = resolveDrawGridColumnCount(displayItems.size)

    val isSingleImage = displayItems.size == 1
    val gridSpacing = resolveDrawGridSpacingDp().dp
    val cornerRadius = resolveDrawGridCornerRadiusDp().dp

    val density = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availableWidthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
        if (isSingleImage) {
            val singleItem = displayItems.first()
            val widthFraction = resolveSingleImageWidthFraction(
                width = singleItem.width,
                height = singleItem.height
            )
            val aspectRatio = resolveSingleImageAspectRatio(
                width = singleItem.width,
                height = singleItem.height
            )
            val targetWidthPx = if (availableWidthPx > 0) {
                (availableWidthPx * widthFraction).roundToInt().coerceAtLeast(1)
            } else {
                0
            }
            val targetHeightPx = if (targetWidthPx > 0) {
                (targetWidthPx / aspectRatio).roundToInt().coerceAtLeast(1)
            } else {
                0
            }
            DrawGridImage(
                item = singleItem,
                index = 0,
                totalCount = totalCount,
                displayCount = displayItems.size,
                targetWidthPx = targetWidthPx,
                targetHeightPx = targetHeightPx,
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .aspectRatio(aspectRatio),
                gifImageLoader = gifImageLoader,
                defaultImageLoader = defaultImageLoader,
                cornerRadius = cornerRadius,
                scaleMode = resolveDrawGridScaleMode(displayItems.size),
                galleryCoords = galleryCoords,
                onImageClick = onImageClick,
                onImagePreviewClick = onImagePreviewClick,
            )
        } else {
            val spacingPx = with(density) { gridSpacing.roundToPx() }
            val cellSizePx = if (availableWidthPx > 0) {
                ((availableWidthPx - spacingPx * (columns - 1)).coerceAtLeast(1)) / columns
            } else {
                0
            }
            var globalIndex = 0
            Column(verticalArrangement = Arrangement.spacedBy(gridSpacing)) {
                displayItems.chunked(columns).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gridSpacing)
                    ) {
                        row.forEach { item ->
                            val currentIndex = globalIndex++
                            DrawGridImage(
                                item = item,
                                index = currentIndex,
                                totalCount = totalCount,
                                displayCount = displayItems.size,
                                targetWidthPx = cellSizePx,
                                targetHeightPx = cellSizePx,
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                                gifImageLoader = gifImageLoader,
                                defaultImageLoader = defaultImageLoader,
                                cornerRadius = cornerRadius,
                                scaleMode = resolveDrawGridScaleMode(displayItems.size),
                                galleryCoords = galleryCoords,
                                onImageClick = onImageClick,
                                onImagePreviewClick = onImagePreviewClick,
                            )
                        }
                        repeat(columns - row.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawGridImage(
    item: DrawItem,
    index: Int,
    totalCount: Int,
    displayCount: Int,
    targetWidthPx: Int,
    targetHeightPx: Int,
    modifier: Modifier,
    gifImageLoader: ImageLoader,
    defaultImageLoader: ImageLoader,
    cornerRadius: androidx.compose.ui.unit.Dp,
    scaleMode: DrawGridScaleMode,
    galleryCoords: MutableMap<Int, LayoutCoordinates>,
    onImageClick: (Int, Rect?) -> Unit,
    onImagePreviewClick: ((Int, ImagePreviewSourceAnchor?) -> Unit)?,
) {
    val context = LocalContext.current
    val imageUrl = remember(item.src) {
        val rawSrc = item.src.trim()
        when {
            rawSrc.startsWith("https://") -> rawSrc
            rawSrc.startsWith("http://") -> rawSrc.replace("http://", "https://")
            rawSrc.startsWith("//") -> "https:$rawSrc"
            rawSrc.isNotEmpty() -> "https://$rawSrc"
            else -> ""
        }
    }
    val isGif = imageUrl.endsWith(".gif", ignoreCase = true)
    // 仅持有 LayoutCoordinates 引用，点击或校验隐藏时惰性计算 boundsInWindow()，
    // 避免九宫格动态滚动时每帧逐图遍历坐标树。
    val imageCoordsRef = remember { object { var value: LayoutCoordinates? = null } }
    // 预览打开期间隐藏原位卡片，回位落地后恢复。
    // 优先按图片 URL 身份匹配，几何判定仅作无身份键入口的回退，
    // 避免 Dialog 窗口/滚动容器坐标差异导致的"原图残留"。
    val sourceHidden = isImagePreviewSourceHidden(sourceKey = imageUrl) {
        imageCoordsRef.value?.takeIf { it.isAttached }?.boundsInWindow()
    }

    Box(
        modifier = modifier
            .alpha(if (sourceHidden) 0f else 1f)
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .onPlaced { coordinates ->
                imageCoordsRef.value = coordinates
                galleryCoords[index] = coordinates
            }
            .appActionClickable(
                interactionSource = null,
                indication = null,
                enabled = !sourceHidden,
            ) {
                val rect = imageCoordsRef.value?.takeIf { it.isAttached }?.boundsInWindow()
                val resolvedGalleryRects = buildMap(galleryCoords.size) {
                    galleryCoords.forEach { (idx, coords) ->
                        if (coords.isAttached) put(idx, coords.boundsInWindow())
                    }
                }
                val anchor = rect?.let {
                    ImagePreviewSourceAnchor(
                        rect = it,
                        cornerRadiusDp = cornerRadius.value,
                        galleryRects = resolvedGalleryRects,
                        sourceKey = imageUrl,
                    )
                }
                if (onImagePreviewClick != null) {
                    prepareImagePreviewSourceTransition(anchor?.rect, imageUrl)
                }
                onImageClick(index, rect)
                onImagePreviewClick?.invoke(index, anchor)
            },
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl.isNotEmpty()) {
            val decodeSize = remember(displayCount, targetWidthPx, targetHeightPx) {
                resolveDynamicGridDecodeSize(
                    displayCount = displayCount,
                    targetWidthPx = targetWidthPx,
                    targetHeightPx = targetHeightPx,
                )
            }
            val imageRequest = remember(context, imageUrl, decodeSize) {
                coil3.request.ImageRequest.Builder(context)
                    .data(imageUrl)
                    // Reuse this exact source identity as the preview's placeholder key.
                    .memoryCacheKey(imageUrl)
                    .size(decodeSize.widthPx, decodeSize.heightPx)
                    .httpHeaders(DRAW_GRID_BILIBILI_REFERER_HEADERS)
                    // The Hero flight is the only transition; don't fade the source
                    // again if its list item is recreated while the preview is open.
                    .crossfade(false)
                    .build()
            }
            PageAwareAsyncImage(
                model = imageRequest,
                imageLoader = if (isGif) gifImageLoader else defaultImageLoader,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = when (scaleMode) {
                    DrawGridScaleMode.FIT -> ContentScale.Fit
                    DrawGridScaleMode.CROP -> ContentScale.Crop
                }
            )
        } else {
            AppIcon(
                rememberAppSparklesIcon(),
                contentDescription = null,
                modifier = Modifier.size(AppSpacingTokens.DoubleExtraLarge),
                tint = AppContentColors.secondaryText().copy(alpha = 0.5f)
            )
        }

        if (shouldDrawGridShowMoreBadge(index = index, displayCount = displayCount, totalCount = totalCount)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MediaContrastPalette.Scrim.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                AppText(
                    "+${totalCount - displayCount}",
                    color = MediaContrastPalette.Foreground,
                    fontSize = MaterialTheme.typography.titleLarge.fontSize,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            }
        }

        // 实况与长图徽标
        val isLive = !item.live_url.isNullOrBlank()
        if (isLive) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(AppSpacingTokens.ExtraSmall)
                    .background(
                        MediaContrastPalette.Scrim.copy(alpha = 0.6f),
                        RoundedCornerShape(AppSpacingTokens.ExtraSmall)
                    )
                    .padding(
                        horizontal = AppSpacingTokens.Small,
                        vertical = AppSpacingTokens.Micro
                    ),
                horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LivePhotoIcon(enabled = true, tint = MediaContrastPalette.Foreground)
                AppText(
                    stringResource(R.string.dynamic_live_photo_badge),
                    color = MediaContrastPalette.Foreground,
                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
            }
        } else if (displayCount == 1 &&
            shouldShowDrawGridLongImageBadge(width = item.width, height = item.height)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(AppSpacingTokens.ExtraSmall)
                    .background(
                        MediaContrastPalette.Scrim.copy(alpha = 0.5f),
                        RoundedCornerShape(AppSpacingTokens.ExtraSmall)
                    )
                    .padding(
                        horizontal = AppSpacingTokens.ExtraSmall,
                        vertical = AppSpacingTokens.Micro
                    )
            ) {
                AppText(
                    stringResource(R.string.w11_long_image),
                    color = MediaContrastPalette.Foreground,
                    fontSize = MaterialTheme.typography.labelSmall.fontSize
                )
            }
        }
    }
}

private val DRAW_GRID_BILIBILI_REFERER_HEADERS: NetworkHeaders =
    NetworkHeaders.Builder().set("Referer", "https://www.bilibili.com/").build()
