package com.android.purebilibili.feature.settings

import androidx.annotation.StringRes
import com.android.purebilibili.R
import com.android.purebilibili.core.store.CardRemovalDissolveMode
import com.android.purebilibili.core.store.HomeCardBackgroundMode
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.push.PushChannelMode
import com.android.purebilibili.core.push.PushConfigStore
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt
import com.android.purebilibili.core.util.localizedString

internal const val GRID_CUSTOMIZATION_SETTING_ID = "appearance.grid_column_customization_enabled"
internal const val GRID_SHARE_SETTING_ID = "appearance.grid_columns_shared_across_pages"
internal const val GRID_COMPACT_SETTING_ID = "appearance.grid_column_count_compact"
internal const val GRID_WIDE_PORTRAIT_SETTING_ID = "appearance.grid_column_count_wide_portrait"
internal const val PROGRESSIVE_BLUR_RENDERER_SETTING_ID = "animation.progressive_blur_renderer"

internal const val CARD_REMOVAL_DISSOLVE_SETTING_ID = "animation.card_removal_dissolve_enabled"
internal const val SETTINGS_ASSISTANT_SETTING_ID = "settings.ai_assistant"

@StringRes
internal fun cardRemovalDissolveModeLabel(mode: CardRemovalDissolveMode): Int = when (mode) {
    CardRemovalDissolveMode.STANDARD -> R.string.animation_speed_standard
    CardRemovalDissolveMode.QUICK -> R.string.animation_speed_fast
    CardRemovalDissolveMode.OFF -> R.string.animation_card_removal_dissolve_off
}

@StringRes
internal fun homeCardBackgroundModeLabel(mode: HomeCardBackgroundMode): Int = when (mode) {
    HomeCardBackgroundMode.OFF -> R.string.appearance_card_background_off
    HomeCardBackgroundMode.FOLLOW_IMAGE -> R.string.appearance_card_background_follow
    HomeCardBackgroundMode.FIXED_BLUR -> R.string.appearance_card_background_fixed
}

internal const val HAPTIC_TEXTURE_SETTING_ID = "animation.haptic_texture"
internal const val OFFICIAL_VIBRATION_TRACK_SETTING_ID = "animation.official_vibration_track_enabled"
internal val OFFICIAL_VIBRATION_TRACK_TITLE: String = "官方振动轨"
internal val HAPTIC_TEXTURE_TITLE: String
    get() = localizedString(R.string.animation_title_haptic_texture, "触感质感")

