package com.android.purebilibili.feature.audio.library

import com.android.purebilibili.data.model.response.FavFolder
import com.android.purebilibili.data.model.response.FavFolderSource
import com.android.purebilibili.data.model.response.FavoriteData
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal fun mapListenVideoPlaylists(folders: List<FavFolder>): List<ListenVideoPlaylist> {
    return folders.mapNotNull { folder ->
        if (
            folder.source != FavFolderSource.OWNED ||
            folder.id <= 0L ||
            folder.title.isBlank()
        ) {
            return@mapNotNull null
        }
        ListenVideoPlaylist(
            mediaId = folder.id,
            title = folder.title.trim(),
            coverUrl = folder.cover.trim(),
            trackCount = folder.media_count.coerceAtLeast(0),
            source = folder.source
        )
    }.distinctBy(ListenVideoPlaylist::mediaId)
}

internal fun mapListenVideoAlbums(
    collectedFolders: List<FavFolder>,
    resources: List<FavoriteData>
): List<ListenVideoAlbum> {
    val merged = linkedMapOf<Long, ListenVideoAlbum>()
    fun upsert(candidate: ListenVideoAlbum) {
        val existing = merged[candidate.seasonId]
        merged[candidate.seasonId] = if (existing == null) {
            candidate
        } else {
            existing.copy(
                ownerMid = existing.ownerMid.takeIf { it > 0L } ?: candidate.ownerMid,
                coverUrl = existing.coverUrl.ifBlank { candidate.coverUrl },
                trackCount = maxOf(existing.trackCount, candidate.trackCount),
                artistName = existing.artistName.ifBlank { candidate.artistName }
            )
        }
    }
    collectedFolders.forEach { folder ->
        if (folder.type != 21 || folder.id <= 0L || folder.title.isBlank()) {
            return@forEach
        }
        upsert(
            ListenVideoAlbum(
                seasonId = folder.id,
                ownerMid = folder.upper?.mid?.takeIf { it > 0L } ?: folder.mid.coerceAtLeast(0L),
                title = folder.title.trim(),
                coverUrl = folder.cover.trim(),
                trackCount = folder.media_count.coerceAtLeast(0),
                artistName = folder.upper?.name.orEmpty().trim()
            )
        )
    }
    resources.forEach { resource ->
        if (resource.type != 21 || resource.title.isBlank()) {
            return@forEach
        }
        val seasonId = resource.season_id.takeIf { it > 0L }
            ?: resource.id.takeIf { it > 0L }
            ?: return@forEach
        upsert(
            ListenVideoAlbum(
                seasonId = seasonId,
                ownerMid = resource.upper?.mid?.coerceAtLeast(0L) ?: 0L,
                title = resource.title.trim(),
                coverUrl = resource.cover.trim(),
                trackCount = resource.media_count.coerceAtLeast(0),
                artistName = resource.upper?.name.orEmpty().trim()
            )
        )
    }
    return merged.values.toList()
}

internal fun FavoriteData.toListenVideoTrackOrNull(): ListenVideoTrack? {
    if (type == 21) return null
    val resolvedBvid = bvid.ifBlank { bv_id }.trim()
    val artist = upper ?: return null
    if (resolvedBvid.isBlank() || artist.mid <= 0L) return null
    return ListenVideoTrack(
        bvid = resolvedBvid,
        cid = ugc?.first_cid?.coerceAtLeast(0L) ?: 0L,
        title = title.trim().ifBlank { resolvedBvid },
        coverUrl = cover.trim(),
        durationMs = duration.coerceAtLeast(0) * 1_000L,
        artistId = artist.mid,
        artistName = artist.name.trim().ifBlank { localizedString(R.string.w13_aud_up_mid_fmt, "UP主${artist.mid}", artist.mid) },
        artistAvatarUrl = artist.face.trim()
    )
}

internal fun filterBlacklistedListenTracks(
    tracks: List<ListenVideoTrack>,
    blockedBvids: Set<String>,
): List<ListenVideoTrack> {
    if (blockedBvids.isEmpty() || tracks.isEmpty()) return tracks
    return tracks.filterNot { track ->
        val bvid = track.bvid.trim()
        bvid.isNotEmpty() && bvid in blockedBvids
    }
}

internal fun mapListenVideoArtists(
    resources: List<FavoriteData>,
    blockedBvids: Set<String> = emptySet(),
): List<ListenVideoArtist> {
    val tracks = resources
        .mapNotNull(FavoriteData::toListenVideoTrackOrNull)
        .distinctBy(ListenVideoTrack::bvid)
    return filterBlacklistedListenTracks(tracks, blockedBvids)
        .groupBy(ListenVideoTrack::artistId)
        .map { (mid, artistTracks) ->
            val first = artistTracks.first()
            ListenVideoArtist(
                mid = mid,
                name = first.artistName,
                avatarUrl = first.artistAvatarUrl,
                tracks = artistTracks
            )
        }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}

