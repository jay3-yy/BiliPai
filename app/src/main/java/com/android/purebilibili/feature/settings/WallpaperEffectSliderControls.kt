package com.android.purebilibili.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.store.HomeWallpaperEffectMode
import com.android.purebilibili.core.store.MAX_HOME_WALLPAPER_BLUR_DP
import com.android.purebilibili.core.store.MAX_HOME_WALLPAPER_DIM_PERCENT
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.AppPreferenceDivider
import com.android.purebilibili.core.ui.components.AppSlider
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.home.estimateHomeWallpaperDimPercent
import com.android.purebilibili.feature.home.resolveHomeWallpaperBackdropAppearance
import kotlin.math.roundToInt

/**
 * 首页/浏览页壁纸的实时模糊度与遮罩压暗调节面板。
 * 拖动时仅更新上层预览草稿，松手后再提交持久化，避免高频写盘与闪烁。
 */
@Composable
internal fun WallpaperBlurAndDimControls(
    effectMode: HomeWallpaperEffectMode,
    globalWallpaper: Boolean,
    isDarkTheme: Boolean,
    isDataSaverActive: Boolean,
    savedBlurDp: Float,
    savedDimPercent: Int,
    draftBlurDp: Float?,
    draftDimPercent: Int?,
    onBlurPreviewChange: (Float) -> Unit,
    onBlurCommit: () -> Unit,
    onDimPreviewChange: (Int) -> Unit,
    onDimCommit: () -> Unit,
    onResetToPreset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeBlurInput = draftBlurDp ?: savedBlurDp
    val activeDimInput = draftDimPercent ?: savedDimPercent
    val hasCustomValue = activeBlurInput >= 0f || activeDimInput >= 0
    val resolvedAppearance = resolveHomeWallpaperBackdropAppearance(
        hasWallpaper = true,
        effectMode = effectMode,
        isDarkTheme = isDarkTheme,
        isDataSaverActive = isDataSaverActive,
        globalWallpaper = globalWallpaper,
        customBlurRadiusDp = activeBlurInput,
        customDimPercent = activeDimInput,
    )
    val presetAppearance = resolveHomeWallpaperBackdropAppearance(
        hasWallpaper = true,
        effectMode = effectMode,
        isDarkTheme = isDarkTheme,
        isDataSaverActive = isDataSaverActive,
        globalWallpaper = globalWallpaper,
    )
    val blurMax = when {
        isDataSaverActive && globalWallpaper -> 8f
        isDataSaverActive -> 18f
        else -> MAX_HOME_WALLPAPER_BLUR_DP
    }
    val displayedBlur = resolvedAppearance.blurRadiusDp.coerceIn(0f, blurMax)
    val displayedDim = if (activeDimInput >= 0) {
        activeDimInput.coerceIn(0, MAX_HOME_WALLPAPER_DIM_PERCENT)
    } else {
        estimateHomeWallpaperDimPercent(presetAppearance)
    }
    val blurTitle = stringResource(R.string.appearance_wallpaper_blur_radius_title)
    val dimTitle = stringResource(R.string.appearance_wallpaper_dim_percent_title)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = blurTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppContentColors.primaryText(),
                )
                AppText(
                    text = when {
                        isDataSaverActive -> stringResource(
                            R.string.appearance_wallpaper_blur_data_saver_value,
                            displayedBlur.roundToInt(),
                            blurMax.roundToInt(),
                        )
                        activeBlurInput >= 0f -> stringResource(
                            R.string.appearance_wallpaper_blur_custom_value,
                            displayedBlur.roundToInt(),
                        )
                        else -> stringResource(
                            R.string.appearance_wallpaper_blur_preset_value,
                            displayedBlur.roundToInt(),
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AppContentColors.secondaryText(),
                )
            }
            if (hasCustomValue) {
                AppTextButton(onClick = onResetToPreset) {
                    AppText(stringResource(R.string.appearance_wallpaper_effect_reset))
                }
            }
        }
        AppSlider(
            value = displayedBlur,
            onValueChange = { value -> onBlurPreviewChange(value.roundToInt().toFloat()) },
            onValueChangeFinished = onBlurCommit,
            valueRange = 0f..blurMax,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = blurTitle },
        )

        AppPreferenceDivider(modifier = Modifier.padding(vertical = 4.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            AppText(
                text = dimTitle,
                style = MaterialTheme.typography.bodyLarge,
                color = AppContentColors.primaryText(),
            )
            AppText(
                text = if (activeDimInput >= 0) {
                    stringResource(R.string.appearance_wallpaper_dim_custom_value, displayedDim)
                } else {
                    stringResource(R.string.appearance_wallpaper_dim_preset_value, displayedDim)
                },
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
            )
        }
        AppSlider(
            value = displayedDim.toFloat(),
            onValueChange = { value -> onDimPreviewChange(value.roundToInt()) },
            onValueChangeFinished = onDimCommit,
            valueRange = 0f..MAX_HOME_WALLPAPER_DIM_PERCENT.toFloat(),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = dimTitle },
        )
    }
}
