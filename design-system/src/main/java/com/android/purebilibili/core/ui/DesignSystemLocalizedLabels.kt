package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.theme.AppFontSizePreset
import com.android.purebilibili.core.theme.AppFontWeightPreset
import com.android.purebilibili.core.theme.AppUiScalePreset
import com.android.purebilibili.core.theme.ThemeSwitchTransitionStyle
import com.android.purebilibili.core.theme.UiPreset
import com.android.purebilibili.core.ui.components.AppTagChipSize
import com.android.purebilibili.designsystem.R

@Composable
fun AppFontSizePreset.localizedLabel(): String = stringResource(
    when (this) {
        AppFontSizePreset.SMALLEST -> R.string.ds_font_size_smallest
        AppFontSizePreset.SMALLER -> R.string.ds_font_size_smaller
        AppFontSizePreset.SMALL -> R.string.ds_font_size_small
        AppFontSizePreset.DEFAULT -> R.string.ds_font_size_default
        AppFontSizePreset.LARGE -> R.string.ds_font_size_large
        AppFontSizePreset.LARGER -> R.string.ds_font_size_larger
        AppFontSizePreset.EXTRA_LARGE -> R.string.ds_font_size_extra_large
        AppFontSizePreset.EXTRA_EXTRA_LARGE -> R.string.ds_font_size_extra_extra_large
        AppFontSizePreset.HUGE -> R.string.ds_font_size_huge
    }
)

@Composable
fun AppFontWeightPreset.localizedLabel(): String = stringResource(
    when (this) {
        AppFontWeightPreset.FOLLOW_THEME -> R.string.ds_font_weight_follow_theme
        AppFontWeightPreset.MEDIUM -> R.string.ds_font_weight_medium
        AppFontWeightPreset.SEMI_BOLD -> R.string.ds_font_weight_semi_bold
        AppFontWeightPreset.BOLD -> R.string.ds_font_weight_bold
    }
)

@Composable
fun AppUiScalePreset.localizedLabel(): String = stringResource(
    when (this) {
        AppUiScalePreset.COMPACT -> R.string.ds_ui_scale_compact
        AppUiScalePreset.STANDARD -> R.string.ds_ui_scale_standard
        AppUiScalePreset.COMFORTABLE -> R.string.ds_ui_scale_comfortable
        AppUiScalePreset.LARGE -> R.string.ds_ui_scale_large
    }
)

@Composable
fun ThemeSwitchTransitionStyle.localizedLabel(): String = stringResource(
    when (this) {
        ThemeSwitchTransitionStyle.RADIAL_REVEAL -> R.string.ds_theme_transition_radial_label
        ThemeSwitchTransitionStyle.CROSSFADE -> R.string.ds_theme_transition_crossfade_label
        ThemeSwitchTransitionStyle.NONE -> R.string.ds_theme_transition_none_label
    }
)

@Composable
fun ThemeSwitchTransitionStyle.localizedDescription(): String = stringResource(
    when (this) {
        ThemeSwitchTransitionStyle.RADIAL_REVEAL -> R.string.ds_theme_transition_radial_desc
        ThemeSwitchTransitionStyle.CROSSFADE -> R.string.ds_theme_transition_crossfade_desc
        ThemeSwitchTransitionStyle.NONE -> R.string.ds_theme_transition_none_desc
    }
)

@Composable
fun UiPreset.localizedLabel(): String = stringResource(
    when (this) {
        UiPreset.IOS -> R.string.ds_ui_preset_ios
        UiPreset.MD3 -> R.string.ds_ui_preset_md3
    }
)

@Composable
fun AppHapticScene.localizedTitle(): String = stringResource(
    when (this) {
        AppHapticScene.CONTROLS -> R.string.ds_haptic_controls_title
        AppHapticScene.NAVIGATION -> R.string.ds_haptic_navigation_title
        AppHapticScene.MENUS -> R.string.ds_haptic_menus_title
        AppHapticScene.ADJUSTMENT -> R.string.ds_haptic_adjustment_title
        AppHapticScene.LONG_PRESS -> R.string.ds_haptic_long_press_title
        AppHapticScene.TEXT -> R.string.ds_haptic_text_title
        AppHapticScene.PLAYER_GESTURES -> R.string.ds_haptic_player_gestures_title
        AppHapticScene.PLAYER_SEEK -> R.string.ds_haptic_player_seek_title
        AppHapticScene.VIDEO_ACTIONS -> R.string.ds_haptic_video_actions_title
        AppHapticScene.REFRESH -> R.string.ds_haptic_refresh_title
        AppHapticScene.RESULTS -> R.string.ds_haptic_results_title
    }
)

