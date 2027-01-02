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
    val cleaned = raw
        ?.replace('\u0000', ' ')
        ?.replace(Regex("""[\p{Cc}&&[^\r\n\t]]+"""), "")
        ?.replace(Regex("""\s+"""), " ")
        ?.trim()
        .orEmpty()
    if (cleaned.isEmpty()) return ""
    val repaired = repairMojibakeTag(cleaned)
    return if (repaired.lowercase(Locale.ROOT) in UNKNOWN_TAG_VALUES) "" else repaired
}

/**
 * 判断字符串是否像 ISO-8859-1 误解码产生的乱码（全字符 <= 0xFF 且包含 0x80..0xFF 字节）。
 */
internal fun isLikelyLatin1Mojibake(text: String): Boolean {
    if (text.length < 2) return false
    var highByteCount = 0
    for (ch in text) {
        val code = ch.code
        if (code > 0xFF) return false
        if (code in 0x80..0xFF) highByteCount++
    }
    return highByteCount >= 2
}

internal fun containsCjkOrKanaOrHangul(text: String): Boolean {
    for (ch in text) {
        val block = Character.UnicodeBlock.of(ch)
        if (block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS ||
            block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A ||
            block == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS ||
            block == Character.UnicodeBlock.HIRAGANA ||
            block == Character.UnicodeBlock.KATAKANA ||
            block == Character.UnicodeBlock.HANGUL_SYLLABLES
        ) {
            return true
        }
    }
    return false
}

/**
 * 将被系统按 ISO-8859-1 误解码的 UTF-8 / GB18030 标签恢复为正常文本；
 * 仅在解码无替换符且产出可识别东亚字符时替换，避免误伤真西欧重音文字（如 Café / Björk）。
 */
internal fun repairMojibakeTag(text: String): String {
    if (!isLikelyLatin1Mojibake(text)) return text
    val rawBytes = text.toByteArray(Charsets.ISO_8859_1)
    val strictUtf8 = runCatching {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(rawBytes))
            .toString()
    }.getOrNull()
    if (!strictUtf8.isNullOrBlank() && '\uFFFD' !in strictUtf8 && containsCjkOrKanaOrHangul(strictUtf8)) {
        return strictUtf8.trim()
    }
    val strictGb18030 = runCatching {
        java.nio.charset.Charset.forName("GB18030").newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(rawBytes))
            .toString()
    }.getOrNull()
    if (!strictGb18030.isNullOrBlank() && '\uFFFD' !in strictGb18030 && containsCjkOrKanaOrHangul(strictGb18030)) {
        return strictGb18030.trim()
    }
    return text
}

internal fun cleanFilenameDisplaySegment(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    // 仅在没有空格但包含下划线（典型下载/无标签文件名格式如 Andra_Day）时将下划线转为空格。
    val normalized = if ('_' in trimmed && ' ' !in trimmed) {
        trimmed.replace('_', ' ')
    } else {
        trimmed
    }
    return normalized.replace(Regex("""\s+"""), " ").trim()
}

internal data class ParsedFilenameMetadata(
    val title: String,
    val artist: String,
    val parts: Pair<String, String>? = null,
)

/**
 * 当标签缺失时从文件名解析歌手与歌名（支持 "01. 周杰伦 - 七里香.flac" / "周杰伦-七里香.mp3" / "Andra_Day_-_Rise_Up.wav"）。
 */
internal fun parseLocalAudioFilename(fileName: String): ParsedFilenameMetadata {
    val rawBase = extractBaseFileName(fileName)
        .replace(Regex("""^\s*\d{1,3}\s*[.、_\-]\s*"""), "")
        .trim()
        .ifBlank { extractBaseFileName(fileName).ifBlank { fileName } }
    val normalizedBase = if ('_' in rawBase && ' ' !in rawBase) {
        rawBase.replace(Regex("""_+"""), " ").trim()
    } else {
        rawBase
    }
    val spacedDashParts = normalizedBase.split(Regex("""\s+[-–—]\s+"""), limit = 2)
    if (spacedDashParts.size == 2 && spacedDashParts[0].isNotBlank() && spacedDashParts[1].isNotBlank()) {
        val left = cleanFilenameDisplaySegment(spacedDashParts[0])
        val right = cleanFilenameDisplaySegment(spacedDashParts[1])
        return ParsedFilenameMetadata(
            title = right,
            artist = left,
            parts = left to right,
        )
    }
    // 兼容无空格连字符格式（如 "周杰伦-七里香.mp3"），要求两侧均非空且至少一侧包含 CJK 字符，避免误拆英文连字符词（如 Spider-Man）。
    val tightDashParts = normalizedBase.split(Regex("""[-–—]"""), limit = 2)
    if (tightDashParts.size == 2) {
        val left = cleanFilenameDisplaySegment(tightDashParts[0])
        val right = cleanFilenameDisplaySegment(tightDashParts[1])
        if (left.isNotBlank() && right.isNotBlank() &&
            (containsCjkOrKanaOrHangul(left) || containsCjkOrKanaOrHangul(right))
        ) {
            return ParsedFilenameMetadata(
                title = right,
                artist = left,
                parts = left to right,
            )
        }
    }
    return ParsedFilenameMetadata(
        title = cleanFilenameDisplaySegment(normalizedBase).ifBlank { normalizedBase },
        artist = "",
        parts = null,
    )
}

