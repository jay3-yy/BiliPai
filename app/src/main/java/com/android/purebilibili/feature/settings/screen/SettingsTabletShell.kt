package com.android.purebilibili.feature.settings.screen

import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.feature.settings.SettingsFunctionIcon
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.theme.AppUiStyle
import androidx.compose.foundation.focusGroup
import com.android.purebilibili.core.ui.AppContentColors

import android.os.Build
import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.feature.home.LocalRootOwnsMovingWallpaper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import com.android.purebilibili.core.ui.components.AppNavigationDrawerItem
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.rememberAdaptivePreferenceIconContentColor
import com.android.purebilibili.core.ui.components.rememberAdaptivePreferenceIconContainerColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.foldable.FoldableHingePaneSide
import com.android.purebilibili.core.ui.foldable.foldableHingePaneParallax
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.recoverableBlurEnabled
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.feature.settings.rememberSettingsVector
import com.android.purebilibili.feature.home.components.BiliPaiImmersiveTopBar
import com.android.purebilibili.feature.home.components.shouldUseBiliPaiProgressiveTopBlur
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.util.AppFoldPosture
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.feature.settings.ui.SettingsPinnedChromeLayout
import com.android.purebilibili.feature.settings.SettingsHomeSearchEntry
import com.android.purebilibili.feature.settings.useSettingsSearchContentBackdrop
import com.android.purebilibili.feature.settings.SettingsRootCategory
import com.android.purebilibili.feature.settings.canonicalSettingsRootCategory
import com.android.purebilibili.feature.settings.rememberSettingsEntryVisual
import com.android.purebilibili.feature.settings.rememberSettingsSiblingIconTints
import com.android.purebilibili.feature.settings.resolveSettingsRootCategoryOrder
import com.android.purebilibili.feature.settings.resolveSettingsTabletLayoutPolicy
import com.android.purebilibili.feature.settings.resolveSettingsVisualSpec
import com.android.purebilibili.feature.settings.subtitleResource
import com.android.purebilibili.feature.settings.titleResource
import com.android.purebilibili.feature.settings.shouldRenderSettingsTabletDetailPane
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldPaneScope
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldValue
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun SettingsTabletShell(
    selectedCategory: SettingsRootCategory?,
    onCategoryClick: (SettingsRootCategory) -> Unit,
    onBack: () -> Unit,
    onSearchOpen: () -> Unit,
    modifier: Modifier = Modifier,
    isSearchActive: Boolean = false,
    isNestedInCategory: Boolean = false,
    rightPane: @Composable () -> Unit,
) {
    val windowWidthDp = LocalWindowSizeClass.current.widthDp.value.toInt()
    val layoutPolicy = remember(windowWidthDp) {
        resolveSettingsTabletLayoutPolicy(widthDp = windowWidthDp)
    }
    val categories = remember { resolveSettingsRootCategoryOrder() }
    val isDetailActive = shouldRenderSettingsTabletDetailPane(
        selectedCategory = selectedCategory,
        isSearchActive = isSearchActive,
    )
    val categoryIconTints = rememberSettingsSiblingIconTints(categories.size)
    val wallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val movingWallpaper = wallpaperVisible && LocalRootOwnsMovingWallpaper.current
    val paneBackground = if (movingWallpaper) Modifier
        else Modifier.globalWallpaperAwareBackground(AppSurfaceTokens.groupedListContainer())
    val emptyDetailPane: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(paneBackground)
                .padding(layoutPolicy.detailPanePaddingDp.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = stringResource(R.string.settings_tablet_select_category_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                AppText(
                    text = stringResource(R.string.settings_tablet_select_category_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppContentColors.secondaryText(),
                )
            }
        }
    }
    val detailPane: @Composable ThreePaneScaffoldPaneScope.() -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusGroup()
                .then(paneBackground)
                .padding(horizontal = layoutPolicy.detailPanePaddingDp.dp),
        ) {
            rightPane()
        }
    }
    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val directive = calculatePaneScaffoldDirective(windowAdaptiveInfo)
    // 铰链/窄窗口导致只能单分区时退化为按导航态单栏切换；正常平板态永远双栏可见。
    // Tabletop 姿态下官方 directive 不会减少水平分区，需按旧策略显式退回单栏避免跨铰链布局。
    val settingsAdaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val settingsHingeOrientation = settingsAdaptiveInfo.foldingFeature.hingeOrientation
    val singlePaneOnly = directive.maxHorizontalPartitions <= 1 ||
        settingsAdaptiveInfo.posture == AppFoldPosture.Tabletop
    val listPaneContent: @Composable ThreePaneScaffoldPaneScope.() -> Unit = {
        Box(
            modifier = Modifier
                .preferredWidth(layoutPolicy.primaryRatio)
                .fillMaxHeight()
                .foldableHingePaneParallax(
                    side = FoldableHingePaneSide.Start,
                    isDualPane = !singlePaneOnly,
                    hingeOrientation = settingsHingeOrientation,
                )
                .focusGroup(),
        ) {
            val config = LocalAppThemeConfig.current
            val lowBlurBudget = isLowBlurBudgetForced()
            val progressive = shouldUseBiliPaiProgressiveTopBlur(
                enabled = config.progressiveTopBlurEnabled && !config.headerBlurEnabled,
                hasBackdrop = true,
            ) && !lowBlurBudget
            val fadeActive = config.progressiveTopFadeEnabled && !config.headerBlurEnabled
            val searchContentBackdropEnabled = useSettingsSearchContentBackdrop()
            val tabletChromeSource = if (progressive || searchContentBackdropEnabled) {
                rememberChromeBackdropSource(
                    recordingBackground = if (wallpaperVisible && searchContentBackdropEnabled) {
                        Color.Unspecified
                    } else AppSurfaceTokens.groupedListContainer(),
                    progressiveTopBlur = progressive,
                    recordingEnabled = com.android.purebilibili.core.ui.blur.chromeBackdropAllowed(progressive) && !lowBlurBudget,
                )
            } else null
            val tabletChromeBackdrop = tabletChromeSource?.takeIf { it.canDrawTopChrome }?.backdrop
            val tabletHazeState = if (
                config.headerBlurEnabled && !progressive &&
                    shouldAllowRenderEffectBackedHazeEffect(Build.VERSION.SDK_INT)
            ) rememberRecoverableHazeState() else null
            val tabletHazeReady = tabletHazeState?.let { recoverableBlurEnabled(it) } == true
            // 列表视口覆盖整个左栏；固定顶部只消费列表背景，搜索框与阴影不进入录制。
            SettingsPinnedChromeLayout(
                modifier = Modifier.fillMaxSize(),
                chrome = {
                    BiliPaiImmersiveTopBar(
                        modifier = if (progressive) Modifier.clipToBounds() else Modifier,
                        backdrop = tabletChromeBackdrop.takeIf { progressive },
                        enabled = progressive,
                        headerBlurActive = tabletHazeReady,
                        surfaceColor = AppSurfaceTokens.groupedListContainer(),
                        fadeEnabled = fadeActive || wallpaperVisible,
                        opaqueBackgroundFallback = !wallpaperVisible,
                    ) {
                        Column(
                            modifier = if (tabletHazeReady) {
                                Modifier
                                    .unifiedBlur(
                                        hazeState = requireNotNull(tabletHazeState),
                                        surfaceType = BlurSurfaceType.HEADER,
                                    )
                                    .background(
                                        AppSurfaceTokens.groupedListContainer()
                                            .copy(alpha = AppSurfaceTokens.FrostedScrimAlpha)
                                    )
                            } else if (!progressive && !fadeActive && !wallpaperVisible) {
                                paneBackground
                            } else Modifier,
                        ) {
                            AppTopBar(
                                title = stringResource(R.string.settings_title),
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = if (progressive || fadeActive || tabletHazeReady || wallpaperVisible) {
                                        Color.Transparent
                                    } else {
                                        AppSurfaceTokens.groupedListContainer()
                                    },
                                    scrolledContainerColor = Color.Transparent,
                                ),
                                actions = { com.android.purebilibili.feature.settings.SettingsAssistantAction() },
                                navigationIcon = {
                                    AppIconButton(onClick = onBack) {
                                        AppIcon(
                                            imageVector = rememberSettingsVector(R.drawable.ph_arrow_left_24) { rememberAppBackIcon() },
                                            contentDescription = stringResource(R.string.common_back),
                                        )
                                    }
                                },
                            )
                            SettingsHomeSearchEntry(
                                onClick = onSearchOpen,
                                modifier = Modifier.padding(horizontal = layoutPolicy.masterPanePaddingDp.dp),
                                contentBackdrop = tabletChromeBackdrop.takeIf { searchContentBackdropEnabled },
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                },
            ) { contentPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(tabletChromeSource?.modifier ?: Modifier)
                        .then(if (tabletHazeReady) Modifier.hazeSourceCompat(requireNotNull(tabletHazeState)) else Modifier)
                        .then(paneBackground)
                        .padding(horizontal = layoutPolicy.masterPanePaddingDp.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = contentPadding,
                    ) {
                        itemsIndexed(categories, key = { _, category -> category.name }, contentType = { _, _ -> "settings_category" }) { index, category ->
                            val visual = rememberSettingsEntryVisual(category.searchTarget)
                            val effectiveIconTint = rememberAdaptivePreferenceIconContainerColor(
                                categoryIconTints[index]
                            )
                            val iconContentColor = rememberAdaptivePreferenceIconContentColor(effectiveIconTint)
                            val selected = selectedCategory?.let(::canonicalSettingsRootCategory) == category
                            AppNavigationDrawerItem(
                                label = {
                                    Column {
                                        AppText(stringResource(category.titleResource()), fontWeight = FontWeight.Medium)
                                        AppText(
                                            text = stringResource(category.subtitleResource()),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AppContentColors.secondaryText(),
                                            maxLines = 2,
                                        )
                                    }
                                },
                                selected = selected,
                                onClick = {
                                    if (!selected || isNestedInCategory) {
                                        onCategoryClick(category)
                                    }
                                },
                                icon = {
                                    if (LocalAppUiStyle.current == AppUiStyle.MIUIX || com.android.purebilibili.core.ui.components.useColorfulPreferenceIcons()) {
                                        SettingsFunctionIcon(
                                            title = category.title,
                                            imageVector = visual.icon,
                                            painter = visual.iconResId?.let { androidx.compose.ui.res.painterResource(it) },
                                        )
                                    } else Box(
                                        modifier = Modifier
                                            .size(resolveSettingsVisualSpec().categoryIconBubbleSize)
                                            .clip(AppShapes.container(ContainerLevel.Field))
                                            .background(effectiveIconTint),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (visual.icon != null) {
                                            AppIcon(
                                                imageVector = visual.icon,
                                                contentDescription = null,
                                                tint = iconContentColor,
                                                modifier = Modifier.size(visual.iconSizeDp.dp),
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
    val detailSlotContent: @Composable ThreePaneScaffoldPaneScope.() -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .foldableHingePaneParallax(
                    side = FoldableHingePaneSide.End,
                    isDualPane = !singlePaneOnly,
                    hingeOrientation = settingsHingeOrientation,
                ),
        ) {
            if (!isDetailActive) emptyDetailPane() else detailPane()
        }
    }
    // 始终采用清晰的左右双栏，超宽屏下由正文 maxWidth + 充裕留白承接，不再插入重复展示标题的空白中栏。
    val scaffoldValue = when {
        singlePaneOnly && isDetailActive -> ThreePaneScaffoldValue(
            primary = PaneAdaptedValue.Expanded,
            secondary = PaneAdaptedValue.Hidden,
            tertiary = PaneAdaptedValue.Hidden,
        )
        singlePaneOnly -> ThreePaneScaffoldValue(
            primary = PaneAdaptedValue.Hidden,
            secondary = PaneAdaptedValue.Expanded,
            tertiary = PaneAdaptedValue.Hidden,
        )
        else -> ThreePaneScaffoldValue(
            primary = PaneAdaptedValue.Expanded,
            secondary = PaneAdaptedValue.Expanded,
            tertiary = PaneAdaptedValue.Hidden,
        )
    }
    ListDetailPaneScaffold(
        modifier = modifier.fillMaxSize(),
        directive = directive,
        value = scaffoldValue,
        listPane = listPaneContent,
        detailPane = detailSlotContent,
    )
}
