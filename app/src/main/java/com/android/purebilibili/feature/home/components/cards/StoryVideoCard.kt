// 文件路径: feature/home/components/cards/StoryVideoCard.kt
package com.android.purebilibili.feature.home.components.cards

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.adaptive.adaptiveExternalTextDragSource
import com.android.purebilibili.core.ui.adaptive.buildVideoDragShareText
import com.android.purebilibili.core.ui.transition.NavigationReturnLandingStyle
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.videoCardSourceAnchor
import com.android.purebilibili.core.ui.AppContentColors

import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

import com.android.purebilibili.core.ui.AppSpacingTokens

import com.android.purebilibili.core.ui.MediaContrastPalette
import com.android.purebilibili.core.ui.FeedTitleHierarchy
import com.android.purebilibili.core.ui.feedContentTypography

import androidx.compose.foundation.background
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.core.ui.transition.VideoCardSourceCoverPresentation
import com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale
import com.android.purebilibili.feature.home.LocalHomeCardCoverLoadingAllowed
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.util.homeCoverDecodePolicy
import coil3.request.ImageRequest
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.iOSCardTapEffect
import com.android.purebilibili.core.util.animateEnter
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.core.ui.transition.videoCardSourceBoundsInRoot
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.plugin.rememberSponsorFeedBadgeLabel
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.core.util.HapticType
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick as semanticClick
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.pointerInput
//  共享元素过渡
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.tween

import com.android.purebilibili.core.ui.LocalSharedTransitionScope
import com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope
import com.android.purebilibili.core.ui.LocalSharedTransitionEnabled
import com.android.purebilibili.core.ui.transition.videoCardSourceCaptureEnabled
import com.android.purebilibili.core.ui.videoCardTitleMaxLines
import com.android.purebilibili.core.ui.videoCardTitleOverflow
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.theme.BiliPink
import com.android.purebilibili.core.store.HomeDurationStyle
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.adaptive.adaptiveCardHoverEffect
import com.android.purebilibili.core.ui.components.UpBadgeName
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.resolveUpStatsText
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.core.ui.transition.LocalMiuixVideoCardTransitionState
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.recordNativeVideoCardLayer
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.shouldEnableVideoCoverSharedTransition
import com.android.purebilibili.core.ui.transition.shouldUseVideoCardShellSharedBounds
import com.android.purebilibili.feature.home.HomeCoverRequestSpec
import com.android.purebilibili.feature.home.resolveHomeCoverImageSource
import com.android.purebilibili.feature.home.resolveHomeCardEnterAnimationEnabledAtMount
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import kotlin.math.roundToInt

/**
 *  故事卡片 - 影院海报风格
 *
 * 特点：
 * - 封面比例由首页卡片样式统一配置
 * - 大圆角 (24dp)
 * - 标题叠加在封面底部
 * - 沉浸电影感
 */
@Immutable
internal data class StoryVideoCardStyleConfig(
    val animationEnabled: Boolean = true,
    val motionTier: MotionTier = MotionTier.Normal,
    val transitionEnabled: Boolean = false,
    val sharedElementSourceRoute: String? = null,
    val isReturningFromVideoDetail: Boolean = false,
    val isQuickReturningFromVideoDetail: Boolean = false,
    val scrollLiteModeEnabled: Boolean = false,
    val isDataSaverActive: Boolean = false,
    val preferLowQualityCover: Boolean = false,
    val coverRequestSpec: HomeCoverRequestSpec? = null,
    val showCoverGlassBadges: Boolean = false,
    val showInfoGlassBadges: Boolean = false,
    val wallpaperVisible: Boolean = false,
    val showUpBadge: Boolean? = null,
    val showUpAvatar: Boolean? = null,
    val homeDurationStyle: HomeDurationStyle = HomeDurationStyle.OUTSIDE_COVER,
    val coverAspectRatio: Float = 16f / 10f,
    val cardHorizontalPadding: Dp = AppSpacingTokens.None,
    val compactMetadata: Boolean = true,
    val titleMinLines: Int = 1,
    val titleMaxLines: Int = 2,
    val showPublishTime: Boolean = false,
)

