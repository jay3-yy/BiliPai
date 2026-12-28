package com.android.purebilibili.feature.audio.local

import androidx.compose.runtime.Immutable
import com.android.purebilibili.core.store.LOCAL_AUDIO_ID_PREFIX
import com.android.purebilibili.core.store.LocalAudioSourceType
import com.android.purebilibili.core.store.LocalAudioTrack
import com.android.purebilibili.core.store.LocalPlaylistItem
import com.android.purebilibili.feature.audio.library.ListenVideoTrack
import com.android.purebilibili.feature.video.player.PlaylistItem
import java.security.MessageDigest
import java.util.Locale

private val SUPPORTED_AUDIO_EXTENSIONS = setOf(
    "mp3", "flac", "m4a", "aac", "wav", "ogg", "opus",
    "alac", "wma", "ape", "aif", "aiff", "mka", "oga", "amr", "3ga",
)

private val SUPPORTED_AUDIO_MIME_PREFIXES = listOf("audio/")
private val SUPPORTED_EXACT_AUDIO_MIMES = setOf(
    "application/ogg",
    "application/flac",
    "application/x-flac",
)

private val COVER_IMAGE_BASE_NAMES = setOf(
    "cover", "folder", "front", "album", "albumart", "artwork", "thumb",
)

private val COVER_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")

private val SYSTEM_SOUND_PATH_SEGMENTS = setOf(
    "ringtones", "notifications", "alarms", "ui", "system",
    "callrecord", "soundrecorder", "recordings",
)

private val UNKNOWN_TAG_VALUES = setOf(
    "", "<unknown>", "unknown", "unknown artist", "unknown album", "未知", "未知歌手", "未知专辑",
)

@Immutable
internal data class LocalAudioFolderGroup(
    val key: String,
    val name: String,
    val path: String,
    val tracks: List<LocalAudioTrack>,
    val coverModel: String,
)

@Immutable
internal data class LocalAudioAlbumGroup(
    val key: String,
    val title: String,
    val artist: String,
    val tracks: List<LocalAudioTrack>,
    val coverModel: String,
)

@Immutable
internal data class LocalAudioArtistGroup(
    val key: String,
    val name: String,
    val tracks: List<LocalAudioTrack>,
    val coverModel: String,
)

internal enum class LocalAudioBrowseTab {
    ALL_SONGS,
    FOLDERS,
    ALBUMS,
    ARTISTS,
}

internal fun buildMediaStoreLocalAudioId(mediaStoreId: Long): String =
    "${LOCAL_AUDIO_ID_PREFIX}ms_$mediaStoreId"

internal fun buildSafLocalAudioId(documentUri: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(documentUri.toByteArray(Charsets.UTF_8))
    val hex = buildString(16) {
        for (i in 0 until 8) {
            append(((digest[i].toInt() ushr 4) and 0xF).toString(16))
            append((digest[i].toInt() and 0xF).toString(16))
        }
    }
    return "${LOCAL_AUDIO_ID_PREFIX}saf_$hex"
}

internal fun isSupportedLocalAudioFile(fileName: String?, mimeType: String?): Boolean {
    val ext = extractFileExtension(fileName)
    if (ext in SUPPORTED_AUDIO_EXTENSIONS) return true
    val normalizedMime = mimeType?.trim()?.lowercase(Locale.ROOT).orEmpty()
    if (normalizedMime in SUPPORTED_EXACT_AUDIO_MIMES) return true
    return SUPPORTED_AUDIO_MIME_PREFIXES.any { normalizedMime.startsWith(it) } &&
        normalizedMime != "audio/x-mpegurl" &&
        normalizedMime != "audio/mpegurl"
}

internal fun isSidecarLyricFile(fileName: String?): Boolean =
    extractFileExtension(fileName) == "lrc"

internal fun isFolderCoverImageFile(fileName: String?): Boolean {
    if (fileName.isNullOrBlank()) return false
    val ext = extractFileExtension(fileName)
    if (ext !in COVER_IMAGE_EXTENSIONS) return false
    val base = extractBaseFileName(fileName).lowercase(Locale.ROOT)
    return base in COVER_IMAGE_BASE_NAMES
}

internal fun extractFileExtension(fileName: String?): String {
    val name = fileName?.trim().orEmpty()
    val dot = name.lastIndexOf('.')
    if (dot <= 0 || dot == name.lastIndex) return ""
    return name.substring(dot + 1).lowercase(Locale.ROOT)
}

internal fun extractBaseFileName(fileName: String?): String {
    val name = fileName?.trim().orEmpty()
    val dot = name.lastIndexOf('.')
    return if (dot > 0) name.substring(0, dot) else name
}

