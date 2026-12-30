package com.android.purebilibili.feature.home.components

import androidx.compose.foundation.focusGroup
import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.core.ui.AppSpacingTokens

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppPlatformNavigationRail
import com.android.purebilibili.core.ui.components.AppPlatformNavigationRailItem
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.resolveGlobalWallpaperProtectiveColor
import com.android.purebilibili.core.ui.rememberAppNavigationCapabilities
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.shouldUseExpandedNavigationRailForLayout
import com.android.purebilibili.core.util.rememberHapticFeedback
import dev.chrisbanes.haze.HazeState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.ViewSidebar

/**
 * 平板端侧边导航栏 - 垂直版本的 FrostedBottomBar
 */
internal fun performHomeSideBarItemTap(
    haptic: (HapticType) -> Unit,
    onClick: () -> Unit
) {
    haptic(HapticType.LIGHT)
    onClick()
}

@Composable
fun FrostedSideBar(
    currentItem: BottomNavItem = BottomNavItem.HOME,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier,
    firstItemModifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    onHomeDoubleTap: () -> Unit = {},
    onDynamicDoubleTap: () -> Unit = {},
    visibleItems: List<BottomNavItem> = listOf(
        BottomNavItem.HOME,
        BottomNavItem.DYNAMIC,
        BottomNavItem.HISTORY,
        BottomNavItem.PROFILE
    ),
    itemColorIndices: Map<String, Int> = emptyMap(),
    itemLabels: Map<String, String> = emptyMap(),
    homeSettings: com.android.purebilibili.core.store.HomeSettings = com.android.purebilibili.core.store.HomeSettings(),
    uiSkinDecoration: BottomBarUiSkinDecoration? = null,
    sidebarExpanded: Boolean = true,
    onSidebarExpandedChange: (Boolean) -> Unit = {},
    onToggleSidebar: (() -> Unit)? = null,
    onAccountSwitchClick: (() -> Unit)? = null,
    isRightSidebar: Boolean = false,
) {
    val foldPosture = LocalAppWindowAdaptiveInfo.current.posture
    if (foldPosture == AppFoldPosture.Tabletop) {
        return
    }
    val groupedModifier = modifier.focusGroup()
    val liquidGlassEnabled = com.android.purebilibili.core.ui.rememberAppChromeLiquidGlassEnabled(
        androidNativeEnabled = homeSettings.bottomDockGlassEnabled,
    )
    val renderer = resolveHomeSideBarRenderer(
        liquidGlassEnabled = liquidGlassEnabled,
        usePlatformSideRail = rememberAppNavigationCapabilities().usePlatformSideRail,
        uiStyle = com.android.purebilibili.core.theme.LocalAppUiStyle.current,
        hasUiSkinDecoration = uiSkinDecoration != null,
        hasCustomItemColors = itemColorIndices.isNotEmpty(),
    )
    ProvideBottomBarSkinMotion(uiSkinDecoration) {
        when (renderer) {
            HomeSideBarRenderer.LIQUID_GLASS -> {
                LiquidGlassSideBar(
                    currentItem = currentItem,
                    onItemClick = onItemClick,
                    modifier = groupedModifier,
                    firstItemModifier = firstItemModifier,
                    hazeState = hazeState,
                    onHomeDoubleTap = onHomeDoubleTap,
                    onDynamicDoubleTap = onDynamicDoubleTap,
                    visibleItems = visibleItems,
                    itemColorIndices = itemColorIndices,
                    itemLabels = itemLabels,
                    homeSettings = homeSettings,
                    uiSkinDecoration = uiSkinDecoration,
                    sidebarExpanded = sidebarExpanded,
                    onSidebarExpandedChange = onSidebarExpandedChange,
                    onToggleSidebar = onToggleSidebar,
                    onAccountSwitchClick = onAccountSwitchClick,
                )
            }
            HomeSideBarRenderer.MIUIX_PLATFORM -> {
                MiuixSideBar(
                    currentItem = currentItem,
                    onItemClick = onItemClick,
                    modifier = groupedModifier,
                    firstItemModifier = firstItemModifier,
                    hazeState = hazeState,
                    onHomeDoubleTap = onHomeDoubleTap,
                    onDynamicDoubleTap = onDynamicDoubleTap,
                    visibleItems = visibleItems,
                    itemLabels = itemLabels,
                    uiSkinDecoration = uiSkinDecoration,
                    sidebarExpanded = sidebarExpanded,
                    onSidebarExpandedChange = onSidebarExpandedChange,
                    onToggleSidebar = onToggleSidebar,
                    onAccountSwitchClick = onAccountSwitchClick,
                    isRightSidebar = isRightSidebar,
                )
            }
            HomeSideBarRenderer.MATERIAL3_NATIVE -> {
                MaterialSideBar(
                    currentItem = currentItem,
                    onItemClick = onItemClick,
                    visibleItems = visibleItems,
                    itemLabels = itemLabels,
                    expanded = sidebarExpanded,
                    onExpandedChange = onSidebarExpandedChange,
                    onHomeDoubleTap = onHomeDoubleTap,
                    onDynamicDoubleTap = onDynamicDoubleTap,
                    onToggleSidebar = onToggleSidebar,
                    onAccountSwitchClick = onAccountSwitchClick,
                    firstItemModifier = firstItemModifier,
                    modifier = groupedModifier,
                )
            }
            HomeSideBarRenderer.FROSTED_FALLBACK -> {
                FrostedSideBarContent(
                    currentItem = currentItem,
                    onItemClick = onItemClick,
                    modifier = groupedModifier,
                    firstItemModifier = firstItemModifier,
                    hazeState = hazeState,
                    onHomeDoubleTap = onHomeDoubleTap,
                    onDynamicDoubleTap = onDynamicDoubleTap,
                    visibleItems = visibleItems,
                    itemLabels = itemLabels,
                    uiSkinDecoration = uiSkinDecoration,
                    sidebarExpanded = sidebarExpanded,
                    onSidebarExpandedChange = onSidebarExpandedChange,
                    onToggleSidebar = onToggleSidebar,
                    onAccountSwitchClick = onAccountSwitchClick,
                    isRightSidebar = isRightSidebar,
                )
            }
        }
    }
}

