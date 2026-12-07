package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import androidx.compose.ui.res.stringResource

internal enum class AppThemePresentationOption(
    val title: String,
    private val defaultSubtitle: String,
    val subtitleRes: Int,
) {
    MATERIAL3("Material 3", "谷歌原生", R.string.w16b_pres_m3_sub),
    MIUIX("Miuix", "澎湃原生", R.string.w16b_pres_miuix_sub);

    val subtitle: String get() = localizedString(subtitleRes, defaultSubtitle)
}

internal fun resolveActiveThemePresentation(
    uiStyle: AppUiStyle,
): AppThemePresentationOption = when (uiStyle) {
    AppUiStyle.MIUIX -> AppThemePresentationOption.MIUIX
    AppUiStyle.MATERIAL3 -> AppThemePresentationOption.MATERIAL3
}

internal fun resolveThemePresentationTarget(
    option: AppThemePresentationOption,
    currentLiquidGlassEnabled: Boolean,
): Pair<AppUiStyle, Boolean> = when (option) {
    AppThemePresentationOption.MATERIAL3 -> AppUiStyle.MATERIAL3 to currentLiquidGlassEnabled
    AppThemePresentationOption.MIUIX -> AppUiStyle.MIUIX to currentLiquidGlassEnabled
}



/**
 * 外观页「界面风格」入口：
 * 与其他设置项共用单选菜单，选项前的小样区分 Material 3 与 Miuix；
 * 切换时上报入口行中心坐标以驱动窗口快照揭示转场。
 */
@Composable
internal fun ThemePresentationPreference(
    currentUiStyle: AppUiStyle,
    liquidGlassEnabled: Boolean,
    onSelect: (targetStyle: AppUiStyle, targetGlass: Boolean, anchorInWindow: Offset) -> Unit,
) {
    val activeOption = resolveActiveThemePresentation(uiStyle = currentUiStyle)
    val options = AppThemePresentationOption.entries.map { option ->
        AppSegmentOption(option, option.title, stringResource(option.subtitleRes))
    }
    var anchorInWindow by remember { mutableStateOf(Offset.Unspecified) }

    SettingsItemAnchor("appearance.ui_style") {
        Box(
            modifier = Modifier.onGloballyPositioned { coordinates ->
                anchorInWindow = coordinates.boundsInWindow().center
            },
        ) {
            SettingsSingleChoicePreference(
                icon = rememberSettingsSemanticIcon(SettingsIconRole.UI_STYLE),
                title = stringResource(R.string.w16b_theme_pres_title),
                subtitle = activeOption.subtitle,
                options = options,
                selectedValue = activeOption,
                optionLeading = { option ->
                    SettingsOptionPreviewThumb(
                        SettingsOptionPreview.ThemeStyle(
                            miuix = option == AppThemePresentationOption.MIUIX,
                        ),
                    )
                },
                onSelectionChange = { option ->
                    val (targetStyle, targetGlass) =
                        resolveThemePresentationTarget(option, liquidGlassEnabled)
                    onSelect(targetStyle, targetGlass, anchorInWindow)
                },
            )
        }
    }
}