@Composable
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
internal fun StoryVideoCard(
    video: VideoItem,
    index: Int = 0,  //  [新增] 索引用于动画延迟
    animationEnabled: Boolean = true,  //  卡片动画开关
    motionTier: MotionTier = MotionTier.Normal,
    transitionEnabled: Boolean = false, //  卡片过渡动画开关
    sharedElementSourceRoute: String? = null,
    isReturningFromVideoDetail: Boolean = false,
    isQuickReturningFromVideoDetail: Boolean = false,
    scrollLiteModeEnabled: Boolean = false,
    isDataSaverActive: Boolean = false,
    preferLowQualityCover: Boolean = false,
    coverRequestSpec: HomeCoverRequestSpec? = null,
    showCoverGlassBadges: Boolean = false,
    showInfoGlassBadges: Boolean = false,
    wallpaperVisible: Boolean = false,
    showUpBadge: Boolean? = null,
    showUpAvatar: Boolean? = null,
    homeDurationStyle: HomeDurationStyle = HomeDurationStyle.OUTSIDE_COVER,
    coverAspectRatio: Float = com.android.purebilibili.core.ui.videoCardCoverAspectRatio(),
    cardHorizontalPadding: Dp = AppSpacingTokens.None,
    compactMetadata: Boolean = true,
    titleMinLines: Int = 1,
    titleMaxLines: Int = 2,
    showPublishTime: Boolean = false,
    isFollowing: Boolean = false,
    upFollowerCount: Int? = null,
    upVideoCount: Int? = null,
    onDismiss: (() -> Unit)? = null,    //  [新增] 删除/过滤回调（长按触发）
    onUpClick: ((Long) -> Unit)? = null,
    onLongClick: ((VideoItem) -> Unit)? = null, // [修复] 长按预览回调
    modifier: Modifier = Modifier,
    onClick: (String, Long) -> Unit
) {
    StoryVideoCard(
        video = video,
        styleConfig = StoryVideoCardStyleConfig(
            animationEnabled = animationEnabled,
            motionTier = motionTier,
            transitionEnabled = transitionEnabled,
            sharedElementSourceRoute = sharedElementSourceRoute,
            isReturningFromVideoDetail = isReturningFromVideoDetail,
            isQuickReturningFromVideoDetail = isQuickReturningFromVideoDetail,
            scrollLiteModeEnabled = scrollLiteModeEnabled,
            isDataSaverActive = isDataSaverActive,
            preferLowQualityCover = preferLowQualityCover,
            coverRequestSpec = coverRequestSpec,
            showCoverGlassBadges = showCoverGlassBadges,
            showInfoGlassBadges = showInfoGlassBadges,
            wallpaperVisible = wallpaperVisible,
            showUpBadge = showUpBadge,
            showUpAvatar = showUpAvatar,
            homeDurationStyle = homeDurationStyle,
            coverAspectRatio = coverAspectRatio,
            cardHorizontalPadding = cardHorizontalPadding,
            compactMetadata = compactMetadata,
            titleMinLines = titleMinLines,
            titleMaxLines = titleMaxLines,
            showPublishTime = showPublishTime,
        ),
        index = index,
        isFollowing = isFollowing,
        upFollowerCount = upFollowerCount,
        upVideoCount = upVideoCount,
        onDismiss = onDismiss,
        onUpClick = onUpClick,
        onLongClick = onLongClick,
        modifier = modifier,
        onClick = onClick,
    )
}

