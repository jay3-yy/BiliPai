package com.android.purebilibili.feature.video.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Comment
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.ui.graphics.vector.ImageVector
import com.android.purebilibili.core.store.FullscreenActionCountSettings
import com.android.purebilibili.core.store.FullscreenTopBarSettings
import com.android.purebilibili.feature.nearby.NEARBY_HANDOFF_ENABLED
import com.android.purebilibili.feature.nearby.NEARBY_TITLE
import com.android.purebilibili.feature.audio.screen.localizedTitle as localizedMusicMenuTitle
import com.android.purebilibili.feature.settings.playbackSettingTitle

internal enum class FullscreenMoreMenuEntry(override val id: String, override val title: String) : PlayerMenuEntry {
    NEARBY_HANDOFF("nearby_handoff", NEARBY_TITLE),
    WATCH_LATER("watch_later", "稍后再看（添加 / 移出）"),
    NOTES("notes", "查看笔记"),
    DOWNLOAD("download", "离线缓存"),
    SAVE_COVER("save_cover", "保存封面"),
    SLEEP_TIMER("sleep_timer", "定时关闭"),
    AB_LOOP("ab_loop", "A-B 区间循环"),
    PLAY_URL("play_url", "播放地址"),
    CHAPTERS("chapters", playbackSettingTitle("playback.chapter_display_mode")),
    CENTER_PLAYBACK("center_playback", playbackSettingTitle("playback.show_center_playback_button")),
    RELOAD("reload", "重载视频"),
    ENHANCEMENT("enhancement", "画质增强"),
    VOLUME("volume", "播放器音量"),
    CDN("cdn", "CDN 设置"),
    TRANSFORM("transform", "画面变换"),
    QUALITY("quality", "选择画质"),
    AUDIO_QUALITY("audio_quality", "选择音质"),
    CODEC("codec", "首选编码格式"),
    PLAYBACK_ORDER("playback_order", "播完后行为"),
    DANMAKU_LIST("danmaku_list", "弹幕列表"),
    DANMAKU_SETTINGS("danmaku_settings", "弹幕设置"),
    SUBTITLE_SETTINGS("subtitle_settings", "字幕设置"),
    LOAD_SUBTITLES("load_subtitles", "加载字幕"),
    SAVE_SUBTITLES("save_subtitles", "保存字幕"),
    PLAYBACK_INFO("playback_info", "播放信息"),
    DIAGNOSTICS("diagnostics", "播放器诊断"),
    REPORT("report", "举报"),
    ACTION_COUNTS("action_counts", FullscreenActionCountSettings.TITLE),
    TOP_BAR_ITEMS("top_bar_items", FullscreenTopBarSettings.TITLE),
    ADVANCED("advanced", "高级设置"),
    SPEED("speed", "播放倍速"),
}

internal val fullscreenMoreMenuEntries = FullscreenMoreMenuEntry.entries.filter {
    it != FullscreenMoreMenuEntry.NEARBY_HANDOFF || NEARBY_HANDOFF_ENABLED
}

internal const val PLAYER_PLAYBACK_SETTINGS_TITLE = "播放设置"

internal val fullscreenPlaybackSettingsEntries = setOf(
    FullscreenMoreMenuEntry.AB_LOOP,
    FullscreenMoreMenuEntry.ENHANCEMENT,
    FullscreenMoreMenuEntry.VOLUME,
    FullscreenMoreMenuEntry.CDN,
    FullscreenMoreMenuEntry.TRANSFORM,
    FullscreenMoreMenuEntry.AUDIO_QUALITY,
    FullscreenMoreMenuEntry.CODEC,
)

internal enum class FullscreenTopShortcut(val entry: FullscreenMoreMenuEntry, val icon: ImageVector) {
    DANMAKU_LIST(FullscreenMoreMenuEntry.DANMAKU_LIST, Icons.Outlined.Comment),
    DOWNLOAD(FullscreenMoreMenuEntry.DOWNLOAD, Icons.Outlined.FolderZip),
    SAVE_COVER(FullscreenMoreMenuEntry.SAVE_COVER, Icons.Outlined.Image),
    PLAYBACK_INFO(FullscreenMoreMenuEntry.PLAYBACK_INFO, Icons.Outlined.Info),
}

