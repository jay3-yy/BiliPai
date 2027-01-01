package com.android.purebilibili.feature.home.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.liquidglass.primitives.setGlassRoundRect
import com.android.purebilibili.core.ui.liquidglass.primitives.withGlassCorners
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppContentColors

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.appElasticPress
import com.android.purebilibili.core.ui.components.rememberAppElasticPressState
import androidx.compose.animation.core.EaseInCubic
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.ui.graphics.TransformOrigin
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.audio.screen.AUDIO_NOW_PLAYING_PRESENCE_ENTER_SLIDE_DP
import com.android.purebilibili.feature.audio.screen.resolveAudioNowPlayingPresenceAlpha
import com.android.purebilibili.feature.home.LocalHomeScrollOffset
import com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress
import com.android.purebilibili.feature.search.BOTTOM_SUGGEST_DIAG_TAG
import com.android.purebilibili.feature.search.resolveSearchSuggestionSurfaceMode
import dev.chrisbanes.haze.HazeState
import top.yukonga.miuix.kmp.blur.Backdrop
import kotlin.math.roundToInt

@Composable
internal fun LinkedBottomDock(
    currentItem: BottomNavItem,
    searchEnabled: Boolean,
    /** 「底栏搜索联想」开关。首页胶囊由本组件渲染，必须在这里接联想数据而非 Chrome。 */
    bottomBarSearchSuggestionEnabled: Boolean = false,
    searchInsideDock: Boolean = false,
    collapseRequested: Boolean,
    onSearchClick: () -> Unit,
    onSearchKeywordSubmit: (String) -> Unit,
    containerColor: Color,
    backdrop: Backdrop?,
    glassEnabled: Boolean,
    liquidGlassTuning: LiquidGlassTuning,
    iconStyle: SharedFloatingBottomBarIconStyle,
    navigationItemCount: Int,
    navigationLabelMode: Int,
    navigationMinEdgePadding: androidx.compose.ui.unit.Dp,
    nowPlayingContent: LinkedDockNowPlayingSlot?,
    dockPhase: LinkedDockPhase? = null,
    onDockPhaseChange: ((LinkedDockPhase) -> Unit)? = null,
    isTopLevelDestination: Boolean = true,
    isSearchSelected: Boolean = false,
    mergeOnScrollDownEnabled: Boolean = true,
    compactOnScrollEnabled: Boolean = false,
    currentLabel: String = "",
    animateNowPlayingPresence: Boolean = true,
    hasUiSkinDecoration: Boolean = false,
    uiSkinDecoration: BottomBarUiSkinDecoration? = null,
    visibleItems: List<BottomNavItem> = emptyList(),
    modifier: Modifier = Modifier,
    blurEnabled: Boolean = false,
    hazeState: HazeState? = null,
    navigationContent: @Composable (allocatedWidth: Dp, onInlineSearchClick: (() -> Unit)?) -> Unit,
) {
    com.android.purebilibili.core.ui.components.ProvideAppElasticFeedback {
        val searchHaptic = com.android.purebilibili.core.util.rememberHapticFeedback(
            com.android.purebilibili.core.ui.AppHapticScene.NAVIGATION,
        )
        val hasAudio = nowPlayingContent != null
        val effectiveSearchInsideDock = searchEnabled && searchInsideDock
        val searchMergeEnabled = searchEnabled && mergeOnScrollDownEnabled && !effectiveSearchInsideDock
        val reduceMotion = LocalSystemReduceMotion.current ||
            !com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
        val playbackPresence = rememberLinkedDockPlaybackPresence(
            content = nowPlayingContent,
            animatePresence = animateNowPlayingPresence,
            reduceMotion = reduceMotion,
        )
        val useNavigationCompact = shouldUseScrollCompactNavigation(
            enabled = compactOnScrollEnabled,
            hasAudio = hasAudio,
            retainingAudio = playbackPresence.retainingSlot,
            searchMergeEnabled = searchMergeEnabled,
        )
        var compactNavigation by remember(currentItem, useNavigationCompact) { mutableStateOf(false) }
        var internalPhase by remember(currentItem, searchEnabled) {
            mutableStateOf(
                resolveLinkedDockInitialPhase(
                    currentItem = currentItem,
                    collapseRequested = collapseRequested && mergeOnScrollDownEnabled,
                    hasAudio = hasAudio,
                    savedPhase = dockPhase,
                    searchMergeEnabled = searchMergeEnabled,
                )
            )
        }
        val phase = dockPhase ?: internalPhase
        val updatePhase: (LinkedDockPhase) -> Unit = { newPhase ->
            if (dockPhase != null && onDockPhaseChange != null) {
                onDockPhaseChange(newPhase)
            } else {
                internalPhase = newPhase
            }
        }
        LaunchedEffect(useNavigationCompact, currentItem, isTopLevelDestination) {
            if (useNavigationCompact && isTopLevelDestination && phase != LinkedDockPhase.Search) {
                updatePhase(LinkedDockPhase.Expanded)
            }
        }
        LaunchedEffect(effectiveSearchInsideDock, phase) {
            if (effectiveSearchInsideDock && phase == LinkedDockPhase.Search) {
                updatePhase(
                    resolveLinkedDockPhaseOnSearchDismiss(
                        hasAudio = hasAudio,
                        previousPhase = LinkedDockPhase.Expanded,
                        searchMergeEnabled = false,
                    )
                )
            }
        }
        LaunchedEffect(phase) {
            if (phase == LinkedDockPhase.Search) compactNavigation = false
        }
        LaunchedEffect(hasAudio, searchMergeEnabled, dockPhase != null) {
            // 外部相位由实际播放会话驱动，导航暂时撤掉播放槽时保留原来的合体落点。
            if (dockPhase == null) {
                val reconciled = resolveLinkedDockPhaseOnAudioChange(phase, hasAudio, searchMergeEnabled)
                if (reconciled != phase) updatePhase(reconciled)
            }
        }
        var query by remember { mutableStateOf("") }
        LaunchedEffect(phase) {
            if (shouldResetLinkedDockSearchQuery(phase)) {
                query = ""
            }
        }
        // 首页搜索开启时胶囊实际由本组件渲染（BiliPaiFloatingBottomBar 把搜索交给
        // LinkedBottomDock，Chrome 里的 BiliPaiBottomBarSearchSlot 不会组合），
        // 联想 ViewModel 必须在这里持有并随输入更新，否则永远不会发 main/suggest。
        val suggestionViewModel = rememberBottomBarSuggestionViewModel()
        val suggestionConfig = LocalBottomBarSuggestionConfig.current
        val suggestions by suggestionViewModel.suggestions.collectAsStateWithLifecycle()
        var suggestionDismissed by remember { mutableStateOf(false) }
        var capsuleBounds by remember { mutableStateOf<Rect?>(null) }
        val lowBlurBudgetForced = isLowBlurBudgetForced()
        val suggestionSurfaceMode = resolveSearchSuggestionSurfaceMode(
            glassEnabled = glassEnabled,
            hasBackdrop = backdrop != null,
            sdkInt = android.os.Build.VERSION.SDK_INT,
            lowBlurBudgetForced = lowBlurBudgetForced,
        )
        LaunchedEffect(phase, bottomBarSearchSuggestionEnabled) {
            if (phase != LinkedDockPhase.Search || !bottomBarSearchSuggestionEnabled) {
                suggestionDismissed = false
                suggestionViewModel.clear()
            }
        }
        var pendingUserImeRequest by remember { mutableStateOf(false) }
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val scroll = LocalHomeScrollOffset.current
        val scrolling = LocalHomeFeedScrollInProgress.current
        val currentPhase by rememberUpdatedState(phase)
        val latestUpdatePhase by rememberUpdatedState(updatePhase)
        val threshold = with(LocalDensity.current) { 24.dp.toPx() }
        val consumesDockScroll = isTopLevelDestination || (isSearchSelected && hasAudio)
        LaunchedEffect(currentItem, hasAudio, searchEnabled, scroll, scrolling, threshold, consumesDockScroll, mergeOnScrollDownEnabled, glassEnabled, useNavigationCompact) {
            collectLinkedDockScroll(
                offset = scroll,
                scrolling = scrolling,
                enabled = { consumesDockScroll && currentPhase != LinkedDockPhase.Search },
            ) { offset, delta, accumulated ->
                if (useNavigationCompact) {
                    val compact = resolveScrollCompactIntent(accumulated, threshold)
                    if (compact != null) compactNavigation = compact
                    compact != null
                } else {
                    // 原生路径到顶部立即展开，玻璃按完整反向阈值恢复。
                    val target = if (!glassEnabled && offset <= 0f && delta < 0f) {
                        LinkedDockPhase.Expanded
                    } else resolveLinkedDockScrollPhase(
                        accumulatedPx = accumulated,
                        thresholdPx = threshold,
                        hasAudio = hasAudio,
                        searchEnabled = searchEnabled && !effectiveSearchInsideDock,
                        mergeOnScrollDownEnabled = mergeOnScrollDownEnabled,
                    )
                    if (target != null) latestUpdatePhase(target)
                    target != null
                }
            }
        }
        // Keep the dock phase while a child destination covers the current tab. Keying this effect
        // by isTopLevelDestination made the returning page re-expand/re-collapse the playback strip,
        // which also shifted the predictive-back target after the gesture had started.
        // Skip while the list is scrolling so resting phase does not fight scroll-driven search size.
        LaunchedEffect(currentItem, useNavigationCompact, searchMergeEnabled, mergeOnScrollDownEnabled) {
            if (
                isTopLevelDestination && !useNavigationCompact &&
                currentItem != BottomNavItem.HOME &&
                currentPhase != LinkedDockPhase.Search &&
                !scrolling.value
            ) {
                updatePhase(resolveLinkedDockRestingPhase(
                    collapseRequested && mergeOnScrollDownEnabled, hasAudio, searchMergeEnabled,
                ))
            }
        }
        fun expand() {
            focusManager.clearFocus()
            keyboardController?.hide()
            updatePhase(LinkedDockPhase.Expanded)
        }
        var phaseBeforeSearch by remember { mutableStateOf(LinkedDockPhase.Expanded) }
        val backEnabled = shouldEnableLinkedDockBackHandler(
            phase = phase,
            isTopLevelDestination = isTopLevelDestination,
        )
        BackHandler(enabled = backEnabled) {
            focusManager.clearFocus()
            keyboardController?.hide()
            updatePhase(resolveLinkedDockPhaseOnSearchDismiss(hasAudio, phaseBeforeSearch, searchMergeEnabled))
        }
        val glassMorphMotion = glassEnabled && !hasUiSkinDecoration
        val dockMotionStyle = rememberGlassDockMotionStyle(
            enabled = glassMorphMotion,
        )
        val transition = updateTransition(targetState = phase, label = "linkedBottomDock")
        // 液态玻璃路径拆分水平/垂直两轴弹簧（收起先缩窄再落槽、展开先抬升再铺开）；
        // 非玻璃路径保持双轴共用同一原生弹簧，反向时均由 Compose 保留速度。
        val merge = transition.animateFloat(
            transitionSpec = {
                if (reduceMotion) {
                    snap()
                } else {
                    glassDockHorizontalMorphSpring(
                        glassEnabled = glassMorphMotion,
                        style = dockMotionStyle,
                        expanding = linkedDockMotionExpanding(initialState, targetState),
                        visibilityThreshold = SCROLL_COMPACT_VISIBILITY_THRESHOLD,
                    )
                }
            },
            label = "dockMerge",
        ) { if (it == LinkedDockPhase.Expanded) 0f else 1f }
        val mergeVertical = transition.animateFloat(
            transitionSpec = {
                if (reduceMotion) {
                    snap()
                } else {
                    glassDockVerticalMorphSpring(
                        glassEnabled = glassMorphMotion,
                        style = dockMotionStyle,
                        expanding = linkedDockMotionExpanding(initialState, targetState),
                        visibilityThreshold = SCROLL_COMPACT_VISIBILITY_THRESHOLD,
                    )
                }
            },
            label = "dockMergeVertical",
        ) { if (it == LinkedDockPhase.Expanded) 0f else 1f }
        val search = transition.animateFloat(
            transitionSpec = {
                if (reduceMotion) {
                    snap()
                } else {
                    glassDockHorizontalMorphSpring(
                        glassEnabled = glassMorphMotion,
                        style = dockMotionStyle,
                        expanding = linkedDockMotionExpanding(initialState, targetState),
                        visibilityThreshold = SCROLL_COMPACT_VISIBILITY_THRESHOLD,
                    )
                }
            },
            label = "dockSearch",
        ) { if (it == LinkedDockPhase.Search || it == LinkedDockPhase.Compact) 1f else 0f }
        fun openSearch() {
            searchHaptic(com.android.purebilibili.core.util.HapticType.LIGHT)
            phaseBeforeSearch = phase
            pendingUserImeRequest = true
            updatePhase(LinkedDockPhase.Search)
        }
        val density = LocalDensity.current
        val imeInsets = WindowInsets.ime
        val imeSettled by remember(density, imeInsets) {
            derivedStateOf { imeInsets.getBottom(density) == 0 }
        }
        val mergeProgressProvider = remember(merge) {
            { merge.value.coerceIn(0f, 1f) }
        }
        val searchProgressProvider = remember(search) {
            { search.value.coerceIn(0f, 1f) }
        }
        val identityIconScaleProvider = remember { { 1f } }

        val presence = playbackPresence.progress
        val slotEntering = playbackPresence.entering
        val nowPlayingLayoutStable = transition.currentState == transition.targetState &&
            !transition.isRunning && !presence.isRunning && imeSettled
        val presenceProgressProvider = remember(presence) {
            { presence.value.coerceIn(0f, 1f) }
        }
        // 入场期间槽宽直接取目标值，退出时沿右缘收起。
        val slotGeometryPresenceProvider = remember(slotEntering, presence) {
            { if (slotEntering.value) 1f else presence.value.coerceIn(0f, 1f) }
        }
        val nowPlayingSlot = playbackPresence.content

        val nativeMiuixNavigation = com.android.purebilibili.core.ui.isMiuixNonGlassEnabled() && !hasUiSkinDecoration
        val shape = resolveSharedBottomBarCapsuleShape().withGlassCorners(glassEnabled)
        val contentColor = AppContentColors.primaryText()
        // Only glass accents use the exact picked color; native and neutral actions retain their roles.
        val accentColor = AppContentColors.selectionAccent(glassEnabled)
        val navigationColor = com.android.purebilibili.core.ui.AppInteractionColors.nativeNavigation(
            com.android.purebilibili.core.ui.AppNavigationColorRole.BAR,
        )?.selectedContent ?: accentColor
        val navBarBottomPadding = WindowInsets.navigationBars
            .asPaddingValues()
            .calculateBottomPadding()
        // 未开启系统底部导航条时保证最小 20dp 底部抬高间距，避免悬浮底栏贴边过低。
        val effectiveDockBottomPadding = maxOf(navBarBottomPadding + 8.dp, 20.dp)
        BoxWithConstraints(
            // 仅底栏自己的输入态避让键盘。顶部搜索或其他页面收键盘时，
            // 首页底栏保持原落点，不能跟随尚未归零的 IME inset 上下跳动。
            modifier = modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    if (shouldLinkedDockAvoidIme(phase, isTopLevelDestination)) WindowInsets.ime
                    else WindowInsets(0, 0, 0, 0),
                )
                .padding(start = 12.dp, top = 8.dp, end = 12.dp, bottom = effectiveDockBottomPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val density = LocalDensity.current
            val maximumWidth: Int
            val button: Int
            val barHeight: Int
            val controlHeight: Int
            val gap: Int
            val verticalGap: Int
            with(density) {
                maximumWidth = constraints.maxWidth.coerceAtMost(600.dp.roundToPx())
                button = resolveBiliPaiBottomBarSearchCircleSize().roundToPx()
                barHeight = resolveBiliPaiBottomBarDockHeight(
                    searchExpanded = false,
                    hasUiSkinDecoration = hasUiSkinDecoration,
                    nativeMiuixNavigation = nativeMiuixNavigation,
                ).roundToPx()
                controlHeight = barHeight
                gap = 8.dp.roundToPx()
                verticalGap = 4.dp.roundToPx()
            }
            fun compactControlSize(): Int {
                val compact = with(density) {
                    com.android.purebilibili.feature.audio.screen.resolveAudioNowPlayingBarHeightDp(
                        merge.value, search.value,
                    ).dp.roundToPx()
                }
                val progress = if (hasAudio) merge.value.coerceIn(0f, 1f) else 0f
                return (button + (compact - button) * progress).roundToInt()
            }
            val expandedGlassSearchHeight = with(density) { 48.dp.roundToPx() }
            fun searchVisualHeight(): Int {
                val restingHeight = compactControlSize()
                return if (glassEnabled) {
                    (restingHeight + (expandedGlassSearchHeight - restingHeight) *
                        search.value.coerceIn(0f, 1f)).roundToInt()
                } else restingHeight
            }
            // 两行宿主与导航行高度固定；搜索框仅在自身测量、放置阶段读取展开进度，
            // 不把搜索框高度变化传回页面组合或整条底栏的测量。
            val containerHeight = barHeight + verticalGap + barHeight
            val navRowY = containerHeight - barHeight
            val controlRowY = navRowY + (barHeight - controlHeight) / 2

            val preferredNavigationWidth = with(density) {
                resolveBiliPaiFloatingBottomBarWidth(
                    containerWidth = maximumWidth.toDp(),
                    itemCount = navigationItemCount,
                    minEdgePadding = navigationMinEdgePadding,
                    labelMode = navigationLabelMode,
                    cornerRadius = with(density) { barHeight.toDp() / 2 },
                ).roundToPx()
            }
            val reservedSearchWidth = if (searchEnabled && !effectiveSearchInsideDock) button + gap else 0
            val expandedNavigationWidth = preferredNavigationWidth.coerceAtMost(
                (maximumWidth - reservedSearchWidth).coerceAtLeast(0)
            )
            val navWidth = expandedNavigationWidth.coerceAtMost(maximumWidth)
            val allocatedNavigationWidth = with(density) { navWidth.toDp() }
            val navigationX = resolveLinkedDockNavigationX(
                maximumWidth = maximumWidth,
                navigationWidth = navWidth,
                button = button,
                gap = gap,
                searchEnabled = searchEnabled,
                searchInsideDock = effectiveSearchInsideDock,
            )
            val navMorphClipShape = remember(merge, navWidth, barHeight, button, hasAudio, search) {
                object : androidx.compose.ui.graphics.Shape {
                    override fun createOutline(
                        size: androidx.compose.ui.geometry.Size,
                        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                        density: androidx.compose.ui.unit.Density,
                    ): androidx.compose.ui.graphics.Outline {
                        val amount = merge.value.coerceIn(0f, 1f)
                        val targetSize = compactControlSize()
                        val width = resolveScrollCompactExtent(navWidth, targetSize, amount).toFloat()
                        val height = resolveScrollCompactExtent(barHeight, targetSize, amount).toFloat()
                        val top = (barHeight - height) / 2f
                        return androidx.compose.ui.graphics.Outline.Generic(androidx.compose.ui.graphics.Path().apply {
                            setGlassRoundRect(androidx.compose.ui.geometry.Rect(0f, top, width, top + height), height / 2f)
                        })
                    }
                }
            }

            // Glass keeps the navigation/backdrop mounted across both endpoints. At the compact
            // endpoint skip placement so the hidden row neither draws nor intercepts touches.
            // Native toolbars retain their original composition and motion behavior.
            val collapsedAtRest = phase != LinkedDockPhase.Expanded && !transition.isRunning
            val searchElasticState = rememberAppElasticPressState(
                feedbackStrength = com.android.purebilibili.core.ui.components.APP_SEARCH_ELASTIC_FEEDBACK_STRENGTH,
            )
            Box(
                modifier = Modifier.size(
                    with(density) { maximumWidth.toDp() },
                    with(density) { containerHeight.toDp() },
                )
            ) {
                if (glassEnabled || !collapsedAtRest) {
                    // Place the unplaced-when-collapsed gate on an outer Box so skipping
                    // placeRelative leaves the inner child LayoutNode unplaced (child.isPlaced=false)
                    // and skipped by Compose hit testing across both glass and skin paths.
                    Box(
                        modifier = Modifier
                            // 展开态底栏置于听视频小横条上方，确保拖拽上移与液态玻璃透镜放大时不被横条遮挡，
                            // 同时不改变 miuixBackdrop 捕获层与绘制树结构。
                            .zIndex(if (phase == LinkedDockPhase.Expanded) 2f else 0f)
                            .offset {
                                if (glassMorphMotion) {
                                    val compactX = (button - compactControlSize()) / 2
                                    val x = (navigationX + (compactX - navigationX) *
                                        merge.value.coerceIn(0f, 1f)).roundToInt()
                                    IntOffset(x, navRowY)
                                } else {
                                    IntOffset(navigationX, navRowY)
                                }
                            }
                            .size(
                                allocatedNavigationWidth,
                                with(density) { barHeight.toDp() },
                            )
                            .then(
                                if (glassEnabled) Modifier.layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    layout(placeable.width, placeable.height) {
                                        if (merge.value < 0.999f) {
                                            placeable.placeRelative(0, 0)
                                        }
                                    }
                                } else Modifier
                            ),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (glassMorphMotion) {
                                        alpha = 1f - resolveLinkedDockGlassHandoffProgress(merge.value)
                                        val shouldClip = merge.value > 0f
                                        if (shouldClip) {
                                            this.shape = navMorphClipShape
                                        }
                                        clip = shouldClip
                                        scaleX = 1f
                                        scaleY = 1f
                                    } else {
                                        // 退出窗口（前 34%）ease-in 淡出；全程向左侧圆钮方向
                                        // 轻微收拢缩放，读作"并入圆钮"而非原地溶解。
                                        val exitProgress = (merge.value / 0.34f).coerceIn(0f, 1f)
                                        alpha = if (glassEnabled) {
                                            1f - resolveLinkedDockGlassHandoffProgress(merge.value)
                                        } else 1f - EaseInCubic.transform(exitProgress)
                                        val collapse = EaseOutCubic.transform(merge.value.coerceIn(0f, 1f))
                                        scaleX = 1f - 0.10f * collapse
                                        scaleY = 1f - 0.10f * collapse
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                    }
                                }
                                .pointerInput(phase) {
                                    if (phase != LinkedDockPhase.Expanded) {
                                        consumeHiddenDockTaps()
                                    }
                                }
                                .then(
                                    if (phase != LinkedDockPhase.Expanded) {
                                        Modifier.clearAndSetSemantics {}
                                    } else {
                                        Modifier
                                    }
                                ),
                        ) {
                            CompositionLocalProvider(
                                LocalDockNavigationInteractive provides (phase == LinkedDockPhase.Expanded),
                            ) {
                                val inlineSearchAction: (() -> Unit)? = if (effectiveSearchInsideDock) {
                                    {
                                        searchHaptic(com.android.purebilibili.core.util.HapticType.LIGHT)
                                        onSearchClick()
                                    }
                                } else null
                                if (compactOnScrollEnabled) {
                                    ScrollCompactNavigation(
                                        compact = useNavigationCompact && compactNavigation && phase == LinkedDockPhase.Expanded,
                                        currentItem = currentItem,
                                        currentLabel = currentLabel,
                                        iconStyle = iconStyle,
                                        expandedWidthPx = navWidth,
                                        expandedHeightPx = barHeight,
                                        buttonSizePx = button.coerceAtMost(navWidth),
                                        backdrop = backdrop,
                                        containerColor = containerColor,
                                        glassEnabled = glassEnabled,
                                        blurEnabled = blurEnabled,
                                        hazeState = hazeState,
                                        liquidGlassTuning = liquidGlassTuning,
                                        uiSkinDecoration = uiSkinDecoration,
                                        onExpand = { compactNavigation = false },
                                        content = {
                                            navigationContent(allocatedNavigationWidth, inlineSearchAction)
                                        },
                                    )
                                } else {
                                    navigationContent(allocatedNavigationWidth, inlineSearchAction)
                                }
                            }
                        }
                    }
                }
                LinkedDockCompactHomeButtonSlot(
                    density = density,
                    controlHeight = controlHeight,
                    button = button,
                    barHeight = barHeight,
                    navWidth = navWidth,
                    navigationX = navigationX,
                    navRowY = navRowY,
                    controlRowY = controlRowY,
                    phase = phase,
                    glassEnabled = glassEnabled,
                    glassMorphMotion = glassMorphMotion,
                    blurEnabled = blurEnabled,
                    backdrop = backdrop,
                    hazeState = hazeState,
                    liquidGlassTuning = liquidGlassTuning,
                    containerColor = containerColor,
                    navigationColor = navigationColor,
                    shape = shape,
                    uiSkinDecoration = uiSkinDecoration,
                    currentItem = currentItem,
                    visibleItems = visibleItems,
                    currentLabel = currentLabel,
                    iconStyle = iconStyle,
                    compactControlSize = ::compactControlSize,
                    mergeProgressProvider = mergeProgressProvider,
                    onExpand = ::expand,
                )
                if (nowPlayingSlot != null) {
                    LinkedDockNowPlayingSlotHost(
                        nowPlayingSlot = nowPlayingSlot,
                        density = density,
                        maximumWidth = maximumWidth,
                        button = button,
                        barHeight = barHeight,
                        gap = gap,
                        verticalGap = verticalGap,
                        navRowY = navRowY,
                        searchEnabled = searchEnabled,
                        hasAudio = hasAudio,
                        phase = phase,
                        glassMorphMotion = glassMorphMotion,
                        reduceMotion = reduceMotion,
                        nowPlayingLayoutStable = nowPlayingLayoutStable,
                        slotEnteringProvider = { slotEntering.value },
                        presenceProgressProvider = presenceProgressProvider,
                        slotGeometryPresenceProvider = slotGeometryPresenceProvider,
                        mergeProgressProvider = mergeProgressProvider,
                        mergeVerticalProgressProvider = { mergeVertical.value },
                        searchProgressProvider = searchProgressProvider,
                        onExpandPlaybackFromSearch = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            updatePhase(LinkedDockPhase.Playback)
                        },
                    )
                }
                LinkedDockSearchCapsuleSlot(
                    maximumWidth = maximumWidth,
                    navWidth = navWidth,
                    button = button,
                    barHeight = barHeight,
                    gap = gap,
                    verticalGap = verticalGap,
                    controlRowY = controlRowY,
                    controlHeight = controlHeight,
                    hasAudio = hasAudio,
                    searchEnabled = searchEnabled,
                    effectiveSearchInsideDock = effectiveSearchInsideDock,
                    phase = phase,
                    glassEnabled = glassEnabled,
                    blurEnabled = blurEnabled,
                    backdrop = backdrop,
                    hazeState = hazeState,
                    liquidGlassTuning = liquidGlassTuning,
                    containerColor = containerColor,
                    contentColor = contentColor,
                    accentColor = accentColor,
                    shape = shape,
                    uiSkinDecoration = uiSkinDecoration,
                    iconStyle = iconStyle,
                    searchElasticState = searchElasticState,
                    compactControlSize = ::compactControlSize,
                    searchVisualHeight = ::searchVisualHeight,
                    mergeProgressProvider = mergeProgressProvider,
                    searchProgressProvider = searchProgressProvider,
                    identityIconScaleProvider = identityIconScaleProvider,
                    query = query,
                    pendingUserImeRequest = pendingUserImeRequest,
                    onCapsuleBoundsChanged = { capsuleBounds = it },
                    onCollapsedClick = {
                        if (effectiveSearchInsideDock) {
                            searchHaptic(com.android.purebilibili.core.util.HapticType.LIGHT)
                            onSearchClick()
                        } else {
                            openSearch()
                        }
                    },
                    onQueryChange = { next ->
                        query = next
                        suggestionDismissed = false
                        if (bottomBarSearchSuggestionEnabled) {
                            suggestionViewModel.updateQuery(next)
                        } else {
                            suggestionViewModel.clear()
                        }
                        Logger.w(BOTTOM_SUGGEST_DIAG_TAG) {
                            "stage=input, linked=true, enabled=$bottomBarSearchSuggestionEnabled, " +
                                "qLen=${next.length}, qBlank=${next.isBlank()}, " +
                                "phase=$phase, surface=$suggestionSurfaceMode"
                        }
                    },
                    onSubmit = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        suggestionViewModel.clear()
                        suggestionDismissed = true
                        val keyword = query.trim()
                        query = ""
                        if (keyword.isBlank()) {
                            onSearchClick()
                        } else {
                            onSearchKeywordSubmit(keyword)
                            pendingUserImeRequest = false
                            updatePhase(
                                resolveLinkedDockPhaseOnSearchDismiss(
                                    hasAudio = hasAudio,
                                    previousPhase = phaseBeforeSearch,
                                    searchMergeEnabled = searchMergeEnabled,
                                )
                            )
                        }
                    },
                    onUserImeRequestConsumed = { pendingUserImeRequest = false },
                )
            }
        }
        // 胶囊上方联想浮层：与 Chrome 内嵌胶囊共用同一套玻璃/兜底弹层。
        // show 只在胶囊真实输入展开态（phase == Search）且词非空时通过。
        BottomBarSuggestionOverlay(
            suggestions = suggestions,
            capsuleBounds = capsuleBounds,
            show = shouldShowBottomBarSuggestions(
                suggestionEnabled = bottomBarSearchSuggestionEnabled,
                expanded = phase == LinkedDockPhase.Search,
                query = query,
                dismissed = suggestionDismissed,
            ) && suggestions.isNotEmpty(),
            containerColor = containerColor,
            liquidGlassTuning = liquidGlassTuning,
            surfaceMode = suggestionSurfaceMode,
            lowBlurBudgetForced = lowBlurBudgetForced,
            onDismiss = { suggestionDismissed = true },
            onSuggestionSubmit = { suggestion ->
                suggestionViewModel.clear()
                suggestionDismissed = true
                focusManager.clearFocus()
                keyboardController?.hide()
                query = ""
                suggestionConfig.onSuggestionClick(suggestion)
                pendingUserImeRequest = false
                updatePhase(
                    resolveLinkedDockPhaseOnSearchDismiss(
                        hasAudio = hasAudio,
                        previousPhase = phaseBeforeSearch,
                        searchMergeEnabled = searchMergeEnabled,
                    )
                )
            },
        )
    }
}

