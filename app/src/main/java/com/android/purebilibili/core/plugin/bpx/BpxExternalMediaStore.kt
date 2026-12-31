package com.android.purebilibili.core.plugin.bpx

import android.content.Context
import com.android.purebilibili.data.repository.videoMetadataAccountScope
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BpxMediaProgressRecord(
    val extensionId: String,
    val mediaId: String,
    val episodeId: String = "",
    val title: String,
    val subtitle: String? = null,
    val coverUrl: String? = null,
    val mediaKind: String? = null,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long,
    val meta: Map<String, String> = emptyMap(),
) {
    val compositeKey: String
        get() = "$extensionId::$mediaId::$episodeId"
}

@Serializable
data class BpxFavoriteMediaItem(
    val extensionId: String,
    val itemId: String,
    val mediaId: String? = null,
    val detailId: String? = null,
    val title: String,
    val subtitle: String? = null,
    val coverUrl: String? = null,
    val mediaKind: String? = null,
    val isLive: Boolean = false,
    val meta: Map<String, String> = emptyMap(),
    val savedAtMs: Long,
) {
    val compositeKey: String
        get() = "$extensionId::$itemId"
}

@Serializable
data class BpxExternalMediaState(
    val progress: List<BpxMediaProgressRecord> = emptyList(),
    val favorites: List<BpxFavoriteMediaItem> = emptyList(),
)

internal object BpxExternalMediaStorePolicy {
    const val MIN_RESUME_POSITION_MS = 5_000L
    const val FINISHED_RATIO_THRESHOLD = 0.95
    const val MAX_PROGRESS_ENTRIES = 200
    const val MAX_FAVORITE_ENTRIES = 200

    fun recordProgress(
        state: BpxExternalMediaState,
        record: BpxMediaProgressRecord,
    ): BpxExternalMediaState {
        val key = record.compositeKey
        val remaining = state.progress.filterNot { it.compositeKey == key }
        val isCompleted = record.durationMs > 0L &&
            record.positionMs.toDouble() / record.durationMs.toDouble() >= FINISHED_RATIO_THRESHOLD
        if (record.positionMs < MIN_RESUME_POSITION_MS || isCompleted) {
            return state.copy(progress = remaining)
        }
        val updated = (listOf(record) + remaining).take(MAX_PROGRESS_ENTRIES)
        return state.copy(progress = updated)
    }

    fun resolveResumePositionMs(
        state: BpxExternalMediaState,
        extensionId: String,
        mediaId: String,
        episodeId: String = "",
    ): Long? {
        val key = "$extensionId::$mediaId::$episodeId"
        val found = state.progress.firstOrNull { it.compositeKey == key } ?: return null
        return found.positionMs.takeIf { it >= MIN_RESUME_POSITION_MS }
    }

    fun toggleFavorite(
        state: BpxExternalMediaState,
        item: BpxFavoriteMediaItem,
    ): Pair<BpxExternalMediaState, Boolean> {
        val key = item.compositeKey
        val exists = state.favorites.any { it.compositeKey == key }
        return if (exists) {
            state.copy(favorites = state.favorites.filterNot { it.compositeKey == key }) to false
        } else {
            val next = (listOf(item) + state.favorites.filterNot { it.compositeKey == key })
                .take(MAX_FAVORITE_ENTRIES)
            state.copy(favorites = next) to true
        }
    }

    fun isFavorite(
        state: BpxExternalMediaState,
        extensionId: String,
        itemId: String,
    ): Boolean = state.favorites.any { it.extensionId == extensionId && it.itemId == itemId }

    fun clearExtension(state: BpxExternalMediaState, extensionId: String): BpxExternalMediaState = state.copy(
        progress = state.progress.filterNot { it.extensionId == extensionId },
        favorites = state.favorites.filterNot { it.extensionId == extensionId },
    )
}

/**
 * 外部媒体插件的独立本地持久化（按当前账号域隔离，绝不混入 B 站主站历史/收藏）。
 */
