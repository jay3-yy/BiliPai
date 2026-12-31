package com.android.purebilibili.feature.search

import com.android.purebilibili.core.util.animateScrollToTop

import com.android.purebilibili.feature.home.resolveIsVerticalForNavigation
import com.android.purebilibili.feature.home.effectiveGridColumnCountForWindow
import com.android.purebilibili.feature.home.effectiveGridColumnCountCompact
import com.android.purebilibili.feature.home.gridColumnPinchEnabled
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.components.videoListItemModifier
import com.android.purebilibili.core.ui.components.AnimatedVideoListItem
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.util.BilibiliNavigationTarget
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.android.purebilibili.feature.home.rememberFeedGridColumnPreference
import com.android.purebilibili.feature.home.homeFeedPinchZoom
import com.android.purebilibili.feature.home.resolveHomeFeedPinchColumnBounds
import com.android.purebilibili.feature.home.GridPinchColumnHudPill
import androidx.compose.animation.ExperimentalSharedTransitionApi
import com.android.purebilibili.core.ui.components.appHorizontalScroll as horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.clip
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import com.android.purebilibili.core.ui.components.AppLazyVerticalStaggeredGrid as LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.Job
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.feature.live.rememberLiveCardContainerTransition
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.skeleton.ContentMediaListSkeleton
import com.android.purebilibili.core.ui.skeleton.ContentVideoGridSkeletonFixedColumns
import com.android.purebilibili.feature.home.resolveHomeCoverRequestSpec
import com.android.purebilibili.feature.home.components.cards.ElegantVideoCard  //  使用首页卡片
import com.android.purebilibili.feature.home.resolveHomeFeedCardLayout
import com.android.purebilibili.feature.home.useHorizontalSingleColumnCard
import com.android.purebilibili.core.store.HomeDurationStyle
import com.android.purebilibili.core.store.HomeFeedCardStyle
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.data.model.response.SearchType
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.feature.home.HomeFeedCardLayout

internal data class SearchResultPageAppearance(
    val singleColumn: Boolean,
    val searchLayoutPolicy: SearchLayoutPolicy,
    val cardAnimationEnabled: Boolean,
    val homeDurationStyle: HomeDurationStyle,
    val compactVideoStatsOnCover: Boolean,
    val cardMotionTier: MotionTier,
    val videoCardAppearance: SearchVideoCardAppearance,
    val genericResultCardAppearance: SearchResultCardAppearance,
    val showOnlineCount: Boolean,
    val homeFeedCardStyle: HomeFeedCardStyle,
    val homeSettings: HomeSettings,
    val videoGridColumns: Int,
    val cardLayout: HomeFeedCardLayout,
    val searchHazeEnabled: Boolean,
    val effectiveCardTransitionEnabled: Boolean,
    val isReturningFromVideoDetail: Boolean,
    val isQuickReturningFromVideoDetail: Boolean,
)

/** Fixed expanded top inset for result lists so header collapse never doubles scroll speed. */
private data class SearchResultListPadding(
    val top: Dp,
    val bottom: Dp = 0.dp,
    val horizontal: Dp = 0.dp,
) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = horizontal
    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = horizontal
    override fun calculateTopPadding(): Dp = top
    override fun calculateBottomPadding(): Dp = bottom
}

/** Tracks live scaffold chrome height for floating HUD overlays anchored under the visible top bar. */
private data class SearchResultPadding(
    val chrome: PaddingValues,
    val bottom: Dp = 0.dp,
    val horizontal: Dp = 0.dp,
    val extraTop: Dp = 0.dp,
) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = horizontal
    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = horizontal
    override fun calculateTopPadding(): Dp = chrome.calculateTopPadding() + extraTop
    override fun calculateBottomPadding(): Dp = bottom
}