@Composable
private fun LinkedDockCompactHomeButtonSlot(
    density: androidx.compose.ui.unit.Density,
    controlHeight: Int,
    button: Int,
    barHeight: Int,
    navWidth: Int,
    navigationX: Int,
    navRowY: Int,
    controlRowY: Int,
    phase: LinkedDockPhase,
    glassEnabled: Boolean,
    glassMorphMotion: Boolean,
    blurEnabled: Boolean,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    liquidGlassTuning: LiquidGlassTuning,
    containerColor: Color,
    navigationColor: Color,
    shape: androidx.compose.ui.graphics.Shape,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    currentItem: BottomNavItem,
    visibleItems: List<BottomNavItem>,
    currentLabel: String,
    iconStyle: SharedFloatingBottomBarIconStyle,
    compactControlSize: () -> Int,
    mergeProgressProvider: () -> Float,
    onExpand: () -> Unit,
) {
    val homeElasticState = rememberAppElasticPressState(
        visualSize = with(density) { controlHeight.toDp() },
        feedbackStrength = com.android.purebilibili.core.ui.components.APP_SEARCH_ELASTIC_FEEDBACK_STRENGTH,
    )
    val homeGlassMotion = glassEnabled && backdrop != null
    val homeDragEnabled = phase != LinkedDockPhase.Expanded &&
        com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.globalDragFeedbackEnabled
    var homeDragActive by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .offset {
                val size = compactControlSize()
                if (glassMorphMotion) {
                    val progress = mergeProgressProvider().coerceIn(0f, 1f)
                    val compactX = (button - size) / 2
                    val x = (navigationX + (compactX - navigationX) * progress).roundToInt()
                    val h = resolveScrollCompactExtent(barHeight, size, progress)
                    IntOffset(x, navRowY + (barHeight - h) / 2)
                } else {
                    IntOffset((button - size) / 2, controlRowY + (controlHeight - size) / 2)
                }
            }
            .layout { measurable, _ ->
                val size = compactControlSize()
                val rawMerge = mergeProgressProvider()
                val progress = rawMerge.coerceIn(0f, 1f)
                val width = if (glassMorphMotion) {
                    resolveScrollCompactExtent(navWidth, size, progress)
                } else size
                val height = if (glassMorphMotion) {
                    resolveScrollCompactExtent(barHeight, size, progress)
                } else size
                val child = measurable.measure(Constraints.fixed(width, height))
                layout(width, height) {
                    if (rawMerge > 0f) child.placeRelative(0, 0)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Keep placement outside the elastic observer: its gesture geometry must
        // be the visible button, rather than the full dock before offset/size.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .appElasticPress(
                    enabled = phase != LinkedDockPhase.Expanded,
                    state = homeElasticState,
                    transformInBackdrop = homeGlassMotion,
                    allowConsumedDrag = { homeDragActive },
                )
                .then(
                    // A pointerInput node still participates in hit testing even
                    // when its coroutine returns immediately. The transparent home
                    // button overlaps the first navigation slot in expanded mode.
                    if (homeDragEnabled) Modifier.pointerInput(homeElasticState) {
                        // Own decorative drag after touch slop; cancel the click
                        // instead of expanding the dock on drag release.
                        try {
                            detectDragGestures(
                                onDragStart = { homeDragActive = true },
                                onDragEnd = { homeDragActive = false },
                                onDragCancel = { homeDragActive = false },
                            ) { change, _ -> change.consume() }
                        } finally {
                            homeDragActive = false
                        }
                    } else Modifier
                )
                .graphicsLayer {
                    val rawMerge = mergeProgressProvider()
                    if (glassMorphMotion) {
                        // 物理缩宽路径：与导航条玻璃壳互补淡切，不做二次缩放弹出。
                        alpha = resolveLinkedDockGlassHandoffProgress(rawMerge)
                    } else {
                        // 进入窗口（前 50%）ease-out 淡入并从 92% 缩放弹出，落定干净无过冲。
                        val enterProgress = (rawMerge / 0.5f).coerceIn(0f, 1f)
                        val eased = EaseOutCubic.transform(enterProgress)
                        // One complementary handoff prevents both glass shells from
                        // brightening the same region during merge and reversal.
                        alpha = if (glassEnabled) {
                            resolveLinkedDockGlassHandoffProgress(rawMerge)
                        } else eased
                        val scale = 0.92f + 0.08f * eased
                        scaleX = scale
                        scaleY = scale
                    }
                }
                .then(
                    if (phase != LinkedDockPhase.Expanded) {
                        Modifier.clickable(role = Role.Button) { onExpand() }
                    } else {
                        Modifier.clearAndSetSemantics {}
                    }
                ),
            contentAlignment = if (glassMorphMotion) Alignment.CenterStart else Alignment.Center,
        ) {
            val skinCollapsedContainerColor = if (uiSkinDecoration != null) {
                val skinTint = uiSkinDecoration.liquidGlassSurfaceTint ?: uiSkinDecoration.bottomTrimTint
                androidx.compose.ui.graphics.lerp(
                    containerColor,
                    skinTint.copy(alpha = containerColor.alpha.coerceAtLeast(if (glassEnabled) 0.56f else 0.90f)),
                    if (glassEnabled) 0.34f else 0.65f,
                )
            } else {
                containerColor
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .biliPaiFloatingDockShell(
                        backdrop = backdrop,
                        interactionLayerBlock = homeElasticState.layerBlock.takeIf { homeGlassMotion },
                        interactionState = homeElasticState.takeIf { homeGlassMotion },
                        containerColor = skinCollapsedContainerColor,
                        pressProgress = 0f,
                        shape = shape,
                        enabled = glassEnabled,
                        blurEnabled = blurEnabled,
                        hazeState = hazeState,
                        liquidGlassTuning = liquidGlassTuning,
                    )
            )
            val collapsedSkinIconPath = uiSkinDecoration?.iconPathFor(
                item = currentItem,
                selected = true,
                visibleItems = visibleItems,
            )
            Box(
                modifier = if (glassMorphMotion) {
                    Modifier.layout { measurable, _ ->
                        val s = compactControlSize()
                        val p = measurable.measure(Constraints.fixed(s, s))
                        layout(s, s) { p.placeRelative(0, 0) }
                    }
                } else {
                    Modifier
                },
                contentAlignment = Alignment.Center,
            ) {
                val expandBarDesc = stringResource(R.string.home_expand_bottom_bar_desc, currentLabel)
                if (collapsedSkinIconPath != null) {
                    BottomBarSkinIcon(
                        iconPath = collapsedSkinIconPath,
                        contentDescription = expandBarDesc,
                        selected = true,
                        size = resolveBottomBarCompactSkinHomeIconSize(),
                        modifier = if (homeGlassMotion) {
                            Modifier.graphicsLayer(homeElasticState.layerBlock)
                        } else {
                            Modifier
                        },
                    )
                } else {
                    AppIcon(
                        imageVector = if (iconStyle == SharedFloatingBottomBarIconStyle.MIUIX) {
                            resolveHomeNavigationBarIcon(currentItem, selected = true)
                        } else resolveMaterialBottomBarIcon(currentItem, selected = true),
                        contentDescription = expandBarDesc,
                        tint = navigationColor,
                        modifier = if (homeGlassMotion) Modifier.graphicsLayer(homeElasticState.layerBlock) else Modifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkedDockNowPlayingSlotHost(
    nowPlayingSlot: LinkedDockNowPlayingSlot,
    density: androidx.compose.ui.unit.Density,
    maximumWidth: Int,
    button: Int,
    barHeight: Int,
    gap: Int,
    verticalGap: Int,
    navRowY: Int,
    searchEnabled: Boolean,
    hasAudio: Boolean,
    phase: LinkedDockPhase,
    glassMorphMotion: Boolean,
    reduceMotion: Boolean,
    nowPlayingLayoutStable: Boolean,
    slotEnteringProvider: () -> Boolean,
    presenceProgressProvider: () -> Float,
    slotGeometryPresenceProvider: () -> Float,
    mergeProgressProvider: () -> Float,
    mergeVerticalProgressProvider: () -> Float,
    searchProgressProvider: () -> Float,
    onExpandPlaybackFromSearch: () -> Unit,
) {
    Box(
        modifier = Modifier
            .graphicsLayer {
                val presenceProgress = presenceProgressProvider()
                alpha = resolveAudioNowPlayingPresenceAlpha(presenceProgress)
                // 首次出现：从下方上滑落位，弹簧 overshoot 时越过终点
                // 再回落即为轻微回弹；非入场（退出/静止）不附加位移。
                translationY = if (!slotEnteringProvider() || reduceMotion) {
                    0f
                } else {
                    (1f - presenceProgress) *
                        AUDIO_NOW_PLAYING_PRESENCE_ENTER_SLIDE_DP.dp.toPx()
                }
            }
            .layout { measurable, _ ->
                // 小横条槽宽度真实随 morph/presence 变化，是唯一保留
                // 每帧测量的子树；读进度只触发本槽自身的重新测量。
                val mergeProgress = mergeProgressProvider()
                val searchProgress = searchProgressProvider()
                val geometry = resolveLinkedDockGeometry(
                    width = maximumWidth,
                    button = button,
                    barHeight = barHeight,
                    gap = gap,
                    hasAudio = true,
                    searchEnabled = searchEnabled,
                    mergeProgress = mergeProgress,
                    searchProgress = searchProgress,
                    verticalGap = verticalGap,
                    presenceProgress = slotGeometryPresenceProvider(),
                )
                // 高度跟随封面与内容留白，合体时继续收紧，不拉伸到导航行高。
                val audioHeight = with(density) {
                    com.android.purebilibili.feature.audio.screen.resolveAudioNowPlayingBarHeightDp(
                        mergeProgress, searchProgress,
                    ).dp.roundToPx()
                }
                val placeable = measurable.measure(
                    Constraints.fixed(geometry.audioWidth, audioHeight)
                )
                layout(geometry.audioWidth, barHeight) {
                    val top = ((barHeight - audioHeight) *
                        (1f - 0.5f * mergeProgress.coerceIn(0f, 1f))).roundToInt()
                    placeable.placeRelative(0, top)
                }
            }
            .offset {
                val geometry = resolveLinkedDockGeometry(
                    width = maximumWidth,
                    button = button,
                    barHeight = barHeight,
                    gap = gap,
                    hasAudio = true,
                    searchEnabled = searchEnabled,
                    mergeProgress = mergeProgressProvider(),
                    searchProgress = searchProgressProvider(),
                    verticalGap = verticalGap,
                    presenceProgress = slotGeometryPresenceProvider(),
                )
                // 外层槽位保留导航行高，紧凑横条在槽内贴底，展开时底边贴导航行上方。
                // verticalGap 处；收合时槽与导航行完全重合（圆心同中心）。
                // 液态玻璃路径允许垂直轴保留轻微自然过冲（~2.5%），还原录屏落槽回弹。
                val verticalMerge = if (glassMorphMotion) {
                    mergeVerticalProgressProvider().coerceIn(-0.04f, 1.04f)
                } else {
                    mergeVerticalProgressProvider().coerceIn(0f, 1f)
                }
                IntOffset(
                    geometry.audioX,
                    navRowY - verticalGap - barHeight +
                        ((barHeight + verticalGap) * verticalMerge).roundToInt(),
                )
            },
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides
                (com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current && hasAudio),
        ) {
            nowPlayingSlot.invoke(
                Modifier.fillMaxSize(),
                mergeProgressProvider,
                searchProgressProvider,
                if (shouldExpandPlaybackFromSearch(phase, hasAudio)) {
                    onExpandPlaybackFromSearch
                } else {
                    null
                },
                nowPlayingLayoutStable,
                true,
            )
        }
    }
}

@Composable
private fun LinkedDockSearchCapsuleSlot(
    maximumWidth: Int,
    navWidth: Int,
    button: Int,
    barHeight: Int,
    gap: Int,
    verticalGap: Int,
    controlRowY: Int,
    controlHeight: Int,
    hasAudio: Boolean,
    searchEnabled: Boolean,
    effectiveSearchInsideDock: Boolean,
    phase: LinkedDockPhase,
    glassEnabled: Boolean,
    blurEnabled: Boolean,
    backdrop: Backdrop?,
    hazeState: HazeState?,
    liquidGlassTuning: LiquidGlassTuning,
    containerColor: Color,
    contentColor: Color,
    accentColor: Color,
    shape: androidx.compose.ui.graphics.Shape,
    uiSkinDecoration: BottomBarUiSkinDecoration?,
    iconStyle: SharedFloatingBottomBarIconStyle,
    searchElasticState: com.android.purebilibili.core.ui.components.AppElasticPressState,
    compactControlSize: () -> Int,
    searchVisualHeight: () -> Int,
    mergeProgressProvider: () -> Float,
    searchProgressProvider: () -> Float,
    identityIconScaleProvider: () -> Float,
    query: String,
    pendingUserImeRequest: Boolean,
    onCapsuleBoundsChanged: (androidx.compose.ui.geometry.Rect) -> Unit,
    onCollapsedClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onUserImeRequestConsumed: () -> Unit,
) {
    Box(
        modifier = Modifier
            .offset {
                val mergeProgress = mergeProgressProvider()
                val searchProgress = searchProgressProvider()
                val geometry = resolveLinkedDockGeometry(
                    width = maximumWidth,
                    button = button,
                    barHeight = barHeight,
                    gap = gap,
                    hasAudio = hasAudio,
                    searchEnabled = searchEnabled,
                    mergeProgress = mergeProgress,
                    searchProgress = searchProgress,
                    verticalGap = verticalGap,
                )
                IntOffset(
                    resolveLinkedDockSearchX(
                        maximumWidth = maximumWidth,
                        navigationWidth = navWidth,
                        searchWidth = geometry.searchWidth,
                        button = button,
                        gap = gap,
                        mergeProgress = mergeProgress,
                        searchProgress = searchProgress,
                        searchInsideDock = effectiveSearchInsideDock,
                    ),
                    controlRowY + (controlHeight - searchVisualHeight()) / 2,
                )
            }
            .layout { measurable, _ ->
                val mergeProgress = mergeProgressProvider()
                val searchProgress = searchProgressProvider()
                val geometry = resolveLinkedDockGeometry(
                    width = maximumWidth,
                    button = button,
                    barHeight = barHeight,
                    gap = gap,
                    hasAudio = hasAudio,
                    searchEnabled = searchEnabled,
                    mergeProgress = mergeProgress,
                    searchProgress = searchProgress,
                    verticalGap = verticalGap,
                )
                val width = (compactControlSize() +
                    (geometry.searchWidth - compactControlSize()) *
                    searchProgress.coerceIn(0f, 1f)).roundToInt().coerceAtMost(geometry.searchWidth)
                val placeable = measurable.measure(
                    Constraints.fixed(width, searchVisualHeight())
                )
                layout(geometry.searchWidth, searchVisualHeight()) {
                    if (!effectiveSearchInsideDock || maxOf(mergeProgress, searchProgress) > 0.005f) {
                        placeable.placeRelative((geometry.searchWidth - width) / 2, 0)
                    }
                }
            }
            .graphicsLayer {
                if (effectiveSearchInsideDock) {
                    val detachedAlpha = resolveLinkedDockDetachedSearchAlpha(
                        mergeProgress = mergeProgressProvider(),
                        searchProgress = searchProgressProvider(),
                        searchInsideDock = true,
                    )
                    alpha = detachedAlpha
                    val detachedScale = 0.86f + 0.14f * detachedAlpha
                    scaleX = detachedScale
                    scaleY = detachedScale
                }
            },
    ) {
        if (searchEnabled) {
            val searchGlassMotion = glassEnabled && backdrop != null
            // The shell and hit target are siblings. Deform their common
            // parent so glass, icon and pointer feedback stay together.
            Box(
                Modifier
                    .fillMaxSize()
                    .appElasticPress(
                        enabled = phase != LinkedDockPhase.Search,
                        state = searchElasticState,
                        transformInBackdrop = searchGlassMotion,
                    )
            ) {
                val skinSearchContainerColor = if (uiSkinDecoration != null) {
                    val skinTint = uiSkinDecoration.liquidGlassSurfaceTint ?: uiSkinDecoration.bottomTrimTint
                    androidx.compose.ui.graphics.lerp(
                        containerColor,
                        skinTint.copy(alpha = containerColor.alpha.coerceAtLeast(if (glassEnabled) 0.62f else 0.90f)),
                        if (glassEnabled) 0.28f else 0.45f,
                    )
                } else {
                    containerColor
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .biliPaiFloatingDockShell(
                            backdrop = backdrop,
                            interactionLayerBlock = searchElasticState.layerBlock.takeIf { searchGlassMotion },
                            interactionState = searchElasticState.takeIf { searchGlassMotion },
                            containerColor = skinSearchContainerColor,
                            pressProgress = 0f,
                            shape = shape,
                            enabled = glassEnabled,
                            blurEnabled = blurEnabled,
                            hazeState = hazeState,
                            liquidGlassTuning = liquidGlassTuning,
                        )
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { onCapsuleBoundsChanged(it.boundsInWindow()) }
                        .then(if (searchGlassMotion) Modifier.graphicsLayer(searchElasticState.layerBlock) else Modifier)
                        .clip(shape)
                        .then(
                            if (phase != LinkedDockPhase.Search) {
                                Modifier.clickable(role = Role.Button) { onCollapsedClick() }
                            } else Modifier
                        )
                ) {
                    BiliPaiBottomBarSearchVisualContent(
                        expanded = phase == LinkedDockPhase.Search ||
                            phase == LinkedDockPhase.Compact,
                        query = query,
                        onQueryChange = onQueryChange,
                        onSubmit = onSubmit,
                        contentColor = contentColor,
                        accentColor = accentColor,
                        iconScale = identityIconScaleProvider,
                        fieldAlpha = searchProgressProvider,
                        interactive = phase == LinkedDockPhase.Search,
                        iconStyle = iconStyle,
                        glassSearchVisuals = glassEnabled,
                        pendingUserImeRequest = pendingUserImeRequest,
                        onUserImeRequestConsumed = onUserImeRequestConsumed,
                    )
                }
            }
        }
    }
}
