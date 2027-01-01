package com.android.purebilibili.feature.list

import top.yukonga.miuix.kmp.blur.Backdrop
import androidx.compose.foundation.pager.PagerState
import com.android.purebilibili.data.model.response.FavFolder
import androidx.compose.runtime.MutableState
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.navigation.isTabSelectionInProgress
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.feature.home.effectiveGridColumnCountForWindow
import com.android.purebilibili.feature.home.effectiveGridColumnCountCompact
import com.android.purebilibili.feature.home.gridColumnPinchEnabled
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.navigation3.pageFreeDragNestedScroll
import com.android.purebilibili.core.ui.components.appActionWithFeedback

import com.android.purebilibili.core.ui.components.wallpaperMediaCardSurface
import com.android.purebilibili.core.ui.adaptive.adaptiveCardHoverEffect
import com.android.purebilibili.core.ui.adaptive.onSecondaryClick
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.rememberPlatformIcon

import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import com.android.purebilibili.navigation.animatePagerSelection
import com.android.purebilibili.core.ui.components.asyncStaggeredItemMotion
import com.android.purebilibili.core.ui.components.rememberAsyncListMotionPhase
import com.android.purebilibili.feature.home.GridPinchColumnHudPill
import com.android.purebilibili.feature.common.ListLoadError
import com.android.purebilibili.feature.download.BatchDownloadReportDialog
import com.android.purebilibili.feature.download.FeedBatchDownloadModalHost
import com.android.purebilibili.feature.download.FeedBatchDownloadReport
import com.android.purebilibili.feature.download.FeedDownloadVideo
import com.android.purebilibili.feature.download.summarizeBatchDownloadQueueResult
import com.android.purebilibili.feature.download.supportsBatchVideoDownload
import com.android.purebilibili.feature.home.rememberCollectionDetailGridColumnPreference
import com.android.purebilibili.feature.home.rememberFeedGridColumnPreference
import com.android.purebilibili.feature.home.homeFeedPinchZoom
import com.android.purebilibili.feature.home.resolveHomeFeedPinchColumnBounds
import com.android.purebilibili.feature.home.useHorizontalSingleColumnCard
import com.android.purebilibili.core.ui.components.AnimatedVideoListItem
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.appTabLabelFontSize
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppAssistChip
import com.android.purebilibili.core.ui.components.AppButton
import com.android.purebilibili.core.ui.components.AppCard
import com.android.purebilibili.core.ui.components.AppCardDefaults
import com.android.purebilibili.core.ui.components.AppCardShape
import com.android.purebilibili.core.ui.components.AppCardVariant
import com.android.purebilibili.core.ui.components.AppFilterChip
import com.android.purebilibili.core.ui.components.AppWindowAction
import com.android.purebilibili.core.ui.components.AppWindowActionMenu
import com.android.purebilibili.core.ui.components.AppLiquidAwareTabRow
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLiquidGlassBackToTopButton
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.core.ui.components.AppSwitch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.animate
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.unifiedBlur
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.Job
import androidx.compose.ui.platform.LocalContext // [New]
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity // [New]
import androidx.compose.ui.zIndex // [New]
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned // [New]
import androidx.compose.ui.layout.onPlaced
import com.android.purebilibili.core.store.SettingsManager // [New]
import com.android.purebilibili.core.store.CommonListHeaderCollapseMode
import com.android.purebilibili.core.store.HomeDurationStyle
import com.android.purebilibili.core.store.HomeFeedCardStyle
import com.android.purebilibili.core.store.SingleColumnCardStyle
import com.android.purebilibili.core.ui.blur.BlurStyles // [New]
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.blur.currentUnifiedBlurIntensity
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.adaptive.resolveDeviceUiProfile
import com.android.purebilibili.core.ui.adaptive.resolveEffectiveMotionTier
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.util.responsiveContentWidth

import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import com.android.purebilibili.core.ui.components.AppLazyVerticalStaggeredGrid as LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import com.android.purebilibili.core.ui.rememberCompatibleStaggeredGridState
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.DisposableEffect // [Fix] Missing import
import kotlinx.coroutines.launch // [Fix] Import
//  Material Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import com.android.purebilibili.core.ui.rememberAppRefreshIcon
import com.android.purebilibili.core.ui.components.AppFloatingToolbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppTopBar
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CardGiftcard
import com.android.purebilibili.feature.personal.MealtimeGachaSheet
import com.android.purebilibili.feature.personal.toMealtimeGachaCandidate
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.feature.home.LocalHomeScrollOffset
import com.android.purebilibili.core.ui.globalWallpaperAwareBackground
import com.android.purebilibili.core.ui.resolveGlobalWallpaperChromeColor

import com.android.purebilibili.core.ui.rememberAppChromeLiquidGlassEnabled
import com.android.purebilibili.core.ui.rememberAppTopChromePolicy
import com.android.purebilibili.core.ui.components.AppLiquidAwareSearchField
import com.android.purebilibili.core.ui.animation.DissolveAnimationPreset
import com.android.purebilibili.core.ui.animation.MaybeDissolvableVideoCard
import com.android.purebilibili.core.ui.animation.jiggleOnDissolve
import com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope
import com.android.purebilibili.core.ui.LocalSharedTransitionScope
import com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl
import com.android.purebilibili.core.ui.LocalSharedTransitionEnabled
import com.android.purebilibili.core.ui.rememberAppBackIcon
import com.android.purebilibili.core.ui.blur.recoverableBlurEnabled
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.ui.rememberBackToTopButtonEnabled
import com.android.purebilibili.core.ui.rememberAppBookmarkIcon
import com.android.purebilibili.core.ui.rememberAppFolderIcon
import com.android.purebilibili.core.ui.rememberAppHeadphonesIcon
import com.android.purebilibili.core.ui.transition.BiliPaiSharedElementKey
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.ui.skeleton.ContentVideoGridItemSkeleton
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.feature.home.components.cards.ElegantVideoCard
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.rememberResponsiveSpacing
import com.android.purebilibili.data.model.response.HistoryBusiness
import com.android.purebilibili.data.model.response.HistoryItem
import com.android.purebilibili.data.model.response.FavoriteSection
import com.android.purebilibili.data.model.response.FavoritePgcStatus
import com.android.purebilibili.data.model.response.FavoriteSearchScope
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.article.ArticleSharedElementSlot
import com.android.purebilibili.feature.article.resolveHistoryArticleCoverAspectRatio
import com.android.purebilibili.feature.article.resolveArticleSharedTransitionKey
import com.android.purebilibili.feature.home.components.BiliPaiImmersiveTopBar
import com.android.purebilibili.feature.home.components.shouldUseBiliPaiProgressiveTopBlur
import com.android.purebilibili.feature.space.SeasonSeriesDetailViewModel
import com.android.purebilibili.feature.space.FavoriteDetailSortOrder
import com.android.purebilibili.data.model.response.FavoriteInfo
import com.android.purebilibili.feature.video.player.ExternalPlaylistSource
import com.android.purebilibili.feature.video.player.PlayMode
import com.android.purebilibili.feature.video.player.PlaylistManager
import com.android.purebilibili.feature.video.player.PlaylistSession
import com.android.purebilibili.core.util.animateScrollToTop
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import com.android.purebilibili.core.ui.AppStatusPillBus
import com.android.purebilibili.core.ui.components.LocalAppBulletinController
import com.android.purebilibili.core.ui.components.showOrToast
import com.android.purebilibili.core.ui.AppDialogAction

internal enum class FavoriteContentMode {
    BASE_LIST,
    SINGLE_FOLDER,
    PAGER
}

private enum class FavoriteBrowseSection {
    OWNED,
    SUBSCRIBED
}

internal fun resolveFavoriteContentMode(
    isFavoritePage: Boolean,
    folderCount: Int
): FavoriteContentMode {
    if (!isFavoritePage) return FavoriteContentMode.BASE_LIST
    return when {
        folderCount > 1 -> FavoriteContentMode.PAGER
        folderCount == 1 -> FavoriteContentMode.SINGLE_FOLDER
        else -> FavoriteContentMode.BASE_LIST
    }
}

internal fun resolveFavoritePlayAllItems(
    mode: FavoriteContentMode,
    baseItems: List<VideoItem>,
    selectedFolderItems: List<VideoItem>,
    singleFolderItems: List<VideoItem>
): List<VideoItem> {
    val candidateItems = when (mode) {
        FavoriteContentMode.PAGER -> selectedFolderItems.ifEmpty { baseItems }
        FavoriteContentMode.SINGLE_FOLDER -> singleFolderItems.ifEmpty { baseItems }
        FavoriteContentMode.BASE_LIST -> baseItems
    }
    return candidateItems.filter { !it.isCollectionResource && it.bvid.isNotBlank() }
}

