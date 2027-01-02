package com.android.purebilibili.core.store

import com.android.purebilibili.BuildConfig
import com.android.purebilibili.core.ui.AppIconStyle
import com.android.purebilibili.core.ui.AppListItemStyle
import com.android.purebilibili.core.ui.components.AppSingleChoicePresentation
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import com.android.purebilibili.core.theme.AppFontWeightPreset
import com.android.purebilibili.core.theme.AppFontSizePreset
import com.android.purebilibili.core.theme.AppLineHeightPreset
import com.android.purebilibili.core.theme.AppReadingFontSizePreset
import com.android.purebilibili.core.theme.AppUiScalePreset
import com.android.purebilibili.core.theme.AndroidNativeVariant
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.UiPreset
import com.android.purebilibili.feature.settings.AppLanguage
import com.android.purebilibili.feature.settings.AppThemeMode
import com.android.purebilibili.feature.settings.DarkThemeSchedule
import com.android.purebilibili.feature.settings.DarkThemeStyle
import com.android.purebilibili.feature.settings.Md3ColorSource
import com.android.purebilibili.feature.screenshot.AppScreenshotCaptureMode
import com.android.purebilibili.feature.screenshot.AppScreenshotGestureMode
import com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_OPACITY
import com.android.purebilibili.feature.video.subtitle.SubtitleAutoPreference
import com.android.purebilibili.core.theme.SeedPaletteStyle
import com.materialkolor.Contrast
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import kotlinx.coroutines.flow.Flow
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

internal const val DEFAULT_CRASH_TRACKING_ENABLED = true
internal const val DEFAULT_ANALYTICS_ENABLED = true
internal const val DEFAULT_QUALITY_SWITCH_FAILURE_DIALOG_ENABLED = true
internal const val DEFAULT_QUALITY_SWITCH_FAILURE_DIALOG_ONCE_ENABLED = false
internal const val DEFAULT_DASH_SEGMENT_REQUESTS_ENABLED = false

internal fun resolveDefaultPlayerDiagnosticLoggingEnabled(isDebugBuild: Boolean): Boolean {
    return !isDebugBuild
}

internal val DEFAULT_PLAYER_DIAGNOSTIC_LOGGING_ENABLED: Boolean =
    resolveDefaultPlayerDiagnosticLoggingEnabled(BuildConfig.DEBUG)

/**
 *  首页设置合并类 - 减少 HomeScreen 重组次数
 * 将多个独立的设置流合并为单一流，避免每个设置变化都触发重组
 */
enum class LiquidGlassStyle(val value: Int) {
    CLASSIC(0),      // BiliPai's Wavy Ripple
    SUKISU(1),       // SukiSU floating bottom bar glass
    IOS26(2);        // iOS26-like layered liquid glass

    companion object {
        fun fromValue(value: Int): LiquidGlassStyle = entries.find { it.value == value } ?: CLASSIC
    }
}

enum class LiquidGlassMode(val value: Int, private val defaultLabel: String) {
    CLEAR(0, "通透玻璃"),
    BALANCED(1, "平衡"),
    FROSTED(2, "柔和磨砂");
    val label: String
        get() = when (this) {
            CLEAR -> R.string.w17_sm_lg_clear
            BALANCED -> R.string.w15_eye_preset_balanced
            FROSTED -> R.string.w17_sm_lg_frost
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): LiquidGlassMode = entries.find { it.value == value } ?: BALANCED
    }
}

internal const val CLASSIC_FROSTED_GLASS_PROGRESS = 0.85f

// 「清晰」预设锁定的材质进度：通透端玻璃，选中预设时随参数一并提交。
internal const val READABLE_GLASS_PRESET_PROGRESS = 0.17561252f

// 「均衡」预设锁定的材质进度：中点材质对应迁移前底栏玻璃的原始配方
// （blur 4dp、底色 alpha 0.4、vibrancy 1.5、lens 24/24、色散 0.56、形变 1x）。
internal const val BALANCED_GLASS_PRESET_PROGRESS = 0.5f

enum class LiquidGlassAdvancedPreset(val value: Int, private val defaultLabel: String) {
    READABLE(0, "清晰"),
    BALANCED(1, "均衡"),
    PRISM(2, "棱镜"),
    CUSTOM(3, "自定"),
    CLASSIC_FROSTED(4, "经典磨砂");
    val label: String
        get() = when (this) {
            READABLE -> R.string.w17_clear
            BALANCED -> R.string.home_settings_card_width_balanced
            PRISM -> R.string.w17_lg_prism
            CUSTOM -> R.string.animation_speed_custom
            CLASSIC_FROSTED -> R.string.w17_lg_classic_frost
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): LiquidGlassAdvancedPreset =
            entries.find { it.value == value } ?: BALANCED
    }
}

data class LiquidGlassAdvancedSettings(
    val preset: LiquidGlassAdvancedPreset = LiquidGlassAdvancedPreset.BALANCED,
    val progressiveBlurRadius: Float = 0.40f,
    val progressiveBlurExtent: Float = 1.0f,
    val progressiveBlurCurve: Float = 0.55f,
    val contentReadability: Float = 0.62f,
    val chromaticAberration: Float = 0.56f,
    val contentDistortion: Float = 0.45f,
    val fullEdgeDragDispersion: Boolean = true,
)

internal fun normalizeLiquidGlassAdvancedValue(value: Float, fallback: Float): Float =
    if (value.isFinite()) value.coerceIn(0f, 1f) else fallback

internal fun resolveLiquidGlassAdvancedPreset(
    preset: LiquidGlassAdvancedPreset,
): LiquidGlassAdvancedSettings = when (preset) {
    LiquidGlassAdvancedPreset.READABLE -> LiquidGlassAdvancedSettings(
        preset = preset,
        // 采用用户确认的通透玻璃配置：通透端材质叠加均衡系高级参数。
        progressiveBlurRadius = 0.40173537f,
        progressiveBlurExtent = 0.99956614f,
        progressiveBlurCurve = 0.5504339f,
        contentReadability = 0.62043387f,
        chromaticAberration = 0.56173533f,
        contentDistortion = 0.4523861f,
    )
    LiquidGlassAdvancedPreset.BALANCED -> LiquidGlassAdvancedSettings(
        preset = preset,
        progressiveBlurRadius = 0.40f,
        progressiveBlurExtent = 1.0f,
        progressiveBlurCurve = 0.55f,
        contentReadability = 0.62f,
        chromaticAberration = 0.56f,
        contentDistortion = 0.45f,
    )
    LiquidGlassAdvancedPreset.PRISM -> LiquidGlassAdvancedSettings(
        preset = preset,
        progressiveBlurRadius = 0.8f,
        progressiveBlurExtent = 0.9f,
        progressiveBlurCurve = 0.65f,
        contentReadability = 0.72f,
        chromaticAberration = 0.96f,
        contentDistortion = 1f,
    )
    LiquidGlassAdvancedPreset.CLASSIC_FROSTED -> LiquidGlassAdvancedSettings(
        preset = preset,
        progressiveBlurRadius = 0.55f,
        progressiveBlurExtent = 1f,
        progressiveBlurCurve = 0.5f,
        contentReadability = 0.65f,
        chromaticAberration = 0f,
        contentDistortion = 0f,
    )
    LiquidGlassAdvancedPreset.CUSTOM -> LiquidGlassAdvancedSettings(preset = preset)
}

internal fun resolveLiquidGlassAdvancedSettings(
    presetValue: Int?,
    progressiveBlurRadius: Float? = null,
    progressiveBlurExtent: Float? = null,
    progressiveBlurCurve: Float? = null,
    contentReadability: Float?,
    chromaticAberration: Float?,
    contentDistortion: Float?,
    fullEdgeDragDispersion: Boolean? = null,
): LiquidGlassAdvancedSettings {
    val preset = presetValue
        ?.let(LiquidGlassAdvancedPreset::fromValue)
        ?: LiquidGlassAdvancedPreset.BALANCED
    val defaults = resolveLiquidGlassAdvancedPreset(preset)
    val resolvedFullEdgeDispersion = fullEdgeDragDispersion ?: defaults.fullEdgeDragDispersion
    if (preset != LiquidGlassAdvancedPreset.CUSTOM) {
        return defaults.copy(fullEdgeDragDispersion = resolvedFullEdgeDispersion)
    }
    return defaults.copy(
        progressiveBlurRadius = normalizeLiquidGlassAdvancedValue(
            progressiveBlurRadius ?: defaults.progressiveBlurRadius,
            defaults.progressiveBlurRadius,
        ),
        progressiveBlurExtent = normalizeLiquidGlassAdvancedValue(
            progressiveBlurExtent ?: defaults.progressiveBlurExtent,
            defaults.progressiveBlurExtent,
        ),
        progressiveBlurCurve = normalizeLiquidGlassAdvancedValue(
            progressiveBlurCurve ?: defaults.progressiveBlurCurve,
            defaults.progressiveBlurCurve,
        ),
        contentReadability = normalizeLiquidGlassAdvancedValue(
            contentReadability ?: defaults.contentReadability,
            defaults.contentReadability,
        ),
        chromaticAberration = normalizeLiquidGlassAdvancedValue(
            chromaticAberration ?: defaults.chromaticAberration,
            defaults.chromaticAberration,
        ),
        contentDistortion = normalizeLiquidGlassAdvancedValue(
            contentDistortion ?: defaults.contentDistortion,
            defaults.contentDistortion,
        ),
        fullEdgeDragDispersion = resolvedFullEdgeDispersion,
    )
}

internal fun resolveLegacyLiquidGlassMode(style: LiquidGlassStyle): LiquidGlassMode = when (style) {
    LiquidGlassStyle.IOS26 -> LiquidGlassMode.CLEAR
    LiquidGlassStyle.CLASSIC -> LiquidGlassMode.BALANCED
    LiquidGlassStyle.SUKISU -> LiquidGlassMode.BALANCED
}

internal fun resolveDefaultLiquidGlassStrength(mode: LiquidGlassMode): Float = when (mode) {
    LiquidGlassMode.CLEAR -> 0.42f
    LiquidGlassMode.BALANCED -> 0.52f
    LiquidGlassMode.FROSTED -> 0.62f
}

internal fun normalizeLiquidGlassStrength(value: Float): Float =
    if (value.isFinite()) value.coerceIn(0f, 1f) else 0.52f

internal fun normalizeLiquidGlassProgress(value: Float): Float =
    if (value.isFinite()) value.coerceIn(0f, 1f) else 0.5f

/** 长按倍速提示整体缩放（0.8×–1.5×，默认 1.0×）。 */
internal const val LONG_PRESS_SPEED_HINT_SCALE_MIN = 0.8f
internal const val LONG_PRESS_SPEED_HINT_SCALE_MAX = 1.5f
internal const val LONG_PRESS_SPEED_HINT_DEFAULT_SCALE = 1.0f
internal const val LONG_PRESS_SPEED_HINT_ALPHA_MIN = 0.3f
internal const val LONG_PRESS_SPEED_HINT_ALPHA_MAX = 1.0f
internal const val LONG_PRESS_SPEED_HINT_DEFAULT_ALPHA = 0.5f
internal const val LONG_PRESS_SPEED_HINT_STEP = 0.05f

internal fun normalizeLongPressSpeedHintScale(value: Float): Float =
    if (!value.isFinite()) LONG_PRESS_SPEED_HINT_DEFAULT_SCALE
    else value.coerceIn(LONG_PRESS_SPEED_HINT_SCALE_MIN, LONG_PRESS_SPEED_HINT_SCALE_MAX)

/** 长按倍速提示背景/内容透明度（0.3–1.0，默认 0.5）。 */
internal fun normalizeLongPressSpeedHintAlpha(value: Float): Float =
    if (!value.isFinite()) LONG_PRESS_SPEED_HINT_DEFAULT_ALPHA
    else value.coerceIn(LONG_PRESS_SPEED_HINT_ALPHA_MIN, LONG_PRESS_SPEED_HINT_ALPHA_MAX)

internal fun resolveLegacyLiquidGlassProgress(
    mode: LiquidGlassMode,
    strength: Float
): Float {
    val normalizedStrength = normalizeLiquidGlassStrength(strength)
    val (start, end) = when (mode) {
        LiquidGlassMode.CLEAR -> 0f to 0.32f
        LiquidGlassMode.BALANCED -> 0.34f to 0.66f
        LiquidGlassMode.FROSTED -> 0.68f to 1f
    }
    return normalizeLiquidGlassProgress(start + (end - start) * normalizedStrength)
}

