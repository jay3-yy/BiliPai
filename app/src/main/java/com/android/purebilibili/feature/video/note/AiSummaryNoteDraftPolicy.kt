package com.android.purebilibili.feature.video.note

import com.android.purebilibili.data.model.response.AiSummaryData

fun buildAiSummaryNoteBlocks(
    aiSummary: AiSummaryData,
    cid: Long,
    pageIndex: Int,
    cidCount: Int,
): List<VideoNoteBlock> {
    val modelResult = aiSummary.modelResult
    return buildList {
        add(
            VideoNoteBlock.Text(
                com.android.purebilibili.core.network.NetworkModule.appContext?.getString(
                    com.android.purebilibili.R.string.w10b_ai_summary_heading
                ) ?: "AI 总结\n",
                bold = true,
            )
        )
        val summary = modelResult?.summary.orEmpty().trim()
        if (summary.isNotBlank()) {
            add(VideoNoteBlock.Text("$summary\n\n"))
        }
        modelResult?.outline.orEmpty().forEach { outline ->
            add(
                VideoNoteBlock.Timestamp(
                    seconds = outline.timestamp,
                    cid = cid,
                    index = pageIndex,
                    cidCount = cidCount
                )
            )
            add(VideoNoteBlock.Text(" ${outline.title}\n", bold = true))
            outline.partOutline.forEach { part ->
                add(
                    VideoNoteBlock.Timestamp(
                        seconds = part.timestamp,
                        cid = cid,
                        index = pageIndex,
                        cidCount = cidCount
                    )
                )
                add(VideoNoteBlock.Text(" ${part.content}\n", unorderedList = true))
            }
            add(VideoNoteBlock.Text("\n"))
        }
        if (size == 1) {
            add(
                VideoNoteBlock.Text(
                    com.android.purebilibili.core.network.NetworkModule.appContext?.getString(
                        com.android.purebilibili.R.string.w10b_ai_summary_empty_note
                    ) ?: "这条视频暂时没有可写入的 AI 总结内容。\n"
                )
            )
        }
    }
}

internal fun resolveAiSummaryDraftBannerText(): String =
    com.android.purebilibili.core.network.NetworkModule.appContext?.getString(
        com.android.purebilibili.R.string.w10b_ai_draft_banner
    ) ?: "\n\n来自 AI 总结的草稿，尚未保存：\n"

fun buildVideoNoteDraftFromAiSummary(
    title: String,
    aiSummary: AiSummaryData,
    cid: Long,
    pageIndex: Int,
    cidCount: Int,
    existingDocument: VideoNoteEditorDocument? = null
): VideoNoteEditorDocument {
    val generatedBlocks = buildAiSummaryNoteBlocks(
        aiSummary = aiSummary,
        cid = cid,
        pageIndex = pageIndex,
        cidCount = cidCount,
    )

    val existing = existingDocument
    val resolvedTitle = existing?.title?.takeIf { it.isNotBlank() }
        ?: title.ifBlank {
            com.android.purebilibili.core.network.NetworkModule.appContext?.getString(
                com.android.purebilibili.R.string.w10b_video_note_title
            ) ?: "视频笔记"
        }

    return if (existing != null && hasVideoNoteBodyContent(existing)) {
        existing.copy(
            title = resolvedTitle,
            blocks = existing.blocks +
                VideoNoteBlock.Text(resolveAiSummaryDraftBannerText(), bold = true, highlight = true) +
                generatedBlocks
        )
    } else {
        VideoNoteEditorDocument(
            title = resolvedTitle,
            blocks = generatedBlocks
        )
    }
}
