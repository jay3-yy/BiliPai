// 文件路径: feature/home/HomeScreen.kt
package com.android.purebilibili.feature.home

import com.android.purebilibili.feature.plugin.QuickContentFilterTarget
import com.android.purebilibili.core.ui.components.AppBulletinController
import com.android.purebilibili.feature.home.components.LiquidGlassTuning
import com.android.purebilibili.feature.home.components.HomeUiSkinDecoration
import androidx.compose.material3.DrawerState
import android.view.View
import com.android.purebilibili.app.StatusBarScrollToTopHandler
import com.android.purebilibili.navigation3.BiliPaiNavKey

import com.android.purebilibili.core.plugin.BuiltinPluginIds


import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import com.android.purebilibili.core.ui.LocalGlobalWallpaperBackdropVisible
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperBackdropSource
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperUri
import android.os.SystemClock
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.*
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi //  Added
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import com.android.purebilibili.core.ui.rememberHomeStaggeredGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.*  // 🌊 瀑布流布局
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource
import com.android.purebilibili.feature.home.components.refreshOverlayGlassEnabled
import com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.blur.rememberPagerBackdropExposed
import com.android.purebilibili.core.ui.blur.LocalProgressiveBackdropExposed
import com.android.purebilibili.core.ui.common.HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import androidx.compose.foundation.pager.rememberPagerState
import com.android.purebilibili.core.ui.components.AppHorizontalPager
import com.android.purebilibili.navigation.animatePagerSelection
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.rememberVisualWorkActive
import com.android.purebilibili.core.util.animateScrollWhileActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.graphicsLayer
import com.android.purebilibili.navigation3.LocalNavigationControlMotionGroup
import com.android.purebilibili.navigation3.rememberNavigationControlMotionGroup
import com.android.purebilibili.navigation3.rememberSystemWindowControlNeighborModifier
import androidx.compose.ui.zIndex
import androidx.compose.material3.DrawerValue
import com.android.purebilibili.core.ui.components.AppModalNavigationDrawer
import com.android.purebilibili.core.ui.components.AppButton
import androidx.compose.material3.rememberDrawerState
import com.android.purebilibili.feature.home.components.MineSideDrawer
import com.android.purebilibili.feature.home.components.LocalVideoPreviewPeekSession
import com.android.purebilibili.feature.home.components.VideoPreviewPeekSession
import com.android.purebilibili.feature.home.components.videoPreviewPeekPointerBridge
import com.android.purebilibili.feature.home.components.resolveHomeTopLinkedBottomBarAppearance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.luminance  //  状态栏亮度计算
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.purebilibili.core.ui.AppPullRefreshLoadingIndicator
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.AppPullRefreshIndicatorStyle
import com.android.purebilibili.core.ui.rememberAppPullRefreshProfile
import com.android.purebilibili.core.ui.rememberAppSemanticVisualPolicy
import com.android.purebilibili.core.ui.rememberAppTopChromePolicy

import com.android.purebilibili.feature.settings.GITHUB_URL
import com.android.purebilibili.core.store.CommonListHeaderCollapseMode
import com.android.purebilibili.core.store.HomeHeaderCollapseMode
import com.android.purebilibili.core.store.SettingsManager //  引入 SettingsManager
import com.android.purebilibili.core.store.resolveEffectiveHomeSettings

import com.android.purebilibili.core.store.resolveHomeHeaderBlurEnabled
import com.android.purebilibili.core.plugin.skin.rememberUiSkinState
//  从 components 包导入拆分后的组件
import com.android.purebilibili.feature.home.components.BottomNavItem
import com.android.purebilibili.feature.home.components.FluidHomeTopBar
import com.android.purebilibili.feature.home.components.FrostedSideBar
import com.android.purebilibili.feature.home.components.CategoryTabRow
import com.android.purebilibili.feature.home.components.HomeHeader
import com.android.purebilibili.feature.home.components.HomeRefreshIndicator
import com.android.purebilibili.feature.home.components.nativeMd3TopTabSelectionSpec
import com.android.purebilibili.feature.home.components.HomeInteractionMotionBudget
import com.android.purebilibili.feature.home.components.rememberHomeUiSkinDecoration
import com.android.purebilibili.feature.home.components.resolveHomeInteractionMotionBudget
import com.android.purebilibili.feature.home.components.resolveHomeDrawerScrimAlpha
import com.android.purebilibili.feature.home.components.resolveTopTabStyle
import com.android.purebilibili.feature.home.components.resolveHomeTopChromeMaterialMode
import com.android.purebilibili.feature.home.components.resolveHomeTopPresetStyle
import com.android.purebilibili.feature.home.components.resolveHomeTopTabYOffsetDp
import com.android.purebilibili.feature.home.components.resolveLiquidGlassTuning
import com.android.purebilibili.feature.home.policy.BottomBarVisibilityIntent
import com.android.purebilibili.feature.home.policy.HomeBottomBarScrollState
import com.android.purebilibili.feature.home.policy.captureHomeFeedScrollAnchor
import com.android.purebilibili.feature.home.policy.resolveHomeHeaderTransitionRunning
import com.android.purebilibili.feature.home.policy.shouldReserveHomeBottomBarListPadding
import com.android.purebilibili.feature.home.policy.reduceHomeBottomBarListScroll
import com.android.purebilibili.feature.home.policy.shouldEmitBottomBarScrollSample
import com.android.purebilibili.feature.home.policy.resolveHomeBottomBarBaseVisibility
import com.android.purebilibili.feature.home.policy.resolveHomeRecommendationHeaderCollapseMode
import com.android.purebilibili.feature.bangumi.BangumiChannel
import com.android.purebilibili.feature.bangumi.HomeBangumiTabPage
import com.android.purebilibili.feature.live.LiveListScreen
import com.android.purebilibili.feature.home.policy.resolveHomeInitialTopTabPage
import com.android.purebilibili.feature.home.policy.shouldEnableHomeTopPagerUserScroll
//  从 cards 子包导入卡片组件
import com.android.purebilibili.feature.home.components.cards.ElegantVideoCard
import com.android.purebilibili.feature.home.components.cards.StoryVideoCard   //  故事卡片
import com.android.purebilibili.core.ui.LoadingAnimation
import com.android.purebilibili.core.ui.ErrorState as ModernErrorState
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppSpacingTokens
import dev.chrisbanes.haze.HazeState
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.LocalSharedTransitionScope  //  共享过渡
import com.android.purebilibili.core.ui.LocalSharedTransitionEnabled
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.core.ui.transition.LocalVideoCardTransitionBackgroundState
import com.android.purebilibili.core.ui.transition.LocalVideoCardTransitionClock
import com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase
import com.android.purebilibili.core.ui.transition.VideoCardTransitionSettleState
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionBackgroundScaleReduction
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionBackgroundSource
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionExposure
import com.android.purebilibili.core.ui.transition.shouldHomeFeedOwnVideoCardTransitionSnapshot
import com.android.purebilibili.core.ui.transition.shouldShowHomeOverlayChromeDuringVideoCardTransition
import com.android.purebilibili.core.ui.transition.shouldUseRealtimeVideoCardTransitionBackgroundBlur
import com.android.purebilibili.core.ui.transition.videoCardTransitionBackgroundEffect
import com.android.purebilibili.core.ui.transition.videoCardTransitionOverlayDepthEffect
import com.android.purebilibili.feature.home.components.BottomBarMatchedDockEdge
import com.android.purebilibili.feature.home.components.BottomBarMatchedDockVisibility
import com.android.purebilibili.core.ui.animation.LocalAppNavigationEntranceReady
import com.android.purebilibili.core.store.CardRemovalDissolveMode
import com.android.purebilibili.core.ui.animation.animationPreset
import com.android.purebilibili.core.ui.animation.gl.isThanosEffectSupported
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.blur.recoverableBlurEnabled
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import com.android.purebilibili.core.util.WindowHeightSizeClass
import com.android.purebilibili.core.util.VideoDetailPresentationMode
import com.android.purebilibili.core.util.VideoDetailPresentationInput
import com.android.purebilibili.core.util.resolveVideoDetailPresentation
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.core.ui.adaptive.resolveDeviceUiProfile
import com.android.purebilibili.core.ui.adaptive.resolveEffectiveMotionTier
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import com.android.purebilibili.core.ui.performance.TrackJankStateFlag
import com.android.purebilibili.core.ui.performance.TrackJankStateValue
import com.android.purebilibili.core.performance.PerformanceHomeSignal
import com.android.purebilibili.core.performance.TrackPerformanceHomeInteraction
import com.android.purebilibili.BuildConfig
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import com.android.purebilibili.feature.home.components.cards.WallpaperPalette
import com.android.purebilibili.feature.home.components.cards.WallpaperPaletteRequest
import com.android.purebilibili.feature.home.components.cards.WallpaperPaletteStore
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged  //  性能优化：防止重复触发
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map as mapFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import androidx.compose.animation.ExperimentalSharedTransitionApi  //  共享过渡实验API
import com.android.purebilibili.core.ui.LocalSetBottomBarVisible
import com.android.purebilibili.core.ui.LocalBottomBarVisible
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding

import kotlinx.coroutines.channels.Channel
import com.android.purebilibili.data.model.response.VideoItem // [Fix] Import VideoItem
import com.android.purebilibili.data.model.response.RecommendationFeedbackReason
import com.android.purebilibili.feature.home.components.HomeNotInterestedReasonSheet
import com.android.purebilibili.feature.partition.PartitionContent
import androidx.lifecycle.compose.collectAsStateWithLifecycle

enum class HomeScrollRequest {
    SCROLL_TO_TOP,
    SCROLL_TO_TOP_OR_REFRESH,
    SCROLL_TO_TOP_AND_REFRESH,
}

// 首页只有一个可见消费者；Channel 保证底栏重选/双击事件不会在暂停采集时丢失。
val LocalHomeScrollChannel = compositionLocalOf<Channel<HomeScrollRequest>?> { null }

/** Wallpaper-only LayerBackdrop used by video-card info surfaces. */
val LocalHomeWallpaperBackdrop = staticCompositionLocalOf<MiuixBackdrop?> { null }
val LocalHomeWallpaperBackdropReady = staticCompositionLocalOf { false }
val LocalHomeWallpaperIsStatic = staticCompositionLocalOf { false }
internal val LocalHomeWallpaperViewport = staticCompositionLocalOf { IntSize.Zero }
internal val LocalHomeWallpaperCoordinates = staticCompositionLocalOf<(() -> LayoutCoordinates?)?> { null }

// [New] Global Scroll Offset for Liquid Glass Effect
// Used to pass scroll position from HomeScreen to BottomBar without causing recomposition
val LocalHomeScrollOffset = compositionLocalOf { androidx.compose.runtime.mutableFloatStateOf(0f) }
val LocalHomeFeedScrollInProgress = compositionLocalOf { mutableStateOf(false) }

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)
internal val LocalOnHomeFirstCardDrawn = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }

@Composable
internal fun HomeScreen(
    dockFeed: HomeDockFeed? = null,
    viewModel: HomeViewModel = viewModel(),
    homeTopTabSettings: com.android.purebilibili.core.store.HomeTopTabSettings,
    onVideoClick: (HomeVideoClickRequest, onNavigationCommitted: (() -> Unit)?) -> Unit,
    onCompanionVideoClick: (HomeVideoClickRequest) -> Unit = {},
    availableFeedWidth: Dp? = null,
    companionPaneEnabled: Boolean = true,
    onProfileClick: () -> Unit,
    onDrawerProfileClick: (Dp) -> Unit,
    onLogout: (() -> Unit)? = null,
    onAccountSwitchClick: (() -> Unit)? = null,
    onSettingsClick: () -> Unit,
    onHeaderNavigate: (com.android.purebilibili.navigation3.BiliPaiNavKey, HomeHeaderControl, () -> Boolean) -> Unit,
    headerReturn: HomeHeaderReturn?,
    //  新增：动态页面回调
    onDynamicClick: () -> Unit = {},
    //  新增：历史记录回调
    onHistoryClick: () -> Unit = {},
    //  新增：分区回调
    onPartitionClick: () -> Unit = {},
    onWeeklySeriesClick: () -> Unit = {},
    partitionVideoSourceRoute: String = "partition",
    onPartitionVideoClick: (VideoItem) -> Unit = { video ->
        onVideoClick(
            HomeVideoClickRequest(
                bvid = video.bvid,
                cid = video.cid,
                coverUrl = video.pic,
                title = video.title,
                isVerticalVideo = video.resolveIsVerticalForNavigation(),
                source = HomeVideoClickSource.GRID,
                sourceRoute = partitionVideoSourceRoute
            ),
            null,
        )
    },
    //  新增：直播点击回调
    onLiveClick: (Long, String, String) -> Unit = { _, _, _ -> },  // roomId, title, uname
    //  [修复] 番剧/影视回调，接受类型参数 (1=番剧 2=电影 等)
    onBangumiClick: (Int) -> Unit = {},
    //  新增：分类点击回调（用于游戏、知识、科技等分类，传入 tid 和 name）
    onCategoryClick: (Int, String) -> Unit = { _, _ -> },
    //  [新增] 底栏扩展项目导航回调
    onFavoriteClick: () -> Unit = {},  // 收藏页面
    onLikedVideosClick: () -> Unit = {},  // 点赞视频页面
    onLiveListClick: () -> Unit = {},  // 底栏直播全屏页
    onLiveSearchClick: () -> Unit = {},
    onLiveMatchClick: () -> Unit = {},
    liveMatchTarget: BiliPaiNavKey.Web? = null,
    onLiveAreaClick: () -> Unit = {},
    onLiveFollowingClick: () -> Unit = {},
    onLiveAreaDetailClick: (Int, Int, String) -> Unit = { _, _, _ -> },
    onBangumiSeasonClick: (Long) -> Unit = {},
    onBangumiEpisodeClick: (Long, Long) -> Unit = { seasonId, _ -> onBangumiSeasonClick(seasonId) },
    onOpenFavoritePgc: ((BangumiChannel) -> Unit)? = null,
    onWatchLaterClick: () -> Unit = {},  // 稍后再看页面
    onDownloadClick: () -> Unit = {},  // 离线缓存页面
    onInboxClick: () -> Unit = {},  // 私信页面
    onListenVideoClick: () -> Unit = {},  // 听视频页面
    onStoryClick: () -> Unit = {},  //  [新增] 竖屏短视频
    onPluginsClick: () -> Unit = {},
    onSpaceClick: (Long) -> Unit = {},
    globalHazeState: dev.chrisbanes.haze.HazeState? = null,  //  [新增] 全局底栏模糊状态
    isTopLevelActive: Boolean = true,
    /** 首页是否在屏幕上。图片加载只看这个，不看数据同步是否就绪。 */
    pageOnScreen: Boolean = isTopLevelActive,
    visibleDuringNavigation: Boolean = false,
    isReturningFromVideoDetail: Boolean = false,
    isQuickReturningFromVideoDetail: Boolean = false,
    onVideoDetailReturnAnimationConsumed: () -> Unit = {},
    onRecoverStaleTransitionGate: () -> Unit = {},
) {
    if (!rememberHomeMemoryRecoveryReady(viewModel)) return
    com.android.purebilibili.core.performance.PerformanceScreenProbe("home")
    val onFirstCardDrawn = LocalOnHomeFirstCardDrawn.current
    val homeHostView = androidx.compose.ui.platform.LocalView.current
    val reportFirstCardDraw = remember(homeHostView, onFirstCardDrawn) {
        if (onFirstCardDrawn == null) Modifier else {
            var dispatched = false
            Modifier.drawWithContent {
                drawContent()
                if (!dispatched) {
                    dispatched = true
                    homeHostView.post { onFirstCardDrawn() }
                }
            }
        }
    }
    val pendingMemoryRecovery by viewModel.pendingMemoryRecovery.collectAsStateWithLifecycle()
    val feedNavigation = rememberHomeFeedNavigationCallbacks(onVideoClick, onSpaceClick, onLiveClick)
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val currentCategory by viewModel.currentCategory.collectAsStateWithLifecycle()
    val displayedTabIndexFromState by viewModel.displayedTabIndex.collectAsStateWithLifecycle()
    val displayedTabEntryFromState by viewModel.displayedTabEntry.collectAsStateWithLifecycle()
    val popularSubCategory by viewModel.popularSubCategory.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()
    val refreshNewItemsKey by viewModel.refreshNewItemsKey.collectAsStateWithLifecycle()
    val recommendOldContentAnchorBvid by viewModel.recommendOldContentAnchorBvid.collectAsStateWithLifecycle()
    val recommendOldContentStartIndex by viewModel.recommendOldContentStartIndex.collectAsStateWithLifecycle()
    val recommendOldContentRevealKey by viewModel.recommendOldContentRevealKey.collectAsStateWithLifecycle()
// val pullRefreshState = rememberPullToRefreshState() // [Removed] Moved inside HorizontalPager
    val context = LocalContext.current
    val benchmarkNativePager = if (BuildConfig.BUILD_TYPE.startsWith("benchmark")) {
        val activity = LocalActivity.current
        remember(activity) {
            activity?.intent?.takeIf { it.hasExtra("benchmark.homeNativePager") }
                ?.getBooleanExtra("benchmark.homeNativePager", false)
        }
    } else null
    val useNativeHomePager = benchmarkNativePager == true
    val messageBadgeMode = remember(context) {
        com.android.purebilibili.core.store.MessageCenterPreferences.messageBadgeMode(context)
    }
    val uiSkinState by rememberUiSkinState(context)
    val homeUiSkinDecoration = rememberHomeUiSkinDecoration(uiSkinState)
    val overlayMotionSpec = remember { resolveHomeOverlayMotionSpec() }
    val rawHomeSettings = com.android.purebilibili.feature.settings.rememberSettingsHomeConfiguration()
    val homeSettings = remember(rawHomeSettings, uiSkinState) {
        com.android.purebilibili.core.plugin.skin.resolveUiSkinHomeSettings(
            homeSettings = rawHomeSettings,
            uiSkinState = uiSkinState,
        )
    }
    val useRegularHomeGrid = !homeSettings.showFullVideoCardContent
    val gridStates = rememberHomeGridStates(HomeCategory.entries, useRegularHomeGrid)
    val popularGridStates = rememberHomeGridStates(PopularSubCategory.entries, useRegularHomeGrid)
    var liveScrollToTopRequestId by remember { mutableIntStateOf(0) }
    var bangumiScrollToTopRequestId by remember { mutableIntStateOf(0) }
    var partitionScrollToTopRequestId by remember { mutableIntStateOf(0) }
    var subscriptionScrollToTopRequestId by remember { mutableIntStateOf(0) }
    var subscriptionArticleOpen by remember { mutableStateOf(false) }
    var subscriptionArticleScrolling by remember { mutableStateOf(false) }
    val subscriptionListState = rememberHomeStaggeredGridState()
    // [Feature] Video Preview State (Global Scope)
    val downloadAccount by com.android.purebilibili.core.store.TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val tokenSessionRestored by com.android.purebilibili.core.store.TokenManager.sessionRestored.collectAsStateWithLifecycle()
    val downloadSelection = remember(currentCategory, popularSubCategory, downloadAccount) { HomeDownloadSelection() }
    val targetVideoItemState = remember { mutableStateOf<VideoItem?>(null) }
    var dissolvingNotInterestedBvids by remember { mutableStateOf<Set<String>>(emptySet()) }
    val pendingNotInterestedVideoState = remember { mutableStateOf<VideoItem?>(null) }
    var pendingNotInterestedVideo by pendingNotInterestedVideoState
    val pendingVideoShare = remember {
        mutableStateOf<com.android.purebilibili.feature.video.share.VideoSharePayload?>(null)
    }
    val coroutineScope = rememberCoroutineScope() // 用于双击回顶动画
    val headerSettleMotionSpec = AppMotionTokens.emphasizedSpec<Float>()
    val globalScrollOffset = LocalHomeScrollOffset.current
    val globalFeedScrollInProgress = LocalHomeFeedScrollInProgress.current
    val headerScrollState = rememberHomeHeaderScrollState(globalScrollOffset)
    val headerOffsetProvider = headerScrollState.offsetProvider
    var homeNavigationRevision by remember { mutableLongStateOf(0L) }
    val returnState = rememberHomeReturnState()

    // [新增] 监听全局回顶事件
    val scrollChannel = LocalHomeScrollChannel.current
    val latestHomeScrollCategory by rememberUpdatedState(currentCategory)
    val latestHomeScrollPopularSubCategory by rememberUpdatedState(popularSubCategory)

    val windowSizeClass = com.android.purebilibili.core.util.LocalWindowSizeClass.current
    // 顶部标签顺序和可见项交给设置页控制，展示数量按当前窗口宽度决定。
    // [Refactor] Hoist PagerState to be available for both Content and Header
    // 确保 pagerState 在所有作用域均可见，以便传给 HomeHeader
    val subscriptionRevision by com.android.purebilibili.core.plugin.feed.SubscriptionFeedStore.revision
        .collectAsStateWithLifecycle()
    val installedPlugins by com.android.purebilibili.core.plugin.PluginManager.pluginsFlow
        .collectAsStateWithLifecycle()
    val isSubscriptionPluginPersistedEnabled by remember(context) {
        com.android.purebilibili.core.plugin.PluginStore.isEnabledFlow(context, BuiltinPluginIds.SUBSCRIPTION_FEED)
    }.collectAsStateWithLifecycle(initialValue = false)
    val subscriptionFeedsEnabled = remember(
        subscriptionRevision,
        installedPlugins,
        isSubscriptionPluginPersistedEnabled,
        homeTopTabSettings,
    ) {
        com.android.purebilibili.core.plugin.feed.isSubscriptionPluginOrFeedEnabled(
            context = context,
            installedPlugins = installedPlugins,
            isPluginPersistedEnabled = isSubscriptionPluginPersistedEnabled,
        )
    }
    val topTabEntries = remember(homeTopTabSettings, subscriptionFeedsEnabled, windowSizeClass.widthSizeClass) {
        resolveHomeTopTabsForWindow(
            customOrderIds = homeTopTabSettings.orderIds,
            visibleIds = homeTopTabSettings.visibleIds,
            subscriptionsEnabled = subscriptionFeedsEnabled,
            widthClass = windowSizeClass.widthSizeClass,
        )
    }
    val resources = context.resources
    val localizedTopTabLabels = remember(topTabEntries, resources) {
        topTabEntries.map { entry ->
            when (entry) {
                is HomeTopTabEntry.Category -> resources.getString(resolveHomeCategoryLabelRes(entry.category))
                HomeTopTabEntry.Partition -> resolveHomeTopTabEntryLabel(entry)
                HomeTopTabEntry.Subscriptions -> resolveHomeTopTabEntryLabel(entry)
            }
        }
    }
    val topTabKeys = remember(topTabEntries) { topTabEntries.map(HomeTopTabEntry::id) }
    val initialPage = pendingMemoryRecovery?.let { saved ->
        topTabEntries.indexOfFirst { it.id == saved.category }.takeIf { it >= 0 }
    } ?: resolveHomeInitialTopTabPage(
        topTabEntries = topTabEntries,
        currentCategory = currentCategory,
        displayedTabIndex = displayedTabIndexFromState,
        displayedTabEntry = displayedTabEntryFromState
    )
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(initialPage = initialPage) { topTabEntries.size }
    LaunchedEffect(pendingMemoryRecovery?.id, topTabKeys) {
        val saved = pendingMemoryRecovery ?: return@LaunchedEffect
        val target = topTabEntries.indexOfFirst { it.id == saved.category }
        if (target < 0) viewModel.consumeMemoryRecovery(saved.id)
        else {
            viewModel.updateDisplayedTab(target, topTabEntries[target])
            pagerState.scrollToPage(target)
        }
    }
    // Only native MD3 opts into detail's pager timing; glass and Miuix keep their defaults.
    val nativeMd3TabMotion = com.android.purebilibili.core.theme.LocalAppUiStyle.current ==
        com.android.purebilibili.core.theme.AppUiStyle.MATERIAL3 &&
        !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val homeTabSelectionAnimationSpec = remember(nativeMd3TabMotion) {
        if (nativeMd3TabMotion) nativeMd3TopTabSelectionSpec<Float>() else null
    }
    val heroCarouselPointerActive = remember { mutableStateOf(false) }
    val onHeroCarouselGestureActiveChange = remember(heroCarouselPointerActive) {
        { active: Boolean -> heroCarouselPointerActive.value = active }
    }
    val shouldYieldHomePagerToHeroCarousel = remember(heroCarouselPointerActive) {
        { shouldYieldHomeTopPagerToHeroCarousel(heroCarouselPointerActive.value) }
    }
    val pagerCoordinator = rememberHomePagerCoordinator(
        pagerState = pagerState,
        topTabEntries = topTabEntries,
        currentCategory = currentCategory,
        initialPage = initialPage,
        displayedTabEntry = displayedTabEntryFromState,
    )
    val latestHomeTopTabEntries by rememberUpdatedState(topTabEntries)
    val latestHomeTopLevelActive by rememberUpdatedState(isTopLevelActive)
    val homeVisualWorkActive = rememberVisualWorkActive()
    val latestHomeReturnMotionAllowed by rememberUpdatedState(
        homeVisualWorkActive && LocalComponentMotionEnabled.current && !LocalSystemReduceMotion.current,
    )

    fun selectHomeTopTab(index: Int) {
        val selectedEntry = topTabEntries.getOrNull(index) ?: return
        if (selectedEntry != resolveHomeTopTabEntryOrNull(topTabEntries, pagerState.currentPage) ||
            pagerState.isScrollInProgress
        ) {
            // 点击或返回入口立即失效旧请求，不等待横向动画开始上报。
            homeNavigationRevision++
            headerScrollState.setOffsetImmediately(headerOffsetProvider())
        }
        viewModel.updateDisplayedTab(index, selectedEntry)
        pagerCoordinator.retainedEntry = selectedEntry
        pagerCoordinator.lastDrivenEntry = selectedEntry
        if (selectedEntry is HomeTopTabEntry.Category) {
            pagerCoordinator.lastDrivenCategory = selectedEntry.category
        }
        if (pagerState.currentPage != index ||
            (nativeMd3TabMotion && pagerState.isScrollInProgress)
        ) {
            pagerCoordinator.selectPage(index, homeTabSelectionAnimationSpec, coroutineScope)
        }
        if (selectedEntry is HomeTopTabEntry.Category) {
            viewModel.switchCategory(selectedEntry.category)
        }
    }

    fun currentHomeScrollRequestIdentity(): HomeScrollRequestIdentity {
        val entry = resolveHomeTopTabEntryOrNull(latestHomeTopTabEntries, pagerState.currentPage)
        return HomeScrollRequestIdentity(
            entry = entry,
            popularSubCategory = latestHomeScrollPopularSubCategory.takeIf {
                entry == HomeTopTabEntry.Category(HomeCategory.POPULAR)
            },
            navigationRevision = homeNavigationRevision,
        )
    }
    suspend fun performHomeScrollRequest(
        identity: HomeScrollRequestIdentity,
        request: HomeScrollRequest,
    ) {
        executeHomeScrollRequest(
            identity = identity,
            request = request,
            currentIdentityProvider = ::currentHomeScrollRequestIdentity,
            isTopLevelActiveProvider = { latestHomeTopLevelActive },
            pagerScrollingProvider = { pagerState.isScrollInProgress },
            returnMotionAllowedProvider = { latestHomeReturnMotionAllowed },
            isRefreshingProvider = { isRefreshing },
            fallbackCategoryProvider = { latestHomeScrollCategory },
            fallbackPopularSubCategoryProvider = { latestHomeScrollPopularSubCategory },
            headerScrollState = headerScrollState,
            headerSettleMotionSpec = headerSettleMotionSpec,
            gridStates = gridStates,
            popularGridStates = popularGridStates,
            viewModel = viewModel,
            onBumpLiveScrollToTop = { liveScrollToTopRequestId++ },
            onBumpBangumiScrollToTop = { bangumiScrollToTopRequestId++ },
            onBumpPartitionScrollToTop = { partitionScrollToTopRequestId++ },
            onBumpSubscriptionScrollToTop = { subscriptionScrollToTopRequestId++ },
        )
    }

    fun requestHomeScrollToTop() {
        if (pagerState.isScrollInProgress) return
        val identity = currentHomeScrollRequestIdentity()
        coroutineScope.launch { performHomeScrollRequest(identity, HomeScrollRequest.SCROLL_TO_TOP) }
    }
    HomeScrollChannelEffect(
        scrollChannel = scrollChannel,
        useRegularHomeGrid = useRegularHomeGrid,
        currentIdentityProvider = ::currentHomeScrollRequestIdentity,
        performRequest = ::performHomeScrollRequest,
    )
    TrackJankStateFlag(
        stateName = "home:pager_swipe",
        isActive = pagerState.isScrollInProgress
    )
    TrackPerformanceHomeInteraction(PerformanceHomeSignal.TOP_PAGER) {
        isTopLevelActive && pagerState.isScrollInProgress
    }
    TrackJankStateValue(
        stateName = "home:current_category",
        stateValue = currentCategory.name
    )

    HomePagerSyncEffects(
        coordinator = pagerCoordinator,
        currentCategory = currentCategory,
        displayedTabIndex = displayedTabIndexFromState,
        displayedTabEntry = displayedTabEntryFromState,
        isTopLevelActive = isTopLevelActive,
        animationSpec = homeTabSelectionAnimationSpec,
        onDisplayedTabChange = viewModel::updateDisplayedTab,
        onCategoryChange = viewModel::switchCategory,
    )

    HomeFeedReturnEffects(
        state = returnState,
        pagerCoordinator = pagerCoordinator,
        headerScrollState = headerScrollState,
        isTopLevelActive = isTopLevelActive,
        useRegularHomeGrid = useRegularHomeGrid,
        currentCategory = currentCategory,
        popularSubCategory = popularSubCategory,
        gridStates = gridStates,
        popularGridStates = popularGridStates,
    )

    //  [新增] JSON 插件过滤提示
    val snackbarHostState = remember { SnackbarHostState() }
    val bulletinController = com.android.purebilibili.core.ui.components.LocalAppBulletinController.current
    HomeFeedFeedbackEffects(
        viewModel = viewModel,
        bulletinController = bulletinController,
        context = context,
        snackbarHostState = snackbarHostState,
        onWatchLaterClick = onWatchLaterClick,
        currentCategory = currentCategory,
    )

    // [New] Broadcast Scroll Offset for Liquid Glass Effect & Parallax
    // Create the state here and provide it

    val videoCardTransitionBackgroundState = LocalVideoCardTransitionBackgroundState.current
    val returnGateRecovery = rememberHomeReturnGateRecovery(
        videoCardTransitionBackgroundState = videoCardTransitionBackgroundState,
        isTopLevelActive = isTopLevelActive,
        isReturningFromVideoDetail = isReturningFromVideoDetail,
        onVideoDetailReturnAnimationConsumed = onVideoDetailReturnAnimationConsumed,
        onRecoverStaleTransitionGate = onRecoverStaleTransitionGate,
    )
    val deferHomeHeavyWork = returnGateRecovery.deferHomeHeavyWork
    val videoCardReturnGestureInProgress = returnGateRecovery.videoCardReturnGestureInProgress
    val recoverHomeInteractionGates = returnGateRecovery.recoverHomeInteractionGates
    val pullRecoveryNestedScroll = returnGateRecovery.pullRecoveryNestedScroll
    // 普通返回也先绘制保留列表。落位后再收取新列表和恢复封面请求；
    // 玻璃、MD3、Miuix 共用这个许可，滚动位置和实际曝光继续独立维护。
    val activeFeedCategory = if (isTopLevelActive && pageOnScreen) {
        (topTabEntries.getOrNull(pagerState.currentPage) as? HomeTopTabEntry.Category)?.category
    } else null
    LaunchedEffect(viewModel, activeFeedCategory) {
        activeFeedCategory?.let(viewModel::activateHomeFeed)
    }
    val homeNavigationReady = isTopLevelActive && LocalAppNavigationEntranceReady.current.value
    val homeFeedUpdatesAllowed = homeNavigationReady &&
        !isReturningFromVideoDetail &&
        !deferHomeHeavyWork
    // Data may be needed to restore a pending scroll anchor. Only navigation freezes
    // displayed feed data; pager synchronization and anchor recovery gate work below.
    val homeFeedWorkAllowed = homeFeedUpdatesAllowed &&
        pagerCoordinator.hasSynced && returnState.pendingAnchor == null
    val settledRefreshEntry by remember(pagerCoordinator) {
        derivedStateOf {
            topTabEntries.getOrNull(pagerState.settledPage).takeUnless {
                pagerState.isScrollInProgress || pagerCoordinator.isSwitching || !pagerCoordinator.hasSynced
            }
        }
    }
    HomeForegroundAutoRefreshEffect(
        viewModel = viewModel,
        isTopLevelActive = isTopLevelActive,
        pageOnScreen = pageOnScreen,
        homeFeedWorkAllowed = homeFeedWorkAllowed,
        isReturningFromVideoDetail = isReturningFromVideoDetail,
        videoCardReturnGestureInProgress = videoCardReturnGestureInProgress,
        settledRefreshEntry = { settledRefreshEntry },
        displayedTabEntryFromState = { displayedTabEntryFromState },
        currentCategory = currentCategory,
        popularSubCategory = popularSubCategory,
    )

    val foregroundSettling by com.android.purebilibili.core.lifecycle.ForegroundSettleBudget
        .isSettling
        .collectAsStateWithLifecycle()
    val homeCoverPreloadAllowed = homeFeedWorkAllowed && homeVisualWorkActive &&
        com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current
    var settledShowHomeUpAvatars by rememberSaveable {
        mutableStateOf(homeSettings.showHomeUpAvatars)
    }
    LaunchedEffect(
        homeSettings.showHomeUpAvatars,
        videoCardReturnGestureInProgress,
        isReturningFromVideoDetail,
        homeFeedWorkAllowed,
        useRegularHomeGrid,
    ) {
        // 首页作为预测返回的底层页重新进入活跃状态时，DataStore 可能正好补发新值。
        // 在手势/整卡落位期间改变作者行高度会让 sharedBounds 的目标边界跳动；先沿用
        // 首页上次稳定展示的值，落位完成后再应用，同时关闭头像时仍不保留横向头像槽。
        if (homeFeedWorkAllowed && !videoCardReturnGestureInProgress) {
            settledShowHomeUpAvatars = homeSettings.showHomeUpAvatars
        }
    }
    val dissolvingVideos by viewModel.dissolvingVideos.collectAsStateWithLifecycle()
    val followingMids by viewModel.followingMids.collectAsHomeFeedState(homeFeedUpdatesAllowed)
    val showOnlineCount by remember(context) {
        SettingsManager.getShowCardOnlineCount(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val homeFeedCardStyle by remember(context) {
        SettingsManager.getHomeFeedCardStyle(context)
    }.collectAsStateWithLifecycle(initialValue = com.android.purebilibili.core.store.HomeFeedCardStyle.DEFAULT,
            context = kotlin.coroutines.EmptyCoroutineContext)
    val topChromePolicy = rememberAppTopChromePolicy()
    val pullRefreshProfile = rememberAppPullRefreshProfile()
    val semanticVisualPolicy = rememberAppSemanticVisualPolicy()
    val pullRefreshMotionStyle = pullRefreshProfile.motionStyle
    val pullRefreshIndicatorStyle = pullRefreshProfile.indicatorStyle


    val refreshDeltaTipText = remember { mutableStateOf<String?>(null) }
    val easterEggDialogVisible = remember { mutableStateOf(false) }
    HomeRefreshFeedbackHost(
        viewModel = viewModel,
        snackbarHostState = snackbarHostState,
        currentCategory = currentCategory,
        isRefreshing = isRefreshing,
        homeFeedWorkAllowed = homeFeedWorkAllowed,
        useRegularHomeGrid = useRegularHomeGrid,
        gridStates = gridStates,
        easterEggEnabled = homeSettings.easterEggEnabled,
        refreshDeltaTipText = refreshDeltaTipText,
        easterEggDialogVisible = easterEggDialogVisible,
        bulletinController = bulletinController,
    )

    HomeOldContentRevealEffect(
        viewModel = viewModel,
        currentCategory = currentCategory,
        refreshNewItemsKey = refreshNewItemsKey,
        recommendOldContentAnchorBvid = recommendOldContentAnchorBvid,
        recommendOldContentRevealKey = recommendOldContentRevealKey,
        useRegularHomeGrid = useRegularHomeGrid,
        homeFeedWorkAllowed = homeFeedWorkAllowed,
        homeVisualWorkActive = homeVisualWorkActive,
        homeRefreshTipVisible = homeSettings.homeRefreshTipVisible,
        gridStates = gridStates,
    )

    //  [修复] 确保首页显示时 WindowInsets 配置正确，防止从视频页返回时布局跳动
    val view = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        // 保持边到边显示（与 VideoDetailScreen 一致）
        com.android.purebilibili.core.ui.AppWindowSystemUiController.ensureEdgeToEdge(window)
    }

    // 解构设置值（避免每次访问都触发重组）
    val effectiveHomeSettings = remember(homeSettings) {
        resolveEffectiveHomeSettings(
            homeSettings = homeSettings,
        )
    }
    val displayMode = homeSettings.displayMode
    val isBottomBarFloating = homeSettings.isBottomBarFloating
    val bottomBarLabelMode = homeSettings.bottomBarLabelMode
    val baseIsHeaderBlurEnabled = remember(homeSettings.headerBlurMode) {
        resolveHomeHeaderBlurEnabled(
            mode = homeSettings.headerBlurMode,
        )
    }
    val baseIsBottomBarBlurEnabled = homeSettings.isBottomBarBlurEnabled
    val baseCardAnimationEnabled = homeSettings.cardAnimationEnabled      //  卡片进场动画开关
    val baseCardTransitionEnabled = homeSettings.cardTransitionEnabled
    val baseIsDataSaverActive by remember(context) {
        com.android.purebilibili.core.store.DataSaverState.get(context).active
    }
    val homePerformanceConfig = remember(
        baseIsHeaderBlurEnabled,
        baseIsBottomBarBlurEnabled,
        homeSettings.homeTopGlassEnabled,
        homeSettings.homeSearchGlassEnabled,
        homeSettings.bottomDockGlassEnabled,
        baseCardAnimationEnabled,
        baseCardTransitionEnabled,
        baseIsDataSaverActive,
        homeSettings.androidNativeLiquidGlassEnabled,
        semanticVisualPolicy.supportsIndependentLiquidGlass
    ) {
        resolveHomePerformanceConfig(
            supportsIndependentLiquidGlass = semanticVisualPolicy.supportsIndependentLiquidGlass,
            headerBlurEnabled = baseIsHeaderBlurEnabled,
            bottomBarBlurEnabled = baseIsBottomBarBlurEnabled,
            topBarLiquidGlassEnabled = homeSettings.homeTopGlassEnabled,
            homeSearchLiquidGlassEnabled = homeSettings.homeSearchGlassEnabled,
            bottomBarLiquidGlassEnabled = homeSettings.bottomDockGlassEnabled,
            androidNativeLiquidGlassEnabled = homeSettings.androidNativeLiquidGlassEnabled,
            cardAnimationEnabled = baseCardAnimationEnabled,
            cardTransitionEnabled = baseCardTransitionEnabled,
            isDataSaverActive = baseIsDataSaverActive,
            smartVisualGuardEnabled = false
        )
    }
    val isHeaderBlurEnabled = homePerformanceConfig.headerBlurEnabled
    val isBottomBarBlurEnabled = homePerformanceConfig.bottomBarBlurEnabled
    // [统一门控] 系统「减弱动效」是所有界面动效的通用开关:开启时关闭卡片进场/消散等所有卡片动效,
    // 各功能面自身的开关(此处为卡片动画开关)仍各自独立。与设置页入场动画共用同一 reduce-motion 判定。
    val systemReduceMotion = rememberSystemReduceMotion()
    val onDissolveCompleteCallback = remember(viewModel) {
        { bvid: String ->
            viewModel.completeVideoDissolve(bvid)
            if (bvid in dissolvingNotInterestedBvids) {
                dissolvingNotInterestedBvids = dissolvingNotInterestedBvids - bvid
            }
        }
    }
    val onDismissVideoCallback = remember {
        { video: VideoItem ->
            if (pendingNotInterestedVideo == null) {
                targetVideoItemState.value = null
                pendingNotInterestedVideo = video
            }
        }
    }
    val pendingQuickFilterFeedbackState = remember {
        mutableStateOf<QuickContentFilterTarget?>(null)
    }
    var pendingQuickFilterFeedback by pendingQuickFilterFeedbackState
    val editingQuickFilterTargetState = remember {
        mutableStateOf<QuickContentFilterTarget?>(null)
    }
    val confirmNotInterested: (VideoItem, RecommendationFeedbackReason) -> Unit = { video, reason ->
        pendingNotInterestedVideo = null
        val dissolveEnabled = homeSettings.cardRemovalDissolveMode != CardRemovalDissolveMode.OFF &&
            !systemReduceMotion && isThanosEffectSupported(context)
        if (dissolveEnabled) {
            dissolvingNotInterestedBvids = dissolvingNotInterestedBvids + video.bvid
            coroutineScope.launch {
                // A lazy card can leave composition before mounting its particle effect.
                delay(6_000L)
                if (video.bvid in dissolvingNotInterestedBvids) {
                    onDissolveCompleteCallback(video.bvid)
                }
            }
        }
        viewModel.markNotInterested(
            video = video,
            reason = reason,
            dissolveAnimationEnabled = dissolveEnabled,
        )
    }
    val cardAnimationEnabled = homePerformanceConfig.cardAnimationEnabled && !systemReduceMotion
    // 过渡由用户设置控制；系统“减弱动效”开启时统一关闭。
    val cardTransitionEnabled = homePerformanceConfig.cardTransitionEnabled && !systemReduceMotion
    val homeLiquidGlassTuning = remember(
        homeSettings.liquidGlassProgress,
        homeSettings.liquidGlassAdvancedSettings,
        homeSettings.liquidGlassReadabilityMode,
    ) {
        resolveLiquidGlassTuning(
            progress = homeSettings.liquidGlassProgress,
            advancedSettings = homeSettings.liquidGlassAdvancedSettings,
            readabilityMode = homeSettings.liquidGlassReadabilityMode,
        )
    }
    val isLiquidGlassEnabled = homePerformanceConfig.isAnyLiquidGlassEnabled
    val appThemeConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    val homeChromeBlurEnabled = isLiquidGlassEnabled || isHeaderBlurEnabled ||
        isBottomBarBlurEnabled || appThemeConfig.progressiveTopBlurEnabled
    // 渐进模糊没有有效半径、系统不支持或被预算关闭时，不单独录制整个 feed。
    // 纯色渐隐无需独立的背景源。
    val progressiveTopBlurNeedsBackdrop =
        com.android.purebilibili.feature.home.components.shouldUseBiliPaiProgressiveTopBlur(
            enabled = appThemeConfig.progressiveTopBlurEnabled && !isHeaderBlurEnabled,
            hasBackdrop = true,
            blurRadiusDp = homeLiquidGlassTuning.progressiveBlurRadius,
        ) && !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    val shouldCaptureHomeChromeBackdrop = isLiquidGlassEnabled || isHeaderBlurEnabled ||
        isBottomBarBlurEnabled || progressiveTopBlurNeedsBackdrop
    val appUiStyle = com.android.purebilibili.core.theme.LocalAppUiStyle.current
    val isDataSaverActive = homePerformanceConfig.isDataSaverActive
    val preloadAheadCount = homePerformanceConfig.preloadAheadCount
    val homeWallpaperSelection = com.android.purebilibili.core.ui.wallpaper.LocalHomeWallpaperSelection.current
    val configuredHomeWallpaperUri = homeWallpaperSelection.uri
    val splashWallpaperUri by remember(context) {
        SettingsManager.getSplashWallpaperUri(context)
    }.collectAsStateWithLifecycle(initialValue = ""
        )
    val homeWallpaperUri = remember(configuredHomeWallpaperUri, splashWallpaperUri) {
        resolveHomeWallpaperUri(
            homeWallpaperUri = configuredHomeWallpaperUri,
            splashWallpaperUri = splashWallpaperUri
        )
    }
    val homeWallpaperIsStatic = com.android.purebilibili.core.ui.wallpaper.rememberIsStaticWallpaper(homeWallpaperUri)
    var homeWallpaperViewport by remember { mutableStateOf(IntSize.Zero) }
    val homeWallpaperCoordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val homeWallpaperCoordinatesProvider = remember { { homeWallpaperCoordinates.value } }
    val wallpaperPalette = com.android.purebilibili.feature.home.components.cards.LocalWallpaperPalette.current

    val appNavigationSettings =
        com.android.purebilibili.feature.settings.rememberSettingsNavigationConfiguration()
    // 将字符串 ID 转换为 BottomNavItem 枚举
    val visibleBottomBarItems = remember(appNavigationSettings.orderedVisibleTabIds) {
        appNavigationSettings.orderedVisibleTabIds.mapNotNull { id ->
            try { BottomNavItem.valueOf(id) } catch (e: Exception) { null }
        }
    }
    val bottomBarItemColors = appNavigationSettings.bottomBarItemColors


    //  📐 [平板适配] 根据屏幕尺寸和展示模式动态设置网格列数
    // 故事卡片(1)和沉浸模式(2)需要单列全宽，网格(0)使用双列
    val appWindowAdaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
    val deviceUiProfile = remember(windowSizeClass.widthSizeClass, appWindowAdaptiveInfo.posture) {
        resolveDeviceUiProfile(
            widthSizeClass = windowSizeClass.widthSizeClass,
            foldPosture = appWindowAdaptiveInfo.posture,
        )
    }
    val cardMotionTier = resolveEffectiveMotionTier(
        baseTier = deviceUiProfile.motionTier,
        animationEnabled = cardAnimationEnabled
    )
    val sharedTransitionDurationMillis =
        com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionDurationMillis(
            com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings.current,
            com.android.purebilibili.core.ui.transition.LocalVideoTransitionAdaptiveInfo.current,
        )
    val returnAnimationSuppressionDurationMs = resolveReturnAnimationSuppressionDurationMs(
        isTabletLayout = windowSizeClass.isTablet,
        cardAnimationEnabled = cardAnimationEnabled,
        cardTransitionEnabled = cardTransitionEnabled,
        sharedTransitionDurationMillis = sharedTransitionDurationMillis,
    )
    HomeVideoReturnEffects(
        state = returnState,
        pageOnScreen = pageOnScreen,
        isReturningFromVideoDetail = isReturningFromVideoDetail,
        returnAnimationSuppressionDurationMs = returnAnimationSuppressionDurationMs,
        cardTransitionEnabled = cardTransitionEnabled,
        isQuickReturningFromVideoDetail = isQuickReturningFromVideoDetail,
        isTabletLayout = windowSizeClass.isTablet,
        cardAnimationEnabled = cardAnimationEnabled,
        onReturnAnimationConsumed = onVideoDetailReturnAnimationConsumed,
    )

    // 列表面板按实际宽度排卡片；窗口分档仍用于决定视频是否可在右侧打开。
    val feedWidth = availableFeedWidth ?: windowSizeClass.widthDp
    val contentWidth = if (windowSizeClass.isExpandedScreen) {
        minOf(feedWidth, resolveHomeFeedMaxContentWidth())
    } else {
        feedWidth
    }

    // 是否为单列模式 (Story or Cinematic)
    val isSingleColumnMode = displayMode == 1

    val gridColumns = remember(
        contentWidth,
        displayMode,
        homeSettings.effectiveGridColumnCountForWindow(windowSizeClass),
        homeSettings.effectiveGridColumnCountCompact,
        homeSettings.homeFeedCardWidthPreset,
        windowSizeClass.widthSizeClass
    ) {
        resolveHomeFeedGridColumns(
            contentWidthDp = contentWidth.value.toInt(),
            displayMode = displayMode,
            // 窄屏（折叠屏外屏/手机竖屏）与宽屏（内屏/平板）各自独立的固定列数记忆
            fixedColumnCount = resolveHomeFeedStoredColumnCount(
                widthSizeClass = windowSizeClass.widthSizeClass,
                compactColumnCount = homeSettings.effectiveGridColumnCountCompact,
                defaultColumnCount = homeSettings.effectiveGridColumnCountForWindow(windowSizeClass),
            ),
            cardWidthPreset = homeSettings.homeFeedCardWidthPreset,
            widthSizeClass = windowSizeClass.widthSizeClass
        )
    }
    val gridColumnPreference = rememberFeedGridColumnPreference(
        settings = homeSettings,
        widthSizeClass = windowSizeClass.widthSizeClass,
        defaultColumns = gridColumns,
        customizationApplies = !isSingleColumnMode,
        bounds = if (isSingleColumnMode) 1..2 else resolveHomeFeedPinchColumnBounds(
            windowSizeClass.widthSizeClass, contentWidth.value.toInt(),
        ),
    )
    var isPinchPillVisible by remember { mutableStateOf(false) }
    var pinchPillDismissJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val effectiveGridColumns = resolveHomeFeedPaneColumns(
        requestedColumns = gridColumnPreference.columns,
        paneWidthDp = availableFeedWidth?.value?.toInt(),
        displayMode = displayMode,
        cardWidthPreset = homeSettings.homeFeedCardWidthPreset,
    )
    LaunchedEffect(effectiveGridColumns) {
        viewModel.updateFeedGridColumns(effectiveGridColumns)
    }
    val haptic = com.android.purebilibili.core.ui.rememberAppHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.ADJUSTMENT)


    val nativeMiuixFeed = com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()
    val density = LocalDensity.current


    val tabletUseSidebar = appNavigationSettings.tabletUseSidebar

    val foldPosture = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current.posture
    val useSideNavigation = com.android.purebilibili.core.util.shouldUseSidebarNavigationForLayout(
        windowSizeClass = windowSizeClass,
        tabletUseSidebar = tabletUseSidebar,
        foldPosture = foldPosture,
        dockPlacement = com.android.purebilibili.core.util.resolveDockPlacementForLayout(
            windowSizeClass = windowSizeClass,
            foldPosture = foldPosture,
            requestedPlacement = appNavigationSettings.phoneDockPlacement,
        ),
    )
    val canUseHomeDrawerContainer = com.android.purebilibili.core.util.shouldEnableHomeDrawer(
        useSideNavigation = useSideNavigation
    )
    val isHomeAvatarDrawerEnabled = homeSettings.homeAvatarDrawerEnabled && canUseHomeDrawerContainer
    val isHomeDrawerEnabled = (homeSettings.homeAvatarDrawerEnabled || homeSettings.homeTopTabSwipeDrawerEnabled) &&
        canUseHomeDrawerContainer

    //  📱 [切换导航模式] 处理函数
    val onToggleNavigationMode: () -> Unit = {
        coroutineScope.launch {
            SettingsManager.setTabletUseSidebar(context, !tabletUseSidebar)
        }
    }

    //  [修复] 恢复状态栏样式：确保从视频详情页返回后状态栏正确
    // 当使用滑动动画时，Theme.kt 的 SideEffect 可能不会重新执行
    val wallpaperBackdropState = rememberHomeWallpaperBackdropState(
        context = context,
        homeUiSkinDecoration = homeUiSkinDecoration,
        uiSkinState = uiSkinState,
        homeWallpaperUri = homeWallpaperUri,
        homeWallpaperIsStatic = homeWallpaperIsStatic,
        homeWallpaperSelection = homeWallpaperSelection,
        homeWallpaperViewport = homeWallpaperViewport,
        wallpaperPalette = wallpaperPalette,
        homeSettings = homeSettings,
        isDataSaverActive = isDataSaverActive,
        isTablet = windowSizeClass.isTablet,
        currentCategory = currentCategory,
        isTopLevelActive = isTopLevelActive,
        homeVisualWorkActive = homeVisualWorkActive,
    )
    val backgroundColor = wallpaperBackdropState.backgroundColor
    val isLightBackground = wallpaperBackdropState.isLightBackground
    val useDarkStatusBarIcons = wallpaperBackdropState.useDarkStatusBarIcons
    val homeWallpaperBackdropAppearance = wallpaperBackdropState.homeWallpaperBackdropAppearance
    val rootOwnsMovingWallpaper = wallpaperBackdropState.rootOwnsMovingWallpaper
    val globalWallpaperBackdrop = wallpaperBackdropState.globalWallpaperBackdrop
    val usesLocalWallpaperCardBacking = wallpaperBackdropState.usesLocalWallpaperCardBacking
    val wallpaperTransform = wallpaperBackdropState.wallpaperTransform
    val localCardWallpaperPalette = wallpaperBackdropState.localCardWallpaperPalette
    val homeWallpaperBackdropSource = wallpaperBackdropState.homeWallpaperBackdropSource
    val readyHomeWallpaperBackdrop = wallpaperBackdropState.readyHomeWallpaperBackdrop

    val hideGlobalStatusBar = com.android.purebilibili.core.ui.LocalHideGlobalStatusBar.current
    HomeSystemBarsEffect(
        view = view,
        context = context,
        isTopLevelActive = isTopLevelActive,
        useDarkStatusBarIcons = useDarkStatusBarIcons,
        isLightBackground = isLightBackground,
        hideGlobalStatusBar = hideGlobalStatusBar,
    )

    //  [修复] 动态计算内容顶部边距，防止被头部遮挡
    // 首页在沉浸播放页下仍保留状态栏占位，返回时顶栏、列表和卡片落点不随可见性跳动；
    // 开启全局隐藏状态栏时仅避让挖孔安全区，避免顶部残留空白。
    val statusBarHeight = if (hideGlobalStatusBar) {
        WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()
    } else {
        WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    }
    val homeStartupElapsedAt = remember { SystemClock.elapsedRealtime() }

    //  当前选中的导航项
    var currentNavItem by remember { mutableStateOf(BottomNavItem.HOME) }

    // 统一导航点击逻辑（底栏/侧栏复用）
    val handleNavItemClick: (BottomNavItem) -> Unit = { item ->
        currentNavItem = item
        when (item) {
            BottomNavItem.HOME -> {
                val identity = currentHomeScrollRequestIdentity()
                coroutineScope.launch {
                    performHomeScrollRequest(identity, HomeScrollRequest.SCROLL_TO_TOP_OR_REFRESH)
                }
            }
            BottomNavItem.DYNAMIC -> onDynamicClick()
            BottomNavItem.HISTORY -> onHistoryClick()
            BottomNavItem.LISTEN_VIDEO -> Unit
            BottomNavItem.PROFILE -> onProfileClick()
            BottomNavItem.FAVORITE -> onFavoriteClick()
            BottomNavItem.FAVORITE_SUBSCRIBED -> onFavoriteClick()
            BottomNavItem.SUBSCRIPTIONS -> Unit
            BottomNavItem.LIVE -> onLiveListClick()
            BottomNavItem.WATCHLATER -> onWatchLaterClick()
            BottomNavItem.STORY -> onStoryClick()
            BottomNavItem.SETTINGS -> onSettingsClick()
            BottomNavItem.PLUGINS -> onPluginsClick()
        }
    }

    val bottomBarVisibilityMode = appNavigationSettings.bottomBarVisibilityMode

    //  [Refactor] 使用全局 CompositionLocal 控制底栏可见性
    val setBottomBarVisible = LocalSetBottomBarVisible.current
    val isGlobalBottomBarVisible = LocalBottomBarVisible.current
    // 兼容代码：为了最小化改动，将 bottomBarVisible 指向全局状态
    // 注意：这里的 bottomBarVisible 现在是只读的，修改必须通过 setBottomBarVisible
    val bottomBarVisible = isGlobalBottomBarVisible
    // App Shell keeps this stable while the bottom bar animates out, so the feed
    // content padding does not shift during tab/detail navigation.
    val homeListBottomPadding = LocalBottomBarContentPadding.current

    HomeBottomBarScrollEffect(
        currentCategory = currentCategory,
        popularSubCategory = popularSubCategory,
        bottomBarVisibilityMode = bottomBarVisibilityMode,
        useSideNavigation = useSideNavigation,
        homeFeedWorkAllowed = homeFeedWorkAllowed,
        useRegularHomeGrid = useRegularHomeGrid,
        setBottomBarVisible = setBottomBarVisible,
        gridStates = gridStates,
        popularGridStates = popularGridStates,
        returnState = returnState,
    )

    // [New] State for side drawer
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var bottomBarVisibleBeforeDrawer by remember { mutableStateOf<Boolean?>(null) }
    var drawerOpenRequested by remember { mutableStateOf(false) }

    // 抽屉打开时隐藏全局底栏，避免覆盖侧边栏底部内容
    val isDrawerStateOpenOrOpening = shouldEnableHomeDrawerGestures(
        currentValue = drawerState.currentValue,
        targetValue = drawerState.targetValue,
    )
    val shouldKeepDrawerBottomBarHidden = drawerOpenRequested || isDrawerStateOpenOrOpening
    LaunchedEffect(drawerState.currentValue, drawerState.targetValue) {
        if (drawerState.currentValue == DrawerValue.Closed && drawerState.targetValue == DrawerValue.Closed) {
            drawerOpenRequested = false
        }
    }
    LaunchedEffect(shouldKeepDrawerBottomBarHidden, isGlobalBottomBarVisible, useSideNavigation) {
        if (useSideNavigation) {
            drawerOpenRequested = false
            return@LaunchedEffect
        }

        if (shouldKeepDrawerBottomBarHidden) {
            if (bottomBarVisibleBeforeDrawer == null) {
                bottomBarVisibleBeforeDrawer = isGlobalBottomBarVisible
            }
            if (isGlobalBottomBarVisible) {
                setBottomBarVisible(false)
            }
        } else {
            bottomBarVisibleBeforeDrawer?.let { previousVisible ->
                setBottomBarVisible(previousVisible)
            }
            bottomBarVisibleBeforeDrawer = null
        }
    }
    val openHomeDrawer: () -> Unit = {
        if (!useSideNavigation) {
            drawerOpenRequested = true
            if (bottomBarVisibleBeforeDrawer == null) {
                bottomBarVisibleBeforeDrawer = isGlobalBottomBarVisible
            }
            if (isGlobalBottomBarVisible) {
                setBottomBarVisible(false)
            }
        }
        coroutineScope.launch { drawerState.open() }
    }

    // 选中槽位以 Pager 当前页为准，分区页不写入 currentCategory 也能保持高亮正确。
    val displayedTabIndex by remember(pagerState, topTabEntries) {
        derivedStateOf {
            pagerState.currentPage.coerceIn(0, (topTabEntries.size - 1).coerceAtLeast(0))
        }
    }

    //  根据滚动距离动态调整 BottomBar 可见性
    //  逻辑优化：使用 nestedScrollConnection 监听滚动
    val topChromeMetrics = rememberHomeTopChromeMetricsState(
        isBottomBarFloating = isBottomBarFloating,
        isHeaderBlurEnabled = isHeaderBlurEnabled,
        homePerformanceConfig = homePerformanceConfig,
        progressiveTopBlurEnabled = appThemeConfig.progressiveTopBlurEnabled,
        topChromePolicy = topChromePolicy,
        homeSettings = homeSettings,
        effectiveHomeSettings = effectiveHomeSettings,
        appUiStyle = appUiStyle,
        statusBarHeight = statusBarHeight,
        density = density,
        headerScrollState = headerScrollState,
        headerOffsetProvider = headerOffsetProvider,
        pendingMemoryRecovery = pendingMemoryRecovery,
    )
    var isHeaderVisible by topChromeMetrics.isHeaderVisibleState
    val topTabStyle = topChromeMetrics.topTabStyle
    val topChromeMaterialMode = topChromeMetrics.topChromeMaterialMode
    val homeTopPresetStyle = topChromeMetrics.homeTopPresetStyle
    val searchBarHeightDp = topChromeMetrics.searchBarHeightDp
    val searchToTabsSpacingDp = topChromeMetrics.searchToTabsSpacingDp
    val tabRowHeightDp = topChromeMetrics.tabRowHeightDp
    val floatingDockLift = topChromeMetrics.floatingDockLift
    val listTopPadding = topChromeMetrics.listTopPadding
    val searchCollapseDistancePx = topChromeMetrics.searchCollapseDistancePx
    val headerCollapseMode = topChromeMetrics.headerCollapseMode
    val homeBarHideType = topChromeMetrics.homeBarHideType
    val collapseSearchOnScroll = topChromeMetrics.collapseSearchOnScroll
    val collapseTabsOnScroll = topChromeMetrics.collapseTabsOnScroll
    val isAnyHeaderCollapseEnabled = topChromeMetrics.isAnyHeaderCollapseEnabled
    val headerAutoCollapseDistancePx = topChromeMetrics.headerAutoCollapseDistancePx
    val embeddedPageTopPadding = topChromeMetrics.embeddedPageTopPadding

    // [Feature] Bottom Bar Auto-Hide (based on scroll hide mode)
    val isBottomBarAutoHideEnabled = bottomBarVisibilityMode == SettingsManager.BottomBarVisibilityMode.SCROLL_HIDE
    val bottomBarVisibleState = LocalSetBottomBarVisible.current

    // [Feature] Global Scroll Offset for Liquid Glass
    val activeGridState = if (currentCategory == HomeCategory.POPULAR) {
        popularGridStates[popularSubCategory]
    } else {
        gridStates[currentCategory]
    }

    // 刷新会话（下拉中、请求中、回弹中）由各页面上报，顶栏滚动连接据此不反向收起。
    // 每页注册自己的读取器；邻页预加载、刷新完成或销毁不覆盖当前页。
    val homeRefreshInteractionProviders = remember {
        mutableStateMapOf<HomeTopTabEntry, () -> Boolean>()
    }
    var subscriptionRefreshInteractionActive by remember { mutableStateOf(false) }
    val homeRefreshInteractionActive = {
        val entry = resolveHomeTopTabEntryOrNull(topTabEntries, pagerState.currentPage)
        if (entry == HomeTopTabEntry.Subscriptions) {
            subscriptionRefreshInteractionActive
        } else {
            homeRefreshInteractionProviders[entry]?.invoke() == true
        }
    }
    TrackPerformanceHomeInteraction(PerformanceHomeSignal.FEED_REFRESH) {
        isTopLevelActive && homeRefreshInteractionActive()
    }

    val partitionListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val nestedScrollConnection = rememberHomeHeaderScrollConnection(
        configuration = HomeHeaderScrollConfiguration(
            collapseEnabled = isAnyHeaderCollapseEnabled,
            collapseDistancePx = headerAutoCollapseDistancePx,
            collapseTabs = collapseTabsOnScroll,
            bottomBarAutoHideEnabled = isBottomBarAutoHideEnabled,
            useSideNavigation = useSideNavigation,
            liquidGlassEnabled = isLiquidGlassEnabled,
            hideType = homeBarHideType,
            collapseMode = if (headerCollapseMode == HomeHeaderCollapseMode.SHOW_AT_TOP_ONLY) {
                CommonListHeaderCollapseMode.SHOW_AT_TOP_ONLY
            } else {
                CommonListHeaderCollapseMode.SHOW_ON_REVERSE_SCROLL
            },
        ),
        pagerState = pagerState,
        topTabEntries = topTabEntries,
        activeGridStateProvider = {
            val entry = resolveHomeTopTabEntryOrNull(topTabEntries, pagerState.currentPage)
            val category = (entry as? HomeTopTabEntry.Category)?.category
            when {
                category == null || shouldEmbedLivePageInHomeTopTab(category) ||
                    shouldEmbedBangumiPageInHomeTopTab(category) -> null
                category == HomeCategory.POPULAR -> popularGridStates[popularSubCategory]
                else -> gridStates[category]
            }
        },
        subscriptionListState = subscriptionListState,
        partitionListState = partitionListState,
        revealLocked = headerScrollState.revealLocked,
        refreshInteractionActiveProvider = homeRefreshInteractionActive,
        headerOffsetProvider = headerOffsetProvider,
        globalScrollOffset = globalScrollOffset,
        onHeaderOffsetChanged = { offsetPx, shouldAnimate ->
            if (shouldAnimate) {
                headerScrollState.animateTo(offsetPx, coroutineScope, headerSettleMotionSpec)
            } else {
                headerScrollState.setOffsetImmediately(offsetPx)
            }
        },
        onTabsCollapsedChanged = { headerScrollState.tabsCollapsed = it },
        onBottomBarVisibleChanged = bottomBarVisibleState,
    )
    val latestHomePopularSubCategory by rememberUpdatedState(popularSubCategory)
    LaunchedEffect(pagerState) {
        snapshotFlow {
            Triple(
                resolveHomeTopTabEntryOrNull(latestHomeTopTabEntries, pagerState.currentPage),
                pagerState.isScrollInProgress,
                latestHomeTopLevelActive,
            ) to latestHomePopularSubCategory
        }
            .distinctUntilChanged()
            .collect {
                homeNavigationRevision++
                // 切页、切热门子分类或离开首页都使旧回顶请求失效，并停在当前高度。
                headerScrollState.setOffsetImmediately(headerOffsetProvider())
            }
    }
    val prewarmStartupVideo: suspend (VideoItem) -> Unit = remember(viewModel) {
        viewModel::prewarmFirstVisibleVideo
    }
    val videoClickHandlers = rememberHomeVideoClickHandlers(
        viewModel = viewModel,
        feedNavigation = feedNavigation,
        returnState = returnState,
        headerScrollState = headerScrollState,
        currentCategory = currentCategory,
        popularSubCategory = popularSubCategory,
        gridStates = gridStates,
        popularGridStates = popularGridStates,
        companionPaneEnabled = companionPaneEnabled,
        windowSizeClass = windowSizeClass,
        appWindowAdaptiveInfo = appWindowAdaptiveInfo,
        onCompanionVideoClick = onCompanionVideoClick,
    )
    val wrappedOnVideoClick = videoClickHandlers.wrappedOnVideoClick
    val onTodayWatchVideoClick = videoClickHandlers.onTodayWatchVideoClick

    HomeTodayWatchStartupEffect(
        viewModel = viewModel,
        currentCategory = currentCategory,
        homeFeedWorkAllowed = homeFeedWorkAllowed,
        useRegularHomeGrid = useRegularHomeGrid,
        gridStates = gridStates,
        homeStartupElapsedAt = homeStartupElapsedAt,
        onResetHeader = { headerScrollState.setOffsetImmediately(0f) },
        onScrollReset = { globalScrollOffset.floatValue = 0f },
    )

    //  Scaffold 内容封装 (用于 Panel 左右布局复用)
    // 过渡动画关闭时时钟恒为 IDLE，景深 effect 只是空转的 draw 包装：整层摘掉。
    val cardTransitionGatesHomeDepth = LocalSharedTransitionEnabled.current
    val homeFeedOwnsVideoCardSnapshot = cardTransitionGatesHomeDepth &&
        shouldHomeFeedOwnVideoCardTransitionSnapshot(
            sourceRoute = videoCardTransitionBackgroundState.sourceRouteProvider(),
            hasSnapshotHandle = videoCardTransitionBackgroundState.snapshotHandle != null,
        )
    val homeFeedSnapshotModifier = resolveHomeFeedSnapshotModifier(
        homeFeedOwnsVideoCardSnapshot = homeFeedOwnsVideoCardSnapshot,
        videoCardTransitionBackgroundState = videoCardTransitionBackgroundState,
        reuseJustRecordedSourceForHandoff =
            (homeWallpaperUri.isBlank() || homeWallpaperIsStatic) &&
                !(homeSettings.homeHeroCarouselEnabled && homeSettings.homeHeroCarouselAutoplayEnabled),
    )
    val videoCardClock = LocalVideoCardTransitionClock.current
    val videoCardSettleState = videoCardClock?.settleState
    val homeHeaderChromeVisible = !subscriptionArticleOpen && (
        homeFeedOwnsVideoCardSnapshot ||
            shouldShowHomeOverlayChromeDuringVideoCardTransition(
                exposure = resolveVideoCardTransitionExposure(
                    phase = videoCardClock?.phase ?: VideoCardTransitionBackgroundPhase.IDLE,
                    predictiveBackInProgress =
                        videoCardSettleState == VideoCardTransitionSettleState.InteractiveSeek,
                    gestureRestoreInProgress =
                        videoCardSettleState == VideoCardTransitionSettleState.CancelRestore ||
                            videoCardClock?.gestureRestoreInProgress == true,
                ),
            )
        )
    val appearHomeHeaderFromHidden = homeHeaderChromeVisible && (
        videoCardSettleState == VideoCardTransitionSettleState.InteractiveSeek ||
            videoCardClock?.phase == VideoCardTransitionBackgroundPhase.RETURNING
        )
    val homeHeaderVisibilityState = remember(isHomeDrawerEnabled) {
        MutableTransitionState(!appearHomeHeaderFromHidden)
    }
    homeHeaderVisibilityState.targetState = homeHeaderChromeVisible

    val headerMounted = homeHeaderVisibilityState.currentState || homeHeaderVisibilityState.targetState ||
        !homeHeaderVisibilityState.isIdle
    val linkedTopBlur = remember(effectiveHomeSettings, topChromePolicy.tabPresentation) {
        resolveHomeTopLinkedBottomBarAppearance(effectiveHomeSettings, topChromePolicy.tabPresentation).blurEnabled
    }
    val headerNeedsBackdrop = headerMounted && (
        homePerformanceConfig.topBarLiquidGlassEnabled || homePerformanceConfig.homeSearchLiquidGlassEnabled ||
            isHeaderBlurEnabled || linkedTopBlur || progressiveTopBlurNeedsBackdrop
        )
    val drawerMounted = isHomeDrawerEnabled && shouldKeepDrawerBottomBarHidden
    val previewNeedsBackdrop = targetVideoItemState.value != null && homeChromeBlurEnabled &&
        shouldAllowRenderEffectBackedHazeEffect(Build.VERSION.SDK_INT) &&
        !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    val homeFeedUnobscured = targetVideoItemState.value == null && pendingVideoShare.value == null &&
        downloadSelection.request == null &&
        !easterEggDialogVisible.value && !(isHomeDrawerEnabled && shouldKeepDrawerBottomBarHidden)

    StatusBarScrollToTopHandler(
        enabled = isTopLevelActive && pageOnScreen && homeFeedUnobscured,
        onScrollToTop = ::requestHomeScrollToTop,
    )

    val chromeBackdropAndRefresh = rememberHomeChromeBackdropAndRefreshState(
        viewModel = viewModel,
        refreshDeltaTipText = refreshDeltaTipText,
        isTopLevelActive = isTopLevelActive,
        pageOnScreen = pageOnScreen,
        homeFeedUnobscured = homeFeedUnobscured,
        rootOwnsMovingWallpaper = rootOwnsMovingWallpaper,
        dockRequestsBackdrop = dockFeed?.dockRequestsBackdrop == true,
        dockRequestsHaze = dockFeed?.dockRequestsHaze == true,
        isPinchPillVisible = isPinchPillVisible,
        shouldCaptureHomeChromeBackdrop = shouldCaptureHomeChromeBackdrop,
        headerNeedsBackdrop = headerNeedsBackdrop,
        drawerMounted = drawerMounted,
        isLiquidGlassEnabled = isLiquidGlassEnabled,
        previewNeedsBackdrop = previewNeedsBackdrop,
        cardTransitionEnabled = cardTransitionEnabled,
        systemReduceMotion = systemReduceMotion,
        videoCardTransitionBackgroundState = videoCardTransitionBackgroundState,
        currentCategory = currentCategory,
        popularSubCategory = popularSubCategory,
        homeFeedUpdatesAllowed = homeFeedUpdatesAllowed,
        appUiStyle = appUiStyle,
        progressiveTopBlurEnabled = appThemeConfig.progressiveTopBlurEnabled,
        isHeaderBlurEnabled = isHeaderBlurEnabled,
        topChromeMaterialMode = topChromeMaterialMode,
        headerMounted = headerMounted,
        homeSettings = homeSettings,
        refreshNewItemsKey = refreshNewItemsKey,
        recommendOldContentRevealKey = recommendOldContentRevealKey,
        recommendOldContentAnchorBvid = recommendOldContentAnchorBvid,
        recommendOldContentStartIndex = recommendOldContentStartIndex,
        targetVideoItem = targetVideoItemState.value,
    )
    val refreshDeltaTipVisibility = chromeBackdropAndRefresh.refreshDeltaTipVisibility
    val sleepReminderBannerVisibleState = chromeBackdropAndRefresh.sleepReminderBannerVisibleState
    val sleepReminderBannerHeightPxState = chromeBackdropAndRefresh.sleepReminderBannerHeightPxState
    val sleepReminderNeedsBackdrop = chromeBackdropAndRefresh.sleepReminderNeedsBackdrop
    val refreshDeltaTipNeedsBackdrop = chromeBackdropAndRefresh.refreshDeltaTipNeedsBackdrop
    val pinchHudNeedsBackdrop = chromeBackdropAndRefresh.pinchHudNeedsBackdrop
    val refreshUndoNeedsBackdrop = chromeBackdropAndRefresh.refreshUndoNeedsBackdrop
    val homeMiuixBackdropSource = chromeBackdropAndRefresh.homeMiuixBackdropSource
    val readyHomeMiuixBackdrop = chromeBackdropAndRefresh.readyHomeMiuixBackdrop
    val hazeState = chromeBackdropAndRefresh.hazeState
    val headerUsesHomeHaze = chromeBackdropAndRefresh.headerUsesHomeHaze
    val recordHomeHaze = chromeBackdropAndRefresh.recordHomeHaze
    val readyHomeHaze = chromeBackdropAndRefresh.readyHomeHaze
    val refreshUndoVisible = chromeBackdropAndRefresh.refreshUndoVisible
    var refreshUndoDismissed by chromeBackdropAndRefresh.refreshUndoDismissedState
    val hasRefreshDivider = chromeBackdropAndRefresh.hasRefreshDivider
    var refreshLocatorDismissed by chromeBackdropAndRefresh.refreshLocatorDismissedState
    val refreshLocatorVisible = chromeBackdropAndRefresh.refreshLocatorVisible
    val refreshLocator = remember(refreshNewItemsKey) { HomeRefreshLocator() }
    PublishHomeDockFeed(
        dock = dockFeed,
        source = homeMiuixBackdropSource,
        backdropActive = shouldPublishHomeDockBackdropSource(
            isTopLevelActive = isTopLevelActive,
            pageOnScreen = pageOnScreen,
            homeFeedUnobscured = homeFeedUnobscured,
            rootOwnsMovingWallpaper = rootOwnsMovingWallpaper,
            recordHomeChromeBackdrop = chromeBackdropAndRefresh.recordHomeChromeBackdrop,
            sourceReady = homeMiuixBackdropSource?.isReady == true,
        ),
        hazeState = readyHomeHaze,
        hazeActive = shouldPublishHomeDockHaze(
            isTopLevelActive = isTopLevelActive,
            pageOnScreen = pageOnScreen,
            homeFeedUnobscured = homeFeedUnobscured,
            rootOwnsMovingWallpaper = rootOwnsMovingWallpaper,
            recordHomeHaze = recordHomeHaze,
            hazeReady = readyHomeHaze != null,
        ),
    )
    val videoPreviewPeekSession = chromeBackdropAndRefresh.videoPreviewPeekSession
    val scaffoldLayout: @Composable () -> Unit = {
        CompositionLocalProvider(
            LocalVideoPreviewPeekSession provides videoPreviewPeekSession,
        ) {
        // Composite header and feed before applying depth; separate blur layers form a seam.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(homeFeedSnapshotModifier)
                .videoPreviewPeekPointerBridge(
                    active = targetVideoItemState.value != null,
                    session = videoPreviewPeekSession,
                )
        ) {
        AppScaffold(
                // 顶栏在 Scaffold 外，其采样由首页提供。
                contentBackdropEnabled = false,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(nestedScrollConnection),
                containerColor = if (rootOwnsMovingWallpaper) Color.Transparent else AppSurfaceTokens.chromeBackground(),
                bottomBar = {
                   // BottomBar logic handled by parent
                },
                contentWindowInsets = WindowInsets(AppSpacingTokens.None)
            ) { padding ->
                   // [Refactor] Use Box to allow overlay and proper blur nesting
                   // [新增] Video Preview State (Long Press)

                    CompositionLocalProvider(
                        // Only the underlying feed is suspended. Foreground preview/share UI
                        // keeps the navigation owner's permission and existing material paths.
                        com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides (
                            com.android.purebilibili.core.ui.LocalVisualWorkAllowed.current &&
                                homeFeedUnobscured
                        ),
                        LocalHomeWallpaperBackdrop provides readyHomeWallpaperBackdrop,
                        LocalHomeWallpaperViewport provides homeWallpaperViewport,
                        LocalHomeWallpaperCoordinates provides homeWallpaperCoordinatesProvider.takeIf {
                            usesLocalWallpaperCardBacking
                        },
                        LocalHomeWallpaperBackdropReady provides (readyHomeWallpaperBackdrop != null),
                        LocalHomeWallpaperIsStatic provides (
                            homeWallpaperUri.isNotBlank() && homeWallpaperIsStatic
                        ),
                        com.android.purebilibili.feature.home.components.cards.LocalWallpaperPalette provides
                            (localCardWallpaperPalette ?: wallpaperPalette),
                    ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            // Header samples the untransformed feed; the enclosing snapshot
                            // then transforms their completed composition exactly once.
                            .then(homeMiuixBackdropSource?.modifier ?: Modifier)
                            // 首页使用 Pager + Lazy 子层，source 挂在外层容器更稳定。
                            .then(
                                if (readyHomeHaze != null) {
                                    Modifier.hazeSourceCompat(state = readyHomeHaze)
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                    if (!rootOwnsMovingWallpaper) {
                        HomeWallpaperBackdrop(
                            wallpaperUri = homeWallpaperUri,
                            playbackEnabled = isTopLevelActive && homeFeedUnobscured && homeVisualWorkActive,
                            appearance = homeWallpaperBackdropAppearance,
                            baseColor = AppSurfaceTokens.chromeBackground(),
                            isDataSaverActive = isDataSaverActive,
                            isStaticWallpaper = homeWallpaperIsStatic,
                            modifier = (if (usesLocalWallpaperCardBacking) {
                                Modifier
                                    .onSizeChanged { homeWallpaperViewport = it }
                                    .onPlaced { homeWallpaperCoordinates.value = it }
                            } else Modifier).then(homeWallpaperBackdropSource?.modifier ?: Modifier),
                        )
                    }
                    // [Fix] Re-enabled default overscroll for better feedback
                        val homeTopPagerSwipeEnabled =
                            shouldEnableHomeTopPagerUserScroll(
                                isTopLevelActive = isTopLevelActive,
                                hideTopTabs = effectiveHomeSettings.hideTopTabs
                            )
                        com.android.purebilibili.core.ui.adaptive.AppHingeSafeContent(
                            modifier = Modifier.responsiveContentWidth(maxWidth = contentWidth).fillMaxSize(),
                        ) {
                            val requestedGridColumns = effectiveGridColumns
                            val effectiveGridColumns = if (appWindowAdaptiveInfo.shouldAvoidHinge) {
                                com.android.purebilibili.core.ui.adaptive.resolveHingeSafeFeedColumns(
                                    requestedGridColumns, maxWidth.value,
                                    if (isSingleColumnMode) 280 else homeSettings.homeFeedCardWidthPreset.minCardWidthDp ?: 180,
                                )
                            } else requestedGridColumns
                            val homeFeedCardLayout = resolveHomeFeedCardLayout(
                                style = homeFeedCardStyle,
                                gridColumns = effectiveGridColumns,
                                widthSizeClass = windowSizeClass.widthSizeClass,
                                nativeMiuix = nativeMiuixFeed,
                            )
                            // 竖向 Dock 悬浮在视频流上方，网格沿用内容区的完整宽度。
                            val gridContentWidthDp = maxWidth.value - homeFeedCardLayout.outerPaddingDp * 2f
                            val gridGapsDp = homeFeedCardLayout.itemSpacingDp * (effectiveGridColumns - 1)
                            val cardWidthDp = ((gridContentWidthDp - gridGapsDp) / effectiveGridColumns)
                                .coerceAtLeast(0f)
                            val useLowQualityCover =
                                isDataSaverActive && homeSettings.lowQualityHomeCoverInDataSaver
                            val homeFeedCoverAspectRatio = homeFeedCardLayout.coverAspectRatio
                            val coverWidthDp = if (isSingleColumnMode) {
                                cardWidthDp - 2 * homeFeedCardLayout.storyCardHorizontalPaddingDp
                            } else {
                                cardWidthDp
                            }
                            val homeCoverRequestSpec = remember(
                                coverWidthDp, density.density, useLowQualityCover, homeFeedCoverAspectRatio,
                            ) {
                                resolveHomeCoverRequestSpec(
                                    cardWidthDp = coverWidthDp,
                                    density = density.density,
                                    useLowQualityCover = useLowQualityCover,
                                    coverAspectRatio = homeFeedCoverAspectRatio,
                                )
                            }
                            val pinchColumnBounds = resolveHomeFeedPinchColumnBounds(
                                widthSizeClass = windowSizeClass.widthSizeClass,
                                contentWidthDp = maxWidth.value.toInt(),
                                displayMode = displayMode,
                            )
                        RegisterHomeMemoryCapture {
                            val entry = topTabEntries.getOrNull(pagerState.settledPage) as? HomeTopTabEntry.Category
                            val category = entry?.category
                            if (category == null || !supportsHomeFeedMemoryRecovery(category)) null
                            else {
                                val subCategory = viewModel.uiState.value.popularSubCategory
                                val grid = if (category == HomeCategory.POPULAR) popularGridStates.getValue(subCategory)
                                    else gridStates.getValue(category)
                                viewModel.captureMemorySnapshot(
                                    category, subCategory, grid.captureMemoryAnchor(density, effectiveGridColumns),
                                    headerOffsetProvider() / density.density, headerScrollState.tabsCollapsed,
                                )
                            }
                        }
                        val benchmarkPagerSemantics = if (benchmarkNativePager == null) Modifier else Modifier.semantics {
                            testTagsAsResourceId = true
                            val settledPage = pagerState.settledPage
                            val entry = topTabEntries.getOrNull(settledPage)
                            if (!pagerState.isScrollInProgress && entry != null &&
                                displayedTabIndexFromState == settledPage && displayedTabEntryFromState == entry &&
                                (entry !is HomeTopTabEntry.Category || currentCategory == entry.category)
                            ) {
                                val engine = if (useNativeHomePager) "native" else "custom"
                                testTag = "home_pager_${engine}_${entry.id}"
                            }
                        }
                        val canOpenPagerDrawer = {
                            shouldAllowHomeFirstTabSwipeToOpenDrawer(
                                isSwipeDrawerEnabled = homeSettings.homeTopTabSwipeDrawerEnabled,
                                isHomeDrawerAvailable = isHomeDrawerEnabled,
                                isTopLevelActive = isTopLevelActive,
                                currentPage = pagerState.currentPage,
                                isDrawerClosed = drawerState.currentValue == DrawerValue.Closed &&
                                    drawerState.targetValue == DrawerValue.Closed,
                                isSubscriptionArticleOpen = subscriptionArticleOpen,
                            )
                        }
                        val openDrawerFromPager = {
                            val canOpen = canOpenPagerDrawer()
                            if (canOpen) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                openHomeDrawer()
                            }
                            canOpen
                        }
                        val drawerSwipeConfigured = homeSettings.homeTopTabSwipeDrawerEnabled &&
                            isHomeDrawerEnabled
                        val pagerGesture = if (useNativeHomePager) {
                            if (drawerSwipeConfigured && homeTopPagerSwipeEnabled) {
                                Modifier.homeNativePagerDrawerGesture(
                                    canStart = canOpenPagerDrawer,
                                    isAtStart = {
                                        pagerState.currentPage == 0 && !pagerState.canScrollBackward &&
                                            drawerState.targetValue == DrawerValue.Closed
                                    },
                                    shouldYield = shouldYieldHomePagerToHeroCarousel,
                                    onOpen = { openDrawerFromPager() },
                                )
                            } else Modifier
                        } else {
                            Modifier.verticalPriorityHorizontalPagerSwipe(
                                state = pagerState,
                                enabled = homeTopPagerSwipeEnabled,
                                horizontalLockSlopMultiplier = HOME_PAGER_HORIZONTAL_LOCK_SLOP_MULTIPLIER,
                                shouldYield = shouldYieldHomePagerToHeroCarousel,
                                onEdgeBackwardSwipe = openDrawerFromPager.takeIf { drawerSwipeConfigured },
                            )
                        }
                        HomeCategoryPager(
                            state = pagerState,
                            userScrollEnabled = useNativeHomePager && homeTopPagerSwipeEnabled,
                            useNativeGestures = useNativeHomePager,
                            modifier = Modifier.fillMaxSize().then(benchmarkPagerSemantics).then(pagerGesture),
                            key = { index -> resolveHomeTopTabEntryKey(topTabEntries, index) }
                        ) { page ->
                        val pageWork = resolveHomePagerPageWork(
                            visible = rememberHomePagerPageVisible(pagerState, page),
                            currentPage = pagerState.settledPage == page,
                            pagerScrolling = pagerState.isScrollInProgress,
                            updatesAllowed = homeFeedUpdatesAllowed,
                            workAllowed = homeFeedWorkAllowed,
                            visualWorkActive = homeVisualWorkActive,
                            unobscured = homeFeedUnobscured,
                        )
                        val pageExposed = rememberPagerBackdropExposed(pagerState, page)
                        val parentWork = com.android.purebilibili.core.ui.LocalVisualWorkAllowed.state
                        val pageEligible = rememberUpdatedState(pageWork.runActiveWork)
                        val activePageWork = remember(parentWork, pageEligible) {
                            derivedStateOf { parentWork.value && pageEligible.value }
                        }
                        CompositionLocalProvider(
                            // AppHorizontalPager owns scroll state. Home adds visibility and overlay gates.
                            com.android.purebilibili.core.ui.LocalVisualWorkAllowed provides activePageWork,
                            LocalProgressiveBackdropExposed provides
                                (LocalProgressiveBackdropExposed.current && pageExposed),
                            LocalChromeBackdropRecordingAllowed provides
                                (LocalChromeBackdropRecordingAllowed.current && pageExposed),
                        ) {
                        when (val entry = resolveHomeTopTabEntryOrNull(topTabEntries, page)) {
                            HomeTopTabEntry.Partition -> {
                                CompositionLocalProvider(
                                    LocalVideoCardSharedElementSourceRoute provides partitionVideoSourceRoute
                                ) {
                                    PartitionContent(
                                        contentPadding = PaddingValues(
                                            top = listTopPadding,
                                            bottom = homeListBottomPadding,
                                            start = AppSpacingTokens.Large,
                                            end = AppSpacingTokens.Large
                                        ),
                                        sideRailTopPaddingProvider = { embeddedPageTopPadding.value },
                                        rightGlassRailBottomPadding = if (isBottomBarFloating) {
                                            WindowInsets.navigationBars
                                                .asPaddingValues().calculateBottomPadding() + AppSpacingTokens.Small
                                        } else homeListBottomPadding,
                                        onVideoClick = { video ->
                                            viewModel.onHomeStartupVideoSelected(video.bvid, video.cid, video.episodeId)
                                            onPartitionVideoClick(video)
                                        },
                                        onBangumiClick = onBangumiClick,
                                        onBangumiSeasonClick = onBangumiSeasonClick,
                                        listState = partitionListState,
                                        scrollToTopRequestId = partitionScrollToTopRequestId
                                    )
                                }
                            }
                            HomeTopTabEntry.Subscriptions -> {
                                com.android.purebilibili.feature.home.subscription.SubscriptionFeedPage(
                                    pageActive = pageWork.runActiveWork,
                                    contentPadding = PaddingValues(
                                        top = listTopPadding,
                                        bottom = homeListBottomPadding,
                                        start = AppSpacingTokens.Large,
                                        end = AppSpacingTokens.Large,
                                    ),
                                    onOpenPluginSettings = onPluginsClick,
                                    articleContentPadding = PaddingValues(
                                        top = statusBarHeight + AppSpacingTokens.Small,
                                        bottom = homeListBottomPadding,
                                        start = AppSpacingTokens.Large,
                                        end = AppSpacingTokens.Large,
                                    ),
                                    scrollToTopRequestId = subscriptionScrollToTopRequestId,
                                    onRefreshInteractionActiveChanged = { subscriptionRefreshInteractionActive = it },
                                    listState = subscriptionListState,
                                    gridColumns = effectiveGridColumns,
                                    pinchEnabled = !isSingleColumnMode && homeSettings.gridColumnPinchEnabled,
                                    pinchBounds = pinchColumnBounds,
                                    onColumnsChange = { newColumns ->
                                        gridColumnPreference.onChange(newColumns)
                                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                        isPinchPillVisible = true
                                        pinchPillDismissJob?.cancel()
                                    },
                                    onArticleOpenChanged = { subscriptionArticleOpen = it },
                                    onArticleScrollInProgressChanged = { subscriptionArticleScrolling = it },
                                    onPinchEnd = { finalColumns ->
                                        gridColumnPreference.onGestureEnd(finalColumns)
                                        pinchPillDismissJob?.cancel()
                                        pinchPillDismissJob = coroutineScope.launch {
                                            kotlinx.coroutines.delay(1000)
                                            isPinchPillVisible = false
                                        }
                                    },
                                )
                            }
                            is HomeTopTabEntry.Category -> {
                        val category = entry.category
                        if (shouldEmbedLivePageInHomeTopTab(category)) {
                            HomeEmbeddedPageContent(embeddedPageTopPadding) { topPadding ->
                                val liveTabUnifiedSearch by remember(context) {
                                    com.android.purebilibili.core.store.home.HomeSettingsStore.observeLiveTabUnifiedSearch(context)
                                }.collectAsStateWithLifecycle(initialValue = false)
                                LiveListScreen(
                                    onBack = {},
                                    onLiveClick = onLiveClick,
                                    onSearchClick = if (liveTabUnifiedSearch) {
                                        {
                                            onHeaderNavigate(
                                                com.android.purebilibili.navigation3.BiliPaiNavKey.Search(),
                                                HomeHeaderControl.SEARCH,
                                            ) { true }
                                        }
                                    } else {
                                        onLiveSearchClick
                                    },
                                    onMatchClick = onLiveMatchClick,
                                    matchTarget = liveMatchTarget,
                                    onAreaListClick = onLiveAreaClick,
                                    onFollowingClick = onLiveFollowingClick,
                                    onUserClick = onSpaceClick,
                                    onAreaDetailClick = onLiveAreaDetailClick,
                                    showNavigationBack = false,
                                    embeddedInHome = true,
                                    isCurrentPage = pageWork.runActiveWork,
                                    contentTopPadding = topPadding,
                                    scrollToTopRequestId = liveScrollToTopRequestId,
                                )
                            }
                        } else if (shouldEmbedBangumiPageInHomeTopTab(category)) {
                            HomeEmbeddedPageContent(embeddedPageTopPadding) { topPadding ->
                                HomeBangumiTabPage(
                                    pageActive = pageWork.runActiveWork,
                                    homeTopPagerSwipeEnabled = homeTopPagerSwipeEnabled,
                                    contentPadding = PaddingValues(
                                        top = topPadding,
                                        bottom = homeListBottomPadding,
                                    ),
                                    onBangumiClick = onBangumiSeasonClick,
                                    onBangumiEpisodeClick = onBangumiEpisodeClick,
                                    onOpenFavoritePgc = onOpenFavoritePgc,
                                    scrollToTopRequestId = bangumiScrollToTopRequestId,
                                )
                            }
                        } else {
                        val categoryStateFlow = remember(viewModel, category, popularSubCategory) {
                            if (category == HomeCategory.POPULAR) {
                                viewModel.getPopularCategoryState(popularSubCategory)
                            } else {
                                viewModel.getCategoryState(category)
                            }
                        }
                        val categoryState by categoryStateFlow.collectAsHomeFeedState(pageWork.collectUpdates)

                        //  独立的 PullToRefreshState，避免所有页面共享一个状态导致冲突
                        val pullRefreshState = rememberPullToRefreshState()
                        val isPageRefreshing = isRefreshing && currentCategory == category
                        val currentPageRefreshing by rememberUpdatedState(isPageRefreshing)
                        val refreshInteractionProvider = remember(pullRefreshState) {
                            {
                                currentPageRefreshing || pullRefreshState.distanceFraction > 0f ||
                                    pullRefreshState.isAnimating
                            }
                        }
                        DisposableEffect(entry, refreshInteractionProvider) {
                            homeRefreshInteractionProviders[entry] = refreshInteractionProvider
                            onDispose {
                                if (homeRefreshInteractionProviders[entry] === refreshInteractionProvider) {
                                    homeRefreshInteractionProviders.remove(entry)
                                }
                            }
                        }
                        val animatedDragOffsetFraction = rememberHomePullContentOffset(
                            state = pullRefreshState,
                            isRefreshing = isPageRefreshing,
                            motionStyle = pullRefreshMotionStyle,
                            indicatorStyle = pullRefreshIndicatorStyle,
                            reduceMotion = systemReduceMotion ||
                                !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.uiEntranceAnimationEnabled,
                            active = pageWork.visible &&
                                ((pageWork.runActiveWork && homeVisualWorkActive) ||
                                    pullRefreshState.distanceFraction > 0f ||
                                    isPageRefreshing),
                        )
                        LaunchedEffect(pullRefreshState, isTopLevelActive) {
                            if (!isTopLevelActive) return@LaunchedEffect
                            snapshotFlow { pullRefreshState.distanceFraction > 0f }
                                .distinctUntilChanged()
                                .collect { pulling ->
                                    if (pulling) recoverHomeInteractionGates()
                                }
                        }

                        //  Defers calculation to graphicsLayer
                        val calculateDragOffset: androidx.compose.ui.unit.Density.() -> Float = remember(
                            animatedDragOffsetFraction,
                            pullRefreshIndicatorStyle
                        ) {
                            {
                                val maxPx = resolvePullContentMaxOffsetDp(pullRefreshIndicatorStyle).dp.toPx()
                                maxPx * animatedDragOffsetFraction.value
                            }
                        }

                        //  每个页面独立的 GridState
                        //  使用 saveable 记住滚动位置
                        val pageGridState = if (category == HomeCategory.POPULAR) {
                            popularGridStates.getValue(popularSubCategory)
                        } else {
                            gridStates.getValue(category)
                        }
                        val refreshedCardKeys = remember(pageGridState) {
                            MutableSharedFlow<Set<String>>(extraBufferCapacity = 1)
                        }
                        val refreshPageScope = rememberCoroutineScope()
                        val activeRefreshGrid by rememberUpdatedState(pageGridState.takeIf { pageWork.runActiveWork })
                        val refreshPage: () -> Unit = {
                            recoverHomeInteractionGates()
                            viewModel.refresh(category, popularSubCategory) { newKeys ->
                                if (refreshPageScope.isActive && activeRefreshGrid === pageGridState &&
                                    !pageGridState.canScrollBackward &&
                                    !pageGridState.isScrollInProgress
                                ) {
                                    pageGridState.keepTopOnNextLayout()
                                }
                                refreshedCardKeys.tryEmit(newKeys)
                            }
                        }

                        //  把 GridState 提升给父级用于控制 Header?

                        // Overlay chrome (status + search + tabs); not for Scaffold-padded screens.
                        // 指示器 inset 跟随可见顶栏（含收起偏移与 tab 收起动画），内容间距保持不变。
                        HomeFeedPullToRefreshBox(
                            isRefreshing = isRefreshing && currentCategory == category,
                            onRefresh = refreshPage,
                            state = pullRefreshState,
                            indicatorTopInset = embeddedPageTopPadding,
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(pullRecoveryNestedScroll),
                             //  不同原生外观使用不同下拉刷新指示器，位移策略仍由 policy 统一控制。
                             //  Custom indicators must include the same top inset as MIUIX contentPadding.
                             indicator = { homeRefreshIndicatorTopInset ->
                                when (pullRefreshIndicatorStyle) {
                                    AppPullRefreshIndicatorStyle.MATERIAL_DEFAULT -> {
                                        // Native MD3 pull-to-refresh indicator.
                                        AppPullRefreshLoadingIndicator(
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .padding(top = homeRefreshIndicatorTopInset),
                                            isRefreshing = isPageRefreshing,
                                            state = pullRefreshState
                                        )
                                    }
                                    AppPullRefreshIndicatorStyle.MIUIX_NATIVE -> Unit
                                    AppPullRefreshIndicatorStyle.MATERIAL_SCREENSHOT_HANDLE -> {
                                        HomeScreenshotRefreshIndicator(
                                            state = pullRefreshState,
                                            isRefreshing = isPageRefreshing,
                                            topInset = homeRefreshIndicatorTopInset,
                                            calculateDragOffset = calculateDragOffset,
                                        )
                                    }
                                    AppPullRefreshIndicatorStyle.CUPERTINO -> {
                                        HomeRefreshIndicator(
                                            state = pullRefreshState,
                                            isRefreshing = isPageRefreshing,
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .padding(top = homeRefreshIndicatorTopInset)
                                                .zIndex(1f)
                                                .graphicsLayer {
                                                    val currentDragOffset = calculateDragOffset()
                                                    val indicatorHeight = (
                                                        AppSpacingTokens.DoubleExtraLarge + AppSpacingTokens.Small
                                                    ).toPx()
                                                    val minGap = AppSpacingTokens.Small.toPx()
                                                    translationY = resolvePullIndicatorTranslationY(
                                                        dragOffsetPx = currentDragOffset,
                                                        indicatorHeightPx = indicatorHeight,
                                                        minGapPx = minGap,
                                                        isRefreshing = isPageRefreshing
                                                    )
                                                }
                                                .fillMaxWidth()
                                        )
                                    }
                                }
                             }
                        ) {
                             val skeletonAnimationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate(
                                 respectComponentMotion = false,
                             )
                             // [物理优化] 内容容器应用下沉效果
                              Box(
                                  modifier = Modifier
                                      .fillMaxSize()
                                      .then(skeletonAnimationGate.modifier)
                                      .zIndex(0f)
                                       .graphicsLayer {
                                           translationY = when (pullRefreshIndicatorStyle) {
                                               AppPullRefreshIndicatorStyle.MIUIX_NATIVE -> 0f
                                               AppPullRefreshIndicatorStyle.MATERIAL_DEFAULT ->
                                                   resolveMd3PullContentOffsetPx(
                                                       distanceFraction = pullRefreshState.distanceFraction,
                                                       indicatorThresholdPx = PullToRefreshDefaults.PositionalThreshold.toPx(),
                                                       gapPx = 12.dp.toPx(),
                                                   )
                                               else -> calculateDragOffset()
                                           }
                                       }
                                       .homeFeedPinchZoom(
                                           enabled = !isSingleColumnMode && homeSettings.gridColumnPinchEnabled,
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
                                               pinchPillDismissJob = coroutineScope.launch {
                                                   kotlinx.coroutines.delay(1000)
                                                   isPinchPillVisible = false
                                               }
                                           }
                                       )
                              ) {
                              // Loading Skeleton per page
                              // 骨架不再自建独立的 LazyVerticalStaggeredGrid：它与内容网格不是同一个
                              // LazyLayout 实例，切换时整屏重建、滚动锚点丢失。改为把骨架 item 交给内容
                              // 网格（同一个 gridState），由它在原地铺占位卡。
                              val showInitialSkeleton = shouldShowHomeInitialSkeleton(
                                  category = category,
                                  categoryState = categoryState,
                              )
                              val initialSkeletonContent = rememberHomeInitialSkeletonContent(
                                  showInitialSkeleton = showInitialSkeleton,
                                  animated = skeletonAnimationGate.active,
                                  category = category,
                                  homeSettings = homeSettings,
                                  effectiveGridColumns = effectiveGridColumns,
                                  wallpaperTintEnabled = homeWallpaperBackdropAppearance.visible,
                                  isDataSaverActive = isDataSaverActive,
                                  homeFeedCoverAspectRatio = homeFeedCoverAspectRatio,
                                  homeFeedCardLayout = homeFeedCardLayout,
                                  useRegularHomeGrid = useRegularHomeGrid,
                                  displayMode = displayMode,
                              )
                              val categoryError = categoryState.error
                                 if (category != HomeCategory.POPULAR && categoryError != null && categoryState.videos.isEmpty()) {
                                 // Error State per page
                                 Box(
                                     Modifier
                                         .fillMaxSize()
                                         .padding(top = listTopPadding, bottom = homeListBottomPadding),
                                     contentAlignment = Alignment.Center
                                 ) {
                                     ModernErrorState(
                                         message = categoryError,
                                         onRetry = { viewModel.refresh(category) }
                                     )
                                 }
                                 } else {
                                 // Data Content
                                 // [性能优化] Stabilize event callbacks to prevent recomposition on scroll
                                 val onLoadMoreCallback = remember(viewModel, category, popularSubCategory) {
                                     { viewModel.loadMore(category, popularSubCategory) }
                                 }
                                 val onWatchLaterCallback = remember(viewModel) { { bvid: String, aid: Long -> viewModel.addToWatchLater(bvid, aid) } }
                                  val onLongPressCallback = remember(
                                      targetVideoItemState,
                                      homeSettings.videoCardLongPressActionEnabled
                                  ) {
                                      if (homeSettings.videoCardLongPressActionEnabled) {
                                          { item: VideoItem -> targetVideoItemState.value = item }
                                      } else {
                                          null
                                      }
                                  }
                                 val onPopularSubCategoryChange = remember(viewModel) {
                                     { subCategory: PopularSubCategory -> viewModel.switchPopularSubCategory(subCategory) }
                                 }
                                 val renderHomeCategoryPage: @Composable (
                                     CategoryContent,
                                     HomeFeedGridState,
                                     PopularSubCategory,
                                     () -> Unit,
                                     Boolean,
                                     Dp,
                                 ) -> Unit = { pageCategoryState, contentGridState, selectedPopularSubCategory, onPageLoadMore, activeSubPage, extraTopPadding ->
                                     HomeScreenCategoryPageHost(
                                         viewModel = viewModel,
                                         category = category,
                                         currentCategory = currentCategory,
                                         page = page,
                                         pageCategoryState = pageCategoryState,
                                         contentGridState = contentGridState,
                                         selectedPopularSubCategory = selectedPopularSubCategory,
                                         onPageLoadMore = onPageLoadMore,
                                         activeSubPage = activeSubPage,
                                         extraTopPadding = extraTopPadding,
                                         pageWorkRunActive = pageWork.runActiveWork,
                                         pageWorkVisible = pageWork.visible,
                                         pageWorkCollectUpdates = pageWork.collectUpdates,
                                         homeSettings = homeSettings,
                                         homeListBottomPadding = homeListBottomPadding,
                                         listTopPadding = listTopPadding,
                                         homeFeedCardLayout = homeFeedCardLayout,
                                         cardWidthDp = cardWidthDp,
                                         effectiveGridColumns = effectiveGridColumns,
                                         downloadSelection = downloadSelection,
                                         benchmarkNativePagerActive = benchmarkNativePager != null,
                                         isUserLoggedIn = user.isLogin,
                                         hasStoredSession = downloadAccount.mid != null ||
                                             !com.android.purebilibili.core.store.TokenManager.sessDataCache.isNullOrBlank(),
                                         tokenSessionRestored = tokenSessionRestored,
                                         onHeaderNavigate = onHeaderNavigate,
                                         pendingMemoryRecovery = pendingMemoryRecovery,
                                         onMemoryRecoveryConsumed = { id, located ->
                                             if (!located) {
                                                 headerScrollState.setOffsetImmediately(0f)
                                                 headerScrollState.tabsCollapsed = false
                                             }
                                             viewModel.consumeMemoryRecovery(id)
                                         },
                                         pageOnScreen = pageOnScreen,
                                         homeNavigationReady = homeNavigationReady,
                                         visibleDuringNavigation = visibleDuringNavigation,
                                         homeFeedWorkAllowed = homeFeedWorkAllowed,
                                         homeVisualWorkActive = homeVisualWorkActive,
                                         homeFeedUnobscured = homeFeedUnobscured,
                                         foregroundSettling = foregroundSettling,
                                         pagerState = pagerState,
                                         dissolvingVideos = dissolvingVideos,
                                         followingMids = followingMids,
                                         showOnlineCount = showOnlineCount,
                                         homeCoverRequestSpec = homeCoverRequestSpec,
                                         homeCoverPreloadAllowed = homeCoverPreloadAllowed,
                                         preloadAheadCount = preloadAheadCount,
                                         prewarmStartupVideo = prewarmStartupVideo,
                                         wrappedOnVideoClick = wrappedOnVideoClick,
                                         onHomeFeedUpClick = feedNavigation.onUpClick,
                                         onLiveClickCallback = feedNavigation.onLiveClick,
                                         onLiveListClick = onLiveListClick,
                                         onDismissVideoCallback = onDismissVideoCallback,
                                         onWatchLaterCallback = onWatchLaterCallback,
                                         onDissolveCompleteCallback = onDissolveCompleteCallback,
                                         systemReduceMotion = systemReduceMotion,
                                         onLongPressCallback = onLongPressCallback,
                                         displayMode = displayMode,
                                         cardAnimationEnabled = cardAnimationEnabled,
                                         isPageRefreshing = isPageRefreshing,
                                         refreshedCardKeys = refreshedCardKeys,
                                         cardMotionTier = cardMotionTier,
                                         cardTransitionEnabled = cardTransitionEnabled,
                                         isReturningFromVideoDetail = isReturningFromVideoDetail,
                                         isQuickReturningFromVideoDetail = isQuickReturningFromVideoDetail,
                                         isDataSaverActive = isDataSaverActive,
                                         wallpaperTintEnabled = homeWallpaperBackdropAppearance.visible,
                                         settledShowHomeUpAvatars = settledShowHomeUpAvatars,
                                         onHeroCarouselGestureActiveChange = onHeroCarouselGestureActiveChange,
                                         openDrawerFromPager = openDrawerFromPager.takeIf { page == 0 && drawerSwipeConfigured },
                                         recommendOldContentAnchorBvid = recommendOldContentAnchorBvid,
                                         recommendOldContentStartIndex = recommendOldContentStartIndex,
                                         hasRefreshDivider = hasRefreshDivider,
                                         refreshLocator = refreshLocator.takeIf {
                                             category == HomeCategory.RECOMMEND && refreshLocatorVisible
                                         },
                                         onOldContentDividerClick = {
                                             val identity = currentHomeScrollRequestIdentity()
                                             if (identity.entry == HomeTopTabEntry.Category(category)) {
                                                 coroutineScope.launch {
                                                     performHomeScrollRequest(
                                                         identity,
                                                         HomeScrollRequest.SCROLL_TO_TOP_AND_REFRESH,
                                                     )
                                                 }
                                             }
                                         },
                                         onPopularSubCategoryChange = onPopularSubCategoryChange,
                                         onWeeklySeriesClick = onWeeklySeriesClick,
                                         onTodayWatchVideoClick = onTodayWatchVideoClick,
                                         reportFirstCardDraw = reportFirstCardDraw,
                                         initialSkeletonContent = initialSkeletonContent,
                                     )
                                 }
                                 if (category == HomeCategory.POPULAR) {
                                     HomePopularPagerContent(
                                         viewModel = viewModel,
                                         popularSubCategory = popularSubCategory,
                                         popularGridStates = popularGridStates,
                                         onPopularSubCategoryChange = onPopularSubCategoryChange,
                                         onLoadMoreCallback = onLoadMoreCallback,
                                         pageActive = pageWork.runActiveWork,
                                         pageCollectUpdates = pageWork.collectUpdates,
                                         downloadSelectionActive = downloadSelection.active,
                                         homeTopPagerSwipeEnabled = homeTopPagerSwipeEnabled,
                                         subBarHorizontalPadding = homeFeedCardLayout.outerPaddingDp.dp + AppSpacingTokens.Small,
                                         listTopPadding = listTopPadding,
                                         embeddedPageTopPaddingProvider = { embeddedPageTopPadding.value },
                                         renderPage = renderHomeCategoryPage,
                                     )
                                 } else {
                                     renderHomeCategoryPage(
                                         categoryState,
                                         pageGridState,
                                         popularSubCategory,
                                         onLoadMoreCallback,
                                         true,
                                         0.dp,
                                     )
                                 }
                             }
                             } // Close Box wrapper
                        }
                            }
                            }
                            null -> Unit
                        }
                        } // Close page backdrop exposure provider
                } // Close HorizontalPager lambda
                        } // Close AppHingeSafeContent
            } // Close Box wrapper
                    } // Close wallpaper and feed work provider
        } // Close Scaffold lambda

        if (refreshLocatorVisible && currentCategory == HomeCategory.RECOMMEND && homeFeedUnobscured) {
            HomeRefreshLocatorOverlay(
                locator = refreshLocator,
                scope = coroutineScope,
                refreshKey = refreshNewItemsKey,
                source = homeMiuixBackdropSource.takeIf { chromeBackdropAndRefresh.locatorNeedsBackdrop },
                visible = pageOnScreen && homeFeedUnobscured && !pagerState.isScrollInProgress,
                onDismiss = { refreshLocatorDismissed = true },
            )
        }
        //  ===== Header Overlay (毛玻璃效果) =====
        //  Header 现在在外层 Box 内、hazeSource 外部，可以正确模糊内层内容
        //  将滚动起停/顶栏折叠/回顶帧读取隔离在独立 Composable 中，避免触发 HomeScreen 顶层作用域重组。
        HomeChromeOverlayScrollBridge(
            activeGridState = activeGridState,
            pagerState = pagerState,
            pagerCoordinator = pagerCoordinator,
            topTabEntries = topTabEntries,
            subscriptionListState = subscriptionListState,
            subscriptionArticleOpen = subscriptionArticleOpen,
            subscriptionArticleScrolling = subscriptionArticleScrolling,
            isTopLevelActive = isTopLevelActive,
            globalFeedScrollInProgress = globalFeedScrollInProgress,
            headerScrollState = headerScrollState,
            collapseTabsOnScroll = collapseTabsOnScroll,
            videoCardClock = videoCardClock,
            homeFeedOwnsVideoCardSnapshot = homeFeedOwnsVideoCardSnapshot,
            homeHeaderVisibilityState = homeHeaderVisibilityState,
            content = { isFeedScrollInProgress, isHeaderTransitionRunning, homeInteractionMotionBudget, topTabsCollapsedForHeader, returnTabRevealFraction, activeHeaderDepthClock ->
                HomeChromeOverlayHost(
                    viewModel = viewModel,
                    user = user,
                    isTopLevelActive = isTopLevelActive,
                    pageOnScreen = pageOnScreen,
                    drawerMounted = drawerMounted,
                    homeFeedUnobscured = homeFeedUnobscured,
                    isHomeAvatarDrawerEnabled = isHomeAvatarDrawerEnabled,
                    activeHeaderDepthClock = activeHeaderDepthClock,
                    videoCardTransitionBackgroundState = videoCardTransitionBackgroundState,
                    homeHeaderVisibilityState = homeHeaderVisibilityState,
                    messageBadgeMode = messageBadgeMode,
                    topTabEntries = topTabEntries,
                    localizedTopTabLabels = localizedTopTabLabels,
                    topTabKeys = topTabKeys,
                    displayedTabIndex = displayedTabIndex,
                    pagerState = pagerState,
                    headerOffsetProvider = headerOffsetProvider,
                    collapseSearchOnScroll = collapseSearchOnScroll,
                    collapseTabsOnScroll = collapseTabsOnScroll,
                    openHomeDrawer = openHomeDrawer,
                    onHeaderNavigate = onHeaderNavigate,
                    headerReturn = headerReturn,
                    selectHomeTopTab = ::selectHomeTopTab,
                    requestHomeScrollToTop = ::requestHomeScrollToTop,
                    onPartitionClick = onPartitionClick,
                    readyHomeHaze = readyHomeHaze,
                    headerUsesHomeHaze = headerUsesHomeHaze,
                    isRefreshing = isRefreshing,
                    readyHomeMiuixBackdrop = readyHomeMiuixBackdrop,
                    effectiveHomeSettings = effectiveHomeSettings,
                    homeSettings = homeSettings,
                    topTabsCollapsedForHeader = topTabsCollapsedForHeader,
                    returnTabRevealFraction = returnTabRevealFraction,
                    motionTier = deviceUiProfile.motionTier,
                    isFeedScrollInProgress = isFeedScrollInProgress,
                    isHeaderTransitionRunning = isHeaderTransitionRunning,
                    forceLowBlurBudget = false,
                    homeInteractionMotionBudget = homeInteractionMotionBudget,
                    homeUiSkinDecoration = homeUiSkinDecoration,
                    listTopPadding = listTopPadding,
                    homeListBottomPadding = homeListBottomPadding,
                    isLiquidGlassEnabled = isLiquidGlassEnabled,
                    isHeaderBlurEnabled = isHeaderBlurEnabled,
                    isBottomBarBlurEnabled = isBottomBarBlurEnabled,
                    sleepReminderBackdrop = homeMiuixBackdropSource?.takeIf { sleepReminderNeedsBackdrop && it.isReady }?.backdrop,
                    refreshDeltaTipBackdrop = homeMiuixBackdropSource?.takeIf { refreshDeltaTipNeedsBackdrop && it.isReady }?.backdrop,
                    pinchHudBackdrop = homeMiuixBackdropSource?.takeIf { pinchHudNeedsBackdrop && it.isReady }?.backdrop,
                    refreshPillBackdrop = homeMiuixBackdropSource?.takeIf { refreshUndoNeedsBackdrop && it.isReady }?.backdrop,
                    homeLiquidGlassTuning = homeLiquidGlassTuning,
                    sleepReminderBannerVisibleState = sleepReminderBannerVisibleState,
                    sleepReminderBannerHeightPxState = sleepReminderBannerHeightPxState,
                    refreshDeltaTipText = refreshDeltaTipText,
                    refreshDeltaTipVisibility = refreshDeltaTipVisibility,
                    isPinchPillVisible = isPinchPillVisible,
                    effectiveGridColumns = effectiveGridColumns,
                    refreshUndoVisible = refreshUndoVisible,
                    refreshUndoDismissed = refreshUndoDismissed,
                    onDismissRefreshUndo = { refreshUndoDismissed = true },
                    refreshNewItemsKey = refreshNewItemsKey,
                    refreshLocatorVisible = refreshLocatorVisible,
                    currentCategory = currentCategory,
                    downloadSelection = downloadSelection,
                    onDownloadClick = onDownloadClick,
                    targetVideoItemState = targetVideoItemState,
                    pendingVideoShare = pendingVideoShare,
                    wrappedOnVideoClick = wrappedOnVideoClick,
                    onDismissVideoCallback = onDismissVideoCallback,
                    homeChromeBlurEnabled = homeChromeBlurEnabled,
                )
            },
        )
        } // Unified header/feed depth snapshot
        } // VideoPreviewPeekSession scope
    }

    // 首页实际活跃时刷新角标，沿用账号请求归属与在途请求合并。
    val unreadBadgeLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(unreadBadgeLifecycleOwner, viewModel, isTopLevelActive, pageOnScreen) {
        if (!isTopLevelActive || !pageOnScreen) return@LaunchedEffect
        unreadBadgeLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            viewModel.refreshMessageUnread()
        }
    }

    HomeReturnLifecycleEffect(
        state = returnState,
        useSideNavigation = useSideNavigation,
        bottomBarVisible = bottomBarVisible,
        onBottomBarVisibleChange = setBottomBarVisible,
    )

    // 嵌入直播页由 LiveListViewModel 管理；返回只看实际可见页，不读取旧直播关注状态。
    val liveTabBackTargetPage = resolveHomeLiveTabBackTargetPage(
        entries = topTabEntries,
        currentPage = pagerState.currentPage,
        isTopLevelActive = isTopLevelActive,
    )
    androidx.activity.compose.BackHandler(enabled = liveTabBackTargetPage != null) {
        liveTabBackTargetPage?.let { selectHomeTopTab(it) }
    }

