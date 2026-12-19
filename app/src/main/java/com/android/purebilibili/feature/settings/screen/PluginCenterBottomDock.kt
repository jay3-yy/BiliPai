package com.android.purebilibili.feature.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.appTextStyleWithLineHeightStyle
import com.android.purebilibili.core.ui.blur.ChromeBackdropSource
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.resolveLiquidGlassIndicatorHorizontalInsetDp
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperBackdropSource
import com.android.purebilibili.feature.home.components.DockLabelLineHeightStyle
import com.android.purebilibili.feature.home.components.FloatingBottomBar
import com.android.purebilibili.feature.home.components.FloatingBottomBarColors
import com.android.purebilibili.feature.home.components.FloatingBottomBarItem
import com.android.purebilibili.feature.home.components.FloatingBottomBarMode
import com.android.purebilibili.feature.home.components.LocalFloatingBottomBarActiveContent
import com.android.purebilibili.feature.home.components.LocalFloatingBottomBarContentColor
import com.android.purebilibili.feature.home.components.LocalFloatingBottomBarItemSelectionScale
import com.android.purebilibili.feature.home.components.LocalFloatingBottomBarSelectedContentColor
import com.android.purebilibili.feature.home.components.LocalLiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.PlainMiuixFloatingBottomBar
import com.android.purebilibili.feature.home.components.SharedFloatingBottomBarIconStyle
import com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop
import com.android.purebilibili.feature.home.components.liquid.rememberStableBackdrop
import com.android.purebilibili.feature.home.components.rememberFloatingBottomBarSelectionColors
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarDockHeight
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarIndicatorHeight
import com.android.purebilibili.feature.home.components.resolveBiliPaiBottomBarShellColor
import com.android.purebilibili.feature.home.components.resolveBiliPaiFloatingBottomBarMinWidth
import com.android.purebilibili.feature.home.components.resolveBiliPaiFloatingContainerColor
import com.android.purebilibili.feature.home.components.resolveBottomBarDarkTheme
import com.android.purebilibili.feature.home.components.resolveFloatingBottomBarLabelColor
import com.android.purebilibili.feature.home.components.resolveFloatingDockLabelFontSize
import com.android.purebilibili.feature.home.components.resolveFloatingDockLabelLineHeight
import com.android.purebilibili.feature.home.components.resolveFloatingDockRestIndicatorVerticalInsetDp
import com.android.purebilibili.feature.home.components.resolveNavigationIconSelectionLiftDp
import com.android.purebilibili.feature.home.components.shouldRenderBottomBarLiquidGlassEffects
import com.android.purebilibili.feature.home.components.shouldUsePlainMiuixFloatingBar
import top.yukonga.miuix.kmp.blur.Backdrop

internal enum class PluginCenterTab {
    BUILTIN,
    EXTERNAL,
}

internal fun resolveInitialPluginCenterTab(initialImportUrl: String?): PluginCenterTab =
    if (!initialImportUrl.isNullOrBlank()) PluginCenterTab.EXTERNAL else PluginCenterTab.BUILTIN

internal const val PLUGIN_CENTER_DOCK_BOTTOM_MARGIN_DP = 12f
internal const val PLUGIN_CENTER_DOCK_EXTRA_LIST_CLEARANCE_DP = 28f

internal fun resolvePluginCenterBottomDockWidthDp(
    containerWidthDp: Float,
    fontScale: Float = 1f,
): Float {
    if (containerWidthDp <= 0f) return resolveBiliPaiFloatingBottomBarMinWidth().value
    val edgeMarginTotal = 32f
    val minWidth = resolveBiliPaiFloatingBottomBarMinWidth().value
    val preferred = 236f * fontScale.coerceIn(1f, 1.35f)
    val maxAvailable = (containerWidthDp - edgeMarginTotal).coerceAtLeast(minWidth)
    return minOf(preferred, maxAvailable)
        .coerceAtLeast(minWidth)
        .coerceAtMost(containerWidthDp)
}

internal fun resolvePluginCenterBottomContentPaddingDp(
    hostBottomInsetDp: Float,
    dockHeightDp: Float,
): Float = hostBottomInsetDp.coerceAtLeast(0f) +
    dockHeightDp.coerceAtLeast(0f) +
    PLUGIN_CENTER_DOCK_BOTTOM_MARGIN_DP +
    PLUGIN_CENTER_DOCK_EXTRA_LIST_CLEARANCE_DP

