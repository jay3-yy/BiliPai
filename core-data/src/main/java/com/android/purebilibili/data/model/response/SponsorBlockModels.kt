// 文件路径: data/model/response/SponsorBlockModels.kt
package com.android.purebilibili.data.model.response

import kotlinx.serialization.Serializable
import com.android.purebilibili.data.core.R
import com.android.purebilibili.core.util.coreDataLocalizedString

/**
 * 片段类别
 */
object SponsorCategory {
    const val SPONSOR = "sponsor"           // 赞助/恰饭广告
    const val SELFPROMO = "selfpromo"       // 自我推广（关注、点赞提示）
    const val INTRO = "intro"               // 开场动画
    const val OUTRO = "outro"               // 片尾动画
    const val INTERACTION = "interaction"   // 一键三连提示
    const val PREVIEW = "preview"           // 预告/回顾片段
    const val FILLER = "filler"             // 无关片段/跑题
    const val POI_HIGHLIGHT = "poi_highlight" // 精彩片段标记
    const val EXCLUSIVE_ACCESS = "exclusive_access"
    const val PADDING = "padding"
    const val MUSIC_OFFTOPIC = "music_offtopic"
    const val JUMPSCARE = "jumpscare"
    const val AIGC_VOICEOVER = "aigc_voiceover"
    const val AIGC_SCRIPT = "aigc_script"
    const val AIGC_VIDEO = "aigc_video"
    const val AIGC_OVERALL = "aigc_overall"

    val AIGC_CATEGORIES = listOf(AIGC_VOICEOVER, AIGC_SCRIPT, AIGC_VIDEO, AIGC_OVERALL)
    
    val ALL_SKIP_CATEGORIES = listOf(
        SPONSOR, SELFPROMO, INTRO, OUTRO, INTERACTION, PREVIEW, FILLER
    )

    /** Categories accepted by the BilibiliSponsorBlock API, including marker-only types. */
    val ALL_CATEGORIES = listOf(
        SPONSOR, SELFPROMO, EXCLUSIVE_ACCESS, INTERACTION, POI_HIGHLIGHT,
        INTRO, OUTRO, PREVIEW, PADDING, FILLER, MUSIC_OFFTOPIC, JUMPSCARE
    ) + AIGC_CATEGORIES
    
    /** PiliPlus 同款标题徽标文案（完整 title），仅用于视频详情标题前缀。 */
    fun getSponsorVideoLabelTitle(category: String): String = when (category) {
        SPONSOR -> coreDataLocalizedString(R.string.cd_sb_t_sponsor, "赞助/恰饭")
        SELFPROMO -> coreDataLocalizedString(R.string.cd_sb_t_selfpromo, "无偿/自我推广")
        EXCLUSIVE_ACCESS -> coreDataLocalizedString(R.string.cd_sb_t_exclusive, "独家访问/抢先体验")
        INTERACTION -> coreDataLocalizedString(R.string.cd_sb_t_interaction, "三连/互动提醒")
        POI_HIGHLIGHT -> coreDataLocalizedString(R.string.cd_sb_t_highlight, "精彩时刻/重点")
        INTRO -> coreDataLocalizedString(R.string.cd_sb_t_intro, "过场/开场动画")
        OUTRO -> coreDataLocalizedString(R.string.cd_sb_t_outro, "鸣谢/结束画面")
        PREVIEW -> coreDataLocalizedString(R.string.cd_sb_t_preview, "回顾/概要")
        PADDING -> coreDataLocalizedString(R.string.cd_sb_t_padding, "填充内容/前黑/后黑")
        FILLER -> coreDataLocalizedString(R.string.cd_sb_t_filler, "离题闲聊/玩笑")
        MUSIC_OFFTOPIC -> coreDataLocalizedString(R.string.cd_sb_t_music_off, "音乐:非音乐部分")
        else -> getCategoryName(category)
    }

