// 文件路径: feature/video/screen/VideoContentSection.kt
package com.android.purebilibili.feature.video.screen

import com.android.purebilibili.core.util.animateScrollToTop

import com.android.purebilibili.feature.video.ui.components.commentSectionNotice
import com.android.purebilibili.navigation.tabIndicatorPosition
import com.android.purebilibili.core.ui.motion.AppMotionEasing
import com.android.purebilibili.feature.video.ui.components.RelatedVideoList

import com.android.purebilibili.core.ui.AppContentColors

import androidx.compose.material.icons.outlined.Edit

import com.android.purebilibili.navigation.animatePagerSelection
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.AppHorizontalDivider

import androidx.compose.ui.geometry.Rect
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.handwriting.handwritingDetector
import androidx.compose.foundation.layout.*
import com.android.purebilibili.core.ui.components.AppLazyColumn as LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import com.android.purebilibili.core.ui.components.AppHorizontalPager as HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.common.copyOnLongPress
import com.android.purebilibili.core.ui.common.verticalPriorityHorizontalPagerSwipe
import com.android.purebilibili.core.util.ShareUtils
import com.android.purebilibili.core.ui.rememberBackToTopButtonEnabled
import com.android.purebilibili.core.ui.components.AppLiquidGlassBackToTopButton
import com.android.purebilibili.core.ui.AppChromeSizeTokens
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.AppTopTabPresentation
import com.android.purebilibili.core.ui.rememberAppPlayerChromeProfile
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppTextButton
import com.android.purebilibili.core.ui.components.AppSegmentOption
import com.android.purebilibili.core.ui.components.AppThemeAdaptiveTabRow
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.feature.home.components.BiliPaiImmersiveTopBar
import com.android.purebilibili.feature.home.components.biliPaiProgressiveTopBlur
import com.android.purebilibili.core.ui.blur.ChromeBackdropSource
import com.android.purebilibili.core.ui.blur.topSolidProgressiveFade
import com.android.purebilibili.core.ui.performance.TrackJankStateFlag
import com.android.purebilibili.core.ui.performance.TrackScrollJank
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import com.android.purebilibili.data.model.response.RelatedVideo
import com.android.purebilibili.data.model.response.ReplyItem
import com.android.purebilibili.data.model.response.ReplyVoteCard
import com.android.purebilibili.data.model.response.VideoTag
import com.android.purebilibili.data.model.response.ViewInfo
import com.android.purebilibili.data.model.response.BgmInfo
import com.android.purebilibili.feature.video.ui.section.VideoTitleWithDesc
import com.android.purebilibili.feature.video.ui.section.UpInfoSection
import com.android.purebilibili.feature.video.ui.section.ActionButtonsRow
import com.android.purebilibili.feature.video.ui.section.resolveVideoDetailMotionBudget
import com.android.purebilibili.feature.video.ui.section.shouldAnimateVideoDetailLayout
import com.android.purebilibili.feature.video.ui.components.NativeDanmakuToggleButton
import com.android.purebilibili.feature.video.ui.components.RelatedVideoGridRow
import com.android.purebilibili.feature.video.ui.components.chunkRelatedVideosForHomeStyleGrid
import com.android.purebilibili.feature.video.ui.components.rememberRelatedVideoCardLayout
import com.android.purebilibili.feature.video.ui.components.CollectionRow
import com.android.purebilibili.feature.video.ui.components.CollectionSheet
import com.android.purebilibili.feature.video.ui.components.PagesSelector
import com.android.purebilibili.feature.video.ui.components.CommentListHeader
import com.android.purebilibili.feature.video.ui.components.VideoCommentFloatingHeader
import com.android.purebilibili.feature.video.ui.components.CommentSortHeader
import com.android.purebilibili.feature.video.ui.components.CommentSortFilterBar
import com.android.purebilibili.feature.video.ui.components.CommentSearchSheet
import com.android.purebilibili.feature.video.ui.components.ReplyItemView
import com.android.purebilibili.feature.video.ui.components.ReplyMenuCallbacks
import com.android.purebilibili.feature.video.ui.components.VideoCommentVoteCard
import com.android.purebilibili.feature.video.ui.components.rememberVideoCommentAppearance
import com.android.purebilibili.feature.video.ui.components.resolveReplyItemContentType
import com.android.purebilibili.feature.video.ui.components.resolveReplyMenuBindings
import com.android.purebilibili.feature.video.ui.components.shouldShowVideoCommentBackToTop
import com.android.purebilibili.feature.video.ui.components.LandscapeSidePanel
import com.android.purebilibili.feature.video.ui.components.LandscapeSidePanelEdge
import com.android.purebilibili.feature.video.ui.components.videoCommentItemModifier
import com.android.purebilibili.feature.video.ui.components.videoCommentSkeletonItems
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.feature.video.viewmodel.CommentSortMode
import com.android.purebilibili.feature.video.viewmodel.VideoPlaybackUiState
import com.android.purebilibili.feature.video.viewmodel.resolveVideoCommentSkeletonSlotCount
import com.android.purebilibili.feature.dynamic.components.ImagePreviewDialog
import com.android.purebilibili.feature.dynamic.components.ImagePreviewTextContent
import com.android.purebilibili.feature.dynamic.components.ImagePreviewSourceAnchor
import com.android.purebilibili.core.ui.AdaptiveLoadingIndicator
import com.android.purebilibili.data.model.response.AiSummaryData
import com.android.purebilibili.feature.video.ui.section.AiSummarySheet
import com.android.purebilibili.feature.video.ui.section.VideoSupplementStatsActions
import com.android.purebilibili.feature.video.ui.section.VideoNoteListSheet
import com.android.purebilibili.feature.video.ui.section.VideoNoteDeleteConfirmDialog
import com.android.purebilibili.feature.video.ui.section.VideoNoteEditorSheet
import com.android.purebilibili.feature.video.note.VideoNoteEditorDocument
import com.android.purebilibili.feature.video.note.VideoNoteUiState
import com.android.purebilibili.feature.video.note.buildVideoNoteShareText
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.theme.AppUiStyle
import com.android.purebilibili.core.theme.LocalAppUiStyle
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R

internal fun shouldShowDanmakuSendInput(isPlayerCollapsed: Boolean): Boolean = !isPlayerCollapsed

/** Trailing send/toggle chrome stays on both 简介 and 评论. */
internal const val VIDEO_CONTENT_TAB_DOUBLE_TAP_WINDOW_MS = 350L

internal fun isVideoContentTabDoubleTap(
    selectedTabIndex: Int,
    tappedTabIndex: Int,
    lastTappedTabIndex: Int,
    lastTapAtMs: Long,
    nowMs: Long,
    windowMs: Long = VIDEO_CONTENT_TAB_DOUBLE_TAP_WINDOW_MS,
): Boolean {
    if (selectedTabIndex != tappedTabIndex) return false
    if (lastTappedTabIndex != tappedTabIndex || lastTapAtMs <= 0L) return false
    val delta = nowMs - lastTapAtMs
    return delta in 0L..windowMs
}

internal fun shouldShowVideoContentTabBarDanmakuActions(
    selectedTabIndex: Int,
): Boolean = selectedTabIndex == 0 || selectedTabIndex == 1

internal data class VideoContentTabBarLayoutSpec(
    val tabsRowWeight: Float,
    val tabsRowScrollable: Boolean,
    val containerHorizontalPaddingDp: Int,
    val tabHorizontalPaddingDp: Int,
    val tabVerticalPaddingDp: Int,
    val tabSpacingDp: Int,
    val selectedTabFontSizeSp: Int,
    val unselectedTabFontSizeSp: Int,
    val indicatorWidthDp: Int,
    val segmentedControlHeightDp: Int,
    val segmentedControlIndicatorHeightDp: Int
)

internal fun hasVideoContentTabBarIndicatorScaleClearance(
    containerHeightDp: Int,
    indicatorHeightDp: Int
): Boolean {
    val geometry = com.android.purebilibili.core.ui.resolveMatchedLiquidIndicatorGeometry(
        dockHeightDp = containerHeightDp.toFloat(),
        indicatorHeightDp = indicatorHeightDp.toFloat(),
    )
    return geometry.pressedHeightDp > containerHeightDp
}


internal data class VideoContentTabBarLiquidChromeSpec(
    val reusesLiquidGlassDock: Boolean,
    val segmentedControlHeightDp: Int,
    val segmentedControlIndicatorHeightDp: Int,
    val labelFontSizeSp: Int,
    val itemWidthDp: Int?,
    val liquidGlassEffectsEnabled: Boolean,
    val useTransparentTabRowBackground: Boolean,
)

/** Two-character labels (简介/评论) plus dock item padding; matches comment-sort 13sp → 66dp. */
internal fun resolveVideoContentTabBarDockItemWidthDp(labelFontSizeSp: Int): Int {
    if (labelFontSizeSp <= 0) return 0
    return (labelFontSizeSp * 2) + 40
}

internal fun shouldReuseVideoContentTabBarLiquidGlassDock(
    androidNativeLiquidGlassEnabled: Boolean,
    hasBackdrop: Boolean,
): Boolean = androidNativeLiquidGlassEnabled && hasBackdrop

internal fun resolveVideoContentTabBarStartPaddingDp(
    reusesLiquidGlassDock: Boolean,
    containerHorizontalPaddingDp: Int,
): Int = if (reusesLiquidGlassDock) 16 else containerHorizontalPaddingDp

internal val phoneVideoDetailTabBarMinHeight = AppChromeSizeTokens.MinimumTouchTarget

internal fun resolveVideoContentTabBarLiquidChromeSpec(
    androidNativeLiquidGlassEnabled: Boolean,
    hasBackdrop: Boolean,
    layoutSpec: VideoContentTabBarLayoutSpec,
): VideoContentTabBarLiquidChromeSpec {
    val reusesLiquidGlassDock = shouldReuseVideoContentTabBarLiquidGlassDock(
        androidNativeLiquidGlassEnabled = androidNativeLiquidGlassEnabled,
        hasBackdrop = hasBackdrop,
    )
    val labelFontSizeSp = layoutSpec.unselectedTabFontSizeSp
    return VideoContentTabBarLiquidChromeSpec(
        reusesLiquidGlassDock = reusesLiquidGlassDock,
        segmentedControlHeightDp = layoutSpec.segmentedControlHeightDp,
        segmentedControlIndicatorHeightDp = layoutSpec.segmentedControlIndicatorHeightDp,
        labelFontSizeSp = labelFontSizeSp,
        itemWidthDp = if (reusesLiquidGlassDock) {
            resolveVideoContentTabBarDockItemWidthDp(labelFontSizeSp)
        } else {
            null
        },
        liquidGlassEffectsEnabled = reusesLiquidGlassDock,
        useTransparentTabRowBackground = reusesLiquidGlassDock,
    )
}

internal fun resolveVideoContentTabBarLayoutSpec(widthDp: Int): VideoContentTabBarLayoutSpec {
    return if (widthDp < 400) {
        VideoContentTabBarLayoutSpec(
            tabsRowWeight = 1f,
            tabsRowScrollable = true,
            containerHorizontalPaddingDp = 8,
            tabHorizontalPaddingDp = 8,
            tabVerticalPaddingDp = 7,
            tabSpacingDp = 10,
            selectedTabFontSizeSp = 16,
            unselectedTabFontSizeSp = 15,
            indicatorWidthDp = 28,
            segmentedControlHeightDp = 40,
            segmentedControlIndicatorHeightDp = AppChromeSizeTokens.BottomBarMatchedSegmentedIndicatorHeightDp
        )
    } else {
        VideoContentTabBarLayoutSpec(
            tabsRowWeight = 1f,
            tabsRowScrollable = true,
            containerHorizontalPaddingDp = 12,
            tabHorizontalPaddingDp = 12,
            tabVerticalPaddingDp = 8,
            tabSpacingDp = 16,
            selectedTabFontSizeSp = 17,
            unselectedTabFontSizeSp = 16,
            indicatorWidthDp = 32,
            segmentedControlHeightDp = 40,
            segmentedControlIndicatorHeightDp = AppChromeSizeTokens.BottomBarMatchedSegmentedIndicatorHeightDp
        )
    }
}

internal data class VideoContentTabBarDanmakuActionLayoutPolicy(
    val toggleIconSizeDp: Int,
    val toggleButtonSizeDp: Int,
    val toggleTrailingPaddingDp: Int,
    val sendMinHeightDp: Int,
    val sendTextSizeSp: Int,
    val sendLabel: String,
)

/** Native PiliPlus tab-bar actions: plain “发弹幕” text + icon-only danmaku switch. */
internal fun resolveVideoContentTabBarDanmakuActionLayoutPolicy(
    widthDp: Int,
    context: android.content.Context? = com.android.purebilibili.core.network.NetworkModule.appContext,
): VideoContentTabBarDanmakuActionLayoutPolicy {
    val compact = widthDp < 400
    return VideoContentTabBarDanmakuActionLayoutPolicy(
        toggleIconSizeDp = 22,
        toggleButtonSizeDp = AppChromeSizeTokens.MinimumTouchTarget.value.toInt(),
        toggleTrailingPaddingDp = if (compact) 4 else 6,
        sendMinHeightDp = AppChromeSizeTokens.MinimumTouchTarget.value.toInt(),
        sendTextSizeSp = 12,
        sendLabel = context?.getString(R.string.w10v_send_danmaku) ?: "发弹幕",
    )
}

internal data class VideoContentTabSwitchAnimationSpec(
    val durationMs: Int
)

internal fun resolveVideoContentTabSwitchAnimationSpec(
    presentation: AppTopTabPresentation,
    liquidGlassEnabled: Boolean = false,
): VideoContentTabSwitchAnimationSpec {
    // Glass reuses the moving dock even when the underlying native style is underline.
    // Keep native MD3/Miuix timing unchanged when glass is disabled.
    if (liquidGlassEnabled) return VideoContentTabSwitchAnimationSpec(durationMs = 360)
    return when (presentation) {
        AppTopTabPresentation.MOVING_CAPSULE -> VideoContentTabSwitchAnimationSpec(durationMs = 360)
        AppTopTabPresentation.MATERIAL_UNDERLINE,
        AppTopTabPresentation.TONAL_CAPSULE -> VideoContentTabSwitchAnimationSpec(durationMs = 300)
    }
}

