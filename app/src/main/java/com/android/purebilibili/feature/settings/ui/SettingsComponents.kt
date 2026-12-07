package com.android.purebilibili.feature.settings

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.purebilibili.core.ui.blur.BlurIntensity
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.R
import com.android.purebilibili.core.util.localizedString
import androidx.compose.ui.res.stringResource

@Composable
fun BlurIntensitySelector(
    selectedIntensity: BlurIntensity,
    onIntensityChange: (BlurIntensity) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsSingleChoicePreference(
        title = stringResource(R.string.w16a_dir_blur_intensity),
        subtitle = when (selectedIntensity) {
            BlurIntensity.THIN -> localizedString(R.string.w16b_blur_light_desc, "轻微淡化背景，效果自然且更省性能（推荐）")
            BlurIntensity.APPLE_DOCK -> localizedString(R.string.w16b_blur_heavy_desc, "大幅淡化背景，前景内容最突出")
            BlurIntensity.THICK -> localizedString(R.string.w16b_blur_med_desc, "适度淡化背景，兼顾层次与可读性")
        },
        options = listOf(
            AppSegmentOption(BlurIntensity.THIN, localizedString(R.string.w16b_blur_light, "轻度")),
            AppSegmentOption(BlurIntensity.THICK, localizedString(R.string.w16b_blur_medium, "中度")),
            AppSegmentOption(BlurIntensity.APPLE_DOCK, localizedString(R.string.w16b_blur_heavy, "重度")),
        ),
        selectedValue = selectedIntensity,
        modifier = modifier,
        icon = rememberSettingsSemanticIcon(SettingsIconRole.BLUR_INTENSITY),
        iconTint = AppContentColors.secondaryText(),
        onSelectionChange = onIntensityChange,
    )
}