internal fun resolveLocalAudioFormatLabel(fileName: String?, mimeType: String?): String {
    val ext = extractFileExtension(fileName)
    if (ext.isNotEmpty()) {
        return when (ext) {
            "oga" -> "OGG"
            "aif" -> "AIFF"
            else -> ext.uppercase(Locale.ROOT)
        }
    }
    val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
    return when {
        "flac" in mime -> "FLAC"
        "mpeg" in mime || "mp3" in mime -> "MP3"
        "mp4" in mime || "m4a" in mime -> "M4A"
        "aac" in mime -> "AAC"
        "opus" in mime -> "OPUS"
        "ogg" in mime -> "OGG"
        "wav" in mime -> "WAV"
        "alac" in mime -> "ALAC"
        else -> "AUDIO"
    }
}

internal fun normalizeLocalAudioTag(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed.lowercase(Locale.ROOT) in UNKNOWN_TAG_VALUES) "" else trimmed
}

internal data class ParsedFilenameMetadata(
    val title: String,
    val artist: String,
)

/**
 * 当标签缺失时从文件名解析歌手与歌名（支持 "01. 周杰伦 - 七里香.flac" / "周杰伦-七里香.mp3"）。
 */
internal fun parseLocalAudioFilename(fileName: String): ParsedFilenameMetadata {
    val base = extractBaseFileName(fileName)
        .replace(Regex("""^\s*\d{1,3}\s*[.、_\-]\s*"""), "")
        .trim()
        .ifBlank { extractBaseFileName(fileName).ifBlank { fileName } }
    val dashParts = base.split(Regex("""\s+[-–—]\s+"""), limit = 2)
    if (dashParts.size == 2 && dashParts[0].isNotBlank() && dashParts[1].isNotBlank()) {
        return ParsedFilenameMetadata(
            title = dashParts[1].trim(),
            artist = dashParts[0].trim(),
        )
    }
    return ParsedFilenameMetadata(title = base, artist = "")
}

internal fun isLikelySystemSoundPath(relativePath: String, filePath: String): Boolean {
    val combined = "$relativePath/$filePath".lowercase(Locale.ROOT).replace('\\', '/')
    if ("/android/data/" in combined || "/android/obb/" in combined || "/.cache/" in combined) {
        return true
    }
    val segments = combined.split('/').filter { it.isNotBlank() }
    return segments.any { it in SYSTEM_SOUND_PATH_SEGMENTS }
}

internal fun shouldIncludeScannedTrack(
    durationMs: Long,
    minDurationSec: Int,
    skipSystemSounds: Boolean,
    relativePath: String,
    filePath: String,
    sourceType: LocalAudioSourceType,
    excludedFolderPaths: Set<String>,
): Boolean {
    val minDurationMs = minDurationSec.coerceAtLeast(0) * 1_000L
    if (minDurationMs > 0L && durationMs in 1L until minDurationMs) {
        return false
    }
    if (sourceType == LocalAudioSourceType.MEDIA_STORE) {
        if (skipSystemSounds && isLikelySystemSoundPath(relativePath, filePath)) {
            return false
        }
        val normalizedFolder = normalizeFolderPath(relativePath.ifBlank { parentPathOf(filePath) })
        if (normalizedFolder.isNotEmpty() && normalizedFolder in excludedFolderPaths) {
            return false
        }
    }
    return true
}

internal fun normalizeFolderPath(raw: String): String =
    raw.trim().replace('\\', '/').trim('/')

internal fun parentPathOf(filePath: String): String {
    val normalized = filePath.replace('\\', '/').trimEnd('/')
    val slash = normalized.lastIndexOf('/')
    return if (slash > 0) normalized.substring(0, slash) else ""
}

internal fun extractFolderDisplayName(folderPath: String, fallback: String = "本地音乐"): String {
    val normalized = normalizeFolderPath(folderPath)
    if (normalized.isEmpty()) return fallback
    return normalized.substringAfterLast('/').ifBlank { fallback }
}

/**
 * 合并 MediaStore 与 SAF 曲目并去重：同一文件被两种来源扫到时，优先保留带 `.lrc` / SAF 元数据的版本。
 */
internal fun deduplicateLocalAudioTracks(tracks: List<LocalAudioTrack>): List<LocalAudioTrack> {
    if (tracks.size <= 1) return tracks
    val byId = linkedMapOf<String, LocalAudioTrack>()
    val bySignature = linkedMapOf<String, LocalAudioTrack>()
    for (track in tracks) {
        byId[track.id] = track
    }
    for (track in byId.values) {
        val signature = buildTrackDedupSignature(track)
        val existing = bySignature[signature]
        if (existing == null) {
            bySignature[signature] = track
        } else {
            val preferIncoming = when {
                existing.lyricsUri.isBlank() && track.lyricsUri.isNotBlank() -> true
                existing.coverUri.isBlank() && track.coverUri.isNotBlank() -> true
                existing.sourceType == LocalAudioSourceType.MEDIA_STORE &&
                    track.sourceType == LocalAudioSourceType.SAF_FOLDER &&
                    existing.lyricsUri.isBlank() -> true
                else -> false
            }
            if (preferIncoming) {
                bySignature[signature] = track
            }
        }
    }
    return bySignature.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
}

