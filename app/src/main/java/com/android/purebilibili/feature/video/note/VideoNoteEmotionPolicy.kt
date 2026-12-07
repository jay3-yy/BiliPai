package com.android.purebilibili.feature.video.note

fun resolveVideoNoteEmptyMessage(isLoggedIn: Boolean, forbidNoteEntrance: Boolean): String {
    return when {
        forbidNoteEntrance -> com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_forbid_entrance) ?: "该视频暂不支持笔记。"
        !isLoggedIn -> com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_login_prompt) ?: "登录后可以把这条视频的重点留成笔记。"
        else -> com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_empty_hint) ?: "还没有笔记，可以边看边记下时间点。"
    }
}

fun resolveVideoNoteSaveFeedback(fromAiSummary: Boolean): String {
    return if (fromAiSummary) {
        com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_ai_saved) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_ai_saved) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_ai_saved) ?: "AI 草稿已保存为视频笔记。"
    } else {
        com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_saved) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_saved) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_saved) ?: "笔记已保存。"
    }
}

fun resolveVideoNoteConflictMessage(hasExistingPrivateNote: Boolean): String {
    return if (hasExistingPrivateNote) {
        com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_ai_append_notice) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_ai_append_notice) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_ai_append_notice) ?: "这条视频已有私有笔记，AI 草稿会追加到当前笔记末尾，保存前仍可修改。"
    } else {
        com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_ai_draft_created) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_ai_draft_created) ?: com.android.purebilibili.core.network.NetworkModule.appContext?.getString(com.android.purebilibili.R.string.w10b_note_ai_draft_created) ?: "已根据 AI 总结生成草稿，确认后再保存到笔记。"
    }
}
