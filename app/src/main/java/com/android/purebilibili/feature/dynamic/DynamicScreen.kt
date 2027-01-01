// 文件路径: feature/dynamic/DynamicScreen.kt
package com.android.purebilibili.feature.dynamic

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.feature.dynamic.components.DynamicUserMenuAnchor

import com.android.purebilibili.navigation.isTabSelectionInProgress
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import com.android.purebilibili.core.ui.components.asyncStaggeredItemMotion
import com.android.purebilibili.core.ui.components.rememberAsyncListMotionPhase

import com.android.purebilibili.core.ui.AppContentColors

import android.os.Build
import com.android.purebilibili.core.ui.components.FeedVerticalStaggeredGrid
import com.android.purebilibili.core.ui.components.AppHorizontalDivider
import com.android.purebilibili.core.ui.components.AppTextField
import com.android.purebilibili.navigation.animatePagerSelection

import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.AppDialogAction
import com.android.purebilibili.core.ui.AppSpacingTokens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import kotlinx.coroutines.flow.distinctUntilChanged // [Fix] Missing import
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import com.android.purebilibili.core.ui.skeleton.rememberStaticSkeletonBlockColor
import com.android.purebilibili.core.ui.rememberCompatibleStaggeredGridState
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import com.android.purebilibili.feature.dynamic.components.DynamicSelfAvatar
import androidx.compose.material3.ExperimentalMaterial3Api
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import com.android.purebilibili.core.ui.components.AppListItem
import com.android.purebilibili.core.ui.components.AppRadioButton
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.dynamic.components.DynamicPublishComposer
import com.android.purebilibili.feature.dynamic.components.saveDynamicImageToGallery
import com.android.purebilibili.feature.dynamic.components.DynamicShareToMessageDialog
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.ImageLoader
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import coil3.imageLoader
import com.android.purebilibili.core.ui.AppScaffold
import com.android.purebilibili.core.ui.components.AppPrimaryButton
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.AppSmallFloatingActionButton
import com.android.purebilibili.core.ui.components.AppLiquidGlassBackToTopButton
import top.yukonga.miuix.kmp.blur.Backdrop
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.store.AppNavigationSettings
import com.android.purebilibili.core.ui.LocalBottomBarContentPadding
import com.android.purebilibili.core.ui.LocalBottomBarVisible
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.LoadingAnimation
import com.android.purebilibili.core.ui.rememberBackToTopButtonEnabled
import com.android.purebilibili.core.ui.rememberAppDynamicIcon
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.TokenManager
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.core.util.responsiveContentWidth
import com.android.purebilibili.feature.dynamic.resolveDynamicHorizontalUserListHorizontalPadding
import com.android.purebilibili.feature.dynamic.resolveDynamicHorizontalUserListSpacing
import com.android.purebilibili.feature.dynamic.resolveDynamicTimelineHorizontalSpacing
import com.android.purebilibili.feature.dynamic.resolveDynamicTimelineMaxWidth
import com.android.purebilibili.feature.dynamic.resolveDynamicTimelineMinColumnWidth
import com.android.purebilibili.feature.dynamic.resolveDynamicTimelineVerticalSpacing

import com.android.purebilibili.feature.dynamic.components.DynamicCardV2
import com.android.purebilibili.feature.dynamic.components.DynamicCardActions
import com.android.purebilibili.feature.dynamic.components.DynamicCardInteractionActions
import com.android.purebilibili.feature.dynamic.components.DynamicCardNavigationActions
import com.android.purebilibili.feature.dynamic.components.DynamicCardPresentation
import com.android.purebilibili.feature.dynamic.components.DynamicSidebar
import com.android.purebilibili.feature.dynamic.components.DynamicUserAvatarWithLiveBadge
import com.android.purebilibili.feature.dynamic.components.DynamicTopBarWithTabs
import com.android.purebilibili.core.ui.rememberAppVisibilityOffIcon
import com.android.purebilibili.core.ui.rememberAppVisibilityOnIcon
import com.android.purebilibili.feature.dynamic.components.DynamicDisplayMode
import com.android.purebilibili.feature.dynamic.components.isHorizontalUserList
import com.android.purebilibili.feature.dynamic.components.isRightAligned
import com.android.purebilibili.feature.dynamic.components.isDrawer
import com.android.purebilibili.feature.dynamic.components.resolveDynamicReportReasons
import com.android.purebilibili.feature.dynamic.components.RepostDialog
import com.android.purebilibili.feature.home.LocalHomeFeedScrollInProgress
import com.android.purebilibili.feature.home.components.FeedRefreshDivider
import com.android.purebilibili.feature.home.LocalHomeScrollOffset
import com.android.purebilibili.feature.home.components.BottomBarMatchedDockEdge
import com.android.purebilibili.feature.home.components.BottomBarMatchedDockVisibility
import com.android.purebilibili.core.util.animateScrollToTop
import com.android.purebilibili.core.util.resolveScrollToTopPlan
import kotlinx.coroutines.channels.Channel
import com.android.purebilibili.core.ui.blur.hazeSourceCompat
import com.android.purebilibili.core.ui.blur.rememberRecoverableHazeState
import com.android.purebilibili.core.ui.blur.shouldAllowRenderEffectBackedHazeEffect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle

val LocalDynamicScrollChannel = compositionLocalOf<Channel<DynamicScrollRequest>?> { null }

