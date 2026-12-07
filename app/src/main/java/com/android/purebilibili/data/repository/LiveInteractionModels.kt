package com.android.purebilibili.data.repository

import com.android.purebilibili.data.model.response.EmoticonPkg
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

data class LivePagedResult<T>(
    val items: List<T>,
    val hasMore: Boolean,
    val nextPage: Int,
    // 未返回总数时保留未知，避免将缺失数据展示为无人开播。
    val totalCount: Int? = null,
    // 接口未返回总页数时为 0，表示未知。
    val totalPages: Int = 0
)

data class LiveDanmakuSendRequest(
    val roomId: Long,
    val message: String,
    val color: Int = 16777215,
    val fontSize: Int = 25,
    val mode: Int = 1,
    val bubble: Int = 0,
    val roomType: Int = 0,
    val jumpFrom: Int = 0,
    val replyMid: Long = 0,
    val replyAttr: Int = 0,
    val replyUname: String = "",
    val replayDmid: String = "",
    val statistics: String = """{"appId":100,"platform":5}""",
    val dmType: Int? = null,
    val emoticonOptions: String? = null
)

data class LiveDanmakuReportRequest(
    val roomId: Long,
    val uid: Long,
    val uname: String,
    val message: String,
    val dmid: String,
    val reportTime: Long,
    val sign: String,
    val reason: LiveReportReason,
    val dmType: Int = 0
)

data class LiveSuperChatReportRequest(
    val roomId: Long,
    val uid: Long,
    val uname: String,
    val message: String,
    val messageId: Long,
    val token: String,
    val reportTime: Long,
    val reason: LiveReportReason
)

data class LiveReportReason(
    val id: Int,
    val label: String,
    val apiReason: String
)

data class LiveShieldInfo(
    val level: Int = 0,
    val medal: Int = 0,
    val verify: Int = 0,
    // [新增] 非正式会员 / 未绑定手机 屏蔽规则（0=关，>0=开）
    val rank: Int = 0,
    val phone: Int = 0,
    val keywords: List<LiveShieldKeyword> = emptyList(),
    val users: List<LiveShieldUser> = emptyList()
)

data class LiveShieldKeyword(
    val id: Long = 0,
    val keyword: String
)

data class LiveShieldUser(
    val uid: Long,
    val uname: String = "",
    val face: String = "",
    val id: Long = 0
)

data class LiveEmoticonPackage(
    val id: Int,
    val name: String,
    val items: List<LiveEmoticonItem>,
    val pkgType: Int = 0
)

data class LiveEmoticonItem(
    val emoji: String,
    val url: String,
    val description: String = "",
    // 独立大表情使用此 ID；普通表情发送 emoji 文本。
    val emoticonUnique: String = "",
    val dmType: Int = 1,
    val width: Int = 80,
    val height: Int = 80,
) {
    val displayText: String get() = emoji.ifBlank { description.ifBlank { localizedString(R.string.w12_emote, "表情") } }
}

fun EmoticonPkg.toLiveEmoticonPackage(): LiveEmoticonPackage = LiveEmoticonPackage(
    id = pkg_id,
    name = pkg_name.ifBlank { localizedString(R.string.w12_emote, "表情") },
    pkgType = pkg_type,
    items = emoticons.orEmpty().mapNotNull { emotion ->
        if (emotion.emoji.isBlank() && emotion.url.isBlank()) return@mapNotNull null
        LiveEmoticonItem(
            emoji = emotion.emoji,
            url = emotion.url,
            description = emotion.des,
            emoticonUnique = emotion.emoticon_unique,
            dmType = if (pkg_type == 3) 0 else 1,
            width = emotion.width?.takeIf { it > 0 } ?: 80,
            height = emotion.height?.takeIf { it > 0 } ?: 80
        )
    }
)

fun buildLiveEmoticonSendRequest(
    roomId: Long,
    item: LiveEmoticonItem,
    replyMid: Long = 0,
    replayDmid: String = ""
): Result<LiveDanmakuSendRequest> {
    if (item.dmType == 0) {
        if (item.emoji.isBlank()) {
            return Result.failure(IllegalArgumentException(localizedString(R.string.w17_live_emo_empty, "表情文字为空，无法发送")))
        }
        return Result.success(
            LiveDanmakuSendRequest(
                roomId = roomId,
                message = item.emoji,
                replyMid = replyMid,
                replayDmid = replayDmid
            )
        )
    }
    if (item.emoticonUnique.isBlank()) {
        return Result.failure(IllegalArgumentException(localizedString(R.string.w17_live_emo_no_id, "该独立表情缺少发送标识，无法发送")))
    }
    return Result.success(
        LiveDanmakuSendRequest(
            roomId = roomId,
            message = item.emoticonUnique,
            dmType = 1,
            emoticonOptions = "[object Object]"
        )
    )
}

fun appendLiveTextEmoticon(
    draft: String,
    item: LiveEmoticonItem,
    maxLength: Int
): Result<String> {
    if (item.dmType != 0 || item.emoji.isBlank()) {
        return Result.failure(IllegalArgumentException(localizedString(R.string.w17_live_emo_no_insert, "该表情不能作为文字插入")))
    }
    val limit = maxLength.takeIf { it > 0 } ?: 40
    if (draft.length + item.emoji.length > limit) {
        return Result.failure(IllegalArgumentException(localizedString(R.string.w17_live_emo_limit, "插入表情后超过弹幕字数限制")))
    }
    return Result.success(draft + item.emoji)
}

data class LiveVoteOption(val id: Int = 0, val description: String = "", val percent: Float = 0f)

data class LiveVoteInfo(
    val status: Int = 0,
    val question: String = "",
    val options: List<LiveVoteOption> = emptyList(),
    val durationMillis: Long = 0L,
    val remainingMillis: Long = 0L,
    val resultText: String = "",
    val endTimeText: String = "",
    val interactionId: Long = 0L
) {
    val isActive: Boolean get() = status == 4
}

data class LiveVoteSnapshot(
    val current: LiveVoteInfo? = null,
    val history: List<LiveVoteInfo> = emptyList()
)

val DefaultLiveReportReasons: List<LiveReportReason>
    get() = listOf(
    LiveReportReason(id = 1, label = localizedString(R.string.w17_rpt_illegal, "违法违规"), apiReason = localizedString(R.string.w17_rpt_illegal, "违法违规")),
    LiveReportReason(id = 2, label = localizedString(R.string.w17_rpt_nsfw, "低俗色情"), apiReason = localizedString(R.string.w17_rpt_nsfw, "低俗色情")),
    LiveReportReason(id = 3, label = localizedString(R.string.w11_report_spam, "垃圾广告"), apiReason = localizedString(R.string.w11_report_spam, "垃圾广告")),
    LiveReportReason(id = 4, label = localizedString(R.string.w17_rpt_abuse, "辱骂引战"), apiReason = localizedString(R.string.w17_rpt_abuse, "辱骂引战")),
    LiveReportReason(id = 5, label = localizedString(R.string.w14_msg_reason_politics, "政治敏感"), apiReason = localizedString(R.string.w14_msg_reason_politics, "政治敏感")),
    LiveReportReason(id = 6, label = localizedString(R.string.w9v_report_reason_minor, "青少年不良信息"), apiReason = localizedString(R.string.w9v_report_reason_minor, "青少年不良信息")),
    LiveReportReason(id = 0, label = localizedString(R.string.vp_dm_other, "其他"), apiReason = localizedString(R.string.vp_dm_other, "其他"))
)