internal val fullscreenTopShortcutEntries = FullscreenTopShortcut.entries.map { it.entry }

internal const val PLAYER_QUALITY_PLACEMENT_TITLE = "画质位置"
internal const val PLAYER_SPEED_PLACEMENT_TITLE = "倍速位置"

internal val fullscreenBottomControlOptions = mapOf(
    FullscreenMoreMenuEntry.QUALITY to PlayerBottomControlOption(PLAYER_QUALITY_PLACEMENT_TITLE, showInMenuByDefault = true),
    FullscreenMoreMenuEntry.SPEED to PlayerBottomControlOption(PLAYER_SPEED_PLACEMENT_TITLE, showInMenuByDefault = false),
)

internal enum class PortraitMoreMenuEntry(override val id: String, override val title: String) : PlayerMenuEntry {
    CLEAN_SCREEN("clean_screen", "清屏播放"),
    SINGLE_TAP_ACTION("single_tap_action", "竖屏单击画面"),
    DETAILS("details", "视频详情"),
    PLAYER_SETTINGS("player_settings", "播放器设置"),
    DANMAKU_TOGGLE("danmaku_toggle", "弹幕开关"),
    SEND_DANMAKU("send_danmaku", "发弹幕"),
    DANMAKU_SETTINGS("danmaku_settings", "弹幕设置"),
    NOT_INTERESTED("not_interested", "不感兴趣"),
    DISLIKE("dislike", "点踩"),
    COIN("coin", "投币"),
    LIKE("like", "点赞"),
    FAVORITE("favorite", "收藏"),
    SHARE("share", "分享"),
    EPISODES("episodes", "选集"),
    PREVIOUS_EPISODE("previous_episode", "上一集"),
    NEXT_EPISODE("next_episode", "下一集"),
    SUBTITLES("subtitles", "字幕"),
    TRANSLATION("translation", "翻译"),
    ASPECT_RATIO("aspect_ratio", "画面比例"),
    CHAPTERS("chapters", "分段信息"),
    HEATMAP("heatmap", "高能进度条"),
    RELATED("related", "相关推荐"),
    AI_SUMMARY("ai_summary", "AI 总结"),
    LANDSCAPE("landscape", "横屏播放"),
    CAST("cast", "投屏"),
    PIP("pip", "画中画"),
    AUDIO_ONLY("audio_only", "听音频"),
    LOCK("lock", "锁定屏幕"),
    SCREENSHOT("screenshot", "截图"),
    SPONSOR_CONTRIBUTE("sponsor_contribute", "提交片段"),
    SPONSOR_ENABLE("sponsor_enable", "开启空降助手"),
    SPONSOR_SEGMENTS("sponsor_segments", "片段信息"),
    HOME("home", "返回首页"),
}

