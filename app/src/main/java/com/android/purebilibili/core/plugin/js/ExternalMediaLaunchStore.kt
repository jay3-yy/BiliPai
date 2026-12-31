package com.android.purebilibili.core.plugin.js

import com.android.purebilibili.core.plugin.bpx.BpxExternalDanmakuItem
import com.android.purebilibili.core.plugin.bpx.BpxExternalSubtitleCue
import com.android.purebilibili.core.plugin.bpx.BpxMediaEpisode
import com.android.purebilibili.core.plugin.bpx.BpxMediaResolveResult
import com.android.purebilibili.core.plugin.bpx.BpxMediaStream
import com.android.purebilibili.core.plugin.bpx.BpxMediaSubtitleTrack
import com.android.purebilibili.core.plugin.bpx.BpxPlayerMarkerItem
import java.util.UUID

data class ExternalMediaStream(
    val id: String = "default",
    val title: String = "默认线路",
    val url: String,
    val audioUrl: String? = null,
    val mimeType: String? = null,
    val quality: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val isLive: Boolean = false,
    val expiresAtMs: Long? = null,
)

data class ExternalMediaSubtitle(
    val id: String = "sub",
    val label: String = "字幕",
    val language: String? = null,
    val url: String? = null,
    val mimeType: String? = null,
    val cues: List<BpxExternalSubtitleCue> = emptyList(),
    val isDefault: Boolean = false,
)

data class ExternalMediaPlaylistItem(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val badge: String? = null,
    val coverUrl: String? = null,
    val mediaId: String? = null,
    val episodeId: String? = null,
    val mediaKind: String? = null,
    val isLive: Boolean = false,
    val streams: List<ExternalMediaStream> = emptyList(),
    val meta: Map<String, String> = emptyMap(),
)

data class ExternalMediaBpxResolver(
    val extensionId: String,
    val resolveMountId: String? = null,
)

data class ExternalMediaLaunchRequest(
    val launchId: String,
    val title: String,
    val subtitle: String? = null,
    val coverUrl: String? = null,
    val isLive: Boolean = false,
    val mediaKind: String? = null,
    val streams: List<ExternalMediaStream> = emptyList(),
    val selectedStreamIndex: Int = 0,
    val subtitles: List<ExternalMediaSubtitle> = emptyList(),
    val danmakuItems: List<BpxExternalDanmakuItem> = emptyList(),
    val chapters: List<BpxPlayerMarkerItem> = emptyList(),
    val playlist: List<ExternalMediaPlaylistItem> = emptyList(),
    val currentPlaylistIndex: Int = 0,
    val bpxResolver: ExternalMediaBpxResolver? = null,
    val mediaId: String? = null,
    val episodeId: String? = null,
    val meta: Map<String, String> = emptyMap(),
    /** 提供第三方弹幕的传统 JS 插件 ID；null 表示不走传统弹幕。 */
    val danmakuPluginId: String? = null,
)

fun BiliPaiJsMediaStream.toExternalMediaStream(): ExternalMediaStream = ExternalMediaStream(
    id = id,
    title = title,
    url = url,
    mimeType = contentType,
    headers = headers,
)

fun BpxMediaStream.toExternalMediaStream(): ExternalMediaStream = ExternalMediaStream(
    id = id,
    title = title.ifBlank { quality ?: "默认线路" },
    url = url,
    audioUrl = audioUrl?.takeIf { it.isNotBlank() },
    mimeType = mimeType?.takeIf { it.isNotBlank() },
    quality = quality?.takeIf { it.isNotBlank() },
    headers = headers,
    isLive = isLive,
    expiresAtMs = expiresAtMs,
)

fun BpxMediaSubtitleTrack.toExternalMediaSubtitle(): ExternalMediaSubtitle = ExternalMediaSubtitle(
    id = id,
    label = label,
    language = language?.takeIf { it.isNotBlank() },
    url = url?.takeIf { it.isNotBlank() },
    mimeType = mimeType?.takeIf { it.isNotBlank() },
    cues = cues,
    isDefault = isDefault,
)