@Composable
fun AppHapticScene.localizedDescription(): String = stringResource(
    when (this) {
        AppHapticScene.CONTROLS -> R.string.ds_haptic_controls_desc
        AppHapticScene.NAVIGATION -> R.string.ds_haptic_navigation_desc
        AppHapticScene.MENUS -> R.string.ds_haptic_menus_desc
        AppHapticScene.ADJUSTMENT -> R.string.ds_haptic_adjustment_desc
        AppHapticScene.LONG_PRESS -> R.string.ds_haptic_long_press_desc
        AppHapticScene.TEXT -> R.string.ds_haptic_text_desc
        AppHapticScene.PLAYER_GESTURES -> R.string.ds_haptic_player_gestures_desc
        AppHapticScene.PLAYER_SEEK -> R.string.ds_haptic_player_seek_desc
        AppHapticScene.VIDEO_ACTIONS -> R.string.ds_haptic_video_actions_desc
        AppHapticScene.REFRESH -> R.string.ds_haptic_refresh_desc
        AppHapticScene.RESULTS -> R.string.ds_haptic_results_desc
    }
)

@Composable
fun AppLiquidGlassScene.localizedTitle(): String = stringResource(
    when (this) {
        AppLiquidGlassScene.BOTTOM_DOCK -> R.string.ds_glass_bottom_dock_title
        AppLiquidGlassScene.HOME_TOP_BAR -> R.string.ds_glass_home_top_bar_title
        AppLiquidGlassScene.HOME_SEARCH -> R.string.ds_glass_home_search_title
        AppLiquidGlassScene.COMMENT_BAR -> R.string.ds_glass_comment_bar_title
        AppLiquidGlassScene.OTHER_COMPONENTS -> R.string.ds_glass_other_title
        AppLiquidGlassScene.PLAYER_CONTROLS -> R.string.ds_glass_player_title
        AppLiquidGlassScene.MENUS_DIALOGS -> R.string.ds_glass_menus_title
        AppLiquidGlassScene.NOW_PLAYING -> R.string.ds_glass_now_playing_title
    }
)

@Composable
fun AppLiquidGlassScene.localizedDescription(): String = stringResource(
    when (this) {
        AppLiquidGlassScene.BOTTOM_DOCK -> R.string.ds_glass_bottom_dock_desc
        AppLiquidGlassScene.HOME_TOP_BAR -> R.string.ds_glass_home_top_bar_desc
        AppLiquidGlassScene.HOME_SEARCH -> R.string.ds_glass_home_search_desc
        AppLiquidGlassScene.COMMENT_BAR -> R.string.ds_glass_comment_bar_desc
        AppLiquidGlassScene.OTHER_COMPONENTS -> R.string.ds_glass_other_desc
        AppLiquidGlassScene.PLAYER_CONTROLS -> R.string.ds_glass_player_desc
        AppLiquidGlassScene.MENUS_DIALOGS -> R.string.ds_glass_menus_desc
        AppLiquidGlassScene.NOW_PLAYING -> R.string.ds_glass_now_playing_desc
    }
)

@Composable
fun AppHapticTexture.localizedLabel(): String = stringResource(
    when (this) {
        AppHapticTexture.CRISP_TIGHT -> R.string.ds_haptic_texture_crisp_label
        AppHapticTexture.SOFT_BALANCED -> R.string.ds_haptic_texture_soft_label
    }
)

@Composable
fun AppHapticTexture.localizedDescription(): String = stringResource(
    when (this) {
        AppHapticTexture.CRISP_TIGHT -> R.string.ds_haptic_texture_crisp_desc
        AppHapticTexture.SOFT_BALANCED -> R.string.ds_haptic_texture_soft_desc
    }
)

@Composable
fun LiquidSwitchThumbMode.localizedLabel(): String = stringResource(
    when (this) {
        LiquidSwitchThumbMode.THEME -> R.string.ds_thumb_mode_theme
        LiquidSwitchThumbMode.DARK -> R.string.ds_thumb_mode_dark
        LiquidSwitchThumbMode.LIGHT -> R.string.ds_thumb_mode_light
    }
)

@Composable
fun AppTagChipSize.localizedLabel(): String = stringResource(
    when (this) {
        AppTagChipSize.STANDARD -> R.string.ds_ui_scale_standard
        AppTagChipSize.COMPACT -> R.string.ds_ui_scale_compact
        AppTagChipSize.SMALL -> R.string.ds_tag_chip_smaller
    }
)
