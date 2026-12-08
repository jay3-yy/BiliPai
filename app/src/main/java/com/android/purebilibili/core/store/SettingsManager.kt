// 文件路径: core/store/SettingsManager.kt
package com.android.purebilibili.core.store

import com.android.purebilibili.core.store.home.HomeWallpaperSelection
import com.android.purebilibili.core.ui.wallpaper.WallpaperTransform
import com.android.purebilibili.core.ui.wallpaper.sanitizeWallpaperTransform
import android.content.Context
import com.android.purebilibili.BuildConfig
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.android.purebilibili.core.ui.AppIconStyle
import com.android.purebilibili.core.ui.AppListItemStyle
import com.android.purebilibili.core.ui.components.AppSingleChoicePresentation
import com.android.purebilibili.core.ui.resolveAppIconStylePreference
import com.android.purebilibili.core.ui.resolveAppListItemStylePreference
import com.android.purebilibili.core.ui.blur.BlurIntensity
import com.android.purebilibili.core.store.home.HomeSettingsStore
import com.android.purebilibili.core.store.home.dynamicUpListVisiblePreferencesKey
import com.android.purebilibili.core.store.home.dynamicCommentPreviewVisiblePreferencesKey
import com.android.purebilibili.core.store.home.glassPopupPalettePreferencesKey
import com.android.purebilibili.core.store.home.liquidGlassReadabilityModePreferencesKey
import com.android.purebilibili.core.store.navigation.NavigationSettingsStore
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import com.android.purebilibili.core.store.navigation.bottomBarItemLabelsPreferencesKey
import com.android.purebilibili.core.store.navigation.miuixPredictiveBackMaxProgressPercentPreferencesKey
import com.android.purebilibili.core.store.navigation.parseBottomBarItemLabels
import com.android.purebilibili.core.store.navigation.phoneDockPlacementPreferencesKey
import com.android.purebilibili.core.store.player.PlayerSettingsStore
import com.android.purebilibili.core.store.player.defaultAudioQualityPreferenceKey
import com.android.purebilibili.core.store.player.longPressSpeedPreferenceKey
import com.android.purebilibili.core.store.player.playbackSpeedOptionsPreferenceKey
import com.android.purebilibili.core.theme.AppFontWeightPreset
import com.android.purebilibili.core.theme.AppFontSizePreset
import com.android.purebilibili.core.ui.components.AppTagChipSize
import com.android.purebilibili.core.theme.AppUiScalePreset
import com.android.purebilibili.core.theme.AndroidNativeVariant
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.UiPreset
import com.android.purebilibili.core.theme.normalizeThemeColorIndex
import com.android.purebilibili.core.theme.resolveColorContrastPreference
import com.android.purebilibili.core.theme.resolveColorSpecPreference
import com.android.purebilibili.core.theme.resolvePaletteStylePreference
import com.android.purebilibili.data.model.response.LiveFavoriteTagEntry
import com.android.purebilibili.feature.settings.share.SettingsShareApplyResult
import com.android.purebilibili.feature.settings.share.SettingsShareEntryDefinition
import com.android.purebilibili.feature.settings.share.SettingsShareSection
import com.android.purebilibili.feature.settings.AppLanguage
import com.android.purebilibili.feature.settings.AppThemeMode
import com.android.purebilibili.feature.settings.AppUpdateMirror
import com.android.purebilibili.feature.settings.AppUpdateMirrorPreference
import com.android.purebilibili.feature.settings.DarkThemeSchedule
import com.android.purebilibili.feature.settings.normalizeAppUpdateMirrorPrefix
import com.android.purebilibili.feature.settings.normalizeDarkThemeSchedule
import com.android.purebilibili.feature.settings.DarkThemeStyle
import com.android.purebilibili.feature.settings.Md3ColorSource
import com.android.purebilibili.feature.settings.normalizeMd3CustomColorHex
import com.android.purebilibili.feature.settings.resolveAppLanguagePreference
import com.android.purebilibili.feature.settings.resolveDarkThemeStylePreference
import com.android.purebilibili.feature.settings.resolveMd3ColorSourcePreference
import com.android.purebilibili.feature.settings.resolveThemeModePreference
import com.android.purebilibili.feature.screenshot.AppScreenshotCaptureMode
import com.android.purebilibili.feature.screenshot.AppScreenshotGestureMode
import com.android.purebilibili.feature.video.ui.components.CollectionSortMode
import com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_OPACITY
import com.android.purebilibili.feature.video.danmaku.normalizeDanmakuOpacity
import com.android.purebilibili.feature.video.danmaku.parseDanmakuBlockRules
import com.android.purebilibili.feature.video.subtitle.SubtitleAutoPreference
import com.android.purebilibili.feature.video.subtitle.normalizeSubtitleVerticalOffsetFraction
import com.android.purebilibili.feature.video.ui.gesture.TwoFingerSpeedToggleState
import com.android.purebilibili.feature.video.ui.gesture.applyHorizontalTwoFingerSpeedToggle
import com.android.purebilibili.feature.video.ui.gesture.applyVerticalTwoFingerSpeedToggle
import com.android.purebilibili.core.util.ENHANCED_DIAGNOSTIC_LOG_PREF_KEY
import com.android.purebilibili.core.util.ENHANCED_DIAGNOSTIC_LOG_PREFS_NAME
import com.android.purebilibili.core.util.isLargeScreenOrFoldableConfiguration
import com.android.purebilibili.core.theme.SeedPaletteStyle
import com.materialkolor.Contrast
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.math.abs
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

// 声明 DataStore 扩展属性
internal val Context.settingsDataStore by preferencesDataStore(name = "settings_prefs")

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
): LiquidGlassAdvancedSettings {
    val preset = presetValue
        ?.let(LiquidGlassAdvancedPreset::fromValue)
        ?: LiquidGlassAdvancedPreset.BALANCED
    val defaults = resolveLiquidGlassAdvancedPreset(preset)
    if (preset != LiquidGlassAdvancedPreset.CUSTOM) return defaults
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

enum class PortraitPlayerCollapseMode(val value: Int, private val defaultLabel: String, private val defaultDescription: String) {
    OFF(0, "关闭", "浏览简介或评论时保持播放器大小"),
    INTRO_ONLY(1, "竖屏", "竖屏视频评论区或简介上滑时缩小播放器"),
    COMMENT_ONLY(2, "横屏", "仅横屏视频详情页滚动时缩小播放器"),
    BOTH(3, "全部", "横屏和竖屏视频均可随浏览缩小"),
    PAUSED_ONLY(4, "暂停时", "视频暂停后，上滑评论隐藏视频，上滑简介缩小播放器");
    val label: String
        get() = when (this) {
            OFF -> R.string.w15_off
            INTRO_ONLY -> R.string.w10v_portrait
            COMMENT_ONLY -> R.string.w10v_landscape
            BOTH -> R.string.w12_all
            PAUSED_ONLY -> R.string.pb_opt_collapse_paused
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            OFF -> R.string.pb_collapse_preview_off
            INTRO_ONLY -> R.string.pb_enum_collapse_desc_intro
            COMMENT_ONLY -> R.string.pb_enum_collapse_desc_comment
            BOTH -> R.string.pb_enum_collapse_desc_both
            PAUSED_ONLY -> R.string.pb_enum_collapse_desc_paused
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    val enablesPortraitVideo: Boolean
        get() = this == INTRO_ONLY || this == BOTH || this == PAUSED_ONLY

    val enablesLandscapeVideo: Boolean
        get() = this == COMMENT_ONLY || this == BOTH || this == PAUSED_ONLY

    fun enablesVideoOrientation(isVerticalVideo: Boolean): Boolean {
        return if (isVerticalVideo) enablesPortraitVideo else enablesLandscapeVideo
    }

    val enablesIntro: Boolean
        get() = this != OFF

    val enablesComment: Boolean
        get() = this != OFF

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
    HIDDEN(0, "彻底隐藏", "隐藏章节分段条和当前章节标题，仍可打开章节列表"),
    WITH_CONTROLS(1, "随控制栏显示", "仅在控制栏展开时显示章节，收起后不遮挡画面字幕"),
    PERSISTENT(2, "底部常驻", "横屏全屏收起控制栏后仍显示章节条，可能遮挡视频自带字幕");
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

enum class BottomProgressBehavior(
    val value: Int,
    private val defaultLabel: String,
    private val defaultDescription: String
) {
    ALWAYS_SHOW(0, "始终展示", "控件隐藏时始终显示底部细进度条"),
    ALWAYS_HIDE(1, "始终隐藏", "不显示底部细进度条"),
    ONLY_SHOW_FULLSCREEN(2, "仅全屏时展示", "仅横屏全屏且控件隐藏时显示"),
    ONLY_HIDE_FULLSCREEN(3, "仅全屏时隐藏", "非全屏且控件隐藏时显示");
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
 * 视频卡封面框三档：
 * - [CURRENT] 16:9：完整容纳封面
 * - [OFFICIAL] 4:3：较高的框，等比铺满
 * - [BILIPAI] 16:10：介于两者之间，居中铺满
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
        fun fromValue(value: Int): HomeFeedCardStyle =
            entries.find { it.value == value } ?: CURRENT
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

// 设置流加载前使用相同的轻量视觉默认值，避免首帧短暂启用模糊或卡片展开。
enum class CardTransitionMethod(val storageValue: String) {
    AUTO("auto"),
    OFFICIAL("official"),
    OPLUS_LEGACY("oplus_legacy"),
    VIVO_ONESHOT("vivo_oneshot"),
    XIAOMI_ROUNDED("xiaomi_rounded"),
    ANDROID_SHARED("android_shared"),
    STANDARD("standard");

    companion object {
        fun fromStorageValue(value: String?): CardTransitionMethod =
            entries.firstOrNull { it.storageValue == value } ?: AUTO
    }
}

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
        CommonListHeaderCollapseMode.SHOW_AT_TOP_ONLY,
    val isHeaderCollapseEnabled: Boolean = true,
    val showPgcTimeline: Boolean = true,
    val gridColumnCount: Int = 0, // 宽屏横屏列数 (0=自动, 1-7=固定)
    val gridColumnCountCompact: Int = 0, // [New] 窄屏（折叠屏外屏/手机竖屏）独立列数记忆 (0=自动)
    val gridColumnCountWidePortrait: Int = gridColumnCount,
    val gridColumnCustomizationEnabled: Boolean = true,
    val gridColumnsSharedAcrossPages: Boolean = true,
    val pinchToChangeGridColumnsEnabled: Boolean = true, // [新增] 双指缩放切换网格列数
    val homeFeedCardWidthPreset: HomeFeedCardWidthPreset = HomeFeedCardWidthPreset.AUTO,
    val homeFeedCardStyle: HomeFeedCardStyle = HomeFeedCardStyle.CURRENT,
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
    val cardTransitionEnabled: Boolean = false,   // 卡片展开过渡按需开启
    val cardTransitionMethod: CardTransitionMethod = CardTransitionMethod.AUTO,
    val cardRemovalDissolveMode: CardRemovalDissolveMode = CardRemovalDissolveMode.STANDARD,
    // [Retired] 旧的首页 feed「智能流畅优先」，固定关闭。
    // 运行时视觉守卫是另一套机制，见 [runtimeVisualGuardEnabled]。
    val smartVisualGuardEnabled: Boolean = false,
    // 运行时视觉守卫：连续掉帧时自动降级毛玻璃/液态玻璃/景深。
    // 影响面覆盖全 App 视觉，必须保留 kill switch——某机型 JankStats 读数异常时可关闭。
    val runtimeVisualGuardEnabled: Boolean = true,
    val compactVideoStatsOnCover: Boolean = false, // 播放/弹幕位于信息区，不叠加在封面上
    val lowQualityHomeCoverInDataSaver: Boolean = false, // 省流量时首页封面使用低清晰度
    // 卡片标签 / 信息区玻璃效果已下线，保留字段仅为兼容旧数据结构。
    val showHomeCoverGlassBadges: Boolean = false,
    val showHomeInfoGlassBadges: Boolean = false,
    val homeCardBadgeEffectMode: HomeCardBadgeEffectMode = HomeCardBadgeEffectMode.OFF,
    val homeCardInfoGlassMode: HomeCardInfoGlassMode = HomeCardInfoGlassMode.OFF,
    val homeWallpaperEffectMode: HomeWallpaperEffectMode = HomeWallpaperEffectMode.OFF,
    val homeWallpaperEffectScope: HomeWallpaperEffectScope = HomeWallpaperEffectScope.DEFAULT,
    val showHomeUpBadges: Boolean = false, // 首页和相关推荐 UP 主标识显示(默认关闭,设置后全局生效)
    val showHomeUpAvatars: Boolean = false, // 首页视频卡片 UP 主头像显示(默认关闭,设置后全局生效)
    val showHomePublishTime: Boolean = true, // 首页视频卡片发布时间（默认显示，可关闭）
    val showFullVideoCardContent: Boolean = false, // 视频卡片标题完整展示(默认关闭,设置后全局生效)
    val videoCardLongPressActionEnabled: Boolean = false, // 长按视频卡片快捷操作与预览（默认关闭）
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
    GLOBAL(1, "全局页面");
    val label: String
        get() = when (this) {
            HOME_ONLY -> R.string.appearance_wallpaper_scope_home
            GLOBAL -> R.string.appearance_wallpaper_scope_global
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
        val DEFAULT = GLOBAL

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
            entries.find { it.value == value } ?: SHOW_AT_TOP_ONLY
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
    val liquidIndicatorDynamicLengthEnabled: Boolean = true,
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

data class PlayerInteractionSettings(
    val gestureSensitivity: Float = 1.0f,
    val doubleTapLikeEnabled: Boolean = true,
    val doubleTapSeekEnabled: Boolean = false,
    val portraitSwipeToFullscreenEnabled: Boolean = true,
    val centerSwipeToFullscreenEnabled: Boolean = true,
    val slideVolumeBrightnessEnabled: Boolean = true,
    val setSystemBrightnessEnabled: Boolean = false,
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
    val portraitSwipeDownMinimizeEnabled: Boolean = true
)

private sealed interface ShareablePreferenceDefinition {
    val entryDefinition: SettingsShareEntryDefinition

    fun read(preferences: Preferences): JsonElement?

    fun write(preferences: MutablePreferences, value: JsonElement): Boolean
}

private class BooleanShareablePreferenceDefinition(
    private val key: Preferences.Key<Boolean>,
    section: SettingsShareSection
) : ShareablePreferenceDefinition {
    override val entryDefinition = SettingsShareEntryDefinition(
        storageKey = key.name,
        section = section
    )

    override fun read(preferences: Preferences): JsonElement? {
        return preferences[key]?.let(::JsonPrimitive)
    }

    override fun write(preferences: MutablePreferences, value: JsonElement): Boolean {
        val parsed = value.jsonPrimitive.booleanOrNull ?: return false
        preferences[key] = parsed
        return true
    }
}

private class IntShareablePreferenceDefinition(
    private val key: Preferences.Key<Int>,
    section: SettingsShareSection
) : ShareablePreferenceDefinition {
    override val entryDefinition = SettingsShareEntryDefinition(
        storageKey = key.name,
        section = section
    )

    override fun read(preferences: Preferences): JsonElement? {
        return preferences[key]?.let(::JsonPrimitive)
    }

    override fun write(preferences: MutablePreferences, value: JsonElement): Boolean {
        val parsed = value.jsonPrimitive.intOrNull ?: return false
        preferences[key] = parsed
        return true
    }
}

private class FloatShareablePreferenceDefinition(
    private val key: Preferences.Key<Float>,
    section: SettingsShareSection
) : ShareablePreferenceDefinition {
    override val entryDefinition = SettingsShareEntryDefinition(
        storageKey = key.name,
        section = section
    )

    override fun read(preferences: Preferences): JsonElement? {
        return preferences[key]?.let(::JsonPrimitive)
    }

    override fun write(preferences: MutablePreferences, value: JsonElement): Boolean {
        val parsed = value.jsonPrimitive.content.toFloatOrNull() ?: return false
        preferences[key] = parsed
        return true
    }
}

private class StringShareablePreferenceDefinition(
    private val key: Preferences.Key<String>,
    section: SettingsShareSection
) : ShareablePreferenceDefinition {
    override val entryDefinition = SettingsShareEntryDefinition(
        storageKey = key.name,
        section = section
    )

    override fun read(preferences: Preferences): JsonElement? {
        return preferences[key]?.let(::JsonPrimitive)
    }

    override fun write(preferences: MutablePreferences, value: JsonElement): Boolean {
        preferences[key] = value.jsonPrimitive.content
        return true
    }
}

internal fun mapHomeSettingsFromPreferences(preferences: Preferences): HomeSettings {
    return SettingsManager.mapHomeSettingsFromPreferences(preferences)
}

internal fun mapAppThemeSettingsFromPreferences(preferences: Preferences): AppThemeSettings {
    return SettingsManager.mapAppThemeSettingsFromPreferences(preferences)
}

internal fun mapDanmakuSettingsFromPreferences(
    preferences: Preferences,
    scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
): DanmakuSettings {
    return SettingsManager.mapDanmakuSettingsFromPreferences(preferences, scope)
}

internal fun mapAppNavigationSettingsFromPreferences(
    preferences: Preferences,
    defaultTabletUseSidebar: Boolean = false
): AppNavigationSettings {
    return SettingsManager.mapAppNavigationSettingsFromPreferences(
        preferences = preferences,
        defaultTabletUseSidebar = defaultTabletUseSidebar
    )
}

/**
 * 平板导航首启默认值：按设备类型预设（平板默认侧栏，手机默认底栏）。
 * 与 [SettingsManager.getHorizontalAdaptationEnabled] 的 isTablet 预设机制一致。
 */
internal fun defaultTabletUseSidebar(isTabletDevice: Boolean): Boolean = isTabletDevice

internal fun mapHomeTopTabSettingsFromPreferences(preferences: Preferences): HomeTopTabSettings {
    return SettingsManager.mapHomeTopTabSettingsFromPreferences(preferences)
}

internal fun mapPlayerInteractionSettingsFromPreferences(
    preferences: Preferences
): PlayerInteractionSettings {
    return SettingsManager.mapPlayerInteractionSettingsFromPreferences(preferences)
}

internal fun decodeCollectionSubscriptionIds(rawValue: String?): Set<String> {
    return rawValue
        ?.split(",")
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        ?.toSet()
        ?: emptySet()
}

internal fun encodeCollectionSubscriptionIds(collectionIds: Set<String>): String {
    return collectionIds
        .filter { it.isNotBlank() }
        .sorted()
        .joinToString(",")
}

internal fun toggleCollectionSubscription(
    subscribedCollectionIds: Set<String>,
    collectionId: Long
): Set<String> {
    val normalizedId = collectionId.takeIf { it > 0L }?.toString() ?: return subscribedCollectionIds
    return if (normalizedId in subscribedCollectionIds) {
        subscribedCollectionIds - normalizedId
    } else {
        subscribedCollectionIds + normalizedId
    }
}

internal fun setCollectionSubscription(
    subscribedCollectionIds: Set<String>,
    collectionId: Long,
    subscribed: Boolean
): Set<String> {
    val normalizedId = collectionId.takeIf { it > 0L }?.toString() ?: return subscribedCollectionIds
    return if (subscribed) {
        subscribedCollectionIds + normalizedId
    } else {
        subscribedCollectionIds - normalizedId
    }
}

internal fun buildAccountScopedCollectionSubscriptionKey(
    accountMid: Long?,
    collectionId: Long,
): String? {
    val validMid = accountMid?.takeIf { it > 0L } ?: return null
    val validCollectionId = collectionId.takeIf { it > 0L } ?: return null
    return "${validMid}_$validCollectionId"
}

internal fun resolveAccountCollectionSubscriptionState(
    subscribedIds: Set<String>,
    knownIds: Set<String>,
    accountMid: Long?,
    collectionId: Long,
): Boolean? {
    val key = buildAccountScopedCollectionSubscriptionKey(accountMid, collectionId) ?: return null
    return when {
        key in subscribedIds -> true
        key in knownIds -> false
        else -> null
    }
}

internal fun toggleAccountCollectionSubscription(
    subscribedCollectionIds: Set<String>,
    accountMid: Long?,
    collectionId: Long,
): Set<String> {
    val key = buildAccountScopedCollectionSubscriptionKey(accountMid, collectionId)
        ?: return subscribedCollectionIds
    return if (key in subscribedCollectionIds) {
        subscribedCollectionIds - key
    } else {
        subscribedCollectionIds + key
    }
}

internal fun setAccountCollectionSubscription(
    subscribedCollectionIds: Set<String>,
    accountMid: Long?,
    collectionId: Long,
    subscribed: Boolean,
): Set<String> {
    val key = buildAccountScopedCollectionSubscriptionKey(accountMid, collectionId)
        ?: return subscribedCollectionIds
    return if (subscribed) {
        subscribedCollectionIds + key
    } else {
        subscribedCollectionIds - key
    }
}

internal fun decodeCollectionSortPreferences(rawValue: String?): Map<Long, CollectionSortMode> {
    if (rawValue.isNullOrBlank()) return emptyMap()
    return runCatching {
        Json.parseToJsonElement(rawValue).jsonObject.entries.mapNotNull { (key, value) ->
            val collectionId = key.toLongOrNull() ?: return@mapNotNull null
            val sortMode = runCatching {
                CollectionSortMode.valueOf(value.jsonPrimitive.content)
            }.getOrNull() ?: return@mapNotNull null
            collectionId to sortMode
        }.toMap()
    }.getOrDefault(emptyMap())
}

internal fun encodeCollectionSortPreferences(
    preferences: Map<Long, CollectionSortMode>
): String {
    if (preferences.isEmpty()) return "{}"
    return preferences.entries
        .sortedBy { it.key }
        .joinToString(
            separator = ",",
            prefix = "{",
            postfix = "}"
        ) { entry ->
            "\"${entry.key}\":\"${entry.value.name}\""
        }
}

object SettingsManager {
    const val DEFAULT_AUTO_CACHE_CLEAR_THRESHOLD_GB = 5
    enum class AutoCacheClearInterval(val days: Int, private val defaultLabel: String) {
        NEVER(0, "从不"),
        WEEKLY(7, "每周"),
        MONTHLY(30, "每月");
    val label: String
        get() = when (this) {
            NEVER -> R.string.w17_never
            WEEKLY -> R.string.w17_weekly
            MONTHLY -> R.string.w17_monthly
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
}
    // 键定义
    private val KEY_SHOW_DETAIL_RELATED_VIDEOS = booleanPreferencesKey("show_detail_related_videos")
    private val KEY_NEXT_WATCH_HINT_ENABLED = booleanPreferencesKey("next_watch_hint_enabled")
    private val KEY_END_SCREEN_NEXT_PROMPT_MODE = intPreferencesKey("end_screen_next_prompt_mode")
    private val KEY_COMPLETION_KEEPSAKE_PROMPT_ENABLED =
        booleanPreferencesKey("completion_keepsake_prompt_enabled")
    private val KEY_AUTO_PLAY = booleanPreferencesKey("auto_play")
    private val KEY_PLAYBACK_COMPLETION_BEHAVIOR = intPreferencesKey("playback_completion_behavior")
    private val KEY_HW_DECODE = booleanPreferencesKey("hw_decode")
    private val KEY_THEME_MODE = intPreferencesKey("theme_mode_v2")
    private val KEY_DARK_SCHEDULE_ENABLED = booleanPreferencesKey("dark_theme_schedule_enabled")
    private val KEY_DARK_SCHEDULE_START = intPreferencesKey("dark_theme_schedule_start_minute")
    private val KEY_DARK_SCHEDULE_END = intPreferencesKey("dark_theme_schedule_end_minute")
    private val KEY_DARK_THEME_STYLE = intPreferencesKey("dark_theme_style_v1")
    private val KEY_APP_LANGUAGE = intPreferencesKey("app_language_v1")
    private val KEY_UI_PRESET = intPreferencesKey("ui_preset")
    private val KEY_ANDROID_NATIVE_VARIANT = intPreferencesKey("android_native_variant_v1")
    private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    private val KEY_MD3_COLOR_SOURCE = stringPreferencesKey("md3_color_source")
    private val KEY_MD3_CUSTOM_COLOR_HEX = stringPreferencesKey("md3_custom_color_hex")
    private val KEY_THEME_ROLE_OVERRIDES_ENABLED =
        booleanPreferencesKey("theme_role_overrides_enabled")
    private val KEY_THEME_LIGHT_BACKGROUND = stringPreferencesKey("theme_light_background")
    private val KEY_THEME_LIGHT_PRIMARY_TEXT = stringPreferencesKey("theme_light_primary_text")
    private val KEY_THEME_LIGHT_SECONDARY_TEXT = stringPreferencesKey("theme_light_secondary_text")
    private val KEY_THEME_LIGHT_CONTROL_ACCENT = stringPreferencesKey("theme_light_control_accent")
    private val KEY_THEME_DARK_BACKGROUND = stringPreferencesKey("theme_dark_background")
    private val KEY_THEME_DARK_PRIMARY_TEXT = stringPreferencesKey("theme_dark_primary_text")
    private val KEY_THEME_DARK_SECONDARY_TEXT = stringPreferencesKey("theme_dark_secondary_text")
    private val KEY_THEME_DARK_CONTROL_ACCENT = stringPreferencesKey("theme_dark_control_accent")
    private val KEY_SEED_PALETTE_STYLE = stringPreferencesKey("seed_palette_style")
    private val KEY_THEME_COLOR_STYLE = stringPreferencesKey("theme_color_style")
    private val KEY_THEME_COLOR_SPEC = stringPreferencesKey("theme_color_spec")
    private val KEY_THEME_COLOR_CONTRAST = stringPreferencesKey("theme_color_contrast")
    private val KEY_SINGLE_CHOICE_PRESENTATION =
        stringPreferencesKey("single_choice_presentation")
    private val KEY_THEME_SWITCH_TRANSITION_STYLE =
        stringPreferencesKey("theme_switch_transition_style_v1")
    private val KEY_BG_PLAY = booleanPreferencesKey("bg_play")
    //  [新增] 触感反馈 (默认开启)
    private val KEY_LIQUID_GLASS_SCENES_DISABLED = intPreferencesKey("liquid_glass_scenes_disabled")
    private val KEY_HAPTIC_SCENES_DISABLED = intPreferencesKey("haptic_scenes_disabled")
    private val KEY_HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
    private val KEY_HAPTIC_TEXTURE = stringPreferencesKey("haptic_texture")
    private val KEY_GLOBAL_TEXT_TAP_COPY_ENABLED =
        booleanPreferencesKey("global_text_tap_copy_enabled")
    // 「上次看到第 N P」提示开关（默认开启）
    private val KEY_SHOW_CONTINUE_PART_NOTICE = booleanPreferencesKey("show_continue_part_notice")
    //  [新增] 手势灵敏度和主题色
    private val KEY_GESTURE_SENSITIVITY = floatPreferencesKey("gesture_sensitivity")
    private val KEY_SLIDE_VOLUME_BRIGHTNESS_ENABLED = booleanPreferencesKey("slide_volume_brightness_enabled")
    private val KEY_SET_SYSTEM_BRIGHTNESS = booleanPreferencesKey("set_system_brightness")
    private val KEY_PIP_NO_DANMAKU = booleanPreferencesKey("pip_no_danmaku")
    // 已下线的「同步弹幕设置到账号」历史键，仅用于启动时清理旧持久化数据
    private val KEY_LEGACY_DANMAKU_CLOUD_SYNC_ENABLED = booleanPreferencesKey("danmaku_cloud_sync_enabled")
    private val KEY_SHOW_PLAYER_CAST_BUTTON = booleanPreferencesKey("show_player_cast_button")
    private val KEY_SHOW_VIDEO_FOLLOW_BUTTON = booleanPreferencesKey("show_video_follow_button")
    private val KEY_PLAYER_PROGRESS_PLACEMENT = intPreferencesKey("player_progress_placement")
    private val KEY_COMPACT_PLAYER_CHROME = booleanPreferencesKey("compact_player_chrome")
    private val KEY_SEARCH_HOT_SECTION_ENABLED = booleanPreferencesKey("search_hot_section_enabled")
    private val KEY_SEARCH_DISCOVER_SECTION_ENABLED = booleanPreferencesKey("search_discover_section_enabled")
    private val KEY_SEARCH_SUGGESTIONS_ENABLED = booleanPreferencesKey("search_suggestions_enabled")
    //  [新增] 双击跳转秒数 (可分开设置快进和后退)
    private val KEY_DOUBLE_TAP_SEEK_ENABLED = booleanPreferencesKey("double_tap_seek_enabled")
    private val KEY_SEEK_FORWARD_SECONDS = intPreferencesKey("seek_forward_seconds")
    private val KEY_LIVE_QUALITY = intPreferencesKey("live_quality")
    private val KEY_LIVE_CDN_HOST = stringPreferencesKey("live_cdn_host")
    private val KEY_LIVE_WIFI_QUALITY = intPreferencesKey("live_wifi_quality")
    private val KEY_LIVE_MOBILE_QUALITY = intPreferencesKey("live_mobile_quality")
    private val KEY_LIVE_SUPER_CHAT_ENABLED = booleanPreferencesKey("live_super_chat_enabled")
    private val KEY_LIVE_PREFERRED_STREAM = stringPreferencesKey("live_preferred_stream")
    private val KEY_SEEK_BACKWARD_SECONDS = intPreferencesKey("seek_backward_seconds")
    private val KEY_LONG_PRESS_SPEED_HINT_CLOSE_ENABLED =
        booleanPreferencesKey("long_press_speed_hint_close_enabled")
    private val KEY_LONG_PRESS_SPEED_HINT_HIDDEN =
        booleanPreferencesKey("long_press_speed_hint_hidden")
    private val KEY_LONG_PRESS_SPEED_LOCK_ENABLED =
        booleanPreferencesKey("long_press_speed_lock_enabled")
    private val KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED =
        booleanPreferencesKey("long_press_speed_lock_feedback_enabled")
    private val KEY_LONG_PRESS_SPEED_LOCK_HINT_SHOWN =
        booleanPreferencesKey("long_press_speed_lock_hint_shown")
    private val KEY_LONG_PRESS_SPEED_HINT_SCALE =
        floatPreferencesKey("long_press_speed_hint_scale")
    private val KEY_LONG_PRESS_SPEED_HINT_ALPHA =
        floatPreferencesKey("long_press_speed_hint_alpha")
    private val KEY_TWO_FINGER_VERTICAL_SPEED_ENABLED =
        booleanPreferencesKey("two_finger_vertical_speed_enabled")
    private val KEY_TWO_FINGER_HORIZONTAL_SPEED_ENABLED =
        booleanPreferencesKey("two_finger_horizontal_speed_enabled")
    private val KEY_HI_RES_LONG_PRESS_COMPAT_HINT_SHOWN =
        booleanPreferencesKey("hi_res_long_press_compat_hint_shown")
    private val KEY_SUBTITLE_VERTICAL_OFFSET_FRACTION =
        floatPreferencesKey("subtitle_vertical_offset_fraction")
    private val KEY_SUBTITLE_PORTRAIT_VERTICAL_OFFSET_FRACTION =
        floatPreferencesKey("subtitle_portrait_vertical_offset_fraction")
    private val KEY_SUBTITLE_POSITION_LOCKED =
        booleanPreferencesKey("subtitle_position_locked")
    //  [新增] 默认播放速度/记忆上次播放速度
    private val KEY_DEFAULT_PLAYBACK_SPEED = floatPreferencesKey("default_playback_speed")
    private val KEY_REMEMBER_LAST_PLAYBACK_SPEED = booleanPreferencesKey("remember_last_playback_speed")
    private val KEY_LAST_PLAYBACK_SPEED = floatPreferencesKey("last_playback_speed")
    private val KEY_THEME_COLOR_INDEX = intPreferencesKey("theme_color_index")
    private val KEY_APP_FONT_SIZE_PRESET = intPreferencesKey("app_font_size_preset")
private val KEY_APP_FONT_WEIGHT = intPreferencesKey("app_font_weight")
    private val KEY_APP_FONT_FILE_NAME = stringPreferencesKey("app_font_file_name")
    private val KEY_APP_FONT_DISPLAY_NAME = stringPreferencesKey("app_font_display_name")
    private val KEY_APP_UI_SCALE_PRESET = intPreferencesKey("app_ui_scale_preset")
    private val KEY_APP_DPI_OVERRIDE_PERCENT = intPreferencesKey("app_dpi_override_percent")
    //  [新增] 应用图标 Key (Blue, Red, Green...)
    private val KEY_APP_ICON = androidx.datastore.preferences.core.stringPreferencesKey("app_icon_key")
    private val KEY_APP_ICON_DARK_OVERRIDE_ENABLED = booleanPreferencesKey("app_icon_dark_override_enabled")
    private val KEY_APP_ICON_DARK = stringPreferencesKey("app_icon_dark_key")
    private val KEY_APP_ICON_APPEARANCE = intPreferencesKey("app_icon_appearance")
    private val KEY_APP_ICON_STYLE = stringPreferencesKey("app_icon_style")
    private val KEY_SETTINGS_ICON_GLYPHS = stringPreferencesKey("settings_icon_glyphs")
    private val KEY_APP_LINE_ICON_COLOR = intPreferencesKey("app_line_icon_color")
    private val KEY_APP_LIST_ITEM_STYLE = stringPreferencesKey("app_list_item_style")
    //  [新增] 底部栏样式 (true=悬浮, false=贴底)
    private val KEY_BOTTOM_BAR_FLOATING = booleanPreferencesKey("bottom_bar_floating")
    private val KEY_NAVIGATION_ICON_CROSS_SCALE_ENABLED =
        booleanPreferencesKey("navigation_icon_cross_scale_enabled")
    //  [新增] 底栏显示模式 (0=图标+文字, 1=仅图标, 2=仅文字)
    private val KEY_BOTTOM_BAR_LABEL_MODE = intPreferencesKey("bottom_bar_label_mode")
    //  [新增] 顶部标签显示模式 (0=图标+文字, 1=仅图标, 2=仅文字)
    private val KEY_TOP_TAB_LABEL_MODE = intPreferencesKey("top_tab_label_mode")
    private val KEY_PARTITION_SIDE_RAIL_ON_RIGHT = booleanPreferencesKey("partition_side_rail_on_right")
    private val KEY_HIDE_TOP_TABS = booleanPreferencesKey("hide_top_tabs")
    private val KEY_HOME_TOP_RIGHT_ACTION = intPreferencesKey("home_top_right_action")
    private val KEY_HOME_AVATAR_DRAWER_ENABLED = booleanPreferencesKey("home_avatar_drawer_enabled")
    private val KEY_HOME_TOP_TAB_SWIPE_DRAWER_ENABLED = booleanPreferencesKey("home_top_tab_swipe_drawer_enabled")
    //  [新增] 顶部标签自定义 - 顺序和可见性
    private val KEY_TOP_TAB_ORDER = stringPreferencesKey("top_tab_order")
    private val KEY_TOP_TAB_VISIBLE_TABS = stringPreferencesKey("top_tab_visible_tabs")
    //  搜索结果页分类栏顺序（SearchType.value 逗号分隔）
    private val KEY_SEARCH_FILTER_TAB_ORDER = stringPreferencesKey("search_filter_tab_order")
    private val KEY_DYNAMIC_TAB_VISIBLE_TABS = stringPreferencesKey("dynamic_tab_visible_tabs")
    private val KEY_DYNAMIC_TAB_ORDER = stringPreferencesKey("dynamic_tab_order")
    private val KEY_LOUDNESS_NORMALIZATION_ENABLED = booleanPreferencesKey("loudness_normalization_enabled")
    private val KEY_SLEEP_TIMER_FADE_OUT_ENABLED = booleanPreferencesKey("sleep_timer_fade_out_enabled")
    private val KEY_SLEEP_TIMER_FADE_DURATION_SEC = intPreferencesKey("sleep_timer_fade_duration_sec")
    private val KEY_SETTINGS_RECIPE_GUIDES_ENABLED = booleanPreferencesKey("settings_recipe_guides_enabled")
    private val KEY_FOCUS_VIEWING_HIDE_STATS_ENABLED = booleanPreferencesKey("focus_viewing_hide_stats_enabled")
    private val KEY_AUDIO_SPECTRUM_ENABLED = booleanPreferencesKey("audio_spectrum_enabled")
    private val KEY_STARTUP_AUTO_PLAY_ENABLED = booleanPreferencesKey("startup_auto_play_enabled")
    private val KEY_DYNAMIC_IMAGE_PREVIEW_TEXT_VISIBLE =
        booleanPreferencesKey("dynamic_image_preview_text_visible")
    private val KEY_DYNAMIC_DETAIL_IMAGE_LAYOUT = intPreferencesKey("dynamic_detail_image_layout")
    private val KEY_DYNAMIC_TOP_BAR_COLLAPSE_ON_SCROLL =
        booleanPreferencesKey("dynamic_top_bar_collapse_on_scroll")
    private val KEY_DYNAMIC_TOP_ACTIONS_COLLAPSED =
        booleanPreferencesKey("dynamic_top_actions_collapsed")
    private val KEY_LIVE_FAVORITE_TAGS = stringPreferencesKey("live_favorite_tags")
    
    //  [新增] 开屏壁纸
    private val KEY_SPLASH_WALLPAPER_URI = stringPreferencesKey("splash_wallpaper_uri")
    private val KEY_SPLASH_WALLPAPER_HISTORY = stringPreferencesKey("splash_wallpaper_history")
    private val KEY_SPLASH_RANDOM_POOL_URIS = stringPreferencesKey("splash_random_pool_uris")
    private val KEY_SPLASH_ENABLED = booleanPreferencesKey("splash_enabled")
    private val KEY_SPLASH_RANDOM_ENABLED = booleanPreferencesKey("splash_random_enabled")
    private val KEY_SPLASH_ICON_ANIMATION_ENABLED = booleanPreferencesKey("splash_icon_animation_enabled")
    private val KEY_SPLASH_ALIGNMENT_MOBILE = floatPreferencesKey("splash_alignment_mobile")
    private val KEY_SPLASH_ALIGNMENT_TABLET = floatPreferencesKey("splash_alignment_tablet")
    private val KEY_SPLASH_SCALE_MOBILE = floatPreferencesKey("splash_scale_mobile")
    private val KEY_SPLASH_SCALE_TABLET = floatPreferencesKey("splash_scale_tablet")
    private const val SPLASH_PREFS = "splash_prefs"
    private const val SPLASH_PREFS_KEY_WALLPAPER_URI = "wallpaper_uri"
    private const val SPLASH_PREFS_KEY_WALLPAPER_HISTORY = "wallpaper_history"
    private const val SPLASH_PREFS_KEY_RANDOM_POOL_URIS = "random_pool_uris"
    private const val SPLASH_PREFS_KEY_ENABLED = "enabled"
    private const val SPLASH_PREFS_KEY_RANDOM_ENABLED = "random_enabled"
    private const val SPLASH_PREFS_KEY_ICON_ANIMATION_ENABLED = "icon_animation_enabled"
    private const val SPLASH_PREFS_KEY_ALIGNMENT_MOBILE = "alignment_mobile"
    private const val SPLASH_PREFS_KEY_ALIGNMENT_TABLET = "alignment_tablet"
    private const val SPLASH_PREFS_KEY_SCALE_MOBILE = "scale_mobile"
    private const val SPLASH_PREFS_KEY_SCALE_TABLET = "scale_tablet"

    //  [New] 解锁高画质 (Bypass client-side checks) - REVERTED
    // private val KEY_UNLOCK_HIGH_QUALITY = booleanPreferencesKey("unlock_high_quality")
    
    object BottomBarLabelMode {
        const val SELECTED = 0 // 兼容 AppNavigation 的调用
        const val ICON_AND_TEXT = 0
        const val ICON_ONLY = 1
        const val TEXT_ONLY = 2
    }

    object TopTabLabelMode {
        const val ICON_AND_TEXT = 0
        const val ICON_ONLY = 1
        const val TEXT_ONLY = 2
    }

    private const val DEFAULT_TOP_TAB_ORDER = "RECOMMEND,FOLLOW,POPULAR,LIVE,GAME"
    private const val DEFAULT_SEARCH_FILTER_TAB_ORDER =
        "video,bili_user,media_bangumi,media_ft,live_room,live_user,article,topic,photo"
    private const val LEGACY_DEFAULT_SEARCH_FILTER_TAB_ORDER =
        "video,media_bangumi,media_ft,live_room,live_user,bili_user,article,topic,photo"
    private const val DEFAULT_TOP_TAB_VISIBLE = "RECOMMEND,FOLLOW,POPULAR,LIVE,GAME"
    private const val DEFAULT_DYNAMIC_TAB_VISIBLE = "all,video,pgc,article"
    private const val DEFAULT_DYNAMIC_TAB_ORDER = "all,video,pgc,article"
    //  [新增] 模糊效果开关
    private val KEY_HEADER_BLUR_ENABLED = booleanPreferencesKey("header_blur_enabled")
    private val KEY_HOME_HEADER_BLUR_MODE = intPreferencesKey("home_header_blur_mode")
    private val KEY_HEADER_COLLAPSE_ENABLED = booleanPreferencesKey("header_collapse_enabled")
    private val KEY_HOME_HEADER_COLLAPSE_MODE = intPreferencesKey("home_header_collapse_mode")
    private val KEY_HOME_BAR_HIDE_TYPE = intPreferencesKey("home_bar_hide_type")
    private val KEY_SHOW_PGC_TIMELINE = booleanPreferencesKey("show_pgc_timeline")
    private val KEY_COMMON_LIST_HEADER_COLLAPSE_MODE =
        intPreferencesKey("common_list_header_collapse_mode")
    private val KEY_HOME_TOP_LAYOUT_ORDER = intPreferencesKey("home_top_layout_order")
    private val KEY_BOTTOM_BAR_BLUR_ENABLED = booleanPreferencesKey("bottom_bar_blur_enabled")
    private val KEY_TOP_BAR_LIQUID_GLASS_ENABLED = booleanPreferencesKey("top_bar_liquid_glass_enabled")
    private val KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED =
        booleanPreferencesKey("home_search_liquid_glass_enabled")
    private val KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED = booleanPreferencesKey("bottom_bar_liquid_glass_enabled")
    private val KEY_BOTTOM_BAR_SEARCH_ENABLED = booleanPreferencesKey("bottom_bar_search_enabled")
    // internal 供纯单测校验偏好键的默认值与读写映射，不对外暴露 UI。
    internal val KEY_BOTTOM_BAR_SEARCH_PANEL_ENABLED =
        booleanPreferencesKey("bottom_bar_search_panel_enabled")
    private val KEY_BOTTOM_BAR_SEARCH_INSIDE_DOCK = booleanPreferencesKey("bottom_bar_search_inside_dock")
    private val KEY_KEEP_HOME_TOP_SEARCH = booleanPreferencesKey("keep_home_top_search_with_bottom_search")
    private val KEY_BOTTOM_BAR_SCROLL_COMPACT_ENABLED = booleanPreferencesKey("bottom_bar_scroll_compact_enabled")
    private val KEY_LINKED_DOCK_MERGE_ON_SCROLL_ENABLED =
        booleanPreferencesKey("linked_dock_merge_on_scroll_enabled")
    private val KEY_LIST_SCOPED_SEARCH_ENABLED = booleanPreferencesKey("list_scoped_search_enabled")
    private val KEY_BOTTOM_BAR_SEARCH_AUTO_EXPAND_MODE =
        intPreferencesKey("bottom_bar_search_auto_expand_mode")
    private val KEY_BOTTOM_BAR_SEARCH_LAYOUT_MODE =
        intPreferencesKey("bottom_bar_search_layout_mode")
    private val KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED =
        booleanPreferencesKey("android_native_liquid_glass_enabled")
    private val KEY_LIQUID_CONTROLS_USE_THEME_COLOR = booleanPreferencesKey("liquid_controls_use_theme_color")
    private val KEY_LIQUID_SWITCH_THUMB_MODE = stringPreferencesKey("liquid_switch_thumb_mode")
    private val KEY_LEGACY_ANDROID_NATIVE_TOP_TAB_LIQUID_GLASS_ENABLED =
        booleanPreferencesKey("android_native_top_tab_liquid_glass_enabled")
    //  Legacy shared Liquid Glass toggle, kept as migration fallback.
    private val KEY_LIQUID_GLASS_ENABLED = booleanPreferencesKey("liquid_glass_enabled")
    
    // MOVED KEY_LIQUID_GLASS_STYLE down to where enum is defined to avoid forward reference issues if Kotlin 
    // but better to keep keys together. 
    // For simplicity, I will use getLiquidGlassStyle() helper in the flow below.

    //  [新增] 模糊强度 (ULTRA_THIN, THIN, THICK)
    private val KEY_BLUR_INTENSITY = stringPreferencesKey("blur_intensity")
    //  [合并] 首页展示模式 (0=Grid, 1=Story, 2=Glass)
    private val KEY_DISPLAY_MODE = intPreferencesKey("display_mode")
    // 屏幕显示模式：0 表示交还系统自动选择，其余值对应 Display.Mode.modeId。
    private val KEY_SCREEN_DISPLAY_MODE_ID = intPreferencesKey("screen_display_mode_id")
    //  [新增] 网格列数 (0=Auto)
    private val KEY_GRID_COLUMN_COUNT = intPreferencesKey("grid_column_count")
    private val KEY_GRID_COLUMN_COUNT_WIDE_PORTRAIT = intPreferencesKey("grid_column_count_wide_portrait")
    //  [新增] 窄屏（折叠屏外屏/手机竖屏）独立列数记忆，与宽屏（内屏/平板）的
    //  KEY_GRID_COLUMN_COUNT 互不影响；0=Auto（外屏自动解析为 2 列）。
    private val KEY_GRID_COLUMN_COUNT_COMPACT = intPreferencesKey("grid_column_count_compact")
    private val KEY_GRID_COLUMN_CUSTOMIZATION_ENABLED =
        booleanPreferencesKey("grid_column_customization_enabled")
    private val KEY_GRID_COLUMNS_SHARED_ACROSS_PAGES =
        booleanPreferencesKey("grid_columns_shared_across_pages")
    private val KEY_PINCH_TO_CHANGE_GRID_COLUMNS_ENABLED =
        booleanPreferencesKey("pinch_to_change_grid_columns_enabled")
    private val KEY_HOME_FEED_CARD_WIDTH_PRESET =
        intPreferencesKey("home_feed_card_width_preset")
    private val KEY_HOME_FEED_CARD_STYLE = intPreferencesKey("home_feed_card_style")
    private val KEY_HOME_HERO_CAROUSEL_ENABLED =
        booleanPreferencesKey("home_hero_carousel_enabled")
    private val KEY_HOME_HERO_CAROUSEL_AUTOPLAY_ENABLED =
        booleanPreferencesKey("home_hero_carousel_autoplay_enabled")
    //  [新增] 卡片动画开关
    private val KEY_CARD_ANIMATION_ENABLED = booleanPreferencesKey("card_animation_enabled")
    //  [新增] 卡片过渡动画开关
    private val KEY_CARD_TRANSITION_ENABLED = booleanPreferencesKey("card_transition_enabled")
    private val KEY_CARD_TRANSITION_METHOD = stringPreferencesKey("card_transition_method")
    private val KEY_CARD_REMOVAL_DISSOLVE_ENABLED = booleanPreferencesKey("card_removal_dissolve_enabled")
    private val KEY_CARD_REMOVAL_DISSOLVE_QUICK = booleanPreferencesKey("card_removal_dissolve_quick")
    // 实时画面转场：SDR 用 TextureView 一镜到底；HDR 仍 SurfaceView（不降画质），morph 走封面
    private val KEY_LIVE_SURFACE_CARD_TRANSITION_ENABLED =
        booleanPreferencesKey("live_surface_card_transition_enabled")
    // 聊天区 SC 页面和全屏 SC 浮层分别设置，默认开启。
    private val KEY_LIVE_SUPER_CHAT_PANEL_ENABLED = booleanPreferencesKey("live_super_chat_panel_enabled")
    private val KEY_LIVE_SUPER_CHAT_FLASH_ENABLED =
        booleanPreferencesKey("live_super_chat_flash_enabled")
    private val KEY_LIVE_DANMAKU_ENABLED = booleanPreferencesKey("live_danmaku_enabled")
    private val KEY_LIVE_AUTO_WEAR_MEDAL = booleanPreferencesKey("live_auto_wear_medal")
    private val KEY_LIVE_AUTO_MINI_PLAYER_ENABLED = booleanPreferencesKey("live_auto_mini_player_enabled")
    private val KEY_LIVE_SUPER_CHAT_PERSISTENT =
        booleanPreferencesKey("live_super_chat_persistent")
    private val KEY_LIVE_SUPER_CHAT_MAX_WIDTH_DP =
        intPreferencesKey("live_super_chat_max_width_dp")
    private val KEY_LIVE_SUPER_CHAT_FLASH_OPACITY = floatPreferencesKey("live_super_chat_flash_opacity")
    private val KEY_LIVE_SUPER_CHAT_FLASH_SCALE = floatPreferencesKey("live_super_chat_flash_scale")
    private val KEY_LIVE_PORTRAIT_EXPAND_ENABLED =
        booleanPreferencesKey("live_portrait_expand_enabled")
    private val KEY_LIVE_KEYBOARD_CONTROLS_ENABLED =
        booleanPreferencesKey("live_keyboard_controls_enabled")
    private val KEY_VIDEO_TRANSITION_REALTIME_BLUR_ENABLED =
        booleanPreferencesKey("video_transition_realtime_blur_enabled")
    //  [新增] 界面入场动画 master 开关(全 App 统一入场动效),默认开启
    private val KEY_GLOBAL_DRAG_FEEDBACK_ENABLED = booleanPreferencesKey("global_drag_feedback_enabled")
    private val KEY_EXTERNAL_DRAG_SHARE_ENABLED = booleanPreferencesKey("external_drag_share_enabled")
    private val KEY_STATUS_PILL_ENABLED = booleanPreferencesKey("status_pill_enabled")
    private val KEY_MODAL_SHEET_DEPTH_ENABLED = booleanPreferencesKey("modal_sheet_depth_enabled")
    private val KEY_INTERACTIVE_IME_SCROLL_ENABLED = booleanPreferencesKey("interactive_ime_scroll_enabled")
    private val KEY_SEEK_PREVIEW_PENDULUM_ENABLED = booleanPreferencesKey("seek_preview_pendulum_enabled")
    private val KEY_UI_ENTRANCE_ANIMATION_ENABLED =
        booleanPreferencesKey("ui_entrance_animation_enabled")
    private val KEY_FOLDABLE_UNFOLD_EFFECT_ENABLED =
        booleanPreferencesKey("foldable_unfold_effect_enabled")
    private val KEY_FOLDABLE_UNFOLD_EFFECT_INTENSITY =
        stringPreferencesKey("foldable_unfold_effect_intensity")
    private val KEY_FOLDABLE_UNFOLD_EFFECT_MODE =
        stringPreferencesKey("foldable_unfold_effect_mode")
    private val KEY_FOLDABLE_LEARNED_SWAP_DEGREES =
        floatPreferencesKey("foldable_learned_swap_degrees")
    private val KEY_FOLDABLE_LEARNED_SWAP_SAMPLES =
        intPreferencesKey("foldable_learned_swap_samples")
    private val KEY_FOLDABLE_SPLITS_LONG =
        booleanPreferencesKey("foldable_splits_long")
    private val KEY_FOLDABLE_FORM_FACTOR =
        stringPreferencesKey("foldable_form_factor")
    private val KEY_FOLDABLE_IMU_PHYSICAL_SIDE =
        intPreferencesKey("foldable_imu_physical_side")
    // [New] 运行时视觉降级守卫开关
    private val KEY_SMART_VISUAL_GUARD_ENABLED = booleanPreferencesKey("smart_visual_guard_enabled")
    // 新 key：旧 key 的 false 是「已下线」的产物，不应被迁移成「用户主动关闭」。
    private val KEY_RUNTIME_VISUAL_GUARD_ENABLED =
        booleanPreferencesKey("runtime_visual_guard_enabled")
    //  [新增] 视频卡片统计信息贴封面开关
    private val KEY_COMPACT_VIDEO_STATS_ON_COVER = booleanPreferencesKey("compact_video_stats_on_cover")
    private val KEY_LOW_QUALITY_HOME_COVER_IN_DATA_SAVER =
        booleanPreferencesKey("low_quality_home_cover_in_data_saver")
    private val KEY_HOME_COVER_GLASS_BADGES_VISIBLE = booleanPreferencesKey("home_cover_glass_badges_visible")
    private val KEY_HOME_INFO_GLASS_BADGES_VISIBLE = booleanPreferencesKey("home_info_glass_badges_visible")
    private val KEY_HOME_CARD_BADGE_EFFECT_MODE = intPreferencesKey("home_card_badge_effect_mode")
    private val KEY_HOME_CARD_INFO_GLASS_MODE = intPreferencesKey("home_card_info_glass_mode")
    private val KEY_HOME_WALLPAPER_URI = stringPreferencesKey("home_wallpaper_uri")
    private val KEY_HOME_WALLPAPER_SCALE_MOBILE = floatPreferencesKey("home_wallpaper_scale_mobile")
    private val KEY_HOME_WALLPAPER_OFFSET_X_MOBILE = floatPreferencesKey("home_wallpaper_offset_x_mobile")
    private val KEY_HOME_WALLPAPER_OFFSET_Y_MOBILE = floatPreferencesKey("home_wallpaper_offset_y_mobile")
    private val KEY_HOME_WALLPAPER_SCALE_TABLET = floatPreferencesKey("home_wallpaper_scale_tablet")
    private val KEY_HOME_WALLPAPER_OFFSET_X_TABLET = floatPreferencesKey("home_wallpaper_offset_x_tablet")
    private val KEY_HOME_WALLPAPER_OFFSET_Y_TABLET = floatPreferencesKey("home_wallpaper_offset_y_tablet")
    private val KEY_HOME_WALLPAPER_EFFECT_MODE = intPreferencesKey("home_wallpaper_effect_mode")
    private val KEY_HOME_WALLPAPER_EFFECT_SCOPE = intPreferencesKey("home_wallpaper_effect_scope")
    private val KEY_HOME_UP_BADGES_VISIBLE = booleanPreferencesKey("home_up_badges_visible")
    private val KEY_HOME_REFRESH_TIP_VISIBLE = booleanPreferencesKey("home_refresh_tip_visible")
    private val KEY_REFRESH_LOCATOR_BUTTON_VISIBLE = booleanPreferencesKey("refresh_locator_button_visible")
    private val KEY_REFRESH_LOCATOR_DURATION = intPreferencesKey("refresh_locator_duration_seconds")
    private val KEY_REFRESH_LOCATOR_POSITION_X = floatPreferencesKey("refresh_locator_position_x")
    private val KEY_REFRESH_LOCATOR_POSITION_Y = floatPreferencesKey("refresh_locator_position_y")
    private val KEY_HOME_REFRESH_UNDO_VISIBLE = booleanPreferencesKey("home_refresh_undo_visible")
    private val KEY_HOME_UP_AVATARS_VISIBLE = booleanPreferencesKey("home_up_avatars_visible")
    private val KEY_HOME_PUBLISH_TIME_VISIBLE = booleanPreferencesKey("home_publish_time_visible")
    private val KEY_FULL_VIDEO_CARD_CONTENT_VISIBLE =
        booleanPreferencesKey("full_video_card_content_visible")
    private val KEY_VIDEO_CARD_LONG_PRESS_ACTION_ENABLED =
        booleanPreferencesKey("video_card_long_press_action_enabled")
    private val KEY_VIDEO_CARD_OPEN_UP_SPACE = booleanPreferencesKey("video_card_open_up_space")
    private val KEY_HOME_CARD_DYNAMIC_TINT_ENABLED =
        booleanPreferencesKey("home_card_dynamic_tint_enabled")
    private val KEY_HOME_CARD_FIXED_BLUR_ENABLED =
        booleanPreferencesKey("home_card_fixed_blur_enabled")
    private val KEY_HOME_CARD_FROSTED_GLASS_ENABLED =
        booleanPreferencesKey("home_card_frosted_glass_enabled")
    private val KEY_HOME_VIDEO_DURATION_BADGES_VISIBLE =
        booleanPreferencesKey("home_video_duration_badges_visible")
    private val KEY_HOME_DURATION_STYLE = intPreferencesKey("home_duration_style")
    //  [合并] 崩溃追踪同意弹窗
    private val KEY_CRASH_TRACKING_CONSENT_SHOWN = booleanPreferencesKey("crash_tracking_consent_shown")
    private val KEY_LIQUID_GLASS_MODE = intPreferencesKey("liquid_glass_mode")
    private val KEY_LIQUID_GLASS_STRENGTH = floatPreferencesKey("liquid_glass_strength")
    // V2 stores the continuous material position; reads migrate the complete legacy selection
    // when this key is absent so upgrades preserve the user's clear/balanced/frosted intent.
    private val KEY_LIQUID_GLASS_PROGRESS = floatPreferencesKey("liquid_glass_material_progress_v2")
    private val KEY_LIQUID_GLASS_PREVIEW_IMAGE_URI =
        stringPreferencesKey("liquid_glass_preview_image_uri")
    private val KEY_LIQUID_GLASS_ADVANCED_PRESET =
        intPreferencesKey("liquid_glass_advanced_preset")
    private val KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS =
        floatPreferencesKey("liquid_glass_progressive_blur_radius")
    private val KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT =
        floatPreferencesKey("liquid_glass_progressive_blur_extent")
    private val KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE =
        floatPreferencesKey("liquid_glass_progressive_blur_curve")
    private val KEY_LIQUID_GLASS_CONTENT_READABILITY =
        floatPreferencesKey("liquid_glass_content_readability")
    private val KEY_LIQUID_GLASS_CHROMATIC_ABERRATION =
        floatPreferencesKey("liquid_glass_chromatic_aberration")
    private val KEY_LIQUID_GLASS_CONTENT_DISTORTION =
        floatPreferencesKey("liquid_glass_content_distortion")
    private val KEY_PROGRESSIVE_TOP_BLUR_ENABLED =
        booleanPreferencesKey("progressive_top_blur_enabled")
    private val KEY_PROGRESSIVE_TOP_FADE_ENABLED =
        booleanPreferencesKey("progressive_top_fade_enabled")
    //  [新增] 底栏自定义 - 顺序和可见性
    private val KEY_BOTTOM_BAR_ORDER = stringPreferencesKey("bottom_bar_order")  // 逗号分隔的项目顺序
    private val KEY_BOTTOM_BAR_VISIBLE_TABS = stringPreferencesKey("bottom_bar_visible_tabs")  // 逗号分隔的可见项目
    private val KEY_BOTTOM_BAR_ITEM_COLORS = stringPreferencesKey("bottom_bar_item_colors")  //  格式: HOME:0,DYNAMIC:1,...
    private const val DEFAULT_BOTTOM_BAR_ORDER = "HOME,DYNAMIC,HISTORY,LISTEN_VIDEO,PROFILE"
    private const val DEFAULT_BOTTOM_BAR_VISIBLE_TABS = "HOME,DYNAMIC,HISTORY,LISTEN_VIDEO,PROFILE"
    // 评论默认排序（2=最新,3=最热）
    private val KEY_COMMENT_DEFAULT_SORT_MODE = intPreferencesKey("comment_default_sort_mode")
    private val KEY_COMMENT_FRAUD_DETECTION_ENABLED =
        booleanPreferencesKey("comment_fraud_detection_enabled")
    private val KEY_AUTO_CACHE_CLEAR_INTERVAL = intPreferencesKey("auto_cache_clear_interval_days")
    private val KEY_AUTO_CACHE_CLEAR_THRESHOLD_GB = intPreferencesKey("auto_cache_clear_threshold_gb")
    private val KEY_LAST_AUTO_CACHE_CLEAR_AT = longPreferencesKey("last_auto_cache_clear_at")
    private val KEY_COMMENT_AVATAR_PUSH_ENABLED =
        booleanPreferencesKey("comment_avatar_push_enabled")
    private val KEY_COMMENT_MEMBER_DECORATIONS_ENABLED =
        booleanPreferencesKey("comment_member_decorations_enabled")
    private val KEY_SUB_REPLY_PREVIEW_LIKES_ENABLED =
        booleanPreferencesKey("sub_reply_preview_likes_enabled")
    private val KEY_COMMENT_IP_LOCATION_ENABLED = booleanPreferencesKey("comment_ip_location_enabled")
    private val KEY_COMMENT_SEX_ENABLED = booleanPreferencesKey("comment_sex_enabled")
    private val KEY_DETAILED_COMMENT_TIME_ENABLED =
        booleanPreferencesKey("detailed_comment_time_enabled")
    private val KEY_COMMENT_REPLY_PREVIEW_VISIBLE =
        booleanPreferencesKey("comment_reply_preview_visible")
    private val KEY_COMMENT_HIDE_SEARCH_KEYWORDS =
        booleanPreferencesKey("comment_hide_search_keywords")

    /** 偏好的调用方作用域之外落盘专用；进程存续期即作用域生命期。 */
    private val preferenceWriteScope =
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    private val KEY_SUB_REPLY_THREADED_ENABLED = booleanPreferencesKey("sub_reply_threaded_enabled")
    private val KEY_SUB_REPLY_LOADED_COUNT_ENABLED =
        booleanPreferencesKey("sub_reply_loaded_count_enabled")
    private val KEY_IMAGE_PREVIEW_LONG_PRESS_SAVE_ENABLED =
        booleanPreferencesKey("image_preview_long_press_save_enabled")
    private val KEY_IMAGE_PREVIEW_3D_PAGE_ENABLED =
        booleanPreferencesKey("image_preview_3d_page_enabled")
    //  [新增] 离开播放页后停止播放（优先于小窗/画中画模式）
    private val KEY_STOP_PLAYBACK_ON_EXIT = booleanPreferencesKey("stop_playback_on_exit")
    private val KEY_BACKGROUND_PLAYBACK_ENABLED = booleanPreferencesKey("background_playback_enabled")
    private val KEY_SUPER_ISLAND_MEDIA_SHARE_ENABLED = booleanPreferencesKey("super_island_media_share_enabled")
    private val KEY_AUDIO_FOCUS_ENABLED = booleanPreferencesKey("audio_focus_enabled")
    private val KEY_AUDIO_MODE_AUTO_PIP_ENABLED = booleanPreferencesKey("audio_mode_auto_pip_enabled")
    private val KEY_AUDIO_NOW_PLAYING_BAR_ENABLED = booleanPreferencesKey("audio_now_playing_bar_enabled")
    private val KEY_AUDIO_NOW_PLAYING_BAR_DELETE_BUTTON = booleanPreferencesKey("audio_now_playing_bar_delete_button")
    private val KEY_AUDIO_NOW_PLAYING_BAR_IMMERSIVE_ENABLED =
        booleanPreferencesKey("audio_now_playing_bar_immersive_enabled")
    private val KEY_AUDIO_NOW_PLAYING_BAR_OPENS_AUDIO_MODE =
        booleanPreferencesKey("audio_now_playing_bar_opens_audio_mode")
    private val KEY_MUSIC_LYRICS_UI_STYLE = intPreferencesKey("music_lyrics_ui_style")
    private val KEY_MUSIC_PLAYER_UI_STYLE = intPreferencesKey("music_player_ui_style")
    private val KEY_VIDEO_AI_SUMMARY_ENTRY_ENABLED = booleanPreferencesKey("video_ai_summary_entry_enabled")
    private val KEY_VIDEO_NOTE_ENABLED = booleanPreferencesKey("video_note_enabled")
    private val KEY_VIDEO_NOTE_DEFAULT_COLLAPSED = booleanPreferencesKey("video_note_default_collapsed")
    private val KEY_VIDEO_INFO_DEFAULT_EXPANDED = booleanPreferencesKey("video_info_default_expanded")
    private val KEY_VIDEO_ARGUE_MSG_SHOWN = booleanPreferencesKey("video_argue_msg_shown")
    private val KEY_VIDEO_TAG_SIZE_PRESET = intPreferencesKey("video_tag_size_preset")
    private val KEY_VIDEO_DETAIL_BGM_VISIBLE = booleanPreferencesKey("video_detail_bgm_visible")
    private val KEY_VIDEO_DETAIL_CHROME_SCROLL_HIDE_ENABLED =
        booleanPreferencesKey("video_detail_chrome_scroll_hide_enabled")
    private const val VIDEO_NOTE_CACHE_PREFS = "video_note_settings"
    private const val CACHE_KEY_VIDEO_NOTE_ENABLED = "video_note_enabled"
    private const val CACHE_KEY_VIDEO_NOTE_DEFAULT_COLLAPSED = "video_note_default_collapsed"
    private const val PLAYBACK_SPEED_CACHE_PREFS = "playback_speed_cache"
    private const val CACHE_KEY_DEFAULT_PLAYBACK_SPEED = "default_speed"
    private const val CACHE_KEY_REMEMBER_LAST_SPEED = "remember_last_speed"
    private const val CACHE_KEY_LAST_PLAYBACK_SPEED = "last_speed"
    /**
     *  合并首页相关设置为单一 Flow
     * 避免 HomeScreen 中多个 collectAsState 导致频繁重组
     */
    internal fun mapHomeSettingsFromPreferences(preferences: Preferences): HomeSettings {
        val headerBlurMode = resolveHomeHeaderBlurModePreference(
            rawMode = preferences[KEY_HOME_HEADER_BLUR_MODE],
            legacyEnabled = preferences[KEY_HEADER_BLUR_ENABLED]
        )
        val headerCollapseMode = preferences[KEY_HOME_HEADER_COLLAPSE_MODE]
            ?.let(HomeHeaderCollapseMode::fromValue)
            ?: HomeHeaderCollapseMode.fromLegacyBoolean(
                preferences[KEY_HEADER_COLLAPSE_ENABLED] ?: true
            )
        val legacyLiquidGlassEnabled = preferences[KEY_LIQUID_GLASS_ENABLED] ?: false
        val legacyLiquidGlassStyle = LiquidGlassStyle.fromValue(
            preferences[KEY_LIQUID_GLASS_STYLE] ?: LiquidGlassStyle.SUKISU.value
        )
        val liquidGlassMode = preferences[KEY_LIQUID_GLASS_MODE]
            ?.let(LiquidGlassMode::fromValue)
            ?: resolveLegacyLiquidGlassMode(legacyLiquidGlassStyle)
        val liquidGlassStrength = normalizeLiquidGlassStrength(
            preferences[KEY_LIQUID_GLASS_STRENGTH]
                ?: resolveDefaultLiquidGlassStrength(liquidGlassMode)
        )
        val liquidGlassProgress = resolveStoredLiquidGlassProgress(
            progress = preferences[KEY_LIQUID_GLASS_PROGRESS],
            legacyModeValue = preferences[KEY_LIQUID_GLASS_MODE],
            legacyStrength = preferences[KEY_LIQUID_GLASS_STRENGTH],
            legacyStyleValue = preferences[KEY_LIQUID_GLASS_STYLE],
        )
        val liquidGlassReadabilityMode = LiquidGlassReadabilityMode.fromValue(
            preferences[liquidGlassReadabilityModePreferencesKey]
                ?: LiquidGlassReadabilityMode.STABLE.value
        )
        val liquidGlassAdvancedSettings = resolveLiquidGlassAdvancedSettings(
            presetValue = preferences[KEY_LIQUID_GLASS_ADVANCED_PRESET],
            progressiveBlurRadius = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS],
            progressiveBlurExtent = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT],
            progressiveBlurCurve = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE],
            contentReadability = preferences[KEY_LIQUID_GLASS_CONTENT_READABILITY],
            chromaticAberration = preferences[KEY_LIQUID_GLASS_CHROMATIC_ABERRATION],
            contentDistortion = preferences[KEY_LIQUID_GLASS_CONTENT_DISTORTION],
        )
        return HomeSettings(
            displayMode = preferences[KEY_DISPLAY_MODE] ?: 0,
            isBottomBarFloating = preferences[KEY_BOTTOM_BAR_FLOATING] ?: false,
            navigationIconCrossScaleEnabled =
                preferences[KEY_NAVIGATION_ICON_CROSS_SCALE_ENABLED] ?: true,
            bottomBarLabelMode = preferences[KEY_BOTTOM_BAR_LABEL_MODE] ?: BottomBarLabelMode.ICON_AND_TEXT,
            topTabLabelMode = preferences[KEY_TOP_TAB_LABEL_MODE] ?: TopTabLabelMode.TEXT_ONLY,
            partitionSideRailOnRight = preferences[KEY_PARTITION_SIDE_RAIL_ON_RIGHT] ?: false,
            hideTopTabs = preferences[KEY_HIDE_TOP_TABS] ?: false,
            homeTopRightAction = HomeTopRightAction.fromValue(
                preferences[KEY_HOME_TOP_RIGHT_ACTION] ?: HomeTopRightAction.SETTINGS.value
            ),
            homeAvatarDrawerEnabled = preferences[KEY_HOME_AVATAR_DRAWER_ENABLED] ?: false,
            homeTopTabSwipeDrawerEnabled = preferences[KEY_HOME_TOP_TAB_SWIPE_DRAWER_ENABLED] ?: true,
            homeTopLayoutOrder = HomeTopLayoutOrder.fromValue(
                preferences[KEY_HOME_TOP_LAYOUT_ORDER] ?: HomeTopLayoutOrder.SEARCH_THEN_TABS.value
            ),
            isHeaderBlurEnabled = headerBlurMode != HomeHeaderBlurMode.ALWAYS_OFF,
            headerBlurMode = headerBlurMode,
            isBottomBarBlurEnabled = preferences[KEY_BOTTOM_BAR_BLUR_ENABLED] ?: false,
            isTopBarLiquidGlassEnabled = preferences[KEY_TOP_BAR_LIQUID_GLASS_ENABLED] ?: false,
            isHomeSearchLiquidGlassEnabled =
                preferences[KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED]
                    ?: (preferences[KEY_TOP_BAR_LIQUID_GLASS_ENABLED] ?: false),
            isBottomBarLiquidGlassEnabled = preferences[KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED] ?: legacyLiquidGlassEnabled,
            isBottomBarSearchEnabled = preferences[KEY_BOTTOM_BAR_SEARCH_ENABLED] ?: preferences.usesSideDockSearchDefaults(),
            bottomBarSearchInsideDock = preferences[KEY_BOTTOM_BAR_SEARCH_INSIDE_DOCK] ?: false,
            keepHomeTopSearchWithBottomSearch = preferences[KEY_KEEP_HOME_TOP_SEARCH] ?: preferences.usesSideDockSearchDefaults(),
            linkedDockMergeOnScrollEnabled = preferences[KEY_LINKED_DOCK_MERGE_ON_SCROLL_ENABLED] ?: true,
            bottomBarScrollCompactEnabled = preferences[KEY_BOTTOM_BAR_SCROLL_COMPACT_ENABLED] ?: true,
            listScopedSearchEnabled = preferences[KEY_LIST_SCOPED_SEARCH_ENABLED] ?: false,
            bottomBarSearchAutoExpandMode = BottomBarSearchAutoExpandMode.fromValue(
                preferences[KEY_BOTTOM_BAR_SEARCH_AUTO_EXPAND_MODE]
                    ?: BottomBarSearchAutoExpandMode.EXPAND_AT_HOME_TOP.value
            ),
            bottomBarSearchLayoutMode = BottomBarSearchLayoutMode.fromValue(
                preferences[KEY_BOTTOM_BAR_SEARCH_LAYOUT_MODE]
                    ?: BottomBarSearchLayoutMode.FULL_DOCK.value
            ),
            androidNativeLiquidGlassEnabled =
                preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED]
                    ?: false,
            liquidGlassScenes = com.android.purebilibili.core.ui.AppLiquidGlassSettings(preferences[KEY_LIQUID_GLASS_SCENES_DISABLED] ?: 0),
            liquidGlassStyle = legacyLiquidGlassStyle,
            liquidGlassMode = liquidGlassMode,
            liquidGlassStrength = liquidGlassStrength,
            liquidGlassProgress = liquidGlassProgress,
            liquidGlassReadabilityMode = liquidGlassReadabilityMode,
            liquidGlassAdvancedSettings = liquidGlassAdvancedSettings,
            homeHeaderCollapseMode = headerCollapseMode,
            homeBarHideType = HomeBarHideType.fromValue(
                preferences[KEY_HOME_BAR_HIDE_TYPE] ?: HomeBarHideType.SYNC.value
            ),
            commonListHeaderCollapseMode = CommonListHeaderCollapseMode.fromValue(
                preferences[KEY_COMMON_LIST_HEADER_COLLAPSE_MODE]
                    ?: CommonListHeaderCollapseMode.SHOW_AT_TOP_ONLY.value
            ),
            isHeaderCollapseEnabled = headerCollapseMode.hasAnyCollapse,
            showPgcTimeline = preferences[KEY_SHOW_PGC_TIMELINE] ?: true,
            gridColumnCount = preferences[KEY_GRID_COLUMN_COUNT] ?: 0,
            gridColumnCountCompact = preferences[KEY_GRID_COLUMN_COUNT_COMPACT] ?: 0,
            // 老设置只保存宽屏一份列数，拆分前两种方向都沿用该值。
            gridColumnCountWidePortrait = preferences[KEY_GRID_COLUMN_COUNT_WIDE_PORTRAIT]
                ?: preferences[KEY_GRID_COLUMN_COUNT] ?: 0,
            gridColumnCustomizationEnabled = preferences[KEY_GRID_COLUMN_CUSTOMIZATION_ENABLED] ?: true,
            gridColumnsSharedAcrossPages = preferences[KEY_GRID_COLUMNS_SHARED_ACROSS_PAGES] ?: true,
            pinchToChangeGridColumnsEnabled =
                preferences[KEY_PINCH_TO_CHANGE_GRID_COLUMNS_ENABLED] ?: true,
            homeFeedCardWidthPreset = HomeFeedCardWidthPreset.fromValue(
                preferences[KEY_HOME_FEED_CARD_WIDTH_PRESET] ?: HomeFeedCardWidthPreset.AUTO.value
            ),
            homeFeedCardStyle = HomeFeedCardStyle.fromValue(
                preferences[KEY_HOME_FEED_CARD_STYLE] ?: HomeFeedCardStyle.CURRENT.value
            ),
            homeHeroCarouselEnabled = preferences[KEY_HOME_HERO_CAROUSEL_ENABLED] ?: false,
            homeHeroCarouselAutoplayEnabled =
                preferences[KEY_HOME_HERO_CAROUSEL_AUTOPLAY_ENABLED] ?: false,
            homeRefreshTipVisible = preferences[KEY_HOME_REFRESH_TIP_VISIBLE] ?: true,
            homeRefreshCount = normalizeHomeRefreshCount(
                preferences[KEY_HOME_REFRESH_COUNT] ?: DEFAULT_HOME_REFRESH_COUNT
            ),
            refreshLocatorButtonVisible = preferences[KEY_REFRESH_LOCATOR_BUTTON_VISIBLE] ?: true,
            refreshLocatorDurationSeconds = preferences[KEY_REFRESH_LOCATOR_DURATION] ?: 3,
            refreshLocatorPositionX = preferences[KEY_REFRESH_LOCATOR_POSITION_X] ?: 1f,
            refreshLocatorPositionY = preferences[KEY_REFRESH_LOCATOR_POSITION_Y] ?: 1f,
            homeRefreshUndoVisible = preferences[KEY_HOME_REFRESH_UNDO_VISIBLE] ?: true,
            cardAnimationEnabled = preferences[KEY_CARD_ANIMATION_ENABLED] ?: false,
            cardTransitionEnabled = preferences[KEY_CARD_TRANSITION_ENABLED] ?: false,
            cardTransitionMethod = CardTransitionMethod.fromStorageValue(preferences[KEY_CARD_TRANSITION_METHOD]),
            cardRemovalDissolveMode = readCardRemovalDissolveMode(preferences),
            smartVisualGuardEnabled = false,
            runtimeVisualGuardEnabled =
                preferences[KEY_RUNTIME_VISUAL_GUARD_ENABLED] ?: true,
            compactVideoStatsOnCover = preferences[KEY_COMPACT_VIDEO_STATS_ON_COVER] ?: false,
            lowQualityHomeCoverInDataSaver =
                preferences[KEY_LOW_QUALITY_HOME_COVER_IN_DATA_SAVER] ?: false,
            // 已下线：忽略旧数据，确保历史上开启过实时模糊/液态玻璃的用户不会继续走该路径。
            showHomeCoverGlassBadges = false,
            showHomeInfoGlassBadges = false,
            homeCardBadgeEffectMode = HomeCardBadgeEffectMode.OFF,
            homeCardInfoGlassMode = HomeCardInfoGlassMode.OFF,
            homeWallpaperEffectMode = HomeWallpaperEffectMode.fromValue(
                preferences[KEY_HOME_WALLPAPER_EFFECT_MODE] ?: HomeWallpaperEffectMode.OFF.value
            ),
            homeWallpaperEffectScope = HomeWallpaperEffectScope.fromValue(
                preferences[KEY_HOME_WALLPAPER_EFFECT_SCOPE] ?: HomeWallpaperEffectScope.DEFAULT.value
            ),
            showHomeUpBadges = preferences[KEY_HOME_UP_BADGES_VISIBLE] ?: false,
            showHomeUpAvatars = preferences[KEY_HOME_UP_AVATARS_VISIBLE] ?: false,
            showHomePublishTime = preferences[KEY_HOME_PUBLISH_TIME_VISIBLE] ?: true,
            showFullVideoCardContent = preferences[KEY_FULL_VIDEO_CARD_CONTENT_VISIBLE] ?: false,
            videoCardLongPressActionEnabled = preferences[KEY_VIDEO_CARD_LONG_PRESS_ACTION_ENABLED] ?: false,
            videoCardOpenUpSpace = preferences[KEY_VIDEO_CARD_OPEN_UP_SPACE] ?: true,
            homeCardDynamicTintEnabled = preferences[KEY_HOME_CARD_DYNAMIC_TINT_ENABLED] ?: false,
            homeCardFixedBlurEnabled = preferences[KEY_HOME_CARD_FIXED_BLUR_ENABLED] ?: false,
            homeCardFrostedGlassEnabled = resolveHomeCardFrostedGlassEnabled(
                storedValue = preferences[KEY_HOME_CARD_FROSTED_GLASS_ENABLED],
                legacyCombinedValue = preferences[KEY_HOME_CARD_DYNAMIC_TINT_ENABLED],
            ),
            homeDurationStyle = preferences[KEY_HOME_DURATION_STYLE]
                ?.let(HomeDurationStyle::fromValue)
                ?: if (preferences[KEY_HOME_VIDEO_DURATION_BADGES_VISIBLE] ?: true) {
                    HomeDurationStyle.OUTSIDE_COVER
                } else {
                    HomeDurationStyle.HIDDEN
                },
            easterEggEnabled = preferences[KEY_EASTER_EGG_ENABLED] ?: false,
            // 保持现有运行时行为：首次未配置时按 false 返回
            crashTrackingConsentShown = preferences[KEY_CRASH_TRACKING_CONSENT_SHOWN] ?: false
        )
    }

    @Volatile
    private var lastHomeSettings: HomeSettings? = null

    /** 供新进入的详情/评论宿主在首帧复用主进程已观测到的首页视觉配置，避免首帧闪回关闭液态玻璃状态。 */
    fun getInitialHomeSettings(): HomeSettings =
        lastHomeSettings ?: HomeSettings(androidNativeLiquidGlassEnabled = lastAppThemeConfig.liquidGlassEnabled)

    fun getHomeSettings(context: Context): Flow<HomeSettings> {
        return HomeSettingsStore.observe(context).onEach { lastHomeSettings = it }
    }

    internal fun mapHomeTopTabSettingsFromPreferences(preferences: Preferences): HomeTopTabSettings {
        val orderIds = (preferences[KEY_TOP_TAB_ORDER] ?: DEFAULT_TOP_TAB_ORDER)
            .split(",")
            .filter { it.isNotBlank() }
        val visibleIds = (preferences[KEY_TOP_TAB_VISIBLE_TABS] ?: DEFAULT_TOP_TAB_VISIBLE)
            .split(",")
            .filter { it.isNotBlank() }
            .toSet()
        val hideTopTabs = preferences[KEY_HIDE_TOP_TABS] ?: false
        return HomeTopTabSettings(
            orderIds = orderIds,
            visibleIds = visibleIds,
            hideTopTabs = hideTopTabs
        )
    }

    fun getHomeTopTabSettings(context: Context): Flow<HomeTopTabSettings> = context.settingsDataStore.data
        .map(::mapHomeTopTabSettingsFromPreferences)
        .distinctUntilChanged()

    internal fun mapPlayerInteractionSettingsFromPreferences(
        preferences: Preferences
    ): PlayerInteractionSettings {
        return PlayerInteractionSettings(
            gestureSensitivity = (preferences[KEY_GESTURE_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 2.0f),
            doubleTapLikeEnabled = preferences[KEY_DOUBLE_TAP_LIKE] ?: true,
            doubleTapSeekEnabled = preferences[KEY_DOUBLE_TAP_SEEK_ENABLED] ?: false,
            portraitSwipeToFullscreenEnabled = preferences[KEY_PORTRAIT_SWIPE_TO_FULLSCREEN] ?: true,
            centerSwipeToFullscreenEnabled = preferences[KEY_CENTER_SWIPE_TO_FULLSCREEN] ?: true,
            slideVolumeBrightnessEnabled = preferences[KEY_SLIDE_VOLUME_BRIGHTNESS_ENABLED] ?: true,
            setSystemBrightnessEnabled = preferences[KEY_SET_SYSTEM_BRIGHTNESS] ?: false,
            pipNoDanmakuEnabled = preferences[KEY_PIP_NO_DANMAKU] ?: false,
            seekForwardSeconds = (preferences[KEY_SEEK_FORWARD_SECONDS] ?: 10).coerceIn(1, 60),
            seekBackwardSeconds = (preferences[KEY_SEEK_BACKWARD_SECONDS] ?: 10).coerceIn(1, 60),
            fullscreenSwipeSeekEnabled = preferences[KEY_FULLSCREEN_SWIPE_SEEK_ENABLED] ?: true,
            swipeSeekSeconds = (preferences[KEY_SWIPE_SEEK_SECONDS] ?: 30).coerceIn(1, 300),
            fullscreenGestureReverse = preferences[KEY_FULLSCREEN_GESTURE_REVERSE] ?: false,
            hideVideoPageStatusBar = preferences[KEY_HIDE_VIDEO_PAGE_STATUS_BAR] ?: false,
            portraitLetterboxAmbientHaze =
                preferences[KEY_PORTRAIT_LETTERBOX_AMBIENT_HAZE] ?: true,
            tabletCommentPanelWidthPreset = TabletCommentPanelWidthPreset.fromValue(
                preferences[KEY_TABLET_COMMENT_PANEL_WIDTH_PRESET]
                    ?: TabletCommentPanelWidthPreset.STANDARD.value
            ),
            autoEnterFullscreenEnabled = preferences[KEY_AUTO_ENTER_FULLSCREEN] ?: false,
            autoExitFullscreenEnabled = preferences[KEY_AUTO_EXIT_FULLSCREEN] ?: true,
            autoExitFullscreenMode = resolveAutoExitFullscreenMode(
                modeValue = preferences[KEY_AUTO_EXIT_FULLSCREEN_MODE],
                legacyEnabled = preferences[KEY_AUTO_EXIT_FULLSCREEN],
            ),
            fixedFullscreenAspectRatio = FullscreenAspectRatio.fromValue(
                preferences[KEY_FULLSCREEN_ASPECT_RATIO] ?: FullscreenAspectRatio.FIT.value
            ),
            subtitleAutoPreference = SubtitleAutoPreference.entries.getOrElse(
                preferences[KEY_SUBTITLE_AUTO_PREFERENCE] ?: SubtitleAutoPreference.OFF.ordinal
            ) { SubtitleAutoPreference.OFF },
            longPressSpeed = normalizeLongPressSpeed(
                preferences[longPressSpeedPreferenceKey] ?: DEFAULT_LONG_PRESS_SPEED
            ),
            longPressSpeedLockEnabled = preferences[KEY_LONG_PRESS_SPEED_LOCK_ENABLED] ?: false,
            longPressSpeedLockFeedbackEnabled = preferences[KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED] ?: true,
            longPressSpeedLockHintShown = preferences[KEY_LONG_PRESS_SPEED_LOCK_HINT_SHOWN] ?: false,
            longPressSpeedHintCloseEnabled =
                preferences[KEY_LONG_PRESS_SPEED_HINT_CLOSE_ENABLED] ?: false,
            longPressSpeedHintHidden = preferences[KEY_LONG_PRESS_SPEED_HINT_HIDDEN] ?: false,
            longPressSpeedHintScale = normalizeLongPressSpeedHintScale(
                preferences[KEY_LONG_PRESS_SPEED_HINT_SCALE] ?: LONG_PRESS_SPEED_HINT_DEFAULT_SCALE
            ),
            longPressSpeedHintAlpha = normalizeLongPressSpeedHintAlpha(
                preferences[KEY_LONG_PRESS_SPEED_HINT_ALPHA] ?: LONG_PRESS_SPEED_HINT_DEFAULT_ALPHA
            ),
            subtitleVerticalOffsetFraction = normalizeSubtitleVerticalOffsetFraction(
                preferences[KEY_SUBTITLE_VERTICAL_OFFSET_FRACTION] ?: 0.0f
            ),
            subtitlePortraitVerticalOffsetFraction = normalizeSubtitleVerticalOffsetFraction(
                preferences[KEY_SUBTITLE_PORTRAIT_VERTICAL_OFFSET_FRACTION] ?: 0.0f
            ),
            subtitlePositionLocked = preferences[KEY_SUBTITLE_POSITION_LOCKED] ?: true,
            twoFingerVerticalSpeedEnabled = preferences[KEY_TWO_FINGER_VERTICAL_SPEED_ENABLED] ?: false,
            twoFingerHorizontalSpeedEnabled = preferences[KEY_TWO_FINGER_HORIZONTAL_SPEED_ENABLED] ?: false,
            hiResLongPressCompatHintShown = preferences[KEY_HI_RES_LONG_PRESS_COMPAT_HINT_SHOWN] ?: false,
            directPortraitStoryEntry = preferences[KEY_AUTO_PORTRAIT_FULLSCREEN] ?: false,
            launchToPortraitFeedOnStartup = preferences[KEY_LAUNCH_TO_PORTRAIT_FEED_ON_STARTUP] ?: false,
            longPressSpeedSlideAdjustEnabled = LongPressSpeedSlideMode.fromStorageValue(
                raw = preferences[KEY_LONG_PRESS_SPEED_SLIDE_MODE],
                legacyEnabled = preferences[KEY_LONG_PRESS_SPEED_SLIDE_ADJUST_ENABLED] ?: true,
            ) != LongPressSpeedSlideMode.OFF,
            longPressSpeedSlideMode = LongPressSpeedSlideMode.fromStorageValue(
                raw = preferences[KEY_LONG_PRESS_SPEED_SLIDE_MODE],
                legacyEnabled = preferences[KEY_LONG_PRESS_SPEED_SLIDE_ADJUST_ENABLED] ?: true,
            ),
            doubleTapJumpAheadEnabled = preferences[KEY_DOUBLE_TAP_JUMP_AHEAD_ENABLED] ?: true,
            progressFineScrubbingEnabled = preferences[KEY_PROGRESS_FINE_SCRUBBING_ENABLED] ?: true,
            progressSnapAndOriginCancelEnabled = preferences[KEY_PROGRESS_SNAP_AND_ORIGIN_CANCEL_ENABLED] ?: true,
            progressRelativeDragEnabled = preferences[KEY_PROGRESS_RELATIVE_DRAG_ENABLED] ?: false,
            fullscreenSwipeUpMoreEnabled = preferences[KEY_FULLSCREEN_SWIPE_UP_MORE_ENABLED] ?: true,
            endScreenNextPromptMode = resolveEndScreenNextPromptMode(
                storedModeValue = preferences[KEY_END_SCREEN_NEXT_PROMPT_MODE],
                legacyNextWatchHintEnabled = preferences[KEY_NEXT_WATCH_HINT_ENABLED],
                legacyEndScreenCountdownEnabled = preferences[KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED],
            ),
            endScreenNextCountdownEnabled = shouldShowBottomRightEndScreenCountdown(
                resolveEndScreenNextPromptMode(
                    storedModeValue = preferences[KEY_END_SCREEN_NEXT_PROMPT_MODE],
                    legacyNextWatchHintEnabled = preferences[KEY_NEXT_WATCH_HINT_ENABLED],
                    legacyEndScreenCountdownEnabled = preferences[KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED],
                )
            ),
            pinchZoomSnapAndBadgeEnabled = preferences[KEY_PINCH_ZOOM_SNAP_AND_BADGE_ENABLED] ?: true,
            twoFingerChapterSkipEnabled = preferences[KEY_TWO_FINGER_CHAPTER_SKIP_ENABLED] ?: true,
            portraitSwipeDownMinimizeEnabled = preferences[KEY_PORTRAIT_SWIPE_DOWN_MINIMIZE_ENABLED] ?: true
        )
    }

    fun getPlayerInteractionSettings(context: Context): Flow<PlayerInteractionSettings> =
        context.settingsDataStore.data
            .map(::mapPlayerInteractionSettingsFromPreferences)
            .distinctUntilChanged()

    fun getPlayerControlVisibilitySettings(
        context: Context
    ): Flow<PlayerControlVisibilitySettings> = context.settingsDataStore.data
        .map { preferences ->
            PlayerControlVisibilitySettings(
                showCastButton = preferences[KEY_SHOW_PLAYER_CAST_BUTTON] ?: true,
                showFollowButton = preferences[KEY_SHOW_VIDEO_FOLLOW_BUTTON] ?: true,
                compactPlayerChrome = preferences[KEY_COMPACT_PLAYER_CHROME] ?: false
            )
        }
        .distinctUntilChanged()

    suspend fun setShowPlayerCastButton(context: Context, visible: Boolean) {
        context.settingsDataStore.edit { it[KEY_SHOW_PLAYER_CAST_BUTTON] = visible }
    }

    suspend fun setShowVideoFollowButton(context: Context, visible: Boolean) {
        context.settingsDataStore.edit { it[KEY_SHOW_VIDEO_FOLLOW_BUTTON] = visible }
    }

    suspend fun setCompactPlayerChrome(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_COMPACT_PLAYER_CHROME] = enabled }
    }


    fun getPlayerProgressPlacement(context: Context): Flow<PlayerProgressPlacement> =
        context.settingsDataStore.data.map { preferences ->
            PlayerProgressPlacement.fromValue(
                preferences[KEY_PLAYER_PROGRESS_PLACEMENT]
                    ?: PlayerProgressPlacement.ABOVE_CONTROLS.value
            )
        }.distinctUntilChanged()

    suspend fun setPlayerProgressPlacement(
        context: Context,
        placement: PlayerProgressPlacement
    ) {
        context.settingsDataStore.edit { it[KEY_PLAYER_PROGRESS_PLACEMENT] = placement.value }
    }

    // --- Auto Play on Enter (Click to Play) ---
    private val KEY_CLICK_TO_PLAY = booleanPreferencesKey("click_to_play")
    private val KEY_RESUME_PLAYBACK_PROMPT_ENABLED = booleanPreferencesKey("resume_playback_prompt_enabled")
    private val KEY_SPACE_PLAYED_VIDEO_LOCATE_PROMPT_ENABLED =
        booleanPreferencesKey("space_played_video_locate_prompt_enabled")
    private const val RESUME_PROMPT_CACHE_PREFS = "resume_prompt_cache"
    private const val CACHE_KEY_RESUME_PROMPT_ENABLED = "resume_prompt_enabled"
    private const val CACHE_KEY_RESUME_PROMPT_SHOWN = "resume_prompt_shown"
    private const val HI_RES_LONG_PRESS_HINT_CACHE_PREFS = "hi_res_long_press_hint_cache"
    private const val CACHE_KEY_HI_RES_LONG_PRESS_HINT_SHOWN = "hi_res_long_press_hint_shown"
    private const val LONG_PRESS_SPEED_LOCK_CACHE_PREFS = "long_press_speed_lock_cache"
    private const val CACHE_KEY_LONG_PRESS_SPEED_LOCK_ENABLED = "long_press_speed_lock_enabled"
    private const val CACHE_KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED =
        "long_press_speed_lock_feedback_enabled"
    private const val CACHE_KEY_LONG_PRESS_SPEED_LOCK_HINT_SHOWN = "long_press_speed_lock_hint_shown"
    private const val CACHE_KEY_LONG_PRESS_SPEED_HINT_CLOSE_ENABLED =
        "long_press_speed_hint_close_enabled"
    private const val CACHE_KEY_LONG_PRESS_SPEED_HINT_HIDDEN = "long_press_speed_hint_hidden"
    private const val CACHE_KEY_LONG_PRESS_SPEED_HINT_SCALE = "long_press_speed_hint_scale"
    private const val CACHE_KEY_LONG_PRESS_SPEED_HINT_ALPHA = "long_press_speed_hint_alpha"
    private const val VIDEO_PAGE_STATUS_BAR_CACHE_PREFS = "video_page_status_bar_cache"
    private const val CACHE_KEY_HIDE_VIDEO_PAGE_STATUS_BAR = "hide_video_page_status_bar"

    fun getClickToPlay(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_CLICK_TO_PLAY] ?: true }.distinctUntilChanged()

    suspend fun setClickToPlay(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_CLICK_TO_PLAY] = value }
        // Sync to SharedPreferences for synchronous access
        context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
            .edit().putBoolean("click_to_play_enabled", value).apply()
    }

    fun getClickToPlaySync(context: Context): Boolean {
        return context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
            .getBoolean("click_to_play_enabled", true)
    }

    fun getResumePlaybackPromptEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_RESUME_PLAYBACK_PROMPT_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setResumePlaybackPromptEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_RESUME_PLAYBACK_PROMPT_ENABLED] = value
        }
        context.getSharedPreferences(RESUME_PROMPT_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_RESUME_PROMPT_ENABLED, value)
            .apply()
    }

    fun getResumePlaybackPromptEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences(RESUME_PROMPT_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_RESUME_PROMPT_ENABLED, true)
    }

    fun getSpacePlayedVideoLocatePromptEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_SPACE_PLAYED_VIDEO_LOCATE_PROMPT_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setSpacePlayedVideoLocatePromptEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SPACE_PLAYED_VIDEO_LOCATE_PROMPT_ENABLED] = enabled
        }
    }

    fun hasResumePlaybackPromptShown(context: Context, promptKey: String): Boolean {
        if (promptKey.isBlank()) return false
        val shownSet = context.getSharedPreferences(RESUME_PROMPT_CACHE_PREFS, Context.MODE_PRIVATE)
            .getStringSet(CACHE_KEY_RESUME_PROMPT_SHOWN, emptySet())
            .orEmpty()
        return shownSet.contains(promptKey)
    }

    fun markResumePlaybackPromptShown(context: Context, promptKey: String) {
        if (promptKey.isBlank()) return
        val prefs = context.getSharedPreferences(RESUME_PROMPT_CACHE_PREFS, Context.MODE_PRIVATE)
        val shownSet = prefs.getStringSet(CACHE_KEY_RESUME_PROMPT_SHOWN, emptySet())
            .orEmpty()
            .toMutableSet()
        if (shownSet.contains(promptKey)) return
        if (shownSet.size >= 500) {
            shownSet.clear()
        }
        shownSet.add(promptKey)
        prefs.edit()
            .putStringSet(CACHE_KEY_RESUME_PROMPT_SHOWN, shownSet)
            .apply()
    }

    // --- Auto Play Next ---
    private val KEY_RESILIENT_VIDEO_BUFFER = booleanPreferencesKey("resilient_video_buffer")
    private const val CACHE_KEY_RESILIENT_VIDEO_BUFFER = "resilient_video_buffer"

    fun getResilientVideoBuffer(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { it[KEY_RESILIENT_VIDEO_BUFFER] ?: false }
        .distinctUntilChanged()
        .onEach { enabled ->
            val prefs = context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
            if (prefs.getBoolean(CACHE_KEY_RESILIENT_VIDEO_BUFFER, !enabled) != enabled) {
                prefs.edit().putBoolean(CACHE_KEY_RESILIENT_VIDEO_BUFFER, enabled).apply()
            }
        }

    suspend fun setResilientVideoBuffer(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_RESILIENT_VIDEO_BUFFER] = enabled }
        context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
            .edit().putBoolean(CACHE_KEY_RESILIENT_VIDEO_BUFFER, enabled).apply()
    }

    fun getResilientVideoBufferSync(context: Context): Boolean =
        context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_RESILIENT_VIDEO_BUFFER, false)

    private val KEY_WEAK_NETWORK_DEGRADE_PROMPT_ENABLED =
        booleanPreferencesKey("weak_network_degrade_prompt_enabled")
    private val KEY_WEAK_NETWORK_PROMPT_STRICTNESS =
        intPreferencesKey("weak_network_prompt_strictness")
    private val KEY_WEAK_NETWORK_PROMPT_CONSECUTIVE_NEGATIVE =
        intPreferencesKey("weak_network_prompt_consecutive_negative")
    private val KEY_WEAK_NETWORK_PROMPT_ACCEPTED_COUNT =
        intPreferencesKey("weak_network_prompt_accepted_count")
    private val KEY_WEAK_NETWORK_PROMPT_DISMISSED_COUNT =
        intPreferencesKey("weak_network_prompt_dismissed_count")
    private val KEY_WEAK_NETWORK_PROMPT_IGNORED_COUNT =
        intPreferencesKey("weak_network_prompt_ignored_count")
    private val KEY_WEAK_NETWORK_PROMPT_COOLDOWN_UNTIL =
        longPreferencesKey("weak_network_prompt_cooldown_until")
    private val KEY_WEAK_NETWORK_PROMPT_MOBILE_STRICTNESS =
        intPreferencesKey("weak_network_prompt_mobile_strictness")
    private val KEY_WEAK_NETWORK_PROMPT_MOBILE_CONSECUTIVE_NEGATIVE =
        intPreferencesKey("weak_network_prompt_mobile_consecutive_negative")
    private val KEY_WEAK_NETWORK_PROMPT_MOBILE_ACCEPTED_COUNT =
        intPreferencesKey("weak_network_prompt_mobile_accepted_count")
    private val KEY_WEAK_NETWORK_PROMPT_MOBILE_DISMISSED_COUNT =
        intPreferencesKey("weak_network_prompt_mobile_dismissed_count")
    private val KEY_WEAK_NETWORK_PROMPT_MOBILE_IGNORED_COUNT =
        intPreferencesKey("weak_network_prompt_mobile_ignored_count")
    private val KEY_WEAK_NETWORK_PROMPT_MOBILE_COOLDOWN_UNTIL =
        longPreferencesKey("weak_network_prompt_mobile_cooldown_until")

    fun getWeakNetworkDegradePromptEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { it[KEY_WEAK_NETWORK_DEGRADE_PROMPT_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setWeakNetworkDegradePromptEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_WEAK_NETWORK_DEGRADE_PROMPT_ENABLED] = enabled
            if (enabled) {
                prefs[KEY_WEAK_NETWORK_PROMPT_COOLDOWN_UNTIL] = 0L
                prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_COOLDOWN_UNTIL] = 0L
            }
        }
    }

    internal fun getWeakNetworkAdaptiveLearningState(
        context: Context,
    ): Flow<com.android.purebilibili.feature.video.ui.overlay.WeakNetworkAdaptiveState> =
        context.settingsDataStore.data.map { prefs ->
            com.android.purebilibili.feature.video.ui.overlay.WeakNetworkAdaptiveState(
                wifi = com.android.purebilibili.feature.video.ui.overlay.WeakNetworkLearningState(
                    strictnessScore = prefs[KEY_WEAK_NETWORK_PROMPT_STRICTNESS] ?: 0,
                    consecutiveNegativeCount = prefs[KEY_WEAK_NETWORK_PROMPT_CONSECUTIVE_NEGATIVE] ?: 0,
                    acceptedCount = prefs[KEY_WEAK_NETWORK_PROMPT_ACCEPTED_COUNT] ?: 0,
                    dismissedCount = prefs[KEY_WEAK_NETWORK_PROMPT_DISMISSED_COUNT] ?: 0,
                    ignoredCount = prefs[KEY_WEAK_NETWORK_PROMPT_IGNORED_COUNT] ?: 0,
                    cooldownUntilEpochMs = prefs[KEY_WEAK_NETWORK_PROMPT_COOLDOWN_UNTIL] ?: 0L,
                ),
                cellular = com.android.purebilibili.feature.video.ui.overlay.WeakNetworkLearningState(
                    strictnessScore = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_STRICTNESS] ?: 0,
                    consecutiveNegativeCount = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_CONSECUTIVE_NEGATIVE] ?: 0,
                    acceptedCount = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_ACCEPTED_COUNT] ?: 0,
                    dismissedCount = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_DISMISSED_COUNT] ?: 0,
                    ignoredCount = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_IGNORED_COUNT] ?: 0,
                    cooldownUntilEpochMs = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_COOLDOWN_UNTIL] ?: 0L,
                ),
            )
        }.distinctUntilChanged()

    internal suspend fun recordWeakNetworkPromptOutcome(
        context: Context,
        bucket: com.android.purebilibili.feature.video.ui.overlay.WeakNetworkBucket,
        outcome: com.android.purebilibili.feature.video.ui.overlay.WeakNetworkPromptOutcome,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) {
        context.settingsDataStore.edit { prefs ->
            when (bucket) {
                com.android.purebilibili.feature.video.ui.overlay.WeakNetworkBucket.WIFI -> {
                    val current = com.android.purebilibili.feature.video.ui.overlay.WeakNetworkLearningState(
                        strictnessScore = prefs[KEY_WEAK_NETWORK_PROMPT_STRICTNESS] ?: 0,
                        consecutiveNegativeCount = prefs[KEY_WEAK_NETWORK_PROMPT_CONSECUTIVE_NEGATIVE] ?: 0,
                        acceptedCount = prefs[KEY_WEAK_NETWORK_PROMPT_ACCEPTED_COUNT] ?: 0,
                        dismissedCount = prefs[KEY_WEAK_NETWORK_PROMPT_DISMISSED_COUNT] ?: 0,
                        ignoredCount = prefs[KEY_WEAK_NETWORK_PROMPT_IGNORED_COUNT] ?: 0,
                        cooldownUntilEpochMs = prefs[KEY_WEAK_NETWORK_PROMPT_COOLDOWN_UNTIL] ?: 0L,
                    )
                    val updated = com.android.purebilibili.feature.video.ui.overlay.recordWeakNetworkPromptOutcome(
                        state = current,
                        outcome = outcome,
                        nowEpochMs = nowEpochMs,
                    )
                    prefs[KEY_WEAK_NETWORK_PROMPT_STRICTNESS] = updated.strictnessScore
                    prefs[KEY_WEAK_NETWORK_PROMPT_CONSECUTIVE_NEGATIVE] = updated.consecutiveNegativeCount
                    prefs[KEY_WEAK_NETWORK_PROMPT_ACCEPTED_COUNT] = updated.acceptedCount
                    prefs[KEY_WEAK_NETWORK_PROMPT_DISMISSED_COUNT] = updated.dismissedCount
                    prefs[KEY_WEAK_NETWORK_PROMPT_IGNORED_COUNT] = updated.ignoredCount
                    prefs[KEY_WEAK_NETWORK_PROMPT_COOLDOWN_UNTIL] = updated.cooldownUntilEpochMs
                }

                com.android.purebilibili.feature.video.ui.overlay.WeakNetworkBucket.CELLULAR -> {
                    val current = com.android.purebilibili.feature.video.ui.overlay.WeakNetworkLearningState(
                        strictnessScore = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_STRICTNESS] ?: 0,
                        consecutiveNegativeCount = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_CONSECUTIVE_NEGATIVE] ?: 0,
                        acceptedCount = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_ACCEPTED_COUNT] ?: 0,
                        dismissedCount = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_DISMISSED_COUNT] ?: 0,
                        ignoredCount = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_IGNORED_COUNT] ?: 0,
                        cooldownUntilEpochMs = prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_COOLDOWN_UNTIL] ?: 0L,
                    )
                    val updated = com.android.purebilibili.feature.video.ui.overlay.recordWeakNetworkPromptOutcome(
                        state = current,
                        outcome = outcome,
                        nowEpochMs = nowEpochMs,
                    )
                    prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_STRICTNESS] = updated.strictnessScore
                    prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_CONSECUTIVE_NEGATIVE] = updated.consecutiveNegativeCount
                    prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_ACCEPTED_COUNT] = updated.acceptedCount
                    prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_DISMISSED_COUNT] = updated.dismissedCount
                    prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_IGNORED_COUNT] = updated.ignoredCount
                    prefs[KEY_WEAK_NETWORK_PROMPT_MOBILE_COOLDOWN_UNTIL] = updated.cooldownUntilEpochMs
                }
            }
        }
    }

    suspend fun resetWeakNetworkPromptLearning(context: Context) {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_STRICTNESS)
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_CONSECUTIVE_NEGATIVE)
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_ACCEPTED_COUNT)
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_DISMISSED_COUNT)
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_IGNORED_COUNT)
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_COOLDOWN_UNTIL)
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_MOBILE_STRICTNESS)
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_MOBILE_CONSECUTIVE_NEGATIVE)
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_MOBILE_ACCEPTED_COUNT)
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_MOBILE_DISMISSED_COUNT)
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_MOBILE_IGNORED_COUNT)
            prefs.remove(KEY_WEAK_NETWORK_PROMPT_MOBILE_COOLDOWN_UNTIL)
        }
    }

    private val KEY_EXTERNAL_PLAYLIST_AUTO_CONTINUE =
        booleanPreferencesKey("external_playlist_auto_continue")
    private const val CACHE_KEY_EXTERNAL_PLAYLIST_AUTO_CONTINUE = "external_playlist_auto_continue"
    private val KEY_SPACE_COLLECTION_CONTINUE_TO_UPLOADS =
        booleanPreferencesKey("space_collection_continue_to_uploads")
    private const val CACHE_KEY_SPACE_COLLECTION_CONTINUE_TO_UPLOADS =
        "space_collection_continue_to_uploads"
    private const val CACHE_KEY_PLAYBACK_COMPLETION_BEHAVIOR = "playback_completion_behavior"

    @Volatile
    private var playbackCompletionBehaviorMemoryCache: Int? = null

    fun getShowDetailRelatedVideos(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SHOW_DETAIL_RELATED_VIDEOS] ?: true }.distinctUntilChanged()

    suspend fun setShowDetailRelatedVideos(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_SHOW_DETAIL_RELATED_VIDEOS] = enabled }
    }

    fun getEndScreenNextPromptMode(context: Context): Flow<EndScreenNextPromptMode> =
        context.settingsDataStore.data
            .map { preferences ->
                resolveEndScreenNextPromptMode(
                    storedModeValue = preferences[KEY_END_SCREEN_NEXT_PROMPT_MODE],
                    legacyNextWatchHintEnabled = preferences[KEY_NEXT_WATCH_HINT_ENABLED],
                    legacyEndScreenCountdownEnabled = preferences[KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED],
                )
            }
            .distinctUntilChanged()

    suspend fun setEndScreenNextPromptMode(context: Context, mode: EndScreenNextPromptMode) {
        val legacyFlags = resolveLegacyEndScreenPromptFlags(mode)
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_END_SCREEN_NEXT_PROMPT_MODE] = mode.value
            preferences[KEY_NEXT_WATCH_HINT_ENABLED] = legacyFlags.nextWatchHintEnabled
            preferences[KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED] = legacyFlags.endScreenNextCountdownEnabled
        }
    }

    fun getNextWatchHintEnabled(context: Context): Flow<Boolean> =
        getEndScreenNextPromptMode(context)
            .map { shouldShowTopRightNextWatchOverlay(it, fallbackFromCountdown = false) }
            .distinctUntilChanged()

    suspend fun setNextWatchHintEnabled(context: Context, enabled: Boolean) {
        setEndScreenNextPromptMode(
            context = context,
            mode = if (enabled) EndScreenNextPromptMode.TOP_RIGHT_HINT else EndScreenNextPromptMode.OFF,
        )
    }

    fun getCompletionKeepsakePromptEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_COMPLETION_KEEPSAKE_PROMPT_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun isCompletionKeepsakePromptEnabled(context: Context): Boolean =
        getCompletionKeepsakePromptEnabled(context).first()

    suspend fun setCompletionKeepsakePromptEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMPLETION_KEEPSAKE_PROMPT_ENABLED] = enabled
        }
    }

    fun getAutoPlay(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_AUTO_PLAY] ?: true }.distinctUntilChanged()

    suspend fun setAutoPlay(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_AUTO_PLAY] = value }
        // 🔧 [修复] 同步到 SharedPreferences，供同步读取使用
        context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
            .edit().putBoolean("auto_play_enabled", value).apply()
    }
    
    // 🔧 [修复] 同步读取自动播放设置（用于 VideoPlaybackViewModel）
    fun getAutoPlaySync(context: Context): Boolean {
        return context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
            .getBoolean("auto_play_enabled", true)  // 默认开启
    }

    fun getExternalPlaylistAutoContinue(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_EXTERNAL_PLAYLIST_AUTO_CONTINUE] ?: true }.distinctUntilChanged()

    suspend fun setExternalPlaylistAutoContinue(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_EXTERNAL_PLAYLIST_AUTO_CONTINUE] = value
        }
        context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_EXTERNAL_PLAYLIST_AUTO_CONTINUE, value)
            .apply()
    }

    fun getExternalPlaylistAutoContinueSync(context: Context): Boolean {
        return context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_EXTERNAL_PLAYLIST_AUTO_CONTINUE, true)
    }

    fun getSpaceCollectionContinueToUploads(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SPACE_COLLECTION_CONTINUE_TO_UPLOADS] ?: false }.distinctUntilChanged()

    suspend fun setSpaceCollectionContinueToUploads(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SPACE_COLLECTION_CONTINUE_TO_UPLOADS] = value
        }
        context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_SPACE_COLLECTION_CONTINUE_TO_UPLOADS, value)
            .apply()
    }

    fun getSpaceCollectionContinueToUploadsSync(context: Context): Boolean {
        return context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_SPACE_COLLECTION_CONTINUE_TO_UPLOADS, false)
    }

    fun getPlaybackCompletionBehavior(context: Context): Flow<PlaybackCompletionBehavior> =
        context.settingsDataStore.data
            .map { preferences ->
                val value = preferences[KEY_PLAYBACK_COMPLETION_BEHAVIOR]
                    ?: PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC.value
                PlaybackCompletionBehavior.fromValue(value)
            }
            .distinctUntilChanged()
            .onEach { behavior ->
                // Flow（UI）与 Sync（播完回调）对齐：缓存 + 回写 SP，修复「界面顺序播放、实际单循」.
                rememberPlaybackCompletionBehavior(behavior)
                healPlaybackCompletionSharedPreferences(context, behavior)
            }

    suspend fun setPlaybackCompletionBehavior(
        context: Context,
        behavior: PlaybackCompletionBehavior
    ) {
        rememberPlaybackCompletionBehavior(behavior)
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PLAYBACK_COMPLETION_BEHAVIOR] = behavior.value
        }
        healPlaybackCompletionSharedPreferences(context, behavior)
    }

    fun getPlaybackCompletionBehaviorSync(context: Context): PlaybackCompletionBehavior {
        val prefs = context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
        val sharedPreferencesValue = if (prefs.contains(CACHE_KEY_PLAYBACK_COMPLETION_BEHAVIOR)) {
            prefs.getInt(
                CACHE_KEY_PLAYBACK_COMPLETION_BEHAVIOR,
                PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC.value
            )
        } else {
            null
        }
        return resolvePlaybackCompletionBehaviorSyncSource(
            memoryCacheValue = playbackCompletionBehaviorMemoryCache,
            sharedPreferencesValue = sharedPreferencesValue,
        )
    }

    private fun rememberPlaybackCompletionBehavior(behavior: PlaybackCompletionBehavior) {
        playbackCompletionBehaviorMemoryCache = behavior.value
    }

    private fun healPlaybackCompletionSharedPreferences(
        context: Context,
        behavior: PlaybackCompletionBehavior,
    ) {
        val prefs = context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE)
        val current = if (prefs.contains(CACHE_KEY_PLAYBACK_COMPLETION_BEHAVIOR)) {
            prefs.getInt(
                CACHE_KEY_PLAYBACK_COMPLETION_BEHAVIOR,
                PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC.value
            )
        } else {
            null
        }
        if (!shouldHealPlaybackCompletionSharedPreferences(behavior.value, current)) {
            return
        }
        prefs.edit()
            .putInt(CACHE_KEY_PLAYBACK_COMPLETION_BEHAVIOR, behavior.value)
            .apply()
    }

    // --- HW Decode ---
    fun getHwDecode(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HW_DECODE] ?: true }.distinctUntilChanged()

    suspend fun setHwDecode(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_HW_DECODE] = value }
        // 同步播放器创建路径的内存/SharedPreferences 缓存，避免切换后仍按旧解码设置建播放器。
        PlayerSettingsCache.setHwDecodeEnabled(context, value)
    }

    internal fun mapAppThemeSettingsFromPreferences(preferences: Preferences): AppThemeSettings {
        val rawDpiOverride = preferences[KEY_APP_DPI_OVERRIDE_PERCENT] ?: 0
        val defaultRoleOverrides = ThemeRoleOverrides()
        // 两值运行时模型：优先新键；缺失时回退旧键解析并归一化。
        // 新用户缺失主题键默认 Material 3；历史/非法组合由迁移表兼容为 MIUIX。
        val uiStyle = resolveThemeSelectionFromPreferences(
            preferences,
            KEY_UI_PRESET,
            KEY_ANDROID_NATIVE_VARIANT
        )
        return AppThemeSettings(
            uiStyle = uiStyle,
            themeMode = resolveThemeModePreference(
                preferences[KEY_THEME_MODE] ?: AppThemeMode.FOLLOW_SYSTEM.value
            ),
            darkThemeSchedule = normalizeDarkThemeSchedule(
                DarkThemeSchedule(
                    enabled = preferences[KEY_DARK_SCHEDULE_ENABLED] ?: false,
                    startMinute = preferences[KEY_DARK_SCHEDULE_START] ?: 22 * 60,
                    endMinute = preferences[KEY_DARK_SCHEDULE_END] ?: 7 * 60,
                ),
            ),
            darkThemeStyle = resolveDarkThemeStylePreference(
                darkThemeStyleValue = preferences[KEY_DARK_THEME_STYLE],
                legacyThemeModeValue = preferences[KEY_THEME_MODE]
            ),
            appLanguage = resolveAppLanguagePreference(preferences[KEY_APP_LANGUAGE]),
            md3ColorSource = resolveMd3ColorSourcePreference(
                sourceValue = preferences[KEY_MD3_COLOR_SOURCE],
                legacyDynamicColorEnabled = preferences[KEY_DYNAMIC_COLOR]
            ),
            md3CustomColorHex = normalizeMd3CustomColorHex(preferences[KEY_MD3_CUSTOM_COLOR_HEX]),
            wallpaperPaletteOverrides = readWallpaperPaletteOverrides(preferences),
            themeRoleOverrides = ThemeRoleOverrides(
                enabled = preferences[KEY_THEME_ROLE_OVERRIDES_ENABLED] ?: false,
                light = ThemeModeRoleOverrides(
                    backgroundHex = normalizeMd3CustomColorHex(
                        preferences[KEY_THEME_LIGHT_BACKGROUND],
                        defaultRoleOverrides.light.backgroundHex
                    ),
                    primaryTextHex = normalizeMd3CustomColorHex(
                        preferences[KEY_THEME_LIGHT_PRIMARY_TEXT],
                        defaultRoleOverrides.light.primaryTextHex
                    ),
                    secondaryTextHex = normalizeMd3CustomColorHex(
                        preferences[KEY_THEME_LIGHT_SECONDARY_TEXT],
                        defaultRoleOverrides.light.secondaryTextHex
                    ),
                    controlAccentHex = normalizeMd3CustomColorHex(
                        preferences[KEY_THEME_LIGHT_CONTROL_ACCENT],
                        defaultRoleOverrides.light.controlAccentHex
                    )
                ),
                dark = ThemeModeRoleOverrides(
                    backgroundHex = normalizeMd3CustomColorHex(
                        preferences[KEY_THEME_DARK_BACKGROUND],
                        defaultRoleOverrides.dark.backgroundHex
                    ),
                    primaryTextHex = normalizeMd3CustomColorHex(
                        preferences[KEY_THEME_DARK_PRIMARY_TEXT],
                        defaultRoleOverrides.dark.primaryTextHex
                    ),
                    secondaryTextHex = normalizeMd3CustomColorHex(
                        preferences[KEY_THEME_DARK_SECONDARY_TEXT],
                        defaultRoleOverrides.dark.secondaryTextHex
                    ),
                    controlAccentHex = normalizeMd3CustomColorHex(
                        preferences[KEY_THEME_DARK_CONTROL_ACCENT],
                        defaultRoleOverrides.dark.controlAccentHex
                    )
                )
            ),
            seedPaletteStyle = SeedPaletteStyle.fromStored(preferences[KEY_SEED_PALETTE_STYLE]),
            colorStyle = resolvePaletteStylePreference(preferences[KEY_THEME_COLOR_STYLE]),
            colorSpec = resolveColorSpecPreference(preferences[KEY_THEME_COLOR_SPEC]),
            colorContrast = resolveColorContrastPreference(preferences[KEY_THEME_COLOR_CONTRAST]),
            themeColorIndex = normalizeThemeColorIndex(preferences[KEY_THEME_COLOR_INDEX] ?: 0),
            appFontSizePreset = AppFontSizePreset.fromValue(
                preferences[KEY_APP_FONT_SIZE_PRESET] ?: AppFontSizePreset.DEFAULT.value
            ),
            appFontWeightPreset = AppFontWeightPreset.fromValue(
                preferences[KEY_APP_FONT_WEIGHT] ?: AppFontWeightPreset.FOLLOW_THEME.value
            ),
            appFontFileName = preferences[KEY_APP_FONT_FILE_NAME].orEmpty(),
            appUiScalePreset = AppUiScalePreset.fromValue(
                preferences[KEY_APP_UI_SCALE_PRESET] ?: AppUiScalePreset.STANDARD.value
            ),
            appDpiOverridePercent = if (rawDpiOverride == 0) {
                0
            } else {
                rawDpiOverride.coerceIn(90, 115)
            },
            appGestureScreenshotEnabled = preferences[KEY_APP_GESTURE_SCREENSHOT_ENABLED] ?: false,
            appScreenshotGestureMode = AppScreenshotGestureMode.fromValue(
                preferences[KEY_APP_SCREENSHOT_GESTURE_MODE]
                    ?: AppScreenshotGestureMode.TOP_RIGHT_TWO_FINGER_LONG_PRESS.value
            ),
            appScreenshotCaptureMode = AppScreenshotCaptureMode.fromValue(
                preferences[KEY_APP_SCREENSHOT_CAPTURE_MODE]
                    ?: AppScreenshotCaptureMode.FULL_WINDOW.value
            ),
            appScreenshotWatermarkEnabled =
                preferences[KEY_APP_SCREENSHOT_WATERMARK_ENABLED] ?: false,
            globalScreenshotShareOverlayEnabled =
                preferences[KEY_GLOBAL_SCREENSHOT_SHARE_OVERLAY_ENABLED] ?: true,
            singleChoicePresentation = AppSingleChoicePresentation.fromStorageValue(
                preferences[KEY_SINGLE_CHOICE_PRESENTATION]
            ),
            appIconStyle = resolveAppIconStylePreference(preferences[KEY_APP_ICON_STYLE]),
            settingsIconGlyphs = SettingsIconGlyphs.fromStorageValue(preferences[KEY_SETTINGS_ICON_GLYPHS]),
            appLineIconColor = preferences[KEY_APP_LINE_ICON_COLOR],
            appListItemStyle = resolveAppListItemStylePreference(preferences[KEY_APP_LIST_ITEM_STYLE]),
            themeSwitchTransitionStyle = com.android.purebilibili.core.theme.ThemeSwitchTransitionStyle.fromStorageValue(
                preferences[KEY_THEME_SWITCH_TRANSITION_STYLE]
            )
        )
    }

    fun getAppThemeSettings(context: Context): Flow<AppThemeSettings> = flow {
        ensureThemeSelectionMigrated(context, KEY_UI_PRESET, KEY_ANDROID_NATIVE_VARIANT)
        emitAll(
            context.settingsDataStore.data
                .map(::mapAppThemeSettingsFromPreferences)
                .distinctUntilChanged()
        )
    }

    fun getCachedDarkThemeSchedule(context: Context): DarkThemeSchedule {
        val prefs = context.getSharedPreferences("theme_cache", Context.MODE_PRIVATE)
        return normalizeDarkThemeSchedule(
            DarkThemeSchedule(
                enabled = prefs.getBoolean("dark_theme_schedule_enabled", false),
                startMinute = prefs.getInt("dark_theme_schedule_start_minute", 22 * 60),
                endMinute = prefs.getInt("dark_theme_schedule_end_minute", 7 * 60),
            ),
        )
    }

    fun getInitialAppThemeSettings(context: Context): AppThemeSettings {
        return AppThemeSettings(
            appLanguage = getAppLanguageSync(context),
            darkThemeSchedule = getCachedDarkThemeSchedule(context),
            settingsIconGlyphs = SettingsIconGlyphs.fromStorageValue(
                context.getSharedPreferences("theme_cache", Context.MODE_PRIVATE)
                    .getString(KEY_SETTINGS_ICON_GLYPHS.name, null),
            ),
        )
    }

    fun getDarkThemeSchedule(context: Context): Flow<DarkThemeSchedule> =
        getAppThemeSettings(context).map { it.darkThemeSchedule }.distinctUntilChanged()

    suspend fun setDarkThemeSchedule(context: Context, schedule: DarkThemeSchedule) {
        require(schedule.startMinute in 0..1439 && schedule.endMinute in 0..1439)
        require(schedule.startMinute != schedule.endMinute)
        editSettingsAndCommitPrefs(
            context, "theme_cache",
            editSettings = {
                this[KEY_DARK_SCHEDULE_ENABLED] = schedule.enabled
                this[KEY_DARK_SCHEDULE_START] = schedule.startMinute
                this[KEY_DARK_SCHEDULE_END] = schedule.endMinute
            },
            editPrefs = {
                putBoolean("dark_theme_schedule_enabled", schedule.enabled)
                putInt("dark_theme_schedule_start_minute", schedule.startMinute)
                putInt("dark_theme_schedule_end_minute", schedule.endMinute)
            },
        )
    }

    // --- Theme Mode ---
    fun getThemeMode(context: Context): Flow<AppThemeMode> = context.settingsDataStore.data
        .map { preferences ->
            val modeInt = preferences[KEY_THEME_MODE] ?: AppThemeMode.FOLLOW_SYSTEM.value
            resolveThemeModePreference(modeInt)
        }.distinctUntilChanged()

    fun getAppLanguage(context: Context): Flow<AppLanguage> = context.settingsDataStore.data
        .map { preferences ->
            resolveAppLanguagePreference(preferences[KEY_APP_LANGUAGE])
        }.distinctUntilChanged()

    fun getDarkThemeStyle(context: Context): Flow<DarkThemeStyle> = context.settingsDataStore.data
        .map { preferences ->
            resolveDarkThemeStylePreference(
                darkThemeStyleValue = preferences[KEY_DARK_THEME_STYLE],
                legacyThemeModeValue = preferences[KEY_THEME_MODE]
            )
        }.distinctUntilChanged()

    suspend fun setThemeMode(context: Context, mode: AppThemeMode) {
        var resolvedDarkThemeStyle = DarkThemeStyle.DEFAULT
        val success = editSettingsAndCommitPrefs(
            context, "theme_cache",
            editSettings = {
                resolvedDarkThemeStyle = resolveDarkThemeStylePreference(
                    darkThemeStyleValue = this[KEY_DARK_THEME_STYLE],
                    legacyThemeModeValue = this[KEY_THEME_MODE]
                )
                if (this[KEY_DARK_THEME_STYLE] == null) {
                    this[KEY_DARK_THEME_STYLE] = resolvedDarkThemeStyle.value
                }
                this[KEY_THEME_MODE] = mode.value
            },
            editPrefs = {
                putInt("theme_mode", mode.value)
                putInt("dark_theme_style", resolvedDarkThemeStyle.value)
            }
        )
        com.android.purebilibili.core.util.Logger.d("SettingsManager", " Theme mode saved: ${mode.value} (${mode.label}), success=$success")
        
        //  同时应用到 AppCompatDelegate，使当前运行时生效
        val nightMode = when (mode) {
            AppThemeMode.FOLLOW_SYSTEM -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            AppThemeMode.LIGHT -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
            AppThemeMode.DARK -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
        }
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(nightMode)
    }

    suspend fun setAppLanguage(context: Context, appLanguage: AppLanguage) {
        editSettingsAndCommitPrefs(
            context, "theme_cache",
            editSettings = { this[KEY_APP_LANGUAGE] = appLanguage.value },
            editPrefs = { putInt("app_language", appLanguage.value) },
        )
    }

    suspend fun setAppIconStyle(context: Context, style: AppIconStyle) {
        editSettingsAndCommitPrefs(
            context, "theme_cache",
            editSettings = { this[KEY_APP_ICON_STYLE] = style.name },
            editPrefs = { putString("app_icon_style", style.name) },
        )
    }

    suspend fun setSettingsIconGlyphs(context: Context, glyphs: SettingsIconGlyphs) {
        editSettingsAndCommitPrefs(
            context, "theme_cache",
            editSettings = { this[KEY_SETTINGS_ICON_GLYPHS] = glyphs.name },
            editPrefs = { putString(KEY_SETTINGS_ICON_GLYPHS.name, glyphs.name) },
        )
    }

    fun getAppLineIconColor(context: Context): Flow<Int?> =
        context.settingsDataStore.data.map { it[KEY_APP_LINE_ICON_COLOR] }.distinctUntilChanged()

    suspend fun setAppLineIconColor(context: Context, color: Int?) {
        context.settingsDataStore.edit {
            if (color == null) it.remove(KEY_APP_LINE_ICON_COLOR)
            else it[KEY_APP_LINE_ICON_COLOR] = color
        }
    }

    suspend fun setAppListItemStyle(context: Context, style: AppListItemStyle) {
        editSettingsAndCommitPrefs(
            context, "theme_cache",
            editSettings = { this[KEY_APP_LIST_ITEM_STYLE] = style.name },
            editPrefs = { putString("app_list_item_style", style.name) },
        )
    }

    suspend fun setSingleChoicePresentation(
        context: Context,
        presentation: AppSingleChoicePresentation,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SINGLE_CHOICE_PRESENTATION] = presentation.storageValue
        }
    }

    fun getAppLanguageSync(context: Context): AppLanguage {
        val rawValue = context.getSharedPreferences("theme_cache", Context.MODE_PRIVATE)
            .getInt("app_language", AppLanguage.FOLLOW_SYSTEM.value)
        return resolveAppLanguagePreference(rawValue)
    }

    fun getAppIconStyle(context: Context): Flow<AppIconStyle> =
        context.settingsDataStore.data.map { preferences ->
            resolveAppIconStylePreference(preferences[KEY_APP_ICON_STYLE])
        }.distinctUntilChanged()

    fun getAppListItemStyle(context: Context): Flow<AppListItemStyle> =
        context.settingsDataStore.data.map { preferences ->
            resolveAppListItemStylePreference(preferences[KEY_APP_LIST_ITEM_STYLE])
        }.distinctUntilChanged()

    fun getSingleChoicePresentation(context: Context): Flow<AppSingleChoicePresentation> =
        context.settingsDataStore.data.map { preferences ->
            AppSingleChoicePresentation.fromStorageValue(
                preferences[KEY_SINGLE_CHOICE_PRESENTATION]
            )
        }.distinctUntilChanged()

    suspend fun setDarkThemeStyle(context: Context, style: DarkThemeStyle) {
        val success = editSettingsAndCommitPrefs(
            context, "theme_cache",
            editSettings = { this[KEY_DARK_THEME_STYLE] = style.value },
            editPrefs = { putInt("dark_theme_style", style.value) },
        )
        com.android.purebilibili.core.util.Logger.d(
            "SettingsManager",
            " Dark theme style saved: ${style.value} (${style.label}), success=$success"
        )
    }

    fun getUiStyle(context: Context): Flow<AppUiStyle> = flow {
        ensureThemeSelectionMigrated(context, KEY_UI_PRESET, KEY_ANDROID_NATIVE_VARIANT)
        emitAll(
            context.settingsDataStore.data
                .map { preferences ->
                    resolveThemeSelectionFromPreferences(
                        preferences,
                        KEY_UI_PRESET,
                        KEY_ANDROID_NATIVE_VARIANT
                    )
                }
                .distinctUntilChanged()
        )
    }

    suspend fun setUiStyle(context: Context, uiStyle: AppUiStyle) {
        // 只写新稳定键，不再双写旧键；两值模型不存在非法运行时值。
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_THEME_SELECTION] = uiStyle.name
            preferences.remove(KEY_UI_PRESET)
            preferences.remove(KEY_ANDROID_NATIVE_VARIANT)
        }
    }

    /** 单事务原子切换主题底座与液态玻璃状态，避免两次写入导致中间态闪烁。 */
    suspend fun setThemePresentation(
        context: Context,
        uiStyle: AppUiStyle,
        liquidGlassEnabled: Boolean,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_THEME_SELECTION] = uiStyle.name
            preferences.remove(KEY_UI_PRESET)
            preferences.remove(KEY_ANDROID_NATIVE_VARIANT)
            preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED] = liquidGlassEnabled
            if (liquidGlassEnabled) {
                preferences[KEY_BOTTOM_BAR_BLUR_ENABLED] = false
                preferences[KEY_HEADER_BLUR_ENABLED] = false
                preferences[KEY_HOME_HEADER_BLUR_MODE] = HomeHeaderBlurMode.ALWAYS_OFF.value
            }
        }
    }

    fun getThemeSwitchTransitionStyle(
        context: Context,
    ): Flow<com.android.purebilibili.core.theme.ThemeSwitchTransitionStyle> =
        context.settingsDataStore.data
            .map { preferences ->
                com.android.purebilibili.core.theme.ThemeSwitchTransitionStyle.fromStorageValue(
                    preferences[KEY_THEME_SWITCH_TRANSITION_STYLE]
                )
            }
            .distinctUntilChanged()

    suspend fun setThemeSwitchTransitionStyle(
        context: Context,
        style: com.android.purebilibili.core.theme.ThemeSwitchTransitionStyle,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_THEME_SWITCH_TRANSITION_STYLE] = style.storageValue
        }
    }

    // --- Dynamic Color ---
    fun getDynamicColor(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            resolveMd3ColorSourcePreference(
                sourceValue = preferences[KEY_MD3_COLOR_SOURCE],
                legacyDynamicColorEnabled = preferences[KEY_DYNAMIC_COLOR]
            ) != Md3ColorSource.CUSTOM
        }.distinctUntilChanged()

    suspend fun setDynamicColor(context: Context, value: Boolean) {
        setMd3ColorSource(
            context = context,
            source = if (value) Md3ColorSource.FOLLOW_WALLPAPER else Md3ColorSource.CUSTOM
        )
    }

    fun getMd3ColorSource(context: Context): Flow<Md3ColorSource> = context.settingsDataStore.data
        .map { preferences ->
            resolveMd3ColorSourcePreference(
                sourceValue = preferences[KEY_MD3_COLOR_SOURCE],
                legacyDynamicColorEnabled = preferences[KEY_DYNAMIC_COLOR]
            )
        }.distinctUntilChanged()

    /** All color selection entrances commit source, seed and advanced control accents together. */
    internal fun updateMd3ColorSelection(
        preferences: MutablePreferences,
        source: Md3ColorSource,
        customHex: String? = null,
        presetIndex: Int? = null,
    ) {
        val normalizedIndex = presetIndex?.let(::normalizeThemeColorIndex)
        val selectedHex = if (normalizedIndex != null) {
            com.android.purebilibili.core.theme.formatMd3CustomColorHex(
                com.android.purebilibili.core.theme.ThemeColors[normalizedIndex]
            )
        } else customHex?.let { normalizeMd3CustomColorHex(it) }
        preferences[KEY_MD3_COLOR_SOURCE] = source.name
        preferences[KEY_DYNAMIC_COLOR] = source != Md3ColorSource.CUSTOM
        if (normalizedIndex != null) preferences[KEY_THEME_COLOR_INDEX] = normalizedIndex
        if (selectedHex != null) {
            preferences[KEY_MD3_CUSTOM_COLOR_HEX] = selectedHex
            if (preferences[KEY_THEME_ROLE_OVERRIDES_ENABLED] == true) {
                preferences[KEY_THEME_LIGHT_CONTROL_ACCENT] = selectedHex
                preferences[KEY_THEME_DARK_CONTROL_ACCENT] = selectedHex
            }
        }
        // Wallpaper edits stay saved, but the endpoint resolver ignores them outside re-toning.
    }

    suspend fun setMd3ColorSource(context: Context, source: Md3ColorSource) = context.settingsDataStore.edit { preferences ->
        updateMd3ColorSelection(preferences, source)
    }

    fun getMd3CustomColorHex(context: Context): Flow<String> = context.settingsDataStore.data.map {
        normalizeMd3CustomColorHex(it[KEY_MD3_CUSTOM_COLOR_HEX])
    }.distinctUntilChanged()

    suspend fun setMd3CustomColorHex(context: Context, hex: String) = context.settingsDataStore.edit { preferences ->
        updateMd3ColorSelection(preferences, Md3ColorSource.CUSTOM, customHex = hex)
    }

    suspend fun applyMd3CustomColor(context: Context, hex: String) = setMd3CustomColorHex(context, hex)

    fun getWallpaperPaletteOverrides(context: Context): Flow<WallpaperPaletteOverrides> =
        context.settingsDataStore.data.map(::readWallpaperPaletteOverrides)

    suspend fun setWallpaperPaletteColor(
        context: Context,
        darkTheme: Boolean,
        role: WallpaperPaletteRole,
        hex: String?,
    ) = context.settingsDataStore.edit { preferences ->
        val key = wallpaperPalettePreferenceKeys.getValue(darkTheme to role)
        if (hex == null) preferences.remove(key)
        else if (com.android.purebilibili.feature.settings.isValidMd3CustomColorHex(hex)) {
            preferences[key] = normalizeMd3CustomColorHex(hex)
        }
    }

    suspend fun resetWallpaperPaletteColors(context: Context, darkTheme: Boolean) =
        context.settingsDataStore.edit { preferences ->
            WallpaperPaletteRole.entries.forEach { role ->
                preferences.remove(wallpaperPalettePreferenceKeys.getValue(darkTheme to role))
            }
        }

    fun getThemeRoleOverrides(context: Context): Flow<ThemeRoleOverrides> =
        context.settingsDataStore.data.map { preferences ->
            mapAppThemeSettingsFromPreferences(preferences).themeRoleOverrides
        }.distinctUntilChanged()

    suspend fun setThemeRoleOverrides(context: Context, overrides: ThemeRoleOverrides) {
        val defaults = ThemeRoleOverrides()
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_THEME_ROLE_OVERRIDES_ENABLED] = overrides.enabled
            preferences[KEY_THEME_LIGHT_BACKGROUND] = normalizeMd3CustomColorHex(
                overrides.light.backgroundHex,
                defaults.light.backgroundHex
            )
            preferences[KEY_THEME_LIGHT_PRIMARY_TEXT] = normalizeMd3CustomColorHex(
                overrides.light.primaryTextHex,
                defaults.light.primaryTextHex
            )
            preferences[KEY_THEME_LIGHT_SECONDARY_TEXT] = normalizeMd3CustomColorHex(
                overrides.light.secondaryTextHex,
                defaults.light.secondaryTextHex
            )
            preferences[KEY_THEME_LIGHT_CONTROL_ACCENT] = normalizeMd3CustomColorHex(
                overrides.light.controlAccentHex,
                defaults.light.controlAccentHex
            )
            preferences[KEY_THEME_DARK_BACKGROUND] = normalizeMd3CustomColorHex(
                overrides.dark.backgroundHex,
                defaults.dark.backgroundHex
            )
            preferences[KEY_THEME_DARK_PRIMARY_TEXT] = normalizeMd3CustomColorHex(
                overrides.dark.primaryTextHex,
                defaults.dark.primaryTextHex
            )
            preferences[KEY_THEME_DARK_SECONDARY_TEXT] = normalizeMd3CustomColorHex(
                overrides.dark.secondaryTextHex,
                defaults.dark.secondaryTextHex
            )
            preferences[KEY_THEME_DARK_CONTROL_ACCENT] = normalizeMd3CustomColorHex(
                overrides.dark.controlAccentHex,
                defaults.dark.controlAccentHex
            )
        }
    }

    fun getSeedPaletteStyle(context: Context): Flow<SeedPaletteStyle> = context.settingsDataStore.data
        .map { preferences -> SeedPaletteStyle.fromStored(preferences[KEY_SEED_PALETTE_STYLE]) }
        .distinctUntilChanged()

    suspend fun setSeedPaletteStyle(context: Context, style: SeedPaletteStyle) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_SEED_PALETTE_STYLE] = style.name }
    }

    fun getThemeColorStyle(context: Context): Flow<PaletteStyle> = context.settingsDataStore.data
        .map { preferences -> resolvePaletteStylePreference(preferences[KEY_THEME_COLOR_STYLE]) }.distinctUntilChanged()

    suspend fun setThemeColorStyle(context: Context, style: PaletteStyle) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_THEME_COLOR_STYLE] = style.toString() }
    }

    /** Apply the invitation only after confirmation, in one transaction. Keep the user's
     * source, seed, advanced colors, contrast and glass preferences untouched. */
    internal suspend fun applyCmfUpdateTrial(context: Context, expected: AppThemeSettings): Boolean {
        var applied = false
        context.settingsDataStore.edit { preferences ->
            val current = mapAppThemeSettingsFromPreferences(preferences)
            // Recheck the preview snapshot, so another settings change cannot be overwritten.
            if (current != expected || current.uiStyle != AppUiStyle.MATERIAL3 ||
                current.md3ColorSource != Md3ColorSource.CUSTOM) return@edit
            preferences[KEY_SEED_PALETTE_STYLE] = SeedPaletteStyle.Standard.name
            preferences[KEY_THEME_COLOR_STYLE] = PaletteStyle.Cmf().toString()
            preferences[KEY_THEME_COLOR_SPEC] = ColorSpec.SpecVersion.SPEC_2026.name
            applied = true
        }
        return applied
    }

    fun getThemeColorSpec(context: Context): Flow<ColorSpec.SpecVersion> = context.settingsDataStore.data
        .map { preferences -> resolveColorSpecPreference(preferences[KEY_THEME_COLOR_SPEC]) }.distinctUntilChanged()

    suspend fun setThemeColorSpec(context: Context, spec: ColorSpec.SpecVersion) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_THEME_COLOR_SPEC] = spec.name }
    }

    fun getThemeColorContrast(context: Context): Flow<Contrast> = context.settingsDataStore.data
        .map { preferences -> resolveColorContrastPreference(preferences[KEY_THEME_COLOR_CONTRAST]) }.distinctUntilChanged()

    suspend fun setThemeColorContrast(context: Context, contrast: Contrast) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_THEME_COLOR_CONTRAST] = contrast.name }
    }

    fun getAppFontSizePreset(context: Context): Flow<AppFontSizePreset> = context.settingsDataStore.data
        .map { preferences ->
            AppFontSizePreset.fromValue(
                preferences[KEY_APP_FONT_SIZE_PRESET] ?: AppFontSizePreset.DEFAULT.value
            )
        }.distinctUntilChanged()

    suspend fun setAppFontSizePreset(context: Context, preset: AppFontSizePreset) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_FONT_SIZE_PRESET] = preset.value
        }
    }

    fun getAppFontWeightPreset(context: Context): Flow<AppFontWeightPreset> = context.settingsDataStore.data
        .map { preferences ->
            AppFontWeightPreset.fromValue(
                preferences[KEY_APP_FONT_WEIGHT] ?: AppFontWeightPreset.FOLLOW_THEME.value
            )
        }.distinctUntilChanged()

    suspend fun setAppFontWeightPreset(context: Context, preset: AppFontWeightPreset) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_FONT_WEIGHT] = preset.value
        }
    }

    fun getAppFontFileName(context: Context): Flow<String> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_APP_FONT_FILE_NAME].orEmpty() }.distinctUntilChanged()

    fun getAppFontDisplayName(context: Context): Flow<String> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_APP_FONT_DISPLAY_NAME].orEmpty() }.distinctUntilChanged()

    suspend fun setAppFontFile(
        context: Context,
        fileName: String,
        displayName: String
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_FONT_FILE_NAME] = fileName
            preferences[KEY_APP_FONT_DISPLAY_NAME] = displayName
        }
    }

    suspend fun clearAppFontFile(context: Context) {
        context.settingsDataStore.edit { preferences ->
            preferences.remove(KEY_APP_FONT_FILE_NAME)
            preferences.remove(KEY_APP_FONT_DISPLAY_NAME)
        }
    }

    fun getAppUiScalePreset(context: Context): Flow<AppUiScalePreset> = context.settingsDataStore.data
        .map { preferences ->
            AppUiScalePreset.fromValue(
                preferences[KEY_APP_UI_SCALE_PRESET] ?: AppUiScalePreset.STANDARD.value
            )
        }.distinctUntilChanged()

    suspend fun setAppUiScalePreset(context: Context, preset: AppUiScalePreset) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_UI_SCALE_PRESET] = preset.value
            preferences.remove(KEY_APP_DPI_OVERRIDE_PERCENT)
        }
    }

    fun getAppDpiOverridePercent(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            val rawValue = preferences[KEY_APP_DPI_OVERRIDE_PERCENT] ?: 0
            if (rawValue == 0) 0 else rawValue.coerceIn(90, 115)
        }.distinctUntilChanged()

    suspend fun setAppDpiOverridePercent(context: Context, percent: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_DPI_OVERRIDE_PERCENT] = if (percent == 0) 0 else percent.coerceIn(90, 115)
        }
    }

    /**
     * @deprecated 此设置已被 MiniPlayerMode 替代
     * 请使用 getMiniPlayerMode() 和 setMiniPlayerMode() 替代
     * - MiniPlayerMode.SYSTEM_PIP 相当于 bgPlay = true
     * - MiniPlayerMode.OFF 相当于 bgPlay = false
     */
    @Deprecated("Use getMiniPlayerMode() instead", ReplaceWith("getMiniPlayerMode(context)"))
    fun getBgPlay(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_BG_PLAY] ?: false }.distinctUntilChanged()

    @Deprecated("Use setMiniPlayerMode() instead", ReplaceWith("setMiniPlayerMode(context, mode)"))
    suspend fun setBgPlay(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_BG_PLAY] = value }
    }

    //  [新增] --- 触感反馈 ---
    fun getHapticFeedbackEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HAPTIC_FEEDBACK_ENABLED] ?: true }.distinctUntilChanged() // 默认开启
        .distinctUntilChanged()

    fun getHapticSettings(context: Context): Flow<com.android.purebilibili.core.ui.AppHapticSettings> =
        context.settingsDataStore.data.map {
            com.android.purebilibili.core.ui.AppHapticSettings(it[KEY_HAPTIC_SCENES_DISABLED] ?: 0)
        }.distinctUntilChanged()

    internal fun resolveHapticTexturePreference(rawValue: String?): com.android.purebilibili.core.ui.AppHapticTexture =
        com.android.purebilibili.core.ui.AppHapticTexture.entries.firstOrNull { it.name == rawValue }
            ?: com.android.purebilibili.core.ui.AppHapticTexture.CRISP_TIGHT

    fun getHapticTexture(context: Context): Flow<com.android.purebilibili.core.ui.AppHapticTexture> =
        context.settingsDataStore.data.map { preferences ->
            resolveHapticTexturePreference(preferences[KEY_HAPTIC_TEXTURE])
        }.distinctUntilChanged()

    suspend fun setHapticTexture(
        context: Context,
        texture: com.android.purebilibili.core.ui.AppHapticTexture,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HAPTIC_TEXTURE] = texture.name
        }
    }

    suspend fun setHapticSceneEnabled(context: Context, scene: com.android.purebilibili.core.ui.AppHapticScene, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            val current = com.android.purebilibili.core.ui.AppHapticSettings(preferences[KEY_HAPTIC_SCENES_DISABLED] ?: 0)
            preferences[KEY_HAPTIC_SCENES_DISABLED] = current.withEnabled(scene, enabled).disabledMask
        }
    }

    suspend fun setHapticFeedbackEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_HAPTIC_FEEDBACK_ENABLED] = value }
        // 同步到 SharedPreferences，供同步读取 (例如 modifier 中)
        context.getSharedPreferences("haptic_cache", Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", value).apply()
    }

    fun isHapticFeedbackEnabledSync(context: Context): Boolean {
        // 优先读取缓存
        return context.getSharedPreferences("haptic_cache", Context.MODE_PRIVATE)
            .getBoolean("enabled", true)
    }

    fun getGlobalTextTapCopyEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_GLOBAL_TEXT_TAP_COPY_ENABLED] ?: false }
        .distinctUntilChanged()

    suspend fun setGlobalTextTapCopyEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_GLOBAL_TEXT_TAP_COPY_ENABLED] = value
        }
    }

    /** 播放器信息返回上次观看的分P时，播放器内展示「上次看到第 N P」提示；镜像 SP 供同步读取。 */
    fun getShowContinuePartNoticeSync(context: Context): Boolean =
        context.getSharedPreferences("playback_notice_cache", Context.MODE_PRIVATE)
            .getBoolean("show_continue_part_notice", true)

    fun getShowContinuePartNotice(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SHOW_CONTINUE_PART_NOTICE] ?: true }.distinctUntilChanged()

    suspend fun setShowContinuePartNotice(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SHOW_CONTINUE_PART_NOTICE] = value
        }
        context.getSharedPreferences("playback_notice_cache", Context.MODE_PRIVATE)
            .edit().putBoolean("show_continue_part_notice", value).apply()
    }

    //  [新增] --- 手势灵敏度 (0.5 ~ 2.0, 默认 1.0) ---
    fun getGestureSensitivity(context: Context): Flow<Float> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_GESTURE_SENSITIVITY] ?: 1.0f }.distinctUntilChanged()

    suspend fun setGestureSensitivity(context: Context, value: Float) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_GESTURE_SENSITIVITY] = value.coerceIn(0.5f, 2.0f) 
        }
    }

    fun getSlideVolumeBrightnessEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SLIDE_VOLUME_BRIGHTNESS_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setSlideVolumeBrightnessEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SLIDE_VOLUME_BRIGHTNESS_ENABLED] = value
        }
    }

    fun getSetSystemBrightnessEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SET_SYSTEM_BRIGHTNESS] ?: false }.distinctUntilChanged()

    suspend fun setSetSystemBrightnessEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SET_SYSTEM_BRIGHTNESS] = value
        }
    }

    fun getPipNoDanmakuEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PIP_NO_DANMAKU] ?: false }.distinctUntilChanged()

    suspend fun setPipNoDanmakuEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PIP_NO_DANMAKU] = value
        }
    }

    //  [新增] --- 双击跳转秒数 ---
    fun getDoubleTapSeekEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_DOUBLE_TAP_SEEK_ENABLED] ?: false }.distinctUntilChanged() // 新用户默认关闭，已保存用户不受影响

    suspend fun setDoubleTapSeekEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_DOUBLE_TAP_SEEK_ENABLED] = value }
    }

    fun getSeekForwardSeconds(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SEEK_FORWARD_SECONDS] ?: 10 }.distinctUntilChanged()

    /** 分网络保存直播画质；已有的单份画质作为首次迁移值。 */
    fun getLivePreferredQuality(context: Context, isWifi: Boolean = true): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            preferences[if (isWifi) KEY_LIVE_WIFI_QUALITY else KEY_LIVE_MOBILE_QUALITY]
                ?: preferences[KEY_LIVE_QUALITY]?.takeIf { it > 0 }
                ?: if (isWifi) 10000 else 250
        }.distinctUntilChanged()

    fun getLiveSuperChatEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { it[KEY_LIVE_SUPER_CHAT_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setLiveSuperChatEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_LIVE_SUPER_CHAT_ENABLED] = enabled }
    }

    fun getLiveCdnHost(context: Context): Flow<String?> = context.settingsDataStore.data
        .map { it[KEY_LIVE_CDN_HOST] }.distinctUntilChanged()

    suspend fun setLiveCdnHost(context: Context, host: String?) {
        context.settingsDataStore.edit {
            if (host.isNullOrBlank()) it.remove(KEY_LIVE_CDN_HOST) else it[KEY_LIVE_CDN_HOST] = host
        }
    }

    fun getLivePreferredStream(context: Context): Flow<String?> = context.settingsDataStore.data
        .map { it[KEY_LIVE_PREFERRED_STREAM] }.distinctUntilChanged()

    suspend fun setLivePreferredStream(context: Context, value: String) {
        context.settingsDataStore.edit { it[KEY_LIVE_PREFERRED_STREAM] = value }
    }

    suspend fun setLivePreferredQuality(context: Context, qn: Int, isWifi: Boolean = true) {
        context.settingsDataStore.edit { preferences ->
            preferences[if (isWifi) KEY_LIVE_WIFI_QUALITY else KEY_LIVE_MOBILE_QUALITY] = qn
        }
    }

    suspend fun setSeekForwardSeconds(context: Context, seconds: Int) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_SEEK_FORWARD_SECONDS] = seconds.coerceIn(1, 60)
        }
    }

    fun getSeekBackwardSeconds(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SEEK_BACKWARD_SECONDS] ?: 10 }.distinctUntilChanged()

    suspend fun setSeekBackwardSeconds(context: Context, seconds: Int) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_SEEK_BACKWARD_SECONDS] = seconds.coerceIn(1, 60)
        }
    }

    fun getLongPressSpeed(context: Context): Flow<Float> =
        PlayerSettingsStore.getLongPressSpeed(context)

    suspend fun setLongPressSpeed(context: Context, speed: Float) {
        PlayerSettingsStore.setLongPressSpeed(context, speed)
    }

    fun getLongPressSpeedLockEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_LONG_PRESS_SPEED_LOCK_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setLongPressSpeedLockEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LONG_PRESS_SPEED_LOCK_ENABLED] = enabled
        }
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_LONG_PRESS_SPEED_LOCK_ENABLED, enabled)
            .apply()
    }

    fun getLongPressSpeedLockEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_LONG_PRESS_SPEED_LOCK_ENABLED, false)
    }

    fun getLongPressSpeedLockFeedbackEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setLongPressSpeedLockFeedbackEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED] = enabled
        }
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED, enabled)
            .apply()
    }

    fun getLongPressSpeedLockFeedbackEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED, true)
    }

    fun getLongPressSpeedLockHintShown(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_LONG_PRESS_SPEED_LOCK_HINT_SHOWN] ?: false }.distinctUntilChanged()

    suspend fun setLongPressSpeedLockHintShown(context: Context, shown: Boolean) {
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_LONG_PRESS_SPEED_LOCK_HINT_SHOWN, shown)
            .apply()
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LONG_PRESS_SPEED_LOCK_HINT_SHOWN] = shown
        }
    }

    fun getLongPressSpeedLockHintShownSync(context: Context): Boolean {
        return context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_LONG_PRESS_SPEED_LOCK_HINT_SHOWN, false)
    }

    /** 隐藏开关：是否在长按倍速浮层显示 ×。默认 false。不进入设置 UI。 */
    fun getLongPressSpeedHintCloseEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_LONG_PRESS_SPEED_HINT_CLOSE_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setLongPressSpeedHintCloseEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LONG_PRESS_SPEED_HINT_CLOSE_ENABLED] = enabled
        }
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_LONG_PRESS_SPEED_HINT_CLOSE_ENABLED, enabled)
            .apply()
    }

    fun getLongPressSpeedHintCloseEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_LONG_PRESS_SPEED_HINT_CLOSE_ENABLED, false)
    }

    fun getLongPressSpeedHintHidden(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_LONG_PRESS_SPEED_HINT_HIDDEN] ?: false }.distinctUntilChanged()

    suspend fun setLongPressSpeedHintHidden(context: Context, hidden: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LONG_PRESS_SPEED_HINT_HIDDEN] = hidden
        }
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_LONG_PRESS_SPEED_HINT_HIDDEN, hidden)
            .apply()
    }

    fun getLongPressSpeedHintHiddenSync(context: Context): Boolean =
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_LONG_PRESS_SPEED_HINT_HIDDEN, false)

    fun getLongPressSpeedHintScale(context: Context): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeLongPressSpeedHintScale(
                preferences[KEY_LONG_PRESS_SPEED_HINT_SCALE] ?: LONG_PRESS_SPEED_HINT_DEFAULT_SCALE
            )
        }.distinctUntilChanged()

    suspend fun setLongPressSpeedHintScale(context: Context, scale: Float) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LONG_PRESS_SPEED_HINT_SCALE] = normalizeLongPressSpeedHintScale(scale)
        }
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(CACHE_KEY_LONG_PRESS_SPEED_HINT_SCALE, normalizeLongPressSpeedHintScale(scale))
            .apply()
    }

    fun getLongPressSpeedHintScaleSync(context: Context): Float =
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .getFloat(CACHE_KEY_LONG_PRESS_SPEED_HINT_SCALE, LONG_PRESS_SPEED_HINT_DEFAULT_SCALE)
            .let(::normalizeLongPressSpeedHintScale)

    fun getLongPressSpeedHintAlpha(context: Context): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeLongPressSpeedHintAlpha(
                preferences[KEY_LONG_PRESS_SPEED_HINT_ALPHA] ?: LONG_PRESS_SPEED_HINT_DEFAULT_ALPHA
            )
        }.distinctUntilChanged()

    suspend fun setLongPressSpeedHintAlpha(context: Context, alpha: Float) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LONG_PRESS_SPEED_HINT_ALPHA] = normalizeLongPressSpeedHintAlpha(alpha)
        }
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(CACHE_KEY_LONG_PRESS_SPEED_HINT_ALPHA, normalizeLongPressSpeedHintAlpha(alpha))
            .apply()
    }

    fun getLongPressSpeedHintAlphaSync(context: Context): Float =
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .getFloat(CACHE_KEY_LONG_PRESS_SPEED_HINT_ALPHA, LONG_PRESS_SPEED_HINT_DEFAULT_ALPHA)
            .let(::normalizeLongPressSpeedHintAlpha)

    fun getSubtitleVerticalOffsetFraction(context: Context): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeSubtitleVerticalOffsetFraction(
                preferences[KEY_SUBTITLE_VERTICAL_OFFSET_FRACTION] ?: 0.0f
            )
        }.distinctUntilChanged()

    suspend fun setSubtitleVerticalOffsetFraction(context: Context, value: Float) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUBTITLE_VERTICAL_OFFSET_FRACTION] =
                normalizeSubtitleVerticalOffsetFraction(value)
        }
    }

    fun getSubtitlePortraitVerticalOffsetFraction(context: Context): Flow<Float> =
        context.settingsDataStore.data
            .map { preferences ->
                normalizeSubtitleVerticalOffsetFraction(
                    preferences[KEY_SUBTITLE_PORTRAIT_VERTICAL_OFFSET_FRACTION] ?: 0.0f
                )
            }.distinctUntilChanged()

    suspend fun setSubtitlePortraitVerticalOffsetFraction(context: Context, value: Float) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUBTITLE_PORTRAIT_VERTICAL_OFFSET_FRACTION] =
                normalizeSubtitleVerticalOffsetFraction(value)
        }
    }

    fun getSubtitlePositionLocked(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_SUBTITLE_POSITION_LOCKED] ?: true
        }.distinctUntilChanged()

    suspend fun setSubtitlePositionLocked(context: Context, locked: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUBTITLE_POSITION_LOCKED] = locked
        }
    }

    fun getTwoFingerVerticalSpeedEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_TWO_FINGER_VERTICAL_SPEED_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setTwoFingerVerticalSpeedEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            val current = TwoFingerSpeedToggleState(
                verticalEnabled = preferences[KEY_TWO_FINGER_VERTICAL_SPEED_ENABLED] ?: false,
                horizontalEnabled = preferences[KEY_TWO_FINGER_HORIZONTAL_SPEED_ENABLED] ?: false
            )
            val updated = applyVerticalTwoFingerSpeedToggle(current, enabled)
            preferences[KEY_TWO_FINGER_VERTICAL_SPEED_ENABLED] = updated.verticalEnabled
            preferences[KEY_TWO_FINGER_HORIZONTAL_SPEED_ENABLED] = updated.horizontalEnabled
        }
    }

    fun getTwoFingerHorizontalSpeedEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_TWO_FINGER_HORIZONTAL_SPEED_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setTwoFingerHorizontalSpeedEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            val current = TwoFingerSpeedToggleState(
                verticalEnabled = preferences[KEY_TWO_FINGER_VERTICAL_SPEED_ENABLED] ?: false,
                horizontalEnabled = preferences[KEY_TWO_FINGER_HORIZONTAL_SPEED_ENABLED] ?: false
            )
            val updated = applyHorizontalTwoFingerSpeedToggle(current, enabled)
            preferences[KEY_TWO_FINGER_VERTICAL_SPEED_ENABLED] = updated.verticalEnabled
            preferences[KEY_TWO_FINGER_HORIZONTAL_SPEED_ENABLED] = updated.horizontalEnabled
        }
    }

    fun getHiResLongPressCompatHintShown(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_HI_RES_LONG_PRESS_COMPAT_HINT_SHOWN] ?: false }.distinctUntilChanged()

    suspend fun setHiResLongPressCompatHintShown(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HI_RES_LONG_PRESS_COMPAT_HINT_SHOWN] = value
        }
        context.getSharedPreferences(HI_RES_LONG_PRESS_HINT_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_HI_RES_LONG_PRESS_HINT_SHOWN, value)
            .apply()
    }

    fun getHiResLongPressCompatHintShownSync(context: Context): Boolean {
        return context.getSharedPreferences(HI_RES_LONG_PRESS_HINT_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_HI_RES_LONG_PRESS_HINT_SHOWN, false)
    }

    //  播放器菜单、双指调速与默认速度共用倍速列表；长按速度独立设置
    fun getPlaybackSpeedOptions(context: Context): Flow<List<Float>> =
        PlayerSettingsStore.getPlaybackSpeedOptions(context)

    suspend fun addPlaybackSpeedOption(context: Context, speed: Float) {
        PlayerSettingsStore.addPlaybackSpeedOption(context, speed)
    }

    suspend fun removePlaybackSpeedOption(context: Context, speed: Float) {
        PlayerSettingsStore.removePlaybackSpeedOption(context, speed)
    }

    fun getDefaultPlaybackSpeed(context: Context): Flow<Float> =
        PlayerSettingsStore.getDefaultPlaybackSpeed(context)

    suspend fun setDefaultPlaybackSpeed(context: Context, speed: Float) {
        PlayerSettingsStore.setDefaultPlaybackSpeed(context, speed)
    }

    fun getRememberLastPlaybackSpeed(context: Context): Flow<Boolean> =
        PlayerSettingsStore.getRememberLastPlaybackSpeed(context)

    suspend fun setRememberLastPlaybackSpeed(context: Context, enabled: Boolean) {
        PlayerSettingsStore.setRememberLastPlaybackSpeed(context, enabled)
    }

    fun getLastPlaybackSpeed(context: Context): Flow<Float> =
        PlayerSettingsStore.getLastPlaybackSpeed(context)

    suspend fun setLastPlaybackSpeed(context: Context, speed: Float) {
        if (!ContentDisplayPreferences.rememberPlayerAdjustments(context).first()) return
        PlayerSettingsStore.setLastPlaybackSpeed(context, speed)
    }

    fun getPreferredPlaybackSpeed(context: Context): Flow<Float> =
        PlayerSettingsStore.getPreferredPlaybackSpeed(context)

    fun getPreferredPlaybackSpeedSync(context: Context): Float {
        return PlayerSettingsStore.getPreferredPlaybackSpeedSync(context)
    }

    fun getPreferredPlayerVolume(context: Context): Flow<Float> =
        PlayerSettingsStore.getPreferredPlayerVolume(context)

    suspend fun setPreferredPlayerVolume(context: Context, volume: Float) {
        PlayerSettingsStore.setPreferredPlayerVolume(context, volume)
    }

    fun getPreferredPlayerVolumeSync(context: Context): Float =
        PlayerSettingsStore.getPreferredPlayerVolumeSync(context)

    fun getPlayerInsightMode(context: Context): Flow<PlayerSettingsStore.PlayerInsightMode> =
        PlayerSettingsStore.getPlayerInsightMode(context)

    suspend fun setPlayerInsightMode(context: Context, mode: PlayerSettingsStore.PlayerInsightMode) {
        PlayerSettingsStore.setPlayerInsightMode(context, mode)
    }

    fun getPlayerInsightModeSync(context: Context): PlayerSettingsStore.PlayerInsightMode =
        PlayerSettingsStore.getPlayerInsightModeSync(context)

    //  [新增] --- 主题色索引 (默认 0 = 经典蓝) ---
    fun getThemeColorIndex(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> normalizeThemeColorIndex(preferences[KEY_THEME_COLOR_INDEX] ?: 0) }.distinctUntilChanged()

    suspend fun setThemeColorIndex(context: Context, index: Int) {
        context.settingsDataStore.edit { preferences -> 
            updateMd3ColorSelection(preferences, Md3ColorSource.CUSTOM, presetIndex = index)
        }
    }
    
    
    //  --- 首页展示模式 功能方法 ---
    
    fun getDisplayMode(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_DISPLAY_MODE] ?: 0 }.distinctUntilChanged()

    suspend fun setDisplayMode(context: Context, mode: Int) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_DISPLAY_MODE] = mode
        }
    }

    fun getScreenDisplayModeId(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SCREEN_DISPLAY_MODE_ID] ?: 0 }.distinctUntilChanged()

    suspend fun setScreenDisplayModeId(context: Context, modeId: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SCREEN_DISPLAY_MODE_ID] = modeId.coerceAtLeast(0)
        }
    }

    //  [新增] --- 网格列数 ---
    fun getGridColumnCount(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_GRID_COLUMN_COUNT] ?: 0 }.distinctUntilChanged()

    suspend fun setGridColumnCount(context: Context, count: Int) {
        context.settingsDataStore.edit { preferences ->
            // 首次调整横屏时冻结原宽屏值，不能连带改动尚未单独编辑的竖屏列数。
            if (preferences[KEY_GRID_COLUMN_COUNT_WIDE_PORTRAIT] == null) {
                preferences[KEY_GRID_COLUMN_COUNT_WIDE_PORTRAIT] = preferences[KEY_GRID_COLUMN_COUNT] ?: 0
            }
            preferences[KEY_GRID_COLUMN_COUNT] = count.coerceIn(0, 7)
        }
    }

    suspend fun setGridColumnCountWidePortrait(context: Context, count: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_GRID_COLUMN_COUNT_WIDE_PORTRAIT] = count.coerceIn(0, 7)
        }
    }

    // 窄屏（折叠屏外屏/窄分屏）保持独立，不借用宽屏任一方向的列数。
    suspend fun setGridColumnCountCompact(context: Context, count: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_GRID_COLUMN_COUNT_COMPACT] = count.coerceIn(0, 4)
        }
    }

    suspend fun setGridColumnCustomizationEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_GRID_COLUMN_CUSTOMIZATION_ENABLED] = enabled
        }
    }

    suspend fun setGridColumnsSharedAcrossPages(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_GRID_COLUMNS_SHARED_ACROSS_PAGES] = enabled
        }
    }

    fun getPinchToChangeGridColumnsEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PINCH_TO_CHANGE_GRID_COLUMNS_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setPinchToChangeGridColumnsEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PINCH_TO_CHANGE_GRID_COLUMNS_ENABLED] = enabled
        }
    }

    fun getHomeFeedCardWidthPreset(context: Context): Flow<HomeFeedCardWidthPreset> =
        context.settingsDataStore.data
            .map { preferences ->
                HomeFeedCardWidthPreset.fromValue(
                    preferences[KEY_HOME_FEED_CARD_WIDTH_PRESET]
                        ?: HomeFeedCardWidthPreset.AUTO.value
                )
            }.distinctUntilChanged()

    suspend fun setHomeFeedCardWidthPreset(context: Context, preset: HomeFeedCardWidthPreset) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_FEED_CARD_WIDTH_PRESET] = preset.value
        }
    }

    fun getHomeFeedCardStyle(context: Context): Flow<HomeFeedCardStyle> =
        context.settingsDataStore.data.map { preferences ->
            HomeFeedCardStyle.fromValue(
                preferences[KEY_HOME_FEED_CARD_STYLE] ?: HomeFeedCardStyle.CURRENT.value
            )
        }.distinctUntilChanged()

    suspend fun setHomeFeedCardStyle(context: Context, style: HomeFeedCardStyle) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_FEED_CARD_STYLE] = style.value
        }
    }

    fun getCommonListHeaderCollapseMode(context: Context): Flow<CommonListHeaderCollapseMode> =
        context.settingsDataStore.data.map { preferences ->
            CommonListHeaderCollapseMode.fromValue(
                preferences[KEY_COMMON_LIST_HEADER_COLLAPSE_MODE]
                    ?: CommonListHeaderCollapseMode.SHOW_AT_TOP_ONLY.value
            )
        }.distinctUntilChanged()

    suspend fun setCommonListHeaderCollapseMode(
        context: Context,
        mode: CommonListHeaderCollapseMode
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMMON_LIST_HEADER_COLLAPSE_MODE] = mode.value
        }
    }

    fun getHomeHeroCarouselEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_HOME_HERO_CAROUSEL_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setHomeHeroCarouselEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_HERO_CAROUSEL_ENABLED] = value
        }
    }

    fun getHomeHeroCarouselAutoplayEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_HOME_HERO_CAROUSEL_AUTOPLAY_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setHomeHeroCarouselAutoplayEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_HERO_CAROUSEL_AUTOPLAY_ENABLED] = value
        }
    }

    //  [新增] --- 卡片进场动画开关 ---
    fun getCardAnimationEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_CARD_ANIMATION_ENABLED] ?: false }.distinctUntilChanged()  // 默认关闭

    suspend fun setCardAnimationEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_CARD_ANIMATION_ENABLED] = value }
    }

    // 卡片展开过渡默认关闭，已保存的用户选择保持优先。
    fun getCardTransitionEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_CARD_TRANSITION_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setCardTransitionEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_CARD_TRANSITION_ENABLED] = value }
    }

    fun getCardTransitionMethod(context: Context): Flow<CardTransitionMethod> = context.settingsDataStore.data
        .map { CardTransitionMethod.fromStorageValue(it[KEY_CARD_TRANSITION_METHOD]) }
        .distinctUntilChanged()

    suspend fun setCardTransitionMethod(context: Context, method: CardTransitionMethod) {
        context.settingsDataStore.edit { it[KEY_CARD_TRANSITION_METHOD] = method.storageValue }
    }

    private fun readCardRemovalDissolveMode(preferences: Preferences): CardRemovalDissolveMode = when {
        preferences[KEY_CARD_REMOVAL_DISSOLVE_ENABLED] == false -> CardRemovalDissolveMode.OFF
        preferences[KEY_CARD_REMOVAL_DISSOLVE_QUICK] == true -> CardRemovalDissolveMode.QUICK
        else -> CardRemovalDissolveMode.STANDARD
    }

    fun getCardRemovalDissolveMode(context: Context): Flow<CardRemovalDissolveMode> = context.settingsDataStore.data
        .map(::readCardRemovalDissolveMode)
        .distinctUntilChanged()

    suspend fun setCardRemovalDissolveMode(context: Context, mode: CardRemovalDissolveMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_CARD_REMOVAL_DISSOLVE_ENABLED] = mode != CardRemovalDissolveMode.OFF
            preferences[KEY_CARD_REMOVAL_DISSOLVE_QUICK] = mode == CardRemovalDissolveMode.QUICK
        }
    }

    @Volatile
    private var lastLiveSurfaceCardTransitionEnabled: Boolean = false

    fun getInitialLiveSurfaceCardTransitionEnabled(): Boolean = lastLiveSurfaceCardTransitionEnabled

    /** 默认关闭：稳妥封面过渡；开启后 SDR 可用实时画面双向 morph，HDR 仍不强制 TextureView。 */
    fun getLiveSurfaceCardTransitionEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences ->
                (preferences[KEY_LIVE_SURFACE_CARD_TRANSITION_ENABLED] ?: false)
                    .also { lastLiveSurfaceCardTransitionEnabled = it }
            }.distinctUntilChanged()

    suspend fun setLiveSurfaceCardTransitionEnabled(context: Context, value: Boolean) {
        lastLiveSurfaceCardTransitionEnabled = value
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LIVE_SURFACE_CARD_TRANSITION_ENABLED] = value
        }
    }

    /** 聊天区的 SC 页面开关。 */
    fun getLiveSuperChatPanelEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_LIVE_SUPER_CHAT_PANEL_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setLiveSuperChatPanelEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_LIVE_SUPER_CHAT_PANEL_ENABLED] = value }
    }

    fun getLiveSuperChatFlashEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_LIVE_SUPER_CHAT_FLASH_ENABLED] ?: true }.distinctUntilChanged()

    fun getLiveAutoMiniPlayerEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_LIVE_AUTO_MINI_PLAYER_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setLiveAutoMiniPlayerEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_LIVE_AUTO_MINI_PLAYER_ENABLED] = enabled }
    }

    fun getLiveDanmakuEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_LIVE_DANMAKU_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setLiveDanmakuEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LIVE_DANMAKU_ENABLED] = value
        }
    }

    fun getLiveAutoWearMedal(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_LIVE_AUTO_WEAR_MEDAL] ?: false }.distinctUntilChanged()

    suspend fun setLiveAutoWearMedal(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_LIVE_AUTO_WEAR_MEDAL] = enabled }
    }

    suspend fun setLiveSuperChatFlashEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LIVE_SUPER_CHAT_FLASH_ENABLED] = value
        }
    }

    fun getLiveSuperChatPersistent(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_LIVE_SUPER_CHAT_PERSISTENT] ?: false
        }.distinctUntilChanged()

    suspend fun setLiveSuperChatPersistent(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LIVE_SUPER_CHAT_PERSISTENT] = value
        }
    }

    fun getLiveSuperChatMaxWidthDp(context: Context): Flow<Int> =
        context.settingsDataStore.data.map { preferences ->
            (preferences[KEY_LIVE_SUPER_CHAT_MAX_WIDTH_DP] ?: 360).coerceIn(260, 640)
        }.distinctUntilChanged()

    suspend fun setLiveSuperChatMaxWidthDp(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LIVE_SUPER_CHAT_MAX_WIDTH_DP] = value.coerceIn(260, 640)
        }
    }

    fun getLiveSuperChatFlashOpacity(context: Context): Flow<Float> =
        context.settingsDataStore.data.map { it[KEY_LIVE_SUPER_CHAT_FLASH_OPACITY] ?: 1f }.distinctUntilChanged()

    suspend fun setLiveSuperChatFlashOpacity(context: Context, opacity: Float) {
        context.settingsDataStore.edit { it[KEY_LIVE_SUPER_CHAT_FLASH_OPACITY] = opacity.coerceIn(0.1f, 1f) }
    }

    fun getLiveSuperChatFlashScale(context: Context): Flow<Float> =
        context.settingsDataStore.data.map { it[KEY_LIVE_SUPER_CHAT_FLASH_SCALE] ?: 1f }.distinctUntilChanged()

    suspend fun setLiveSuperChatFlashScale(context: Context, scale: Float) {
        context.settingsDataStore.edit { it[KEY_LIVE_SUPER_CHAT_FLASH_SCALE] = scale.coerceIn(0.1f, 1f) }
    }

    fun getLivePortraitExpandEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_LIVE_PORTRAIT_EXPAND_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setLivePortraitExpandEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LIVE_PORTRAIT_EXPAND_ENABLED] = value
        }
    }

    fun getLiveKeyboardControlsEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_LIVE_KEYBOARD_CONTROLS_ENABLED] ?: true
        }.distinctUntilChanged()

    suspend fun setLiveKeyboardControlsEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LIVE_KEYBOARD_CONTROLS_ENABLED] = value
        }
    }

    fun getVideoTransitionRealtimeBlurEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_VIDEO_TRANSITION_REALTIME_BLUR_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setVideoTransitionRealtimeBlurEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_TRANSITION_REALTIME_BLUR_ENABLED] = value
        }
    }

    //  [新增] --- 界面入场动画 master 开关(全 App 统一入场动效) ---
    fun getGlobalDragFeedbackEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_GLOBAL_DRAG_FEEDBACK_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setGlobalDragFeedbackEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_GLOBAL_DRAG_FEEDBACK_ENABLED] = value }
    }

    fun getExternalDragShareEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_EXTERNAL_DRAG_SHARE_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setExternalDragShareEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_EXTERNAL_DRAG_SHARE_ENABLED] = value }
    }

    fun getStatusPillEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_STATUS_PILL_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setStatusPillEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_STATUS_PILL_ENABLED] = value }
    }

    fun getModalSheetDepthEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_MODAL_SHEET_DEPTH_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setModalSheetDepthEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_MODAL_SHEET_DEPTH_ENABLED] = value }
    }

    fun getInteractiveImeScrollEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_INTERACTIVE_IME_SCROLL_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setInteractiveImeScrollEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_INTERACTIVE_IME_SCROLL_ENABLED] = value }
    }

    fun getSeekPreviewPendulumEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SEEK_PREVIEW_PENDULUM_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setSeekPreviewPendulumEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_SEEK_PREVIEW_PENDULUM_ENABLED] = value }
    }

    fun getUiEntranceAnimationEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_UI_ENTRANCE_ANIMATION_ENABLED] ?: true }.distinctUntilChanged()  // 默认开启
        .distinctUntilChanged()

    suspend fun setUiEntranceAnimationEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_UI_ENTRANCE_ANIMATION_ENABLED] = value }
    }

    fun getFoldableUnfoldEffectEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_FOLDABLE_UNFOLD_EFFECT_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setFoldableUnfoldEffectEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FOLDABLE_UNFOLD_EFFECT_ENABLED] = value
        }
    }

    fun getFoldableUnfoldEffectIntensity(context: Context): Flow<com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity> =
        context.settingsDataStore.data
            .map { preferences ->
                com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity.fromStorageValue(
                    preferences[KEY_FOLDABLE_UNFOLD_EFFECT_INTENSITY]
                )
            }
            .distinctUntilChanged()

    suspend fun setFoldableUnfoldEffectIntensity(
        context: Context,
        value: com.android.purebilibili.core.ui.foldable.FoldableUnfoldFrostIntensity,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FOLDABLE_UNFOLD_EFFECT_INTENSITY] = value.storageValue
        }
    }

    fun getFoldableUnfoldEffectMode(context: Context): Flow<com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode> =
        context.settingsDataStore.data
            .map { preferences ->
                com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode.fromStorageValue(
                    preferences[KEY_FOLDABLE_UNFOLD_EFFECT_MODE]
                )
            }
            .distinctUntilChanged()

    suspend fun setFoldableUnfoldEffectMode(
        context: Context,
        value: com.android.purebilibili.core.ui.foldable.FoldableUnfoldFoldMode,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FOLDABLE_UNFOLD_EFFECT_MODE] = value.storageValue
        }
    }

    internal fun getFoldableLearnedHingeProfile(
        context: Context,
    ): Flow<com.android.purebilibili.core.ui.foldable.FoldableLearnedHingeProfile> =
        context.settingsDataStore.data
            .map { preferences ->
                com.android.purebilibili.core.ui.foldable.FoldableLearnedHingeProfile(
                    swapHingeDegrees = preferences[KEY_FOLDABLE_LEARNED_SWAP_DEGREES]
                        ?: com.android.purebilibili.core.ui.foldable.FOLDABLE_UNFOLD_DEFAULT_SWAP_DEGREES,
                    swapSamples = preferences[KEY_FOLDABLE_LEARNED_SWAP_SAMPLES] ?: 0,
                    foldSplitsLong = preferences[KEY_FOLDABLE_SPLITS_LONG],
                    formFactor = com.android.purebilibili.core.ui.foldable.FoldableFormFactor.fromStorageValue(
                        preferences[KEY_FOLDABLE_FORM_FACTOR]
                    ),
                    imuPhysicalSide = (preferences[KEY_FOLDABLE_IMU_PHYSICAL_SIDE] ?: 0).coerceIn(-1, 1),
                )
            }
            .distinctUntilChanged()

    internal suspend fun saveFoldableLearnedHingeProfile(
        context: Context,
        profile: com.android.purebilibili.core.ui.foldable.FoldableLearnedHingeProfile,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FOLDABLE_LEARNED_SWAP_DEGREES] = profile.swapHingeDegrees
            preferences[KEY_FOLDABLE_LEARNED_SWAP_SAMPLES] = profile.swapSamples
            profile.foldSplitsLong?.let { splitsLong ->
                preferences[KEY_FOLDABLE_SPLITS_LONG] = splitsLong
            }
            if (profile.formFactor != com.android.purebilibili.core.ui.foldable.FoldableFormFactor.UNKNOWN) {
                preferences[KEY_FOLDABLE_FORM_FACTOR] = profile.formFactor.storageValue
            }
            if (profile.imuPhysicalSide != 0) {
                preferences[KEY_FOLDABLE_IMU_PHYSICAL_SIDE] = profile.imuPhysicalSide.coerceIn(-1, 1)
            }
        }
    }

    fun getSmartVisualGuardEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { false }
        .distinctUntilChanged()

    suspend fun setSmartVisualGuardEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SMART_VISUAL_GUARD_ENABLED] = false
        }
    }

    /** 运行时视觉守卫总开关。默认开启；关闭后 Tracker 立即复位并停止采样判定。 */
    fun getRuntimeVisualGuardEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_RUNTIME_VISUAL_GUARD_ENABLED] ?: true }
            .distinctUntilChanged()

    suspend fun setRuntimeVisualGuardEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_RUNTIME_VISUAL_GUARD_ENABLED] = value
        }
    }

    //  [新增] --- 视频卡片统计信息贴封面 ---
    fun getCompactVideoStatsOnCover(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_COMPACT_VIDEO_STATS_ON_COVER] ?: false }.distinctUntilChanged()

    suspend fun setCompactVideoStatsOnCover(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_COMPACT_VIDEO_STATS_ON_COVER] = value }
    }

    fun getLowQualityHomeCoverInDataSaver(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_LOW_QUALITY_HOME_COVER_IN_DATA_SAVER] ?: false }.distinctUntilChanged()

    suspend fun setLowQualityHomeCoverInDataSaver(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LOW_QUALITY_HOME_COVER_IN_DATA_SAVER] = value
        }
    }

    fun getHomeCoverGlassBadgesVisible(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            resolveHomeCardBadgeEffectMode(preferences) != HomeCardBadgeEffectMode.OFF
        }.distinctUntilChanged()

    suspend fun setHomeCoverGlassBadgesVisible(context: Context, value: Boolean) {
        setHomeCardBadgeEffectMode(
            context,
            if (value) HomeCardBadgeEffectMode.SOFT_GLASS else HomeCardBadgeEffectMode.OFF
        )
    }

    fun getHomeInfoGlassBadgesVisible(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            resolveHomeCardBadgeEffectMode(preferences) != HomeCardBadgeEffectMode.OFF
        }.distinctUntilChanged()

    suspend fun setHomeInfoGlassBadgesVisible(context: Context, value: Boolean) {
        setHomeCardBadgeEffectMode(
            context,
            if (value) HomeCardBadgeEffectMode.SOFT_GLASS else HomeCardBadgeEffectMode.OFF
        )
    }

    fun getHomeCardBadgeEffectMode(context: Context): Flow<HomeCardBadgeEffectMode> =
        context.settingsDataStore.data.map { preferences ->
            resolveHomeCardBadgeEffectMode(preferences)
        }.distinctUntilChanged()

    suspend fun setHomeCardBadgeEffectMode(context: Context, mode: HomeCardBadgeEffectMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_CARD_BADGE_EFFECT_MODE] = mode.value
            val enabled = mode != HomeCardBadgeEffectMode.OFF
            preferences[KEY_HOME_COVER_GLASS_BADGES_VISIBLE] = enabled
            preferences[KEY_HOME_INFO_GLASS_BADGES_VISIBLE] = enabled
        }
    }

    private fun resolveHomeCardBadgeEffectMode(preferences: Preferences): HomeCardBadgeEffectMode {
        preferences[KEY_HOME_CARD_BADGE_EFFECT_MODE]?.let { raw ->
            return HomeCardBadgeEffectMode.fromValue(raw)
        }
        // Legacy: both old toggles defaulted true when unset; retired path forced OFF in map.
        // Prefer soft glass when either legacy flag is still true.
        val cover = preferences[KEY_HOME_COVER_GLASS_BADGES_VISIBLE]
        val info = preferences[KEY_HOME_INFO_GLASS_BADGES_VISIBLE]
        return if (cover == false && info == false) {
            HomeCardBadgeEffectMode.OFF
        } else {
            HomeCardBadgeEffectMode.SOFT_GLASS
        }
    }

    fun getHomeCardInfoGlassMode(context: Context): Flow<HomeCardInfoGlassMode> =
        context.settingsDataStore.data.map { preferences ->
            resolveHomeCardInfoGlassMode(preferences)
        }.distinctUntilChanged()

    suspend fun setHomeCardInfoGlassMode(context: Context, mode: HomeCardInfoGlassMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_CARD_INFO_GLASS_MODE] = mode.value
        }
    }

    private fun resolveHomeCardInfoGlassMode(preferences: Preferences): HomeCardInfoGlassMode {
        preferences[KEY_HOME_CARD_INFO_GLASS_MODE]?.let { raw ->
            return HomeCardInfoGlassMode.fromValue(raw)
        }
        // WIP realtime glass defaults off — do not auto-enable from badge mode.
        return HomeCardInfoGlassMode.OFF
    }

    fun getHomeWallpaperUri(context: Context): Flow<String> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HOME_WALLPAPER_URI] ?: "" }.distinctUntilChanged()

    fun getHomeWallpaperSelection(context: Context): Flow<HomeWallpaperSelection> =
        context.settingsDataStore.data.map { preferences ->
            HomeWallpaperSelection(
                uri = preferences[KEY_HOME_WALLPAPER_URI].orEmpty(),
                mobileTransform = sanitizeWallpaperTransform(WallpaperTransform(
                    scale = preferences[KEY_HOME_WALLPAPER_SCALE_MOBILE] ?: 1f,
                    offsetX = preferences[KEY_HOME_WALLPAPER_OFFSET_X_MOBILE] ?: 0f,
                    offsetY = preferences[KEY_HOME_WALLPAPER_OFFSET_Y_MOBILE] ?: 0f,
                )),
                tabletTransform = sanitizeWallpaperTransform(WallpaperTransform(
                    scale = preferences[KEY_HOME_WALLPAPER_SCALE_TABLET] ?: 1f,
                    offsetX = preferences[KEY_HOME_WALLPAPER_OFFSET_X_TABLET] ?: 0f,
                    offsetY = preferences[KEY_HOME_WALLPAPER_OFFSET_Y_TABLET] ?: 0f,
                )),
            )
        }.distinctUntilChanged()

    suspend fun setHomeWallpaperUri(context: Context, uri: String) {
        setHomeWallpaperSelection(context, HomeWallpaperSelection(uri = uri))
    }

    suspend fun setHomeWallpaperSelection(
        context: Context,
        selection: HomeWallpaperSelection,
        enableOriginalIfOff: Boolean = false,
    ) {
        val mobile = sanitizeWallpaperTransform(selection.mobileTransform)
        val tablet = sanitizeWallpaperTransform(selection.tabletTransform)
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_WALLPAPER_URI] = selection.uri
            val effectMode = preferences[KEY_HOME_WALLPAPER_EFFECT_MODE] ?: HomeWallpaperEffectMode.OFF.value
            if (enableOriginalIfOff && effectMode == HomeWallpaperEffectMode.OFF.value) {
                preferences[KEY_HOME_WALLPAPER_EFFECT_MODE] = HomeWallpaperEffectMode.ORIGINAL.value
            }
            preferences[KEY_HOME_WALLPAPER_SCALE_MOBILE] = mobile.scale
            preferences[KEY_HOME_WALLPAPER_OFFSET_X_MOBILE] = mobile.offsetX
            preferences[KEY_HOME_WALLPAPER_OFFSET_Y_MOBILE] = mobile.offsetY
            preferences[KEY_HOME_WALLPAPER_SCALE_TABLET] = tablet.scale
            preferences[KEY_HOME_WALLPAPER_OFFSET_X_TABLET] = tablet.offsetX
            preferences[KEY_HOME_WALLPAPER_OFFSET_Y_TABLET] = tablet.offsetY
        }
    }

    fun getHomeWallpaperEffectMode(context: Context): Flow<HomeWallpaperEffectMode> = context.settingsDataStore.data
        .map { preferences ->
            HomeWallpaperEffectMode.fromValue(
                preferences[KEY_HOME_WALLPAPER_EFFECT_MODE] ?: HomeWallpaperEffectMode.OFF.value
            )
        }.distinctUntilChanged()

    suspend fun setHomeWallpaperEffectMode(context: Context, mode: HomeWallpaperEffectMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_WALLPAPER_EFFECT_MODE] = mode.value
        }
    }

    fun getHomeWallpaperEffectScope(context: Context): Flow<HomeWallpaperEffectScope> = context.settingsDataStore.data
        .map { preferences ->
            HomeWallpaperEffectScope.fromValue(
                preferences[KEY_HOME_WALLPAPER_EFFECT_SCOPE] ?: HomeWallpaperEffectScope.DEFAULT.value
            )
        }.distinctUntilChanged()

    suspend fun setHomeWallpaperEffectScope(context: Context, scope: HomeWallpaperEffectScope) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_WALLPAPER_EFFECT_SCOPE] = scope.value
        }
    }

    fun getHomeUpBadgesVisible(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HOME_UP_BADGES_VISIBLE] ?: false }.distinctUntilChanged()

    suspend fun setHomeUpBadgesVisible(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_UP_BADGES_VISIBLE] = value
        }
    }

    fun getHomeRefreshTipVisible(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HOME_REFRESH_TIP_VISIBLE] ?: true }.distinctUntilChanged()

    fun getRefreshLocatorButtonVisible(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_REFRESH_LOCATOR_BUTTON_VISIBLE] ?: true }
        .distinctUntilChanged()

    suspend fun setRefreshLocatorButtonVisible(context: Context, visible: Boolean) {
        context.settingsDataStore.edit { it[KEY_REFRESH_LOCATOR_BUTTON_VISIBLE] = visible }
    }

    suspend fun setRefreshLocatorDurationSeconds(context: Context, seconds: Int) {
        require(seconds in listOf(0, 3, 5, 10, 30, 60))
        context.settingsDataStore.edit { it[KEY_REFRESH_LOCATOR_DURATION] = seconds }
    }

    suspend fun setRefreshLocatorPosition(context: Context, x: Float, y: Float) {
        context.settingsDataStore.edit {
            it[KEY_REFRESH_LOCATOR_POSITION_X] = x
            it[KEY_REFRESH_LOCATOR_POSITION_Y] = y
        }
    }

    fun getHomeRefreshUndoVisible(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HOME_REFRESH_UNDO_VISIBLE] ?: true }.distinctUntilChanged()

    suspend fun setHomeRefreshUndoVisible(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_REFRESH_UNDO_VISIBLE] = value
        }
    }

    suspend fun setHomeRefreshTipVisible(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_REFRESH_TIP_VISIBLE] = value
        }
    }

    fun getHomeUpAvatarsVisible(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HOME_UP_AVATARS_VISIBLE] ?: false }.distinctUntilChanged()

    suspend fun setHomeUpAvatarsVisible(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_UP_AVATARS_VISIBLE] = value
        }
    }

    fun getHomePublishTimeVisible(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HOME_PUBLISH_TIME_VISIBLE] ?: true }.distinctUntilChanged()

    suspend fun setHomePublishTimeVisible(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_PUBLISH_TIME_VISIBLE] = value
        }
    }

    fun getFullVideoCardContentVisible(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_FULL_VIDEO_CARD_CONTENT_VISIBLE] ?: false }.distinctUntilChanged()

    suspend fun setFullVideoCardContentVisible(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FULL_VIDEO_CARD_CONTENT_VISIBLE] = value
        }
    }

    fun getVideoCardLongPressActionEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_VIDEO_CARD_LONG_PRESS_ACTION_ENABLED] ?: false }.distinctUntilChanged()

    fun getVideoCardOpenUpSpace(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_VIDEO_CARD_OPEN_UP_SPACE] ?: true }
        .distinctUntilChanged()

    suspend fun setVideoCardOpenUpSpace(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_CARD_OPEN_UP_SPACE] = value
        }
    }

    suspend fun setVideoCardLongPressActionEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_CARD_LONG_PRESS_ACTION_ENABLED] = value
        }
    }

    @Volatile
    private var lastHomeCardDynamicTintEnabled: Boolean = false

    @Volatile
    private var lastHomeCardBackgroundMode: HomeCardBackgroundMode = HomeCardBackgroundMode.OFF

    @Volatile
    private var lastHomeCardFrostedGlassEnabled: Boolean = false

    fun getInitialHomeCardDynamicTintEnabled(): Boolean = lastHomeCardDynamicTintEnabled

    fun getInitialHomeCardBackgroundMode(): HomeCardBackgroundMode = lastHomeCardBackgroundMode

    fun getInitialHomeCardFrostedGlassEnabled(): Boolean = lastHomeCardFrostedGlassEnabled

    fun getHomeCardDynamicTintEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            (preferences[KEY_HOME_CARD_DYNAMIC_TINT_ENABLED] ?: false)
                .also { lastHomeCardDynamicTintEnabled = it }
        }.distinctUntilChanged()

    fun getHomeCardBackgroundMode(context: Context): Flow<HomeCardBackgroundMode> = context.settingsDataStore.data
        .map { preferences ->
            HomeCardBackgroundMode.fromSettings(
                dynamicTint = preferences[KEY_HOME_CARD_DYNAMIC_TINT_ENABLED] ?: false,
                fixedBlur = preferences[KEY_HOME_CARD_FIXED_BLUR_ENABLED] ?: false,
            ).also { lastHomeCardBackgroundMode = it }
        }.distinctUntilChanged()

    suspend fun setHomeCardBackgroundMode(context: Context, mode: HomeCardBackgroundMode) {
        context.settingsDataStore.edit { preferences ->
            if (preferences[KEY_HOME_CARD_FROSTED_GLASS_ENABLED] == null) {
                preferences[KEY_HOME_CARD_FROSTED_GLASS_ENABLED] =
                    preferences[KEY_HOME_CARD_DYNAMIC_TINT_ENABLED] ?: false
            }
            preferences[KEY_HOME_CARD_DYNAMIC_TINT_ENABLED] = mode == HomeCardBackgroundMode.FOLLOW_IMAGE
            preferences[KEY_HOME_CARD_FIXED_BLUR_ENABLED] = mode == HomeCardBackgroundMode.FIXED_BLUR
        }
    }

    fun getHomeCardFrostedGlassEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            resolveHomeCardFrostedGlassEnabled(
                storedValue = preferences[KEY_HOME_CARD_FROSTED_GLASS_ENABLED],
                legacyCombinedValue = preferences[KEY_HOME_CARD_DYNAMIC_TINT_ENABLED],
            ).also { lastHomeCardFrostedGlassEnabled = it }
        }.distinctUntilChanged()

    suspend fun setHomeCardFrostedGlassEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_CARD_FROSTED_GLASS_ENABLED] = value
        }
    }

    fun getHomeDurationStyle(context: Context): Flow<HomeDurationStyle> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_HOME_DURATION_STYLE]
                ?.let(HomeDurationStyle::fromValue)
                ?: if (preferences[KEY_HOME_VIDEO_DURATION_BADGES_VISIBLE] ?: true) {
                    HomeDurationStyle.OUTSIDE_COVER
                } else {
                    HomeDurationStyle.HIDDEN
                }
        }.distinctUntilChanged()

    suspend fun setHomeDurationStyle(context: Context, style: HomeDurationStyle) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_DURATION_STYLE] = style.value
            preferences[KEY_HOME_VIDEO_DURATION_BADGES_VISIBLE] = style != HomeDurationStyle.HIDDEN
        }
    }

    //  [新增] --- 应用图标 ---
    fun getAppIcon(context: Context): Flow<String> = context.settingsDataStore.data
        .map { preferences -> normalizeAppIconKey(preferences[KEY_APP_ICON]) }.distinctUntilChanged()

    suspend fun setAppIcon(context: Context, iconKey: String) {
        val normalizedKey = normalizeAppIconKey(iconKey)
        val success = editSettingsAndCommitPrefs(
            context, "app_icon_cache",
            editSettings = { this[KEY_APP_ICON] = normalizedKey },
            editPrefs = { putString("current_icon", normalizedKey) },
        )
        com.android.purebilibili.core.notification.syncMultiProcessAppIconKey(context, normalizedKey)

        com.android.purebilibili.core.util.Logger.d("SettingsManager", "App icon saved: $iconKey -> $normalizedKey, persisted to prefs: $success")
    }

    fun getAppIconAppearance(context: Context): Flow<AppIconAppearance> =
        context.settingsDataStore.data.map { preferences ->
            resolveAppIconAppearance(preferences[KEY_APP_ICON_APPEARANCE] ?: 0)
        }.distinctUntilChanged()

    suspend fun setAppIconAppearance(context: Context, appearance: AppIconAppearance) {
        editSettingsAndCommitPrefs(
            context, "app_icon_cache",
            editSettings = { this[KEY_APP_ICON_APPEARANCE] = appearance.storedValue },
            editPrefs = { putInt("appearance", appearance.storedValue) },
        )
    }

    fun getAppIconDarkOverrideEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_APP_ICON_DARK_OVERRIDE_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setAppIconDarkOverrideEnabled(context: Context, enabled: Boolean) {
        editSettingsAndCommitPrefs(
            context, "app_icon_cache",
            editSettings = { this[KEY_APP_ICON_DARK_OVERRIDE_ENABLED] = enabled },
            editPrefs = { putBoolean("dark_icon_override_enabled", enabled) },
        )
    }

    fun getAppIconDark(context: Context): Flow<String> =
        context.settingsDataStore.data.map { preferences ->
            normalizeAppIconKey(preferences[KEY_APP_ICON_DARK] ?: preferences[KEY_APP_ICON])
        }.distinctUntilChanged()

    suspend fun setAppIconDark(context: Context, iconKey: String) {
        val normalizedKey = normalizeAppIconKey(iconKey)
        editSettingsAndCommitPrefs(
            context, "app_icon_cache",
            editSettings = { this[KEY_APP_ICON_DARK] = normalizedKey },
            editPrefs = { putString("dark_icon", normalizedKey) },
        )
        if (isAppIconDarkOverrideEnabledSync(context) && isSystemNightMode(context)) {
            com.android.purebilibili.core.notification.syncMultiProcessAppIconKey(context, normalizedKey)
        }
    }
    
    //  [新增] --- 开屏壁纸 ---
    fun getSplashWallpaperUri(context: Context): Flow<String> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SPLASH_WALLPAPER_URI] ?: "" }.distinctUntilChanged()

    fun getSplashWallpaperHistory(context: Context): Flow<List<String>> = context.settingsDataStore.data
        .map { preferences -> decodeSplashWallpaperHistory(preferences[KEY_SPLASH_WALLPAPER_HISTORY] ?: "") }.distinctUntilChanged()

    fun getSplashRandomPoolUris(context: Context): Flow<List<String>> = context.settingsDataStore.data
        .map { preferences -> decodeSplashWallpaperHistory(preferences[KEY_SPLASH_RANDOM_POOL_URIS] ?: "") }.distinctUntilChanged()

    suspend fun setSplashWallpaperUri(context: Context, uri: String) {
        var encodedHistory = ""
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SPLASH_WALLPAPER_URI] = uri
            val existingHistory = decodeSplashWallpaperHistory(preferences[KEY_SPLASH_WALLPAPER_HISTORY] ?: "")
            val updatedHistory = appendSplashWallpaperHistory(existingHistory, uri)
            encodedHistory = encodeSplashWallpaperHistory(updatedHistory)
            preferences[KEY_SPLASH_WALLPAPER_HISTORY] = encodedHistory
        }
        // 同步到 SharedPreferences
        context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(SPLASH_PREFS_KEY_WALLPAPER_URI, uri)
            .putString(SPLASH_PREFS_KEY_WALLPAPER_HISTORY, encodedHistory)
            .apply()
    }

    suspend fun setSplashWallpaperHistory(context: Context, history: List<String>) {
        val encoded = encodeSplashWallpaperHistory(history)
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SPLASH_WALLPAPER_HISTORY] = encoded
        }
        context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(SPLASH_PREFS_KEY_WALLPAPER_HISTORY, encoded)
            .apply()
    }

    fun getSplashWallpaperUriSync(context: Context): String {
        return context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .getString(SPLASH_PREFS_KEY_WALLPAPER_URI, "") ?: ""
    }

    fun getSplashWallpaperHistorySync(context: Context): List<String> {
        val raw = context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .getString(SPLASH_PREFS_KEY_WALLPAPER_HISTORY, "")
            .orEmpty()
        return decodeSplashWallpaperHistory(raw)
    }

    suspend fun setSplashRandomPoolUris(context: Context, poolUris: List<String>) {
        val encoded = encodeSplashWallpaperHistory(poolUris)
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SPLASH_RANDOM_POOL_URIS] = encoded
        }
        context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(SPLASH_PREFS_KEY_RANDOM_POOL_URIS, encoded)
            .apply()
    }

    fun getSplashRandomPoolUrisSync(context: Context): List<String> {
        val raw = context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .getString(SPLASH_PREFS_KEY_RANDOM_POOL_URIS, "")
            .orEmpty()
        return decodeSplashWallpaperHistory(raw)
    }

    fun isSplashEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SPLASH_ENABLED] ?: false }.distinctUntilChanged() // 默认关闭

    fun getSplashRandomEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SPLASH_RANDOM_ENABLED] ?: false }.distinctUntilChanged()

    fun getSplashIconAnimationEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SPLASH_ICON_ANIMATION_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setSplashEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_SPLASH_ENABLED] = value 
        }
        // 同步到 SharedPreferences
        context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(SPLASH_PREFS_KEY_ENABLED, value).apply()
    }
    
    fun isSplashEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .getBoolean(SPLASH_PREFS_KEY_ENABLED, false)
    }

    suspend fun setSplashRandomEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SPLASH_RANDOM_ENABLED] = value
        }
        context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(SPLASH_PREFS_KEY_RANDOM_ENABLED, value)
            .apply()
    }

    fun isSplashRandomEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .getBoolean(SPLASH_PREFS_KEY_RANDOM_ENABLED, false)
    }

    suspend fun setSplashIconAnimationEnabled(context: Context, value: Boolean) {
        editSettingsAndCommitPrefs(
            context, SPLASH_PREFS,
            editSettings = { this[KEY_SPLASH_ICON_ANIMATION_ENABLED] = value },
            editPrefs = { putBoolean(SPLASH_PREFS_KEY_ICON_ANIMATION_ENABLED, value) },
        )
    }

    fun isSplashIconAnimationEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .getBoolean(SPLASH_PREFS_KEY_ICON_ANIMATION_ENABLED, true)
    }

    fun getSplashAlignment(context: Context, isTablet: Boolean): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            if (isTablet) {
                preferences[KEY_SPLASH_ALIGNMENT_TABLET] ?: 0f
            } else {
                preferences[KEY_SPLASH_ALIGNMENT_MOBILE] ?: 0f
            }
        }.distinctUntilChanged()

    suspend fun setSplashAlignment(context: Context, isTablet: Boolean, bias: Float) {
        val coerced = bias.coerceIn(-1f, 1f)
        context.settingsDataStore.edit { preferences ->
            val key = if (isTablet) KEY_SPLASH_ALIGNMENT_TABLET else KEY_SPLASH_ALIGNMENT_MOBILE
            preferences[key] = coerced
        }
        val prefsKey = if (isTablet) SPLASH_PREFS_KEY_ALIGNMENT_TABLET else SPLASH_PREFS_KEY_ALIGNMENT_MOBILE
        context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(prefsKey, coerced)
            .apply()
    }

    fun getSplashAlignmentSync(context: Context, isTablet: Boolean): Float {
        val prefsKey = if (isTablet) SPLASH_PREFS_KEY_ALIGNMENT_TABLET else SPLASH_PREFS_KEY_ALIGNMENT_MOBILE
        return context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .getFloat(prefsKey, 0f)
    }

    fun getSplashScale(context: Context, isTablet: Boolean): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            val key = if (isTablet) KEY_SPLASH_SCALE_TABLET else KEY_SPLASH_SCALE_MOBILE
            sanitizeSplashWallpaperScale(preferences[key] ?: 1f)
        }.distinctUntilChanged()

    suspend fun setSplashScale(context: Context, isTablet: Boolean, scale: Float) {
        val coerced = sanitizeSplashWallpaperScale(scale)
        context.settingsDataStore.edit { preferences ->
            val key = if (isTablet) KEY_SPLASH_SCALE_TABLET else KEY_SPLASH_SCALE_MOBILE
            preferences[key] = coerced
        }
        val prefsKey = if (isTablet) SPLASH_PREFS_KEY_SCALE_TABLET else SPLASH_PREFS_KEY_SCALE_MOBILE
        context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(prefsKey, coerced)
            .apply()
    }

    fun getSplashScaleSync(context: Context, isTablet: Boolean): Float {
        val prefsKey = if (isTablet) SPLASH_PREFS_KEY_SCALE_TABLET else SPLASH_PREFS_KEY_SCALE_MOBILE
        return sanitizeSplashWallpaperScale(
            context.getSharedPreferences(SPLASH_PREFS, Context.MODE_PRIVATE)
                .getFloat(prefsKey, 1f)
        )
    }


    
    //  同步读取当前图标设置（用于 Application 启动时同步）
    fun getAppIconSync(context: Context): String {
        return normalizeAppIconKey(
            context.getSharedPreferences("app_icon_cache", Context.MODE_PRIVATE)
                .getString("current_icon", DEFAULT_APP_ICON_KEY)
        )
    }

    fun getAppIconAppearanceSync(context: Context): AppIconAppearance {
        val storedValue = context.getSharedPreferences("app_icon_cache", Context.MODE_PRIVATE)
            .getInt("appearance", AppIconAppearance.FOLLOW_SYSTEM.storedValue)
        return resolveAppIconAppearance(storedValue)
    }

    fun isAppIconDarkOverrideEnabledSync(context: Context): Boolean =
        context.getSharedPreferences("app_icon_cache", Context.MODE_PRIVATE)
            .getBoolean("dark_icon_override_enabled", false)

    fun getAppIconDarkSync(context: Context): String {
        val prefs = context.getSharedPreferences("app_icon_cache", Context.MODE_PRIVATE)
        val raw = prefs.getString("dark_icon", null) ?: prefs.getString("current_icon", DEFAULT_APP_ICON_KEY)
        return normalizeAppIconKey(raw)
    }

    fun isSystemNightMode(context: Context): Boolean =
        (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    fun getEffectiveAppIconSync(context: Context): String = resolveEffectiveAppIconKey(
        lightIconKey = getAppIconSync(context),
        darkIconOverrideEnabled = isAppIconDarkOverrideEnabledSync(context),
        darkIconKey = getAppIconDarkSync(context),
        isNightMode = isSystemNightMode(context),
    )

    //  [新增] --- 底部栏样式 ---
    fun getBottomBarFloating(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_BOTTOM_BAR_FLOATING] ?: false }.distinctUntilChanged()

    suspend fun setBottomBarFloating(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_BOTTOM_BAR_FLOATING] = value }
    }

    fun getNavigationIconCrossScaleEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_NAVIGATION_ICON_CROSS_SCALE_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setNavigationIconCrossScaleEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_NAVIGATION_ICON_CROSS_SCALE_ENABLED] = value
        }
    }

    private val searchLandingSectionKeys = listOf(
        booleanPreferencesKey("search_hot_control_visible"),
        booleanPreferencesKey("search_history_control_visible"),
        booleanPreferencesKey("search_discover_control_visible"),
    )

    fun getSearchLandingSectionVisible(context: Context, index: Int): Flow<Boolean> =
        context.settingsDataStore.data.map { it[searchLandingSectionKeys[index]] ?: true }.distinctUntilChanged()

    suspend fun setSearchLandingSectionVisible(context: Context, index: Int, visible: Boolean) {
        context.settingsDataStore.edit { it[searchLandingSectionKeys[index]] = visible }
    }

    fun getSearchHotSectionEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SEARCH_HOT_SECTION_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setSearchHotSectionEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_SEARCH_HOT_SECTION_ENABLED] = value }
    }

    internal fun resolveSearchDiscoverSectionEnabled(preferences: Preferences): Boolean =
        preferences[KEY_SEARCH_DISCOVER_SECTION_ENABLED] ?: true

    internal fun resolveSearchSuggestionsEnabled(preferences: Preferences): Boolean =
        preferences[KEY_SEARCH_SUGGESTIONS_ENABLED] ?: true

    fun getSearchSuggestionsEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map(::resolveSearchSuggestionsEnabled)

    suspend fun setSearchSuggestionsEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SEARCH_SUGGESTIONS_ENABLED] = value
        }
    }

    fun getSearchDiscoverSectionEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map(::resolveSearchDiscoverSectionEnabled)

    suspend fun setSearchDiscoverSectionEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SEARCH_DISCOVER_SECTION_ENABLED] = value
        }
    }
    
    //  [新增] --- 底栏显示模式 (0=图标+文字, 1=仅图标, 2=仅文字) ---
    fun getBottomBarLabelMode(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_BOTTOM_BAR_LABEL_MODE] ?: 0 }.distinctUntilChanged()  // 默认图标+文字

    suspend fun setBottomBarLabelMode(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_BOTTOM_BAR_LABEL_MODE] = value }
    }

    //  [新增] --- 顶部标签显示模式 (0=图标+文字, 1=仅图标, 2=仅文字) ---
    fun getTopTabLabelMode(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_TOP_TAB_LABEL_MODE] ?: TopTabLabelMode.TEXT_ONLY }.distinctUntilChanged()

    fun getPartitionSideRailOnRight(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PARTITION_SIDE_RAIL_ON_RIGHT] ?: false }.distinctUntilChanged()

    suspend fun setPartitionSideRailOnRight(context: Context, onRight: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_PARTITION_SIDE_RAIL_ON_RIGHT] = onRight }
    }

    suspend fun setTopTabLabelMode(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_TOP_TAB_LABEL_MODE] = value }
    }

    fun getHideTopTabs(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HIDE_TOP_TABS] ?: false }
        .distinctUntilChanged()

    suspend fun setHideTopTabs(context: Context, hide: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_HIDE_TOP_TABS] = hide }
    }

    fun getHomeTopRightAction(context: Context): Flow<HomeTopRightAction> = context.settingsDataStore.data
        .map { preferences ->
            HomeTopRightAction.fromValue(
                preferences[KEY_HOME_TOP_RIGHT_ACTION] ?: HomeTopRightAction.SETTINGS.value
            )
        }.distinctUntilChanged()

    suspend fun setHomeTopRightAction(context: Context, action: HomeTopRightAction) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_TOP_RIGHT_ACTION] = action.value
        }
    }

    fun getHomeAvatarDrawerEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HOME_AVATAR_DRAWER_ENABLED] ?: false }
        .distinctUntilChanged()

    suspend fun setHomeAvatarDrawerEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_AVATAR_DRAWER_ENABLED] = enabled
        }
    }

    fun getHomeTopTabSwipeDrawerEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HOME_TOP_TAB_SWIPE_DRAWER_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setHomeTopTabSwipeDrawerEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_TOP_TAB_SWIPE_DRAWER_ENABLED] = enabled
        }
    }

    fun getHomeTopLayoutOrder(context: Context): Flow<HomeTopLayoutOrder> = context.settingsDataStore.data
        .map { preferences ->
            HomeTopLayoutOrder.fromValue(
                preferences[KEY_HOME_TOP_LAYOUT_ORDER] ?: HomeTopLayoutOrder.SEARCH_THEN_TABS.value
            )
        }.distinctUntilChanged()

    suspend fun setHomeTopLayoutOrder(context: Context, order: HomeTopLayoutOrder) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_TOP_LAYOUT_ORDER] = order.value
        }
    }

    //  [新增] --- 顶部标签顺序配置 ---
    fun getTopTabOrder(context: Context): Flow<List<String>> = context.settingsDataStore.data.map { prefs ->
        val orderString = prefs[KEY_TOP_TAB_ORDER] ?: DEFAULT_TOP_TAB_ORDER
        orderString.split(",").filter { it.isNotBlank() }
    }.distinctUntilChanged()

    suspend fun setTopTabOrder(context: Context, order: List<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_TOP_TAB_ORDER] = order.joinToString(",")
        }
    }

    suspend fun setTopTabConfiguration(context: Context, order: List<String>, visible: Set<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_TOP_TAB_ORDER] = order.joinToString(",")
            prefs[KEY_TOP_TAB_VISIBLE_TABS] = visible.joinToString(",")
        }
    }

    //  [新增] --- 顶部标签可见项配置 ---
    fun getTopTabVisibleTabs(context: Context): Flow<Set<String>> = context.settingsDataStore.data.map { prefs ->
        val tabsString = prefs[KEY_TOP_TAB_VISIBLE_TABS] ?: DEFAULT_TOP_TAB_VISIBLE
        tabsString.split(",").filter { it.isNotBlank() }.toSet()
    }.distinctUntilChanged()

    suspend fun setTopTabVisibleTabs(context: Context, tabs: Set<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_TOP_TAB_VISIBLE_TABS] = tabs.joinToString(",")
        }
    }

    //  搜索结果页分类栏顺序
    fun getSearchFilterTabOrder(context: Context): Flow<List<String>> =
        context.settingsDataStore.data.map { prefs ->
            val orderString = prefs[KEY_SEARCH_FILTER_TAB_ORDER] ?: DEFAULT_SEARCH_FILTER_TAB_ORDER
            val effectiveOrder = if (orderString == LEGACY_DEFAULT_SEARCH_FILTER_TAB_ORDER) {
                DEFAULT_SEARCH_FILTER_TAB_ORDER
            } else orderString
            effectiveOrder.split(",").filter { it.isNotBlank() }
        }.distinctUntilChanged()

    suspend fun setSearchFilterTabOrder(context: Context, order: List<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_SEARCH_FILTER_TAB_ORDER] = order.joinToString(",")
        }
    }

    fun getDynamicTabVisibleTabs(context: Context): Flow<Set<String>> = context.settingsDataStore.data.map { prefs ->
        val tabsString = prefs[KEY_DYNAMIC_TAB_VISIBLE_TABS] ?: DEFAULT_DYNAMIC_TAB_VISIBLE
        tabsString.split(",").filter { it.isNotBlank() }.map { if (it == "up") "all" else it }.toSet()
    }.distinctUntilChanged()

    suspend fun setDynamicTabVisibleTabs(context: Context, tabs: Set<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DYNAMIC_TAB_VISIBLE_TABS] = tabs.joinToString(",")
        }
    }

    /** 动态栏位顺序：id 用逗号连接，缺失的 id 按默认顺序排在后面。 */
    fun getDynamicTabOrder(context: Context): Flow<List<String>> = context.settingsDataStore.data.map { prefs ->
        val orderString = prefs[KEY_DYNAMIC_TAB_ORDER] ?: DEFAULT_DYNAMIC_TAB_ORDER
        orderString.split(",").filter { it.isNotBlank() }.map { if (it == "up") "all" else it }.distinct()
    }.distinctUntilChanged()

    suspend fun setDynamicTabOrder(context: Context, order: List<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DYNAMIC_TAB_ORDER] = order.joinToString(",")
        }
    }

    fun getDynamicImagePreviewTextVisible(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { prefs ->
            prefs[KEY_DYNAMIC_IMAGE_PREVIEW_TEXT_VISIBLE] ?: true
        }.distinctUntilChanged()

    suspend fun setDynamicImagePreviewTextVisible(context: Context, visible: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DYNAMIC_IMAGE_PREVIEW_TEXT_VISIBLE] = visible
        }
    }

    /**
     *  动态详情图文图片展示
     * - 0: 展开大图（默认，按正文段落整宽展开）
     * - 1: 缩略图（九宫格，便于更快看到评论）
     */
    enum class DynamicDetailImageLayout(val value: Int, private val defaultLabel: String) {
        EXPANDED(0, "展开大图"),
        THUMBNAIL(1, "缩略图");
    val label: String
        get() = when (this) {
            EXPANDED -> R.string.w17_dyn_img_full
            THUMBNAIL -> R.string.w17_dyn_img_thumb
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
            fun fromValue(value: Int): DynamicDetailImageLayout =
                entries.find { it.value == value } ?: EXPANDED
        }
    }

    private const val DYNAMIC_DETAIL_IMAGE_LAYOUT_PREFS = "dynamic_detail_image_layout_cache"
    private const val CACHE_KEY_DYNAMIC_DETAIL_IMAGE_LAYOUT = "layout"

    @Volatile
    private var dynamicDetailImageLayoutMemoryCache: DynamicDetailImageLayout? = null

    private fun dynamicDetailImageLayoutPrefs(context: Context) =
        context.getSharedPreferences(DYNAMIC_DETAIL_IMAGE_LAYOUT_PREFS, Context.MODE_PRIVATE)

    private fun cacheDynamicDetailImageLayout(context: Context, layout: DynamicDetailImageLayout) {
        if (dynamicDetailImageLayoutMemoryCache == layout) return
        dynamicDetailImageLayoutMemoryCache = layout
        dynamicDetailImageLayoutPrefs(context)
            .edit()
            .putInt(CACHE_KEY_DYNAMIC_DETAIL_IMAGE_LAYOUT, layout.value)
            .apply()
    }

    /**
     * 同步读取当前图片布局，供详情页首帧使用，避免 DataStore 异步到达前闪一下默认展开布局。
     */
    fun peekDynamicDetailImageLayout(context: Context): DynamicDetailImageLayout {
        dynamicDetailImageLayoutMemoryCache?.let { return it }
        val layout = DynamicDetailImageLayout.fromValue(
            dynamicDetailImageLayoutPrefs(context)
                .getInt(CACHE_KEY_DYNAMIC_DETAIL_IMAGE_LAYOUT, DynamicDetailImageLayout.EXPANDED.value)
        )
        dynamicDetailImageLayoutMemoryCache = layout
        return layout
    }

    fun getDynamicDetailImageLayout(context: Context): Flow<DynamicDetailImageLayout> =
        context.settingsDataStore.data.map { prefs ->
            DynamicDetailImageLayout.fromValue(prefs[KEY_DYNAMIC_DETAIL_IMAGE_LAYOUT] ?: 0)
        }
            .distinctUntilChanged()
            .onEach { layout ->
                cacheDynamicDetailImageLayout(context, layout)
            }

    suspend fun setDynamicDetailImageLayout(context: Context, layout: DynamicDetailImageLayout) {
        cacheDynamicDetailImageLayout(context, layout)
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DYNAMIC_DETAIL_IMAGE_LAYOUT] = layout.value
        }
    }

    /**
     * When true, the dynamic Tab top bar collapses as soon as the feed leaves the top.
     * Default false: keep the Tab bar pinned (horizontal UP list still collapses separately).
     */
    fun getDynamicTopBarCollapseOnScroll(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { prefs ->
            prefs[KEY_DYNAMIC_TOP_BAR_COLLAPSE_ON_SCROLL] ?: false
        }.distinctUntilChanged()

    suspend fun setDynamicTopBarCollapseOnScroll(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DYNAMIC_TOP_BAR_COLLAPSE_ON_SCROLL] = enabled
        }
    }

    /**
     * 动态顶栏操作坞（布局切换/发布/折叠开关）是否处于折叠态。
     * 默认展开；折叠后跨冷启动与版本更新保持。
     */
    fun getDynamicTopActionsCollapsed(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { prefs ->
            prefs[KEY_DYNAMIC_TOP_ACTIONS_COLLAPSED] ?: false
        }.distinctUntilChanged()

    suspend fun setDynamicTopActionsCollapsed(context: Context, collapsed: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DYNAMIC_TOP_ACTIONS_COLLAPSED] = collapsed
        }
    }

    private fun liveFavoriteTagsKey(accountMid: Long?) = if ((accountMid ?: 0L) > 0L) {
        stringPreferencesKey("live_favorite_tags_$accountMid")
    } else KEY_LIVE_FAVORITE_TAGS

    fun getLiveFavoriteTags(context: Context, accountMid: Long? = null): Flow<List<LiveFavoriteTagEntry>> = context.settingsDataStore.data.map { prefs ->
        val raw = prefs[liveFavoriteTagsKey(accountMid)].orEmpty()
        if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching { Json.decodeFromString<List<LiveFavoriteTagEntry>>(raw) }.getOrDefault(emptyList())
        }
    }.distinctUntilChanged()

    suspend fun setLiveFavoriteTags(context: Context, tags: List<LiveFavoriteTagEntry>, accountMid: Long? = null) {
        val normalized = tags
            .filter { it.parentAreaId > 0 && it.areaId >= 0 && it.title.isNotBlank() }
            .distinctBy { it.parentAreaId to it.areaId }
        context.settingsDataStore.edit { prefs ->
            prefs[liveFavoriteTagsKey(accountMid)] = if (normalized.isEmpty()) {
                ""
            } else {
                Json.encodeToString(normalized)
            }
        }
    }
    
    //  [新增] --- 搜索框模糊效果 ---
    fun getHeaderBlurEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            val mode = resolveHomeHeaderBlurModePreference(
                rawMode = preferences[KEY_HOME_HEADER_BLUR_MODE],
                legacyEnabled = preferences[KEY_HEADER_BLUR_ENABLED]
            )
            mode != HomeHeaderBlurMode.ALWAYS_OFF
        }
        .distinctUntilChanged()

    suspend fun setHeaderBlurEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HEADER_BLUR_ENABLED] = value
            preferences[KEY_HOME_HEADER_BLUR_MODE] = if (value) {
                HomeHeaderBlurMode.FOLLOW_PRESET.value
            } else {
                HomeHeaderBlurMode.ALWAYS_OFF.value
            }
            if (value) {
                preferences[KEY_PROGRESSIVE_TOP_BLUR_ENABLED] = false
            }
        }
    }

    fun getProgressiveTopBlurEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_PROGRESSIVE_TOP_BLUR_ENABLED] ?: false
        }
        .distinctUntilChanged()

    suspend fun setProgressiveTopBlurEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PROGRESSIVE_TOP_BLUR_ENABLED] = value
            if (value) {
                preferences[KEY_HEADER_BLUR_ENABLED] = false
                preferences[KEY_HOME_HEADER_BLUR_MODE] = HomeHeaderBlurMode.ALWAYS_OFF.value
            }
        }
    }

    fun getProgressiveTopFadeEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_PROGRESSIVE_TOP_FADE_ENABLED] ?: true
        }
        .distinctUntilChanged()

    suspend fun setProgressiveTopFadeEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PROGRESSIVE_TOP_FADE_ENABLED] = value
        }
    }

    suspend fun setTopBarVisualEffects(
        context: Context,
        headerBlurEnabled: Boolean,
        progressiveTopBlurEnabled: Boolean
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HEADER_BLUR_ENABLED] = headerBlurEnabled
            preferences[KEY_PROGRESSIVE_TOP_BLUR_ENABLED] = progressiveTopBlurEnabled
            preferences[KEY_HOME_HEADER_BLUR_MODE] = if (headerBlurEnabled) {
                HomeHeaderBlurMode.FOLLOW_PRESET.value
            } else {
                HomeHeaderBlurMode.ALWAYS_OFF.value
            }
        }
    }

    fun getHomeHeaderBlurMode(context: Context): Flow<HomeHeaderBlurMode> = context.settingsDataStore.data
        .map { preferences ->
            resolveHomeHeaderBlurModePreference(
                rawMode = preferences[KEY_HOME_HEADER_BLUR_MODE],
                legacyEnabled = preferences[KEY_HEADER_BLUR_ENABLED]
            )
        }.distinctUntilChanged()

    suspend fun setHomeHeaderBlurMode(context: Context, mode: HomeHeaderBlurMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_HEADER_BLUR_MODE] = mode.value
            preferences[KEY_HEADER_BLUR_ENABLED] = mode != HomeHeaderBlurMode.ALWAYS_OFF
        }
    }
    
    // 首页顶栏保存收起范围及仅回顶恢复策略，保留旧模式数值。
    fun getHomeHeaderCollapseMode(context: Context): Flow<HomeHeaderCollapseMode> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_HOME_HEADER_COLLAPSE_MODE]
                ?.let(HomeHeaderCollapseMode::fromValue)
                ?: HomeHeaderCollapseMode.fromLegacyBoolean(
                    preferences[KEY_HEADER_COLLAPSE_ENABLED] ?: true
                )
        }.distinctUntilChanged()

    suspend fun setHomeHeaderCollapseMode(context: Context, mode: HomeHeaderCollapseMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_HEADER_COLLAPSE_MODE] = mode.value
            preferences[KEY_HEADER_COLLAPSE_ENABLED] = mode.hasAnyCollapse
        }
    }

    fun getShowPgcTimeline(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_SHOW_PGC_TIMELINE] ?: true
        }.distinctUntilChanged()

    suspend fun setShowPgcTimeline(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SHOW_PGC_TIMELINE] = value
        }
    }

    fun getHomeBarHideType(context: Context): Flow<HomeBarHideType> =
        context.settingsDataStore.data.map { preferences ->
            HomeBarHideType.fromValue(
                preferences[KEY_HOME_BAR_HIDE_TYPE] ?: HomeBarHideType.SYNC.value
            )
        }.distinctUntilChanged()

    suspend fun setHomeBarHideType(context: Context, type: HomeBarHideType) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_BAR_HIDE_TYPE] = type.value
        }
    }

    fun getHeaderCollapseEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_HOME_HEADER_COLLAPSE_MODE]
                ?.let(HomeHeaderCollapseMode::fromValue)
                ?.hasAnyCollapse
                ?: (preferences[KEY_HEADER_COLLAPSE_ENABLED] ?: true)
        }.distinctUntilChanged()

    suspend fun setHeaderCollapseEnabled(context: Context, value: Boolean) {
        setHomeHeaderCollapseMode(
            context,
            resolveHomeHeaderCollapseModeForTopBarHide(value),
        )
    }
    
    //  [新增] --- 底栏模糊效果 ---
    fun getBottomBarBlurEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_BOTTOM_BAR_BLUR_ENABLED] ?: false }
        .distinctUntilChanged()

    suspend fun setBottomBarBlurEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_BOTTOM_BAR_BLUR_ENABLED] = value }
    }

    suspend fun setBottomBarVisualEffects(
        context: Context,
        blurEnabled: Boolean,
        liquidGlassEnabled: Boolean
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_BOTTOM_BAR_BLUR_ENABLED] = blurEnabled
            preferences[KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED] = liquidGlassEnabled
            if (blurEnabled) {
                val currentScenes = com.android.purebilibili.core.ui.AppLiquidGlassSettings(
                    preferences[KEY_LIQUID_GLASS_SCENES_DISABLED] ?: 0
                )
                preferences[KEY_LIQUID_GLASS_SCENES_DISABLED] = currentScenes
                    .withEnabled(com.android.purebilibili.core.ui.AppLiquidGlassScene.BOTTOM_DOCK, false)
                    .disabledMask
            }
        }
    }
    
    //  [New] --- Liquid Glass Effect ---

    private val KEY_LIQUID_GLASS_STYLE = intPreferencesKey("liquid_glass_style")

    fun getLiquidGlassEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            val legacy = preferences[KEY_LIQUID_GLASS_ENABLED] ?: true
            val bottom = preferences[KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED] ?: legacy
            bottom
        }.distinctUntilChanged()

    suspend fun setLiquidGlassEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LIQUID_GLASS_ENABLED] = value
            preferences[KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED] = value
        }
    }

    fun getTopBarLiquidGlassEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_TOP_BAR_LIQUID_GLASS_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setTopBarLiquidGlassEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_TOP_BAR_LIQUID_GLASS_ENABLED] = value
        }
    }

    fun getHomeSearchLiquidGlassEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED]
                ?: (preferences[KEY_TOP_BAR_LIQUID_GLASS_ENABLED] ?: false)
        }.distinctUntilChanged()

    suspend fun setHomeSearchLiquidGlassEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED] = value
        }
    }

    fun getBottomBarLiquidGlassEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED] ?: (preferences[KEY_LIQUID_GLASS_ENABLED] ?: false)
        }.distinctUntilChanged()

    suspend fun setBottomBarLiquidGlassEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED] = value
        }
    }

    private fun Preferences.usesSideDockSearchDefaults(): Boolean =
        PhoneDockPlacement.fromValue(this[phoneDockPlacementPreferencesKey]) != PhoneDockPlacement.Horizontal

    fun getBottomBarSearchEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_BOTTOM_BAR_SEARCH_ENABLED] ?: preferences.usesSideDockSearchDefaults() }.distinctUntilChanged()

    fun getKeepHomeTopSearchWithBottomSearch(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_KEEP_HOME_TOP_SEARCH] ?: preferences.usesSideDockSearchDefaults() }.distinctUntilChanged()

    suspend fun setKeepHomeTopSearchWithBottomSearch(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_KEEP_HOME_TOP_SEARCH] = value }
    }

    suspend fun setBottomBarSearchEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_BOTTOM_BAR_SEARCH_ENABLED] = value
        }
    }

    /** 底栏搜索改为弹出面板；默认关闭，保持原有跳转搜索页的行为。 */
    internal fun resolveBottomBarSearchPanelEnabled(preferences: Preferences): Boolean =
        preferences[KEY_BOTTOM_BAR_SEARCH_PANEL_ENABLED] ?: false

    fun getBottomBarSearchPanelEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map(::resolveBottomBarSearchPanelEnabled)

    suspend fun setBottomBarSearchPanelEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_BOTTOM_BAR_SEARCH_PANEL_ENABLED] = value
        }
    }

    fun getListScopedSearchEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_LIST_SCOPED_SEARCH_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setListScopedSearchEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LIST_SCOPED_SEARCH_ENABLED] = value
        }
    }

    fun getBottomBarSearchAutoExpandMode(context: Context): Flow<BottomBarSearchAutoExpandMode> =
        context.settingsDataStore.data
            .map { preferences ->
                BottomBarSearchAutoExpandMode.fromValue(
                    preferences[KEY_BOTTOM_BAR_SEARCH_AUTO_EXPAND_MODE]
                        ?: BottomBarSearchAutoExpandMode.EXPAND_AT_HOME_TOP.value
                )
            }.distinctUntilChanged()

    suspend fun setBottomBarSearchAutoExpandMode(
        context: Context,
        value: BottomBarSearchAutoExpandMode
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_BOTTOM_BAR_SEARCH_AUTO_EXPAND_MODE] = value.value
        }
    }

    fun getBottomBarScrollCompactEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_BOTTOM_BAR_SCROLL_COMPACT_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setBottomBarScrollCompactEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_BOTTOM_BAR_SCROLL_COMPACT_ENABLED] = value }
    }

    fun getBottomBarSearchInsideDock(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_BOTTOM_BAR_SEARCH_INSIDE_DOCK] ?: false }.distinctUntilChanged()

    suspend fun setBottomBarSearchInsideDock(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_BOTTOM_BAR_SEARCH_INSIDE_DOCK] = value }
    }

    fun getLinkedDockMergeOnScrollEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences ->
                preferences[KEY_LINKED_DOCK_MERGE_ON_SCROLL_ENABLED] ?: true
            }.distinctUntilChanged()

    suspend fun setLinkedDockMergeOnScrollEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LINKED_DOCK_MERGE_ON_SCROLL_ENABLED] = value
        }
    }

    fun getBottomBarSearchLayoutMode(context: Context): Flow<BottomBarSearchLayoutMode> =
        context.settingsDataStore.data
            .map { preferences ->
                BottomBarSearchLayoutMode.fromValue(
                    preferences[KEY_BOTTOM_BAR_SEARCH_LAYOUT_MODE]
                        ?: BottomBarSearchLayoutMode.FULL_DOCK.value
                )
            }.distinctUntilChanged()

    suspend fun setBottomBarSearchLayoutMode(
        context: Context,
        value: BottomBarSearchLayoutMode
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_BOTTOM_BAR_SEARCH_LAYOUT_MODE] = value.value
        }
    }

    fun getLiquidGlassScenes(context: Context): Flow<com.android.purebilibili.core.ui.AppLiquidGlassSettings> =
        context.settingsDataStore.data.map {
            com.android.purebilibili.core.ui.AppLiquidGlassSettings(it[KEY_LIQUID_GLASS_SCENES_DISABLED] ?: 0)
        }.distinctUntilChanged()

    suspend fun setLiquidGlassSceneEnabled(context: Context, scene: com.android.purebilibili.core.ui.AppLiquidGlassScene, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            val current = com.android.purebilibili.core.ui.AppLiquidGlassSettings(preferences[KEY_LIQUID_GLASS_SCENES_DISABLED] ?: 0)
            preferences[KEY_LIQUID_GLASS_SCENES_DISABLED] = current.withEnabled(scene, enabled).disabledMask
            if (enabled && scene == com.android.purebilibili.core.ui.AppLiquidGlassScene.BOTTOM_DOCK) {
                preferences[KEY_BOTTOM_BAR_BLUR_ENABLED] = false
            }
        }
    }

    fun getAndroidNativeLiquidGlassEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences ->
                preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED]
                    ?: true
            }
            .distinctUntilChanged()

    fun getLiquidControlsUseThemeColor(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { it[KEY_LIQUID_CONTROLS_USE_THEME_COLOR] ?: false }
            .distinctUntilChanged()

    fun getLiquidSwitchThumbMode(context: Context): Flow<com.android.purebilibili.core.ui.LiquidSwitchThumbMode> =
        context.settingsDataStore.data.map { preferences ->
            com.android.purebilibili.core.ui.LiquidSwitchThumbMode.entries.firstOrNull {
                it.name == preferences[KEY_LIQUID_SWITCH_THUMB_MODE]
            } ?: com.android.purebilibili.core.ui.LiquidSwitchThumbMode.THEME
        }.distinctUntilChanged()

    suspend fun setLiquidSwitchThumbMode(context: Context, value: com.android.purebilibili.core.ui.LiquidSwitchThumbMode) {
        context.settingsDataStore.edit { it[KEY_LIQUID_SWITCH_THUMB_MODE] = value.name }
    }

    suspend fun setLiquidControlsUseThemeColor(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_LIQUID_CONTROLS_USE_THEME_COLOR] = value }
    }

    suspend fun setAndroidNativeLiquidGlassEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED] = value
            if (value) {
                preferences[KEY_BOTTOM_BAR_BLUR_ENABLED] = false
                preferences[KEY_HEADER_BLUR_ENABLED] = false
                preferences[KEY_HOME_HEADER_BLUR_MODE] = HomeHeaderBlurMode.ALWAYS_OFF.value
            }
        }
    }

    
    fun getLiquidGlassStyle(context: Context): Flow<LiquidGlassStyle> = context.settingsDataStore.data
        .map { preferences ->
            LiquidGlassStyle.fromValue(
                preferences[KEY_LIQUID_GLASS_STYLE] ?: LiquidGlassStyle.SUKISU.value
            )
        }.distinctUntilChanged()

    suspend fun setLiquidGlassStyle(context: Context, style: LiquidGlassStyle) {
        context.settingsDataStore.edit { preferences ->
            val mode = resolveLegacyLiquidGlassMode(style)
            val strength = resolveDefaultLiquidGlassStrength(mode)
            preferences[KEY_LIQUID_GLASS_STYLE] = style.value
            preferences[KEY_LIQUID_GLASS_MODE] = mode.value
            preferences[KEY_LIQUID_GLASS_STRENGTH] = strength
            preferences[KEY_LIQUID_GLASS_PROGRESS] = resolveLegacyLiquidGlassProgress(mode, strength)
        }
    }

    fun getLiquidGlassMode(context: Context): Flow<LiquidGlassMode> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_LIQUID_GLASS_MODE]
                ?.let(LiquidGlassMode::fromValue)
                ?: resolveLegacyLiquidGlassMode(
                    LiquidGlassStyle.fromValue(
                        preferences[KEY_LIQUID_GLASS_STYLE] ?: LiquidGlassStyle.SUKISU.value
                    )
                )
        }.distinctUntilChanged()

    suspend fun setLiquidGlassMode(context: Context, mode: LiquidGlassMode) {
        context.settingsDataStore.edit { preferences ->
            val strength = normalizeLiquidGlassStrength(
                preferences[KEY_LIQUID_GLASS_STRENGTH] ?: resolveDefaultLiquidGlassStrength(mode)
            )
            val progress = resolveLegacyLiquidGlassProgress(mode, strength)
            preferences[KEY_LIQUID_GLASS_MODE] = mode.value
            preferences[KEY_LIQUID_GLASS_STRENGTH] = strength
            preferences[KEY_LIQUID_GLASS_PROGRESS] = progress
            preferences[KEY_LIQUID_GLASS_STYLE] = resolveLegacyLiquidGlassStyleFromProgress(progress).value
        }
    }

    fun getLiquidGlassStrength(context: Context): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            val mode = preferences[KEY_LIQUID_GLASS_MODE]
                ?.let(LiquidGlassMode::fromValue)
                ?: LiquidGlassMode.BALANCED
            normalizeLiquidGlassStrength(
                preferences[KEY_LIQUID_GLASS_STRENGTH]
                    ?: resolveDefaultLiquidGlassStrength(mode)
            )
        }.distinctUntilChanged()

    suspend fun setLiquidGlassStrength(context: Context, strength: Float) {
        context.settingsDataStore.edit { preferences ->
            val normalizedStrength = normalizeLiquidGlassStrength(strength)
            val mode = preferences[KEY_LIQUID_GLASS_MODE]
                ?.let(LiquidGlassMode::fromValue)
                ?: LiquidGlassMode.BALANCED
            val progress = resolveLegacyLiquidGlassProgress(mode, normalizedStrength)
            preferences[KEY_LIQUID_GLASS_STRENGTH] = normalizedStrength
            preferences[KEY_LIQUID_GLASS_PROGRESS] = progress
            preferences[KEY_LIQUID_GLASS_MODE] = mode.value
            preferences[KEY_LIQUID_GLASS_STYLE] = resolveLegacyLiquidGlassStyleFromProgress(progress).value
        }
    }

    fun getLiquidGlassProgress(context: Context): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            resolveStoredLiquidGlassProgress(
                progress = preferences[KEY_LIQUID_GLASS_PROGRESS],
                legacyModeValue = preferences[KEY_LIQUID_GLASS_MODE],
                legacyStrength = preferences[KEY_LIQUID_GLASS_STRENGTH],
                legacyStyleValue = preferences[KEY_LIQUID_GLASS_STYLE],
            )
        }.distinctUntilChanged()

    suspend fun setLiquidGlassProgress(context: Context, progress: Float) {
        context.settingsDataStore.edit { preferences ->
            val normalizedProgress = normalizeLiquidGlassProgress(progress)
            preferences[KEY_LIQUID_GLASS_PROGRESS] = normalizedProgress
            preferences[KEY_LIQUID_GLASS_MODE] = resolveLiquidGlassModeFromProgress(normalizedProgress).value
            preferences[KEY_LIQUID_GLASS_STRENGTH] = resolveLiquidGlassStrengthFromProgress(normalizedProgress)
            preferences[KEY_LIQUID_GLASS_STYLE] = resolveLegacyLiquidGlassStyleFromProgress(normalizedProgress).value
        }
    }

    fun getLiquidGlassPreviewImageUri(context: Context): Flow<String?> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_LIQUID_GLASS_PREVIEW_IMAGE_URI]?.takeIf(String::isNotBlank)
        }.distinctUntilChanged()

    suspend fun setLiquidGlassPreviewImageUri(context: Context, uri: String?) {
        context.settingsDataStore.edit { preferences ->
            val normalizedUri = uri?.trim()?.takeIf(String::isNotEmpty)
            if (normalizedUri == null) {
                preferences.remove(KEY_LIQUID_GLASS_PREVIEW_IMAGE_URI)
            } else {
                preferences[KEY_LIQUID_GLASS_PREVIEW_IMAGE_URI] = normalizedUri
            }
        }
    }

    fun getLiquidGlassAdvancedSettings(context: Context): Flow<LiquidGlassAdvancedSettings> =
        context.settingsDataStore.data.map { preferences ->
            resolveLiquidGlassAdvancedSettings(
                presetValue = preferences[KEY_LIQUID_GLASS_ADVANCED_PRESET],
                progressiveBlurRadius = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS],
                progressiveBlurExtent = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT],
                progressiveBlurCurve = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE],
                contentReadability = preferences[KEY_LIQUID_GLASS_CONTENT_READABILITY],
                chromaticAberration = preferences[KEY_LIQUID_GLASS_CHROMATIC_ABERRATION],
                contentDistortion = preferences[KEY_LIQUID_GLASS_CONTENT_DISTORTION],
            )
        }.distinctUntilChanged()

    suspend fun setLiquidGlassAdvancedSettings(
        context: Context,
        settings: LiquidGlassAdvancedSettings,
        presetProgress: Float? = null,
    ) {
        context.settingsDataStore.edit { preferences ->
            // 一键预设同时提交材质与高级参数，避免出现半套配方。
            presetProgress?.let { progress ->
                val normalized = normalizeLiquidGlassProgress(progress)
                preferences[KEY_LIQUID_GLASS_PROGRESS] = normalized
                preferences[KEY_LIQUID_GLASS_MODE] = resolveLiquidGlassModeFromProgress(normalized).value
                preferences[KEY_LIQUID_GLASS_STRENGTH] = resolveLiquidGlassStrengthFromProgress(normalized)
                preferences[KEY_LIQUID_GLASS_STYLE] = resolveLegacyLiquidGlassStyleFromProgress(normalized).value
                if (settings.preset == LiquidGlassAdvancedPreset.CLASSIC_FROSTED) {
                    preferences[com.android.purebilibili.core.store.home.glassDockMotionStylePreferencesKey] =
                        com.android.purebilibili.core.store.home.GlassMotionStyle.STANDARD.value
                    preferences[com.android.purebilibili.core.store.home.glassPopupMotionStylePreferencesKey] =
                        com.android.purebilibili.core.store.home.GlassMotionStyle.STANDARD.value
                }
            }
            preferences[KEY_LIQUID_GLASS_ADVANCED_PRESET] = settings.preset.value
            preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS] =
                normalizeLiquidGlassAdvancedValue(settings.progressiveBlurRadius, 0.5f)
            preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT] =
                normalizeLiquidGlassAdvancedValue(settings.progressiveBlurExtent, 0.75f)
            preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE] =
                normalizeLiquidGlassAdvancedValue(settings.progressiveBlurCurve, 0.5f)
            preferences[KEY_LIQUID_GLASS_CONTENT_READABILITY] =
                normalizeLiquidGlassAdvancedValue(settings.contentReadability, 0.62f)
            preferences[KEY_LIQUID_GLASS_CHROMATIC_ABERRATION] =
                normalizeLiquidGlassAdvancedValue(settings.chromaticAberration, 0.56f)
            preferences[KEY_LIQUID_GLASS_CONTENT_DISTORTION] =
                normalizeLiquidGlassAdvancedValue(settings.contentDistortion, 0.45f)
        }
    }

    //  [修复] --- 模糊强度 (THIN, THICK, APPLE_DOCK) ---
    fun getBlurIntensity(context: Context): Flow<BlurIntensity> = context.settingsDataStore.data
        .map { preferences ->
            when (preferences[KEY_BLUR_INTENSITY]) {
                "THICK" -> BlurIntensity.THICK
                "APPLE_DOCK" -> BlurIntensity.APPLE_DOCK  //  修复：添加 APPLE_DOCK 支持
                else -> BlurIntensity.THIN  // 默认标准
            }
        }
        .distinctUntilChanged()

    //  [新增] 获取底栏可见项目
    fun getVisibleBottomBarItems(context: Context): Flow<Set<String>> = context.settingsDataStore.data
        .map { preferences ->
            val itemsString = preferences[KEY_BOTTOM_BAR_VISIBLE_TABS]
            if (itemsString.isNullOrEmpty()) {
                // 默认可见项
                setOf("HOME", "DYNAMIC", "STORY", "HISTORY", "PROFILE") 
            } else {
                itemsString.split(",").toSet()
            }
        }.distinctUntilChanged()

    private fun normalizeBottomBarColorItemId(rawId: String): String {
        val id = rawId.trim()
        if (id.isBlank()) return ""
        return when (id.lowercase()) {
            "home" -> "HOME"
            "dynamic" -> "DYNAMIC"
            "story", "shortvideo", "short_video" -> "STORY"
            "history" -> "HISTORY"
            "profile", "mine", "my" -> "PROFILE"
            "favorite", "favourite" -> "FAVORITE"
            "favorite_subscribed", "favoritesubscribed" -> "FAVORITE_SUBSCRIBED"
            "subscriptions", "subscription", "rss" -> "SUBSCRIPTIONS"
            "live" -> "LIVE"
            "watchlater", "watch_later" -> "WATCHLATER"
            "settings" -> "SETTINGS"
            "plugins", "plugin", "plugin_center" -> "PLUGINS"
            else -> id.uppercase()
        }
    }

    private fun parseBottomBarItemColors(colorString: String): Map<String, Int> {
        if (colorString.isBlank()) return emptyMap()
        return colorString.split(",").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size != 2) return@mapNotNull null
            val itemId = normalizeBottomBarColorItemId(parts[0])
            if (itemId.isBlank()) return@mapNotNull null
            itemId to (parts[1].trim().toIntOrNull() ?: 0)
        }.toMap()
    }

    //  [新增] 获取底栏项目颜色配置
    fun getBottomBarItemColors(context: Context): Flow<Map<String, Int>> = context.settingsDataStore.data
        .map { preferences -> parseBottomBarItemColors(preferences[KEY_BOTTOM_BAR_ITEM_COLORS] ?: "") }.distinctUntilChanged()

    fun getBottomBarItemLabels(context: Context): Flow<Map<String, String>> =
        NavigationSettingsStore.observeBottomBarItemLabels(context)

    suspend fun setBlurIntensity(context: Context, intensity: BlurIntensity) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_BLUR_INTENSITY] = intensity.name
        }
    }
    
    // ==========  弹幕设置 ==========
    
    private const val DANMAKU_DEFAULTS_VERSION = 6
    // v4: restore navigation icon cross-scale as the default without resetting other visual choices.
    private const val HOME_VISUAL_DEFAULTS_VERSION = 4
    private const val DEFAULT_DANMAKU_OPACITY = DANMAKU_DEFAULT_OPACITY
    private const val DEFAULT_DANMAKU_FONT_SCALE =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_FONT_SCALE
    private const val DEFAULT_DANMAKU_SPEED =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_SPEED
    private const val DEFAULT_DANMAKU_AREA =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_DISPLAY_AREA
    private const val DEFAULT_DANMAKU_FONT_WEIGHT =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_FONT_WEIGHT
    private const val DEFAULT_DANMAKU_STROKE_WIDTH =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_STROKE_WIDTH
    private const val DEFAULT_DANMAKU_LINE_HEIGHT =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_LINE_HEIGHT
    private const val DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_SCROLL_DURATION_SECONDS
    private const val DEFAULT_DANMAKU_STATIC_DURATION_SECONDS =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_STATIC_DURATION_SECONDS
    private const val DEFAULT_DANMAKU_DUPLICATE_MERGE_WINDOW_MS =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_DUPLICATE_MERGE_WINDOW_MS
    private const val DEFAULT_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD =
        com.android.purebilibili.feature.video.danmaku.DANMAKU_DEFAULT_DUPLICATE_MERGE_COUNT_THRESHOLD

    private fun normalizeDanmakuFontWeight(value: Int?): Int {
        return (value ?: DEFAULT_DANMAKU_FONT_WEIGHT).coerceIn(1, 9)
    }

    private fun normalizeDanmakuStrokeWidth(value: Float?): Float {
        val raw = value ?: DEFAULT_DANMAKU_STROKE_WIDTH
        if (!raw.isFinite()) return DEFAULT_DANMAKU_STROKE_WIDTH
        return raw.coerceIn(0f, 5f)
    }

    private fun normalizeDanmakuTextColor(value: Int?): Int {
        return if (value == null || value == 0) 0 else (value or 0xFF000000.toInt())
    }

    private fun normalizeDanmakuLineHeight(value: Float?): Float {
        val raw = value ?: DEFAULT_DANMAKU_LINE_HEIGHT
        if (!raw.isFinite()) return DEFAULT_DANMAKU_LINE_HEIGHT
        return raw.coerceIn(1.0f, 3.0f)
    }

    private fun normalizeDanmakuScrollDurationSeconds(value: Float?): Float {
        val raw = value ?: DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS
        if (!raw.isFinite()) return DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS
        return raw.coerceIn(1.0f, 50.0f)
    }

    private fun normalizeDanmakuStaticDurationSeconds(value: Float?): Float {
        val raw = value ?: DEFAULT_DANMAKU_STATIC_DURATION_SECONDS
        if (!raw.isFinite()) return DEFAULT_DANMAKU_STATIC_DURATION_SECONDS
        return raw.coerceIn(1.0f, 50.0f)
    }

    private fun normalizeDanmakuDuplicateMergeWindowMs(value: Int?): Int {
        val raw = value ?: DEFAULT_DANMAKU_DUPLICATE_MERGE_WINDOW_MS
        return raw.coerceIn(1_000, 15_000)
    }

    private fun normalizeDanmakuDuplicateMergeCountThreshold(value: Int?): Int {
        val raw = value ?: DEFAULT_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD
        return raw.coerceIn(2, 10)
    }

    private fun buildScopedDanmakuKeyName(
        scope: DanmakuSettingsScope,
        suffix: String
    ): String {
        // Keep the existing fullscreen values authoritative across playback modes.
        val shared = suffix == "enabled" ||
            suffix == "line_height" || suffix == "area"
        val prefix = if (shared) DanmakuSettingsScope.LANDSCAPE.keyPrefix else scope.keyPrefix
        return "danmaku_${prefix}_$suffix"
    }
    
    private val KEY_DANMAKU_ENABLED = booleanPreferencesKey("danmaku_enabled")
    private val KEY_DANMAKU_OPACITY = floatPreferencesKey("danmaku_opacity")
    private val KEY_DANMAKU_FONT_SCALE = floatPreferencesKey("danmaku_font_scale")
    private val KEY_DANMAKU_SPEED = floatPreferencesKey("danmaku_speed")
    private val KEY_DANMAKU_AREA = floatPreferencesKey("danmaku_area")
    private val KEY_DANMAKU_FONT_WEIGHT = intPreferencesKey("danmaku_font_weight")
    private val KEY_DANMAKU_STROKE_WIDTH = floatPreferencesKey("danmaku_stroke_width")
    private val KEY_DANMAKU_TEXT_COLOR = intPreferencesKey("danmaku_text_color")
    private val KEY_DANMAKU_LINE_HEIGHT = floatPreferencesKey("danmaku_line_height")
    private val KEY_DANMAKU_SCROLL_DURATION_SECONDS =
        floatPreferencesKey("danmaku_scroll_duration_seconds")
    private val KEY_DANMAKU_STATIC_DURATION_SECONDS =
        floatPreferencesKey("danmaku_static_duration_seconds")
    private val KEY_DANMAKU_SCROLL_FIXED_VELOCITY =
        booleanPreferencesKey("danmaku_scroll_fixed_velocity")
    private val KEY_DANMAKU_STATIC_TO_SCROLL =
        booleanPreferencesKey("danmaku_static_to_scroll")
    private val KEY_DANMAKU_MASSIVE_MODE = booleanPreferencesKey("danmaku_massive_mode")
    private val KEY_DANMAKU_ALLOW_SCROLL = booleanPreferencesKey("danmaku_allow_scroll")
    private val KEY_DANMAKU_ALLOW_TOP = booleanPreferencesKey("danmaku_allow_top")
    private val KEY_DANMAKU_ALLOW_BOTTOM = booleanPreferencesKey("danmaku_allow_bottom")
    private val KEY_DANMAKU_ALLOW_COLORFUL = booleanPreferencesKey("danmaku_allow_colorful")
    private val KEY_DANMAKU_ALLOW_SPECIAL = booleanPreferencesKey("danmaku_allow_special")
    private val KEY_DANMAKU_TAP_INTERACTION_ENABLED = booleanPreferencesKey("danmaku_tap_interaction_enabled")
    private val KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS =
        booleanPreferencesKey("danmaku_block_attention_commands")
    private val KEY_DANMAKU_SMART_OCCLUSION = booleanPreferencesKey("danmaku_smart_occlusion")
    private val KEY_DANMAKU_WEIGHT_FILTER_LEVEL = intPreferencesKey("danmaku_weight_filter_level")
    private val KEY_DANMAKU_FULLSCREEN_PANEL_WIDTH_MODE =
        intPreferencesKey("danmaku_fullscreen_panel_width_mode")
    private val KEY_DANMAKU_BLOCK_RULES = stringPreferencesKey("danmaku_block_rules")
    private val KEY_DANMAKU_MERGE_DUPLICATES = booleanPreferencesKey("danmaku_merge_duplicates")
    private val KEY_DANMAKU_DUPLICATE_MERGE_WINDOW_MS =
        intPreferencesKey("danmaku_duplicate_merge_window_ms")
    private val KEY_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD =
        intPreferencesKey("danmaku_duplicate_merge_count_threshold")
    private val KEY_DANMAKU_SEND_COLOR = intPreferencesKey("danmaku_send_color")
    private val KEY_DANMAKU_SEND_MODE = intPreferencesKey("danmaku_send_mode")
    private val KEY_DANMAKU_SEND_FONT_SIZE = intPreferencesKey("danmaku_send_font_size")
    private val KEY_DANMAKU_DEFAULTS_VERSION = intPreferencesKey("danmaku_defaults_version")
    private val KEY_HOME_VISUAL_DEFAULTS_VERSION = intPreferencesKey("home_visual_defaults_version")

    private fun keyDanmakuEnabled(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "enabled"))
    private fun keyDanmakuOpacity(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "opacity"))
    private fun keyDanmakuFontScale(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "font_scale"))
    private fun keyDanmakuSpeed(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "speed"))
    private fun keyDanmakuArea(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "area"))
    private fun keyDanmakuPortraitDisplayAreaMode() =
        intPreferencesKey(
            buildScopedDanmakuKeyName(DanmakuSettingsScope.PORTRAIT, "display_area_mode")
        )
    private fun keyDanmakuFontWeight(scope: DanmakuSettingsScope) =
        intPreferencesKey(buildScopedDanmakuKeyName(scope, "font_weight"))
    private fun keyDanmakuStrokeWidth(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "stroke_width"))
    private fun keyDanmakuTextColor(scope: DanmakuSettingsScope) =
        intPreferencesKey(buildScopedDanmakuKeyName(scope, "text_color"))
    private fun keyDanmakuLineHeight(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "line_height"))
    private fun keyDanmakuScrollDurationSeconds(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "scroll_duration_seconds"))
    private fun keyDanmakuLegacyPortraitEnabled() =
        booleanPreferencesKey("danmaku_portrait_enabled")
    private fun keyDanmakuLegacyPortraitLineHeight() =
        floatPreferencesKey("danmaku_portrait_line_height")
    private fun keyDanmakuLegacyPortraitArea() =
        floatPreferencesKey("danmaku_portrait_area")

    private fun <T> readSharedDanmakuPreference(
        preferences: Preferences,
        scopeKey: Preferences.Key<T>,
        legacyPortraitKey: Preferences.Key<T>,
        legacyKey: Preferences.Key<T>,
        defaultValue: T
    ): T {
        return preferences[scopeKey]
            ?: preferences[legacyPortraitKey]
            ?: preferences[legacyKey]
            ?: defaultValue
    }

    private fun oppositeDanmakuScope(scope: DanmakuSettingsScope): DanmakuSettingsScope =
        if (scope == DanmakuSettingsScope.PORTRAIT) DanmakuSettingsScope.LANDSCAPE
        else DanmakuSettingsScope.PORTRAIT

    private fun readDanmakuOpacity(preferences: Preferences, scope: DanmakuSettingsScope): Float =
        normalizeDanmakuOpacity(
            preferences[keyDanmakuOpacity(scope)]
                ?: preferences[keyDanmakuOpacity(oppositeDanmakuScope(scope))]
                ?: preferences[KEY_DANMAKU_OPACITY]
        )

    private fun readDanmakuFontScale(preferences: Preferences, scope: DanmakuSettingsScope): Float =
        normalizeDanmakuFontScale(
            preferences[keyDanmakuFontScale(scope)]
                ?: preferences[keyDanmakuFontScale(oppositeDanmakuScope(scope))]
                ?: preferences[KEY_DANMAKU_FONT_SCALE]
                ?: DEFAULT_DANMAKU_FONT_SCALE
        )

    internal fun updateDanmakuFontScalePreferences(
        preferences: MutablePreferences,
        value: Float,
        scope: DanmakuSettingsScope,
    ) {
        // Old installs may only have a shared/fullscreen value. Freeze the other
        // orientation's effective value before changing this one, in the same edit.
        val oppositeScope = oppositeDanmakuScope(scope)
        val oppositeKey = keyDanmakuFontScale(oppositeScope)
        if (preferences[oppositeKey] == null) {
            preferences[oppositeKey] = readDanmakuFontScale(preferences, oppositeScope)
        }
        preferences[keyDanmakuFontScale(scope)] = normalizeDanmakuFontScale(value)
    }

    private fun keyDanmakuStaticDurationSeconds(scope: DanmakuSettingsScope) =
        floatPreferencesKey(buildScopedDanmakuKeyName(scope, "static_duration_seconds"))
    private fun keyDanmakuScrollFixedVelocity(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "scroll_fixed_velocity"))
    private fun keyDanmakuStaticToScroll(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "static_to_scroll"))
    private fun keyDanmakuMassiveMode(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "massive_mode"))
    private fun keyDanmakuAllowScroll(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "allow_scroll"))
    private fun keyDanmakuAllowTop(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "allow_top"))
    private fun keyDanmakuAllowBottom(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "allow_bottom"))
    private fun keyDanmakuAllowColorful(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "allow_colorful"))
    private fun keyDanmakuAllowSpecial(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "allow_special"))

    private fun keyDanmakuSmartOcclusion(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "smart_occlusion"))

    private fun readDanmakuSmartOcclusion(preferences: Preferences): Boolean {
        val shared = preferences[KEY_DANMAKU_SMART_OCCLUSION] ?: false
        val nonFullscreen = preferences[keyDanmakuSmartOcclusion(DanmakuSettingsScope.PORTRAIT)]
        val fullscreen = preferences[keyDanmakuSmartOcclusion(DanmakuSettingsScope.LANDSCAPE)]
        // Preserve an existing opt-in when merging the two former playback profiles.
        return (nonFullscreen ?: shared) || (fullscreen ?: shared)
    }

    private fun keyDanmakuBlockRules(scope: DanmakuSettingsScope) =
        stringPreferencesKey(buildScopedDanmakuKeyName(scope, "block_rules"))
    private fun keyDanmakuMergeDuplicates(scope: DanmakuSettingsScope) =
        booleanPreferencesKey(buildScopedDanmakuKeyName(scope, "merge_duplicates"))
    private fun keyDanmakuDuplicateMergeWindowMs(scope: DanmakuSettingsScope) =
        intPreferencesKey(buildScopedDanmakuKeyName(scope, "duplicate_merge_window_ms"))
    private fun keyDanmakuDuplicateMergeCountThreshold(scope: DanmakuSettingsScope) =
        intPreferencesKey(buildScopedDanmakuKeyName(scope, "duplicate_merge_count_threshold"))

    private fun <T> readScopedDanmakuPreference(
        preferences: Preferences,
        scopeKey: Preferences.Key<T>,
        legacyKey: Preferences.Key<T>,
        defaultValue: T
    ): T {
        return preferences[scopeKey] ?: preferences[legacyKey] ?: defaultValue
    }

    internal fun mapDanmakuSettingsFromPreferences(
        preferences: Preferences,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): DanmakuSettings {
        val blockRulesRaw = readScopedDanmakuPreference(
            preferences = preferences,
            scopeKey = keyDanmakuBlockRules(scope),
            legacyKey = KEY_DANMAKU_BLOCK_RULES,
            defaultValue = ""
        )
        return DanmakuSettings(
            enabled = readSharedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuEnabled(scope),
                legacyPortraitKey = keyDanmakuLegacyPortraitEnabled(),
                legacyKey = KEY_DANMAKU_ENABLED,
                defaultValue = true
            ),
            opacity = readDanmakuOpacity(preferences, scope),
            fontScale = readDanmakuFontScale(preferences, scope),
            speed = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuSpeed(scope),
                legacyKey = KEY_DANMAKU_SPEED,
                defaultValue = DEFAULT_DANMAKU_SPEED
            ),
            displayArea = normalizeDanmakuDisplayArea(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuArea(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitArea(),
                    legacyKey = KEY_DANMAKU_AREA,
                    defaultValue = DEFAULT_DANMAKU_AREA
                )
            ),
            fontWeight = normalizeDanmakuFontWeight(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuFontWeight(scope),
                    legacyKey = KEY_DANMAKU_FONT_WEIGHT,
                    defaultValue = DEFAULT_DANMAKU_FONT_WEIGHT
                )
            ),
            strokeWidth = normalizeDanmakuStrokeWidth(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuStrokeWidth(scope),
                    legacyKey = KEY_DANMAKU_STROKE_WIDTH,
                    defaultValue = DEFAULT_DANMAKU_STROKE_WIDTH
                )
            ),
            textColor = normalizeDanmakuTextColor(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuTextColor(scope),
                    legacyKey = KEY_DANMAKU_TEXT_COLOR,
                    defaultValue = 0
                )
            ),
            lineHeight = normalizeDanmakuLineHeight(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuLineHeight(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitLineHeight(),
                    legacyKey = KEY_DANMAKU_LINE_HEIGHT,
                    defaultValue = DEFAULT_DANMAKU_LINE_HEIGHT
                )
            ),
            scrollDurationSeconds = normalizeDanmakuScrollDurationSeconds(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuScrollDurationSeconds(scope),
                    legacyKey = KEY_DANMAKU_SCROLL_DURATION_SECONDS,
                    defaultValue = DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS
                )
            ),
            staticDurationSeconds = normalizeDanmakuStaticDurationSeconds(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuStaticDurationSeconds(scope),
                    legacyKey = KEY_DANMAKU_STATIC_DURATION_SECONDS,
                    defaultValue = DEFAULT_DANMAKU_STATIC_DURATION_SECONDS
                )
            ),
            scrollFixedVelocity = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuScrollFixedVelocity(scope),
                legacyKey = KEY_DANMAKU_SCROLL_FIXED_VELOCITY,
                defaultValue = false
            ),
            staticDanmakuToScroll = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuStaticToScroll(scope),
                legacyKey = KEY_DANMAKU_STATIC_TO_SCROLL,
                defaultValue = false
            ),
            massiveMode = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuMassiveMode(scope),
                legacyKey = KEY_DANMAKU_MASSIVE_MODE,
                defaultValue = false
            ),
            mergeDuplicates = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuMergeDuplicates(scope),
                legacyKey = KEY_DANMAKU_MERGE_DUPLICATES,
                defaultValue = true
            ),
            duplicateMergeWindowMs = normalizeDanmakuDuplicateMergeWindowMs(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuDuplicateMergeWindowMs(scope),
                    legacyKey = KEY_DANMAKU_DUPLICATE_MERGE_WINDOW_MS,
                    defaultValue = DEFAULT_DANMAKU_DUPLICATE_MERGE_WINDOW_MS
                )
            ),
            duplicateMergeCountThreshold = normalizeDanmakuDuplicateMergeCountThreshold(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuDuplicateMergeCountThreshold(scope),
                    legacyKey = KEY_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD,
                    defaultValue = DEFAULT_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD
                )
            ),
            duplicateSuppressThreshold = (preferences[KEY_DANMAKU_DUPLICATE_SUPPRESS_THRESHOLD] ?: 0).coerceIn(0, 20),
            allowScroll = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowScroll(scope),
                legacyKey = KEY_DANMAKU_ALLOW_SCROLL,
                defaultValue = true
            ),
            allowTop = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowTop(scope),
                legacyKey = KEY_DANMAKU_ALLOW_TOP,
                defaultValue = true
            ),
            allowBottom = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowBottom(scope),
                legacyKey = KEY_DANMAKU_ALLOW_BOTTOM,
                defaultValue = true
            ),
            allowColorful = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowColorful(scope),
                legacyKey = KEY_DANMAKU_ALLOW_COLORFUL,
                defaultValue = true
            ),
            allowSpecial = readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowSpecial(scope),
                legacyKey = KEY_DANMAKU_ALLOW_SPECIAL,
                defaultValue = true
            ),
            weightFilterLevel = (preferences[KEY_DANMAKU_WEIGHT_FILTER_LEVEL] ?: 0).coerceIn(0, 11),
            tapInteractionEnabled = preferences[KEY_DANMAKU_TAP_INTERACTION_ENABLED] ?: true,
            hideInteractiveCommands = preferences[KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS] ?: false,
            blockAttentionCommands = preferences[KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS] ?: false,
            smartOcclusion = readDanmakuSmartOcclusion(preferences),
            // Profiles distinguish inline/fullscreen; this option is still portrait-only
            // at the renderer, so preserve it for portrait fullscreen's shared profile.
            portraitDisplayAreaMode = PortraitDanmakuDisplayAreaMode.fromValue(
                preferences[keyDanmakuPortraitDisplayAreaMode()]
                    ?: PortraitDanmakuDisplayAreaMode.SCREEN_TOP.value
            ),
            fullscreenPanelWidthMode = normalizeDanmakuFullscreenPanelWidthMode(
                DanmakuPanelWidthMode.fromValue(
                    preferences[KEY_DANMAKU_FULLSCREEN_PANEL_WIDTH_MODE]
                        ?: DanmakuPanelWidthMode.THIRD.value
                )
            ),
            blockRulesRaw = blockRulesRaw,
            blockRules = parseDanmakuBlockRules(blockRulesRaw)
        )
    }

    fun getDanmakuSettings(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<DanmakuSettings> {
        return context.settingsDataStore.data
            .map { preferences -> mapDanmakuSettingsFromPreferences(preferences, scope) }
            .distinctUntilChanged()
    }
    
    // --- 弹幕开关 ---
    fun getDanmakuEnabled(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readSharedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuEnabled(scope),
                legacyPortraitKey = keyDanmakuLegacyPortraitEnabled(),
                legacyKey = KEY_DANMAKU_ENABLED,
                defaultValue = true
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuEnabled(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuEnabled(scope)] = value
        }
    }
    
    // 未单独设置的播放模式沿用另一模式的不透明度。
    fun getDanmakuOpacity(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences -> readDanmakuOpacity(preferences, scope) }.distinctUntilChanged()

    suspend fun setDanmakuOpacity(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuOpacity(scope)] = normalizeDanmakuOpacity(value)
        }
    }

    /** 提交滑块后立即入队，切换播放器宿主时继续完成写入。 */
    internal fun saveDanmakuOpacity(context: Context, value: Float, scope: DanmakuSettingsScope) {
        val appContext = context.applicationContext
        preferenceWriteScope.launch(start = CoroutineStart.UNDISPATCHED) {
            setDanmakuOpacity(appContext, value, scope)
        }
    }
    
    // --- 弹幕字体大小 (0.3 ~ 2.0, 默认 1.0) ---
    fun getDanmakuFontScale(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            readDanmakuFontScale(preferences, scope)
        }.distinctUntilChanged()

    suspend fun setDanmakuFontScale(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            updateDanmakuFontScalePreferences(preferences, value, scope)
        }
    }
    
    // --- 弹幕速度 (0.5 ~ 3.0, 默认 1.0 适中) ---
    fun getDanmakuSpeed(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuSpeed(scope),
                legacyKey = KEY_DANMAKU_SPEED,
                defaultValue = DEFAULT_DANMAKU_SPEED
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuSpeed(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuSpeed(scope)] = value.coerceIn(0.5f, 3.0f)
        }
    }
    
    // --- 弹幕显示区域 (1/8 至全屏，每档增加 1/8，默认 0.5) ---
    fun getDanmakuArea(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuDisplayArea(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuArea(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitArea(),
                    legacyKey = KEY_DANMAKU_AREA,
                    defaultValue = DEFAULT_DANMAKU_AREA
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuArea(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuArea(scope)] = normalizeDanmakuDisplayArea(value)
        }
    }

    suspend fun setPortraitDanmakuDisplayAreaMode(
        context: Context,
        value: PortraitDanmakuDisplayAreaMode
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuPortraitDisplayAreaMode()] = value.value
        }
    }

    fun getDanmakuFontWeight(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuFontWeight(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuFontWeight(scope),
                    legacyKey = KEY_DANMAKU_FONT_WEIGHT,
                    defaultValue = DEFAULT_DANMAKU_FONT_WEIGHT
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuFontWeight(
        context: Context,
        value: Int,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuFontWeight(scope)] = normalizeDanmakuFontWeight(value)
        }
    }

    fun getDanmakuStrokeWidth(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuStrokeWidth(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuStrokeWidth(scope),
                    legacyKey = KEY_DANMAKU_STROKE_WIDTH,
                    defaultValue = DEFAULT_DANMAKU_STROKE_WIDTH
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuStrokeWidth(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuStrokeWidth(scope)] = normalizeDanmakuStrokeWidth(value)
        }
    }

    fun getDanmakuTextColor(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuTextColor(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuTextColor(scope),
                    legacyKey = KEY_DANMAKU_TEXT_COLOR,
                    defaultValue = 0
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuTextColor(
        context: Context,
        value: Int,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuTextColor(scope)] = normalizeDanmakuTextColor(value)
        }
    }

    fun getDanmakuLineHeight(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuLineHeight(
                readSharedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuLineHeight(scope),
                    legacyPortraitKey = keyDanmakuLegacyPortraitLineHeight(),
                    legacyKey = KEY_DANMAKU_LINE_HEIGHT,
                    defaultValue = DEFAULT_DANMAKU_LINE_HEIGHT
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuLineHeight(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuLineHeight(scope)] = normalizeDanmakuLineHeight(value)
        }
    }

    fun getDanmakuScrollDurationSeconds(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuScrollDurationSeconds(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuScrollDurationSeconds(scope),
                    legacyKey = KEY_DANMAKU_SCROLL_DURATION_SECONDS,
                    defaultValue = DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuScrollDurationSeconds(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuScrollDurationSeconds(scope)] =
                normalizeDanmakuScrollDurationSeconds(value)
        }
    }

    fun getDanmakuStaticDurationSeconds(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuStaticDurationSeconds(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuStaticDurationSeconds(scope),
                    legacyKey = KEY_DANMAKU_STATIC_DURATION_SECONDS,
                    defaultValue = DEFAULT_DANMAKU_STATIC_DURATION_SECONDS
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuStaticDurationSeconds(
        context: Context,
        value: Float,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuStaticDurationSeconds(scope)] =
                normalizeDanmakuStaticDurationSeconds(value)
        }
    }

    fun getDanmakuScrollFixedVelocity(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuScrollFixedVelocity(scope),
                legacyKey = KEY_DANMAKU_SCROLL_FIXED_VELOCITY,
                defaultValue = false
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuScrollFixedVelocity(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuScrollFixedVelocity(scope)] = value
        }
    }

    fun getDanmakuStaticToScroll(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuStaticToScroll(scope),
                legacyKey = KEY_DANMAKU_STATIC_TO_SCROLL,
                defaultValue = false
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuStaticToScroll(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuStaticToScroll(scope)] = value
        }
    }

    fun getDanmakuMassiveMode(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuMassiveMode(scope),
                legacyKey = KEY_DANMAKU_MASSIVE_MODE,
                defaultValue = false
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuMassiveMode(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuMassiveMode(scope)] = value
        }
    }

    // --- 弹幕类型过滤 (true=显示/不屏蔽) ---
    fun getDanmakuAllowScroll(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowScroll(scope),
                legacyKey = KEY_DANMAKU_ALLOW_SCROLL,
                defaultValue = true
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuAllowScroll(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuAllowScroll(scope)] = value
        }
    }

    // --- 弹幕智能云屏蔽等级 (0=关闭, 1~10) ---
    fun getDanmakuWeightFilterLevel(context: Context): Flow<Int> =
        context.settingsDataStore.data.map { preferences ->
            (preferences[KEY_DANMAKU_WEIGHT_FILTER_LEVEL] ?: 0).coerceIn(0, 11)
        }.distinctUntilChanged()

    suspend fun setDanmakuWeightFilterLevel(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_WEIGHT_FILTER_LEVEL] = value.coerceIn(0, 11)
        }
    }

    fun getDanmakuAllowTop(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowTop(scope),
                legacyKey = KEY_DANMAKU_ALLOW_TOP,
                defaultValue = true
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuAllowTop(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuAllowTop(scope)] = value
        }
    }

    fun getDanmakuAllowBottom(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowBottom(scope),
                legacyKey = KEY_DANMAKU_ALLOW_BOTTOM,
                defaultValue = true
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuAllowBottom(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuAllowBottom(scope)] = value
        }
    }

    fun getDanmakuAllowColorful(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowColorful(scope),
                legacyKey = KEY_DANMAKU_ALLOW_COLORFUL,
                defaultValue = true
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuAllowColorful(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuAllowColorful(scope)] = value
        }
    }

    fun getDanmakuAllowSpecial(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuAllowSpecial(scope),
                legacyKey = KEY_DANMAKU_ALLOW_SPECIAL,
                defaultValue = true
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuAllowSpecial(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuAllowSpecial(scope)] = value
        }
    }

    fun getDanmakuTapInteractionEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { it[KEY_DANMAKU_TAP_INTERACTION_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setDanmakuTapInteractionEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_DANMAKU_TAP_INTERACTION_ENABLED] = enabled }
    }

    fun getDanmakuHideInteractiveCommands(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS] ?: false }
            .distinctUntilChanged()

    suspend fun setDanmakuHideInteractiveCommands(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS] = value
        }
    }

    fun getDanmakuBlockAttentionCommands(context: Context): Flow<Boolean> =
        getDanmakuHideInteractiveCommands(context)

    suspend fun setDanmakuBlockAttentionCommands(context: Context, value: Boolean) {
        setDanmakuHideInteractiveCommands(context, value)
    }

    fun getDanmakuSmartOcclusion(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map(::readDanmakuSmartOcclusion).distinctUntilChanged()

    suspend fun setDanmakuSmartOcclusion(
        context: Context,
        value: Boolean
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_SMART_OCCLUSION] = value
            preferences.remove(keyDanmakuSmartOcclusion(DanmakuSettingsScope.PORTRAIT))
            preferences.remove(keyDanmakuSmartOcclusion(DanmakuSettingsScope.LANDSCAPE))
        }
    }

    fun getDanmakuFullscreenPanelWidthMode(context: Context): Flow<DanmakuPanelWidthMode> =
        context.settingsDataStore.data.map { preferences ->
            normalizeDanmakuFullscreenPanelWidthMode(
                DanmakuPanelWidthMode.fromValue(
                    preferences[KEY_DANMAKU_FULLSCREEN_PANEL_WIDTH_MODE]
                        ?: DanmakuPanelWidthMode.THIRD.value
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuFullscreenPanelWidthMode(
        context: Context,
        value: DanmakuPanelWidthMode
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_FULLSCREEN_PANEL_WIDTH_MODE] =
                normalizeDanmakuFullscreenPanelWidthMode(value).value
        }
    }

    fun getDanmakuBlockRulesRaw(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<String> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuBlockRules(scope),
                legacyKey = KEY_DANMAKU_BLOCK_RULES,
                defaultValue = ""
            )
        }.distinctUntilChanged()

    fun getDanmakuBlockRules(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<List<String>> = context.settingsDataStore.data
        .map { preferences ->
            parseDanmakuBlockRules(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuBlockRules(scope),
                    legacyKey = KEY_DANMAKU_BLOCK_RULES,
                    defaultValue = ""
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuBlockRulesRaw(
        context: Context,
        value: String,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        val trailingNewlines = value.takeLastWhile { it == '\n' || it == '\r' }
        val parsed = parseDanmakuBlockRules(value)
        val normalized = if (parsed.isEmpty()) {
            if (value.isBlank()) "" else value
        } else {
            parsed.joinToString(separator = "\n") + trailingNewlines
        }
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuBlockRules(scope)] = normalized
        }
    }

    fun getDanmakuSendColor(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_DANMAKU_SEND_COLOR] ?: 16777215 }.distinctUntilChanged()

    suspend fun setDanmakuSendColor(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_SEND_COLOR] = value
        }
    }

    fun getDanmakuSendMode(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_DANMAKU_SEND_MODE] ?: 1 }.distinctUntilChanged()

    suspend fun setDanmakuSendMode(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_SEND_MODE] = value
        }
    }

    fun getDanmakuSendFontSize(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_DANMAKU_SEND_FONT_SIZE] ?: 25 }.distinctUntilChanged()

    suspend fun setDanmakuSendFontSize(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_SEND_FONT_SIZE] = value
        }
    }
    
    // --- 弹幕合并重复 (默认开启) ---
    fun getDanmakuMergeDuplicates(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            readScopedDanmakuPreference(
                preferences = preferences,
                scopeKey = keyDanmakuMergeDuplicates(scope),
                legacyKey = KEY_DANMAKU_MERGE_DUPLICATES,
                defaultValue = true
            )
        }.distinctUntilChanged()
        
    suspend fun setDanmakuMergeDuplicates(
        context: Context,
        value: Boolean,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences -> 
            preferences[keyDanmakuMergeDuplicates(scope)] = value
        }
    }

    fun getDanmakuDuplicateMergeWindowMs(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuDuplicateMergeWindowMs(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuDuplicateMergeWindowMs(scope),
                    legacyKey = KEY_DANMAKU_DUPLICATE_MERGE_WINDOW_MS,
                    defaultValue = DEFAULT_DANMAKU_DUPLICATE_MERGE_WINDOW_MS
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuDuplicateMergeWindowMs(
        context: Context,
        value: Int,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuDuplicateMergeWindowMs(scope)] =
                normalizeDanmakuDuplicateMergeWindowMs(value)
        }
    }

    fun getDanmakuDuplicateMergeCountThreshold(
        context: Context,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            normalizeDanmakuDuplicateMergeCountThreshold(
                readScopedDanmakuPreference(
                    preferences = preferences,
                    scopeKey = keyDanmakuDuplicateMergeCountThreshold(scope),
                    legacyKey = KEY_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD,
                    defaultValue = DEFAULT_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD
                )
            )
        }.distinctUntilChanged()

    suspend fun setDanmakuDuplicateMergeCountThreshold(
        context: Context,
        value: Int,
        scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[keyDanmakuDuplicateMergeCountThreshold(scope)] =
                normalizeDanmakuDuplicateMergeCountThreshold(value)
        }
    }
    
    internal fun removeLegacyDanmakuCloudSyncPreference(
        preferences: MutablePreferences
    ): Boolean {
        if (!preferences.contains(KEY_LEGACY_DANMAKU_CLOUD_SYNC_ENABLED)) return false
        preferences.remove(KEY_LEGACY_DANMAKU_CLOUD_SYNC_ENABLED)
        return true
    }

    // 强制更新弹幕默认值（覆盖已有设置，版本升级时触发一次），并清理已下线的历史弹幕云同步键
    suspend fun forceDanmakuDefaults(context: Context) {
        val snapshot = context.settingsDataStore.data.first()
        val needsDefaultsMigration =
            (snapshot[KEY_DANMAKU_DEFAULTS_VERSION] ?: 0) < DANMAKU_DEFAULTS_VERSION
        val hasLegacyCloudSyncKey = snapshot.contains(KEY_LEGACY_DANMAKU_CLOUD_SYNC_ENABLED)
        if (!needsDefaultsMigration && !hasLegacyCloudSyncKey) return
        context.settingsDataStore.edit { preferences ->
            removeLegacyDanmakuCloudSyncPreference(preferences)
            val currentVersion = preferences[KEY_DANMAKU_DEFAULTS_VERSION] ?: 0
            if (currentVersion < DANMAKU_DEFAULTS_VERSION) {
                preferences[KEY_DANMAKU_OPACITY] = DEFAULT_DANMAKU_OPACITY
                preferences[KEY_DANMAKU_FONT_SCALE] = DEFAULT_DANMAKU_FONT_SCALE
                preferences[KEY_DANMAKU_SPEED] = DEFAULT_DANMAKU_SPEED
                preferences[KEY_DANMAKU_AREA] = DEFAULT_DANMAKU_AREA
                preferences[KEY_DANMAKU_FONT_WEIGHT] = DEFAULT_DANMAKU_FONT_WEIGHT
                preferences[KEY_DANMAKU_STROKE_WIDTH] = DEFAULT_DANMAKU_STROKE_WIDTH
                preferences[KEY_DANMAKU_LINE_HEIGHT] = DEFAULT_DANMAKU_LINE_HEIGHT
                preferences[KEY_DANMAKU_SCROLL_DURATION_SECONDS] =
                    DEFAULT_DANMAKU_SCROLL_DURATION_SECONDS
                preferences[KEY_DANMAKU_STATIC_DURATION_SECONDS] =
                    DEFAULT_DANMAKU_STATIC_DURATION_SECONDS
                preferences[KEY_DANMAKU_SCROLL_FIXED_VELOCITY] = false
                preferences[KEY_DANMAKU_STATIC_TO_SCROLL] = false
                preferences[KEY_DANMAKU_MASSIVE_MODE] = false
                preferences[KEY_DANMAKU_DUPLICATE_MERGE_WINDOW_MS] =
                    DEFAULT_DANMAKU_DUPLICATE_MERGE_WINDOW_MS
                preferences[KEY_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD] =
                    DEFAULT_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD
                preferences[KEY_DANMAKU_ALLOW_SCROLL] = true
                preferences[KEY_DANMAKU_ALLOW_TOP] = true
                preferences[KEY_DANMAKU_ALLOW_BOTTOM] = true
                preferences[KEY_DANMAKU_ALLOW_COLORFUL] = true
                preferences[KEY_DANMAKU_ALLOW_SPECIAL] = true
                preferences[KEY_DANMAKU_SMART_OCCLUSION] = false
                preferences[KEY_DANMAKU_DEFAULTS_VERSION] = DANMAKU_DEFAULTS_VERSION
            }
        }
    }

    /**
     * 启动时一次性迁移首页视觉默认值（仅在版本未迁移时覆盖）。
     * 目标：默认开启底栏悬浮、导航图标交叉缩放、顶/底液态玻璃、顶部模糊，
     * 并覆盖底栏项目，确保“推荐”（HOME）恢复为第一项。版本标记写入后不再重复覆盖。
     */
    suspend fun ensureHomeVisualDefaults(context: Context) {
        context.settingsDataStore.edit { preferences ->
            val currentVersion = preferences[KEY_HOME_VISUAL_DEFAULTS_VERSION] ?: 0
            if (currentVersion < HOME_VISUAL_DEFAULTS_VERSION) {
                if (currentVersion < 3) {
                    preferences[KEY_BOTTOM_BAR_FLOATING] = true
                    preferences[KEY_LIQUID_GLASS_ENABLED] = true
                    preferences[KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED] = true
                    preferences[KEY_TOP_BAR_LIQUID_GLASS_ENABLED] = true
                    preferences[KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED] = true
                    preferences[KEY_HEADER_BLUR_ENABLED] = true
                    preferences[KEY_BOTTOM_BAR_ORDER] = DEFAULT_BOTTOM_BAR_ORDER
                    preferences[KEY_BOTTOM_BAR_VISIBLE_TABS] = DEFAULT_BOTTOM_BAR_VISIBLE_TABS
                }
                preferences[KEY_NAVIGATION_ICON_CROSS_SCALE_ENABLED] = true
                preferences[KEY_HOME_VISUAL_DEFAULTS_VERSION] = HOME_VISUAL_DEFAULTS_VERSION
            }
        }
    }

    /** Marks the bundled first-install profile as having supplied the current visual defaults. */
    suspend fun markHomeVisualDefaultsCurrent(context: Context) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_VISUAL_DEFAULTS_VERSION] = HOME_VISUAL_DEFAULTS_VERSION
        }
    }

    // ==========  推荐流 API 类型 ==========
    
    private val KEY_FEED_API_TYPE = intPreferencesKey("feed_api_type")
    private val KEY_FEED_SOURCES = stringPreferencesKey("feed_sources")
    private val KEY_INCREMENTAL_TIMELINE_REFRESH = booleanPreferencesKey("incremental_timeline_refresh")
    private val KEY_HOME_REFRESH_COUNT = intPreferencesKey("home_refresh_count")
    
    /**
     *  推荐流 API 类型（旧版三选一兼容层）
     */
    enum class FeedApiType(val value: Int, private val defaultLabel: String, private val defaultDescription: String) {
        WEB(0, "网页端", "使用 B 站网页端的推荐内容"),
        MOBILE(1, "手机端", "使用手机端推荐，缺少移动端凭证时请求匿名推荐，不可用时提示并使用网页端"),
        MERGED(2, "合并推荐", "合并网页端与当前登录授权支持的移动端推荐；缺少移动端凭证时仅使用网页端");
    val label: String
        get() = when (this) {
            WEB -> R.string.settings_feed_api_web
            MOBILE -> R.string.w14_phone_short
            MERGED -> R.string.settings_feed_api_merged
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            WEB -> R.string.w17_feed_web_d
            MOBILE -> R.string.w17_feed_mob_d
            MERGED -> R.string.w17_feed_mix_d
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
            fun fromValue(value: Int): FeedApiType = entries.find { it.value == value } ?: WEB
        }
    }

    /**
     * 首页推荐来源（支持按顺序多选混排）
     */
    enum class FeedSource(
        val storageKey: String,
        private val defaultLabel: String,
        private val defaultDescription: String,
    ) {
        WEB("web", "网页端", "使用网页端首页推荐接口"),
        MOBILE("mobile", "手机端", "使用手机端推荐接口，缺少移动端登录凭证时允许匿名推荐"),
        DESKTOP("desktop", "PC 端", "使用官方 Windows 客户端推荐参数，每次请求约 30 条");
    val label: String
        get() = when (this) {
            WEB -> R.string.settings_feed_api_web
            MOBILE -> R.string.w14_phone_short
            DESKTOP -> R.string.settings_feed_api_desktop
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            WEB -> R.string.w17_feed_src_web_d
            MOBILE -> R.string.w17_feed_src_mob_d
            DESKTOP -> R.string.w17_feed_src_pc_d
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
            fun fromStorageKey(value: String?): FeedSource? =
                entries.firstOrNull { it.storageKey.equals(value?.trim(), ignoreCase = true) }
        }
    }

    internal fun resolveFeedSourcesFromLegacyType(legacyType: FeedApiType): List<FeedSource> = when (legacyType) {
        FeedApiType.WEB -> listOf(FeedSource.WEB)
        FeedApiType.MOBILE -> listOf(FeedSource.MOBILE)
        FeedApiType.MERGED -> listOf(FeedSource.MOBILE, FeedSource.WEB)
    }

    internal fun normalizeFeedSources(sources: List<FeedSource>): List<FeedSource> {
        val distinct = sources.distinct()
        return if (distinct.isNotEmpty()) distinct else listOf(FeedSource.WEB)
    }

    internal fun encodeFeedSources(sources: List<FeedSource>): String =
        normalizeFeedSources(sources).joinToString(",") { it.storageKey }

    internal fun decodeFeedSources(raw: String?, legacyType: FeedApiType? = null): List<FeedSource> {
        val parsed = raw
            ?.split(',')
            ?.mapNotNull(FeedSource::fromStorageKey)
            ?.distinct()
            .orEmpty()
        if (parsed.isNotEmpty()) return parsed
        return legacyType?.let(::resolveFeedSourcesFromLegacyType) ?: listOf(FeedSource.WEB)
    }

    internal fun deriveLegacyFeedApiType(sources: List<FeedSource>): FeedApiType {
        val normalized = normalizeFeedSources(sources)
        return when {
            normalized == listOf(FeedSource.WEB) -> FeedApiType.WEB
            normalized == listOf(FeedSource.MOBILE) -> FeedApiType.MOBILE
            else -> FeedApiType.MERGED
        }
    }

    fun getFeedSources(context: Context): Flow<List<FeedSource>> = context.settingsDataStore.data
        .map { preferences ->
            val legacy = preferences[KEY_FEED_API_TYPE]?.let(FeedApiType::fromValue)
            decodeFeedSources(preferences[KEY_FEED_SOURCES], legacy)
        }.distinctUntilChanged()

    suspend fun setFeedSources(context: Context, sources: List<FeedSource>) {
        val normalized = normalizeFeedSources(sources)
        val encoded = encodeFeedSources(normalized)
        val legacy = deriveLegacyFeedApiType(normalized)
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FEED_SOURCES] = encoded
            preferences[KEY_FEED_API_TYPE] = legacy.value
        }
        context.getSharedPreferences("feed_api", Context.MODE_PRIVATE)
            .edit()
            .putString("sources", encoded)
            .putInt("type", legacy.value)
            .apply()
    }

    fun getFeedSourcesSync(context: Context): List<FeedSource> {
        val prefs = context.getSharedPreferences("feed_api", Context.MODE_PRIVATE)
        val raw = prefs.getString("sources", null)
        val legacyValue = if (prefs.contains("type")) prefs.getInt("type", FeedApiType.WEB.value) else null
        return decodeFeedSources(raw, legacyValue?.let(FeedApiType::fromValue))
    }
    
    // --- 推荐流类型设置（兼容旧调用方） ---
    fun getFeedApiType(context: Context): Flow<FeedApiType> =
        getFeedSources(context).map(::deriveLegacyFeedApiType)

    suspend fun setFeedApiType(context: Context, type: FeedApiType) {
        setFeedSources(context, resolveFeedSourcesFromLegacyType(type))
    }
    
    //  同步读取推荐流类型（兼容旧调用方）
    fun getFeedApiTypeSync(context: Context): FeedApiType =
        deriveLegacyFeedApiType(getFeedSourcesSync(context))

    // --- 时间线增量刷新开关 ---
    fun getIncrementalTimelineRefresh(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_INCREMENTAL_TIMELINE_REFRESH] ?: false }.distinctUntilChanged()

    suspend fun setIncrementalTimelineRefresh(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_INCREMENTAL_TIMELINE_REFRESH] = value
        }
    }

    fun getHomeRefreshCount(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            normalizeHomeRefreshCount(preferences[KEY_HOME_REFRESH_COUNT] ?: DEFAULT_HOME_REFRESH_COUNT)
        }.distinctUntilChanged()

    suspend fun setHomeRefreshCount(context: Context, count: Int) {
        val normalized = normalizeHomeRefreshCount(count)
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_REFRESH_COUNT] = normalized
        }
        context.getSharedPreferences("feed_api", Context.MODE_PRIVATE)
            .edit()
            .putInt("home_refresh_count", normalized)
            .apply()
    }

    fun getHomeRefreshCountSync(context: Context): Int {
        val value = context.getSharedPreferences("feed_api", Context.MODE_PRIVATE)
            .getInt("home_refresh_count", DEFAULT_HOME_REFRESH_COUNT)
        return normalizeHomeRefreshCount(value)
    }

    // ==========  实验性功能 ==========
    
    private val KEY_AUTO_1080P = booleanPreferencesKey("exp_auto_1080p")
    private val KEY_AUTO_SKIP_OP_ED = booleanPreferencesKey("exp_auto_skip_op_ed")
    private val KEY_PREFETCH_VIDEO = booleanPreferencesKey("exp_prefetch_video")
    private val KEY_DOUBLE_TAP_LIKE = booleanPreferencesKey("exp_double_tap_like")
    
    // --- 已登录用户默认 1080P ---
    fun getAuto1080p(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_AUTO_1080P] ?: true }.distinctUntilChanged()  // 默认开启

    suspend fun setAuto1080p(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_AUTO_1080P] = value }
    }
    
    // --- 自动跳过片头片尾 ---
    fun getAutoSkipOpEd(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_AUTO_SKIP_OP_ED] ?: false }.distinctUntilChanged()

    suspend fun setAutoSkipOpEd(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_AUTO_SKIP_OP_ED] = value }
    }
    
    // --- 预加载下一个视频 ---
    fun getPrefetchVideo(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PREFETCH_VIDEO] ?: false }.distinctUntilChanged()

    suspend fun setPrefetchVideo(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_PREFETCH_VIDEO] = value }
    }
    
    // --- 双击点赞 ---
    fun getDoubleTapLike(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_DOUBLE_TAP_LIKE] ?: true }.distinctUntilChanged()  // 默认开启

    suspend fun setDoubleTapLike(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_DOUBLE_TAP_LIKE] = value }
    }
    
    // ========== 📱 竖屏全屏设置 ==========
    
    private val KEY_PORTRAIT_FULLSCREEN_ENABLED = booleanPreferencesKey("portrait_fullscreen_enabled")
    private val KEY_AUTO_PORTRAIT_FULLSCREEN = booleanPreferencesKey("auto_portrait_fullscreen")
    private val KEY_LAUNCH_TO_PORTRAIT_FEED_ON_STARTUP = booleanPreferencesKey("launch_to_portrait_feed_on_startup")
    private val KEY_PORTRAIT_ONLY_VERTICAL_RECOMMENDATIONS =
        booleanPreferencesKey("portrait_only_vertical_recommendations")
    @Volatile
    private var cachedPortraitOnlyVerticalRecommendations: Boolean? = null
    private const val PORTRAIT_STARTUP_CACHE_PREFS = "portrait_startup_cache"
    private const val CACHE_KEY_LAUNCH_TO_PORTRAIT_FEED = "enabled"
    private val KEY_VERTICAL_VIDEO_RATIO = floatPreferencesKey("vertical_video_ratio")
    @Volatile
    private var cachedVerticalVideoRatio: Float = 1.0f
    
    // --- 竖屏全屏功能开关 (默认开启) ---
    // [New] Easter Egg: Enable Auto Jump after Triple Action
    private val KEY_TRIPLE_JUMP_ENABLED = booleanPreferencesKey("triple_jump_enabled")

    fun getTripleJumpEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_TRIPLE_JUMP_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setTripleJumpEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_TRIPLE_JUMP_ENABLED] = value }
    }

    // --- 订阅文章阅读字号 (0=小 1=标准 2=大) ---
    private val KEY_SUBSCRIPTION_ARTICLE_FONT_SCALE = intPreferencesKey("subscription_article_font_scale")

    private val KEY_SUBSCRIPTION_ARTICLE_WALLPAPER_ENABLED =
        booleanPreferencesKey("subscription_article_wallpaper_enabled")

    fun getSubscriptionArticleWallpaperEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SUBSCRIPTION_ARTICLE_WALLPAPER_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setSubscriptionArticleWallpaperEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUBSCRIPTION_ARTICLE_WALLPAPER_ENABLED] = enabled
        }
    }

    // --- RSS 阅读独立壁纸与回顾板块 ---
    private val KEY_SUBSCRIPTION_ARTICLE_WALLPAPER_URI =
        stringPreferencesKey("subscription_article_wallpaper_uri")
    private val KEY_SUBSCRIPTION_RECAP_ENABLED =
        booleanPreferencesKey("subscription_recap_enabled")
    private val KEY_HISTORY_MEMORY_CARD_ENABLED =
        booleanPreferencesKey("history_memory_card_enabled")

    /** 阅读页独立壁纸 URI；空表示跟随首页壁纸。 */
    fun getSubscriptionArticleWallpaperUri(context: Context): Flow<String> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SUBSCRIPTION_ARTICLE_WALLPAPER_URI] ?: "" }.distinctUntilChanged()

    suspend fun setSubscriptionArticleWallpaperUri(context: Context, uri: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUBSCRIPTION_ARTICLE_WALLPAPER_URI] = uri
        }
    }

    /** 历史页「阅读与观看统计」开关，默认关闭。 */
    fun getSubscriptionRecapEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SUBSCRIPTION_RECAP_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setSubscriptionRecapEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUBSCRIPTION_RECAP_ENABLED] = enabled
        }
    }

    /** 历史页「往日重温」卡片开关，默认开启。 */
    fun getHistoryMemoryCardEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HISTORY_MEMORY_CARD_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setHistoryMemoryCardEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HISTORY_MEMORY_CARD_ENABLED] = enabled
        }
    }

    fun getSubscriptionArticleFontScale(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SUBSCRIPTION_ARTICLE_FONT_SCALE] ?: 1 }.distinctUntilChanged()

    suspend fun setSubscriptionArticleFontScale(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUBSCRIPTION_ARTICLE_FONT_SCALE] = value.coerceIn(0, 2)
        }
    }

    fun getPortraitFullscreenEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PORTRAIT_FULLSCREEN_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setPortraitFullscreenEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_PORTRAIT_FULLSCREEN_ENABLED] = value }
    }
    
    // --- 竖屏视频自动进入全屏 (默认关闭) ---
    fun getAutoPortraitFullscreen(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_AUTO_PORTRAIT_FULLSCREEN] ?: false }.distinctUntilChanged()

    suspend fun setAutoPortraitFullscreen(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_AUTO_PORTRAIT_FULLSCREEN] = value }
    }

    /** Last observed value in this process; null before DataStore emits so callers wait instead of assuming false. */
    fun peekPortraitOnlyVerticalRecommendations(): Boolean? =
        cachedPortraitOnlyVerticalRecommendations

    /** Whether the portrait pager should exclude landscape recommendations (default disabled). */
    fun getPortraitOnlyVerticalRecommendations(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            (preferences[KEY_PORTRAIT_ONLY_VERTICAL_RECOMMENDATIONS] ?: false).also {
                cachedPortraitOnlyVerticalRecommendations = it
            }
        }.distinctUntilChanged()

    suspend fun setPortraitOnlyVerticalRecommendations(context: Context, value: Boolean) {
        cachedPortraitOnlyVerticalRecommendations = value
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PORTRAIT_ONLY_VERTICAL_RECOMMENDATIONS] = value
        }
    }

    fun getLaunchToPortraitFeedOnStartup(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_LAUNCH_TO_PORTRAIT_FEED_ON_STARTUP] ?: false }.distinctUntilChanged()

    suspend fun setLaunchToPortraitFeedOnStartup(context: Context, value: Boolean) {
        editSettingsAndCommitPrefs(
            context = context,
            name = PORTRAIT_STARTUP_CACHE_PREFS,
            editSettings = { this[KEY_LAUNCH_TO_PORTRAIT_FEED_ON_STARTUP] = value },
            editPrefs = { putBoolean(CACHE_KEY_LAUNCH_TO_PORTRAIT_FEED, value) },
        )
    }

    /**
     * 冷启动快速路径。返回 null 表示缓存缺失，调用方必须挂起读取 DataStore 后再决定
     * 初始导航，不能把 null 当成默认 false；自动备份只恢复 DataStore、不恢复这个缓存。
     */
    fun getCachedLaunchToPortraitFeedOnStartup(context: Context): Boolean? {
        val prefs = context.getSharedPreferences(PORTRAIT_STARTUP_CACHE_PREFS, Context.MODE_PRIVATE)
        return if (prefs.contains(CACHE_KEY_LAUNCH_TO_PORTRAIT_FEED)) {
            prefs.getBoolean(CACHE_KEY_LAUNCH_TO_PORTRAIT_FEED, false)
        } else null
    }

    suspend fun resolveLaunchToPortraitFeedOnStartup(context: Context): Boolean {
        getCachedLaunchToPortraitFeedOnStartup(context)?.let { return it }
        return withContext(Dispatchers.IO) {
            val value = context.settingsDataStore.data.first()[KEY_LAUNCH_TO_PORTRAIT_FEED_ON_STARTUP] ?: false
            context.getSharedPreferences(PORTRAIT_STARTUP_CACHE_PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(CACHE_KEY_LAUNCH_TO_PORTRAIT_FEED, value).apply()
            value
        }
    }
    
    fun getCurrentVerticalVideoRatio(): Float = cachedVerticalVideoRatio

    // --- 竖屏视频判断比例 (高度/宽度 > ratio 视为竖屏，默认 1.0) ---
    fun getVerticalVideoRatio(context: Context): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            (preferences[KEY_VERTICAL_VIDEO_RATIO] ?: 1.0f).coerceIn(0.8f, 1.5f).also {
                cachedVerticalVideoRatio = it
            }
        }.distinctUntilChanged()

    suspend fun setVerticalVideoRatio(context: Context, value: Float) {
        val clamped = value.coerceIn(0.8f, 1.5f)
        cachedVerticalVideoRatio = clamped
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_VERTICAL_VIDEO_RATIO] = clamped  // 合理范围
        }
    }
    
    //  同步读取竖屏全屏设置
    fun isPortraitFullscreenEnabledSync(context: Context): Boolean {
        // 使用默认值 true（与 Flow 版本一致）
        val prefs = context.getSharedPreferences("portrait_fullscreen_cache", Context.MODE_PRIVATE)
        return prefs.getBoolean("enabled", true)
    }
    
    // ========== 🔄 自动旋转设置 ==========
    
    private val KEY_AUTO_ROTATE_ENABLED = booleanPreferencesKey("auto_rotate_enabled")
    
    // --- 自动横竖屏切换 (跟随手机传感器方向，默认关闭) ---
    fun getAutoRotateEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_AUTO_ROTATE_ENABLED] ?: false }.distinctUntilChanged()
    
    suspend fun setAutoRotateEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_AUTO_ROTATE_ENABLED] = value }
        // 同步到 SharedPreferences，供同步读取
        context.getSharedPreferences("auto_rotate_cache", Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", value).apply()
    }

    // --- 横屏保持 (自动横竖屏进入横屏后不随倾斜回竖屏，仅手动退出，默认关闭) ---
    private val KEY_LANDSCAPE_HOLD_ENABLED = booleanPreferencesKey("landscape_hold_enabled")

    fun getLandscapeHoldEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_LANDSCAPE_HOLD_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setLandscapeHoldEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_LANDSCAPE_HOLD_ENABLED] = value }
    }
    
    fun isAutoRotateEnabledSync(context: Context): Boolean {
        val prefs = context.getSharedPreferences("auto_rotate_cache", Context.MODE_PRIVATE)
        return prefs.getBoolean("enabled", false)
    }
    
    // ========== 🌐 网络感知画质设置 ==========
    
    private val KEY_WIFI_QUALITY = intPreferencesKey("wifi_default_quality")

    private val KEY_MOBILE_QUALITY = intPreferencesKey("mobile_default_quality")
    //  [New] Video Codec & Audio Quality
    private val KEY_VIDEO_CODEC = stringPreferencesKey("video_codec_preference")
    private val KEY_VIDEO_SECOND_CODEC = stringPreferencesKey("video_second_codec_preference")
    private val KEY_AUDIO_QUALITY = intPreferencesKey("audio_quality_preference")
    private val KEY_SUBSCRIBED_COLLECTION_IDS = stringPreferencesKey("subscribed_collection_ids")
    private val KEY_KNOWN_COLLECTION_SUBSCRIPTION_IDS = stringPreferencesKey("known_collection_subscription_ids")
    private val KEY_COLLECTION_SORT_PREFERENCES = stringPreferencesKey("collection_sort_preferences")
    
    // --- WiFi 默认画质 (默认 80 = 1080P) ---
    fun getWifiQuality(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_WIFI_QUALITY] ?: 80 }.distinctUntilChanged()

    suspend fun setWifiQuality(context: Context, value: Int) {
        val success = editSettingsAndCommitPrefs(
            context, "quality_settings",
            editSettings = { this[KEY_WIFI_QUALITY] = value },
            editPrefs = { putInt("wifi_quality", value) },
        )
        com.android.purebilibili.core.util.Logger.d("SettingsManager", " WiFi 画质已设置: $value (写入成功: $success)")
    }
    
    // --- 流量默认画质 (默认 64 = 720P) ---
    fun getMobileQuality(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_MOBILE_QUALITY] ?: 64 }.distinctUntilChanged()

    suspend fun setMobileQuality(context: Context, value: Int) {
        val success = editSettingsAndCommitPrefs(
            context, "quality_settings",
            editSettings = { this[KEY_MOBILE_QUALITY] = value },
            editPrefs = { putInt("mobile_quality", value) },
        )
        com.android.purebilibili.core.util.Logger.d("SettingsManager", " 流量画质已设置: $value (写入成功: $success)")
    }
    
    //  同步读取画质设置（用于 VideoPlaybackViewModel）
    fun getWifiQualitySync(context: Context): Int {
        return context.getSharedPreferences("quality_settings", Context.MODE_PRIVATE)
            .getInt("wifi_quality", 80)
    }
    
    fun getMobileQualitySync(context: Context): Int {
        return context.getSharedPreferences("quality_settings", Context.MODE_PRIVATE)
            .getInt("mobile_quality", 64)
    }

    private fun activeCollectionSubscriptionMid(identity: AccountSessionIdentity = TokenManager.accountIdentity.value): Long? =
        (identity.mid ?: TokenManager.midCache)?.takeIf { it > 0L }

    fun getSubscribedCollectionIds(context: Context): Flow<Set<String>> =
        kotlinx.coroutines.flow.combine(
            context.settingsDataStore.data,
            TokenManager.accountIdentity,
        ) { preferences, identity ->
            val mid = activeCollectionSubscriptionMid(identity) ?: return@combine emptySet()
            val prefix = "${mid}_"
            decodeCollectionSubscriptionIds(preferences[KEY_SUBSCRIBED_COLLECTION_IDS])
                .mapNotNull { entry ->
                    entry.removePrefix(prefix).takeIf { entry.startsWith(prefix) && it.isNotBlank() }
                }
                .toSet()
        }.distinctUntilChanged()

    fun isCollectionSubscribed(context: Context, collectionId: Long): Flow<Boolean> {
        if (collectionId <= 0L) return kotlinx.coroutines.flow.flowOf(false)
        return kotlinx.coroutines.flow.combine(
            context.settingsDataStore.data,
            TokenManager.accountIdentity,
        ) { preferences, identity ->
            val key = buildAccountScopedCollectionSubscriptionKey(
                accountMid = activeCollectionSubscriptionMid(identity),
                collectionId = collectionId,
            ) ?: return@combine false
            key in decodeCollectionSubscriptionIds(preferences[KEY_SUBSCRIBED_COLLECTION_IDS])
        }.distinctUntilChanged()
    }

    /** 缓存按当前主账号 mid 隔离，未登录返回未知，旧版无前缀条目不跨账号泄漏。 */
    fun getCollectionSubscriptionState(context: Context, collectionId: Long): Flow<Boolean?> {
        if (collectionId <= 0L) return kotlinx.coroutines.flow.flowOf(null)
        return kotlinx.coroutines.flow.combine(
            context.settingsDataStore.data,
            TokenManager.accountIdentity,
        ) { preferences, identity ->
            val mid = activeCollectionSubscriptionMid(identity) ?: return@combine null
            resolveAccountCollectionSubscriptionState(
                subscribedIds = decodeCollectionSubscriptionIds(preferences[KEY_SUBSCRIBED_COLLECTION_IDS]),
                knownIds = decodeCollectionSubscriptionIds(preferences[KEY_KNOWN_COLLECTION_SUBSCRIPTION_IDS]),
                accountMid = mid,
                collectionId = collectionId,
            )
        }.distinctUntilChanged()
    }

    suspend fun toggleCollectionSubscription(context: Context, collectionId: Long) {
        val mid = activeCollectionSubscriptionMid() ?: return
        if (collectionId <= 0L) return
        context.settingsDataStore.edit { preferences ->
            val current = decodeCollectionSubscriptionIds(preferences[KEY_SUBSCRIBED_COLLECTION_IDS])
            preferences[KEY_SUBSCRIBED_COLLECTION_IDS] = encodeCollectionSubscriptionIds(
                toggleAccountCollectionSubscription(current, mid, collectionId)
            )
        }
    }

    suspend fun setCollectionSubscription(context: Context, collectionId: Long, subscribed: Boolean) {
        val mid = activeCollectionSubscriptionMid() ?: return
        val key = buildAccountScopedCollectionSubscriptionKey(mid, collectionId) ?: return
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_KNOWN_COLLECTION_SUBSCRIPTION_IDS] = encodeCollectionSubscriptionIds(
                decodeCollectionSubscriptionIds(preferences[KEY_KNOWN_COLLECTION_SUBSCRIPTION_IDS]) + key
            )
            val current = decodeCollectionSubscriptionIds(preferences[KEY_SUBSCRIBED_COLLECTION_IDS])
            preferences[KEY_SUBSCRIBED_COLLECTION_IDS] = encodeCollectionSubscriptionIds(
                setAccountCollectionSubscription(current, mid, collectionId, subscribed)
            )
        }
    }

    fun getCollectionSortPreferences(context: Context): Flow<Map<Long, CollectionSortMode>> =
        context.settingsDataStore.data
            .map { preferences -> decodeCollectionSortPreferences(preferences[KEY_COLLECTION_SORT_PREFERENCES]) }
            .distinctUntilChanged()

    fun getCollectionSortMode(context: Context, collectionId: Long): Flow<CollectionSortMode> {
        if (collectionId <= 0L) return kotlinx.coroutines.flow.flowOf(CollectionSortMode.ASCENDING)
        return getCollectionSortPreferences(context)
            .map { preferences -> preferences[collectionId] ?: CollectionSortMode.ASCENDING }
            .distinctUntilChanged()
    }

    suspend fun setCollectionSortMode(
        context: Context,
        collectionId: Long,
        sortMode: CollectionSortMode
    ) {
        if (collectionId <= 0L) return
        context.settingsDataStore.edit { preferences ->
            val current = decodeCollectionSortPreferences(
                preferences[KEY_COLLECTION_SORT_PREFERENCES]
            ).toMutableMap()
            if (sortMode == CollectionSortMode.ASCENDING) {
                current.remove(collectionId)
            } else {
                current[collectionId] = sortMode
            }
            preferences[KEY_COLLECTION_SORT_PREFERENCES] = encodeCollectionSortPreferences(current)
        }
    }
    
    // --- 🚀 自动最高画质 (开启后忽略上方设置，始终选择最高可用画质) ---
    private val KEY_AUTO_HIGHEST_QUALITY = booleanPreferencesKey("auto_highest_quality")
    
    fun getAutoHighestQuality(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_AUTO_HIGHEST_QUALITY] ?: false }.distinctUntilChanged()  // 默认关闭
    
    suspend fun setAutoHighestQuality(context: Context, value: Boolean) {
        editSettingsAndCommitPrefs(
            context, "quality_settings",
            editSettings = { this[KEY_AUTO_HIGHEST_QUALITY] = value },
            editPrefs = { putBoolean("auto_highest_quality", value) },
        )
        com.android.purebilibili.core.util.Logger.d("SettingsManager", "🚀 自动最高画质: $value")
    }
    
    fun getAutoHighestQualitySync(context: Context): Boolean {
        return context.getSharedPreferences("quality_settings", Context.MODE_PRIVATE)
            .getBoolean("auto_highest_quality", false)
    }

    // --- Video Codec Preference (Default: HEVC/hev1) ---
    // Values: "avc1" (AVC), "hev1" (HEVC), "av01" (AV1)
    fun getVideoCodec(context: Context): Flow<String> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_VIDEO_CODEC] ?: "hev1" }.distinctUntilChanged()

    suspend fun setVideoCodec(context: Context, value: String) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_VIDEO_CODEC] = value }
        // Sync to SharedPreferences for synchronous access
        context.getSharedPreferences("quality_settings", Context.MODE_PRIVATE)
            .edit().putString("video_codec", value).apply()
    }

    fun getVideoCodecSync(context: Context): String {
        return context.getSharedPreferences("quality_settings", Context.MODE_PRIVATE)
            .getString("video_codec", "hev1") ?: "hev1"
    }

    // --- Secondary Video Codec Preference (Default: AVC/avc1) ---
    fun getVideoSecondCodec(context: Context): Flow<String> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_VIDEO_SECOND_CODEC] ?: "avc1" }.distinctUntilChanged()

    suspend fun setVideoSecondCodec(context: Context, value: String) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_VIDEO_SECOND_CODEC] = value }
        context.getSharedPreferences("quality_settings", Context.MODE_PRIVATE)
            .edit().putString("video_second_codec", value).apply()
    }

    fun getVideoSecondCodecSync(context: Context): String {
        return context.getSharedPreferences("quality_settings", Context.MODE_PRIVATE)
            .getString("video_second_codec", "avc1") ?: "avc1"
    }

    // --- Audio Quality Preference (Default: 30280 = 192K) ---
    // Special Values: -1 (Auto/Highest)
    fun getAudioQuality(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> 
            val value = preferences[KEY_AUDIO_QUALITY] ?: -1
            com.android.purebilibili.core.util.Logger.d("SettingsManager", "📻 getAudioQuality Flow emitting: $value")
            value 
        }.distinctUntilChanged()

    suspend fun setAudioQuality(context: Context, value: Int) {
        com.android.purebilibili.core.util.Logger.d("SettingsManager", "📻 setAudioQuality called with: $value")
        val result = editSettingsAndCommitPrefs(
            context, "quality_settings",
            editSettings = {
                this[KEY_AUDIO_QUALITY] = value
                com.android.purebilibili.core.util.Logger.d("SettingsManager", "📻 setAudioQuality DataStore written: $value")
            },
            editPrefs = { putInt("audio_quality", value) },
        )
        com.android.purebilibili.core.util.Logger.d("SettingsManager", "📻 setAudioQuality SharedPrefs committed: $value, success=$result")
    }

    // --- 评论默认排序 (2=最新,3=最热) ---
    fun getCommentDefaultSortMode(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            val value = preferences[KEY_COMMENT_DEFAULT_SORT_MODE] ?: 3
            if (value == 2 || value == 3) value else 3
        }.distinctUntilChanged()

    suspend fun setCommentDefaultSortMode(context: Context, value: Int) {
        val normalized = if (value == 2 || value == 3) value else 3
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMMENT_DEFAULT_SORT_MODE] = normalized
        }
        context.getSharedPreferences("comment_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt("default_sort_mode", normalized)
            .apply()
    }

    fun getCommentDefaultSortModeSync(context: Context): Int {
        val value = context.getSharedPreferences("comment_settings", Context.MODE_PRIVATE)
            .getInt("default_sort_mode", 3)
        return if (value == 2 || value == 3) value else 3
    }

    fun getCommentFraudDetectionEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_COMMENT_FRAUD_DETECTION_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setCommentFraudDetectionEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMMENT_FRAUD_DETECTION_ENABLED] = enabled
        }
    }

    fun getAutoCacheClearInterval(context: Context): Flow<AutoCacheClearInterval> =
        context.settingsDataStore.data.map { preferences ->
            val days = preferences[KEY_AUTO_CACHE_CLEAR_INTERVAL] ?: AutoCacheClearInterval.NEVER.days
            AutoCacheClearInterval.entries.firstOrNull { it.days == days } ?: AutoCacheClearInterval.NEVER
        }.distinctUntilChanged()

    suspend fun setAutoCacheClearInterval(context: Context, interval: AutoCacheClearInterval) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_AUTO_CACHE_CLEAR_INTERVAL] = interval.days
        }
    }

    fun getAutoCacheClearThresholdGb(context: Context): Flow<Int> =
        context.settingsDataStore.data.map { preferences ->
            (preferences[KEY_AUTO_CACHE_CLEAR_THRESHOLD_GB]
                ?: DEFAULT_AUTO_CACHE_CLEAR_THRESHOLD_GB).coerceIn(1, 20)
        }.distinctUntilChanged()

    suspend fun setAutoCacheClearThresholdGb(context: Context, thresholdGb: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_AUTO_CACHE_CLEAR_THRESHOLD_GB] = thresholdGb.coerceIn(1, 20)
        }
    }

    suspend fun getLastAutoCacheClearAt(context: Context): Long =
        context.settingsDataStore.data.first()[KEY_LAST_AUTO_CACHE_CLEAR_AT] ?: 0L

    suspend fun setLastAutoCacheClearAt(context: Context, timestamp: Long) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LAST_AUTO_CACHE_CLEAR_AT] = timestamp.coerceAtLeast(0L)
        }
    }

    fun getCommentAvatarPushEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_COMMENT_AVATAR_PUSH_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setCommentAvatarPushEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMMENT_AVATAR_PUSH_ENABLED] = enabled
        }
    }

    fun getCommentMemberDecorationsEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_COMMENT_MEMBER_DECORATIONS_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setCommentMemberDecorationsEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMMENT_MEMBER_DECORATIONS_ENABLED] = enabled
        }
    }

    data class CommentDisplaySettings(
        val subReplyPreviewLikesEnabled: Boolean = true,
        val commentIpLocationEnabled: Boolean = true,
        val commentSexEnabled: Boolean = false,
        val detailedCommentTimeEnabled: Boolean = false,
        val commentReplyPreviewVisible: Boolean = true,
        val commentHideSearchKeywords: Boolean = true,
    )

    val DEFAULT_INITIAL_APP_THEME_CONFIG = com.android.purebilibili.core.ui.AppThemeConfig(
        blurIntensity = BlurIntensity.THIN,
        headerBlurEnabled = true,
        bottomBarBlurEnabled = false,
        progressiveTopBlurEnabled = true,
        progressiveTopFadeEnabled = true,
        hapticFeedbackEnabled = true,
        hapticSettings = com.android.purebilibili.core.ui.AppHapticSettings(),
        hapticTexture = com.android.purebilibili.core.ui.AppHapticTexture.CRISP_TIGHT,
        globalTextTapCopyEnabled = false,
        uiEntranceAnimationEnabled = true,
        globalDragFeedbackEnabled = true,
        statusPillEnabled = true,
        modalSheetDepthEnabled = true,
        interactiveImeScrollEnabled = true,
        seekPreviewPendulumEnabled = true,
        runtimeVisualGuardEnabled = true,
        nativeMiuixPopupsEnabled = true,
        liquidGlassEnabled = true,
        playerGlassEnabled = true,
        popupGlassEnabled = true,
        nowPlayingGlassEnabled = true,
        liquidControlsUseThemeColor = false,
        liquidSwitchThumbMode = com.android.purebilibili.core.ui.LiquidSwitchThumbMode.THEME,
    )

    @Volatile
    private var lastAppThemeConfig: com.android.purebilibili.core.ui.AppThemeConfig = DEFAULT_INITIAL_APP_THEME_CONFIG

    /** 供新启动的独立窗口（如 VideoActivity）在首帧复用主进程已有主题快照，零磁盘 I/O 且避免首帧样式闪跳。 */
    fun getInitialAppThemeConfig(): com.android.purebilibili.core.ui.AppThemeConfig = lastAppThemeConfig

    /** 单次映射主宿主全部视觉/交互运行时配置，避免 Activity 根部挂载十余个独立 DataStore 订阅。 */
    fun getAppThemeConfig(context: Context): Flow<com.android.purebilibili.core.ui.AppThemeConfig> =
        context.settingsDataStore.data
            .map { preferences ->
                val liquidGlassMasterEnabled = preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED] ?: true
                val liquidGlassScenes = com.android.purebilibili.core.ui.AppLiquidGlassSettings(
                    preferences[KEY_LIQUID_GLASS_SCENES_DISABLED] ?: 0
                )
                val headerBlurMode = resolveHomeHeaderBlurModePreference(
                    rawMode = preferences[KEY_HOME_HEADER_BLUR_MODE],
                    legacyEnabled = preferences[KEY_HEADER_BLUR_ENABLED],
                )
                val blurIntensity = when (preferences[KEY_BLUR_INTENSITY]) {
                    "THICK" -> BlurIntensity.THICK
                    "APPLE_DOCK" -> BlurIntensity.APPLE_DOCK
                    else -> BlurIntensity.THIN
                }
                val thumbMode = com.android.purebilibili.core.ui.LiquidSwitchThumbMode.entries.firstOrNull {
                    it.name == preferences[KEY_LIQUID_SWITCH_THUMB_MODE]
                } ?: com.android.purebilibili.core.ui.LiquidSwitchThumbMode.THEME
                com.android.purebilibili.core.ui.AppThemeConfig(
                    blurIntensity = blurIntensity,
                    headerBlurEnabled = headerBlurMode != HomeHeaderBlurMode.ALWAYS_OFF,
                    bottomBarBlurEnabled = preferences[KEY_BOTTOM_BAR_BLUR_ENABLED] ?: false,
                    progressiveTopBlurEnabled = preferences[KEY_PROGRESSIVE_TOP_BLUR_ENABLED] ?: false,
                    progressiveTopFadeEnabled = preferences[KEY_PROGRESSIVE_TOP_FADE_ENABLED] ?: true,
                    hapticFeedbackEnabled = preferences[KEY_HAPTIC_FEEDBACK_ENABLED] ?: true,
                    hapticSettings = com.android.purebilibili.core.ui.AppHapticSettings(
                        preferences[KEY_HAPTIC_SCENES_DISABLED] ?: 0
                    ),
                    hapticTexture = resolveHapticTexturePreference(preferences[KEY_HAPTIC_TEXTURE]),
                    globalTextTapCopyEnabled = preferences[KEY_GLOBAL_TEXT_TAP_COPY_ENABLED] ?: false,
                    uiEntranceAnimationEnabled = preferences[KEY_UI_ENTRANCE_ANIMATION_ENABLED] ?: true,
                    globalDragFeedbackEnabled = preferences[KEY_GLOBAL_DRAG_FEEDBACK_ENABLED] ?: true,
                    statusPillEnabled = preferences[KEY_STATUS_PILL_ENABLED] ?: true,
                    modalSheetDepthEnabled = preferences[KEY_MODAL_SHEET_DEPTH_ENABLED] ?: true,
                    interactiveImeScrollEnabled = preferences[KEY_INTERACTIVE_IME_SCROLL_ENABLED] ?: true,
                    seekPreviewPendulumEnabled = preferences[KEY_SEEK_PREVIEW_PENDULUM_ENABLED] ?: true,
                    runtimeVisualGuardEnabled = preferences[KEY_RUNTIME_VISUAL_GUARD_ENABLED] ?: true,
                    nativeMiuixPopupsEnabled = true,
                    liquidGlassEnabled = liquidGlassMasterEnabled && liquidGlassScenes.isEnabled(
                        com.android.purebilibili.core.ui.AppLiquidGlassScene.OTHER_COMPONENTS
                    ),
                    playerGlassEnabled = liquidGlassMasterEnabled && liquidGlassScenes.isEnabled(
                        com.android.purebilibili.core.ui.AppLiquidGlassScene.PLAYER_CONTROLS
                    ),
                    popupGlassEnabled = liquidGlassMasterEnabled && liquidGlassScenes.isEnabled(
                        com.android.purebilibili.core.ui.AppLiquidGlassScene.MENUS_DIALOGS
                    ),
                    nowPlayingGlassEnabled = liquidGlassMasterEnabled && liquidGlassScenes.isEnabled(
                        com.android.purebilibili.core.ui.AppLiquidGlassScene.NOW_PLAYING
                    ),
                    liquidControlsUseThemeColor = preferences[KEY_LIQUID_CONTROLS_USE_THEME_COLOR] ?: false,
                    liquidSwitchThumbMode = thumbMode,
                    focusViewingHideStatsEnabled = preferences[KEY_FOCUS_VIEWING_HIDE_STATS_ENABLED] ?: false,
                ).also { lastAppThemeConfig = it }
            }
            .distinctUntilChanged()

    data class PlayerOverlaySettings(
        val showFullscreenLockButton: Boolean = true,
        val showFullscreenScreenshotButton: Boolean = true,
        val showFullscreenBatteryLevel: Boolean = true,
        val showFullscreenTime: Boolean = true,
        val showFullscreenActionItems: Boolean = true,
        val showOnlineCount: Boolean = false,
        val chapterDisplayMode: ChapterDisplayMode = ChapterDisplayMode.WITH_CONTROLS,
        val bottomProgressBehavior: BottomProgressBehavior = BottomProgressBehavior.ALWAYS_HIDE,
        val playerControlVisibility: PlayerControlVisibilitySettings = PlayerControlVisibilitySettings(),
        val progressPlacement: PlayerProgressPlacement = PlayerProgressPlacement.ABOVE_CONTROLS,
        val playbackCompletionBehavior: PlaybackCompletionBehavior = PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC,
        val immersiveVideoPageStatusBar: Boolean = false,
        val progressFineScrubbingEnabled: Boolean = true,
        val progressSnapAndOriginCancelEnabled: Boolean = true,
        val progressRelativeDragEnabled: Boolean = false,
    )

    /** 单次映射横屏/全屏播放控制层全部 UI 开关，避免 VideoPlayerOverlay 挂载十余个独立 DataStore 订阅。 */
    fun getPlayerOverlaySettings(context: Context): Flow<PlayerOverlaySettings> =
        context.settingsDataStore.data
            .map { preferences ->
                PlayerOverlaySettings(
                    showFullscreenLockButton = preferences[KEY_SHOW_FULLSCREEN_LOCK_BUTTON] ?: true,
                    showFullscreenScreenshotButton = preferences[KEY_SHOW_FULLSCREEN_SCREENSHOT_BUTTON] ?: true,
                    showFullscreenBatteryLevel = preferences[KEY_SHOW_FULLSCREEN_BATTERY_LEVEL] ?: true,
                    showFullscreenTime = preferences[KEY_SHOW_FULLSCREEN_TIME] ?: true,
                    showFullscreenActionItems = preferences[KEY_SHOW_FULLSCREEN_ACTION_ITEMS] ?: true,
                    showOnlineCount = preferences[KEY_SHOW_ONLINE_COUNT] ?: false,
                    chapterDisplayMode = ChapterDisplayMode.fromValue(
                        preferences[KEY_CHAPTER_DISPLAY_MODE] ?: ChapterDisplayMode.WITH_CONTROLS.value
                    ),
                    bottomProgressBehavior = BottomProgressBehavior.fromValue(
                        preferences[KEY_BOTTOM_PROGRESS_BEHAVIOR] ?: BottomProgressBehavior.ALWAYS_HIDE.value
                    ),
                    playerControlVisibility = PlayerControlVisibilitySettings(
                        showCastButton = preferences[KEY_SHOW_PLAYER_CAST_BUTTON] ?: true,
                        showFollowButton = preferences[KEY_SHOW_VIDEO_FOLLOW_BUTTON] ?: true,
                        compactPlayerChrome = preferences[KEY_COMPACT_PLAYER_CHROME] ?: false,
                    ),
                    progressPlacement = PlayerProgressPlacement.fromValue(
                        preferences[KEY_PLAYER_PROGRESS_PLACEMENT] ?: PlayerProgressPlacement.ABOVE_CONTROLS.value
                    ),
                    playbackCompletionBehavior = PlaybackCompletionBehavior.fromValue(
                        preferences[KEY_PLAYBACK_COMPLETION_BEHAVIOR]
                            ?: PlaybackCompletionBehavior.CONTINUE_CURRENT_LOGIC.value
                    ),
                    immersiveVideoPageStatusBar = preferences[KEY_HIDE_VIDEO_PAGE_STATUS_BAR] ?: false,
                    progressFineScrubbingEnabled = preferences[KEY_PROGRESS_FINE_SCRUBBING_ENABLED] ?: true,
                    progressSnapAndOriginCancelEnabled = preferences[KEY_PROGRESS_SNAP_AND_ORIGIN_CANCEL_ENABLED] ?: true,
                    progressRelativeDragEnabled = preferences[KEY_PROGRESS_RELATIVE_DRAG_ENABLED] ?: false,
                )
            }
            .distinctUntilChanged()

    data class PortraitPlayerSettings(
        val longPressSpeed: Float = DEFAULT_LONG_PRESS_SPEED,
        val longPressSpeedHintCloseEnabled: Boolean = false,
        val longPressSpeedHintHidden: Boolean = false,
        val longPressSpeedHintScale: Float = LONG_PRESS_SPEED_HINT_DEFAULT_SCALE,
        val longPressSpeedHintAlpha: Float = LONG_PRESS_SPEED_HINT_DEFAULT_ALPHA,
        val doubleTapSeekEnabled: Boolean = false,
        val seekForwardSeconds: Int = 10,
        val seekBackwardSeconds: Int = 10,
        val pipNoDanmakuEnabled: Boolean = false,
        val subtitleAutoPreference: SubtitleAutoPreference = SubtitleAutoPreference.OFF,
        val letterboxAmbientHazeEnabled: Boolean = true,
        val portraitHeatmapEnabled: Boolean = false,
        val diagnosticLoggingEnabled: Boolean = DEFAULT_PLAYER_DIAGNOSTIC_LOGGING_ENABLED,
    )

    /** 单次映射竖屏播放流共享设置，由 PortraitVideoPager 顶层订阅一次后下发各页。 */
    fun getPortraitPlayerSettings(context: Context): Flow<PortraitPlayerSettings> =
        context.settingsDataStore.data
            .map { preferences ->
                val rawSubtitle = preferences[KEY_SUBTITLE_AUTO_PREFERENCE] ?: SubtitleAutoPreference.OFF.ordinal
                PortraitPlayerSettings(
                    longPressSpeed = normalizeLongPressSpeed(
                        preferences[com.android.purebilibili.core.store.player.longPressSpeedPreferenceKey]
                            ?: DEFAULT_LONG_PRESS_SPEED
                    ),
                    longPressSpeedHintCloseEnabled = preferences[KEY_LONG_PRESS_SPEED_HINT_CLOSE_ENABLED] ?: false,
                    longPressSpeedHintHidden = preferences[KEY_LONG_PRESS_SPEED_HINT_HIDDEN] ?: false,
                    longPressSpeedHintScale = normalizeLongPressSpeedHintScale(
                        preferences[KEY_LONG_PRESS_SPEED_HINT_SCALE] ?: LONG_PRESS_SPEED_HINT_DEFAULT_SCALE
                    ),
                    longPressSpeedHintAlpha = normalizeLongPressSpeedHintAlpha(
                        preferences[KEY_LONG_PRESS_SPEED_HINT_ALPHA] ?: LONG_PRESS_SPEED_HINT_DEFAULT_ALPHA
                    ),
                    doubleTapSeekEnabled = preferences[KEY_DOUBLE_TAP_SEEK_ENABLED] ?: false,
                    seekForwardSeconds = preferences[KEY_SEEK_FORWARD_SECONDS] ?: 10,
                    seekBackwardSeconds = preferences[KEY_SEEK_BACKWARD_SECONDS] ?: 10,
                    pipNoDanmakuEnabled = preferences[KEY_PIP_NO_DANMAKU] ?: false,
                    subtitleAutoPreference = SubtitleAutoPreference.entries.getOrElse(rawSubtitle) {
                        SubtitleAutoPreference.OFF
                    },
                    letterboxAmbientHazeEnabled = preferences[KEY_PORTRAIT_LETTERBOX_AMBIENT_HAZE] ?: true,
                    portraitHeatmapEnabled = preferences[KEY_PROGRESS_PEAK_DANMAKU_ENABLED] ?: false,
                    diagnosticLoggingEnabled = preferences[KEY_PLAYER_DIAGNOSTIC_LOGGING_ENABLED]
                        ?: DEFAULT_PLAYER_DIAGNOSTIC_LOGGING_ENABLED,
                )
            }
            .distinctUntilChanged()

    /** 单次映射全局评论显示偏好，供 Activity 根组合消费。 */
    fun getCommentDisplaySettings(context: Context): Flow<CommentDisplaySettings> =
        context.settingsDataStore.data
            .map { preferences ->
                CommentDisplaySettings(
                    subReplyPreviewLikesEnabled = preferences[KEY_SUB_REPLY_PREVIEW_LIKES_ENABLED] ?: true,
                    commentIpLocationEnabled = preferences[KEY_COMMENT_IP_LOCATION_ENABLED] ?: true,
                    commentSexEnabled = preferences[KEY_COMMENT_SEX_ENABLED] ?: false,
                    detailedCommentTimeEnabled = preferences[KEY_DETAILED_COMMENT_TIME_ENABLED] ?: false,
                    commentReplyPreviewVisible = preferences[KEY_COMMENT_REPLY_PREVIEW_VISIBLE] ?: true,
                    commentHideSearchKeywords = preferences[KEY_COMMENT_HIDE_SEARCH_KEYWORDS] ?: true,
                )
            }
            .distinctUntilChanged()

    fun getSubReplyPreviewLikesEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_SUB_REPLY_PREVIEW_LIKES_ENABLED] ?: true }
            .distinctUntilChanged()

    suspend fun setSubReplyPreviewLikesEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUB_REPLY_PREVIEW_LIKES_ENABLED] = enabled
        }
    }

    fun getCommentIpLocationEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_COMMENT_IP_LOCATION_ENABLED] ?: true }
            .distinctUntilChanged()

    suspend fun setCommentIpLocationEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMMENT_IP_LOCATION_ENABLED] = enabled
        }
    }

    fun getCommentSexEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_COMMENT_SEX_ENABLED] ?: false }
            .distinctUntilChanged()

    suspend fun setCommentSexEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMMENT_SEX_ENABLED] = enabled
        }
    }

    fun getCommentHideSearchKeywords(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_COMMENT_HIDE_SEARCH_KEYWORDS] ?: true }
            .distinctUntilChanged()

    suspend fun setCommentHideSearchKeywords(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMMENT_HIDE_SEARCH_KEYWORDS] = enabled
        }
    }

    fun getDetailedCommentTimeEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_DETAILED_COMMENT_TIME_ENABLED] ?: false }
            .distinctUntilChanged()

    /** 评论楼中楼预览是否显示；入口在评论右上角菜单，默认显示。 */
    fun getCommentReplyPreviewVisible(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_COMMENT_REPLY_PREVIEW_VISIBLE] ?: true }
            .distinctUntilChanged()

    suspend fun setCommentReplyPreviewVisible(context: Context, visible: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMMENT_REPLY_PREVIEW_VISIBLE] = visible
        }
    }

    /**
     * 评论右上角菜单的落盘入口：弹层关闭会取消其 rememberCoroutineScope，
     * 挂起写盘必须在调用方作用域之外完成，否则开关可能一次都写不进去。
     */
    fun setCommentReplyPreviewVisibleDetached(context: Context, visible: Boolean) {
        preferenceWriteScope.launch {
            setCommentReplyPreviewVisible(context.applicationContext, visible)
        }
    }

    suspend fun setDetailedCommentTimeEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DETAILED_COMMENT_TIME_ENABLED] = enabled
        }
    }

    /** 评论长按菜单的落盘入口：与回复按钮开关同因，写入不依赖弹层作用域。 */
    fun setDetailedCommentTimeEnabledDetached(context: Context, enabled: Boolean) {
        preferenceWriteScope.launch {
            setDetailedCommentTimeEnabled(context.applicationContext, enabled)
        }
    }

    fun getSubReplyThreadedEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_SUB_REPLY_THREADED_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setSubReplyThreadedEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUB_REPLY_THREADED_ENABLED] = enabled
        }
    }

    fun getSubReplyLoadedCountEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_SUB_REPLY_LOADED_COUNT_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setSubReplyLoadedCountEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUB_REPLY_LOADED_COUNT_ENABLED] = enabled
        }
    }

    fun getImagePreviewLongPressSaveEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_IMAGE_PREVIEW_LONG_PRESS_SAVE_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setImagePreviewLongPressSaveEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_IMAGE_PREVIEW_LONG_PRESS_SAVE_ENABLED] = enabled
        }
    }

    fun getImagePreview3dPageEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_IMAGE_PREVIEW_3D_PAGE_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setImagePreview3dPageEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_IMAGE_PREVIEW_3D_PAGE_ENABLED] = enabled
        }
    }
    
    // ==========  空降助手 (SponsorBlock) ==========
    
    private val KEY_SPONSOR_BLOCK_ENABLED = booleanPreferencesKey("sponsor_block_enabled")
    private val KEY_SPONSOR_BLOCK_AUTO_SKIP = booleanPreferencesKey("sponsor_block_auto_skip")
    
    // --- 空降助手开关 ---
    fun getSponsorBlockEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SPONSOR_BLOCK_ENABLED] ?: false }.distinctUntilChanged()  // 默认关闭

    suspend fun setSponsorBlockEnabled(context: Context, value: Boolean) {
        com.android.purebilibili.core.plugin.PluginManager.setEnabled(
            com.android.purebilibili.core.plugin.BuiltinPluginIds.SPONSOR_BLOCK, value
        )
    }

    internal suspend fun persistSponsorBlockEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_SPONSOR_BLOCK_ENABLED] = value }
    }
    
    // --- 自动跳过（true=自动跳过, false=显示提示按钮）---
    fun getSponsorBlockAutoSkip(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SPONSOR_BLOCK_AUTO_SKIP] ?: true }.distinctUntilChanged()  // 默认自动跳过

    suspend fun setSponsorBlockAutoSkip(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_SPONSOR_BLOCK_AUTO_SKIP] = value }
    }
    
    // ==========  崩溃追踪 (Crashlytics) ==========
    
    private val KEY_CRASH_TRACKING_ENABLED = booleanPreferencesKey("crash_tracking_enabled")
    private val KEY_ENHANCED_DIAGNOSTIC_LOGGING_ENABLED =
        booleanPreferencesKey("enhanced_diagnostic_logging_enabled")
    // KEY_CRASH_TRACKING_CONSENT_SHOWN 已在顶部定义
    
    // --- 崩溃追踪开关 ---
    fun getCrashTrackingEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_CRASH_TRACKING_ENABLED] ?: DEFAULT_CRASH_TRACKING_ENABLED }.distinctUntilChanged()

    internal data class TelemetryPreferences(
        val crashTrackingEnabled: Boolean,
        val analyticsEnabled: Boolean,
        val privacyModeEnabled: Boolean,
    )

    internal suspend fun readTelemetryPreferences(context: Context): TelemetryPreferences {
        return telemetryPreferences(context.settingsDataStore.data.first())
    }

    private fun telemetryPreferences(preferences: Preferences): TelemetryPreferences =
        TelemetryPreferences(
            crashTrackingEnabled = preferences[KEY_CRASH_TRACKING_ENABLED] ?: DEFAULT_CRASH_TRACKING_ENABLED,
            analyticsEnabled = preferences[KEY_ANALYTICS_ENABLED] ?: DEFAULT_ANALYTICS_ENABLED,
            privacyModeEnabled = preferences[KEY_PRIVACY_MODE_ENABLED] ?: false,
        )

    suspend fun setCrashTrackingEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_CRASH_TRACKING_ENABLED] = value }
        //  同步到 SharedPreferences，供 Application 同步读取
        context.getSharedPreferences("crash_tracking", Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", value).apply()
    }

    // --- 增强诊断日志（默认关闭，用户主动开启）---
    fun getEnhancedDiagnosticLoggingEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_ENHANCED_DIAGNOSTIC_LOGGING_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setEnhancedDiagnosticLoggingEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_ENHANCED_DIAGNOSTIC_LOGGING_ENABLED] = value
        }
        // Application 冷启动阶段需要同步读取，避免错过启动期诊断信息。
        context.getSharedPreferences(ENHANCED_DIAGNOSTIC_LOG_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(ENHANCED_DIAGNOSTIC_LOG_PREF_KEY, value)
            .apply()
    }
    
    // --- 崩溃追踪首次提示是否已显示 ---
    fun getCrashTrackingConsentShown(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_CRASH_TRACKING_CONSENT_SHOWN] ?: false }.distinctUntilChanged()

    suspend fun setCrashTrackingConsentShown(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_CRASH_TRACKING_CONSENT_SHOWN] = value }
    }
    
    // ==========  用户行为分析 (Analytics) ==========
    
    private val KEY_ANALYTICS_ENABLED = booleanPreferencesKey("analytics_enabled")
    private val KEY_AUTO_CHECK_APP_UPDATE = booleanPreferencesKey("auto_check_app_update")
    
    // --- Analytics 开关 (与崩溃追踪共享设置) ---
    fun getAnalyticsEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_ANALYTICS_ENABLED] ?: DEFAULT_ANALYTICS_ENABLED }.distinctUntilChanged()

    suspend fun setAnalyticsEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_ANALYTICS_ENABLED] = value }
        //  同步到 SharedPreferences，供 Application 同步读取
        context.getSharedPreferences("analytics_tracking", Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", value).apply()
    }

    // ==========  应用更新 ==========
    private val KEY_APP_UPDATE_CHANNEL = intPreferencesKey("app_update_channel")
    private val KEY_APP_UPDATE_MIRROR_ENABLED = booleanPreferencesKey("app_update_mirror_enabled")
    private val KEY_APP_UPDATE_MIRROR = stringPreferencesKey("app_update_mirror")
    private val KEY_APP_UPDATE_CUSTOM_MIRROR = stringPreferencesKey("app_update_custom_mirror")

    /**
     *  更新检测渠道
     * - STABLE: 正式版渠道，仅检测稳定版本
     * - BETA: 测试版渠道，同时检测预发布（Beta / RC）版本
     */
    enum class AppUpdateChannel(val value: Int, private val defaultLabel: String, private val defaultDescription: String) {
        STABLE(0, "正式版", "仅检测稳定版本"),
        BETA(1, "测试版", "同时检测测试版与预发布版本");
    val label: String
        get() = when (this) {
            STABLE -> R.string.w16a_rel_stable
            BETA -> R.string.w16a_rel_beta
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            STABLE -> R.string.w17_upd_stable_d
            BETA -> R.string.w17_upd_beta_d
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
            fun fromValue(value: Int): AppUpdateChannel = entries.find { it.value == value } ?: STABLE
        }
    }

    fun getAutoCheckAppUpdate(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_AUTO_CHECK_APP_UPDATE] ?: true }.distinctUntilChanged() // 默认开启

    suspend fun setAutoCheckAppUpdate(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_AUTO_CHECK_APP_UPDATE] = value }
    }

    // --- 更新检测渠道（默认正式版，保留用户已保存的选择）---
    fun getAppUpdateChannel(context: Context): Flow<AppUpdateChannel> = context.settingsDataStore.data
        .map { preferences ->
            AppUpdateChannel.fromValue(preferences[KEY_APP_UPDATE_CHANNEL] ?: AppUpdateChannel.STABLE.value)
        }.distinctUntilChanged()

    suspend fun setAppUpdateChannel(context: Context, channel: AppUpdateChannel) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_APP_UPDATE_CHANNEL] = channel.value }
    }

    private fun Preferences.toAppUpdateMirrorPreference(): AppUpdateMirrorPreference =
        AppUpdateMirrorPreference(
            enabled = this[KEY_APP_UPDATE_MIRROR_ENABLED] ?: false,
            source = AppUpdateMirror.fromValue(this[KEY_APP_UPDATE_MIRROR]),
            customPrefix = this[KEY_APP_UPDATE_CUSTOM_MIRROR].orEmpty(),
        )

    internal fun getAppUpdateMirrorPreference(context: Context): Flow<AppUpdateMirrorPreference> =
        context.settingsDataStore.data
            .map { preferences -> preferences.toAppUpdateMirrorPreference() }
            .distinctUntilChanged()

    internal suspend fun setAppUpdateMirrorEnabled(context: Context, enabled: Boolean) {
        val updated = context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_UPDATE_MIRROR_ENABLED] = enabled
        }
        GithubMirrorStore.save(context, updated.toAppUpdateMirrorPreference())
    }

    internal suspend fun setAppUpdateMirror(context: Context, source: AppUpdateMirror) {
        val updated = context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_UPDATE_MIRROR] = source.name
        }
        GithubMirrorStore.save(context, updated.toAppUpdateMirrorPreference())
    }

    internal suspend fun setAppUpdateCustomMirror(context: Context, prefix: String, useAsDefault: Boolean) {
        val normalizedPrefix = requireNotNull(normalizeAppUpdateMirrorPrefix(prefix))
        val updated = context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_UPDATE_CUSTOM_MIRROR] = normalizedPrefix
            if (useAsDefault) preferences[KEY_APP_UPDATE_MIRROR] = AppUpdateMirror.CUSTOM.name
        }
        GithubMirrorStore.save(context, updated.toAppUpdateMirrorPreference())
    }
    
    // ==========  隐私无痕模式 ==========
    
    private val KEY_PRIVACY_MODE_ENABLED = booleanPreferencesKey("privacy_mode_enabled")
    private val KEY_PRIVACY_CONTENT_AUTHENTICATION_ENABLED =
        booleanPreferencesKey("privacy_content_authentication_enabled")
    
    private val KEY_LINK_PREVIEW_ENABLED = booleanPreferencesKey("link_preview_enabled")
    private val KEY_SEARCH_AUTOCOMPLETE_ENABLED = booleanPreferencesKey("search_autocomplete_enabled")

    fun getLinkPreviewEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { it[KEY_LINK_PREVIEW_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setLinkPreviewEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_LINK_PREVIEW_ENABLED] = enabled }
    }

    internal fun resolveSearchAutocompleteEnabled(preferences: Preferences): Boolean =
        preferences[KEY_SEARCH_AUTOCOMPLETE_ENABLED] ?: true

    fun getSearchAutocompleteEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map(::resolveSearchAutocompleteEnabled)
        .distinctUntilChanged()

    suspend fun setSearchAutocompleteEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_SEARCH_AUTOCOMPLETE_ENABLED] = enabled }
    }

    // --- 不记录播放历史和搜索历史 ---
    fun getPrivacyModeEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PRIVACY_MODE_ENABLED] ?: false }.distinctUntilChanged()  // 默认关闭

    suspend fun setPrivacyModeEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_PRIVACY_MODE_ENABLED] = value }
        //  同步到 SharedPreferences，供同步读取使用 (VideoRepository 等)
        context.getSharedPreferences("privacy_mode", Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", value).apply()
        com.android.purebilibili.feature.tile.IncognitoModeTileService.requestListeningState(context)
    }
    
    // Search-only recording preference. Global privacy still overrides this choice.
    private val KEY_SEARCH_HISTORY_RECORDING_ENABLED = booleanPreferencesKey("search_history_recording_enabled")

    fun getSearchHistoryRecordingEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { it[KEY_SEARCH_HISTORY_RECORDING_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setSearchHistoryRecordingEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_SEARCH_HISTORY_RECORDING_ENABLED] = enabled }
        context.getSharedPreferences("privacy_mode", Context.MODE_PRIVATE)
            .edit().putBoolean("search_history_recording_enabled", enabled).apply()
    }

    fun isSearchHistoryRecordingEnabledSync(context: Context): Boolean =
        context.getSharedPreferences("privacy_mode", Context.MODE_PRIVATE)
            .getBoolean("search_history_recording_enabled", true)

    //  同步读取隐私模式状态（用于非协程环境）
    fun isPrivacyModeEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences("privacy_mode", Context.MODE_PRIVATE)
            .getBoolean("enabled", false)
    }

    // --- 进入收藏、历史等隐私内容前使用系统认证 ---
    fun getPrivacyContentAuthenticationEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PRIVACY_CONTENT_AUTHENTICATION_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setPrivacyContentAuthenticationEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PRIVACY_CONTENT_AUTHENTICATION_ENABLED] = value
        }
    }
    
    // ==========  小窗播放模式 ==========
    
    private val KEY_MINI_PLAYER_MODE = intPreferencesKey("mini_player_mode")
    
    /**
     *  小窗播放模式
     * - OFF: 默认模式（官方B站行为：切到桌面后台播放，返回主页停止）
     * - IN_APP_ONLY: 应用内小窗（返回主页时显示悬浮小窗）
     * - SYSTEM_PIP: 系统画中画（切到桌面时自动进入画中画模式）
     * - IN_APP_AND_SYSTEM_PIP: 应用内小窗 + 系统画中画
     */
    enum class MiniPlayerMode(val value: Int, private val defaultLabel: String, private val defaultDescription: String) {
        OFF(0, "默认", "切到桌面后台播放，返回主页停止"),
        IN_APP_ONLY(1, "应用内小窗", "返回应用内其他页面时显示小窗"),
        SYSTEM_PIP(2, "桌面画中画", "播放时回到桌面会显示画中画"),
        IN_APP_AND_SYSTEM_PIP(3, "小窗和画中画", "返回应用内其他页面时显示小窗，回到桌面时显示画中画");
    val label: String
        get() = when (this) {
            OFF -> R.string.w12_default
            IN_APP_ONLY -> R.string.pb_enum_mini_in_app_label
            SYSTEM_PIP -> R.string.pb_enum_mini_pip_label
            IN_APP_AND_SYSTEM_PIP -> R.string.pb_enum_mini_both_label
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            OFF -> R.string.pb_enum_mini_off_desc
            IN_APP_ONLY -> R.string.pb_enum_mini_in_app_desc
            SYSTEM_PIP -> R.string.pb_enum_mini_pip_desc
            IN_APP_AND_SYSTEM_PIP -> R.string.pb_enum_mini_both_desc
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    val supportsInAppMiniPlayer: Boolean
            get() = this == IN_APP_ONLY || this == IN_APP_AND_SYSTEM_PIP

        val supportsSystemPip: Boolean
            get() = this == SYSTEM_PIP || this == IN_APP_AND_SYSTEM_PIP
        
        companion object {
            fun fromValue(value: Int): MiniPlayerMode = when(value) {
                1 -> IN_APP_ONLY
                2 -> SYSTEM_PIP
                3 -> IN_APP_AND_SYSTEM_PIP
                else -> OFF
            }
        }
    }
    
    // --- 小窗模式设置 ---
    internal fun mapPlaybackPreferencesSettings(preferences: Preferences): PlaybackPreferencesSettings =
        PlaybackPreferencesSettings(
            miniPlayerMode = MiniPlayerMode.fromValue(preferences[KEY_MINI_PLAYER_MODE] ?: MiniPlayerMode.OFF.value),
            stopPlaybackOnExit = preferences[KEY_STOP_PLAYBACK_ON_EXIT] ?: false,
            backgroundPlaybackEnabled = preferences[KEY_BACKGROUND_PLAYBACK_ENABLED] ?: true,
            audioFocusEnabled = preferences[KEY_AUDIO_FOCUS_ENABLED] ?: true,
            audioModeAutoPipEnabled = preferences[KEY_AUDIO_MODE_AUTO_PIP_ENABLED] ?: false,
            audioNowPlayingBarEnabled = preferences[KEY_AUDIO_NOW_PLAYING_BAR_ENABLED] ?: true,
            audioNowPlayingBarImmersiveEnabled = preferences[KEY_AUDIO_NOW_PLAYING_BAR_IMMERSIVE_ENABLED] ?: true,
            audioNowPlayingBarOpensAudioMode = preferences[KEY_AUDIO_NOW_PLAYING_BAR_OPENS_AUDIO_MODE] ?: false,
            musicPlayerUiStyle = MusicPlayerUiStyle.fromValue(preferences[KEY_MUSIC_PLAYER_UI_STYLE] ?: MusicPlayerUiStyle.ALBUM.value),
            musicLyricsUiStyle = MusicLyricsUiStyle.fromValue(preferences[KEY_MUSIC_LYRICS_UI_STYLE] ?: MusicLyricsUiStyle.ARC.value),
            loudnessNormalizationEnabled = preferences[KEY_LOUDNESS_NORMALIZATION_ENABLED] ?: false,
            audioSpectrumEnabled = preferences[KEY_AUDIO_SPECTRUM_ENABLED] ?: false,
            startupAutoPlayEnabled = preferences[KEY_STARTUP_AUTO_PLAY_ENABLED] ?: false,
            wifiQuality = preferences[KEY_WIFI_QUALITY] ?: 80,
            mobileQuality = preferences[KEY_MOBILE_QUALITY] ?: 64,
            autoHighestQualityEnabled = preferences[KEY_AUTO_HIGHEST_QUALITY] ?: false,
            videoCodecPreference = preferences[KEY_VIDEO_CODEC] ?: "hev1",
            videoSecondCodecPreference = preferences[KEY_VIDEO_SECOND_CODEC] ?: "avc1",
            dataSaverMode = DataSaverMode.fromValue(preferences[KEY_DATA_SAVER_MODE] ?: DataSaverMode.MOBILE_ONLY.value),
            defaultAudioQuality = preferences[com.android.purebilibili.core.store.player.defaultAudioQualityPreferenceKey] ?: com.android.purebilibili.core.store.player.DEFAULT_AUDIO_QUALITY_FOLLOW_LAST,
            superIslandMediaShareEnabled = preferences[KEY_SUPER_ISLAND_MEDIA_SHARE_ENABLED] ?: true,
        )

    internal fun getPlaybackPreferencesSettings(context: Context): Flow<PlaybackPreferencesSettings> =
        context.settingsDataStore.data
            .map(::mapPlaybackPreferencesSettings)
            .distinctUntilChanged()
            .onEach { settings ->
                // 保留独立开关读取路径的缓存同步行为，供播放服务同步查询；仅在值变化时落盘。
                val prefs = context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
                val enabled = settings.audioNowPlayingBarEnabled
                if (prefs.getBoolean("audio_now_playing_bar_enabled", !enabled) != enabled) {
                    prefs.edit()
                        .putBoolean("audio_now_playing_bar_enabled", enabled)
                        .apply()
                }
            }

    fun getMiniPlayerMode(context: Context): Flow<MiniPlayerMode> = context.settingsDataStore.data
        .map { preferences -> 
            MiniPlayerMode.fromValue(preferences[KEY_MINI_PLAYER_MODE] ?: MiniPlayerMode.OFF.value)
        }.distinctUntilChanged()

    suspend fun setMiniPlayerMode(context: Context, mode: MiniPlayerMode) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_MINI_PLAYER_MODE] = mode.value 
        }
        //  同步到 SharedPreferences，供 MiniPlayerManager 同步读取
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .edit().putInt("mode", mode.value).apply()
    }
    
    //  同步读取小窗模式（用于 MiniPlayerManager）
    fun getMiniPlayerModeSync(context: Context): MiniPlayerMode {
        val value = context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .getInt("mode", MiniPlayerMode.OFF.value)
        return MiniPlayerMode.fromValue(value)
    }

    /**
     * 离开播放页后停止播放（优先级高于后台播放模式）
     * - true: 离开播放页立即停止，不进入小窗/画中画/后台播放
     * - false: 按后台播放模式执行（默认）
     */
    fun getStopPlaybackOnExit(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_STOP_PLAYBACK_ON_EXIT] ?: false }.distinctUntilChanged()

    suspend fun setStopPlaybackOnExit(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_STOP_PLAYBACK_ON_EXIT] = value
        }
        // 同步到 SharedPreferences，供 MiniPlayerManager 同步读取
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .edit().putBoolean("stop_playback_on_exit", value).apply()
    }

    fun getStopPlaybackOnExitSync(context: Context): Boolean {
        return context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .getBoolean("stop_playback_on_exit", false)
    }

    fun getBackgroundPlaybackEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_BACKGROUND_PLAYBACK_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setBackgroundPlaybackEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_BACKGROUND_PLAYBACK_ENABLED] = value
        }
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .edit().putBoolean("background_playback_enabled", value).apply()
    }

    fun getBackgroundPlaybackEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .getBoolean("background_playback_enabled", true)
    }

    fun getSuperIslandMediaShareEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SUPER_ISLAND_MEDIA_SHARE_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setSuperIslandMediaShareEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUPER_ISLAND_MEDIA_SHARE_ENABLED] = value
        }
    }

    fun getAudioFocusEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_AUDIO_FOCUS_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setAudioFocusEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_AUDIO_FOCUS_ENABLED] = value
        }
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .edit().putBoolean("audio_focus_enabled", value).apply()
    }

    fun getAudioFocusEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .getBoolean("audio_focus_enabled", true)
    }

    /** 响度均衡（播放端 AGC 增益跟随），切换后需重建播放会话生效。 */
    fun getLoudnessNormalizationEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_LOUDNESS_NORMALIZATION_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setLoudnessNormalizationEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LOUDNESS_NORMALIZATION_ENABLED] = value
        }
        // 同步到 SharedPreferences，供 MiniPlayerManager 同步读取（此前缺少这一步，
        // 导致 Sync 读取恒为 false、响度均衡从未真正注入音频链路）
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .edit().putBoolean("loudness_normalization_enabled", value).apply()
    }

    fun getLoudnessNormalizationEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .getBoolean("loudness_normalization_enabled", false)
    }

    /** 定时关闭结束前平滑渐弱淡出音量（默认开启）。 */
    fun getSleepTimerFadeOutEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_SLEEP_TIMER_FADE_OUT_ENABLED] ?: true
        }.distinctUntilChanged()

    suspend fun setSleepTimerFadeOutEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SLEEP_TIMER_FADE_OUT_ENABLED] = value
        }
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .edit().putBoolean("sleep_timer_fade_out_enabled", value).apply()
    }

    fun getSleepTimerFadeOutEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .getBoolean("sleep_timer_fade_out_enabled", true)
    }

    /** 定时关闭渐弱淡出时长（秒），范围 3..120，默认 12 秒。 */
    fun getSleepTimerFadeDurationSec(context: Context): Flow<Int> =
        context.settingsDataStore.data.map { preferences ->
            val raw = preferences[KEY_SLEEP_TIMER_FADE_DURATION_SEC]
                ?: com.android.purebilibili.feature.audio.player.SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC
            com.android.purebilibili.feature.audio.player.normalizeSleepTimerFadeDurationSec(raw)
        }.distinctUntilChanged()

    suspend fun setSleepTimerFadeDurationSec(context: Context, seconds: Int) {
        val safe = com.android.purebilibili.feature.audio.player.normalizeSleepTimerFadeDurationSec(seconds)
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SLEEP_TIMER_FADE_DURATION_SEC] = safe
        }
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .edit().putInt("sleep_timer_fade_duration_sec", safe).apply()
    }

    fun getSleepTimerFadeDurationSecSync(context: Context): Int {
        val raw = context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .getInt(
                "sleep_timer_fade_duration_sec",
                com.android.purebilibili.feature.audio.player.SLEEP_TIMER_FADE_DURATION_DEFAULT_SEC,
            )
        return com.android.purebilibili.feature.audio.player.normalizeSleepTimerFadeDurationSec(raw)
    }

    /** 设置页场景配方与隐藏手感引导卡片总开关（默认开启）。 */
    fun getSettingsRecipeGuidesEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_SETTINGS_RECIPE_GUIDES_ENABLED] ?: true
        }.distinctUntilChanged()

    suspend fun setSettingsRecipeGuidesEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SETTINGS_RECIPE_GUIDES_ENABLED] = enabled
        }
    }

    /** 专注观赏模式：隐藏播放量、弹幕数与互动数字（默认关闭）。 */
    fun getFocusViewingHideStatsEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_FOCUS_VIEWING_HIDE_STATS_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setFocusViewingHideStatsEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FOCUS_VIEWING_HIDE_STATS_ENABLED] = enabled
        }
    }

    /**
     * 「听视频」封面律动。数据取自音频输出链路的 PCM（无录音权限），
     * 默认关闭；公共 AudioSink 按缓冲读取开关，已有 PCM 播放会话内即可生效。
     */
    fun getAudioSpectrumEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_AUDIO_SPECTRUM_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setAudioSpectrumEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_AUDIO_SPECTRUM_ENABLED] = value
        }
        // 同步到 SharedPreferences，供 MiniPlayerManager 同步读取
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .edit().putBoolean("audio_spectrum_enabled", value).apply()
    }

    fun getAudioSpectrumEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .getBoolean("audio_spectrum_enabled", false)
    }

    /** 冷启动后进入播放场景时自动续播上一次会话。 */
    fun getStartupAutoPlayEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_STARTUP_AUTO_PLAY_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setStartupAutoPlayEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_STARTUP_AUTO_PLAY_ENABLED] = value
        }
    }

    fun getAudioModeAutoPipEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_AUDIO_MODE_AUTO_PIP_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setAudioModeAutoPipEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_AUDIO_MODE_AUTO_PIP_ENABLED] = value
        }
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .edit().putBoolean("audio_mode_auto_pip_enabled", value).apply()
    }

    fun getAudioModeAutoPipEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .getBoolean("audio_mode_auto_pip_enabled", false)
    }

    fun getAudioNowPlayingBarEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_AUDIO_NOW_PLAYING_BAR_ENABLED] ?: true }
        .distinctUntilChanged()
        .onEach { value ->
            val prefs = context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            if (prefs.getBoolean("audio_now_playing_bar_enabled", !value) != value) {
                prefs.edit()
                    .putBoolean("audio_now_playing_bar_enabled", value)
                    .apply()
            }
        }

    suspend fun setAudioNowPlayingBarEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_AUDIO_NOW_PLAYING_BAR_ENABLED] = value
        }
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("audio_now_playing_bar_enabled", value)
            .apply()
    }

    fun getAudioNowPlayingBarEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .getBoolean("audio_now_playing_bar_enabled", true)
    }

    fun getAudioNowPlayingBarDeleteButton(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_AUDIO_NOW_PLAYING_BAR_DELETE_BUTTON] ?: true }.distinctUntilChanged()

    suspend fun setAudioNowPlayingBarDeleteButton(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_AUDIO_NOW_PLAYING_BAR_DELETE_BUTTON] = value }
    }

    fun getAudioNowPlayingBarOpensAudioMode(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_AUDIO_NOW_PLAYING_BAR_OPENS_AUDIO_MODE] ?: false
        }.distinctUntilChanged()

    suspend fun setAudioNowPlayingBarOpensAudioMode(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_AUDIO_NOW_PLAYING_BAR_OPENS_AUDIO_MODE] = value
        }
    }

    /**
     * 听视频标题横条自动沉浸：开启后进入听视频页且播放中静置 5 秒，
     * 底部标题横条自动隐藏，点按底部把柄恢复。默认开启。
     */
    fun getAudioNowPlayingBarImmersiveEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_AUDIO_NOW_PLAYING_BAR_IMMERSIVE_ENABLED] ?: true
        }.distinctUntilChanged()

    suspend fun setAudioNowPlayingBarImmersiveEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_AUDIO_NOW_PLAYING_BAR_IMMERSIVE_ENABLED] = value
        }
    }

    /**
     * 听视频界面风格。
     * - ALBUM: 专辑封面沉浸界面（封面/唱片 + 歌词双页）
     * - PODCAST: 播客随听界面（封面卡片 + 作者关注 + 互动统计 + 15秒快进退）
     */
    enum class MusicPlayerUiStyle(val value: Int, private val defaultLabel: String) {
        ALBUM(0, "专辑封面"),
        PODCAST(1, "播客随听");
    val label: String
        get() = when (this) {
            ALBUM -> R.string.pm_aud_album_art
            PODCAST -> R.string.pb_enum_music_ui_podcast
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    fun next(): MusicPlayerUiStyle = when (this) {
            ALBUM -> PODCAST
            PODCAST -> ALBUM
        }

        companion object {
            fun fromValue(value: Int): MusicPlayerUiStyle = when (value) {
                1 -> PODCAST
                else -> ALBUM
            }
        }
    }

    fun getMusicPlayerUiStyle(context: Context): Flow<MusicPlayerUiStyle> =
        context.settingsDataStore.data.map { preferences ->
            MusicPlayerUiStyle.fromValue(
                preferences[KEY_MUSIC_PLAYER_UI_STYLE] ?: MusicPlayerUiStyle.ALBUM.value
            )
        }.distinctUntilChanged()

    suspend fun setMusicPlayerUiStyle(context: Context, style: MusicPlayerUiStyle) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_MUSIC_PLAYER_UI_STYLE] = style.value
        }
    }

    /**
     * 听视频歌词界面风格。
     * - CLASSIC: 现有全屏歌词列
     * - IMMERSIVE: 沉浸式大字歌词
     * - ARC: 3D 弧面旋转歌词
     */
    enum class MusicLyricsUiStyle(val value: Int, private val defaultLabel: String) {
        CLASSIC(0, "经典"),
        IMMERSIVE(1, "沉浸"),
        ARC(2, "弧面");
    val label: String
        get() = when (this) {
            CLASSIC -> R.string.pb_enum_lyrics_classic
            IMMERSIVE -> R.string.pb_enum_lyrics_immersive
            ARC -> R.string.pb_enum_lyrics_arc
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    fun next(): MusicLyricsUiStyle = when (this) {
            CLASSIC -> IMMERSIVE
            IMMERSIVE -> ARC
            ARC -> CLASSIC
        }

        companion object {
            fun fromValue(value: Int): MusicLyricsUiStyle = when (value) {
                1 -> IMMERSIVE
                2 -> ARC
                else -> CLASSIC
            }
        }
    }

    fun getMusicLyricsUiStyle(context: Context): Flow<MusicLyricsUiStyle> =
        context.settingsDataStore.data.map { preferences ->
            MusicLyricsUiStyle.fromValue(
                preferences[KEY_MUSIC_LYRICS_UI_STYLE] ?: MusicLyricsUiStyle.ARC.value
            )
        }.distinctUntilChanged()

    suspend fun setMusicLyricsUiStyle(context: Context, style: MusicLyricsUiStyle) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_MUSIC_LYRICS_UI_STYLE] = style.value
        }
    }

    internal fun shouldEnableAudioModeAutoPipToggle(mode: MiniPlayerMode): Boolean {
        return mode.supportsSystemPip
    }

    fun getVideoAiSummaryEntryEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_VIDEO_AI_SUMMARY_ENTRY_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setVideoAiSummaryEntryEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_AI_SUMMARY_ENTRY_ENABLED] = enabled
        }
    }

    fun getVideoDetailBgmVisible(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_VIDEO_DETAIL_BGM_VISIBLE] ?: true }.distinctUntilChanged()

    suspend fun setVideoDetailBgmVisible(context: Context, visible: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_DETAIL_BGM_VISIBLE] = visible
        }
    }

    fun getVideoNoteEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_VIDEO_NOTE_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setVideoNoteEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_NOTE_ENABLED] = enabled
        }
        context.getSharedPreferences(VIDEO_NOTE_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_VIDEO_NOTE_ENABLED, enabled)
            .apply()
    }

    fun getVideoNoteEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences(VIDEO_NOTE_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_VIDEO_NOTE_ENABLED, true)
    }

    fun getVideoNoteDefaultCollapsed(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_VIDEO_NOTE_DEFAULT_COLLAPSED] ?: true }.distinctUntilChanged()

    suspend fun setVideoNoteDefaultCollapsed(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_NOTE_DEFAULT_COLLAPSED] = enabled
        }
        context.getSharedPreferences(VIDEO_NOTE_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_VIDEO_NOTE_DEFAULT_COLLAPSED, enabled)
            .apply()
    }

    fun getVideoNoteDefaultCollapsedSync(context: Context): Boolean {
        return context.getSharedPreferences(VIDEO_NOTE_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_VIDEO_NOTE_DEFAULT_COLLAPSED, true)
    }

    fun getVideoInfoDefaultExpanded(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_VIDEO_INFO_DEFAULT_EXPANDED] ?: false }.distinctUntilChanged()

    suspend fun setVideoInfoDefaultExpanded(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_INFO_DEFAULT_EXPANDED] = enabled
        }
    }

    /** UP 主视频声明(如"虚构演绎,请勿过度解读")在详情页是否显示,默认开。 */
    fun getVideoArgueMsgShown(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_VIDEO_ARGUE_MSG_SHOWN] ?: true }.distinctUntilChanged()

    suspend fun setVideoArgueMsgShown(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_ARGUE_MSG_SHOWN] = enabled
        }
    }

    fun getVideoTagSizePreset(context: Context): Flow<AppTagChipSize> = context.settingsDataStore.data
        .map { preferences ->
            AppTagChipSize.fromValue(preferences[KEY_VIDEO_TAG_SIZE_PRESET] ?: AppTagChipSize.STANDARD.value)
        }.distinctUntilChanged()

    suspend fun setVideoTagSizePreset(context: Context, size: AppTagChipSize) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_TAG_SIZE_PRESET] = size.value
        }
    }

    fun getVideoDetailChromeScrollHideEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_VIDEO_DETAIL_CHROME_SCROLL_HIDE_ENABLED] ?: false
        }.distinctUntilChanged()

    suspend fun setVideoDetailChromeScrollHideEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_DETAIL_CHROME_SCROLL_HIDE_ENABLED] = enabled
        }
    }

    // ==========  底栏显示模式 ==========
    
    private val KEY_BOTTOM_BAR_VISIBILITY_MODE = intPreferencesKey("bottom_bar_visibility_mode")
    
    /**
     *  底栏显示模式
     * - SCROLL_HIDE: 向下浏览时隐藏，向上返回时显示
     * - ALWAYS_VISIBLE: 始终显示（默认）
     * - ALWAYS_HIDDEN: 永久隐藏
     */
    enum class BottomBarVisibilityMode(val value: Int, private val defaultLabel: String, private val defaultDescription: String) {
        SCROLL_HIDE(0, "向下浏览时隐藏", "浏览更下方内容时隐藏，向上返回时显示"),
        ALWAYS_VISIBLE(1, "始终显示", "底栏始终可见"),
        ALWAYS_HIDDEN(2, "永久隐藏", "完全隐藏底栏");
    val label: String
        get() = when (this) {
            SCROLL_HIDE -> R.string.w17_bar_hide_scroll
            ALWAYS_VISIBLE -> R.string.pb_insight_always
            ALWAYS_HIDDEN -> R.string.w17_bar_always_hide
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            SCROLL_HIDE -> R.string.w17_bar_hide_scroll_d
            ALWAYS_VISIBLE -> R.string.w17_bar_always_show_d
            ALWAYS_HIDDEN -> R.string.w17_bar_always_hide_d
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
            fun fromValue(value: Int): BottomBarVisibilityMode = entries.find { it.value == value } ?: ALWAYS_VISIBLE
        }
    }
    
    // --- 底栏显示模式设置 ---
    fun getBottomBarVisibilityMode(context: Context): Flow<BottomBarVisibilityMode> = context.settingsDataStore.data
        .map { preferences -> 
            BottomBarVisibilityMode.fromValue(preferences[KEY_BOTTOM_BAR_VISIBILITY_MODE] ?: BottomBarVisibilityMode.ALWAYS_VISIBLE.value)
        }.distinctUntilChanged()

    suspend fun setBottomBarVisibilityMode(context: Context, mode: BottomBarVisibilityMode) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_BOTTOM_BAR_VISIBILITY_MODE] = mode.value 
        }
    }
    
    // ==========  下载路径设置 ==========
    
    private val KEY_DOWNLOAD_PATH = stringPreferencesKey("download_path")
    private val KEY_DOWNLOAD_EXPORT_TREE_URI = stringPreferencesKey("download_export_tree_uri")
    private val KEY_DOWNLOAD_LIST_SORT_ORDER = stringPreferencesKey("download_list_sort_order")
    private val KEY_FAVORITE_DETAIL_SORT_ORDER = stringPreferencesKey("favorite_detail_sort_order")
    private val KEY_DOWNLOAD_LIST_GROUP_MULTIPART = booleanPreferencesKey("download_list_group_multipart")
    private val KEY_DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
    private val KEY_DOWNLOAD_MAX_CONCURRENT = intPreferencesKey("download_max_concurrent")
    private val KEY_DOWNLOAD_SPEED_LIMIT_KBPS = intPreferencesKey("download_speed_limit_kbps")
    private val KEY_IMAGE_SAVE_TREE_URI = stringPreferencesKey("image_save_tree_uri")
    
    /**
     *  获取用户自定义下载路径
     * 返回 null 表示使用默认路径
     */
    fun getDownloadPath(context: Context): Flow<String?> = context.settingsDataStore.data
        .map { preferences -> 
            preferences[KEY_DOWNLOAD_PATH]
        }.distinctUntilChanged()
    
    /**
     *  设置自定义下载路径
     * 传入 null 重置为默认路径
     */
    suspend fun setDownloadPath(context: Context, path: String?) {
        editSettingsAndCommitPrefs(
            context, "download_prefs",
            editSettings = {
                if (path != null) this[KEY_DOWNLOAD_PATH] = path else remove(KEY_DOWNLOAD_PATH)
            },
            editPrefs = { putString("path", path) },
        )
    }

    fun getDownloadExportTreeUri(context: Context): Flow<String?> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_DOWNLOAD_EXPORT_TREE_URI]
        }.distinctUntilChanged()

    fun getDownloadListSortOrder(context: Context): Flow<String?> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_DOWNLOAD_LIST_SORT_ORDER]
        }.distinctUntilChanged()

    suspend fun setDownloadListSortOrder(context: Context, sortOrderKey: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DOWNLOAD_LIST_SORT_ORDER] = sortOrderKey
        }
    }

    fun getFavoriteDetailSortOrder(context: Context): Flow<String?> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_FAVORITE_DETAIL_SORT_ORDER]
        }.distinctUntilChanged()

    suspend fun setFavoriteDetailSortOrder(context: Context, sortOrderKey: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FAVORITE_DETAIL_SORT_ORDER] = sortOrderKey
        }
    }

    fun getDownloadListGroupMultiPart(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_DOWNLOAD_LIST_GROUP_MULTIPART] ?: true
        }.distinctUntilChanged()

    suspend fun setDownloadListGroupMultiPart(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DOWNLOAD_LIST_GROUP_MULTIPART] = enabled
        }
    }

    fun getDownloadWifiOnly(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_DOWNLOAD_WIFI_ONLY] ?: false
        }.distinctUntilChanged()

    suspend fun setDownloadWifiOnly(context: Context, enabled: Boolean) {
        editSettingsAndCommitPrefs(
            context, "download_prefs",
            editSettings = {
                this[KEY_DOWNLOAD_WIFI_ONLY] = enabled
            },
            editPrefs = { putBoolean("wifi_only", enabled) },
        )
    }

    fun getDownloadWifiOnlySync(context: Context): Boolean {
        return context.getSharedPreferences("download_prefs", Context.MODE_PRIVATE)
            .getBoolean("wifi_only", false)
    }

    fun getDownloadMaxConcurrent(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            (preferences[KEY_DOWNLOAD_MAX_CONCURRENT] ?: 2).coerceIn(1, 4)
        }.distinctUntilChanged()

    suspend fun setDownloadMaxConcurrent(context: Context, maxConcurrent: Int) {
        val clamped = maxConcurrent.coerceIn(1, 4)
        editSettingsAndCommitPrefs(
            context, "download_prefs",
            editSettings = {
                this[KEY_DOWNLOAD_MAX_CONCURRENT] = clamped
            },
            editPrefs = { putInt("max_concurrent", clamped) },
        )
    }

    fun getDownloadMaxConcurrentSync(context: Context): Int {
        return context.getSharedPreferences("download_prefs", Context.MODE_PRIVATE)
            .getInt("max_concurrent", 2)
            .coerceIn(1, 4)
    }

    fun getDownloadSpeedLimitKbps(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            (preferences[KEY_DOWNLOAD_SPEED_LIMIT_KBPS] ?: 0).coerceAtLeast(0)
        }.distinctUntilChanged()

    suspend fun setDownloadSpeedLimitKbps(context: Context, kbps: Int) {
        val clamped = kbps.coerceAtLeast(0)
        editSettingsAndCommitPrefs(
            context, "download_prefs",
            editSettings = {
                this[KEY_DOWNLOAD_SPEED_LIMIT_KBPS] = clamped
            },
            editPrefs = { putInt("speed_limit_kbps", clamped) },
        )
    }

    fun getDownloadSpeedLimitKbpsSync(context: Context): Int {
        return context.getSharedPreferences("download_prefs", Context.MODE_PRIVATE)
            .getInt("speed_limit_kbps", 0)
            .coerceAtLeast(0)
    }

    suspend fun setDownloadExportTreeUri(context: Context, uri: String?) {
        editSettingsAndCommitPrefs(
            context, "download_prefs",
            editSettings = {
                if (uri != null) this[KEY_DOWNLOAD_EXPORT_TREE_URI] = uri else remove(KEY_DOWNLOAD_EXPORT_TREE_URI)
            },
            editPrefs = { putString("tree_uri", uri) },
        )
    }
    
    /**
     * [修复] 同步获取自定义下载路径
     * 用于解决 DownloadManager 初始化竞态条件
     */
    fun getDownloadPathSync(context: Context): String? {
        return context.getSharedPreferences("download_prefs", Context.MODE_PRIVATE)
            .getString("path", null)
    }

    fun getDownloadExportTreeUriSync(context: Context): String? {
        return context.getSharedPreferences("download_prefs", Context.MODE_PRIVATE)
            .getString("tree_uri", null)
    }

    fun getImageSaveTreeUri(context: Context): Flow<String?> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_IMAGE_SAVE_TREE_URI]
        }.distinctUntilChanged()

    suspend fun setImageSaveTreeUri(context: Context, uri: String?) {
        editSettingsAndCommitPrefs(
            context, "image_save_prefs",
            editSettings = {
                if (uri != null) this[KEY_IMAGE_SAVE_TREE_URI] = uri else remove(KEY_IMAGE_SAVE_TREE_URI)
            },
            editPrefs = { putString("tree_uri", uri) },
        )
    }

    fun getImageSaveTreeUriSync(context: Context): String? {
        return context.getSharedPreferences("image_save_prefs", Context.MODE_PRIVATE)
            .getString("tree_uri", null)
    }
    
    /**
     *  获取默认下载路径描述
     */
    fun getDefaultDownloadPath(context: Context): String {
        val baseDir = runCatching { context.getExternalFilesDir(null) }
            .getOrNull()
            ?: context.filesDir
        return File(baseDir, "downloads").absolutePath
    }
    
    // ========== 📉 省流量模式 ==========
    
    private val KEY_DATA_SAVER_MODE = intPreferencesKey("data_saver_mode")
    
    /**
     *  省流量模式
     * - OFF: 关闭省流量
     * - MOBILE_ONLY: 仅移动数据时启用（默认）
     * - ALWAYS: 始终启用
     */
    enum class DataSaverMode(val value: Int, private val defaultLabel: String, private val defaultDescription: String) {
        OFF(0, "关闭", "不限制流量使用"),
        MOBILE_ONLY(1, "仅移动数据", "使用移动数据时自动省流量"),
        ALWAYS(2, "始终开启", "始终使用省流量模式");
    val label: String
        get() = when (this) {
            OFF -> R.string.w15_off
            MOBILE_ONLY -> R.string.pb_data_saver_mobile_only
            ALWAYS -> R.string.pb_data_saver_always
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel
    val description: String
        get() = when (this) {
            OFF -> R.string.pb_enum_data_saver_off_desc
            MOBILE_ONLY -> R.string.pb_enum_data_saver_mobile_desc
            ALWAYS -> R.string.pb_enum_data_saver_always_desc
            else -> null
        }?.let { localizedString(it, defaultDescription) } ?: defaultDescription

    companion object {
            fun fromValue(value: Int): DataSaverMode = entries.find { it.value == value } ?: MOBILE_ONLY
        }
    }
    
    // --- 省流量模式设置 ---
    fun getDataSaverMode(context: Context): Flow<DataSaverMode> = context.settingsDataStore.data
        .map { preferences -> 
            DataSaverMode.fromValue(preferences[KEY_DATA_SAVER_MODE] ?: DataSaverMode.MOBILE_ONLY.value)
        }.distinctUntilChanged()

    suspend fun setDataSaverMode(context: Context, mode: DataSaverMode) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_DATA_SAVER_MODE] = mode.value 
        }
        //  同步到 SharedPreferences，供同步读取使用
        context.getSharedPreferences("data_saver", Context.MODE_PRIVATE)
            .edit().putInt("mode", mode.value).apply()
    }
    
    //  同步读取省流量模式
    fun getDataSaverModeSync(context: Context): DataSaverMode {
        val value = context.getSharedPreferences("data_saver", Context.MODE_PRIVATE)
            .getInt("mode", DataSaverMode.MOBILE_ONLY.value)
        return DataSaverMode.fromValue(value)
    }
    
    /**
     *  判断当前是否应该启用省流量
     * 根据模式和当前网络状态判断
     */
    fun isDataSaverActive(context: Context): Boolean {
        return DataSaverState.get(context).active.value
    }
    
    //  [新增] --- 底栏顺序配置 ---
    // 默认顺序: HOME,DYNAMIC,HISTORY,PROFILE
    fun getBottomBarOrder(context: Context): Flow<List<String>> = context.settingsDataStore.data.map { prefs ->
        val orderString = prefs[KEY_BOTTOM_BAR_ORDER] ?: DEFAULT_BOTTOM_BAR_ORDER
        orderString.split(",").filter { it.isNotBlank() }
    }.distinctUntilChanged()
    
    suspend fun setBottomBarOrder(context: Context, order: List<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_BOTTOM_BAR_ORDER] = order.joinToString(",")
        }
    }

    suspend fun setBottomBarConfiguration(context: Context, order: List<String>, visible: Set<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_BOTTOM_BAR_ORDER] = order.joinToString(",")
            prefs[KEY_BOTTOM_BAR_VISIBLE_TABS] = visible.joinToString(",")
        }
    }
    
    //  [新增] --- 底栏可见项配置 ---
    // 默认可见: HOME,DYNAMIC,HISTORY,PROFILE
    // 可选项: HOME,DYNAMIC,HISTORY,PROFILE,FAVORITE,LIVE,WATCHLATER
    fun getBottomBarVisibleTabs(context: Context): Flow<Set<String>> = context.settingsDataStore.data.map { prefs ->
        val tabsString = prefs[KEY_BOTTOM_BAR_VISIBLE_TABS] ?: DEFAULT_BOTTOM_BAR_VISIBLE_TABS
        tabsString.split(",").filter { it.isNotBlank() }.toSet()
    }.distinctUntilChanged()
    
    suspend fun setBottomBarVisibleTabs(context: Context, tabs: Set<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_BOTTOM_BAR_VISIBLE_TABS] = tabs.joinToString(",")
        }
    }
    
    //  [新增] 获取有序的可见底栏项目列表
    fun getOrderedVisibleTabs(context: Context): Flow<List<String>> = context.settingsDataStore.data.map { prefs ->
        val orderString = prefs[KEY_BOTTOM_BAR_ORDER] ?: DEFAULT_BOTTOM_BAR_ORDER
        val tabsString = prefs[KEY_BOTTOM_BAR_VISIBLE_TABS] ?: DEFAULT_BOTTOM_BAR_VISIBLE_TABS
        val order = orderString.split(",").filter { it.isNotBlank() }
        val visible = tabsString.split(",").filter { it.isNotBlank() }
        resolveOrderedVisibleBottomTabs(order, visible)
    }.distinctUntilChanged()
    

    
    /**
     * 设置单个底栏项目的颜色索引
     */
    suspend fun setBottomBarItemColor(context: Context, itemId: String, colorIndex: Int) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[KEY_BOTTOM_BAR_ITEM_COLORS] ?: ""
            val colorMap = if (current.isBlank()) {
                mutableMapOf()
            } else {
                current.split(",")
                    .filter { it.contains(":") }
                    .associate { pair ->
                        val (id, index) = pair.split(":")
                        id to (index.toIntOrNull() ?: 0)
                    }.toMutableMap()
            }
            val normalizedItemId = normalizeBottomBarColorItemId(itemId)
            if (normalizedItemId.isBlank()) return@edit
            colorMap[normalizedItemId] = colorIndex
            prefs[KEY_BOTTOM_BAR_ITEM_COLORS] = colorMap.entries.joinToString(",") { "${it.key}:${it.value}" }
        }
    }

    suspend fun setBottomBarItemLabel(context: Context, itemId: String, label: String) =
        NavigationSettingsStore.setBottomBarItemLabel(context, itemId, label)

    suspend fun clearBottomBarItemLabels(context: Context) =
        NavigationSettingsStore.clearBottomBarItemLabels(context)
    
    // ==========  彩蛋设置 ==========
    
    private val KEY_EASTER_EGG_ENABLED = booleanPreferencesKey("easter_egg_enabled")
    
    // --- 彩蛋功能开关（控制下拉刷新趣味提示等）---
    fun getEasterEggEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_EASTER_EGG_ENABLED] ?: false }.distinctUntilChanged()  // 默认关闭

    suspend fun setEasterEggEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_EASTER_EGG_ENABLED] = value }
        //  同步到 SharedPreferences，供同步读取使用
        context.getSharedPreferences("easter_egg", Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", value).apply()
    }
    
    //  同步读取彩蛋开关（用于 ViewModel）
    fun isEasterEggEnabledSync(context: Context): Boolean {
        return context.getSharedPreferences("easter_egg", Context.MODE_PRIVATE)
            .getBoolean("enabled", false)  // 默认关闭
    }
    
    // ==========  播放器设置 ==========
    
    private val KEY_SWIPE_HIDE_PLAYER = booleanPreferencesKey("swipe_hide_player")
    private val KEY_PORTRAIT_PLAYER_COLLAPSE_MODE = intPreferencesKey("portrait_player_collapse_mode")
    /** Auto-pause when the detail player is swipe-collapsed; default on. */
    private val KEY_PAUSE_ON_PLAYER_COLLAPSE = booleanPreferencesKey("pause_on_player_collapse")
    private val KEY_PORTRAIT_SWIPE_TO_FULLSCREEN = booleanPreferencesKey("portrait_swipe_to_fullscreen")
    private val KEY_CENTER_SWIPE_TO_FULLSCREEN = booleanPreferencesKey("center_swipe_to_fullscreen")
    private val KEY_FULLSCREEN_SWIPE_SEEK_ENABLED = booleanPreferencesKey("fullscreen_swipe_seek_enabled")
    private val KEY_SWIPE_SEEK_SECONDS = intPreferencesKey("swipe_seek_seconds")
    private val KEY_FULLSCREEN_GESTURE_REVERSE = booleanPreferencesKey("fullscreen_gesture_reverse")
    private val KEY_HIDE_VIDEO_PAGE_STATUS_BAR = booleanPreferencesKey("hide_video_page_status_bar")
    private val KEY_PORTRAIT_LETTERBOX_AMBIENT_HAZE =
        booleanPreferencesKey("portrait_letterbox_ambient_haze")
    private val KEY_TABLET_COMMENT_PANEL_WIDTH_PRESET =
        intPreferencesKey("tablet_comment_panel_width_preset")
    private val KEY_TABLET_SECONDARY_DEFAULT_TAB = intPreferencesKey("tablet_secondary_default_tab")
    private val KEY_TABLET_SECONDARY_DANMAKU_ACTIONS_ENABLED =
        booleanPreferencesKey("tablet_secondary_danmaku_actions_enabled")
    private val KEY_AUTO_ENTER_FULLSCREEN = booleanPreferencesKey("auto_enter_fullscreen")
    private val KEY_AUTO_EXIT_FULLSCREEN = booleanPreferencesKey("auto_exit_fullscreen")
    private val KEY_AUTO_EXIT_FULLSCREEN_MODE = intPreferencesKey("auto_exit_fullscreen_mode")
    private val KEY_SHOW_FULLSCREEN_LOCK_BUTTON = booleanPreferencesKey("show_fullscreen_lock_button")
    private val KEY_SHOW_FULLSCREEN_SCREENSHOT_BUTTON = booleanPreferencesKey("show_fullscreen_screenshot_button")
    private val KEY_APP_GESTURE_SCREENSHOT_ENABLED =
        booleanPreferencesKey("app_gesture_screenshot_enabled")
    private val KEY_APP_SCREENSHOT_GESTURE_MODE =
        intPreferencesKey("app_screenshot_gesture_mode")
    private val KEY_APP_SCREENSHOT_CAPTURE_MODE =
        intPreferencesKey("app_screenshot_capture_mode")
    private val KEY_APP_SCREENSHOT_WATERMARK_ENABLED =
        booleanPreferencesKey("app_screenshot_watermark_enabled")
    private val KEY_GLOBAL_SCREENSHOT_SHARE_OVERLAY_ENABLED =
        booleanPreferencesKey("global_screenshot_share_overlay_enabled")
    private val KEY_SHOW_FULLSCREEN_BATTERY_LEVEL = booleanPreferencesKey("show_fullscreen_battery_level")
    private val KEY_SHOW_FULLSCREEN_TIME = booleanPreferencesKey("show_fullscreen_time")
    private val KEY_SHOW_FULLSCREEN_ACTION_ITEMS = booleanPreferencesKey("show_fullscreen_action_items")
    private val KEY_LONG_PRESS_SPEED_SLIDE_ADJUST_ENABLED =
        booleanPreferencesKey("long_press_speed_slide_adjust_enabled")
    private val KEY_LONG_PRESS_SPEED_SLIDE_MODE =
        stringPreferencesKey("long_press_speed_slide_mode")
    private val KEY_DOUBLE_TAP_JUMP_AHEAD_ENABLED =
        booleanPreferencesKey("double_tap_jump_ahead_enabled")
    private val KEY_PROGRESS_FINE_SCRUBBING_ENABLED =
        booleanPreferencesKey("progress_fine_scrubbing_enabled")
    private val KEY_PROGRESS_SNAP_AND_ORIGIN_CANCEL_ENABLED =
        booleanPreferencesKey("progress_snap_and_origin_cancel_enabled")
    private val KEY_PROGRESS_RELATIVE_DRAG_ENABLED =
        booleanPreferencesKey("progress_relative_drag_enabled")
    private val KEY_FULLSCREEN_SWIPE_UP_MORE_ENABLED =
        booleanPreferencesKey("fullscreen_swipe_up_more_enabled")
    private val KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED =
        booleanPreferencesKey("end_screen_next_countdown_enabled")
    private val KEY_PINCH_ZOOM_SNAP_AND_BADGE_ENABLED =
        booleanPreferencesKey("pinch_zoom_snap_and_badge_enabled")
    private val KEY_TWO_FINGER_CHAPTER_SKIP_ENABLED =
        booleanPreferencesKey("two_finger_chapter_skip_enabled")
    private val KEY_PORTRAIT_SWIPE_DOWN_MINIMIZE_ENABLED =
        booleanPreferencesKey("portrait_swipe_down_minimize_enabled")
    private val KEY_SHOW_CARD_ONLINE_COUNT = booleanPreferencesKey("show_card_online_count")
    private val KEY_SHOW_ONLINE_COUNT = booleanPreferencesKey("show_online_count")
    private val KEY_SHOW_VIDEO_DETAIL_COMMENT_COUNT =
        booleanPreferencesKey("show_video_detail_comment_count")
    private val KEY_SHOW_PROFILE_EDIT_BUTTON = booleanPreferencesKey("show_profile_edit_button")
    private val KEY_COMMENT_COLLAPSED_REPLY_PREVIEW_LIMIT =
        intPreferencesKey("comment_collapsed_reply_preview_limit")
    private val KEY_PLAYER_DIAGNOSTIC_LOGGING_ENABLED =
        booleanPreferencesKey("player_diagnostic_logging_enabled")
    private val KEY_DASH_SEGMENT_REQUESTS_ENABLED =
        booleanPreferencesKey("dash_segment_requests_enabled")
    private val KEY_PLAYBACK_CDN_PREFERENCE = stringPreferencesKey("playback_cdn_preference")
    private val KEY_QUALITY_SWITCH_FAILURE_DIALOG_ENABLED =
        booleanPreferencesKey("quality_switch_failure_dialog_enabled")
    private val KEY_QUALITY_SWITCH_FAILURE_DIALOG_ONCE_ENABLED =
        booleanPreferencesKey("quality_switch_failure_dialog_once_enabled")
    private val KEY_QUALITY_SWITCH_FAILURE_DIALOG_SHOWN =
        booleanPreferencesKey("quality_switch_failure_dialog_shown")
    private val KEY_SUBTITLE_AUTO_PREFERENCE = intPreferencesKey("subtitle_auto_preference")
    private val KEY_CHAPTER_DISPLAY_MODE = intPreferencesKey("chapter_display_mode")
    private val KEY_BOTTOM_PROGRESS_BEHAVIOR = intPreferencesKey("bottom_progress_behavior")
    private val KEY_PROGRESS_PEAK_DANMAKU_ENABLED =
        booleanPreferencesKey("progress_peak_danmaku_enabled")
    private val KEY_DANMAKU_HOT_BAR_ENABLED =
        booleanPreferencesKey("danmaku_hot_bar_enabled")
    private val KEY_HORIZONTAL_ADAPTATION = booleanPreferencesKey("horizontal_adaptation_enabled")
    private val KEY_LANDSCAPE_BACK_COMMENTS = booleanPreferencesKey("landscape_back_shows_comments")
    private val KEY_FULLSCREEN_MODE = intPreferencesKey("fullscreen_mode")
    private val KEY_FULLSCREEN_ASPECT_RATIO = intPreferencesKey("fullscreen_aspect_ratio")
    const val DEFAULT_COMMENT_COLLAPSED_REPLY_PREVIEW_LIMIT = 3

    fun normalizeCommentCollapsedReplyPreviewLimit(value: Int): Int = value.coerceIn(1, 10)

    internal fun resolvePortraitPlayerCollapseModePreference(
        rawMode: Int?,
        legacySwipeHide: Boolean?
    ): PortraitPlayerCollapseMode {
        return rawMode?.let(PortraitPlayerCollapseMode::fromValue)
            ?: legacySwipeHide?.let(PortraitPlayerCollapseMode::fromLegacySwipeHide)
            ?: PortraitPlayerCollapseMode.PAUSED_ONLY
    }

    internal fun resolveSwipeHidePlayerEnabledPreference(
        rawMode: Int?,
        legacySwipeHide: Boolean?
    ): Boolean {
        return resolvePortraitPlayerCollapseModePreference(rawMode, legacySwipeHide) != PortraitPlayerCollapseMode.OFF
    }
    
    // --- 播放器滚动缩小方向策略 ---
    fun getPortraitPlayerCollapseMode(context: Context): Flow<PortraitPlayerCollapseMode> =
        context.settingsDataStore.data.map { preferences ->
            resolvePortraitPlayerCollapseModePreference(
                rawMode = preferences[KEY_PORTRAIT_PLAYER_COLLAPSE_MODE],
                legacySwipeHide = preferences[KEY_SWIPE_HIDE_PLAYER]
            )
        }.distinctUntilChanged()

    suspend fun setPortraitPlayerCollapseMode(
        context: Context,
        mode: PortraitPlayerCollapseMode
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PORTRAIT_PLAYER_COLLAPSE_MODE] = mode.value
            preferences[KEY_SWIPE_HIDE_PLAYER] = mode != PortraitPlayerCollapseMode.OFF
        }
    }

    // --- 播放器缩小后自动暂停（默认开启） ---
    fun getPauseOnPlayerCollapseEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_PAUSE_ON_PLAYER_COLLAPSE] ?: true
        }.distinctUntilChanged()

    suspend fun setPauseOnPlayerCollapseEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PAUSE_ON_PLAYER_COLLAPSE] = value
        }
    }

    // --- 上滑隐藏播放器开关 ---
    fun getSwipeHidePlayerEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            resolveSwipeHidePlayerEnabledPreference(
                rawMode = preferences[KEY_PORTRAIT_PLAYER_COLLAPSE_MODE],
                legacySwipeHide = preferences[KEY_SWIPE_HIDE_PLAYER]
            )
        }.distinctUntilChanged()

    suspend fun setSwipeHidePlayerEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SWIPE_HIDE_PLAYER] = value
            preferences[KEY_PORTRAIT_PLAYER_COLLAPSE_MODE] =
                PortraitPlayerCollapseMode.fromLegacySwipeHide(value).value
        }
    }

    // --- 竖屏上滑进入全屏（默认开启） ---
    fun getPortraitSwipeToFullscreenEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PORTRAIT_SWIPE_TO_FULLSCREEN] ?: true }.distinctUntilChanged()

    suspend fun setPortraitSwipeToFullscreenEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_PORTRAIT_SWIPE_TO_FULLSCREEN] = value }
    }

    // --- 中部滑动切换全屏（默认开启） ---
    fun getCenterSwipeToFullscreenEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_CENTER_SWIPE_TO_FULLSCREEN] ?: true }.distinctUntilChanged()

    suspend fun setCenterSwipeToFullscreenEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_CENTER_SWIPE_TO_FULLSCREEN] = value }
    }

    // --- 固定秒数滑动调进度（默认开启） ---
    fun getFullscreenSwipeSeekEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_FULLSCREEN_SWIPE_SEEK_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setFullscreenSwipeSeekEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FULLSCREEN_SWIPE_SEEK_ENABLED] = enabled
        }
    }

    fun getSwipeSeekSeconds(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { (it[KEY_SWIPE_SEEK_SECONDS] ?: 30).coerceIn(1, 300) }.distinctUntilChanged()

    suspend fun setSwipeSeekSeconds(context: Context, seconds: Int) {
        context.settingsDataStore.edit { it[KEY_SWIPE_SEEK_SECONDS] = seconds.coerceIn(1, 300) }
    }

    private fun isLargeScreenOrFoldableConfiguration(context: Context): Boolean {
        return context.isLargeScreenOrFoldableConfiguration()
    }

    fun getFullscreenGestureReverse(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_FULLSCREEN_GESTURE_REVERSE] ?: false }.distinctUntilChanged()

    suspend fun setFullscreenGestureReverse(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FULLSCREEN_GESTURE_REVERSE] = enabled
        }
    }

    private val KEY_VIDEO_AMBIENT_ENABLED = booleanPreferencesKey("video_ambient_enabled")
    private val KEY_VIDEO_AMBIENT_STRENGTH = intPreferencesKey("video_ambient_strength")
    private val KEY_VIDEO_AMBIENT_SAVING = booleanPreferencesKey("video_ambient_saving")

    internal fun getVideoAmbientSettings(context: Context): Flow<com.android.purebilibili.feature.video.ambient.AmbientSettings> =
        context.settingsDataStore.data.map { preferences ->
            com.android.purebilibili.feature.video.ambient.AmbientSettings(
                enabled = preferences[KEY_VIDEO_AMBIENT_ENABLED] ?: false,
                strength = (preferences[KEY_VIDEO_AMBIENT_STRENGTH] ?: 1).coerceIn(0, 2),
                powerSaving = preferences[KEY_VIDEO_AMBIENT_SAVING] ?: false,
            )
        }.distinctUntilChanged()

    internal suspend fun setVideoAmbientEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_VIDEO_AMBIENT_ENABLED] = enabled }
    }

    internal suspend fun setVideoAmbientStrength(context: Context, strength: Int) {
        context.settingsDataStore.edit { it[KEY_VIDEO_AMBIENT_STRENGTH] = strength.coerceIn(0, 2) }
    }

    internal suspend fun setVideoAmbientPowerSaving(context: Context, saving: Boolean) {
        context.settingsDataStore.edit { it[KEY_VIDEO_AMBIENT_SAVING] = saving }
    }

    fun getHideVideoPageStatusBar(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HIDE_VIDEO_PAGE_STATUS_BAR] ?: false }
        .distinctUntilChanged()
        .onEach { enabledFromDataStore ->
            val prefs = context.getSharedPreferences(VIDEO_PAGE_STATUS_BAR_CACHE_PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean(CACHE_KEY_HIDE_VIDEO_PAGE_STATUS_BAR, !enabledFromDataStore) != enabledFromDataStore) {
                prefs.edit()
                    .putBoolean(CACHE_KEY_HIDE_VIDEO_PAGE_STATUS_BAR, enabledFromDataStore)
                    .apply()
            }
        }

    suspend fun setHideVideoPageStatusBar(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HIDE_VIDEO_PAGE_STATUS_BAR] = enabled
        }
        context.getSharedPreferences(VIDEO_PAGE_STATUS_BAR_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_HIDE_VIDEO_PAGE_STATUS_BAR, enabled)
            .apply()
    }

    fun getHideVideoPageStatusBarSync(context: Context): Boolean {
        return context.getSharedPreferences(VIDEO_PAGE_STATUS_BAR_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_HIDE_VIDEO_PAGE_STATUS_BAR, false)
    }

    fun getPortraitLetterboxAmbientHaze(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_PORTRAIT_LETTERBOX_AMBIENT_HAZE] ?: true }.distinctUntilChanged()

    suspend fun setPortraitLetterboxAmbientHaze(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PORTRAIT_LETTERBOX_AMBIENT_HAZE] = enabled
        }
    }

    fun getPortraitLetterboxAmbientHazeSync(context: Context): Boolean {
        // 无独立 cache；冷启动先用默认 true，DataStore 回填后以 Flow 为准。
        return true
    }

    fun getTabletCommentPanelWidthPreset(context: Context): Flow<TabletCommentPanelWidthPreset> =
        context.settingsDataStore.data
            .map { preferences ->
                TabletCommentPanelWidthPreset.fromValue(
                    preferences[KEY_TABLET_COMMENT_PANEL_WIDTH_PRESET]
                        ?: TabletCommentPanelWidthPreset.STANDARD.value
                )
            }.distinctUntilChanged()

    suspend fun setTabletCommentPanelWidthPreset(
        context: Context,
        preset: TabletCommentPanelWidthPreset
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_TABLET_COMMENT_PANEL_WIDTH_PRESET] = preset.value
        }
    }

    private val KEY_DANMAKU_DUPLICATE_SUPPRESS_THRESHOLD = intPreferencesKey("danmaku_duplicate_suppress_threshold")

    fun getDanmakuDuplicateSuppressThreshold(context: Context): Flow<Int> =
        context.settingsDataStore.data
            .map { preferences -> (preferences[KEY_DANMAKU_DUPLICATE_SUPPRESS_THRESHOLD] ?: 0).coerceIn(0, 20) }.distinctUntilChanged()

    suspend fun setDanmakuDuplicateSuppressThreshold(context: Context, threshold: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_DUPLICATE_SUPPRESS_THRESHOLD] = threshold.coerceIn(0, 20)
        }
    }

    private val KEY_TABLET_THEATER_MODE_ENABLED = booleanPreferencesKey("tablet_theater_mode_enabled")
    private val KEY_PHONE_THEATER_MODE_ENABLED = booleanPreferencesKey("phone_theater_mode_enabled")

    fun getTabletTheaterModeEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_TABLET_THEATER_MODE_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setTabletTheaterModeEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_TABLET_THEATER_MODE_ENABLED] = enabled
        }
    }

    fun getPhoneTheaterModeEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_PHONE_THEATER_MODE_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setPhoneTheaterModeEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PHONE_THEATER_MODE_ENABLED] = enabled
        }
    }

    fun getTabletSecondaryDefaultTab(context: Context): Flow<TabletSecondaryDefaultTab> =
        context.settingsDataStore.data
            .map { preferences ->
                TabletSecondaryDefaultTab.fromValue(
                    preferences[KEY_TABLET_SECONDARY_DEFAULT_TAB] ?: TabletSecondaryDefaultTab.RELATED.value
                )
            }.distinctUntilChanged()

    suspend fun setTabletSecondaryDefaultTab(
        context: Context,
        tab: TabletSecondaryDefaultTab,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_TABLET_SECONDARY_DEFAULT_TAB] = tab.value
        }
    }

    fun getTabletSecondaryDanmakuActionsEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences ->
                preferences[KEY_TABLET_SECONDARY_DANMAKU_ACTIONS_ENABLED] ?: true
            }.distinctUntilChanged()

    suspend fun setTabletSecondaryDanmakuActionsEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_TABLET_SECONDARY_DANMAKU_ACTIONS_ENABLED] = enabled
        }
    }

    fun getAutoEnterFullscreen(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_AUTO_ENTER_FULLSCREEN] ?: false }.distinctUntilChanged()

    suspend fun setAutoEnterFullscreen(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_AUTO_ENTER_FULLSCREEN] = enabled
        }
    }

    fun getAutoExitFullscreen(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            resolveAutoExitFullscreenMode(
                modeValue = preferences[KEY_AUTO_EXIT_FULLSCREEN_MODE],
                legacyEnabled = preferences[KEY_AUTO_EXIT_FULLSCREEN],
            ) != AutoExitFullscreenMode.OFF
        }.distinctUntilChanged()

    fun getAutoExitFullscreenMode(context: Context): Flow<AutoExitFullscreenMode> =
        context.settingsDataStore.data.map { preferences ->
            resolveAutoExitFullscreenMode(
                modeValue = preferences[KEY_AUTO_EXIT_FULLSCREEN_MODE],
                legacyEnabled = preferences[KEY_AUTO_EXIT_FULLSCREEN],
            )
        }.distinctUntilChanged()

    suspend fun setAutoExitFullscreen(context: Context, enabled: Boolean) {
        setAutoExitFullscreenMode(
            context,
            AutoExitFullscreenMode.fromLegacyEnabled(enabled),
        )
    }

    suspend fun setAutoExitFullscreenMode(context: Context, mode: AutoExitFullscreenMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_AUTO_EXIT_FULLSCREEN_MODE] = mode.value
            preferences[KEY_AUTO_EXIT_FULLSCREEN] = mode != AutoExitFullscreenMode.OFF
        }
    }

    fun getShowFullscreenLockButton(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SHOW_FULLSCREEN_LOCK_BUTTON] ?: true }.distinctUntilChanged()

    suspend fun setShowFullscreenLockButton(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SHOW_FULLSCREEN_LOCK_BUTTON] = enabled
        }
    }

    fun getShowFullscreenScreenshotButton(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SHOW_FULLSCREEN_SCREENSHOT_BUTTON] ?: true }.distinctUntilChanged()

    suspend fun setShowFullscreenScreenshotButton(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SHOW_FULLSCREEN_SCREENSHOT_BUTTON] = enabled
        }
    }

    fun getAppGestureScreenshotEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_APP_GESTURE_SCREENSHOT_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setAppGestureScreenshotEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_GESTURE_SCREENSHOT_ENABLED] = enabled
        }
    }

    fun getAppScreenshotGestureMode(context: Context): Flow<AppScreenshotGestureMode> =
        context.settingsDataStore.data.map { preferences ->
            AppScreenshotGestureMode.fromValue(
                preferences[KEY_APP_SCREENSHOT_GESTURE_MODE]
                    ?: AppScreenshotGestureMode.TOP_RIGHT_TWO_FINGER_LONG_PRESS.value
            )
        }.distinctUntilChanged()

    suspend fun setAppScreenshotGestureMode(context: Context, mode: AppScreenshotGestureMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_SCREENSHOT_GESTURE_MODE] = mode.value
        }
    }

    fun getAppScreenshotCaptureMode(context: Context): Flow<AppScreenshotCaptureMode> =
        context.settingsDataStore.data.map { preferences ->
            AppScreenshotCaptureMode.fromValue(
                preferences[KEY_APP_SCREENSHOT_CAPTURE_MODE]
                    ?: AppScreenshotCaptureMode.FULL_WINDOW.value
            )
        }.distinctUntilChanged()

    suspend fun setAppScreenshotCaptureMode(context: Context, mode: AppScreenshotCaptureMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_SCREENSHOT_CAPTURE_MODE] = mode.value
        }
    }

    fun getAppScreenshotWatermarkEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_APP_SCREENSHOT_WATERMARK_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setAppScreenshotWatermarkEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_SCREENSHOT_WATERMARK_ENABLED] = enabled
        }
    }

    fun getGlobalScreenshotShareOverlayEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_GLOBAL_SCREENSHOT_SHARE_OVERLAY_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setGlobalScreenshotShareOverlayEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_GLOBAL_SCREENSHOT_SHARE_OVERLAY_ENABLED] = enabled
        }
    }

    fun getShowFullscreenBatteryLevel(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SHOW_FULLSCREEN_BATTERY_LEVEL] ?: true }.distinctUntilChanged()

    suspend fun setShowFullscreenBatteryLevel(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SHOW_FULLSCREEN_BATTERY_LEVEL] = enabled
        }
    }

    fun getShowFullscreenTime(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SHOW_FULLSCREEN_TIME] ?: true }.distinctUntilChanged()

    suspend fun setShowFullscreenTime(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SHOW_FULLSCREEN_TIME] = enabled
        }
    }

    fun getShowFullscreenActionItems(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SHOW_FULLSCREEN_ACTION_ITEMS] ?: true }.distinctUntilChanged()

    suspend fun setShowFullscreenActionItems(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SHOW_FULLSCREEN_ACTION_ITEMS] = enabled
        }
    }

    fun getLongPressSpeedSlideMode(context: Context): Flow<LongPressSpeedSlideMode> = context.settingsDataStore.data
        .map { preferences ->
            LongPressSpeedSlideMode.fromStorageValue(
                raw = preferences[KEY_LONG_PRESS_SPEED_SLIDE_MODE],
                legacyEnabled = preferences[KEY_LONG_PRESS_SPEED_SLIDE_ADJUST_ENABLED] ?: true,
            )
        }
        .distinctUntilChanged()

    suspend fun setLongPressSpeedSlideMode(context: Context, mode: LongPressSpeedSlideMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LONG_PRESS_SPEED_SLIDE_MODE] = mode.storageValue
            preferences[KEY_LONG_PRESS_SPEED_SLIDE_ADJUST_ENABLED] = mode != LongPressSpeedSlideMode.OFF
        }
    }

    fun getLongPressSpeedSlideAdjustEnabled(context: Context): Flow<Boolean> =
        getLongPressSpeedSlideMode(context).map { it != LongPressSpeedSlideMode.OFF }.distinctUntilChanged()

    suspend fun setLongPressSpeedSlideAdjustEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LONG_PRESS_SPEED_SLIDE_ADJUST_ENABLED] = enabled
            if (!enabled) {
                preferences[KEY_LONG_PRESS_SPEED_SLIDE_MODE] = LongPressSpeedSlideMode.OFF.storageValue
            } else {
                val current = LongPressSpeedSlideMode.fromStorageValue(
                    raw = preferences[KEY_LONG_PRESS_SPEED_SLIDE_MODE],
                    legacyEnabled = false,
                )
                if (current == LongPressSpeedSlideMode.OFF) {
                    preferences[KEY_LONG_PRESS_SPEED_SLIDE_MODE] = LongPressSpeedSlideMode.PRESETS.storageValue
                }
            }
        }
    }

    fun getDoubleTapJumpAheadEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_DOUBLE_TAP_JUMP_AHEAD_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setDoubleTapJumpAheadEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DOUBLE_TAP_JUMP_AHEAD_ENABLED] = enabled
        }
    }

    fun getProgressFineScrubbingEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PROGRESS_FINE_SCRUBBING_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setProgressFineScrubbingEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PROGRESS_FINE_SCRUBBING_ENABLED] = enabled
        }
    }

    fun getProgressSnapAndOriginCancelEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PROGRESS_SNAP_AND_ORIGIN_CANCEL_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setProgressSnapAndOriginCancelEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PROGRESS_SNAP_AND_ORIGIN_CANCEL_ENABLED] = enabled
        }
    }

    fun getProgressRelativeDragEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PROGRESS_RELATIVE_DRAG_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setProgressRelativeDragEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PROGRESS_RELATIVE_DRAG_ENABLED] = enabled
        }
    }

    fun getFullscreenSwipeUpMoreEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_FULLSCREEN_SWIPE_UP_MORE_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setFullscreenSwipeUpMoreEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FULLSCREEN_SWIPE_UP_MORE_ENABLED] = enabled
        }
    }

    fun getEndScreenNextCountdownEnabled(context: Context): Flow<Boolean> =
        getEndScreenNextPromptMode(context)
            .map(::shouldShowBottomRightEndScreenCountdown)
            .distinctUntilChanged()

    suspend fun setEndScreenNextCountdownEnabled(context: Context, enabled: Boolean) {
        setEndScreenNextPromptMode(
            context = context,
            mode = if (enabled) EndScreenNextPromptMode.BOTTOM_RIGHT_COUNTDOWN else EndScreenNextPromptMode.OFF,
        )
    }

    fun getPinchZoomSnapAndBadgeEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PINCH_ZOOM_SNAP_AND_BADGE_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setPinchZoomSnapAndBadgeEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PINCH_ZOOM_SNAP_AND_BADGE_ENABLED] = enabled
        }
    }

    fun getTwoFingerChapterSkipEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_TWO_FINGER_CHAPTER_SKIP_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setTwoFingerChapterSkipEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_TWO_FINGER_CHAPTER_SKIP_ENABLED] = enabled
        }
    }

    fun getPortraitSwipeDownMinimizeEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PORTRAIT_SWIPE_DOWN_MINIMIZE_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setPortraitSwipeDownMinimizeEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PORTRAIT_SWIPE_DOWN_MINIMIZE_ENABLED] = enabled
        }
    }

    // Legacy value seeds card visibility until either independent switch is edited.
    fun getShowCardOnlineCount(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SHOW_CARD_ONLINE_COUNT] ?: preferences[KEY_SHOW_ONLINE_COUNT] ?: false }.distinctUntilChanged()

    suspend fun setShowCardOnlineCount(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SHOW_CARD_ONLINE_COUNT] = enabled
        }
    }

    fun getShowOnlineCount(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SHOW_ONLINE_COUNT] ?: false }.distinctUntilChanged()

    fun getShowVideoDetailCommentCount(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SHOW_VIDEO_DETAIL_COMMENT_COUNT] ?: true }.distinctUntilChanged()

    suspend fun setShowVideoDetailCommentCount(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SHOW_VIDEO_DETAIL_COMMENT_COUNT] = enabled
        }
    }

    suspend fun setShowOnlineCount(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            if (preferences[KEY_SHOW_CARD_ONLINE_COUNT] == null) {
                preferences[KEY_SHOW_CARD_ONLINE_COUNT] = preferences[KEY_SHOW_ONLINE_COUNT] ?: false
            }
            preferences[KEY_SHOW_ONLINE_COUNT] = enabled
        }
        context.getSharedPreferences("video_overlay_cache", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("show_online_count", enabled)
            .apply()
    }

    fun getShowOnlineCountSync(context: Context): Boolean {
        return context.getSharedPreferences("video_overlay_cache", Context.MODE_PRIVATE)
            .getBoolean("show_online_count", false)
    }

    fun getShowProfileEditButton(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SHOW_PROFILE_EDIT_BUTTON] ?: true }.distinctUntilChanged()

    suspend fun setShowProfileEditButton(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SHOW_PROFILE_EDIT_BUTTON] = enabled
        }
    }

    fun getCommentCollapsedReplyPreviewLimit(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            normalizeCommentCollapsedReplyPreviewLimit(
                preferences[KEY_COMMENT_COLLAPSED_REPLY_PREVIEW_LIMIT]
                    ?: DEFAULT_COMMENT_COLLAPSED_REPLY_PREVIEW_LIMIT
            )
        }
        .distinctUntilChanged()

    suspend fun setCommentCollapsedReplyPreviewLimit(context: Context, value: Int) {
        val normalized = normalizeCommentCollapsedReplyPreviewLimit(value)
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMMENT_COLLAPSED_REPLY_PREVIEW_LIMIT] = normalized
        }
    }

    fun getPlayerDiagnosticLoggingEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_PLAYER_DIAGNOSTIC_LOGGING_ENABLED]
                ?: DEFAULT_PLAYER_DIAGNOSTIC_LOGGING_ENABLED
        }.distinctUntilChanged()

    suspend fun setPlayerDiagnosticLoggingEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PLAYER_DIAGNOSTIC_LOGGING_ENABLED] = enabled
        }
        PlayerSettingsCache.setPlayerDiagnosticLoggingEnabled(context, enabled)
    }

    fun getDashSegmentRequestsEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_DASH_SEGMENT_REQUESTS_ENABLED]
                ?: DEFAULT_DASH_SEGMENT_REQUESTS_ENABLED
        }.distinctUntilChanged()

    suspend fun setDashSegmentRequestsEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DASH_SEGMENT_REQUESTS_ENABLED] = enabled
        }
        PlayerSettingsCache.setDashSegmentRequestsEnabled(context, enabled)
    }

    fun getPlaybackCdnPreference(context: Context): Flow<String> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_PLAYBACK_CDN_PREFERENCE]
                ?: com.android.purebilibili.feature.plugin.PlaybackCdnPreference.DEFAULT.storageValue
        }.distinctUntilChanged()

    suspend fun setPlaybackCdnPreference(context: Context, preference: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PLAYBACK_CDN_PREFERENCE] = preference
        }
    }

    fun getQualitySwitchFailureDialogEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_QUALITY_SWITCH_FAILURE_DIALOG_ENABLED]
                ?: DEFAULT_QUALITY_SWITCH_FAILURE_DIALOG_ENABLED
        }.distinctUntilChanged()

    suspend fun setQualitySwitchFailureDialogEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_QUALITY_SWITCH_FAILURE_DIALOG_ENABLED] = enabled
        }
    }

    fun getQualitySwitchFailureDialogOnceEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_QUALITY_SWITCH_FAILURE_DIALOG_ONCE_ENABLED]
                ?: DEFAULT_QUALITY_SWITCH_FAILURE_DIALOG_ONCE_ENABLED
        }.distinctUntilChanged()

    suspend fun setQualitySwitchFailureDialogOnceEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_QUALITY_SWITCH_FAILURE_DIALOG_ONCE_ENABLED] = enabled
            if (!enabled) {
                preferences.remove(KEY_QUALITY_SWITCH_FAILURE_DIALOG_SHOWN)
            }
        }
    }

    fun getQualitySwitchFailureDialogShown(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_QUALITY_SWITCH_FAILURE_DIALOG_SHOWN] ?: false
        }.distinctUntilChanged()

    suspend fun markQualitySwitchFailureDialogShown(context: Context) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_QUALITY_SWITCH_FAILURE_DIALOG_SHOWN] = true
        }
    }

    fun getSubtitleAutoPreference(context: Context): Flow<SubtitleAutoPreference> =
        context.settingsDataStore.data.map { preferences ->
            val raw = preferences[KEY_SUBTITLE_AUTO_PREFERENCE] ?: SubtitleAutoPreference.OFF.ordinal
            SubtitleAutoPreference.entries.getOrElse(raw) { SubtitleAutoPreference.OFF }
        }.distinctUntilChanged()

    suspend fun setSubtitleAutoPreference(context: Context, preference: SubtitleAutoPreference) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SUBTITLE_AUTO_PREFERENCE] = preference.ordinal
        }
    }

    fun getChapterDisplayMode(context: Context): Flow<ChapterDisplayMode> =
        context.settingsDataStore.data.map { preferences ->
            ChapterDisplayMode.fromValue(
                preferences[KEY_CHAPTER_DISPLAY_MODE] ?: ChapterDisplayMode.WITH_CONTROLS.value
            )
        }.distinctUntilChanged()

    suspend fun setChapterDisplayMode(context: Context, mode: ChapterDisplayMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_CHAPTER_DISPLAY_MODE] = mode.value
        }
    }

    fun getBottomProgressBehavior(context: Context): Flow<BottomProgressBehavior> =
        context.settingsDataStore.data.map { preferences ->
            BottomProgressBehavior.fromValue(
                preferences[KEY_BOTTOM_PROGRESS_BEHAVIOR]
                    ?: BottomProgressBehavior.ALWAYS_HIDE.value
            )
        }.distinctUntilChanged()

    suspend fun setBottomProgressBehavior(context: Context, behavior: BottomProgressBehavior) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_BOTTOM_PROGRESS_BEHAVIOR] = behavior.value
        }
    }

    /** 进度条上的 PBP 弹幕峰值曲线，默认关闭。 */
    fun getProgressPeakDanmakuEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_PROGRESS_PEAK_DANMAKU_ENABLED] ?: false
        }.distinctUntilChanged()

    fun getDanmakuHotBarEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_DANMAKU_HOT_BAR_ENABLED] ?: true
        }.distinctUntilChanged()

    suspend fun setDanmakuHotBarEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DANMAKU_HOT_BAR_ENABLED] = enabled
        }
    }

    suspend fun setProgressPeakDanmakuEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PROGRESS_PEAK_DANMAKU_ENABLED] = enabled
        }
    }

    fun getLandscapeBackShowsComments(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { it[KEY_LANDSCAPE_BACK_COMMENTS] ?: false }.distinctUntilChanged()

    suspend fun setLandscapeBackShowsComments(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_LANDSCAPE_BACK_COMMENTS] = enabled }
    }

    fun getHorizontalAdaptationEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_HORIZONTAL_ADAPTATION] ?: isLargeScreenOrFoldableConfiguration(context)
        }.distinctUntilChanged()

    suspend fun setHorizontalAdaptationEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HORIZONTAL_ADAPTATION] = enabled
        }
    }

    fun getFullscreenMode(context: Context): Flow<FullscreenMode> = context.settingsDataStore.data
        .map { preferences ->
            FullscreenMode.fromValue(preferences[KEY_FULLSCREEN_MODE] ?: FullscreenMode.AUTO.value)
        }.distinctUntilChanged()

    suspend fun setFullscreenMode(context: Context, mode: FullscreenMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FULLSCREEN_MODE] = mode.value
        }
    }

    fun getFullscreenAspectRatio(context: Context): Flow<FullscreenAspectRatio> =
        context.settingsDataStore.data.map { preferences ->
            FullscreenAspectRatio.fromValue(
                preferences[KEY_FULLSCREEN_ASPECT_RATIO] ?: FullscreenAspectRatio.FIT.value
            )
        }.distinctUntilChanged()

    suspend fun savePlayerFullscreenAspectRatio(context: Context, ratio: FullscreenAspectRatio): Boolean {
        if (!ContentDisplayPreferences.rememberPlayerAdjustments(context).first()) return false
        setFullscreenAspectRatio(context, ratio)
        return true
    }

    suspend fun setFullscreenAspectRatio(context: Context, ratio: FullscreenAspectRatio) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FULLSCREEN_ASPECT_RATIO] = ratio.value
        }
    }
    

    
    /**
     *  圆角大小比例 (0.5 ~ 1.5, 默认 1.0)
     * 控制全局 UI 圆角大小
     */

    
    // ========== 📱 平板导航模式 ==========
    
    private val KEY_TABLET_NAVIGATION_MODE = booleanPreferencesKey("tablet_use_sidebar")
    private val KEY_VIDEO_COMPANION_ENABLED = booleanPreferencesKey("video_companion_enabled")

    fun getVideoCompanionEnabled(context: Context): Flow<Boolean> =
        NavigationSettingsStore.getVideoCompanionEnabled(context)

    suspend fun setVideoCompanionEnabled(context: Context, enabled: Boolean) =
        NavigationSettingsStore.setVideoCompanionEnabled(context, enabled)

    fun getVideoCompanionSplitFraction(context: Context): Flow<Float?> =
        NavigationSettingsStore.getVideoCompanionSplitFraction(context)

    suspend fun setVideoCompanionSplitFraction(context: Context, fraction: Float) =
        NavigationSettingsStore.setVideoCompanionSplitFraction(context, fraction)
    private val KEY_SIDEBAR_EXPANDED = booleanPreferencesKey("sidebar_expanded")
    private val KEY_SIDEBAR_ACCOUNT_SWITCHER_ENABLED =
        booleanPreferencesKey("sidebar_account_switcher_enabled")
    private val KEY_PREDICTIVE_BACK_ENABLED = booleanPreferencesKey("predictive_back_enabled")
    private val KEY_PREDICTIVE_BACK_ANIMATION_STYLE = stringPreferencesKey("predictive_back_animation_style")
    private val KEY_PREDICTIVE_BACK_EXIT_DIRECTION = stringPreferencesKey("predictive_back_exit_direction")
    private val KEY_MIUIX_TRANSITION_BLUR_ENABLED =
        booleanPreferencesKey("miuix_transition_blur_enabled")
    
    /**
     *  平板导航模式
     * - false: 使用底栏
     * - true: 使用侧边栏
     *
     * 未写入偏好时：平板/大屏设备默认开启侧边栏（与横屏适配的设备预设一致）；
     * 手机仍默认底栏。手机上即使为 true 也不会生效，因侧栏仍受 WindowSizeClass 门禁约束。
     */
    fun getTabletUseSidebar(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            preferences[KEY_TABLET_NAVIGATION_MODE]
                ?: defaultTabletUseSidebar(isLargeScreenOrFoldableConfiguration(context))
        }.distinctUntilChanged()

    fun getSidebarAccountSwitcherEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_SIDEBAR_ACCOUNT_SWITCHER_ENABLED] ?: true }.distinctUntilChanged()

    internal fun mapAppNavigationSettingsFromPreferences(
        preferences: Preferences,
        defaultTabletUseSidebar: Boolean = false
    ): AppNavigationSettings {
        val orderString = preferences[KEY_BOTTOM_BAR_ORDER] ?: DEFAULT_BOTTOM_BAR_ORDER
        val tabsString = preferences[KEY_BOTTOM_BAR_VISIBLE_TABS] ?: DEFAULT_BOTTOM_BAR_VISIBLE_TABS
        val order = orderString.split(",").filter { it.isNotBlank() }
        val visible = tabsString.split(",").filter { it.isNotBlank() }
        val savedVisibility = BottomBarVisibilityMode.fromValue(
            preferences[KEY_BOTTOM_BAR_VISIBILITY_MODE] ?: BottomBarVisibilityMode.ALWAYS_VISIBLE.value
        )
        // 用户选择的整栏显隐策略优先；Dock 收缩不能将下滑隐藏改成始终显示。
        return AppNavigationSettings(
            liquidIndicatorDynamicLengthEnabled =
                preferences[com.android.purebilibili.core.store.navigation.liquidIndicatorDynamicLengthPreferencesKey] ?: true,
            liquidIndicatorWobbleEnabled =
                preferences[com.android.purebilibili.core.store.navigation.liquidIndicatorWobblePreferencesKey] ?: true,
            bottomBarVisibilityMode = savedVisibility,
            savedBottomBarVisibilityMode = savedVisibility,
            phoneDockPlacement = com.android.purebilibili.core.store.navigation.PhoneDockPlacement.fromValue(
                preferences[com.android.purebilibili.core.store.navigation.phoneDockPlacementPreferencesKey]
            ),
            sidebarPlacement = com.android.purebilibili.core.store.navigation.SidebarPlacement.fromValue(
                preferences[com.android.purebilibili.core.store.navigation.sidebarPlacementPreferencesKey]
            ),
            bottomBarOrder = order,
            bottomBarVisibleTabs = visible.toSet(),
            orderedVisibleTabIds = resolveOrderedVisibleBottomTabs(order, visible),
            bottomBarItemColors = parseBottomBarItemColors(preferences[KEY_BOTTOM_BAR_ITEM_COLORS] ?: ""),
            bottomBarItemLabels = parseBottomBarItemLabels(
                preferences[bottomBarItemLabelsPreferencesKey].orEmpty()
            ),
            tabletUseSidebar = preferences[KEY_TABLET_NAVIGATION_MODE] ?: defaultTabletUseSidebar,
            sidebarExpanded = preferences[KEY_SIDEBAR_EXPANDED] ?: true,
            sidebarAccountSwitcherEnabled =
                preferences[KEY_SIDEBAR_ACCOUNT_SWITCHER_ENABLED] ?: true,
            predictiveBackEnabled = preferences[KEY_PREDICTIVE_BACK_ENABLED] ?: true,
            predictiveBackAnimationStyle = preferences[KEY_PREDICTIVE_BACK_ANIMATION_STYLE] ?: "miuix",
            predictiveBackExitDirection =
                preferences[KEY_PREDICTIVE_BACK_EXIT_DIRECTION] ?: "always_right",
            miuixTransitionBlurEnabled = preferences[KEY_MIUIX_TRANSITION_BLUR_ENABLED] ?: true,
            miuixPredictiveBackMaxProgressPercent =
                (preferences[miuixPredictiveBackMaxProgressPercentPreferencesKey] ?: 100)
                    .coerceIn(0, 100),
            settingsContainerMorphEnabled =
                preferences[booleanPreferencesKey("settings_container_morph_enabled")] ?: true,
            startupBottomTabId =
                preferences[com.android.purebilibili.core.store.navigation.startupBottomTabIdPreferencesKey].orEmpty(),
        )
    }

    private fun resolveOrderedVisibleBottomTabs(
        order: List<String>,
        visible: List<String>
    ): List<String> {
        val visibleSet = visible.toSet()
        val orderedVisible = order.filter { it in visibleSet }
        val missingVisible = visible.filterNot { it in orderedVisible }
        return orderedVisible + missingVisible
    }

    @Volatile
    private var lastAppNavigationSettings: AppNavigationSettings? = null

    fun getInitialAppNavigationSettings(): AppNavigationSettings =
        lastAppNavigationSettings ?: AppNavigationSettings()

    fun getAppNavigationSettings(context: Context): Flow<AppNavigationSettings> {
        return NavigationSettingsStore.observe(context).onEach { lastAppNavigationSettings = it }
    }

    suspend fun setTabletUseSidebar(context: Context, useSidebar: Boolean) {
        NavigationSettingsStore.setTabletUseSidebar(context, useSidebar)
    }

    suspend fun setSidebarExpanded(context: Context, expanded: Boolean) {
        NavigationSettingsStore.setSidebarExpanded(context, expanded)
    }

    suspend fun setSidebarAccountSwitcherEnabled(context: Context, enabled: Boolean) {
        NavigationSettingsStore.setSidebarAccountSwitcherEnabled(context, enabled)
    }

    suspend fun setPredictiveBackEnabled(context: Context, enabled: Boolean) {
        NavigationSettingsStore.setPredictiveBackEnabled(context, enabled)
    }

    suspend fun setLiquidIndicatorDynamicLengthEnabled(context: Context, enabled: Boolean) {
        NavigationSettingsStore.setLiquidIndicatorDynamicLengthEnabled(context, enabled)
    }

    suspend fun setLiquidIndicatorWobbleEnabled(context: Context, enabled: Boolean) {
        NavigationSettingsStore.setLiquidIndicatorWobbleEnabled(context, enabled)
    }

    suspend fun setPredictiveBackAnimationStyle(context: Context, style: String) {
        NavigationSettingsStore.setPredictiveBackAnimationStyle(context, style)
    }

    suspend fun setPredictiveBackExitDirection(context: Context, direction: String) {
        NavigationSettingsStore.setPredictiveBackExitDirection(context, direction)
    }

    suspend fun setMiuixTransitionBlurEnabled(context: Context, enabled: Boolean) {
        NavigationSettingsStore.setMiuixTransitionBlurEnabled(context, enabled)
    }

    suspend fun setMiuixPredictiveBackMaxProgressPercent(context: Context, percent: Int) {
        NavigationSettingsStore.setMiuixPredictiveBackMaxProgressPercent(context, percent)
    }

    fun getSettingsContainerMorphEnabled(context: Context): Flow<Boolean> =
        NavigationSettingsStore.getSettingsContainerMorphEnabled(context)

    suspend fun setSettingsContainerMorphEnabled(context: Context, enabled: Boolean) {
        NavigationSettingsStore.setSettingsContainerMorphEnabled(context, enabled)
    }

    fun getFullScreenSwipeBackEnabled(context: Context): Flow<Boolean> =
        NavigationSettingsStore.getFullScreenSwipeBackEnabled(context)

    suspend fun setFullScreenSwipeBackEnabled(context: Context, enabled: Boolean) {
        NavigationSettingsStore.setFullScreenSwipeBackEnabled(context, enabled)
    }
    
    // ========== [问题12] 视频操作按钮可见性 ==========
    
    private val KEY_HIDE_TRIPLE_BUTTON = booleanPreferencesKey("hide_triple_button")
    private val KEY_HIDE_CACHE_BUTTON = booleanPreferencesKey("hide_cache_button")
    
    /**
     *  隐藏三连按钮开关
     * - false: 显示（默认）
     * - true: 隐藏
     */
    fun getHideTripleButton(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HIDE_TRIPLE_BUTTON] ?: false }.distinctUntilChanged()

    suspend fun setHideTripleButton(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_HIDE_TRIPLE_BUTTON] = value 
        }
    }
    
    /**
     *  隐藏缓存按钮开关
     * - false: 显示（默认）
     * - true: 隐藏
     */
    fun getHideCacheButton(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HIDE_CACHE_BUTTON] ?: false }.distinctUntilChanged()

    suspend fun setHideCacheButton(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_HIDE_CACHE_BUTTON] = value 
        }
    }
    
    // ========== [问题3] 动态页布局方向 ==========
    
    private val KEY_DYNAMIC_PAGE_LAYOUT_DIRECTION = intPreferencesKey("dynamic_page_layout_direction")
    
    /**
     *  动态页布局方向
     * - 0: 左侧（默认，适合左撇子）
     * - 1: 右侧（适合右撇子）
     */
    enum class DynamicLayoutDirection(val value: Int, private val defaultLabel: String) {
        LEFT(0, "左侧"),
        RIGHT(1, "右侧");
    val label: String
        get() = when (this) {
            LEFT -> R.string.common_left
            RIGHT -> R.string.common_right
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
            fun fromValue(value: Int): DynamicLayoutDirection = entries.find { it.value == value } ?: LEFT
        }
    }
    
    fun getDynamicLayoutDirection(context: Context): Flow<DynamicLayoutDirection> = context.settingsDataStore.data
        .map { preferences -> 
            DynamicLayoutDirection.fromValue(preferences[KEY_DYNAMIC_PAGE_LAYOUT_DIRECTION] ?: 0)
        }.distinctUntilChanged()

    suspend fun setDynamicLayoutDirection(context: Context, direction: DynamicLayoutDirection) {
        context.settingsDataStore.edit { preferences -> 
            preferences[KEY_DYNAMIC_PAGE_LAYOUT_DIRECTION] = direction.value 
        }
    }

    // ========== [新增] 动态 Feed 布局模式（对齐 BiliPai dynamicsWaterfallFlow） ==========

    private val KEY_DYNAMIC_FEED_LAYOUT_MODE = intPreferencesKey("dynamic_feed_layout_mode")

    /**
     *  动态 Feed 布局模式
     * - 0: 瀑布流（默认，多列自适应）
     * - 1: 列表（单列居中）
     */
    enum class DynamicFeedLayoutMode(val value: Int, private val defaultLabel: String) {
        WATERFALL(0, "瀑布流"),
        LIST(1, "列表");
    val label: String
        get() = when (this) {
            WATERFALL -> R.string.w17_sm_waterfall
            LIST -> R.string.pm_aud_list_label
            else -> null
        }?.let { localizedString(it, defaultLabel) } ?: defaultLabel

    companion object {
            fun fromValue(value: Int): DynamicFeedLayoutMode = entries.find { it.value == value } ?: WATERFALL
        }
    }

    fun getDynamicFeedLayoutMode(context: Context): Flow<DynamicFeedLayoutMode> = context.settingsDataStore.data
        .map { preferences ->
            DynamicFeedLayoutMode.fromValue(preferences[KEY_DYNAMIC_FEED_LAYOUT_MODE] ?: 0)
        }.distinctUntilChanged()

    suspend fun setDynamicFeedLayoutMode(context: Context, mode: DynamicFeedLayoutMode) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_DYNAMIC_FEED_LAYOUT_MODE] = mode.value
        }
    }

    // ========== [New] 个人中心自定义背景 ==========

    private val KEY_PROFILE_BG_URI = stringPreferencesKey("profile_bg_uri")
    private val KEY_PROFILE_BG_USE_SKIN = booleanPreferencesKey("profile_bg_use_skin")
    private val KEY_PROFILE_BG_SCALE_MOBILE = floatPreferencesKey("profile_bg_scale_mobile")
    private val KEY_PROFILE_BG_SCALE_TABLET = floatPreferencesKey("profile_bg_scale_tablet")
    private val KEY_PROFILE_BG_OFFSET_X_MOBILE = floatPreferencesKey("profile_bg_offset_x_mobile")
    private val KEY_PROFILE_BG_OFFSET_X_TABLET = floatPreferencesKey("profile_bg_offset_x_tablet")

    /**
     * 获取自定义个人中心背景图 URI
     */
    fun getProfileBgUri(context: Context): Flow<String?> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PROFILE_BG_URI] }.distinctUntilChanged()

    fun getProfileBgUseSkin(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_PROFILE_BG_USE_SKIN] ?: false }
        .distinctUntilChanged()

    suspend fun setProfileBgUseSkin(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            if (enabled) {
                preferences[KEY_PROFILE_BG_USE_SKIN] = true
            } else {
                preferences.remove(KEY_PROFILE_BG_USE_SKIN)
            }
        }
    }

    /**
     * 选择自定义背景或恢复默认时，同时退出皮肤背景模式。
     */
    suspend fun setProfileBgUri(context: Context, uri: String?) {
        context.settingsDataStore.edit { preferences ->
            preferences.remove(KEY_PROFILE_BG_USE_SKIN)
            if (uri != null) {
                preferences[KEY_PROFILE_BG_URI] = uri
            } else {
                preferences.remove(KEY_PROFILE_BG_URI)
            }
        }
    }
    private val KEY_PROFILE_BG_ALIGNMENT_MOBILE = floatPreferencesKey("profile_bg_alignment_mobile")
    private val KEY_PROFILE_BG_ALIGNMENT_TABLET = floatPreferencesKey("profile_bg_alignment_tablet")

    fun getProfileBgTransform(
        context: Context,
        isTablet: Boolean
    ): Flow<com.android.purebilibili.core.ui.wallpaper.ProfileWallpaperTransform> = context.settingsDataStore.data
        .map { preferences ->
            com.android.purebilibili.core.ui.wallpaper.sanitizeProfileWallpaperTransform(
                com.android.purebilibili.core.ui.wallpaper.ProfileWallpaperTransform(
                    scale = if (isTablet) {
                        preferences[KEY_PROFILE_BG_SCALE_TABLET] ?: 1f
                    } else {
                        preferences[KEY_PROFILE_BG_SCALE_MOBILE] ?: 1f
                    },
                    offsetX = if (isTablet) {
                        preferences[KEY_PROFILE_BG_OFFSET_X_TABLET] ?: 0f
                    } else {
                        preferences[KEY_PROFILE_BG_OFFSET_X_MOBILE] ?: 0f
                    },
                    offsetY = if (isTablet) {
                        preferences[KEY_PROFILE_BG_ALIGNMENT_TABLET] ?: 0f
                    } else {
                        preferences[KEY_PROFILE_BG_ALIGNMENT_MOBILE] ?: 0f
                    }
                )
            )
        }.distinctUntilChanged()

    suspend fun setProfileBgTransform(
        context: Context,
        isTablet: Boolean,
        transform: com.android.purebilibili.core.ui.wallpaper.ProfileWallpaperTransform
    ) {
        val safeTransform =
            com.android.purebilibili.core.ui.wallpaper.sanitizeProfileWallpaperTransform(transform)
        context.settingsDataStore.edit { preferences ->
            val scaleKey = if (isTablet) KEY_PROFILE_BG_SCALE_TABLET else KEY_PROFILE_BG_SCALE_MOBILE
            val offsetXKey = if (isTablet) KEY_PROFILE_BG_OFFSET_X_TABLET else KEY_PROFILE_BG_OFFSET_X_MOBILE
            val offsetYKey = if (isTablet) KEY_PROFILE_BG_ALIGNMENT_TABLET else KEY_PROFILE_BG_ALIGNMENT_MOBILE
            preferences[scaleKey] = safeTransform.scale
            preferences[offsetXKey] = safeTransform.offsetX
            preferences[offsetYKey] = safeTransform.offsetY
        }
    }

    suspend fun resetProfileBgTransform(context: Context) {
        context.settingsDataStore.edit { preferences ->
            preferences.remove(KEY_PROFILE_BG_SCALE_MOBILE)
            preferences.remove(KEY_PROFILE_BG_SCALE_TABLET)
            preferences.remove(KEY_PROFILE_BG_OFFSET_X_MOBILE)
            preferences.remove(KEY_PROFILE_BG_OFFSET_X_TABLET)
            preferences.remove(KEY_PROFILE_BG_ALIGNMENT_MOBILE)
            preferences.remove(KEY_PROFILE_BG_ALIGNMENT_TABLET)
        }
    }

    /**
     * 获取个人中心背景图对齐方式 (竖向Bias: -1.0 Top ~ 1.0 Bottom, Default 0.0 Center)
     * 分为移动端和平板端独立存储
     */
    fun getProfileBgAlignment(context: Context, isTablet: Boolean): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            if (isTablet) {
                preferences[KEY_PROFILE_BG_ALIGNMENT_TABLET] ?: 0f
            } else {
                preferences[KEY_PROFILE_BG_ALIGNMENT_MOBILE] ?: 0f
            }
        }.distinctUntilChanged()

    suspend fun setProfileBgAlignment(context: Context, isTablet: Boolean, bias: Float) {
        val currentTransform = getProfileBgTransform(context, isTablet).first()
        setProfileBgTransform(
            context = context,
            isTablet = isTablet,
            transform = currentTransform.copy(offsetY = bias)
        )
    }

    private val shareableSettingDefinitions: List<ShareablePreferenceDefinition> by lazy {
        listOf(
            StringShareablePreferenceDefinition(KEY_THEME_SELECTION, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(AboutAppearanceStore.modeKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(AboutAppearanceStore.topColorKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(AboutAppearanceStore.bottomColorKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(AboutAppearanceStore.glowColorKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_THEME_MODE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_DARK_SCHEDULE_ENABLED, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_DARK_SCHEDULE_START, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_DARK_SCHEDULE_END, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_DARK_THEME_STYLE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_APP_LANGUAGE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_DYNAMIC_COLOR, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_MD3_COLOR_SOURCE, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_MD3_CUSTOM_COLOR_HEX, SettingsShareSection.APPEARANCE),
            *wallpaperPalettePreferenceKeys.values.map {
                StringShareablePreferenceDefinition(it, SettingsShareSection.APPEARANCE)
            }.toTypedArray(),
            BooleanShareablePreferenceDefinition(KEY_THEME_ROLE_OVERRIDES_ENABLED, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_LIGHT_BACKGROUND, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_LIGHT_PRIMARY_TEXT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_LIGHT_SECONDARY_TEXT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_LIGHT_CONTROL_ACCENT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_DARK_BACKGROUND, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_DARK_PRIMARY_TEXT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_DARK_SECONDARY_TEXT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_DARK_CONTROL_ACCENT, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_SEED_PALETTE_STYLE, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_COLOR_STYLE, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_COLOR_SPEC, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_THEME_COLOR_CONTRAST, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(
                KEY_SINGLE_CHOICE_PRESENTATION,
                SettingsShareSection.APPEARANCE,
            ),
            StringShareablePreferenceDefinition(
                KEY_THEME_SWITCH_TRANSITION_STYLE,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(KEY_THEME_COLOR_INDEX, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_APP_ICON, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_APP_ICON_DARK_OVERRIDE_ENABLED, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_APP_ICON_DARK, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_APP_ICON_APPEARANCE, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_APP_ICON_STYLE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_APP_LINE_ICON_COLOR, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_APP_LIST_ITEM_STYLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_BOTTOM_BAR_FLOATING, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(
                com.android.purebilibili.core.store.navigation.phoneDockPlacementPreferencesKey,
                SettingsShareSection.APPEARANCE,
            ),
            BooleanShareablePreferenceDefinition(
                KEY_NAVIGATION_ICON_CROSS_SCALE_ENABLED,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(KEY_BOTTOM_BAR_LABEL_MODE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_TOP_TAB_LABEL_MODE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_PARTITION_SIDE_RAIL_ON_RIGHT, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HIDE_TOP_TABS, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_HOME_TOP_RIGHT_ACTION, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_AVATAR_DRAWER_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_TOP_TAB_SWIPE_DRAWER_ENABLED, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_TOP_TAB_ORDER, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_TOP_TAB_VISIBLE_TABS, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_DYNAMIC_TAB_VISIBLE_TABS, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HEADER_BLUR_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_BOTTOM_BAR_BLUR_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(
                KEY_TOP_BAR_LIQUID_GLASS_ENABLED,
                SettingsShareSection.APPEARANCE,
            ),
            BooleanShareablePreferenceDefinition(
                KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED,
                SettingsShareSection.APPEARANCE,
            ),
            BooleanShareablePreferenceDefinition(KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_LIQUID_CONTROLS_USE_THEME_COLOR, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_BOTTOM_BAR_SEARCH_LAYOUT_MODE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(
                KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED,
                SettingsShareSection.APPEARANCE
            ),
            IntShareablePreferenceDefinition(KEY_LIQUID_GLASS_SCENES_DISABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_LIQUID_GLASS_ENABLED, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_LIQUID_GLASS_STYLE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_LIQUID_GLASS_MODE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_STRENGTH,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_PROGRESS,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_ADVANCED_PRESET,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(
                liquidGlassReadabilityModePreferencesKey,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(glassPopupPalettePreferencesKey, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_CONTENT_READABILITY,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_CHROMATIC_ABERRATION,
                SettingsShareSection.APPEARANCE,
            ),
            FloatShareablePreferenceDefinition(
                KEY_LIQUID_GLASS_CONTENT_DISTORTION,
                SettingsShareSection.APPEARANCE,
            ),
            StringShareablePreferenceDefinition(KEY_BLUR_INTENSITY, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_DISPLAY_MODE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_GRID_COLUMN_COUNT, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_GRID_COLUMN_COUNT_COMPACT, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_GRID_COLUMN_COUNT_WIDE_PORTRAIT, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_GRID_COLUMN_CUSTOMIZATION_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_GRID_COLUMNS_SHARED_ACROSS_PAGES, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(
                KEY_PINCH_TO_CHANGE_GRID_COLUMNS_ENABLED,
                SettingsShareSection.APPEARANCE
            ),
            IntShareablePreferenceDefinition(
                KEY_HOME_FEED_CARD_WIDTH_PRESET,
                SettingsShareSection.APPEARANCE
            ),
            IntShareablePreferenceDefinition(KEY_HOME_FEED_CARD_STYLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_HERO_CAROUSEL_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_HERO_CAROUSEL_AUTOPLAY_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_CARD_ANIMATION_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(SkeletonSettingsStore.breathingKey, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_UI_ENTRANCE_ANIMATION_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_FOLDABLE_UNFOLD_EFFECT_ENABLED, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_FOLDABLE_UNFOLD_EFFECT_INTENSITY, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_FOLDABLE_UNFOLD_EFFECT_MODE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_GLOBAL_DRAG_FEEDBACK_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_EXTERNAL_DRAG_SHARE_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_STATUS_PILL_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_MODAL_SHEET_DEPTH_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_INTERACTIVE_IME_SCROLL_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_SEEK_PREVIEW_PENDULUM_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(
                com.android.purebilibili.core.store.navigation.liquidIndicatorDynamicLengthPreferencesKey,
                SettingsShareSection.APPEARANCE,
            ),
            BooleanShareablePreferenceDefinition(
                com.android.purebilibili.core.store.navigation.liquidIndicatorWobblePreferencesKey,
                SettingsShareSection.APPEARANCE,
            ),
            BooleanShareablePreferenceDefinition(KEY_CARD_TRANSITION_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_CARD_REMOVAL_DISSOLVE_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_CARD_REMOVAL_DISSOLVE_QUICK, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_LIVE_SURFACE_CARD_TRANSITION_ENABLED, SettingsShareSection.APPEARANCE),

            BooleanShareablePreferenceDefinition(
                KEY_VIDEO_TRANSITION_REALTIME_BLUR_ENABLED,
                SettingsShareSection.APPEARANCE
            ),
            BooleanShareablePreferenceDefinition(
                KEY_MIUIX_TRANSITION_BLUR_ENABLED,
                SettingsShareSection.APPEARANCE,
            ),
            IntShareablePreferenceDefinition(
                miuixPredictiveBackMaxProgressPercentPreferencesKey,
                SettingsShareSection.APPEARANCE,
            ),


            BooleanShareablePreferenceDefinition(KEY_COMPACT_VIDEO_STATS_ON_COVER, SettingsShareSection.APPEARANCE),
            StringShareablePreferenceDefinition(KEY_HOME_WALLPAPER_URI, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_SCALE_MOBILE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_OFFSET_X_MOBILE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_OFFSET_Y_MOBILE, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_SCALE_TABLET, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_OFFSET_X_TABLET, SettingsShareSection.APPEARANCE),
            FloatShareablePreferenceDefinition(KEY_HOME_WALLPAPER_OFFSET_Y_TABLET, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_HOME_WALLPAPER_EFFECT_MODE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_HOME_WALLPAPER_EFFECT_SCOPE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_UP_BADGES_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(ContentDisplayPreferences.rememberPlayerAdjustmentsKey, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.rotationSensitivityKey, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.playerControlsTimeoutKey, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(ContentDisplayPreferences.dynamicVisibilityCheckKey, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.listQualityKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.previewQualityKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.darkDimKey, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.springKey, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(ContentDisplayPreferences.keepRecommendKey, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(ContentDisplayPreferences.homeBackgroundAutoRefreshMinutesKey, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_HOME_REFRESH_TIP_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_REFRESH_LOCATOR_BUTTON_VISIBLE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_REFRESH_LOCATOR_DURATION, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_REFRESH_UNDO_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_UP_AVATARS_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_PUBLISH_TIME_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_FULL_VIDEO_CARD_CONTENT_VISIBLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_CARD_LONG_PRESS_ACTION_ENABLED, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_CARD_OPEN_UP_SPACE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_HOME_VIDEO_DURATION_BADGES_VISIBLE, SettingsShareSection.APPEARANCE),
            IntShareablePreferenceDefinition(KEY_HOME_DURATION_STYLE, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_PROFILE_EDIT_BUTTON, SettingsShareSection.APPEARANCE),

            IntShareablePreferenceDefinition(KEY_LIVE_WIFI_QUALITY, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_LIVE_MOBILE_QUALITY, SettingsShareSection.PLAYBACK),
            StringShareablePreferenceDefinition(KEY_LIVE_CDN_HOST, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_LIVE_SUPER_CHAT_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_LIVE_AUTO_MINI_PLAYER_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_SHOW_DETAIL_RELATED_VIDEOS, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_NEXT_WATCH_HINT_ENABLED, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_END_SCREEN_NEXT_PROMPT_MODE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_COMPLETION_KEEPSAKE_PROMPT_ENABLED,
                SettingsShareSection.PLAYBACK,
            ),
            BooleanShareablePreferenceDefinition(KEY_AUTO_PLAY, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_RESILIENT_VIDEO_BUFFER, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_WEAK_NETWORK_DEGRADE_PROMPT_ENABLED, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_PLAYBACK_COMPLETION_BEHAVIOR, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_HW_DECODE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_BG_PLAY, SettingsShareSection.PLAYBACK),
            FloatShareablePreferenceDefinition(KEY_DEFAULT_PLAYBACK_SPEED, SettingsShareSection.PLAYBACK),
            StringShareablePreferenceDefinition(playbackSpeedOptionsPreferenceKey, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_REMEMBER_LAST_PLAYBACK_SPEED, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_COMMENT_DEFAULT_SORT_MODE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_FRAUD_DETECTION_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_AVATAR_PUSH_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_MEMBER_DECORATIONS_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_IP_LOCATION_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_COMMENT_SEX_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_DETAILED_COMMENT_TIME_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_IMAGE_PREVIEW_LONG_PRESS_SAVE_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_IMAGE_PREVIEW_3D_PAGE_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_STOP_PLAYBACK_ON_EXIT, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_BACKGROUND_PLAYBACK_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_SUPER_ISLAND_MEDIA_SHARE_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_AUDIO_FOCUS_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_AUDIO_NOW_PLAYING_BAR_DELETE_BUTTON, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_AUDIO_NOW_PLAYING_BAR_OPENS_AUDIO_MODE,
                SettingsShareSection.PLAYBACK,
            ),
            IntShareablePreferenceDefinition(KEY_MUSIC_PLAYER_UI_STYLE, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_MUSIC_LYRICS_UI_STYLE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_AI_SUMMARY_ENTRY_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_NOTE_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_NOTE_DEFAULT_COLLAPSED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_INFO_DEFAULT_EXPANDED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_ARGUE_MSG_SHOWN, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_VIDEO_TAG_SIZE_PRESET, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_VIDEO_DETAIL_CHROME_SCROLL_HIDE_ENABLED,
                SettingsShareSection.PLAYBACK,
            ),
            BooleanShareablePreferenceDefinition(KEY_CLICK_TO_PLAY, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_RESUME_PLAYBACK_PROMPT_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_SPACE_PLAYED_VIDEO_LOCATE_PROMPT_ENABLED,
                SettingsShareSection.PLAYBACK
            ),
            BooleanShareablePreferenceDefinition(KEY_AUTO_ROTATE_ENABLED, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_WIFI_QUALITY, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_MOBILE_QUALITY, SettingsShareSection.PLAYBACK),
            StringShareablePreferenceDefinition(KEY_VIDEO_CODEC, SettingsShareSection.PLAYBACK),
            StringShareablePreferenceDefinition(KEY_VIDEO_SECOND_CODEC, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_AUDIO_QUALITY, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(defaultAudioQualityPreferenceKey, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_AUTO_HIGHEST_QUALITY, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_SPONSOR_BLOCK_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_SPONSOR_BLOCK_AUTO_SKIP, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_DATA_SAVER_MODE, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_PORTRAIT_FULLSCREEN_ENABLED, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_AUTO_PORTRAIT_FULLSCREEN, SettingsShareSection.PLAYBACK),
            FloatShareablePreferenceDefinition(KEY_VERTICAL_VIDEO_RATIO, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_FULLSCREEN_MODE, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_FULLSCREEN_ASPECT_RATIO, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_SUBTITLE_AUTO_PREFERENCE, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_CHAPTER_DISPLAY_MODE, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_BOTTOM_PROGRESS_BEHAVIOR, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_PROGRESS_PEAK_DANMAKU_ENABLED,
                SettingsShareSection.PLAYBACK,
            ),
            BooleanShareablePreferenceDefinition(KEY_HORIZONTAL_ADAPTATION, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_LANDSCAPE_BACK_COMMENTS, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(KEY_HIDE_VIDEO_PAGE_STATUS_BAR, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_TABLET_COMMENT_PANEL_WIDTH_PRESET, SettingsShareSection.PLAYBACK),
            IntShareablePreferenceDefinition(KEY_TABLET_SECONDARY_DEFAULT_TAB, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_TABLET_SECONDARY_DANMAKU_ACTIONS_ENABLED,
                SettingsShareSection.PLAYBACK,
            ),
            BooleanShareablePreferenceDefinition(KEY_SHOW_CARD_ONLINE_COUNT, SettingsShareSection.APPEARANCE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_ONLINE_COUNT, SettingsShareSection.PLAYBACK),
            BooleanShareablePreferenceDefinition(
                KEY_SHOW_VIDEO_DETAIL_COMMENT_COUNT,
                SettingsShareSection.PLAYBACK,
            ),
            IntShareablePreferenceDefinition(KEY_COMMENT_COLLAPSED_REPLY_PREVIEW_LIMIT, SettingsShareSection.PLAYBACK),

            BooleanShareablePreferenceDefinition(KEY_HAPTIC_FEEDBACK_ENABLED, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_HAPTIC_SCENES_DISABLED, SettingsShareSection.GESTURE),
            StringShareablePreferenceDefinition(KEY_HAPTIC_TEXTURE, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(
                KEY_GLOBAL_TEXT_TAP_COPY_ENABLED,
                SettingsShareSection.GESTURE,
            ),
            FloatShareablePreferenceDefinition(KEY_GESTURE_SENSITIVITY, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SLIDE_VOLUME_BRIGHTNESS_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SET_SYSTEM_BRIGHTNESS, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_DOUBLE_TAP_SEEK_ENABLED, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_SEEK_FORWARD_SECONDS, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_SEEK_BACKWARD_SECONDS, SettingsShareSection.GESTURE),
            FloatShareablePreferenceDefinition(longPressSpeedPreferenceKey, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_LONG_PRESS_SPEED_LOCK_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(
                KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED,
                SettingsShareSection.GESTURE,
            ),
            BooleanShareablePreferenceDefinition(KEY_LONG_PRESS_SPEED_HINT_HIDDEN, SettingsShareSection.GESTURE),
            FloatShareablePreferenceDefinition(
                KEY_SUBTITLE_VERTICAL_OFFSET_FRACTION,
                SettingsShareSection.GESTURE
            ),
            FloatShareablePreferenceDefinition(
                KEY_SUBTITLE_PORTRAIT_VERTICAL_OFFSET_FRACTION,
                SettingsShareSection.GESTURE
            ),
            BooleanShareablePreferenceDefinition(
                KEY_SUBTITLE_POSITION_LOCKED,
                SettingsShareSection.GESTURE
            ),
            BooleanShareablePreferenceDefinition(KEY_PIP_NO_DANMAKU, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_DOUBLE_TAP_LIKE, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SWIPE_HIDE_PLAYER, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_PORTRAIT_PLAYER_COLLAPSE_MODE, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PAUSE_ON_PLAYER_COLLAPSE, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PORTRAIT_SWIPE_TO_FULLSCREEN, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_CENTER_SWIPE_TO_FULLSCREEN, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_FULLSCREEN_SWIPE_SEEK_ENABLED, SettingsShareSection.GESTURE),
            IntShareablePreferenceDefinition(KEY_SWIPE_SEEK_SECONDS, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_FULLSCREEN_GESTURE_REVERSE, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_AUTO_ENTER_FULLSCREEN, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_AUTO_EXIT_FULLSCREEN, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_FULLSCREEN_LOCK_BUTTON, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_FULLSCREEN_SCREENSHOT_BUTTON, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_FULLSCREEN_BATTERY_LEVEL, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_FULLSCREEN_TIME, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_SHOW_FULLSCREEN_ACTION_ITEMS, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_LONG_PRESS_SPEED_SLIDE_ADJUST_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_DOUBLE_TAP_JUMP_AHEAD_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PROGRESS_FINE_SCRUBBING_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PROGRESS_SNAP_AND_ORIGIN_CANCEL_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PROGRESS_RELATIVE_DRAG_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_FULLSCREEN_SWIPE_UP_MORE_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PINCH_ZOOM_SNAP_AND_BADGE_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_TWO_FINGER_CHAPTER_SKIP_ENABLED, SettingsShareSection.GESTURE),
            BooleanShareablePreferenceDefinition(KEY_PORTRAIT_SWIPE_DOWN_MINIMIZE_ENABLED, SettingsShareSection.GESTURE),

            BooleanShareablePreferenceDefinition(KEY_DANMAKU_ENABLED, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(KEY_DANMAKU_OPACITY, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(KEY_DANMAKU_FONT_SCALE, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(KEY_DANMAKU_SPEED, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(KEY_DANMAKU_AREA, SettingsShareSection.DANMAKU),
            IntShareablePreferenceDefinition(KEY_DANMAKU_FONT_WEIGHT, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(KEY_DANMAKU_STROKE_WIDTH, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(KEY_DANMAKU_LINE_HEIGHT, SettingsShareSection.DANMAKU),
            FloatShareablePreferenceDefinition(
                KEY_DANMAKU_SCROLL_DURATION_SECONDS,
                SettingsShareSection.DANMAKU
            ),
            FloatShareablePreferenceDefinition(
                KEY_DANMAKU_STATIC_DURATION_SECONDS,
                SettingsShareSection.DANMAKU
            ),
            BooleanShareablePreferenceDefinition(
                KEY_DANMAKU_SCROLL_FIXED_VELOCITY,
                SettingsShareSection.DANMAKU
            ),
            BooleanShareablePreferenceDefinition(
                KEY_DANMAKU_STATIC_TO_SCROLL,
                SettingsShareSection.DANMAKU
            ),
            BooleanShareablePreferenceDefinition(KEY_DANMAKU_MASSIVE_MODE, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(KEY_DANMAKU_ALLOW_SCROLL, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(KEY_DANMAKU_ALLOW_TOP, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(KEY_DANMAKU_ALLOW_BOTTOM, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(KEY_DANMAKU_ALLOW_COLORFUL, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(KEY_DANMAKU_ALLOW_SPECIAL, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(KEY_DANMAKU_TAP_INTERACTION_ENABLED, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(KEY_DANMAKU_BLOCK_ATTENTION_COMMANDS, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(KEY_DANMAKU_SMART_OCCLUSION, SettingsShareSection.DANMAKU),
            StringShareablePreferenceDefinition(KEY_DANMAKU_BLOCK_RULES, SettingsShareSection.DANMAKU),
            BooleanShareablePreferenceDefinition(KEY_DANMAKU_MERGE_DUPLICATES, SettingsShareSection.DANMAKU),
            IntShareablePreferenceDefinition(KEY_DANMAKU_DUPLICATE_MERGE_WINDOW_MS, SettingsShareSection.DANMAKU),
            IntShareablePreferenceDefinition(
                KEY_DANMAKU_DUPLICATE_MERGE_COUNT_THRESHOLD,
                SettingsShareSection.DANMAKU
            ),

            StringShareablePreferenceDefinition(KEY_BOTTOM_BAR_ORDER, SettingsShareSection.NAVIGATION),
            StringShareablePreferenceDefinition(KEY_BOTTOM_BAR_VISIBLE_TABS, SettingsShareSection.NAVIGATION),
            StringShareablePreferenceDefinition(KEY_BOTTOM_BAR_ITEM_COLORS, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(KEY_BOTTOM_BAR_VISIBILITY_MODE, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(KEY_HOME_TOP_LAYOUT_ORDER, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(KEY_HOME_HEADER_COLLAPSE_MODE, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(
                KEY_COMMON_LIST_HEADER_COLLAPSE_MODE,
                SettingsShareSection.NAVIGATION
            ),
            BooleanShareablePreferenceDefinition(KEY_HEADER_COLLAPSE_ENABLED, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_BOTTOM_BAR_SCROLL_COMPACT_ENABLED, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_BOTTOM_BAR_SEARCH_INSIDE_DOCK, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_SHOW_PGC_TIMELINE, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_TABLET_NAVIGATION_MODE, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_VIDEO_COMPANION_ENABLED, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_SIDEBAR_EXPANDED, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(
                KEY_SIDEBAR_ACCOUNT_SWITCHER_ENABLED,
                SettingsShareSection.NAVIGATION
            ),
            IntShareablePreferenceDefinition(KEY_DYNAMIC_PAGE_LAYOUT_DIRECTION, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(KEY_FEED_API_TYPE, SettingsShareSection.NAVIGATION),
            StringShareablePreferenceDefinition(KEY_FEED_SOURCES, SettingsShareSection.NAVIGATION),
            IntShareablePreferenceDefinition(KEY_HOME_REFRESH_COUNT, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(KEY_INCREMENTAL_TIMELINE_REFRESH, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(
                KEY_DYNAMIC_IMAGE_PREVIEW_TEXT_VISIBLE,
                SettingsShareSection.NAVIGATION
            ),
            BooleanShareablePreferenceDefinition(dynamicUpListVisiblePreferencesKey, SettingsShareSection.NAVIGATION),
            BooleanShareablePreferenceDefinition(
                dynamicCommentPreviewVisiblePreferencesKey,
                SettingsShareSection.NAVIGATION
            ),
            BooleanShareablePreferenceDefinition(
                KEY_DYNAMIC_TOP_BAR_COLLAPSE_ON_SCROLL,
                SettingsShareSection.NAVIGATION
            ),
        )
    }

    fun getShareableSettingsEntryDefinitions(): List<SettingsShareEntryDefinition> {
        return shareableSettingDefinitions.map { it.entryDefinition }
    }

    private val liquidGlassShareableStorageKeys: Set<String> by lazy {
        setOf(
            KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED.name,
            KEY_LIQUID_GLASS_SCENES_DISABLED.name,
            KEY_LIQUID_CONTROLS_USE_THEME_COLOR.name,
            KEY_LIQUID_GLASS_ENABLED.name,
            KEY_TOP_BAR_LIQUID_GLASS_ENABLED.name,
            KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED.name,
            KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED.name,
            KEY_LIQUID_GLASS_STYLE.name,
            KEY_LIQUID_GLASS_MODE.name,
            KEY_LIQUID_GLASS_STRENGTH.name,
            KEY_LIQUID_GLASS_PROGRESS.name,
            KEY_LIQUID_GLASS_ADVANCED_PRESET.name,
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS.name,
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT.name,
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE.name,
            liquidGlassReadabilityModePreferencesKey.name,
            glassPopupPalettePreferencesKey.name,
            KEY_LIQUID_GLASS_CONTENT_READABILITY.name,
            KEY_LIQUID_GLASS_CHROMATIC_ABERRATION.name,
            KEY_LIQUID_GLASS_CONTENT_DISTORTION.name,
        )
    }

    fun getLiquidGlassShareableSettingsEntryDefinitions(): List<SettingsShareEntryDefinition> {
        return getShareableSettingsEntryDefinitions().filter { definition ->
            definition.storageKey in liquidGlassShareableStorageKeys
        }
    }

    suspend fun exportShareableSettingsSnapshot(context: Context): Map<String, JsonElement> {
        val preferences = context.settingsDataStore.data.first()
        return linkedMapOf<String, JsonElement>().apply {
            shareableSettingDefinitions.forEach { definition ->
                definition.read(preferences)?.let { value ->
                    put(definition.entryDefinition.storageKey, value)
                }
            }
        }
    }

    suspend fun exportLiquidGlassShareableSettingsSnapshot(
        context: Context,
    ): Map<String, JsonElement> {
        val preferences = context.settingsDataStore.data.first()
        val legacyEnabled = preferences[KEY_LIQUID_GLASS_ENABLED] ?: false
        val topBarEnabled = preferences[KEY_TOP_BAR_LIQUID_GLASS_ENABLED] ?: false
        val homeSearchEnabled = preferences[KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED]
            ?: topBarEnabled
        val bottomBarEnabled = preferences[KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED]
            ?: legacyEnabled
        val progress = resolveStoredLiquidGlassProgress(
            progress = preferences[KEY_LIQUID_GLASS_PROGRESS],
            legacyModeValue = preferences[KEY_LIQUID_GLASS_MODE],
            legacyStrength = preferences[KEY_LIQUID_GLASS_STRENGTH],
            legacyStyleValue = preferences[KEY_LIQUID_GLASS_STYLE],
        )
        val advancedSettings = resolveLiquidGlassAdvancedSettings(
            presetValue = preferences[KEY_LIQUID_GLASS_ADVANCED_PRESET],
            progressiveBlurRadius = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS],
            progressiveBlurExtent = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT],
            progressiveBlurCurve = preferences[KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE],
            contentReadability = preferences[KEY_LIQUID_GLASS_CONTENT_READABILITY],
            chromaticAberration = preferences[KEY_LIQUID_GLASS_CHROMATIC_ABERRATION],
            contentDistortion = preferences[KEY_LIQUID_GLASS_CONTENT_DISTORTION],
        )
        return linkedMapOf(
            KEY_LIQUID_CONTROLS_USE_THEME_COLOR.name to JsonPrimitive(
                preferences[KEY_LIQUID_CONTROLS_USE_THEME_COLOR] ?: false
            ),
            KEY_LIQUID_GLASS_SCENES_DISABLED.name to JsonPrimitive(preferences[KEY_LIQUID_GLASS_SCENES_DISABLED] ?: 0),
            KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED.name to JsonPrimitive(
                preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED] ?: true
            ),
            KEY_LIQUID_GLASS_ENABLED.name to JsonPrimitive(bottomBarEnabled),
            KEY_TOP_BAR_LIQUID_GLASS_ENABLED.name to JsonPrimitive(topBarEnabled),
            KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED.name to JsonPrimitive(homeSearchEnabled),
            KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED.name to JsonPrimitive(bottomBarEnabled),
            KEY_LIQUID_GLASS_STYLE.name to JsonPrimitive(
                resolveLegacyLiquidGlassStyleFromProgress(progress).value
            ),
            KEY_LIQUID_GLASS_MODE.name to JsonPrimitive(
                resolveLiquidGlassModeFromProgress(progress).value
            ),
            KEY_LIQUID_GLASS_STRENGTH.name to JsonPrimitive(
                resolveLiquidGlassStrengthFromProgress(progress)
            ),
            KEY_LIQUID_GLASS_PROGRESS.name to JsonPrimitive(progress),
            KEY_LIQUID_GLASS_ADVANCED_PRESET.name to JsonPrimitive(
                advancedSettings.preset.value
            ),
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS.name to JsonPrimitive(
                advancedSettings.progressiveBlurRadius
            ),
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT.name to JsonPrimitive(
                advancedSettings.progressiveBlurExtent
            ),
            KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE.name to JsonPrimitive(
                advancedSettings.progressiveBlurCurve
            ),
            glassPopupPalettePreferencesKey.name to JsonPrimitive(preferences[glassPopupPalettePreferencesKey] ?: 0),
            liquidGlassReadabilityModePreferencesKey.name to JsonPrimitive(
                preferences[liquidGlassReadabilityModePreferencesKey]
                    ?: LiquidGlassReadabilityMode.STABLE.value
            ),
            KEY_LIQUID_GLASS_CONTENT_READABILITY.name to JsonPrimitive(
                advancedSettings.contentReadability
            ),
            KEY_LIQUID_GLASS_CHROMATIC_ABERRATION.name to JsonPrimitive(
                advancedSettings.chromaticAberration
            ),
            KEY_LIQUID_GLASS_CONTENT_DISTORTION.name to JsonPrimitive(
                advancedSettings.contentDistortion
            ),
        )
    }

    suspend fun applyShareableSettingsSnapshot(
        context: Context,
        settings: Map<String, JsonElement>
    ): SettingsShareApplyResult {
        val definitionsByKey = shareableSettingDefinitions.associateBy { it.entryDefinition.storageKey }
        val appliedKeys = mutableListOf<String>()
        val skippedKeys = mutableListOf<String>()
        val playbackSpeedKeys = setOf(
            KEY_DEFAULT_PLAYBACK_SPEED.name,
            KEY_REMEMBER_LAST_PLAYBACK_SPEED.name,
            longPressSpeedPreferenceKey.name,
            playbackSpeedOptionsPreferenceKey.name
        )
        var playbackSpeedChanged = false

        val updated = context.settingsDataStore.edit { preferences ->
            settings.forEach { (key, value) ->
                val definition = definitionsByKey[key]
                when {
                    definition == null -> skippedKeys += key
                    definition.write(preferences, value) -> {
                        appliedKeys += key
                        if (key in playbackSpeedKeys) playbackSpeedChanged = true
                    }
                    else -> skippedKeys += key
                }
            }
            if (playbackSpeedChanged) {
                PlayerSettingsStore.reconcilePlaybackSpeedSelections(preferences)
            }
            when {
                KEY_END_SCREEN_NEXT_PROMPT_MODE.name in appliedKeys -> {
                    val mode = EndScreenNextPromptMode.fromValue(
                        preferences[KEY_END_SCREEN_NEXT_PROMPT_MODE] ?: EndScreenNextPromptMode.BOTTOM_RIGHT_COUNTDOWN.value
                    )
                    preferences[KEY_END_SCREEN_NEXT_PROMPT_MODE] = mode.value
                    val legacyFlags = resolveLegacyEndScreenPromptFlags(mode)
                    preferences[KEY_NEXT_WATCH_HINT_ENABLED] = legacyFlags.nextWatchHintEnabled
                    preferences[KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED] = legacyFlags.endScreenNextCountdownEnabled
                }
                KEY_NEXT_WATCH_HINT_ENABLED.name in appliedKeys ||
                    KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED.name in appliedKeys -> {
                    val migratedMode = resolveEndScreenNextPromptMode(
                        storedModeValue = null,
                        legacyNextWatchHintEnabled = preferences[KEY_NEXT_WATCH_HINT_ENABLED],
                        legacyEndScreenCountdownEnabled = preferences[KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED],
                    )
                    preferences[KEY_END_SCREEN_NEXT_PROMPT_MODE] = migratedMode.value
                    val legacyFlags = resolveLegacyEndScreenPromptFlags(migratedMode)
                    preferences[KEY_NEXT_WATCH_HINT_ENABLED] = legacyFlags.nextWatchHintEnabled
                    preferences[KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED] = legacyFlags.endScreenNextCountdownEnabled
                }
            }
            when {
                KEY_FEED_SOURCES.name in appliedKeys -> {
                    val resolved = decodeFeedSources(preferences[KEY_FEED_SOURCES])
                    preferences[KEY_FEED_SOURCES] = encodeFeedSources(resolved)
                    preferences[KEY_FEED_API_TYPE] = deriveLegacyFeedApiType(resolved).value
                }
                KEY_FEED_API_TYPE.name in appliedKeys -> {
                    val legacy = FeedApiType.fromValue(preferences[KEY_FEED_API_TYPE] ?: FeedApiType.WEB.value)
                    val resolved = resolveFeedSourcesFromLegacyType(legacy)
                    preferences[KEY_FEED_SOURCES] = encodeFeedSources(resolved)
                    preferences[KEY_FEED_API_TYPE] = deriveLegacyFeedApiType(resolved).value
                }
            }
        }
        ContentDisplayPreferences.syncRememberPlayerAdjustments(updated)
        if (playbackSpeedChanged) {
            PlayerSettingsStore.syncPlaybackSpeedCache(context, updated)
        }
        syncSettingsCaches(context, updated, appliedKeys.toSet())

        return SettingsShareApplyResult(
            appliedKeys = appliedKeys.distinct().sorted(),
            skippedKeys = skippedKeys.distinct().sorted()
        )
    }

    internal suspend fun reconcileRestoredSettings(context: Context) {
        val preferences = context.settingsDataStore.data.first()
        syncSettingsCaches(context, preferences, appliedKeys = null)
        ContentDisplayPreferences.syncRememberPlayerAdjustments(preferences)
        PlayerSettingsStore.syncPlaybackSpeedCache(context, preferences)
        val telemetry = telemetryPreferences(preferences)
        context.getSharedPreferences("privacy_mode", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", telemetry.privacyModeEnabled)
            .putBoolean("search_history_recording_enabled", preferences[KEY_SEARCH_HISTORY_RECORDING_ENABLED] ?: true)
            .apply()
        context.getSharedPreferences("crash_tracking", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", telemetry.crashTrackingEnabled).apply()
        context.getSharedPreferences("analytics_tracking", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", telemetry.analyticsEnabled).apply()
        val agreementAccepted = com.android.purebilibili.feature.agreement.UserAgreementStore.isAccepted(context)
        withContext(Dispatchers.Main.immediate) {
            val crashEnabled = com.android.purebilibili.feature.agreement.shouldEnableStartupTelemetry(
                agreementAccepted, telemetry.crashTrackingEnabled,
            )
            com.android.purebilibili.core.util.CrashReporter.setEnabled(crashEnabled)
            com.android.purebilibili.core.performance.Android17Diagnostics.updateEnabled(context, crashEnabled)
            com.android.purebilibili.core.util.AnalyticsHelper.setEnabled(
                com.android.purebilibili.feature.agreement.shouldEnableStartupTelemetry(
                    agreementAccepted, telemetry.analyticsEnabled,
                ),
            )
            com.android.purebilibili.feature.tile.IncognitoModeTileService.requestListeningState(context)
        }
    }

    private fun syncSettingsCaches(context: Context, preferences: Preferences, appliedKeys: Set<String>?) {
        fun <T> imported(key: Preferences.Key<T>, default: T): T? =
            if (appliedKeys == null || key.name in appliedKeys) preferences[key] ?: default else null

        context.getSharedPreferences("quality_settings", Context.MODE_PRIVATE).edit().apply {
            imported(KEY_WIFI_QUALITY, 80)?.let { putInt("wifi_quality", it) }
            imported(KEY_MOBILE_QUALITY, 64)?.let { putInt("mobile_quality", it) }
            imported(KEY_VIDEO_CODEC, "hev1")?.let { putString("video_codec", it) }
            imported(KEY_VIDEO_SECOND_CODEC, "avc1")?.let { putString("video_second_codec", it) }
            imported(KEY_AUDIO_QUALITY, -1)?.let { putInt("audio_quality", it) }
            imported(defaultAudioQualityPreferenceKey, com.android.purebilibili.core.store.player.DEFAULT_AUDIO_QUALITY_FOLLOW_LAST)
                ?.let { putInt("default_audio_quality", it) }
            imported(KEY_AUTO_HIGHEST_QUALITY, false)?.let { putBoolean("auto_highest_quality", it) }
        }.apply()
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE).edit().apply {
            imported(KEY_MINI_PLAYER_MODE, MiniPlayerMode.OFF.value)?.let { putInt("mode", it) }
            imported(KEY_STOP_PLAYBACK_ON_EXIT, false)?.let { putBoolean("stop_playback_on_exit", it) }
            imported(KEY_BACKGROUND_PLAYBACK_ENABLED, true)?.let { putBoolean("background_playback_enabled", it) }
            imported(KEY_AUDIO_FOCUS_ENABLED, true)?.let { putBoolean("audio_focus_enabled", it) }
            imported(KEY_AUDIO_MODE_AUTO_PIP_ENABLED, false)?.let { putBoolean("audio_mode_auto_pip_enabled", it) }
        }.apply()
        context.getSharedPreferences("auto_play_cache", Context.MODE_PRIVATE).edit().apply {
            imported(KEY_CLICK_TO_PLAY, true)?.let { putBoolean("click_to_play_enabled", it) }
            imported(KEY_RESILIENT_VIDEO_BUFFER, false)?.let { putBoolean(CACHE_KEY_RESILIENT_VIDEO_BUFFER, it) }
        }.apply()
        context.getSharedPreferences("theme_cache", Context.MODE_PRIVATE).edit().apply {
            imported(KEY_THEME_MODE, AppThemeMode.FOLLOW_SYSTEM.value)?.let { putInt("theme_mode", it) }
            imported(KEY_DARK_THEME_STYLE, DarkThemeStyle.DEFAULT.value)?.let { putInt("dark_theme_style", it) }
            imported(KEY_DARK_SCHEDULE_ENABLED, false)?.let { putBoolean("dark_theme_schedule_enabled", it) }
            imported(KEY_DARK_SCHEDULE_START, 22 * 60)?.let { putInt("dark_theme_schedule_start_minute", it) }
            imported(KEY_DARK_SCHEDULE_END, 7 * 60)?.let { putInt("dark_theme_schedule_end_minute", it) }
            imported(KEY_APP_LANGUAGE, AppLanguage.FOLLOW_SYSTEM.value)?.let { putInt("app_language", it) }
            imported(KEY_APP_ICON_STYLE, resolveAppIconStylePreference(null).name)?.let { putString("app_icon_style", it) }
            imported(KEY_APP_LIST_ITEM_STYLE, resolveAppListItemStylePreference(null).name)?.let { putString("app_list_item_style", it) }
            imported(KEY_SETTINGS_ICON_GLYPHS, SettingsIconGlyphs.fromStorageValue(null).name)?.let { putString(KEY_SETTINGS_ICON_GLYPHS.name, it) }
        }.apply()
        imported(KEY_DATA_SAVER_MODE, DataSaverMode.MOBILE_ONLY.value)?.let {
            context.getSharedPreferences("data_saver", Context.MODE_PRIVATE).edit().putInt("mode", it).apply()
        }
        imported(KEY_HW_DECODE, true)?.let { PlayerSettingsCache.setHwDecodeEnabled(context, it) }
        imported(KEY_RESUME_PLAYBACK_PROMPT_ENABLED, true)?.let {
            context.getSharedPreferences(RESUME_PROMPT_CACHE_PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(CACHE_KEY_RESUME_PROMPT_ENABLED, it).apply()
        }
        context.getSharedPreferences(VIDEO_NOTE_CACHE_PREFS, Context.MODE_PRIVATE).edit().apply {
            imported(KEY_VIDEO_NOTE_ENABLED, true)?.let { putBoolean(CACHE_KEY_VIDEO_NOTE_ENABLED, it) }
            imported(KEY_VIDEO_NOTE_DEFAULT_COLLAPSED, true)?.let { putBoolean(CACHE_KEY_VIDEO_NOTE_DEFAULT_COLLAPSED, it) }
        }.apply()
        if (appliedKeys == null ||
            KEY_FEED_SOURCES.name in appliedKeys ||
            KEY_FEED_API_TYPE.name in appliedKeys ||
            KEY_HOME_REFRESH_COUNT.name in appliedKeys
        ) {
            val legacy = preferences[KEY_FEED_API_TYPE]?.let(FeedApiType::fromValue)
            val resolvedSources = decodeFeedSources(preferences[KEY_FEED_SOURCES], legacy)
            val encodedSources = encodeFeedSources(resolvedSources)
            val derivedLegacy = deriveLegacyFeedApiType(resolvedSources)
            context.getSharedPreferences("feed_api", Context.MODE_PRIVATE).edit().apply {
                if (appliedKeys == null || KEY_FEED_SOURCES.name in appliedKeys || KEY_FEED_API_TYPE.name in appliedKeys) {
                    putString("sources", encodedSources)
                    putInt("type", derivedLegacy.value)
                }
                imported(KEY_HOME_REFRESH_COUNT, DEFAULT_HOME_REFRESH_COUNT)?.let {
                    putInt("home_refresh_count", normalizeHomeRefreshCount(it))
                }
            }.apply()
        }
    }
}