internal fun resolveLegacyLiquidGlassProgress(style: LiquidGlassStyle): Float {
    val mode = resolveLegacyLiquidGlassMode(style)
    return resolveLegacyLiquidGlassProgress(
        mode = mode,
        strength = resolveDefaultLiquidGlassStrength(mode)
    )
}

/** Prefer the v2 continuous value, falling back to the complete legacy material selection. */
internal fun resolveStoredLiquidGlassProgress(
    progress: Float?,
    legacyModeValue: Int?,
    legacyStrength: Float?,
    legacyStyleValue: Int?,
): Float {
    progress?.let { return normalizeLiquidGlassProgress(it) }
    val legacyStyle = LiquidGlassStyle.fromValue(
        legacyStyleValue ?: LiquidGlassStyle.SUKISU.value
    )
    val mode = legacyModeValue
        ?.let(LiquidGlassMode::fromValue)
        ?: resolveLegacyLiquidGlassMode(legacyStyle)
    val strength = normalizeLiquidGlassStrength(
        legacyStrength ?: resolveDefaultLiquidGlassStrength(mode)
    )
    return resolveLegacyLiquidGlassProgress(mode, strength)
}

internal fun resolveLiquidGlassModeFromProgress(progress: Float): LiquidGlassMode {
    val normalizedProgress = normalizeLiquidGlassProgress(progress)
    return when {
        normalizedProgress < 0.34f -> LiquidGlassMode.CLEAR
        normalizedProgress < 0.68f -> LiquidGlassMode.BALANCED
        else -> LiquidGlassMode.FROSTED
    }
}

internal fun resolveLiquidGlassStrengthFromProgress(progress: Float): Float {
    val normalizedProgress = normalizeLiquidGlassProgress(progress)
    val mode = resolveLiquidGlassModeFromProgress(normalizedProgress)
    val (start, end) = when (mode) {
        LiquidGlassMode.CLEAR -> 0f to 0.32f
        LiquidGlassMode.BALANCED -> 0.34f to 0.66f
        LiquidGlassMode.FROSTED -> 0.68f to 1f
    }
    return normalizeLiquidGlassStrength(
        if (end <= start) {
            0f
        } else {
            (normalizedProgress - start) / (end - start)
        }
    )
}

internal fun resolveLegacyLiquidGlassStyleFromProgress(progress: Float): LiquidGlassStyle {
    return when (resolveLiquidGlassModeFromProgress(progress)) {
        LiquidGlassMode.CLEAR -> LiquidGlassStyle.IOS26
        LiquidGlassMode.BALANCED -> LiquidGlassStyle.CLASSIC
        LiquidGlassMode.FROSTED -> LiquidGlassStyle.SUKISU
    }
}

enum class HomeHeaderBlurMode(val value: Int, private val defaultLabel: String) {
    FOLLOW_PRESET(0, "跟随预设"),
    ALWAYS_ON(1, "始终开启"),
    ALWAYS_OFF(2, "始终关闭");
    val label: String
        get() = when (this) {
            FOLLOW_PRESET -> R.string.appearance_option_follow_preset
            ALWAYS_ON -> R.string.pb_data_saver_always
            ALWAYS_OFF -> R.string.w17_always_off
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): HomeHeaderBlurMode {
            return entries.find { it.value == value } ?: FOLLOW_PRESET
        }
    }
}

internal fun resolveHomeHeaderBlurEnabled(
    mode: HomeHeaderBlurMode,
): Boolean {
    return when (mode) {
        HomeHeaderBlurMode.FOLLOW_PRESET -> true
        HomeHeaderBlurMode.ALWAYS_ON -> true
        HomeHeaderBlurMode.ALWAYS_OFF -> false
    }
}

internal fun resolveHomeHeaderBlurModePreference(
    rawMode: Int?,
    legacyEnabled: Boolean?
): HomeHeaderBlurMode {
    return if (rawMode != null) {
        HomeHeaderBlurMode.fromValue(rawMode)
    } else if (legacyEnabled != true) {
        HomeHeaderBlurMode.ALWAYS_OFF
    } else {
        HomeHeaderBlurMode.FOLLOW_PRESET
    }
}

enum class PlaybackCompletionBehavior(val value: Int, private val defaultLabel: String) {
    CONTINUE_CURRENT_LOGIC(0, "自动连播"),
    STOP_AFTER_CURRENT(1, "播完暂停"),
    PLAY_IN_ORDER(2, "顺序播放"),
    REPEAT_ONE(3, "单个循环"),
    LOOP_PLAYLIST(4, "列表循环");
    val label: String
        get() = when (this) {
            CONTINUE_CURRENT_LOGIC -> R.string.w9v_auto_play_next
            STOP_AFTER_CURRENT -> R.string.w17_pb_comp_pause
            PLAY_IN_ORDER -> R.string.w10v_play_mode_seq
            REPEAT_ONE -> R.string.pb_comp_repeat_one
            LOOP_PLAYLIST -> R.string.pb_comp_loop_list
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): PlaybackCompletionBehavior {
            return entries.find { it.value == value } ?: CONTINUE_CURRENT_LOGIC
        }
    }
}

enum class PlayerCollapseRule(val labelRes: Int, private val fallback: String) {
    OFF(R.string.pb_opt_collapse_off, "关闭"),
    PAUSED(R.string.pb_collapse_only_paused, "仅暂停时"),
    ALWAYS(R.string.pb_collapse_always, "始终允许");

    val label: String get() = localizedString(labelRes, fallback)
}

// 0..4 沿用已有偏好和分享配置的编码，两个方向始终作为一个值读写。
enum class PortraitPlayerCollapseMode(
    val value: Int,
    val portrait: PlayerCollapseRule,
    val landscape: PlayerCollapseRule,
) {
    OFF(0, PlayerCollapseRule.OFF, PlayerCollapseRule.OFF),
    INTRO_ONLY(1, PlayerCollapseRule.ALWAYS, PlayerCollapseRule.OFF),
    COMMENT_ONLY(2, PlayerCollapseRule.OFF, PlayerCollapseRule.ALWAYS),
    BOTH(3, PlayerCollapseRule.ALWAYS, PlayerCollapseRule.ALWAYS),
    PAUSED_ONLY(4, PlayerCollapseRule.PAUSED, PlayerCollapseRule.PAUSED),
    PORTRAIT_PAUSED(5, PlayerCollapseRule.PAUSED, PlayerCollapseRule.OFF),
    LANDSCAPE_PAUSED(6, PlayerCollapseRule.OFF, PlayerCollapseRule.PAUSED),
    PORTRAIT_ALWAYS_LANDSCAPE_PAUSED(7, PlayerCollapseRule.ALWAYS, PlayerCollapseRule.PAUSED),
    PORTRAIT_PAUSED_LANDSCAPE_ALWAYS(8, PlayerCollapseRule.PAUSED, PlayerCollapseRule.ALWAYS);

    val label: String
        get() = localizedString(
            R.string.pb_collapse_summary, "较高画面 ${portrait.label} · 宽屏 ${landscape.label}",
            portrait.label, landscape.label,
        )

    val allowsAutoPause: Boolean
        get() = portrait == PlayerCollapseRule.ALWAYS || landscape == PlayerCollapseRule.ALWAYS

    fun allowsCollapse(isVerticalVideo: Boolean, isPlaybackPaused: Boolean): Boolean =
        when (if (isVerticalVideo) portrait else landscape) {
            PlayerCollapseRule.OFF -> false
            PlayerCollapseRule.PAUSED -> isPlaybackPaused
            PlayerCollapseRule.ALWAYS -> true
        }

    fun withRule(isVerticalVideo: Boolean, rule: PlayerCollapseRule): PortraitPlayerCollapseMode {
        val vertical = if (isVerticalVideo) rule else portrait
        val horizontal = if (isVerticalVideo) landscape else rule
        return entries.single { it.portrait == vertical && it.landscape == horizontal }
    }

    companion object {
        fun fromValue(value: Int): PortraitPlayerCollapseMode {
            return entries.find { it.value == value } ?: OFF
        }

        fun fromLegacySwipeHide(enabled: Boolean): PortraitPlayerCollapseMode {
            return if (enabled) INTRO_ONLY else OFF
        }
    }
}

enum class FullscreenMode(val value: Int, private val defaultLabel: String, private val defaultDescription: String) {
    AUTO(0, "自动", "按视频方向自动切换全屏方向"),
    NONE(1, "不改方向", "保持当前方向，进入全屏"),
    VERTICAL(2, "竖屏", "进入全屏时保持竖屏"),
    HORIZONTAL(3, "横屏", "进入全屏时切换到横屏");
    val label: String
        get() = when (this) {
            AUTO -> R.string.w12_auto
            NONE -> R.string.w17_keep_orientation
            VERTICAL -> R.string.w10v_portrait
            HORIZONTAL -> R.string.w10v_landscape
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            AUTO -> R.string.pb_opt_fs_desc_auto
            NONE -> R.string.pb_opt_fs_desc_none
            VERTICAL -> R.string.pb_opt_fs_desc_vertical
            HORIZONTAL -> R.string.pb_opt_fs_desc_horizontal
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
        fun fromValue(value: Int): FullscreenMode {
            return when (value) {
                // 兼容历史配置：已下线的模式统一回收为 AUTO，避免老用户进入无感知分支。
                4, 5 -> AUTO
                else -> entries.find { it.value == value } ?: AUTO
            }
        }
    }
}

enum class AppOrientationPolicy(
    val value: Int,
    private val defaultLabel: String,
    private val defaultDescription: String,
) {
    AUTO(0, "自动", "常规页面跟随系统方向，播放页按横屏适配与自动旋转设置管理"),
    FOLLOW_SYSTEM(1, "跟随系统", "全局始终遵循系统方向与系统自动旋转开关，不主动覆盖或锁定"),
    LOCK_LANDSCAPE(2, "锁定横屏", "无视系统自动旋转开关，应用内全局锁定横屏方向（含详情页双栏）");

    val label: String
        get() = when (this) {
            AUTO -> R.string.w12_auto
            FOLLOW_SYSTEM -> R.string.appearance_orientation_follow_system
            LOCK_LANDSCAPE -> R.string.appearance_orientation_lock_landscape
        }.let { localizedString(it, defaultLabel) }

    val description: String
        get() = when (this) {
            AUTO -> R.string.appearance_orientation_desc_auto
            FOLLOW_SYSTEM -> R.string.appearance_orientation_desc_follow_system
            LOCK_LANDSCAPE -> R.string.appearance_orientation_desc_lock_landscape
        }.let { localizedString(it, defaultDescription) }

    companion object {
        fun fromValue(value: Int): AppOrientationPolicy =
            entries.find { it.value == value } ?: AUTO
    }
}

enum class FullscreenAspectRatio(val value: Int, private val defaultLabel: String, private val defaultDescription: String) {
    FIT(0, "自动", "完整显示画面，尽量不裁切"),
    FILL(1, "裁剪", "填满屏幕，可能裁切边缘"),
    RATIO_16_9(2, "16:9", "优先按 16:9 展示画面"),
    RATIO_4_3(3, "4:3", "优先按 4:3 展示画面"),
    STRETCH(4, "拉伸", "铺满屏幕，可能导致画面变形"),
    FIT_WIDTH(5, "等宽", "保持源比例与播放器等宽"),
    FIT_HEIGHT(6, "等高", "保持源比例与播放器等高"),
    ORIGINAL(7, "原始", "按视频原始像素尺寸居中展示"),
    SCALE_DOWN(8, "限制", "仅缩小超过播放器的画面，不放大小画面");
    val label: String
        get() = when (this) {
            FIT -> R.string.w12_auto
            FILL -> R.string.w10v_aspect_fill
            STRETCH -> R.string.w10v_aspect_stretch
            FIT_WIDTH -> R.string.w10v_aspect_fit_width
            FIT_HEIGHT -> R.string.w10v_aspect_fit_height
            ORIGINAL -> R.string.w15_cdn_src_origin
            SCALE_DOWN -> R.string.w10v_aspect_scale_down
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            FIT -> R.string.pb_opt_ratio_desc_fit
            FILL -> R.string.pb_opt_ratio_desc_fill
            RATIO_16_9 -> R.string.pb_opt_ratio_desc_16_9
            RATIO_4_3 -> R.string.pb_opt_ratio_desc_4_3
            STRETCH -> R.string.pb_opt_ratio_desc_stretch
            FIT_WIDTH -> R.string.w17_ar_fit_width_d
            FIT_HEIGHT -> R.string.w17_ar_fit_height_d
            ORIGINAL -> R.string.w17_ar_orig_d
            SCALE_DOWN -> R.string.w17_ar_inside_d
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
        fun fromValue(value: Int): FullscreenAspectRatio {
            return entries.find { it.value == value } ?: FIT
        }
    }
}

