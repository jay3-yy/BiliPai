package com.android.purebilibili.feature.settings

import android.content.Context
import com.android.purebilibili.R
import com.android.purebilibili.core.store.ContentFilterRules
import com.android.purebilibili.core.store.SettingsManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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

internal val settingsItemDirectory: List<PlaybackSettingItem>
    get() = playbackSettingDirectory + additionalSettingsDirectory

internal fun settingItemTitle(settingId: String): String =
    settingsItemDirectory.first { it.settingId == settingId }.title

internal fun settingItemTitle(settingId: String, context: Context): String = when (settingId) {
    AI_REPLY_FILTER_SETTING_ID -> context.getString(R.string.ai_reply_filter_title)
    SUB_REPLY_STYLE_SETTING_ID -> context.getString(R.string.sub_reply_style_title)
    "navigation.phone_dock_placement" -> context.getString(R.string.navigation_dock_placement_title)
    "navigation.video_companion_enabled" -> context.getString(com.android.purebilibili.R.string.video_companion_title)
    "animation.card_transition_enabled" -> context.getString(com.android.purebilibili.R.string.animation_title_card_transition)
    CARD_TRANSITION_METHOD_SETTING_ID -> context.getString(R.string.animation_card_transition_method_title)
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
    else -> settingItemTitle(settingId)
}

