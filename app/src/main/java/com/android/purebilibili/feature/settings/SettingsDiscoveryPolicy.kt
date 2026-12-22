package com.android.purebilibili.feature.settings

import android.os.Build
import com.android.purebilibili.R
import com.android.purebilibili.core.store.PlaybackCompletionBehavior
import com.android.purebilibili.core.util.localizedString

enum class AppearanceSceneRecipe(
    private val defaultTitle: String,
    private val defaultSubtitle: String,
    private val defaultSummaryToast: String,
    val titleRes: Int,
    val subtitleRes: Int,
    val summaryToastRes: Int,
    val requiresAndroid13: Boolean = false,
) {
    NATIVE_MD3(
        defaultTitle = "纯净原生 MD3",
        defaultSubtitle = "动态取色 · 轻快省电",
        defaultSummaryToast = "已应用「纯净原生 MD3」配方",
        titleRes = R.string.w16a_rec_md3_title,
        subtitleRes = R.string.w16a_rec_md3_sub,
        summaryToastRes = R.string.w16a_rec_md3_toast,
    ),
    FLUID_MIUIX(
        defaultTitle = "澎湃灵动 Miuix",
        defaultSubtitle = "细腻留白 · 柔和层次",
        defaultSummaryToast = "已应用「澎湃灵动 Miuix」配方",
        titleRes = R.string.w16a_rec_miuix_title,
        subtitleRes = R.string.w16a_rec_miuix_sub,
        summaryToastRes = R.string.w16a_rec_miuix_toast,
    ),
    LIQUID_GLASS(
        defaultTitle = "液态玻璃通透",
        defaultSubtitle = "动态取色 · 光学折射材质",
        defaultSummaryToast = "已开启「液态玻璃通透」材质层",
        titleRes = R.string.w16a_rec_lg_title,
        subtitleRes = R.string.w16a_rec_lg_sub,
        summaryToastRes = R.string.w16a_rec_lg_toast,
        requiresAndroid13 = true,
    ),
    MIDNIGHT_AMOLED(
        defaultTitle = "深夜纯黑护眼",
        defaultSubtitle = "AMOLED 纯黑 · 夜间不刺眼",
        defaultSummaryToast = "已应用「深夜纯黑护眼」配方",
        titleRes = R.string.w16a_rec_night_title,
        subtitleRes = R.string.w16a_rec_night_sub,
        summaryToastRes = R.string.w16a_rec_night_toast,
    );

    val title: String get() = localizedString(titleRes, defaultTitle)
    val subtitle: String get() = localizedString(subtitleRes, defaultSubtitle)
    val summaryToast: String get() = localizedString(summaryToastRes, defaultSummaryToast)
}

enum class PlaybackSceneRecipe(
    private val defaultTitle: String,
    private val defaultSubtitle: String,
    private val defaultSummaryToast: String,
    val titleRes: Int,
    val subtitleRes: Int,
    val summaryToastRes: Int,
) {
    BINGE_IMMERSIVE(
        defaultTitle = "追番沉浸",
        defaultSubtitle = "自动连播 · 动态环境光",
        defaultSummaryToast = "已应用「追番沉浸」配方",
        titleRes = R.string.w16a_rec_binge_title,
        subtitleRes = R.string.w16a_rec_binge_sub,
        summaryToastRes = R.string.w16a_rec_binge_toast,
    ),
    LATE_NIGHT_PODCAST(
        defaultTitle = "深夜听播客",
        defaultSubtitle = "后台播放 · 响度均衡 · 20s 渐弱",
        defaultSummaryToast = "已应用「深夜听播客」配方",
        titleRes = R.string.w16a_rec_podcast_title,
        subtitleRes = R.string.w16a_rec_podcast_sub,
        summaryToastRes = R.string.w16a_rec_podcast_toast,
    ),
    SPEED_RUNNER(
        defaultTitle = "极速刷片",
        defaultSubtitle = "长按锁倍速 · 双指调速 · 自动连播",
        defaultSummaryToast = "已应用「极速刷片」配方",
        titleRes = R.string.w16a_rec_speed_title,
        subtitleRes = R.string.w16a_rec_speed_sub,
        summaryToastRes = R.string.w16a_rec_speed_toast,
    );

    val title: String get() = localizedString(titleRes, defaultTitle)
    val subtitle: String get() = localizedString(subtitleRes, defaultSubtitle)
    val summaryToast: String get() = localizedString(summaryToastRes, defaultSummaryToast)
}