/** 章节可视层的展示方式；隐藏时仍保留章节列表入口。 */
enum class ChapterDisplayMode(val value: Int, private val defaultLabel: String, private val defaultDescription: String) {
    HIDDEN(0, "彻底隐藏", "不显示章节分段条和章节标题，仍可从菜单打开章节列表"),
    WITH_CONTROLS(1, "随控制栏显示", "展开播放控制栏时显示章节，收起后一起隐藏，不遮挡字幕"),
    PERSISTENT(2, "收起时常驻", "横屏全屏收起控制栏后仍保留章节条；放在底部时可能遮挡字幕");
    val label: String
        get() = when (this) {
            HIDDEN -> R.string.pb_enum_chapter_hidden_label
            WITH_CONTROLS -> R.string.pb_enum_chapter_controls_label
            PERSISTENT -> R.string.pb_enum_chapter_persistent_label
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            HIDDEN -> R.string.pb_enum_chapter_hidden_desc
            WITH_CONTROLS -> R.string.pb_enum_chapter_controls_desc
            PERSISTENT -> R.string.pb_enum_chapter_persistent_desc
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
        fun fromValue(value: Int): ChapterDisplayMode =
            entries.find { it.value == value } ?: WITH_CONTROLS
    }
}

/** 横屏全屏时章节分段条的展示位置。 */
enum class ChapterBarPosition(val value: Int, private val defaultLabel: String, private val defaultDescription: String) {
    BOTTOM(0, "底部", "横屏全屏时放在底部控制区（进度条上方）"),
    TOP(1, "顶部", "横屏全屏时放在顶部标题栏下方，收起常驻也不遮挡底部字幕");

    val label: String
        get() = when (this) {
            BOTTOM -> R.string.pb_enum_chapter_pos_bottom_label
            TOP -> R.string.pb_enum_chapter_pos_top_label
        }.let { localizedString(it, defaultLabel) }

    val description: String
        get() = when (this) {
            BOTTOM -> R.string.pb_enum_chapter_pos_bottom_desc
            TOP -> R.string.pb_enum_chapter_pos_top_desc
        }.let { localizedString(it, defaultDescription) }

    companion object {
        fun fromValue(value: Int): ChapterBarPosition =
            entries.find { it.value == value } ?: BOTTOM
    }
}

enum class BottomProgressBehavior(
    val value: Int,
    private val defaultLabel: String,
    private val defaultDescription: String
) {
    ALWAYS_SHOW(0, "始终展示", "收起控制栏后，在画面最底边显示细进度条（竖屏和全屏都显示）"),
    ALWAYS_HIDE(1, "始终隐藏", "收起控制栏后，画面最底边不显示细进度条"),
    ONLY_SHOW_FULLSCREEN(2, "仅全屏时展示", "仅横屏全屏且收起控制栏时，在画面最底边显示细进度条"),
    ONLY_HIDE_FULLSCREEN(3, "仅全屏时隐藏", "仅竖屏/非全屏且收起控制栏时，在画面最底边显示细进度条");
    val label: String
        get() = when (this) {
            ALWAYS_SHOW -> R.string.pb_bottom_prog_always_show
            ALWAYS_HIDE -> R.string.pb_bottom_prog_always_hide
            ONLY_SHOW_FULLSCREEN -> R.string.w17_show_fs_only
            ONLY_HIDE_FULLSCREEN -> R.string.w17_hide_fs_only
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            ALWAYS_SHOW -> R.string.pb_enum_bottom_prog_show_desc
            ALWAYS_HIDE -> R.string.pb_enum_bottom_prog_hide_desc
            ONLY_SHOW_FULLSCREEN -> R.string.pb_enum_bottom_prog_fs_show_desc
            ONLY_HIDE_FULLSCREEN -> R.string.pb_enum_bottom_prog_fs_hide_desc
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
        fun fromValue(value: Int): BottomProgressBehavior {
            return entries.find { it.value == value } ?: ALWAYS_HIDE
        }
    }
}


enum class PlayerProgressPlacement(
    val value: Int,
    private val defaultLabel: String
) {
    ABOVE_CONTROLS(0, "控制栏上方"),
    BOTTOM_EDGE(1, "视频最底部");
    val label: String
        get() = when (this) {
            ABOVE_CONTROLS -> R.string.w17_prog_above_ctrl
            BOTTOM_EDGE -> R.string.w17_prog_bottom_edge
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): PlayerProgressPlacement {
            return entries.find { it.value == value } ?: ABOVE_CONTROLS
        }
    }
}

data class PlayerControlVisibilitySettings(
    val showCastButton: Boolean = true,
    val showFollowButton: Boolean = true,
    val showPhoneTheaterButton: Boolean = true,
    /** 紧凑播放器控件：隐藏顶栏分享并收紧顶底栏间距。默认经典布局。 */
    val compactPlayerChrome: Boolean = false
)

internal fun normalizeDanmakuDisplayArea(value: Float): Float {
    return if (value.isFinite()) value.coerceIn(0.1f, 1f) else 0.5f
}

internal fun normalizeDanmakuFontScale(value: Float): Float =
    if (value.isFinite()) value.coerceIn(0.5f, 2.5f) else 1f

internal const val DEFAULT_HOME_REFRESH_COUNT = 20
internal const val MIN_HOME_REFRESH_COUNT = 10
internal const val MAX_HOME_REFRESH_COUNT = 30

internal fun normalizeHomeRefreshCount(count: Int): Int {
    return count.coerceIn(MIN_HOME_REFRESH_COUNT, MAX_HOME_REFRESH_COUNT)
}

enum class HomeFeedCardWidthPreset(
    val value: Int,
    private val defaultLabel: String,
    val minCardWidthDp: Int?
) {
    AUTO(0, "自动", null),
    COMPACT(1, "紧凑", 160),
    BALANCED(2, "均衡", 200),
    WIDE(3, "宽卡片", 260),
    ULTRA_WIDE(4, "超宽", 320);
    val label: String
        get() = when (this) {
            AUTO -> R.string.w12_auto
            COMPACT -> R.string.pb_opt_tag_compact
            BALANCED -> R.string.home_settings_card_width_balanced
            WIDE -> R.string.w17_wide_card
            ULTRA_WIDE -> R.string.pb_opt_width_ultra_wide
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): HomeFeedCardWidthPreset =
            entries.find { it.value == value } ?: AUTO
    }
}

/**
 * 全局视频卡片封面框三档：
 * - [BILIPAI] 16:10（默认）：介于 16:9 与 4:3 之间，居中铺满
 * - [CURRENT] 16:9：完整容纳封面
 * - [OFFICIAL] 4:3：较高的框，等比铺满
 */
enum class HomeFeedCardStyle(val value: Int, private val defaultLabel: String, private val defaultSubtitle: String) {
    CURRENT(0, "16:9", "等比完整显示，比例不同时留边"),
    OFFICIAL(1, "4:3", "等比铺满封面框，比例不同时居中裁切"),
    BILIPAI(2, "16:10", "封面比例介于 16:9 与 4:3 之间，居中铺满");
    val label: String get() = defaultLabel
    val subtitle: String
        get() = when (this) {
            CURRENT -> R.string.home_settings_card_ratio_current
            OFFICIAL -> R.string.home_settings_card_ratio_official
            BILIPAI -> R.string.w17_card_style_cover_d
            else -> null
        }?.let { localizedString(it, defaultSubtitle) } ?: defaultSubtitle

    companion object {
        val DEFAULT: HomeFeedCardStyle = BILIPAI

        val displayOrder: List<HomeFeedCardStyle> = listOf(BILIPAI, CURRENT, OFFICIAL)

        fun fromValue(value: Int): HomeFeedCardStyle =
            entries.find { it.value == value } ?: DEFAULT
    }
}

/**
 * 网格列数为 1 时的卡片形态。
 * 横向列表是左封面右文字；大封面沿用多列网格的通栏封面，标题在封面下方。
 */
enum class SingleColumnCardStyle(val value: Int) {
    HORIZONTAL(0),
    LARGE_COVER(1);

    companion object {
        fun fromValue(value: Int): SingleColumnCardStyle =
            entries.find { it.value == value } ?: HORIZONTAL
    }
}

enum class HomeDurationStyle(val value: Int, private val defaultLabel: String) {
    OUTSIDE_COVER(0, "封面外"),
    OVERLAY_TEXT_ONLY(1, "封面内无底色"),
    HIDDEN(2, "隐藏");
    val label: String
        get() = when (this) {
            OUTSIDE_COVER -> R.string.appearance_home_duration_outside
            OVERLAY_TEXT_ONLY -> R.string.appearance_home_duration_overlay
            HIDDEN -> R.string.w11_hide
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): HomeDurationStyle =
            entries.find { it.value == value } ?: OUTSIDE_COVER
    }
}

/**
 * 首页/列表视频卡片标签（播放量、时长、信息区）表面效果。
 * 轻模糊在滚动时会降级为软玻璃，避免列表掉帧。
 */
