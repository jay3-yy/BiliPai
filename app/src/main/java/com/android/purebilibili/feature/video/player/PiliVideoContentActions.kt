package com.android.purebilibili.feature.video.player

import com.android.purebilibili.feature.download.downloadAudioBackupUrls
import com.android.purebilibili.feature.download.downloadVideoBackupUrls
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.Player
import com.android.purebilibili.core.network.NetworkModule
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.video.ui.components.PlayerNativeMenuTheme
import com.android.purebilibili.data.model.response.Page
import com.android.purebilibili.data.model.response.PublicVideoNoteItem
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.repository.ActionRepository
import com.android.purebilibili.data.repository.VideoNoteRepository
import com.android.purebilibili.data.repository.VideoNoteSavePayload
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.data.repository.vipVideoQualityIds
import com.android.purebilibili.feature.download.DownloadManager
import com.android.purebilibili.feature.download.DownloadQualityDialog
import com.android.purebilibili.feature.download.DownloadStreamUnavailableException
import com.android.purebilibili.feature.download.observeDownloadStreamResolution
import com.android.purebilibili.feature.download.DownloadTask
import com.android.purebilibili.feature.video.note.VideoNoteBlock
import com.android.purebilibili.feature.video.note.VideoNoteContentCodec
import com.android.purebilibili.feature.video.note.VideoNoteEditorDocument
import com.android.purebilibili.feature.video.note.VideoNoteLoadStatus
import com.android.purebilibili.feature.video.note.VideoNotePublicPreview
import com.android.purebilibili.feature.video.note.VideoNoteUiState
import com.android.purebilibili.feature.video.note.buildVideoNoteShareText
import com.android.purebilibili.feature.video.note.resolveVideoNoteEditableDocument
import com.android.purebilibili.feature.video.ui.section.VideoNoteDeleteConfirmDialog
import com.android.purebilibili.feature.video.ui.section.VideoNoteEditorSheet
import com.android.purebilibili.feature.video.ui.section.VideoNoteListSheet
import com.android.purebilibili.feature.video.usecase.VideoPlaybackUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppStatusPillBus

data class PiliVideoContentActions(
    val onWatchLater: () -> Unit,
    val onShowNotes: () -> Unit,
    val onDownloadVideo: () -> Unit,
    val onSaveCollectionCover: (String) -> Unit
)

/** Self-hosted actions; never borrow the detail view model's current-video identity. */
@Composable
fun rememberPiliVideoContentActions(
    bvid: String,
    aid: Long,
    cid: Long,
    title: String,
    coverUrl: String,
    pages: List<Page> = emptyList(),
    currentPlayer: Player?,
    isLoggedIn: Boolean
): PiliVideoContentActions = key(bvid, aid, cid, isLoggedIn) {
    rememberPiliVideoContentActionsForIdentity(bvid, aid, cid, title, coverUrl, pages, currentPlayer, isLoggedIn)
}

