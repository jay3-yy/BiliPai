package com.android.purebilibili.feature.home.components

import android.os.SystemClock
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.ViewSidebar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.android.purebilibili.R
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.AppActionHaptics
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion
import com.android.purebilibili.core.ui.animation.liquidWobbleEdgeTranslationPx
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleX
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleY
import com.android.purebilibili.core.ui.animation.rememberLiquidIndicatorWobble
import com.android.purebilibili.core.ui.animation.resolveLiquidIndicatorRecoilStretch
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.isAppInDarkTheme
import com.android.purebilibili.core.ui.liquidglass.optical.drawGlassEdgeStroke
import com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier
import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperBackdropSource
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.core.util.shouldUseExpandedNavigationRailForLayout
import com.android.purebilibili.feature.home.LocalHomeWallpaperBackdrop
import com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop
import com.android.purebilibili.feature.home.components.miuix.DampedDragAnimation
import com.android.purebilibili.feature.home.components.miuix.DampedDragTrackingMode
import com.android.purebilibili.feature.home.components.miuix.InteractiveHighlight
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * 平板/大屏首页液态玻璃侧向 Dock：
 * - 同时兼容 MD3 与 Miuix 图标族与文字风格，收起/展开两种形态均使用统一液态玻璃壳体；
 * - 指示器支持点击弹簧滑动、纵向直接拖动、跨档单次触觉与边界自动滚动；
 * - 静止时不开启内容离屏录制，仅在拖动/滑动过渡时激活前景折射透镜，降低前台开销。
 */
