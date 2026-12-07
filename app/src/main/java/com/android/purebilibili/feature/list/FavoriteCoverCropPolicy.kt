package com.android.purebilibili.feature.list

import com.android.purebilibili.data.model.response.FavoriteResourceData
import kotlin.math.roundToInt

internal const val FAVORITE_COVER_ASPECT_RATIO = 16f / 9f
internal const val FAVORITE_COVER_MAX_SCALE = 4f
internal const val FAVORITE_COVER_MAX_OUTPUT_WIDTH = 1280

internal data class FavoriteCoverCropTransform(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
)

internal data class FavoriteCoverCropRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

internal fun clampFavoriteCoverCropTransform(
    transform: FavoriteCoverCropTransform,
    imageWidth: Int,
    imageHeight: Int,
    viewportWidth: Float,
    viewportHeight: Float,
): FavoriteCoverCropTransform {
    if (imageWidth <= 0 || imageHeight <= 0 || viewportWidth <= 0f || viewportHeight <= 0f) {
        return FavoriteCoverCropTransform()
    }
    val clampedScale = transform.scale.coerceIn(1f, FAVORITE_COVER_MAX_SCALE)
    val baseScale = maxOf(viewportWidth / imageWidth.toFloat(), viewportHeight / imageHeight.toFloat())
    val displayWidth = imageWidth * baseScale * clampedScale
    val displayHeight = imageHeight * baseScale * clampedScale
    val maxOffsetX = ((displayWidth - viewportWidth) / 2f).coerceAtLeast(0f)
    val maxOffsetY = ((displayHeight - viewportHeight) / 2f).coerceAtLeast(0f)
    return FavoriteCoverCropTransform(
        scale = clampedScale,
        offsetX = transform.offsetX.coerceIn(-maxOffsetX, maxOffsetX),
        offsetY = transform.offsetY.coerceIn(-maxOffsetY, maxOffsetY),
    )
}

internal fun resolveFavoriteCoverCropRect(
    transform: FavoriteCoverCropTransform,
    imageWidth: Int,
    imageHeight: Int,
    viewportWidth: Float,
    viewportHeight: Float,
): FavoriteCoverCropRect {
    if (imageWidth <= 0 || imageHeight <= 0) {
        return FavoriteCoverCropRect(0, 0, 0, 0)
    }
    if (viewportWidth <= 0f || viewportHeight <= 0f) {
        return FavoriteCoverCropRect(0, 0, imageWidth, imageHeight)
    }
    val clamped = clampFavoriteCoverCropTransform(
        transform = transform,
        imageWidth = imageWidth,
        imageHeight = imageHeight,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
    )
    val baseScale = maxOf(viewportWidth / imageWidth.toFloat(), viewportHeight / imageHeight.toFloat())
    val totalScale = baseScale * clamped.scale
    val displayWidth = imageWidth * totalScale
    val displayHeight = imageHeight * totalScale
    val imgLeft = viewportWidth / 2f + clamped.offsetX - displayWidth / 2f
    val imgTop = viewportHeight / 2f + clamped.offsetY - displayHeight / 2f

    val left = ((-imgLeft) / totalScale).roundToInt().coerceIn(0, (imageWidth - 1).coerceAtLeast(0))
    val top = ((-imgTop) / totalScale).roundToInt().coerceIn(0, (imageHeight - 1).coerceAtLeast(0))
    val width = (viewportWidth / totalScale).roundToInt().coerceIn(1, (imageWidth - left).coerceAtLeast(1))
    val height = (viewportHeight / totalScale).roundToInt().coerceIn(1, (imageHeight - top).coerceAtLeast(1))
    return FavoriteCoverCropRect(left = left, top = top, width = width, height = height)
}

/**
 * 收藏夹封面回填策略：优先使用服务端返回的收藏夹自定义封面（`info.cover`），
 * 仅在收藏夹未设置自定义封面时回退到最新收藏视频的封面，避免新收藏视频覆盖自定义封面。
 */
internal fun resolveFavoriteFolderCoverFromResourceData(
    data: FavoriteResourceData?,
): String {
    if (data == null) return ""
    return data.info?.cover?.trim()?.takeIf { it.isNotEmpty() }
        ?: data.medias?.firstOrNull { it.cover.isNotBlank() }?.cover?.trim().orEmpty()
}