data class SettingsHiddenGem(
    val id: String,
    val title: String,
    val description: String,
    val searchQuery: String,
    val target: SettingsSearchTarget,
    val focusId: String? = null,
)

internal val SETTINGS_HIDDEN_GEMS: List<SettingsHiddenGem>
    get() = listOf(
    SettingsHiddenGem(
        id = "gem_ambient",
        title = localizedString(R.string.w16a_disc_amb_title, "视频动态环境光"),
        description = localizedString(R.string.w16a_disc_amb_desc, "画面色彩实时向播放器四周柔光弥散，暗光观影更有影院氛围。"),
        searchQuery = localizedString(R.string.settings_search_topic_ambient_light, "动态环境光"),
        target = SettingsSearchTarget.PLAYBACK,
        focusId = SettingsSearchFocusIds.PLAYBACK_FULLSCREEN,
    ),
    SettingsHiddenGem(
        id = "gem_loudness",
        title = localizedString(R.string.w16a_disc_loud_title, "响度均衡与渐弱淡出"),
        description = localizedString(R.string.w16a_disc_loud_desc, "平衡不同 UP 主忽大忽小的音量，深夜听视频定时结束还能平滑降音。"),
        searchQuery = localizedString(R.string.settings_search_topic_loudness, "响度均衡"),
        target = SettingsSearchTarget.PLAYBACK,
        focusId = SettingsSearchFocusIds.PLAYBACK_MINI_PLAYER,
    ),
    SettingsHiddenGem(
        id = "gem_speed_gestures",
        title = localizedString(R.string.w16a_disc_spd_title, "长按锁倍速与双指调速"),
        description = localizedString(R.string.w16a_disc_spd_desc, "长按倍速后下滑即可锁定，双手刷片也能用双指自由滑动调节倍速。"),
        searchQuery = localizedString(R.string.settings_search_topic_speed_lock, "长按锁倍速"),
        target = SettingsSearchTarget.PLAYBACK,
        focusId = SettingsSearchFocusIds.PLAYBACK_SPEED,
    ),
    SettingsHiddenGem(
        id = "gem_haptic_scenes",
        title = localizedString(R.string.w16a_disc_hap_title, "分场景精细触感反馈"),
        description = localizedString(R.string.w16a_disc_hap_desc, "可分别控制按钮、滑块、进度拖动与长按三连的震动手感。"),
        searchQuery = localizedString(R.string.w16a_haptic_scenes, "振动场景"),
        target = SettingsSearchTarget.ANIMATION,
    ),
    SettingsHiddenGem(
        id = "gem_icon_color",
        title = localizedString(R.string.w16a_disc_icon_title, "桌面图标实时调色"),
        description = localizedString(R.string.w16a_disc_icon_desc, "随心搭配 BiliPai 应用图标风格与主题色，让桌面更合心意。"),
        searchQuery = localizedString(R.string.settings_search_topic_app_icon, "应用图标"),
        target = SettingsSearchTarget.APPEARANCE,
        focusId = SettingsSearchFocusIds.APPEARANCE_SPLASH,
    ),
    SettingsHiddenGem(
        id = "gem_liquid_glass",
        title = localizedString(R.string.w16a_disc_lg_title, "液态玻璃光学材质"),
        description = localizedString(R.string.w16a_disc_lg_desc, "Android 13+ 支持叠加实时玻璃折射与通透弹窗，且不改所选设计语言。"),
        searchQuery = localizedString(R.string.settings_search_topic_liquid_glass, "液态玻璃"),
        target = SettingsSearchTarget.ANIMATION,
        focusId = SettingsSearchFocusIds.ANIMATION_VISUAL_EFFECTS,
    ),
)

