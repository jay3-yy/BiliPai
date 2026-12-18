package com.android.purebilibili.feature.screenshot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.settings.resolveIconOptionPreviewRes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private const val WATERMARK_TAG = "ScreenshotWatermark"
private const val WATERMARK_BRAND_NAME = "BiliPai"
internal const val GLOBAL_SCREENSHOT_PROMPT_COOLDOWN_MS = 1_800L
private const val SHARED_WATERMARK_PREFIX = "watermark_screenshot_"
private const val SHARED_WATERMARK_TTL_MS = 24 * 60 * 60 * 1000L

fun shouldTriggerGlobalScreenshotPrompt(
    enabled: Boolean,
    blocked: Boolean,
    nowMs: Long,
    lastTriggerMs: Long,
    cooldownMs: Long = GLOBAL_SCREENSHOT_PROMPT_COOLDOWN_MS,
): Boolean {
    if (!enabled || blocked) return false
    if (lastTriggerMs > 0L && nowMs - lastTriggerMs < cooldownMs) return false
    return true
}

data class AppScreenshotWatermarkContext(
    val title: String? = null,
    val bvid: String? = null,
) {
    val hasVideoInfo: Boolean
        get() = !title.isNullOrBlank() || !bvid.isNullOrBlank()
}

data class IslandWatermarkCanvasPlacement(
    /** 需在原图上方补齐的安全顶边距高度（0 表示直接复用原图顶部干净状态栏区，不改变画幅）。 */
    val extraTopBandHeightPx: Int,
    /** 灵动岛品牌胶囊高度。 */
    val pillHeightPx: Int,
    /** 灵动岛品牌胶囊在导出画布中的垂直中心坐标。 */
    val pillCenterYPx: Float,
)

fun buildWatermarkVideoMetadataLine(
    title: String?,
    bvid: String?,
): String? {
    val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
    val cleanBvid = bvid?.trim()?.takeIf { it.isNotEmpty() }
    return when {
        cleanTitle != null && cleanBvid != null -> "$cleanTitle · $cleanBvid"
        cleanTitle != null -> cleanTitle
        cleanBvid != null -> cleanBvid
        else -> null
    }
}

/**
 * 计算截图顶部灵动岛品牌胶囊的高度（与画幅宽度成比例并限制上下界）。
 */
fun resolveIslandWatermarkPillHeightPx(contentWidthPx: Int): Int {
    if (contentWidthPx <= 0) return 60
    return (contentWidthPx * 0.056f).roundToInt().coerceIn(48, 84)
}

/**
 * 根据原图宽度与捕获时的可见状态栏高度，决定顶部灵动岛水印胶囊的落位：
 * - 整窗竖屏截图且顶部状态栏高度足够时，直接居中绘制在 PixelCopy 捕获的干净状态栏区（无系统图标、不增高画幅、不挡页面内容）；
 * - 区域截图或状态栏隐藏/高度不足时，在原图上方补齐一条紧凑安全顶边，避免胶囊遮挡画面主体。
 */
fun resolveIslandWatermarkCanvasPlacement(
    contentWidthPx: Int,
    statusBarHeightPx: Int,
): IslandWatermarkCanvasPlacement {
    val pillHeightPx = resolveIslandWatermarkPillHeightPx(contentWidthPx)
    val minVerticalMarginPx = (pillHeightPx * 0.22f).roundToInt().coerceAtLeast(10)
    val minRequiredBandHeightPx = pillHeightPx + minVerticalMarginPx * 2
    return if (statusBarHeightPx >= minRequiredBandHeightPx) {
        IslandWatermarkCanvasPlacement(
            extraTopBandHeightPx = 0,
            pillHeightPx = pillHeightPx,
            pillCenterYPx = statusBarHeightPx / 2f,
        )
    } else {
        IslandWatermarkCanvasPlacement(
            extraTopBandHeightPx = minRequiredBandHeightPx,
            pillHeightPx = pillHeightPx,
            pillCenterYPx = minRequiredBandHeightPx / 2f,
        )
    }
}

/**
 * 仅在截图导出/分享时为画面生成顶部灵动岛风格 BiliPai 发光胶囊水印；
 * 若当前位于视频/听视频页，则在底部安全区叠加紧凑的视频标题与 BV 号信息胶囊。
 */
