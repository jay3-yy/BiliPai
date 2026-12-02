package com.android.purebilibili.core.ui.transition

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil

private const val VIDEO_CARD_BLUR_LARGE_SURFACE_PIXELS = 3_200_000f
private const val VIDEO_CARD_BLUR_ULTRA_SURFACE_PIXELS = 5_500_000f

/**
 * 明显模糊时缩小效果纹理；清晰交接仍使用原始分辨率，半径始终以屏幕像素定义。
 * 手机常见 ~2.6MP 保持 0.5x；平板/高分折叠屏（>=3.2MP / >=5.5MP）在强模糊下进一步降采样，
 * 让大屏离屏模糊像素预算与手机保持同一量级。
 */
internal fun resolveVideoCardBlurRasterScale(
    blurRadiusPx: Float,
    sourceSize: Size = Size.Zero,
): Float {
    if (!blurRadiusPx.isFinite() || blurRadiusPx <= 6f) return 1f
    val pixels = if (
        sourceSize.width.isFinite() && sourceSize.height.isFinite() &&
        sourceSize.width > 0f && sourceSize.height > 0f
    ) {
        sourceSize.width * sourceSize.height
    } else {
        0f
    }
    return when {
        pixels >= VIDEO_CARD_BLUR_ULTRA_SURFACE_PIXELS && blurRadiusPx >= 18f -> 0.33f
        pixels >= VIDEO_CARD_BLUR_LARGE_SURFACE_PIXELS && blurRadiusPx >= 12f -> 0.375f
        else -> 0.5f
    }
}

internal fun resolveVideoCardBlurRasterSize(size: Size, scale: Float): IntSize = IntSize(
    width = ceil(size.width * scale).toInt().coerceAtLeast(1),
    height = ceil(size.height * scale).toInt().coerceAtLeast(1),
)

/** 图层补偿缩放的轴心仍须位于原页面坐标，不能随纹理分辨率漂移。 */
internal fun resolveVideoCardBlurRasterTranslation(pivot: Offset, rasterScale: Float): Offset =
    pivot * (1f - rasterScale)