@Composable
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalLayoutApi::class)
internal fun StoryVideoCard(
    video: VideoItem,
    styleConfig: StoryVideoCardStyleConfig,
    index: Int = 0,
    isFollowing: Boolean = false,
    upFollowerCount: Int? = null,
    upVideoCount: Int? = null,
    onDismiss: (() -> Unit)? = null,
    onUpClick: ((Long) -> Unit)? = null,
    onLongClick: ((VideoItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: (String, Long) -> Unit,
) {
    val animationEnabled = styleConfig.animationEnabled
    val motionTier = styleConfig.motionTier
    val transitionEnabled = styleConfig.transitionEnabled
    val sharedElementSourceRoute = styleConfig.sharedElementSourceRoute
    val isReturningFromVideoDetail = styleConfig.isReturningFromVideoDetail
    val isQuickReturningFromVideoDetail = styleConfig.isQuickReturningFromVideoDetail
    val scrollLiteModeEnabled = styleConfig.scrollLiteModeEnabled
    val isDataSaverActive = styleConfig.isDataSaverActive
    val preferLowQualityCover = styleConfig.preferLowQualityCover
    val coverRequestSpec = styleConfig.coverRequestSpec
    val showCoverGlassBadges = styleConfig.showCoverGlassBadges
    val showInfoGlassBadges = styleConfig.showInfoGlassBadges
    val wallpaperVisible = styleConfig.wallpaperVisible
    val showUpBadge = styleConfig.showUpBadge
    val showUpAvatar = styleConfig.showUpAvatar
    val homeDurationStyle = styleConfig.homeDurationStyle
    val coverAspectRatio = styleConfig.coverAspectRatio
    val cardHorizontalPadding = styleConfig.cardHorizontalPadding
    val compactMetadata = styleConfig.compactMetadata
    val titleMinLines = styleConfig.titleMinLines
    val titleMaxLines = styleConfig.titleMaxLines
    val showPublishTime = styleConfig.showPublishTime
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val sponsorStatusLabel = rememberSponsorFeedBadgeLabel(video.bvid)
    val contentTypography = feedContentTypography(
        titleHierarchy = if (compactMetadata) {
            FeedTitleHierarchy.Compact
        } else {
            FeedTitleHierarchy.Standard
        },
    )
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.MENUS)
    val longPressHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.LONG_PRESS)

    val isLongPressEnabled = com.android.purebilibili.core.ui.LocalVideoCardLongPressEnabled.current
    val cardCornerRadius = AppShapes.containerCornerDp(ContainerLevel.ProminentCard)
    val cardShape = AppShapes.container(ContainerLevel.ProminentCard)
    val coverShape = cardShape
    val durationText = remember(video.duration) { FormatUtils.formatDuration(video.duration) }
    val viewText = remember(video.stat.view) { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.view.toLong()) }
    val danmakuText = remember(video.stat.danmaku) { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.danmaku.toLong()) }
    val showDurationOnCover = homeDurationStyle == HomeDurationStyle.OVERLAY_TEXT_ONLY
    val coverOverlayTextStyle = remember {
        TextStyle(shadow = resolveVideoCardCoverOverlayTextShadow())
    }
    val scrollLitePolicy = remember {
        resolveStoryVideoCardScrollLiteVisualPolicy(
            scrollLiteModeEnabled = false
        )
    }
    val badgeStylePolicy = remember(showCoverGlassBadges, showInfoGlassBadges) {
        resolveHomeVideoGlassBadgeStylePolicy(
            showCoverGlassBadges = showCoverGlassBadges,
            showInfoGlassBadges = showInfoGlassBadges
        )
    }
    val premiumBadgeLabel = remember(video.rights) {
        resolveVideoPremiumBadgeLabel(video.rights)
    }
    val cardVisibility = rememberVideoCardVisibility(video.bvid, video.cid)
    val cardVisibleInWindow = cardVisibility.visible
    val coverContentScale = resolveHomeFeedCoverContentScale(coverAspectRatio)
    val useLowQualityCover = isDataSaverActive && preferLowQualityCover
    val coverSource = remember(video.bvid, video.id, video.cid, video.title, video.pic, useLowQualityCover, coverRequestSpec) {
        resolveHomeCoverImageSource(
            video = video,
            useLowQualityCover = useLowQualityCover,
            requestSpec = coverRequestSpec,
            coverAspectRatio = coverAspectRatio,
        )
    }
    val coverUrl = coverSource.url
    val coverCacheKey = coverSource.cacheKey
    var measuredCoverSize by remember(coverCacheKey) {
        mutableStateOf(androidx.compose.ui.unit.IntSize.Zero)
    }
    val publishTimeRowText = rememberVideoCardPublishTimeText(video, showPublishTime, cardVisibleInWindow)
    val emphasizePublishTime = false

    //  [新增] 长按删除菜单状态
    var showDismissMenu by remember { mutableStateOf(false) }

    //  获取屏幕尺寸用于计算归一化坐标
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val localSharedElementSourceRoute = LocalVideoCardSharedElementSourceRoute.current
    val effectiveSharedElementSourceRoute = remember(sharedElementSourceRoute, localSharedElementSourceRoute) {
        sharedElementSourceRoute ?: localSharedElementSourceRoute
    }

    //  记录卡片位置
    val cardCoordinates = remember { object { var value: LayoutCoordinates? = null } }
    val coverCoordinates = remember { object { var value: LayoutCoordinates? = null } }
    val sharedSourceInstanceId = rememberSaveable(video.bvid) {
        CardPositionManager.newVideoCardSourceInstanceId()
    }
    val homeCardScrolling = LocalHomeCardScrolling.current
    val sourceEnabled = transitionEnabled && videoCardSourceCaptureEnabled()
    val sourceInteraction = remember(video.bvid, video.cid, effectiveSharedElementSourceRoute) {
        VideoCardSourceInteraction()
    }
    val sourceBasePreparationAllowed by rememberUpdatedState(
        sourceEnabled && LocalPageImageLoadingAllowed.current && cardVisibleInWindow &&
            com.android.purebilibili.core.ui.rememberVisualWorkActive()
    )
    val sourceInstanceOwnsReturn = isVideoCardSharedSourceInstanceOwner(
        sharedSourceInstanceId, CardPositionManager.lastClickedVideoSourceInstanceId,
    )
    val isSharedReturnTarget = isVideoCardSharedReturnTarget(
        video.bvid, effectiveSharedElementSourceRoute, CardPositionManager.lastClickedVideoSourceKey,
    ) && sourceInstanceOwnsReturn
    val sourcePreparationAllowed = sourceInteraction.preparing && sourceBasePreparationAllowed &&
        Snapshot.withoutReadObservation { homeCardScrolling?.value != true }
    // 所有列表按输入或当前导航源身份准备图层；关闭转场时不创建快照。
    val prepareCardTransition = sourceEnabled && (sourcePreparationAllowed || isSharedReturnTarget)
    val captureState = if (prepareCardTransition) rememberVideoCardCaptureState(video.bvid) else null
    val captureScope = if (prepareCardTransition) rememberCoroutineScope() else null
    val hasWallpaperBackdrop = wallpaperVisible || isGlobalWallpaperVisibleForHomeCard()
    val triggerCardClick by rememberUpdatedState(appActionWithFeedback {
        if (CardPositionManager.isVideoNavigationDebounceActive()) {
            // 防抖窗口内的点击注定被导航层拒绝；不得覆写在飞转场的全局记录与冻结像素。
            return@appActionWithFeedback
        }
        cardCoordinates.value?.takeIf { it.isAttached }?.videoCardSourceBoundsInRoot()?.let { bounds ->
            CardPositionManager.recordVideoCardPosition(
                bvid = video.bvid,
                sourceRoute = effectiveSharedElementSourceRoute,
                bounds = bounds,
                screenWidth = screenWidthPx,
                screenHeight = screenHeightPx,
                isSingleColumn = !transitionEnabled,
                sourceCornerDp = cardCornerRadius.value.roundToInt(),
                coverBounds = coverCoordinates.value?.takeIf { it.isAttached }?.videoCardSourceBoundsInRoot(),
                sourceLayout = com.android.purebilibili.core.ui.transition.VideoCardSourceLayout.STACKED,
                sourceChromeSnapshot = com.android.purebilibili.core.ui.transition.VideoCardSourceChromeSnapshot(
                    hasWallpaperBackdrop = hasWallpaperBackdrop,
                    title = video.title,
                    ownerName = video.owner.name,
                    ownerFaceUrl = video.owner.face,
                    recommendationReason = video.recommendationReason,
                    followed = video.isFollowed,
                    viewText = viewText,
                    danmakuText = danmakuText,
                    durationText = durationText,
                    infoPresentation = com.android.purebilibili.core.ui.transition
                        .resolveVideoCardSourceInfoPresentation(
                            publishTimeText = "",
                            showStatsInInfo = false,
                        ),
                    coverPresentation = VideoCardSourceCoverPresentation(
                        fitImage = coverContentScale == ContentScale.Fit,
                    ),
                    coverUrl = coverUrl,
                    coverCacheKey = coverCacheKey,
                    coverDecodeWidthPx = coverRequestSpec?.widthPx ?: 0,
                    coverDecodeHeightPx = coverRequestSpec?.heightPx ?: 0,
                ),
                sourceInstanceId = sharedSourceInstanceId,
            )
            if (captureState != null && captureScope != null) {
                val owner = captureState.freezeOnClick()
                if (owner != null) captureScope.launch { captureState.captureAfterEntry(owner) }
            }
        }
        onClick(video.bvid, video.cid)
    })

    val requestCardClick by rememberUpdatedState {
        if (sourceEnabled) {
            if (!CardPositionManager.isVideoNavigationDebounceActive()) {
                sourceInteraction.requestClick()
            }
        } else triggerCardClick()
    }
    if (sourceInteraction.preparing) {
        VideoCardPreparedClickEffect(
            sourceInteraction, captureState, sourcePreparationAllowed,
            onClick = { triggerCardClick() },
        )
    }

    //  尝试获取共享元素作用域
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val sharedTransitionSpeedSettings = LocalVideoSharedTransitionSpeedSettings.current
    val effectiveTransitionEnabled = prepareCardTransition
    val coverSharedEnabled = shouldEnableVideoCoverSharedTransition(
        transitionEnabled = effectiveTransitionEnabled && LocalSharedTransitionEnabled.current,
        hasSharedTransitionScope = sharedTransitionScope != null,
        hasAnimatedVisibilityScope = animatedVisibilityScope != null
    )
    val isQuickReturnLimited = isReturningFromVideoDetail && isQuickReturningFromVideoDetail
    val useCardShellSharedBounds = shouldUseVideoCardShellSharedBounds(
        sourceRoute = effectiveSharedElementSourceRoute,
        transitionEnabled = coverSharedEnabled
    ) && ((sourceEnabled && sourceInteraction.preparing) || sourceInstanceOwnsReturn)
    val coverCrossfadeEnabled = shouldEnableVideoCardCoverCrossfade(
        isScrollInProgress = false,
        isReturningFromDetail = isReturningFromVideoDetail,
        useCoverSharedBounds = useCardShellSharedBounds ||
            (LocalMiuixVideoCardTransitionState.current.enabled && isSharedReturnTarget),
        isSharedReturnTarget = isSharedReturnTarget,
    )
    val context = LocalContext.current
    val pinned = rememberPinnedVideoCardCover(
        isSharedReturnTarget, sharedSourceInstanceId, coverUrl, coverCacheKey, coverRequestSpec,
    )
    val requestUrl = pinned?.url ?: coverUrl
    val requestKey = pinned?.cacheKey ?: coverCacheKey
    val requestSpec = if (pinned != null) pinned.spec else coverRequestSpec
    val coverImageRequest = remember(context, requestUrl, requestKey, requestSpec, coverCrossfadeEnabled) {
        ImageRequest.Builder(context)
            .data(requestUrl)
            .homeCoverDecodePolicy()
            .apply { requestSpec?.let { size(it.widthPx, it.heightPx) } }
            .placeholderMemoryCacheKey(requestKey)
            .crossfade(coverCrossfadeEnabled)
            .memoryCacheKey(requestKey)
            .diskCacheKey(requestKey)
            .build()
    }
    val coverWorkAllowed = LocalPageImageLoadingAllowed.current && cardVisibleInWindow
    RegisterVisibleHomeCover(
        allowed = coverWorkAllowed,
        bvid = video.bvid,
        url = coverUrl,
        cacheKey = coverCacheKey,
        widthPx = coverRequestSpec?.widthPx ?: measuredCoverSize.width,
        heightPx = coverRequestSpec?.heightPx ?: measuredCoverSize.height,
    )
    val transitionAdaptiveInfo = com.android.purebilibili.core.ui.transition
        .LocalVideoTransitionAdaptiveInfo.current
    val cardSharedTransitionMotionSpec = remember(
        effectiveSharedElementSourceRoute,
        effectiveTransitionEnabled,
        sharedTransitionSpeedSettings,
        transitionAdaptiveInfo,
    ) {
        resolveVideoCardSharedTransitionMotionSpec(
            sourceRoute = effectiveSharedElementSourceRoute,
            transitionEnabled = effectiveTransitionEnabled,
            speedSettings = sharedTransitionSpeedSettings,
            adaptiveInfo = transitionAdaptiveInfo,
        )
    }

    val cardShellShape = cardShape
    val homeCardTransitionAtMount = LocalHomeCardTransitionRunning.current
    val enterAnimationEnabledAtMount = remember(video.bvid) {
        resolveHomeCardEnterAnimationEnabledAtMount(
            baseAnimationEnabled = animationEnabled,
            // Mount-only sampling must not subscribe every neighboring card to transition changes.
            isReturningFromDetail = isReturningFromVideoDetail ||
                Snapshot.withoutReadObservation { homeCardTransitionAtMount?.value == true },
            isSwitchingCategory = CardPositionManager.isSwitchingCategory,
            // Sample once without registering a composition read on scroll start/stop.
            isScrollInProgress = scrollLiteModeEnabled ||
                Snapshot.withoutReadObservation { homeCardScrolling?.value == true }
        )
    }
    val coordinateEnterWithTransition = remember(animationEnabled, transitionEnabled) {
        animationEnabled && transitionEnabled
    }
    val hasLongPressAction = isLongPressEnabled && (onDismiss != null || onLongClick != null)
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestOnLongClick by rememberUpdatedState(onLongClick)
    val latestVideo by rememberUpdatedState(video)
    val latestRequestCardClick by rememberUpdatedState(requestCardClick)

    Column(
        modifier = modifier
            .testTag("home_story_video_card")
            .then(cardVisibility.observerModifier)
            .fillMaxWidth()
            .adaptiveCardHoverEffect(shape = cardShellShape)
            .videoCardSourceAnchor(
                video.bvid,
                cardShellShape,
                landingStyle = NavigationReturnLandingStyle.VIDEO_CARD,
                sourceLayout = VideoCardSourceLayout.STACKED,
            )
            .padding(horizontal = cardHorizontalPadding, vertical = AppSpacingTokens.Small)
            .animateEnter(
                index = index,
                key = Unit,
                animationEnabled = enterAnimationEnabledAtMount,
                motionTier = motionTier,
                coordinateWithSharedTransition = coordinateEnterWithTransition
            )
            //  [新增] 记录卡片位置
            .recordNativeVideoCardLayer(
                layer = captureState?.cardLayer,
                freezeProvider = { captureState?.freezeCard() == true },
                bvid = video.bvid,
                sourceRoute = effectiveSharedElementSourceRoute,
                enabled = prepareCardTransition,
                landingFeedbackEnabled = true,
                onRecorded = captureState?.let { { it.onCardRecorded() } },
            )
            .onPlaced { coordinates -> cardCoordinates.value = coordinates }
            .let { mod ->
                val playLabel = stringResource(R.string.w8h_play_video)
                mod.semantics { semanticClick(label = playLabel) { requestCardClick(); true } }
            }
            .then(
                if (sourceEnabled) Modifier.pointerInput(sourceInteraction) {
                    // Observe before clickable/long-press handlers without consuming their events.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (sourceBasePreparationAllowed &&
                            Snapshot.withoutReadObservation { homeCardScrolling?.value != true }
                        ) {
                            sourceInteraction.press()
                        }
                        try {
                            // Finish the down event before observing later moves/up: the
                            // existing clickable is allowed to consume this initial down.
                            awaitPointerEvent(PointerEventPass.Final)
                            waitForUpOrCancellation(pass = PointerEventPass.Initial)
                        } finally {
                            sourceInteraction.release()
                        }
                    }
                } else Modifier
            )
            .then(
                if (hasLongPressAction) Modifier.pointerInput(true) {
                    detectTapGestures(
                        onLongPress = {
                            val longClick = latestOnLongClick
                            if (longClick != null) {
                                longPressHaptic(HapticType.HEAVY)
                                longClick(latestVideo)
                            } else if (latestOnDismiss != null) {
                                longPressHaptic(HapticType.HEAVY)
                                showDismissMenu = true
                            }
                        },
                        onTap = {
                            latestRequestCardClick()
                        }
                    )
                } else Modifier
            )
            .then(
                 if (!isLongPressEnabled || (onDismiss == null && onLongClick == null)) {
                     Modifier.iOSCardTapEffect(
                         pressScale = 1f,
                         pressTranslationY = 0f,
                         // Deferred navigation owns its feedback; do not also emit it here.
                         hapticEnabled = !sourceEnabled
                     ) {
                         requestCardClick()
                     }
                 } else Modifier
            )
    ) {
        // 卡片容器 (封面)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .adaptiveExternalTextDragSource(
                    label = video.bvid.ifBlank { "BiliPai" },
                    textProvider = { buildVideoDragShareText(video.bvid, video.title) },
                    previewTitleProvider = { video.title.ifBlank { video.bvid } },
                )
                .videoCardShellReturnCoverAlpha(
                    enabled = useCardShellSharedBounds,
                    bvid = video.bvid,
                    sourceRoute = effectiveSharedElementSourceRoute,
                    isReturningFromDetail = isReturningFromVideoDetail,
                )
                .testTag("home_story_video_cover")
                .aspectRatio(coverAspectRatio)
                .onPlaced { coordinates -> coverCoordinates.value = coordinates }
                .then(if (coverRequestSpec == null) {
                    Modifier.onSizeChanged { measuredCoverSize = it }
                } else Modifier)
                .clip(coverShape)
                .background(MaterialTheme.colorScheme.surfaceVariant) // 封面占位色
        ) {
            // 封面比例由首页卡片样式统一配置。
            PageAwareAsyncImage(
                model = coverImageRequest,
                dimInDarkTheme = true,
                loadingAllowed = LocalHomeCardCoverLoadingAllowed.current
                    ?: LocalPageImageLoadingAllowed.current,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize(),
                contentScale = coverContentScale,
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .recordNativeVideoCardLayer(
                        layer = captureState?.coverOverlayLayer,
                        freezeProvider = { captureState?.freezeCover() == true },
                        bvid = video.bvid,
                        sourceRoute = effectiveSharedElementSourceRoute,
                        enabled = prepareCardTransition,
                        onRecorded = captureState?.let { { it.onCoverRecorded() } },
                    ),
            ) {
            com.android.purebilibili.core.ui.components.VideoStatusBadges(
                labels = (video.statusLabels + listOfNotNull(sponsorStatusLabel))
                    .ifEmpty { listOfNotNull(premiumBadgeLabel) },
                modifier = Modifier.align(Alignment.TopEnd).padding(AppSpacingTokens.Small),
            )
            //  时长标签 (保留在封面上)
            if (showDurationOnCover) {
                AppText(
                    text = durationText,
                    color = MediaContrastPalette.Foreground,
                    style = contentTypography.coverBadge
                        .copy(fontWeight = FontWeight.Medium)
                        .merge(coverOverlayTextStyle),
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(AppSpacingTokens.Small + AppSpacingTokens.Micro)
                )
            }
            }
        }

        Column(
            modifier = Modifier.videoCardShellReturnChromeAlpha(
                enabled = useCardShellSharedBounds,
                bvid = video.bvid,
                sourceRoute = effectiveSharedElementSourceRoute,
                isReturningFromDetail = isReturningFromVideoDetail,
                isQuickReturnFromDetail = isQuickReturningFromVideoDetail,
            )
        ) {
        AppText(
            text = video.title,
            color = AppContentColors.primaryText(),
            style = contentTypography.title,
            minLines = titleMinLines,
            maxLines = videoCardTitleMaxLines(titleMaxLines),
            overflow = videoCardTitleOverflow(),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(if (compactMetadata) AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro else AppSpacingTokens.Small))

        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            val showPlaybackStats = scrollLitePolicy.showSecondaryStatsRow && video.stat.view > 0
            val showPublishTimeWithStats = scrollLitePolicy.showSecondaryStatsRow && publishTimeRowText.isNotBlank()
            if (showPlaybackStats || showPublishTimeWithStats) {
                FlowRow(
                    itemVerticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HORIZONTAL_VIDEO_STAT_ROW_SPACING_DP.dp),
                    verticalArrangement = Arrangement.spacedBy(HORIZONTAL_VIDEO_STAT_WRAP_SPACING_DP.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (showPlaybackStats) {
                        HorizontalVideoStatRow(
                            playText = viewText,
                            danmakuText = danmakuText.takeIf { video.stat.danmaku > 0 }.orEmpty(),
                        )
                    }
                    if (showPublishTimeWithStats) {
                        AppText(
                            text = publishTimeRowText,
                            color = AppContentColors.secondaryText(),
                            style = contentTypography.statistic,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall))
            }

            val openUpSpace = com.android.purebilibili.core.ui.LocalVideoCardOpenUpSpace.current
            val upClickMid = video.owner.mid.takeIf { openUpSpace && it > 0L && onUpClick != null }
            val upNameModifier = if (upClickMid != null) {
                Modifier.fillMaxWidth().appActionClickable { onUpClick?.invoke(upClickMid) }
            } else {
                Modifier.fillMaxWidth()
            }

            val lfmtUpCtx = androidx.compose.ui.platform.LocalContext.current
            UpBadgeName(
                name = video.owner.name,
                metaText = resolveUpStatsText(
                    followerCount = upFollowerCount,
                    videoCount = upVideoCount
                ) { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtUpCtx, it) },
                leadingContent = if ((showUpAvatar ?: com.android.purebilibili.core.ui.LocalUpBadgeVisibility.current.showAvatars) && video.owner.face.isNotEmpty()) {
                    {
                        val avatarContext = LocalContext.current
                        val face = video.owner.face
                        val avatarRequest = remember(avatarContext, face) {
                            ImageRequest.Builder(avatarContext)
                                .data(FormatUtils.fixImageUrl(face))
                                .size(96, 96)
                                .crossfade(100)
                                .build()
                        }
                        PageAwareAsyncImage(
                            model = avatarRequest,
                            contentDescription = null,
                            modifier = Modifier
                                .size(AppSpacingTokens.ExtraLarge)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                } else null,
                nameLeadingContent = if (isFollowing || video.isFollowed || video.recommendationReason.isNotBlank()) {
                    {
                        VideoOwnerInlineBadges(
                            recommendationReason = video.recommendationReason,
                            followed = isFollowing || video.isFollowed,
                            textStyle = contentTypography.coverBadge,
                        )
                    }
                } else null,
                nameStyle = contentTypography.author.copy(fontWeight = FontWeight.Medium),
                nameColor = AppContentColors.secondaryText(),
                metaColor = AppContentColors.accent(),
                badgeTextColor = AppContentColors.secondaryText().copy(alpha = 0.85f),
                badgeBackgroundColor = AppContentColors.secondaryText().copy(alpha = 0.12f),
                showUpBadge = showUpBadge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                metaMaxLines = Int.MAX_VALUE,
                metaOverflow = TextOverflow.Visible,
                modifier = upNameModifier
            )

            if (!scrollLitePolicy.showSecondaryStatsRow) {
                VideoCardDurationPublishRow(
                    durationText = "",
                    publishTimeText = publishTimeRowText,
                    emphasizePublishTime = emphasizePublishTime,
                    publishTimeColor = AppContentColors.secondaryText().copy(alpha = 0.72f),
                    topSpacing = if (compactMetadata) AppSpacingTokens.ExtraSmall else AppSpacingTokens.Small
                )
            }

        }
        }
    }

    //  [新增] 长按删除菜单
    AppDropdownMenu(
        expanded = showDismissMenu,
        onDismissRequest = { showDismissMenu = false }
    ) {
        AppDropdownMenuItem(
            text = {
                AppText(
                    stringResource(R.string.w8h_not_interested),
                    color = AppContentColors.primaryText()
                )
            },
            onClick = {
                showDismissMenu = false
                onDismiss?.invoke()
            }
        )
    }
}