/**
 *  动态页面 - 支持两种布局模式
 *
 * 1. SIDEBAR 模式：UP 主列表在左侧边栏
 * 2. HORIZONTAL 模式：UP 主列表在顶部横向滚动
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicScreen(
    viewModel: DynamicViewModel = viewModel(),
    isCurrentPage: Boolean = true,
    /** 底栏页内搜索关键词通道；仅底部 pager 宿主传入，独立页面保持 null。 */
    listScopedSearchChannel: Channel<String>? = null,
    /** 底栏关注 UP 联想点击通道：直接页内筛选该 UP。 */
    dynamicUserSelectionChannel: Channel<Long>? = null,
    onVideoClick: (String) -> Unit,
    onBangumiClick: (Long, Long) -> Unit = { _, _ -> },
    onArticleClick: ((Long, String) -> Unit)? = null,
    onDynamicDetailClick: (String) -> Unit = {},
    onUserClick: (Long) -> Unit = {},
    onTopicClick: (Long) -> Unit = {},
    onTopicKeywordClick: ((String) -> Unit)? = null,
    onLiveClick: (roomId: Long, title: String, uname: String) -> Unit = { _, _, _ -> },
    onMusicClick: ((Long) -> Unit)? = null,
    onCollectionClick: ((Long, Long, String, String) -> Unit)? = null,
    onCourseClick: ((String, String) -> Unit)? = null,
    onOpenLink: ((String) -> Unit)? = null,
    onSaveDynamicClick: ((com.android.purebilibili.data.model.response.DynamicItem) -> Unit)? = null,
    onShareToMessageClick: ((com.android.purebilibili.data.model.response.DynamicItem) -> Unit)? = null,
    onCheckDynamicClick: ((String) -> Unit)? = null,
    onBack: () -> Unit,
    onLoginClick: () -> Unit = {},
    onHomeClick: () -> Unit = {},
    onOpenWatchLaterPage: (() -> Unit)? = null,
    onOpenHistoryPage: (() -> Unit)? = null,
    publishSkinDecoration: com.android.purebilibili.feature.home.components.DynamicPublishSkinDecoration? = null,
    globalHazeState: dev.chrisbanes.haze.HazeState? = null  // [新增] 全局底栏模糊状态
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val selectedUserId by viewModel.selectedUserId.collectAsStateWithLifecycle()
    val allListState = rememberCompatibleStaggeredGridState()
    val videoListState = rememberCompatibleStaggeredGridState()
    val pgcListState = rememberCompatibleStaggeredGridState()
    val articleListState = rememberCompatibleStaggeredGridState()
    val watchLaterListState = rememberCompatibleStaggeredGridState()
    val historyListState = rememberCompatibleStaggeredGridState()
    // Author switches start a fresh masonry layout; category timelines retain their own state.
    val userListState = rememberDynamicUserGridState(selectedUserId)
    val userVideoListState = rememberDynamicUserGridState(selectedUserId)
    val userArticleListState = rememberDynamicUserGridState(selectedUserId)
    val listStates = remember(
        allListState,
        videoListState,
        pgcListState,
        articleListState,
        watchLaterListState,
        historyListState,
        userListState,
        userVideoListState,
        userArticleListState,
        selectedUserId
    ) {
        mapOf(
            0 to if (selectedUserId != null) userListState else allListState,
            1 to if (selectedUserId != null) userVideoListState else videoListState,
            2 to pgcListState,
            3 to if (selectedUserId != null) userArticleListState else articleListState,
            DYNAMIC_TAB_INDEX_WATCH_LATER to watchLaterListState,
            DYNAMIC_TAB_INDEX_HISTORY to historyListState,
        )
    }
    val sidebarUserListState = rememberLazyListState()
    val horizontalUserListState = rememberLazyListState()
    val dynamicScrollChannel = LocalDynamicScrollChannel.current
    val context = LocalContext.current
    var pendingMessageShare by remember { mutableStateOf<com.android.purebilibili.data.model.response.DynamicItem?>(null) }
    val dynamicMenuScope = rememberCoroutineScope()
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    val bulletinController = com.android.purebilibili.core.ui.components.LocalAppBulletinController.current
    val showFeedback: (String) -> Unit = { feedbackMessage ->
        if (feedbackMessage.isNotBlank()) {
            if (bulletinController != null) {
                bulletinController.show(message = feedbackMessage)
            } else {
                dynamicMenuScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = feedbackMessage,
                        duration = androidx.compose.material3.SnackbarDuration.Short,
                    )
                }
            }
        }
    }
    val saveDynamicFallback: (com.android.purebilibili.data.model.response.DynamicItem) -> Unit = { item ->
        dynamicMenuScope.launch {
            val saved = saveDynamicImageToGallery(context, item)
            showFeedback(context.getString(if (saved) R.string.sm_dyn_image_saved else R.string.sm_dyn_image_save_failed))
        }
    }
    val checkDynamicFallback: (String, String?) -> Unit = { id, text ->
        onCheckDynamicClick?.invoke(id) ?: viewModel.checkDynamic(id, text)
    }

    val unfoldRelatedDynamics: (String) -> Unit = { id ->
        viewModel.unfoldRelatedDynamics(id) { _, message ->
            showFeedback(message)
        }
    }

    // 侧边栏状态
    val followedUsers by viewModel.followedUsers.collectAsStateWithLifecycle()
    val accountIdentity by TokenManager.accountIdentity.collectAsStateWithLifecycle()
    val selfUser by viewModel.selfUser.collectAsStateWithLifecycle()
    val selfUid = accountIdentity.mid ?: 0L
    var showAuthorSearch by rememberSaveable(selfUid) { mutableStateOf(false) }
    // 底栏页内搜索的预填词：非空时打开作者搜索并直接用它过滤关注 UP。
    var pendingAuthorQuery by rememberSaveable(selfUid) { mutableStateOf("") }
    // 玻璃宿主仍被底栏联想占用时先登记打开意图，等宿主空闲后真正展开面板。
    // 直接在 busy 时置 showAuthorSearch=true 会被 AppGlassPopupHost.showMenu 以
    // owner 不同为由拒绝，紧接着 onDismissRequest 又把状态关掉，用户看不到任何结果。
    var pendingAuthorSearchOpen by remember(selfUid) { mutableStateOf(false) }
    var authorSearchOpenAttempt by remember(selfUid) { mutableStateOf(0) }
    var authorSearchAwaitingContent by remember(selfUid) { mutableStateOf(false) }
    // AppGlassPopupHost 在 request != null 时提供 true；与 showMenu 的拒绝条件一致。
    val glassMenuBusy = com.android.purebilibili.core.ui.components.LocalAppGlassMenuActive.current
    val latestGlassMenuBusy = rememberUpdatedState(glassMenuBusy)
    // 顶部/侧栏入口与底栏回车共用同一套打开逻辑：忙时挂起，空闲时统一走 idle effect。
    val requestAuthorSearch: (String) -> Unit = { prefill ->
        pendingAuthorQuery = prefill
        viewModel.prepareAuthorSearch()
        if (showAuthorSearch) {
            // 面板已经可见时只更新预填词；关闭后不要再自动打开一次。
            Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
                "stage=alreadyOpen, prefLen=${prefill.length}"
            }
        } else {
            pendingAuthorSearchOpen = true
            authorSearchAwaitingContent = false
            if (latestGlassMenuBusy.value) {
                Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
                    "stage=defer, prefLen=${prefill.length}, hostBusy=true, " +
                        "followedSize=${viewModel.followedUsers.value.size}"
                }
            } else {
                Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
                    "stage=pendingOpen, prefLen=${prefill.length}, hostBusy=false"
                }
            }
        }
    }
    val latestRequestAuthorSearch = rememberUpdatedState(requestAuthorSearch)
    // 宿主拒绝或用户关闭都走这里：只有刚请求打开但正文还没组合时才重新挂起，
    // 避免把用户主动关闭当成宿主拒绝。
    val dismissAuthorSearch: () -> Unit = {
        if (authorSearchAwaitingContent && !pendingAuthorSearchOpen) {
            showAuthorSearch = false
            authorSearchAwaitingContent = false
            pendingAuthorSearchOpen = true
            Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
                "stage=rejectAfterIdle, reason=hostReject, attempt=$authorSearchOpenAttempt, " +
                    "prefLen=${pendingAuthorQuery.length}"
            }
        } else {
            showAuthorSearch = false
            authorSearchAwaitingContent = false
        }
    }
    val onAuthorSearchComposed: () -> Unit = {
        if (authorSearchAwaitingContent) {
            authorSearchAwaitingContent = false
            authorSearchOpenAttempt = 0
            Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
                "stage=contentObserved, prefLen=${pendingAuthorQuery.length}"
            }
        }
    }
    var showFilterSheet by remember(selfUid) { mutableStateOf(false) }
    var showUpUpdateWindowSheet by remember(selfUid) { mutableStateOf(false) }
    val timelineWindowScanState by viewModel.timelineWindowScanState.collectAsStateWithLifecycle()
    val persistedFeedTypeFilters by remember(context) {
        com.android.purebilibili.core.store.home.DynamicSettingsStore.observeFeedTypeFilters(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.home.DynamicFeedTypeFilterPreferences()
    )
    var selectedFollowGroupTagId by remember(selfUid) { mutableStateOf<Long?>(null) }
    val feedFilterState = remember(selectedFollowGroupTagId, persistedFeedTypeFilters) {
        persistedFeedTypeFilters.toFilterState(selectedFollowGroupTagId)
    }
    var followGroups by remember(selfUid) { mutableStateOf<List<com.android.purebilibili.data.model.response.RelationTagItem>>(emptyList()) }
    var followGroupMembersCache by remember(selfUid) { mutableStateOf<Map<Long, Set<Long>>>(emptyMap()) }
    var loadingGroupTagIds by remember(selfUid) { mutableStateOf<Set<Long>>(emptySet()) }
    val selectedFollowGroupMembers = feedFilterState.selectedFollowGroupTagId?.let { followGroupMembersCache[it] }
    val isLoadingSelectedGroupMembers = feedFilterState.selectedFollowGroupTagId?.let { it in loadingGroupTagIds } == true
    val loadFollowGroupsIfNeeded: () -> Unit = {
        if (followGroups.isEmpty() && selfUid > 0L) {
            val requestUid = selfUid
            dynamicMenuScope.launch {
                com.android.purebilibili.data.repository.ActionRepository.getFollowGroupTags().onSuccess { tags ->
                    if (TokenManager.accountIdentity.value.mid == requestUid) {
                        followGroups = tags
                            .filter { it.tagid != 0L }
                            .sortedBy { it.tagid != -10L }
                    }
                }
            }
        }
    }
    val openFilterSheet: () -> Unit = {
        showFilterSheet = true
        loadFollowGroupsIfNeeded()
    }
    val openUpUpdateWindowSheet: () -> Unit = {
        showUpUpdateWindowSheet = true
        viewModel.prepareAuthorSearch()
        loadFollowGroupsIfNeeded()
    }
    val selectFollowGroup: (Long?) -> Unit = { tagId ->
        selectedFollowGroupTagId = tagId
        if (tagId != null && !followGroupMembersCache.containsKey(tagId) && tagId !in loadingGroupTagIds) {
            val requestUid = selfUid
            loadingGroupTagIds = loadingGroupTagIds + tagId
            dynamicMenuScope.launch {
                try {
                    com.android.purebilibili.data.repository.ActionRepository.getFollowGroupMemberMids(tagId)
                        .onSuccess { mids ->
                            if (TokenManager.accountIdentity.value.mid == requestUid) {
                                followGroupMembersCache = followGroupMembersCache + (tagId to mids)
                            }
                        }
                } finally {
                    if (TokenManager.accountIdentity.value.mid == requestUid) {
                        loadingGroupTagIds = loadingGroupTagIds - tagId
                    }
                }
            }
        }
    }
    val updateFeedTypeFilter: (DynamicFeedFilterState) -> Unit = { next ->
        selectedFollowGroupTagId = next.selectedFollowGroupTagId
        dynamicMenuScope.launch {
            com.android.purebilibili.core.store.home.DynamicSettingsStore.setFeedTypeFilters(
                context = context,
                filters = next.toPreferences(),
            )
        }
    }
    val authorSearchSource = com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource()
    var authorFeedTabEnabled by rememberSaveable(selfUid) { mutableStateOf(false) }
    val authorSearchLoading by viewModel.authorSearchLoading.collectAsStateWithLifecycle()
    var handledScrollAccountGeneration by rememberSaveable {
        mutableStateOf(accountIdentity.generation)
    }
    LaunchedEffect(accountIdentity.generation) {
        // Returning from a child page must preserve the restored list anchors.
        if (handledScrollAccountGeneration == accountIdentity.generation) return@LaunchedEffect
        listOf(
            allListState, userListState, videoListState, userVideoListState,
            pgcListState, articleListState, userArticleListState
        )
            .forEach { it.scrollToItem(0) }
        sidebarUserListState.scrollToItem(0)
        horizontalUserListState.scrollToItem(0)
        handledScrollAccountGeneration = accountIdentity.generation
    }
    val selfFace = selfUser?.takeIf { it.uid == selfUid }?.face.orEmpty()
    val showHiddenUsers by viewModel.showHiddenUsers.collectAsStateWithLifecycle()
    val hiddenUserIds by viewModel.hiddenUserIds.collectAsStateWithLifecycle()
    val upListShowSelf by remember(context) {
        com.android.purebilibili.core.store.home.DynamicSettingsStore.observeUpListShowSelf(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val effectiveHiddenCount = remember(hiddenUserIds, selfUid, upListShowSelf) {
        resolveDynamicUpPanelHiddenCount(
            hiddenUserIds = hiddenUserIds,
            selfUid = selfUid,
            showSelf = upListShowSelf,
        )
    }
    LaunchedEffect(upListShowSelf, selfUid, selectedUserId, showHiddenUsers, effectiveHiddenCount) {
        if (!upListShowSelf && selfUid > 0L && selectedUserId == selfUid) {
            viewModel.selectUser(null)
        }
        if (!upListShowSelf && showHiddenUsers && effectiveHiddenCount == 0) {
            viewModel.toggleShowHiddenUsers()
        }
    }
    val displayUsers = remember(followedUsers, selfUid, selfFace, hiddenUserIds, showHiddenUsers, upListShowSelf) {
        resolveDynamicUpPanelUsers(
            users = followedUsers,
            selfUid = selfUid,
            selfFace = selfFace,
            hiddenUserIds = hiddenUserIds,
            showHidden = showHiddenUsers,
            showSelf = upListShowSelf,
        )
    }
    val isSidebarExpanded by viewModel.isSidebarExpanded.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()

    //  [新增] 点赞/转发状态
    val likedDynamics by viewModel.likedDynamics.collectAsStateWithLifecycle()
    val likeOverrides by viewModel.likeOverrides.collectAsStateWithLifecycle()
    var showRepostDialog by remember { mutableStateOf<String?>(null) }  // 存储要转发的动态ID
    var showPublishDialog by remember { mutableStateOf(false) }
    var editingDynamicId by remember { mutableStateOf<String?>(null) }
    var editingReplyOid by remember { mutableStateOf<Long?>(null) }
    var editingReplyType by remember { mutableIntStateOf(0) }
    var editingDraft by remember {
        mutableStateOf(com.android.purebilibili.data.model.response.DynamicPublishDraft(text = ""))
    }
    var pendingReport by remember { mutableStateOf<com.android.purebilibili.feature.dynamic.components.DynamicManageAction.Report?>(null) }
    var pendingQuickFilterFeedback by remember(selfUid) {
        mutableStateOf<com.android.purebilibili.feature.plugin.QuickContentFilterTarget?>(null)
    }
    var editingQuickFilterTarget by remember(selfUid) {
        mutableStateOf<com.android.purebilibili.feature.plugin.QuickContentFilterTarget?>(null)
    }
    val manageActionCallback: (com.android.purebilibili.feature.dynamic.components.DynamicManageAction) -> Unit = { action ->
        com.android.purebilibili.feature.dynamic.components.dispatchDynamicManageAction(
            action = action,
            onReport = { pendingReport = it },
            onEdit = {
                editingDynamicId = it.dynamicId
                editingReplyOid = it.replyOid
                editingReplyType = it.replyType
                editingDraft = it.initialDraft
                showPublishDialog = true
            },
            onNotInterested = { notInterested ->
                val matchedItem = (state.items + state.userItems + state.timelinePages.values.flatMap { it.items })
                    .firstOrNull { it.id_str == notInterested.dynamicId }
                viewModel.handleManageAction(notInterested) { success, message ->
                    if (success && matchedItem != null) {
                        pendingQuickFilterFeedback =
                            com.android.purebilibili.feature.plugin.QuickContentFilterTarget.fromDynamic(matchedItem)
                    } else {
                        showFeedback(message)
                    }
                }
            },
            onOther = {
                viewModel.handleManageAction(it) { _, message ->
                    showFeedback(message)
                }
            },
        )
    }
    //  [新增] 动态 Feed 布局模式（瀑布流 / 列表）
    val refreshLocatorButtonVisible by remember(context) { SettingsManager.getRefreshLocatorButtonVisible(context) }
        .collectAsStateWithLifecycle(initialValue = true)
    val dynamicFeedLayoutMode by remember(context) { SettingsManager.getDynamicFeedLayoutMode(context) }
        .collectAsStateWithLifecycle(initialValue = SettingsManager.DynamicFeedLayoutMode.WATERFALL)

    val dynamicVisibleTabIds by remember(context) { SettingsManager.getDynamicTabVisibleTabs(context) }
        .collectAsStateWithLifecycle(initialValue = defaultDynamicTabVisibleIds)
    val dynamicTabOrder by remember(context) { SettingsManager.getDynamicTabOrder(context) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val dynamicTopBarCollapseOnScroll by remember(context) { SettingsManager.getDynamicTopBarCollapseOnScroll(context) }
        .collectAsStateWithLifecycle(initialValue = false)
    // Keep the restored inset while DataStore reconnects after returning from a child page.
    var restoredTopActionsCollapsed by rememberSaveable { mutableStateOf(false) }
    val dynamicTopActionsCollapsed by remember(context) { SettingsManager.getDynamicTopActionsCollapsed(context) }
        .collectAsStateWithLifecycle(initialValue = restoredTopActionsCollapsed)
    SideEffect { restoredTopActionsCollapsed = dynamicTopActionsCollapsed }
    val visibleTabs = remember(dynamicVisibleTabIds, dynamicTabOrder, authorFeedTabEnabled) {
        // Author selection temporarily reveals the merged feed without changing settings.
        resolveDynamicVisibleTabs(
            if (authorFeedTabEnabled) dynamicVisibleTabIds + "all" else dynamicVisibleTabIds,
            dynamicTabOrder,
        )
    }
    val activeSelectedTab = remember(selectedTab, visibleTabs) {
        resolveDynamicSelectedTabWithinVisibleTabs(
            selectedTab = selectedTab,
            visibleTabs = visibleTabs
        )
    }
    val selectedVisibleTabIndex = remember(activeSelectedTab, visibleTabs) {
        resolveDynamicSelectedVisibleTabIndex(
            selectedTab = activeSelectedTab,
            visibleTabs = visibleTabs
        )
    }
    val dynTabCtx = androidx.compose.ui.platform.LocalContext.current
    val tabTitles = remember(visibleTabs, dynTabCtx) { visibleTabs.map { it.localizedTitle(dynTabCtx) } }
    val pagerState = rememberPagerState(
        pageCount = { visibleTabs.size },
        initialPage = selectedVisibleTabIndex
    )
    val dynamicTabIndicatorPositionProvider = remember(pagerState, visibleTabs) {
        {
            pagerState.tabIndicatorPosition.coerceIn(0f, visibleTabs.lastIndex.coerceAtLeast(0).toFloat())
        }
    }
    val dynamicTabScrollInProgressProvider = remember(pagerState) {
        { pagerState.isScrollInProgress }
    }
    val displayedTabIndex = pagerState.settledPage.coerceIn(0, visibleTabs.lastIndex.coerceAtLeast(0))
    val displayedLogicalTab = resolveDynamicSettledLogicalTab(displayedTabIndex, visibleTabs)
        ?: activeSelectedTab
    val displayedTabKind = resolveDynamicTabKind(displayedLogicalTab)
    val isDynamicFeedTabActive = shouldShowDynamicUpListForTab(displayedLogicalTab)
    val hasEmbeddedCollectionTabs = remember(visibleTabs) {
        visibleTabs.any { it.kind != DynamicTabKind.FEED }
    }
    val embeddedCollectionViewModel: com.android.purebilibili.feature.dynamic.components.DynamicEmbeddedCollectionViewModel? =
        if (hasEmbeddedCollectionTabs) viewModel() else null
    val activeListState = listStates[displayedLogicalTab]
    val pagerMotionSpec = AppMotionTokens.emphasizedSpec<Float>()

    LaunchedEffect(activeSelectedTab, pagerState.pageCount) {
        val targetIndex = visibleTabs.indexOfFirst { it.logicalIndex == activeSelectedTab }
        if (targetIndex in visibleTabs.indices &&
            !pagerState.isTabSelectionInProgress &&
            targetIndex != pagerState.settledPage
        ) {
            animatePagerSelection(
                pagerState = pagerState,
                targetPage = targetIndex,
                animationSpec = pagerMotionSpec
            )
        }
    }

    LaunchedEffect(pagerState, visibleTabs) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settledPage ->
                resolveDynamicSettledLogicalTab(settledPage, visibleTabs)
                    ?.let(viewModel::setSelectedTab)
            }
    }
    val isSelectedUserTabActive = remember(displayedLogicalTab, selectedUserId) {
        shouldUseSelectedUserDynamicFeed(
            selectedTab = displayedLogicalTab,
            selectedUserId = selectedUserId
        )
    }

    //  布局模式状态（侧边栏/横向）
    val displayMode by viewModel.displayMode.collectAsStateWithLifecycle()
    val sidebarLiveUsersVisible by viewModel.sidebarLiveUsersVisible.collectAsStateWithLifecycle()
    val upListVisible by remember(context) {
        com.android.purebilibili.core.store.home.DynamicSettingsStore.observeUpListVisible(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val upListSortMode by remember(context) {
        com.android.purebilibili.core.store.home.DynamicSettingsStore.observeUpListSortMode(context)
    }.collectAsStateWithLifecycle(
        initialValue = com.android.purebilibili.core.store.home.DynamicUpListSortMode.UPDATES_FIRST
    )
    val upListRedDotSink by remember(context) {
        com.android.purebilibili.core.store.home.DynamicSettingsStore.observeUpListRedDotSink(context)
    }.collectAsStateWithLifecycle(initialValue = false)
    val shouldShowHorizontalUserList = upListVisible && displayMode.isHorizontalUserList() && isDynamicFeedTabActive

    val appThemeConfig = com.android.purebilibili.core.ui.LocalAppThemeConfig.current
    // 顶部高斯模糊使用独立 Haze 源；液态玻璃的 Backdrop 渐进模糊仍单独由
    // DynamicTopBarWithTabs 根据安卓原生液态玻璃开关控制。
    val dynamicTopBarHazeState = if (
        (appThemeConfig.liquidGlassEnabled || appThemeConfig.headerBlurEnabled) &&
            shouldAllowRenderEffectBackedHazeEffect(Build.VERSION.SDK_INT) &&
            !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    ) {
        rememberRecoverableHazeState(initialBlurEnabled = true)
    } else {
        null
    }
    val scope = rememberCoroutineScope()
    val onDynamicTopActionsCollapsedChange: (Boolean) -> Unit = { collapsed ->
        scope.launch {
            SettingsManager.setDynamicTopActionsCollapsed(context, collapsed)
        }
    }
    val onDynamicTabSelected: (Int) -> Unit = { visibleIndex ->
        scope.launch {
            when (resolveDynamicTabReselectAction(displayedTabIndex, visibleIndex)) {
                DynamicTabReselectAction.SCROLL_TO_TOP -> {
                    activeListState?.animateScrollToTop()
                }
                DynamicTabReselectAction.SWITCH_TAB -> {
                    // Reuse the shared pager-follow deformation: tap switching now drives the
                    // same indicator stretch, scale and settle motion as other tab docks.
                    resolveDynamicSettledLogicalTab(visibleIndex, visibleTabs)
                        ?.let(viewModel::setSelectedTab)
                    animatePagerSelection(pagerState, visibleIndex)
                }
            }
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var isHostStarted by remember(lifecycleOwner) {
        mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        )
    }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { source, _ ->
            isHostStarted = source.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val isPageEffectivelyActive = isCurrentPage && isHostStarted

    LaunchedEffect(viewModel, isPageEffectivelyActive) {
        viewModel.setPageActive(isPageEffectivelyActive)
        if (!isPageEffectivelyActive) {
            pendingAuthorSearchOpen = false
            authorSearchAwaitingContent = false
            authorSearchOpenAttempt = 0
            pendingAuthorQuery = ""
            showAuthorSearch = false
            Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
                "stage=deferCancelled, reason=leave"
            }
        }
    }
    DisposableEffect(viewModel) {
        onDispose { viewModel.setPageActive(false) }
    }

    val density = LocalDensity.current
    val statusBarHeight = WindowInsets.statusBars
        .union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
        .getTop(density).let { with(density) { it.toDp() } }
    val appNavigationSettings by remember(context) { SettingsManager.getAppNavigationSettings(context) }
        .collectAsStateWithLifecycle(initialValue = SettingsManager.getInitialAppNavigationSettings())
    val shouldAutoCollapseBottomBar = shouldAutoCollapseDynamicBottomBar(
        visibilityMode = appNavigationSettings.bottomBarVisibilityMode
    )
    // 底栏隐藏/复原若改变 contentPadding，会触发不等高卡片重排；平板与折叠屏上抽搐最明显。
    // 自动折叠期间钉住已预留的底部空间，底栏只做显隐、不拉动列表布局。
    val liveListBottomPadding = LocalBottomBarContentPadding.current
    val isBottomBarVisibleForPadding = LocalBottomBarVisible.current
    val videoCardTransitionClock = com.android.purebilibili.core.ui.transition.LocalVideoCardTransitionClock.current
    val retainSourceBottomPadding = videoCardTransitionClock != null && (
        videoCardTransitionClock.phase !=
            com.android.purebilibili.core.ui.transition.VideoCardTransitionBackgroundPhase.IDLE ||
            videoCardTransitionClock.settleState !=
            com.android.purebilibili.core.ui.transition.VideoCardTransitionSettleState.Idle
        )
    var stickyListBottomPadding by remember { mutableStateOf(liveListBottomPadding) }
    // 视频转场临时撤销导航底栏留白，不代表来源页的布局变化。
    // 两种材质都保留列表与悬浮按钮的原位置，涵盖详情停留、返回及手势取消。
    LaunchedEffect(liveListBottomPadding, isBottomBarVisibleForPadding, shouldAutoCollapseBottomBar, retainSourceBottomPadding) {
        if (!retainSourceBottomPadding && (!shouldAutoCollapseBottomBar || isBottomBarVisibleForPadding)) {
            stickyListBottomPadding = liveListBottomPadding
        }
    }
    val dynamicListBottomPadding = stickyListBottomPadding

    // GIF 图片加载器
    val gifImageLoader = context.imageLoader
    val shouldShowBackToTop by remember(activeListState) {
        derivedStateOf {
            val state = activeListState ?: return@derivedStateOf false
            shouldShowDynamicBackToTop(
                firstVisibleItemIndex = state.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = state.firstVisibleItemScrollOffset
            )
        }
    }
    val shouldCollapseTopBar by remember(
        activeListState,
        dynamicTopBarCollapseOnScroll,
    ) {
        derivedStateOf {
            val state = activeListState ?: return@derivedStateOf false
            shouldCollapseDynamicTopBar(
                collapseOnScrollEnabled = dynamicTopBarCollapseOnScroll,
                firstVisibleItemIndex = state.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = state.firstVisibleItemScrollOffset,
                topTolerancePx = DynamicHeaderCollapseTriggerPx,
            )
        }
    }
    LaunchedEffect(activeSelectedTab, selectedTab) {
        if (selectedTab != activeSelectedTab) {
            viewModel.setSelectedTab(activeSelectedTab)
        }
    }
    val handleUserSelection = remember(selectedUserId, displayedLogicalTab) {
        { clickedUserId: Long? ->
            val targetTab = resolveDynamicAuthorSelectionTab(displayedLogicalTab)
            // 番剧内的作者搜索回到全部；投稿和专栏的作者选择保留当前分类。
            if (targetTab == 0) authorFeedTabEnabled = true
            viewModel.setSelectedTab(targetTab)
            viewModel.selectUser(
                resolveDynamicSelectedUserIdAfterClick(selectedUserId, clickedUserId)
            )
        }
    }

    // 底栏页内搜索：关键词预填作者搜索框；关注 UP 联想点击直接走同一套页内筛选。
    LaunchedEffect(listScopedSearchChannel) {
        Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
            "stage=collectStart, channelNull=${listScopedSearchChannel == null}"
        }
        listScopedSearchChannel?.receiveAsFlow()?.collect { query ->
            latestRequestAuthorSearch.value(resolveDynamicAuthorSearchPrefill(query))
            // 只记录长度与计数，禁止把用户关键词写进日志。
            Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
                "stage=collect, qLen=${query.trim().length}, followedSize=${viewModel.followedUsers.value.size}"
            }
        }
    }
    // 宿主关闭底栏联想后才真正打开面板；否则玻璃 show 会被拒绝并触发 dismiss 回调。
    LaunchedEffect(glassMenuBusy, pendingAuthorSearchOpen, pendingAuthorQuery) {
        if (!pendingAuthorSearchOpen || glassMenuBusy) return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        if (!pendingAuthorSearchOpen || latestGlassMenuBusy.value) return@LaunchedEffect
        if (authorSearchOpenAttempt >= 3) {
            pendingAuthorSearchOpen = false
            authorSearchAwaitingContent = false
            authorSearchOpenAttempt = 0
            Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
                "stage=rejectAfterIdle, reason=retryLimit, prefLen=${pendingAuthorQuery.length}"
            }
            return@LaunchedEffect
        }
        authorSearchOpenAttempt += 1
        pendingAuthorSearchOpen = false
        authorSearchAwaitingContent = true
        showAuthorSearch = true
        Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
            "stage=openAfterIdle, attempt=$authorSearchOpenAttempt, " +
                "prefLen=${pendingAuthorQuery.length}, hostBusy=false"
        }
    }
    // 挂起意图不能无限存在：用户可能已经按返回，或宿主一直没有空闲。
    LaunchedEffect(pendingAuthorSearchOpen, pendingAuthorQuery) {
        if (!pendingAuthorSearchOpen) return@LaunchedEffect
        kotlinx.coroutines.delay(1000)
        if (pendingAuthorSearchOpen) {
            pendingAuthorSearchOpen = false
            authorSearchAwaitingContent = false
            authorSearchOpenAttempt = 0
            Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
                "stage=deferCancelled, reason=timeout, prefLen=${pendingAuthorQuery.length}"
            }
        }
    }
    // channel 是稳定 key，LaunchedEffect 内部不会自动更新捕获的 lambda；
    // 必须走 rememberUpdatedState，否则选完 uid1 后 selectedUserId 变化仍回调旧闭包，
    // 再次点击同一 UP 无法取消筛选。
    val latestHandleUserSelection = rememberUpdatedState(handleUserSelection)
    LaunchedEffect(dynamicUserSelectionChannel) {
        dynamicUserSelectionChannel?.receiveAsFlow()?.collect { uid ->
            Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
                "stage=suggestionSelect, uidValid=${uid > 0L}, channelNull=${dynamicUserSelectionChannel == null}"
            }
            latestHandleUserSelection.value(uid)
        }
    }

    val activePresentation = remember(
        state,
        displayedLogicalTab,
        selectedUserId,
    ) {
        resolveDynamicPagePresentation(state, displayedLogicalTab, selectedUserId)
    }
    val filteredItems = activePresentation.items
    val prevAllLabel = stringResource(R.string.sm_dyn_prev_all)
    val tabFallbackLabel = stringResource(R.string.sm_dyn_tab_fallback)
    val selectedTabTitle = visibleTabs.firstOrNull { it.logicalIndex == displayedLogicalTab }?.localizedTitle() ?: tabFallbackLabel
    val prevTabLabel = stringResource(R.string.sm_dyn_prev_tab, selectedTabTitle)
    val oldContentDividerLabel = remember(displayedLogicalTab, prevAllLabel, prevTabLabel) {
        if (displayedLogicalTab == 0) prevAllLabel else prevTabLabel
    }
    val oldContentDividerIndex = remember(
        filteredItems,
        selectedUserId,
        activePresentation.incrementalRefreshBoundaryKey,
        activePresentation.incrementalPrependedCount
    ) {
        if (isSelectedUserTabActive) {
            -1
        } else {
            resolveOldContentDividerIndex(
                displayKeys = filteredItems.map(::dynamicFeedItemKey),
                boundaryKey = activePresentation.incrementalRefreshBoundaryKey,
                showDivider = activePresentation.incrementalPrependedCount > 0
            )
        }
    }
    val currentHasMore = activePresentation.hasMore
    val activeLoading = activePresentation.isLoading
    val activeError = activePresentation.error
    // 分类直接过滤作者动态；当前页尚无匹配项时仍按原分页链路继续加载。
    val allowAutomaticLoadMore = isCurrentPage
    val isSelectedUserFeedEmpty = isSelectedUserTabActive && filteredItems.isEmpty()

    var handledUserListRefreshBoundary by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(
        state.timelinePages,
        selectedUserId
    ) {
        val allPage = state.timelinePage("all")
        val boundaryKey = allPage.incrementalRefreshBoundaryKey
        if (!shouldResetFollowedUserListToTopOnRefresh(
                boundaryKey = boundaryKey,
                prependedCount = allPage.incrementalPrependedCount,
                selectedUserId = selectedUserId,
                handledBoundaryKey = handledUserListRefreshBoundary
            )
        ) {
            return@LaunchedEffect
        }
        handledUserListRefreshBoundary = boundaryKey
        sidebarUserListState.scrollToItem(0)
        horizontalUserListState.scrollToItem(0)
    }

    // 加载更多
    val shouldLoadMore by remember(
        activeListState,
        activeLoading,
        activeError,
        currentHasMore,
        allowAutomaticLoadMore,
        isSelectedUserFeedEmpty,
    ) {
        derivedStateOf {
            val state = activeListState ?: return@derivedStateOf false
            if (!allowAutomaticLoadMore || activeLoading || !currentHasMore || activeError != null) {
                return@derivedStateOf false
            }
            val layoutInfo = if (isSelectedUserFeedEmpty) null else state.layoutInfo
            // Find the furthest adapter index across all visible lanes.
            shouldLoadMoreDynamicFeed(
                furthestVisibleItemIndex = layoutInfo?.visibleItemsInfo?.maxOfOrNull { it.index },
                totalItemsCount = layoutInfo?.totalItemsCount ?: 0,
                allowAutomaticLoadMore = allowAutomaticLoadMore,
                isLoading = activeLoading,
                hasMore = currentHasMore,
                error = activeError,
                isSelectedUserFeedEmpty = isSelectedUserFeedEmpty,
            )
        }
    }
    //  [埋点] 页面浏览追踪
    LaunchedEffect(Unit) {
        com.android.purebilibili.core.util.AnalyticsHelper.logScreenView("DynamicScreen")
    }

    //  [修改] 加载更多 - 区分全部动态和用户动态
    LaunchedEffect(
        shouldLoadMore,
        isCurrentPage,
        selectedUserId,
        isSelectedUserTabActive,
        displayedLogicalTab,
        // A page can advance without changing the filtered list or showing a loading frame.
        state.userLoadedPageCount.takeIf { isSelectedUserTabActive },
    ) {
        if (isCurrentPage && shouldLoadMore) {
            if (isSelectedUserTabActive) {
                viewModel.loadMoreUserDynamics()
            } else {
                viewModel.loadMore(displayedLogicalTab)
            }
        }
    }

    // [Feature] BottomBar Scroll Hiding for Dynamic Screen
    val setBottomBarVisible = com.android.purebilibili.core.ui.LocalSetBottomBarVisible.current
    val bottomBarChromeScrollOffset = LocalHomeScrollOffset.current

    suspend fun scrollDynamicFeedToTop(request: DynamicScrollRequest) {
        val state = activeListState ?: return
        val isAtTop = state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset < 50
        val plan = resolveDynamicScrollActionPlan(request = request, isAtTop = isAtTop)
        if (plan.shouldScrollToTop || (request == DynamicScrollRequest.SCROLL_TO_TOP && state.canScrollBackward)) {
            state.animateScrollToTop(fast = true)
        }
        if (plan.shouldRefresh) {
            viewModel.refresh(displayedLogicalTab)
        }
    }

    suspend fun scrollDynamicFeedToTop(refreshWhenAlreadyAtTop: Boolean) {
        scrollDynamicFeedToTop(
            if (refreshWhenAlreadyAtTop) DynamicScrollRequest.SCROLL_TO_TOP_OR_REFRESH
            else DynamicScrollRequest.SCROLL_TO_TOP
        )
    }

    LaunchedEffect(dynamicScrollChannel) {
        dynamicScrollChannel?.receiveAsFlow()?.collectLatest { request ->
            scrollDynamicFeedToTop(request)
        }
    }
    val latestDisplayedLogicalTab by rememberUpdatedState(displayedLogicalTab)
    LaunchedEffect(viewModel, isPageEffectivelyActive) {
        if (!isPageEffectivelyActive) return@LaunchedEffect
        viewModel.returnAutoRefreshEvents.collectLatest { targetTab ->
            if (targetTab == latestDisplayedLogicalTab) {
                scrollDynamicFeedToTop(DynamicScrollRequest.SCROLL_TO_TOP_AND_REFRESH)
            }
        }
    }

    // 瀑布流 lane 会切换首个可见 item，index 不适合判断方向；改用 nested-scroll 增量。
    val globalFeedScrollInProgress = LocalHomeFeedScrollInProgress.current
    val bottomBarScrollState = remember { mutableStateOf(DynamicBottomBarScrollState()) }
    val currentActiveListState by rememberUpdatedState(activeListState)
    val bottomBarScrollConnection = com.android.purebilibili.core.ui.rememberBottomBarScrollHideConnection(
        chromeScrollOffset = bottomBarChromeScrollOffset,
        autoHideEnabled = shouldAutoCollapseBottomBar,
        isAtTop = {
            val listState = currentActiveListState
            listState != null &&
                listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset < DynamicBottomBarTopRevealPx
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
        hideState = bottomBarScrollState,
        feedScrollInProgress = globalFeedScrollInProgress,
    )

    LaunchedEffect(filteredItems.size, activeLoading, displayedLogicalTab, isSelectedUserTabActive) {
        if (shouldRevealDynamicBottomBarForStaticContent(
                activeItemsCount = filteredItems.size,
                isLoading = activeLoading
            )
        ) {
            setBottomBarVisible(true)
            bottomBarChromeScrollOffset.value = 0f
            bottomBarScrollState.value = DynamicBottomBarScrollState()
        }
    }

    LaunchedEffect(activeListState, shouldAutoCollapseBottomBar) {
        if (!shouldAutoCollapseBottomBar) {
            setBottomBarVisible(true)
            bottomBarChromeScrollOffset.value = 0f
            bottomBarScrollState.value = DynamicBottomBarScrollState()
        }
    }

    // 与推荐页共用「列表正在滑」信号，驱动底栏搜索胶囊展开/收起。
    com.android.purebilibili.core.ui.transition.StaggeredGridReturnScrollAnchorEffect(
        isActive = isCurrentPage,
        sessionGeneration = accountIdentity.generation,
        gridStateProvider = { activeListState },
    )
    val isListScrollInProgress by remember(activeListState) {
        derivedStateOf { activeListState?.isScrollInProgress == true }
    }
    LaunchedEffect(isCurrentPage, activeListState) {
        if (!isCurrentPage) {
            globalFeedScrollInProgress.value = false
            return@LaunchedEffect
        }
        snapshotFlow { isListScrollInProgress }.collect { scrolling ->
            if (!scrolling && !isSelectedUserTabActive) {
                globalFeedScrollInProgress.value = false
            } else if (scrolling) {
                globalFeedScrollInProgress.value = true
            }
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

    // 离开页面时恢复底栏显示 (特别是进入详情页或其他 Tab)
    DisposableEffect(Unit) {
        onDispose {
            setBottomBarVisible(true)
            bottomBarChromeScrollOffset.value = 0f
            bottomBarScrollState.value = DynamicBottomBarScrollState()
        }
    }

    AppScaffold(
        // 顶栏位于各自的动画布局中，外层仅负责消息提示。
        contentBackdropEnabled = false,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            com.android.purebilibili.core.ui.components.AppSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = com.android.purebilibili.core.ui.LocalBottomBarContentPadding.current),
            )
        },
        containerColor = Color.Transparent // 透明背景以显示渐变
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 背景层 - 自适应 MaterialTheme
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .dynamicPageBackground()
            ) {
                 // 移除光晕 Canvas，保持纯净背景
            }

            //  [新增] 模式切换动画（接入与全站一致的光学虚化柔焦过渡）
            val modeMotionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current &&
                !com.android.purebilibili.core.ui.LocalSystemReduceMotion.current
            val modeBlurAllowed = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
            var activeDynamicBackdrop by remember { mutableStateOf<Backdrop?>(null) }
            AnimatedContent(
                targetState = displayMode,
                transitionSpec = {
                    if (!modeMotionEnabled) {
                        (androidx.compose.animation.EnterTransition.None togetherWith
                            androidx.compose.animation.ExitTransition.None).using(null)
                    } else {
                        val enterFade = tween<Float>(
                            durationMillis = 360,
                            easing = com.android.purebilibili.core.ui.motion.AppMotionEasing.IosEaseInOut,
                        )
                        val exitFade = tween<Float>(
                            durationMillis = 180,
                            easing = com.android.purebilibili.core.ui.motion.AppMotionEasing.EmphasizedExit,
                        )
                        val enterSlide = tween<androidx.compose.ui.unit.IntOffset>(
                            durationMillis = 360,
                            easing = com.android.purebilibili.core.ui.motion.AppMotionEasing.IosEaseInOut,
                        )
                        val exitSlide = tween<androidx.compose.ui.unit.IntOffset>(
                            durationMillis = 180,
                            easing = com.android.purebilibili.core.ui.motion.AppMotionEasing.EmphasizedExit,
                        )
                        //  根据切换方向使用不同动画
                        val slideDirection = if (targetState.isHorizontalUserList()) {
                            // 从侧边栏切换到横向：向左滑出+淡出，向左滑入+淡入
                            (slideInHorizontally(enterSlide) { -it / 6 } + fadeIn(animationSpec = enterFade)) togetherWith
                            (slideOutHorizontally(exitSlide) { it / 6 } + fadeOut(animationSpec = exitFade))
                        } else {
                            // 从横向切换到侧边栏：向右滑出+淡出，向右滑入+淡入
                            (slideInHorizontally(enterSlide) { it / 6 } + fadeIn(animationSpec = enterFade)) togetherWith
                            (slideOutHorizontally(exitSlide) { -it / 6 } + fadeOut(animationSpec = exitFade))
                        }
                        slideDirection.using(SizeTransform(clip = false))
                    }
                },
                label = "displayModeTransition"
            ) { targetMode ->
                val modeBlurProgress = transition.animateFloat(
                    transitionSpec = {
                        if (!modeMotionEnabled) {
                            tween(0)
                        } else if (targetState == androidx.compose.animation.EnterExitState.Visible) {
                            tween(
                                durationMillis = 360,
                                easing = com.android.purebilibili.core.ui.motion.AppMotionEasing.IosEaseInOut,
                            )
                        } else {
                            tween(
                                durationMillis = 180,
                                easing = com.android.purebilibili.core.ui.motion.AppMotionEasing.EmphasizedExit,
                            )
                        }
                    },
                    label = "displayModeBlurProgress",
                ) { enterExit ->
                    if (enterExit == androidx.compose.animation.EnterExitState.Visible) 0f else 1f
                }
                val modeBlurCache = remember { com.android.purebilibili.core.ui.transition.BlurRenderEffectCache() }
                val modeTransitionModifier = if (modeMotionEnabled) {
                    Modifier.graphicsLayer {
                        val raw = modeBlurProgress.value.coerceIn(0f, 1f)
                        if (raw > 0.001f) {
                            val frame = com.android.purebilibili.core.ui.components.resolveListSortBlurVisualFrame(
                                progress = raw,
                                direction = 0,
                                blurAllowed = modeBlurAllowed,
                                exiting = false,
                            )
                            scaleX = frame.scale
                            scaleY = frame.scale
                            renderEffect = if (frame.blurRadiusDp > 0.05f) {
                                modeBlurCache.resolve(frame.blurRadiusDp * this.density)
                            } else {
                                null
                            }
                        } else {
                            scaleX = 1f
                            scaleY = 1f
                            renderEffect = null
                        }
                    }
                } else {
                    Modifier
                }
                // Each animated layout owns one source; outgoing/incoming trees must not share it.
                val dynamicDockSource = if (
                    appThemeConfig.progressiveTopBlurEnabled ||
                    appThemeConfig.headerBlurEnabled ||
                    appThemeConfig.liquidGlassEnabled
                ) {
                    com.android.purebilibili.core.ui.blur.rememberChromeBackdropSource(
                        progressiveTopBlur = appThemeConfig.progressiveTopBlurEnabled && !appThemeConfig.headerBlurEnabled,
                    )
                } else {
                    null
                }
                val dynamicDockBackdrop = dynamicDockSource?.takeIf {
                    !(activePresentation.isLoading && activePresentation.items.isEmpty()) && it.canDrawTopChrome
                }?.backdrop
                SideEffect {
                    if (activeDynamicBackdrop != dynamicDockBackdrop) {
                        activeDynamicBackdrop = dynamicDockBackdrop
                    }
                }
                Box(modifier = Modifier.fillMaxSize().then(modeTransitionModifier)) {
                //  根据布局模式选择不同布局
                when (targetMode) {
                    DynamicDisplayMode.SIDEBAR,
                    DynamicDisplayMode.SIDEBAR_RIGHT,
                    DynamicDisplayMode.DRAWER_LEFT,
                    DynamicDisplayMode.DRAWER_RIGHT -> {
                        val sidebarOnRight = targetMode.isRightAligned()
                        @Composable
                        fun UpPanelSidebar() {
                            DynamicSidebar(
                                chromeBackdrop = dynamicDockBackdrop,
                                users = displayUsers,
                                selectedUserId = selectedUserId.takeIf { isSelectedUserTabActive },
                                selfUid = selfUid,
                                isExpanded = isSidebarExpanded,
                                userListState = sidebarUserListState,
                                showLiveUsers = sidebarLiveUsersVisible,
                                onToggleLiveUsers = viewModel::toggleSidebarLiveUsers,
                                onLiveClick = onLiveClick,
                                onUserClick = { userId ->
                                    handleUserSelection(userId)
                                    if (targetMode.isDrawer() && isSidebarExpanded) {
                                        viewModel.toggleSidebar()
                                    }
                                },
                                showHiddenUsers = showHiddenUsers,
                                hiddenCount = effectiveHiddenCount,
                                uplistUpdateMids = state.uplistUpdateMids,
                                upListSortMode = upListSortMode,
                                onToggleShowHidden = { viewModel.toggleShowHiddenUsers() },
                                onTogglePin = { viewModel.togglePinUser(it) },
                                onToggleHidden = { viewModel.toggleHiddenUser(it) },
                                onToggleExpand = { viewModel.toggleSidebar() },
                                topPadding = statusBarHeight,
                                onBackClick = {
                                    if (targetMode.isDrawer()) {
                                        viewModel.toggleSidebar()
                                    } else {
                                        onBack()
                                    }
                                }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padding)
                        ) {
                        if (isDynamicFeedTabActive && !sidebarOnRight && (!targetMode.isDrawer() || isSidebarExpanded)) {
                            UpPanelSidebar()
                        }

                        // 内容区
                        Box(modifier = Modifier.fillMaxSize().weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        dynamicDockSource?.modifier ?: Modifier
                                    )
                                    .then(
                                        if (dynamicTopBarHazeState != null &&
                                            com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current
                                        ) {
                                            Modifier.hazeSourceCompat(state = dynamicTopBarHazeState)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .dynamicFeedBackground()
                            ) {
                            HorizontalPager(
                                state = pagerState,
                                userScrollEnabled = false,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalPriorityHorizontalPagerSwipe(pagerState),
                                key = { page -> resolveDynamicPagerTabKey(visibleTabs, page) }
                            ) { page ->
                                val pageScrollBarAllowed = remember(pagerState, page) {
                                    derivedStateOf {
                                        pagerState.settledPage == page && !pagerState.isScrollInProgress
                                    }
                                }
                                CompositionLocalProvider(
                                    com.android.purebilibili.core.ui.components.LocalScrollBarAllowed provides (
                                        com.android.purebilibili.core.ui.components.LocalScrollBarAllowed.current &&
                                            pageScrollBarAllowed.value
                                    )
                                ) {
                                val tab = visibleTabs.getOrNull(page) ?: return@CompositionLocalProvider
                                val pageListState = requireNotNull(listStates[tab.logicalIndex])
                                val pageListTopExtra = resolveDynamicListTopPaddingExtraDp(
                                    isHorizontalMode = false,
                                    actionDockCollapsed = dynamicTopActionsCollapsed,
                                    fontScale = density.fontScale,
                                ).dp
                                if (tab.kind == DynamicTabKind.WATCH_LATER && embeddedCollectionViewModel != null) {
                                    com.android.purebilibili.feature.dynamic.components.DynamicEmbeddedWatchLaterPane(
                                        viewModel = embeddedCollectionViewModel,
                                        isActiveTab = isPageEffectivelyActive && displayedLogicalTab == tab.logicalIndex,
                                        listState = pageListState,
                                        statusBarHeight = statusBarHeight,
                                        topPaddingExtra = pageListTopExtra,
                                        bottomPadding = dynamicListBottomPadding,
                                        onVideoClick = onVideoClick,
                                        onLoginClick = onLoginClick,
                                        onOpenFullPage = onOpenWatchLaterPage,
                                        onFeedback = showFeedback,
                                        modifier = Modifier.nestedScroll(bottomBarScrollConnection),
                                    )
                                } else if (tab.kind == DynamicTabKind.HISTORY && embeddedCollectionViewModel != null) {
                                    com.android.purebilibili.feature.dynamic.components.DynamicEmbeddedHistoryPane(
                                        viewModel = embeddedCollectionViewModel,
                                        isActiveTab = isPageEffectivelyActive && displayedLogicalTab == tab.logicalIndex,
                                        listState = pageListState,
                                        statusBarHeight = statusBarHeight,
                                        topPaddingExtra = pageListTopExtra,
                                        bottomPadding = dynamicListBottomPadding,
                                        onVideoClick = onVideoClick,
                                        onBangumiClick = onBangumiClick,
                                        onLiveClick = onLiveClick,
                                        onArticleClick = onArticleClick,
                                        onLoginClick = onLoginClick,
                                        onOpenFullPage = onOpenHistoryPage,
                                        modifier = Modifier.nestedScroll(bottomBarScrollConnection),
                                    )
                                } else {
                                val pagePresentation = remember(
                                    state,
                                    tab.logicalIndex,
                                    selectedUserId,
                                ) {
                                    resolveDynamicPagePresentation(state, tab.logicalIndex, selectedUserId)
                                }
                                val pageFilteredItems = remember(
                                    pagePresentation.items,
                                    feedFilterState,
                                    selectedFollowGroupMembers,
                                ) {
                                    filterDynamicFeedItems(
                                        items = pagePresentation.items,
                                        filter = feedFilterState,
                                        selectedGroupMemberMids = selectedFollowGroupMembers,
                                    )
                                }
                                LaunchedEffect(pagePresentation.items, feedFilterState) {
                                    if (feedFilterState.hasTypeFilter) {
                                        recordFilteredDynamicFeedTypeHits(pagePresentation.items, feedFilterState)
                                    }
                                }
                                val pageDividerIndex = remember(pagePresentation, pageFilteredItems) {
                                    if (pagePresentation.isSelectedUserFeed) {
                                        -1
                                    } else {
                                        resolveOldContentDividerIndex(
                                            displayKeys = pageFilteredItems.map(::dynamicFeedItemKey),
                                            boundaryKey = pagePresentation.incrementalRefreshBoundaryKey,
                                            showDivider = pagePresentation.incrementalPrependedCount > 0
                                        )
                                    }
                                }
                                val pageDividerLabel = if (tab.logicalIndex == 0) {
                                    stringResource(R.string.sm_dyn_prev_all)
                                } else {
                                    stringResource(R.string.sm_dyn_prev_tab, tab.localizedTitle())
                                }
                                // Overlay top bar (not Scaffold-padded) — anchor indicator under chrome.
                                val dynamicRefreshIndicatorTopInset =
                                    statusBarHeight + pageListTopExtra
                                val pagePullRefreshState = rememberPullToRefreshState()
                                AdaptivePullToRefreshBox(
                                    isRefreshing = isRefreshing && tab.logicalIndex == activeSelectedTab,
                                    onRefresh = { viewModel.refresh(tab.logicalIndex) },
                                    state = pagePullRefreshState,
                                    indicatorTopInset = dynamicRefreshIndicatorTopInset,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    DynamicList(
                                        state = state,
                                        activeLoading = pagePresentation.isLoading,
                                        activeError = pagePresentation.error,
                                        onRetry = { viewModel.retryDynamicFeed(tab.logicalIndex) },
                                        hasMore = pagePresentation.hasMore,
                                        isSelectedUserTabActive = pagePresentation.isSelectedUserFeed,
                                        selectedUserId = selectedUserId,
                                        logicalTab = tab.logicalIndex,
                                        filteredItems = pageFilteredItems,
                                        listState = pageListState,
                                        statusBarHeight = statusBarHeight,
                                        topPaddingExtra = pageListTopExtra,
                                        bottomPadding = dynamicListBottomPadding,
                                        oldContentDividerIndex = pageDividerIndex,
                                        oldContentDividerLabel = pageDividerLabel,
                                        onVideoClick = onVideoClick,
                                        onBangumiClick = onBangumiClick,
                                        onArticleClick = onArticleClick,
                                        onDynamicDetailClick = onDynamicDetailClick,
                                        onUnfoldRelatedClick = unfoldRelatedDynamics,
                                        onUserClick = onUserClick,
                                        onTopicClick = onTopicClick,
                                        onTopicKeywordClick = onTopicKeywordClick,
                                        onLiveClick = onLiveClick,
                                        onMusicClick = onMusicClick,
                                        onCollectionClick = onCollectionClick,
                                        onCourseClick = onCourseClick,
                                        onOpenLink = onOpenLink,
                                        onSaveDynamicClick = onSaveDynamicClick ?: saveDynamicFallback,
                                        onShareToMessageClick = onShareToMessageClick ?: { pendingMessageShare = it },
                                        onCheckDynamicClick = checkDynamicFallback,
                                        onReserveClick = viewModel::toggleDynamicReserve,
                                        onLoginClick = onLoginClick,
                                        gifImageLoader = gifImageLoader,
                                        onCommentClick = onDynamicDetailClick,
                                        onRepostClick = { showRepostDialog = it },
                                        onLikeClick = { dynamicId ->
                                            viewModel.likeDynamic(dynamicId) { success, msg ->
                                                if (msg.isNotBlank() && com.android.purebilibili.feature.comment.shouldShowLikeFeedbackMessage(
                                                        success = success,
                                                        bannerEnabled = com.android.purebilibili.core.store.SettingsManager.isLikeFeedbackBannerEnabledSync(context),
                                                    )
                                                ) {
                                                    showFeedback(msg)
                                                }
                                            }
                                        },
                                        onWatchLaterClick = { aid ->
                                            viewModel.addToWatchLater(aid) { _, msg ->
                                                showFeedback(msg)
                                            }
                                        },
                                        onDeleteClick = { action ->
                                            viewModel.deleteDynamic(action) { _, msg ->
                                                showFeedback(msg)
                                            }
                                        },
                                        onManageAction = manageActionCallback,
                                        likedDynamics = likedDynamics,
                                        likeOverrides = likeOverrides,
                                        feedLayoutMode = dynamicFeedLayoutMode,
                                        modifier = Modifier.nestedScroll(bottomBarScrollConnection)
                                    )
                                }
                                }
                                }
                            }
                            }

                            // 顶栏（下滑折叠，回顶复现）
                            BottomBarMatchedDockVisibility(
                                visible = !shouldCollapseTopBar,
                                edge = BottomBarMatchedDockEdge.TOP,
                                modifier = Modifier.align(Alignment.TopCenter),
                                animateScale = false,
                            ) {
                                DynamicTopBarWithTabs(
                                    selectedTab = displayedTabIndex,
                                    tabs = tabTitles,
                                    onTabSelected = onDynamicTabSelected,
                                    displayMode = displayMode,
                                    onDisplayModeChange = { viewModel.setDisplayMode(it) },
                                    authorSearchSource = authorSearchSource,
                                    onFilterClick = if (isDynamicFeedTabActive) openFilterSheet else null,
                                    isFilterActive = feedFilterState.isActive,
                                    onUpdateWindowClick = if (isDynamicFeedTabActive) openUpUpdateWindowSheet else null,
                                    onAuthorSearchClick = if (isDynamicFeedTabActive) {
                                        {
                                            // 侧栏入口是普通作者搜索，不能带上次底栏预填的关键词；
                                            // 不在 dialog dismiss 时清，避免冲掉用户正在输入的词。
                                            // 宿主空闲时行为与原来一致；若恰好 busy 则同样挂起，避免被拒。
                                            requestAuthorSearch("")
                                        }
                                    } else null,
                                    onPublishClick = if (isDynamicFeedTabActive) {
                                        {
                                            editingReplyOid = null
                                            editingReplyType = 0
                                            editingDynamicId = null
                                            editingDraft = com.android.purebilibili.feature.dynamic.components.DynamicDraftStore.load(context, selfUid)
                                                ?: com.android.purebilibili.data.model.response.DynamicPublishDraft(text = "")
                                            showPublishDialog = true
                                        }
                                    } else null,
                                    showDynamicMoreActions = isDynamicFeedTabActive,
                                    onOpenFullCollectionClick = when (displayedTabKind) {
                                        DynamicTabKind.WATCH_LATER -> onOpenWatchLaterPage
                                        DynamicTabKind.HISTORY -> onOpenHistoryPage
                                        DynamicTabKind.FEED -> null
                                    },
                                    openFullCollectionLabel = when (displayedTabKind) {
                                        DynamicTabKind.WATCH_LATER -> "打开完整稍后再看"
                                        DynamicTabKind.HISTORY -> "打开完整历史记录"
                                        DynamicTabKind.FEED -> null
                                    },
                                    actionDockCollapsed = dynamicTopActionsCollapsed,
                                    onActionDockCollapsedChange = onDynamicTopActionsCollapsedChange,
                                    publishSkinDecoration = publishSkinDecoration,
                                    dockBackdrop = dynamicDockBackdrop,
                                    hazeState = dynamicTopBarHazeState,
                                    indicatorPositionProvider = dynamicTabIndicatorPositionProvider,
                                    isScrollInProgressProvider = dynamicTabScrollInProgressProvider,
                                )
                            }

                            if (isDynamicFeedTabActive) {
                            // 错误提示
                            ErrorOverlay(
                                error = activeError,
                                activeItemsCount = filteredItems.size,
                                onLoginClick = onLoginClick,
                                onRetry = {
                                    if (isSelectedUserTabActive) {
                                        viewModel.retryDynamicFeed(displayedLogicalTab)
                                    } else {
                                        viewModel.refresh(displayedLogicalTab)
                                    }
                                },
                                modifier = Modifier.align(Alignment.Center)
                            )
                            }

                            if (isDynamicFeedTabActive && targetMode.isDrawer() && !isSidebarExpanded) {
                                AppSmallFloatingActionButton(
                                    onClick = { viewModel.toggleSidebar() },
                                    modifier = Modifier
                                        .align(if (sidebarOnRight) Alignment.CenterEnd else Alignment.CenterStart)
                                        .padding(8.dp)
                                ) {
                                    AppText(
                                        text = if (sidebarOnRight) "‹" else "›",
                                        style = MaterialTheme.typography.headlineMedium
                                    )
                                }
                            }
                        }
                        if (isDynamicFeedTabActive && sidebarOnRight && (!targetMode.isDrawer() || isSidebarExpanded)) {
                            UpPanelSidebar()
                        }
                    }
                }

                DynamicDisplayMode.HORIZONTAL -> {
                    // 横向模式（UP 主列表在顶部）
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    dynamicDockSource?.modifier ?: Modifier
                                )
                                .then(
                                    if (dynamicTopBarHazeState != null &&
                                        com.android.purebilibili.core.ui.blur.LocalChromeBackdropRecordingAllowed.current
                                    ) {
                                        Modifier.hazeSourceCompat(state = dynamicTopBarHazeState)
                                    } else {
                                        Modifier
                                    }
                                )
                                .dynamicFeedBackground()
                        ) {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = false,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalPriorityHorizontalPagerSwipe(pagerState),
                            key = { page -> resolveDynamicPagerTabKey(visibleTabs, page) }
                        ) { page ->
                            val pageScrollBarAllowed = remember(pagerState, page) {
                                derivedStateOf {
                                    pagerState.settledPage == page && !pagerState.isScrollInProgress
                                }
                            }
                            CompositionLocalProvider(
                                com.android.purebilibili.core.ui.components.LocalScrollBarAllowed provides (
                                    com.android.purebilibili.core.ui.components.LocalScrollBarAllowed.current &&
                                        pageScrollBarAllowed.value
                                )
                            ) {
                            val tab = visibleTabs.getOrNull(page) ?: return@CompositionLocalProvider
                            val pageListState = requireNotNull(listStates[tab.logicalIndex])
                            val pageListTopExtra = resolveDynamicListTopPaddingExtraDp(
                                isHorizontalMode = tab.kind == DynamicTabKind.FEED,
                                actionDockCollapsed = dynamicTopActionsCollapsed,
                                fontScale = density.fontScale,
                                shouldShowHorizontalUserList = shouldShowHorizontalUserList && tab.kind == DynamicTabKind.FEED,
                            ).dp
                            if (tab.kind == DynamicTabKind.WATCH_LATER && embeddedCollectionViewModel != null) {
                                com.android.purebilibili.feature.dynamic.components.DynamicEmbeddedWatchLaterPane(
                                    viewModel = embeddedCollectionViewModel,
                                    isActiveTab = isPageEffectivelyActive && displayedLogicalTab == tab.logicalIndex,
                                    listState = pageListState,
                                    statusBarHeight = statusBarHeight,
                                    topPaddingExtra = pageListTopExtra,
                                    bottomPadding = dynamicListBottomPadding,
                                    onVideoClick = onVideoClick,
                                    onLoginClick = onLoginClick,
                                    onOpenFullPage = onOpenWatchLaterPage,
                                    onFeedback = showFeedback,
                                    modifier = Modifier.nestedScroll(bottomBarScrollConnection),
                                )
                            } else if (tab.kind == DynamicTabKind.HISTORY && embeddedCollectionViewModel != null) {
                                com.android.purebilibili.feature.dynamic.components.DynamicEmbeddedHistoryPane(
                                    viewModel = embeddedCollectionViewModel,
                                    isActiveTab = isPageEffectivelyActive && displayedLogicalTab == tab.logicalIndex,
                                    listState = pageListState,
                                    statusBarHeight = statusBarHeight,
                                    topPaddingExtra = pageListTopExtra,
                                    bottomPadding = dynamicListBottomPadding,
                                    onVideoClick = onVideoClick,
                                    onBangumiClick = onBangumiClick,
                                    onLiveClick = onLiveClick,
                                    onArticleClick = onArticleClick,
                                    onLoginClick = onLoginClick,
                                    onOpenFullPage = onOpenHistoryPage,
                                    modifier = Modifier.nestedScroll(bottomBarScrollConnection),
                                )
                            } else {
                            val pagePresentation = remember(
                                state,
                                tab.logicalIndex,
                                selectedUserId,
                            ) {
                                resolveDynamicPagePresentation(state, tab.logicalIndex, selectedUserId)
                            }
                            val pageFilteredItems = remember(
                                pagePresentation.items,
                                feedFilterState,
                                selectedFollowGroupMembers,
                            ) {
                                filterDynamicFeedItems(
                                    items = pagePresentation.items,
                                    filter = feedFilterState,
                                    selectedGroupMemberMids = selectedFollowGroupMembers,
                                )
                            }
                            LaunchedEffect(pagePresentation.items, feedFilterState) {
                                if (feedFilterState.hasTypeFilter) {
                                    recordFilteredDynamicFeedTypeHits(pagePresentation.items, feedFilterState)
                                }
                            }
                            val pageDividerIndex = remember(pagePresentation, pageFilteredItems) {
                                if (pagePresentation.isSelectedUserFeed) {
                                    -1
                                } else {
                                    resolveOldContentDividerIndex(
                                        displayKeys = pageFilteredItems.map(::dynamicFeedItemKey),
                                        boundaryKey = pagePresentation.incrementalRefreshBoundaryKey,
                                        showDivider = pagePresentation.incrementalPrependedCount > 0
                                    )
                                }
                            }
                            val pageDividerLabel = if (tab.logicalIndex == 0) {
                                stringResource(R.string.sm_dyn_prev_all)
                            } else {
                                stringResource(R.string.sm_dyn_prev_tab, tab.localizedTitle())
                            }
                            val dynamicRefreshIndicatorTopInset =
                                statusBarHeight + pageListTopExtra
                            val pagePullRefreshState = rememberPullToRefreshState()
                            AdaptivePullToRefreshBox(
                                isRefreshing = isRefreshing && tab.logicalIndex == activeSelectedTab,
                                onRefresh = { viewModel.refresh(tab.logicalIndex) },
                                state = pagePullRefreshState,
                                indicatorTopInset = dynamicRefreshIndicatorTopInset,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                DynamicList(
                                    state = state,
                                    activeLoading = pagePresentation.isLoading,
                                    activeError = pagePresentation.error,
                                    onRetry = { viewModel.retryDynamicFeed(tab.logicalIndex) },
                                    hasMore = pagePresentation.hasMore,
                                    isSelectedUserTabActive = pagePresentation.isSelectedUserFeed,
                                    selectedUserId = selectedUserId,
                                    logicalTab = tab.logicalIndex,
                                    filteredItems = pageFilteredItems,
                                    listState = pageListState,
                                    statusBarHeight = statusBarHeight,
                                    topPaddingExtra = pageListTopExtra,
                                    bottomPadding = dynamicListBottomPadding,
                                    oldContentDividerIndex = pageDividerIndex,
                                    oldContentDividerLabel = pageDividerLabel,
                                    onVideoClick = onVideoClick,
                                    onBangumiClick = onBangumiClick,
                                    onArticleClick = onArticleClick,
                                    onDynamicDetailClick = onDynamicDetailClick,
                                    onUnfoldRelatedClick = unfoldRelatedDynamics,
                                    onUserClick = onUserClick,
                                    onTopicClick = onTopicClick,
                                    onTopicKeywordClick = onTopicKeywordClick,
                                    onLiveClick = onLiveClick,
                                    onMusicClick = onMusicClick,
                                    onCollectionClick = onCollectionClick,
                                    onCourseClick = onCourseClick,
                                    onOpenLink = onOpenLink,
                                    onSaveDynamicClick = onSaveDynamicClick ?: saveDynamicFallback,
                                    onShareToMessageClick = onShareToMessageClick ?: { pendingMessageShare = it },
                                    onCheckDynamicClick = checkDynamicFallback,
                                    onReserveClick = viewModel::toggleDynamicReserve,
                                    onLoginClick = onLoginClick,
                                    gifImageLoader = gifImageLoader,
                                    onCommentClick = onDynamicDetailClick,
                                    onRepostClick = { showRepostDialog = it },
                                    onLikeClick = { dynamicId ->
                                        viewModel.likeDynamic(dynamicId) { success, msg ->
                                            if (msg.isNotBlank() && com.android.purebilibili.feature.comment.shouldShowLikeFeedbackMessage(
                                                    success = success,
                                                    bannerEnabled = com.android.purebilibili.core.store.SettingsManager.isLikeFeedbackBannerEnabledSync(context),
                                                )
                                            ) {
                                                showFeedback(msg)
                                            }
                                        }
                                    },
                                    onWatchLaterClick = { aid ->
                                        viewModel.addToWatchLater(aid) { _, msg ->
                                            showFeedback(msg)
                                        }
                                    },
                                    onDeleteClick = { action ->
                                        viewModel.deleteDynamic(action) { _, msg ->
                                            showFeedback(msg)
                                        }
                                    },
                                    onManageAction = manageActionCallback,
                                    onLoadReplyInteractionStatus = { oid, type, onLoaded ->
                                        viewModel.loadReplyInteractionStatus(oid, type, onLoaded)
                                    },
                                    likedDynamics = likedDynamics,
                                    likeOverrides = likeOverrides,
                                    feedLayoutMode = dynamicFeedLayoutMode,
                                    modifier = Modifier.nestedScroll(bottomBarScrollConnection)
                                )
                            }
                            }
                            }
                        }
                        }

                        // 顶部区域：顶栏 + 横向用户列表
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                        ) {
                            // 顶栏（下滑折叠，回顶复现）
                            BottomBarMatchedDockVisibility(
                                visible = !shouldCollapseTopBar,
                                edge = BottomBarMatchedDockEdge.TOP,
                                modifier = Modifier.zIndex(1f),
                                animateScale = false,
                            ) {
                                DynamicTopBarWithTabs(
                                    selectedTab = displayedTabIndex,
                                    tabs = tabTitles,
                                    onTabSelected = onDynamicTabSelected,
                                    displayMode = displayMode,
                                    onDisplayModeChange = { viewModel.setDisplayMode(it) },
                                    authorSearchSource = authorSearchSource,
                                    onFilterClick = if (isDynamicFeedTabActive) openFilterSheet else null,
                                    isFilterActive = feedFilterState.isActive,
                                    onUpdateWindowClick = if (isDynamicFeedTabActive) openUpUpdateWindowSheet else null,
                                    onAuthorSearchClick = if (isDynamicFeedTabActive) {
                                        {
                                            // 侧栏入口是普通作者搜索，不能带上次底栏预填的关键词；
                                            // 不在 dialog dismiss 时清，避免冲掉用户正在输入的词。
                                            // 宿主空闲时行为与原来一致；若恰好 busy 则同样挂起，避免被拒。
                                            requestAuthorSearch("")
                                        }
                                    } else null,
                                    onPublishClick = if (isDynamicFeedTabActive) {
                                        {
                                            editingReplyOid = null
                                            editingReplyType = 0
                                            editingDynamicId = null
                                            editingDraft = com.android.purebilibili.feature.dynamic.components.DynamicDraftStore.load(context, selfUid)
                                                ?: com.android.purebilibili.data.model.response.DynamicPublishDraft(text = "")
                                            showPublishDialog = true
                                        }
                                    } else null,
                                    showDynamicMoreActions = isDynamicFeedTabActive,
                                    onOpenFullCollectionClick = when (displayedTabKind) {
                                        DynamicTabKind.WATCH_LATER -> onOpenWatchLaterPage
                                        DynamicTabKind.HISTORY -> onOpenHistoryPage
                                        DynamicTabKind.FEED -> null
                                    },
                                    openFullCollectionLabel = when (displayedTabKind) {
                                        DynamicTabKind.WATCH_LATER -> "打开完整稍后再看"
                                        DynamicTabKind.HISTORY -> "打开完整历史记录"
                                        DynamicTabKind.FEED -> null
                                    },
                                    actionDockCollapsed = dynamicTopActionsCollapsed,
                                    onActionDockCollapsedChange = onDynamicTopActionsCollapsedChange,
                                    publishSkinDecoration = publishSkinDecoration,
                                    dockBackdrop = dynamicDockBackdrop,
                                    hazeState = dynamicTopBarHazeState,
                                    indicatorPositionProvider = dynamicTabIndicatorPositionProvider,
                                    isScrollInProgressProvider = dynamicTabScrollInProgressProvider,
                                    shouldShowHorizontalUserList = shouldShowHorizontalUserList,
                                )
                            }

                            if (shouldShowHorizontalUserList) {
                                val expandedUserListHeightPx = with(density) {
                                    DynamicHorizontalUserListReservedHeightDp.dp.roundToPx()
                                }
                                HorizontalUserList(
                                    users = displayUsers,
                                    selectedUserId = selectedUserId.takeIf { isSelectedUserTabActive },
                                    selfUid = selfUid,
                                    listState = horizontalUserListState,
                                    showHiddenUsers = showHiddenUsers,
                                    hiddenCount = effectiveHiddenCount,
                                    uplistUpdateMids = state.uplistUpdateMids,
                                    onUserClick = handleUserSelection,
                                    onLiveClick = onLiveClick,
                                    onToggleShowHidden = { viewModel.toggleShowHiddenUsers() },
                                    onTogglePin = { viewModel.togglePinUser(it) },
                                    onToggleHidden = { viewModel.toggleHiddenUser(it) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        // 与内容滚动逐像素联动：下滑时自然上收并裁切，回顶时完整恢复。
                                        .dynamicScrollCollapseLayout(
                                            expandedHeightPx = expandedUserListHeightPx,
                                            listStateProvider = { activeListState },
                                        )
                                )
                            }
                        }

                        if (isDynamicFeedTabActive) {
                        ErrorOverlay(
                            error = activeError,
                            activeItemsCount = filteredItems.size,
                            onLoginClick = onLoginClick,
                            onRetry = {
                                if (isSelectedUserTabActive) {
                                    viewModel.retryDynamicFeed(displayedLogicalTab)
                                } else {
                                    viewModel.refresh(displayedLogicalTab)
                                }
                            },
                            modifier = Modifier.align(Alignment.Center)
                        )
                        }
                    }
                    }
                }
                }
            }

            AppLiquidGlassBackToTopButton(
                visible = rememberBackToTopButtonEnabled() && shouldShowBackToTop,
                statusBarCanScroll = {
                    isCurrentPage && !showFilterSheet && showRepostDialog == null &&
                        !showPublishDialog && activeListState?.canScrollBackward == true
                },
                onClick = {
                    scope.launch {
                        scrollDynamicFeedToTop(DynamicScrollRequest.SCROLL_TO_TOP)
                    }
                },
                backdrop = activeDynamicBackdrop,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = AppSpacingTokens.Large + AppSpacingTokens.ExtraSmall, bottom = dynamicListBottomPadding + AppSpacingTokens.Medium),
            )
            com.android.purebilibili.feature.plugin.QuickContentFilterHost(
                pendingFeedback = pendingQuickFilterFeedback,
                onDismissFeedback = { pendingQuickFilterFeedback = null },
                editingTarget = editingQuickFilterTarget,
                onOpenEditor = { editingQuickFilterTarget = it },
                onDismissEditor = { editingQuickFilterTarget = null },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            val locatorRefreshKey = "$displayedLogicalTab:${activePresentation.incrementalRefreshBoundaryKey}"
            var oldContentLocatorDismissed by rememberSaveable(locatorRefreshKey) {
                mutableStateOf(false)
            }
            if (refreshLocatorButtonVisible && oldContentDividerIndex >= 0 && !oldContentLocatorDismissed) {
                com.android.purebilibili.feature.home.components.LastPositionPill(
                    refreshKey = locatorRefreshKey,
                    visible = isCurrentPage,
                    // 内容录制在 AnimatedContent 内，定位按钮在其外侧。
                    backdrop = activeDynamicBackdrop,
                    onDismiss = { oldContentLocatorDismissed = true },
                    onClick = {
                        val gridIndex = resolveDynamicRefreshDividerGridIndex(oldContentDividerIndex)
                        if (gridIndex >= 0) {
                            scope.launch { activeListState?.animateScrollToItem(gridIndex) }
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = AppSpacingTokens.Large + AppSpacingTokens.ExtraSmall,
                            end = AppSpacingTokens.Large + AppSpacingTokens.ExtraSmall,
                            top = statusBarHeight + AppSpacingTokens.Medium,
                            bottom = dynamicListBottomPadding + AppSpacingTokens.Medium,
                        ),
                )
            }
        }
    }

    val authorSearchGlassHandled = com.android.purebilibili.core.ui.components.AppGlassMenu(
        expanded = showAuthorSearch,
        onDismissRequest = dismissAuthorSearch,
        source = authorSearchSource,
        title = stringResource(R.string.sm_dyn_search_up),
        placement = if (authorSearchSource.isAvailable)
            com.android.purebilibili.core.ui.components.AppGlassMenuPlacement.ANCHOR_END
        else com.android.purebilibili.core.ui.components.AppGlassMenuPlacement.CENTER,
        minWidth = 0.dp,
        maxWidth = 400.dp,
        maxHeight = 520.dp,
        interactiveContent = true,
    ) {
        val dismissAfterAnimation = com.android.purebilibili.core.ui.components.LocalAppGlassPanelDismissAction.current
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            com.android.purebilibili.feature.dynamic.components.DynamicAuthorSearchContent(
                users = followedUsers,
                isLoading = authorSearchLoading,
                initialQuery = pendingAuthorQuery,
                onComposed = onAuthorSearchComposed,
                onAuthorSelected = { uid ->
                    // 页内筛选，绝不 push Space；下一份日志可据此确认点击语义。
                    Logger.w(DYNAMIC_SEARCH_DIAG_TAG) { "stage=resultSelect, surface=glass, uidValid=${uid > 0L}" }
                    if (dismissAfterAnimation != null) dismissAfterAnimation { handleUserSelection(uid) }
                    else { showAuthorSearch = false; handleUserSelection(uid) }
                },
            )
            AppTextButton(onClick = {
                if (dismissAfterAnimation != null) dismissAfterAnimation {} else showAuthorSearch = false
            }) { AppText(stringResource(R.string.common_close)) }
        }
    }
    LaunchedEffect(showAuthorSearch, pendingAuthorQuery, authorSearchGlassHandled) {
        if (showAuthorSearch) {
            Logger.w(DYNAMIC_SEARCH_DIAG_TAG) {
                "stage=panel, prefLen=${pendingAuthorQuery.length}, " +
                    "followedSize=${viewModel.followedUsers.value.size}, glassHandled=$authorSearchGlassHandled"
            }
        }
    }
    if (showUpUpdateWindowSheet) {
        val allTimelinePage = state.timelinePage("all")
        val videoTimelinePage = state.timelinePage("video")
        com.android.purebilibili.feature.dynamic.components.DynamicUpUpdateWindowSheet(
            allTimelineItems = allTimelinePage.items,
            allTimelineHasMore = allTimelinePage.hasMore,
            videoTimelineItems = videoTimelinePage.items,
            videoTimelineHasMore = videoTimelinePage.hasMore,
            followedUsers = followedUsers,
            isLoadingFollowings = authorSearchLoading,
            uplistUpdateMids = state.uplistUpdateMids,
            followGroups = followGroups,
            selectedFollowGroupTagId = feedFilterState.selectedFollowGroupTagId,
            selectedGroupMemberMids = selectedFollowGroupMembers,
            isLoadingGroupMembers = isLoadingSelectedGroupMembers,
            scanState = timelineWindowScanState,
            onSelectFollowGroup = selectFollowGroup,
            onScanTimeline = { requestType, targetStartSec, maxPages ->
                viewModel.scanTimelineForUpdateWindow(
                    requestType = requestType,
                    targetStartSec = targetStartSec,
                    maxPagesPerBatch = maxPages,
                )
            },
            onCancelScan = { viewModel.cancelTimelineWindowScan() },
            onSelectAuthor = { uid, preferVideoTab ->
                showUpUpdateWindowSheet = false
                val targetTab = if (preferVideoTab) 1 else resolveDynamicAuthorSelectionTab(displayedLogicalTab)
                if (targetTab == 0) authorFeedTabEnabled = true
                viewModel.setSelectedTab(targetTab)
                viewModel.selectUser(uid)
            },
            onDismiss = { showUpUpdateWindowSheet = false },
        )
    }
    if (showFilterSheet) {
        com.android.purebilibili.feature.dynamic.components.DynamicFilterSheet(
            filterState = feedFilterState,
            followGroups = followGroups,
            isLoadingGroupMembers = isLoadingSelectedGroupMembers,
            upListSortMode = upListSortMode,
            onUpListSortModeChange = { mode ->
                scope.launch {
                    com.android.purebilibili.core.store.home.DynamicSettingsStore.setUpListSortMode(context, mode)
                }
            },
            upListRedDotSink = upListRedDotSink,
            onUpListRedDotSinkChange = { enabled ->
                scope.launch {
                    com.android.purebilibili.core.store.home.DynamicSettingsStore.setUpListRedDotSink(context, enabled)
                }
            },
            onFilterChange = updateFeedTypeFilter,
            onSelectFollowGroup = selectFollowGroup,
            onDismiss = { showFilterSheet = false },
        )
    }
    if (showAuthorSearch && !authorSearchGlassHandled) {
        com.android.purebilibili.feature.dynamic.components.DynamicAuthorSearchDialog(
            users = followedUsers,
            isLoading = authorSearchLoading,
            initialQuery = pendingAuthorQuery,
            onComposed = onAuthorSearchComposed,
            onAuthorSelected = { uid ->
                Logger.w(DYNAMIC_SEARCH_DIAG_TAG) { "stage=resultSelect, surface=dialog, uidValid=${uid > 0L}" }
                showAuthorSearch = false
                handleUserSelection(uid)
            },
            onDismiss = dismissAuthorSearch,
        )
    }

    //  [新增] 转发弹窗
    showRepostDialog?.let { dynamicId ->
        RepostDialog(
            contentKey = dynamicId,
            onDismiss = { showRepostDialog = null },
            onRepost = { content, alsoComment, richContents, topic, onComplete ->
                viewModel.repostDynamic(dynamicId, content, alsoComment, richContents, topic) { success, msg ->
                    showFeedback(msg)
                    if (success) showRepostDialog = null
                    onComplete(success)
                }
            }
        )
    }

    //  发布动态：图片 / 投票 / 预约走原生选择器和对话框
    if (showPublishDialog) {
        val isEditing = !editingDynamicId.isNullOrBlank()
        var submitting by remember { mutableStateOf(false) }
        var publishError by remember { mutableStateOf<String?>(null) }
        DynamicPublishComposer(
            initialDraft = editingDraft,
            isEditing = isEditing,
            submitting = submitting,
            errorMessage = publishError,
            replyOid = editingReplyOid,
            replyType = editingReplyType,
            draftAccountId = selfUid.takeIf { it > 0 && !isEditing },
            onDismiss = {
                showPublishDialog = false
                editingDynamicId = null
                editingReplyOid = null
                editingReplyType = 0
                editingDraft = com.android.purebilibili.data.model.response.DynamicPublishDraft(text = "")
            },
            onSubmit = { draft ->
                val editId = editingDynamicId
                submitting = true
                publishError = null
                if (editId.isNullOrBlank()) {
                    viewModel.publishDynamic(draft = draft, context = context) { success, msg ->
                        showFeedback(msg)
                        if (success) {
                            dynamicMenuScope.launch {
                                val clearResult = com.android.purebilibili.feature.dynamic.components.DynamicDraftStore.clear(context, selfUid)
                                if (clearResult.isFailure) showFeedback(context.getString(R.string.sm_dyn_publish_clear_failed))
                                submitting = false
                                showPublishDialog = false
                                editingDraft = com.android.purebilibili.data.model.response.DynamicPublishDraft(text = "")
                            }
                        } else {
                            submitting = false
                            publishError = msg
                        }
                    }
                } else {
                    viewModel.editDynamic(context, editId, draft) { success, msg ->
                        showFeedback(msg)
                        submitting = false
                        if (success) {
                            showPublishDialog = false
                            editingDynamicId = null
                            editingDraft = com.android.purebilibili.data.model.response.DynamicPublishDraft(text = "")
                        } else {
                            publishError = msg
                        }
                    }
                }
            }
        )
    }

    pendingReport?.let { reportAction ->
        var selectedReason by remember { mutableStateOf(resolveDynamicReportReasons().first()) }
        var otherDesc by remember { mutableStateOf("") }
        AppAlertDialog(
            onDismissRequest = { pendingReport = null },
            title = { AppText(stringResource(R.string.sm_dyn_report_title)) },
            text = {
                Column {
                    resolveDynamicReportReasons().forEach { reason ->
                        AppListItem(
                            headlineContent = { AppText(localizedDynamicReportReasonLabel(reason.type, reason.label)) },
                            trailingContent = {
                                AppRadioButton(
                                    selected = reason.type == selectedReason.type,
                                    onClick = { selectedReason = reason }
                                )
                            },
                            modifier = Modifier.appActionClickable { selectedReason = reason }
                        )
                    }
                    if (selectedReason.type == 0) {
                        AppTextField(
                            value = otherDesc,
                            onValueChange = { otherDesc = it },
                            placeholder = stringResource(R.string.sm_dyn_report_other_hint),
                            singleLine = false,
                            minLines = 2
                        )
                    }
                }
            },
            confirmButton = {
                AppDialogAction(
                    onClick = {
                        viewModel.reportDynamic(
                            action = reportAction,
                            reasonType = selectedReason.type,
                            reasonDesc = otherDesc
                        ) { _, msg ->
                            showFeedback(msg)
                            pendingReport = null
                        }
                    }
                ) {
                    AppText(stringResource(R.string.common_submit))
                }
            },
            dismissButton = {
                AppDialogAction(onClick = { pendingReport = null }) {
                    AppText(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    pendingMessageShare?.let { shareItem ->
        DynamicShareToMessageDialog(
            item = shareItem,
            onDismiss = { pendingMessageShare = null },
            onResult = { _, message ->
                showFeedback(message)
            },
        )
    }
}

@Composable
internal fun rememberDynamicUserGridState(selectedUserId: Long?): LazyStaggeredGridState =
    key(selectedUserId) { rememberCompatibleStaggeredGridState() }

/**
 *  动态列表内容
 */
@Composable
internal fun DynamicList(
    state: DynamicUiState,
    activeLoading: Boolean,
    activeError: String?,
    onRetry: () -> Unit,
    hasMore: Boolean,
    isSelectedUserTabActive: Boolean,
    selectedUserId: Long?,
    logicalTab: Int,
    filteredItems: List<com.android.purebilibili.data.model.response.DynamicItem>,
    listState: LazyStaggeredGridState,
    statusBarHeight: androidx.compose.ui.unit.Dp,
    topPaddingExtra: androidx.compose.ui.unit.Dp,
    bottomPadding: androidx.compose.ui.unit.Dp,
    oldContentDividerIndex: Int,
    oldContentDividerLabel: String,
    onVideoClick: (String) -> Unit,
    onBangumiClick: (Long, Long) -> Unit,
    onArticleClick: ((Long, String) -> Unit)?,
    onDynamicDetailClick: (String) -> Unit,
    onUnfoldRelatedClick: (String) -> Unit = {},
    onUserClick: (Long) -> Unit,
    onTopicClick: (Long) -> Unit,
    onTopicKeywordClick: ((String) -> Unit)? = null,
    onLiveClick: (Long, String, String) -> Unit,
    onMusicClick: ((Long) -> Unit)?,
    onCollectionClick: ((Long, Long, String, String) -> Unit)?,
    onCourseClick: ((String, String) -> Unit)?,
    onOpenLink: ((String) -> Unit)?,
    onSaveDynamicClick: ((com.android.purebilibili.data.model.response.DynamicItem) -> Unit)?,
    onShareToMessageClick: ((com.android.purebilibili.data.model.response.DynamicItem) -> Unit)?,
    onCheckDynamicClick: ((String, String?) -> Unit)?,
    onReserveClick: (
        com.android.purebilibili.feature.dynamic.components.DynamicReserveAction,
        (Result<com.android.purebilibili.feature.dynamic.components.DynamicReserveResult>) -> Unit,
    ) -> Unit,
    onLoginClick: () -> Unit,
    gifImageLoader: ImageLoader,
    //  [新增] 动态操作回调
    onCommentClick: (String) -> Unit = {},
    onRepostClick: (String) -> Unit = {},
    onLikeClick: (String) -> Unit = {},
    onWatchLaterClick: (Long) -> Unit = {},
    onDeleteClick: (DynamicDeleteAction) -> Unit = {},
    onManageAction: (com.android.purebilibili.feature.dynamic.components.DynamicManageAction) -> Unit = {},
    onLoadReplyInteractionStatus: ((oid: Long, type: Int, onLoaded: (com.android.purebilibili.data.model.response.ReplyInteractionData?) -> Unit) -> Unit)? = null,
    likedDynamics: Set<String> = emptySet(),
    likeOverrides: Map<String, Boolean> = emptyMap(),
    feedLayoutMode: SettingsManager.DynamicFeedLayoutMode = SettingsManager.DynamicFeedLayoutMode.WATERFALL,
    modifier: Modifier = Modifier
) {
    // Discard old-owner item animations, lane measurements and remembered card state together.
    // Refreshes within the same owner keep animateItem and prepend anchoring unchanged.
    key(selectedUserId.takeIf { isSelectedUserTabActive }) {
    val visibleKeyCache = remember(listState) {
        com.android.purebilibili.feature.home.HomeVisibleItemKeyCache()
    }
    val visibleKeys = remember(listState, visibleKeyCache) {
        derivedStateOf {
            visibleKeyCache.keys(listState.layoutInfo.visibleItemsInfo) { it.key }
        }
    }
    val wallpaperCardColor = rememberDynamicWallpaperColor()
    val dynamicFeedContext = LocalContext.current
    val showDynamicDisputeWarning by remember(dynamicFeedContext) {
        com.android.purebilibili.core.store.ContentDisplaySettings.observe(
            dynamicFeedContext,
            com.android.purebilibili.core.store.ContentDisplaySettings.DYNAMIC_WARNING,
        )
    }.collectAsStateWithLifecycle(initialValue = false)
    val dynamicCard: @Composable (com.android.purebilibili.data.model.response.DynamicItem) -> Unit = { item ->
        val itemKey = "dynamic_${dynamicFeedItemKey(item)}"
        val inViewport by remember(visibleKeys, itemKey) {
            derivedStateOf { itemKey in visibleKeys.value }
        }
        // 预组合只准备卡片布局；屏外图片和 GIF 暂停，回到视口时沿用原缓存身份。
        // 继承导航图片许可，三种材质共用，不改变转场中可见页面的首屏加载时机。
        val imageLoadingAllowed =
            com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current && inViewport
        CompositionLocalProvider(
            com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed provides imageLoadingAllowed,
        ) {
        DynamicCardV2(
            item = item,
            gifImageLoader = gifImageLoader,
            actions = DynamicCardActions(
                navigation = DynamicCardNavigationActions(
                    onVideoClick = onVideoClick,
                    onBangumiClick = onBangumiClick,
                    onArticleClick = onArticleClick,
                    onDynamicDetailClick = onDynamicDetailClick,
                    onUnfoldRelatedClick = onUnfoldRelatedClick,
                    onUserClick = onUserClick,
                    onTopicClick = onTopicClick,
                    onTopicKeywordClick = onTopicKeywordClick,
                    onLiveClick = onLiveClick,
                    onMusicClick = onMusicClick,
                    onCollectionClick = onCollectionClick,
                    onCourseClick = onCourseClick,
                    onOpenLink = onOpenLink,
                ),
                interaction = DynamicCardInteractionActions(
                    onSaveDynamicClick = { onSaveDynamicClick?.invoke(item) },
                    onShareToMessageClick = { onShareToMessageClick?.invoke(item) },
                    onCheckDynamicClick = { onCheckDynamicClick?.invoke(item.id_str, item.modules.module_dynamic?.desc?.text) },
                    onReserveClick = onReserveClick,
                    onCommentClick = onCommentClick,
                    onRepostClick = onRepostClick,
                    onLikeClick = onLikeClick,
                    onWatchLaterClick = onWatchLaterClick,
                    onDeleteClick = onDeleteClick,
                    onManageAction = onManageAction,
                    onLoadReplyInteractionStatus = onLoadReplyInteractionStatus,
                ),
            ),
            presentation = DynamicCardPresentation(
                isLiked = likedDynamics.contains(item.id_str),
                likeOverride = likeOverrides[item.id_str],
                wallpaperColor = wallpaperCardColor,
                showDisputeWarning = showDynamicDisputeWarning,
            ),
        )
        }
    }
    val showSkeleton = filteredItems.isEmpty() && activeError == null &&
        (activeLoading || (isSelectedUserTabActive && hasMore))
    val dynamicGridKeys = remember(filteredItems) {
        filteredItems.map { "dynamic_${dynamicFeedItemKey(it)}" }
    }
    val useManualPrependAnchor = remember(feedLayoutMode) {
        shouldUseDynamicManualPrependAnchor(feedLayoutMode)
    }
    // 骨架使用固定色，作者分类跨页查找时沿用同一批占位。
    val skeletonBlockColor = rememberStaticSkeletonBlockColor()
    val listMotionPhase = rememberAsyncListMotionPhase(
        scopeKey = logicalTab to selectedUserId,
        showSkeleton = showSkeleton,
        contentAvailable = filteredItems.isNotEmpty(),
    )

    val dynamicHorizontalArrangement = Arrangement.spacedBy(resolveDynamicTimelineHorizontalSpacing())

    com.android.purebilibili.core.ui.adaptive.AppHingeSafeContent(
        modifier = modifier
            .responsiveContentWidth(maxWidth = resolveDynamicTimelineMaxWidth())
            .fillMaxSize(),
    ) {
    FeedVerticalStaggeredGrid(
        columns = if (feedLayoutMode == SettingsManager.DynamicFeedLayoutMode.LIST) {
            //  [新增] 列表模式：单列居中（对齐 BiliPai dynamicsWaterfallFlow 的列表布局）
            StaggeredGridCells.Fixed(1)
        } else {
            StaggeredGridCells.Adaptive(resolveDynamicTimelineMinColumnWidth())
        },
        state = listState,
        // Keyed masonry lanes retain their visible content across prepends. Re-anchoring with
        // scrollToItem after lane balancing can rebuild a tablet viewport from another lane.
        prependItemKeys = if (useManualPrependAnchor) dynamicGridKeys else emptyList(),
        prependDividerIndex = if (useManualPrependAnchor && !isSelectedUserTabActive) {
            oldContentDividerIndex
        } else {
            -1
        },
        contentPadding = PaddingValues(
            top = statusBarHeight + topPaddingExtra,
            bottom = bottomPadding
        ),
        horizontalArrangement = dynamicHorizontalArrangement,
        verticalItemSpacing = resolveDynamicTimelineVerticalSpacing(),
        modifier = Modifier.fillMaxSize()
    ) {
        if (showSkeleton) {
            items(
                count = com.android.purebilibili.feature.dynamic.components.DYNAMIC_FEED_SKELETON_ITEM_COUNT,
                key = { index -> "dynamic_skeleton_$index" },
                contentType = { "dynamic_skeleton" }
            ) { index ->
                val dynLoadingUserDesc = stringResource(R.string.sm_dyn_loading_user_desc)
                val skeletonMotion = asyncStaggeredItemMotion(listMotionPhase)
                com.android.purebilibili.feature.dynamic.components.DynamicFeedSkeletonCard(
                    modifier = if (isSelectedUserTabActive && index == 0) {
                        skeletonMotion.semantics { contentDescription = dynLoadingUserDesc }
                    } else skeletonMotion,
                    blockColor = skeletonBlockColor,
                )
            }
        }

        // 空状态
        if (filteredItems.isEmpty() && !showSkeleton && activeError == null) {
            item(
                key = "dynamic_empty_state",
                contentType = "dynamic_empty_state",
                span = StaggeredGridItemSpan.FullLine
            ) {
                DynamicEmptyState(
                    title = stringResource(if (isSelectedUserTabActive) R.string.sm_dyn_user_empty_title else R.string.sm_dyn_empty_title),
                    subtitle = if (isSelectedUserTabActive) {
                        stringResource(R.string.sm_dyn_empty_cat_hint)
                    } else {
                        stringResource(R.string.sm_dyn_empty_login_hint)
                    },
                    modifier = Modifier.height(AppSpacingTokens.TripleExtraLarge * 6 + AppSpacingTokens.Medium)
                )
            }
        }

        // 动态卡片列表
        // 每张卡都挂 animateItem，保持结果进入列表时的淡入。
        if (oldContentDividerIndex in 0..filteredItems.size) {
            items(
                count = oldContentDividerIndex,
                key = { index -> dynamicGridKeys[index] },
                contentType = { index -> "dynamic_card_${filteredItems[index].type}" }
            ) { index ->
                Box(modifier = asyncStaggeredItemMotion(listMotionPhase)) {
                    dynamicCard(filteredItems[index])
                }
            }
            item(
                span = StaggeredGridItemSpan.FullLine,
                key = "old_content_divider",
                contentType = "dynamic_old_content_divider"
            ) {
                OldContentDivider(label = oldContentDividerLabel)
            }
            items(
                count = filteredItems.size - oldContentDividerIndex,
                key = { offset ->
                    val index = oldContentDividerIndex + offset
                    dynamicGridKeys[index]
                },
                contentType = { offset ->
                    "dynamic_card_${filteredItems[oldContentDividerIndex + offset].type}"
                }
            ) { offset ->
                Box(modifier = asyncStaggeredItemMotion(listMotionPhase)) {
                    dynamicCard(filteredItems[oldContentDividerIndex + offset])
                }
            }
        } else {
            items(
                count = filteredItems.size,
                key = { index -> dynamicGridKeys[index] },
                contentType = { index -> "dynamic_card_${filteredItems[index].type}" }
            ) { index ->
                Box(modifier = asyncStaggeredItemMotion(listMotionPhase)) {
                    dynamicCard(filteredItems[index])
                }
            }
        }

        // 加载中
        if (shouldShowDynamicLoadingFooter(isLoading = activeLoading, activeItemsCount = filteredItems.size)) {
            item(
                key = "dynamic_loading_footer",
                contentType = "dynamic_loading_footer",
                span = StaggeredGridItemSpan.FullLine
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(AppSpacingTokens.Large),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingAnimation(size = AppSpacingTokens.DoubleExtraLarge + AppSpacingTokens.Small)
                }
            }
        }

        if (activeError != null && !activeLoading && filteredItems.isNotEmpty()) {
            item(
                key = "dynamic_error_footer",
                contentType = "dynamic_error_footer",
                span = StaggeredGridItemSpan.FullLine
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(AppSpacingTokens.Large),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AppText(activeError, color = AppContentColors.error())
                    Spacer(modifier = Modifier.height(AppSpacingTokens.Medium))
                    if (activeError.contains("未登录") || activeError.contains("Sign in", ignoreCase = true) || activeError.contains("未登入")) {
                        AppPrimaryButton(text = stringResource(R.string.sm_dyn_go_login), onClick = onLoginClick)
                    } else {
                        AppPrimaryButton(text = stringResource(R.string.common_retry), onClick = onRetry)
                    }
                }
            }
        }

        // 没有更多
        if (shouldShowDynamicNoMoreFooter(hasMore = hasMore, activeItemsCount = filteredItems.size)) {
            item(
                key = "dynamic_no_more_footer",
                contentType = "dynamic_no_more_footer",
                span = StaggeredGridItemSpan.FullLine
            ) {
                AppText(
                    stringResource(R.string.sm_dyn_no_more),
                    modifier = Modifier.fillMaxWidth().padding(AppSpacingTokens.Large),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = AppContentColors.secondaryText().copy(0.5f),
                    fontSize = MaterialTheme.typography.labelMedium.fontSize
                )
            }
        }
    }
    }
    }
}

@Composable
private fun DynamicEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    com.android.purebilibili.core.ui.components.AppEmptyState(
        title = title,
        message = subtitle.takeIf { it.isNotBlank() },
        iconOverride = rememberAppDynamicIcon(),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun OldContentDivider(label: String) {
    FeedRefreshDivider(
        title = stringResource(R.string.sm_dyn_last_refresh_here),
        summary = label,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacingTokens.Large, vertical = AppSpacingTokens.Small),
    )
}

/**
 *  横向 UP 主列表（Telegram 风格）
 */
@Composable
private fun HorizontalUserList(
    users: List<SidebarUser>,
    selectedUserId: Long?,
    selfUid: Long = 0L,
    listState: androidx.compose.foundation.lazy.LazyListState,
    showHiddenUsers: Boolean,
    hiddenCount: Int,
    uplistUpdateMids: Set<Long> = emptySet(),
    onUserClick: (Long?) -> Unit,
    onLiveClick: (Long, String, String) -> Unit,
    onToggleShowHidden: () -> Unit,
    onTogglePin: (Long) -> Unit,
    onToggleHidden: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    // 移除 Surface，直接使用 LazyRow 配合传入的 modifier，实现背景透明
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(
            horizontal = resolveDynamicHorizontalUserListHorizontalPadding(),
            vertical = resolveHorizontalUserListVerticalPaddingDp().dp
        ),
        horizontalArrangement = Arrangement.spacedBy(resolveDynamicHorizontalUserListSpacing()),
        modifier = modifier
    ) {
            // UP 主头像列表
            items(
                items = users,
                key = { it.uid },
                contentType = { user ->
                    if (isDynamicUpPanelShortcut(user.uid, selfUid)) "dynamic_up_shortcut" else "dynamic_up_avatar"
                },
            ) { user ->
                val isSelected = isDynamicUpPanelItemSelected(selectedUserId, user.uid)
                val menu = resolveDynamicUpPanelMenu(user.uid, selfUid)
                var showMenu by remember { mutableStateOf(false) }
                val glassMenuAvailable = com.android.purebilibili.core.ui.components.appGlassMenuAvailable()
                val displayName = if (user.isHidden) {
                    stringResource(R.string.sm_dyn_user_hidden_tag, user.name)
                } else {
                    user.name
                }

                val targetAlpha = resolveDynamicUpPanelItemAlpha(
                    selectedUserId = selectedUserId,
                    itemUid = user.uid,
                    isLive = user.isLive,
                    isHidden = user.isHidden,
                )
                val animatedAlpha by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = targetAlpha,
                    label = "horizontalUserFocusAlpha",
                )

                DynamicUserMenuAnchor(user, enabled = menu.canHide, onOpen = { showMenu = true }) { avatarModifier, menuSource ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .appCombinedClickable(
                                onClick = appActionWithFeedback { onUserClick(user.uid) },
                                onLongClick = if (glassMenuAvailable || !menu.canHide) null else ({ showMenu = true })
                            )
                            .padding(AppSpacingTokens.ExtraSmall)
                            .graphicsLayer { alpha = animatedAlpha }
                    ) {
                        DynamicUserAvatarWithLiveBadge(
                            user = user,
                            onLiveClick = onLiveClick,
                            avatarModifier = avatarModifier,
                            name = {
                                AppText(
                                    displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected)
                                        AppContentColors.accent()
                                    else
                                        AppContentColors.secondaryText(),
                                    maxLines = 2,
                                    minLines = 2,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    // 长昵称可换行；统一文字行高，避免 miuix 默认正文行高
                                    // 挤占头像、直播标记和名称的纵向空间。
                                    modifier = Modifier.widthIn(
                                        min = AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Large,
                                        max = 128.dp,
                                    )
                                )
                            },
                        ) {
                            val hasUpdate = user.uid in uplistUpdateMids
                            Box(
                                modifier = Modifier
                                    .size(AppSpacingTokens.TripleExtraLarge)
                                    .clip(CircleShape)
                                    .then(
                                        when {
                                            isSelected -> Modifier.border(
                                                AppSpacingTokens.Micro,
                                                AppContentColors.accent(),
                                                CircleShape
                                            )
                                            // 直播态保留主题色圆环，未读更新统一由右上角小红点提示。
                                            user.isLive -> Modifier.border(
                                                2.dp,
                                                AppContentColors.accent(),
                                                CircleShape
                                            )
                                            else -> Modifier
                                        }
                                    )
                                    .padding(if (user.isLive) 3.dp else 0.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDynamicUpPanelAllShortcut(user.uid)) {
                                    AppIcon(
                                        imageVector = rememberAppDynamicIcon(),
                                        contentDescription = user.name,
                                        tint = if (isSelected) AppContentColors.accent() else AppContentColors.secondaryText(),
                                        modifier = Modifier.size(AppSpacingTokens.ExtraLarge)
                                    )
                                } else if (selfUid > 0L && user.uid == selfUid) {
                                    DynamicSelfAvatar(face = user.face, isSelected = isSelected)
                                } else {
                                    PageAwareAsyncImage(
                                        model = com.android.purebilibili.feature.dynamic.components.rememberDynamicUserAvatarRequest(user.face),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            }
                            // UP 未读更新提示：有新动态时在头像右上角显示带描边小红点
                            if (hasUpdate) {
                                com.android.purebilibili.feature.dynamic.components.DynamicUpUpdateRedDot(
                                    modifier = Modifier.align(Alignment.TopEnd)
                                )
                            }
                        }
                    }

                    AppDropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        glassSource = menuSource,
                    ) {
                        if (menu.canPin) {
                            AppDropdownMenuItem(
                                text = { AppText(stringResource(if (user.isPinned) R.string.sm_dyn_unpin else R.string.sm_dyn_pin)) },
                                onClick = {
                                    showMenu = false
                                    onTogglePin(user.uid)
                                }
                            )
                        }
                        AppDropdownMenuItem(
                            text = { AppText(stringResource(if (user.isHidden) R.string.sm_dyn_unhide else R.string.sm_dyn_hide)) },
                            onClick = {
                                showMenu = false
                                onToggleHidden(user.uid)
                            }
                        )
                    }
                }
            }
            if (hiddenCount > 0 || showHiddenUsers) {
                item(key = "hidden_toggle") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .padding(AppSpacingTokens.ExtraSmall)
                            .appCombinedClickable(
                                onClick = appActionWithFeedback(onToggleShowHidden),
                                onLongClick = onToggleShowHidden
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .size(AppSpacingTokens.TripleExtraLarge)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            AppIcon(
                                imageVector = if (showHiddenUsers) {
                                    rememberAppVisibilityOnIcon()
                                } else {
                                    rememberAppVisibilityOffIcon()
                                },
                                contentDescription = null,
                                tint = AppContentColors.secondaryText()
                            )
                        }
                        Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
                        AppText(
                            text = stringResource(if (showHiddenUsers) R.string.sm_dyn_showing_hidden else R.string.sm_dyn_show_hidden),
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1
                        )
                    }
                }
            }

        }
    }

