package com.android.purebilibili.core.input.gamepad

import android.content.Context
import android.view.KeyEvent
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

@StringRes
fun GamepadActionSlot.titleRes(): Int = when (this) {
    GamepadActionSlot.CONFIRM -> R.string.w8s_gp_slot_confirm_title
    GamepadActionSlot.BACK -> R.string.w8s_gp_slot_back_title
    GamepadActionSlot.TOGGLE_MODE -> R.string.w8s_gp_slot_toggle_mode_title
    GamepadActionSlot.TOGGLE_CURSOR -> R.string.w8s_gp_slot_toggle_cursor_title
    GamepadActionSlot.TOGGLE_HUD -> R.string.w8s_gp_slot_toggle_hud_title
    GamepadActionSlot.OPEN_SEARCH -> R.string.w8s_gp_slot_open_search_title
    GamepadActionSlot.REFRESH_OR_TOP -> R.string.w8s_gp_slot_refresh_title
    GamepadActionSlot.PREV_TAB -> R.string.w8s_gp_slot_prev_tab_title
    GamepadActionSlot.NEXT_TAB -> R.string.w8s_gp_slot_next_tab_title
    GamepadActionSlot.OPEN_SETTINGS -> R.string.w8s_gp_slot_open_settings_title
    GamepadActionSlot.PLAY_PAUSE -> R.string.w8s_gp_slot_play_pause_title
    GamepadActionSlot.TOGGLE_DANMAKU -> R.string.w8s_gp_slot_toggle_danmaku_title
    GamepadActionSlot.TOGGLE_FULLSCREEN -> R.string.w8s_gp_slot_toggle_fullscreen_title
    GamepadActionSlot.SEEK_BACKWARD -> R.string.w8s_gp_slot_seek_backward_title
    GamepadActionSlot.SEEK_FORWARD -> R.string.w8s_gp_slot_seek_forward_title
    GamepadActionSlot.TOGGLE_MUTE -> R.string.w8s_gp_slot_toggle_mute_title
    GamepadActionSlot.TOGGLE_LIKE -> R.string.w8s_gp_slot_toggle_like_title
    GamepadActionSlot.TOGGLE_SCREEN_LOCK -> R.string.w8s_gp_slot_toggle_lock_title
}

@StringRes
fun GamepadActionSlot.descriptionRes(): Int = when (this) {
    GamepadActionSlot.CONFIRM -> R.string.w8s_gp_slot_confirm_desc
    GamepadActionSlot.BACK -> R.string.w8s_gp_slot_back_desc
    GamepadActionSlot.TOGGLE_MODE -> R.string.w8s_gp_slot_toggle_mode_desc
    GamepadActionSlot.TOGGLE_CURSOR -> R.string.w8s_gp_slot_toggle_cursor_desc
    GamepadActionSlot.TOGGLE_HUD -> R.string.w8s_gp_slot_toggle_hud_desc
    GamepadActionSlot.OPEN_SEARCH -> R.string.w8s_gp_slot_open_search_desc
    GamepadActionSlot.REFRESH_OR_TOP -> R.string.w8s_gp_slot_refresh_desc
    GamepadActionSlot.PREV_TAB -> R.string.w8s_gp_slot_prev_tab_desc
    GamepadActionSlot.NEXT_TAB -> R.string.w8s_gp_slot_next_tab_desc
    GamepadActionSlot.OPEN_SETTINGS -> R.string.w8s_gp_slot_open_settings_desc
    GamepadActionSlot.PLAY_PAUSE -> R.string.w8s_gp_slot_play_pause_desc
    GamepadActionSlot.TOGGLE_DANMAKU -> R.string.w8s_gp_slot_toggle_danmaku_desc
    GamepadActionSlot.TOGGLE_FULLSCREEN -> R.string.w8s_gp_slot_toggle_fullscreen_desc
    GamepadActionSlot.SEEK_BACKWARD -> R.string.w8s_gp_slot_seek_backward_desc
    GamepadActionSlot.SEEK_FORWARD -> R.string.w8s_gp_slot_seek_forward_desc
    GamepadActionSlot.TOGGLE_MUTE -> R.string.w8s_gp_slot_toggle_mute_desc
    GamepadActionSlot.TOGGLE_LIKE -> R.string.w8s_gp_slot_toggle_like_desc
    GamepadActionSlot.TOGGLE_SCREEN_LOCK -> R.string.w8s_gp_slot_toggle_lock_desc
}

@Composable
fun GamepadActionSlot.localizedTitle(): String = stringResource(titleRes())