@Composable
private fun MiuixSideBar(
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier,
    firstItemModifier: Modifier,
    hazeState: HazeState?,
    onHomeDoubleTap: () -> Unit,
    onDynamicDoubleTap: () -> Unit,
    visibleItems: List<BottomNavItem>,
    itemLabels: Map<String, String>,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    sidebarExpanded: Boolean,
    onSidebarExpandedChange: (Boolean) -> Unit,
    onToggleSidebar: (() -> Unit)?,
    onAccountSwitchClick: (() -> Unit)?,
    isRightSidebar: Boolean,
) {
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    val expandable = shouldUseExpandableMiuixSideBar(
        shouldUseExpandedNavigationRailForLayout(
            windowSizeClass = LocalWindowSizeClass.current,
            foldPosture = LocalAppWindowAdaptiveInfo.current.posture,
        ),
    )
    val chromeBackground = AppSurfaceTokens.surface()
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val blurIntensity = com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity()
    val backgroundAlpha = com.android.purebilibili.core.ui.blur.BlurStyles.getBackgroundAlpha(blurIntensity)
    val railColor = if (hazeState != null) {
        val rawColor = chromeBackground.copy(alpha = backgroundAlpha)
        if (globalWallpaperVisible) {
            val protectiveColor = resolveGlobalWallpaperProtectiveColor(
                baseColor = chromeBackground,
                lightAlpha = 0.70f,
                darkAlpha = 0.76f
            )
            rawColor.copy(alpha = maxOf(rawColor.alpha, protectiveColor.alpha))
        } else {
            rawColor
        }
    } else {
        chromeBackground
    }
    var lastHomeClickMs by remember { mutableLongStateOf(0L) }
    var lastDynamicClickMs by remember { mutableLongStateOf(0L) }

    // MiuixNavigationRail 的 showDivider 固定画在右边缘；侧栏靠右时关闭原生分割线，
    // 改为在贴近内容区的左边缘绘制分割线，避免在屏幕最右边缘出现多出的竖线。
    Row(modifier = Modifier.fillMaxHeight()) {
        if (isRightSidebar) {
            com.android.purebilibili.core.ui.components.AppVerticalDivider(
                modifier = Modifier.fillMaxHeight(),
            )
        }
        AppPlatformNavigationRail(
            expanded = expandable,
            initiallyExpanded = sidebarExpanded,
            onExpandedChange = onSidebarExpandedChange,
            modifier = modifier
                .fillMaxHeight()
                .then(
                    if (hazeState != null) {
                        Modifier.unifiedBlur(hazeState, shape = androidx.compose.ui.graphics.RectangleShape)
                    } else {
                        Modifier
                    }
                ),
            color = railColor,
            showDivider = !isRightSidebar,
        ) {
        visibleItems.forEachIndexed { itemIndex, item ->
            val isSelected = item == currentItem
            val itemLabel = resolveBottomNavItemLabel(item, itemLabels)
            val skinIconPath = uiSkinDecoration?.iconPathFor(item, selected = isSelected)
            val itemModifier = if (itemIndex == 0) firstItemModifier else Modifier
            val selectionTransform = rememberNavigationSelectionTransform(
                selected = isSelected,
                label = "${item.name}_miuix_side_bar",
            )
            val animatedItemModifier = itemModifier.graphicsLayer {
                scaleX = selectionTransform.scale()
                scaleY = selectionTransform.scale()
                rotationZ = selectionTransform.rotationDegrees()
            }
            val onItemTap = {
                val nowMs = SystemClock.elapsedRealtime()
                val isDynamicDoubleTap = resolveDynamicSideBarClickAction(
                    item = item,
                    nowMs = nowMs,
                    lastDynamicClickMs = lastDynamicClickMs
                )
                if (isDynamicDoubleTap) {
                    lastDynamicClickMs = 0L
                    haptic(HapticType.MEDIUM)
                    onDynamicDoubleTap()
                } else {
                    when (
                        resolveHomeSideBarClickAction(
                            item = item,
                            nowMs = nowMs,
                            lastHomeClickMs = lastHomeClickMs
                        )
                    ) {
                        HomeSideBarClickAction.HOME_DOUBLE_TAP -> {
                            lastHomeClickMs = 0L
                            haptic(HapticType.MEDIUM)
                            onHomeDoubleTap()
                        }
                        HomeSideBarClickAction.NAVIGATE -> {
                            if (item == BottomNavItem.HOME) {
                                lastHomeClickMs = nowMs
                            }
                            if (item == BottomNavItem.DYNAMIC) {
                                lastDynamicClickMs = nowMs
                            }
                            performHomeSideBarItemTap(
                                haptic = haptic,
                                onClick = { onItemClick(item) }
                            )
                        }
                    }
                }
            }

            if (shouldUseMiuixOfficialSideBarItem(skinIconPath)) {
                AppPlatformNavigationRailItem(
                    selected = isSelected,
                    onClick = onItemTap,
                    icon = resolveHomeNavigationBarIcon(item, isSelected),
                    label = itemLabel,
                    modifier = animatedItemModifier
                )
            } else {
                MiuixSideBarSkinItem(
                    selected = isSelected,
                    label = itemLabel,
                    skinIconPath = skinIconPath,
                    onClick = onItemTap,
                    modifier = animatedItemModifier
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        if (onAccountSwitchClick != null) {
            AppPlatformNavigationRailItem(
                selected = false,
                onClick = { haptic(HapticType.LIGHT); onAccountSwitchClick() },
                icon = Icons.Outlined.SwapHoriz,
                label = stringResource(R.string.home_switch_account),
            )
        }
        if (onToggleSidebar != null) {
            AppPlatformNavigationRailItem(
                selected = false,
                onClick = { haptic(HapticType.LIGHT); onToggleSidebar() },
                icon = Icons.Outlined.ViewSidebar,
                label = stringResource(R.string.home_switch_to_bottom_bar),
            )
        }
        }
    }
}

@Composable
private fun ColumnScope.MiuixSideBarSkinItem(
    selected: Boolean,
    label: String,
    skinIconPath: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = AppContentColors.accent()
    val unselectedColor = AppSurfaceTokens.onSurface().copy(alpha = 0.6f)
    val iconColor = if (selected) primaryColor else unselectedColor
    Column(
        modifier = modifier
            .padding(vertical = AppSpacingTokens.Medium)
            .size(AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Large)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides iconColor) {
            if (skinIconPath != null) {
                BottomBarSkinIcon(
                    iconPath = skinIconPath,
                    contentDescription = label,
                    selected = selected,
                    size = resolveBottomBarMiuixSkinDockIconSize()
                )
            }
        }
        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
        AppText(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = MaterialTheme.typography.labelSmall.fontSize,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = iconColor
        )
    }
}

@Composable
private fun FrostedSideBarBlendedMaterialIcon(
    item: BottomNavItem,
    selected: Boolean,
    contentDescription: String?,
    contentColor: Color,
) {
    val selectedAlpha = if (selected) 1f else 0f
    Box {
        AppIcon(
            imageVector = resolveMaterialBottomBarIcon(item, selected = false),
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.alpha(1f - selectedAlpha),
        )
        AppIcon(
            imageVector = resolveMaterialBottomBarIcon(item, selected = true),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.alpha(selectedAlpha),
        )
    }
}

@Composable
private fun FrostedSideBarContent(
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier,
    firstItemModifier: Modifier,
    hazeState: HazeState?,
    onHomeDoubleTap: () -> Unit,
    onDynamicDoubleTap: () -> Unit,
    visibleItems: List<BottomNavItem>,
    itemLabels: Map<String, String>,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    sidebarExpanded: Boolean,
    onSidebarExpandedChange: (Boolean) -> Unit,
    onToggleSidebar: (() -> Unit)?,
    onAccountSwitchClick: (() -> Unit)?,
    isRightSidebar: Boolean,
) {
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    var lastHomeClickMs by remember { mutableLongStateOf(0L) }
    var lastDynamicClickMs by remember { mutableLongStateOf(0L) }
    val canExpand = shouldUseExpandedNavigationRailForLayout(
        windowSizeClass = LocalWindowSizeClass.current,
        foldPosture = LocalAppWindowAdaptiveInfo.current.posture,
    )
    val isExpanded = canExpand && sidebarExpanded
    val blurIntensity = com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity()
    val backgroundAlpha = com.android.purebilibili.core.ui.blur.BlurStyles.getBackgroundAlpha(blurIntensity)
    val chromeBackground = AppSurfaceTokens.chromeBackground()
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val sideBarContainerColor = if (hazeState != null) {
        val rawColor = chromeBackground.copy(alpha = backgroundAlpha)
        if (globalWallpaperVisible) {
            val protectiveColor = resolveGlobalWallpaperProtectiveColor(
                baseColor = chromeBackground,
                lightAlpha = 0.70f,
                darkAlpha = 0.76f
            )
            rawColor.copy(alpha = maxOf(rawColor.alpha, protectiveColor.alpha))
        } else {
            rawColor
        }
    } else {
        chromeBackground.copy(alpha = 0.95f)
    }

    val collapsedWidth = AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.DoubleExtraLarge
    val sideBarWidth by animateDpAsState(
        targetValue = if (isExpanded) 196.dp else collapsedWidth,
        animationSpec = AppMotionTokens.standardSpec(),
        label = "frostedSideBarWidth",
    )

    val contentFacingDividerColor = if (hazeState != null) {
        AppContentColors.primaryText().copy(alpha = 0.1f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
    }

    AppSurface(
        modifier = modifier
            .width(sideBarWidth)
            .fillMaxHeight()
            .then(
                if (hazeState != null) {
                    Modifier.unifiedBlur(hazeState, shape = androidx.compose.ui.graphics.RectangleShape)
                } else {
                    Modifier.background(chromeBackground)
                }
            )
            .drawBehind {
                val strokeWidth = (AppSpacingTokens.Micro / 4).toPx()
                val edgeX = if (isRightSidebar) strokeWidth / 2f else size.width - strokeWidth / 2f
                drawLine(
                    color = contentFacingDividerColor,
                    start = Offset(edgeX, 0f),
                    end = Offset(edgeX, size.height),
                    strokeWidth = strokeWidth,
                )
            },
        shape = androidx.compose.ui.graphics.RectangleShape,
        color = sideBarContainerColor,
        border = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
                .padding(vertical = AppSpacingTokens.Large),
            horizontalAlignment = if (isExpanded) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            if (canExpand) {
                Box(
                    modifier = Modifier
                        .padding(
                            start = if (isExpanded) 14.dp else 0.dp,
                            bottom = AppSpacingTokens.Medium,
                        )
                        .size(AppChromeSizeTokens.MinimumTouchTarget)
                        .clip(AppShapes.container(ContainerLevel.Card))
                        .clickable {
                            haptic(HapticType.LIGHT)
                            onSidebarExpandedChange(!sidebarExpanded)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        imageVector = Icons.Outlined.ViewSidebar,
                        contentDescription = stringResource(
                            if (isExpanded) R.string.home_collapse_sidebar_desc else R.string.home_expand_sidebar_desc
                        ),
                        tint = AppContentColors.secondaryText(),
                        modifier = Modifier.size(AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = if (isExpanded) Alignment.Start else Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isExpanded) 6.dp else AppSpacingTokens.Medium),
            ) {
            visibleItems.forEachIndexed { itemIndex, item ->
                val isSelected = item == currentItem
                val itemLabel = resolveBottomNavItemLabel(item, itemLabels)

                val primaryColor = AppContentColors.accent()
                val unselectedColor = AppContentColors.primaryText().copy(alpha = 0.65f)
                val skinIconPath = uiSkinDecoration?.iconPathFor(item, selected = isSelected)
                val selectionTransform = rememberNavigationSelectionTransform(
                    selected = isSelected,
                    label = "${item.name}_md3_side_bar",
                )

                val iconColor by animateColorAsState(
                    targetValue = if (isSelected) primaryColor else unselectedColor,
                    animationSpec = AppMotionTokens.standardSpec(),
                    label = "iconColor"
                )
                val itemBgColor by animateColorAsState(
                    targetValue = if (isSelected) primaryColor.copy(alpha = 0.13f) else Color.Transparent,
                    animationSpec = AppMotionTokens.standardSpec(),
                    label = "frostedSideBarItemBg"
                )
                val triggerItemClick = {
                    val nowMs = SystemClock.elapsedRealtime()
                    val isDynamicDoubleTap = resolveDynamicSideBarClickAction(
                        item = item,
                        nowMs = nowMs,
                        lastDynamicClickMs = lastDynamicClickMs
                    )
                    if (isDynamicDoubleTap) {
                        lastDynamicClickMs = 0L
                        haptic(HapticType.MEDIUM)
                        onDynamicDoubleTap()
                    } else {
                        when (
                            resolveHomeSideBarClickAction(
                                item = item,
                                nowMs = nowMs,
                                lastHomeClickMs = lastHomeClickMs,
                            )
                        ) {
                            HomeSideBarClickAction.HOME_DOUBLE_TAP -> {
                                lastHomeClickMs = 0L
                                haptic(HapticType.MEDIUM)
                                onHomeDoubleTap()
                            }
                            HomeSideBarClickAction.NAVIGATE -> {
                                if (item == BottomNavItem.HOME) {
                                    lastHomeClickMs = nowMs
                                }
                                if (item == BottomNavItem.DYNAMIC) {
                                    lastDynamicClickMs = nowMs
                                }
                                performHomeSideBarItemTap(
                                    haptic = haptic,
                                    onClick = { onItemClick(item) }
                                )
                            }
                        }
                    }
                }

                val itemShape = AppShapes.container(ContainerLevel.Card)
                val iconSlot: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier.graphicsLayer {
                            scaleX = selectionTransform.scale()
                            scaleY = selectionTransform.scale()
                            rotationZ = selectionTransform.rotationDegrees()
                        }
                    ) {
                        CompositionLocalProvider(LocalContentColor provides iconColor) {
                            if (skinIconPath != null) {
                                BottomBarSkinIcon(
                                    iconPath = skinIconPath,
                                    contentDescription = itemLabel,
                                    selected = isSelected,
                                    size = resolveBottomBarMiuixSkinDockIconSize()
                                )
                            } else {
                                FrostedSideBarBlendedMaterialIcon(
                                    item = item,
                                    selected = isSelected,
                                    contentDescription = itemLabel,
                                    contentColor = iconColor,
                                )
                            }
                        }
                    }
                }

                if (isExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .heightIn(min = 48.dp)
                            .clip(itemShape)
                            .background(itemBgColor)
                            .then(if (itemIndex == 0) firstItemModifier else Modifier)
                            .clickable(onClick = triggerItemClick)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        iconSlot()
                        AppText(
                            text = itemLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = iconColor,
                            maxLines = 1,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .width(64.dp)
                            .heightIn(min = 56.dp)
                            .clip(itemShape)
                            .background(itemBgColor)
                            .then(if (itemIndex == 0) firstItemModifier else Modifier)
                            .clickable(onClick = triggerItemClick)
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        iconSlot()
                        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                        AppText(
                            text = itemLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = iconColor,
                            maxLines = 1,
                        )
                    }
                }
            }
            }

            Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))

            if (onAccountSwitchClick != null) {
                SideBarAccountSwitchButton(
                    onClick = onAccountSwitchClick,
                    tint = AppContentColors.secondaryText().copy(alpha = 0.78f),
                    modifier = if (isExpanded) Modifier.padding(start = 14.dp) else Modifier,
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
            }

            if (onToggleSidebar != null) {
                val sidebarLabel = stringResource(R.string.sidebar_toggle)
                Box(
                    modifier = Modifier
                        .then(if (isExpanded) Modifier.padding(start = 14.dp) else Modifier)
                        .size(AppChromeSizeTokens.MinimumTouchTarget)
                        .clip(AppShapes.container(ContainerLevel.Card))
                        .clickable {
                            haptic(HapticType.LIGHT)
                            onToggleSidebar()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(
                        Icons.Outlined.ViewSidebar,
                        contentDescription = sidebarLabel,
                        tint = AppContentColors.secondaryText().copy(alpha = 0.78f),
                        modifier = Modifier.size(AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro)
                    )
                }
            }
        }
    }
}

@Composable
private fun SideBarAccountSwitchButton(
    onClick: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION)
    Box(
        modifier = modifier
            .size(AppChromeSizeTokens.MinimumTouchTarget)
            .clip(AppShapes.container(ContainerLevel.Card))
            .clickable {
                haptic(HapticType.LIGHT)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            Icons.Outlined.SwapHoriz,
            contentDescription = stringResource(R.string.home_switch_account),
            tint = tint,
            modifier = Modifier.size(AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro),
        )
    }
}