/** 普通视频与番剧共用点击及松手后的分页节奏。 */
@Composable
internal fun rememberVideoContentTabSelectionAnimationSpec(): androidx.compose.animation.core.FiniteAnimationSpec<Float> {
    val liquidGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
    val playerChromeProfile = rememberAppPlayerChromeProfile()
    val tabSwitchAnimationSpec = remember(playerChromeProfile.tabPresentation, liquidGlassEnabled) {
        resolveVideoContentTabSwitchAnimationSpec(playerChromeProfile.tabPresentation, liquidGlassEnabled)
    }
    val componentMotionEnabled = com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
    val easing = remember(playerChromeProfile.tabPresentation, liquidGlassEnabled) {
        if (liquidGlassEnabled || playerChromeProfile.tabPresentation == AppTopTabPresentation.MOVING_CAPSULE) {
            AppMotionEasing.M1Standard
        } else {
            AppMotionEasing.StandardEase
        }
    }
    val tabSelectionAnimationSpec = remember(tabSwitchAnimationSpec, easing, liquidGlassEnabled, componentMotionEnabled) {
        if (liquidGlassEnabled && !componentMotionEnabled) snap<Float>() else tween<Float>(
            durationMillis = tabSwitchAnimationSpec.durationMs,
            easing = easing,
        )
    }
    return tabSelectionAnimationSpec
}

/** 详情页手势松手回弹曲线：非玻璃下划线/胶囊模式对齐临界阻尼弹簧。 */
@Composable
internal fun rememberVideoContentTabSwipeSettleAnimationSpec(): androidx.compose.animation.core.AnimationSpec<Float>? {
    val liquidGlassEnabled = LocalAppThemeConfig.current.liquidGlassEnabled
    val playerChromeProfile = rememberAppPlayerChromeProfile()
    return remember(playerChromeProfile.tabPresentation, liquidGlassEnabled) {
        if (liquidGlassEnabled || playerChromeProfile.tabPresentation == AppTopTabPresentation.MOVING_CAPSULE) {
            null
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 438.65f,
            )
        }
    }
}

internal fun resolveVideoContentEffectiveSelectedTabIndex(
    currentPage: Int,
    targetPage: Int,
    isScrollInProgress: Boolean,
    pageCount: Int
): Int {
    if (pageCount <= 0) return 0
    val current = currentPage.takeIf { it in 0 until pageCount } ?: 0
    return if (isScrollInProgress && targetPage in 0 until pageCount) {
        targetPage
    } else {
        current
    }
}

/** Extend the shared material with the visible comment page, never with scroll activity. */
internal fun resolveVideoContentCommentChromeHeightFraction(pagePosition: Float): Float =
    if (pagePosition.isFinite()) pagePosition.coerceIn(0f, 1f) else 0f

/** 简介与评论页之间始终支持横向分页，方向仲裁由共享的纵向优先手势门控处理。 */
internal fun shouldEnableVideoContentHorizontalPagerSwipe(
    currentPage: Int,
    commentPageIndex: Int,
    isPagerScrollInProgress: Boolean,
): Boolean = true

/**
 * 评论列表是否贴顶（仅贴顶时才允许上滑展开分段；浏览中上滑只滚列表）。
 */
internal fun isVideoContentCommentListAtTop(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
): Boolean = firstVisibleItemIndex <= 0 && firstVisibleItemScrollOffset <= 0

internal fun shouldKeepVideoContentTabBarCollapse(
    settingEnabled: Boolean,
    selectedTabIndex: Int,
    commentPageIndex: Int = 1,
): Boolean = settingEnabled && selectedTabIndex == commentPageIndex

/**
 * 跟手折叠进度 0 = 全展开，1 = 全收起。
 * 由 [collapsePx] / [maxCollapsePx] 得到；列表已离开顶部时钳到 1，保证浏览评论时 chrome 收净。
 */
internal fun resolveVideoContentTabBarCollapseProgress(
    collapsePx: Float,
    maxCollapsePx: Float,
    selectedTabIndex: Int,
    listAtTop: Boolean,
    enabled: Boolean = true,
    commentPageIndex: Int = 1,
): Float {
    if (!enabled) return 0f
    if (selectedTabIndex != commentPageIndex) return 0f
    if (maxCollapsePx <= 0f) return 0f
    if (!listAtTop) return 1f
    return (collapsePx / maxCollapsePx).coerceIn(0f, 1f)
}

internal data class VideoContentTabBarCollapseScrollUpdate(
    val nextCollapsePx: Float,
    val consumedY: Float,
)

/**
 * Nested preScroll：评论 Tab 下先折叠/展开分段，再把剩余位移交给列表。
 * - availableY < 0（上滑内容）：先增加 collapse（收起），可随时反向打断
 * - availableY > 0 且列表贴顶：先减少 collapse（展开），可随时反向打断
 */
internal fun reduceVideoContentTabBarCollapseOnPreScroll(
    collapsePx: Float,
    maxCollapsePx: Float,
    availableY: Float,
    listAtTop: Boolean,
    enabled: Boolean,
): VideoContentTabBarCollapseScrollUpdate? {
    if (!enabled || maxCollapsePx <= 0f || availableY == 0f) return null
    val clampedCollapse = collapsePx.coerceIn(0f, maxCollapsePx)
    if (availableY < 0f) {
        val room = maxCollapsePx - clampedCollapse
        if (room <= 0f) return null
        val take = minOf(-availableY, room)
        if (take <= 0f) return null
        return VideoContentTabBarCollapseScrollUpdate(
            nextCollapsePx = clampedCollapse + take,
            consumedY = -take,
        )
    }
    if (!listAtTop || clampedCollapse <= 0f) return null
    val take = minOf(availableY, clampedCollapse)
    if (take <= 0f) return null
    return VideoContentTabBarCollapseScrollUpdate(
        nextCollapsePx = clampedCollapse - take,
        consumedY = take,
    )
}

/**
 * Nested postScroll：列表已贴顶后仍有未消费的上滑余量时，继续展开分段（fling 回顶可跟手展完）。
 */
internal fun reduceVideoContentTabBarCollapseOnPostScroll(
    collapsePx: Float,
    maxCollapsePx: Float,
    availableY: Float,
    listAtTop: Boolean,
    enabled: Boolean,
): VideoContentTabBarCollapseScrollUpdate? {
    if (!enabled || maxCollapsePx <= 0f || availableY <= 0f || !listAtTop) return null
    val clampedCollapse = collapsePx.coerceIn(0f, maxCollapsePx)
    if (clampedCollapse <= 0f) return null
    val take = minOf(availableY, clampedCollapse)
    if (take <= 0f) return null
    return VideoContentTabBarCollapseScrollUpdate(
        nextCollapsePx = clampedCollapse - take,
        consumedY = take,
    )
}

internal fun resolveVideoContentTabBarCollapsePxWhenListLeavesTop(
    collapsePx: Float,
    maxCollapsePx: Float,
    listAtTop: Boolean,
    enabled: Boolean,
    returningToTop: Boolean = false,
): Float {
    if (!enabled || maxCollapsePx <= 0f) return 0f
    if (!listAtTop) return maxCollapsePx
    if (returningToTop) return 0f
    return collapsePx.coerceIn(0f, maxCollapsePx)
}


/**
 * 视频详情内容区域
 * 从 VideoDetailScreen.kt 提取出来，提高代码可维护性
 */
internal class VideoContentData(
    val info: ViewInfo,
    val introListState: LazyListState,
    val commentListState: LazyListState,
    val pagerState: PagerState,
    val relatedVideos: List<RelatedVideo>,
    val replies: List<ReplyItem>,
    val replyCount: Int?,
    val emoteMap: Map<String, String>,
    val followingMids: Set<Long>,
    val videoTags: List<VideoTag>,
    val bgmInfo: BgmInfo? = null,
    val bgmInfoList: List<BgmInfo> = emptyList(),
    val relatedLoadState: VideoPlaybackUiState.RelatedLoadState = VideoPlaybackUiState.RelatedLoadState.READY,
)

internal class VideoContentEngagementState(
    val isLoggedIn: Boolean,
    val isFollowing: Boolean,
    val followStatusKnown: Boolean = false,
    val isFavorited: Boolean,
    val isLiked: Boolean,
    val likeStatusKnown: Boolean = false,
    val isDisliked: Boolean = false,
    val coinCount: Int,
    val currentPageIndex: Int,
    val downloadProgress: Float,
    val isInWatchLater: Boolean,
)

internal class VideoContentCommentState(
    val isRepliesLoading: Boolean,
    val isRepliesRefreshing: Boolean,
    val repliesError: String?,
    val isRepliesEnd: Boolean,
    val voteCard: ReplyVoteCard?,
    val sortMode: CommentSortMode,
    val currentMid: Long,
    val showUpFlag: Boolean,
    val showIdentityDecorations: Boolean,
    val dissolvingIds: Set<Long>,
    val likedComments: Set<Long>,
    val hatedComments: Set<Long>,
    val nextPage: Int,
    val pageControl: com.android.purebilibili.data.model.response.ReplyPageControl? = null,
    val pinnedReplyIds: Set<Long> = emptySet(),
)

internal class VideoContentNoteState(
    val aiSummary: AiSummaryData?,
    val aiSummaryPrompt: com.android.purebilibili.feature.video.viewmodel.AiSummaryPromptState?,
    val videoNoteState: VideoNoteUiState,
)

internal class VideoContentPresentationState(
    val contentBackdrop: ChromeBackdropSource?,
    val sponsorVideoLabel: String,
    val danmakuEnabled: Boolean,
    val transitionEnabled: Boolean,
    val isQuickReturnLimitedForSharedElements: Boolean,
    val sourceRouteForSharedElement: String?,
    val isPlayerCollapsed: Boolean,
    val onlineCount: String,
    val headerSettings: SettingsManager.VideoDetailHeaderSettings,
    val ownerFollowerCount: Int?,
    val ownerVideoCount: Int?,
    val showUpBadge: Boolean,
    val showInteractionActions: Boolean,
    val isVideoPlaying: Boolean,
    val bottomContentPadding: Dp,
    val commentPullToRefreshEnabled: Boolean = true,
    val relatedContentReady: Boolean = true,
    val detailRelatedVisibility: DetailRelatedVisibility = DetailRelatedVisibility.VISIBLE,
)

internal class VideoContentPrimaryActions(
    val onFollowClick: () -> Unit,
    val onFavoriteClick: () -> Unit,
    val onLikeClick: () -> Unit,
    val onDislikeClick: () -> Unit = {},
    val onCoinClick: () -> Unit,
    val onTripleClick: () -> Unit,
    val onPageSelect: (Int) -> Unit,
    val onUpClick: (Long) -> Unit,
    val onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    val onDownloadClick: () -> Unit,
    val onWatchLaterClick: () -> Unit,
    val onShareClick: () -> Unit,
    val onTimestampClick: ((Long) -> Unit)?,
    val onDanmakuSendClick: () -> Unit,
    val onDanmakuToggle: () -> Unit,
    val onFavoriteLongClick: () -> Unit,
    val onBgmClick: (BgmInfo) -> Unit,
)

internal class VideoContentCommentActions(
    val onSortModeChange: (CommentSortMode) -> Unit,
    val onSubReplyClick: (ReplyItem, Long) -> Unit,
    val onCommentReplyClick: (ReplyItem) -> Unit,
    val onLoadMoreReplies: () -> Unit,
    val onRefreshReplies: () -> Unit,
    val onDeleteComment: (Long) -> Unit,
    val onDissolveStart: (Long) -> Unit,
    val onCommentLike: (Long) -> Unit,
    val onCommentHate: (Long) -> Unit,
    val onCommentUrlClick: (String) -> Unit,
    val onDescriptionUrlClick: ((String) -> Unit)?,
    val onSearchKeywordClick: (String) -> Unit,
    val onReportComment: (Long, Int) -> Unit,
    val onToggleTopComment: (ReplyItem) -> Unit,
    val onCheckCommentFraud: (ReplyItem) -> Unit,
)

internal class VideoContentNoteActions(
    val onRetryAiSummary: () -> Unit,
    val onCreateNoteDraftFromAiSummary: () -> Unit,
    val onUndoLastVideoNoteAppend: () -> Unit = {},
    val onCaptureVideoCompanionSnapshot: () -> com.android.purebilibili.feature.video.companion.VideoCompanionPlaybackSnapshot? = { null },
    val onCaptureVideoCompanionFrame: suspend () -> com.android.purebilibili.core.ai.AiImageAttachment? = { null },
    val onHasActiveCompanionPlayer: () -> Boolean = { false },
    val onAppendCompanionBlocksToDraft: (List<com.android.purebilibili.feature.video.note.VideoNoteBlock>, Long) -> Boolean = { _, _ -> false },
    val onOpenVideoNoteEditor: () -> Unit,
    val onCloseVideoNoteEditor: () -> Unit,
    val onVideoNoteDocumentChange: (VideoNoteEditorDocument) -> Unit,
    val onInsertVideoNoteTimestamp: () -> com.android.purebilibili.feature.video.note.VideoNoteBlock.Timestamp?,
    val onVideoNoteTimestampClick: (Long) -> Unit,
    val onSaveVideoNote: (VideoNoteEditorDocument) -> Unit,
    val onDeleteVideoNote: () -> Unit,
    val onRetryVideoNote: () -> Unit,
    val onLoadMorePublicVideoNotes: () -> Unit,
    val onPublicVideoNoteClick: (Long, String) -> Unit,
)

internal class VideoContentUiActions(
    val onSelectedTabChange: (Int) -> Unit,
    val onCommentScrollStateChange: (Int, Int) -> Unit,
)

// 渐进顶栏在预测返回中保留采样，正文独立更新，屏幕和顶栏复用同一层绘制指令。
internal fun Modifier.videoContentBackdrop(source: ChromeBackdropSource?): Modifier =
    if (source == null) this else then(source.modifier).graphicsLayer()

