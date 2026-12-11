package com.android.purebilibili.feature.home.components.cards

import androidx.compose.ui.res.stringResource
import com.android.purebilibili.R
import com.android.purebilibili.core.ui.transition.NavigationReturnLandingStyle
import com.android.purebilibili.core.ui.common.copyPlainTextToClipboard
import com.android.purebilibili.core.ui.components.VideoStatusBadges
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.ClientAiSummaryIcon
import com.android.purebilibili.core.ui.rememberAppDownloadIcon
import com.android.purebilibili.feature.download.BatchDownloadReportDialog
import com.android.purebilibili.feature.download.FeedBatchDownloadModalHost
import com.android.purebilibili.feature.download.FeedBatchDownloadReport
import com.android.purebilibili.feature.download.FeedDownloadVideo
import com.android.purebilibili.feature.download.summarizeBatchDownloadQueueResult
import com.android.purebilibili.feature.download.supportsBatchVideoDownload


import android.os.Build
import coil3.request.crossfade
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.videoOnlineCountIcon

import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.AppAlertDialog
import com.android.purebilibili.core.ui.components.AppDropdownMenu
import com.android.purebilibili.core.ui.components.AppGlassMenuSource
import com.android.purebilibili.core.ui.components.AppDropdownMenuItem
import com.android.purebilibili.core.ui.components.appGlassMenuSource
import com.android.purebilibili.core.ui.components.rememberAppGlassMenuSource
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppTextButton

import com.android.purebilibili.core.ui.MediaContrastPalette

import com.android.purebilibili.core.ui.components.appActionClickable
import com.android.purebilibili.core.ui.components.appActionWithFeedback
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import com.android.purebilibili.core.ui.wallpaper.sharedGlobalWallpaperBackground
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.android.purebilibili.core.store.HomeWallpaperEffectMode
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale
import com.android.purebilibili.feature.home.LocalHomeCardCoverLoadingAllowed
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import com.android.purebilibili.core.ui.components.LocalPageImageLoadingAllowed
import com.android.purebilibili.core.util.homeCoverDecodePolicy
import coil3.request.ImageRequest
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.rememberHapticFeedback
import com.android.purebilibili.core.util.animateEnter
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.core.ui.transition.videoCardSourceBoundsInRoot
import com.android.purebilibili.core.ui.transition.VideoCardSourceChromeSnapshot
import com.android.purebilibili.core.ui.transition.VideoCardSourceCoverPresentation
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.data.model.VideoCardStatsTexts
import com.android.purebilibili.data.model.resolveVideoCardStatsTexts
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.plugin.rememberSponsorFeedBadgeLabel
import com.android.purebilibili.data.repository.VideoRepository
import com.android.purebilibili.core.theme.BiliPink
import com.android.purebilibili.core.store.HomeCardBadgeEffectMode
import com.android.purebilibili.core.store.HomeCardInfoGlassMode
import com.android.purebilibili.core.store.HomeDurationStyle
import com.android.purebilibili.core.ui.LocalWallpaperHazeState
import com.android.purebilibili.core.ui.blur.BlurSurfaceType
import com.android.purebilibili.core.ui.performance.isLowBlurBudgetForced
import com.android.purebilibili.core.ui.blur.unifiedBlur
import com.android.purebilibili.core.util.HapticType
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import com.android.purebilibili.core.ui.components.appVerticalScroll as verticalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope.OverlayClip
import androidx.compose.animation.core.tween
import com.android.purebilibili.core.ui.LocalSharedTransitionScope
import com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope
import com.android.purebilibili.core.ui.LocalSharedTransitionEnabled
import com.android.purebilibili.core.ui.transition.videoCardSourceCaptureEnabled
import com.android.purebilibili.core.ui.videoCardTitleMaxLines
import com.android.purebilibili.core.ui.videoCardTitleOverflow
import com.android.purebilibili.core.ui.motion.appLongPressAnticipation
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.AppSurfaceTokens
import com.android.purebilibili.core.ui.FeedContentTypography
import com.android.purebilibili.core.ui.feedContentTypography
import com.android.purebilibili.feature.home.LocalHomeWallpaperBackdrop
import com.android.purebilibili.core.ui.wallpaper.LocalGlobalWallpaperBackdropSource
import com.android.purebilibili.feature.home.LocalHomeWallpaperBackdropReady
import com.android.purebilibili.feature.home.LocalHomeWallpaperIsStatic
import com.android.purebilibili.feature.home.LocalHomeWallpaperViewport
import com.android.purebilibili.feature.home.LocalHomeWallpaperCoordinates
import com.android.purebilibili.feature.home.HomeCoverRequestSpec
import com.android.purebilibili.feature.home.resolveHomeCoverImageSource
import com.android.purebilibili.core.ui.ContainerLevel
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick as semanticClick
import androidx.compose.material.icons.outlined.OpenInNew
import com.android.purebilibili.core.ui.adaptive.MotionTier
import com.android.purebilibili.core.ui.adaptive.adaptiveCardHoverEffect
import com.android.purebilibili.core.ui.adaptive.adaptiveExternalTextDragSource
import com.android.purebilibili.core.ui.adaptive.buildVideoDragShareText
import com.android.purebilibili.core.ui.adaptive.onSecondaryClick
import com.android.purebilibili.core.util.LocalAppWindowAdaptiveInfo
import com.android.purebilibili.feature.video.VideoActivityLauncher
import com.android.purebilibili.core.ui.components.UpBadgeName
import com.android.purebilibili.core.ui.components.resolveUpStatsText
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.core.ui.transition.LocalMiuixVideoCardTransitionState
import kotlinx.coroutines.launch
import com.android.purebilibili.core.ui.transition.recordNativeVideoCardLayer
import com.android.purebilibili.core.ui.transition.videoCardSourceAnchor
import com.android.purebilibili.core.ui.transition.LocalClickToPlayEnabled
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.VideoSharedTransitionVisualSpec
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.resolveVideoSharedCoverCacheKey
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionOwnership
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionPlaybackIntent
import com.android.purebilibili.core.ui.transition.resolveVideoSharedTransitionVisualSpec
import com.android.purebilibili.core.store.SettingsManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedBoundsResizeMode
import com.android.purebilibili.core.ui.transition.shouldEnableVideoCoverSharedTransition
import com.android.purebilibili.core.ui.transition.videoCoverSharedElementKey
import com.android.purebilibili.core.ui.transition.videoSharedElementBoundsTransformSpec
import com.android.purebilibili.feature.home.resolveHomeCardEnterAnimationEnabledAtMount
import com.android.purebilibili.feature.home.resolveHomeCardInfoSurfaceAppearance
import com.android.purebilibili.feature.home.resolveHomeCardWallpaperSurfaceMode
import com.android.purebilibili.feature.home.HomeCardInfoSurfaceAppearance
import com.android.purebilibili.feature.home.HomeCardWallpaperSurfaceMode
import com.android.purebilibili.feature.home.HomeGlassPillStyle
import com.android.purebilibili.feature.home.HomeGlassResolvedColors
import com.android.purebilibili.feature.home.resolveHomeGlassCoverPillBaseColor
import com.android.purebilibili.feature.home.resolveHomeGlassPillStyle
import com.android.purebilibili.core.player.PlaybackProgressManager
//  [预览播放] 相关引用已移除

import kotlin.math.roundToInt
import com.android.purebilibili.core.ui.AppStatusPillAction
import com.android.purebilibili.core.ui.AppStatusPillBus

private val VideoCardCoverScrimBrush = Brush.verticalGradient(
    colors = listOf(
        Color.Transparent,
        MediaContrastPalette.Scrim.copy(alpha = 0.3f),
        MediaContrastPalette.Scrim.copy(alpha = 0.78f),
    )
)

internal fun shouldOpenLongPressMenu(
    hasPreviewAction: Boolean,
    hasMenuAction: Boolean
): Boolean = !hasPreviewAction && hasMenuAction

internal fun resolveVideoCardMenuOffset(
    rootBoundsInRoot: androidx.compose.ui.geometry.Rect?,
    anchorBoundsInRoot: androidx.compose.ui.geometry.Rect?,
    density: Float,
    pressOffsetInAnchorPx: Offset? = null
): DpOffset {
    if (rootBoundsInRoot == null || anchorBoundsInRoot == null || density <= 0f) {
        return DpOffset.Zero
    }

    val anchorPointInRoot = if (pressOffsetInAnchorPx != null) {
        Offset(
            x = anchorBoundsInRoot.left + pressOffsetInAnchorPx.x,
            y = anchorBoundsInRoot.top + pressOffsetInAnchorPx.y
        )
    } else {
        Offset(
            x = anchorBoundsInRoot.left,
            y = anchorBoundsInRoot.bottom
        )
    }

    val localX = (anchorPointInRoot.x - rootBoundsInRoot.left).coerceAtLeast(0f)
    val localY = (anchorPointInRoot.y - rootBoundsInRoot.top).coerceAtLeast(0f)
    return DpOffset(
        x = (localX / density).dp,
        y = (localY / density).dp
    )
}

internal fun resolveVideoCardCoverCacheKey(
    video: VideoItem,
    useLowQualityCover: Boolean,
    requestSpec: HomeCoverRequestSpec? = null,
): String {
    val normalizedIdentity = video.bvid.trim().ifEmpty {
        video.pic.trim().ifEmpty {
            "fallback_${video.id.coerceAtLeast(0L)}_${video.cid.coerceAtLeast(0L)}_${video.title.hashCode()}"
        }
    }
    val baseKey = resolveVideoSharedCoverCacheKey(normalizedIdentity, useLowQualityCover)
    // The same video may have distinct feed and archive cover assets.
    return requestSpec?.let { "$baseKey|${video.pic.trim()}|${it.cacheKeySuffix}" } ?: baseKey
}

private data class VideoCardPillColors(
    val cover: HomeGlassResolvedColors,
    val emphasizedCover: HomeGlassResolvedColors,
    val inline: HomeGlassResolvedColors
)

private data class VideoCardSharedTransitionSpecs(
    val motion: VideoSharedTransitionMotionSpec,
    val visual: VideoSharedTransitionVisualSpec
)

private data class VideoCardScreenMetrics(
    val widthPx: Float,
    val heightPx: Float,
    val density: Float
)

internal data class HomeVideoCardMetadataColors(
    val upNameColor: Color,
    val upMetaColor: Color,
    val upBadgeTextColor: Color,
    val upBadgeBackgroundColor: Color,
    val publishTimeColor: Color
)

internal fun resolveHomeVideoCardMetadataColors(
    onSurfaceColor: Color,
    onSurfaceVariantColor: Color,
): HomeVideoCardMetadataColors {
    return HomeVideoCardMetadataColors(
        // 作者信息降为次级语义色，让标题保持卡片内的第一视觉层级。
        upNameColor = onSurfaceVariantColor,
        upMetaColor = onSurfaceColor.copy(alpha = 0.82f),
        upBadgeTextColor = onSurfaceColor.copy(alpha = 0.68f),
        upBadgeBackgroundColor = onSurfaceColor.copy(alpha = 0.10f),
        publishTimeColor = onSurfaceColor.copy(alpha = 0.72f)
    )
}

private fun resolveVideoCardMetadataModifier(
    trailingActionCount: Int
): Modifier {
    return Modifier
        .fillMaxWidth()
        .then(
            if (trailingActionCount > 0) {
                // 菜单叠放在卡片右下角，文字只保留行尾间隔，不按触控尺寸扣除整列宽度。
                Modifier.padding(end = 10.dp * trailingActionCount)
            } else {
                Modifier
            }
        )
}

private fun resolveVideoCardMetadataRowModifier(): Modifier = Modifier.fillMaxWidth()

@Composable
private fun VideoCardOwnerMetadata(
    video: VideoItem,
    isFollowing: Boolean,
    showUpBadge: Boolean,
    showUpAvatar: Boolean,
    upFollowerCount: Int?,
    upVideoCount: Int?,
    compactCardWidth: Boolean,
    infoBadgeStyle: HomeVideoBadgeStyle,
    inlinePillColors: HomeGlassResolvedColors,
    metadataColors: HomeVideoCardMetadataColors,
    onUpClick: ((Long) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val contentTypography = feedContentTypography()
    val openUpSpace = com.android.purebilibili.core.ui.LocalVideoCardOpenUpSpace.current
    val upClickMid = video.owner.mid.takeIf { openUpSpace && it > 0L && onUpClick != null }
    val ownerModifier = modifier
        .fillMaxWidth()
        .then(
            if (upClickMid != null) {
                Modifier.appActionClickable { onUpClick?.invoke(upClickMid) }
            } else {
                Modifier
            }
        )

    val lfmtUpCtx = androidx.compose.ui.platform.LocalContext.current
    UpBadgeName(
        name = video.owner.name,
        metaText = resolveUpStatsText(
            followerCount = upFollowerCount,
            videoCount = upVideoCount
        ) { com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtUpCtx, it) },
        nameLeadingContent = if (isFollowing || video.isFollowed || video.recommendationReason.isNotBlank()) {
            {
                VideoOwnerInlineBadges(
                    recommendationReason = video.recommendationReason,
                    followed = isFollowing || video.isFollowed,
                    textStyle = contentTypography.coverBadge,
                    compactCardWidth = compactCardWidth,
                    useGlassFollowedPill = infoBadgeStyle == HomeVideoBadgeStyle.GLASS,
                    glassContainerColor = inlinePillColors.containerColor,
                    glassBorderColor = inlinePillColors.borderColor,
                )
            }
        } else {
            null
        },
        leadingContent = if (showUpAvatar && video.owner.face.isNotEmpty()) {
            {
                val avatarContext = LocalContext.current
                val face = video.owner.face
                val avatarRequest = remember(avatarContext, face) {
                    ImageRequest.Builder(avatarContext)
                        .data(FormatUtils.fixImageUrl(face))
                        .crossfade(100)
                        .size(32, 32)
                        .memoryCacheKey("avatar_${face.hashCode()}")
                        .build()
                }
                PageAwareAsyncImage(
                    model = avatarRequest,
                    contentDescription = null,
                    modifier = Modifier
                        .size(AppSpacingTokens.Medium + AppSpacingTokens.Micro)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop
                )
            }
        } else {
            null
        },
        nameStyle = contentTypography.author,
        nameColor = metadataColors.upNameColor,
        metaColor = metadataColors.upMetaColor,
        badgeTextColor = metadataColors.upBadgeTextColor,
        badgeBackgroundColor = metadataColors.upBadgeBackgroundColor,
        // 行尾间隔由外层元信息布局统一预留，名称不重复扣除宽度。
        nameEndPadding = 0.dp,
        spacing = 2.dp,
        showUpBadge = showUpBadge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        metaMaxLines = Int.MAX_VALUE,
        metaOverflow = TextOverflow.Visible,
        modifier = ownerModifier
    )
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun VideoCardDurationPublishRow(
    durationText: String,
    publishTimeText: String,
    emphasizePublishTime: Boolean,
    publishTimeColor: Color,
    topSpacing: Dp,
    singleLine: Boolean = false,
    modifier: Modifier = Modifier,
    reserveTextLine: Boolean = false,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
) {
    val hasText = durationText.isNotBlank() || publishTimeText.isNotBlank()
    if (!hasText && trailingContent == null && !reserveTextLine) return
    val contentTypography = feedContentTypography()

    Spacer(modifier = Modifier.height(topSpacing))
    if (trailingContent != null) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasText) {
                AppText(
                    text = listOf(publishTimeText, durationText).filter { it.isNotBlank() }.joinToString(" · "),
                    style = contentTypography.statistic,
                    color = publishTimeColor,
                    maxLines = if (singleLine) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            trailingContent()
        }
        return
    }
    if (singleLine) {
        AppText(
            text = listOf(publishTimeText, durationText).filter { it.isNotBlank() }.joinToString(" · "),
            modifier = modifier,
            style = contentTypography.statistic,
            color = publishTimeColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro),
        verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.Micro)
    ) {
        if (publishTimeText.isNotBlank()) {
            VideoCardPublishTime(
                text = publishTimeText,
                emphasized = emphasizePublishTime,
                color = publishTimeColor,
                modifier = Modifier.wrapContentWidth(),
            )
        }

        if (durationText.isNotBlank()) {
            AppText(
                text = durationText,
                color = AppContentColors.secondaryText(),
                style = contentTypography.statistic.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible
            )
        }
    }
}

@Composable
private fun VideoCardPublishTime(
    text: String,
    emphasized: Boolean,
    color: Color,
    modifier: Modifier,
) {
    val contentTypography = feedContentTypography()
    if (emphasized) {
        AppSurface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
            shape = AppShapes.container(ContainerLevel.Pill),
            modifier = modifier
        ) {
            AppText(
                text = text,
                style = contentTypography.statistic.copy(fontWeight = FontWeight.Medium),
                color = color.copy(alpha = 0.92f),
                softWrap = true,
                overflow = TextOverflow.Visible,
                modifier = Modifier.padding(horizontal = AppSpacingTokens.Small, vertical = AppSpacingTokens.ExtraSmall - AppSpacingTokens.Micro / 2)
            )
        }
    } else {
        AppText(
            text = text,
            style = contentTypography.statistic,
            color = color,
            softWrap = true,
            overflow = TextOverflow.Visible,
            modifier = modifier
        )
    }
}

private fun resolveVideoCardPillColors(
    glassEnabled: Boolean,
    blurEnabled: Boolean,
    inlineBaseColor: Color
): VideoCardPillColors {
    val coverBaseColor = resolveHomeGlassCoverPillBaseColor()
    return VideoCardPillColors(
        cover = resolveVideoCardPillColors(
            style = resolveHomeGlassPillStyle(
                glassEnabled = glassEnabled,
                blurEnabled = blurEnabled,
                emphasized = false
            ),
            baseColor = coverBaseColor
        ),
        emphasizedCover = resolveVideoCardPillColors(
            style = resolveHomeGlassPillStyle(
                glassEnabled = glassEnabled,
                blurEnabled = blurEnabled,
                emphasized = true
            ),
            baseColor = coverBaseColor
        ),
        inline = resolveVideoCardPillColors(
            style = resolveHomeGlassPillStyle(
                glassEnabled = glassEnabled,
                blurEnabled = blurEnabled,
                emphasized = false
            ),
            baseColor = inlineBaseColor
        )
    )
}

private fun resolveVideoCardPillColors(
    style: HomeGlassPillStyle,
    baseColor: Color
): HomeGlassResolvedColors {
    return HomeGlassResolvedColors(
        containerColor = baseColor.copy(alpha = style.containerAlpha),
        borderColor = MediaContrastPalette.Foreground.copy(alpha = style.borderAlpha),
        highlightColor = MediaContrastPalette.Foreground.copy(alpha = style.highlightAlpha)
    )
}

@Immutable
internal data class VideoCardStyleConfig(
    val animationEnabled: Boolean = true,
    val motionTier: MotionTier = MotionTier.Normal,
    val transitionEnabled: Boolean = false,
    val sharedElementSourceRoute: String? = null,
    val isReturningFromVideoDetail: Boolean = false,
    val isQuickReturningFromVideoDetail: Boolean = false,
    val scrollLiteModeEnabled: Boolean = false,
    val showPublishTime: Boolean = false,
    val replaceOwnerWithPublishTime: Boolean = false,
    val isDataSaverActive: Boolean = false,
    val preferLowQualityCover: Boolean = false,
    val coverRequestSpec: HomeCoverRequestSpec? = null,
    val glassEnabled: Boolean = true,
    val blurEnabled: Boolean = true,
    val compactStatsOnCover: Boolean = false,
    val showCoverGlassBadges: Boolean = false,
    val showInfoGlassBadges: Boolean = false,
    val badgeEffectMode: HomeCardBadgeEffectMode = HomeCardBadgeEffectMode.OFF,
    val infoGlassMode: HomeCardInfoGlassMode = HomeCardInfoGlassMode.OFF,
    val wallpaperTintEnabled: Boolean = false,
    val wallpaperEffectMode: HomeWallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
    val showUpBadge: Boolean? = null,
    val showUpAvatar: Boolean? = null,
    val homeDurationStyle: HomeDurationStyle = HomeDurationStyle.OUTSIDE_COVER,
    val coverAspectRatio: Float = 16f / 10f,
    val compactMetadata: Boolean = true,
    val titleMinLines: Int = 2,
    val titleMaxLines: Int = 2,
    val regularGridMetadata: Boolean = false,
    val compactCornerFooter: Boolean = false,
    val bottomAlignedMetadata: Boolean = false,
    val showOnlineCount: Boolean = false,
    val dismissMenuText: String = com.android.purebilibili.feature.home.w11HomeStr(R.string.w11_not_interested, "不感兴趣"),
    val singleColumn: Boolean = false,
    val cardWidthDp: Float? = null,
    val cardCornerRadiusDp: Int? = null,
)