/** 将详情页选中的渲染键映射回可操作的收藏资源 id（aid），供批量移除/复制/移动使用。 */
internal fun resolveFavoriteDetailResourceIds(
    items: List<VideoItem>,
    keys: Set<String>,
    keyOf: (VideoItem) -> String,
): Set<Long> = items
    .filter { keyOf(it) in keys }
    .mapNotNull { video -> video.aid.takeIf { it > 0L } }
    .toSet()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommonListScreen(
    viewModel: BaseListViewModel,
    onBack: () -> Unit,
    onVideoClick: (String, Long, String, Boolean) -> Unit,
    onUpClick: ((Long) -> Unit)? = null,
    onRecapUpsClick: ((PersonalRecapWindow, PersonalVideoRecapStats) -> Unit)? = null,
    onOpenPersonalRecap: (() -> Unit)? = null,
    onOpenAiAnalysis: ((folderId: Long?) -> Unit)? = null,
    onCollectionClick: ((FavoriteCollectionRoute) -> Unit)? = null,
    onFavoriteFolderClick: ((Long, Long, String, String) -> Unit)? = null,
    onFavoriteBangumiClick: (Long) -> Unit = {},
    onFavoriteCheeseClick: ((Long) -> Unit)? = null,
    onFavoriteArticleClick: (Long, String) -> Unit = { _, _ -> },
    onFavoriteTopicClick: (Long) -> Unit = {},
    onFavoriteWebClick: (String, String) -> Unit = { _, _ -> },
    initialSearchQuery: String = "",
    initialFavoriteSearchScope: FavoriteSearchScope = FavoriteSearchScope.CURRENT_FOLDER,
    initialFavoriteSubscribed: Boolean = false,
    initialFavoriteSection: FavoriteSection = FavoriteSection.VIDEO,
    isSearchDestination: Boolean = false,
    onOpenSearchDestination: ((String, Boolean) -> Unit)? = null,
    listScopedSearchChannel: kotlinx.coroutines.channels.Channel<String>? = null,
    onPlayAllAudioClick: ((String, Long) -> Unit)? = null,
    onGoToLogin: (() -> Unit)? = null,
    globalHazeState: HazeState? = null, // [新增] 接收全局 HazeState
    scrollToTopChannel: Channel<Unit>? = null,
    favoriteCollectionSharedElementRoute: FavoriteCollectionRoute? = null,
    isCurrentPage: Boolean = true
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val accountIdentity by com.android.purebilibili.core.store.TokenManager.accountIdentity
        .collectAsStateWithLifecycle()
    val plugins by com.android.purebilibili.core.plugin.PluginManager.pluginsFlow.collectAsStateWithLifecycle()
    val aiAssistantEnabled = remember(plugins) {
        plugins.firstOrNull { it.plugin.id == com.android.purebilibili.core.plugin.BuiltinPluginIds.SETTINGS_ASSISTANT }?.enabled == true
    }
    // 手机保留个人列表单列；宽屏自动增列，手动列数与双指缩放仍优先。
    val personalListPage = viewModel is HistoryViewModel || viewModel is FavoriteViewModel
    val windowSizeClass = LocalWindowSizeClass.current
    val primaryGridState = rememberCompatibleStaggeredGridState()
    val subscribedFolderGridState = rememberCompatibleStaggeredGridState()
    val favoriteFolderListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val favoritePagerGridStates = remember { mutableStateMapOf<Int, androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState>() }
    val splitDetailGridStates = remember(accountIdentity) {
        mutableStateMapOf<Long, androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState>()
    }
    // 各分类在导航 entry 重挂载时恢复完整 lane 锚点，不能只保存在普通 remember 的映射中。
    val historyPagerGridStates = if (viewModel is HistoryViewModel) {
        HistoryContentFilter.entries.indices.associateWith { pageIndex ->
            androidx.compose.runtime.key(pageIndex) {
                rememberSaveable(
                    accountIdentity,
                    saver = com.android.purebilibili.core.ui.CompatibleStaggeredGridStateSaver,
                ) {
                    com.android.purebilibili.core.ui.createCompatibleStaggeredGridState()
                }
            }
        }
    } else emptyMap()

    // 📱 响应式布局参数
    // Fix: 手机端(Compact)使用较小的最小宽度以保证2列显示 (360dp / 170dp = 2.1 -> 2列)
    // 平板端(Expanded)使用较大的最小宽度以避免卡片过小
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.actionEvents.collect { message ->
            AppStatusPillBus.showOrToast(context, message)
        }
    }
    val density = LocalDensity.current
    val showOnlineCount by remember(context) { SettingsManager.getShowCardOnlineCount(context) }.collectAsStateWithLifecycle(initialValue = false
        )
    val homeSettings by remember(context) { SettingsManager.getHomeSettings(context) }.collectAsStateWithLifecycle(
        initialValue = remember { SettingsManager.getInitialHomeSettings() },
        context = kotlin.coroutines.EmptyCoroutineContext
    )
    val automaticListColumns = com.android.purebilibili.feature.personal.resolvePersonalListDefaultColumns(
        contentWidthDp = (windowSizeClass.widthDp.value - 32f).toInt(),
        compactColumns = if (personalListPage) 1 else 2,
        cardWidthPreset = homeSettings.homeFeedCardWidthPreset,
        widthSizeClass = windowSizeClass.widthSizeClass,
    )
    val isolateCollectionGrid = com.android.purebilibili.core.store.usesIndependentCollectionGrid(
        favoriteCollectionSharedElementRoute?.type,
    )
    val gridColumnBounds = resolveHomeFeedPinchColumnBounds(
        windowSizeClass.widthSizeClass, windowSizeClass.widthDp.value.toInt(),
    )
    val gridColumnPreference = if (isolateCollectionGrid) {
        rememberCollectionDetailGridColumnPreference(
            customizationEnabled = homeSettings.gridColumnCustomizationEnabled,
            widthSizeClass = windowSizeClass.widthSizeClass,
            automaticColumns = automaticListColumns,
            bounds = gridColumnBounds,
        )
    } else {
        rememberFeedGridColumnPreference(
            settings = homeSettings,
            widthSizeClass = windowSizeClass.widthSizeClass,
            defaultColumns = com.android.purebilibili.feature.home.resolveHomeFeedStoredColumnCount(
                windowSizeClass.widthSizeClass, homeSettings.effectiveGridColumnCountCompact, homeSettings.effectiveGridColumnCountForWindow(windowSizeClass),
            ).takeIf { it > 0 } ?: automaticListColumns,
            bounds = gridColumnBounds,
        )
    }
    val pinchListColumns = gridColumnPreference.columns
    val topChromePolicy = rememberAppTopChromePolicy()
    val liquidGlassEnabled = rememberAppChromeLiquidGlassEnabled(
        androidNativeEnabled = homeSettings.otherGlassEnabled,
    )
    val deviceUiProfile = remember(windowSizeClass.widthSizeClass) {
        resolveDeviceUiProfile(
            widthSizeClass = windowSizeClass.widthSizeClass
        )
    }
    val cardMotionTier = resolveEffectiveMotionTier(
        baseTier = deviceUiProfile.motionTier,
        animationEnabled = homeSettings.cardAnimationEnabled
    )
    val favoriteCollectionSharedTransitionEnabled =
        homeSettings.cardTransitionEnabled && LocalSharedTransitionEnabled.current

    // 列数共用行为由首页与列表设置控制。
    val columns = pinchListColumns
    val paneWidthDp = windowSizeClass.widthDp
    val commonListViewportWidthPx = with(density) {
        paneWidthDp.roundToPx()
    }
    val personalListColumns = columns
    val spacing = rememberResponsiveSpacing()
    val pinchColumnBounds = remember(windowSizeClass.widthSizeClass, paneWidthDp) {
        resolveHomeFeedPinchColumnBounds(
            widthSizeClass = windowSizeClass.widthSizeClass,
            contentWidthDp = paneWidthDp.value.toInt(),
        )
    }
    val pinchToZoomColumnsEnabled = homeSettings.gridColumnPinchEnabled

    //  [修复] 分页支持：收藏 + 历史记录 + 用户最近点赞
    val favoriteViewModel = viewModel as? FavoriteViewModel
    DisposableEffect(favoriteViewModel, isCurrentPage) {
        favoriteViewModel?.setPageActive(isCurrentPage)
        onDispose { favoriteViewModel?.setPageActive(false) }
    }
    val historyViewModel = viewModel as? HistoryViewModel
    DisposableEffect(historyViewModel, isCurrentPage) {
        historyViewModel?.setPageActive(isCurrentPage)
        onDispose { historyViewModel?.setPageActive(false) }
    }
    // 折叠选择属于历史页浏览状态，不随回顾 Lazy item 离开视口、搜索或批量管理而重置。
    var personalRecapExpanded by rememberSaveable(accountIdentity) { mutableStateOf(false) }
    val personalRecapEnabled: Boolean? = if (historyViewModel != null) {
        remember(context) { SettingsManager.getSubscriptionRecapEnabled(context) }
            .collectAsStateWithLifecycle(initialValue = null).value
    } else false
    val historyMemoryCardEnabled: Boolean? = if (historyViewModel != null) {
        remember(context) { SettingsManager.getHistoryMemoryCardEnabled(context) }
            .collectAsStateWithLifecycle(initialValue = null).value
    } else false
    val likedVideosViewModel = viewModel as? LikedVideosViewModel
    val isManagingLikes by likedVideosViewModel?.isManagingLikes?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) }
    val likedFavoriteFolders by likedVideosViewModel?.likedFavoriteFolders?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptyList()) }
    val isLoadingLikedFolders by likedVideosViewModel?.isLoadingLikedFolders?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) }
    val isLikedBatchModeState = rememberSaveable(accountIdentity) { mutableStateOf(false) }
    var isLikedBatchMode by isLikedBatchModeState
    var likedBatchRemove by rememberSaveable(accountIdentity) { mutableStateOf(false) }
    val selectedLikedKeysState = rememberSaveable(accountIdentity) { mutableStateOf(setOf<String>()) }
    var selectedLikedKeys by selectedLikedKeysState
    val pendingLikedRemoveState = rememberSaveable(accountIdentity) { mutableStateOf(false) }
    var pendingLikedRemove by pendingLikedRemoveState
    val showLikedFoldersState = rememberSaveable(accountIdentity) { mutableStateOf(false) }
    var showLikedFolders by showLikedFoldersState
    val selectedLikedFolderIdState = rememberSaveable(accountIdentity) { mutableStateOf<Long?>(null) }
    var selectedLikedFolderId by selectedLikedFolderIdState
    val seasonSeriesDetailViewModel = viewModel as? SeasonSeriesDetailViewModel
    val favoriteFolderInfo by seasonSeriesDetailViewModel?.favoriteFolderInfo?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf<FavoriteInfo?>(null) }
    val favoriteDetailSortOrder by seasonSeriesDetailViewModel?.favoriteDetailSortOrder?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(FavoriteDetailSortOrder.NEWEST_FIRST) }
    val sortTransitionScopeKey = remember(favoriteCollectionSharedElementRoute) {
        favoriteCollectionSharedElementRoute?.let { it.type to it.id } ?: Unit
    }
    var commonListSortRevision by remember(sortTransitionScopeKey) { mutableIntStateOf(0) }
    var commonListSortDirection by remember(sortTransitionScopeKey) { mutableIntStateOf(1) }
    val isFavoriteDetailManaging by seasonSeriesDetailViewModel?.isManagingState?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) }
    val isFavoriteDetailLoadingMore by seasonSeriesDetailViewModel?.isLoadingMoreState?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) }
    val canEditFavoriteDetail = (accountIdentity.mid ?: 0L) > 0L &&
        seasonSeriesDetailViewModel?.canEditFavoriteFolder == true
    val isFavoriteDetailBusy = state.isLoading || isFavoriteDetailLoadingMore || isFavoriteDetailManaging
    var showFavoriteDetailEditor by rememberSaveable(
        seasonSeriesDetailViewModel, accountIdentity.mid, accountIdentity.generation
    ) { mutableStateOf(false) }
    var showFavoriteResourceOrder by rememberSaveable(
        seasonSeriesDetailViewModel, seasonSeriesDetailViewModel?.favoriteOrderFolderId,
        accountIdentity.mid, accountIdentity.generation
    ) { mutableStateOf(false) }
    val likedVideosHasMore by likedVideosViewModel?.hasMoreState?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val likedVideosIsLoadingMore by likedVideosViewModel?.isLoadingMoreState?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val historyDeleteSession by historyViewModel?.deleteSession?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<HistoryDeleteSession?>(null) }
    val historyEntryVisible = top.yukonga.miuix.kmp.nav.core.LocalNavEntryContentVisible.current
    val historyVisualWorkActive = com.android.purebilibili.core.ui.rememberVisualWorkActive()
    val historySurfaceActive = historyEntryVisible && historyVisualWorkActive
    LaunchedEffect(historyViewModel, historySurfaceActive, historyDeleteSession != null) {
        if (historyViewModel != null && !historySurfaceActive && historyDeleteSession != null) {
            historyViewModel.finalizeActiveDeleteSessionImmediately()
        }
    }
    val isHistoryPaused by historyViewModel?.isHistoryPausedState?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val isHistoryManagementBusy by historyViewModel?.isHistoryManagementBusyState?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val isHistoryRefreshing by historyViewModel?.isRefreshingState?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val historyHasMore by historyViewModel?.hasMoreState?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val historyIsLoadingMore by historyViewModel?.isLoadingMoreState?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var historyContentFilter by rememberSaveable { androidx.compose.runtime.mutableStateOf(HistoryContentFilter.ALL) }
    var isHistoryBatchMode by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var selectedHistoryKeys by rememberSaveable { androidx.compose.runtime.mutableStateOf(setOf<String>()) }
    var showHistoryBatchDeleteConfirm by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var showHistoryClearConfirm by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var showHistoryDeleteViewedConfirm by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var pendingHistorySingleDeleteKey by rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var pendingFavoriteSingleRemove by remember { androidx.compose.runtime.mutableStateOf<Pair<VideoItem, Boolean>?>(null) }

    // 收藏夹详情页（SeasonSeriesDetail type=favorite）多选管理状态，对齐 PiliPlus fav_detail
    val isFavoriteDetailPage = seasonSeriesDetailViewModel?.isFavoriteDetail == true
    val canCopyFavoriteDetailResources = seasonSeriesDetailViewModel?.canCopyFavoriteResources == true
    val canManageFavoriteDetailResources = state.canRemoveItems &&
        seasonSeriesDetailViewModel?.canManageFavoriteResources == true
    val favoriteDetailRenderKey: (VideoItem) -> String = { video -> video.bvid.ifBlank { video.id.toString() } }
    val isFavoriteDetailBatchModeState = rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var isFavoriteDetailBatchMode by isFavoriteDetailBatchModeState
    val selectedFavoriteDetailKeysState = rememberSaveable { androidx.compose.runtime.mutableStateOf(setOf<String>()) }
    var selectedFavoriteDetailKeys by selectedFavoriteDetailKeysState
    var showFavoriteDetailRemoveConfirm by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val pendingFavoriteDetailTransferCopyState = rememberSaveable { androidx.compose.runtime.mutableStateOf<Boolean?>(null) }
    var pendingFavoriteDetailTransferCopy by pendingFavoriteDetailTransferCopyState
    val selectedFavoriteDetailTransferFolderIdState = rememberSaveable { androidx.compose.runtime.mutableStateOf<Long?>(null) }
    var selectedFavoriteDetailTransferFolderId by selectedFavoriteDetailTransferFolderIdState
    var pendingFavoriteDetailRemoveKeys by rememberSaveable { androidx.compose.runtime.mutableStateOf<Set<String>?>(null) }
    var commonListBatchDownloadRequest by remember {
        androidx.compose.runtime.mutableStateOf<List<FeedDownloadVideo>?>(null)
    }
    var commonListBatchDownloadTitle by remember {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    var commonListBatchDownloadGroupKey by remember {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    var commonListBatchDownloadGroupTitle by remember {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    var commonListBatchDownloadReport by remember {
        androidx.compose.runtime.mutableStateOf<FeedBatchDownloadReport?>(null)
    }
    fun launchCommonListBatchDownload(
        items: List<com.android.purebilibili.data.model.response.VideoItem>,
        dialogTitle: String?,
        groupKeyOverride: String? = null,
        groupTitleOverride: String? = null,
    ) {
        val videos = items
            .filter { it.supportsBatchVideoDownload() }
            .distinctBy { it.bvid }
            .map { FeedDownloadVideo(bvid = it.bvid, title = it.title) }
        if (videos.isNotEmpty()) {
            commonListBatchDownloadTitle = dialogTitle
            commonListBatchDownloadGroupKey = groupKeyOverride
            commonListBatchDownloadGroupTitle = groupTitleOverride
            commonListBatchDownloadRequest = videos
        } else {
            AppStatusPillBus.showOrToast(context, context.getString(R.string.pm_lst_no_cacheable_videos))
        }
    }
    LaunchedEffect(state.items, isFavoriteDetailBatchMode, canCopyFavoriteDetailResources, canManageFavoriteDetailResources) {
        if (!canCopyFavoriteDetailResources) {
            isFavoriteDetailBatchMode = false
            selectedFavoriteDetailKeys = emptySet()
            pendingFavoriteDetailTransferCopy = null
        }
        if (!canManageFavoriteDetailResources) {
            showFavoriteDetailRemoveConfirm = false
            pendingFavoriteDetailRemoveKeys = null
            if (pendingFavoriteDetailTransferCopy == false) pendingFavoriteDetailTransferCopy = null
        }
        if (!isFavoriteDetailPage) return@LaunchedEffect
        val validKeys = state.items
            .map(favoriteDetailRenderKey)
            .filter { it.isNotBlank() }
            .toSet()
        selectedFavoriteDetailKeys = selectedFavoriteDetailKeys.filter { it in validKeys }.toSet()
        if (isFavoriteDetailBatchMode && state.items.isEmpty()) {
            isFavoriteDetailBatchMode = false
            selectedFavoriteDetailKeys = emptySet()
        }
    }
    // 通用列表页（历史/收藏/最近点赞）使用独立的折叠开关，与首页顶栏折叠解耦
    val supportsCollapsibleCommonListHeader = (
        historyViewModel != null ||
            favoriteViewModel != null ||
            likedVideosViewModel != null ||
            isFavoriteDetailPage
    ) && homeSettings.commonListHeaderCollapseMode != CommonListHeaderCollapseMode.ALWAYS_VISIBLE
    val visibleHistoryItems = remember(state.items, historyContentFilter, historyViewModel) {
        if (historyViewModel == null) {
            state.items
        } else {
            filterHistoryItemsByContent(
                items = state.items,
                filter = historyContentFilter,
                resolveHistoryItem = { video ->
                    historyViewModel.getHistoryItem(historyViewModel.resolveHistoryLookupKey(video))
                }
            )
        }
    }

    HistoryFilterPagingEffects(
        historyViewModel, historyContentFilter, state, visibleHistoryItems.size,
        historyHasMore, historyIsLoadingMore, isCurrentPage,
    )

    LaunchedEffect(state.items, historyViewModel, isHistoryBatchMode) {
        if (historyViewModel == null) return@LaunchedEffect
        val validKeys = state.items
            .map(historyViewModel::resolveHistoryRenderKey)
            .filter { it.isNotBlank() }
            .toSet()
        selectedHistoryKeys = selectedHistoryKeys.filter { it in validKeys }.toSet()
        if (isHistoryBatchMode && state.items.isEmpty()) {
            isHistoryBatchMode = false
            selectedHistoryKeys = emptySet()
        }
        if (state.items.isEmpty()) {
            showHistoryClearConfirm = false
        }
    }

    // [Feature] BottomBar Scroll Hiding for CommonListScreen (History/Favorite)
    val setBottomBarVisible = com.android.purebilibili.core.ui.LocalSetBottomBarVisible.current
    val bottomBarChromeScrollOffset = LocalHomeScrollOffset.current
    val appNavigationSettings by remember(context) { SettingsManager.getAppNavigationSettings(context) }
        .collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.SettingsManager.getInitialAppNavigationSettings())
    val shouldAutoHideBottomBar = com.android.purebilibili.core.ui.shouldAutoHideBottomBarOnScroll(
        visibilityMode = appNavigationSettings.bottomBarVisibilityMode,
    )

    // 监听列表滚动实现底栏自动隐藏/显示（仅在 LaunchedEffect 内读写，避免逐像素触发快照与重组）
    val lastFirstVisibleItemRef = androidx.compose.runtime.remember { intArrayOf(0) }
    val lastScrollOffsetRef = androidx.compose.runtime.remember { intArrayOf(0) }
    // 分类 tab 行：下滑折叠隐藏，上滑/回顶重新出现
    var commonListTabsVisible by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }

    // 离开页面时恢复底栏显示
    DisposableEffect(Unit) {
        onDispose {
            setBottomBarVisible(true)
            bottomBarChromeScrollOffset.value = 0f
        }
    }

    // [Fix] Import for launch
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val headerSettleMotionSpec = AppMotionTokens.standardSpec<Float>()

    // 📁 [新增] 收藏夹切换 Tab
    val foldersState by favoriteViewModel?.folders?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(emptyList()) }
    val subscribedFoldersState by favoriteViewModel?.subscribedFolders?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(emptyList()) }
    val subscribedFolderProgressState by favoriteViewModel?.subscribedFolderProgressState?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf(FavoriteViewModel.SubscribedFolderProgressState())
        }
    val subscribedFolderActions by favoriteViewModel?.subscribedFolderActions?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptyMap<String, FavoriteViewModel.SubscribedFolderActionState>()) }
    val selectedFolderIndex by favoriteViewModel?.selectedFolderIndex?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val isFavoriteManaging by favoriteViewModel?.isFavoriteManagingState?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val isFavoriteCatalogRefreshing by favoriteViewModel?.isCatalogRefreshingState?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val favoriteSearchUiState by favoriteViewModel?.searchUiState?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(ListUiState()) }
    var favoriteBrowseSection by rememberSaveable(initialFavoriteSubscribed) {
        androidx.compose.runtime.mutableStateOf(
            if (initialFavoriteSubscribed) FavoriteBrowseSection.SUBSCRIBED
            else FavoriteBrowseSection.OWNED
        )
    }
    var showFavoriteCleanInvalidConfirm by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var showFavoriteDynamicShareConfirm by rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val favoriteUiState = rememberCommonListFavoriteUiState(
        favoriteViewModel = favoriteViewModel,
        initialFavoriteSection = initialFavoriteSection,
        initialSearchQuery = initialSearchQuery,
        foldersState = foldersState,
        accountIdentity = accountIdentity,
        favoriteBrowseSection = favoriteBrowseSection,
        isCurrentPage = isCurrentPage,
        onClearFavoriteCleanInvalidConfirm = { showFavoriteCleanInvalidConfirm = false },
    )
    var favoriteSection by favoriteUiState.favoriteSectionState
    val favoriteCategoryViewModel = favoriteUiState.favoriteCategoryViewModel
    val favoriteCategoryState = favoriteUiState.favoriteCategoryState
    val isFavoriteCategorySelectionMode = favoriteUiState.isFavoriteCategorySelectionMode
    val isFavoriteBatchModeState = favoriteUiState.isFavoriteBatchModeState
    var isFavoriteBatchMode by isFavoriteBatchModeState
    val selectedFavoriteResourceIdsState = favoriteUiState.selectedFavoriteResourceIdsState
    var selectedFavoriteResourceIds by selectedFavoriteResourceIdsState
    var showFavoriteBatchDeleteConfirm by favoriteUiState.showFavoriteBatchDeleteConfirmState
    val pendingFavoriteTransferCopyState = favoriteUiState.pendingFavoriteTransferCopyState
    var pendingFavoriteTransferCopy by pendingFavoriteTransferCopyState
    val showCreateFavoriteFolderState = favoriteUiState.showCreateFavoriteFolderState
    var showCreateFavoriteFolder by showCreateFavoriteFolderState
    val showMealtimeGachaState = favoriteUiState.showMealtimeGachaState
    var showMealtimeGacha by showMealtimeGachaState
    val favoriteFolderEditorTitleState = favoriteUiState.favoriteFolderEditorTitleState
    var favoriteFolderEditorTitle by favoriteFolderEditorTitleState
    val favoriteFolderEditorIntroState = favoriteUiState.favoriteFolderEditorIntroState
    var favoriteFolderEditorIntro by favoriteFolderEditorIntroState
    val favoriteFolderEditorPrivateState = favoriteUiState.favoriteFolderEditorPrivateState
    var favoriteFolderEditorPrivate by favoriteFolderEditorPrivateState
    var showFavoriteFolderDeleteConfirm by favoriteUiState.showFavoriteFolderDeleteConfirmState
    var isFavoriteFolderSelectionMode by favoriteUiState.isFavoriteFolderSelectionModeState
    var selectedFavoriteFolderIds by favoriteUiState.selectedFavoriteFolderIdsState
    val selectedFavoriteFolders = favoriteUiState.selectedFavoriteFolders
    val favoriteFolderPermissions = favoriteUiState.favoriteFolderPermissions
    val exitFavoriteFolderSelection = favoriteUiState.exitFavoriteFolderSelection
    val isSubscribedBrowse = favoriteUiState.isSubscribedBrowse
    var searchQuery by favoriteUiState.searchQueryState
    val canSearchFavoriteVideos = favoriteUiState.canSearchFavoriteVideos
    val shouldShowFavoriteSearchResults = favoriteUiState.shouldShowFavoriteSearchResults
    val loadMoreOwner = resolveCommonListLoadMoreOwner(
        isSubscribedBrowse = isSubscribedBrowse,
        hasFavoriteViewModel = favoriteViewModel != null,
        hasHistoryViewModel = historyViewModel != null,
        hasLikedVideosViewModel = likedVideosViewModel != null,
        hasSeasonSeriesDetailViewModel = seasonSeriesDetailViewModel != null
    )
    val isSeasonCollectionDetail = seasonSeriesDetailViewModel?.isSeasonCollectionDetail == true
    val shouldUseFavoritePlaybackQueue = shouldUseFavoriteExternalPlaylist(
        hasFavoriteViewModel = favoriteViewModel != null,
        isFavoriteDetail = seasonSeriesDetailViewModel?.isFavoriteDetail == true && !isSeasonCollectionDetail
    )
    val favoriteContentMode = resolveFavoriteContentMode(
        isFavoritePage = favoriteViewModel != null &&
            favoriteSection == FavoriteSection.VIDEO &&
            !isSubscribedBrowse,
        folderCount = foldersState.size
    )
    val selectedFolderUiState by favoriteViewModel
        ?.getFolderUiState(selectedFolderIndex)
        ?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(ListUiState()) }
    val singleFolderUiState by favoriteViewModel
        ?.getFolderUiState(0)
        ?.collectAsStateWithLifecycle()
        ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(ListUiState()) }
    val activeFavoriteItems = resolveFavoritePlayAllItems(
        mode = favoriteContentMode,
        baseItems = state.items,
        selectedFolderItems = selectedFolderUiState.items,
        singleFolderItems = singleFolderUiState.items
    ).takeUnless { isSubscribedBrowse }.orEmpty()
    LaunchedEffect(selectedFolderIndex, favoriteBrowseSection, favoriteSection) {
        isFavoriteBatchMode = false
        selectedFavoriteResourceIds = emptySet()
        pendingFavoriteTransferCopy = null
    }
    val toggleFavoriteResourceSelection: (Long) -> Unit = { resourceId ->
        if (resourceId > 0L) {
            selectedFavoriteResourceIds = if (resourceId in selectedFavoriteResourceIds) {
                selectedFavoriteResourceIds - resourceId
            } else {
                selectedFavoriteResourceIds + resourceId
            }
        }
    }
    val enterFavoriteBatchMode: (Long) -> Unit = { resourceId ->
        if (resourceId > 0L) {
            isFavoriteBatchMode = true
            selectedFavoriteResourceIds = selectedFavoriteResourceIds + resourceId
        }
    }
    // 返回收藏页时直接从已选文件夹恢复，避免先创建第 1 页再跨多页补间加载。
    val pagerState = rememberPagerState(
        initialPage = selectedFolderIndex.coerceIn(0, foldersState.lastIndex.coerceAtLeast(0))
    ) {
        if (favoriteViewModel != null && foldersState.size > 1) foldersState.size else 0
    }
    var hasSyncedFavoritePager by remember(pagerState) { mutableStateOf(false) }

    // 历史分类滑动 Pager：支持在屏幕中央左右手势滑动切换分类
    val historyFilters = remember { HistoryContentFilter.entries }
    val historyPagerState = rememberPagerState(
        initialPage = historyFilters.indexOf(historyContentFilter).coerceAtLeast(0)
    ) {
        historyFilters.size
    }

    var historyTabSwitchJob by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(historyPagerState, historyFilters) {
        androidx.compose.runtime.snapshotFlow {
            resolveSettledHistoryFilter(
                filters = historyFilters,
                settledPage = historyPagerState.settledPage,
                isScrollInProgress = historyPagerState.isScrollInProgress,
                isTabSelectionInProgress = historyPagerState.isTabSelectionInProgress,
            )
        }
            .distinctUntilChanged()
            .collect { targetFilter ->
                if (targetFilter != null && historyContentFilter != targetFilter) {
                    historyContentFilter = targetFilter
                    selectedHistoryKeys = emptySet()
                }
            }
    }

    val genericFavoriteCategoryGridState = com.android.purebilibili.core.ui.rememberCompatibleStaggeredGridState()
    val pgcGridState = if (favoriteViewModel != null) {
        rememberFavoritePgcGridState(
            section = favoriteSection,
            status = favoriteCategoryState?.pgcStatus ?: FavoritePgcStatus.WATCHING,
            accountMid = accountIdentity.mid,
            accountGeneration = accountIdentity.generation,
        )
    } else null
    val favoriteCategoryGridState = pgcGridState ?: genericFavoriteCategoryGridState
    val filteredOwnedFolders = remember(foldersState, searchQuery) {
        filterFavoriteFoldersByQuery(foldersState, searchQuery)
    }
    val listAdaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
    val useFavoriteSplit = favoriteViewModel != null &&
        favoriteSection == FavoriteSection.VIDEO &&
        !isSubscribedBrowse &&
        !shouldShowFavoriteSearchResults &&
        resolveUseFavoriteSplitMasterDetail(
            widthDp = windowSizeClass.widthDp.value.toInt(),
            heightSizeClass = windowSizeClass.heightSizeClass,
            isTabletop = listAdaptiveInfo.posture == com.android.purebilibili.core.util.AppFoldPosture.Tabletop,
            hasFolders = filteredOwnedFolders.isNotEmpty(),
            isSelectionMode = isFavoriteFolderSelectionMode,
            hasSearchQuery = searchQuery.isNotBlank(),
        )
    val activeSplitFolderIndex = selectedFolderIndex.coerceIn(0, foldersState.lastIndex.coerceAtLeast(0))
    val activeSplitFolder = foldersState.getOrNull(activeSplitFolderIndex)
    val activeSplitFolderMediaId = activeSplitFolder?.let(::resolveFavoriteFolderMediaId)
    val activeSplitDetailGridState = if (useFavoriteSplit && activeSplitFolderMediaId != null) {
        splitDetailGridStates.getOrPut(activeSplitFolderMediaId) {
            com.android.purebilibili.core.ui.createCompatibleStaggeredGridState()
        }
    } else null
    val scrollAndBackToTopState = rememberCommonListScrollAndBackToTopState(
        shouldAutoHideBottomBar = shouldAutoHideBottomBar,
        isAnyBatchOrSelectionMode = isFavoriteBatchMode || isHistoryBatchMode || isFavoriteDetailBatchMode || isFavoriteFolderSelectionMode || isLikedBatchMode,
        favoriteViewModel = favoriteViewModel,
        favoriteSection = favoriteSection,
        isSubscribedBrowse = isSubscribedBrowse,
        shouldShowFavoriteSearchResults = shouldShowFavoriteSearchResults,
        activeSplitDetailGridState = activeSplitDetailGridState,
        historyViewModel = historyViewModel,
        historyPagerCurrentPage = historyPagerState.currentPage,
        primaryGridState = primaryGridState,
        subscribedFolderGridState = subscribedFolderGridState,
        favoriteFolderListState = favoriteFolderListState,
        favoriteCategoryGridState = favoriteCategoryGridState,
        historyPagerGridStates = historyPagerGridStates,
        listCollapseModeProvider = { homeSettings.commonListHeaderCollapseMode },
        onCommonListTabsVisibleChange = { commonListTabsVisible = it },
        commonListTabsVisibleProvider = { commonListTabsVisible },
        lastFirstVisibleItemProvider = { lastFirstVisibleItemRef[0] },
        lastScrollOffsetProvider = { lastScrollOffsetRef[0] },
        onLastScrollPositionChange = { item, offset ->
            lastFirstVisibleItemRef[0] = item
            lastScrollOffsetRef[0] = offset
        },
        scrollToTopChannel = scrollToTopChannel,
    )
    val bottomOverlayPadding = scrollAndBackToTopState.bottomOverlayPadding
    val commonListBottomPadding = scrollAndBackToTopState.commonListBottomPadding
    val activeCommonListScrollState = scrollAndBackToTopState.activeCommonListScrollState
    val shouldShowBackToTop = scrollAndBackToTopState.shouldShowBackToTop
    suspend fun scrollCommonListToTop() = scrollAndBackToTopState.scrollToTop()
    CommonListReturnScrollAnchorEffect(
        isCurrentPage = isCurrentPage,
        accountGeneration = accountIdentity.generation,
        activeCommonListScrollState = activeCommonListScrollState,
    )

    // [Fix] 协程作用域 (用于 UI 事件触发的滚动)
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    // 双指缩放列数：换档震动 + HUD 胶囊提示
    val pinchColumnsUi = rememberCommonListPinchColumnsUi(
        coroutineScope = coroutineScope,
        onChangeColumn = gridColumnPreference.onChange,
        onGestureEndColumn = gridColumnPreference.onGestureEnd,
    )
    val pinchPillVisible = pinchColumnsUi.pillVisible
    val onPinchColumnsChange = pinchColumnsUi.onChange
    val onPinchColumnsEnd = pinchColumnsUi.onGestureEnd

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    // 🔍 搜索状态（searchQuery 已提前声明，供滚动状态与内容区按搜索态联动）
    var favoriteSearchScope by rememberSaveable {
        androidx.compose.runtime.mutableStateOf(initialFavoriteSearchScope)
    }
    var previousAccountMid by rememberSaveable { mutableStateOf(accountIdentity.mid) }
    var previousAccountGeneration by rememberSaveable {
        androidx.compose.runtime.mutableLongStateOf(accountIdentity.generation)
    }
    LaunchedEffect(accountIdentity) {
        if (previousAccountMid == accountIdentity.mid &&
            previousAccountGeneration == accountIdentity.generation
        ) return@LaunchedEffect
        // Persist ownership alongside SaveableStateProvider's restored search and management state.
        previousAccountMid = accountIdentity.mid
        previousAccountGeneration = accountIdentity.generation
        // Only account-owned browsing and management state resets; appearance remains unchanged.
        searchQuery = ""
        favoriteSearchScope = initialFavoriteSearchScope
        isHistoryBatchMode = false
        selectedHistoryKeys = emptySet()
        showHistoryBatchDeleteConfirm = false
        showHistoryClearConfirm = false
        showHistoryDeleteViewedConfirm = false
        pendingHistorySingleDeleteKey = null
        pendingFavoriteSingleRemove = null
        isFavoriteBatchMode = false
        selectedFavoriteResourceIds = emptySet()
        showFavoriteBatchDeleteConfirm = false
        pendingFavoriteTransferCopy = null
        showCreateFavoriteFolder = false
        showMealtimeGacha = false
        favoriteFolderEditorTitle = ""
        favoriteFolderEditorIntro = ""
        favoriteFolderEditorPrivate = false
        showFavoriteFolderDeleteConfirm = false
        showFavoriteCleanInvalidConfirm = false
        showFavoriteDynamicShareConfirm = false
        isFavoriteDetailBatchMode = false
        selectedFavoriteDetailKeys = emptySet()
        showFavoriteDetailRemoveConfirm = false
        pendingFavoriteDetailTransferCopy = null
        selectedFavoriteDetailTransferFolderId = null
        pendingFavoriteDetailRemoveKeys = null
        showFavoriteDetailEditor = false
        showFavoriteResourceOrder = false
        primaryGridState.scrollToItem(0)
        subscribedFolderGridState.scrollToItem(0)
        favoriteFolderListState.scrollToItem(0)
        genericFavoriteCategoryGridState.requestScrollToItem(0)
        favoritePagerGridStates.clear()
        splitDetailGridStates.clear()
        historyPagerGridStates.values.forEach { it.requestScrollToItem(0) }
    }
    LaunchedEffect(listScopedSearchChannel) {
        listScopedSearchChannel?.receiveAsFlow()?.collect { query ->
            searchQuery = query
        }
    }
    LaunchedEffect(
        searchQuery,
        favoriteSearchScope,
        isSearchDestination,
        canSearchFavoriteVideos,
        shouldShowFavoriteSearchResults,
        favoriteViewModel,
        historyViewModel,
        isCurrentPage,
        accountIdentity,
    ) {
        if (!isCurrentPage) return@LaunchedEffect
        when {
            canSearchFavoriteVideos -> {
                // 搜索目标页沿用用户选中的范围；底栏 scoped 搜索固定查全部视频收藏夹。
                val scope = resolveFavoriteVideoSearchScope(
                    isSearchDestination = isSearchDestination,
                    selectedScope = favoriteSearchScope,
                )
                if (shouldShowFavoriteSearchResults) {
                    kotlinx.coroutines.delay(350)
                }
                // 空白词不做防抖，直接交给 searchVideos 的清空分支重置上一次结果。
                favoriteViewModel?.searchVideos(searchQuery, scope)
            }
            historyViewModel != null -> {
                kotlinx.coroutines.delay(350)
                historyViewModel.searchHistory(searchQuery)
            }
        }
    }
    // [New] 动态顶栏高度测量：始终使用展开态高度作为列表顶部留白，避免折叠滚动每帧布局回写组合。
    var headerHeightPx by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var fixedTopBarHeightPx by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val headerHeightDp = with(LocalDensity.current) { headerHeightPx.toDp() }
    val commonListHeaderCollapseMode = homeSettings.commonListHeaderCollapseMode
    val commonListHeaderCollapseEnabled = supportsCollapsibleCommonListHeader &&
        commonListHeaderCollapseMode != CommonListHeaderCollapseMode.ALWAYS_VISIBLE
    // 历史页始终保留状态栏位置；竖屏播放器隐藏系统栏时，返回背景不能跟着收缩。
    // 顶栏与折叠边界共用此值，玻璃、MD3 和 Miuix 均不随系统栏显隐改变列表起点。
    val commonListStatusBarInsets = if (historyViewModel != null) {
        WindowInsets.statusBarsIgnoringVisibility
    } else {
        WindowInsets.statusBars
    }
    val statusBarHeightPx = with(LocalDensity.current) {
        commonListStatusBarInsets.asPaddingValues().calculateTopPadding().toPx()
    }
    val headerCollapseCoordinator = rememberCommonListHeaderCollapseCoordinator(
        scope = scope,
        headerSettleMotionSpec = headerSettleMotionSpec,
        supportsCollapsibleCommonListHeader = supportsCollapsibleCommonListHeader,
        commonListHeaderCollapseMode = commonListHeaderCollapseMode,
        commonListHeaderCollapseEnabled = commonListHeaderCollapseEnabled,
        headerHeightPx = headerHeightPx,
        statusBarHeightPx = statusBarHeightPx,
        activeCommonListScrollState = activeCommonListScrollState,
        bottomBarChromeScrollOffset = bottomBarChromeScrollOffset,
        shouldAutoHideBottomBar = shouldAutoHideBottomBar,
        isCurrentPage = isCurrentPage,
        setBottomBarVisible = setBottomBarVisible,
        favoriteContentMode = favoriteContentMode,
        pagerState = pagerState,
        historyViewModel = historyViewModel,
        isHistoryManagementBusy = isHistoryManagementBusy,
        historyPagerState = historyPagerState,
        isSubscribedBrowse = isSubscribedBrowse,
        favoritePagerGridStatesSize = favoritePagerGridStates.size,
    )
    val commonListHeaderOffsetPxState = headerCollapseCoordinator.headerOffsetPxState
    val bottomBarScrollHideConnection = headerCollapseCoordinator.bottomBarScrollHideConnection
    val commonListHeaderScrollConnection = headerCollapseCoordinator.headerScrollConnection

    // [Feature] Header Blur Optimization
    val isHeaderBlurEnabled = remember(homeSettings) {
        resolveCommonListHeaderBlurEnabled(
            homeSettings = homeSettings,
        )
    }
    val isProgressiveTopBlurEnabled =
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.progressiveTopBlurEnabled
    val isProgressiveTopFadeEnabled =
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.progressiveTopFadeEnabled
    // 实色列表不创建背景采样；玻璃和普通顶栏模糊分别按需保留各自 source。
    val localHazeState = if (isHeaderBlurEnabled &&
        shouldAllowRenderEffectBackedHazeEffect(android.os.Build.VERSION.SDK_INT) &&
        !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    ) {
        com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState()
    } else {
        null
    }
    val loadingChromeContent = when {
        isSubscribedBrowse -> subscribedFolderProgressState.isLoadingMore && subscribedFoldersState.isEmpty()
        shouldShowFavoriteSearchResults ->
            favoriteSearchUiState.isLoading && favoriteSearchUiState.items.isEmpty()
        favoriteViewModel != null -> state.isLoading && foldersState.isEmpty()
        else -> state.isLoading && state.items.isEmpty()
    }
    val commonListChromeSource = if (isProgressiveTopBlurEnabled || liquidGlassEnabled) {
        com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(
            progressiveTopBlur = isProgressiveTopBlurEnabled && !isHeaderBlurEnabled,
        )
    } else {
        null
    }
    val commonListChromeBackdrop = commonListChromeSource?.takeIf {
        !loadingChromeContent && it.canDrawTopChrome
    }?.backdrop
    val videoCardAppearance = remember(homeSettings, liquidGlassEnabled) {
        resolveCommonListVideoCardAppearance(
            homeSettings = homeSettings,
            liquidGlassEnabled = liquidGlassEnabled,
        )
    }
    val favoriteHeaderLayout = remember(topChromePolicy) {
        resolveCommonListFavoriteHeaderLayout(
            topChromePolicy = topChromePolicy,
        )
    }
    val historyFilterChrome = remember(homeSettings, topChromePolicy) {
        resolveHistoryFilterTabChromeSpec(
            homeSettings = homeSettings,
            topChromePolicy = topChromePolicy,
        )
    }
    val historyUsesFloatingLiquidDocks = shouldUseFloatingCommonListHeaderChrome(
        isHistoryPage = historyViewModel != null,
        isFavoritePage = favoriteViewModel != null,
        globalLiquidGlassReuseEnabled = historyFilterChrome.useLiquidDock,
    )
    val blurIntensity = currentUnifiedBlurIntensity()
    val backgroundAlpha = BlurStyles.getBackgroundAlpha(blurIntensity)
    val headerBackgroundAlpha = if (favoriteViewModel != null) {
        (backgroundAlpha * favoriteHeaderLayout.headerBackgroundAlphaMultiplier).coerceIn(0f, 1f)
    } else {
        backgroundAlpha
    }
    val globalWallpaperVisible = LocalGlobalWallpaperBackdropVisible.current
    val shouldUseHeaderLocalBlur = shouldUseCommonListHeaderLocalBlur(
        headerBlurEnabled = isHeaderBlurEnabled,
        globalWallpaperVisible = globalWallpaperVisible
    )
    val headerBackgroundColor = resolveGlobalWallpaperChromeColor(
        requestedColor = AppSurfaceTokens.groupedListContainer().copy(
            alpha = if (isHeaderBlurEnabled) headerBackgroundAlpha else 1f
        ),
        defaultBackgroundColor = AppSurfaceTokens.background(),
        defaultSurfaceColor = AppSurfaceTokens.surface(),
        globalWallpaperVisible = globalWallpaperVisible
    )

    // 决定顶栏背景 (使用私有的 localHazeState)
    val progressiveHeaderRequested = shouldUseBiliPaiProgressiveTopBlur(
        enabled = isProgressiveTopBlurEnabled && !isHeaderBlurEnabled,
        hasBackdrop = true,
    ) && !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    val useProgressiveHeaderBlur = progressiveHeaderRequested && commonListChromeBackdrop != null
    val headerBlurActive = shouldUseHeaderLocalBlur &&
        localHazeState?.let { recoverableBlurEnabled(it) } == true &&
        !useProgressiveHeaderBlur
    val commonListScrollUnderHeader = shouldScrollCommonListUnderHeader(
        isHistoryPage = historyViewModel != null,
        headerCollapseEnabled = commonListHeaderCollapseEnabled,
        captureScrollableContent = progressiveHeaderRequested,
    )
    val topBarBackgroundModifier = if (useProgressiveHeaderBlur || (isProgressiveTopFadeEnabled && !isHeaderBlurEnabled)) {
        Modifier.fillMaxWidth()
    } else if (historyUsesFloatingLiquidDocks) {
        // 悬浮 Dock 必须直接采样下方列表；整块顶栏背景会把动态折射退化成纯色壳。
        Modifier.fillMaxWidth()
    } else if (headerBlurActive) {
        Modifier
            .fillMaxWidth()
            .unifiedBlur(
                hazeState = requireNotNull(localHazeState),
                surfaceType = BlurSurfaceType.HEADER
            )
            .background(headerBackgroundColor)
    } else {
        Modifier
            .fillMaxWidth()
            .background(headerBackgroundColor)
    }

    val playFavoriteVideo: (List<VideoItem>, String, Long, String, Int?, Boolean) -> Unit =
        { items, bvid, cid, coverUrl, folderIndex, playAllAudio ->
            fun startPlayback(playlistItems: List<VideoItem>): PlaylistSession? {
                val externalPlaylist = buildExternalPlaylistFromFavorite(
                    items = playlistItems,
                    clickedBvid = bvid
                )
                val playlistSession = externalPlaylist?.let { playlist ->
                    PlaylistManager.setExternalPlaylist(
                        playlist.playlistItems,
                        playlist.startIndex,
                        source = ExternalPlaylistSource.FAVORITE
                    ).also { PlaylistManager.setPlayMode(PlayMode.SEQUENTIAL) }
                }
                val isVertical = playlistItems.firstOrNull { it.bvid == bvid }?.isVertical ?: false
                if (playAllAudio) {
                    onPlayAllAudioClick?.invoke(bvid, cid)
                        ?: onVideoClick(bvid, cid, coverUrl, isVertical)
                } else {
                    onVideoClick(bvid, cid, coverUrl, isVertical)
                }
                return playlistSession
            }
            if (favoriteViewModel != null && folderIndex != null) {
                val playlistSession = startPlayback(items)
                if (playlistSession != null) {
                    favoriteViewModel.loadAllForPlayback(folderIndex) { allItems ->
                        buildExternalPlaylistFromFavorite(allItems)?.let { playlist ->
                            PlaylistManager.addAllToPlaylistIfCurrent(
                                items = playlist.playlistItems,
                                session = playlistSession,
                            )
                        }
                    }
                }
            } else {
                startPlayback(items)
            }
        }

    AppScaffold(
        modifier = Modifier
            .nestedScroll(bottomBarScrollHideConnection)
            .nestedScroll(commonListHeaderScrollConnection)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBarBlurHandledExternally = true,
        topBarIconBackdropSource = commonListChromeSource,
        containerColor = if (globalWallpaperVisible) {
            Color.Transparent
        } else {
            AppSurfaceTokens.groupedListContainer()
        }
    ) { scaffoldPadding ->
        // 遮挡铰链时整页内容落入最大安全区，软折痕允许跨越（与首页/动态/搜索一致）。
        com.android.purebilibili.core.ui.adaptive.AppHingeSafeContent(
            modifier = Modifier.fillMaxSize(),
        ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. 底层：内容区域
            // [Haze Audit] 全局源已在 AppNavigation 根层提供，这里仅保留本地源
            // 无全局壁纸时铺满 grouped 底色，避免 header blur 采到空洞；全局壁纸开启后
            // 改为半透明保护色，让根层壁纸透出来。
            val contentModifier = Modifier
                .fillMaxSize()
                .then(
                    commonListChromeSource?.modifier ?: Modifier
                )
                .then(
                    if (localHazeState != null &&
                        com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current
                    ) {
                        Modifier.hazeSourceCompat(state = localHazeState)
                    } else {
                        Modifier
                    }
                )
                .globalWallpaperAwareBackground(AppSurfaceTokens.groupedListContainer())

            Box(modifier = contentModifier) {
                if (shouldShowFavoriteSearchResults && favoriteViewModel != null) {
                    CommonListContent(
                        allowAutomaticLoadMore = isCurrentPage,
                        items = favoriteSearchUiState.items,
                        isLoading = favoriteSearchUiState.isLoading,
                        error = favoriteSearchUiState.error,
                        searchQuery = "",
                        columns = personalListColumns,
                        singleColumnCardStyle = homeSettings.singleColumnCardStyle,
                        isFavoritePersonalList = true,
                        // 搜索结果与历史页搜索结果共用同一套卡片组件。
                        useSearchResultCard = true,
                        spacing = spacing.medium,
                        padding = PaddingValues(top = headerHeightDp, bottom = commonListBottomPadding),
                        scrollUnderHeader = commonListScrollUnderHeader,
                        cardAnimationEnabled = homeSettings.cardAnimationEnabled,
                        cardTransitionEnabled = homeSettings.cardTransitionEnabled,
                        cardMotionTier = cardMotionTier,
                        showOnlineCount = showOnlineCount,
                        videoCardAppearance = videoCardAppearance,
                        onVideoClick = { bvid, cid, coverUrl, isVertical ->
                            onVideoClick(bvid, cid, coverUrl, isVertical)
                        },
                        onCollectionClick = onCollectionClick,
                        onRetry = {
                            favoriteViewModel.searchVideos(
                                searchQuery,
                                resolveFavoriteVideoSearchScope(
                                    isSearchDestination = isSearchDestination,
                                    selectedScope = favoriteSearchScope,
                                ),
                            )
                        },
                        loadMoreError = favoriteSearchUiState.loadMoreError,
                        onRetryLoadMore = { favoriteViewModel.loadMoreSearchVideos(retry = true) },
                        onLoadMore = { favoriteViewModel.loadMoreSearchVideos() },
                        onUnfavorite = { pendingFavoriteSingleRemove = it to true },
                        onGoToLogin = if (accountIdentity.mid == null) onGoToLogin else null,
                        onUpClick = onUpClick,
                        gridState = primaryGridState,
                        pinchEnabled = pinchToZoomColumnsEnabled,
                        pinchBounds = pinchColumnBounds,
                        onPinchColumnsChange = onPinchColumnsChange,
                        onPinchColumnsEnd = onPinchColumnsEnd,
                    )
                } else if (favoriteCategoryViewModel != null && favoriteCategoryState != null) {
                    FavoriteCategoryRoute(
                        viewModel = favoriteCategoryViewModel,
                        state = favoriteCategoryState,
                        pageActive = isCurrentPage,
                        query = searchQuery,
                        contentPadding = PaddingValues(
                            top = headerHeightDp,
                            bottom = commonListBottomPadding,
                        ),
                        onBangumiClick = onFavoriteBangumiClick,
                        onArticleClick = onFavoriteArticleClick,
                        onTopicClick = onFavoriteTopicClick,
                        onWebClick = onFavoriteWebClick,
                        onCheeseClick = onFavoriteCheeseClick,
                        gridState = favoriteCategoryGridState,
                    )
                } else if (isSubscribedBrowse) {
                    val favoriteVm = requireNotNull(favoriteViewModel)
                    FavoriteSubscribedFolderList(
                        allowAutomaticLoadMore = isCurrentPage,
                        folders = subscribedFoldersState,
                        searchQuery = searchQuery,
                        padding = PaddingValues(
                            top = headerHeightDp,
                            bottom = commonListBottomPadding
                        ),
                        gridState = subscribedFolderGridState,
                        spacing = spacing.medium,
                        hasMore = subscribedFolderProgressState.hasMore,
                        isLoadingMore = subscribedFolderProgressState.isLoadingMore,
                        error = subscribedFolderProgressState.error,
                        actions = subscribedFolderActions,
                        onRetry = { favoriteVm.retrySubscribedFolders() },
                        onToggleSubscription = { favoriteVm.toggleSubscribedFolderSubscription(it) },
                        transitionEnabled = favoriteCollectionSharedTransitionEnabled,
                        onLoadMore = { favoriteVm.loadMoreSubscribedFolders() },
                        onFolderClick = { folder ->
                            val collectionRoute = resolveSubscribedFavoriteFolderRoute(folder)
                            if (collectionRoute != null) {
                                onCollectionClick?.invoke(collectionRoute)
                            } else {
                                val target = favoriteFolderDetailKey(folder)
                                onFavoriteFolderClick?.invoke(target.id, target.mid, target.title, target.ownerName)
                            }
                        }
                    )
                } else if (favoriteViewModel != null) {
                    val activeFolderIndex = activeSplitFolderIndex
                    val activeFolder = activeSplitFolder
                    val activeFolderMediaId = activeSplitFolderMediaId
                    LaunchedEffect(useFavoriteSplit, activeFolderIndex, selectedFolderIndex, foldersState.size) {
                        if (useFavoriteSplit && activeFolderIndex in foldersState.indices) {
                            if (activeFolderIndex != selectedFolderIndex) {
                                favoriteViewModel.switchFolder(activeFolderIndex)
                            }
                            favoriteViewModel.loadFolder(activeFolderIndex)
                        }
                    }
                    AdaptivePullToRefreshBox(
                        isRefreshing = isFavoriteCatalogRefreshing,
                        onRefresh = { favoriteViewModel.refreshFavoriteCatalogAndActiveFolder() },
                        enabled = isCurrentPage && !isFavoriteManaging && !isFavoriteFolderSelectionMode,
                        indicatorTopInset = headerHeightDp,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                    FavoriteFolderMasterDetailLayout(
                        useSplitLayout = useFavoriteSplit,
                        activeFolder = activeFolder,
                        padding = PaddingValues(top = headerHeightDp, bottom = commonListBottomPadding),
                        onOpenFullFolderDetail = { folder ->
                            val target = favoriteFolderDetailKey(folder)
                            onFavoriteFolderClick?.invoke(target.id, target.mid, target.title, target.ownerName)
                        },
                        onListenAll = if (selectedFolderUiState.items.any { !it.isCollectionResource && it.bvid.isNotBlank() }) {
                            {
                                val first = selectedFolderUiState.items.firstOrNull { !it.isCollectionResource && it.bvid.isNotBlank() }
                                if (first != null) {
                                    playFavoriteVideo(
                                        selectedFolderUiState.items,
                                        first.bvid,
                                        first.cid,
                                        first.pic,
                                        activeFolderIndex,
                                        true,
                                    )
                                }
                            }
                        } else null,
                        listContent = {
                            FavoriteFolderCardList(
                                folders = filteredOwnedFolders,
                                subscribedFoldersCount = subscribedFoldersState.size,
                                searchQuery = searchQuery,
                                padding = PaddingValues(top = headerHeightDp, bottom = commonListBottomPadding),
                                transitionEnabled = homeSettings.cardTransitionEnabled,
                                listState = favoriteFolderListState,
                                selectionMode = isFavoriteFolderSelectionMode,
                                selectedMediaIds = selectedFavoriteFolderIds,
                                selectionEnabled = !isFavoriteManaging,
                                activeFolderMediaId = activeFolderMediaId,
                                compactPane = useFavoriteSplit,
                                onToggleSelection = { folder ->
                                    val id = resolveFavoriteFolderMediaId(folder)
                                    selectedFavoriteFolderIds = if (id in selectedFavoriteFolderIds) {
                                        selectedFavoriteFolderIds - id
                                    } else selectedFavoriteFolderIds + id
                                },
                                onStartSelection = { folder ->
                                    isFavoriteFolderSelectionMode = true
                                    selectedFavoriteFolderIds = selectedFavoriteFolderIds + resolveFavoriteFolderMediaId(folder)
                                },
                                onFolderClick = { folder ->
                                    val clickedIndex = foldersState.indexOfFirst {
                                        resolveFavoriteFolderMediaId(it) == resolveFavoriteFolderMediaId(folder)
                                    }
                                    if (useFavoriteSplit && clickedIndex >= 0) {
                                        if (clickedIndex != activeFolderIndex) {
                                            favoriteViewModel.switchFolder(clickedIndex)
                                            favoriteViewModel.loadFolder(clickedIndex)
                                        } else {
                                            coroutineScope.launch {
                                                activeSplitDetailGridState?.animateScrollToTop()
                                            }
                                        }
                                    } else {
                                        val target = favoriteFolderDetailKey(folder)
                                        onFavoriteFolderClick?.invoke(target.id, target.mid, target.title, target.ownerName)
                                    }
                                },
                                onSubscribedClick = {
                                    favoriteBrowseSection = FavoriteBrowseSection.SUBSCRIBED
                                    isFavoriteBatchMode = false
                                    selectedFavoriteResourceIds = emptySet()
                                    searchQuery = ""
                                },
                                onCoverPrefetch = { candidates ->
                                    favoriteViewModel.ensureFavoriteFolderCovers(candidates)
                                },
                            )
                        },
                        detailContent = { detailColumns, detailPaneWidthDp, detailPadding ->
                            key(activeFolderMediaId) {
                                val splitDetailGridState = activeSplitDetailGridState
                                    ?: rememberCompatibleStaggeredGridState()
                                CommonListContent(
                                    allowAutomaticLoadMore = isCurrentPage,
                                    items = selectedFolderUiState.items,
                                    isLoading = selectedFolderUiState.isLoading,
                                    error = selectedFolderUiState.error,
                                    loadMoreError = selectedFolderUiState.loadMoreError,
                                    searchQuery = "",
                                    columns = detailColumns,
                                    containerWidthDp = detailPaneWidthDp,
                                    singleColumnCardStyle = homeSettings.singleColumnCardStyle,
                                    isFavoritePersonalList = true,
                                    spacing = spacing.medium,
                                    padding = detailPadding,
                                    scrollUnderHeader = false,
                                    cardAnimationEnabled = homeSettings.cardAnimationEnabled,
                                    cardTransitionEnabled = homeSettings.cardTransitionEnabled,
                                    cardMotionTier = cardMotionTier,
                                    showOnlineCount = showOnlineCount,
                                    videoCardAppearance = videoCardAppearance,
                                    onVideoClick = { bvid, cid, coverUrl, isVertical ->
                                        playFavoriteVideo(
                                            selectedFolderUiState.items,
                                            bvid,
                                            cid,
                                            coverUrl,
                                            activeFolderIndex,
                                            false,
                                        )
                                    },
                                    onCollectionClick = onCollectionClick,
                                    onRetry = { favoriteViewModel.loadFolder(activeFolderIndex) },
                                    onRetryLoadMore = {
                                        favoriteViewModel.loadMoreForFolder(activeFolderIndex, retry = true)
                                    },
                                    onLoadMore = { favoriteViewModel.loadMoreForFolder(activeFolderIndex) },
                                    onUnfavorite = if (selectedFolderUiState.canRemoveItems) {
                                        { pendingFavoriteSingleRemove = it to false }
                                    } else {
                                        null
                                    },
                                    onGoToLogin = if (accountIdentity.mid == null) onGoToLogin else null,
                                    onUpClick = onUpClick,
                                    gridState = splitDetailGridState,
                                )
                            }
                        },
                    )
                    }
                } else {
                    if (historyViewModel != null) {
                        HorizontalPager(
                            state = historyPagerState,
                            userScrollEnabled = false,
                            modifier = Modifier.fillMaxSize()
                                .pageFreeDragNestedScroll()
                                .verticalPriorityHorizontalPagerSwipe(historyPagerState, enabled = !isHistoryBatchMode),
                            beyondViewportPageCount = 0,
                        ) { pageIndex ->
                            val pageFilter = historyFilters.getOrElse(pageIndex) { HistoryContentFilter.ALL }
                            // 开关未知时先不挂载列表，避免首批视频成为锚点后再在其前插入回顾。
                            // 玻璃、MD3 与 Miuix 共用此数据就绪边界，不改变各自布局参数。
                            if (personalRecapEnabled == null || historyMemoryCardEnabled == null) {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(top = headerHeightDp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AppText(stringResource(R.string.pm_lst_loading_history), color = AppContentColors.secondaryText())
                                }
                                return@HorizontalPager
                            }
                            val pageItems = remember(state.items, pageFilter, historyViewModel) {
                                filterHistoryItemsByContent(
                                    items = state.items,
                                    filter = pageFilter,
                                    resolveHistoryItem = { video ->
                                        historyViewModel.getHistoryItem(historyViewModel.resolveHistoryLookupKey(video))
                                    }
                                )
                            }
                            val pageGridState = historyPagerGridStates.getValue(pageIndex)

                            val shouldCheckHistoryHeader = pageFilter == HistoryContentFilter.ALL &&
                                !isSearchDestination && searchQuery.isBlank() && !isHistoryBatchMode
                            val historyMemoryPickState = rememberHistoryMemoryPickState(
                                historyViewModel = historyViewModel,
                                itemsCount = state.items.size,
                                isCurrentPage = isCurrentPage,
                                enabled = shouldCheckHistoryHeader && historyMemoryCardEnabled == true,
                            )
                            val showRecapHeader = shouldCheckHistoryHeader && (
                                personalRecapEnabled == true || historyMemoryPickState.activePick != null
                            )
                            val recapHeader: (@Composable () -> Unit)? = if (showRecapHeader) {
                                {
                                    HistoryRecapAndMemoryHeader(
                                        historyViewModel = historyViewModel,
                                        items = state.items,
                                        isLoading = state.isLoading,
                                        isCurrentPage = isCurrentPage,
                                        personalRecapEnabled = personalRecapEnabled == true,
                                        activeMemory = historyMemoryPickState.activePick,
                                        onDismissMemory = historyMemoryPickState.onDismiss,
                                        personalRecapExpanded = personalRecapExpanded,
                                        onPersonalRecapExpandedChange = { personalRecapExpanded = it },
                                        onOpenPersonalRecap = onOpenPersonalRecap,
                                        onUpClick = onUpClick,
                                        onRecapUpsClick = onRecapUpsClick,
                                        onPlayMemory = { pick ->
                                            historyViewModel.markPendingRefreshOnReturn()
                                            onVideoClick(pick.bvid, pick.cid, pick.coverUrl, false)
                                        },
                                    )
                                }
                            } else null
                            AdaptivePullToRefreshBox(
                                isRefreshing = isHistoryRefreshing,
                                onRefresh = { historyViewModel.refreshHistory(userInitiated = true) },
                                indicatorTopInset = headerHeightDp,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                            CommonListContent(
                                allowAutomaticLoadMore = isCurrentPage,
                                headerContent = recapHeader,
                                items = pageItems,
                                isLoading = state.isLoading,
                                error = state.error,
                                loadMoreError = state.loadMoreError,
                                searchQuery = searchQuery,
                                columns = personalListColumns,
                                singleColumnCardStyle = homeSettings.singleColumnCardStyle,
                                isFavoritePersonalList = false,
                                favoriteBatchMode = false,
                                favoriteSelectedResourceIds = emptySet(),
                                onFavoriteToggleSelect = null,
                                onFavoriteLongPress = null,
                                spacing = spacing.medium,
                                padding = PaddingValues(top = headerHeightDp, bottom = commonListBottomPadding),
                                scrollUnderHeader = commonListScrollUnderHeader,
                                cardAnimationEnabled = homeSettings.cardAnimationEnabled,
                                cardTransitionEnabled = homeSettings.cardTransitionEnabled,
                                cardMotionTier = cardMotionTier,
                                showOnlineCount = showOnlineCount,
                                videoCardAppearance = videoCardAppearance,
                                homeDurationStyle = homeSettings.homeDurationStyle,
                                compactStatsOnCover = homeSettings.compactVideoStatsOnCover,
                                onVideoClick = { bvid, cid, coverUrl, isVertical ->
                                    historyViewModel.markPendingRefreshOnReturn()
                                    onVideoClick(bvid, cid, coverUrl, isVertical)
                                },
                                onCollectionClick = onCollectionClick,
                                onRetry = { historyViewModel.retryHistory() },
                                onRetryLoadMore = { historyViewModel.loadMore(retry = true) },
                                onLoadMore = {
                                    historyViewModel.loadMore()
                                },
                                onUnfavorite = null,
                                onUpClick = if (!isHistoryBatchMode) onUpClick else null,
                                searchPaginationFallbackEnabled = true,
                                hasMoreSearchResults = historyHasMore,
                                isLoadingMoreSearchResults = historyIsLoadingMore,
                                historyDeleteSession = historyDeleteSession,
                                historyBatchMode = isHistoryBatchMode,
                                historySelectedKeys = selectedHistoryKeys,
                                resolveHistoryItemKey = { video -> historyViewModel.resolveHistoryRenderKey(video) },
                                resolveHistoryLookupKey = { video -> historyViewModel.resolveHistoryLookupKey(video) },
                                resolveHistoryItem = { video -> historyViewModel.getHistoryItem(historyViewModel.resolveHistoryLookupKey(video)) },
                                onHistoryLongDelete = { key ->
                                    if (!isHistoryBatchMode) {
                                        isHistoryBatchMode = true
                                        selectedHistoryKeys = key.takeIf { it.isNotBlank() }?.let(::setOf).orEmpty()
                                    }
                                },
                                onHistoryDelete = { key -> pendingHistorySingleDeleteKey = key.takeIf { it.isNotBlank() } },
                                onHistoryAddToWatchLater = { item -> historyViewModel.addToWatchLater(item) },
                                onHistoryDissolveComplete = { key -> historyViewModel.completeVideoDissolve(key) },
                                onHistoryToggleSelect = { key ->
                                    if (key.isNotBlank()) {
                                        selectedHistoryKeys = if (key in selectedHistoryKeys) {
                                            selectedHistoryKeys - key
                                        } else {
                                            selectedHistoryKeys + key
                                        }
                                    }
                                },
                                onGoToLogin = if (accountIdentity.mid == null) onGoToLogin else null,
                                gridState = pageGridState,
                                pinchEnabled = pinchToZoomColumnsEnabled,
                                pinchBounds = pinchColumnBounds,
                                onPinchColumnsChange = onPinchColumnsChange,
                                onPinchColumnsEnd = onPinchColumnsEnd,
                            )
                            }
                        }
                    } else {
                        AdaptivePullToRefreshBox(
                            isRefreshing = state.isLoading && state.items.isNotEmpty(),
                            onRefresh = { viewModel.loadData(showLoading = false) },
                            enabled = isCurrentPage && !isFavoriteDetailBatchMode && !isLikedBatchMode && !isFavoriteDetailManaging && !isManagingLikes,
                            indicatorTopInset = headerHeightDp,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                        CommonListContent(
                            allowAutomaticLoadMore = isCurrentPage,
                            items = state.items,
                            isLoading = state.isLoading,
                            error = state.error,
                            searchQuery = searchQuery,
                            columns = if (favoriteViewModel != null) personalListColumns else columns,
                            singleColumnCardStyle = homeSettings.singleColumnCardStyle,
                            isFavoritePersonalList = favoriteViewModel != null,
                            favoriteBatchMode = favoriteViewModel != null && isFavoriteBatchMode,
                            favoriteSelectedResourceIds = selectedFavoriteResourceIds,
                            onFavoriteToggleSelect = if (favoriteViewModel != null) toggleFavoriteResourceSelection else null,
                            onFavoriteLongPress = if (favoriteViewModel != null) enterFavoriteBatchMode else null,
                            spacing = spacing.medium,
                            padding = PaddingValues(top = headerHeightDp, bottom = commonListBottomPadding),
                            scrollUnderHeader = commonListScrollUnderHeader,
                            cardAnimationEnabled = homeSettings.cardAnimationEnabled,
                            cardTransitionEnabled = homeSettings.cardTransitionEnabled,
                            cardMotionTier = cardMotionTier,
                            showOnlineCount = showOnlineCount,
                            videoCardAppearance = videoCardAppearance,
                            homeDurationStyle = homeSettings.homeDurationStyle,
                            compactStatsOnCover = homeSettings.compactVideoStatsOnCover,
                            showPublishTime = homeSettings.showHomePublishTime,
                            replaceOwnerWithPublishTime = isolateCollectionGrid,
                            onVideoClick = { bvid, cid, coverUrl, isVertical ->
                                if (shouldUseFavoritePlaybackQueue) {
                                    playFavoriteVideo(state.items, bvid, cid, coverUrl, null, false)
                                } else {
                                    // 直接从合集选集时，结束之前的外部队列，由视频详情的合集负责续播。
                                    if (isSeasonCollectionDetail && PlaylistManager.isExternalPlaylist.value) {
                                        PlaylistManager.clearPlaylist()
                                    }
                                    onVideoClick(bvid, cid, coverUrl, isVertical)
                                }
                            },
                            onCollectionClick = onCollectionClick,
                            onRetry = { viewModel.loadData() },
                            loadMoreError = state.loadMoreError,
                            onRetryLoadMore = when {
                                favoriteViewModel != null -> ({ favoriteViewModel.retrySelectedFolder() })
                                likedVideosViewModel != null -> ({ likedVideosViewModel.loadMore(retry = true) })
                                seasonSeriesDetailViewModel != null -> ({ seasonSeriesDetailViewModel.retryLoadMore() })
                                else -> null
                            },
                            onLoadMore = {
                                when (loadMoreOwner) {
                                    CommonListLoadMoreOwner.FAVORITE -> favoriteViewModel?.loadMore()
                                    CommonListLoadMoreOwner.HISTORY -> historyViewModel?.loadMore()
                                    CommonListLoadMoreOwner.LIKED_VIDEOS -> likedVideosViewModel?.loadMore()
                                    CommonListLoadMoreOwner.SEASON_SERIES_DETAIL -> seasonSeriesDetailViewModel?.loadMore()
                                    CommonListLoadMoreOwner.NONE -> Unit
                                }
                            },
                            onUnfavorite = when {
                                favoriteViewModel != null -> ({ pendingFavoriteSingleRemove = it to false })
                                canManageFavoriteDetailResources && !isFavoriteDetailBatchMode -> ({ video ->
                                    pendingFavoriteDetailRemoveKeys = setOf(favoriteDetailRenderKey(video))
                                })
                                else -> null
                            },
                            onUpClick = if (!isHistoryBatchMode && !isFavoriteDetailBatchMode && !isLikedBatchMode) {
                                onUpClick
                            } else {
                                null
                            },
                            onGoToLogin = if (accountIdentity.mid == null) onGoToLogin else null,
                            searchPaginationFallbackEnabled = likedVideosViewModel != null,
                            hasMoreSearchResults = likedVideosHasMore,
                            isLoadingMoreSearchResults = likedVideosIsLoadingMore,
                            historyDeleteSession = null,
                            historyBatchMode = (canCopyFavoriteDetailResources && isFavoriteDetailBatchMode) || isLikedBatchMode,
                            historySelectedKeys = if (isLikedBatchMode) selectedLikedKeys else if (canCopyFavoriteDetailResources) selectedFavoriteDetailKeys else emptySet(),
                            resolveHistoryItemKey = favoriteDetailRenderKey,
                            resolveHistoryLookupKey = null,
                            resolveHistoryItem = null,
                            onHistoryLongDelete = when {
                                canCopyFavoriteDetailResources -> {
                                    { key ->
                                        if (!isFavoriteDetailBatchMode) {
                                            isFavoriteDetailBatchMode = true
                                            selectedFavoriteDetailKeys = key.takeIf { it.isNotBlank() }?.let(::setOf).orEmpty()
                                        }
                                    }
                                }
                                likedVideosViewModel?.isOwnLikedVideos == true -> {
                                    { key ->
                                        if (!isLikedBatchMode && state.items.any { favoriteDetailRenderKey(it) == key && it.id > 0 }) {
                                            isLikedBatchMode = true
                                            selectedLikedKeys = setOf(key)
                                        }
                                    }
                                }
                                else -> null
                            },
                            onHistoryDelete = null,
                            onHistoryAddToWatchLater = null,
                            onHistoryToggleSelect = if (isLikedBatchMode) {
                                { key ->
                                    if (state.items.any { favoriteDetailRenderKey(it) == key && it.id > 0 }) {
                                        selectedLikedKeys = if (key in selectedLikedKeys) selectedLikedKeys - key else selectedLikedKeys + key
                                    }
                                }
                            } else if (canCopyFavoriteDetailResources) {
                                { key ->
                                    if (key.isNotBlank()) {
                                        selectedFavoriteDetailKeys = if (key in selectedFavoriteDetailKeys) {
                                            selectedFavoriteDetailKeys - key
                                        } else {
                                            selectedFavoriteDetailKeys + key
                                        }
                                    }
                                }
                            } else null,
                            onFavoriteDragSelectionChange = if (canCopyFavoriteDetailResources && !isFavoriteDetailBusy) {
                                { keys ->
                                    selectedFavoriteDetailKeys = keys
                                    isFavoriteDetailBatchMode = true
                                }
                            } else null,
                            gridState = primaryGridState,
                            pinchEnabled = pinchToZoomColumnsEnabled,
                            pinchBounds = pinchColumnBounds,
                            onPinchColumnsChange = onPinchColumnsChange,
                            onPinchColumnsEnd = onPinchColumnsEnd,
                            sortTransitionKey = if (seasonSeriesDetailViewModel != null) commonListSortRevision else null,
                            sortTransitionScopeKey = sortTransitionScopeKey,
                            sortTransitionDirection = commonListSortDirection,
                        )
                        }
                    }
                }
            }

            // 2. 顶层：悬浮顶栏 (使用 onGloballyPositioned 测量高度)
            val isBatchActionMode = isFavoriteBatchMode || isHistoryBatchMode ||
                isFavoriteDetailBatchMode || isFavoriteFolderSelectionMode || isLikedBatchMode ||
                isFavoriteCategorySelectionMode
            val exitFavoriteBatchMode: () -> Unit = {
                isFavoriteBatchMode = false
                selectedFavoriteResourceIds = emptySet()
            }
            val exitHistoryBatchMode: () -> Unit = {
                isHistoryBatchMode = false
                selectedHistoryKeys = emptySet()
            }
            val exitFavoriteDetailBatchMode: () -> Unit = {
                isFavoriteDetailBatchMode = false
                selectedFavoriteDetailKeys = emptySet()
            }
            val exitBatchActionMode: () -> Unit = {
                when {
                    isFavoriteCategorySelectionMode -> favoriteCategoryViewModel?.clearSelection()
                    isFavoriteFolderSelectionMode -> exitFavoriteFolderSelection()
                    isFavoriteBatchMode -> exitFavoriteBatchMode()
                    isHistoryBatchMode -> exitHistoryBatchMode()
                    isLikedBatchMode -> { isLikedBatchMode = false; selectedLikedKeys = emptySet() }
                    else -> exitFavoriteDetailBatchMode()
                }
            }
            val canReturnFromSubscribed = isSubscribedBrowse && !initialFavoriteSubscribed
            val canClearInlineSearch = !isSearchDestination && searchQuery.isNotBlank()
            val handleLayeredBack: () -> Unit = {
                when {
                    isBatchActionMode -> exitBatchActionMode()
                    canClearInlineSearch -> searchQuery = ""
                    canReturnFromSubscribed -> {
                        favoriteBrowseSection = FavoriteBrowseSection.OWNED
                        searchQuery = ""
                    }
                    else -> onBack()
                }
            }
            com.android.purebilibili.core.ui.LocalNavigationBackHandler(
                enabled = isCurrentPage && (isBatchActionMode || canClearInlineSearch || canReturnFromSubscribed),
            ) {
                handleLayeredBack()
            }
            val batchActions: @Composable () -> Unit = {
                CommonListBatchActionButtons(
                    context = context,
                    state = state,
                    searchQuery = searchQuery,
                    favoriteDetailRenderKey = favoriteDetailRenderKey,
                    isLikedBatchMode = isLikedBatchMode,
                    likedVideosViewModel = likedVideosViewModel,
                    isManagingLikes = isManagingLikes,
                    likedBatchRemove = likedBatchRemove,
                    selectedLikedKeys = selectedLikedKeys,
                    onSelectedLikedKeysChange = { selectedLikedKeys = it },
                    onPendingLikedRemove = { pendingLikedRemove = true },
                    onBatchDownloadLiked = {
                        val selectedItems = state.items.filter { favoriteDetailRenderKey(it) in selectedLikedKeys }
                        launchCommonListBatchDownload(
                            items = selectedItems,
                            dialogTitle = context.getString(R.string.pm_lst_liked_videos),
                        )
                    },
                    onOpenLikedFolders = {
                        selectedLikedFolderId = null
                        showLikedFolders = true
                        likedVideosViewModel?.loadLikedFavoriteFolders()
                    },
                    isFavoriteFolderSelectionMode = isFavoriteFolderSelectionMode,
                    foldersState = foldersState,
                    selectedFavoriteFolderIds = selectedFavoriteFolderIds,
                    selectedFavoriteFolders = selectedFavoriteFolders,
                    favoriteFolderPermissions = favoriteFolderPermissions,
                    isFavoriteManaging = isFavoriteManaging,
                    onSelectedFavoriteFolderIdsChange = { selectedFavoriteFolderIds = it },
                    onShowFavoriteFolderDeleteConfirm = { showFavoriteFolderDeleteConfirm = true },
                    onShowFavoriteCleanInvalidConfirm = { showFavoriteCleanInvalidConfirm = true },
                    exitFavoriteFolderSelection = exitFavoriteFolderSelection,
                    isFavoriteBatchMode = isFavoriteBatchMode,
                    activeFavoriteItems = activeFavoriteItems,
                    selectedFavoriteResourceIds = selectedFavoriteResourceIds,
                    onSelectedFavoriteResourceIdsChange = { selectedFavoriteResourceIds = it },
                    onStartFavoriteTransfer = { copy -> pendingFavoriteTransferCopy = copy },
                    onShowFavoriteBatchDeleteConfirm = { showFavoriteBatchDeleteConfirm = true },
                    historyViewModel = historyViewModel,
                    isHistoryBatchMode = isHistoryBatchMode,
                    visibleHistoryItems = visibleHistoryItems,
                    selectedHistoryKeys = selectedHistoryKeys,
                    onSelectedHistoryKeysChange = { selectedHistoryKeys = it },
                    onShowHistoryBatchDeleteConfirm = { showHistoryBatchDeleteConfirm = true },
                    canCopyFavoriteDetailResources = canCopyFavoriteDetailResources,
                    canManageFavoriteDetailResources = canManageFavoriteDetailResources,
                    isFavoriteDetailBatchMode = isFavoriteDetailBatchMode,
                    isFavoriteDetailManaging = isFavoriteDetailManaging,
                    seasonSeriesDetailViewModel = seasonSeriesDetailViewModel,
                    selectedFavoriteDetailKeys = selectedFavoriteDetailKeys,
                    onSelectedFavoriteDetailKeysChange = { selectedFavoriteDetailKeys = it },
                    onStartFavoriteDetailTransfer = { copy ->
                        pendingFavoriteDetailTransferCopy = copy
                        selectedFavoriteDetailTransferFolderId = null
                        seasonSeriesDetailViewModel?.loadTransferFolders()
                    },
                    onShowFavoriteDetailRemoveConfirm = { showFavoriteDetailRemoveConfirm = true },
                )
            }
            BiliPaiImmersiveTopBar(
                backdrop = commonListChromeBackdrop,
                enabled = useProgressiveHeaderBlur,
                headerBlurActive = headerBlurActive,
                liquidGlassActive = liquidGlassEnabled,
                surfaceColor = headerBackgroundColor,
                iconSurfaceColor = if (useProgressiveHeaderBlur ||
                    (isProgressiveTopFadeEnabled && !isHeaderBlurEnabled) || historyUsesFloatingLiquidDocks
                ) Color.Transparent else headerBackgroundColor,
                fadeEnabled = isProgressiveTopFadeEnabled && !isHeaderBlurEnabled,
                opaqueBackgroundFallback = !globalWallpaperVisible,
                extendBelowBounds = false,
                modifier = Modifier
                    .zIndex(1f)
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        translationY = if (supportsCollapsibleCommonListHeader) 0f else commonListHeaderOffsetPxState.floatValue
                    }
                    .then(topBarBackgroundModifier)
                    .onGloballyPositioned { coordinates ->
                        val measuredHeight = coordinates.size.height
                        if ((!supportsCollapsibleCommonListHeader || commonListHeaderOffsetPxState.floatValue >= -0.5f) &&
                            headerHeightPx != measuredHeight
                        ) {
                            headerHeightPx = measuredHeight
                        }
                    }
            ) {
                val visibleHeaderBackdrop = com.android.purebilibili.core.ui.blur.rememberSurfaceOverlayBackdrop(
                    commonListChromeBackdrop,
                    com.android.purebilibili.core.ui.components.LocalAppTopBarSurfaceColor.current,
                )
                androidx.compose.runtime.CompositionLocalProvider(
                    com.android.purebilibili.core.ui.components.LocalAppTopBarIconBackdrop provides visibleHeaderBackdrop,
                ) {
                Layout(
                    modifier = if (supportsCollapsibleCommonListHeader) {
                        Modifier
                            .clipToBounds()
                            .drawWithContent {
                                val top = statusBarHeightPx.coerceIn(0f, size.height)
                                if (size.height > top) {
                                    clipRect(top = top) { this@drawWithContent.drawContent() }
                                }
                            }
                    } else {
                        Modifier
                    },
                    content = {
                    AppTopBar(
                        title = when {
                            isFavoriteCategorySelectionMode -> stringResource(R.string.pm_lst_selected_colon, favoriteCategoryState?.selectedIds?.size ?: 0)
                            isFavoriteFolderSelectionMode -> stringResource(R.string.pm_lst_selected_folders, selectedFavoriteFolderIds.size)
                            isFavoriteBatchMode -> stringResource(R.string.pm_lst_selected_space, selectedFavoriteResourceIds.size)
                            isHistoryBatchMode -> stringResource(R.string.pm_lst_selected_space, selectedHistoryKeys.size)
                            isFavoriteDetailBatchMode -> stringResource(R.string.pm_lst_selected_space, selectedFavoriteDetailKeys.size)
                            isLikedBatchMode -> stringResource(R.string.pm_lst_selected_space, selectedLikedKeys.size)
                            isSearchDestination && isSubscribedBrowse -> stringResource(R.string.pm_lst_search_subscribed)
                            else -> state.title
                        },
                        subtitle = if (isolateCollectionGrid && !isBatchActionMode) {
                            favoriteCollectionSharedElementRoute?.ownerName?.takeIf { it.isNotBlank() }
                                ?: state.items.firstOrNull { it.owner.name.isNotBlank() }?.owner?.name
                        } else {
                            null
                        },
                        modifier = Modifier.favoriteCollectionSharedBounds(
                            route = favoriteCollectionSharedElementRoute,
                            transitionEnabled = favoriteCollectionSharedTransitionEnabled
                        )
                            .onGloballyPositioned { coordinates ->
                                if (fixedTopBarHeightPx != coordinates.size.height) {
                                    fixedTopBarHeightPx = coordinates.size.height
                                }
                            }
                            // 仅历史入口接管顶部 inset，并由 padding 消费，避免原生顶栏重复留白。
                            .then(if (historyViewModel != null) {
                                Modifier.windowInsetsPadding(
                                    commonListStatusBarInsets.only(WindowInsetsSides.Top)
                                )
                            } else Modifier),
                        navigationIcon = {
                            com.android.purebilibili.core.ui.transition.AppTopBarBackCapsule(
                                onClick = handleLayeredBack,
                                contentDescription = stringResource(if (isBatchActionMode) R.string.pm_lst_exit_multi_select else R.string.common_back),
                                allowAutoLabel = !isBatchActionMode,
                                icon = if (isBatchActionMode) Icons.Rounded.Close else rememberAppBackIcon(),
                                isCloseIcon = isBatchActionMode,
                            )
                        },
                        actions = {
                            val glassActions =
                                com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(
                                    if (glassActions) AppSpacingTokens.Small
                                    else AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (!isBatchActionMode) {
                                    onOpenSearchDestination?.let { openSearch ->
                                        val searchControl = com.android.purebilibili.navigation3.rememberSystemWindowNavigationControl(
                                            target = if (favoriteViewModel != null) {
                                                com.android.purebilibili.navigation3.BiliPaiNavKey.FavoriteSearch(
                                                    query = searchQuery,
                                                    subscribed = isSubscribedBrowse,
                                                )
                                            } else {
                                                com.android.purebilibili.navigation3.BiliPaiNavKey.HistorySearch(searchQuery)
                                            },
                                            shape = CircleShape,
                                            onClick = { openSearch(searchQuery, isSubscribedBrowse) },
                                        )
                                        AppIconButton(
                                            modifier = searchControl.modifier,
                                            onClick = searchControl.onClick,
                                        ) {
                                            AppIcon(Icons.Rounded.Search, contentDescription = stringResource(R.string.common_search))
                                        }
                                    }
                                }
                                if (favoriteViewModel != null && favoriteSection == FavoriteSection.VIDEO) {
                                    if (!isBatchActionMode) {
                                    val showInlineGacha = shouldShowCompactManualRefreshAction(windowSizeClass.widthDp.value.toInt())
                                    if (showInlineGacha) {
                                        AppIconButton(
                                            enabled = activeFavoriteItems.isNotEmpty(),
                                            onClick = { showMealtimeGacha = true },
                                        ) {
                                            AppIcon(
                                                imageVector = Icons.Outlined.CardGiftcard,
                                                contentDescription = stringResource(R.string.pm_lst_blind_box),
                                            )
                                        }
                                    }

                                    AppIconButton(
                                        enabled = activeFavoriteItems.isNotEmpty() && !isSubscribedBrowse,
                                        onClick = {
                                            playFavoriteVideo(
                                                activeFavoriteItems,
                                                activeFavoriteItems.firstOrNull()?.bvid.orEmpty(),
                                                activeFavoriteItems.firstOrNull()?.cid ?: 0L,
                                                activeFavoriteItems.firstOrNull()?.pic.orEmpty(),
                                                if (!isSubscribedBrowse) {
                                                    selectedFolderIndex
                                                } else {
                                                    null
                                                },
                                                true
                                            )
                                        }
                                    ) {
                                        AppIcon(
                                            imageVector = rememberAppHeadphonesIcon(),
                                            contentDescription = stringResource(R.string.pm_lst_listen_all)
                                        )
                                    }

                                    if (!isSubscribedBrowse) {
                                        val currentAccountMid = accountIdentity.mid ?: 0L
                                        val canRandomBrowseAll = foldersState.any { it.media_count > 0 } && currentAccountMid > 0L
                                        var chooseDestination by rememberSaveable(accountIdentity) { mutableStateOf(false) }
                                        if (chooseDestination) {
                                            WatchLaterDestinationDialog(accountIdentity, foldersState) { chooseDestination = false }
                                        }
                                        FavoriteFolderOverviewMenu(
                                            onChooseWatchLater = if (currentAccountMid > 0L) ({ chooseDestination = true }) else null,
                                            onOpenAiAnalysis = if (aiAssistantEnabled && currentAccountMid > 0L && onOpenAiAnalysis != null) {
                                                { onOpenAiAnalysis(null) }
                                            } else null,
                                            onOpenMealtimeGacha = if (!showInlineGacha) ({ showMealtimeGacha = true }) else null,
                                            canOpenMealtimeGacha = activeFavoriteItems.isNotEmpty(),
                                            busy = isFavoriteManaging,
                                            canSelect = foldersState.isNotEmpty(),
                                            canRandomBrowse = canRandomBrowseAll,
                                            onRandomBrowse = onCollectionClick?.let { openCollection ->
                                                {
                                                    openCollection(
                                                        FavoriteCollectionRoute(
                                                            type = com.android.purebilibili.feature.space.SpaceCollectionDetailType.FAVORITE_RANDOM_ALL.raw,
                                                            id = 1L,
                                                            mid = currentAccountMid,
                                                            title = context.getString(R.string.pm_lst_random_walk),
                                                        )
                                                    )
                                                }
                                            },
                                            onCreate = {
                                                showCreateFavoriteFolder = true
                                                favoriteFolderEditorTitle = ""
                                                favoriteFolderEditorIntro = ""
                                                favoriteFolderEditorPrivate = false
                                            },
                                            onSelect = {
                                                selectedFavoriteFolderIds = emptySet()
                                                isFavoriteFolderSelectionMode = true
                                            },
                                        ) {
                                            AppIcon(
                                                imageVector = Icons.Filled.MoreVert,
                                                contentDescription = stringResource(R.string.sm_dl_more_manage)
                                            )
                                        }
                                    }
                                    }
                                }

                                if (seasonSeriesDetailViewModel?.isRandomAllFavorite == true &&
                                    !isBatchActionMode
                                ) {
                                    AppIconButton(
                                        enabled = !isFavoriteDetailBusy,
                                        onClick = {
                                            commonListSortDirection = 0
                                            commonListSortRevision += 1
                                            seasonSeriesDetailViewModel.loadData()
                                            coroutineScope.launch {
                                                primaryGridState.scrollToItem(0)
                                            }
                                        },
                                    ) {
                                        AppIcon(
                                            imageVector = rememberAppRefreshIcon(),
                                            contentDescription = stringResource(R.string.pm_lst_another_random_pick),
                                        )
                                    }
                                }

                                val collectionDetail = seasonSeriesDetailViewModel
                                if (collectionDetail?.canSortCollectionArchives == true && !isBatchActionMode) {
                                    val archiveOrder by collectionDetail.archiveOrder.collectAsStateWithLifecycle()
                                    fun applyCollectionOrder(order: com.android.purebilibili.core.store.CollectionArchiveOrder) {
                                        if (!collectionDetail.changeCollectionArchiveOrder(order)) return
                                        commonListSortDirection = com.android.purebilibili.core.ui.components.resolveListSortDirection(
                                            descending = order == com.android.purebilibili.core.store.CollectionArchiveOrder.DESCENDING,
                                        )
                                        commonListSortRevision += 1
                                        val route = favoriteCollectionSharedElementRoute
                                        coroutineScope.launch {
                                            if (route != null) {
                                                SettingsManager.setCollectionArchiveOrder(
                                                    context,
                                                    route.type,
                                                    route.id,
                                                    order,
                                                )
                                            }
                                            primaryGridState.scrollToItem(0)
                                        }
                                    }
                                    AppWindowActionMenu(
                                        enabled = !isFavoriteDetailBusy,
                                        groups = listOf(listOf(
                                            AppWindowAction(
                                                label = stringResource(R.string.w10v_sort_asc),
                                                icon = Icons.Outlined.ArrowUpward,
                                                selected = archiveOrder == com.android.purebilibili.core.store.CollectionArchiveOrder.ASCENDING,
                                                enabled = !isFavoriteDetailBusy,
                                                onClick = {
                                                    applyCollectionOrder(com.android.purebilibili.core.store.CollectionArchiveOrder.ASCENDING)
                                                },
                                            ),
                                            AppWindowAction(
                                                label = stringResource(R.string.w10v_sort_desc),
                                                icon = Icons.Outlined.ArrowDownward,
                                                selected = archiveOrder == com.android.purebilibili.core.store.CollectionArchiveOrder.DESCENDING,
                                                enabled = !isFavoriteDetailBusy,
                                                onClick = {
                                                    applyCollectionOrder(com.android.purebilibili.core.store.CollectionArchiveOrder.DESCENDING)
                                                },
                                            ),
                                        )),
                                    ) {
                                        AppIcon(
                                            imageVector = rememberPlatformIcon(
                                                if (
                                                    archiveOrder == com.android.purebilibili.core.store.CollectionArchiveOrder.ASCENDING
                                                ) {
                                                    Icons.Outlined.ArrowUpward
                                                } else {
                                                    Icons.Outlined.ArrowDownward
                                                },
                                            ),
                                            contentDescription = stringResource(R.string.w14_sort),
                                        )
                                    }
                                }

                                if (seasonSeriesDetailViewModel?.canBatchDownloadCollection == true &&
                                    !isBatchActionMode
                                ) {
                                    val hasDownloadableVideos = remember(state.items) {
                                        state.items.any { it.supportsBatchVideoDownload() }
                                    }
                                    AppIconButton(
                                        enabled = hasDownloadableVideos && !isFavoriteDetailBusy,
                                        onClick = {
                                            val resolvedTitle = seasonSeriesDetailViewModel.collectionGroupTitle.ifBlank { state.title }
                                            launchCommonListBatchDownload(
                                                items = state.items,
                                                dialogTitle = resolvedTitle,
                                                groupKeyOverride = seasonSeriesDetailViewModel.collectionGroupKey,
                                                groupTitleOverride = resolvedTitle,
                                            )
                                        },
                                    ) {
                                        AppIcon(
                                            imageVector = Icons.Outlined.Download,
                                            contentDescription = stringResource(R.string.pm_lst_batch_cache),
                                        )
                                    }
                                }

                                if (seasonSeriesDetailViewModel?.canSortFavoriteFolder == true &&
                                    !isBatchActionMode
                                ) {
                                    AppWindowActionMenu(
                                        enabled = !isFavoriteDetailBusy,
                                        groups = buildList {
                                            add(favoriteDetailManagementActions(
                                                canCopy = canCopyFavoriteDetailResources,
                                                canManage = canManageFavoriteDetailResources,
                                                canShare = seasonSeriesDetailViewModel.canShareFavoriteFolder,
                                                hasItems = state.items.isNotEmpty(),
                                                busy = isFavoriteDetailBusy,
                                                onShare = { showFavoriteDynamicShareConfirm = true },
                                                onSelect = {
                                                    selectedFavoriteDetailKeys = emptySet()
                                                    isFavoriteDetailBatchMode = true
                                                },
                                            ))
                                            add(listOf(
                                                AppWindowAction(
                                                    label = stringResource(R.string.pm_lst_sort_by, localizedFavDetailSortLabel(favoriteDetailSortOrder)),
                                                    enabled = !isFavoriteDetailBusy,
                                                    children = FavoriteDetailSortOrder.entries.map { order ->
                                                        AppWindowAction(
                                                            label = localizedFavDetailSortLabel(order),
                                                            enabled = !isFavoriteDetailBusy,
                                                            selected = order == favoriteDetailSortOrder,
                                                            onClick = {
                                                                // Returning to this page must preserve its restored position.
                                                                // Only an accepted user sort change starts a new list at the top.
                                                                if (seasonSeriesDetailViewModel.changeFavoriteDetailSortOrder(order)) {
                                                                    commonListSortDirection = when (order) {
                                                                        FavoriteDetailSortOrder.OLDEST_FIRST -> -1
                                                                        FavoriteDetailSortOrder.RANDOM -> 0
                                                                        FavoriteDetailSortOrder.NEWEST_FIRST,
                                                                        FavoriteDetailSortOrder.MOST_PLAYED,
                                                                        FavoriteDetailSortOrder.LATEST_PUBLISHED -> 1
                                                                    }
                                                                    commonListSortRevision += 1
                                                                    coroutineScope.launch {
                                                                        SettingsManager.setFavoriteDetailSortOrder(context, order.name)
                                                                        primaryGridState.scrollToItem(0)
                                                                    }
                                                                }
                                                            },
                                                        )
                                                    },
                                                ),
                                            ))
                                            if (canManageFavoriteDetailResources) {
                                                add(listOf(AppWindowAction(
                                                    label = stringResource(R.string.pm_lst_drag_reorder),
                                                    enabled = !isFavoriteDetailBusy && state.items.isNotEmpty(),
                                                    onClick = { showFavoriteResourceOrder = true },
                                                )))
                                            }
                                            if (canEditFavoriteDetail) {
                                                add(listOf(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.pm_lst_edit_info),
                                                        enabled = !isFavoriteDetailBusy,
                                                        onClick = {
                                                            seasonSeriesDetailViewModel.loadFavoriteFolderForEditing {
                                                                showFavoriteDetailEditor = true
                                                            }
                                                        },
                                                    ),
                                                ))
                                            }
                                            val publicFolderId = favoriteCollectionSharedElementRoute?.id?.takeIf { it > 0L }
                                            if (aiAssistantEnabled &&
                                                seasonSeriesDetailViewModel.canShareFavoriteFolder &&
                                                publicFolderId != null &&
                                                onOpenAiAnalysis != null
                                            ) {
                                                add(listOf(
                                                    AppWindowAction(
                                                        label = "AI 解读该公开收藏夹",
                                                        enabled = !isFavoriteDetailBusy,
                                                        onClick = { onOpenAiAnalysis(publicFolderId) },
                                                    ),
                                                ))
                                            }
                                        },
                                    ) {
                                        AppIcon(
                                            imageVector = Icons.Filled.MoreVert,
                                            contentDescription = stringResource(R.string.pm_lst_folder_manage),
                                        )
                                    }
                                }

                                if (likedVideosViewModel?.isOwnLikedVideos == true && !isBatchActionMode) {
                                    AppWindowActionMenu(
                                        groups = listOf(
                                            buildList {
                                                if (aiAssistantEnabled && onOpenAiAnalysis != null) {
                                                    add(
                                                        AppWindowAction(
                                                            label = "AI 解读近期点赞",
                                                            enabled = !state.isLoading && !isManagingLikes,
                                                            onClick = { onOpenAiAnalysis(null) },
                                                        )
                                                    )
                                                }
                                                add(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.pm_lst_collect),
                                                        enabled = state.items.isNotEmpty() && !isManagingLikes,
                                                        onClick = { selectedLikedKeys = emptySet(); likedBatchRemove = false; isLikedBatchMode = true },
                                                    )
                                                )
                                                add(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.pm_aud_unlike),
                                                        enabled = state.items.isNotEmpty() && !isManagingLikes,
                                                        onClick = { selectedLikedKeys = emptySet(); likedBatchRemove = true; isLikedBatchMode = true },
                                                    )
                                                )
                                                add(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.pm_lst_batch_cache),
                                                        enabled = !state.isLoading && !isManagingLikes && state.items.any { it.supportsBatchVideoDownload() },
                                                        onClick = {
                                                            launchCommonListBatchDownload(
                                                                items = state.items,
                                                                dialogTitle = context.getString(R.string.pm_lst_liked_videos),
                                                            )
                                                        },
                                                    )
                                                )
                                                add(
                                                    AppWindowAction(
                                                        label = stringResource(R.string.common_refresh),
                                                        enabled = !state.isLoading,
                                                        onClick = { likedVideosViewModel.loadData() },
                                                    )
                                                )
                                            },
                                        ),
                                    ) {
                                        AppIcon(
                                            imageVector = Icons.Filled.MoreVert,
                                            contentDescription = stringResource(R.string.pm_aud_more_actions),
                                        )
                                    }
                                }

                                if (likedVideosViewModel != null && !likedVideosViewModel.isOwnLikedVideos && !isBatchActionMode) {
                                    AppWindowActionMenu(
                                        groups = listOf(
                                            listOf(
                                                AppWindowAction(
                                                    label = stringResource(R.string.common_refresh),
                                                    enabled = !state.isLoading,
                                                    onClick = { likedVideosViewModel.loadData() },
                                                ),
                                            ),
                                        ),
                                    ) {
                                        AppIcon(
                                            imageVector = Icons.Filled.MoreVert,
                                            contentDescription = stringResource(R.string.pm_aud_more_actions),
                                        )
                                    }
                                }

                                if (historyViewModel != null && !isHistoryBatchMode) {
                                    HistoryTopBarActions(
                                        showInlineRefreshButton = shouldShowCompactManualRefreshAction(windowSizeClass.widthDp.value.toInt()),
                                        isRefreshing = isHistoryRefreshing,
                                        isManagementBusy = isHistoryManagementBusy,
                                        hasPlayableItems = state.items.any { it.bvid.isNotBlank() },
                                        hasItems = state.items.isNotEmpty(),
                                        hasBatchDownloadableItems = visibleHistoryItems.any { it.supportsBatchVideoDownload() },
                                        historyMemoryCardEnabled = historyMemoryCardEnabled,
                                        isHistoryPaused = isHistoryPaused,
                                        onRefresh = { historyViewModel.refreshHistory(userInitiated = true) },
                                        onOpenMealtimeGacha = { showMealtimeGacha = true },
                                        onOpenPersonalRecap = onOpenPersonalRecap,
                                        onOpenAiAnalysis = if (aiAssistantEnabled && (accountIdentity.mid ?: 0L) > 0L && onOpenAiAnalysis != null) {
                                            { onOpenAiAnalysis(null) }
                                        } else null,
                                        onToggleHistoryMemoryCard = {
                                            val next = historyMemoryCardEnabled != true
                                            coroutineScope.launch {
                                                SettingsManager.setHistoryMemoryCardEnabled(context, next)
                                            }
                                        },
                                        onToggleHistoryPause = { historyViewModel.toggleHistoryPause() },
                                        onBatchDownload = {
                                            launchCommonListBatchDownload(
                                                items = visibleHistoryItems,
                                                dialogTitle = context.getString(R.string.pm_lst_history_title),
                                            )
                                        },
                                        onDeleteViewed = {
                                            if (historyViewModel.countLoadedViewedHistory() > 0) {
                                                showHistoryDeleteViewedConfirm = true
                                            } else {
                                                historyViewModel.deleteViewedHistory()
                                            }
                                        },
                                        onRequestClearAll = { showHistoryClearConfirm = true },
                                    )
                                }

                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = Color.Transparent
                        ),
                        scrollBehavior = scrollBehavior
                    )

                    val wideSearchMaxWidth = resolveCommonListWideHeaderSearchMaxWidth(windowSizeClass.widthDp.value.toInt())
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (historyViewModel != null && historyFilterChrome.useLiquidDock) {
                                    historyFilterChrome.horizontalPaddingDp.dp
                                } else {
                                    favoriteHeaderLayout.searchBarHorizontalPaddingDp.dp
                                },
                                vertical = favoriteHeaderLayout.searchBarVerticalPaddingDp.dp
                            ),
                        contentAlignment = if (wideSearchMaxWidth != null) Alignment.Center else Alignment.CenterStart,
                    ) {
                        val searchPlaceholder = when {
                            isSubscribedBrowse -> stringResource(R.string.pm_lst_search_follows)
                            historyViewModel != null -> stringResource(R.string.pm_lst_search_history)
                            favoriteViewModel != null && favoriteSection != FavoriteSection.VIDEO ->
                                stringResource(R.string.pm_lst_search_fav_section, localizedFavoriteSectionLabel(favoriteSection))
                            else -> stringResource(R.string.pm_lst_search_videos)
                        }
                        AppLiquidAwareSearchField(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            modifier = Modifier
                                .then(if (wideSearchMaxWidth != null) Modifier.widthIn(max = wideSearchMaxWidth) else Modifier)
                                .fillMaxWidth(),
                            compactHeight = if (favoriteViewModel != null && historyFilterChrome.useLiquidDock) {
                                (historyFilterChrome.heightDp * 0.88f).dp
                            } else {
                                androidx.compose.ui.unit.Dp.Unspecified
                            },
                            placeholder = searchPlaceholder,
                            backdrop = visibleHeaderBackdrop,
                            isScrollInProgressProvider = {
                                when (val scrollState = activeCommonListScrollState()) {
                                    is CommonListScrollState.Grid -> scrollState.state.isScrollInProgress
                                    is CommonListScrollState.List -> scrollState.state.isScrollInProgress
                                }
                            },
                        )
                    }

                    if (favoriteViewModel != null && !(isSearchDestination && isSubscribedBrowse)) {
                        val favoriteSectionLabels = FavoriteSection.entries.map { section ->
                            localizedFavoriteSectionLabel(section)
                        }
                        val favoriteSectionOptions = remember(favoriteSectionLabels) {
                            FavoriteSection.entries.mapIndexed { index, section ->
                                AppSegmentOption(value = section, label = favoriteSectionLabels[index])
                            }
                        }
                        val glassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
                        val useNativeMd3Tabs = !glassEnabled && LocalAppUiStyle.current == AppUiStyle.MATERIAL3
                        val sectionTabHeight = if (useNativeMd3Tabs) {
                            historyFilterChrome.heightDp.dp
                        } else {
                            (historyFilterChrome.heightDp * 0.8f).dp
                        }
                        val sectionLabelFontSize = appTabLabelFontSize()
                        AnimatedVisibility(
                            visible = commonListHeaderCollapseMode == CommonListHeaderCollapseMode.ALWAYS_VISIBLE ||
                                commonListTabsVisible,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column {
                                AppLiquidAwareTabRow(
                                    liquidGlassAdaptIndicatorToLabel = !glassEnabled,
                                    role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
                                    options = favoriteSectionOptions,
                                    selectedValue = favoriteSection,
                                    onSelectionChange = { section ->
                                        if (favoriteSection != section) {
                                            favoriteCategoryViewModel?.clearSelection()
                                            genericFavoriteCategoryGridState.requestScrollToItem(0)
                                            favoriteSection = section
                                            favoriteBrowseSection = FavoriteBrowseSection.OWNED
                                            searchQuery = ""
                                            isFavoriteBatchMode = false
                                            selectedFavoriteResourceIds = emptySet()
                                        }
                                    },
                                    scrollable = FavoriteSection.entries.size > 4,
                                    height = sectionTabHeight,
                                    indicatorHeight = sectionTabHeight - 6.dp,
                                    labelFontSize = sectionLabelFontSize,
                                    dragSelectionEnabled = historyFilterChrome.dragSelectionEnabled,
                                    tapPressRefractionEnabled = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = AppSpacingTokens.Medium),
                                    miuixBackdrop = visibleHeaderBackdrop,
                                )
                                if (favoriteCategoryViewModel != null && favoriteCategoryState != null) {
                                    FavoriteCategoryHeaderFilters(
                                        state = favoriteCategoryState,
                                        onPgcStatusSelected = { status ->
                                            if (status != favoriteCategoryState.pgcStatus) {
                                                favoriteCategoryViewModel.selectPgcStatus(status)
                                            } else if (favoriteCategoryState.items.isNotEmpty()) {
                                                coroutineScope.launch { favoriteCategoryGridState.animateScrollToTop() }
                                            }
                                        },
                                        onPublishedNotesSelected = favoriteCategoryViewModel::selectPublishedNotes,
                                        modifier = Modifier.padding(top = AppSpacingTokens.Small),
                                        height = if (useNativeMd3Tabs) sectionTabHeight else
                                            AppChromeSizeTokens.BottomBarMatchedSegmentedControlHeightDp.dp,
                                        labelFontSize = if (useNativeMd3Tabs) sectionLabelFontSize else
                                            androidx.compose.ui.unit.TextUnit.Unspecified,
                                    )
                                }
                            }
                        }
                    }

                    if (
                        favoriteViewModel != null &&
                        isSearchDestination &&
                        !isSubscribedBrowse &&
                        favoriteSection == FavoriteSection.VIDEO
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppSpacingTokens.Medium),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small),
                            verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
                        ) {
                            FavoriteSearchScope.entries.forEach { scopeOption ->
                                AppFilterChip(
                                    selected = favoriteSearchScope == scopeOption,
                                    onClick = { favoriteSearchScope = scopeOption },
                                    label = { AppText(stringResource(if (scopeOption == FavoriteSearchScope.CURRENT_FOLDER) R.string.w13_scope_current_folder else R.string.w13_scope_all_folders)) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
                    }

                    if (historyViewModel != null) {
                        val onHistoryFilterSelected: (HistoryContentFilter) -> Unit = { filter ->
                            val targetPage = historyFilters.indexOf(filter).coerceAtLeast(0)
                            val changed = filter != historyContentFilter
                            if (changed) {
                                historyContentFilter = filter
                                selectedHistoryKeys = emptySet()
                            }
                            val needsPagerSync = shouldSyncHistoryPagerToTarget(
                                currentPage = historyPagerState.currentPage,
                                currentPageOffsetFraction = historyPagerState.currentPageOffsetFraction,
                                targetPage = targetPage,
                                isTabSelectionInProgress = historyPagerState.isTabSelectionInProgress,
                            )
                            val alreadyTargetingPage =
                                historyPagerState.tabSelectedPage == targetPage &&
                                    historyTabSwitchJob?.isActive == true
                            if (needsPagerSync && !alreadyTargetingPage) {
                                historyTabSwitchJob?.cancel()
                                historyTabSwitchJob = scope.launch(
                                    start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED,
                                ) {
                                    animatePagerSelection(historyPagerState, targetPage)
                                    if (changed) {
                                        historyPagerGridStates[targetPage]?.scrollToItem(0)
                                    }
                                }
                            } else if (changed && !needsPagerSync) {
                                scope.launch {
                                    historyPagerGridStates[targetPage]?.scrollToItem(0)
                                }
                            }
                        }
                        CommonListHistoryFilters(
                            isHistoryPaused = isHistoryPaused,
                            onToggleHistoryPause = historyViewModel::toggleHistoryPause,
                            commonListTabsVisible = commonListHeaderCollapseMode == CommonListHeaderCollapseMode.ALWAYS_VISIBLE || commonListTabsVisible,
                            historyFilters = historyFilters,
                            historyContentFilter = historyContentFilter,
                            onHistoryFilterSelected = onHistoryFilterSelected,
                            isHistoryBatchMode = isHistoryBatchMode,
                            historyFilterChrome = historyFilterChrome,
                            visibleHeaderBackdrop = visibleHeaderBackdrop,
                            historyPagerState = historyPagerState,
                        )
                    }

                    if (favoriteViewModel != null) {
                        Spacer(modifier = Modifier.height(favoriteHeaderLayout.headerBottomPaddingDp.dp))
                    }
                    },
                    measurePolicy = rememberCommonListHeaderMeasurePolicy(
                        supportsCollapsibleCommonListHeader = supportsCollapsibleCommonListHeader,
                        commonListViewportWidthPx = commonListViewportWidthPx,
                        statusBarHeightPx = statusBarHeightPx,
                        headerOffsetPxState = commonListHeaderOffsetPxState,
                    ),
                )
                }
            }

            CommonListBottomOverlays(
                isBatchActionMode = isBatchActionMode,
                isFavoriteCategorySelectionMode = isFavoriteCategorySelectionMode,
                bottomOverlayPadding = bottomOverlayPadding,
                batchActions = batchActions,
                shouldShowBackToTop = shouldShowBackToTop,
                isCurrentPage = isCurrentPage,
                activeCommonListScrollState = activeCommonListScrollState,
                coroutineScope = coroutineScope,
                scrollCommonListToTop = ::scrollCommonListToTop,
                commonListBottomPadding = commonListBottomPadding,
                commonListChromeBackdrop = commonListChromeBackdrop,
                pinchPillVisible = pinchPillVisible,
                pinchListColumns = pinchListColumns,
            )

        }
        }
    }

    CommonListManagementDialogsHost(
        context = context,
        coroutineScope = coroutineScope,
        state = state,
        searchQuery = searchQuery,
        accountIdentity = accountIdentity,
        personalListColumns = personalListColumns,
        showFullVideoCardContent = homeSettings.showFullVideoCardContent,
        primaryGridState = primaryGridState,
        historyViewModel = historyViewModel,
        isHistoryManagementBusy = isHistoryManagementBusy,
        historyPagerState = historyPagerState,
        historyFilters = historyFilters,
        historyPagerGridStates = historyPagerGridStates,
        showHistoryBatchDeleteConfirm = showHistoryBatchDeleteConfirm,
        onDismissHistoryBatchDeleteConfirm = { showHistoryBatchDeleteConfirm = false },
        selectedHistoryKeys = selectedHistoryKeys,
        onClearHistoryBatchSelection = {
            selectedHistoryKeys = emptySet()
            isHistoryBatchMode = false
        },
        showHistoryClearConfirm = showHistoryClearConfirm,
        onDismissHistoryClearConfirm = { showHistoryClearConfirm = false },
        showHistoryDeleteViewedConfirm = showHistoryDeleteViewedConfirm,
        onDismissHistoryDeleteViewedConfirm = { showHistoryDeleteViewedConfirm = false },
        pendingHistorySingleDeleteKey = pendingHistorySingleDeleteKey,
        onClearPendingHistorySingleDeleteKey = { pendingHistorySingleDeleteKey = null },
        pendingFavoriteSingleRemove = pendingFavoriteSingleRemove,
        onDismissPendingFavoriteSingleRemove = { pendingFavoriteSingleRemove = null },
        favoriteSearchScope = resolveFavoriteVideoSearchScope(
            isSearchDestination = isSearchDestination,
            selectedScope = favoriteSearchScope,
        ),
        likedVideosViewModel = likedVideosViewModel,
        favoriteDetailRenderKey = favoriteDetailRenderKey,
        isManagingLikes = isManagingLikes,
        isLoadingLikedFolders = isLoadingLikedFolders,
        likedFavoriteFolders = likedFavoriteFolders,
        showLikedFoldersState = showLikedFoldersState,
        selectedLikedFolderIdState = selectedLikedFolderIdState,
        isLikedBatchModeState = isLikedBatchModeState,
        selectedLikedKeysState = selectedLikedKeysState,
        pendingLikedRemoveState = pendingLikedRemoveState,
        favoriteViewModel = favoriteViewModel,
        foldersState = foldersState,
        selectedFolderIndex = selectedFolderIndex,
        activeFavoriteItems = activeFavoriteItems,
        isFavoriteFolderSelectionMode = isFavoriteFolderSelectionMode,
        selectedFavoriteFolderIds = selectedFavoriteFolderIds,
        favoriteFolderPermissions = favoriteFolderPermissions,
        isFavoriteManaging = isFavoriteManaging,
        exitFavoriteFolderSelection = exitFavoriteFolderSelection,
        showFavoriteCleanInvalidConfirm = showFavoriteCleanInvalidConfirm,
        onDismissFavoriteCleanInvalidConfirm = { showFavoriteCleanInvalidConfirm = false },
        showFavoriteFolderDeleteConfirm = showFavoriteFolderDeleteConfirm,
        onDismissFavoriteFolderDeleteConfirm = { showFavoriteFolderDeleteConfirm = false },
        showFavoriteBatchDeleteConfirm = showFavoriteBatchDeleteConfirm,
        onDismissFavoriteBatchDeleteConfirm = { showFavoriteBatchDeleteConfirm = false },
        selectedFavoriteResourceIdsState = selectedFavoriteResourceIdsState,
        isFavoriteBatchModeState = isFavoriteBatchModeState,
        pendingFavoriteTransferCopyState = pendingFavoriteTransferCopyState,
        showMealtimeGachaState = showMealtimeGachaState,
        showCreateFavoriteFolderState = showCreateFavoriteFolderState,
        favoriteFolderEditorTitleState = favoriteFolderEditorTitleState,
        favoriteFolderEditorIntroState = favoriteFolderEditorIntroState,
        favoriteFolderEditorPrivateState = favoriteFolderEditorPrivateState,
        seasonSeriesDetailViewModel = seasonSeriesDetailViewModel,
        canCopyFavoriteDetailResources = canCopyFavoriteDetailResources,
        canManageFavoriteDetailResources = canManageFavoriteDetailResources,
        canEditFavoriteDetail = canEditFavoriteDetail,
        favoriteFolderInfo = favoriteFolderInfo,
        isFavoriteDetailManaging = isFavoriteDetailManaging,
        isFavoriteDetailBusy = isFavoriteDetailBusy,
        showFavoriteResourceOrder = showFavoriteResourceOrder,
        onDismissFavoriteResourceOrder = { showFavoriteResourceOrder = false },
        showFavoriteDetailEditor = showFavoriteDetailEditor,
        onDismissFavoriteDetailEditor = { showFavoriteDetailEditor = false },
        showFavoriteDynamicShareConfirm = showFavoriteDynamicShareConfirm,
        onDismissFavoriteDynamicShareConfirm = { showFavoriteDynamicShareConfirm = false },
        showFavoriteDetailRemoveConfirm = showFavoriteDetailRemoveConfirm,
        onDismissFavoriteDetailRemoveConfirm = { showFavoriteDetailRemoveConfirm = false },
        pendingFavoriteDetailRemoveKeys = pendingFavoriteDetailRemoveKeys,
        onClearPendingFavoriteDetailRemoveKeys = { pendingFavoriteDetailRemoveKeys = null },
        pendingFavoriteDetailTransferCopyState = pendingFavoriteDetailTransferCopyState,
        selectedFavoriteDetailTransferFolderIdState = selectedFavoriteDetailTransferFolderIdState,
        selectedFavoriteDetailKeysState = selectedFavoriteDetailKeysState,
        isFavoriteDetailBatchModeState = isFavoriteDetailBatchModeState,
        commonListBatchDownloadRequest = commonListBatchDownloadRequest,
        commonListBatchDownloadTitle = commonListBatchDownloadTitle,
        commonListBatchDownloadGroupKey = commonListBatchDownloadGroupKey,
        commonListBatchDownloadGroupTitle = commonListBatchDownloadGroupTitle,
        onDismissCommonListBatchDownloadRequest = { commonListBatchDownloadRequest = null },
        commonListBatchDownloadReport = commonListBatchDownloadReport,
        onCommonListBatchDownloadReportChange = { commonListBatchDownloadReport = it },
        onVideoClick = onVideoClick,
    )
}