fun BpxMediaEpisode.toExternalPlaylistItem(
    fallbackCoverUrl: String? = null,
    fallbackMediaKind: String? = null,
    fallbackIsLive: Boolean = false,
): ExternalMediaPlaylistItem = ExternalMediaPlaylistItem(
    id = id.ifBlank { mediaId ?: title },
    title = title,
    subtitle = subtitle,
    badge = badge,
    coverUrl = coverUrl ?: fallbackCoverUrl,
    mediaId = mediaId?.takeIf { it.isNotBlank() } ?: id.takeIf { it.isNotBlank() },
    episodeId = id.takeIf { it.isNotBlank() },
    mediaKind = fallbackMediaKind,
    isLive = isLive || fallbackIsLive,
    streams = streams.map { it.toExternalMediaStream() },
    meta = meta,
)

fun BpxMediaResolveResult.toExternalStreams(): List<ExternalMediaStream> =
    streams.map { it.toExternalMediaStream() }

fun BpxMediaResolveResult.toExternalSubtitles(): List<ExternalMediaSubtitle> =
    subtitles.map { it.toExternalMediaSubtitle() }

object ExternalMediaLaunchStore {
    private const val MAX_CACHED_LAUNCH_REQUESTS = 16
    private val requests = object : LinkedHashMap<String, ExternalMediaLaunchRequest>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, ExternalMediaLaunchRequest>?
        ): Boolean = size > MAX_CACHED_LAUNCH_REQUESTS
    }

    /** 兼容传统 `.bilipai.js` 插件入口。 */
    @Synchronized
    fun put(
        title: String,
        coverUrl: String?,
        streams: List<BiliPaiJsMediaStream>,
        selectedStreamIndex: Int = 0,
        danmakuPluginId: String? = null,
    ): String {
        val converted = streams.map { it.toExternalMediaStream() }
        return putUniversal(
            title = title,
            coverUrl = coverUrl,
            streams = converted,
            selectedStreamIndex = selectedStreamIndex,
            danmakuPluginId = danmakuPluginId,
        )
    }

    @Synchronized
    fun putUniversal(
        title: String,
        subtitle: String? = null,
        coverUrl: String? = null,
        isLive: Boolean = false,
        mediaKind: String? = null,
        streams: List<ExternalMediaStream> = emptyList(),
        selectedStreamIndex: Int = 0,
        subtitles: List<ExternalMediaSubtitle> = emptyList(),
        danmakuItems: List<BpxExternalDanmakuItem> = emptyList(),
        chapters: List<BpxPlayerMarkerItem> = emptyList(),
        playlist: List<ExternalMediaPlaylistItem> = emptyList(),
        currentPlaylistIndex: Int = 0,
        bpxResolver: ExternalMediaBpxResolver? = null,
        mediaId: String? = null,
        episodeId: String? = null,
        meta: Map<String, String> = emptyMap(),
        danmakuPluginId: String? = null,
    ): String {
        val launchId = UUID.randomUUID().toString()
        requests[launchId] = ExternalMediaLaunchRequest(
            launchId = launchId,
            title = title,
            subtitle = subtitle,
            coverUrl = coverUrl,
            isLive = isLive,
            mediaKind = mediaKind,
            streams = streams,
            selectedStreamIndex = selectedStreamIndex.coerceIn(0, streams.lastIndex.coerceAtLeast(0)),
            subtitles = subtitles,
            danmakuItems = danmakuItems,
            chapters = chapters,
            playlist = playlist,
            currentPlaylistIndex = currentPlaylistIndex.coerceIn(0, playlist.lastIndex.coerceAtLeast(0)),
            bpxResolver = bpxResolver,
            mediaId = mediaId,
            episodeId = episodeId,
            meta = meta,
            danmakuPluginId = danmakuPluginId,
        )
        return launchId
    }

    @Synchronized
    fun get(launchId: String): ExternalMediaLaunchRequest? = requests[launchId]

    @Synchronized
    fun remove(launchId: String) {
        requests.remove(launchId)
    }

    @Synchronized
    fun trimToSize(maxEntries: Int) {
        val safeMax = maxEntries.coerceAtLeast(0)
        val iterator = requests.entries.iterator()
        while (requests.size > safeMax && iterator.hasNext()) {
            iterator.next()
            iterator.remove()
        }
    }
}