@androidx.compose.runtime.Composable
internal fun PlayerMenuEntry.localizedTitle(): String {
    val context = androidx.compose.ui.platform.LocalContext.current
    return when (this) {
        is FullscreenMoreMenuEntry -> localizedTitle(context)
        is PortraitMoreMenuEntry -> androidx.compose.ui.res.stringResource(
            when (this) {
                PortraitMoreMenuEntry.CLEAN_SCREEN -> com.android.purebilibili.R.string.w9v_entry_clean_screen
                PortraitMoreMenuEntry.SINGLE_TAP_ACTION -> com.android.purebilibili.R.string.pb_title_portrait_single_tap_action
                PortraitMoreMenuEntry.DETAILS -> com.android.purebilibili.R.string.w9v_entry_details
                PortraitMoreMenuEntry.PLAYER_SETTINGS -> com.android.purebilibili.R.string.w9v_entry_player_settings
                PortraitMoreMenuEntry.DANMAKU_TOGGLE -> com.android.purebilibili.R.string.w9v_entry_danmaku_toggle
                PortraitMoreMenuEntry.SEND_DANMAKU -> com.android.purebilibili.R.string.w9v_entry_send_danmaku
                PortraitMoreMenuEntry.DANMAKU_SETTINGS -> com.android.purebilibili.R.string.w9v_danmaku_settings_title
                PortraitMoreMenuEntry.NOT_INTERESTED -> com.android.purebilibili.R.string.vp_ov_not_interested
                PortraitMoreMenuEntry.DISLIKE -> com.android.purebilibili.R.string.w9v_dislike
                PortraitMoreMenuEntry.COIN -> com.android.purebilibili.R.string.w9v_coin
                PortraitMoreMenuEntry.LIKE -> com.android.purebilibili.R.string.w9v_like
                PortraitMoreMenuEntry.FAVORITE -> com.android.purebilibili.R.string.w9v_favorite
                PortraitMoreMenuEntry.SHARE -> com.android.purebilibili.R.string.w9v_share
                PortraitMoreMenuEntry.EPISODES -> com.android.purebilibili.R.string.w9v_episodes
                PortraitMoreMenuEntry.PREVIOUS_EPISODE -> com.android.purebilibili.R.string.w9v_entry_previous_episode
                PortraitMoreMenuEntry.NEXT_EPISODE -> com.android.purebilibili.R.string.w9v_entry_next_episode
                PortraitMoreMenuEntry.SUBTITLES -> com.android.purebilibili.R.string.w9v_entry_subtitles
                PortraitMoreMenuEntry.TRANSLATION -> com.android.purebilibili.R.string.w9v_entry_translation
                PortraitMoreMenuEntry.ASPECT_RATIO -> com.android.purebilibili.R.string.w9v_aspect_ratio
                PortraitMoreMenuEntry.CHAPTERS -> com.android.purebilibili.R.string.w9v_chapters_title
                PortraitMoreMenuEntry.HEATMAP -> com.android.purebilibili.R.string.w9v_entry_heatmap
                PortraitMoreMenuEntry.RELATED -> com.android.purebilibili.R.string.w9v_entry_related
                PortraitMoreMenuEntry.AI_SUMMARY -> com.android.purebilibili.R.string.w9v_entry_ai_summary
                PortraitMoreMenuEntry.LANDSCAPE -> com.android.purebilibili.R.string.w9v_entry_landscape
                PortraitMoreMenuEntry.CAST -> com.android.purebilibili.R.string.w9v_entry_cast
                PortraitMoreMenuEntry.PIP -> if (
                    LocalPlayerPipEntryAction.current == PlayerPipEntryAction.SystemPip
                ) {
                    com.android.purebilibili.R.string.w9v_entry_pip
                } else {
                    com.android.purebilibili.R.string.w9v_entry_mini_player
                }
                PortraitMoreMenuEntry.AUDIO_ONLY -> com.android.purebilibili.R.string.w9v_entry_audio_only
                PortraitMoreMenuEntry.LOCK -> com.android.purebilibili.R.string.w9v_entry_lock
                PortraitMoreMenuEntry.SCREENSHOT -> com.android.purebilibili.R.string.w9v_entry_screenshot
                PortraitMoreMenuEntry.SPONSOR_CONTRIBUTE -> com.android.purebilibili.R.string.w9v_entry_sponsor_contribute
                PortraitMoreMenuEntry.SPONSOR_ENABLE -> com.android.purebilibili.R.string.w9v_entry_sponsor_enable
                PortraitMoreMenuEntry.SPONSOR_SEGMENTS -> com.android.purebilibili.R.string.w9v_entry_sponsor_segments
                PortraitMoreMenuEntry.HOME -> com.android.purebilibili.R.string.w9v_home
            }
        )
        is com.android.purebilibili.feature.audio.screen.MusicMoreMenuEntry -> this.localizedMusicMenuTitle()
        else -> title
    }
}