// [Removed] Animation logic moved inside HorizontalPager where the active state exists

    // 指示器位置逻辑也移入 graphicsLayer
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        HomeDrawerHost(
            isHomeDrawerEnabled = isHomeDrawerEnabled,
            bottomBarVisibleBeforeDrawer = bottomBarVisibleBeforeDrawer,
            bottomBarVisible = bottomBarVisible,
            homeListBottomPadding = homeListBottomPadding,
            drawerState = drawerState,
            isDrawerStateOpenOrOpening = isDrawerStateOpenOrOpening,
            isHeaderBlurEnabled = isHeaderBlurEnabled,
            user = user,
            onLogout = onLogout,
            onProfileClick = onProfileClick,
            onHistoryClick = onHistoryClick,
            onFavoriteClick = onFavoriteClick,
            onLikedVideosClick = onLikedVideosClick,
            onBangumiClick = onBangumiClick,
            onDownloadClick = onDownloadClick,
            onWatchLaterClick = onWatchLaterClick,
            onInboxClick = onInboxClick,
            onListenVideoClick = onListenVideoClick,
            onSettingsClick = onSettingsClick,
            onDrawerProfileClick = onDrawerProfileClick,
            onAccountSwitchClick = onAccountSwitchClick,
            drawerItemOrder = homeSettings.homeDrawerItemOrder,
            drawerHiddenItems = homeSettings.homeDrawerHiddenItems,
            onSaveDrawerMenuConfig = { nextOrder, nextHidden ->
                coroutineScope.launch {
                    SettingsManager.setHomeDrawerMenuConfig(context, nextOrder, nextHidden)
                }
            },
            readyHomeHaze = readyHomeHaze,
            readyHomeMiuixBackdrop = readyHomeMiuixBackdrop,
            isLiquidGlassEnabled = isLiquidGlassEnabled,
            homeLiquidGlassTuning = homeLiquidGlassTuning,
            homeUiSkinDecoration = homeUiSkinDecoration,
            content = scaffoldLayout,
        )
        HomeFeedActionOverlays(
            pendingNotInterestedVideoState = pendingNotInterestedVideoState,
            pendingQuickFilterFeedbackState = pendingQuickFilterFeedbackState,
            editingQuickFilterTargetState = editingQuickFilterTargetState,
            confirmNotInterested = confirmNotInterested,
            showLocalSnackbar = bulletinController == null,
            snackbarHostState = snackbarHostState,
        )


    }
}

