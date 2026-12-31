package com.android.purebilibili.feature.plugin.js

import androidx.media3.common.MimeTypes
import com.android.purebilibili.core.plugin.bpx.BpxExternalDanmakuItem
import com.android.purebilibili.core.plugin.bpx.BpxExternalSubtitleCue
import com.android.purebilibili.core.plugin.bpx.BpxPlayerMarkerItem
import com.android.purebilibili.core.plugin.js.BiliPaiJsDanmuComment
import com.android.purebilibili.core.plugin.js.ExternalMediaPlaylistItem
import com.android.purebilibili.core.plugin.js.ExternalMediaStream
import com.android.purebilibili.danmaku.engine.DanmakuItem
import com.android.purebilibili.data.model.response.ViewPoint

internal val EXTERNAL_PLAYBACK_SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)

internal fun resolveExternalMediaMimeType(
    url: String,
    declaredMimeType: String? = null,
): String? {
    val declared = declaredMimeType?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    if (declared != null) {
        return when {
            declared.contains("mpegurl") || declared == "hls" || declared.contains("vnd.apple") ->
                MimeTypes.APPLICATION_M3U8
            declared.contains("dash") || declared == "mpd" ->
                MimeTypes.APPLICATION_MPD
            declared.contains("mp4") && declared.startsWith("audio/") ->
                MimeTypes.AUDIO_MP4
            declared.contains("mp4") ->
                MimeTypes.VIDEO_MP4
            declared.contains("webm") && declared.startsWith("audio/") ->
                MimeTypes.AUDIO_WEBM
            declared.contains("webm") ->
                MimeTypes.VIDEO_WEBM
            declared.contains("x-flv") || declared == "flv" ->
                MimeTypes.VIDEO_FLV
            declared.contains("matroska") || declared == "mkv" ->
                MimeTypes.VIDEO_MATROSKA
            declared.contains("mpeg") && declared.startsWith("audio/") ->
                MimeTypes.AUDIO_MPEG
            declared.contains("/") -> declared
            else -> null
        }
    }
    val cleanPath = url.substringBefore("?").substringBefore("#").lowercase()
    return when {
        cleanPath.endsWith(".m3u8") || cleanPath.endsWith(".m3u") -> MimeTypes.APPLICATION_M3U8
        cleanPath.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
        cleanPath.endsWith(".flv") -> MimeTypes.VIDEO_FLV
        cleanPath.endsWith(".mp4") || cleanPath.endsWith(".m4v") -> MimeTypes.VIDEO_MP4
        cleanPath.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
        cleanPath.endsWith(".mkv") -> MimeTypes.VIDEO_MATROSKA
        cleanPath.endsWith(".m4a") -> MimeTypes.AUDIO_MP4
        cleanPath.endsWith(".mp3") -> MimeTypes.AUDIO_MPEG
        cleanPath.endsWith(".aac") -> MimeTypes.AUDIO_AAC
        cleanPath.endsWith(".ogg") || cleanPath.endsWith(".opus") -> MimeTypes.AUDIO_OGG
        else -> null
    }
}

internal fun resolveExternalSubtitleMimeType(
    url: String?,
    declaredMimeType: String? = null,
): String {
    val declared = declaredMimeType?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    if (declared != null) {
        return when {
            declared.contains("vtt") -> MimeTypes.TEXT_VTT
            declared.contains("srt") || declared.contains("subrip") -> MimeTypes.APPLICATION_SUBRIP
            declared.contains("ttml") || declared.contains("xml") -> MimeTypes.APPLICATION_TTML
            declared.contains("ssa") || declared.contains("ass") -> MimeTypes.TEXT_SSA
            declared.contains("/") -> declared
            else -> MimeTypes.TEXT_VTT
        }
    }
    val cleanPath = url.orEmpty().substringBefore("?").substringBefore("#").lowercase()
    return when {
        cleanPath.endsWith(".srt") -> MimeTypes.APPLICATION_SUBRIP
        cleanPath.endsWith(".ttml") || cleanPath.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
        cleanPath.endsWith(".ass") || cleanPath.endsWith(".ssa") -> MimeTypes.TEXT_SSA
        else -> MimeTypes.TEXT_VTT
    }
}

internal fun findActiveInlineSubtitleText(
    cues: List<BpxExternalSubtitleCue>,
    positionMs: Long,
): String? {
    if (cues.isEmpty() || positionMs < 0L) return null
    val sec = positionMs / 1000.0
    val matches = cues.filter { cue ->
        cue.content.isNotBlank() && sec >= cue.fromSec && sec <= cue.toSec
    }
    return matches.takeIf { it.isNotEmpty() }?.joinToString("\n") { it.content.trim() }
}

internal fun resolveNextPlaylistIndex(
    playlist: List<ExternalMediaPlaylistItem>,
    currentIndex: Int,
    isLive: Boolean,
): Int? {
    if (isLive || playlist.size <= 1) return null
    val next = currentIndex + 1
    return next.takeIf { it in playlist.indices }
}

internal fun shouldAttemptAutoReResolve(
    hasBpxResolver: Boolean,
    retryCount: Int,
    maxRetries: Int = 2,
): Boolean = hasBpxResolver && retryCount < maxRetries

internal fun isStreamExpired(stream: ExternalMediaStream, nowMs: Long): Boolean {
    val exp = stream.expiresAtMs ?: return false
    return exp > 0L && nowMs >= exp
}

internal fun mapBpxDanmakuToItems(items: List<BpxExternalDanmakuItem>): List<DanmakuItem> {
    if (items.isEmpty()) return emptyList()
    val comments = items.mapNotNull { item ->
        val text = item.text.trim()
        if (text.isEmpty()) return@mapNotNull null
        BiliPaiJsDanmuComment(
            timeMs = (item.resolvedTimeSec() * 1000.0).toLong().coerceAtLeast(0L),
            text = text,
            mode = item.mode,
            color = item.color,
        )
    }.sortedBy { it.timeMs }
    return mapJsDanmuCommentsToItems(comments)
}

internal fun mapBpxChaptersToViewPoints(
    chapters: List<BpxPlayerMarkerItem>,
    durationSec: Long,
): List<ViewPoint> {
    if (chapters.isEmpty()) return emptyList()
    val sorted = chapters.filter { it.label.isNotBlank() && it.startSec >= 0.0 }.sortedBy { it.startSec }
    return sorted.mapIndexed { index, item ->
        val from = item.startSec.toInt().coerceAtLeast(0)
        val fallbackTo = sorted.getOrNull(index + 1)?.startSec?.toInt()
            ?: durationSec.takeIf { it > from }?.toInt()
            ?: (from + 1)
        val to = (item.endSec?.toInt() ?: fallbackTo).coerceAtLeast(from + 1)
        ViewPoint(
            content = item.label.trim(),
            from = from,
            to = to,
        )
    }
}
