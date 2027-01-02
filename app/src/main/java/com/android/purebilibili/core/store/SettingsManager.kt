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
import com.android.purebilibili.core.theme.AppLineHeightPreset
import com.android.purebilibili.core.theme.AppReadingFontSizePreset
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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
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
import java.io.IOException
import kotlin.math.abs
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

// 声明 DataStore 扩展属性
internal val Context.settingsDataStore by preferencesDataStore(
    name = "settings_prefs",
    produceMigrations = { listOf(LegacyAssistantPreferences) },
)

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
    internal val KEY_SHOW_DETAIL_RELATED_VIDEOS = booleanPreferencesKey("show_detail_related_videos")
    internal val KEY_NEXT_WATCH_HINT_ENABLED = booleanPreferencesKey("next_watch_hint_enabled")
    internal val KEY_END_SCREEN_NEXT_PROMPT_MODE = intPreferencesKey("end_screen_next_prompt_mode")
    internal val KEY_COMPLETION_KEEPSAKE_PROMPT_ENABLED =
        booleanPreferencesKey("completion_keepsake_prompt_enabled")
    internal val KEY_AUTO_PLAY = booleanPreferencesKey("auto_play")
    internal val KEY_PLAYBACK_COMPLETION_BEHAVIOR = intPreferencesKey("playback_completion_behavior")
    internal val KEY_HW_DECODE = booleanPreferencesKey("hw_decode")
    internal val KEY_THEME_MODE = intPreferencesKey("theme_mode_v2")
    internal val KEY_DARK_SCHEDULE_ENABLED = booleanPreferencesKey("dark_theme_schedule_enabled")
    internal val KEY_DARK_SCHEDULE_START = intPreferencesKey("dark_theme_schedule_start_minute")
    internal val KEY_DARK_SCHEDULE_END = intPreferencesKey("dark_theme_schedule_end_minute")
    internal val KEY_DARK_THEME_STYLE = intPreferencesKey("dark_theme_style_v1")
    internal val KEY_APP_LANGUAGE = intPreferencesKey("app_language_v1")
    private val KEY_UI_PRESET = intPreferencesKey("ui_preset")
    private val KEY_ANDROID_NATIVE_VARIANT = intPreferencesKey("android_native_variant_v1")
    internal val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    internal val KEY_MD3_COLOR_SOURCE = stringPreferencesKey("md3_color_source")
    internal val KEY_MD3_CUSTOM_COLOR_HEX = stringPreferencesKey("md3_custom_color_hex")
    internal val KEY_THEME_ROLE_OVERRIDES_ENABLED =
        booleanPreferencesKey("theme_role_overrides_enabled")
    internal val KEY_THEME_LIGHT_BACKGROUND = stringPreferencesKey("theme_light_background")
    internal val KEY_THEME_LIGHT_PRIMARY_TEXT = stringPreferencesKey("theme_light_primary_text")
    internal val KEY_THEME_LIGHT_SECONDARY_TEXT = stringPreferencesKey("theme_light_secondary_text")
    internal val KEY_THEME_LIGHT_CONTROL_ACCENT = stringPreferencesKey("theme_light_control_accent")
    internal val KEY_THEME_DARK_BACKGROUND = stringPreferencesKey("theme_dark_background")
    internal val KEY_THEME_DARK_PRIMARY_TEXT = stringPreferencesKey("theme_dark_primary_text")
    internal val KEY_THEME_DARK_SECONDARY_TEXT = stringPreferencesKey("theme_dark_secondary_text")
    internal val KEY_THEME_DARK_CONTROL_ACCENT = stringPreferencesKey("theme_dark_control_accent")
    internal val KEY_SEED_PALETTE_STYLE = stringPreferencesKey("seed_palette_style")
    internal val KEY_THEME_COLOR_STYLE = stringPreferencesKey("theme_color_style")
    internal val KEY_THEME_COLOR_SPEC = stringPreferencesKey("theme_color_spec")
    internal val KEY_THEME_COLOR_CONTRAST = stringPreferencesKey("theme_color_contrast")
    internal val KEY_SINGLE_CHOICE_PRESENTATION =
        stringPreferencesKey("single_choice_presentation")
    internal val KEY_THEME_SWITCH_TRANSITION_STYLE =
        stringPreferencesKey("theme_switch_transition_style_v1")
    internal val KEY_BG_PLAY = booleanPreferencesKey("bg_play")
    //  [新增] 触感反馈 (默认开启)
    internal val KEY_LIQUID_GLASS_SCENES_DISABLED = intPreferencesKey("liquid_glass_scenes_disabled")
    internal val KEY_HAPTIC_SCENES_DISABLED = intPreferencesKey("haptic_scenes_disabled")
    internal val KEY_HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
    internal val KEY_OFFICIAL_VIBRATION_TRACK_ENABLED = booleanPreferencesKey("official_vibration_track_enabled")
    internal val KEY_HAPTIC_TEXTURE = stringPreferencesKey("haptic_texture")
    internal val KEY_GLOBAL_TEXT_TAP_COPY_ENABLED =
        booleanPreferencesKey("global_text_tap_copy_enabled")
    // 「上次看到第 N P」提示开关（默认开启）
    private val KEY_SHOW_CONTINUE_PART_NOTICE = booleanPreferencesKey("show_continue_part_notice")
    //  [新增] 手势灵敏度和主题色
    internal val KEY_GESTURE_SENSITIVITY = floatPreferencesKey("gesture_sensitivity")
    internal val KEY_SLIDE_VOLUME_BRIGHTNESS_ENABLED = booleanPreferencesKey("slide_volume_brightness_enabled")
    internal val KEY_SET_SYSTEM_BRIGHTNESS = booleanPreferencesKey("set_system_brightness")
    internal val KEY_VOLUME_GESTURE_MAX_PERCENT = intPreferencesKey("volume_gesture_max_percent")
    internal val KEY_VOLUME_GESTURE_DARK_CAP_ENABLED = booleanPreferencesKey("volume_gesture_dark_cap_enabled")
    internal val KEY_VOLUME_GESTURE_DARK_MAX_PERCENT = intPreferencesKey("volume_gesture_dark_max_percent")
    internal val KEY_PIP_NO_DANMAKU = booleanPreferencesKey("pip_no_danmaku")
    private val KEY_SHOW_PLAYER_CAST_BUTTON = booleanPreferencesKey("show_player_cast_button")
    private val KEY_SHOW_VIDEO_FOLLOW_BUTTON = booleanPreferencesKey("show_video_follow_button")
    internal val KEY_SHOW_PHONE_THEATER_BUTTON = booleanPreferencesKey("show_phone_theater_button")
    private val KEY_PLAYER_PROGRESS_PLACEMENT = intPreferencesKey("player_progress_placement")
    private val KEY_COMPACT_PLAYER_CHROME = booleanPreferencesKey("compact_player_chrome")
    private val KEY_SEARCH_HOT_SECTION_ENABLED = booleanPreferencesKey("search_hot_section_enabled")
    private val KEY_SEARCH_DISCOVER_SECTION_ENABLED = booleanPreferencesKey("search_discover_section_enabled")
    private val KEY_SEARCH_SUGGESTIONS_ENABLED = booleanPreferencesKey("search_suggestions_enabled")
    //  [新增] 双击跳转秒数 (可分开设置快进和后退)
    internal val KEY_DOUBLE_TAP_SEEK_ENABLED = booleanPreferencesKey("double_tap_seek_enabled")
    internal val KEY_SEEK_FORWARD_SECONDS = intPreferencesKey("seek_forward_seconds")
    private val KEY_LIVE_QUALITY = intPreferencesKey("live_quality")
    internal val KEY_LIVE_CDN_HOST = stringPreferencesKey("live_cdn_host")
    internal val KEY_LIVE_WIFI_QUALITY = intPreferencesKey("live_wifi_quality")
    internal val KEY_LIVE_MOBILE_QUALITY = intPreferencesKey("live_mobile_quality")
    internal val KEY_LIVE_SUPER_CHAT_ENABLED = booleanPreferencesKey("live_super_chat_enabled")
    private val KEY_LIVE_PREFERRED_STREAM = stringPreferencesKey("live_preferred_stream")
    internal val KEY_SEEK_BACKWARD_SECONDS = intPreferencesKey("seek_backward_seconds")
    private val KEY_LONG_PRESS_SPEED_HINT_CLOSE_ENABLED =
        booleanPreferencesKey("long_press_speed_hint_close_enabled")
    internal val KEY_LONG_PRESS_SPEED_HINT_HIDDEN =
        booleanPreferencesKey("long_press_speed_hint_hidden")
    internal val KEY_LONG_PRESS_SPEED_HINT_STYLE =
        stringPreferencesKey("long_press_speed_hint_style")
    internal val KEY_LONG_PRESS_SPEED_LOCK_ENABLED =
        booleanPreferencesKey("long_press_speed_lock_enabled")
    internal val KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED =
        booleanPreferencesKey("long_press_speed_lock_feedback_enabled")
    private val KEY_LONG_PRESS_SPEED_LOCK_HINT_SHOWN =
        booleanPreferencesKey("long_press_speed_lock_hint_shown")
    private val KEY_LONG_PRESS_SPEED_SLIDE_HINT_SHOWN =
        booleanPreferencesKey("long_press_speed_slide_hint_shown")
    private val KEY_LONG_PRESS_SPEED_HINT_SCALE =
        floatPreferencesKey("long_press_speed_hint_scale")
    private val KEY_LONG_PRESS_SPEED_HINT_ALPHA =
        floatPreferencesKey("long_press_speed_hint_alpha")
    internal val KEY_TWO_FINGER_VERTICAL_SPEED_ENABLED =
        booleanPreferencesKey("two_finger_vertical_speed_enabled")
    internal val KEY_TWO_FINGER_HORIZONTAL_SPEED_ENABLED =
        booleanPreferencesKey("two_finger_horizontal_speed_enabled")
    private val KEY_HI_RES_LONG_PRESS_COMPAT_HINT_SHOWN =
        booleanPreferencesKey("hi_res_long_press_compat_hint_shown")
    internal val KEY_SUBTITLE_VERTICAL_OFFSET_FRACTION =
        floatPreferencesKey("subtitle_vertical_offset_fraction")
    internal val KEY_SUBTITLE_PORTRAIT_VERTICAL_OFFSET_FRACTION =
        floatPreferencesKey("subtitle_portrait_vertical_offset_fraction")
    internal val KEY_SUBTITLE_POSITION_LOCKED =
        booleanPreferencesKey("subtitle_position_locked")
    //  [新增] 默认播放速度/记忆上次播放速度
    internal val KEY_DEFAULT_PLAYBACK_SPEED = floatPreferencesKey("default_playback_speed")
    internal val KEY_REMEMBER_LAST_PLAYBACK_SPEED = booleanPreferencesKey("remember_last_playback_speed")
    private val KEY_LAST_PLAYBACK_SPEED = floatPreferencesKey("last_playback_speed")
    internal val KEY_THEME_COLOR_INDEX = intPreferencesKey("theme_color_index")
    internal val KEY_APP_FONT_SIZE_PRESET = intPreferencesKey("app_font_size_preset")
    internal val KEY_APP_FONT_WEIGHT = intPreferencesKey("app_font_weight")
    internal val KEY_APP_LINE_HEIGHT_PRESET = intPreferencesKey("app_line_height_preset")
    internal val KEY_APP_READING_FONT_SIZE_PRESET = intPreferencesKey("app_reading_font_size_preset")
    private val KEY_APP_FONT_FILE_NAME = stringPreferencesKey("app_font_file_name")
    private val KEY_APP_FONT_DISPLAY_NAME = stringPreferencesKey("app_font_display_name")
    internal val KEY_APP_UI_SCALE_PRESET = intPreferencesKey("app_ui_scale_preset")
    private val KEY_APP_DPI_OVERRIDE_PERCENT = intPreferencesKey("app_dpi_override_percent")
    //  [新增] 应用图标 Key (Blue, Red, Green...)
    internal val KEY_APP_ICON = androidx.datastore.preferences.core.stringPreferencesKey("app_icon_key")
    internal val KEY_APP_ICON_DARK_OVERRIDE_ENABLED = booleanPreferencesKey("app_icon_dark_override_enabled")
    internal val KEY_APP_ICON_DARK = stringPreferencesKey("app_icon_dark_key")
    internal val KEY_APP_ICON_APPEARANCE = intPreferencesKey("app_icon_appearance")
    internal val KEY_APP_ICON_STYLE = stringPreferencesKey("app_icon_style")
    internal val KEY_SETTINGS_ICON_GLYPHS = stringPreferencesKey("settings_icon_glyphs")
    internal val KEY_APP_LINE_ICON_COLOR = intPreferencesKey("app_line_icon_color")
    internal val KEY_APP_LIST_ITEM_STYLE = stringPreferencesKey("app_list_item_style")
    //  [新增] 底部栏样式 (true=悬浮, false=贴底)
    internal val KEY_BOTTOM_BAR_FLOATING = booleanPreferencesKey("bottom_bar_floating")
    internal val KEY_NAVIGATION_ICON_CROSS_SCALE_ENABLED =
        booleanPreferencesKey("navigation_icon_cross_scale_enabled")
    //  [新增] 底栏显示模式 (0=图标+文字, 1=仅图标, 2=仅文字)
    internal val KEY_BOTTOM_BAR_LABEL_MODE = intPreferencesKey("bottom_bar_label_mode")
    //  [新增] 顶部标签显示模式 (0=图标+文字, 1=仅图标, 2=仅文字)
    internal val KEY_TOP_TAB_LABEL_MODE = intPreferencesKey("top_tab_label_mode")
    internal val KEY_PARTITION_SIDE_RAIL_ON_RIGHT = booleanPreferencesKey("partition_side_rail_on_right")
    internal val KEY_HIDE_TOP_TABS = booleanPreferencesKey("hide_top_tabs")
    internal val KEY_HOME_TOP_RIGHT_ACTION = intPreferencesKey("home_top_right_action")
    internal val KEY_HOME_AVATAR_DRAWER_ENABLED = booleanPreferencesKey("home_avatar_drawer_enabled")
    internal val KEY_HOME_TOP_TAB_SWIPE_DRAWER_ENABLED = booleanPreferencesKey("home_top_tab_swipe_drawer_enabled")
    internal val KEY_HOME_DRAWER_ITEM_ORDER = stringPreferencesKey("home_drawer_item_order")
    internal val KEY_HOME_DRAWER_HIDDEN_ITEMS = stringPreferencesKey("home_drawer_hidden_items")
    //  [新增] 顶部标签自定义 - 顺序和可见性
    internal val KEY_TOP_TAB_ORDER = stringPreferencesKey("top_tab_order")
    internal val KEY_TOP_TAB_VISIBLE_TABS = stringPreferencesKey("top_tab_visible_tabs")
    //  搜索结果页分类栏顺序（SearchType.value 逗号分隔）
    private val KEY_SEARCH_FILTER_TAB_ORDER = stringPreferencesKey("search_filter_tab_order")
    internal val KEY_DYNAMIC_TAB_VISIBLE_TABS = stringPreferencesKey("dynamic_tab_visible_tabs")
    internal val KEY_DYNAMIC_TAB_ORDER = stringPreferencesKey("dynamic_tab_order")
    internal val KEY_LOUDNESS_NORMALIZATION_ENABLED = booleanPreferencesKey("loudness_normalization_enabled")
    internal val KEY_SLEEP_TIMER_FADE_OUT_ENABLED = booleanPreferencesKey("sleep_timer_fade_out_enabled")
    internal val KEY_SLEEP_TIMER_FADE_DURATION_SEC = intPreferencesKey("sleep_timer_fade_duration_sec")
    private val KEY_SLEEP_REMINDER_ENABLED = booleanPreferencesKey("sleep_reminder_enabled")
    private val KEY_SLEEP_REMINDER_BEDTIME_MINUTES = intPreferencesKey("sleep_reminder_bedtime_minutes")
    private val KEY_SLEEP_REMINDER_DISMISSED_NIGHT = stringPreferencesKey("sleep_reminder_dismissed_night")
    private val KEY_SETTINGS_RECIPE_GUIDES_ENABLED = booleanPreferencesKey("settings_recipe_guides_enabled")
    internal val KEY_FOCUS_VIEWING_HIDE_STATS_ENABLED = booleanPreferencesKey("focus_viewing_hide_stats_enabled")
    internal val KEY_AUDIO_SPECTRUM_ENABLED = booleanPreferencesKey("audio_spectrum_enabled")
    private val KEY_STARTUP_AUTO_PLAY_ENABLED = booleanPreferencesKey("startup_auto_play_enabled")
    internal val KEY_LISTEN_VIDEO_AUTO_RESUME = booleanPreferencesKey("listen_video_auto_resume")
    internal val KEY_LISTEN_VIDEO_HIDDEN_SECTIONS = stringPreferencesKey("listen_video_hidden_sections")
    internal val KEY_LISTEN_VIDEO_DEFAULT_SECTION = stringPreferencesKey("listen_video_default_section")
    internal val KEY_DYNAMIC_IMAGE_PREVIEW_TEXT_VISIBLE =
        booleanPreferencesKey("dynamic_image_preview_text_visible")
    internal val KEY_DYNAMIC_DETAIL_IMAGE_LAYOUT = intPreferencesKey("dynamic_detail_image_layout")
    internal val KEY_DYNAMIC_TOP_BAR_COLLAPSE_ON_SCROLL =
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
    internal val KEY_HEADER_BLUR_ENABLED = booleanPreferencesKey("header_blur_enabled")
    private val KEY_HOME_HEADER_BLUR_MODE = intPreferencesKey("home_header_blur_mode")
    internal val KEY_HEADER_COLLAPSE_ENABLED = booleanPreferencesKey("header_collapse_enabled")
    internal val KEY_HOME_HEADER_COLLAPSE_MODE = intPreferencesKey("home_header_collapse_mode")
    private val KEY_HOME_BAR_HIDE_TYPE = intPreferencesKey("home_bar_hide_type")
    internal val KEY_SHOW_PGC_TIMELINE = booleanPreferencesKey("show_pgc_timeline")
    internal val KEY_COMMON_LIST_HEADER_COLLAPSE_MODE =
        intPreferencesKey("common_list_header_collapse_mode")
    internal val KEY_HOME_TOP_LAYOUT_ORDER = intPreferencesKey("home_top_layout_order")
    internal val KEY_BOTTOM_BAR_BLUR_ENABLED = booleanPreferencesKey("bottom_bar_blur_enabled")
    internal val KEY_TOP_BAR_LIQUID_GLASS_ENABLED = booleanPreferencesKey("top_bar_liquid_glass_enabled")
    internal val KEY_HOME_SEARCH_LIQUID_GLASS_ENABLED =
        booleanPreferencesKey("home_search_liquid_glass_enabled")
    internal val KEY_BOTTOM_BAR_LIQUID_GLASS_ENABLED = booleanPreferencesKey("bottom_bar_liquid_glass_enabled")
    internal val KEY_BOTTOM_BAR_SEARCH_ENABLED = booleanPreferencesKey("bottom_bar_search_enabled")
    // internal 供纯单测校验偏好键的默认值与读写映射，不对外暴露 UI。
    internal val KEY_BOTTOM_BAR_SEARCH_PANEL_ENABLED =
        booleanPreferencesKey("bottom_bar_search_panel_enabled")
    internal val KEY_BOTTOM_BAR_SEARCH_INSIDE_DOCK = booleanPreferencesKey("bottom_bar_search_inside_dock")
    private val KEY_KEEP_HOME_TOP_SEARCH = booleanPreferencesKey("keep_home_top_search_with_bottom_search")
    internal val KEY_BOTTOM_BAR_SCROLL_COMPACT_ENABLED = booleanPreferencesKey("bottom_bar_scroll_compact_enabled")
    private val KEY_LINKED_DOCK_MERGE_ON_SCROLL_ENABLED =
        booleanPreferencesKey("linked_dock_merge_on_scroll_enabled")
    private val KEY_LIST_SCOPED_SEARCH_ENABLED = booleanPreferencesKey("list_scoped_search_enabled")
    private val KEY_BOTTOM_BAR_SEARCH_AUTO_EXPAND_MODE =
        intPreferencesKey("bottom_bar_search_auto_expand_mode")
    internal val KEY_BOTTOM_BAR_SEARCH_LAYOUT_MODE =
        intPreferencesKey("bottom_bar_search_layout_mode")
    internal val KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED =
        booleanPreferencesKey("android_native_liquid_glass_enabled")
    internal val KEY_LIQUID_CONTROLS_USE_THEME_COLOR = booleanPreferencesKey("liquid_controls_use_theme_color")
    private val KEY_LIQUID_SWITCH_THUMB_MODE = stringPreferencesKey("liquid_switch_thumb_mode")
    private val KEY_LEGACY_ANDROID_NATIVE_TOP_TAB_LIQUID_GLASS_ENABLED =
        booleanPreferencesKey("android_native_top_tab_liquid_glass_enabled")
    //  Legacy shared Liquid Glass toggle, kept as migration fallback.
    internal val KEY_LIQUID_GLASS_ENABLED = booleanPreferencesKey("liquid_glass_enabled")
    
    // MOVED KEY_LIQUID_GLASS_STYLE down to where enum is defined to avoid forward reference issues if Kotlin 
    // but better to keep keys together. 
    // For simplicity, I will use getLiquidGlassStyle() helper in the flow below.

    //  [新增] 模糊强度 (ULTRA_THIN, THIN, THICK)
    internal val KEY_BLUR_INTENSITY = stringPreferencesKey("blur_intensity")
    //  [合并] 首页展示模式 (0=Grid, 1=Story, 2=Glass)
    internal val KEY_DISPLAY_MODE = intPreferencesKey("display_mode")
    // 屏幕显示模式：0 表示交还系统自动选择，其余值对应 Display.Mode.modeId。
    private val KEY_SCREEN_DISPLAY_MODE_ID = intPreferencesKey("screen_display_mode_id")
    //  [新增] 网格列数 (0=Auto)
    internal val KEY_GRID_COLUMN_COUNT = intPreferencesKey("grid_column_count")
    internal val KEY_GRID_COLUMN_COUNT_WIDE_PORTRAIT = intPreferencesKey("grid_column_count_wide_portrait")
    //  [新增] 窄屏（折叠屏外屏/手机竖屏）独立列数记忆，与宽屏（内屏/平板）的
    //  KEY_GRID_COLUMN_COUNT 互不影响；0=Auto（外屏自动解析为 2 列）。
    internal val KEY_GRID_COLUMN_COUNT_COMPACT = intPreferencesKey("grid_column_count_compact")
    internal val KEY_GRID_COLUMN_CUSTOMIZATION_ENABLED =
        booleanPreferencesKey("grid_column_customization_enabled")
    internal val KEY_GRID_COLUMNS_SHARED_ACROSS_PAGES =
        booleanPreferencesKey("grid_columns_shared_across_pages")
    internal val KEY_PINCH_TO_CHANGE_GRID_COLUMNS_ENABLED =
        booleanPreferencesKey("pinch_to_change_grid_columns_enabled")
    internal val KEY_HOME_FEED_CARD_WIDTH_PRESET =
        intPreferencesKey("home_feed_card_width_preset")
    internal val KEY_HOME_FEED_CARD_STYLE = intPreferencesKey("home_feed_card_style")
    internal val KEY_SINGLE_COLUMN_CARD_STYLE = intPreferencesKey("single_column_card_style")
    internal val KEY_HOME_HERO_CAROUSEL_ENABLED =
        booleanPreferencesKey("home_hero_carousel_enabled")
    internal val KEY_HOME_HERO_CAROUSEL_AUTOPLAY_ENABLED =
        booleanPreferencesKey("home_hero_carousel_autoplay_enabled")
    //  [新增] 卡片动画开关
    internal val KEY_CARD_ANIMATION_ENABLED = booleanPreferencesKey("card_animation_enabled")
    //  [新增] 卡片过渡动画开关
    internal val KEY_CARD_TRANSITION_ENABLED = booleanPreferencesKey("card_transition_enabled")
    private val KEY_CARD_TRANSITION_METHOD = stringPreferencesKey("card_transition_method")
    internal val KEY_CARD_TRANSITION_MOTION_PRESET = stringPreferencesKey("card_transition_motion_preset")
    internal val KEY_CARD_TRANSITION_MOTION_CURVE = stringPreferencesKey("card_transition_motion_curve")
    internal val KEY_CARD_TRANSITION_MOTION_DURATION_MS = intPreferencesKey("card_transition_motion_duration_ms")
    internal val KEY_CARD_TRANSITION_MOTION_RETURN_RATIO = floatPreferencesKey("card_transition_motion_return_ratio")
    internal val KEY_CARD_TRANSITION_MOTION_BEZIER_X1 = floatPreferencesKey("card_transition_motion_bezier_x1")
    internal val KEY_CARD_TRANSITION_MOTION_BEZIER_Y1 = floatPreferencesKey("card_transition_motion_bezier_y1")
    internal val KEY_CARD_TRANSITION_MOTION_BEZIER_X2 = floatPreferencesKey("card_transition_motion_bezier_x2")
    internal val KEY_CARD_TRANSITION_MOTION_BEZIER_Y2 = floatPreferencesKey("card_transition_motion_bezier_y2")
    internal val KEY_CARD_TRANSITION_MOTION_RETURN_BEZIER = stringPreferencesKey("card_transition_motion_return_bezier")
    internal val KEY_CARD_TRANSITION_MOTION_SPRING_ENABLED = booleanPreferencesKey("card_transition_motion_spring_enabled")
    internal val KEY_CARD_TRANSITION_MOTION_SPRING_DAMPING = floatPreferencesKey("card_transition_motion_spring_damping")
    internal val KEY_CARD_TRANSITION_MOTION_SPRING_STIFFNESS = floatPreferencesKey("card_transition_motion_spring_stiffness")
    internal val KEY_CARD_TRANSITION_MOTION_CUSTOM_DRAFT = stringPreferencesKey("card_transition_motion_custom_draft")
    internal val KEY_CARD_TRANSITION_MOTION_BLUR_RHYTHM = stringPreferencesKey("card_transition_motion_blur_rhythm")
    internal val KEY_CARD_TRANSITION_MOTION_LARGE_SCREEN_SCALING = booleanPreferencesKey("card_transition_motion_large_screen_scaling")
    internal val KEY_CARD_TRANSITION_SAVED_PRESETS = stringPreferencesKey("card_transition_saved_presets")
    internal val KEY_CARD_REMOVAL_DISSOLVE_ENABLED = booleanPreferencesKey("card_removal_dissolve_enabled")
    internal val KEY_CARD_REMOVAL_DISSOLVE_QUICK = booleanPreferencesKey("card_removal_dissolve_quick")
    // 实时画面转场：SDR 用 TextureView 一镜到底；HDR 仍 SurfaceView（不降画质），morph 走封面
    internal val KEY_LIVE_SURFACE_CARD_TRANSITION_ENABLED =
        booleanPreferencesKey("live_surface_card_transition_enabled")
    // 聊天区 SC 页面和全屏 SC 浮层分别设置，默认开启。
    private val KEY_LIVE_SUPER_CHAT_PANEL_ENABLED = booleanPreferencesKey("live_super_chat_panel_enabled")
    private val KEY_LIVE_SUPER_CHAT_FLASH_ENABLED =
        booleanPreferencesKey("live_super_chat_flash_enabled")
    private val KEY_LIVE_DANMAKU_ENABLED = booleanPreferencesKey("live_danmaku_enabled")
    private val KEY_BLOCK_LIVE_IMAGE_ONLY_DANMAKU =
        booleanPreferencesKey("live_block_image_only_danmaku")
    private val KEY_LIVE_AUTO_WEAR_MEDAL = booleanPreferencesKey("live_auto_wear_medal")
    internal val KEY_LIVE_AUTO_MINI_PLAYER_ENABLED = booleanPreferencesKey("live_auto_mini_player_enabled")
    private val KEY_LIVE_SUPER_CHAT_PERSISTENT =
        booleanPreferencesKey("live_super_chat_persistent")
    private val KEY_LIVE_SUPER_CHAT_MAX_WIDTH_DP =
        intPreferencesKey("live_super_chat_max_width_dp")
    private val KEY_LIVE_SUPER_CHAT_FLASH_OPACITY = floatPreferencesKey("live_super_chat_flash_opacity")
    private val KEY_LIVE_INTERACTION_WINDOW_ALPHA = floatPreferencesKey("live_interaction_window_alpha")
    private val KEY_LIVE_SUPER_CHAT_FLASH_SCALE = floatPreferencesKey("live_super_chat_flash_scale")
    private val KEY_LIVE_PORTRAIT_EXPAND_ENABLED =
        booleanPreferencesKey("live_portrait_expand_enabled")
    private val KEY_LIVE_KEYBOARD_CONTROLS_ENABLED =
        booleanPreferencesKey("live_keyboard_controls_enabled")
    internal val KEY_VIDEO_TRANSITION_REALTIME_BLUR_ENABLED =
        booleanPreferencesKey("video_transition_realtime_blur_enabled")
    //  [新增] 界面入场动画 master 开关(全 App 统一入场动效),默认开启
    internal val KEY_GLOBAL_DRAG_FEEDBACK_ENABLED = booleanPreferencesKey("global_drag_feedback_enabled")
    internal val KEY_EXTERNAL_DRAG_SHARE_ENABLED = booleanPreferencesKey("external_drag_share_enabled")
    internal val KEY_STATUS_PILL_ENABLED = booleanPreferencesKey("status_pill_enabled")
    internal val KEY_MODAL_SHEET_DEPTH_ENABLED = booleanPreferencesKey("modal_sheet_depth_enabled")
    internal val KEY_INTERACTIVE_IME_SCROLL_ENABLED = booleanPreferencesKey("interactive_ime_scroll_enabled")
    internal val KEY_SEEK_PREVIEW_PENDULUM_ENABLED = booleanPreferencesKey("seek_preview_pendulum_enabled")
    internal val KEY_COMMENT_SORT_BLUR_ENABLED = booleanPreferencesKey("comment_sort_blur_enabled")
    internal val KEY_UI_ENTRANCE_ANIMATION_ENABLED =
        booleanPreferencesKey("ui_entrance_animation_enabled")
    internal val KEY_FOLDABLE_UNFOLD_EFFECT_ENABLED =
        booleanPreferencesKey("foldable_unfold_effect_enabled")
    internal val KEY_FOLDABLE_UNFOLD_EFFECT_INTENSITY =
        stringPreferencesKey("foldable_unfold_effect_intensity")
    internal val KEY_FOLDABLE_UNFOLD_EFFECT_MODE =
        stringPreferencesKey("foldable_unfold_effect_mode")
    // [New] 运行时视觉降级守卫开关
    private val KEY_SMART_VISUAL_GUARD_ENABLED = booleanPreferencesKey("smart_visual_guard_enabled")
    // 新 key：旧 key 的 false 是「已下线」的产物，不应被迁移成「用户主动关闭」。
    private val KEY_RUNTIME_VISUAL_GUARD_ENABLED =
        booleanPreferencesKey("runtime_visual_guard_enabled")
    //  [新增] 视频卡片统计信息贴封面开关
    internal val KEY_COMPACT_VIDEO_STATS_ON_COVER = booleanPreferencesKey("compact_video_stats_on_cover")
    private val KEY_LOW_QUALITY_HOME_COVER_IN_DATA_SAVER =
        booleanPreferencesKey("low_quality_home_cover_in_data_saver")
    private val KEY_HOME_COVER_GLASS_BADGES_VISIBLE = booleanPreferencesKey("home_cover_glass_badges_visible")
    private val KEY_HOME_INFO_GLASS_BADGES_VISIBLE = booleanPreferencesKey("home_info_glass_badges_visible")
    private val KEY_HOME_CARD_BADGE_EFFECT_MODE = intPreferencesKey("home_card_badge_effect_mode")
    private val KEY_HOME_CARD_INFO_GLASS_MODE = intPreferencesKey("home_card_info_glass_mode")
    internal val KEY_HOME_WALLPAPER_URI = stringPreferencesKey("home_wallpaper_uri")
    internal val KEY_HOME_WALLPAPER_SCALE_MOBILE = floatPreferencesKey("home_wallpaper_scale_mobile")
    internal val KEY_HOME_WALLPAPER_OFFSET_X_MOBILE = floatPreferencesKey("home_wallpaper_offset_x_mobile")
    internal val KEY_HOME_WALLPAPER_OFFSET_Y_MOBILE = floatPreferencesKey("home_wallpaper_offset_y_mobile")
    internal val KEY_HOME_WALLPAPER_SCALE_TABLET = floatPreferencesKey("home_wallpaper_scale_tablet")
    internal val KEY_HOME_WALLPAPER_OFFSET_X_TABLET = floatPreferencesKey("home_wallpaper_offset_x_tablet")
    internal val KEY_HOME_WALLPAPER_OFFSET_Y_TABLET = floatPreferencesKey("home_wallpaper_offset_y_tablet")
    internal val KEY_HOME_WALLPAPER_DARK_URI = stringPreferencesKey("home_wallpaper_dark_uri")
    internal val KEY_HOME_WALLPAPER_DARK_SCALE_MOBILE = floatPreferencesKey("home_wallpaper_dark_scale_mobile")
    internal val KEY_HOME_WALLPAPER_DARK_OFFSET_X_MOBILE = floatPreferencesKey("home_wallpaper_dark_offset_x_mobile")
    internal val KEY_HOME_WALLPAPER_DARK_OFFSET_Y_MOBILE = floatPreferencesKey("home_wallpaper_dark_offset_y_mobile")
    internal val KEY_HOME_WALLPAPER_DARK_SCALE_TABLET = floatPreferencesKey("home_wallpaper_dark_scale_tablet")
    internal val KEY_HOME_WALLPAPER_DARK_OFFSET_X_TABLET = floatPreferencesKey("home_wallpaper_dark_offset_x_tablet")
    internal val KEY_HOME_WALLPAPER_DARK_OFFSET_Y_TABLET = floatPreferencesKey("home_wallpaper_dark_offset_y_tablet")
    internal val KEY_HOME_WALLPAPER_EFFECT_MODE = intPreferencesKey("home_wallpaper_effect_mode")
    internal val KEY_HOME_WALLPAPER_EFFECT_SCOPE = intPreferencesKey("home_wallpaper_effect_scope")
    internal val KEY_HOME_WALLPAPER_CUSTOM_BLUR_DP = floatPreferencesKey("home_wallpaper_custom_blur_dp")
    internal val KEY_HOME_WALLPAPER_DIM_PERCENT = intPreferencesKey("home_wallpaper_dim_percent")
    internal val KEY_HOME_UP_BADGES_VISIBLE = booleanPreferencesKey("home_up_badges_visible")
    internal val KEY_HOME_REFRESH_TIP_VISIBLE = booleanPreferencesKey("home_refresh_tip_visible")
    internal val KEY_REFRESH_LOCATOR_BUTTON_VISIBLE = booleanPreferencesKey("refresh_locator_button_visible")
    internal val KEY_REFRESH_LOCATOR_DURATION = intPreferencesKey("refresh_locator_duration_seconds")
    private val KEY_REFRESH_LOCATOR_POSITION_X = floatPreferencesKey("refresh_locator_position_x")
    private val KEY_REFRESH_LOCATOR_POSITION_Y = floatPreferencesKey("refresh_locator_position_y")
    internal val KEY_HOME_REFRESH_UNDO_VISIBLE = booleanPreferencesKey("home_refresh_undo_visible")
    internal val KEY_HOME_UP_AVATARS_VISIBLE = booleanPreferencesKey("home_up_avatars_visible")
    internal val KEY_HOME_PUBLISH_TIME_VISIBLE = booleanPreferencesKey("home_publish_time_visible")
    internal val KEY_FULL_VIDEO_CARD_CONTENT_VISIBLE =
        booleanPreferencesKey("full_video_card_content_visible")
    internal val KEY_VIDEO_CARD_LONG_PRESS_ACTION_ENABLED =
        booleanPreferencesKey("video_card_long_press_action_enabled")
    internal val KEY_VIDEO_CARD_OPEN_UP_SPACE = booleanPreferencesKey("video_card_open_up_space")
    private val KEY_HOME_CARD_DYNAMIC_TINT_ENABLED =
        booleanPreferencesKey("home_card_dynamic_tint_enabled")
    private val KEY_HOME_CARD_FIXED_BLUR_ENABLED =
        booleanPreferencesKey("home_card_fixed_blur_enabled")
    private val KEY_HOME_CARD_FROSTED_GLASS_ENABLED =
        booleanPreferencesKey("home_card_frosted_glass_enabled")
    internal val KEY_HOME_VIDEO_DURATION_BADGES_VISIBLE =
        booleanPreferencesKey("home_video_duration_badges_visible")
    internal val KEY_HOME_DURATION_STYLE = intPreferencesKey("home_duration_style")
    //  [合并] 崩溃追踪同意弹窗
    private val KEY_CRASH_TRACKING_CONSENT_SHOWN = booleanPreferencesKey("crash_tracking_consent_shown")
    internal val KEY_LIQUID_GLASS_MODE = intPreferencesKey("liquid_glass_mode")
    internal val KEY_LIQUID_GLASS_STRENGTH = floatPreferencesKey("liquid_glass_strength")
    // V2 stores the continuous material position; reads migrate the complete legacy selection
    // when this key is absent so upgrades preserve the user's clear/balanced/frosted intent.
    internal val KEY_LIQUID_GLASS_PROGRESS = floatPreferencesKey("liquid_glass_material_progress_v2")
    private val KEY_LIQUID_GLASS_PREVIEW_IMAGE_URI =
        stringPreferencesKey("liquid_glass_preview_image_uri")
    internal val KEY_LIQUID_GLASS_ADVANCED_PRESET =
        intPreferencesKey("liquid_glass_advanced_preset")
    internal val KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_RADIUS =
        floatPreferencesKey("liquid_glass_progressive_blur_radius")
    internal val KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_EXTENT =
        floatPreferencesKey("liquid_glass_progressive_blur_extent")
    internal val KEY_LIQUID_GLASS_PROGRESSIVE_BLUR_CURVE =
        floatPreferencesKey("liquid_glass_progressive_blur_curve")
    internal val KEY_LIQUID_GLASS_CONTENT_READABILITY =
        floatPreferencesKey("liquid_glass_content_readability")
    internal val KEY_LIQUID_GLASS_CHROMATIC_ABERRATION =
        floatPreferencesKey("liquid_glass_chromatic_aberration")
    internal val KEY_LIQUID_GLASS_FULL_EDGE_DRAG_DISPERSION =
        booleanPreferencesKey("liquid_glass_full_edge_drag_dispersion")
    internal val KEY_LIQUID_GLASS_CONTENT_DISTORTION =
        floatPreferencesKey("liquid_glass_content_distortion")
    internal val KEY_PROGRESSIVE_TOP_BLUR_ENABLED =
        booleanPreferencesKey("progressive_top_blur_enabled")
    internal val KEY_PROGRESSIVE_TOP_FADE_ENABLED =
        booleanPreferencesKey("progressive_top_fade_enabled")
    //  [新增] 底栏自定义 - 顺序和可见性
    internal val KEY_BOTTOM_BAR_ORDER = stringPreferencesKey("bottom_bar_order")  // 逗号分隔的项目顺序
    internal val KEY_BOTTOM_BAR_VISIBLE_TABS = stringPreferencesKey("bottom_bar_visible_tabs")  // 逗号分隔的可见项目
    internal val KEY_BOTTOM_BAR_ITEM_COLORS = stringPreferencesKey("bottom_bar_item_colors")  //  格式: HOME:0,DYNAMIC:1,...
    private const val DEFAULT_BOTTOM_BAR_ORDER = "HOME,DYNAMIC,HISTORY,LISTEN_VIDEO,PROFILE"
    private const val DEFAULT_BOTTOM_BAR_VISIBLE_TABS = "HOME,DYNAMIC,HISTORY,LISTEN_VIDEO,PROFILE"
    // 评论默认排序（2=最新,3=最热）
    internal val KEY_COMMENT_DEFAULT_SORT_MODE = intPreferencesKey("comment_default_sort_mode")
    internal val KEY_COMMENT_FRAUD_DETECTION_ENABLED =
        booleanPreferencesKey("comment_fraud_detection_enabled")
    private val KEY_AUTO_CACHE_CLEAR_INTERVAL = intPreferencesKey("auto_cache_clear_interval_days")
    private val KEY_AUTO_CACHE_CLEAR_THRESHOLD_GB = intPreferencesKey("auto_cache_clear_threshold_gb")
    internal val KEY_COMMENT_AVATAR_PUSH_ENABLED =
        booleanPreferencesKey("comment_avatar_push_enabled")
    internal val KEY_COMMENT_MEMBER_DECORATIONS_ENABLED =
        booleanPreferencesKey("comment_member_decorations_enabled")
    private val KEY_SUB_REPLY_PREVIEW_LIKES_ENABLED =
        booleanPreferencesKey("sub_reply_preview_likes_enabled")
    internal val KEY_COMMENT_IP_LOCATION_ENABLED = booleanPreferencesKey("comment_ip_location_enabled")
    internal val KEY_COMMENT_SEX_ENABLED = booleanPreferencesKey("comment_sex_enabled")
    internal val KEY_DETAILED_COMMENT_TIME_ENABLED =
        booleanPreferencesKey("detailed_comment_time_enabled")
    private val KEY_COMMENT_REPLY_PREVIEW_VISIBLE =
        booleanPreferencesKey("comment_reply_preview_visible")
    internal val KEY_COMMENT_HIDE_SEARCH_KEYWORDS =
        booleanPreferencesKey("comment_hide_search_keywords")
    internal val KEY_COMMENT_PICTURE_BADGE_ENABLED =
        booleanPreferencesKey("comment_picture_badge_enabled")

    /** 偏好的调用方作用域之外落盘专用；进程存续期即作用域生命期。 */
    internal val preferenceWriteScope =
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    private val KEY_SUB_REPLY_THREADED_ENABLED = booleanPreferencesKey("sub_reply_threaded_enabled")
    private val KEY_SUB_REPLY_LOADED_COUNT_ENABLED =
        booleanPreferencesKey("sub_reply_loaded_count_enabled")
    internal val KEY_IMAGE_PREVIEW_LONG_PRESS_SAVE_ENABLED =
        booleanPreferencesKey("image_preview_long_press_save_enabled")
    internal val KEY_IMAGE_PREVIEW_3D_PAGE_ENABLED =
        booleanPreferencesKey("image_preview_3d_page_enabled")
    //  [新增] 离开播放页后停止播放（优先于小窗/画中画模式）
    internal val KEY_STOP_PLAYBACK_ON_EXIT = booleanPreferencesKey("stop_playback_on_exit")
    internal val KEY_BACKGROUND_PLAYBACK_ENABLED = booleanPreferencesKey("background_playback_enabled")
    internal val KEY_SUPER_ISLAND_MEDIA_SHARE_ENABLED = booleanPreferencesKey("super_island_media_share_enabled")
    internal val KEY_AUDIO_FOCUS_ENABLED = booleanPreferencesKey("audio_focus_enabled")
    internal val KEY_AUDIO_MODE_AUTO_PIP_ENABLED = booleanPreferencesKey("audio_mode_auto_pip_enabled")
    internal val KEY_AUDIO_NOW_PLAYING_BAR_ENABLED = booleanPreferencesKey("audio_now_playing_bar_enabled")
    internal val KEY_AUDIO_NOW_PLAYING_BAR_DELETE_BUTTON = booleanPreferencesKey("audio_now_playing_bar_delete_button")
    private val KEY_AUDIO_NOW_PLAYING_BAR_IMMERSIVE_ENABLED =
        booleanPreferencesKey("audio_now_playing_bar_immersive_enabled")
    internal val KEY_AUDIO_NOW_PLAYING_BAR_OPENS_AUDIO_MODE =
        booleanPreferencesKey("audio_now_playing_bar_opens_audio_mode")
    internal val KEY_MUSIC_LYRICS_UI_STYLE = intPreferencesKey("music_lyrics_ui_style")
    internal val KEY_MUSIC_PLAYER_UI_STYLE = intPreferencesKey("music_player_ui_style")
    internal val KEY_VIDEO_AI_SUMMARY_ENTRY_ENABLED = booleanPreferencesKey("video_ai_summary_entry_enabled")
    internal val KEY_VIDEO_NOTE_ENABLED = booleanPreferencesKey("video_note_enabled")
    internal val KEY_VIDEO_NOTE_DEFAULT_COLLAPSED = booleanPreferencesKey("video_note_default_collapsed")
    internal val KEY_VIDEO_INFO_DEFAULT_EXPANDED = booleanPreferencesKey("video_info_default_expanded")
    internal val KEY_VIDEO_ARGUE_MSG_SHOWN = booleanPreferencesKey("video_argue_msg_shown")
    internal val KEY_VIDEO_TAG_SIZE_PRESET = intPreferencesKey("video_tag_size_preset")
    private val KEY_VIDEO_DETAIL_BGM_VISIBLE = booleanPreferencesKey("video_detail_bgm_visible")
    internal val KEY_VIDEO_DETAIL_CHROME_SCROLL_HIDE_ENABLED =
        booleanPreferencesKey("video_detail_chrome_scroll_hide_enabled")
    internal const val VIDEO_NOTE_CACHE_PREFS = "video_note_settings"
    internal const val CACHE_KEY_VIDEO_NOTE_ENABLED = "video_note_enabled"
    internal const val CACHE_KEY_VIDEO_NOTE_DEFAULT_COLLAPSED = "video_note_default_collapsed"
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
            fullEdgeDragDispersion = preferences[KEY_LIQUID_GLASS_FULL_EDGE_DRAG_DISPERSION],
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
            homeDrawerItemOrder = com.android.purebilibili.feature.home.components.parseHomeDrawerItemOrder(
                preferences[KEY_HOME_DRAWER_ITEM_ORDER]
            ).map { it.id },
            homeDrawerHiddenItems = com.android.purebilibili.feature.home.components.parseHomeDrawerHiddenItemIds(
                preferences[KEY_HOME_DRAWER_HIDDEN_ITEMS]
            ),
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
                    ?: CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL.value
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
                preferences[KEY_HOME_FEED_CARD_STYLE] ?: HomeFeedCardStyle.DEFAULT.value
            ),
            singleColumnCardStyle = SingleColumnCardStyle.fromValue(
                preferences[KEY_SINGLE_COLUMN_CARD_STYLE] ?: SingleColumnCardStyle.HORIZONTAL.value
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
            cardTransitionEnabled = preferences[KEY_CARD_TRANSITION_ENABLED] ?: DEFAULT_CARD_TRANSITION_ENABLED,
            cardTransitionMethod = CardTransitionMethod.fromStorageValue(preferences[KEY_CARD_TRANSITION_METHOD]),
            cardTransitionMotionConfig = readCardTransitionMotionConfig(preferences),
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
            homeWallpaperCustomBlurDp = sanitizeHomeWallpaperCustomBlurDp(
                preferences[KEY_HOME_WALLPAPER_CUSTOM_BLUR_DP] ?: UNSET_HOME_WALLPAPER_BLUR_DP
            ),
            homeWallpaperDimPercent = sanitizeHomeWallpaperDimPercent(
                preferences[KEY_HOME_WALLPAPER_DIM_PERCENT] ?: UNSET_HOME_WALLPAPER_DIM_PERCENT
            ),
            showHomeUpBadges = preferences[KEY_HOME_UP_BADGES_VISIBLE] ?: false,
            showHomeUpAvatars = preferences[KEY_HOME_UP_AVATARS_VISIBLE] ?: false,
            showHomePublishTime = preferences[KEY_HOME_PUBLISH_TIME_VISIBLE] ?: true,
            showFullVideoCardContent = preferences[KEY_FULL_VIDEO_CARD_CONTENT_VISIBLE] ?: false,
            videoCardLongPressActionEnabled = preferences[KEY_VIDEO_CARD_LONG_PRESS_ACTION_ENABLED] ?: true,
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
            volumeGestureMaxPercent = (preferences[KEY_VOLUME_GESTURE_MAX_PERCENT] ?: 100).coerceIn(10, 100),
            volumeGestureDarkCapEnabled = preferences[KEY_VOLUME_GESTURE_DARK_CAP_ENABLED] ?: false,
            volumeGestureDarkMaxPercent = (preferences[KEY_VOLUME_GESTURE_DARK_MAX_PERCENT] ?: 50).coerceIn(10, 100),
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
            longPressSpeedHintStyle = LongPressSpeedHintStyle.fromStorageValue(
                preferences[KEY_LONG_PRESS_SPEED_HINT_STYLE]
            ),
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
            videoPageStoryEnabled = preferences[KEY_VIDEO_PAGE_STORY] ?: true,
            directPortraitStoryEntry = isDirectPortraitEntryEnabled(preferences),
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
            portraitSwipeDownMinimizeEnabled = preferences[KEY_PORTRAIT_SWIPE_DOWN_MINIMIZE_ENABLED] ?: true,
            collectionSwipeSwitchEnabled = preferences[KEY_COLLECTION_SWIPE_SWITCH_ENABLED] ?: false,
            portraitSingleTapAction = PortraitSingleTapAction.fromStorageValue(
                preferences[KEY_PORTRAIT_SINGLE_TAP_ACTION]
            ),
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
                showPhoneTheaterButton = preferences[KEY_SHOW_PHONE_THEATER_BUTTON] ?: true,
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

    suspend fun setShowPhoneTheaterButton(context: Context, visible: Boolean) {
        context.settingsDataStore.edit { it[KEY_SHOW_PHONE_THEATER_BUTTON] = visible }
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
    internal val KEY_CLICK_TO_PLAY = booleanPreferencesKey("click_to_play")
    internal val KEY_RESUME_PLAYBACK_PROMPT_ENABLED = booleanPreferencesKey("resume_playback_prompt_enabled")
    internal val KEY_SPACE_PLAYED_VIDEO_LOCATE_PROMPT_ENABLED =
        booleanPreferencesKey("space_played_video_locate_prompt_enabled")
    internal const val RESUME_PROMPT_CACHE_PREFS = "resume_prompt_cache"
    internal const val CACHE_KEY_RESUME_PROMPT_ENABLED = "resume_prompt_enabled"
    private const val CACHE_KEY_RESUME_PROMPT_SHOWN = "resume_prompt_shown"
    private const val HI_RES_LONG_PRESS_HINT_CACHE_PREFS = "hi_res_long_press_hint_cache"
    private const val CACHE_KEY_HI_RES_LONG_PRESS_HINT_SHOWN = "hi_res_long_press_hint_shown"
    internal const val LONG_PRESS_SPEED_LOCK_CACHE_PREFS = "long_press_speed_lock_cache"
    internal const val CACHE_KEY_LONG_PRESS_SPEED_LOCK_ENABLED = "long_press_speed_lock_enabled"
    internal const val CACHE_KEY_LONG_PRESS_SPEED_LOCK_FEEDBACK_ENABLED =
        "long_press_speed_lock_feedback_enabled"
    private const val CACHE_KEY_LONG_PRESS_SPEED_LOCK_HINT_SHOWN = "long_press_speed_lock_hint_shown"
    private const val CACHE_KEY_LONG_PRESS_SPEED_SLIDE_HINT_SHOWN = "long_press_speed_slide_hint_shown"
    private const val CACHE_KEY_LONG_PRESS_SPEED_HINT_CLOSE_ENABLED =
        "long_press_speed_hint_close_enabled"
    internal const val CACHE_KEY_LONG_PRESS_SPEED_HINT_HIDDEN = "long_press_speed_hint_hidden"
    internal const val CACHE_KEY_LONG_PRESS_SPEED_HINT_STYLE = "long_press_speed_hint_style"
    private const val CACHE_KEY_LONG_PRESS_SPEED_HINT_SCALE = "long_press_speed_hint_scale"
    private const val CACHE_KEY_LONG_PRESS_SPEED_HINT_ALPHA = "long_press_speed_hint_alpha"
    internal const val VIDEO_PAGE_STATUS_BAR_CACHE_PREFS = "video_page_status_bar_cache"
    internal const val CACHE_KEY_HIDE_VIDEO_PAGE_STATUS_BAR = "hide_video_page_status_bar"
    internal const val PORTRAIT_INTERACTION_CACHE_PREFS = "portrait_interaction_cache"
    internal const val CACHE_KEY_PORTRAIT_SINGLE_TAP_ACTION = "portrait_single_tap_action"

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
    internal val KEY_RESILIENT_VIDEO_BUFFER = booleanPreferencesKey("resilient_video_buffer")
    internal const val CACHE_KEY_RESILIENT_VIDEO_BUFFER = "resilient_video_buffer"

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

    internal val KEY_WEAK_NETWORK_DEGRADE_PROMPT_ENABLED =
        booleanPreferencesKey("weak_network_degrade_prompt_enabled")

    fun getWeakNetworkDegradePromptEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { it[KEY_WEAK_NETWORK_DEGRADE_PROMPT_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setWeakNetworkDegradePromptEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_WEAK_NETWORK_DEGRADE_PROMPT_ENABLED] = enabled
        }
        if (enabled) {
            RuntimeStateStore.clearWeakNetworkPromptCooldowns(context)
        }
    }

    internal fun getWeakNetworkAdaptiveLearningState(
        context: Context,
    ): Flow<com.android.purebilibili.feature.video.ui.overlay.WeakNetworkAdaptiveState> =
        RuntimeStateStore.getWeakNetworkAdaptiveLearningState(context)

    internal suspend fun recordWeakNetworkPromptOutcome(
        context: Context,
        bucket: com.android.purebilibili.feature.video.ui.overlay.WeakNetworkBucket,
        outcome: com.android.purebilibili.feature.video.ui.overlay.WeakNetworkPromptOutcome,
        nowEpochMs: Long = System.currentTimeMillis(),
    ) = RuntimeStateStore.recordWeakNetworkPromptOutcome(context, bucket, outcome, nowEpochMs)

    suspend fun resetWeakNetworkPromptLearning(context: Context) =
        RuntimeStateStore.resetWeakNetworkPromptLearning(context)

    internal val KEY_EXTERNAL_PLAYLIST_AUTO_CONTINUE =
        booleanPreferencesKey("external_playlist_auto_continue")
    internal const val CACHE_KEY_EXTERNAL_PLAYLIST_AUTO_CONTINUE = "external_playlist_auto_continue"
    internal val KEY_SPACE_COLLECTION_CONTINUE_TO_UPLOADS =
        booleanPreferencesKey("space_collection_continue_to_uploads")
    internal const val CACHE_KEY_SPACE_COLLECTION_CONTINUE_TO_UPLOADS =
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
                syncPlaybackCompletionCache(context, behavior)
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

    internal fun syncPlaybackCompletionCache(context: Context, behavior: PlaybackCompletionBehavior) {
        rememberPlaybackCompletionBehavior(behavior)
        healPlaybackCompletionSharedPreferences(context, behavior)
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
            appLineHeightPreset = AppLineHeightPreset.fromValue(
                preferences[KEY_APP_LINE_HEIGHT_PRESET] ?: AppLineHeightPreset.STANDARD.value
            ),
            appReadingFontSizePreset = AppReadingFontSizePreset.fromValue(
                preferences[KEY_APP_READING_FONT_SIZE_PRESET] ?: AppReadingFontSizePreset.FOLLOW_APP.value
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
        val prefs = context.getSharedPreferences("theme_cache", Context.MODE_PRIVATE)
        val cachedThemeModeRaw = if (prefs.contains("theme_mode")) {
            prefs.getInt("theme_mode", AppThemeMode.FOLLOW_SYSTEM.value)
        } else {
            null
        }
        val cachedDarkThemeStyleRaw = if (prefs.contains("dark_theme_style")) {
            prefs.getInt("dark_theme_style", DarkThemeStyle.DEFAULT.value)
        } else {
            null
        }
        return AppThemeSettings(
            themeMode = resolveThemeModePreference(cachedThemeModeRaw ?: AppThemeMode.FOLLOW_SYSTEM.value),
            darkThemeSchedule = getCachedDarkThemeSchedule(context),
            darkThemeStyle = resolveDarkThemeStylePreference(
                darkThemeStyleValue = cachedDarkThemeStyleRaw,
                legacyThemeModeValue = cachedThemeModeRaw,
            ),
            appLanguage = getAppLanguageSync(context),
            appIconStyle = resolveAppIconStylePreference(prefs.getString("app_icon_style", null)),
            appListItemStyle = resolveAppListItemStylePreference(prefs.getString("app_list_item_style", null)),
            settingsIconGlyphs = SettingsIconGlyphs.fromStorageValue(
                prefs.getString(KEY_SETTINGS_ICON_GLYPHS.name, null),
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

    suspend fun setThemeMode(context: Context, mode: AppThemeMode, disableSchedule: Boolean = false) {
        var resolvedDarkThemeStyle = DarkThemeStyle.DEFAULT
        var darkScheduleEnabled = false
        val success = editSettingsAndCommitPrefs(
            context, "theme_cache",
            editSettings = {
                // 设置页手选模式与取消定时一次提交，保留用户配置的起止时间。
                if (disableSchedule) this[KEY_DARK_SCHEDULE_ENABLED] = false
                darkScheduleEnabled = this[KEY_DARK_SCHEDULE_ENABLED] == true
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
                if (disableSchedule) putBoolean("dark_theme_schedule_enabled", false)
                putInt("theme_mode", mode.value)
                putInt("dark_theme_style", resolvedDarkThemeStyle.value)
            }
        )
        com.android.purebilibili.core.util.Logger.d("SettingsManager", " Theme mode saved: ${mode.value} (${mode.label}), success=$success")
        
        // 定时深色模式生效时由定时策略统一接管 AppCompatDelegate，避免瞬时切来切去。
        if (!darkScheduleEnabled) {
            val nightMode = when (mode) {
                AppThemeMode.FOLLOW_SYSTEM -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                AppThemeMode.LIGHT -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
                AppThemeMode.DARK -> androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
            }
            androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(nightMode)
        }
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
            updateThemePresentation(preferences, uiStyle, liquidGlassEnabled)
        }
    }

    internal fun themePresentationKeys() = listOf(KEY_THEME_SELECTION, KEY_UI_PRESET, KEY_ANDROID_NATIVE_VARIANT)

    internal fun glassAndBlurKeys() = listOf(
        KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED, KEY_BOTTOM_BAR_BLUR_ENABLED,
        KEY_HEADER_BLUR_ENABLED, KEY_HOME_HEADER_BLUR_MODE, KEY_PROGRESSIVE_TOP_BLUR_ENABLED,
    )

    internal fun updateThemePresentation(
        preferences: MutablePreferences,
        uiStyle: AppUiStyle,
        liquidGlassEnabled: Boolean,
    ) {
        val wasEnabled = preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED] ?: false
        val enabled = liquidGlassEnabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
        preferences[KEY_THEME_SELECTION] = uiStyle.name
        preferences.remove(KEY_UI_PRESET)
        preferences.remove(KEY_ANDROID_NATIVE_VARIANT)
        if (enabled && wasEnabled) return
        updateLiquidGlassEnabled(preferences, enabled)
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
        context.settingsDataStore.data
            .map(::readWallpaperPaletteOverrides)
            .distinctUntilChanged()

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

    fun getAppLineHeightPreset(context: Context): Flow<AppLineHeightPreset> = context.settingsDataStore.data
        .map { preferences ->
            AppLineHeightPreset.fromValue(
                preferences[KEY_APP_LINE_HEIGHT_PRESET] ?: AppLineHeightPreset.STANDARD.value
            )
        }.distinctUntilChanged()

    suspend fun setAppLineHeightPreset(context: Context, preset: AppLineHeightPreset) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_LINE_HEIGHT_PRESET] = preset.value
        }
    }

    fun getAppReadingFontSizePreset(context: Context): Flow<AppReadingFontSizePreset> = context.settingsDataStore.data
        .map { preferences ->
            AppReadingFontSizePreset.fromValue(
                preferences[KEY_APP_READING_FONT_SIZE_PRESET] ?: AppReadingFontSizePreset.FOLLOW_APP.value
            )
        }.distinctUntilChanged()

    suspend fun setAppReadingFontSizePreset(context: Context, preset: AppReadingFontSizePreset) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_READING_FONT_SIZE_PRESET] = preset.value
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

    fun getOfficialVibrationTrackEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_OFFICIAL_VIBRATION_TRACK_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setOfficialVibrationTrackEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_OFFICIAL_VIBRATION_TRACK_ENABLED] = value
        }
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

    fun getVolumeGestureMaxPercent(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> (preferences[KEY_VOLUME_GESTURE_MAX_PERCENT] ?: 100).coerceIn(10, 100) }
        .distinctUntilChanged()

    suspend fun setVolumeGestureMaxPercent(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VOLUME_GESTURE_MAX_PERCENT] = value.coerceIn(10, 100)
        }
    }

    fun getVolumeGestureDarkCapEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_VOLUME_GESTURE_DARK_CAP_ENABLED] ?: false }
        .distinctUntilChanged()

    suspend fun setVolumeGestureDarkCapEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VOLUME_GESTURE_DARK_CAP_ENABLED] = value
        }
    }

    fun getVolumeGestureDarkMaxPercent(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences -> (preferences[KEY_VOLUME_GESTURE_DARK_MAX_PERCENT] ?: 50).coerceIn(10, 100) }
        .distinctUntilChanged()

    suspend fun setVolumeGestureDarkMaxPercent(context: Context, value: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VOLUME_GESTURE_DARK_MAX_PERCENT] = value.coerceIn(10, 100)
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

    suspend fun setLongPressSpeedSlideHintShown(context: Context, shown: Boolean) {
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(CACHE_KEY_LONG_PRESS_SPEED_SLIDE_HINT_SHOWN, shown)
            .apply()
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LONG_PRESS_SPEED_SLIDE_HINT_SHOWN] = shown
        }
    }

    fun getLongPressSpeedSlideHintShownSync(context: Context): Boolean {
        return context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_LONG_PRESS_SPEED_SLIDE_HINT_SHOWN, false)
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

    fun getLongPressSpeedHintStyle(context: Context): Flow<LongPressSpeedHintStyle> =
        context.settingsDataStore.data
            .map { preferences ->
                LongPressSpeedHintStyle.fromStorageValue(preferences[KEY_LONG_PRESS_SPEED_HINT_STYLE])
            }.distinctUntilChanged()

    suspend fun setLongPressSpeedHintStyle(context: Context, style: LongPressSpeedHintStyle) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LONG_PRESS_SPEED_HINT_STYLE] = style.storageValue
        }
        context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(CACHE_KEY_LONG_PRESS_SPEED_HINT_STYLE, style.storageValue)
            .apply()
    }

    fun getLongPressSpeedHintStyleSync(context: Context): LongPressSpeedHintStyle =
        LongPressSpeedHintStyle.fromStorageValue(
            context.getSharedPreferences(LONG_PRESS_SPEED_LOCK_CACHE_PREFS, Context.MODE_PRIVATE)
                .getString(CACHE_KEY_LONG_PRESS_SPEED_HINT_STYLE, null)
        )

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
                preferences[KEY_HOME_FEED_CARD_STYLE] ?: HomeFeedCardStyle.DEFAULT.value
            )
        }.distinctUntilChanged()

    suspend fun setHomeFeedCardStyle(context: Context, style: HomeFeedCardStyle) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_FEED_CARD_STYLE] = style.value
        }
    }

    suspend fun setSingleColumnCardStyle(context: Context, style: SingleColumnCardStyle) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SINGLE_COLUMN_CARD_STYLE] = style.value
        }
    }

    fun getCommonListHeaderCollapseMode(context: Context): Flow<CommonListHeaderCollapseMode> =
        context.settingsDataStore.data.map { preferences ->
            CommonListHeaderCollapseMode.fromValue(
                preferences[KEY_COMMON_LIST_HEADER_COLLAPSE_MODE]
                    ?: CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL.value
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

    // 卡片展开过渡默认开启，已保存的用户选择保持优先。
    fun getCardTransitionEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_CARD_TRANSITION_ENABLED] ?: DEFAULT_CARD_TRANSITION_ENABLED }.distinctUntilChanged()

    suspend fun setCardTransitionEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_CARD_TRANSITION_ENABLED] = value }
    }

    fun getCardTransitionMethod(context: Context): Flow<CardTransitionMethod> = context.settingsDataStore.data
        .map { CardTransitionMethod.fromStorageValue(it[KEY_CARD_TRANSITION_METHOD]) }
        .distinctUntilChanged()

    suspend fun setCardTransitionMethod(context: Context, method: CardTransitionMethod) {
        context.settingsDataStore.edit { it[KEY_CARD_TRANSITION_METHOD] = method.storageValue }
    }

    internal fun readCardTransitionMotionConfig(preferences: Preferences): CardTransitionMotionConfig {
        val preset = CardTransitionMotionPreset.fromStorageValue(preferences[KEY_CARD_TRANSITION_MOTION_PRESET])
        val blurRhythm = CardTransitionBlurRhythm.fromStorageValue(preferences[KEY_CARD_TRANSITION_MOTION_BLUR_RHYTHM])
        val largeScreenScaling = preferences[KEY_CARD_TRANSITION_MOTION_LARGE_SCREEN_SCALING] ?: true
        if (preset != CardTransitionMotionPreset.CUSTOM) {
            return CardTransitionMotionConfig.forPreset(preset).copy(
                blurRhythm = blurRhythm,
                largeScreenDurationScalingEnabled = largeScreenScaling,
            ).normalized()
        }
        val defaults = CardTransitionMotionConfig.Standard
        return CardTransitionMotionConfig(
            preset = CardTransitionMotionPreset.CUSTOM,
            curve = CardTransitionCurve.fromStorageValue(preferences[KEY_CARD_TRANSITION_MOTION_CURVE]),
            durationMillis = preferences[KEY_CARD_TRANSITION_MOTION_DURATION_MS] ?: defaults.durationMillis,
            returnDurationRatio = preferences[KEY_CARD_TRANSITION_MOTION_RETURN_RATIO] ?: defaults.returnDurationRatio,
            bezierX1 = preferences[KEY_CARD_TRANSITION_MOTION_BEZIER_X1] ?: defaults.bezierX1,
            bezierY1 = preferences[KEY_CARD_TRANSITION_MOTION_BEZIER_Y1] ?: defaults.bezierY1,
            bezierX2 = preferences[KEY_CARD_TRANSITION_MOTION_BEZIER_X2] ?: defaults.bezierX2,
            bezierY2 = preferences[KEY_CARD_TRANSITION_MOTION_BEZIER_Y2] ?: defaults.bezierY2,
            returnBezier = preferences[KEY_CARD_TRANSITION_MOTION_RETURN_BEZIER]?.let(CardBezier::parse),
            springEnabled = preferences[KEY_CARD_TRANSITION_MOTION_SPRING_ENABLED] ?: defaults.springEnabled,
            springDamping = preferences[KEY_CARD_TRANSITION_MOTION_SPRING_DAMPING] ?: defaults.springDamping,
            springStiffness = preferences[KEY_CARD_TRANSITION_MOTION_SPRING_STIFFNESS] ?: defaults.springStiffness,
            blurRhythm = blurRhythm,
            largeScreenDurationScalingEnabled = largeScreenScaling,
        ).normalized()
    }

    fun getCardTransitionMotionConfig(context: Context): Flow<CardTransitionMotionConfig> = context.settingsDataStore.data
        .map(::readCardTransitionMotionConfig)
        .distinctUntilChanged()

    internal fun readCardTransitionCustomDraft(preferences: Preferences): CardTransitionMotionConfig? =
        preferences[KEY_CARD_TRANSITION_MOTION_CUSTOM_DRAFT]
            ?.let(CardTransitionPresetCodec::decodeSharePayload)
            ?.config
            ?.normalized()
            ?.takeIf { it.preset == CardTransitionMotionPreset.CUSTOM }

    fun getCardTransitionCustomDraft(context: Context): Flow<CardTransitionMotionConfig?> =
        context.settingsDataStore.data
            .map(::readCardTransitionCustomDraft)
            .distinctUntilChanged()

    suspend fun setCardTransitionMotionConfig(context: Context, config: CardTransitionMotionConfig) {
        val safe = config.normalized()
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_CARD_TRANSITION_MOTION_PRESET] = safe.preset.storageValue
            preferences[KEY_CARD_TRANSITION_MOTION_CURVE] = safe.curve.storageValue
            preferences[KEY_CARD_TRANSITION_MOTION_DURATION_MS] = safe.durationMillis
            preferences[KEY_CARD_TRANSITION_MOTION_RETURN_RATIO] = safe.returnDurationRatio
            preferences[KEY_CARD_TRANSITION_MOTION_BEZIER_X1] = safe.bezierX1
            preferences[KEY_CARD_TRANSITION_MOTION_BEZIER_Y1] = safe.bezierY1
            preferences[KEY_CARD_TRANSITION_MOTION_BEZIER_X2] = safe.bezierX2
            preferences[KEY_CARD_TRANSITION_MOTION_BEZIER_Y2] = safe.bezierY2
            preferences[KEY_CARD_TRANSITION_MOTION_RETURN_BEZIER] = safe.returnBezier?.css().orEmpty()
            preferences[KEY_CARD_TRANSITION_MOTION_SPRING_ENABLED] = safe.springEnabled
            preferences[KEY_CARD_TRANSITION_MOTION_SPRING_DAMPING] = safe.springDamping
            preferences[KEY_CARD_TRANSITION_MOTION_SPRING_STIFFNESS] = safe.springStiffness
            preferences[KEY_CARD_TRANSITION_MOTION_BLUR_RHYTHM] = safe.blurRhythm.storageValue
            preferences[KEY_CARD_TRANSITION_MOTION_LARGE_SCREEN_SCALING] = safe.largeScreenDurationScalingEnabled
            if (safe.preset == CardTransitionMotionPreset.CUSTOM) {
                preferences[KEY_CARD_TRANSITION_MOTION_CUSTOM_DRAFT] =
                    CardTransitionPresetCodec.encodeSharePayload("draft", safe)
            }
        }
    }

    suspend fun setCardTransitionCustomDraft(context: Context, config: CardTransitionMotionConfig) {
        val safe = config.normalized()
        if (safe.preset != CardTransitionMotionPreset.CUSTOM) return
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_CARD_TRANSITION_MOTION_CUSTOM_DRAFT] =
                CardTransitionPresetCodec.encodeSharePayload("draft", safe)
        }
    }

    fun getSavedCardTransitionPresets(context: Context): Flow<List<SavedCardTransitionPreset>> =
        context.settingsDataStore.data
            .map { preferences ->
                CardTransitionPresetCodec.decodeSavedList(preferences[KEY_CARD_TRANSITION_SAVED_PRESETS])
            }
            .distinctUntilChanged()

    enum class CardPresetWrite { SAVED, NAME_CONFLICT, FULL }

    suspend fun saveCardTransitionPreset(context: Context, preset: SavedCardTransitionPreset): CardPresetWrite {
        val safeName = CardTransitionPresetCodec.sanitizeName(preset.name)
        if (safeName.isEmpty()) return CardPresetWrite.NAME_CONFLICT
        var result = CardPresetWrite.SAVED
        val normalized = preset.copy(
            id = preset.id.ifBlank { java.util.UUID.randomUUID().toString() },
            name = safeName,
            config = preset.config.normalized(),
        )
        context.settingsDataStore.edit { preferences ->
            val current = CardTransitionPresetCodec.decodeSavedList(preferences[KEY_CARD_TRANSITION_SAVED_PRESETS])
            val others = current.filterNot { it.id == normalized.id }
            result = when {
                others.any { it.name == normalized.name } -> CardPresetWrite.NAME_CONFLICT
                others.size >= CardTransitionPresetCodec.MAX_SAVED_PRESETS -> CardPresetWrite.FULL
                else -> {
                    preferences[KEY_CARD_TRANSITION_SAVED_PRESETS] =
                        CardTransitionPresetCodec.encodeSavedList(listOf(normalized) + others)
                    CardPresetWrite.SAVED
                }
            }
        }
        return result
    }

    suspend fun deleteCardTransitionPreset(context: Context, presetId: String) {
        context.settingsDataStore.edit { preferences ->
            val current = CardTransitionPresetCodec.decodeSavedList(preferences[KEY_CARD_TRANSITION_SAVED_PRESETS])
            val updated = current.filterNot { it.id == presetId }
            preferences[KEY_CARD_TRANSITION_SAVED_PRESETS] = CardTransitionPresetCodec.encodeSavedList(updated)
        }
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

    fun getBlockLiveImageOnlyDanmaku(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_BLOCK_LIVE_IMAGE_ONLY_DANMAKU] ?: false }
            .distinctUntilChanged()

    suspend fun setBlockLiveImageOnlyDanmaku(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_BLOCK_LIVE_IMAGE_ONLY_DANMAKU] = value
        }
    }

    private fun liveDanmakuBlockLevelKey(mid: Long) = intPreferencesKey("live_danmaku_block_level_$mid")
    private fun liveDanmakuBlockRankKey(mid: Long) = booleanPreferencesKey("live_danmaku_block_rank_$mid")
    private fun liveDanmakuBlockVerifyKey(mid: Long) = booleanPreferencesKey("live_danmaku_block_verify_$mid")

    internal fun getLiveDanmakuBlockLevel(context: Context, mid: Long): Flow<Int?> {
        val key = liveDanmakuBlockLevelKey(mid)
        return context.settingsDataStore.data
            .map { it[key] }
            .catch { if (it is IOException) emit(null) else throw it }
    }

    internal suspend fun setLiveDanmakuBlockLevel(context: Context, mid: Long, level: Int) {
        context.settingsDataStore.edit { it[liveDanmakuBlockLevelKey(mid)] = level.coerceIn(0, 60) }
    }

    internal fun getLiveDanmakuBlockRank(context: Context, mid: Long): Flow<Boolean?> {
        val key = liveDanmakuBlockRankKey(mid)
        return context.settingsDataStore.data
            .map { it[key] }
            .catch { if (it is IOException) emit(null) else throw it }
    }

    internal suspend fun setLiveDanmakuBlockRank(context: Context, mid: Long, enabled: Boolean) {
        context.settingsDataStore.edit { it[liveDanmakuBlockRankKey(mid)] = enabled }
    }

    internal fun getLiveDanmakuBlockVerify(context: Context, mid: Long): Flow<Boolean?> {
        val key = liveDanmakuBlockVerifyKey(mid)
        return context.settingsDataStore.data
            .map { it[key] }
            .catch { if (it is IOException) emit(null) else throw it }
    }

    internal suspend fun setLiveDanmakuBlockVerify(context: Context, mid: Long, enabled: Boolean) {
        context.settingsDataStore.edit { it[liveDanmakuBlockVerifyKey(mid)] = enabled }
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

    fun getLiveInteractionWindowAlpha(context: Context): Flow<Float> =
        context.settingsDataStore.data.map {
            (it[KEY_LIVE_INTERACTION_WINDOW_ALPHA] ?: 0.95f).coerceIn(0.35f, 1f)
        }.distinctUntilChanged()

    suspend fun setLiveInteractionWindowAlpha(context: Context, alpha: Float) {
        context.settingsDataStore.edit {
            it[KEY_LIVE_INTERACTION_WINDOW_ALPHA] = alpha.coerceIn(0.35f, 1f)
        }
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

    fun getCommentSortBlurEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_COMMENT_SORT_BLUR_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setCommentSortBlurEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences -> preferences[KEY_COMMENT_SORT_BLUR_ENABLED] = value }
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
        RuntimeStateStore.getFoldableLearnedHingeProfile(context)

    internal suspend fun saveFoldableLearnedHingeProfile(
        context: Context,
        profile: com.android.purebilibili.core.ui.foldable.FoldableLearnedHingeProfile,
    ) = RuntimeStateStore.saveFoldableLearnedHingeProfile(context, profile)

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
                darkUri = preferences[KEY_HOME_WALLPAPER_DARK_URI].orEmpty(),
                darkMobileTransform = sanitizeWallpaperTransform(WallpaperTransform(
                    scale = preferences[KEY_HOME_WALLPAPER_DARK_SCALE_MOBILE] ?: 1f,
                    offsetX = preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_X_MOBILE] ?: 0f,
                    offsetY = preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_Y_MOBILE] ?: 0f,
                )),
                darkTabletTransform = sanitizeWallpaperTransform(WallpaperTransform(
                    scale = preferences[KEY_HOME_WALLPAPER_DARK_SCALE_TABLET] ?: 1f,
                    offsetX = preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_X_TABLET] ?: 0f,
                    offsetY = preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_Y_TABLET] ?: 0f,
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

    suspend fun setHomeWallpaperDarkSelection(
        context: Context,
        darkUri: String,
        mobileTransform: WallpaperTransform,
        tabletTransform: WallpaperTransform,
        enableOriginalIfOff: Boolean = false,
    ) {
        val mobile = sanitizeWallpaperTransform(mobileTransform)
        val tablet = sanitizeWallpaperTransform(tabletTransform)
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_WALLPAPER_DARK_URI] = darkUri
            val effectMode = preferences[KEY_HOME_WALLPAPER_EFFECT_MODE] ?: HomeWallpaperEffectMode.OFF.value
            if (enableOriginalIfOff && effectMode == HomeWallpaperEffectMode.OFF.value) {
                preferences[KEY_HOME_WALLPAPER_EFFECT_MODE] = HomeWallpaperEffectMode.ORIGINAL.value
            }
            preferences[KEY_HOME_WALLPAPER_DARK_SCALE_MOBILE] = mobile.scale
            preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_X_MOBILE] = mobile.offsetX
            preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_Y_MOBILE] = mobile.offsetY
            preferences[KEY_HOME_WALLPAPER_DARK_SCALE_TABLET] = tablet.scale
            preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_X_TABLET] = tablet.offsetX
            preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_Y_TABLET] = tablet.offsetY
        }
    }

    suspend fun clearHomeWallpaperDarkSelection(context: Context) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_WALLPAPER_DARK_URI] = ""
            preferences[KEY_HOME_WALLPAPER_DARK_SCALE_MOBILE] = 1f
            preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_X_MOBILE] = 0f
            preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_Y_MOBILE] = 0f
            preferences[KEY_HOME_WALLPAPER_DARK_SCALE_TABLET] = 1f
            preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_X_TABLET] = 0f
            preferences[KEY_HOME_WALLPAPER_DARK_OFFSET_Y_TABLET] = 0f
        }
    }

    fun getHomeWallpaperEffectMode(context: Context): Flow<HomeWallpaperEffectMode> = context.settingsDataStore.data
        .map { preferences ->
            HomeWallpaperEffectMode.fromValue(
                preferences[KEY_HOME_WALLPAPER_EFFECT_MODE] ?: HomeWallpaperEffectMode.OFF.value
            )
        }.distinctUntilChanged()

    suspend fun setHomeWallpaperEffectMode(
        context: Context,
        mode: HomeWallpaperEffectMode,
        resetCustomSliders: Boolean = false,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_WALLPAPER_EFFECT_MODE] = mode.value
            if (resetCustomSliders) {
                preferences[KEY_HOME_WALLPAPER_CUSTOM_BLUR_DP] = UNSET_HOME_WALLPAPER_BLUR_DP
                preferences[KEY_HOME_WALLPAPER_DIM_PERCENT] = UNSET_HOME_WALLPAPER_DIM_PERCENT
            }
        }
    }

    fun getHomeWallpaperCustomBlurDp(context: Context): Flow<Float> = context.settingsDataStore.data
        .map { preferences ->
            sanitizeHomeWallpaperCustomBlurDp(
                preferences[KEY_HOME_WALLPAPER_CUSTOM_BLUR_DP] ?: UNSET_HOME_WALLPAPER_BLUR_DP
            )
        }.distinctUntilChanged()

    suspend fun setHomeWallpaperCustomBlurDp(context: Context, blurDp: Float) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_WALLPAPER_CUSTOM_BLUR_DP] = sanitizeHomeWallpaperCustomBlurDp(blurDp)
        }
    }

    fun getHomeWallpaperDimPercent(context: Context): Flow<Int> = context.settingsDataStore.data
        .map { preferences ->
            sanitizeHomeWallpaperDimPercent(
                preferences[KEY_HOME_WALLPAPER_DIM_PERCENT] ?: UNSET_HOME_WALLPAPER_DIM_PERCENT
            )
        }.distinctUntilChanged()

    suspend fun setHomeWallpaperDimPercent(context: Context, dimPercent: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_WALLPAPER_DIM_PERCENT] = sanitizeHomeWallpaperDimPercent(dimPercent)
        }
    }

    suspend fun resetHomeWallpaperCustomAdjustments(context: Context) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_WALLPAPER_CUSTOM_BLUR_DP] = UNSET_HOME_WALLPAPER_BLUR_DP
            preferences[KEY_HOME_WALLPAPER_DIM_PERCENT] = UNSET_HOME_WALLPAPER_DIM_PERCENT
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
        .map { preferences -> preferences[KEY_VIDEO_CARD_LONG_PRESS_ACTION_ENABLED] ?: true }.distinctUntilChanged()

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
        if (!(isAppIconDarkOverrideEnabledSync(context) && isSystemNightMode(context))) {
            com.android.purebilibili.core.notification.syncMultiProcessAppIconKey(context, normalizedKey)
        }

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
        com.android.purebilibili.core.notification.syncMultiProcessAppIconKey(
            context,
            getEffectiveAppIconSync(context),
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
        .distinctUntilChanged()

    suspend fun setSearchSuggestionsEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SEARCH_SUGGESTIONS_ENABLED] = value
        }
    }

    fun getSearchDiscoverSectionEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map(::resolveSearchDiscoverSectionEnabled)
        .distinctUntilChanged()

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

    fun getHomeDrawerItemOrder(context: Context): Flow<List<String>> = context.settingsDataStore.data
        .map { preferences ->
            com.android.purebilibili.feature.home.components.parseHomeDrawerItemOrder(
                preferences[KEY_HOME_DRAWER_ITEM_ORDER]
            ).map { it.id }
        }.distinctUntilChanged()

    suspend fun setHomeDrawerItemOrder(context: Context, order: List<String>) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_DRAWER_ITEM_ORDER] =
                com.android.purebilibili.feature.home.components.serializeHomeDrawerItemOrderIds(order)
        }
    }

    fun getHomeDrawerHiddenItems(context: Context): Flow<Set<String>> = context.settingsDataStore.data
        .map { preferences ->
            com.android.purebilibili.feature.home.components.parseHomeDrawerHiddenItemIds(
                preferences[KEY_HOME_DRAWER_HIDDEN_ITEMS]
            )
        }.distinctUntilChanged()

    suspend fun setHomeDrawerMenuConfig(
        context: Context,
        order: List<String>,
        hidden: Set<String>,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HOME_DRAWER_ITEM_ORDER] =
                com.android.purebilibili.feature.home.components.serializeHomeDrawerItemOrderIds(order)
            preferences[KEY_HOME_DRAWER_HIDDEN_ITEMS] =
                com.android.purebilibili.feature.home.components.serializeHomeDrawerHiddenItemIds(hidden)
        }
    }

    suspend fun resetHomeDrawerItemOrder(context: Context) {
        context.settingsDataStore.edit { preferences ->
            preferences.remove(KEY_HOME_DRAWER_ITEM_ORDER)
            preferences.remove(KEY_HOME_DRAWER_HIDDEN_ITEMS)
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

    fun getLiveFavoriteTags(context: Context, accountMid: Long? = null): Flow<List<LiveFavoriteTagEntry>> {
        val key = liveFavoriteTagsKey(accountMid)
        return context.settingsDataStore.data
            .map { prefs -> prefs[key].orEmpty() }
            .distinctUntilChanged()
            .map { raw ->
                if (raw.isBlank()) {
                    emptyList()
                } else {
                    runCatching { Json.decodeFromString<List<LiveFavoriteTagEntry>>(raw) }.getOrDefault(emptyList())
                }
            }
            .distinctUntilChanged()
    }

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

    internal val KEY_LIQUID_GLASS_STYLE = intPreferencesKey("liquid_glass_style")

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
        .distinctUntilChanged()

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
                    ?: false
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
            updateLiquidGlassEnabled(preferences, value)
        }
    }

    internal fun updateLiquidGlassEnabled(preferences: MutablePreferences, value: Boolean) {
        preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED] = value
        if (value) {
            preferences[KEY_BOTTOM_BAR_BLUR_ENABLED] = false
            preferences[KEY_HEADER_BLUR_ENABLED] = false
            preferences[KEY_HOME_HEADER_BLUR_MODE] = HomeHeaderBlurMode.ALWAYS_OFF.value
            if (preferences[KEY_BOTTOM_BAR_FLOATING] != true) {
                preferences[KEY_BOTTOM_BAR_FLOATING] = true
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
                fullEdgeDragDispersion = preferences[KEY_LIQUID_GLASS_FULL_EDGE_DRAG_DISPERSION],
            )
        }.distinctUntilChanged()

    suspend fun setLiquidGlassAdvancedSettings(
        context: Context,
        settings: LiquidGlassAdvancedSettings,
        presetProgress: Float? = null,
        preserveFullEdgeDragDispersion: Boolean = false,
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
            if (!preserveFullEdgeDragDispersion) {
                preferences[KEY_LIQUID_GLASS_FULL_EDGE_DRAG_DISPERSION] =
                    settings.fullEdgeDragDispersion
            }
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
    
    // ==========  弹幕设置（委托 DanmakuSettingsStore） ==========
    // v4: restore navigation icon cross-scale as the default without resetting other visual choices.
    private const val HOME_VISUAL_DEFAULTS_VERSION = 4
    private val KEY_HOME_VISUAL_DEFAULTS_VERSION = intPreferencesKey("home_visual_defaults_version")

    internal fun updateDanmakuFontScalePreferences( preferences: MutablePreferences, value: Float, scope: DanmakuSettingsScope, ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.updateDanmakuFontScalePreferences(preferences, value, scope)
    internal fun mapDanmakuSettingsFromPreferences( preferences: Preferences, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): DanmakuSettings =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.mapDanmakuSettingsFromPreferences(preferences, scope)
    fun getDanmakuSettings( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<DanmakuSettings> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuSettings(context, scope)
    fun getDanmakuEnabled( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuEnabled(context, scope)
    suspend fun setDanmakuEnabled( context: Context, value: Boolean, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuEnabled(context, value, scope)
    fun getDanmakuOpacity( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Float> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuOpacity(context, scope)
    suspend fun setDanmakuOpacity( context: Context, value: Float, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuOpacity(context, value, scope)
    internal fun saveDanmakuOpacity(context: Context, value: Float, scope: DanmakuSettingsScope) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.saveDanmakuOpacity(context, value, scope)
    fun getDanmakuFontScale( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Float> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuFontScale(context, scope)
    suspend fun setDanmakuFontScale( context: Context, value: Float, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuFontScale(context, value, scope)
    fun getDanmakuSpeed( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Float> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuSpeed(context, scope)
    suspend fun setDanmakuSpeed( context: Context, value: Float, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuSpeed(context, value, scope)
    fun getDanmakuArea( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Float> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuArea(context, scope)
    suspend fun setDanmakuArea( context: Context, value: Float, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuArea(context, value, scope)
    suspend fun setPortraitDanmakuDisplayAreaMode( context: Context, value: PortraitDanmakuDisplayAreaMode ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setPortraitDanmakuDisplayAreaMode(context, value)
    fun getDanmakuFontWeight( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Int> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuFontWeight(context, scope)
    suspend fun setDanmakuFontWeight( context: Context, value: Int, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuFontWeight(context, value, scope)
    fun getDanmakuStrokeWidth( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Float> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuStrokeWidth(context, scope)
    suspend fun setDanmakuStrokeWidth( context: Context, value: Float, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuStrokeWidth(context, value, scope)
    fun getDanmakuTextColor( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Int> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuTextColor(context, scope)
    suspend fun setDanmakuTextColor( context: Context, value: Int, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuTextColor(context, value, scope)
    fun getDanmakuLineHeight( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Float> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuLineHeight(context, scope)
    suspend fun setDanmakuLineHeight( context: Context, value: Float, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuLineHeight(context, value, scope)
    fun getDanmakuScrollDurationSeconds( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Float> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuScrollDurationSeconds(context, scope)
    suspend fun setDanmakuScrollDurationSeconds( context: Context, value: Float, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuScrollDurationSeconds(context, value, scope)
    fun getDanmakuStaticDurationSeconds( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Float> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuStaticDurationSeconds(context, scope)
    suspend fun setDanmakuStaticDurationSeconds( context: Context, value: Float, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuStaticDurationSeconds(context, value, scope)
    fun getDanmakuScrollFixedVelocity( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuScrollFixedVelocity(context, scope)
    suspend fun setDanmakuScrollFixedVelocity( context: Context, value: Boolean, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuScrollFixedVelocity(context, value, scope)
    fun getDanmakuStaticToScroll( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuStaticToScroll(context, scope)
    suspend fun setDanmakuStaticToScroll( context: Context, value: Boolean, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuStaticToScroll(context, value, scope)
    fun getDanmakuMassiveMode( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuMassiveMode(context, scope)
    suspend fun setDanmakuMassiveMode( context: Context, value: Boolean, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuMassiveMode(context, value, scope)
    fun getDanmakuAllowScroll( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuAllowScroll(context, scope)
    suspend fun setDanmakuAllowScroll( context: Context, value: Boolean, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuAllowScroll(context, value, scope)
    fun getDanmakuWeightFilterLevel(context: Context): Flow<Int> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuWeightFilterLevel(context)
    suspend fun setDanmakuWeightFilterLevel(context: Context, value: Int) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuWeightFilterLevel(context, value)
    fun getDanmakuAllowTop( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuAllowTop(context, scope)
    suspend fun setDanmakuAllowTop( context: Context, value: Boolean, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuAllowTop(context, value, scope)
    fun getDanmakuAllowBottom( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuAllowBottom(context, scope)
    suspend fun setDanmakuAllowBottom( context: Context, value: Boolean, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuAllowBottom(context, value, scope)
    fun getDanmakuAllowColorful( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuAllowColorful(context, scope)
    suspend fun setDanmakuAllowColorful( context: Context, value: Boolean, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuAllowColorful(context, value, scope)
    fun getDanmakuAllowSpecial( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuAllowSpecial(context, scope)
    suspend fun setDanmakuAllowSpecial( context: Context, value: Boolean, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuAllowSpecial(context, value, scope)
    fun getDanmakuTapInteractionEnabled(context: Context): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuTapInteractionEnabled(context)
    suspend fun setDanmakuTapInteractionEnabled(context: Context, enabled: Boolean) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuTapInteractionEnabled(context, enabled)
    fun getDanmakuHideInteractiveCommands(context: Context): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuHideInteractiveCommands(context)
    suspend fun setDanmakuHideInteractiveCommands(context: Context, value: Boolean) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuHideInteractiveCommands(context, value)
    fun getDanmakuBlockAttentionCommands(context: Context): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuBlockAttentionCommands(context)
    suspend fun setDanmakuBlockAttentionCommands(context: Context, value: Boolean) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuBlockAttentionCommands(context, value)
    fun getDanmakuSmartOcclusion(context: Context): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuSmartOcclusion(context)
    suspend fun setDanmakuSmartOcclusion( context: Context, value: Boolean ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuSmartOcclusion(context, value)
    fun getDanmakuFullscreenPanelWidthMode(context: Context): Flow<DanmakuPanelWidthMode> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuFullscreenPanelWidthMode(context)
    suspend fun setDanmakuFullscreenPanelWidthMode( context: Context, value: DanmakuPanelWidthMode ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuFullscreenPanelWidthMode(context, value)
    fun getDanmakuBlockRulesRaw( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<String> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuBlockRulesRaw(context, scope)
    fun getDanmakuBlockRules( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<List<String>> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuBlockRules(context, scope)
    suspend fun setDanmakuBlockRulesRaw( context: Context, value: String, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuBlockRulesRaw(context, value, scope)
    fun getDanmakuSendColor(context: Context): Flow<Int> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuSendColor(context)
    suspend fun setDanmakuSendColor(context: Context, value: Int) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuSendColor(context, value)
    fun getDanmakuSendMode(context: Context): Flow<Int> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuSendMode(context)
    suspend fun setDanmakuSendMode(context: Context, value: Int) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuSendMode(context, value)
    fun getDanmakuSendFontSize(context: Context): Flow<Int> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuSendFontSize(context)
    suspend fun setDanmakuSendFontSize(context: Context, value: Int) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuSendFontSize(context, value)
    fun getDanmakuMergeDuplicates( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Boolean> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuMergeDuplicates(context, scope)
    suspend fun setDanmakuMergeDuplicates( context: Context, value: Boolean, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuMergeDuplicates(context, value, scope)
    fun getDanmakuDuplicateMergeWindowMs( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Int> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuDuplicateMergeWindowMs(context, scope)
    suspend fun setDanmakuDuplicateMergeWindowMs( context: Context, value: Int, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuDuplicateMergeWindowMs(context, value, scope)
    fun getDanmakuDuplicateMergeCountThreshold( context: Context, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ): Flow<Int> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuDuplicateMergeCountThreshold(context, scope)
    suspend fun setDanmakuDuplicateMergeCountThreshold( context: Context, value: Int, scope: DanmakuSettingsScope = DanmakuSettingsScope.PORTRAIT ) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuDuplicateMergeCountThreshold(context, value, scope)
    internal fun removeLegacyDanmakuCloudSyncPreference( preferences: MutablePreferences ): Boolean =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.removeLegacyDanmakuCloudSyncPreference(preferences)
    suspend fun forceDanmakuDefaults(context: Context) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.forceDanmakuDefaults(context)


    /**
     * 启动时一次性迁移首页视觉默认值（仅在版本未迁移时覆盖）。
     * 目标：默认开启底栏悬浮、导航图标交叉缩放、顶/底液态玻璃、顶部模糊，
     * 并覆盖底栏项目，确保“推荐”（HOME）恢复为第一项。版本标记写入后不再重复覆盖。
     */
    suspend fun ensureHomeVisualDefaults(context: Context) {
        if ((context.settingsDataStore.data.first()[KEY_HOME_VISUAL_DEFAULTS_VERSION] ?: 0) >= HOME_VISUAL_DEFAULTS_VERSION) {
            return
        }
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
    
    internal val KEY_FEED_API_TYPE = intPreferencesKey("feed_api_type")
    internal val KEY_FEED_SOURCES = stringPreferencesKey("feed_sources")
    internal val KEY_INCREMENTAL_TIMELINE_REFRESH = booleanPreferencesKey("incremental_timeline_refresh")
    internal val KEY_HOME_REFRESH_COUNT = intPreferencesKey("home_refresh_count")
    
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
    internal val KEY_DOUBLE_TAP_LIKE = booleanPreferencesKey("exp_double_tap_like")
    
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
    
    internal val KEY_PORTRAIT_FULLSCREEN_ENABLED = booleanPreferencesKey("portrait_fullscreen_enabled")
    internal val KEY_VIDEO_PAGE_STORY = booleanPreferencesKey("video_page_story_enabled")
    internal val KEY_AUTO_PORTRAIT_FULLSCREEN = booleanPreferencesKey("auto_portrait_fullscreen")
    private val KEY_LAUNCH_TO_PORTRAIT_FEED_ON_STARTUP = booleanPreferencesKey("launch_to_portrait_feed_on_startup")
    private val KEY_PORTRAIT_ONLY_VERTICAL_RECOMMENDATIONS =
        booleanPreferencesKey("portrait_only_vertical_recommendations")
    @Volatile
    private var cachedPortraitOnlyVerticalRecommendations: Boolean? = null
    private const val PORTRAIT_STARTUP_CACHE_PREFS = "portrait_startup_cache"
    private const val CACHE_KEY_LAUNCH_TO_PORTRAIT_FEED = "enabled"
    internal val KEY_VERTICAL_VIDEO_RATIO = floatPreferencesKey("vertical_video_ratio")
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
    fun getVideoPageStoryEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { it[KEY_VIDEO_PAGE_STORY] ?: true }.distinctUntilChanged()

    suspend fun setVideoPageStoryEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_VIDEO_PAGE_STORY] = enabled }
    }

    private fun isDirectPortraitEntryEnabled(preferences: Preferences): Boolean =
        preferences[KEY_VIDEO_PAGE_STORY] != false && preferences[KEY_AUTO_PORTRAIT_FULLSCREEN] == true

    fun getAutoPortraitFullscreen(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map(::isDirectPortraitEntryEnabled).distinctUntilChanged()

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
    
    internal val KEY_AUTO_ROTATE_ENABLED = booleanPreferencesKey("auto_rotate_enabled")
    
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
    
    internal val KEY_WIFI_QUALITY = intPreferencesKey("wifi_default_quality")

    internal val KEY_MOBILE_QUALITY = intPreferencesKey("mobile_default_quality")
    //  [New] Video Codec & Audio Quality
    internal val KEY_VIDEO_CODEC = stringPreferencesKey("video_codec_preference")
    internal val KEY_VIDEO_SECOND_CODEC = stringPreferencesKey("video_second_codec_preference")
    internal val KEY_AUDIO_QUALITY = intPreferencesKey("audio_quality_preference")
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
    internal val KEY_AUTO_HIGHEST_QUALITY = booleanPreferencesKey("auto_highest_quality")
    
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
        RuntimeStateStore.getLastAutoCacheClearAt(context)

    suspend fun setLastAutoCacheClearAt(context: Context, timestamp: Long) =
        RuntimeStateStore.setLastAutoCacheClearAt(context, timestamp)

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
        val commentPictureBadgeEnabled: Boolean = true,
    )

    val DEFAULT_INITIAL_APP_THEME_CONFIG = com.android.purebilibili.core.ui.AppThemeConfig(
        blurIntensity = BlurIntensity.THIN,
        headerBlurEnabled = false,
        bottomBarBlurEnabled = false,
        progressiveTopBlurEnabled = false,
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
        liquidGlassEnabled = false,
        playerGlassEnabled = false,
        popupGlassEnabled = false,
        nowPlayingGlassEnabled = false,
        liquidControlsUseThemeColor = false,
        liquidSwitchThumbMode = com.android.purebilibili.core.ui.LiquidSwitchThumbMode.THEME,
        skeletonBreathingEnabled = false,
    )

    @Volatile
    private var lastAppThemeConfig: com.android.purebilibili.core.ui.AppThemeConfig = DEFAULT_INITIAL_APP_THEME_CONFIG

    /** 供新启动的独立窗口（如 VideoActivity）在首帧复用主进程已有主题快照，零磁盘 I/O 且避免首帧样式闪跳。 */
    fun getInitialAppThemeConfig(): com.android.purebilibili.core.ui.AppThemeConfig = lastAppThemeConfig

    /** 单次映射主宿主全部视觉/交互运行时配置，避免 Activity 根部挂载十余个独立 DataStore 订阅。 */
    fun getAppThemeConfig(context: Context): Flow<com.android.purebilibili.core.ui.AppThemeConfig> =
        context.settingsDataStore.data
            .map { preferences ->
                val liquidGlassMasterEnabled = preferences[KEY_ANDROID_NATIVE_LIQUID_GLASS_ENABLED] ?: false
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
                    skeletonBreathingEnabled = preferences[SkeletonSettingsStore.breathingKey] ?: false,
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
        val chapterBarPosition: ChapterBarPosition = ChapterBarPosition.BOTTOM,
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
        context.settingsDataStore.data.map(::mapPlayerOverlaySettings).distinctUntilChanged()

    internal fun mapPlayerOverlaySettings(preferences: Preferences): PlayerOverlaySettings =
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
            chapterBarPosition = ChapterBarPosition.fromValue(
                preferences[KEY_CHAPTER_BAR_POSITION] ?: ChapterBarPosition.BOTTOM.value
            ),
            bottomProgressBehavior = BottomProgressBehavior.fromValue(
                preferences[KEY_BOTTOM_PROGRESS_BEHAVIOR] ?: BottomProgressBehavior.ALWAYS_HIDE.value
            ),
            playerControlVisibility = PlayerControlVisibilitySettings(
                showCastButton = preferences[KEY_SHOW_PLAYER_CAST_BUTTON] ?: true,
                showFollowButton = preferences[KEY_SHOW_VIDEO_FOLLOW_BUTTON] ?: true,
                showPhoneTheaterButton = preferences[KEY_SHOW_PHONE_THEATER_BUTTON] ?: true,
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

    data class PortraitPlayerSettings(
        val longPressSpeed: Float = DEFAULT_LONG_PRESS_SPEED,
        val longPressSpeedHintCloseEnabled: Boolean = false,
        val longPressSpeedHintHidden: Boolean = false,
        val longPressSpeedHintStyle: LongPressSpeedHintStyle = LongPressSpeedHintStyle.RING,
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
                    longPressSpeedHintStyle = LongPressSpeedHintStyle.fromStorageValue(
                        preferences[KEY_LONG_PRESS_SPEED_HINT_STYLE]
                    ),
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
                    commentPictureBadgeEnabled = preferences[KEY_COMMENT_PICTURE_BADGE_ENABLED] ?: true,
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

    fun getCommentPictureBadgeEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_COMMENT_PICTURE_BADGE_ENABLED] ?: true }
            .distinctUntilChanged()

    suspend fun setCommentPictureBadgeEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COMMENT_PICTURE_BADGE_ENABLED] = enabled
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
    
    internal val KEY_SPONSOR_BLOCK_ENABLED = booleanPreferencesKey("sponsor_block_enabled")
    internal val KEY_SPONSOR_BLOCK_AUTO_SKIP = booleanPreferencesKey("sponsor_block_auto_skip")
    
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

    internal fun telemetryPreferences(preferences: Preferences): TelemetryPreferences =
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
    
    enum class LinkPreviewScope(val value: Int) {
        ALL_PUBLIC(0),
        BILIBILI_ONLY(1);

        companion object {
            fun fromValue(value: Int?): LinkPreviewScope =
                entries.firstOrNull { it.value == value } ?: ALL_PUBLIC
        }
    }

    enum class LinkPreviewLoadMode(val value: Int) {
        AUTO(0),
        WIFI_ONLY(1),
        MANUAL(2);

        companion object {
            fun fromValue(value: Int?): LinkPreviewLoadMode =
                entries.firstOrNull { it.value == value } ?: AUTO
        }
    }

    private val KEY_LINK_PREVIEW_ENABLED = booleanPreferencesKey("link_preview_enabled")
    private val KEY_LINK_PREVIEW_SCOPE = intPreferencesKey("link_preview_scope")
    private val KEY_LINK_PREVIEW_LOAD_MODE = intPreferencesKey("link_preview_load_mode")
    private val KEY_SEARCH_AUTOCOMPLETE_ENABLED = booleanPreferencesKey("search_autocomplete_enabled")

    fun getLinkPreviewEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { it[KEY_LINK_PREVIEW_ENABLED] ?: true }
        .distinctUntilChanged()

    suspend fun setLinkPreviewEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_LINK_PREVIEW_ENABLED] = enabled }
    }

    internal fun resolveLinkPreviewScope(preferences: Preferences): LinkPreviewScope =
        LinkPreviewScope.fromValue(preferences[KEY_LINK_PREVIEW_SCOPE])

    fun getLinkPreviewScope(context: Context): Flow<LinkPreviewScope> = context.settingsDataStore.data
        .map(::resolveLinkPreviewScope)
        .distinctUntilChanged()

    suspend fun setLinkPreviewScope(context: Context, scope: LinkPreviewScope) {
        context.settingsDataStore.edit { it[KEY_LINK_PREVIEW_SCOPE] = scope.value }
    }

    internal fun resolveLinkPreviewLoadMode(preferences: Preferences): LinkPreviewLoadMode =
        LinkPreviewLoadMode.fromValue(preferences[KEY_LINK_PREVIEW_LOAD_MODE])

    fun getLinkPreviewLoadMode(context: Context): Flow<LinkPreviewLoadMode> = context.settingsDataStore.data
        .map(::resolveLinkPreviewLoadMode)
        .distinctUntilChanged()

    suspend fun setLinkPreviewLoadMode(context: Context, mode: LinkPreviewLoadMode) {
        context.settingsDataStore.edit { it[KEY_LINK_PREVIEW_LOAD_MODE] = mode.value }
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
    internal val KEY_SEARCH_HISTORY_RECORDING_ENABLED = booleanPreferencesKey("search_history_recording_enabled")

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
    
    internal val KEY_MINI_PLAYER_MODE = intPreferencesKey("mini_player_mode")
    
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
    private fun resolvePlaybackExitPreferences(preferences: Preferences): ResolvedPlaybackExitPreferences =
        resolveStoredPlaybackExitPreferences(
            rawMiniPlayerMode = preferences[KEY_MINI_PLAYER_MODE],
            rawStopPlaybackOnExit = preferences[KEY_STOP_PLAYBACK_ON_EXIT],
            rawBackgroundPlaybackEnabled = preferences[KEY_BACKGROUND_PLAYBACK_ENABLED],
        )

    private fun resolvePlaybackExitPreferencesSync(context: Context): ResolvedPlaybackExitPreferences {
        val prefs = context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
        return resolveStoredPlaybackExitPreferences(
            rawMiniPlayerMode = if (prefs.contains("mode")) prefs.getInt("mode", MiniPlayerMode.OFF.value) else null,
            rawStopPlaybackOnExit = if (prefs.contains("stop_playback_on_exit")) prefs.getBoolean("stop_playback_on_exit", true) else null,
            rawBackgroundPlaybackEnabled = if (prefs.contains("background_playback_enabled")) prefs.getBoolean("background_playback_enabled", false) else null,
        )
    }

    internal fun mapPlaybackPreferencesSettings(preferences: Preferences): PlaybackPreferencesSettings {
        val exitPreferences = resolvePlaybackExitPreferences(preferences)
        return PlaybackPreferencesSettings(
            miniPlayerMode = exitPreferences.miniPlayerMode,
            stopPlaybackOnExit = exitPreferences.stopPlaybackOnExit,
            backgroundPlaybackEnabled = exitPreferences.backgroundPlaybackEnabled,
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
            listenVideoAutoResume = preferences[KEY_LISTEN_VIDEO_AUTO_RESUME] ?: false,
            listenVideoHiddenSectionsRaw = preferences[KEY_LISTEN_VIDEO_HIDDEN_SECTIONS].orEmpty(),
            listenVideoDefaultSectionRaw = preferences[KEY_LISTEN_VIDEO_DEFAULT_SECTION].orEmpty(),
            wifiQuality = preferences[KEY_WIFI_QUALITY] ?: 80,
            mobileQuality = preferences[KEY_MOBILE_QUALITY] ?: 64,
            autoHighestQualityEnabled = preferences[KEY_AUTO_HIGHEST_QUALITY] ?: false,
            videoCodecPreference = preferences[KEY_VIDEO_CODEC] ?: "hev1",
            videoSecondCodecPreference = preferences[KEY_VIDEO_SECOND_CODEC] ?: "avc1",
            dataSaverMode = DataSaverMode.fromValue(preferences[KEY_DATA_SAVER_MODE] ?: DataSaverMode.OFF.value),
            playbackMediaCacheLimitPreset = PlaybackMediaCacheLimitPreset.fromLimitMb(
                preferences[KEY_PLAYBACK_MEDIA_CACHE_LIMIT_MB] ?: PlaybackMediaCacheLimitPreset.DEFAULT_LIMIT_MB
            ),
            playbackBandwidthLimitPreset = PlaybackBandwidthLimitPreset.fromValue(
                preferences[KEY_PLAYBACK_BANDWIDTH_LIMIT_PRESET] ?: PlaybackBandwidthLimitPreset.OFF.value
            ),
            playbackBandwidthLimitScope = PlaybackBandwidthLimitScope.fromValue(
                preferences[KEY_PLAYBACK_BANDWIDTH_LIMIT_SCOPE] ?: PlaybackBandwidthLimitScope.FOLLOW_DATA_SAVER.value
            ),
            defaultAudioQuality = preferences[com.android.purebilibili.core.store.player.defaultAudioQualityPreferenceKey] ?: com.android.purebilibili.core.store.player.DEFAULT_AUDIO_QUALITY_FOLLOW_LAST,
            superIslandMediaShareEnabled = preferences[KEY_SUPER_ISLAND_MEDIA_SHARE_ENABLED] ?: true,
        )
    }

    internal fun getPlaybackPreferencesSettings(context: Context): Flow<PlaybackPreferencesSettings> =
        context.settingsDataStore.data
            .map(::mapPlaybackPreferencesSettings)
            .distinctUntilChanged()
            .onEach { settings ->
                // 保留独立开关读取路径的缓存同步行为，供播放服务同步查询；仅在值变化时落盘。
                val prefs = context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
                val enabled = settings.audioNowPlayingBarEnabled
                val needsSync =
                    prefs.getBoolean("audio_now_playing_bar_enabled", !enabled) != enabled ||
                        !prefs.contains("stop_playback_on_exit") ||
                        prefs.getBoolean("stop_playback_on_exit", !settings.stopPlaybackOnExit) != settings.stopPlaybackOnExit ||
                        !prefs.contains("background_playback_enabled") ||
                        prefs.getBoolean("background_playback_enabled", !settings.backgroundPlaybackEnabled) != settings.backgroundPlaybackEnabled ||
                        !prefs.contains("mode") ||
                        prefs.getInt("mode", -1) != settings.miniPlayerMode.value
                if (needsSync) {
                    prefs.edit()
                        .putBoolean("audio_now_playing_bar_enabled", enabled)
                        .putBoolean("stop_playback_on_exit", settings.stopPlaybackOnExit)
                        .putBoolean("background_playback_enabled", settings.backgroundPlaybackEnabled)
                        .putInt("mode", settings.miniPlayerMode.value)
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
     * - true: 离开播放页立即停止，不进入小窗/画中画/后台播放（默认）
     * - false: 按后台播放模式执行
     */
    fun getStopPlaybackOnExit(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> resolvePlaybackExitPreferences(preferences).stopPlaybackOnExit }
        .distinctUntilChanged()

    suspend fun setStopPlaybackOnExit(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_STOP_PLAYBACK_ON_EXIT] = value
        }
        // 同步到 SharedPreferences，供 MiniPlayerManager 同步读取
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE)
            .edit().putBoolean("stop_playback_on_exit", value).apply()
    }

    fun getStopPlaybackOnExitSync(context: Context): Boolean {
        return resolvePlaybackExitPreferencesSync(context).stopPlaybackOnExit
    }

    fun getBackgroundPlaybackEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> resolvePlaybackExitPreferences(preferences).backgroundPlaybackEnabled }
        .distinctUntilChanged()

    fun effectiveBackgroundPlayback(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            resolvePlaybackExitPreferences(preferences).backgroundPlaybackEnabled
        }
        .distinctUntilChanged()

    suspend fun setBackgroundPlaybackEnabled(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_BACKGROUND_PLAYBACK_ENABLED] = value
        }
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE).edit()
            .putBoolean("background_playback_enabled", value)
            .apply()
    }

    internal suspend fun setPlaybackExitScenarios(
        context: Context,
        stopPlaybackOnExit: Boolean,
        backgroundPlaybackEnabled: Boolean,
        miniPlayerMode: MiniPlayerMode,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_STOP_PLAYBACK_ON_EXIT] = stopPlaybackOnExit
            preferences[KEY_BACKGROUND_PLAYBACK_ENABLED] = backgroundPlaybackEnabled
            preferences[KEY_MINI_PLAYER_MODE] = miniPlayerMode.value
        }
        context.getSharedPreferences("mini_player", Context.MODE_PRIVATE).edit()
            .putBoolean("stop_playback_on_exit", stopPlaybackOnExit)
            .putBoolean("background_playback_enabled", backgroundPlaybackEnabled)
            .putInt("mode", miniPlayerMode.value)
            .apply()
    }

    fun getBackgroundPlaybackEnabledSync(context: Context): Boolean {
        return resolvePlaybackExitPreferencesSync(context).backgroundPlaybackEnabled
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

    internal fun observeSleepTimerFadeConfig(
        context: Context,
    ): Flow<com.android.purebilibili.feature.audio.player.SleepTimerFadeConfig> =
        combine(
            getSleepTimerFadeOutEnabled(context),
            getSleepTimerFadeDurationSec(context),
        ) { enabled, durationSec ->
            com.android.purebilibili.feature.audio.player.SleepTimerFadeConfig(
                fadeEnabled = enabled,
                fadeDurationSec = durationSec,
            )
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

    /** 首页深夜睡眠提醒配置。 */
    fun getSleepReminderConfig(context: Context): Flow<com.android.purebilibili.feature.home.SleepReminderConfig> =
        context.settingsDataStore.data.map { preferences ->
            com.android.purebilibili.feature.home.SleepReminderConfig(
                enabled = preferences[KEY_SLEEP_REMINDER_ENABLED] ?: false,
                bedtimeMinutesOfDay = preferences[KEY_SLEEP_REMINDER_BEDTIME_MINUTES] ?: -1,
                dismissedNightKey = preferences[KEY_SLEEP_REMINDER_DISMISSED_NIGHT].orEmpty(),
            )
        }.distinctUntilChanged()

    suspend fun setSleepReminderEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SLEEP_REMINDER_ENABLED] = enabled
        }
    }

    suspend fun setSleepReminderBedtimeMinutes(context: Context, minutesOfDay: Int) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SLEEP_REMINDER_BEDTIME_MINUTES] = minutesOfDay
        }
    }

    suspend fun dismissSleepReminderForNight(context: Context, nightKey: String) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_SLEEP_REMINDER_DISMISSED_NIGHT] = nightKey
        }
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

    fun getListenVideoAutoResume(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_LISTEN_VIDEO_AUTO_RESUME] ?: false
        }.distinctUntilChanged()

    suspend fun setListenVideoAutoResume(context: Context, value: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LISTEN_VIDEO_AUTO_RESUME] = value
        }
    }

    fun getListenVideoHiddenSectionsRaw(context: Context): Flow<String> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_LISTEN_VIDEO_HIDDEN_SECTIONS].orEmpty()
        }.distinctUntilChanged()

    fun getListenVideoDefaultSectionRaw(context: Context): Flow<String> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_LISTEN_VIDEO_DEFAULT_SECTION].orEmpty()
        }.distinctUntilChanged()

    suspend fun updateListenVideoSectionPreferences(
        context: Context,
        hiddenSectionsRaw: String,
        defaultSectionRaw: String,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_LISTEN_VIDEO_HIDDEN_SECTIONS] = hiddenSectionsRaw
            preferences[KEY_LISTEN_VIDEO_DEFAULT_SECTION] = defaultSectionRaw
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
     * - LYRICS_ONLY: 纯歌词页（隐藏唱片/封面，上半区专注歌名与大面积歌词，保留底部播放控制）
     */
    enum class MusicPlayerUiStyle(val value: Int, private val defaultLabel: String) {
        ALBUM(0, "专辑封面"),
        PODCAST(1, "播客随听"),
        LYRICS_ONLY(2, "纯歌词页");
    val label: String
        get() = when (this) {
            ALBUM -> R.string.pm_aud_album_art
            PODCAST -> R.string.pb_enum_music_ui_podcast
            LYRICS_ONLY -> R.string.pb_enum_music_ui_lyrics_only
        }.let { localizedString(it, defaultLabel) }

    fun next(): MusicPlayerUiStyle = when (this) {
            ALBUM -> PODCAST
            PODCAST -> LYRICS_ONLY
            LYRICS_ONLY -> ALBUM
        }

        companion object {
            fun fromValue(value: Int): MusicPlayerUiStyle = when (value) {
                1 -> PODCAST
                2 -> LYRICS_ONLY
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

    internal fun shouldEnablePipNoDanmakuToggle(mode: MiniPlayerMode): Boolean {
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
            preferences[KEY_VIDEO_DETAIL_CHROME_SCROLL_HIDE_ENABLED] ?: true
        }.distinctUntilChanged()

    suspend fun setVideoDetailChromeScrollHideEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_VIDEO_DETAIL_CHROME_SCROLL_HIDE_ENABLED] = enabled
        }
    }

    // ==========  底栏显示模式 ==========
    
    internal val KEY_BOTTOM_BAR_VISIBILITY_MODE = intPreferencesKey("bottom_bar_visibility_mode")
    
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
    private val KEY_COLLECTION_DETAIL_GRID_COMPACT =
        intPreferencesKey("collection_detail_grid_column_count_compact")
    private val KEY_COLLECTION_DETAIL_GRID_WIDE_PORTRAIT =
        intPreferencesKey("collection_detail_grid_column_count_wide_portrait")
    private val KEY_COLLECTION_DETAIL_GRID_WIDE_LANDSCAPE =
        intPreferencesKey("collection_detail_grid_column_count_wide_landscape")
    private val KEY_COLLECTION_ARCHIVE_ORDERS = stringPreferencesKey("collection_archive_orders")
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

    @Volatile
    private var lastCollectionDetailGridColumnMemory: CollectionDetailGridColumnMemory? = null

    internal fun peekCollectionDetailGridColumnMemory(): CollectionDetailGridColumnMemory =
        lastCollectionDetailGridColumnMemory ?: CollectionDetailGridColumnMemory()

    internal fun getCollectionDetailGridColumnMemory(context: Context): Flow<CollectionDetailGridColumnMemory> =
        context.settingsDataStore.data.map { preferences ->
            CollectionDetailGridColumnMemory(
                compact = preferences[KEY_COLLECTION_DETAIL_GRID_COMPACT]?.takeIf { it > 0 },
                widePortrait = preferences[KEY_COLLECTION_DETAIL_GRID_WIDE_PORTRAIT]?.takeIf { it > 0 },
                wideLandscape = preferences[KEY_COLLECTION_DETAIL_GRID_WIDE_LANDSCAPE]?.takeIf { it > 0 },
            )
        }.distinctUntilChanged().onEach { lastCollectionDetailGridColumnMemory = it }

    internal suspend fun setCollectionDetailGridColumn(
        context: Context,
        slot: CollectionDetailColumnSlot,
        count: Int,
    ) {
        val key = when (slot) {
            CollectionDetailColumnSlot.COMPACT -> KEY_COLLECTION_DETAIL_GRID_COMPACT
            CollectionDetailColumnSlot.WIDE_PORTRAIT -> KEY_COLLECTION_DETAIL_GRID_WIDE_PORTRAIT
            CollectionDetailColumnSlot.WIDE_LANDSCAPE -> KEY_COLLECTION_DETAIL_GRID_WIDE_LANDSCAPE
        }
        val stored = count.coerceIn(1, 7)
        context.settingsDataStore.edit { preferences ->
            preferences[key] = stored
        }
        lastCollectionDetailGridColumnMemory =
            (lastCollectionDetailGridColumnMemory ?: CollectionDetailGridColumnMemory()).withColumn(slot, stored)
    }

    fun getCollectionArchiveOrdersRaw(context: Context): Flow<String?> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_COLLECTION_ARCHIVE_ORDERS]
        }.distinctUntilChanged()

    internal suspend fun setCollectionArchiveOrder(
        context: Context,
        type: String,
        id: Long,
        order: CollectionArchiveOrder,
    ) {
        context.settingsDataStore.edit { preferences ->
            val updated = upsertCollectionArchiveOrder(
                current = decodeCollectionArchiveOrders(preferences[KEY_COLLECTION_ARCHIVE_ORDERS]),
                type = type,
                id = id,
                order = order,
            )
            val encoded = encodeCollectionArchiveOrders(updated)
            if (encoded.isEmpty()) {
                preferences.remove(KEY_COLLECTION_ARCHIVE_ORDERS)
            } else {
                preferences[KEY_COLLECTION_ARCHIVE_ORDERS] = encoded
            }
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
    
    internal val KEY_DATA_SAVER_MODE = intPreferencesKey("data_saver_mode")
    internal val KEY_PLAYBACK_MEDIA_CACHE_LIMIT_MB = intPreferencesKey("playback_media_cache_limit_mb")
    internal val KEY_PLAYBACK_BANDWIDTH_LIMIT_PRESET = intPreferencesKey("playback_bandwidth_limit_preset")
    internal val KEY_PLAYBACK_BANDWIDTH_LIMIT_SCOPE = intPreferencesKey("playback_bandwidth_limit_scope")
    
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
            fun fromValue(value: Int): DataSaverMode = entries.find { it.value == value } ?: OFF
        }
    }
    
    // --- 省流量模式设置 ---
    fun getDataSaverMode(context: Context): Flow<DataSaverMode> = context.settingsDataStore.data
        .map { preferences -> 
            DataSaverMode.fromValue(preferences[KEY_DATA_SAVER_MODE] ?: DataSaverMode.OFF.value)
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
            .getInt("mode", DataSaverMode.OFF.value)
        return DataSaverMode.fromValue(value)
    }
    
    /**
     *  判断当前是否应该启用省流量
     * 根据模式和当前网络状态判断
     */
    fun isDataSaverActive(context: Context): Boolean {
        return DataSaverState.get(context).active.value
    }

    fun getPlaybackMediaCacheLimitPreset(context: Context): Flow<PlaybackMediaCacheLimitPreset> =
        context.settingsDataStore.data
            .map { preferences ->
                PlaybackMediaCacheLimitPreset.fromLimitMb(
                    preferences[KEY_PLAYBACK_MEDIA_CACHE_LIMIT_MB] ?: PlaybackMediaCacheLimitPreset.DEFAULT_LIMIT_MB
                )
            }
            .distinctUntilChanged()

    suspend fun setPlaybackMediaCacheLimitPreset(context: Context, preset: PlaybackMediaCacheLimitPreset) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PLAYBACK_MEDIA_CACHE_LIMIT_MB] = preset.limitMb
        }
        context.getSharedPreferences("data_saver", Context.MODE_PRIVATE)
            .edit().putInt("playback_media_cache_limit_mb", preset.limitMb).apply()
        com.android.purebilibili.core.player.PlaybackMediaCache.updateMaxBytes(preset.maxBytes)
    }

    fun getPlaybackBandwidthLimitPreset(context: Context): Flow<PlaybackBandwidthLimitPreset> =
        context.settingsDataStore.data
            .map { preferences ->
                PlaybackBandwidthLimitPreset.fromValue(
                    preferences[KEY_PLAYBACK_BANDWIDTH_LIMIT_PRESET] ?: PlaybackBandwidthLimitPreset.OFF.value
                )
            }
            .distinctUntilChanged()

    suspend fun setPlaybackBandwidthLimitPreset(context: Context, preset: PlaybackBandwidthLimitPreset) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PLAYBACK_BANDWIDTH_LIMIT_PRESET] = preset.value
        }
        context.getSharedPreferences("data_saver", Context.MODE_PRIVATE)
            .edit().putInt("playback_bandwidth_limit_preset", preset.value).apply()
    }

    fun getPlaybackBandwidthLimitScope(context: Context): Flow<PlaybackBandwidthLimitScope> =
        context.settingsDataStore.data
            .map { preferences ->
                PlaybackBandwidthLimitScope.fromValue(
                    preferences[KEY_PLAYBACK_BANDWIDTH_LIMIT_SCOPE] ?: PlaybackBandwidthLimitScope.FOLLOW_DATA_SAVER.value
                )
            }
            .distinctUntilChanged()

    suspend fun setPlaybackBandwidthLimitScope(context: Context, scope: PlaybackBandwidthLimitScope) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PLAYBACK_BANDWIDTH_LIMIT_SCOPE] = scope.value
        }
        context.getSharedPreferences("data_saver", Context.MODE_PRIVATE)
            .edit().putInt("playback_bandwidth_limit_scope", scope.value).apply()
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

    // --- 点赞底部提示横条开关（默认关闭，仅失败时提醒；开启后点赞/取消点赞成功时显示提示横条）---
    private val KEY_LIKE_FEEDBACK_BANNER_ENABLED = booleanPreferencesKey("like_feedback_banner_enabled")
    @Volatile
    private var likeFeedbackBannerEnabledCache: Boolean? = null

    fun getLikeFeedbackBannerEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences ->
            val enabled = preferences[KEY_LIKE_FEEDBACK_BANNER_ENABLED] ?: false
            likeFeedbackBannerEnabledCache = enabled
            enabled
        }
        .distinctUntilChanged()

    suspend fun setLikeFeedbackBannerEnabled(context: Context, value: Boolean) {
        likeFeedbackBannerEnabledCache = value
        context.settingsDataStore.edit { preferences -> preferences[KEY_LIKE_FEEDBACK_BANNER_ENABLED] = value }
        context.getSharedPreferences("like_feedback_banner", Context.MODE_PRIVATE)
            .edit().putBoolean("enabled", value).apply()
    }

    fun isLikeFeedbackBannerEnabledSync(context: Context): Boolean {
        likeFeedbackBannerEnabledCache?.let { return it }
        return context.getSharedPreferences("like_feedback_banner", Context.MODE_PRIVATE)
            .getBoolean("enabled", false)
            .also { likeFeedbackBannerEnabledCache = it }
    }
    
    // ==========  播放器设置 ==========
    
    internal val KEY_SWIPE_HIDE_PLAYER = booleanPreferencesKey("swipe_hide_player")
    internal val KEY_PORTRAIT_PLAYER_COLLAPSE_MODE = intPreferencesKey("portrait_player_collapse_mode")
    /** Auto-pause when the detail player is swipe-collapsed; default on. */
    internal val KEY_PAUSE_ON_PLAYER_COLLAPSE = booleanPreferencesKey("pause_on_player_collapse")
    internal val KEY_PORTRAIT_SWIPE_TO_FULLSCREEN = booleanPreferencesKey("portrait_swipe_to_fullscreen")
    internal val KEY_PORTRAIT_SINGLE_TAP_ACTION = stringPreferencesKey("portrait_single_tap_action")
    internal val KEY_CENTER_SWIPE_TO_FULLSCREEN = booleanPreferencesKey("center_swipe_to_fullscreen")
    internal val KEY_FULLSCREEN_SWIPE_SEEK_ENABLED = booleanPreferencesKey("fullscreen_swipe_seek_enabled")
    internal val KEY_SWIPE_SEEK_SECONDS = intPreferencesKey("swipe_seek_seconds")
    internal val KEY_FULLSCREEN_GESTURE_REVERSE = booleanPreferencesKey("fullscreen_gesture_reverse")
    internal val KEY_HIDE_VIDEO_PAGE_STATUS_BAR = booleanPreferencesKey("hide_video_page_status_bar")
    internal val KEY_HIDE_GLOBAL_STATUS_BAR = booleanPreferencesKey("hide_global_status_bar")
    internal val KEY_APP_ORIENTATION_POLICY = intPreferencesKey("app_orientation_policy")
    private val KEY_PORTRAIT_LETTERBOX_AMBIENT_HAZE =
        booleanPreferencesKey("portrait_letterbox_ambient_haze")
    internal val KEY_TABLET_COMMENT_PANEL_WIDTH_PRESET =
        intPreferencesKey("tablet_comment_panel_width_preset")
    internal val KEY_TABLET_SECONDARY_DEFAULT_TAB = intPreferencesKey("tablet_secondary_default_tab")
    internal val KEY_TABLET_SECONDARY_DANMAKU_ACTIONS_ENABLED =
        booleanPreferencesKey("tablet_secondary_danmaku_actions_enabled")
    internal val KEY_AUTO_ENTER_FULLSCREEN = booleanPreferencesKey("auto_enter_fullscreen")
    internal val KEY_AUTO_EXIT_FULLSCREEN = booleanPreferencesKey("auto_exit_fullscreen")
    internal val KEY_AUTO_EXIT_FULLSCREEN_MODE = intPreferencesKey("auto_exit_fullscreen_mode")
    internal val KEY_SHOW_FULLSCREEN_LOCK_BUTTON = booleanPreferencesKey("show_fullscreen_lock_button")
    internal val KEY_SHOW_FULLSCREEN_SCREENSHOT_BUTTON = booleanPreferencesKey("show_fullscreen_screenshot_button")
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
    internal val KEY_SHOW_FULLSCREEN_BATTERY_LEVEL = booleanPreferencesKey("show_fullscreen_battery_level")
    internal val KEY_SHOW_FULLSCREEN_TIME = booleanPreferencesKey("show_fullscreen_time")
    internal val KEY_SHOW_FULLSCREEN_ACTION_ITEMS = booleanPreferencesKey("show_fullscreen_action_items")
    internal val KEY_LONG_PRESS_SPEED_SLIDE_ADJUST_ENABLED =
        booleanPreferencesKey("long_press_speed_slide_adjust_enabled")
    private val KEY_LONG_PRESS_SPEED_SLIDE_MODE =
        stringPreferencesKey("long_press_speed_slide_mode")
    internal val KEY_DOUBLE_TAP_JUMP_AHEAD_ENABLED =
        booleanPreferencesKey("double_tap_jump_ahead_enabled")
    internal val KEY_PROGRESS_FINE_SCRUBBING_ENABLED =
        booleanPreferencesKey("progress_fine_scrubbing_enabled")
    internal val KEY_PROGRESS_SNAP_AND_ORIGIN_CANCEL_ENABLED =
        booleanPreferencesKey("progress_snap_and_origin_cancel_enabled")
    internal val KEY_PROGRESS_RELATIVE_DRAG_ENABLED =
        booleanPreferencesKey("progress_relative_drag_enabled")
    internal val KEY_FULLSCREEN_SWIPE_UP_MORE_ENABLED =
        booleanPreferencesKey("fullscreen_swipe_up_more_enabled")
    internal val KEY_END_SCREEN_NEXT_COUNTDOWN_ENABLED =
        booleanPreferencesKey("end_screen_next_countdown_enabled")
    internal val KEY_PINCH_ZOOM_SNAP_AND_BADGE_ENABLED =
        booleanPreferencesKey("pinch_zoom_snap_and_badge_enabled")
    internal val KEY_TWO_FINGER_CHAPTER_SKIP_ENABLED =
        booleanPreferencesKey("two_finger_chapter_skip_enabled")
    internal val KEY_PORTRAIT_SWIPE_DOWN_MINIMIZE_ENABLED =
        booleanPreferencesKey("portrait_swipe_down_minimize_enabled")
    internal val KEY_COLLECTION_SWIPE_SWITCH_ENABLED =
        booleanPreferencesKey("collection_swipe_switch_enabled")
    internal val KEY_SHOW_CARD_ONLINE_COUNT = booleanPreferencesKey("show_card_online_count")
    internal val KEY_SHOW_ONLINE_COUNT = booleanPreferencesKey("show_online_count")
    internal val KEY_SHOW_VIDEO_DETAIL_COMMENT_COUNT =
        booleanPreferencesKey("show_video_detail_comment_count")
    internal val KEY_SHOW_PROFILE_EDIT_BUTTON = booleanPreferencesKey("show_profile_edit_button")
    internal val KEY_PROFILE_DASHBOARD_ORDER = stringPreferencesKey("profile_dashboard_order")
    internal val KEY_PROFILE_DASHBOARD_HIDDEN = stringPreferencesKey("profile_dashboard_hidden")
    internal val KEY_PROFILE_QUICK_SHORTCUT_ORDER = stringPreferencesKey("profile_quick_shortcut_order")
    internal val KEY_PROFILE_QUICK_SHORTCUT_HIDDEN = stringPreferencesKey("profile_quick_shortcut_hidden")
    internal val KEY_PROFILE_TAB_ORDER = stringPreferencesKey("profile_tab_order")
    internal val KEY_PROFILE_TAB_HIDDEN = stringPreferencesKey("profile_tab_hidden")
    internal val KEY_PROFILE_HOME_ORDER = stringPreferencesKey("profile_home_order")
    internal val KEY_PROFILE_HOME_HIDDEN = stringPreferencesKey("profile_home_hidden")
    internal val KEY_COMMENT_COLLAPSED_REPLY_PREVIEW_LIMIT =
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
    internal val KEY_SUBTITLE_AUTO_PREFERENCE = intPreferencesKey("subtitle_auto_preference")
    internal val KEY_CHAPTER_DISPLAY_MODE = intPreferencesKey("chapter_display_mode")
    internal val KEY_CHAPTER_BAR_POSITION = intPreferencesKey("chapter_bar_position")
    internal val KEY_BOTTOM_PROGRESS_BEHAVIOR = intPreferencesKey("bottom_progress_behavior")
    internal val KEY_PROGRESS_PEAK_DANMAKU_ENABLED =
        booleanPreferencesKey("progress_peak_danmaku_enabled")
    private val KEY_DANMAKU_HOT_BAR_ENABLED =
        booleanPreferencesKey("danmaku_hot_bar_enabled")
    internal val KEY_HORIZONTAL_ADAPTATION = booleanPreferencesKey("horizontal_adaptation_enabled")
    internal val KEY_LANDSCAPE_BACK_COMMENTS = booleanPreferencesKey("landscape_back_shows_comments")
    internal val KEY_FULLSCREEN_MODE = intPreferencesKey("fullscreen_mode")
    internal val KEY_FULLSCREEN_ASPECT_RATIO = intPreferencesKey("fullscreen_aspect_ratio")
    const val DEFAULT_COMMENT_COLLAPSED_REPLY_PREVIEW_LIMIT = 3

    fun normalizeCommentCollapsedReplyPreviewLimit(value: Int): Int = value.coerceIn(1, 10)

    internal fun resolvePortraitPlayerCollapseModePreference(
        rawMode: Int?,
        legacySwipeHide: Boolean?
    ): PortraitPlayerCollapseMode {
        return rawMode?.let(PortraitPlayerCollapseMode::fromValue)
            ?: legacySwipeHide?.let(PortraitPlayerCollapseMode::fromLegacySwipeHide)
            ?: PortraitPlayerCollapseMode.PORTRAIT_ALWAYS_LANDSCAPE_PAUSED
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

    suspend fun setPlayerCollapseRule(
        context: Context,
        isVerticalVideo: Boolean,
        rule: PlayerCollapseRule,
    ) {
        context.settingsDataStore.edit { preferences ->
            val mode = resolvePortraitPlayerCollapseModePreference(
                preferences[KEY_PORTRAIT_PLAYER_COLLAPSE_MODE],
                preferences[KEY_SWIPE_HIDE_PLAYER],
            ).withRule(isVerticalVideo, rule)
            preferences[KEY_PORTRAIT_PLAYER_COLLAPSE_MODE] = mode.value
            preferences[KEY_SWIPE_HIDE_PLAYER] = mode != PortraitPlayerCollapseMode.OFF
        }
    }

    // --- 播放器缩小后自动暂停（默认关闭） ---
    fun getPauseOnPlayerCollapseEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { preferences ->
            preferences[KEY_PAUSE_ON_PLAYER_COLLAPSE] ?: false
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

    // --- 竖屏刷视频单击画面行为（默认显隐控制栏） ---
    fun getPortraitSingleTapAction(context: Context): Flow<PortraitSingleTapAction> =
        context.settingsDataStore.data
            .map { preferences ->
                PortraitSingleTapAction.fromStorageValue(preferences[KEY_PORTRAIT_SINGLE_TAP_ACTION])
            }.distinctUntilChanged()

    suspend fun setPortraitSingleTapAction(context: Context, action: PortraitSingleTapAction) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PORTRAIT_SINGLE_TAP_ACTION] = action.storageValue
        }
        context.getSharedPreferences(PORTRAIT_INTERACTION_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(CACHE_KEY_PORTRAIT_SINGLE_TAP_ACTION, action.storageValue)
            .apply()
    }

    fun getPortraitSingleTapActionSync(context: Context): PortraitSingleTapAction =
        PortraitSingleTapAction.fromStorageValue(
            context.getSharedPreferences(PORTRAIT_INTERACTION_CACHE_PREFS, Context.MODE_PRIVATE)
                .getString(CACHE_KEY_PORTRAIT_SINGLE_TAP_ACTION, null)
        )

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

    internal val KEY_VIDEO_AMBIENT_ENABLED = booleanPreferencesKey("video_ambient_enabled")
    internal val KEY_VIDEO_AMBIENT_STRENGTH = intPreferencesKey("video_ambient_strength")
    internal val KEY_VIDEO_AMBIENT_SAVING = booleanPreferencesKey("video_ambient_saving")
    internal val KEY_HDR_SOFTENING_ENABLED = booleanPreferencesKey("hdr_softening_enabled")

    internal fun getHdrSofteningEnabled(context: Context): Flow<Boolean> =
        context.settingsDataStore.data
            .map { preferences -> preferences[KEY_HDR_SOFTENING_ENABLED] ?: true }
            .distinctUntilChanged()

    internal suspend fun setHdrSofteningEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_HDR_SOFTENING_ENABLED] = enabled }
    }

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

    private const val GLOBAL_STATUS_BAR_CACHE_PREFS = "global_status_bar_cache"
    private const val CACHE_KEY_HIDE_GLOBAL_STATUS_BAR = "hide_global_status_bar"
    private const val APP_ORIENTATION_POLICY_CACHE_PREFS = "app_orientation_policy_cache"
    private const val CACHE_KEY_APP_ORIENTATION_POLICY = "app_orientation_policy"
    internal const val HORIZONTAL_ADAPTATION_CACHE_PREFS = "horizontal_adaptation_cache"
    internal const val CACHE_KEY_HORIZONTAL_ADAPTATION = "enabled"

    /**
     * 主线程启动及高频首帧路径通过 `*Sync` 读取的 SharedPreferences 缓存清单。
     * 由应用冷启尽早在 IO 线程触发加载，避免主线程首次访问时同步读盘。
     */
    internal val HOT_SYNC_CACHE_PREFS_NAMES: List<String> = listOf(
        "theme_cache",
        "app_icon_cache",
        SPLASH_PREFS,
        GLOBAL_STATUS_BAR_CACHE_PREFS,
        APP_ORIENTATION_POLICY_CACHE_PREFS,
        HORIZONTAL_ADAPTATION_CACHE_PREFS,
        VIDEO_PAGE_STATUS_BAR_CACHE_PREFS,
        "data_saver",
        "auto_play_cache",
        "privacy_mode",
        "mini_player",
        "feed_api",
        "quality_settings",
        PLAYBACK_SPEED_CACHE_PREFS,
        LONG_PRESS_SPEED_LOCK_CACHE_PREFS,
        RESUME_PROMPT_CACHE_PREFS,
        VIDEO_NOTE_CACHE_PREFS,
        "video_overlay_cache",
        "comment_settings",
        "auto_rotate_cache",
        "haptic_cache",
        "easter_egg",
    )

    internal fun prewarmSyncCachePrefs(context: Context) {
        val appContext = context.applicationContext
        for (prefsName in HOT_SYNC_CACHE_PREFS_NAMES) {
            appContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        }
    }

    fun getHideGlobalStatusBar(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_HIDE_GLOBAL_STATUS_BAR] ?: false }
        .distinctUntilChanged()
        .onEach { enabled ->
            val prefs = context.getSharedPreferences(GLOBAL_STATUS_BAR_CACHE_PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean(CACHE_KEY_HIDE_GLOBAL_STATUS_BAR, !enabled) != enabled) {
                prefs.edit().putBoolean(CACHE_KEY_HIDE_GLOBAL_STATUS_BAR, enabled).apply()
            }
        }

    suspend fun setHideGlobalStatusBar(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HIDE_GLOBAL_STATUS_BAR] = enabled
        }
        context.getSharedPreferences(GLOBAL_STATUS_BAR_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(CACHE_KEY_HIDE_GLOBAL_STATUS_BAR, enabled).apply()
    }

    fun getHideGlobalStatusBarSync(context: Context): Boolean {
        return context.getSharedPreferences(GLOBAL_STATUS_BAR_CACHE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(CACHE_KEY_HIDE_GLOBAL_STATUS_BAR, false)
    }

    fun getAppOrientationPolicy(context: Context): Flow<AppOrientationPolicy> = context.settingsDataStore.data
        .map { preferences ->
            AppOrientationPolicy.fromValue(preferences[KEY_APP_ORIENTATION_POLICY] ?: AppOrientationPolicy.AUTO.value)
        }
        .distinctUntilChanged()
        .onEach { policy ->
            val prefs = context.getSharedPreferences(APP_ORIENTATION_POLICY_CACHE_PREFS, Context.MODE_PRIVATE)
            if (prefs.getInt(CACHE_KEY_APP_ORIENTATION_POLICY, -1) != policy.value) {
                prefs.edit().putInt(CACHE_KEY_APP_ORIENTATION_POLICY, policy.value).apply()
            }
        }

    suspend fun setAppOrientationPolicy(context: Context, policy: AppOrientationPolicy) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_APP_ORIENTATION_POLICY] = policy.value
        }
        context.getSharedPreferences(APP_ORIENTATION_POLICY_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit().putInt(CACHE_KEY_APP_ORIENTATION_POLICY, policy.value).apply()
    }

    fun getAppOrientationPolicySync(context: Context): AppOrientationPolicy {
        val raw = context.getSharedPreferences(APP_ORIENTATION_POLICY_CACHE_PREFS, Context.MODE_PRIVATE)
            .getInt(CACHE_KEY_APP_ORIENTATION_POLICY, AppOrientationPolicy.AUTO.value)
        return AppOrientationPolicy.fromValue(raw)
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

    fun getDanmakuDuplicateSuppressThreshold(context: Context): Flow<Int> =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.getDanmakuDuplicateSuppressThreshold(context)

    suspend fun setDanmakuDuplicateSuppressThreshold(context: Context, threshold: Int) =
        com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore.setDanmakuDuplicateSuppressThreshold(context, threshold)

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

    fun getCollectionSwipeSwitchEnabled(context: Context): Flow<Boolean> = context.settingsDataStore.data
        .map { preferences -> preferences[KEY_COLLECTION_SWIPE_SWITCH_ENABLED] ?: false }.distinctUntilChanged()

    suspend fun setCollectionSwipeSwitchEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_COLLECTION_SWIPE_SWITCH_ENABLED] = enabled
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

    internal data class VideoDetailHeaderSettings(
        val showCommentCount: Boolean,
        val showOnlineCount: Boolean,
        val showAiSummary: Boolean,
        val showNote: Boolean,
        val showFollowButton: Boolean = true,
        val showDeclaration: Boolean = true,
        val showBgm: Boolean = true,
        val defaultExpanded: Boolean = false,
        val tagSize: AppTagChipSize = AppTagChipSize.STANDARD,
        val hideChromeOnScroll: Boolean = true,
        val phoneTheaterMode: Boolean = false,
        val showPhoneTheaterButton: Boolean = true,
        val tabletTheaterMode: Boolean = false,
        val secondaryDefaultTab: TabletSecondaryDefaultTab = TabletSecondaryDefaultTab.RELATED,
        val secondaryDanmakuActions: Boolean = true,
        val showRelatedVideos: Boolean = true,
        val noteDefaultCollapsed: Boolean = true,
        val danmakuEnabled: Boolean = true,
    )

    internal fun mapVideoDetailHeaderSettings(preferences: Preferences) = VideoDetailHeaderSettings(
        showCommentCount = preferences[KEY_SHOW_VIDEO_DETAIL_COMMENT_COUNT] ?: true,
        showOnlineCount = preferences[KEY_SHOW_ONLINE_COUNT] ?: false,
        showAiSummary = preferences[KEY_VIDEO_AI_SUMMARY_ENTRY_ENABLED] ?: true,
        showNote = preferences[KEY_VIDEO_NOTE_ENABLED] ?: true,
        showFollowButton = preferences[KEY_SHOW_VIDEO_FOLLOW_BUTTON] ?: true,
        showDeclaration = preferences[KEY_VIDEO_ARGUE_MSG_SHOWN] ?: true,
        showBgm = preferences[KEY_VIDEO_DETAIL_BGM_VISIBLE] ?: true,
        defaultExpanded = preferences[KEY_VIDEO_INFO_DEFAULT_EXPANDED] ?: false,
        tagSize = AppTagChipSize.fromValue(preferences[KEY_VIDEO_TAG_SIZE_PRESET] ?: AppTagChipSize.STANDARD.value),
        hideChromeOnScroll = preferences[KEY_VIDEO_DETAIL_CHROME_SCROLL_HIDE_ENABLED] ?: true,
        phoneTheaterMode = preferences[KEY_PHONE_THEATER_MODE_ENABLED] ?: false,
        showPhoneTheaterButton = preferences[KEY_SHOW_PHONE_THEATER_BUTTON] ?: true,
        tabletTheaterMode = preferences[KEY_TABLET_THEATER_MODE_ENABLED] ?: false,
        secondaryDefaultTab = TabletSecondaryDefaultTab.fromValue(
            preferences[KEY_TABLET_SECONDARY_DEFAULT_TAB] ?: TabletSecondaryDefaultTab.RELATED.value,
        ),
        secondaryDanmakuActions = preferences[KEY_TABLET_SECONDARY_DANMAKU_ACTIONS_ENABLED] ?: true,
        showRelatedVideos = preferences[KEY_SHOW_DETAIL_RELATED_VIDEOS] ?: true,
        noteDefaultCollapsed = preferences[KEY_VIDEO_NOTE_DEFAULT_COLLAPSED] ?: true,
        danmakuEnabled = com.android.purebilibili.core.store.danmaku.DanmakuSettingsStore
            .readDanmakuEnabled(preferences, DanmakuSettingsScope.PORTRAIT),
    )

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

    fun getProfileLayoutCustomization(
        context: Context,
    ): Flow<com.android.purebilibili.feature.profile.ProfileLayoutCustomization> =
        context.settingsDataStore.data.map { preferences ->
            com.android.purebilibili.feature.profile.parseProfileLayoutCustomization(
                dashboardOrderRaw = preferences[KEY_PROFILE_DASHBOARD_ORDER],
                hiddenDashboardRaw = preferences[KEY_PROFILE_DASHBOARD_HIDDEN],
                homeOrderRaw = preferences[KEY_PROFILE_HOME_ORDER],
                hiddenHomeRaw = preferences[KEY_PROFILE_HOME_HIDDEN],
                quickShortcutOrderRaw = preferences[KEY_PROFILE_QUICK_SHORTCUT_ORDER],
                hiddenQuickShortcutsRaw = preferences[KEY_PROFILE_QUICK_SHORTCUT_HIDDEN],
                tabOrderRaw = preferences[KEY_PROFILE_TAB_ORDER],
                hiddenTabsRaw = preferences[KEY_PROFILE_TAB_HIDDEN],
            )
        }.distinctUntilChanged()

    suspend fun saveProfileLayoutCustomization(
        context: Context,
        customization: com.android.purebilibili.feature.profile.ProfileLayoutCustomization,
    ) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_PROFILE_DASHBOARD_ORDER] =
                com.android.purebilibili.feature.profile.serializeProfileDashboardOrder(customization.dashboardOrder)
            preferences[KEY_PROFILE_DASHBOARD_HIDDEN] =
                com.android.purebilibili.feature.profile.serializeProfileDashboardHidden(customization.hiddenDashboardModules)
            preferences[KEY_PROFILE_QUICK_SHORTCUT_ORDER] =
                com.android.purebilibili.feature.profile.serializeProfileQuickShortcutOrder(customization.quickShortcutOrder)
            preferences[KEY_PROFILE_QUICK_SHORTCUT_HIDDEN] =
                com.android.purebilibili.feature.profile.serializeProfileQuickShortcutHidden(customization.hiddenQuickShortcuts)
            preferences[KEY_PROFILE_TAB_ORDER] =
                com.android.purebilibili.feature.profile.serializeProfileTabOrder(customization.tabOrder)
            preferences[KEY_PROFILE_TAB_HIDDEN] =
                com.android.purebilibili.feature.profile.serializeProfileTabHidden(customization.hiddenTabs)
            preferences[KEY_PROFILE_HOME_ORDER] =
                com.android.purebilibili.feature.profile.serializeProfileHomeOrder(customization.homeOrder)
            preferences[KEY_PROFILE_HOME_HIDDEN] =
                com.android.purebilibili.feature.profile.serializeProfileHomeHidden(customization.hiddenHomeModules)
        }
    }

    suspend fun hideProfileDashboardModule(
        context: Context,
        module: com.android.purebilibili.feature.profile.ProfileDashboardModule,
    ) {
        context.settingsDataStore.edit { preferences ->
            val current = com.android.purebilibili.feature.profile.parseProfileLayoutCustomization(
                dashboardOrderRaw = preferences[KEY_PROFILE_DASHBOARD_ORDER],
                hiddenDashboardRaw = preferences[KEY_PROFILE_DASHBOARD_HIDDEN],
                homeOrderRaw = preferences[KEY_PROFILE_HOME_ORDER],
                hiddenHomeRaw = preferences[KEY_PROFILE_HOME_HIDDEN],
                quickShortcutOrderRaw = preferences[KEY_PROFILE_QUICK_SHORTCUT_ORDER],
                hiddenQuickShortcutsRaw = preferences[KEY_PROFILE_QUICK_SHORTCUT_HIDDEN],
                tabOrderRaw = preferences[KEY_PROFILE_TAB_ORDER],
                hiddenTabsRaw = preferences[KEY_PROFILE_TAB_HIDDEN],
            )
            preferences[KEY_PROFILE_DASHBOARD_HIDDEN] =
                com.android.purebilibili.feature.profile.serializeProfileDashboardHidden(
                    current.hiddenDashboardModules + module
                )
        }
    }

    suspend fun hideProfileQuickShortcut(
        context: Context,
        shortcut: com.android.purebilibili.feature.profile.ProfileQuickShortcut,
    ) {
        context.settingsDataStore.edit { preferences ->
            val current = com.android.purebilibili.feature.profile.parseProfileLayoutCustomization(
                dashboardOrderRaw = preferences[KEY_PROFILE_DASHBOARD_ORDER],
                hiddenDashboardRaw = preferences[KEY_PROFILE_DASHBOARD_HIDDEN],
                homeOrderRaw = preferences[KEY_PROFILE_HOME_ORDER],
                hiddenHomeRaw = preferences[KEY_PROFILE_HOME_HIDDEN],
                quickShortcutOrderRaw = preferences[KEY_PROFILE_QUICK_SHORTCUT_ORDER],
                hiddenQuickShortcutsRaw = preferences[KEY_PROFILE_QUICK_SHORTCUT_HIDDEN],
                tabOrderRaw = preferences[KEY_PROFILE_TAB_ORDER],
                hiddenTabsRaw = preferences[KEY_PROFILE_TAB_HIDDEN],
            )
            preferences[KEY_PROFILE_QUICK_SHORTCUT_HIDDEN] =
                com.android.purebilibili.feature.profile.serializeProfileQuickShortcutHidden(
                    current.hiddenQuickShortcuts + shortcut
                )
        }
    }

    suspend fun hideProfileHomeModule(
        context: Context,
        module: com.android.purebilibili.feature.profile.ProfileHomeModule,
    ) {
        context.settingsDataStore.edit { preferences ->
            val current = com.android.purebilibili.feature.profile.parseProfileLayoutCustomization(
                dashboardOrderRaw = preferences[KEY_PROFILE_DASHBOARD_ORDER],
                hiddenDashboardRaw = preferences[KEY_PROFILE_DASHBOARD_HIDDEN],
                homeOrderRaw = preferences[KEY_PROFILE_HOME_ORDER],
                hiddenHomeRaw = preferences[KEY_PROFILE_HOME_HIDDEN],
                quickShortcutOrderRaw = preferences[KEY_PROFILE_QUICK_SHORTCUT_ORDER],
                hiddenQuickShortcutsRaw = preferences[KEY_PROFILE_QUICK_SHORTCUT_HIDDEN],
                tabOrderRaw = preferences[KEY_PROFILE_TAB_ORDER],
                hiddenTabsRaw = preferences[KEY_PROFILE_TAB_HIDDEN],
            )
            preferences[KEY_PROFILE_HOME_HIDDEN] =
                com.android.purebilibili.feature.profile.serializeProfileHomeHidden(
                    current.hiddenHomeModules + module
                )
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

    fun getChapterBarPosition(context: Context): Flow<ChapterBarPosition> =
        context.settingsDataStore.data.map { preferences ->
            ChapterBarPosition.fromValue(
                preferences[KEY_CHAPTER_BAR_POSITION] ?: ChapterBarPosition.BOTTOM.value
            )
        }.distinctUntilChanged()

    suspend fun setChapterBarPosition(context: Context, position: ChapterBarPosition) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_CHAPTER_BAR_POSITION] = position.value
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
        }
        .distinctUntilChanged()
        .onEach { enabled ->
            val prefs = context.getSharedPreferences(HORIZONTAL_ADAPTATION_CACHE_PREFS, Context.MODE_PRIVATE)
            if (!prefs.contains(CACHE_KEY_HORIZONTAL_ADAPTATION) ||
                prefs.getBoolean(CACHE_KEY_HORIZONTAL_ADAPTATION, !enabled) != enabled
            ) {
                prefs.edit().putBoolean(CACHE_KEY_HORIZONTAL_ADAPTATION, enabled).apply()
            }
        }

    suspend fun setHorizontalAdaptationEnabled(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_HORIZONTAL_ADAPTATION] = enabled
        }
        context.getSharedPreferences(HORIZONTAL_ADAPTATION_CACHE_PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(CACHE_KEY_HORIZONTAL_ADAPTATION, enabled).apply()
    }

    fun isHorizontalAdaptationEnabledSync(context: Context): Boolean {
        val prefs = context.getSharedPreferences(HORIZONTAL_ADAPTATION_CACHE_PREFS, Context.MODE_PRIVATE)
        val fallback = isLargeScreenOrFoldableConfiguration(context)
        return if (prefs.contains(CACHE_KEY_HORIZONTAL_ADAPTATION)) {
            prefs.getBoolean(CACHE_KEY_HORIZONTAL_ADAPTATION, fallback)
        } else {
            fallback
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
    
    internal val KEY_TABLET_NAVIGATION_MODE = booleanPreferencesKey("tablet_use_sidebar")
    internal val KEY_VIDEO_COMPANION_ENABLED = booleanPreferencesKey("video_companion_enabled")

    fun getVideoCompanionEnabled(context: Context): Flow<Boolean> =
        NavigationSettingsStore.getVideoCompanionEnabled(context)

    suspend fun setVideoCompanionEnabled(context: Context, enabled: Boolean) =
        NavigationSettingsStore.setVideoCompanionEnabled(context, enabled)

    fun getVideoCompanionSplitFraction(context: Context): Flow<Float?> =
        NavigationSettingsStore.getVideoCompanionSplitFraction(context)

    suspend fun setVideoCompanionSplitFraction(context: Context, fraction: Float) =
        NavigationSettingsStore.setVideoCompanionSplitFraction(context, fraction)
    internal val KEY_SIDEBAR_EXPANDED = booleanPreferencesKey("sidebar_expanded")
    internal val KEY_SIDEBAR_ACCOUNT_SWITCHER_ENABLED =
        booleanPreferencesKey("sidebar_account_switcher_enabled")
    private val KEY_PREDICTIVE_BACK_ENABLED = booleanPreferencesKey("predictive_back_enabled")
    private val KEY_PREDICTIVE_BACK_ANIMATION_STYLE = stringPreferencesKey("predictive_back_animation_style")
    private val KEY_PREDICTIVE_BACK_EXIT_DIRECTION = stringPreferencesKey("predictive_back_exit_direction")
    internal val KEY_MIUIX_TRANSITION_BLUR_ENABLED =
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

    fun getVideoFreeDragReturnEnabled(context: Context): Flow<Boolean> =
        NavigationSettingsStore.getVideoFreeDragReturnEnabled(context)

    suspend fun setVideoFreeDragReturnEnabled(context: Context, enabled: Boolean) {
        NavigationSettingsStore.setVideoFreeDragReturnEnabled(context, enabled)
    }

    fun getPagerSwipeSensitivity(context: Context): Flow<com.android.purebilibili.core.ui.common.PagerSwipeSensitivity> =
        NavigationSettingsStore.getPagerSwipeSensitivity(context)

    suspend fun setPagerSwipeSensitivity(
        context: Context,
        sensitivity: com.android.purebilibili.core.ui.common.PagerSwipeSensitivity,
    ) {
        NavigationSettingsStore.setPagerSwipeSensitivity(context, sensitivity)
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
    
    internal val KEY_DYNAMIC_PAGE_LAYOUT_DIRECTION = intPreferencesKey("dynamic_page_layout_direction")
    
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

    internal val KEY_DYNAMIC_FEED_LAYOUT_MODE = intPreferencesKey("dynamic_feed_layout_mode")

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

    // ========== 分享/备份设置注册表（委托 SettingsShareRegistry） ==========
    fun getShareableSettingsEntryDefinitions(): List<SettingsShareEntryDefinition> =
        SettingsShareRegistry.getShareableSettingsEntryDefinitions()

    fun getLiquidGlassShareableSettingsEntryDefinitions(): List<SettingsShareEntryDefinition> =
        SettingsShareRegistry.getLiquidGlassShareableSettingsEntryDefinitions()

    suspend fun exportShareableSettingsSnapshot(context: Context): Map<String, JsonElement> =
        SettingsShareRegistry.exportShareableSettingsSnapshot(context)

    suspend fun exportLiquidGlassShareableSettingsSnapshot(context: Context): Map<String, JsonElement> =
        SettingsShareRegistry.exportLiquidGlassShareableSettingsSnapshot(context)

    suspend fun applyShareableSettingsSnapshot(
        context: Context,
        settings: Map<String, JsonElement>
    ): SettingsShareApplyResult =
        SettingsShareRegistry.applyShareableSettingsSnapshot(context, settings)

    internal suspend fun reconcileRestoredSettings(context: Context) =
        SettingsShareRegistry.reconcileRestoredSettings(context)
}
