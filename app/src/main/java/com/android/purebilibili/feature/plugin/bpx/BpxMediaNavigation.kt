package com.android.purebilibili.feature.plugin.bpx

import androidx.compose.runtime.staticCompositionLocalOf
import com.android.purebilibili.core.plugin.bpx.BpxFeedItem
import com.android.purebilibili.core.plugin.bpx.BpxMediaDetailResult
import com.android.purebilibili.core.plugin.bpx.BpxMediaEpisode
import com.android.purebilibili.core.plugin.bpx.InstalledBpxRecord
import com.android.purebilibili.core.plugin.js.ExternalMediaBpxResolver
import com.android.purebilibili.core.plugin.js.ExternalMediaLaunchStore
import com.android.purebilibili.core.plugin.js.ExternalMediaPlaylistItem
import com.android.purebilibili.core.plugin.js.toExternalMediaStream
import com.android.purebilibili.core.plugin.js.toExternalPlaylistItem

/**
 * 全局站内外部媒体播放器启动器（由 `AppNavigation` 提供，供首页、搜索、插件中心及所有 BPX 面板直接调起）。
 */
val LocalExternalMediaLauncher = staticCompositionLocalOf<((launchId: String) -> Unit)?> { null }

/**
 * 全局全屏 BPX 频道页导航器（由 `AppNavigation` 提供，接收 extensionId 与 mountId）。
 */
val LocalBpxChannelLauncher = staticCompositionLocalOf<((extensionId: String, mountId: String) -> Unit)?> { null }

internal fun launchBpxFeedItemPlayback(
    record: InstalledBpxRecord,
    target: BpxFeedItem,
    siblingItems: List<BpxFeedItem>,
    onLaunch: (launchId: String) -> Unit,
): Boolean {
    if (!record.manifest.permissions.externalPlayback) return false
    val resolveMount = record.manifest.mounts.firstOrNull { it.slot == "media.resolve" }
    val resolver = resolveMount?.let {
        ExternalMediaBpxResolver(extensionId = record.manifest.id, resolveMountId = it.id)
    }
    if (!target.hasDirectStreams && resolver == null) return false

    val playableSiblings = siblingItems.filter { item ->
        item.isExternalPlayable && (item.hasDirectStreams || resolver != null)
    }
    val playlist = playableSiblings.map { item ->
        ExternalMediaPlaylistItem(
            id = item.id.ifBlank { item.mediaId ?: item.title },
            title = item.title,
            subtitle = item.epgNow?.takeIf { it.isNotBlank() }?.let { "正在播出：$it" } ?: item.subtitle,
            badge = item.badge ?: if (item.isLive || item.mediaKind == "live") "LIVE" else null,
            coverUrl = item.coverUrl,
            mediaId = item.mediaId?.takeIf { it.isNotBlank() } ?: item.id.takeIf { it.isNotBlank() },
            mediaKind = item.mediaKind,
            isLive = item.isLive || item.mediaKind == "live",
            streams = item.streams.map { it.toExternalMediaStream() },
            meta = item.meta,
        )
    }
    val targetIndex = playableSiblings.indexOfFirst { it === target || (it.id.isNotBlank() && it.id == target.id) }
        .coerceAtLeast(0)
    val launchId = ExternalMediaLaunchStore.putUniversal(
        title = target.title,
        subtitle = target.epgNow?.takeIf { it.isNotBlank() }?.let { "正在播出：$it" } ?: target.subtitle,
        coverUrl = target.coverUrl,
        isLive = target.isLive || target.mediaKind == "live",
        mediaKind = target.mediaKind,
        streams = target.streams.map { it.toExternalMediaStream() },
        playlist = playlist,
        currentPlaylistIndex = targetIndex,
        bpxResolver = resolver,
        mediaId = target.mediaId?.takeIf { it.isNotBlank() } ?: target.id.takeIf { it.isNotBlank() },
        meta = target.meta,
    )
    onLaunch(launchId)
    return true
}

internal fun launchBpxEpisodePlayback(
    record: InstalledBpxRecord,
    detail: BpxMediaDetailResult,
    episodes: List<BpxMediaEpisode>,
    episodeIndex: Int,
    onLaunch: (launchId: String) -> Unit,
): Boolean {
    if (!record.manifest.permissions.externalPlayback) return false
    val target = episodes.getOrNull(episodeIndex) ?: return false
    val resolveMount = record.manifest.mounts.firstOrNull { it.slot == "media.resolve" }
    val resolver = resolveMount?.let {
        ExternalMediaBpxResolver(extensionId = record.manifest.id, resolveMountId = it.id)
    }
    val hasDirect = target.streams.any { it.url.isNotBlank() }
    if (!hasDirect && resolver == null) return false

    val playlist = episodes.map { ep ->
        ep.toExternalPlaylistItem(
            fallbackCoverUrl = detail.coverUrl,
            fallbackMediaKind = detail.mediaKind,
            fallbackIsLive = detail.isLive,
        )
    }
    val resolvedTitle = if (detail.title.isNotBlank() && !target.title.contains(detail.title)) {
        "${detail.title} · ${target.title}"
    } else {
        target.title
    }
    val launchId = ExternalMediaLaunchStore.putUniversal(
        title = resolvedTitle,
        subtitle = target.subtitle ?: detail.subtitle,
        coverUrl = target.coverUrl ?: detail.coverUrl,
        isLive = target.isLive || detail.isLive,
        mediaKind = detail.mediaKind,
        streams = target.streams.map { it.toExternalMediaStream() },
        playlist = playlist,
        currentPlaylistIndex = episodeIndex.coerceIn(0, playlist.lastIndex.coerceAtLeast(0)),
        bpxResolver = resolver,
        mediaId = target.mediaId?.takeIf { it.isNotBlank() } ?: target.id.takeIf { it.isNotBlank() },
        episodeId = target.id.takeIf { it.isNotBlank() },
        meta = detail.meta + target.meta,
    )
    onLaunch(launchId)
    return true
}
