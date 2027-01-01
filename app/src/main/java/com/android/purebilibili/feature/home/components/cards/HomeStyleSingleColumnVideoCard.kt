package com.android.purebilibili.feature.home.components.cards

import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.transition.NavigationReturnLandingStyle
import com.android.purebilibili.core.ui.transition.videoCardSourceAnchor
import com.android.purebilibili.core.ui.adaptive.adaptiveExternalTextDragSource
import com.android.purebilibili.core.ui.adaptive.buildVideoDragShareText
import com.android.purebilibili.core.ui.components.wallpaperAwareMediaCardBackground
import com.android.purebilibili.core.ui.AppContentColors

import coil3.request.crossfade

import com.android.purebilibili.core.ui.MediaContrastPalette

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.background
import androidx.compose.foundation.systemGestureExclusion
import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import com.android.purebilibili.core.ui.components.appCombinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.android.purebilibili.core.ui.components.AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.android.purebilibili.core.ui.components.AppIcon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.request.ImageRequest
import com.android.purebilibili.core.ui.FeedTitleHierarchy
import com.android.purebilibili.core.ui.feedContentTypography
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.videoCardTitleMaxLines
import com.android.purebilibili.core.ui.videoCardTitleOverflow
import com.android.purebilibili.core.ui.components.UpBadgeName
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.VideoCardSourceChromeSnapshot
import com.android.purebilibili.core.ui.transition.VideoCardSourceCoverPresentation
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.rememberNativeVideoCardSnapshotController
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.adaptive.adaptiveCardHoverEffect
import com.android.purebilibili.core.ui.transition.shouldUseVideoCardShellSharedBounds
import com.android.purebilibili.core.util.homeCoverDecodePolicy
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.core.util.VideoCardPixelOwner
import com.android.purebilibili.core.ui.transition.videoCardSourceBoundsInRoot
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.HapticType
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.home.resolveHomeCoverRequestSpec
import com.android.purebilibili.feature.home.rememberOfficial43CoverState
import com.android.purebilibili.feature.home.withOfficial43CoverState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun HomeStyleSingleColumnVideoCard(
    video: VideoItem,
    sourceRoute: String,
    transitionEnabled: Boolean,
    sharedTransitionEnabled: Boolean = transitionEnabled,
    sourceCaptureEnabled: Boolean = sharedTransitionEnabled,
    isFollowing: Boolean = false,
    showUpBadge: Boolean = true,
    durationStyle: com.android.purebilibili.core.store.HomeDurationStyle =
        com.android.purebilibili.core.store.HomeDurationStyle.OVERLAY_TEXT_ONLY,
    showPublishTime: Boolean = false,
    replaceOwnerWithPublishTime: Boolean = false,
    useLowQualityCover: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    highlightedTitle: androidx.compose.ui.text.AnnotatedString? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    transparentCardBackground: Boolean = false,
    compactPartition: Boolean = false,
    cardCornerRadiusDp: Int? = null,
    coverAspectRatio: Float = com.android.purebilibili.core.ui.videoCardCoverAspectRatio(),
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val context = LocalContext.current
    val premiumBadgeLabel = remember(
        video.rights, video.isChargingArc, video.isUpowerExclusive,
        video.isUpowerExclusiveWithQa, video.elecArcType, video.chargingPay,
    ) {
        resolveVideoPremiumBadgeLabel(video)
    }
    val historyProgressState = remember(video.bvid, video.cid, video.view_at, video.duration, video.progress) {
        val localPositionMs = if (video.bvid.isNotBlank()) {
            com.android.purebilibili.core.player.PlaybackProgressManager.getInstance(context)
                .getCachedPosition(video.bvid, video.cid)
        } else 0L
        resolveVideoCardHistoryProgressState(
            viewAt = video.view_at,
            durationSec = video.duration,
            progressSec = video.progress,
            localPositionMs = localPositionMs,
        )
    }
    val cardVisibility = rememberVideoCardVisibility(video.bvid, video.cid)
    val publishTimeText = rememberVideoCardPublishTimeText(
        video,
        showPublishTime || replaceOwnerWithPublishTime,
        rememberCardImageWorkAllowed(cardVisibility),
    )
    val isLongPressEnabled = com.android.purebilibili.core.ui.LocalVideoCardLongPressEnabled.current
    val contentTypography = horizontalVideoCardTypography()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val densityValue = density.density
    val screenWidthPx = remember(configuration.screenWidthDp, density) {
        with(density) { configuration.screenWidthDp.dp.toPx() }
    }
    val screenHeightPx = remember(configuration.screenHeightDp, density) {
        with(density) { configuration.screenHeightDp.dp.toPx() }
    }
    val latestOnClick = rememberUpdatedState(onClick)
    val clickIdentity = remember(video.bvid, video.cid, sourceRoute) { Any() }
    val currentIdentity = rememberUpdatedState(clickIdentity)
    val clickScope = rememberCoroutineScope()
    var forcedTransitionOwner by remember(clickIdentity) { mutableStateOf<VideoCardPixelOwner?>(null) }
    val effectiveTransitionEnabled = transitionEnabled || forcedTransitionOwner != null
    // 只保存坐标引用，滚动时不计算全局矩形；点击时读取当前布局，适用于所有材质。
    val cardCoordinates = remember { object { var value: LayoutCoordinates? = null } }
    val coverCoordinates = remember { object { var value: LayoutCoordinates? = null } }
    val infoCoordinates = remember { object { var value: LayoutCoordinates? = null } }
    val nativeCardSnapshot = rememberNativeVideoCardSnapshotController(
        video.bvid, enabled = sourceCaptureEnabled,
    )
    // 透明横卡的圆角属于封面，不能再叠加整行外框裁剪；有底板的紧凑卡保留原形状。
    val overrideShape = cardCornerRadiusDp?.let { AppShapes.customContainer(it.dp) }
    val cardShape = if (compactPartition) overrideShape ?: AppShapes.container(ContainerLevel.Card)
        else androidx.compose.ui.graphics.RectangleShape
    val cardCornerDp = if (compactPartition) cardCornerRadiusDp?.dp ?: AppShapes.containerCornerDp(ContainerLevel.Card) else 0.dp
    val coverCornerDp = cardCornerRadiusDp?.dp ?: AppShapes.mediaCoverCornerDp(
        if (compactPartition) ContainerLevel.Card else ContainerLevel.MediaCover,
    )
    val coverRequestSpec = remember(densityValue, useLowQualityCover, coverAspectRatio) {
        resolveHomeCoverRequestSpec(
            cardWidthDp = HORIZONTAL_VIDEO_CARD_COVER_WIDTH_DP.toFloat(),
            density = densityValue,
            useLowQualityCover = useLowQualityCover,
            coverAspectRatio = coverAspectRatio,
        )
    }
    val official43State = rememberOfficial43CoverState(video, coverRequestSpec)
    val coverVideo = video.withOfficial43CoverState(official43State)
    val stationaryCoverUrl = remember(coverVideo.pic, coverVideo.pic43, coverRequestSpec) {
        val raw = if (coverRequestSpec.preferOfficial43Cover) {
            coverVideo.pic43.ifBlank { coverVideo.pic }
        } else {
            coverVideo.pic
        }
        coverRequestSpec.resolveUrl(raw)
    }
    val stationaryCoverCacheKey = remember(stationaryCoverUrl, coverRequestSpec) {
        "${stationaryCoverUrl}_${coverRequestSpec.cacheKeySuffix}"
    }
    val coverRequest = remember(context, stationaryCoverUrl, stationaryCoverCacheKey, coverRequestSpec) {
        ImageRequest.Builder(context)
            .data(stationaryCoverUrl)
            .size(coverRequestSpec.widthPx, coverRequestSpec.heightPx)
            .homeCoverDecodePolicy()
            .crossfade(false)
            .memoryCacheKey(stationaryCoverCacheKey)
            .diskCacheKey(stationaryCoverCacheKey)
            .build()
    }
    val continueNavigation: () -> Unit = navigate@{
        if (currentIdentity.value !== clickIdentity) return@navigate
        val owner = CardPositionManager.lastClickedVideoPixelOwner
        if (sharedTransitionEnabled && !transitionEnabled && owner != null) {
            forcedTransitionOwner = owner
            clickScope.launch {
                withFrameNanos { }
                withFrameNanos { }
                if (currentIdentity.value !== clickIdentity ||
                    !CardPositionManager.isActiveVideoCardPixelOwner(owner) ||
                    CardPositionManager.isVideoNavigationDebounceActive()
                ) {
                    if (forcedTransitionOwner === owner) forcedTransitionOwner = null
                    return@launch
                }
                latestOnClick.value()
            }
        } else {
            latestOnClick.value()
        }
    }
    val triggerClick by rememberUpdatedState(appActionWithFeedback {
        if (CardPositionManager.isVideoNavigationDebounceActive()) {
            // 防抖窗口内的点击注定被导航层拒绝；不得覆写在飞转场的全局记录与冻结像素。
            return@appActionWithFeedback
        }
        val coordinates = cardCoordinates.value?.takeIf { it.isAttached }
            ?: run {
                // 无可用来源时直接打开，不能等待另一张卡的共享边界。
                latestOnClick.value()
                return@appActionWithFeedback
            }
        val bounds = coordinates.videoCardSourceBoundsInRoot()
        val sourceCoverBounds = coverCoordinates.value
            ?.takeIf { it.isAttached }?.videoCardSourceBoundsInRoot()
        CardPositionManager.recordVideoCardPosition(
            bvid = video.bvid,
            sourceRoute = sourceRoute,
            bounds = bounds,
            screenWidth = screenWidthPx,
            screenHeight = screenHeightPx,
            density = density.density,
            sourceCornerDp = cardCornerDp.value.roundToInt(),
            coverBounds = sourceCoverBounds,
            sourceLayout = VideoCardSourceLayout.SIDE_BY_SIDE,
            infoBounds = infoCoordinates.value?.takeIf { it.isAttached }?.videoCardSourceBoundsInRoot(),
            sourceChromeSnapshot = VideoCardSourceChromeSnapshot(
                title = video.title,
                ownerName = if (replaceOwnerWithPublishTime) publishTimeText else video.owner.name,
                ownerFaceUrl = video.owner.face,
                recommendationReason = video.recommendationReason,
                viewText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.view.toLong()),
                danmakuText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.danmaku.toLong()),
                durationText = FormatUtils.formatDuration(video.duration),
                followed = isFollowing || video.isFollowed,
                // Single-column paints play/danmaku in the info column (not on cover only).
                infoPresentation = com.android.purebilibili.core.ui.transition
                    .resolveVideoCardSourceInfoPresentation(
                        publishTimeText = if (replaceOwnerWithPublishTime) "" else publishTimeText,
                        showStatsInInfo = true,
                        showOverflowMenu = onMoreClick != null || trailingContent != null,
                    ),
                coverPresentation = VideoCardSourceCoverPresentation(
                    cornerRadiusDp = coverCornerDp.value,
                    showDurationOnCover = durationStyle !=
                        com.android.purebilibili.core.store.HomeDurationStyle.HIDDEN,
                ),
                coverUrl = stationaryCoverUrl,
                coverCacheKey = stationaryCoverCacheKey,
                coverDecodeWidthPx = coverRequestSpec.widthPx,
                coverDecodeHeightPx = coverRequestSpec.heightPx,
            ),
        )
        nativeCardSnapshot.captureThen(continueNavigation)
    })
    val moreHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.MENUS)
    HorizontalVideoCardFrame(
        plainHorizontal = !compactPartition,
        fillInfoHeight = true,
        compactPartition = compactPartition,
        coverAspectRatio = coverAspectRatio,
        coverShapeOverride = overrideShape,
        modifier = modifier
            .padding(vertical = if (compactPartition) 0.dp else HORIZONTAL_VIDEO_CARD_VERTICAL_PADDING_DP.dp)
            .then(cardVisibility.observerModifier)
            .adaptiveCardHoverEffect(shape = cardShape)
            .onPlaced { coordinates ->
                cardCoordinates.value = coordinates
            }
            .videoCardSourceAnchor(
                video.bvid,
                cardShape,
                landingStyle = NavigationReturnLandingStyle.VIDEO_CARD,
                sourceLayout = VideoCardSourceLayout.SIDE_BY_SIDE,
            )
            .then(nativeCardSnapshot.modifier)
            .clip(cardShape)
            .then(
                if (transparentCardBackground || !compactPartition) Modifier else Modifier.wallpaperAwareMediaCardBackground(
                    AppSurfaceTokens.videoCardContainer(
                        glassEnabled = LocalHomeCardDynamicTintEnabled.current || LocalHomeCardFrostedGlassEnabled.current,
                    ),
                    cardShape,
                )
            )
            .appCombinedClickable(
                onClick = triggerClick,
                onLongClick = if (isLongPressEnabled) onLongClick else null,
            ),
        coverModifier = Modifier
            .adaptiveExternalTextDragSource(
                label = video.bvid.ifBlank { "BiliPai" },
                textProvider = { buildVideoDragShareText(video.bvid, video.title) },
                previewTitleProvider = { video.title.ifBlank { video.bvid } },
            )
            .onPlaced { coordinates ->
            coverCoordinates.value = coordinates
        },
        infoModifier = Modifier.onPlaced { coordinates ->
            infoCoordinates.value = coordinates
        },
        coverOverlayModifier = nativeCardSnapshot.coverOverlayModifier,
        coverContent = {
            com.android.purebilibili.core.ui.components.PageAwareAsyncImage(
                dimInDarkTheme = true,
                loadingAllowed = com.android.purebilibili.feature.home.LocalHomeCardCoverLoadingAllowed.current
                    ?: com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed.current,
                model = coverRequest,
                contentDescription = null,
                contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(coverAspectRatio),
                modifier = Modifier.fillMaxSize(),
            )
        },
        coverOverlayContent = {
            VideoCardStatusBadges(
                video = video,
                premiumBadgeLabel = premiumBadgeLabel,
                modifier = Modifier.align(Alignment.TopEnd).padding(AppSpacingTokens.ExtraSmall),
            )
            if (historyProgressState.showProgressBar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(MediaContrastPalette.Foreground.copy(alpha = 0.24f)),
                )
                if (historyProgressState.progressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(historyProgressState.progressFraction)
                            .height(2.dp)
                            .background(resolveVideoCardHistoryProgressBarColor(AppContentColors.accent())),
                    )
                }
            }
            if (durationStyle == com.android.purebilibili.core.store.HomeDurationStyle.HIDDEN) {
                return@HorizontalVideoCardFrame
            }
            VideoCardCoverDurationText(
                text = FormatUtils.formatDuration(video.duration),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        start = 6.dp,
                        end = 6.dp,
                        bottom = if (historyProgressState.showProgressBar) 8.dp else 6.dp,
                    ),
            )
        },
        infoContent = {
            val titleMaxLines = videoCardTitleMaxLines()
            val titleMinLines = if (compactPartition) 1 else minOf(2, titleMaxLines)
            val titleOverflow = videoCardTitleOverflow()
            val titleColor = AppContentColors.primaryText()
            if (highlightedTitle != null) {
                AppText(
                    text = highlightedTitle,
                    modifier = Modifier.fillMaxWidth(),
                    style = contentTypography.title,
                    maxLines = titleMaxLines,
                    minLines = titleMinLines,
                    overflow = titleOverflow,
                    color = titleColor,
                )
            } else {
                AppText(
                    text = video.title,
                    modifier = Modifier.fillMaxWidth(),
                    style = contentTypography.title,
                    maxLines = titleMaxLines,
                    minLines = titleMinLines,
                    overflow = titleOverflow,
                    color = titleColor,
                )
            }
        },
        supportingContent = {
            val metadataColors = resolveHomeVideoCardMetadataColors(
                onSurfaceColor = AppContentColors.primaryText(),
                onSurfaceVariantColor = AppContentColors.secondaryText(),
            )
            if (replaceOwnerWithPublishTime) {
                AppText(
                    text = publishTimeText.ifBlank { " " },
                    style = contentTypography.author,
                    color = metadataColors.publishTimeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (compactPartition) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    if (publishTimeText.isNotBlank()) {
                        AppText(
                            text = publishTimeText + "  ",
                            style = contentTypography.author,
                            color = metadataColors.publishTimeColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 96.dp),
                        )
                    }
                    UpBadgeName(
                        name = video.owner.name,
                        nameLeadingContent = if (isFollowing || video.isFollowed || video.recommendationReason.isNotBlank()) {
                            {
                                VideoOwnerInlineBadges(
                                    recommendationReason = video.recommendationReason,
                                    followed = isFollowing || video.isFollowed,
                                    textStyle = contentTypography.coverBadge,
                                )
                            }
                        } else null,
                        leadingContent = if (com.android.purebilibili.core.ui.LocalUpBadgeVisibility.current.showAvatars && video.owner.face.isNotBlank()) {
                            {
                                val avatarRequest = remember(context, video.owner.face) {
                                    ImageRequest.Builder(context)
                                        .data(FormatUtils.fixImageUrl(video.owner.face))
                                        .size(64, 64)
                                        .precision(coil3.size.Precision.INEXACT)
                                        .crossfade(false)
                                        .build()
                                }
                                PageAwareAsyncImage(
                                    model = avatarRequest,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(16.dp).clip(CircleShape),
                                )
                            }
                        } else null,
                        nameStyle = contentTypography.author,
                        nameColor = metadataColors.upNameColor,
                        badgeTextColor = metadataColors.upBadgeTextColor,
                        badgeBorderColor = metadataColors.upBadgeTextColor.copy(alpha = 0.4f),
                        showUpBadge = showUpBadge,
                        spacing = 2.dp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (publishTimeText.isNotBlank()) {
                    AppText(
                        text = "$publishTimeText  ",
                        style = contentTypography.author,
                        color = metadataColors.publishTimeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 96.dp),
                    )
                }
                UpBadgeName(
                    name = video.owner.name,
                    leadingContent = if (
                        com.android.purebilibili.core.ui.LocalUpBadgeVisibility.current.showAvatars &&
                        video.owner.face.isNotBlank()
                    ) {
                        {
                            val avatarRequest = remember(context, video.owner.face) {
                                ImageRequest.Builder(context)
                                    .data(FormatUtils.fixImageUrl(video.owner.face))
                                    .size(64, 64)
                                    .precision(coil3.size.Precision.INEXACT)
                                    .crossfade(false)
                                    .build()
                            }
                            PageAwareAsyncImage(
                                model = avatarRequest,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            )
                        }
                    } else {
                        null
                    },
                    nameLeadingContent = if (isFollowing || video.isFollowed || video.recommendationReason.isNotBlank()) {
                        {
                            VideoOwnerInlineBadges(
                                recommendationReason = video.recommendationReason,
                                followed = isFollowing || video.isFollowed,
                                textStyle = contentTypography.coverBadge,
                            )
                        }
                    } else {
                        null
                    },
                    nameStyle = contentTypography.author,
                    nameColor = metadataColors.upNameColor,
                    badgeTextColor = metadataColors.upBadgeTextColor,
                    badgeBorderColor = metadataColors.upBadgeTextColor.copy(alpha = 0.4f),
                    showUpBadge = showUpBadge,
                        spacing = 2.dp,
                    // The info column is a single horizontal-card row; keep the owner on one
                    // measured line so a long name cannot grow past the cover bounds.
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalVideoStatRow(
                playText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.view.toLong()),
                danmakuText = com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.danmaku.toLong()),
                contentColor = metadataColors.statColor,
            )
        },
        trailingContent = when {
            trailingContent != null -> {
                {
                    trailingContent()
                }
            }
            onMoreClick != null -> {
                {
                    Box(
                        modifier = Modifier
                            .size(29.dp)
                            .systemGestureExclusion()
                            .clip(CircleShape)
                            .let { mod ->
                                val moreActionsDesc = stringResource(R.string.w8h_more_actions)
                                mod.semantics { contentDescription = moreActionsDesc }
                            }
                            .appActionClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                moreHaptic(HapticType.LIGHT)
                                onMoreClick()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = null,
                            tint = AppContentColors.secondaryText(),
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
            else -> null
        },
    )
}