internal fun resolveListenVideoPlaybackSelection(
    tracks: List<ListenVideoTrack>,
    clickedBvid: String
): ListenVideoPlaybackSelection {
    val playableTracks = tracks
        .filter { it.bvid.isNotBlank() }
        .distinctBy(ListenVideoTrack::bvid)
    val items = playableTracks.map { track ->
        PlaylistItem(
            bvid = track.bvid,
            cid = track.cid,
            title = track.title,
            cover = track.coverUrl,
            owner = track.artistName,
            ownerFace = track.artistAvatarUrl,
            duration = track.durationMs / 1_000L
        )
    }
    val clickedIndex = playableTracks.indexOfFirst { it.bvid == clickedBvid }
    return ListenVideoPlaybackSelection(
        items = items,
        startIndex = when {
            items.isEmpty() -> -1
            clickedIndex >= 0 -> clickedIndex
            else -> 0
        }
    )
}

internal fun filterListenVideoPlaylists(
    playlists: List<ListenVideoPlaylist>,
    query: String,
): List<ListenVideoPlaylist> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return playlists
    return playlists.filter { it.title.contains(normalized, ignoreCase = true) }
}

internal fun filterListenVideoAlbums(
    albums: List<ListenVideoAlbum>,
    query: String,
): List<ListenVideoAlbum> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return albums
    return albums.filter { album ->
        album.title.contains(normalized, ignoreCase = true) ||
            album.artistName.contains(normalized, ignoreCase = true)
    }
}

internal fun filterListenVideoArtists(
    artists: List<ListenVideoArtist>,
    query: String,
): List<ListenVideoArtist> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return artists
    return artists.filter { artist ->
        artist.name.contains(normalized, ignoreCase = true) ||
            artist.tracks.any { track -> track.title.contains(normalized, ignoreCase = true) }
    }
}

internal fun parseHiddenListenVideoSections(raw: String?): Set<ListenVideoSection> {
    if (raw.isNullOrBlank()) return emptySet()
    val byName = ListenVideoSection.entries.associateBy { it.name }
    return raw.split(',')
        .mapNotNull { token -> byName[token.trim().uppercase()] }
        .toSet()
}

internal fun serializeHiddenListenVideoSections(hidden: Set<ListenVideoSection>): String =
    ListenVideoSection.entries.filter { it in hidden }.joinToString(",") { it.name }

internal fun resolveVisibleListenVideoSections(
    hidden: Set<ListenVideoSection>,
): List<ListenVideoSection> {
    val visible = ListenVideoSection.entries.filter { it !in hidden }
    return visible.ifEmpty { ListenVideoSection.entries }
}

internal fun resolveDefaultListenVideoSection(
    rawDefault: String?,
    visibleSections: List<ListenVideoSection>,
): ListenVideoSection {
    val safeVisible = visibleSections.ifEmpty { ListenVideoSection.entries }
    val requested = rawDefault?.trim()?.uppercase()?.let { name ->
        ListenVideoSection.entries.firstOrNull { it.name == name }
    }
    return if (requested != null && requested in safeVisible) requested else safeVisible.first()
}

internal fun reconcileListenVideoSectionPreferences(
    rawHidden: String?,
    rawDefault: String?,
): ListenVideoSectionPreferences {
    val parsedHidden = parseHiddenListenVideoSections(rawHidden)
    val visible = resolveVisibleListenVideoSections(parsedHidden)
    val effectiveHidden = if (visible.size == ListenVideoSection.entries.size) emptySet() else parsedHidden
    val effectiveDefault = resolveDefaultListenVideoSection(rawDefault, visible)
    return ListenVideoSectionPreferences(
        hiddenSections = effectiveHidden,
        visibleSections = visible,
        defaultSection = effectiveDefault,
    )
}

/** Returns null when attempting to hide the last remaining visible section. */
internal fun toggleListenVideoSectionVisibility(
    currentHidden: Set<ListenVideoSection>,
    section: ListenVideoSection,
    visible: Boolean,
): Set<ListenVideoSection>? {
    val nextHidden = if (visible) currentHidden - section else currentHidden + section
    if (ListenVideoSection.entries.none { it !in nextHidden }) return null
    return nextHidden
}

internal fun ListenVideoSection.displayTitle(context: android.content.Context): String = when (this) {
    ListenVideoSection.PLAYLISTS -> context.getString(R.string.w13_aud_tab_playlists)
    ListenVideoSection.ALBUMS -> context.getString(R.string.w13_aud_tab_albums)
    ListenVideoSection.ARTISTS -> context.getString(R.string.w13_aud_tab_artists)
    ListenVideoSection.LOCAL -> context.getString(R.string.local_audio_tab_title)
}

internal fun formatListenVideoVisibleSectionsSummary(
    context: android.content.Context,
    visibleSections: List<ListenVideoSection>,
): String = if (visibleSections.size == ListenVideoSection.entries.size) {
    "全部显示"
} else {
    visibleSections.joinToString("、") { it.displayTitle(context) }
}
