// 文件路径: feature/video/screen/TabletVideoLayout.kt
package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.feature.plugin.FeedVideoStatusBadges
import com.android.purebilibili.feature.video.ui.overlay.shouldDockTabletopDetailControls

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.app.StatusBarScrollableContent
import com.android.purebilibili.app.rememberStatusBarLazyListState
import com.android.purebilibili.core.ui.components.rememberContentImageDimFilter
import com.android.purebilibili.feature.video.ui.components.rememberCommentDockBackdrop
import com.android.purebilibili.feature.video.ui.components.commentSectionNotice
import com.android.purebilibili.navigation.tabSelectedPage
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.core.util.HapticType

import com.android.purebilibili.feature.video.ui.components.RelatedVideoList
import com.android.purebilibili.feature.video.viewmodel.resolveReplyCount

import androidx.compose.foundation.focusGroup
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.AppSurfaceTokens

import com.android.purebilibili.feature.video.ambient.PlayerAmbientLayout
import com.android.purebilibili.navigation.animatePagerSelection
import kotlinx.coroutines.flow.collect
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppText

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import android.content.res.Configuration
import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalDensity
import com.android.purebilibili.feature.video.ui.overlay.LocalTabletopDetailControls
import com.android.purebilibili.feature.video.ui.overlay.TabletopDetailControls
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.dp // Add this back
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.components.AppLazyRow as LazyRow
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppSplitLayout
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppSingleChoiceRow
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.feature.video.share.VideoSharePayload
import com.android.purebilibili.feature.video.share.VideoShareSheetHost
import com.android.purebilibili.feature.video.share.buildVideoSharePayload
import com.android.purebilibili.core.util.ShareUtils
import com.android.purebilibili.core.util.LocalWindowSizeClass
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.data.model.response.BgmInfo
import com.android.purebilibili.data.model.response.ViewPoint
import com.android.purebilibili.feature.video.progress.PbpProgressData
import com.android.purebilibili.feature.common.resolveIndexedVideoLazyKey
import com.android.purebilibili.feature.dynamic.components.ImagePreviewDialog
import com.android.purebilibili.feature.dynamic.components.ImagePreviewSourceAnchor
import com.android.purebilibili.feature.dynamic.components.ImagePreviewTextContent
import com.android.purebilibili.feature.video.state.VideoPlayerState
import com.android.purebilibili.feature.video.ui.components.*
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.data.model.response.AiSummaryData
import com.android.purebilibili.feature.video.note.VideoNoteEditorDocument
import com.android.purebilibili.feature.video.note.VideoNoteUiState
import com.android.purebilibili.feature.video.note.buildVideoNoteShareText
import com.android.purebilibili.feature.video.ui.section.ActionButtonsRow
import com.android.purebilibili.feature.video.ui.section.AiSummarySheet
import com.android.purebilibili.feature.video.ui.section.VideoNoteListSheet
import com.android.purebilibili.feature.video.ui.section.VideoSupplementStatsActions
import com.android.purebilibili.feature.video.ui.section.VideoNoteDeleteConfirmDialog
import com.android.purebilibili.feature.video.ui.section.VideoNoteEditorSheet
import com.android.purebilibili.feature.video.ui.section.UpInfoSection
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSection
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSectionActions
import com.android.purebilibili.feature.video.ui.section.VideoPlayerSectionState
import com.android.purebilibili.feature.video.ui.section.VideoTitleWithDesc
import com.android.purebilibili.feature.video.ui.section.resolveAllowLivePlayerSharedElementForMorph
import com.android.purebilibili.feature.video.ui.section.resolveNavigationLiveSurfaceTextureEnabled
import com.android.purebilibili.feature.video.viewmodel.AiSummaryPromptState
import com.android.purebilibili.core.store.DanmakuSettings
import com.android.purebilibili.core.store.DanmakuSettingsScope
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.feature.video.danmaku.DanmakuManager
import com.android.purebilibili.feature.video.usecase.seekPlayerFromUserAction
import com.android.purebilibili.feature.video.viewmodel.CommentUiState
import com.android.purebilibili.feature.video.viewmodel.SubReplyUiState
import com.android.purebilibili.feature.video.viewmodel.VideoEngagementUiState
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.resolveVideoCommentSkeletonSlotCount
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import com.android.purebilibili.core.ui.AdaptivePullToRefreshBox
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.core.ui.adaptive.resolveDeviceUiProfile
import com.android.purebilibili.core.ui.blur.rememberPagerChromeBackdropRecordingAllowed
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.core.ui.motion.rememberSystemReduceMotion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import kotlinx.coroutines.launch

//  共享元素过渡
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.LocalVideoTransitionAdaptiveInfo
import com.android.purebilibili.core.ui.transition.VIDEO_SHARED_COVER_ASPECT_RATIO
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionSourceCornerDp
import com.android.purebilibili.core.ui.transition.videoSharedElementBoundsTransformSpec
import com.android.purebilibili.feature.video.viewmodel.withEngagementUiState
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

internal enum class TabletSecondaryTab(val label: String, @androidx.annotation.StringRes val labelRes: Int) {
    COMMENTS("评论", com.android.purebilibili.R.string.w10v_comments),
    INTRO("简介", com.android.purebilibili.R.string.w10v_intro),
    RELATED("相关推荐", com.android.purebilibili.R.string.w10v_related_videos),
    COLLECTION("合集", com.android.purebilibili.R.string.w10v_collection),
    QUEUE("播放列表", com.android.purebilibili.R.string.w10v_playlist),
    OWNER_UPLOADS("UP 投稿", com.android.purebilibili.R.string.w10v_up_uploads);

    @Composable
    fun localizedLabel(): String = stringResource(labelRes)
}


@Composable
internal fun TabletSecondaryDanmakuActions(
    danmakuEnabled: Boolean,
    onDanmakuSendClick: () -> Unit,
    onDanmakuToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val danmakuCtx = LocalContext.current
    val layoutPolicy = remember(configuration.screenWidthDp, danmakuCtx) {
        resolveVideoContentTabBarDanmakuActionLayoutPolicy(widthDp = configuration.screenWidthDp, context = danmakuCtx)
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconButton(
            onClick = onDanmakuSendClick,
            modifier = Modifier
                .width(40.dp)
                .heightIn(min = AppChromeSizeTokens.MinimumTouchTarget),
        ) {
            com.android.purebilibili.feature.video.ui.components.PiliPlusDanmakuSendIcon()
        }
        NativeDanmakuToggleButton(
            enabled = danmakuEnabled,
            onToggle = onDanmakuToggle,
            activeTint = AppContentColors.selectionAccent(
                com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
            ),
            inactiveTint = AppContentColors.secondaryText(),
            modifier = Modifier
                .padding(end = layoutPolicy.toggleTrailingPaddingDp.dp)
                .size(layoutPolicy.toggleButtonSizeDp.dp),
            iconSize = layoutPolicy.toggleIconSizeDp.dp,
        )
    }
}


@Composable
internal fun TabletSecondaryLiquidTabRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    indicatorPositionProvider: () -> Float,
    isScrollInProgressProvider: () -> Boolean,
    modifier: Modifier = Modifier,
    measurementLabels: List<String>? = null,
) {
    val liquidGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
    val tabOptions = remember(labels, measurementLabels) {
        labels.mapIndexed { index, label ->
            val measurementLabel = measurementLabels?.getOrNull(index)
            AppSegmentOption(
                value = index,
                label = label,
                measurementLabel = measurementLabel,
                fixedMeasurementLabelWidth = measurementLabel != null,
            )
        }
    }
    AppThemeAdaptiveTabRow(
        // Glass indicator fills the measured slot; native geometry keeps its defaults.
        liquidGlassAdaptIndicatorToLabel = !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
        liquidGlassAnimateLabelWidthChanges = false,
        liquidGlassIndicatorMeasurementLabels = measurementLabels,
        role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
        centerContent = false,
        options = tabOptions,
        selectedValue = selectedIndex,
        onSelectionChange = onSelected,
        // The weighted slot sits inside 16dp pane padding and beside danmaku actions;
        // allow end-tab bloom inside that safe margin without leaking into the player or buttons.
        modifier = modifier.then(
            if (liquidGlassEnabled) {
                Modifier.drawWithContent {
                    val isLtr = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr
                    val startMarginPx = 16.dp.toPx()
                    val endMarginPx = 12.dp.toPx()
                    val leftOverflow = if (isLtr) startMarginPx else endMarginPx
                    val rightOverflow = if (isLtr) endMarginPx else startMarginPx
                    clipRect(
                        left = -leftOverflow,
                        right = size.width + rightOverflow,
                        top = -size.height,
                        bottom = size.height * 2f,
                    ) { this@drawWithContent.drawContent() }
                }
            } else Modifier
        ),
        scrollable = true,
        compactMiuixWhenTwoOptions = false,
        height = AppChromeSizeTokens.BottomBarMatchedSegmentedControlHeightDp.dp,
        indicatorHeight = AppChromeSizeTokens.BottomBarMatchedSegmentedIndicatorHeightDp.dp,
        labelFontSize = com.android.purebilibili.core.ui.appPrimaryTabLabelFontSize(),
        dragSelectionEnabled = true,
        tapPressRefractionEnabled = true,
        indicatorPositionProvider = indicatorPositionProvider,
        isScrollInProgressProvider = isScrollInProgressProvider,
    )
}