enum class HomeCardBadgeEffectMode(
    val value: Int,
    private val defaultLabel: String,
    private val defaultSubtitle: String
) {
    OFF(0, "关闭", "纯文字标签，性能最好"),
    SOFT_GLASS(1, "软玻璃", "半透明描边拟态，无实时采样"),
    LIGHT_BLUR(2, "实时模糊", "开发中，请勿使用：Haze 采样壁纸/背景");
    val label: String
        get() = when (this) {
            OFF -> R.string.w15_off
            SOFT_GLASS -> R.string.w17_soft_glass
            LIGHT_BLUR -> R.string.w17_realtime_blur
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val subtitle: String
        get() = when (this) {
            OFF -> R.string.w17_badge_plain_d
            SOFT_GLASS -> R.string.w17_soft_glass_d
            LIGHT_BLUR -> R.string.w17_dev_haze_bg_d
            else -> null
        }?.let { localizedString(it, defaultSubtitle) } ?: defaultSubtitle

    companion object {
        fun fromValue(value: Int): HomeCardBadgeEffectMode =
            entries.find { it.value == value } ?: SOFT_GLASS
    }
}

/**
 * Card info strip (title + UP under cover) glass — independent of cover badge pills.
 * Realtime blur (Haze) and realtime liquid glass (LayerBackdrop) are separate modes.
 */
enum class HomeCardInfoGlassMode(
    val value: Int,
    private val defaultLabel: String,
    private val defaultSubtitle: String
) {
    OFF(0, "关闭", "实色/轻 tint，性能最好（推荐）"),
    REALTIME_BLUR(1, "实时模糊", "开发中，请勿使用：Haze 采样壁纸磨砂"),
    REALTIME_LIQUID_GLASS(2, "实时液态玻璃", "开发中，请勿使用：折射液态玻璃"),
    BLUR_AND_LIQUID(3, "模糊+液态", "开发中，请勿使用：Haze + 液态叠加");
    val label: String
        get() = when (this) {
            OFF -> R.string.w15_off
            REALTIME_BLUR -> R.string.w17_realtime_blur
            REALTIME_LIQUID_GLASS -> R.string.w17_realtime_lg
            BLUR_AND_LIQUID -> R.string.w17_blur_plus_lg
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val subtitle: String
        get() = when (this) {
            OFF -> R.string.w17_solid_tint_d
            REALTIME_BLUR -> R.string.w17_dev_haze_frost_d
            REALTIME_LIQUID_GLASS -> R.string.w17_dev_lg_d
            BLUR_AND_LIQUID -> R.string.w17_dev_blur_lg_d
            else -> null
        }?.let { localizedString(it, defaultSubtitle) } ?: defaultSubtitle

    val usesRealtimeBlur: Boolean
        get() = this == REALTIME_BLUR || this == BLUR_AND_LIQUID

    val usesRealtimeLiquidGlass: Boolean
        get() = this == REALTIME_LIQUID_GLASS || this == BLUR_AND_LIQUID

    companion object {
        fun fromValue(value: Int): HomeCardInfoGlassMode =
            entries.find { it.value == value } ?: OFF
    }
}

enum class BottomBarLiquidGlassPreset(
    val value: Int,
    private val defaultLabel: String,
    private val defaultDescription: String
) {
    BILIPAI_TUNED(
        0,
        "BiliPai 调校",
        "保留当前多层折射、色散和指示器动效"
    ),
    IOS26_REFINED(
        1,
        "iOS 26 玻璃",
        "厚边折射 + 顶光高亮环，无色散，沿用 BiliPai 指示器滑动与配色"
    );
    val label: String
        get() = when (this) {
            BILIPAI_TUNED -> R.string.w17_lg_pres_bilipai
            IOS26_REFINED -> R.string.w17_lg_pres_ios26
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            BILIPAI_TUNED -> R.string.w17_lg_pres_bilipai_d
            IOS26_REFINED -> R.string.w17_lg_pres_ios26_d
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
        fun fromValue(value: Int): BottomBarLiquidGlassPreset =
            entries.find { it.value == value } ?: BILIPAI_TUNED
    }
}

enum class CardRemovalDissolveMode {
    STANDARD,
    QUICK,
    OFF,
}

internal const val DEFAULT_CARD_TRANSITION_ENABLED = true

enum class CardTransitionMethod(val storageValue: String) {
    AUTO("auto"),
    OFFICIAL("official"),
    OPLUS_LEGACY("oplus_legacy"),
    VIVO_ONESHOT("vivo_oneshot"),
    XIAOMI_ROUNDED("xiaomi_rounded"),
    ANDROID_SHARED("android_shared"),
    STANDARD("standard");

    companion object {
        val Default = ANDROID_SHARED

        fun fromStorageValue(value: String?): CardTransitionMethod =
            entries.firstOrNull { it.storageValue == value } ?: Default
    }
}

enum class CardTransitionMotionPreset(val storageValue: String) {
    STANDARD("standard"),
    ELEGANT("elegant"),
    SNAPPY("snappy"),
    FLUID("fluid"),
    LIVELY("lively"),
    MINIMAL("minimal"),
    CUSTOM("custom");

    companion object {
        fun fromStorageValue(value: String?): CardTransitionMotionPreset =
            entries.firstOrNull { it.storageValue == value } ?: STANDARD
    }
}

enum class CardTransitionCurve(val storageValue: String) {
    STANDARD("standard"),
    ELEGANT("elegant"),
    SNAPPY("snappy"),
    FLUID("fluid"),
    LINEAR("linear"),
    CUSTOM_BEZIER("custom_bezier");

    companion object {
        fun fromStorageValue(value: String?): CardTransitionCurve =
            entries.firstOrNull { it.storageValue == value } ?: STANDARD
    }
}

enum class CardTransitionBlurRhythm(
    val storageValue: String,
    val blurRadiusScale: Float,
    val effectsResponseScale: Float,
    val maskResponseScale: Float,
) {
    FOLLOW_PRESET("follow_preset", 1.00f, 1.00f, 1.00f),
    GENTLE("gentle", 0.78f, 1.25f, 1.15f),
    TIGHT("tight", 1.00f, 0.72f, 0.78f),
    SUBTLE("subtle", 0.55f, 1.00f, 0.90f);

    companion object {
        fun fromStorageValue(value: String?): CardTransitionBlurRhythm =
            entries.firstOrNull { it.storageValue == value } ?: FOLLOW_PRESET
    }
}

@androidx.compose.runtime.Immutable
data class CardBezier(val x1: Float, val y1: Float, val x2: Float, val y2: Float) {
    fun points() = floatArrayOf(x1, y1, x2, y2)
    fun css() = "cubic-bezier($x1, $y1, $x2, $y2)"

    companion object {
        fun parse(text: String): CardBezier? {
            val input = text.trim()
            val body = if (input.startsWith("cubic-bezier(") && input.endsWith(")")) {
                input.substringAfter('(').dropLast(1)
            } else input
            val values = body.split(',', limit = 5)
            if (values.size != 4) return null
            val points = values.map { it.trim().toFloatOrNull()?.takeIf { v -> v in 0f..1f } ?: return null }
            return CardBezier(points[0], points[1], points[2], points[3])
        }
    }
}

@androidx.compose.runtime.Immutable
data class CardTransitionMotionConfig(
    val preset: CardTransitionMotionPreset = CardTransitionMotionPreset.STANDARD,
    val curve: CardTransitionCurve = CardTransitionCurve.STANDARD,
    val durationMillis: Int = DEFAULT_DURATION_MILLIS,
    val returnDurationRatio: Float = DEFAULT_RETURN_RATIO,
    val bezierX1: Float = DEFAULT_BEZIER_X1,
    val bezierY1: Float = DEFAULT_BEZIER_Y1,
    val bezierX2: Float = DEFAULT_BEZIER_X2,
    val bezierY2: Float = DEFAULT_BEZIER_Y2,
    val blurRhythm: CardTransitionBlurRhythm = CardTransitionBlurRhythm.FOLLOW_PRESET,
    val largeScreenDurationScalingEnabled: Boolean = true,
    val returnBezier: CardBezier? = null,
    val springEnabled: Boolean = false,
    val springDamping: Float = 1f,
    val springStiffness: Float = 360f,
) {
    val isDefaultStandard: Boolean
        get() = !springEnabled && returnBezier == null && curve == CardTransitionCurve.STANDARD &&
            durationMillis == DEFAULT_DURATION_MILLIS &&
            kotlin.math.abs(returnDurationRatio - DEFAULT_RETURN_RATIO) < 0.005f &&
            blurRhythm == CardTransitionBlurRhythm.FOLLOW_PRESET &&
            largeScreenDurationScalingEnabled

    fun normalized(): CardTransitionMotionConfig {
        val safeDuration = durationMillis.coerceIn(MIN_DURATION_MILLIS, MAX_DURATION_MILLIS)
        val safeReturnRatio = if (returnDurationRatio.isFinite()) {
            returnDurationRatio.coerceIn(MIN_RETURN_RATIO, MAX_RETURN_RATIO)
        } else {
            DEFAULT_RETURN_RATIO
        }
        val safeX1 = if (bezierX1.isFinite()) bezierX1.coerceIn(0f, 1f) else DEFAULT_BEZIER_X1
        val safeY1 = if (bezierY1.isFinite()) bezierY1.coerceIn(0f, 1f) else DEFAULT_BEZIER_Y1
        val safeX2 = if (bezierX2.isFinite()) bezierX2.coerceIn(0f, 1f) else DEFAULT_BEZIER_X2
        val safeY2 = if (bezierY2.isFinite()) bezierY2.coerceIn(0f, 1f) else DEFAULT_BEZIER_Y2
        return copy(
            durationMillis = safeDuration,
            returnDurationRatio = safeReturnRatio,
            bezierX1 = safeX1,
            bezierY1 = safeY1,
            bezierX2 = safeX2,
            bezierY2 = safeY2,
            returnBezier = returnBezier?.takeIf {
                it.x1 in 0f..1f && it.y1 in 0f..1f &&
                    it.x2 in 0f..1f && it.y2 in 0f..1f
            },
            springDamping = if (springDamping.isFinite()) springDamping.coerceIn(0.85f, 1.35f) else 1f,
            springStiffness = if (springStiffness.isFinite()) springStiffness.coerceIn(180f, 720f) else 360f,
        )
    }

    fun returnPoints(): CardBezier = returnBezier ?: when (curve) {
        CardTransitionCurve.STANDARD -> CardBezier(0.24f, 0.60f, 0.58f, 1f)
        CardTransitionCurve.ELEGANT -> CardBezier(0.22f, 0.20f, 0.26f, 1f)
        CardTransitionCurve.SNAPPY -> CardBezier(0.20f, 0.76f, 0.42f, 1f)
        CardTransitionCurve.FLUID -> CardBezier(0.18f, 0.82f, 0.34f, 1f)
        CardTransitionCurve.LINEAR -> CardBezier(0f, 0f, 1f, 1f)
        CardTransitionCurve.CUSTOM_BEZIER -> CardBezier(bezierX1, bezierY1, bezierX2, bezierY2)
    }

    fun effectiveControlPoints(): FloatArray = when (curve) {
        CardTransitionCurve.STANDARD -> floatArrayOf(0.24f, 0.60f, 0.32f, 1.00f)
        CardTransitionCurve.ELEGANT -> floatArrayOf(0.22f, 0.14f, 0.18f, 1.00f)
        CardTransitionCurve.SNAPPY -> floatArrayOf(0.18f, 0.78f, 0.24f, 1.00f)
        CardTransitionCurve.FLUID -> floatArrayOf(0.16f, 0.86f, 0.22f, 1.00f)
        CardTransitionCurve.LINEAR -> floatArrayOf(0.00f, 0.00f, 1.00f, 1.00f)
        CardTransitionCurve.CUSTOM_BEZIER -> floatArrayOf(bezierX1, bezierY1, bezierX2, bezierY2)
    }

    companion object {
        const val MIN_DURATION_MILLIS = 240
        const val MAX_DURATION_MILLIS = 900
        const val DEFAULT_DURATION_MILLIS = 360
        const val MIN_RETURN_RATIO = 0.65f
        const val MAX_RETURN_RATIO = 1.20f
        const val DEFAULT_RETURN_RATIO = 0.83f
        const val DEFAULT_BEZIER_X1 = 0.24f
        const val DEFAULT_BEZIER_Y1 = 0.60f
        const val DEFAULT_BEZIER_X2 = 0.32f
        const val DEFAULT_BEZIER_Y2 = 1.00f

        val Standard: CardTransitionMotionConfig = CardTransitionMotionConfig()

        fun forPreset(preset: CardTransitionMotionPreset): CardTransitionMotionConfig = when (preset) {
            CardTransitionMotionPreset.STANDARD -> CardTransitionMotionConfig(
                preset = CardTransitionMotionPreset.STANDARD,
                curve = CardTransitionCurve.STANDARD,
                durationMillis = 360,
                returnDurationRatio = 0.83f,
                bezierX1 = 0.24f,
                bezierY1 = 0.60f,
                bezierX2 = 0.32f,
                bezierY2 = 1.00f,
            )
            CardTransitionMotionPreset.ELEGANT -> CardTransitionMotionConfig(
                preset = CardTransitionMotionPreset.ELEGANT,
                curve = CardTransitionCurve.ELEGANT,
                durationMillis = 460,
                returnDurationRatio = 0.86f,
                bezierX1 = 0.22f,
                bezierY1 = 0.14f,
                bezierX2 = 0.18f,
                bezierY2 = 1.00f,
            )
            CardTransitionMotionPreset.SNAPPY -> CardTransitionMotionConfig(
                preset = CardTransitionMotionPreset.SNAPPY,
                curve = CardTransitionCurve.SNAPPY,
                durationMillis = 270,
                returnDurationRatio = 0.80f,
                bezierX1 = 0.18f,
                bezierY1 = 0.78f,
                bezierX2 = 0.24f,
                bezierY2 = 1.00f,
            )
            CardTransitionMotionPreset.FLUID -> CardTransitionMotionConfig(
                preset = CardTransitionMotionPreset.FLUID,
                curve = CardTransitionCurve.FLUID,
                durationMillis = 410,
                returnDurationRatio = 0.84f,
                bezierX1 = 0.16f,
                bezierY1 = 0.86f,
                bezierX2 = 0.22f,
                bezierY2 = 1.00f,
            )
            CardTransitionMotionPreset.LIVELY -> Standard.copy(
                preset = preset, durationMillis = 380, returnDurationRatio = 310f / 380f,
                springEnabled = true, springDamping = 0.88f, springStiffness = 420f,
            )
            CardTransitionMotionPreset.MINIMAL -> Standard.copy(
                preset = preset, durationMillis = 240, returnDurationRatio = 220f / 240f,
                curve = CardTransitionCurve.CUSTOM_BEZIER,
                bezierX1 = 0.26f, bezierY1 = 0.44f, bezierX2 = 0.45f, bezierY2 = 1f,
            )
            CardTransitionMotionPreset.CUSTOM -> Standard.copy(preset = CardTransitionMotionPreset.CUSTOM)
        }
    }
}

@androidx.compose.runtime.Immutable
data class SavedCardTransitionPreset(
    val id: String,
    val name: String,
    val config: CardTransitionMotionConfig,
)

object CardTransitionPresetCodec {
    private const val SHARE_FORMAT = "bilipai_card_transition_preset_v1"
    const val MAX_SAVED_PRESETS = 12
    const val MAX_NAME_LENGTH = 24

    fun sanitizeName(raw: String): String =
        raw.trim().replace("\n", " ").take(MAX_NAME_LENGTH)

    fun encodeSavedList(presets: List<SavedCardTransitionPreset>): String {
        val array = org.json.JSONArray()
        presets.take(MAX_SAVED_PRESETS).forEach { item ->
            array.put(toJsonObject(item))
        }
        return array.toString()
    }

    fun decodeSavedList(raw: String?): List<SavedCardTransitionPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until array.length().coerceAtMost(MAX_SAVED_PRESETS)) {
                    val obj = array.optJSONObject(i) ?: continue
                    fromJsonObject(obj)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeSharePayload(name: String, config: CardTransitionMotionConfig): String {
        val safeName = sanitizeName(name).ifEmpty { "Custom" }
        val obj = toJsonObject(
            SavedCardTransitionPreset(
                id = "",
                name = safeName,
                config = config.normalized(),
            )
        )
        obj.remove("id")
        obj.put("format", SHARE_FORMAT)
        return obj.toString()
    }

    fun decodeSharePayload(raw: String): SavedCardTransitionPreset? {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val jsonSlice = trimmed.substring(start, end + 1)
        return runCatching {
            val obj = org.json.JSONObject(jsonSlice)
            val format = obj.optString("format", "")
            if (format.isNotEmpty() && format != SHARE_FORMAT) return null
            if (!obj.has("durationMillis") && !obj.has("curve")) return null
            fromJsonObject(obj)
        }.getOrNull()
    }

    private fun toJsonObject(item: SavedCardTransitionPreset): org.json.JSONObject {
        val safe = item.config.normalized()
        return org.json.JSONObject().apply {
            if (item.id.isNotEmpty()) put("id", item.id)
            put("name", sanitizeName(item.name).ifEmpty { "Preset" })
            put("preset", safe.preset.storageValue)
            put("curve", safe.curve.storageValue)
            put("durationMillis", safe.durationMillis)
            put("returnDurationRatio", safe.returnDurationRatio.toDouble())
            put("bezierX1", safe.bezierX1.toDouble())
            put("bezierY1", safe.bezierY1.toDouble())
            put("bezierX2", safe.bezierX2.toDouble())
            put("bezierY2", safe.bezierY2.toDouble())
            safe.returnBezier?.let { put("returnBezier", it.css()) }
            put("springEnabled", safe.springEnabled)
            put("springDamping", safe.springDamping.toDouble())
            put("springStiffness", safe.springStiffness.toDouble())
            put("blurRhythm", safe.blurRhythm.storageValue)
            put("largeScreenDurationScalingEnabled", safe.largeScreenDurationScalingEnabled)
        }
    }

    private fun fromJsonObject(obj: org.json.JSONObject): SavedCardTransitionPreset? {
        val name = sanitizeName(obj.optString("name", "")).ifEmpty { return null }
        val id = obj.optString("id", "").ifBlank { java.util.UUID.randomUUID().toString() }
        val defaults = CardTransitionMotionConfig.Standard
        val config = CardTransitionMotionConfig(
            preset = CardTransitionMotionPreset.fromStorageValue(obj.optString("preset", CardTransitionMotionPreset.CUSTOM.storageValue)),
            curve = CardTransitionCurve.fromStorageValue(obj.optString("curve", defaults.curve.storageValue)),
            durationMillis = obj.optInt("durationMillis", defaults.durationMillis),
            returnDurationRatio = obj.optDouble("returnDurationRatio", defaults.returnDurationRatio.toDouble()).toFloat(),
            bezierX1 = obj.optDouble("bezierX1", defaults.bezierX1.toDouble()).toFloat(),
            bezierY1 = obj.optDouble("bezierY1", defaults.bezierY1.toDouble()).toFloat(),
            bezierX2 = obj.optDouble("bezierX2", defaults.bezierX2.toDouble()).toFloat(),
            bezierY2 = obj.optDouble("bezierY2", defaults.bezierY2.toDouble()).toFloat(),
            returnBezier = CardBezier.parse(obj.optString("returnBezier", "")),
            springEnabled = obj.optBoolean("springEnabled", false),
            springDamping = obj.optDouble("springDamping", 1.0).toFloat(),
            springStiffness = obj.optDouble("springStiffness", 360.0).toFloat(),
            blurRhythm = CardTransitionBlurRhythm.fromStorageValue(obj.optString("blurRhythm", defaults.blurRhythm.storageValue)),
            largeScreenDurationScalingEnabled = obj.optBoolean("largeScreenDurationScalingEnabled", true),
        ).normalized()
        return SavedCardTransitionPreset(id = id, name = name, config = config)
    }
}

@androidx.compose.runtime.Immutable
data class HomeSettings(
    val displayMode: Int = 0,              // 展示模式 (0=网格, 1=故事卡片)
    val isBottomBarFloating: Boolean = false,
    val navigationIconCrossScaleEnabled: Boolean = true,
    val bottomBarLabelMode: Int = 0,       // (0=图标+文字, 1=仅图标, 2=仅文字)
    val topTabLabelMode: Int = 2,          // (0=图标+文字, 1=仅图标, 2=仅文字)
    val partitionSideRailOnRight: Boolean = false,
    val hideTopTabs: Boolean = false,
    val homeTopRightAction: HomeTopRightAction = HomeTopRightAction.SETTINGS,
    val homeAvatarDrawerEnabled: Boolean = false,
    val homeTopTabSwipeDrawerEnabled: Boolean = true,
    val homeDrawerItemOrder: List<String> =
        com.android.purebilibili.feature.home.components.DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS,
    val homeDrawerHiddenItems: Set<String> = emptySet(),
    val homeTopLayoutOrder: HomeTopLayoutOrder = HomeTopLayoutOrder.SEARCH_THEN_TABS,
    val isHeaderBlurEnabled: Boolean = false,
    val headerBlurMode: HomeHeaderBlurMode = HomeHeaderBlurMode.ALWAYS_OFF,
    val isBottomBarBlurEnabled: Boolean = false,
    val isTopBarLiquidGlassEnabled: Boolean = false,
    val isHomeSearchLiquidGlassEnabled: Boolean = false,
    val isBottomBarLiquidGlassEnabled: Boolean = false,
    val bottomBarLiquidGlassPreset: BottomBarLiquidGlassPreset =
        BottomBarLiquidGlassPreset.BILIPAI_TUNED,
    val isBottomBarSearchEnabled: Boolean = false,
    val bottomBarSearchInsideDock: Boolean = false,
    val keepHomeTopSearchWithBottomSearch: Boolean = false,
    val listScopedSearchEnabled: Boolean = false,
    val linkedDockMergeOnScrollEnabled: Boolean = true,
    val bottomBarScrollCompactEnabled: Boolean = true,
    val bottomBarSearchAutoExpandMode: BottomBarSearchAutoExpandMode =
        BottomBarSearchAutoExpandMode.EXPAND_AT_HOME_TOP,
    val bottomBarSearchLayoutMode: BottomBarSearchLayoutMode =
        BottomBarSearchLayoutMode.FULL_DOCK,
    val androidNativeLiquidGlassEnabled: Boolean = false,
    val liquidGlassScenes: com.android.purebilibili.core.ui.AppLiquidGlassSettings = com.android.purebilibili.core.ui.AppLiquidGlassSettings(),
    val liquidGlassStyle: LiquidGlassStyle = LiquidGlassStyle.CLASSIC, // [New]
    val liquidGlassMode: LiquidGlassMode = LiquidGlassMode.BALANCED,
    val liquidGlassStrength: Float = 0.52f,
    val liquidGlassProgress: Float = 0.5f,
    val liquidGlassReadabilityMode: LiquidGlassReadabilityMode =
        LiquidGlassReadabilityMode.STABLE,
    val liquidGlassAdvancedSettings: LiquidGlassAdvancedSettings = LiquidGlassAdvancedSettings(),
    val homeHeaderCollapseMode: HomeHeaderCollapseMode = HomeHeaderCollapseMode.BOTH,
    val homeBarHideType: HomeBarHideType = HomeBarHideType.SYNC,
    val commonListHeaderCollapseMode: CommonListHeaderCollapseMode =
        CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL,
    val isHeaderCollapseEnabled: Boolean = true,
    val showPgcTimeline: Boolean = true,
    val gridColumnCount: Int = 0, // 宽屏横屏列数 (0=自动, 1-7=固定)
    val gridColumnCountCompact: Int = 0, // [New] 窄屏（折叠屏外屏/手机竖屏）独立列数记忆 (0=自动)
    val gridColumnCountWidePortrait: Int = gridColumnCount,
    val gridColumnCustomizationEnabled: Boolean = true,
    val gridColumnsSharedAcrossPages: Boolean = true,
    val pinchToChangeGridColumnsEnabled: Boolean = true, // [新增] 双指缩放切换网格列数
    val homeFeedCardWidthPreset: HomeFeedCardWidthPreset = HomeFeedCardWidthPreset.AUTO,
    val homeFeedCardStyle: HomeFeedCardStyle = HomeFeedCardStyle.DEFAULT,
    val singleColumnCardStyle: SingleColumnCardStyle = SingleColumnCardStyle.HORIZONTAL,
    val homeHeroCarouselEnabled: Boolean = false,
    val homeHeroCarouselAutoplayEnabled: Boolean = false,
    val homeRefreshTipVisible: Boolean = true, // 推荐流刷新后在旧内容分界处显示提示
    val homeRefreshCount: Int = DEFAULT_HOME_REFRESH_COUNT,
    val refreshLocatorButtonVisible: Boolean = true,
    val refreshLocatorDurationSeconds: Int = 3, // 0 表示不自动收起
    val refreshLocatorPositionX: Float = 1f,
    val refreshLocatorPositionY: Float = 1f,
    val homeRefreshUndoVisible: Boolean = true, // 刷新后的撤销按钮默认开启，防止手滑丢失想看的视频
    val cardAnimationEnabled: Boolean = false,    //  卡片进场动画（默认关闭）
    val cardTransitionEnabled: Boolean = DEFAULT_CARD_TRANSITION_ENABLED,
    val cardTransitionMethod: CardTransitionMethod = CardTransitionMethod.Default,
    val cardTransitionMotionConfig: CardTransitionMotionConfig = CardTransitionMotionConfig.Standard,
    val cardRemovalDissolveMode: CardRemovalDissolveMode = CardRemovalDissolveMode.STANDARD,
    // [Retired] 旧的首页 feed「智能流畅优先」，固定关闭。
    // 运行时视觉守卫是另一套机制，见 [runtimeVisualGuardEnabled]。
    val smartVisualGuardEnabled: Boolean = false,
    // 运行时视觉守卫：连续掉帧时自动降级毛玻璃/液态玻璃/景深。
    // 影响面覆盖全 App 视觉，必须保留 kill switch——某机型 JankStats 读数异常时可关闭。
    val runtimeVisualGuardEnabled: Boolean = true,
    val compactVideoStatsOnCover: Boolean = false, // 播放/弹幕位于信息区，不叠加在封面上
    val lowQualityHomeCoverInDataSaver: Boolean = false, // 省流量时全局封面使用低清晰度
    // 卡片标签 / 信息区玻璃效果已下线，保留字段仅为兼容旧数据结构。
    val showHomeCoverGlassBadges: Boolean = false,
    val showHomeInfoGlassBadges: Boolean = false,
    val homeCardBadgeEffectMode: HomeCardBadgeEffectMode = HomeCardBadgeEffectMode.OFF,
    val homeCardInfoGlassMode: HomeCardInfoGlassMode = HomeCardInfoGlassMode.OFF,
    val homeWallpaperEffectMode: HomeWallpaperEffectMode = HomeWallpaperEffectMode.OFF,
    val homeWallpaperEffectScope: HomeWallpaperEffectScope = HomeWallpaperEffectScope.DEFAULT,
    val homeWallpaperCustomBlurDp: Float = UNSET_HOME_WALLPAPER_BLUR_DP,
    val homeWallpaperDimPercent: Int = UNSET_HOME_WALLPAPER_DIM_PERCENT,
    val showHomeUpBadges: Boolean = false, // 首页和相关推荐 UP 主标识显示(默认关闭,设置后全局生效)
    val showHomeUpAvatars: Boolean = false, // 首页视频卡片 UP 主头像显示(默认关闭,设置后全局生效)
    val showHomePublishTime: Boolean = true, // 首页视频卡片发布时间（默认显示，可关闭）
    val showFullVideoCardContent: Boolean = false, // 视频卡片标题完整展示(默认关闭,设置后全局生效)
    val videoCardLongPressActionEnabled: Boolean = true, // 长按视频卡片快捷操作与预览（默认开启）
    val videoCardOpenUpSpace: Boolean = true,
    val homeCardDynamicTintEnabled: Boolean = false, // 卡片动态取色
    val homeCardFixedBlurEnabled: Boolean = false,
    val homeCardFrostedGlassEnabled: Boolean = false, // 卡片毛玻璃
    val homeDurationStyle: HomeDurationStyle = HomeDurationStyle.OUTSIDE_COVER,
    val easterEggEnabled: Boolean = false, // 下拉刷新趣味提示开关
    //  [修复] 默认值改为 true，避免在 Flow 加载实际值之前错误触发弹窗
    // 当 Flow 加载完成后，如果实际值是 false，LaunchedEffect 会再次触发并显示弹窗
    val crashTrackingConsentShown: Boolean = true
) {
    fun isGlassSceneEnabled(scene: com.android.purebilibili.core.ui.AppLiquidGlassScene): Boolean =
        androidNativeLiquidGlassEnabled && liquidGlassScenes.isEnabled(scene)

    val bottomDockGlassEnabled: Boolean get() = isGlassSceneEnabled(com.android.purebilibili.core.ui.AppLiquidGlassScene.BOTTOM_DOCK)
    val homeTopGlassEnabled: Boolean get() = isGlassSceneEnabled(com.android.purebilibili.core.ui.AppLiquidGlassScene.HOME_TOP_BAR)
    val homeSearchGlassEnabled: Boolean get() = isGlassSceneEnabled(com.android.purebilibili.core.ui.AppLiquidGlassScene.HOME_SEARCH)
    val commentBarGlassEnabled: Boolean get() = isGlassSceneEnabled(com.android.purebilibili.core.ui.AppLiquidGlassScene.COMMENT_BAR)
    val otherGlassEnabled: Boolean get() = isGlassSceneEnabled(com.android.purebilibili.core.ui.AppLiquidGlassScene.OTHER_COMPONENTS)
    val playerGlassEnabled: Boolean get() = isGlassSceneEnabled(com.android.purebilibili.core.ui.AppLiquidGlassScene.PLAYER_CONTROLS)
    val popupGlassEnabled: Boolean get() = isGlassSceneEnabled(com.android.purebilibili.core.ui.AppLiquidGlassScene.MENUS_DIALOGS)
    val nowPlayingGlassEnabled: Boolean get() = isGlassSceneEnabled(com.android.purebilibili.core.ui.AppLiquidGlassScene.NOW_PLAYING)
    val isLiquidGlassEnabled: Boolean get() = otherGlassEnabled
}

enum class HomeCardBackgroundMode {
    OFF,
    FOLLOW_IMAGE,
    FIXED_BLUR;

    companion object {
        fun fromSettings(dynamicTint: Boolean, fixedBlur: Boolean): HomeCardBackgroundMode = when {
            fixedBlur -> FIXED_BLUR
            dynamicTint -> FOLLOW_IMAGE
            else -> OFF
        }
    }
}

internal fun resolveHomeCardFrostedGlassEnabled(
    storedValue: Boolean?,
    legacyCombinedValue: Boolean?,
): Boolean = storedValue ?: legacyCombinedValue ?: false

enum class SettingsIconGlyphs {
    ORIGINAL,
    PHOSPHOR_GLOBAL,
    PHOSPHOR;

    val usesGlobalPhosphor: Boolean
        get() = this == PHOSPHOR_GLOBAL

    companion object {
        fun fromStorageValue(value: String?): SettingsIconGlyphs = when (value) {
            PHOSPHOR_GLOBAL.name -> PHOSPHOR_GLOBAL
            PHOSPHOR.name -> PHOSPHOR
            else -> ORIGINAL
        }
    }
}

data class AppThemeSettings(
    val uiStyle: AppUiStyle = AppUiStyle.MATERIAL3,
    val themeMode: AppThemeMode = AppThemeMode.FOLLOW_SYSTEM,
    val darkThemeSchedule: DarkThemeSchedule = DarkThemeSchedule(),
    val darkThemeStyle: DarkThemeStyle = DarkThemeStyle.DEFAULT,
    val appLanguage: AppLanguage = AppLanguage.FOLLOW_SYSTEM,
    val md3ColorSource: Md3ColorSource = Md3ColorSource.FOLLOW_WALLPAPER,
    val md3CustomColorHex: String = "#007AFF",
    val themeRoleOverrides: ThemeRoleOverrides = ThemeRoleOverrides(),
    val wallpaperPaletteOverrides: WallpaperPaletteOverrides = WallpaperPaletteOverrides(),
    val seedPaletteStyle: SeedPaletteStyle = SeedPaletteStyle.Standard,
    val colorStyle: PaletteStyle = PaletteStyle.TonalSpot,
    val colorSpec: ColorSpec.SpecVersion = ColorSpec.SpecVersion.SPEC_2025,
    val colorContrast: Contrast = Contrast.Default,
    val themeColorIndex: Int = 0,
    val appFontSizePreset: AppFontSizePreset = AppFontSizePreset.DEFAULT,
    val appFontWeightPreset: AppFontWeightPreset = AppFontWeightPreset.FOLLOW_THEME,
    val appLineHeightPreset: AppLineHeightPreset = AppLineHeightPreset.STANDARD,
    val appReadingFontSizePreset: AppReadingFontSizePreset = AppReadingFontSizePreset.FOLLOW_APP,
    val appFontFileName: String = "",
    val appUiScalePreset: AppUiScalePreset = AppUiScalePreset.STANDARD,
    val appDpiOverridePercent: Int = 0,
    val appGestureScreenshotEnabled: Boolean = false,
    val appScreenshotGestureMode: AppScreenshotGestureMode =
        AppScreenshotGestureMode.TOP_RIGHT_TWO_FINGER_LONG_PRESS,
    val appScreenshotCaptureMode: AppScreenshotCaptureMode =
        AppScreenshotCaptureMode.FULL_WINDOW,
    val appScreenshotWatermarkEnabled: Boolean = false,
    val globalScreenshotShareOverlayEnabled: Boolean = true,
    val appIconStyle: AppIconStyle = AppIconStyle.AUTO,
    val appLineIconColor: Int? = null,
    val appListItemStyle: AppListItemStyle = AppListItemStyle.AUTO,
    val singleChoicePresentation: AppSingleChoicePresentation =
        AppSingleChoicePresentation.WINDOW_POPUP,
    val settingsIconGlyphs: SettingsIconGlyphs = SettingsIconGlyphs.ORIGINAL,
    val themeSwitchTransitionStyle: com.android.purebilibili.core.theme.ThemeSwitchTransitionStyle =
        com.android.purebilibili.core.theme.ThemeSwitchTransitionStyle.RADIAL_REVEAL,
)

data class ThemeModeRoleOverrides(
    val backgroundHex: String,
    val primaryTextHex: String,
    val secondaryTextHex: String,
    val controlAccentHex: String
)

data class ThemeRoleOverrides(
    val enabled: Boolean = false,
    val light: ThemeModeRoleOverrides = ThemeModeRoleOverrides(
        backgroundHex = "#FFFDF8",
        primaryTextHex = "#1C1B1F",
        secondaryTextHex = "#49454F",
        controlAccentHex = "#0061A4"
    ),
    val dark: ThemeModeRoleOverrides = ThemeModeRoleOverrides(
        backgroundHex = "#121212",
        primaryTextHex = "#E6E1E5",
        secondaryTextHex = "#CAC4D0",
        controlAccentHex = "#9ECAFF"
    )
)

enum class BottomBarSearchAutoExpandMode(val value: Int, private val defaultLabel: String) {
    EXPAND_WHEN_SCROLLING_DOWN(0, "下滑展开"),
    EXPAND_AT_HOME_TOP(1, "顶部展开"),
    DISABLED(2, "不自动展开");
    val label: String
        get() = when (this) {
            EXPAND_WHEN_SCROLLING_DOWN -> R.string.w17_srch_expand_pull
            EXPAND_AT_HOME_TOP -> R.string.w17_srch_expand_top
            DISABLED -> R.string.w17_srch_no_auto
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): BottomBarSearchAutoExpandMode =
            entries.find { it.value == value } ?: EXPAND_AT_HOME_TOP
    }
}

enum class BottomBarSearchLayoutMode(val value: Int, private val defaultLabel: String) {
    FULL_DOCK(0, "完整底栏"),
    HOME_AND_SEARCH(1, "首页与搜索");
    val label: String
        get() = when (this) {
            FULL_DOCK -> R.string.w17_bar_layout_full
            HOME_AND_SEARCH -> R.string.w17_bar_layout_min
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): BottomBarSearchLayoutMode =
            entries.find { it.value == value } ?: FULL_DOCK
    }
}

