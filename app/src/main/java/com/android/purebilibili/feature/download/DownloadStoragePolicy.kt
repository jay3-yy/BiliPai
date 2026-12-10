package com.android.purebilibili.feature.download

import java.io.File
import java.nio.charset.StandardCharsets
import com.android.purebilibili.core.util.decodeUrlComponentCompat

private val INVALID_FILE_NAME_CHARS = Regex("[\\\\/:*?\"<>|\\n\\r\\t]")
private val MULTI_UNDERSCORE = Regex("_+")
private val MULTI_SPACE = Regex("\\s+")

fun sanitizeLegacyCustomPath(customPath: String?, appScopedRoot: String): String? {
    if (customPath.isNullOrBlank()) return null
    if (customPath.startsWith("content://", ignoreCase = true)) return null

    val normalizedRoot = normalizePath(appScopedRoot)
    val normalizedPath = normalizePath(customPath)

    if (normalizedRoot.isBlank() || normalizedPath.isBlank()) return null
    return if (normalizedPath == normalizedRoot || normalizedPath.startsWith("$normalizedRoot/")) {
        normalizedPath
    } else {
        null
    }
}

fun buildSafeExportDisplayName(
    title: String,
    qualityDesc: String,
    extension: String
): String {
    val safeTitle = sanitizeFileNamePart(title).ifBlank { "video" }
    val safeQuality = sanitizeFileNamePart(qualityDesc)
    val baseName = if (safeQuality.isBlank()) safeTitle else "${safeTitle}_$safeQuality"
    val safeExt = extension.trim().trimStart('.').ifBlank { "mp4" }
    return "$baseName.$safeExt"
}

fun resolveExportAuthorFolderName(task: DownloadTask): String? {
    val ownerName = sanitizeFileNamePart(task.ownerName)
    return ownerName.take(80).trim(' ', '_', '.').ifBlank { null }
}

fun resolveExportSubfolderName(task: DownloadTask): String? {
    val groupTitle = sanitizeFileNamePart(task.groupTitle.orEmpty())
    return groupTitle.take(80).trim(' ', '_', '.').ifBlank { null }
}

fun buildStructuredExportBaseName(task: DownloadTask): String {
    val safeTitle = sanitizeFileNamePart(task.title).ifBlank { "video" }
    val safeEpisode = sanitizeFileNamePart(task.episodeLabel.orEmpty())
    val safeAuthor = sanitizeFileNamePart(task.ownerName)
    val safeQuality = sanitizeFileNamePart(task.qualityDesc)

    val episodePrefix = if (
        safeEpisode.isNotBlank() &&
        !safeTitle.startsWith(safeEpisode, ignoreCase = true)
    ) {
        "${safeEpisode}_"
    } else {
        ""
    }
    val suffix = listOf(safeAuthor, safeQuality)
        .filter { it.isNotBlank() }
        .joinToString("_")
    val fixedLength = episodePrefix.length + if (suffix.isBlank()) 0 else suffix.length + 1
    val availableTitleLength = (160 - fixedLength).coerceAtLeast(1)
    val trimmedTitle = safeTitle.take(availableTitleLength)
    val rawBase = buildList {
        add("$episodePrefix$trimmedTitle")
        if (safeAuthor.isNotBlank()) add(safeAuthor)
        if (safeQuality.isNotBlank()) add(safeQuality)
    }.joinToString("_")

    return rawBase.take(160).trim(' ', '_', '.').ifBlank { "video" }
}

fun buildSafeSubtitleExportDisplayName(
    baseName: String,
    languageCode: String?,
    isOnlySubtitle: Boolean
): String {
    val safeBase = sanitizeFileNamePart(baseName).ifBlank { "video" }
    if (isOnlySubtitle) {
        return "$safeBase.srt"
    }
    val safeLang = sanitizeFileNamePart(languageCode.orEmpty())
    return if (safeLang.isBlank()) "$safeBase.srt" else "$safeBase.$safeLang.srt"
}

fun resolveManagedDownloadDirectory(
    filesDir: File,
    externalFilesRoot: File?,
    customPath: String?
): File {
    val defaultDir = (externalFilesRoot?.resolve("downloads") ?: File(filesDir, "downloads")).apply {
        mkdirs()
    }

    if (customPath.isNullOrBlank()) return defaultDir

    val sanitizedPath = sanitizeLegacyCustomPath(
        customPath = customPath,
        appScopedRoot = externalFilesRoot?.absolutePath.orEmpty()
    ) ?: return defaultDir

    val customDir = File(sanitizedPath)
    return if ((customDir.exists() || customDir.mkdirs()) && customDir.canWrite()) {
        customDir
    } else {
        defaultDir
    }
}

fun resolveDisplayedDownloadLocation(
    defaultManagedPath: String,
    customManagedPath: String?,
    exportTreeUri: String?
): String {
    val exportDisplayPath = runCatching {
        exportTreeUri
            ?.takeIf { it.isNotBlank() }
            ?.let(::resolveExportTreeDisplayPath)
    }.getOrNull()

    return exportDisplayPath
        ?: customManagedPath?.takeIf { it.isNotBlank() }
        ?: defaultManagedPath
}

private fun sanitizeFileNamePart(value: String): String {
    return value
        .replace(INVALID_FILE_NAME_CHARS, "_")
        .replace(MULTI_SPACE, " ")
        .replace(MULTI_UNDERSCORE, "_")
        .trim(' ', '_', '.')
}

private fun normalizePath(path: String): String {
    return path
        .replace('\\', '/')
        .replace(Regex("/+"), "/")
        .trimEnd('/')
}

private fun resolveExportTreeDisplayPath(treeUri: String): String? {
    val encodedTreeId = treeUri.substringAfter("/tree/", missingDelimiterValue = "")
        .substringBefore('?')
        .takeIf { it.isNotBlank() }
        ?: return null

    val documentId = decodeUrlComponentCompat(encodedTreeId, StandardCharsets.UTF_8)
    val volumeId = documentId.substringBefore(':', missingDelimiterValue = "")
    val relativePath = documentId.substringAfter(':', missingDelimiterValue = "")
        .trim('/')

    return when {
        volumeId.equals("primary", ignoreCase = true) -> buildString {
            append("/storage/emulated/0")
            if (relativePath.isNotBlank()) {
                append('/')
                append(relativePath)
            }
        }

        volumeId.isBlank() -> null
        relativePath.isBlank() -> "$volumeId:"
        else -> "$volumeId:/$relativePath"
    }
}