@Composable
internal fun VideoContentSection(
    data: VideoContentData,
    engagementState: VideoContentEngagementState,
    commentState: VideoContentCommentState,
    noteState: VideoContentNoteState,
    presentationState: VideoContentPresentationState,
    primaryActions: VideoContentPrimaryActions,
    commentActions: VideoContentCommentActions,
    noteActions: VideoContentNoteActions,
    uiActions: VideoContentUiActions,
    // 手机正文传原始句柄，将分页/点赞读取限制在评论页；未接入的双栏入口沿用参数。
    commentUpdates: State<com.android.purebilibili.feature.video.viewmodel.CommentUiState>? = null,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val info = data.info
    val introListState = data.introListState
    val commentListState = data.commentListState
    val pagerState = data.pagerState
    val contentPagerInteractions = remember(pagerState) { MutableInteractionSource() }
    val pagerDragHeld by contentPagerInteractions.collectIsDraggedAsState()
    val relatedVideos = data.relatedVideos
    val replies = data.replies
    val displayReplyCount = data.replyCount
    val replyCount = displayReplyCount ?: 0
    val emoteMap = data.emoteMap
    val followingMids = data.followingMids
    val videoTags = data.videoTags
    val isLoggedIn = engagementState.isLoggedIn
    val isFollowing = engagementState.isFollowing
    val followStatusKnown = engagementState.followStatusKnown
    val isFavorited = engagementState.isFavorited
    val isLiked = engagementState.isLiked
    val likeStatusKnown = engagementState.likeStatusKnown
    val isDisliked = engagementState.isDisliked
    val coinCount = engagementState.coinCount
    val currentPageIndex = engagementState.currentPageIndex
    val downloadProgress = engagementState.downloadProgress
    val isInWatchLater = engagementState.isInWatchLater
    val isRepliesLoading = commentState.isRepliesLoading
    val isRepliesRefreshing = commentState.isRepliesRefreshing
    val repliesError = commentState.repliesError
    val isRepliesEnd = commentState.isRepliesEnd
    val voteCard = commentState.voteCard
    val sortMode = commentState.sortMode
    val currentMid = commentState.currentMid
    val showUpFlag = commentState.showUpFlag
    val showIdentityDecorations = commentState.showIdentityDecorations
    val dissolvingIds = commentState.dissolvingIds
    val likedComments = commentState.likedComments
    val hatedComments = commentState.hatedComments
    val aiSummary = noteState.aiSummary
    val aiSummaryPrompt = noteState.aiSummaryPrompt
    val videoNoteState = noteState.videoNoteState
    val danmakuEnabled = presentationState.danmakuEnabled
    val transitionEnabled = presentationState.transitionEnabled
    val isQuickReturnLimitedForSharedElements = presentationState.isQuickReturnLimitedForSharedElements
    val sourceRouteForSharedElement = presentationState.sourceRouteForSharedElement
    val isPlayerCollapsed = presentationState.isPlayerCollapsed
    val commentPullToRefreshEnabled = presentationState.commentPullToRefreshEnabled
    val sponsorVideoLabel = presentationState.sponsorVideoLabel
    val onlineCount = presentationState.onlineCount
    val ownerFollowerCount = presentationState.ownerFollowerCount
    val ownerVideoCount = presentationState.ownerVideoCount
    val showUpBadge = presentationState.showUpBadge
    val showInteractionActions = presentationState.showInteractionActions
    val isVideoPlaying = presentationState.isVideoPlaying
    val bottomContentPadding = presentationState.bottomContentPadding
    val onFollowClick = primaryActions.onFollowClick
    val onFavoriteClick = primaryActions.onFavoriteClick
    val onLikeClick = primaryActions.onLikeClick
    val onDislikeClick = primaryActions.onDislikeClick
    val onCoinClick = primaryActions.onCoinClick
    val onTripleClick = primaryActions.onTripleClick
    val onPageSelect = primaryActions.onPageSelect
    val onUpClick = primaryActions.onUpClick
    val onRelatedVideoClick = primaryActions.onRelatedVideoClick
    val onDownloadClick = primaryActions.onDownloadClick
    val onWatchLaterClick = primaryActions.onWatchLaterClick
    val onShareClick = primaryActions.onShareClick
    val onTimestampClick = primaryActions.onTimestampClick
    val onDanmakuSendClick = primaryActions.onDanmakuSendClick
    val onDanmakuToggle = primaryActions.onDanmakuToggle
    val onFavoriteLongClick = primaryActions.onFavoriteLongClick
    val onBgmClick = primaryActions.onBgmClick
    val onSortModeChange = commentActions.onSortModeChange
    val onSubReplyClick = commentActions.onSubReplyClick
    val onCommentReplyClick = commentActions.onCommentReplyClick
    val onLoadMoreReplies = commentActions.onLoadMoreReplies
    val onRefreshReplies = commentActions.onRefreshReplies
    val onDeleteComment = commentActions.onDeleteComment
    val onDissolveStart = commentActions.onDissolveStart
    val onCommentLike = commentActions.onCommentLike
    val onCommentHate = commentActions.onCommentHate
    val onCommentUrlClick = commentActions.onCommentUrlClick
    val onDescriptionUrlClick = commentActions.onDescriptionUrlClick
    val onSearchKeywordClick = commentActions.onSearchKeywordClick
    val onReportComment = commentActions.onReportComment
    val onToggleTopComment = commentActions.onToggleTopComment
    val onCheckCommentFraud = commentActions.onCheckCommentFraud
    val onRetryAiSummary = noteActions.onRetryAiSummary
    val onCreateNoteDraftFromAiSummary = noteActions.onCreateNoteDraftFromAiSummary
    val onUndoLastVideoNoteAppend = noteActions.onUndoLastVideoNoteAppend
    val onOpenVideoNoteEditor = noteActions.onOpenVideoNoteEditor
    val onCloseVideoNoteEditor = noteActions.onCloseVideoNoteEditor
    val onVideoNoteDocumentChange = noteActions.onVideoNoteDocumentChange
    val onInsertVideoNoteTimestamp = noteActions.onInsertVideoNoteTimestamp
    val onVideoNoteTimestampClick = noteActions.onVideoNoteTimestampClick
    val onSaveVideoNote = noteActions.onSaveVideoNote
    val onDeleteVideoNote = noteActions.onDeleteVideoNote
    val onRetryVideoNote = noteActions.onRetryVideoNote
    val onLoadMorePublicVideoNotes = noteActions.onLoadMorePublicVideoNotes
    val onPublicVideoNoteClick = noteActions.onPublicVideoNoteClick
    val onSelectedTabChange = uiActions.onSelectedTabChange
    val onCommentScrollStateChange = uiActions.onCommentScrollStateChange
    val context = LocalContext.current
    val themeConfig = LocalAppThemeConfig.current
    val liquidGlassEnabled = themeConfig.liquidGlassEnabled
    val progressiveCommentHeaderEnabled = liquidGlassEnabled && themeConfig.progressiveTopBlurEnabled &&
        !themeConfig.headerBlurEnabled
    val solidProgressiveCommentHeaderEnabled = liquidGlassEnabled && themeConfig.progressiveTopFadeEnabled &&
        !themeConfig.headerBlurEnabled
    val immersiveVideoContentChromeEnabled = progressiveCommentHeaderEnabled ||
        solidProgressiveCommentHeaderEnabled
    val showFloatingCommentHeader = liquidGlassEnabled || immersiveVideoContentChromeEnabled
    val showVideoDetailCommentCount = presentationState.headerSettings.showCommentCount
    val introTabLabel = stringResource(R.string.w10v_intro)
    val commentTabLabel = stringResource(R.string.w10v_comments)
    val commentCountPattern = stringResource(R.string.w10v_comments_count_fmt, "8888")
    val tabMeasurementLabels = remember(
        showVideoDetailCommentCount, introTabLabel, commentTabLabel, commentCountPattern,
    ) {
        // Reserve the common plain/abbreviated count width before the live count is published.
        listOf(introTabLabel, if (showVideoDetailCommentCount) commentCountPattern else commentTabLabel)
    }
    val tabs = remember(displayReplyCount, showVideoDetailCommentCount, context) {
        listOf(
            context.getString(R.string.w10v_intro),
            if (showVideoDetailCommentCount && displayReplyCount != null) {
                context.getString(R.string.w10v_comments_count_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, replyCount.coerceAtLeast(0).toLong()))
            } else {
                context.getString(R.string.w10v_comments)
            },
        )
    }
    val scope = rememberCoroutineScope()
    var showCommentSearchSheet by remember { mutableStateOf(false) }
    TrackJankStateFlag(
        stateName = "video_detail:tab_swipe",
        isActive = pagerState.isScrollInProgress
    )
    TrackScrollJank(
        scrollableState = introListState,
        stateName = "video_detail:intro_scroll"
    )
    TrackScrollJank(
        scrollableState = commentListState,
        stateName = "video_detail:comment_scroll"
    )
    val isIntroListScrolling by remember(introListState) {
        derivedStateOf { introListState.isScrollInProgress }
    }
    val isCommentListScrolling by remember(commentListState) {
        derivedStateOf { commentListState.isScrollInProgress }
    }
    val videoDetailMotionBudget by remember(pagerState, introListState, commentListState) {
        derivedStateOf {
            resolveVideoDetailMotionBudget(
                isTabSwitching = pagerState.isScrollInProgress,
                isContentScrolling = isIntroListScrolling || isCommentListScrolling
            )
        }
    }
    val animateVideoDetailLayout = shouldAnimateVideoDetailLayout(videoDetailMotionBudget)
    val lightweightCommentRendering by remember(pagerState, isVideoPlaying, commentListState) {
        derivedStateOf {
            shouldUseLightweightCommentRendering(
                selectedTabIndex = pagerState.currentPage,
                isVideoPlaying = isVideoPlaying,
                isCommentListScrolling = isCommentListScrolling
            )
        }
    }

    // 评论图片预览状态
    var showImagePreview by remember { mutableStateOf(false) }
    var previewImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var previewInitialIndex by remember { mutableIntStateOf(0) }
    var sourceRect by remember { mutableStateOf<ImagePreviewSourceAnchor?>(null) }
    var previewTextContent by remember { mutableStateOf<ImagePreviewTextContent?>(null) }

    // 合集展开状态
    var showCollectionSheet by remember(info.bvid) { mutableStateOf(false) }
    var showPartsPanel by remember(info.bvid) { mutableStateOf(false) }
    var showAiSummarySheet by remember { mutableStateOf(false) }
    val companionHost = com.android.purebilibili.feature.video.companion.rememberVideoCompanionHostHandle(
        bvid = info.bvid,
        cid = info.cid,
        videoNoteState = videoNoteState,
        captureSnapshot = noteActions.onCaptureVideoCompanionSnapshot,
        hasActivePlayer = noteActions.onHasActiveCompanionPlayer,
        seekToPositionMs = { targetMs -> onVideoNoteTimestampClick(targetMs) },
        appendBlocksToDraft = noteActions.onAppendCompanionBlocksToDraft,
        captureFrame = noteActions.onCaptureVideoCompanionFrame,
    )
    var showNoteListSheet by remember { mutableStateOf(false) }
    var confirmDeleteNote by remember { mutableStateOf(false) }
    val onShareVideoNote: (VideoNoteEditorDocument, Boolean) -> Unit = { document, isDraft ->
        ShareUtils.shareText(
            context = context,
            subject = document.title.ifBlank { info.title },
            text = buildVideoNoteShareText(
                videoTitle = info.title,
                bvid = info.bvid,
                document = document,
                isDraft = isDraft
            ),
            chooserTitle = lfmtContext.getString(R.string.w10v_share_video_note)
        )
    }
    val tabSelectionAnimationSpec = rememberVideoContentTabSelectionAnimationSpec()
    val tabSwipeSettleAnimationSpec = rememberVideoContentTabSwipeSettleAnimationSpec()
    val latestOnSelectedTabChange by rememberUpdatedState(onSelectedTabChange)
    var lastTabTapIndex by remember { mutableIntStateOf(-1) }
    var lastTabTapAtMs by remember { mutableLongStateOf(0L) }

    // 排序/搜索栏随滚动收起时，记录实际折叠的高度。
    val commentHeaderCollapseState = remember(commentListState) { mutableFloatStateOf(0f) }
    var commentHeaderCollapsePx by commentHeaderCollapseState

    val onTabSelected: (Int) -> Unit = { index ->
        val nowMs = android.os.SystemClock.uptimeMillis()
        val isDoubleTap = isVideoContentTabDoubleTap(
            selectedTabIndex = pagerState.currentPage,
            tappedTabIndex = index,
            lastTappedTabIndex = lastTabTapIndex,
            lastTapAtMs = lastTabTapAtMs,
            nowMs = nowMs,
        )
        if (isDoubleTap) {
            lastTabTapIndex = -1
            lastTabTapAtMs = 0L
            scope.launch {
                if (index == 0) {
                    introListState.animateScrollToTop()
                } else {
                    commentListState.animateScrollToTop()
                }
                commentHeaderCollapsePx = 0f
            }
        } else {
            lastTabTapIndex = index
            lastTabTapAtMs = nowMs
            if (index != pagerState.currentPage) {
                scope.launch {
                    // Continue from the live page offset when a tap interrupts a swipe or another
                    // tap. The helper takes over the scroll mutation without resetting the offset.
                    // Native and glass retain their own timing and fling behavior above.
                    animatePagerSelection(
                        pagerState = pagerState,
                        targetPage = index,
                        animationSpec = tabSelectionAnimationSpec,
                    )
                }
            }
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.layoutInfo.pageSize }
            .distinctUntilChanged()
            .collect { pageSize ->
                if (pageSize > 0 && !pagerState.isScrollInProgress) {
                    snapPagerToSettledPageIfMisaligned(pagerState)
                }
            }
    }
    LaunchedEffect(pagerState, tabs.size) {
        snapshotFlow {
            resolveVideoContentEffectiveSelectedTabIndex(
                currentPage = pagerState.currentPage,
                targetPage = pagerState.targetPage,
                isScrollInProgress = pagerState.isScrollInProgress,
                pageCount = tabs.size
            )
        }
            .distinctUntilChanged()
            .collect { effectiveTabIndex ->
                latestOnSelectedTabChange(effectiveTabIndex)
            }
    }
    LaunchedEffect(commentListState) {
        snapshotFlow { commentListState.firstVisibleItemIndex to commentListState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { state: Pair<Int, Int> ->
                onCommentScrollStateChange(state.first, state.second)
            }
    }

    val density = LocalDensity.current
    val chromeMeasurements = remember { VideoContentChromeMeasurements() }
    val commentHeaderHeightProvider = remember(chromeMeasurements) {
        { chromeMeasurements.commentHeightPx.toFloat() }
    }
    val commentListAtTop by remember(commentListState) {
        derivedStateOf {
            isVideoContentCommentListAtTop(
                firstVisibleItemIndex = commentListState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = commentListState.firstVisibleItemScrollOffset,
            )
        }
    }
    val showCommentBackToTop by remember(commentListState) {
        derivedStateOf {
            shouldShowVideoCommentBackToTop(
                firstVisibleItemIndex = commentListState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = commentListState.firstVisibleItemScrollOffset,
            )
        }
    }
    val showIntroBackToTop by remember(introListState) {
        derivedStateOf {
            shouldShowVideoCommentBackToTop(
                firstVisibleItemIndex = introListState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = introListState.firstVisibleItemScrollOffset,
            )
        }
    }
    val backToTopButtonEnabled = rememberBackToTopButtonEnabled()
    val tabBarScrollHideEnabled = presentationState.headerSettings.hideChromeOnScroll
    val commentHeaderCollapseEnabled by remember(pagerState, showFloatingCommentHeader, tabBarScrollHideEnabled) {
        derivedStateOf {
            shouldKeepVideoContentTabBarCollapse(
                settingEnabled = showFloatingCommentHeader && tabBarScrollHideEnabled,
                selectedTabIndex = pagerState.currentPage,
            )
        }
    }
    val headerScrollModifier = if (liquidGlassEnabled) {
        Modifier.nestedScroll(
            rememberVideoCommentHeaderScrollConnection(
                listState = commentListState,
                collapsePx = commentHeaderCollapseState,
                maxCollapsePx = commentHeaderHeightProvider,
                enabled = commentHeaderCollapseEnabled,
                pagerScrolling = { pagerState.isScrollInProgress },
                collapseOnListScroll = true,
            )
        )
    } else Modifier
    val commentHeaderCollapseProgress = {
        val selectedTabIndex = pagerState.currentPage
        when {
            !liquidGlassEnabled -> 0f
            tabBarScrollHideEnabled -> resolveVideoContentTabBarCollapseProgress(
                collapsePx = commentHeaderCollapsePx,
                maxCollapsePx = commentHeaderHeightProvider(),
                selectedTabIndex = selectedTabIndex,
                listAtTop = commentListAtTop,
            )
            selectedTabIndex == 1 -> commentListState.commentTitleScrollProgress(commentHeaderHeightProvider())
            else -> 0f
        }
    }
    // 标签栏始终按完整测量高度占位，不再消费折叠位移。
    val tabBarVisibleHeightPx = { chromeMeasurements.tabHeightPx.toFloat() }
    // 原生标题行沿列表顶部留白移动，标签和列表的占位高度始终不变。
    val commentHeaderVisibleHeightPx = remember(
        chromeMeasurements, commentListState, tabBarScrollHideEnabled, liquidGlassEnabled, commentHeaderCollapseState,
    ) {
        derivedStateOf {
            val fullHeight = chromeMeasurements.commentHeightPx
            when {
                !tabBarScrollHideEnabled -> fullHeight
                liquidGlassEnabled -> (fullHeight - commentHeaderCollapseState.floatValue).roundToInt().coerceAtLeast(0)
                else -> visibleCommentHeaderHeightPx(
                    fullHeight, commentListState.firstVisibleItemIndex, commentListState.firstVisibleItemScrollOffset,
                )
            }
        }
    }
    val pageContentPadding = remember(density, bottomContentPadding, immersiveVideoContentChromeEnabled, commentListState) {
        videoContentPadding(
            topPx = { if (immersiveVideoContentChromeEnabled) tabBarVisibleHeightPx() else 0f },
            bottom = bottomContentPadding,
            density = density,
        )
    }
    val officialProgressiveTopBlurActive =
        com.android.purebilibili.feature.home.components.isOfficialProgressiveBlurSupported() &&
            com.android.purebilibili.core.ui.blur.LocalProgressiveBlurRenderer.current ==
            com.android.purebilibili.core.store.home.ProgressiveBlurRenderer.ANDROID
    val videoContentBackdropSource = presentationState.contentBackdrop
    val videoContentMiuixBackdrop = if (liquidGlassEnabled) videoContentBackdropSource?.backdrop else null
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(headerScrollModifier)
    ) {
        VideoContentChromeLayout(
            measurements = chromeMeasurements,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .videoContentBackdrop(videoContentBackdropSource)
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(MaterialTheme.colorScheme.surface)
                )

                HorizontalPager(
                    state = pagerState,
                    // 评论数据可提前获取。屏外评论行等翻页露出后再布局，避免与入场争用主线程。
                    beyondViewportPageCount = 0,
                    userScrollEnabled = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalPriorityHorizontalPagerSwipe(
                            state = pagerState,
                            dragInteractionSource = contentPagerInteractions,
                            settleAnimationSpec = tabSwipeSettleAnimationSpec,
                        )
                        .then(
                            if (immersiveVideoContentChromeEnabled) {
                                Modifier
                            } else {
                                Modifier.videoContentTopPadding(tabBarVisibleHeightPx)
                            }
                        )

                ) { page ->
                    when (page) {
                        0 -> VideoIntroTab(
                            listState = introListState,
                            modifier = Modifier,
                            info = info,
                            relatedVideos = relatedVideos,
                            relatedLoadState = data.relatedLoadState,
                            relatedContentReady = presentationState.relatedContentReady,
                            detailRelatedVisibility = presentationState.detailRelatedVisibility,
                            currentPageIndex = currentPageIndex,
                            followingMids = followingMids,
                            videoTags = videoTags,
                            bgmInfo = data.bgmInfo,
                            bgmInfoList = data.bgmInfoList,
                            isFollowing = isFollowing,
                            followStatusKnown = followStatusKnown,
                            isFavorited = isFavorited,
                            isLiked = isLiked,
                            likeStatusKnown = likeStatusKnown,
                            isDisliked = isDisliked,
                            coinCount = coinCount,
                            downloadProgress = downloadProgress,
                            isInWatchLater = isInWatchLater,
                            isLoggedIn = isLoggedIn,
                            isVideoPlaying = isVideoPlaying,
                            onFollowClick = onFollowClick,
                            onFavoriteClick = onFavoriteClick,
                            onLikeClick = onLikeClick,
                            onDislikeClick = onDislikeClick,
                            onCoinClick = onCoinClick,
                            onTripleClick = onTripleClick,
                            onCommentClick = { onTabSelected(1) },
                            onPageSelect = onPageSelect,
                            onUpClick = onUpClick,
                            onRelatedVideoClick = onRelatedVideoClick,
                            onOpenCollectionSheet = { showCollectionSheet = true },
                            onOpenPartsPanel = { showPartsPanel = true },
                            onDownloadClick = onDownloadClick,
                            onWatchLaterClick = onWatchLaterClick,
                            onShareClick = onShareClick,
                            contentPadding = pageContentPadding,
                            transitionEnabled = transitionEnabled,
                            isQuickReturnLimitedForSharedElements = isQuickReturnLimitedForSharedElements,
                            sourceRouteForSharedElement = sourceRouteForSharedElement,
                            ownerFollowerCount = ownerFollowerCount,
                            ownerVideoCount = ownerVideoCount,
                            showUpBadge = showUpBadge,
                            onFavoriteLongClick = onFavoriteLongClick,
                            sponsorVideoLabel = sponsorVideoLabel,
                            aiSummary = aiSummary,
                            aiSummaryPrompt = aiSummaryPrompt,
                            onShowAiSummarySheet = { showAiSummarySheet = true },
                            showAiCompanion = companionHost.enabled,
                            onShowAiCompanionSheet = companionHost.openCompanion,
                            aiCompanionTriggerModifier = companionHost.triggerModifier,
                            onShowNoteListSheet = { showNoteListSheet = true },
                            onlineCount = onlineCount,
                            headerSettings = presentationState.headerSettings,
                            onTimestampClick = onTimestampClick,
                            onBgmClick = onBgmClick,
                            onDescriptionUrlClick = onDescriptionUrlClick,
                            onSearchKeywordClick = onSearchKeywordClick,
                            showInteractionActions = showInteractionActions,
                            animateVideoDetailLayout = animateVideoDetailLayout
                        )
                        1 -> VideoDetailCommentUpdates(commentUpdates) { pageComments ->
                            VideoCommentTab(
                                listState = commentListState,
                                modifier = Modifier,
                                bvid = info.bvid,
                                upMid = info.owner.mid,
                                maxTimestampMs = info.pages.firstOrNull { it.cid == info.cid }?.duration?.times(1000L)
                                    ?: info.pages.firstOrNull()?.duration?.times(1000L),
                                replies = pageComments?.replies ?: replies,
                                replyCount = replyCount,
                                emoteMap = emoteMap,
                                isRepliesLoading = pageComments?.isRepliesLoading ?: isRepliesLoading,
                                isRepliesRefreshing = pageComments?.isRepliesRefreshing ?: isRepliesRefreshing,
                                repliesError = if (pageComments != null) pageComments.repliesError else repliesError,
                                isRepliesEnd = pageComments?.isRepliesEnd ?: isRepliesEnd,
                                paginationPage = pageComments?.nextPage ?: commentState.nextPage,
                                pageControl = pageComments?.pageControl ?: commentState.pageControl,
                                pinnedReplyIds = pageComments?.pinnedReplyIds ?: commentState.pinnedReplyIds,
                                voteCard = if (pageComments != null) pageComments.voteCard else voteCard,
                                onUpClick = onUpClick,
                                onSubReplyClick = onSubReplyClick,
                                onCommentReplyClick = onCommentReplyClick,
                                onLoadMoreReplies = onLoadMoreReplies,
                                onRefreshReplies = onRefreshReplies,
                                pullToRefreshEnabled = commentPullToRefreshEnabled,
                                pullToRefreshFromTopOnly = true,
                                onImagePreview = { images, index, rect, textContent ->
                                    previewImages = images
                                    previewInitialIndex = index
                                    sourceRect = rect
                                    previewTextContent = textContent
                                    showImagePreview = true
                                },
                                onTimestampClick = onTimestampClick,
                                showUpFlag = pageComments?.showUpFlag ?: showUpFlag,
                                contentPadding = pageContentPadding,
                                currentMid = pageComments?.currentMid ?: currentMid,
                                dissolvingIds = pageComments?.dissolvingIds ?: dissolvingIds,
                                onDeleteComment = onDeleteComment,
                                onDissolveStart = onDissolveStart,
                                onCommentLike = onCommentLike,
                                onCommentHate = onCommentHate,
                                likedComments = pageComments?.likedComments ?: likedComments,
                                hatedComments = pageComments?.hatedComments ?: hatedComments,
                                onCommentUrlClick = onCommentUrlClick,
                                onReportComment = onReportComment,
                                onToggleTopComment = onToggleTopComment,
                                onCheckCommentFraud = onCheckCommentFraud,
                                showIdentityDecorations = showIdentityDecorations,
                                lightweightCommentRendering = lightweightCommentRendering,
                                sortMode = sortMode,
                                onSortModeChange = onSortModeChange,
                                showNativeSortHeader = !liquidGlassEnabled,
                                showSortControlInHeader = true,
                                // 详情页评论标题在玻璃开/关时统一使用紧凑字阶；仅影响这一处调用。
                                compactSortHeader = true,
                                // Glass title and sort share the sibling overlay. Keep its space as list
                                // padding so hiding chrome cannot resize the list or move its anchors.
                                showHeader = !showFloatingCommentHeader,
                                floatingHeaderContentPaddingPx = if (showFloatingCommentHeader) {
                                    commentHeaderHeightProvider
                                } else null,
                                onSearchClick = { showCommentSearchSheet = true },
                            )
                        }
                    }
                }
            }

            if (immersiveVideoContentChromeEnabled && videoContentBackdropSource != null) {
                VideoContentProgressiveBackground(
                    modifier = Modifier.fillMaxWidth().videoContentHeight {
                        val fraction = resolveVideoContentCommentChromeHeightFraction(
                            pagerState.currentPage + pagerState.currentPageOffsetFraction,
                        )
                        tabBarVisibleHeightPx() + commentHeaderVisibleHeightPx.value * fraction
                    },
                    backdrop = videoContentBackdropSource.backdrop,
                    glass = liquidGlassEnabled,
                    blur = progressiveCommentHeaderEnabled,
                    fade = solidProgressiveCommentHeaderEnabled,
                    sourceReady = officialProgressiveTopBlurActive || videoContentBackdropSource.canDrawTopChrome,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .layoutId(VideoContentChromeSlot.Tabs),
                contentAlignment = Alignment.TopStart,
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.android.purebilibili.core.ui.LocalProgressiveTopChromeActive provides immersiveVideoContentChromeEnabled,
                ) {
                    VideoContentTabBar(
                    tabs = tabs,
                    minRowHeight = phoneVideoDetailTabBarMinHeight,
                    // 玻璃外壳对齐 UP 头像：MD3 为 16dp，Miuix 为 12dp；原生保留默认布局。
                    liquidGlassAlignShellStart = true,
                    progressiveBackground = immersiveVideoContentChromeEnabled,
                    liquidGlassTabsOffsetX = if (LocalAppUiStyle.current == AppUiStyle.MIUIX) (-4).dp else 0.dp,
                    measurementLabels = tabMeasurementLabels,
                    replyCount = replyCount,
                    selectedTabIndex = pagerState.currentPage,
                    onTabSelected = onTabSelected,
                    sortMode = sortMode,
                    onSortModeChange = onSortModeChange,
                    onDanmakuSendClick = onDanmakuSendClick,
                    danmakuEnabled = danmakuEnabled,
                    onDanmakuToggle = onDanmakuToggle,
                    tabSwipeModifier = Modifier.verticalPriorityHorizontalPagerSwipe(
                        state = pagerState,
                        enabled = shouldEnableVideoContentHorizontalPagerSwipe(
                            currentPage = pagerState.currentPage,
                            commentPageIndex = 1,
                            isPagerScrollInProgress = pagerState.isScrollInProgress,
                        ),
                        forceVerticalPriority = liquidGlassEnabled,
                        dragInteractionSource = contentPagerInteractions,
                        settleAnimationSpec = tabSwipeSettleAnimationSpec,
                        exposePageActions = false,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(unbounded = true),
                    isPlayerCollapsed = isPlayerCollapsed,
                    miuixBackdrop = videoContentMiuixBackdrop,
                    indicatorPositionProvider = {
                        pagerState.tabIndicatorPosition
                    },
                    isScrollInProgressProvider = { pagerState.isScrollInProgress },
                    isPagerDraggingProvider = { pagerDragHeld },
                    pagerTargetPositionProvider = { pagerState.targetPage.toFloat() },
                    )
                }
            }

            // Keep the glass dock outside the backdrop capture subtree to avoid recursive RenderNode
            // sampling, while translating it with the comment page's actual pager position.
            if (showFloatingCommentHeader) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .layoutId(VideoContentChromeSlot.CommentHeader)
                        // 排序/搜索行由开关决定是否随折叠收起；关闭开关时整行保留，
                        // 仅标题文字按折叠进度隐藏。
                        .graphicsLayer {
                            clip = tabBarScrollHideEnabled && commentHeaderVisibleHeightPx.value < chromeMeasurements.commentHeightPx
                            translationX = pagerState.getOffsetDistanceInPages(1) * size.width
                        }
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            chromeMeasurements.commentHeightPx = placeable.height
                            val visibleHeight = commentHeaderVisibleHeightPx.value
                            val y = if (liquidGlassEnabled) 0 else visibleHeight - placeable.height
                            layout(placeable.width, visibleHeight) {
                                placeable.placeRelative(0, y)
                            }
                        },
                ) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.android.purebilibili.core.ui.LocalProgressiveTopChromeActive provides immersiveVideoContentChromeEnabled,
                    ) {
                        VideoCommentFloatingHeader(
                            count = replyCount,
                            sortMode = sortMode,
                            onSortModeChange = onSortModeChange,
                            onSearchClick = { showCommentSearchSheet = true },
                            backdrop = videoContentMiuixBackdrop,
                            liquidGlassEnabled = liquidGlassEnabled,
                            compactTitleTypography = true,
                            titleCollapseProgress = commentHeaderCollapseProgress,
                            modifier = Modifier
                                // 子项按自然高度测量、折叠容器只做高度裁剪：否则收起时
                                // 测量高度被同步压小，形成回环后回顶也无法恢复。
                                .wrapContentHeight(unbounded = true),
                        )
                    }
                }
            }
        }

        val isBackToTopVisible = backToTopButtonEnabled && when (pagerState.currentPage) {
            0 -> showIntroBackToTop
            1 -> showCommentBackToTop
            else -> false
        }
        AppLiquidGlassBackToTopButton(
            visible = isBackToTopVisible,
            statusBarCanScroll = {
                !pagerState.isScrollInProgress && !showImagePreview && !showCommentSearchSheet &&
                    !showCollectionSheet && !showPartsPanel && !showAiSummarySheet && !showNoteListSheet &&
                    when (pagerState.currentPage) {
                        0 -> introListState.canScrollBackward
                        1 -> commentListState.canScrollBackward
                        else -> false
                    }
            },
            onClick = {
                scope.launch {
                    if (pagerState.currentPage == 0) {
                        introListState.animateScrollToTop()
                    } else {
                        commentListState.animateScrollToTop()
                    }
                    commentHeaderCollapsePx = 0f
                }
            },
            backdrop = videoContentMiuixBackdrop,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 20.dp,
                    bottom = bottomContentPadding + 12.dp,
                ),
        )

        // Inline 弹幕设置不是 Dialog，必须在详情内容之后绘制，避免被列表盖住。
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

        info.ugc_season?.let { season ->
            if (showCollectionSheet) {
                CollectionSheet(
                    ugcSeason = season,
                    currentVideoInfo = info,
                    currentBvid = info.bvid,
                    currentCid = info.cid,
                    inlinePanel = true,
                    onDismiss = { showCollectionSheet = false },
                    onEpisodeClick = { episode, forward ->
                        showCollectionSheet = false
                        onRelatedVideoClick(
                            episode.bvid,
                            buildVideoNavigationOptions(
                                targetCid = episode.cid,
                                forward = forward,
                            )
                        )
                    }
                )
            }
        }

        if (showPartsPanel && info.pages.size > 1) {
            com.android.purebilibili.feature.video.ui.components.PlayerEpisodeMenu(
                pages = info.pages,
                currentPageIndex = currentPageIndex,
                cover = info.pic,
                inlinePanel = true,
                onDismiss = { showPartsPanel = false },
                onPageSelect = onPageSelect,
            )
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
            },
            inlinePanel = true,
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
                confirmDeleteNote = true
            },
            onShareClick = { document -> onShareVideoNote(document, false) },
            onPublicNoteClick = onPublicVideoNoteClick,
            onAuthorClick = { mid ->
                if (mid > 0L) onDescriptionUrlClick?.invoke("https://space.bilibili.com/$mid")
            },
            onLoadMore = onLoadMorePublicVideoNotes,
            onOfficialEditorClick = {
                showNoteListSheet = false
                onDescriptionUrlClick?.invoke(
                    "https://www.bilibili.com/h5/note-app?oid=${info.aid}&pagefrom=ugcvideo"
                )
            }
        )

        VideoNoteEditorSheet(
            noteState = videoNoteState,
            onDismiss = onCloseVideoNoteEditor,
            onDocumentChange = onVideoNoteDocumentChange,
            currentTimestampProvider = onInsertVideoNoteTimestamp,
            onTimestampClick = onVideoNoteTimestampClick,
            onShare = { document -> onShareVideoNote(document, videoNoteState.editorFromAiSummary) },
            onSave = onSaveVideoNote,
            onUndoLastAppend = onUndoLastVideoNoteAppend,
            onRefreshNote = onRetryVideoNote,
        )

        VideoNoteDeleteConfirmDialog(
            visible = confirmDeleteNote,
            deleting = videoNoteState.deleting,
            onConfirm = {
                confirmDeleteNote = false
                onDeleteVideoNote()
            },
            onDismiss = { confirmDeleteNote = false }
        )

        if (showCommentSearchSheet) {
            CommentSearchSheet(
                replies = commentUpdates?.value?.replies ?: replies,
                upMid = info.owner.mid,
                onCommentClick = { reply ->
                    onCommentReplyClick(reply)
                },
                onSubReplyClick = onSubReplyClick,
                onDismiss = { showCommentSearchSheet = false },
                miuixBackdrop = videoContentMiuixBackdrop,
            )
        }
    }
}

