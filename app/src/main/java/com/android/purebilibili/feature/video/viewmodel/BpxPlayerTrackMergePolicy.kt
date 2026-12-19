package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.core.plugin.bpx.BpxExternalSubtitleCue
import com.android.purebilibili.core.plugin.bpx.BpxPlayerMarkerItem
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.subtitle.SubtitleCue
import com.android.purebilibili.feature.video.subtitle.SubtitleTrackMeta
import kotlin.math.roundToInt
import kotlin.math.roundToLong

internal const val BPX_EXTERNAL_SUBTITLE_URL = "bpx://external-subtitle"
internal const val BPX_EXTERNAL_SUBTITLE_LAN = "bpx-ext"
internal const val BPX_EXTERNAL_SUBTITLE_ID_STR = "bpx_external_track"

/**
 * 将 BPX `player.track` 返回的进度条章节标记合入播放器原生 `ViewPoint` 列表：
 * - 保留官方章节优先级，避免重复叠加相同起点（±1 秒内）；
 * - 未提供 `endSec` 时自动延续至下一标记起点或视频总时长；
 * - 按 `from` 升序返回，直接驱动播放器进度条分段、章节列表与上下章跳转。
 */
internal fun mergeBpxMarkersIntoViewPoints(
    officialViewPoints: List<ViewPoint>,
    markers: List<BpxPlayerMarkerItem>,
    durationSec: Long,
): List<ViewPoint> {
    if (markers.isEmpty()) return officialViewPoints
    val safeDuration = durationSec.coerceAtLeast(0L).toInt()
    val sortedMarkers = markers
        .filter { it.startSec.isFinite() && it.startSec >= 0.0 }
        .sortedBy { it.startSec }
    if (sortedMarkers.isEmpty()) return officialViewPoints

    val bpxViewPoints = sortedMarkers.mapIndexedNotNull { index, marker ->
        val fromSec = marker.startSec.roundToInt().coerceAtLeast(0)
        if (safeDuration > 0 && fromSec >= safeDuration) return@mapIndexedNotNull null
        val nextStart = sortedMarkers.getOrNull(index + 1)?.startSec?.roundToInt()
        val rawEnd = marker.endSec
            ?.takeIf { it.isFinite() && it > marker.startSec }
            ?.roundToInt()
            ?: nextStart
            ?: safeDuration
        val toSec = if (safeDuration > 0) rawEnd.coerceIn(fromSec, safeDuration) else rawEnd.coerceAtLeast(fromSec)
        val label = marker.label.trim().ifEmpty { "扩展标记" }
        ViewPoint(
            content = "✦ $label",
            from = fromSec,
            to = toSec,
            type = 2,
        )
    }
    if (bpxViewPoints.isEmpty()) return officialViewPoints

    val merged = officialViewPoints.toMutableList()
    for (candidate in bpxViewPoints) {
        val overlapsExisting = merged.any { existing ->
            kotlin.math.abs(existing.from - candidate.from) <= 1
        }
        if (!overlapsExisting) {
            merged.add(candidate)
        }
    }
    return merged.sortedBy { it.from }
}

/**
 * 将 BPX `player.track` 返回的外挂字幕转换为播放器原生 `SubtitleCue` 列表。
 */
internal fun mapBpxSubtitlesToCues(
    subtitles: List<BpxExternalSubtitleCue>,
): List<SubtitleCue> {
    if (subtitles.isEmpty()) return emptyList()
    return subtitles
        .mapNotNull { cue ->
            val text = cue.content.trim()
            if (text.isEmpty() || !cue.fromSec.isFinite() || !cue.toSec.isFinite()) return@mapNotNull null
            val startMs = (cue.fromSec * 1000.0).roundToLong().coerceAtLeast(0L)
            val endMs = (cue.toSec * 1000.0).roundToLong()
            if (endMs <= startMs) return@mapNotNull null
            SubtitleCue(
                startMs = startMs,
                endMs = endMs,
                content = text,
            )
        }
        .sortedBy { it.startMs }
}

internal fun buildBpxExternalSubtitleTrackMeta(
    label: String = "BPX 外挂字幕",
): SubtitleTrackMeta = SubtitleTrackMeta(
    id = -900_001L,
    idStr = BPX_EXTERNAL_SUBTITLE_ID_STR,
    lan = BPX_EXTERNAL_SUBTITLE_LAN,
    lanDoc = label,
    subtitleUrl = BPX_EXTERNAL_SUBTITLE_URL,
    aiStatus = 0,
    aiType = 0,
    type = 0,
)

internal fun mergeBpxExternalSubtitleTrack(
    existingTracks: List<SubtitleTrackMeta>,
    hasExternalCues: Boolean,
): List<SubtitleTrackMeta> {
    val withoutOld = existingTracks.filterNot { it.subtitleUrl == BPX_EXTERNAL_SUBTITLE_URL }
    if (!hasExternalCues) return withoutOld
    return withoutOld + buildBpxExternalSubtitleTrackMeta()
}