const val UNSET_HOME_WALLPAPER_BLUR_DP = -1f
const val MAX_HOME_WALLPAPER_BLUR_DP = 60f
const val UNSET_HOME_WALLPAPER_DIM_PERCENT = -1
const val MAX_HOME_WALLPAPER_DIM_PERCENT = 80

fun sanitizeHomeWallpaperCustomBlurDp(value: Float): Float =
    if (!value.isFinite() || value < 0f) UNSET_HOME_WALLPAPER_BLUR_DP
    else value.coerceIn(0f, MAX_HOME_WALLPAPER_BLUR_DP)

fun sanitizeHomeWallpaperDimPercent(value: Int): Int =
    if (value < 0) UNSET_HOME_WALLPAPER_DIM_PERCENT
    else value.coerceIn(0, MAX_HOME_WALLPAPER_DIM_PERCENT)

enum class HomeWallpaperEffectMode(val value: Int, private val defaultLabel: String) {
    OFF(0, "关闭"),
    SOFT_BLUR(1, "轻微模糊"),
    ORIGINAL(2, "原图"),
    STRONG_BLUR(3, "强模糊");
    val label: String
        get() = when (this) {
            OFF -> R.string.w15_off
            SOFT_BLUR -> R.string.w17_blur_subtle
            ORIGINAL -> R.string.appearance_wallpaper_effect_original
            STRONG_BLUR -> R.string.appearance_wallpaper_effect_strong
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): HomeWallpaperEffectMode =
            entries.find { it.value == value } ?: SOFT_BLUR
    }
}

