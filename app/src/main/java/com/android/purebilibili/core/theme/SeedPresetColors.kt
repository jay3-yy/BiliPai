package com.android.purebilibili.core.theme

import androidx.compose.ui.graphics.Color
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString

/** Presets for the extended palettes; independent of persisted ThemeColors indices. */
internal val SeedPresetColors = listOf(
    Color(0xFF5CB67B), Color(0xFFFF7299), Color(0xFFF44336), Color(0xFFFF9800),
    Color(0xFFFFC107), Color(0xFFFFEB3B), Color(0xFFCDDC39), Color(0xFF8BC34A),
    Color(0xFF4CAF50), Color(0xFF009688), Color(0xFF00BCD4), Color(0xFF03A9F4),
    Color(0xFF2196F3), Color(0xFF3F51B5), Color(0xFF9C27B0), Color(0xFF673AB7),
    Color(0xFF607D8B), Color(0xFF795548), Color(0xFF9E9E9E),
)

internal val SeedPresetColorNames: List<String>
    get() = listOf(
    localizedString(R.string.w17_clr_def_green, "默认绿"), localizedString(R.string.w17_clr_pink, "粉红色"), localizedString(R.string.w9v_color_red, "红色"), localizedString(R.string.w9v_color_orange, "橙色"), localizedString(R.string.w17_clr_amber, "琥珀色"), localizedString(R.string.w9v_color_yellow, "黄色"), localizedString(R.string.w17_clr_lime, "酸橙色"), localizedString(R.string.w17_clr_light_green, "浅绿色"), localizedString(R.string.w9v_color_green, "绿色"),
    localizedString(R.string.w9v_color_cyan, "青色"), localizedString(R.string.w17_clr_teal, "蓝绿色"), localizedString(R.string.w17_clr_light_blue, "浅蓝色"), localizedString(R.string.w9v_color_blue, "蓝色"), localizedString(R.string.w17_clr_indigo, "靛蓝色"), localizedString(R.string.w9v_color_purple, "紫色"), localizedString(R.string.w17_clr_deep_purple, "深紫色"), localizedString(R.string.w17_clr_blue_grey, "蓝灰色"), localizedString(R.string.w17_clr_brown, "棕色"), localizedString(R.string.w9v_color_gray, "灰色"),
)
