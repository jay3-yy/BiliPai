package com.android.purebilibili.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppChoiceOption
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppGlassMenu
import com.android.purebilibili.core.ui.components.AppGlassMenuPlacement
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppPreference
import com.android.purebilibili.core.ui.components.AppSingleChoiceDialog
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appGlassMenuAvailable
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource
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
    val currentLabel = selected.pageTransitionLabel()
    val popupSource = rememberAppGlassMenuSource()
    val glassAvailable = appGlassMenuAvailable()
    AppPreference(
        icon = rememberSettingsSemanticIcon(SettingsIconRole.PREDICTIVE_BACK),
        title = title,
        subtitle = stringResource(R.string.animation_back_summary),
        value = currentLabel.takeUnless { glassAvailable },
        showChevron = !glassAvailable,
        onClick = { open = true },
        trailingContent = if (glassAvailable) {
            {
                Row(
                    modifier = Modifier
                        .widthIn(max = 160.dp)
                        .appGlassMenuSource(popupSource, onOpen = { open = true }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppText(
                        text = currentLabel,
                        color = AppContentColors.secondaryText(),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    AppIcon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                        contentDescription = null,
                        tint = AppContentColors.secondaryText().copy(alpha = 0.72f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        } else null,
    )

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
    val scrollState = rememberScrollState()
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.7f).dp
    val glassHandled = AppGlassMenu(
        expanded = open,
        onDismissRequest = { open = false },
        title = title,
        placement = AppGlassMenuPlacement.ANCHOR_END,
        source = popupSource,
        minWidth = 260.dp,
        maxWidth = 360.dp,
        maxHeight = maxHeight,
        scrollState = scrollState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        ) {
            options.forEach { option ->
                PageTransitionGroup.entries.firstOrNull { it.styles.first() == option.value }?.let { group ->
                    AppText(
                        text = stringResource(group.title),
                        style = MaterialTheme.typography.labelLarge,
                        color = AppContentColors.accent(),
                        modifier = Modifier
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                            .semantics { heading() },
                    )
                }
                val isSelected = option.value == selected
                AppDropdownMenuItem(
                    text = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AppText(
                                text = option.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) AppContentColors.accent() else AppContentColors.primaryText(),
                            )
                            option.description?.let { description ->
                                Spacer(modifier = Modifier.height(2.dp))
                                AppText(
                                    text = description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AppContentColors.secondaryText(),
                                )
                            }
                        }
                    },
                    trailingIcon = if (isSelected) {
                        {
                            AppIcon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = AppContentColors.accent(),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else null,
                    selected = isSelected,
                    onClick = {
                        open = false
                        if (option.value != selected) onSelect(option.value)
                    },
                )
            }
        }
    }

    if (open && !glassHandled) {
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
}
