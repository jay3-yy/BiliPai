package com.android.purebilibili.core.ai

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val DEFAULT_AI_IMAGE_MAX_LONG_EDGE = 960
internal const val DEFAULT_AI_IMAGE_MAX_BYTES = 380 * 1024

internal fun resolveScaledImageDimensions(
    width: Int,
    height: Int,
    maxLongEdge: Int = DEFAULT_AI_IMAGE_MAX_LONG_EDGE,
): Pair<Int, Int> {
    val safeW = width.coerceAtLeast(1)
    val safeH = height.coerceAtLeast(1)
    val longEdge = maxOf(safeW, safeH)
    if (longEdge <= maxLongEdge) return safeW to safeH
    val scale = maxLongEdge.toFloat() / longEdge.toFloat()
    val targetW = (safeW * scale).roundToInt().coerceAtLeast(1)
    val targetH = (safeH * scale).roundToInt().coerceAtLeast(1)
    return targetW to targetH
}

internal fun computeImageSampleSize(
    srcWidth: Int,
    srcHeight: Int,
    maxLongEdge: Int = DEFAULT_AI_IMAGE_MAX_LONG_EDGE,
): Int {
    var sample = 1
    var longest = maxOf(srcWidth, srcHeight)
    while (longest / 2 >= maxLongEdge) {
        sample *= 2
        longest /= 2
    }
    return sample.coerceAtLeast(1)
}

/**
 * 从系统相册/文件 Uri 安全降采样读取图片并编码为多模态 JPEG Base64 附件（不将原尺寸大图整张载入内存）。
 * Android 9+ 优先使用 ImageDecoder（原生支持 HEIC/HEIF/AVIF/WebP 与 EXIF 旋转校正），失败时回退 BitmapFactory。
 */
internal suspend fun encodeUriToAiImageAttachment(
    context: Context,
    uri: Uri,
    maxLongEdge: Int = DEFAULT_AI_IMAGE_MAX_LONG_EDGE,
    maxBytes: Int = DEFAULT_AI_IMAGE_MAX_BYTES,
    label: String = "",
): AiImageAttachment? = withContext(Dispatchers.IO) {
    val decoded = decodeUriScaledBitmap(context, uri, maxLongEdge) ?: return@withContext null
    try {
        encodeBitmapToAiImageAttachment(
            source = decoded,
            maxLongEdge = maxLongEdge,
            maxBytes = maxBytes,
            label = label,
        )
    } finally {
        if (!decoded.isRecycled) decoded.recycle()
    }
}

private fun decodeUriScaledBitmap(
    context: Context,
    uri: Uri,
    maxLongEdge: Int,
): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val modernDecoded = runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val (targetW, targetH) = resolveScaledImageDimensions(
                    width = info.size.width,
                    height = info.size.height,
                    maxLongEdge = maxLongEdge,
                )
                decoder.setTargetSize(targetW, targetH)
            }
        }.getOrNull()
        if (modernDecoded != null && modernDecoded.width > 0 && modernDecoded.height > 0) {
            return modernDecoded
        }
    }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsStream = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
        ?: return null
    boundsStream.use { stream ->
        // 注意：inJustDecodeBounds = true 时 decodeStream 固定返回 null，不能用其返回值判空
        BitmapFactory.decodeStream(stream, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = computeImageSampleSize(bounds.outWidth, bounds.outHeight, maxLongEdge)
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }.getOrNull()
}

/**
 * 在后台线程将 Bitmap 等比缩放并压缩为可控体积的 JPEG Base64，避免原图撑爆内存与 Token 费用。
 * 若超高细节截图在初始长边下仍超出体积上限，会自动按阶梯降边再压缩。
 * 不回收调用方传入的 [source]，仅回收内部创建的临时缩放位图。
 */
internal suspend fun encodeBitmapToAiImageAttachment(
    source: Bitmap,
    maxLongEdge: Int = DEFAULT_AI_IMAGE_MAX_LONG_EDGE,
    maxBytes: Int = DEFAULT_AI_IMAGE_MAX_BYTES,
    label: String = "",
): AiImageAttachment? = withContext(Dispatchers.Default) {
    if (source.isRecycled || source.width <= 0 || source.height <= 0) return@withContext null
    val edgeSteps = listOf(
        maxLongEdge,
        (maxLongEdge * 0.75f).roundToInt().coerceAtLeast(320),
        (maxLongEdge * 0.55f).roundToInt().coerceAtLeast(256),
    ).distinct()
    val qualities = intArrayOf(82, 68, 52, 38)

    for (edgeCap in edgeSteps) {
        val (targetW, targetH) = resolveScaledImageDimensions(source.width, source.height, edgeCap)
        val scaled = if (targetW != source.width || targetH != source.height) {
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        } else {
            source
        }
        try {
            for (q in qualities) {
                val out = ByteArrayOutputStream()
                val ok = scaled.compress(Bitmap.CompressFormat.JPEG, q, out)
                if (!ok) continue
                val bytes = out.toByteArray()
                if (bytes.size <= maxBytes) {
                    return@withContext AiImageAttachment(
                        mimeType = "image/jpeg",
                        base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP),
                        width = scaled.width,
                        height = scaled.height,
                        byteSize = bytes.size,
                        label = label,
                    )
                }
            }
        } finally {
            if (scaled !== source && !scaled.isRecycled) {
                scaled.recycle()
            }
        }
    }
    null
}

internal data class ClipboardImageHint(
    val timestampMs: Long,
    val label: String,
)

/**
 * 仅读取系统剪贴板元数据（ClipDescription），在 Android 12+ 不会触发“已粘贴”系统弹窗；
 * 仅当检测到图片 MIME 时返回提示对象，等用户明确点击后再读取图片 Uri。
 */
internal fun peekClipboardImageHint(context: Context): ClipboardImageHint? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val desc = runCatching { cm.primaryClipDescription }.getOrNull() ?: return null
    if (!desc.hasMimeType("image/*")) return null
    val ts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) desc.timestamp else 0L
    val label = desc.label?.toString()?.trim().orEmpty().ifBlank { "剪贴板图片" }
    return ClipboardImageHint(timestampMs = ts, label = label)
}

/**
 * 仅在用户主动点击“粘贴剪贴板图片”后调用，提取首条图片 Uri。
 */
internal fun readClipboardImageUri(context: Context): Uri? {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = runCatching { cm.primaryClip }.getOrNull() ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0)?.uri
}