internal data class ResolvedLocalAudioMetadata(
    val title: String,
    val artist: String,
    val album: String,
)

/**
 * 合并音频标签与文件名解析结果：
 * - 修复 MediaStore 把完整文件名塞入 TITLE 且缺失 ARTIST 时的未拆分问题；
 * - 当一侧标签存在（如已有 TITLE="Rise Up"）而另一侧缺失时，通过文件名两端比对精确提取另一侧，彻底避免 "Rise Up - Andra Day.mp3" 歌名与歌手颠倒或重复；
 * - 当双侧标签均缺失时，结合同目录/曲库已知歌手列表 [knownArtistsLower] 纠正 "Title - Artist" 格式。
 */
internal fun resolveLocalAudioMetadata(
    rawTitle: String?,
    rawArtist: String?,
    rawAlbumArtist: String?,
    rawAlbum: String?,
    fileName: String,
    knownArtistsLower: Set<String> = emptySet(),
): ResolvedLocalAudioMetadata {
    var title = normalizeLocalAudioTag(rawTitle)
    var artist = normalizeLocalAudioTag(rawArtist)
        .ifBlank { normalizeLocalAudioTag(rawAlbumArtist) }
    val album = normalizeLocalAudioTag(rawAlbum)
    val parsedName = parseLocalAudioFilename(fileName)
    val baseFileName = extractBaseFileName(fileName).trim()

    // 部分无标签音频（如 WAV/下载 MP3）会被 MediaStore 直接用原始文件名填充 TITLE。
    if (artist.isBlank() && parsedName.parts != null &&
        (title.equals(baseFileName, ignoreCase = true) ||
            cleanFilenameDisplaySegment(title).equals(cleanFilenameDisplaySegment(baseFileName), ignoreCase = true))
    ) {
        title = ""
    }

    val parts = parsedName.parts
    if (title.isNotBlank() && artist.isBlank()) {
        // 仅当文件名有一侧与已知歌名匹配时，才把另一侧作为歌手；避免把无关前缀（如 "01"、"Live"）误当歌手。
        artist = when {
            parts != null && parts.first.equals(title, ignoreCase = true) -> parts.second
            parts != null && parts.second.equals(title, ignoreCase = true) -> parts.first
            else -> ""
        }
    } else if (title.isBlank() && artist.isNotBlank()) {
        title = when {
            parts != null && parts.first.equals(artist, ignoreCase = true) -> parts.second
            parts != null && parts.second.equals(artist, ignoreCase = true) -> parts.first
            else -> parsedName.title
        }
    } else if (title.isBlank() && artist.isBlank()) {
        if (parts != null && knownArtistsLower.isNotEmpty()) {
            val leftKnown = parts.first.lowercase(Locale.ROOT) in knownArtistsLower
            val rightKnown = parts.second.lowercase(Locale.ROOT) in knownArtistsLower
            if (rightKnown && !leftKnown) {
                title = parts.first
                artist = parts.second
            } else {
                title = parts.second
                artist = parts.first
            }
        } else {
            title = parsedName.title
            artist = parsedName.artist
        }
    }

    // 清洗仅剩无标签下划线文件名的标题
    if (title.equals(baseFileName, ignoreCase = true) && '_' in title && ' ' !in title) {
        title = cleanFilenameDisplaySegment(title)
    }
    return ResolvedLocalAudioMetadata(
        title = title.ifBlank { parsedName.title.ifBlank { fileName } },
        artist = artist,
        album = album,
    )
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