private suspend fun executeHomeScrollRequest(
    identity: HomeScrollRequestIdentity,
    request: HomeScrollRequest,
    currentIdentityProvider: () -> HomeScrollRequestIdentity,
    isTopLevelActiveProvider: () -> Boolean,
    pagerScrollingProvider: () -> Boolean,
    returnMotionAllowedProvider: () -> Boolean,
    isRefreshingProvider: () -> Boolean,
    fallbackCategoryProvider: () -> HomeCategory,
    fallbackPopularSubCategoryProvider: () -> PopularSubCategory,
    headerScrollState: HomeHeaderScrollState,
    headerSettleMotionSpec: androidx.compose.animation.core.AnimationSpec<Float>,
    gridStates: Map<HomeCategory, HomeFeedGridState>,
    popularGridStates: Map<PopularSubCategory, HomeFeedGridState>,
    viewModel: HomeViewModel,
    onBumpLiveScrollToTop: () -> Unit,
    onBumpBangumiScrollToTop: () -> Unit,
    onBumpPartitionScrollToTop: () -> Unit,
    onBumpSubscriptionScrollToTop: () -> Unit,
) {
    if (request == HomeScrollRequest.SCROLL_TO_TOP && headerScrollState.scrollToTopInProgress) return
    val requestIsCurrent = {
        shouldApplyHomeScrollRequest(
            requested = identity,
            current = currentIdentityProvider(),
            isTopLevelActive = isTopLevelActiveProvider(),
            pagerScrolling = pagerScrollingProvider(),
        )
    }
    val entry = identity.entry
    val target = resolveHomeTopTabScrollTarget(entry)
    headerScrollState.withScrollToTopLock(
        requestIsCurrent = requestIsCurrent,
        settleMotionSpec = headerSettleMotionSpec.takeIf {
            target != HomeTopTabScrollTarget.FEED && returnMotionAllowedProvider()
        },
    ) {
        when (target) {
            HomeTopTabScrollTarget.LIVE -> onBumpLiveScrollToTop()
            HomeTopTabScrollTarget.BANGUMI -> onBumpBangumiScrollToTop()
            HomeTopTabScrollTarget.PARTITION -> onBumpPartitionScrollToTop()
            HomeTopTabScrollTarget.SUBSCRIPTION -> onBumpSubscriptionScrollToTop()
            HomeTopTabScrollTarget.FEED -> {
                val activeCategory = (entry as? HomeTopTabEntry.Category)?.category
                    ?: fallbackCategoryProvider()
                val gridState = if (activeCategory == HomeCategory.POPULAR) {
                    popularGridStates[requireNotNull(identity.popularSubCategory)]
                } else {
                    gridStates[activeCategory]
                }
                val isAtTop = gridState == null ||
                    (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0)

                val shouldRefresh = request == HomeScrollRequest.SCROLL_TO_TOP_AND_REFRESH ||
                    (request == HomeScrollRequest.SCROLL_TO_TOP_OR_REFRESH && isAtTop)
                if (!isAtTop) {
                    val listState = requireNotNull(gridState)
                    if (shouldRefresh || isRefreshingProvider() || !returnMotionAllowedProvider()) {
                        listState.scrollToItem(0)
                    } else {
                        val completed = headerScrollState.followReturnToTop(
                            remainingScrollPx = {
                                listState.remainingScrollToTopPx().takeIf { requestIsCurrent() }
                            },
                        ) {
                            animateScrollWhileActive(
                                isActive = { requestIsCurrent() && returnMotionAllowedProvider() && !isRefreshingProvider() },
                            ) {
                                listState.animateScrollToItem(0)
                            }
                        }
                        if (!completed) return@withScrollToTopLock false
                    }
                }
                if (shouldRefresh && requestIsCurrent()) {
                    viewModel.refresh(
                        activeCategory,
                        identity.popularSubCategory ?: fallbackPopularSubCategoryProvider(),
                    )
                }
            }
        }
        true
    }
}

