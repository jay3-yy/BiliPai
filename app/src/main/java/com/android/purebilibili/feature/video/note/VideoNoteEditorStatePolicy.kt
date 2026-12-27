package com.android.purebilibili.feature.video.note

import java.io.InterruptedIOException
import java.net.SocketTimeoutException

fun hasVideoNoteBodyContent(document: VideoNoteEditorDocument): Boolean {
    return document.blocks.any { block ->
        when (block) {
            is VideoNoteBlock.Text -> block.text.isNotBlank()
            is VideoNoteBlock.Quote -> block.text.isNotBlank()
            is VideoNoteBlock.Timestamp -> true
        }
    }
}

fun hasUnsavedVideoNoteDraft(noteState: VideoNoteUiState): Boolean {
    val editorDocument = noteState.editorDocument
    if (noteState.hasLocalDraftEdit) {
        return editorDocument != noteState.privateNoteDocument
    }
    return hasVideoNoteBodyContent(editorDocument) &&
        editorDocument != noteState.privateNoteDocument
}

fun resolveVideoNotePrimaryActionLabel(noteState: VideoNoteUiState): String {
    return when {
        hasUnsavedVideoNoteDraft(noteState) -> com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_continue_editing) ?: "继续编辑"
        noteState.privateNoteDocument != null -> com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_edit) ?: "编辑"
        else -> com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_new_item) ?: "新建"
    }
}

fun resolveVideoNoteEditableDocument(
    noteState: VideoNoteUiState,
    defaultTitle: String
): VideoNoteEditorDocument {
    return when {
        hasUnsavedVideoNoteDraft(noteState) -> noteState.editorDocument.copy(
            title = noteState.editorDocument.title.ifBlank { defaultTitle }
        )
        noteState.privateNoteDocument != null -> noteState.privateNoteDocument
        else -> VideoNoteEditorDocument(
            title = defaultTitle,
            blocks = listOf(VideoNoteBlock.Text(""))
        )
    }
}

/**
 * 解析草稿追加时的最新起点文档：
 * - 优先使用未保存的本地编辑文档（含仅改标题、主动清空正文等场景）；
 * - 否则退回到已保存的远端私有笔记；
 * - 两者皆无时返回 null。
 */
fun resolveVideoNoteDraftBaseDocument(
    noteState: VideoNoteUiState,
): VideoNoteEditorDocument? {
    return when {
        hasUnsavedVideoNoteDraft(noteState) -> noteState.editorDocument
        noteState.privateNoteDocument != null -> noteState.privateNoteDocument
        else -> null
    }
}

sealed interface VideoNoteAppendOutcome {
    data class Appended(
        val updatedState: VideoNoteUiState,
        val mergedDocument: VideoNoteEditorDocument,
        val hadExistingContent: Boolean,
    ) : VideoNoteAppendOutcome

    data object AlreadyApplied : VideoNoteAppendOutcome
}

/**
 * 纯函数式草稿追加：保留未保存编辑与已有标题，保证同一次 appendToken 幂等，并生成可撤销快照。
 * 不触发任何远端保存或删除。
 */
fun appendBlocksToVideoNoteDraft(
    noteState: VideoNoteUiState,
    defaultTitle: String,
    appendedBlocks: List<VideoNoteBlock>,
    appendToken: Long,
    bannerText: String? = null,
    markFromAiSummary: Boolean = false,
    feedbackMessage: String? = null,
): VideoNoteAppendOutcome {
    if (appendToken in noteState.appliedAppendTokens) {
        return VideoNoteAppendOutcome.AlreadyApplied
    }

    val baseDocument = resolveVideoNoteDraftBaseDocument(noteState)
    val previousDocument = baseDocument ?: noteState.editorDocument
    val hasBaseBody = baseDocument != null && hasVideoNoteBodyContent(baseDocument)
    val resolvedTitle = baseDocument?.title?.takeIf { it.isNotBlank() }
        ?: defaultTitle.ifBlank {
            com.android.purebilibili.core.network.NetworkModule.appContext?.getString(
                com.android.purebilibili.R.string.w10b_video_note_title
            ) ?: "视频笔记"
        }

    val actualAppendedBlocks = buildList {
        if (hasBaseBody && !bannerText.isNullOrEmpty()) {
            add(VideoNoteBlock.Text(bannerText, bold = true, highlight = true))
        }
        addAll(appendedBlocks)
    }
    val mergedBlocks = if (hasBaseBody) {
        baseDocument.blocks + actualAppendedBlocks
    } else {
        actualAppendedBlocks
    }
    val mergedDocument = VideoNoteEditorDocument(
        title = resolvedTitle,
        blocks = mergedBlocks,
    )
    val undoState = VideoNoteAppendUndoState(
        appendToken = appendToken,
        previousDocument = previousDocument,
        previousHasLocalDraftEdit = noteState.hasLocalDraftEdit || hasUnsavedVideoNoteDraft(noteState),
        previousEditorFromAiSummary = noteState.editorFromAiSummary,
        appendedBlocks = actualAppendedBlocks,
        expectedMergedDocument = mergedDocument,
    )
    val updatedState = noteState.copy(
        editorVisible = true,
        editorDocument = mergedDocument,
        hasLocalDraftEdit = mergedDocument != noteState.privateNoteDocument,
        editorFromAiSummary = markFromAiSummary || noteState.editorFromAiSummary,
        pendingAppendUndo = undoState,
        appliedAppendTokens = noteState.appliedAppendTokens + appendToken,
        feedbackMessage = feedbackMessage,
        errorMessage = null,
    )
    return VideoNoteAppendOutcome.Appended(
        updatedState = updatedState,
        mergedDocument = mergedDocument,
        hadExistingContent = hasBaseBody || baseDocument != null,
    )
}