internal fun filterAppearanceRecipesForApi(
    sdkInt: Int = Build.VERSION.SDK_INT,
): List<AppearanceSceneRecipe> = AppearanceSceneRecipe.entries.filter { recipe ->
    !recipe.requiresAndroid13 || sdkInt >= Build.VERSION_CODES.TIRAMISU
}

internal fun resolveNextHiddenGemIndex(currentIndex: Int, total: Int): Int {
    if (total <= 1) return 0
    val safeCurrent = ((currentIndex % total) + total) % total
    return (safeCurrent + 1) % total
}

/**
 * 为设置首页「界面外观 / 动效与触感 / 播放与画质」生成实时状态亮点摘要，
 * 既让老用户一眼确认当前配置，也帮助新用户发现高阶玩法。
 */
internal fun resolveAppearanceCategoryHighlightSubtitle(
    uiStyleLabel: String,
    liquidGlassEnabled: Boolean,
    dynamicColorEnabled: Boolean,
    amoledDarkEnabled: Boolean,
): String = buildList {
    add(uiStyleLabel)
    if (liquidGlassEnabled) add("液态玻璃")
    if (dynamicColorEnabled) add("动态取色")
    if (amoledDarkEnabled) add("纯黑护眼")
}.joinToString(" · ")

internal fun resolvePlaybackCategoryHighlightSubtitle(
    sleepFadeEnabled: Boolean,
    sleepFadeDurationSec: Int,
    loudnessEnabled: Boolean,
    autoPlayEnabled: Boolean,
    fallbackSubtitle: String,
): String {
    val tags = buildList {
        if (sleepFadeEnabled) add(localizedString(R.string.w16a_disc_fade_chip_fmt, "渐弱 ${sleepFadeDurationSec}s", sleepFadeDurationSec))
        if (loudnessEnabled) add("响度均衡")
        if (autoPlayEnabled) add("自动连播")
    }
    return if (tags.isEmpty()) fallbackSubtitle else tags.joinToString(" · ")
}

internal fun resolveAnimationCategoryHighlightSubtitle(
    hapticEnabled: Boolean,
    enabledSceneCount: Int,
    totalSceneCount: Int,
    fallbackSubtitle: String,
    hapticTextureLabel: String? = null,
): String = when {
    !hapticEnabled -> "触感反馈已关闭 · 点击调整动效与振动"
    totalSceneCount > 0 && !hapticTextureLabel.isNullOrBlank() ->
        localizedString(R.string.w16a_disc_haptic_tex_fmt, "触感已开（$hapticTextureLabel · $enabledSceneCount/$totalSceneCount 场景）· 卡片动效", hapticTextureLabel, enabledSceneCount, totalSceneCount)
    totalSceneCount > 0 -> localizedString(R.string.w16a_disc_haptic_cnt_fmt, "触感已开（$enabledSceneCount/$totalSceneCount 场景）· 卡片动效", enabledSceneCount, totalSceneCount)
    else -> fallbackSubtitle
}

data class CustomizedSettingSummary(
    val title: String,
    val currentValue: String,
    val defaultValue: String,
)

internal fun collectCustomizedAppearanceSettings(
    uiStyleLabel: String,
    isDefaultUiStyle: Boolean,
    themeModeLabel: String,
    isFollowSystemTheme: Boolean,
    amoledDarkEnabled: Boolean,
    liquidGlassEnabled: Boolean,
    colorSource: Md3ColorSource,
    focusViewingHideStatsEnabled: Boolean,
    scheduleEnabled: Boolean,
): List<CustomizedSettingSummary> = buildList {
    if (!isDefaultUiStyle) add(CustomizedSettingSummary(localizedString(R.string.appearance_ui_preset_title, "界面风格"), uiStyleLabel, "Material 3"))
    if (!isFollowSystemTheme) add(CustomizedSettingSummary(localizedString(R.string.w16a_disc_theme_mode, "深浅主题"), themeModeLabel, localizedString(R.string.w15_ob_follow_sys, "跟随系统")))
    if (amoledDarkEnabled) add(CustomizedSettingSummary(localizedString(R.string.w16a_disc_dark_style, "深色模式风格"), localizedString(R.string.w16a_dark_amoled_spaced, "AMOLED 纯黑"), localizedString(R.string.dark_theme_style_default, "普通黑")))
    if (liquidGlassEnabled) add(enabledSetting(localizedString(R.string.w15_ob_step_glass, "液态玻璃")))
    if (scheduleEnabled) add(enabledSetting(localizedString(R.string.appearance_dark_schedule_title, "定时深色模式")))
    if (colorSource != Md3ColorSource.FOLLOW_WALLPAPER) {
        add(CustomizedSettingSummary(
            localizedString(R.string.appearance_color_source_title, "主题颜色来源"),
            colorSource.label, Md3ColorSource.FOLLOW_WALLPAPER.label,
        ))
    }
    if (focusViewingHideStatsEnabled) add(enabledSetting(localizedString(R.string.w16a_disc_focus_watch, "专注观赏（隐藏互动数字）")))
}