@androidx.compose.runtime.Composable
internal fun FullscreenMoreMenuEntry.localizedTitle(
    context: android.content.Context = androidx.compose.ui.platform.LocalContext.current,
): String = when (this) {
    FullscreenMoreMenuEntry.NEARBY_HANDOFF -> context.getString(com.android.purebilibili.R.string.w9v_nearby_handoff_title)
    FullscreenMoreMenuEntry.WATCH_LATER -> context.getString(com.android.purebilibili.R.string.w9v_entry_watch_later)
    FullscreenMoreMenuEntry.NOTES -> context.getString(com.android.purebilibili.R.string.w9v_entry_notes)
    FullscreenMoreMenuEntry.DOWNLOAD -> context.getString(com.android.purebilibili.R.string.w9v_entry_download)
    FullscreenMoreMenuEntry.SAVE_COVER -> context.getString(com.android.purebilibili.R.string.w9v_entry_save_cover)
    FullscreenMoreMenuEntry.SLEEP_TIMER -> context.getString(com.android.purebilibili.R.string.w9v_entry_sleep_timer)
    FullscreenMoreMenuEntry.AB_LOOP -> context.getString(com.android.purebilibili.R.string.w9v_entry_ab_loop)
    FullscreenMoreMenuEntry.PLAY_URL -> context.getString(com.android.purebilibili.R.string.w9v_entry_play_url)
    FullscreenMoreMenuEntry.CHAPTERS -> playbackSettingTitle("playback.chapter_display_mode", context)
    FullscreenMoreMenuEntry.CENTER_PLAYBACK -> playbackSettingTitle("playback.show_center_playback_button", context)
    FullscreenMoreMenuEntry.RELOAD -> context.getString(com.android.purebilibili.R.string.w9v_entry_reload)
    FullscreenMoreMenuEntry.ENHANCEMENT -> context.getString(com.android.purebilibili.R.string.w9v_entry_enhancement)
    FullscreenMoreMenuEntry.VOLUME -> context.getString(com.android.purebilibili.R.string.w9v_entry_volume)
    FullscreenMoreMenuEntry.CDN -> context.getString(com.android.purebilibili.R.string.w9v_entry_cdn)
    FullscreenMoreMenuEntry.TRANSFORM -> context.getString(com.android.purebilibili.R.string.w9v_entry_transform)
    FullscreenMoreMenuEntry.QUALITY -> context.getString(com.android.purebilibili.R.string.w9v_entry_quality)
    FullscreenMoreMenuEntry.AUDIO_QUALITY -> context.getString(com.android.purebilibili.R.string.w9v_entry_audio_quality)
    FullscreenMoreMenuEntry.CODEC -> context.getString(com.android.purebilibili.R.string.w9v_entry_codec)
    FullscreenMoreMenuEntry.PLAYBACK_ORDER -> context.getString(com.android.purebilibili.R.string.w9v_entry_playback_order)
    FullscreenMoreMenuEntry.DANMAKU_LIST -> context.getString(com.android.purebilibili.R.string.w9v_danmaku_list_title)
    FullscreenMoreMenuEntry.DANMAKU_SETTINGS -> context.getString(com.android.purebilibili.R.string.w9v_danmaku_settings_title)
    FullscreenMoreMenuEntry.SUBTITLE_SETTINGS -> context.getString(com.android.purebilibili.R.string.w9v_entry_subtitle_settings)
    FullscreenMoreMenuEntry.LOAD_SUBTITLES -> context.getString(com.android.purebilibili.R.string.w9v_entry_load_subtitles)
    FullscreenMoreMenuEntry.SAVE_SUBTITLES -> context.getString(com.android.purebilibili.R.string.w9v_entry_save_subtitles)
    FullscreenMoreMenuEntry.PLAYBACK_INFO -> context.getString(com.android.purebilibili.R.string.w9v_entry_playback_info)
    FullscreenMoreMenuEntry.DIAGNOSTICS -> context.getString(com.android.purebilibili.R.string.w9v_entry_diagnostics)
    FullscreenMoreMenuEntry.REPORT -> context.getString(com.android.purebilibili.R.string.w9v_entry_report)
    FullscreenMoreMenuEntry.ACTION_COUNTS -> context.getString(com.android.purebilibili.R.string.w9v_entry_action_counts)
    FullscreenMoreMenuEntry.TOP_BAR_ITEMS -> context.getString(com.android.purebilibili.R.string.w9v_entry_top_bar_items)
    FullscreenMoreMenuEntry.ADVANCED -> context.getString(com.android.purebilibili.R.string.w9v_entry_advanced)
    FullscreenMoreMenuEntry.SPEED -> context.getString(com.android.purebilibili.R.string.w9v_entry_speed)
}
