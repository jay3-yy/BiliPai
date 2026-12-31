package com.android.purebilibili.navigation

import android.content.Context
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.store.AccountSessionSnapshot
import com.android.purebilibili.core.store.AccountSessionStore
import com.android.purebilibili.core.store.HomeSettings
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.store.navigation.PhoneDockPlacement
import com.android.purebilibili.core.ui.LocalComponentMotionEnabled
import com.android.purebilibili.core.ui.LocalSystemReduceMotion
import com.android.purebilibili.core.ui.LocalVisualWorkAllowed
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.blur.FloatingChromeBackdropDemand
import com.android.purebilibili.core.ui.motion.AppMotionTokens
import com.android.purebilibili.core.ui.transition.NowPlayingBarHandoffState
import com.android.purebilibili.core.ui.transition.resolveVideoCardTransitionChromeReveal
import com.android.purebilibili.core.ui.transition.videoCardTransitionChromeReveal
import com.android.purebilibili.feature.audio.player.AudioNowPlayingSession
import com.android.purebilibili.feature.audio.screen.AudioNowPlayingBar
import com.android.purebilibili.feature.audio.screen.AudioNowPlayingBarPresenceHost
import com.android.purebilibili.feature.audio.screen.AudioNowPlayingCover
import com.android.purebilibili.feature.audio.screen.AudioNowPlayingBarState
import com.android.purebilibili.feature.dynamic.DynamicScrollRequest
import com.android.purebilibili.feature.home.HomeScrollRequest
import com.android.purebilibili.feature.home.HomeViewModel
import com.android.purebilibili.core.ui.foldable.foldableHingeDockParallax
import com.android.purebilibili.feature.home.components.BottomBarMatchedDockEdge
import com.android.purebilibili.feature.home.components.BottomBarMatchedDockVisibility
import com.android.purebilibili.feature.home.components.BottomBarUiSkinDecoration
import com.android.purebilibili.feature.home.components.BottomNavItem
import com.android.purebilibili.feature.home.components.FrostedBottomBar
import com.android.purebilibili.feature.home.components.LinkedDockNowPlayingSlot
import com.android.purebilibili.feature.home.components.LinkedDockPhase
import com.android.purebilibili.feature.home.components.LiquidGlassRenderConfig
import com.android.purebilibili.feature.home.components.LocalSideDockSearchAnchor
import com.android.purebilibili.feature.home.components.SideDockPlaybackBottomSpacing
import com.android.purebilibili.feature.home.components.VerticalPhoneDockCompactSize
import com.android.purebilibili.feature.home.components.VerticalPhoneDockEdgePadding
import com.android.purebilibili.feature.home.components.verticalPhoneDockProtectedEdges
import com.android.purebilibili.feature.profile.AccountSwitchDialog
import com.android.purebilibili.feature.video.player.MiniPlayerManager
import com.android.purebilibili.feature.video.player.PlaylistItem
import com.android.purebilibili.navigation3.BiliPaiNavKey
import com.android.purebilibili.navigation3.legacyRouteToBiliPaiNavKey
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.blur.Backdrop
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.core.ui.AppStatusPillBus

/**
 * 拆出侧栏账号切换弹层与底部导航/独立听视频横条宿主，降低 AppNavigation 巨型 Composable 的 DEX 指令规模。
 */
@Composable
internal fun AppNavigationSidebarAccountSwitchDialogHost(
    context: Context,
    coroutineScope: CoroutineScope,
    snapshot: AccountSessionSnapshot?,
    homeViewModel: HomeViewModel,
    onDismiss: () -> Unit,
    onAddAccount: () -> Unit,
    onSidebarSessionUpdated: () -> Unit,
    onAccountActivated: () -> Unit,
) {
    val activeAccountMid = snapshot?.activeAccountMid
    AccountSwitchDialog(
        accounts = snapshot?.accounts.orEmpty(),
        activeAccountMid = activeAccountMid,
        playbackAccountMid = snapshot?.playbackAccountMid,
        purposeAccountMids = snapshot?.purposeAccountMids,
        onSetPurpose = { purpose, mid ->
            coroutineScope.launch(Dispatchers.IO) {
                val updated = AccountSessionStore.setPurposeAccountMid(context, purpose, mid)
                withContext(Dispatchers.Main.immediate) {
                    if (updated) {
                        onAccountActivated()
                        com.android.purebilibili.data.repository.VideoRepository.clearVideoDetailCaches()
                        homeViewModel.refresh()
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_nav_acc_purpose_ok))
                    } else {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_nav_acc_unavail))
                    }
                }
            }
        },
        onDismiss = onDismiss,
        onAddAccount = onAddAccount,
        onSwitch = { mid ->
            coroutineScope.launch(Dispatchers.IO) {
                val switched = AccountSessionStore.activateAccount(context, mid)
                withContext(Dispatchers.Main.immediate) {
                    if (!switched) {
                        AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_nav_switch_err))
                        return@withContext
                    }
                    onAccountActivated()
                    homeViewModel.refresh()
                    onDismiss()
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_nav_switched_ok))
                }
            }
        },
        onSetPlayback = { mid ->
            coroutineScope.launch(Dispatchers.IO) {
                val updated = AccountSessionStore.setPlaybackAccountMid(context, mid)
                withContext(Dispatchers.Main.immediate) {
                    if (updated) {
                        onSidebarSessionUpdated()
                    } else {
                        AppStatusPillBus.showOrToast(
                            context,
                            context.getString(R.string.w15_nav_play_acc_unavail)
                        )
                    }
                }
            }
        },
        onRemove = { mid ->
            if (mid == activeAccountMid) {
                AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_nav_switch_before_del))
            } else {
                coroutineScope.launch(Dispatchers.IO) {
                    val removed = AccountSessionStore.removeAccount(context, mid)
                    withContext(Dispatchers.Main.immediate) {
                        if (removed) {
                            onSidebarSessionUpdated()
                        } else {
                            AppStatusPillBus.showOrToast(context, context.getString(R.string.w15_nav_remove_acc_err))
                        }
                    }
                }
            }
        },
    )
}

