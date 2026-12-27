package com.android.purebilibili.feature.settings.ui

import com.android.purebilibili.app.StatusBarScrollableContent
import com.android.purebilibili.core.ui.AppContentColors

import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.components.LocalMiuixPreferenceWallpaperGroups
import com.android.purebilibili.feature.home.LocalRootOwnsMovingWallpaper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.android.purebilibili.feature.home.components.BiliPaiImmersiveTopBar
import com.android.purebilibili.feature.home.components.shouldUseBiliPaiProgressiveTopBlur
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.blur.recoverableBlurEnabled
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.AppTopBarStyle
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AdaptivePlainTooltipBox
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.LocalBottomBarVisible
import com.android.purebilibili.core.ui.LocalSetBottomBarVisible
import com.android.purebilibili.core.ui.rememberStickyBottomBarContentPadding
import com.android.purebilibili.core.ui.appTopBarNestedScroll
import com.android.purebilibili.core.ui.isMiuixNonGlassEnabled
import com.android.purebilibili.core.ui.rememberAppTopBarCollapseBehavior
import com.android.purebilibili.R
import com.android.purebilibili.feature.settings.rememberSettingsVector
import com.android.purebilibili.core.ui.transition.AppTopBarBackCapsule
import com.android.purebilibili.core.ui.transition.LocalNavBackButtonAutoLabel
import com.android.purebilibili.core.ui.transition.NavBackButtonLabelSpec
import com.android.purebilibili.feature.settings.LocalSettingsContainerOwner
import com.android.purebilibili.feature.settings.screen.settingsHasPersistentPanes
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.core.ui.components.AppPreferenceIconTreatment
import com.android.purebilibili.core.ui.components.AppPreferenceGroupPresentation
import com.android.purebilibili.core.ui.components.LocalAppPreferenceIconTreatment
import com.android.purebilibili.core.ui.components.LocalAppPreferenceGroupPresentation
import com.android.purebilibili.feature.settings.SettingsBottomBarScrollState
import com.android.purebilibili.feature.settings.SettingsBottomBarScrollTracker
import com.android.purebilibili.feature.settings.SettingsPageScrollHost
import com.android.purebilibili.feature.settings.reduceSettingsBottomBarScroll
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.blur.Backdrop

internal val LocalSettingsTopContentPadding = staticCompositionLocalOf { 0.dp }
internal val LocalSettingsBottomContentPadding = staticCompositionLocalOf { 0.dp }

@Composable
internal fun settingsScrollContentPadding(
    extraTop: androidx.compose.ui.unit.Dp = 0.dp,
    extraBottom: androidx.compose.ui.unit.Dp = 0.dp,
    extraHorizontal: androidx.compose.ui.unit.Dp = 0.dp,
    extraVertical: androidx.compose.ui.unit.Dp = 0.dp,
): PaddingValues = PaddingValues(
    start = extraHorizontal,
    end = extraHorizontal,
    top = LocalSettingsTopContentPadding.current + extraTop + extraVertical,
    bottom = extraBottom + extraVertical,
)

@Composable
internal fun SettingsBottomBarScrollEffect(listState: LazyListState) {
    val setBottomBarVisible = LocalSetBottomBarVisible.current
    val density = LocalDensity.current
    val topRevealThresholdPx = with(density) { 24.dp.roundToPx() }
    val directionThresholdPx = with(density) { 32.dp.roundToPx() }

    LaunchedEffect(
        listState,
        setBottomBarVisible,
        topRevealThresholdPx,
        directionThresholdPx,
    ) {
        var tracker = SettingsBottomBarScrollTracker(
            previousState = SettingsBottomBarScrollState(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
            ),
        )
        snapshotFlow {
            SettingsBottomBarScrollState(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
            )
        }
            .distinctUntilChanged()
            .collect { currentState ->
                val update = reduceSettingsBottomBarScroll(
                    tracker = tracker,
                    currentState = currentState,
                    topRevealThresholdPx = topRevealThresholdPx,
                    directionThresholdPx = directionThresholdPx,
                )
                update.bottomBarVisible?.let(setBottomBarVisible)
                tracker = update.tracker
            }
    }

    val feedScrollInProgress = com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress.current
    LaunchedEffect(listState, feedScrollInProgress) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling -> feedScrollInProgress.value = scrolling }
    }

    DisposableEffect(setBottomBarVisible, feedScrollInProgress) {
        onDispose {
            setBottomBarVisible(true)
            feedScrollInProgress.value = false
        }
    }
}

