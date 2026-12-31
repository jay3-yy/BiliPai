package com.android.purebilibili.feature.video.danmaku

import coil3.request.allowHardware

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.TextPaint
import android.util.LruCache
import coil3.toBitmap
import coil3.imageLoader
import coil3.request.Disposable
import coil3.request.ImageRequest
import com.android.purebilibili.danmaku.engine.DanmakuItem
import com.android.purebilibili.feature.live.components.DanmakuEmoticonMapper
import kotlinx.coroutines.launch

/**
 * 复用纯单表情弹幕的已光栅化位图，避免高密直播间重复表情刷屏时每秒分配大量 ARGB_8888 大对象触发 GC。
 * 按字节容量（4MB）限制上限，并在后台内存回收时统一清空。
 */
private const val PURE_EMOTE_BITMAP_CACHE_MAX_BYTES = 4 * 1024 * 1024

private val pureEmoteDanmakuBitmapCache = object : LruCache<String, Bitmap>(PURE_EMOTE_BITMAP_CACHE_MAX_BYTES) {
    override fun sizeOf(key: String, value: Bitmap): Int =
        value.allocationByteCount.coerceAtLeast(1)
}

internal fun clearPureEmoteDanmakuBitmapCache() {
    synchronized(pureEmoteDanmakuBitmapCache) {
        pureEmoteDanmakuBitmapCache.evictAll()
    }
}

private fun buildPureEmoteBitmapCacheKey(
    url: String,
    widthInt: Int,
    heightInt: Int,
    iconSize: Int,
): String = "$url|$widthInt|$heightInt|$iconSize"

/**
 * 创建支持表情的 BitmapDanmaku
 * 
 * 修复记录:
 * - 添加 Bitmap 最大尺寸限制 (2048px) 防止 OOM
 * - 添加 try-catch 异常处理
 */