private class CommonListPinchColumnsUi(
    val pillVisible: Boolean,
    val onChange: (Int) -> Unit,
    val onGestureEnd: (Int) -> Unit,
)

@Composable
private fun rememberCommonListPinchColumnsUi(
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    onChangeColumn: (Int) -> Unit,
    onGestureEndColumn: (Int) -> Unit,
): CommonListPinchColumnsUi {
    val hapticFeedback = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.REFRESH)
    var pinchPillVisible by remember { mutableStateOf(false) }
    var pinchPillDismissJob by remember { androidx.compose.runtime.mutableStateOf<Job?>(null) }
    return CommonListPinchColumnsUi(
        pillVisible = pinchPillVisible,
        onChange = { newColumns ->
            onChangeColumn(newColumns)
            hapticFeedback.performHapticFeedback(
                androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
            )
            pinchPillVisible = true
            pinchPillDismissJob?.cancel()
        },
        onGestureEnd = { finalColumns ->
            onGestureEndColumn(finalColumns)
            pinchPillDismissJob?.cancel()
            pinchPillDismissJob = coroutineScope.launch {
                kotlinx.coroutines.delay(1000)
                pinchPillVisible = false
            }
        },
    )
}

@Composable
private fun rememberCommonListHeaderMeasurePolicy(
    supportsCollapsibleCommonListHeader: Boolean,
    commonListViewportWidthPx: Int,
    statusBarHeightPx: Float,
    headerOffsetPxState: androidx.compose.runtime.MutableFloatState,
): androidx.compose.ui.layout.MeasurePolicy = remember(
    supportsCollapsibleCommonListHeader,
    commonListViewportWidthPx,
    statusBarHeightPx,
    headerOffsetPxState,
) {
    androidx.compose.ui.layout.MeasurePolicy { measurables, constraints ->
        val boundedMaxWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            commonListViewportWidthPx
        }
        val childConstraints = constraints.copy(
            minWidth = 0,
            maxWidth = boundedMaxWidth,
            minHeight = 0,
        )
        val placeables = measurables.map { it.measure(childConstraints) }
        val width = placeables.maxOfOrNull { it.width }
            ?.coerceIn(constraints.minWidth, boundedMaxWidth)
            ?: constraints.minWidth
        if (supportsCollapsibleCommonListHeader && placeables.isNotEmpty()) {
            val offset = headerOffsetPxState.floatValue.toInt()
            val height = (placeables.sumOf { it.height } + offset)
                .coerceIn(statusBarHeightPx.toInt().coerceAtLeast(constraints.minHeight), constraints.maxHeight)
            layout(width, height) {
                var y = offset
                placeables.forEach { placeable ->
                    placeable.placeRelative(0, y)
                    y += placeable.height
                }
            }
        } else {
            val height = placeables.sumOf { it.height }
                .coerceIn(constraints.minHeight, constraints.maxHeight)
            layout(width, height) {
                var y = 0
                placeables.forEach { placeable ->
                    placeable.placeRelative(0, y)
                    y += placeable.height
                }
            }
        }
    }
}

