package com.android.purebilibili.feature.settings

import android.content.Context
import com.android.purebilibili.R
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.feature.audio.library.displayTitle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.android.purebilibili.core.util.localizedString

internal const val COMMENT_BLOCK_SETTING_ID = "content.local_comment_block_enabled"
internal const val AI_REPLY_FILTER_SETTING_ID = "content.hide_ai_replies"
internal const val SUB_REPLY_STYLE_SETTING_ID = "playback.sub_reply_threaded_enabled"

internal data class PlaybackSettingItem(
    val settingId: String,
    val title: String,
    val page: SettingsRootCategory,
    val sectionKey: String,
    val observeValue: ((Context) -> Flow<String>)?,
    val aliases: List<String> = emptyList(),
    val target: SettingsSearchTarget = SettingsSearchTarget.PLAYBACK,
    val readState: ((SettingsUiState) -> String)? = null,
    val openCategory: Boolean = false,
)

// 目录包含本地化标题和读取函数。只缓存当前语言的元数据，选项值仍由各自的 Flow 提供。
private class SettingsDirectory {
    val playback = buildPlaybackSettingDirectory()
    val items = playback + additionalSettingsDirectory
    val byId = items.associateBy { it.settingId }
}

private val currentDirectory = LocalizedSettingsCache(::SettingsDirectory)

internal val playbackSettingDirectory: List<PlaybackSettingItem>
    get() = currentDirectory().playback

internal val settingsItemDirectory: List<PlaybackSettingItem>
    get() = currentDirectory().items

internal fun settingsItemById(settingId: String): PlaybackSettingItem? =
    currentDirectory().byId[settingId]

internal fun settingItemTitle(settingId: String): String =
    currentDirectory().byId.getValue(settingId).title

internal fun settingItemTitleOrNull(settingId: String, context: Context): String? =
    if (settingsItemById(settingId) != null) settingItemTitle(settingId, context) else null

internal fun settingItemTitle(settingId: String, context: Context): String = when (settingId) {
    COMMENT_BLOCK_SETTING_ID -> context.getString(R.string.comment_block_title)
    AI_REPLY_FILTER_SETTING_ID -> context.getString(R.string.ai_reply_filter_title)
    SUB_REPLY_STYLE_SETTING_ID -> context.getString(R.string.sub_reply_style_title)
    "navigation.phone_dock_placement" -> context.getString(R.string.navigation_dock_placement_title)
    "navigation.video_companion_enabled" -> context.getString(com.android.purebilibili.R.string.video_companion_title)
    "animation.card_transition_enabled" -> context.getString(com.android.purebilibili.R.string.animation_title_card_transition)
    CARD_TRANSITION_METHOD_SETTING_ID -> context.getString(R.string.animation_card_transition_method_title)
    CARD_TRANSITION_MOTION_SETTING_ID -> context.getString(R.string.animation_card_transition_motion_title)
    SETTINGS_ICON_GLYPHS_SETTING_ID -> context.getString(com.android.purebilibili.R.string.appearance_settings_icon_glyphs_title)
    PROGRESSIVE_BLUR_RENDERER_SETTING_ID -> context.getString(com.android.purebilibili.R.string.animation_progressive_renderer_title)
    GRID_CUSTOMIZATION_SETTING_ID -> context.getString(com.android.purebilibili.R.string.home_settings_grid_customization_title)
    GRID_SHARE_SETTING_ID -> context.getString(com.android.purebilibili.R.string.home_settings_grid_share_title)
    GRID_COMPACT_SETTING_ID -> context.getString(com.android.purebilibili.R.string.home_settings_grid_compact_title)
    GRID_WIDE_PORTRAIT_SETTING_ID -> context.getString(com.android.purebilibili.R.string.home_settings_grid_wide_portrait_title)
    "appearance.grid_column_count" -> context.getString(com.android.purebilibili.R.string.home_settings_grid_columns_title)
    "appearance.pinch_to_change_grid_columns_enabled" -> context.getString(com.android.purebilibili.R.string.home_settings_pinch_columns_title)
    "appearance.video_card_open_up_space" -> context.getString(R.string.appearance_card_open_up_space_title)
    "appearance.refresh_locator_button_visible" -> context.getString(R.string.appearance_refresh_locator_button_title)
    else -> playbackSettingTitleResMap[settingId]?.let(context::getString) ?: settingItemTitle(settingId)
}

