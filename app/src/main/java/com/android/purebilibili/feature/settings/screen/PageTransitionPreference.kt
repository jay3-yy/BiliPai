package com.android.purebilibili.feature.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.components.AppChoiceOption
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppSingleChoiceDialog
import com.android.purebilibili.navigation3.predictiveback.BiliPaiPredictiveBackAnimationStyle as Style

internal enum class PageTransitionGroup(@StringRes val title: Int, val styles: List<Style>) {
    PLATFORM(R.string.animation_group_platform, listOf(Style.MIUIX, Style.AOSP, Style.IOS, Style.CLASSIC)),
    SLIDE(
        R.string.animation_group_slide,
        listOf(Style.RIGHT_TO_LEFT, Style.LEFT_TO_RIGHT, Style.UP_TO_DOWN, Style.DOWN_TO_UP),
    ),
    FADE(
        R.string.animation_group_fade,
        listOf(Style.FADE, Style.FADE_IN, Style.RIGHT_TO_LEFT_FADE, Style.LEFT_TO_RIGHT_FADE, Style.SHARED_AXIS),
    ),
    REVEAL(R.string.animation_group_reveal, listOf(Style.SCALE, Style.ZOOM, Style.SIZE, Style.CIRCULAR_REVEAL)),
    OFF(R.string.animation_group_off, listOf(Style.NONE, Style.NO_TRANSITION)),
}

@Composable
internal fun Style.pageTransitionLabel(): String = when (this) {
    Style.MIUIX -> "Miuix"
    Style.AOSP -> "AOSP"
    Style.IOS -> stringResource(R.string.animation_page_ios)
    Style.CLASSIC -> stringResource(R.string.animation_back_style_classic)
    Style.RIGHT_TO_LEFT -> stringResource(R.string.animation_page_right_to_left)
    Style.LEFT_TO_RIGHT -> stringResource(R.string.animation_page_left_to_right)
    Style.UP_TO_DOWN -> stringResource(R.string.animation_page_up_to_down)
    Style.DOWN_TO_UP -> stringResource(R.string.animation_page_down_to_up)
    Style.FADE -> stringResource(R.string.animation_page_fade)
    Style.FADE_IN -> stringResource(R.string.animation_page_fade_in)
    Style.RIGHT_TO_LEFT_FADE -> stringResource(R.string.animation_page_right_to_left_fade)
    Style.LEFT_TO_RIGHT_FADE -> stringResource(R.string.animation_page_left_to_right_fade)
    Style.SHARED_AXIS -> stringResource(R.string.animation_page_shared_axis)
    Style.SCALE -> stringResource(R.string.animation_back_style_scale)
    Style.ZOOM -> stringResource(R.string.animation_page_zoom)
    Style.SIZE -> stringResource(R.string.animation_page_size)
    Style.CIRCULAR_REVEAL -> stringResource(R.string.animation_page_circular_reveal)
    Style.NONE -> stringResource(R.string.animation_back_style_none)
    Style.NO_TRANSITION -> stringResource(R.string.animation_page_instant)
}

@Composable
internal fun PageTransitionPreference(selected: Style, onSelect: (Style) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.animation_back_title)
    AppPreference(
        icon = rememberSettingsSemanticIcon(SettingsIconRole.PREDICTIVE_BACK),
        title = title,
        subtitle = stringResource(R.string.animation_back_summary),
        value = selected.pageTransitionLabel(),
        onClick = { open = true },
    )
    if (!open) return

    val options = PageTransitionGroup.entries.flatMap { group ->
        group.styles.map { style ->
            val summary = when (style) {
                Style.NONE -> stringResource(R.string.animation_back_style_none_summary)
                Style.NO_TRANSITION -> stringResource(R.string.animation_page_instant_summary)
                else -> null
            }
            AppChoiceOption(style, style.pageTransitionLabel(), summary)
        }
    }
    AppSingleChoiceDialog(
        title = title,
        selectedValue = selected,
        options = options,
        sectionTitleBefore = { style ->
            PageTransitionGroup.entries.firstOrNull { it.styles.first() == style }?.let { stringResource(it.title) }
        },
        onValueSelected = { style ->
            open = false
            if (style != selected) onSelect(style)
        },
        onDismissRequest = { open = false },
    )
}
