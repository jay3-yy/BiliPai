// 文件路径: feature/video/ui/overlay/ViewPointSegmentBarPolicy.kt
package com.android.purebilibili.feature.video.ui.overlay

import androidx.compose.ui.unit.dp
import com.android.purebilibili.data.model.response.ViewPoint

/**
 * 分段章节条（view_points）的归一化与命中策略，对齐 PiliPlus
 * 的 ViewPointSegmentProgressBar 行为：按 from 排序、裁掉越界与重叠、
 * 间隙以透明占位呈现，点击命中所覆盖的章节并跳到其起点。
 */
internal data class NormalizedViewPointSegment(
    val fromMs: Long,
    val toMs: Long,
    val content: String,
    val seekStartMs: Long = fromMs,
)

internal fun normalizeViewPointSegments(
    viewPoints: List<ViewPoint>,
    durationMs: Long
): List<NormalizedViewPointSegment> {
    if (durationMs <= 0L) return emptyList()
    return viewPoints
        .asSequence()
        .filter { it.content.isNotBlank() && it.toMs > it.fromMs }
        .sortedBy { it.fromMs }
        .fold(mutableListOf<NormalizedViewPointSegment>()) { acc, point ->
            val seekStart = point.fromMs.coerceIn(0L, durationMs)
            val from = maxOf(seekStart, acc.lastOrNull()?.toMs ?: 0L)
            val to = point.toMs.coerceIn(0L, durationMs)
            if (to > from) {
                acc += NormalizedViewPointSegment(
                    fromMs = from,
                    toMs = to,
                    content = point.content,
                    seekStartMs = seekStart,
                )
            }
            acc
        }
        .toList()
}

/** 命中 positionMs 所在的章节索引（最后一段允许延伸到视频结尾），未命中返回 -1。 */
internal fun findViewPointSegmentIndexAt(
    segments: List<NormalizedViewPointSegment>,
    positionMs: Long,
): Int {
    if (segments.isEmpty()) return -1
    val containingIndex = segments.indexOfLast { positionMs >= it.fromMs && positionMs < it.toMs }
    if (containingIndex >= 0) return containingIndex
    val lastIndex = segments.lastIndex
    return if (positionMs >= segments[lastIndex].toMs) lastIndex else -1
}

/** 命中 positionMs 所在的章节（最后一段允许延伸到视频结尾） */
internal fun findViewPointSegmentAt(
    segments: List<NormalizedViewPointSegment>,
    positionMs: Long
): NormalizedViewPointSegment? {
    val index = findViewPointSegmentIndexAt(segments, positionMs)
    return segments.getOrNull(index)
}

/** 章节分段条默认高度与胶囊尺寸参数。 */
internal val ViewPointSegmentBarDefaultHeight = 22.dp
internal val ViewPointSegmentBarProportionalSpacing = 3.dp
internal val ViewPointSegmentBarScrollableSpacing = 5.dp
internal val ViewPointSegmentBarScrollableMinChipWidth = 56.dp
internal val ViewPointSegmentBarScrollableMaxChipWidth = 176.dp

/** 章节 chip 的最小可读宽度：约 4-5 个 11sp 中文字符（含左右内边距），低于该宽度的章节抬到此宽度。 */
internal val ViewPointSegmentBarMinChipWidth = 64.dp

/** 章节分段条排布形态：少段按时长比例铺满，多段/过密自动切换横向滚动胶囊条。 */
internal enum class ViewPointSegmentBarLayoutMode {
    PROPORTIONAL,
    SCROLLABLE,
}

/**
 * 短章节保底是否可行：所有按比例宽不足 [minChipWidthPx] 的章节抬到最小宽度后，
 * 合计不超过条宽的 [flooredShareLimit]（默认 60%）才启用；章节多而碎时放弃保底，
 * 避免挤压其余章节导致更普遍的不可读。
 */
internal fun shouldFloorShortViewPointChips(
    segments: List<NormalizedViewPointSegment>,
    durationMs: Long,
    barWidthPx: Float,
    minChipWidthPx: Float,
    flooredShareLimit: Float = 0.6f,
): Boolean {
    if (barWidthPx <= 0f || durationMs <= 0L) return false
    var flooredTotal = 0f
    for (segment in segments) {
        val idealWidth = (segment.toMs - segment.fromMs).toFloat() / durationMs * barWidthPx
        if (idealWidth < minChipWidthPx) flooredTotal += minChipWidthPx
    }
    return flooredTotal <= barWidthPx * flooredShareLimit
}