private fun enabledSetting(title: String) = CustomizedSettingSummary(
    title, localizedString(R.string.notify_enabled, "已开启"), localizedString(R.string.w9v_already_off, "已关闭"),
)

private fun disabledSetting(title: String) = CustomizedSettingSummary(
    title, localizedString(R.string.w9v_already_off, "已关闭"), localizedString(R.string.notify_enabled, "已开启"),
)

internal fun collectCustomizedPlaybackSettings(
    autoPlayEnabled: Boolean,
    bgPlayEnabled: Boolean,
    completion: PlaybackCompletionBehavior,
    stopOnExit: Boolean,
    ambientEnabled: Boolean,
    loudnessEnabled: Boolean,
    sleepFadeEnabled: Boolean,
    sleepFadeDurationSec: Int,
    longPressSpeedLockEnabled: Boolean,
    twoFingerVerticalSpeedEnabled: Boolean,
    twoFingerHorizontalSpeedEnabled: Boolean = false,
): List<CustomizedSettingSummary> = buildList {
    if (completion != PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC) {
        add(CustomizedSettingSummary(
            localizedString(R.string.pb_title_playback_completion_behavior, "视频播完后"),
            completion.label, PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC.label,
        ))
    }
    if (!autoPlayEnabled) add(disabledSetting(localizedString(R.string.w9v_auto_play_next, "自动连播")))
    if (bgPlayEnabled) add(enabledSetting(localizedString(R.string.w12_live_ctrl_bg_play, "后台播放")))
    if (!stopOnExit) add(disabledSetting(localizedString(R.string.pb_title_stop_playback_on_exit, "离开播放页后停止")))
    if (ambientEnabled) add(enabledSetting(localizedString(R.string.pb_title_video_ambient_settings_enabled, "动态环境光")))
    if (loudnessEnabled) add(enabledSetting(localizedString(R.string.settings_search_topic_loudness, "响度均衡")))
    if (!sleepFadeEnabled) {
        add(CustomizedSettingSummary(localizedString(R.string.pb_title_sleep_timer_fade_out_enabled, "定时结束前渐弱淡出"), localizedString(R.string.w9v_already_off, "已关闭"), localizedString(R.string.notify_enabled, "已开启")))
    }
    val defaultSeconds = com.android.purebilibili.feature.audio.player.SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC
    if (sleepFadeDurationSec != defaultSeconds) {
        add(CustomizedSettingSummary(
            localizedString(R.string.pb_title_sleep_timer_fade_duration_sec, "渐弱淡出时长"),
            localizedString(R.string.w16a_sec_spaced_fmt, "${sleepFadeDurationSec} 秒", sleepFadeDurationSec),
            localizedString(R.string.w16a_sec_spaced_fmt, "${defaultSeconds} 秒", defaultSeconds),
        ))
    }
    if (longPressSpeedLockEnabled) add(enabledSetting(localizedString(R.string.settings_search_topic_speed_lock, "长按锁倍速")))
    if (twoFingerVerticalSpeedEnabled) add(enabledSetting(localizedString(R.string.w10v_two_finger_v_speed, "双指上下调速")))
    if (twoFingerHorizontalSpeedEnabled) add(enabledSetting(localizedString(R.string.w10v_two_finger_h_speed, "双指左右调速")))
}