@Composable
fun GamepadActionSlot.localizedDescription(): String = stringResource(descriptionRes())

fun localizedControllerProfileDisplayName(context: Context, profile: GamepadControllerProfile): String = when (profile) {
    GamepadControllerProfile.AUTO -> context.getString(R.string.w8s_gp_profile_auto)
    GamepadControllerProfile.XBOX -> "Xbox"
    GamepadControllerProfile.PLAYSTATION -> "PlayStation (PS4/PS5)"
    GamepadControllerProfile.SWITCH -> "Nintendo Switch"
    GamepadControllerProfile.GENERIC -> context.getString(R.string.w8s_gp_profile_generic)
}

@Composable
fun localizedControllerProfileDisplayName(profile: GamepadControllerProfile): String =
    localizedControllerProfileDisplayName(androidx.compose.ui.platform.LocalContext.current, profile)

fun localizedControllerProfileBadgeLabel(context: Context, profile: GamepadControllerProfile): String = when (profile) {
    GamepadControllerProfile.XBOX -> "Xbox"
    GamepadControllerProfile.PLAYSTATION -> "PlayStation"
    GamepadControllerProfile.SWITCH -> "Switch"
    GamepadControllerProfile.GENERIC,
    GamepadControllerProfile.AUTO -> context.getString(R.string.w8s_gp_profile_generic)
}

@Composable
fun localizedControllerProfileBadgeLabel(profile: GamepadControllerProfile): String =
    localizedControllerProfileBadgeLabel(androidx.compose.ui.platform.LocalContext.current, profile)

@Composable
fun localizedCursorSizeDisplayName(size: GamepadCursorSize): String = stringResource(
    when (size) {
        GamepadCursorSize.SMALL -> R.string.w8s_gp_cursor_small
        GamepadCursorSize.MEDIUM -> R.string.w8s_gp_cursor_medium
        GamepadCursorSize.LARGE -> R.string.w8s_gp_cursor_large
    }
)

@Composable
fun localizedCursorColorDisplayName(style: GamepadCursorColorStyle): String = stringResource(
    when (style) {
        GamepadCursorColorStyle.CLASSIC_WHITE -> R.string.w8s_gp_color_white
        GamepadCursorColorStyle.BILI_PINK -> R.string.w8s_gp_color_pink
        GamepadCursorColorStyle.CYAN -> R.string.w8s_gp_color_cyan
        GamepadCursorColorStyle.GOLD -> R.string.w8s_gp_color_gold
    }
)

