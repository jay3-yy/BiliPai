package com.android.purebilibili.feature.video.note

fun buildVideoNoteShareText(
    videoTitle: String,
    bvid: String,
    document: VideoNoteEditorDocument,
    isDraft: Boolean = false
): String {
    val title = document.title.ifBlank { videoTitle }.trim()
    val body = VideoNoteContentCodec.toPlainText(document)
    val videoUrl = "https://www.bilibili.com/video/$bvid"
    return buildString {
        appendLine(title)
        if (isDraft) {
            appendLine(com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_share_draft_header) ?: "AI 整理草稿，分享前还可以继续改。")
        }
        appendLine()
        appendLine(body)
        appendLine()
        appendLine(com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_share_from_video_fmt, videoTitle) ?: "来自视频：$videoTitle")
        append(videoUrl)
    }.trim()
}