    fun getCategoryName(category: String): String = when (category) {
        SPONSOR -> coreDataLocalizedString(R.string.cd_sb_n_sponsor, "广告/恰饭")
        SELFPROMO -> coreDataLocalizedString(R.string.cd_sb_n_selfpromo, "自我推广")
        INTRO -> coreDataLocalizedString(R.string.cd_sb_n_intro, "开场动画")
        OUTRO -> coreDataLocalizedString(R.string.cd_sb_n_outro, "片尾动画")
        INTERACTION -> coreDataLocalizedString(R.string.cd_sb_n_interaction, "互动提示")
        PREVIEW -> coreDataLocalizedString(R.string.cd_sb_n_preview, "预告/回顾")
        FILLER -> coreDataLocalizedString(R.string.cd_sb_n_filler, "无关片段")
        POI_HIGHLIGHT -> coreDataLocalizedString(R.string.cd_sb_n_highlight, "精彩片段")
        EXCLUSIVE_ACCESS -> coreDataLocalizedString(R.string.cd_sb_t_exclusive, "独家访问/抢先体验")
        PADDING -> coreDataLocalizedString(R.string.cd_sb_n_padding, "填充内容")
        MUSIC_OFFTOPIC -> coreDataLocalizedString(R.string.cd_sb_n_music_off, "音乐：非音乐部分")
        JUMPSCARE -> coreDataLocalizedString(R.string.cd_sb_n_jumpscare, "惊吓片段")
        AIGC_VOICEOVER -> coreDataLocalizedString(R.string.cd_sb_aigc_voiceover, "AI 配音")
        AIGC_SCRIPT -> coreDataLocalizedString(R.string.cd_sb_aigc_script, "AI 文案")
        AIGC_VIDEO -> coreDataLocalizedString(R.string.cd_sb_aigc_video, "AI 画面")
        AIGC_OVERALL -> coreDataLocalizedString(R.string.cd_sb_aigc_overall, "AI 整体生成")
        else -> category
    }
}

/**
 * 视频标题前的赞助/恰饭徽标文案：按出现顺序取视频空降片段的去重类别 title，用 "/" 连接。
 * 无片段时返回空串，表示不展示徽标。
 */
fun List<SponsorSegment>.resolveSponsorVideoLabel(): String {
    if (isEmpty()) return ""
    val titles = LinkedHashSet<String>()
    forEach { segment -> titles += SponsorCategory.getSponsorVideoLabelTitle(segment.category) }
    return titles.joinToString("/")
}

/**
 * 片段动作类型
 */
object SponsorActionType {
    const val SKIP = "skip"     // 自动跳过
    const val MUTE = "mute"     // 静音
    const val FULL = "full"     // 整个视频标记
    const val POI = "poi"       // 精彩片段点
}

@Serializable
enum class SponsorBlockMarkerMode {
    OFF,
    SPONSOR_ONLY,
    ALL_SKIPPABLE
}

fun resolveSponsorBlockMarkerMode(rawValue: String?): SponsorBlockMarkerMode {
    return SponsorBlockMarkerMode.entries.firstOrNull { entry ->
        entry.name.equals(rawValue, ignoreCase = true)
    } ?: SponsorBlockMarkerMode.SPONSOR_ONLY
}

fun SponsorBlockMarkerMode.displayLabel(): String = when (this) {
    SponsorBlockMarkerMode.OFF -> coreDataLocalizedString(R.string.cd_off, "关闭")
    SponsorBlockMarkerMode.SPONSOR_ONLY -> coreDataLocalizedString(R.string.cd_sb_sponsor_only, "仅恰饭")
    SponsorBlockMarkerMode.ALL_SKIPPABLE -> coreDataLocalizedString(R.string.cd_sb_all_skippable, "全部可跳过")
}

/**
 * 空降片段来源标识
 */
object SponsorSegmentSource {
    const val REMOTE = "remote"
    const val LOCAL_MANUAL = "local_manual"
    const val LOCAL_CONFIRMED = "local_confirmed"
    const val LOCAL_UP_RULE = "local_up_rule"
    const val LOCAL_COMMUNITY_BACKUP = "local_community_backup"
    const val LOCAL_CHAPTER = "local_chapter"
    const val LOCAL_AI_SUMMARY = "local_ai_summary"
    const val LOCAL_COMMENT = "local_comment"
    const val LOCAL_SUBTITLE = "local_subtitle"
    const val LOCAL_DANMAKU = "local_danmaku"