enum class HomeWallpaperEffectScope(val value: Int, private val defaultLabel: String) {
    HOME_ONLY(0, "仅首页"),
    BROWSING(2, "浏览页面"),
    GLOBAL(1, "全局页面");

    val usesRootWallpaper: Boolean
        get() = this != HOME_ONLY

    val label: String
        get() = when (this) {
            HOME_ONLY -> R.string.appearance_wallpaper_scope_home
            BROWSING -> R.string.appearance_wallpaper_scope_browsing
            GLOBAL -> R.string.appearance_wallpaper_scope_global
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        val DEFAULT = BROWSING

        fun fromValue(value: Int): HomeWallpaperEffectScope =
            entries.find { it.value == value } ?: DEFAULT
    }
}

enum class HomeTopRightAction(val value: Int, private val defaultLabel: String) {
    SETTINGS(0, "设置"),
    INBOX(1, "消息");
    val label: String
        get() = when (this) {
            SETTINGS -> R.string.settings_title
            INBOX -> R.string.w14_msg_title
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): HomeTopRightAction =
            entries.find { it.value == value } ?: SETTINGS
    }
}

enum class HomeTopLayoutOrder(val value: Int, private val defaultLabel: String) {
    SEARCH_THEN_TABS(0, "搜索在上"),
    TABS_THEN_SEARCH(1, "标签在上");
    val label: String
        get() = when (this) {
            SEARCH_THEN_TABS -> R.string.w17_hdr_order_search_top
            TABS_THEN_SEARCH -> R.string.w17_hdr_order_tabs_top
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): HomeTopLayoutOrder =
            entries.find { it.value == value } ?: SEARCH_THEN_TABS
    }
}