@Composable
private fun BoxScope.CommonListBottomOverlays(
    isBatchActionMode: Boolean,
    isFavoriteCategorySelectionMode: Boolean,
    bottomOverlayPadding: Dp,
    batchActions: @Composable () -> Unit,
    shouldShowBackToTop: Boolean,
    isCurrentPage: Boolean,
    activeCommonListScrollState: () -> CommonListScrollState,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    scrollCommonListToTop: suspend () -> Unit,
    commonListBottomPadding: Dp,
    commonListChromeBackdrop: Backdrop?,
    pinchPillVisible: Boolean,
    pinchListColumns: Int,
) {
    if (isBatchActionMode && !isFavoriteCategorySelectionMode) {
        AppFloatingToolbar(
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(start = 12.dp, end = 12.dp, bottom = bottomOverlayPadding + 12.dp),
        ) {
            batchActions()
        }
    }

    AppLiquidGlassBackToTopButton(
        visible = !isBatchActionMode && rememberBackToTopButtonEnabled() && shouldShowBackToTop,
        statusBarCanScroll = {
            isCurrentPage && !isBatchActionMode && when (val scrollState = activeCommonListScrollState()) {
                is CommonListScrollState.Grid -> scrollState.state.canScrollBackward
                is CommonListScrollState.List -> scrollState.state.canScrollBackward
            }
        },
        onClick = {
            coroutineScope.launch {
                scrollCommonListToTop()
            }
        },
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = AppSpacingTokens.Large + AppSpacingTokens.ExtraSmall, bottom = commonListBottomPadding + AppSpacingTokens.Medium),
        backdrop = commonListChromeBackdrop,
    )

    GridPinchColumnHudPill(
        visible = pinchPillVisible,
        columns = pinchListColumns,
        backdrop = commonListChromeBackdrop,
        modifier = Modifier.align(Alignment.Center),
    )
}