@Composable
private fun HomeScrollChannelEffect(
    scrollChannel: kotlinx.coroutines.channels.Channel<HomeScrollRequest>?,
    useRegularHomeGrid: Boolean,
    currentIdentityProvider: () -> HomeScrollRequestIdentity,
    performRequest: suspend (HomeScrollRequestIdentity, HomeScrollRequest) -> Unit,
) {
    LaunchedEffect(scrollChannel, useRegularHomeGrid) {
        val channel = scrollChannel ?: return@LaunchedEffect
        var activeRequest: Job? = null
        var activeIdentity: HomeScrollRequestIdentity? = null
        for (request in channel) {
            val requestIdentity = currentIdentityProvider()
            if (request == HomeScrollRequest.SCROLL_TO_TOP &&
                requestIdentity == activeIdentity && activeRequest?.isActive == true
            ) continue
            activeRequest?.cancelAndJoin()
            activeIdentity = requestIdentity
            activeRequest = launch {
                performRequest(requestIdentity, request)
            }
        }
    }
}

private class HomeReturnGateRecovery(
    val deferHomeHeavyWork: Boolean,
    val videoCardReturnGestureInProgress: Boolean,
    val recoverHomeInteractionGates: () -> Unit,
    val pullRecoveryNestedScroll: androidx.compose.ui.input.nestedscroll.NestedScrollConnection,
)

@Composable
private fun rememberHomeReturnGateRecovery(
    videoCardTransitionBackgroundState: com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundState,
    isTopLevelActive: Boolean,
    isReturningFromVideoDetail: Boolean,
    onVideoDetailReturnAnimationConsumed: () -> Unit,
    onRecoverStaleTransitionGate: () -> Unit,
): HomeReturnGateRecovery {
    val deferHomeHeavyWork by remember(videoCardTransitionBackgroundState) {
        derivedStateOf {
            com.android.purebilibili.core.ui.transition.shouldDeferVideoCardSourceHeavyWork(
                videoCardTransitionBackgroundState.exposureProvider(),
            )
        }
    }
    val videoCardReturnGestureInProgress =
        videoCardTransitionBackgroundState.isReturnGestureInProgressProvider()
    val latestIsTopLevelActive by rememberUpdatedState(isTopLevelActive)
    val latestIsReturningFromDetail by rememberUpdatedState(isReturningFromVideoDetail)
    val latestDeferHomeHeavyWork by rememberUpdatedState(deferHomeHeavyWork)
    val latestReturnGestureInProgress by rememberUpdatedState(videoCardReturnGestureInProgress)
    val latestOnReturnConsumed by rememberUpdatedState(onVideoDetailReturnAnimationConsumed)
    val latestOnRecoverStaleTransitionGate by rememberUpdatedState(onRecoverStaleTransitionGate)
    val recoverHomeInteractionGates = remember {
        {
            if (latestIsTopLevelActive &&
                !latestReturnGestureInProgress &&
                (latestIsReturningFromDetail || latestDeferHomeHeavyWork)
            ) {
                com.android.purebilibili.core.util.Logger.w(
                    "HomeReturnGate",
                    "用户下拉/刷新触发门控恢复 (returning=$latestIsReturningFromDetail, defer=$latestDeferHomeHeavyWork)",
                )
                latestOnReturnConsumed()
                latestOnRecoverStaleTransitionGate()
            }
        }
    }
    val pullRecoveryNestedScroll = remember(recoverHomeInteractionGates) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
            ): androidx.compose.ui.geometry.Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput &&
                    available.y > 0f
                ) {
                    recoverHomeInteractionGates()
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    return HomeReturnGateRecovery(
        deferHomeHeavyWork = deferHomeHeavyWork,
        videoCardReturnGestureInProgress = videoCardReturnGestureInProgress,
        recoverHomeInteractionGates = recoverHomeInteractionGates,
        pullRecoveryNestedScroll = pullRecoveryNestedScroll,
    )
}

private class HomeVideoClickHandlers(
    val wrappedOnVideoClick: (HomeVideoClickRequest) -> Unit,
    val onTodayWatchVideoClick: (VideoItem) -> Unit,
)

@Composable
private fun rememberHomeVideoClickHandlers(
    viewModel: HomeViewModel,
    feedNavigation: HomeFeedNavigationCallbacks,
    returnState: HomeReturnState,
    headerScrollState: HomeHeaderScrollState,
    currentCategory: HomeCategory,
    popularSubCategory: PopularSubCategory,
    gridStates: Map<HomeCategory, HomeFeedGridState>,
    popularGridStates: Map<PopularSubCategory, HomeFeedGridState>,
    companionPaneEnabled: Boolean,
    windowSizeClass: com.android.purebilibili.core.util.WindowSizeClass,
    appWindowAdaptiveInfo: com.android.purebilibili.core.util.AppWindowAdaptiveInfo,
    onCompanionVideoClick: (HomeVideoClickRequest) -> Unit,
): HomeVideoClickHandlers {
    val companionPaneWindowEligible by rememberUpdatedState(
        companionPaneEnabled && resolveVideoDetailPresentation(
            VideoDetailPresentationInput(
                isExpandedWindow = windowSizeClass.isExpandedScreen &&
                    windowSizeClass.heightSizeClass != WindowHeightSizeClass.Compact,
                foldPosture = appWindowAdaptiveInfo.posture,
                isVerticalVideo = false,
                requestsLandscapeFullscreen = false,
                shouldAvoidHinge = appWindowAdaptiveInfo.shouldAvoidHinge,
            )
        ) == VideoDetailPresentationMode.COMPANION_PANE
    )
    val latestOnCompanionVideoClick by rememberUpdatedState(onCompanionVideoClick)
    val wrappedOnVideoClick: (HomeVideoClickRequest) -> Unit = remember(
        viewModel,
        feedNavigation,
        currentCategory,
        popularSubCategory,
        gridStates,
        popularGridStates,
    ) {
        homeClick@{ request ->
            if (returnState.videoNavigationInProgress) return@homeClick
            viewModel.onHomeStartupVideoSelected(request.bvid, request.cid, request.episodeId)
            if (request.episodeId > 0L ||
                (request.dynamicId.isNotBlank() && !request.bvid.startsWith("BV", ignoreCase = true))
            ) {
                feedNavigation.onVideoClick(request, null)
                return@homeClick
            }
            if (companionPaneWindowEligible && !request.isVerticalVideo) {
                latestOnCompanionVideoClick(request)
                return@homeClick
            }
            val activeGridState = if (currentCategory == HomeCategory.POPULAR) {
                popularGridStates[popularSubCategory]
            } else {
                gridStates[currentCategory]
            }
            val anchor = activeGridState?.let { gridState ->
                captureHomeFeedScrollAnchor(
                    category = currentCategory,
                    popularSubCategory = popularSubCategory,
                    firstVisibleItemIndex = gridState.firstVisibleItemIndex,
                    firstVisibleItemScrollOffset = gridState.firstVisibleItemScrollOffset,
                    headerOffsetPx = headerScrollState.offsetPx,
                    regularGrid = gridState.regularLayout,
                    firstVisibleVideoKey = gridState.firstVisibleVideoKey(),
                    viewportWidthPx = gridState.viewportWidthPx,
                    columns = gridState.activeColumns,
                    anchorItemViewportY = gridState.firstVisibleItemViewportY(),
                )
            }
            feedNavigation.onVideoClick(request) {
                returnState.beginVideoNavigation(anchor)
            }
        }
    }
    val onTodayWatchVideoClick: (VideoItem) -> Unit = remember(viewModel, wrappedOnVideoClick) {
        { video ->
            viewModel.markTodayWatchVideoOpened(video)
            wrappedOnVideoClick(
                HomeVideoClickRequest(
                    bvid = video.bvid,
                    cid = video.cid,
                    coverUrl = video.pic,
                    title = video.title,
                    isVerticalVideo = video.resolveIsVerticalForNavigation(),
                    source = HomeVideoClickSource.TODAY_WATCH,
                    sourceRoute = resolveHomeCategoryVideoSourceRoute(HomeCategory.RECOMMEND),
                )
            )
        }
    }
    return HomeVideoClickHandlers(
        wrappedOnVideoClick = wrappedOnVideoClick,
        onTodayWatchVideoClick = onTodayWatchVideoClick,
    )
}

@Composable
private fun resolveHomeFeedSnapshotModifier(
    homeFeedOwnsVideoCardSnapshot: Boolean,
    videoCardTransitionBackgroundState: com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundState,
    reuseJustRecordedSourceForHandoff: Boolean,
): Modifier = if (homeFeedOwnsVideoCardSnapshot) {
    val backgroundSource = resolveVideoCardTransitionBackgroundSource(
        videoCardTransitionBackgroundState.sourceRouteProvider(),
    )
    Modifier.videoCardTransitionBackgroundEffect(
        progressProvider = videoCardTransitionBackgroundState.progressProvider,
        blurProgressProvider = videoCardTransitionBackgroundState.blurProgressProvider,
        maskProgressProvider = videoCardTransitionBackgroundState.maskProgressProvider,
        phaseProvider = videoCardTransitionBackgroundState.phaseProvider,
        exposureProvider = videoCardTransitionBackgroundState.exposureProvider,
        isGestureRestoreInProgressProvider =
            videoCardTransitionBackgroundState.isGestureRestoreInProgressProvider,
        motionTierProvider = videoCardTransitionBackgroundState.motionTierProvider,
        isLightBackgroundProvider = videoCardTransitionBackgroundState.isLightBackgroundProvider,
        realtimeBlurEnabledProvider = {
            shouldUseRealtimeVideoCardTransitionBackgroundBlur(
                realtimeBlurEnabled = videoCardTransitionBackgroundState
                    .realtimeBlurEnabledProvider(),
            )
        },
        scaleReductionProvider = {
            resolveVideoCardTransitionBackgroundScaleReduction(backgroundSource)
        },
        sourceBoundsProvider = videoCardTransitionBackgroundState.sourceBoundsProvider,
        snapshotHandle = videoCardTransitionBackgroundState.snapshotHandle,
        reuseJustRecordedSourceForHandoff = reuseJustRecordedSourceForHandoff,
    )
} else {
    Modifier
}

