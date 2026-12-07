package com.android.purebilibili.feature.download

import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.subtitle.SubtitleCue
import com.android.purebilibili.core.subtitle.SubtitleTrackMeta
import com.android.purebilibili.core.subtitle.SubtitleWordSpan
import com.android.purebilibili.core.subtitle.mapPlayerInfoSubtitleTracks
import com.android.purebilibili.data.repository.SubtitleContentRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

@Serializable
internal data class LocalSubtitleWordRecord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

@Serializable
internal data class LocalSubtitleCueRecord(
    val startMs: Long,
    val endMs: Long,
    val content: String,
    val words: List<LocalSubtitleWordRecord> = emptyList(),
)

@Serializable
internal data class LocalSubtitleTrackEntry(
    val trackKey: String,
    val id: Long = 0L,
    val idStr: String = "",
    val lan: String,
    val lanDoc: String,
    val subtitleUrl: String,
    val aiStatus: Int = 0,
    val aiType: Int = 0,
    val type: Int = 0,
    val filePath: String,
) {
    fun toTrackMeta(): SubtitleTrackMeta = SubtitleTrackMeta(
        id = id,
        idStr = idStr,
        lan = lan,
        lanDoc = lanDoc,
        subtitleUrl = subtitleUrl,
        aiStatus = aiStatus,
        aiType = aiType,
        type = type,
    )
}

@Serializable
internal data class LocalSubtitleManifest(
    val bvid: String,
    val cid: Long,
    val tracks: List<LocalSubtitleTrackEntry>,
    val savedAt: Long,
)

internal data class LocalSubtitleSource(
    val tracks: List<SubtitleTrackMeta> = emptyList(),
    val cuesByTrackKey: Map<String, List<SubtitleCue>> = emptyMap(),
) {
    val isAvailable: Boolean get() = tracks.isNotEmpty() && cuesByTrackKey.isNotEmpty()
}

internal data class DownloadSubtitleAssetResult(
    val trackPaths: List<String>,
    val state: DownloadAssetState,
) {
    val manifestPath: String? get() = state.filePath

    fun applyTo(task: DownloadTask): DownloadTask = task
        .copy(
            localSubtitlePaths = trackPaths,
            localSubtitleManifestPath = manifestPath,
        )
        .withAssetState(state)
}

