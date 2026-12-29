package com.android.purebilibili.feature.video.companion

import com.android.purebilibili.core.subtitle.SubtitleCue

internal data class VideoCompanionWindow(
    val startMs: Long,
    val endMs: Long,
)

internal class CompanionTrack(
    val key: String,
    val label: String,
    val load: suspend () -> List<SubtitleCue>,
)

internal data class CompanionChapter(
    val title: String,
    val window: VideoCompanionWindow,
)

internal fun companionChapters(
    duration: Long,
    markers: List<Pair<Long, String>>,
): List<CompanionChapter> {
    if (duration <= 0L) return emptyList()
    val points = markers.filter { it.first in 0 until duration }.distinctBy { it.first }.sortedBy { it.first }
    val starts = when {
        points.isEmpty() || points.singleOrNull()?.first == 0L ->
            (0L until duration step 300_000L).map { it to "" }
        points.first().first > 0 -> listOf(0L to "开篇") + points
        else -> points
    }
    return starts.mapIndexed { index, (start, label) ->
        CompanionChapter(
            title = label.ifBlank { "第 ${index + 1} 节" },
            window = VideoCompanionWindow(start, starts.getOrNull(index + 1)?.first ?: duration),
        )
    }
}

internal data class VideoCompanionPlaybackSnapshot(
    val bvid: String,
    val cid: Long,
    val pageIndex: Int,
    val cidCount: Int,
    val pageTitle: String,
    val videoTitle: String,
    val videoDescription: String,
    val positionMs: Long,
    val trackKey: String,
    val trackLabel: String,
    val cues: List<SubtitleCue>,
    val hasAlternateSubtitleTracks: Boolean,
    val hasOfficialSummary: Boolean,
    val dataAccountScope: String,
    val durationMs: Long = 0,
    val tracks: List<CompanionTrack> = emptyList(),
    val loadSource: (suspend () -> Unit)? = null,
    val chapters: List<CompanionChapter> = emptyList(),
    val aid: Long = 0L,
    val upMid: Long = 0L,
)
