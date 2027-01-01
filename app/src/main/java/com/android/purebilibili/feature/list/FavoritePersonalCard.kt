package com.android.purebilibili.feature.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.TextStyle
import com.android.purebilibili.core.ui.LocalUpBadgeVisibility
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.components.VideoStatusBadges
import com.android.purebilibili.core.ui.AppContentColors
import com.android.purebilibili.core.ui.feedContentTypography
import com.android.purebilibili.feature.home.components.cards.resolveVideoCardCoverOverlayTextShadow

import coil3.request.crossfade

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.purebilibili.core.ui.components.PageAwareAsyncImage
import coil3.request.ImageRequest
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.videoCardTitleMaxLines
import com.android.purebilibili.core.ui.videoCardTitleOverflow
import com.android.purebilibili.core.ui.AppSpacingTokens
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.LocalAnimatedVisibilityScope
import com.android.purebilibili.core.ui.LocalSharedTransitionScope
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppIconButton
import com.android.purebilibili.core.ui.components.AppLinearProgressIndicator
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.core.ui.components.UpBadgeName
import com.android.purebilibili.core.ui.transition.LocalVideoCardSharedElementSourceRoute
import com.android.purebilibili.core.ui.transition.LocalVideoSharedTransitionSpeedSettings
import com.android.purebilibili.core.ui.transition.VideoCardSourceChromeSnapshot
import com.android.purebilibili.core.ui.transition.VideoCardSourceCoverPresentation
import com.android.purebilibili.core.ui.transition.VideoCardSourceLayout
import com.android.purebilibili.core.ui.transition.rememberNativeVideoCardSnapshotController
import com.android.purebilibili.core.ui.transition.resolveVideoCardSharedTransitionMotionSpec
import com.android.purebilibili.core.ui.transition.shouldUseVideoCardShellSharedBounds
import com.android.purebilibili.core.ui.transition.withMeasuredCoverDecodeSize
import com.android.purebilibili.core.util.CardPositionManager
import com.android.purebilibili.core.util.FormatUtils
import com.android.purebilibili.core.util.LocalizedFormatUtils
import com.android.purebilibili.data.model.response.VideoItem
import com.android.purebilibili.feature.personal.PersonalCardCoverBottomScrim
import com.android.purebilibili.feature.personal.PersonalCardSelectMask
import com.android.purebilibili.feature.plugin.rememberSponsorFeedBadgeLabel
import com.android.purebilibili.feature.personal.rememberPersonalCardVideoTransition
import com.android.purebilibili.feature.personal.PersonalMediaCardFrame
import com.android.purebilibili.feature.home.components.cards.HorizontalVideoStatRow
import com.android.purebilibili.feature.home.components.cards.VideoCardCoverDurationText
import com.android.purebilibili.feature.home.components.cards.PersonalVideoCardCoverMetadata
import kotlin.math.roundToInt
import com.android.purebilibili.R
import androidx.compose.ui.res.stringResource

