package com.android.purebilibili.core.player.dash

import com.android.purebilibili.core.network.cdn.CdnUrlClassifier
import com.android.purebilibili.data.model.response.DashAudio
import com.android.purebilibili.data.model.response.DashVideo
import com.android.purebilibili.data.model.response.SegmentBase
import java.util.Locale

fun buildLocalDashManifest(
    durationMs: Long,
    minBufferTimeMs: Long,
    videoTracks: List<DashVideo>,
    audioTracks: List<DashAudio>
): String {
    return buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?>""")
        append('\n')
        append(
            """
            <MPD xmlns="urn:mpeg:dash:schema:mpd:2011" xmlns:dvb="urn:dvb:dash:dash-extensions:2014-1" type="static" profiles="urn:mpeg:dash:profile:isoff-on-demand:2011" mediaPresentationDuration="${durationMs.toIsoDuration()}" minBufferTime="${minBufferTimeMs.toIsoDuration()}">
              <Period>
            """.trimIndent()
        )
        append('\n')
        if (videoTracks.isNotEmpty()) {
            val mimeType = videoTracks.first().mimeType.ifBlank { "video/mp4" }
            append("""    <AdaptationSet contentType="video" mimeType="${mimeType.escapeXml()}">""")
            append('\n')
            videoTracks.forEach { track ->
                appendRepresentation(track)
            }
            append("    </AdaptationSet>\n")
        }
        if (audioTracks.isNotEmpty()) {
            val mimeType = audioTracks.first().mimeType.ifBlank { "audio/mp4" }
            append("""    <AdaptationSet contentType="audio" mimeType="${mimeType.escapeXml()}">""")
            append('\n')
            audioTracks.forEach { track ->
                appendRepresentation(track)
            }
            append("    </AdaptationSet>\n")
        }
        append("  </Period>\n")
        append("</MPD>\n")
    }
}

private fun StringBuilder.appendRepresentation(track: DashVideo) {
    append(
        """      <Representation id="${track.id}" bandwidth="${track.bandwidth}" codecs="${track.codecs.escapeXml()}" width="${track.width}" height="${track.height}" frameRate="${track.frameRate.escapeXml()}">"""
    )
    append('\n')
    appendBaseUrls(track.getValidUrl(), track.baseUrl, track.backupUrl)
    appendSegmentBase(track.segmentBase)
    append("      </Representation>\n")
}

private fun StringBuilder.appendRepresentation(track: DashAudio) {
    append(
        """      <Representation id="${track.id}" bandwidth="${track.bandwidth}" codecs="${track.codecs.escapeXml()}">"""
    )
    append('\n')
    appendBaseUrls(track.getValidUrl(), track.baseUrl, track.backupUrl)
    appendSegmentBase(track.segmentBase)
    append("      </Representation>\n")
}

private fun StringBuilder.appendBaseUrls(
    primaryUrl: String,
    baseUrl: String,
    backupUrls: List<String>?,
) {
    val urls = CdnUrlClassifier.collectOrderedDashBaseUrls(
        primaryUrl = primaryUrl,
        baseUrl = baseUrl,
        backupUrls = backupUrls,
    ).ifEmpty { listOf(primaryUrl) }
    if (urls.size == 1) {
        append("        <BaseURL>${urls.first().escapeXml()}</BaseURL>\n")
        return
    }
    urls.forEachIndexed { index, url ->
        append("""        <BaseURL dvb:priority="${index + 1}">${url.escapeXml()}</BaseURL>""")
        append('\n')
    }
}

private fun StringBuilder.appendSegmentBase(segmentBase: SegmentBase?) {
    if (segmentBase == null) return
    val indexRange = segmentBase.indexRange?.takeIf { it.isNotBlank() } ?: return
    append("""        <SegmentBase indexRange="${indexRange.escapeXml()}">""")
    append('\n')
    segmentBase.initialization?.takeIf { it.isNotBlank() }?.let { initialization ->
        append("""          <Initialization range="${initialization.escapeXml()}"/>""")
        append('\n')
    }
    append("        </SegmentBase>\n")
}

private fun Long.toIsoDuration(): String {
    val seconds = this.coerceAtLeast(0L) / 1000.0
    return String.format(Locale.US, "PT%.3fS", seconds)
}

private fun String.escapeXml(): String {
    return this
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
