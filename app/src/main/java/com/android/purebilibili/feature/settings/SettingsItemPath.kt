package com.android.purebilibili.feature.settings
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal fun settingItemPath(item: PlaybackSettingItem): String {
    val owner = when (item.page) {
        SettingsRootCategory.VIDEO_DECODER,
        SettingsRootCategory.COMMENTS_CONTENT,
        SettingsRootCategory.FULLSCREEN_GESTURE -> SettingsRootCategory.PLAYBACK_QUALITY.title
        SettingsRootCategory.PLAYER_DIAGNOSTICS -> SettingsRootCategory.SYSTEM_ABOUT.title
        else -> item.page.title
    }
    val page = when {
        item.page == SettingsRootCategory.PLAYER_DIAGNOSTICS -> localizedString(R.string.settings_section_developer, "问题排查")
        item.target == SettingsSearchTarget.PLAYBACK -> localizedString(R.string.w10v_playback_settings, "播放设置")
        else -> null
    }
    val key = settingsFocusKey(item.settingId, item.sectionKey, section = item.sectionKey)
    val section = settingsDetailFor(key)?.let { localizedString(it.title, it.fallback) } ?: when (key) {
        SettingsSearchFocusIds.PLAYBACK_DECODER -> localizedString(R.string.pb_page_decoder, "视频解码")
        SettingsSearchFocusIds.PLAYBACK_SPEED -> localizedString(R.string.pb_section_speed, "播放速度")
        SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER -> localizedString(R.string.pb_section_mini_bg, "小窗与后台")
        SettingsSearchFocusIds.PLAYBACK_NETWORK -> localizedString(R.string.pb_section_network_quality, "网络与画质")
        SettingsSearchFocusIds.PLAYBACK_DATA_SAVER -> localizedString(R.string.pb_jump_data_saver, "省流量")
        SettingsSearchFocusIds.PLAYBACK_DEBUG -> localizedString(R.string.settings_group_player, "播放器")
        SettingsSearchFocusIds.PLAYBACK_INTERACTION -> localizedString(R.string.pb_jump_interaction, "字幕与连播")
        SettingsSearchFocusIds.PLAYBACK_COMMENTS -> localizedString(R.string.pb_jump_comments, "互动与评论")
        SettingsSearchFocusIds.PLAYBACK_FULLSCREEN -> localizedString(R.string.pb_page_fullscreen, "全屏与手势")
        "appearance_display_mode" -> localizedString(R.string.appearance_section_interface_effects, "界面与效果")
        "navigation_behavior" -> localizedString(R.string.nav_section_behavior, "导航行为")
        "navigation_top_tabs" -> localizedString(R.string.nav_section_top_tabs, "顶部标签")
        "navigation_tablet" -> localizedString(R.string.nav_section_tablet, "平板导航")
        com.android.purebilibili.core.performance.PERFORMANCE_CAPTURE_SECTION -> com.android.purebilibili.core.performance.PERFORMANCE_CAPTURE_SECTION_TITLE
        "custom_push_options" -> settingsDestinationCopy(SettingsSearchTarget.CUSTOM_PUSH).title
        "notification_live_updates" -> localizedString(R.string.live_update_settings_section, "实时活动胶囊")
        "diagnostics_options" -> localizedString(R.string.settings_group_app_logs, "应用日志")
        "help_options" -> if (item.settingId == "help.easter_egg_enabled") localizedString(R.string.about_group_usage_feedback, "使用与反馈") else localizedString(R.string.plug_bpx_update, "更新")
        else -> null
    }
    return listOfNotNull(localizedString(R.string.settings_title, "设置"), owner, page, section).distinct().joinToString(" / ")
}