suspend fun composeAppScreenshotWithTopWatermark(
    context: Context,
    source: Bitmap,
    isDarkTheme: Boolean,
    watermarkContext: AppScreenshotWatermarkContext? = null,
    statusBarHeightPx: Int = 0,
): Bitmap = withContext(Dispatchers.Default) {
    val width = source.width.coerceAtLeast(1)
    val sourceHeight = source.height.coerceAtLeast(1)
    val cleanTitle = watermarkContext?.title?.trim()?.takeIf { it.isNotEmpty() }
    val cleanBvid = watermarkContext?.bvid?.trim()?.takeIf { it.isNotEmpty() }
    val hasVideoMetadata = cleanTitle != null || cleanBvid != null

    val placement = resolveIslandWatermarkCanvasPlacement(
        contentWidthPx = width,
        statusBarHeightPx = statusBarHeightPx,
    )
    val outputHeight = sourceHeight + placement.extraTopBandHeightPx
    val output = Bitmap.createBitmap(width, outputHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    if (placement.extraTopBandHeightPx > 0) {
        val topBandColor = if (isDarkTheme) Color.rgb(12, 14, 18) else Color.rgb(248, 250, 252)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = topBandColor }
        canvas.drawRect(0f, 0f, width.toFloat(), placement.extraTopBandHeightPx.toFloat(), bgPaint)
    }

    canvas.drawBitmap(source, 0f, placement.extraTopBandHeightPx.toFloat(), bitmapPaint)

    drawTopIslandBrandCapsule(
        context = context,
        canvas = canvas,
        width = width,
        pillHeight = placement.pillHeightPx.toFloat(),
        pillCenterY = placement.pillCenterYPx,
        bitmapPaint = bitmapPaint,
    )

    if (hasVideoMetadata) {
        drawBottomVideoMetadataCapsule(
            canvas = canvas,
            width = width,
            outputHeight = outputHeight,
            isDarkTheme = isDarkTheme,
            cleanTitle = cleanTitle,
            cleanBvid = cleanBvid,
        )
    }

    output
}