object BpxExternalMediaStore {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()
    private val _stateFlow = MutableStateFlow(BpxExternalMediaState())
    val stateFlow: StateFlow<BpxExternalMediaState> = _stateFlow.asStateFlow()
    @Volatile
    private var loadedScope: String? = null

    private fun currentScope(): String =
        runCatching { videoMetadataAccountScope() }.getOrDefault("guest")
            .replace(Regex("[^A-Za-z0-9_.-]"), "_")
            .ifBlank { "guest" }

    private fun stateFile(context: Context, scope: String): File {
        val dir = File(context.applicationContext.filesDir, "bpx_external_media")
        dir.mkdirs()
        return File(dir, "$scope.json")
    }

    fun ensureLoaded(context: Context): BpxExternalMediaState {
        val scope = currentScope()
        if (loadedScope == scope) return _stateFlow.value
        synchronized(lock) {
            if (loadedScope == scope) return _stateFlow.value
            val file = stateFile(context, scope)
            val parsed = if (file.isFile) {
                runCatching {
                    json.decodeFromString(BpxExternalMediaState.serializer(), file.readText(Charsets.UTF_8))
                }.getOrDefault(BpxExternalMediaState())
            } else {
                BpxExternalMediaState()
            }
            loadedScope = scope
            _stateFlow.value = parsed
            return parsed
        }
    }

    private fun mutate(context: Context, transform: (BpxExternalMediaState) -> BpxExternalMediaState): BpxExternalMediaState {
        val scope = currentScope()
        synchronized(lock) {
            val base = if (loadedScope == scope) _stateFlow.value else ensureLoaded(context)
            val next = transform(base)
            _stateFlow.value = next
            val file = stateFile(context, scope)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            runCatching {
                tmp.writeText(json.encodeToString(BpxExternalMediaState.serializer(), next), Charsets.UTF_8)
                if (!tmp.renameTo(file)) {
                    file.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
                    tmp.delete()
                }
            }
            return next
        }
    }

    fun saveProgress(
        context: Context,
        extensionId: String,
        mediaId: String,
        episodeId: String = "",
        title: String,
        subtitle: String? = null,
        coverUrl: String? = null,
        mediaKind: String? = null,
        positionMs: Long,
        durationMs: Long,
        meta: Map<String, String> = emptyMap(),
    ) {
        if (extensionId.isBlank() || mediaId.isBlank()) return
        mutate(context) { current ->
            BpxExternalMediaStorePolicy.recordProgress(
                state = current,
                record = BpxMediaProgressRecord(
                    extensionId = extensionId,
                    mediaId = mediaId,
                    episodeId = episodeId,
                    title = title,
                    subtitle = subtitle,
                    coverUrl = coverUrl,
                    mediaKind = mediaKind,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    updatedAtMs = System.currentTimeMillis(),
                    meta = meta,
                ),
            )
        }
    }

    fun getResumePositionMs(
        context: Context,
        extensionId: String,
        mediaId: String,
        episodeId: String = "",
    ): Long? {
        if (extensionId.isBlank() || mediaId.isBlank()) return null
        val state = ensureLoaded(context)
        return BpxExternalMediaStorePolicy.resolveResumePositionMs(state, extensionId, mediaId, episodeId)
    }

    fun toggleFavorite(
        context: Context,
        item: BpxFavoriteMediaItem,
    ): Boolean {
        var added = false
        mutate(context) { current ->
            val (next, isNowFavorite) = BpxExternalMediaStorePolicy.toggleFavorite(current, item)
            added = isNowFavorite
            next
        }
        return added
    }

    fun isFavorite(context: Context, extensionId: String, itemId: String): Boolean {
        if (extensionId.isBlank() || itemId.isBlank()) return false
        return BpxExternalMediaStorePolicy.isFavorite(ensureLoaded(context), extensionId, itemId)
    }

    fun clearExtension(context: Context, extensionId: String) {
        if (extensionId.isBlank()) return
        mutate(context) { current -> BpxExternalMediaStorePolicy.clearExtension(current, extensionId) }
    }
}