internal object DownloadSubtitleAssetService {
    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
    }

    // The download worker and manual refresh both call this on Dispatchers.IO.
    suspend fun download(
        task: DownloadTask,
        taskDir: File,
        forceDownload: Boolean = false,
    ): DownloadSubtitleAssetResult {
        if ((!forceDownload && !task.options.includeSubtitle) ||
            task.isAudioOnly ||
            task.bvid.isBlank() ||
            task.cid <= 0L
        ) {
            return emptyResult(DownloadAssetStatus.SKIPPED)
        }

        TokenManager.awaitRestore()
        val account = TokenManager.accountIdentity.value
        val playerInfo = SubtitleContentRepository.playerInfo(task.bvid, task.cid, refresh = forceDownload)
            .getOrThrow()
        val tracks = mapPlayerInfoSubtitleTracks(playerInfo.subtitle?.subtitles.orEmpty())
        if (tracks.isEmpty()) return emptyResult(DownloadAssetStatus.SKIPPED)

        val subtitleRoot = File(taskDir, "subtitle").apply { mkdirs() }
        val versionDir = Files.createTempDirectory(subtitleRoot.toPath(), "${task.id}_").toFile()
        var complete = false
        try {
            val entries = mutableListOf<LocalSubtitleTrackEntry>()
            var lastError: Throwable? = null
            for ((index, track) in tracks.withIndex()) {
                val cues = SubtitleContentRepository.cues(
                    subtitleUrl = track.subtitleUrl,
                    bvid = task.bvid,
                    cid = task.cid,
                    subtitleId = track.id,
                    subtitleIdStr = track.idStr,
                    subtitleLan = track.lan,
                    refresh = forceDownload,
                ).getOrElse { error ->
                    if (error is CancellationException || forceDownload) throw error
                    lastError = error
                    emptyList()
                }
                if (cues.isEmpty()) continue
                val trackFile = File(versionDir, "track_${index + 1}.json")
                val records = cues.map { cue ->
                    LocalSubtitleCueRecord(
                        startMs = cue.startMs,
                        endMs = cue.endMs,
                        content = cue.content,
                        words = cue.words.map { word ->
                            LocalSubtitleWordRecord(word.text, word.startMs, word.endMs)
                        },
                    )
                }
                trackFile.writeText(json.encodeToString(records))
                entries += LocalSubtitleTrackEntry(
                    trackKey = track.trackKey,
                    id = track.id,
                    idStr = track.idStr,
                    lan = track.lan,
                    lanDoc = track.lanDoc,
                    subtitleUrl = track.subtitleUrl,
                    aiStatus = track.aiStatus,
                    aiType = track.aiType,
                    type = track.type,
                    filePath = trackFile.absolutePath,
                )
            }
            if (entries.isEmpty()) {
                return emptyResult(DownloadAssetStatus.FAILED, lastError?.message ?: localizedString(R.string.w13_dl_no_sub_content, "未获取到字幕正文"))
            }

            val trackPaths = entries.map { it.filePath }
            val totalBytes = trackPaths.sumOf { File(it).length() }
            val manifestFile = File(versionDir, "manifest.json")
            manifestFile.writeText(
                json.encodeToString(
                    LocalSubtitleManifest(task.bvid, task.cid, entries, System.currentTimeMillis())
                )
            )
            currentCoroutineContext().ensureActive()
            check(TokenManager.accountIdentity.value == account) { localizedString(R.string.w13_dl_account_switched_sub, localizedString(R.string.w13_dl_account_switched_sub, "账号已切换，请重新获取字幕")) }
            complete = true
            return DownloadSubtitleAssetResult(
                trackPaths = trackPaths,
                state = DownloadAssetState(
                    kind = DownloadAssetKind.SUBTITLE,
                    status = DownloadAssetStatus.COMPLETED,
                    totalBytes = totalBytes,
                    downloadedBytes = totalBytes,
                    filePath = manifestFile.absolutePath,
                    segmentCount = entries.size,
                ),
            )
        } finally {
            if (!complete) versionDir.deleteRecursively()
        }
    }

    private fun emptyResult(status: DownloadAssetStatus, errorMessage: String? = null) =
        DownloadSubtitleAssetResult(
            trackPaths = emptyList(),
            state = DownloadAssetState(
                kind = DownloadAssetKind.SUBTITLE,
                status = status,
                errorMessage = errorMessage,
            ),
        )

    fun deleteLocalFiles(trackPaths: List<String>, manifestPath: String?) {
        trackPaths.forEach { File(it).delete() }
        if (manifestPath == null) return
        val manifest = File(manifestPath)
        manifest.delete()
        val directory = manifest.parentFile ?: return
        directory.delete()
        directory.parentFile?.takeIf { it.name == "subtitle" }?.delete()
    }

    /** Reads cached subtitle tracks and cues from disk without network access. */
    fun readLocalSource(task: DownloadTask): LocalSubtitleSource {
        val manifestFile = task.localSubtitleManifestPath
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
            ?.takeIf(File::isFile)
            ?: return LocalSubtitleSource()
        val manifest = runCatching {
            json.decodeFromString<LocalSubtitleManifest>(manifestFile.readText())
        }.getOrNull() ?: return LocalSubtitleSource()
        if (manifest.bvid != task.bvid || manifest.cid != task.cid || manifest.tracks.isEmpty()) {
            return LocalSubtitleSource()
        }

        val tracks = mutableListOf<SubtitleTrackMeta>()
        val cuesByTrackKey = linkedMapOf<String, List<SubtitleCue>>()
        manifest.tracks.forEach { entry ->
            val file = File(entry.filePath)
            if (!file.isFile || file.length() <= 0L) return@forEach
            val records = runCatching {
                json.decodeFromString<List<LocalSubtitleCueRecord>>(file.readText())
            }.getOrNull().orEmpty()
            if (records.isEmpty()) return@forEach
            val meta = entry.toTrackMeta()
            tracks += meta
            cuesByTrackKey[meta.trackKey] = records.map { record ->
                SubtitleCue(
                    startMs = record.startMs,
                    endMs = record.endMs,
                    content = record.content,
                    words = record.words.map { word ->
                        SubtitleWordSpan(
                            text = word.text,
                            startMs = word.startMs,
                            endMs = word.endMs,
                        )
                    },
                )
            }
        }
        return LocalSubtitleSource(
            tracks = tracks,
            cuesByTrackKey = cuesByTrackKey,
        )
    }
}