@Composable
private fun rememberPiliVideoContentActionsForIdentity(
    bvid: String,
    aid: Long,
    cid: Long,
    title: String,
    coverUrl: String,
    pages: List<Page>,
    currentPlayer: Player?,
    isLoggedIn: Boolean
): PiliVideoContentActions {
    val context = LocalContext.current
    // Leaving this keyed composition cancels pending requests before another video can receive their UI.
    val scope = rememberCoroutineScope()
    val player by rememberUpdatedState(currentPlayer)
    val activePages by rememberUpdatedState(pages)
    val activeTitle by rememberUpdatedState(title)
    var metadata by remember { mutableStateOf<ViewInfo?>(null) }
    var noteState by remember { mutableStateOf(VideoNoteUiState()) }
    var showNotes by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var publicPage by remember { mutableStateOf(1) }
    var watchLaterBusy by remember { mutableStateOf(false) }
    var downloadBusy by remember { mutableStateOf(false) }
    var qualityOptions by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    var vipQualityIds by remember { mutableStateOf(emptySet<Int>()) }
    var showDownload by remember { mutableStateOf(false) }
    var coverToSave by remember { mutableStateOf<String?>(null) }
    var savingCover by remember { mutableStateOf(false) }
    val playbackUseCase = remember { VideoPlaybackUseCase() }

    fun feedback(message: String) = AppStatusPillBus.showOrToast(context, message, longDuration = true)
    fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: android.content.ActivityNotFoundException) {
            feedback(context.getString(R.string.w10b_no_app_open_link))
        }
    }
    suspend fun targetInfo(): ViewInfo {
        metadata?.let { return it }
        val info = VideoRepository.getVideoInfoOnly(bvid, aid, cid).getOrThrow()
        require(info.bvid == bvid && (aid <= 0L || info.aid == aid)) { context.getString(R.string.w10b_video_target_mismatch) }
        require(cid > 0L && (info.cid == cid || info.pages.any { it.cid == cid })) { context.getString(R.string.w10b_part_not_found) }
        metadata = info
        return info
    }
    fun share(document: VideoNoteEditorDocument) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, document.title.ifBlank { activeTitle })
            putExtra(Intent.EXTRA_TEXT, buildVideoNoteShareText(activeTitle, bvid, document))
        }
        try {
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.w10b_share_video_note)))
        } catch (_: android.content.ActivityNotFoundException) {
            feedback(context.getString(R.string.w10b_no_app_share_note))
        }
    }
    fun loadNotes() {
        if (noteState.status == VideoNoteLoadStatus.LOADING) return
        noteState = noteState.copy(status = VideoNoteLoadStatus.LOADING, errorMessage = null)
        scope.launch {
            try {
                val info = targetInfo()
                val snapshot = VideoNoteRepository.getVideoNoteSnapshot(info.aid).getOrThrow()
                val document = snapshot.privateNote?.let {
                    VideoNoteContentCodec.decode(it.title.ifBlank { info.title }, it.content)
                }
                publicPage = 1
                noteState = noteState.copy(
                    status = VideoNoteLoadStatus.READY,
                    forbidNoteEntrance = snapshot.forbidNoteEntrance,
                    privateNoteId = snapshot.privateNoteId,
                    privateNoteTitle = snapshot.privateNote?.title.orEmpty(),
                    privateNoteSummary = snapshot.privateNote?.summary.orEmpty(),
                    privateNoteDocument = document,
                    publicNoteCount = snapshot.publicNoteTotal,
                    publicNotes = snapshot.publicNotes.map { it.toPiliPreview() },
                    publicNotesEnd = snapshot.publicNotes.size >= snapshot.publicNoteTotal,
                    errorMessage = null
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                noteState = noteState.copy(status = VideoNoteLoadStatus.ERROR, errorMessage = error.message ?: context.getString(R.string.w10b_note_load_failed))
            }
        }
    }
    val openEditor: () -> Unit = {
        when {
            !isLoggedIn -> feedback(context.getString(R.string.w10b_login_before_edit_note))
            noteState.forbidNoteEntrance -> feedback(context.getString(R.string.w10b_note_forbid_entrance))
            noteState.status != VideoNoteLoadStatus.READY -> feedback(context.getString(R.string.w10b_note_wait_load))
            else -> {
                showNotes = false
                noteState = noteState.copy(editorVisible = true, editorDocument = resolveVideoNoteEditableDocument(noteState, activeTitle))
            }
        }
    }
    PlayerNativeMenuTheme {
    coverToSave?.let { targetUrl ->
        AppAlertDialog(
            onDismissRequest = { if (!savingCover) coverToSave = null },
            title = { AppText(stringResource(R.string.w10b_save_cover)) },
            text = { AppText(stringResource(R.string.w10b_save_cover_confirm)) },
            confirmButton = {
                AppTextButton(enabled = !savingCover, onClick = {
                    savingCover = true
                    scope.launch {
                        try {
                            val saved = DownloadManager.saveImageToGallery(context, targetUrl, activeTitle)
                            feedback(context.getString(if (saved) R.string.w10b_cover_saved else R.string.w10b_cover_save_failed_hint))
                            coverToSave = null
                        } catch (error: Exception) {
                            if (error is CancellationException) throw error
                            feedback(error.message ?: context.getString(R.string.w10b_cover_save_failed))
                        } finally {
                            savingCover = false
                        }
                    }
                }) { AppText(stringResource(if (savingCover) R.string.w10b_saving_short else R.string.w10b_save)) }
            },
            dismissButton = {
                AppTextButton(enabled = !savingCover, onClick = { coverToSave = null }) { AppText(stringResource(R.string.w10b_cancel)) }
            }
        )
    }
    VideoNoteListSheet(
        visible = showNotes,
        noteState = noteState,
        isLoggedIn = isLoggedIn,
        onDismiss = { showNotes = false },
        onCreateOrEditClick = openEditor,
        onOfficialEditorClick = {
            if (!isLoggedIn) feedback(context.getString(R.string.w10b_please_login))
            else if (noteState.forbidNoteEntrance) feedback(context.getString(R.string.w10b_note_forbid_entrance))
            else metadata?.let { openUrl("https://www.bilibili.com/h5/note-app?oid=${it.aid}&pagefrom=ugcvideo") }
                ?: feedback(context.getString(R.string.w10b_wait_video_load))
        },
        onRetryClick = { loadNotes() },
        onDeleteClick = { if (isLoggedIn) confirmDelete = true else feedback(context.getString(R.string.w10b_please_login)) },
        onShareClick = { share(it) },
        onPublicNoteClick = { cvid, url -> openUrl(url.ifBlank { "https://www.bilibili.com/read/cv$cvid" }) },
        onAuthorClick = { mid -> openUrl("https://space.bilibili.com/$mid") },
        onLoadMore = {
            if (!noteState.publicNotesLoadingMore && !noteState.publicNotesEnd) {
                noteState = noteState.copy(publicNotesLoadingMore = true)
                scope.launch {
                    try {
                        val nextPage = publicPage + 1
                        val result = VideoNoteRepository.getPublicVideoNotePage(targetInfo().aid, nextPage).getOrThrow()
                        val combined = (noteState.publicNotes + result.notes.map { it.toPiliPreview() }).distinctBy { it.cvid }
                        publicPage = nextPage
                        noteState = noteState.copy(publicNotes = combined, publicNoteCount = result.total,
                            publicNotesEnd = result.notes.isEmpty() || combined.size >= result.total,
                            publicNotesLoadingMore = false, errorMessage = null)
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        noteState = noteState.copy(publicNotesLoadingMore = false, errorMessage = error.message ?: context.getString(R.string.w10b_public_notes_load_failed))
                    }
                }
            }
        }
    )
    VideoNoteEditorSheet(
        noteState = noteState,
        onDismiss = { if (!noteState.saving) noteState = noteState.copy(editorVisible = false) },
        onDocumentChange = { noteState = noteState.copy(editorDocument = it) },
        onTimestampClick = { seconds -> player?.seekTo(seconds.coerceAtLeast(0L) * 1000L) },
        onShare = { share(it) },
        currentTimestampProvider = {
            player?.let { buildPiliVideoNoteTimestamp(cid, activePages.ifEmpty { metadata?.pages.orEmpty() }, it.currentPosition) }
        },
        onSave = { source ->
            if (!isLoggedIn) feedback(context.getString(R.string.w10b_please_login))
            else if (noteState.forbidNoteEntrance) feedback(context.getString(R.string.w10b_note_forbid_entrance))
            else if (!noteState.saving) {
                val document = source.copy(title = source.title.ifBlank { activeTitle })
                val encoded = VideoNoteContentCodec.encode(document)
                if (encoded.contentLength <= 0) {
                    noteState = noteState.copy(errorMessage = context.getString(R.string.w10b_note_empty_warning))
                } else {
                    noteState = noteState.copy(saving = true, errorMessage = null)
                    scope.launch {
                        try {
                            val id = VideoNoteRepository.savePrivateNote(VideoNoteSavePayload(
                                aid = targetInfo().aid, noteId = noteState.privateNoteId, title = document.title,
                                summary = encoded.summary, content = encoded.content, tags = encoded.tags,
                                contentLength = encoded.contentLength
                            )).getOrThrow()
                            noteState = noteState.copy(privateNoteId = id, privateNoteTitle = document.title,
                                privateNoteSummary = encoded.summary, privateNoteDocument = document,
                                editorDocument = document, saving = false, editorVisible = false, feedbackMessage = context.getString(R.string.w10b_note_saved))
                            showNotes = true
                        } catch (error: Exception) {
                            if (error is CancellationException) throw error
                            noteState = noteState.copy(saving = false, errorMessage = error.message ?: context.getString(R.string.w10b_note_save_failed))
                        }
                    }
                }
            }
        }
    )
    VideoNoteDeleteConfirmDialog(
        visible = confirmDelete,
        deleting = noteState.deleting,
        onDismiss = { if (!noteState.deleting) confirmDelete = false },
        onConfirm = {
            val id = noteState.privateNoteId
            if (!isLoggedIn) feedback(context.getString(R.string.w10b_please_login))
            else if (id != null && !noteState.deleting) {
                noteState = noteState.copy(deleting = true, errorMessage = null)
                scope.launch {
                    try {
                        VideoNoteRepository.deletePrivateNote(targetInfo().aid, id).getOrThrow()
                        noteState = noteState.copy(privateNoteId = null, privateNoteDocument = null,
                            privateNoteTitle = "", privateNoteSummary = "", editorDocument = VideoNoteEditorDocument(),
                            deleting = false, feedbackMessage = context.getString(R.string.w10b_note_deleted))
                        confirmDelete = false
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        noteState = noteState.copy(deleting = false, errorMessage = error.message ?: context.getString(R.string.w10b_note_delete_failed))
                        confirmDelete = false
                    }
                }
            }
        }
    )
    if (showDownload) {
        DownloadQualityDialog(
            title = metadata?.title ?: title,
            qualityOptions = qualityOptions,
            vipQualityIds = vipQualityIds,
            currentQuality = qualityOptions.firstOrNull()?.first ?: 80,
            onDismiss = { showDownload = false },
            onQualitySelected = { quality, options ->
                showDownload = false
                if (!downloadBusy) {
                    downloadBusy = true
                    scope.launch {
                        try {
                            val task = observeDownloadStreamResolution {
                                val info = targetInfo()
                                val data = VideoRepository.getPlayUrlData(bvid, cid, quality, retainOriginalUrls = true)
                                    ?: throw DownloadStreamUnavailableException(context.getString(R.string.w10b_download_url_missing))
                                val audioPreference = com.android.purebilibili.feature.video.playback.audio.resolveRequestedAudioQuality(
                                    defaultAudioQuality = com.android.purebilibili.core.store.player.PlayerSettingsStore
                                        .getCachedDefaultAudioQuality(context),
                                    rememberedAudioQuality = com.android.purebilibili.core.store.player.PlayerSettingsStore
                                        .getCachedLastSelectedAudioQuality(context),
                                )
                                val selection = playbackUseCase.resolveDownloadPlaybackSelection(
                                    playUrlData = data,
                                    targetQuality = quality,
                                    audioQualityPreference = audioPreference,
                                ) ?: throw DownloadStreamUnavailableException(context.getString(R.string.w10b_download_incomplete_stream))
                                val audioUrl = checkNotNull(selection.audioUrl)
                                val page = info.pages.firstOrNull { it.cid == cid }
                                DownloadTask(
                                    aid = info.aid, bvid = bvid, cid = cid,
                                    title = info.title, episodeLabel = page?.part?.takeIf { info.pages.size > 1 },
                                    cover = info.pic.ifBlank { coverUrl }, ownerName = info.owner.name, ownerFace = info.owner.face,
                                    duration = (page?.duration ?: (data.timelength / 1000L)).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
                                    quality = quality, qualityDesc = qualityOptions.firstOrNull { it.first == quality }?.second ?: "${quality}P",
                                    videoUrl = selection.videoUrl, audioUrl = audioUrl,
                                    videoBackupUrls = selection.cachedDashVideos.downloadVideoBackupUrls(selection.videoUrl),
                                    audioBackupUrls = selection.cachedDashAudios.downloadAudioBackupUrls(audioUrl),
                                    isVerticalVideo = info.dimension?.isVertical == true, options = options
                                )
                            }
                            feedback(if (DownloadManager.addTask(task)) context.getString(R.string.w10b_download_enqueued_fmt, task.title) else context.getString(R.string.w10b_download_exists))
                        } catch (error: Exception) {
                            if (error is CancellationException) throw error
                            feedback(error.message ?: context.getString(R.string.w10b_video_download_failed))
                        } finally {
                            downloadBusy = false
                        }
                    }
                }
            }
        )
    }
    }
    return PiliVideoContentActions(
        onSaveCollectionCover = { url ->
            if (url.isBlank()) feedback(context.getString(R.string.w10b_episode_no_cover))
            else if (!savingCover) coverToSave = url
        },
        onWatchLater = {
            if (!isLoggedIn) feedback(context.getString(R.string.w10b_please_login))
            else if (!watchLaterBusy) {
                watchLaterBusy = true
                scope.launch {
                    try {
                        val targetAid = targetInfo().aid
                        val response = withContext(Dispatchers.IO) { NetworkModule.api.getWatchLaterList() }
                        require(response.code == 0) { response.message.ifBlank { context.getString(R.string.w10b_watch_later_read_err) } }
                        val existing = response.data?.list.orEmpty().any { it.aid == targetAid }
                        val added = ActionRepository.toggleWatchLater(targetAid, !existing).getOrThrow()
                        feedback(context.getString(if (added) R.string.w10b_watch_later_added_alt else R.string.w10b_watch_later_removed))
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        feedback(error.message ?: context.getString(R.string.w10b_watch_later_failed))
                    } finally {
                        watchLaterBusy = false
                    }
                }
            }
        },
        onShowNotes = { showNotes = true; loadNotes() },
        onDownloadVideo = {
            if (!isLoggedIn) feedback(context.getString(R.string.w10b_login_to_download))
            else if (!downloadBusy) {
                downloadBusy = true
                scope.launch {
                    try {
                        targetInfo()
                        // 用下载专用查询：允许服务端降级（请求 8K 只有 4K 时就按 4K 列画质），
                        // 否则绝大多数视频都会因为「没有 8K」被判成无法获取下载画质。
                        val data = VideoRepository.getPlayUrlDataForDownload(bvid, cid, 127)
                            ?: error(context.getString(R.string.w10b_download_quality_err))
                        val ids = (data.acceptQuality + data.dash?.video.orEmpty().map { it.id }).distinct().sortedDescending()
                        qualityOptions = ids.map { id ->
                            id to (data.acceptDescription.getOrNull(data.acceptQuality.indexOf(id)) ?: "${id}P")
                        }
                        require(qualityOptions.isNotEmpty()) { context.getString(R.string.w10b_no_downloadable_quality) }
                        vipQualityIds = data.vipVideoQualityIds()
                        showDownload = true
                    } catch (error: Exception) {
                        if (error is CancellationException) throw error
                        feedback(error.message ?: context.getString(R.string.w10b_download_info_load_failed))
                    } finally {
                        downloadBusy = false
                    }
                }
            }
        }
    )
}

internal fun buildPiliVideoNoteTimestamp(cid: Long, pages: List<Page>, positionMs: Long): VideoNoteBlock.Timestamp? {
    if (cid <= 0L) return null
    val index = pages.indexOfFirst { it.cid == cid }
    if (pages.isNotEmpty() && index < 0) return null
    return VideoNoteBlock.Timestamp(
        seconds = positionMs.coerceAtLeast(0L) / 1000L,
        cid = cid,
        index = index.coerceAtLeast(0),
        cidCount = pages.size.coerceAtLeast(1)
    )
}

private fun PublicVideoNoteItem.toPiliPreview() = VideoNotePublicPreview(
    cvid = cvid, title = title, summary = summary, authorName = author?.name.orEmpty(),
    authorMid = author?.mid ?: 0L, authorFace = author?.face.orEmpty(), authorLevel = author?.level ?: 0,
    authorSenior = (author?.isSeniorMember ?: 0) == 1, pubtime = pubtime, webUrl = webUrl, likes = likes
)