internal val additionalSettingsDirectory: List<PlaybackSettingItem>
    get() = listOf(
    PlaybackSettingItem(
        settingId = SETTINGS_ASSISTANT_SETTING_ID,
        title = "BiliPai AI",
        page = SettingsRootCategory.PLUGINS_EXTENSIONS,
        sectionKey = "plugins",
        observeValue = null,
        aliases = listOf(
            "AI", "BiliPai AI", "AI助手", "AI 助手", "AI 设置助手", "问设置", "智能助手", "自由对话", "自定义提示词", "视频 AI",
            "模型配置", "AI 配置", "导入模型", "API Key", "Magpie", "CC Switch", "中转站", "Ollama", "LM Studio",
            "DeepSeek", "OpenAI", "Claude", "Anthropic", "Gemini", "OpenRouter", "Kimi", "Grok", "GLM", "通义千问", "硅基流动",
        ),
        target = SettingsSearchTarget.PLUGINS,
        openCategory = true,
    ),
    PlaybackSettingItem(
        settingId = PROCESS_MEMORY_SETTING_ID,
        title = PROCESS_MEMORY_TITLE,
        page = SettingsRootCategory.SYSTEM_ABOUT,
        sectionKey = com.android.purebilibili.core.performance.PERFORMANCE_CAPTURE_SECTION,
        observeValue = null,
        aliases = listOf("内存占用", "内存浮窗", "全局内存", "PSS", "RSS", "堆内存", "交换内存", "memory usage", "memory overlay", "swap"),
        target = SettingsSearchTarget.DIAGNOSTICS,
        openCategory = true,
    ),
    PlaybackSettingItem(com.android.purebilibili.core.performance.PERFORMANCE_HISTORY_SETTING_ID, com.android.purebilibili.core.performance.PERFORMANCE_HISTORY_TITLE, SettingsRootCategory.SYSTEM_ABOUT, com.android.purebilibili.core.performance.PERFORMANCE_CAPTURE_SECTION, null, aliases = listOf("性能历史", "性能排行榜", "性能对比", "性能趋势", "返回首页性能"), target = SettingsSearchTarget.DIAGNOSTICS, openCategory = true),
    PlaybackSettingItem(com.android.purebilibili.core.performance.PERFORMANCE_PREVIEW_SETTING_ID, com.android.purebilibili.core.performance.PERFORMANCE_PREVIEW_TITLE, SettingsRootCategory.SYSTEM_ABOUT, com.android.purebilibili.core.performance.PERFORMANCE_CAPTURE_SECTION, null, aliases = listOf("卡顿页面排行", "性能报告摘要", "问题时段", "查看性能报告"), target = SettingsSearchTarget.DIAGNOSTICS, openCategory = true),
    PlaybackSettingItem(com.android.purebilibili.core.performance.PERFORMANCE_CAPTURE_SETTING_ID, com.android.purebilibili.core.performance.PERFORMANCE_CAPTURE_TITLE, SettingsRootCategory.SYSTEM_ABOUT, com.android.purebilibili.core.performance.PERFORMANCE_CAPTURE_SECTION, { _ -> com.android.purebilibili.core.performance.PerformanceCapture.status.map { if (it.recording) localizedString(R.string.w16a_dir_capturing, "采集中") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("卡顿采集", "掉帧", "CPU", "性能报告", "性能测试"), target = SettingsSearchTarget.DIAGNOSTICS, openCategory = true),
    PlaybackSettingItem(ContentDisplaySetting.REMEMBER_PLAYER_ADJUSTMENTS, ContentDisplaySetting.title(ContentDisplaySetting.REMEMBER_PLAYER_ADJUSTMENTS), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.ContentDisplayPreferences.rememberPlayerAdjustments(context).map { if (it) localizedString(R.string.w16a_cd_save_persisted, "按原设置保存") else localizedString(R.string.w16a_cd_this_session_only, "仅本次播放") } }, aliases = listOf("仅本次生效", "临时倍速", "临时比例", "临时后台播放", "临时播放顺序", "临时循环", "临时随机播放", "记住播放器设置", "保存范围"), target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem(ContentDisplaySetting.ROTATION_SENSITIVITY, ContentDisplaySetting.title(ContentDisplaySetting.ROTATION_SENSITIVITY), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.ContentDisplayPreferences.rotationSensitivity(context).map { it.label } }, aliases = listOf("倾斜角度", "旋转阈值", "倾斜灵敏度", "自动旋转灵敏度"), target = SettingsSearchTarget.PLAYBACK),

    PlaybackSettingItem(ContentDisplaySetting.PLAYER_CONTROLS_TIMEOUT, ContentDisplaySetting.title(ContentDisplaySetting.PLAYER_CONTROLS_TIMEOUT), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.ContentDisplayPreferences.playerControlsTimeout(context).map { when (it) { -1 -> "不自动隐藏"; 0 -> "跟随默认"; else -> localizedString(R.string.w16a_sec_spaced_fmt, "$it 秒", it) } } }, aliases = listOf("控件自动隐藏", "延长播放控件", "读屏", "无障碍", "控制栏时长"), target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem(ContentDisplaySetting.DANMAKU_REFRESH, ContentDisplaySetting.title(ContentDisplaySetting.DANMAKU_REFRESH), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.ContentDisplayPreferences.danmakuRefreshMode(context).map(ContentDisplaySetting::danmakuRefreshLabel) }, aliases = listOf("弹幕刷新率", "弹幕帧率", "弹幕发糊", "播放帧率", "省电刷新率", "高刷播放"), target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem(ContentDisplaySetting.DYNAMIC_VISIBILITY_CHECK, ContentDisplaySetting.title(ContentDisplaySetting.DYNAMIC_VISIBILITY_CHECK), SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.ContentDisplayPreferences.dynamicVisibilityCheck(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("动态反诈", "动态匿名检查", "发布检查", "转发检查", "动态可见性"), target = SettingsSearchTarget.HOME_FEED, openCategory = true),

    PlaybackSettingItem(ContentDisplaySetting.LIST_QUALITY, ContentDisplaySetting.title(ContentDisplaySetting.LIST_QUALITY), SettingsRootCategory.APPEARANCE_THEME, "content_image_display", { context -> com.android.purebilibili.core.store.ContentDisplayPreferences.images(context).map { ContentDisplaySetting.qualityLabel(it.listQuality, false) } }, aliases = listOf("封面清晰度", "缩略图质量", "图片压缩"), target = SettingsSearchTarget.APPEARANCE),
    PlaybackSettingItem(ContentDisplaySetting.PREVIEW_QUALITY, ContentDisplaySetting.title(ContentDisplaySetting.PREVIEW_QUALITY), SettingsRootCategory.APPEARANCE_THEME, "content_image_display", { context -> com.android.purebilibili.core.store.ContentDisplayPreferences.images(context).map { ContentDisplaySetting.qualityLabel(it.previewQuality, true) } }, aliases = listOf("查看大图质量", "图片清晰度"), target = SettingsSearchTarget.APPEARANCE),
    PlaybackSettingItem(ContentDisplaySetting.DARK_DIM, ContentDisplaySetting.title(ContentDisplaySetting.DARK_DIM), SettingsRootCategory.APPEARANCE_THEME, "content_image_display", { context -> com.android.purebilibili.core.store.ContentDisplayPreferences.images(context).map { ContentDisplaySetting.dimLabel(it.darkDimPercent) } }, aliases = listOf("图片变暗", "深色图片", "夜间图片", "图片亮度"), target = SettingsSearchTarget.APPEARANCE),
    PlaybackSettingItem(ContentDisplaySetting.SCROLL_FEEDBACK, ContentDisplaySetting.title(ContentDisplaySetting.SCROLL_FEEDBACK), SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context -> com.android.purebilibili.core.store.ContentDisplayPreferences.spring(context).map { it.label } }, aliases = listOf("回弹", "弹簧", "滑动手感", "稳重", "灵动"), target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem(
        "animation.pager_swipe_sensitivity",
        localizedString(R.string.animation_title_pager_swipe_sensitivity, "左右滑动切页"),
        SettingsRootCategory.ANIMATION_HAPTICS,
        "animation_page",
        { context ->
            com.android.purebilibili.core.store.SettingsManager.getPagerSwipeSensitivity(context).map {
                when (it) {
                    com.android.purebilibili.core.ui.common.PagerSwipeSensitivity.HIGH -> localizedString(R.string.animation_pager_swipe_high, "灵敏")
                    com.android.purebilibili.core.ui.common.PagerSwipeSensitivity.STANDARD -> localizedString(R.string.animation_pager_swipe_standard, "标准")
                    com.android.purebilibili.core.ui.common.PagerSwipeSensitivity.LOW -> localizedString(R.string.animation_pager_swipe_low, "稳重（防误触）")
                    com.android.purebilibili.core.ui.common.PagerSwipeSensitivity.DISABLED -> localizedString(R.string.animation_pager_swipe_disabled, "关闭（仅点按标签切换）")
                }
            }
        },
        aliases = listOf("左右滑动", "滑动切页", "标签切换", "翻页灵敏度", "简介评论", "关闭滑动切页"),
        target = SettingsSearchTarget.ANIMATION,
    ),
    PlaybackSettingItem(ContentDisplaySetting.KEEP_RECOMMEND, ContentDisplaySetting.title(ContentDisplaySetting.KEEP_RECOMMEND), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.ContentDisplayPreferences.keepRecommend(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("推荐保留", "推荐增量刷新", "刷新保留内容"), target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem(
        ContentDisplaySetting.HOME_BACKGROUND_AUTO_REFRESH,
        ContentDisplaySetting.title(ContentDisplaySetting.HOME_BACKGROUND_AUTO_REFRESH),
        SettingsRootCategory.HOME_RECOMMENDATION,
        "home_list",
        { context ->
            com.android.purebilibili.core.store.ContentDisplayPreferences.homeBackgroundAutoRefreshMinutes(context)
                .map(ContentDisplaySetting::backgroundAutoRefreshLabel)
        },
        aliases = listOf("后台自动刷新", "切回前台刷新", "久置刷新", "自动刷新", "超时刷新"),
        target = SettingsSearchTarget.HOME_FEED,
    ),

    PlaybackSettingItem(
        "appearance.ui_style", localizedString(R.string.w16b_theme_pres_title, "界面风格"),
        SettingsRootCategory.APPEARANCE_THEME, "appearance_display_mode", null,
        aliases = listOf("Material 3", "MD3", "Miuix", "澎湃", "UI style"),
        target = SettingsSearchTarget.APPEARANCE,
        readState = { resolveActiveThemePresentation(it.themeSelection).title },
    ),
    PlaybackSettingItem(
        "content.focus_viewing_hide_stats", localizedString(R.string.w16a_disc_focus_watch, "专注观赏（隐藏互动数字）"),
        SettingsRootCategory.HOME_RECOMMENDATION, "home_options",
        { context -> SettingsManager.getFocusViewingHideStatsEnabled(context).map {
            if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭")
        } },
        aliases = listOf("隐藏点赞数", "隐藏播放量", "Focus viewing"),
        target = SettingsSearchTarget.HOME_FEED, openCategory = true,
    ),
    PlaybackSettingItem(com.android.purebilibili.core.store.ContentDisplaySettings.SHOW_MEMBER_SHOP, com.android.purebilibili.core.store.ContentDisplaySettings.title(com.android.purebilibili.core.store.ContentDisplaySettings.SHOW_MEMBER_SHOP), SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.ContentDisplaySettings.observe(context, com.android.purebilibili.core.store.ContentDisplaySettings.SHOW_MEMBER_SHOP).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED, openCategory = true),
    PlaybackSettingItem(com.android.purebilibili.core.store.ContentDisplaySettings.DYNAMIC_WARNING, com.android.purebilibili.core.store.ContentDisplaySettings.title(com.android.purebilibili.core.store.ContentDisplaySettings.DYNAMIC_WARNING), SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.ContentDisplaySettings.observe(context, com.android.purebilibili.core.store.ContentDisplaySettings.DYNAMIC_WARNING).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED, openCategory = true),
    PlaybackSettingItem(com.android.purebilibili.core.store.ContentDisplaySettings.BLOCK_GOODS_DYNAMIC, com.android.purebilibili.core.store.ContentDisplaySettings.title(com.android.purebilibili.core.store.ContentDisplaySettings.BLOCK_GOODS_DYNAMIC), SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.ContentDisplaySettings.observe(context, com.android.purebilibili.core.store.ContentDisplaySettings.BLOCK_GOODS_DYNAMIC).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED, openCategory = true),
    PlaybackSettingItem(com.android.purebilibili.core.store.ContentDisplaySettings.BLOCK_GOODS_REPLY, com.android.purebilibili.core.store.ContentDisplaySettings.title(com.android.purebilibili.core.store.ContentDisplaySettings.BLOCK_GOODS_REPLY), SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.ContentDisplaySettings.observe(context, com.android.purebilibili.core.store.ContentDisplaySettings.BLOCK_GOODS_REPLY).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED, openCategory = true),
    PlaybackSettingItem(HAPTIC_SCENES_SETTING_ID, HAPTIC_SCENES_TITLE, SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", null, target = SettingsSearchTarget.ANIMATION, readState = { if (it.hapticFeedbackEnabled) localizedString(R.string.w16a_dir_per_scene, "按场景控制") else localizedString(R.string.w16a_dir_need_haptic, "需先开启触感反馈") }),
    PlaybackSettingItem(
        settingId = OFFICIAL_VIBRATION_TRACK_SETTING_ID,
        title = OFFICIAL_VIBRATION_TRACK_TITLE,
        page = SettingsRootCategory.ANIMATION_HAPTICS,
        sectionKey = "animation_page",
        observeValue = { context ->
            kotlinx.coroutines.flow.combine(
                SettingsManager.getHapticFeedbackEnabled(context),
                SettingsManager.getOfficialVibrationTrackEnabled(context),
            ) { masterEnabled, trackEnabled ->
                when {
                    !masterEnabled -> localizedString(R.string.w16a_dir_need_haptic, "需先开启触感反馈")
                    trackEnabled -> localizedString(R.string.vp_ov_enable, "开启")
                    else -> localizedString(R.string.w15_off, "关闭")
                }
            }
        },
        aliases = listOf("视频振动", "震动视频", "官方震动", "RichTap", "AHAP", "触感轨", "包络"),
        target = SettingsSearchTarget.ANIMATION,
    ),
    PlaybackSettingItem("glass.dock_motion_style", localizedString(R.string.w16a_dir_glass_dock_anim, "玻璃底栏动画"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.home.LiquidGlassSettingsStore.observeDockMotionStyle(context).map { it.label } }, aliases = listOf("底栏动画", "搜索动画", "合体", "解体", "弹性"), target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("glass.popup_motion_style", localizedString(R.string.w16a_dir_glass_menu_anim, "玻璃菜单动画"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.home.LiquidGlassSettingsStore.observePopupMotionStyle(context).map { it.label } }, aliases = listOf("菜单动画", "标准", "弹性", "弹簧参数", "菜单形变"), target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("glass.popup_palette", localizedString(R.string.w16a_dir_glass_popup_palette, "玻璃弹窗配色"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.home.LiquidGlassSettingsStore.observePopupPalette(context).map { it.label } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem(
        "playback.nearby_handoff",
        com.android.purebilibili.feature.nearby.NEARBY_TITLE,
        SettingsRootCategory.PLAYBACK_QUALITY,
        "playback_nearby_handoff",
        { context ->
            com.android.purebilibili.feature.nearby.NearbyHandoffRuntime.getInstance(context).enabled
                .map { if (it) localizedString(R.string.notify_enabled, "已开启") else localizedString(R.string.w9v_already_off, "已关闭") }
        },
        aliases = listOf("接力续播", "跨设备播放", "平板联动", "手机平板", "局域网接力", "多设备"),
        target = SettingsSearchTarget.NEARBY_HANDOFF,
    ),
    PlaybackSettingItem("animation.app_navigation_settings.liquid_indicator_wobble_enabled", localizedString(R.string.animation_indicator_wobble_title, "液态玻璃指示器甩尾"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getAppNavigationSettings(context).map { if (it.liquidIndicatorWobbleEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("appearance.theme_role_overrides.enabled", localizedString(R.string.appearance_advanced_palette_title, "高级配色"), SettingsRootCategory.APPEARANCE_THEME, "appearance_theme_color", { context -> com.android.purebilibili.core.store.SettingsManager.getThemeRoleOverrides(context).map { if (it.enabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.APPEARANCE),
    PlaybackSettingItem("appearance.splash_random_enabled", localizedString(R.string.appearance_splash_random_title, "随机展示开屏壁纸"), SettingsRootCategory.APPEARANCE_THEME, "appearance_splash_icon", { context -> com.android.purebilibili.core.store.SettingsManager.getSplashRandomEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.APPEARANCE),
    PlaybackSettingItem("appearance.splash_icon_animation_enabled", localizedString(R.string.appearance_splash_animation_title, "开屏图标动画"), SettingsRootCategory.APPEARANCE_THEME, "appearance_splash_icon", { context -> com.android.purebilibili.core.store.SettingsManager.getSplashIconAnimationEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("启动动画", "开屏动画", "开屏图标遮罩动画", "图标遮罩动画", "显示开屏图标", "隐藏开屏图标"), target = SettingsSearchTarget.APPEARANCE),
    PlaybackSettingItem(GRID_CUSTOMIZATION_SETTING_ID, localizedString(R.string.home_settings_grid_customization_title, "自定义列表列数"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeSettings(context).map { if (it.gridColumnCustomizationEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("自定义行数", "每行视频数量", "布局自定义"), target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem(GRID_SHARE_SETTING_ID, localizedString(R.string.home_settings_grid_share_title, "跨页面共用列数"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeSettings(context).map { if (it.gridColumnsSharedAcrossPages) localizedString(R.string.w16a_dir_shared_save, "共用并保存") else localizedString(R.string.w16a_dir_per_page, "各页独立调整") } }, aliases = listOf("跨页面保留", "记住缩放", "保留列数", "同步列数"), target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem(GRID_COMPACT_SETTING_ID, "窄屏默认列数", SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeSettings(context).map { if (it.gridColumnCountCompact == 0) "自动" else localizedString(R.string.w16a_cols_fmt, "${it.gridColumnCountCompact} 列", it.gridColumnCountCompact) } }, aliases = listOf("手机列数", "外屏列数", "每行数量"), target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.pinch_to_change_grid_columns_enabled", localizedString(R.string.home_settings_pinch_columns_title, "双指缩放调整列数"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getPinchToChangeGridColumnsEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.full_video_card_content_visible", localizedString(R.string.w16a_dir_full_title, "标题完整显示"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getFullVideoCardContentVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.compact_video_stats_on_cover", localizedString(R.string.w16a_dir_cover_stats, "封面显示播放量和弹幕数"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getCompactVideoStatsOnCover(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_publish_time_visible", localizedString(R.string.search_filter_publish_time, "发布时间"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomePublishTimeVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_up_avatars_visible", localizedString(R.string.w9v_up_avatar_cd, "UP主头像"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeUpAvatarsVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_up_badges_visible", localizedString(R.string.vp_info_up_badge, "UP主标识"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeUpBadgesVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_refresh_tip_visible", localizedString(R.string.w16a_dir_refresh_tip, "上次刷新提示"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeRefreshTipVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_refresh_count", "首页刷新条数", SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeRefreshCount(context).map { localizedString(R.string.w16a_count_items_fmt, "$it 条", it) } }, aliases = listOf("首页刷新数量", "每次刷新条数", "推荐条数", "推荐数量"), target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.refresh_locator_button_visible", localizedString(R.string.appearance_refresh_locator_button_title, "定位上次刷新按钮"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getRefreshLocatorButtonVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("定位上次刷新", "定位刷新按钮", "Refresh locator"), target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.refresh_locator_duration", "定位按钮停留时间", SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeSettings(context).map { if (it.refreshLocatorDurationSeconds == 0) "不自动收起" else localizedString(R.string.w16a_sec_spaced_fmt, "${it.refreshLocatorDurationSeconds} 秒", it.refreshLocatorDurationSeconds) } }, aliases = listOf("存在时间", "拖动", "悬浮按钮"), target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_refresh_undo_visible", localizedString(R.string.w16a_dir_undo_refresh, "撤销刷新按钮"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeRefreshUndoVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.show_online_count", localizedString(R.string.w16a_dir_card_watchers, "卡片观看人数"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getShowCardOnlineCount(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_card_frosted_glass_enabled", localizedString(R.string.w16a_dir_card_blur, "卡片背景模糊"), SettingsRootCategory.HOME_RECOMMENDATION, "home_wallpaper", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeCardFrostedGlassEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem(
        "appearance.home_card_dynamic_tint_enabled", localizedString(R.string.w16a_dir_card_bg, "视频卡片背景"), SettingsRootCategory.HOME_RECOMMENDATION, "home_wallpaper",
        { context -> SettingsManager.getHomeCardBackgroundMode(context).map { context.getString(homeCardBackgroundModeLabel(it)) } },
        aliases = listOf("卡片跟随背景变色", "跟随取色", "固定高斯模糊"),
        target = SettingsSearchTarget.HOME_FEED,
    ),
    PlaybackSettingItem("appearance.home_hero_carousel_enabled", localizedString(R.string.w16a_dir_hero_carousel, "首页顶部轮播封面"), SettingsRootCategory.HOME_RECOMMENDATION, "home_recommendation", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeHeroCarouselEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_hero_carousel_autoplay_enabled", localizedString(R.string.w16a_dir_hero_autoplay, "轮播默认播放"), SettingsRootCategory.HOME_RECOMMENDATION, "home_recommendation", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeHeroCarouselAutoplayEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.show_pgc_timeline", localizedString(R.string.w12_pgm_timeline_title, "追番时间表"), SettingsRootCategory.HOME_RECOMMENDATION, "home_recommendation", { context -> com.android.purebilibili.core.store.SettingsManager.getShowPgcTimeline(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.is_header_collapse_enabled", localizedString(R.string.w16a_dir_home_header, "首页顶栏显示"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_top_tabs", { context ->
        SettingsManager.getHomeHeaderCollapseMode(context).map {
            com.android.purebilibili.feature.home.policy.resolveHomeRecommendationHeaderCollapseMode(it).label
        }
    }, aliases = listOf("顶栏滚动时收起", "首页顶栏", "收起搜索", "收起标签"), target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("appearance.video_card_long_press_action_enabled", localizedString(R.string.w16a_dir_card_long_press, "长按视频卡片"), SettingsRootCategory.HOME_RECOMMENDATION, "home_browsing", { context -> com.android.purebilibili.core.store.SettingsManager.getVideoCardLongPressActionEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem(
        "appearance.video_card_open_up_space",
        localizedString(R.string.appearance_card_open_up_space_title, "点击视频卡片 UP 主名"),
        SettingsRootCategory.HOME_RECOMMENDATION,
        "home_browsing",
        { context -> com.android.purebilibili.core.store.SettingsManager.getVideoCardOpenUpSpace(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } },
        aliases = listOf("点击UP主名字", "UP主主页", "UP主空间", "防误触", "creator profile"),
        target = SettingsSearchTarget.HOME_FEED,
    ),
    PlaybackSettingItem("appearance.show_profile_edit_button", localizedString(R.string.w16a_dir_edit_profile_btn, "编辑资料按钮"), SettingsRootCategory.HOME_RECOMMENDATION, "home_browsing", { context -> com.android.purebilibili.core.store.SettingsManager.getShowProfileEditButton(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.profile_layout_customize", localizedString(R.string.profile_layout_customize_title, "自定义我的页面"), SettingsRootCategory.HOME_RECOMMENDATION, "home_browsing", { _ -> kotlinx.coroutines.flow.flowOf("") }, aliases = listOf("我的页面", "个人主页模块", "隐藏模块", "自定义我的", "我的排序"), target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem(
        ContentDisplaySetting.PROFILE_SPACE_PULL_EXPAND_FULL_IMAGE,
        localizedString(R.string.profile_pull_expand_mode_title, "个人页下拉头像展开"),
        SettingsRootCategory.HOME_RECOMMENDATION,
        "home_browsing",
        { context ->
            com.android.purebilibili.core.store.ContentDisplayPreferences
                .profileSpacePullExpandMode(context)
                .map { it.label }
        },
        aliases = listOf("下拉头像", "放大头像", "头像大图", "一二级", "展开全图", "个人页下拉", "pull avatar"),
        target = SettingsSearchTarget.HOME_FEED,
    ),
    PlaybackSettingItem(
        "appearance.sleep_reminder",
        localizedString(R.string.w8h_sleep_reminder_dialog_title, "夜间睡眠提醒"),
        SettingsRootCategory.HOME_RECOMMENDATION,
        "home_browsing",
        { context ->
            com.android.purebilibili.core.store.SettingsManager.getSleepReminderConfig(context).map { config ->
                if (!config.enabled) {
                    localizedString(R.string.w15_off, "关闭")
                } else {
                    val effectiveMinutes = if (config.bedtimeMinutesOfDay >= 0) {
                        config.bedtimeMinutesOfDay
                    } else {
                        22 * 60 + 30
                    }
                    com.android.purebilibili.feature.home.formatSleepReminderTime(effectiveMinutes)
                }
            }
        },
        aliases = listOf("睡眠提醒", "深夜提醒", "早睡提醒", "作息时间", "休息提醒", "sleep reminder", "bedtime"),
        target = SettingsSearchTarget.HOME_FEED,
    ),
    PlaybackSettingItem("animation.global_drag_feedback_enabled", localizedString(R.string.animation_title_drag_feedback, "全局拖拽反馈"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context -> com.android.purebilibili.core.store.SettingsManager.getGlobalDragFeedbackEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("拖拽", "拖动形变", "弹性拖拽")),
    PlaybackSettingItem("animation.external_drag_share_enabled", localizedString(R.string.w16a_dir_ext_drag_share, "跨应用全局拖拽分享"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context -> com.android.purebilibili.core.store.SettingsManager.getExternalDragShareEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("拖拽分享", "中转站", "原子岛", "任意门", "分屏拖拽")),
    PlaybackSettingItem("animation.ui_entrance_animation_enabled", localizedString(R.string.animation_title_ui_entrance, "打开页面时淡入"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context -> com.android.purebilibili.core.store.SettingsManager.getUiEntranceAnimationEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("animation.foldable_unfold_effect_enabled", localizedString(R.string.animation_title_foldable_unfold, "折叠屏铰链磨砂动效"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context -> com.android.purebilibili.core.store.SettingsManager.getFoldableUnfoldEffectEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("折叠屏展开动画", "铰链磨砂", "Duo展开动画", "折痕玻璃", "合盖动画")),
    PlaybackSettingItem("animation.foldable_unfold_effect_intensity", localizedString(R.string.animation_title_foldable_unfold_intensity, "折叠屏磨砂强度"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context ->
        com.android.purebilibili.core.store.SettingsManager.getFoldableUnfoldEffectIntensity(context).map { intensity ->
            when (intensity) {
                com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.GENTLE -> localizedString(R.string.w15_eye_preset_gentle, "轻柔")
                com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.STANDARD -> localizedString(R.string.w15_tw_curve_std, "标准")
                com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.RICH -> localizedString(R.string.animation_foldable_unfold_intensity_rich, "浓郁")
            }
        }
    }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("折痕磨砂强度", "展开模糊强度", "轻柔", "浓郁")),
    PlaybackSettingItem("animation.foldable_unfold_effect_mode", localizedString(R.string.animation_title_foldable_unfold_mode, "折叠屏翻折模式"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context ->
        com.android.purebilibili.core.store.SettingsManager.getFoldableUnfoldEffectMode(context).map { mode ->
            when (mode) {
                com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.AUTO -> localizedString(R.string.animation_foldable_unfold_mode_auto, "智能单侧")
                com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SYMMETRIC -> localizedString(R.string.animation_foldable_unfold_mode_symmetric, "对称双折")
                com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SINGLE_LEFT -> localizedString(R.string.animation_foldable_unfold_mode_single_left, "左侧翻折")
                com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.SINGLE_RIGHT -> localizedString(R.string.animation_foldable_unfold_mode_single_right, "右侧翻折")
            }
        }
    }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("单侧翻页", "对称双折", "智能单侧", "折叠屏模式")),
    PlaybackSettingItem("animation.haptic_feedback_enabled", localizedString(R.string.animation_title_haptic, "触感反馈"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", null, target = SettingsSearchTarget.ANIMATION, readState = { state -> if (state.hapticFeedbackEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }),
    PlaybackSettingItem(
        settingId = HAPTIC_TEXTURE_SETTING_ID,
        title = HAPTIC_TEXTURE_TITLE,
        page = SettingsRootCategory.ANIMATION_HAPTICS,
        sectionKey = "animation_page",
        observeValue = { context ->
            SettingsManager.getHapticTexture(context).map { it.label }
        },
        aliases = listOf("清脆紧致", "柔和平衡", "震动质感", "震动强度", "马达手感", "触感力度"),
        target = SettingsSearchTarget.ANIMATION,
    ),
    PlaybackSettingItem("animation.global_text_tap_copy_enabled", localizedString(R.string.animation_title_tap_copy, "点按文字复制"), SettingsRootCategory.APPEARANCE_THEME, "appearance_text_size", { context -> com.android.purebilibili.core.store.SettingsManager.getGlobalTextTapCopyEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.APPEARANCE, aliases = listOf("文字复制", "点按正文复制")),
    PlaybackSettingItem("animation.card_animation_enabled", localizedString(R.string.preview_title_card_entrance, "首页卡片淡入"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_card", null, target = SettingsSearchTarget.ANIMATION, readState = { state -> if (state.cardAnimationEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }),
    PlaybackSettingItem("animation.card_transition_enabled", localizedString(R.string.preview_title_card_expand, "一镜到底动画"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_card", null, aliases = listOf("卡片展开动画", "卡片过渡", "系统一镜到底", "金标"), target = SettingsSearchTarget.ANIMATION, readState = { state -> if (state.cardTransitionEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }),
    PlaybackSettingItem(
        settingId = CARD_TRANSITION_METHOD_SETTING_ID,
        title = localizedString(R.string.animation_card_transition_method_title, "一镜到底接口"),
        page = SettingsRootCategory.ANIMATION_HAPTICS,
        sectionKey = "animation_card",
        observeValue = { context ->
            SettingsManager.getCardTransitionMethod(context).map { context.getString(cardTransitionMethodLabel(it)) }
        },
        aliases = listOf("官方金标", "小米旧版", "OPPO", "vivo", "安卓共享元素", "共享元素", "转场接口"),
        target = SettingsSearchTarget.ANIMATION,
    ),
    PlaybackSettingItem(
        settingId = CARD_TRANSITION_MOTION_SETTING_ID,
        title = localizedString(R.string.animation_card_transition_motion_title, "一镜到底动效调节"),
        page = SettingsRootCategory.ANIMATION_HAPTICS,
        sectionKey = "animation_card",
        observeValue = { context ->
            SettingsManager.getCardTransitionMotionConfig(context).map { config ->
                formatCardTransitionMotionSummary(context, config)
            }
        },
        aliases = listOf(
            "一镜到底曲线", "一镜到底时长", "动画曲线", "动画时长", "贝塞尔",
            "优雅", "利落", "丝滑", "灵动", "极简", "物理弹簧", "阻尼", "刚度",
            "返回速度", "精确输入", "预设",
        ),
        target = SettingsSearchTarget.ANIMATION,
    ),
    PlaybackSettingItem(
        settingId = CARD_REMOVAL_DISSOLVE_SETTING_ID,
        title = localizedString(R.string.animation_card_removal_dissolve_title, "卡片移除粒子消散"),
        page = SettingsRootCategory.ANIMATION_HAPTICS,
        sectionKey = "animation_card",
        observeValue = { context ->
            SettingsManager.getCardRemovalDissolveMode(context).map { mode ->
                context.getString(cardRemovalDissolveModeLabel(mode))
            }
        },
        aliases = listOf("删除动画", "快速消散", "不感兴趣", "稍后再看移除"),
        target = SettingsSearchTarget.ANIMATION,
    ),
    PlaybackSettingItem("animation.app_navigation_settings.settings_container_morph_enabled", localizedString(R.string.animation_settings_container_title, "设置容器动画"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_card", null, aliases = listOf("容器形变", "设置页转场"), target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("animation.video_transition_realtime_blur_enabled", localizedString(R.string.preview_title_transition_blur, "转场时模糊背景"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getVideoTransitionRealtimeBlurEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("设置背景模糊", "容器形变模糊", "容器转场实时模糊")),
    PlaybackSettingItem("animation.app_navigation_settings.miuix_transition_blur_enabled", localizedString(R.string.animation_title_back_blur, "返回时模糊背景"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_card", { context -> com.android.purebilibili.core.store.SettingsManager.getAppNavigationSettings(context).map { if (it.miuixTransitionBlurEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("animation.predictive_back_enabled", localizedString(R.string.animation_predictive_back_title, "预测性返回手势"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_card", { context -> com.android.purebilibili.core.store.SettingsManager.getAppNavigationSettings(context).map { if (it.predictiveBackEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("预测返回", "返回预览", "全局返回手势", "跟手返回")),
    PlaybackSettingItem("animation.page_transition_style", localizedString(R.string.animation_back_title, "页面切换动画"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_card", null, aliases = listOf("页面转场", "淡入淡出", "四向滑动", "滑动淡入", "缩放淡入", "圆形揭示", "中心展开", "iOS 风格", "侧滑与视差"), target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("animation.back_exit_direction", localizedString(R.string.animation_exit_direction_title, "缩放退出方向"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_card", null, aliases = listOf("返回方向", "缩放返回"), target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("animation.full_screen_swipe_back_enabled", localizedString(R.string.animation_title_fullscreen_swipe_back, "页面内右滑返回"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_card", { context -> com.android.purebilibili.core.store.SettingsManager.getFullScreenSwipeBackEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("animation.video_free_drag_return_enabled", localizedString(R.string.animation_title_video_free_drag_return, "全局自由跟手返回"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_card", { context -> com.android.purebilibili.core.store.SettingsManager.getVideoFreeDragReturnEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("跟手旋转", "无死角返回", "360度返回", "盘旋返回", "视频自由拖拽", "全局自由拖拽", "全局下拉拖拽", "一镜到底自由拖拽"), target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("animation.header_blur_enabled", localizedString(R.string.animation_title_header_blur, "顶部栏磨砂"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", null, aliases = listOf("顶栏磨砂", "顶部磨砂"), target = SettingsSearchTarget.ANIMATION, readState = { state -> if (state.headerBlurEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }),
    PlaybackSettingItem("animation.progressive_top_blur_enabled", localizedString(R.string.preview_title_top_blur, "顶栏渐进模糊"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", null, aliases = listOf("渐进模糊", "顶部渐进模糊", "顶栏渐变模糊"), target = SettingsSearchTarget.ANIMATION, readState = { state -> if (state.progressiveTopBlurEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }),
    PlaybackSettingItem("animation.progressive_top_fade_enabled", localizedString(R.string.animation_title_progressive_fade, "顶栏纯色渐变"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", null, target = SettingsSearchTarget.ANIMATION, readState = { state -> if (state.progressiveTopFadeEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }),
    PlaybackSettingItem("animation.bottom_bar_blur_enabled", localizedString(R.string.animation_title_bottom_blur, "底栏磨砂"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", null, target = SettingsSearchTarget.ANIMATION, readState = { state -> if (state.bottomBarBlurEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }),
    PlaybackSettingItem("animation.blur_intensity", localizedString(R.string.w16a_dir_blur_intensity, "模糊强度"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", null, aliases = listOf("磨砂强度"), target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("navigation.is_bottom_bar_floating", localizedString(R.string.w16a_dir_floating_bar, "悬浮底栏"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_behavior", { context -> com.android.purebilibili.core.store.SettingsManager.getBottomBarFloating(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.phone_dock_placement", localizedString(R.string.navigation_dock_placement_title, "导航栏位置"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_behavior", { context -> com.android.purebilibili.core.store.SettingsManager.getAppNavigationSettings(context).map { it.phoneDockPlacement.label } }, aliases = listOf("手机导航栏位置", "竖直 Dock", "左侧竖栏", "右侧竖栏", "单手", "左手", "右手"), target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.startup_bottom_tab_id", localizedString(R.string.nav_startup_tab_title, "冷启动默认页"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_behavior", { context -> com.android.purebilibili.core.store.SettingsManager.getAppNavigationSettings(context).map { settings -> val id = settings.startupBottomTabId; if (id.isBlank()) localizedString(R.string.nav_startup_tab_follow_first, "跟随底栏首位") else com.android.purebilibili.feature.home.components.BottomNavItem.entries.find { it.name == id }?.label ?: localizedString(R.string.nav_startup_tab_follow_first, "跟随底栏首位") } }, aliases = listOf("启动页", "默认启动页", "冷启动页面"), target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.navigation_icon_cross_scale_enabled", localizedString(R.string.w16a_dir_scale_icon, "切换时放大图标"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_behavior", { context -> com.android.purebilibili.core.store.SettingsManager.getNavigationIconCrossScaleEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.bottom_bar_search_enabled", localizedString(R.string.w16a_dir_bar_search_btn, "底栏搜索按钮"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_behavior", { context -> com.android.purebilibili.core.store.SettingsManager.getBottomBarSearchEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.bottom_bar_search_open_panel_enabled", localizedString(R.string.w16a_dir_bar_search_sug, "底栏搜索联想"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_behavior", { context -> com.android.purebilibili.core.store.SettingsManager.getBottomBarSearchPanelEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("底栏搜索面板", "弹窗搜索", "搜索联想面板"), target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem(
        settingId = "navigation.search_suggestion_compact_style_enabled",
        title = localizedString(R.string.settings_search_suggestion_compact_style_title, "紧凑型搜索联想框"),
        page = SettingsRootCategory.NAVIGATION_INTERACTION,
        sectionKey = "navigation_search_display",
        observeValue = { context ->
            com.android.purebilibili.core.store.SearchSuggestionCompactStyleStore.isEnabled(context)
                .map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("搜索联想框大小", "搜索联想框形状", "联想框圆角", "紧凑联想", "旧版联想框", "全宽联想", "0.12.4"),
        target = SettingsSearchTarget.BOTTOM_BAR,
    ),
    PlaybackSettingItem("navigation.bottom_bar_search_inside_dock", localizedString(R.string.w16a_dir_search_in_bar, "搜索图标在底栏中"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_behavior", { context -> com.android.purebilibili.core.store.SettingsManager.getBottomBarSearchInsideDock(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("底栏内置搜索", "融合搜索", "Apple Music"), target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.keep_home_top_search", localizedString(R.string.w16a_dir_keep_top_search, "保留首页顶部搜索条"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_behavior", { context -> com.android.purebilibili.core.store.SettingsManager.getKeepHomeTopSearchWithBottomSearch(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.home_avatar_drawer", localizedString(R.string.w16a_dir_avatar_drawer, "首页头像侧边抽屉"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_top_tabs", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeAvatarDrawerEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("首页头像", "个人主页", "首页侧边栏"), target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.home_top_tab_swipe_drawer", localizedString(R.string.w16a_dir_swipe_drawer, "首标签右滑展开侧边栏"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_top_tabs", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeTopTabSwipeDrawerEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("右滑侧边栏", "首页侧边栏", "侧边栏手势"), target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.home_drawer_item_order", localizedString(R.string.drawer_reorder_dialog_title, "侧边栏菜单顺序"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_top_tabs", { _ -> kotlinx.coroutines.flow.flowOf("") }, aliases = listOf("侧边栏顺序", "抽屉菜单顺序", "听视频入口", "调整菜单顺序"), target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.bottom_bar_scroll_compact_enabled", localizedString(R.string.w16a_dir_scroll_collapse_cur, "滚动时收成当前入口"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_display", { context -> com.android.purebilibili.core.store.SettingsManager.getBottomBarScrollCompactEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.linked_dock_merge_on_scroll_enabled", localizedString(R.string.w16a_dir_scroll_merge_bar, "滚动时合并底栏控件"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_display", { context -> com.android.purebilibili.core.store.SettingsManager.getLinkedDockMergeOnScrollEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR, aliases = listOf("滚动时合并搜索按钮", "评论底栏合体")),
    PlaybackSettingItem("navigation.list_scoped_search_enabled", localizedString(R.string.w16a_dir_bar_search_list, "用底栏搜索当前列表"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_behavior", { context -> com.android.purebilibili.core.store.SettingsManager.getListScopedSearchEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.hide_top_tabs", localizedString(R.string.w16a_dir_hide_cat_bar, "隐藏首页分类栏"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_top_tabs", { context -> com.android.purebilibili.core.store.SettingsManager.getHideTopTabs(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.partition_side_rail_position", localizedString(R.string.w16a_dir_cat_rail_side, "分区侧栏位置"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_partition", { context -> com.android.purebilibili.core.store.SettingsManager.getPartitionSideRailOnRight(context).map { if (it) localizedString(R.string.common_right, "右侧") else localizedString(R.string.common_left, "左侧") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.video_companion_enabled", localizedString(R.string.video_companion_title, "大屏视频分栏"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_tablet", { context -> com.android.purebilibili.core.store.SettingsManager.getVideoCompanionEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("双栏", "分屏", "折叠屏", "拖动分界线", "伴随面板"), target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.tablet_use_sidebar", localizedString(R.string.w16a_dir_side_nav, "侧边导航栏"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_tablet", { context -> com.android.purebilibili.core.store.SettingsManager.getTabletUseSidebar(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.tablet_sidebar_placement", localizedString(R.string.w16a_dir_side_nav_pos, "侧边导航栏位置"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_tablet", { context -> com.android.purebilibili.core.store.SettingsManager.getAppNavigationSettings(context).map { it.sidebarPlacement.label } }, aliases = listOf("侧边栏", "左侧", "右侧", "大屏"), target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("navigation.sidebar_account_switcher_enabled", localizedString(R.string.w16a_dir_rail_account, "侧边栏账号切换"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_tablet", { context -> com.android.purebilibili.core.store.SettingsManager.getSidebarAccountSwitcherEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("glass.progressive_blur_radius", localizedString(R.string.w16a_dir_top_blur_int, "顶部模糊强度"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getLiquidGlassAdvancedSettings(context).map { "${(it.progressiveBlurRadius * 100f).roundToInt()}%" } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("glass.progressive_blur_extent", localizedString(R.string.w16a_dir_blur_scope, "模糊覆盖范围"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getLiquidGlassAdvancedSettings(context).map { "${(it.progressiveBlurExtent * 100f).roundToInt()}%" } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("glass.progressive_blur_curve", localizedString(R.string.w16a_dir_blur_trans, "模糊过渡"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getLiquidGlassAdvancedSettings(context).map { "${(it.progressiveBlurCurve * 100f).roundToInt()}%" } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("glass.content_readability", localizedString(R.string.w16a_dir_text_contrast, "文字对比度"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getLiquidGlassAdvancedSettings(context).map { "${(it.contentReadability * 100f).roundToInt()}%" } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("glass.chromatic_aberration", localizedString(R.string.w16a_dir_edge_chromatic, "边缘彩光"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getLiquidGlassAdvancedSettings(context).map { "${(it.chromaticAberration * 100f).roundToInt()}%" } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("glass.full_edge_drag_dispersion", localizedString(R.string.w16a_dir_full_edge_drag_dispersion, "上下拖动色散"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getLiquidGlassAdvancedSettings(context).map { if (it.fullEdgeDragDispersion) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("色散", "拖动色散", "边缘色散", "缝隙色散", "液态玻璃"), target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("glass.content_distortion", localizedString(R.string.w16a_dir_glass_deform, "玻璃形变"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getLiquidGlassAdvancedSettings(context).map { "${(it.contentDistortion * 100f).roundToInt()}%" } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem(
        "custom_push.mode", localizedString(R.string.w8s_push_channel_title, "接收通道"),
        SettingsRootCategory.MESSAGE_NOTIFICATION, "custom_push_options",
        { context -> PushConfigStore.observeConfig(context).map { config ->
            when (config.mode) {
                PushChannelMode.DISABLED -> context.getString(R.string.common_close)
                PushChannelMode.UNIFIED_PUSH -> "UnifiedPush"
                PushChannelMode.FCM_RELAY -> context.getString(R.string.notify_remote_push_fcm_relay)
            }
        } },
        aliases = listOf("推送通道", "切换推送方式", "Push channel"),
        target = SettingsSearchTarget.CUSTOM_PUSH,
    ),
    PlaybackSettingItem("notification.enabled", localizedString(R.string.notify_item_enabled, "后台消息通知"), SettingsRootCategory.MESSAGE_NOTIFICATION, "notification_options", { context -> com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore.getSettings(context).map { if (it.enabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.MESSAGE_NOTIFICATION),
    PlaybackSettingItem("notification.foreground_toast_enabled", localizedString(R.string.w16a_dir_fg_msg_toast, "前台新消息弹窗提示"), SettingsRootCategory.MESSAGE_NOTIFICATION, "notification_options", { context ->
        com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore.getSettings(context)
            .map { if (it.foregroundToastEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
    }, aliases = listOf("前台弹窗", "前台消息提示", "消息 Toast"), target = SettingsSearchTarget.MESSAGE_NOTIFICATION),
    PlaybackSettingItem("notification.mode", localizedString(R.string.notify_item_mode, "检查频率"), SettingsRootCategory.MESSAGE_NOTIFICATION, "notification_options", { context -> com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore.getSettings(context).map { if (it.mode == com.android.purebilibili.feature.message.notification.MessageNotificationMode.POWER_SAVING) localizedString(R.string.notify_mode_saving, "省电优先") else localizedString(R.string.notify_mode_timely, "更及时") } }, target = SettingsSearchTarget.MESSAGE_NOTIFICATION),
    PlaybackSettingItem("notification.notify_private_messages", localizedString(R.string.pm_spc_dm_desc, "私信"), SettingsRootCategory.MESSAGE_NOTIFICATION, "notification_options", { context -> com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore.getSettings(context).map { if (it.notifyPrivateMessages) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.MESSAGE_NOTIFICATION),
    PlaybackSettingItem("notification.notify_replies", localizedString(R.string.w14_msg_reply_me, "回复我的"), SettingsRootCategory.MESSAGE_NOTIFICATION, "notification_options", { context -> com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore.getSettings(context).map { if (it.notifyReplies) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.MESSAGE_NOTIFICATION),
    PlaybackSettingItem("notification.notify_at_me", localizedString(R.string.w14_msg_at_me, "@我"), SettingsRootCategory.MESSAGE_NOTIFICATION, "notification_options", { context -> com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore.getSettings(context).map { if (it.notifyAtMe) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.MESSAGE_NOTIFICATION),
    PlaybackSettingItem("notification.notify_likes", localizedString(R.string.w14_msg_like_me, "收到的赞"), SettingsRootCategory.MESSAGE_NOTIFICATION, "notification_options", { context -> com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore.getSettings(context).map { if (it.notifyLikes) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.MESSAGE_NOTIFICATION),
    PlaybackSettingItem("notification.notify_system_notices", localizedString(R.string.notify_item_system, "系统通知"), SettingsRootCategory.MESSAGE_NOTIFICATION, "notification_options", { context -> com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore.getSettings(context).map { if (it.notifySystemNotices) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.MESSAGE_NOTIFICATION),
    PlaybackSettingItem("notification.notify_dynamic_updates", localizedString(R.string.notify_item_dynamic, "关注更新"), SettingsRootCategory.MESSAGE_NOTIFICATION, "notification_options", { context -> com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore.getSettings(context).map { if (it.notifyDynamicUpdates) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.MESSAGE_NOTIFICATION),
    PlaybackSettingItem("notification.notify_live_alerts", localizedString(R.string.notify_item_live, "开播提醒"), SettingsRootCategory.MESSAGE_NOTIFICATION, "notification_options", { context -> com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore.getSettings(context).map { if (it.notifyLiveAlerts) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.MESSAGE_NOTIFICATION),
    PlaybackSettingItem("notification.resident_enabled", localizedString(R.string.w16a_dir_keep_bg, "保持后台运行"), SettingsRootCategory.MESSAGE_NOTIFICATION, "notification_options", { context -> com.android.purebilibili.feature.message.notification.MessageNotificationSettingsStore.getSettings(context).map { if (it.residentEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.MESSAGE_NOTIFICATION),
    PlaybackSettingItem(
        settingId = "notification.live_updates_enabled",
        title = localizedString(R.string.live_update_settings_master_title, "启用实时活动"),
        page = SettingsRootCategory.MESSAGE_NOTIFICATION,
        sectionKey = "notification_live_updates",
        observeValue = { context ->
            com.android.purebilibili.core.notification.liveupdate.LiveUpdatePreferences.observeSettings(context)
                .map { if (it.enabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("实时活动", "实时活动胶囊", "灵动岛", "状态栏胶囊", "Live Updates", "Promoted", "锁屏胶囊"),
        target = SettingsSearchTarget.MESSAGE_NOTIFICATION,
    ),
    PlaybackSettingItem(
        settingId = "notification.live_updates_permission",
        title = localizedString(R.string.live_update_settings_permission_title, "系统实时活动权限"),
        page = SettingsRootCategory.MESSAGE_NOTIFICATION,
        sectionKey = "notification_live_updates",
        observeValue = { context ->
            kotlinx.coroutines.flow.flowOf(
                if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.BAKLAVA) {
                    localizedString(R.string.live_update_settings_permission_state_legacy, "通知卡片")
                } else if (com.android.purebilibili.core.notification.liveupdate.LiveUpdateNotificationFactory.canPromoteLiveUpdates(context)) {
                    localizedString(R.string.live_update_settings_permission_state_on, "已授权")
                } else {
                    localizedString(R.string.live_update_settings_permission_state_off, "去开启")
                },
            )
        },
        aliases = listOf("实时活动权限", "晋升通知权限", "胶囊权限"),
        target = SettingsSearchTarget.MESSAGE_NOTIFICATION,
    ),
    PlaybackSettingItem(
        settingId = "notification.live_updates_download_clip",
        title = localizedString(R.string.live_update_settings_download_title, "下载与剪辑进度"),
        page = SettingsRootCategory.MESSAGE_NOTIFICATION,
        sectionKey = "notification_live_updates",
        observeValue = { context ->
            com.android.purebilibili.core.notification.liveupdate.LiveUpdatePreferences.observeSettings(context)
                .map { if (it.downloadAndClipEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("下载胶囊", "剪辑进度胶囊", "离线缓存实时活动"),
        target = SettingsSearchTarget.MESSAGE_NOTIFICATION,
    ),
    PlaybackSettingItem(
        settingId = "notification.live_updates_cast",
        title = localizedString(R.string.live_update_settings_cast_title, "投屏控制"),
        page = SettingsRootCategory.MESSAGE_NOTIFICATION,
        sectionKey = "notification_live_updates",
        observeValue = { context ->
            com.android.purebilibili.core.notification.liveupdate.LiveUpdatePreferences.observeSettings(context)
                .map { if (it.castEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("投屏胶囊", "投屏实时活动", "锁屏投屏控制"),
        target = SettingsSearchTarget.MESSAGE_NOTIFICATION,
    ),
    PlaybackSettingItem(
        settingId = "notification.live_updates_sleep_timer",
        title = localizedString(R.string.live_update_settings_sleep_title, "睡眠定时"),
        page = SettingsRootCategory.MESSAGE_NOTIFICATION,
        sectionKey = "notification_live_updates",
        observeValue = { context ->
            com.android.purebilibili.core.notification.liveupdate.LiveUpdatePreferences.observeSettings(context)
                .map { if (it.sleepTimerEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("睡眠定时胶囊", "听视频定时实时活动", "播完本集停胶囊"),
        target = SettingsSearchTarget.MESSAGE_NOTIFICATION,
    ),
    PlaybackSettingItem(
        settingId = "notification.live_updates_live_reserve",
        title = localizedString(R.string.live_update_settings_reserve_title, "直播开播倒计时"),
        page = SettingsRootCategory.MESSAGE_NOTIFICATION,
        sectionKey = "notification_live_updates",
        observeValue = { context ->
            com.android.purebilibili.core.notification.liveupdate.LiveUpdatePreferences.observeSettings(context)
                .map { if (it.liveReserveEnabled) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("开播倒计时胶囊", "直播预约实时活动"),
        target = SettingsSearchTarget.MESSAGE_NOTIFICATION,
    ),
    PlaybackSettingItem(
        settingId = "notification.live_updates_preview",
        title = localizedString(R.string.live_update_settings_preview_title, "体验实时活动胶囊"),
        page = SettingsRootCategory.MESSAGE_NOTIFICATION,
        sectionKey = "notification_live_updates",
        observeValue = {
            com.android.purebilibili.core.notification.liveupdate.LiveUpdatePreviewController.isRunning.map { running ->
                if (running) localizedString(R.string.live_update_settings_preview_action_stop, "停止")
                else localizedString(R.string.live_update_settings_preview_action_start, "发送预览")
            }
        },
        aliases = listOf("测试实时活动", "预览胶囊", "测试灵动岛"),
        target = SettingsSearchTarget.MESSAGE_NOTIFICATION,
    ),
    PlaybackSettingItem("appearance.effective_liquid_glass_enabled", localizedString(R.string.w15_ob_step_glass, "液态玻璃"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getAndroidNativeLiquidGlassEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("玻璃", "毛玻璃", "安卓原生玻璃", "原生玻璃", "液态玻璃效果", "玻璃效果", "底栏玻璃", "顶部玻璃", "首页玻璃"), target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("appearance.liquid_controls_use_theme_color", localizedString(R.string.appearance_liquid_controls_theme_title, "液态控件跟随主题色"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getLiquidControlsUseThemeColor(context).map { if (it) localizedString(R.string.settings_search_topic_theme_color, "主题色") else localizedString(R.string.w16a_dir_default_palette, "默认配色") } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("appearance.switch_thumb_mode", localizedString(R.string.w16a_dir_switch_thumb, "开关滑块颜色"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass", { context -> com.android.purebilibili.core.store.SettingsManager.getLiquidSwitchThumbMode(context).map { mode -> context.getString(when (mode) { com.android.purebilibili.core.ui.LiquidSwitchThumbMode.THEME -> com.android.purebilibili.designsystem.R.string.ds_thumb_mode_theme; com.android.purebilibili.core.ui.LiquidSwitchThumbMode.DARK -> com.android.purebilibili.designsystem.R.string.ds_thumb_mode_dark; com.android.purebilibili.core.ui.LiquidSwitchThumbMode.LIGHT -> com.android.purebilibili.designsystem.R.string.ds_thumb_mode_light }) } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem("appearance.is_splash_enabled", localizedString(R.string.w16a_dir_use_splash, "使用开屏壁纸"), SettingsRootCategory.APPEARANCE_THEME, "appearance_splash_icon", { context -> com.android.purebilibili.core.store.SettingsManager.isSplashEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.APPEARANCE),
    PlaybackSettingItem("appearance.back_to_top_button_enabled", localizedString(R.string.w16a_dir_scroll_top, "显示一键回顶"), SettingsRootCategory.HOME_RECOMMENDATION, "home_browsing", { context -> com.android.purebilibili.core.store.BackToTopSettingsStore.isEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("animation.skeleton_breathing_enabled", localizedString(R.string.animation_title_skeleton, "加载占位动画"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context -> com.android.purebilibili.core.store.SkeletonSettingsStore.breathingEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ANIMATION),
    PlaybackSettingItem(
        settingId = HOME_FEED_SOURCES_SETTING_ID,
        title = HOME_FEED_SOURCES_TITLE,
        page = SettingsRootCategory.HOME_RECOMMENDATION,
        sectionKey = "home_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.SettingsManager.getFeedSources(context).map(::formatFeedSourcesSummary)
        },
        aliases = listOf("推荐来源", "推荐源", "网页端", "手机端", "PC端", "桌面端", "合并推荐", "混合推荐", "交错推荐"),
        target = SettingsSearchTarget.HOME_FEED,
        openCategory = true,
    ),
    PlaybackSettingItem("home.incremental_timeline_refresh_enabled", localizedString(R.string.w16a_dir_dyn_keep_list, "动态刷新保留当前列表"), SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.SettingsManager.getIncrementalTimelineRefresh(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED, openCategory = true),
    PlaybackSettingItem("home.dynamic_image_preview_text_visible", localizedString(R.string.w16a_dir_dyn_img_text, "看动态图片时显示文字"), SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.SettingsManager.getDynamicImagePreviewTextVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED, openCategory = true),
    PlaybackSettingItem("home.dynamic_comment_preview_visible", localizedString(R.string.w16a_dir_dyn_reply_hint, "显示动态评论提示"), SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.home.DynamicSettingsStore.observeCommentPreviewVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED, openCategory = true, aliases = listOf("动态评论摘要", "动态评论预览", "相关评论")),
    PlaybackSettingItem("home.dynamic_up_list_visible", localizedString(R.string.w16a_dir_dyn_up_strip, "显示动态UP主头像栏"), SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.home.DynamicSettingsStore.observeUpListVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED, openCategory = true),
    PlaybackSettingItem(
        settingId = "home.dynamic_up_list_show_self",
        title = "在头像栏显示「我」",
        page = SettingsRootCategory.HOME_RECOMMENDATION,
        sectionKey = "home_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.home.DynamicSettingsStore.observeUpListShowSelf(context)
                .map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("动态头像栏显示我", "隐藏我", "不显示我", "本人头像", "动态自己", "显示已隐藏"),
        target = SettingsSearchTarget.HOME_FEED,
        openCategory = true,
    ),
    PlaybackSettingItem(
        settingId = "home.live_tab_unified_search",
        title = "直播区使用统一搜索",
        page = SettingsRootCategory.HOME_RECOMMENDATION,
        sectionKey = "home_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.home.HomeSettingsStore.observeLiveTabUnifiedSearch(context)
                .map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("直播搜索", "统一搜索", "直播区搜索", "通用搜索", "房间和主播", "搜索栏", "live search", "unified search"),
        target = SettingsSearchTarget.HOME_FEED,
        openCategory = true,
    ),
    PlaybackSettingItem(
        settingId = "home.search_history_visible_limit",
        title = "搜索历史默认展示条数",
        page = SettingsRootCategory.HOME_RECOMMENDATION,
        sectionKey = "home_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.home.HomeSettingsStore.observeSearchHistoryVisibleLimit(context)
                .map { if (it == 0) "不限制" else "$it 条" }
        },
        aliases = listOf("搜索历史", "搜索历史条数", "搜索历史数量", "历史盒子", "搜索发现", "历史高度", "search history limit"),
        target = SettingsSearchTarget.HOME_FEED,
        openCategory = true,
    ),
    PlaybackSettingItem(
        settingId = "home.recommend_dedupe_max_impressions",
        title = "首页推荐去重次数上限",
        page = SettingsRootCategory.HOME_RECOMMENDATION,
        sectionKey = "home_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.home.HomeSettingsStore.observeRecommendDedupeConfig(context)
                .map { if (it.maxImpressions == 0) "关闭" else "${it.maxImpressions} 次" }
        },
        aliases = listOf("推荐去重", "重复视频", "去重次数", "推荐次数上限", "重复推荐", "刷到次数", "recommend dedupe"),
        target = SettingsSearchTarget.HOME_FEED,
        openCategory = true,
    ),
    PlaybackSettingItem(
        settingId = "home.recommend_dedupe_cooldown_days",
        title = "推荐去重冷却天数",
        page = SettingsRootCategory.HOME_RECOMMENDATION,
        sectionKey = "home_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.home.HomeSettingsStore.observeRecommendDedupeConfig(context)
                .map { "${it.cooldownDays} 天" }
        },
        aliases = listOf("去重天数", "冷却天数", "去重时间", "清零天数", "清空去重记录", "recommend cooldown"),
        target = SettingsSearchTarget.HOME_FEED,
        openCategory = true,
    ),
    PlaybackSettingItem(
        settingId = "home.recommend_dedupe_show_count_badge",
        title = "显示推荐次数角标",
        page = SettingsRootCategory.HOME_RECOMMENDATION,
        sectionKey = "home_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.home.HomeSettingsStore.observeRecommendDedupeConfig(context)
                .map { if (it.showCountBadge) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("推荐次数", "数字标", "角标", "推荐计数", "次数标记", "recommend count badge"),
        target = SettingsSearchTarget.HOME_FEED,
        openCategory = true,
    ),
    PlaybackSettingItem("home.dynamic_up_update_red_dot_visible", localizedString(R.string.feed_dynamic_up_update_red_dot_title, "UP更新红点"), SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.home.DynamicSettingsStore.observeUpUpdateRedDotVisible(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, aliases = listOf("UP主更新红点", "动态红点", "更新红点", "未读红点", "关闭红点", "隐藏红点"), target = SettingsSearchTarget.HOME_FEED, openCategory = true),
    PlaybackSettingItem("home.dynamic_top_bar_collapse_on_scroll", localizedString(R.string.w16a_dir_dyn_hide_top, "浏览动态时收起顶部栏"), SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.SettingsManager.getDynamicTopBarCollapseOnScroll(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.HOME_FEED, openCategory = true),
    PlaybackSettingItem("privacy.search_hot_control", localizedString(R.string.w16a_dir_srch_trending, "显示大家都在搜"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_search_display", { context -> com.android.purebilibili.core.store.SettingsManager.getSearchLandingSectionVisible(context, 0).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("privacy.search_history_control", localizedString(R.string.w16a_dir_srch_history, "显示搜索历史"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_search_display", { context -> com.android.purebilibili.core.store.SettingsManager.getSearchLandingSectionVisible(context, 1).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("privacy.search_discover_control", localizedString(R.string.w16a_dir_srch_discover, "显示搜索发现"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_search_display", { context -> com.android.purebilibili.core.store.SettingsManager.getSearchLandingSectionVisible(context, 2).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("privacy.search_suggestions_enabled", localizedString(R.string.w16a_dir_srch_personal, "个性化搜索推荐"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_search_display", { context -> com.android.purebilibili.core.store.SettingsManager.getSearchSuggestionsEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem(
        settingId = "privacy.link_preview_enabled",
        title = localizedString(R.string.w16a_dir_link_preview, "链接即时预览"),
        page = SettingsRootCategory.PRIVACY_PERMISSION,
        sectionKey = "privacy_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.SettingsManager.getLinkPreviewEnabled(context)
                .map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("链接预览", "网页预览", "外链预览", "短链预览"),
        target = SettingsSearchTarget.PRIVACY_PERMISSION,
        openCategory = true,
    ),
    PlaybackSettingItem(
        settingId = "privacy.link_preview_scope",
        title = localizedString(R.string.link_preview_scope_title, "链接预览范围"),
        page = SettingsRootCategory.PRIVACY_PERMISSION,
        sectionKey = "privacy_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.SettingsManager.getLinkPreviewScope(context)
                .map { scope ->
                    when (scope) {
                        com.android.purebilibili.core.store.SettingsManager.LinkPreviewScope.ALL_PUBLIC ->
                            localizedString(R.string.link_preview_scope_all, "全部公开链接")
                        com.android.purebilibili.core.store.SettingsManager.LinkPreviewScope.BILIBILI_ONLY ->
                            localizedString(R.string.link_preview_scope_bilibili, "仅 B 站站内链接")
                    }
                }
        },
        aliases = listOf("仅B站", "站内链接", "外链预览", "链接范围", "link preview scope"),
        target = SettingsSearchTarget.PRIVACY_PERMISSION,
        openCategory = true,
    ),
    PlaybackSettingItem(
        settingId = "privacy.link_preview_load_mode",
        title = localizedString(R.string.link_preview_load_mode_title, "链接预览加载时机"),
        page = SettingsRootCategory.PRIVACY_PERMISSION,
        sectionKey = "privacy_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.SettingsManager.getLinkPreviewLoadMode(context)
                .map { mode ->
                    when (mode) {
                        com.android.purebilibili.core.store.SettingsManager.LinkPreviewLoadMode.AUTO ->
                            localizedString(R.string.link_preview_load_auto, "自动加载")
                        com.android.purebilibili.core.store.SettingsManager.LinkPreviewLoadMode.WIFI_ONLY ->
                            localizedString(R.string.link_preview_load_wifi, "仅 Wi-Fi 自动")
                        com.android.purebilibili.core.store.SettingsManager.LinkPreviewLoadMode.MANUAL ->
                            localizedString(R.string.link_preview_load_manual, "手动点击加载")
                    }
                }
        },
        aliases = listOf("仅Wi-Fi", "仅WiFi", "手动加载", "省流量预览", "点击预览", "link preview load mode"),
        target = SettingsSearchTarget.PRIVACY_PERMISSION,
        openCategory = true,
    ),
    PlaybackSettingItem("privacy.privacy_mode_enabled", localizedString(R.string.w16a_dir_incognito, "不记录历史"), SettingsRootCategory.PRIVACY_PERMISSION, "privacy_options", { context -> com.android.purebilibili.core.store.SettingsManager.getPrivacyModeEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.PRIVACY_PERMISSION, openCategory = true),
    PlaybackSettingItem("privacy.privacy_content_authentication_enabled", localizedString(R.string.w16a_dir_privacy_auth, "进入隐私内容时验证"), SettingsRootCategory.PRIVACY_PERMISSION, "privacy_options", { context -> com.android.purebilibili.core.store.SettingsManager.getPrivacyContentAuthenticationEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.PRIVACY_PERMISSION, openCategory = true),
    PlaybackSettingItem(
        settingId = TELEMETRY_GLOBAL_SETTING_ID,
        title = localizedString(R.string.telemetry_section_title, "遥测与数据收集"),
        page = SettingsRootCategory.PRIVACY_PERMISSION,
        sectionKey = "privacy_options",
        observeValue = { context ->
            kotlinx.coroutines.flow.combine(
                com.android.purebilibili.core.store.SettingsManager.getCrashTrackingEnabled(context),
                com.android.purebilibili.core.store.SettingsManager.getAnalyticsEnabled(context),
            ) { crash, analytics ->
                when {
                    crash && analytics -> localizedString(R.string.notify_enabled, "已开启")
                    crash -> localizedString(R.string.w16a_dir_crash_only, "仅崩溃报告")
                    analytics -> localizedString(R.string.w16a_dir_analytics_only, "仅使用统计")
                    else -> localizedString(R.string.w9v_already_off, "已关闭")
                }
            }
        },
        aliases = listOf("遥测", "数据收集", "匿名统计", "关闭遥测", "收集信息", "Firebase"),
        target = SettingsSearchTarget.PRIVACY_PERMISSION,
        openCategory = true,
    ),
    PlaybackSettingItem("diagnostics.crash_tracking_enabled", localizedString(R.string.w16a_dir_crash_enabled, "记录崩溃信息"), SettingsRootCategory.PRIVACY_PERMISSION, "privacy_options", { context -> com.android.purebilibili.core.store.SettingsManager.getCrashTrackingEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.PRIVACY_PERMISSION, openCategory = true),
    PlaybackSettingItem("diagnostics.analytics_enabled", localizedString(R.string.w16a_dir_analytics_enabled, "使用情况统计"), SettingsRootCategory.PRIVACY_PERMISSION, "privacy_options", { context -> com.android.purebilibili.core.store.SettingsManager.getAnalyticsEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.PRIVACY_PERMISSION, openCategory = true),
    PlaybackSettingItem("diagnostics.enhanced_diagnostic_logging_enabled", localizedString(R.string.w16a_dir_verbose_log, "详细运行日志"), SettingsRootCategory.PLAYER_DIAGNOSTICS, "diagnostics_options", { context -> com.android.purebilibili.core.store.SettingsManager.getEnhancedDiagnosticLoggingEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.DIAGNOSTICS, openCategory = true),
    PlaybackSettingItem(
        settingId = "diagnostics.foldable_unfold_diagnostics",
        title = localizedString(R.string.animation_foldable_unfold_diag_sheet_title, "折叠屏动效诊断"),
        page = SettingsRootCategory.PLAYER_DIAGNOSTICS,
        sectionKey = "diagnostics_options",
        observeValue = null,
        aliases = listOf("折叠屏诊断", "铰链诊断", "折叠屏动效排查", "Duo诊断", "小米折叠屏", "传感器诊断", "折痕诊断"),
        target = SettingsSearchTarget.DIAGNOSTICS,
        openCategory = true,
    ),
    PlaybackSettingItem("help.auto_check_update_enabled", localizedString(R.string.w16a_dir_auto_update, "自动检查更新"), SettingsRootCategory.SYSTEM_ABOUT, "help_options", { context -> com.android.purebilibili.core.store.SettingsManager.getAutoCheckAppUpdate(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ABOUT_SUPPORT, openCategory = true),
    PlaybackSettingItem(
        settingId = "help.github_mirror_enabled",
        title = localizedString(R.string.w16a_dir_use_mirror, "使用镜像源"),
        page = SettingsRootCategory.SYSTEM_ABOUT,
        sectionKey = "help_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.SettingsManager.getAppUpdateMirrorPreference(context)
                .map { if (it.enabled) localizedString(R.string.w16a_dir_on_source_fmt, "开启 · ${it.source.label}", it.source.label) else "关闭" }
        },
        aliases = listOf("镜像源", "下载镜像源", "镜像下载", "GitHub镜像", "GitHub加速", "GHFast", "GH-Proxy", "HiWiki", "自定义源", "mirror"),
        target = SettingsSearchTarget.ABOUT_SUPPORT,
        openCategory = true,
    ),
    PlaybackSettingItem("help.easter_egg_enabled", localizedString(R.string.w16a_dir_easter_eggs, "趣味彩蛋"), SettingsRootCategory.SYSTEM_ABOUT, "help_options", { context -> com.android.purebilibili.core.store.SettingsManager.getEasterEggEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ABOUT_SUPPORT, openCategory = true),
    PlaybackSettingItem("playback.video_codec_preference", localizedString(R.string.pb_title_video_codec_preference, "优先使用"), SettingsRootCategory.VIDEO_DECODER, SettingsSearchFocusIds.PLAYBACK_DECODER, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoCodec(context).map { when (it) { "avc1" -> "AVC"; "hev1" -> "HEVC"; "av01" -> "AV1"; else -> it } } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.video_second_codec_preference", localizedString(R.string.pb_title_video_second_codec_preference, "无法播放时改用"), SettingsRootCategory.VIDEO_DECODER, SettingsSearchFocusIds.PLAYBACK_DECODER, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoSecondCodec(context).map { when (it) { "avc1" -> "AVC"; "hev1" -> "HEVC"; "av01" -> "AV1"; else -> it } } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.mini_player_mode", localizedString(R.string.pb_title_mini_player_mode, "离开播放页后的方式"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager .getMiniPlayerMode(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.music_player_ui_style", localizedString(R.string.pb_title_music_player_ui_style, "听视频界面"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager.getMusicPlayerUiStyle(context).map { it.label } }, aliases = listOf("播客随听", "专辑封面", "纯歌词页", "无唱片歌词", "无唱片", "听视频样式", "听视频布局"), target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.podcast_video_preview_enabled", localizedString(R.string.w16a_dir_podcast_preview, "播客随听卡片视频预览"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.AudioLyricsSettingsStore.observePodcastVideoPreviewEnabled(context).map { if (it) localizedString(R.string.w9u_podcast_card_preview_short, "卡片视频预览") else localizedString(R.string.w9u_podcast_card_cover_short, "仅音频封面") } }, aliases = listOf("仅音频封面", "卡片视频预览", "播客画面", "播客视频预览", "听视频解码视频轨"), target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.music_lyrics_ui_style", localizedString(R.string.pb_title_music_lyrics_ui_style, "听视频歌词界面"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.SettingsManager.getMusicLyricsUiStyle(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.music_theme_color_mode", localizedString(R.string.pm_aud_theme_color_title, "听视频背景主题色"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER, { context -> com.android.purebilibili.core.store.AudioLyricsSettingsStore.observeThemeColorMode(context).map { it.label } }, aliases = listOf("听视频主题色", "听视频颜色", "背景主题色", "自定义颜色", "听视频背景"), target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.wifi_quality", localizedString(R.string.pb_title_wifi_quality, "无线网络默认画质"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_NETWORK, { context -> com.android.purebilibili.core.store.SettingsManager .getWifiQuality(context).map { resolveSelectionLabel(resolveDefaultPlaybackQualityOptions(), it, "720P") } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.mobile_quality", localizedString(R.string.pb_title_mobile_quality, "移动网络默认画质"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_NETWORK, { context -> com.android.purebilibili.core.store.SettingsManager .getMobileQuality(context).map { resolveSelectionLabel(resolveDefaultPlaybackQualityOptions(), it, "720P") } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.data_saver_mode", localizedString(R.string.pb_title_data_saver_mode, "省流量模式"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_DATA_SAVER, { context -> com.android.purebilibili.core.store.SettingsManager .getDataSaverMode(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.player_insight_mode", localizedString(R.string.pb_title_player_insight_mode, "显示播放信息"), SettingsRootCategory.PLAYER_DIAGNOSTICS, SettingsSearchFocusIds.PLAYBACK_DEBUG, { context -> com.android.purebilibili.core.store.SettingsManager.getPlayerInsightMode(context).map { when (it.toString()) { "OFF" -> localizedString(R.string.w15_off, "关闭"); "SMART" -> localizedString(R.string.pb_insight_smart, "智能显示"); "ALWAYS" -> localizedString(R.string.pb_insight_always, "始终显示"); else -> it.toString() } } }, aliases = listOf("实时数据", "关闭实时数据", "隐藏实时数据", "播放统计", "编码信息", "码率信息"), target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.playback_completion_behavior", localizedString(R.string.pb_title_playback_completion_behavior, "视频播完后"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getPlaybackCompletionBehavior(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.subtitle_appearance", com.android.purebilibili.feature.video.ui.components.SUBTITLE_APPEARANCE_TITLE, SettingsRootCategory.PLAYBACK_QUALITY,
        SettingsSearchFocusIds.PLAYBACK_INTERACTION, null,
        aliases = listOf("字幕自定义", "字幕字体", "字幕颜色", "字幕描边", "字幕字号", "导入字体"),
        target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.subtitle_auto_preference", localizedString(R.string.pb_title_subtitle_auto_preference, "自动启用字幕"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_INTERACTION, { context -> com.android.purebilibili.core.store.SettingsManager .getSubtitleAutoPreference(context).map { when (it.toString()) { "OFF" -> localizedString(R.string.w15_off, "关闭"); "ON" -> localizedString(R.string.vp_ov_enable, "开启"); "WITHOUT_AI" -> localizedString(R.string.pb_sub_opt_without_ai, "非 AI"); "AUTO" -> localizedString(R.string.w12_auto, "自动"); "CHINESE_ONLY" -> localizedString(R.string.pb_sub_opt_zh, "仅中文"); else -> it.toString() } } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.video_tag_size_preset", localizedString(R.string.pb_title_video_tag_size_preset, "视频标签大小"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getVideoTagSizePreset(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.comment_collapsed_reply_preview_limit", localizedString(R.string.pb_title_comment_collapsed_reply_preview_limit, "评论回复预览"), SettingsRootCategory.COMMENTS_CONTENT, SettingsSearchFocusIds.PLAYBACK_COMMENTS, { context -> com.android.purebilibili.core.store.SettingsManager .getCommentCollapsedReplyPreviewLimit(context).map { when (it.toString()) { "3" -> localizedString(R.string.w16a_count_3, "3条"); "5" -> localizedString(R.string.w16a_count_5, "5条"); "8" -> localizedString(R.string.w16a_count_8, "8条"); "10" -> localizedString(R.string.w16a_count_10, "10条"); else -> it.toString() } } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.seek_forward_seconds", localizedString(R.string.w9v_seek_forward_sec_label, "快进秒数（双击右侧）"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getSeekForwardSeconds(context).map { it.toString() } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.seek_backward_seconds", localizedString(R.string.w9v_seek_backward_sec_label, "后退秒数（双击左侧）"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getSeekBackwardSeconds(context).map { it.toString() } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.portrait_player_collapse_mode", localizedString(R.string.pb_title_portrait_player_collapse_mode, "浏览时缩小视频"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getPortraitPlayerCollapseMode(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.tablet_comment_panel_width_preset", localizedString(R.string.pb_title_tablet_comment_panel_width_preset, "平板评论区宽度"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getTabletCommentPanelWidthPreset(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.tablet_secondary_default_tab", localizedString(R.string.pb_title_tablet_secondary_default_tab, "大屏右侧默认显示"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getTabletSecondaryDefaultTab(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem(
        "playback.tablet_secondary_danmaku_actions_enabled",
        localizedString(R.string.pb_title_tablet_secondary_danmaku_actions_enabled, "大屏右栏弹幕按钮"),
        SettingsRootCategory.FULLSCREEN_GESTURE,
        SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
        { context ->
            com.android.purebilibili.core.store.SettingsManager
                .getTabletSecondaryDanmakuActionsEnabled(context)
                .map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") }
        },
        aliases = listOf("发送弹幕", "弹幕开关", "隐藏弹幕按钮", "大屏分栏"),
        target = SettingsSearchTarget.PLAYBACK,
    ),
    PlaybackSettingItem("playback.fullscreen_mode", localizedString(R.string.pb_title_fullscreen_mode, "默认全屏方向"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getFullscreenMode(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.fullscreen_aspect_ratio", localizedString(R.string.pb_title_fullscreen_aspect_ratio, "固定全屏比例"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getFullscreenAspectRatio(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.video_ambient_settings.strength", localizedString(R.string.pb_title_video_ambient_settings_strength, "环境光强度"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getVideoAmbientSettings(context).map { it.strength }.map { when (it.toString()) { "0" -> localizedString(R.string.pb_ambient_soft, "柔和"); "1" -> localizedString(R.string.w15_tw_curve_std, "标准"); "2" -> localizedString(R.string.pb_ambient_strong, "强烈"); else -> it.toString() } } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.video_ambient_settings.power_saving", localizedString(R.string.pb_title_video_ambient_settings_power_saving, "环境光省电模式"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getVideoAmbientSettings(context).map { it.powerSaving }.map { when (it.toString()) { "false" -> localizedString(R.string.w12_auto, "自动"); "true" -> localizedString(R.string.pb_ambient_power_eco, "省电"); else -> it.toString() } } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.app_screenshot_gesture_mode", localizedString(R.string.pb_title_app_screenshot_gesture_mode, "截图触发方式"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getAppScreenshotGestureMode(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.app_screenshot_capture_mode", localizedString(R.string.pb_title_app_screenshot_capture_mode, "截图范围"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager.getAppScreenshotCaptureMode(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("playback.bottom_progress_behavior", localizedString(R.string.pb_title_bottom_progress_behavior, "底部进度条展示"), SettingsRootCategory.FULLSCREEN_GESTURE, SettingsSearchFocusIds.PLAYBACK_FULLSCREEN, { context -> com.android.purebilibili.core.store.SettingsManager .getBottomProgressBehavior(context).map { it.label } }, target = SettingsSearchTarget.PLAYBACK),
    PlaybackSettingItem("appearance.app_list_item_style", localizedString(R.string.w16a_dir_list_item_style, "列表条目样式"), SettingsRootCategory.APPEARANCE_THEME, "appearance_display_mode", null, target = SettingsSearchTarget.APPEARANCE, readState = { state -> state.appListItemStyle.toString() }),
    PlaybackSettingItem(
        "appearance.theme_switch_transition_style",
        localizedString(R.string.appearance_theme_switch_transition_title, "主题切换转场"),
        SettingsRootCategory.APPEARANCE_THEME,
        "appearance_display_mode",
        { context -> com.android.purebilibili.core.store.SettingsManager.getThemeSwitchTransitionStyle(context).map { it.label } },
        aliases = listOf("主题转场", "切换动画", "径向揭示", "柔和淡入", "无转场"),
        target = SettingsSearchTarget.APPEARANCE,
    ),
    PlaybackSettingItem("appearance.app_icon_style", localizedString(R.string.appearance_icon_style_title, "图标样式"), SettingsRootCategory.APPEARANCE_THEME, "appearance_display_mode", null, target = SettingsSearchTarget.APPEARANCE, readState = { state -> resolveAppIconStyleOptions().first { it.value == state.appIconStyle }.label }),
    PlaybackSettingItem(
        SETTINGS_ICON_GLYPHS_SETTING_ID,
        localizedString(R.string.appearance_settings_icon_glyphs_title, "设置图标字形"),
        SettingsRootCategory.APPEARANCE_THEME,
        "appearance_display_mode",
        observeValue = null,
        aliases = listOf("Phosphor", "原版图标", "settings icon glyphs", "original icons"),
        target = SettingsSearchTarget.APPEARANCE,
    ),
    PlaybackSettingItem("appearance.single_choice_presentation", localizedString(R.string.w16a_dir_popup_style, "选项弹窗样式"), SettingsRootCategory.APPEARANCE_THEME, "appearance_display_mode", { context -> com.android.purebilibili.core.store.SettingsManager.getSingleChoicePresentation(context).map { it.toString() } }, target = SettingsSearchTarget.APPEARANCE),
    PlaybackSettingItem(
        "appearance.app_orientation_policy",
        localizedString(R.string.appearance_app_orientation_policy_title, "应用方向策略"),
        SettingsRootCategory.APPEARANCE_THEME,
        "appearance_display_mode",
        { context ->
            com.android.purebilibili.core.store.SettingsManager.getAppOrientationPolicy(context).map { it.label }
        },
        aliases = listOf("应用方向", "方向策略", "锁定横屏", "全局横屏", "跟随系统", "屏幕方向", "横屏模式", "orientation", "lock landscape"),
        target = SettingsSearchTarget.APPEARANCE,
    ),
    PlaybackSettingItem(
        "appearance.hide_global_status_bar",
        localizedString(R.string.appearance_hide_global_status_bar_title, "隐藏系统状态栏"),
        SettingsRootCategory.APPEARANCE_THEME,
        "appearance_display_mode",
        { context ->
            com.android.purebilibili.core.store.SettingsManager.getHideGlobalStatusBar(context).map {
                if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭")
            }
        },
        aliases = listOf("全局状态栏", "隐藏通知栏", "隐藏状态栏", "关闭状态栏", "status bar", "hide status bar"),
        target = SettingsSearchTarget.APPEARANCE,
    ),
    PlaybackSettingItem("appearance.md3_color_source", localizedString(R.string.appearance_color_source_title, "主题颜色来源"), SettingsRootCategory.APPEARANCE_THEME, "appearance_theme_color", null, target = SettingsSearchTarget.APPEARANCE, readState = { state -> state.md3ColorSource.label }),
    PlaybackSettingItem("appearance.app_font_size_preset", localizedString(R.string.w10v_font_size, "字体大小"), SettingsRootCategory.APPEARANCE_THEME, "appearance_text_size", null, target = SettingsSearchTarget.APPEARANCE, readState = { state -> state.appFontSizePreset.label }),
    PlaybackSettingItem("appearance.app_font_weight_preset", localizedString(R.string.w16a_dir_font_weight, "文字粗细"), SettingsRootCategory.APPEARANCE_THEME, "appearance_text_size", null, target = SettingsSearchTarget.APPEARANCE, readState = { state -> state.appFontWeightPreset.label }),
    PlaybackSettingItem("appearance.app_line_height_preset", localizedString(R.string.appearance_setting_line_height_title, "正文行距"), SettingsRootCategory.APPEARANCE_THEME, "appearance_text_size", null, aliases = listOf("行距", "行高", "正文行高", "评论行距", "简介行距"), target = SettingsSearchTarget.APPEARANCE, readState = { state -> state.appLineHeightPreset.label }),
    PlaybackSettingItem("appearance.app_reading_font_size_preset", localizedString(R.string.appearance_setting_reading_font_size_title, "评论与简介字号"), SettingsRootCategory.APPEARANCE_THEME, "appearance_text_size", null, aliases = listOf("评论字号", "简介字号", "评论区字体", "视频简介字体", "正文阅读字号"), target = SettingsSearchTarget.APPEARANCE, readState = { state -> state.appReadingFontSizePreset.label }),
    PlaybackSettingItem(
        "appearance.app_ui_scale_preset", localizedString(R.string.appearance_setting_ui_scale_title, "界面缩放"), SettingsRootCategory.APPEARANCE_THEME, "appearance_text_size", null,
        target = SettingsSearchTarget.APPEARANCE,
        readState = { state ->
            if (state.appDpiOverridePercent > 0) "${state.appDpiOverridePercent}%" else state.appUiScalePreset.label
        },
    ),
    PlaybackSettingItem(GRID_WIDE_PORTRAIT_SETTING_ID, "宽屏竖屏列数", SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeSettings(context).map { if (it.gridColumnCountWidePortrait == 0) "自动" else localizedString(R.string.w16a_cols_fmt, "${it.gridColumnCountWidePortrait} 列", it.gridColumnCountWidePortrait) } }, aliases = listOf("平板竖屏", "竖屏三列", "内屏竖屏"), target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.grid_column_count", "宽屏横屏列数", SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeSettings(context).map { if (it.gridColumnCount == 0) "自动" else localizedString(R.string.w16a_cols_fmt, "${it.gridColumnCount} 列", it.gridColumnCount) } }, aliases = listOf("网格列数", "平板列数", "内屏列数", "横屏四列"), target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_feed_card_width_preset", localizedString(R.string.w16a_dir_rec_card_width, "推荐卡片宽度"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", null, target = SettingsSearchTarget.HOME_FEED, readState = { state -> state.homeFeedCardWidthPreset.toString() }),
    PlaybackSettingItem("appearance.home_feed_card_style", localizedString(R.string.home_settings_card_ratio_title, "卡片封面比例"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeFeedCardStyle(context).map { it.label } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.single_column_card_style", localizedString(R.string.home_settings_single_column_style_title, "单列样式"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeSettings(context).map { settings -> localizedString(if (settings.singleColumnCardStyle == com.android.purebilibili.core.store.SingleColumnCardStyle.LARGE_COVER) R.string.home_settings_single_column_style_large_cover else R.string.home_settings_single_column_style_horizontal, if (settings.singleColumnCardStyle == com.android.purebilibili.core.store.SingleColumnCardStyle.LARGE_COVER) "大封面" else "横向列表") } }, aliases = listOf("大封面", "单列大封面", "横向列表"), target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_duration_style", localizedString(R.string.w16a_dir_dur_style, "首页视频时长"), SettingsRootCategory.HOME_RECOMMENDATION, "home_list", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeDurationStyle(context).map { it.label } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_wallpaper_effect_mode", localizedString(R.string.w16a_dir_wp_effect, "壁纸效果"), SettingsRootCategory.HOME_RECOMMENDATION, "home_wallpaper", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeWallpaperEffectMode(context).map { it.toString() } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.home_wallpaper_effect_scope", localizedString(R.string.w16a_dir_wp_scope, "壁纸作用范围"), SettingsRootCategory.HOME_RECOMMENDATION, "home_wallpaper", { context -> com.android.purebilibili.core.store.SettingsManager.getHomeWallpaperEffectScope(context).map { it.toString() } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("appearance.common_list_header_collapse_mode", localizedString(R.string.w16a_dir_list_header, "列表顶栏显示"), SettingsRootCategory.HOME_RECOMMENDATION, "home_browsing", { context -> com.android.purebilibili.core.store.SettingsManager.getCommonListHeaderCollapseMode(context).map { it.toString() } }, target = SettingsSearchTarget.HOME_FEED),
    PlaybackSettingItem("navigation.visibility_mode", localizedString(R.string.w13_sub_display_mode, "显示模式"), SettingsRootCategory.NAVIGATION_INTERACTION, "navigation_display", { context -> com.android.purebilibili.core.store.SettingsManager.getBottomBarVisibilityMode(context).map { it.toString() } }, target = SettingsSearchTarget.BOTTOM_BAR),
    PlaybackSettingItem("playback.playback_cdn_preference", "网络与线路", SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_NETWORK, { context -> com.android.purebilibili.core.store.SettingsManager.getPlaybackCdnPreference(context).map { com.android.purebilibili.feature.plugin.PlaybackCdnPreference.fromStorageValue(it).displayName } }, aliases = listOf("CDN", "播放线路", "CDN 测速", "自动优选", "海外节点", "并发加速", "网络代理", "代理", "代理地址", "http代理", "proxy", "直播CDN", "DoH", "DNS", "加密DNS")),
    PlaybackSettingItem("playback.default_audio_quality", localizedString(R.string.pb_title_default_audio_quality, "默认音质"), SettingsRootCategory.PLAYBACK_QUALITY, SettingsSearchFocusIds.PLAYBACK_NETWORK, { context -> com.android.purebilibili.core.store.player.PlayerSettingsStore.getDefaultAudioQuality(context).map { resolveSelectionLabel(resolveDefaultAudioQualityOptions(it), normalizeDefaultAudioQualityOption(it), localizedString(R.string.pb_follow_last, "跟随上次")) } }),
) + listOf(
    PlaybackSettingItem(LIQUID_GLASS_SCENES_SETTING_ID, LIQUID_GLASS_SCENES_TITLE, SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass",
        { context -> com.android.purebilibili.core.store.SettingsManager.getLiquidGlassScenes(context).map { settings -> "${com.android.purebilibili.core.ui.AppLiquidGlassScene.entries.count(settings::isEnabled)}/${com.android.purebilibili.core.ui.AppLiquidGlassScene.entries.size}" } },
        aliases = listOf("玻璃场景", "独立玻璃", "仅底栏玻璃", "横屏玻璃", "竖屏玻璃"), target = SettingsSearchTarget.ANIMATION),
) + com.android.purebilibili.core.ui.AppLiquidGlassScene.entries.map { scene ->
    PlaybackSettingItem(scene.settingId, scene.title, SettingsRootCategory.ANIMATION_HAPTICS, "animation_glass",
        { context -> kotlinx.coroutines.flow.combine(
            com.android.purebilibili.core.store.SettingsManager.getAndroidNativeLiquidGlassEnabled(context),
            com.android.purebilibili.core.store.SettingsManager.getLiquidGlassScenes(context),
        ) { master, settings -> if (!master) localizedString(R.string.w16a_dir_master_off, "总开关已关闭") else if (settings.isEnabled(scene)) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } },
        aliases = listOf("液态玻璃", scene.description), target = SettingsSearchTarget.ANIMATION)
} + com.android.purebilibili.core.ui.AppHapticScene.entries.map { scene ->
    PlaybackSettingItem(scene.settingId, scene.title, SettingsRootCategory.ANIMATION_HAPTICS, "animation_page",
        { context -> kotlinx.coroutines.flow.combine(
            com.android.purebilibili.core.store.SettingsManager.getHapticFeedbackEnabled(context),
            com.android.purebilibili.core.store.SettingsManager.getHapticSettings(context),
        ) { master, settings -> if (!master) localizedString(R.string.w16a_dir_master_off, "总开关已关闭") else if (settings.isEnabled(scene)) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } },
        aliases = listOf("振动", "震动", "触感", scene.description), target = SettingsSearchTarget.ANIMATION)
} + listOf(
    PlaybackSettingItem("animation.status_pill_enabled", "顶置状态胶囊", SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context -> com.android.purebilibili.core.store.SettingsManager.getStatusPillEnabled(context).map { if (it) "开启" else "关闭" } }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("状态胶囊", "灵动胶囊", "轻提示", "Toast", "顶部提示")),
    PlaybackSettingItem("animation.modal_sheet_depth_enabled", "弹窗底层景深退让", SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context -> com.android.purebilibili.core.store.SettingsManager.getModalSheetDepthEnabled(context).map { if (it) "开启" else "关闭" } }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("景深退让", "底部弹窗缩放", "背景缩放", "弹窗景深")),
    PlaybackSettingItem("animation.interactive_ime_scroll_enabled", "跟手推拉软键盘", SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context -> com.android.purebilibili.core.store.SettingsManager.getInteractiveImeScrollEnabled(context).map { if (it) "开启" else "关闭" } }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("推拉键盘", "跟手键盘", "软键盘手势", "IME", "输入法跟手")),
    PlaybackSettingItem("animation.seek_preview_pendulum_enabled", "进度条预览惯性倾斜", SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context -> com.android.purebilibili.core.store.SettingsManager.getSeekPreviewPendulumEnabled(context).map { if (it) "开启" else "关闭" } }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("进度条倾斜", "预览气泡摆动", "惯性倾斜", "拖动预览")),
    PlaybackSettingItem("animation.comment_sort_blur_enabled", localizedString(R.string.animation_title_comment_sort_blur, "评论区切换模糊动画"), SettingsRootCategory.ANIMATION_HAPTICS, "animation_page", { context -> com.android.purebilibili.core.store.SettingsManager.getCommentSortBlurEnabled(context).map { if (it) localizedString(R.string.vp_ov_enable, "开启") else localizedString(R.string.w15_off, "关闭") } }, target = SettingsSearchTarget.ANIMATION, aliases = listOf("评论区模糊", "评论切换模糊", "评论排序柔焦", "评论骨架屏", "骨架加载动画")),
    PlaybackSettingItem("home.dynamic_up_list_sort_mode", "动态UP主排序方式", SettingsRootCategory.HOME_RECOMMENDATION, "home_options", { context -> com.android.purebilibili.core.store.home.DynamicSettingsStore.observeUpListSortMode(context).map { it.label } }, aliases = listOf("红点优先", "有更新优先", "头像栏排序", "UP主排序", "最近活跃", "按名称排序"), target = SettingsSearchTarget.HOME_FEED, openCategory = true),
    PlaybackSettingItem(
        settingId = "home.dynamic_return_auto_refresh_minutes",
        title = "回到动态自动刷新",
        page = SettingsRootCategory.HOME_RECOMMENDATION,
        sectionKey = "home_options",
        observeValue = { context ->
            com.android.purebilibili.core.store.home.DynamicSettingsStore
                .observeReturnAutoRefreshMinutes(context)
                .map(com.android.purebilibili.core.store.home.DynamicSettingsStore::formatReturnAutoRefreshMinutesLabel)
        },
        aliases = listOf("动态自动刷新", "离开动态刷新", "动态更新回顶", "返回动态刷新", "前往最新动态"),
        target = SettingsSearchTarget.HOME_FEED,
        openCategory = true,
    ),
    PlaybackSettingItem(
        settingId = "privacy.search_autocomplete_enabled",
        title = "搜索框下拉联想",
        page = SettingsRootCategory.NAVIGATION_INTERACTION,
        sectionKey = "navigation_search_display",
        observeValue = { context ->
            com.android.purebilibili.core.store.SettingsManager.getSearchAutocompleteEnabled(context)
                .map { if (it) "开启" else "关闭" }
        },
        aliases = listOf("搜索联想", "搜索建议", "下拉联想", "输入联想", "屏蔽联想"),
        target = SettingsSearchTarget.BOTTOM_BAR,
    ),
)