@Composable
private fun HomeScreenCategoryPageHost(
    viewModel: HomeViewModel,
    category: HomeCategory,
    currentCategory: HomeCategory,
    page: Int,
    pageCategoryState: CategoryContent,
    contentGridState: HomeFeedGridState,
    selectedPopularSubCategory: PopularSubCategory,
    onPageLoadMore: () -> Unit,
    activeSubPage: Boolean,
    extraTopPadding: Dp,
    pageWorkRunActive: Boolean,
    pageWorkVisible: Boolean,
    pageWorkCollectUpdates: Boolean,
    homeSettings: com.android.purebilibili.core.store.HomeSettings,
    homeListBottomPadding: Dp,
    listTopPadding: Dp,
    homeFeedCardLayout: HomeFeedCardLayout,
    cardWidthDp: Float,
    effectiveGridColumns: Int,
    downloadSelection: HomeDownloadSelection,
    benchmarkNativePagerActive: Boolean,
    isUserLoggedIn: Boolean,
    hasStoredSession: Boolean,
    tokenSessionRestored: Boolean,
    onHeaderNavigate: (com.android.purebilibili.navigation3.BiliPaiNavKey, HomeHeaderControl, () -> Boolean) -> Unit,
    pendingMemoryRecovery: HomeFeedMemorySnapshot?,
    onMemoryRecoveryConsumed: (String, Boolean) -> Unit,
    pageOnScreen: Boolean,
    homeNavigationReady: Boolean,
    visibleDuringNavigation: Boolean,
    homeFeedWorkAllowed: Boolean,
    homeVisualWorkActive: Boolean,
    homeFeedUnobscured: Boolean,
    foregroundSettling: Boolean,
    pagerState: androidx.compose.foundation.pager.PagerState,
    dissolvingVideos: kotlinx.collections.immutable.ImmutableSet<String>,
    followingMids: kotlinx.collections.immutable.ImmutableSet<Long>,
    showOnlineCount: Boolean,
    homeCoverRequestSpec: HomeCoverRequestSpec,
    homeCoverPreloadAllowed: Boolean,
    preloadAheadCount: Int,
    prewarmStartupVideo: suspend (VideoItem) -> Unit,
    wrappedOnVideoClick: (HomeVideoClickRequest) -> Unit,
    onHomeFeedUpClick: (Long) -> Unit,
    onLiveClickCallback: (Long, String, String) -> Unit,
    onLiveListClick: () -> Unit,
    onDismissVideoCallback: (VideoItem) -> Unit,
    onWatchLaterCallback: (String, Long) -> Unit,
    onDissolveCompleteCallback: (String) -> Unit,
    systemReduceMotion: Boolean,
    onLongPressCallback: ((VideoItem) -> Unit)?,
    displayMode: Int,
    cardAnimationEnabled: Boolean,
    isPageRefreshing: Boolean,
    refreshedCardKeys: kotlinx.coroutines.flow.Flow<Set<String>>?,
    cardMotionTier: com.android.purebilibili.core.ui.adaptive.MotionTier,
    cardTransitionEnabled: Boolean,
    isReturningFromVideoDetail: Boolean,
    isQuickReturningFromVideoDetail: Boolean,
    isDataSaverActive: Boolean,
    wallpaperTintEnabled: Boolean,
    settledShowHomeUpAvatars: Boolean,
    onHeroCarouselGestureActiveChange: (Boolean) -> Unit,
    openDrawerFromPager: (() -> Boolean)?,
    recommendOldContentAnchorBvid: String?,
    recommendOldContentStartIndex: Int?,
    hasRefreshDivider: Boolean,
    refreshLocator: HomeRefreshLocator?,
    onOldContentDividerClick: () -> Unit,
    onPopularSubCategoryChange: (PopularSubCategory) -> Unit,
    onWeeklySeriesClick: () -> Unit,
    onTodayWatchVideoClick: (VideoItem) -> Unit,
    reportFirstCardDraw: Modifier,
    initialSkeletonContent: (HomeFeedGridScope.() -> Unit)?,
) {
    val activeContent = pageWorkRunActive && activeSubPage
    val pageShowsHeroCarousel = shouldShowHomeHeroCarousel(
        enabled = homeSettings.homeHeroCarouselEnabled,
        category = category,
        itemCount = pageCategoryState.videos.size,
    )
    val pageContentPadding = PaddingValues(
        bottom = homeListBottomPadding + if (category == currentCategory && downloadSelection.active) 64.dp else 0.dp,
        start = homeFeedCardLayout.outerPaddingDp.dp,
        end = homeFeedCardLayout.outerPaddingDp.dp,
        top = resolveHomeFeedTopPaddingDp(
            reservedTopPaddingDp = listTopPadding.value,
            showHeroCarousel = pageShowsHeroCarousel,
        ).dp + extraTopPadding,
    )
    val onTodayWatchModeChange = remember(viewModel) { { mode: TodayWatchMode -> viewModel.switchTodayWatchMode(mode) } }
    val onTodayWatchStrategyChange = remember(viewModel) {
        { strategy: com.android.purebilibili.plugin.sdk.RecommendationStrategy ->
            viewModel.switchTodayWatchStrategy(strategy)
        }
    }
    val onTodayWatchCollapsedChange = remember(viewModel) { { collapsed: Boolean -> viewModel.setTodayWatchCollapsed(collapsed) } }
    val onTodayWatchRefresh = remember(viewModel) { { viewModel.refreshTodayWatchOnly() } }
    val onTodayWatchVideoDismiss: (VideoItem) -> Unit = remember(viewModel) {
        { video -> viewModel.dismissTodayWatchVideo(video, blockCreator = false) }
    }
    val onTodayWatchCreatorDismiss: (VideoItem) -> Unit = remember(viewModel) {
        { video -> viewModel.dismissTodayWatchVideo(video, blockCreator = true) }
    }
    val onTodayWatchUndoCreator: (Long) -> Unit = remember(viewModel) {
        { mid -> viewModel.undoTodayWatchDislikedCreator(mid) }
    }
    val onTodayWatchUndoVideo: (String) -> Unit = remember(viewModel) {
        { bvid -> viewModel.undoTodayWatchDislikedVideo(bvid) }
    }
    val onTodayWatchUndoKeyword: (String) -> Unit = remember(viewModel) {
        { keyword -> viewModel.undoTodayWatchDislikedKeyword(keyword) }
    }
    val onTodayWatchClearFeedback: () -> Unit = remember(viewModel) {
        { viewModel.clearTodayWatchNegativeFeedback() }
    }
    var guestLoginBannerDismissed by rememberSaveable { mutableStateOf(false) }

    HomeTodayWatchContentHost(viewModel, category, pageWorkCollectUpdates) { todayWatch ->
        HomeCategoryPageContent(
            category = category,
            benchmarkFeedAnchorEnabled = benchmarkNativePagerActive && category == HomeCategory.RECOMMEND,
            showGuestLoginBanner = shouldShowHomeGuestLoginBanner(
                category = category,
                isUserLoggedIn = isUserLoggedIn,
                hasStoredSession = hasStoredSession,
                isSessionRestored = tokenSessionRestored,
                dismissed = guestLoginBannerDismissed,
            ),
            onGuestLoginClick = {
                onHeaderNavigate(
                    com.android.purebilibili.navigation3.BiliPaiNavKey.Login,
                    HomeHeaderControl.AVATAR,
                ) { false }
            },
            onGuestLoginDismiss = { guestLoginBannerDismissed = true },
            categoryState = pageCategoryState,
            memoryRecovery = pendingMemoryRecovery,
            onMemoryRecoveryConsumed = onMemoryRecoveryConsumed,
            isActive = activeContent,
            pageOnScreen = pageOnScreen && pageWorkVisible,
            coverRequestsAllowed = homeNavigationReady,
            visibleDuringNavigation = visibleDuringNavigation && pageWorkVisible && homeFeedWorkAllowed,
            gridState = contentGridState,
            pageScrollInProgress = remember(pagerState) {
                derivedStateOf { pagerState.isScrollInProgress }
            },
            gridColumns = effectiveGridColumns,
            cardLayout = homeFeedCardLayout,
            cardWidthDp = cardWidthDp,
            contentPadding = pageContentPadding,
            dissolvingVideos = dissolvingVideos,
            followingMids = followingMids,
            showOnlineCount = showOnlineCount,
            coverRequestSpec = homeCoverRequestSpec,
            coverPreloadAllowed = activeContent && homeCoverPreloadAllowed && !foregroundSettling,
            coverPreloadAheadCount = preloadAheadCount,
            prewarmStartupVideo = prewarmStartupVideo.takeIf {
                activeContent && pageOnScreen && homeFeedWorkAllowed &&
                    homeVisualWorkActive && homeFeedUnobscured &&
                    !foregroundSettling && !isDataSaverActive
            },
            onVideoClick = wrappedOnVideoClick,
            onUpClick = onHomeFeedUpClick,
            onLiveClick = onLiveClickCallback,
            onOpenLiveHome = onLiveListClick,
            onLoadMore = onPageLoadMore,
            onRetryLoadMore = { viewModel.loadMore(category, selectedPopularSubCategory, retry = true) },
            onRetryRefresh = { viewModel.refresh(category, selectedPopularSubCategory) },
            onDismissVideo = { video -> onDismissVideoCallback(video) },
            onWatchLater = onWatchLaterCallback,
            onDissolveComplete = onDissolveCompleteCallback,
            dissolvePreset = homeSettings.cardRemovalDissolveMode.animationPreset,
            dissolveReflowEnabled = !systemReduceMotion,
            longPressCallback = onLongPressCallback,
            downloadSelection = downloadSelection.takeIf { category == currentCategory },
            displayMode = displayMode,
            singleColumnCardStyle = homeSettings.singleColumnCardStyle,
            cardAnimationEnabled = cardAnimationEnabled && !isPageRefreshing,
            refreshedCardKeys = refreshedCardKeys.takeIf { cardAnimationEnabled },
            cardMotionTier = cardMotionTier,
            cardTransitionEnabled = cardTransitionEnabled,
            isReturningFromVideoDetail = isReturningFromVideoDetail,
            isQuickReturningFromVideoDetail = isQuickReturningFromVideoDetail,
            smartVisualGuardEnabled = false,
            isDataSaverActive = isDataSaverActive,
            preferLowQualityCover = homeSettings.lowQualityHomeCoverInDataSaver,
            compactStatsOnCover = homeSettings.compactVideoStatsOnCover,
            showCoverGlassBadges = homeSettings.showHomeCoverGlassBadges,
            showInfoGlassBadges = false,
            badgeEffectMode = homeSettings.homeCardBadgeEffectMode,
            infoGlassMode = homeSettings.homeCardInfoGlassMode,
            wallpaperTintEnabled = wallpaperTintEnabled,
            wallpaperEffectMode = homeSettings.homeWallpaperEffectMode,
            showUpBadges = homeSettings.showHomeUpBadges,
            showUpAvatars = settledShowHomeUpAvatars,
            showPublishTime = homeSettings.showHomePublishTime,
            homeDurationStyle = homeSettings.homeDurationStyle,
            showFullVideoCardContent = homeSettings.showFullVideoCardContent,
            homeHeroCarouselEnabled = homeSettings.homeHeroCarouselEnabled,
            homeHeroCarouselAutoplayEnabled = homeSettings.homeHeroCarouselAutoplayEnabled,
            onHeroCarouselGestureActiveChange = onHeroCarouselGestureActiveChange,
            onOpenDrawerFromHeroSwipe = openDrawerFromPager,
            onGetPreviewUrl = { bvid, cid -> viewModel.getPreviewVideoUrl(bvid, cid) },
            oldContentAnchorBvid = recommendOldContentAnchorBvid.takeIf {
                hasRefreshDivider && category == HomeCategory.RECOMMEND
            },
            oldContentStartIndex = recommendOldContentStartIndex.takeIf {
                hasRefreshDivider && category == HomeCategory.RECOMMEND
            },
            refreshLocator = refreshLocator,
            onOldContentDividerClick = onOldContentDividerClick,
            todayWatchEnabled = todayWatch.enabled,
            todayWatchMode = todayWatch.mode,
            todayWatchPlan = todayWatch.plan,
            todayWatchLoading = todayWatch.loading,
            todayWatchError = todayWatch.error,
            todayWatchCollapsed = todayWatch.collapsed,
            todayWatchCardConfig = todayWatch.cardConfig,
            onTodayWatchModeChange = onTodayWatchModeChange,
            onTodayWatchStrategyChange = onTodayWatchStrategyChange,
            onTodayWatchCollapsedChange = onTodayWatchCollapsedChange,
            onTodayWatchRefresh = onTodayWatchRefresh,
            onTodayWatchUpClick = onHomeFeedUpClick,
            popularSubCategory = selectedPopularSubCategory,
            onPopularSubCategoryChange = onPopularSubCategoryChange,
            onWeeklySeriesClick = onWeeklySeriesClick,
            onTodayWatchVideoClick = onTodayWatchVideoClick,
            onTodayWatchVideoDismiss = onTodayWatchVideoDismiss,
            onTodayWatchCreatorDismiss = onTodayWatchCreatorDismiss,
            onTodayWatchUndoCreator = onTodayWatchUndoCreator,
            onTodayWatchUndoVideo = onTodayWatchUndoVideo,
            onTodayWatchUndoKeyword = onTodayWatchUndoKeyword,
            onTodayWatchClearFeedback = onTodayWatchClearFeedback,
            firstGridItemModifier = if (activeContent) reportFirstCardDraw else Modifier,
            initialSkeletonContent = initialSkeletonContent,
        )
    }
}

/** 热门子分页与悬浮切换栏独立成顶层组合函数，避免扩大 HomeScreen 主方法的寄存器压力。 */
@Composable
private fun rememberHomeInitialSkeletonContent(
    showInitialSkeleton: Boolean,
    animated: Boolean,
    category: HomeCategory,
    homeSettings: com.android.purebilibili.core.store.HomeSettings,
    effectiveGridColumns: Int,
    wallpaperTintEnabled: Boolean,
    isDataSaverActive: Boolean,
    homeFeedCoverAspectRatio: Float,
    homeFeedCardLayout: HomeFeedCardLayout,
    useRegularHomeGrid: Boolean,
    displayMode: Int,
): (HomeFeedGridScope.() -> Unit)? {
    val skeletonPulseState = if (showInitialSkeleton) {
        rememberHomeFeedSkeletonPulseState(animated = animated)
    } else {
        remember { mutableStateOf(0f) }
    }
    return remember(
        showInitialSkeleton,
        category,
        homeSettings.homeHeroCarouselEnabled,
        effectiveGridColumns,
        wallpaperTintEnabled,
        homeSettings.homeWallpaperEffectMode,
        isDataSaverActive,
        homeFeedCoverAspectRatio,
        homeFeedCardLayout,
        useRegularHomeGrid,
        displayMode,
        homeSettings.compactVideoStatsOnCover,
        homeSettings.showHomePublishTime,
        homeSettings.singleColumnCardStyle,
        skeletonPulseState,
    ) {
        if (!showInitialSkeleton) return@remember null
        {
            if (category == HomeCategory.RECOMMEND && homeSettings.homeHeroCarouselEnabled) {
                item(
                    key = "home_hero_carousel_skeleton",
                    contentType = "home_hero_carousel_skeleton",
                    fullLine = true,
                ) {
                    HomeFeedHeroCarouselSkeleton(
                        pulse = { skeletonPulseState.value },
                    )
                }
            }
            val skeletonItemCount = effectiveGridColumns * 5
            items(
                count = skeletonItemCount,
                key = { it },
                contentType = { "home_feed_skeleton_card" },
            ) {
                HomeFeedSkeletonCard(
                    modifier = animateItemModifier(),
                    pulse = { skeletonPulseState.value },
                    wallpaperTintEnabled = wallpaperTintEnabled,
                    wallpaperEffectMode = homeSettings.homeWallpaperEffectMode,
                    isDataSaverActive = isDataSaverActive,
                    coverAspectRatio = homeFeedCoverAspectRatio,
                    compactMetadata = homeFeedCardLayout.compactMetadata,
                    compactStatsOnCover = homeSettings.compactVideoStatsOnCover || homeFeedCardLayout.compactStatsOnCover,
                    titleMinLines = if (useRegularHomeGrid) homeFeedCardLayout.titleMaxLines else homeFeedCardLayout.titleMinLines,
                    showPublishTime = homeSettings.showHomePublishTime,
                    compactCornerFooter = displayMode != 1,
                    storyStyle = displayMode == 1,
                    storyHorizontalPadding = homeFeedCardLayout.storyCardHorizontalPaddingDp.dp,
                    cardCornerRadiusDp = homeFeedCardLayout.cardCornerOverrideDp,
                    horizontal = useHorizontalSingleColumnCard(
                        effectiveGridColumns,
                        homeSettings.singleColumnCardStyle,
                    ) && displayMode != 1,
                )
            }
        }
    }
}

@Composable
private fun BoxScope.HomeChromeOverlayHost(
    viewModel: HomeViewModel,
    user: UserState,
    isTopLevelActive: Boolean,
    pageOnScreen: Boolean,
    drawerMounted: Boolean,
    homeFeedUnobscured: Boolean,
    isHomeAvatarDrawerEnabled: Boolean,
    activeHeaderDepthClock: com.android.purebilibili.core.ui.transition.VideoCardTransitionClock?,
    videoCardTransitionBackgroundState: com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundState,
    homeHeaderVisibilityState: MutableTransitionState<Boolean>,
    messageBadgeMode: kotlinx.coroutines.flow.Flow<com.android.purebilibili.core.store.UnreadBadgeMode>,
    topTabEntries: List<HomeTopTabEntry>,
    localizedTopTabLabels: List<String>,
    topTabKeys: List<String>,
    displayedTabIndex: Int,
    pagerState: androidx.compose.foundation.pager.PagerState,
    headerOffsetProvider: () -> Float,
    collapseSearchOnScroll: Boolean,
    collapseTabsOnScroll: Boolean,
    openHomeDrawer: () -> Unit,
    onHeaderNavigate: (com.android.purebilibili.navigation3.BiliPaiNavKey, HomeHeaderControl, () -> Boolean) -> Unit,
    headerReturn: HomeHeaderReturn?,
    selectHomeTopTab: (Int) -> Unit,
    requestHomeScrollToTop: () -> Unit,
    onPartitionClick: () -> Unit,
    readyHomeHaze: HazeState?,
    headerUsesHomeHaze: Boolean,
    isRefreshing: Boolean,
    readyHomeMiuixBackdrop: MiuixBackdrop?,
    effectiveHomeSettings: com.android.purebilibili.core.store.HomeSettings,
    homeSettings: com.android.purebilibili.core.store.HomeSettings,
    topTabsCollapsedForHeader: Boolean,
    returnTabRevealFraction: Float?,
    motionTier: com.android.purebilibili.core.ui.adaptive.MotionTier,
    isFeedScrollInProgress: Boolean,
    isHeaderTransitionRunning: Boolean,
    forceLowBlurBudget: Boolean,
    homeInteractionMotionBudget: HomeInteractionMotionBudget,
    homeUiSkinDecoration: HomeUiSkinDecoration?,
    listTopPadding: Dp,
    homeListBottomPadding: Dp,
    isLiquidGlassEnabled: Boolean,
    isHeaderBlurEnabled: Boolean,
    isBottomBarBlurEnabled: Boolean,
    sleepReminderBackdrop: MiuixBackdrop?,
    refreshDeltaTipBackdrop: MiuixBackdrop?,
    pinchHudBackdrop: MiuixBackdrop?,
    refreshPillBackdrop: MiuixBackdrop?,
    homeLiquidGlassTuning: LiquidGlassTuning,
    sleepReminderBannerVisibleState: MutableState<Boolean>,
    sleepReminderBannerHeightPxState: MutableIntState,
    refreshDeltaTipText: MutableState<String?>,
    refreshDeltaTipVisibility: MutableTransitionState<Boolean>,
    isPinchPillVisible: Boolean,
    effectiveGridColumns: Int,
    refreshUndoVisible: Boolean,
    refreshUndoDismissed: Boolean,
    onDismissRefreshUndo: () -> Unit,
    refreshNewItemsKey: Long,
    refreshLocatorVisible: Boolean,
    currentCategory: HomeCategory,
    downloadSelection: HomeDownloadSelection,
    onDownloadClick: () -> Unit,
    targetVideoItemState: MutableState<VideoItem?>,
    pendingVideoShare: MutableState<com.android.purebilibili.feature.video.share.VideoSharePayload?>,
    wrappedOnVideoClick: (HomeVideoClickRequest) -> Unit,
    onDismissVideoCallback: (VideoItem) -> Unit,
    homeChromeBlurEnabled: Boolean,
) {
    val headerDepthDensity = LocalDensity.current
    val navigationSharedSources = com.android.purebilibili.navigation3.LocalNavigationSharedContainerSources.current
    val settingsContainerOwner = com.android.purebilibili.feature.settings.LocalSettingsContainerOwner.current
    val homeHeaderContentHeightPx = remember { FloatArray(1) }
    DisposableEffect(navigationSharedSources, settingsContainerOwner) {
        if (navigationSharedSources == null || settingsContainerOwner == null) {
            onDispose { }
        } else {
            val provider: () -> com.android.purebilibili.feature.settings.SharedContainerChromeOcclusionBounds = {
                val headerVisible = homeHeaderVisibilityState.targetState || homeHeaderVisibilityState.currentState
                val topPx = if (headerVisible) {
                    homeHeaderContentHeightPx[0].coerceAtLeast(0f)
                } else {
                    0f
                }
                com.android.purebilibili.feature.settings.SharedContainerChromeOcclusionBounds(
                    topOcclusionPx = topPx,
                )
            }
            navigationSharedSources.registerOwnerOcclusionProvider(settingsContainerOwner, provider)
            onDispose {
                navigationSharedSources.unregisterOwnerOcclusionProvider(settingsContainerOwner, provider)
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (activeHeaderDepthClock != null) {
                    Modifier.videoCardTransitionOverlayDepthEffect(
                        progressProvider = videoCardTransitionBackgroundState.progressProvider,
                        blurProgressProvider = { activeHeaderDepthClock.depthProgress() },
                        realtimeBlurEnabledProvider = videoCardTransitionBackgroundState.realtimeBlurEnabledProvider,
                        phaseProvider = { activeHeaderDepthClock.phase },
                        motionTierProvider = videoCardTransitionBackgroundState.motionTierProvider,
                        sourceBoundsProvider = videoCardTransitionBackgroundState.sourceBoundsProvider,
                        scaleReductionProvider = {
                            resolveVideoCardTransitionBackgroundScaleReduction(
                                resolveVideoCardTransitionBackgroundSource(
                                    videoCardTransitionBackgroundState.sourceRouteProvider(),
                                ),
                            )
                        },
                        densityProvider = { headerDepthDensity.density },
                    )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.TopStart,
    ) {
        BottomBarMatchedDockVisibility(
            visibleState = homeHeaderVisibilityState,
            edge = BottomBarMatchedDockEdge.TOP,
            enterFadeDurationMillis = 255,
            exitFadeDurationMillis = 160,
        ) {
            HomeUnreadBadgeUpdates(viewModel.messageUnreadCount, messageBadgeMode) { messageUnreadDisplay ->
                val avatarTarget = when (resolveHomeAvatarAction(user.isLogin, isHomeAvatarDrawerEnabled)) {
                    HomeAvatarAction.OPEN_DRAWER -> null
                    HomeAvatarAction.OPEN_PROFILE -> com.android.purebilibili.navigation3.BiliPaiNavKey.Profile
                    HomeAvatarAction.OPEN_LOGIN -> com.android.purebilibili.navigation3.BiliPaiNavKey.Login
                }
                val headerContext = LocalContext.current
                val liveTabUnifiedSearch by remember(headerContext) {
                    com.android.purebilibili.core.store.home.HomeSettingsStore.observeLiveTabUnifiedSearch(headerContext)
                }.collectAsStateWithLifecycle(initialValue = false)
                val searchEntry = resolveHomeTopTabEntryOrNull(topTabEntries, pagerState.currentPage)
                val searchTarget = if (!liveTabUnifiedSearch &&
                    searchEntry is HomeTopTabEntry.Category &&
                    shouldEmbedLivePageInHomeTopTab(searchEntry.category)
                ) {
                    com.android.purebilibili.navigation3.BiliPaiNavKey.LiveSearch
                } else {
                    com.android.purebilibili.navigation3.BiliPaiNavKey.Search()
                }
                HomeHeader(
                    headerOffsetProvider = headerOffsetProvider,
                    isHeaderCollapseEnabled = collapseSearchOnScroll,
                    isTopTabsAutoCollapseEnabled = collapseTabsOnScroll,
                    isTopTabsManualCollapseEnabled = false,
                    user = user,
                    avatarTarget = avatarTarget,
                    searchTarget = searchTarget,
                    onOpenDrawer = openHomeDrawer,
                    onNavigate = onHeaderNavigate,
                    headerReturn = headerReturn,
                    headerActive = isTopLevelActive && pageOnScreen && !drawerMounted,
                    topRightUnreadCount = messageUnreadDisplay,
                    topCategories = localizedTopTabLabels,
                    topCategoryKeys = topTabKeys,
                    categoryIndex = displayedTabIndex,
                    onCategorySelected = selectHomeTopTab,
                    onCategoryReselected = requestHomeScrollToTop,
                    onPartitionClick = onPartitionClick,
                    hazeState = readyHomeHaze.takeIf { headerUsesHomeHaze },
                    isRefreshing = isRefreshing,
                    pullProgress = 0f,
                    pagerState = pagerState,
                    miuixBackdrop = readyHomeMiuixBackdrop,
                    homeSettings = effectiveHomeSettings,
                    topTabsVisible = !effectiveHomeSettings.hideTopTabs,
                    topTabsCollapsed = topTabsCollapsedForHeader,
                    returnTabRevealFraction = returnTabRevealFraction,
                    onTopTabsCollapsedChange = {},
                    motionTier = motionTier,
                    isScrolling = isFeedScrollInProgress,
                    isTransitionRunning = isHeaderTransitionRunning,
                    forceLowBlurBudget = forceLowBlurBudget,
                    interactionBudget = homeInteractionMotionBudget,
                    uiSkinDecoration = homeUiSkinDecoration,
                    onContentHeightPxChanged = { homeHeaderContentHeightPx[0] = it },
                )
            }
        }
    }

    HomeSleepReminderHost(
        visibleInChrome = isTopLevelActive && pageOnScreen && homeFeedUnobscured,
        listTopPadding = listTopPadding,
        isLiquidGlassEnabled = isLiquidGlassEnabled,
        isHeaderBlurEnabled = isHeaderBlurEnabled,
        isBottomBarBlurEnabled = isBottomBarBlurEnabled,
        backdrop = sleepReminderBackdrop,
        hazeState = readyHomeHaze.takeIf { headerUsesHomeHaze },
        liquidGlassTuning = homeLiquidGlassTuning,
        bannerVisibleState = sleepReminderBannerVisibleState,
        bannerHeightPxState = sleepReminderBannerHeightPxState,
    )

    HomeRefreshDeltaTip(
        text = refreshDeltaTipText,
        visibilityState = refreshDeltaTipVisibility,
        listTopPadding = listTopPadding,
        isLiquidGlassEnabled = isLiquidGlassEnabled,
        isHeaderBlurEnabled = isHeaderBlurEnabled,
        isBottomBarBlurEnabled = isBottomBarBlurEnabled,
        backdrop = refreshDeltaTipBackdrop,
        liquidGlassTuning = homeLiquidGlassTuning,
        extraTopPaddingPx = sleepReminderBannerHeightPxState,
    )

    GridPinchColumnHudPill(
        visible = isPinchPillVisible,
        columns = effectiveGridColumns,
        backdrop = pinchHudBackdrop,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = listTopPadding + AppSpacingTokens.Small),
    )

    if (homeSettings.homeRefreshUndoVisible) {
        HomeRefreshUndoHost(
            undoVisible = refreshUndoVisible,
            undoDismissed = refreshUndoDismissed,
            refreshNewItemsKey = refreshNewItemsKey,
            homeListBottomPadding = homeListBottomPadding,
            oldContentLocatorVisible = refreshLocatorVisible && currentCategory == HomeCategory.RECOMMEND,
            backdrop = refreshPillBackdrop,
            onUndo = viewModel::undoRefresh,
            onUndoDismiss = onDismissRefreshUndo,
        )
    }

    androidx.compose.runtime.key(downloadSelection) {
        HomeBatchDownloadHost(
            selection = downloadSelection,
            pageActive = isTopLevelActive,
            onOpenDownloads = onDownloadClick,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = homeListBottomPadding),
        )
    }

    HomeVideoPreviewHost(
        viewModel = viewModel,
        downloadSelection = downloadSelection,
        targetVideoItemState = targetVideoItemState,
        pendingVideoShare = pendingVideoShare,
        currentCategory = currentCategory,
        onVideoClick = wrappedOnVideoClick,
        onDismissVideoCallback = onDismissVideoCallback,
        hazeState = readyHomeHaze,
        miuixBackdrop = readyHomeMiuixBackdrop,
        backgroundBlurEnabled = homeChromeBlurEnabled,
    )
}

@Composable
private fun HomePopularPagerContent(
    viewModel: HomeViewModel,
    popularSubCategory: PopularSubCategory,
    popularGridStates: Map<PopularSubCategory, HomeFeedGridState>,
    onPopularSubCategoryChange: (PopularSubCategory) -> Unit,
    onLoadMoreCallback: () -> Unit,
    pageActive: Boolean,
    pageCollectUpdates: Boolean,
    downloadSelectionActive: Boolean,
    homeTopPagerSwipeEnabled: Boolean,
    subBarHorizontalPadding: Dp,
    listTopPadding: Dp,
    embeddedPageTopPaddingProvider: () -> Dp,
    renderPage: @Composable (
        CategoryContent,
        HomeFeedGridState,
        PopularSubCategory,
        () -> Unit,
        Boolean,
        Dp,
    ) -> Unit,
) {
    val density = LocalDensity.current
    val isLiquidGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
    val homeChromeRecordingAllowed = LocalChromeBackdropRecordingAllowed.current
    val hasHomeWallpaperBackdrop = LocalHomeWallpaperBackdrop.current != null
    val subCategories = PopularSubCategory.entries
    val popularPager = rememberPagerState(initialPage = popularSubCategory.ordinal) {
        subCategories.size
    }
    LaunchedEffect(popularPager, popularSubCategory) {
        if (popularPager.settledPage != popularSubCategory.ordinal ||
            popularPager.currentPageOffsetFraction != 0f
        ) {
            animatePagerSelection(popularPager, popularSubCategory.ordinal)
        }
    }
    LaunchedEffect(popularPager, viewModel) {
        snapshotFlow { popularPager.settledPage.takeUnless { popularPager.isScrollInProgress } }
            .filterNotNull()
            .distinctUntilChanged()
            .drop(1)
            .collect { viewModel.switchPopularSubCategory(subCategories[it]) }
    }
    val popularMotionGroup = rememberNavigationControlMotionGroup()
    var popularSubBarHeightPx by remember { mutableIntStateOf(0) }
    val popularSubBarExtraTopPadding = with(density) {
        if (popularSubBarHeightPx > 0) {
            popularSubBarHeightPx.toDp() + AppSpacingTokens.ExtraSmall
        } else {
            AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Small
        }
    }
    val popularIndicatorPositionProvider = remember(popularPager) {
        { popularPager.currentPage + popularPager.currentPageOffsetFraction }
    }
    val popularScrollInProgressProvider = remember(popularPager) {
        { popularPager.isScrollInProgress }
    }
    val backdropBaseColor = if (hasHomeWallpaperBackdrop) {
        Color.Unspecified
    } else {
        AppSurfaceTokens.chromeBackground()
    }
    val popularSubBarBackdropSource = if (isLiquidGlassEnabled && !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()) {
        rememberChromeBackdropSource(
            isolateContentDrawing = true,
            recordingEnabled = homeChromeRecordingAllowed && pageActive,
            backdropBackground = backdropBaseColor,
        )
    } else null
    val readyPopularSubBarBackdrop = popularSubBarBackdropSource?.takeIf {
        pageActive && it.isReady
    }?.backdrop
    CompositionLocalProvider(LocalNavigationControlMotionGroup provides popularMotionGroup) {
        Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
            AppHorizontalPager(
                state = popularPager,
                pageSpacing = AppSpacingTokens.Medium,
                userScrollEnabled = false,
                modifier = Modifier
                    .fillMaxSize()
                    .then(popularSubBarBackdropSource?.modifier ?: Modifier)
                    .verticalPriorityHorizontalPagerSwipe(
                        state = popularPager,
                        enabled = pageActive && !downloadSelectionActive,
                        yieldAtPageBoundary = homeTopPagerSwipeEnabled,
                    ),
                key = { subCategories[it].name },
            ) { subPage ->
                val subCategory = subCategories[subPage]
                val subCategoryStateFlow = remember(viewModel, subCategory) {
                    viewModel.getPopularCategoryState(subCategory)
                }
                val visible = rememberHomePagerPageVisible(popularPager, subPage)
                val subCategoryState by subCategoryStateFlow.collectAsHomeFeedState(pageCollectUpdates && visible)
                renderPage(
                    subCategoryState,
                    popularGridStates.getValue(subCategory),
                    subCategory,
                    onLoadMoreCallback,
                    subCategory == popularSubCategory && popularPager.settledPage == subPage &&
                        !popularPager.isScrollInProgress,
                    popularSubBarExtraTopPadding,
                )
            }
            val categoryMotion = if (popularSubCategory == PopularSubCategory.WEEKLY) {
                rememberSystemWindowControlNeighborModifier()
            } else Modifier
            PopularSubCategorySegmentedControl(
                selectedSubCategory = popularSubCategory,
                onSubCategoryChange = onPopularSubCategoryChange,
                indicatorPositionProvider = popularIndicatorPositionProvider,
                isScrollInProgressProvider = popularScrollInProgressProvider,
                contentBackdrop = readyPopularSubBarBackdrop,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = listTopPadding)
                    .graphicsLayer {
                        translationY = with(density) {
                            (embeddedPageTopPaddingProvider() - listTopPadding).toPx()
                        }
                    }
                    .onSizeChanged { popularSubBarHeightPx = it.height }
                    .then(categoryMotion)
                    .padding(horizontal = subBarHorizontalPadding, vertical = AppSpacingTokens.None),
            )
        }
    }
}

