package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.store.*
import com.android.purebilibili.feature.screenshot.AppScreenshotCaptureMode
import com.android.purebilibili.feature.screenshot.AppScreenshotGestureMode
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

// State-dependent descriptions use every supported state so search doesn't depend on a toggle.
private fun dynamicDescriptions() = mapOf(
    "playback.video_page_story" to localizedString(R.string.pb_video_page_story_desc, "关闭后隐藏“竖屏”按钮，上滑全屏只看当前视频。启动刷视频不受影响。"),
    "playback.listen_video_auto_resume" to localizedString(R.string.pb_listen_video_auto_resume_desc, "应用启动后首次进入听视频时，自动播放上次的曲目。关闭后停留在列表，可自行选曲。"),
    "playback.listen_video_visible_sections" to "隐藏听歌页不需要的顶部分类（播放列表、专辑、歌手、本地），至少保留一个分类。",
    "playback.listen_video_default_section" to "设置进入底部听歌页时默认展示的分类，仅从当前可见分类中选择。",
    "content.focus_viewing_hide_stats" to localizedString(R.string.w16b_cd_focus_watch_sub, "隐藏互动数字"),
    "appearance.theme_role_overrides.enabled" to listOf(
        resolveAdvancedPaletteSubtitle(com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3),
        resolveAdvancedPaletteSubtitle(com.android.purebilibili.core.theme.AppUiStyle.MIUIX),
    ).joinToString("；"),
    "navigation.visibility_mode" to SettingsManager.BottomBarVisibilityMode.entries.joinToString("；") { it.description },
    "notification.enabled" to localizedString(R.string.w16a_ddesc_bg_msg, "应用关闭后定期检查新消息；未登录时不检查。请先开启通知权限；系统通知或通知渠道已关闭"),
    "playback.video_codec_preference" to localizedString(R.string.w16a_ddesc_codec, "兼容设备最多，其他编码无法播放时优先尝试；画质与流量更平衡，多数新设备推荐；更节省流量，但需要较新的设备支持"),
    "playback.stop_playback_on_exit" to InAppExitBehavior.entries.joinToString("；") {
        localizedString(it.descriptionRes, it.description)
    },
    "playback.background_playback_enabled" to AppBackgroundBehavior.entries.joinToString("；") {
        localizedString(it.descriptionRes, it.description)
    },
    "playback.video_second_codec_preference" to localizedString(R.string.w16a_ddesc_codec, "兼容设备最多，其他编码无法播放时优先尝试；画质与流量更平衡，多数新设备推荐；更节省流量，但需要较新的设备支持"),
    "playback.data_saver_mode" to SettingsManager.DataSaverMode.entries.joinToString("；") { it.description },
    "playback.subtitle_auto_preference" to localizedString(R.string.w16a_ddesc_sub, "默认关闭字幕；自动开启可用字幕；自动启用一条非 AI 字幕；静音时可自动启用 AI 字幕；只开启中文字幕（含 AI 中文），没有中文字幕时不开启"),
    "playback.portrait_player_collapse_mode" to listOf(
        localizedString(R.string.pb_collapse_portrait, "竖屏、方形及 4:3"),
        localizedString(R.string.pb_collapse_landscape, "16:9 及更宽画面"),
        localizedString(R.string.pb_collapse_both_hint, "上滑简介或评论时，较高画面缩至 16:9，宽屏画面直接收起。手动暂停后上滑可收至播放栏"),
        localizedString(R.string.pb_collapse_hint, "上滑简介或评论时，较高画面缩至 16:9。手动暂停后上滑可收至播放栏"),
        localizedString(R.string.pb_collapse_paused_hint, "仅在视频暂停后，上滑简介或评论才会收起画面"),
    ).plus(PlayerCollapseRule.entries.map { it.label }).joinToString("；"),
    "playback.auto_rotate_enabled" to localizedString(R.string.w16a_ddesc_rot, "跟随设备方向旋转播放页，并保留平板/展开态折叠屏分栏布局；跟随设备方向自动进入/退出全屏，不受系统旋转锁影响"),
    "playback.horizontal_adaptation_enabled" to localizedString(R.string.w16a_ddesc_ls_adapt, "横屏时使用大屏布局，适合平板和折叠屏；主要适用于平板和折叠屏"),
    "playback.fullscreen_mode" to FullscreenMode.entries.joinToString("；") { it.description } + localizedString(R.string.w16a_ddesc_ls_hold_suf, "；自动横竖屏仅旋转播放页，手动全屏时使用此方向；已开启自动横竖屏，将跟随设备方向自动进退全屏"),
    "playback.fullscreen_aspect_ratio" to FullscreenAspectRatio.entries.joinToString("；") { it.description },
    "playback.auto_exit_fullscreen_mode" to AutoExitFullscreenMode.entries.joinToString("；") { it.subtitle },
    "playback.app_screenshot_gesture_mode" to AppScreenshotGestureMode.entries.joinToString("；") { it.description },
    "playback.app_screenshot_capture_mode" to AppScreenshotCaptureMode.entries.joinToString("；") { it.description },
    "playback.bottom_progress_behavior" to BottomProgressBehavior.entries.joinToString("；") { it.description },
    "help.auto_check_update_enabled" to listOf(true, false).joinToString("；") { resolveAutoCheckUpdateSubtitle(it) },
    "help.github_mirror_enabled" to listOf(true, false).joinToString("；") { resolveGithubMirrorEnabledSubtitle(it) },
    // 副标题来自字符串资源或运行时插值,静态索引扫描不到,这里按状态手工登记
    "animation.page_transition_style" to localizedString(R.string.w16a_ddesc_page_anim, "选择普通页面进入与返回的动画样式"),
    "animation.back_preview_progress" to localizedString(R.string.w16a_ddesc_miuix_peek, "页面切换动画选择 Miuix 时，可调整滑动返回的预览幅度"),
    "animation.back_exit_direction" to localizedString(R.string.w16a_ddesc_scale_dir, "页面切换动画选择缩放时，可调整返回方向"),
    "animation.blur_intensity" to localizedString(R.string.w16a_ddesc_blur_int, "开启顶部栏磨砂、顶栏渐进模糊或底栏磨砂后，可调整模糊强度"),
    "appearance.back_to_top_button_enabled" to localizedString(R.string.w16a_ddesc_scroll_top, "已保存按钮位置，长按可拖动；在长页面显示回顶按钮"),
    "appearance.home_publish_time_visible" to localizedString(R.string.w16a_ddesc_pub_time, "发布时间显示在首页视频卡片上；隐藏发布时间，卡片信息更紧凑"),
    "notification.resident_enabled" to localizedString(R.string.w16a_ddesc_keep_alive, "保持应用后台运行以更及时地收到通知；会增加耗电，系统仍可能终止；需要先开启后台消息通知和可用的通知权限"),
    "notification.live_updates_enabled" to localizedString(R.string.live_update_settings_master_desc, "在状态栏胶囊与锁屏卡片中实时展示进度、倒计时与快捷操作"),
    "notification.live_updates_permission" to localizedString(R.string.live_update_settings_permission_denied, "未开启晋升权限，点击前往系统设置允许"),
    "notification.live_updates_download_clip" to localizedString(R.string.live_update_settings_download_desc, "展示离线缓存分段进度、速率、剪辑导出状态及暂停取消按钮"),
    "notification.live_updates_cast" to localizedString(R.string.live_update_settings_cast_desc, "在状态栏与锁屏直接暂停、快进 15 秒或断开投屏"),
    "notification.live_updates_sleep_timer" to localizedString(R.string.live_update_settings_sleep_desc, "实时刷新倒计时或播完本集停，锁屏支持一键 +15 分续时"),
    "notification.live_updates_live_reserve" to localizedString(R.string.live_update_settings_reserve_desc, "已预约直播临近开播时在胶囊展示紧凑倒计时"),
    "notification.live_updates_preview" to localizedString(R.string.live_update_settings_preview_desc, "发送一条 15 秒多段进度演示胶囊，测试当前系统的状态栏与锁屏效果"),
)

private class SearchDescriptions {
    val fixed = settingsStaticDescriptionIndex
    val variants = dynamicDescriptions()
}

private val currentDescriptions = LocalizedSettingsCache(::SearchDescriptions)

internal fun settingSearchDescription(settingId: String): String {
    val descriptions = currentDescriptions()
    return listOfNotNull(descriptions.fixed[settingId], descriptions.variants[settingId]).joinToString("；")
}