/**
 * 设置页返回按钮统一保持精简圆形图标，不再在二级设置页追加父级文字胶囊。
 */
internal fun resolveSettingsSubpageBackLabel(
    @Suppress("UNUSED_PARAMETER") owner: BiliPaiNavKey?,
    @Suppress("UNUSED_PARAMETER") hasPersistentPanes: Boolean,
    @Suppress("UNUSED_PARAMETER") screenWidthDp: Int,
    @Suppress("UNUSED_PARAMETER") settingsLabelText: String,
    @Suppress("UNUSED_PARAMETER") currentPageTitle: String = "",
): NavBackButtonLabelSpec? = null

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsPageScaffold(
    title: String,
    onBack: () -> Unit,
    backContentDescription: String,
    bottomContentPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    scrollHost: SettingsPageScrollHost = SettingsPageScrollHost.LazyColumn,
    topBarBlurEnabled: Boolean? = null,
    externalContentHandlesTopPadding: Boolean = false,
    topBarStyle: AppTopBarStyle = AppTopBarStyle.CENTERED,
    // 显式整页背景可延伸到系统栏；未提供时保留 MD3 / Miuix 原生及玻璃默认底色。
    pageBackgroundModifier: Modifier? = null,
    backLabel: NavBackButtonLabelSpec? = null,
    actions: @Composable RowScope.() -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    glassSearchHeader: (@Composable (Backdrop?) -> Unit)? = null,
    lazyListContent: (LazyListScope.() -> Unit)? = null,
    content: @Composable () -> Unit = {},
) {
    if (scrollHost == SettingsPageScrollHost.LazyColumn) {
        SettingsBottomBarScrollEffect(listState)
    }
    // 底栏滚动隐藏期间钉住已预留的底部空间，避免 contentPadding 骤降把滚动偏移 clamp 回顶部引发抽动震荡。
    val liveBottomContentPadding = maxOf(
        bottomContentPadding,
        LocalBottomBarContentPadding.current,
    )
    val resolvedBottomContentPadding = rememberStickyBottomBarContentPadding(
        autoHideEnabled = true,
        liveBottomPadding = liveBottomContentPadding,
        isBottomBarVisible = LocalBottomBarVisible.current,
    )
    val appThemeConfig = LocalAppThemeConfig.current
    // 设置页导航槽补足窗口边距；大标题沿用顶栏自身的原生边距。
    val navigationStartInset = when {
        topBarStyle == AppTopBarStyle.LARGE -> 0.dp
        LocalAppUiStyle.current == AppUiStyle.MIUIX -> 12.dp
        else -> 8.dp
    }
    val headerBlurEnabled = topBarBlurEnabled ?: appThemeConfig.headerBlurEnabled
    val lowBlurBudget = isLowBlurBudgetForced()
    val nativeLargeTitle = isMiuixNonGlassEnabled() && topBarStyle == AppTopBarStyle.LARGE
    val collapseBehavior = if (nativeLargeTitle && scrollHost == SettingsPageScrollHost.LazyColumn) {
        rememberAppTopBarCollapseBehavior()
    } else {
        null
    }
    val isExpandedScreen = LocalWindowSizeClass.current.isExpandedScreen
    val contentMaxWidth = 760.dp
    val horizontalSafeArea = if (nativeLargeTitle) {
        Modifier.windowInsetsPadding(
            WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal)
        )
    } else Modifier
    val nativeTitleWidth = if (isExpandedScreen) {
        Modifier.responsiveContentWidth(maxWidth = contentMaxWidth)
    } else Modifier.fillMaxWidth()
    val settingsContentWidth = when {
        nativeLargeTitle -> horizontalSafeArea.then(nativeTitleWidth)
        isExpandedScreen -> Modifier.widthIn(max = contentMaxWidth).fillMaxWidth()
        else -> Modifier.fillMaxWidth()
    }
    val progressiveBlurEnabled = shouldUseBiliPaiProgressiveTopBlur(
        enabled = appThemeConfig.progressiveTopBlurEnabled && !headerBlurEnabled,
        hasBackdrop = true,
    ) && !lowBlurBudget
    val fadeActive = appThemeConfig.progressiveTopFadeEnabled && !headerBlurEnabled
    // 顶栏与固定搜索框只采样下方列表，二者都留在录制节点之外。
    val chromeSource = if (progressiveBlurEnabled || glassSearchHeader != null) {
        rememberChromeBackdropSource(
            progressiveTopBlur = progressiveBlurEnabled,
            recordingEnabled = com.android.purebilibili.core.ui.blur.chromeBackdropAllowed(progressiveBlurEnabled) && !lowBlurBudget,
        )
    } else null
    val backdrop = chromeSource?.takeIf { it.canDrawTopChrome }?.backdrop
    val hazeState = if (
        headerBlurEnabled && !lowBlurBudget &&
        shouldAllowRenderEffectBackedHazeEffect(android.os.Build.VERSION.SDK_INT)
    ) rememberRecoverableHazeState().takeIf { recoverableBlurEnabled(it) } else null
    val hazeReady = hazeState != null
    val topBarBlurActive = progressiveBlurEnabled || hazeReady || fadeActive
    val pageContainerColor = when (LocalAppUiStyle.current) {
        // Miuix page canvas is `background` / chromeBackground so the top bar, split
        // pane, and list share one tone. Cards stay on surfaceContainer.
        AppUiStyle.MIUIX -> AppSurfaceTokens.chromeBackground()
        AppUiStyle.MATERIAL3 -> AppSurfaceTokens.groupedListContainer()
    }
    val wallpaperPage = LocalGlobalWallpaperBackdropVisible.current && pageBackgroundModifier == null
    val miuixWallpaperPage = LocalAppUiStyle.current == AppUiStyle.MIUIX && wallpaperPage
    val showsRootMovingWallpaper = LocalGlobalWallpaperBackdropVisible.current && LocalRootOwnsMovingWallpaper.current
    val usesTransparentChrome = pageBackgroundModifier != null || wallpaperPage
    val headerMaterial = if (hazeState != null) {
        Modifier
            .unifiedBlur(hazeState = hazeState, surfaceType = BlurSurfaceType.HEADER)
            .background(if (pageBackgroundModifier == null) {
                pageContainerColor.copy(alpha = AppSurfaceTokens.FrostedScrimAlpha)
            } else Color.Transparent)
    } else Modifier

    CompositionLocalProvider(
        LocalAppPreferenceIconTreatment provides AppPreferenceIconTreatment.FILLED,
        LocalMiuixPreferenceWallpaperGroups provides miuixWallpaperPage,
        // Settings-only Miuix icons; shared defaults and MD3 remain unchanged in both glass states.
        com.android.purebilibili.core.ui.components.LocalAppPreferenceIconColors provides
            com.android.purebilibili.feature.settings.settingsIconColors(),
        LocalAppPreferenceGroupPresentation provides if (LocalAppUiStyle.current == AppUiStyle.MIUIX || wallpaperPage) {
            AppPreferenceGroupPresentation.CARD
        } else {
            AppPreferenceGroupPresentation.FLAT
        },
    ) {
        AppScaffold(
            modifier = modifier.appTopBarNestedScroll(collapseBehavior),
            topBarBlurHandledExternally = true,
            topBarIconBackdropSource = chromeSource,
            topBar = {
                BiliPaiImmersiveTopBar(
                    backdrop = backdrop,
                    modifier = if (nativeLargeTitle) headerMaterial else Modifier,
                    enabled = progressiveBlurEnabled,
                    headerBlurActive = hazeReady,
                    surfaceColor = if (pageBackgroundModifier == null) pageContainerColor else Color.Transparent,
                    fadeEnabled = (fadeActive && pageBackgroundModifier == null) || wallpaperPage,
                    opaqueBackgroundFallback = !usesTransparentChrome,
                ) {
                    AppTopBar(
                        title = title,
                        // 大屏标题和列表共用宽度，模糊与渐隐仍覆盖整个顶栏。
                        modifier = if (nativeLargeTitle) {
                            settingsContentWidth
                        } else headerMaterial,
                        navigationIcon = {
                            val currentOwner = LocalSettingsContainerOwner.current
                            val hasPersistentPanes = settingsHasPersistentPanes()
                            val screenWidthDp = LocalConfiguration.current.screenWidthDp
                            val settingsLabelText = stringResource(R.string.settings_title)
                            val autoParentBackLabel = LocalNavBackButtonAutoLabel.current
                                ?.takeIf { it.text.trim() != title.trim() }
                            val resolvedBackLabel = backLabel
                                ?: autoParentBackLabel
                                ?: resolveSettingsSubpageBackLabel(
                                    owner = currentOwner,
                                    hasPersistentPanes = hasPersistentPanes,
                                    screenWidthDp = screenWidthDp,
                                    settingsLabelText = settingsLabelText,
                                    currentPageTitle = title,
                                )
                            val backIcon = rememberSettingsVector(R.drawable.ph_arrow_left_24) { rememberAppBackIcon() }
                            // 设置页自行提供导航边距；显式胶囊锚点直接落在按钮本体，避免将 start padding 误算进胶囊宽度。
                            Box(modifier = Modifier.padding(start = navigationStartInset)) {
                                AdaptivePlainTooltipBox(
                                    text = backContentDescription,
                                    enabled = true,
                                ) {
                                    AppTopBarBackCapsule(
                                        onClick = onBack,
                                        contentDescription = backContentDescription,
                                        label = resolvedBackLabel,
                                        icon = backIcon,
                                    )
                                }
                            }
                        },
                        actions = actions,
                        colors = TopAppBarDefaults.topAppBarColors(
                            // 原生 Miuix 同样遵循顶部特效开关；不透明底色会遮住已绘制的渐进模糊。
                            containerColor = if (!topBarBlurActive && !usesTransparentChrome) {
                                pageContainerColor
                            } else {
                                Color.Transparent
                            },
                            scrolledContainerColor = if (!usesTransparentChrome) {
                                TopAppBarDefaults.topAppBarColors().scrolledContainerColor
                            } else Color.Transparent,
                            titleContentColor = AppContentColors.primaryText(),
                            navigationIconContentColor = AppContentColors.primaryText(),
                            actionIconContentColor = AppContentColors.primaryText(),
                        ),
                        style = topBarStyle,
                        collapseBehavior = collapseBehavior,
                    )
                }
            },
            containerColor = if (usesTransparentChrome || showsRootMovingWallpaper) Color.Transparent else pageContainerColor,
            contentWindowInsets = WindowInsets(0.dp),
        ) { padding ->
            val scrollModifier = Modifier
                .fillMaxSize()
                .then(chromeSource?.modifier ?: Modifier)
                .then(
                    if (hazeState != null &&
                        LocalChromeBackdropRecordingAllowed.current
                    ) Modifier.hazeSourceCompat(hazeState) else Modifier
                )
                .then(
                    pageBackgroundModifier ?: if (showsRootMovingWallpaper) {
                        Modifier
                    } else {
                        Modifier.globalWallpaperAwareBackground(pageContainerColor)
                    }
                )

            // 液态玻璃开启后的单选弹窗宿主：玻璃卡片与页面内容同窗渲染（Backdrop
            // 采样不跨平台窗口），关闭玻璃或设备不支持时不装配，条目回落原生弹窗。
            val glassPopupAvailable = appThemeConfig.popupGlassEnabled &&
                com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass(
                    android.os.Build.VERSION.SDK_INT,
                )

            SettingsGlassChoicePopupHost(
                glassAvailable = glassPopupAvailable,
                bottomInset = resolvedBottomContentPadding,
            ) {
                val scrollContent: @Composable (Dp?) -> Unit = { pinnedTop ->
                    when (scrollHost) {
                        SettingsPageScrollHost.LazyColumn -> {
                            StatusBarScrollableContent(listState)
                            val nowPlayingOverlayActive = com.android.purebilibili.core.ui.rememberNowPlayingBarOverlayVisible()
                            val bottomBarVisibleNow = LocalBottomBarVisible.current
                            val listPadding = remember(
                                padding,
                                resolvedBottomContentPadding,
                                pinnedTop,
                                nowPlayingOverlayActive,
                                bottomBarVisibleNow,
                            ) {
                                object : PaddingValues {
                                    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = 0.dp
                                    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = 0.dp
                                    override fun calculateTopPadding(): Dp = pinnedTop ?: padding.calculateTopPadding()
                                    override fun calculateBottomPadding(): Dp {
                                        val baseBottom = padding.calculateBottomPadding()
                                        val independentNowPlayingBottom = if (nowPlayingOverlayActive && !bottomBarVisibleNow) {
                                            baseBottom + com.android.purebilibili.core.ui.NowPlayingBarOverlayAvoidancePadding + 16.dp
                                        } else {
                                            baseBottom
                                        }
                                        return maxOf(resolvedBottomContentPadding, independentNowPlayingBottom)
                                    }
                                }
                            }
                            Box(
                                modifier = scrollModifier,
                                contentAlignment = Alignment.TopCenter
                            ) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .then(settingsContentWidth),
                                    contentPadding = listPadding,
                                ) {
                                    if (header != null) {
                                        item {
                                            header()
                                        }
                                    }
                                    if (lazyListContent != null) {
                                        lazyListContent()
                                    } else {
                                        item {
                                            content()
                                        }
                                    }
                                }
                            }
                        }

                        SettingsPageScrollHost.External -> {
                            val chromeTop = padding.calculateTopPadding()
                            val contentTop = pinnedTop ?: if (header != null) 0.dp else chromeTop
                            val externalNowPlayingAvoidance = if (
                                com.android.purebilibili.core.ui.rememberNowPlayingBarOverlayVisible()
                            ) {
                                com.android.purebilibili.core.ui.NowPlayingBarOverlayAvoidancePadding
                            } else {
                                0.dp
                            }
                            CompositionLocalProvider(
                                LocalSettingsTopContentPadding provides contentTop,
                                LocalSettingsBottomContentPadding provides resolvedBottomContentPadding,
                            ) {
                                Box(
                                    modifier = scrollModifier,
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .then(settingsContentWidth)
                                    ) {
                                        if (header != null) {
                                            Box(modifier = Modifier.padding(top = chromeTop)) {
                                                header()
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f, fill = true)
                                                .fillMaxSize()
                                                .padding(bottom = externalNowPlayingAvoidance),
                                        ) {
                                            content()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (glassSearchHeader != null) {
                    SettingsPinnedChromeLayout(
                        modifier = Modifier.fillMaxSize(),
                        chrome = {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = padding.calculateTopPadding()),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                Box(settingsContentWidth) { glassSearchHeader(backdrop) }
                            }
                        },
                    ) { pinnedPadding ->
                        scrollContent(pinnedPadding.calculateTopPadding())
                    }
                } else {
                    scrollContent(null)
                }
            }
        }
    }
}
