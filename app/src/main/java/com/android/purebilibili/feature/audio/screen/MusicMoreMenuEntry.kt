package com.android.purebilibili.feature.audio.screen

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.video.ui.components.PlayerMenuEntry

internal enum class MusicMoreMenuGroup(val title: String, @StringRes val titleRes: Int) {
    PLAYBACK("播放控制", R.string.w9u_music_menu_group_playback),
    APPEARANCE("外观样式", R.string.w9u_music_menu_group_appearance),
    TOOLS("工具", R.string.w9u_music_menu_group_tools),
}

@Composable
internal fun MusicMoreMenuGroup.localizedTitle(): String = stringResource(titleRes)

@Composable
internal fun SettingsManager.MusicPlayerUiStyle.localizedLabel(): String = when (this) {
    SettingsManager.MusicPlayerUiStyle.ALBUM -> stringResource(R.string.w9u_music_ui_style_album)
    SettingsManager.MusicPlayerUiStyle.PODCAST -> stringResource(R.string.w9u_music_ui_style_podcast)
    SettingsManager.MusicPlayerUiStyle.LYRICS_ONLY -> stringResource(R.string.w9u_music_ui_style_lyrics_only)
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
    MINI_PLAYER("mini_player", "小窗播放", MusicMoreMenuGroup.PLAYBACK),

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
    BLACKLIST_CURRENT("blacklist_current", "加入听视频黑名单", MusicMoreMenuGroup.TOOLS),
    DOWNLOAD("download", "缓存音频", MusicMoreMenuGroup.TOOLS),
    SHARE("share", "分享", MusicMoreMenuGroup.TOOLS),
    IMPORT_PLAYLIST("import_playlist", "导入歌单", MusicMoreMenuGroup.TOOLS),
    PIP("pip", "画中画", MusicMoreMenuGroup.TOOLS),
    NEARBY_HANDOFF("nearby_handoff", "设备接力", MusicMoreMenuGroup.TOOLS),
    ORIENTATION("orientation", "切换横竖屏", MusicMoreMenuGroup.TOOLS),
}

@Composable
internal fun MusicMoreMenuEntry.localizedTitle(): String = when (this) {
    MusicMoreMenuEntry.SPEED -> stringResource(R.string.w9u_music_menu_speed)
    MusicMoreMenuEntry.SLEEP_TIMER -> stringResource(R.string.w9u_music_menu_sleep_timer)
    MusicMoreMenuEntry.AUDIO_QUALITY -> stringResource(R.string.w9u_music_menu_audio_quality)
    MusicMoreMenuEntry.AB_LOOP -> stringResource(R.string.w9u_music_menu_ab_loop)
    MusicMoreMenuEntry.QUEUE -> stringResource(R.string.w9u_music_menu_queue)
    MusicMoreMenuEntry.COLLECTION -> stringResource(R.string.w9u_music_menu_collection)
    MusicMoreMenuEntry.HISTORY -> stringResource(R.string.w9u_music_menu_history)
    MusicMoreMenuEntry.VIDEO_MODE -> stringResource(R.string.w9u_music_menu_video_mode)
    MusicMoreMenuEntry.MINI_PLAYER -> stringResource(R.string.w9u_music_menu_mini_player)
    MusicMoreMenuEntry.PLAYER_UI_STYLE -> stringResource(R.string.w9u_music_menu_player_ui_style)
    MusicMoreMenuEntry.PODCAST_VIDEO_PREVIEW -> stringResource(R.string.w9u_music_menu_podcast_video_preview)
    MusicMoreMenuEntry.PODCAST_CARD_SUBTITLE_OVERLAY -> stringResource(R.string.w9u_music_menu_podcast_card_subtitle_overlay)
    MusicMoreMenuEntry.COVER_STYLE -> stringResource(R.string.w9u_music_menu_cover_style)
    MusicMoreMenuEntry.COVER_MOTION -> stringResource(R.string.w9u_music_menu_cover_motion)
    MusicMoreMenuEntry.LYRICS_STYLE -> stringResource(R.string.w9u_music_menu_lyrics_style)
    MusicMoreMenuEntry.THEME_COLOR -> stringResource(R.string.w9u_music_menu_theme_color)
    MusicMoreMenuEntry.TITLE_COLLAPSE -> stringResource(R.string.w9u_music_menu_title_collapse)
    MusicMoreMenuEntry.LAYOUT_AUTO -> stringResource(R.string.w9u_music_menu_layout_auto)
    MusicMoreMenuEntry.LAYOUT_SPLIT -> stringResource(R.string.w9u_music_menu_layout_split)
    MusicMoreMenuEntry.LAYOUT_TABLETOP -> stringResource(R.string.w9u_music_menu_layout_tabletop)
    MusicMoreMenuEntry.LYRICS_SEARCH -> stringResource(R.string.w9u_music_menu_lyrics_search)
    MusicMoreMenuEntry.SUBTITLE_SETTINGS -> stringResource(R.string.w9u_music_menu_subtitle_settings)
    MusicMoreMenuEntry.FAVORITE -> stringResource(R.string.w9u_music_menu_favorite)
    MusicMoreMenuEntry.BLACKLIST_CURRENT -> stringResource(R.string.listen_blacklist_add_action)
    MusicMoreMenuEntry.DOWNLOAD -> stringResource(R.string.w9u_music_menu_download)
    MusicMoreMenuEntry.SHARE -> stringResource(R.string.w9u_music_menu_share)
    MusicMoreMenuEntry.IMPORT_PLAYLIST -> stringResource(R.string.w9u_music_menu_import_playlist)
    MusicMoreMenuEntry.PIP -> stringResource(R.string.w9u_music_menu_pip)
    MusicMoreMenuEntry.NEARBY_HANDOFF -> stringResource(R.string.w9u_music_menu_nearby_handoff)
    MusicMoreMenuEntry.ORIENTATION -> stringResource(R.string.w9u_music_menu_orientation)
}