// ... VideoIntroTab signature ...
@Composable
private fun VideoIntroTab(
    listState: LazyListState,
    modifier: Modifier,
    info: ViewInfo,
    relatedVideos: List<RelatedVideo>,
    relatedLoadState: VideoPlaybackUiState.RelatedLoadState,
    relatedContentReady: Boolean = true,
    detailRelatedVisibility: DetailRelatedVisibility,
    currentPageIndex: Int,
    followingMids: Set<Long>,
    videoTags: List<VideoTag>,
    isFollowing: Boolean,
    followStatusKnown: Boolean = false,
    isFavorited: Boolean,
    isLiked: Boolean,
    likeStatusKnown: Boolean = false,
    isDisliked: Boolean = false,
    coinCount: Int,
    downloadProgress: Float,
    isInWatchLater: Boolean,
    isLoggedIn: Boolean = false,
    isVideoPlaying: Boolean = false,
    onFollowClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onLikeClick: () -> Unit,
    onDislikeClick: () -> Unit = {},
    onCoinClick: () -> Unit,
    onTripleClick: () -> Unit,
    onCommentClick: () -> Unit,
    onPageSelect: (Int) -> Unit,
    onUpClick: (Long) -> Unit,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit,
    onOpenCollectionSheet: () -> Unit,
    onOpenPartsPanel: () -> Unit,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onShareClick: () -> Unit = {},
    onDescriptionUrlClick: ((String) -> Unit)? = null,
    onSearchKeywordClick: (String) -> Unit = {},
    contentPadding: PaddingValues,
    transitionEnabled: Boolean = false,  // 🔗 共享元素过渡开关
    isQuickReturnLimitedForSharedElements: Boolean = false,
    sourceRouteForSharedElement: String? = null,
    ownerFollowerCount: Int? = null,
    ownerVideoCount: Int? = null,
    showUpBadge: Boolean = true,
    onFavoriteLongClick: () -> Unit = {},
    aiSummary: AiSummaryData? = null,
    aiSummaryPrompt: com.android.purebilibili.feature.video.viewmodel.AiSummaryPromptState? = null,
    onShowAiSummarySheet: () -> Unit = {},
    showAiCompanion: Boolean = false,
    onShowAiCompanionSheet: () -> Unit = {},
    aiCompanionTriggerModifier: Modifier = Modifier,
    onShowNoteListSheet: () -> Unit = {},
    bgmInfo: BgmInfo? = null,
    bgmInfoList: List<BgmInfo> = emptyList(),
    onTimestampClick: ((Long) -> Unit)? = null,
    onBgmClick: (BgmInfo) -> Unit = {},
    sponsorVideoLabel: String = "",
    onlineCount: String = "",
    headerSettings: SettingsManager.VideoDetailHeaderSettings,
    showInteractionActions: Boolean = true,
    animateVideoDetailLayout: Boolean = true,
) {
    val visibleRelatedVideos = if (detailRelatedVisibility == DetailRelatedVisibility.VISIBLE) {
        relatedVideos
    } else {
        emptyList()
    }
    val expansion = LocalIntroReadingPosition.current?.expansion
    val expanded = expansion?.value ?: com.android.purebilibili.feature.video.ui.section.resolveVideoInfoInitialExpandedState(
        info.desc.isNotBlank(), videoTags.isNotEmpty(), headerSettings.defaultExpanded,
    )
    val readingLayout = rememberIntroTextLayout(IntroHost.Inline, listState, expanded)
    RelatedReadingPositionEffect(RelatedListHost.Intro, listState, visibleRelatedVideos)
    val relatedRows = remember(visibleRelatedVideos) {
        chunkRelatedVideosForHomeStyleGrid(visibleRelatedVideos)
    }
    val relatedVideoCardLayout = rememberRelatedVideoCardLayout()
    val showRelatedCards = relatedContentReady && relatedRows.isNotEmpty()
    val relatedCardReveal = androidx.compose.runtime.key(info.bvid) {
        rememberVideoDetailLateContentReveal(
            animateOnMount = false,
            contentVisible = showRelatedCards,
        )
    }
    RelatedVideoList(
        cardLayout = relatedVideoCardLayout,
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding
    ) { cardPresentation ->
        // 1. 移入的 Header 区域
        item(key = "video_intro_header", contentType = "video_intro_header") {
            VideoHeaderContent(
                readingLayout = readingLayout,
                expanded = expanded,
                info = info,
                videoTags = videoTags,
                currentPageIndex = currentPageIndex,
                onPageSelect = onPageSelect,
                isFollowing = isFollowing,
                followStatusKnown = followStatusKnown,
                isFavorited = isFavorited,
                isLiked = isLiked,
                likeStatusKnown = likeStatusKnown,
                isDisliked = isDisliked,
                coinCount = coinCount,
                downloadProgress = downloadProgress,
                isInWatchLater = isInWatchLater,
                isLoggedIn = isLoggedIn,
                isVideoPlaying = isVideoPlaying,
                onFollowClick = onFollowClick,
                onFavoriteClick = onFavoriteClick,
                onLikeClick = onLikeClick,
                onDislikeClick = onDislikeClick,
                onCoinClick = onCoinClick,
                onTripleClick = onTripleClick,
                onCommentClick = onCommentClick,
                onUpClick = onUpClick,
                onOpenCollectionSheet = onOpenCollectionSheet,
                onOpenPartsPanel = onOpenPartsPanel,
                onDownloadClick = onDownloadClick,
                onWatchLaterClick = onWatchLaterClick,
                onShareClick = onShareClick,

                onGloballyPositioned = { },
                transitionEnabled = transitionEnabled,  // 🔗 传递共享元素开关
                isQuickReturnLimitedForSharedElements = isQuickReturnLimitedForSharedElements,
                sourceRouteForSharedElement = sourceRouteForSharedElement,
                ownerFollowerCount = ownerFollowerCount,
                ownerVideoCount = ownerVideoCount,
                onFavoriteLongClick = onFavoriteLongClick,
                sponsorVideoLabel = sponsorVideoLabel,
                aiSummary = aiSummary,
                aiSummaryPrompt = aiSummaryPrompt,
                onShowAiSummarySheet = onShowAiSummarySheet,
                showAiCompanion = showAiCompanion,
                onShowAiCompanionSheet = onShowAiCompanionSheet,
                aiCompanionTriggerModifier = aiCompanionTriggerModifier,
                onShowNoteListSheet = onShowNoteListSheet,
                bgmInfo = bgmInfo,
                bgmInfoList = bgmInfoList,
                relatedVideos = relatedVideos,
                onlineCount = onlineCount,
                headerSettings = headerSettings,
                onTimestampClick = onTimestampClick,
                onBgmClick = onBgmClick,
                onDescriptionUrlClick = onDescriptionUrlClick,
                onRelatedVideoClick = onRelatedVideoClick,
                onSearchKeywordClick = onSearchKeywordClick,
                showInteractionActions = showInteractionActions,
                animateVideoDetailLayout = animateVideoDetailLayout
            )
        }

        // Keep loaded rows and their keys even while expensive images/shared bounds wait
        // for the entry handoff. Network loading uses the same card geometry per lazy row.
        // 设置未读到时先不画骨架，避免已关闭的用户看到一闪而过的推荐区；
        // 关闭时整块不渲染，也不再显示「暂无相关推荐」这类占位文案。
        if (detailRelatedVisibility != DetailRelatedVisibility.VISIBLE) {
            return@RelatedVideoList
        }
        if (visibleRelatedVideos.isEmpty() &&
            (!relatedContentReady || relatedLoadState == VideoPlaybackUiState.RelatedLoadState.LOADING)
        ) {
            items(count = com.android.purebilibili.feature.video.ui.components.RELATED_VIDEO_SKELETON_ROW_COUNT, key = { "video_related_loading_$it" }, contentType = { "video_related_loading" }) {
                com.android.purebilibili.feature.video.ui.components.RelatedVideoGridRowSkeleton(
                    cardLayout = relatedVideoCardLayout,
                    cardPresentation = cardPresentation,
                )
            }
        } else if (visibleRelatedVideos.isEmpty()) {
            item(key = "video_related_empty") {
                AppText(
                    stringResource(if (relatedLoadState == VideoPlaybackUiState.RelatedLoadState.FAILED) R.string.w10v_related_load_failed else R.string.w10v_no_related),
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        itemsIndexed(
            items = relatedRows,
            key = { rowIndex, row -> RelatedListHost.Intro.rowKey(rowIndex, row.first()) },
            contentType = { _, _ -> "video_related_row" },
        ) { _, row ->
            if (!relatedContentReady) {
                com.android.purebilibili.feature.video.ui.components.RelatedVideoGridRowSkeleton(
                    cardLayout = relatedVideoCardLayout,
                    cardPresentation = cardPresentation,
                )
            } else CompositionLocalProvider(
                LocalVideoCardSharedElementSourceRoute provides
                    com.android.purebilibili.feature.video.ui.components.resolveRelatedVideoCardHostRoute(
                        LocalVideoCardSharedElementSourceRoute.current, info.bvid,
                    )
            ) {
                com.android.purebilibili.feature.video.ui.components.RelatedVideoRowHandoff(
                    cardLayout = relatedVideoCardLayout,
                    cardPresentation = cardPresentation,
                    reveal = relatedCardReveal,
                ) {
                    RelatedVideoGridRow(
                        videos = row,
                        cardLayout = relatedVideoCardLayout,
                        cardPresentation = cardPresentation,
                        followingMids = followingMids,
                        showUpBadge = showUpBadge,
                        onVideoClick = { video ->
                            val navOptions = buildVideoNavigationOptions(
                                targetCid = video.cid,
                                coverUrl = video.pic,
                                fromRecommendation = true,
                            )
                            onRelatedVideoClick(video.bvid, navOptions)
                        },
                        onUpClick = onUpClick,
                    )
                }
            }
        }
    }
}

// ... VideoCommentTab signature ...
@Composable
internal fun VideoCommentTab(
    listState: LazyListState,
    modifier: Modifier,
    bvid: String = "",
    upMid: Long,
    maxTimestampMs: Long?,
    replies: List<ReplyItem>,
    replyCount: Int,
    emoteMap: Map<String, String>,
    isRepliesLoading: Boolean,
    isRepliesRefreshing: Boolean,
    repliesError: String?,
    isRepliesEnd: Boolean,
    voteCard: ReplyVoteCard?,
    onUpClick: (Long) -> Unit,
    onSubReplyClick: (ReplyItem, Long) -> Unit,
    onCommentReplyClick: (ReplyItem) -> Unit,
    onLoadMoreReplies: () -> Unit,
    onRefreshReplies: () -> Unit,
    onImagePreview: (List<String>, Int, ImagePreviewSourceAnchor?, ImagePreviewTextContent?) -> Unit,
    onTimestampClick: ((Long) -> Unit)?,
    contentPadding: PaddingValues,
    // [新增] 参数
    currentMid: Long,
    showUpFlag: Boolean,
    dissolvingIds: Set<Long>,
    onDeleteComment: (Long) -> Unit,
    onDissolveStart: (Long) -> Unit,
    // [新增] 点赞回调
    onCommentLike: (Long) -> Unit,
    onCommentHate: (Long) -> Unit,
    likedComments: Set<Long>,
    hatedComments: Set<Long>,
    onCommentUrlClick: (String) -> Unit,
    onReportComment: (Long, Int) -> Unit,
    onToggleTopComment: (ReplyItem) -> Unit,
    onCheckCommentFraud: (ReplyItem) -> Unit,
    showIdentityDecorations: Boolean,
    lightweightCommentRendering: Boolean,
    sortMode: CommentSortMode = CommentSortMode.HOT,
    onSortModeChange: (CommentSortMode) -> Unit = {},
    showNativeSortHeader: Boolean = false,
    showSortControlInHeader: Boolean = false,
    showHeader: Boolean = true,
    /** 详情页评论栏与切换后的浮动栏使用同一紧凑字阶；其他宿主保留原生默认。 */
    compactSortHeader: Boolean = false,
    floatingHeaderContentPadding: Dp = 0.dp,
    onSearchClick: (() -> Unit)? = null,
    pullToRefreshEnabled: Boolean = true,
    pullToRefreshFromTopOnly: Boolean = false,
    pinnedReplyIds: Set<Long> = emptySet(),
    paginationPage: Int = 1,
    floatingHeaderContentPaddingPx: (() -> Float)? = null,
    pageControl: com.android.purebilibili.data.model.response.ReplyPageControl? = null,
    scrollingHeader: (@Composable () -> Unit)? = null,
) {
    val commentAppearance = rememberVideoCommentAppearance()
    val avatarPushEnabled = com.android.purebilibili.feature.video.ui.components.rememberCommentAvatarPushEnabled()
    // 首屏骨架按视口高度铺够槽位：少铺会让列表在数据到达时被撑长、整体跳一下。
    val commentSkeletonSlotCount = resolveVideoCommentSkeletonSlotCount(
        LocalConfiguration.current.screenHeightDp
    )
    val shouldLoadMore by remember(
        listState,
        replies.size,
        replyCount,
        isRepliesLoading,
        isRepliesRefreshing,
        repliesError,
        isRepliesEnd
    ) {
        derivedStateOf {
            shouldLoadMoreVideoComments(
                lastVisibleItemIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1,
                totalItemsCount = listState.layoutInfo.totalItemsCount,
                isLoading = isRepliesLoading || isRepliesRefreshing || repliesError != null,
                // 置顶/热评会额外插入列表，已渲染条数不能推断服务端分页已结束。
                isEnd = isRepliesEnd
            )
        }
    }
    LaunchedEffect(shouldLoadMore, isRepliesRefreshing, repliesError, paginationPage) {
        if (shouldLoadMore && !isRepliesRefreshing && repliesError == null) {
            onLoadMoreReplies()
        }
    }
    Column(modifier = modifier.fillMaxSize()) {
        if (showHeader && showSortControlInHeader) {
            if (showNativeSortHeader) {
                CommentSortHeader(
                    count = replyCount,
                    sortMode = sortMode,
                    onSortModeChange = onSortModeChange,
                    onSearchClick = onSearchClick,
                    compactTypography = compactSortHeader,
                )
            } else {
                CommentListHeader(
                    count = replyCount,
                    title = stringResource(R.string.w10v_sorted_comments_fmt, sortMode.localizedLabel()),
                    compactTypography = compactSortHeader,
                )
            }
        } else if (showHeader) {
            CommentListHeader(
                count = replyCount,
                title = stringResource(R.string.w10v_sorted_comments_fmt, sortMode.localizedLabel()),
                compactTypography = compactSortHeader,
            )
        }
        val contentDensity = LocalDensity.current
        val commentContentPadding = remember(
            contentPadding, floatingHeaderContentPadding, floatingHeaderContentPaddingPx, contentDensity,
        ) {
            if (floatingHeaderContentPaddingPx != null) {
                videoContentAdditionalTopPadding(contentPadding, floatingHeaderContentPaddingPx, contentDensity)
            } else {
                videoContentAdditionalTopPadding(contentPadding, floatingHeaderContentPadding)
            }
        }
        val bpxCraftResult by com.android.purebilibili.feature.plugin.bpx.rememberBpxCommunityCraftResult(
            bvid = bvid,
            replies = replies,
        )
        var bpxShowFoldedReplies by remember(bvid) { mutableStateOf(false) }
        val foldedReplyIds = remember(bpxCraftResult) {
            bpxCraftResult?.foldRpids?.toSet().orEmpty()
        }
        val effectiveReplies = remember(replies, foldedReplyIds, bpxShowFoldedReplies) {
            if (foldedReplyIds.isEmpty() || bpxShowFoldedReplies) replies
            else replies.filterNot { it.rpid in foldedReplyIds }
        }
        val commentSortBlurEnabled =
            com.android.purebilibili.core.ui.components.rememberCommentSortBlurTransitionEnabled()
        val commentSortTransitionModifier =
            com.android.purebilibili.core.ui.components.rememberListSortBlurTransitionModifier(
                sortKey = sortMode,
                scopeKey = bvid,
                direction = com.android.purebilibili.core.ui.components.resolveListSortDirection(
                    descending = sortMode == CommentSortMode.NEWEST,
                ),
                loading = isRepliesLoading,
                enabled = commentSortBlurEnabled,
            )
        VideoCommentRefreshContainer(
            isRefreshing = isRepliesRefreshing,
            onRefresh = onRefreshReplies,
            enabled = pullToRefreshEnabled,
            contentPadding = commentContentPadding,
            refreshGestureListState = listState.takeIf { pullToRefreshFromTopOnly },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(commentSortTransitionModifier),
                contentPadding = commentContentPadding
            ) {
            if (scrollingHeader != null) {
                item(key = "video_comment_scrolling_header", contentType = "video_comment_header") {
                    scrollingHeader()
                }
            }
            commentSectionNotice(pageControl)
            if (repliesError != null) {
                item(key = "video_comment_refresh_error", contentType = "video_comment_error") {
                    com.android.purebilibili.feature.video.ui.components.VideoCommentLoadError(
                        message = repliesError,
                        onRetry = { if (replies.isNotEmpty() && !isRepliesEnd) onLoadMoreReplies() else onRefreshReplies() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (replies.isEmpty() && voteCard == null) Modifier.fillParentMaxHeight(0.7f) else Modifier),
                    )
                }
            }
            voteCard?.let { card ->
                item(key = "inline_vote_${card.voteId}", contentType = "video_comment_vote") {
                    VideoCommentVoteCard(
                        card = card,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }
            if (replies.isEmpty() && repliesError == null &&
                (isRepliesLoading || isRepliesRefreshing || (paginationPage <= 1 && !isRepliesEnd))
            ) {
                // 骨架拆成多个独立 lazy item（而不是 1 个 item 里塞 5 行）：数据到达时是
                // 一个槽位换一个槽位，列表锚点不失效，不会整体跳一下。
                videoCommentSkeletonItems(
                    slotCount = commentSkeletonSlotCount,
                    keyPrefix = "video_comment_skeleton_",
                )
            } else if (replies.isEmpty() && voteCard == null && repliesError == null) {
                item(key = "video_comment_empty", contentType = "video_comment_empty") {
                    val emptyMessage = pageControl?.emptyMessage()?.takeIf { it.isNotBlank() }
                    // 数量种子不能证明加载失败；错误只消费请求链明确返回的 repliesError。
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        AppText(
                            text = emptyMessage ?: stringResource(R.string.w10v_no_comments),
                            color = commentAppearance.secondaryTextColor
                        )
                    }
                }
            } else {
                bpxCraftResult?.pinnedCard?.let { pinned ->
                    item(key = "bpx_community_pinned_card", contentType = "bpx_community_pinned") {
                        com.android.purebilibili.feature.plugin.bpx.BpxCommentPinnedCard(
                            card = pinned,
                            onTimestampClick = onTimestampClick,
                        )
                    }
                }
                if (foldedReplyIds.isNotEmpty() && !bpxShowFoldedReplies && effectiveReplies.size < replies.size) {
                    val foldedCount = replies.size - effectiveReplies.size
                    item(key = "bpx_community_folded_bar", contentType = "bpx_community_folded") {
                        com.android.purebilibili.core.ui.components.AppSurface(
                            onClick = { bpxShowFoldedReplies = true },
                            shape = com.android.purebilibili.core.ui.AppShapes.container(com.android.purebilibili.core.ui.ContainerLevel.Chip),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            AppText(
                                text = stringResource(R.string.w10v_spam_folded_fmt, foldedCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = commentAppearance.secondaryTextColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                items(
                    items = effectiveReplies,
                    key = { it.rpid },
                    contentType = { resolveReplyItemContentType(it) }
                ) { reply ->
                    // [新增] 使用 DissolvableVideoCard 包裹
                    val menuCallbacks = remember(onReportComment, onCheckCommentFraud, onToggleTopComment) {
                        ReplyMenuCallbacks(
                            onReport = { item, reason -> onReportComment(item.rpid, reason) },
                            onCheckFraud = onCheckCommentFraud,
                            onToggleTop = onToggleTopComment,
                        )
                    }
                    val menuBindings = resolveReplyMenuBindings(
                        item = reply,
                        currentMid = currentMid,
                        upMid = upMid,
                        pinnedReplyIds = pinnedReplyIds,
                        callbacks = menuCallbacks,
                    )
                    com.android.purebilibili.core.ui.animation.MaybeDissolvableVideoCard(
                        isDissolving = reply.rpid in dissolvingIds,
                        onDissolveComplete = { onDeleteComment(reply.rpid) },
                        cardId = "comment_${reply.rpid}",
                        publishGlobalDissolveState = false,
                        // 小间距防止裁剪；淡入淡出作用于整个评论槽位。
                        modifier = videoCommentItemModifier().padding(bottom = 1.dp)
                    ) {
                        ReplyItemView(
                            showUpFlag = showUpFlag,
                            item = reply,
                            isPinned = menuBindings.isPinned,
                            upMid = upMid,
                            emoteMap = emoteMap,
                            avatarListState = listState.takeIf { avatarPushEnabled },
                            lightweightMode = lightweightCommentRendering,
                            showIdentityDecorations = showIdentityDecorations,
                            onClick = {},
                            onSubClick = onSubReplyClick,
                            onTimestampClick = onTimestampClick,
                            maxTimestampMs = maxTimestampMs,
                            onImagePreview = { images, index, rect, textContent ->
                                onImagePreview(images, index, rect, textContent)
                            },
                            // [新增] 点赞事件
                            onLikeClick = { onCommentLike(reply.rpid) },
                            onHateClick = { onCommentHate(reply.rpid) },
                            onReplyClick = { onCommentReplyClick(reply) },
                            onReportClick = menuBindings.onReportClick,
                            canToggleTop = menuBindings.canToggleTop,
                            onToggleTopClick = menuBindings.onToggleTopClick,
                            // [修复] 正确传递点赞状态 (API数据 或 本地乐观更新)
                            isLiked = reply.rpid in likedComments,
                            isHated = reply.rpid in hatedComments,
                            // [新增] 仅当评论 mid 与当前登录用户 mid 一致时显示删除按钮
                            onDeleteClick = if (currentMid > 0 && reply.mid == currentMid) {
                                { onDissolveStart(reply.rpid) }
                            } else null,
                            onCheckFraudClick = menuBindings.onCheckFraudClick,
                            // [新增] URL 点击跳转
                            onUrlClick = onCommentUrlClick,
                            // [新增] 头像点击
                            onAvatarClick = { mid -> mid.toLongOrNull()?.let { onUpClick(it) } }
                        )
                    }
                }

                // 加载更多
                item(key = "video_comment_footer", contentType = "video_comment_footer") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            isRepliesRefreshing -> Unit
                            isRepliesLoading -> AdaptiveLoadingIndicator()
                            isRepliesEnd -> {
                                AppText(stringResource(R.string.w10v_no_more_replies), color = commentAppearance.secondaryTextColor, style = MaterialTheme.typography.bodySmall)
                            }
                            // 当 shouldLoadMore 为 true 时才显示加载指示器
                            shouldLoadMore -> AdaptiveLoadingIndicator()
                        }
                    }
                }
            }
            }

        }
    }
}

@Composable
internal fun LandscapeCommentPanel(
    info: ViewInfo,
    listState: LazyListState,
    replies: List<ReplyItem>,
    replyCount: Int?,
    emoteMap: Map<String, String>,
    isRepliesLoading: Boolean,
    isRepliesRefreshing: Boolean,
    repliesError: String?,
    isRepliesEnd: Boolean,
    voteCard: ReplyVoteCard?,
    videoTags: List<VideoTag>,
    sortMode: CommentSortMode,
    currentMid: Long,
    showUpFlag: Boolean,
    showIdentityDecorations: Boolean,
    dissolvingIds: Set<Long>,
    likedComments: Set<Long>,
    hatedComments: Set<Long>,
    onSortModeChange: (CommentSortMode) -> Unit,
    onUpClick: (Long) -> Unit,
    onSubReplyClick: (ReplyItem, Long) -> Unit,
    onCommentReplyClick: (ReplyItem) -> Unit,
    onRootCommentClick: () -> Unit,
    onLoadMoreReplies: () -> Unit,
    onRefreshReplies: () -> Unit,
    onDeleteComment: (Long) -> Unit,
    onDissolveStart: (Long) -> Unit,
    onCommentLike: (Long) -> Unit,
    onCommentHate: (Long) -> Unit,
    onCommentUrlClick: (String) -> Unit,
    onReportComment: (Long, Int) -> Unit,
    onToggleTopComment: (ReplyItem) -> Unit,
    onCheckCommentFraud: (ReplyItem) -> Unit = {},
    onTimestampClick: ((Long) -> Unit)?,
    onDismiss: () -> Unit,
    onSwitchSide: () -> Unit,
    isOnLeft: Boolean,
    drawerWidth: Dp,
    closeProgress: androidx.compose.runtime.MutableFloatState,
    threadContent: (@Composable ((List<String>, Int, ImagePreviewSourceAnchor?, ImagePreviewTextContent?) -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier,
    paginationPage: Int = 1,
    pageControl: com.android.purebilibili.data.model.response.ReplyPageControl? = null,
    pinnedReplyIds: Set<Long> = emptySet(),
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    var previewImages by remember { mutableStateOf(emptyList<String>()) }
    var previewInitialIndex by remember { mutableIntStateOf(0) }
    var previewSourceRect by remember { mutableStateOf<ImagePreviewSourceAnchor?>(null) }
    var previewTextContent by remember { mutableStateOf<ImagePreviewTextContent?>(null) }
    var showImagePreview by remember { mutableStateOf(false) }
    var showCommentSearchSheet by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val showVideoDetailCommentCount by remember(context) {
        SettingsManager.getShowVideoDetailCommentCount(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val density = LocalDensity.current
    val panelHeaderHeightPx = remember(density) { mutableFloatStateOf(with(density) { 48.dp.toPx() }) }
    val panelHeaderHeightProvider = remember(panelHeaderHeightPx) { { panelHeaderHeightPx.floatValue } }
    val selectSortMode: (CommentSortMode) -> Unit = { mode ->
        if (mode != sortMode) {
            listState.requestScrollToItem(0)
            onSortModeChange(mode)
        }
    }

    com.android.purebilibili.core.ui.adaptive.AppHingeSafeSidePanel(
        isStart = isOnLeft,
        modifier = modifier.fillMaxSize(),
    ) {
        LandscapeSidePanel(
            visible = true,
            closeProgress = closeProgress,
            edge = if (isOnLeft) LandscapeSidePanelEdge.Start else LandscapeSidePanelEdge.End,
            width = drawerWidth.coerceAtMost(maxWidth),
            onDismiss = onDismiss,
            modifier = Modifier
                .align(if (isOnLeft) Alignment.CenterStart else Alignment.CenterEnd)
                .fillMaxHeight(),
        ) { requestDismiss ->
            AppSurface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface,
            ) {
                val panelHeader: @Composable (Modifier) -> Unit = { headerModifier ->
                    Row(
                        modifier = headerModifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            if (showVideoDetailCommentCount && replyCount != null) {
                                stringResource(R.string.w10v_comments_count_fmt, com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, replyCount.toLong()))
                            } else {
                                stringResource(R.string.w10v_comments)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppTextButton(
                            onClick = onSwitchSide,
                            modifier = Modifier.widthIn(min = 76.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            AppText(
                                text = stringResource(if (isOnLeft) R.string.w10v_move_right else R.string.w10v_move_left),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                            )
                        }
                        AppTextButton(
                            onClick = requestDismiss,
                            modifier = Modifier.widthIn(min = 56.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        ) {
                            AppText(
                                text = stringResource(R.string.w10v_close),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                            )
                        }
                    }
                }
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (threadContent != null) {
                            Column(Modifier.fillMaxSize()) {
                                panelHeader(Modifier)
                                threadContent { images, index, rect, textContent ->
                                    previewImages = images
                                    previewInitialIndex = index
                                    previewSourceRect = rect
                                    previewTextContent = textContent
                                    showImagePreview = true
                                }
                            }
                        } else {
                            // 标题栏覆盖列表；排序与评论标题作为一个列表项随滚动移出、回顶出现。
                            Box(Modifier.fillMaxSize()) {
                                VideoCommentTab(
                                    listState = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    bvid = info.bvid,
                                    upMid = info.owner.mid,
                                    maxTimestampMs = info.pages.firstOrNull { it.cid == info.cid }?.duration?.times(1000L)
                                        ?: info.pages.firstOrNull()?.duration?.times(1000L),
                                    replies = replies,
                                    pageControl = pageControl,
                                    pinnedReplyIds = pinnedReplyIds,
                                    replyCount = replyCount ?: 0,
                                    emoteMap = emoteMap,
                                    isRepliesLoading = isRepliesLoading,
                                    isRepliesRefreshing = isRepliesRefreshing,
                                    repliesError = repliesError,
                                    isRepliesEnd = isRepliesEnd,
                                    paginationPage = paginationPage,
                                    voteCard = voteCard,
                                    onUpClick = onUpClick,
                                    onSubReplyClick = onSubReplyClick,
                                    onCommentReplyClick = onCommentReplyClick,
                                    onLoadMoreReplies = onLoadMoreReplies,
                                    onRefreshReplies = onRefreshReplies,
                                    onImagePreview = { images, index, rect, textContent ->
                                        previewImages = images
                                        previewInitialIndex = index
                                        previewSourceRect = rect
                                        previewTextContent = textContent
                                        showImagePreview = true
                                    },
                                    onTimestampClick = onTimestampClick,
                                    contentPadding = PaddingValues(bottom = 16.dp),
                                    currentMid = currentMid,
                                    showUpFlag = showUpFlag,
                                    dissolvingIds = dissolvingIds,
                                    onDeleteComment = onDeleteComment,
                                    onDissolveStart = onDissolveStart,
                                    onCommentLike = onCommentLike,
                                    onCommentHate = onCommentHate,
                                    likedComments = likedComments,
                                    hatedComments = hatedComments,
                                    sortMode = sortMode,
                                    onSortModeChange = onSortModeChange,
                                    onCommentUrlClick = onCommentUrlClick,
                                    onReportComment = onReportComment,
                                    onToggleTopComment = onToggleTopComment,
                                    onCheckCommentFraud = onCheckCommentFraud,
                                    showIdentityDecorations = showIdentityDecorations,
                                    lightweightCommentRendering = false,
                                    compactSortHeader = true,
                                    showHeader = false,
                                    floatingHeaderContentPaddingPx = panelHeaderHeightProvider,
                                    scrollingHeader = {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            AppText(
                                                text = stringResource(R.string.w10v_sorted_comments_fmt, sortMode.localizedLabel()),
                                                modifier = Modifier.weight(1f),
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            CommentSortFilterBar(
                                                sortMode = sortMode,
                                                onSortModeChange = selectSortMode,
                                                onSearchClick = { showCommentSearchSheet = true },
                                            )
                                        }
                                    },
                                )
                                panelHeader(
                                    Modifier
                                        .onSizeChanged { panelHeaderHeightPx.floatValue = it.height.toFloat() }
                                        .background(MaterialTheme.colorScheme.surface),
                                )
                            }
                        }
                    }
                    // 固定入口独占底部空间，列表最后一条评论不会被输入入口覆盖。
                    // 子评论沿用线程自己的回复入口，避免把回复误发为顶层评论。
                    if (threadContent == null) {
                        AppHorizontalDivider()
                        AppTextButton(
                            onClick = onRootCommentClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .handwritingDetector { onRootCommentClick() },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            com.android.purebilibili.feature.video.ui.components.CommentEntryBarContent(
                                textColor = AppContentColors.secondaryText(),
                                iconSize = 20.dp,
                                iconSpacing = 8.dp,
                                textStyle = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
    if (showImagePreview && previewImages.isNotEmpty()) {
        ImagePreviewDialog(
            images = previewImages,
            initialIndex = previewInitialIndex,
            sourceRect = previewSourceRect?.rect,
            sourceRects = previewSourceRect?.galleryRects.orEmpty(),
            sourceCornerRadiusDp = previewSourceRect?.cornerRadiusDp
                ?: AppShapes.containerCornerDp(ContainerLevel.Field).value,
            textContent = previewTextContent,
            onDismiss = { showImagePreview = false },
        )
    }
    if (showCommentSearchSheet) {
        CommentSearchSheet(
            replies = replies,
            upMid = info.owner.mid,
            onCommentClick = { reply ->
                onCommentReplyClick(reply)
            },
            onSubReplyClick = onSubReplyClick,
            onDismiss = { showCommentSearchSheet = false },
        )
    }
}

@Composable
private fun VideoHeaderContent(
    readingLayout: IntroTextLayout,
    expanded: Boolean,
    info: ViewInfo,
    videoTags: List<VideoTag>,
    currentPageIndex: Int,
    onPageSelect: (Int) -> Unit,
    isFollowing: Boolean,
    followStatusKnown: Boolean = false,
    isFavorited: Boolean,
    isLiked: Boolean,
    likeStatusKnown: Boolean = false,
    isDisliked: Boolean = false,
    coinCount: Int,
    downloadProgress: Float,
    isInWatchLater: Boolean,
    isLoggedIn: Boolean = false,
    isVideoPlaying: Boolean = false,
    onFollowClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    onLikeClick: () -> Unit,
    onDislikeClick: () -> Unit = {},
    onCoinClick: () -> Unit,
    onTripleClick: () -> Unit,
    onCommentClick: () -> Unit,
    onUpClick: (Long) -> Unit,
    onOpenCollectionSheet: () -> Unit,
    onOpenPartsPanel: () -> Unit,
    onDownloadClick: () -> Unit,
    onWatchLaterClick: () -> Unit,
    onShareClick: () -> Unit = {},
    onGloballyPositioned: (Float) -> Unit,
    transitionEnabled: Boolean = false,  // 🔗 共享元素过渡开关
    isQuickReturnLimitedForSharedElements: Boolean = false,
    sourceRouteForSharedElement: String? = null,
    ownerFollowerCount: Int? = null,
    ownerVideoCount: Int? = null,
    onFavoriteLongClick: () -> Unit = {},
    aiSummary: AiSummaryData? = null,
    aiSummaryPrompt: com.android.purebilibili.feature.video.viewmodel.AiSummaryPromptState? = null,
    onShowAiSummarySheet: () -> Unit = {},
    showAiCompanion: Boolean = false,
    onShowAiCompanionSheet: () -> Unit = {},
    aiCompanionTriggerModifier: Modifier = Modifier,
    onShowNoteListSheet: () -> Unit = {},
    bgmInfo: BgmInfo? = null,
    bgmInfoList: List<BgmInfo> = emptyList(),
    relatedVideos: List<RelatedVideo> = emptyList(),
    onTimestampClick: ((Long) -> Unit)? = null,
    onBgmClick: (BgmInfo) -> Unit = {},
    onDescriptionUrlClick: ((String) -> Unit)? = null,
    onRelatedVideoClick: (String, android.os.Bundle?) -> Unit = { _, _ -> },
    onSearchKeywordClick: (String) -> Unit = {},
    sponsorVideoLabel: String = "",
    onlineCount: String = "",
    headerSettings: SettingsManager.VideoDetailHeaderSettings,
    showInteractionActions: Boolean = true,
    animateVideoDetailLayout: Boolean = true
) {
    val uiStyle = LocalAppUiStyle.current
    val sectionSpacing = 4.dp
    val expansion = LocalIntroReadingPosition.current?.expansion
    Column(
        modifier = readingLayout.itemModifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface) // 🎨 [修复] 与 TabBar 统一使用容器背景色，消除割裂感
            .onGloballyPositioned { coordinates ->
                onGloballyPositioned(coordinates.size.height.toFloat())
            },
        verticalArrangement = Arrangement.spacedBy(sectionSpacing)
    ) {
        UpInfoSection(
            showFollowButton = headerSettings.showFollowButton,
            info = info,
            onOpenLiveRoom = onDescriptionUrlClick,
            isFollowing = isFollowing,
            followStatusKnown = followStatusKnown,
            onFollowClick = onFollowClick,
            onUpClick = onUpClick,
            showOwnerAvatar = true,
            followerCount = ownerFollowerCount,
            videoCount = ownerVideoCount,
            horizontalPadding = if (uiStyle == AppUiStyle.MATERIAL3) 16.dp else 12.dp,
            transitionEnabled = transitionEnabled,  // 🔗 传递共享元素开关
            isQuickReturnLimitedForSharedElements = isQuickReturnLimitedForSharedElements,
            sourceRouteForSharedElement = sourceRouteForSharedElement
        )

        VideoTitleWithDesc(
            readingLayout = readingLayout,
            expandedOverride = expanded.takeIf { expansion != null },
            onExpandedChange = { expansion?.value = it },
            headerSettings = headerSettings,
            info = info,
            videoTags = videoTags,
            bgmList = com.android.purebilibili.feature.video.ui.section.resolveDisplayBgmList(
                bgmInfo = bgmInfo,
                bgmInfoList = bgmInfoList,
                videoTags = videoTags,
            ),
            sponsorLabel = sponsorVideoLabel,
            transitionEnabled = transitionEnabled,  // 🔗 传递共享元素开关
            isQuickReturnLimitedForSharedElements = isQuickReturnLimitedForSharedElements,
            sourceRouteForSharedElement = sourceRouteForSharedElement,
            trailingStatsContent = {
                // PiliPlus 式：信息行右端的 AI 总结 / 视频笔记小图标，内容在底部抽屉展示
                VideoSupplementStatsActions(
                    showAiSummary = headerSettings.showAiSummary,
                    showNote = headerSettings.showNote,
                    onAiSummaryClick = onShowAiSummarySheet,
                    onNoteClick = onShowNoteListSheet,
                    showAiCompanion = showAiCompanion,
                    onAiCompanionClick = onShowAiCompanionSheet,
                    companionTriggerModifier = aiCompanionTriggerModifier,
                )
            },
            onlineCount = onlineCount,
            showOnlineCount = headerSettings.showOnlineCount,
            onBgmClick = onBgmClick,
            onDescriptionUrlClick = onDescriptionUrlClick,
            animateLayout = animateVideoDetailLayout,
            onTagClick = onSearchKeywordClick
        )

        if (showInteractionActions) {
            ActionButtonsRow(
                info = info,
                isFavorited = isFavorited,
                isLiked = isLiked,
                likeStatusKnown = likeStatusKnown,
                isDisliked = isDisliked,
                coinCount = coinCount,
                downloadProgress = downloadProgress,
                isInWatchLater = isInWatchLater,
                onFavoriteClick = onFavoriteClick,
                onLikeClick = onLikeClick,
                onDislikeClick = onDislikeClick,
                onCoinClick = onCoinClick,
                onTripleClick = onTripleClick,
                onCommentClick = onCommentClick,
                onDownloadClick = onDownloadClick,
                onWatchLaterClick = onWatchLaterClick,
                onFavoriteLongClick = onFavoriteLongClick,
                onShareClick = onShareClick,
                showCommentAction = false,
            )
            com.android.purebilibili.feature.plugin.bpx.BpxDetailCompanionStrip(
                info = info,
                onTimestampClick = onTimestampClick,
            )
        }

        info.ugc_season?.let { season ->
            CollectionRow(
                ugcSeason = season,
                currentBvid = info.bvid,
                currentCid = info.cid,
                isPlaying = isVideoPlaying,
                onClick = onOpenCollectionSheet
            )
        }

        if (info.pages.size > 1) {
            PagesSelector(
                pages = info.pages,
                coverUrl = info.pic,
                currentPageIndex = currentPageIndex,
                isPlaying = isVideoPlaying,
                onPageSelect = onPageSelect,
                onOpenExpanded = onOpenPartsPanel,
            )
        }

    }

}

@Composable
private fun VideoContentProgressiveBackground(
    modifier: Modifier,
    backdrop: MiuixBackdrop,
    glass: Boolean,
    blur: Boolean,
    fade: Boolean,
    sourceReady: Boolean,
) {
    val surface = MaterialTheme.colorScheme.surface
    val activeBackdrop = backdrop.takeIf { sourceReady }
    if (!glass) {
        BiliPaiImmersiveTopBar(
            backdrop = activeBackdrop,
            enabled = blur,
            surfaceColor = surface,
            fadeEnabled = fade,
            progressiveCompositeEnabled = false,
            modifier = modifier,
        ) {}
        return
    }
    val blurActive = com.android.purebilibili.feature.home.components.shouldUseBiliPaiProgressiveTopBlur(
        enabled = blur,
        hasBackdrop = activeBackdrop != null,
    ) && !com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced()
    Box(
        modifier
            .then(
                if (!blurActive && !fade) Modifier.background(surface) else Modifier,
            )
            .biliPaiProgressiveTopBlur(
                backdrop = activeBackdrop,
                enabled = blurActive,
                shape = androidx.compose.ui.graphics.RectangleShape,
                surfaceColor = Color.Transparent,
                progressiveCompositeEnabled = false,
            )
            .topSolidProgressiveFade(
                surfaceColor = surface,
                fadeHeight = Dp.Unspecified,
                enabled = fade,
            ),
    )
}

/**
 * Tab 栏组件
 */
@Composable
internal fun VideoContentTabBar(
    tabs: List<String>,
    replyCount: Int,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    sortMode: CommentSortMode,
    onSortModeChange: (CommentSortMode) -> Unit,
    onDanmakuSendClick: () -> Unit,
    danmakuEnabled: Boolean,
    onDanmakuToggle: () -> Unit,
    modifier: Modifier = Modifier,
    tabSwipeModifier: Modifier = Modifier,
    isPlayerCollapsed: Boolean = false,
    miuixBackdrop: MiuixBackdrop? = null,
    indicatorPositionProvider: (() -> Float)? = null,
    isScrollInProgressProvider: () -> Boolean = { false },
    isPagerDraggingProvider: (() -> Boolean)? = null,
    pagerTargetPositionProvider: (() -> Float)? = null,
    showDanmakuActions: Boolean = true,
    showNearbyAction: Boolean = true,
    measurementLabels: List<String>? = null,
    liquidGlassTabsOffsetX: Dp = 0.dp,
    liquidGlassAlignShellStart: Boolean = false,
    liquidGlassAdaptIndicatorToLabel: Boolean = false,
    minRowHeight: Dp = 0.dp,
    progressiveBackground: Boolean = false,
) {
    val liquidGlassEnabledForTabBar = LocalAppThemeConfig.current.liquidGlassEnabled
    val configuration = LocalConfiguration.current
    val tabBarCtx = LocalContext.current
    val layoutSpec = remember(configuration.screenWidthDp) {
        resolveVideoContentTabBarLayoutSpec(widthDp = configuration.screenWidthDp)
    }
    val danmakuActionLayoutPolicy = remember(configuration.screenWidthDp, tabBarCtx) {
        resolveVideoContentTabBarDanmakuActionLayoutPolicy(widthDp = configuration.screenWidthDp, context = tabBarCtx)
    }
    val liquidChromeSpec = remember(
        liquidGlassEnabledForTabBar,
        LocalAppUiStyle.current,
        miuixBackdrop,
        layoutSpec
    ) {
        resolveVideoContentTabBarLiquidChromeSpec(
            androidNativeLiquidGlassEnabled = liquidGlassEnabledForTabBar,
            hasBackdrop = miuixBackdrop != null,
            layoutSpec = layoutSpec,
        )
    }
    Column(
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minRowHeight)
                .then(
                    if (liquidChromeSpec.useTransparentTabRowBackground ||
                        (!liquidGlassEnabledForTabBar && progressiveBackground)
                    ) {
                        Modifier
                    } else {
                        Modifier.background(MaterialTheme.colorScheme.surface)
                    }
                )
                .padding(
                    start = resolveVideoContentTabBarStartPaddingDp(
                        reusesLiquidGlassDock = liquidChromeSpec.reusesLiquidGlassDock,
                        containerHorizontalPaddingDp = layoutSpec.containerHorizontalPaddingDp,
                    ).dp,
                    end = layoutSpec.containerHorizontalPaddingDp.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (liquidChromeSpec.reusesLiquidGlassDock) {
                Arrangement.spacedBy(8.dp)
            } else {
                Arrangement.Start
            }
        ) {
            val tabOptions = remember(tabs, measurementLabels) {
                tabs.mapIndexed { index, label ->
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
                role = com.android.purebilibili.core.ui.components.AppTabRowRole.SECONDARY,
                centerContent = false,
                options = tabOptions,
                // Counts have a metadata reservation before comment loading starts. Data arrival
                // updates text only, rather than starting a second width spring during entry.
                liquidGlassAnimateLabelWidthChanges = false,
                liquidGlassIndicatorMeasurementLabels = measurementLabels,
                // Callers opt into content-sized glass indicators; native geometry is unchanged.
                liquidGlassLabelHorizontalPadding = 10.dp,
                liquidGlassAdaptIndicatorToLabel = liquidGlassAdaptIndicatorToLabel,
                liquidGlassAlignShellStart = liquidGlassAlignShellStart,
                selectedValue = selectedTabIndex,
                onSelectionChange = onTabSelected,
                // 仅移动页面显式指定的玻璃 dock；原生布局及右侧弹幕操作保持原位。
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (liquidChromeSpec.reusesLiquidGlassDock) {
                            Modifier.offset(x = liquidGlassTabsOffsetX)
                        } else Modifier
                    ),
                scrollable = true,
                compactMiuixWhenTwoOptions = false,
                height = liquidChromeSpec.segmentedControlHeightDp.dp,
                indicatorHeight = liquidChromeSpec.segmentedControlIndicatorHeightDp.dp,
                labelFontSize = com.android.purebilibili.core.ui.appPrimaryTabLabelFontSize(),
                dragSelectionEnabled = true,
                tapPressRefractionEnabled = true,
                miuixBackdrop = miuixBackdrop,
                indicatorPositionProvider = indicatorPositionProvider,
                isScrollInProgressProvider = isScrollInProgressProvider,
                isPagerDraggingProvider = isPagerDraggingProvider,
                pagerTargetPositionProvider = pagerTargetPositionProvider,
            )

            // 设备接力入口已统一收敛在播放器顶栏（TopControlBar）与全屏更多菜单中，
            // 避免与「简介 / 评论」标签栏右侧同时出现两个相同的设备接力图标。

            if (showDanmakuActions && shouldShowVideoContentTabBarDanmakuActions(selectedTabIndex)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedVisibility(
                        visible = shouldShowDanmakuSendInput(isPlayerCollapsed = isPlayerCollapsed),
                        enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
                        exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
                    ) {
                        com.android.purebilibili.core.ui.components.AppIconButton(
                            onClick = onDanmakuSendClick,
                            modifier = Modifier
                                .width(40.dp)
                                .heightIn(min = AppChromeSizeTokens.MinimumTouchTarget),
                        ) {
                            com.android.purebilibili.feature.video.ui.components.PiliPlusDanmakuSendIcon()
                        }
                    }

                    NativeDanmakuToggleButton(
                        enabled = danmakuEnabled,
                        onToggle = onDanmakuToggle,
                        activeTint = AppContentColors.selectionAccent(
                            com.android.purebilibili.core.ui.LocalAppThemeConfig.current.liquidGlassEnabled,
                        ),
                        inactiveTint = AppContentColors.secondaryText(),
                        modifier = Modifier
                            .padding(end = danmakuActionLayoutPolicy.toggleTrailingPaddingDp.dp)
                            .width(40.dp)
                            .height(AppChromeSizeTokens.MinimumTouchTarget),
                        iconSize = danmakuActionLayoutPolicy.toggleIconSizeDp.dp,
                    )
                }
            }
        }
    }
}

internal fun resolveFirstRelatedItemIndex(hasPages: Boolean): Int {
    return if (hasPages) 3 else 2
}

/**
 * 视频标签行
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoTagsRow(
    tags: List<VideoTag>,
    onTagClick: (String) -> Unit = {}
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tags.take(10).forEach { tag ->
            VideoTagChip(
                tagName = tag.tag_name,
                onClick = onTagClick
            )
        }
    }
}

/**
 * 视频标签芯片
 */
@Composable
fun VideoTagChip(
    tagName: String,
    onClick: (String) -> Unit = {}
) {
    AppSurface(
        onClick = { onClick(tagName) },
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
        shape = AppShapes.container(ContainerLevel.Dialog)
    ) {
        AppText(
            text = tagName,
            style = MaterialTheme.typography.labelMedium,
            color = AppContentColors.secondaryText(),
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .copyOnLongPress(tagName, stringResource(R.string.w10v_tag_label))
        )
    }
}