enum class HomeHeaderCollapseMode(
    val value: Int,
    private val defaultLabel: String,
    private val defaultDescription: String,
    val collapseSearch: Boolean,
    val collapseTabs: Boolean
) {
    SEARCH_ONLY(0, "仅搜索", "浏览下方内容时只收起搜索框", true, false),
    TABS_ONLY(1, "仅标签", "浏览下方内容时只收起分类栏", false, true),
    BOTH(2, "都收起", "浏览下方内容时，搜索框和分类栏都收起", true, true),
    OFF(3, "始终显示", "搜索框和分类栏始终显示", false, false),
    SHOW_AT_TOP_ONLY(4, "仅回顶显示", "浏览下方内容时收起搜索框和分类栏，仅回到列表顶部时恢复", true, true);
    val label: String
        get() = when (this) {
            SEARCH_ONLY -> R.string.w17_hdr_col_search
            TABS_ONLY -> R.string.w17_hdr_col_tabs
            BOTH -> R.string.w17_hdr_col_both
            OFF -> R.string.pb_insight_always
            SHOW_AT_TOP_ONLY -> R.string.appearance_header_top_only
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            SEARCH_ONLY -> R.string.w17_hdr_col_search_d
            TABS_ONLY -> R.string.w17_hdr_col_tabs_d
            BOTH -> R.string.w17_hdr_col_both_d
            OFF -> R.string.w17_hdr_col_none_d
            SHOW_AT_TOP_ONLY -> R.string.w17_hdr_col_both_top_d
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    val hasAnyCollapse: Boolean
        get() = collapseSearch || collapseTabs

    val hideTopBar: Boolean
        get() = collapseSearch

    companion object {
        fun fromValue(value: Int): HomeHeaderCollapseMode =
            entries.find { it.value == value } ?: BOTH

        fun fromLegacyBoolean(value: Boolean): HomeHeaderCollapseMode =
            if (value) BOTH else OFF
    }
}

enum class HomeBarHideType(
    val value: Int,
    private val defaultLabel: String,
    private val defaultDescription: String
) {
    SYNC(0, "同步", "顶栏高度跟随手指滑动，向上滑动收起、反向下拉展开"),
    INSTANT(1, "即时", "识别滑动方向后，顶栏整段收起或展开");
    val label: String
        get() = when (this) {
            SYNC -> R.string.w17_hdr_anim_sync
            INSTANT -> R.string.w17_hdr_anim_snap
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            SYNC -> R.string.w17_hdr_anim_sync_d
            INSTANT -> R.string.w17_hdr_anim_snap_d
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
        fun fromValue(value: Int): HomeBarHideType =
            entries.find { it.value == value } ?: SYNC
    }
}

enum class CommonListHeaderCollapseMode(
    val value: Int,
    private val defaultLabel: String,
    private val defaultDescription: String
) {
    ALWAYS_VISIBLE(0, "始终显示", "历史记录和收藏夹等通用列表的顶部栏保持展开"),
    SHOW_ON_REVERSE_SCROLL(1, "上滑时显示", "向下浏览时折叠，反向上滑时恢复"),
    SHOW_AT_TOP_ONLY(2, "仅回顶显示", "向下浏览时折叠，仅回到列表顶部时恢复");
    val label: String
        get() = when (this) {
            ALWAYS_VISIBLE -> R.string.pb_insight_always
            SHOW_ON_REVERSE_SCROLL -> R.string.appearance_header_reverse_scroll
            SHOW_AT_TOP_ONLY -> R.string.appearance_header_top_only
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            ALWAYS_VISIBLE -> R.string.w17_sm_common_hdr_exp
            SHOW_ON_REVERSE_SCROLL -> R.string.w17_sm_hdr_scroll_up
            SHOW_AT_TOP_ONLY -> R.string.w17_sm_hdr_scroll_top
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
        fun fromValue(value: Int): CommonListHeaderCollapseMode =
            entries.find { it.value == value } ?: SHOW_ON_REVERSE_SCROLL
    }
}

internal fun resolveHomeHeaderCollapseModeForTopBarHide(
    hideTopBar: Boolean
): HomeHeaderCollapseMode {
    return if (hideTopBar) HomeHeaderCollapseMode.BOTH else HomeHeaderCollapseMode.OFF
}

@Suppress("UNUSED_PARAMETER")
internal fun resolveHomeHeaderCollapseModeForTopTabs(
    currentMode: HomeHeaderCollapseMode,
    collapseTabs: Boolean
): HomeHeaderCollapseMode {
    return resolveHomeHeaderCollapseModeForTopBarHide(currentMode.hideTopBar)
}

@Suppress("UNUSED_PARAMETER")
internal fun resolveHomeHeaderCollapseModeForSearch(
    currentMode: HomeHeaderCollapseMode,
    collapseSearch: Boolean
): HomeHeaderCollapseMode {
    return resolveHomeHeaderCollapseModeForTopBarHide(collapseSearch)
}

internal fun resolveUiPresetPreferenceValue(rawValue: Int?): UiPreset {
    return UiPreset.fromValue(rawValue ?: UiPreset.MD3.value)
}

internal fun resolveAndroidNativeVariantPreferenceValue(rawValue: Int?): AndroidNativeVariant {
    return AndroidNativeVariant.fromValue(rawValue ?: AndroidNativeVariant.MATERIAL3.value)
}

enum class DanmakuPanelWidthMode(val value: Int, private val defaultLabel: String, val widthFraction: Float) {
    FULL(0, "全宽", 1f),
    HALF(1, "半屏", 0.5f),
    THIRD(2, "1/3 屏", 1f / 3f);
    val label: String
        get() = when (this) {
            FULL -> R.string.w17_sm_full_width
            HALF -> R.string.vp_dm_area_half
            THIRD -> R.string.w17_sm_one_third
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): DanmakuPanelWidthMode =
            entries.find { it.value == value } ?: THIRD
    }
}

enum class PortraitDanmakuDisplayAreaMode(
    val value: Int,
    private val defaultLabel: String,
    private val defaultDescription: String,
) {
    VIDEO_VIEWPORT(0, "视频画面", "仅在视频画面内显示，按显示区域比例排布"),
    SCREEN_TOP(1, "视频上方", "横屏视频优先铺满上方留白区，不受显示区域比例压缩"),
    FULL_SCREEN(2, "全屏", "覆盖整个竖屏区域，按显示区域比例排布");
    val label: String
        get() = when (this) {
            VIDEO_VIEWPORT -> R.string.w17_sm_dm_area_vid
            SCREEN_TOP -> R.string.w17_sm_dm_area_top
            FULL_SCREEN -> R.string.w9v_fs_enter
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            VIDEO_VIEWPORT -> R.string.w17_sm_dm_area_vid_d
            SCREEN_TOP -> R.string.w17_sm_dm_area_top_d
            FULL_SCREEN -> R.string.w17_sm_dm_area_full_d
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
        fun fromValue(value: Int): PortraitDanmakuDisplayAreaMode =
            entries.find { it.value == value } ?: SCREEN_TOP
    }
}

enum class TabletCommentPanelWidthPreset(
    val value: Int,
    private val defaultLabel: String
) {
    COMPACT(0, "窄"),
    STANDARD(1, "标准"),
    WIDE(2, "宽"),
    ULTRA_WIDE(3, "超宽");
    val label: String
        get() = when (this) {
            COMPACT -> R.string.pb_opt_width_compact
            STANDARD -> R.string.w15_tw_curve_std
            WIDE -> R.string.pb_opt_width_wide
            ULTRA_WIDE -> R.string.pb_opt_width_ultra_wide
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): TabletCommentPanelWidthPreset =
            entries.find { it.value == value } ?: STANDARD
    }
}

enum class TabletSecondaryDefaultTab(val value: Int, private val defaultLabel: String) {
    COMMENTS(0, "评论"),
    RELATED(1, "推荐");
    val label: String
        get() = when (this) {
            COMMENTS -> R.string.w9v_comment
            RELATED -> R.string.bottom_nav_home
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromValue(value: Int): TabletSecondaryDefaultTab =
            entries.find { it.value == value } ?: RELATED
    }
}

internal fun normalizeDanmakuFullscreenPanelWidthMode(
    mode: DanmakuPanelWidthMode
): DanmakuPanelWidthMode = DanmakuPanelWidthMode.THIRD

enum class DanmakuSettingsScope(
    val keyPrefix: String,
    val badgeLabel: String,
    private val defaultSubtitle: String
) {
    PORTRAIT(
        keyPrefix = "portrait",
        badgeLabel = "非全屏专用",
        defaultSubtitle = "弹幕开关、智能遮罩、行距和区域与全屏同步，字号及其余样式独立"
    ),
    LANDSCAPE(
        keyPrefix = "landscape",
        badgeLabel = "全屏专用",
        defaultSubtitle = "弹幕开关、智能遮罩、行距和区域与非全屏同步，字号及其余样式独立"
    );
    val subtitle: String
        get() = when (this) {
            PORTRAIT -> R.string.w17_sm_dm_scope_nonfs_d
            LANDSCAPE -> R.string.w17_sm_dm_scope_fs_d
            else -> null
        }?.let { localizedString(it, defaultSubtitle) } ?: defaultSubtitle
}

internal fun resolveDanmakuSettingsScope(isLandscape: Boolean): DanmakuSettingsScope {
    return if (isLandscape) DanmakuSettingsScope.LANDSCAPE else DanmakuSettingsScope.PORTRAIT
}

data class DanmakuSettings(
    val tapInteractionEnabled: Boolean = true,
    val enabled: Boolean = true,
    val opacity: Float = DANMAKU_DEFAULT_OPACITY,
    val fontScale: Float = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_FONT_SCALE,
    val speed: Float = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_SPEED,
    val displayArea: Float = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_DISPLAY_AREA,
    val fontWeight: Int = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_FONT_WEIGHT,
    val strokeWidth: Float = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_STROKE_WIDTH,
    val darkBgAdaptiveStroke: Boolean = false,
    val textColor: Int = 0, // 0=保持原色；非 0=统一覆盖弹幕颜色并关闭渐变
    val lineHeight: Float = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_LINE_HEIGHT,
    val scrollDurationSeconds: Float = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_SCROLL_DURATION_SECONDS,
    val staticDurationSeconds: Float = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_STATIC_DURATION_SECONDS,
    val scrollFixedVelocity: Boolean = false,
    val staticDanmakuToScroll: Boolean = false,
    val massiveMode: Boolean = false,
    val mergeDuplicates: Boolean = true,
    val duplicateMergeWindowMs: Int = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_DUPLICATE_MERGE_WINDOW_MS,
    val duplicateMergeCountThreshold: Int = com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_DUPLICATE_MERGE_COUNT_THRESHOLD,
    val duplicateSuppressThreshold: Int = 0,
    val allowScroll: Boolean = true,
    val allowTop: Boolean = true,
    val allowBottom: Boolean = true,
    val allowColorful: Boolean = true,
    val allowSpecial: Boolean = true,
    val weightFilterLevel: Int = 0,
    val hideInteractiveCommands: Boolean = false,
    val blockAttentionCommands: Boolean = false,
    val smartOcclusion: Boolean = false,
    val portraitDisplayAreaMode: PortraitDanmakuDisplayAreaMode =
        PortraitDanmakuDisplayAreaMode.SCREEN_TOP,
    val fullscreenPanelWidthMode: DanmakuPanelWidthMode = DanmakuPanelWidthMode.THIRD,
    val blockRulesRaw: String = "",
    val blockRules: List<String> = emptyList()
)

data class AppNavigationSettings(
    val bottomBarVisibilityMode: SettingsManager.BottomBarVisibilityMode = SettingsManager.BottomBarVisibilityMode.ALWAYS_VISIBLE,
    val orderedVisibleTabIds: List<String> = listOf("HOME", "DYNAMIC", "HISTORY", "LISTEN_VIDEO", "PROFILE"),
    val bottomBarItemColors: Map<String, Int> = emptyMap(),
    val bottomBarItemLabels: Map<String, String> = emptyMap(),
    val tabletUseSidebar: Boolean = false,
    val sidebarExpanded: Boolean = true,
    val sidebarAccountSwitcherEnabled: Boolean = true,
    val predictiveBackEnabled: Boolean = true,
    val predictiveBackAnimationStyle: String = "miuix",
    val predictiveBackExitDirection: String = "always_right",
    val miuixTransitionBlurEnabled: Boolean = true,
    val miuixPredictiveBackMaxProgressPercent: Int = 100,
    val settingsContainerMorphEnabled: Boolean = true,
    val liquidIndicatorWobbleEnabled: Boolean = true,
    // 编辑器保留原始配置，不能用运行时过滤后的可见项或生效策略反写用户选择。
    val bottomBarOrder: List<String> = listOf("HOME", "DYNAMIC", "HISTORY", "LISTEN_VIDEO", "PROFILE"),
    val bottomBarVisibleTabs: Set<String> = setOf("HOME", "DYNAMIC", "HISTORY", "LISTEN_VIDEO", "PROFILE"),
    val savedBottomBarVisibilityMode: SettingsManager.BottomBarVisibilityMode = bottomBarVisibilityMode,
    val phoneDockPlacement: com.android.purebilibili.core.store.navigation.PhoneDockPlacement =
        com.android.purebilibili.core.store.navigation.PhoneDockPlacement.Horizontal,
    val sidebarPlacement: com.android.purebilibili.core.store.navigation.SidebarPlacement =
        com.android.purebilibili.core.store.navigation.SidebarPlacement.Left,
    val startupBottomTabId: String = "",
)