private class CommonListHeaderCollapseCoordinator(
    val headerOffsetPxState: androidx.compose.runtime.MutableFloatState,
    val bottomBarScrollHideConnection: NestedScrollConnection,
    val headerScrollConnection: NestedScrollConnection,
)

@Composable
private fun rememberCommonListHeaderCollapseCoordinator(
    scope: kotlinx.coroutines.CoroutineScope,
    headerSettleMotionSpec: androidx.compose.animation.core.AnimationSpec<Float>,
    supportsCollapsibleCommonListHeader: Boolean,
    commonListHeaderCollapseMode: CommonListHeaderCollapseMode,
    commonListHeaderCollapseEnabled: Boolean,
    headerHeightPx: Int,
    statusBarHeightPx: Float,
    activeCommonListScrollState: () -> CommonListScrollState,
    bottomBarChromeScrollOffset: androidx.compose.runtime.MutableFloatState,
    shouldAutoHideBottomBar: Boolean,
    isCurrentPage: Boolean,
    setBottomBarVisible: (Boolean) -> Unit,
    favoriteContentMode: FavoriteContentMode,
    pagerState: androidx.compose.foundation.pager.PagerState,
    historyViewModel: HistoryViewModel?,
    isHistoryManagementBusy: Boolean,
    historyPagerState: androidx.compose.foundation.pager.PagerState,
    isSubscribedBrowse: Boolean,
    favoritePagerGridStatesSize: Int,
): CommonListHeaderCollapseCoordinator {
    val headerOffsetPxState = remember { mutableFloatStateOf(0f) }
    var commonListHeaderSettleJob by remember { androidx.compose.runtime.mutableStateOf<Job?>(null) }
    var commonListHeaderSettleTargetPx by remember { mutableFloatStateOf(0f) }
    val headerScrollDirection = remember(commonListHeaderCollapseMode, activeCommonListScrollState) { floatArrayOf(0f) }
    val commonListHeaderMaxCollapsePx = if (commonListHeaderCollapseEnabled) {
        (headerHeightPx.toFloat() - statusBarHeightPx).coerceAtLeast(0f)
    } else {
        0f
    }
    fun animateCommonListHeaderOffsetTo(targetOffsetPx: Float) {
        if (commonListHeaderSettleJob?.isActive == true && commonListHeaderSettleTargetPx == targetOffsetPx) return
        commonListHeaderSettleJob?.cancel()
        commonListHeaderSettleJob = null
        commonListHeaderSettleTargetPx = targetOffsetPx
        if (kotlin.math.abs(headerOffsetPxState.floatValue - targetOffsetPx) <= 0.5f) {
            headerOffsetPxState.floatValue = targetOffsetPx
            return
        }
        commonListHeaderSettleJob = scope.launch {
            animate(
                initialValue = headerOffsetPxState.floatValue,
                targetValue = targetOffsetPx,
                animationSpec = headerSettleMotionSpec,
            ) { value, _ ->
                headerOffsetPxState.floatValue = value
            }
        }.also { job ->
            job.invokeOnCompletion {
                if (commonListHeaderSettleJob === job) {
                    commonListHeaderSettleJob = null
                }
            }
        }
    }
    val isCommonListAtTop by remember(activeCommonListScrollState) {
        derivedStateOf {
            when (val scrollState = activeCommonListScrollState()) {
                is CommonListScrollState.Grid ->
                    scrollState.state.firstVisibleItemIndex == 0 &&
                        scrollState.state.firstVisibleItemScrollOffset == 0
                is CommonListScrollState.List ->
                    scrollState.state.firstVisibleItemIndex == 0 &&
                        scrollState.state.firstVisibleItemScrollOffset == 0
            }
        }
    }
    val bottomBarScrollHideConnection =
        com.android.purebilibili.core.ui.rememberBottomBarScrollHideConnection(
            chromeScrollOffset = bottomBarChromeScrollOffset,
            autoHideEnabled = shouldAutoHideBottomBar,
            isAtTop = {
                when (val scrollState = activeCommonListScrollState()) {
                    is CommonListScrollState.Grid ->
                        scrollState.state.firstVisibleItemIndex == 0 &&
                            scrollState.state.firstVisibleItemScrollOffset <
                            com.android.purebilibili.core.ui.BottomBarScrollHideTopRevealPx
                    is CommonListScrollState.List ->
                        scrollState.state.firstVisibleItemIndex == 0 &&
                            scrollState.state.firstVisibleItemScrollOffset <
                            com.android.purebilibili.core.ui.BottomBarScrollHideTopRevealPx
                }
            },
            isActivePage = isCurrentPage,
            onVisibilityIntent = { intent ->
                when (intent) {
                    com.android.purebilibili.core.ui.BottomBarScrollHideIntent.SHOW ->
                        setBottomBarVisible(true)
                    com.android.purebilibili.core.ui.BottomBarScrollHideIntent.HIDE ->
                        setBottomBarVisible(false)
                }
            },
        )
    LaunchedEffect(shouldAutoHideBottomBar) {
        if (!shouldAutoHideBottomBar) {
            setBottomBarVisible(true)
            bottomBarChromeScrollOffset.value = 0f
        }
    }
    val isCommonListScrollInProgress by remember(activeCommonListScrollState) {
        derivedStateOf {
            when (val scrollState = activeCommonListScrollState()) {
                is CommonListScrollState.Grid -> scrollState.state.isScrollInProgress
                is CommonListScrollState.List -> scrollState.state.isScrollInProgress
            }
        }
    }
    val globalFeedScrollInProgress = com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress.current
    if (isCurrentPage) {
        SideEffect {
            globalFeedScrollInProgress.value = isCommonListScrollInProgress
        }
    }
    DisposableEffect(isCurrentPage) {
        if (!isCurrentPage) {
            globalFeedScrollInProgress.value = false
        }
        onDispose {
            if (isCurrentPage) {
                globalFeedScrollInProgress.value = false
            }
        }
    }
    LaunchedEffect(
        commonListHeaderCollapseMode,
        isCommonListAtTop,
        isCommonListScrollInProgress,
        headerHeightPx,
        supportsCollapsibleCommonListHeader,
        favoriteContentMode,
        pagerState.isScrollInProgress,
        historyViewModel,
        historyPagerState.isScrollInProgress,
    ) {
        if (favoriteContentMode == FavoriteContentMode.PAGER && pagerState.isScrollInProgress) {
            return@LaunchedEffect
        }
        if (historyViewModel != null && historyPagerState.isScrollInProgress) {
            return@LaunchedEffect
        }
        if (
            !supportsCollapsibleCommonListHeader ||
            commonListHeaderCollapseMode == CommonListHeaderCollapseMode.ALWAYS_VISIBLE ||
            (isCommonListAtTop && !isCommonListScrollInProgress)
        ) {
            animateCommonListHeaderOffsetTo(0f)
        }
    }
    LaunchedEffect(
        commonListHeaderCollapseMode,
        commonListHeaderMaxCollapsePx,
        supportsCollapsibleCommonListHeader,
        isSubscribedBrowse,
        favoriteContentMode,
        pagerState.settledPage,
        favoritePagerGridStatesSize,
        activeCommonListScrollState,
    ) {
        snapshotFlow {
            when (val scrollState = activeCommonListScrollState()) {
                is CommonListScrollState.Grid -> Triple(
                    scrollState.state.firstVisibleItemIndex,
                    scrollState.state.firstVisibleItemScrollOffset,
                    scrollState.state.isScrollInProgress,
                )
                is CommonListScrollState.List -> Triple(
                    scrollState.state.firstVisibleItemIndex,
                    scrollState.state.firstVisibleItemScrollOffset,
                    scrollState.state.isScrollInProgress,
                )
            }
        }
            .distinctUntilChanged()
            .collect { (firstVisibleItemIndex, firstVisibleItemScrollOffset, isScrollInProgress) ->
                if (!isScrollInProgress) {
                    val targetOffsetPx = resolveCommonListHeaderOffsetForSettledContent(
                        firstVisibleItemIndex = firstVisibleItemIndex,
                        firstVisibleItemScrollOffset = firstVisibleItemScrollOffset,
                        maxCollapsePx = commonListHeaderMaxCollapsePx,
                        currentOffsetPx = headerOffsetPxState.floatValue,
                        lastScrollDeltaYPx = headerScrollDirection[0],
                        mode = if (supportsCollapsibleCommonListHeader) {
                            commonListHeaderCollapseMode
                        } else {
                            CommonListHeaderCollapseMode.ALWAYS_VISIBLE
                        },
                    )
                    animateCommonListHeaderOffsetTo(targetOffsetPx)
                }
            }
    }
    val headerScrollConnection = remember(
        commonListHeaderCollapseMode,
        commonListHeaderMaxCollapsePx,
        isCommonListAtTop,
        supportsCollapsibleCommonListHeader,
        headerScrollDirection,
    ) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (
                    !supportsCollapsibleCommonListHeader ||
                    kotlin.math.abs(available.y) < 0.5f ||
                    kotlin.math.abs(available.y) < kotlin.math.abs(available.x)
                ) {
                    return Offset.Zero
                }
                headerScrollDirection[0] = available.y
                if (isCommonListAtTop && available.y > 0f) {
                    animateCommonListHeaderOffsetTo(0f)
                    return Offset.Zero
                }
                commonListHeaderSettleJob?.cancel()
                commonListHeaderSettleJob = null
                headerOffsetPxState.floatValue = resolveCommonListHeaderOffsetAfterContentScroll(
                    currentOffsetPx = headerOffsetPxState.floatValue,
                    contentConsumedDeltaYPx = available.y,
                    maxCollapsePx = commonListHeaderMaxCollapsePx,
                    isAtTop = isCommonListAtTop,
                    mode = commonListHeaderCollapseMode,
                )
                return Offset.Zero
            }
        }
    }
    return CommonListHeaderCollapseCoordinator(
        headerOffsetPxState = headerOffsetPxState,
        bottomBarScrollHideConnection = bottomBarScrollHideConnection,
        headerScrollConnection = headerScrollConnection,
    )
}

@Composable
private fun CommonListBatchActionButtons(
    context: android.content.Context,
    state: ListUiState,
    searchQuery: String,
    favoriteDetailRenderKey: (VideoItem) -> String,
    isLikedBatchMode: Boolean,
    likedVideosViewModel: LikedVideosViewModel?,
    isManagingLikes: Boolean,
    likedBatchRemove: Boolean,
    selectedLikedKeys: Set<String>,
    onSelectedLikedKeysChange: (Set<String>) -> Unit,
    onPendingLikedRemove: () -> Unit,
    onBatchDownloadLiked: () -> Unit,
    onOpenLikedFolders: () -> Unit,
    isFavoriteFolderSelectionMode: Boolean,
    foldersState: List<FavFolder>,
    selectedFavoriteFolderIds: Set<Long>,
    selectedFavoriteFolders: List<FavFolder>,
    favoriteFolderPermissions: FavoriteFolderBatchPermissions,
    isFavoriteManaging: Boolean,
    onSelectedFavoriteFolderIdsChange: (Set<Long>) -> Unit,
    onShowFavoriteFolderDeleteConfirm: () -> Unit,
    onShowFavoriteCleanInvalidConfirm: () -> Unit,
    exitFavoriteFolderSelection: () -> Unit,
    isFavoriteBatchMode: Boolean,
    activeFavoriteItems: List<VideoItem>,
    selectedFavoriteResourceIds: Set<Long>,
    onSelectedFavoriteResourceIdsChange: (Set<Long>) -> Unit,
    onStartFavoriteTransfer: (Boolean) -> Unit,
    onShowFavoriteBatchDeleteConfirm: () -> Unit,
    historyViewModel: HistoryViewModel?,
    isHistoryBatchMode: Boolean,
    visibleHistoryItems: List<VideoItem>,
    selectedHistoryKeys: Set<String>,
    onSelectedHistoryKeysChange: (Set<String>) -> Unit,
    onShowHistoryBatchDeleteConfirm: () -> Unit,
    canCopyFavoriteDetailResources: Boolean,
    canManageFavoriteDetailResources: Boolean,
    isFavoriteDetailBatchMode: Boolean,
    isFavoriteDetailManaging: Boolean,
    seasonSeriesDetailViewModel: SeasonSeriesDetailViewModel?,
    selectedFavoriteDetailKeys: Set<String>,
    onSelectedFavoriteDetailKeysChange: (Set<String>) -> Unit,
    onStartFavoriteDetailTransfer: (Boolean) -> Unit,
    onShowFavoriteDetailRemoveConfirm: () -> Unit,
) {
    if (isLikedBatchMode && likedVideosViewModel != null) {
        val selectable = filterCommonListVideosByQuery(state.items, searchQuery)
            .filter { it.id > 0 }.map(favoriteDetailRenderKey).toSet()
        val allSelected = selectable.isNotEmpty() && selectedLikedKeys.containsAll(selectable)
        AppTextButton(enabled = !isManagingLikes, onClick = {
            onSelectedLikedKeysChange(if (allSelected) emptySet() else selectable)
        }) { AppText(stringResource(if (allSelected) R.string.sm_dl_unselect_all else R.string.sm_dl_select_all)) }
        AppTextButton(enabled = selectedLikedKeys.isNotEmpty() && !isManagingLikes, onClick = onOpenLikedFolders) {
            AppText(stringResource(R.string.pm_lst_collect))
        }
        AppTextButton(enabled = selectedLikedKeys.isNotEmpty() && !isManagingLikes, onClick = onBatchDownloadLiked) {
            AppText(stringResource(R.string.w13_cache))
        }
        AppTextButton(enabled = selectedLikedKeys.isNotEmpty() && !isManagingLikes, onClick = onPendingLikedRemove) {
            AppText(stringResource(R.string.pm_aud_unlike), color = AppContentColors.error())
        }
    }
    if (isFavoriteFolderSelectionMode) {
        FavoriteFolderBatchActions(
            folders = filterFavoriteFoldersByQuery(foldersState, searchQuery),
            selectedIds = selectedFavoriteFolderIds,
            permissions = favoriteFolderPermissions,
            busy = isFavoriteManaging,
            onSelectionChange = onSelectedFavoriteFolderIdsChange,
            onDelete = onShowFavoriteFolderDeleteConfirm,
            onClean = onShowFavoriteCleanInvalidConfirm,
            onShare = {
                com.android.purebilibili.core.util.ShareUtils.shareText(
                    context = context,
                    subject = context.getString(R.string.pm_lst_share_folder),
                    text = favoriteFolderShareText(selectedFavoriteFolders),
                    chooserTitle = context.getString(R.string.pm_lst_share_folder),
                )
                exitFavoriteFolderSelection()
            },
        )
    }
    if (isFavoriteBatchMode) {
        val selectableIds = activeFavoriteItems
            .filterNot { it.isCollectionResource }
            .map { it.id }
            .filter { it > 0L }
            .toSet()
        val allSelected = selectableIds.isNotEmpty() &&
            selectedFavoriteResourceIds.containsAll(selectableIds)
        AppTextButton(
            onClick = {
                onSelectedFavoriteResourceIdsChange(if (allSelected) emptySet() else selectableIds)
            }
        ) {
            AppText(stringResource(if (allSelected) R.string.sm_dl_unselect_all else R.string.sm_dl_select_all))
        }
        AppTextButton(
            enabled = selectedFavoriteResourceIds.isNotEmpty() && !isFavoriteManaging,
            onClick = { onStartFavoriteTransfer(true) },
        ) {
            AppText(stringResource(R.string.pm_lst_copy_btn))
        }
        AppTextButton(
            enabled = selectedFavoriteResourceIds.isNotEmpty() && !isFavoriteManaging,
            onClick = { onStartFavoriteTransfer(false) },
        ) {
            AppText(stringResource(R.string.pm_lst_move_btn))
        }
        AppTextButton(
            enabled = selectedFavoriteResourceIds.isNotEmpty() && !isFavoriteManaging,
            onClick = onShowFavoriteBatchDeleteConfirm,
        ) {
            AppText(
                stringResource(R.string.common_delete),
                color = AppContentColors.error(),
            )
        }
    }
    if (historyViewModel != null && isHistoryBatchMode && visibleHistoryItems.isNotEmpty()) {
        val visibleHistoryKeys = visibleHistoryItems
            .map(historyViewModel::resolveHistoryRenderKey)
            .toSet()
        val allSelected = visibleHistoryKeys.isNotEmpty() &&
            selectedHistoryKeys.containsAll(visibleHistoryKeys)
        AppTextButton(
            onClick = {
                onSelectedHistoryKeysChange(if (allSelected) emptySet() else visibleHistoryKeys)
            }
        ) {
            AppText(stringResource(if (allSelected) R.string.sm_dl_unselect_all else R.string.sm_dl_select_all))
        }
        AppTextButton(
            enabled = selectedHistoryKeys.isNotEmpty(),
            onClick = onShowHistoryBatchDeleteConfirm,
        ) {
            AppText(
                stringResource(R.string.pm_lst_remove_btn),
                color = AppContentColors.error(),
            )
        }
    }
    if (canCopyFavoriteDetailResources && isFavoriteDetailBatchMode && seasonSeriesDetailViewModel != null) {
        val detailKeys = state.items
            .map(favoriteDetailRenderKey)
            .filter { it.isNotBlank() }
            .toSet()
        val detailAllSelected = detailKeys.isNotEmpty() &&
            selectedFavoriteDetailKeys.containsAll(detailKeys)
        AppTextButton(
            onClick = {
                onSelectedFavoriteDetailKeysChange(if (detailAllSelected) emptySet() else detailKeys)
            }
        ) {
            AppText(stringResource(if (detailAllSelected) R.string.sm_dl_unselect_all else R.string.sm_dl_select_all))
        }
        AppTextButton(
            enabled = selectedFavoriteDetailKeys.isNotEmpty() && !isFavoriteDetailManaging,
            onClick = { onStartFavoriteDetailTransfer(true) },
        ) {
            AppText(stringResource(R.string.pm_lst_copy_btn))
        }
        if (canManageFavoriteDetailResources) {
            AppTextButton(
                enabled = selectedFavoriteDetailKeys.isNotEmpty() && !isFavoriteDetailManaging,
                onClick = { onStartFavoriteDetailTransfer(false) },
            ) {
                AppText(stringResource(R.string.pm_lst_move_btn))
            }
            AppTextButton(
                enabled = selectedFavoriteDetailKeys.isNotEmpty() && !isFavoriteDetailManaging,
                onClick = onShowFavoriteDetailRemoveConfirm,
            ) {
                AppText(
                    stringResource(R.string.pm_lst_remove_btn),
                    color = AppContentColors.error(),
                )
            }
        }
    }
}

@Composable
private fun CommonListManagementDialogsHost(
    context: android.content.Context,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    state: ListUiState,
    searchQuery: String,
    accountIdentity: com.android.purebilibili.core.store.AccountSessionIdentity,
    personalListColumns: Int,
    showFullVideoCardContent: Boolean,
    primaryGridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    historyViewModel: HistoryViewModel?,
    isHistoryManagementBusy: Boolean,
    historyPagerState: androidx.compose.foundation.pager.PagerState,
    historyFilters: List<HistoryContentFilter>,
    historyPagerGridStates: Map<Int, androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState>,
    showHistoryBatchDeleteConfirm: Boolean,
    onDismissHistoryBatchDeleteConfirm: () -> Unit,
    selectedHistoryKeys: Set<String>,
    onClearHistoryBatchSelection: () -> Unit,
    showHistoryClearConfirm: Boolean,
    onDismissHistoryClearConfirm: () -> Unit,
    showHistoryDeleteViewedConfirm: Boolean,
    onDismissHistoryDeleteViewedConfirm: () -> Unit,
    pendingHistorySingleDeleteKey: String?,
    onClearPendingHistorySingleDeleteKey: () -> Unit,
    pendingFavoriteSingleRemove: Pair<VideoItem, Boolean>?,
    onDismissPendingFavoriteSingleRemove: () -> Unit,
    favoriteSearchScope: FavoriteSearchScope,
    likedVideosViewModel: LikedVideosViewModel?,
    favoriteDetailRenderKey: (VideoItem) -> String,
    isManagingLikes: Boolean,
    isLoadingLikedFolders: Boolean,
    likedFavoriteFolders: List<FavFolder>,
    showLikedFoldersState: MutableState<Boolean>,
    selectedLikedFolderIdState: MutableState<Long?>,
    isLikedBatchModeState: MutableState<Boolean>,
    selectedLikedKeysState: MutableState<Set<String>>,
    pendingLikedRemoveState: MutableState<Boolean>,
    favoriteViewModel: FavoriteViewModel?,
    foldersState: List<FavFolder>,
    selectedFolderIndex: Int,
    activeFavoriteItems: List<VideoItem>,
    isFavoriteFolderSelectionMode: Boolean,
    selectedFavoriteFolderIds: Set<Long>,
    favoriteFolderPermissions: FavoriteFolderBatchPermissions,
    isFavoriteManaging: Boolean,
    exitFavoriteFolderSelection: () -> Unit,
    showFavoriteCleanInvalidConfirm: Boolean,
    onDismissFavoriteCleanInvalidConfirm: () -> Unit,
    showFavoriteFolderDeleteConfirm: Boolean,
    onDismissFavoriteFolderDeleteConfirm: () -> Unit,
    showFavoriteBatchDeleteConfirm: Boolean,
    onDismissFavoriteBatchDeleteConfirm: () -> Unit,
    selectedFavoriteResourceIdsState: MutableState<Set<Long>>,
    isFavoriteBatchModeState: MutableState<Boolean>,
    pendingFavoriteTransferCopyState: MutableState<Boolean?>,
    showMealtimeGachaState: MutableState<Boolean>,
    showCreateFavoriteFolderState: MutableState<Boolean>,
    favoriteFolderEditorTitleState: MutableState<String>,
    favoriteFolderEditorIntroState: MutableState<String>,
    favoriteFolderEditorPrivateState: MutableState<Boolean>,
    seasonSeriesDetailViewModel: SeasonSeriesDetailViewModel?,
    canCopyFavoriteDetailResources: Boolean,
    canManageFavoriteDetailResources: Boolean,
    canEditFavoriteDetail: Boolean,
    favoriteFolderInfo: FavoriteInfo?,
    isFavoriteDetailManaging: Boolean,
    isFavoriteDetailBusy: Boolean,
    showFavoriteResourceOrder: Boolean,
    onDismissFavoriteResourceOrder: () -> Unit,
    showFavoriteDetailEditor: Boolean,
    onDismissFavoriteDetailEditor: () -> Unit,
    showFavoriteDynamicShareConfirm: Boolean,
    onDismissFavoriteDynamicShareConfirm: () -> Unit,
    showFavoriteDetailRemoveConfirm: Boolean,
    onDismissFavoriteDetailRemoveConfirm: () -> Unit,
    pendingFavoriteDetailRemoveKeys: Set<String>?,
    onClearPendingFavoriteDetailRemoveKeys: () -> Unit,
    pendingFavoriteDetailTransferCopyState: MutableState<Boolean?>,
    selectedFavoriteDetailTransferFolderIdState: MutableState<Long?>,
    selectedFavoriteDetailKeysState: MutableState<Set<String>>,
    isFavoriteDetailBatchModeState: MutableState<Boolean>,
    commonListBatchDownloadRequest: List<FeedDownloadVideo>?,
    commonListBatchDownloadTitle: String?,
    commonListBatchDownloadGroupKey: String?,
    commonListBatchDownloadGroupTitle: String?,
    onDismissCommonListBatchDownloadRequest: () -> Unit,
    commonListBatchDownloadReport: FeedBatchDownloadReport?,
    onCommonListBatchDownloadReportChange: (FeedBatchDownloadReport?) -> Unit,
    onVideoClick: (String, Long, String, Boolean) -> Unit,
) {
    if (showHistoryBatchDeleteConfirm && historyViewModel != null) {
        CommonListConfirmationDialog(
            title = stringResource(R.string.pm_lst_batch_del_history_title),
            message = stringResource(R.string.pm_lst_batch_del_history_msg, selectedHistoryKeys.size),
            confirmLabel = stringResource(R.string.common_delete),
            onDismiss = onDismissHistoryBatchDeleteConfirm,
            onConfirm = {
                val targetKeys = selectedHistoryKeys
                val pageIndex = historyPagerState.currentPage
                val pageItems = filterHistoryItemsByContent(
                    items = state.items,
                    filter = historyFilters.getOrElse(pageIndex) { HistoryContentFilter.ALL },
                    resolveHistoryItem = { video ->
                        historyViewModel.getHistoryItem(historyViewModel.resolveHistoryLookupKey(video))
                    },
                )
                val filteredItems = filterCommonListVideosByQuery(pageItems, searchQuery)
                val historyRenderKeys = resolveCommonListRenderKeys(filteredItems.map(historyViewModel::resolveHistoryRenderKey))
                val visibleItemKeys = historyPagerGridStates[pageIndex]?.layoutInfo
                    ?.visibleItemsInfo.orEmpty().map { it.key.toString() }.toSet()
                val visibleIndices = if (personalListColumns > 1 && !showFullVideoCardContent) {
                    resolveCommonListAlignedRows(filteredItems, historyRenderKeys, personalListColumns)
                        .filter { it.key in visibleItemKeys }
                        .flatMap { it.indices.toList() }
                } else {
                    historyRenderKeys.indices.filter { historyRenderKeys[it] in visibleItemKeys }
                }
                val visibleKeys = visibleIndices.map { historyViewModel.resolveHistoryRenderKey(filteredItems[it]) }.toSet()
                historyViewModel.startVideosDissolve(targetKeys, visibleKeys)
                onClearHistoryBatchSelection()
                onDismissHistoryBatchDeleteConfirm()
            },
        )
    }

    LikedVideoManagementDialogs(
        likedVideosViewModel = likedVideosViewModel,
        videosProvider = { state.items },
        favoriteDetailRenderKey = favoriteDetailRenderKey,
        isManagingLikes = isManagingLikes,
        isLoadingLikedFolders = isLoadingLikedFolders,
        likedFavoriteFolders = likedFavoriteFolders,
        showLikedFoldersState = showLikedFoldersState,
        selectedLikedFolderIdState = selectedLikedFolderIdState,
        isLikedBatchModeState = isLikedBatchModeState,
        selectedLikedKeysState = selectedLikedKeysState,
        pendingLikedRemoveState = pendingLikedRemoveState,
    )

    if (showFavoriteCleanInvalidConfirm && favoriteViewModel != null && isFavoriteFolderSelectionMode) {
        CommonListConfirmationDialog(
            title = stringResource(R.string.pm_lst_clean_invalid_title),
            message = stringResource(R.string.pm_lst_clean_invalid_msg, selectedFavoriteFolderIds.size),
            confirmLabel = stringResource(R.string.pm_lst_clean_confirm),
            confirmEnabled = favoriteFolderPermissions.canClean && !isFavoriteManaging,
            onDismiss = onDismissFavoriteCleanInvalidConfirm,
            onConfirm = {
                favoriteViewModel.cleanInvalidFavoriteFolders(selectedFavoriteFolderIds, exitFavoriteFolderSelection)
                onDismissFavoriteCleanInvalidConfirm()
            },
        )
    }

    CommonListMealtimeGacha(
        showMealtimeGachaState = showMealtimeGachaState,
        isHistory = historyViewModel != null,
        isFavorite = favoriteViewModel != null,
        favoriteItemsProvider = { activeFavoriteItems },
        historyItemsProvider = { state.items },
        onVideoClick = onVideoClick,
    )

    CreateFavoriteFolderDialogHost(
        favoriteViewModel = favoriteViewModel,
        isFavoriteManaging = isFavoriteManaging,
        showCreateFavoriteFolderState = showCreateFavoriteFolderState,
        favoriteFolderEditorTitleState = favoriteFolderEditorTitleState,
        favoriteFolderEditorIntroState = favoriteFolderEditorIntroState,
        favoriteFolderEditorPrivateState = favoriteFolderEditorPrivateState,
        showMealtimeGachaState = showMealtimeGachaState,
    )

    if (showFavoriteResourceOrder && canManageFavoriteDetailResources && seasonSeriesDetailViewModel != null) {
        com.android.purebilibili.feature.space.FavoriteResourceOrderDialog(
            folderId = seasonSeriesDetailViewModel.favoriteOrderFolderId,
            ownerMid = seasonSeriesDetailViewModel.favoriteOrderOwnerMid,
            onDismiss = onDismissFavoriteResourceOrder,
            onSaved = { savedIdentity ->
                if (savedIdentity == com.android.purebilibili.core.store.TokenManager.accountIdentity.value) {
                    seasonSeriesDetailViewModel.onFavoriteResourceOrderSaved()
                    coroutineScope.launch { primaryGridState.scrollToItem(0) }
                }
            },
        )
    }

    if (showFavoriteDetailEditor && canEditFavoriteDetail) {
        favoriteFolderInfo?.let { folder ->
            FavoriteFolderEditorDialog(
                folder = folder,
                accountKey = accountIdentity,
                isSaving = isFavoriteDetailManaging,
                onDismiss = onDismissFavoriteDetailEditor,
                onSave = { title, intro, isPrivate, coverUri ->
                    seasonSeriesDetailViewModel?.saveFavoriteFolder(
                        title = title,
                        intro = intro,
                        isPrivate = isPrivate,
                        coverUri = coverUri,
                        onSuccess = onDismissFavoriteDetailEditor,
                    )
                },
            )
        }
    }

    if (showFavoriteFolderDeleteConfirm && favoriteViewModel != null && isFavoriteFolderSelectionMode) {
        CommonListConfirmationDialog(
            title = stringResource(R.string.pm_lst_del_folder_title),
            message = stringResource(R.string.pm_lst_del_folder_msg, selectedFavoriteFolderIds.size),
            confirmLabel = stringResource(R.string.common_delete),
            confirmEnabled = favoriteFolderPermissions.canDelete && !isFavoriteManaging,
            onDismiss = onDismissFavoriteFolderDeleteConfirm,
            onConfirm = {
                favoriteViewModel.deleteFavoriteFolders(selectedFavoriteFolderIds, exitFavoriteFolderSelection)
                onDismissFavoriteFolderDeleteConfirm()
            },
        )
    }

    if (showFavoriteDynamicShareConfirm && seasonSeriesDetailViewModel != null && seasonSeriesDetailViewModel.canShareFavoriteFolder) {
        CommonListConfirmationDialog(
            title = stringResource(R.string.pm_lst_share_to_dyn_title),
            message = stringResource(R.string.pm_lst_share_to_dyn_msg, state.title),
            confirmLabel = stringResource(R.string.pm_lst_publish_btn),
            confirmEnabled = !isFavoriteDetailBusy && seasonSeriesDetailViewModel.canShareFavoriteFolder,
            onDismiss = onDismissFavoriteDynamicShareConfirm,
            onConfirm = {
                seasonSeriesDetailViewModel.shareFavoriteFolderToDynamic()
                onDismissFavoriteDynamicShareConfirm()
            },
        )
    }

    if (showFavoriteBatchDeleteConfirm && favoriteViewModel != null) {
        CommonListConfirmationDialog(
            title = stringResource(R.string.pm_lst_batch_del_fav_title),
            message = stringResource(R.string.pm_lst_batch_del_fav_msg, selectedFavoriteResourceIdsState.value.size),
            confirmLabel = stringResource(R.string.common_delete),
            confirmEnabled = selectedFavoriteResourceIdsState.value.isNotEmpty(),
            onDismiss = onDismissFavoriteBatchDeleteConfirm,
            onConfirm = {
                favoriteViewModel.deleteSelectedFavoriteResources(selectedFavoriteResourceIdsState.value)
                selectedFavoriteResourceIdsState.value = emptySet()
                isFavoriteBatchModeState.value = false
                onDismissFavoriteBatchDeleteConfirm()
            },
        )
    }

    FavoriteFolderTransferDialogHost(
        favoriteViewModel = favoriteViewModel,
        foldersState = foldersState,
        selectedFolderIndex = selectedFolderIndex,
        pendingFavoriteTransferCopyState = pendingFavoriteTransferCopyState,
        selectedFavoriteResourceIdsState = selectedFavoriteResourceIdsState,
        isFavoriteBatchModeState = isFavoriteBatchModeState,
    )

    if (showHistoryClearConfirm && historyViewModel != null) {
        CommonListConfirmationDialog(
            title = stringResource(R.string.pm_lst_clear_history_title),
            message = resolveHistoryClearConfirmText(state.items.size),
            confirmLabel = stringResource(R.string.pm_aud_clear_queue),
            onDismiss = onDismissHistoryClearConfirm,
            onConfirm = {
                historyViewModel.clearAllHistory()
                onClearHistoryBatchSelection()
                onDismissHistoryClearConfirm()
            },
        )
    }

    if (showHistoryDeleteViewedConfirm && historyViewModel != null) {
        val viewedCount = historyViewModel.countLoadedViewedHistory()
        CommonListConfirmationDialog(
            title = stringResource(R.string.w13_history_delete_viewed),
            message = stringResource(R.string.w13_history_delete_viewed_confirm_fmt, viewedCount),
            confirmLabel = stringResource(R.string.common_delete),
            confirmEnabled = viewedCount > 0 && !isHistoryManagementBusy,
            onDismiss = onDismissHistoryDeleteViewedConfirm,
            onConfirm = {
                historyViewModel.deleteViewedHistory()
                onDismissHistoryDeleteViewedConfirm()
            },
        )
    }

    pendingFavoriteSingleRemove?.let { (video, fromSearch) ->
        if (favoriteViewModel != null) {
            CommonListConfirmationDialog(
                title = stringResource(R.string.w13_fav_remove_confirm_title),
                message = stringResource(R.string.w13_fav_remove_confirm_msg_fmt, video.title),
                confirmLabel = stringResource(R.string.pm_lst_remove_btn),
                confirmEnabled = !isFavoriteManaging,
                onDismiss = onDismissPendingFavoriteSingleRemove,
                onConfirm = {
                    favoriteViewModel.removeVideo(
                        video = video,
                        fromSearch = fromSearch,
                        searchScope = if (fromSearch) favoriteSearchScope else null,
                    )
                    onDismissPendingFavoriteSingleRemove()
                },
            )
        }
    }

    if (pendingHistorySingleDeleteKey != null && historyViewModel != null) {
        CommonListConfirmationDialog(
            title = stringResource(R.string.pm_lst_del_single_history_title),
            message = stringResource(R.string.pm_lst_del_single_history_msg),
            confirmLabel = stringResource(R.string.common_delete),
            onDismiss = onClearPendingHistorySingleDeleteKey,
            onConfirm = {
                historyViewModel.startVideoDissolve(pendingHistorySingleDeleteKey)
                onClearPendingHistorySingleDeleteKey()
            },
        )
    }

    if (showFavoriteDetailRemoveConfirm && canManageFavoriteDetailResources && seasonSeriesDetailViewModel != null) {
        CommonListConfirmationDialog(
            title = stringResource(R.string.pm_lst_unfav_title),
            message = stringResource(R.string.pm_lst_unfav_multi_msg, selectedFavoriteDetailKeysState.value.size),
            confirmLabel = stringResource(R.string.pm_lst_remove_btn),
            onDismiss = onDismissFavoriteDetailRemoveConfirm,
            onConfirm = {
                seasonSeriesDetailViewModel.removeFavoriteResources(
                    resolveFavoriteDetailResourceIds(state.items, selectedFavoriteDetailKeysState.value, favoriteDetailRenderKey)
                )
                selectedFavoriteDetailKeysState.value = emptySet()
                isFavoriteDetailBatchModeState.value = false
                onDismissFavoriteDetailRemoveConfirm()
            },
        )
    }

    pendingFavoriteDetailRemoveKeys?.takeIf { canManageFavoriteDetailResources }?.let { removeKeys ->
        CommonListConfirmationDialog(
            title = stringResource(R.string.pm_lst_unfav_title),
            message = stringResource(R.string.pm_lst_unfav_single_msg),
            confirmLabel = stringResource(R.string.pm_lst_unfav_confirm),
            onDismiss = onClearPendingFavoriteDetailRemoveKeys,
            onConfirm = {
                seasonSeriesDetailViewModel?.removeFavoriteResources(
                    resolveFavoriteDetailResourceIds(state.items, removeKeys, favoriteDetailRenderKey)
                )
                onClearPendingFavoriteDetailRemoveKeys()
            },
        )
    }

    FavoriteDetailTransferDialogHost(
        seasonSeriesDetailViewModel = seasonSeriesDetailViewModel,
        canCopyFavoriteDetailResources = canCopyFavoriteDetailResources,
        canManageFavoriteDetailResources = canManageFavoriteDetailResources,
        videosProvider = { state.items },
        favoriteDetailRenderKey = favoriteDetailRenderKey,
        pendingFavoriteDetailTransferCopyState = pendingFavoriteDetailTransferCopyState,
        selectedFavoriteDetailTransferFolderIdState = selectedFavoriteDetailTransferFolderIdState,
        selectedFavoriteDetailKeysState = selectedFavoriteDetailKeysState,
        isFavoriteDetailBatchModeState = isFavoriteDetailBatchModeState,
    )

    FeedBatchDownloadModalHost(
        request = commonListBatchDownloadRequest,
        dialogTitle = commonListBatchDownloadTitle,
        groupKeyOverride = commonListBatchDownloadGroupKey,
        groupTitleOverride = commonListBatchDownloadGroupTitle,
        onDismissRequest = onDismissCommonListBatchDownloadRequest,
        onCompleted = { completed ->
            if (completed.failures.isNotEmpty()) {
                onCommonListBatchDownloadReportChange(completed)
            } else {
                AppStatusPillBus.showOrToast(
                    context,
                    summarizeBatchDownloadQueueResult(completed.result),
                )
            }
        },
    )
    commonListBatchDownloadReport?.let { completed ->
        BatchDownloadReportDialog(
            report = completed,
            onDismiss = { onCommonListBatchDownloadReportChange(null) },
        )
    }
}