private fun buildPlaybackSettingDirectory(): List<PlaybackSettingItem> = listOf(
    PlaybackSettingItem("playback.hw_decode", localizedString(R.string.pb_title_hw_decode, "优先硬件解码"), SettingsRootCategory.VIDEO_DECODER, SettingsSearchFocusIds.PLAYBACK_DECODER, null, aliases = listOf("启用硬件解码", "软解", "软件解码", "硬解")),
    PlaybackSettingItem("playback.remember_last_playback_speed", localizedString(R.string.pb_title_remember_last_playback_speed, "记住上次倍速"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager .getRememberLastPlaybackSpeed(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.long_press_speed_hint_hidden", localizedString(R.string.pb_title_long_press_speed_hint_hidden, "隐藏长按倍速提示"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager .getLongPressSpeedHintHidden(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.long_press_speed_hint_style", localizedString(R.string.pb_title_long_press_speed_hint_style, "长按倍速提示样式"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager.getLongPressSpeedHintStyle(context).map { it.label } }, aliases = listOf("圆环加速", "圆环", "圆环进度", "X 加速栏", "加速栏", "倍速提示样式", "胶囊", "经典胶囊")),
    PlaybackSettingItem("playback.long_press_speed_slide_adjust_enabled", localizedString(R.string.w9v_long_press_slide_prefix, "长按倍速滑动调节"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager.getLongPressSpeedSlideMode(context).map { it.label } }, aliases = listOf("长按倍速滑动换挡", "长按左右滑动调倍速", "长按上下滑动调倍速", "上下滑动调速", "滑动换挡", "倍速换挡", "无极调速", "无级调速")),
    PlaybackSettingItem("playback.long_press_speed_lock_enabled", localizedString(R.string.settings_search_topic_speed_lock, "长按锁倍速"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager.getLongPressSpeedLockEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("长按锁定倍速", "下滑锁倍速")),
    PlaybackSettingItem("playback.long_press_speed_lock_feedback_enabled", localizedString(R.string.w9v_speed_lock_toast_title, "倍速锁定与解锁气泡"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager.getLongPressSpeedLockFeedbackEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("锁定解锁气泡", "倍速锁定提示", "解锁提示", "白框")),
    PlaybackSettingItem("playback.two_finger_vertical_speed_enabled", localizedString(R.string.w10v_two_finger_v_speed, "双指上下调速"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager.getTwoFingerVerticalSpeedEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("双指调速", "双指倍速", "双指上下滑动调倍速")),
    PlaybackSettingItem("playback.two_finger_horizontal_speed_enabled", localizedString(R.string.w10v_two_finger_h_speed, "双指左右调速"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager.getTwoFingerHorizontalSpeedEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("双指调速", "双指倍速", "双指左右滑动调倍速")),
    PlaybackSettingItem("playback.stop_playback_on_exit", localizedString(R.string.pb_in_app_exit_title, "离开播放页（应用内）"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager.getPlaybackPreferencesSettings(context).map { prefs -> val behavior = resolveInAppExitBehavior(prefs.stopPlaybackOnExit, prefs.miniPlayerMode); localizedString(behavior.labelRes, behavior.label) } }, aliases = listOf("离开播放页后停止", "离开播放页后的方式", "返回首页停止", "退出停止播放", "应用内小窗", "小窗", "小窗模式", "后台音频播放")),
    PlaybackSettingItem("playback.background_playback_enabled", localizedString(R.string.pb_app_bg_title, "切到后台或锁屏"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager.getPlaybackPreferencesSettings(context).map { prefs -> val behavior = resolveAppBackgroundBehavior(prefs.backgroundPlaybackEnabled, prefs.miniPlayerMode); localizedString(behavior.labelRes, behavior.label) } }, aliases = listOf("后台播放", "软件后台播放", "锁屏播放", "后台播放与画中画", "系统画中画", "画中画", "PiP")),
    PlaybackSettingItem("playback.audio_focus_enabled", localizedString(R.string.pb_title_audio_focus_enabled, "播放时暂停其他应用的声音"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getAudioFocusEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.super_island_media_share_enabled", localizedString(R.string.pb_title_super_island_media_share_enabled, "小米超级岛拖拽分享"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager.getSuperIslandMediaShareEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("超级岛", "拖拽分享", "小米超级岛", "HyperOS", "miui.focus")),
    PlaybackSettingItem("playback.audio_now_playing_bar_enabled", localizedString(R.string.w9u_mini_group_now_playing_bar, "底部播放条"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getAudioNowPlayingBarEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("底部视频入口", "小横条")),
    PlaybackSettingItem("playback.return_home_from_video_chain", localizedString(R.string.pb_title_return_home_from_video_chain, "连续播放后返回首页"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.navigation.NavigationSettingsStore.getReturnHomeFromVideoChain(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("返回首页", "视频返回", "视频返回栈")),
    PlaybackSettingItem("playback.audio_now_playing_bar_opens_audio_mode", localizedString(R.string.pb_title_audio_now_playing_bar_opens_audio_mode, "点击底部播放条进入听视频"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getAudioNowPlayingBarOpensAudioMode(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("点底部视频入口听视频")),
    PlaybackSettingItem("playback.loudness_normalization_enabled", localizedString(R.string.settings_search_topic_loudness, "响度均衡"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getLoudnessNormalizationEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.sleep_timer_fade_out_enabled", localizedString(R.string.pb_title_sleep_timer_fade_out_enabled, "定时结束前渐弱淡出"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeOutEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("渐弱淡出", "定时淡出", "助眠淡出")),
    PlaybackSettingItem("playback.sleep_timer_fade_duration_sec", "渐弱淡出时长", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeDurationSec(context).map { localizedString(R.string.w16a_sec_spaced_fmt, "${it} 秒", it) } }, aliases = listOf("定时渐弱淡出时长", "淡出时长")),
    PlaybackSettingItem("playback.audio_spectrum_enabled", localizedString(R.string.w9u_music_menu_cover_motion, "封面律动"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getAudioSpectrumEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("音乐氛围", "音乐律动", "声音律动")),
    PlaybackSettingItem("playback.bluetooth_mono_audio_enabled", localizedString(R.string.w10v_mono_audio_title, "单耳模式（立体声合单声道）"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.player.PiliPlayerMenuStore.monoAudioEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("蓝牙耳机", "单耳", "单声道", "合单声道", "立体声")),
    PlaybackSettingItem("playback.bluetooth_safe_gain_enabled", localizedString(R.string.w10v_safe_gain_title, "切耳机防震耳保护"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothSafeGainEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("蓝牙耳机", "防震耳", "软件增益", "音量保护", "听力保护")),
    PlaybackSettingItem("playback.bluetooth_disconnect_rewind_enabled", localizedString(R.string.w10v_bt_rewind_title, "断连回退与淡入续播"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothDisconnectRewindEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("蓝牙断连", "回退续播", "淡入续播", "摘耳机", "蓝牙耳机")),
    PlaybackSettingItem("playback.bluetooth_headphone_hires_policy_enabled", localizedString(R.string.w10v_hires_headphone_title, "耳机优先高音质（外放省流）"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothHeadphoneHiResPolicyEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("蓝牙高音质", "Hi-Res", "外放省流", "分设备音质", "蓝牙耳机")),
    PlaybackSettingItem("playback.bluetooth_media_button_behavior", localizedString(R.string.w10v_headset_media_buttons, "耳机上下曲按键"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothMediaButtonBehavior(context).map { it.label } }, aliases = listOf("蓝牙按键", "耳机双击", "耳机三击", "快进15秒", "切歌按键")),
    PlaybackSettingItem("playback.startup_auto_play_enabled", localizedString(R.string.pb_title_startup_auto_play_enabled, "重新打开后继续播放"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getStartupAutoPlayEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.listen_video_auto_resume", localizedString(R.string.pb_title_listen_video_auto_resume, "进入听视频时自动续播"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getListenVideoAutoResume(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem(
        "playback.listen_video_visible_sections",
        "听歌页顶部分类",
        SettingsRootCategory.PLAYBACK_QUALITY,
        SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER,
        { context ->
            com.android.purebilibili.core.store.SettingsManager.getListenVideoHiddenSectionsRaw(context).map { raw ->
                val prefs = com.android.purebilibili.feature.audio.library.reconcileListenVideoSectionPreferences(raw, null)
                com.android.purebilibili.feature.audio.library.formatListenVideoVisibleSectionsSummary(context, prefs.visibleSections)
            }
        },
        aliases = listOf("听歌", "听视频", "顶部分类", "隐藏分类", "隐藏顶部分类", "本地歌曲", "播放列表", "专辑", "歌手"),
    ),
    PlaybackSettingItem(
        "playback.listen_video_default_section",
        "听歌页默认分类",
        SettingsRootCategory.PLAYBACK_QUALITY,
        SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER,
        { context ->
            com.android.purebilibili.core.store.SettingsManager.getPlaybackPreferencesSettings(context).map { settings ->
                val prefs = com.android.purebilibili.feature.audio.library.reconcileListenVideoSectionPreferences(
                    settings.listenVideoHiddenSectionsRaw,
                    settings.listenVideoDefaultSectionRaw,
                )
                prefs.defaultSection.displayTitle(context)
            }
        },
        aliases = listOf("听歌", "听视频", "默认分类", "默认进入本地", "本地歌曲", "默认标签"),
    ),
    PlaybackSettingItem("playback.pip_no_danmaku_enabled", localizedString(R.string.pb_title_pip_no_danmaku_enabled, "小窗中隐藏弹幕"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getPipNoDanmakuEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.audio_mode_auto_pip_enabled", localizedString(R.string.pb_title_audio_mode_auto_pip_enabled, "听视频离开时自动进入画中画"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getAudioModeAutoPipEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.player_diagnostic_logging_enabled", localizedString(R.string.pb_title_player_diagnostic_logging_enabled, "记录播放问题"), SettingsRootCategory.PLAYER_DIAGNOSTICS, SettingsSearchFocusIds.PLAYBACK_DEBUG, { context -> com.android.purebilibili.core.store.SettingsManager .getPlayerDiagnosticLoggingEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.dash_segment_requests_enabled", localizedString(R.string.pb_title_dash_segment_requests_enabled, "分段加载兼容模式（实验性）"), SettingsRootCategory.PLAYER_DIAGNOSTICS, SettingsSearchFocusIds.PLAYBACK_DEBUG, { context -> com.android.purebilibili.core.store.SettingsManager .getDashSegmentRequestsEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.quality_switch_failure_dialog_enabled", localizedString(R.string.pb_title_quality_switch_failure_dialog_enabled, "画质切换失败时提示"), SettingsRootCategory.PLAYER_DIAGNOSTICS, SettingsSearchFocusIds.PLAYBACK_DEBUG, { context -> com.android.purebilibili.core.store.SettingsManager .getQualitySwitchFailureDialogEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.quality_switch_failure_dialog_once_enabled", localizedString(R.string.pb_title_quality_switch_failure_dialog_once_enabled, "只提醒一次"), SettingsRootCategory.PLAYER_DIAGNOSTICS, SettingsSearchFocusIds.PLAYBACK_DEBUG, { context -> com.android.purebilibili.core.store.SettingsManager .getQualitySwitchFailureDialogOnceEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.resilient_video_buffer", localizedString(R.string.pb_title_resilient_video_buffer, "抗波动缓冲"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_NETWORK, { context -> com.android.purebilibili.core.store.SettingsManager.getResilientVideoBuffer(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("网络卡顿", "缓冲", "海外播放")),
    PlaybackSettingItem("playback.weak_network_degrade_prompt_enabled", localizedString(R.string.pb_title_weak_network_degrade_prompt_enabled, "弱网降画质提示"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_NETWORK, { context -> com.android.purebilibili.core.store.SettingsManager.getWeakNetworkDegradePromptEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("弱网提示", "弱网降级", "卡顿降画质", "缓冲提示")),
    PlaybackSettingItem("playback.auto_highest_quality_enabled", localizedString(R.string.pb_title_auto_highest_quality_enabled, "自动最高画质"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_NETWORK, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoHighestQuality(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.home_settings.low_quality_home_cover_in_data_saver", localizedString(R.string.pb_title_low_quality_home_cover_in_data_saver, "省流量时降低封面清晰度"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_DATA_SAVER, { context -> com.android.purebilibili.core.store.SettingsManager.getHomeSettings(context).map { if (it.lowQualityHomeCoverInDataSaver) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.bandwidth_limit_preset", localizedString(R.string.pb_title_bandwidth_limit_preset, "限制播放网络速率"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_DATA_SAVER, { context -> com.android.purebilibili.core.store.SettingsManager.getPlaybackBandwidthLimitPreset(context).map { it.label } }, aliases = listOf("播放限速", "网络限速", "视频限速", "速率限制", "省流量限速", "自适应限速")),
    PlaybackSettingItem("playback.bandwidth_limit_scope", localizedString(R.string.pb_title_bandwidth_limit_scope, "播放限速生效时机"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_DATA_SAVER, { context -> com.android.purebilibili.core.store.SettingsManager.getPlaybackBandwidthLimitScope(context).map { it.label } }, aliases = listOf("限速时机", "移动数据限速", "省流量联动")),
    PlaybackSettingItem("playback.media_cache_limit_mb", localizedString(R.string.pb_title_media_cache_limit_mb, "播放缓存上限"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_DATA_SAVER, { context -> com.android.purebilibili.core.store.SettingsManager.getPlaybackMediaCacheLimitPreset(context).map { it.label } }, aliases = listOf("媒体缓存", "播放缓存", "缓存复用", "视频缓存大小", "缓存容量")),
    PlaybackSettingItem("playback.click_to_play_enabled", localizedString(R.string.pb_title_click_to_play_enabled, "进入视频自动播放"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getClickToPlay(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.resume_playback_prompt_enabled", localizedString(R.string.pb_title_resume_playback_prompt_enabled, "继续播放提示"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getResumePlaybackPromptEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.show_continue_part_notice", localizedString(R.string.pb_title_show_continue_part_notice, "上次观看分P跳转提示"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getShowContinuePartNotice(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("显示继续播放分P提示", "定位分P", "定位分p", "上次看到", "第N P", "继续观看分P")),
    PlaybackSettingItem("playback.space_played_video_locate_prompt_enabled", localizedString(R.string.pb_title_space_played_video_locate_prompt_enabled, "UP 主主页观看定位"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getSpacePlayedVideoLocatePromptEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("刚刚看过", "上次观看", "定位投稿")),
    PlaybackSettingItem("playback.show_detail_related_videos", localizedString(R.string.pb_title_show_detail_related_videos, "显示视频详情页相关推荐"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION,
        { context -> com.android.purebilibili.core.store.SettingsManager.getShowDetailRelatedVideos(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } },
        aliases = listOf("关闭相关推荐", "隐藏相关推荐", "视频下方推荐")),
    PlaybackSettingItem("playback.next_watch_hint_enabled", localizedString(R.string.pb_title_next_watch_hint_enabled, "片尾下一集提示"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager.getEndScreenNextPromptMode(context).map { it.label } }, aliases = listOf("接下来观看卡片", "接下来观看", "片尾即将播放倒计时", "片尾推荐", "即将播放浮卡", "连播倒计时", "下一集", "片尾提示")),
    PlaybackSettingItem(
        "playback.completion_keepsake_prompt_enabled",
        localizedString(R.string.pb_title_completion_keepsake_prompt_enabled, "完结纪念弹窗"),
        SettingsRootCategory.PLAYBACK_QUALITY,
        SettingsSearchFocusIds.PLAYBACK_INTERACTION,
        { context -> com.android.purebilibili.core.store.SettingsManager.getCompletionKeepsakePromptEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } },
        aliases = listOf("完结短评", "完结撒花", "播完弹窗", "合集完结", "追番完结"),
    ),
    PlaybackSettingItem("playback.auto_play_enabled", localizedString(R.string.pb_title_auto_play_enabled, "分 P 和合集续播"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoPlay(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.external_playlist_auto_continue_enabled", localizedString(R.string.pb_title_external_playlist_auto_continue_enabled, "播放列表续播"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getExternalPlaylistAutoContinue(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.space_collection_continue_to_uploads_enabled", localizedString(R.string.pb_title_space_collection_continue_to_uploads_enabled, "合集播完后继续播放 UP 主投稿"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getSpaceCollectionContinueToUploads(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("合集结束继续播", "UP主投稿续播", "UP主列表")),
    PlaybackSettingItem("playback.danmaku_tap_interaction_enabled", localizedString(R.string.pb_title_danmaku_tap_interaction_enabled, "点击弹幕操作"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getDanmakuTapInteractionEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("弹幕快捷操作", "关闭弹幕点击")),
    PlaybackSettingItem("playback.hide_interactive_command_danmaku", localizedString(R.string.pb_title_hide_interactive_command_danmaku, "隐藏视频内互动提示"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getDanmakuHideInteractiveCommands(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.video_info_default_expanded", localizedString(R.string.pb_title_video_info_default_expanded, "默认展开视频简介"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoInfoDefaultExpanded(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.video_argue_msg_shown", localizedString(R.string.pb_title_video_argue_msg_shown, "显示视频警告/争议信息"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoArgueMsgShown(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.comment_ip_location_enabled", localizedString(R.string.settings_search_legacy_007_title, "IP归属地"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getCommentIpLocationEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.comment_picture_badge_enabled", localizedString(R.string.pb_title_comment_picture_badge_enabled, "评论图片右上角角标"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getCommentPictureBadgeEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("大会员专属", "评论图片角标", "评论发图角标", "右上角角标", "图片专属")),
    PlaybackSettingItem("playback.comment_sex_enabled", localizedString(R.string.pb_title_comment_sex_enabled, "显示性别"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getCommentSexEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("评论性别", "性别", "IP后面显示性别")),
    PlaybackSettingItem("playback.detailed_comment_time_enabled", localizedString(R.string.settings_search_legacy_008_title, "完整评论时间"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getDetailedCommentTimeEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.show_video_detail_comment_count", localizedString(R.string.pb_title_show_video_detail_comment_count, "视频详情显示评论数"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getShowVideoDetailCommentCount(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.video_ai_summary_entry_enabled", localizedString(R.string.pb_title_video_ai_summary_entry_enabled, "显示 AI 总结入口"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoAiSummaryEntryEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.video_detail_bgm_visible", localizedString(R.string.pb_title_video_detail_bgm_visible, "详情页显示 BGM"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getVideoDetailBgmVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("BGM", "背景音乐", "音乐标签", "隐藏 BGM", "视频 BGM")),
    PlaybackSettingItem("playback.video_note_enabled", localizedString(R.string.pb_title_video_note_enabled, "显示视频笔记"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoNoteEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.video_note_default_collapsed", localizedString(R.string.pb_title_video_note_default_collapsed, "默认折叠视频笔记"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoNoteDefaultCollapsed(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.double_tap_like", localizedString(R.string.pb_title_double_tap_like, "双击点赞"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, null),
    PlaybackSettingItem(
        settingId = "playback.like_feedback_banner_enabled",
        title = "显示点赞提示横条",
        page = SettingsRootCategory.COMMENTS_CONTENT,
        sectionKey = SettingsSearchFocusIds.PLAYBACK_COMMENTS,
        observeValue = { context ->
            com.android.purebilibili.core.store.SettingsManager
                .getLikeFeedbackBannerEnabled(context)
                .map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("已点赞", "点赞提示", "点赞横条", "底部横条", "已点赞横条", "取消点赞提示"),
    ),
    PlaybackSettingItem("playback.favorite_quick_save_default_folder", localizedString(R.string.pb_title_favorite_quick_save_default_folder, "点按收藏进默认收藏夹"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.FavoriteInteractionSettingsStore .getQuickSaveDefaultFolder(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.auto_skip_op_ed", localizedString(R.string.pb_title_auto_skip_op_ed, "自动跳过片头片尾"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, null),
    PlaybackSettingItem(
        settingId = COMMENT_BLOCK_SETTING_ID,
        title = localizedString(R.string.comment_block_title, "评论屏蔽"),
        page = SettingsRootCategory.COMMENTS_CONTENT,
        sectionKey = SettingsSearchFocusIds.PLAYBACK_COMMENTS,
        observeValue = null,
        aliases = listOf("评论屏蔽", "屏蔽评论", "评论作者", "评论昵称", "评论关键词", "评论 UID", "屏蔽@", "纯@", "多@", "屏蔽所有@", "mentions", "屏蔽纯表情评论", "表情屏蔽", "emotes", "按评论人等级屏蔽", "评论人等级", "发言人等级", "评论等级", "等级屏蔽", "lv0", "lv6", "level"),
    ),
    PlaybackSettingItem(
        settingId = AI_REPLY_FILTER_SETTING_ID,
        title = localizedString(R.string.ai_reply_filter_title, "AI 挂机评论过滤"),
        page = SettingsRootCategory.COMMENTS_CONTENT,
        sectionKey = SettingsSearchFocusIds.PLAYBACK_COMMENTS,
        observeValue = { context ->
            ContentFilterRules.observeSettings(context).map { rules ->
                context.getString(if (rules.hideAiReplies) R.string.ai_reply_filter_on else R.string.ai_reply_filter_off)
            }
        },
        aliases = listOf("大肥鱼", "AI 评论", "挂机评论", "评论过滤", "评论白名单", "双引擎", "本地模型", "ONNX"),
    ),
    PlaybackSettingItem(
        settingId = SUB_REPLY_STYLE_SETTING_ID,
        title = localizedString(R.string.sub_reply_style_title, "楼中楼样式"),
        page = SettingsRootCategory.COMMENTS_CONTENT,
        sectionKey = SettingsSearchFocusIds.PLAYBACK_COMMENTS,
        observeValue = { context ->
            SettingsManager.getSubReplyThreadedEnabled(context).map { threaded ->
                context.getString(if (threaded) R.string.sub_reply_style_tree else R.string.sub_reply_style_classic)
            }
        },
        aliases = listOf("楼中楼树状显示", "YouTube", "B站经典", "评论树", "嵌套回复", "回复连线", "折叠分支"),
    ),
    PlaybackSettingItem("playback.sub_reply_loaded_count_enabled", localizedString(R.string.pb_title_sub_reply_loaded_count_enabled, "显示已加载回复数"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getSubReplyLoadedCountEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.comment_fraud_detection_enabled", localizedString(R.string.pb_title_comment_fraud_detection_enabled, "评论发送检测"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getCommentFraudDetectionEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.comment_avatar_push_enabled", localizedString(R.string.pb_title_comment_avatar_push_enabled, "评论头像推挤"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getCommentAvatarPushEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.sub_reply_preview_likes_enabled", localizedString(R.string.pb_title_sub_reply_preview_likes_enabled, "楼中楼预览点赞数"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getSubReplyPreviewLikesEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.comment_member_decorations_enabled", localizedString(R.string.pb_title_comment_member_decorations_enabled, "评论区个性装扮"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getCommentMemberDecorationsEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.comment_hide_search_keywords", localizedString(R.string.pb_title_comment_hide_search_keywords, "隐藏评论区搜索词"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getCommentHideSearchKeywords(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("评论搜索词", "评论区蓝字", "蓝色搜索", "关键词搜索", "隐藏搜索关键词")),
    PlaybackSettingItem("playback.image_preview_long_press_save_enabled", localizedString(R.string.pb_title_image_preview_long_press_save_enabled, "图片长按操作"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getImagePreviewLongPressSaveEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.image_preview3d_page_enabled", localizedString(R.string.preview_title_image_page, "图片立体翻页"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getImagePreview3dPageEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.video_detail_chrome_scroll_hide_enabled", localizedString(R.string.pb_title_video_detail_chrome_scroll_hide_enabled, "浏览评论时收起排序栏"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoDetailChromeScrollHideEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.pause_on_player_collapse_enabled", localizedString(R.string.pb_title_pause_on_player_collapse_enabled, "缩小后自动暂停"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getPauseOnPlayerCollapseEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.portrait_swipe_to_fullscreen_enabled", localizedString(R.string.pb_title_portrait_swipe_to_fullscreen_enabled, "竖屏上滑进入全屏"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getPortraitSwipeToFullscreenEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem(
        "playback.portrait_single_tap_action",
        localizedString(R.string.pb_title_portrait_single_tap_action, "竖屏单击画面"),
        SettingsRootCategory.FULLSCREEN_GESTURE,
        SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
        { context -> com.android.purebilibili.core.store.SettingsManager.getPortraitSingleTapAction(context).map { it.label } },
        aliases = listOf("竖屏单击", "单击隐藏", "单击暂停", "双击暂停", "显隐控制栏", "收起控制栏"),
    ),
    PlaybackSettingItem("playback.video_page_story", localizedString(R.string.pb_video_page_story, "视频页刷视频入口"),
        SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
        { context -> com.android.purebilibili.core.store.SettingsManager.getVideoPageStoryEnabled(context).map {
            if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭")
        } }, aliases = listOf("关闭刷视频", "隐藏竖屏按钮", "单视频全屏")),
    PlaybackSettingItem("playback.direct_portrait_story_entry", localizedString(R.string.pb_title_direct_portrait_story_entry, "点竖屏视频直接全屏"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoPortraitFullscreen(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.portrait_only_vertical_recommendations", localizedString(R.string.pb_title_portrait_only_vertical_recommendations, "刷视频时只推荐竖屏（测试）"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getPortraitOnlyVerticalRecommendations(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.launch_to_portrait_feed_on_startup", localizedString(R.string.pb_title_launch_to_portrait_feed_on_startup, "打开应用直接刷视频"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getLaunchToPortraitFeedOnStartup(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.center_swipe_to_fullscreen_enabled", localizedString(R.string.pb_title_center_swipe_to_fullscreen_enabled, "中部滑动切换全屏"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getCenterSwipeToFullscreenEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.slide_volume_brightness_enabled", localizedString(R.string.pb_title_slide_volume_brightness_enabled, "滑动调亮度和音量"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getSlideVolumeBrightnessEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.set_system_brightness_enabled", localizedString(R.string.pb_title_set_system_brightness_enabled, "调节系统亮度"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getSetSystemBrightnessEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem(
        "playback.volume_gesture_max_percent",
        localizedString(R.string.w20_pb_vol_cap_title, "单次滑动音量上限"),
        SettingsRootCategory.FULLSCREEN_GESTURE,
        SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
        { context ->
            com.android.purebilibili.core.store.SettingsManager.getVolumeGestureMaxPercent(context).map {
                if (it >= 100) localizedString(R.string.w20_pb_vol_cap_unlimited, "不限制") else "$it%"
            }
        },
        aliases = listOf("音量上限", "防误触音量", "防炸耳", "手势音量限制", "volume cap"),
    ),
    PlaybackSettingItem(
        "playback.volume_gesture_dark_cap_enabled",
        localizedString(R.string.w20_pb_vol_cap_dark_enable_title, "深色模式独立音量上限"),
        SettingsRootCategory.FULLSCREEN_GESTURE,
        SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
        { context ->
            com.android.purebilibili.core.store.SettingsManager.getVolumeGestureDarkCapEnabled(context).map {
                if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭")
            }
        },
        aliases = listOf("夜间音量上限", "深色音量上限"),
    ),
    PlaybackSettingItem(
        "playback.volume_gesture_dark_max_percent",
        localizedString(R.string.w20_pb_vol_cap_dark_val_title, "深色模式音量上限"),
        SettingsRootCategory.FULLSCREEN_GESTURE,
        SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
        { context ->
            com.android.purebilibili.core.store.SettingsManager.getVolumeGestureDarkMaxPercent(context).map {
                if (it >= 100) localizedString(R.string.w20_pb_vol_cap_unlimited, "不限制") else "$it%"
            }
        },
        aliases = listOf("夜间音量", "深色模式防炸耳"),
    ),
    PlaybackSettingItem("playback.fullscreen_swipe_seek_enabled", localizedString(R.string.pb_title_fullscreen_swipe_seek_enabled, "固定秒数滑动调进度"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getFullscreenSwipeSeekEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("横屏滑动调进度", "横屏精细调进度")),
    PlaybackSettingItem("playback.swipe_seek_seconds", "滑动跳转秒数", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getSwipeSeekSeconds(context).map { localizedString(R.string.w16a_sec_compact_fmt, "${it}秒", it) } }),
    PlaybackSettingItem("playback.auto_rotate_enabled", localizedString(R.string.pb_title_auto_rotate_enabled, "自动横竖屏切换"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoRotateEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.landscape_hold_enabled", localizedString(R.string.pb_title_landscape_hold_enabled, "横屏保持"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getLandscapeHoldEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.horizontal_adaptation_enabled", localizedString(R.string.pb_title_horizontal_adaptation_enabled, "横屏适配"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getHorizontalAdaptationEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.landscape_back_shows_comments", localizedString(R.string.pb_title_landscape_back_shows_comments, "横屏返回先看评论"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getLandscapeBackShowsComments(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.player_control_visibility.show_cast_button", localizedString(R.string.pb_title_show_cast_button, "显示投屏按钮"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getPlayerControlVisibilitySettings(context).map { if (it.showCastButton) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.player_control_visibility.show_follow_button", localizedString(R.string.pb_title_show_follow_button, "显示关注按钮"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getPlayerControlVisibilitySettings(context).map { if (it.showFollowButton) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.player_control_visibility.show_phone_theater_button", localizedString(R.string.pb_title_show_phone_theater_button, "显示影院模式按钮"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getPlayerControlVisibilitySettings(context).map { if (it.showPhoneTheaterButton) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("影院模式", "隐藏影院模式", "影院模式图标")),
    PlaybackSettingItem("playback.player_control_visibility.compact_player_chrome", localizedString(R.string.pb_title_compact_player_chrome, "精简播放按钮"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getPlayerControlVisibilitySettings(context).map { if (it.compactPlayerChrome) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.fullscreen_gesture_reverse", localizedString(R.string.pb_title_fullscreen_gesture_reverse, "全屏手势反向"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getFullscreenGestureReverse(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.video_ambient_settings.enabled", localizedString(R.string.settings_search_topic_ambient_light, "动态环境光"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getVideoAmbientSettings(context).map { if (it.enabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem(
        "playback.hdr_softening_enabled",
        localizedString(R.string.pb_title_hdr_softening_enabled, "HDR 观感柔化与弹幕压亮"),
        SettingsRootCategory.FULLSCREEN_GESTURE,
        SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
        { context -> com.android.purebilibili.core.store.SettingsManager.getHdrSofteningEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } },
        aliases = listOf("HDR", "杜比视界", "HDR柔化", "高光", "弹幕亮度", "压亮", "刺眼", "峰值亮度"),
    ),
    PlaybackSettingItem("playback.immersive_video_page_status_bar", localizedString(R.string.pb_title_immersive_video_page_status_bar, "状态栏背景模糊"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getHideVideoPageStatusBar(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.portrait_letterbox_ambient_haze", localizedString(R.string.pb_title_portrait_letterbox_ambient_haze, "竖屏上下环境光"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getPortraitLetterboxAmbientHaze(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.auto_enter_fullscreen", localizedString(R.string.pb_title_auto_enter_fullscreen, "自动进入全屏"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoEnterFullscreen(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.auto_exit_fullscreen_mode", localizedString(R.string.pb_title_auto_exit_fullscreen_mode, "自动退出全屏"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoExitFullscreenMode(context).map { if (it != com.android.purebilibili.core.store.AutoExitFullscreenMode.OFF) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.show_center_playback_button", localizedString(R.string.pb_title_show_center_playback_button, "中央播放/暂停按钮"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.player.PlayerSettingsStore.getHideCenterPlayback(context).map { if (it) localizedString(R.string.w15_off, "关闭") else localizedString(R.string.vp_ov_enable, "开启") } }, aliases = listOf("中央暂停", "中央播放", "左下角播放按钮")),
    PlaybackSettingItem("playback.show_fullscreen_lock_button", localizedString(R.string.pb_title_show_fullscreen_lock_button, "全屏显示锁定按钮"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getShowFullscreenLockButton(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.show_fullscreen_screenshot_button", localizedString(R.string.pb_title_show_fullscreen_screenshot_button, "全屏显示截图按钮"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getShowFullscreenScreenshotButton(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.app_gesture_screenshot_enabled", localizedString(R.string.pb_title_app_gesture_screenshot_enabled, "应用内截图"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getAppGestureScreenshotEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.app_screenshot_watermark_enabled", localizedString(R.string.pb_title_app_screenshot_watermark_enabled, "应用内截图灵动岛水印"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getAppScreenshotWatermarkEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("灵动岛水印", "顶部胶囊", "截图品牌标识", "应用内截图水印", "BiliPai 水印", "截图水印")),
    PlaybackSettingItem("playback.global_screenshot_share_overlay_enabled", localizedString(R.string.pb_title_global_screenshot_share_overlay_enabled, "截屏水印分享浮层"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getGlobalScreenshotShareOverlayEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("截屏浮层", "截图水印", "顶部水印", "客户端水印", "系统截屏")),
    PlaybackSettingItem("playback.show_fullscreen_battery_level", localizedString(R.string.pb_title_show_fullscreen_battery_level, "全屏显示电量"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getShowFullscreenBatteryLevel(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.show_online_count", localizedString(R.string.pb_title_show_online_count, "视频页观看人数"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getShowOnlineCount(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.show_fullscreen_time", localizedString(R.string.pb_title_show_fullscreen_time, "全屏显示时间"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getShowFullscreenTime(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.fullscreen_action_counts", com.android.purebilibili.core.store.FullscreenActionCountSettings.TITLE, SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.FullscreenActionCountSettings.getVisibleCounts(context).map { counts -> counts.joinToString("、") { it.title }.ifEmpty { localizedString(R.string.w16a_all_off, "全部关闭") } } }, aliases = listOf("横屏互动数量", "竖屏互动数量", "横屏点赞数", "横屏评论数", "横屏收藏数", "竖屏点赞数", "竖屏评论数", "竖屏收藏数", "数量角标")),
    PlaybackSettingItem("playback.show_fullscreen_action_items", localizedString(R.string.pb_title_show_fullscreen_action_items, "全屏显示互动按钮"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getShowFullscreenActionItems(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem(
        "playback.chapter_bar_position", localizedString(R.string.pb_title_chapter_bar_position, "横屏章节位置"),
        SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
        { context -> com.android.purebilibili.core.store.SettingsManager.getChapterBarPosition(context).map { it.label } },
        aliases = listOf("章节条位置", "章节分段条", "Chapter bar position"),
    ),
    PlaybackSettingItem("playback.chapter_display_mode", localizedString(R.string.pb_title_chapter_display_mode, "章节显示方式"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getChapterDisplayMode(context).map { it.label } }),
    PlaybackSettingItem("playback.progress_peak_danmaku_enabled", localizedString(R.string.pb_title_progress_peak_danmaku_enabled, "进度条显示弹幕热度"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getProgressPeakDanmakuEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }),
    PlaybackSettingItem("playback.progress_fine_scrubbing_enabled", localizedString(R.string.pb_title_progress_fine_scrubbing_enabled, "进度条上滑精准时间轴"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getProgressFineScrubbingEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("精准时间轴", "时间轴胶片", "缩略图胶片带", "精细拖动", "Fine Scrubbing")),
    PlaybackSettingItem("playback.progress_snap_and_origin_cancel_enabled", localizedString(R.string.pb_title_progress_snap_and_origin_cancel_enabled, "进度条磁吸与回原点取消"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getProgressSnapAndOriginCancelEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("章节磁吸", "高能磁吸", "回原点取消", "拖回取消")),
    PlaybackSettingItem("playback.progress_relative_drag_enabled", localizedString(R.string.pb_title_progress_relative_drag_enabled, "进度条相对位移拖动"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getProgressRelativeDragEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("位移拖动", "相对拖动", "单手拖动", "单手进度条", "不跳点拖动", "Relative Scrubbing")),
    PlaybackSettingItem("playback.double_tap_jump_ahead_enabled", localizedString(R.string.pb_title_double_tap_jump_ahead_enabled, "快进高能空降建议"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getDoubleTapJumpAheadEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("Jump Ahead", "跳到高能", "空降高能", "双击高能建议")),
    PlaybackSettingItem("playback.fullscreen_swipe_up_more_enabled", localizedString(R.string.pb_title_fullscreen_swipe_up_more_enabled, "全屏上滑推荐抽屉"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getFullscreenSwipeUpMoreEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("横屏上滑推荐", "全屏推荐条", "更多视频抽屉")),
    PlaybackSettingItem("playback.pinch_zoom_snap_and_badge_enabled", localizedString(R.string.pb_title_pinch_zoom_snap_and_badge_enabled, "双指缩放铺满吸附与倍率提示"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getPinchZoomSnapAndBadgeEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("双指铺满", "捏合缩放吸附", "倍率胶囊", "缩放还原")),
    PlaybackSettingItem("playback.two_finger_chapter_skip_enabled", localizedString(R.string.pb_title_two_finger_chapter_skip_enabled, "双指双击切换章节"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getTwoFingerChapterSkipEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("下一章", "上一章", "章节快跳", "双指双击")),
    PlaybackSettingItem("playback.portrait_swipe_down_minimize_enabled", localizedString(R.string.pb_title_portrait_swipe_down_minimize_enabled, "竖屏播放器下拉收起"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getPortraitSwipeDownMinimizeEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("下拉最小化", "下拉收起小窗", "下滑返回")),
    PlaybackSettingItem("playback.collection_swipe_switch_enabled", localizedString(R.string.pb_title_collection_swipe_switch_enabled, "上下滑动切换合集/分P"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getCollectionSwipeSwitchEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("合集上下滑", "分P上下滑", "滑动切集", "滑动切换分P", "全屏滑切合集")),
)

internal fun playbackSettingTitle(settingId: String): String =
    playbackSettingDirectory.first { it.settingId == settingId }.title

internal fun playbackSettingTitle(settingId: String, context: Context): String =
    playbackSettingTitleResMap[settingId]?.let(context::getString) ?: playbackSettingTitle(settingId)

private val playbackSettingTitleResMap: Map<String, Int> = mapOf(
    "playback.app_gesture_screenshot_enabled" to R.string.pb_title_app_gesture_screenshot_enabled,
    "playback.app_screenshot_capture_mode" to R.string.pb_title_app_screenshot_capture_mode,
    "playback.app_screenshot_gesture_mode" to R.string.pb_title_app_screenshot_gesture_mode,
    "playback.app_screenshot_watermark_enabled" to R.string.pb_title_app_screenshot_watermark_enabled,
    "playback.audio_focus_enabled" to R.string.pb_title_audio_focus_enabled,
    "playback.audio_mode_auto_pip_enabled" to R.string.pb_title_audio_mode_auto_pip_enabled,
    "playback.audio_now_playing_bar_delete_button" to R.string.pb_title_audio_now_playing_bar_delete_button,
    "playback.audio_now_playing_bar_enabled" to R.string.pb_title_audio_now_playing_bar_enabled,
    "playback.audio_now_playing_bar_immersive_enabled" to R.string.pb_title_audio_now_playing_bar_immersive_enabled,
    "playback.audio_now_playing_bar_opens_audio_mode" to R.string.pb_title_audio_now_playing_bar_opens_audio_mode,
    "playback.audio_spectrum_enabled" to R.string.pb_title_audio_spectrum_enabled,
    "playback.auto_enter_fullscreen" to R.string.pb_title_auto_enter_fullscreen,
    "playback.auto_exit_fullscreen_mode" to R.string.pb_title_auto_exit_fullscreen_mode,
    "playback.auto_highest_quality_enabled" to R.string.pb_title_auto_highest_quality_enabled,
    "playback.auto_play_enabled" to R.string.pb_title_auto_play_enabled,
    "playback.auto_rotate_enabled" to R.string.pb_title_auto_rotate_enabled,
    "playback.auto_skip_op_ed" to R.string.pb_title_auto_skip_op_ed,
    "playback.background_playback_enabled" to R.string.pb_app_bg_title,
    "playback.bluetooth_disconnect_rewind_enabled" to R.string.pb_title_bluetooth_disconnect_rewind_enabled,
    "playback.bluetooth_headphone_hires_policy_enabled" to R.string.pb_title_bluetooth_headphone_hires_policy_enabled,
    "playback.bluetooth_media_button_behavior" to R.string.pb_title_bluetooth_media_button_behavior,
    "playback.bluetooth_mono_audio_enabled" to R.string.pb_title_bluetooth_mono_audio_enabled,
    "playback.bluetooth_safe_gain_enabled" to R.string.pb_title_bluetooth_safe_gain_enabled,
    "playback.bottom_progress_behavior" to R.string.pb_title_bottom_progress_behavior,
    "playback.center_swipe_to_fullscreen_enabled" to R.string.pb_title_center_swipe_to_fullscreen_enabled,
    "playback.chapter_bar_position" to R.string.pb_title_chapter_bar_position,
    "playback.chapter_display_mode" to R.string.pb_title_chapter_display_mode,
    "playback.click_to_play_enabled" to R.string.pb_title_click_to_play_enabled,
    "playback.comment_avatar_push_enabled" to R.string.pb_title_comment_avatar_push_enabled,
    "playback.comment_collapsed_reply_preview_limit" to R.string.pb_title_comment_collapsed_reply_preview_limit,
    "playback.comment_fraud_detection_enabled" to R.string.pb_title_comment_fraud_detection_enabled,
    "playback.comment_hide_search_keywords" to R.string.pb_title_comment_hide_search_keywords,
    "playback.comment_ip_location_enabled" to R.string.pb_title_comment_ip_location_enabled,
    "playback.comment_picture_badge_enabled" to R.string.pb_title_comment_picture_badge_enabled,
    "playback.comment_member_decorations_enabled" to R.string.pb_title_comment_member_decorations_enabled,
    "playback.comment_sex_enabled" to R.string.pb_title_comment_sex_enabled,
    "playback.completion_keepsake_prompt_enabled" to R.string.pb_title_completion_keepsake_prompt_enabled,
    "playback.danmaku_tap_interaction_enabled" to R.string.pb_title_danmaku_tap_interaction_enabled,
    "playback.dash_segment_requests_enabled" to R.string.pb_title_dash_segment_requests_enabled,
    "playback.data_saver_mode" to R.string.pb_title_data_saver_mode,
    "playback.bandwidth_limit_preset" to R.string.pb_title_bandwidth_limit_preset,
    "playback.bandwidth_limit_scope" to R.string.pb_title_bandwidth_limit_scope,
    "playback.media_cache_limit_mb" to R.string.pb_title_media_cache_limit_mb,
    "playback.default_audio_quality" to R.string.pb_title_default_audio_quality,
    "playback.detailed_comment_time_enabled" to R.string.pb_title_detailed_comment_time_enabled,
    "playback.video_page_story" to R.string.pb_video_page_story,
    "playback.direct_portrait_story_entry" to R.string.pb_title_direct_portrait_story_entry,
    "playback.double_tap_jump_ahead_enabled" to R.string.pb_title_double_tap_jump_ahead_enabled,
    "playback.double_tap_like" to R.string.pb_title_double_tap_like,
    "playback.external_playlist_auto_continue_enabled" to R.string.pb_title_external_playlist_auto_continue_enabled,
    "playback.favorite_quick_save_default_folder" to R.string.pb_title_favorite_quick_save_default_folder,
    "playback.fullscreen_aspect_ratio" to R.string.pb_title_fullscreen_aspect_ratio,
    "playback.fullscreen_gesture_reverse" to R.string.pb_title_fullscreen_gesture_reverse,
    "playback.fullscreen_mode" to R.string.pb_title_fullscreen_mode,
    "playback.fullscreen_swipe_seek_enabled" to R.string.pb_title_fullscreen_swipe_seek_enabled,
    "playback.fullscreen_swipe_up_more_enabled" to R.string.pb_title_fullscreen_swipe_up_more_enabled,
    "playback.global_screenshot_share_overlay_enabled" to R.string.pb_title_global_screenshot_share_overlay_enabled,
    "playback.hide_interactive_command_danmaku" to R.string.pb_title_hide_interactive_command_danmaku,
    "playback.home_settings.low_quality_home_cover_in_data_saver" to R.string.pb_title_low_quality_home_cover_in_data_saver,
    "playback.horizontal_adaptation_enabled" to R.string.pb_title_horizontal_adaptation_enabled,
    "playback.hw_decode" to R.string.pb_title_hw_decode,
    "playback.image_preview3d_page_enabled" to R.string.pb_title_image_preview3d_page_enabled,
    "playback.image_preview_long_press_save_enabled" to R.string.pb_title_image_preview_long_press_save_enabled,
    "playback.immersive_video_page_status_bar" to R.string.pb_title_immersive_video_page_status_bar,
    "playback.landscape_back_shows_comments" to R.string.pb_title_landscape_back_shows_comments,
    "playback.landscape_hold_enabled" to R.string.pb_title_landscape_hold_enabled,
    "playback.launch_to_portrait_feed_on_startup" to R.string.pb_title_launch_to_portrait_feed_on_startup,
    "playback.long_press_speed_hint_hidden" to R.string.pb_title_long_press_speed_hint_hidden,
    "playback.long_press_speed_hint_style" to R.string.pb_title_long_press_speed_hint_style,
    "playback.long_press_speed_lock_enabled" to R.string.pb_title_long_press_speed_lock_enabled,
    "playback.long_press_speed_lock_feedback_enabled" to R.string.pb_title_long_press_speed_lock_feedback_enabled,
    "playback.long_press_speed_slide_adjust_enabled" to R.string.pb_title_long_press_speed_slide_adjust_enabled,
    "playback.loudness_normalization_enabled" to R.string.pb_title_loudness_normalization_enabled,
    "playback.mini_player_mode" to R.string.pb_title_mini_player_mode,
    "playback.mobile_quality" to R.string.pb_title_mobile_quality,
    "playback.music_lyrics_ui_style" to R.string.pb_title_music_lyrics_ui_style,
    "playback.music_player_ui_style" to R.string.pb_title_music_player_ui_style,
    "playback.next_watch_hint_enabled" to R.string.pb_title_next_watch_hint_enabled,
    "playback.pause_on_player_collapse_enabled" to R.string.pb_title_pause_on_player_collapse_enabled,
    "playback.pinch_zoom_snap_and_badge_enabled" to R.string.pb_title_pinch_zoom_snap_and_badge_enabled,
    "playback.pip_no_danmaku_enabled" to R.string.pb_title_pip_no_danmaku_enabled,
    "playback.playback_cdn_preference" to R.string.pb_title_playback_cdn_preference,
    "playback.playback_completion_behavior" to R.string.pb_title_playback_completion_behavior,
    "playback.player_control_visibility.compact_player_chrome" to R.string.pb_title_compact_player_chrome,
    "playback.player_control_visibility.show_cast_button" to R.string.pb_title_show_cast_button,
    "playback.player_control_visibility.show_follow_button" to R.string.pb_title_show_follow_button,
    "playback.player_control_visibility.show_phone_theater_button" to R.string.pb_title_show_phone_theater_button,
    "playback.player_diagnostic_logging_enabled" to R.string.pb_title_player_diagnostic_logging_enabled,
    "playback.player_insight_mode" to R.string.pb_title_player_insight_mode,
    "playback.portrait_letterbox_ambient_haze" to R.string.pb_title_portrait_letterbox_ambient_haze,
    "playback.portrait_only_vertical_recommendations" to R.string.pb_title_portrait_only_vertical_recommendations,
    "playback.portrait_player_collapse_mode" to R.string.pb_title_portrait_player_collapse_mode,
    "playback.portrait_swipe_down_minimize_enabled" to R.string.pb_title_portrait_swipe_down_minimize_enabled,
    "playback.collection_swipe_switch_enabled" to R.string.pb_title_collection_swipe_switch_enabled,
    "playback.portrait_swipe_to_fullscreen_enabled" to R.string.pb_title_portrait_swipe_to_fullscreen_enabled,
    "playback.portrait_single_tap_action" to R.string.pb_title_portrait_single_tap_action,
    "playback.progress_fine_scrubbing_enabled" to R.string.pb_title_progress_fine_scrubbing_enabled,
    "playback.progress_peak_danmaku_enabled" to R.string.pb_title_progress_peak_danmaku_enabled,
    "playback.progress_relative_drag_enabled" to R.string.pb_title_progress_relative_drag_enabled,
    "playback.progress_snap_and_origin_cancel_enabled" to R.string.pb_title_progress_snap_and_origin_cancel_enabled,
    "playback.quality_switch_failure_dialog_enabled" to R.string.pb_title_quality_switch_failure_dialog_enabled,
    "playback.quality_switch_failure_dialog_once_enabled" to R.string.pb_title_quality_switch_failure_dialog_once_enabled,
    "playback.remember_last_playback_speed" to R.string.pb_title_remember_last_playback_speed,
    "playback.resilient_video_buffer" to R.string.pb_title_resilient_video_buffer,
    "playback.resume_playback_prompt_enabled" to R.string.pb_title_resume_playback_prompt_enabled,
    "playback.return_home_from_video_chain" to R.string.pb_title_return_home_from_video_chain,
    "playback.seek_backward_seconds" to R.string.pb_title_seek_backward_seconds,
    "playback.seek_forward_seconds" to R.string.pb_title_seek_forward_seconds,
    "playback.set_system_brightness_enabled" to R.string.pb_title_set_system_brightness_enabled,
    "playback.volume_gesture_max_percent" to R.string.w20_pb_vol_cap_title,
    "playback.volume_gesture_dark_cap_enabled" to R.string.w20_pb_vol_cap_dark_enable_title,
    "playback.volume_gesture_dark_max_percent" to R.string.w20_pb_vol_cap_dark_val_title,
    "playback.show_center_playback_button" to R.string.pb_title_show_center_playback_button,
    "playback.show_continue_part_notice" to R.string.pb_title_show_continue_part_notice,
    "playback.show_detail_related_videos" to R.string.pb_title_show_detail_related_videos,
    "playback.show_fullscreen_action_items" to R.string.pb_title_show_fullscreen_action_items,
    "playback.show_fullscreen_battery_level" to R.string.pb_title_show_fullscreen_battery_level,
    "playback.show_fullscreen_lock_button" to R.string.pb_title_show_fullscreen_lock_button,
    "playback.show_fullscreen_screenshot_button" to R.string.pb_title_show_fullscreen_screenshot_button,
    "playback.show_fullscreen_time" to R.string.pb_title_show_fullscreen_time,
    "playback.show_online_count" to R.string.pb_title_show_online_count,
    "playback.show_video_detail_comment_count" to R.string.pb_title_show_video_detail_comment_count,
    "playback.sleep_timer_fade_duration_sec" to R.string.pb_title_sleep_timer_fade_duration_sec,
    "playback.sleep_timer_fade_out_enabled" to R.string.pb_title_sleep_timer_fade_out_enabled,
    "playback.slide_volume_brightness_enabled" to R.string.pb_title_slide_volume_brightness_enabled,
    "playback.space_collection_continue_to_uploads_enabled" to R.string.pb_title_space_collection_continue_to_uploads_enabled,
    "playback.space_played_video_locate_prompt_enabled" to R.string.pb_title_space_played_video_locate_prompt_enabled,
    "playback.startup_auto_play_enabled" to R.string.pb_title_startup_auto_play_enabled,
    "playback.listen_video_auto_resume" to R.string.pb_title_listen_video_auto_resume,
    "playback.stop_playback_on_exit" to R.string.pb_in_app_exit_title,
    "playback.sub_reply_loaded_count_enabled" to R.string.pb_title_sub_reply_loaded_count_enabled,
    "playback.sub_reply_preview_likes_enabled" to R.string.pb_title_sub_reply_preview_likes_enabled,
    "playback.subtitle_appearance" to R.string.pb_title_subtitle_appearance,
    "playback.subtitle_auto_preference" to R.string.pb_title_subtitle_auto_preference,
    "playback.super_island_media_share_enabled" to R.string.pb_title_super_island_media_share_enabled,
    "playback.swipe_seek_seconds" to R.string.pb_title_swipe_seek_seconds,
    "playback.tablet_comment_panel_width_preset" to R.string.pb_title_tablet_comment_panel_width_preset,
    "playback.tablet_secondary_danmaku_actions_enabled" to R.string.pb_title_tablet_secondary_danmaku_actions_enabled,
    "playback.tablet_secondary_default_tab" to R.string.pb_title_tablet_secondary_default_tab,
    "playback.two_finger_chapter_skip_enabled" to R.string.pb_title_two_finger_chapter_skip_enabled,
    "playback.two_finger_horizontal_speed_enabled" to R.string.pb_title_two_finger_horizontal_speed_enabled,
    "playback.two_finger_vertical_speed_enabled" to R.string.pb_title_two_finger_vertical_speed_enabled,
    "playback.video_ai_summary_entry_enabled" to R.string.pb_title_video_ai_summary_entry_enabled,
    "playback.video_ambient_settings.enabled" to R.string.pb_title_video_ambient_settings_enabled,
    "playback.hdr_softening_enabled" to R.string.pb_title_hdr_softening_enabled,
    "playback.video_ambient_settings.power_saving" to R.string.pb_title_video_ambient_settings_power_saving,
    "playback.video_ambient_settings.strength" to R.string.pb_title_video_ambient_settings_strength,
    "playback.video_argue_msg_shown" to R.string.pb_title_video_argue_msg_shown,
    "playback.video_codec_preference" to R.string.pb_title_video_codec_preference,
    "playback.video_detail_bgm_visible" to R.string.pb_title_video_detail_bgm_visible,
    "playback.video_detail_chrome_scroll_hide_enabled" to R.string.pb_title_video_detail_chrome_scroll_hide_enabled,
    "playback.video_info_default_expanded" to R.string.pb_title_video_info_default_expanded,
    "playback.video_note_default_collapsed" to R.string.pb_title_video_note_default_collapsed,
    "playback.video_note_enabled" to R.string.pb_title_video_note_enabled,
    "playback.video_second_codec_preference" to R.string.pb_title_video_second_codec_preference,
    "playback.video_tag_size_preset" to R.string.pb_title_video_tag_size_preset,
    "playback.weak_network_degrade_prompt_enabled" to R.string.pb_title_weak_network_degrade_prompt_enabled,
    "playback.wifi_quality" to R.string.pb_title_wifi_quality,
)

internal fun playbackSettingStateValue(settingId: String, state: SettingsUiState): String = when (settingId) {
    "playback.hw_decode" -> if (state.hwDecode) localizedString(R.string.w16a_hw_priority, "硬件优先") else localizedString(R.string.w16a_sw_priority, "软件优先")
    "playback.double_tap_like" -> if (state.doubleTapLike) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭")
    "playback.auto_skip_op_ed" -> if (state.autoSkipOpEd) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭")
    else -> ""
}