private fun Modifier.dynamicScrollCollapseLayout(
    expandedHeightPx: Int,
    listStateProvider: () -> LazyStaggeredGridState?,
): Modifier = clipToBounds().layout { measurable, constraints ->
    val fixedHeightPx = expandedHeightPx.coerceIn(constraints.minHeight, constraints.maxHeight)
    val placeable = measurable.measure(
        constraints.copy(minHeight = fixedHeightPx)
    )
    val state = listStateProvider()
    val contentOffsetYPx = resolveDynamicScrollCollapsedHeaderOffsetYPx(
        expandedHeightPx = placeable.height,
        firstVisibleItemIndex = state?.firstVisibleItemIndex ?: 0,
        firstVisibleItemScrollOffset = state?.firstVisibleItemScrollOffset ?: 0,
    )
    val visibleHeightPx = (placeable.height + contentOffsetYPx).coerceAtLeast(0)
    layout(placeable.width, visibleHeightPx) {
        placeable.placeRelative(0, contentOffsetYPx)
    }
}

/**
 * 错误提示覆盖层
 */
@Composable
private fun ErrorOverlay(
    error: String?,
    activeItemsCount: Int,
    onLoginClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (shouldShowDynamicErrorOverlay(error = error, activeItemsCount = activeItemsCount)) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppText(error.orEmpty(), color = AppContentColors.error())
            Spacer(modifier = Modifier.height(AppSpacingTokens.Large))
            if (error?.contains("未登录") == true || error?.contains("Sign in", ignoreCase = true) == true || error?.contains("未登入") == true) {
                AppPrimaryButton(text = stringResource(R.string.sm_dyn_go_login), onClick = onLoginClick)
            } else {
                AppPrimaryButton(text = stringResource(R.string.common_retry), onClick = onRetry)
            }
        }
    }
}


@Composable
private fun localizedDynamicReportReasonLabel(type: Int, fallback: String): String = when (type) {
    4 -> stringResource(R.string.sm_dyn_report_reason_spam)
    8 -> stringResource(R.string.sm_dyn_report_reason_bait)
    1 -> stringResource(R.string.sm_dyn_report_reason_nsfw)
    5 -> stringResource(R.string.sm_dyn_report_reason_abuse)
    3 -> stringResource(R.string.sm_dyn_report_reason_illegal)
    9 -> stringResource(R.string.sm_dyn_report_reason_pol_rumor)
    10 -> stringResource(R.string.sm_dyn_report_reason_soc_rumor)
    12 -> stringResource(R.string.sm_dyn_report_reason_fake)
    13 -> stringResource(R.string.sm_dyn_report_reason_illegal_link)
    0 -> stringResource(R.string.sm_dyn_report_reason_other)
    else -> fallback
}