internal val playbackSettingDirectory = listOf(
    PlaybackSettingItem("playback.hw_decode", "优先硬件解码", SettingsRootCategory.VIDEO_DECODER, SettingsSearchFocusIds.PLAYBACK_DECODER, null, aliases = listOf("启用硬件解码", "软解", "软件解码", "硬解")),
    PlaybackSettingItem("playback.remember_last_playback_speed", "记住上次倍速", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager .getRememberLastPlaybackSpeed(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.long_press_speed_hint_hidden", "隐藏长按倍速提示", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager .getLongPressSpeedHintHidden(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.long_press_speed_slide_adjust_enabled", "长按倍速滑动调节", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager.getLongPressSpeedSlideMode(context).map { it.label } }, aliases = listOf("长按倍速滑动换挡", "长按左右滑动调倍速", "滑动换挡", "倍速换挡", "无极调速", "无级调速")),
    PlaybackSettingItem("playback.long_press_speed_lock_enabled", "长按锁倍速", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager.getLongPressSpeedLockEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("长按锁定倍速", "下滑锁倍速")),
    PlaybackSettingItem("playback.long_press_speed_lock_feedback_enabled", "倍速锁定与解锁气泡", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager.getLongPressSpeedLockFeedbackEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("锁定解锁气泡", "倍速锁定提示", "解锁提示", "白框")),
    PlaybackSettingItem("playback.two_finger_vertical_speed_enabled", "双指上下调速", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_SPEED, { context -> com.android.purebilibili.core.store.SettingsManager.getTwoFingerVerticalSpeedEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("双指调速", "双指倍速")),
    PlaybackSettingItem("playback.stop_playback_on_exit", "离开播放页后停止", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getStopPlaybackOnExit(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.background_playback_enabled", "后台播放", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getBackgroundPlaybackEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.audio_focus_enabled", "播放时暂停其他应用的声音", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getAudioFocusEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.super_island_media_share_enabled", "小米超级岛拖拽分享", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager.getSuperIslandMediaShareEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("超级岛", "拖拽分享", "小米超级岛", "HyperOS", "miui.focus")),
    PlaybackSettingItem("playback.audio_now_playing_bar_enabled", "底部播放条", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getAudioNowPlayingBarEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("底部视频入口", "小横条")),
    PlaybackSettingItem("playback.return_home_from_video_chain", "连续播放后返回首页", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.navigation.NavigationSettingsStore.getReturnHomeFromVideoChain(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("返回首页", "视频返回", "视频返回栈")),
    PlaybackSettingItem("playback.audio_now_playing_bar_opens_audio_mode", "点击底部播放条进入听视频", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getAudioNowPlayingBarOpensAudioMode(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("点底部视频入口听视频")),
    PlaybackSettingItem("playback.audio_now_playing_bar_delete_button", "底部播放条关闭按钮", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager.getAudioNowPlayingBarDeleteButton(context).map { if (it) "显示" else "隐藏" } }, aliases = listOf("小横条删除按钮", "听视频删除", "关闭小横条")),
    PlaybackSettingItem("playback.audio_now_playing_bar_immersive_enabled", "底部播放条自动隐藏标题", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getAudioNowPlayingBarImmersiveEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("听视频时自动隐藏标题", "标题横条")),
    PlaybackSettingItem("playback.loudness_normalization_enabled", "响度均衡", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getLoudnessNormalizationEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.sleep_timer_fade_out_enabled", "定时结束前渐弱淡出", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeOutEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("渐弱淡出", "定时淡出", "助眠淡出")),
    PlaybackSettingItem("playback.sleep_timer_fade_duration_sec", "渐弱淡出时长", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager.getSleepTimerFadeDurationSec(context).map { "${it} 秒" } }, aliases = listOf("定时渐弱淡出时长", "淡出时长")),
    PlaybackSettingItem("playback.audio_spectrum_enabled", "封面律动", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getAudioSpectrumEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("音乐氛围", "音乐律动", "声音律动")),
    PlaybackSettingItem("playback.bluetooth_mono_audio_enabled", "单耳模式（立体声合单声道）", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.player.PiliPlayerMenuStore.monoAudioEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("蓝牙耳机", "单耳", "单声道", "合单声道", "立体声")),
    PlaybackSettingItem("playback.bluetooth_safe_gain_enabled", "切耳机防震耳保护", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothSafeGainEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("蓝牙耳机", "防震耳", "软件增益", "音量保护", "听力保护")),
    PlaybackSettingItem("playback.bluetooth_disconnect_rewind_enabled", "断连回退与淡入续播", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothDisconnectRewindEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("蓝牙断连", "回退续播", "淡入续播", "摘耳机", "蓝牙耳机")),
    PlaybackSettingItem("playback.bluetooth_headphone_hires_policy_enabled", "耳机优先高音质（外放省流）", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothHeadphoneHiResPolicyEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("蓝牙高音质", "Hi-Res", "外放省流", "分设备音质", "蓝牙耳机")),
    PlaybackSettingItem("playback.bluetooth_media_button_behavior", "耳机上下曲按键", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.player.PiliPlayerMenuStore.bluetoothMediaButtonBehavior(context).map { it.label } }, aliases = listOf("蓝牙按键", "耳机双击", "耳机三击", "快进15秒", "切歌按键")),
    PlaybackSettingItem("playback.startup_auto_play_enabled", "重新打开后继续播放", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getStartupAutoPlayEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.pip_no_danmaku_enabled", "小窗中隐藏弹幕", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getPipNoDanmakuEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.audio_mode_auto_pip_enabled", "听视频离开时自动进入画中画", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getAudioModeAutoPipEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.player_diagnostic_logging_enabled", "记录播放问题", SettingsRootCategory.PLAYER_DIAGNOSTICS, SettingsSearchFocusIds.PLAYBACK_DEBUG, { context -> com.android.purebilibili.core.store.SettingsManager .getPlayerDiagnosticLoggingEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.dash_segment_requests_enabled", "分段加载兼容模式（实验性）", SettingsRootCategory.PLAYER_DIAGNOSTICS, SettingsSearchFocusIds.PLAYBACK_DEBUG, { context -> com.android.purebilibili.core.store.SettingsManager .getDashSegmentRequestsEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.quality_switch_failure_dialog_enabled", "画质切换失败时提示", SettingsRootCategory.PLAYER_DIAGNOSTICS, SettingsSearchFocusIds.PLAYBACK_DEBUG, { context -> com.android.purebilibili.core.store.SettingsManager .getQualitySwitchFailureDialogEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.quality_switch_failure_dialog_once_enabled", "只提醒一次", SettingsRootCategory.PLAYER_DIAGNOSTICS, SettingsSearchFocusIds.PLAYBACK_DEBUG, { context -> com.android.purebilibili.core.store.SettingsManager .getQualitySwitchFailureDialogOnceEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.directed_traffic_enabled", "B站定向流量支持", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_NETWORK, { context -> com.android.purebilibili.core.store.SettingsManager .getBiliDirectedTrafficEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.resilient_video_buffer", "抗波动缓冲", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_NETWORK, { context -> com.android.purebilibili.core.store.SettingsManager.getResilientVideoBuffer(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("网络卡顿", "缓冲", "海外播放")),
    PlaybackSettingItem("playback.weak_network_degrade_prompt_enabled", "弱网降画质提示", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_NETWORK, { context -> com.android.purebilibili.core.store.SettingsManager.getWeakNetworkDegradePromptEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("弱网提示", "弱网降级", "卡顿降画质", "缓冲提示")),
    PlaybackSettingItem("playback.auto_highest_quality_enabled", "自动最高画质", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_NETWORK, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoHighestQuality(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.home_settings.low_quality_home_cover_in_data_saver", "省流量时降低首页封面清晰度", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_DATA_SAVER, { context -> com.android.purebilibili.core.store.SettingsManager.getHomeSettings(context).map { if (it.lowQualityHomeCoverInDataSaver) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.click_to_play_enabled", "进入视频自动播放", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getClickToPlay(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.resume_playback_prompt_enabled", "继续播放提示", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getResumePlaybackPromptEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.show_continue_part_notice", "上次观看分P跳转提示", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getShowContinuePartNotice(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("显示继续播放分P提示", "定位分P", "定位分p", "上次看到", "第N P", "继续观看分P")),
    PlaybackSettingItem("playback.space_played_video_locate_prompt_enabled", "UP 主主页观看定位", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getSpacePlayedVideoLocatePromptEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("刚刚看过", "上次观看", "定位投稿")),
    PlaybackSettingItem("playback.show_detail_related_videos", "显示视频详情页相关推荐", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION,
        { context -> com.android.purebilibili.core.store.SettingsManager.getShowDetailRelatedVideos(context).map { if (it) "开启" else "关闭" } },
        aliases = listOf("关闭相关推荐", "隐藏相关推荐", "视频下方推荐")),
    PlaybackSettingItem("playback.next_watch_hint_enabled", "片尾下一集提示", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager.getEndScreenNextPromptMode(context).map { it.label } }, aliases = listOf("接下来观看卡片", "接下来观看", "片尾即将播放倒计时", "片尾推荐", "即将播放浮卡", "连播倒计时", "下一集", "片尾提示")),
    PlaybackSettingItem(
        "playback.completion_keepsake_prompt_enabled",
        "完结纪念弹窗",
        SettingsRootCategory.PLAYBACK_QUALITY,
        SettingsSearchFocusIds.PLAYBACK_INTERACTION,
        { context -> com.android.purebilibili.core.store.SettingsManager.getCompletionKeepsakePromptEnabled(context).map { if (it) "开启" else "关闭" } },
        aliases = listOf("完结短评", "完结撒花", "播完弹窗", "合集完结", "追番完结"),
    ),
    PlaybackSettingItem("playback.auto_play_enabled", "分 P 和合集续播", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoPlay(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.external_playlist_auto_continue_enabled", "播放列表续播", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getExternalPlaylistAutoContinue(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.space_collection_continue_to_uploads_enabled", "合集播完后继续播放 UP 主投稿", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getSpaceCollectionContinueToUploads(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("合集结束继续播", "UP主投稿续播", "UP主列表")),
    PlaybackSettingItem("playback.danmaku_tap_interaction_enabled", "点击弹幕操作", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getDanmakuTapInteractionEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("弹幕快捷操作", "关闭弹幕点击")),
    PlaybackSettingItem("playback.hide_interactive_command_danmaku", "隐藏视频内互动提示", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getDanmakuHideInteractiveCommands(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.video_info_default_expanded", "默认展开视频简介", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoInfoDefaultExpanded(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.video_argue_msg_shown", "显示视频警告/争议信息", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoArgueMsgShown(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.comment_ip_location_enabled", "IP归属地", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getCommentIpLocationEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.comment_sex_enabled", "显示性别", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getCommentSexEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("评论性别", "性别", "IP后面显示性别")),
    PlaybackSettingItem("playback.detailed_comment_time_enabled", "完整评论时间", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getDetailedCommentTimeEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.show_video_detail_comment_count", "视频详情显示评论数", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getShowVideoDetailCommentCount(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.video_ai_summary_entry_enabled", "显示 AI 总结入口", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoAiSummaryEntryEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.video_detail_bgm_visible", "详情页显示 BGM", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getVideoDetailBgmVisible(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("BGM", "背景音乐", "音乐标签", "隐藏 BGM", "视频 BGM")),
    PlaybackSettingItem("playback.video_note_enabled", "显示视频笔记", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoNoteEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.video_note_default_collapsed", "默认折叠视频笔记", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoNoteDefaultCollapsed(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.double_tap_like", "双击点赞", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, null),
    PlaybackSettingItem("playback.favorite_quick_save_default_folder", "点按收藏进默认收藏夹", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.FavoriteInteractionSettingsStore .getQuickSaveDefaultFolder(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.auto_skip_op_ed", "自动跳过片头片尾", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, null),
    PlaybackSettingItem(
        settingId = AI_REPLY_FILTER_SETTING_ID,
        title = "AI 挂机评论过滤",
        page = SettingsRootCategory.COMMENTS_CONTENT,
        sectionKey = SettingsSearchFocusIds.PLAYBACK_COMMENTS,
        observeValue = { context ->
            ContentFilterRules.observeSettings(context).map { rules ->
                context.getString(if (rules.hideAiReplies) R.string.ai_reply_filter_on else R.string.ai_reply_filter_off)
            }
        },
        aliases = listOf("大肥鱼", "AI 评论", "挂机评论", "评论过滤", "评论白名单"),
    ),
    PlaybackSettingItem(
        settingId = SUB_REPLY_STYLE_SETTING_ID,
        title = "楼中楼样式",
        page = SettingsRootCategory.COMMENTS_CONTENT,
        sectionKey = SettingsSearchFocusIds.PLAYBACK_COMMENTS,
        observeValue = { context ->
            SettingsManager.getSubReplyThreadedEnabled(context).map { threaded ->
                context.getString(if (threaded) R.string.sub_reply_style_tree else R.string.sub_reply_style_classic)
            }
        },
        aliases = listOf("楼中楼树状显示", "YouTube", "B站经典", "评论树", "嵌套回复", "回复连线", "折叠分支"),
    ),
    PlaybackSettingItem("playback.sub_reply_loaded_count_enabled", "显示已加载回复数", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getSubReplyLoadedCountEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.comment_fraud_detection_enabled", "评论发送检测", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getCommentFraudDetectionEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.comment_avatar_push_enabled", "评论头像推挤", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getCommentAvatarPushEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.sub_reply_preview_likes_enabled", "楼中楼预览点赞数", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getSubReplyPreviewLikesEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.comment_member_decorations_enabled", "评论区个性装扮", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getCommentMemberDecorationsEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.comment_hide_search_keywords", "隐藏评论区搜索词", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager.getCommentHideSearchKeywords(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("评论搜索词", "评论区蓝字", "蓝色搜索", "关键词搜索", "隐藏搜索关键词")),
    PlaybackSettingItem("playback.image_preview_long_press_save_enabled", "图片长按操作", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getImagePreviewLongPressSaveEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.image_preview3d_page_enabled", "图片立体翻页", SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getImagePreview3dPageEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.video_detail_chrome_scroll_hide_enabled", "浏览评论时收起排序栏", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoDetailChromeScrollHideEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.pause_on_player_collapse_enabled", "缩小后自动暂停", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getPauseOnPlayerCollapseEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.portrait_swipe_to_fullscreen_enabled", "竖屏上滑进入全屏", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getPortraitSwipeToFullscreenEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.direct_portrait_story_entry", "点竖屏视频直接全屏", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoPortraitFullscreen(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.portrait_only_vertical_recommendations", "刷视频时只推荐竖屏（测试）", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getPortraitOnlyVerticalRecommendations(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.launch_to_portrait_feed_on_startup", "打开应用直接刷视频", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getLaunchToPortraitFeedOnStartup(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.center_swipe_to_fullscreen_enabled", "中部滑动切换全屏", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getCenterSwipeToFullscreenEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.slide_volume_brightness_enabled", "滑动调亮度和音量", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getSlideVolumeBrightnessEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.set_system_brightness_enabled", "调节系统亮度", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getSetSystemBrightnessEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.fullscreen_swipe_seek_enabled", "固定秒数滑动调进度", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getFullscreenSwipeSeekEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("横屏滑动调进度", "横屏精细调进度")),
    PlaybackSettingItem("playback.swipe_seek_seconds", "滑动跳转秒数", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getSwipeSeekSeconds(context).map { "${it}秒" } }),
    PlaybackSettingItem("playback.auto_rotate_enabled", "自动横竖屏切换", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoRotateEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.landscape_hold_enabled", "横屏保持", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getLandscapeHoldEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.horizontal_adaptation_enabled", "横屏适配", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getHorizontalAdaptationEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.landscape_back_shows_comments", "横屏返回先看评论", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getLandscapeBackShowsComments(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.player_control_visibility.show_cast_button", "显示投屏按钮", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getPlayerControlVisibilitySettings(context).map { if (it.showCastButton) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.player_control_visibility.show_follow_button", "显示关注按钮", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getPlayerControlVisibilitySettings(context).map { if (it.showFollowButton) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.player_control_visibility.compact_player_chrome", "精简播放按钮", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getPlayerControlVisibilitySettings(context).map { if (it.compactPlayerChrome) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.fullscreen_gesture_reverse", "全屏手势反向", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getFullscreenGestureReverse(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.video_ambient_settings.enabled", "动态环境光", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getVideoAmbientSettings(context).map { if (it.enabled) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.immersive_video_page_status_bar", "状态栏背景模糊", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getHideVideoPageStatusBar(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.portrait_letterbox_ambient_haze", "竖屏上下环境光", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getPortraitLetterboxAmbientHaze(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.auto_enter_fullscreen", "自动进入全屏", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoEnterFullscreen(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.auto_exit_fullscreen_mode", "自动退出全屏", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getAutoExitFullscreenMode(context).map { if (it != com.android.purebilibili.core.store.AutoExitFullscreenMode.OFF) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.show_center_playback_button", "中央播放/暂停按钮", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.player.PlayerSettingsStore.getHideCenterPlayback(context).map { if (it) "关闭" else "开启" } }, aliases = listOf("中央暂停", "中央播放", "左下角播放按钮")),
    PlaybackSettingItem("playback.show_fullscreen_lock_button", "全屏显示锁定按钮", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getShowFullscreenLockButton(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.show_fullscreen_screenshot_button", "全屏显示截图按钮", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getShowFullscreenScreenshotButton(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.app_gesture_screenshot_enabled", "应用内截图", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getAppGestureScreenshotEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.app_screenshot_watermark_enabled", "应用内截图附带品牌标识", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getAppScreenshotWatermarkEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("截图品牌标识", "应用内截图水印", "BiliPai 水印", "截图水印")),
    PlaybackSettingItem("playback.global_screenshot_share_overlay_enabled", "截屏水印分享浮层", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getGlobalScreenshotShareOverlayEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("截屏浮层", "截图水印", "顶部水印", "客户端水印", "系统截屏")),
    PlaybackSettingItem("playback.show_fullscreen_battery_level", "全屏显示电量", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getShowFullscreenBatteryLevel(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.show_online_count", "视频页观看人数", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getShowOnlineCount(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.show_fullscreen_time", "全屏显示时间", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getShowFullscreenTime(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.fullscreen_action_counts", com.android.purebilibili.core.store.FullscreenActionCountSettings.TITLE, SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.FullscreenActionCountSettings.getVisibleCounts(context).map { counts -> counts.joinToString("、") { it.title }.ifEmpty { "全部关闭" } } }, aliases = listOf("横屏互动数量", "竖屏互动数量", "横屏点赞数", "横屏评论数", "横屏收藏数", "竖屏点赞数", "竖屏评论数", "竖屏收藏数", "数量角标")),
    PlaybackSettingItem("playback.show_fullscreen_action_items", "全屏显示互动按钮", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getShowFullscreenActionItems(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.chapter_display_mode", "章节显示方式", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getChapterDisplayMode(context).map { it.label } }),
    PlaybackSettingItem("playback.progress_peak_danmaku_enabled", "进度条显示弹幕热度", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getProgressPeakDanmakuEnabled(context).map { if (it) "开启" else "关闭" } }),
    PlaybackSettingItem("playback.progress_fine_scrubbing_enabled", "进度条上滑精准时间轴", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getProgressFineScrubbingEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("精准时间轴", "时间轴胶片", "缩略图胶片带", "精细拖动", "Fine Scrubbing")),
    PlaybackSettingItem("playback.progress_snap_and_origin_cancel_enabled", "进度条磁吸与回原点取消", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getProgressSnapAndOriginCancelEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("章节磁吸", "高能磁吸", "回原点取消", "拖回取消")),
    PlaybackSettingItem("playback.progress_relative_drag_enabled", "进度条相对位移拖动", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getProgressRelativeDragEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("位移拖动", "相对拖动", "单手拖动", "单手进度条", "不跳点拖动", "Relative Scrubbing")),
    PlaybackSettingItem("playback.double_tap_jump_ahead_enabled", "快进高能空降建议", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getDoubleTapJumpAheadEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("Jump Ahead", "跳到高能", "空降高能", "双击高能建议")),
    PlaybackSettingItem("playback.fullscreen_swipe_up_more_enabled", "全屏上滑推荐抽屉", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getFullscreenSwipeUpMoreEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("横屏上滑推荐", "全屏推荐条", "更多视频抽屉")),
    PlaybackSettingItem("playback.pinch_zoom_snap_and_badge_enabled", "双指缩放铺满吸附与倍率提示", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getPinchZoomSnapAndBadgeEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("双指铺满", "捏合缩放吸附", "倍率胶囊", "缩放还原")),
    PlaybackSettingItem("playback.two_finger_chapter_skip_enabled", "双指双击切换章节", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getTwoFingerChapterSkipEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("下一章", "上一章", "章节快跳", "双指双击")),
    PlaybackSettingItem("playback.portrait_swipe_down_minimize_enabled", "竖屏播放器下拉收起", SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getPortraitSwipeDownMinimizeEnabled(context).map { if (it) "开启" else "关闭" } }, aliases = listOf("下拉最小化", "下拉收起小窗", "下滑返回")),
)

internal fun playbackSettingTitle(settingId: String): String =
    playbackSettingDirectory.first { it.settingId == settingId }.title

internal fun playbackSettingStateValue(settingId: String, state: SettingsUiState): String = when (settingId) {
    "playback.hw_decode" -> if (state.hwDecode) "硬件优先" else "软件优先"
    "playback.double_tap_like" -> if (state.doubleTapLike) "开启" else "关闭"
    "playback.auto_skip_op_ed" -> if (state.autoSkipOpEd) "开启" else "关闭"
    else -> ""
}
