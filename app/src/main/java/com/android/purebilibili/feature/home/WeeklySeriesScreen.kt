package com.android.purebilibili.feature.home

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.app.StatusBarScrollableContent

import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import com.android.purebilibili.core.ui.components.AppLazyVerticalGrid as LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.core.ui.globalWallpaperAwareChromeColor
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.recoverableBlurEnabled
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.feature.home.components.BiliPaiImmersiveTopBar
import com.android.purebilibili.feature.home.components.shouldUseBiliPaiProgressiveTopBlur
import com.android.purebilibili.core.ui.components.*
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.components.cards.ElegantVideoCard
import com.android.purebilibili.core.ui.AppDialogAction

@Composable
internal fun WeeklySeriesScreen(
    initialNumber: Int?,
    onBack: () -> Unit,
    onVideoClick: (VideoItem, List<VideoItem>) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WeeklySeriesViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val homeSettings by SettingsManager.getHomeSettings(context)
        .collectAsStateWithLifecycle(initialValue = SettingsManager.getInitialHomeSettings())
    LaunchedEffect(viewModel, initialNumber) { viewModel.initialize(initialNumber) }
    WeeklySeriesContent(
        state = state,
        homeSettings = homeSettings,
        onBack = onBack,
        onVideoClick = { video -> onVideoClick(video, state.videos) },
        onSelect = viewModel::select,
        onRetry = viewModel::retry,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeeklySeriesContent(
    state: WeeklySeriesUiState,
    homeSettings: HomeSettings,
    onBack: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onSelect: (Int) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPeriods by rememberSaveable { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    StatusBarScrollableContent(gridState, enabled = !showPeriods)
    LaunchedEffect(state.number) { gridState.scrollToItem(0) }
    val windowSizeClass = LocalWindowSizeClass.current
    val layoutDirection = LocalLayoutDirection.current
    val themeConfig = LocalAppThemeConfig.current
    val lowBlurBudget = isLowBlurBudgetForced()
    val hazeState = if (themeConfig.headerBlurEnabled && !lowBlurBudget &&
        shouldAllowRenderEffectBackedHazeEffect(android.os.Build.VERSION.SDK_INT)
    ) rememberRecoverableHazeState() else null
    val hazeActive = hazeState?.let { recoverableBlurEnabled(it) } == true
    val progressiveRequested = shouldUseBiliPaiProgressiveTopBlur(
        enabled = themeConfig.progressiveTopBlurEnabled && !themeConfig.headerBlurEnabled,
        hasBackdrop = true,
    ) && !lowBlurBudget
    // Keep one content source through loading/period changes. It never records the header itself.
    val chromeSource = if (progressiveRequested || themeConfig.liquidGlassEnabled) {
        rememberChromeBackdropSource(progressiveTopBlur = progressiveRequested)
    } else null
    val chromeBackdrop = chromeSource?.takeIf { it.canDrawTopChrome }?.backdrop
    val progressiveActive = progressiveRequested && chromeBackdrop != null
    val fadeActive = themeConfig.progressiveTopFadeEnabled && !themeConfig.headerBlurEnabled
    val chromeActive = hazeActive || progressiveActive || fadeActive
    val pageColor = MaterialTheme.colorScheme.background
    val chromeColor = globalWallpaperAwareChromeColor(pageColor)

    AppScaffold(
        topBarBlurHandledExternally = true,
        topBarIconBackdropSource = chromeSource,
        modifier = modifier,
        containerColor = pageColor,
        topBar = {
            // Header effects follow their own settings in both glass and native MD3/Miuix.
            BiliPaiImmersiveTopBar(
                backdrop = chromeBackdrop,
                enabled = progressiveActive,
                headerBlurActive = hazeActive,
                fadeEnabled = fadeActive,
                surfaceColor = chromeColor,
                extendBelowBounds = false,
                modifier = if (hazeActive) {
                    Modifier
                        .unifiedBlur(hazeState = requireNotNull(hazeState), surfaceType = BlurSurfaceType.HEADER)
                        .background(chromeColor.copy(alpha = AppSurfaceTokens.FrostedScrimAlpha))
                } else Modifier,
            ) {
                CompositionLocalProvider(LocalAppTopBarIconBackdrop provides chromeBackdrop) {
                    AppTopBar(
                        title = stringResource(R.string.w8h_weekly_title),
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = if (chromeActive) Color.Transparent else chromeColor,
                            scrolledContainerColor = if (chromeActive) Color.Transparent else chromeColor,
                        ),
                        navigationIcon = {
                            AppIconButton(onClick = onBack) { AppIcon(rememberAppBackIcon(), contentDescription = stringResource(R.string.w8h_back)) }
                        },
                        actions = {
                            AppTextButton(onClick = { showPeriods = true }, enabled = !state.loading, modifier = Modifier.heightIn(min = 48.dp)) {
                                AppText(state.number?.let { stringResource(R.string.w8h_weekly_issue_select_format, it) } ?: stringResource(R.string.w8h_weekly_select_issue))
                            }
                        }
                    )
                }
            }
        }
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .then(chromeSource?.modifier ?: Modifier)
                .then(
                    if (hazeState != null &&
                        com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current
                    ) Modifier.hazeSourceCompat(hazeState) else Modifier
                )
                .globalWallpaperAwareBackground(pageColor)
                .padding(
                    start = padding.calculateStartPadding(layoutDirection),
                    end = padding.calculateEndPadding(layoutDirection),
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            val contentWidth = minOf(maxWidth, resolveHomeFeedMaxContentWidth())
            val gridColumns = resolveHomeFeedGridColumns(
                contentWidthDp = contentWidth.value.toInt(),
                displayMode = homeSettings.displayMode,
                fixedColumnCount = resolveHomeFeedStoredColumnCount(
                    widthSizeClass = windowSizeClass.widthSizeClass,
                    compactColumnCount = homeSettings.effectiveGridColumnCountCompact,
                    defaultColumnCount = homeSettings.effectiveGridColumnCountForWindow(windowSizeClass),
                ),
                cardWidthPreset = homeSettings.homeFeedCardWidthPreset,
                widthSizeClass = windowSizeClass.widthSizeClass,
            )
            val cardLayout = resolveHomeFeedCardLayout(
                style = homeSettings.homeFeedCardStyle,
                gridColumns = gridColumns,
                widthSizeClass = windowSizeClass.widthSizeClass,
                nativeMiuix = com.android.purebilibili.core.ui.isMiuixNonGlassEnabled(),
            )
            val alignRows = gridColumns > 1 && !homeSettings.showFullVideoCardContent
            val weeklyCardWidthDp = remember(contentWidth, gridColumns, cardLayout) {
                val totalSpacing = cardLayout.outerPaddingDp * 2f + cardLayout.itemSpacingDp * (gridColumns - 1).coerceAtLeast(0)
                ((contentWidth.value - totalSpacing) / gridColumns.coerceAtLeast(1)).coerceAtLeast(120f)
            }
            val weeklyCoverDensity = androidx.compose.ui.platform.LocalDensity.current.density
            val weeklyCoverRequestSpec = remember(weeklyCardWidthDp, weeklyCoverDensity, cardLayout.coverAspectRatio) {
                resolveHomeCoverRequestSpec(
                    cardWidthDp = weeklyCardWidthDp,
                    density = weeklyCoverDensity,
                    useLowQualityCover = false,
                    coverAspectRatio = cardLayout.coverAspectRatio,
                )
            }
            val weeklyCardStyleConfig = remember(
                cardLayout,
                homeSettings.compactVideoStatsOnCover,
                homeSettings.homeDurationStyle,
                homeSettings.showHomeUpBadges,
                homeSettings.showHomeUpAvatars,
                alignRows,
                gridColumns,
                weeklyCardWidthDp,
                homeSettings.singleColumnCardStyle,
                weeklyCoverRequestSpec,
            ) {
                com.android.purebilibili.feature.home.components.cards.VideoCardStyleConfig(
                    animationEnabled = false,
                    glassEnabled = false,
                    blurEnabled = false,
                    compactStatsOnCover = homeSettings.compactVideoStatsOnCover || cardLayout.compactStatsOnCover,
                    showUpBadge = homeSettings.showHomeUpBadges,
                    showUpAvatar = homeSettings.showHomeUpAvatars,
                    homeDurationStyle = homeSettings.homeDurationStyle,
                    coverRequestSpec = weeklyCoverRequestSpec,
                    coverAspectRatio = cardLayout.coverAspectRatio,
                    compactMetadata = cardLayout.compactMetadata,
                    titleMinLines = cardLayout.titleMinLines,
                    titleMaxLines = cardLayout.titleMaxLines,
                    compactCornerFooter = true,
                    bottomAlignedMetadata = alignRows,
                    singleColumn = useHorizontalSingleColumnCard(
                        gridColumns,
                        homeSettings.singleColumnCardStyle,
                    ),
                    cardWidthDp = weeklyCardWidthDp,
                    cardCornerRadiusDp = cardLayout.cardCornerOverrideDp,
                )
            }
            when {
                state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { AppCircularProgressIndicator() }
                state.error != null -> Column(
                    Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    AppText(state.error)
                    AppTextButton(onClick = onRetry) { AppText(stringResource(R.string.w8h_retry)) }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns),
                    state = gridState,
                    contentPadding = PaddingValues(
                        start = cardLayout.outerPaddingDp.dp,
                        end = cardLayout.outerPaddingDp.dp,
                        top = padding.calculateTopPadding() + cardLayout.outerPaddingDp.dp,
                        bottom = padding.calculateBottomPadding() + cardLayout.outerPaddingDp.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(cardLayout.itemSpacingDp.dp),
                    verticalArrangement = Arrangement.spacedBy(cardLayout.verticalItemSpacingDp.dp),
                    // Full-height viewport lets the scroll content pass underneath the sampled header.
                    modifier = Modifier
                        .width(contentWidth)
                        .fillMaxHeight(),
                ) {
                    val videoKeys = com.android.purebilibili.feature.list.resolveCommonListRenderKeys(state.videos.map { video ->
                        "${video.bvid.ifBlank { video.id.toString() }}:${video.cid}"
                    })
                    val alignedRows = if (alignRows) resolveHomeFeedAlignedRows(state.videos.size, gridColumns) else emptyList()
                    if (state.label.isNotBlank() || state.subject.isNotBlank()) {
                        item(key = "weekly_description", contentType = "weekly_description", span = { GridItemSpan(maxLineSpan) }) {
                            AppText(
                                listOf(state.label, state.subject).filter { it.isNotBlank() }.joinToString("\n"),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                    if (state.reminder.isNotBlank()) {
                        item(key = "weekly_reminder", contentType = "weekly_reminder", span = { GridItemSpan(maxLineSpan) }) {
                            AppText(
                                state.reminder,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = AppSurfaceTokens.onSurfaceVariantSummary(),
                            )
                        }
                    }
                    if (state.videos.isEmpty()) {
                        item(key = "weekly_empty", contentType = "weekly_empty", span = { GridItemSpan(maxLineSpan) }) {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                AppText(stringResource(R.string.w8h_weekly_issue_empty))
                            }
                        }
                    }
                    val renderCard: @Composable (Int, Modifier) -> Unit = { index, cardModifier ->
                        val video = state.videos[index]
                        ElegantVideoCard(
                            video = video,
                            index = index,
                            styleConfig = weeklyCardStyleConfig,
                            modifier = cardModifier,
                            onClick = { _, _ -> onVideoClick(video) },
                        )
                    }
                    if (!alignRows) {
                        itemsIndexed(state.videos, key = { index, _ -> videoKeys[index] }, contentType = { _, _ -> "weekly_video" }) { index, _ -> renderCard(index, Modifier) }
                    } else {
                        alignedRows.forEach { row ->
                            item(key = "weekly_row_${videoKeys[row.first]}", contentType = "weekly_row", span = { GridItemSpan(maxLineSpan) }) {
                                HomeAlignedVideoRow(
                                    indices = row,
                                    itemKeys = videoKeys,
                                    columns = gridColumns,
                                    horizontalArrangement = Arrangement.spacedBy(cardLayout.itemSpacingDp.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    content = renderCard,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (showPeriods) {
        AppAlertDialog(
            onDismissRequest = { showPeriods = false },
            title = { AppText(stringResource(R.string.w8h_weekly_select_issue)) },
            text = {
                if (state.periods.isEmpty()) {
                    Column {
                        AppText(state.periodsError ?: stringResource(R.string.w8h_weekly_periods_empty))
                        AppTextButton(onClick = { showPeriods = false; onRetry() }) { AppText(stringResource(R.string.w8h_retry)) }
                    }
                } else {
                    val periodListState = rememberLazyListState(
                        initialFirstVisibleItemIndex = state.periods.indexOfFirst { it.number == state.number }.coerceAtLeast(0)
                    )
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp), state = periodListState) {
                        items(state.periods, key = { it.number }) { period ->
                            AppSingleChoiceRow(
                                selected = period.number == state.number,
                                onClick = { showPeriods = false; onSelect(period.number) }
                            ) {
                                AppText(period.name.ifBlank { stringResource(R.string.w8h_weekly_issue_num, period.number) }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = { AppDialogAction(onClick = { showPeriods = false }) { AppText(stringResource(R.string.w8h_close)) } }
        )
    }
}