@Composable
internal fun rememberPluginCenterDockBackdropSource(): ChromeBackdropSource? {
    val appThemeConfig = LocalAppThemeConfig.current
    val lowBlurBudget = isLowBlurBudgetForced()
    val glassSupported = shouldAllowHomeChromeLiquidGlass(Build.VERSION.SDK_INT)
    val effectiveGlassEnabled = shouldRenderBottomBarLiquidGlassEffects(
        glassEnabled = appThemeConfig.liquidGlassEnabled && glassSupported,
        forceLowBlurBudget = lowBlurBudget,
    )
    val blurEnabled = !effectiveGlassEnabled &&
        appThemeConfig.bottomBarBlurEnabled &&
        glassSupported &&
        !lowBlurBudget
    if (!effectiveGlassEnabled && !blurEnabled) return null
    val pageContainerColor = when (LocalAppUiStyle.current) {
        AppUiStyle.MIUIX -> AppSurfaceTokens.chromeBackground()
        AppUiStyle.MATERIAL3 -> AppSurfaceTokens.groupedListContainer()
    }
    val wallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    return rememberChromeBackdropSource(
        recordingEnabled = LocalChromeBackdropRecordingAllowed.current && !lowBlurBudget,
        backdropBackground = if (wallpaperVisible) Color.Unspecified else pageContainerColor,
    )
}

@Composable
internal fun rememberPluginCenterDockHeight(): Dp {
    val uiStyle = LocalAppUiStyle.current
    val appThemeConfig = LocalAppThemeConfig.current
    val lowBlurBudget = isLowBlurBudgetForced()
    val glassSupported = shouldAllowHomeChromeLiquidGlass(Build.VERSION.SDK_INT)
    val effectiveGlassEnabled = shouldRenderBottomBarLiquidGlassEffects(
        glassEnabled = appThemeConfig.liquidGlassEnabled && glassSupported,
        forceLowBlurBudget = lowBlurBudget,
    )
    val iconStyle = if (uiStyle == AppUiStyle.MIUIX) {
        SharedFloatingBottomBarIconStyle.MIUIX
    } else {
        SharedFloatingBottomBarIconStyle.MATERIAL
    }
    val selection = rememberFloatingBottomBarSelectionColors(
        glassEnabled = effectiveGlassEnabled,
        iconStyle = iconStyle,
    )
    return resolveBiliPaiBottomBarDockHeight(
        searchExpanded = false,
        nativeMiuixNavigation = selection.nativeMiuixNavigation,
    )
}

internal fun resolvePluginCenterFloatingBottomBarMode(
    effectiveGlassEnabled: Boolean,
    blurEnabled: Boolean,
    hasBackdrop: Boolean,
): FloatingBottomBarMode = when {
    // Keep glass semantics/shell during container morphs while backdrop recording is paused.
    effectiveGlassEnabled -> FloatingBottomBarMode.LiquidGlass
    blurEnabled && hasBackdrop -> FloatingBottomBarMode.Blur
    else -> FloatingBottomBarMode.None
}