internal fun resolveFavoriteDateLabel(
    timestampSeconds: Long,
    nowMs: Long = System.currentTimeMillis(),
    publishTimeFormatter: (Long, Long) -> String = { ts, now -> FormatUtils.formatPublishTime(ts, now) },
): String =
    publishTimeFormatter(timestampSeconds, nowMs).takeIf { it.isNotBlank() }
        ?.let { com.android.purebilibili.core.util.localizedString(R.string.w13_collected_at_fmt, "${it}收藏", it) }
        .orEmpty()

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun FavoritePersonalCard(
    item: VideoItem,
    stacked: Boolean = false,
    matchRowHeight: Boolean = false,
    compactStatsOnCover: Boolean = false,
    transitionEnabled: Boolean,
    batchMode: Boolean,
    selected: Boolean,
    canRemove: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val lfmtContext = androidx.compose.ui.platform.LocalContext.current
    val context = LocalContext.current
    val sponsorStatusLabel = rememberSponsorFeedBadgeLabel(item.bvid)
    val cardShape = AppShapes.container(ContainerLevel.Card)
    val transition = rememberPersonalCardVideoTransition(
        bvid = item.bvid,
        transitionEnabled = transitionEnabled,
        clipShape = cardShape,
        stacked = stacked,
    )
    val progressState = remember(item.progress, item.duration, item.view_at) {
        resolveVideoDisplayProgressState(
            serverProgressSec = item.progress,
            durationSec = item.duration,
            viewAt = item.view_at,
        )
    }
    val stationaryCoverUrl = com.android.purebilibili.feature.home.rememberPersonalCardCoverUrl(item)
    val stationaryCoverRequest = remember(stationaryCoverUrl) {
        ImageRequest.Builder(context)
            .data(stationaryCoverUrl)
            .crossfade(false)
            .memoryCacheKey(stationaryCoverUrl)
            .diskCacheKey(stationaryCoverUrl)
            .build()
    }
    val cardCornerRadiusDp = AppShapes.containerCornerDp(ContainerLevel.Card).value.roundToInt()
    val (view, danmaku) = item.resolvePlaybackCounts()
    val playText = view?.let { LocalizedFormatUtils.formatStat(lfmtContext, it) }.orEmpty()
    val danmakuText = danmaku?.let { LocalizedFormatUtils.formatStat(lfmtContext, it) }.orEmpty()
    val statPlacement = resolvePersonalCardPlaybackStatPlacement(
        enabled = (view != null || danmaku != null) &&
            !LocalAppThemeConfig.current.focusViewingHideStatsEnabled,
        compactOnCover = compactStatsOnCover,
    )
    val durationText = if (progressState.progressSec > 0 || progressState.progressSec == -1) {
        resolveHistoryProgressLabel(progressState.progressSec, item.duration)
    } else {
        FormatUtils.formatDuration(item.duration)
    }
    val coverStatStyle = feedContentTypography().coverBadge.merge(
        TextStyle(shadow = resolveVideoCardCoverOverlayTextShadow()),
    )
    val triggerClick = {
        if (!batchMode) {
            transition.recordPosition(
                bvid = item.bvid,
                stacked = stacked,
                sourceCornerDp = cardCornerRadiusDp,
                chrome = VideoCardSourceChromeSnapshot(
                    title = item.title,
                    ownerName = item.owner.name.ifBlank { context.getString(R.string.w13_unknown_up) },
                    ownerFaceUrl = item.owner.face,
                    viewText = playText,
                    danmakuText = danmakuText,
                    durationText = durationText,
                    infoPresentation = com.android.purebilibili.core.ui.transition
                        .resolveVideoCardSourceInfoPresentation(
                            publishTimeText = resolveFavoriteDateLabel(item.view_at) { ts, now -> com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(context, ts, now) },
                            showStatsInInfo = statPlacement == PersonalCardPlaybackStatPlacement.INFO,
                            ownerBeforePublish = true,
                            showOverflowMenu = !batchMode && canRemove && onRemove != null,
                        ),
                    coverPresentation = VideoCardSourceCoverPresentation(
                        showStatsOnCover = statPlacement == PersonalCardPlaybackStatPlacement.COVER,
                        usePersonalCoverMetadata = true,
                        showDurationOnCover = true,
                        showHistoryProgressBar = progressState.showProgressBar,
                        historyProgressFraction = progressState.progressFraction,
                    ),
                    coverUrl = stationaryCoverUrl,
                    coverCacheKey = stationaryCoverUrl,
                ),
                onClick = onClick,
            )
        } else {
            onClick()
        }
    }

    PersonalMediaCardFrame(
        stacked = stacked,
        stackedSupportingContentAtBottom = stacked && matchRowHeight,
        horizontalCoverMaxWidthDp = com.android.purebilibili.feature.home.components.cards.WIDE_LIST_COVER_MAX_WIDTH_DP,
        coverModifier = transition.bounds.coverModifier,
        modifier = modifier
            .then(transition.shellModifier)
            .then(transition.bounds.cardModifier),
        nativeSnapshotModifier = transition.nativeCardSnapshot.modifier,
        coverOverlayModifier = transition.nativeCardSnapshot.coverOverlayModifier,
        headlineContent = {
            AppText(
                text = item.title,
                style = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography().title,
                maxLines = videoCardTitleMaxLines(),
                overflow = videoCardTitleOverflow(),
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacingTokens.ExtraSmall)) {
                UpBadgeName(
                    name = item.owner.name.ifBlank { stringResource(R.string.w13_unknown_up) },
                    nameStyle = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography().author,
                    nameColor = AppContentColors.secondaryText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                    leadingContent = if (
                        LocalUpBadgeVisibility.current.showAvatars && item.owner.face.isNotBlank()
                    ) {
                        { PersonalCardOwnerFace(item.owner.face) }
                    } else {
                        null
                    },
                )
                val dateLabel = resolveFavoriteDateLabel(item.view_at) { ts, now -> com.android.purebilibili.core.util.LocalizedFormatUtils.formatPublishTime(context, ts, now) }
                if (dateLabel.isNotBlank()) {
                    AppText(
                        text = dateLabel,
                        style = com.android.purebilibili.feature.home.components.cards.horizontalVideoCardTypography().statistic,
                        color = AppContentColors.secondaryText(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (statPlacement == PersonalCardPlaybackStatPlacement.INFO) {
                    HorizontalVideoStatRow(
                        playText = playText,
                        danmakuText = danmakuText,
                    )
                }
            }
        },
        coverContent = {
            PageAwareAsyncImage(
                dimInDarkTheme = true,
                model = stationaryCoverRequest,
                contentDescription = item.title,
                contentScale = com.android.purebilibili.feature.home.resolveHomeFeedCoverContentScale(
                    com.android.purebilibili.core.ui.nonGridVideoCardCoverAspectRatio()
                ),
                modifier = Modifier.fillMaxSize(),
            )
        },
        coverOverlayContent = {
            PersonalCardCoverBottomScrim()
            VideoStatusBadges(
                labels = item.statusLabels + listOfNotNull(sponsorStatusLabel),
                modifier = Modifier.align(Alignment.TopEnd).padding(AppSpacingTokens.ExtraSmall),
            )
            PersonalVideoCardCoverMetadata(
                playText = playText.takeIf { statPlacement == PersonalCardPlaybackStatPlacement.COVER }.orEmpty(),
                danmakuText = danmakuText.takeIf { statPlacement == PersonalCardPlaybackStatPlacement.COVER }.orEmpty(),
                textStyle = coverStatStyle,
                stackStatsAboveDuration = stacked,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(AppSpacingTokens.ExtraSmall),
            ) {
                VideoCardCoverDurationText(text = durationText)
            }
            if (progressState.showProgressBar) {
                AppLinearProgressIndicator(
                    progress = { progressState.progressFraction },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                )
            }
            PersonalCardSelectMask(selected = selected)
        },
        selected = selected,
        trailingContent = if (!batchMode && canRemove && onRemove != null) {
            {
                AppIconButton(
                    onClick = onRemove,
                    modifier = if (stacked) Modifier.size(44.dp) else Modifier,
                ) {
                    if (stacked) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.BottomEnd,
                        ) {
                            AppIcon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.w13_remove_from_fav_folder),
                                tint = AppContentColors.secondaryText(),
                                modifier = Modifier
                                    .padding(end = 4.dp, bottom = 4.dp)
                                    .size(18.dp),
                            )
                        }
                    } else {
                        AppIcon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.w13_remove_from_fav_folder),
                            tint = AppContentColors.secondaryText(),
                        )
                    }
                }
            }
        } else null,
        onClick = triggerClick,
        onLongClick = onLongClick,
    )
}