@Composable
internal fun LiquidGlassSideBar(
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    modifier: Modifier,
    firstItemModifier: Modifier,
    hazeState: HazeState?,
    onHomeDoubleTap: () -> Unit,
    onDynamicDoubleTap: () -> Unit,
    visibleItems: List<BottomNavItem>,
    itemColorIndices: Map<String, Int>,
    itemLabels: Map<String, String>,
    homeSettings: HomeSettings,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    sidebarExpanded: Boolean,
    onSidebarExpandedChange: (Boolean) -> Unit,
    onToggleSidebar: (() -> Unit)?,
    onAccountSwitchClick: (() -> Unit)?,
) {
    val uiStyle = LocalAppUiStyle.current
    val density = LocalDensity.current
    val haptic = rememberHapticFeedback(AppHapticScene.NAVIGATION)
    val canExpand = shouldUseExpandedNavigationRailForLayout(
        windowSizeClass = LocalWindowSizeClass.current,
        foldPosture = LocalAppWindowAdaptiveInfo.current.posture,
    )
    val isExpanded = canExpand && sidebarExpanded
    val geometry = remember(isExpanded, density.fontScale) {
        resolveSideBarLiquidGeometry(isExpanded = isExpanded, fontScale = density.fontScale)
    }
    val outerWidth by animateDpAsState(
        targetValue = geometry.outerWidthDp.dp,
        animationSpec = AppMotionTokens.standardSpec(),
        label = "liquidGlassSideBarWidth",
    )

    val reduceMotion = LocalSystemReduceMotion.current
    val visualWorkAllowed = LocalVisualWorkAllowed.current
    val animate = visualWorkAllowed && !reduceMotion && LocalComponentMotionEnabled.current
    val railGate = rememberDecorativeAnimationGate(
        respectComponentMotion = false,
        respectSystemReduceMotion = false,
    )
    val qualityTier = LocalGlassQualityTier.current.value
    val recordGlass = visualWorkAllowed &&
        LocalChromeBackdropRecordingAllowed.current &&
        !isLowBlurBudgetForced() &&
        qualityTier.allowsRealtimeBackdrop

    val isDarkTheme = isAppInDarkTheme()
    val liquidGlassTuning = remember(
        homeSettings.liquidGlassProgress,
        homeSettings.liquidGlassAdvancedSettings,
        homeSettings.liquidGlassReadabilityMode,
    ) {
        resolveLiquidGlassTuning(
            homeSettings.liquidGlassProgress,
            homeSettings.liquidGlassAdvancedSettings,
            homeSettings.liquidGlassReadabilityMode,
        )
    }
    val tuning = resolveAndroidNativeBottomBarTuning(
        blurEnabled = recordGlass,
        darkTheme = isDarkTheme,
    )
    val baseSurfaceColor = if (uiStyle == AppUiStyle.MIUIX) {
        AppSurfaceTokens.surfaceContainer()
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val rawContainerColor = resolveAndroidNativeFloatingBottomBarContainerColor(
        surfaceColor = baseSurfaceColor,
        tuning = tuning,
        glassEnabled = recordGlass,
        blurEnabled = recordGlass || hazeState != null,
        blurIntensity = currentUnifiedBlurIntensity(),
        liquidGlassPreset = homeSettings.bottomBarLiquidGlassPreset,
        liquidGlassTuning = liquidGlassTuning,
        globalWallpaperVisible = globalWallpaperVisible,
    )
    val containerColor = resolveBiliPaiBottomBarShellColor(
        containerColor = rawContainerColor,
        liquidGlassEnabled = recordGlass,
        darkTheme = isDarkTheme,
        liquidGlassTuning = liquidGlassTuning,
    )

    val globalWallpaperSource = LocalGlobalWallpaperBackdropSource.current
    val wallpaperBackdrop = if (recordGlass) {
        globalWallpaperSource?.takeIf { globalWallpaperVisible && it.isReady }?.backdrop
            ?: LocalHomeWallpaperBackdrop.current
    } else null
    val fallbackPageSource = if (recordGlass && wallpaperBackdrop == null) {
        rememberChromeBackdropSource(drawContentToScreen = false)
    } else null
    val sampledPageBackdrop = wallpaperBackdrop ?: fallbackPageSource?.backdrop

    val shellShape: Shape = if (isExpanded) {
        RoundedCornerShape(geometry.shellCornerRadiusDp.dp)
    } else {
        GlassCapsuleShape
    }
    val indicatorShape: Shape = GlassCapsuleShape
    val iconStyle = if (uiStyle == AppUiStyle.MIUIX) {
        SharedFloatingBottomBarIconStyle.MIUIX
    } else {
        SharedFloatingBottomBarIconStyle.MATERIAL
    }
    val selection = rememberFloatingBottomBarSelectionColors(
        glassEnabled = recordGlass,
        iconStyle = iconStyle,
        hasSkinDecoration = uiSkinDecoration != null,
    )
    val readableContentColor = AppContentColors.primaryText()
    val selectedBaseColor = selection.selectedContent
    val unselectedColor = lerpColor(
        selection.unselectedContent,
        readableContentColor,
        if (selection.themedMiuixSelection) 0f else liquidGlassTuning.contentReadabilityBoost,
    ).copy(alpha = 1f)

    var lastHomeClickMs by remember { mutableLongStateOf(0L) }
    var lastDynamicClickMs by remember { mutableLongStateOf(0L) }
    val handleItemTap: (BottomNavItem) -> Unit = { item ->
        val nowMs = SystemClock.elapsedRealtime()
        val isDynamicDoubleTap = resolveDynamicSideBarClickAction(
            item = item,
            nowMs = nowMs,
            lastDynamicClickMs = lastDynamicClickMs,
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
                    if (item == BottomNavItem.HOME) lastHomeClickMs = nowMs
                    if (item == BottomNavItem.DYNAMIC) lastDynamicClickMs = nowMs
                    performHomeSideBarItemTap(haptic = haptic) { onItemClick(item) }
                }
            }
        }
    }

    val scope = rememberCoroutineScope()
    val selectedIndex = visibleItems.indexOf(currentItem)
    val itemCount = visibleItems.size
    val lastIndex = (itemCount - 1).coerceAtLeast(0)
    val slotHeightPx = with(density) { geometry.itemSlotHeightDp.dp.toPx() }
    val touchSlopSlots = LocalViewConfiguration.current.touchSlop / slotHeightPx.coerceAtLeast(1f)
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestItems by rememberUpdatedState(visibleItems)
    val latestOnItemClick by rememberUpdatedState(onItemClick)
    val latestHaptic by rememberUpdatedState(haptic)
    val hapticsEnabled by rememberUpdatedState(LocalAppThemeConfig.current.hapticFeedbackEnabled)
    val gestureHaptics = remember(itemCount) { LiquidDockHapticPolicy() }
    val dragHighlight = if (recordGlass && animate) {
        remember(scope) {
            InteractiveHighlight(
                animationScope = scope,
                pressProgressProvider = { 0f },
                continuousCorners = true,
            )
        }
    } else null
    val latestDragHighlight by rememberUpdatedState(dragHighlight)

    val indicator = remember(scope, itemCount, slotHeightPx, touchSlopSlots, recordGlass, animate) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = latestSelectedIndex.coerceAtLeast(0).toFloat(),
            valueRange = 0f..lastIndex.toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = if (recordGlass) FloatingBottomBarPressedScale else 52f / 56f,
            trackingMode = DampedDragTrackingMode.DIRECT,
            useMiuixIndicatorMotion = recordGlass && animate,
            animateGestureFeedback = animate,
            onDragStarted = { point ->
                latestDragHighlight?.start(point)
                if (recordGlass) gestureHaptics.start(targetValue, itemCount, touchSlopSlots)
            },
            onDrag = { _, amount ->
                latestDragHighlight?.let { it.updatePosition(it.currentPosition + amount) }
                val next = dragBySlotExtent(amount.y, slotHeightPx)
                if (recordGlass && gestureHaptics.update(next, SystemClock.uptimeMillis()) && hapticsEnabled) {
                    latestHaptic(HapticType.GESTURE_STEP)
                }
            },
            onDragStopped = {
                latestDragHighlight?.release()
                val target = settleSelection()
                val hadFeedback = gestureHaptics.finish()
                if (target != latestSelectedIndex) {
                    latestItems.getOrNull(target)?.let { item ->
                        if (recordGlass && hadFeedback) {
                            AppActionHaptics.runWithoutAdditionalFeedback { latestOnItemClick(item) }
                        } else {
                            latestOnItemClick(item)
                        }
                    }
                }
            },
            onDragCancelled = {
                latestDragHighlight?.release()
                gestureHaptics.finish()
                if (latestSelectedIndex >= 0) {
                    val target = latestSelectedIndex.toFloat()
                    if (animate) animateToValue(target, animatePress = false) else snapTo(target)
                }
            },
        )
    }

    val dragActive = railGate.interactiveVisible && selectedIndex >= 0 && itemCount > 1
    LaunchedEffect(indicator, dragActive, dragHighlight) {
        if (!dragActive) {
            indicator.cancelDrag(resetIdleFeedback = true)
            gestureHaptics.finish()
            dragHighlight?.cancel()
        }
    }
    LaunchedEffect(indicator, selectedIndex, animate, railGate.active) {
        if (selectedIndex < 0) return@LaunchedEffect
        val target = selectedIndex.toFloat()
        if (!indicator.isDragging && indicator.targetValue != target) {
            if (animate && railGate.active) {
                indicator.animateToValue(target, animatePress = recordGlass)
            } else {
                indicator.snapTo(target)
            }
        }
    }

    val globalDragFeedbackEnabled = LocalAppThemeConfig.current.globalDragFeedbackEnabled
    val shellBloomDp = resolveCompactDockPressBloomDp(geometry.shellWidthDp) * DOCK_SHELL_ELASTIC_GAIN
    val shellDeformation: (GraphicsLayerScope.() -> Unit)? = remember(shellBloomDp, indicator, animate, railGate.active) {
        if (animate && railGate.active) {
            {
                scaleY = resolveVerticalDockShellStretchScale(
                    size.height,
                    shellBloomDp.dp.toPx(),
                    indicator.pressProgress,
                )
            }
        } else null
    }
    val dragShiftModifier = if (dragHighlight != null && globalDragFeedbackEnabled && animate) {
        Modifier.graphicsLayer {
            translationX = resolveDockDragTranslationPx(
                crossAxisExtentPx = geometry.shellWidthDp.dp.toPx(),
                dragPx = dragHighlight.offset.x,
            )
            // 与横向底栏对齐：竖向拖动指示器时整条侧栏沿主轴跟随微移（上限 4dp），松手弹性归位。
            translationY = resolveSharedLiquidIndicatorPanelOffsetPx(
                dragOffsetPx = dragHighlight.offset.y,
                dockWidthPx = size.height,
                maxOffsetPx = AppSpacingTokens.ExtraSmall.toPx(),
            )
        }
    } else Modifier

    Box(
        modifier = modifier
            .width(outerWidth)
            .fillMaxHeight()
            .then(railGate.modifier)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))
            .padding(
                horizontal = geometry.shellHorizontalPaddingDp.dp,
                vertical = AppSpacingTokens.Medium,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (fallbackPageSource != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(fallbackPageSource.modifier)
                    .background(AppSurfaceTokens.background()),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(dragShiftModifier),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .biliPaiFloatingDockShell(
                        backdrop = sampledPageBackdrop,
                        containerColor = containerColor,
                        pressProgress = 0f,
                        shape = shellShape,
                        enabled = sampledPageBackdrop != null,
                        blurEnabled = sampledPageBackdrop == null && hazeState != null,
                        hazeState = hazeState,
                        liquidGlassTuning = liquidGlassTuning,
                        interactionLayerBlock = shellDeformation,
                        readabilitySurfaceColor = AppSurfaceTokens.background(),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shellShape)
                    .padding(vertical = geometry.shellVerticalPaddingDp.dp),
                horizontalAlignment = if (isExpanded) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                if (canExpand) {
                    LiquidGlassSideBarActionButton(
                        icon = Icons.Outlined.ViewSidebar,
                        contentDescription = stringResource(
                            if (isExpanded) R.string.home_collapse_sidebar_desc
                            else R.string.home_expand_sidebar_desc
                        ),
                        label = if (isExpanded) stringResource(R.string.home_collapse_sidebar_desc) else null,
                        tint = AppContentColors.secondaryText(),
                        isExpanded = isExpanded,
                        onClick = {
                            haptic(HapticType.LIGHT)
                            onSidebarExpandedChange(!sidebarExpanded)
                        },
                    )
                    Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
                }

                LiquidGlassSideBarTrack(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    items = visibleItems,
                    selectedIndex = selectedIndex,
                    itemLabels = itemLabels,
                    itemColorIndices = itemColorIndices,
                    uiStyle = uiStyle,
                    uiSkinDecoration = uiSkinDecoration,
                    isExpanded = isExpanded,
                    geometry = geometry,
                    indicatorShape = indicatorShape,
                    shellShape = shellShape,
                    indicator = indicator,
                    dragActive = dragActive,
                    recordGlass = recordGlass,
                    animate = animate,
                    motionGateActive = railGate.active,
                    isDarkTheme = isDarkTheme,
                    qualityAllowsRefraction = qualityTier.allowsRefraction,
                    sampledPageBackdrop = sampledPageBackdrop,
                    containerColor = containerColor,
                    liquidGlassTuning = liquidGlassTuning,
                    selectedBaseColor = selectedBaseColor,
                    unselectedColor = unselectedColor,
                    firstItemModifier = firstItemModifier,
                    gestureHaptics = gestureHaptics,
                    hapticsEnabled = hapticsEnabled,
                    onHapticStep = { latestHaptic(HapticType.GESTURE_STEP) },
                    onItemTap = handleItemTap,
                )

                if (onAccountSwitchClick != null || onToggleSidebar != null) {
                    Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
                }
                if (onAccountSwitchClick != null) {
                    LiquidGlassSideBarActionButton(
                        icon = Icons.Outlined.SwapHoriz,
                        contentDescription = stringResource(R.string.home_switch_account),
                        label = if (isExpanded) stringResource(R.string.home_switch_account) else null,
                        tint = AppContentColors.secondaryText().copy(alpha = 0.82f),
                        isExpanded = isExpanded,
                        onClick = {
                            haptic(HapticType.LIGHT)
                            onAccountSwitchClick()
                        },
                    )
                }
                if (onToggleSidebar != null) {
                    Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                    LiquidGlassSideBarActionButton(
                        icon = Icons.Outlined.ViewSidebar,
                        contentDescription = stringResource(R.string.home_switch_to_bottom_bar),
                        label = if (isExpanded) stringResource(R.string.home_switch_to_bottom_bar) else null,
                        tint = AppContentColors.secondaryText().copy(alpha = 0.82f),
                        isExpanded = isExpanded,
                        onClick = {
                            haptic(HapticType.LIGHT)
                            onToggleSidebar()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassSideBarTrack(
    modifier: Modifier,
    items: List<BottomNavItem>,
    selectedIndex: Int,
    itemLabels: Map<String, String>,
    itemColorIndices: Map<String, Int>,
    uiStyle: AppUiStyle,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    isExpanded: Boolean,
    geometry: SideBarLiquidGeometry,
    indicatorShape: Shape,
    shellShape: Shape,
    indicator: DampedDragAnimation,
    dragActive: Boolean,
    recordGlass: Boolean,
    animate: Boolean,
    motionGateActive: Boolean,
    isDarkTheme: Boolean,
    qualityAllowsRefraction: Boolean,
    sampledPageBackdrop: Backdrop?,
    containerColor: Color,
    liquidGlassTuning: LiquidGlassTuning,
    selectedBaseColor: Color,
    unselectedColor: Color,
    firstItemModifier: Modifier,
    gestureHaptics: LiquidDockHapticPolicy,
    hapticsEnabled: Boolean,
    onHapticStep: () -> Unit,
    onItemTap: (BottomNavItem) -> Unit,
) {
    val density = LocalDensity.current
    val scrollState: ScrollState = rememberScrollState()
    val slotHeightPx = with(density) { geometry.itemSlotHeightDp.dp.toPx() }
    val lastIndex = (items.size - 1).coerceAtLeast(0)

    val edgeScrollEnabled = dragActive && !LocalSystemReduceMotion.current
    LaunchedEffect(indicator, edgeScrollEnabled, scrollState, slotHeightPx, density) {
        if (!edgeScrollEnabled) return@LaunchedEffect
        scrollState.scrollDockWhileDragging(
            density = density,
            isDragging = { indicator.isDragging },
            slotExtentPx = { slotHeightPx },
            slotCenterInContentPx = { slot -> (indicator.targetValue + 0.5f) * slot },
            viewportExtentPx = { scrollState.viewportSize.toFloat() },
        ) { consumed, slot ->
            val next = indicator.dragBySlotExtent(consumed, slot)
            if (recordGlass && gestureHaptics.update(next, SystemClock.uptimeMillis()) && hapticsEnabled) {
                onHapticStep()
            }
        }
    }

    LaunchedEffect(selectedIndex, scrollState, slotHeightPx) {
        if (selectedIndex < 0) return@LaunchedEffect
        val viewportSize = snapshotFlow { scrollState.viewportSize }.first { it > 0 }
        val top = (selectedIndex * slotHeightPx).roundToInt()
        val bottom = top + slotHeightPx.roundToInt()
        val viewportEnd = scrollState.value + viewportSize
        when {
            selectedIndex == 0 -> scrollState.scrollTo(0)
            selectedIndex == lastIndex -> scrollState.scrollTo(scrollState.maxValue)
            top < scrollState.value -> scrollState.scrollTo(top)
            bottom > viewportEnd -> scrollState.scrollTo(bottom - viewportSize)
        }
    }

    // 仅在拖动或弹簧过渡期间录制离屏内容，静止态零离屏录制开销。
    val indicatorMotionActive by remember(indicator, animate, motionGateActive) {
        derivedStateOf(structuralEqualityPolicy()) {
            animate && motionGateActive && (
                indicator.isDragging ||
                    indicator.pressProgress > 0.001f ||
                    abs(indicator.velocity) > 0.01f ||
                    abs(indicator.value - indicator.targetValue) > 0.01f
                )
        }
    }
    val tabsBackdropSource = if (recordGlass && sampledPageBackdrop != null && qualityAllowsRefraction) {
        rememberChromeBackdropSource(
            drawContentToScreen = false,
            recordingEnabled = indicatorMotionActive,
        )
    } else null
    val baseHighlight = if (recordGlass && sampledPageBackdrop != null && indicatorMotionActive) {
        rememberBiliPaiGravityHighlight(
            extraDegrees = -45f,
            active = animate && motionGateActive && indicatorMotionActive,
        )
    } else null
    val combinedBackdrop = if (
        sampledPageBackdrop != null &&
        tabsBackdropSource != null &&
        indicatorMotionActive
    ) {
        rememberCombinedBackdrop(
            sampledPageBackdrop,
            tabsBackdropSource.backdrop,
            // 拖动放大后指示器左右超出侧栏外壳，必须先绘入底层页面背景，透镜才能在左右缝隙处产生色散。
            includeFirst = { true },
        )
    } else null

    @Composable
    fun TrackItemsColumn(isCaptureLayer: Boolean) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = geometry.indicatorHorizontalInsetDp.dp),
            verticalArrangement = Arrangement.spacedBy(geometry.itemSpacingDp.dp),
            horizontalAlignment = if (isExpanded) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = index == selectedIndex
                val itemLabel = resolveBottomNavItemLabel(item, itemLabels)
                val itemSelectedTint = resolveBottomBarSelectedContentColor(
                    item = item,
                    binding = resolveBottomBarItemColorBinding(item, itemColorIndices),
                    themeColor = selectedBaseColor,
                )
                val selectionProgress by remember(indicator, index) {
                    derivedStateOf(structuralEqualityPolicy()) {
                        resolveSideBarItemSelectionProgress(index, indicator.value)
                    }
                }
                val itemModifier = if (!isCaptureLayer && index == 0) firstItemModifier else Modifier
                val dragModifier = if (!isCaptureLayer && isSelected && dragActive) {
                    indicator.verticalModifier
                } else Modifier
                LiquidGlassSideBarItemSlot(
                    item = item,
                    label = itemLabel,
                    selected = isSelected,
                    selectionProgress = if (isCaptureLayer) 1f else selectionProgress,
                    isExpanded = isExpanded,
                    itemHeight = geometry.itemHeightDp.dp,
                    shape = indicatorShape,
                    uiStyle = uiStyle,
                    skinIconPath = uiSkinDecoration?.iconPathFor(item, selected = isSelected || isCaptureLayer),
                    selectedTint = itemSelectedTint,
                    unselectedTint = unselectedColor,
                    isCaptureLayer = isCaptureLayer,
                    onClick = { onItemTap(item) },
                    modifier = itemModifier.then(dragModifier),
                )
            }
        }
    }

    Box(
        modifier = modifier
            .verticalScroll(scrollState, enabled = !indicator.isDragging)
            .graphicsLayer { clip = false },
    ) {
        if (selectedIndex >= 0) {
            LiquidGlassSideBarIndicator(
                indicator = indicator,
                selectedIndex = selectedIndex,
                itemCount = items.size,
                geometry = geometry,
                indicatorShape = indicatorShape,
                combinedBackdrop = combinedBackdrop,
                liquidGlassTuning = liquidGlassTuning,
                isDarkTheme = isDarkTheme,
                animate = animate,
                motionGateActive = motionGateActive,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        TrackItemsColumn(isCaptureLayer = false)

        if (tabsBackdropSource != null && sampledPageBackdrop != null && indicatorMotionActive && selectedIndex >= 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {}
                    .then(tabsBackdropSource.modifier),
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .biliPaiFloatingDockCaptureSurface(
                            backdrop = sampledPageBackdrop,
                            containerColor = containerColor,
                            shape = shellShape,
                            liquidGlassTuning = liquidGlassTuning,
                        )
                        .drawWithContent {
                            drawContent()
                            val optical = indicator.pressProgress.coerceIn(0f, 1f)
                            if (optical > 0.001f) {
                                baseHighlight?.value?.let { stroke ->
                                    drawGlassEdgeStroke(
                                        shellShape,
                                        stroke,
                                        optical,
                                    )
                                }
                            }
                        },
                )
                TrackItemsColumn(isCaptureLayer = true)
            }
        }
    }
}

@Composable
private fun LiquidGlassSideBarIndicator(
    indicator: DampedDragAnimation,
    selectedIndex: Int,
    itemCount: Int,
    geometry: SideBarLiquidGeometry,
    indicatorShape: Shape,
    combinedBackdrop: Backdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    isDarkTheme: Boolean,
    animate: Boolean,
    motionGateActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val slotHeightPx = with(density) { geometry.itemSlotHeightDp.dp.toPx() }
    val lastIndex = (itemCount - 1).coerceAtLeast(0)
    val indicatorWidth = geometry.indicatorWidthDp.dp
    val indicatorHeight = geometry.indicatorHeightDp.dp
    val elasticDockMotion = rememberGlassDockMotionStyle(combinedBackdrop != null) ==
        com.android.purebilibili.core.store.home.GlassMotionStyle.ELASTIC
    val wobble = rememberLiquidIndicatorWobble(
        enabled = animate && motionGateActive && combinedBackdrop != null && !indicator.isDragging,
        geometryKey = lastIndex,
        canSettle = { !indicator.isDragging },
        selectionKey = { selectedIndex.takeIf { it >= 0 } },
        interactionActive = { indicator.isDragging },
        selectionMotionActive = { indicator.isDragging || abs(indicator.velocity) > 0.01f },
        elastic = elasticDockMotion,
    ) { indicator.value }
    val recoilStretch: () -> Float = {
        resolveLiquidIndicatorRecoilStretch(wobble.value, !indicator.isDragging)
    }
    val scaleXProvider: () -> Float = {
        liquidWobbleScaleY(
            resolveFloatingDockIndicatorLayerScaleY(
                indicator.scaleY,
                indicator.velocity,
                elastic = elasticDockMotion,
            ),
            recoilStretch(),
        )
    }
    val scaleYProvider: () -> Float = {
        liquidWobbleScaleX(
            LiquidIndicatorMotion.scaleX(
                indicator.scaleX,
                indicator.velocity,
                elastic = elasticDockMotion,
            ),
            recoilStretch(),
        )
    }
    val opticalProgressProvider: () -> Float = {
        maxOf(
            indicator.pressProgress,
            com.android.purebilibili.core.ui.animation.liquidIndicatorShapeProgress(
                scaleXProvider(),
                scaleYProvider(),
                FloatingBottomBarPressedScale,
            ),
        )
    }
    val latestOpticalProgress = rememberUpdatedState(opticalProgressProvider)
    val opticalActive by remember {
        derivedStateOf { latestOpticalProgress.value() > 0.001f }
    }
    val pillHighlight = if (combinedBackdrop != null) {
        rememberBiliPaiGravityHighlight(
            extraDegrees = 90f,
            width = resolveDockPillHighlightWidthDp(
                indicatorWidthDp = geometry.indicatorHeightDp,
                indicatorHeightDp = geometry.indicatorWidthDp,
            ).dp,
            active = animate && motionGateActive && opticalActive,
        )
    } else null

    val indicatorLayout = modifier
        .padding(top = geometry.indicatorVerticalInsetDp.dp)
        .graphicsLayer {
            val edgeTranslation = if (wobble.enabled) {
                liquidWobbleEdgeTranslationPx(
                    stretch = recoilStretch(),
                    position = indicator.value,
                    lastIndex = lastIndex,
                    extentPx = itemCount * slotHeightPx,
                    edgeInsetPx = geometry.indicatorVerticalInsetDp.dp.toPx(),
                    baseScale = indicator.scaleX,
                )
            } else 0f
            translationY = indicator.value * slotHeightPx + edgeTranslation
        }
        .size(indicatorWidth, indicatorHeight)

    if (combinedBackdrop != null) {
        Box(
            modifier = indicatorLayout
                .zIndex(2f)
                .floatingDockIndicatorOptics(
                    backdrop = combinedBackdrop,
                    shape = indicatorShape,
                    thickness = indicatorWidth,
                    shellExtent = geometry.shellWidthDp.dp,
                    tuning = liquidGlassTuning,
                    darkTheme = isDarkTheme,
                    progressProvider = opticalProgressProvider,
                    scaleXProvider = scaleXProvider,
                    scaleYProvider = scaleYProvider,
                    highlightProvider = { pillHighlight?.value },
                    highlightAlphaProvider = opticalProgressProvider,
                    vertical = true,
                    // 竖向侧栏指示器仅在左右凸出外壳的缝隙带色散，避免上下壳内边缘出现多余色边。
                    gapOnlyDispersion = true,
                ),
        )
    } else {
        val idleColor = resolveAndroidNativeIdleIndicatorSurfaceColor(darkTheme = isDarkTheme)
        Box(
            modifier = indicatorLayout
                .clip(indicatorShape)
                .drawBehind {
                    drawHomeIndicatorSurface(
                        progress = 0f,
                        darkTheme = isDarkTheme,
                        idleColor = idleColor,
                    )
                },
        )
    }
}

@Composable
private fun LiquidGlassSideBarItemSlot(
    item: BottomNavItem,
    label: String,
    selected: Boolean,
    selectionProgress: Float,
    isExpanded: Boolean,
    itemHeight: Dp,
    shape: Shape,
    uiStyle: AppUiStyle,
    skinIconPath: String?,
    selectedTint: Color,
    unselectedTint: Color,
    isCaptureLayer: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (isCaptureLayer) {
        selectedTint
    } else {
        lerpColor(unselectedTint, selectedTint, selectionProgress.coerceIn(0f, 1f))
    }
    val iconSelected = isCaptureLayer || selectionProgress > 0.5f
    val selectionTransform = rememberNavigationSelectionTransform(
        selected = selected,
        label = "${item.name}_liquid_side_bar",
    )
    val clickModifier = if (isCaptureLayer) {
        Modifier
    } else {
        Modifier
            .clip(shape)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
    }

    val iconContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier.graphicsLayer {
                if (!isCaptureLayer) {
                    scaleX = selectionTransform.scale()
                    scaleY = selectionTransform.scale()
                    rotationZ = selectionTransform.rotationDegrees()
                }
            },
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                when {
                    skinIconPath != null -> BottomBarSkinIcon(
                        iconPath = skinIconPath,
                        contentDescription = null,
                        selected = iconSelected,
                        size = resolveBottomBarMiuixSkinDockIconSize(),
                    )
                    uiStyle == AppUiStyle.MIUIX -> AppIcon(
                        imageVector = resolveHomeNavigationBarIcon(item, iconSelected),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp),
                    )
                    else -> AppIcon(
                        imageVector = resolveMaterialBottomBarIcon(item, iconSelected),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }

    if (isExpanded) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(itemHeight)
                .then(clickModifier)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            iconContent()
            AppText(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (iconSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .height(itemHeight)
                .then(clickModifier)
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            iconContent()
            Spacer(modifier = Modifier.height(2.dp))
            AppText(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (iconSelected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LiquidGlassSideBarActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    label: String?,
    tint: Color,
    isExpanded: Boolean,
    onClick: () -> Unit,
) {
    val buttonShape = AppShapes.container(ContainerLevel.Card)
    if (isExpanded && label != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .height(AppChromeSizeTokens.MinimumTouchTarget)
                .clip(buttonShape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro),
            )
            AppText(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(AppChromeSizeTokens.MinimumTouchTarget)
                .clip(buttonShape)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(AppSpacingTokens.ExtraLarge - AppSpacingTokens.Micro),
            )
        }
    }
}