private fun drawTopIslandBrandCapsule(
    context: Context,
    canvas: Canvas,
    width: Int,
    pillHeight: Float,
    pillCenterY: Float,
    bitmapPaint: Paint,
) {
    if (pillHeight < 28f) return

    val horizontalPad = pillHeight * 0.24f
    val iconSize = (pillHeight * 0.68f).roundToInt().coerceAtLeast(22)
    val iconTextGap = pillHeight * 0.18f

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(241, 245, 249)
        textSize = pillHeight * 0.44f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
        letterSpacing = 0.03f
    }

    val textWidth = titlePaint.measureText(WATERMARK_BRAND_NAME)
    val maxPillWidth = (width * 0.50f).coerceAtLeast(pillHeight * 2.2f)
    val pillWidth = (horizontalPad * 2f + iconSize + iconTextGap + textWidth)
        .coerceAtMost(maxPillWidth)
    val pillLeft = (width - pillWidth) / 2f
    val pillTop = (pillCenterY - pillHeight / 2f).coerceAtLeast(4f)
    val pillRect = RectF(pillLeft, pillTop, pillLeft + pillWidth, pillTop + pillHeight)
    val radius = pillHeight / 2f

    // 柔和外发光轮廓
    val glowStrokeWidth = (pillHeight * 0.085f).coerceIn(3f, 6.5f)
    val glowExpand = glowStrokeWidth * 0.45f
    val glowRect = RectF(
        pillRect.left - glowExpand,
        pillRect.top - glowExpand,
        pillRect.right + glowExpand,
        pillRect.bottom + glowExpand,
    )
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = glowStrokeWidth
        color = Color.argb(60, 56, 189, 248)
    }
    canvas.drawRoundRect(glowRect, glowRect.height() / 2f, glowRect.height() / 2f, glowPaint)

    // 深邃黑曜石胶囊底色
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            pillRect.left,
            pillRect.top,
            pillRect.left,
            pillRect.bottom,
            intArrayOf(
                Color.argb(245, 11, 17, 28),
                Color.argb(245, 5, 8, 15),
            ),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRoundRect(pillRect, radius, radius, fillPaint)

    // 顶部微高光
    val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            pillRect.left,
            pillRect.top,
            pillRect.left,
            pillRect.top + pillHeight * 0.55f,
            intArrayOf(
                Color.argb(36, 255, 255, 255),
                Color.TRANSPARENT,
            ),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRoundRect(pillRect, radius, radius, highlightPaint)

    // 蓝青渐变流光描边
    val borderStrokeWidth = (pillHeight * 0.048f).coerceIn(2f, 3.8f)
    val borderInset = borderStrokeWidth / 2f
    val borderRect = RectF(
        pillRect.left + borderInset,
        pillRect.top + borderInset,
        pillRect.right - borderInset,
        pillRect.bottom - borderInset,
    )
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = borderStrokeWidth
        shader = LinearGradient(
            borderRect.left,
            borderRect.centerY(),
            borderRect.right,
            borderRect.centerY(),
            intArrayOf(
                Color.rgb(56, 189, 248),
                Color.rgb(37, 99, 235),
                Color.rgb(96, 165, 250),
            ),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRoundRect(borderRect, borderRect.height() / 2f, borderRect.height() / 2f, borderPaint)

    val centerY = pillRect.centerY()
    val contentWidth = iconSize + iconTextGap + textWidth
    val contentStartX = (pillRect.centerX() - contentWidth / 2f)
        .coerceAtLeast(pillRect.left + horizontalPad)

    // 先将图标绘制到独立 (0, 0, iconSize, iconSize) 位图，规避 AdaptiveIconDrawable 非零 bounds 偏移导致不可见的问题
    val iconBitmap = renderAppIconBitmap(context = context, sizePx = iconSize)
    if (iconBitmap != null) {
        try {
            val iconLeft = contentStartX
            val iconTop = centerY - iconSize / 2f
            val iconRect = RectF(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
            val cornerRadius = iconSize * 0.26f
            val clipPath = Path().apply {
                addRoundRect(iconRect, cornerRadius, cornerRadius, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(iconBitmap, iconLeft, iconTop, bitmapPaint)
            canvas.restore()
        } finally {
            iconBitmap.recycle()
        }
    }

    val titleX = contentStartX + iconSize + iconTextGap
    val titleMetrics = titlePaint.fontMetrics
    val titleBaseline = centerY - (titleMetrics.ascent + titleMetrics.descent) / 2f
    canvas.drawText(WATERMARK_BRAND_NAME, titleX, titleBaseline, titlePaint)
}

private fun drawBottomVideoMetadataCapsule(
    canvas: Canvas,
    width: Int,
    outputHeight: Int,
    isDarkTheme: Boolean,
    cleanTitle: String?,
    cleanBvid: String?,
) {
    val pillHeight = (resolveIslandWatermarkPillHeightPx(width) * 0.84f)
        .coerceIn(42f, 72f)
        .coerceAtMost(outputHeight * 0.12f)
    if (pillHeight < 28f) return

    val horizontalMargin = (width * 0.05f).coerceAtLeast(24f)
    val bottomMargin = (width * 0.032f).coerceIn(20f, 52f)
    val maxCapsuleWidth = (width - horizontalMargin * 2f).coerceAtLeast(140f)
    val innerPadH = pillHeight * 0.36f
    val gapBetweenTitleAndBvid = pillHeight * 0.22f

    val metaTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(226, 232, 240)
        textSize = pillHeight * 0.36f
        typeface = Typeface.DEFAULT
    }
    val bvidTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(125, 211, 252)
        textSize = pillHeight * 0.34f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    val bvidPadH = pillHeight * 0.22f
    val bvidPadV = pillHeight * 0.10f
    val bvidWidth = cleanBvid?.let { bvidTextPaint.measureText(it) + bvidPadH * 2f } ?: 0f
    val maxInnerWidth = (maxCapsuleWidth - innerPadH * 2f).coerceAtLeast(80f)
    val availableTitleWidth = if (cleanBvid != null) {
        (maxInnerWidth - bvidWidth - gapBetweenTitleAndBvid).coerceAtLeast(0f)
    } else {
        maxInnerWidth
    }
    val ellipsizedTitle = if (cleanTitle != null && availableTitleWidth > 40f) {
        TextUtils.ellipsize(cleanTitle, metaTextPaint, availableTitleWidth, TextUtils.TruncateAt.END).toString()
    } else {
        null
    }
    val drawnTitleWidth = ellipsizedTitle?.let { metaTextPaint.measureText(it) } ?: 0f
    val contentWidth = when {
        ellipsizedTitle != null && cleanBvid != null -> drawnTitleWidth + gapBetweenTitleAndBvid + bvidWidth
        ellipsizedTitle != null -> drawnTitleWidth
        else -> bvidWidth
    }
    val capsuleWidth = (contentWidth + innerPadH * 2f).coerceAtMost(maxCapsuleWidth)
    val capsuleLeft = (width - capsuleWidth) / 2f
    val capsuleBottom = (outputHeight - bottomMargin).coerceAtLeast(pillHeight + 8f)
    val capsuleTop = capsuleBottom - pillHeight
    val capsuleRect = RectF(capsuleLeft, capsuleTop, capsuleLeft + capsuleWidth, capsuleBottom)
    val radius = pillHeight / 2f

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isDarkTheme) Color.argb(226, 10, 15, 24) else Color.argb(214, 15, 23, 42)
    }
    canvas.drawRoundRect(capsuleRect, radius, radius, bgPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (pillHeight * 0.038f).coerceIn(1.5f, 3f)
        color = Color.argb(120, 56, 189, 248)
    }
    canvas.drawRoundRect(capsuleRect, radius, radius, borderPaint)

    val centerY = capsuleRect.centerY()
    var cursorX = capsuleRect.left + innerPadH

    if (ellipsizedTitle != null) {
        val metrics = metaTextPaint.fontMetrics
        val baseline = centerY - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(ellipsizedTitle, cursorX, baseline, metaTextPaint)
        cursorX += drawnTitleWidth + gapBetweenTitleAndBvid
    }

    if (cleanBvid != null) {
        val metrics = bvidTextPaint.fontMetrics
        val textHeight = metrics.descent - metrics.ascent
        val bvidRect = RectF(
            cursorX,
            centerY - textHeight / 2f - bvidPadV,
            cursorX + bvidWidth,
            centerY + textHeight / 2f + bvidPadV,
        )
        val bvidBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 56, 189, 248)
        }
        canvas.drawRoundRect(bvidRect, bvidRect.height() / 2f, bvidRect.height() / 2f, bvidBgPaint)
        val baseline = centerY - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(cleanBvid, cursorX + bvidPadH, baseline, bvidTextPaint)
    }
}

