package com.android.purebilibili.feature.video.note

import java.net.SocketTimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class VideoNoteEditorStatePolicyTest {
    @Test
    fun aiDraftWithoutSavedNoteCanContinueEditing() {
        val draft = VideoNoteEditorDocument(
            title = "视频标题",
            blocks = listOf(VideoNoteBlock.Text("AI 总结草稿"))
        )
        val noteState = VideoNoteUiState(
            editorDocument = draft,
            editorFromAiSummary = true
        )

        assertTrue(hasUnsavedVideoNoteDraft(noteState))
        assertEquals("继续编辑", resolveVideoNotePrimaryActionLabel(noteState))
        assertEquals(draft, resolveVideoNoteEditableDocument(noteState, defaultTitle = "默认标题"))
    }

    @Test
    fun savedNotePrefersEditWhenNoUnsavedDraftExists() {
        val saved = VideoNoteEditorDocument(
            title = "已保存",
            blocks = listOf(VideoNoteBlock.Text("正文"))
        )
        val noteState = VideoNoteUiState(
            privateNoteDocument = saved,
            editorDocument = saved
        )

        assertFalse(hasUnsavedVideoNoteDraft(noteState))
        assertEquals("编辑", resolveVideoNotePrimaryActionLabel(noteState))
        assertEquals(saved, resolveVideoNoteEditableDocument(noteState, defaultTitle = "默认标题"))
    }

    @Test
    fun unsavedAiAppendOnSavedNoteCanContinueEditing() {
        val saved = VideoNoteEditorDocument(
            title = "已保存",
            blocks = listOf(VideoNoteBlock.Text("原正文"))
        )
        val draft = saved.copy(
            blocks = saved.blocks + VideoNoteBlock.Text("\nAI 补充")
        )
        val noteState = VideoNoteUiState(
            privateNoteDocument = saved,
            editorDocument = draft,
            editorFromAiSummary = true
        )

        assertTrue(hasUnsavedVideoNoteDraft(noteState))
        assertEquals("继续编辑", resolveVideoNotePrimaryActionLabel(noteState))
        assertEquals(draft, resolveVideoNoteEditableDocument(noteState, defaultTitle = "默认标题"))
    }

    @Test
    fun unsavedTailEditSurvivesAiAppendAndUndoPreservesOriginalAndUnsavedText() {
        val saved = VideoNoteEditorDocument(
            title = "原笔记",
            blocks = listOf(VideoNoteBlock.Text("原正文"))
        )
        val editedBeforeCollapse = saved.copy(
            blocks = saved.blocks + VideoNoteBlock.Text("\n这句还没保存")
        )
        val collapsedState = VideoNoteUiState(
            privateNoteDocument = saved,
            editorVisible = false,
            editorDocument = editedBeforeCollapse,
            hasLocalDraftEdit = true,
        )
        val aiBlocks = listOf(
            VideoNoteBlock.Timestamp(seconds = 65L, cid = 200L, index = 1, cidCount = 3),
            VideoNoteBlock.Text(" 核心结论\n", unorderedList = true),
        )

        val appended = assertIs<VideoNoteAppendOutcome.Appended>(
            appendBlocksToVideoNoteDraft(
                noteState = collapsedState,
                defaultTitle = "视频标题",
                appendedBlocks = aiBlocks,
                appendToken = 42L,
                bannerText = "\n\n来自 AI 总结的草稿，尚未保存：\n",
                markFromAiSummary = true,
            )
        )
        val mergedText = VideoNoteContentCodec.toPlainText(appended.mergedDocument)
        assertTrue(mergedText.contains("原正文"))
        assertTrue(mergedText.contains("这句还没保存"))
        assertTrue(mergedText.contains("核心结论"))
        assertTrue(appended.mergedDocument.blocks.any { it is VideoNoteBlock.Timestamp && it.seconds == 65L })

        // 同一次追加 token 重复提交保持幂等，不重复写入
        val duplicate = appendBlocksToVideoNoteDraft(
            noteState = appended.updatedState,
            defaultTitle = "视频标题",
            appendedBlocks = aiBlocks,
            appendToken = 42L,
        )
        assertIs<VideoNoteAppendOutcome.AlreadyApplied>(duplicate)

        // 撤销本次追加后，原笔记与未保存的新增文字均保留
        val undone = assertIs<VideoNoteUndoOutcome.Restored>(
            undoLastVideoNoteAppend(appended.updatedState)
        )
        assertEquals(editedBeforeCollapse, undone.updatedState.editorDocument)
        assertTrue(undone.updatedState.hasLocalDraftEdit)
        assertEquals(null, undone.updatedState.pendingAppendUndo)
    }

    @Test
    fun titleOnlyEditAndIntentionalBodyClearAreProtectedFromSavedNoteOverwrite() {
        val saved = VideoNoteEditorDocument(
            title = "旧标题",
            blocks = listOf(VideoNoteBlock.Text("旧正文"))
        )
        val clearedWithNewTitle = VideoNoteEditorDocument(
            title = "改过的新标题",
            blocks = listOf(VideoNoteBlock.Text(""))
        )
        val state = VideoNoteUiState(
            privateNoteDocument = saved,
            editorDocument = clearedWithNewTitle,
            hasLocalDraftEdit = true,
        )

        assertTrue(hasUnsavedVideoNoteDraft(state))
        assertEquals(clearedWithNewTitle, resolveVideoNoteDraftBaseDocument(state))

        val appended = assertIs<VideoNoteAppendOutcome.Appended>(
            appendBlocksToVideoNoteDraft(
                noteState = state,
                defaultTitle = "默认标题",
                appendedBlocks = listOf(VideoNoteBlock.Text("新伴读要点")),
                appendToken = 9L,
            )
        )
        assertEquals("改过的新标题", appended.mergedDocument.title)
        assertFalse(VideoNoteContentCodec.toPlainText(appended.mergedDocument).contains("旧正文"))
        assertTrue(VideoNoteContentCodec.toPlainText(appended.mergedDocument).contains("新伴读要点"))
    }

    @Test
    fun undoRefusesDestructiveOverwriteWhenUserRewroteAppendedContent() {
        val initial = VideoNoteUiState(
            editorDocument = VideoNoteEditorDocument("标题", listOf(VideoNoteBlock.Text("原句"))),
            hasLocalDraftEdit = true,
        )
        val appended = assertIs<VideoNoteAppendOutcome.Appended>(
            appendBlocksToVideoNoteDraft(
                noteState = initial,
                defaultTitle = "标题",
                appendedBlocks = listOf(VideoNoteBlock.Text("AI 追加块")),
                appendToken = 1L,
            )
        )
        val manuallyRewritten = appended.updatedState.copy(
            editorDocument = VideoNoteEditorDocument(
                title = "标题",
                blocks = listOf(VideoNoteBlock.Text("用户完全重写后的正文"))
            )
        )

        assertIs<VideoNoteUndoOutcome.NotRecognizable>(undoLastVideoNoteAppend(manuallyRewritten))
    }

    @Test
    fun deletingASavedNoteDoesNotResurrectItAsADraft() {
        val saved = VideoNoteEditorDocument("原笔记", listOf(VideoNoteBlock.Text("原正文")))
        val original = VideoNoteUiState(privateNoteDocument = saved, editorDocument = saved)
        assertFalse(hasUnsavedVideoNoteDraft(original.afterPrivateNoteDeleted()))
        val edited = saved.copy(title = "尚未提交的标题")
        val retained = original.copy(editorDocument = edited, hasLocalDraftEdit = true).afterPrivateNoteDeleted()
        assertEquals(edited, resolveVideoNoteDraftBaseDocument(retained))
    }

    @Test
    fun undoDoesNotBringBackTextDeletedAfterAppend() {
        val old = VideoNoteEditorDocument("笔记", listOf(VideoNoteBlock.Text("手动删除")))
        val extra = listOf(VideoNoteBlock.Text("追加"))
        val result = assertIs<VideoNoteAppendOutcome.Appended>(
            appendBlocksToVideoNoteDraft(VideoNoteUiState(editorDocument = old, saveResultUnverified = true), "笔记", extra, 1)
        )
        assertTrue(result.updatedState.saveResultUnverified)
        val edited = result.updatedState.copy(editorDocument = old.copy(blocks = extra))
        val undone = assertIs<VideoNoteUndoOutcome.Restored>(undoLastVideoNoteAppend(edited))
        assertTrue(undone.updatedState.editorDocument.blocks.isEmpty())
    }

    @Test
    fun timeoutRequiresSuccessfulVerificationBeforeResubmitting() {
        val timedOut = VideoNoteUiState(saveResultUnverified = true)
        assertFalse(timedOut.canSubmitVideoNote())
        assertFalse(timedOut.copy(status = VideoNoteLoadStatus.ERROR).canSubmitVideoNote())
        assertFalse(timedOut.copy(status = VideoNoteLoadStatus.LOADING).canSubmitVideoNote())
        val verified = timedOut.copy(status = VideoNoteLoadStatus.READY, saveResultUnverified = false)
        assertTrue(verified.canSubmitVideoNote())
        assertFalse(verified.copy(saving = true).canSubmitVideoNote())
        assertFalse(verified.copy(deleting = true).canSubmitVideoNote())
    }

    @Test
    fun saveTimeoutClassifierIdentifiesSocketTimeout() {
        assertTrue(isVideoNoteSaveTimeout(SocketTimeoutException("Read timed out")))
        assertFalse(isVideoNoteSaveTimeout(IllegalStateException("CSRF failed")))
    }
}