@Composable
private fun HomeFeedFeedbackEffects(
    viewModel: HomeViewModel,
    bulletinController: AppBulletinController?,
    context: Context,
    snackbarHostState: SnackbarHostState,
    onWatchLaterClick: () -> Unit,
    currentCategory: HomeCategory,
) {
    LaunchedEffect(viewModel, bulletinController, context) {
        viewModel.watchLaterAddedEvents.collect {
            val addedMessage = context.getString(com.android.purebilibili.R.string.watch_later_added_toast)
            val viewAction = context.getString(com.android.purebilibili.R.string.watch_later_view_action)
            if (bulletinController != null) {
                bulletinController.show(
                    message = addedMessage,
                    tone = com.android.purebilibili.core.ui.components.AppBulletinTone.Success,
                    leadingIcon = Icons.Outlined.PlaylistPlay,
                    actionLabel = viewAction,
                    onAction = onWatchLaterClick,
                )
            } else {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = addedMessage,
                    actionLabel = viewAction,
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    onWatchLaterClick()
                }
            }
        }
    }
    //  [埋点] 页面浏览追踪
    LaunchedEffect(Unit) {
        com.android.purebilibili.core.util.AnalyticsHelper.logScreenView("HomeScreen")
    }

    //  [埋点] 分类切换追踪
    LaunchedEffect(currentCategory) {
        com.android.purebilibili.core.util.AnalyticsHelper.logCategoryView(
            categoryName = currentCategory.label,
            categoryId = currentCategory.tid
        )
    }
}

@Composable
private fun HomeSystemBarsEffect(
    view: View,
    context: Context,
    isTopLevelActive: Boolean,
    useDarkStatusBarIcons: Boolean,
    isLightBackground: Boolean,
    hideGlobalStatusBar: Boolean,
) {
    if (!view.isInEditMode && shouldApplyHomeSystemBars(isTopLevelActive)) {
        LaunchedEffect(view, isTopLevelActive, useDarkStatusBarIcons, isLightBackground, hideGlobalStatusBar) {
            val window = (context as? android.app.Activity)?.window ?: return@LaunchedEffect
            val insetsController = androidx.core.view.WindowCompat.getInsetsController(window, view)
            //  根据背景亮度设置状态栏/导航栏图标颜色。
            //  [关键] 图标明暗必须在系统栏隐藏时也照常写入：从沉浸播放页返回的瞬间
            //  系统栏尚未恢复可见，若因此跳过，insets 恢复不会触发重组，图标会停留
            //  在上一页的明暗（浅色模式下白色图标压白底不可见）。隐藏时写入不可见，
            //  且沉浸页面的 effect 会在自己的重组中重新 assert，无竞争副作用。
            if (insetsController.isAppearanceLightStatusBars != useDarkStatusBarIcons) {
                insetsController.isAppearanceLightStatusBars = useDarkStatusBarIcons
            }
            if (insetsController.isAppearanceLightNavigationBars != isLightBackground) {
                insetsController.isAppearanceLightNavigationBars = isLightBackground
            }
            //  沉浸式播放覆盖层（小窗全屏播放等）隐藏系统栏期间，首页不得抢权恢复
            //  系统栏可见性/滑出行为，否则会打断播放器的沉浸；覆盖层退出时会通过
            //  快照自行还原。仅 show() 与 behavior 需要这层守卫。
            val barVisibilityType = if (hideGlobalStatusBar) {
                androidx.core.view.WindowInsetsCompat.Type.navigationBars()
            } else {
                androidx.core.view.WindowInsetsCompat.Type.systemBars()
            }
            val systemBarsVisible = androidx.core.view.ViewCompat.getRootWindowInsets(view)
                ?.isVisible(barVisibilityType) ?: true
            if (!systemBarsVisible) return@LaunchedEffect
            com.android.purebilibili.core.ui.showSystemBarsRespectingGlobalPolicy(
                insetsController = insetsController,
                hideGlobalStatusBar = hideGlobalStatusBar,
            )
            com.android.purebilibili.core.ui.setWindowStatusBarColor(window, android.graphics.Color.TRANSPARENT)
            //  [修复] 导航栏也设为透明，确保底栏隐藏时手势区域沉浸
            com.android.purebilibili.core.ui.setWindowNavigationBarColor(window, android.graphics.Color.TRANSPARENT)
        }
    }
}

@Composable
private fun HomeBottomBarScrollEffect(
    currentCategory: HomeCategory,
    popularSubCategory: PopularSubCategory,
    bottomBarVisibilityMode: SettingsManager.BottomBarVisibilityMode,
    useSideNavigation: Boolean,
    homeFeedWorkAllowed: Boolean,
    useRegularHomeGrid: Boolean,
    setBottomBarVisible: (Boolean) -> Unit,
    gridStates: Map<HomeCategory, HomeFeedGridState>,
    popularGridStates: Map<PopularSubCategory, HomeFeedGridState>,
    returnState: HomeReturnState,
) {
    //  [新增] 滚动方向检测逻辑
    LaunchedEffect(
        currentCategory,
        popularSubCategory,
        bottomBarVisibilityMode,
        useSideNavigation,
        homeFeedWorkAllowed,
        useRegularHomeGrid,
    ) {
        if (!homeFeedWorkAllowed) return@LaunchedEffect
        resolveHomeBottomBarBaseVisibility(
            useSideNavigation = useSideNavigation,
            mode = bottomBarVisibilityMode
        )?.let { isVisible ->
            setBottomBarVisible(isVisible)
            return@LaunchedEffect
        }

        // 向下浏览时隐藏模式：监听滚动方向
        val currentGridState = if (currentCategory == HomeCategory.POPULAR) {
            popularGridStates[popularSubCategory]
        } else {
            gridStates[currentCategory]
        } ?: return@LaunchedEffect
        var previousScrollState = HomeBottomBarScrollState(
            firstVisibleItem = currentGridState.firstVisibleItemIndex,
            scrollOffset = currentGridState.firstVisibleItemScrollOffset
        )
        // 滚动中 snapshotFlow 每帧都会重算；只有跨过采样门槛的帧才推进序号并结算，
        // 避免列表滚动全程每帧跑一次 reduce 与 Pair 分配（见 shouldEmitBottomBarScrollSample）。
        var lastEmittedState = previousScrollState
        var emittedSampleSequence = 0L
        snapshotFlow {
            val firstVisibleItem = currentGridState.firstVisibleItemIndex
            val scrollOffset = currentGridState.firstVisibleItemScrollOffset
            if (shouldEmitBottomBarScrollSample(
                    previousEmittedItem = lastEmittedState.firstVisibleItem,
                    previousEmittedOffset = lastEmittedState.scrollOffset,
                    firstVisibleItem = firstVisibleItem,
                    scrollOffset = scrollOffset,
                )
            ) {
                lastEmittedState = HomeBottomBarScrollState(firstVisibleItem, scrollOffset)
                emittedSampleSequence += 1L
            }
            emittedSampleSequence
        }
        .collect { _ ->
            val scrollUpdate = reduceHomeBottomBarListScroll(
                previousState = previousScrollState,
                firstVisibleItem = lastEmittedState.firstVisibleItem,
                scrollOffset = lastEmittedState.scrollOffset,
                isVideoNavigating = returnState.videoNavigationInProgress,
                contentInteractionRestored = returnState.contentInteractionRestored
            )

            previousScrollState = scrollUpdate.state
            when (scrollUpdate.visibilityIntent) {
                BottomBarVisibilityIntent.SHOW -> setBottomBarVisible(true)
                BottomBarVisibilityIntent.HIDE -> setBottomBarVisible(false)
                null -> Unit
            }
        }
    }
}

@Composable
private fun HomeDrawerHost(
    isHomeDrawerEnabled: Boolean,
    bottomBarVisibleBeforeDrawer: Boolean?,
    bottomBarVisible: Boolean,
    homeListBottomPadding: Dp,
    drawerState: DrawerState,
    isDrawerStateOpenOrOpening: Boolean,
    isHeaderBlurEnabled: Boolean,
    user: UserState,
    onLogout: (() -> Unit)?,
    onProfileClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onLikedVideosClick: () -> Unit,
    onBangumiClick: (Int) -> Unit,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onInboxClick: () -> Unit,
    onListenVideoClick: () -> Unit = {},
    onSettingsClick: () -> Unit,
    onDrawerProfileClick: (Dp) -> Unit,
    onAccountSwitchClick: (() -> Unit)?,
    drawerItemOrder: List<String> = com.android.purebilibili.feature.home.components.DEFAULT_HOME_DRAWER_ITEM_ORDER_IDS,
    drawerHiddenItems: Set<String> = emptySet(),
    onSaveDrawerMenuConfig: ((List<String>, Set<String>) -> Unit)? = null,
    readyHomeHaze: HazeState?,
    readyHomeMiuixBackdrop: MiuixBackdrop?,
    isLiquidGlassEnabled: Boolean,
    homeLiquidGlassTuning: LiquidGlassTuning,
    homeUiSkinDecoration: HomeUiSkinDecoration?,
    content: @Composable () -> Unit,
) {
    if (isHomeDrawerEnabled) {
        val shouldReserveDrawerBottomOverlay = bottomBarVisibleBeforeDrawer == true || bottomBarVisible
        val drawerBottomOverlayHeight = if (shouldReserveDrawerBottomOverlay) {
            homeListBottomPadding
        } else {
            AppSpacingTokens.None
        }
        AppModalNavigationDrawer(
            drawerState = drawerState,
            // 关闭时由头像或分页边界发起打开，抽屉宿主只处理打开后的拖动。
            gesturesEnabled = isDrawerStateOpenOrOpening,
            scrimColor = MaterialTheme.colorScheme.scrim.copy(
                alpha = resolveHomeDrawerScrimAlpha(isHeaderBlurEnabled),
            ),
            drawerContent = {
                MineSideDrawer(
                    drawerState = drawerState,
                    user = user,
                    onLogout = resolveHomeDrawerLogoutAction(
                        onLogout = onLogout,
                        onProfileClick = onProfileClick
                    ),
                    onHistoryClick = onHistoryClick,
                    onFavoriteClick = onFavoriteClick,
                    onLikedVideosClick = onLikedVideosClick,
                    onBangumiClick = { onBangumiClick(1) },
                    onDownloadClick = onDownloadClick,
                    onWatchLaterClick = onWatchLaterClick,
                    onInboxClick = onInboxClick,
                    onListenVideoClick = onListenVideoClick,
                    onSettingsClick = onSettingsClick,
                    onProfileClick = onDrawerProfileClick,
                    onAccountSwitchClick = onAccountSwitchClick,
                    drawerItemOrder = drawerItemOrder,
                    drawerHiddenItems = drawerHiddenItems,
                    onSaveDrawerMenuConfig = onSaveDrawerMenuConfig,
                    hazeState = readyHomeHaze,
                    isBlurEnabled = isHeaderBlurEnabled,
                    bottomOverlayHeight = drawerBottomOverlayHeight,
                    miuixBackdrop = readyHomeMiuixBackdrop,
                    liquidGlassEnabled = isLiquidGlassEnabled,
                    liquidGlassTuning = homeLiquidGlassTuning,
                    skinBackgroundImagePath = homeUiSkinDecoration?.sideBackgroundImagePath,
                    skinBottomTrimImagePath = homeUiSkinDecoration?.sideBottomTrimImagePath,
                    skinBackgroundTint = homeUiSkinDecoration?.sideBackgroundTint,
                )
            }
        ) {
            content()
        }
    } else {
        content()
    }
}

@Composable
private fun BoxScope.HomeFeedActionOverlays(
    pendingNotInterestedVideoState: MutableState<VideoItem?>,
    pendingQuickFilterFeedbackState: MutableState<QuickContentFilterTarget?>,
    editingQuickFilterTargetState: MutableState<QuickContentFilterTarget?>,
    confirmNotInterested: (VideoItem, RecommendationFeedbackReason) -> Unit,
    showLocalSnackbar: Boolean,
    snackbarHostState: SnackbarHostState,
) {
    var pendingNotInterestedVideo by pendingNotInterestedVideoState
    var pendingQuickFilterFeedback by pendingQuickFilterFeedbackState
    var editingQuickFilterTarget by editingQuickFilterTargetState

    val video = pendingNotInterestedVideo
    if (video != null) {
        val reasons = resolveHomeNotInterestedReasons(video)
        HomeNotInterestedReasonSheet(
            video = video,
            reasons = reasons,
            onReasonSelected = { reason ->
                confirmNotInterested(video, reason)
            },
            onQuickFilterClick = {
                val defaultReason = reasons.firstOrNull()
                if (defaultReason != null) {
                    confirmNotInterested(video, defaultReason)
                } else {
                    pendingNotInterestedVideo = null
                }
                pendingQuickFilterFeedback = null
                editingQuickFilterTarget = com.android.purebilibili.feature.plugin.QuickContentFilterTarget.fromVideo(video)
            },
            onDismissRequest = {
                pendingNotInterestedVideo = null
            }
        )
    }
    com.android.purebilibili.feature.plugin.QuickContentFilterHost(
        pendingFeedback = pendingQuickFilterFeedback,
        onDismissFeedback = { pendingQuickFilterFeedback = null },
        editingTarget = editingQuickFilterTarget,
        onOpenEditor = { editingQuickFilterTarget = it },
        onDismissEditor = { editingQuickFilterTarget = null },
        modifier = Modifier.align(Alignment.BottomCenter),
    )
    if (showLocalSnackbar) {
        val homeSnackbarBottomPadding = com.android.purebilibili.core.ui.LocalBottomBarContentPadding.current
        com.android.purebilibili.core.ui.components.AppSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .padding(bottom = homeSnackbarBottomPadding),
        )
    }
}

@Composable
private fun HomeForegroundAutoRefreshEffect(
    viewModel: HomeViewModel,
    isTopLevelActive: Boolean,
    pageOnScreen: Boolean,
    homeFeedWorkAllowed: Boolean,
    isReturningFromVideoDetail: Boolean,
    videoCardReturnGestureInProgress: Boolean,
    settledRefreshEntry: () -> HomeTopTabEntry?,
    displayedTabEntryFromState: () -> HomeTopTabEntry?,
    currentCategory: HomeCategory,
    popularSubCategory: PopularSubCategory,
) {
    LaunchedEffect(
        viewModel,
        isTopLevelActive,
        pageOnScreen,
        homeFeedWorkAllowed,
        isReturningFromVideoDetail,
        videoCardReturnGestureInProgress,
        settledRefreshEntry(),
        displayedTabEntryFromState(),
        currentCategory,
        popularSubCategory,
    ) {
        viewModel.foregroundAutoRefreshDeadlineElapsedMs.collect { deadline ->
            if (deadline == null) return@collect
            if (isReturningFromVideoDetail || videoCardReturnGestureInProgress) {
                viewModel.clearPendingForegroundAutoRefresh()
                return@collect
            }
            if (!isTopLevelActive || !pageOnScreen) return@collect
            val entry = settledRefreshEntry() ?: return@collect
            if (entry != displayedTabEntryFromState()) return@collect
            val category = resolveForegroundAutoRefreshCategory(entry)
            if (category == null) {
                viewModel.clearPendingForegroundAutoRefresh()
                return@collect
            }
            if (category != currentCategory) return@collect
            viewModel.consumePendingForegroundAutoRefresh(
                nowElapsedMs = android.os.SystemClock.elapsedRealtime(),
                isTopLevelActive = isTopLevelActive,
                pageOnScreen = pageOnScreen,
                homeFeedWorkAllowed = homeFeedWorkAllowed,
                isReturningFromVideoDetail = isReturningFromVideoDetail,
                videoCardReturnGestureInProgress = videoCardReturnGestureInProgress,
                category = category,
                popularSubCategory = popularSubCategory,
            )
        }
    }
}

@Composable
private fun HomeOldContentRevealEffect(
    viewModel: HomeViewModel,
    currentCategory: HomeCategory,
    refreshNewItemsKey: Long,
    recommendOldContentAnchorBvid: String?,
    recommendOldContentRevealKey: Long,
    useRegularHomeGrid: Boolean,
    homeFeedWorkAllowed: Boolean,
    homeVisualWorkActive: Boolean,
    homeRefreshTipVisible: Boolean,
    gridStates: Map<HomeCategory, HomeFeedGridState>,
) {
    val refreshNewItemsCount by viewModel.refreshNewItemsCount.collectAsStateWithLifecycle()
    // 仅在推荐页检测“刷新后是否已下滑”，用于激活旧内容分割线
    LaunchedEffect(
        currentCategory,
        refreshNewItemsKey,
        refreshNewItemsCount,
        recommendOldContentAnchorBvid,
        recommendOldContentRevealKey,
        useRegularHomeGrid,
        homeFeedWorkAllowed,
        homeVisualWorkActive,
        homeRefreshTipVisible,
    ) {
        if (!homeFeedWorkAllowed || !homeVisualWorkActive) return@LaunchedEffect
        if (currentCategory != HomeCategory.RECOMMEND) return@LaunchedEffect
        if (!homeRefreshTipVisible) return@LaunchedEffect
        if ((refreshNewItemsCount ?: 0) <= 0) return@LaunchedEffect
        val targetKey = refreshNewItemsKey
        if (targetKey <= 0L || recommendOldContentRevealKey == targetKey) return@LaunchedEffect

        val anchorBvid = recommendOldContentAnchorBvid ?: return@LaunchedEffect
        val recommendState = gridStates[HomeCategory.RECOMMEND] ?: return@LaunchedEffect
        viewModel.getCategoryState(HomeCategory.RECOMMEND)
            .mapFlow { content ->
                content.videos.indexOfFirst { it.bvid == anchorBvid } to
                    resolveHomeCategoryVideoGridKeys(content.videos)
            }
            .distinctUntilChanged()
            .collectLatest { (anchorIndex, videoKeys) ->
                if (anchorIndex <= 0) return@collectLatest
                val videoIndicesByKey = videoKeys.withIndex().associate { it.value to it.index }
                snapshotFlow {
                    // Grid indices also include chrome, carousel and divider rows.
                    recommendState.anyVisibleItem { key ->
                        (videoIndicesByKey[key] ?: -1) >= anchorIndex
                    }
                }.first { it }
                viewModel.markRecommendOldContentDividerRevealed(targetKey)
            }
    }
}

@Stable
private class HomeWallpaperBackdropState(
    val backgroundColor: Color,
    val isLightBackground: Boolean,
    val useDarkStatusBarIcons: Boolean,
    val homeWallpaperBackdropAppearance: HomeWallpaperBackdropAppearance,
    val rootOwnsMovingWallpaper: Boolean,
    val globalWallpaperBackdrop: com.android.purebilibili.core.ui.blur.ChromeBackdropSource?,
    val usesLocalWallpaperCardBacking: Boolean,
    val wallpaperTransform: com.android.purebilibili.core.ui.wallpaper.WallpaperTransform,
    val localCardWallpaperPalette: WallpaperPalette?,
    val homeWallpaperBackdropSource: com.android.purebilibili.core.ui.blur.ChromeBackdropSource?,
    val readyHomeWallpaperBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
)

@Composable
private fun rememberHomeWallpaperBackdropState(
    context: android.content.Context,
    homeUiSkinDecoration: com.android.purebilibili.feature.home.components.HomeUiSkinDecoration?,
    uiSkinState: com.android.purebilibili.core.plugin.skin.UiSkinState,
    homeWallpaperUri: String,
    homeWallpaperIsStatic: Boolean,
    homeWallpaperSelection: com.android.purebilibili.core.store.home.HomeWallpaperSelection,
    homeWallpaperViewport: IntSize,
    wallpaperPalette: WallpaperPalette?,
    homeSettings: com.android.purebilibili.core.store.HomeSettings,
    isDataSaverActive: Boolean,
    isTablet: Boolean,
    currentCategory: HomeCategory,
    isTopLevelActive: Boolean,
    homeVisualWorkActive: Boolean,
): HomeWallpaperBackdropState {
    val backgroundColor = AppSurfaceTokens.chromeBackground()
    val isLightBackground = remember(backgroundColor) { backgroundColor.luminance() > 0.5f }
    val sampledTopSkinLuminance by com.android.purebilibili.core.plugin.skin.rememberSkinRegionLuminance(
        filePath = homeUiSkinDecoration?.topAtmosphereImagePath,
        topFraction = 0f,
        bottomFraction = 0.28f,
    )
    val useDarkStatusBarIcons = remember(
        homeUiSkinDecoration,
        isLightBackground,
        sampledTopSkinLuminance,
        uiSkinState.tonePolicy,
    ) {
        val fgTint = homeUiSkinDecoration?.topForegroundTint ?: Color.Unspecified
        resolveHomeStatusBarDarkIcons(
            hasTopSkinArtwork = !homeUiSkinDecoration?.topAtmosphereImagePath.isNullOrBlank(),
            skinColorMode = homeUiSkinDecoration?.colorMode,
            topSkinTintIsLight = homeUiSkinDecoration?.topAtmosphereTint?.luminance()?.let { it > 0.5f }
                ?: isLightBackground,
            defaultBackgroundIsLight = isLightBackground,
            sampledTopArtworkLuminance = sampledTopSkinLuminance,
            skinForegroundLuminance = if (fgTint != Color.Unspecified) fgTint.luminance() else null,
            tonePolicy = uiSkinState.tonePolicy,
        )
    }
    val homeWallpaperBackdropAppearance = remember(
        homeWallpaperUri,
        homeSettings.homeWallpaperEffectMode,
        homeSettings.homeWallpaperCustomBlurDp,
        homeSettings.homeWallpaperDimPercent,
        isLightBackground,
        isDataSaverActive,
    ) {
        resolveHomeWallpaperBackdropAppearance(
            hasWallpaper = homeWallpaperUri.isNotBlank(),
            effectMode = homeSettings.homeWallpaperEffectMode,
            isDarkTheme = !isLightBackground,
            isDataSaverActive = isDataSaverActive,
            customBlurRadiusDp = homeSettings.homeWallpaperCustomBlurDp,
            customDimPercent = homeSettings.homeWallpaperDimPercent,
        )
    }
    val rootOwnsMovingWallpaper = LocalRootOwnsMovingWallpaper.current &&
        LocalGlobalWallpaperBackdropVisible.current && LocalGlobalWallpaperUri.current == homeWallpaperUri
    val globalWallpaperBackdrop = if (
        LocalGlobalWallpaperBackdropVisible.current && LocalGlobalWallpaperUri.current == homeWallpaperUri
    ) LocalGlobalWallpaperBackdropSource.current else null
    val usesLocalWallpaperCardBacking =
        (homeSettings.homeCardDynamicTintEnabled || homeSettings.homeCardFixedBlurEnabled ||
            homeSettings.homeCardFrostedGlassEnabled) &&
            homeWallpaperBackdropAppearance.visible &&
            homeWallpaperIsStatic &&
            globalWallpaperBackdrop == null
    val wallpaperTransform = if (isTablet) {
        homeWallpaperSelection.tabletTransform
    } else homeWallpaperSelection.mobileTransform
    val localCardWallpaperRequest = if (
        usesLocalWallpaperCardBacking && homeWallpaperViewport != IntSize.Zero &&
        wallpaperPalette?.blurredViewport?.viewport?.let { it != homeWallpaperViewport } == true
    ) {
        WallpaperPaletteRequest(
            uri = homeWallpaperUri,
            viewport = homeWallpaperViewport,
            transform = wallpaperTransform,
            baseColor = backgroundColor,
            includeBlurredViewport = true,
        )
    } else null
    var localCardWallpaperPalette by remember(localCardWallpaperRequest) { mutableStateOf<WallpaperPalette?>(null) }
    LaunchedEffect(context, localCardWallpaperRequest, isTopLevelActive, homeVisualWorkActive) {
        if (localCardWallpaperRequest != null && isTopLevelActive && homeVisualWorkActive) {
            kotlinx.coroutines.delay(140)
            localCardWallpaperPalette = WallpaperPaletteStore.loadWallpaperPalette(context, localCardWallpaperRequest)
        }
    }
    val effectiveCardWallpaperPalette = localCardWallpaperPalette ?: wallpaperPalette
    val hasCachedLocalCardBlur = homeWallpaperViewport != IntSize.Zero &&
        effectiveCardWallpaperPalette?.blurredViewport?.viewport == homeWallpaperViewport
    val capturesPopularTabWallpaper =
        homeWallpaperBackdropAppearance.visible && homeWallpaperIsStatic && globalWallpaperBackdrop == null &&
            currentCategory == HomeCategory.POPULAR &&
            com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled &&
            com.android.purebilibili.core.ui.blur.shouldAllowHomeChromeLiquidGlass(Build.VERSION.SDK_INT)
    // 卡片已命中缓存模糊底图时不再重复录制整屏本地壁纸源；热门页玻璃仅按需保留。
    val shouldCaptureHomeWallpaperBackdrop = capturesPopularTabWallpaper ||
        (usesLocalWallpaperCardBacking && !hasCachedLocalCardBlur &&
            Build.VERSION.SDK_INT >= 31 && !isDataSaverActive)
    val homeWallpaperBackdropSource = if (shouldCaptureHomeWallpaperBackdrop) {
        key(homeWallpaperUri) {
            rememberChromeBackdropSource(
                recordingEnabled = isTopLevelActive && homeVisualWorkActive &&
                    LocalChromeBackdropRecordingAllowed.current,
                rasterizeContent = true,
            )
        }
    } else null
    val readyHomeWallpaperBackdrop =
        (homeWallpaperBackdropSource ?: globalWallpaperBackdrop)?.takeIf { it.isReady }?.backdrop
    return HomeWallpaperBackdropState(
        backgroundColor = backgroundColor,
        isLightBackground = isLightBackground,
        useDarkStatusBarIcons = useDarkStatusBarIcons,
        homeWallpaperBackdropAppearance = homeWallpaperBackdropAppearance,
        rootOwnsMovingWallpaper = rootOwnsMovingWallpaper,
        globalWallpaperBackdrop = globalWallpaperBackdrop,
        usesLocalWallpaperCardBacking = usesLocalWallpaperCardBacking,
        wallpaperTransform = wallpaperTransform,
        localCardWallpaperPalette = localCardWallpaperPalette,
        homeWallpaperBackdropSource = homeWallpaperBackdropSource,
        readyHomeWallpaperBackdrop = readyHomeWallpaperBackdrop,
    )
}

