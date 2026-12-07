package com.android.purebilibili.feature.audio.screen

import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.video.ui.components.PlayerMenuEntry

internal enum class MusicMoreMenuGroup(val title: String) {
    PLAYBACK("播放控制"),
    APPEARANCE("外观样式"),
    TOOLS("工具"),
}

internal data class MusicMoreMenuSection(
    val group: MusicMoreMenuGroup?,
    val entries: List<MusicMoreMenuEntry>,
)

internal fun isMusicMoreMenuEntrySupportedForStyle(
    entry: MusicMoreMenuEntry,
    uiStyle: SettingsManager.MusicPlayerUiStyle,
): Boolean = when (entry) {
    MusicMoreMenuEntry.COVER_STYLE,
    MusicMoreMenuEntry.TITLE_COLLAPSE -> uiStyle == SettingsManager.MusicPlayerUiStyle.ALBUM
    MusicMoreMenuEntry.PODCAST_VIDEO_PREVIEW,
    MusicMoreMenuEntry.PODCAST_CARD_SUBTITLE_OVERLAY -> uiStyle == SettingsManager.MusicPlayerUiStyle.PODCAST
    else -> true
}

internal fun resolveMusicMoreMenuSections(
    entries: List<MusicMoreMenuEntry>,
    hasCustomOrder: Boolean,
): List<MusicMoreMenuSection> {
    if (entries.isEmpty()) return emptyList()
    if (hasCustomOrder) return listOf(MusicMoreMenuSection(group = null, entries = entries))
    return MusicMoreMenuGroup.entries.mapNotNull { group ->
        val groupEntries = entries.filter { it.group == group }
        if (groupEntries.isEmpty()) null else MusicMoreMenuSection(group = group, entries = groupEntries)
    }
}

internal enum class MusicMoreMenuEntry(
    override val id: String,
    override val title: String,
    val group: MusicMoreMenuGroup,
    val layoutPreference: MusicPlayerLayoutPreference? = null,
) : PlayerMenuEntry {
    // 播放控制
    SPEED("speed", "播放倍速", MusicMoreMenuGroup.PLAYBACK),
    SLEEP_TIMER("sleep_timer", "定时关闭", MusicMoreMenuGroup.PLAYBACK),
    AUDIO_QUALITY("audio_quality", "选择音质", MusicMoreMenuGroup.PLAYBACK),
    AB_LOOP("ab_loop", "A-B 区间循环", MusicMoreMenuGroup.PLAYBACK),
    QUEUE("queue", "3D 唱片架 / 播放队列", MusicMoreMenuGroup.PLAYBACK),
    COLLECTION("collection", "选集 / 合集", MusicMoreMenuGroup.PLAYBACK),
    HISTORY("history", "最近播放", MusicMoreMenuGroup.PLAYBACK),
    VIDEO_MODE("video_mode", "返回视频", MusicMoreMenuGroup.PLAYBACK),

    // 外观样式
    PLAYER_UI_STYLE("player_ui_style", "听视频界面", MusicMoreMenuGroup.APPEARANCE),
    PODCAST_VIDEO_PREVIEW("podcast_video_preview", "播客卡片画面", MusicMoreMenuGroup.APPEARANCE),
    PODCAST_CARD_SUBTITLE_OVERLAY("podcast_card_subtitle_overlay", "画面字幕浮层", MusicMoreMenuGroup.APPEARANCE),
    COVER_STYLE("cover_style", "切换封面", MusicMoreMenuGroup.APPEARANCE),
    COVER_MOTION("cover_motion", "封面律动", MusicMoreMenuGroup.APPEARANCE),
    LYRICS_STYLE("lyrics_style", "歌词界面", MusicMoreMenuGroup.APPEARANCE),
    THEME_COLOR("theme_color", "背景主题色", MusicMoreMenuGroup.APPEARANCE),
    TITLE_COLLAPSE("title_collapse", "折叠标题", MusicMoreMenuGroup.APPEARANCE),
    LAYOUT_AUTO(
        "layout_auto",
        resolveMusicPlayerLayoutPreferenceLabel(MusicPlayerLayoutPreference.AUTO),
        MusicMoreMenuGroup.APPEARANCE,
        MusicPlayerLayoutPreference.AUTO,
    ),
    LAYOUT_SPLIT(
        "layout_split",
        resolveMusicPlayerLayoutPreferenceLabel(MusicPlayerLayoutPreference.SPLIT),
        MusicMoreMenuGroup.APPEARANCE,
        MusicPlayerLayoutPreference.SPLIT,
    ),
    LAYOUT_TABLETOP(
        "layout_tabletop",
        resolveMusicPlayerLayoutPreferenceLabel(MusicPlayerLayoutPreference.TABLETOP),
        MusicMoreMenuGroup.APPEARANCE,
        MusicPlayerLayoutPreference.TABLETOP,
    ),

    // 工具
    LYRICS_SEARCH("lyrics_search", "搜索歌词", MusicMoreMenuGroup.TOOLS),
    SUBTITLE_SETTINGS("subtitle_settings", "字幕 / 歌词设置", MusicMoreMenuGroup.TOOLS),
    FAVORITE("favorite", "收藏", MusicMoreMenuGroup.TOOLS),
    DOWNLOAD("download", "缓存音频", MusicMoreMenuGroup.TOOLS),
    SHARE("share", "分享", MusicMoreMenuGroup.TOOLS),
    IMPORT_PLAYLIST("import_playlist", "导入歌单", MusicMoreMenuGroup.TOOLS),
    PIP("pip", "画中画", MusicMoreMenuGroup.TOOLS),
    NEARBY_HANDOFF("nearby_handoff", "设备接力", MusicMoreMenuGroup.TOOLS),
    ORIENTATION("orientation", "切换横竖屏", MusicMoreMenuGroup.TOOLS),
}