@Composable
internal fun AppNavigationBottomBarDock(
    context: Context,
    coroutineScope: CoroutineScope,
    bottomBarAlignment: Modifier,
    companionFeedWidth: Dp?,
    companionSessionVisible: Boolean,
    companionContentWidth: Dp,
    companionPaneState: CompanionPaneState,
    driveBottomBarByProgress: Boolean,
    sharedNowPlayingTransitionVisible: Boolean,
    depthProgressProvider: () -> Float,
    bottomBarVisibilityState: MutableTransitionState<Boolean>,
    isReturningFromDetail: Boolean,
    navMotionSpec: AppNavigationMotionSpec,
    finalBottomBarVisible: Boolean,
    showAudioNowPlayingInDock: Boolean,
    hasIndependentSideDockPlayback: Boolean,
    audioNowPlayingItem: PlaylistItem?,
    audioNowPlayingCover: AudioNowPlayingCover?,
    miniPlayerManager: MiniPlayerManager?,
    pauseNowPlayingArtworkRotation: Boolean,
    showDeleteButton: Boolean,
    nowPlayingSourceRoute: String,
    audioNowPlayingHandoff: NowPlayingBarHandoffState,
    audioNowPlayingBarOpensAudioMode: Boolean,
    nowPlayingGlassEnabled: Boolean,
    isBottomBarBlurEnabled: Boolean,
    mainHazeState: HazeState?,
    bottomBarBackdrop: Backdrop?,
    liquidGlassRenderConfig: LiquidGlassRenderConfig,
    isBottomBarFloating: Boolean,
    phoneDockPlacement: PhoneDockPlacement,
    isBookPosture: Boolean,
    currentBottomNavItem: BottomNavItem,
    onNavItemClick: (BottomNavItem) -> Unit,
    homeScrollChannel: Channel<HomeScrollRequest>,
    dynamicScrollChannel: Channel<DynamicScrollRequest>,
    onSearchClick: () -> Unit,
    onSearchKeywordSubmit: (String) -> Unit,
    bottomBarSearchSuggestionEnabled: Boolean = false,
    bottomBarSearchLaunchKey: Int,
    bottomBarLabelMode: Int,
    visibleBottomBarItems: List<BottomNavItem>,
    bottomBarItemColors: Map<String, Int>,
    bottomBarItemLabels: Map<String, String>,
    dynamicUnreadDisplay: State<Int>,
    bottomBarHomeSettings: HomeSettings,
    isPagerTransitionRunning: Boolean,
    isFeedScrollInProgress: Boolean,
    collapseLinkedPlaybackDock: Boolean,
    mainBottomPagerState: MainBottomPagerState,
    bottomPagerDraggingProvider: () -> Boolean,
    bottomBarUiSkinDecoration: BottomBarUiSkinDecoration?,
    linkedDockPhase: LinkedDockPhase,
    onLinkedDockPhaseChange: (LinkedDockPhase) -> Unit,
    isTopLevelDestination: Boolean,
    isBottomBarSearchSelected: Boolean,
    canToggleSidebar: Boolean,
    onNavigateToSystemCardWindowOrPush: (BiliPaiNavKey, Boolean) -> Unit,
    onNavigateToVideoRoute: (String, String, Boolean) -> Unit,
    onPushTarget: (BiliPaiNavKey) -> Unit,
) {
    val usesFloatingDock = isBottomBarFloating || phoneDockPlacement != PhoneDockPlacement.Horizontal
    val alignHorizontalDockForBook = isBookPosture && phoneDockPlacement == PhoneDockPlacement.Horizontal
    val nowPlayingLanding = audioNowPlayingHandoff is NowPlayingBarHandoffState.Landing
    val animateNowPlayingPresence = !driveBottomBarByProgress && !nowPlayingLanding
    val bottomBarModifier = Modifier
        .then(bottomBarAlignment)
        .zIndex(1f)
        .then(
            if (companionFeedWidth != null && companionSessionVisible) {
                // 双栏共用同一内容宽度；玻璃与原生底栏都留在列表面板内。
                Modifier.layout { measurable, constraints ->
                    val feedWidth = (companionContentWidth.roundToPx() *
                        companionPaneState.measuredFeedFraction(companionContentWidth.value))
                        .toInt().coerceAtMost(constraints.maxWidth)
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = feedWidth, maxWidth = feedWidth),
                    )
                    layout(constraints.maxWidth, placeable.height) {
                        if (companionPaneState.mode != CompanionPaneMode.Video) {
                            placeable.placeRelative(
                                (constraints.maxWidth - companionContentWidth.roundToPx()).coerceAtLeast(0),
                                0,
                            )
                        }
                    }
                }
            } else {
                Modifier
            },
        )
        .then(
            if (driveBottomBarByProgress && !sharedNowPlayingTransitionVisible) {
                Modifier.videoCardTransitionChromeReveal(
                    revealProvider = {
                        resolveVideoCardTransitionChromeReveal(depthProgressProvider())
                    },
                    slideDown = true,
                )
            } else {
                Modifier
            },
        )
        .foldableHingeDockParallax(enabled = !driveBottomBarByProgress)

    Box(modifier = bottomBarModifier) {
        BottomBarMatchedDockVisibility(
            visibleState = bottomBarVisibilityState,
            edge = BottomBarMatchedDockEdge.BOTTOM,
            // 普通视频返回只保留滑入和淡入；玻璃与原生共用，其他显隐沿用默认缩放。
            animateScale = !isReturningFromDetail,
            animateEnter = !nowPlayingLanding || !showAudioNowPlayingInDock,
            enterFadeDurationMillis = navMotionSpec.slowFadeDurationMillis,
            exitFadeDurationMillis = navMotionSpec.fastFadeDurationMillis,
        ) {
            // The dock may remain mounted at zero reveal during a card handoff.
            // Gate visual sampling explicitly instead of relying on viewport bounds.
            CompositionLocalProvider(
                LocalVisualWorkAllowed provides (finalBottomBarVisible && !driveBottomBarByProgress),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val dockAudioContent: LinkedDockNowPlayingSlot? =
                        if (showAudioNowPlayingInDock && audioNowPlayingItem != null && audioNowPlayingCover != null) {
                            { audioModifier, dockMergeProgress, iconOnlyProgress,
                                compactClick, layoutStable, hostInteractive ->
                                // 联动播放条退场时仍会保留上一帧的内容，直到槽位真正移除。
                                if (nowPlayingGlassEnabled && !bottomBarHomeSettings.bottomDockGlassEnabled &&
                                    !isBottomBarBlurEnabled && bottomBarBackdrop != null
                                ) {
                                    val demand = com.android.purebilibili.core.ui.blur.LocalFloatingChromeBackdropDemand.current
                                    if (demand != null) {
                                        DisposableEffect(demand) {
                                            val release = demand.retainDockedAudio()
                                            onDispose { release() }
                                        }
                                    }
                                }
                                val playbackManager = miniPlayerManager ?: MiniPlayerManager.getInstance(context)
                                AudioNowPlayingBar(
                                    state = AudioNowPlayingBarState(
                                        bvid = audioNowPlayingItem.bvid,
                                        cid = audioNowPlayingItem.cid,
                                        title = audioNowPlayingItem.title,
                                        artist = audioNowPlayingItem.owner,
                                        artistAvatarUrl = audioNowPlayingItem.ownerFace,
                                        cover = audioNowPlayingCover,
                                        isPlaying = playbackManager.isPlaying,
                                        playbackSpeed = playbackManager.player?.playbackParameters?.speed ?: 1f,
                                    ),
                                    onCompactClick = compactClick,
                                    isLayoutStable = layoutStable && bottomBarVisibilityState.isIdle &&
                                        !driveBottomBarByProgress,
                                    hostInteractive = hostInteractive,
                                    pauseArtworkRotation = pauseNowPlayingArtworkRotation,
                                    showDeleteButton = showDeleteButton &&
                                        phoneDockPlacement == PhoneDockPlacement.Horizontal,
                                    sourceRoute = nowPlayingSourceRoute,
                                    handoff = audioNowPlayingHandoff,
                                    onExpand = { hasRecordedSource ->
                                        val shouldAutoPlayOnExpand = resolveAudioNowPlayingBarExpandAutoPlay(
                                            isPlaying = playbackManager.isPlaying,
                                            playWhenReady = playbackManager.activeMediaPlayer?.playWhenReady == true,
                                            isPlayerActive = playbackManager.isActive || playbackManager.isRemoteAudioActive,
                                        )
                                        val expandRoute = resolveAudioNowPlayingBarExpandRoute(
                                            opensAudioMode = audioNowPlayingBarOpensAudioMode,
                                            bvid = audioNowPlayingItem.bvid,
                                            cid = audioNowPlayingItem.cid,
                                            coverUrl = audioNowPlayingItem.cover,
                                            title = audioNowPlayingItem.title,
                                            autoPlay = shouldAutoPlayOnExpand,
                                        )
                                        val expandsToAudioMode = shouldAudioNowPlayingBarExpandToAudioMode(
                                            opensAudioMode = audioNowPlayingBarOpensAudioMode,
                                            bvid = audioNowPlayingItem.bvid,
                                        )
                                        if (expandsToAudioMode) {
                                            onNavigateToSystemCardWindowOrPush(
                                                legacyRouteToBiliPaiNavKey(expandRoute),
                                                hasRecordedSource,
                                            )
                                        } else {
                                            onNavigateToVideoRoute(
                                                expandRoute,
                                                nowPlayingSourceRoute,
                                                hasRecordedSource,
                                            )
                                        }
                                    },
                                    onPlayPause = {
                                        if (!playbackManager.isActive || !playbackManager.togglePlayPause()) {
                                            onPushTarget(
                                                BiliPaiNavKey.AudioMode(
                                                    sourceBvid = audioNowPlayingItem.bvid,
                                                    sourceCid = audioNowPlayingItem.cid,
                                                )
                                            )
                                        }
                                    },
                                    onSkipNext = { playbackManager.playNext() },
                                    onSkipPrevious = { playbackManager.playPrevious() },
                                    onCancelPlayback = { playbackManager.pausePlayback() },
                                    onDismiss = {
                                        playbackManager.pausePlayback()
                                        AudioNowPlayingSession.dismiss()
                                    },
                                    expandDestinationLabel = if (shouldAudioNowPlayingBarExpandToAudioMode(
                                            opensAudioMode = audioNowPlayingBarOpensAudioMode,
                                            bvid = audioNowPlayingItem.bvid,
                                        )
                                    ) {
                                        stringResource(R.string.w15_listen_video)
                                    } else {
                                        stringResource(R.string.w15_video_detail_page)
                                    },
                                    glassEnabled = nowPlayingGlassEnabled,
                                    blurEnabled = isBottomBarBlurEnabled,
                                    hazeState = if (isBottomBarBlurEnabled) mainHazeState else null,
                                    miuixBackdrop = bottomBarBackdrop,
                                    liquidGlassTuning = liquidGlassRenderConfig.tuning,
                                    liftAboveBottomBar = false,
                                    consumeNavigationBarsPadding = false,
                                    dockHosted = usesFloatingDock,
                                    dockMergeProgress = dockMergeProgress,
                                    iconOnlyProgress = iconOnlyProgress,
                                    modifier = audioModifier,
                                )
                            }
                        } else {
                            null
                        }
                    if (!usesFloatingDock) {
                        dockAudioContent?.invoke(Modifier, { 0f }, { 0f }, null, true, true)
                    }
                    val toggleSidebarAction: (() -> Unit)? = if (canToggleSidebar) {
                        {
                            coroutineScope.launch {
                                SettingsManager.setTabletUseSidebar(context, true)
                            }
                        }
                    } else {
                        null
                    }
                    if (usesFloatingDock) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (alignHorizontalDockForBook) {
                                        Modifier.padding(start = 24.dp)
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = if (alignHorizontalDockForBook) Alignment.CenterStart else Alignment.Center,
                        ) {
                            FrostedBottomBar(
                                nowPlayingContent = dockAudioContent,
                                currentItem = currentBottomNavItem,
                                onItemClick = onNavItemClick,
                                onHomeDoubleTap = {
                                    homeScrollChannel.trySend(HomeScrollRequest.SCROLL_TO_TOP_AND_REFRESH)
                                },
                                onDynamicDoubleTap = {
                                    dynamicScrollChannel.trySend(DynamicScrollRequest.SCROLL_TO_TOP_AND_REFRESH)
                                },
                                onSearchClick = onSearchClick,
                                onSearchKeywordSubmit = onSearchKeywordSubmit,
                                bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,
                                searchLaunchKey = bottomBarSearchLaunchKey,
                                hazeState = if (isBottomBarBlurEnabled) mainHazeState else null,
                                isFloating = true,
                                phoneDockPlacement = phoneDockPlacement,
                                hasIndependentSideDockPlayback = hasIndependentSideDockPlayback,
                                dockInteractive = finalBottomBarVisible && !driveBottomBarByProgress,
                                labelMode = bottomBarLabelMode,
                                visibleItems = visibleBottomBarItems,
                                itemColorIndices = bottomBarItemColors,
                                itemLabels = bottomBarItemLabels,
                                dynamicUnreadCount = dynamicUnreadDisplay.value,
                                homeSettings = bottomBarHomeSettings,
                                miuixBackdrop = bottomBarBackdrop,
                                motionTier = MotionTier.Normal,
                                isTransitionRunning = isPagerTransitionRunning,
                                // 底栏是独立的常驻材质层。栏目切换时保持液态玻璃渲染树，
                                // 避免先卸载折射效果、页面落定后再等待 backdrop 重新捕获。
                                forceLowBlurBudget = false,
                                isFeedScrollInProgress = isFeedScrollInProgress,
                                collapseLinkedDock = collapseLinkedPlaybackDock,
                                indicatorPositionProvider = mainBottomPagerState.indicatorPositionProvider,
                                isPagerScrollInProgressProvider = mainBottomPagerState.scrollInProgressProvider,
                                isPagerDraggingProvider = bottomPagerDraggingProvider,
                                pagerTargetPositionProvider = mainBottomPagerState.targetPositionProvider,
                                isPagerNavigatingProvider = mainBottomPagerState.programmaticNavigationProvider,
                                uiSkinDecoration = bottomBarUiSkinDecoration,
                                linkedDockPhase = linkedDockPhase,
                                onLinkedDockPhaseChange = onLinkedDockPhaseChange,
                                isTopLevelDestination = isTopLevelDestination,
                                isSearchSelected = isBottomBarSearchSelected,
                                // 共享过渡驱动的开关（点条进详情/返回落位）瞬时切换小横条
                                // presence，morph 是唯一几何时间轴；仅会话起止播放动画。
                                animateNowPlayingPresence = animateNowPlayingPresence,
                                onToggleSidebar = toggleSidebarAction,
                            )
                        }
                    } else {
                        FrostedBottomBar(
                            currentItem = currentBottomNavItem,
                            onItemClick = onNavItemClick,
                            onHomeDoubleTap = {
                                homeScrollChannel.trySend(HomeScrollRequest.SCROLL_TO_TOP_AND_REFRESH)
                            },
                            onDynamicDoubleTap = {
                                dynamicScrollChannel.trySend(DynamicScrollRequest.SCROLL_TO_TOP_AND_REFRESH)
                            },
                            onSearchClick = onSearchClick,
                            onSearchKeywordSubmit = onSearchKeywordSubmit,
                            bottomBarSearchSuggestionEnabled = bottomBarSearchSuggestionEnabled,
                            searchLaunchKey = bottomBarSearchLaunchKey,
                            hazeState = if (isBottomBarBlurEnabled) mainHazeState else null,
                            isFloating = false,
                            labelMode = bottomBarLabelMode,
                            visibleItems = visibleBottomBarItems,
                            itemColorIndices = bottomBarItemColors,
                            itemLabels = bottomBarItemLabels,
                            dynamicUnreadCount = dynamicUnreadDisplay.value,
                            homeSettings = bottomBarHomeSettings,
                            miuixBackdrop = bottomBarBackdrop,
                            motionTier = MotionTier.Normal,
                            isTransitionRunning = isPagerTransitionRunning,
                            // 固定底栏同样保持材质连续，切页预算只作用于页面内容。
                            forceLowBlurBudget = false,
                            isFeedScrollInProgress = isFeedScrollInProgress,
                            collapseLinkedDock = collapseLinkedPlaybackDock,
                            indicatorPositionProvider = mainBottomPagerState.indicatorPositionProvider,
                            isPagerScrollInProgressProvider = mainBottomPagerState.scrollInProgressProvider,
                            isPagerDraggingProvider = bottomPagerDraggingProvider,
                            pagerTargetPositionProvider = mainBottomPagerState.targetPositionProvider,
                            isPagerNavigatingProvider = mainBottomPagerState.programmaticNavigationProvider,
                            uiSkinDecoration = bottomBarUiSkinDecoration,
                            linkedDockPhase = linkedDockPhase,
                            onLinkedDockPhaseChange = onLinkedDockPhaseChange,
                            isTopLevelDestination = isTopLevelDestination,
                            isSearchSelected = isBottomBarSearchSelected,
                            animateNowPlayingPresence = animateNowPlayingPresence,
                            onToggleSidebar = toggleSidebarAction,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppNavigationIndependentAudioNowPlayingHost(
    context: Context,
    bottomBarAlignment: Modifier,
    audioNowPlayingItem: PlaylistItem,
    audioNowPlayingCover: AudioNowPlayingCover,
    miniPlayerManager: MiniPlayerManager?,
    currentNavigation3Key: BiliPaiNavKey?,
    inboxConversationVisible: Boolean,
    showAudioNowPlayingIndependent: Boolean,
    driveBottomBarByProgress: Boolean,
    isReturningSameAudioVideo: Boolean,
    navigationContentWidthPx: Int,
    isSidebarAtEnd: Boolean,
    isTabletLayout: Boolean,
    sideDockPlacement: PhoneDockPlacement?,
    compactSideDockPlayback: Boolean,
    onExpandSideDockPlayback: () -> Unit,
    nowPlayingGlassEnabled: Boolean,
    bottomBarBackdrop: Backdrop?,
    floatingBackdropDemand: FloatingChromeBackdropDemand,
    pauseNowPlayingArtworkRotation: Boolean,
    showDeleteButton: Boolean,
    nowPlayingSourceRoute: String,
    audioNowPlayingHandoff: NowPlayingBarHandoffState,
    audioNowPlayingBarOpensAudioMode: Boolean,
    isBottomBarBlurEnabled: Boolean,
    mainHazeState: HazeState?,
    liquidGlassRenderConfig: LiquidGlassRenderConfig,
    onNavigateToSystemCardWindowOrPush: (BiliPaiNavKey, Boolean) -> Unit,
    onNavigateToVideoRoute: (String, String, Boolean) -> Unit,
    onPushTarget: (BiliPaiNavKey) -> Unit,
) {
    val playbackManager = miniPlayerManager ?: MiniPlayerManager.getInstance(context)
    // 听视频标题横条自动沉浸：听视频页 + 播放中静置 5 秒隐藏，点把柄恢复。
    val immersiveBarEnabled by remember(context) {
        SettingsManager.getAudioNowPlayingBarImmersiveEnabled(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    var immersiveBarHidden by remember { mutableStateOf(false) }
    val isOnListenVideoScreen = currentNavigation3Key is BiliPaiNavKey.AudioMode
    LaunchedEffect(
        immersiveBarEnabled,
        isOnListenVideoScreen,
        playbackManager.isPlaying,
        audioNowPlayingItem.bvid,
    ) {
        if (immersiveBarEnabled && isOnListenVideoScreen && playbackManager.isPlaying) {
            immersiveBarHidden = false
            delay(5000)
            immersiveBarHidden = true
        } else {
            immersiveBarHidden = false
        }
    }
    val inboxChatBottomBarVisible = currentNavigation3Key == BiliPaiNavKey.Inbox && inboxConversationVisible
    val centerBelowSideDock = sideDockPlacement != null
    val compactTarget = if (compactSideDockPlayback) 1f else 0f
    val animateCompact = centerBelowSideDock && showAudioNowPlayingIndependent &&
        LocalVisualWorkAllowed.current && LocalComponentMotionEnabled.current &&
        !LocalSystemReduceMotion.current && !driveBottomBarByProgress && !isReturningSameAudioVideo
    val compactProgress = animateFloatAsState(
        targetValue = compactTarget,
        animationSpec = if (animateCompact) AppMotionTokens.standardSpec() else snap(),
        label = "side-dock-now-playing-compact",
    )
    val compactProgressProvider: () -> Float = remember(compactProgress) {
        { compactProgress.value.coerceIn(0f, 1f) }
    }
    val expandedPlaybackStable by remember(compactProgress, compactSideDockPlayback) {
        derivedStateOf { !compactSideDockPlayback && compactProgress.value == 0f }
    }
    val searchAnchor = LocalSideDockSearchAnchor.current
    var playbackHostRootX by remember { mutableFloatStateOf(0f) }
    val fallbackDiameterPx = with(LocalDensity.current) { VerticalPhoneDockCompactSize.roundToPx() }
    val compactDiameterPx: () -> Int = remember(searchAnchor, fallbackDiameterPx) {
        { searchAnchor?.value?.diameterPx ?: fallbackDiameterPx }
    }
    AudioNowPlayingBarPresenceHost(
        visible = showAudioNowPlayingIndependent &&
            !inboxChatBottomBarVisible &&
            !(immersiveBarEnabled && immersiveBarHidden),
        animatePresence = !driveBottomBarByProgress && !isReturningSameAudioVideo &&
            audioNowPlayingHandoff !is NowPlayingBarHandoffState.Landing,
        modifier = Modifier
            .then(bottomBarAlignment)
            .zIndex(2f)
            .then(
                if (centerBelowSideDock) {
                    Modifier
                        .windowInsetsPadding(
                            verticalPhoneDockProtectedEdges().only(WindowInsetsSides.Horizontal)
                                .union(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)),
                        )
                        .fillMaxWidth()
                        .onPlaced { playbackHostRootX = it.positionInRoot().x }
                } else {
                    Modifier.layout { measurable, constraints ->
                        val windowWidth = constraints.maxWidth
                        val contentWidth = navigationContentWidthPx
                            .takeIf { it > 0 }
                            ?.coerceAtMost(windowWidth) ?: windowWidth
                        // 大屏独立横条沿用悬浮底栏 600dp 上限，手机保留原有宽度。
                        val barWidth = if (isTabletLayout) {
                            contentWidth.coerceAtMost(600.dp.roundToPx())
                        } else {
                            contentWidth
                        }
                        val placeable = measurable.measure(
                            constraints.copy(minWidth = barWidth, maxWidth = barWidth)
                        )
                        val contentStart = if (isSidebarAtEnd) 0 else windowWidth - contentWidth
                        layout(windowWidth, placeable.height) {
                            placeable.placeRelative(
                                contentStart + (contentWidth - barWidth) / 2,
                                0,
                            )
                        }
                    }
                },
            ),
    ) {
        var edgeDockedSide by rememberSaveable { mutableIntStateOf(0) } // 0=展开, -1=吸左, 1=吸右
        var edgeDockedLiftDp by rememberSaveable { mutableFloatStateOf(0f) }
        val localDensity = LocalDensity.current
        val screenWidthPxForDock = with(localDensity) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
        val maxLiftDp = (LocalConfiguration.current.screenHeightDp * 0.55f).coerceAtLeast(160f)

        if (immersiveBarEnabled && immersiveBarHidden) {
            // 沉浸态把柄：低调的居中小胶囊，点击唤回标题横条。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { immersiveBarHidden = false },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)),
                )
            }
        } else if (edgeDockedSide != 0) {
            // 靠边缩小收纳球：零实时模糊与常驻动画；点击展开回完整播放条，拖动可上下移动并左右吸边。
            var draggingOffsetX by remember { mutableFloatStateOf(0f) }
            var draggingOffsetY by remember { mutableFloatStateOf(0f) }
            val coverUrl = audioNowPlayingItem.cover
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                contentAlignment = if (edgeDockedSide < 0) Alignment.BottomStart else Alignment.BottomEnd,
            ) {
                Box(
                    modifier = Modifier
                        .padding(bottom = edgeDockedLiftDp.dp)
                        .graphicsLayer {
                            translationX = draggingOffsetX
                            translationY = draggingOffsetY
                        }
                        .size(48.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = if (playbackManager.isPlaying) 0.75f else 0.35f),
                            shape = CircleShape,
                        )
                        .pointerInput(screenWidthPxForDock, maxLiftDp, edgeDockedSide) {
                            detectDragGestures(
                                onDragEnd = {
                                    val threshold = screenWidthPxForDock * 0.25f
                                    if (edgeDockedSide > 0 && draggingOffsetX < -threshold) {
                                        edgeDockedSide = -1
                                    } else if (edgeDockedSide < 0 && draggingOffsetX > threshold) {
                                        edgeDockedSide = 1
                                    }
                                    edgeDockedLiftDp = (edgeDockedLiftDp - draggingOffsetY / localDensity.density)
                                        .coerceIn(0f, maxLiftDp)
                                    draggingOffsetX = 0f
                                    draggingOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggingOffsetX = 0f
                                    draggingOffsetY = 0f
                                },
                            ) { change, dragAmount ->
                                change.consume()
                                draggingOffsetX += dragAmount.x
                                val minDragY = -(maxLiftDp - edgeDockedLiftDp) * localDensity.density
                                val maxDragY = edgeDockedLiftDp * localDensity.density
                                draggingOffsetY = (draggingOffsetY + dragAmount.y).coerceIn(minDragY, maxDragY)
                            }
                        }
                        .clickable { edgeDockedSide = 0 },
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = com.android.purebilibili.core.util.FormatUtils.fixImageUrl(coverUrl),
                        contentDescription = audioNowPlayingItem.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(48.dp).clip(CircleShape),
                    )
                }
            }
        } else {
            // 独立横条退场仍需要玻璃；到本体退出组合才释放背景采样。
            if (nowPlayingGlassEnabled && bottomBarBackdrop != null) {
                DisposableEffect(floatingBackdropDemand) {
                    val token = Any()
                    floatingBackdropDemand.acquire(token)
                    onDispose { floatingBackdropDemand.release(token) }
                }
            }
            AudioNowPlayingBar(
                state = AudioNowPlayingBarState(
                    bvid = audioNowPlayingItem.bvid,
                    cid = audioNowPlayingItem.cid,
                    title = audioNowPlayingItem.title,
                    artist = audioNowPlayingItem.owner,
                    artistAvatarUrl = audioNowPlayingItem.ownerFace,
                    cover = audioNowPlayingCover,
                    isPlaying = playbackManager.isPlaying,
                    playbackSpeed = playbackManager.player?.playbackParameters?.speed ?: 1f,
                ),
                isLayoutStable = expandedPlaybackStable && !transition.isRunning &&
                    transition.currentState == transition.targetState && !driveBottomBarByProgress,
                pauseArtworkRotation = pauseNowPlayingArtworkRotation,
                showDeleteButton = showDeleteButton,
                sourceRoute = nowPlayingSourceRoute,
                handoff = audioNowPlayingHandoff,
                onExpand = { hasRecordedSource ->
                    val shouldAutoPlayOnExpand = resolveAudioNowPlayingBarExpandAutoPlay(
                        isPlaying = playbackManager.isPlaying,
                        playWhenReady = playbackManager.activeMediaPlayer?.playWhenReady == true,
                        isPlayerActive = playbackManager.isActive || playbackManager.isRemoteAudioActive,
                    )
                    val expandRoute = resolveAudioNowPlayingBarExpandRoute(
                        opensAudioMode = audioNowPlayingBarOpensAudioMode,
                        bvid = audioNowPlayingItem.bvid,
                        cid = audioNowPlayingItem.cid,
                        coverUrl = audioNowPlayingItem.cover,
                        title = audioNowPlayingItem.title,
                        autoPlay = shouldAutoPlayOnExpand,
                    )
                    val expandsToAudioMode = shouldAudioNowPlayingBarExpandToAudioMode(
                        opensAudioMode = audioNowPlayingBarOpensAudioMode,
                        bvid = audioNowPlayingItem.bvid,
                    )
                    if (expandsToAudioMode) {
                        onNavigateToSystemCardWindowOrPush(
                            legacyRouteToBiliPaiNavKey(expandRoute),
                            hasRecordedSource,
                        )
                    } else {
                        onNavigateToVideoRoute(
                            expandRoute,
                            nowPlayingSourceRoute,
                            hasRecordedSource,
                        )
                    }
                },
                onPlayPause = {
                    if (!playbackManager.isActive || !playbackManager.togglePlayPause()) {
                        onPushTarget(
                            BiliPaiNavKey.AudioMode(
                                sourceBvid = audioNowPlayingItem.bvid,
                                sourceCid = audioNowPlayingItem.cid,
                            )
                        )
                    }
                },
                onSkipNext = { playbackManager.playNext() },
                onSkipPrevious = { playbackManager.playPrevious() },
                onCancelPlayback = { playbackManager.pausePlayback() },
                onDismiss = {
                    playbackManager.pausePlayback()
                    AudioNowPlayingSession.dismiss()
                },
                onVerticalCollapse = if (!centerBelowSideDock) {
                    { edgeDockedSide = 1 }
                } else {
                    null
                },
                expandDestinationLabel = if (shouldAudioNowPlayingBarExpandToAudioMode(
                        opensAudioMode = audioNowPlayingBarOpensAudioMode,
                        bvid = audioNowPlayingItem.bvid,
                    )
                ) {
                    stringResource(R.string.w15_listen_video)
                } else {
                    stringResource(R.string.w15_video_detail_page)
                },
                glassEnabled = nowPlayingGlassEnabled,
                blurEnabled = isBottomBarBlurEnabled,
                hazeState = if (isBottomBarBlurEnabled) mainHazeState else null,
                miuixBackdrop = bottomBarBackdrop,
                liquidGlassTuning = liquidGlassRenderConfig.tuning,
                liftAboveBottomBar = false,
                consumeNavigationBarsPadding = !centerBelowSideDock,
                bottomSpacing = if (centerBelowSideDock) SideDockPlaybackBottomSpacing else 16.dp,
                compactDiameterPx = compactDiameterPx.takeIf { centerBelowSideDock },
                onCompactClick = onExpandSideDockPlayback.takeIf { compactSideDockPlayback },
                compactClickActionLabel = stringResource(R.string.w15_nav_expand_bar),
                dockMergeProgress = compactProgressProvider,
                iconOnlyProgress = compactProgressProvider,
                modifier = if (centerBelowSideDock) {
                    Modifier.layout { measurable, constraints ->
                        val compactSize = compactDiameterPx().toDp()
                        val fullWidth = constraints.maxWidth.toDp()
                        val progress = compactProgressProvider()
                        val expandedWidthLimit = if (isTabletLayout) 600.dp else 420.dp
                        val barWidth = lerp(
                            fullWidth.coerceAtMost(expandedWidthLimit),
                            compactSize.coerceAtMost(fullWidth),
                            progress,
                        ).roundToPx()
                        val bar = measurable.measure(constraints.copy(minWidth = barWidth, maxWidth = barWidth))
                        val compactCenterFromEdge = VerticalPhoneDockEdgePadding + VerticalPhoneDockCompactSize / 2
                        val compactCenter = if (sideDockPlacement == PhoneDockPlacement.Left) {
                            compactCenterFromEdge
                        } else {
                            fullWidth - compactCenterFromEdge
                        }
                        val searchCenter = searchAnchor?.value?.let {
                            (it.centerXInRootPx - playbackHostRootX).toDp()
                        } ?: compactCenter
                        val center = lerp(fullWidth / 2, searchCenter, progress)
                        val left = (center.roundToPx() - barWidth / 2)
                            .coerceIn(0, constraints.maxWidth - barWidth)
                        layout(constraints.maxWidth, bar.height) {
                            bar.place(left, 0)
                        }
                    }
                } else Modifier,
            )
        }
    }
}