@Composable
private fun CommonListConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    dismissLabel: String? = null,
    confirmEnabled: Boolean = true,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(title) },
        text = { AppText(message) },
        confirmButton = {
            AppDialogAction(enabled = confirmEnabled, onClick = onConfirm) {
                AppText(confirmLabel)
            }
        },
        dismissButton = {
            AppDialogAction(onClick = onDismiss) {
                AppText(dismissLabel ?: stringResource(R.string.common_cancel))
            }
        },
    )
}

// 提取通用列表内容组件
@Composable
internal fun CommonListContent(
    items: List<com.android.purebilibili.data.model.response.VideoItem>,
    allowAutomaticLoadMore: Boolean = true,
    isLoading: Boolean,
    error: String?,
    searchQuery: String,
    columns: Int,
    singleColumnCardStyle: SingleColumnCardStyle = SingleColumnCardStyle.HORIZONTAL,
    isFavoritePersonalList: Boolean = false,
    // 收藏搜索结果复用通用列表内容，但卡片要和历史页搜索结果保持一致。
    useSearchResultCard: Boolean = false,
    favoriteBatchMode: Boolean = false,
    favoriteSelectedResourceIds: Set<Long> = emptySet(),
    onFavoriteToggleSelect: ((Long) -> Unit)? = null,
    onFavoriteLongPress: ((Long) -> Unit)? = null,
    spacing: androidx.compose.ui.unit.Dp,
    padding: PaddingValues,
    scrollUnderHeader: Boolean = false,
    cardAnimationEnabled: Boolean,
    cardTransitionEnabled: Boolean,
    cardMotionTier: MotionTier,
    showOnlineCount: Boolean,
    videoCardAppearance: CommonListVideoCardAppearance,
    homeDurationStyle: HomeDurationStyle = HomeDurationStyle.OUTSIDE_COVER,
    compactStatsOnCover: Boolean = false,
    showPublishTime: Boolean = false,
    replaceOwnerWithPublishTime: Boolean = false,
    onVideoClick: (String, Long, String, Boolean) -> Unit,
    onCollectionClick: ((FavoriteCollectionRoute) -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    loadMoreError: String? = null,
    onRetryLoadMore: (() -> Unit)? = null,
    onLoadMore: () -> Unit,
    onUnfavorite: ((com.android.purebilibili.data.model.response.VideoItem) -> Unit)?,
    historyDeleteSession: HistoryDeleteSession? = null,
    historyBatchMode: Boolean = false,
    historySelectedKeys: Set<String> = emptySet(),
    resolveHistoryItemKey: (com.android.purebilibili.data.model.response.VideoItem) -> String = { video ->
        video.bvid.ifBlank { video.id.toString() }
    },
    resolveHistoryLookupKey: ((com.android.purebilibili.data.model.response.VideoItem) -> String)? = null,
    resolveHistoryItem: ((com.android.purebilibili.data.model.response.VideoItem) -> HistoryItem?)? = null,
    onHistoryLongDelete: ((String) -> Unit)? = null,
    onHistoryDelete: ((String) -> Unit)? = null,
    onHistoryAddToWatchLater: ((HistoryItem) -> Unit)? = null,
    onHistoryDissolveComplete: ((String) -> Unit)? = null,
    onHistoryToggleSelect: ((String) -> Unit)? = null,
    onFavoriteDragSelectionChange: ((Set<String>) -> Unit)? = null,
    onUpClick: ((Long) -> Unit)? = null,
    onGoToLogin: (() -> Unit)? = null,
    searchPaginationFallbackEnabled: Boolean = false,
    hasMoreSearchResults: Boolean = false,
    isLoadingMoreSearchResults: Boolean = false,
    pinchEnabled: Boolean = false,
    pinchBounds: IntRange = 1..1,
    onPinchColumnsChange: (Int) -> Unit = {},
    onPinchColumnsEnd: (Int) -> Unit = {},
    gridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState? = null,
    containerWidthDp: Int? = null,
    headerContent: (@Composable () -> Unit)? = null,
    sortTransitionKey: Any? = null,
    sortTransitionScopeKey: Any? = Unit,
    sortTransitionDirection: Int = 1,
) {
    val context = LocalContext.current
    val isHistoryPersonalList = resolveHistoryItem != null
    val isPersonalList = isHistoryPersonalList || isFavoritePersonalList
    val cardVariant = resolveCommonListVideoCardVariant(
        isFavoritePersonalList = isFavoritePersonalList,
        useSearchResultCard = useSearchResultCard,
    )
    val homeFeedCardStyle by remember(context) { SettingsManager.getHomeFeedCardStyle(context) }
        .collectAsStateWithLifecycle(initialValue = HomeFeedCardStyle.DEFAULT)
    val cardLayout = remember(homeFeedCardStyle) {
        com.android.purebilibili.feature.home.resolveHomeFeedCardLayout(homeFeedCardStyle)
    }
    val gridOuterPaddingDp = if (isPersonalList) 12 else cardLayout.outerPaddingDp
    val gridItemSpacingDp = if (isPersonalList) 12 else cardLayout.itemSpacingDp
    val listDensity = LocalDensity.current
    val effectiveContainerWidthDp = (
        containerWidthDp ?: LocalWindowSizeClass.current.widthDp.value.toInt()
    ).coerceAtLeast(1)
    val commonListCoverRequestSpec = remember(
        homeFeedCardStyle,
        effectiveContainerWidthDp,
        listDensity.density,
        columns,
        gridOuterPaddingDp,
        gridItemSpacingDp,
        isHistoryPersonalList,
    ) {
        val safeColumns = columns.coerceAtLeast(1)
        val viewportWidthDp = if (safeColumns == 1) {
            minOf(
                effectiveContainerWidthDp.toFloat(),
                resolveCommonListSingleColumnMaxWidth().value,
            )
        } else {
            effectiveContainerWidthDp.toFloat()
        }
        val cardWidthDp = ((viewportWidthDp - gridOuterPaddingDp * 2 - gridItemSpacingDp * (safeColumns - 1)) / safeColumns)
            .coerceAtLeast(0f)
        com.android.purebilibili.feature.home.resolveHomeCoverRequestSpec(
            cardWidthDp = cardWidthDp,
            density = listDensity.density,
            useLowQualityCover = false,
            coverAspectRatio = cardLayout.coverAspectRatio,
        )
    }
    val skeletonCoverAspectRatio = cardLayout.coverAspectRatio
    val resolvedGridState = gridState ?: rememberCompatibleStaggeredGridState()
    val fixedHeaderInset = resolveCommonListViewportTopPadding(padding.calculateTopPadding())
    val scrollableHeaderInset = if (scrollUnderHeader) fixedHeaderInset else AppSpacingTokens.None
    // History retains its own layout; other single-column lists share a bounded content width.
    val skeletonAnimationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate(
        respectComponentMotion = false,
    )
    val viewportModifier = Modifier
        .then(skeletonAnimationGate.modifier)
        .then(if (columns == 1) Modifier.responsiveContentWidth(resolveCommonListSingleColumnMaxWidth()) else Modifier)
        .fillMaxSize()
        .padding(top = if (scrollUnderHeader) AppSpacingTokens.None else fixedHeaderInset)
    val emptyViewportModifier = Modifier
        .fillMaxSize()
        .padding(top = fixedHeaderInset, bottom = padding.calculateBottomPadding())
    // 首屏骨架不再自建独立网格：它与真实内容网格不是同一个 LazyLayout 实例，切换时
    // 整屏重建、滚动锚点丢失。改为把骨架铺进内容网格（同一个 resolvedGridState），
    // 数据到达时是 item 原地替换。
    val showInitialSkeleton = isLoading && items.isEmpty()
    val skeletonBlockColor = if (showInitialSkeleton) {
        com.android.purebilibili.core.ui.skeleton.rememberContentSkeletonBlockColor(
            com.android.purebilibili.core.ui.skeleton.rememberContentSkeletonPulseState(animated = skeletonAnimationGate.active)
        )
    } else {
        null
    }
    if (items.isEmpty() && !showInitialSkeleton) {
        CommonListEmptyContent(
            emptyViewportModifier, headerContent, gridOuterPaddingDp.dp, error, onRetry,
            loadMoreError, onRetryLoadMore, onGoToLogin,
        )
    } else {
        val filteredItems = androidx.compose.runtime.remember(items, searchQuery) {
            filterCommonListVideosByQuery(items, searchQuery)
        }
        val renderKeys = androidx.compose.runtime.remember(filteredItems, resolveHistoryItemKey) {
            resolveCommonListRenderKeys(filteredItems.map(resolveHistoryItemKey))
        }
        val alignRows = columns > 1 && !com.android.purebilibili.core.ui.LocalFullVideoCardContentVisible.current
        val alignedRows = remember(filteredItems, renderKeys, columns, alignRows) {
            if (alignRows) resolveCommonListAlignedRows(filteredItems, renderKeys, columns) else emptyList()
        }
        val favoriteDragResources = remember(filteredItems, renderKeys, onFavoriteDragSelectionChange != null) {
            if (onFavoriteDragSelectionChange == null) emptyMap() else buildMap {
                filteredItems.forEachIndexed { index, video ->
                    if (!video.isCollectionResource && video.aid > 0L) {
                        put(renderKeys[index], resolveHistoryItemKey(video))
                    }
                }
            }
        }
        val favoriteDragRows = remember(alignedRows, renderKeys, favoriteDragResources, alignRows) {
            if (!alignRows || favoriteDragResources.isEmpty()) emptyMap() else alignedRows.filterNot { it.fullWidth }.associate { row ->
                row.key to row.indices.map { favoriteDragResources[renderKeys[it]] }
            }
        }
        val gridSpacingPx = with(LocalDensity.current) { gridItemSpacingDp.dp.roundToPx().toFloat() }
        CommonListSearchPagingEffect(
            searchPaginationFallbackEnabled, allowAutomaticLoadMore, searchQuery, items.size, filteredItems.size,
            isLoading, error, loadMoreError, hasMoreSearchResults, isLoadingMoreSearchResults, onLoadMore,
        )

        if (filteredItems.isEmpty() && searchQuery.isNotEmpty()) {
             Box(emptyViewportModifier, contentAlignment = Alignment.Center) {
                when {
                    loadMoreError != null && onRetryLoadMore != null -> ListLoadError(
                        message = stringResource(R.string.pm_lst_load_more_err, loadMoreError),
                        onRetry = onRetryLoadMore,
                        modifier = Modifier.fillMaxWidth().padding(AppSpacingTokens.Medium),
                    )
                    error != null && onRetry != null -> ListLoadError(
                        message = error,
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxWidth().padding(AppSpacingTokens.Medium),
                    )
                    else -> com.android.purebilibili.core.ui.EmptyState(
                        message = stringResource(R.string.pm_lst_no_matching_videos),
                    )
                }
             }
        } else {
            // 自动加载更多
            val shouldLoadMore = androidx.compose.runtime.remember(resolvedGridState) {
                androidx.compose.runtime.derivedStateOf {
                    val layoutInfo = resolvedGridState.layoutInfo
                    val total = layoutInfo.totalItemsCount
                    val last = layoutInfo.visibleItemsInfo.maxOfOrNull { it.index } ?: 0
                    total > 0 && last >= total - 4
                }
            }
            LaunchedEffect(shouldLoadMore.value, items.size, loadMoreError, isLoading, error, allowAutomaticLoadMore) {
                if (
                    allowAutomaticLoadMore && shouldLoadMore.value && loadMoreError == null && !isLoading &&
                    (!isHistoryPersonalList || error == null)
                ) onLoadMore()
            }
            val gridContentPadding = PaddingValues(
                start = gridOuterPaddingDp.dp,
                end = gridOuterPaddingDp.dp,
                top = scrollableHeaderInset + if (isPersonalList) AppSpacingTokens.Small else gridOuterPaddingDp.dp,
                bottom = padding.calculateBottomPadding() + gridOuterPaddingDp.dp,
            )

            // 收藏详情由网格独占同指长按拖选，避免子卡片预览/取消收藏长按抢走手势。
            val baseCommonListCardStyleConfig = remember(
                columns,
                alignRows,
                isHistoryPersonalList,
                cardMotionTier,
                cardTransitionEnabled,
                videoCardAppearance,
                cardLayout,
                homeDurationStyle,
                compactStatsOnCover,
                showPublishTime,
                replaceOwnerWithPublishTime,
                showOnlineCount,
                singleColumnCardStyle,
                commonListCoverRequestSpec,
            ) {
                com.android.purebilibili.feature.home.components.cards.VideoCardStyleConfig(
                    animationEnabled = false, // The stable item wrapper owns column-switch motion.
                    motionTier = cardMotionTier,
                    transitionEnabled = cardTransitionEnabled,
                    glassEnabled = videoCardAppearance.glassEnabled,
                    blurEnabled = videoCardAppearance.blurEnabled,
                    showCoverGlassBadges = videoCardAppearance.showCoverGlassBadges,
                    showInfoGlassBadges = videoCardAppearance.showInfoGlassBadges,
                    coverRequestSpec = commonListCoverRequestSpec,
                    coverAspectRatio = cardLayout.coverAspectRatio,
                    compactMetadata = cardLayout.compactMetadata,
                    compactCornerFooter = true,
                    bottomAlignedMetadata = alignRows && isHistoryPersonalList,
                    homeDurationStyle = homeDurationStyle,
                    compactStatsOnCover = compactStatsOnCover,
                    showPublishTime = showPublishTime,
                    replaceOwnerWithPublishTime = replaceOwnerWithPublishTime,
                    showOnlineCount = showOnlineCount,
                    singleColumn = useHorizontalSingleColumnCard(
                        columns,
                        singleColumnCardStyle,
                    ),
                    cardCornerRadiusDp = cardLayout.cardCornerOverrideDp,
                )
            }
            // 其他列表保持原有长按开关和原生组件行为，不修改共享默认值。
            androidx.compose.runtime.CompositionLocalProvider(
                com.android.purebilibili.core.ui.LocalVideoCardLongPressEnabled provides
                    (onFavoriteDragSelectionChange == null &&
                        com.android.purebilibili.core.ui.LocalVideoCardLongPressEnabled.current),
            ) {
            val listMotionPhase = rememberAsyncListMotionPhase(
                scopeKey = cardVariant to isHistoryPersonalList,
                showSkeleton = showInitialSkeleton,
                contentAvailable = filteredItems.isNotEmpty(),
            )
            val sortBlurTransitionModifier = if (sortTransitionKey != null) {
                com.android.purebilibili.core.ui.components.rememberListSortBlurTransitionModifier(
                    sortKey = sortTransitionKey,
                    scopeKey = sortTransitionScopeKey,
                    direction = sortTransitionDirection,
                    loading = isLoading,
                )
            } else {
                Modifier
            }
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(columns),
                state = resolvedGridState,
                contentPadding = gridContentPadding,
                horizontalArrangement = Arrangement.spacedBy(gridItemSpacingDp.dp),
                verticalItemSpacing = gridItemSpacingDp.dp,
                modifier = viewportModifier
                    .then(sortBlurTransitionModifier)
                    .homeFeedPinchZoom(
                        enabled = pinchEnabled,
                        currentColumns = columns,
                        bounds = pinchBounds,
                        onColumnsChange = onPinchColumnsChange,
                        onGestureEnd = onPinchColumnsEnd,
                    )
                    .favoriteDragSelection(
                        state = resolvedGridState,
                        contentPadding = gridContentPadding,
                        resourceKeys = favoriteDragResources,
                        rowResourceKeys = favoriteDragRows,
                        rowColumns = columns,
                        rowSpacingPx = gridSpacingPx,
                        selectedKeys = historySelectedKeys,
                        enabled = onFavoriteDragSelectionChange != null,
                        onSelectionChange = { onFavoriteDragSelectionChange?.invoke(it) },
                    )
            ) LazyVerticalStaggeredGrid@{
                // 首屏骨架直接铺在内容网格里：与真实卡片共用同一个 gridState 与同一种
                // contentPadding / 列数，数据到达时是 item 原地替换，网格本身不重建。
                // （显式标签：LazyVerticalStaggeredGrid 是 AppLazyVerticalStaggeredGrid 的导入别名，避免隐式
                // 标签名与别名不一致导致 return@ 解析到别处。）
                if (showInitialSkeleton) {
                    if (headerContent != null) {
                        item(key = "personal_recap", span = StaggeredGridItemSpan.FullLine) {
                            headerContent()
                        }
                    }
                    items(
                        count = columns * 4,
                        key = { index -> "common_list_skeleton_$index" },
                        contentType = { "common_list_skeleton_card" }
                    ) { _ ->
                        if (isHistoryPersonalList) {
                            HistoryPersonalCardSkeleton(
                                stacked = columns > 1,
                                modifier = asyncStaggeredItemMotion(
                                    listMotionPhase,
                                    enabled = cardAnimationEnabled,
                                ),
                                blockColor = skeletonBlockColor,
                            )
                        } else if (cardVariant == CommonListVideoCardVariant.FAVORITE_PERSONAL) {
                            FavoritePersonalCardSkeleton(
                                stacked = columns > 1,
                                blockColor = requireNotNull(skeletonBlockColor),
                                modifier = asyncStaggeredItemMotion(
                                    listMotionPhase,
                                    enabled = cardAnimationEnabled,
                                ),
                            )
                        } else if (cardVariant == CommonListVideoCardVariant.FAVORITE_SEARCH_RESULT) {
                            HistoryPersonalCardSkeleton(
                                stacked = columns > 1,
                                blockColor = skeletonBlockColor,
                                modifier = asyncStaggeredItemMotion(
                                    listMotionPhase,
                                    enabled = cardAnimationEnabled,
                                ),
                            )
                        } else {
                            Box(modifier = asyncStaggeredItemMotion(
                                listMotionPhase,
                                enabled = cardAnimationEnabled,
                            )) {
                                ContentVideoGridItemSkeleton(
                                    coverAspectRatio = skeletonCoverAspectRatio,
                                    blockColorProvider = skeletonBlockColor,
                                    horizontal = useHorizontalSingleColumnCard(columns, singleColumnCardStyle),
                                )
                            }
                        }
                    }
                    return@LazyVerticalStaggeredGrid
                }
                if (isHistoryPersonalList && error != null && onRetry != null && !isLoading) {
                    item(key = "refresh_error", span = StaggeredGridItemSpan.FullLine) {
                        ListLoadError(
                            message = stringResource(R.string.pm_lst_refresh_keep_old_err, error),
                            onRetry = onRetry,
                            modifier = Modifier.fillMaxWidth().padding(AppSpacingTokens.Medium),
                        )
                    }
                }
                if (headerContent != null) {
                    item(key = "personal_recap", span = StaggeredGridItemSpan.FullLine) {
                        headerContent()
                    }
                }
                val renderCard: @Composable (Int, Modifier) -> Unit = { index, cardModifier ->
                    val video = filteredItems[index]
                    AnimatedVideoListItem(
                        modifier = cardModifier,
                        enabled = cardAnimationEnabled,
                        useLookaheadBounds = onHistoryLongDelete == null || onHistoryDissolveComplete == null,
                    ) {
                        val historyKey = resolveHistoryItemKey(video)
                        val historyItem = resolveHistoryItem?.let { resolve ->
                            resolve(video) ?: HistoryItem(
                                videoItem = video,
                                business = HistoryBusiness.UNKNOWN,
                                cid = video.cid,
                                progress = video.progress,
                            )
                        }
                        val historyCardPresentation = remember(historyItem) {
                            resolveHistoryCardPresentation(historyItem)
                        }
                        val displayedVideo = historyCardPresentation?.videoItem ?: video
                        val supportsHistoryDissolve = onHistoryLongDelete != null && onHistoryDissolveComplete != null
                        val isDissolving = supportsHistoryDissolve &&
                            historyKey in resolveActiveHistoryDeleteKeys(historyDeleteSession)
                        val shouldKeepPlaceholderHidden = supportsHistoryDissolve &&
                            shouldKeepHistoryDeletePlaceholderHidden(historyDeleteSession, historyKey)
                        val isSelected = historyBatchMode && historyKey in historySelectedKeys
                        val historyDeleteAnimationMode = historyDeleteSession?.animationMode
                            ?: HistoryDeleteAnimationMode.SINGLE_DISSOLVE
                        val historySelectionShape = if (historyItem?.business == HistoryBusiness.ARTICLE) {
                            AppShapes.container(ContainerLevel.Sheet)
                        } else {
                            AppShapes.container(ContainerLevel.Card)
                        }

                        val cardContent: @Composable () -> Unit = {
                            Box(
                                modifier = (if (alignRows && !video.isCollectionResource) Modifier.fillMaxHeight() else Modifier)
                                    .then(if (onFavoriteDragSelectionChange != null) Modifier.semantics { selected = isSelected } else Modifier),
                            ) {
                                if (video.isCollectionResource) {
                                    FavoriteCollectionRow(item = video, onCollectionClick = onCollectionClick)
                                } else if (historyItem != null) {
                                    HistoryPersonalCard(
                                        item = historyItem,
                                        modifier = if (alignRows) Modifier.fillMaxHeight() else Modifier,
                                        stacked = columns > 1,
                                        matchRowHeight = alignRows,
                                        selected = isSelected,
                                        batchMode = historyBatchMode,
                                        transitionEnabled = cardTransitionEnabled,
                                        onClick = {
                                            if (historyBatchMode) {
                                                onHistoryToggleSelect?.invoke(historyKey)
                                            } else {
                                                resolveCommonListVideoNavigationRequest(
                                                    video = video,
                                                    fallbackLookupKey = resolveHistoryLookupKey?.invoke(video)
                                                )?.let { request ->
                                                    onVideoClick(
                                                        request.lookupKey,
                                                        request.cid,
                                                        request.coverUrl,
                                                        request.isVertical
                                                    )
                                                }
                                            }
                                        },
                                        onLongClick = { onHistoryLongDelete?.invoke(historyKey) },
                                        onUpClick = historyItem.videoItem.owner.mid
                                            .takeIf { it > 0L }
                                            ?.let { mid -> { onUpClick?.invoke(mid) } },
                                        onAddToWatchLater = historyItem
                                            .takeIf(::canAddHistoryToWatchLater)
                                            ?.let { eligible -> { onHistoryAddToWatchLater?.invoke(eligible) } },
                                        onDelete = { onHistoryDelete?.invoke(historyKey) },
                                    )
                                } else if (cardVariant == CommonListVideoCardVariant.FAVORITE_PERSONAL) {
                                    FavoritePersonalCard(
                                        item = video,
                                        modifier = if (alignRows) Modifier.fillMaxHeight() else Modifier,
                                        stacked = columns > 1,
                                        matchRowHeight = alignRows,
                                        compactStatsOnCover = compactStatsOnCover,
                                        transitionEnabled = cardTransitionEnabled,
                                        batchMode = favoriteBatchMode,
                                        selected = video.id in favoriteSelectedResourceIds,
                                        canRemove = onUnfavorite != null,
                                        onClick = {
                                            if (favoriteBatchMode) {
                                                onFavoriteToggleSelect?.invoke(video.id)
                                            } else {
                                                resolveCommonListVideoNavigationRequest(
                                                    video = video,
                                                    fallbackLookupKey = resolveHistoryLookupKey?.invoke(video)
                                                )?.let { request ->
                                                    onVideoClick(
                                                        request.lookupKey,
                                                        request.cid,
                                                        request.coverUrl,
                                                        request.isVertical
                                                    )
                                                }
                                            }
                                        },
                                        onLongClick = { onFavoriteLongPress?.invoke(video.id) },
                                        onRemove = onUnfavorite?.let { remove ->
                                            { remove(video) }
                                        },
                                    )
                                } else if (cardVariant == CommonListVideoCardVariant.FAVORITE_SEARCH_RESULT) {
                                    // 收藏搜索结果与历史页搜索结果共用 HistoryPersonalCard 的默认形态：
                                    // 用收藏视频合成 HistoryItem，不加播放/弹幕统计行，也不做取色。
                                    // 只保留「移出收藏夹」这一功能入口。
                                    val searchResultItem = HistoryItem(
                                        videoItem = video,
                                        business = HistoryBusiness.UNKNOWN,
                                        cid = video.cid,
                                        progress = video.progress.coerceAtLeast(0),
                                    )
                                    HistoryPersonalCard(
                                        item = searchResultItem,
                                        modifier = if (alignRows) Modifier.fillMaxHeight() else Modifier,
                                        stacked = columns > 1,
                                        matchRowHeight = alignRows,
                                        selected = false,
                                        batchMode = false,
                                        transitionEnabled = cardTransitionEnabled,
                                        onClick = {
                                            resolveCommonListVideoNavigationRequest(
                                                video = video,
                                                fallbackLookupKey = resolveHistoryLookupKey?.invoke(video)
                                            )?.let { request ->
                                                onVideoClick(
                                                    request.lookupKey,
                                                    request.cid,
                                                    request.coverUrl,
                                                    request.isVertical
                                                )
                                            }
                                        },
                                        onLongClick = {},
                                        onUpClick = video.owner.mid
                                            .takeIf { it > 0L }
                                            ?.let { mid -> { onUpClick?.invoke(mid) } },
                                        onAddToWatchLater = null,
                                        onDelete = { onUnfavorite?.invoke(video) },
                                        deleteActionLabel = stringResource(R.string.w13_remove_from_fav_folder),
                                        deleteActionLabelRes = R.string.w9u_remove_from_favorite,
                                    )
                                } else {
                                    val showUpBadgeOverride = historyCardPresentation?.showUpBadge
                                    val cardStyleConfig = if (showUpBadgeOverride == baseCommonListCardStyleConfig.showUpBadge) {
                                        baseCommonListCardStyleConfig
                                    } else {
                                        baseCommonListCardStyleConfig.copy(showUpBadge = showUpBadgeOverride)
                                    }
                                    ElegantVideoCard(
                                        video = displayedVideo,
                                        index = index,
                                        styleConfig = cardStyleConfig,
                                        onUnfavorite = if (onUnfavorite != null) { { onUnfavorite(video) } } else null,
                                        onUpClick = onUpClick,
                                        onLongClick = if (!historyBatchMode && onHistoryLongDelete != null) {
                                            { onHistoryLongDelete(historyKey) }
                                        } else null,
                                        modifier = if (alignRows) Modifier.fillMaxHeight() else Modifier,
                                        onClick = { _, _ ->
                                            if (historyBatchMode) {
                                                onHistoryToggleSelect?.invoke(historyKey)
                                            } else {
                                                resolveCommonListVideoNavigationRequest(
                                                    video = video,
                                                    fallbackLookupKey = resolveHistoryLookupKey?.invoke(video)
                                                )?.let { request ->
                                                    onVideoClick(
                                                        request.lookupKey,
                                                        request.cid,
                                                        request.coverUrl,
                                                        request.isVertical
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }

                                if (historyBatchMode && historyItem == null) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .border(
                                                width = if (isSelected) AppSpacingTokens.Micro else AppSpacingTokens.Micro / 2,
                                                color = if (isSelected) {
                                                    AppContentColors.accent()
                                                } else {
                                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                                },
                                                shape = historySelectionShape
                                            )
                                            .background(
                                                if (isSelected) {
                                                    AppContentColors.accent().copy(alpha = 0.10f)
                                                } else {
                                                    Color.Transparent
                                                },
                                                shape = historySelectionShape
                                            )
                                    )
                                    AppIcon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = stringResource(if (isSelected) R.string.pm_lst_selected_desc else R.string.pm_lst_unselected_desc),
                                        tint = if (isSelected) {
                                            AppContentColors.accent()
                                        } else {
                                            AppContentColors.secondaryText().copy(alpha = 0.75f)
                                        },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(AppSpacingTokens.Small)
                                    )
                                }
                            }
                        }

                        if (supportsHistoryDissolve) {
                            MaybeDissolvableVideoCard(
                                isDissolving = isDissolving,
                                onDissolveComplete = { onHistoryDissolveComplete(historyKey) },
                                cardId = historyKey,
                                preset = DissolveAnimationPreset.TELEGRAM_FAST,
                                collapseAfterDissolve = shouldCollapseHistoryDeleteCard(historyDeleteAnimationMode),
                                publishGlobalDissolveState = shouldJiggleHistoryDeleteCards(historyDeleteAnimationMode),
                                keepInvisibleAfterDissolve = shouldKeepPlaceholderHidden ||
                                    historyDeleteAnimationMode == HistoryDeleteAnimationMode.BATCH_DISSOLVE,
                                modifier = Modifier
                                    // Completed cards keep their layout slot until the whole batch finishes.
                                    .alpha(if (shouldKeepPlaceholderHidden) 0f else 1f)
                                    .jiggleOnDissolve(
                                        cardId = historyKey,
                                        enabled = shouldJiggleHistoryDeleteCards(historyDeleteAnimationMode),
                                        isCurrentCardDissolving = isDissolving
                                    )
                            ) {
                                cardContent()
                            }
                        } else {
                            cardContent()
                        }
                    }
                }
                if (!alignRows) {
                    itemsIndexed(
                        items = filteredItems,
                        key = { index, _ -> renderKeys[index] },
                        contentType = { _, item -> if (item.isCollectionResource) "collection_resource" else "video" },
                        span = { _, item -> if (item.isCollectionResource) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane },
                    ) { index, _ ->
                        renderCard(
                            index,
                            asyncStaggeredItemMotion(
                                listMotionPhase,
                                enabled = cardAnimationEnabled,
                            ),
                        )
                    }
                } else {
                    items(
                        count = alignedRows.size,
                        key = { alignedRows[it].key },
                        contentType = { if (alignedRows[it].fullWidth) "collection_resource" else "aligned_video_row" },
                        span = { StaggeredGridItemSpan.FullLine },
                    ) { rowIndex ->
                        val row = alignedRows[rowIndex]
                        if (row.fullWidth) {
                            renderCard(
                                row.indices.first,
                                asyncStaggeredItemMotion(
                                    listMotionPhase,
                                    enabled = cardAnimationEnabled,
                                ),
                            )
                        } else {
                            com.android.purebilibili.feature.home.HomeAlignedVideoRow(
                                indices = row.indices,
                                itemKeys = renderKeys,
                                columns = columns,
                                horizontalArrangement = Arrangement.spacedBy(gridItemSpacingDp.dp),
                                equalizeHeights = isPersonalList,
                                modifier = asyncStaggeredItemMotion(
                                    listMotionPhase,
                                    enabled = cardAnimationEnabled,
                                ).fillMaxWidth(),
                                content = renderCard,
                            )
                        }
                    }
                }
                if (loadMoreError != null && onRetryLoadMore != null) {
                    item(key = "load_more_error", span = StaggeredGridItemSpan.FullLine) {
                        ListLoadError(
                            message = stringResource(R.string.pm_lst_load_more_err, loadMoreError),
                            onRetry = onRetryLoadMore,
                            modifier = Modifier.fillMaxWidth().padding(AppSpacingTokens.Medium),
                        )
                    }
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun HistoryArticleCard(
    article: VideoItem,
    transitionEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val articleId = article.id.coerceAtLeast(0L)
    val coverTransitionKey = remember(articleId) {
        resolveArticleSharedTransitionKey(articleId, ArticleSharedElementSlot.COVER)
    }
    val cardCoordsRef = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val triggerArticleClick = articleCardClick@{
        if (CardPositionManager.isVideoNavigationDebounceActive()) {
            // 防抖窗口内的点击注定被导航层拒绝；recordCardPosition 同样会清空在飞转场的冻结像素。
            return@articleCardClick
        }
        cardCoordsRef[0]?.takeIf { it.isAttached }?.boundsInRoot()?.let { bounds ->
            CardPositionManager.recordCardPosition(
                bounds = bounds,
                screenWidth = screenWidthPx,
                screenHeight = screenHeightPx,
                density = density.density
            )
        }
        onClick()
    }
    val baseCoverModifier = Modifier
        .fillMaxWidth()
        .aspectRatio(resolveHistoryArticleCoverAspectRatio())
    val coverModifier = if (transitionEnabled && sharedTransitionScope != null && animatedVisibilityScope != null && articleId > 0L) {
        with(sharedTransitionScope) {
            baseCoverModifier.sharedBounds(
                sharedContentState = rememberSharedContentState(key = coverTransitionKey),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> commonListSharedBoundsMotionSpec() },
                clipInOverlayDuringTransition = OverlayClip(AppShapes.container(ContainerLevel.Sheet))
            )
        }
    } else {
        baseCoverModifier
    }
    val cardSurface = wallpaperMediaCardSurface(
        AppSurfaceTokens.cardContainer(), AppShapes.container(ContainerLevel.Sheet),
    )
    val secondaryClickHandler = remember(onLongClick) {
        onLongClick?.let { callback -> { _: androidx.compose.ui.geometry.Offset -> callback() } }
    }
    AppCard(
        modifier = modifier
            .fillMaxWidth()
            .adaptiveCardHoverEffect(shape = AppShapes.container(ContainerLevel.Sheet))
            .then(cardSurface.modifier)
            .onPlaced { coordinates ->
                cardCoordsRef[0] = coordinates
            }
            .onSecondaryClick(secondaryClickHandler)
            .appCombinedClickable(
                onClick = appActionWithFeedback(triggerArticleClick),
                onLongClick = onLongClick
            ),
        shape = AppCardShape.Semantic(ContainerLevel.Sheet),
        colors = AppCardDefaults.colors(
            containerColor = cardSurface.containerColor
        ),
        variant = AppCardVariant.Elevated,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = AppSpacingTokens.Large + AppSpacingTokens.ExtraSmall, topEnd = AppSpacingTokens.Large + AppSpacingTokens.ExtraSmall))
            ) {
                PageAwareAsyncImage(
                    dimInDarkTheme = true,
                    model = article.pic,
                    contentDescription = article.title,
                    modifier = coverModifier,
                    contentScale = ContentScale.Crop
                )
            }
            Column(
                modifier = Modifier.padding(horizontal = AppSpacingTokens.Medium, vertical = AppSpacingTokens.Medium),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Small)
            ) {
                AppSurface(
                    shape = AppShapes.container(ContainerLevel.Pill),
                    color = AppContentColors.accent().copy(alpha = 0.12f)
                ) {
                    AppText(
                        text = stringResource(R.string.pm_lst_article),
                        color = AppContentColors.accent(),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = AppSpacingTokens.Small + AppSpacingTokens.Micro, vertical = AppSpacingTokens.ExtraSmall)
                    )
                }
                AppText(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
                AppText(
                    text = article.owner.name.ifBlank { stringResource(R.string.pm_lst_unknown_author) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FavoriteSubscribedFolderList(
    folders: List<com.android.purebilibili.data.model.response.FavFolder>,
    allowAutomaticLoadMore: Boolean = true,
    searchQuery: String,
    padding: PaddingValues,
    gridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    spacing: androidx.compose.ui.unit.Dp,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    error: String?,
    actions: Map<String, FavoriteViewModel.SubscribedFolderActionState>,
    transitionEnabled: Boolean,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onToggleSubscription: (com.android.purebilibili.data.model.response.FavFolder) -> Unit,
    onFolderClick: (com.android.purebilibili.data.model.response.FavFolder) -> Unit
) {
    val visibleFolders = remember(folders, searchQuery) {
        filterFavoriteFoldersByQuery(folders, searchQuery)
    }
    val shouldLoadMore by remember(gridState) {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.maxOfOrNull { it.index } ?: 0
            total > 0 && lastVisible >= total - 3
        }
    }
    // 搜索必须覆盖所有订阅目录页；空结果也保留分页 effect，失败后只允许显式重试。
    LaunchedEffect(
        searchQuery, folders.size, shouldLoadMore, hasMore, isLoadingMore,
        error, allowAutomaticLoadMore
    ) {
        if (
            allowAutomaticLoadMore && hasMore && !isLoadingMore && error == null &&
            (searchQuery.isNotBlank() || folders.isEmpty() || shouldLoadMore)
        ) {
            onLoadMore()
        }
    }
    if (visibleFolders.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.Center
        ) {
            when {
                error != null -> com.android.purebilibili.core.ui.ErrorState(
                    message = error,
                    onRetry = onRetry,
                )
                isLoadingMore || hasMore -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium),
                ) {
                    com.android.purebilibili.core.ui.AdaptiveLoadingIndicator()
                    AppText(
                        stringResource(if (searchQuery.isNotBlank()) R.string.pm_lst_searching_all_subs else R.string.pm_lst_loading_subs),
                        color = AppContentColors.secondaryText(),
                    )
                }
                else -> com.android.purebilibili.core.ui.EmptyState(
                    message = stringResource(if (searchQuery.isNotBlank()) R.string.pm_lst_no_matching_subs else R.string.pm_lst_no_subs),
                )
            }
        }
        return
    }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = resolveSubscribedFolderColumnCount(maxWidth.value)
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(columns),
            modifier = Modifier
                .then(if (columns == 1) Modifier.responsiveContentWidth(resolveCommonListSingleColumnMaxWidth()) else Modifier)
                .fillMaxSize(),
            state = gridState,
            contentPadding = PaddingValues(
                start = spacing,
                end = spacing,
                top = padding.calculateTopPadding() + AppSpacingTokens.Small,
                bottom = padding.calculateBottomPadding() + spacing + AppSpacingTokens.ExtraLarge
            ),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalItemSpacing = spacing,
        ) {
            itemsIndexed(
                items = visibleFolders,
                key = { _, folder -> "favorite_subscribed_${resolveSubscribedFavoriteFolderKey(folder)}" },
                contentType = { _, _ -> "favorite_subscribed_folder" },
            ) { _, folder ->
                FavoriteSubscribedFolderRow(
                    folder = folder,
                    action = actions[resolveSubscribedFavoriteFolderKey(folder)]
                        ?: FavoriteViewModel.SubscribedFolderActionState(),
                    transitionEnabled = transitionEnabled,
                    onToggleSubscription = { onToggleSubscription(folder) },
                    onClick = { onFolderClick(folder) }
                )
            }
            if (error != null) {
                item(
                    key = "subscribed_load_error",
                    contentType = "subscribed_load_error",
                    span = StaggeredGridItemSpan.FullLine,
                ) {
                    ListLoadError(
                        message = stringResource(R.string.pm_lst_load_subs_err, error),
                        onRetry = onRetry,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (isLoadingMore || (searchQuery.isNotBlank() && hasMore)) {
                item(
                    key = "subscribed_loading",
                    contentType = "subscribed_loading",
                    span = StaggeredGridItemSpan.FullLine,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(AppSpacingTokens.Medium),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        com.android.purebilibili.core.ui.AdaptiveLoadingIndicator(
                            density = com.android.purebilibili.core.ui.AdaptiveLoadingDensity.COMPACT,
                        )
                        if (searchQuery.isNotBlank()) {
                            Spacer(Modifier.width(AppSpacingTokens.Small))
                            AppText(stringResource(R.string.pm_lst_searching_rest_subs), color = AppContentColors.secondaryText())
                        }
                    }
                }
            }
        }
    }
}

private sealed interface CommonListScrollState {
    data class Grid(val state: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState) : CommonListScrollState
    data class List(val state: androidx.compose.foundation.lazy.LazyListState) : CommonListScrollState
}

@Composable
private fun CommonListReturnScrollAnchorEffect(
    isCurrentPage: Boolean,
    accountGeneration: Long,
    activeCommonListScrollState: () -> CommonListScrollState,
) {
    when (val active = activeCommonListScrollState()) {
        is CommonListScrollState.Grid ->
            com.android.purebilibili.core.ui.transition.StaggeredGridReturnScrollAnchorEffect(
                isActive = isCurrentPage,
                sessionGeneration = accountGeneration,
                gridStateProvider = { active.state },
            )
        is CommonListScrollState.List ->
            com.android.purebilibili.core.ui.transition.LazyListReturnScrollAnchorEffect(
                isActive = isCurrentPage,
                sessionGeneration = accountGeneration,
                listStateProvider = { active.state },
            )
    }
}

@Composable
private fun FavoriteSubscribedFolderRow(
    folder: com.android.purebilibili.data.model.response.FavFolder,
    action: FavoriteViewModel.SubscribedFolderActionState,
    transitionEnabled: Boolean,
    onToggleSubscription: () -> Unit,
    onClick: () -> Unit
) {
    val sharedElementRoute = remember(folder) {
        resolveSubscribedFavoriteFolderRoute(folder)
    }
    val previewCover = remember(folder.cover) {
        resolveFavoriteFolderPreviewCover(folder, emptyList())
    }
    val control = rememberSystemWindowNavigationControl(
        target = sharedElementRoute?.toDetailKey() ?: favoriteFolderDetailKey(folder),
        shape = AppShapes.container(ContainerLevel.Card),
        onClick = onClick,
    )
    val cardSurface = wallpaperMediaCardSurface(
        AppSurfaceTokens.cardContainer(),
        AppShapes.container(ContainerLevel.Card),
    )
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .then(control.modifier)
            .favoriteCollectionSharedBounds(
                route = sharedElementRoute,
                transitionEnabled = transitionEnabled
            )
            .then(cardSurface.modifier)
            .appActionClickable(onClick = control.onClick),
        color = cardSurface.containerColor,
        shape = AppShapes.container(ContainerLevel.Card)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacingTokens.Medium),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FavoriteSubscribedFolderPreview(
                    coverUrl = previewCover,
                    title = folder.title
                )
                Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = folder.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = AppContentColors.primaryText(),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                    AppText(
                        text = stringResource(R.string.pm_lst_items_count, folder.media_count),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText()
                    )
                }
                Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
                AppAssistChip(
                    onClick = onToggleSubscription,
                    enabled = !action.isLoading,
                    label = { AppText(stringResource(if (action.isSubscribed) R.string.pm_lst_unsub else R.string.pm_lst_resub)) },
                )
            }
            action.error?.let { message ->
                AppText(
                    text = message,
                    color = AppContentColors.error(),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(
                        start = AppSpacingTokens.Medium,
                        end = AppSpacingTokens.Medium,
                        bottom = AppSpacingTokens.Medium,
                    ),
                )
            }
        }
    }
}

