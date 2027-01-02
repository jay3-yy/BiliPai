package com.android.purebilibili.feature.home.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.LocalContentColor as M3LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import com.android.purebilibili.core.ui.liquidglass.optical.drawGlassEdgeStroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.zIndex
import com.android.purebilibili.R
import com.android.purebilibili.core.plugin.skin.rememberSkinRegionLuminance
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import com.android.purebilibili.core.ui.AppActionHaptics
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppHapticScene
import com.android.purebilibili.core.ui.liquidglass.primitives.GlassCapsuleShape
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.LocalNavigationBackHandler
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.animation.LiquidIndicatorMotion
import com.android.purebilibili.core.ui.animation.liquidWobbleEdgeTranslationPx
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleX
import com.android.purebilibili.core.ui.animation.liquidWobbleScaleY
import com.android.purebilibili.core.ui.animation.rememberLiquidIndicatorWobble
import com.android.purebilibili.core.ui.animation.resolveLiquidIndicatorRecoilStretch
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.components.APP_SEARCH_ELASTIC_FEEDBACK_STRENGTH
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.components.rememberAppElasticPressState
import com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.rememberDecorativeAnimationGate
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.feature.audio.screen.AUDIO_NOW_PLAYING_PRESENCE_ENTER_SLIDE_DP
import com.android.purebilibili.feature.audio.screen.resolveAudioNowPlayingBarHeightDp
import com.android.purebilibili.feature.audio.screen.resolveAudioNowPlayingPresenceAlpha
import com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress
import com.android.purebilibili.feature.home.LocalHomeScrollOffset
import com.android.purebilibili.feature.home.components.liquid.rememberCombinedBackdrop
import com.android.purebilibili.feature.home.components.miuix.DampedDragAnimation
import com.android.purebilibili.feature.home.components.miuix.DampedDragTrackingMode
import com.android.purebilibili.feature.home.components.miuix.InteractiveHighlight
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.theme.LocalContentColor as MiuixLocalContentColor
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import com.android.purebilibili.core.ui.toCachedImageVector
import top.yukonga.miuix.kmp.icon.symbol.Search


internal val VerticalPhoneDockEdgePadding = 8.dp
internal val VerticalPhoneDockCompactSize = 52.dp
internal val SideDockPlaybackBottomSpacing = 4.dp

internal data class SideDockSearchAnchor(val centerXInRootPx: Float, val diameterPx: Int)

internal val LocalSideDockSearchAnchor = staticCompositionLocalOf<MutableState<SideDockSearchAnchor?>?> { null }

internal fun resolveVerticalPhoneDockWidth(labelMode: Int): Dp =
    if (shouldShowBottomBarText(normalizeBottomBarLabelMode(labelMode))) 64.dp else 56.dp

internal data class VerticalPhoneDockSpace(val placement: PhoneDockPlacement, val width: Dp)

internal val LocalVerticalPhoneDockSpace = compositionLocalOf<VerticalPhoneDockSpace?> { null }

@Composable
internal fun verticalPhoneDockProtectedEdges(): WindowInsets =
    WindowInsets.safeDrawing.union(WindowInsets.systemGestures)
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)