fun createBitmapDanmaku(
    context: Context,
    text: String,
    textColor: Int,
    textSize: Float,
    layerType: Int,
    showAtTime: Long,
    enableEmoticon: Boolean = true,
    typeface: Typeface = Typeface.DEFAULT,
    strokeWidth: Float = 0f,
    strokeColor: Int = Color.BLACK,
    // 消息级表情（直播 emots、整条表情弹幕）优先于全局映射表。
    extraEmotes: Map<String, String> = emptyMap(),
    emoteAspectRatios: Map<String, Float> = emptyMap(),
    // Worker rasterization defers image callbacks until the base bitmap is fully painted.
    deferredImageRequests: MutableList<() -> Disposable>? = null,
    onBitmapUpdated: ((DanmakuItem, Bitmap) -> Unit)? = null,
    onUpdate: () -> Unit = {}
): DanmakuItem {
    // 1. 解析文本
    val segments = parseSegments(text, enableEmoticon, extraEmotes)
    val resolvedStrokeWidth = strokeWidth.takeIf { it.isFinite() && it > 0f } ?: 0f
    val strokePad = if (resolvedStrokeWidth > 0f) kotlin.math.ceil(resolvedStrokeWidth * 0.5f).toInt() + 1 else 0
    
    // 2. 测量尺寸
    val paint = TextPaint().apply {
        this.textSize = textSize
        this.color = textColor
        this.typeface = typeface
        this.isAntiAlias = true
    }
    
    val fontMetrics = paint.fontMetrics
    val textHeight = fontMetrics.descent - fontMetrics.ascent
    // 图片高度稍微大一点 (1.3倍)
    val iconSize = (textSize * 1.3f).toInt()
    fun emoteWidth(key: String): Int {
        val ratio = emoteAspectRatios[key]?.takeIf { it.isFinite() && it > 0f } ?: 1f
        return (iconSize * ratio.coerceIn(0.25f, 4f)).toInt().coerceAtLeast(1)
    }
    val contentHeight = maxOf(textHeight, iconSize.toFloat())
    
    var totalWidth = 0f
    segments.forEach { seg ->
        if (seg.isEmoticon) {
            totalWidth += emoteWidth(seg.content) + 4 // 图片 + 间距
        } else {
            totalWidth += paint.measureText(seg.content)
        }
    }
    
    // 3. 创建 Bitmap (添加尺寸限制防止 OOM)
    val maxWidth = 2048 // 最大宽度限制
    val widthInt = (totalWidth.toInt() + strokePad * 2).coerceIn(1, maxWidth)
    val heightInt = ((contentHeight * 1.2f).toInt() + strokePad * 2).coerceIn(1, 256) // 高度也加限制

    // 纯单表情弹幕命中缓存时直接复用已绘制位图，跳过占位创建、Coil 异步请求和二次拷贝。
    val pureEmoteUrl = if (segments.size == 1 && segments[0].isEmoticon) {
        val key = segments[0].content
        extraEmotes[key] ?: DanmakuEmoticonMapper.emoticonMap.value[key]
    } else null
    val pureEmoteCacheKey = pureEmoteUrl?.let { url ->
        buildPureEmoteBitmapCacheKey(url, widthInt, heightInt, iconSize)
    }
    if (pureEmoteCacheKey != null) {
        val cached = synchronized(pureEmoteDanmakuBitmapCache) {
            pureEmoteDanmakuBitmapCache.get(pureEmoteCacheKey)?.takeUnless { it.isRecycled }
        }
        if (cached != null) {
            return DanmakuItem().apply {
                this.bitmap = cached
                this.bitmapWidth = widthInt.toFloat()
                this.bitmapHeight = heightInt.toFloat()
                this.showAtTime = showAtTime
                this.layerType = layerType
            }
        }
    }

    // 如果文本被截断，记录日志
    if (totalWidth > maxWidth) {
        android.util.Log.w("Probe", "⚠️ Danmaku bitmap truncated: ${totalWidth.toInt()} -> $maxWidth")
    }
    
    val bitmap: Bitmap = try {
        Bitmap.createBitmap(widthInt, heightInt, Bitmap.Config.ARGB_8888)
    } catch (e: OutOfMemoryError) {
        android.util.Log.e("Probe", "❌ OOM creating bitmap, using fallback")
        // 返回一个极小的占位 Bitmap
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    }
    
    val canvas = Canvas(bitmap)

    // 先创建引擎无关的位图弹幕对象，异步表情到达时用不可变位图副本替换而不是原地改写像素。
    val danmakuItem = DanmakuItem().apply {
        this.bitmap = bitmap
        this.bitmapWidth = widthInt.toFloat()
        this.bitmapHeight = heightInt.toFloat()
        this.showAtTime = showAtTime
        this.layerType = layerType
    }

    // 4. 绘制内容
    try {
        drawContent(
            context = context,
            canvas = canvas,
            segments = segments,
            paint = paint,
            strokeWidth = resolvedStrokeWidth,
            strokeColor = strokeColor,
            startOffsetX = strokePad.toFloat(),
            iconSize = iconSize,
            canvasHeight = heightInt,
            danmakuItem = danmakuItem,
            onBitmapUpdated = onBitmapUpdated,
            onUpdate = onUpdate,
            initialBitmap = bitmap,
            deferredImageRequests = deferredImageRequests,
            extraEmotes = extraEmotes,
            emoteWidth = ::emoteWidth,
            pureEmoteCacheKey = pureEmoteCacheKey,
        )
    } catch (e: Exception) {
        android.util.Log.e("Probe", "❌ Draw content failed: ${e.message}")
    }

    return danmakuItem
}

private fun parseSegments(text: String, enableEmoticon: Boolean, extraEmotes: Map<String, String>): List<DanmakuContentSegment> =
    resolveDanmakuContentSegments(text, enableEmoticon, extraEmotes, DanmakuEmoticonMapper.emoticonMap.value)