/**
 * 估算单条章节标题在当前字号下完整可读所需宽度（px）。
 */
internal fun estimateViewPointSegmentReadableWidthPx(
    content: String,
    minChipWidthPx: Float,
    maxChipWidthPx: Float,
    charWidthPx: Float,
    horizontalPaddingPx: Float,
): Float {
    if (charWidthPx <= 0f) return minChipWidthPx
    var units = 0f
    for (ch in content) {
        units += if (ch.code > 0x7F) 1f else 0.58f
    }
    val raw = units * charWidthPx + horizontalPaddingPx
    return raw.coerceIn(minChipWidthPx, maxChipWidthPx.coerceAtLeast(minChipWidthPx))
}

/**
 * 自适应决定章节条排布模式：
 * - 单段或条宽无效时保持比例模式；
 * - 章节总最小可读宽度超过可用宽度、短章节保底过度挤压其余章节，或长章节标题会被批量截断时，
 *   自动切换为横向可滚动胶囊条并居中跟随当前章节。
 */
internal fun resolveViewPointSegmentBarLayoutMode(
    segments: List<NormalizedViewPointSegment>,
    durationMs: Long,
    barWidthPx: Float,
    minChipWidthPx: Float,
    spacingPx: Float = 0f,
    flooredShareLimit: Float = 0.45f,
    charWidthPx: Float = 0f,
    horizontalPaddingPx: Float = 0f,
    maxChipWidthPx: Float = minChipWidthPx * 2.75f,
): ViewPointSegmentBarLayoutMode {
    if (segments.size <= 1 || barWidthPx <= 0f || durationMs <= 0L) {
        return ViewPointSegmentBarLayoutMode.PROPORTIONAL
    }
    val effectiveWidthPx = (barWidthPx - spacingPx * (segments.size - 1)).coerceAtLeast(0f)
    if (effectiveWidthPx <= 0f) return ViewPointSegmentBarLayoutMode.SCROLLABLE
    if (segments.size * minChipWidthPx > effectiveWidthPx) {
        return ViewPointSegmentBarLayoutMode.SCROLLABLE
    }
    if (charWidthPx > 0f && segments.size >= 4) {
        var totalReadableWidthPx = 0f
        var truncatedCount = 0
        for (segment in segments) {
            val readablePx = estimateViewPointSegmentReadableWidthPx(
                content = segment.content,
                minChipWidthPx = minChipWidthPx,
                maxChipWidthPx = maxChipWidthPx,
                charWidthPx = charWidthPx,
                horizontalPaddingPx = horizontalPaddingPx,
            )
            totalReadableWidthPx += readablePx
            val proportionalPx = (segment.toMs - segment.fromMs).toFloat() / durationMs * effectiveWidthPx
            if (proportionalPx < readablePx * 0.88f) {
                truncatedCount++
            }
        }
        if (totalReadableWidthPx > effectiveWidthPx || truncatedCount >= 2) {
            return ViewPointSegmentBarLayoutMode.SCROLLABLE
        }
    }
    return if (
        shouldFloorShortViewPointChips(
            segments = segments,
            durationMs = durationMs,
            barWidthPx = effectiveWidthPx,
            minChipWidthPx = minChipWidthPx,
            flooredShareLimit = flooredShareLimit,
        )
    ) {
        ViewPointSegmentBarLayoutMode.PROPORTIONAL
    } else {
        ViewPointSegmentBarLayoutMode.SCROLLABLE
    }
}

/** 已过章节填满，当前章节按播放位置填充；回拖时直接按新位置重算。 */
internal fun viewPointSegmentFillFraction(
    segment: NormalizedViewPointSegment,
    positionMs: Long,
): Float = when {
    positionMs <= segment.fromMs -> 0f
    positionMs >= segment.toMs -> 1f
    else -> (positionMs - segment.fromMs).toFloat() / (segment.toMs - segment.fromMs)
}