private fun buildTrackDedupSignature(track: LocalAudioTrack): String {
    val normalizedName = track.fileName.trim().lowercase(Locale.ROOT)
    val durationBucket = (track.durationMs / 1_000L).coerceAtLeast(0L)
    if (normalizedName.isNotEmpty() && track.sizeBytes > 0L) {
        return "file:$normalizedName:${track.sizeBytes}:$durationBucket"
    }
    return "uri:${track.contentUri}"
}

internal fun filterLocalAudioTracks(
    tracks: List<LocalAudioTrack>,
    query: String,
): List<LocalAudioTrack> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return tracks
    return tracks.filter { track ->
        track.title.contains(normalized, ignoreCase = true) ||
            track.artist.contains(normalized, ignoreCase = true) ||
            track.album.contains(normalized, ignoreCase = true) ||
            track.folderName.contains(normalized, ignoreCase = true) ||
            track.fileName.contains(normalized, ignoreCase = true)
    }
}

internal fun groupLocalAudioByFolder(tracks: List<LocalAudioTrack>): List<LocalAudioFolderGroup> {
    return tracks
        .groupBy { track ->
            val key = track.folderPath.ifBlank { track.folderName }.ifBlank { "root" }
            key
        }
        .map { (key, list) ->
            val first = list.first()
            LocalAudioFolderGroup(
                key = key,
                name = first.folderName.ifBlank { extractFolderDisplayName(key) },
                path = first.folderPath,
                tracks = list,
                coverModel = list.firstOrNull { it.coverUri.isNotBlank() || it.folderCoverUri.isNotBlank() }
                    ?.displayCoverModel
                    ?: first.displayCoverModel,
            )
        }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}

internal fun groupLocalAudioByAlbum(
    tracks: List<LocalAudioTrack>,
    unknownAlbumLabel: String = "未知专辑",
): List<LocalAudioAlbumGroup> {
    return tracks
        .groupBy { it.album.ifBlank { unknownAlbumLabel } }
        .map { (album, list) ->
            val first = list.first()
            LocalAudioAlbumGroup(
                key = album.lowercase(Locale.ROOT),
                title = album,
                artist = list.map { it.artist }.filter { it.isNotBlank() }.distinct().take(2).joinToString(" / "),
                tracks = list,
                coverModel = first.displayCoverModel,
            )
        }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
}

internal fun groupLocalAudioByArtist(
    tracks: List<LocalAudioTrack>,
    unknownArtistLabel: String = "未知歌手",
): List<LocalAudioArtistGroup> {
    return tracks
        .groupBy { it.artist.ifBlank { unknownArtistLabel } }
        .map { (artist, list) ->
            LocalAudioArtistGroup(
                key = artist.lowercase(Locale.ROOT),
                name = artist,
                tracks = list,
                coverModel = list.first().displayCoverModel,
            )
        }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}

internal fun LocalAudioTrack.toPlaylistItem(): PlaylistItem = PlaylistItem(
    bvid = id,
    cid = 0L,
    title = title,
    cover = displayCoverModel,
    owner = artist.ifBlank { album.ifBlank { formatLabel } },
    duration = (durationMs / 1_000L).coerceAtLeast(0L),
    localAudioUri = contentUri,
    localAlbum = album,
    localLyricsUri = lyricsUri.takeIf { it.isNotBlank() },
    localFilePath = filePath,
)

internal fun LocalAudioTrack.toLocalPlaylistItem(): LocalPlaylistItem = LocalPlaylistItem(
    bvid = id,
    title = title,
    cover = displayCoverModel,
    owner = artist.ifBlank { album },
    durationSec = (durationMs / 1_000L).coerceAtLeast(0L),
    localAudioUri = contentUri,
    localAlbum = album,
)

internal fun LocalAudioTrack.toListenVideoTrack(): ListenVideoTrack = ListenVideoTrack(
    bvid = id,
    cid = 0L,
    title = title,
    coverUrl = displayCoverModel,
    durationMs = durationMs,
    artistId = 0L,
    artistName = artist.ifBlank { album.ifBlank { formatLabel } },
    artistAvatarUrl = "",
)

internal fun LocalPlaylistItem.toPlaylistItem(): PlaylistItem = PlaylistItem(
    bvid = bvid,
    cid = 0L,
    title = title,
    cover = cover,
    owner = owner,
    duration = durationSec,
    localAudioUri = localAudioUri.takeIf { it.isNotBlank() },
    localAlbum = localAlbum,
)

internal fun formatLocalAudioSubtitle(
    artist: String,
    album: String,
    formatLabel: String,
    durationMs: Long,
    unknownArtistLabel: String = "未知歌手",
): String {
    val parts = buildList {
        add(artist.ifBlank { unknownArtistLabel })
        if (album.isNotBlank()) add(album)
        if (formatLabel.isNotBlank()) add(formatLabel)
        if (durationMs > 0L) {
            val totalSec = durationMs / 1_000L
            val mins = totalSec / 60L
            val secs = totalSec % 60L
            add("%02d:%02d".format(Locale.ROOT, mins, secs))
        }
    }
    return parts.joinToString(" · ")
}