/**
 *  官方 B 站风格视频卡片
 * 采用与 Bilibili 官方 App 一致的设计：
 * - 封面比例由首页卡片样式统一配置
 * - 左下角：播放量 + 弹幕数
 * - 右下角：时长
 * - 标题：2行
 * - 底部：「已关注」标签 + UP主名称
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun ElegantVideoCard(
    video: VideoItem,
    index: Int,
    refreshKey: Long = 0L,
    isFollowing: Boolean = false,  //  是否已关注该 UP 主
    animationEnabled: Boolean = true,   //  卡片进场动画开关
    motionTier: MotionTier = MotionTier.Normal,
    transitionEnabled: Boolean = false, //  卡片过渡动画开关
    sharedElementSourceRoute: String? = null,
    isReturningFromVideoDetail: Boolean = false,
    isQuickReturningFromVideoDetail: Boolean = false,
    scrollLiteModeEnabled: Boolean = false,
    showPublishTime: Boolean = false,   //  是否显示发布时间（搜索结果用）
    isDataSaverActive: Boolean = false, // 🚀 [性能优化] 从父级传入，避免每个卡片重复计算
    preferLowQualityCover: Boolean = false,
    coverRequestSpec: HomeCoverRequestSpec? = null,
    glassEnabled: Boolean = true,
    blurEnabled: Boolean = true,
    compactStatsOnCover: Boolean = false, // 播放/弹幕默认位于信息区
    showCoverGlassBadges: Boolean = false,
    showInfoGlassBadges: Boolean = false,
    badgeEffectMode: HomeCardBadgeEffectMode = HomeCardBadgeEffectMode.OFF,
    infoGlassMode: HomeCardInfoGlassMode = HomeCardInfoGlassMode.OFF,
    wallpaperTintEnabled: Boolean = false,
    wallpaperEffectMode: HomeWallpaperEffectMode = HomeWallpaperEffectMode.SOFT_BLUR,
    showUpBadge: Boolean? = null,
    showUpAvatar: Boolean? = null,
    homeDurationStyle: HomeDurationStyle = HomeDurationStyle.OUTSIDE_COVER,
    // All video cards follow the selected ratio; callers can explicitly override artwork geometry.
    coverAspectRatio: Float = com.android.purebilibili.core.ui.videoCardCoverAspectRatio(),
    compactMetadata: Boolean = true,
    titleMinLines: Int = 2,
    titleMaxLines: Int = 2,
    // Home's regular grid bounds metadata to rows; other lists retain wrapping metadata.
    regularGridMetadata: Boolean = false,
    compactCornerFooter: Boolean = false,
    // Only equal-height rows should consume spare height; carousels remain content-sized.
    bottomAlignedMetadata: Boolean = false,
    highlightedTitle: AnnotatedString? = null,
    showOnlineCount: Boolean = false,
    upFollowerCount: Int? = null,
    upVideoCount: Int? = null,
    onDismiss: (() -> Unit)? = null,    //  [新增] 删除/过滤回调（长按触发）
    onWatchLater: (() -> Unit)? = null,  //  [新增] 稍后再看回调
    onUnfavorite: (() -> Unit)? = null,  //  [新增] 取消收藏回调
    dismissMenuText: String = stringResource(R.string.w8h_not_interested), //  [新增] 自定义长按菜单删除文案
    onLongClick: ((VideoItem) -> Unit)? = null, // [Feature] Long Press Preview
    onUpClick: ((Long) -> Unit)? = null,
    singleColumn: Boolean = false,
    cardWidthDp: Float? = null,
    modifier: Modifier = Modifier,
    onClick: (String, Long) -> Unit
) {
    ElegantVideoCard(
        video = video,
        index = index,
        styleConfig = VideoCardStyleConfig(
            animationEnabled = animationEnabled,
            motionTier = motionTier,
            transitionEnabled = transitionEnabled,
            sharedElementSourceRoute = sharedElementSourceRoute,
            isReturningFromVideoDetail = isReturningFromVideoDetail,
            isQuickReturningFromVideoDetail = isQuickReturningFromVideoDetail,
            scrollLiteModeEnabled = scrollLiteModeEnabled,
            showPublishTime = showPublishTime,
            isDataSaverActive = isDataSaverActive,
            preferLowQualityCover = preferLowQualityCover,
            coverRequestSpec = coverRequestSpec,
            glassEnabled = glassEnabled,
            blurEnabled = blurEnabled,
            compactStatsOnCover = compactStatsOnCover,
            showCoverGlassBadges = showCoverGlassBadges,
            showInfoGlassBadges = showInfoGlassBadges,
            badgeEffectMode = badgeEffectMode,
            infoGlassMode = infoGlassMode,
            wallpaperTintEnabled = wallpaperTintEnabled,
            wallpaperEffectMode = wallpaperEffectMode,
            showUpBadge = showUpBadge,
            showUpAvatar = showUpAvatar,
            homeDurationStyle = homeDurationStyle,
            coverAspectRatio = coverAspectRatio,
            compactMetadata = compactMetadata,
            titleMinLines = titleMinLines,
            titleMaxLines = titleMaxLines,
            regularGridMetadata = regularGridMetadata,
            compactCornerFooter = compactCornerFooter,
            bottomAlignedMetadata = bottomAlignedMetadata,
            showOnlineCount = showOnlineCount,
            dismissMenuText = dismissMenuText,
            singleColumn = singleColumn,
            cardWidthDp = cardWidthDp,
        ),
        refreshKey = refreshKey,
        isFollowing = isFollowing,
        highlightedTitle = highlightedTitle,
        upFollowerCount = upFollowerCount,
        upVideoCount = upVideoCount,
        onDismiss = onDismiss,
        onWatchLater = onWatchLater,
        onUnfavorite = onUnfavorite,
        onLongClick = onLongClick,
        onUpClick = onUpClick,
        modifier = modifier,
        onClick = onClick,
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun ElegantVideoCard(
    video: VideoItem,
    index: Int,
    styleConfig: VideoCardStyleConfig,
    refreshKey: Long = 0L,
    isFollowing: Boolean = false,
    highlightedTitle: AnnotatedString? = null,
    upFollowerCount: Int? = null,
    upVideoCount: Int? = null,
    onDismiss: (() -> Unit)? = null,
    onWatchLater: (() -> Unit)? = null,
    onUnfavorite: (() -> Unit)? = null,
    onLongClick: ((VideoItem) -> Unit)? = null,
    onUpClick: ((Long) -> Unit)? = null,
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
    val showPublishTime = styleConfig.showPublishTime
    val replaceOwnerWithPublishTime = styleConfig.replaceOwnerWithPublishTime
    val isDataSaverActive = styleConfig.isDataSaverActive
    val preferLowQualityCover = styleConfig.preferLowQualityCover
    val coverRequestSpec = styleConfig.coverRequestSpec
    val coverAspectRatio = styleConfig.coverAspectRatio
    val compactMetadata = styleConfig.compactMetadata
    val titleMinLines = styleConfig.titleMinLines
    val titleMaxLines = styleConfig.titleMaxLines
    val regularGridMetadata = styleConfig.regularGridMetadata
    val compactCornerFooter = styleConfig.compactCornerFooter
    val bottomAlignedMetadata = styleConfig.bottomAlignedMetadata
    val showOnlineCount = styleConfig.showOnlineCount
    val dismissMenuText = styleConfig.dismissMenuText
    val singleColumn = styleConfig.singleColumn
    val cardWidthDp = styleConfig.cardWidthDp
    val cardCornerRadiusDp = styleConfig.cardCornerRadiusDp
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val globalCardWallpaperVisible = isGlobalWallpaperVisibleForHomeCard()
    val resolvedWallpaperTintEnabled = styleConfig.wallpaperTintEnabled || globalCardWallpaperVisible
    val isLongPressEnabled = com.android.purebilibili.core.ui.LocalVideoCardLongPressEnabled.current
    // 单列窗口菜单与网格下拉菜单共用操作及对话框。
    val context = LocalContext.current
    val sponsorStatusLabel = rememberSponsorFeedBadgeLabel(video.bvid)
    var showBlockDialog by remember(video.bvid) { mutableStateOf(false) }
    var aiSummaryState by remember(video.bvid, video.cid) { mutableStateOf<VideoCardAiSummaryState?>(null) }
    var pendingDownloadVideos by remember(video.bvid) { mutableStateOf<List<FeedDownloadVideo>?>(null) }
    var pendingDownloadReport by remember(video.bvid) { mutableStateOf<FeedBatchDownloadReport?>(null) }
    val launchAiSummary: () -> Unit = {
        if (aiSummaryState?.loading != true && video.cid > 0L && video.bvid.isNotBlank()) {
            aiSummaryState = VideoCardAiSummaryState()
        }
    }
    val downloadVideo = { pendingDownloadVideos = listOf(FeedDownloadVideo(video.bvid, video.title)) }
    val openBlockDialog = { showBlockDialog = true }
    VideoCardActionDialogs(
        video = video,
        showBlockDialog = showBlockDialog,
        aiSummaryState = aiSummaryState,
        pendingDownloadVideos = pendingDownloadVideos,
        pendingDownloadReport = pendingDownloadReport,
        onDismissBlock = { showBlockDialog = false },
        onDismissDownload = { pendingDownloadVideos = null },
        onDownloadReport = { pendingDownloadReport = it },
        onDismissDownloadReport = { pendingDownloadReport = null },
    )

    if (singleColumn) {
        SingleColumnVideoCard(
            video = video,
            styleConfig = styleConfig,
            modifier = modifier,
            isFollowing = isFollowing,
            highlightedTitle = highlightedTitle,
            isLongPressEnabled = isLongPressEnabled,
            onLongClick = onLongClick,
            onClick = onClick,
            onUpClick = onUpClick,
            onDismiss = onDismiss,
            onWatchLater = onWatchLater,
            onUnfavorite = onUnfavorite,
            onDownloadVideo = downloadVideo,
            launchAiSummary = launchAiSummary,
            onBlockAuthor = openBlockDialog,
        )
        return
    }
    val haptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.MENUS)
    val longPressHaptic = rememberHapticFeedback(com.android.purebilibili.core.ui.AppHapticScene.LONG_PRESS)
    val contentTypography = feedContentTypography()
    val playbackProgressManager = remember(context) {
        PlaybackProgressManager.getInstance(context)
    }

    val cardCornerRadius = cardCornerRadiusDp?.dp ?: AppShapes.containerCornerDp(ContainerLevel.Card)
    val durationBadgeStyle = remember { resolveVideoCardDurationBadgeVisualStyle() }
    // 统计文案组合规则已下沉 core-data（resolveVideoCardStatsTexts），与 TV 卡片共用同一实现。
    val cardTexts = remember(video.duration, video.stat.view, video.stat.reply, video.stat.danmaku, video.progress) {
        resolveVideoCardStatsTexts(video)
    }
    val durationText = cardTexts.durationText
    val primaryStatText = cardTexts.primaryStatText
    val secondaryStatText = cardTexts.secondaryStatText
    val durationBadgeMinWidth = remember(durationText) {
        resolveVideoCardDurationBadgeMinWidthDp(
            durationText = durationText,
            style = durationBadgeStyle
        ).dp
    }
    // 时长作为统计行 pill（闹钟图标 + 文本）时的最小宽度预算，供封面统计行自适应让位。
    val durationStatMinWidthDp = remember(durationText) {
        resolveVideoCardDurationStatMinWidthDp(durationText)
    }
    val visualEnv = rememberVideoCardVisualEnv(
        video = video,
        styleConfig = styleConfig,
        refreshKey = refreshKey,
        playbackProgressManager = playbackProgressManager,
        globalCardWallpaperVisible = globalCardWallpaperVisible,
        resolvedWallpaperTintEnabled = resolvedWallpaperTintEnabled,
    )
    val showDurationOnCover = visualEnv.showDurationOnCover
    val coverOverlayTextStyle = visualEnv.coverOverlayTextStyle
    val showDurationOutside = visualEnv.showDurationOutside
    val badgeEffectVisual = visualEnv.badgeEffectVisual
    val coverPillColors = visualEnv.coverPillColors
    val inlinePillColors = visualEnv.inlinePillColors
    val isDarkCardTheme = visualEnv.isDarkCardTheme
    val wallpaperPalette = visualEnv.wallpaperPalette
    val homeCardDynamicTintEnabled = visualEnv.homeCardDynamicTintEnabled
    val homeCardFrostedGlassEnabled = visualEnv.homeCardFrostedGlassEnabled
    val useCardEffectSurface = visualEnv.useCardEffectSurface
    val cachedWallpaperBlur = visualEnv.cachedWallpaperBlur
    val useRealtimeWallpaperBackdrop = visualEnv.useRealtimeWallpaperBackdrop
    val infoLayoutCoordinates = visualEnv.infoLayoutCoordinates
    val nonHomeCardYFraction = visualEnv.nonHomeCardYFraction
    val infoSurfaceAppearance = visualEnv.infoSurfaceAppearance
    val useRealtimeInfoHaze = visualEnv.useRealtimeInfoHaze
    val hasWallpaperInfoBlur = visualEnv.hasWallpaperInfoBlur
    val useWallpaperInfoBacking = visualEnv.useWallpaperInfoBacking
    val scrollLitePolicy = visualEnv.scrollLitePolicy
    val badgeStylePolicy = visualEnv.badgeStylePolicy
    val showHistoryProgressBar = visualEnv.showHistoryProgressBar
    val historyProgressFraction = visualEnv.historyProgressFraction
    val historyProgressBarColor = visualEnv.historyProgressBarColor
    val coverOverlayBottomLayout = visualEnv.coverOverlayBottomLayout

    // No popup anchor or menu content is composed until the first open.
    var menuState by remember(video.bvid, video.cid) { mutableStateOf<VideoCardMenuState?>(null) }
    //  [新增] 确认对话框状态
    var showUnfavoriteDialog by remember { mutableStateOf(false) }

    val coverContentScale = resolveHomeFeedCoverContentScale(coverAspectRatio)
    val useLowQualityCover = isDataSaverActive && preferLowQualityCover
    val coverCacheKey: String
    val coverUrl: String
    val premiumBadgeLabel: String?
    // Cover identity does not depend on playback progress or live statistics. Keep unrelated
    // VideoItem updates from rebuilding the cover URL/cache key on the UI thread.
    remember(
        video.bvid,
        video.id,
        video.cid,
        video.title,
        video.pic,
        video.rights,
        video.isChargingArc,
        video.isUpowerExclusive,
        video.isUpowerExclusiveWithQa,
        video.elecArcType,
        video.chargingPay,
        useLowQualityCover,
        coverRequestSpec,
    ) {
        val source = resolveHomeCoverImageSource(video, useLowQualityCover, coverRequestSpec)
        Triple(
            source.cacheKey,
            source.url,
            resolveVideoPremiumBadgeLabel(video)
        )
    }.let { (cache, url, badge) ->
        coverCacheKey = cache
        coverUrl = url
        premiumBadgeLabel = badge
    }
    val cardVisibility = rememberVideoCardVisibility(video.bvid, video.cid)
    val homeCardScrolling = LocalHomeCardScrolling.current
    val cardVisibleInWindow = cardVisibility.visible
    val surfaceTints = rememberVideoCardSurfaceTints(
        coverCacheKey = coverCacheKey,
        scrollLiteModeEnabled = scrollLiteModeEnabled,
        cardVisibleInWindow = cardVisibleInWindow,
        resolvedWallpaperTintEnabled = resolvedWallpaperTintEnabled,
        visualEnv = visualEnv,
    )
    val useCoverInfoBlur = surfaceTints.useCoverInfoBlur
    val coverSurfaceState = surfaceTints.coverSurfaceState
    val coverSurface = surfaceTints.coverSurface
    val infoBaseContainerColor = surfaceTints.infoBaseContainerColor
    val coverPlate = surfaceTints.coverPlate
    val wallpaperSurfacePalette = surfaceTints.wallpaperSurfacePalette
    val neutralWallpaperPlate = surfaceTints.neutralWallpaperPlate
    val adaptiveContentColors = surfaceTints.adaptiveContentColors
    fun currentCoverPlate(): Color = surfaceTints.currentCoverPlate()
    var measuredCoverSize by remember(coverCacheKey) {
        mutableStateOf(androidx.compose.ui.unit.IntSize.Zero)
    }
    val coverReturnPrefetchAllowed = LocalPageImageLoadingAllowed.current && cardVisibleInWindow
    RegisterVisibleHomeCover(
        allowed = coverReturnPrefetchAllowed,
        bvid = video.bvid,
        url = coverUrl,
        cacheKey = coverCacheKey,
        widthPx = coverRequestSpec?.widthPx ?: measuredCoverSize.width,
        heightPx = coverRequestSpec?.heightPx ?: measuredCoverSize.height,
    )
    val onlineCount = rememberVideoCardOnlineCount(
        video = video,
        showOnlineCount = showOnlineCount,
        isVisibleInWindow = cardVisibleInWindow,
    )
    val publishTimeSourceText = rememberVideoCardPublishTimeText(
        video,
        showPublishTime || replaceOwnerWithPublishTime,
        cardVisibleInWindow,
    )
    val publishTimeRowText = if (replaceOwnerWithPublishTime) "" else publishTimeSourceText
    val emphasizePublishTime = false

    //  获取屏幕尺寸用于计算归一化坐标
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenMetrics = remember(
        configuration.screenWidthDp,
        configuration.screenHeightDp,
        density
    ) {
        VideoCardScreenMetrics(
            widthPx = with(density) { configuration.screenWidthDp.dp.toPx() },
            heightPx = with(density) { configuration.screenHeightDp.dp.toPx() },
            density = density.density
        )
    }
    val resolvedCardWidthDp = remember(cardWidthDp, screenMetrics.widthPx, screenMetrics.density) {
        cardWidthDp ?: ((screenMetrics.widthPx / screenMetrics.density - (AppSpacingTokens.Medium.value * 2f)) / 2f)
    }
    val compactStatsAvailableWidthDp = remember(resolvedCardWidthDp) {
        (resolvedCardWidthDp - (AppSpacingTokens.Small.value * 2f)).coerceAtLeast(0f)
    }

    //  记录卡片位置（非 Compose State，避免滚动时触发高频重组）
    //  [性能优化] 存储 LayoutCoordinates 引用而非 Rect，boundsInRoot() 仅在交互时惰性计算，
    //  避免滚动期间每帧 4 次坐标树遍历开销。
    val cardCoordsRef = remember { object { var value: LayoutCoordinates? = null } }
    val nativeCardCoordsRef = remember { object { var value: LayoutCoordinates? = null } }
    val sharedSourceInstanceId = rememberSaveable(video.bvid) {
        CardPositionManager.newVideoCardSourceInstanceId()
    }
    val coverCoordsRef = remember { object { var value: LayoutCoordinates? = null } }
    // 封面位置只在绘制或点击时读取，不随列表滚动通过全局布局回调回写 snapshot 状态。
    fun currentCoverYFraction(): Float {
        nonHomeCardYFraction?.let { return it.floatValue }
        val coordinates = coverCoordsRef.value?.takeIf { it.isAttached }
        return if (coordinates != null && screenMetrics.heightPx > 0f) {
            (coordinates.positionInRoot().y / screenMetrics.heightPx).coerceIn(0f, 1f)
        } else 0.5f
    }
    val titleCoordsRef = remember { object { var value: LayoutCoordinates? = null } }
    val menuButtonCoordsRef = remember { object { var value: LayoutCoordinates? = null } }
    val localSharedElementSourceRoute = LocalVideoCardSharedElementSourceRoute.current
    val effectiveSharedElementSourceRoute = remember(sharedElementSourceRoute, localSharedElementSourceRoute) {
        sharedElementSourceRoute ?: localSharedElementSourceRoute
    }

    // ⋮ 抬手点击后由按钮源图层形变展开，手指从按钮起滑时交给列表。
    // 长按入口（pressOffset 非空）不接此 source，继续走按点锚点。原生路径不读取。
    val hasOverflowMenu = onDismiss != null || onWatchLater != null
    // Native menus need neither a source layer nor glass press/capture machinery.
    val overflowMenuSource = if (hasOverflowMenu &&
        com.android.purebilibili.core.ui.components.appGlassMenuAvailable()
    ) rememberAppGlassMenuSource() else null
    val openDismissMenu: (LayoutCoordinates?, Offset?) -> Unit = { anchorCoords, pressOffset ->
        val offset = resolveVideoCardMenuOffset(
            rootBoundsInRoot = cardCoordsRef.value?.takeIf { it.isAttached }?.boundsInRoot(),
            anchorBoundsInRoot = anchorCoords?.takeIf { it.isAttached }?.boundsInRoot(),
            density = screenMetrics.density,
            pressOffsetInAnchorPx = pressOffset
        )
        // 按钮入口 pressOffset 为 null：玻璃菜单从 ⋮ 源控件形变展开；长按走按点锚点。
        menuState = VideoCardMenuState(offset, fromOverflowButton = pressOffset == null)
    }
    val hasTrailingCardAction = onUnfavorite != null || hasOverflowMenu
    // 所有列表仅在输入准备期间或持有当前导航源身份时挂载转场图层。
    // 玻璃、MD3 和 Miuix 共用来源交接，材质与布局仍由各自分支决定。
    val sourceEnabled = transitionEnabled && videoCardSourceCaptureEnabled()
    val sourceInteraction = remember(video.bvid, video.cid, effectiveSharedElementSourceRoute) {
        VideoCardSourceInteraction()
    }
    val sourcePreparationAllowed by rememberUpdatedState(
        sourceEnabled && LocalPageImageLoadingAllowed.current && cardVisibleInWindow &&
            com.android.purebilibili.core.ui.rememberVisualWorkActive() &&
            LocalHomeCardScrolling.current?.value != true
    )
    val prepareCardTransition = sourceEnabled && (
        (sourcePreparationAllowed && sourceInteraction.preparing) ||
            isVideoCardSharedReturnTarget(
                bvid = video.bvid,
                sourceRoute = effectiveSharedElementSourceRoute,
                lastClickedVideoSourceKey = CardPositionManager.lastClickedVideoSourceKey,
            ) && isVideoCardSharedSourceInstanceOwner(
                sharedSourceInstanceId, CardPositionManager.lastClickedVideoSourceInstanceId,
            )
    )
    val captureState = if (prepareCardTransition) rememberVideoCardCaptureState(video.bvid) else null
    val wholeCardCaptureScope = if (prepareCardTransition) rememberCoroutineScope() else null

    // 玻璃底色显式选择材质分支，原生卡片不借用玻璃透明度或布局参数。
    fun resolvedInfoBackingColor(yFraction: Float): Color =
        if (useWallpaperInfoBacking && wallpaperPalette != null) {
            interpolateWallpaperColor(wallpaperPalette, yFraction).copy(alpha = 1f)
        } else {
            infoBaseContainerColor.copy(alpha = 1f)
        }

    val triggerCardClick by rememberUpdatedState(appActionWithFeedback {
        if (CardPositionManager.isVideoNavigationDebounceActive()) {
            // 防抖窗口内的点击注定被导航层拒绝；不得覆写在飞转场的全局记录与冻结像素。
            return@appActionWithFeedback
        }
        recordVideoCardClickSnapshot(
            lfmtContext = lfmtContext,
            video = video,
            effectiveSharedElementSourceRoute = effectiveSharedElementSourceRoute,
            sharedSourceInstanceId = sharedSourceInstanceId,
            cardCoords = cardCoordsRef.value,
            coverCoords = coverCoordsRef.value,
            nativeCardCoords = nativeCardCoordsRef.value,
            infoCoords = infoLayoutCoordinates.value,
            screenMetrics = screenMetrics,
            cardCornerRadius = cardCornerRadius,
            primaryStatText = primaryStatText,
            secondaryStatText = secondaryStatText,
            onlineCount = onlineCount,
            durationText = durationText,
            showDurationOnCover = showDurationOnCover,
            showDurationOutside = showDurationOutside,
            durationBadgeMinWidth = durationBadgeMinWidth,
            durationStatMinWidthDp = durationStatMinWidthDp,
            useCardEffectSurface = useCardEffectSurface,
            resolvedWallpaperTintEnabled = resolvedWallpaperTintEnabled,
            useCoverInfoBlur = useCoverInfoBlur,
            homeCardDynamicTintEnabled = homeCardDynamicTintEnabled,
            homeCardFrostedGlassEnabled = homeCardFrostedGlassEnabled,
            isDataSaverActive = isDataSaverActive,
            isDarkCardTheme = isDarkCardTheme,
            wallpaperPalette = wallpaperPalette,
            wallpaperSurfacePalette = wallpaperSurfacePalette,
            infoBaseContainerColor = infoBaseContainerColor,
            neutralWallpaperPlate = neutralWallpaperPlate,
            currentCoverYFraction = ::currentCoverYFraction,
            resolvedInfoBackingColor = ::resolvedInfoBackingColor,
            currentCoverPlate = ::currentCoverPlate,
            replaceOwnerWithPublishTime = replaceOwnerWithPublishTime,
            publishTimeSourceText = publishTimeSourceText,
            publishTimeRowText = publishTimeRowText,
            isFollowing = isFollowing,
            showSecondaryStatsRow = scrollLitePolicy.showSecondaryStatsRow,
            showCompactStatsOnCover = scrollLitePolicy.showCompactStatsOnCover,
            showCoverGradientMask = scrollLitePolicy.showCoverGradientMask,
            showHistoryProgressBar = scrollLitePolicy.showHistoryProgressBar && showHistoryProgressBar,
            historyProgressFraction = historyProgressFraction,
            hasOverflowMenu = hasOverflowMenu,
            regularGridMetadata = regularGridMetadata,
            showOnlineCount = showOnlineCount,
            coverContentScale = coverContentScale,
            useGlassStats = badgeStylePolicy.coverStyle == HomeVideoBadgeStyle.GLASS,
            premiumBadgeLabel = premiumBadgeLabel,
            coverUrl = coverUrl,
            coverCacheKey = coverCacheKey,
            coverRequestSpec = coverRequestSpec,
            captureState = captureState,
            wholeCardCaptureScope = wholeCardCaptureScope,
        )
        onClick(video.bvid, video.cid)
    })
    val requestCardClick by rememberUpdatedState {
        if (sourceEnabled) {
            if (!CardPositionManager.isVideoNavigationDebounceActive()) {
                sourceInteraction.requestClick()
            }
        } else {
            triggerCardClick()
        }
    }
    if (sourceInteraction.preparing) {
        VideoCardPreparedClickEffect(
            interaction = sourceInteraction,
            capture = captureState,
            allowed = sourceEnabled && sourcePreparationAllowed,
            onClick = { triggerCardClick() },
        )
    }
    val homeCardTransitionAtMount = LocalHomeCardTransitionRunning.current
    val enterAnimationEnabledAtMount = remember(video.bvid) {
        resolveHomeCardEnterAnimationEnabledAtMount(
            baseAnimationEnabled = animationEnabled,
            // Mount-only sampling must not subscribe every neighboring card to transition changes.
            isReturningFromDetail = isReturningFromVideoDetail ||
                Snapshot.withoutReadObservation { homeCardTransitionAtMount?.value == true },
            isSwitchingCategory = CardPositionManager.isSwitchingCategory,
            // Read only at mount: stopping a scroll must not replay skipped entrances.
            isScrollInProgress = scrollLiteModeEnabled ||
                Snapshot.withoutReadObservation { homeCardScrolling?.value == true }
        )
    }
    val coordinateEnterWithTransition = remember(animationEnabled, transitionEnabled) {
        animationEnabled && transitionEnabled
    }
    val adaptiveHoverShape = if (cardCornerRadiusDp != null) {
        AppShapes.customContainer(cardCornerRadius)
    } else {
        AppShapes.container(ContainerLevel.Card)
    }
    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .fillMaxWidth()
            .videoCardSourceAnchor(
                video.bvid,
                adaptiveHoverShape,
                landingStyle = NavigationReturnLandingStyle.VIDEO_CARD,
                sourceLayout = VideoCardSourceLayout.STACKED,
            )
            .then(cardVisibility.observerModifier)
            .adaptiveCardHoverEffect(shape = adaptiveHoverShape)
            .appLongPressAnticipation(enabled = isLongPressEnabled && onLongClick != null)
            // 进场动画：挂载门控已含滚动/返回/切分类；与过渡并存时仅淡入不改几何
            .animateEnter(
                index = index,
                key = Unit,
                animationEnabled = enterAnimationEnabledAtMount,
                motionTier = motionTier,
                coordinateWithSharedTransition = coordinateEnterWithTransition
            )
            //  [新增] 记录卡片位置（仅存引用，boundsInRoot() 在交互时惰性计算）
            .onPlaced { coordinates ->
                cardCoordsRef.value = coordinates
            }
    ) {
        val effectiveTransitionEnabled = prepareCardTransition
        val sharedTransitionState = rememberVideoCardSharedTransitionState(
            videoBvid = video.bvid,
            effectiveSharedElementSourceRoute = effectiveSharedElementSourceRoute,
            effectiveTransitionEnabled = effectiveTransitionEnabled,
            cardCornerRadius = cardCornerRadius,
            isReturningFromVideoDetail = isReturningFromVideoDetail,
            isQuickReturningFromVideoDetail = isQuickReturningFromVideoDetail,
            sourceEnabled = sourceEnabled,
            sourcePreparing = sourceInteraction.preparing,
            sharedSourceInstanceId = sharedSourceInstanceId,
            coverUrl = coverUrl,
            coverCacheKey = coverCacheKey,
        )
        val homeSharedTransitionMotionSpec = sharedTransitionState.homeSharedTransitionMotionSpec
        val useCardShellSharedBounds = sharedTransitionState.useCardShellSharedBounds
        val coverCrossfadeEnabled = sharedTransitionState.coverCrossfadeEnabled
        val requestCoverUrl = sharedTransitionState.requestCoverUrl
        val requestCoverCacheKey = sharedTransitionState.requestCoverCacheKey
        val cardShellShape = adaptiveHoverShape
        // sharedBounds 与卡片底色拆开：
        // - 外层 Box 量尺寸 + 画 surface（只在源布局层，不进 overlay）
        // - 内层 Column 挂 sharedBounds（封面/标题等，无 solid fill）
        // 若把 cardContainer 画进 sharedBounds，预测返回时会盖住详情壳实时视频 → 大黑块。
        Box(
            propagateMinConstraints = true,
            modifier = Modifier
                .fillMaxWidth()
                .recordNativeVideoCardLayer(
                    layer = captureState?.cardLayer,
                    freezeProvider = {
                        captureState?.freezeCard() == true
                    },
                    bvid = video.bvid,
                    sourceRoute = effectiveSharedElementSourceRoute,
                    enabled = effectiveTransitionEnabled,
                    landingFeedbackEnabled = true,
                    onRecorded = captureState?.let { { it.onCardRecorded() } },
                )
                .onPlaced { nativeCardCoordsRef.value = it },
        ) {
            val cardShellBaseColor = if (useCardEffectSurface) {
                Color.Transparent
            } else {
                AppSurfaceTokens.videoCardContainer()
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(cardShellShape)
                    .background(cardShellBaseColor)
                    .videoCardShellReturnCoverAlpha(
                        enabled = useCardShellSharedBounds,
                        bvid = video.bvid,
                        sourceRoute = effectiveSharedElementSourceRoute,
                        isReturningFromDetail = isReturningFromVideoDetail,
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShellShape)
            ) {
                VideoCardCoverSection(
                    video = video,
                    cardCornerRadius = cardCornerRadius,
                    coverAspectRatio = coverAspectRatio,
                    coverSharedBoundsEnabled = sharedTransitionState.coverSharedBoundsEnabled,
                    effectiveSharedElementSourceRoute = effectiveSharedElementSourceRoute,
                    effectiveTransitionEnabled = effectiveTransitionEnabled,
                    homeSharedTransitionMotionSpec = homeSharedTransitionMotionSpec,
                    useCardShellSharedBounds = useCardShellSharedBounds,
                    isReturningFromVideoDetail = isReturningFromVideoDetail,
                    isLongPressEnabled = isLongPressEnabled,
                    onLongClick = onLongClick,
                    onDismiss = onDismiss,
                    onWatchLater = onWatchLater,
                    onUnfavorite = onUnfavorite,
                    longPressHaptic = longPressHaptic,
                    onShowUnfavoriteDialog = { showUnfavoriteDialog = true },
                    openDismissMenu = openDismissMenu,
                    requestCardClick = requestCardClick,
                    sourceEnabled = sourceEnabled,
                    sourcePreparationAllowed = sourcePreparationAllowed,
                    sourceInteraction = sourceInteraction,
                    coverCoordsProvider = { coverCoordsRef.value },
                    onCoverPlaced = { coverCoordsRef.value = it },
                    coverRequestSpec = coverRequestSpec,
                    onMeasuredCoverSize = { measuredCoverSize = it },
                    nonHomeCardYFraction = nonHomeCardYFraction,
                    screenHeightPx = screenMetrics.heightPx,
                    requestCoverUrl = requestCoverUrl,
                    requestCoverCacheKey = requestCoverCacheKey,
                    coverCacheKey = coverCacheKey,
                    coverContentScale = coverContentScale,
                    coverCrossfadeEnabled = coverCrossfadeEnabled,
                    coverSurfaceState = coverSurfaceState,
                    coverSurface = coverSurface,
                    homeCardDynamicTintEnabled = homeCardDynamicTintEnabled,
                    captureState = captureState,
                    sponsorStatusLabel = sponsorStatusLabel,
                    premiumBadgeLabel = premiumBadgeLabel,
                    showCoverGradientMask = scrollLitePolicy.showCoverGradientMask,
                    showHistoryProgressBar = scrollLitePolicy.showHistoryProgressBar && showHistoryProgressBar,
                    showCompactStatsOnCover = scrollLitePolicy.showCompactStatsOnCover,
                    coverOverlayBottomLayout = coverOverlayBottomLayout,
                    historyProgressFraction = historyProgressFraction,
                    historyProgressBarColor = historyProgressBarColor,
                    compactStatsAvailableWidthDp = compactStatsAvailableWidthDp,
                    cardTexts = cardTexts,
                    onlineCount = onlineCount,
                    showDurationOnCover = showDurationOnCover,
                    showDurationOutside = showDurationOutside,
                    durationBadgeMinWidth = durationBadgeMinWidth,
                    durationStatMinWidthDp = durationStatMinWidthDp,
                    coverBadgeStyle = badgeStylePolicy.coverStyle,
                    useRealtimeHaze = badgeEffectVisual.useRealtimeHaze,
                    coverPillColors = coverPillColors,
                    coverOverlayTextStyle = coverOverlayTextStyle,
                )

                VideoCardInfoSection(
                    video = video,
                    styleConfig = styleConfig,
                    cardCornerRadius = cardCornerRadius,
                    useCoverInfoBlur = useCoverInfoBlur,
                    useCardEffectSurface = useCardEffectSurface,
                    infoBaseContainerColor = infoBaseContainerColor,
                    isDarkCardTheme = isDarkCardTheme,
                    coverSurface = coverSurface,
                    coverPlateAlpha = coverPlate?.alpha ?: 1f,
                    currentCoverPlate = ::currentCoverPlate,
                    cachedWallpaperBlur = cachedWallpaperBlur,
                    globalCardWallpaperVisible = globalCardWallpaperVisible,
                    useRealtimeWallpaperBackdrop = useRealtimeWallpaperBackdrop,
                    useRealtimeInfoHaze = useRealtimeInfoHaze,
                    useWallpaperInfoBacking = useWallpaperInfoBacking,
                    hasWallpaperInfoBlur = hasWallpaperInfoBlur,
                    resolvedWallpaperTintEnabled = resolvedWallpaperTintEnabled,
                    wallpaperPalette = wallpaperPalette,
                    wallpaperSurfacePalette = wallpaperSurfacePalette,
                    neutralWallpaperPlate = neutralWallpaperPlate,
                    infoSurfaceAppearance = infoSurfaceAppearance,
                    infoLayoutCoordinates = infoLayoutCoordinates,
                    screenHeightPx = screenMetrics.heightPx,
                    homeCardDynamicTintEnabled = homeCardDynamicTintEnabled,
                    homeCardFrostedGlassEnabled = homeCardFrostedGlassEnabled,
                    isDataSaverActive = isDataSaverActive,
                    currentCoverYFraction = ::currentCoverYFraction,
                    resolvedInfoBackingColor = ::resolvedInfoBackingColor,
                    compactMetadata = compactMetadata,
                    bottomAlignedMetadata = bottomAlignedMetadata,
                    compactCornerFooter = compactCornerFooter,
                    showPublishTime = showPublishTime,
                    replaceOwnerWithPublishTime = replaceOwnerWithPublishTime,
                    showDurationOutside = showDurationOutside,
                    showCompactStatsOnCover = scrollLitePolicy.showCompactStatsOnCover,
                    showSecondaryStatsRowEnabled = scrollLitePolicy.showSecondaryStatsRow,
                    durationText = durationText,
                    publishTimeSourceText = publishTimeSourceText,
                    publishTimeRowText = publishTimeRowText,
                    emphasizePublishTime = emphasizePublishTime,
                    hasTrailingCardAction = hasTrailingCardAction,
                    hasOverflowMenu = hasOverflowMenu,
                    onUnfavorite = onUnfavorite,
                    onShowUnfavoriteDialog = { showUnfavoriteDialog = true },
                    openDismissMenu = openDismissMenu,
                    menuButtonCoordsProvider = { menuButtonCoordsRef.value },
                    onMenuButtonPlaced = { menuButtonCoordsRef.value = it },
                    overflowMenuSource = overflowMenuSource,
                    adaptiveContentColors = adaptiveContentColors,
                    contentTypography = contentTypography,
                    highlightedTitle = highlightedTitle,
                    titleMaxLines = titleMaxLines,
                    titleMinLines = titleMinLines,
                    cardTexts = cardTexts,
                    onlineCount = onlineCount,
                    infoBadgeStyle = badgeStylePolicy.infoStyle,
                    useRealtimeHaze = badgeEffectVisual.useRealtimeHaze,
                    inlinePillColors = inlinePillColors,
                    isFollowing = isFollowing,
                    upFollowerCount = upFollowerCount,
                    upVideoCount = upVideoCount,
                    onUpClick = onUpClick,
                    resolvedCardWidthDp = resolvedCardWidthDp,
                    useCardShellSharedBounds = useCardShellSharedBounds,
                    effectiveSharedElementSourceRoute = effectiveSharedElementSourceRoute,
                    isReturningFromVideoDetail = isReturningFromVideoDetail,
                    isQuickReturningFromVideoDetail = isQuickReturningFromVideoDetail,
                    isLongPressEnabled = isLongPressEnabled,
                    onLongClick = onLongClick,
                    onDismiss = onDismiss,
                    onWatchLater = onWatchLater,
                    longPressHaptic = longPressHaptic,
                    haptic = haptic,
                    coverCoordsProvider = { coverCoordsRef.value },
                    titleCoordsProvider = { titleCoordsRef.value },
                    onTitlePlaced = { titleCoordsRef.value = it },
                    sourceEnabled = sourceEnabled,
                    sourcePreparationAllowed = sourcePreparationAllowed,
                    sourceInteraction = sourceInteraction,
                    requestCardClick = requestCardClick,
                )
            }
        }

        VideoCardOverflowMenu(
            menuState = menuState,
            overflowMenuSource = overflowMenuSource,
            video = video,
            onWatchLater = onWatchLater,
            onUpClick = onUpClick,
            onDismiss = onDismiss,
            onUnfavorite = onUnfavorite,
            dismissMenuText = dismissMenuText,
            onDownloadVideo = downloadVideo,
            launchAiSummary = launchAiSummary,
            onConfirmUnfavorite = { showUnfavoriteDialog = true },
            onBlockAuthor = openBlockDialog,
        )
    }

    if (showUnfavoriteDialog) {
        VideoCardUnfavoriteDialog(
            onDismiss = { showUnfavoriteDialog = false },
            onConfirm = {
                showUnfavoriteDialog = false
                onUnfavorite?.invoke()
            },
        )
    }
}

private class VideoCardVisualEnv(
    val showDurationOnCover: Boolean,
    val coverOverlayTextStyle: TextStyle,
    val showDurationOutside: Boolean,
    val badgeEffectVisual: HomeCardBadgeEffectVisual,
    val coverPillColors: HomeGlassResolvedColors,
    val inlinePillColors: HomeGlassResolvedColors,
    val isDarkCardTheme: Boolean,
    val wallpaperPalette: WallpaperPalette?,
    val fixedCardBlur: Boolean,
    val homeCardDynamicTintEnabled: Boolean,
    val homeCardFrostedGlassEnabled: Boolean,
    val useCardEffectSurface: Boolean,
    val cachedWallpaperBlur: WallpaperBlurSample?,
    val useRealtimeWallpaperBackdrop: Boolean,
    val infoLayoutCoordinates: MutableState<LayoutCoordinates?>,
    val nonHomeCardYFraction: MutableFloatState?,
    val infoSurfaceAppearance: HomeCardInfoSurfaceAppearance,
    val useRealtimeInfoHaze: Boolean,
    val hasWallpaperInfoBlur: Boolean,
    val useWallpaperInfoBacking: Boolean,
    val scrollLitePolicy: VideoCardScrollLiteVisualPolicy,
    val badgeStylePolicy: HomeVideoGlassBadgeStylePolicy,
    val showHistoryProgressBar: Boolean,
    val historyProgressFraction: Float,
    val historyProgressBarColor: Color,
    val coverOverlayBottomLayout: VideoCardCoverOverlayBottomLayout,
)

@Composable
private fun rememberVideoCardVisualEnv(
    video: VideoItem,
    styleConfig: VideoCardStyleConfig,
    refreshKey: Long,
    playbackProgressManager: PlaybackProgressManager,
    globalCardWallpaperVisible: Boolean,
    resolvedWallpaperTintEnabled: Boolean,
): VideoCardVisualEnv {
    val glassEnabled = styleConfig.glassEnabled
    val blurEnabled = styleConfig.blurEnabled
    val isDataSaverActive = styleConfig.isDataSaverActive
    val compactStatsOnCover = styleConfig.compactStatsOnCover
    val showCoverGlassBadges = styleConfig.showCoverGlassBadges
    val showInfoGlassBadges = styleConfig.showInfoGlassBadges
    val badgeEffectMode = styleConfig.badgeEffectMode
    val infoGlassMode = styleConfig.infoGlassMode
    val wallpaperTintEnabled = styleConfig.wallpaperTintEnabled
    val wallpaperEffectMode = styleConfig.wallpaperEffectMode
    val homeDurationStyle = styleConfig.homeDurationStyle

    val globalWallpaperSource = LocalGlobalWallpaperBackdropSource.current
    val showDurationOnCover = homeDurationStyle == HomeDurationStyle.OVERLAY_TEXT_ONLY
    val coverOverlayTextShadow = remember { resolveVideoCardCoverOverlayTextShadow() }
    val coverOverlayTextStyle = remember(coverOverlayTextShadow) {
        TextStyle(shadow = coverOverlayTextShadow)
    }
    val showDurationOutside = homeDurationStyle == HomeDurationStyle.OUTSIDE_COVER
    val inlinePillBaseColor = AppSurfaceTokens.cardContainer()
    val wallpaperHazeState = LocalWallpaperHazeState.current
        ?: globalWallpaperSource?.takeIf { globalCardWallpaperVisible && it.isReady }?.backdrop
    val homeWallpaperBackdropReady = LocalHomeWallpaperBackdropReady.current ||
        (globalCardWallpaperVisible && globalWallpaperSource?.isReady == true)
    val homeWallpaperIsStatic = LocalHomeWallpaperIsStatic.current || globalCardWallpaperVisible
    val badgeEffectVisual = remember(badgeEffectMode, wallpaperHazeState != null) {
        resolveHomeCardBadgeEffectVisual(
            mode = badgeEffectMode,
            scrollLiteModeEnabled = false,
            hasHazeState = wallpaperHazeState != null
        )
    }
    val effectiveGlassEnabled = badgeEffectVisual.glassEnabled && glassEnabled
    val effectiveBlurEnabled = badgeEffectVisual.blurEnabled && blurEnabled
    val pillColors = remember(effectiveGlassEnabled, effectiveBlurEnabled, inlinePillBaseColor) {
        resolveVideoCardPillColors(
            glassEnabled = effectiveGlassEnabled,
            blurEnabled = effectiveBlurEnabled,
            inlineBaseColor = inlinePillBaseColor
        )
    }
    val isDarkCardTheme = AppSurfaceTokens.chromeBackground().luminance() < 0.5f
    val wallpaperPalette = LocalWallpaperPalette.current
    val fixedCardBlur = LocalHomeCardFixedBlurEnabled.current
    val homeCardDynamicTintEnabled = LocalHomeCardDynamicTintEnabled.current && !fixedCardBlur
    val homeCardFrostedGlassEnabled = LocalHomeCardFrostedGlassEnabled.current
    val useCardEffectSurface = homeCardDynamicTintEnabled || fixedCardBlur || homeCardFrostedGlassEnabled
    val lowBlurBudgetForced = isLowBlurBudgetForced()
    val homeWallpaperSurfaceMode = remember(
        homeCardDynamicTintEnabled,
        homeCardFrostedGlassEnabled,
        fixedCardBlur,
        resolvedWallpaperTintEnabled,
        homeWallpaperIsStatic,
        homeWallpaperBackdropReady,
        blurEnabled,
        isDataSaverActive,
        lowBlurBudgetForced,
        Build.VERSION.SDK_INT,
    ) {
        resolveHomeCardWallpaperSurfaceMode(
            dynamicTintEnabled = homeCardDynamicTintEnabled,
            frostedGlassEnabled = homeCardFrostedGlassEnabled || fixedCardBlur,
            wallpaperVisible = resolvedWallpaperTintEnabled,
            wallpaperIsStatic = homeWallpaperIsStatic,
            backdropReady = homeWallpaperBackdropReady,
            blurEnabled = blurEnabled,
            isDataSaverActive = isDataSaverActive,
            lowBlurBudgetForced = lowBlurBudgetForced,
            sdkInt = Build.VERSION.SDK_INT,
        )
    }
    // 仅首页的壁纸也可复用整窗底图，分屏尺寸不同时继续从首页自己的壁纸层采样。
    val homeWallpaperViewport = LocalHomeWallpaperViewport.current
    val cachedWallpaperBlur = wallpaperPalette?.blurredViewport?.takeIf { sample ->
        globalCardWallpaperVisible || (wallpaperTintEnabled && homeWallpaperIsStatic &&
            useCardEffectSurface && sample.viewport == homeWallpaperViewport)
    }
    // 固定模式只使用缓存的壁纸或封面高斯底图，滚动时无需逐卡实时模糊。
    val useRealtimeWallpaperBackdrop = !fixedCardBlur && cachedWallpaperBlur == null &&
        homeWallpaperSurfaceMode == HomeCardWallpaperSurfaceMode.REALTIME_FROSTED
    val infoLayoutCoordinates = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val homeScrollTickProvider = LocalHomeScrollTickProvider.current
    // 其他列表没有首页滚动驱动，继续用位置回调保持原有壁纸跟随行为。
    val nonHomeCardYFraction = if (homeScrollTickProvider == null && resolvedWallpaperTintEnabled) {
        remember { mutableFloatStateOf(0.5f) }
    } else null
    val infoSurfaceAppearance = remember(
        resolvedWallpaperTintEnabled,
        wallpaperEffectMode,
        isDarkCardTheme,
        isDataSaverActive,
        infoGlassMode,
        wallpaperHazeState != null,
        blurEnabled
    ) {
        resolveHomeCardInfoSurfaceAppearance(
            wallpaperTintEnabled = resolvedWallpaperTintEnabled,
            wallpaperEffectMode = wallpaperEffectMode,
            isDarkTheme = isDarkCardTheme,
            isDataSaverActive = isDataSaverActive,
            infoGlassMode = infoGlassMode,
            hasWallpaperHazeState = wallpaperHazeState != null,
            hasLayerBackdrop = false,
            blurEnabled = blurEnabled
        )
    }
    val useRealtimeInfoHaze = !fixedCardBlur && cachedWallpaperBlur == null && !useRealtimeWallpaperBackdrop &&
        homeCardFrostedGlassEnabled &&
        infoSurfaceAppearance.useRealtimeHaze && wallpaperHazeState != null &&
        !lowBlurBudgetForced && Build.VERSION.SDK_INT >= 31 &&
        com.android.purebilibili.core.ui.LocalAppThemeConfig.current.bottomBarBlurEnabled
    val hasWallpaperInfoBlur = cachedWallpaperBlur != null || useRealtimeWallpaperBackdrop || useRealtimeInfoHaze
    // 模糊不可用时，关闭动态取色的卡片必须保持中性实色，不能透出壁纸伪装成模糊。
    val useWallpaperInfoBacking = resolvedWallpaperTintEnabled &&
        (homeCardDynamicTintEnabled || hasWallpaperInfoBlur)
    val scrollLitePolicy = remember(compactStatsOnCover) {
        resolveVideoCardScrollLiteVisualPolicy(
            scrollLiteModeEnabled = false,
            compactStatsOnCover = compactStatsOnCover
        )
    }
    val badgeStylePolicy = remember(badgeEffectVisual, showCoverGlassBadges, showInfoGlassBadges) {
        HomeVideoGlassBadgeStylePolicy(
            coverStyle = if (showCoverGlassBadges) {
                badgeEffectVisual.coverStyle
            } else {
                HomeVideoBadgeStyle.PLAIN
            },
            infoStyle = if (showInfoGlassBadges) {
                badgeEffectVisual.infoStyle
            } else {
                HomeVideoBadgeStyle.PLAIN
            }
        )
    }
    val historyProgressState = remember(video.bvid, video.cid, video.view_at, video.duration, video.progress, refreshKey) {
        val localPositionMs = if (video.bvid.isNotBlank()) {
            playbackProgressManager.getCachedPosition(video.bvid, video.cid)
        } else {
            0L
        }
        resolveVideoCardHistoryProgressState(
            viewAt = video.view_at,
            durationSec = video.duration,
            progressSec = video.progress,
            localPositionMs = localPositionMs
        )
    }
    val showHistoryProgressBar = historyProgressState.showProgressBar
    val historyProgressFraction = historyProgressState.progressFraction
    val historyProgressBarColor = resolveVideoCardHistoryProgressBarColor(
        themePrimary = AppContentColors.accent()
    )
    val coverOverlayBottomLayout = remember(scrollLitePolicy.showHistoryProgressBar, showHistoryProgressBar) {
        resolveVideoCardCoverOverlayBottomLayout(
            showHistoryProgressBar = scrollLitePolicy.showHistoryProgressBar && showHistoryProgressBar
        )
    }
    return VideoCardVisualEnv(
        showDurationOnCover = showDurationOnCover,
        coverOverlayTextStyle = coverOverlayTextStyle,
        showDurationOutside = showDurationOutside,
        badgeEffectVisual = badgeEffectVisual,
        coverPillColors = pillColors.cover,
        inlinePillColors = pillColors.inline,
        isDarkCardTheme = isDarkCardTheme,
        wallpaperPalette = wallpaperPalette,
        fixedCardBlur = fixedCardBlur,
        homeCardDynamicTintEnabled = homeCardDynamicTintEnabled,
        homeCardFrostedGlassEnabled = homeCardFrostedGlassEnabled,
        useCardEffectSurface = useCardEffectSurface,
        cachedWallpaperBlur = cachedWallpaperBlur,
        useRealtimeWallpaperBackdrop = useRealtimeWallpaperBackdrop,
        infoLayoutCoordinates = infoLayoutCoordinates,
        nonHomeCardYFraction = nonHomeCardYFraction,
        infoSurfaceAppearance = infoSurfaceAppearance,
        useRealtimeInfoHaze = useRealtimeInfoHaze,
        hasWallpaperInfoBlur = hasWallpaperInfoBlur,
        useWallpaperInfoBacking = useWallpaperInfoBacking,
        scrollLitePolicy = scrollLitePolicy,
        badgeStylePolicy = badgeStylePolicy,
        showHistoryProgressBar = showHistoryProgressBar,
        historyProgressFraction = historyProgressFraction,
        historyProgressBarColor = historyProgressBarColor,
        coverOverlayBottomLayout = coverOverlayBottomLayout,
    )
}

private class VideoCardSurfaceTints(
    val useCoverInfoBlur: Boolean,
    val coverSurfaceState: MutableState<CoverCardSurface?>?,
    val coverSurface: CoverCardSurface?,
    val infoBaseContainerColor: Color,
    val coverPlate: Color?,
    val targetCoverPlate: Color,
    val animatedCoverPlate: State<Color>?,
    val wallpaperSurfacePalette: WallpaperPalette?,
    val neutralWallpaperPlate: Color,
    val adaptiveContentColors: VideoCardAdaptiveContentColors,
) {
    fun currentCoverPlate(): Color = animatedCoverPlate?.value ?: targetCoverPlate
}

@Composable
private fun rememberVideoCardSurfaceTints(
    coverCacheKey: String,
    scrollLiteModeEnabled: Boolean,
    cardVisibleInWindow: Boolean,
    resolvedWallpaperTintEnabled: Boolean,
    visualEnv: VideoCardVisualEnv,
): VideoCardSurfaceTints {
    val homeCardScrolling = LocalHomeCardScrolling.current
    val hasWallpaperInfoBlur = visualEnv.hasWallpaperInfoBlur
    val fixedCardBlur = visualEnv.fixedCardBlur
    val homeCardDynamicTintEnabled = visualEnv.homeCardDynamicTintEnabled
    val homeCardFrostedGlassEnabled = visualEnv.homeCardFrostedGlassEnabled
    val useCardEffectSurface = visualEnv.useCardEffectSurface
    val useWallpaperInfoBacking = visualEnv.useWallpaperInfoBacking
    val wallpaperPalette = visualEnv.wallpaperPalette
    val cachedWallpaperBlur = visualEnv.cachedWallpaperBlur
    val isDarkCardTheme = visualEnv.isDarkCardTheme

    val useCoverInfoBlur = !hasWallpaperInfoBlur &&
        (fixedCardBlur || (homeCardDynamicTintEnabled && !resolvedWallpaperTintEnabled))
    val coverSurfaceState = if (useCoverInfoBlur) {
        remember(coverCacheKey, homeCardDynamicTintEnabled) {
            mutableStateOf(VideoCardCoverColorStore.getCachedSurface(coverCacheKey, homeCardDynamicTintEnabled))
        }
    } else null
    val coverSurface = coverSurfaceState?.value
    val coverTint = coverSurface?.color
    val wallpaperColorBounds = cachedWallpaperBlur?.colorBounds
    val frostedForeground = if (isDarkCardTheme) Color.White else Color.Black
    val primaryText = AppContentColors.primaryText()
    val secondaryText = AppContentColors.secondaryText()
    // 固定模糊底图上加深文字本身，从而让整个信息区保留更多底图颜色。
    val defaultOnSurface = if (wallpaperColorBounds != null) {
        lerp(primaryText, frostedForeground, 0.24f).copy(alpha = 1f)
    } else primaryText
    val defaultOnSurfaceVariant = if (wallpaperColorBounds != null) {
        lerp(secondaryText, frostedForeground, 0.55f).copy(alpha = 1f)
    } else secondaryText
    val infoBaseContainerColor = AppSurfaceTokens.videoCardContainer(glassEnabled = useCardEffectSurface)
    val coverBlurReady = coverSurface != null
    val coverPlate = remember(
        coverTint, coverBlurReady, fixedCardBlur, infoBaseContainerColor, defaultOnSurface, defaultOnSurfaceVariant,
    ) {
        when {
            fixedCardBlur && coverBlurReady -> resolveNeutralFrostedCardTint(
                defaultContainerColor = infoBaseContainerColor,
                titleColor = defaultOnSurface,
                subtitleColor = defaultOnSurfaceVariant,
            )
            coverTint != null -> resolveCoverCardTint(
                coverColor = coverTint,
                defaultContainerColor = infoBaseContainerColor,
                titleColor = defaultOnSurface,
                subtitleColor = defaultOnSurfaceVariant,
                blurredCover = true,
            )
            else -> null
        }
    }
    val targetCoverPlate = coverPlate?.copy(alpha = 1f) ?: infoBaseContainerColor.copy(alpha = 0f)
    val animatedCoverPlate = if (useCoverInfoBlur) {
        val tintAnimation = remember(coverCacheKey, infoBaseContainerColor, fixedCardBlur) {
            androidx.compose.animation.Animatable(targetCoverPlate)
        }
        val needsTintTransition = Snapshot.withoutReadObservation { tintAnimation.value != targetCoverPlate }
        val tintMotionAllowed = if (needsTintTransition) {
            !scrollLiteModeEnabled && homeCardScrolling?.value != true &&
                cardVisibleInWindow && LocalPageImageLoadingAllowed.current && LocalWindowInfo.current.isWindowFocused &&
                com.android.purebilibili.core.ui.rememberVisualWorkActive() &&
                !com.android.purebilibili.core.ui.LocalSystemReduceMotion.current &&
                com.android.purebilibili.core.ui.LocalComponentMotionEnabled.current
        } else false
        if (needsTintTransition) {
            LaunchedEffect(tintAnimation, targetCoverPlate, tintMotionAllowed) {
                val currentPlate = tintAnimation.value
                if (currentPlate == targetCoverPlate) return@LaunchedEffect
                val duration = resolveCardTintAnimationMillis(
                    isFirstColorForCard = currentPlate.alpha == 0f,
                    motionAllowed = tintMotionAllowed,
                )
                if (duration == 0) tintAnimation.snapTo(targetCoverPlate)
                else tintAnimation.animateTo(targetCoverPlate, tween(durationMillis = duration))
            }
        }
        if (tintMotionAllowed) tintAnimation.asState() else null
    } else null

    val wallpaperSurfacePalette = remember(
        wallpaperPalette, infoBaseContainerColor, defaultOnSurface, defaultOnSurfaceVariant,
        hasWallpaperInfoBlur, useWallpaperInfoBacking, homeCardDynamicTintEnabled, wallpaperColorBounds,
    ) {
        if (useWallpaperInfoBacking && homeCardDynamicTintEnabled) {
            resolveWallpaperCardSurfacePalette(
                palette = wallpaperPalette ?: WallpaperPalette(infoBaseContainerColor, infoBaseContainerColor),
                defaultContainerColor = infoBaseContainerColor,
                titleColor = defaultOnSurface,
                subtitleColor = defaultOnSurfaceVariant,
                frostedGlassEnabled = hasWallpaperInfoBlur,
                isDataSaverActive = false,
                backdropColorBounds = wallpaperColorBounds,
            )
        } else null
    }
    val neutralWallpaperPlate = remember(
        hasWallpaperInfoBlur, useWallpaperInfoBacking, homeCardDynamicTintEnabled,
        infoBaseContainerColor, defaultOnSurface, defaultOnSurfaceVariant, wallpaperColorBounds,
    ) {
        if (hasWallpaperInfoBlur && useWallpaperInfoBacking && !homeCardDynamicTintEnabled) {
            resolveNeutralFrostedCardTint(
                defaultContainerColor = infoBaseContainerColor,
                titleColor = defaultOnSurface,
                subtitleColor = defaultOnSurfaceVariant,
                backdropColorBounds = wallpaperColorBounds,
            )
        } else infoBaseContainerColor
    }
    val adaptiveContentColors = remember(
        wallpaperPalette,
        isDarkCardTheme,
        defaultOnSurface,
        defaultOnSurfaceVariant,
        useCardEffectSurface,
        homeCardFrostedGlassEnabled,
        useWallpaperInfoBacking,
    ) {
        resolveVideoCardAdaptiveContentColors(
            wallpaperPalette = wallpaperPalette,
            coverTint = null,
            wallpaperTintEnabled = useWallpaperInfoBacking,
            isDarkTheme = isDarkCardTheme,
            defaultOnSurface = defaultOnSurface,
            defaultOnSurfaceVariant = defaultOnSurfaceVariant,
            homeCardDynamicTintEnabled = useCardEffectSurface,
            wallpaperSurfaceToned = useWallpaperInfoBacking,
            wallpaperGlassAlpha = resolveWallpaperGlassAlpha(
                frostedGlassEnabled = homeCardFrostedGlassEnabled,
                isDarkTheme = isDarkCardTheme
            )
        )
    }
    return VideoCardSurfaceTints(
        useCoverInfoBlur = useCoverInfoBlur,
        coverSurfaceState = coverSurfaceState,
        coverSurface = coverSurface,
        infoBaseContainerColor = infoBaseContainerColor,
        coverPlate = coverPlate,
        targetCoverPlate = targetCoverPlate,
        animatedCoverPlate = animatedCoverPlate,
        wallpaperSurfacePalette = wallpaperSurfacePalette,
        neutralWallpaperPlate = neutralWallpaperPlate,
        adaptiveContentColors = adaptiveContentColors,
    )
}

private class VideoCardSharedTransitionState(
    val coverSharedBoundsEnabled: Boolean,
    val homeSharedTransitionMotionSpec: com.android.purebilibili.core.ui.transition.VideoSharedTransitionMotionSpec,
    val useCardShellSharedBounds: Boolean,
    val coverCrossfadeEnabled: Boolean,
    val requestCoverUrl: String,
    val requestCoverCacheKey: String,
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun rememberVideoCardSharedTransitionState(
    videoBvid: String,
    effectiveSharedElementSourceRoute: String?,
    effectiveTransitionEnabled: Boolean,
    cardCornerRadius: Dp,
    isReturningFromVideoDetail: Boolean,
    isQuickReturningFromVideoDetail: Boolean,
    sourceEnabled: Boolean,
    sourcePreparing: Boolean,
    sharedSourceInstanceId: Long,
    coverUrl: String,
    coverCacheKey: String,
): VideoCardSharedTransitionState {
    // 尝试获取共享元素作用域。首页点击视频时，由卡片主容器承载整体放大/回收。
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val sharedTransitionSpeedSettings = LocalVideoSharedTransitionSpeedSettings.current
    val transitionAdaptiveInfo = com.android.purebilibili.core.ui.transition
        .LocalVideoTransitionAdaptiveInfo.current
    val coverSharedEnabled = shouldEnableVideoCoverSharedTransition(
        transitionEnabled = effectiveTransitionEnabled && LocalSharedTransitionEnabled.current,
        hasSharedTransitionScope = sharedTransitionScope != null,
        hasAnimatedVisibilityScope = animatedVisibilityScope != null
    )
    val isQuickReturnLimited = isReturningFromVideoDetail && isQuickReturningFromVideoDetail
    val sharedTransitionOwnership = resolveVideoSharedTransitionOwnership(
        sourceRoute = effectiveSharedElementSourceRoute,
        coverSharedEnabled = coverSharedEnabled,
        isQuickReturnLimited = isQuickReturnLimited
    )
    val autoPlayOnOpenEnabled = LocalClickToPlayEnabled.current
    val videoSharedPlaybackIntent = remember(autoPlayOnOpenEnabled) {
        resolveVideoSharedTransitionPlaybackIntent(
            clickToPlayEnabled = autoPlayOnOpenEnabled
        )
    }
    val homeSharedTransitionSpecs = remember(
        effectiveSharedElementSourceRoute,
        effectiveTransitionEnabled,
        cardCornerRadius,
        sharedTransitionSpeedSettings,
        videoSharedPlaybackIntent,
        transitionAdaptiveInfo,
    ) {
        VideoCardSharedTransitionSpecs(
            motion = resolveVideoCardSharedTransitionMotionSpec(
                sourceRoute = effectiveSharedElementSourceRoute,
                transitionEnabled = effectiveTransitionEnabled,
                speedSettings = sharedTransitionSpeedSettings,
                adaptiveInfo = transitionAdaptiveInfo,
            ),
            visual = resolveVideoSharedTransitionVisualSpec(
                sourceRoute = effectiveSharedElementSourceRoute,
                sourceCornerDp = cardCornerRadius.value.roundToInt(),
                playbackIntent = videoSharedPlaybackIntent,
                adaptiveInfo = transitionAdaptiveInfo,
            )
        )
    }
    val routeMatchesSharedReturnTarget = remember(
        videoBvid,
        effectiveSharedElementSourceRoute,
        CardPositionManager.lastClickedVideoSourceKey,
    ) {
        isVideoCardSharedReturnTarget(
            bvid = videoBvid,
            sourceRoute = effectiveSharedElementSourceRoute,
            lastClickedVideoSourceKey = CardPositionManager.lastClickedVideoSourceKey,
        )
    }
    val sharedSourceOwnershipAllowed = (sourceEnabled && sourcePreparing) || isVideoCardSharedSourceInstanceOwner(
        sourceInstanceId = sharedSourceInstanceId,
        lastClickedSourceInstanceId = CardPositionManager.lastClickedVideoSourceInstanceId,
    )
    val isCoverSharedReturnTarget = routeMatchesSharedReturnTarget && sharedSourceOwnershipAllowed
    val useCardShellSharedBounds = sharedTransitionOwnership.useCardContainerSharedBounds &&
        sharedSourceOwnershipAllowed
    val miuixCardPixelOwnership =
        LocalMiuixVideoCardTransitionState.current.enabled && isCoverSharedReturnTarget
    val coverCrossfadeEnabled = shouldEnableVideoCardCoverCrossfade(
        isScrollInProgress = false,
        isReturningFromDetail = isReturningFromVideoDetail,
        useCoverSharedBounds = useCardShellSharedBounds || miuixCardPixelOwnership,
        isSharedReturnTarget = isCoverSharedReturnTarget
    )
    // lastClicked 生命周期内钉住点击时的封面源，避免返回途中换 URL/质量触发重解码闪烁。
    val pinnedSharedReturnCover = remember(isCoverSharedReturnTarget) {
        if (shouldPinVideoCardCoverForSharedReturn(isCoverSharedReturnTarget)) {
            coverUrl to coverCacheKey
        } else {
            null
        }
    }
    val coverSharedBoundsEnabled = shouldEnableVideoCoverSharedTransition(
        transitionEnabled = sharedTransitionOwnership.useCoverSharedBounds,
        hasSharedTransitionScope = sharedTransitionScope != null,
        hasAnimatedVisibilityScope = animatedVisibilityScope != null,
    ) && !useCardShellSharedBounds && sharedSourceOwnershipAllowed
    return VideoCardSharedTransitionState(
        coverSharedBoundsEnabled = coverSharedBoundsEnabled,
        homeSharedTransitionMotionSpec = homeSharedTransitionSpecs.motion,
        useCardShellSharedBounds = useCardShellSharedBounds,
        coverCrossfadeEnabled = coverCrossfadeEnabled,
        requestCoverUrl = pinnedSharedReturnCover?.first ?: coverUrl,
        requestCoverCacheKey = pinnedSharedReturnCover?.second ?: coverCacheKey,
    )
}

private fun recordVideoCardClickSnapshot(
    lfmtContext: android.content.Context,
    video: VideoItem,
    effectiveSharedElementSourceRoute: String?,
    sharedSourceInstanceId: Long,
    cardCoords: LayoutCoordinates?,
    coverCoords: LayoutCoordinates?,
    nativeCardCoords: LayoutCoordinates?,
    infoCoords: LayoutCoordinates?,
    screenMetrics: VideoCardScreenMetrics,
    cardCornerRadius: Dp,
    primaryStatText: String,
    secondaryStatText: String?,
    onlineCount: String,
    durationText: String,
    showDurationOnCover: Boolean,
    showDurationOutside: Boolean,
    durationBadgeMinWidth: Dp,
    durationStatMinWidthDp: Float,
    useCardEffectSurface: Boolean,
    resolvedWallpaperTintEnabled: Boolean,
    useCoverInfoBlur: Boolean,
    homeCardDynamicTintEnabled: Boolean,
    homeCardFrostedGlassEnabled: Boolean,
    isDataSaverActive: Boolean,
    isDarkCardTheme: Boolean,
    wallpaperPalette: WallpaperPalette?,
    wallpaperSurfacePalette: WallpaperPalette?,
    infoBaseContainerColor: Color,
    neutralWallpaperPlate: Color,
    currentCoverYFraction: () -> Float,
    resolvedInfoBackingColor: (Float) -> Color,
    currentCoverPlate: () -> Color,
    replaceOwnerWithPublishTime: Boolean,
    publishTimeSourceText: String,
    publishTimeRowText: String,
    isFollowing: Boolean,
    showSecondaryStatsRow: Boolean,
    showCompactStatsOnCover: Boolean,
    showCoverGradientMask: Boolean,
    showHistoryProgressBar: Boolean,
    historyProgressFraction: Float,
    hasOverflowMenu: Boolean,
    regularGridMetadata: Boolean,
    showOnlineCount: Boolean,
    coverContentScale: ContentScale,
    useGlassStats: Boolean,
    premiumBadgeLabel: String?,
    coverUrl: String,
    coverCacheKey: String,
    coverRequestSpec: HomeCoverRequestSpec?,
    captureState: VideoCardCaptureState?,
    wholeCardCaptureScope: kotlinx.coroutines.CoroutineScope?,
) {
    cardCoords?.takeIf { it.isAttached }?.videoCardSourceBoundsInRoot()?.let { bounds ->
        val sourceCoverBounds = coverCoords
            ?.takeIf { it.isAttached }
            ?.videoCardSourceBoundsInRoot()
        val frozenCompactStatsLayout = resolveVideoCardCompactCoverStatsLayout(
            availableWidthDp = sourceCoverBounds?.let { coverBounds ->
                (
                    coverBounds.width / screenMetrics.density -
                        (AppSpacingTokens.Small.value * 2f)
                    ).coerceAtLeast(0f)
            } ?: Float.MAX_VALUE,
            primaryStatText = primaryStatText,
            secondaryStatText = secondaryStatText,
            hasOnlineCount = onlineCount.isNotEmpty(),
            durationBadgeMinWidthDp = if (showDurationOnCover) {
                durationBadgeMinWidth.value
            } else {
                0f
            },
            durationStatMinWidthDp = if (showDurationOutside) {
                durationStatMinWidthDp
            } else {
                0f
            },
        )
        CardPositionManager.recordVideoCardPosition(
            bvid = video.bvid,
            sourceRoute = effectiveSharedElementSourceRoute,
            bounds = bounds,
            screenWidth = screenMetrics.widthPx,
            screenHeight = screenMetrics.heightPx,
            density = screenMetrics.density,
            sourceCornerDp = cardCornerRadius.value.roundToInt(),
            coverBounds = sourceCoverBounds,
            sourceLayout = VideoCardSourceLayout.STACKED,
            sourceChromeSnapshot = VideoCardSourceChromeSnapshot(
                hasWallpaperBackdrop = resolvedWallpaperTintEnabled,
                nativeInfoBounds = nativeCardCoords?.takeIf { it.isAttached }?.let { card ->
                    infoCoords?.takeIf { it.isAttached }?.let { info ->
                        card.localBoundingBoxOf(info, clipBounds = false)
                    }
                },
                infoContainerColor = if (useCardEffectSurface && resolvedWallpaperTintEnabled && !useCoverInfoBlur) {
                    val infoY = infoCoords?.takeIf { it.isAttached }?.positionInRoot()?.y
                    val fraction = if (infoY != null && screenMetrics.heightPx > 0f) {
                        (infoY / screenMetrics.heightPx).coerceIn(0f, 1f)
                    } else currentCoverYFraction()
                    val backing = resolvedInfoBackingColor(fraction)
                    val plate = if (homeCardDynamicTintEnabled) {
                        resolveVideoCardAmbientDrawSpec(
                            wallpaperPalette = wallpaperPalette,
                            wallpaperSurfacePalette = wallpaperSurfacePalette,
                            yFraction = fraction,
                            coverTint = null,
                            wallpaperTintEnabled = resolvedWallpaperTintEnabled,
                            isDarkTheme = isDarkCardTheme,
                            defaultContainerColor = infoBaseContainerColor,
                            defaultBorderColor = MediaContrastPalette.Foreground,
                            isDataSaverActive = isDataSaverActive,
                            frostedGlassEnabled = homeCardFrostedGlassEnabled,
                            dynamicTintEnabled = true,
                        ).containerColor
                    } else {
                        neutralWallpaperPlate
                    }
                    plate.compositeOver(backing)
                } else if (useCoverInfoBlur) {
                    currentCoverPlate().compositeOver(infoBaseContainerColor)
                } else null,
                title = video.title,
                ownerName = if (replaceOwnerWithPublishTime) publishTimeSourceText else video.owner.name,
                ownerFaceUrl = video.owner.face,
                recommendationReason = video.recommendationReason,
                viewText = if (video.stat.view > 0) {
                    com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.view.toLong())
                } else {
                    primaryStatText
                },
                danmakuText = secondaryStatText
                    ?: com.android.purebilibili.core.util.LocalizedFormatUtils.formatStat(lfmtContext, video.stat.danmaku.toLong()),
                durationText = durationText,
                followed = isFollowing || video.isFollowed,
                infoPresentation = com.android.purebilibili.core.ui.transition
                    .resolveVideoCardSourceInfoPresentation(
                        publishTimeText = publishTimeRowText,
                        showStatsInInfo = showSecondaryStatsRow,
                        ownerBeforeStats = true,
                        showDurationInInfo = showDurationOutside && !showCompactStatsOnCover,
                        useTintedInfoSurface = useCardEffectSurface,
                        showOverflowMenu = hasOverflowMenu,
                        singleLineMetadata = regularGridMetadata,
                        onlineCountText = if (showSecondaryStatsRow &&
                            (onlineCount.isNotEmpty() || (regularGridMetadata && showOnlineCount))
                        ) onlineCount.ifEmpty { "—" } else "",
                    ),
                coverPresentation = VideoCardSourceCoverPresentation(
                    showGradientMask = showCoverGradientMask,
                    fitImage = coverContentScale == ContentScale.Fit,
                    showStatsOnCover = showCompactStatsOnCover,
                    showSecondaryStatOnCover = showCompactStatsOnCover &&
                        frozenCompactStatsLayout.showSecondaryStat,
                    showOnlineCountOnCover = showCompactStatsOnCover &&
                        frozenCompactStatsLayout.showOnlineCount,
                    showDurationOnCover = showDurationOnCover,
                    showDurationAsStat = showCompactStatsOnCover && showDurationOutside,
                    useGlassStats = useGlassStats,
                    onlineCountText = onlineCount,
                    premiumBadgeText = premiumBadgeLabel.orEmpty(),
                    showHistoryProgressBar = showHistoryProgressBar,
                    historyProgressFraction = historyProgressFraction,
                ),
                coverUrl = coverUrl,
                coverCacheKey = coverCacheKey,
                coverDecodeWidthPx = coverRequestSpec?.widthPx ?: 0,
                coverDecodeHeightPx = coverRequestSpec?.heightPx ?: 0,
            ),
            sourceInstanceId = sharedSourceInstanceId,
            infoBounds = infoCoords?.takeIf { it.isAttached }?.videoCardSourceBoundsInRoot(),
        )
        if (captureState != null && wholeCardCaptureScope != null) {
            val owner = captureState.freezeOnClick()
            if (owner != null) {
                wholeCardCaptureScope.launch { captureState.captureAfterEntry(owner) }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun VideoCardCoverSection(
    video: VideoItem,
    cardCornerRadius: Dp,
    coverAspectRatio: Float,
    coverSharedBoundsEnabled: Boolean,
    effectiveSharedElementSourceRoute: String?,
    effectiveTransitionEnabled: Boolean,
    homeSharedTransitionMotionSpec: com.android.purebilibili.core.ui.transition.VideoSharedTransitionMotionSpec,
    useCardShellSharedBounds: Boolean,
    isReturningFromVideoDetail: Boolean,
    isLongPressEnabled: Boolean,
    onLongClick: ((VideoItem) -> Unit)?,
    onDismiss: (() -> Unit)?,
    onWatchLater: (() -> Unit)?,
    onUnfavorite: (() -> Unit)?,
    longPressHaptic: (HapticType) -> Unit,
    onShowUnfavoriteDialog: () -> Unit,
    openDismissMenu: (LayoutCoordinates?, Offset?) -> Unit,
    requestCardClick: () -> Unit,
    sourceEnabled: Boolean,
    sourcePreparationAllowed: Boolean,
    sourceInteraction: VideoCardSourceInteraction,
    coverCoordsProvider: () -> LayoutCoordinates?,
    onCoverPlaced: (LayoutCoordinates) -> Unit,
    coverRequestSpec: HomeCoverRequestSpec?,
    onMeasuredCoverSize: (IntSize) -> Unit,
    nonHomeCardYFraction: MutableFloatState?,
    screenHeightPx: Float,
    requestCoverUrl: String,
    requestCoverCacheKey: String,
    coverCacheKey: String,
    coverContentScale: ContentScale,
    coverCrossfadeEnabled: Boolean,
    coverSurfaceState: MutableState<CoverCardSurface?>?,
    coverSurface: CoverCardSurface?,
    homeCardDynamicTintEnabled: Boolean,
    captureState: VideoCardCaptureState?,
    sponsorStatusLabel: String?,
    premiumBadgeLabel: String?,
    showCoverGradientMask: Boolean,
    showHistoryProgressBar: Boolean,
    showCompactStatsOnCover: Boolean,
    coverOverlayBottomLayout: VideoCardCoverOverlayBottomLayout,
    historyProgressFraction: Float,
    historyProgressBarColor: Color,
    compactStatsAvailableWidthDp: Float,
    cardTexts: VideoCardStatsTexts,
    onlineCount: String,
    showDurationOnCover: Boolean,
    showDurationOutside: Boolean,
    durationBadgeMinWidth: Dp,
    durationStatMinWidthDp: Float,
    coverBadgeStyle: HomeVideoBadgeStyle,
    useRealtimeHaze: Boolean,
    coverPillColors: HomeGlassResolvedColors,
    coverOverlayTextStyle: TextStyle,
) {
    val coverShape = remember(cardCornerRadius) {
        AppShapes.topRounded(cardCornerRadius)
    }
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedVisibilityScope = LocalAnimatedVisibilityScope.current
    val coverSharedBoundsModifier = if (coverSharedBoundsEnabled && sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                sharedContentState = rememberSharedContentState(
                    key = videoCoverSharedElementKey(
                        bvid = video.bvid,
                        sourceRoute = effectiveSharedElementSourceRoute,
                    )
                ),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { initialBounds, targetBounds ->
                    videoSharedElementBoundsTransformSpec(
                        motion = homeSharedTransitionMotionSpec,
                        initialBounds = initialBounds,
                        targetBounds = targetBounds,
                    )
                },
                resizeMode = resolveVideoCardSharedBoundsResizeMode(),
                clipInOverlayDuringTransition = OverlayClip(coverShape),
            )
        }
    } else {
        Modifier
    }

    val previewPeekSession = com.android.purebilibili.feature.home.components.LocalVideoPreviewPeekSession.current
    val handleCoverLongPress: (Offset) -> Unit = { pressOffset ->
        val hasPreviewAction = isLongPressEnabled && onLongClick != null
        val hasLongPressMenu = isLongPressEnabled && (onDismiss != null || onWatchLater != null || onUnfavorite != null)
        if (hasPreviewAction) {
            previewPeekSession?.captureSource(
                coverCoordsProvider()?.takeIf { it.isAttached }?.boundsInRoot(),
            )
            longPressHaptic(HapticType.HEAVY)
            onLongClick(video)
        } else if (shouldOpenLongPressMenu(hasPreviewAction, hasLongPressMenu)) {
            longPressHaptic(HapticType.HEAVY)
            if (onUnfavorite != null && onDismiss == null && onWatchLater == null) {
                onShowUnfavoriteDialog()
            } else {
                openDismissMenu(coverCoordsProvider(), pressOffset)
            }
        }
    }
    val hasCoverLongPressAction = isLongPressEnabled &&
        (onLongClick != null || onDismiss != null || onWatchLater != null || onUnfavorite != null)
    val latestHandleCoverLongPress by rememberUpdatedState(handleCoverLongPress)
    val latestRequestCardClick by rememberUpdatedState(requestCardClick)
    val latestSourcePreparationAllowed by rememberUpdatedState(sourcePreparationAllowed)
    val coverSecondaryClickModifier = if (hasCoverLongPressAction) {
        Modifier.onSecondaryClick(handleCoverLongPress)
    } else {
        Modifier
    }

    Box(
        modifier = coverSharedBoundsModifier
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
            .testTag("home_video_cover")
            .let { mod ->
                val playLabel = stringResource(R.string.w8h_play_video)
                mod.semantics { semanticClick(label = playLabel) { requestCardClick(); true } }
            }
            .aspectRatio(coverAspectRatio)
            .clip(coverShape)
            .onPlaced(onCoverPlaced)
            .then(if (coverRequestSpec == null) {
                Modifier.onSizeChanged(onMeasuredCoverSize)
            } else Modifier)
            .then(
                if (nonHomeCardYFraction != null) Modifier.onGloballyPositioned { coordinates ->
                    if (screenHeightPx > 0f) {
                        nonHomeCardYFraction.floatValue =
                            (coordinates.boundsInRoot().top / screenHeightPx).coerceIn(0f, 1f)
                    }
                } else Modifier
            )
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(coverSecondaryClickModifier)
            .pointerInput(hasCoverLongPressAction, sourceEnabled, sourceInteraction) {
                detectTapGestures(
                    onPress = {
                        if (sourceEnabled && latestSourcePreparationAllowed) sourceInteraction.press()
                        try {
                            tryAwaitRelease()
                        } finally {
                            sourceInteraction.release()
                        }
                    },
                    onLongPress = if (hasCoverLongPressAction) {
                        { pressOffset -> latestHandleCoverLongPress(pressOffset) }
                    } else null,
                    onTap = {
                        latestRequestCardClick()
                    },
                )
            },
    ) {
        VideoCardCoverImage(
            requestCoverUrl = requestCoverUrl,
            requestCoverCacheKey = requestCoverCacheKey,
            coverCacheKey = coverCacheKey,
            coverRequestSpec = coverRequestSpec,
            coverContentScale = coverContentScale,
            coverCrossfadeEnabled = coverCrossfadeEnabled,
            coverSurfaceState = coverSurfaceState,
            coverSurface = coverSurface,
            homeCardDynamicTintEnabled = homeCardDynamicTintEnabled,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .recordNativeVideoCardLayer(
                    layer = captureState?.coverOverlayLayer,
                    freezeProvider = {
                        captureState?.freezeCover() == true
                    },
                    bvid = video.bvid,
                    sourceRoute = effectiveSharedElementSourceRoute,
                    enabled = effectiveTransitionEnabled,
                    onRecorded = captureState?.let { { it.onCoverRecorded() } },
                ),
        ) {
            VideoCardCoverBadges(
                video = video,
                sponsorStatusLabel = sponsorStatusLabel,
                premiumBadgeLabel = premiumBadgeLabel,
                showCoverGradientMask = showCoverGradientMask,
                showHistoryProgressBar = showHistoryProgressBar,
                showCompactStatsOnCover = showCompactStatsOnCover,
                coverOverlayBottomLayout = coverOverlayBottomLayout,
                historyProgressFraction = historyProgressFraction,
                historyProgressBarColor = historyProgressBarColor,
                compactStatsAvailableWidthDp = compactStatsAvailableWidthDp,
                cardTexts = cardTexts,
                onlineCount = onlineCount,
                showDurationOnCover = showDurationOnCover,
                showDurationOutside = showDurationOutside,
                durationBadgeMinWidth = durationBadgeMinWidth,
                durationStatMinWidthDp = durationStatMinWidthDp,
                badgeStyle = coverBadgeStyle,
                useRealtimeHaze = useRealtimeHaze,
                coverPillColors = coverPillColors,
                coverOverlayTextStyle = coverOverlayTextStyle,
            )
        }
    }
}

@Composable
private fun ColumnScope.VideoCardInfoSection(
    video: VideoItem,
    styleConfig: VideoCardStyleConfig,
    cardCornerRadius: Dp,
    useCoverInfoBlur: Boolean,
    useCardEffectSurface: Boolean,
    infoBaseContainerColor: Color,
    isDarkCardTheme: Boolean,
    coverSurface: CoverCardSurface?,
    coverPlateAlpha: Float,
    currentCoverPlate: () -> Color,
    cachedWallpaperBlur: WallpaperBlurSample?,
    globalCardWallpaperVisible: Boolean,
    useRealtimeWallpaperBackdrop: Boolean,
    useRealtimeInfoHaze: Boolean,
    useWallpaperInfoBacking: Boolean,
    hasWallpaperInfoBlur: Boolean,
    resolvedWallpaperTintEnabled: Boolean,
    wallpaperPalette: WallpaperPalette?,
    wallpaperSurfacePalette: WallpaperPalette?,
    neutralWallpaperPlate: Color,
    infoSurfaceAppearance: HomeCardInfoSurfaceAppearance,
    infoLayoutCoordinates: MutableState<LayoutCoordinates?>,
    screenHeightPx: Float,
    homeCardDynamicTintEnabled: Boolean,
    homeCardFrostedGlassEnabled: Boolean,
    isDataSaverActive: Boolean,
    currentCoverYFraction: () -> Float,
    resolvedInfoBackingColor: (Float) -> Color,
    compactMetadata: Boolean,
    bottomAlignedMetadata: Boolean,
    compactCornerFooter: Boolean,
    showPublishTime: Boolean,
    replaceOwnerWithPublishTime: Boolean,
    showDurationOutside: Boolean,
    showCompactStatsOnCover: Boolean,
    showSecondaryStatsRowEnabled: Boolean,
    durationText: String,
    publishTimeSourceText: String,
    publishTimeRowText: String,
    emphasizePublishTime: Boolean,
    hasTrailingCardAction: Boolean,
    hasOverflowMenu: Boolean,
    onUnfavorite: (() -> Unit)?,
    onShowUnfavoriteDialog: () -> Unit,
    openDismissMenu: (LayoutCoordinates?, Offset?) -> Unit,
    menuButtonCoordsProvider: () -> LayoutCoordinates?,
    onMenuButtonPlaced: (LayoutCoordinates) -> Unit,
    overflowMenuSource: AppGlassMenuSource?,
    adaptiveContentColors: VideoCardAdaptiveContentColors,
    contentTypography: FeedContentTypography,
    highlightedTitle: AnnotatedString?,
    titleMaxLines: Int,
    titleMinLines: Int,
    cardTexts: VideoCardStatsTexts,
    onlineCount: String,
    infoBadgeStyle: HomeVideoBadgeStyle,
    useRealtimeHaze: Boolean,
    inlinePillColors: HomeGlassResolvedColors,
    isFollowing: Boolean,
    upFollowerCount: Int?,
    upVideoCount: Int?,
    onUpClick: ((Long) -> Unit)?,
    resolvedCardWidthDp: Float,
    useCardShellSharedBounds: Boolean,
    effectiveSharedElementSourceRoute: String?,
    isReturningFromVideoDetail: Boolean,
    isQuickReturningFromVideoDetail: Boolean,
    isLongPressEnabled: Boolean,
    onLongClick: ((VideoItem) -> Unit)?,
    onDismiss: (() -> Unit)?,
    onWatchLater: (() -> Unit)?,
    longPressHaptic: (HapticType) -> Unit,
    haptic: (HapticType) -> Unit,
    coverCoordsProvider: () -> LayoutCoordinates?,
    titleCoordsProvider: () -> LayoutCoordinates?,
    onTitlePlaced: (LayoutCoordinates) -> Unit,
    sourceEnabled: Boolean,
    sourcePreparationAllowed: Boolean,
    sourceInteraction: VideoCardSourceInteraction,
    requestCardClick: () -> Unit,
) {
    val infoSurfaceShape = remember(cardCornerRadius) {
        AppShapes.bottomRounded(cardCornerRadius)
    }
    val infoContainerModifier = when {
        useCoverInfoBlur -> videoCardCoverInfoBackground(
            infoSurfaceShape = infoSurfaceShape,
            infoBaseContainerColor = infoBaseContainerColor,
            isDarkCardTheme = isDarkCardTheme,
            coverSurface = coverSurface,
            coverPlateAlpha = coverPlateAlpha,
            currentCoverPlate = currentCoverPlate,
        )
        useCardEffectSurface -> videoCardWallpaperInfoBackground(
            infoSurfaceShape = infoSurfaceShape,
            infoBaseContainerColor = infoBaseContainerColor,
            isDarkCardTheme = isDarkCardTheme,
            cachedWallpaperBlur = cachedWallpaperBlur,
            globalCardWallpaperVisible = globalCardWallpaperVisible,
            useRealtimeWallpaperBackdrop = useRealtimeWallpaperBackdrop,
            useRealtimeInfoHaze = useRealtimeInfoHaze,
            useWallpaperInfoBacking = useWallpaperInfoBacking,
            hasWallpaperInfoBlur = hasWallpaperInfoBlur,
            resolvedWallpaperTintEnabled = resolvedWallpaperTintEnabled,
            wallpaperPalette = wallpaperPalette,
            wallpaperSurfacePalette = wallpaperSurfacePalette,
            neutralWallpaperPlate = neutralWallpaperPlate,
            infoSurfaceAppearance = infoSurfaceAppearance,
            infoLayoutCoordinates = infoLayoutCoordinates,
            screenHeightPx = screenHeightPx,
            homeCardDynamicTintEnabled = homeCardDynamicTintEnabled,
            homeCardFrostedGlassEnabled = homeCardFrostedGlassEnabled,
            isDataSaverActive = isDataSaverActive,
            currentCoverYFraction = currentCoverYFraction,
            resolvedInfoBackingColor = resolvedInfoBackingColor,
        )
        else -> Modifier.fillMaxWidth()
    }

    val infoBottomPadding = if (compactMetadata) {
        AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro
    } else {
        AppSpacingTokens.Small
    }
    val nativeMiuix = com.android.purebilibili.core.ui.isMiuixNonGlassEnabled()
    val infoHorizontalPadding = if (nativeMiuix) AppSpacingTokens.Small else 6.dp
    val infoTopPadding = if (nativeMiuix) AppSpacingTokens.Small else infoBottomPadding
    val cornerActionSize = 29.dp
    val nativeActionSize = top.yukonga.miuix.kmp.basic.IconButtonDefaults.MinWidth
    val cornerActionWidth = if (nativeMiuix) nativeActionSize else cornerActionSize
    val trailingActionCount = (if (onUnfavorite != null) 1 else 0) + (if (hasOverflowMenu) 1 else 0)
    val footerDuration = durationText
        .takeIf { showDurationOutside && !showCompactStatsOnCover }
        .orEmpty()
    val reservePublishTimeLine = compactCornerFooter && showPublishTime &&
        !replaceOwnerWithPublishTime && video.canFetchVideoCardPublishTime()
    val hasCompactFooter = compactCornerFooter &&
        (reservePublishTimeLine || publishTimeRowText.isNotBlank() || footerDuration.isNotBlank())
    val cornerActionClearance = if (hasTrailingCardAction) {
        cornerActionWidth * trailingActionCount - infoHorizontalPadding + AppSpacingTokens.Micro
    } else AppSpacingTokens.None
    val nativeCornerOffset = (nativeActionSize - cornerActionSize) / 2
    val nativeGlyphModifier = if (compactCornerFooter) {
        Modifier.offset(x = nativeCornerOffset, y = nativeCornerOffset)
    } else Modifier
    val nativeTrailingActions: @Composable RowScope.() -> Unit = {
        if (onUnfavorite != null) {
            AppIconButton(onClick = onShowUnfavoriteDialog) {
                AppIcon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.w8h_remove_from_favorites_desc),
                    modifier = nativeGlyphModifier.size(AppSpacingTokens.Large),
                    tint = adaptiveContentColors.subtitleColor.copy(alpha = 0.7f),
                )
            }
        }
        if (hasOverflowMenu) {
            AppIconButton(
                onClick = { openDismissMenu(menuButtonCoordsProvider(), null) },
                modifier = Modifier.onPlaced(onMenuButtonPlaced),
            ) {
                AppIcon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.w8h_more_actions),
                    tint = adaptiveContentColors.subtitleColor,
                    modifier = nativeGlyphModifier.size(17.dp),
                )
            }
        }
    }

    val previewPeekSession = com.android.purebilibili.feature.home.components.LocalVideoPreviewPeekSession.current
    val handleInfoLongPress: (Offset) -> Unit = { pressOffset ->
        val hasPreviewAction = isLongPressEnabled && onLongClick != null
        val hasLongPressMenu = isLongPressEnabled && (onDismiss != null || onWatchLater != null || onUnfavorite != null)
        if (hasPreviewAction) {
            previewPeekSession?.captureSource(
                (coverCoordsProvider()?.takeIf { it.isAttached }
                    ?: infoLayoutCoordinates.value?.takeIf { it.isAttached })?.boundsInRoot(),
            )
            longPressHaptic(HapticType.HEAVY)
            onLongClick(video)
        } else if (shouldOpenLongPressMenu(hasPreviewAction, hasLongPressMenu)) {
            longPressHaptic(HapticType.HEAVY)
            if (onUnfavorite != null && onDismiss == null && onWatchLater == null) {
                onShowUnfavoriteDialog()
            } else {
                openDismissMenu(infoLayoutCoordinates.value ?: titleCoordsProvider(), pressOffset)
            }
        }
    }
    val infoSecondaryClickModifier = if (
        isLongPressEnabled && (onLongClick != null || onDismiss != null || onWatchLater != null || onUnfavorite != null)
    ) {
        Modifier.onSecondaryClick(handleInfoLongPress)
    } else {
        Modifier
    }

    Box(
        modifier = infoContainerModifier
            .then(if (bottomAlignedMetadata) Modifier.weight(1f) else Modifier)
            .onPlaced { infoLayoutCoordinates.value = it }
            .videoCardShellReturnChromeAlpha(
                enabled = useCardShellSharedBounds,
                bvid = video.bvid,
                sourceRoute = effectiveSharedElementSourceRoute,
                isReturningFromDetail = isReturningFromVideoDetail,
                isQuickReturnFromDetail = isQuickReturningFromVideoDetail,
            )
            .then(infoSecondaryClickModifier)
            .pointerInput(isLongPressEnabled, onLongClick, onDismiss, onWatchLater, onUnfavorite, sourceEnabled, sourceInteraction) {
                val hasPreviewAction = isLongPressEnabled && onLongClick != null
                val hasLongPressMenu = isLongPressEnabled && (onDismiss != null || onWatchLater != null || onUnfavorite != null)
                detectTapGestures(
                    onPress = {
                        if (sourceEnabled && sourcePreparationAllowed) sourceInteraction.press()
                        try {
                            tryAwaitRelease()
                        } finally {
                            sourceInteraction.release()
                        }
                    },
                    onLongPress = if (isLongPressEnabled && (hasPreviewAction || hasLongPressMenu)) {
                        { pressOffset -> handleInfoLongPress(pressOffset) }
                    } else null,
                    onTap = {
                        requestCardClick()
                    },
                )
            },
    ) {
        Column(
            modifier = Modifier
                .then(if (bottomAlignedMetadata) Modifier.fillMaxHeight() else Modifier)
                .padding(
                    start = infoHorizontalPadding,
                    top = if (useCardEffectSurface) infoTopPadding else AppSpacingTokens.None,
                    end = infoHorizontalPadding,
                    bottom = infoBottomPadding,
                ),
        ) {
            if (!useCardEffectSurface) {
                Spacer(modifier = Modifier.height(infoTopPadding))
            }

            AppText(
                text = highlightedTitle ?: AnnotatedString(video.title),
                maxLines = videoCardTitleMaxLines(titleMaxLines),
                minLines = titleMinLines,
                overflow = videoCardTitleOverflow(),
                style = contentTypography.title.copy(
                    color = adaptiveContentColors.titleColor,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .let { mod ->
                        val titleA11y = stringResource(R.string.w8h_video_title_a11y, video.title)
                        val playLabel = stringResource(R.string.w8h_play_video)
                        mod.semantics {
                            contentDescription = titleA11y
                            semanticClick(label = playLabel) { requestCardClick(); true }
                        }
                    }
                    .onPlaced(onTitlePlaced),
            )

            if (bottomAlignedMetadata) Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(if (compactMetadata) AppSpacingTokens.ExtraSmall else AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro))

            VideoCardMetadata(
                video = video,
                styleConfig = styleConfig,
                contentTypography = contentTypography,
                adaptiveContentColors = adaptiveContentColors,
                showSecondaryStatsRowEnabled = showSecondaryStatsRowEnabled,
                cardTexts = cardTexts,
                onlineCount = onlineCount,
                badgeStyle = infoBadgeStyle,
                useRealtimeHaze = useRealtimeHaze,
                inlinePillColors = inlinePillColors,
                isFollowing = isFollowing,
                upFollowerCount = upFollowerCount,
                upVideoCount = upVideoCount,
                onUpClick = onUpClick,
                compactCardWidth = resolvedCardWidthDp < 210f,
                hasCompactFooter = hasCompactFooter,
                cornerActionClearance = cornerActionClearance,
                nativeMiuix = nativeMiuix,
                trailingActionCount = trailingActionCount,
                publishTimeSourceText = publishTimeSourceText,
                publishTimeRowText = publishTimeRowText,
                emphasizePublishTime = emphasizePublishTime,
                footerDuration = footerDuration,
                reservePublishTimeLine = reservePublishTimeLine,
                trailingContent = nativeTrailingActions.takeIf { nativeMiuix && !compactCornerFooter && hasTrailingCardAction },
            )
        }

        if (hasTrailingCardAction && (compactCornerFooter || !nativeMiuix)) {
            Row(
                modifier = Modifier.align(Alignment.BottomEnd),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (nativeMiuix) {
                    nativeTrailingActions()
                } else {
                    if (onUnfavorite != null) {
                        Box(
                            modifier = Modifier
                                .size(cornerActionSize)
                                .appActionClickable {
                                    haptic(HapticType.MEDIUM)
                                    onShowUnfavoriteDialog()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.w8h_remove_from_favorites_desc),
                                modifier = Modifier.size(AppSpacingTokens.Large),
                                tint = adaptiveContentColors.subtitleColor.copy(alpha = 0.7f),
                            )
                        }
                    }

                    if (hasOverflowMenu) {
                        Box(
                            modifier = Modifier
                                .size(cornerActionSize)
                                .let { mod ->
                                    val moreDesc = stringResource(R.string.w8h_more_actions)
                                    mod.semantics { contentDescription = moreDesc }
                                }
                                .onPlaced(onMenuButtonPlaced)
                                .then(if (overflowMenuSource != null) {
                                    Modifier.appGlassMenuSource(overflowMenuSource)
                                } else Modifier)
                                .appActionClickable {
                                    haptic(HapticType.LIGHT)
                                    openDismissMenu(menuButtonCoordsProvider(), null)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = null,
                                tint = adaptiveContentColors.subtitleColor,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoCardUnfavoriteDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { AppText(stringResource(R.string.w8h_unfavorite)) },
        text = { AppText(stringResource(R.string.w8h_unfavorite_confirm_body)) },
        confirmButton = {
            AppTextButton(onClick = onConfirm) {
                AppText(stringResource(R.string.w8h_remove), color = AppContentColors.error())
            }
        },
        dismissButton = {
            AppTextButton(onClick = onDismiss) {
                AppText(stringResource(R.string.w8h_cancel))
            }
        },
    )
}

@Composable
private fun VideoCardActionDialogs(
    video: VideoItem,
    showBlockDialog: Boolean,
    aiSummaryState: VideoCardAiSummaryState?,
    pendingDownloadVideos: List<FeedDownloadVideo>?,
    pendingDownloadReport: FeedBatchDownloadReport?,
    onDismissBlock: () -> Unit,
    onDismissDownload: () -> Unit,
    onDownloadReport: (FeedBatchDownloadReport) -> Unit,
    onDismissDownloadReport: () -> Unit,
) {
    val context = LocalContext.current
    if (showBlockDialog) {
        AppAlertDialog(
            onDismissRequest = onDismissBlock,
            title = { AppText(stringResource(R.string.w8h_block_up_title)) },
            text = { AppText(stringResource(R.string.w8h_block_up_confirm, video.owner.name)) },
            confirmButton = {
                AppTextButton(
                    onClick = {
                        onDismissBlock()
                        val appContext = context.applicationContext
                        val targetMid = video.owner.mid
                        val targetName = video.owner.name
                        val targetFace = video.owner.face
                        com.android.purebilibili.core.coroutines.AppScope.mainScope.launch {
                            val repo = com.android.purebilibili.data.repository.BlockedUpRepository(appContext)
                            val result = repo.blockUpWithBilibiliSync(targetMid, targetName, targetFace)
                            AppStatusPillBus.showOrToast(
                                context = appContext,
                                message = result.message,
                                action = if (result.localChanged) {
                                    AppStatusPillAction("撤销") {
                                        com.android.purebilibili.core.coroutines.AppScope.mainScope.launch {
                                            val undoResult = repo.unblockUpWithBilibiliSync(targetMid)
                                            AppStatusPillBus.showOrToast(
                                                context = appContext,
                                                message = undoResult.message,
                                                replaceKey = "block_up_$targetMid",
                                            )
                                        }
                                    }
                                } else null,
                                replaceKey = "block_up_$targetMid",
                            )
                        }
                    }
                ) {
                    AppText(stringResource(R.string.w8h_confirm))
                }
            },
            dismissButton = {
                AppTextButton(onClick = onDismissBlock) {
                    AppText(stringResource(R.string.w8h_cancel))
                }
            }
        )
    }

    aiSummaryState?.takeIf { it.visible }?.let { summary ->
        LaunchedEffect(summary, video.bvid, video.cid, video.owner.mid) {
            if (!summary.loading) return@LaunchedEffect
            VideoRepository.getAiSummary(video.bvid, video.cid, video.owner.mid).fold(
                onSuccess = { response ->
                    summary.data = response.data
                    summary.loading = false
                },
                onFailure = { error ->
                    summary.error = error.message ?: context.getString(R.string.w8h_ai_summary_failed)
                    summary.loading = false
                },
            )
        }
        AppAlertDialog(
            onDismissRequest = { summary.visible = false },
            title = { AppText(stringResource(R.string.w8h_ai_summary_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    when {
                        summary.loading -> AppText(stringResource(R.string.w8h_ai_summary_loading), color = AppContentColors.secondaryText())
                        summary.error != null -> AppText(summary.error!!, color = AppContentColors.error())
                        else -> AppText(
                            summary.data?.modelResult?.summary?.takeIf { it.isNotBlank() } ?: stringResource(R.string.w8h_ai_summary_empty),
                            color = AppContentColors.primaryText()
                        )
                    }
                }
            },
            confirmButton = {
                AppTextButton(onClick = { summary.visible = false }) {
                    AppText(stringResource(R.string.w8h_close))
                }
            }
        )
    }

    FeedBatchDownloadModalHost(
        request = pendingDownloadVideos,
        onDismissRequest = onDismissDownload,
        onCompleted = { completed ->
            if (completed.failures.isNotEmpty()) {
                onDownloadReport(completed)
            } else {
                AppStatusPillBus.showOrToast(
                    context,
                    summarizeBatchDownloadQueueResult(completed.result),
                )
            }
        },
    )

    pendingDownloadReport?.let { completed ->
        BatchDownloadReportDialog(
            report = completed,
            onDismiss = onDismissDownloadReport,
        )
    }
}

@Composable
private fun SingleColumnVideoCard(
    video: VideoItem,
    styleConfig: VideoCardStyleConfig,
    modifier: Modifier,
    isFollowing: Boolean,
    highlightedTitle: AnnotatedString?,
    isLongPressEnabled: Boolean,
    onLongClick: ((VideoItem) -> Unit)?,
    onClick: (String, Long) -> Unit,
    onUpClick: ((Long) -> Unit)?,
    onDismiss: (() -> Unit)?,
    onWatchLater: (() -> Unit)?,
    onUnfavorite: (() -> Unit)?,
    onDownloadVideo: () -> Unit,
    launchAiSummary: () -> Unit,
    onBlockAuthor: () -> Unit,
) {
    val context = LocalContext.current
    val actions = buildList {
        if (video.bvid.isNotBlank()) {
            add(com.android.purebilibili.core.ui.components.AppWindowAction(
                label = stringResource(R.string.w8h_copy_bvid),
                onClick = {
                    copyPlainTextToClipboard(context, video.bvid, context.getString(R.string.w8h_bvid_label))
                    AppStatusPillBus.showOrToast(context, context.getString(R.string.w8h_copied_value, video.bvid))
                },
            ))
        }
        onUpClick?.let { visit ->
            add(com.android.purebilibili.core.ui.components.AppWindowAction(
                label = stringResource(R.string.w8h_visit_up), onClick = { visit(video.owner.mid) },
            ))
        }
        onWatchLater?.let {
            add(com.android.purebilibili.core.ui.components.AppWindowAction(label = stringResource(R.string.w8h_menu_watch_later), onClick = it))
        }
        if (video.supportsBatchVideoDownload()) {
            add(com.android.purebilibili.core.ui.components.AppWindowAction(
                label = stringResource(R.string.w8h_cache_video),
                icon = rememberAppDownloadIcon(),
                onClick = onDownloadVideo,
            ))
        }
        if (video.cid > 0L && video.bvid.isNotBlank()) {
            add(com.android.purebilibili.core.ui.components.AppWindowAction(
                label = stringResource(R.string.w8h_ai_summary_short),
                onClick = launchAiSummary,
                iconContent = { ClientAiSummaryIcon(it.size(20.dp)) },
            ))
        }
        if (video.owner.mid > 0L) {
            add(com.android.purebilibili.core.ui.components.AppWindowAction(
                label = stringResource(R.string.w8h_block_name_format, video.owner.name), onClick = onBlockAuthor,
            ))
        }
        onUnfavorite?.let {
            add(com.android.purebilibili.core.ui.components.AppWindowAction(label = stringResource(R.string.w8h_unfavorite), onClick = it))
        }
        onDismiss?.let {
            add(com.android.purebilibili.core.ui.components.AppWindowAction(label = styleConfig.dismissMenuText, onClick = it))
        }
    }
    HomeStyleSingleColumnVideoCard(
        video = video,
        sourceRoute = styleConfig.sharedElementSourceRoute
            ?: com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute.current.orEmpty(),
        transitionEnabled = styleConfig.transitionEnabled,
        isFollowing = isFollowing,
        showUpBadge = styleConfig.showUpBadge ?: com.android.purebilibili.core.ui.LocalUpBadgeVisibility.current.showBadges,
        durationStyle = styleConfig.homeDurationStyle,
        showPublishTime = styleConfig.showPublishTime,
        replaceOwnerWithPublishTime = styleConfig.replaceOwnerWithPublishTime,
        useLowQualityCover = styleConfig.isDataSaverActive && styleConfig.preferLowQualityCover,
        modifier = modifier,
        highlightedTitle = highlightedTitle,
        onClick = { onClick(video.bvid, video.cid) },
        onLongClick = if (isLongPressEnabled) onLongClick?.let { callback -> { callback(video) } } else null,
        trailingContent = if (actions.isEmpty()) null else ({
            com.android.purebilibili.core.ui.components.AppWindowActionMenu(groups = listOf(actions)) {
                AppIcon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.w8h_more_actions))
            }
        }),
    )
}

@Composable
private fun VideoCardCoverImage(
    requestCoverUrl: String,
    requestCoverCacheKey: String,
    coverCacheKey: String,
    coverRequestSpec: HomeCoverRequestSpec?,
    coverContentScale: ContentScale,
    coverCrossfadeEnabled: Boolean,
    coverSurfaceState: MutableState<CoverCardSurface?>?,
    coverSurface: CoverCardSurface?,
    homeCardDynamicTintEnabled: Boolean,
) {
    val context = LocalContext.current
    // crossfade 必须进 remember key：若 clearReturning 后才打开 crossfade，
    // 会新建 ImageRequest 导致 Coil 再跑一次淡入闪烁（快速返回尤其明显）。
    val coverImageRequest = remember(
        context,
        requestCoverUrl,
        requestCoverCacheKey,
        coverCrossfadeEnabled,
        coverRequestSpec,
    ) {
        ImageRequest.Builder(context)
            .data(requestCoverUrl)
            .homeCoverDecodePolicy()
            .apply {
                coverRequestSpec?.let { size(it.widthPx, it.heightPx) }
            }
            .placeholderMemoryCacheKey(requestCoverCacheKey)
            .crossfade(coverCrossfadeEnabled)
            .memoryCacheKey(requestCoverCacheKey)
            .diskCacheKey(requestCoverCacheKey)
            .build()
    }
    var loadedCoverCacheKey by remember(requestCoverCacheKey) { mutableStateOf<String?>(null) }
    // 取色只受"图片工作是否允许"约束，不再叠加 180ms 的空闲门控：那个门控把取色
    // 推迟到滚动停止之后才**开始**，叠加排队 + 聚类 + 渐入后就是用户感知的"延迟一段
    // 时间才生效"。取色本身走 backgroundLocalWork，不占网络许可，滚动中跑也不抢带宽。
    // 后面两个 cacheKey 相等判断是安全阀，去掉会取到上一张卡的颜色——比慢更难查。
    val coverWorkAllowed = LocalPageImageLoadingAllowed.current
    if (coverSurfaceState != null && coverSurface == null && coverWorkAllowed &&
        coverCacheKey == requestCoverCacheKey && loadedCoverCacheKey == requestCoverCacheKey
    ) {
        LaunchedEffect(requestCoverCacheKey, requestCoverUrl, homeCardDynamicTintEnabled) {
            val extracted = VideoCardCoverColorStore.extractSurface(
                context = context,
                cacheKey = requestCoverCacheKey,
                coverUrl = requestCoverUrl,
                includeTint = homeCardDynamicTintEnabled,
            )
            if (extracted != null) coverSurfaceState.value = extracted
        }
    }

    PageAwareAsyncImage(
        model = coverImageRequest,
        dimInDarkTheme = true,
        loadingAllowed = LocalHomeCardCoverLoadingAllowed.current
            ?: LocalPageImageLoadingAllowed.current,
        contentDescription = null,
        onSuccess = {
            loadedCoverCacheKey = requestCoverCacheKey
        },
        modifier = Modifier
            .fillMaxSize(),
        contentScale = coverContentScale,
        alignment = Alignment.Center,
    )
}

@Composable
private fun BoxScope.VideoCardCoverBadges(
    video: VideoItem,
    sponsorStatusLabel: String?,
    premiumBadgeLabel: String?,
    showCoverGradientMask: Boolean,
    showHistoryProgressBar: Boolean,
    showCompactStatsOnCover: Boolean,
    coverOverlayBottomLayout: VideoCardCoverOverlayBottomLayout,
    historyProgressFraction: Float,
    historyProgressBarColor: Color,
    compactStatsAvailableWidthDp: Float,
    cardTexts: VideoCardStatsTexts,
    onlineCount: String,
    showDurationOnCover: Boolean,
    showDurationOutside: Boolean,
    durationBadgeMinWidth: Dp,
    durationStatMinWidthDp: Float,
    badgeStyle: HomeVideoBadgeStyle,
    useRealtimeHaze: Boolean,
    coverPillColors: HomeGlassResolvedColors,
    coverOverlayTextStyle: TextStyle,
) {
    val (durationText, primaryStatText, secondaryStatText) = cardTexts
    val statusLabels = video.statusLabels
    val videoStatusLabels = remember(statusLabels, sponsorStatusLabel, premiumBadgeLabel) {
        (if (sponsorStatusLabel == null) statusLabels else statusLabels + sponsorStatusLabel)
            .ifEmpty { listOfNotNull(premiumBadgeLabel) }
    }
    VideoStatusBadges(
        labels = videoStatusLabels,
        modifier = Modifier.align(Alignment.TopEnd).padding(AppSpacingTokens.Small),
    )

    //  底部渐变遮罩

    if (showCoverGradientMask) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(AppSpacingTokens.TripleExtraLarge + AppSpacingTokens.Small)
                .align(Alignment.BottomCenter)
                .background(VideoCardCoverScrimBrush)
        )
    }

    if (showHistoryProgressBar) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(coverOverlayBottomLayout.historyProgressBarHeightDp.dp)
                .background(MediaContrastPalette.Foreground.copy(alpha = 0.24f))
        )
        if (historyProgressFraction > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(historyProgressFraction)
                    .height(coverOverlayBottomLayout.historyProgressBarHeightDp.dp)
                    .background(historyProgressBarColor)
            )
        }
    }

    val hideStatsForFocusViewing = com.android.purebilibili.core.ui.LocalAppThemeConfig.current.focusViewingHideStatsEnabled
    if (showCompactStatsOnCover && !hideStatsForFocusViewing) {
        val compactStatsLayout = remember(
            compactStatsAvailableWidthDp,
            primaryStatText,
            secondaryStatText,
            onlineCount,
            showDurationOnCover,
            showDurationOutside,
            durationBadgeMinWidth,
            durationStatMinWidthDp
        ) {
            resolveVideoCardCompactCoverStatsLayout(
                availableWidthDp = compactStatsAvailableWidthDp,
                primaryStatText = primaryStatText,
                secondaryStatText = secondaryStatText,
                hasOnlineCount = onlineCount.isNotEmpty(),
                durationBadgeMinWidthDp = if (showDurationOnCover) {
                    durationBadgeMinWidth.value
                } else {
                    0f
                },
                durationStatMinWidthDp = if (showDurationOutside) {
                    durationStatMinWidthDp
                } else {
                    0f
                }
            )
        }
        VideoCardCoverMetadataLayout(
            durationAtEnd = showDurationOnCover,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(
                    start = AppSpacingTokens.Small,
                    top = AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro,
                    end = AppSpacingTokens.Small,
                    bottom = coverOverlayBottomLayout.compactStatsBottomPaddingDp.dp
                ),
            stats = {
                Row(
                    modifier = Modifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro)
                ) {
                    val compactViewsModifier = Modifier.weight(1f, fill = false)
                    HomeVideoBadgePill(
                        modifier = compactViewsModifier,
                        style = badgeStyle,
                        useRealtimeHaze = useRealtimeHaze,
                        shape = AppShapes.container(ContainerLevel.Pill),
                        containerColor = coverPillColors.containerColor,
                        borderColor = coverPillColors.borderColor
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.PlayCircle,
                            contentDescription = null,
                            modifier = Modifier.size(AppSpacingTokens.Small + AppSpacingTokens.Micro),
                            tint = MediaContrastPalette.Foreground.copy(alpha = 0.94f)
                        )
                        AppText(
                            text = primaryStatText,
                            modifier = Modifier.weight(1f, fill = false),
                            color = MediaContrastPalette.Foreground.copy(alpha = 0.94f),
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            fontWeight = FontWeight.Medium,
                            style = coverOverlayTextStyle,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (compactStatsLayout.showSecondaryStat && secondaryStatText != null) {
                        val compactDanmakuModifier = Modifier.weight(1f, fill = false)
                        HomeVideoBadgePill(
                            modifier = compactDanmakuModifier,
                            style = badgeStyle,
                            useRealtimeHaze = useRealtimeHaze,
                            shape = AppShapes.container(ContainerLevel.Pill),
                            containerColor = coverPillColors.containerColor,
                            borderColor = coverPillColors.borderColor
                        ) {
                            AppIcon(
                                imageVector = Icons.Outlined.Subtitles,
                                contentDescription = null,
                                modifier = Modifier.size(AppSpacingTokens.Small + AppSpacingTokens.Micro),
                                tint = MediaContrastPalette.Foreground.copy(alpha = 0.90f)
                            )
                            AppText(
                                text = secondaryStatText,
                                modifier = Modifier.weight(1f, fill = false),
                                color = MediaContrastPalette.Foreground.copy(alpha = 0.90f),
                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                fontWeight = FontWeight.Medium,
                                style = coverOverlayTextStyle,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (compactStatsLayout.showOnlineCount) {
                        HomeVideoBadgePill(
                            modifier = Modifier.weight(1f, fill = false),
                            style = badgeStyle,
                            useRealtimeHaze = useRealtimeHaze,
                            shape = AppShapes.container(ContainerLevel.Pill),
                            containerColor = coverPillColors.containerColor,
                            borderColor = coverPillColors.borderColor
                        ) {
                            AppIcon(
                                imageVector = videoOnlineCountIcon(),
                                contentDescription = null,
                                modifier = Modifier.size(AppSpacingTokens.Small + AppSpacingTokens.Micro),
                                tint = MediaContrastPalette.Foreground.copy(alpha = 0.90f)
                            )
                            AppText(
                                text = onlineCount,
                                modifier = Modifier.weight(1f, fill = false),
                                color = MediaContrastPalette.Foreground.copy(alpha = 0.90f),
                                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                fontWeight = FontWeight.Medium,
                                style = coverOverlayTextStyle,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                }
            },
            duration = {
                // 时长随统计行显示（OUTSIDE_COVER）：闹钟图标 + 时长，与其他统计 pill 同结构。
                if (showDurationOutside) {
                    HomeVideoBadgePill(
                        style = badgeStyle,
                        useRealtimeHaze = useRealtimeHaze,
                        shape = AppShapes.container(ContainerLevel.Pill),
                        containerColor = coverPillColors.containerColor,
                        borderColor = coverPillColors.borderColor
                    ) {
                        AppIcon(
                            imageVector = Icons.Outlined.Alarm,
                            contentDescription = null,
                            modifier = Modifier.size(AppSpacingTokens.Small + AppSpacingTokens.Micro),
                            tint = MediaContrastPalette.Foreground.copy(alpha = 0.90f)
                        )
                        AppText(
                            text = durationText,
                            color = MediaContrastPalette.Foreground.copy(alpha = 0.90f),
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            fontWeight = FontWeight.Medium,
                            style = coverOverlayTextStyle,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Visible
                        )
                    }
                }

                // 共享布局为时长预留空间，与统计项保持同行。
                if (showDurationOnCover) {
                    AppText(
                        text = durationText,
                        color = MediaContrastPalette.Foreground,
                        fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        fontWeight = FontWeight.Medium,
                        style = coverOverlayTextStyle,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                    )
                }
            },
        )
    } else {
        //  非贴封面模式时，时长标签仍独立显示在右下角
        if (showDurationOnCover) {
            AppText(
                text = durationText,
                color = MediaContrastPalette.Foreground,
                fontSize = MaterialTheme.typography.labelSmall.fontSize,
                fontWeight = FontWeight.Medium,
                style = coverOverlayTextStyle,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = AppSpacingTokens.Small - AppSpacingTokens.Micro,
                        bottom = coverOverlayBottomLayout.floatingDurationBottomPaddingDp.dp
                    )
            )
        }
    }
}

private fun videoCardCoverInfoBackground(
    infoSurfaceShape: Shape,
    infoBaseContainerColor: Color,
    isDarkCardTheme: Boolean,
    coverSurface: CoverCardSurface?,
    coverPlateAlpha: Float,
    currentCoverPlate: () -> Color,
): Modifier {
    // 信息区复用已模糊的小封面；文字和封面原图保留在各自的清晰层。
    return Modifier
        .fillMaxWidth()
        .clip(infoSurfaceShape)
        .drawWithCache {
            val outline = infoSurfaceShape.createOutline(size, layoutDirection, this)
            // 描边的一半由外层裁剪去掉，保留向内的 0.5dp。
            val stroke = Stroke(width = 1.dp.toPx())
            val borderAlpha = if (isDarkCardTheme) 0.30f else 0.45f
            val baseBorder = Color.White.copy(alpha = borderAlpha)
            val blurredCover = coverSurface?.blurredCover
            val imageOpacity = 1f - coverPlateAlpha
            val destination = IntSize(size.width.toInt(), size.height.toInt())
            onDrawWithContent {
                val plate = currentCoverPlate()
                drawRect(plate.compositeOver(infoBaseContainerColor))
                if (blurredCover != null) {
                    drawImage(blurredCover, dstSize = destination, alpha = plate.alpha * imageOpacity)
                }
                drawContent()
                val borderColor = lerp(baseBorder, plate, 0.25f * plate.alpha).copy(alpha = borderAlpha)
                drawOutline(outline, color = borderColor, style = stroke)
            }
        }
}

@Composable
private fun videoCardWallpaperInfoBackground(
    infoSurfaceShape: Shape,
    infoBaseContainerColor: Color,
    isDarkCardTheme: Boolean,
    cachedWallpaperBlur: WallpaperBlurSample?,
    globalCardWallpaperVisible: Boolean,
    useRealtimeWallpaperBackdrop: Boolean,
    useRealtimeInfoHaze: Boolean,
    useWallpaperInfoBacking: Boolean,
    hasWallpaperInfoBlur: Boolean,
    resolvedWallpaperTintEnabled: Boolean,
    wallpaperPalette: WallpaperPalette?,
    wallpaperSurfacePalette: WallpaperPalette?,
    neutralWallpaperPlate: Color,
    infoSurfaceAppearance: HomeCardInfoSurfaceAppearance,
    infoLayoutCoordinates: State<LayoutCoordinates?>,
    screenHeightPx: Float,
    homeCardDynamicTintEnabled: Boolean,
    homeCardFrostedGlassEnabled: Boolean,
    isDataSaverActive: Boolean,
    currentCoverYFraction: () -> Float,
    resolvedInfoBackingColor: (Float) -> Color,
): Modifier {
    val homeWallpaperBackdrop = LocalHomeWallpaperBackdrop.current
    val homeScrollTickProvider = LocalHomeScrollTickProvider.current
    val wallpaperHazeState = LocalWallpaperHazeState.current
    // Wallpaper-only Haze for realtime blur (never main content HazeState).
    val hazeModifier = if (useRealtimeInfoHaze) {
        Modifier.unifiedBlur(
            hazeState = requireNotNull(wallpaperHazeState),
            shape = infoSurfaceShape,
            surfaceType = BlurSurfaceType.BOTTOM_BAR,
            isScrolling = LocalHomeCardScrolling.current?.value == true,
            isTransitionRunning = LocalHomeCardTransitionRunning.current?.value == true,
            forceLowBudget = false
        )
    } else {
        Modifier
    }
    val wallpaperBackdropModifier = when {
        cachedWallpaperBlur != null -> Modifier.wallpaperCardBlurSample(
            cachedWallpaperBlur,
            wallpaperCoordinates = if (globalCardWallpaperVisible) null else LocalHomeWallpaperCoordinates.current,
        )
        useRealtimeWallpaperBackdrop && homeWallpaperBackdrop != null ->
            Modifier.wallpaperCardBlur(homeWallpaperBackdrop)
        else -> Modifier
    }
    val baseContainerColor = infoBaseContainerColor
    val baseBorderColor = MediaContrastPalette.Foreground
    return Modifier
        .fillMaxWidth()
        .clip(infoSurfaceShape)
        // Include the wallpaper in the recorded native pixels before freezing on click.
        // A translucent plate alone would blend with the detail page during handoff.
        .then(
            if (cachedWallpaperBlur != null || useRealtimeWallpaperBackdrop) {
                Modifier.background(baseContainerColor)
            } else if (useWallpaperInfoBacking) {
                Modifier.sharedGlobalWallpaperBackground(
                    fallbackColor = resolvedInfoBackingColor(0.5f),
                    fallbackColorProvider = {
                        // 滚动只使绘制失效，使用实时坐标保持壁纸取色对齐。
                        homeScrollTickProvider?.invoke()
                        resolvedInfoBackingColor(currentCoverYFraction())
                    },
                )
            } else Modifier
        )
        .then(hazeModifier)
        .then(wallpaperBackdropModifier)
        .drawWithCache {
            val cachedSpec = resolveVideoCardAmbientDrawSpec(
                wallpaperPalette = wallpaperPalette,
                yFraction = 0.5f,
                coverTint = null,
                wallpaperTintEnabled = resolvedWallpaperTintEnabled,
                isDarkTheme = isDarkCardTheme,
                defaultContainerColor = baseContainerColor,
                defaultBorderColor = baseBorderColor,
                isDataSaverActive = isDataSaverActive,
                frostedGlassEnabled = homeCardFrostedGlassEnabled,
                dynamicTintEnabled = homeCardDynamicTintEnabled,
                wallpaperSurfacePalette = wallpaperSurfacePalette,
            )
            val followsWallpaperPosition = homeCardDynamicTintEnabled &&
                resolvedWallpaperTintEnabled && wallpaperSurfacePalette != null
            onDrawBehind {
                if (homeCardDynamicTintEnabled) {
                    val containerColor = if (followsWallpaperPosition) {
                        // 缓存底图的节点已按屏幕位置触发同层重绘。
                        if (cachedWallpaperBlur == null) homeScrollTickProvider?.invoke()
                        val coords = infoLayoutCoordinates.value
                        val currentY = if (coords != null && coords.isAttached) {
                            coords.positionInRoot().y
                        } else null
                        val yFraction = if (currentY != null && screenHeightPx > 0f) {
                            (currentY / screenHeightPx).coerceIn(0f, 1f)
                        } else {
                            currentCoverYFraction()
                        }
                        // 色相与对比度已在色板变化时计算，滚动只插值。
                        interpolateWallpaperColor(requireNotNull(wallpaperSurfacePalette), yFraction)
                    } else {
                        cachedSpec.containerColor
                    }
                    drawRect(color = containerColor)
                } else {
                    val containerColor = when {
                        !hasWallpaperInfoBlur -> baseContainerColor
                        useWallpaperInfoBacking -> neutralWallpaperPlate
                        homeCardFrostedGlassEnabled ->
                            baseContainerColor.copy(alpha = if (isDarkCardTheme) 0.38f else 0.34f)
                        else -> baseContainerColor.copy(alpha = infoSurfaceAppearance.containerAlpha)
                    }
                    drawRect(containerColor)
                }
            }
        }
        .border(
            width = 0.5.dp,
            color = if (homeCardDynamicTintEnabled && !hasWallpaperInfoBlur) {
                val borderAlpha = if (isDarkCardTheme) {
                    if (resolvedWallpaperTintEnabled) 0.12f else 0.30f
                } else 0.45f
                Color.White.copy(alpha = borderAlpha)
            } else {
                baseBorderColor.copy(
                    alpha = if (hasWallpaperInfoBlur) {
                        if (isDarkCardTheme) 0.14f else 0.22f
                    } else {
                        infoSurfaceAppearance.borderAlpha
                    }
                )
            },
            shape = infoSurfaceShape
        )
}

@Composable
private fun VideoCardMetadata(
    video: VideoItem,
    styleConfig: VideoCardStyleConfig,
    contentTypography: FeedContentTypography,
    adaptiveContentColors: VideoCardAdaptiveContentColors,
    showSecondaryStatsRowEnabled: Boolean,
    cardTexts: VideoCardStatsTexts,
    onlineCount: String,
    badgeStyle: HomeVideoBadgeStyle,
    useRealtimeHaze: Boolean,
    inlinePillColors: HomeGlassResolvedColors,
    isFollowing: Boolean,
    upFollowerCount: Int?,
    upVideoCount: Int?,
    onUpClick: ((Long) -> Unit)?,
    compactCardWidth: Boolean,
    hasCompactFooter: Boolean,
    cornerActionClearance: Dp,
    nativeMiuix: Boolean,
    trailingActionCount: Int,
    publishTimeSourceText: String,
    publishTimeRowText: String,
    emphasizePublishTime: Boolean,
    footerDuration: String,
    reservePublishTimeLine: Boolean,
    trailingContent: (@Composable RowScope.() -> Unit)?,
) {
    val (_, primaryStatText, secondaryStatText) = cardTexts
    val showSecondaryStatsRow = showSecondaryStatsRowEnabled &&
        !com.android.purebilibili.core.ui.LocalAppThemeConfig.current.focusViewingHideStatsEnabled
    val compactStatsRowClearance = if (styleConfig.compactCornerFooter && !hasCompactFooter && showSecondaryStatsRow) {
        cornerActionClearance
    } else AppSpacingTokens.None
    val compactOwnerRowClearance = if (styleConfig.compactCornerFooter && !hasCompactFooter && !showSecondaryStatsRow) {
        cornerActionClearance
    } else AppSpacingTokens.None

    Column(
        modifier = when {
            styleConfig.compactCornerFooter -> Modifier.fillMaxWidth()
            nativeMiuix -> Modifier.fillMaxWidth()
            else -> resolveVideoCardMetadataModifier(trailingActionCount)
        },
    ) {
        val metadataColors = resolveHomeVideoCardMetadataColors(
            onSurfaceColor = adaptiveContentColors.titleColor,
            onSurfaceVariantColor = adaptiveContentColors.subtitleColor,
        )

        val resolvedUpBadgeVisibility = com.android.purebilibili.core.ui.LocalUpBadgeVisibility.current
        if (styleConfig.replaceOwnerWithPublishTime) {
            AppText(
                text = publishTimeSourceText.ifBlank { " " },
                color = metadataColors.upNameColor,
                style = contentTypography.author,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = resolveVideoCardMetadataRowModifier().padding(end = compactOwnerRowClearance),
            )
        } else VideoCardOwnerMetadata(
            video = video,
            isFollowing = isFollowing,
            showUpBadge = styleConfig.showUpBadge ?: resolvedUpBadgeVisibility.showBadges,
            showUpAvatar = styleConfig.showUpAvatar ?: resolvedUpBadgeVisibility.showAvatars,
            upFollowerCount = upFollowerCount,
            upVideoCount = upVideoCount,
            compactCardWidth = compactCardWidth,
            infoBadgeStyle = badgeStyle,
            inlinePillColors = inlinePillColors,
            metadataColors = metadataColors,
            onUpClick = onUpClick,
            modifier = resolveVideoCardMetadataRowModifier().padding(end = compactOwnerRowClearance)
        )

        if (showSecondaryStatsRow) {
            Spacer(modifier = Modifier.height(AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = compactStatsRowClearance),
                verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall)
            ) {
                HorizontalVideoStatRow(
                    playText = primaryStatText,
                    danmakuText = secondaryStatText.orEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = styleConfig.regularGridMetadata,
                )

                if (onlineCount.isNotEmpty() || (styleConfig.regularGridMetadata && styleConfig.showOnlineCount)) {
                    HomeVideoBadgePill(
                        style = badgeStyle,
                        useRealtimeHaze = useRealtimeHaze,
                        shape = AppShapes.container(ContainerLevel.Pill),
                        containerColor = inlinePillColors.containerColor,
                        borderColor = inlinePillColors.borderColor
                    ) {
                        AppIcon(
                            imageVector = videoOnlineCountIcon(),
                            contentDescription = null,
                            modifier = Modifier.size(AppSpacingTokens.Medium),
                            tint = adaptiveContentColors.subtitleColor
                        )
                        AppText(
                            text = onlineCount.ifEmpty { "—" },
                            color = adaptiveContentColors.subtitleColor,
                            style = contentTypography.statistic.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }

        VideoCardDurationPublishRow(
            durationText = footerDuration,
            publishTimeText = publishTimeRowText,
            emphasizePublishTime = emphasizePublishTime,
            publishTimeColor = metadataColors.publishTimeColor,
            topSpacing = when {
                styleConfig.compactCornerFooter -> AppSpacingTokens.Micro
                styleConfig.compactMetadata -> AppSpacingTokens.ExtraSmall
                else -> AppSpacingTokens.Small - AppSpacingTokens.Micro
            },
            singleLine = styleConfig.regularGridMetadata || styleConfig.compactCornerFooter,
            modifier = if (hasCompactFooter) Modifier.padding(end = cornerActionClearance) else Modifier,
            // 等待发布时间时保留一行，数据到达不会撑高卡片或移动角落按钮。
            reserveTextLine = reservePublishTimeLine,
            trailingContent = trailingContent,
        )

    }
}

@Composable
private fun BoxScope.VideoCardOverflowMenu(
    menuState: VideoCardMenuState?,
    overflowMenuSource: AppGlassMenuSource?,
    video: VideoItem,
    onWatchLater: (() -> Unit)?,
    onUpClick: ((Long) -> Unit)?,
    onDismiss: (() -> Unit)?,
    onUnfavorite: (() -> Unit)?,
    dismissMenuText: String,
    onDownloadVideo: () -> Unit,
    launchAiSummary: () -> Unit,
    onConfirmUnfavorite: () -> Unit,
    onBlockAuthor: () -> Unit,
) {
    val context = LocalContext.current
    menuState?.let { menu ->
        // Equal-height feed rows give this card tight height constraints. The root propagates
        // those minima, so isolate the small popup anchor in an overlay that clears them.
        // matchParentSize keeps the overlay out of the card's intrinsic height calculation.
        Box(modifier = Modifier.matchParentSize(), propagateMinConstraints = false) {
            // 菜单需要挂在一个本地小锚点上，避免 DropdownMenu 在整张卡片根节点右侧 fallback 时反向偏移。
            Box(
                modifier = Modifier
                    .offset(x = menu.offset.x, y = menu.offset.y)
                    .size(AppSpacingTokens.Micro / 2)
            ) {
                AppDropdownMenu(
                    expanded = menu.expanded,
                    onDismissRequest = { menu.expanded = false },
                    offset = DpOffset.Zero,
                    glassSource = overflowMenuSource.takeIf { menu.fromOverflowButton },
                ) {
                    // 卡片菜单只提供当前视频与作者相关操作。
                    if (video.bvid.isNotBlank()) {
                        AppDropdownMenuItem(
                            text = { AppText(video.bvid, color = AppContentColors.primaryText()) },
                            leadingIcon = { AppIcon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppContentColors.primaryText()) },
                            onClick = {
                                menu.expanded = false
                                copyPlainTextToClipboard(context, video.bvid, context.getString(R.string.w8h_bvid_label))
                                AppStatusPillBus.showOrToast(context, context.getString(R.string.w8h_copied_value, video.bvid))
                            }
                        )
                        val adaptiveInfo = LocalAppWindowAdaptiveInfo.current
                        if (adaptiveInfo.windowSizeClass.isTablet || adaptiveInfo.displayContext.isInMultiWindowMode) {
                            AppDropdownMenuItem(
                                leadingIcon = { AppIcon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppContentColors.primaryText()) },
                                text = { AppText(stringResource(R.string.w8h_open_split_window), color = AppContentColors.primaryText()) },
                                onClick = {
                                    menu.expanded = false
                                    VideoActivityLauncher.openInAdjacentWindow(
                                        context = context,
                                        bvid = video.bvid,
                                        cid = video.cid,
                                        title = video.title,
                                        coverUrl = video.pic,
                                    )
                                }
                            )
                        }
                    }

                    // 稍后再看
                    if (onWatchLater != null) {
                        AppDropdownMenuItem(
                            leadingIcon = { AppIcon(Icons.Outlined.WatchLater, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppContentColors.primaryText()) },
                            text = {
                                AppText(
                                    stringResource(R.string.w8h_watch_later_short),
                                    color = AppContentColors.primaryText()
                                )
                            },
                            onClick = {
                                menu.expanded = false
                                onWatchLater.invoke()
                            }
                        )
                    }

                    if (video.bvid.isNotBlank()) {
                        AppDropdownMenuItem(
                            leadingIcon = {
                                AppIcon(
                                    androidx.compose.material.icons.Icons.AutoMirrored.Outlined.PlaylistPlay,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = AppContentColors.primaryText(),
                                )
                            },
                            text = { AppText(stringResource(R.string.w8h_play_next), color = AppContentColors.primaryText()) },
                            onClick = {
                                menu.expanded = false
                                val added = com.android.purebilibili.feature.video.player.PlaylistManager.enqueuePlayNext(
                                    com.android.purebilibili.feature.video.player.PlaylistItem(
                                        bvid = video.bvid,
                                        cid = video.cid,
                                        title = video.title,
                                        cover = video.pic,
                                        owner = video.owner.name,
                                        ownerFace = video.owner.face,
                                        duration = video.duration.toLong(),
                                    )
                                )
                                AppStatusPillBus.showOrToast(
                                    context,
                                    context.getString(if (added) R.string.w8h_added_play_next else R.string.w8h_already_playing_now)
                                )
                            }
                        )
                        AppDropdownMenuItem(
                            leadingIcon = {
                                AppIcon(
                                    Icons.Outlined.QueueMusic,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = AppContentColors.primaryText(),
                                )
                            },
                            text = { AppText(stringResource(R.string.w8h_add_to_queue), color = AppContentColors.primaryText()) },
                            onClick = {
                                menu.expanded = false
                                val added = com.android.purebilibili.feature.video.player.PlaylistManager.enqueueToEnd(
                                    com.android.purebilibili.feature.video.player.PlaylistItem(
                                        bvid = video.bvid,
                                        cid = video.cid,
                                        title = video.title,
                                        cover = video.pic,
                                        owner = video.owner.name,
                                        ownerFace = video.owner.face,
                                        duration = video.duration.toLong(),
                                    )
                                )
                                AppStatusPillBus.showOrToast(
                                    context,
                                    context.getString(if (added) R.string.w8h_added_to_queue else R.string.w8h_already_in_queue)
                                )
                            }
                        )
                        if (video.supportsBatchVideoDownload()) {
                            AppDropdownMenuItem(
                                leadingIcon = {
                                    AppIcon(
                                        rememberAppDownloadIcon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                        tint = AppContentColors.primaryText(),
                                    )
                                },
                                text = { AppText(stringResource(R.string.w8h_cache_video), color = AppContentColors.primaryText()) },
                                onClick = {
                                    menu.expanded = false
                                    onDownloadVideo()
                                }
                            )
                        }
                    }

                    // AI 总结（需要 cid 才能请求）
                    if (video.cid > 0L && video.bvid.isNotBlank()) {
                        AppDropdownMenuItem(
                            leadingIcon = { ClientAiSummaryIcon(Modifier.size(20.dp)) },
                            text = { AppText(stringResource(R.string.w8h_ai_summary_short), color = AppContentColors.primaryText()) },
                            onClick = {
                                menu.expanded = false
                                launchAiSummary()
                            }
                        )
                    }

                    // 访问 UP 主
                    if (onUpClick != null && video.owner.mid > 0L) {
                        AppDropdownMenuItem(
                            leadingIcon = { AppIcon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppContentColors.primaryText()) },
                            text = { AppText(stringResource(R.string.w8h_visit_name_format, video.owner.name), color = AppContentColors.primaryText()) },
                            onClick = {
                                menu.expanded = false
                                onUpClick.invoke(video.owner.mid)
                            }
                        )
                    }

                    // 不感兴趣
                    if (onDismiss != null) {
                        AppDropdownMenuItem(
                            leadingIcon = { AppIcon(Icons.Outlined.NotInterested, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppContentColors.primaryText()) },
                            text = {
                                AppText(
                                    dismissMenuText,
                                    color = AppContentColors.primaryText()
                                )
                            },
                            onClick = {
                                menu.expanded = false
                                onDismiss.invoke()
                            }
                        )
                    }

                    // 取消收藏 (仅在收藏页显示)
                    if (onUnfavorite != null) {
                         AppDropdownMenuItem(
                            leadingIcon = { AppIcon(Icons.Outlined.BookmarkRemove, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppContentColors.error()) },
                            text = {
                                AppText(
                                    stringResource(R.string.w8h_unfavorite),
                                    color = AppContentColors.error()  // 使用错误色强调删除操作
                                )
                            },
                            onClick = {
                                menu.expanded = false
                                // onUnfavorite.invoke() -> 改为弹窗确认
                                onConfirmUnfavorite()
                            }
                        )
                    }

                    // 拉黑 UP 主：本地屏蔽并同步 B 站关系
                    if (video.owner.mid > 0L) {
                        AppDropdownMenuItem(
                            leadingIcon = { AppIcon(Icons.Outlined.PersonOff, contentDescription = null, modifier = Modifier.size(20.dp), tint = AppContentColors.primaryText()) },
                            text = { AppText(stringResource(R.string.w8h_block_name_format, video.owner.name), color = AppContentColors.primaryText()) },
                            onClick = {
                                menu.expanded = false
                                onBlockAuthor()
                            }
                        )
                    }

                }
            }
        }
    }
}

@Composable
internal fun HomeVideoBadgePill(
    style: HomeVideoBadgeStyle,
    shape: Shape,
    containerColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    /** When true, sample [LocalMainHazeState] like the bottom bar (realtime blur). */
    useRealtimeHaze: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    if (style == HomeVideoBadgeStyle.GLASS) {
        // Wallpaper-only HazeState (sibling source), never main content HazeState —
        // badges live inside the main hazeSource and would SO the render tree otherwise.
        val hazeState = LocalWallpaperHazeState.current
        // Motion changes input sampling quality while keeping blur radius and fill stable.
        val glassModifier = if (useRealtimeHaze && hazeState != null) {
            modifier.unifiedBlur(
                hazeState = hazeState,
                shape = shape,
                surfaceType = BlurSurfaceType.BOTTOM_BAR,
                isScrolling = LocalHomeCardScrolling.current?.value == true,
                isTransitionRunning = LocalHomeCardTransitionRunning.current?.value == true,
                forceLowBudget = false
            )
        } else {
            modifier
        }
        // Slightly clearer fill when realtime haze already provides frosted backdrop.
        val surfaceColor = if (useRealtimeHaze && hazeState != null) {
            containerColor.copy(alpha = (containerColor.alpha * 0.55f).coerceIn(0.08f, 0.45f))
        } else {
            containerColor
        }
        AppSurface(
            modifier = glassModifier,
            shape = shape,
            color = surfaceColor,
            border = BorderStroke(AppSpacingTokens.Micro * 0.4f, borderColor)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = AppSpacingTokens.ExtraSmall + AppSpacingTokens.Micro, vertical = AppSpacingTokens.ExtraSmall - AppSpacingTokens.Micro / 2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Micro),
                content = content
            )
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacingTokens.Micro),
            content = content
        )
    }
}

/**
 * 简化版视频网格项 (用于搜索结果等)
 * 注意: onClick 只接收 bvid，不接收 cid
 */
@Composable
fun VideoGridItem(video: VideoItem, index: Int, onLongClick: ((VideoItem) -> Unit)? = null, onClick: (String) -> Unit) {
    ElegantVideoCard(video, index, onLongClick = onLongClick) { bvid, _ -> onClick(bvid) }
}