/**
 * 🖥️ 平板端视频详情页布局
 *
 * 左右分栏布局：
 * - 左侧：视频播放器 + 视频信息
 * - 右侧：评论 / 相关推荐（可切换）
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun TabletVideoLayout(
    sharedComments: androidx.compose.foundation.lazy.LazyListState,
    playerState: VideoPlayerState,
    uiState: VideoPlaybackUiState,
    detailContentState: VideoPlaybackUiState.Success? = null,
    commentStateHandle: androidx.compose.runtime.State<CommentUiState>,
    engagementState: VideoEngagementUiState,
    subReplyStateHandle: androidx.compose.runtime.State<SubReplyUiState>,
    downloadProgress: androidx.compose.runtime.State<Float>,
    commentMemberDecorationsEnabled: Boolean,
    playbackActions: VideoDetailPlaybackActions,
    engagementActions: VideoDetailEngagementActions,
    commentActions: VideoDetailCommentActions,
    configuration: Configuration,
    isVerticalVideo: Boolean,
    sleepTimerMinutes: Int?,
    viewPoints: List<ViewPoint>,
    pbpProgressData: PbpProgressData? = null,
    bvid: String,
    /** 详情页共享弹幕会话：不可在本层自行 acquire，否则开关会改到另一个实例。 */
    danmakuManager: DanmakuManager,
    coverUrl: String = "",
    onBack: () -> Unit,
    onUpClick: (Long) -> Unit,
    onNavigateToAudioMode: () -> Unit,
    onToggleFullscreen: () -> Unit,  // 📺 全屏切换回调
    onPortraitFullscreen: () -> Unit,
    isInPipMode: Boolean,
    onPipClick: () -> Unit,
    isPortraitFullscreen: Boolean = false,
    onHomeClick: () -> Unit,

    // [New] Codec & Audio Params
    currentCodec: String = "hev1",
    onCodecChange: (String) -> Unit = {},
    currentSecondCodec: String = "avc1",
    onSecondCodecChange: (String) -> Unit = {},
    currentAudioQuality: Int = -1,
    onAudioQualityChange: (Int) -> Unit = {},
    transitionEnabled: Boolean = false, //  卡片过渡动画开关
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    onBgmClick: (BgmInfo) -> Unit = {},
    showUpBadge: Boolean = true,
    onSearchKeywordClick: (String) -> Unit = {},
    onOpenBilibiliLink: ((String) -> Unit)? = null,
    // 🔁 [新增] 播放模式
    currentPlayMode: com.android.purebilibili.feature.video.player.PlayMode = com.android.purebilibili.feature.video.player.PlayMode.SEQUENTIAL,
    onPlayModeClick: () -> Unit = {},
    forceCoverOnlyOnReturn: Boolean = false,
    predictiveBackCancelRecoveryGeneration: Int = 0,
    liveSurfaceCardTransitionEnabled: Boolean = false,
    isPlayerSurfaceReady: Boolean = true,
    primaryContentReady: Boolean = true,
    commentsContentReady: Boolean = true,
    relatedContentReady: Boolean = true,
    headerSettings: SettingsManager.VideoDetailHeaderSettings?,
    videoNoteDefaultCollapsed: Boolean = true,
    playerContent: (@Composable (Modifier) -> Unit)? = null,
    externalQueueTitle: String = stringResource(R.string.w10v_playlist),
    externalQueueContent: (@Composable () -> Unit)? = null,
    transitionChromeAlphaProvider: () -> Float = { 1f },
    transitionBackdropAlphaProvider: () -> Float = { 0f },
    wallpaperCardBackingAlpha: (() -> Float)? = null,
) {
    val adaptiveInfo = com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo.current
    val windowSizeClass = LocalWindowSizeClass.current
    val effectiveWidthDp = windowSizeClass.widthDp.value.toInt().takeIf { it > 0 } ?: configuration.screenWidthDp
    val effectiveHeightDp = windowSizeClass.heightDp.value.toInt().takeIf { it > 0 } ?: configuration.screenHeightDp
    val companionPane = LocalVideoCompanionPane.current
    val contentState = detailContentState ?: (uiState as? VideoPlaybackUiState.Success)
    val hasHingePartition = adaptiveInfo.shouldAvoidHinge
    val layoutPosture = if (adaptiveInfo.shouldAvoidHinge) {
        when (adaptiveInfo.foldingFeature.hingeOrientation) {
            com.android.purebilibili.core.util.AppHingeOrientation.Horizontal ->
                com.android.purebilibili.core.util.AppFoldPosture.Tabletop
            com.android.purebilibili.core.util.AppHingeOrientation.Vertical ->
                com.android.purebilibili.core.util.AppFoldPosture.Book
            else -> adaptiveInfo.posture
        }
    } else adaptiveInfo.posture
    val layoutPolicy = remember(effectiveWidthDp, effectiveHeightDp, layoutPosture) {
        resolveTabletVideoLayoutPolicy(
            widthDp = effectiveWidthDp,
            foldPosture = layoutPosture,
            heightDp = effectiveHeightDp,
        )
    }
    var secondaryPaneModeName by rememberSaveable(bvid) {
        mutableStateOf(TabletSecondaryPaneMode.EXPANDED.name)
    }
    var requestedSecondaryTabName by rememberSaveable(bvid) { mutableStateOf<String?>(null) }
    val secondaryPaneMode = remember(secondaryPaneModeName) {
        runCatching { TabletSecondaryPaneMode.valueOf(secondaryPaneModeName) }
            .getOrDefault(TabletSecondaryPaneMode.EXPANDED)
    }
    val primaryRatio = resolveTabletPrimaryRatio(
        basePrimaryRatio = layoutPolicy.primaryRatio,
        secondaryPaneMode = secondaryPaneMode
    )
    val detailRelatedVisible = headerSettings?.showRelatedVideos == true
    val useThreePaneLayout = !companionPane && detailRelatedVisible &&
        LocalWindowSizeClass.current.shouldUseThreePaneLayout &&
        !layoutPolicy.useTabletopLayout
    val secondaryPaneHidden = companionPane || shouldHideTabletSecondaryPane(
        paneMode = secondaryPaneMode,
        useThreePaneLayout = useThreePaneLayout,
        useTabletopLayout = layoutPolicy.useTabletopLayout,
    )
    val danmakuChrome = rememberTabletDanmakuChromeState(danmakuManager)
    var pendingVideoShare by remember { mutableStateOf<VideoSharePayload?>(null) }

    // 🖥️ [修复] 使用 LocalContext 获取 Activity，而非 playerState.context
    val context = LocalContext.current
    val secondaryDefaultTab = headerSettings?.secondaryDefaultTab
        ?: com.android.purebilibili.core.store.TabletSecondaryDefaultTab.RELATED
    val secondaryDanmakuActionsEnabled = headerSettings?.secondaryDanmakuActions ?: true
    val theaterModePreferred = headerSettings?.tabletTheaterMode == true
    val theaterScope = rememberCoroutineScope()
    var theaterSideCurtainOpen by rememberSaveable(bvid) { mutableStateOf(false) }
    val isTheaterMode = resolveTabletTheaterModeActive(
        requested = theaterModePreferred,
        companionPane = companionPane,
        useTabletopLayout = layoutPolicy.useTabletopLayout,
    )
    LaunchedEffect(isTheaterMode) {
        if (!isTheaterMode) theaterSideCurtainOpen = false
    }
    val effectiveSecondaryPaneHidden = if (isTheaterMode) {
        !theaterSideCurtainOpen
    } else {
        secondaryPaneHidden
    }
    val theaterController = remember(isTheaterMode, theaterModePreferred, companionPane, layoutPolicy.useTabletopLayout) {
        if (companionPane || layoutPolicy.useTabletopLayout) {
            null
        } else {
            TabletTheaterModeController(
                isActive = isTheaterMode,
                toggle = {
                    theaterScope.launch {
                        SettingsManager.setTabletTheaterModeEnabled(context, !theaterModePreferred)
                    }
                },
            )
        }
    }
    com.android.purebilibili.core.ui.LocalNavigationBackHandler(
        enabled = isTheaterMode,
    ) {
        theaterController?.toggle()
    }
    val activity = remember(context) {
        (context as? android.app.Activity)
            ?: (context as? android.content.ContextWrapper)?.baseContext as? android.app.Activity
    }

    // 直接测量铰链避让后的可用高度，分屏和系统栏变化时不按整窗高度猜测。
    val density = LocalDensity.current
    var lowerPaneHeightPx by remember { mutableIntStateOf(0) }
    val controls = if (shouldDockTabletopDetailControls(
            posture = adaptiveInfo.posture,
            lowerHeightDp = (lowerPaneHeightPx / density.density).toInt(),
            companionPane = companionPane,
        )
    ) {
        remember(bvid) { TabletopDetailControls() }
    } else null
    CompositionLocalProvider(
        LocalTabletTheaterModeController provides theaterController,
        LocalTabletopDetailControls provides controls,
    ) {
    AppSplitLayout(
        secondaryPaneVisible = !effectiveSecondaryPaneHidden,
        allowCompactHeightTwoPane = true,
        modifier = Modifier
            .videoDetailTransitionSurface(Color.Black, transitionBackdropAlphaProvider)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        primaryContent = {
            Box(modifier = Modifier.fillMaxSize().focusGroup()) {
                // 📹 左侧：播放器 + 视频信息（可滚动）
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (controls != null) Modifier.background(Color.Black) else Modifier)
                        .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout.only(WindowInsetsSides.Top)))
                        .videoDetailBacking(if (controls != null) Color.Black else MaterialTheme.colorScheme.background, wallpaperCardBackingAlpha)
                        .videoDetailTransitionSurface(Color.Black, transitionBackdropAlphaProvider)
                ) {
                // 视频播放器（固定高度，不参与滚动）

                // 路线 A：由 SettingsSharedContainerTransition 接管容器几何，不再挂载空跑的 cover sharedBounds。
                val playerContainerModifier: Modifier = Modifier

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (controls != null) Modifier.fillMaxHeight() else Modifier)
                        .zIndex(1f)
                        .then(
                            if (isTheaterMode) {
                                Modifier.videoDetailTransitionSurface(Color.Black, transitionChromeAlphaProvider)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    PlayerAmbientLayout(
                        modifier = Modifier.fillMaxWidth().align(Alignment.Center),
                        playerModifier = playerContainerModifier
                            .layout { measurable, constraints ->
                                val availableWidthDp = constraints.maxWidth.toDp().value
                                val (widthDp, heightDp) = if (layoutPolicy.useTabletopLayout) {
                                    val width = minOf(
                                        availableWidthDp,
                                        constraints.maxHeight.toDp().value * 16f / 9f,
                                        layoutPolicy.playerMaxWidthDp.toFloat(),
                                    )
                                    width to (width * 9f / 16f)
                                } else {
                                    resolveTabletTheaterPlayerSizeDp(
                                        availableWidthDp = availableWidthDp,
                                        screenHeightDp = effectiveHeightDp,
                                        isTheaterMode = isTheaterMode,
                                        useTabletopLayout = false,
                                        policyMaxWidthDp = layoutPolicy.playerMaxWidthDp,
                                    )
                                }
                                val displayHeightDp = if (forceCoverOnlyOnReturn) {
                                    widthDp / VIDEO_SHARED_COVER_ASPECT_RATIO
                                } else {
                                    heightDp
                                }
                                val width = constraints.constrainWidth(widthDp.dp.roundToPx())
                                val height = constraints.constrainHeight(displayHeightDp.dp.roundToPx())
                                val placeable = measurable.measure(Constraints.fixed(width, height))
                                layout(width, height) { placeable.place(0, 0) }
                            }
                            .then(
                                // The transition host owns the moving media backing. A fixed
                                // black slot here remains visible after the player shrinks.
                                if (playerContent == null) {
                                    Modifier.background(MaterialTheme.colorScheme.scrim)
                                } else Modifier
                            )
                    ) {
                        // 只有独立播放器需要在组合时读取视口宽度，可移动槽位直接沿用测量约束。
                        if (playerContent != null) {
                            playerContent(Modifier.fillMaxSize())
                        } else BoxWithConstraints {
                            VideoPlayerSection(
                                state = VideoPlayerSectionState(
                                    playerState = playerState,
                                    uiState = uiState,
                                    engagementState = engagementState,
                                    commentStateHandle = commentStateHandle,
                                    isLiked = engagementState.isLiked,
                                    isDisliked = engagementState.isDisliked,
                                    likeStatusKnown = engagementState.likeStatusKnown,
                                    isFollowed = engagementState.isFollowing,
                                    followStatusKnown = engagementState.followStatusKnown,
                                    isFollowSubmitting = engagementState.isFollowSubmitting,
                                    isTripleSubmitting = engagementState.isTripleSubmitting,
                                    isCoined = engagementState.coinCount > 0,
                                    isFavorited = engagementState.isFavorited,
                                    isFullscreen = false,
                                    isInPipMode = isInPipMode,
                                    useTextureSurfaceForNavigation = resolveNavigationLiveSurfaceTextureEnabled(
                                        cardTransitionEnabled = transitionEnabled && !hasHingePartition,
                                        liveSurfaceCardTransitionEnabled = liveSurfaceCardTransitionEnabled,
                                    ),
                                    isPlayerSurfaceReady = isPlayerSurfaceReady,
                                    allowLivePlayerSharedElement = !hasHingePartition &&
                                        resolveAllowLivePlayerSharedElementForMorph(
                                            cardTransitionEnabled = transitionEnabled,
                                            liveSurfaceCardTransitionEnabled = liveSurfaceCardTransitionEnabled,
                                        ),
                                    predictiveBackCancelRecoveryGeneration = predictiveBackCancelRecoveryGeneration,
                                    bvid = bvid,
                                    coverUrl = coverUrl,
                                    cdnCount = (uiState as? VideoPlaybackUiState.Success)?.cdnCount ?: 1,
                                    cdnLineDiagnostics = remember((uiState as? VideoPlaybackUiState.Success)?.cdnLineDiagnostics) {
                                        (uiState as? VideoPlaybackUiState.Success)?.cdnLineDiagnostics?.toImmutableList()
                                            ?: persistentListOf()
                                    },
                                    isCdnProbing = (uiState as? VideoPlaybackUiState.Success)?.isCdnProbing ?: false,
                                    isAudioOnly = false,
                                    sleepTimerMinutes = sleepTimerMinutes,
                                    videoshotData = (uiState as? VideoPlaybackUiState.Success)?.videoshotData,
                                    viewPoints = remember(viewPoints) { viewPoints.toImmutableList() },
                                    pbpProgressData = pbpProgressData,
                                    isVerticalVideo = isVerticalVideo,
                                    isPortraitFullscreen = isPortraitFullscreen,
                                    currentCodec = currentCodec,
                                    currentSecondCodec = currentSecondCodec,
                                    currentAudioQuality = currentAudioQuality,
                                    currentPlayMode = currentPlayMode,
                                    viewportWidthDpOverride = maxWidth.value.toInt(),
                                ),
                                actions = VideoPlayerSectionActions(
                    resolveNextWatch = playbackActions.resolveNextWatch,
                    playNextWatch = playbackActions.playNextWatch,
                    playbackEnds = playbackActions.playbackEnds,
                                    onSavePostcardToNote = playbackActions.openVideoNoteWithPostcard,
                                    onJumpToLastPlayedPart = playbackActions.jumpToLastPlayedPart,
                                    onDismissPartResumeNotice = playbackActions.dismissPartResumeNotice,
                                    onToggleFullscreen = onToggleFullscreen,
                                    onQualityChange = playbackActions.changeQuality,
                                    onBack = if (isTheaterMode) {
                                        {
                                            theaterController?.toggle()
                                            Unit
                                        }
                                    } else {
                                        onBack
                                    },
                                    onHomeClick = onHomeClick,
                                    menuActions = playbackActions.menuActions,
                                    onQuickFavorite = { engagementActions.onFavoriteAction(true) },
                                    onSendSameDanmaku = playbackActions.sendSameDanmaku,
                                    onDoubleTapLike = engagementActions.toggleLike,
                                    onToggleFollow = engagementActions.toggleFollow,
                                    onFollow = engagementActions.followOwner,
                                    onToggleLike = engagementActions.toggleLike,
                                    onDislike = engagementActions.toggleDislike,
                                    onCoin = engagementActions.openCoinDialog,
                                    onToggleFavorite = { engagementActions.onFavoriteAction(false) },
                                    onTriple = engagementActions.doTripleAction,
                                    onReloadVideo = playbackActions.reloadVideo,
                                    onSwitchCdn = playbackActions.switchCdn,
                                    onSwitchCdnTo = playbackActions.switchCdnTo,
                                    onProbeCdnCandidates = playbackActions.probeCdnCandidates,
                                    onAudioOnlyToggle = {
                                        playbackActions.setAudioMode(true)
                                        onNavigateToAudioMode()
                                    },
                                    onSleepTimerChange = playbackActions.setSleepTimer,
                                    onPortraitFullscreen = onPortraitFullscreen,
                                    onPipClick = onPipClick,
                                    onCodecChange = onCodecChange,
                                    onSecondCodecChange = onSecondCodecChange,
                                    onAudioQualityChange = onAudioQualityChange,
                                    onPlaybackSpeedChange = playbackActions.applyPlaybackSpeed,
                                    onAudioLangChange = playbackActions.changeAudioLanguage,
                                    onSaveCover = playbackActions.saveCover,
                                    onDownloadAudio = playbackActions.downloadAudio,
                                    onPlayModeClick = onPlayModeClick,
                                    onSubtitleTrackSelected = playbackActions.selectSubtitleTrack,
                                    onDanmakuInputClick = playbackActions.showDanmakuSendDialog,
                                    onLikeDanmaku = playbackActions.likeDanmaku,
                                    onLikeDanmakuToggle = playbackActions.likeDanmakuToggle,
                                    likedDanmakuIds = playbackActions.likedDanmakuIds,
                                    onReportDanmaku = playbackActions.reportDanmaku,
                                    onRecallDanmaku = playbackActions.recallDanmaku,
                                ),
                            )
                        }
                    }
                }

                // 影院模式快捷栏：支持在不离开大舞台的前提下临时展开/收起右侧评论与推荐侧栏。
                if (isTheaterMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = layoutPolicy.infoMaxWidthDp.dp)
                            .align(Alignment.CenterHorizontally)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppSurface(
                            onClick = { theaterSideCurtainOpen = !theaterSideCurtainOpen },
                            shape = AppShapes.container(ContainerLevel.Pill),
                            color = AppSurfaceTokens.surfaceContainer(),
                        ) {
                            AppText(
                                text = stringResource(if (theaterSideCurtainOpen) R.string.w10v_collapse_comment_drawer else R.string.w10v_expand_comment_drawer),
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.primaryText(),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        AppSurface(
                            onClick = { theaterController?.toggle() },
                            shape = AppShapes.container(ContainerLevel.Pill),
                            color = AppSurfaceTokens.surfaceContainer(),
                        ) {
                            AppText(
                                text = stringResource(R.string.w10v_exit_theater),
                                style = MaterialTheme.typography.labelMedium,
                                color = AppContentColors.secondaryText(),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Tabletop 把简介移到铰链下方；普通平板仍在播放器下方展示。
                if (!layoutPolicy.useTabletopLayout &&
                    (contentState != null || uiState is VideoPlaybackUiState.Loading)
                ) {
                    VideoDetailSkeletonHandoff(
                        identity = bvid,
                        ready = contentState != null,
                        entryContentReady = headerSettings != null && primaryContentReady,
                        loading = contentState == null && uiState is VideoPlaybackUiState.Loading,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = layoutPolicy.infoMaxWidthDp.dp)
                            .align(Alignment.CenterHorizontally)
                            .videoDetailTransitionChrome(transitionChromeAlphaProvider),
                        skeleton = { VideoDetailInfoPaneSkeleton(Modifier.fillMaxSize()) },
                    ) {
                        if (contentState != null && headerSettings != null) {
                            val showSupportingInfoInPrimary =
                                !layoutPolicy.useTabletopLayout && !companionPane
                            val relatedTabFirstInSecondary = detailRelatedVisible &&
                                secondaryDefaultTab ==
                                com.android.purebilibili.core.store.TabletSecondaryDefaultTab.RELATED
                            val introSecondaryStream = resolveLargeScreenIntroSecondaryStream(
                                showSupportingInfo = showSupportingInfoInPrimary,
                                showRelatedInIntro = companionPane && detailRelatedVisible,
                                useThreePaneLayout = useThreePaneLayout,
                                relatedTabFirstInSecondary = relatedTabFirstInSecondary,
                                detailRelatedVisible = detailRelatedVisible,
                            )
                            TabletVideoInfoPane(
                                currentPositionMsProvider = { playerState.player.currentPosition },
                                success = contentState,
                                engagementState = engagementState,
                                downloadProgress = downloadProgress,
                                playbackActions = playbackActions,
                                engagementActions = engagementActions,
                                onBgmClick = onBgmClick,
                                onRelatedVideoClick = onRelatedVideoClick,
                                onOpenBilibiliLink = onOpenBilibiliLink,
                                danmakuEnabled = danmakuChrome.enabled,
                                onDanmakuSendClick = playbackActions.showDanmakuSendDialog,
                                onDanmakuToggle = danmakuChrome.onToggle,
                                onOwnerUploadsClick = {
                                    if (companionPane) onUpClick(contentState.info.owner.mid)
                                    else {
                                        requestedSecondaryTabName = TabletSecondaryTab.OWNER_UPLOADS.name
                                        secondaryPaneModeName = TabletSecondaryPaneMode.EXPANDED.name
                                    }
                                },
                                onUpClick = onUpClick,
                                headerSettings = headerSettings,
                                videoNoteDefaultCollapsed = videoNoteDefaultCollapsed,
                                showRelatedVideos = companionPane && detailRelatedVisible,
                                statusBarScrollEnabled = companionPane,
                                showSupportingInfo = showSupportingInfoInPrimary,
                                introSecondaryStream = introSecondaryStream,
                                commentStateHandle = commentStateHandle,
                                onOpenCommentsTab = {
                                    requestedSecondaryTabName = TabletSecondaryTab.COMMENTS.name
                                    secondaryPaneModeName = TabletSecondaryPaneMode.EXPANDED.name
                                },
                                onOpenRelatedTab = {
                                    requestedSecondaryTabName = TabletSecondaryTab.RELATED.name
                                    secondaryPaneModeName = TabletSecondaryPaneMode.EXPANDED.name
                                },
                                onOpenCollectionTab = {
                                    requestedSecondaryTabName = TabletSecondaryTab.COLLECTION.name
                                    secondaryPaneModeName = TabletSecondaryPaneMode.EXPANDED.name
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    },
        secondaryContent = {
            Column(
                Modifier.fillMaxSize()
                    .then(
                        if (layoutPolicy.useTabletopLayout) {
                            Modifier.onSizeChanged { lowerPaneHeightPx = it.height }
                        } else Modifier
                    )
                    .focusGroup()
                    .videoDetailTransitionChrome(transitionChromeAlphaProvider)
            ) {
                controls?.Render()
                // 右侧或悬停下屏：简介、评论与相关推荐
                val showRelatedFirstSkeleton = !useThreePaneLayout && detailRelatedVisible &&
                    secondaryDefaultTab == com.android.purebilibili.core.store.TabletSecondaryDefaultTab.RELATED
                VideoDetailSkeletonHandoff(
                    identity = bvid,
                    ready = contentState != null,
                    entryContentReady = headerSettings != null &&
                        (if (showRelatedFirstSkeleton) relatedContentReady else commentsContentReady),
                    loading = contentState == null && uiState is VideoPlaybackUiState.Loading,
                    modifier = Modifier.fillMaxSize(),
                    skeleton = {
                        VideoDetailSecondaryPaneSkeleton(
                            showComments = !showRelatedFirstSkeleton,
                            showDanmakuActions = secondaryDanmakuActionsEnabled,
                            modifier = Modifier.fillMaxSize(),
                            showIntro = layoutPolicy.useTabletopLayout,
                        )
                    },
                ) {
                    if (contentState != null && headerSettings != null) {
                        val success = contentState
                        Box(modifier = Modifier.fillMaxSize()) {
                            TabletSecondaryContent(
                                headerSettings = headerSettings,
                                sharedComments = sharedComments,
                                success = success,
                                commentStateHandle = commentStateHandle,
                                subReplyStateHandle = subReplyStateHandle,
                                playbackActions = playbackActions,
                                engagementState = engagementState,
                                engagementActions = engagementActions,
                                commentActions = commentActions,
                                playerState = playerState,
                                onUpClick = onUpClick,
                                applyStatusBarPadding = !layoutPolicy.useTabletopLayout,
                                paneMode = secondaryPaneMode,
                                onPaneModeChange = { secondaryPaneModeName = it.name },
                                onRelatedVideoClick = onRelatedVideoClick,
                                onSearchKeywordClick = onSearchKeywordClick,
                                showUpBadge = showUpBadge,
                                showIdentityDecorations = commentMemberDecorationsEnabled,
                                onOpenBilibiliLink = onOpenBilibiliLink,
                                externalQueueTitle = externalQueueTitle,
                                externalQueueContent = externalQueueContent,
                                requestedTabName = requestedSecondaryTabName,
                                onRequestedTabConsumed = { requestedSecondaryTabName = null },
                                danmakuEnabled = danmakuChrome.enabled,
                                showDanmakuActions = secondaryDanmakuActionsEnabled,
                                onDanmakuSendClick = playbackActions.showDanmakuSendDialog,
                                onDanmakuToggle = danmakuChrome.onToggle,
                                fixedTab = if (useThreePaneLayout) TabletSecondaryTab.COMMENTS else null,
                                includeRelatedTab = detailRelatedVisible,
                                relatedTabFirst = detailRelatedVisible && secondaryDefaultTab ==
                                    com.android.purebilibili.core.store.TabletSecondaryDefaultTab.RELATED,
                                introContent = if (layoutPolicy.useTabletopLayout) {
                                    {
                                        TabletVideoInfoPane(
                                            currentPositionMsProvider = { playerState.player.currentPosition },
                                            success = success,
                                            engagementState = engagementState,
                                            downloadProgress = downloadProgress,
                                            playbackActions = playbackActions,
                                            engagementActions = engagementActions,
                                            onBgmClick = onBgmClick,
                                            onRelatedVideoClick = onRelatedVideoClick,
                                            onOpenBilibiliLink = onOpenBilibiliLink,
                                            danmakuEnabled = danmakuChrome.enabled,
                                            onDanmakuSendClick = playbackActions.showDanmakuSendDialog,
                                            onDanmakuToggle = danmakuChrome.onToggle,
                                            onOwnerUploadsClick = {
                                                requestedSecondaryTabName = TabletSecondaryTab.OWNER_UPLOADS.name
                                            },
                                            onUpClick = onUpClick,
                                            headerSettings = headerSettings,
                                            videoNoteDefaultCollapsed = videoNoteDefaultCollapsed,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                } else null,
                            )
                        }
                    }
                }
            }
        },
        tertiaryContent = if (useThreePaneLayout) {
            {
                Box(Modifier.fillMaxSize().videoDetailTransitionChrome(transitionChromeAlphaProvider)) {
                    VideoDetailSkeletonHandoff(
                        identity = bvid,
                        ready = contentState != null,
                        entryContentReady = headerSettings != null && relatedContentReady,
                        loading = contentState == null && uiState is VideoPlaybackUiState.Loading,
                        modifier = Modifier.fillMaxSize(),
                        skeleton = {
                            VideoDetailSecondaryPaneSkeleton(
                                showComments = false,
                                showDanmakuActions = false,
                                modifier = Modifier.fillMaxSize(),
                            )
                        },
                    ) {
                        if (contentState != null && headerSettings != null) {
                            TabletSecondaryContent(
                                headerSettings = headerSettings,
                                sharedComments = sharedComments,
                                success = contentState,
                                commentStateHandle = commentStateHandle,
                                subReplyStateHandle = subReplyStateHandle,
                                playbackActions = playbackActions,
                                engagementState = engagementState,
                                engagementActions = engagementActions,
                                commentActions = commentActions,
                                playerState = playerState,
                                onUpClick = onUpClick,
                                paneMode = TabletSecondaryPaneMode.EXPANDED,
                                onPaneModeChange = {},
                                onRelatedVideoClick = onRelatedVideoClick,
                                onSearchKeywordClick = onSearchKeywordClick,
                                showUpBadge = showUpBadge,
                                showIdentityDecorations = commentMemberDecorationsEnabled,
                                onOpenBilibiliLink = onOpenBilibiliLink,
                                requestedTabName = null,
                                onRequestedTabConsumed = {},
                                fixedTab = TabletSecondaryTab.RELATED,
                                showDanmakuActions = false,
                                introContent = null,
                            )
                        }
                    }
                }
            }
        } else null,
        primaryRatio = primaryRatio
    )
    }
}

@Composable
internal fun TabletVideoInfoPane(
    currentPositionMsProvider: () -> Long = { 0L },
    success: VideoPlaybackUiState.Success,
    engagementState: VideoEngagementUiState,
    downloadProgress: androidx.compose.runtime.State<Float>,
    playbackActions: VideoDetailPlaybackActions,
    engagementActions: VideoDetailEngagementActions,
    onBgmClick: (BgmInfo) -> Unit,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    onOpenBilibiliLink: ((String) -> Unit)?,
    danmakuEnabled: Boolean,
    onDanmakuSendClick: () -> Unit,
    onDanmakuToggle: () -> Unit,
    onOwnerUploadsClick: () -> Unit,
    onUpClick: (Long) -> Unit,
    headerSettings: SettingsManager.VideoDetailHeaderSettings,
    videoNoteDefaultCollapsed: Boolean = true,
    modifier: Modifier = Modifier,
    showRelatedVideos: Boolean = true,
    showSupportingInfo: Boolean = false,
    introSecondaryStream: LargeScreenIntroSecondaryStream = LargeScreenIntroSecondaryStream.None,
    commentStateHandle: androidx.compose.runtime.State<CommentUiState>? = null,
    onOpenCommentsTab: (() -> Unit)? = null,
    onOpenRelatedTab: (() -> Unit)? = null,
    onOpenCollectionTab: (() -> Unit)? = null,
    onSearchKeywordClick: (String) -> Unit = {},
    statusBarScrollEnabled: Boolean = true,
) {
    val context = LocalContext.current
    var confirmDeleteNote by rememberSaveable(success.info.bvid) { mutableStateOf(false) }
    val onShareVideoNote: (VideoNoteEditorDocument, Boolean) -> Unit = { document, isDraft ->
        ShareUtils.shareText(
            context = context,
            subject = document.title.ifBlank { success.info.title },
            text = buildVideoNoteShareText(
                videoTitle = success.info.title,
                bvid = success.info.bvid,
                document = document,
                isDraft = isDraft
            ),
            chooserTitle = context.getString(R.string.w10v_share_video_note)
        )
    }
    val engagementSuccess = success.withEngagementUiState(engagementState)
    val currentPageIndex = success.info.pages
        .indexOfFirst { it.cid == success.info.cid }
        .coerceAtLeast(0)
    var pendingVideoShare by remember { mutableStateOf<VideoSharePayload?>(null) }
    VideoShareSheetHost(
        payload = pendingVideoShare,
        onDismiss = { pendingVideoShare = null },
    )
    ScrollableVideoInfoSection(
        info = engagementSuccess.info,
        isFollowing = engagementState.isFollowing,
        followStatusKnown = engagementState.followStatusKnown,
        isFavorited = engagementState.isFavorited,
        isLiked = engagementState.isLiked,
        likeStatusKnown = engagementState.likeStatusKnown,
        isDisliked = engagementState.isDisliked,
        coinCount = engagementState.coinCount,
        currentPageIndex = currentPageIndex,
        downloadProgress = downloadProgress.value,
        isInWatchLater = engagementState.isInWatchLater,
        onShareClick = {
            pendingVideoShare = buildVideoSharePayload(
                title = success.info.title,
                bvid = success.info.bvid,
                page = success.info.pages.indexOfFirst { it.cid == success.info.cid }.coerceAtLeast(0) + 1,
                positionMs = currentPositionMsProvider().coerceAtLeast(0L),
                authorId = success.info.owner.mid,
                coverUrl = success.info.pic,
                upName = success.info.owner.name,
                playCountText = com.android.purebilibili.core.util.FormatUtils
                    .formatStat(success.info.stat.view.toLong()),
            )
        },
        videoTags = success.videoTags,
        ownerFollowerCount = success.ownerFollowerCount,
        ownerVideoCount = success.ownerVideoCount,
        bgmInfo = success.bgmInfo,
        bgmInfoList = success.bgmInfoList,
        onBgmClick = onBgmClick,
        relatedVideos = if (
            showRelatedVideos ||
            introSecondaryStream == LargeScreenIntroSecondaryStream.RelatedPreview
        ) success.related else emptyList(),
        relatedLoadState = success.relatedLoadState,
        showRelatedVideos = showRelatedVideos,
        showSupportingInfo = showSupportingInfo,
        introSecondaryStream = introSecondaryStream,
        statusBarScrollEnabled = statusBarScrollEnabled,
        commentStateHandle = commentStateHandle,
        commentEmoteMap = success.emoteMap,
        onOpenCommentsTab = onOpenCommentsTab,
        onOpenRelatedTab = onOpenRelatedTab,
        onOpenCollectionTab = onOpenCollectionTab,
        onFollowClick = engagementActions.toggleFollow,
        onFavoriteClick = { engagementActions.onFavoriteAction(false) },
        onFavoriteLongClick = { engagementActions.onFavoriteAction(true) },
        onLikeClick = engagementActions.toggleLike,
        onDislikeClick = engagementActions.toggleDislike,
        onCoinClick = engagementActions.openCoinDialog,
        onTripleClick = engagementActions.doTripleAction,
        onPageSelect = playbackActions.switchPage,
        onUpClick = { mid ->
            if (mid == success.info.owner.mid) onOwnerUploadsClick() else onUpClick(mid)
        },
        onDownloadClick = playbackActions.openDownloadDialog,
        onWatchLaterClick = engagementActions.toggleWatchLater,
        onRelatedVideoClick = onRelatedVideoClick,
        onSearchKeywordClick = onSearchKeywordClick,
        onOpenBilibiliLink = onOpenBilibiliLink,
        sponsorVideoLabel = success.sponsorVideoLabel,
        aiSummary = success.aiSummary,
        aiSummaryPrompt = success.aiSummaryPrompt,
        headerSettings = headerSettings,
        onRetryAiSummary = playbackActions.retryAiSummary,
        onCreateNoteDraftFromAiSummary = playbackActions.createVideoNoteDraftFromAiSummary,
        onCaptureVideoCompanionSnapshot = playbackActions.captureVideoCompanionSnapshot,
        onCaptureVideoCompanionFrame = playbackActions.captureVideoCompanionFrame,
        onHasActiveCompanionPlayer = playbackActions.hasActiveCompanionPlayer,
        onAppendCompanionBlocksToDraft = playbackActions.appendCompanionBlocksToVideoNoteDraft,
        onTimestampClick = { timestamp -> playbackActions.seekTo(timestamp) },
        videoNoteState = success.videoNoteState,
        isLoggedIn = success.isLoggedIn,
        videoNoteDefaultCollapsed = videoNoteDefaultCollapsed,
        onOpenVideoNoteEditor = playbackActions.openVideoNoteEditor,
        onRetryVideoNote = playbackActions.retryVideoNote,
        onLoadMoreVideoNotes = playbackActions.loadMorePublicVideoNotes,
        onDeleteVideoNoteClick = { confirmDeleteNote = true },
        onShareVideoNote = { document -> onShareVideoNote(document, false) },
        onPublicVideoNoteClick = { cvid, _ ->
            onOpenBilibiliLink?.invoke("https://www.bilibili.com/read/cv$cvid")
        },
        modifier = modifier,
    )

    VideoNoteEditorSheet(
        noteState = success.videoNoteState,
        onDismiss = playbackActions.closeVideoNoteEditor,
        onDocumentChange = playbackActions.updateVideoNoteEditorDocument,
        currentTimestampProvider = playbackActions.currentVideoNoteTimestamp,
        onTimestampClick = { timestamp -> playbackActions.seekTo(timestamp) },
        onShare = { document -> onShareVideoNote(document, success.videoNoteState.editorFromAiSummary) },
        onSave = playbackActions.saveVideoNote,
        onUndoLastAppend = playbackActions.undoLastVideoNoteAppend,
        onRefreshNote = playbackActions.retryVideoNote,
    )

    VideoNoteDeleteConfirmDialog(
        visible = confirmDeleteNote,
        deleting = success.videoNoteState.deleting,
        onConfirm = {
            confirmDeleteNote = false
            playbackActions.deleteVideoNote()
        },
        onDismiss = { confirmDeleteNote = false }
    )
}

/**
 * 📝 平板右侧内容区域（评论/推荐切换）
 */
@Composable
internal fun TabletSecondaryContent(
    headerSettings: SettingsManager.VideoDetailHeaderSettings,
    playerScroll: androidx.compose.ui.input.nestedscroll.NestedScrollConnection? = null,
    sharedComments: androidx.compose.foundation.lazy.LazyListState,
    success: VideoPlaybackUiState.Success,
    commentStateHandle: androidx.compose.runtime.State<CommentUiState>,
    subReplyStateHandle: androidx.compose.runtime.State<SubReplyUiState>,
    playbackActions: VideoDetailPlaybackActions,
    engagementState: VideoEngagementUiState,
    engagementActions: VideoDetailEngagementActions,
    commentActions: VideoDetailCommentActions,
    playerState: VideoPlayerState,
    onUpClick: (Long) -> Unit,
    paneMode: TabletSecondaryPaneMode,
    onPaneModeChange: (TabletSecondaryPaneMode) -> Unit,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    showUpBadge: Boolean,
    showIdentityDecorations: Boolean,
    onSearchKeywordClick: (String) -> Unit,
    onOpenBilibiliLink: ((String) -> Unit)?,
    requestedTabName: String?,
    onRequestedTabConsumed: () -> Unit,
    externalQueueTitle: String = stringResource(R.string.w10v_playlist),
    externalQueueContent: (@Composable () -> Unit)? = null,
    fixedTab: TabletSecondaryTab? = null,
    introContent: (@Composable () -> Unit)? = null,
    applyStatusBarPadding: Boolean = true,
    includeRelatedTab: Boolean = true,
    includeOwnerUploadsTab: Boolean = true,
    relatedTabFirst: Boolean = false,
    danmakuEnabled: Boolean = true,
    showDanmakuActions: Boolean = true,
    onDanmakuSendClick: () -> Unit = {},
    onDanmakuToggle: () -> Unit = {},
) {
    val commentState by commentStateHandle
    val subReplyState by subReplyStateHandle
    val commentAppearance = rememberVideoCommentAppearance()
    // 首屏骨架按视口高度铺够槽位：少铺会让列表在数据到达时被撑长、整体跳一下。
    val commentSkeletonSlotCount = resolveVideoCommentSkeletonSlotCount(
        LocalConfiguration.current.screenHeightDp
    )
    var pendingVideoShare by remember { mutableStateOf<VideoSharePayload?>(null) }
    val tabs = rememberSecondaryTabs(
        fixedTab, introContent != null, externalQueueContent != null,
        includeRelatedTab, relatedTabFirst, success.info.ugc_season != null,
        includeOwnerUploadsTab && success.info.owner.mid > 0L,
    )
    val relatedTabIndex = tabs.indexOf(TabletSecondaryTab.RELATED).coerceAtLeast(0)
    var selectedTab by rememberSaveable(success.info.bvid, fixedTab, relatedTabFirst) {
        mutableIntStateOf(
            if (fixedTab != null) 0 else resolveTabletSecondaryDefaultTabIndex(
                tabs = tabs,
                preferRelated = relatedTabFirst,
            )
        )
    }
    val pagerState = key(success.info.bvid, fixedTab, relatedTabFirst) {
        rememberPagerState(
            initialPage = selectedTab.coerceIn(0, tabs.lastIndex),
            pageCount = { tabs.size },
        )
    }

    // 评论图片预览状态
    var showImagePreview by remember { mutableStateOf(false) }
    var previewImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var previewInitialIndex by remember { mutableIntStateOf(0) }
    var sourceRect by remember { mutableStateOf<ImagePreviewSourceAnchor?>(null) }
    var previewTextContent by remember { mutableStateOf<ImagePreviewTextContent?>(null) }

    val avatarPushEnabled = com.android.purebilibili.feature.video.ui.components.rememberCommentAvatarPushEnabled()
    val context = androidx.compose.ui.platform.LocalContext.current
    val secondaryTabLabels = rememberTabletTabLabels(tabs, externalQueueTitle, success, commentState, headerSettings.showCommentCount)
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val latestOnRequestedTabConsumed by rememberUpdatedState(onRequestedTabConsumed)
    // All material modes share this synchronization: requests drive the pager once;
    // only its settled page is persisted. Intermediate pages never become new requests.
    fun selectSecondaryTab(index: Int) {
        scope.launch { animatePagerSelection(pagerState, index) }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { settledPage ->
            selectedTab = settledPage
        }
    }
    LaunchedEffect(requestedTabName, tabs) {
        if (fixedTab != null) return@LaunchedEffect
        val requestedTab = requestedTabName?.let { name ->
            TabletSecondaryTab.entries.firstOrNull { it.name == name }
        }
        if (requestedTab != null) {
            val index = tabs.indexOf(requestedTab)
            if (index >= 0) selectSecondaryTab(index)
            latestOnRequestedTabConsumed()
        }
    }
    LaunchedEffect(subReplyState.visible) {
        if (subReplyState.visible && fixedTab != TabletSecondaryTab.RELATED) {
            resolveTabletCommentTabIndex(tabs)
                .takeIf { it >= 0 }
                ?.let { selectSecondaryTab(it) }
            if (paneMode == TabletSecondaryPaneMode.COLLAPSED) {
                onPaneModeChange(TabletSecondaryPaneMode.COMPACT)
            }
        }
    }
    val openCommentUrl: (String) -> Unit = openCommentUrl@{ rawUrl ->
        val url = rawUrl.trim()
        if (url.isEmpty()) return@openCommentUrl
        if (onOpenBilibiliLink != null) {
            onOpenBilibiliLink(url)
            return@openCommentUrl
        }

        when (val target = resolveCommentUrlNavigationTarget(url)) {
            is CommentUrlNavigationTarget.Video -> {
                onRelatedVideoClick(target.videoId, null)
                return@openCommentUrl
            }

            is CommentUrlNavigationTarget.Search -> {
                onSearchKeywordClick(target.keyword)
                return@openCommentUrl
            }

            is CommentUrlNavigationTarget.Space -> {
                onUpClick(target.mid)
                return@openCommentUrl
            }

            null -> Unit
        }

        runCatching { uriHandler.openUri(url) }
    }

    // 图片预览对话框
    if (showImagePreview && previewImages.isNotEmpty()) {
        ImagePreviewDialog(
            images = previewImages,
            initialIndex = previewInitialIndex,
            sourceRect = sourceRect?.rect,
            sourceRects = sourceRect?.galleryRects.orEmpty(),
            sourceCornerRadiusDp = sourceRect?.cornerRadiusDp
                ?: AppShapes.containerCornerDp(ContainerLevel.Field).value,
            textContent = previewTextContent,
            onDismiss = {
                showImagePreview = false
                previewTextContent = null
            }
        )
    }

    if (fixedTab == null && paneMode == TabletSecondaryPaneMode.COLLAPSED) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppTextButton(onClick = { onPaneModeChange(TabletSecondaryPaneMode.COMPACT) }) {
                AppText(stringResource(R.string.w10v_half_open))
            }
            AppTextButton(onClick = { onPaneModeChange(TabletSecondaryPaneMode.EXPANDED) }) {
                AppText(stringResource(R.string.w10v_expand))
            }
            Spacer(modifier = Modifier.height(8.dp))
            tabs.forEachIndexed { index, tab ->
                AppTextButton(onClick = {
                    selectSecondaryTab(index)
                    onPaneModeChange(TabletSecondaryPaneMode.COMPACT)
                }) {
                    AppText(if (tab == TabletSecondaryTab.QUEUE) externalQueueTitle else tab.localizedLabel())
                }
            }
        }
        return
    }

    val paneBackground = MaterialTheme.colorScheme.background
    Column(
        modifier = Modifier
            .fillMaxSize()
            // 半开沉浸模式下状态栏 inset 为 0，但挖孔仍然存在；
            // safeDrawing 取两者最大，避免 tab 条被裁切。
            .then(
                if (applyStatusBarPadding) {
                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                } else {
                    Modifier
                }
            )
            .background(paneBackground)
    ) {
        if (tabs.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TabletSecondaryLiquidTabRow(
                    labels = secondaryTabLabels.displayLabels,
                    measurementLabels = secondaryTabLabels.measurementLabels,
                    selectedIndex = pagerState.tabSelectedPage,
                    onSelected = ::selectSecondaryTab,
                    indicatorPositionProvider = {
                        pagerState.tabIndicatorPosition
                    },
                    isScrollInProgressProvider = { pagerState.isScrollInProgress },
                    modifier = Modifier.weight(1f),
                )
                if (shouldShowTabletSecondaryDanmakuActions(showDanmakuActions)) {
                    Spacer(modifier = Modifier.width(8.dp))
                    TabletSecondaryDanmakuActions(
                        danmakuEnabled = danmakuEnabled,
                        onDanmakuSendClick = onDanmakuSendClick,
                        onDanmakuToggle = onDanmakuToggle,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = secondaryTabLabels.displayLabels.firstOrNull()
                        ?: requireNotNull(fixedTab).localizedLabel(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (shouldShowTabletSecondaryDanmakuActions(showDanmakuActions)) {
                    Spacer(modifier = Modifier.width(8.dp))
                    TabletSecondaryDanmakuActions(
                        danmakuEnabled = danmakuEnabled,
                        onDanmakuSendClick = onDanmakuSendClick,
                        onDanmakuToggle = onDanmakuToggle,
                    )
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalPriorityHorizontalPagerSwipe(pagerState),
        ) { page ->
            when (tabs[page]) {
                TabletSecondaryTab.COMMENTS -> {
                    val listState = sharedComments
                    val repliesError = commentState.repliesError
                    // 首包尚未完成或正在刷新时保留骨架；真实空页不依赖控制文案或数量判断。
                    val pendingFirstLoad = commentState.replies.isEmpty() &&
                        repliesError == null &&
                        (commentState.isRepliesRefreshing || (commentState.nextPage <= 1 && !commentState.isRepliesEnd))
                    val shouldLoadMore by remember(
                        listState,
                        commentState.isRepliesLoading,
                        commentState.isRepliesRefreshing,
                        repliesError,
                        commentState.isRepliesEnd,
                        commentState.replies.size,
                    ) {
                        derivedStateOf {
                            val layoutInfo = listState.layoutInfo
                            val totalItems = layoutInfo.totalItemsCount
                            val lastVisibleItemIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                            totalItems > 0 && lastVisibleItemIndex >= totalItems - 3
                        }
                    }
                    LaunchedEffect(
                        shouldLoadMore,
                        commentState.isRepliesLoading,
                        commentState.isRepliesRefreshing,
                        repliesError,
                        commentState.isRepliesEnd,
                        commentState.replies.size,
                        commentState.nextPage,
                    ) {
                        if (
                            shouldLoadMore &&
                            !commentState.isRepliesLoading &&
                            !commentState.isRepliesRefreshing &&
                            repliesError == null &&
                            !commentState.isRepliesEnd
                        ) {
                            commentActions.loadComments()
                        }
                    }

                    if (subReplyState.visible) {
                        VideoInlineSubReplyDetailContent(
                            state = subReplyState,
                            commentState = commentState,
                            emoteMap = success.emoteMap,
                            maxTimestampMs = success.videoDurationMs.takeIf { it > 0L },
                            onLoadMore = commentActions.loadMoreSubReplies,
                            onRefresh = commentActions.refreshSubReplies,
                            onSortModeChange = commentActions.setSubReplySortMode,
                            onDismiss = commentActions.closeSubReply,
                            onRootCommentClick = playbackActions.openRootCommentComposer,
                            onTimestampClick = { positionMs ->
                                seekPlayerFromUserAction(playerState.player, positionMs)
                            },
                            onImagePreview = { images, index, rect, textContent ->
                                previewImages = images
                                previewInitialIndex = index
                                sourceRect = rect
                                previewTextContent = textContent
                                showImagePreview = true
                            },
                            onReplyClick = playbackActions.replyTo,
                            onConversationClick = commentActions.openSubReplyConversation,
                            onConversationBack = commentActions.closeSubReplyConversation,
                            onDissolveStart = commentActions.startSubDissolve,
                            onDeleteComment = commentActions.deleteSubComment,
                            onCheckCommentFraud = commentActions.checkCommentFraud,
                            onCommentLike = commentActions.likeComment,
                            onCommentHate = commentActions.hateComment,
                            onReportComment = commentActions.reportComment,
                            onToggleTopComment = commentActions.toggleTopComment,
                            onUrlClick = openCommentUrl,
                            showIdentityDecorations = showIdentityDecorations,
                            onAvatarClick = { mid -> mid.toLongOrNull()?.let(onUpClick) ?: Unit }
                        )
                    } else {
                        val commentGlassEnabled = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled
                        val commentBarGlassEnabled = rememberVideoCommentBarGlassEnabled()
                        val commentListBottomPadding = resolveBottomInputBarContentBottomPadding(
                            showBar = true,
                            floatingLiquidGlass = commentBarGlassEnabled,
                            showActionButtonsFallback = false,
                            replyButtonBottomInset = commentReplyButtonBottomInset(),
                            compactCommentButton = true,
                        )
                        var showCommentSearchSheet by remember { mutableStateOf(false) }
                        StatusBarScrollableContent(listState, enabled = !showCommentSearchSheet && !showImagePreview)
                        val commentDockVisibility = remember { MutableTransitionState(true) }
                        val commentChromeBackdropSource = if (commentGlassEnabled || commentBarGlassEnabled) {
                            rememberCommentDockBackdrop(
                                visibilityState = commentDockVisibility,
                                contentReady = commentBarGlassEnabled,
                                otherConsumerVisible = commentGlassEnabled && showCommentSearchSheet,
                                recordingAllowed = rememberPagerChromeBackdropRecordingAllowed(pagerState, page),
                                backdropBackground = paneBackground,
                            )
                        } else null
                        val commentChromeBackdrop = commentChromeBackdropSource?.backdrop
                        val hideSortHeader = headerSettings.hideChromeOnScroll
                        val sortHeaderHeightPx = remember { mutableFloatStateOf(0f) }
                        val sortHeaderCollapsePx = remember(listState) { mutableFloatStateOf(0f) }
                        val sortHeaderScroll = rememberVideoCommentHeaderScrollConnection(
                            listState = listState,
                            collapsePx = sortHeaderCollapsePx,
                            maxCollapsePx = { sortHeaderHeightPx.floatValue },
                            enabled = hideSortHeader,
                            pagerScrolling = { pagerState.isScrollInProgress },
                        )
                        Column(modifier = Modifier.fillMaxSize()) {
                            CommentSortHeader(
                                count = commentState.replyCount,
                                sortMode = commentState.sortMode,
                                onSortModeChange = { mode ->
                                    commentActions.setSortMode(mode)
                                    scope.launch {
                                        com.android.purebilibili.core.store.SettingsManager
                                            .setCommentDefaultSortMode(context, mode.apiMode)
                                    }
                                },
                                onSearchClick = { showCommentSearchSheet = true },
                                compactTypography = true,
                                modifier = Modifier
                                    .graphicsLayer {
                                        clip = hideSortHeader && sortHeaderCollapsePx.floatValue > 0f
                                    }
                                    .layout { measurable, constraints ->
                                        val header = measurable.measure(constraints)
                                        val height = if (hideSortHeader) {
                                            (header.height - sortHeaderCollapsePx.floatValue)
                                                .roundToInt().coerceAtLeast(0)
                                        } else {
                                            header.height
                                        }
                                        layout(header.width, height) {
                                            header.placeRelative(0, 0)
                                        }
                                    }
                                    .onSizeChanged { sortHeaderHeightPx.floatValue = it.height.toFloat() },
                            )
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AdaptivePullToRefreshBox(
                                isRefreshing = commentState.isRepliesRefreshing,
                                onRefresh = commentActions.refreshComments,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                val commentSortBlurEnabled =
                                    com.android.purebilibili.core.ui.components.rememberCommentSortBlurTransitionEnabled()
                                val commentSortTransitionModifier =
                                    com.android.purebilibili.core.ui.components.rememberListSortBlurTransitionModifier(
                                        sortKey = commentState.sortMode,
                                        scopeKey = success.info.bvid,
                                        direction = com.android.purebilibili.core.ui.components.resolveListSortDirection(
                                            descending = commentState.sortMode ==
                                                com.android.purebilibili.feature.video.viewmodel.CommentSortMode.NEWEST,
                                        ),
                                        loading = commentState.isRepliesLoading,
                                        enabled = commentSortBlurEnabled,
                                    )
                                LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(commentSortTransitionModifier)
                                    // 列表回顶后先展开播放器，再把剩余下拉交给刷新容器。
                                    .then(if (playerScroll != null) Modifier.nestedScroll(playerScroll) else Modifier)
                                    .nestedScroll(sortHeaderScroll)
                                    .then(commentChromeBackdropSource?.modifier ?: Modifier),
                                contentPadding = PaddingValues(
                                    start = 8.dp,
                                    top = 8.dp,
                                    end = 8.dp,
                                    bottom = commentListBottomPadding,
                                )
                            ) {
                            commentSectionNotice(commentState.pageControl)
            commentState.voteCard?.let { card ->
                                item(key = "tablet_vote_${card.voteId}") {
                                    VideoCommentVoteCard(
                                        card = card,
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    )
                                }
                            }
                            if (repliesError != null) {
                                item(key = "tablet_comment_refresh_error") {
                                    com.android.purebilibili.feature.video.ui.components.VideoCommentLoadError(
                                        message = repliesError,
                                        onRetry = { if (commentState.replies.isNotEmpty() && !commentState.isRepliesEnd) commentActions.loadComments() else commentActions.refreshComments() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(if (commentState.replies.isEmpty() && commentState.voteCard == null) Modifier.fillParentMaxHeight(0.7f) else Modifier),
                                    )
                                }
                            }
                            items(
                                items = commentState.replies,
                                key = { it.rpid },
                                contentType = { resolveReplyItemContentType(it) }
                            ) { reply ->
                                val menuBindings = resolveReplyMenuBindings(
                                    item = reply,
                                    currentMid = commentState.currentMid,
                                    upMid = success.info.owner.mid,
                                    pinnedReplyIds = commentState.pinnedReplyIds,
                                    callbacks = commentActions.replyMenuCallbacks(),
                                )
                                com.android.purebilibili.core.ui.animation.MaybeDissolvableVideoCard(
                                    isDissolving = reply.rpid in commentState.dissolvingIds,
                                    onDissolveComplete = { commentActions.deleteComment(reply.rpid) },
                                    cardId = "comment_${reply.rpid}",
                                    publishGlobalDissolveState = false,
                                    // 小间距防止裁剪；淡入淡出作用于整个评论槽位。
                                    modifier = videoCommentItemModifier().padding(bottom = 1.dp)
                                ) {
                                    ReplyItemView(
                                        avatarListState = listState.takeIf { avatarPushEnabled },
                                        item = reply,
                                        emoteMap = success.emoteMap,
                                        upMid = success.info.owner.mid,
                                        showUpFlag = commentState.showUpFlag,
                                        showIdentityDecorations = showIdentityDecorations,
                                        isPinned = menuBindings.isPinned,
                                        onClick = {},
                                        onSubClick = commentActions.openSubReply,
                                        onTimestampClick = { positionMs ->
                                            seekPlayerFromUserAction(playerState.player, positionMs)
                                        },
                                        maxTimestampMs = success.videoDurationMs.takeIf { it > 0L },
                                        onImagePreview = { images, index, rect, textContent ->
                                            previewImages = images
                                            previewInitialIndex = index
                                            sourceRect = rect
                                            previewTextContent = textContent
                                            showImagePreview = true
                                        },
                                        onLikeClick = { commentActions.likeComment(reply.rpid) },
                                        onHateClick = { commentActions.hateComment(reply.rpid) },
                                        isLiked = reply.rpid in commentState.likedComments,
                                        isHated = reply.rpid in commentState.hatedComments,
                                        onReplyClick = { playbackActions.replyTo(reply) },
                                        onReportClick = menuBindings.onReportClick,
                                        canToggleTop = menuBindings.canToggleTop,
                                        onToggleTopClick = menuBindings.onToggleTopClick,
                                        onDeleteClick = if (commentState.currentMid > 0 && reply.mid == commentState.currentMid) {
                                            { commentActions.startDissolve(reply.rpid) }
                                        } else null,
                                        onCheckFraudClick = menuBindings.onCheckFraudClick,
                                        onUrlClick = openCommentUrl,
                                        onAvatarClick = { mid -> mid.toLongOrNull()?.let { onUpClick(it) } }
                                    )
                                }
                            }
                            // 有评论数但列表空、无错误：加载中或请求还没发起，都显示骨架。
                            if (
                                (commentState.isRepliesLoading || pendingFirstLoad) &&
                                commentState.replies.isEmpty()
                            ) {
                                // 骨架拆成多个独立 lazy item（而不是 1 个 item 里塞 5 行）：
                                // 数据到达时是一个槽位换一个槽位，列表锚点不失效，不会整体跳一下。
                                videoCommentSkeletonItems(
                                    slotCount = commentSkeletonSlotCount,
                                    keyPrefix = "tablet_comment_skeleton_",
                                )
                            } else if (commentState.isRepliesLoading) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AdaptiveLoadingIndicator()
                                    }
                                }
                            }
                            }
                            }

                        if (
                            commentState.replies.isEmpty() &&
                            !commentState.isRepliesLoading &&
                            !commentState.isRepliesRefreshing &&
                            !pendingFirstLoad &&
                            repliesError == null
                        ) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppText(
                                    text = commentState.pageControl?.emptyMessage()?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w10v_no_comments),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = commentAppearance.secondaryTextColor
                                )
                                if (includeRelatedTab) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    AppText(
                                        text = stringResource(R.string.w10v_check_related_first),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = commentAppearance.secondaryTextColor
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    AppTextButton(onClick = {
                                        scope.launch {
                                            animatePagerSelection(pagerState, relatedTabIndex)
                                        }
                                    }) {
                                        AppText(stringResource(R.string.w10v_switch_to_related))
                                    }
                                }
                            }
                        }

                        BottomInputBar(
                            modifier = Modifier.align(Alignment.BottomCenter),
                            floatingLiquidGlass = commentBarGlassEnabled,
                            glassVisibilityState = commentDockVisibility,
                            isLiked = engagementState.isLiked,
                            likeStatusKnown = engagementState.likeStatusKnown,
                            isFavorited = engagementState.isFavorited,
                            isCoined = engagementState.coinCount > 0,
                            onLikeClick = engagementActions.toggleLike,
                            onFavoriteClick = { engagementActions.onFavoriteAction(false) },
                            onFavoriteLongClick = { engagementActions.onFavoriteAction(true) },
                            onCoinClick = engagementActions.openCoinDialog,
                            onShareClick = {
                                pendingVideoShare = buildVideoSharePayload(
                                    title = success.info.title,
                                    bvid = success.info.bvid,
                                    page = success.info.pages.indexOfFirst { it.cid == success.info.cid }.coerceAtLeast(0) + 1,
                                    positionMs = playerState.player.currentPosition.coerceAtLeast(0L),
                                    authorId = success.info.owner.mid,
                                    coverUrl = success.info.pic,
                                    upName = success.info.owner.name,
                                    playCountText = com.android.purebilibili.core.util.FormatUtils
                                        .formatStat(success.info.stat.view.toLong()),
                                )
                            },
                            onCommentClick = playbackActions.openRootCommentComposer,
                            backdrop = commentChromeBackdrop,
                            isScrollInProgressProvider = { listState.isScrollInProgress },
                            scrollPositionProvider = {
                                listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
                            },
                            showActionButtons = false,
                            compactCommentButton = true,
                        )

                        VideoShareSheetHost(
                            payload = pendingVideoShare,
                            onDismiss = { pendingVideoShare = null },
                        )

                        if (showCommentSearchSheet) {
                            CommentSearchSheet(
                                replies = commentState.replies,
                                upMid = success.info.owner.mid,
                                onCommentClick = { reply ->
                                    playbackActions.replyTo(reply)
                                },
                                onSubReplyClick = commentActions.openSubReply,
                                onDismiss = { showCommentSearchSheet = false },
                                miuixBackdrop = commentChromeBackdrop,
                            )
                        }

                           }
                        }
                    }
                }

                TabletSecondaryTab.INTRO -> {
                    introContent?.invoke()
                }

                TabletSecondaryTab.RELATED -> {
                    val visibleRelatedVideos = success.related
                    val relatedVideoCardLayout = rememberRelatedVideoCardLayout()
                    val relatedListState = key(success.info.bvid) { rememberLazyListState() }
                    val relatedRows = remember(visibleRelatedVideos) {
                        chunkRelatedVideosForHomeStyleGrid(visibleRelatedVideos)
                    }
                    if (success.relatedLoadState != VideoPlaybackUiState.RelatedLoadState.LOADING) {
                        RelatedReadingPositionEffect(RelatedListHost.Tablet, relatedListState, visibleRelatedVideos)
                    }
                    val relatedReveal = androidx.compose.runtime.key(success.info.bvid) {
                        rememberVideoDetailLateContentReveal(
                            animateOnMount = false,
                            contentVisible = visibleRelatedVideos.isNotEmpty(),
                        )
                    }
                    StatusBarScrollableContent(relatedListState)
                    RelatedVideoList(
                        cardLayout = relatedVideoCardLayout,
                        modifier = Modifier.fillMaxSize(),
                        state = relatedListState,
                        contentPadding = PaddingValues(8.dp)
                    ) { cardPresentation ->
                            if (success.relatedLoadState == VideoPlaybackUiState.RelatedLoadState.LOADING) {
                                item(key = "tablet_related_loading") {
                                    Column {
                                        repeat(com.android.purebilibili.feature.video.ui.components.RELATED_VIDEO_SKELETON_ROW_COUNT) {
                                            com.android.purebilibili.feature.video.ui.components.RelatedVideoGridRowSkeleton(
                                                cardLayout = relatedVideoCardLayout,
                                                cardPresentation = cardPresentation,
                                            )
                                        }
                                    }
                                }
                            } else if (visibleRelatedVideos.isEmpty()) {
                                item(key = "tablet_related_empty") {
                                    AppText(
                                        stringResource(if (success.relatedLoadState == VideoPlaybackUiState.RelatedLoadState.FAILED) R.string.w10v_related_load_failed else R.string.w10v_no_related),
                                        modifier = Modifier.padding(16.dp),
                                    )
                                }
                            }

                            itemsIndexed(
                                items = relatedRows,
                                key = { rowIndex, row -> RelatedListHost.Tablet.rowKey(rowIndex, row.first()) },
                                contentType = { _, _ -> "tablet_related_row" },
                            ) { _, row ->
                                CompositionLocalProvider(
                                    LocalVideoCardSharedElementSourceRoute provides
                                        com.android.purebilibili.feature.video.ui.components.resolveRelatedVideoCardHostRoute(
                                            LocalVideoCardSharedElementSourceRoute.current, success.info.bvid,
                                        )
                                ) {
                                    com.android.purebilibili.feature.video.ui.components.RelatedVideoRowHandoff(
                                        cardLayout = relatedVideoCardLayout,
                                        cardPresentation = cardPresentation,
                                        reveal = relatedReveal,
                                    ) {
                                        RelatedVideoGridRow(
                                            videos = row,
                                            cardLayout = relatedVideoCardLayout,
                                            cardPresentation = cardPresentation,
                                            followingMids = success.followingMids,
                                            showUpBadge = showUpBadge,
                                            onVideoClick = { video ->
                                                val navOptions = buildVideoNavigationOptions(
                                                    targetCid = video.cid,
                                                    coverUrl = video.pic,
                                                    fromRecommendation = true,
                                                ) ?: android.os.Bundle.EMPTY
                                                onRelatedVideoClick(video.bvid, navOptions)
                                            },
                                            onUpClick = onUpClick,
                                        )
                                    }
                                }
                            }
                    }
                }

                TabletSecondaryTab.QUEUE -> {
                    externalQueueContent?.invoke()
                }

                TabletSecondaryTab.COLLECTION -> {
                    val season = success.info.ugc_season
                    if (season != null) {
                        TabletCollectionPane(
                            ugcSeason = season,
                            currentBvid = success.info.bvid,
                            currentCid = success.info.cid,
                            currentAid = success.info.aid,
                            onEpisodeClick = { episode ->
                                onRelatedVideoClick(
                                    episode.bvid,
                                    buildVideoNavigationOptions(targetCid = episode.cid)
                                )
                            }
                        )
                    }
                }

                TabletSecondaryTab.OWNER_UPLOADS -> {
                    TabletOwnerUploadsPane(
                        mid = success.info.owner.mid,
                        onVideoClick = onRelatedVideoClick
                    )
                }
            }
        }
    }
}

@Composable
private fun TabletCollectionPane(
    ugcSeason: com.android.purebilibili.data.model.response.UgcSeason,
    currentBvid: String,
    currentCid: Long,
    currentAid: Long,
    onEpisodeClick: (com.android.purebilibili.data.model.response.UgcEpisode) -> Unit
) {
    val selectionHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.MENUS)
    val episodes = remember(ugcSeason.sections) { ugcSeason.sections.flatMap { it.episodes } }
    LazyColumn(
        state = rememberStatusBarLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = ugcSeason.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = AppContentColors.primaryText(),
                    )
                    AppText(
                        text = stringResource(R.string.w10v_videos_count_fmt, episodes.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                }
                com.android.purebilibili.feature.video.ui.components.CollectionSubscriptionButton(
                    collectionId = ugcSeason.id,
                    currentBvid = currentBvid,
                    currentAid = currentAid,
                )
            }
        }
        items(episodes, key = { it.id }, contentType = { "ugc_episode_row" }) { episode ->
            val isCurrent = isCurrentUgcEpisode(currentBvid, currentCid, episode)
            AppSingleChoiceRow(
                selected = isCurrent,
                onClick = {
                    if (!isCurrent) {
                        selectionHaptic(HapticType.LIGHT)
                        onEpisodeClick(episode)
                    }
                },
                shape = AppShapes.container(ContainerLevel.Card),
                modifier = Modifier.fillMaxWidth()
            ) {
                val coverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
                Box(
                    modifier = Modifier
                        .width(112.dp)
                        .aspectRatio(coverAspectRatio)
                        .clip(AppShapes.container(ContainerLevel.Chip)),
                ) {
                    PageAwareAsyncImage(
                        colorFilter = rememberContentImageDimFilter(),
                        model = com.android.purebilibili.core.util.FormatUtils.fixImageUrl(episode.arc?.pic.orEmpty()),
                        contentDescription = episode.title,
                        contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(coverAspectRatio),
                        modifier = Modifier.fillMaxSize()
                    )
                    com.android.purebilibili.feature.video.ui.components.CollectionAccessBadge(
                        episode = episode,
                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = episode.title,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        color = AppContentColors.primaryText()
                    )
                    if (isCurrent) AppText(text = stringResource(R.string.w10v_playing_now), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}


/**
 * 📊 平板视频信息区域（可滚动版）
 * 使用 LazyColumn 确保内容过多时可以滚动，避免布局冲突
 */
@Composable
private fun ScrollableVideoInfoSection(
    info: com.android.purebilibili.data.model.response.ViewInfo,
    isFollowing: Boolean,
    followStatusKnown: Boolean = false,
    isFavorited: Boolean,
    isLiked: Boolean,
    likeStatusKnown: Boolean = false,
    isDisliked: Boolean = false,
    coinCount: Int,
    currentPageIndex: Int,
    downloadProgress: Float?,
    isInWatchLater: Boolean,
    videoTags: List<com.android.purebilibili.data.model.response.VideoTag>,
    ownerFollowerCount: Int?,
    ownerVideoCount: Int?,
    bgmInfo: BgmInfo? = null,
    bgmInfoList: List<BgmInfo> = emptyList(),
    onBgmClick: (BgmInfo) -> Unit = {},
    onFollowClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onFavoriteLongClick: () -> Unit = {},
    onLikeClick: () -> Unit,
    onDislikeClick: () -> Unit = {},
    onCoinClick: () -> Unit,
    onTripleClick: () -> Unit,
    onPageSelect: (Int) -> Unit,
    onUpClick: (Long) -> Unit,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    onSearchKeywordClick: (String) -> Unit = {},
    onOpenBilibiliLink: ((String) -> Unit)?,
    sponsorVideoLabel: String = "",
    aiSummary: AiSummaryData? = null,
    aiSummaryPrompt: AiSummaryPromptState? = null,
    headerSettings: SettingsManager.VideoDetailHeaderSettings,
    onRetryAiSummary: () -> Unit = {},
    onCreateNoteDraftFromAiSummary: () -> Unit = {},
    onCaptureVideoCompanionSnapshot: () -> com.android.purebilibili.feature.video.companion.VideoCompanionPlaybackSnapshot? = { null },
    onCaptureVideoCompanionFrame: suspend () -> com.android.purebilibili.core.ai.AiImageAttachment? = { null },
    onHasActiveCompanionPlayer: () -> Boolean = { false },
    onAppendCompanionBlocksToDraft: (List<com.android.purebilibili.feature.video.note.VideoNoteBlock>, Long) -> Boolean = { _, _ -> false },
    onTimestampClick: (Long) -> Unit = {},
    videoNoteState: VideoNoteUiState = VideoNoteUiState(),
    isLoggedIn: Boolean = false,
    videoNoteDefaultCollapsed: Boolean = true,
    onOpenVideoNoteEditor: () -> Unit = {},
    onRetryVideoNote: () -> Unit = {},
    onLoadMoreVideoNotes: () -> Unit = {},
    onDeleteVideoNoteClick: () -> Unit = {},
    onShareVideoNote: (VideoNoteEditorDocument) -> Unit = {},
    onPublicVideoNoteClick: (Long, String) -> Unit = { _, _ -> },
    onShareClick: () -> Unit = {},
    relatedVideos: List<com.android.purebilibili.data.model.response.RelatedVideo> = emptyList(),
    relatedLoadState: VideoPlaybackUiState.RelatedLoadState = VideoPlaybackUiState.RelatedLoadState.READY,
    showRelatedVideos: Boolean = true,
    showSupportingInfo: Boolean = false,
    introSecondaryStream: LargeScreenIntroSecondaryStream = LargeScreenIntroSecondaryStream.None,
    statusBarScrollEnabled: Boolean = true,
    commentStateHandle: androidx.compose.runtime.State<CommentUiState>? = null,
    commentEmoteMap: Map<String, String>,
    onOpenCommentsTab: (() -> Unit)? = null,
    onOpenRelatedTab: (() -> Unit)? = null,
    onOpenCollectionTab: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    ownerTrailingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    val windowSizeClass = LocalWindowSizeClass.current
    val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
    val systemReduceMotion = rememberSystemReduceMotion()
    val entranceSpec = remember(
        windowSizeClass.widthSizeClass,
        adaptiveInfo.posture,
        systemReduceMotion,
    ) {
        resolveTabletVideoInfoEntranceSpec(
            motionTier = resolveDeviceUiProfile(
                widthSizeClass = windowSizeClass.widthSizeClass,
                foldPosture = adaptiveInfo.posture,
            ).motionTier,
            systemReduceMotion = systemReduceMotion,
        )
    }
    var entranceVisible by remember(info.bvid) { mutableStateOf(false) }
    LaunchedEffect(info.bvid) {
        entranceVisible = true
    }
    val readingPosition = LocalIntroReadingPosition.current
    val supportingInfoExpansion = readingPosition?.expansion
        ?: key(info.bvid) { rememberSaveable { mutableStateOf<Boolean?>(null) } }
    val supportingInfoExpanded = supportingInfoExpansion.value ?: if (showSupportingInfo) {
        headerSettings.defaultExpanded
    } else {
        com.android.purebilibili.feature.video.ui.section.resolveVideoInfoInitialExpandedState(
            info.desc.isNotBlank(), videoTags.isNotEmpty(), headerSettings.defaultExpanded,
        )
    }
    val changeExpansion: (Boolean) -> Unit = {
        supportingInfoExpansion.value = it
        readingPosition?.tabletIntroSelected = true
    }
    var showAiSummarySheet by remember(info.bvid) { mutableStateOf(false) }
    var showNoteListSheet by remember(info.bvid) { mutableStateOf(false) }
    val companionHost = com.android.purebilibili.feature.video.companion.rememberVideoCompanionHostHandle(
        bvid = info.bvid,
        cid = info.cid,
        videoNoteState = videoNoteState,
        captureSnapshot = onCaptureVideoCompanionSnapshot,
        hasActivePlayer = onHasActiveCompanionPlayer,
        seekToPositionMs = onTimestampClick,
        appendBlocksToDraft = onAppendCompanionBlocksToDraft,
        captureFrame = onCaptureVideoCompanionFrame,
    )
    val introListState = key(info.bvid) { rememberLazyListState() }
    val readingLayout = rememberIntroTextLayout(
        if (showSupportingInfo) IntroHost.TabletPreview else IntroHost.TabletTitle,
        introListState, supportingInfoExpanded,
    )
    StatusBarScrollableContent(
        introListState,
        enabled = statusBarScrollEnabled && !showAiSummarySheet && !showNoteListSheet,
    )

    LazyColumn(
        state = introListState,
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 12.dp)
    ) {
        // 1. UP主信息
        item {
            TabletVideoInfoStaggeredItem(
                visible = entranceVisible,
                index = 0,
                spec = entranceSpec,
            ) {
                UpInfoSection(
                    showFollowButton = headerSettings.showFollowButton,
                    info = info,
                    onOpenLiveRoom = onOpenBilibiliLink,
                    isFollowing = isFollowing,
                    followStatusKnown = followStatusKnown,
                    onFollowClick = onFollowClick,
                    onUpClick = onUpClick,
                    followerCount = ownerFollowerCount,
                    videoCount = ownerVideoCount,
                    horizontalPadding = 0.dp,
                    trailingContent = ownerTrailingContent,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        // 2. 视频标题
        item {
            TabletVideoInfoStaggeredItem(
                visible = entranceVisible,
                index = 1,
                spec = entranceSpec,
                modifier = if (showSupportingInfo) Modifier else readingLayout.itemModifier,
            ) {
                VideoTitleWithDesc(
                    headerSettings = headerSettings,
                    info = info,
                    showDescriptionAndTags = !showSupportingInfo,
                    readingLayout = readingLayout,
                    expandedOverride = supportingInfoExpanded,
                    onExpandedChange = changeExpansion,
                    videoTags = videoTags,
                    bgmList = com.android.purebilibili.feature.video.ui.section.resolveDisplayBgmList(
                        bgmInfo = bgmInfo,
                        bgmInfoList = bgmInfoList,
                        videoTags = videoTags,
                    ),
                    sponsorLabel = sponsorVideoLabel,
                    trailingStatsContent = {
                        VideoSupplementStatsActions(
                            showAiSummary = headerSettings.showAiSummary,
                            showNote = headerSettings.showNote,
                            onAiSummaryClick = { showAiSummarySheet = true },
                            onNoteClick = { showNoteListSheet = true },
                            showAiCompanion = companionHost.enabled,
                            onAiCompanionClick = companionHost.openCompanion,
                            companionTriggerModifier = companionHost.triggerModifier,
                        )
                    },
                    onBgmClick = onBgmClick,
                    onDescriptionUrlClick = onOpenBilibiliLink,
                    onTagClick = onSearchKeywordClick
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        // 3. 互动按钮
        item {
            TabletVideoInfoStaggeredItem(
                visible = entranceVisible,
                index = 2,
                spec = entranceSpec,
            ) {
                ActionButtonsRow(
                    info = info,
                    isLiked = isLiked,
                    likeStatusKnown = likeStatusKnown,
                    isDisliked = isDisliked,
                    isFavorited = isFavorited,
                    coinCount = coinCount,
                    isInWatchLater = isInWatchLater,
                    onLikeClick = onLikeClick,
                    onDislikeClick = onDislikeClick,
                    onCoinClick = onCoinClick,
                    onFavoriteClick = onFavoriteClick,
                    onFavoriteLongClick = onFavoriteLongClick,
                    onTripleClick = onTripleClick,
                    onDownloadClick = onDownloadClick,
                    onWatchLaterClick = onWatchLaterClick,
                    downloadProgress = downloadProgress ?: -1f,
                    onCommentClick = { /* 平板模式不需要跳转评论 */ },
                    showCommentAction = false,
                    onShareClick = onShareClick
                )
            }
        }


        if (showSupportingInfo && (info.desc.isNotBlank() || videoTags.isNotEmpty())) {
            item(key = "tablet_intro_description_preview") {
                Column(readingLayout.itemModifier.fillMaxWidth().padding(top = 20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        AppText(stringResource(R.string.w10v_video_description), style = MaterialTheme.typography.titleSmall)
                        AppTextButton(onClick = { changeExpansion(!supportingInfoExpanded) }) {
                            AppText(stringResource(if (supportingInfoExpanded) R.string.w10v_collapse else R.string.w10v_expand))
                        }
                    }
                    com.android.purebilibili.feature.video.ui.section.VideoDescriptionAndTags(
                        headerSettings = headerSettings,
                        info = info,
                        videoTags = videoTags,
                        expanded = supportingInfoExpanded,
                        readingLayout = readingLayout,
                        showCollapsedPreview = true,
                        onDescriptionUrlClick = onOpenBilibiliLink,
                        onBgmClick = onBgmClick,
                        onTagClick = onSearchKeywordClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (showSupportingInfo &&
            headerSettings.showAiSummary &&
            com.android.purebilibili.feature.video.ui.section.hasAiSummaryContent(aiSummary)
        ) {
            val summaryPreview = aiSummary?.modelResult?.summary?.trim().orEmpty().ifBlank {
                aiSummary?.modelResult?.outline?.firstOrNull()?.title?.trim().orEmpty()
            }
            if (summaryPreview.isNotBlank()) {
                item(key = "tablet_intro_ai_summary_preview") {
                    Spacer(modifier = Modifier.height(14.dp))
                    com.android.purebilibili.core.ui.components.AppSurface(
                        onClick = { showAiSummarySheet = true },
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = AppSurfaceTokens.surfaceContainer(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppText(
                                    text = stringResource(R.string.w10v_ai_video_summary),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AppContentColors.primaryText(),
                                )
                                AppText(
                                    text = stringResource(R.string.w10v_view_details),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppContentColors.accent(),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            AppText(
                                text = summaryPreview,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                maxLines = 3,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 6. 分P选择器
        item {
            if (info.pages.size > 1) {
                Spacer(modifier = Modifier.height(12.dp))
                PagesSelector(
                    pages = info.pages,
                    coverUrl = info.pic,
                    currentPageIndex = currentPageIndex,
                    onPageSelect = onPageSelect
                )
            }
        }

        // 合集快捷选集条：大屏左栏直接可点切换剧集，不必先到右栏切 Tab。
        val collectionSeason = info.ugc_season
        if (showSupportingInfo && collectionSeason != null && collectionSeason.sections.isNotEmpty()) {
            item(key = "tablet_intro_collection_strip") {
                TabletIntroCollectionStrip(
                    ugcSeason = collectionSeason,
                    currentBvid = info.bvid,
                    currentCid = info.cid,
                    onEpisodeClick = { episode ->
                        onRelatedVideoClick(
                            episode.bvid,
                            buildVideoNavigationOptions(targetCid = episode.cid),
                        )
                    },
                    onOpenCollectionTab = onOpenCollectionTab,
                )
            }
        }

        // 互补次级流：右栏默认推荐时左栏展示热门评论精选；右栏默认评论时左栏展示推荐预览。
        when (introSecondaryStream) {
            LargeScreenIntroSecondaryStream.HotComments -> {
                if (commentStateHandle != null) {
                    item(key = "tablet_intro_hot_comments_preview", contentType = "tablet_intro_hot_comments_preview") {
                        TabletIntroHotCommentsPreview(
                            commentStateHandle = commentStateHandle,
                            subject = com.android.purebilibili.feature.video.viewmodel.CommentSubjectKey(info.aid),
                            emoteMap = commentEmoteMap,
                            fallbackCommentCount = info.stat.knownReplyCount,
                            onOpenCommentsTab = onOpenCommentsTab,
                        )
                    }
                }
            }
            LargeScreenIntroSecondaryStream.RelatedPreview -> {
                if (detailRelatedSectionVisible(relatedLoadState, relatedVideos)) {
                    item(key = "tablet_intro_related_preview") {
                        TabletIntroRelatedSection(
                            title = stringResource(R.string.w10v_more_recommendations),
                            relatedVideos = relatedVideos,
                            relatedLoadState = relatedLoadState,
                            onRelatedVideoClick = onRelatedVideoClick,
                            onViewAllClick = onOpenRelatedTab,
                        )
                    }
                }
            }
            LargeScreenIntroSecondaryStream.None -> Unit
        }

        if (showRelatedVideos && relatedLoadState == VideoPlaybackUiState.RelatedLoadState.LOADING) {
            item(key = "tablet_intro_related_loading") {
                TabletRelatedCarouselSkeleton()
            }
        } else if (showRelatedVideos && relatedVideos.isEmpty()) {
            item(key = "tablet_intro_related_empty") {
                AppText(
                    stringResource(if (relatedLoadState == VideoPlaybackUiState.RelatedLoadState.FAILED) R.string.w10v_related_load_failed else R.string.w10v_no_related),
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        // 6. 更多推荐 (水平滚动)。大屏右栏已有相关推荐 Tab 时不再重复。
        if (showRelatedVideos && relatedVideos.isNotEmpty()) {
            item {
                TabletIntroRelatedSection(
                    title = stringResource(R.string.w10v_more_recommendations),
                    relatedVideos = relatedVideos,
                    relatedLoadState = relatedLoadState,
                    onRelatedVideoClick = onRelatedVideoClick,
                    onViewAllClick = null,
                )
                // 底部留白，防止被圆角遮挡
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    AiSummarySheet(
        visible = showAiSummarySheet,
        aiSummary = aiSummary,
        promptState = aiSummaryPrompt,
        onDismiss = { showAiSummarySheet = false },
        onTimestampClick = onTimestampClick,
        onRetry = onRetryAiSummary,
        onCreateNoteDraft = {
            showAiSummarySheet = false
            onCreateNoteDraftFromAiSummary()
        }
    )

    com.android.purebilibili.feature.video.companion.VideoCompanionOverlayHost(
        handle = companionHost,
        onOpenOfficialSummary = { showAiSummarySheet = true },
    )

    VideoNoteListSheet(
        visible = showNoteListSheet,
        noteState = videoNoteState,
        isLoggedIn = isLoggedIn,
        onDismiss = { showNoteListSheet = false },
        onCreateOrEditClick = {
            showNoteListSheet = false
            onOpenVideoNoteEditor()
        },
        onRetryClick = onRetryVideoNote,
        onDeleteClick = {
            showNoteListSheet = false
            onDeleteVideoNoteClick()
        },
        onShareClick = onShareVideoNote,
        onPublicNoteClick = onPublicVideoNoteClick,
        onAuthorClick = { mid ->
            if (mid > 0L) onOpenBilibiliLink?.invoke("https://space.bilibili.com/$mid")
        },
        onLoadMore = onLoadMoreVideoNotes,
        onOfficialEditorClick = {
            showNoteListSheet = false
            onOpenBilibiliLink?.invoke(
                "https://www.bilibili.com/h5/note-app?oid=${info.aid}&pagefrom=ugcvideo"
            )
        }
    )
}

@Composable
private fun TabletVideoInfoStaggeredItem(
    visible: Boolean,
    index: Int,
    spec: TabletVideoInfoEntranceSpec,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!spec.enabled) {
        Box(modifier = modifier) { content() }
        return
    }
    val delayMillis = index.coerceAtLeast(0) * spec.staggerDelayMillis
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(
            animationSpec = tween(
                durationMillis = spec.durationMillis,
                delayMillis = delayMillis,
                easing = AppMotionEasing.EmphasizedEnter,
            ),
        ) + slideInVertically(
            animationSpec = tween(
                durationMillis = spec.durationMillis,
                delayMillis = delayMillis,
                easing = AppMotionEasing.EmphasizedEnter,
            ),
            initialOffsetY = { fullHeight -> -fullHeight / spec.initialOffsetDivisor },
        ),
    ) {
        content()
    }
}


@Composable
private fun TabletRelatedCarouselSkeleton(modifier: Modifier = Modifier) {
    val animationGate = com.android.purebilibili.core.ui.rememberDecorativeAnimationGate(
        respectComponentMotion = false,
    )
    val color = com.android.purebilibili.core.ui.skeleton.rememberContentSkeletonBlockColor(
        com.android.purebilibili.core.ui.skeleton.rememberSkeletonSweepState(
            animated = animationGate.active,
            initialPosition = -1.5f,
            durationMillis = 1500,
        ),
    )
    Column(modifier = modifier.then(animationGate.modifier)) {
        Spacer(Modifier.height(24.dp))
        AppText(
            text = stringResource(R.string.w10v_more_recommendations),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = AppContentColors.primaryText(),
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 4.dp),
            userScrollEnabled = false,
        ) {
            items(
                count = 3,
                key = { index -> "related_skeleton_$index" },
                contentType = { "related_skeleton_card" },
            ) {
                Column(Modifier.width(160.dp)) {
                    com.android.purebilibili.core.ui.skeleton.ContentSkeletonBlock(
                        color = color,
                        shape = AppShapes.container(ContainerLevel.Chip),
                        modifier = Modifier.fillMaxWidth().aspectRatio(com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()),
                    )
                    Spacer(Modifier.height(6.dp))
                    com.android.purebilibili.core.ui.skeleton.ContentSkeletonText(
                        text = stringResource(R.string.w10v_skeleton_title),
                        style = MaterialTheme.typography.bodySmall,
                        colorProvider = color,
                        maxLines = 2,
                    )
                    Spacer(Modifier.height(2.dp))
                    com.android.purebilibili.core.ui.skeleton.ContentSkeletonText(
                        text = stringResource(R.string.w10v_skeleton_up),
                        style = MaterialTheme.typography.labelSmall,
                        colorProvider = color,
                    )
                }
            }
        }
    }
}

private fun detailRelatedSectionVisible(
    relatedLoadState: VideoPlaybackUiState.RelatedLoadState,
    relatedVideos: List<com.android.purebilibili.data.model.response.RelatedVideo>,
): Boolean = relatedVideos.isNotEmpty() || relatedLoadState == VideoPlaybackUiState.RelatedLoadState.LOADING

@Composable
private fun TabletIntroRelatedSection(
    title: String,
    relatedVideos: List<com.android.purebilibili.data.model.response.RelatedVideo>,
    relatedLoadState: VideoPlaybackUiState.RelatedLoadState,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    onViewAllClick: (() -> Unit)?,
) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = AppContentColors.primaryText(),
            )
            if (onViewAllClick != null) {
                AppTextButton(onClick = onViewAllClick) {
                    AppText(stringResource(R.string.w10v_view_all_chevron))
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (relatedLoadState == VideoPlaybackUiState.RelatedLoadState.LOADING && relatedVideos.isEmpty()) {
            TabletRelatedCarouselSkeleton()
        } else if (relatedVideos.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 4.dp),
            ) {
                itemsIndexed(
                    items = relatedVideos.take(10),
                    key = { index, video ->
                        resolveIndexedVideoLazyKey(
                            namespace = "tablet_related_video",
                            index = index,
                            bvid = video.bvid,
                            aid = video.aid,
                            cid = video.cid,
                        )
                    },
                ) { _, video ->
                    Column(
                        modifier = Modifier
                            .width(156.dp)
                            .clickable {
                                val activity = (context as? android.app.Activity)
                                    ?: (context as? android.content.ContextWrapper)?.baseContext as? android.app.Activity
                                val options = activity?.let {
                                    android.app.ActivityOptions.makeSceneTransitionAnimation(it).toBundle()
                                }
                                val navOptions = buildVideoNavigationOptions(
                                    base = options,
                                    targetCid = video.cid,
                                    coverUrl = video.pic,
                                    fromRecommendation = true,
                                )
                                onRelatedVideoClick(video.bvid, navOptions)
                            },
                    ) {
                        val coverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(coverAspectRatio)
                                .clip(AppShapes.container(ContainerLevel.Chip))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            PageAwareAsyncImage(
                                colorFilter = rememberContentImageDimFilter(),
                                model = com.android.purebilibili.core.util.FormatUtils.fixImageUrl(video.pic),
                                contentDescription = null,
                                contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(coverAspectRatio),
                                modifier = Modifier.fillMaxSize(),
                            )
                            FeedVideoStatusBadges(
                                bvid = video.bvid,
                                labels = video.statusLabels,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp),
                            )
                            com.android.purebilibili.feature.home.components.cards.VideoCardCoverDurationText(
                                text = com.android.purebilibili.core.util.FormatUtils.formatDuration(video.duration),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        AppText(
                            text = video.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppContentColors.primaryText(),
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        AppText(
                            text = video.owner.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = AppContentColors.secondaryText(),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabletIntroCollectionStrip(
    ugcSeason: com.android.purebilibili.data.model.response.UgcSeason,
    currentBvid: String,
    currentCid: Long,
    onEpisodeClick: (com.android.purebilibili.data.model.response.UgcEpisode) -> Unit,
    onOpenCollectionTab: (() -> Unit)?,
) {
    val episodes = remember(ugcSeason.sections) { ugcSeason.sections.flatMap { it.episodes } }
    if (episodes.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppText(
                text = stringResource(R.string.w10v_collection_title_fmt, ugcSeason.title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = AppContentColors.primaryText(),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onOpenCollectionTab != null) {
                AppTextButton(onClick = onOpenCollectionTab) {
                    AppText(stringResource(R.string.w10v_episodes_count_chevron_fmt, episodes.size))
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            items(episodes, key = { it.id }, contentType = { "ugc_episode_chip" }) { episode ->
                val isCurrent = isCurrentUgcEpisode(currentBvid, currentCid, episode)
                AppSurface(
                    onClick = { if (!isCurrent) onEpisodeClick(episode) },
                    shape = AppShapes.container(ContainerLevel.Card),
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    } else {
                        AppSurfaceTokens.surfaceContainer()
                    },
                    border = if (isCurrent) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    } else null,
                    modifier = Modifier.width(142.dp),
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        val coverAspectRatio = com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(coverAspectRatio)
                                .clip(AppShapes.container(ContainerLevel.Chip))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            PageAwareAsyncImage(
                                colorFilter = rememberContentImageDimFilter(),
                                model = com.android.purebilibili.core.util.FormatUtils.fixImageUrl(
                                    episode.arc?.pic.orEmpty(),
                                ),
                                contentDescription = episode.title,
                                contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(coverAspectRatio),
                                modifier = Modifier.fillMaxSize(),
                            )
                            com.android.purebilibili.feature.video.ui.components.CollectionAccessBadge(
                                episode = episode,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp),
                            )
                            if (isCurrent) {
                                AppText(
                                    text = stringResource(R.string.w10v_playing_short),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(4.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                                            AppShapes.container(ContainerLevel.Chip),
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        AppText(
                            text = episode.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else AppContentColors.primaryText(),
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabletIntroHotCommentsPreview(
    commentStateHandle: androidx.compose.runtime.State<CommentUiState>,
    subject: com.android.purebilibili.feature.video.viewmodel.CommentSubjectKey,
    emoteMap: Map<String, String>,
    fallbackCommentCount: Int?,
    onOpenCommentsTab: (() -> Unit)?,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val commentState by commentStateHandle
    val previewComments = remember(commentState.replies) {
        commentState.replies.filter { it.content.message.isNotBlank() }.take(3)
    }
    val totalCount = commentState.resolveReplyCount(
        subject = subject,
        detailCount = fallbackCommentCount,
    )
    Column(modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppText(
                    text = stringResource(R.string.w10v_hot_comments),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = AppContentColors.primaryText(),
                )
                if (totalCount != null && totalCount > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    AppText(
                        text = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, totalCount.toLong()),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.secondaryText(),
                    )
                }
            }
            if (onOpenCommentsTab != null) {
                AppTextButton(onClick = onOpenCommentsTab) {
                    AppText(stringResource(R.string.w10v_view_all_chevron))
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (previewComments.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                previewComments.forEach { reply ->
                    AppSurface(
                        onClick = { onOpenCommentsTab?.invoke() },
                        shape = AppShapes.container(ContainerLevel.Card),
                        color = AppSurfaceTokens.surfaceContainer(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PageAwareAsyncImage(
                                    model = com.android.purebilibili.core.util.FormatUtils.fixImageUrl(reply.member.avatar),
                                    contentDescription = reply.member.uname,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                AppText(
                                    text = reply.member.uname.ifBlank { stringResource(R.string.w10v_user_fallback) },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AppContentColors.primaryText(),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (reply.like > 0) {
                                    AppText(
                                        text = stringResource(R.string.w10v_likes_count_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, reply.like.toLong())),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AppContentColors.secondaryText(),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            CommentEmotePreviewText(
                                content = reply.content,
                                emoteMap = emoteMap,
                                style = MaterialTheme.typography.bodySmall,
                                color = AppContentColors.secondaryText(),
                                maxLines = 3,
                            )
                        }
                    }
                }
            }
        } else if (onOpenCommentsTab != null) {
            AppSurface(
                onClick = onOpenCommentsTab,
                shape = AppShapes.container(ContainerLevel.Card),
                color = AppSurfaceTokens.surfaceContainer(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppText(
                        text = stringResource(if (commentState.isRepliesLoading) R.string.w10v_loading_hot_comments else R.string.w10v_tap_open_comments),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppContentColors.secondaryText(),
                    )
                    AppText(
                        text = stringResource(R.string.w10v_enter_chevron),
                        style = MaterialTheme.typography.labelMedium,
                        color = AppContentColors.accent(),
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberTabletTabLabels(
    tabs: List<TabletSecondaryTab>,
    externalQueueTitle: String,
    success: VideoPlaybackUiState.Success,
    commentState: CommentUiState,
    showVideoDetailCommentCount: Boolean,
): TabletSecondaryTabLabelSet {
    val context = LocalContext.current
    val commentReplyCount = commentState.resolveReplyCount(
        subject = com.android.purebilibili.feature.video.viewmodel.CommentSubjectKey(success.info.aid),
        detailCount = success.info.stat.knownReplyCount,
    )
    val formattedCommentCount = remember(commentReplyCount, showVideoDetailCommentCount, context) {
        if (showVideoDetailCommentCount && commentReplyCount != null) {
            com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(
                context,
                commentReplyCount.coerceAtLeast(0).toLong(),
            )
        } else {
            null
        }
    }
    val commentCountPattern = stringResource(R.string.w10v_comments_count_fmt, "8888")
    return remember(
        tabs,
        externalQueueTitle,
        showVideoDetailCommentCount,
        formattedCommentCount,
        commentCountPattern,
        context,
    ) {
        resolveTabletSecondaryTabLabels(
            tabs = tabs,
            externalQueueTitle = externalQueueTitle,
            showCommentCount = showVideoDetailCommentCount,
            formattedCommentCount = formattedCommentCount,
            commentCountPattern = commentCountPattern,
            resolveBaseLabel = { tab -> context.getString(tab.labelRes) },
            formatCommentLabelWithCount = { countText ->
                context.getString(R.string.w10v_comments_count_fmt, countText)
            },
        )
    }
}

@Composable
private fun rememberSecondaryTabs(
    fixedTab: TabletSecondaryTab?,
    hasIntro: Boolean,
    hasQueue: Boolean,
    includeRelated: Boolean,
    relatedFirst: Boolean,
    hasCollection: Boolean,
    hasOwnerUploads: Boolean,
): List<TabletSecondaryTab> = remember(
    fixedTab, hasIntro, hasQueue, includeRelated, relatedFirst, hasCollection, hasOwnerUploads,
) {
    buildList {
        if (fixedTab != null) {
            add(fixedTab)
            if (hasQueue) add(TabletSecondaryTab.QUEUE)
            return@buildList
        }
        if (includeRelated && relatedFirst) add(TabletSecondaryTab.RELATED)
        add(TabletSecondaryTab.COMMENTS)
        if (hasQueue) add(TabletSecondaryTab.QUEUE)
        if (hasIntro) add(TabletSecondaryTab.INTRO)
        if (includeRelated && !relatedFirst) add(TabletSecondaryTab.RELATED)
        if (hasCollection) add(TabletSecondaryTab.COLLECTION)
        if (hasOwnerUploads) add(TabletSecondaryTab.OWNER_UPLOADS)
    }
}