@Stable
private class HomeTopChromeMetricsState(
    val isHeaderVisibleState: MutableState<Boolean>,
    val topTabStyle: com.android.purebilibili.feature.home.components.TopTabVisualState,
    val topChromeMaterialMode: com.android.purebilibili.feature.home.components.TopTabMaterialMode,
    val homeTopPresetStyle: com.android.purebilibili.feature.home.components.HomeTopPresetStyle,
    val searchBarHeightDp: Dp,
    val searchToTabsSpacingDp: Dp,
    val tabRowHeightDp: Dp,
    val floatingDockLift: Dp,
    val listTopPadding: Dp,
    val searchCollapseDistancePx: Float,
    val headerCollapseMode: com.android.purebilibili.core.store.HomeHeaderCollapseMode,
    val homeBarHideType: com.android.purebilibili.core.store.HomeBarHideType,
    val collapseSearchOnScroll: Boolean,
    val collapseTabsOnScroll: Boolean,
    val isAnyHeaderCollapseEnabled: Boolean,
    val headerAutoCollapseDistancePx: Float,
    val embeddedPageTopPadding: State<Dp>,
)

@Composable
private fun rememberHomeTopChromeMetricsState(
    isBottomBarFloating: Boolean,
    isHeaderBlurEnabled: Boolean,
    homePerformanceConfig: HomePerformanceConfig,
    progressiveTopBlurEnabled: Boolean,
    topChromePolicy: com.android.purebilibili.core.ui.AppTopChromePolicy,
    homeSettings: com.android.purebilibili.core.store.HomeSettings,
    effectiveHomeSettings: com.android.purebilibili.core.store.HomeSettings,
    appUiStyle: com.android.purebilibili.core.theme.AppUiStyle,
    statusBarHeight: Dp,
    density: androidx.compose.ui.unit.Density,
    headerScrollState: HomeHeaderScrollState,
    headerOffsetProvider: () -> Float,
    pendingMemoryRecovery: HomeFeedMemorySnapshot?,
): HomeTopChromeMetricsState {
    val isHeaderVisibleState = rememberSaveable { mutableStateOf(true) }
    val topTabStyle = remember(
        isBottomBarFloating,
        isHeaderBlurEnabled,
        homePerformanceConfig.topBarLiquidGlassEnabled,
    ) {
        resolveTopTabStyle(
            isBottomBarFloating = isBottomBarFloating,
            isBottomBarBlurEnabled = isHeaderBlurEnabled,
            isLiquidGlassEnabled = homePerformanceConfig.topBarLiquidGlassEnabled,
        )
    }
    val topChromeMaterialMode = remember(
        isHeaderBlurEnabled,
        homePerformanceConfig.topBarLiquidGlassEnabled,
        progressiveTopBlurEnabled,
    ) {
        resolveHomeTopChromeMaterialMode(
            isHeaderBlurEnabled = isHeaderBlurEnabled,
            isBottomBarBlurEnabled = false,
            isLiquidGlassEnabled = homePerformanceConfig.topBarLiquidGlassEnabled,
            isProgressiveTopBlurEnabled = progressiveTopBlurEnabled,
        )
    }
    val homeTopPresetStyle = remember(topChromePolicy, homeSettings.topTabLabelMode) {
        resolveHomeTopPresetStyle(topChromePolicy, homeSettings.topTabLabelMode)
    }
    val homeTopSearchMetrics = resolveHomeTopSearchRowMetrics(
        configuredHeight = if (appUiStyle == com.android.purebilibili.core.theme.AppUiStyle.MIUIX &&
            !homeSettings.homeSearchGlassEnabled
        ) maxOf(homeTopPresetStyle.searchBarHeight, top.yukonga.miuix.kmp.basic.SearchBarDefaults.InputFieldMinHeight)
            else homeTopPresetStyle.searchBarHeight,
        configuredTabsSpacing = homeTopPresetStyle.searchToTabsSpacing,
        bottomBarSearchEnabled = homeSettings.isBottomBarSearchEnabled,
        hideTopTabs = effectiveHomeSettings.hideTopTabs,
        keepTopSearch = homeSettings.keepHomeTopSearchWithBottomSearch,
    )
    val searchBarHeightDp = homeTopSearchMetrics.height
    val searchToTabsSpacingDp = homeTopSearchMetrics.tabsSpacing
    val tabRowHeightDp = resolveEffectiveHomeTabRowHeight(
        hideTopTabs = effectiveHomeSettings.hideTopTabs,
        defaultTabRowHeight = if (topTabStyle.floating) {
            homeTopPresetStyle.tabRowHeightFloating
        } else {
            homeTopPresetStyle.tabRowHeightDocked
        },
    )
    val searchCollapseDistanceDp = resolveHomeTopSearchScrollDistance(
        searchBarHeight = searchBarHeightDp,
        searchToTabsSpacing = searchToTabsSpacingDp,
        extraSpacing = homeTopPresetStyle.searchCollapseExtraSpacing,
        hideTopTabs = effectiveHomeSettings.hideTopTabs,
    )
    val floatingDockLift = if (effectiveHomeSettings.hideTopTabs) {
        AppSpacingTokens.None
    } else {
        resolveHomeTopTabYOffsetDp(topTabStyle.floating).dp
    }
    val chromeHeight = resolveEffectiveHomeTopChromeHeight(
        hideTopTabs = effectiveHomeSettings.hideTopTabs,
        useUnifiedPanel = homeTopPresetStyle.useUnifiedPanel,
        searchBarHeight = searchBarHeightDp,
        tabRowHeight = tabRowHeightDp,
        unifiedPanelInnerPadding = homeTopPresetStyle.unifiedPanelInnerPadding,
        searchToTabsSpacing = searchToTabsSpacingDp,
    )
    val legacyTopChromeSafetyGap = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S) {
        AppSpacingTokens.Medium
    } else {
        AppSpacingTokens.None
    }
    val listTopPadding = statusBarHeight + chromeHeight +
        (if (effectiveHomeSettings.hideTopTabs) {
            AppSpacingTokens.Small
        } else {
            homeTopPresetStyle.tabsToContentSpacing + floatingDockLift -
                resolveHomeTabsToContentTighteningDp(appUiStyle, homePerformanceConfig.topBarLiquidGlassEnabled)
        }).coerceAtLeast(AppSpacingTokens.None) +
        legacyTopChromeSafetyGap
    val searchCollapseDistancePx = with(density) { searchCollapseDistanceDp.toPx() }
    val headerCollapseMode = resolveHomeRecommendationHeaderCollapseMode(
        homeHeaderCollapseMode = homeSettings.homeHeaderCollapseMode,
    )
    val homeBarHideType = homeSettings.homeBarHideType
    val collapseSearchOnScroll = headerCollapseMode.collapseSearch
    val collapseTabsOnScroll = headerCollapseMode.collapseTabs
    val isAnyHeaderCollapseEnabled = headerCollapseMode.hasAnyCollapse
    var appliedHeaderCollapseMode by rememberSaveable {
        mutableStateOf(homeSettings.homeHeaderCollapseMode)
    }
    LaunchedEffect(headerCollapseMode) {
        if (appliedHeaderCollapseMode != homeSettings.homeHeaderCollapseMode) {
            headerScrollState.setOffsetImmediately(0f)
            headerScrollState.tabsCollapsed = false
            appliedHeaderCollapseMode = homeSettings.homeHeaderCollapseMode
        }
    }
    val tabRowHeightPx = with(density) { tabRowHeightDp.toPx() }
    val headerAutoCollapseDistancePx = resolveHomeHeaderAutoCollapseDistancePx(
        isAnyHeaderCollapseEnabled = isAnyHeaderCollapseEnabled,
        collapseTabsOnScroll = collapseTabsOnScroll,
        searchCollapseDistancePx = searchCollapseDistancePx,
        tabRowHeightPx = tabRowHeightPx,
    )
    LaunchedEffect(pendingMemoryRecovery?.id, headerCollapseMode, headerAutoCollapseDistancePx) {
        val saved = pendingMemoryRecovery ?: return@LaunchedEffect
        headerScrollState.setOffsetImmediately(
            (saved.headerOffsetDp * density.density).coerceIn(-headerAutoCollapseDistancePx, 0f),
        )
        headerScrollState.tabsCollapsed = saved.tabsCollapsed && collapseTabsOnScroll
    }
    val embeddedPageTopPadding = rememberHomeEmbeddedPageTopPadding(
        expandedTopPadding = listTopPadding,
        statusBarHeight = statusBarHeight,
        tabRowHeight = tabRowHeightDp,
        tabsCollapsed = headerScrollState.tabsCollapsed,
        headerOffsetProvider = headerOffsetProvider,
    )
    return HomeTopChromeMetricsState(
        isHeaderVisibleState = isHeaderVisibleState,
        topTabStyle = topTabStyle,
        topChromeMaterialMode = topChromeMaterialMode,
        homeTopPresetStyle = homeTopPresetStyle,
        searchBarHeightDp = searchBarHeightDp,
        searchToTabsSpacingDp = searchToTabsSpacingDp,
        tabRowHeightDp = tabRowHeightDp,
        floatingDockLift = floatingDockLift,
        listTopPadding = listTopPadding,
        searchCollapseDistancePx = searchCollapseDistancePx,
        headerCollapseMode = headerCollapseMode,
        homeBarHideType = homeBarHideType,
        collapseSearchOnScroll = collapseSearchOnScroll,
        collapseTabsOnScroll = collapseTabsOnScroll,
        isAnyHeaderCollapseEnabled = isAnyHeaderCollapseEnabled,
        headerAutoCollapseDistancePx = headerAutoCollapseDistancePx,
        embeddedPageTopPadding = embeddedPageTopPadding,
    )
}

@Stable
private class HomeChromeBackdropAndRefreshState(
    val refreshDeltaTipVisibility: MutableTransitionState<Boolean>,
    val sleepReminderBannerVisibleState: MutableState<Boolean>,
    val sleepReminderBannerHeightPxState: MutableIntState,
    val sleepReminderNeedsBackdrop: Boolean,
    val refreshDeltaTipNeedsBackdrop: Boolean,
    val pinchHudNeedsBackdrop: Boolean,
    val refreshUndoNeedsBackdrop: Boolean,
    val homeMiuixBackdropSource: com.android.purebilibili.core.ui.blur.ChromeBackdropSource?,
    val recordHomeChromeBackdrop: Boolean,
    val readyHomeMiuixBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    val hazeState: dev.chrisbanes.haze.HazeState?,
    val headerUsesHomeHaze: Boolean,
    val recordHomeHaze: Boolean,
    val readyHomeHaze: dev.chrisbanes.haze.HazeState?,
    val refreshUndoVisible: Boolean,
    val refreshUndoDismissedState: MutableState<Boolean>,
    val hasRefreshDivider: Boolean,
    val refreshLocatorDismissedState: MutableState<Boolean>,
    val refreshLocatorVisible: Boolean,
    val locatorNeedsBackdrop: Boolean,
    val videoPreviewPeekSession: VideoPreviewPeekSession,
)

@Composable
private fun rememberHomeChromeBackdropAndRefreshState(
    viewModel: HomeViewModel,
    refreshDeltaTipText: MutableState<String?>,
    isTopLevelActive: Boolean,
    pageOnScreen: Boolean,
    homeFeedUnobscured: Boolean,
    rootOwnsMovingWallpaper: Boolean,
    dockRequestsBackdrop: Boolean,
    dockRequestsHaze: Boolean,
    isPinchPillVisible: Boolean,
    shouldCaptureHomeChromeBackdrop: Boolean,
    headerNeedsBackdrop: Boolean,
    drawerMounted: Boolean,
    isLiquidGlassEnabled: Boolean,
    previewNeedsBackdrop: Boolean,
    cardTransitionEnabled: Boolean,
    systemReduceMotion: Boolean,
    videoCardTransitionBackgroundState: com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundState,
    currentCategory: HomeCategory,
    popularSubCategory: PopularSubCategory,
    homeFeedUpdatesAllowed: Boolean,
    appUiStyle: com.android.purebilibili.core.theme.AppUiStyle,
    progressiveTopBlurEnabled: Boolean,
    isHeaderBlurEnabled: Boolean,
    topChromeMaterialMode: com.android.purebilibili.feature.home.components.TopTabMaterialMode,
    headerMounted: Boolean,
    homeSettings: com.android.purebilibili.core.store.HomeSettings,
    refreshNewItemsKey: Long,
    recommendOldContentRevealKey: Long,
    recommendOldContentAnchorBvid: String?,
    recommendOldContentStartIndex: Int?,
    targetVideoItem: VideoItem?,
): HomeChromeBackdropAndRefreshState {
    val refreshDeltaTipVisible by remember { derivedStateOf { refreshDeltaTipText.value != null } }
    val refreshDeltaTipVisibility = remember { MutableTransitionState(false) }
    refreshDeltaTipVisibility.targetState = refreshDeltaTipVisible
    val sleepReminderBannerVisibleState = remember { mutableStateOf(false) }
    val sleepReminderBannerHeightPxState = remember { mutableIntStateOf(0) }
    val sleepReminderOverlayGlassEnabled = refreshOverlayGlassEnabled()
    val sleepReminderNeedsBackdrop by remember(
        sleepReminderOverlayGlassEnabled,
        isTopLevelActive,
        pageOnScreen,
        homeFeedUnobscured,
    ) {
        derivedStateOf {
            sleepReminderOverlayGlassEnabled &&
                isTopLevelActive && pageOnScreen && homeFeedUnobscured &&
                sleepReminderBannerVisibleState.value
        }
    }
    val refreshDeltaTipNeedsBackdrop = refreshOverlayGlassEnabled() &&
        isTopLevelActive && pageOnScreen && homeFeedUnobscured &&
        (refreshDeltaTipVisibility.currentState || refreshDeltaTipVisibility.targetState)
    val refreshUndoVisible = homeSettings.homeRefreshUndoVisible &&
        currentCategory == HomeCategory.RECOMMEND && viewModel.undoAvailable.collectAsStateWithLifecycle().value
    val refreshUndoDismissedState = remember(refreshNewItemsKey, homeSettings.homeRefreshUndoVisible) {
        mutableStateOf(false)
    }
    val refreshUndoNeedsBackdrop = refreshOverlayGlassEnabled() &&
        isTopLevelActive && pageOnScreen && homeFeedUnobscured &&
        refreshUndoVisible && !refreshUndoDismissedState.value
    val pinchHudNeedsBackdrop = refreshOverlayGlassEnabled() && isPinchPillVisible
    val hasRefreshDivider = shouldShowRecommendOldContentDivider(
        currentCategory = HomeCategory.RECOMMEND,
        refreshNewItemsKey = refreshNewItemsKey,
        revealedRefreshKey = recommendOldContentRevealKey,
        anchorBvid = recommendOldContentAnchorBvid,
        oldContentStartIndex = recommendOldContentStartIndex,
        refreshTipVisible = homeSettings.homeRefreshTipVisible,
    )
    val refreshLocatorDismissedState = rememberSaveable(refreshNewItemsKey) { mutableStateOf(false) }
    val refreshLocatorVisible = homeSettings.refreshLocatorButtonVisible &&
        hasRefreshDivider && !refreshLocatorDismissedState.value
    val locatorNeedsBackdrop = currentCategory == HomeCategory.RECOMMEND &&
        refreshLocatorVisible && isTopLevelActive && pageOnScreen && homeFeedUnobscured &&
        refreshOverlayGlassEnabled() && !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    val mountHomeChromeBackdrop = locatorNeedsBackdrop || shouldCaptureHomeChromeBackdrop || refreshDeltaTipNeedsBackdrop ||
        sleepReminderNeedsBackdrop || pinchHudNeedsBackdrop || refreshUndoNeedsBackdrop
    val homeChromeRecordingAllowed = LocalChromeBackdropRecordingAllowed.current
    val progressiveHeader = progressiveTopBlurEnabled && !isHeaderBlurEnabled
    val recordHeader = headerNeedsBackdrop && com.android.purebilibili.core.ui.blur.chromeBackdropAllowed(progressiveHeader)
    val recordOverlays = homeChromeRecordingAllowed && (
        (drawerMounted && isLiquidGlassEnabled) || previewNeedsBackdrop || refreshDeltaTipNeedsBackdrop || locatorNeedsBackdrop ||
            sleepReminderNeedsBackdrop || pinchHudNeedsBackdrop || refreshUndoNeedsBackdrop
        )
    val keepRecordingBackdropForDock = shouldKeepHomeBackdropRecordingForDock(
        dockRequestsBackdrop = dockRequestsBackdrop,
        mountHomeChromeBackdrop = mountHomeChromeBackdrop,
        homeChromeRecordingAllowed = homeChromeRecordingAllowed,
        isTopLevelActive = isTopLevelActive,
        pageOnScreen = pageOnScreen,
        homeFeedUnobscured = homeFeedUnobscured,
        rootOwnsMovingWallpaper = rootOwnsMovingWallpaper,
    )
    val recordHomeChromeBackdrop = mountHomeChromeBackdrop &&
        (recordHeader || recordOverlays || keepRecordingBackdropForDock)
    val rasterizeHomeChromeBackdrop by remember(
        isLiquidGlassEnabled, cardTransitionEnabled, systemReduceMotion,
        recordHomeChromeBackdrop, homeChromeRecordingAllowed, videoCardTransitionBackgroundState,
    ) {
        derivedStateOf {
            com.android.purebilibili.core.ui.transition.shouldRasterizeVideoCardChromeBackdrop(
                liquidGlassEnabled = isLiquidGlassEnabled,
                cardTransitionEnabled = cardTransitionEnabled,
                reduceMotion = systemReduceMotion,
                // 仅为保持顶栏连续而开放采样时，不额外启用全屏离屏纹理。
                recordingAllowed = recordHomeChromeBackdrop && homeChromeRecordingAllowed,
                exposure = videoCardTransitionBackgroundState.exposureProvider(),
            )
        }
    }
    val homeMiuixBackdropSource = if (mountHomeChromeBackdrop) {
        rememberChromeBackdropSource(
            isolateContentDrawing = true,
            progressiveTopBlur = progressiveHeader,
            recordingEnabled = recordHomeChromeBackdrop,
            rasterizeContent = rasterizeHomeChromeBackdrop,
        )
    } else null
    val chromeCategoryStateFlow = remember(viewModel, currentCategory, popularSubCategory) {
        if (currentCategory == HomeCategory.POPULAR) {
            viewModel.getPopularCategoryState(popularSubCategory)
        } else {
            viewModel.getCategoryState(currentCategory)
        }
    }
    val chromeContentReady by chromeCategoryStateFlow.collectHomeChromeContentReady(
        homeFeedUpdatesAllowed && recordHomeChromeBackdrop,
    )
    val readyHomeMiuixBackdrop = homeMiuixBackdropSource?.takeIf {
        chromeContentReady && it.canDrawTopChrome
    }?.backdrop
    val shouldCaptureHomeHaze = shouldCaptureHomeChromeBackdrop &&
        com.android.purebilibili.feature.home.components.shouldUseOfficialMd3HomeTopToolbar(
            uiStyle = appUiStyle,
            liquidGlassEnabled = isLiquidGlassEnabled,
        ) && (!progressiveTopBlurEnabled || isHeaderBlurEnabled)
    val hazeState = if (shouldCaptureHomeHaze &&
        shouldAllowRenderEffectBackedHazeEffect(Build.VERSION.SDK_INT) &&
        !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    ) {
        rememberRecoverableHazeState(initialBlurEnabled = true)
    } else null
    val headerUsesHomeHaze =
        topChromeMaterialMode != com.android.purebilibili.feature.home.components.TopTabMaterialMode.PLAIN &&
            !progressiveTopBlurEnabled
    val keepRecordingHazeForDock = shouldKeepHomeHazeRecordingForDock(
        dockRequestsHaze = dockRequestsHaze,
        hasHomeHazeState = hazeState != null,
        homeChromeRecordingAllowed = homeChromeRecordingAllowed,
        isTopLevelActive = isTopLevelActive,
        pageOnScreen = pageOnScreen,
        homeFeedUnobscured = homeFeedUnobscured,
        rootOwnsMovingWallpaper = rootOwnsMovingWallpaper,
    )
    val recordHomeHaze = homeChromeRecordingAllowed && (
        (headerMounted && headerUsesHomeHaze) || (drawerMounted && isHeaderBlurEnabled) ||
            previewNeedsBackdrop || keepRecordingHazeForDock
        )
    val readyHomeHaze = hazeState?.takeIf { recordHomeHaze && recoverableBlurEnabled(it) }
    val videoPreviewPeekSession = remember { VideoPreviewPeekSession() }
    LaunchedEffect(targetVideoItem) {
        if (targetVideoItem == null) {
            videoPreviewPeekSession.reset()
        }
    }
    return HomeChromeBackdropAndRefreshState(
        refreshDeltaTipVisibility = refreshDeltaTipVisibility,
        sleepReminderBannerVisibleState = sleepReminderBannerVisibleState,
        sleepReminderBannerHeightPxState = sleepReminderBannerHeightPxState,
        sleepReminderNeedsBackdrop = sleepReminderNeedsBackdrop,
        refreshDeltaTipNeedsBackdrop = refreshDeltaTipNeedsBackdrop,
        pinchHudNeedsBackdrop = pinchHudNeedsBackdrop,
        refreshUndoNeedsBackdrop = refreshUndoNeedsBackdrop,
        homeMiuixBackdropSource = homeMiuixBackdropSource,
        recordHomeChromeBackdrop = recordHomeChromeBackdrop,
        readyHomeMiuixBackdrop = readyHomeMiuixBackdrop,
        hazeState = hazeState,
        headerUsesHomeHaze = headerUsesHomeHaze,
        recordHomeHaze = recordHomeHaze,
        readyHomeHaze = readyHomeHaze,
        refreshUndoVisible = refreshUndoVisible,
        refreshUndoDismissedState = refreshUndoDismissedState,
        hasRefreshDivider = hasRefreshDivider,
        refreshLocatorDismissedState = refreshLocatorDismissedState,
        refreshLocatorVisible = refreshLocatorVisible,
        locatorNeedsBackdrop = locatorNeedsBackdrop,
        videoPreviewPeekSession = videoPreviewPeekSession,
    )
}

@Composable
private fun HomeChromeOverlayScrollBridge(
    activeGridState: HomeFeedGridState?,
    pagerState: androidx.compose.foundation.pager.PagerState,
    pagerCoordinator: HomePagerCoordinator,
    topTabEntries: List<HomeTopTabEntry>,
    subscriptionListState: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState,
    subscriptionArticleOpen: Boolean,
    subscriptionArticleScrolling: Boolean,
    isTopLevelActive: Boolean,
    globalFeedScrollInProgress: MutableState<Boolean>,
    headerScrollState: HomeHeaderScrollState,
    collapseTabsOnScroll: Boolean,
    videoCardClock: com.android.purebilibili.core.ui.transition.VideoCardTransitionClock?,
    homeFeedOwnsVideoCardSnapshot: Boolean,
    homeHeaderVisibilityState: MutableTransitionState<Boolean>,
    content: @Composable (
        isFeedScrollInProgress: Boolean,
        isHeaderTransitionRunning: Boolean,
        homeInteractionMotionBudget: HomeInteractionMotionBudget,
        topTabsCollapsedForHeader: Boolean,
        returnTabRevealFraction: Float?,
        activeHeaderDepthClock: com.android.purebilibili.core.ui.transition.VideoCardTransitionClock?,
    ) -> Unit,
) {
    val isFeedScrollInProgress by remember(
        activeGridState,
        pagerState,
        topTabEntries,
        subscriptionListState,
        subscriptionArticleOpen,
        subscriptionArticleScrolling,
    ) {
        derivedStateOf {
            if (resolveHomeTopTabEntryOrNull(topTabEntries, pagerState.currentPage) == HomeTopTabEntry.Subscriptions) {
                if (subscriptionArticleOpen) subscriptionArticleScrolling
                else subscriptionListState.isScrollInProgress
            } else activeGridState?.isScrollInProgress == true
        }
    }
    if (isTopLevelActive) {
        SideEffect {
            globalFeedScrollInProgress.value = isFeedScrollInProgress
        }
    }
    DisposableEffect(isTopLevelActive) {
        if (!isTopLevelActive) {
            globalFeedScrollInProgress.value = false
        }
        onDispose {
            if (isTopLevelActive) {
                globalFeedScrollInProgress.value = false
            }
        }
    }
    val homeInteractionMotionBudget = resolveHomeInteractionMotionBudget(
        isPagerScrolling = pagerState.isScrollInProgress,
        isProgrammaticPageSwitchInProgress = pagerCoordinator.isSwitching,
        isFeedScrolling = isFeedScrollInProgress,
    )
    val isHeaderTransitionRunning by remember(pagerState, headerScrollState, isFeedScrollInProgress) {
        derivedStateOf {
            resolveHomeHeaderTransitionRunning(
                isFeedScrolling = isFeedScrollInProgress,
                isPagerScrolling = pagerState.isScrollInProgress,
                isHeaderSettleAnimating = headerScrollState.isSettling,
            )
        }
    }
    TrackJankStateFlag(
        stateName = "home:header_transition",
        isActive = isHeaderTransitionRunning,
    )
    val topTabsCollapsedForHeader = if (collapseTabsOnScroll) {
        headerScrollState.tabsCollapsed
    } else {
        false
    }
    val activeHeaderDepthClock = videoCardClock?.takeIf {
        !homeFeedOwnsVideoCardSnapshot && it.phase != VideoCardTransitionBackgroundPhase.IDLE &&
            (homeHeaderVisibilityState.currentState || homeHeaderVisibilityState.targetState)
    }
    content(
        isFeedScrollInProgress,
        isHeaderTransitionRunning,
        homeInteractionMotionBudget,
        topTabsCollapsedForHeader,
        headerScrollState.returnTabRevealFraction,
        activeHeaderDepthClock,
    )
}

/** The feed is owned by Home. Navigation can borrow it only while its owner is visible. */
internal class HomeDockFeed {
    var source by mutableStateOf<com.android.purebilibili.core.ui.blur.ChromeBackdropSource?>(null)
    var hazeState by mutableStateOf<dev.chrisbanes.haze.HazeState?>(null)
    var dockRequestsBackdrop by mutableStateOf(false)
    var dockRequestsHaze by mutableStateOf(false)
}

@Composable
private fun PublishHomeDockFeed(
    dock: HomeDockFeed?,
    source: com.android.purebilibili.core.ui.blur.ChromeBackdropSource?,
    backdropActive: Boolean,
    hazeState: dev.chrisbanes.haze.HazeState?,
    hazeActive: Boolean,
) {
    if (dock == null) return
    if (source != null && backdropActive) {
        DisposableEffect(dock, source) {
            dock.source = source
            onDispose { if (dock.source === source) dock.source = null }
        }
    }
    if (hazeState != null && hazeActive) {
        DisposableEffect(dock, hazeState) {
            dock.hazeState = hazeState
            onDispose { if (dock.hazeState === hazeState) dock.hazeState = null }
        }
    }
}

@Composable
private fun <T : Enum<T>> rememberHomeGridStates(entries: List<T>, regular: Boolean): Map<T, HomeFeedGridState> {
    val states = entries.map { rememberHomeFeedGridState(regular) }
    return remember(entries, states) { entries.zip(states).toMap() }
}
