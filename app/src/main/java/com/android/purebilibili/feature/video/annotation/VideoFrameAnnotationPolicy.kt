package com.android.purebilibili.feature.video.annotation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerType
import kotlin.math.hypot

internal const val STYLUS_PALM_REJECTION_COOLDOWN_MS = 1_500L
internal const val DEFAULT_ERASER_HIT_RADIUS_NORMALIZED = 0.032f

internal data class NormalizedStrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f,
)

internal data class VideoAnnotationStroke(
    val colorArgb: Int,
    val widthRatio: Float,
    val points: List<NormalizedStrokePoint>,
)

internal val VIDEO_ANNOTATION_PALETTE = listOf(
    Color(0xFFFF3B30), // 批注红
    Color(0xFFFFCC00), // 重点黄
    Color(0xFF0A84FF), // 标注蓝
    Color(0xFFFFFFFF), // 亮白
)

/** 仅允许手写笔或鼠标触发进度条悬停缩略图预览，绝不干扰触屏按压与拖动。 */
internal fun shouldActivatePointerHoverPreview(
    isStylusOrMouse: Boolean,
    isSeekScrubbing: Boolean,
    durationMs: Long,
): Boolean = isStylusOrMouse && !isSeekScrubbing && durationMs > 0L

/** 根据笔压感平滑调节线宽系数（0.65x..1.55x），手指或无压感设备维持 1.0x。 */
internal fun resolveStylusStrokeWidthScale(pressure: Float?): Float {
    val safe = pressure?.takeIf { it.isFinite() && it > 0f } ?: return 1f
    return (0.65f + safe.coerceIn(0f, 1.2f) * 0.75f).coerceIn(0.65f, 1.55f)
}

/** 按相邻两点的平均压感计算逐段线宽，使单条笔迹也能呈现轻重笔锋变化。 */
internal fun resolveAnnotationSegmentWidthPx(
    widthRatio: Float,
    minSidePx: Float,
    startPressure: Float?,
    endPressure: Float?,
): Float {
    val safeMinSide = minSidePx.coerceAtLeast(1f)
    val startValid = startPressure?.takeIf { it.isFinite() && it > 0f }
    val endValid = endPressure?.takeIf { it.isFinite() && it > 0f }
    val segmentPressure = when {
        startValid != null && endValid != null -> (startValid + endValid) * 0.5f
        startValid != null -> startValid
        endValid != null -> endValid
        else -> null
    }
    return (widthRatio * safeMinSide * resolveStylusStrokeWidthScale(segmentPressure))
        .coerceIn(2f, safeMinSide * 0.06f)
}

/**
 * 触控笔或笔尾橡皮擦在画布上刚活动过的一段冷却期内忽略普通手指触控落笔，
 * 避免手掌靠在平板屏幕上画出杂线；未接入触控笔时手指作画不受影响。
 */
internal fun shouldIgnoreAnnotationTouchForPalmRejection(
    pointerType: PointerType,
    lastStylusActivityUptimeMs: Long,
    nowUptimeMs: Long,
    cooldownMs: Long = STYLUS_PALM_REJECTION_COOLDOWN_MS,
): Boolean {
    if (pointerType != PointerType.Touch) return false
    if (lastStylusActivityUptimeMs <= 0L) return false
    val elapsed = nowUptimeMs - lastStylusActivityUptimeMs
    return elapsed in 0L..cooldownMs
}

/** 笔尾橡皮擦、按住触控笔侧键或手动切换到橡皮擦工具时进入擦除模式。 */
internal fun isAnnotationEraserInput(
    pointerType: PointerType,
    isStylusSideButtonPressed: Boolean,
    eraserModeEnabled: Boolean,
): Boolean = pointerType == PointerType.Eraser || isStylusSideButtonPressed || eraserModeEnabled

/** 擦除与给定归一化坐标在命中半径内相交的整条批注笔画。 */
internal fun eraseStrokesIntersectingPoint(
    strokes: List<VideoAnnotationStroke>,
    normalizedX: Float,
    normalizedY: Float,
    hitRadiusNormalized: Float = DEFAULT_ERASER_HIT_RADIUS_NORMALIZED,
): List<VideoAnnotationStroke> {
    if (strokes.isEmpty() || !normalizedX.isFinite() || !normalizedY.isFinite()) return strokes
    val radius = hitRadiusNormalized.coerceAtLeast(0.005f)
    return strokes.filterNot { stroke ->
        val effectiveRadius = radius + (stroke.widthRatio * 0.5f).coerceAtLeast(0f)
        strokeIntersectsPoint(
            points = stroke.points,
            x = normalizedX,
            y = normalizedY,
            hitRadius = effectiveRadius,
        )
    }
}

private fun strokeIntersectsPoint(
    points: List<NormalizedStrokePoint>,
    x: Float,
    y: Float,
    hitRadius: Float,
): Boolean {
    if (points.isEmpty()) return false
    if (points.size == 1) {
        return hypot(points[0].x - x, points[0].y - y) <= hitRadius
    }
    for (i in 1 until points.size) {
        val dist = distanceToSegment(
            px = x,
            py = y,
            ax = points[i - 1].x,
            ay = points[i - 1].y,
            bx = points[i].x,
            by = points[i].y,
        )
        if (dist <= hitRadius) return true
    }
    return false
}

private fun distanceToSegment(
    px: Float,
    py: Float,
    ax: Float,
    ay: Float,
    bx: Float,
    by: Float,
): Float {
    val dx = bx - ax
    val dy = by - ay
    val lengthSq = dx * dx + dy * dy
    if (lengthSq <= 1e-12f) return hypot(px - ax, py - ay)
    val t = (((px - ax) * dx + (py - ay) * dy) / lengthSq).coerceIn(0f, 1f)
    return hypot(px - (ax + t * dx), py - (ay + t * dy))
}

/** 将归一化坐标的批注路径无损合成到原始分辨率截图上，返回新位图由调用方回收。 */
internal fun renderAnnotatedBitmap(
    source: Bitmap,
    strokes: List<VideoAnnotationStroke>,
): Bitmap {
    val output = source.copy(Bitmap.Config.ARGB_8888, true)
    if (strokes.isEmpty()) return output
    val canvas = Canvas(output)
    val width = output.width.toFloat()
    val height = output.height.toFloat()
    val minSide = minOf(width, height).coerceAtLeast(1f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    strokes.forEach { stroke ->
        val pts = stroke.points
        if (pts.isEmpty()) return@forEach
        paint.color = stroke.colorArgb
        if (pts.size == 1) {
            val pt = pts[0]
            paint.strokeWidth = resolveAnnotationSegmentWidthPx(
                widthRatio = stroke.widthRatio,
                minSidePx = minSide,
                startPressure = pt.pressure,
                endPressure = pt.pressure,
            )
            canvas.drawPoint(pt.x * width, pt.y * height, paint)
        } else {
            for (i in 1 until pts.size) {
                val prev = pts[i - 1]
                val curr = pts[i]
                paint.strokeWidth = resolveAnnotationSegmentWidthPx(
                    widthRatio = stroke.widthRatio,
                    minSidePx = minSide,
                    startPressure = prev.pressure,
                    endPressure = curr.pressure,
                )
                canvas.drawLine(
                    prev.x * width,
                    prev.y * height,
                    curr.x * width,
                    curr.y * height,
                    paint,
                )
            }
        }
    }
    return output
}

internal fun defaultAnnotationColorArgb(): Int = VIDEO_ANNOTATION_PALETTE.first().toArgb()
