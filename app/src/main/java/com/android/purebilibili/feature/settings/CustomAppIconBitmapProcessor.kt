package com.android.purebilibili.feature.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import com.android.purebilibili.core.store.CUSTOM_APP_ICON_DECODE_MAX_SIDE_PX
import com.android.purebilibili.core.store.CUSTOM_APP_ICON_LAYER_SIZE_PX
import com.android.purebilibili.core.store.loadCustomAppIconLayer
import com.android.purebilibili.core.store.resolveCustomAppIconCenterCrop
import com.android.purebilibili.core.store.resolveCustomAppIconDecodeSampleSize
import com.android.purebilibili.core.store.resolveCustomAppIconVisibleInsetPx
import com.android.purebilibili.core.store.resolveCustomAppIconVisibleSizePx
import com.android.purebilibili.core.store.saveCustomAppIconLayer
import com.android.purebilibili.core.util.Logger
import kotlin.math.roundToInt

private const val TAG = "CustomAppIconProcessor"

/**
 * 把用户选择的任意图片加工成自适应图标图层（108dp，432px）：
 * - 中央 72dp 可见区放完整的正方形居中裁切，桌面遮罩后就是用户选的图片；
 * - 外层 18dp 出血区由 BitmapShader CLAMP 自然延展（源图未裁掉的部分继续延伸，超出源图则钳制边缘像素），
 *   启动器视差动效露出出血区时不会出现重复小图或接缝。
 */
fun buildCustomAppIconAdaptiveLayer(
    source: Bitmap,
    layerSizePx: Int = CUSTOM_APP_ICON_LAYER_SIZE_PX,
): Bitmap? {
    if (layerSizePx <= 0) return null
    val crop = resolveCustomAppIconCenterCrop(source.width, source.height) ?: return null
    val inset = resolveCustomAppIconVisibleInsetPx(layerSizePx)
    val visibleSize = resolveCustomAppIconVisibleSizePx(layerSizePx)
    if (visibleSize <= 0) return null

    val layer = Bitmap.createBitmap(layerSizePx, layerSizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(layer)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    val scale = visibleSize.toFloat() / crop.size
    val matrix = Matrix().apply {
        postScale(scale, scale)
        postTranslate(inset - crop.left * scale, inset - crop.top * scale)
    }
    paint.shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        setLocalMatrix(matrix)
    }
    canvas.drawRect(0f, 0f, layerSizePx.toFloat(), layerSizePx.toFloat(), paint)
    return layer
}

/** 从图层裁出桌面实际可见的中央正方形，用于设置页预览。 */
fun cropCustomAppIconPreview(layer: Bitmap): Bitmap? {
    if (layer.width != layer.height || layer.width <= 0) return null
    val inset = resolveCustomAppIconVisibleInsetPx(layer.width)
    val size = resolveCustomAppIconVisibleSizePx(layer.width)
    if (size <= 0 || inset + size > layer.width) return null
    return Bitmap.createBitmap(layer, inset, inset, size, size)
}

fun decodeCustomAppIconSource(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodeModern(context, uri)
        } else {
            decodeLegacy(context, uri)
        }
    } catch (error: Exception) {
        Logger.w(TAG, "Unable to decode selected image", error)
        null
    }
}

/** 从相册 URI 生成自定义图标并落盘；返回生成的图层（供立即添加/更新桌面图标），失败返回 null。 */
fun saveCustomAppIconFromUri(context: Context, uri: Uri): Bitmap? {
    val source = decodeCustomAppIconSource(context, uri) ?: return null
    val layer = try {
        buildCustomAppIconAdaptiveLayer(source)
    } finally {
        source.recycle()
    } ?: return null
    if (!saveCustomAppIconLayer(context, layer)) {
        layer.recycle()
        return null
    }
    return layer
}

/** 读取已保存的自定义图标并裁成桌面可见区域，供设置页预览。 */
fun loadCustomAppIconPreview(context: Context): Bitmap? {
    val layer = loadCustomAppIconLayer(context) ?: return null
    return try {
        cropCustomAppIconPreview(layer)
    } finally {
        layer.recycle()
    }
}

@RequiresApi(Build.VERSION_CODES.P)
private fun decodeModern(context: Context, uri: Uri): Bitmap? {
    val imageSource = ImageDecoder.createSource(context.contentResolver, uri)
    return ImageDecoder.decodeBitmap(imageSource) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val width = info.size.width
        val height = info.size.height
        val maxSide = maxOf(width, height)
        if (width > 0 && height > 0 && maxSide > CUSTOM_APP_ICON_DECODE_MAX_SIDE_PX) {
            val scale = CUSTOM_APP_ICON_DECODE_MAX_SIDE_PX.toFloat() / maxSide
            decoder.setTargetSize(
                (width * scale).roundToInt().coerceAtLeast(1),
                (height * scale).roundToInt().coerceAtLeast(1),
            )
        }
    }
}

@Suppress("DEPRECATION")
private fun decodeLegacy(context: Context, uri: Uri): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    } ?: return null
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val options = BitmapFactory.Options().apply {
        inSampleSize = resolveCustomAppIconDecodeSampleSize(bounds.outWidth, bounds.outHeight)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)
    } ?: return null

    val rotationDegrees = runCatching {
        resolver.openInputStream(uri)?.use { stream ->
            val orientation = android.media.ExifInterface(stream).getAttributeInt(
                android.media.ExifInterface.TAG_ORIENTATION,
                android.media.ExifInterface.ORIENTATION_NORMAL,
            )
            when (orientation) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
    }.getOrDefault(0f)
    if (rotationDegrees == 0f) return decoded

    val matrix = Matrix().apply { postRotate(rotationDegrees) }
    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    if (rotated !== decoded) decoded.recycle()
    return rotated
}
