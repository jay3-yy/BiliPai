package com.android.purebilibili.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.PureBiliBiliTheme
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.ProvideAppThemeConfig
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.appVerticalScroll
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.resolveAppContentDialogLayoutPolicy

@Composable
internal fun AppearanceRecipeDialog(
    recipe: AppearanceSceneRecipe,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
) {
    var candidate by rememberSaveable(recipe) { mutableStateOf(true) }
    val message = when (recipe) {
        AppearanceSceneRecipe.NATIVE_MD3 -> R.string.settings_recipe_md3
        AppearanceSceneRecipe.FLUID_MIUIX -> R.string.settings_recipe_miuix
        AppearanceSceneRecipe.LIQUID_GLASS -> R.string.settings_recipe_glass
        AppearanceSceneRecipe.MIDNIGHT_AMOLED -> R.string.settings_recipe_black
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(recipe.title) },
        contentLayout = resolveAppContentDialogLayoutPolicy(maxWidthDp = 480, minWidthDp = 0, horizontalPaddingDp = 16),
        text = {
            Column(
                Modifier.heightIn(max = (LocalConfiguration.current.screenHeightDp.dp * 0.6f).coerceAtLeast(80.dp))
                    .appVerticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppSegmentedControl(
                    options = listOf(
                        AppSegmentOption(false, stringResource(R.string.recipe_current)),
                        AppSegmentOption(true, stringResource(R.string.recipe_preview)),
                    ),
                    selectedValue = candidate,
                    modifier = Modifier.fillMaxWidth(),
                    onSelectionChange = { candidate = it },
                )
                AppText(stringResource(message), style = MaterialTheme.typography.bodyMedium)
                AppearancePreview(if (candidate) recipe else null)
            }
        },
        confirmButton = {
            AppDialogAction(onClick = onApply) { AppText(stringResource(R.string.recipe_apply)) }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) { AppText(stringResource(R.string.common_cancel)) }
        },
    )
}

@Composable
private fun AppearancePreview(recipe: AppearanceSceneRecipe?) {
    val current = rememberSettingsThemeConfiguration()
    val home = rememberSettingsHomeConfiguration()
    val style = when (recipe) {
        AppearanceSceneRecipe.FLUID_MIUIX -> AppUiStyle.MIUIX
        AppearanceSceneRecipe.NATIVE_MD3 -> AppUiStyle.MATERIAL3
        else -> current.uiStyle
    }
    val glass = when (recipe) {
        AppearanceSceneRecipe.LIQUID_GLASS -> true
        AppearanceSceneRecipe.NATIVE_MD3, AppearanceSceneRecipe.FLUID_MIUIX -> false
        else -> home.androidNativeLiquidGlassEnabled
    }
    val source = when (recipe) {
        AppearanceSceneRecipe.NATIVE_MD3, AppearanceSceneRecipe.LIQUID_GLASS -> Md3ColorSource.FOLLOW_WALLPAPER
        else -> current.md3ColorSource
    }
    val midnight = recipe == AppearanceSceneRecipe.MIDNIGHT_AMOLED
    val dark = midnight || isAppInDarkTheme()
    val config = LocalAppThemeConfig.current.copy(
        liquidGlassEnabled = glass && home.liquidGlassScenes.isEnabled(
            com.android.purebilibili.core.ui.AppLiquidGlassScene.OTHER_COMPONENTS,
        ),
    )
    PureBiliBiliTheme(
        uiStyle = style,
        themeMode = if (midnight) AppThemeMode.DARK else current.themeMode,
        darkTheme = dark,
        amoledDarkTheme = midnight || (dark && current.darkThemeStyle == DarkThemeStyle.AMOLED),
        dynamicColor = source != Md3ColorSource.CUSTOM,
        themeColorIndex = current.themeColorIndex,
        md3ColorSource = source,
        md3CustomColorHex = current.md3CustomColorHex,
        themeRoleOverrides = current.themeRoleOverrides,
        wallpaperPaletteOverrides = current.wallpaperPaletteOverrides,
        seedPaletteStyle = current.seedPaletteStyle,
        colorStyle = current.colorStyle,
        colorSpec = current.colorSpec,
        colorContrast = current.colorContrast,
        fontSizePreset = current.appFontSizePreset,
        appFontWeightPreset = current.appFontWeightPreset,
        appFontFileName = current.appFontFileName,
        appIconStyle = current.appIconStyle,
        appLineIconColor = current.appLineIconColor,
        appListItemStyle = current.appListItemStyle,
        liquidGlassEnabled = config.liquidGlassEnabled,
        themeTransitionEnabled = false,
        syncSystemBars = false,
    ) {
        ProvideAppThemeConfig(config) {
            if (recipe == AppearanceSceneRecipe.LIQUID_GLASS) {
                GlassSamplePreview(adjustable = false)
            } else {
                var selected by rememberSaveable { mutableIntStateOf(0) }
                ThemeHomePreview(
                    modifier = Modifier.clip(AppShapes.container(ContainerLevel.Card))
                        .background(AppSurfaceTokens.background()).padding(12.dp),
                    selectedNavigationIndex = selected,
                    onNavigationSelected = { selected = it },
                )
            }
        }
    }
}