@Composable
private fun FavoriteSubscribedFolderPreview(
    coverUrl: String?,
    title: String
) {
    val shape = AppShapes.mediaCover()
    val coverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
    Box(
        modifier = Modifier
            .width(resolveFavoriteSubscribedFolderPreviewWidth())
            .aspectRatio(coverAspectRatio)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (coverUrl != null) {
            PageAwareAsyncImage(
                dimInDarkTheme = true,
                model = FormatUtils.fixImageUrl(coverUrl),
                contentDescription = stringResource(R.string.pm_lst_latest_cover_desc, title),
                modifier = Modifier.fillMaxSize(),
                contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(coverAspectRatio)
            )
        } else {
            AppIcon(
                imageVector = rememberAppFolderIcon(),
                contentDescription = null,
                tint = AppContentColors.accent()
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Modifier.favoriteCollectionSharedBounds(
    route: FavoriteCollectionRoute?,
    transitionEnabled: Boolean
): Modifier {
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val sharedElementId = remember(route?.type, route?.id) {
        route?.let { resolveFavoriteCollectionSharedElementId(it.type, it.id) }
    }
    if (
        !transitionEnabled ||
        route?.sharedElementTransition != true ||
        sharedElementId == null ||
        sharedTransitionScope == null ||
        animatedVisibilityScope == null
    ) {
        return this
    }
    val sharedElementKey = remember(sharedElementId) {
        BiliPaiSharedElementKey.Raw(
            namespace = "favorite_collection",
            id = sharedElementId
        )
    }
    return with(sharedTransitionScope) {
        this@favoriteCollectionSharedBounds.sharedBounds(
            sharedContentState = rememberSharedContentState(key = sharedElementKey),
            animatedVisibilityScope = animatedVisibilityScope,
            boundsTransform = { _, _ -> commonListSharedBoundsMotionSpec() },
            clipInOverlayDuringTransition = OverlayClip(AppShapes.container(ContainerLevel.Card))
        )
    }
}

@Composable
private fun FavoriteCollectionRow(
    item: com.android.purebilibili.data.model.response.VideoItem,
    onCollectionClick: ((FavoriteCollectionRoute) -> Unit)?,
) {
    val route = resolveFavoriteCollectionRoute(item)
    val control = rememberSystemWindowNavigationControl(
        target = if (onCollectionClick != null) route?.toDetailKey() else null,
        shape = AppShapes.container(ContainerLevel.Card),
        onClick = { if (route != null) onCollectionClick?.invoke(route) },
    )
    val videoCountText = if (item.collectionMediaCount > 0) stringResource(R.string.pm_lst_video_count, item.collectionMediaCount) else null
    val subtitleParts = remember(item.owner.name, videoCountText, item.collectionSubtitle) {
        buildList {
            item.owner.name.takeIf { it.isNotBlank() }?.let(::add)
            videoCountText?.let(::add)
            item.collectionSubtitle.takeIf { it.isNotBlank() }?.let(::add)
        }
    }
    val subtitle = remember(subtitleParts) { subtitleParts.joinToString(separator = " · ") }

    val cardSurface = wallpaperMediaCardSurface(
        AppSurfaceTokens.cardContainer(),
        AppShapes.container(ContainerLevel.Card),
    )
    AppSurface(
        modifier = Modifier
            .fillMaxWidth()
            .then(control.modifier)
            .then(cardSurface.modifier)
            .appActionClickable(onClick = control.onClick),
        color = cardSurface.containerColor,
        shape = AppShapes.container(ContainerLevel.Card)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacingTokens.Medium + AppSpacingTokens.Micro, vertical = AppSpacingTokens.Medium + AppSpacingTokens.Micro),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(
                imageVector = rememberAppFolderIcon(),
                contentDescription = null,
                tint = AppContentColors.accent()
            )
            Spacer(modifier = Modifier.width(AppSpacingTokens.Medium))
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = AppContentColors.primaryText(),
                    maxLines = 1
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                    AppText(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                        maxLines = 2
                    )
                }
            }
            Spacer(modifier = Modifier.width(AppSpacingTokens.Small))
            AppAssistChip(
                onClick = control.onClick,
                label = { AppText(stringResource(R.string.pm_lst_collection)) }
            )
        }
    }
}

private class HistoryMemoryPickUiState(
    val activePick: HistoryMemoryPick?,
    val onDismiss: () -> Unit,
)

@Composable
private fun rememberHistoryMemoryPickState(
    historyViewModel: HistoryViewModel,
    itemsCount: Int,
    isCurrentPage: Boolean,
    enabled: Boolean,
): HistoryMemoryPickUiState {
    val hasHistoryItems = itemsCount > 0
    var historyMemoryPick by remember(historyViewModel) {
        mutableStateOf<HistoryMemoryPick?>(null)
    }
    var memoryDismissed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(historyViewModel, isCurrentPage, hasHistoryItems, enabled, memoryDismissed) {
        if (!enabled || memoryDismissed) {
            historyMemoryPick = null
            return@LaunchedEffect
        }
        if (!isCurrentPage || !hasHistoryItems || historyMemoryPick != null) return@LaunchedEffect
        try {
            val recent = fetchPersonalVideoRecapHistory(
                windowStartMs = 0L,
                maxPages = 5,
            )
            historyMemoryPick = pickHistoryMemoryFromData(recent)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 拾遗加载失败静默降级，不影响历史列表浏览。
        }
    }
    return HistoryMemoryPickUiState(
        activePick = if (enabled && !memoryDismissed) historyMemoryPick else null,
        onDismiss = { memoryDismissed = true },
    )
}