@Composable
internal fun PluginCenterBottomDock(
    selectedTab: PluginCenterTab,
    onSelectTab: (PluginCenterTab) -> Unit,
    onReselectTab: (PluginCenterTab) -> Unit,
    backdropSource: ChromeBackdropSource?,
    indicatorPositionProvider: () -> Float,
    isScrollInProgressProvider: () -> Boolean,
    isPagerDraggingProvider: () -> Boolean,
    pagerTargetPositionProvider: () -> Float,
    isPagerNavigatingProvider: () -> Boolean,
    externalAlertCount: Int,
    modifier: Modifier = Modifier,
) {
    val tabs = PluginCenterTab.entries
    val selectedIndex = selectedTab.ordinal.coerceIn(0, tabs.lastIndex)
    val appThemeConfig = LocalAppThemeConfig.current
    val uiStyle = LocalAppUiStyle.current
    val lowBlurBudget = isLowBlurBudgetForced()
    val renderConfig = LocalLiquidGlassRenderConfig.current
    val glassSupported = shouldAllowHomeChromeLiquidGlass(Build.VERSION.SDK_INT)
    val effectiveGlassEnabled = shouldRenderBottomBarLiquidGlassEffects(
        glassEnabled = appThemeConfig.liquidGlassEnabled && glassSupported,
        forceLowBlurBudget = lowBlurBudget,
    )
    val blurEnabled = !effectiveGlassEnabled &&
        appThemeConfig.bottomBarBlurEnabled &&
        glassSupported &&
        !lowBlurBudget

    val contentBackdrop = backdropSource?.takeIf { it.isReady }?.backdrop
    val wallpaperBackdrop = if (LocalGlobalWallpaperBackdropVisible.current) {
        LocalGlobalWallpaperBackdropSource.current?.takeIf { it.isReady }?.backdrop
    } else {
        null
    }
    val combinedBackdrop: Backdrop? = when {
        wallpaperBackdrop != null && contentBackdrop != null ->
            rememberCombinedBackdrop(wallpaperBackdrop, contentBackdrop)
        else -> contentBackdrop ?: wallpaperBackdrop
    }
    val effectiveBackdrop = combinedBackdrop?.let { rememberStableBackdrop(it) }

    val floatingMode = resolvePluginCenterFloatingBottomBarMode(
        effectiveGlassEnabled = effectiveGlassEnabled,
        blurEnabled = blurEnabled,
        hasBackdrop = effectiveBackdrop != null,
    )
    val iconStyle = if (uiStyle == AppUiStyle.MIUIX) {
        SharedFloatingBottomBarIconStyle.MIUIX
    } else {
        SharedFloatingBottomBarIconStyle.MATERIAL
    }
    val selection = rememberFloatingBottomBarSelectionColors(
        glassEnabled = effectiveGlassEnabled,
        iconStyle = iconStyle,
    )
    val isDarkTheme = resolveBottomBarDarkTheme(AppSurfaceTokens.background())
    val shellColor = resolveBiliPaiBottomBarShellColor(
        containerColor = AppSurfaceTokens.cardContainer(),
        liquidGlassEnabled = effectiveGlassEnabled,
        darkTheme = isDarkTheme,
        liquidGlassTuning = renderConfig.tuning,
    )
    val usePlainMiuixFloatingBar = uiStyle == AppUiStyle.MIUIX && shouldUsePlainMiuixFloatingBar(
        glassEnabled = effectiveGlassEnabled,
        blurEnabled = blurEnabled,
    )
    val containerColor = resolveBiliPaiFloatingContainerColor(
        defaultColor = shellColor,
        usePlainMiuixFloatingBar = usePlainMiuixFloatingBar,
        mode = floatingMode,
        hasUiSkinDecoration = false,
    )
    val unselectedColor = lerpColor(
        selection.unselectedContent,
        AppContentColors.primaryText(),
        if (selection.themedMiuixSelection) 0f else renderConfig.tuning.contentReadabilityBoost,
    ).copy(alpha = 1f)
    val floatingColors = FloatingBottomBarColors(
        containerColor = containerColor,
        indicatorColor = selection.selectedContent,
        contentColor = unselectedColor,
        activeContentColor = selection.selectedContent,
    )
    val dockHeight = resolveBiliPaiBottomBarDockHeight(
        searchExpanded = false,
        nativeMiuixNavigation = selection.nativeMiuixNavigation,
    )
    val fontScale = LocalDensity.current.fontScale
    val builtinLabel = stringResource(R.string.plug_tab_builtin)
    val externalLabel = stringResource(R.string.plug_tab_external)
    val externalAlertDesc = if (externalAlertCount > 0) {
        stringResource(R.string.plug_tab_external_alert_desc, externalLabel, externalAlertCount)
    } else {
        externalLabel
    }

    val builtinSelectedIcon = rememberSettingsVector(
        R.drawable.ph_puzzle_piece_fill_24,
        R.drawable.ms_extension_fill_24,
    )
    val builtinUnselectedIcon = rememberSettingsVector(
        R.drawable.ph_puzzle_piece_24,
        R.drawable.ms_extension_24,
    )
    val externalSelectedIcon = rememberSettingsVector(
        R.drawable.ph_compass_fill_24,
        R.drawable.ms_grid_view_fill_24,
    )
    val externalUnselectedIcon = rememberSettingsVector(
        R.drawable.ph_compass_24,
        R.drawable.ms_grid_view_24,
    )

    val dockContent: @Composable RowScope.() -> Unit = {
        tabs.forEachIndexed { index, tab ->
            val routeSelected = index == selectedIndex
            val visualSelected = routeSelected || LocalFloatingBottomBarActiveContent.current
            val label = when (tab) {
                PluginCenterTab.BUILTIN -> builtinLabel
                PluginCenterTab.EXTERNAL -> externalLabel
            }
            val accessibilityLabel = when (tab) {
                PluginCenterTab.BUILTIN -> builtinLabel
                PluginCenterTab.EXTERNAL -> externalAlertDesc
            }
            val icon = when (tab) {
                PluginCenterTab.BUILTIN ->
                    if (visualSelected) builtinSelectedIcon else builtinUnselectedIcon
                PluginCenterTab.EXTERNAL ->
                    if (visualSelected) externalSelectedIcon else externalUnselectedIcon
            }
            val showAlertDot = tab == PluginCenterTab.EXTERNAL && externalAlertCount > 0
            FloatingBottomBarItem(
                onClick = {
                    if (routeSelected) {
                        onReselectTab(tab)
                    } else {
                        onSelectTab(tab)
                    }
                },
                selected = routeSelected,
                itemIndex = index,
                modifier = Modifier.semantics {
                    contentDescription = accessibilityLabel
                },
            ) {
                PluginCenterDockTabVisual(
                    icon = icon,
                    label = label,
                    selected = visualSelected,
                    showAlertDot = showAlertDot,
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { clip = false },
        contentAlignment = Alignment.Center,
    ) {
        val dockWidth = remember(maxWidth, fontScale) {
            resolvePluginCenterBottomDockWidthDp(
                containerWidthDp = maxWidth.value,
                fontScale = fontScale,
            ).dp
        }
        val dockModifier = Modifier
            .width(dockWidth)
            .height(dockHeight)
            .graphicsLayer { clip = false }

        if (usePlainMiuixFloatingBar) {
            PlainMiuixFloatingBottomBar(
                selectedIndex = selectedIndex,
                onSelected = { index -> tabs.getOrNull(index)?.let(onSelectTab) },
                onReselected = { onReselectTab(selectedTab) },
                tabsCount = tabs.size,
                modifier = dockModifier,
                colors = floatingColors,
                indicatorContainerColor = selection.indicatorSurface
                    ?: floatingColors.indicatorColor.copy(alpha = 0.14f),
                content = dockContent,
            )
        } else {
            val contentHorizontalPadding = when {
                effectiveGlassEnabled ->
                    resolveLiquidGlassIndicatorHorizontalInsetDp(
                        requestedInsetDp = 12f,
                        liquidGlassEnabled = true,
                    ).dp
                iconStyle == SharedFloatingBottomBarIconStyle.MIUIX ->
                    resolveFloatingDockRestIndicatorVerticalInsetDp(dockHeight.value).dp
                else -> 12.dp
            }
            FloatingBottomBar(
                selectedIndex = { selectedIndex },
                onSelected = { index -> tabs.getOrNull(index)?.let(onSelectTab) },
                onReselected = { onReselectTab(selectedTab) },
                backdrop = effectiveBackdrop,
                tabsCount = tabs.size,
                modifier = dockModifier,
                mode = floatingMode,
                contentHorizontalPadding = contentHorizontalPadding,
                colors = floatingColors,
                indicatorIdleSurfaceColorOverride = selection.indicatorSurface,
                shellHeight = dockHeight,
                indicatorHeight = resolveBiliPaiBottomBarIndicatorHeight(dockHeight),
                indicatorPositionProvider = indicatorPositionProvider,
                externalPagerMotionEffectsEnabled = true,
                isScrollInProgressProvider = isScrollInProgressProvider,
                isPagerDraggingProvider = isPagerDraggingProvider,
                pagerTargetPositionProvider = pagerTargetPositionProvider,
                isPagerNavigatingProvider = isPagerNavigatingProvider,
                liquidGlassTuning = renderConfig.tuning,
                content = dockContent,
            )
        }
    }
}

@Composable
private fun ColumnScope.PluginCenterDockTabVisual(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    showAlertDot: Boolean,
) {
    val localColor = LocalFloatingBottomBarContentColor.current
    val selectedContentColor = LocalFloatingBottomBarSelectedContentColor.current
    val contentColor = when {
        selected && selectedContentColor != Color.Unspecified -> selectedContentColor
        localColor != Color.Unspecified -> localColor
        selected -> AppContentColors.accent()
        else -> AppContentColors.secondaryText()
    }
    val selectionScale = LocalFloatingBottomBarItemSelectionScale.current
    val density = LocalDensity.current

    Box(
        modifier = Modifier.graphicsLayer {
            val scale = selectionScale()
            scaleX = scale
            scaleY = scale
            translationY = with(density) {
                -resolveNavigationIconSelectionLiftDp(scale).dp.toPx()
            }
            clip = false
        },
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        if (showAlertDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-2).dp)
                    .size(7.dp)
                    .background(MaterialTheme.colorScheme.error, CircleShape),
            )
        }
    }
    AppText(
        text = label,
        color = resolveFloatingBottomBarLabelColor(contentColor, hasSkinArtwork = false),
        fontSize = resolveFloatingDockLabelFontSize(
            showIcon = true,
            showText = true,
            fontScale = density.fontScale,
            typography = MaterialTheme.typography,
        ),
        lineHeight = resolveFloatingDockLabelLineHeight(
            showIcon = true,
            fontScale = density.fontScale,
            typography = MaterialTheme.typography,
        ),
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = appTextStyleWithLineHeightStyle(DockLabelLineHeightStyle),
    )
}