@Composable
internal fun VerticalPhoneDock(
    placement: PhoneDockPlacement,
    currentItem: BottomNavItem,
    onItemClick: (BottomNavItem) -> Unit,
    onSearchClick: () -> Unit,
    onSearchKeywordSubmit: (String) -> Unit,
    visibleItems: List<BottomNavItem>,
    itemLabels: Map<String, String>,
    itemColorIndices: Map<String, Int>,
    dynamicUnreadCount: Int,
    homeSettings: HomeSettings,
    labelMode: Int,
    iconStyle: SharedFloatingBottomBarIconStyle,
    sharedLiquidGlassEnabled: Boolean,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    isSearchSelected: Boolean,
    interactive: Boolean,
    isTopLevelDestination: Boolean,
    nowPlayingContent: LinkedDockNowPlayingSlot?,
    hasIndependentPlayback: Boolean,
    animateNowPlayingPresence: Boolean,
    collapseLinkedDock: Boolean = false,
    linkedDockPhase: LinkedDockPhase? = null,
    onLinkedDockPhaseChange: ((LinkedDockPhase) -> Unit)? = null,
    indicatorPositionProvider: (() -> Float)? = null,
    isPagerScrollInProgressProvider: () -> Boolean = { false },
    isPagerDraggingProvider: (() -> Boolean)? = null,
    pagerTargetPositionProvider: (() -> Float)? = null,
    isPagerNavigatingProvider: (() -> Boolean)? = null,
    motionTier: MotionTier = MotionTier.Normal,
    forceLowBlurBudget: Boolean = false,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
) {
    val hasAudio = nowPlayingContent != null
    val hasPlayback = hasAudio || hasIndependentPlayback
    val searchAnchor = LocalSideDockSearchAnchor.current
    val searchEnabled = homeSettings.isBottomBarSearchEnabled
    val useDirectHomeSearch = currentItem == BottomNavItem.HOME
    val inlineSearch = searchEnabled && homeSettings.bottomBarSearchInsideDock
    val detachedSearch = searchEnabled && !inlineSearch
    val mergeOnScroll = homeSettings.linkedDockMergeOnScrollEnabled
    val searchMergeEnabled = detachedSearch && mergeOnScroll
    val controlledPhase = linkedDockPhase?.takeIf { onLinkedDockPhaseChange != null }
    var internalPhase by rememberSaveable {
        mutableStateOf(
            resolveLinkedDockInitialPhase(
                currentItem = currentItem,
                collapseRequested = collapseLinkedDock && mergeOnScroll,
                hasAudio = hasPlayback,
                searchMergeEnabled = searchMergeEnabled,
            )
        )
    }
    val phase = controlledPhase ?: internalPhase
    fun updatePhase(next: LinkedDockPhase) {
        if (controlledPhase != null) onLinkedDockPhaseChange?.invoke(next) else internalPhase = next
    }
    val latestPhase by rememberUpdatedState(phase)
    val latestUpdatePhase by rememberUpdatedState(::updatePhase)
    val searchExpanded = !useDirectHomeSearch && phase == LinkedDockPhase.Search && detachedSearch
    var compactNavigation by rememberSaveable(currentItem, isSearchSelected && !useDirectHomeSearch) {
        mutableStateOf(false)
    }
    val expanded = phase == LinkedDockPhase.Expanded && !compactNavigation
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf("") }
    var requestSearchIme by remember { mutableStateOf(false) }
    var phaseBeforeSearch by rememberSaveable { mutableStateOf(LinkedDockPhase.Expanded) }

    LaunchedEffect(hasPlayback, searchMergeEnabled, homeSettings.bottomBarScrollCompactEnabled) {
        if (hasPlayback || searchMergeEnabled || !homeSettings.bottomBarScrollCompactEnabled) compactNavigation = false
    }

    fun expandDock() {
        compactNavigation = false
        updatePhase(LinkedDockPhase.Expanded)
    }
    fun dismissSearch(next: LinkedDockPhase = phaseBeforeSearch) {
        focusManager.clearFocus()
        keyboard?.hide()
        requestSearchIme = false
        updatePhase(resolveLinkedDockPhaseOnSearchDismiss(hasPlayback, next, searchMergeEnabled))
    }
    LaunchedEffect(phase) {
        if (shouldResetLinkedDockSearchQuery(phase)) {
            query = ""
            requestSearchIme = false
        }
    }
    LaunchedEffect(hasPlayback, searchMergeEnabled, detachedSearch, mergeOnScroll, useDirectHomeSearch, controlledPhase != null) {
        val reconciled = when {
            (!detachedSearch || useDirectHomeSearch) && latestPhase == LinkedDockPhase.Search ->
                resolveLinkedDockPhaseOnSearchDismiss(hasPlayback, phaseBeforeSearch, searchMergeEnabled)
            !mergeOnScroll && latestPhase == LinkedDockPhase.Playback -> LinkedDockPhase.Expanded
            else -> resolveLinkedDockPhaseOnAudioChange(latestPhase, hasPlayback, searchMergeEnabled)
        }
        if (reconciled != latestPhase) latestUpdatePhase(reconciled)
    }
    val collapseForPlayback = hasPlayback && mergeOnScroll && collapseLinkedDock &&
        isPagerNavigatingProvider?.invoke() != true
    LaunchedEffect(collapseForPlayback) {
        if (collapseForPlayback && latestPhase != LinkedDockPhase.Search) latestUpdatePhase(LinkedDockPhase.Playback)
    }

    LocalNavigationBackHandler(
        enabled = interactive && shouldEnableLinkedDockBackHandler(phase, isTopLevelDestination),
    ) { dismissSearch() }
    LocalNavigationBackHandler(enabled = interactive && isTopLevelDestination && expanded) {
        val restingPhase = resolveLinkedDockRestingPhase(true, hasPlayback, searchMergeEnabled)
        if (restingPhase == LinkedDockPhase.Expanded) compactNavigation = true else updatePhase(restingPhase)
    }

    val scroll = LocalHomeScrollOffset.current
    val scrolling = LocalHomeFeedScrollInProgress.current
    val scrollThreshold = with(LocalDensity.current) { 24.dp.toPx() }
    val pagerNavigating by rememberUpdatedState(isPagerNavigatingProvider)
    val consumesDockScroll = isTopLevelDestination || (isSearchSelected && hasPlayback)
    LaunchedEffect(
        interactive,
        consumesDockScroll,
        currentItem,
        isSearchSelected,
        scroll,
        scrolling,
        scrollThreshold,
        hasPlayback,
        searchMergeEnabled,
        mergeOnScroll,
        homeSettings.bottomBarScrollCompactEnabled,
    ) {
        if (!interactive || !consumesDockScroll) return@LaunchedEffect
        collectLinkedDockScroll(
            offset = scroll,
            scrolling = scrolling,
            enabled = { latestPhase != LinkedDockPhase.Search && pagerNavigating?.invoke() != true },
        ) { offset, delta, accumulated ->
            val atTop = offset <= 0f && delta < 0f
            val target = if (atTop) LinkedDockPhase.Expanded else resolveLinkedDockScrollPhase(
                accumulatedPx = accumulated,
                thresholdPx = scrollThreshold,
                hasAudio = hasPlayback,
                searchEnabled = searchMergeEnabled,
                mergeOnScrollDownEnabled = mergeOnScroll,
            )
            if (target != null) {
                compactNavigation = false
                latestUpdatePhase(target)
                true
            } else {
                val compact = resolveScrollCompactIntent(accumulated, scrollThreshold)
                if (!hasPlayback && !searchMergeEnabled && homeSettings.bottomBarScrollCompactEnabled && compact != null) {
                    compactNavigation = compact
                    true
                } else false
            }
        }
    }

    val normalizedLabelMode = normalizeBottomBarLabelMode(labelMode)
    val showIcon = shouldShowBottomBarIcon(normalizedLabelMode)
    val showText = shouldShowBottomBarText(normalizedLabelMode)
    val dockWidth = resolveVerticalPhoneDockWidth(labelMode)
    val compactAudioSize = resolveAudioNowPlayingBarHeightDp(1f, 1f).dp
    val anchorSize = if (hasAudio) compactAudioSize else VerticalPhoneDockCompactSize
    val compactAudioWidth = compactAudioSize
    val openAudioGap = 12.dp

    val onLeft = placement == PhoneDockPlacement.Left
    val edgeAlignment = if (onLeft) AbsoluteAlignment.BottomLeft else AbsoluteAlignment.BottomRight
    val reducedMotion = LocalSystemReduceMotion.current
    val visualWorkAllowed = LocalVisualWorkAllowed.current
    val animate = visualWorkAllowed && !reducedMotion && LocalComponentMotionEnabled.current

    val blurEnabled = hazeState != null
    val glassEnabled = resolveAndroidNativeBottomBarGlassEnabled(
        liquidGlassEnabled = sharedLiquidGlassEnabled,
        blurEnabled = blurEnabled,
    )
    val qualityTier = com.android.purebilibili.core.ui.liquidglass.policy.LocalGlassQualityTier.current.value
    val allowBackdrop = visualWorkAllowed &&
        LocalChromeBackdropRecordingAllowed.current &&
        !isLowBlurBudgetForced() &&
        !forceLowBlurBudget &&
        qualityTier.allowsRealtimeBackdrop
    val effectiveGlassEnabled = shouldRenderBottomBarLiquidGlassEffects(
        glassEnabled = glassEnabled,
        forceLowBlurBudget = forceLowBlurBudget,
    ) && allowBackdrop
    val glassBackdrop = backdrop.takeIf { effectiveGlassEnabled }
    val blurActive = !effectiveGlassEnabled && allowBackdrop && blurEnabled

    val isDarkTheme = resolveBottomBarDarkTheme(
        if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
            AppSurfaceTokens.background()
        } else {
            AppSurfaceTokens.chromeBackground()
        }
    )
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
        blurEnabled = glassBackdrop != null || blurActive,
        darkTheme = isDarkTheme,
    )
    val blurIntensity = currentUnifiedBlurIntensity()
    val baseSurfaceColor = if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
        AppSurfaceTokens.surfaceContainer()
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val rawContainerColor = resolveAndroidNativeFloatingBottomBarContainerColor(
        surfaceColor = baseSurfaceColor,
        tuning = tuning,
        glassEnabled = glassBackdrop != null,
        blurEnabled = blurActive,
        blurIntensity = blurIntensity,
        liquidGlassPreset = homeSettings.bottomBarLiquidGlassPreset,
        liquidGlassTuning = liquidGlassTuning,
        globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current,
    )
    val biliPaiContainerColor = resolveBiliPaiBottomBarShellColor(
        containerColor = rawContainerColor,
        liquidGlassEnabled = glassBackdrop != null,
        darkTheme = isDarkTheme,
        liquidGlassTuning = liquidGlassTuning,
    )
    val floatingMode = when {
        glassBackdrop != null -> FloatingBottomBarMode.LiquidGlass
        blurActive && backdrop != null -> FloatingBottomBarMode.Blur
        else -> FloatingBottomBarMode.None
    }
    val containerColor = resolveBiliPaiFloatingContainerColor(
        defaultColor = biliPaiContainerColor,
        usePlainMiuixFloatingBar = shouldUsePlainMiuixFloatingBar(
            glassEnabled = glassBackdrop != null,
            blurEnabled = blurActive,
        ),
        mode = floatingMode,
        hasUiSkinDecoration = uiSkinDecoration != null,
    )

    val shellShape: Shape = when {
        glassBackdrop != null -> GlassCapsuleShape
        iconStyle == SharedFloatingBottomBarIconStyle.MIUIX || !expanded -> CircleShape
        else -> AppShapes.container(ContainerLevel.Floating)
    }

    val selection = rememberFloatingBottomBarSelectionColors(
        glassEnabled = glassBackdrop != null,
        iconStyle = iconStyle,
        hasSkinDecoration = uiSkinDecoration != null,
    )
    val sampledTailLum by rememberSkinRegionLuminance(
        filePath = uiSkinDecoration?.bottomTrimImagePath,
        topFraction = 0.35f,
        bottomFraction = 1f,
    )
    val skinContentColors = resolveBottomBarSkinContentColors(
        selectedColor = uiSkinDecoration?.bottomSelectedTint
            ?.takeUnless { it == Color.Unspecified }
            ?: selection.selectedContent,
        unselectedColor = uiSkinDecoration?.bottomUnselectedTint
            ?.takeUnless { it == Color.Unspecified }
            ?: selection.unselectedContent,
        skinTrimTint = resolveEffectiveSkinBackdropReferenceColor(
            skinTrimTint = uiSkinDecoration?.bottomTrimTint,
            sampledTailLuminance = sampledTailLum,
        ),
    )
    val readableContentColor = AppContentColors.primaryText()
    val selectedColor = skinContentColors.selectedColor
    val unselectedColor = if (uiSkinDecoration != null) {
        skinContentColors.unselectedColor
    } else {
        lerpColor(
            skinContentColors.unselectedColor,
            readableContentColor,
            if (selection.themedMiuixSelection) 0f else liquidGlassTuning.contentReadabilityBoost,
        ).copy(alpha = 1f)
    }

    val isMiuixMotion = iconStyle == SharedFloatingBottomBarIconStyle.MIUIX
    val expandCollapseSpec = if (isMiuixMotion) {
        AppMotionTokens.folmeDialogSpring<Float>()
    } else {
        AppMotionTokens.emphasizedSpec<Float>()
    }
    val shrinkCollapseSpec = if (isMiuixMotion) {
        AppMotionTokens.folmeSpringSpec<Float>(damping = 0.96f, response = 0.28f)
    } else {
        AppMotionTokens.expressiveSpec<Float>()
    }
    val expandBoundsSpec = if (isMiuixMotion) {
        AppMotionTokens.folmeDialogSpring<IntSize>()
    } else {
        AppMotionTokens.emphasizedSpec<IntSize>()
    }
    val shrinkBoundsSpec = if (isMiuixMotion) {
        AppMotionTokens.folmeSpringSpec<IntSize>(damping = 0.96f, response = 0.28f)
    } else {
        AppMotionTokens.expressiveSpec<IntSize>()
    }
    val glassMorph = glassBackdrop != null && uiSkinDecoration == null
    val dockMotionStyle = rememberGlassDockMotionStyle(enabled = glassMorph)
    val collapse = animateFloatAsState(
        targetValue = if (expanded) 0f else 1f,
        animationSpec = when {
            !animate -> snap()
            glassMorph -> glassDockHorizontalMorphSpring(
                true,
                dockMotionStyle,
                expanding = expanded,
                visibilityThreshold = SCROLL_COMPACT_VISIBILITY_THRESHOLD,
            )
            expanded -> expandCollapseSpec
            else -> shrinkCollapseSpec
        },
        visibilityThreshold = SCROLL_COMPACT_VISIBILITY_THRESHOLD,
        label = "vertical-dock-collapse",
    )
    val playbackPresence = rememberLinkedDockPlaybackPresence(
        content = nowPlayingContent,
        animatePresence = animateNowPlayingPresence && visualWorkAllowed,
        reduceMotion = !animate,
    )
    val audioPresence = playbackPresence.progress
    val audioContent = playbackPresence.content
    val audioCollapseProgress = remember(collapse) {
        { collapse.value.coerceIn(0f, 1f) }
    }
    val expandSearchField = !useDirectHomeSearch && detachedSearch &&
        (searchExpanded || phase == LinkedDockPhase.Compact)
    val searchWidthProgress = animateFloatAsState(
        targetValue = if (expandSearchField) 1f else 0f,
        animationSpec = if (animate) {
            glassDockHorizontalMorphSpring(
                glassMorph,
                dockMotionStyle,
                expanding = expandSearchField,
                visibilityThreshold = SCROLL_COMPACT_VISIBILITY_THRESHOLD,
            )
        } else snap(),
        visibilityThreshold = SCROLL_COMPACT_VISIBILITY_THRESHOLD,
        label = "vertical-dock-search-width",
    )
    val searchFieldProgress = remember(searchWidthProgress) { { searchWidthProgress.value.coerceIn(0f, 1f) } }
    val layoutStable by remember(collapse, expanded, searchWidthProgress, expandSearchField) {
        derivedStateOf {
            collapse.value == (if (expanded) 0f else 1f) &&
                searchWidthProgress.value == (if (expandSearchField) 1f else 0f)
        }
    }
    val closedAudioGap = 8.dp
    val protectedEdges = verticalPhoneDockProtectedEdges()
    val haptic = rememberHapticFeedback(AppHapticScene.NAVIGATION)
    val expandLabel = stringResource(R.string.vertical_dock_expand)
    val shellPressProgress = remember { mutableStateOf<(() -> Float)?>(null) }
    val dockScope = rememberCoroutineScope()
    val globalDragFeedbackEnabled = LocalAppThemeConfig.current.globalDragFeedbackEnabled
    val dragHighlight = if (glassBackdrop != null && animate) {
        remember(dockScope) { InteractiveHighlight(dockScope, pressProgressProvider = { 0f }, continuousCorners = true) }
    } else null
    val dragShift = if (dragHighlight != null && globalDragFeedbackEnabled) {
        Modifier.graphicsLayer {
            val dockWidthPx = dockWidth.toPx()
            translationX = resolveDockDragTranslationPx(
                crossAxisExtentPx = dockWidthPx,
                dragPx = dragHighlight.offset.x,
            )
            // 与横向底栏对齐：竖向拖动指示器时 dock 与联动圆钮同步沿主轴跟随微移（上限 4dp），松手弹性归位。
            // 使用固定 5 槽基准高度，保证主 dock、音频胶囊与搜索圆钮位移完全一致不错位。
            translationY = resolveSharedLiquidIndicatorPanelOffsetPx(
                dragOffsetPx = dragHighlight.offset.y,
                dockWidthPx = dockWidthPx * 5f,
                maxOffsetPx = 4.dp.toPx(),
            )
        }
    } else Modifier
    val shellBloomDp = resolveCompactDockPressBloomDp(dockWidth.value) * DOCK_SHELL_ELASTIC_GAIN
    val shellDeformation = remember(shellBloomDp, collapse) {
        val layer: GraphicsLayerScope.() -> Unit = {
            val progress = (shellPressProgress.value?.invoke() ?: 0f) * (1f - audioCollapseProgress())
            scaleY = resolveVerticalDockShellStretchScale(size.height, shellBloomDp.dp.toPx(), progress)
        }
        layer
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(protectedEdges)
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .then(
                if (shouldLinkedDockAvoidIme(phase, isTopLevelDestination)) {
                    Modifier.windowInsetsPadding(WindowInsets.ime.only(WindowInsetsSides.Bottom))
                } else Modifier,
            )
            .padding(
                start = VerticalPhoneDockEdgePadding,
                top = 8.dp,
                end = VerticalPhoneDockEdgePadding,
                bottom = VerticalPhoneDockCompactSize +
                    if (hasIndependentPlayback) SideDockPlaybackBottomSpacing + 8.dp else 0.dp,
            ),
    ) {
        val availableControlsWidth = maxWidth
        val availableControlsHeight = maxHeight
        val searchGap = 8.dp
        fun currentDockWidth(): Dp = lerp(dockWidth, anchorSize, audioCollapseProgress())
            .coerceAtMost(availableControlsWidth)
        fun dockAndGap(): Dp = currentDockWidth() +
            lerp(openAudioGap, closedAudioGap, audioCollapseProgress())
        fun searchVisibility(): Float = if (searchEnabled) {
            resolveLinkedDockDetachedSearchAlpha(audioCollapseProgress(), searchFieldProgress(), inlineSearch)
        } else 0f
        fun searchDiameter(): Dp = currentDockWidth()
            .coerceAtMost(availableControlsHeight)
        fun searchReservation(): Dp = ((searchDiameter() + searchGap) * searchVisibility())
            .coerceAtMost(availableControlsHeight)
        fun searchWidth(): Dp {
            val diameter = searchDiameter()
            val playbackSpace = if (audioContent != null) compactAudioWidth + searchGap else 0.dp
            val expandedWidth = (availableControlsWidth - playbackSpace).coerceIn(diameter, maxOf(diameter, 420.dp))
            return lerp(diameter, expandedWidth, searchFieldProgress())
        }
        fun audioSearchAlignment(): Float = audioCollapseProgress() * searchVisibility()
        fun audioEdgeOffset(): Dp = lerp(dockAndGap(), searchDiameter() + searchGap, audioSearchAlignment()) +
            (searchWidth() - searchDiameter()) * searchVisibility()
        val entriesMaxHeight = (availableControlsHeight - if (detachedSearch) dockWidth + searchGap else 0.dp)
            .coerceAtLeast(0.dp)
        val direction = if (onLeft) 1 else -1

        Box(
            modifier = Modifier
                .align(edgeAlignment)
                .then(dragShift)
                .layout { measurable, constraints ->
                    val currentWidthPx = currentDockWidth().roundToPx()
                    val searchHeight = searchReservation().roundToPx().coerceAtMost(constraints.maxHeight)
                    val placeable = measurable.measure(
                        constraints.copy(
                            minWidth = currentWidthPx,
                            maxWidth = currentWidthPx,
                            minHeight = 0,
                            maxHeight = constraints.maxHeight - searchHeight,
                        )
                    )
                    layout(currentWidthPx, placeable.height + searchHeight) {
                        placeable.placeRelative(0, 0)
                    }
                }
        ) {
            val background = Modifier.matchParentSize()
            when {
                glassBackdrop != null -> Box(
                    background.biliPaiFloatingDockShell(
                        backdrop = glassBackdrop,
                        containerColor = containerColor,
                        pressProgress = 0f,
                        shape = shellShape,
                        liquidGlassTuning = liquidGlassTuning,
                        interactionLayerBlock = shellDeformation.takeIf { animate },
                        readabilitySurfaceColor = AppSurfaceTokens.background(),
                    )
                )
                blurActive && hazeState != null -> Box(
                    background.biliPaiFloatingDockShell(
                        backdrop = null,
                        containerColor = containerColor,
                        pressProgress = 0f,
                        shape = shellShape,
                        enabled = false,
                        blurEnabled = true,
                        hazeState = hazeState,
                        motionTier = motionTier,
                        forceLowBlurBudget = forceLowBlurBudget,
                    )
                )
                else -> AppSurface(
                    modifier = background,
                    shape = shellShape,
                    color = containerColor,
                    shadowElevation = 3.dp,
                ) {}
            }
            if (uiSkinDecoration != null) {
                BottomBarSkinDecorativeTrim(
                    decoration = uiSkinDecoration,
                    modifier = Modifier.matchParentSize().then(
                        if (glassBackdrop != null && animate) {
                            Modifier.graphicsLayer(block = shellDeformation)
                        } else Modifier,
                    ),
                    clipShape = shellShape,
                    isFloating = true,
                    liquidGlassEnabled = glassBackdrop != null,
                    blurEnabled = blurActive,
                )
            }

            Box(contentAlignment = Alignment.BottomCenter) {
                AnimatedVisibility(
                    visible = expanded,
                    enter = if (animate) {
                        expandVertically(
                            animationSpec = if (glassMorph) {
                                glassDockVerticalMorphSpring(true, dockMotionStyle, expanding = true)
                            } else expandBoundsSpec,
                            expandFrom = Alignment.Bottom,
                        ) + fadeIn(
                            animationSpec = tween(
                                durationMillis = 160,
                                delayMillis = 45,
                                easing = AppMotionEasing.EmphasizedEnter,
                            )
                        )
                    } else {
                        EnterTransition.None
                    },
                    exit = if (animate) {
                        shrinkVertically(
                            animationSpec = if (glassMorph) {
                                glassDockVerticalMorphSpring(true, dockMotionStyle, expanding = false)
                            } else shrinkBoundsSpec,
                            shrinkTowards = Alignment.Bottom,
                        ) + fadeOut(
                            animationSpec = tween(
                                durationMillis = 100,
                                easing = AppMotionEasing.EmphasizedExit,
                            )
                        )
                    } else {
                        ExitTransition.None
                    },
                ) {
                    VerticalDockEntries(
                        items = visibleItems,
                        currentItem = currentItem,
                        itemLabels = itemLabels,
                        itemColorIndices = itemColorIndices,
                        dynamicUnreadCount = dynamicUnreadCount,
                        dockWidth = dockWidth,
                        showIcon = showIcon,
                        showText = showText,
                        iconStyle = iconStyle,
                        iconCrossScaleEnabled = homeSettings.navigationIconCrossScaleEnabled,
                        uiSkinDecoration = uiSkinDecoration,
                        skinContentColors = skinContentColors,
                        selectedColor = selectedColor,
                        unselectedColor = unselectedColor,
                        containerColor = containerColor,
                        shellShape = shellShape,
                        selectionIndicatorColor = selection.indicatorSurface ?: Color.Transparent,
                        showSearch = inlineSearch,
                        isSearchSelected = isSearchSelected,
                        interactive = interactive && expanded,
                        darkTheme = isDarkTheme,
                        glassEnabled = glassEnabled,
                        glassBackdrop = glassBackdrop,
                        liquidGlassTuning = liquidGlassTuning,
                        animate = animate,
                        maxHeight = entriesMaxHeight,
                        haptic = haptic,
                        indicatorPositionProvider = indicatorPositionProvider,
                        isPagerScrollInProgressProvider = isPagerScrollInProgressProvider,
                        isPagerDraggingProvider = isPagerDraggingProvider,
                        pagerTargetPositionProvider = pagerTargetPositionProvider,
                        isPagerNavigatingProvider = isPagerNavigatingProvider,
                        shellPressProgress = shellPressProgress,
                        dragHighlight = dragHighlight,
                        onItemClick = onItemClick,
                        onItemDragSelect = onItemClick,
                        onSearchClick = onSearchClick,
                    )
                }
                AnimatedVisibility(
                    visible = !expanded,
                    enter = if (animate) {
                        fadeIn(
                            animationSpec = tween(
                                durationMillis = 150,
                                delayMillis = 80,
                                easing = AppMotionEasing.EmphasizedEnter,
                            )
                        )
                    } else {
                        EnterTransition.None
                    },
                    exit = if (animate) {
                        fadeOut(
                            animationSpec = tween(
                                durationMillis = 90,
                                easing = AppMotionEasing.EmphasizedExit,
                            )
                        )
                    } else {
                        ExitTransition.None
                    },
                ) {
                    VerticalDockAnchorButton(
                        modifier = Modifier.size(anchorSize),
                        currentItem = currentItem,
                        visibleItems = visibleItems,
                        isSearchSelected = isSearchSelected,
                        dynamicUnreadCount = dynamicUnreadCount,
                        itemColorIndices = itemColorIndices,
                        iconStyle = iconStyle,
                        uiSkinDecoration = uiSkinDecoration,
                        selectedColor = selectedColor,
                        description = expandLabel,
                        shape = CircleShape,
                        enabled = interactive,
                        onClick = {
                            performMaterialBottomBarTap(haptic = haptic) {
                                expandDock()
                            }
                        },
                    )
                }
            }
        }

        if (audioContent != null) {
            val compactClickAction: (() -> Unit)? = if (shouldExpandPlaybackFromSearch(phase, hasAudio)) {
                { dismissSearch(LinkedDockPhase.Playback) }
            } else null
            Box(
                modifier = Modifier
                    .align(edgeAlignment)
                    .absoluteOffset {
                        IntOffset(direction * audioEdgeOffset().roundToPx(), 0)
                    }
                    .then(dragShift)
                    .graphicsLayer {
                        alpha = resolveAudioNowPlayingPresenceAlpha(audioPresence.value)
                        translationY = if (playbackPresence.entering.value) {
                            (1f - audioPresence.value) *
                                AUDIO_NOW_PLAYING_PRESENCE_ENTER_SLIDE_DP.dp.toPx()
                        } else {
                            0f
                        }
                    }
                    .then(if (hasAudio) Modifier else Modifier.clearAndSetSemantics {})
                    .layout { measurable, constraints ->
                        val progress = audioCollapseProgress()
                        val available = (availableControlsWidth - audioEdgeOffset()).coerceAtLeast(0.dp)
                        val alignment = audioSearchAlignment()
                        val rowBottomInset = (searchReservation() * (1f - alignment)).roundToPx()
                            .coerceAtMost(constraints.maxHeight)
                        val controlHeight = lerp(anchorSize, searchDiameter(), alignment).roundToPx()
                            .coerceAtMost(constraints.maxHeight - rowBottomInset)
                        val width = lerp(available.coerceAtMost(420.dp), compactAudioWidth, progress)
                            .coerceAtMost(available).roundToPx()
                        val height = resolveAudioNowPlayingBarHeightDp(progress, progress).dp.roundToPx()
                            .coerceAtMost(controlHeight)
                        val bar = measurable.measure(Constraints.fixed(width, height))
                        layout(width, controlHeight + rowBottomInset) {
                            bar.place(0, (controlHeight - height) / 2)
                        }
                    },
            ) {
                CompositionLocalProvider(LocalVisualWorkAllowed provides (visualWorkAllowed && hasAudio)) {
                    audioContent(
                        Modifier.fillMaxSize(),
                        audioCollapseProgress,
                        audioCollapseProgress,
                        compactClickAction,
                        layoutStable && !audioPresence.isRunning,
                        interactive && hasAudio,
                    )
                }
            }
        }
        val showDetachedSearch by remember(searchEnabled, inlineSearch, collapse) {
            derivedStateOf { searchEnabled && (!inlineSearch || audioCollapseProgress() > 0.08f) }
        }
        if (showDetachedSearch) {
            if (searchAnchor != null) {
                DisposableEffect(searchAnchor) {
                    onDispose { searchAnchor.value = null }
                }
            }
            val searchInteractive = interactive && isTopLevelDestination && (!inlineSearch || !expanded)
            val searchElastic = rememberAppElasticPressState(feedbackStrength = APP_SEARCH_ELASTIC_FEEDBACK_STRENGTH)
            val searchGlassMotion = glassBackdrop != null && animate
            Box(
                modifier = Modifier
                    .align(edgeAlignment)
                    .then(dragShift)
                    .layout { measurable, constraints ->
                        val diameter = searchDiameter()
                        val width = searchWidth().roundToPx().coerceAtMost(constraints.maxWidth)
                        val height = diameter.roundToPx().coerceAtMost(constraints.maxHeight)
                        val placeable = measurable.measure(Constraints.fixed(width, height))
                        layout(width, height) { placeable.placeRelative(0, 0) }
                    }
                    .then(
                        if (searchAnchor != null) Modifier.onGloballyPositioned { coordinates ->
                            val diameter = coordinates.size.height
                            val left = coordinates.positionInRoot().x
                            val centerX = if (onLeft) left + diameter / 2f
                            else left + coordinates.size.width - diameter / 2f
                            searchAnchor.value = SideDockSearchAnchor(centerX, diameter)
                        } else Modifier,
                    )
                    .graphicsLayer { alpha = searchVisibility() }
                    .appElasticPress(
                        enabled = searchInteractive && !searchExpanded && animate,
                        state = searchElastic,
                        transformInBackdrop = searchGlassMotion,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.matchParentSize().biliPaiFloatingDockShell(
                        backdrop = glassBackdrop,
                        containerColor = containerColor,
                        pressProgress = 0f,
                        shape = shellShape,
                        enabled = glassBackdrop != null,
                        blurEnabled = blurActive,
                        hazeState = hazeState,
                        motionTier = motionTier,
                        forceLowBlurBudget = forceLowBlurBudget,
                        liquidGlassTuning = liquidGlassTuning,
                        interactionLayerBlock = searchElastic.layerBlock.takeIf { searchGlassMotion },
                        interactionState = searchElastic.takeIf { searchGlassMotion },
                    )
                )
                Box(
                    Modifier.matchParentSize()
                        .then(if (searchGlassMotion) Modifier.graphicsLayer(searchElastic.layerBlock) else Modifier)
                        .clip(shellShape)
                        .then(
                            if (searchInteractive && !searchExpanded) {
                                Modifier.clickable(role = Role.Button) {
                                    haptic(HapticType.LIGHT)
                                    if (inlineSearch || useDirectHomeSearch) {
                                        onSearchClick()
                                    } else {
                                        phaseBeforeSearch = phase
                                        requestSearchIme = true
                                        updatePhase(LinkedDockPhase.Search)
                                    }
                                }
                            } else Modifier,
                        )
                ) {
                    BiliPaiBottomBarSearchVisualContent(
                        expanded = expandSearchField,
                        query = query,
                        onQueryChange = { query = it },
                        onSubmit = {
                            val keyword = query.trim()
                            dismissSearch()
                            if (keyword.isEmpty()) onSearchClick() else onSearchKeywordSubmit(keyword)
                        },
                        contentColor = unselectedColor,
                        accentColor = AppContentColors.selectionAccent(glassBackdrop != null),
                        iconScale = { 1f },
                        fieldAlpha = searchFieldProgress,
                        interactive = searchInteractive && searchExpanded,
                        iconStyle = iconStyle,
                        glassSearchVisuals = glassBackdrop != null,
                        pendingUserImeRequest = requestSearchIme,
                        onUserImeRequestConsumed = { requestSearchIme = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalDockAnchorButton(
    modifier: Modifier,
    currentItem: BottomNavItem,
    visibleItems: List<BottomNavItem>,
    isSearchSelected: Boolean,
    dynamicUnreadCount: Int,
    itemColorIndices: Map<String, Int>,
    iconStyle: SharedFloatingBottomBarIconStyle,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    selectedColor: Color,
    description: String,
    shape: Shape,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val anchorTint = if (isSearchSelected) {
        selectedColor
    } else {
        resolveBottomBarSelectedContentColor(
            currentItem,
            resolveBottomBarItemColorBinding(currentItem, itemColorIndices),
            selectedColor,
        )
    }
    val skinIconPath = if (!isSearchSelected) {
        uiSkinDecoration?.iconPathFor(
            currentItem,
            selected = true,
            visibleItems = visibleItems,
        )
    } else {
        null
    }

    AppSurface(
        modifier = modifier
            .semantics {
                role = Role.Button
                contentDescription = description
            },
        shape = shape,
        enabled = enabled,
        color = Color.Transparent,
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            BottomBarReminderBadgeAnchor(
                item = if (isSearchSelected) null else currentItem,
                unreadCount = dynamicUnreadCount,
                floatingCompact = true,
            ) {
                when {
                    skinIconPath != null -> BottomBarSkinIcon(
                        iconPath = skinIconPath,
                        contentDescription = null,
                        selected = true,
                        size = resolveBottomBarCompactSkinHomeIconSize(),
                    )
                    isSearchSelected -> AppIcon(
                        imageVector = com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull("Search")
                            ?: if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                                MiuixIcons.Symbol.Search.toCachedImageVector()
                            } else {
                                Icons.Outlined.Search
                            },
                        contentDescription = null,
                        tint = anchorTint,
                        modifier = Modifier.size(22.dp),
                    )
                    else -> AppIcon(
                        imageVector = if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                            resolveHomeNavigationBarIcon(currentItem, selected = true)
                        } else {
                            resolveMaterialBottomBarIcon(currentItem, selected = true)
                        },
                        contentDescription = null,
                        tint = anchorTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalDockEntries(
    items: List<BottomNavItem>,
    currentItem: BottomNavItem,
    itemLabels: Map<String, String>,
    itemColorIndices: Map<String, Int>,
    dynamicUnreadCount: Int,
    dockWidth: Dp,
    showIcon: Boolean,
    showText: Boolean,
    iconStyle: SharedFloatingBottomBarIconStyle,
    iconCrossScaleEnabled: Boolean,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    skinContentColors: BottomBarSkinContentColors,
    selectedColor: Color,
    unselectedColor: Color,
    containerColor: Color,
    shellShape: Shape,
    selectionIndicatorColor: Color,
    showSearch: Boolean,
    isSearchSelected: Boolean,
    interactive: Boolean,
    darkTheme: Boolean,
    glassEnabled: Boolean,
    glassBackdrop: Backdrop?,
    liquidGlassTuning: LiquidGlassTuning,
    animate: Boolean,
    maxHeight: Dp,
    haptic: (HapticType) -> Unit,
    indicatorPositionProvider: (() -> Float)?,
    isPagerScrollInProgressProvider: () -> Boolean,
    isPagerDraggingProvider: (() -> Boolean)?,
    pagerTargetPositionProvider: (() -> Float)?,
    isPagerNavigatingProvider: (() -> Boolean)?,
    shellPressProgress: MutableState<(() -> Float)?>,
    dragHighlight: InteractiveHighlight?,
    onItemClick: (BottomNavItem) -> Unit,
    onItemDragSelect: (BottomNavItem) -> Unit,
    onSearchClick: () -> Unit,
) {
    val indicatorEdgeInset = 4.dp
    val indicatorWidth = dockWidth - indicatorEdgeInset * 2
    // 保留图标和文字的横向采样范围，沿切页方向拉长胶囊和等高槽位。
    val indicatorHeight = indicatorWidth + 12.dp
    val itemHeight = indicatorHeight + 4.dp
    val indicatorSlotInset = (itemHeight - indicatorHeight) / 2
    val shellEndPadding = indicatorEdgeInset - indicatorSlotInset
    val indicatorCornerRadiusDp = resolveFloatingDockIndicatorCornerRadiusDp(
        shellThicknessDp = dockWidth.value,
        indicatorThicknessDp = indicatorWidth.value,
        indicatorSlotExtentDp = indicatorHeight.value,
    )
    val indicatorShape: Shape = if (glassBackdrop != null) {
        GlassCapsuleShape
    } else {
        RoundedCornerShape(indicatorCornerRadiusDp.dp)
    }
    val hasSkinArtwork = !uiSkinDecoration?.bottomTrimImagePath.isNullOrBlank()
    val isLiquidGlassMode = glassBackdrop != null
    val searchIndex = if (showSearch) items.size else -1
    val entryCount = items.size + if (showSearch) 1 else 0
    val selectedIndex = if (isSearchSelected) searchIndex else items.indexOf(currentItem)
    val scrollState = rememberScrollState()
    val needsScroll = itemHeight * entryCount + shellEndPadding * 2 > maxHeight
    val scrollModifier = if (needsScroll) {
        Modifier.heightIn(max = maxHeight).verticalScroll(scrollState)
    } else {
        Modifier
    }

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGestures = WindowInsets.systemGestures
    val leftEdgeInsetPx = resolveFloatingDockDragEdgeInsetPx(
        systemInsetPx = systemGestures.getLeft(density, layoutDirection).toFloat(),
        fallbackPx = with(density) { 16.dp.toPx() },
    )
    val rightEdgeInsetPx = resolveFloatingDockDragEdgeInsetPx(
        systemInsetPx = systemGestures.getRight(density, layoutDirection).toFloat(),
        fallbackPx = with(density) { 16.dp.toPx() },
    )
    val screenWidthPx = LocalWindowInfo.current.containerSize.width.toFloat()
    var entriesWindowLeftPx by remember { mutableFloatStateOf(0f) }

    val slotHeightPx = with(density) { itemHeight.roundToPx().toFloat() }
    val topPaddingPx = with(density) { shellEndPadding.roundToPx() }
    val touchSlopSlots = LocalViewConfiguration.current.touchSlop / slotHeightPx
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestPagerPosition by rememberUpdatedState(indicatorPositionProvider)
    val latestPagerScrolling by rememberUpdatedState(isPagerScrollInProgressProvider)
    val latestPagerDragging by rememberUpdatedState(isPagerDraggingProvider)
    val latestPagerNavigating by rememberUpdatedState(isPagerNavigatingProvider)
    val latestSearchSelected by rememberUpdatedState(isSearchSelected)
    val latestDragHighlight by rememberUpdatedState(dragHighlight)
    val onDragSelect by rememberUpdatedState(onItemDragSelect)
    val openSearch by rememberUpdatedState(onSearchClick)
    val scope = rememberCoroutineScope()
    val latestHaptic by rememberUpdatedState(haptic)
    val hapticsEnabled by rememberUpdatedState(LocalAppThemeConfig.current.hapticFeedbackEnabled)
    val gestureHaptics = remember { LiquidDockHapticPolicy() }
    val lastIndex = (entryCount - 1).coerceAtLeast(0)
    var dragLandingTarget by remember(items, searchIndex, slotHeightPx, touchSlopSlots, glassEnabled, animate) {
        mutableStateOf<Int?>(null)
    }
    var manualMotion by remember(items, searchIndex, slotHeightPx, touchSlopSlots, glassEnabled, animate) {
        mutableStateOf(false)
    }
    val indicator = remember(scope, items, searchIndex, slotHeightPx, touchSlopSlots, glassEnabled, animate) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = latestSelectedIndex.coerceAtLeast(0).toFloat(),
            valueRange = 0f..lastIndex.toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = if (glassEnabled) FloatingBottomBarPressedScale else 52f / 56f,
            trackingMode = DampedDragTrackingMode.DIRECT,
            useMiuixIndicatorMotion = glassEnabled && animate,
            animateGestureFeedback = animate,
            canDrag = { localPos ->
                shouldAcceptFloatingDockDragAtWindowX(
                    windowX = entriesWindowLeftPx + localPos.x,
                    screenWidthPx = screenWidthPx,
                    leftInsetPx = leftEdgeInsetPx,
                    rightInsetPx = rightEdgeInsetPx,
                )
            },
            onDragStarted = { point ->
                dragLandingTarget = null
                manualMotion = true
                latestDragHighlight?.start(point)
                if (glassEnabled) gestureHaptics.start(targetValue, entryCount, touchSlopSlots)
            },
            onDrag = { _, amount ->
                latestDragHighlight?.let { it.updatePosition(it.currentPosition + amount) }
                val next = dragBySlotExtent(amount.y, slotHeightPx)
                if (glassEnabled && gestureHaptics.update(next, SystemClock.uptimeMillis()) && hapticsEnabled) {
                    latestHaptic(HapticType.GESTURE_STEP)
                }
            },
            onDragStopped = {
                latestDragHighlight?.release()
                val target = settleSelection()
                dragLandingTarget = resolveIndicatorOwnedTargetOnDragStop(
                    targetIndex = target,
                    selectedIndex = latestSelectedIndex,
                    hasExternalPagerPosition = latestPagerPosition != null && target != searchIndex,
                    indicatorPosition = value,
                )
                val hadFeedback = gestureHaptics.finish()
                if (target != latestSelectedIndex) {
                    val select = {
                        if (target == searchIndex) openSearch() else onDragSelect(items[target])
                    }
                    if (glassEnabled && hadFeedback) AppActionHaptics.runWithoutAdditionalFeedback(select)
                    else select()
                }
            },
            onDragCancelled = {
                latestDragHighlight?.release()
                gestureHaptics.finish()
                if (latestSelectedIndex >= 0) {
                    val selected = latestSelectedIndex.toFloat()
                    if (animate) animateToValue(selected, animatePress = false) else snapTo(selected)
                }
            },
        )
    }

    if (isLiquidGlassMode && animate && interactive && selectedIndex >= 0 && entryCount > 1) {
        DisposableEffect(indicator, shellPressProgress) {
            // 外壳在图层读取拖动和分页进度，槽位继续按静止尺寸布局。
            shellPressProgress.value = { indicator.pressProgress }
            onDispose { shellPressProgress.value = null }
        }
    }

    val visualSelectedIndex by remember(indicator, selectedIndex) {
        derivedStateOf {
            if (indicator.isDragging) indicator.value.roundToInt().coerceIn(0, lastIndex) else selectedIndex
        }
    }
    val gravityGate = rememberDecorativeAnimationGate(
        respectComponentMotion = false,
        respectSystemReduceMotion = false,
    )
    // 功能拖动在可见且页面活跃时保持可用，不因分屏失焦失效；装饰性分页跟随仍遵守窗口焦点。
    val dragActive = interactive && gravityGate.interactiveVisible && selectedIndex >= 0 && entryCount > 1
    val indicatorDrag = if (dragActive) {
        indicator.verticalModifier
    } else {
        Modifier
    }
    LaunchedEffect(indicator, dragActive, dragHighlight) {
        if (!dragActive) {
            indicator.cancelDrag(resetIdleFeedback = true)
            gestureHaptics.finish()
            dragHighlight?.cancel()
        }
    }
    val edgeScrollEnabled = dragActive && needsScroll && !LocalSystemReduceMotion.current
    LaunchedEffect(indicator, edgeScrollEnabled, scrollState, topPaddingPx, slotHeightPx, density) {
        if (!edgeScrollEnabled) return@LaunchedEffect
        scrollState.scrollDockWhileDragging(
            density = density,
            isDragging = { indicator.isDragging },
            slotExtentPx = { slotHeightPx },
            slotCenterInContentPx = { slot -> topPaddingPx + (indicator.targetValue + 0.5f) * slot },
            viewportExtentPx = { scrollState.viewportSize.toFloat() },
        ) { consumed, slot ->
            val next = indicator.dragBySlotExtent(consumed, slot)
            if (glassEnabled && gestureHaptics.update(next, SystemClock.uptimeMillis()) && hapticsEnabled) {
                latestHaptic(HapticType.GESTURE_STEP)
            }
        }
    }

    val pagerEffectsEnabled = isLiquidGlassMode && animate && interactive && gravityGate.active && selectedIndex >= 0 && entryCount > 1
    LaunchedEffect(indicator, lastIndex, pagerEffectsEnabled) {
        var previousPagerPosition: Float? = null
        var pagerBloomActive = false
        snapshotFlow {
            if (indicator.isDragging || latestSearchSelected) return@snapshotFlow null
            val pagerPosition = latestPagerPosition?.invoke() ?: return@snapshotFlow null
            val pagerMotion = latestPagerScrolling() ||
                latestPagerDragging?.invoke() == true || latestPagerNavigating?.invoke() == true
            Triple(pagerPosition, pagerMotion, dragLandingTarget?.let { indicator.value })
        }.collect { sample ->
            if (sample == null) {
                previousPagerPosition = null
                if (pagerBloomActive && !indicator.isDragging) indicator.release(waitForBloom = false)
                pagerBloomActive = false
                return@collect
            }
            val (pagerPosition, pagerMotion, landingPosition) = sample
            // 松手发起的换页由指示器的吸附收尾，避免分页从旧位置再拉动一次。
            val keepDragLanding = shouldSuppressExternalPagerIndicatorFollow(
                ownedTargetIndex = dragLandingTarget,
                previousExternalPosition = previousPagerPosition,
                externalPosition = pagerPosition,
                isPagerScrolling = pagerMotion,
                internalPosition = landingPosition,
            )
            previousPagerPosition = pagerPosition
            if (!keepDragLanding) {
                dragLandingTarget = null
                if (pagerMotion && latestSelectedIndex >= 0) {
                    manualMotion = false
                    pagerBloomActive = pagerBloomActive || shouldStartExternalPagerIndicatorPress(
                        effectsEnabled = pagerEffectsEnabled,
                        isPagerScrolling = pagerMotion,
                        externalPosition = pagerPosition,
                    )
                    if (pagerBloomActive) indicator.followPagerPosition(pagerPosition)
                    else indicator.snapTo(pagerPosition, trackVelocity = pagerEffectsEnabled)
                } else if (pagerBloomActive) {
                    pagerBloomActive = false
                    if (latestSelectedIndex >= 0) indicator.snapTo(pagerPosition)
                    indicator.release(waitForBloom = false)
                }
            }
        }
    }

    LaunchedEffect(indicator, selectedIndex, needsScroll, topPaddingPx) {
        if (selectedIndex < 0) return@LaunchedEffect
        val pagerMoving = isPagerScrollInProgressProvider() ||
            isPagerDraggingProvider?.invoke() == true ||
            isPagerNavigatingProvider?.invoke() == true
        val targetPos = pagerTargetPositionProvider?.invoke()
            ?.takeIf { pagerMoving && !isSearchSelected }
            ?.coerceIn(0f, lastIndex.toFloat())
            ?: selectedIndex.toFloat()
        if (isSearchSelected) dragLandingTarget = null
        if (!indicator.isDragging && dragLandingTarget == null && indicator.targetValue != targetPos) {
            manualMotion = false
            if (animate) indicator.animateToValue(targetPos, animatePress = false)
            else indicator.snapTo(targetPos)
        }
        if (needsScroll) {
            val viewportSize = snapshotFlow { scrollState.viewportSize }.first { it > 0 }
            val top = topPaddingPx + (selectedIndex * slotHeightPx).roundToInt()
            val bottom = top + slotHeightPx.roundToInt()
            val viewportEnd = scrollState.value + viewportSize
            when {
                selectedIndex == 0 -> scrollState.scrollTo(0)
                selectedIndex == lastIndex -> scrollState.scrollTo(scrollState.maxValue)
                top < scrollState.value -> scrollState.scrollTo(top)
                bottom > viewportEnd -> scrollState.scrollTo(bottom - viewportSize)
            }
        }
    }

    val elasticDockMotion = rememberGlassDockMotionStyle(isLiquidGlassMode) ==
        com.android.purebilibili.core.store.home.GlassMotionStyle.ELASTIC
    val wobble = rememberLiquidIndicatorWobble(
        // 手动拖动沿用一次位置吸附及缩放收尾。额外形变留给独立的点按和分页。
        enabled = animate && isLiquidGlassMode && !manualMotion,
        geometryKey = lastIndex,
        canSettle = { !indicator.isDragging && !isPagerScrollInProgressProvider() },
        selectionKey = { selectedIndex.takeIf { it >= 0 } },
        interactionActive = { indicator.isDragging },
        selectionMotionActive = {
            indicator.isDragging ||
                isPagerScrollInProgressProvider() ||
                isPagerDraggingProvider?.invoke() == true ||
                isPagerNavigatingProvider?.invoke() == true
        },
        elastic = elasticDockMotion,
    ) { indicator.value }
    val wobbleCanSettle = !indicator.isDragging && !isPagerScrollInProgressProvider()
    val verticalRecoilStretch: () -> Float = {
        resolveLiquidIndicatorRecoilStretch(wobble.value, wobbleCanSettle)
    }
    val indicatorScaleXProvider: () -> Float = {
        liquidWobbleScaleY(
            resolveFloatingDockIndicatorLayerScaleY(
                indicator.scaleY,
                indicator.velocity,
                elastic = elasticDockMotion,
            ),
            verticalRecoilStretch(),
        )
    }
    val indicatorScaleYProvider: () -> Float = {
        liquidWobbleScaleX(
            LiquidIndicatorMotion.scaleX(
                indicator.scaleX,
                indicator.velocity,
                elastic = elasticDockMotion,
            ),
            verticalRecoilStretch(),
        )
    }
    val indicatorOpticalProgressProvider: () -> Float = {
        maxOf(
            indicator.pressProgress,
            com.android.purebilibili.core.ui.animation.liquidIndicatorShapeProgress(
                indicatorScaleXProvider(),
                indicatorScaleYProvider(),
                FloatingBottomBarPressedScale,
            ),
        )
    }
    val latestIndicatorOpticalProgress = rememberUpdatedState(indicatorOpticalProgressProvider)
    val indicatorOpticalActive by remember {
        derivedStateOf { latestIndicatorOpticalProgress.value() > 0.001f }
    }
    val tabsBackdropSource = if (isLiquidGlassMode) {
        rememberChromeBackdropSource(drawContentToScreen = false)
    } else {
        null
    }
    val combinedBackdrop = if (glassBackdrop != null && tabsBackdropSource != null) {
        rememberCombinedBackdrop(
            glassBackdrop,
            tabsBackdropSource.backdrop,
            // 拖动放大后指示器左右超出竖向外壳，需先绘入底层页面背景，透镜才能在左右缝隙形成色散。
            includeFirst = { indicatorOpticalActive },
        )
    } else {
        glassBackdrop
    }
    val pillHighlight = if (isLiquidGlassMode) {
        rememberBiliPaiGravityHighlight(
            extraDegrees = 90f,
            width = resolveDockPillHighlightWidthDp(
                indicatorWidthDp = indicatorHeight.value,
                indicatorHeightDp = indicatorWidth.value,
            ).dp,
            active = animate && combinedBackdrop != null && indicatorOpticalActive && gravityGate.active,
        )
    } else {
        null
    }
    val baseHighlight = if (isLiquidGlassMode) {
        rememberBiliPaiGravityHighlight(
            extraDegrees = -45f,
            active = animate && combinedBackdrop != null && indicatorOpticalActive && gravityGate.active,
        )
    } else {
        null
    }

    @Composable
    fun EntriesColumn(isCaptureLayer: Boolean) {
        Column(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, item ->
                val label = resolveBottomNavItemLabel(item, itemLabels)
                val routeSelected = selectedIndex == index
                val skinIconPath = uiSkinDecoration?.iconPathFor(
                    item,
                    selected = routeSelected,
                    visibleItems = items,
                )
                val effectiveSelected = if (skinIconPath != null) {
                    routeSelected
                } else {
                    isCaptureLayer || (!isLiquidGlassMode && visualSelectedIndex == index)
                }
                val itemSelectedTint = resolveBottomBarSelectedContentColor(
                    item,
                    resolveBottomBarItemColorBinding(item, itemColorIndices),
                    selectedColor,
                )
                val reminderBadgeText = formatBottomBarDynamicReminderBadge(
                    if (shouldShowBottomBarDynamicReminderBadge(item, dynamicUnreadCount)) {
                        dynamicUnreadCount
                    } else {
                        0
                    }
                )
                val slotAlpha: () -> Float = {
                    if (isCaptureLayer || !isLiquidGlassMode || skinIconPath != null) {
                        1f
                    } else {
                        val coverage = (1f - abs(index.toFloat() - indicator.value)).coerceIn(0f, 1f)
                        resolveFloatingDockBaseContentAlpha(isLiquidGlass = true, coverage = coverage)
                    }
                }
                val slotScale: () -> Float = {
                    val coverage = (1f - abs(index.toFloat() - indicator.value)).coerceIn(0f, 1f)
                    resolveNavigationIconCrossScale(
                        enabled = iconCrossScaleEnabled && skinIconPath == null,
                        coverage = coverage,
                    )
                }
                VerticalDockSlot(
                    modifier = Modifier
                        .height(itemHeight)
                        .then(if (!isCaptureLayer && routeSelected) indicatorDrag else Modifier),
                    description = label,
                    hasLabel = showText,
                    shape = indicatorShape,
                    enabled = interactive && !isCaptureLayer,
                    selected = routeSelected,
                    isCaptureLayer = isCaptureLayer,
                    selectedColor = itemSelectedTint,
                    contentColor = if (isCaptureLayer) itemSelectedTint else unselectedColor,
                    slotAlpha = slotAlpha,
                    selectionScale = slotScale,
                    onClick = {
                        if (!routeSelected) {
                            dragLandingTarget = null
                            manualMotion = false
                        }
                        onItemClick(item)
                    },
                ) {
                    SharedBottomBarTabVisual(
                        item = item,
                        label = label,
                        selected = effectiveSelected,
                        showIcon = showIcon,
                        showText = showText,
                        iconStyle = iconStyle,
                        skinIconPath = skinIconPath,
                        dynamicUnreadCount = dynamicUnreadCount,
                        labelScrimColor = skinContentColors.labelScrimColor,
                        labelScrimAlpha = skinContentColors.labelScrimAlpha,
                        hasSkinArtwork = hasSkinArtwork,
                        reminderBadgeText = reminderBadgeText,
                    )
                }
            }
            if (showSearch) {
                val routeSelected = selectedIndex == searchIndex
                val searchLabel = stringResource(R.string.common_search)
                val searchIcon = com.android.purebilibili.core.ui.rememberAppPhosphorIconOrNull("Search")
                    ?: if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                        MiuixIcons.Symbol.Search.toCachedImageVector()
                    } else {
                        Icons.Outlined.Search
                    }
                val slotAlpha: () -> Float = {
                    if (isCaptureLayer || !isLiquidGlassMode) {
                        1f
                    } else {
                        val coverage = (1f - abs(searchIndex.toFloat() - indicator.value)).coerceIn(0f, 1f)
                        resolveFloatingDockBaseContentAlpha(isLiquidGlass = true, coverage = coverage)
                    }
                }
                val slotScale: () -> Float = {
                    val coverage = (1f - abs(searchIndex.toFloat() - indicator.value)).coerceIn(0f, 1f)
                    resolveNavigationIconCrossScale(
                        enabled = iconCrossScaleEnabled,
                        coverage = coverage,
                    )
                }
                VerticalDockSlot(
                    modifier = Modifier
                        .height(itemHeight)
                        .then(if (!isCaptureLayer && routeSelected) indicatorDrag else Modifier),
                    description = searchLabel,
                    hasLabel = showText,
                    shape = indicatorShape,
                    enabled = interactive && !isCaptureLayer,
                    selected = routeSelected,
                    isCaptureLayer = isCaptureLayer,
                    selectedColor = selectedColor,
                    contentColor = if (isCaptureLayer) selectedColor else unselectedColor,
                    slotAlpha = slotAlpha,
                    selectionScale = slotScale,
                    onClick = onSearchClick,
                ) {
                    SharedBottomBarTabVisual(
                        item = null,
                        label = searchLabel,
                        selected = isCaptureLayer || (!isLiquidGlassMode && visualSelectedIndex == searchIndex),
                        showIcon = showIcon,
                        showText = showText,
                        iconStyle = iconStyle,
                        skinIconPath = null,
                        dynamicUnreadCount = 0,
                        labelScrimColor = skinContentColors.labelScrimColor,
                        labelScrimAlpha = skinContentColors.labelScrimAlpha,
                        hasSkinArtwork = hasSkinArtwork,
                        reminderBadgeText = null,
                        customIcon = searchIcon,
                    )
                }
            }
        }
    }

    Box(
        modifier = scrollModifier
            .onGloballyPositioned { entriesWindowLeftPx = it.positionInWindow().x }
            .padding(vertical = shellEndPadding)
            .graphicsLayer { clip = false }
            .then(gravityGate.modifier),
    ) {
        if (selectedIndex >= 0) {
            val recoilStretch: () -> Float = {
                resolveLiquidIndicatorRecoilStretch(wobble.value, wobbleCanSettle)
            }
            val indicatorLayout = Modifier
                .align(Alignment.TopCenter)
                .padding(top = indicatorSlotInset)
                .graphicsLayer {
                    val edgeTranslation = if (wobble.enabled) {
                        liquidWobbleEdgeTranslationPx(
                            stretch = recoilStretch(),
                            position = indicator.value,
                            lastIndex = lastIndex,
                            extentPx = (entryCount * slotHeightPx),
                            edgeInsetPx = indicatorEdgeInset.toPx(),
                            baseScale = indicator.scaleX,
                        )
                    } else {
                        0f
                    }
                    translationY = indicator.value * slotHeightPx + edgeTranslation
                }
                .size(indicatorWidth, indicatorHeight)
            Box(
                when {
                    // 透镜在前景显示采样内容，普通选中底色随布局顺序画在图标下方。
                    combinedBackdrop != null -> indicatorLayout.zIndex(2f).floatingDockIndicatorOptics(
                        backdrop = combinedBackdrop,
                        shape = indicatorShape,
                        thickness = indicatorWidth,
                        shellExtent = dockWidth,
                        tuning = liquidGlassTuning,
                        darkTheme = darkTheme,
                        progressProvider = indicatorOpticalProgressProvider,
                        scaleXProvider = indicatorScaleXProvider,
                        scaleYProvider = indicatorScaleYProvider,
                        highlightProvider = { pillHighlight?.value },
                        highlightAlphaProvider = indicatorOpticalProgressProvider,
                        vertical = true,
                        // 竖向指示器仅在左右凸出外壳的缝隙带色散，避免上下壳内边缘出现多余色边。
                        gapOnlyDispersion = true,
                    )
                    glassEnabled -> indicatorLayout.clip(indicatorShape).drawBehind {
                        drawHomeIndicatorSurface(progress = 0f, darkTheme = darkTheme)
                    }
                    else -> indicatorLayout.background(selectionIndicatorColor, indicatorShape)
                }
            )
        }

        EntriesColumn(isCaptureLayer = false)

        if (tabsBackdropSource != null && glassBackdrop != null && selectedIndex >= 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics {}
                    .then(tabsBackdropSource.modifier),
            ) {
                Box(
                    Modifier
                        .matchParentSize()
                        .biliPaiFloatingDockCaptureSurface(
                            backdrop = glassBackdrop,
                            containerColor = containerColor,
                            shape = shellShape,
                            liquidGlassTuning = liquidGlassTuning,
                        )
                        .drawWithContent {
                            drawContent()
                            val optical = indicatorOpticalProgressProvider().coerceIn(0f, 1f)
                            if (optical > 0.001f) {
                                baseHighlight?.value?.let { stroke ->
                                    drawGlassEdgeStroke(
                                        shellShape,
                                        stroke,
                                        optical,
                                    )
                                }
                            }
                        }
                )
                EntriesColumn(isCaptureLayer = true)
            }
        }
    }
}

@Composable
private fun VerticalDockSlot(
    modifier: Modifier,
    description: String,
    hasLabel: Boolean,
    shape: Shape,
    enabled: Boolean,
    selected: Boolean,
    isCaptureLayer: Boolean,
    selectedColor: Color,
    contentColor: Color,
    slotAlpha: () -> Float,
    selectionScale: () -> Float,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val clickModifier = if (isCaptureLayer) {
        Modifier
    } else {
        Modifier
            .clip(shape)
            .clickable(
                enabled = enabled,
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .then(clickModifier)
            .semantics {
                if (!isCaptureLayer) {
                    role = Role.Tab
                    this.selected = selected
                    if (!hasLabel) contentDescription = description
                }
            }
            .graphicsLayer {
                alpha = slotAlpha()
                clip = false
            },
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val columnScope = this
        CompositionLocalProvider(
            MiuixLocalContentColor provides contentColor,
            M3LocalContentColor provides contentColor,
            LocalFloatingBottomBarContentColor provides contentColor,
            LocalFloatingBottomBarSelectedContentColor provides selectedColor,
            LocalFloatingBottomBarItemSelectionScale provides selectionScale,
            LocalFloatingBottomBarActiveContent provides isCaptureLayer,
        ) {
            content(columnScope)
        }
    }
}