internal data class BottomTabMigrationResult(
    val order: List<String>,
    val visible: Set<String>,
    val markComplete: Boolean
)

internal fun resolveListenVideoBottomTabMigration(
    order: List<String>,
    visible: Set<String>,
    migrationComplete: Boolean
): BottomTabMigrationResult {
    if (migrationComplete) {
        return BottomTabMigrationResult(order, visible, markComplete = false)
    }
    if ("LISTEN_VIDEO" in order || "LISTEN_VIDEO" in visible || visible.size >= 5) {
        return BottomTabMigrationResult(order, visible, markComplete = true)
    }
    val insertionIndex = order.indexOf("PROFILE").takeIf { it >= 0 } ?: order.size
    val migratedOrder = order.toMutableList().apply {
        add(insertionIndex, "LISTEN_VIDEO")
    }
    return BottomTabMigrationResult(
        order = migratedOrder,
        visible = visible + "LISTEN_VIDEO",
        markComplete = true
    )
}

data class HomeTopTabSettings(
    val orderIds: List<String> = listOf("RECOMMEND", "FOLLOW", "POPULAR", "LIVE", "GAME"),
    val visibleIds: Set<String> = setOf("RECOMMEND", "FOLLOW", "POPULAR", "LIVE", "GAME"),
    val hideTopTabs: Boolean = false
)

/**
 * 自动退出全屏策略。
 * - [OFF]：不自动退
 * - [CURRENT_PART]：当前分P/单视频结束就退（旧「开」语义中的激进行为）
 * - [ALL_PARTS]：还有下一段可连播时保持全屏，全部播完再退（默认）
 */
enum class AutoExitFullscreenMode(val value: Int, private val defaultLabel: String, private val defaultSubtitle: String) {
    OFF(0, "关闭", "播放结束不自动退出全屏"),
    CURRENT_PART(1, "当前分P结束", "每个分P/视频播完就退出全屏"),
    ALL_PARTS(2, "全部连播结束", "合集/分P/列表全部播完再退出全屏");
    val label: String
        get() = when (this) {
            OFF -> R.string.w15_off
            CURRENT_PART -> R.string.pb_enum_auto_exit_cur_label
            ALL_PARTS -> R.string.pb_enum_auto_exit_all_label
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val subtitle: String
        get() = when (this) {
            OFF -> R.string.pb_enum_auto_exit_off_sub
            CURRENT_PART -> R.string.pb_enum_auto_exit_cur_sub
            ALL_PARTS -> R.string.pb_enum_auto_exit_all_sub
            else -> null
        }?.let { localizedString(it, defaultSubtitle) } ?: defaultSubtitle

    companion object {
        fun fromValue(value: Int): AutoExitFullscreenMode =
            entries.find { it.value == value } ?: ALL_PARTS

        /** 兼容旧布尔：true→全部结束再退，false→关闭 */
        fun fromLegacyEnabled(enabled: Boolean): AutoExitFullscreenMode =
            if (enabled) ALL_PARTS else OFF
    }
}

internal fun resolveAutoExitFullscreenMode(
    modeValue: Int?,
    legacyEnabled: Boolean?,
): AutoExitFullscreenMode {
    if (modeValue != null) return AutoExitFullscreenMode.fromValue(modeValue)
    return AutoExitFullscreenMode.fromLegacyEnabled(legacyEnabled ?: true)
}

enum class LongPressSpeedSlideMode(
    val storageValue: String,
    private val defaultLabel: String,
) {
    OFF("off", "关闭"),
    PRESETS("presets", "档位换挡"),
    CONTINUOUS("continuous", "无极调速");
    val label: String
        get() = when (this) {
            OFF -> R.string.w15_off
            PRESETS -> R.string.w10v_slide_stepped
            CONTINUOUS -> R.string.pb_enum_slide_mode_continuous
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        fun fromStorageValue(
            raw: String?,
            legacyEnabled: Boolean = true,
        ): LongPressSpeedSlideMode {
            entries.firstOrNull { it.storageValue == raw }?.let { return it }
            return if (legacyEnabled) PRESETS else OFF
        }
    }
}

enum class LongPressSpeedHintStyle(
    val storageValue: String,
    private val defaultLabel: String,
) {
    PILL("pill", "经典胶囊"),
    RING("ring", "圆环进度");

    val label: String
        get() = when (this) {
            PILL -> localizedString(R.string.pb_enum_speed_hint_style_pill, defaultLabel)
            RING -> localizedString(R.string.pb_enum_speed_hint_style_ring, defaultLabel)
        }

    companion object {
        fun fromStorageValue(raw: String?): LongPressSpeedHintStyle {
            return entries.firstOrNull { it.storageValue == raw } ?: RING
        }
    }
}

enum class PortraitSingleTapAction(
    val storageValue: String,
    private val defaultLabel: String,
) {
    TOGGLE_CONTROLS("toggle_controls", "显隐控制栏"),
    TOGGLE_PLAY_PAUSE("toggle_play_pause", "播放或暂停");

    val label: String
        get() = when (this) {
            TOGGLE_CONTROLS -> localizedString(R.string.pb_enum_portrait_tap_controls, defaultLabel)
            TOGGLE_PLAY_PAUSE -> localizedString(R.string.pb_enum_portrait_tap_play_pause, defaultLabel)
        }

    companion object {
        fun fromStorageValue(raw: String?): PortraitSingleTapAction {
            return entries.firstOrNull { it.storageValue == raw } ?: TOGGLE_CONTROLS
        }
    }
}

data class PlayerInteractionSettings(
    val gestureSensitivity: Float = 1.0f,
    val doubleTapLikeEnabled: Boolean = true,
    val doubleTapSeekEnabled: Boolean = false,
    val portraitSwipeToFullscreenEnabled: Boolean = true,
    val centerSwipeToFullscreenEnabled: Boolean = true,
    val slideVolumeBrightnessEnabled: Boolean = true,
    val setSystemBrightnessEnabled: Boolean = false,
    /** 单次滑动调音量上限百分比（10..100，100 表示不限制）。 */
    val volumeGestureMaxPercent: Int = 100,
    /** 是否在深色模式下使用独立的单次滑动音量上限。 */
    val volumeGestureDarkCapEnabled: Boolean = false,
    /** 深色模式下的单次滑动音量上限百分比（10..100，100 表示不限制）。 */
    val volumeGestureDarkMaxPercent: Int = 50,
    val pipNoDanmakuEnabled: Boolean = false,
    val seekForwardSeconds: Int = 10,
    val seekBackwardSeconds: Int = 10,
    val fullscreenSwipeSeekEnabled: Boolean = true,
    val swipeSeekSeconds: Int = 30,
    val fullscreenGestureReverse: Boolean = false,
    val hideVideoPageStatusBar: Boolean = false,
    /** 动态环境光开启后，是否在竖屏全屏上下留白显示光晕；保留原存储键与默认值。 */
    val portraitLetterboxAmbientHaze: Boolean = true,
    val tabletCommentPanelWidthPreset: TabletCommentPanelWidthPreset =
        TabletCommentPanelWidthPreset.STANDARD,
    val autoEnterFullscreenEnabled: Boolean = false,
    val autoExitFullscreenEnabled: Boolean = true,
    /**
     * 自动退出全屏粒度。旧布尔 [autoExitFullscreenEnabled]=true 映射为 [ALL_PARTS]，
     * 避免连播下一P 时被 STATE_ENDED 踢回竖屏。
     */
    val autoExitFullscreenMode: AutoExitFullscreenMode = AutoExitFullscreenMode.ALL_PARTS,
    val fixedFullscreenAspectRatio: FullscreenAspectRatio = FullscreenAspectRatio.FIT,
    val subtitleAutoPreference: SubtitleAutoPreference = SubtitleAutoPreference.OFF,
    val longPressSpeed: Float = 2.0f,
    val longPressSpeedLockEnabled: Boolean = false,
    val longPressSpeedLockFeedbackEnabled: Boolean = true,
    val longPressSpeedLockHintShown: Boolean = false,
    /**
     * 长按倍速浮层是否显示关闭（×）按钮。默认 false（始终隐藏），
     * 不在设置页暴露，避免第二指点 × 打断长按加速。
     */
    val longPressSpeedHintCloseEnabled: Boolean = false,
    val longPressSpeedHintHidden: Boolean = false,
    val longPressSpeedHintStyle: LongPressSpeedHintStyle = LongPressSpeedHintStyle.RING,
    val longPressSpeedHintScale: Float = 1.0f,
    val longPressSpeedHintAlpha: Float = 0.5f,
    val subtitleVerticalOffsetFraction: Float = 0.0f,
    /** Vertical offset for portrait immersive / story subtitles (independent of landscape). */
    val subtitlePortraitVerticalOffsetFraction: Float = 0.0f,
    /** Prevent player gestures from accidentally moving subtitle overlays. */
    val subtitlePositionLocked: Boolean = true,
    val twoFingerVerticalSpeedEnabled: Boolean = false,
    val twoFingerHorizontalSpeedEnabled: Boolean = false,
    val hiResLongPressCompatHintShown: Boolean = false,
    val videoPageStoryEnabled: Boolean = true,
    val directPortraitStoryEntry: Boolean = false,
    val launchToPortraitFeedOnStartup: Boolean = false,
    val longPressSpeedSlideAdjustEnabled: Boolean = true,
    val longPressSpeedSlideMode: LongPressSpeedSlideMode = LongPressSpeedSlideMode.PRESETS,
    val doubleTapJumpAheadEnabled: Boolean = true,
    val progressFineScrubbingEnabled: Boolean = true,
    val progressSnapAndOriginCancelEnabled: Boolean = true,
    val progressRelativeDragEnabled: Boolean = false,
    val fullscreenSwipeUpMoreEnabled: Boolean = true,
    val endScreenNextCountdownEnabled: Boolean = true,
    val endScreenNextPromptMode: EndScreenNextPromptMode = EndScreenNextPromptMode.BOTTOM_RIGHT_COUNTDOWN,
    val pinchZoomSnapAndBadgeEnabled: Boolean = true,
    val twoFingerChapterSkipEnabled: Boolean = true,
    val portraitSwipeDownMinimizeEnabled: Boolean = true,
    val collectionSwipeSwitchEnabled: Boolean = false,
    val portraitSingleTapAction: PortraitSingleTapAction = PortraitSingleTapAction.TOGGLE_CONTROLS,
)

enum class PlaybackMediaCacheLimitPreset(
    val limitMb: Int,
    val label: String,
) {
    MB_128(128, "128 MB"),
    MB_256(256, "256 MB"),
    MB_512(512, "512 MB"),
    GB_1(1024, "1 GB");

    val maxBytes: Long
        get() = limitMb.toLong() * 1024L * 1024L

    companion object {
        const val DEFAULT_LIMIT_MB = 256

        fun fromLimitMb(limitMb: Int): PlaybackMediaCacheLimitPreset =
            entries.find { it.limitMb == limitMb } ?: MB_256
    }
}

enum class PlaybackBandwidthLimitPreset(
    val value: Int,
    val label: String,
    val bytesPerSec: Long,
) {
    OFF(0, "不限速", 0L),
    AUTO_BITRATE(-1, "自适应（约 1.35× 码率）", -1L),
    KB_200(200, "200 KB/s", 200L * 1024L),
    KB_500(500, "500 KB/s", 500L * 1024L),
    MB_1(1024, "1 MB/s", 1024L * 1024L),
    MB_2(2048, "2 MB/s", 2048L * 1024L);

    companion object {
        fun fromValue(value: Int): PlaybackBandwidthLimitPreset =
            entries.find { it.value == value } ?: OFF
    }
}

enum class PlaybackBandwidthLimitScope(
    val value: Int,
    val label: String,
) {
    FOLLOW_DATA_SAVER(0, "跟随省流量模式"),
    MOBILE_ONLY(1, "仅移动数据"),
    ALWAYS(2, "始终开启");

    companion object {
        fun fromValue(value: Int): PlaybackBandwidthLimitScope =
            entries.find { it.value == value } ?: FOLLOW_DATA_SAVER
    }
}
