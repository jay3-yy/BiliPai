package com.android.purebilibili.feature.audio.lyrics

import java.io.File
import java.util.Collections
import java.util.LinkedHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val MEMORY_LYRICS_CACHE_MAX_ENTRIES = 16
private val PORTABLE_LYRIC_CACHE_NAME_REGEX = Regex("[^A-Za-z0-9._-]")
private val LEGACY_LYRIC_CACHE_NAME_REGEX = Regex("[^A-Za-z0-9._:-]")

internal class FileLyricsCache(
    private val directory: File,
    private val json: Json = Json { ignoreUnknownKeys = true }
) : LyricsCache {
    private val memoryCache = Collections.synchronizedMap(
        object : LinkedHashMap<String, LyricDocument>(MEMORY_LYRICS_CACHE_MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LyricDocument>?): Boolean {
                return size > MEMORY_LYRICS_CACHE_MAX_ENTRIES
            }
        }
    )

    override suspend fun read(key: String): LyricDocument? {
        memoryCache[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = lyricCacheFileNamesForKey(key)
                .asSequence()
                .map { File(directory, it) }
                .firstOrNull { it.isFile }
                ?: return@withContext null
            runCatching { json.decodeFromString<LyricDocument>(file.readText()) }
                .getOrNull()
                ?.also { memoryCache[key] = it }
        }
    }

    override suspend fun write(key: String, document: LyricDocument) {
        memoryCache[key] = document
        withContext(Dispatchers.IO) {
            if (!directory.exists()) directory.mkdirs()
            val destination = File(directory, lyricCacheFileNamesForKey(key).first())
            val temporary = File(directory, "${destination.name}.tmp")
            temporary.writeText(json.encodeToString(document))
            if (!temporary.renameTo(destination)) {
                destination.writeText(temporary.readText())
                temporary.delete()
            }
        }
    }
}

/**
 * The first name is portable. The second preserves access to caches created before
 * colon was excluded for Windows compatibility.
 */
internal fun lyricCacheFileNamesForKey(key: String): List<String> {
    val portableName = key.replace(PORTABLE_LYRIC_CACHE_NAME_REGEX, "_") + ".json"
    val legacyName = key.replace(LEGACY_LYRIC_CACHE_NAME_REGEX, "_") + ".json"
    return listOf(portableName, legacyName).distinct()
}