private fun drawContent(
    context: Context,
    canvas: Canvas,
    segments: List<DanmakuContentSegment>,
    paint: TextPaint,
    strokeWidth: Float,
    strokeColor: Int,
    startOffsetX: Float,
    iconSize: Int,
    canvasHeight: Int,
    danmakuItem: DanmakuItem,
    onBitmapUpdated: ((DanmakuItem, Bitmap) -> Unit)?,
    onUpdate: () -> Unit,
    initialBitmap: Bitmap,
    deferredImageRequests: MutableList<() -> Disposable>?,
    extraEmotes: Map<String, String> = emptyMap(),
    emoteWidth: (String) -> Int,
    pureEmoteCacheKey: String? = null,
) {
    val strokePaint = if (strokeWidth > 0f) {
        TextPaint(paint).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = strokeColor
            isAntiAlias = true
        }
    } else null
    // 清除画布 (如果重绘)
    // 但 BitmapData 可能持有引用，所以我们最好重绘到同一个 Bitmap 上
    // 注意: 在 Coil 回调中，我们会在同一个 Canvas 上绘制吗？ No, create new Canvas for the bitmap
    
    val fontMetrics = paint.fontMetrics
    // 基线计算: 垂直居中
    // Icon 在 centerY, Text 基线在 centerY + (descent-ascent)/2 - descent ?
    // 简单点: 
    val centerY = canvasHeight / 2f
    val textBaseLine = centerY - (fontMetrics.descent + fontMetrics.ascent) / 2f
    
    var xOffset = startOffsetX
    var emoticonCount = 0
    val maxEmoticonPerDanmaku = 2
    val imageLoader = context.imageLoader
    // 同条弹幕按合成顺序累加表情。主线程只发布最新副本，避免迟到的半成品覆盖完整图。
    val latestBitmap = java.util.concurrent.atomic.AtomicReference(initialBitmap)

    segments.forEach { seg ->
        if (seg.isEmoticon) {
            if (emoticonCount >= maxEmoticonPerDanmaku) {
                // 超出数量上限的表情回退为文字；无括号键补回括号，与未命中分支一致。
                val fallback = if (seg.content.startsWith("[")) seg.content else "[${seg.content}]"
                strokePaint?.let { canvas.drawText(fallback, xOffset, textBaseLine, it) }
                canvas.drawText(fallback, xOffset, textBaseLine, paint)
                xOffset += paint.measureText(fallback)
                return@forEach
            }
            val url = extraEmotes[seg.content] ?: DanmakuEmoticonMapper.emoticonMap.value[seg.content]
            if (url != null) {
                // 尝试加载
                val startX = xOffset
                val imageWidth = emoteWidth(seg.content)
                emoticonCount++

                // 加载图片：显式指定目标尺寸并允许不精确复用，避免全分辨率软件解码与主线程全图拷贝。
                val targetWidthPx = imageWidth.toInt().coerceAtLeast(1)
                val targetHeightPx = iconSize.toInt().coerceAtLeast(1)
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(targetWidthPx, targetHeightPx)
                    .precision(coil3.size.Precision.INEXACT)
                    .allowHardware(false)
                    .target { result ->
                        val loadedBitmap = result.toBitmap()
                        val dstRect = Rect(
                            startX.toInt(),
                            (centerY - iconSize / 2f).toInt(),
                            (startX + imageWidth).toInt(),
                            (centerY + iconSize / 2f).toInt(),
                        )
                        com.android.purebilibili.core.coroutines.AppScope.ioScope.launch(
                            kotlinx.coroutines.Dispatchers.Default,
                        ) {
                            val nextBitmap = synchronized(danmakuItem) {
                                val base = latestBitmap.get()
                                if (base.isRecycled) return@synchronized null
                                val copied = runCatching {
                                    base.copy(Bitmap.Config.ARGB_8888, true)
                                }.getOrNull() ?: return@synchronized null
                                Canvas(copied).drawBitmap(loadedBitmap, null, dstRect, null)
                                latestBitmap.set(copied)
                                if (pureEmoteCacheKey != null && !copied.isRecycled) {
                                    synchronized(pureEmoteDanmakuBitmapCache) {
                                        pureEmoteDanmakuBitmapCache.put(pureEmoteCacheKey, copied)
                                    }
                                }
                                copied
                            } ?: return@launch
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) {
                                if (latestBitmap.get() !== nextBitmap) return@withContext
                                if (onBitmapUpdated != null) {
                                    onBitmapUpdated(danmakuItem, nextBitmap)
                                } else {
                                    danmakuItem.bitmap = nextBitmap
                                    onUpdate()
                                }
                            }
                        }
                    }
                    .build()
                if (deferredImageRequests == null) {
                    imageLoader.enqueue(request)
                } else {
                    deferredImageRequests.add { imageLoader.enqueue(request) }
                }

                xOffset += imageWidth + 4
            } else {
                val fallback = "[${seg.content}]"
                strokePaint?.let { canvas.drawText(fallback, xOffset, textBaseLine, it) }
                canvas.drawText(fallback, xOffset, textBaseLine, paint)
                xOffset += paint.measureText(fallback)
            }
        } else {
            strokePaint?.let { canvas.drawText(seg.content, xOffset, textBaseLine, it) }
            canvas.drawText(seg.content, xOffset, textBaseLine, paint)
            xOffset += paint.measureText(seg.content)
        }
    }
}