/** 单个结果页只渲染自身数据；筛选、输入和导航由页面入口协调。 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
internal fun SearchResultPageContent(
    pageResultState: SearchResultPageUiState,
    targetSearchType: SearchType,
    activeSearchType: SearchType,
    searchSessionId: Long,
    resultGridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    resultListState: LazyListState,
    scrollToTopSearchType: SearchType?,
    scrollToTopRequestId: Int,
    appearance: SearchResultPageAppearance,
    hazeState: dev.chrisbanes.haze.HazeState,
    resultChromePadding: PaddingValues,
    resultListTopPadding: Dp = resultChromePadding.calculateTopPadding(),
    resultBottomPadding: androidx.compose.ui.unit.Dp,
    onLoadMore: () -> Unit,
    onRetrySearch: (String) -> Unit,
    hasActiveVideoFilters: Boolean = false,
    onResetVideoFilters: (() -> Unit)? = null,
    onSwitchSearchType: ((SearchType) -> Unit)? = null,
    onWatchLater: (String, Long) -> Unit,
    onNavigateSearchTarget: (BilibiliNavigationTarget) -> Boolean,
    onVideoClick: (String, Long, String, Boolean) -> Unit,
    onWebClick: (String, String) -> Unit,
    onUpClick: (Long) -> Unit,
    onBangumiClick: (Long) -> Unit,
    onCheeseClick: ((Long, Long) -> Unit)?,
    onLiveClick: (Long, String, String) -> Unit,
    onTopicClick: (Long) -> Unit,
    onArticleClick: (Long, String) -> Unit,
    onUpResultClick: ((Long, String) -> Unit)?,
    onBangumiResultClick: ((Long, String) -> Unit)?,
    onSearchKeyword: (String) -> Unit = {},
    onSearchOriginalQuery: (String) -> Unit = {},
) {
    val windowSizeClass = LocalWindowSizeClass.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val nativeMiuixGrid = com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()
    val singleColumn = appearance.singleColumn
    val searchLayoutPolicy = appearance.searchLayoutPolicy
    val cardAnimationEnabled = appearance.cardAnimationEnabled
    val homeDurationStyle = appearance.homeDurationStyle
    val compactVideoStatsOnCover = appearance.compactVideoStatsOnCover
    val cardMotionTier = appearance.cardMotionTier
    val videoCardAppearance = appearance.videoCardAppearance
    val genericResultCardAppearance = appearance.genericResultCardAppearance
    val showOnlineCount = appearance.showOnlineCount
    val homeFeedCardStyle = appearance.homeFeedCardStyle
    val homeSettings = appearance.homeSettings
    val videoGridColumns = appearance.videoGridColumns
    val cardLayout = appearance.cardLayout
    val searchHazeEnabled = appearance.searchHazeEnabled
    val effectiveCardTransitionEnabled = appearance.effectiveCardTransitionEnabled
    val isReturningFromVideoDetail = appearance.isReturningFromVideoDetail
    val isQuickReturningFromVideoDetail = appearance.isQuickReturningFromVideoDetail

    val pageEmptyStateCopy = remember(pageResultState.emptyStateReason, targetSearchType) {
        if (pageResultState.emptyStateReason == SearchEmptyStateReason.NONE) {
            null
        } else {
            resolveSearchEmptyStateCopy(
                reason = pageResultState.emptyStateReason,
                searchType = targetSearchType
            )
        }
    }
    val isEmptyVideoPage = targetSearchType == SearchType.VIDEO &&
        pageResultState.totalCount == 0
    val pageError = pageResultState.error
        ?: pageResultState.loadMoreError.takeIf { isEmptyVideoPage }
    val isFillingEmptyVideoPage = isEmptyVideoPage &&
        pageResultState.hasMoreResults && pageError == null
    val pagePresentation = remember(
        pageResultState.totalCount,
        pageResultState.isSearching,
        pageError,
        pageResultState.emptyStateReason,
        pageResultState.isLoadingMore,
        pageResultState.loadMoreError,
        pageResultState.hasMoreResults,
        isFillingEmptyVideoPage
    ) {
        resolveSearchResultPresentation(
            itemCount = pageResultState.totalCount,
            isSearching = pageResultState.isSearching || isFillingEmptyVideoPage,
            error = pageError,
            emptyStateReason = pageResultState.emptyStateReason,
            isLoadingMore = pageResultState.isLoadingMore,
            loadMoreError = pageResultState.loadMoreError,
            hasMoreResults = pageResultState.hasMoreResults
        )
    }
    val pageGridState = rememberSaveable(
        pageResultState.query,
        targetSearchType.value,
        saver = com.android.purebilibili.core.ui.CompatibleStaggeredGridStateSaver
    ) {
        com.android.purebilibili.core.ui.createCompatibleStaggeredGridState()
    }
    val pageListState = rememberSaveable(
        pageResultState.query,
        targetSearchType.value,
        saver = LazyListState.Saver
    ) {
        LazyListState()
    }
    val activePageGridState = if (targetSearchType == activeSearchType) {
        resultGridState
    } else {
        pageGridState
    }
    val activePageListState = if (targetSearchType == activeSearchType) {
        resultListState
    } else {
        pageListState
    }
    // Observe the viewport, not a specific card's composition. This also
    // continues after a page is entirely removed by local search filters.
    val latestVideoPage by rememberUpdatedState(pageResultState)
    if ((targetSearchType == SearchType.VIDEO || targetSearchType == SearchType.ALL) &&
        targetSearchType == activeSearchType
    ) {
        LaunchedEffect(activePageGridState, searchSessionId) {
            snapshotFlow {
                val current = latestVideoPage
                val hasError = current.error != null || current.loadMoreError != null
                if (!current.hasMoreResults || current.isSearching || current.isLoadingMore || hasError) {
                    return@snapshotFlow null
                }
                val layoutInfo = activePageGridState.layoutInfo
                val shouldLoad = shouldLoadMoreSearchVideos(
                    itemCount = layoutInfo.totalItemsCount,
                    lastVisibleItemIndex = layoutInfo.visibleItemsInfo.maxOfOrNull { it.index } ?: -1,
                    hasMoreResults = current.hasMoreResults,
                    isSearching = current.isSearching,
                    isLoadingMore = current.isLoadingMore,
                    hasError = hasError,
                )
                current.currentPage.takeIf { shouldLoad }
            }.collect { page ->
                if (page != null) onLoadMore()
            }
        }
    }
    LaunchedEffect(scrollToTopRequestId, scrollToTopSearchType, targetSearchType) {
        if (scrollToTopSearchType == targetSearchType && scrollToTopRequestId > 0) {
            if (targetSearchType.usesSearchResultGrid()) {
                activePageGridState.animateScrollToTop()
            } else {
                activePageListState.animateScrollToTop()
            }
        }
    }
    val resultPadding = SearchResultListPadding(top = resultListTopPadding, bottom = resultBottomPadding)
    if (pagePresentation.body == SearchResultBodyMode.LOADING) {
        // 结果形态已知：用骨架占位，不用主题 Loading 动画。
        when (targetSearchType) {
            SearchType.ALL, SearchType.VIDEO -> {
                val skeletonModifier = Modifier
                    .then(
                        if (videoGridColumns == 1) {
                            Modifier.responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                        } else {
                            Modifier
                        }
                    )
                    .fillMaxSize()
                ContentVideoGridSkeletonFixedColumns(
                    columns = videoGridColumns,
                    horizontalCards = useHorizontalSingleColumnCard(
                        videoGridColumns,
                        homeSettings.singleColumnCardStyle,
                    ),
                    coverAspectRatio = cardLayout.coverAspectRatio,
                    contentPadding = resultPadding.copy(horizontal = cardLayout.outerPaddingDp.dp),
                    spacing = cardLayout.itemSpacingDp.dp,
                    infoHorizontalPadding = if (nativeMiuixGrid) AppSpacingTokens.Small else 0.dp,
                    modifier = skeletonModifier,
                )
            }
            SearchType.ARTICLE -> {
                if (videoGridColumns > 1) {
                    ContentVideoGridSkeletonFixedColumns(
                        columns = videoGridColumns,
                        horizontalCards = false,
                        coverAspectRatio = cardLayout.coverAspectRatio,
                        contentPadding = resultPadding.copy(horizontal = cardLayout.outerPaddingDp.dp),
                        spacing = cardLayout.itemSpacingDp.dp,
                        infoHorizontalPadding = if (nativeMiuixGrid) AppSpacingTokens.Small else 0.dp,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    ContentMediaListSkeleton(
                        useUserRow = false,
                        contentPadding = resultPadding,
                        modifier = Modifier
                            .responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                            .fillMaxSize(),
                    )
                }
            }
            SearchType.UP, SearchType.LIVE_USER -> ContentMediaListSkeleton(
                useUserRow = true,
                contentPadding = resultPadding,
                modifier = Modifier
                    .responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                    .fillMaxSize(),
            )
            else -> ContentMediaListSkeleton(
                useUserRow = false,
                contentPadding = resultPadding,
                modifier = Modifier
                    .responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                    .fillMaxSize(),
            )
        }
    } else if (pagePresentation.body == SearchResultBodyMode.ERROR) {
        SearchNativeMessageState(
            title = stringResource(R.string.search_failed),
            message = pageError,
            actionLabel = stringResource(R.string.search_retry),
            onAction = {
                if (isEmptyVideoPage && pageResultState.loadMoreError != null) {
                    onLoadMore()
                } else {
                    onRetrySearch(pageResultState.query)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(resultPadding),
            primaryAction = true
        )
    } else if (pagePresentation.body == SearchResultBodyMode.EMPTY) {
        val copy = pageEmptyStateCopy
        if (copy != null) {
            com.android.purebilibili.core.ui.ContentStateViewport(Modifier.fillMaxSize().padding(resultPadding)) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val emptyPrimaryAction = resolveSearchEmptyPrimaryAction(
                        reason = pageResultState.emptyStateReason,
                        searchType = targetSearchType,
                        hasActiveVideoFilters = hasActiveVideoFilters,
                    )
                    val useResetFilters = emptyPrimaryAction == SearchEmptyPrimaryAction.RESET_FILTERS &&
                        onResetVideoFilters != null
                    com.android.purebilibili.core.ui.EmptyState(
                        message = copy.title,
                        subtitle = copy.subtitle,
                        actionText = if (useResetFilters) "清除筛选条件" else stringResource(R.string.search_again),
                        onAction = if (useResetFilters) {
                            onResetVideoFilters
                        } else {
                            { onRetrySearch(pageResultState.query) }
                        },
                    )
                    ExternalVideoSearch(pageResultState.emptyStateReason, targetSearchType, pageResultState.query)
                    if (onSwitchSearchType != null) {
                        val alternativeTypes = remember(targetSearchType) {
                            listOf(
                                SearchType.ALL to R.string.w8h_search_type_all,
                                SearchType.UP to R.string.w8h_search_type_up,
                                SearchType.BANGUMI to R.string.w8h_search_type_bangumi,
                                SearchType.LIVE to R.string.w8h_search_type_live,
                            ).filterNot { (type, _) ->
                                type == targetSearchType ||
                                    (targetSearchType == SearchType.VIDEO && type == SearchType.ALL)
                            }
                        }
                        if (alternativeTypes.isNotEmpty()) {
                            val chipShape = com.android.purebilibili.core.ui.AppShapes.container(
                                com.android.purebilibili.core.ui.ContainerLevel.Tag
                            )
                            AppText(
                                text = stringResource(R.string.w8h_search_try_section),
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.secondaryText(),
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                alternativeTypes.forEach { (type, labelRes) ->
                                    val label = stringResource(labelRes)
                                    com.android.purebilibili.core.ui.components.AppSurface(
                                        shape = chipShape,
                                        color = com.android.purebilibili.core.ui.AppSurfaceTokens.cardContainer(),
                                        modifier = Modifier
                                            .clip(chipShape)
                                            .clickable { onSwitchSearchType(type) },
                                    ) {
                                        AppText(
                                            text = label,
                                            style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                                            color = AppContentColors.primaryText(),
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
    when (targetSearchType) {
        // 综合与视频共用卡片交互；材质差异仍由原卡片的玻璃开关隔离。
        SearchType.ALL, SearchType.VIDEO -> {
            // Size cover requests against the actual result pane, including split windows.
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val actualGridColumns = resolveSearchVideoGridColumns(
                    singleColumn = singleColumn,
                    contentWidthDp = maxWidth.value.toInt(),
                    fixedColumnCount = com.android.purebilibili.feature.home.resolveHomeFeedStoredColumnCount(
                        widthSizeClass = windowSizeClass.widthSizeClass,
                        compactColumnCount = homeSettings.effectiveGridColumnCountCompact,
                        defaultColumnCount = homeSettings.effectiveGridColumnCountForWindow(windowSizeClass),
                    ),
                    cardWidthPreset = homeSettings.homeFeedCardWidthPreset,
                    widthSizeClass = windowSizeClass.widthSizeClass
                )
                val gridColumnPreference = rememberFeedGridColumnPreference(
                    settings = homeSettings,
                    widthSizeClass = windowSizeClass.widthSizeClass,
                    defaultColumns = actualGridColumns,
                    bounds = if (singleColumn) 1..1 else resolveHomeFeedPinchColumnBounds(
                        windowSizeClass.widthSizeClass, maxWidth.value.toInt(),
                    ),
                )
                var isPinchPillVisible by remember { mutableStateOf(false) }
                var pinchPillDismissJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
                val haptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.MENUS)
                val requestedSearchGridColumns = gridColumnPreference.columns
                val effectiveSearchGridColumns = if (
                    com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.shouldAvoidHinge
                ) {
                    com.android.purebilibili.core.ui.adaptive.resolveHingeSafeFeedColumns(
                        requestedSearchGridColumns, maxWidth.value,
                        homeSettings.homeFeedCardWidthPreset.minCardWidthDp ?: 180,
                    )
                } else requestedSearchGridColumns
                val pinchColumnBounds = remember(windowSizeClass.widthSizeClass, maxWidth) {
                    resolveHomeFeedPinchColumnBounds(
                        widthSizeClass = windowSizeClass.widthSizeClass,
                        contentWidthDp = maxWidth.value.toInt(),
                    )
                }
                val searchGridCardLayout = remember(
                    homeFeedCardStyle,
                    nativeMiuixGrid,
                    effectiveSearchGridColumns,
                    windowSizeClass.widthSizeClass,
                ) {
                    resolveHomeFeedCardLayout(
                        style = homeFeedCardStyle,
                        gridColumns = effectiveSearchGridColumns,
                        widthSizeClass = windowSizeClass.widthSizeClass,
                        nativeMiuix = nativeMiuixGrid,
                    )
                }
                val searchGridHorizontalArrangement =
                    Arrangement.spacedBy(searchGridCardLayout.itemSpacingDp.dp)
                val searchCardWidthDp = resolveSearchGridCardWidthDp(
                    availableWidthDp = maxWidth.value,
                    minItemWidthDp = searchLayoutPolicy.resultGridMinItemWidthDp.toFloat(),
                    horizontalPaddingDp = searchGridCardLayout.outerPaddingDp.toFloat(),
                    spacingDp = searchGridCardLayout.itemSpacingDp.toFloat(),
                    fixedColumnCount = effectiveSearchGridColumns,
                )
                val searchCoverRequestSpec = remember(
                    searchCardWidthDp, density.density, searchGridCardLayout.coverAspectRatio,
                ) {
                    resolveHomeCoverRequestSpec(
                        cardWidthDp = searchCardWidthDp,
                        density = density.density,
                        useLowQualityCover = false,
                        coverAspectRatio = searchGridCardLayout.coverAspectRatio,
                    )
                }
                // UP 主关联视频横滑卡片固定使用完整封面显示（16:9 + Fit + 不裁切），不受首页比例设置影响。
                val creatorRelatedCoverAspectRatio = com.android.purebilibili.feature.home.HOME_FEED_FULL_COVER_ASPECT_RATIO
                val creatorRelatedCoverRequestSpec = remember(density.density) {
                    resolveHomeCoverRequestSpec(160f, density.density, false, creatorRelatedCoverAspectRatio)
                }
                val creatorRelatedCardStyleConfig = remember(
                    nativeMiuixGrid,
                    cardMotionTier,
                    effectiveCardTransitionEnabled,
                    isReturningFromVideoDetail,
                    isQuickReturningFromVideoDetail,
                    videoCardAppearance,
                    homeDurationStyle,
                    creatorRelatedCoverAspectRatio,
                    creatorRelatedCoverRequestSpec,
                ) {
                    com.android.purebilibili.feature.home.components.cards.VideoCardStyleConfig(
                        animationEnabled = false,
                        motionTier = cardMotionTier,
                        transitionEnabled = effectiveCardTransitionEnabled,
                        isReturningFromVideoDetail = isReturningFromVideoDetail,
                        isQuickReturningFromVideoDetail = isQuickReturningFromVideoDetail,
                        showPublishTime = true,
                        glassEnabled = videoCardAppearance.glassEnabled,
                        blurEnabled = videoCardAppearance.blurEnabled,
                        showCoverGlassBadges = videoCardAppearance.showCoverGlassBadges,
                        showInfoGlassBadges = videoCardAppearance.showInfoGlassBadges,
                        homeDurationStyle = homeDurationStyle,
                        coverRequestSpec = creatorRelatedCoverRequestSpec,
                        coverAspectRatio = creatorRelatedCoverAspectRatio,
                        cardWidthDp = 160f.takeIf { nativeMiuixGrid },
                    )
                }
                val showFullCardContent = com.android.purebilibili.core.ui.LocalFullVideoCardContentVisible.current
                val searchVideoCardStyleConfig = remember(
                    effectiveSearchGridColumns,
                    showFullCardContent,
                    cardMotionTier,
                    effectiveCardTransitionEnabled,
                    isReturningFromVideoDetail,
                    isQuickReturningFromVideoDetail,
                    searchCoverRequestSpec,
                    searchCardWidthDp,
                    nativeMiuixGrid,
                    videoCardAppearance,
                    searchGridCardLayout,
                    compactVideoStatsOnCover,
                    homeDurationStyle,
                    showOnlineCount,
                    homeSettings.singleColumnCardStyle,
                ) {
                    com.android.purebilibili.feature.home.components.cards.VideoCardStyleConfig(
                        animationEnabled = false, // The stable item wrapper owns column-switch motion.
                        motionTier = cardMotionTier,
                        transitionEnabled = effectiveCardTransitionEnabled,
                        isReturningFromVideoDetail = isReturningFromVideoDetail,
                        isQuickReturningFromVideoDetail = isQuickReturningFromVideoDetail,
                        showPublishTime = true,
                        coverRequestSpec = searchCoverRequestSpec,
                        glassEnabled = videoCardAppearance.glassEnabled,
                        blurEnabled = videoCardAppearance.blurEnabled,
                        compactStatsOnCover = compactVideoStatsOnCover,
                        showCoverGlassBadges = videoCardAppearance.showCoverGlassBadges,
                        showInfoGlassBadges = videoCardAppearance.showInfoGlassBadges,
                        homeDurationStyle = homeDurationStyle,
                        coverAspectRatio = searchGridCardLayout.coverAspectRatio,
                        compactMetadata = searchGridCardLayout.compactMetadata,
                        titleMinLines = if (!showFullCardContent && effectiveSearchGridColumns > 1) {
                            searchGridCardLayout.titleMaxLines
                        } else {
                            1
                        },
                        compactCornerFooter = true,
                        bottomAlignedMetadata = false,
                        showOnlineCount = showOnlineCount,
                        singleColumn = useHorizontalSingleColumnCard(
                            effectiveSearchGridColumns,
                            homeSettings.singleColumnCardStyle,
                        ),
                        cardWidthDp = searchCardWidthDp,
                        cardCornerRadiusDp = searchGridCardLayout.cardCornerOverrideDp,
                    )
                }
                val pinchHudBackdropSource = com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(
                    isolateContentDrawing = true,
                    recordingEnabled = isPinchPillVisible &&
                        com.android.purebilibili.feature.home.components.refreshOverlayGlassEnabled() &&
                        com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current,
                )
                val videoGridModifier = Modifier
                    .then(
                        if (effectiveSearchGridColumns == 1) {
                            Modifier.responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                        } else {
                            Modifier
                        }
                    )
                    .fillMaxSize()
                    .then(pinchHudBackdropSource.modifier)
                    .homeFeedPinchZoom(
                        enabled = !singleColumn && homeSettings.gridColumnPinchEnabled,
                        currentColumns = effectiveSearchGridColumns,
                        bounds = pinchColumnBounds,
                        onColumnsChange = { newColumns ->
                            gridColumnPreference.onChange(newColumns)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isPinchPillVisible = true
                            pinchPillDismissJob?.cancel()
                        },
                        onGestureEnd = { finalColumns ->
                            gridColumnPreference.onGestureEnd(finalColumns)
                            pinchPillDismissJob?.cancel()
                            pinchPillDismissJob = scope.launch {
                                kotlinx.coroutines.delay(1000)
                                isPinchPillVisible = false
                            }
                        }
                    )
                    .then(if (searchHazeEnabled) Modifier.hazeSourceCompat(state = hazeState) else Modifier)
            val searchVideoKeys = remember(pageResultState.searchResults, targetSearchType) {
                pageResultState.searchResults.mapIndexed { index, video ->
                    resolveSearchResultLazyItemKey(targetSearchType, index, video.bvid, video.id)
                }
            }
            val alignedSearchRows = remember(searchVideoKeys, showFullCardContent, effectiveSearchGridColumns) {
                if (showFullCardContent || effectiveSearchGridColumns == 1) emptyList() else {
                    com.android.purebilibili.feature.home.resolveHomeFeedAlignedRows(
                        searchVideoKeys.size, effectiveSearchGridColumns,
                    ).map { row ->
                        val rowKey = row.joinToString(prefix = "search_video_row_", separator = "_") { searchVideoKeys[it] }
                        rowKey to row
                    }
                }
            }
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(effectiveSearchGridColumns),
                state = activePageGridState,
                contentPadding = resultPadding.copy(horizontal = searchGridCardLayout.outerPaddingDp.dp),
                horizontalArrangement = searchGridHorizontalArrangement,
                verticalItemSpacing = searchGridCardLayout.verticalItemSpacingDp.dp,
                modifier = videoGridModifier
            ) {
            if (targetSearchType == SearchType.ALL) {
                pageResultState.correctionTip?.let { tip ->
                    item(key = "all_correction_tip", contentType = "search_correction", span = StaggeredGridItemSpan.FullLine) {
                        SearchCorrectionTipBanner(
                            tip = tip,
                            onSearchOriginalQuery = onSearchOriginalQuery,
                        )
                    }
                }
                if (pageResultState.extraWords.isNotEmpty()) {
                    item(key = "all_extra_words", contentType = "search_extra_words", span = StaggeredGridItemSpan.FullLine) {
                        SearchExtraWordsRow(
                            words = pageResultState.extraWords,
                            onWordClick = onSearchKeyword,
                        )
                    }
                }
                pageResultState.matchResults.firstOrNull()?.let { featuredMatch ->
                    item(key = "all_match_${featuredMatch.id}", contentType = "search_match", span = StaggeredGridItemSpan.FullLine) {
                        MatchSearchResultCard(
                            item = featuredMatch,
                            appearance = genericResultCardAppearance,
                            onClick = {
                                if (featuredMatch.id > 0L) {
                                    onNavigateSearchTarget(BilibiliNavigationTarget.Match(featuredMatch.id))
                                }
                            },
                        )
                    }
                }
                if (pageResultState.activityResults.isNotEmpty()) {
                    itemsIndexed(
                        items = pageResultState.activityResults,
                        key = { index, activity -> "all_activity_${activity.id}_${index}" },
                        contentType = { _, _ -> "search_activity" },
                        span = { _, _ -> StaggeredGridItemSpan.FullLine },
                    ) { _, activity ->
                        SearchActivityResultCard(
                            item = activity,
                            appearance = genericResultCardAppearance,
                            onClick = {
                                if (activity.url.isNotBlank()) {
                                    onWebClick(activity.url, activity.title)
                                }
                            },
                        )
                    }
                }
                if (pageResultState.upResults.isNotEmpty()) {
                    itemsIndexed(
                        items = pageResultState.upResults,
                        key = { _, up -> "all_up_${up.mid}" },
                        contentType = { _, _ -> "search_creator" },
                        span = { _, _ -> StaggeredGridItemSpan.FullLine },
                    ) { _, up ->
                        Column(verticalArrangement = Arrangement.spacedBy(searchGridCardLayout.verticalItemSpacingDp.dp)) {
                            UpSearchResultCard(
                                upItem = up,
                                appearance = genericResultCardAppearance,
                                onClick = { onUpClick(up.mid) },
                                onLiveClick = { onLiveClick(up.room_id ?: 0L, up.uname, up.uname) },
                                onTransitionClick = onUpResultClick?.let { openResult ->
                                    { key -> openResult(up.mid, key) }
                                },
                            )
                            val relatedVideos = remember(up.res) {
                                up.res.orEmpty().take(6).map { it.toVideoItem() }
                            }
                            CreatorVideoRail(
                                up.mid, relatedVideos, creatorRelatedCardStyleConfig,
                                if (nativeMiuixGrid) searchGridCardLayout.itemSpacingDp.dp else 10.dp,
                                onVideoClick, onCheeseClick, onBangumiClick, onWebClick,
                            )
                        }
                    }
                }
                if (pageResultState.matchResults.size > 1) {
                    itemsIndexed(
                        items = pageResultState.matchResults.subList(1, pageResultState.matchResults.size),
                        key = { _, item -> "all_match_${item.id}" },
                        contentType = { _, _ -> "search_match" },
                        span = { _, _ -> StaggeredGridItemSpan.FullLine },
                    ) { _, item ->
                        MatchSearchResultCard(
                            item = item,
                            appearance = genericResultCardAppearance,
                            onClick = {
                                if (item.id > 0L) {
                                    onNavigateSearchTarget(BilibiliNavigationTarget.Match(item.id))
                                }
                            },
                        )
                    }
                }
                if (pageResultState.bangumiResults.isNotEmpty()) {
                    itemsIndexed(
                        items = pageResultState.bangumiResults,
                        key = { _, item -> "all_bangumi_${item.seasonId}" },
                        contentType = { _, _ -> "search_bangumi" },
                        span = { _, _ -> StaggeredGridItemSpan.FullLine },
                    ) { _, item ->
                        BangumiSearchResultCard(
                            item = item,
                            appearance = genericResultCardAppearance,
                            onClick = { onBangumiClick(item.seasonId) },
                            categoryLabel = item.seasonTypeName.ifBlank { stringResource(R.string.w8h_search_type_bangumi_ft) },
                            onTransitionClick = onBangumiResultClick?.let { openResult ->
                                { key ->
                                    if (item.seasonId > 0L) openResult(item.seasonId, key)
                                }
                            },
                        )
                    }
                }
            }
            val renderSearchVideo: @Composable (Int, Modifier) -> Unit = { index, cardModifier ->
                    val video = pageResultState.searchResults[index]
                    // 直播卡片和历史页/直播区走同一套容器转场
                    // （rememberLiveCardContainerTransition），
                    // 之前这里直接 pushNavigation3Key，所以是旧动画。
                    val cardCornerRadius = AppShapes.resolveContainerCornerDp(
                        level = ContainerLevel.Card,
                        uiStyle = LocalAppUiStyle.current,
                    )
                    val liveContainerTransition =
                        if (video.contentType == "live_room") {
                            rememberLiveCardContainerTransition(
                                roomId = video.id,
                                title = video.title,
                                hostName = video.owner.name,
                                color = AppSurfaceTokens.cardContainer(),
                                cornerRadius = cardCornerRadius,
                                onClick = {
                                    onLiveClick(
                                        video.id,
                                        video.title,
                                        video.owner.name
                                    )
                                },
                                enabled = effectiveCardTransitionEnabled,
                            )
                        } else {
                            null
                        }
                    AnimatedVideoListItem(modifier = cardModifier, enabled = cardAnimationEnabled) {
                        val highlightedTitle = rememberSearchHighlightedTitle(video)
                        ElegantVideoCard(
                            video = video,
                            index = index,
                            styleConfig = searchVideoCardStyleConfig,
                            highlightedTitle = highlightedTitle,
                            //  [交互优化] 传递 onWatchLater 用于显示菜单选项
                            onWatchLater = if (video.bvid.isNotBlank()) {
                                { onWatchLater(video.bvid, video.id) }
                            } else {
                                null
                            },
                            onUpClick = onUpClick,
                            modifier = (if (!showFullCardContent && effectiveSearchGridColumns > 1) Modifier.fillMaxHeight() else Modifier)
                                .then(liveContainerTransition?.modifier ?: Modifier),
                            onClick = { _, _ ->
                                // 直播项走转场包装的点击（内部会调传入的导航），
                                // 其余沿用原来的目标解析。
                                val liveHandler = liveContainerTransition
                                if (liveHandler != null) {
                                    liveHandler.onClick()
                                } else when (
                                    val target = resolveVideoSearchNavigationTarget(
                                        bvid = video.bvid,
                                        contentType = video.contentType,
                                        navigationUrl = video.navigationUrl,
                                        title = video.title,
                                        videoId = video.id,
                                        ownerName = video.owner.name
                                    )
                                ) {
                                    is SearchResultNavigationTarget.Video -> {
                                        com.android.purebilibili.core.util.AnalyticsHelper.logSearchResultClick(position = index)
                                        onVideoClick(target.bvid, 0, video.pic, video.resolveIsVerticalForNavigation())
                                    }
                                    is SearchResultNavigationTarget.Course -> {
                                        if (onCheeseClick != null) {
                                            onCheeseClick(target.seasonId, target.epId)
                                        } else {
                                            onBangumiClick(target.seasonId)
                                        }
                                    }
                                    is SearchResultNavigationTarget.Web ->
                                        onWebClick(target.url, target.title)
                                    is SearchResultNavigationTarget.LiveRoom ->
                                        onLiveClick(target.roomId, target.title, target.uname)
                                    else -> Unit
                                }
                            }
                        )

                    }
                }
            if (showFullCardContent || effectiveSearchGridColumns == 1) {
                itemsIndexed(
                    pageResultState.searchResults,
                    key = { index, _ -> searchVideoKeys[index] },
                    contentType = { _, video -> "search_video_${video.contentType}" },
                ) { index, _ ->
                    renderSearchVideo(index, videoListItemModifier(enabled = cardAnimationEnabled))
                }
            } else {
                items(
                    count = alignedSearchRows.size,
                    key = { alignedSearchRows[it].first },
                    contentType = { "search_video_row" },
                    span = { StaggeredGridItemSpan.FullLine },
                ) { rowIndex ->
                    val (_, row) = alignedSearchRows[rowIndex]
                    com.android.purebilibili.feature.home.HomeAlignedVideoRow(
                        indices = row,
                        itemKeys = searchVideoKeys,
                        columns = effectiveSearchGridColumns,
                        horizontalArrangement = searchGridHorizontalArrangement,
                        equalizeHeights = false,
                        modifier = videoListItemModifier(enabled = cardAnimationEnabled).fillMaxWidth(),
                        content = renderSearchVideo,
                    )
                }
            }

                if (targetSearchType == SearchType.ALL && pageResultState.relatedQueries.isNotEmpty()) {
                    item(key = "all_related_queries", contentType = "search_related", span = StaggeredGridItemSpan.FullLine) {
                        SearchRelatedQueriesSection(
                            queries = pageResultState.relatedQueries,
                            onQueryClick = onSearchKeyword,
                        )
                    }
                }

                // [新增] 空状态提示 (提示可能被屏蔽)
                if (!pageResultState.isSearching && pageResultState.totalCount == 0 && pageResultState.error == null && pageEmptyStateCopy != null) {
                    item(key = "search_empty", contentType = "search_empty", span = StaggeredGridItemSpan.FullLine) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            com.android.purebilibili.core.ui.EmptyState(
                                message = pageEmptyStateCopy.title,
                                subtitle = pageEmptyStateCopy.subtitle,
                            )
                            ExternalVideoSearch(pageResultState.emptyStateReason, targetSearchType, pageResultState.query)
                        }
                    }
                }

                //  [新增] 加载更多指示器
                if (pagePresentation.footer == SearchResultFooterMode.LOADING || pagePresentation.footer == SearchResultFooterMode.ERROR) {
                    item(key = "search_more", contentType = "search_more", span = StaggeredGridItemSpan.FullLine) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (pagePresentation.footer == SearchResultFooterMode.ERROR) {
                                SearchLoadMoreIndicator(
                                    error = pageResultState.loadMoreError,
                                    onRetry = onLoadMore
                                )
                            } else {
                                AdaptiveLoadingIndicator(size = 24.dp, strokeWidth = 2.dp)
                            }
                        }
                    }
                }

                //  [新增] 已加载全部提示
                if (pagePresentation.footer == SearchResultFooterMode.END) {
                    item(key = "search_end", contentType = "search_end", span = StaggeredGridItemSpan.FullLine) {
                        AppText(
                            text = stringResource(R.string.search_all_loaded_count, pageResultState.totalCount),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            color = AppContentColors.secondaryText(),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

                // [新增] 双指缩放切换网格列数 HUD 胶囊 (自适应 MD3 / MIUIX)
                GridPinchColumnHudPill(
                    visible = isPinchPillVisible,
                    columns = effectiveSearchGridColumns,
                    backdrop = pinchHudBackdropSource.takeIf { it.isReady }?.backdrop,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(SearchResultPadding(resultChromePadding, extraTop = 16.dp))
                )
            }
        }
        com.android.purebilibili.data.model.response.SearchType.UP -> {
            //  UP主搜索结果
            LazyColumn(
                contentPadding = resultPadding.copy(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                state = activePageListState,
                modifier = Modifier
                    .responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                    .fillMaxSize()
                    .then(if (searchHazeEnabled) Modifier.hazeSourceCompat(state = hazeState) else Modifier)
            ) {
                itemsIndexed(
                    pageResultState.upResults,
                    key = { index, upItem ->
                        resolveSearchResultLazyItemKey(
                            searchType = SearchType.UP,
                            index = index,
                            numericKey = upItem.mid
                        )
                    },
                    contentType = { _, _ -> "search_up_card" }
                ) { index, upItem ->
                    UpSearchResultCard(
                        upItem = upItem,
                        appearance = genericResultCardAppearance,
                        onClick = { onUpClick(upItem.mid) },
                        onLiveClick = { onLiveClick(upItem.room_id ?: 0L, upItem.uname, upItem.uname) },
                        onTransitionClick = onUpResultClick?.let { openResult ->
                            { transitionKey: String -> openResult(upItem.mid, transitionKey) }
                        },
                    )
                    if (targetSearchType == activeSearchType && index == pageResultState.upResults.size - 3 && pageResultState.hasMoreResults && !pageResultState.isLoadingMore) {
                        LaunchedEffect(pageResultState.currentPage, targetSearchType) {
                            onLoadMore()
                        }
                    }
                }

                 // [新增] 空状态提示
                if (!pageResultState.isSearching && pageResultState.upResults.isEmpty() && pageResultState.error == null && pageEmptyStateCopy != null) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            com.android.purebilibili.core.ui.EmptyState(
                                message = pageEmptyStateCopy.title,
                                subtitle = pageEmptyStateCopy.subtitle,
                            )
                        }
                    }
                }

                if (pagePresentation.footer == SearchResultFooterMode.LOADING || pagePresentation.footer == SearchResultFooterMode.ERROR) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (pagePresentation.footer == SearchResultFooterMode.ERROR) {
                                SearchLoadMoreIndicator(
                                    error = pageResultState.loadMoreError,
                                    onRetry = onLoadMore
                                )
                            } else {
                                AdaptiveLoadingIndicator(size = 24.dp, strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
        }
        com.android.purebilibili.data.model.response.SearchType.BANGUMI,
        com.android.purebilibili.data.model.response.SearchType.MEDIA_FT -> {
            //  番剧/影视搜索结果
            LazyColumn(
                contentPadding = resultPadding.copy(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                state = activePageListState,
                modifier = Modifier
                    .responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                    .fillMaxSize()
                    .then(if (searchHazeEnabled) Modifier.hazeSourceCompat(state = hazeState) else Modifier)
            ) {
                itemsIndexed(
                    pageResultState.bangumiResults,
                    key = { index, bangumiItem ->
                        resolveSearchResultLazyItemKey(
                            searchType = targetSearchType,
                            index = index,
                            numericKey = bangumiItem.seasonId,
                            secondaryNumericKey = bangumiItem.mediaId
                        )
                    },
                    contentType = { _, _ -> "search_bangumi_card" }
                ) { index, bangumiItem ->
                    BangumiSearchResultCard(
                        item = bangumiItem,
                        categoryLabel = targetSearchType.displayName,
                        appearance = genericResultCardAppearance,
                        onClick = {
                            if (bangumiItem.seasonId > 0) {
                                onBangumiClick(bangumiItem.seasonId)
                            }
                        },
                        onTransitionClick = onBangumiResultClick?.let { openResult ->
                            { transitionKey: String ->
                                if (bangumiItem.seasonId > 0L) {
                                    openResult(bangumiItem.seasonId, transitionKey)
                                }
                            }
                        },
                    )
                    if (targetSearchType == activeSearchType && index == pageResultState.bangumiResults.size - 3 && pageResultState.hasMoreResults && !pageResultState.isLoadingMore) {
                        LaunchedEffect(pageResultState.currentPage, targetSearchType) {
                            onLoadMore()
                        }
                    }
                }

                if (pagePresentation.footer == SearchResultFooterMode.LOADING || pagePresentation.footer == SearchResultFooterMode.ERROR) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (pagePresentation.footer == SearchResultFooterMode.ERROR) {
                                SearchLoadMoreIndicator(
                                    error = pageResultState.loadMoreError,
                                    onRetry = onLoadMore
                                )
                            } else {
                                AdaptiveLoadingIndicator(size = 24.dp, strokeWidth = 2.dp)
                            }
                        }
                    }
                }

                if (!pageResultState.isSearching && pageResultState.bangumiResults.isEmpty() && pageResultState.error == null && pageEmptyStateCopy != null) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            com.android.purebilibili.core.ui.EmptyState(
                                message = pageEmptyStateCopy.title,
                                subtitle = pageEmptyStateCopy.subtitle,
                            )
                        }
                    }
                }
            }
        }
        com.android.purebilibili.data.model.response.SearchType.LIVE -> {
            //  直播搜索结果
            LazyColumn(
                contentPadding = resultPadding.copy(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                state = activePageListState,
                modifier = Modifier
                    .responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                    .fillMaxSize()
                    .then(if (searchHazeEnabled) Modifier.hazeSourceCompat(state = hazeState) else Modifier)
            ) {
                itemsIndexed(
                    pageResultState.liveResults,
                    key = { index, liveItem ->
                        resolveSearchResultLazyItemKey(
                            searchType = SearchType.LIVE,
                            index = index,
                            numericKey = liveItem.roomid,
                            secondaryNumericKey = liveItem.uid
                        )
                    },
                    contentType = { _, _ -> "search_live_card" }
                ) { index, liveItem ->
                    LiveSearchResultCard(
                        item = liveItem,
                        appearance = genericResultCardAppearance,
                        onClick = { onLiveClick(liveItem.roomid, liveItem.title, liveItem.uname) }
                    )
                    if (targetSearchType == activeSearchType && index == pageResultState.liveResults.size - 3 && pageResultState.hasMoreResults && !pageResultState.isLoadingMore) {
                        LaunchedEffect(pageResultState.currentPage, targetSearchType) {
                            onLoadMore()
                        }
                    }
                }

                // [新增] 空状态提示
                if (!pageResultState.isSearching && pageResultState.liveResults.isEmpty() && pageResultState.error == null && pageEmptyStateCopy != null) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            com.android.purebilibili.core.ui.EmptyState(
                                message = pageEmptyStateCopy.title,
                                subtitle = pageEmptyStateCopy.subtitle,
                            )
                        }
                    }
                }

                if (pagePresentation.footer == SearchResultFooterMode.LOADING || pagePresentation.footer == SearchResultFooterMode.ERROR) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (pagePresentation.footer == SearchResultFooterMode.ERROR) {
                                SearchLoadMoreIndicator(
                                    error = pageResultState.loadMoreError,
                                    onRetry = onLoadMore
                                )
                            } else {
                                AdaptiveLoadingIndicator(size = 24.dp, strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
        }
        com.android.purebilibili.data.model.response.SearchType.LIVE_USER -> {
            LazyColumn(
                contentPadding = resultPadding.copy(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                state = activePageListState,
                modifier = Modifier
                    .responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                    .fillMaxSize()
                    .then(if (searchHazeEnabled) Modifier.hazeSourceCompat(state = hazeState) else Modifier)
            ) {
                itemsIndexed(
                    pageResultState.liveUserResults,
                    key = { index, item ->
                        resolveSearchResultLazyItemKey(
                            searchType = SearchType.LIVE_USER,
                            index = index,
                            numericKey = item.uid,
                            secondaryNumericKey = item.roomid
                        )
                    },
                    contentType = { _, _ -> "search_live_user_card" }
                ) { index, item ->
                    val target = resolveLiveUserSearchNavigationTarget(
                        roomId = item.roomid,
                        uid = item.uid,
                        isLive = item.isLive || item.liveStatus == 1,
                        title = item.uname,
                        uname = item.uname,
                    )
                    LiveUserSearchResultCard(
                        item = item,
                        appearance = genericResultCardAppearance,
                        target = target,
                        onClick = {
                            when (target) {
                                is SearchResultNavigationTarget.LiveRoom -> onLiveClick(target.roomId, target.title, target.uname)
                                is SearchResultNavigationTarget.Space -> onUpClick(target.mid)
                                else -> Unit
                            }
                        }
                    )
                    if (targetSearchType == activeSearchType && index == pageResultState.liveUserResults.size - 3 && pageResultState.hasMoreResults && !pageResultState.isLoadingMore) {
                        LaunchedEffect(pageResultState.currentPage, targetSearchType) {
                            onLoadMore()
                        }
                    }
                }

                if (pagePresentation.footer == SearchResultFooterMode.LOADING || pagePresentation.footer == SearchResultFooterMode.ERROR) {
                    item {
                        SearchLoadMoreIndicator(
                            error = pageResultState.loadMoreError,
                            onRetry = onLoadMore
                        )
                    }
                }
            }
        }
        com.android.purebilibili.data.model.response.SearchType.ARTICLE -> {
            SearchArticleResultGrid(
                pageResultState = pageResultState,
                pagePresentation = pagePresentation,
                pageEmptyStateCopy = pageEmptyStateCopy,
                targetSearchType = targetSearchType,
                activeSearchType = activeSearchType,
                activePageGridState = activePageGridState,
                appearance = appearance,
                genericResultCardAppearance = genericResultCardAppearance,
                hazeState = hazeState,
                resultPadding = resultPadding,
                resultChromePadding = resultChromePadding,
                onLoadMore = onLoadMore,
                onArticleClick = onArticleClick,
            )
        }
        com.android.purebilibili.data.model.response.SearchType.TOPIC -> {
            LazyColumn(
                contentPadding = resultPadding.copy(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                state = activePageListState,
                modifier = Modifier
                    .responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                    .fillMaxSize()
                    .then(if (searchHazeEnabled) Modifier.hazeSourceCompat(state = hazeState) else Modifier)
            ) {
                itemsIndexed(
                    pageResultState.topicResults,
                    key = { index, item ->
                        resolveSearchResultLazyItemKey(
                            searchType = SearchType.TOPIC,
                            index = index,
                            numericKey = item.topicId
                        )
                    },
                    contentType = { _, _ -> "search_topic_card" }
                ) { index, item ->
                    TopicSearchResultCard(
                        item = item,
                        appearance = genericResultCardAppearance,
                        onClick = {
                            if (item.topicId > 0L) onTopicClick(item.topicId)
                        }
                    )
                    if (targetSearchType == activeSearchType && index == pageResultState.topicResults.size - 3 && pageResultState.hasMoreResults && !pageResultState.isLoadingMore) {
                        LaunchedEffect(pageResultState.currentPage, targetSearchType) {
                            onLoadMore()
                        }
                    }
                }

                if (pagePresentation.footer == SearchResultFooterMode.LOADING || pagePresentation.footer == SearchResultFooterMode.ERROR) {
                    item {
                        SearchLoadMoreIndicator(
                            error = pageResultState.loadMoreError,
                            onRetry = onLoadMore
                        )
                    }
                }
            }
        }
        com.android.purebilibili.data.model.response.SearchType.PHOTO -> {
            LazyColumn(
                contentPadding = resultPadding.copy(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                state = activePageListState,
                modifier = Modifier
                    .responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                    .fillMaxSize()
                    .then(if (searchHazeEnabled) Modifier.hazeSourceCompat(state = hazeState) else Modifier)
            ) {
                itemsIndexed(
                    pageResultState.photoResults,
                    key = { index, item ->
                        resolveSearchResultLazyItemKey(
                            searchType = SearchType.PHOTO,
                            index = index,
                            numericKey = item.id,
                            secondaryNumericKey = item.mid
                        )
                    },
                    contentType = { _, _ -> "search_photo_card" }
                ) { index, item ->
                    PhotoSearchResultCard(
                        item = item,
                        appearance = genericResultCardAppearance
                    )
                    if (targetSearchType == activeSearchType && index == pageResultState.photoResults.size - 3 && pageResultState.hasMoreResults && !pageResultState.isLoadingMore) {
                        LaunchedEffect(pageResultState.currentPage, targetSearchType) {
                            onLoadMore()
                        }
                    }
                }

                if (pagePresentation.footer == SearchResultFooterMode.LOADING || pagePresentation.footer == SearchResultFooterMode.ERROR) {
                    item {
                        SearchLoadMoreIndicator(
                            error = pageResultState.loadMoreError,
                            onRetry = onLoadMore
                        )
                    }
                }
            }
        }
    }
}
}

@Composable
private fun SearchArticleResultGrid(
    pageResultState: SearchResultPageUiState,
    pagePresentation: SearchResultPresentation,
    pageEmptyStateCopy: SearchEmptyStateCopy?,
    targetSearchType: SearchType,
    activeSearchType: SearchType,
    activePageGridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    appearance: SearchResultPageAppearance,
    genericResultCardAppearance: SearchResultCardAppearance,
    hazeState: dev.chrisbanes.haze.HazeState,
    resultPadding: SearchResultListPadding,
    resultChromePadding: PaddingValues,
    onLoadMore: () -> Unit,
    onArticleClick: (Long, String) -> Unit,
) {
    val windowSizeClass = LocalWindowSizeClass.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val nativeMiuixGrid = com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()
    val singleColumn = appearance.singleColumn
    val homeSettings = appearance.homeSettings
    val homeFeedCardStyle = appearance.homeFeedCardStyle
    val searchLayoutPolicy = appearance.searchLayoutPolicy
    val searchHazeEnabled = appearance.searchHazeEnabled
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val actualGridColumns = resolveSearchVideoGridColumns(
            singleColumn = singleColumn,
            contentWidthDp = maxWidth.value.toInt(),
            fixedColumnCount = com.android.purebilibili.feature.home.resolveHomeFeedStoredColumnCount(
                widthSizeClass = windowSizeClass.widthSizeClass,
                compactColumnCount = homeSettings.effectiveGridColumnCountCompact,
                defaultColumnCount = homeSettings.effectiveGridColumnCountForWindow(windowSizeClass),
            ),
            cardWidthPreset = homeSettings.homeFeedCardWidthPreset,
            widthSizeClass = windowSizeClass.widthSizeClass,
        )
        val pinchColumnBounds = remember(windowSizeClass.widthSizeClass, maxWidth) {
            resolveHomeFeedPinchColumnBounds(
                widthSizeClass = windowSizeClass.widthSizeClass,
                contentWidthDp = maxWidth.value.toInt(),
            )
        }
        val gridColumnPreference = rememberFeedGridColumnPreference(
            settings = homeSettings,
            widthSizeClass = windowSizeClass.widthSizeClass,
            defaultColumns = actualGridColumns,
            bounds = if (singleColumn) 1..1 else pinchColumnBounds,
        )
        var isPinchPillVisible by remember { mutableStateOf(false) }
        var pinchPillDismissJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
        val haptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.MENUS)
        val requestedGridColumns = gridColumnPreference.columns
        val effectiveGridColumns = if (
            com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.shouldAvoidHinge
        ) {
            com.android.purebilibili.core.ui.adaptive.resolveHingeSafeFeedColumns(
                requestedGridColumns,
                maxWidth.value,
                homeSettings.homeFeedCardWidthPreset.minCardWidthDp ?: 180,
            )
        } else requestedGridColumns
        val articleGridCardLayout = remember(
            homeFeedCardStyle,
            nativeMiuixGrid,
            effectiveGridColumns,
            windowSizeClass.widthSizeClass,
        ) {
            resolveHomeFeedCardLayout(
                style = homeFeedCardStyle,
                gridColumns = effectiveGridColumns,
                widthSizeClass = windowSizeClass.widthSizeClass,
                nativeMiuix = nativeMiuixGrid,
            )
        }
        val articleCardWidthDp = resolveSearchGridCardWidthDp(
            availableWidthDp = maxWidth.value,
            minItemWidthDp = searchLayoutPolicy.resultGridMinItemWidthDp.toFloat(),
            horizontalPaddingDp = articleGridCardLayout.outerPaddingDp.toFloat(),
            spacingDp = articleGridCardLayout.itemSpacingDp.toFloat(),
            fixedColumnCount = effectiveGridColumns,
        )
        val articleCoverRequestSpec = remember(
            articleCardWidthDp,
            density.density,
            articleGridCardLayout.coverAspectRatio,
        ) {
            resolveHomeCoverRequestSpec(
                cardWidthDp = articleCardWidthDp,
                density = density.density,
                useLowQualityCover = false,
                coverAspectRatio = articleGridCardLayout.coverAspectRatio,
            )
        }
        val pinchHudBackdropSource = com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(
            isolateContentDrawing = true,
            recordingEnabled = isPinchPillVisible &&
                com.android.purebilibili.feature.home.components.refreshOverlayGlassEnabled() &&
                com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current,
        )
        val horizontalPadding = if (effectiveGridColumns == 1) 16.dp else articleGridCardLayout.outerPaddingDp.dp
        val verticalSpacing = if (effectiveGridColumns == 1) 12.dp else articleGridCardLayout.verticalItemSpacingDp.dp
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(effectiveGridColumns),
            state = activePageGridState,
            contentPadding = resultPadding.copy(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(articleGridCardLayout.itemSpacingDp.dp),
            verticalItemSpacing = verticalSpacing,
            modifier = Modifier
                .then(
                    if (effectiveGridColumns == 1) {
                        Modifier.responsiveContentWidth(maxWidth = resolveSearchSingleColumnResultMaxWidth())
                    } else {
                        Modifier
                    }
                )
                .fillMaxSize()
                .then(pinchHudBackdropSource.modifier)
                .homeFeedPinchZoom(
                    enabled = !singleColumn && homeSettings.gridColumnPinchEnabled,
                    currentColumns = effectiveGridColumns,
                    bounds = pinchColumnBounds,
                    onColumnsChange = { newColumns ->
                        gridColumnPreference.onChange(newColumns)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isPinchPillVisible = true
                        pinchPillDismissJob?.cancel()
                    },
                    onGestureEnd = { finalColumns ->
                        gridColumnPreference.onGestureEnd(finalColumns)
                        pinchPillDismissJob?.cancel()
                        pinchPillDismissJob = scope.launch {
                            kotlinx.coroutines.delay(1000)
                            isPinchPillVisible = false
                        }
                    },
                )
                .then(if (searchHazeEnabled) Modifier.hazeSourceCompat(state = hazeState) else Modifier),
        ) {
            itemsIndexed(
                pageResultState.articleResults,
                key = { index, articleItem ->
                    resolveSearchResultLazyItemKey(
                        searchType = SearchType.ARTICLE,
                        index = index,
                        numericKey = articleItem.id,
                    )
                },
                contentType = { _, _ -> "search_article_card" },
            ) { index, articleItem ->
                ArticleSearchResultCard(
                    item = articleItem,
                    appearance = genericResultCardAppearance,
                    onClick = { onArticleClick(articleItem.id, articleItem.title) },
                    gridColumns = effectiveGridColumns,
                    coverAspectRatio = articleGridCardLayout.coverAspectRatio,
                    coverRequestSpec = articleCoverRequestSpec,
                )
                if (targetSearchType == activeSearchType && index == pageResultState.articleResults.size - 3 && pageResultState.hasMoreResults && !pageResultState.isLoadingMore) {
                    LaunchedEffect(pageResultState.currentPage, targetSearchType) {
                        onLoadMore()
                    }
                }
            }

            if (!pageResultState.isSearching && pageResultState.articleResults.isEmpty() && pageResultState.error == null && pageEmptyStateCopy != null) {
                item(
                    key = "search_article_empty",
                    contentType = "search_article_empty",
                    span = StaggeredGridItemSpan.FullLine,
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 64.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        com.android.purebilibili.core.ui.EmptyState(
                            message = pageEmptyStateCopy.title,
                            subtitle = pageEmptyStateCopy.subtitle,
                        )
                    }
                }
            }

            if (pagePresentation.footer == SearchResultFooterMode.LOADING || pagePresentation.footer == SearchResultFooterMode.ERROR) {
                item(
                    key = "search_article_footer",
                    contentType = "search_article_footer",
                    span = StaggeredGridItemSpan.FullLine,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (pagePresentation.footer == SearchResultFooterMode.ERROR) {
                            SearchLoadMoreIndicator(
                                error = pageResultState.loadMoreError,
                                onRetry = onLoadMore,
                            )
                        } else {
                            AdaptiveLoadingIndicator(size = 24.dp, strokeWidth = 2.dp)
                        }
                    }
                }
            }
        }

        GridPinchColumnHudPill(
            visible = isPinchPillVisible,
            columns = effectiveGridColumns,
            backdrop = pinchHudBackdropSource.takeIf { it.isReady }?.backdrop,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(SearchResultPadding(resultChromePadding, extraTop = 16.dp)),
        )
    }
}

@Composable
private fun SearchCorrectionTipBanner(
    tip: com.android.purebilibili.data.model.response.SearchCorrectionTip,
    onSearchOriginalQuery: (String) -> Unit,
) {
    val summary = buildString {
        append(tip.prefix)
        append(tip.content)
        append(tip.suffix)
    }.trim()
    if (summary.isEmpty()) return
    com.android.purebilibili.core.ui.components.AppSurface(
        shape = AppShapes.container(ContainerLevel.Card),
        color = AppSurfaceTokens.cardContainer(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppText(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = AppContentColors.secondaryText(),
                modifier = Modifier.weight(1f),
            )
            if (tip.originalQuery.isNotBlank()) {
                AppText(
                    text = "仍要搜索「${tip.originalQuery}」",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(AppShapes.container(ContainerLevel.Tag))
                        .clickable { onSearchOriginalQuery(tip.originalQuery) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchExtraWordsRow(
    words: List<String>,
    onWordClick: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        words.take(10).forEach { word ->
            val shape = AppShapes.container(ContainerLevel.Tag)
            com.android.purebilibili.core.ui.components.AppSurface(
                shape = shape,
                color = AppSurfaceTokens.cardContainer(),
                modifier = Modifier
                    .clip(shape)
                    .clickable { onWordClick(word) },
            ) {
                AppText(
                    text = word,
                    style = com.android.purebilibili.core.ui.appCompactChipBaseTextStyle(),
                    color = AppContentColors.primaryText(),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchRelatedQueriesSection(
    queries: List<com.android.purebilibili.data.model.response.SearchRelatedQuery>,
    onQueryClick: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppText(
            text = "相关搜索",
            style = MaterialTheme.typography.titleSmall,
            color = AppContentColors.secondaryText(),
        )
        queries.take(10).chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems.forEach { item ->
                    val shape = AppShapes.container(ContainerLevel.Tag)
                    com.android.purebilibili.core.ui.components.AppSurface(
                        shape = shape,
                        color = AppSurfaceTokens.cardContainer(),
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .clickable { onQueryClick(item.query) },
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            AppText(
                                text = item.query,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AppContentColors.primaryText(),
                                maxLines = 1,
                            )
                            if (item.recommendReason.isNotBlank()) {
                                AppText(
                                    text = item.recommendReason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AppContentColors.secondaryText(),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ExternalVideoSearch(reason: SearchEmptyStateReason, type: SearchType, query: String) {
    val url = remember(reason, type, query) { externalVideoSearchUrl(reason, type, query) } ?: return
    val context = androidx.compose.ui.platform.LocalContext.current
    com.android.purebilibili.core.ui.components.AppTextButton(onClick = {
        try {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
        } catch (e: android.content.ActivityNotFoundException) {
            android.widget.Toast.makeText(context, "未找到可用浏览器", android.widget.Toast.LENGTH_SHORT).show()
        }
    }) { AppText("用必应搜索 B 站视频（将发送搜索词）") }
}

@Composable
private fun CreatorVideoRail(
    ownerMid: Long,
    relatedVideos: List<com.android.purebilibili.data.model.response.VideoItem>,
    creatorRelatedCardStyleConfig: com.android.purebilibili.feature.home.components.cards.VideoCardStyleConfig,
    spacing: androidx.compose.ui.unit.Dp,
    onVideoClick: (String, Long, String, Boolean) -> Unit,
    onCheeseClick: ((Long, Long) -> Unit)?,
    onBangumiClick: (Long) -> Unit,
    onWebClick: (String, String) -> Unit,
) {
    if (relatedVideos.isNotEmpty()) {
        com.android.purebilibili.core.ui.components.AppLazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                spacing,
            ),
        ) {
            itemsIndexed(
                items = relatedVideos,
                key = { index, video -> "${ownerMid}_${video.bvid}_$index" },
                contentType = { _, _ -> "creator_related_video" },
            ) { relatedIndex, video ->
                ElegantVideoCard(
                    video = video,
                    index = relatedIndex,
                    styleConfig = creatorRelatedCardStyleConfig,
                    highlightedTitle = rememberSearchHighlightedTitle(video),
                    modifier = Modifier.width(160.dp),
                ) { _, _ ->
                    when (
                        val target = resolveVideoSearchNavigationTarget(
                            bvid = video.bvid,
                            contentType = video.contentType,
                            navigationUrl = video.navigationUrl,
                            title = video.title,
                        )
                    ) {
                        is SearchResultNavigationTarget.Video -> {
                            com.android.purebilibili.core.util.AnalyticsHelper.logSearchResultClick(
                                position = relatedIndex,
                                resultSection = "creator_related"
                            )
                            onVideoClick(target.bvid, 0L, video.pic, video.resolveIsVerticalForNavigation())
                        }
                        is SearchResultNavigationTarget.Course -> onCheeseClick?.invoke(target.seasonId, target.epId)
                            ?: onBangumiClick(target.seasonId)
                        is SearchResultNavigationTarget.Web -> onWebClick(target.url, target.title)
                        else -> Unit
                    }
                }
            }
        }
    }
}