@Composable
private fun HistoryRecapAndMemoryHeader(
    historyViewModel: HistoryViewModel,
    items: List<VideoItem>,
    isLoading: Boolean,
    isCurrentPage: Boolean,
    personalRecapEnabled: Boolean,
    activeMemory: HistoryMemoryPick?,
    onDismissMemory: () -> Unit,
    personalRecapExpanded: Boolean,
    onPersonalRecapExpandedChange: (Boolean) -> Unit,
    onOpenPersonalRecap: (() -> Unit)?,
    onUpClick: ((Long) -> Unit)?,
    onRecapUpsClick: ((PersonalRecapWindow, PersonalVideoRecapStats) -> Unit)?,
    onPlayMemory: (HistoryMemoryPick) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (personalRecapEnabled) {
            if (onOpenPersonalRecap != null) {
                HistoryRecapEntryBanner(
                    onClick = onOpenPersonalRecap,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                HistoryRecapCard(
                    refreshToken = items,
                    active = isCurrentPage && !isLoading,
                    onUpClick = onUpClick,
                    expanded = personalRecapExpanded,
                    onExpandedChange = onPersonalRecapExpandedChange,
                    snapshotCache = historyViewModel.recapSnapshots,
                    onShowAllUps = onRecapUpsClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (activeMemory != null) {
            HistoryMemoryCard(
                pick = activeMemory,
                onPlay = onPlayMemory,
                onDismiss = onDismissMemory,
            )
        }
    }
}

@Composable
private fun HistoryTopBarActions(
    showInlineRefreshButton: Boolean,
    isRefreshing: Boolean,
    isManagementBusy: Boolean,
    hasPlayableItems: Boolean,
    hasItems: Boolean,
    hasBatchDownloadableItems: Boolean,
    historyMemoryCardEnabled: Boolean?,
    isHistoryPaused: Boolean,
    onRefresh: () -> Unit,
    onOpenMealtimeGacha: () -> Unit,
    onOpenPersonalRecap: (() -> Unit)?,
    onOpenAiAnalysis: (() -> Unit)? = null,
    onToggleHistoryMemoryCard: () -> Unit,
    onToggleHistoryPause: () -> Unit,
    onBatchDownload: () -> Unit,
    onDeleteViewed: () -> Unit,
    onRequestClearAll: () -> Unit,
) {
    if (showInlineRefreshButton) {
        AppIconButton(
            enabled = !isRefreshing && !isManagementBusy,
            onClick = onRefresh,
        ) {
            AppIcon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.w13_history_refresh_cd),
            )
        }
    }
    AppIconButton(
        enabled = hasPlayableItems,
        onClick = onOpenMealtimeGacha,
    ) {
        AppIcon(
            imageVector = Icons.Outlined.CardGiftcard,
            contentDescription = stringResource(R.string.w13_history_gacha_cd),
        )
    }
    if (onOpenPersonalRecap != null) {
        AppIconButton(onClick = onOpenPersonalRecap) {
            AppIcon(
                imageVector = Icons.Outlined.BarChart,
                contentDescription = stringResource(R.string.w13_history_recap_cd),
            )
        }
    }
    val refreshLabel = stringResource(R.string.w13_history_refresh_cd)
    val aiAnalysisLabel = stringResource(R.string.w13_history_ai_analysis)
    val memoryLabel = stringResource(
        if (historyMemoryCardEnabled == true) R.string.w13_history_hide_memory else R.string.w13_history_show_memory
    )
    val batchCacheLabel = stringResource(R.string.w13_history_batch_cache)
    val deleteViewedLabel = stringResource(R.string.w13_history_delete_viewed)
    val clearAllLabel = stringResource(R.string.w13_history_clear_all)
    AppWindowActionMenu(
        enabled = !isManagementBusy,
        groups = listOf(
            buildList {
                if (!showInlineRefreshButton) {
                    add(
                        AppWindowAction(
                            label = refreshLabel,
                            enabled = !isRefreshing && !isManagementBusy,
                            onClick = onRefresh,
                        )
                    )
                }
                if (onOpenAiAnalysis != null) {
                    add(
                        AppWindowAction(
                            label = aiAnalysisLabel,
                            enabled = !isManagementBusy,
                            onClick = onOpenAiAnalysis,
                        )
                    )
                }
                add(
                    AppWindowAction(
                        label = memoryLabel,
                        enabled = !isManagementBusy && historyMemoryCardEnabled != null,
                        onClick = onToggleHistoryMemoryCard,
                    )
                )
                add(
                    AppWindowAction(
                        label = resolveHistoryPauseActionLabel(isHistoryPaused),
                        enabled = !isManagementBusy,
                        onClick = onToggleHistoryPause,
                    )
                )
                add(
                    AppWindowAction(
                        label = batchCacheLabel,
                        enabled = !isManagementBusy && hasBatchDownloadableItems,
                        onClick = onBatchDownload,
                    )
                )
                add(
                    AppWindowAction(
                        label = deleteViewedLabel,
                        enabled = hasItems && !isManagementBusy,
                        onClick = onDeleteViewed,
                    )
                )
                add(
                    AppWindowAction(
                        label = clearAllLabel,
                        enabled = hasItems && !isManagementBusy,
                        onClick = onRequestClearAll,
                    )
                )
            },
        ),
    ) {
        AppIcon(
            imageVector = Icons.Filled.MoreVert,
            contentDescription = stringResource(R.string.w13_wl_more_manage),
        )
    }
}

@Composable
private fun localizedFavDetailSortLabel(order: FavoriteDetailSortOrder): String = when (order) {
    FavoriteDetailSortOrder.NEWEST_FIRST -> stringResource(R.string.pm_lst_fav_sort_newest)
    FavoriteDetailSortOrder.OLDEST_FIRST -> stringResource(R.string.pm_lst_fav_sort_oldest)
    FavoriteDetailSortOrder.MOST_PLAYED -> stringResource(R.string.pm_lst_fav_sort_most_played)
    FavoriteDetailSortOrder.LATEST_PUBLISHED -> stringResource(R.string.pm_lst_fav_sort_latest_pub)
    FavoriteDetailSortOrder.RANDOM -> stringResource(R.string.pm_lst_random_walk)
}

@Composable
internal fun localizedFavoriteSectionLabel(section: FavoriteSection): String = when (section) {
    FavoriteSection.VIDEO -> stringResource(R.string.pm_lst_sec_video)
    FavoriteSection.BANGUMI -> stringResource(R.string.pm_lst_sec_bangumi)
    FavoriteSection.CINEMA -> stringResource(R.string.pm_lst_sec_cinema)
    FavoriteSection.ARTICLE -> stringResource(R.string.pm_lst_sec_article)
    FavoriteSection.NOTE -> stringResource(R.string.pm_lst_sec_note)
    FavoriteSection.TOPIC -> stringResource(R.string.pm_lst_sec_topic)
    FavoriteSection.COURSE -> stringResource(R.string.pm_lst_sec_course)
}

@Composable
private fun LikedVideoManagementDialogs(
    likedVideosViewModel: LikedVideosViewModel?,
    videosProvider: () -> List<VideoItem>,
    favoriteDetailRenderKey: (VideoItem) -> String,
    isManagingLikes: Boolean,
    isLoadingLikedFolders: Boolean,
    likedFavoriteFolders: List<FavFolder>,
    showLikedFoldersState: MutableState<Boolean>,
    selectedLikedFolderIdState: MutableState<Long?>,
    isLikedBatchModeState: MutableState<Boolean>,
    selectedLikedKeysState: MutableState<Set<String>>,
    pendingLikedRemoveState: MutableState<Boolean>,
) {
    val context = LocalContext.current
    val bulletinController = LocalAppBulletinController.current
    var showLikedFolders by showLikedFoldersState
    var selectedLikedFolderId by selectedLikedFolderIdState
    var isLikedBatchMode by isLikedBatchModeState
    var selectedLikedKeys by selectedLikedKeysState
    var pendingLikedRemove by pendingLikedRemoveState

    if (showLikedFolders && likedVideosViewModel != null) {
        TargetFavoriteFolderPickerDialog(
            title = stringResource(R.string.pm_lst_collect_to_folder),
            folders = likedFavoriteFolders,
            isLoading = isLoadingLikedFolders,
            selectedFolderId = selectedLikedFolderId,
            onSelectFolderId = { selectedLikedFolderId = it },
            confirmEnabled = !isManagingLikes,
            onConfirm = { folderId ->
                val aids = videosProvider().filter { favoriteDetailRenderKey(it) in selectedLikedKeys && it.id > 0 }.map { it.id }
                showLikedFolders = false
                likedVideosViewModel.manageLikedVideos(aids, removeLike = false, folderId = folderId) { succeeded, message ->
                    AppStatusPillBus.showOrToast(context, message)
                    if (succeeded > 0) {
                        isLikedBatchMode = false
                        selectedLikedKeys = emptySet()
                    }
                }
            },
            onDismiss = { showLikedFolders = false },
        )
    }

    if (pendingLikedRemove && likedVideosViewModel != null) {
        CommonListConfirmationDialog(
            title = stringResource(R.string.pm_lst_unlike_title),
            message = stringResource(R.string.pm_lst_unlike_msg, selectedLikedKeys.size),
            confirmLabel = stringResource(R.string.pm_aud_unlike),
            dismissLabel = stringResource(R.string.common_back),
            confirmEnabled = !isManagingLikes,
            onDismiss = { pendingLikedRemove = false },
            onConfirm = {
                val aids = videosProvider().filter { favoriteDetailRenderKey(it) in selectedLikedKeys && it.id > 0 }.map { it.id }
                pendingLikedRemove = false
                likedVideosViewModel.manageLikedVideos(aids, removeLike = true) { succeeded, message ->
                    AppStatusPillBus.showOrToast(context, message)
                    if (succeeded > 0) {
                        isLikedBatchMode = false
                        selectedLikedKeys = emptySet()
                    }
                }
            },
        )
    }
}

@Composable
private fun CreateFavoriteFolderDialogHost(
    favoriteViewModel: FavoriteViewModel?,
    isFavoriteManaging: Boolean,
    showCreateFavoriteFolderState: MutableState<Boolean>,
    favoriteFolderEditorTitleState: MutableState<String>,
    favoriteFolderEditorIntroState: MutableState<String>,
    favoriteFolderEditorPrivateState: MutableState<Boolean>,
    showMealtimeGachaState: MutableState<Boolean>,
) {
    var showCreateFavoriteFolder by showCreateFavoriteFolderState
    var favoriteFolderEditorTitle by favoriteFolderEditorTitleState
    var favoriteFolderEditorIntro by favoriteFolderEditorIntroState
    var favoriteFolderEditorPrivate by favoriteFolderEditorPrivateState
    var showMealtimeGacha by showMealtimeGachaState

    if (showCreateFavoriteFolder) {
        AppAlertDialog(
            onDismissRequest = { showCreateFavoriteFolder = false },
            title = { AppText(stringResource(R.string.pm_lst_new_folder_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Medium)) {
                    AppTextField(
                        value = favoriteFolderEditorTitle,
                        onValueChange = { favoriteFolderEditorTitle = it },
                        label = stringResource(R.string.pm_lst_folder_name_label),
                        placeholder = stringResource(R.string.pm_lst_folder_name_hint),
                    )
                    AppTextField(
                        value = favoriteFolderEditorIntro,
                        onValueChange = { favoriteFolderEditorIntro = it },
                        label = stringResource(R.string.pm_lst_folder_intro_label),
                        placeholder = stringResource(R.string.pm_lst_optional_hint),
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        AppText(stringResource(R.string.pm_lst_set_private))
                        AppSwitch(
                            checked = favoriteFolderEditorPrivate,
                            onCheckedChange = { favoriteFolderEditorPrivate = it },
                        )
                    }
                }
            },
            confirmButton = {
                AppDialogAction(
                    enabled = favoriteFolderEditorTitle.isNotBlank() && isFavoriteManaging.not(),
                    onClick = {
                        favoriteViewModel?.createFavoriteFolder(
                            title = favoriteFolderEditorTitle,
                            intro = favoriteFolderEditorIntro,
                            isPrivate = favoriteFolderEditorPrivate,
                        )
                        showCreateFavoriteFolder = false
                    showMealtimeGacha = false
                    },
                ) {
                    AppText(stringResource(R.string.pm_lst_create_btn))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { showCreateFavoriteFolder = false }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun FavoriteFolderTransferDialogHost(
    favoriteViewModel: FavoriteViewModel?,
    foldersState: List<FavFolder>,
    selectedFolderIndex: Int,
    pendingFavoriteTransferCopyState: MutableState<Boolean?>,
    selectedFavoriteResourceIdsState: MutableState<Set<Long>>,
    isFavoriteBatchModeState: MutableState<Boolean>,
) {
    var pendingFavoriteTransferCopy by pendingFavoriteTransferCopyState
    var selectedFavoriteResourceIds by selectedFavoriteResourceIdsState
    var isFavoriteBatchMode by isFavoriteBatchModeState

    pendingFavoriteTransferCopy?.let { copy ->
        var selectedTargetMediaId by remember(copy, selectedFolderIndex) { mutableStateOf<Long?>(null) }
        val targetFolders = remember(foldersState, selectedFolderIndex) {
            foldersState.filterIndexed { index, _ -> index != selectedFolderIndex }
        }
        TargetFavoriteFolderPickerDialog(
            title = stringResource(if (copy) R.string.pm_lst_copy_to_folder else R.string.pm_lst_move_to_folder),
            folders = targetFolders,
            isLoading = false,
            selectedFolderId = selectedTargetMediaId,
            onSelectFolderId = { selectedTargetMediaId = it },
            keySelector = ::resolveFavoriteFolderMediaId,
            onConfirm = { targetMediaId ->
                favoriteViewModel?.copyOrMoveSelectedFavoriteResources(
                    resourceIds = selectedFavoriteResourceIds,
                    targetMediaId = targetMediaId,
                    copy = copy,
                )
                selectedFavoriteResourceIds = emptySet()
                isFavoriteBatchMode = false
                pendingFavoriteTransferCopy = null
            },
            onDismiss = { pendingFavoriteTransferCopy = null },
        )
    }
}

@Composable
private fun FavoriteDetailTransferDialogHost(
    seasonSeriesDetailViewModel: SeasonSeriesDetailViewModel?,
    canCopyFavoriteDetailResources: Boolean,
    canManageFavoriteDetailResources: Boolean,
    videosProvider: () -> List<VideoItem>,
    favoriteDetailRenderKey: (VideoItem) -> String,
    pendingFavoriteDetailTransferCopyState: MutableState<Boolean?>,
    selectedFavoriteDetailTransferFolderIdState: MutableState<Long?>,
    selectedFavoriteDetailKeysState: MutableState<Set<String>>,
    isFavoriteDetailBatchModeState: MutableState<Boolean>,
) {
    var pendingFavoriteDetailTransferCopy by pendingFavoriteDetailTransferCopyState
    var selectedFavoriteDetailTransferFolderId by selectedFavoriteDetailTransferFolderIdState
    var selectedFavoriteDetailKeys by selectedFavoriteDetailKeysState
    var isFavoriteDetailBatchMode by isFavoriteDetailBatchModeState

    pendingFavoriteDetailTransferCopy?.let { copy ->
        val detailTransferVm = seasonSeriesDetailViewModel
        if (detailTransferVm != null && canCopyFavoriteDetailResources && (copy || canManageFavoriteDetailResources)) {
            val transferFolders by detailTransferVm.transferFolders.collectAsStateWithLifecycle()
            val isLoadingTransferFolders by detailTransferVm.isLoadingTransferFolders.collectAsStateWithLifecycle()
            TargetFavoriteFolderPickerDialog(
                title = stringResource(if (copy) R.string.pm_lst_copy_to_folder else R.string.pm_lst_move_to_folder),
                folders = transferFolders,
                isLoading = isLoadingTransferFolders,
                selectedFolderId = selectedFavoriteDetailTransferFolderId,
                onSelectFolderId = { selectedFavoriteDetailTransferFolderId = it },
                onConfirm = { targetId ->
                    detailTransferVm.copyOrMoveFavoriteResources(
                        resourceIds = resolveFavoriteDetailResourceIds(
                            videosProvider(),
                            selectedFavoriteDetailKeys,
                            favoriteDetailRenderKey
                        ),
                        targetMediaId = targetId,
                        copy = copy,
                    )
                    selectedFavoriteDetailKeys = emptySet()
                    isFavoriteDetailBatchMode = false
                    pendingFavoriteDetailTransferCopy = null
                },
                onDismiss = { pendingFavoriteDetailTransferCopy = null },
            )
        }
    }
}

@Composable
private fun CommonListMealtimeGacha(
    showMealtimeGachaState: MutableState<Boolean>,
    isHistory: Boolean,
    isFavorite: Boolean,
    favoriteItemsProvider: () -> List<VideoItem>,
    historyItemsProvider: () -> List<VideoItem>,
    onVideoClick: (String, Long, String, Boolean) -> Unit,
) {
    var showMealtimeGacha by showMealtimeGachaState

    if (showMealtimeGacha) {
        val gachaSourceItems = when {
            isFavorite -> favoriteItemsProvider()
            isHistory -> historyItemsProvider()
            else -> emptyList()
        }
        val gachaCandidates = remember(gachaSourceItems) {
            gachaSourceItems.mapNotNull { it.toMealtimeGachaCandidate() }
        }
        if (gachaCandidates.isNotEmpty()) {
            MealtimeGachaSheet(
                candidates = gachaCandidates,
                sourceLabel = stringResource(if (isHistory) R.string.pm_lst_watch_history_label else R.string.pm_lst_cur_folder_label),
                onPlay = { picked ->
                    onVideoClick(picked.bvid, picked.cid, picked.coverUrl, picked.isVertical)
                },
                onDismiss = { showMealtimeGacha = false },
            )
        }
    }
}

@Composable
private fun CommonListHistoryFilters(
    isHistoryPaused: Boolean,
    onToggleHistoryPause: () -> Unit,
    commonListTabsVisible: Boolean,
    historyFilters: List<HistoryContentFilter>,
    historyContentFilter: HistoryContentFilter,
    onHistoryFilterSelected: (HistoryContentFilter) -> Unit,
    isHistoryBatchMode: Boolean,
    historyFilterChrome: HistoryFilterTabChromeSpec,
    visibleHeaderBackdrop: Backdrop?,
    historyPagerState: PagerState,
) {
    if (isHistoryPaused) {
        // PiliPlus：暂停提示为 secondaryContainer 细条
        AppSurface(
            onClick = onToggleHistoryPause,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacingTokens.Medium),
            shape = AppShapes.container(ContainerLevel.Pill),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            AppText(
                text = stringResource(R.string.pm_lst_history_paused_banner),
                modifier = Modifier.padding(AppSpacingTokens.Medium),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
    }
    val historyFilterOptions = HistoryContentFilter.entries.map { filter ->
        AppSegmentOption(value = filter, label = stringResource(filter.labelRes))
    }
    AnimatedVisibility(
        visible = commonListTabsVisible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        AppThemeAdaptiveTabRow(
            // Glass indicator fills the measured slot; native geometry keeps its defaults.
            liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
            role = com.android.purebilibili.core.ui.components.AppTabRowRole.FILTER,
            options = historyFilterOptions,
            selectedValue = historyFilters.getOrElse(historyPagerState.tabSelectedPage) { historyContentFilter },
            onSelectionChange = onHistoryFilterSelected,
            enabled = !isHistoryBatchMode,
            scrollable = historyFilterChrome.itemWidthDp != null,
            // Keep the shared measured-width default when no explicit slot
            // width was requested; 0.dp would override that contract.
            minTabWidth = historyFilterChrome.itemWidthDp?.dp ?: Dp.Unspecified,
            height = historyFilterChrome.heightDp.dp,
            indicatorHeight = historyFilterChrome.indicatorHeightDp.dp,
            labelFontSize = com.android.purebilibili.core.ui.appTabLabelFontSize(),
            dragSelectionEnabled = historyFilterChrome.dragSelectionEnabled,
            tapPressRefractionEnabled = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = historyFilterChrome.horizontalPaddingDp.dp,
                )
                // 仅下移历史页玻璃筛选 Dock，保留 MD3、Miuix 原生间距。
                .padding(top = if (historyFilterChrome.useLiquidDock) AppSpacingTokens.ExtraSmall else 0.dp),
            miuixBackdrop = visibleHeaderBackdrop,
            indicatorPositionProvider = {
                historyPagerState.tabIndicatorPosition
            },
            isScrollInProgressProvider = {
                historyPagerState.isScrollInProgress || historyPagerState.isTabSelectionInProgress
            },
            pagerTargetPositionProvider = { historyPagerState.tabSelectedPage.toFloat() },
        )
    }
    Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
}

@androidx.compose.runtime.Stable
private class CommonListFavoriteUiState(
    val favoriteSectionState: MutableState<FavoriteSection>,
    val favoriteCategoryViewModel: FavoriteCategoryViewModel?,
    val favoriteCategoryState: FavoriteCategoryUiState?,
    val isFavoriteCategorySelectionMode: Boolean,
    val isFavoriteBatchModeState: MutableState<Boolean>,
    val selectedFavoriteResourceIdsState: MutableState<Set<Long>>,
    val showFavoriteBatchDeleteConfirmState: MutableState<Boolean>,
    val pendingFavoriteTransferCopyState: MutableState<Boolean?>,
    val showCreateFavoriteFolderState: MutableState<Boolean>,
    val showMealtimeGachaState: MutableState<Boolean>,
    val favoriteFolderEditorTitleState: MutableState<String>,
    val favoriteFolderEditorIntroState: MutableState<String>,
    val favoriteFolderEditorPrivateState: MutableState<Boolean>,
    val showFavoriteFolderDeleteConfirmState: MutableState<Boolean>,
    val isFavoriteFolderSelectionModeState: MutableState<Boolean>,
    val selectedFavoriteFolderIdsState: MutableState<Set<Long>>,
    val selectedFavoriteFolders: List<com.android.purebilibili.data.model.response.FavFolder>,
    val favoriteFolderPermissions: FavoriteFolderBatchPermissions,
    val exitFavoriteFolderSelection: () -> Unit,
    val isSubscribedBrowse: Boolean,
    val searchQueryState: MutableState<String>,
    val canSearchFavoriteVideos: Boolean,
    val shouldShowFavoriteSearchResults: Boolean,
)

@Composable
private fun rememberCommonListFavoriteUiState(
    favoriteViewModel: FavoriteViewModel?,
    initialFavoriteSection: FavoriteSection,
    initialSearchQuery: String,
    foldersState: List<com.android.purebilibili.data.model.response.FavFolder>,
    accountIdentity: com.android.purebilibili.core.store.AccountSessionIdentity,
    favoriteBrowseSection: FavoriteBrowseSection,
    isCurrentPage: Boolean,
    onClearFavoriteCleanInvalidConfirm: () -> Unit,
): CommonListFavoriteUiState {
    val favoriteSectionState = rememberSaveable(initialFavoriteSection) { mutableStateOf(initialFavoriteSection) }
    val favoriteSection = favoriteSectionState.value
    val favoriteCategoryViewModel = if (favoriteViewModel != null && favoriteSection != FavoriteSection.VIDEO) {
        androidx.lifecycle.viewmodel.compose.viewModel<FavoriteCategoryViewModel>(
            key = "favorite_category:${favoriteSection.name}",
        )
    } else null
    val favoriteCategoryState = favoriteCategoryViewModel?.uiState?.collectAsStateWithLifecycle()?.value?.let { category ->
        category.takeIf { it.section == favoriteSection }
            ?: FavoriteCategoryUiState(section = favoriteSection, isLoading = true)
    }
    val isFavoriteCategorySelectionMode = favoriteCategoryState?.isSelecting == true
    val isFavoriteBatchModeState = rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val selectedFavoriteResourceIdsState = rememberSaveable { androidx.compose.runtime.mutableStateOf(setOf<Long>()) }
    val showFavoriteBatchDeleteConfirmState = rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val pendingFavoriteTransferCopyState = rememberSaveable { androidx.compose.runtime.mutableStateOf<Boolean?>(null) }
    val showCreateFavoriteFolderState = rememberSaveable { mutableStateOf(false) }
    val showMealtimeGachaState = rememberSaveable { mutableStateOf(false) }
    val favoriteFolderEditorTitleState = rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    val favoriteFolderEditorIntroState = rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    val favoriteFolderEditorPrivateState = rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val showFavoriteFolderDeleteConfirmState = rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val isFavoriteFolderSelectionModeState = rememberSaveable { mutableStateOf(false) }
    val selectedFavoriteFolderIdsState = rememberSaveable { mutableStateOf(setOf<Long>()) }
    val selectedFavoriteFolders = remember(foldersState, selectedFavoriteFolderIdsState.value) {
        foldersState.filter { resolveFavoriteFolderMediaId(it) in selectedFavoriteFolderIdsState.value }
    }
    val favoriteFolderPermissions = favoriteFolderBatchPermissions(
        selectedFavoriteFolders,
        foldersState.firstOrNull()?.let(::resolveFavoriteFolderMediaId),
        accountIdentity.mid,
    )
    val exitFavoriteFolderSelection: () -> Unit = {
        isFavoriteFolderSelectionModeState.value = false
        selectedFavoriteFolderIdsState.value = emptySet()
        showFavoriteFolderDeleteConfirmState.value = false
        onClearFavoriteCleanInvalidConfirm()
    }
    LaunchedEffect(favoriteBrowseSection, favoriteSection, accountIdentity) {
        exitFavoriteFolderSelection()
    }
    LaunchedEffect(foldersState) {
        val validIds = foldersState.mapTo(HashSet(), ::resolveFavoriteFolderMediaId)
        selectedFavoriteFolderIdsState.value = selectedFavoriteFolderIdsState.value.intersect(validIds)
    }
    val isSubscribedBrowse = favoriteViewModel != null &&
        favoriteSection == FavoriteSection.VIDEO &&
        favoriteBrowseSection == FavoriteBrowseSection.SUBSCRIBED
    val searchQueryState = rememberSaveable { androidx.compose.runtime.mutableStateOf(initialSearchQuery) }
    val canSearchFavoriteVideos = supportsFavoriteVideoSearch(
        favoriteViewModelAvailable = favoriteViewModel != null,
        isSubscribedBrowse = isSubscribedBrowse,
        favoriteSection = favoriteSection,
    )
    val shouldShowFavoriteSearchResults = shouldRunFavoriteVideoSearch(
        favoriteViewModelAvailable = favoriteViewModel != null,
        isSubscribedBrowse = isSubscribedBrowse,
        favoriteSection = favoriteSection,
        searchQuery = searchQueryState.value,
    )
    LaunchedEffect(favoriteViewModel, isSubscribedBrowse, isCurrentPage, accountIdentity) {
        if (isSubscribedBrowse && isCurrentPage) {
            favoriteViewModel?.ensureSubscribedFoldersLoaded()
        }
    }
    return CommonListFavoriteUiState(
        favoriteSectionState = favoriteSectionState,
        favoriteCategoryViewModel = favoriteCategoryViewModel,
        favoriteCategoryState = favoriteCategoryState,
        isFavoriteCategorySelectionMode = isFavoriteCategorySelectionMode,
        isFavoriteBatchModeState = isFavoriteBatchModeState,
        selectedFavoriteResourceIdsState = selectedFavoriteResourceIdsState,
        showFavoriteBatchDeleteConfirmState = showFavoriteBatchDeleteConfirmState,
        pendingFavoriteTransferCopyState = pendingFavoriteTransferCopyState,
        showCreateFavoriteFolderState = showCreateFavoriteFolderState,
        showMealtimeGachaState = showMealtimeGachaState,
        favoriteFolderEditorTitleState = favoriteFolderEditorTitleState,
        favoriteFolderEditorIntroState = favoriteFolderEditorIntroState,
        favoriteFolderEditorPrivateState = favoriteFolderEditorPrivateState,
        showFavoriteFolderDeleteConfirmState = showFavoriteFolderDeleteConfirmState,
        isFavoriteFolderSelectionModeState = isFavoriteFolderSelectionModeState,
        selectedFavoriteFolderIdsState = selectedFavoriteFolderIdsState,
        selectedFavoriteFolders = selectedFavoriteFolders,
        favoriteFolderPermissions = favoriteFolderPermissions,
        exitFavoriteFolderSelection = exitFavoriteFolderSelection,
        isSubscribedBrowse = isSubscribedBrowse,
        searchQueryState = searchQueryState,
        canSearchFavoriteVideos = canSearchFavoriteVideos,
        shouldShowFavoriteSearchResults = shouldShowFavoriteSearchResults,
    )
}

@androidx.compose.runtime.Stable
private class CommonListScrollAndBackToTopState(
    val bottomOverlayPadding: Dp,
    val commonListBottomPadding: Dp,
    val activeCommonListScrollState: () -> CommonListScrollState,
    val shouldShowBackToTop: Boolean,
) {
    suspend fun scrollToTop() {
        when (val scrollState = activeCommonListScrollState()) {
            is CommonListScrollState.Grid -> scrollState.state.animateScrollToTop()
            is CommonListScrollState.List -> scrollState.state.animateScrollToTop()
        }
    }
}

@Composable
private fun rememberCommonListScrollAndBackToTopState(
    shouldAutoHideBottomBar: Boolean,
    isAnyBatchOrSelectionMode: Boolean,
    favoriteViewModel: FavoriteViewModel?,
    favoriteSection: FavoriteSection,
    isSubscribedBrowse: Boolean,
    shouldShowFavoriteSearchResults: Boolean,
    activeSplitDetailGridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState?,
    historyViewModel: HistoryViewModel?,
    historyPagerCurrentPage: Int,
    primaryGridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    subscribedFolderGridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    favoriteFolderListState: androidx.compose.foundation.lazy.LazyListState,
    favoriteCategoryGridState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    historyPagerGridStates: Map<Int, androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState>,
    listCollapseModeProvider: () -> CommonListHeaderCollapseMode,
    onCommonListTabsVisibleChange: (Boolean) -> Unit,
    commonListTabsVisibleProvider: () -> Boolean,
    lastFirstVisibleItemProvider: () -> Int,
    lastScrollOffsetProvider: () -> Int,
    onLastScrollPositionChange: (Int, Int) -> Unit,
    scrollToTopChannel: Channel<Unit>?,
): CommonListScrollAndBackToTopState {
    val liveCommonListBottomPadding = LocalBottomBarContentPadding.current
    val isBottomBarVisibleForPadding = com.android.purebilibili.core.ui.LocalBottomBarVisible.current
    val bottomOverlayPadding = com.android.purebilibili.core.ui.rememberStickyBottomBarContentPadding(
        autoHideEnabled = shouldAutoHideBottomBar,
        liveBottomPadding = liveCommonListBottomPadding,
        isBottomBarVisible = isBottomBarVisibleForPadding,
    )
    val commonListBottomPadding = bottomOverlayPadding + if (isAnyBatchOrSelectionMode) 80.dp else 0.dp
    val activeCommonListScrollState = remember(
        favoriteViewModel,
        favoriteSection,
        isSubscribedBrowse,
        shouldShowFavoriteSearchResults,
        activeSplitDetailGridState,
        historyViewModel,
        historyPagerCurrentPage,
        primaryGridState,
        subscribedFolderGridState,
        favoriteFolderListState,
        favoriteCategoryGridState,
        historyPagerGridStates,
    ) {
        {
            when {
                favoriteViewModel != null && favoriteSection != FavoriteSection.VIDEO ->
                    CommonListScrollState.Grid(favoriteCategoryGridState)
                shouldShowFavoriteSearchResults ->
                    CommonListScrollState.Grid(primaryGridState)
                isSubscribedBrowse -> CommonListScrollState.Grid(subscribedFolderGridState)
                favoriteViewModel != null && activeSplitDetailGridState != null ->
                    CommonListScrollState.Grid(activeSplitDetailGridState)
                favoriteViewModel != null -> CommonListScrollState.List(favoriteFolderListState)
                historyViewModel != null -> {
                    historyPagerGridStates[historyPagerCurrentPage]?.let(CommonListScrollState::Grid)
                        ?: CommonListScrollState.Grid(primaryGridState)
                }
                else -> CommonListScrollState.Grid(primaryGridState)
            }
        }
    }
    val latestCollapseModeProvider by androidx.compose.runtime.rememberUpdatedState(listCollapseModeProvider)
    val latestOnTabsVisibleChange by androidx.compose.runtime.rememberUpdatedState(onCommonListTabsVisibleChange)
    val latestTabsVisibleProvider by androidx.compose.runtime.rememberUpdatedState(commonListTabsVisibleProvider)
    val latestLastFirstVisibleItem by androidx.compose.runtime.rememberUpdatedState(lastFirstVisibleItemProvider)
    val latestLastScrollOffset by androidx.compose.runtime.rememberUpdatedState(lastScrollOffsetProvider)
    val latestOnLastScrollPositionChange by androidx.compose.runtime.rememberUpdatedState(onLastScrollPositionChange)
    LaunchedEffect(activeCommonListScrollState) {
        snapshotFlow {
            when (val scrollState = activeCommonListScrollState()) {
                is CommonListScrollState.Grid -> Pair(
                    scrollState.state.firstVisibleItemIndex,
                    scrollState.state.firstVisibleItemScrollOffset,
                )
                is CommonListScrollState.List -> Pair(
                    scrollState.state.firstVisibleItemIndex,
                    scrollState.state.firstVisibleItemScrollOffset,
                )
            }
        }
            .distinctUntilChanged()
            .collect { (firstVisibleItem, scrollOffset) ->
                val nextVisible = resolveCommonListTabsVisibleOnScroll(
                    firstVisibleItem = firstVisibleItem,
                    scrollOffset = scrollOffset,
                    lastFirstVisibleItem = latestLastFirstVisibleItem(),
                    lastScrollOffset = latestLastScrollOffset(),
                    mode = latestCollapseModeProvider(),
                    currentVisible = latestTabsVisibleProvider(),
                )
                latestOnTabsVisibleChange(nextVisible)
                latestOnLastScrollPositionChange(firstVisibleItem, scrollOffset)
            }
    }
    val shouldShowBackToTop by remember(activeCommonListScrollState) {
        derivedStateOf {
            when (val scrollState = activeCommonListScrollState()) {
                is CommonListScrollState.Grid -> shouldShowCommonListBackToTop(
                    firstVisibleItemIndex = scrollState.state.firstVisibleItemIndex,
                    firstVisibleItemScrollOffset = scrollState.state.firstVisibleItemScrollOffset,
                )
                is CommonListScrollState.List -> shouldShowCommonListBackToTop(
                    firstVisibleItemIndex = scrollState.state.firstVisibleItemIndex,
                    firstVisibleItemScrollOffset = scrollState.state.firstVisibleItemScrollOffset,
                )
            }
        }
    }
    val result = CommonListScrollAndBackToTopState(
        bottomOverlayPadding = bottomOverlayPadding,
        commonListBottomPadding = commonListBottomPadding,
        activeCommonListScrollState = activeCommonListScrollState,
        shouldShowBackToTop = shouldShowBackToTop,
    )
    LaunchedEffect(scrollToTopChannel, activeCommonListScrollState) {
        scrollToTopChannel?.receiveAsFlow()?.collect {
            result.scrollToTop()
        }
    }
    return result
}

@Composable
private fun HistoryFilterPagingEffects(
    historyViewModel: HistoryViewModel?,
    historyContentFilter: HistoryContentFilter,
    state: ListUiState,
    visibleItemCount: Int,
    historyHasMore: Boolean,
    historyIsLoadingMore: Boolean,
    isCurrentPage: Boolean,
) {
    LaunchedEffect(historyViewModel, historyContentFilter, isCurrentPage) {
        if (isCurrentPage) {
            historyViewModel?.setHistoryListType(resolveHistoryListType(historyContentFilter))
        }
    }

    LaunchedEffect(
        historyViewModel,
        historyContentFilter,
        state.isLoading,
        state.error,
        state.loadMoreError,
        state.items.size,
        visibleItemCount,
        historyHasMore,
        historyIsLoadingMore,
        isCurrentPage,
    ) {
        if (
            isCurrentPage && historyViewModel != null &&
            !state.isLoading &&
            state.error == null &&
            state.loadMoreError == null &&
            shouldLoadMoreHistoryFilterResults(
                filter = historyContentFilter,
                filteredItemCount = visibleItemCount,
                hasMore = historyHasMore,
                isLoading = historyIsLoadingMore
            )
        ) {
            historyViewModel.loadMore()
        }
    }
}

@Composable
private fun CommonListEmptyContent(
    emptyViewportModifier: Modifier,
    headerContent: (@Composable () -> Unit)?,
    outerPadding: androidx.compose.ui.unit.Dp,
    error: String?,
    onRetry: (() -> Unit)?,
    loadMoreError: String?,
    onRetryLoadMore: (() -> Unit)?,
    onGoToLogin: (() -> Unit)? = null,
) {
    if (error != null) {
        Column(
            modifier = emptyViewportModifier.padding(horizontal = AppSpacingTokens.Large),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (headerContent == null) Arrangement.Center else Arrangement.spacedBy(16.dp)
        ) {
            headerContent?.invoke()
            AppText(
                text = error,
                color = AppContentColors.secondaryText(),
                style = MaterialTheme.typography.bodyMedium
            )
            if (onGoToLogin != null) {
                Spacer(modifier = Modifier.height(AppSpacingTokens.Small))
                AppText(
                    text = stringResource(R.string.w13_login_required_hint),
                    color = AppContentColors.secondaryText(),
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
                AppButton(onClick = onGoToLogin) {
                    AppText(stringResource(R.string.w13_go_to_login))
                }
            } else if (onRetry != null) {
                Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
                AppButton(onClick = onRetry) {
                    AppText(stringResource(R.string.common_retry))
                }
            }
        }
    } else if (loadMoreError != null && onRetryLoadMore != null) {
        Box(modifier = emptyViewportModifier, contentAlignment = Alignment.Center) {
            ListLoadError(
                message = stringResource(R.string.pm_lst_load_more_err, loadMoreError),
                onRetry = onRetryLoadMore,
                modifier = Modifier.fillMaxWidth().padding(AppSpacingTokens.Medium),
            )
        }
    } else {
        if (headerContent != null) {
            Column(
                modifier = emptyViewportModifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = outerPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                headerContent()
                com.android.purebilibili.core.ui.EmptyState(message = stringResource(R.string.pm_lst_no_data))
            }
        } else {
            Box(modifier = emptyViewportModifier, contentAlignment = Alignment.Center) {
                com.android.purebilibili.core.ui.EmptyState(message = stringResource(R.string.pm_lst_no_data))
            }
        }
    }
}

@Composable
private fun CommonListSearchPagingEffect(
    searchPaginationFallbackEnabled: Boolean,
    allowAutomaticLoadMore: Boolean,
    searchQuery: String,
    totalCount: Int,
    filteredCount: Int,
    isLoading: Boolean,
    error: String?,
    loadMoreError: String?,
    hasMoreSearchResults: Boolean,
    isLoadingMoreSearchResults: Boolean,
    onLoadMore: () -> Unit,
) {
    LaunchedEffect(
        searchPaginationFallbackEnabled,
        allowAutomaticLoadMore,
        searchQuery,
        totalCount,
        filteredCount,
        isLoading,
        error,
        loadMoreError,
        hasMoreSearchResults,
        isLoadingMoreSearchResults
    ) {
        if (
            allowAutomaticLoadMore && searchPaginationFallbackEnabled &&
            !isLoading &&
            error == null &&
            loadMoreError == null &&
            shouldLoadMoreCommonListSearchResults(
                searchQuery = searchQuery,
                filteredItemCount = filteredCount,
                hasMore = hasMoreSearchResults,
                isLoadingMore = isLoadingMoreSearchResults
            )
        ) {
            onLoadMore()
        }
    }
}