    fun isLocalSource(source: String): Boolean = source != REMOTE

    fun isEditableLocalSource(source: String): Boolean =
        source == LOCAL_MANUAL || source == LOCAL_CONFIRMED

    fun displayLabel(source: String): String = when (source) {
        REMOTE -> coreDataLocalizedString(R.string.cd_sb_src_remote, "社区服务器")
        LOCAL_MANUAL -> coreDataLocalizedString(R.string.cd_sb_src_manual, "本地手标")
        LOCAL_CONFIRMED -> coreDataLocalizedString(R.string.cd_sb_src_confirmed, "本地已确认")
        LOCAL_UP_RULE -> coreDataLocalizedString(R.string.cd_sb_src_up_rule, "UP 固定规则")
        LOCAL_COMMUNITY_BACKUP -> coreDataLocalizedString(R.string.cd_sb_src_backup, "社区备份")
        LOCAL_CHAPTER -> coreDataLocalizedString(R.string.cd_sb_src_chapter, "视频章节")
        LOCAL_AI_SUMMARY -> coreDataLocalizedString(R.string.cd_sb_src_ai, "AI 总结")
        LOCAL_COMMENT -> coreDataLocalizedString(R.string.cd_sb_src_comment, "评论指路")
        LOCAL_SUBTITLE -> coreDataLocalizedString(R.string.cd_sb_src_subtitle, "字幕识别")
        LOCAL_DANMAKU -> coreDataLocalizedString(R.string.cd_sb_src_danmaku, "弹幕线索")
        else -> coreDataLocalizedString(R.string.cd_sb_src_local, "本地识别")
    }
}

/**
 * 空降片段数据
 */
@Serializable
data class SponsorSegment(
    val segment: List<Float>,         // [起始时间, 结束时间] 秒
    val UUID: String,                 // 片段唯一标识
    val category: String,             // 片段类别
    val actionType: String = SponsorActionType.SKIP, // 动作类型
    val locked: Int = 0,              // 是否锁定
    val votes: Int = 0,               // 投票数
    val videoDuration: Float = 0f,    // 提交时的视频时长
    val source: String = SponsorSegmentSource.REMOTE,
    val confidence: Float = 1.0f,
    val note: String = "",
    @kotlinx.serialization.Transient val remoteServerBaseUrl: String? = null,
) {
    /** 起始时间（秒）*/
    val startTime: Float get() = segment.getOrNull(0) ?: 0f
    
    /** 结束时间（秒）*/
    val endTime: Float get() = segment.getOrNull(1) ?: 0f
    
    /** 起始时间（毫秒）*/
    val startTimeMs: Long get() = (startTime * 1000).toLong()
    
    /** 结束时间（毫秒）*/
    val endTimeMs: Long get() = (endTime * 1000).toLong()
    
    /** 片段时长（秒）*/
    val duration: Float get() = endTime - startTime
    
    /** 类别显示名称 */
    val categoryName: String get() = SponsorCategory.getCategoryName(category)

    /** 来源显示名称 */
    val sourceDisplayLabel: String get() = SponsorSegmentSource.displayLabel(source)

    /** 是否属于本地生成/保存的片段 */
    val isLocal: Boolean get() = SponsorSegmentSource.isLocalSource(source)
    
    /** 是否为跳过类型 */
    val isSkipType: Boolean get() = actionType == SponsorActionType.SKIP
    val isMuteType: Boolean get() = actionType == SponsorActionType.MUTE
    val isMarkerOnlyType: Boolean get() = actionType == SponsorActionType.FULL || actionType == SponsorActionType.POI
}

data class SponsorProgressMarker(
    val segmentId: String,
    val category: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    /** User configured #RRGGBB color. Null falls back to the category default. */
    val colorHex: String? = null,
    val source: String = SponsorSegmentSource.REMOTE,
    val note: String = "",
    val actionType: String = SponsorActionType.SKIP,
    val remoteServerBaseUrl: String? = null,
) {
    val isLocal: Boolean get() = SponsorSegmentSource.isLocalSource(source)
    val sourceDisplayLabel: String get() = SponsorSegmentSource.displayLabel(source)
}