sealed interface VideoNoteUndoOutcome {
    data class Restored(val updatedState: VideoNoteUiState) : VideoNoteUndoOutcome
    data object NothingToUndo : VideoNoteUndoOutcome
    data object NotRecognizable : VideoNoteUndoOutcome
}

/**
 * 撤销最近一次草稿追加：只影响仍可辨认的本次追加块，保留原笔记与之前的未保存编辑，不发起任何远端请求。
 */
fun undoLastVideoNoteAppend(
    noteState: VideoNoteUiState,
    restoredFeedback: String? = "已撤销本次草稿追加，保留原有内容（未向 B 站提交）。",
): VideoNoteUndoOutcome {
    val undo = noteState.pendingAppendUndo ?: return VideoNoteUndoOutcome.NothingToUndo
    val current = noteState.editorDocument

    if (current == undo.expectedMergedDocument) {
        val restored = noteState.copy(
            editorDocument = undo.previousDocument,
            hasLocalDraftEdit = undo.previousHasLocalDraftEdit &&
                undo.previousDocument != noteState.privateNoteDocument,
            editorFromAiSummary = undo.previousEditorFromAiSummary,
            pendingAppendUndo = null,
            feedbackMessage = restoredFeedback,
            errorMessage = null,
        )
        return VideoNoteUndoOutcome.Restored(restored)
    }

    val tail = undo.appendedBlocks
    if (tail.isNotEmpty() &&
        current.blocks.size >= tail.size &&
        current.blocks.subList(current.blocks.size - tail.size, current.blocks.size) == tail
    ) {
        val remainingBlocks = current.blocks.dropLast(tail.size)
        val restoredDoc = current.copy(
            blocks = remainingBlocks,
        )
        val restored = noteState.copy(
            editorDocument = restoredDoc,
            hasLocalDraftEdit = restoredDoc != noteState.privateNoteDocument,
            editorFromAiSummary = undo.previousEditorFromAiSummary,
            pendingAppendUndo = null,
            feedbackMessage = restoredFeedback,
            errorMessage = null,
        )
        return VideoNoteUndoOutcome.Restored(restored)
    }

    return VideoNoteUndoOutcome.NotRecognizable
}

fun isVideoNoteSaveTimeout(throwable: Throwable): Boolean {
    var cursor: Throwable? = throwable
    while (cursor != null) {
        if (cursor is SocketTimeoutException || cursor is InterruptedIOException) return true
        val msg = cursor.message.orEmpty()
        if (msg.contains("timeout", ignoreCase = true) || msg.contains("timed out", ignoreCase = true)) {
            return true
        }
        cursor = cursor.cause
    }
    return false
}

internal fun VideoNoteUiState.canSubmitVideoNote(): Boolean =
    !saving && !deleting && !saveResultUnverified && status != VideoNoteLoadStatus.LOADING && !forbidNoteEntrance

internal fun VideoNoteUiState.afterPrivateNoteDeleted(): VideoNoteUiState {
    val keepDraft = hasUnsavedVideoNoteDraft(this)
    return copy(
        privateNoteId = null,
        privateNoteTitle = "",
        privateNoteSummary = "",
        privateNoteDocument = null,
        editorDocument = if (keepDraft) editorDocument else VideoNoteEditorDocument(),
        hasLocalDraftEdit = keepDraft,
        editorFromAiSummary = keepDraft && editorFromAiSummary,
        pendingAppendUndo = null,
        appliedAppendTokens = emptySet(),
        saveResultUnverified = false,
        deleting = false,
    )
}