fun localizedGamepadKeyDisplayName(
    context: Context,
    keyCode: Int,
    profile: GamepadControllerProfile,
): String {
    if (keyCode == GamepadKeyCodes.UNBOUND) return context.getString(R.string.w8s_gp_key_unbound)
    return when (profile) {
        GamepadControllerProfile.PLAYSTATION -> when (keyCode) {
            GamepadKeyCodes.BUTTON_A -> context.getString(R.string.w8s_gp_key_cross)
            GamepadKeyCodes.BUTTON_B -> context.getString(R.string.w8s_gp_key_circle)
            GamepadKeyCodes.BUTTON_X -> context.getString(R.string.w8s_gp_key_square)
            GamepadKeyCodes.BUTTON_Y -> context.getString(R.string.w8s_gp_key_triangle)
            GamepadKeyCodes.BUTTON_L1 -> context.getString(R.string.w8s_gp_key_l1)
            GamepadKeyCodes.BUTTON_R1 -> context.getString(R.string.w8s_gp_key_r1)
            GamepadKeyCodes.BUTTON_L2 -> context.getString(R.string.w8s_gp_key_l2)
            GamepadKeyCodes.BUTTON_R2 -> context.getString(R.string.w8s_gp_key_r2)
            GamepadKeyCodes.BUTTON_SELECT -> "Create / Share"
            GamepadKeyCodes.BUTTON_START -> "Options"
            GamepadKeyCodes.BUTTON_THUMBL -> context.getString(R.string.w8s_gp_key_l3)
            GamepadKeyCodes.BUTTON_THUMBR -> context.getString(R.string.w8s_gp_key_r3)
            GamepadKeyCodes.BUTTON_14 -> context.getString(R.string.w8s_gp_key_touchpad)
            else -> localizedGenericExtraButton(context, keyCode)
        }
        GamepadControllerProfile.SWITCH -> when (keyCode) {
            GamepadKeyCodes.BUTTON_A -> context.getString(R.string.w8s_gp_key_switch_b)
            GamepadKeyCodes.BUTTON_B -> context.getString(R.string.w8s_gp_key_switch_a)
            GamepadKeyCodes.BUTTON_X -> context.getString(R.string.w8s_gp_key_switch_y)
            GamepadKeyCodes.BUTTON_Y -> context.getString(R.string.w8s_gp_key_switch_x)
            GamepadKeyCodes.BUTTON_L1 -> context.getString(R.string.w8s_gp_key_switch_l)
            GamepadKeyCodes.BUTTON_R1 -> context.getString(R.string.w8s_gp_key_switch_r)
            GamepadKeyCodes.BUTTON_L2 -> context.getString(R.string.w8s_gp_key_zl)
            GamepadKeyCodes.BUTTON_R2 -> context.getString(R.string.w8s_gp_key_zr)
            GamepadKeyCodes.BUTTON_SELECT -> context.getString(R.string.w8s_gp_key_minus)
            GamepadKeyCodes.BUTTON_START -> context.getString(R.string.w8s_gp_key_plus)
            GamepadKeyCodes.BUTTON_THUMBL -> context.getString(R.string.w8s_gp_key_l3)
            GamepadKeyCodes.BUTTON_THUMBR -> context.getString(R.string.w8s_gp_key_r3)
            else -> localizedGenericExtraButton(context, keyCode)
        }
        GamepadControllerProfile.XBOX,
        GamepadControllerProfile.GENERIC,
        GamepadControllerProfile.AUTO -> when (keyCode) {
            GamepadKeyCodes.BUTTON_A -> context.getString(R.string.w8s_gp_key_a)
            GamepadKeyCodes.BUTTON_B -> context.getString(R.string.w8s_gp_key_b)
            GamepadKeyCodes.BUTTON_X -> context.getString(R.string.w8s_gp_key_x)
            GamepadKeyCodes.BUTTON_Y -> context.getString(R.string.w8s_gp_key_y)
            GamepadKeyCodes.BUTTON_L1 -> context.getString(R.string.w8s_gp_key_lb)
            GamepadKeyCodes.BUTTON_R1 -> context.getString(R.string.w8s_gp_key_rb)
            GamepadKeyCodes.BUTTON_L2 -> context.getString(R.string.w8s_gp_key_lt)
            GamepadKeyCodes.BUTTON_R2 -> context.getString(R.string.w8s_gp_key_rt)
            GamepadKeyCodes.BUTTON_SELECT -> "View / Back"
            GamepadKeyCodes.BUTTON_START -> "Menu / Start"
            GamepadKeyCodes.BUTTON_THUMBL -> context.getString(R.string.w8s_gp_key_l3)
            GamepadKeyCodes.BUTTON_THUMBR -> context.getString(R.string.w8s_gp_key_r3)
            else -> localizedGenericExtraButton(context, keyCode)
        }
    }
}

@Composable
fun localizedGamepadKeyDisplayName(keyCode: Int, profile: GamepadControllerProfile): String =
    localizedGamepadKeyDisplayName(androidx.compose.ui.platform.LocalContext.current, keyCode, profile)

fun localizedGamepadLastButtonLabel(
    context: Context,
    keyCode: Int,
    profile: GamepadControllerProfile,
): String = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_UP -> context.getString(R.string.w8s_gp_dpad_up)
    KeyEvent.KEYCODE_DPAD_DOWN -> context.getString(R.string.w8s_gp_dpad_down)
    KeyEvent.KEYCODE_DPAD_LEFT -> context.getString(R.string.w8s_gp_dpad_left)
    KeyEvent.KEYCODE_DPAD_RIGHT -> context.getString(R.string.w8s_gp_dpad_right)
    else -> localizedGamepadKeyDisplayName(context, keyCode, profile)
}

private fun localizedGenericExtraButton(context: Context, keyCode: Int): String = when (keyCode) {
    GamepadKeyCodes.BUTTON_C -> context.getString(R.string.w8s_gp_key_c)
    GamepadKeyCodes.BUTTON_Z -> context.getString(R.string.w8s_gp_key_z)
    GamepadKeyCodes.BUTTON_MODE -> "Home / Mode"
    in GamepadKeyCodes.BUTTON_1..GamepadKeyCodes.BUTTON_16 ->
        context.getString(R.string.w8s_gp_key_ext, keyCode - GamepadKeyCodes.BUTTON_1 + 1)
    else -> context.getString(R.string.w8s_gp_key_hash, keyCode)
}