internal fun renderAppIconBitmap(context: Context, sizePx: Int): Bitmap? {
    val safeSize = sizePx.coerceAtLeast(1)
    val iconRes = runCatching {
        val iconKey = SettingsManager.getAppIconSync(context)
        val appearance = SettingsManager.getAppIconAppearanceSync(context)
        resolveIconOptionPreviewRes(iconKey = iconKey, appearance = appearance)
    }.getOrDefault(R.mipmap.ic_launcher_blue_snow_maid_round)

    val drawable = (ContextCompat.getDrawable(context, iconRes)
        ?: ContextCompat.getDrawable(context, R.mipmap.ic_launcher_blue_snow_maid_round)
        ?: return null).mutate()

    return runCatching {
        Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888).also { bitmap ->
            val iconCanvas = Canvas(bitmap)
            drawable.setBounds(0, 0, safeSize, safeSize)
            drawable.draw(iconCanvas)
        }
    }.onFailure { throwable ->
        Logger.w(WATERMARK_TAG, "Failed to render app icon bitmap", throwable)
    }.getOrNull()
}

/**
 * 将带水印截图写入共享缓存目录，返回可供系统分享面板直接读取的 FileProvider Uri。
 */
suspend fun cacheWatermarkedScreenshotForShare(
    context: Context,
    bitmap: Bitmap,
    timestampMs: Long = System.currentTimeMillis(),
): Uri? = withContext(Dispatchers.IO) {
    runCatching {
        val directory = File(context.cacheDir, "shared_images").apply { mkdirs() }
        directory.listFiles()
            ?.filter {
                it.name.startsWith(SHARED_WATERMARK_PREFIX) &&
                    timestampMs - it.lastModified() > SHARED_WATERMARK_TTL_MS
            }
            ?.forEach { it.delete() }

        val file = File(directory, "${SHARED_WATERMARK_PREFIX}${timestampMs}.png")
        file.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                "Failed to compress watermarked screenshot"
            }
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.onFailure { throwable ->
        Logger.e(WATERMARK_TAG, "Failed to cache watermarked screenshot for share", throwable)
    }.getOrNull()
}
